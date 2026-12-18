package com.euthopiar.desktop

import com.euthopiar.data.cache.CacheCategory
import com.euthopiar.data.cache.CacheCategory.*
import com.euthopiar.data.cache.CacheCleanupReport
import com.euthopiar.data.cache.SmartCachePolicy
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.file.*
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.attribute.BasicFileAttributes
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.HexFormat
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile

private const val DAY = 86_400_000L
private const val MAX_ENTRY = 8 * 1024 * 1024
private const val RESERVE = 512L * 1024 * 1024
private const val OVERHEAD = 12 + 16 + 16 // nonce, authenticated timestamps, GCM tag

/** A profile owns only the six listed trees. Download paths and other profiles are never walked.
 * All reads copy a complete file before releasing the lock. There is no live disk journal. */
class DesktopCache(root: Path, downloads: Path, private val space: () -> Long = {
    Files.getFileStore(root).usableSpace
}) : DocumentCache, AutoCloseable {
    private val base = root.toRealPath()
    private val offline = downloads.toRealPath()
    private val folders = linkedMapOf(
        "updates" to METADATA_AND_TEMP, "orphan_buffers" to VIDEO_BUFFERS,
        "p2p" to P2P_TORRENT, "playback" to VIDEO_BUFFERS,
        "http" to METADATA_AND_TEMP, "images" to IMAGES
    )
    private var limit = 500
    private var retention = 7
    private val random = SecureRandom()
    private var secret: ByteArray? = null
    private var closed = false
    private var index: MutableMap<Path, Entry>? = null

    init {
        require(!offline.startsWith(base) && !base.startsWith(offline))
        require(root.isDirectory(NOFOLLOW_LINKS) && downloads.isDirectory(NOFOLLOW_LINKS))
    }

    @Synchronized
    fun unlock(key: ByteArray) {
        require(key.size == 32)
        check(!closed)
        secret?.fill(0)
        secret = key.copyOf()
    }

    private fun directory(name: String): Path {
        require(name in folders && base.toRealPath() == base && base.isDirectory(NOFOLLOW_LINKS))
        val path = base.resolve(name)
        Files.createDirectories(path)
        require(safeDirectory(path)) { "Unsafe cache directory" }
        return path
    }

    private fun safeDirectory(path: Path): Boolean {
        val info = Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        return info.isDirectory && !info.isOther && !info.isSymbolicLink &&
            path.startsWith(base) && path.toRealPath() == path && !Files.isSameFile(path, offline)
    }

    private data class Entry(val path: Path, val folder: String, val category: CacheCategory,
        val size: Long, val timestamp: Long, val identity: Any?, val accessed: Long = timestamp)

    private fun entry(path: Path, folder: String, attrs: BasicFileAttributes) =
        Entry(path, folder, folders.getValue(folder), attrs.size(), attrs.lastModifiedTime().toMillis(), attrs.fileKey())

    private fun scan(prune: Boolean = false, only: CacheCategory? = null): MutableMap<Path, Entry> {
        val files = linkedMapOf<Path, Entry>()
        for ((name, category) in folders) {
            if (only != null && only != category) continue
            val root = directory(name)
            // The default traversal never follows symbolic links. Check reparse points and aliases too.
            Files.walkFileTree(root, object : SimpleFileVisitor<Path>() {
                override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult =
                    if (safeDirectory(dir)) FileVisitResult.CONTINUE else FileVisitResult.SKIP_SUBTREE

                override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                    if (attrs.isRegularFile && !attrs.isSymbolicLink && !attrs.isOther)
                        files[file] = entry(file, name, attrs).let { current ->
                            val last = index?.get(file)
                            if (last != null && last.identity == current.identity && last.timestamp == current.timestamp)
                                current.copy(accessed = last.accessed) else current
                        }
                    return FileVisitResult.CONTINUE
                }

                override fun postVisitDirectory(dir: Path, error: IOException?): FileVisitResult {
                    if (error != null) throw error
                    if (prune && root != dir && safeDirectory(dir)) {
                        try {
                            Files.delete(dir)
                        } catch (_: DirectoryNotEmptyException) {
                            // Keep parents containing retained entries or links.
                            return FileVisitResult.CONTINUE
                        }
                    }
                    return FileVisitResult.CONTINUE
                }
            })
        }
        if (only == null) index = files else index?.apply {
            entries.removeIf { it.value.category == only }
            putAll(files)
        }
        return files
    }

    /** On Linux anchor every deletion to an open directory descriptor. Other providers
     * recheck the entire parent and file identity immediately before deletion. */
    private fun delete(file: Entry): Boolean {
        val path = file.path
        require(path.startsWith(base.resolve(file.folder)) && safeDirectory(path.parent))
        if (!path.isRegularFile(NOFOLLOW_LINKS)) return false
        val attrs = Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        if (file.identity != attrs.fileKey() || attrs.size() != file.size || !attrs.isRegularFile) return false
        Files.newDirectoryStream(base).use { parent ->
            if (parent is SecureDirectoryStream<Path>) {
                val components = base.relativize(path)
                fun remove(dir: SecureDirectoryStream<Path>, at: Int) {
                    val part = components.getName(at)
                    if (at == components.nameCount - 1) dir.deleteFile(part)
                    else dir.newDirectoryStream(part, NOFOLLOW_LINKS).use { remove(it, at + 1) }
                }
                remove(parent, 0)
            } else {
                require(safeDirectory(path.parent) && path.toRealPath() == path)
                Files.delete(path)
            }
        }
        index?.remove(path)
        return true
    }

    @Synchronized
    fun breakdown(): Map<CacheCategory, Long> {
        val files = scan().values
        return CacheCategory.entries.associateWith { category -> files.filter { it.category == category }.sumOf { it.size } }
    }

    @Synchronized
    fun clear(category: CacheCategory) {
        for (file in scan(only = category).values.toList()) delete(file)
        scan(prune = true, only = category)
    }

    @Synchronized
    fun maintain(
        limitMb: Int, days: Int, now: Long = System.currentTimeMillis(),
        free: Long = space(), busy: Set<CacheCategory> = emptySet()
    ): CacheCleanupReport {
        require(limitMb in setOf(250, 500, 1024, 2048) && days in setOf(3, 7, 14, 30))
        limit = limitMb
        retention = days
        val all = scan().values.toList()
        val total = all.sumOf { it.size }
        val (_, low) = SmartCachePolicy.effectiveBudgetBytes(limit, free.coerceAtLeast(1))
        var count = 0
        for (item in all) {
            if (item.category in busy) continue
            val ttl = when {
                item.folder == "orphan_buffers" || item.path.fileName.toString().endsWith(".tmp") -> 0L
                item.folder == "updates" -> DAY
                item.folder == "images" -> maxOf(retention, 14) * DAY
                else -> retention * DAY
            }
            if ((ttl == 0L || item.timestamp <= now - ttl) && delete(item)) count++
        }
        count += trim(free, busy)
        val remaining = scan(prune = true).values.sumOf { it.size }
        return CacheCleanupReport((total - remaining).coerceAtLeast(0), remaining, count, low)
    }

    private fun trim(free: Long, busy: Set<CacheCategory> = emptySet()): Int {
        val entries = checkNotNull(index).values
        val caps = SmartCachePolicy.computeSubsystemCaps(limit, false)
        val (budget, _) = SmartCachePolicy.effectiveBudgetBytes(limit, free.coerceAtLeast(1))
        var left = entries.sumOf { it.size }
        var count = 0
        for ((folder, category) in folders) {
            if (category in busy) continue
            val cap = when (folder) {
                "images" -> caps.imagesCapBytes
                "playback" -> caps.videoCapBytes
                "http" -> caps.httpCapBytes
                else -> Long.MAX_VALUE
            }
            val candidates = entries.filter { it.folder == folder }
            var used = candidates.sumOf { it.size }
            if (used <= cap && left <= budget) continue
            for (file in candidates.sortedWith(compareBy({ it.accessed }, { it.path }))) {
                if (left <= budget && used <= cap) break
                if (delete(file)) {
                    left -= file.size
                    used -= file.size
                    count++
                }
            }
        }
        return count
    }

    private fun path(folder: String, id: String): Path {
        val digest = MessageDigest.getInstance("SHA-256").digest(id.encodeToByteArray())
        return directory(folder).resolve(HexFormat.of().formatHex(digest))
    }

    private fun read(file: Path, maximum: Int): ByteArray? {
        if (!file.isRegularFile(NOFOLLOW_LINKS)) return null
        return Files.newInputStream(file, NOFOLLOW_LINKS).use {
            it.readNBytes(maximum + 1).takeIf { data -> data.size in 1..maximum }
        }
    }

    private fun touch(file: Path) {
        // Keep recency in memory so reads never update timestamps on hard links.
        index?.get(file)?.let { index?.set(file, it.copy(accessed = System.currentTimeMillis())) }
    }

    private fun write(folder: String, file: Path, bytes: ByteArray) {
        val free = space()
        if (free < RESERVE + bytes.size) {
            if (free < RESERVE) maintain(limit, retention, free = free)
            return
        }
        if (index == null) scan()
        val tmp = Files.createTempFile(file.parent, "write-", ".tmp")
        try {
            Files.write(tmp, bytes, StandardOpenOption.WRITE, NOFOLLOW_LINKS)
            Files.move(tmp, file, ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(tmp)
        }
        val attrs = Files.readAttributes(file, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        checkNotNull(index)[file] = entry(file, folder, attrs)
        trim(free - bytes.size)
    }

    private fun cipher(file: Path, key: ByteArray, iv: ByteArray, mode: Int): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
            updateAAD(base.relativize(file).toString().replace('\\', '/').encodeToByteArray())
        }

    private fun putEncrypted(folder: String, id: String, data: ByteArray, expires: Long) {
        val key = secret ?: return
        val now = System.currentTimeMillis()
        if (data.size !in 1..MAX_ENTRY || expires <= now) return
        val file = path(folder, id)
        val iv = ByteArray(12).also(random::nextBytes)
        val plain = ByteBuffer.allocate(16 + data.size).putLong(now).putLong(expires).put(data).array()
        write(folder, file, iv + cipher(file, key, iv, Cipher.ENCRYPT_MODE).doFinal(plain))
    }

    private fun getEncrypted(folder: String, id: String): ByteArray? {
        val key = secret ?: return null
        val file = path(folder, id)
        val raw = read(file, MAX_ENTRY + OVERHEAD) ?: return null
        val data = if (raw.size <= OVERHEAD) null else try {
            val aes = cipher(file, key, raw.copyOfRange(0, 12), Cipher.DECRYPT_MODE)
            val decoded = ByteBuffer.wrap(aes.doFinal(raw, 12, raw.size - 12))
            val written = decoded.long
            val expiry = decoded.long
            if (System.currentTimeMillis() in written until minOf(expiry, written + retention * DAY))
                ByteArray(decoded.remaining()).also { decoded.get(it) } else null
        } catch (failure: AEADBadTagException) {
            System.err.println("event=cache_integrity_failed category=$folder")
            null
        }
        if (data != null) touch(file) else {
            val attrs = Files.readAttributes(file, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
            delete(entry(file, folder, attrs))
        }
        return data
    }

    @Synchronized
    fun readImage(url: String): ByteArray? = optional {
        val file = path("images", url)
        read(file, MAX_ENTRY)?.also { touch(file) }
    }

    @Synchronized
    fun putImage(url: String, bytes: ByteArray) {
        if (bytes.size in 1..MAX_ENTRY) optional { write("images", path("images", url), bytes) }
    }

    @Synchronized
    fun forgetImage(url: String) {
        optional {
            val file = path("images", url)
            if (file.isRegularFile(NOFOLLOW_LINKS))
                delete(entry(file, "images", Files.readAttributes(file, BasicFileAttributes::class.java, NOFOLLOW_LINKS)))
        }
    }

    @Synchronized
    override fun readDocument(url: String) = optional { getEncrypted("http", url)?.decodeToString() }

    @Synchronized
    override fun putDocument(url: String, document: String, expires: Long) {
        optional { putEncrypted("http", url, document.encodeToByteArray(), expires) }
    }

    @Synchronized
    fun readBlock(id: String): ByteArray? = optional { getEncrypted("playback", id) }

    @Synchronized
    fun putBlock(id: String, bytes: ByteArray, expires: Long) {
        optional { putEncrypted("playback", id, bytes, expires) }
    }

    @Synchronized
    fun lowStorage() = space() < RESERVE

    @Synchronized
    fun canBuffer(): Boolean = secret != null && optional { space() >= RESERVE + MAX_ENTRY } == true

    // A full, read-only or unavailable cache must not abort playback or a catalogue request.
    private inline fun <T> optional(action: () -> T): T? {
        if (closed) return null
        return try {
            action()
        } catch (failure: Exception) {
            index = null
            System.err.println("event=cache_bypassed cause=" + failure.javaClass.simpleName)
            null
        }
    }

    @Synchronized
    override fun close() {
        closed = true
        secret?.fill(0)
        secret = null
        index = null
    }
}
