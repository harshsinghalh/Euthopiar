package com.euthopiar.desktop

import com.euthopiar.data.cache.CacheCategory.*
import com.sun.net.httpserver.HttpServer
import java.io.RandomAccessFile
import java.net.InetSocketAddress
import java.nio.file.*
import java.nio.file.attribute.FileTime
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.*
import kotlinx.coroutines.*

class CachePolicyTest {
    private val root = Files.createTempDirectory("Euthopiar-cache-")
    private val paths = AppPaths(root.resolve("cfg"), root.resolve("data"), root.resolve("cache")).prepare()
    private val keep = Files.writeString(paths.downloads.resolve("saved.media"), "offline")
    private val partial = Files.writeString(paths.downloads.resolve("partial.part"), "pending")
    private val day = 86_400_000L
    private val now = System.currentTimeMillis()
    private val key = nonce(32)
    private var free = 2L shl 30
    private fun store() = DesktopCache(paths.cache, paths.downloads) { free }.also { it.unlock(key) }
    private fun file(name: String, mb: Int = 1, age: Long = 0): Path {
        val p = paths.cache.resolve(name)
        Files.createDirectories(p.parent)
        RandomAccessFile(p.toFile(), "rw").use { it.setLength(mb.toLong() shl 20) }
        Files.setLastModifiedTime(p, FileTime.fromMillis(now - age))
        return p
    }

    @AfterTest fun clean() {
        assertEquals("offline", Files.readString(keep))
        assertEquals("pending", Files.readString(partial))
        assertTrue(root.toFile().deleteRecursively())
    }

    @Test fun staleUpdateOrphanAndExpiredRetentionAreIndependentOfBudget() {
        val recent = file("updates/fresh", age = day - 120_000)
        file("updates/old/version/test.exe", age = day + 1)
        file("orphan_buffers/stream/segment/one", age = -day)
        file("images/expired", age = day * 14 + 1)
        file("images/write-crashed.tmp")
        val poster = file("images/keep", age = 13 * day)
        val active = file("p2p/active/stream", age = day * 10)
        val other = file("profiles/unrelated/images/file", age = day * 30)
        val unknown = file("other/file", age = day * 30)
        store().use { cache ->
            val result = cache.maintain(250, 3, now, busy = setOf(P2P_TORRENT))
            assertEquals(4, result.deletedFilesCount)
            assertEquals(4L shl 20, result.reclaimedBytes)
            assertEquals(3L shl 20, result.remainingBytes)
            assertFalse(Files.exists(paths.cache.resolve("orphan_buffers/stream")))
            assertFalse(Files.exists(paths.cache.resolve("updates/old")))
            assertTrue(listOf(recent, active, poster).all { Files.exists(it) })
            cache.clear(P2P_TORRENT)
            assertFalse(Files.exists(active))
            assertTrue(listOf(recent, other, unknown, poster).all { Files.exists(it) })
        }
    }

    @Test fun lowDiskPrefersUpdatesThenOldIdleP2pThenPlaybackAndPreservesImages() {
        val freshUpdate = file("updates/v2", 20)
        val oldest = file("p2p/a", 20, age = day)
        val latest = file("p2p/b", 15)
        val movie = file("playback/a", 35)
        val poster = file("images/poster", 70)
        store().use { cache ->
            val normal = cache.maintain(250, 7, now, 512L shl 20)
            assertFalse(normal.lowStorageTriggered)
            assertEquals(0, normal.deletedFilesCount)
            val low = cache.maintain(250, 7, now, (512L shl 20) - 1)
            assertTrue(low.lowStorageTriggered)
            assertEquals(40L shl 20, low.reclaimedBytes)
            assertEquals(120L shl 20, low.remainingBytes)
            assertFalse(Files.exists(freshUpdate))
            assertFalse(Files.exists(oldest))
            assertTrue(listOf(latest, movie, poster).all { Files.exists(it) })
            free = 0
            cache.putImage("new", byteArrayOf(3))
            assertNull(cache.readImage("new"))
            assertFalse(cache.canBuffer())
            free = 1L shl 30
            cache.putImage("new", byteArrayOf(3))
            assertContentEquals(byteArrayOf(3), cache.readImage("new"))
        }
    }

    @Test fun generatedEvictionsRespectPriorityAndNeverTouchDownloads() {
        val random = kotlin.random.Random(47831)
        val folders = listOf("updates", "p2p", "playback", "http", "images")
        val caps = listOf(Int.MAX_VALUE, Int.MAX_VALUE, 75, 25, 100)
        data class Item(val rank: Int, val age: Int, val size: Int, val path: Path)
        store().use { cache ->
            repeat(32) { trial ->
                val budget = if (trial % 2 == 0) 125 else 250
                val space = if (budget == 125) random.nextLong(512L shl 20) else 512L shl 20
                val generated = List(random.nextInt(7, 24)) { i ->
                    val rank = random.nextInt(folders.size)
                    val mb = random.nextInt(1, 31)
                    Item(rank, i, mb, file("${folders[rank]}/depth/$i", mb, i * 60_000L))
                }
                val keepers = generated.toMutableSet()
                for (item in generated.sortedWith(compareBy<Item> { it.rank }.thenByDescending { it.age })) {
                    if (keepers.sumOf { it.size } > budget ||
                        keepers.filter { it.rank == item.rank }.sumOf { it.size } > caps[item.rank]) {
                        keepers.remove(item)
                    }
                }
                cache.maintain(250, 3, now, free = space)
                assertEquals(keepers, generated.filter { Files.exists(it.path) }.toSet(), "trial $trial")
                for (category in com.euthopiar.data.cache.CacheCategory.entries) cache.clear(category)
                assertEquals("offline", Files.readString(keep))
                assertEquals("pending", Files.readString(partial))
            }
        }
    }

    @Test fun childLinksAndOtherProfilesAreNeverEvicted() {
        val inside = file("p2p/nested/junk")
        val foreign = file("profiles/mine/p2p/keep")
        if (Platform.current() == Platform.Linux) {
            Files.createSymbolicLink(inside.parent.resolve("offline"), paths.downloads)
            Files.createSymbolicLink(inside.parent.resolve("file"), keep)
            Files.createSymbolicLink(inside.parent.resolve("cycle"), inside.parent)
            Files.createLink(inside.parent.resolve("hardlink"), partial)
        }
        store().use { cache ->
            cache.clear(P2P_TORRENT)
            assertTrue(Files.exists(foreign))
            assertFalse(Files.exists(inside))
            assertEquals(0L, cache.breakdown().values.sum())
            assertFailsWith<IllegalArgumentException> { DesktopCache(paths.data, paths.downloads) }
        }
    }

    @Test fun clearIsIndependentOfOtherCategories() {
        val active = file("p2p/session/buffer")
        val empty = Files.createDirectories(paths.cache.resolve("playback/other/empty"))
        val invalid = Files.writeString(paths.cache.resolve("images"), "unexpected file")
        store().use { cache ->
            cache.clear(P2P_TORRENT)
            assertFalse(Files.exists(active))
            assertTrue(Files.isDirectory(empty))
            assertEquals("unexpected file", Files.readString(invalid))
        }
    }

    @Test fun validateEncryptedBlocksAcrossRestartTamperingAndPressure() {
        val url = "https://example.invalid/secret-token"
        val bytes = "sensitive playback segment".encodeToByteArray()
        val limit = 250
        store().use { cache ->
            cache.maintain(limit, 30)
            cache.putBlock(url, bytes, now + day)
            cache.putDocument(url, "sensitive", now + day)
            cache.putDocument("expired", "expired", now - 1)
            assertNull(cache.readDocument("expired"))
            for (folder in listOf("playback", "http")) {
                val p = Files.list(paths.cache.resolve(folder)).use { it.toList().single() }
                assertFalse(p.toString().contains("secret-token"))
                assertFalse(Files.readAllBytes(p).decodeToString().contains("sensitive"))
            }
        }
        store().use { cache ->
            assertEquals("sensitive", cache.readDocument(url))
            assertContentEquals(bytes, cache.readBlock(url))
            val file = Files.list(paths.cache.resolve("playback")).use { it.toList().single() }
            val encrypted = Files.readAllBytes(file)
            encrypted[19] = (encrypted[19] + 1).toByte()
            Files.write(file, encrypted)
            assertNull(cache.readBlock(url))
            assertFalse(Files.exists(file))
            cache.clear(METADATA_AND_TEMP)
            assertNull(cache.readDocument(url))
            file("playback/old", 55, day)
            file("playback/recent", 45)
            file("http/old", 24, day)
            file("http/recent", 8)
            file("images/old", 55, day)
            file("images/recent", 50)
            cache.maintain(limit, 14)
            val sizes = cache.breakdown()
            assertEquals(45L shl 20, sizes[VIDEO_BUFFERS])
            assertEquals(8L shl 20, sizes[METADATA_AND_TEMP])
            assertEquals(50L shl 20, sizes[IMAGES])
        }
    }

    @Test fun publicMetadataExpiresAndCannotPolluteLiveStreamRequests() = runBlocking<Unit> {
        val requests = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            exchange.use {
                val data = """{"count":${requests.incrementAndGet()}}""".encodeToByteArray()
                val path = it.requestURI.path
                it.responseHeaders.add("Cache-Control", when (path) {
                    "/private" -> "private, max-age=60"
                    "/store" -> "public, no-store, max-age=60"
                    "/cache" -> "public, no-cache, max-age=60"
                    else -> "public, max-age=60"
                })
                if (path == "/aged") it.responseHeaders.add("Age", "120")
                if (path == "/vary") it.responseHeaders.add("Vary", "Accept-Encoding")
                if (path == "/cookie") it.responseHeaders.add("Set-Cookie", "fixture=value")
                it.sendResponseHeaders(if (path == "/partial") 206 else 200, data.size.toLong())
                it.responseBody.write(data)
            }
        }
        server.start()
        val base = "http://127.0.0.1:${server.address.port}"
        try {
            store().use { cache ->
                Transport(cache).use { transport ->
                    val result = transport.metadata("$base/meta")
                    assertEquals(result, transport.metadata("$base/meta"))
                    assertNotEquals(result, transport.json("$base/meta"))
                    cache.clear(METADATA_AND_TEMP)
                    assertNotEquals(result, transport.metadata("$base/meta"))
                    for (path in listOf("private", "store", "cache", "aged", "vary", "cookie", "partial")) {
                        val url = "$base/$path"
                        assertNotEquals(transport.metadata(url), transport.metadata(url))
                    }
                }
            }
        } finally { server.stop(0) }
    }

    @Test fun simultaneousClearsNeverReturnPartialData() = runBlocking<Unit> {
        store().use { cache ->
            val bytes = ByteArray(8192) { it.toByte() }
            withTimeout(30_000) {
                coroutineScope {
                    repeat(5) { i ->
                        launch(Dispatchers.IO) {
                            repeat(24) { n ->
                                if (i == 0) cache.clear(VIDEO_BUFFERS)
                                else {
                                    cache.putBlock("$n", bytes, now + day)
                                    cache.readBlock("$n")?.let { assertContentEquals(bytes, it) }
                                }
                            }
                        }
                    }
                }
            }
            assertFalse(Files.list(paths.cache.resolve("playback")).use { paths ->
                paths.anyMatch { it.toString().endsWith(".tmp") }
            })
        }
    }
}
