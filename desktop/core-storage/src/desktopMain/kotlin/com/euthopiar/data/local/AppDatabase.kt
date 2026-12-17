package com.euthopiar.data.local

import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import java.nio.file.Path
import kotlinx.coroutines.Dispatchers

@Database(
    entities = [WatchlistEntity::class, PlaybackHistoryEntity::class, TopTenEntity::class, DownloadAuthContextEntity::class],
    version = 8,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun watchlistDao(): WatchlistDao
    abstract fun playbackHistoryDao(): PlaybackHistoryDao
    abstract fun topTenDao(): TopTenDao
    abstract fun downloadAuthContextDao(): DownloadAuthContextDao

    companion object {
        private val fromSeven = object : Migration(7, 8) {
            override fun migrate(connection: SQLiteConnection) {
                for (table in listOf("playback_history", "watchlist")) {
                    for (column in listOf("isDirty", "isDeleted", "clientUpdatedAtMs")) {
                        connection.execSQL("ALTER TABLE $table ADD COLUMN $column INTEGER NOT NULL DEFAULT 0")
                    }
                }
            }
        }

        fun open(path: Path): AppDatabase =
            Room.databaseBuilder<AppDatabase>(name = path.toAbsolutePath().toString())
                .setDriver(DesktopDriver())
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .setQueryCoroutineContext(Dispatchers.IO)
                .addMigrations(fromSeven)
                .build()
    }
}

private class DesktopDriver(private val delegate: SQLiteDriver = BundledSQLiteDriver()) : SQLiteDriver by delegate {
    override fun open(fileName: String): SQLiteConnection {
        val connection = delegate.open(fileName)
        try {
            connection.execSQL("PRAGMA busy_timeout = 5000")
            connection.execSQL("PRAGMA foreign_keys = ON")
            return connection
        } catch (failure: Exception) {
            connection.close()
            throw failure
        }
    }
}
