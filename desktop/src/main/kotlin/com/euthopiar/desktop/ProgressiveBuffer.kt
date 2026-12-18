package com.euthopiar.desktop

import com.euthopiar.core.model.StreamContainer
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.net.InetSocketAddress
import java.util.HexFormat
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

private const val BLOCK_SIZE = 1024 * 1024
private val range = Regex("bytes=([0-9]{0,19})-([0-9]{0,19})")
private val strongTag = Regex("\"[!#-~]{1,512}\"")

/** MPV sees one unguessable local resource. The peer cannot choose an upstream URL,
 * send headers to it or read any other media. Only a single validated representation
 * can be served for the lifetime of the handle. */
internal class ProgressiveBuffer private constructor(
    private val cache: DesktopCache,
    private val client: OkHttpClient,
    private val source: Request,
    private val identity: String,
    private val tag: String,
    private val size: Long,
    private val mime: String,
    private val expires: Long
) : AutoCloseable {
    private val endpoint = "/" + HexFormat.of().formatHex(nonce(32)) + "/media"
    private val stopped = AtomicBoolean()
    private val executor = ThreadPoolExecutor(2, 2, 30L, TimeUnit.SECONDS, ArrayBlockingQueue(6),
        Thread.ofPlatform().daemon().name("euthopiar-stream-", 0).factory())
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 8)
    private val host = "127.0.0.1:${server.address.port}"
    val url = "http://$host$endpoint"
    @Volatile var failed = false
        private set

    private fun start() {
        server.executor = executor
        server.createContext("/", ::handle)
        server.start()
    }

    private fun block(first: Long): ByteArray {
        check(!stopped.get())
        val last = minOf(first + BLOCK_SIZE - 1, size - 1)
        val count = (last - first + 1).toInt()
        val key = "$identity\n$first"
        cache.readBlock(key)?.takeIf { it.size == count }?.let { return it }
        val request = source.newBuilder().get().header("If-Match", tag)
            .header("Range", "bytes=$first-$last").build()
        return client.newCall(request).execute().use { response ->
            check(response.code == 206 && response.header("ETag") == tag &&
                response.header("Content-Range") == "bytes $first-$last/$size" &&
                response.identityEncoding() && response.mime() == mime)
            val lifetime = checkNotNull(response.publicExpiry())
            val data = checkNotNull(response.body).byteStream().readNBytes(count + 1)
            check(data.size == count && !stopped.get())
            cache.putBlock(key, data, minOf(expires, lifetime))
            data
        }
    }

    private fun requested(value: String): LongRange? {
        val (a, b) = range.matchEntire(value)?.destructured ?: return null
        if (a.isEmpty()) {
            val suffix = b.toLongOrNull()?.takeIf { it > 0 } ?: return null
            return maxOf(0L, size - suffix)..<size
        }
        val first = a.toLongOrNull() ?: return null
        val last = if (b.isEmpty()) size - 1 else minOf(b.toLongOrNull() ?: return null, size - 1)
        return if (first > last) null else first..last
    }

    private fun handle(exchange: HttpExchange) {
        exchange.use { call ->
            try {
                val headers = call.requestHeaders
                call.responseHeaders.set("Cache-Control", "no-store")
                if (stopped.get() || !call.remoteAddress.address.isLoopbackAddress ||
                    call.requestURI.toString() != endpoint || headers.getFirst("Host") != host ||
                    headers.containsKey("Origin") || headers.containsKey("Referer") ||
                    call.requestMethod !in listOf("GET", "HEAD")) {
                    call.sendResponseHeaders(404, -1)
                    return
                }
                val raw = headers["Range"]
                val requested = if (raw == null) 0L..<size else raw.singleOrNull()?.let(::requested)
                if (requested == null) {
                    call.responseHeaders.set("Content-Range", "bytes */$size")
                    call.sendResponseHeaders(416, -1)
                    return
                }
                val first = requested.first
                val last = requested.last
                val length = last - first + 1
                val status = if (raw == null) 200 else 206
                call.responseHeaders.set("Content-Type", mime)
                call.responseHeaders.set("Accept-Ranges", "bytes")
                if (raw != null) call.responseHeaders.set("Content-Range", "bytes $first-$last/$size")
                if (call.requestMethod == "HEAD") {
                    call.responseHeaders.set("Content-Length", length.toString())
                    call.sendResponseHeaders(status, -1)
                    return
                }
                var cursor = first
                while (cursor <= last && !stopped.get()) {
                    val aligned = cursor / BLOCK_SIZE * BLOCK_SIZE
                    val bytes = try {
                        block(aligned)
                    } catch (failure: Exception) {
                        if (!stopped.get()) {
                            failed = true
                            System.err.println("event=buffer_upstream_error cause=" + failure.javaClass.simpleName)
                            if (call.responseCode == -1) call.sendResponseHeaders(502, -1)
                        }
                        return
                    }
                    if (cursor == first) call.sendResponseHeaders(status, length)
                    val offset = (cursor - aligned).toInt()
                    val count = minOf(last - cursor + 1, (bytes.size - offset).toLong()).toInt()
                    call.responseBody.write(bytes, offset, count)
                    cursor += count
                }
            } catch (failure: IOException) {
                // MPV closes a response early when it seeks to another part of the stream.
                if (!stopped.get()) System.err.println("event=buffer_reader_closed cause=" + failure.javaClass.simpleName)
            }
        }
    }

    override fun close() {
        if (!stopped.compareAndSet(false, true)) return
        client.dispatcher.cancelAll()
        server.stop(0)
        executor.shutdownNow()
        client.connectionPool.evictAll()
        if (!executor.awaitTermination(2, TimeUnit.SECONDS)) System.err.println("event=buffer_shutdown_delayed")
    }

    companion object {
        private fun Response.mime() = header("Content-Type")?.substringBefore(';')?.trim()?.lowercase()
        private fun Response.identityEncoding() = (header("Content-Encoding") ?: "identity").equals("identity", true)

        fun open(request: PlaybackRequest, cache: DesktopCache): ProgressiveBuffer? {
            if (request.offline || !cache.canBuffer()) return null
            val url = checkedUrl(request.url)
            val kind = when (request.container) {
                StreamContainer.AUTO -> url.pathSegments.last().substringAfterLast('.', "").lowercase()
                StreamContainer.MP4, StreamContainer.MKV, StreamContainer.WEBM -> request.container.name.lowercase()
                else -> return null
            }
            val mime = when (kind) {
                "mp4" -> "video/mp4"
                "mkv" -> "video/x-matroska"
                "webm" -> "video/webm"
                else -> return null
            }
            validateStreamHeaders(request.headers)
            if (request.headers.keys.any { it.lowercase() in setOf("cookie", "authorization", "accept-encoding",
                    "cache-control", "pragma") || it.startsWith("If-", true) }) return null
            // External subtitles may require the provider's headers too.
            if (request.subtitle != null && request.headers.isNotEmpty()) return null
            val source = Request.Builder().url(url).header("User-Agent", "Euthopiar/1.9.2")
                .header("Accept-Encoding", "identity")
            request.headers.forEach { (key, value) -> source.header(key, value) }
            val probe = source.head().build()
            val client = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
                .retryOnConnectionFailure(false).callTimeout(12, TimeUnit.SECONDS).build()
            var result: ProgressiveBuffer? = null
            var running = false
            try {
                val buffer = client.newCall(probe).apply { timeout().timeout(2, TimeUnit.SECONDS) }.execute().use { response ->
                    if (response.code != 200 || !response.identityEncoding() || response.mime() != mime ||
                        !response.header("Accept-Ranges").equals("bytes", true)) return null
                    val expiry = response.publicExpiry() ?: return null
                    val length = response.header("Content-Length")?.toLongOrNull()?.takeIf { it in 1..(1L shl 44) }
                        ?: return null
                    val etag = response.header("ETag")?.takeIf { strongTag.matches(it) } ?: return null
                    val id = buildString {
                        appendLine(url.toString())
                        for ((name, value) in probe.headers) appendLine("$name:$value")
                        appendLine(etag)
                        append(length)
                    }
                    // An HTTP/1.0 peer may close immediately after HEAD or any block without
                    // a Connection header. Allow OkHttp to replace a stale pooled connection
                    // only for replayable GETs pinned to this ETag and byte range.
                    val ranges = client.newBuilder().retryOnConnectionFailure(true).build()
                    ProgressiveBuffer(cache, ranges, probe, id, etag, length, mime, expiry)
                }
                result = buffer
                buffer.start()
                running = true
                return buffer
            } catch (failure: Exception) {
                System.err.println("event=buffer_unavailable cause=" + failure.javaClass.simpleName)
                return null
            } finally {
                if (!running) {
                    result?.close()
                    client.connectionPool.evictAll()
                }
            }
        }
    }
}
