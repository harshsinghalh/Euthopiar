package com.euthopiar.desktop

import java.net.StandardProtocolFamily.UNIX
import java.net.UnixDomainSocketAddress
import java.nio.channels.Channels
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import kotlin.system.exitProcess

// libmpv video outputs install process-wide X11 handlers. Keep AWT on its own X connection
// and in a separate process so disposal cannot terminate the UI on an asynchronous X error.
internal class PlaybackWorker(window: Long) : MediaEngine {
    private val launcher = System.getProperty("jpackage.app-path")?.let { listOf(it) }
        ?: listOf(Path.of(System.getProperty("java.home"), "bin/java").toString(),
            "--enable-native-access=ALL-UNNAMED", "-cp", System.getProperty("java.class.path"),
            "com.euthopiar.desktop.MainKt")
    private val child: Process
    private val socket: SocketChannel
    private val timer = Executors.newSingleThreadScheduledExecutor()

    init {
        // Some video drivers consume or change the flags on stdin. Use a private
        // socket for control and stream tokens. Remove its pathname after accept.
        val root = Files.createTempDirectory("eup", PosixFilePermissions.asFileAttribute(
            PosixFilePermissions.fromString("rwx------")))
        val path = root.resolve("control")
        try {
            ServerSocketChannel.open(UNIX).use { server ->
                server.bind(UnixDomainSocketAddress.of(path))
                child = ProcessBuilder(launcher + listOf("--playback-worker", window.toString(), path.toString()))
                    // Inheriting this jpackage re-exec marker skips the child JVM classpath.
                    .apply {
                        environment().remove("_JPACKAGE_LAUNCHER")
                        // The parent handle is an XID, including when AWT runs under XWayland.
                        // Never let the child open a second, independent Wayland surface.
                        environment().remove("WAYLAND_DISPLAY")
                        environment().remove("WAYLAND_SOCKET")
                        // Skia can render color emoji. Only the libass process needs the
                        // outline fallback, and explicit user Fontconfig settings win.
                        val resources = System.getProperty("compose.application.resources.dir")
                        if (resources != null && "FONTCONFIG_FILE" !in environment() && "FONTCONFIG_PATH" !in environment()) {
                            val config = Path.of(resources, "subtitle-fonts", "fonts.conf")
                            if (config.isAbsolute && Files.isRegularFile(config) && Files.isRegularFile(Path.of("/etc/fonts/fonts.conf"))) {
                                environment()["FONTCONFIG_FILE"] = config.toString()
                            }
                        }
                    }
                    .redirectError(ProcessBuilder.Redirect.INHERIT)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
                try {
                    child.outputStream.close()
                    server.configureBlocking(false)
                    val deadline = System.nanoTime() + 12_000_000_000L
                    var peer = server.accept()
                    while (peer == null) {
                        check(child.isAlive && System.nanoTime() < deadline) { "Playback worker unavailable" }
                        Thread.sleep(20)
                        peer = server.accept()
                    }
                    socket = peer
                } catch (failure: Exception) {
                    child.destroyForcibly()
                    throw failure
                }
            }
        } finally {
            Files.deleteIfExists(path)
            Files.deleteIfExists(root)
        }
    }
    private val input = Channels.newInputStream(socket).bufferedReader(Charsets.UTF_8)
    private val output = Channels.newOutputStream(socket).bufferedWriter(Charsets.UTF_8)

    private fun exchange(message: String): String {
        val timeout = timer.schedule({
            System.err.println("event=playback_worker_timeout")
            child.destroyForcibly()
        }, 20, TimeUnit.SECONDS)
        try {
            output.write(message)
            output.newLine()
            output.flush()
            return input.readLine() ?: error("Playback worker exited")
        } finally {
            timeout.cancel(false)
        }
    }

    override fun play(request: PlaybackRequest) {
        check(exchange(Json.encodeToString(request)) == "ready")
    }

    override fun poll() = Json.decodeFromString<PlaybackState>(exchange("poll"))

    override fun captions(style: CaptionPreferences?) =
        exchange("captions " + Json.encodeToString(style)).toBooleanStrict()

    override fun adjust(change: Adjust) {
        check(exchange(Json.encodeToString(change)) == "ok")
    }

    override fun control(action: Control) {
        check(exchange(action.name) == "ok")
    }

    override fun close() {
        timer.shutdownNow()
        try {
            socket.shutdownOutput()
        } finally {
            if (!child.waitFor(4, TimeUnit.SECONDS)) {
                System.err.println("event=playback_worker_shutdown_timeout")
                child.destroyForcibly().waitFor()
            }
            socket.close()
            check(child.exitValue() == 0) { "Playback worker exited abnormally" }
        }
    }
}

internal fun runPlaybackWorker(platform: Platform, window: Long, path: String) {
    SocketChannel.open(UnixDomainSocketAddress.of(path)).use { peer ->
        servePlayer(platform, window, peer)
    }
}

private fun servePlayer(platform: Platform, window: Long, peer: SocketChannel) {
    val input = Channels.newInputStream(peer).bufferedReader(Charsets.UTF_8)
    val output = Channels.newOutputStream(peer).bufferedWriter(Charsets.UTF_8)
    fun reply(value: String) {
        output.write(value)
        output.newLine()
        output.flush()
    }
    try {
        Mpv(platform, window).use { engine ->
            val request = input.readLine() ?: return
            engine.play(Json.decodeFromString<PlaybackRequest>(request))
            reply("ready")
            while (true) {
                when (val command = input.readLine() ?: break) {
                    "poll" -> reply(Json.encodeToString(engine.poll()))
                    else -> {
                        if (command.startsWith("captions ")) {
                            val style = Json.decodeFromString<CaptionPreferences?>(command.substringAfter(' '))
                            reply(engine.captions(style).toString())
                            continue
                        }
                        if (command.startsWith('{')) engine.adjust(Json.decodeFromString<Adjust>(command))
                        else engine.control(Control.valueOf(command))
                        reply("ok")
                    }
                }
            }
        }
    } catch (failure: LinkageError) {
        System.err.println("event=media_library_unavailable cause=${failure.javaClass.simpleName}")
        exitProcess(2)
    } catch (failure: Exception) {
        System.err.println("event=playback_worker_failed cause=${failure.javaClass.simpleName} stack=${failure.stackTrace.take(8)}")
        exitProcess(1)
    }
}
