package com.euthopiar.desktop

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.*

class ExternalPlayersTest {
    private val executable = "C:\\Program Files\\映像\\player.exe"
    private val request = PlaybackRequest("https://example.org/stream.mp4?s=1&next=--help",
        mapOf("User-Agent" to "Euthopiar Desktop"), 65432, "https://example.org/sub.vtt")
    private val mpv = ExternalPlayer(PlayerKind.MPV, executable)

    @Test fun launchArgumentsAreSeparateAndRespectCapabilities() {
        val mpvArgs = mpv.arguments(request.copy(headers = mapOf("X-Client" to "Desktop, Test")))
        assertEquals(executable, mpvArgs.first())
        assertEquals(listOf("--", request.url), mpvArgs.takeLast(2))
        assertContains(mpvArgs, "--http-header-fields=X-Client: Desktop\\, Test")
        assertContains(mpvArgs, "--sub-file=${request.subtitle}")
        assertContains(mpvArgs, "--start=65.432")
        val vlc = mpv.copy(kind = PlayerKind.VLC)
        assertContains(vlc.arguments(request), "--http-user-agent=Euthopiar Desktop")
        assertFailsWith<IllegalArgumentException> { vlc.arguments(request.copy(headers = mapOf("X-Test" to "1"))) }
        for (kind in listOf(PlayerKind.POT, PlayerKind.MPC_HC, PlayerKind.MPC_BE)) {
            val player = mpv.copy(kind = kind)
            assertFailsWith<IllegalArgumentException> { player.arguments(request) }
            val args = player.arguments(request.copy(headers = emptyMap()))
            assertEquals(request.url, args[1])
            assertContains(args, if (kind == PlayerKind.POT) "/seek=00:01:05" else "65432")
        }
    }

    @Test fun invalidInputsFailBeforeStartingAProcess() {
        for (bad in listOf("file:///local", "--playlist=other", "https://host/abc\r\nInjected",
            "https://user:pw@example.org", "magnet:?xt=a")) {
            assertFailsWith<IllegalArgumentException> { mpv.arguments(request.copy(url = bad)) }
            assertFailsWith<IllegalArgumentException> { mpv.arguments(request.copy(subtitle = bad)) }
        }
        for (headers in listOf(mapOf("Cookie" to "value"), mapOf("AUTHORIZATION" to "value"),
            mapOf("X-Api-Key" to "value"), mapOf("X" to "a", "x" to "b"),
            mapOf("Agent" to "bad\r\nHeader: x"), mapOf("X-Client" to "a\" --script=bad"))) {
            assertFailsWith<IllegalArgumentException> { mpv.arguments(request.copy(headers = headers)) }
        }
        assertFailsWith<IllegalArgumentException> { mpv.arguments(request.copy(offline = true)) }
    }

    @Test fun nativeDiscovery() {
        val locator = Platform.current().playerLocator()
        assertFalse(locator.valid(Path.of("relative.exe")))
        assertTrue(locator.discover().all { locator.valid(Path.of(it.executable)) })
        if (Platform.current() == Platform.Windows) {
            assertFalse(locator.valid(Path.of(System.getenv("SystemRoot"), "win.ini")))
        } else {
            val home = Files.createTempDirectory("Euthopiar 映像 ")
            try {
                val player = Files.createDirectories(home.resolve("flatpak/exports/bin")).resolve("io.mpv.Mpv")
                Files.createSymbolicLink(player, Path.of("/bin/true"))
                val env = mapOf("PATH" to ":relative:", "XDG_DATA_HOME" to home.toString())
                val found = LinuxPlayers(env, home).discover().single { it.kind == PlayerKind.MPV }
                assertTrue(Path.of(found.executable).isAbsolute)
                assertTrue(LinuxPlayers(mapOf("PATH" to home.toString()), home).valid(player))
            } finally {
                assertTrue(home.toFile().deleteRecursively())
            }
        }
    }

    @Test fun linuxMpvFetchesWithHeaders() {
        org.junit.Assume.assumeTrue(System.getenv("EUTHOPIAR_EXTERNAL_MPV") == "1")
        val clip = Files.readAllBytes(Path.of(System.getenv("EUTHOPIAR_TEST_VIDEO")))
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 1)
        val fetched = CountDownLatch(1)
        server.createContext("/test.mp4") { exchange ->
            exchange.use {
                if (it.requestHeaders.getFirst("X-Test-Stream") != "expected" ||
                    it.requestHeaders.getFirst("User-Agent") != "Euthopiar Desktop") {
                    it.sendResponseHeaders(403, -1)
                } else {
                    it.responseHeaders.set("Content-Type", "video/mp4")
                    it.sendResponseHeaders(200, clip.size.toLong())
                    it.responseBody.write(clip)
                    fetched.countDown()
                }
            }
        }
        server.start()
        try {
            val locator = LinuxPlayers()
            val player = locator.discover().single { it.kind == PlayerKind.MPV }
            val process = player.launch(PlaybackRequest("http://127.0.0.1:${server.address.port}/test.mp4",
                request.headers + ("X-Test-Stream" to "expected")), locator)
            try {
                assertTrue(fetched.await(10, TimeUnit.SECONDS))
                assertTrue(process.waitFor(20, TimeUnit.SECONDS))
                assertEquals(0, process.exitValue())
            } finally {
                if (process.isAlive) process.destroyForcibly().waitFor()
            }
        } finally {
            server.stop(0)
        }
    }
}
