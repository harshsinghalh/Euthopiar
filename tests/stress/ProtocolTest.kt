package com.euthopiar.desktop

import com.euthopiar.core.addons.*
import com.euthopiar.core.model.StreamContainer
import com.euthopiar.core.streams.StreamParser
import com.euthopiar.data.tv.TvHandoffPayload
import com.euthopiar.data.tv.TvHandoffSanitizer
import java.nio.file.Path
import kotlin.test.*
import kotlin.random.Random

class ProtocolTest {
    @Test fun rejectInvalidDocumentsAndHeaders() {
        val invalid = listOf(ByteArray(0), byteArrayOf(0x7b, 0x80.toByte(), 0x7d),
            ("{\"input\":" + "[".repeat(20000) + "]".repeat(20000) + "}").encodeToByteArray(), ByteArray(51 * 1024 * 1024))
        invalid.forEach { assertFails { decodeDocument(it) } }
        for (c in 0..31) {
            assertFails { validateStreamHeaders(mapOf("User-Agent" to "a${c.toChar()}b")) }
            assertFails { validateStreamHeaders(mapOf("A${c.toChar()}B" to "b")) }
        }
        val rng = Random(1)
        repeat(2000) {
            val input = rng.nextBytes(rng.nextInt(1, 3000))
            assertFails { AddonManifestParser.parse("https://example.invalid/manifest.json", decodeDocument(input)) }
        }
    }

    @Test fun stremioAndTv() {
        val url = "https://example.invalid/manifest.json?key=fixture"
        val manifest = AddonManifestParser.parse(url, """{"id":"a","name":"A","types":["movie"],"resources":["stream"]}""")
        assertTrue(manifest.supportsStream("movie", "tt1"))
        assertEquals("https://example.invalid/stream/movie/tt1.json?key=fixture", buildAddonResourceUrl(url, "stream", "movie", "tt1"))
        val stream = StreamParser.parse("""{"streams":[{"url":"https://example.invalid/video.mpd|User-Agent=Test%20UA"}]}""", "A", "a").single()
        assertEquals(StreamContainer.DASH, stream.container)
        assertEquals("Test UA", stream.headers["User-Agent"])
        val input = TvHandoffPayload(mediaId = "tt1", title = "Title", mediaType = "movie",
            streamUrl = "http://127.0.0.1:47831/local", streamHeaders = stream.headers, subtitleUrl = "file:///test.srt")
        val output = TvHandoffSanitizer.sanitizeForRemoteTv(input)
        assertNull(output.streamUrl)
        assertNull(output.subtitleUrl)
        assertTrue(output.streamHeaders.isEmpty())
        assertEquals(input.mediaId, output.mediaId)
    }

    @Test fun jammyUsesTheSupportedToneMapperDuringProbeAndPlayback() {
        assertEquals("bt.2390", mpvToneMapping(0x1006d))
        assertEquals("auto", mpvToneMapping(0x20000))
    }

    @Test fun acceptOnlySupportedMediaApis() {
        assertTrue(compatibleMpv(Platform.Linux, 0x1006d))
        assertFalse(compatibleMpv(Platform.Linux, 0x1006c))
        assertFalse(compatibleMpv(Platform.Windows, 0x1006d))
        for (platform in Platform.entries) {
            assertTrue(compatibleMpv(platform, 0x20000))
            assertFalse(compatibleMpv(platform, 0x30000))
            assertFalse(compatibleMpv(platform, 0))
        }
    }

    @Test fun repeatedEmbeddedShutdownWithoutBuiltinLuaHelpers() {
        repeat(12) {
            Mpv(Platform.current(), headless = true).use { player ->
                assertTrue(player.probe().contains("mpv"))
                player.checkEmbeddedPlayer()
            }
        }
    }

    @Test fun overlappingHandlesAndRepeatedNativeShutdown() {
        val first = Mpv(Platform.current(), headless = true)
        try {
            Mpv(Platform.current(), headless = true).use { second ->
                assertTrue(first.probe().contains("FFmpeg"))
                first.close()
                assertTrue(second.probe().contains("FFmpeg"))
                assertFailsWith<IllegalStateException> { first.probe() }
            }
        } finally {
            first.close()
        }
    }

    @Test fun nativePlayback() {
        val file = System.getenv("EUTHOPIAR_TEST_VIDEO")
        org.junit.Assume.assumeNotNull(file)
        repeat(3) {
            Mpv(Platform.current(), headless = true).use { engine ->
                engine.playLocal(Path.of(file))
                val deadline = System.nanoTime() + 15_000_000_000L
                while (engine.poll().positionMs < 100) {
                    assertTrue(System.nanoTime() < deadline, "No playback progress")
                    Thread.sleep(25)
                }
                engine.control(Control.Pause)
                assertTrue(engine.poll().paused)
                engine.control(Control.Pause)
                assertTrue(engine.poll().durationMs > 0)
            }
        }
    }
}
