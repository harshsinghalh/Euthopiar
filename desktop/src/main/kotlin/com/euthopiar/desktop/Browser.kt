package com.euthopiar.desktop

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.euthopiar.core.model.*
import com.euthopiar.download.DownloadState
import com.euthopiar.data.preferences.CardScaleMode
import com.euthopiar.ui.components.CardDimensions
import com.euthopiar.ui.icons.LucideIcons
import com.euthopiar.ui.theme.*
import kotlinx.coroutines.*
import org.jetbrains.skia.Image as SkiaImage

@Composable
fun Browser(s: Session) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!s.unlocked) s.task("Could not open secure settings. Unlock the system keyring and try again.") { s.open() }
        started = true
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("EUTHOPIAR", fontWeight = FontWeight.Bold, letterSpacing = 4.sp, fontSize = 18.sp)
            if (s.tvAllowed) IconButton({ s.showRemote() }, enabled = !s.busy) {
                Icon(LucideIcons.Tv, "TV Companion", tint = if (s.receiver != null) Accent else TextSecondary)
            }
            Spacer(Modifier.weight(1f))
            for (page in Page.entries) {
                if (s.unlocked && ((page == Page.Settings && !s.hasPreferences) ||
                    (page == Page.Library && s.profile.guest))) continue
                val active = page == s.page && s.selected == null
                TextButton({ s.navigate(page) }, colors = ButtonDefaults.textButtonColors(
                    containerColor = if (active) TextPrimary else Color.Transparent,
                    contentColor = if (active) Background else TextSecondary
                )) {
                    if (page == Page.Search) Icon(LucideIcons.Search, null, Modifier.size(17.dp))
                    Text(page.name, Modifier.padding(horizontal = 6.dp), color = LocalContentColor.current)
                }
            }
            if (s.unlocked) ProfileButton(s)
        }
        if (s.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Accent)
        if (s.unlocked && s.hasPreferences) CastBar(s)
        s.warning?.let { message ->
            Row(Modifier.fillMaxWidth().background(SurfaceMid).padding(horizontal = 32.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(message, Modifier.weight(1f))
                IconButton({ s.warning = null }) { Icon(LucideIcons.Close, "Dismiss") }
            }
        }
        val item = s.selected
        when {
            !s.unlocked && started -> Preferences(s)
            !s.unlocked -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            item != null -> Details(s, item)
            s.page == Page.Settings && s.hasPreferences -> Preferences(s)
            s.page == Page.Library -> Library(s)
            s.addons.isEmpty() && s.hasPreferences -> Preferences(s)
            s.addons.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text("Ask the Master profile to configure eligible addons in Settings.", color = TextSecondary)
            }
            else -> Discover(s)
        }
    }
}

@Composable
private fun Discover(s: Session) {
    var query by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("") }
    var type by remember { mutableStateOf<MediaType?>(null) }
    var rows by remember { mutableStateOf<List<Shelf>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    val search = s.page == Page.Search
    LaunchedEffect(search, s.remoteSearch) {
        if (search) s.remoteSearch?.let { query = it; s.remoteSearch = null }
    }
    DisposableEffect(search, s.receiver) {
        val receiver = s.receiver
        if (search) receiver?.now?.value = com.euthopiar.data.tv.TvNowPlayingState(
            activeInputFocused = true, currentInputHint = "Search titles")
        onDispose { if (search) receiver?.now?.value = com.euthopiar.data.tv.TvNowPlayingState() }
    }
    val filter = if (search) query.trim() else ""
    LaunchedEffect(filter, search, s.addons) {
        loading = true
        try {
            if (filter.isNotEmpty()) delay(300)
            rows = s.catalog.rows(s.addons, filter)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            rows = emptyList()
            s.warning = "Could not load catalogs. Check your connection and addon settings."
            System.err.println("event=catalog_error cause=${failure.javaClass.simpleName}")
        } finally {
            loading = false
        }
    }
    val visible = remember(rows, year, genre, type, search, s.settings.classifications) {
        rows.map { shelf ->
            shelf.copy(items = shelf.items.filter {
                s.permitted(it) && (type == null || it.type == type) && (!search || (
                    (year.isBlank() || it.year?.toString() == year) &&
                    (genre.isBlank() || it.genres.any { label -> label.contains(genre, true) })
                ))
            })
        }.filter { it.items.isNotEmpty() }
    }
    if (search) {
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { focus.requestFocus() }
        Row(Modifier.fillMaxWidth().padding(horizontal = 32.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(query, { query = it }, Modifier.weight(2f).focusRequester(focus),
                label = { Text("Search titles") }, singleLine = true, shape = ShapeM)
            OutlinedTextField(genre, { genre = it }, Modifier.weight(1f), label = { Text("Genre") }, singleLine = true)
            OutlinedTextField(year, { year = it.filter(Char::isDigit).take(4) }, Modifier.width(100.dp),
                label = { Text("Year") }, singleLine = true)
        }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
        if (!search && visible.isNotEmpty()) {
            item { Hero(s, visible.first().items.first()) }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.Center) {
                for ((label, kind) in listOf("All" to null, "Movies" to MediaType.MOVIE, "TV series" to MediaType.TV_SERIES,
                    "Anime" to MediaType.ANIME, "Live TV" to MediaType.LIVE_TV)) {
                    if (s.profile.kids && kind == MediaType.LIVE_TV) continue
                    TextButton({ type = kind }) { Text(label, color = if (kind == type) TextPrimary else TextTertiary) }
                }
            }
        }
        if (!search && !s.profile.guest) item { ContinueWatching(s) }
        if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = Accent) }
        if (!loading && visible.isEmpty()) item {
            Text("No titles matched. Try a different filter or catalog.", Modifier.padding(32.dp), style = AppTypography.bodyLarge)
        }
        items(visible) { ShelfRow(s, it) }
    }
}

@Composable
private fun ContinueWatching(s: Session) {
    val source = remember { s.catalog.db.playbackHistoryDao().observeAllContinueWatching(s.profileId) }
    val rows by source.collectAsState(emptyList())
    val allowed = rows.mapNotNull { s.libraryItem(it.asItem()) }
    if (allowed.isNotEmpty()) ShelfRow(s, Shelf("Continue watching", allowed),
        rows.associate { it.mediaId to (it.currentPositionMs.toFloat() / it.durationMs.coerceAtLeast(1)).coerceIn(0f, 1f) })
}

@Composable
private fun Library(s: Session) {
    val source = remember { s.catalog.db.watchlistDao().observeWatchlist(s.profileId) }
    val saved by source.collectAsState(emptyList())
    val lists by s.playlists.rows.collectAsState()
    val downloads = s.settings.downloads.filter { s.permitted(it.item) }
    val watchlist = saved.mapNotNull { s.libraryItem(it.asItem()) }
    LazyColumn(Modifier.fillMaxSize()) {
        item { ContinueWatching(s) }
        if (downloads.isNotEmpty()) {
            item { Text("Downloads", Modifier.padding(32.dp), style = AppTypography.titleLarge) }
            items(downloads, key = { it.file.id }) { DownloadRow(s, it) }
        }
        item {
            if (watchlist.isEmpty()) Text("Your watchlist is empty.", Modifier.padding(32.dp), style = AppTypography.titleLarge)
            else ShelfRow(s, Shelf("Watchlist", watchlist))
        }
        item { PlaylistHeader(s) }
        items(lists.filterNot { it.isDeleted }.sortedWith(
            compareByDescending<com.euthopiar.data.repository.Playlist> { it.lastPlayedAt }.thenByDescending { it.createdAt }
        ), key = { "playlist-" + it.id }) { PlaylistRow(s, it) }
    }
}

@Composable
private fun ShelfRow(s: Session, shelf: Shelf, progress: Map<String, Float> = emptyMap()) {
    val scale = CardScaleMode.fromId(s.settings.scale)
    Column(Modifier.padding(bottom = 24.dp)) {
        Row(Modifier.padding(start = 32.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(4.dp, 24.dp).background(Accent, ShapeFull))
            Text(shelf.name, Modifier.padding(start = 10.dp), style = AppTypography.titleLarge)
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 32.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(CardDimensions.posterGap(scale))) {
            items(shelf.items) { item ->
                val interaction = remember { MutableInteractionSource() }
                val hover by interaction.collectIsHoveredAsState()
                val factor by animateFloatAsState(if (hover) 1.04f else 1f, spring(0.85f, 460f))
                Column(Modifier.width(CardDimensions.verticalWidth(scale)).scale(factor)
                    .hoverable(interaction).clickable { s.selected = item }) {
                    Artwork(s, item.posterUrl, Modifier.fillMaxWidth().aspectRatio(2f / 3).clip(ShapeCard).background(SurfaceMid))
                    progress[item.id]?.let { value ->
                        LinearProgressIndicator({ value }, Modifier.fillMaxWidth(), color = Accent)
                    }
                    Text(item.title, Modifier.padding(top = 10.dp), style = AppTypography.titleSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(listOfNotNull(item.year?.toString(), item.rating?.let { "IMDb $it" }).joinToString("   ·   "),
                        style = AppTypography.bodySmall, color = TextSecondary)
                }
            }
        }
    }
}

@Composable
fun Hero(s: Session, item: MediaItem, detail: MediaDetail? = null, episode: EpisodeItem? = null) {
    val scope = rememberCoroutineScope()
    val saved by remember(item.id) { s.catalog.db.watchlistDao().isWatchlisted(item.id, s.profileId) }.collectAsState(false)
    Box(Modifier.fillMaxWidth().height(386.dp)) {
        Artwork(s, detail?.backdropUrl ?: item.backdropUrl ?: item.posterUrl, Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Background, Color.Transparent)))
            .background(Brush.verticalGradient(listOf(Color.Transparent, Background))))
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 36.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(item.title, style = AppTypography.displayHero, maxLines = 2)
            Text(listOfNotNull(item.year?.toString(), item.resourceType().uppercase(), item.contentRating,
                (detail?.rating ?: item.rating)?.let { "IMDb $it/10" },
                (detail?.rottenTomatoesRating ?: item.rottenTomatoesRating)?.let { "RT $it" }).joinToString("    ·    "))
            detail?.synopsis?.let { Text(it, Modifier.widthIn(max = 720.dp), maxLines = 4, overflow = TextOverflow.Ellipsis) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (s.selected == null) Button({ s.selected = item }) {
                    Icon(LucideIcons.Info, null)
                    Text("Details", Modifier.padding(horizontal = 18.dp), color = LocalContentColor.current)
                }
                if (!s.profile.guest) OutlinedButton({
                    scope.launch { s.task("Could not change the watchlist.") {
                        s.rememberRating(item)
                        s.catalog.toggle(item)
                    } }
                }) {
                    Icon(if (saved) LucideIcons.Check else LucideIcons.Plus, null)
                    Text(if (saved) "Saved" else "Watchlist", Modifier.padding(start = 8.dp))
                }
                PlaylistMenu(s, item.playlistEntry(), item)
                if (s.tvAllowed && s.selected != null) {
                    OutlinedButton({
                        scope.launch {
                            s.prepareDetailsHandoff(item, episode, null)
                        }
                    }) { Text("Play on TV") }
                }
            }
        }
    }
}

@Composable
internal fun Artwork(s: Session, url: String?, modifier: Modifier) {
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, url) {
        value = null
        if (url == null) return@produceState
        value = withContext(Dispatchers.IO) {
            try {
                val cached = if (s.profile.guest) null else s.cache.readImage(url)
                fun decode(bytes: ByteArray) = SkiaImage.makeFromEncoded(bytes).use {
                    require(it.width.toLong() * it.height <= 24_000_000L)
                    it.toComposeImageBitmap()
                }
                if (cached != null) {
                    try {
                        return@withContext decode(cached)
                    } catch (failure: Exception) {
                        System.err.println("event=poster_corrupt cause=" + failure.javaClass.simpleName)
                        s.cache.forgetImage(url)
                    }
                }
                val bytes = s.catalog.transport.bytes(url)
                val decoded = decode(bytes)
                if (!s.profile.guest) s.cache.putImage(url, bytes)
                decoded
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                System.err.println("event=poster_unavailable cause=${failure.javaClass.simpleName}")
                null
            }
        }
    }
    val image = bitmap
    if (image != null) Image(image, null, modifier, contentScale = ContentScale.Crop)
    else Box(modifier, Alignment.Center) { Icon(LucideIcons.Film, null, tint = TextTertiary) }
}

@Composable
private fun DownloadRow(s: Session, task: Transfer) {
    val file = task.file
    val id = file.id
    val progress by s.downloads.progress.collectAsState()
    val scope = rememberCoroutineScope()
    val completed = file.state == DownloadState.COMPLETED
    Row(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f)) {
            Text(listOfNotNull(file.title, file.subtitle).distinct().joinToString("   ·   "), style = AppTypography.titleSmall)
            Text(file.failureReason ?: file.state.name.lowercase().replaceFirstChar(Char::uppercase), color = TextSecondary)
            if (!completed) LinearProgressIndicator({ progress[id] ?: 0f }, Modifier.fillMaxWidth().padding(top = 6.dp))
        }
        when (file.state) {
            DownloadState.COMPLETED -> OutlinedButton({ s.downloads.play(task) }) { Text("Play offline") }
            DownloadState.DOWNLOADING, DownloadState.QUEUED -> TextButton({
                scope.launch { s.task("Could not pause the download.") { s.downloads.pause(id) } }
            }) { Text("Pause") }
            DownloadState.FAILED, DownloadState.PAUSED -> if (file.streamUrl.isNotBlank()) TextButton({
                scope.launch { s.task("Could not resume the download.") { s.downloads.resume(id) } }
            }) { Text("Resume") }
        }
        TextButton({
            scope.launch { s.task("Could not remove the file. Try again.") { s.downloads.delete(id) } }
        }) { Text(if (completed) "Delete" else "Cancel") }
    }
}
