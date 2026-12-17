package com.euthopiar.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.ui.unit.dp
import com.euthopiar.core.model.*
import com.euthopiar.core.streams.StreamItem
import com.euthopiar.data.cache.CacheCategory
import com.euthopiar.data.preferences.CardScaleMode
import com.euthopiar.ui.icons.LucideIcons
import com.euthopiar.ui.theme.*
import kotlinx.coroutines.*

@Composable
fun Details(s: Session, item: MediaItem) {
    var detail by remember(item) { mutableStateOf<MediaDetail?>(null) }
    var episode by remember(item) { mutableStateOf<EpisodeItem?>(null) }
    var streams by remember(item) { mutableStateOf<List<StreamItem>>(emptyList()) }
    var season by remember(item) { mutableStateOf(1) }
    var loaded by remember(item) { mutableStateOf(false) }
    var fetching by remember(item) { mutableStateOf(false) }
    LaunchedEffect(item) {
        try {
            val result = s.catalog.detail(s.addons, item)
            detail = result
            episode = result?.episodes?.firstOrNull()
            season = episode?.seasonNumber ?: 1
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            s.warning = "Metadata is unavailable. Checking direct streams."
        } finally { loaded = true }
    }
    LaunchedEffect(loaded, episode) {
        if (!loaded) return@LaunchedEffect
        fetching = true
        streams = emptyList()
        try {
            streams = s.catalog.streams(s.addons, item, episode)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            s.warning = "Stream lookup failed. Check your addons."
        } finally { fetching = false }
    }
    val media = detail
    val episodes = media?.episodes.orEmpty()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Box {
                Hero(s, item, media)
                IconButton(s::back, Modifier.padding(22.dp).background(SurfaceMid, ShapeFull)) {
                    Icon(LucideIcons.ArrowBack, "Back")
                }
            }
        }
        if (media != null) {
            item {
                Column(Modifier.padding(horizontal = 36.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (media.genres.isNotEmpty()) Text(media.genres.joinToString("  ·  "), color = TextSecondary)
                    if (media.directors.isNotEmpty()) Text("Directed by " + media.directors.joinToString())
                    if (media.cast.isNotEmpty()) Text("Cast    " + media.cast.joinToString { it.name }, color = TextSecondary)
                }
            }
        }
        if (episodes.size > 1) {
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 36.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(episodes.map { it.seasonNumber }.distinct()) { number ->
                        FilterChip(season == number, {
                            season = number
                            episode = episodes.first { it.seasonNumber == number }
                        }, { Text("Season $number") })
                    }
                }
            }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 36.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(episodes.filter { it.seasonNumber == season }) { ep ->
                        FilterChip(episode == ep, { episode = ep }, { Text("${ep.episodeNumber}   ${ep.title}") })
                    }
                }
            }
        }
        item { Text("Sources", Modifier.padding(horizontal = 36.dp), style = AppTypography.titleLarge) }
        if (fetching || !loaded) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = Accent) }
        else if (streams.isEmpty()) item {
            Text("No direct streams from your installed addons.", Modifier.padding(horizontal = 36.dp), color = TextSecondary)
        }
        items(streams) { source ->
            Surface(onClick = { s.playing = Selection(item, episode, source) },
                Modifier.fillMaxWidth().padding(horizontal = 36.dp), shape = ShapeM, color = SurfaceMid) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(LucideIcons.Play, "Play")
                    Text(listOfNotNull(source.addonName, source.streamLabel, source.quality, source.container.name)
                        .joinToString("   ·   "), Modifier.padding(start = 18.dp))
                }
            }
        }
    }
}

@Composable
fun Preferences(s: Session) {
    val scope = rememberCoroutineScope()
    val password = remember { TextFieldState() }
    val manifest = remember { TextFieldState() }
    var sizes by remember { mutableStateOf<Map<CacheCategory, Long>>(emptyMap()) }
    suspend fun refresh() { sizes = withContext(Dispatchers.IO) { s.cache.breakdown() } }
    LaunchedEffect(s.settings) { refresh() }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 48.dp), contentPadding = PaddingValues(vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Text(if (s.addons.isEmpty()) "Set up your library" else "Settings", style = AppTypography.displayHero)
            Spacer(Modifier.height(14.dp))
            Text(DISCLAIMER, Modifier.widthIn(max = 690.dp), style = AppTypography.bodyLarge, color = TextSecondary)
        }
        if (!s.unlocked) {
            item {
                if (s.needsPassword) {
                    Text("System keyring unavailable or encrypted file selected. Use a passphrase of at least 12 characters to protect your addon URLs. A lost passphrase cannot be recovered.",
                        Modifier.widthIn(max = 680.dp), color = GoldAccent)
                    OutlinedSecureTextField(password, Modifier.widthIn(min = 400.dp),
                        label = { Text("Vault passphrase") })
                }
                Button({
                    scope.launch {
                        s.task("Could not open secure settings. Check your passphrase or system keyring.") {
                            s.open(if (s.needsPassword) CharArray(password.text.length) { password.text[it] } else null)
                            password.clearText()
                        }
                    }
                }, Modifier.padding(top = 16.dp), enabled = !s.busy && (!s.needsPassword || password.text.length >= 12)) {
                    Text("Unlock settings")
                }
            }
        } else {
            item {
                Text("Stremio addons", style = AppTypography.titleLarge)
                Row(Modifier.widthIn(max = 800.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    OutlinedSecureTextField(manifest, Modifier.weight(1f),
                        label = { Text("HTTPS manifest URL") })
                    Button({
                        scope.launch { s.task("Could not install this manifest. Verify its address and configuration.") {
                            s.add(manifest.text.toString())
                            manifest.clearText()
                        } }
                    }, enabled = !s.busy && manifest.text.isNotBlank()) { Text("Add to library") }
                }
            }
            items(s.settings.addons) { url ->
                val addon = s.addons.find { it.manifestUrl == url }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(addon?.displayTitle ?: "Unavailable addon · ${checkedUrl(url).host}")
                    TextButton({ scope.launch { s.task("Could not save changes.") { s.remove(url) } } }) { Text("Remove") }
                }
            }
            item {
                Text("Card size", style = AppTypography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (mode in CardScaleMode.entries.reversed()) {
                        FilterChip(mode.id == s.settings.scale, {
                            scope.launch { s.task("Could not save card size.") { s.save(s.settings.copy(scale = mode.id)) } }
                        }, { Text(mode.id.replaceFirstChar { it.uppercase() }) })
                    }
                }
            }
            item {
                Text("Smart cache", style = AppTypography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (limit in listOf(250, 500, 1024, 2048)) {
                        FilterChip(limit == s.settings.maxMb, {
                            scope.launch { s.task("Could not update cache size.") {
                                s.save(s.settings.copy(maxMb = limit))
                                withContext(Dispatchers.IO) { s.cache.maintain(limit, s.settings.days) }
                                refresh()
                            } }
                        }, { Text(if (limit < 1024) "$limit MB" else "${limit / 1024} GB") })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (days in listOf(3, 7, 14, 30)) {
                        FilterChip(days == s.settings.days, {
                            scope.launch { s.task("Could not save retention.") { s.save(s.settings.copy(days = days)) } }
                        }, { Text("$days days") })
                    }
                }
            }
        }
        items(CacheCategory.entries) { category ->
            val name = when (category) {
                CacheCategory.IMAGES -> "Images"
                CacheCategory.VIDEO_BUFFERS -> "Playback buffers"
                CacheCategory.P2P_TORRENT -> "P2P"
                CacheCategory.METADATA_AND_TEMP -> "HTTP and temporary files"
            }
            Row(Modifier.widthIn(max = 620.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f))
                Text("${(sizes[category] ?: 0L) / 1024} KB", color = TextSecondary)
                TextButton({ scope.launch { s.task("Unable to clear cache.") {
                    withContext(Dispatchers.IO) { s.cache.clear(category) }
                    refresh()
                } } }) { Text("Clear") }
            }
        }
    }
}
