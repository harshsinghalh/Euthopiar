package com.euthopiar.desktop

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.euthopiar.data.cache.CacheCategory
import com.euthopiar.data.local.AppDatabase
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import kotlin.random.Random
import kotlin.test.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*

class StorageTest {
    private val work = Files.createTempDirectory("Euthopiar 開発 ")
    @AfterTest fun clean() { assertTrue(work.toFile().deleteRecursively()) }

    @Test fun bundledSQLiteAbi() {
        BundledSQLiteDriver().open(":memory:").use { connection ->
            connection.prepare("SELECT sqlite_source_id(), sqlite_compileoption_used('THREADSAFE=2')").use {
                assertTrue(it.step())
                assertTrue(it.getText(0).endsWith("b77dc5e0f596d2140d9ac682b2893ff65d3a4140aa86067a3efebe29dc914c95"))
                assertEquals(1, it.getLong(1).toInt())
            }
            connection.execSQL("CREATE VIRTUAL TABLE films USING fts5(title)")
            connection.prepare("INSERT INTO films VALUES (?)").use { statement ->
                statement.bindText(1, "Été · 東京 · हिन्दी · فيلم")
                assertFalse(statement.step())
            }
            connection.prepare("SELECT title FROM films WHERE films MATCH '東京'").use {
                assertTrue(it.step())
                assertEquals("Été · 東京 · हिन्दी · فيلم", it.getText(0))
            }
            assertFails { connection.execSQL("INSERT INTO missing_table VALUES (1)") }
        }
    }

    @Test fun openMobileSchemas() = runBlocking {
        for (version in 7..8) {
            val path = work.resolve("from-$version.db")
            val raw = requireNotNull(javaClass.getResource("/com.euthopiar.data.local.AppDatabase/$version.json")).readText()
            val schema = Json.parseToJsonElement(raw).jsonObject.getValue("database").jsonObject
            BundledSQLiteDriver().open(path.toString()).use { sql ->
                for (element in schema.getValue("entities").jsonArray) {
                    val table = element.jsonObject
                    fun applyDdl(entry: JsonObject) {
                        val text = entry.getValue("createSql").jsonPrimitive.content
                        sql.execSQL(text.replace("\${TABLE_NAME}", table.getValue("tableName").jsonPrimitive.content))
                    }
                    applyDdl(table)
                    table.getValue("indices").jsonArray.forEach { applyDdl(it.jsonObject) }
                }
                schema.getValue("setupQueries").jsonArray.forEach { sql.execSQL(it.jsonPrimitive.content) }
                val sync = if (version == 8) ", 1, 1, 321" else ""
                sql.execSQL("INSERT INTO watchlist VALUES ('id','p','Saved',NULL,NULL,'MOVIE',NULL,NULL,'WATCHING',12$sync)")
                sql.execSQL("PRAGMA user_version = $version")
            }
            val db = AppDatabase.open(path)
            try {
                val dao = db.watchlistDao()
                val row = assertNotNull(dao.getRawItem("id", "p"))
                assertEquals("Saved", row.title)
                assertEquals(version == 8, row.isDeleted)
                assertEquals(if (version == 8) 321L else 0L, row.clientUpdatedAtMs)
                dao.softDelete("id", "p", now = 1234)
                dao.markCleanExact("id", "p", expectedTimestamp = row.clientUpdatedAtMs)
                assertTrue(dao.getDirtyRows().single().isDeleted)
            } finally {
                db.close()
            }
            val reopened = AppDatabase.open(path)
            try {
                assertEquals(1234L, reopened.watchlistDao().getDirtyRows().single().clientUpdatedAtMs)
            } finally {
                reopened.close()
            }
        }
    }

    @Test fun protectedSettingsInLongUnicodePath() {
        var path = work
        repeat(10) { path = path.resolve("Spiele und Videos 東京 2026") }
        val paths = AppPaths.resolve(Platform.current(), true, path).prepare()
        assertTrue(paths.config.toString().length > 260)
        paths.acquire().use { assertTrue(it.isOpen) }
        if (Platform.current() == Platform.Windows) {
            val value = "temporary DPAPI test · مرحبا"
            requireNotNull(systemVault(Platform.Windows, paths.config)).save(value)
            assertEquals(value, requireNotNull(systemVault(Platform.Windows, paths.config)).get())
            assertFalse(Files.readAllBytes(paths.config.resolve("preferences.dpapi")).decodeToString().contains(value))
            if (System.getenv("RUNNER_ARCH") == "ARM64") assertEquals("aarch64", System.getProperty("os.arch"))
        }
    }

    @Test fun portablePathsAndLock() {
        val binary = work.resolve("with space")
        val paths = AppPaths.resolve(Platform.Linux, true, binary).prepare()
        assertEquals(paths, AppPaths.resolve(Platform.Linux, false, binary))
        paths.acquire().use { assertFailsWith<IllegalStateException> { paths.acquire() } }
        paths.acquire().use { assertTrue(it.isOpen) }
        val relative = AppPaths.resolve(Platform.Linux, false, work, work, mapOf("XDG_CONFIG_HOME" to "relative"))
        assertEquals(work.resolve(".config/euthopiar"), relative.config)
        val win = AppPaths.resolve(Platform.Windows, false, work, work, emptyMap()).prepare()
        assertEquals(work.resolve("AppData/Local/Euthopiar/downloads"), win.downloads)
    }

    @Test fun evictionNeverTouchesOfflineFiles() {
        val paths = AppPaths.resolve(Platform.Linux, true, work).prepare()
        val store = DesktopCache(paths.cache, paths.downloads)
        val saved = Files.writeString(paths.downloads.resolve("keep.part"), "offline")
        val random = Random(3031)
        store.breakdown()
        val roots = listOf("images", "http", "updates", "p2p", "playback", "orphan_buffers")
        repeat(64) { i ->
            val candidate = paths.cache.resolve(roots.random(random)).resolve("test-$i")
            java.io.RandomAccessFile(candidate.toFile(), "rw").use { it.setLength(random.nextLong(1, 90) * 1024 * 1024) }
            val free = listOf(0L, 1L, 511L shl 20, 512L shl 20, 1024L shl 20).random(random)
            val result = store.maintain(250, listOf(3, 7, 14, 30).random(random), free = free)
            assertEquals(free < (512L shl 20), result.lowStorageTriggered)
            assertTrue(result.remainingBytes <= (if (result.lowStorageTriggered) 125L else 250L) * 1024 * 1024)
            assertEquals("offline", Files.readString(saved))
        }
        CacheCategory.entries.forEach(store::clear)
        assertEquals("offline", Files.readString(saved))
        if (Platform.current() == Platform.Linux) {
            val p2p = paths.cache.resolve("p2p")
            Files.delete(p2p)
            Files.createSymbolicLink(p2p, paths.downloads)
            assertFails { store.clear(CacheCategory.P2P_TORRENT) }
            assertEquals("offline", Files.readString(saved))
        }
    }

    @Test fun encryptedFileRejectsTamperingAndWrongPassphrase() {
        val file = work.resolve("private.enc")
        val text = "sensitive test payload"
        EncryptedVault(file, "a local test passphrase".toCharArray()).use { vault ->
            vault.save(text)
            assertEquals(text, vault.get())
            assertFalse(Files.readAllBytes(file).decodeToString().contains(text))
            if (Platform.current() == Platform.Linux) assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(file)))
            EncryptedVault(file, "different password".toCharArray()).use { other ->
                assertFailsWith<javax.crypto.AEADBadTagException> { other.get() }
            }
            val data = Files.readAllBytes(file)
            data[data.lastIndex] = (data.last().toInt() xor 1).toByte()
            Files.write(file, data)
            assertFailsWith<javax.crypto.AEADBadTagException> { vault.get() }
        }
    }
}
