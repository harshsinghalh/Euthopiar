package com.euthopiar.desktop

import com.euthopiar.core.model.StreamContainer
import com.euthopiar.data.cache.CacheCategory.VIDEO_BUFFERS
import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.net.InetSocketAddress
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.*
import okhttp3.OkHttpClient
import okhttp3.Request

class ProgressiveBufferTest {
    private val root = Files.createTempDirectory("Euthopiar-buffer-")
    private val paths = AppPaths(root.resolve("cfg"), root.resolve("data"), root.resolve("cache")).prepare()
    private val key = nonce(32)
    private val cache = DesktopCache(paths.cache, paths.downloads) { 4L shl 30 }.also { it.unlock(key) }
    private val origin = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val probes = AtomicInteger()
    private val fetches = AtomicInteger()
    @Volatile private var data = ByteArray(2_500_000) { (it % 251).toByte() }
    @Volatile private var tag = "\"fixture-A\""
    @Volatile private var policy = "public, max-age=600"
    @Volatile private var broken = false
    @Volatile private var access = true
    private val client = OkHttpClient.Builder().proxy(java.net.Proxy.NO_PROXY).build()
    private val request = PlaybackRequest("http://127.0.0.1:${origin.address.port}/movie.mp4?key=fixture",
        mapOf("X-Test-Stream" to "yes"), container = StreamContainer.MP4)

    @BeforeTest fun start() {
        origin.createContext("/") { exchange ->
            exchange.use {
                if (!access || it.requestHeaders.getFirst("X-Test-Stream") != "yes") {
                    it.sendResponseHeaders(403, -1)
                    return@use
                }
                val content = data
                val headers = it.responseHeaders
                headers.set("Content-Type", "video/mp4")
                headers.set("Accept-Ranges", "bytes")
                headers.set("ETag", tag)
                headers.set("Cache-Control", policy)
                if (it.requestMethod == "HEAD") {
                    probes.incrementAndGet()
                    headers.set("Content-Length", content.size.toString())
                    it.sendResponseHeaders(200, -1)
                } else if (it.requestHeaders.getFirst("If-Match") == null) {
                    it.sendResponseHeaders(200, content.size.toLong())
                    it.responseBody.write(content)
                } else if (it.requestHeaders.getFirst("If-Match") != tag) {
                    it.sendResponseHeaders(412, -1)
                } else {
                    fetches.incrementAndGet()
                    val (a, b) = it.requestHeaders.getFirst("Range").removePrefix("bytes=").split("-").map(String::toInt)
                    headers.set("Content-Range", if (broken) "bytes 3-4/10" else "bytes $a-$b/${content.size}")
                    it.sendResponseHeaders(206, (b - a + 1).toLong())
                    it.responseBody.write(content, a, b - a + 1)
                }
            }
        }
        origin.start()
    }

    @AfterTest fun end() {
        origin.stop(0)
        client.connectionPool.evictAll()
        cache.close()
        assertTrue(root.toFile().deleteRecursively())
    }

    private fun read(url: String, range: String, status: Int = 206, browser: Boolean = false): ByteArray {
        val req = Request.Builder().url(url).header("Range", range)
        if (browser) req.header("Origin", "https://example.invalid")
        return client.newCall(req.build()).execute().use {
            assertEquals(status, it.code)
            checkNotNull(it.body).bytes()
        }
    }

    @Test fun handleHttp10ServerThatClosesAfterEveryResponse() {
        java.net.ServerSocket(0, 3, java.net.InetAddress.getByName("127.0.0.1")).use { listener ->
            listener.soTimeout = 5000
            val peer = java.util.concurrent.FutureTask {
                for (index in 0..2) listener.accept().use { socket ->
                    socket.soTimeout = 3000
                    val reader = socket.getInputStream().bufferedReader(Charsets.US_ASCII)
                    val lines = generateSequence { reader.readLine() }.takeWhile(String::isNotEmpty).toList()
                    val head = index == 0
                    val offset = (index - 1) * 1048576
                    assertTrue(lines.first().startsWith(if (head) "HEAD " else "GET "))
                    val status = if (head) "200 OK" else "206 Partial Content"
                    val length = if (head) data.size else 1048576
                    val response = buildString {
                        append("HTTP/1.0 $status\r\nContent-Length: $length\r\n")
                        append("Content-Type: video/mp4\r\nAccept-Ranges: bytes\r\nETag: $tag\r\n")
                        if (!head) {
                            assertTrue("If-Match: $tag" in lines)
                            append("Content-Range: bytes $offset-${offset + length - 1}/${data.size}\r\n")
                        }
                        append("Cache-Control: $policy\r\n\r\n")
                    }
                    val output = socket.getOutputStream()
                    output.write(response.encodeToByteArray())
                    if (!head) output.write(data, offset, length)
                }
                true
            }
            val thread = Thread.ofPlatform().daemon().start(peer)
            val source = request.copy(url = "http://127.0.0.1:${listener.localPort}/video.mp4")
            try {
                assertNotNull(ProgressiveBuffer.open(source, cache)).use {
                    assertContentEquals(data.copyOfRange(1048560, 1048592), read(it.url, "bytes=1048560-1048591"))
                    assertFalse(it.failed)
                }
                assertTrue(peer.get(6, java.util.concurrent.TimeUnit.SECONDS))
            } finally {
                listener.close()
                thread.join(4000)
            }
        }
    }

    @Test fun seekAndRestartUseAuthenticatedBlocksWithFreshValidation() {
        val before = data.copyOfRange(1_000_000, 1_100_000)
        val buffer = assertNotNull(ProgressiveBuffer.open(request, cache))
        buffer.use {
            assertFalse(it.url.contains("fixture"))
            read(it.url + "?url=other", "bytes=0-4", 404)
            read(it.url, "bytes=0-4", 404, browser = true)
            for (invalid in listOf("bytes=1-0", "bytes=-", "bytes=2500000-", "bytes=0-1,2-3", "bytes=-0",
                "bytes=99999999999999999999-")) read(it.url, invalid, 416)
            assertEquals(0, fetches.get())
            assertContentEquals(before, read(it.url, "bytes=1000000-1099999"))
            assertContentEquals(before, read(it.url, "bytes=1000000-1099999"))
            assertEquals(2, fetches.get())
            assertContentEquals(data.takeLast(32).toByteArray(), read(it.url, "bytes=-32"))
            assertEquals(3, fetches.get())
            assertTrue(cache.breakdown().getValue(VIDEO_BUFFERS) > data.size)
        }
        assertFailsWith<IOException> { read(buffer.url, "bytes=0-1") }
        DesktopCache(paths.cache, paths.downloads) { 2L shl 30 }.use { other ->
            other.unlock(key)
            assertNotNull(ProgressiveBuffer.open(request, other)).use {
                assertContentEquals(before, read(it.url, "bytes=1000000-1099999"))
                assertEquals(2, probes.get())
                assertEquals(3, fetches.get())
                other.clear(VIDEO_BUFFERS)
                assertContentEquals(before, read(it.url, "bytes=1000000-1099999"))
                assertEquals(5, fetches.get())
                tag = "\"fixture-B\""
                read(it.url, "bytes=-32", 502)
                assertTrue(it.failed)
            }
            data = ByteArray(data.size) { 7 }
            assertNotNull(ProgressiveBuffer.open(request, other)).use {
                assertContentEquals(byteArrayOf(7, 7), read(it.url, "bytes=0-1"))
            }
            access = false
            assertNull(ProgressiveBuffer.open(request, other))
        }
    }

    @Test fun noDiskCacheWithoutExplicitPermissionOrAStableRepresentation() {
        for (kind in listOf(StreamContainer.HLS, StreamContainer.DASH)) {
            assertNull(ProgressiveBuffer.open(request.copy(container = kind), cache))
        }
        assertNull(ProgressiveBuffer.open(request.copy(headers = mapOf("Cookie" to "session=fixture")), cache))
        assertNull(ProgressiveBuffer.open(request.copy(offline = true), cache))
        assertEquals(0, probes.get())
        for (value in listOf("private, max-age=300", "public, no-store, max-age=100", "public, max-age=0")) {
            policy = value
            assertNull(ProgressiveBuffer.open(request, cache))
        }
        policy = "public, max-age=60"
        tag = "W/\"weak\""
        assertNull(ProgressiveBuffer.open(request, cache))
        tag = "\"strong\""
        broken = true
        assertNotNull(ProgressiveBuffer.open(request, cache)).use {
            read(it.url, "bytes=0-5", 502)
            assertTrue(it.failed)
        }
        assertEquals(0L, cache.breakdown().getValue(VIDEO_BUFFERS))
    }

    @Test fun actualDecoderUsesDiskCacheThenRecoversFromMalformedPartialContent() {
        val file = System.getenv("EUTHOPIAR_TEST_VIDEO")
        org.junit.Assume.assumeNotNull(file)
        data = Files.readAllBytes(Path.of(file))
        fun play(): Int {
            var players = 0
            BufferedEngine(cache) {
                players++
                Mpv(Platform.current(), headless = true)
            }.use { engine ->
                engine.play(request)
                val deadline = System.nanoTime() + 15_000_000_000L
                while (engine.poll().positionMs < 100) {
                    assertTrue(System.nanoTime() < deadline, "Renderer made no progress")
                    Thread.sleep(25)
                }
            }
            return players
        }
        assertEquals(1, play())
        assertTrue(cache.breakdown().getValue(VIDEO_BUFFERS) > 0)
        val initial = fetches.get()
        assertEquals(1, play())
        assertEquals(initial, fetches.get())
        cache.clear(VIDEO_BUFFERS)
        broken = true
        assertEquals(2, play())
        assertEquals(0L, cache.breakdown().getValue(VIDEO_BUFFERS))
    }
}
