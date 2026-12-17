package com.euthopiar.desktop

import com.euthopiar.data.cache.CacheCategory
import com.euthopiar.data.cache.CacheCategory.*
import com.euthopiar.data.cache.CacheCleanupReport
import com.euthopiar.data.cache.SmartCachePolicy
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.attribute.BasicFileAttributes
import java.security.MessageDigest
import java.util.HexFormat
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile

private const val DAY = 86_400_000L

/** Owns only flat desktop cache directories. No recursion into downloads, journals or foreign trees. */
class DesktopCache(root: Path, downloads: Path) {
    private val base = root.toRealPath()
    private val offline = downloads.toRealPath()
    private val folders = linkedMapOf(
        "updates" to METADATA_AND_TEMP, "orphan_buffers" to VIDEO_BUFFERS,
        "p2p" to P2P_TORRENT, "playback" to VIDEO_BUFFERS,
        "http" to METADATA_AND_TEMP, "images" to IMAGES
    )
    init {
        require(!offline.startsWith(base) && !base.startsWith(offline))
    }

    private fun directory(name: String): Path {
        require(name in folders && base.toRealPath() == base)
        val path = base.resolve(name)
        Files.createDirectories(path)
        require(path.isDirectory(NOFOLLOW_LINKS) && path.toRealPath() == path) { "Unsafe cache directory" }
        return path
    }

    private fun image(url: String): Path {
        val digest = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
        return directory("images").resolve(HexFormat.of().formatHex(digest))
    }

    @Synchronized
    fun readImage(url: String): ByteArray? {
        val path = image(url)
        if (!path.isRegularFile(NOFOLLOW_LINKS) || Files.size(path) > 8L * 1024 * 1024) return null
        return Files.newInputStream(path, NOFOLLOW_LINKS).use { it.readNBytes(8 * 1024 * 1024) }
    }

    @Synchronized
    fun putImage(url: String, bytes: ByteArray) {
        val path = image(url)
        val tmp = Files.createTempFile(path.parent, "poster", ".tmp")
        try {
            Files.write(tmp, bytes)
            Files.move(tmp, path, ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(tmp)
        }
    }

    private data class Entry(val path: Path, val category: CacheCategory, val size: Long, val timestamp: Long)

    private fun entries() = folders.flatMap { (name, category) ->
        Files.newDirectoryStream(directory(name)).use { paths ->
            paths.mapNotNull {
                val info = Files.readAttributes(it, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
                if (info.isRegularFile) Entry(it, category, info.size(), info.lastModifiedTime().toMillis()) else null
            }.sortedBy { it.timestamp }
        }
    }

    @Synchronized
    fun breakdown(): Map<CacheCategory, Long> {
        val files = entries()
        return CacheCategory.entries.associateWith { category -> files.filter { it.category == category }.sumOf { it.size } }
    }

    @Synchronized
    fun clear(category: CacheCategory) {
        for (file in entries().filter { it.category == category }) Files.delete(file.path)
    }

    @Synchronized
    fun maintain(
        limitMb: Int, days: Int, now: Long = System.currentTimeMillis(),
        free: Long = Files.getFileStore(base).usableSpace, busy: Set<CacheCategory> = emptySet()
    ): CacheCleanupReport {
        require(limitMb in setOf(250, 500, 1024, 2048) && days in setOf(3, 7, 14, 30))
        val (budget, low) = SmartCachePolicy.effectiveBudgetBytes(limitMb, free.coerceAtLeast(1))
        val all = entries()
        val total = all.sumOf { it.size }
        var left = total
        var count = 0
        val eligible = all.filter { it.category !in busy }
        val (expired, fresh) = eligible.partition {
            val age = when (it.path.parent.fileName.toString()) {
                "updates" -> DAY
                "orphan_buffers" -> 0L
                "images" -> maxOf(days, 14) * DAY
                else -> days * DAY
            }
            now - it.timestamp >= age
        }
        fun remove(entry: Entry) {
            Files.delete(entry.path)
            left -= entry.size
            count++
        }
        expired.forEach(::remove)
        for (entry in fresh) {
            if (left <= budget) break
            remove(entry)
        }
        return CacheCleanupReport(total - left, left, count, low)
    }
}
