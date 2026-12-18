package com.euthopiar.desktop

import com.euthopiar.data.tv.*
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

/** Only run in the isolated network created by tv-lan.sh. */
fun main(args: Array<String>) = runBlocking<Unit> {
    check(System.getenv("EUTHOPIAR_ISOLATED_NETWORK") == "1")
    val network = Lan.choices().single()
    check(network.address.isSiteLocalAddress)
    val root = Files.createTempDirectory("tv-lan")
    val paths = AppPaths(root.resolve("cfg"), root.resolve("data"), root.resolve("cache")).prepare()
    DesktopHost(Platform.current(), paths).use { host ->
        val s = host.current
        s.open("throwaway-lab-password".toCharArray())
        when (args.single()) {
            "receive" -> {
                s.startReceiver(network, advertise = false)
                val peer = requireNotNull(s.receiver)
                // Use a different UDP port to make a false-positive mDNS result impossible.
                TvAdvertisement(network, peer.info).use { advertisement ->
                    check(advertisement.start(port = 0).isEmpty())
                    check(advertisement.discoveryPort != TvCompanionProtocol.UDP_DISCOVERY_PORT)
                    Files.writeString(Path.of("/tmp/pair"), listOf(peer.info.tvId, peer.pin.value,
                        advertisement.discoveryPort).joinToString(" "))
                    withTimeout(50_000) { while (s.remoteSearch != "Tokyo cinema") delay(100) }
                    check(s.page == Page.Search)
                    peer.now.value = TvNowPlayingState(activeInputFocused = true, currentInputHint = "Search titles")
                    withTimeout(12_000) { peer.connected.first { it == 0 } }
                }
                s.stopReceiver()
                println("PASS receiver, keyboard search and shutdown")
            }
            "send" -> {
                val (id, pin, port) = readln().split(" ")
                val mdns = discoverTvs(network).single { it.id == id }
                check(mdns.port == 47831 && mdns.name == "Euthopiar Desktop")
                println("PASS independent mDNS discovery")
                val fallback = discoverTvUdp(network, port.toInt()).single { it.id == id }
                check(mdns.host == fallback.host && fallback.port == mdns.port)
                println("PASS directed UDP discovery")
                s.tv.pair(mdns.host, pin)
                withTimeout(7500) { s.tv.status.first { it.state == TvConnectionState.CONNECTED } }
                s.tv.send(TvRemoteCommand("text_input", text = "Tokyo cinema"))
                withTimeout(7500) { s.tv.status.first { it.now?.currentInputHint == "Search titles" } }
                s.tv.disconnect(true)
                println("PASS pairing and bidirectional WebSocket")
            }
            else -> error("Expected send or receive")
        }
    }
}
