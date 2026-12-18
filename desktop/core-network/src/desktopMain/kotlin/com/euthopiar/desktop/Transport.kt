package com.euthopiar.desktop

import java.io.IOException
import java.nio.ByteBuffer
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

private const val MAX_BYTES = 8 * 1024 * 1024
private val deniedHeaders = setOf("host", "content-length", "transfer-encoding", "connection", "range", "proxy-authorization")

fun validateStreamHeaders(headers: Map<String, String>) {
    require(headers.size <= 64)
    for ((name, value) in headers) {
        require(name.length in 1..100 && name.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' || it == '_' })
        require(name.lowercase() !in deniedHeaders)
        require(value.length <= 8192 && value.all { it.code in 32..126 })
    }
}

fun checkedUrl(raw: String): HttpUrl {
    require(raw.length <= 16384 && raw.none(Char::isISOControl))
    val url = raw.toHttpUrl()
    require(url.username.isEmpty() && url.password.isEmpty())
    require(url.isHttps || url.host in listOf("localhost", "127.0.0.1", "::1")) { "Use HTTPS for remote addons" }
    return url
}

fun decodeDocument(bytes: ByteArray): String {
    require(bytes.size in 1..MAX_BYTES) { "Empty or oversized response" }
    val text = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
    var depth = 0
    var quoted = false
    var escaped = false
    var separators = 0
    for (ch in text) {
        if (escaped) escaped = false
        else if (quoted && ch == '\\') escaped = true
        else if (ch == '"') quoted = !quoted
        else if (!quoted) {
            when (ch) {
                '[', '{' -> require(++depth <= 64) { "JSON nested too deeply" }
                ']', '}' -> require(--depth >= 0)
                ',' -> require(++separators <= 200_000) { "Too many JSON elements" }
            }
        }
    }
    require(depth == 0 && !quoted && text.trimStart().startsWith('{')) { "Expected a JSON object" }
    return text
}

/** Only the catalogue and detail paths use this store. Streams and account traffic bypass it. */
interface DocumentCache {
    fun readDocument(url: String): String?
    fun putDocument(url: String, document: String, expires: Long)
}

// Cache only explicitly public representations. Subtract time spent at shared caches
// and upstream. Dropping responses that vary avoids reusing the wrong variant.
fun Response.publicExpiry(now: Long = System.currentTimeMillis()): Long? {
    val policy = cacheControl
    if (!policy.isPublic || policy.isPrivate || policy.noStore || policy.noCache ||
        policy.maxAgeSeconds <= 0 || priorResponse != null || header("Set-Cookie") != null ||
        header("Vary") != null || request.header("Authorization") != null || request.header("Cookie") != null) return null
    val lifetime = policy.maxAgeSeconds * 1000L
    val ageHeader = header("Age")
    val age = if (ageHeader == null) 0L else ageHeader.toLongOrNull()?.takeIf { it in 0..Int.MAX_VALUE } ?: return null
    val served = headers.getDate("Date")?.time ?: receivedResponseAtMillis
    val ageMs = maxOf(age * 1000L, (receivedResponseAtMillis - served).coerceAtLeast(0))
    val expires = receivedResponseAtMillis + lifetime - ageMs
    return expires.takeIf { it > now }
}

class Transport(private val cache: DocumentCache? = null) : AutoCloseable {
    private data class Payload(val bytes: ByteArray, val expires: Long?)
    private val client = OkHttpClient.Builder()
        .callTimeout(25, TimeUnit.SECONDS)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followSslRedirects(false)
        .build()

    suspend fun json(url: String): String = decodeDocument(bytes(url))

    suspend fun metadata(url: String): String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val key = checkedUrl(url).toString()
        cache?.readDocument(key)?.let { return@withContext it }
        val payload = fetch(key)
        val document = decodeDocument(payload.bytes)
        if (cache != null && payload.expires != null) {
            // Avoid retaining syntactically broken responses that passed only the size and depth guard.
            require(kotlinx.serialization.json.Json.parseToJsonElement(document) is kotlinx.serialization.json.JsonObject)
            cache.putDocument(key, document, payload.expires)
        }
        document
    }

    suspend fun bytes(url: String): ByteArray = fetch(url).bytes

    private suspend fun fetch(url: String): Payload = suspendCancellableCoroutine { continuation ->
        val request = Request.Builder().url(checkedUrl(url)).header("User-Agent", "Euthopiar/1.9.2").build()
        val pending = client.newCall(request)
        continuation.invokeOnCancellation { pending.cancel() }
        pending.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = continuation.resumeWithException(e)
            override fun onResponse(call: Call, response: Response) {
                val result = try {
                    response.use {
                        if (!it.isSuccessful) throw IOException("HTTP ${it.code}")
                        val body = it.body ?: throw IOException("No response body")
                        if (body.contentLength() > MAX_BYTES) throw IOException("Response too large")
                        val stream = body.source()
                        if (stream.request(MAX_BYTES.toLong() + 1)) throw IOException("Response too large")
                        Payload(stream.readByteArray(), if (it.code == 200) it.publicExpiry() else null)
                    }
                } catch (failure: IOException) {
                    continuation.resumeWithException(failure)
                    return
                }
                continuation.resume(result)
            }
        })
    }

    override fun close() {
        client.dispatcher.cancelAll()
        client.connectionPool.evictAll()
        client.dispatcher.executorService.shutdown()
    }
}
