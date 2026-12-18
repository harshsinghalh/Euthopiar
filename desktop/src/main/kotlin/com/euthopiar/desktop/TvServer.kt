package com.euthopiar.desktop

import com.euthopiar.data.tv.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.cio.CIO
import io.ktor.server.engine.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.*
import io.ktor.websocket.*
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.HexFormat
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val generator = SecureRandom()
private fun randomPin() = generator.nextInt(1_000_000).toString().padStart(6, '0')
private fun digest(token: String) = MessageDigest.getInstance("SHA-256").digest(token.encodeToByteArray())
private val hex = HexFormat.of()

internal class TvServer(private val s: Session, val lan: Lan, id: String, private val port: Int,
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 }) : AutoCloseable {
    private val engine = embeddedServer(CIO, host = lan.address.hostAddress, port = port) { routes() }
    private val closed = AtomicBoolean()
    private val attempts = Mutex()
    private var failures = 0
    private var blockedUntil = 0L
    private var issuedAt = clock()
    private val connections = AtomicInteger()
    private var advertisement: TvAdvertisement? = null
    val pin = MutableStateFlow(randomPin())
    val connected = MutableStateFlow(0)
    val now = MutableStateFlow(TvNowPlayingState())
    var info = TvInfoResponse(true, id, "Euthopiar Desktop", port, TV_VERSION, TvCompanionProtocol.PROTOCOL_VERSION)
        private set
    var unavailable = emptyList<String>()
        private set
    val discoveryPort get() = advertisement?.discoveryPort

    private fun active() = !closed.get() && s.tvAllowed && s.canManage && !s.managing && s.receiver === this

    suspend fun start(discovery: Boolean) {
        require(lan.privateNetwork())
        engine.start(wait = false)
        info = info.copy(port = engine.engine.resolvedConnectors().single().port)
        if (discovery) {
            val service = TvAdvertisement(lan, info)
            advertisement = service
            unavailable = service.start()
        }
    }

    suspend fun rotatePin() = attempts.withLock {
        issuedAt = clock()
        pin.value = randomPin()
    }

    private suspend fun pair(request: TvPairRequest): TvPairResponse = attempts.withLock {
        val time = clock()
        if (!active() || time < blockedUntil) return@withLock TvPairResponse(error = "Pairing paused. Retry later.")
        if (time - issuedAt >= 300_000) return@withLock TvPairResponse(error = "Generate a new PIN on the desktop.")
        if (!tvPin(request.pin) || !MessageDigest.isEqual(request.pin.encodeToByteArray(), pin.value.encodeToByteArray())) {
            if (++failures >= 5) {
                blockedUntil = time + 60_000
                failures = 0
            }
            return@withLock TvPairResponse(error = "Invalid pairing PIN")
        }
        if (s.settings.tvControllers.size >= 8) return@withLock TvPairResponse(error = "Remove a paired device first")
        val token = tvToken()
        val controller = TvController(request.deviceName.filterNot(Char::isISOControl).take(64).ifBlank { "Phone" },
            hex.formatHex(digest(token)))
        s.update {
            check(active())
            it.copy(tvControllers = it.tvControllers + controller)
        }
        pin.value = randomPin()
        failures = 0
        issuedAt = time
        TvPairResponse(true, token, info.tvId, info.tvName)
    }

    private fun accepts(token: String?): Boolean {
        if (!active() || token == null || token.length != 64) return false
        val candidate = digest(token)
        return s.settings.tvControllers.any { MessageDigest.isEqual(hex.parseHex(it.digest), candidate) }
    }

    private fun ApplicationCall.token(): String? =
        request.headers[HttpHeaders.Authorization]?.takeIf { it.startsWith("Bearer ") }?.removePrefix("Bearer ")

    private fun ApplicationCall.localPeer(): Boolean {
        if (!active() || request.headers[HttpHeaders.Origin] != null) return false
        val host = request.headers[HttpHeaders.Host]
        if (host != "${lan.address.hostAddress}:${info.port}") return false
        val peer = try { tvAddress(request.local.remoteAddress) } catch (_: IllegalArgumentException) { return false }
        return lan.contains(peer)
    }

    private suspend fun ApplicationCall.reply(code: HttpStatusCode, value: Any) {
        val body = when (value) {
            is TvInfoResponse -> tvJson.encodeToString(value)
            is TvPairResponse -> tvJson.encodeToString(value)
            is TvAck -> tvJson.encodeToString(value)
            else -> error("Unknown TV response")
        }
        response.header(HttpHeaders.CacheControl, "no-store")
        respondText(body, ContentType.Application.Json, code)
    }

    private suspend fun ApplicationCall.dispatch(path: String) {
        if (!localPeer() || (path != "pair" && !accepts(token()))) {
            reply(HttpStatusCode.Unauthorized, TvAck(error = "Unauthorized"))
            return
        }
        val length = request.headers[HttpHeaders.ContentLength]?.toLongOrNull()
        if (length == null || length !in 1..TV_LIMIT.toLong() || request.headers[HttpHeaders.TransferEncoding] != null ||
            !request.contentType().match(ContentType.Application.Json)) {
            reply(HttpStatusCode.BadRequest, TvAck(error = "Expected bounded JSON body"))
            return
        }
        val result = try {
            val raw = decodeDocument(withTimeout(5000) { receive<ByteArray>() })
            when (path) {
                "pair" -> pair(tvJson.decodeFromString<TvPairRequest>(raw))
                "command" -> TvAck(s.remoteCommand(tvJson.decodeFromString(raw)))
                "handoff" -> TvAck(s.receiveHandoff(tvJson.decodeFromString(raw)))
                "config/push" -> s.receiveConfig(tvJson.decodeFromString(raw))
                else -> error("Unknown request")
            }
        } catch (failure: TimeoutCancellationException) {
            reply(HttpStatusCode.RequestTimeout, TvAck(error = "Request timed out"))
            return
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: Exception) {
            System.err.println("event=tv_request_rejected cause=" + failure.javaClass.simpleName)
            reply(HttpStatusCode.BadRequest, TvAck(error = "Unable to apply request"))
            return
        }
        val status = when {
            result is TvPairResponse && !result.ok -> HttpStatusCode.Forbidden
            result is TvAck && !result.ok -> HttpStatusCode.Conflict
            else -> HttpStatusCode.OK
        }
        reply(status, result)
    }

    private fun Application.routes() {
        install(WebSockets) {
            maxFrameSize = TV_LIMIT.toLong()
            pingPeriod = 15.seconds
            timeout = 20.seconds
        }
        routing {
            get("/api/v1/info") {
                if (call.localPeer()) call.reply(HttpStatusCode.OK, info)
                else call.reply(HttpStatusCode.Forbidden, TvAck(error = "Not available"))
            }
            get("/api/v1/ping") {
                if (call.localPeer() && accepts(call.token())) call.reply(HttpStatusCode.OK, TvAck(true))
                else call.reply(HttpStatusCode.Unauthorized, TvAck(error = "Unauthorized"))
            }
            for (path in listOf("pair", "command", "handoff", "config/push")) {
                post("/api/v1/$path") { call.dispatch(path) }
            }
            webSocket("/ws") {
                val key = call.token() ?: call.request.queryParameters["token"]
                if (!call.localPeer() || !accepts(key)) {
                    close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "Pair again"))
                    return@webSocket
                }
                if (connections.incrementAndGet() > 8) {
                    connections.decrementAndGet()
                    close(CloseReason(CloseReason.Codes.TRY_AGAIN_LATER, "Busy"))
                    return@webSocket
                }
                connected.value = connections.get()
                try {
                    val ticker = launch {
                        while (isActive && accepts(key)) {
                            send(tvJson.encodeToString(TvWsEnvelope("status_update", status = now.value)))
                            delay(800)
                        }
                        this@webSocket.close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "Pair again"))
                    }
                    try {
                        for (frame in incoming) {
                            if (!accepts(key) || frame !is Frame.Text) break
                            val message = tvJson.decodeFromString<TvWsEnvelope>(decodeDocument(frame.data))
                            val command = message.command
                            if (message.type != "command" || command == null || !s.remoteCommand(command))
                                send(tvJson.encodeToString(TvWsEnvelope("error", error = "Command unavailable")))
                        }
                    } finally { ticker.cancel() }
                } catch (failure: CancellationException) {
                    throw failure
                } catch (failure: Exception) {
                    System.err.println("event=tv_socket_ended cause=" + failure.javaClass.simpleName)
                } finally { connected.value = connections.decrementAndGet() }
            }
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        try { engine.stop(100, 1500) } finally { advertisement?.close() }
    }
}
