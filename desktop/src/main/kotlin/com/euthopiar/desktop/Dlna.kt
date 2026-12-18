package com.euthopiar.desktop

import androidx.compose.runtime.*
import com.euthopiar.core.model.StreamContainer
import com.euthopiar.core.streams.StreamItem
import com.euthopiar.data.tv.TvHandoffSanitizer
import java.io.IOException
import java.net.Proxy
import java.util.concurrent.TimeUnit
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.w3c.dom.Element
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler

private const val MAX_XML = 256 * 1024
private const val SOAP = "http://schemas.xmlsoap.org/soap/envelope/"

internal class Renderer(val name: String, val endpoint: HttpUrl, val service: String)
internal data class Casting(val device: Renderer, val title: String, val paused: Boolean = false)
private val numericHost = Regex("(?i)(?:0x[0-9a-f]+|[0-9]+)(?:\\.(?:0x[0-9a-f]+|[0-9]+))*")

internal fun StreamItem.castUrl(): HttpUrl? {
    val value = playableDirectUrl ?: return null
    if (value.length > 16_384 || value.any(Char::isISOControl) || TvHandoffSanitizer.isLocalOnlyUrl(value) ||
        headers.isNotEmpty() || responseHeaders.isNotEmpty() || isTorrentStream || container == StreamContainer.P2P)
        return null
    val link = value.toHttpUrlOrNull() ?: return null
    val host = link.host.trimEnd('.')
    // Reject ambiguous abbreviated, octal or hexadecimal IPv4 forms. Renderers
    // can normalize these to loopback even when the desktop URL parser does not.
    if (numericHost.matches(host)) {
        val parts = host.split('.')
        if (parts.size != 4 || parts.any { it.toIntOrNull() !in 0..255 || it.length > 1 && it.startsWith("0") }) return null
    }
    if (link.username.isNotEmpty() || link.password.isNotEmpty() || link.encodedPath.endsWith(".torrent", true) ||
        host == "localhost" || host.endsWith(".localhost") || host in setOf("::", "::1", "0.0.0.0") ||
        host.startsWith("127.")) return null
    return link
}

private fun xml(value: String) = value.replace("&", "&amp;").replace("<", "&lt;")
    .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")

private fun parseXml(bytes: ByteArray): Element {
    val factory = DocumentBuilderFactory.newDefaultNSInstance()
    factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
    factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
    factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "")
    factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
    factory.setAttribute("jdk.xml.maxElementDepth", "32")
    val reader = factory.newDocumentBuilder()
    reader.setErrorHandler(DefaultHandler())
    return try {
        reader.parse(bytes.inputStream()).documentElement
    } catch (failure: SAXException) {
        throw IOException("Invalid renderer XML", failure)
    }
}

private fun Element.children(name: String) = (0 until childNodes.length).asSequence()
    .mapNotNull { childNodes.item(it) as? Element }.filter { it.localName == name }

private fun Element.field(name: String) = children(name).singleOrNull()?.textContent?.trim()

/** A controller belongs to a single profile. SSDP is opt-in, one NIC per request.
 * Never forward cookies, custom headers, credentials or ambient HTTP proxy settings to a TV. */
internal class Dlna : AutoCloseable {
    private val client = OkHttpClient.Builder().proxy(Proxy.NO_PROXY)
        .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
        .connectTimeout(2, TimeUnit.SECONDS).callTimeout(4, TimeUnit.SECONDS).build()
    var active by mutableStateOf<Casting?>(null)
        private set

    private fun request(req: Request): Element = client.newCall(req).execute().use { response ->
        if (!response.isSuccessful) throw IOException("Renderer HTTP " + response.code)
        val body = checkNotNull(response.body)
        if (body.contentLength() > MAX_XML) throw IOException("Oversized renderer response")
        val bytes = body.byteStream().readNBytes(MAX_XML + 1)
        if (bytes.size > MAX_XML) throw IOException("Oversized renderer response")
        parseXml(bytes)
    }

    internal fun describe(location: HttpUrl): Renderer? {
        val root = request(Request.Builder().url(location).build())
        val base = root.field("URLBase")?.takeIf { it.isNotBlank() }?.let {
            location.resolve(it)?.takeIf { url -> url.samePeer(location.host) } ?: return null
        } ?: location
        val devices = root.getElementsByTagNameNS("*", "device")
        for (i in 0 until devices.length) {
            val device = devices.item(i) as Element
            val name = device.field("friendlyName")?.filterNot(Char::isISOControl)?.take(80)
                ?.ifBlank { null } ?: "DLNA renderer"
            val services = device.children("serviceList").flatMap { it.children("service") }
            for (service in services) {
                val type = service.field("serviceType") ?: continue
                if (!type.startsWith(AV_TRANSPORT) || type.removePrefix(AV_TRANSPORT) !in listOf("1", "2", "3")) continue
                val control = service.field("controlURL")?.takeIf { it.isNotBlank() } ?: continue
                val url = base.resolve(control)?.takeIf { it.samePeer(location.host) } ?: continue
                return Renderer(name, url, type)
            }
        }
        return null
    }

    private fun command(tv: Renderer, action: String, args: String = "") {
        val payload = """<?xml version="1.0" encoding="utf-8"?>
            <s:Envelope xmlns:s="$SOAP" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
              <s:Body><u:$action xmlns:u="${tv.service}"><InstanceID>0</InstanceID>$args</u:$action></s:Body>
            </s:Envelope>"""
        val reply = request(Request.Builder().url(tv.endpoint)
            .header("SOAPAction", "\"${tv.service}#$action\"")
            .post(payload.toRequestBody("text/xml; charset=utf-8".toMediaType())).build())
        val result = reply.children("Body").singleOrNull()
        if (reply.namespaceURI != SOAP || reply.localName != "Envelope" || result == null ||
            result.children("Fault").any() || result.children(action + "Response").none())
            throw IOException("Renderer rejected $action")
    }

    suspend fun play(tv: Renderer, title: String, source: StreamItem) = withContext(Dispatchers.IO) {
        val link = requireNotNull(source.castUrl())
        val label = title.filterNot(Char::isISOControl).take(256).ifBlank { "Euthopiar Stream" }
        val mime = when (link.encodedPath.substringAfterLast('.').lowercase()) {
            "m3u8" -> "application/x-mpegURL"
            "mpd" -> "application/dash+xml"
            "webm" -> "video/webm"
            "mkv" -> "video/x-matroska"
            else -> "video/mp4"
        }
        val value = xml(link.toString())
        val didl = """<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/">
            <item id="0" parentID="-1" restricted="1"><dc:title>${xml(label)}</dc:title>
            <upnp:class>object.item.videoItem</upnp:class><res protocolInfo="http-get:*:$mime:*">$value</res></item></DIDL-Lite>"""
        synchronized(this@Dlna) {
            check(active == null && !closed)
            command(tv, "SetAVTransportURI", "<CurrentURI>$value</CurrentURI><CurrentURIMetaData>${xml(didl)}</CurrentURIMetaData>")
            // Keep Stop available even after a timeout. The renderer may have started playback.
            active = Casting(tv, label, paused = true)
            command(tv, "Play", "<Speed>1</Speed>")
            active = Casting(tv, label)
        }
    }

    suspend fun pauseOrResume() = withContext(Dispatchers.IO) {
        synchronized(this@Dlna) {
            val playing = checkNotNull(active)
            if (playing.paused) command(playing.device, "Play", "<Speed>1</Speed>")
            else command(playing.device, "Pause")
            active = playing.copy(paused = !playing.paused)
        }
    }

    @Synchronized private fun stopNow() {
        active?.let { command(it.device, "Stop") }
        active = null
    }

    suspend fun stop() = withContext(Dispatchers.IO) { stopNow() }

    private var closed = false
    @Synchronized override fun close() {
        if (closed) return
        closed = true
        try {
            stopNow()
        } catch (failure: IOException) {
            System.err.println("event=dlna_stop_on_exit_failed cause=" + failure.javaClass.simpleName)
        } finally {
            client.dispatcher.cancelAll()
            client.connectionPool.evictAll()
            client.dispatcher.executorService.shutdown()
        }
    }
}
