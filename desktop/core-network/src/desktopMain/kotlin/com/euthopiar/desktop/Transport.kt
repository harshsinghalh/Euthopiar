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

class Transport : AutoCloseable {
    private val client = OkHttpClient.Builder()
        .callTimeout(25, TimeUnit.SECONDS)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followSslRedirects(false)
        .build()

    suspend fun json(url: String): String = decodeDocument(bytes(url))

    suspend fun bytes(url: String): ByteArray = suspendCancellableCoroutine { continuation ->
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
                        stream.readByteArray()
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
