package com.euthopiar.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.euthopiar.data.cache.CacheCategory
import com.euthopiar.data.tv.TvNowPlayingState
import com.euthopiar.ui.icons.LucideIcons
import com.sun.jna.Native
import java.awt.Canvas
import java.awt.BorderLayout
import javax.swing.JPanel
import kotlinx.coroutines.*

@Composable
fun Player(s: Session, selection: Selection, fullscreen: () -> Unit) {
    val canvas = remember { Canvas().apply { background = java.awt.Color.BLACK; isFocusable = false } }
    var current by remember(selection) { mutableStateOf<PlaybackState?>(null) }
    val scope = rememberCoroutineScope()
    var savedStyle by remember(selection) { mutableStateOf(s.settings.captions) }
    var preview by remember(selection, s.captionPanel) { mutableStateOf(savedStyle) }
    val requestedStyle by rememberUpdatedState(if (s.captionPanel) preview else savedStyle)
    var processedStyle by remember(selection) { mutableStateOf<CaptionPreferences?>(null) }
    var failedStyle by remember(selection) { mutableStateOf(false) }
    LaunchedEffect(selection) {
        var next: Selection? = null
        try {
            withTimeout(5000) { while (!canvas.isDisplayable) delay(25) }
            val handle = Native.getComponentID(canvas)
            val start = selection.startMs ?: s.catalog.resume(selection)
            withContext(Dispatchers.IO) {
                val source = selection.source
                BufferedEngine(s.cache) { s.platform.mediaEngine(handle) }.use { engine ->
                    if (selection.local != null) engine.play(PlaybackRequest(selection.local.toString(), positionMs = start, offline = true))
                    else engine.play(PlaybackRequest(requireNotNull(source.playableDirectUrl), source.headers, start,
                        source.externalSubtitles.firstOrNull()?.url, container = source.container))
                    SystemMedia { s.platform.integration(selection, handle) { s.commands.trySend(it).isSuccess } }.use { controls ->
                        var tick = 0
                        while (isActive && !s.stopping) {
                            val requested = requestedStyle
                            if (requested != processedStyle) {
                                failedStyle = !engine.captions(requested)
                                if (!failedStyle) {
                                    val mode = if (requested == null) "original" else "custom"
                                    System.err.println("event=caption_style_applied mode=$mode")
                                }
                                processedStyle = requested
                            }
                            when (val action = s.commands.tryReceive().getOrNull()) {
                                is Control -> engine.control(action)
                                is Adjust -> engine.adjust(action)
                                Navigate.Stop -> break
                                Navigate.Quit -> { s.exiting = true; break }
                                Navigate.Raise -> java.awt.EventQueue.invokeLater {
                                    javax.swing.SwingUtilities.getWindowAncestor(canvas)?.let { it.toFront(); it.requestFocus() }
                                }
                                Navigate.Next, Navigate.Previous -> {
                                    val episode = selection.neighbor(if (action == Navigate.Next) 1 else -1) ?: continue
                                    engine.adjust(Adjust(Parameter.Paused, 1.0))
                                    current?.let { controls.update(it.copy(paused = true)) }
                                    val streams = s.catalog.streams(s.addons, selection.item, episode)
                                    val match = streams.firstOrNull { it.addonId == source.addonId && it.quality == source.quality }
                                        ?: streams.firstOrNull { it.addonId == source.addonId } ?: streams.firstOrNull()
                                    if (match == null) {
                                        s.warning = "No direct sources for this episode. Check your addons."
                                    } else next = selection.copy(episode = episode, source = match, startMs = null)
                                    break
                                }
                                null -> Unit
                            }
                            val state = engine.poll()
                            controls.update(state)
                            if (!state.finished && state.durationMs > 0 &&
                                (current?.durationMs == 0L || current?.paused != state.paused)) {
                                s.trackers.send(selection, state, if (state.paused) "pause" else "start")
                            }
                            current = state
                            s.tvPlayback = state
                            s.receiver?.now?.value = TvNowPlayingState(!state.paused && !state.finished,
                                selection.item.id, selection.item.title, selection.episode?.title,
                                selection.episode?.seasonNumber, selection.episode?.episodeNumber,
                                state.positionMs, state.durationMs, remoteLink(selection.item.posterUrl))
                            if (state.finished) break
                            if (++tick % 50 == 0) s.catalog.record(selection, state)
                            delay(100)
                        }
                    }
                }
            }
        } catch (failure: TimeoutCancellationException) {
            s.warning = "The video surface could not start. Try again."
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (missing: LinkageError) {
            System.err.println("event=media_library_unavailable cause=${missing.javaClass.simpleName}")
            s.warning = "Install a supported libmpv runtime. On Windows set EUTHOPIAR_MPV_DIR to its folder and restart."
        } catch (failure: Exception) {
            System.err.println("event=playback_failed cause=${failure.javaClass.simpleName}")
            s.warning = "Playback failed. Check the stream and try another source."
        } finally {
            try {
                withContext(NonCancellable + Dispatchers.IO) {
                    current?.let {
                        s.catalog.record(selection, it)
                        s.trackers.send(selection, it, "stop")
                    }
                    s.cache.clear(CacheCategory.P2P_TORRENT)
                }
            } catch (failure: Exception) {
                System.err.println("event=player_cleanup_failed cause=${failure.javaClass.simpleName}")
                s.warning = "Playback ended, but progress or cache cleanup failed."
            } finally {
                s.tvPlayback = null
                s.receiver?.now?.value = TvNowPlayingState()
                val resume = !s.exiting && !s.stopping
                s.hideRemote()
                s.stopping = false
                while (s.commands.tryReceive().isSuccess) {
                    System.err.println("event=discard_stale_playback_command")
                }
                s.playing = if (resume) next else null
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(Modifier.weight(1f).fillMaxWidth()) {
            SwingPanel(modifier = Modifier.weight(1f).fillMaxHeight(), factory = {
                JPanel(BorderLayout()).apply { add(canvas, BorderLayout.CENTER) }
            })
            if (s.captionPanel) {
                CaptionPanel(preview, failedStyle && processedStyle == preview, s.hasPreferences,
                    s.busy || processedStyle != preview, { preview = it }, { s.captionPanel = false }) {
                    val choice = preview
                    scope.launch {
                        s.task("The caption style could not be saved.") {
                            if (s.hasPreferences) s.update { it.copy(captions = choice) }
                            if (s.hasPreferences) System.err.println("event=caption_preferences_saved")
                            savedStyle = choice
                            s.captionPanel = false
                        }
                    }
                }
            }
        }
        val state = current
        if (state != null && state.durationMs > 0) {
            LinearProgressIndicator({ (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
        }
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(s::back) { Icon(LucideIcons.ArrowBack, "Back") }
            Text(selection.item.title, Modifier.weight(1f), maxLines = 1)
            for ((action, label) in listOf(Control.Back to "−10s", Control.Pause to if (state?.paused == true) "Play" else "Pause",
                Control.Forward to "+10s", Control.Audio to "Audio", Control.Subtitle to "Subtitles")) {
                TextButton({ s.commands.trySend(action) }) { Text(label) }
            }
            TextButton({ s.captionPanel = !s.captionPanel }) { Text("Style") }
            if (selection.neighbor(1) != null) {
                TextButton({ s.commands.trySend(Navigate.Next) }) { Text("Next episode") }
            }
            if (s.tvAllowed) IconButton({
                s.prepareHandoff(selection.item, selection.episode, selection.source.takeIf { selection.local == null },
                    current?.positionMs ?: 0, current?.durationMs ?: 0)
            }) { Icon(LucideIcons.Tv, "Continue on TV") }
            IconButton(fullscreen) { Icon(LucideIcons.Fullscreen, "Fullscreen") }
        }
    }
}
