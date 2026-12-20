package com.euthopiar.desktop

import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.MediaType
import com.euthopiar.core.streams.StreamItem
import com.euthopiar.data.local.PlaybackHistoryEntity
import com.euthopiar.data.profile.ProfileType.*
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.Json

class ProfilesTest {
    private val root = Files.createTempDirectory("Euthopiar-家庭-")
    private val paths = AppPaths(root.resolve("config"), root.resolve("data"), root.resolve("cache")).prepare()
    private val file = paths.config.resolve("preferences.enc")
    private val title = MediaItem("tt001", "A movie", "", null, type = MediaType.MOVIE, contentRating = "G")
    private val master = ProfileDraft("Primary", ADMIN, "default1", "0412")
    private val kid = ProfileDraft("Junior", KIDS, "default4")
    private fun password() = "temporary-test-profile".toCharArray()
    private fun vault() = EncryptedVault(file, password())

    @AfterTest fun clean() = assertTrue(root.toFile().deleteRecursively())

    @Test fun captionsBelongToTheirProfileAcrossRestart() = runBlocking {
        val chosen = CaptionPreferences(fontSizeSp = 23, color = "WARM_CREAM")
        val id = Profiles().use { store ->
            store.open(vault())
            store.save(PRIMARY_ID, PRIMARY_ID, master)
            store.persist(PRIMARY_ID, store.settings(PRIMARY_ID).copy(captions = chosen))
            store.save(PRIMARY_ID, null, kid)
        }
        assertFalse(Files.readAllBytes(file).decodeToString().contains("WARM_CREAM"))
        Profiles().use { store ->
            store.open(vault())
            assertEquals(chosen, store.settings(PRIMARY_ID).captions)
            assertNull(store.settings(id).captions)
        }
    }

    @Test fun keepLegacyLibraryPinsAndTombstonesThroughRestart() = runBlocking {
        var time = 1_000L
        val old = Settings(scale = "compact", playlistKey = "preserve", addons = listOf("https://example.invalid/manifest.json"))
        vault().use { it.save(Json.encodeToString(old)) }
        Profiles { time }.use { store ->
            store.open(vault())
            assertEquals(old, store.settings(PRIMARY_ID))
            assertFailsWith<IllegalArgumentException> { store.save(PRIMARY_ID, null, kid) }
            assertFailsWith<IllegalArgumentException> { store.save(PRIMARY_ID, PRIMARY_ID, master.copy(newPin = "１２３４")) }
            assertFailsWith<IllegalArgumentException> { store.save(PRIMARY_ID, PRIMARY_ID, master.copy(newPin = "123")) }
            store.save(PRIMARY_ID, PRIMARY_ID, master)
            val id = store.save(PRIMARY_ID, null, kid)
            assertEquals("d83036ffb5b49a153bc391fd12b4a10df06bbb200f39fed97c331b03b6833ce7", store.profile(PRIMARY_ID).pinHash)
            assertFalse(Files.readAllBytes(file).decodeToString().contains("Junior"))
            assertNull(store.settings(id).playlistKey)
            assertNull(store.gate(id))
            assertEquals(PRIMARY_ID, store.gate("cinema_user")?.id)
            assertFailsWith<IllegalArgumentException> { store.delete(id, "cinema_user") }
            assertFailsWith<IllegalArgumentException> { store.delete(PRIMARY_ID, PRIMARY_ID) }
            assertFailsWith<IllegalArgumentException> {
                store.save(PRIMARY_ID, PRIMARY_ID, master.copy(newPin = null, clearPin = true))
            }
            repeat(5) { assertFalse(store.authenticate("cinema_user", "0042")) }
            assertEquals(30L, store.secondsRemaining(PRIMARY_ID))
            assertFalse(store.authenticate(PRIMARY_ID, "0412"))
        }
        Profiles { time }.use { store ->
            store.open(vault())
            assertEquals(old, store.settings(PRIMARY_ID))
            assertFalse(store.authenticate("cinema_user", "0412"))
            time += 30_000L
            assertTrue(store.authenticate(PRIMARY_ID, "0412"))
            val id = store.rows.single { it.kids }.id
            store.delete(PRIMARY_ID, id)
            assertTrue(id in store.removed)
            assertFailsWith<NoSuchElementException> { store.settings(id) }
            store.save(PRIMARY_ID, PRIMARY_ID, master.copy(newPin = null, clearPin = true))
            assertNull(store.gate(PRIMARY_ID))
            assertNull(store.gate("cinema_user"))
        }
        Profiles().use { store ->
            store.open(vault())
            assertEquals(1, store.removed.size)
            assertEquals(old, store.settings(PRIMARY_ID))
        }
    }

    @Test fun actualRoomProfilesPlaylistsGuestAndPinGate() = runBlocking {
        val selection = Selection(title, null, StreamItem(addonId = "local", addonName = "fixture"))
        val stream = selection.copy(source = selection.source.copy(url = "https://media.invalid/movie.mp4"))
        val viewing = PlaybackState(4200, 20_000, false, "no", false)
        DesktopHost(Platform.current(), paths).use { host ->
            val owner = host.current
            owner.open(password())
            assertTrue(owner.canCast(stream))
            owner.catalog.toggle(title)
            owner.catalog.record(selection, viewing)
            owner.playlists.create("Private playlist", title.playlistEntry())
            owner.profiles.save(PRIMARY_ID, PRIMARY_ID, master)
            val guest = owner.profiles.save(PRIMARY_ID, null, ProfileDraft("Visitor", GUEST, "default8"))
            owner.lock()
            assertFalse(owner.canManage)
            assertFalse(owner.canCast(stream))
            assertFalse(host.enter(owner, PRIMARY_ID, "1234"))
            assertTrue(host.enter(owner, "cinema_user", ""))
            val cinema = host.current
            assertFalse(cinema.canManage)
            assertNotEquals(paths.database, cinema.paths.database)
            assertNotEquals(paths.downloads, cinema.paths.downloads)
            assertTrue(cinema.playlists.rows.value.isEmpty())
            assertEquals(0L, cinema.catalog.resume(selection))
            assertNull(cinema.catalog.db.watchlistDao().getRawItem(title.id, PRIMARY_ID))
            cinema.catalog.toggle(title)
            cinema.catalog.record(selection, viewing.copy(positionMs = 9000))
            assertEquals("cinema_user", cinema.catalog.db.watchlistDao().getRawItem(title.id, "cinema_user")?.profileId)
            assertEquals(9000L, cinema.catalog.resume(selection))
            cinema.lock()
            assertTrue(host.enter(cinema, guest, ""))
            val visitor = host.current
            assertFalse(visitor.canCast(stream))
            visitor.catalog.record(selection, viewing)
            assertEquals(0L, visitor.catalog.resume(selection))
            val key = PlaybackHistoryEntity.buildId(title.provider, title.id, profileId = guest)
            assertNull(visitor.catalog.db.playbackHistoryDao().getRawById(key))
            assertFailsWith<IllegalArgumentException> { visitor.catalog.toggle(title) }
            visitor.lock()
            assertTrue(host.enter(visitor, PRIMARY_ID, "0412"))
            assertEquals(4200L, host.current.catalog.resume(selection))
            assertEquals("Private playlist", host.current.playlists.rows.value.single().title)
            assertNotNull(host.current.catalog.db.watchlistDao().getRawItem(title.id, PRIMARY_ID))
        }
        DesktopHost(Platform.current(), paths).use { host ->
            val owner = host.current
            owner.open(password())
            assertTrue(owner.gated)
            assertFalse(owner.ready)
            owner.navigate(Page.Library)
            assertEquals(Page.Home, owner.page)
            assertFalse(host.enter(owner, PRIMARY_ID, ""))
            assertTrue(host.enter(owner, PRIMARY_ID, "0412"))
            assertTrue(owner.ready)
            assertEquals("Private playlist", owner.playlists.rows.value.single().title)
        }
    }

    @Test fun rejectUnsafeRatingsPathsAndRoles() {
        for (value in listOf("G", "PG", "u", "TV-Y7", "TV-G", "6+")) {
            assertTrue(FamilyFilter.accepts(title.copy(contentRating = value)))
        }
        for (value in listOf(null, "R", "PG-13", "TV-MA", "Unrated", "19", "PG/18+", "8.7")) {
            assertFalse(FamilyFilter.accepts(title.copy(contentRating = value, rating = "9.9", genres = listOf("Family"))))
        }
        assertFalse(FamilyFilter.accepts(title.copy(type = MediaType.LIVE_TV)))
        assertFalse(FamilyFilter.accepts(title.copy(genres = listOf(" horror "))))
        assertFailsWith<IllegalArgumentException> { DesktopProfile("../downloads", "Guest", GUEST, "default1") }
        assertFailsWith<IllegalArgumentException> { DesktopProfile(PRIMARY_ID, "Owner", KIDS, "default1") }
        assertFailsWith<IllegalArgumentException> { DesktopProfile("cinema_user", "Other", ADMIN, "default1") }
        if (Platform.current() == Platform.Linux) {
            Files.createSymbolicLink(paths.data.resolve("profiles"), paths.downloads)
            assertFailsWith<IllegalArgumentException> {
                DesktopProfile("cinema_user", "Other", STANDARD, "default1").paths(paths)
            }
        }
    }

    @Test fun kidsRejectAdultAddonsUnsafeCatalogEntriesAndContradictoryDetails() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val leaks = AtomicInteger()
        server.createContext("/") { request ->
            request.use {
                val path = it.requestURI.path
                val adult = path.startsWith("/adult/")
                if (adult && !path.endsWith("manifest.json")) leaks.incrementAndGet()
                val json = when {
                    path.endsWith("manifest.json") -> """{"id":"test.$adult","name":"Fixture","version":"1","behaviorHints":{"adult":$adult},"types":["movie"],"resources":["catalog","meta","stream"],"catalogs":[{"type":"movie","id":"sample","extra":[{"name":"search"}]}]}"""
                    "/catalog/" in path -> """{"metas":[{"id":"tt001","type":"movie","name":"Family","ageRating":"G"},{"id":"tt002","name":"Adult","type":"movie","ageRating":"R"},{"id":"tt003","type":"movie","name":"Unknown","imdbRating":"9.8"}]}"""
                    "/meta/" in path -> """{"meta":{"id":"tt001","name":"Family","type":"movie","ageRating":"TV-MA"}}"""
                    else -> { leaks.incrementAndGet(); """{"streams":[]}""" }
                }
                val bytes = json.encodeToByteArray()
                it.sendResponseHeaders(200, bytes.size.toLong())
                it.responseBody.write(bytes)
            }
        }
        server.start()
        try {
            DesktopHost(Platform.current(), paths).use { host ->
                val owner = host.current
                owner.open(password())
                val url = "http://127.0.0.1:${server.address.port}"
                owner.update { it.copy(addons = listOf("$url/adult/manifest.json", "$url/general/manifest.json")) }
                owner.profiles.save(PRIMARY_ID, PRIMARY_ID, master)
                val id = owner.profiles.save(PRIMARY_ID, null, kid)
                owner.lock()
                assertTrue(host.enter(owner, id, ""))
                val child = host.current
                assertFalse(child.hasPreferences)
                assertFalse(child.canCast(Selection(title, null, StreamItem(addonId = "fixture",
                    addonName = "fixture", url = "https://media.invalid/movie.mp4"))))
                assertEquals(1, child.addons.size)
                for (query in listOf("", "movie")) {
                    val results = child.catalog.rows(child.addons, query).flatMap { it.items }
                    assertEquals(listOf("tt001"), results.map { it.id })
                }
                assertNull(child.libraryItem(title.copy(contentRating = null)))
                child.rememberRating(title)
                assertEquals("G", child.libraryItem(title.copy(contentRating = null))?.contentRating)
                assertFailsWith<RestrictedTitle> { child.catalog.detail(child.addons, title) }
                assertFailsWith<IllegalArgumentException> {
                    child.catalog.streams(child.addons, title.copy(contentRating = "PG-13"), null)
                }
                assertFailsWith<IllegalArgumentException> { child.catalog.streams(child.addons, title, null) }
                child.rememberRating(title, blocked = true)
                assertNull(child.libraryItem(title))
                assertFalse(child.permitted(title))
                assertEquals(0, leaks.get())
            }
        } finally { server.stop(0) }
    }
}
