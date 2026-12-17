package com.euthopiar.desktop

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.euthopiar.ui.theme.*
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.net.URI
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat
import kotlinx.coroutines.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val PROJECT = "TheARCreactorGUY/Euthopiar"
internal const val RELEASES = "https://api.github.com/repos/$PROJECT/releases?per_page=30"
private val releaseCodec = Json { ignoreUnknownKeys = true }
private val version = Regex("^(?:desktop-)?v?([0-9]{1,6})[.]([0-9]{1,6})[.]([0-9]{1,6})$")

@Serializable
private data class PublishedRelease(
    val tag_name: String,
    val draft: Boolean,
    val prerelease: Boolean,
    val assets: List<PublishedFile>
)

@Serializable
private data class PublishedFile(val name: String, val state: String, val digest: String? = null)

data class DesktopRelease(val tag: String, val checksums: Map<String, String>) {
    val page: URI get() {
        require(version.matches(tag))
        return URI("https://github.com/$PROJECT/releases/tag/$tag")
    }

    suspend fun verify(file: Path): Boolean = withContext(Dispatchers.IO) {
        val expected = checksums[file.fileName.toString()] ?: return@withContext false
        require(Files.isRegularFile(file, NOFOLLOW_LINKS))
        val digest = MessageDigest.getInstance("SHA-256")
        Files.newInputStream(file, NOFOLLOW_LINKS).use { input ->
            val buffer = ByteArray(65536)
            while (true) {
                ensureActive()
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        MessageDigest.isEqual(digest.digest(), HexFormat.of().parseHex(expected))
    }
}

private fun order(tag: String): Long? = version.matchEntire(tag)?.groupValues?.drop(1)
    ?.fold(0L) { number, part -> number * 1_000_000L + part.toLong() }

internal fun latestDesktopRelease(document: String, platform: Platform, cpu: String): DesktopRelease? {
    val extensions = when (platform) {
        Platform.Linux -> listOf(".deb", ".rpm", ".appimage", ".tar.gz", ".tar.zst", ".flatpak")
        Platform.Windows -> listOf(".msi", ".exe", ".zip")
    }
    val arch = when (cpu.lowercase()) {
        "amd64", "x86_64" -> Regex("(^|[-_.])(x64|amd64|x86_64)([-_.]|$)")
        "arm64", "aarch64" -> Regex("(^|[-_.])(arm64|aarch64)([-_.]|$)")
        else -> return null
    }
    val releases = releaseCodec.decodeFromString<List<PublishedRelease>>(document)
    val installed = checkNotNull(order("1.9.2"))
    for (release in releases.sortedByDescending { order(it.tag_name) }) {
        if (release.draft || release.prerelease || (order(release.tag_name) ?: 0) <= installed) continue
        val files = mutableMapOf<String, String>()
        for (asset in release.assets) {
            val name = asset.name.lowercase()
            if (asset.state != "uploaded" || !name.startsWith("euthopiar") ||
                !arch.containsMatchIn(name) || extensions.none(name::endsWith)) continue
            val hash = requireNotNull(asset.digest)
            require(hash.matches(Regex("sha256:[a-fA-F0-9]{64}")))
            check(files.put(asset.name, hash.substringAfter(':')) == null)
        }
        if (files.isNotEmpty()) return DesktopRelease(release.tag_name, files)
    }
    return null
}

@Composable
fun Updates(s: Session) {
    var release by remember { mutableStateOf<DesktopRelease?>(null) }
    var result by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Desktop updates", style = AppTypography.titleLarge)
        Text("Development build 1.9.2  ·  Check official GitHub Releases and verify a downloaded package.",
            color = TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton({
                scope.launch {
                    s.task("Could not verify the release information from GitHub.") {
                        release = null
                        result = ""
                        release = latestDesktopRelease(s.catalog.transport.json(RELEASES), s.platform,
                            System.getProperty("os.arch"))
                        if (release == null) result = "No newer stable desktop package found for this computer."
                    }
                }
            }, enabled = !s.busy) { Text("Check for updates") }
            release?.let { available ->
                OutlinedButton({
                    scope.launch {
                        s.task("Could not launch your browser.") {
                            withContext(Dispatchers.IO) { Desktop.getDesktop().browse(available.page) }
                        }
                    }
                }) { Text("Open ${available.tag} on GitHub") }
                OutlinedButton({
                    val dialog = FileDialog(null as Frame?, "Choose a downloaded package", FileDialog.LOAD)
                    val file = try {
                        dialog.isVisible = true
                        dialog.files.firstOrNull()?.toPath()
                    } finally {
                        dialog.dispose()
                    }
                    if (file != null) scope.launch {
                        s.task("The file could not be checked. Do not install it.") {
                            result = ""
                            result = if (available.verify(file)) "SHA-256 matches GitHub for ${file.fileName}."
                                else "File name or SHA-256 mismatch. Do not install this file."
                        }
                    }
                }, enabled = !s.busy) { Text("Verify file") }
            }
        }
        if (result.isNotEmpty()) Text(result)
    }
}
