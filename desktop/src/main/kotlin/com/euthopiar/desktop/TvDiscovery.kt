package com.euthopiar.desktop

import com.euthopiar.data.tv.*
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.IOException
import java.net.*
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import javax.jmdns.JmDNS
import javax.jmdns.ServiceInfo
import kotlinx.coroutines.*

private const val SERVICE = TvCompanionProtocol.MDNS_SERVICE_TYPE + "local."
private const val UDP_PORT = TvCompanionProtocol.UDP_DISCOVERY_PORT

internal fun pairingMatrix(host: String, port: Int, pin: String) =
    QRCodeWriter().encode("euthopiar-tv://pair?host=$host&port=$port&pin=$pin",
        BarcodeFormat.QR_CODE, 1, 1, mapOf(EncodeHintType.MARGIN to 4))

internal fun readPairingImage(file: File): TvPairUriData {
    require(file.isFile && file.length() in 1..12_000_000)
    val bitmap = requireNotNull(ImageIO.createImageInputStream(file)).use { input ->
        val reader = ImageIO.getImageReaders(input).asSequence().firstOrNull()
            ?: throw IllegalArgumentException("Unrecognized image")
        try {
            reader.input = input
            val w = reader.getWidth(0)
            val h = reader.getHeight(0)
            require(w in 1..8192 && h in 1..8192 && w.toLong() * h <= 16_000_000)
            val image = reader.read(0)
            val pixels = image.getRGB(0, 0, w, h, null, 0, w)
            BinaryBitmap(HybridBinarizer(RGBLuminanceSource(w, h, pixels)))
        } finally { reader.dispose() }
    }
    return tvPairUri(QRCodeReader().decode(bitmap).text)
}

internal fun Lan.privateNetwork() = address.isSiteLocalAddress || address.isLoopbackAddress

private fun Lan.broadcast(): InetAddress {
    if (address.isLoopbackAddress) return address
    val network = NetworkInterface.getByInetAddress(address) ?: throw SocketException("Network unavailable")
    return network.interfaceAddresses.firstOrNull { it.address == address }?.broadcast
        ?: throw SocketException("Broadcast unavailable")
}

private fun Lan.fromPeer(peer: InetAddress, port: Int, id: String, name: String, version: String?): TvDevice? {
    if (!contains(peer) || port !in 1..65535 || id.length > 256 || name.length > 256 || id.any(Char::isISOControl)) return null
    return TvDevice(id.ifBlank { "${peer.hostAddress}:$port" },
        name.filterNot(Char::isISOControl).take(64).ifBlank { "Euthopiar TV" }, peer.hostAddress,
        port, version?.take(48))
}

internal suspend fun discoverTvUdp(lan: Lan, port: Int = UDP_PORT): List<TvDevice> = withContext(Dispatchers.IO) {
    require(lan.privateNetwork())
    val found = linkedMapOf<String, TvDevice>()
    val probe = tvJson.encodeToString(TvUdpProbePacket(nonce = UUID.randomUUID().toString().take(8))).encodeToByteArray()
    DatagramSocket(InetSocketAddress(lan.address, 0)).use { socket ->
        socket.soTimeout = 180
        socket.broadcast = true
        val destination = lan.broadcast()
        val buffer = ByteArray(2049)
        repeat(2) {
            socket.send(DatagramPacket(probe, probe.size, destination, port))
            val until = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(850)
            var budget = 128
            while (System.nanoTime() < until && budget-- > 0 && found.size < 32) {
                ensureActive()
                val packet = DatagramPacket(buffer, buffer.size)
                try {
                    socket.receive(packet)
                } catch (_: SocketTimeoutException) { continue }
                if (!lan.contains(packet.address) || packet.length >= buffer.size) continue
                val reply = try {
                    tvJson.decodeFromString<TvUdpReplyPacket>(decodeDocument(buffer.copyOf(packet.length)))
                } catch (_: IllegalArgumentException) { continue }
                if (reply.magic != TvCompanionProtocol.UDP_ANNOUNCE_MAGIC) continue
                val device = lan.fromPeer(packet.address, reply.port, reply.tvId, reply.tvName, reply.version) ?: continue
                found[device.host + ":" + device.port] = device
            }
        }
    }
    found.values.toList()
}

internal suspend fun discoverTvs(lan: Lan): List<TvDevice> = withContext(Dispatchers.IO) {
    require(lan.privateNetwork())
    suspend fun attempt(kind: String, action: suspend () -> List<TvDevice>) = try {
        action()
    } catch (failure: CancellationException) {
        throw failure
    } catch (failure: Exception) {
        System.err.println("event=tv_discovery_failed transport=$kind cause=" + failure.javaClass.simpleName)
        emptyList()
    }
    val udp = async { attempt("udp") { discoverTvUdp(lan) } }
    val mdns = attempt("mdns") {
        JmDNS.create(lan.address, "Euthopiar").use { service ->
            // A freshly started receiver probes its name before announcing.
            // Keep the collector alive for both announcements on a cold scan.
            val responses = service.list(SERVICE, 2200).ifEmpty {
                ensureActive()
                service.list(SERVICE, 4400)
            }
            responses.take(32).mapNotNull { info ->
                val ip = info.inet4Addresses.firstOrNull(lan::contains) ?: return@mapNotNull null
                lan.fromPeer(ip, info.port, info.getPropertyString("tv_id").orEmpty(),
                    info.getPropertyString("tv_name") ?: info.name, info.getPropertyString("v"))
            }
        }
    }
    (udp.await() + mdns).distinctBy { it.host to it.port }.sortedBy { it.name }
}

internal class TvAdvertisement(private val lan: Lan, private val info: TvInfoResponse) : AutoCloseable {
    private var dns: JmDNS? = null
    private val udp = DatagramSocket(null)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val discoveryPort get() = udp.localPort

    fun start(port: Int = UDP_PORT, multicast: Boolean = true): List<String> {
        val failed = mutableListOf<String>()
        require(lan.privateNetwork())
        try {
            udp.bind(InetSocketAddress(if (lan.address.isLoopbackAddress) lan.address else null, port))
            val bytes = tvJson.encodeToString(TvUdpReplyPacket(TvCompanionProtocol.UDP_ANNOUNCE_MAGIC, info.tvId,
                info.tvName, info.port, info.appVersion, info.protocolVersion)).encodeToByteArray()
            scope.launch {
                val buffer = ByteArray(1025)
                try {
                    while (isActive) {
                        val query = DatagramPacket(buffer, buffer.size)
                        udp.receive(query)
                        if (query.length >= buffer.size || !lan.contains(query.address)) continue
                        val magic = try {
                            tvJson.parseToJsonElement(decodeDocument(buffer.copyOf(query.length)))
                                .let { it as? kotlinx.serialization.json.JsonObject }?.get("magic")
                        } catch (_: IllegalArgumentException) { continue }
                        if (magic != kotlinx.serialization.json.JsonPrimitive(TvCompanionProtocol.UDP_DISCOVER_MAGIC)) continue
                        udp.send(DatagramPacket(bytes, bytes.size, query.socketAddress))
                        delay(75)
                    }
                } catch (failure: IOException) {
                    if (!udp.isClosed) System.err.println("event=tv_udp_failed cause=" + failure.javaClass.simpleName)
                }
            }
        } catch (failure: IOException) {
            System.err.println("event=tv_udp_bind_failed cause=" + failure.javaClass.simpleName)
            failed.add("UDP")
            udp.close()
        }
        if (multicast) {
            try {
                val instance = JmDNS.create(lan.address, "euthopiar-" + info.tvId.take(8))
                dns = instance
                instance.registerService(ServiceInfo.create(SERVICE, info.tvName, info.port, 0, 0, mapOf(
                    "tv_id" to info.tvId, "tv_name" to info.tvName, "v" to info.appVersion)))
            } catch (failure: IOException) {
                System.err.println("event=tv_mdns_failed cause=" + failure.javaClass.simpleName)
                failed.add("mDNS")
                dns?.close()
                dns = null
            }
        }
        return failed
    }

    override fun close() {
        scope.cancel()
        udp.close()
        dns?.close()
    }
}
