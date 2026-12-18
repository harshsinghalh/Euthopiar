package com.euthopiar.desktop

import com.euthopiar.core.debrid.DebridProviderType
import com.euthopiar.core.model.*
import com.euthopiar.core.streams.StreamItem
import com.euthopiar.core.streams.StreamSubtitle
import com.euthopiar.data.tv.*
import com.sun.net.httpserver.HttpServer
import java.awt.image.BufferedImage
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.io.IOException
import java.net.*
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

class TvCompanionTest {
    private val root = Files.createTempDirectory("Euthopiar-tv-")
    private val loop = Lan("isolated", InetAddress.getByName("127.0.0.1") as Inet4Address, 8)
    private fun session(id: String): DesktopHost {
        val base = root.resolve(id)
        return DesktopHost(Platform.current(),
            AppPaths(base.resolve("cfg"), base.resolve("data"), base.resolve("cache")).prepare())
    }
    private suspend fun Session.unlock() = open("temporary-qa-profile".toCharArray())
    private suspend fun TvClient.connected() {
        withTimeout(7500) { status.first { it.state == TvConnectionState.CONNECTED } }
    }
    private val movie = MediaItem("tt123", "Test", "", null, type = MediaType.MOVIE)
    private val stream = StreamItem(addonId = "local", addonName = "Local", url = "https://media.invalid/movie.m3u8",
        headers = mapOf("Referer" to "https://media.invalid/"), container = StreamContainer.HLS,
        externalSubtitles = listOf(StreamSubtitle("https://media.invalid/en.srt", "en")))

    @AfterTest fun clean() = assertTrue(root.toFile().deleteRecursively())

    @Test fun twoProfilesLiveStatusHandoffConfigReopenAndRevoke() = runBlocking<Unit> {
        session("receiver").use { server ->
            val tv = server.current
            tv.unlock()
            tv.startReceiver(loop, 0, false)
            val receiver = requireNotNull(tv.receiver)
            val host = "127.0.0.1:" + receiver.info.port
            val pin = receiver.pin.value
            session("sender").use { phone ->
                val client = phone.current
                client.unlock()
                assertFailsWith<IOException> { client.tv.pair(host, if (pin != "123456") "123456" else "123457") }
                assertNull(client.settings.pairedTv)
                client.tv.pair(host, pin)
                client.tv.connected()
                val link = requireNotNull(client.settings.pairedTv)
                assertFalse(link.toString().contains(link.token))
                assertFalse(Files.readAllBytes(client.paths.config.resolve("preferences.enc")).decodeToString().contains(link.token))
                assertFalse(tv.settings.tvControllers.any { it.digest == link.token })
                // A WebSocket upgrade reaches the client before the server's
                // handler has necessarily admitted and counted the connection.
                withTimeout(3500) { receiver.connected.first { it == 1 } }
                client.tv.send(TvRemoteCommand("text_input", text = "東京 cinema"))
                withTimeout(4000) { while (tv.remoteSearch == null) delay(20) }
                assertEquals("東京 cinema", tv.remoteSearch)
                assertEquals(Page.Search, tv.page)
                val cfg = TvConfigPushPayload(repoUrls = listOf("https://plugins.invalid/repo.json"),
                    realDebridApiKey = "fixture", activeDebridProvider = "REAL_DEBRID", debridEnabled = true)
                assertFailsWith<IOException> { client.tv.push(cfg) }
                assertTrue(tv.settings.debrid.isEmpty())
                tv.allowTvConfig = true
                assertEquals(1, client.tv.push(cfg).reposAdded)
                assertFalse(tv.allowTvConfig)
                assertEquals("fixture", tv.settings.debrid[DebridProviderType.REAL_DEBRID])
                assertNull(tv.settings.tvConfig(true, null).realDebridApiKey)
                assertEquals("fixture", tv.settings.tvConfig(false, DebridProviderType.REAL_DEBRID).realDebridApiKey)
                val packet = handoff(movie, null, "other_profile", stream, 8300, 90_000)
                client.tv.handoff(packet)
                val playing = requireNotNull(tv.playing)
                assertEquals(PRIMARY_ID, tv.profileId)
                assertEquals(8300L, playing.startMs)
                assertEquals(stream.url, playing.source.url)
                assertEquals(stream.headers, playing.source.headers)
                assertEquals(stream.externalSubtitles.first().url, playing.source.externalSubtitles.first().url)
                receiver.now.value = TvNowPlayingState(true, movie.id, movie.title, positionMs = 8300, durationMs = 90_000)
                withTimeout(4500) { client.tv.status.first { it.now?.title == "Test" } }
                client.tv.send(TvRemoteCommand("seek_relative", 10000))
                assertEquals(Adjust(Parameter.SeekMs, 18300.0), withTimeout(3000) { tv.commands.receive() })
                tv.playing = null
                // A loopback source on the controller must be resolved by the receiver's installed addon.
                val addon = HttpServer.create(InetSocketAddress(loop.address, 0), 0)
                addon.createContext("/") { exchange ->
                    exchange.use {
                        val json = when (it.requestURI.path) {
                            "/manifest.json" -> """{"id":"local.test","version":"1","name":"Fixture","types":["movie"],"resources":["stream"],"catalogs":[]}"""
                            "/stream/movie/tt123.json" -> """{"streams":[{"url":"https://media.invalid/resolved.mpd"}]}"""
                            else -> """{"streams":[]}"""
                        }
                        val bytes = json.encodeToByteArray()
                        it.sendResponseHeaders(200, bytes.size.toLong())
                        it.responseBody.write(bytes)
                    }
                }
                addon.start()
                try {
                    val url = "http://127.0.0.1:${addon.address.port}"
                    tv.update { it.copy(addons = listOf("$url/manifest.json")) }
                    tv.acceptImported(listOf(tv.catalog.install("$url/manifest.json")))
                    client.tv.handoff(packet.copy(streamUrl = "$url/private"))
                    assertEquals("https://media.invalid/resolved.mpd", tv.playing?.source?.url)
                    assertEquals(8300L, tv.playing?.startMs)
                    assertTrue(requireNotNull(tv.playing).source.headers.isNullOrEmpty())
                    tv.playing = null
                } finally {
                    addon.stop(0)
                }
                client.tv.disconnect(false)
                assertTrue(requireNotNull(client.settings.pairedTv).disconnected)
                assertFailsWith<IllegalStateException> { client.tv.send(TvRemoteCommand("home")) }
            }
            session("sender").use { phone ->
                val client = phone.current
                client.unlock()
                assertEquals(TvConnectionState.DISCONNECTED, client.tv.status.value.state)
                client.tv.reconnect()
                client.tv.connected()
                tv.update { it.copy(tvControllers = emptyList()) }
                assertFailsWith<IOException> { client.tv.handoff(handoff(movie, null, PRIMARY_ID, stream, 0, 0)) }
                assertNull(client.settings.pairedTv)
                assertEquals(TvConnectionState.ERROR, client.tv.status.value.state)
            }
            tv.stopReceiver()
            assertFailsWith<ConnectException> {
                Socket().use { it.connect(InetSocketAddress(loop.address, receiver.info.port), 1500) }
            }
        }
    }

    @Test fun httpFallbackChecksAckAndVerifiesIdentityBeforeSendingBearer() = runBlocking {
        val peer = HttpServer.create(InetSocketAddress(loop.address, 0), 0)
        val checkStarted = CountDownLatch(1)
        val resume = CountDownLatch(1)
        val commands = AtomicInteger()
        val unexpected = AtomicInteger()
        peer.createContext("/") { exchange ->
            exchange.use {
                val path = it.requestURI.path
                val hasToken = it.requestHeaders.getFirst("Authorization") != null
                if (hasToken && checkStarted.count == 0L) unexpected.incrementAndGet()
                val body = when (path) {
                    "/api/v1/pair" -> """{"ok":true,"token":"test-only","tvId":"first"}"""
                    "/api/v1/info" -> {
                        checkStarted.countDown()
                        check(resume.await(8, TimeUnit.SECONDS))
                        """{"ok":true,"tvId":"different"}"""
                    }
                    "/api/v1/command" -> {
                        if (hasToken) commands.incrementAndGet()
                        """{"ok":true}"""
                    }
                    else -> """{"ok":false}"""
                }.encodeToByteArray()
                it.sendResponseHeaders(if (path == "/ws") 503 else 200, body.size.toLong())
                it.responseBody.write(body)
            }
        }
        peer.start()
        try {
            session("legacy").use { host ->
                val s = host.current
                s.unlock()
                s.tv.pair("127.0.0.1:${peer.address.port}", "123456")
                withTimeout(5000) { s.tv.status.first { it.state == TvConnectionState.RECONNECTING } }
                s.tv.send(TvRemoteCommand("home"))
                assertEquals(1, commands.get())
                assertFailsWith<IllegalStateException> { s.tv.push(TvConfigPushPayload()) }
                s.tv.disconnect(false)
                s.tv.reconnect()
                assertTrue(checkStarted.await(5, TimeUnit.SECONDS))
                assertFailsWith<IllegalStateException> { s.tv.send(TvRemoteCommand("home")) }
                resume.countDown()
                withTimeout(5000) { s.tv.status.first { it.state == TvConnectionState.ERROR } }
                assertFailsWith<IllegalStateException> { s.tv.send(TvRemoteCommand("home")) }
                assertEquals(0, unexpected.get())
            }
        } finally {
            resume.countDown()
            peer.stop(0)
        }
    }

    @Test fun rotatingPinRateLimitAndManualDisconnect() = runBlocking {
        var clock = 0L
        session("a").use { a ->
            session("b").use { b ->
                val tv = a.current
                tv.unlock()
                val client = b.current
                client.unlock()
                tv.startReceiver(loop, 0, false) { clock }
                val receiver = requireNotNull(tv.receiver)
                val address = "127.0.0.1:" + receiver.info.port
                val pin = receiver.pin.value
                val bad = if (pin != "111111") "111111" else "111112"
                repeat(5) { assertFailsWith<IOException> { client.tv.pair(address, bad) } }
                assertFailsWith<IOException> { client.tv.pair(address, pin) }
                clock += 60_001
                client.tv.pair(address, pin)
                client.tv.connected()
                client.tv.disconnect(true)
                assertNull(client.settings.pairedTv)
                clock += 300_001
                assertFailsWith<IOException> { client.tv.pair(address, receiver.pin.value) }
                receiver.rotatePin()
                client.tv.pair(address, receiver.pin.value)
                client.tv.connected()
                client.lock()
                assertEquals(TvConnectionState.DISCONNECTED, client.tv.status.value.state)
                tv.lock()
                assertNull(tv.receiver)
                assertFalse(tv.remoteCommand(TvRemoteCommand("home")))
            }
        }
    }

    @Test fun discoveryAndQrImageRoundTrip() = runBlocking {
        val info = TvInfoResponse(true, "fixture", "QA", 47831, TV_VERSION, 2)
        TvAdvertisement(loop, info).use {
            assertTrue(it.start(0, false).isEmpty())
            val found = discoverTvUdp(loop, it.discoveryPort)
            assertEquals("fixture", found.single().id)
            assertEquals(47831, found.single().port)
        }
        val matrix = pairingMatrix("192.168.1.23", 47831, "001204")
        val image = BufferedImage(matrix.width * 6, matrix.height * 6, BufferedImage.TYPE_INT_RGB)
        for (x in 0 until image.width) for (y in 0 until image.height)
            image.setRGB(x, y, if (matrix[x / 6, y / 6]) 0 else 0xffffff)
        val png = root.resolve("pair.png").toFile()
        assertTrue(ImageIO.write(image, "png", png))
        assertEquals(TvPairUriData("192.168.1.23", 47831, "001204"), readPairingImage(png))
    }

    @Test fun malformedPairLinksAndLocalMediaNeverReachTheTv() {
        for (raw in listOf("8.8.8.8", "127.1", "2130706433", "192.168.1.2:99999", "192.168.1.2/path",
            "10.0.0.2@192.168.1.1", "10.01.2.3", "169.254.169.254")) {
            assertFailsWith<IllegalArgumentException> { tvEndpoint(raw) }
        }
        for (query in listOf("pin=12a3456", "pin=111111&pin=222222", "pin=000000&port=99999"))
            assertFailsWith<IllegalArgumentException> { tvPairUri("euthopiar-tv://pair?host=192.168.1.23&" + query) }
        val packet = handoff(movie, EpisodeItem("x", "Pilot", 1, 2, "tt123:1:2"), PRIMARY_ID, stream, 360, 600)
        for (link in listOf("http://localhost:1/private", "http://127.1/stream", "file:///local",
            "http://[::1]/a", "http://0177.0.0.1/secret", "http://0x7f000001/a", "http://user:pass@tv.invalid/file")) {
            val clean = packet.copy(streamUrl = link, subtitleUrl = link, posterUrl = link).safeForTv()
            assertNull(clean.streamUrl)
            assertNull(clean.subtitleUrl)
            assertNull(clean.posterUrl)
            assertNull(clean.subtitleLabel)
            assertFalse(clean.isM3u8)
            assertTrue(clean.streamHeaders.isEmpty())
            assertEquals("tt123:1:2", clean.episodeData)
            assertEquals(360L, clean.positionMs)
        }
    }
}
