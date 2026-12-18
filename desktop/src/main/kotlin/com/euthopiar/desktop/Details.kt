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
import com.euthopiar.core.debrid.DebridProviderType
import com.euthopiar.core.model.*
import com.euthopiar.core.streams.StreamItem
import com.euthopiar.data.cache.CacheCategory
import com.euthopiar.data.preferences.CardScaleMode
import com.euthopiar.ui.icons.LucideIcons
import com.euthopiar.ui.theme.*
import kotlinx.coroutines.*

@Composable
fun Details(s: Session, item: MediaItem) {
    val custom = s.settings.customPlayer
    val players by produceState<List<ExternalPlayer>>(emptyList(), custom) {
        if (!s.hasPreferences) return@produceState
        try {
            value = withContext(Dispatchers.IO) {
                (listOfNotNull(custom) + s.playerLocator.discover()).distinctBy { it.executable }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            System.err.println("event=player_discovery_failed cause=${failure.javaClass.simpleName}")
            value = listOfNotNull(custom)
            s.warning = "Automatic player detection failed. You can choose a player in Settings."
        }
    }
    var detail by remember(item) { mutableStateOf<MediaDetail?>(null) }
    var episode by remember(item) { mutableStateOf<EpisodeItem?>(null) }
    var streams by remember(item) { mutableStateOf<List<StreamItem>>(emptyList()) }
    var casting by remember(item) { mutableStateOf<Selection?>(null) }
    casting?.let { CastPicker(s, it) { casting = null } }
    var season by remember(item) { mutableStateOf(1) }
    var loaded by remember(item) { mutableStateOf(false) }
    var fetching by remember(item) { mutableStateOf(false) }
    LaunchedEffect(item) {
        try {
            val result = s.catalog.detail(s.addons, item)
            if (s.profile.kids) s.rememberRating(item)
            detail = result
            val requested = s.requestedEpisode?.takeIf { it.mediaId == item.id }
            episode = if (requested != null) result?.episodes?.firstOrNull { requested.matches(it) }
                else result?.episodes?.firstOrNull()
            if (requested != null && episode == null) s.warning = "This episode is no longer available from your addons."
            season = episode?.seasonNumber ?: 1
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            if (s.profile.kids) {
                if (failure is RestrictedTitle) {
                    s.task("Could not update content restrictions.") { s.rememberRating(item, blocked = true) }
                }
                s.warning = "This title cannot be verified for Kids."
                s.selected = null
                return@LaunchedEffect
            }
            s.warning = "Metadata is unavailable. Checking direct streams."
        }
        loaded = true
    }
    LaunchedEffect(loaded, episode) {
        if (!loaded || (episode == null && s.requestedEpisode?.mediaId == item.id)) return@LaunchedEffect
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
    val scope = rememberCoroutineScope()
    if (s.profile.kids && !loaded) {
        Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val media = detail
    val episodes = media?.episodes.orEmpty()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Box {
                Hero(s, item, media, episode)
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
        episode?.let { ep ->
            val entry = item.playlistEntry(ep)
            if (entry.episodeData != null) item {
                Box(Modifier.padding(start = 36.dp)) { PlaylistMenu(s, entry, item) }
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
            Surface(onClick = { s.playing = Selection(item, episode, source, episodes = episodes) },
                Modifier.fillMaxWidth().padding(horizontal = 36.dp), shape = ShapeM, color = SurfaceMid) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(LucideIcons.Play, "Play")
                    Text(listOfNotNull(source.addonName, source.streamLabel, source.quality, source.container.name)
                        .joinToString("   ·   "), Modifier.weight(1f).padding(start = 18.dp))
                    val selection = Selection(item, episode, source)
                    if (s.tvAllowed && s.settings.pairedTv != null) {
                        IconButton({
                            scope.launch {
                                s.prepareDetailsHandoff(item, selection.episode, source)
                            }
                        }) { Icon(LucideIcons.Tv, "Send this source to TV") }
                    }
                    if (s.canCast(selection)) {
                        TextButton({ casting = selection }, enabled = !s.busy) { Text("Cast") }
                    }
                    if (players.isNotEmpty()) ExternalMenu(s, players, selection)
                    if (!s.profile.guest && source.downloadable()) TextButton({
                        scope.launch { s.task("Could not add this download.") { s.downloads.add(Selection(item, episode, source)) } }
                    }) { Text("Download") }
                }
            }
            val key = s.settings.debrid[DebridProviderType.REAL_DEBRID]
            if (key != null && s.settings.importedDebridEnabled) {
                TextButton({
                    scope.launch {
                        s.task("Real-Debrid could not resolve this link.") {
                            val direct = s.debrid.resolveStream(DebridProviderType.REAL_DEBRID, key,
                                requireNotNull(source.playableDirectUrl)).getOrThrow()
                            if (s.selected == item) {
                                s.playing = Selection(item, episode, source.copy(url = direct.url, headers = direct.headers), episodes = episodes)
                            }
                        }
                    }
                }, Modifier.padding(start = 36.dp)) { Text("Open through Real-Debrid") }
            }
        }
    }
}

@Composable
private fun Integrations(s: Session) {
    val scope = rememberCoroutineScope()
    val apiKey = remember { TextFieldState() }
    var provider by remember { mutableStateOf(DebridProviderType.REAL_DEBRID) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Playback tracking", style = AppTypography.titleLarge)
        Text("Connect an account to share playback activity for matching IMDb and TMDB titles.", color = TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (kind in Tracker.entries) {
                val linked = if (kind == Tracker.Trakt) s.settings.trakt != null else s.settings.simkl != null
                OutlinedButton({
                    scope.launch {
                        s.task("Check the $kind client ID and registered loopback redirect, then try again.") {
                            if (!linked) s.trackers.connect(kind)
                            else s.update { if (kind == Tracker.Trakt) it.copy(trakt = null, redirect = null) else it.copy(simkl = null) }
                        }
                    }
                }, enabled = !s.busy) { Text(if (linked) "Disconnect $kind" else "Connect $kind") }
            }
        }
        Text("Debrid accounts", style = AppTypography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (kind in DebridProviderType.entries.filter { it != DebridProviderType.NONE }) {
                FilterChip(kind == provider, { provider = kind; apiKey.clearText() }, { Text(kind.displayName) }, enabled = !s.busy)
            }
        }
        if (provider in s.settings.debrid) {
            TextButton({
                scope.launch { s.task("Could not remove account.") { s.update { it.copy(debrid = it.debrid - provider) } } }
            }, enabled = !s.busy) { Text("Remove verified account") }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedSecureTextField(apiKey, label = { Text("API key") })
                Button({
                    scope.launch {
                        s.task("Could not verify the account or save its key.") {
                            val value = apiKey.text.toString().trim()
                            check(s.debrid.verifyAccount(provider, value).getOrThrow().provider.isNotBlank())
                            s.update { it.copy(debrid = it.debrid + (provider to value), importedDebridEnabled = true) }
                            apiKey.clearText()
                        }
                    }
                }, enabled = apiKey.text.isNotBlank() && !s.busy) { Text("Verify and save", color = LocalContentColor.current) }
            }
        }
    }
}

private fun cacheSize(bytes: Long) = when {
    bytes < 1024L -> "$bytes B"
    bytes < (1L shl 20) -> "${bytes / 1024} KB"
    else -> "${bytes / (1L shl 20)} MB"
}

@Composable
fun Preferences(s: Session) {
    val scope = rememberCoroutineScope()
    val password = remember { TextFieldState() }
    val manifest = remember { TextFieldState() }
    var sizes by remember { mutableStateOf<Map<CacheCategory, Long>>(emptyMap()) }
    var result by remember { mutableStateOf<String?>(null) }
    var emergency by remember { mutableStateOf(false) }
    suspend fun refresh() {
        val (measured, low) = withContext(Dispatchers.IO) {
            s.cache.breakdown() to s.cache.lowStorage()
        }
        sizes = measured
        emergency = low
    }
    fun cleanup(mb: Int = s.settings.maxMb, days: Int = s.settings.days) {
        scope.launch {
            s.task("Could not finish cache cleanup. Check storage permissions and try again.") {
                if (mb != s.settings.maxMb || days != s.settings.days) s.update { it.copy(maxMb = mb, days = days) }
                val report = withContext(Dispatchers.IO) { s.cache.maintain(mb, days) }
                result = "Freed " + cacheSize(report.reclaimedBytes) + " from " + report.deletedFilesCount + " files"
                refresh()
            }
        }
    }
    LaunchedEffect(s.unlocked, s.gated) {
        if (s.unlocked && !s.gated) {
            try {
                refresh()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                System.err.println("event=cache_inspect_failed cause=" + failure.javaClass.simpleName)
                result = "Storage unavailable. Check folder permissions and try again."
            }
        }
    }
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
                    Text("Unlock settings", color = LocalContentColor.current)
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
                    }, enabled = !s.busy && manifest.text.isNotBlank()) { Text("Add to library", color = LocalContentColor.current) }
                }
            }
            items(s.settings.addons) { url ->
                val addon = s.addons.find { it.manifestUrl == url }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(addon?.displayTitle ?: "Unavailable addon · ${checkedUrl(url).host}")
                    TextButton({ scope.launch { s.task("Could not save changes.") { s.remove(url) } } }) { Text("Remove") }
                }
            }
            if (s.canManage) item {
                OutlinedButton(s::manage, enabled = !s.busy) { Text("Manage profiles") }
            }
            item { Integrations(s) }
            item { ExternalPlayerSettings(s) }
            item { Updates(s) }
            item {
                Text("Card size", style = AppTypography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (mode in CardScaleMode.entries.reversed()) {
                        FilterChip(mode.id == s.settings.scale, {
                            scope.launch { s.task("Could not save card size.") { s.update { it.copy(scale = mode.id) } } }
                        }, { Text(mode.id.replaceFirstChar { it.uppercase() }) })
                    }
                }
            }
            item {
                Row(Modifier.widthIn(max = 620.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Smart cache", Modifier.weight(1f), style = AppTypography.titleLarge)
                    Text(cacheSize(sizes.values.sum()), color = TextSecondary)
                }
                Text("Automatic cleanup keeps images for at least 14 days unless space is needed. Downloads are kept separately.",
                    Modifier.widthIn(max = 620.dp), style = AppTypography.bodyMedium, color = TextSecondary)
                if (emergency) Text("Less than 512 MB free. Cache writes are paused and the size limit is reduced.",
                    color = GoldAccent)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (limit in listOf(250, 500, 1024, 2048)) {
                        FilterChip(limit == s.settings.maxMb, {
                            cleanup(mb = limit)
                        }, { Text(if (limit < 1024) "$limit MB" else "${limit / 1024} GB") })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (days in listOf(3, 7, 14, 30)) {
                        FilterChip(days == s.settings.days, {
                            cleanup(days = days)
                        }, { Text("$days days") })
                    }
                }
            }
        }
        if (s.unlocked && !s.gated) item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedButton({ cleanup() }, enabled = !s.busy) { Text("Clean up now") }
                result?.let { Text(it, style = AppTypography.bodyMedium, color = TextSecondary) }
            }
        }
        if (s.unlocked && !s.gated) items(CacheCategory.entries) { category ->
            val name = when (category) {
                CacheCategory.IMAGES -> "Images"
                CacheCategory.VIDEO_BUFFERS -> "Playback buffers"
                CacheCategory.P2P_TORRENT -> "P2P"
                CacheCategory.METADATA_AND_TEMP -> "HTTP and temporary files"
            }
            Row(Modifier.widthIn(max = 620.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f))
                Text(cacheSize(sizes[category] ?: 0L), color = TextSecondary)
                TextButton({ scope.launch { s.task("Unable to clear cache.") {
                    withContext(Dispatchers.IO) { s.cache.clear(category) }
                    refresh()
                    result = "Cleared $name"
                } } }) { Text("Clear") }
            }
        }
    }
}
