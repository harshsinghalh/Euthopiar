package com.euthopiar.desktop

import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.MediaType
import com.euthopiar.download.DownloadItem
import com.euthopiar.download.DownloadState
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json

class DownloadTest {
    private val folder = Files.createTempDirectory("Euthopiar download 開発 ")
    private val http = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val video = ByteArray(300_000) { (it * 13).toByte() }
    private val validator = "\"v1\""
    private val requests = AtomicInteger()
    private val prefix = 4127
    private val id = UUID.randomUUID().toString()

    private fun task(mode: String) = Transfer(DownloadItem(id, "tt1", title = "Generated",
        streamUrl = "http://127.0.0.1:${http.address.port}/$mode", totalBytes = video.size.toLong(),
        headers = mapOf("X-Download" to "expected")),
        MediaItem("tt1", "Generated", "", null, type = MediaType.MOVIE), null, validator)

    @BeforeTest fun serve() {
        http.createContext("/") { request ->
            request.use { exchange ->
                val path = exchange.requestURI.path
                val resume = exchange.requestHeaders.getFirst("Range") == "bytes=$prefix-" &&
                    exchange.requestHeaders.getFirst("If-Range") == validator
                if (exchange.requestHeaders.getFirst("X-Download") != "expected" || !resume) {
                    exchange.sendResponseHeaders(400, -1)
                } else {
                    requests.incrementAndGet()
                    val start = if (path == "/changed") 0 else prefix
                    val first = if (path == "/bad") start + 1 else start
                    exchange.responseHeaders.add("ETag", if (start == 0) "\"v2\"" else validator)
                    if (start > 0) exchange.responseHeaders.add("Content-Range", "bytes $first-${video.lastIndex}/${video.size}")
                    val size = video.size - start
                    exchange.sendResponseHeaders(if (start == 0) 200 else 206, size.toLong())
                    exchange.responseBody.write(video, start, size)
                }
            }
        }
        http.start()
    }

    @AfterTest fun stop() {
        http.stop(0)
        assertTrue(folder.toFile().deleteRecursively())
    }

    @Test fun resumeAcrossRestartAndRejectChangedRange() = runBlocking {
        val vault = folder.resolve("queue.enc")
        val password = "download test passphrase"
        EncryptedVault(vault, password.toCharArray()).use { it.save(Json.encodeToString(Settings(downloads = listOf(task("valid"))))) }
        val restored = EncryptedVault(vault, password.toCharArray()).use {
            Json.decodeFromString<Settings>(requireNotNull(it.get())).downloads.single()
        }
        FileTransfer(folder).use { service ->
            val part = service.destination(id, true)
            Files.write(part, video.copyOf(prefix))
            assertFailsWith<IllegalStateException> {
                service.fetch(task("bad"), { fail("invalid metadata") }, { _, _ -> fail("invalid bytes") })
            }
            assertContentEquals(video.copyOf(prefix), Files.readAllBytes(part))
            val done = service.fetch(restored, { assertEquals(validator, it.etag) }, { n, total -> assertTrue(n <= total) })
            assertEquals(DownloadState.COMPLETED, done.file.state)
            assertTrue(done.file.headers.isEmpty() && done.file.streamUrl.isEmpty())
            assertContentEquals(video, Files.readAllBytes(service.destination(id)))
            assertFalse(Files.exists(part))
            service.delete(id)
            assertFalse(Files.exists(service.destination(id)))
            assertEquals(2, requests.get())
        }
    }

    @Test fun preflightAndFullBodyReplacement() = runBlocking {
        FileTransfer(folder) { 512L * 1024 * 1024 }.use { service ->
            val part = service.destination(id, true)
            Files.write(part, ByteArray(prefix))
            assertFailsWith<java.io.IOException> {
                service.fetch(task("changed"), { fail("insufficient storage") }, { _, _ -> fail("insufficient storage") })
            }
            assertEquals(prefix.toLong(), Files.size(part))
        }
        FileTransfer(folder).use { service ->
            val done = service.fetch(task("changed"), { assertEquals("\"v2\"", it.etag) }, { n, total -> assertTrue(n <= total) })
            assertEquals(video.size.toLong(), done.file.bytesDownloaded)
            assertContentEquals(video, Files.readAllBytes(service.destination(id)))
            assertFailsWith<IllegalArgumentException> { service.delete("../settings") }
            assertFalse(Files.exists(service.destination(id, true)))
        }
    }
}
