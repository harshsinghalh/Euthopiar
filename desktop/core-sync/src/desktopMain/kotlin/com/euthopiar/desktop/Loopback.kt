package com.euthopiar.desktop

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout

class OAuthReceiver : AutoCloseable {
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 4)
    private val code = CompletableDeferred<String>()
    val state: String = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(SecureRandom()::nextBytes))
    val redirect = "http://127.0.0.1:${server.address.port}/callback"

    init {
        server.createContext("/callback") { exchange ->
            exchange.use {
                val query = it.requestURI.rawQuery.orEmpty()
                val params = query.take(8192).split('&').groupBy({ part -> part.substringBefore('=') }) { part ->
                    URLDecoder.decode(part.substringAfter('=', ""), Charsets.UTF_8)
                }
                val token = params["code"]?.singleOrNull()
                val supplied = params["state"]?.singleOrNull().orEmpty()
                val ok = it.requestMethod == "GET" && it.requestURI.path == "/callback" &&
                    it.requestHeaders.getFirst("Host") == "127.0.0.1:${server.address.port}" &&
                    query.length <= 8192 && !token.isNullOrBlank() && !params.containsKey("error") &&
                    MessageDigest.isEqual(state.toByteArray(), supplied.toByteArray()) && code.complete(token)
                val text = if (ok) "Return to Euthopiar to finish signing in." else "Invalid or expired sign-in request."
                val bytes = text.encodeToByteArray()
                it.responseHeaders.add("Content-Type", "text/plain; charset=utf-8")
                it.responseHeaders.add("Cache-Control", "no-store")
                it.responseHeaders.add("Referrer-Policy", "no-referrer")
                it.sendResponseHeaders(if (ok) 200 else 400, bytes.size.toLong())
                it.responseBody.use { stream -> stream.write(bytes) }
            }
        }
        server.start()
    }

    suspend fun receive(): String = withTimeout(180_000) { code.await() }
    override fun close() {
        code.cancel()
        server.stop(0)
    }
}

/** Rotate once for concurrent 401 responses. The new token must be durable before any retry. */
class TokenRotation<T : Any>(
    private val current: () -> T?,
    private val refresh: suspend (T) -> T,
    private val persist: suspend (T, T) -> Unit
) {
    private val mutex = Mutex()
    suspend fun rotate(rejected: T): T = mutex.withLock {
        val latest = checkNotNull(current()) { "Signed out" }
        if (latest != rejected) return@withLock latest
        val updated = refresh(latest)
        check(current() == latest) { "Account changed during refresh" }
        persist(latest, updated)
        updated
    }
}
