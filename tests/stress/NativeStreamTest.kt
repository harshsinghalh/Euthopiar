package com.euthopiar.desktop

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.*

class NativeStreamTest {
    @Test fun boundedRetryRetainsHeadersAndRespectsProviderSessions() {
        val file = System.getenv("EUTHOPIAR_TEST_VIDEO")
        org.junit.Assume.assumeNotNull(file)
        val bytes = Files.readAllBytes(Path.of(file))
        val requests = CopyOnWriteArrayList<Pair<String?, String?>>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            exchange.use {
                val agent = it.requestHeaders.getFirst("User-Agent")
                val hint = it.requestHeaders.getFirst("X-Stream-Hint")
                requests.add(agent to hint)
                if (agent == "mpv" && hint == "required" && it.requestURI.path == "/video") {
                    it.sendResponseHeaders(200, bytes.size.toLong())
                    it.responseBody.write(bytes)
                } else {
                    it.sendResponseHeaders(400, -1)
                }
            }
        }
        server.start()
        try {
            fun play(path: String, headers: Map<String, String> = emptyMap()) {
                requests.clear()
                Mpv(Platform.current(), headless = true).use { engine ->
                    engine.play(PlaybackRequest("http://127.0.0.1:${server.address.port}/$path",
                        headers + ("X-Stream-Hint" to "required")))
                    val deadline = System.nanoTime() + 15_000_000_000L
                    while (engine.poll().positionMs < 100) {
                        assertTrue(System.nanoTime() < deadline, "No progress from the HTTP stream")
                        Thread.sleep(25)
                    }
                }
            }
            play("video")
            assertEquals(listOf("Euthopiar/1.9.2", "mpv"), requests.map { it.first }.distinct())
            assertTrue(requests.all { it.second == "required" })
            assertFailsWith<IllegalStateException> { play("bad") }
            assertEquals(listOf("Euthopiar/1.9.2", "mpv"), requests.map { it.first }.distinct())
            for ((name, value) in listOf("UsEr-AgEnT" to "Provider", "Cookie" to "fixture=yes",
                    "Authorization" to "Test")) {
                assertFailsWith<IllegalStateException> { play("video", mapOf(name to value)) }
                assertEquals(listOf(if (name.equals("User-Agent", true)) value else "Euthopiar/1.9.2"),
                    requests.map { it.first }.distinct())
            }
        } finally {
            server.stop(0)
        }
    }
}
