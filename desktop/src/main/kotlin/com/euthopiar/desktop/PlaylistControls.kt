package com.euthopiar.desktop

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.euthopiar.data.repository.Playlist
import com.euthopiar.data.repository.PlaylistItem
import com.euthopiar.ui.theme.*
import kotlinx.coroutines.launch

@Composable
private fun PlaylistName(s: Session, close: () -> Unit, playlist: Playlist? = null, item: PlaylistItem? = null) {
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf(playlist?.title.orEmpty()) }
    AlertDialog(onDismissRequest = close,
        title = { Text(if (playlist == null) "New playlist" else "Rename playlist") },
        text = { OutlinedTextField(text, { text = it }, singleLine = true, label = { Text("Name") }) },
        confirmButton = {
            Button({
                scope.launch {
                    s.task("Unable to save this playlist. Check storage and credentials.") {
                        if (playlist == null) s.playlists.create(text, item) else s.playlists.rename(playlist.id, text)
                        close()
                    }
                }
            }, enabled = text.isNotBlank() && !s.busy) { Text("Save") }
        },
        dismissButton = { TextButton(close) { Text("Cancel") } })
}

@Composable
fun PlaylistMenu(s: Session, item: PlaylistItem, title: com.euthopiar.core.model.MediaItem) {
    if (s.profile.guest) return
    var show by remember(item) { mutableStateOf(false) }
    var creating by remember(item) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val lists by s.playlists.rows.collectAsState()
    Box {
        OutlinedButton({
            scope.launch { s.task("Could not save the title rating.") {
                s.rememberRating(title)
                show = true
            } }
        }, enabled = !s.busy) {
            Text(if (item.episodeData == null) "Playlists" else "Save episode")
        }
        DropdownMenu(show, { show = false }) {
            for (list in lists.filterNot { it.isDeleted }) {
                val added = list.items.any { it.uniqueKey == item.uniqueKey }
                DropdownMenuItem(text = {
                    Text(if (added) "Remove from ${list.title}" else "Add to ${list.title}")
                }, onClick = {
                    show = false
                    scope.launch {
                        s.task("Unable to change this playlist.") {
                            if (added) s.playlists.remove(list.id, item.uniqueKey) else s.playlists.add(list.id, item)
                        }
                    }
                })
            }
            DropdownMenuItem(text = { Text("New playlist") }, onClick = { show = false; creating = true })
        }
    }
    if (creating) PlaylistName(s, { creating = false }, item = item)
}

@Composable
fun PlaylistHeader(s: Session) {
    var creating by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Playlists", style = AppTypography.titleLarge)
        OutlinedButton({ creating = true }) { Text("New playlist") }
    }
    if (creating) PlaylistName(s, { creating = false })
}

@Composable
fun PlaylistRow(s: Session, list: Playlist) {
    val scope = rememberCoroutineScope()
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    Column(Modifier.padding(bottom = 24.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 32.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(list.title, Modifier.weight(1f), style = AppTypography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            TextButton({ renaming = true }) { Text("Rename") }
            TextButton({ deleting = true }) { Text("Delete") }
        }
        if (list.items.isEmpty()) {
            Text("Add titles or episodes from their details.", Modifier.padding(horizontal = 32.dp), color = TextSecondary)
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 32.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(list.items.filter { s.libraryItem(it.asItem()) != null }, key = { it.uniqueKey }) { entry ->
                Column(Modifier.width(184.dp)) {
                    Surface(onClick = {
                        s.requestedEpisode = entry.takeIf { it.episodeNumber != null }
                        s.selected = s.libraryItem(entry.asItem())
                    }, shape = ShapeCard, color = SurfaceMid) {
                        Column {
                            Artwork(s, entry.posterUrl, Modifier.fillMaxWidth().aspectRatio(2f / 3))
                            Text(entry.title, Modifier.padding(10.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (entry.episodeNumber != null) Text("S${entry.seasonNumber} · E${entry.episodeNumber}",
                                Modifier.padding(start = 10.dp, bottom = 10.dp), color = TextSecondary)
                        }
                    }
                    TextButton({
                        scope.launch {
                            s.task("Unable to remove the item.") { s.playlists.remove(list.id, entry.uniqueKey) }
                        }
                    }) { Text("Remove") }
                }
            }
        }
    }
    if (renaming) PlaylistName(s, { renaming = false }, list)
    if (deleting) AlertDialog(onDismissRequest = { deleting = false },
        title = { Text("Delete playlist?") },
        text = { Text("Remove “${list.title}” from your library? Downloaded files will stay on this device.") },
        confirmButton = {
            Button({
                scope.launch {
                    s.task("Unable to delete the playlist.") {
                        s.playlists.delete(list.id)
                        deleting = false
                    }
                }
            }, enabled = !s.busy) { Text("Delete") }
        },
        dismissButton = { TextButton({ deleting = false }) { Text("Cancel") } })
}
