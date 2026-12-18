package com.euthopiar.desktop

import java.net.Inet4Address
import java.net.InetAddress
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.net.http.WebSocket
import java.nio.file.Files
import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.test.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.*

/** Exercise the phone's wire format without sharing the desktop client's encoders
 * or transport. Generated credentials and loopback sockets live only in this test. */
class TvAndroidWireTest {
    @Test fun androidRequestsAndRepeatedSocketTeardown() = runBlocking<Unit> {
        val root = Files.createTempDirectory("Euthopiar-wire-")
        try {
            val paths = AppPaths(root.resolve("cfg"), root.resolve("data"), root.resolve("cache")).prepare()
            DesktopHost(Platform.current(), paths).use { host ->
                val s = host.current
                s.open("temporary-test-only".toCharArray())
                s.startReceiver(Lan("test", InetAddress.getByName("127.0.0.1") as Inet4Address, 8), 0, false)
                val server = checkNotNull(s.receiver)
                val address = "127.0.0.1:${server.info.port}"
                HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                    .proxy(HttpClient.Builder.NO_PROXY).connectTimeout(Duration.ofSeconds(4)).build().use { http ->
                    fun request(path: String, expected: Int, token: String? = null, body: String? = null,
                        origin: String? = null, mime: String = "application/json"): JsonObject {
                        val req = HttpRequest.newBuilder(URI("http://$address/api/v1/$path")).timeout(Duration.ofSeconds(6))
                        if (origin != null) req.header("Origin", origin)
                        if (token != null) req.header("Authorization", "Bearer $token")
                        if (body != null) req.header("Content-Type", mime).POST(HttpRequest.BodyPublishers.ofString(body))
                        val result = http.send(req.build(), HttpResponse.BodyHandlers.ofString())
                        assertEquals(expected, result.statusCode(), "HTTP $path")
                        assertEquals("no-store", result.headers().firstValue("Cache-Control").orElse(null))
                        val response = Json.parseToJsonElement(result.body()).jsonObject
                        assertEquals(expected == 200, response.getValue("ok").jsonPrimitive.boolean)
                        return response
                    }
                    val info = request("info", 200)
                    assertEquals(2, info.getValue("protocolVersion").jsonPrimitive.int)
                    request("info", 403, origin = "https://example.invalid")
                    request("ping", 401)
                    request("command", 401, body = """{"command":"home"}""")
                    val pairing = request("pair", 200, body =
                        """{"pin":"${server.pin.value}","deviceName":"Android Phone","protocolVersion":2}""")
                    assertEquals(info["tvId"], pairing["tvId"])
                    val token = pairing.getValue("token").jsonPrimitive.content
                    request("ping", 200, token)
                    request("config/push", 400, token, """{"repoUrls":["https://example.invalid/repo.json"]}""")
                    assertTrue(s.settings.tvRepositories.isEmpty())
                    request("command", 400, token, "{}".repeat(65537))
                    request("command", 400, token, "{}", mime = "text/plain")
                    request("command", 409, token, """{"command":"unknown"}""")
                    request("command", 200, token, """{"command":"text_input","text":"São Paulo"}""")
                    assertEquals("São Paulo", s.remoteSearch)

                    // Android uses a query token, while the desktop sends an Authorization header.
                    repeat(40) { cycle ->
                        val first = CompletableFuture<String>()
                        val ws = http.newWebSocketBuilder().buildAsync(URI("ws://$address/ws?token=$token"),
                            object : WebSocket.Listener {
                                val buffer = StringBuilder()
                                override fun onText(ws: WebSocket, data: CharSequence, last: Boolean): CompletableFuture<*>? {
                                    buffer.append(data)
                                    if (last) first.complete(buffer.toString())
                                    ws.request(1)
                                    return null
                                }
                                override fun onError(ws: WebSocket, error: Throwable) {
                                    first.completeExceptionally(error)
                                }
                            }).get(5, TimeUnit.SECONDS)
                        try {
                            val status = Json.parseToJsonElement(first.get(5, TimeUnit.SECONDS)).jsonObject
                            assertEquals("status_update", status.getValue("type").jsonPrimitive.content)
                            assertFalse(status.getValue("status").jsonObject.getValue("isPlaying").jsonPrimitive.boolean)
                            val text = "東京 $cycle"
                            ws.sendText("""{"type":"command","command":{"command":"text_input","text":"$text"}}""", true)
                                .get(5, TimeUnit.SECONDS)
                            withTimeout(3000) { while (s.remoteSearch != text) delay(10) }
                            if (cycle % 2 == 0) ws.sendClose(WebSocket.NORMAL_CLOSURE, "done").get(5, TimeUnit.SECONDS)
                            else ws.abort()
                            withTimeout(4500) { server.connected.first { it == 0 } }
                        } finally {
                            ws.abort()
                        }
                    }
                    assertEquals(1, s.settings.tvControllers.size)
                    s.update { it.copy(tvControllers = emptyList()) }
                    request("ping", 401, token)
                }
                s.stopReceiver()
            }
        } finally {
            assertTrue(root.toFile().deleteRecursively())
        }
    }
}
