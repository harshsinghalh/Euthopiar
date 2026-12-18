package com.euthopiar.desktop

import com.euthopiar.core.model.MediaType
import com.euthopiar.core.sync.simkl.*
import com.euthopiar.core.sync.trakt.*
import java.awt.Desktop
import java.net.URI
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel

enum class Tracker { Trakt, Simkl }

class Trackers(private val session: Session) : AutoCloseable {
    private val trakt = TraktClient()
    private val simkl = SimklClient()
    private val rotation = TokenRotation(
        current = { session.settings.trakt },
        refresh = { token ->
            val next = trakt.refreshToken(token.refreshToken, requireNotNull(session.settings.redirect)).getOrThrow()
            require(next.accessToken.isNotBlank())
            next.copy(refreshToken = next.refreshToken.ifBlank { token.refreshToken })
        },
        persist = { expected, token ->
            session.update {
                check(it.trakt == expected) { "Account changed during refresh" }
                it.copy(trakt = token)
            }
        }
    )

    suspend fun connect(kind: Tracker) = withContext(Dispatchers.IO) {
        OAuthReceiver().use { receiver ->
            val url = when (kind) {
                Tracker.Trakt -> {
                    require(TraktClient.DEFAULT_CLIENT_ID.isNotBlank())
                    trakt.getAuthorizationUrl(receiver.redirect, receiver.state)
                }
                Tracker.Simkl -> {
                    require(SimklClient.DEFAULT_CLIENT_ID.isNotBlank())
                    simkl.getAuthorizationUrl(receiver.redirect, receiver.state)
                }
            }
            Desktop.getDesktop().browse(URI(url))
            val code = receiver.receive()
            when (kind) {
                Tracker.Trakt -> {
                    val token = trakt.exchangeCodeForToken(code, receiver.redirect).getOrThrow()
                    require(token.accessToken.isNotBlank())
                    session.update { it.copy(trakt = token, redirect = receiver.redirect) }
                }
                Tracker.Simkl -> {
                    val token = simkl.exchangeCodeForToken(code, receiver.redirect).getOrThrow()
                    require(token.accessToken.isNotBlank())
                    session.update { it.copy(simkl = token) }
                }
            }
        }
    }

    private data class Update(val selection: Selection, val playback: PlaybackState, val action: String)
    private val updates = Channel<Update>(32)
    private val worker = CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        for (update in updates) {
            for (kind in Tracker.entries) {
                try {
                    submit(update, kind)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    System.err.println("event=scrobble_failed tracker=$kind cause=${failure.javaClass.simpleName}")
                    session.warning = "$kind could not receive the playback update."
                }
            }
        }
    }

    fun send(selection: Selection, playback: PlaybackState, action: String) {
        if (!session.hasPreferences || playback.durationMs <= 0 || (session.settings.simkl == null && session.settings.trakt == null)) return
        if (updates.trySend(Update(selection, playback, action)).isFailure) {
            session.warning = "The tracker queue is full. Local progress is still saved."
        }
    }

    private suspend fun submit(update: Update, kind: Tracker) {
        val (selection, state, action) = update
        val item = selection.item
        val isMovie = item.type == MediaType.MOVIE
        val ep = selection.episode
        if (item.type == MediaType.LIVE_TV || (!isMovie && ep == null)) return
        val imdb = item.id.takeIf { it.matches(Regex("tt[0-9]+")) }
        val tmdb = item.id.takeIf { it.startsWith("tmdb:") }?.substringAfter(':')?.toLongOrNull()
        if (imdb == null && tmdb == null) return
        val percent = (state.positionMs * 100f / state.durationMs).coerceIn(0f, 100f)
        when (kind) {
            Tracker.Trakt -> {
                val token = session.settings.trakt ?: return
                val ids = TraktIds(imdb = imdb, tmdb = tmdb)
                val payload = if (isMovie) TraktScrobbleBody(movie = TraktMovie(item.title, item.year, ids), progress = percent)
                else TraktScrobbleBody(show = TraktShow(item.title, item.year, ids), progress = percent,
                    episode = TraktEpisode(requireNotNull(ep).seasonNumber, ep.episodeNumber))
                val response = trakt.scrobble(action, token.accessToken, payload)
                val result = if (response.exceptionOrNull()?.message?.contains("HTTP 401") == true) {
                    val renewed = rotation.rotate(token)
                    trakt.scrobble(action, renewed.accessToken, payload).getOrThrow()
                } else response.getOrThrow()
                check(result.action != null || result.id != null || result.progress != null)
            }
            Tracker.Simkl -> {
                val token = session.settings.simkl ?: return
                val target = SimklScrobbleItem(item.title, item.year, SimklIds(imdb = imdb, tmdb = tmdb))
                val payload = if (isMovie) SimklScrobblePayload(movie = target, progress = percent)
                else SimklScrobblePayload(show = target, progress = percent,
                    episode = SimklEpisodeItem(requireNotNull(ep).seasonNumber, ep.episodeNumber))
                check(simkl.scrobble(action, token.accessToken, payload).getOrThrow())
            }
        }
    }

    override fun close() {
        updates.close()
        runBlocking {
            if (withTimeoutOrNull(4000) { worker.join() } == null) {
                System.err.println("event=scrobble_shutdown_timeout")
                worker.cancel()
            }
        }
    }
}
