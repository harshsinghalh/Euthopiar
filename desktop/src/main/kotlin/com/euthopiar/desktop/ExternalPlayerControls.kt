package com.euthopiar.desktop

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.euthopiar.ui.theme.*
import java.awt.FileDialog
import java.awt.Frame
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*

@Composable
fun ExternalMenu(s: Session, players: List<ExternalPlayer>, selection: Selection) {
    val scope = rememberCoroutineScope()
    var open by remember(selection) { mutableStateOf(false) }
    Box {
        TextButton({ open = true }, enabled = !s.busy) { Text("Open in") }
        DropdownMenu(open, { open = false }) {
            Text("Links and playback headers will be visible on the command line.",
                Modifier.width(300.dp).padding(16.dp), color = TextSecondary)
            for (player in players) {
                DropdownMenuItem(text = {
                    Column {
                        Text(player.kind.label)
                        Text(player.executable, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }, onClick = {
                    open = false
                    scope.launch {
                        s.task("Unable to open this source in ${player.kind.label}. Use the built-in player for private or unsupported headers.") {
                            val source = selection.source
                            val subtitle = source.externalSubtitles.firstOrNull()
                            require(subtitle?.headers.isNullOrEmpty())
                            val request = PlaybackRequest(requireNotNull(source.playableDirectUrl),
                                source.headers, s.catalog.resume(selection), subtitle?.url)
                            withContext(Dispatchers.IO) {
                                val process = player.launch(request, s.playerLocator)
                                if (process.waitFor(400, TimeUnit.MILLISECONDS)) check(process.exitValue() == 0)
                            }
                        }
                    }
                })
            }
        }
    }
}

@Composable
fun ExternalPlayerSettings(s: Session) {
    val scope = rememberCoroutineScope()
    val saved = s.settings.customPlayer
    var path by remember(saved) { mutableStateOf(saved?.executable.orEmpty()) }
    var kind by remember(saved) { mutableStateOf(saved?.kind ?: PlayerKind.MPV) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("External player", style = AppTypography.titleLarge)
        Text("Detected players appear under Open in. To add another installation, select its type and choose a trusted executable.",
            color = TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (option in PlayerKind.entries) {
                FilterChip(kind == option, { kind = option }, { Text(option.label) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(path, { path = it }, Modifier.weight(1f), singleLine = true, label = { Text("Executable path") })
            TextButton({
                val dialog = FileDialog(null as Frame?, "Choose a trusted player", FileDialog.LOAD)
                try {
                    dialog.isVisible = true
                    dialog.files.firstOrNull()?.let { path = it.absolutePath }
                } finally {
                    dialog.dispose()
                }
            }) { Text("Browse") }
            Button({
                val player = ExternalPlayer(kind, path)
                scope.launch {
                    s.task("Choose an existing executable with an absolute path.") {
                        require(withContext(Dispatchers.IO) { s.playerLocator.valid(Path.of(player.executable)) })
                        s.update { it.copy(customPlayer = player) }
                    }
                }
            }, enabled = !s.busy && path.isNotBlank() && saved != ExternalPlayer(kind, path)) { Text("Save") }
            if (saved != null) TextButton({
                scope.launch {
                    s.task("Could not remove the custom player.") { s.update { it.copy(customPlayer = null) } }
                }
            }, enabled = !s.busy) { Text("Remove") }
        }
    }
}
