package com.euthopiar.desktop

import java.net.Inet4Address
import java.net.InetAddress
import java.nio.file.Path
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

/** Isolated peer for the packaged client test. No discovery or external network access. */
fun main(args: Array<String>) = runBlocking {
    val home = Path.of(args.single())
    val paths = AppPaths(home.resolve("cfg"), home.resolve("data"), home.resolve("cache")).prepare()
    DesktopHost(Platform.current(), paths).use { host ->
        val s = host.current
        s.open("temporary-qa-receiver".toCharArray())
        s.startReceiver(Lan("loopback", InetAddress.getByName("127.0.0.1") as Inet4Address, 8), 0, false)
        val receiver = checkNotNull(s.receiver)
        // stdout goes only to the test driver over an anonymous pipe.
        println("${receiver.info.port} ${receiver.pin.value}")
        withTimeout(65_000) { receiver.connected.first { it == 1 } }
        println("connected")
        withTimeout(30_000) { while (s.remoteSearch != "euthopiarQA") delay(100) }
        check(s.page == Page.Search)
        println("search")
        withTimeout(15_000) { while (receiver.connected.value > 0) delay(100) }
        s.stopReceiver()
    }
}
