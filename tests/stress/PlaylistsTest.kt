package com.euthopiar.desktop

import com.euthopiar.core.model.EpisodeItem
import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.MediaType
import java.nio.file.Files
import java.util.Base64
import javax.crypto.AEADBadTagException
import kotlin.test.*
import kotlinx.coroutines.*

class PlaylistsTest {
    private val dir = Files.createTempDirectory("Euthopiar 映画 ")
    private val path = dir.resolve("user_playlists.enc")
    private val secret = Base64.getEncoder().encodeToString(nonce(32))
    private fun store() = Playlists(path) { secret }
    private val series = MediaItem("seriesId", "One+Show", "", "https://example.org/art",
        type = MediaType.TV_SERIES, provider = "QA")
    private fun episode(number: Int) = EpisodeItem("id$number", "Episode $number", 1, number, "private-playback-id:$number")

    @AfterTest fun clean() { assertTrue(dir.toFile().deleteRecursively()) }

    @Test fun movieStreamPlaceholderIsNotASeriesEpisode() {
        val movie = series.copy(type = MediaType.MOVIE)
        assertEquals(movie.playlistEntry(), movie.playlistEntry(episode(1)))
        assertNull(movie.playlistEntry(episode(1)).episodeData)
    }

    @Test fun duplicateEpisodesConcurrencyAndTombstones() = runBlocking {
        val lists = store()
        lists.load()
        val id = lists.create(" First+List ", series.playlistEntry())
        val first = lists.rows.value.single()
        assertEquals("First List", first.title)
        coroutineScope {
            repeat(18) { number ->
                launch(Dispatchers.Default) { lists.add(id, series.playlistEntry(episode(number))) }
            }
        }
        lists.add(id, series.copy(posterUrl = null).playlistEntry(episode(2)))
        lists.rename(id, " New ")
        val loaded = store()
        loaded.load()
        val changed = loaded.rows.value.single()
        assertEquals("New", changed.title)
        assertEquals(19, changed.items.size)
        assertEquals(series.posterUrl, changed.items.first().posterUrl)
        assertTrue(changed.items.first().matches(episode(2)))
        assertFalse(changed.items.first().matches(episode(3)))
        assertEquals(MediaType.TV_SERIES, changed.items.first().asItem().type)
        assertTrue(changed.clientUpdatedAtMs >= first.clientUpdatedAtMs + 20)
        loaded.remove(id, changed.items.first().uniqueKey)
        loaded.delete(id)
        lists.load()
        val deleted = lists.rows.value.single()
        assertTrue(deleted.isDeleted)
        assertEquals(18, deleted.items.size)
        assertTrue(deleted.clientUpdatedAtMs > changed.clientUpdatedAtMs)
        assertFailsWith<IllegalArgumentException> { lists.add(id, series.playlistEntry()) }
        assertFalse(Files.readAllBytes(path).decodeToString().contains("private-playback-id"))
    }

    @Test fun preventWritesAfterLostKeyOrCiphertextDamage() = runBlocking {
        val original = store()
        original.load()
        original.create("Preserve this")
        val missing = Playlists(path) { null }
        assertFailsWith<IllegalStateException> { missing.load() }
        assertFailsWith<IllegalStateException> { missing.create("No overwrite") }
        val bytes = Files.readAllBytes(path)
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte()
        Files.write(path, bytes)
        assertFailsWith<AEADBadTagException> { original.load() }
        assertFailsWith<IllegalStateException> { original.create("Do not overwrite") }
        assertContentEquals(bytes, Files.readAllBytes(path))
    }
}
