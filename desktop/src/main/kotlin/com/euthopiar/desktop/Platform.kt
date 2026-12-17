package com.euthopiar.desktop

import java.nio.channels.FileChannel
import java.nio.channels.OverlappingFileLockException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE
import kotlin.io.path.isDirectory

enum class Platform(val decoders: List<String>, val mpv: String) {
    Linux(listOf("vaapi", "nvdec", "vulkan", "vdpau", "no"), "libmpv.so.2"),
    Windows(listOf("d3d11va", "d3d11va-copy", "dxva2-copy", "no"), "libmpv-2");

    fun mediaEngine(windowId: Long): MediaEngine = when (this) {
        Linux -> PlaybackWorker(windowId)
        Windows -> Mpv(this, windowId)
    }

    fun configure() {
        if (this == Windows) {
            System.setProperty("skiko.rendering.windows.direct3DSynchronousLiveResize", "true")
        }
    }

    companion object {
        fun current() = when {
            System.getProperty("os.name").startsWith("Windows") -> Windows
            System.getProperty("os.name") == "Linux" -> Linux
            else -> error("Euthopiar Desktop requires Windows or Linux")
        }
    }
}

data class AppPaths(val config: Path, val data: Path, val cache: Path) {
    val downloads = data.resolve("downloads")
    val database = data.resolve("euthopiar_database")

    fun prepare(): AppPaths {
        for (dir in listOf(config, data, cache, downloads)) {
            Files.createDirectories(dir)
            require(dir.isDirectory(NOFOLLOW_LINKS)) { "Unsafe application directory" }
        }
        val realCache = cache.toRealPath()
        for (other in listOf(config, data, downloads)) {
            require(!other.toRealPath().startsWith(realCache)) { "Cache overlaps permanent storage" }
        }
        require(!realCache.startsWith(downloads.toRealPath()))
        return this
    }

    fun acquire(): FileChannel {
        val channel = FileChannel.open(data.resolve(".instance.lock"), CREATE, WRITE, NOFOLLOW_LINKS)
        try {
            check(channel.tryLock() != null) { "Euthopiar is already running" }
            return channel
        } catch (failure: Exception) {
            channel.close()
            if (failure is OverlappingFileLockException) error("Euthopiar is already running")
            throw failure
        }
    }

    companion object {
        fun resolve(
            os: Platform,
            portable: Boolean,
            binaryDir: Path = System.getProperty("jpackage.app-path")?.let { Path.of(it).parent }
                ?: Path.of("").toAbsolutePath(),
            home: Path = Path.of(System.getProperty("user.home")),
            env: Map<String, String> = System.getenv()
        ): AppPaths {
            val marker = binaryDir.resolve("EuthopiarData")
            if (portable || marker.isDirectory(NOFOLLOW_LINKS)) {
                require(!Files.isSymbolicLink(marker))
                return AppPaths(marker.resolve("config"), marker.resolve("data"), marker.resolve("cache"))
            }
            fun root(key: String, fallback: String) = env[key]?.takeIf { it.isNotBlank() }
                ?.let { Path.of(it) }?.takeIf { it.isAbsolute } ?: home.resolve(fallback)
            return when (os) {
                Platform.Linux -> AppPaths(
                    root("XDG_CONFIG_HOME", ".config").resolve("euthopiar"),
                    root("XDG_DATA_HOME", ".local/share").resolve("euthopiar"),
                    root("XDG_CACHE_HOME", ".cache").resolve("euthopiar")
                )
                Platform.Windows -> {
                    val local = root("LOCALAPPDATA", "AppData/Local").resolve("Euthopiar")
                    AppPaths(root("APPDATA", "AppData/Roaming").resolve("Euthopiar"), local, local.resolve("cache"))
                }
            }
        }
    }
}
