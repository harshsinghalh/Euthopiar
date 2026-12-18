package com.euthopiar.desktop

import com.euthopiar.data.tv.*
import java.io.IOException
import java.net.Proxy
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

private class ExpiredPairing : IOException("Pairing expired")
private val backoff = longArrayOf(1500, 3000, 6000, 12000, 25000, 30000)

internal data class TvStatus(val state: TvConnectionState = TvConnectionState.DISCONNECTED,
    val now: TvNowPlayingState? = null, val error: String? = null)

/** Each authenticated profile owns one socket. Neither discovery results nor
 * unsolicited redirects can move its bearer credential to a different host. */
internal class TvClient(private val session: Session) : AutoCloseable {
    private val client = OkHttpClient.Builder().proxy(Proxy.NO_PROXY).followRedirects(false)
        .followSslRedirects(false).retryOnConnectionFailure(false).connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS).writeTimeout(8, TimeUnit.SECONDS).callTimeout(12, TimeUnit.SECONDS)
        .pingInterval(15, TimeUnit.SECONDS).build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val state = MutableStateFlow(TvStatus())
    val status = state.asStateFlow()
    private val changes = Mutex()
    private val commands = Mutex()
    private var worker: Job? = null
    @Volatile private var verifiedGeneration = -1L
    @Volatile private var generation = 0L
    @Volatile private var socket: WebSocket? = null

    private fun usable() = scope.isActive && session.tvAllowed
    private fun current(link: TvLink, id: Long) = usable() && generation == id &&
        !link.disconnected && session.settings.pairedTv == link

    private fun request(device: TvDevice, path: String, token: String? = null, body: String? = null): String {
        tvAddress(device.host)
        val req = Request.Builder().url("http://${device.host}:${device.port}/api/v1/$path")
        if (token != null) req.header("Authorization", "Bearer $token")
        if (body != null) {
            require(body.encodeToByteArray().size <= TV_LIMIT)
            req.post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
        }
        return client.newCall(req.build()).execute().use {
            if (token != null && it.code in listOf(401, 403)) throw ExpiredPairing()
            if (!it.isSuccessful) throw IOException("TV HTTP ${it.code}")
            val raw = requireNotNull(it.body).byteStream().readNBytes(TV_LIMIT + 1)
            require(raw.size <= TV_LIMIT)
            decodeDocument(raw)
        }
    }

    suspend fun pair(address: String, pin: String) = changes.withLock {
        check(usable())
        val (host, port) = tvEndpoint(address)
        require(tvPin(pin))
        val device = TvDevice("$host:$port", "Euthopiar TV", host, port)
        val result = withContext(Dispatchers.IO) {
            val body = tvJson.encodeToString(TvPairRequest(pin, "Euthopiar Desktop"))
            tvJson.decodeFromString<TvPairResponse>(request(device, "pair", body = body))
        }
        check(result.ok && usable())
        val linked = TvLink(device.copy(id = result.tvId.ifBlank { device.id }.take(256),
            name = result.tvName.filterNot(Char::isISOControl).take(64).ifBlank { device.name }, isPaired = true), result.token)
        session.update { it.copy(pairedTv = linked) }
        connect(linked, verify = false)
    }

    suspend fun reconnect() = changes.withLock {
        check(usable())
        val saved = requireNotNull(session.settings.pairedTv)
        val link = saved.copy(disconnected = false)
        if (saved.disconnected) session.update { it.copy(pairedTv = link) }
        connect(link, verify = true)
    }

    fun restore() {
        if (usable()) session.settings.pairedTv?.takeUnless { it.disconnected }?.let { connect(it, verify = true) }
    }

    @Synchronized private fun connect(link: TvLink, verify: Boolean) {
        suspendLink()
        if (!usable()) return
        val id = generation
        state.value = TvStatus(TvConnectionState.CONNECTING)
        worker = scope.launch {
            var attempt = 0
            var checkIdentity = verify
            while (isActive && current(link, id)) {
                try {
                    if (checkIdentity) {
                        synchronized(this@TvClient) {
                            if (current(link, id)) verifiedGeneration = -1L
                        }
                        val info = tvJson.decodeFromString<TvInfoResponse>(request(link.device, "info"))
                        if (!info.ok || info.tvId != link.device.id) {
                            if (current(link, id)) state.value = TvStatus(TvConnectionState.ERROR,
                                error = "The device at this address has changed. Pair again.")
                            break
                        }
                        if (!current(link, id)) break
                        val ack = tvJson.decodeFromString<TvAck>(request(link.device, "ping", link.token))
                        check(ack.ok)
                    }
                    if (!current(link, id)) break
                    synchronized(this@TvClient) {
                        if (current(link, id)) verifiedGeneration = id
                    }
                    val opened = openSocket(link, id)
                    if (opened) attempt = 0
                } catch (failure: CancellationException) {
                    throw failure
                } catch (_: ExpiredPairing) {
                    expire(link, id)
                    break
                } catch (failure: Exception) {
                    System.err.println("event=tv_unreachable cause=" + failure.javaClass.simpleName)
                }
                if (!current(link, id)) break
                state.value = TvStatus(TvConnectionState.RECONNECTING, error = "Connection lost. Retrying automatically.")
                checkIdentity = true
                delay(backoff[attempt.coerceAtMost(backoff.lastIndex)])
                attempt++
            }
        }
    }

    private suspend fun openSocket(link: TvLink, id: Long): Boolean {
        val done = CompletableDeferred<Boolean>()
        val req = Request.Builder().url("ws://${link.device.host}:${link.device.port}/ws")
            .header("Authorization", "Bearer ${link.token}").build()
        val ws = client.newWebSocket(req, object : WebSocketListener() {
            private var opened = false
            override fun onOpen(webSocket: WebSocket, response: Response) {
                synchronized(this@TvClient) {
                    if (done.isCompleted || !current(link, id)) {
                        webSocket.cancel()
                        return
                    }
                    opened = true
                    socket = webSocket
                    state.value = TvStatus(TvConnectionState.CONNECTED)
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (webSocket !== socket || !current(link, id)) return
                val envelope = try {
                    require(text.length <= TV_LIMIT)
                    tvJson.decodeFromString<TvWsEnvelope>(decodeDocument(text.encodeToByteArray()))
                } catch (failure: IllegalArgumentException) {
                    System.err.println("event=tv_invalid_frame cause=" + failure.javaClass.simpleName)
                    webSocket.cancel()
                    return
                }
                synchronized(this@TvClient) {
                    if (webSocket !== socket || !current(link, id)) return
                    if (envelope.type == "status_update" && envelope.status != null)
                        state.value = TvStatus(TvConnectionState.CONNECTED, envelope.status)
                    else if (envelope.error != null) state.value = state.value.copy(error = "TV command was rejected.")
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { done.complete(opened) }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (response?.code in listOf(401, 403)) done.completeExceptionally(ExpiredPairing())
                else done.complete(opened)
            }
        })
        try {
            return done.await()
        } finally {
            synchronized(this) { if (socket === ws) socket = null }
            ws.cancel()
        }
    }

    private suspend fun expire(link: TvLink, id: Long) = changes.withLock {
        if (!current(link, id)) return@withLock
        withContext(NonCancellable) {
            suspendLink()
            val message = try {
                session.update { it.copy(pairedTv = null) }
                "TV pairing expired. Pair again with a new PIN."
            } catch (failure: Exception) {
                System.err.println("event=tv_forget_failed cause=" + failure.javaClass.simpleName)
                "Pairing expired. Unlock your vault to remove the saved TV."
            }
            state.value = TvStatus(TvConnectionState.ERROR, error = message)
        }
    }

    suspend fun disconnect(forget: Boolean) = changes.withLock {
        check(usable())
        suspendLink()
        session.update { it.copy(pairedTv = if (forget) null else it.pairedTv?.copy(disconnected = true)) }
    }

    suspend fun send(command: TvRemoteCommand) = commands.withLock {
        require(command.text.orEmpty().length <= 2048)
        val message = tvJson.encodeToString(TvWsEnvelope(type = "command", command = command))
        val accepted = synchronized(this) {
            check(usable() && session.settings.pairedTv?.disconnected == false)
            val ws = socket
            check(ws == null || ws.queueSize() < TV_LIMIT)
            ws != null && ws.send(message)
        }
        if (!accepted) post("command", tvJson.encodeToString(command))
        Unit
    }

    suspend fun handoff(payload: TvHandoffPayload) = post("handoff", tvJson.encodeToString(payload.safeForTv()))
    suspend fun push(config: TvConfigPushPayload): TvAck {
        check(session.canManage)
        return post("config/push", tvJson.encodeToString(config))
    }

    private suspend fun post(path: String, body: String): TvAck {
        val link = checkNotNull(session.settings.pairedTv)
        val id = generation
        check(current(link, id) && verifiedGeneration == id)
        return try {
            val ack = withContext(Dispatchers.IO) {
                check(current(link, id) && verifiedGeneration == id)
                tvJson.decodeFromString<TvAck>(request(link.device, path, link.token, body))
            }
            check(ack.ok && current(link, id))
            ack
        } catch (expired: ExpiredPairing) {
            expire(link, id)
            throw expired
        }
    }

    @Synchronized fun suspendLink() {
        generation++
        worker?.cancel()
        worker = null
        socket?.cancel()
        socket = null
        client.dispatcher.cancelAll()
        state.value = TvStatus()
    }

    override fun close() {
        scope.cancel()
        suspendLink()
        client.connectionPool.evictAll()
        client.dispatcher.executorService.shutdown()
    }
}
