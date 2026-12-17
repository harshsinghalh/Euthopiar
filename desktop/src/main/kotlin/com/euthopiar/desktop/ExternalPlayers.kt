package com.euthopiar.desktop

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.Win32Exception
import com.sun.jna.platform.win32.WinReg
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import kotlinx.serialization.Serializable

enum class PlayerKind(val label: String) {
    MPV("mpv"), VLC("VLC"), MPC_HC("MPC-HC"), MPC_BE("MPC-BE"), POT("PotPlayer")
}

@Serializable
data class ExternalPlayer(val kind: PlayerKind, val executable: String) {
    fun arguments(request: PlaybackRequest): List<String> {
        require(!request.offline && request.positionMs >= 0)
        val media = checkedUrl(request.url).toString()
        val subtitle = request.subtitle?.let { checkedUrl(it).toString() }
        validateStreamHeaders(request.headers)
        require(request.headers.keys.map(String::lowercase).distinct().size == request.headers.size)
        require(request.headers.keys.none {
            it.lowercase().matches(Regex(".*(authorization|cookie|token|secret|api[-_]?key).*"))
        }) { "Use the internal player for private headers" }
        require(request.headers.values.none { '"' in it })
        val headers = request.headers.mapKeys { it.key.lowercase() }
        val seconds = request.positionMs / 1000.0
        return buildList {
            add(executable)
            when (kind) {
                PlayerKind.MPV -> {
                    add("--no-config")
                    add("--load-scripts=no")
                    add("--ytdl=no")
                    add("--access-references=no")
                    add("--tls-verify=yes")
                    if (seconds > 0) add("--start=$seconds")
                    if (subtitle != null) add("--sub-file=$subtitle")
                    headers["user-agent"]?.let { add("--user-agent=$it") }
                    val other = request.headers.filterKeys { !it.equals("User-Agent", true) }
                    if (other.isNotEmpty()) add("--http-header-fields=" + other.entries.joinToString(",") {
                        "${it.key}: ${it.value}".replace("\\", "\\\\").replace(",", "\\,")
                    })
                    add("--")
                    add(media)
                }
                PlayerKind.VLC -> {
                    require(headers.keys.all { it == "user-agent" || it == "referer" })
                    if (seconds > 0) add("--start-time=$seconds")
                    if (subtitle != null) add("--sub-file=$subtitle")
                    headers["user-agent"]?.let { add("--http-user-agent=$it") }
                    headers["referer"]?.let { add("--http-referrer=$it") }
                    add("--")
                    add(media)
                }
                PlayerKind.MPC_HC, PlayerKind.MPC_BE -> {
                    require(headers.isEmpty())
                    add(media)
                    if (seconds > 0) { add("/start"); add(request.positionMs.toString()) }
                    if (subtitle != null) { add("/sub"); add(subtitle) }
                }
                PlayerKind.POT -> {
                    require(headers.isEmpty())
                    add(media)
                    val time = request.positionMs / 1000
                    if (time > 0) add(String.format(Locale.ROOT, "/seek=%02d:%02d:%02d", time / 3600, time / 60 % 60, time % 60))
                    if (subtitle != null) add("/sub=$subtitle")
                }
            }
        }
    }

    fun launch(request: PlaybackRequest, locator: PlayerLocator): Process {
        require(locator.valid(Path.of(executable)))
        return ProcessBuilder(arguments(request)).apply {
            environment().remove("_JPACKAGE_LAUNCHER")
            redirectOutput(ProcessBuilder.Redirect.DISCARD)
            redirectError(ProcessBuilder.Redirect.DISCARD)
        }.start().also { it.outputStream.close() }
    }
}

interface PlayerLocator {
    fun discover(): List<ExternalPlayer>
    fun valid(path: Path): Boolean = path.isAbsolute && Files.isRegularFile(path) && Files.isExecutable(path)
}

private fun pathFolders(env: Map<String, String>): List<Path> =
    env["PATH"].orEmpty().split(File.pathSeparatorChar).mapNotNull {
        try {
            Path.of(it.trim('"')).takeIf(Path::isAbsolute)
        } catch (bad: java.nio.file.InvalidPathException) {
            System.err.println("event=ignored_invalid_path_entry cause=${bad.javaClass.simpleName}")
            null
        }
    }

class LinuxPlayers(
    private val env: Map<String, String> = System.getenv(),
    private val home: Path = Path.of(System.getProperty("user.home"))
) : PlayerLocator {
    override fun discover(): List<ExternalPlayer> {
        val data = env["XDG_DATA_HOME"]?.let(Path::of)?.takeIf { it.isAbsolute } ?: home.resolve(".local/share")
        val roots = pathFolders(env) + listOf(home.resolve(".local/bin"), Path.of("/snap/bin"),
            Path.of("/var/lib/flatpak/exports/bin"), data.resolve("flatpak/exports/bin"))
        return listOf(PlayerKind.MPV to listOf("mpv", "io.mpv.Mpv"),
            PlayerKind.VLC to listOf("vlc", "org.videolan.VLC")).mapNotNull { (kind, names) ->
            roots.flatMap { folder -> names.map(folder::resolve) }.firstOrNull(::valid)?.let { ExternalPlayer(kind, it.toString()) }
        }
    }
}

class WindowsPlayers : PlayerLocator {
    override fun valid(path: Path) = path.fileName.toString().endsWith(".exe", true) && super.valid(path)

    private fun registered(exe: String): List<Path> {
        val key = "SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\App Paths\\$exe"
        return listOf(WinReg.HKEY_CURRENT_USER, WinReg.HKEY_LOCAL_MACHINE).mapNotNull { hive ->
            try {
                if (Advapi32Util.registryValueExists(hive, key, "")) {
                    Path.of(Advapi32Util.registryGetStringValue(hive, key, "").trim('"'))
                } else null
            } catch (failure: Win32Exception) {
                System.err.println("event=player_registry_unavailable code=${failure.errorCode}")
                null
            }
        }
    }

    override fun discover(): List<ExternalPlayer> {
        val env = System.getenv()
        val folders = listOfNotNull(env["ProgramFiles"], env["ProgramFiles(x86)"], env["LOCALAPPDATA"]?.plus("\\Programs"))
            .map(Path::of).filter(Path::isAbsolute)
        val common = pathFolders(env) + listOfNotNull(
            env["LOCALAPPDATA"]?.let { Path.of(it, "Microsoft", "WinGet", "Links") },
            env["USERPROFILE"]?.let { Path.of(it, "scoop", "shims") })
        val apps = mapOf(
            PlayerKind.MPV to listOf("mpv/mpv.exe"),
            PlayerKind.VLC to listOf("VideoLAN/VLC/vlc.exe"),
            PlayerKind.MPC_HC to listOf("MPC-HC/mpc-hc64.exe", "MPC-HC/mpc-hc.exe"),
            PlayerKind.MPC_BE to listOf("MPC-BE x64/mpc-be64.exe", "MPC-BE/mpc-be.exe"),
            PlayerKind.POT to listOf("DAUM/PotPlayer/PotPlayerMini64.exe", "DAUM/PotPlayer/PotPlayerMini.exe")
        )
        return apps.mapNotNull { (kind, names) ->
            names.flatMap { name ->
                val exe = name.substringAfterLast('/')
                registered(exe) + folders.map { it.resolve(name) } + common.map { it.resolve(exe) }
            }.firstOrNull(::valid)?.let { ExternalPlayer(kind, it.toString()) }
        }
    }
}
