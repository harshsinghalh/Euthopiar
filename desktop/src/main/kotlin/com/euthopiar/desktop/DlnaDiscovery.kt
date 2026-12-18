package com.euthopiar.desktop

import java.io.IOException
import java.net.*
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal const val AV_TRANSPORT = "urn:schemas-upnp-org:service:AVTransport:"
private val ssdpGroup = InetSocketAddress("239.255.255.250", 1900)
private val targets = listOf("urn:schemas-upnp-org:device:MediaRenderer:1", AV_TRANSPORT + "1")

internal data class Lan(val name: String, val address: Inet4Address, val prefix: Int) {
    init { require(prefix in 1..32) }

    fun contains(peer: InetAddress): Boolean {
        if (peer !is Inet4Address || peer.isAnyLocalAddress || peer.isMulticastAddress ||
            peer.isLoopbackAddress != address.isLoopbackAddress || (peer == address && !address.isLoopbackAddress)) return false
        val a = address.address
        val b = peer.address
        return a.indices.all { i ->
            val mask = (255 shl (8 - (prefix - 8 * i).coerceIn(0, 8))) and 255
            ((a[i].toInt() xor b[i].toInt()) and mask) == 0
        }
    }

    companion object {
        suspend fun choices(): List<Lan> = withContext(Dispatchers.IO) {
            val choices = mutableListOf<Lan>()
            for (adapter in NetworkInterface.getNetworkInterfaces().asSequence()) {
                try {
                    if (!adapter.isUp || adapter.isLoopback || adapter.isPointToPoint || !adapter.supportsMulticast()) continue
                    for (binding in adapter.interfaceAddresses) {
                        val ip = binding.address as? Inet4Address ?: continue
                        if (binding.networkPrefixLength.toInt() !in 1..32 || ip.isLinkLocalAddress) continue
                        choices += Lan(adapter.displayName ?: adapter.name, ip, binding.networkPrefixLength.toInt())
                    }
                } catch (failure: SocketException) {
                    System.err.println("event=dlna_adapter_unavailable cause=" + failure.javaClass.simpleName)
                }
            }
            choices.sortedByDescending { it.address.isSiteLocalAddress }
        }
    }
}

internal fun HttpUrl.samePeer(peer: String) =
    host == peer && username.isEmpty() && password.isEmpty() && fragment == null

internal fun ssdpLocation(lan: Lan, sender: InetAddress, message: String): HttpUrl? {
    if (!lan.contains(sender) || message.length !in 1..8192 || '\u0000' in message) return null
    val lines = message.lineSequence().take(80).takeWhile { it.isNotBlank() }.toList()
    if (lines.firstOrNull()?.matches(Regex("HTTP/1\\.[01] 200(?: .*)?")) != true) return null
    val raw = lines.singleOrNull { it.startsWith("LOCATION:", true) }?.substringAfter(':')?.trim() ?: return null
    return raw.toHttpUrlOrNull()?.takeIf { it.samePeer(sender.hostAddress) }
}

private suspend fun discover(lan: Lan, target: InetSocketAddress, windowMs: Long): Set<HttpUrl> {
    require(target == ssdpGroup || (target.address.isLoopbackAddress && lan.address.isLoopbackAddress))
    val found = linkedSetOf<HttpUrl>()
    MulticastSocket(InetSocketAddress(lan.address, 0)).use { socket ->
        if (target.address.isMulticastAddress) {
            socket.networkInterface = NetworkInterface.getByInetAddress(lan.address)
                ?: throw SocketException("Network disconnected")
            socket.timeToLive = 1
        }
        socket.soTimeout = 175
        for (service in targets) {
            val query = ("M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\n" +
                "MAN: \"ssdp:discover\"\r\nMX: 2\r\nST: $service\r\n\r\n").toByteArray()
            socket.send(DatagramPacket(query, query.size, target))
        }
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(windowMs)
        val data = ByteArray(8193)
        var remaining = 256
        while (remaining > 0 && found.size < 12 && System.nanoTime() < deadline) {
            coroutineContext.ensureActive()
            val packet = DatagramPacket(data, data.size)
            try {
                socket.receive(packet)
            } catch (_: SocketTimeoutException) {
                continue // Short polling interval allows cancellation when the dialog is closed.
            }
            remaining--
            val location = ssdpLocation(lan, packet.address, String(data, 0, packet.length, Charsets.US_ASCII))
            if (location != null) found.add(location)
        }
    }
    return found
}

internal suspend fun Dlna.scan(lan: Lan, target: InetSocketAddress = ssdpGroup, windowMs: Long = 2700) =
    withContext(Dispatchers.IO) {
        val permits = Semaphore(4)
        discover(lan, target, windowMs).map { location ->
            async {
                permits.withPermit {
                    try {
                        describe(location)
                    } catch (failure: CancellationException) {
                        throw failure
                    } catch (failure: IOException) {
                        System.err.println("event=dlna_description_unavailable cause=" + failure.javaClass.simpleName)
                        null
                    } catch (failure: IllegalArgumentException) {
                        System.err.println("event=dlna_invalid_description cause=" + failure.javaClass.simpleName)
                        null
                    }
                }
            }
        }.awaitAll().filterNotNull().distinctBy { it.endpoint }.sortedBy { it.name }
    }
