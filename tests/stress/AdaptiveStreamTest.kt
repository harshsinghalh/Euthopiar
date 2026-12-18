package com.euthopiar.desktop

import com.euthopiar.core.model.StreamContainer
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.*

class AdaptiveStreamTest {
    @Test fun malformedManifestsEmptyBodiesAndRedirectLoopsTerminate() {
        val attempts = java.util.concurrent.atomic.AtomicInteger()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            exchange.use {
                val count = attempts.incrementAndGet()
                val path = it.requestURI.path
                if (path == "/redirect" && count <= 64) {
                    it.responseHeaders.add("Location", "/redirect")
                    it.sendResponseHeaders(302, -1)
                } else {
                    val body = when (path) {
                        "/broken.mpd" -> """<MPD><Period><Representation""".encodeToByteArray()
                        "/broken.m3u8" -> "#EXTM3U\n#EXT-X-TARGETDURATION:1\n#EXT-X-ENDLIST\n".encodeToByteArray()
                        else -> byteArrayOf()
                    }
                    it.sendResponseHeaders(200, if (body.isEmpty()) -1L else body.size.toLong())
                    if (body.isNotEmpty()) it.responseBody.write(body)
                }
            }
        }
        server.start()
        try {
            for (path in listOf("broken.m3u8", "broken.mpd", "empty", "redirect")) {
                attempts.set(0)
                Mpv(Platform.current(), headless = true).use { engine ->
                    engine.play(PlaybackRequest("http://127.0.0.1:${server.address.port}/$path",
                        mapOf("User-Agent" to "ManifestFixture")))
                    val deadline = System.nanoTime() + 15_000_000_000L
                    val failure = assertFailsWith<IllegalStateException> {
                        while (true) {
                            val current = engine.poll()
                            assertFalse(current.finished || current.positionMs > 0, "Unexpected playback for $path")
                            assertTrue(System.nanoTime() < deadline, "Timeout opening $path")
                            Thread.sleep(25)
                        }
                    }
                    assertContains(failure.message.orEmpty(), "Playback failed")
                }
                println("Rejected $path after ${attempts.get()} requests")
                assertTrue(attempts.get() in 1..64)
            }
        } finally {
            server.stop(0)
        }
    }

    @Test fun nativeManifestAndSegmentRequests() {
        val dir = System.getenv("EUTHOPIAR_TEST_SEGMENTS")
        org.junit.Assume.assumeNotNull(dir)
        val segments = Files.list(Path.of(dir)).use { files ->
            files.toList().associate { "/${it.fileName}" to Files.readAllBytes(it) }
        }
        val calls = CopyOnWriteArrayList<Pair<String, Boolean>>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            exchange.use {
                val path = it.requestURI.path
                val valid = it.requestHeaders.getFirst("X-Test-Stream") == "segment-hint" &&
                    it.requestHeaders.getFirst("User-Agent") == "ManifestFixture"
                calls.add(path to valid)
                val data = segments[if (path == "/manifest") "/stream.mpd" else path]
                if (data == null || !valid) {
                    it.sendResponseHeaders(if (!valid) 400 else 404, -1)
                } else {
                    val type = when (path.substringAfterLast('.')) {
                        "mpd", "/manifest" -> "application/dash+xml"
                        "m3u8" -> "application/vnd.apple.mpegurl"
                        "ts" -> "video/mp2t"
                        else -> "video/mp4"
                    }
                    it.responseHeaders.add("Content-Type", type)
                    it.sendResponseHeaders(200, data.size.toLong())
                    it.responseBody.write(data)
                }
            }
        }
        server.start()
        try {
            for ((manifest, extension) in listOf("stream.m3u8" to ".ts", "stream.mpd" to ".m4s", "manifest" to ".m4s")) {
                calls.clear()
                Mpv(Platform.current(), headless = true).use { engine ->
                    engine.play(PlaybackRequest("http://127.0.0.1:${server.address.port}/$manifest",
                        mapOf("User-Agent" to "ManifestFixture", "X-Test-Stream" to "segment-hint"),
                        container = if (manifest == "manifest") StreamContainer.DASH else StreamContainer.AUTO))
                    val deadline = System.nanoTime() + 15_000_000_000L
                    try {
                        while (engine.poll().positionMs < 1200) {
                            assertTrue(System.nanoTime() < deadline, "No progress from $manifest")
                            Thread.sleep(25)
                        }
                    } finally {
                        println("Adaptive fixture $manifest requests=$calls")
                    }
                }
                assertTrue(calls.all { it.second })
                assertTrue(calls.map { it.first }.distinct().count { it.endsWith(extension) } >= 2)
            }
        } finally {
            server.stop(0)
        }
    }
}
