package com.euthopiar.desktop

import com.euthopiar.core.sync.trakt.TraktClient
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.*
import kotlinx.coroutines.*
import okhttp3.HttpUrl.Companion.toHttpUrl

class OAuthTest {
    @Test fun pkceAndLoopbackRejectReplay() = runBlocking {
        OAuthReceiver().use { receiver ->
            val client = TraktClient(clientId = "unit-test-client", clientSecret = "")
            val uri = client.getAuthorizationUrl(receiver.redirect, receiver.state).toHttpUrl()
            assertEquals(receiver.redirect, uri.queryParameter("redirect_uri"))
            val expected = MessageDigest.getInstance("SHA-256").digest(requireNotNull(client.pendingCodeVerifier).toByteArray())
            assertEquals(Base64.getUrlEncoder().withoutPadding().encodeToString(expected), uri.queryParameter("code_challenge"))
            fun send(query: String): Int {
                val http = URI("${receiver.redirect}?$query").toURL().openConnection() as HttpURLConnection
                http.connectTimeout = 2000
                http.readTimeout = 2000
                return try { http.responseCode } finally { http.disconnect() }
            }
            assertEquals(400, send("state=wrong&code=bad"))
            assertEquals(400, send("state=${receiver.state}&code=a&code=b"))
            assertEquals(200, send("state=${receiver.state}&code=correct"))
            assertEquals("correct", receiver.receive())
            assertEquals(400, send("state=${receiver.state}&code=replayed"))
        }
    }

    @Test fun disconnectDuringRefreshCannotResurrectAccount() = runBlocking {
        var token: String? = "old"
        val rotation = TokenRotation({ token }, { token = null; "new" }, { _, next -> token = next })
        assertFailsWith<IllegalStateException> { rotation.rotate("old") }
        assertNull(token)
    }

    @Test fun parallel401sRotateOnce() = runBlocking {
        val calls = AtomicInteger()
        val durable = AtomicInteger(1)
        val rotation = TokenRotation({ durable.get() }, {
            calls.incrementAndGet()
            delay(20)
            it + 1
        }, { expected, next -> check(durable.compareAndSet(expected, next)) })
        val tokens = List(100) { async(Dispatchers.Default) { rotation.rotate(1) } }.awaitAll()
        assertEquals(1, calls.get())
        assertTrue(tokens.all { it == 2 })
        assertEquals(2, durable.get())
    }
}
