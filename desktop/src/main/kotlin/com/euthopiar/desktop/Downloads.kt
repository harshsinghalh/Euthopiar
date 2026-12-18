package com.euthopiar.desktop

import com.euthopiar.core.model.EpisodeItem
import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.StreamContainer
import com.euthopiar.core.streams.StreamItem
import com.euthopiar.download.DownloadItem
import com.euthopiar.download.DownloadState
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardOpenOption.*
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request

@Serializable
data class Transfer(
    val file: DownloadItem, val item: MediaItem, val episode: EpisodeItem?,
    val etag: String? = null, val deleting: Boolean = false
) {
    fun state(state: DownloadState, reason: String? = null) = copy(file = file.copy(state = state, failureReason = reason))
}

private const val RESERVE = 512L * 1024 * 1024
private val rangePattern = Regex("""bytes (\d+)-(\d+)/(\d+)""")
private class NoSpace : IOException()

fun StreamItem.downloadable(): Boolean {
    val path = playableDirectUrl?.substringBefore('?')?.lowercase() ?: return false
    return !isTorrentStream && !isLive && isAdaptive != true &&
        container !in listOf(StreamContainer.HLS, StreamContainer.DASH, StreamContainer.P2P) &&
        listOf(".torrent", ".m3u8", ".mpd").none { path.endsWith(it) }
}

/** Byte ranges are only appended when a strong validator and the complete range agree. */
class FileTransfer(private val root: Path, private val free: () -> Long = { Files.getFileStore(root).usableSpace }) : AutoCloseable {
    private val client = OkHttpClient.Builder().followRedirects(false).connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS).build()

    fun destination(id: String, partial: Boolean = false): Path {
        require(UUID.fromString(id).toString() == id && Files.isDirectory(root, NOFOLLOW_LINKS))
        return root.resolve(if (partial) "$id.part" else "$id.media")
    }

    fun delete(id: String) {
        Files.deleteIfExists(destination(id, true))
        Files.deleteIfExists(destination(id))
    }

    fun cancel(id: String) {
        client.dispatcher.runningCalls().filter { it.request().tag() == id }.forEach { it.cancel() }
    }

    suspend fun fetch(
        record: Transfer,
        metadata: suspend (Transfer) -> Unit,
        progress: (Long, Long) -> Unit
    ): Transfer = withContext(Dispatchers.IO) {
        val file = record.file
        val part = destination(file.id, true)
        val target = destination(file.id)
        if (Files.exists(target, NOFOLLOW_LINKS)) {
            check(Files.isRegularFile(target, NOFOLLOW_LINKS) && file.totalBytes > 0 && Files.size(target) == file.totalBytes)
            return@withContext record.copy(file = file.copy(state = DownloadState.COMPLETED,
                bytesDownloaded = file.totalBytes, progressPercentage = 100f, headers = emptyMap(), streamUrl = ""))
        }
        require(file.container !in listOf(StreamContainer.HLS, StreamContainer.DASH, StreamContainer.P2P))
        validateStreamHeaders(file.headers)
        var url = checkedUrl(file.streamUrl)
        require(!url.encodedPath.endsWith(".torrent", true))
        val partial = if (Files.isRegularFile(part, NOFOLLOW_LINKS)) Files.size(part) else 0
        val canResume = record.etag != null && partial in 1 until file.totalBytes
        val request = Request.Builder().tag(file.id).header("User-Agent", "Euthopiar/1.9.2")
        file.headers.forEach { (k, v) -> request.header(k, v) }
        request.header("Accept-Encoding", "identity")
        if (canResume) request.header("Range", "bytes=$partial-").header("If-Range", requireNotNull(record.etag))
        for (redirect in 0..5) {
            ensureActive()
            client.newCall(request.url(url).build()).execute().use { response ->
                if (response.isRedirect) {
                    val next = checkedUrl(requireNotNull(url.resolve(requireNotNull(response.header("Location")))).toString())
                    require(next.host == url.host && next.port == url.port && next.scheme == url.scheme)
                    url = next
                } else {
                    val body = requireNotNull(response.body)
                    val size = body.contentLength()
                    val type = response.header("Content-Type").orEmpty().lowercase()
                    check(size > 0 && !type.contains("mpegurl") && !type.contains("dash+xml") && !type.startsWith("text/"))
                    val tag = response.header("ETag")?.takeIf { it.startsWith('"') && it.endsWith('"') }
                    val offset = when (response.code) {
                        200 -> 0L
                        206 -> {
                            val range = requireNotNull(rangePattern.matchEntire(response.header("Content-Range").orEmpty()))
                            val (first, last, total) = range.destructured
                            check(canResume && record.etag == tag && first.toLong() == partial &&
                                last.toLong() == file.totalBytes - 1 && total.toLong() == file.totalBytes &&
                                size == file.totalBytes - partial) { "Invalid range" }
                            partial
                        }
                        else -> error("Download HTTP ${response.code}")
                    }
                    if (free() - RESERVE < size) throw NoSpace()
                    val total = offset + size
                    val active = record.copy(file = file.copy(totalBytes = total, state = DownloadState.DOWNLOADING,
                        failureReason = null), etag = tag)
                    FileChannel.open(part, CREATE, WRITE, NOFOLLOW_LINKS).use { output ->
                        if (offset == 0L) output.truncate(0)
                        check(output.size() == offset)
                        output.position(offset)
                        metadata(active)
                        val input = body.byteStream()
                        val buffer = ByteArray(128 * 1024)
                        var checkpoint = 0L
                        var lastReport = 0L
                        while (output.position() < total) {
                            ensureActive()
                            if (checkpoint <= output.position()) {
                                if (free() - RESERVE < total - output.position()) throw NoSpace()
                                checkpoint = output.position() + 8L * 1024 * 1024
                            }
                            val n = input.read(buffer)
                            check(n > 0 && n <= total - output.position()) { "Truncated or invalid response" }
                            val bytes = ByteBuffer.wrap(buffer, 0, n)
                            while (bytes.hasRemaining()) check(output.write(bytes) > 0)
                            if (System.nanoTime() - lastReport > 200_000_000L) {
                                progress(output.position(), total)
                                lastReport = System.nanoTime()
                            }
                        }
                        output.force(true)
                    }
                    ensureActive()
                    Files.move(part, target, ATOMIC_MOVE)
                    return@withContext active.copy(file = active.file.copy(state = DownloadState.COMPLETED,
                        bytesDownloaded = total, progressPercentage = 100f, streamUrl = "", headers = emptyMap()))
                }
            }
        }
        error("Too many redirects")
    }

    override fun close() {
        client.dispatcher.cancelAll()
        client.connectionPool.evictAll()
        client.dispatcher.executorService.shutdown()
    }
}

class Downloads(private val session: Session) : AutoCloseable {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val slots = Semaphore(2)
    private val files = FileTransfer(session.paths.downloads)
    private val jobs = ConcurrentHashMap<String, Job>()
    val progress = MutableStateFlow<Map<String, Float>>(emptyMap())

    private suspend fun change(id: String, update: (Transfer) -> Transfer) {
        session.update { settings ->
            settings.copy(downloads = settings.downloads.map { if (it.file.id == id) update(it) else it })
        }
    }

    suspend fun restore() {
        for (task in session.settings.downloads) {
            val id = task.file.id
            when {
                task.deleting -> delete(id)
                task.file.state == DownloadState.COMPLETED -> {
                    val path = files.destination(id)
                    if (!Files.isRegularFile(path, NOFOLLOW_LINKS) || Files.size(path) != task.file.totalBytes) {
                        change(id) { it.state(DownloadState.FAILED, "File missing or incomplete. Remove it and choose a source again.") }
                    }
                }
                task.file.state == DownloadState.DOWNLOADING || task.file.state == DownloadState.QUEUED -> launch(id)
            }
        }
    }

    suspend fun add(selection: Selection) {
        require(!session.profile.guest && session.permitted(selection.item))
        session.rememberRating(selection.item)
        val (item, episode, source) = selection
        require(source.downloadable())
        val id = UUID.randomUUID().toString()
        val transfer = Transfer(DownloadItem(id = id, mediaId = item.id, title = item.title,
            episodeId = episode?.data, subtitle = episode?.title, seasonNumber = episode?.seasonNumber,
            episodeNumber = episode?.episodeNumber, qualityLabel = source.quality.orEmpty(),
            streamUrl = requireNotNull(source.playableDirectUrl), headers = source.headers, container = source.container),
            item, episode)
        session.update { it.copy(downloads = it.downloads + transfer) }
        launch(id)
        session.navigate(Page.Library)
    }

    private fun launch(id: String) {
        val job = scope.launch(start = CoroutineStart.LAZY) {
            slots.withPermit {
                val task = session.settings.downloads.single { it.file.id == id }
                try {
                    val completed = files.fetch(task, { active -> change(id) { active } }) { bytes, total ->
                        progress.update { map -> map + (id to bytes.toFloat() / total) }
                    }
                    change(id) { completed }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    ensureActive()
                    System.err.println("event=download_failed cause=${failure.javaClass.simpleName}")
                    val reason = if (failure is NoSpace) "Free more disk space and resume."
                        else "Could not save this file. Check the connection and source."
                    try {
                        change(id) { it.state(DownloadState.FAILED, reason) }
                    } catch (storage: Exception) {
                        System.err.println("event=queue_persistence_failed cause=${storage.javaClass.simpleName}")
                        session.warning = "Could not save the download queue. Unlock the vault and restart."
                    }
                }
            }
        }
        if (jobs.putIfAbsent(id, job) == null) {
            job.invokeOnCompletion { jobs.remove(id, job) }
            job.start()
        } else job.cancel()
    }

    private suspend fun stop(id: String) {
        val job = jobs[id] ?: return
        job.cancel()
        files.cancel(id)
        job.join()
    }

    suspend fun pause(id: String) {
        stop(id)
        change(id) { if (it.file.state == DownloadState.COMPLETED) it else it.state(DownloadState.PAUSED) }
    }

    suspend fun resume(id: String) {
        stop(id)
        change(id) { it.state(DownloadState.QUEUED) }
        launch(id)
    }

    suspend fun delete(id: String) {
        stop(id)
        change(id) { it.copy(deleting = true) }
        withContext(Dispatchers.IO) { files.delete(id) }
        session.update { settings -> settings.copy(downloads = settings.downloads.filterNot { it.file.id == id }) }
        progress.update { it - id }
    }

    fun play(task: Transfer) {
        val source = StreamItem(addonId = "offline", addonName = "Downloads")
        session.playing = Selection(task.item, task.episode, source, files.destination(task.file.id))
    }

    override fun close() {
        scope.cancel()
        files.close()
        runBlocking { jobs.values.toList().joinAll() }
    }
}
