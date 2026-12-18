package com.euthopiar.desktop

import com.euthopiar.core.streams.StreamItem
import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.net.*
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.*
import kotlinx.coroutines.*
import okhttp3.HttpUrl.Companion.toHttpUrl

class DlnaTest {
    private val host = InetAddress.getByName("127.0.0.1") as Inet4Address
    private val lan = Lan("isolated", host, 8)
    private val web = HttpServer.create(InetSocketAddress(host, 0), 0)
    private val udp = DatagramSocket(InetSocketAddress(host, 0))
    private val root = "http://127.0.0.1:" + web.address.port
    private val location = "$root/renderer.xml".toHttpUrl()
    private val service = AV_TRANSPORT + "1"
    private val source = StreamItem(addonName = "fixture", addonId = "fixture", url = "https://media.invalid/test.mp4?a=1&b=2")
    private val actions = CopyOnWriteArrayList<String>()
    private val xml = CopyOnWriteArrayList<String>()
    private val unexpected = AtomicInteger()

    @Volatile private var fault = false
    @Volatile private var description = """
        <root xmlns="urn:schemas-upnp-org:device-1-0"><URLBase>$root/api/</URLBase>
          <device><friendlyName>Living &amp; Dining</friendlyName>
            <serviceList>
              <service><serviceType>urn:schemas-upnp-org:service:RenderingControl:1</serviceType><controlURL>/unexpected</controlURL></service>
              <service><serviceType>$service</serviceType><controlURL>control</controlURL></service>
            </serviceList>
          </device>
        </root>
    """.trimIndent()

    @BeforeTest fun start() {
        web.createContext("/") { exchange ->
            exchange.use {
                var status = 200
                val body = when (it.requestURI.path) {
                    "/renderer.xml" -> description
                    "/redirect" -> {
                        status = 302
                        it.responseHeaders.add("Location", "$root/unexpected")
                        "redirect"
                    }
                    "/api/control" -> {
                        val action = requireNotNull(it.requestHeaders.getFirst("SOAPAction"))
                            .removePrefix("\"$service#").removeSuffix("\"")
                        actions.add(action)
                        xml.add(it.requestBody.readBytes().decodeToString())
                        val response = if (fault && action == "Play") "<s:Fault/>" else "<u:${action}Response xmlns:u=\"$service\"/>"
                        """<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/"><s:Body>$response</s:Body></s:Envelope>"""
                    }
                    else -> { unexpected.incrementAndGet(); "unexpected" }
                }.encodeToByteArray()
                it.sendResponseHeaders(status, body.size.toLong())
                it.responseBody.write(body)
            }
        }
        web.start()
        udp.soTimeout = 3500
    }

    @AfterTest fun stop() {
        udp.close()
        web.stop(0)
        assertEquals(0, unexpected.get())
    }

    private fun packet(url: String) = "HTTP/1.1 200 OK\r\nLocation: $url\r\n\r\n"

    @Test fun multicastDiscoveryOnLinuxLoopback() = runBlocking {
        org.junit.Assume.assumeTrue(System.getProperty("os.name") == "Linux")
        val group = InetSocketAddress("239.255.255.250", 1900)
        val local = NetworkInterface.getByInetAddress(host)
        MulticastSocket(null).use { receiver ->
            receiver.reuseAddress = true
            receiver.bind(group)
            receiver.joinGroup(group, local)
            receiver.soTimeout = 4000
            val responder = async(Dispatchers.IO) {
                val query = DatagramPacket(ByteArray(1024), 1024)
                receiver.receive(query)
                assertEquals(host, query.address)
                val reply = packet(location.toString()).encodeToByteArray()
                udp.send(DatagramPacket(reply, reply.size, query.socketAddress))
            }
            Dlna().use {
                val result = it.scan(lan, windowMs = 850)
                responder.await()
                assertEquals(location.host, result.single().endpoint.host)
            }
        }
    }

    @Test fun discoverOverUdpAndPlayDirectHlsDashWithEscapedMetadata() = runBlocking {
        val requests = async(Dispatchers.IO) {
            List(2) {
                val query = DatagramPacket(ByteArray(1024), 1024)
                udp.receive(query)
                val answer = packet(location.toString()).encodeToByteArray()
                udp.send(DatagramPacket(answer, answer.size, query.socketAddress))
                String(query.data, 0, query.length)
            }
        }
        Dlna().use { controller ->
            val renderer = controller.scan(lan, udp.localSocketAddress as InetSocketAddress, 700).single()
            val sent = requests.await()
            assertTrue(sent.all { it.startsWith("M-SEARCH * HTTP/1.1\r\n") && it.endsWith("\r\n\r\n") })
            assertTrue(sent[0].contains("MediaRenderer:1"))
            assertTrue(sent[1].contains("ST: $service"))
            assertEquals("Living & Dining", renderer.name)
            assertEquals("$root/api/control", renderer.endpoint.toString())
            val types = mapOf("mp4" to "video/mp4", "m3u8" to "application/x-mpegURL", "mpd" to "application/dash+xml")
            for ((extension, mime) in types) {
                controller.play(renderer, "A&B <film>", source.copy(url = source.url!!.replace("mp4", extension)))
                assertEquals(listOf("SetAVTransportURI", "Play"), actions.takeLast(2))
                val request = xml[xml.lastIndex - 1]
                assertContains(request, "http-get:*:$mime:*")
                assertContains(request, "A&amp;amp;B &amp;lt;film&amp;gt;")
                assertContains(request, ".$extension?a=1&amp;b=2</CurrentURI>")
                assertFalse(controller.active!!.paused)
                controller.pauseOrResume()
                assertTrue(controller.active!!.paused)
                controller.pauseOrResume()
                controller.stop()
                assertNull(controller.active)
                assertEquals(listOf("Pause", "Play", "Stop"), actions.takeLast(3))
            }
            controller.play(renderer, "On exit", source)
        }
        assertEquals("Stop", actions.last())
    }

    @Test fun restrictDiscoveryToSelectedLanAndRejectIndirectOrUnsafeDescriptions() {
        fun ip(address: String) = InetAddress.getByName(address) as Inet4Address
        val nic = Lan("local", ip("192.168.0.17"), 25)
        val peer = ip("192.168.0.18")
        assertNotNull(ssdpLocation(nic, peer, packet("http://192.168.0.18/tv")))
        assertFalse(nic.contains(ip("192.168.0.129")))
        assertFalse(nic.contains(nic.address))
        for (url in listOf("http://127.0.0.1/", "http://192.168.0.17/", "http://guest@192.168.0.18/", "file:///tmp/tv")) {
            assertNull(ssdpLocation(nic, peer, packet(url)))
        }
        Dlna().use {
            assertFailsWith<IOException> { it.describe("$root/redirect".toHttpUrl()) }
            val original = description
            description = original.replace("control</controlURL>", "http://192.0.2.1/control</controlURL>")
            assertNull(it.describe(location))
            description = original.replace("$root/api/", "https://other.invalid/")
            assertNull(it.describe(location))
            description = """<!DOCTYPE root [<!ENTITY external SYSTEM "$root/unexpected">]><root>&external;</root>"""
            assertFailsWith<IOException> { it.describe(location) }
            description = "<x>".repeat(64) + "</x>".repeat(64)
            assertFailsWith<IOException> { it.describe(location) }
            description = "<root>" + " ".repeat(256 * 1024) + "</root>"
            assertFailsWith<IOException> { it.describe(location) }
        }
    }

    @Test fun noCredentialsLocalLinksOrP2pAndRecoverAfterSoapFault() = runBlocking {
        for (url in listOf("http://127.0.0.2/a", "http://[::1]/a", "http://localhost./a",
            "http://0177.0.0.1/private", "http://0x7f000001/private", "http://127.1/private",
            "http://2130706433/a", "file:///tmp/private", "https://token@host.invalid/v",
            "https://host.invalid/v.torrent?token=x", "magnet:?xt=urn:btih:test")) {
            assertNull(source.copy(url = url).castUrl(), url)
        }
        assertNull(source.copy(headers = mapOf("Authorization" to "private")).castUrl())
        assertNotNull(source.copy(url = "http://192.168.1.25:8080/test.mp4").castUrl())
        assertNull(source.copy(infoHash = "not-for-tv").castUrl())
        Dlna().use {
            val renderer = requireNotNull(it.describe(location))
            fault = true
            assertFailsWith<IOException> { it.play(renderer, "Rejected", source) }
            assertTrue(it.active!!.paused)
            fault = false
            it.stop()
            assertNull(it.active)
            assertEquals(listOf("SetAVTransportURI", "Play", "Stop"), actions.toList())
        }
    }

    @Test fun cancelDiscoveryWithoutWaitingForWholeSearchWindow() = runBlocking {
        Dlna().use {
            val scan = launch { it.scan(lan, udp.localSocketAddress as InetSocketAddress, 12_000) }
            withContext(Dispatchers.IO) { udp.receive(DatagramPacket(ByteArray(1024), 1024)) }
            withTimeout(2500) { scan.cancelAndJoin() }
            assertTrue(scan.isCancelled)
        }
    }
}
