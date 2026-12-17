package com.euthopiar.desktop

import com.euthopiar.core.model.EpisodeItem
import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.MediaType
import com.euthopiar.data.repository.Playlist
import com.euthopiar.data.repository.PlaylistItem
import java.nio.file.Path
import java.util.Base64
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

fun MediaItem.playlistEntry(selected: EpisodeItem? = null): PlaylistItem {
    // Stremio models a movie as a synthetic single episode for stream resolution.
    val episode = selected?.takeIf { type == MediaType.TV_SERIES || type == MediaType.ANIME }
    return PlaylistItem(
        id, title.replace('+', ' ').trim(), posterUrl, backdropUrl,
        type == MediaType.TV_SERIES || episode != null, year, provider = provider,
        seasonNumber = episode?.seasonNumber, episodeNumber = episode?.episodeNumber,
        episodeTitle = episode?.title?.replace('+', ' ')?.trim(), episodeData = episode?.data
    )
}

fun PlaylistItem.asItem() = MediaItem(mediaId, title, "", posterUrl, backdropUrl,
    if (isTvSeries) MediaType.TV_SERIES else MediaType.MOVIE, year, provider = provider)

fun PlaylistItem.matches(episode: EpisodeItem) = if (episodeData != null) episodeData == episode.data
    else episode.seasonNumber == seasonNumber && episode.episodeNumber == episodeNumber

/** The vault holds only the key. Keep episode payloads and signed artwork URLs off the plaintext filesystem. */
class Playlists(private val path: Path, private val key: suspend (create: Boolean) -> String?) {
    private val mutex = Mutex()
    private val json = Json { encodeDefaults = true }
    private val state = MutableStateFlow<List<Playlist>>(emptyList())
    val rows = state.asStateFlow()
    private var loaded = false
    private val limit = 32 * 1024 * 1024

    private fun cipher(secret: String, iv: ByteArray, mode: Int): Cipher {
        val bytes = Base64.getDecoder().decode(secret)
        return try {
            require(bytes.size == 32)
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(mode, SecretKeySpec(bytes, "AES"), GCMParameterSpec(128, iv))
                updateAAD("com.euthopiar.playlists.v1".encodeToByteArray())
            }
        } finally {
            bytes.fill(0)
        }
    }

    suspend fun load() = mutex.withLock {
        loaded = false
        val bytes = withContext(Dispatchers.IO) { readSecret(path, limit) }
        if (bytes != null) {
            val secret = checkNotNull(key(false))
            state.value = withContext(Dispatchers.IO) {
                require(bytes.size >= 29 && bytes.first() == 1.toByte())
                val plaintext = cipher(secret, bytes.copyOfRange(1, 13), Cipher.DECRYPT_MODE)
                    .doFinal(bytes, 13, bytes.size - 13)
                json.decodeFromString<List<Playlist>>(plaintext.decodeToString(throwOnInvalidSequence = true))
            }
        } else state.value = emptyList()
        loaded = true
    }

    private suspend fun update(change: (List<Playlist>) -> List<Playlist>) = mutex.withLock {
        check(loaded) { "Playlists must be decrypted before writing." }
        val result = change(state.value)
        val secret = checkNotNull(key(true))
        withContext(NonCancellable + Dispatchers.IO) {
            val iv = nonce(12)
            val data = cipher(secret, iv, Cipher.ENCRYPT_MODE).doFinal(json.encodeToString(result).encodeToByteArray())
            atomicSecret(path, byteArrayOf(1) + iv + data, limit)
            state.value = result
        }
    }

    private fun title(name: String) = name.replace('+', ' ').trim().ifBlank { "New Playlist" }

    suspend fun create(name: String, item: PlaylistItem? = null): String {
        val id = UUID.randomUUID().toString()
        update { listOf(Playlist(id, title(name), listOfNotNull(item))) + it }
        return id
    }

    private suspend fun edit(id: String, change: (Playlist) -> Playlist) = update { all ->
        val current = all.single { it.id == id }
        require(!current.isDeleted && !current.isSystem)
        val next = change(current).copy(clientUpdatedAtMs = maxOf(
            System.currentTimeMillis(), Math.incrementExact(current.clientUpdatedAtMs)
        ))
        all.map { if (it.id == id) next else it }
    }

    suspend fun rename(id: String, name: String) = edit(id) { it.copy(title = title(name)) }
    suspend fun delete(id: String) = edit(id) { it.copy(isDeleted = true) }
    suspend fun remove(id: String, uniqueKey: String) = edit(id) { playlist ->
        playlist.copy(items = playlist.items.filterNot { it.uniqueKey == uniqueKey })
    }
    suspend fun add(id: String, item: PlaylistItem) = edit(id) { playlist ->
        val previous = playlist.items.find { it.uniqueKey == item.uniqueKey }
        val merged = item.copy(posterUrl = item.posterUrl ?: previous?.posterUrl,
            backdropUrl = item.backdropUrl ?: previous?.backdropUrl)
        playlist.copy(items = listOf(merged) + playlist.items.filterNot { it.uniqueKey == item.uniqueKey })
    }
}
