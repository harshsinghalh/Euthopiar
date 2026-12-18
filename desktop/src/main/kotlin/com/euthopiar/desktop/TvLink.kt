package com.euthopiar.desktop

import com.euthopiar.core.debrid.DebridProviderType
import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.StreamContainer
import com.euthopiar.core.streams.StreamItem
import com.euthopiar.data.tv.*
import java.net.Inet4Address
import java.net.InetAddress
import java.net.URI
import java.net.URLDecoder
import java.util.HexFormat
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal val tvJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }
internal const val TV_LIMIT = 128 * 1024
internal const val TV_VERSION = "1.9.2"
internal fun tvToken() = HexFormat.of().formatHex(nonce(32))

@Serializable
data class TvLink(val device: TvDevice, val token: String, val disconnected: Boolean = false) {
    init {
        require(device.port in 1..65535 && token.length in 1..512 && token.all { it.code in 33..126 })
        tvAddress(device.host)
    }
    override fun toString() = "TvLink(redacted)"
}

@Serializable
data class TvController(val name: String, val digest: String)

@Serializable
internal data class TvAck(val ok: Boolean = false, val error: String? = null,
    val reposAdded: Int = 0, val addonsAdded: Int = 0, val debridUpdated: Boolean = false)

internal fun tvAddress(host: String): Inet4Address {
    val parts = host.split('.')
    require(parts.size == 4 && parts.all { it.toIntOrNull() in 0..255 && it.toInt().toString() == it })
    val ip = InetAddress.getByAddress(parts.map { it.toInt().toByte() }.toByteArray()) as Inet4Address
    require(ip.isSiteLocalAddress || ip.isLoopbackAddress)
    return ip
}

internal fun tvEndpoint(input: String): Pair<String, Int> {
    val raw = input.trim()
    require(raw.matches(Regex("[0-9.]+(:[0-9]{1,5})?")))
    val endpoint = requireNotNull(TvEndpointParser.parseHostPort(raw))
    tvAddress(endpoint.first)
    return endpoint
}

internal fun tvPin(pin: String) = pin.length == 6 && pin.all { it in '0'..'9' }

internal fun tvPairUri(input: String): TvPairUriData {
    require(input.length <= 2048)
    val uri = URI(input.trim())
    require(uri.rawUserInfo == null && uri.port == -1 && uri.fragment == null && uri.path.isNullOrEmpty())
    val fields = requireNotNull(uri.rawQuery).split('&').map {
        URLDecoder.decode(it.substringBefore('='), Charsets.UTF_8) to
            URLDecoder.decode(it.substringAfter('=', ""), Charsets.UTF_8)
    }
    val values = fields.toMap()
    require(fields.size == values.size && tvPin(values["pin"].orEmpty()))
    values["port"]?.let { require(it.toIntOrNull() in 1..65535) }
    tvAddress(requireNotNull(values["host"]))
    return requireNotNull(TvPairUriParser.parse(input))
}

internal fun remoteLink(raw: String?): String? {
    if (raw.isNullOrBlank() || raw.length > 16384 || raw.any(Char::isISOControl) ||
        TvHandoffSanitizer.isLocalOnlyUrl(raw)) return null
    val url = raw.toHttpUrlOrNull() ?: return null
    if (url.username.isNotEmpty() || url.password.isNotEmpty()) return null
    val host = url.host.trimEnd('.')
    if (host == "localhost" || host.endsWith(".localhost") || host == "::" || host == "::1" ||
        host == "0.0.0.0" || host.startsWith("127.")) return null
    if (host.matches(Regex("(?i)(?:0x[0-9a-f]+|[0-9]+)(?:\\.(?:0x[0-9a-f]+|[0-9]+))*"))) {
        val parts = host.split('.')
        if (parts.size != 4 || parts.any { it.toIntOrNull() !in 0..255 || it.toInt().toString() != it }) return null
    }
    return raw
}

internal fun TvHandoffPayload.safeForTv(): TvHandoffPayload {
    val url = remoteLink(streamUrl)
    val subtitle = remoteLink(subtitleUrl)
    if (url != null) validateStreamHeaders(streamHeaders)
    require(mediaId.isNotBlank() && mediaId.length <= 512 && title.length <= 1024 &&
        action == "play" && positionMs >= 0 && durationMs >= 0)
    return TvHandoffSanitizer.sanitizeForRemoteTv(copy(
        streamUrl = url, posterUrl = remoteLink(posterUrl), backdropUrl = remoteLink(backdropUrl),
        subtitleUrl = subtitle, streamHeaders = if (url == null) emptyMap() else streamHeaders))
}

internal fun handoff(item: MediaItem, episode: com.euthopiar.core.model.EpisodeItem?, profile: String,
    stream: StreamItem?, position: Long, duration: Long): TvHandoffPayload {
    val direct = stream?.takeUnless { it.isTorrentStream || it.container == StreamContainer.P2P ||
        it.playableDirectUrl?.substringBefore('?')?.endsWith(".torrent", true) == true }
    val sub = direct?.externalSubtitles?.firstOrNull()?.takeIf { it.headers.isNullOrEmpty() }
    return TvHandoffPayload(
        mediaId = item.id, title = item.title, mediaType = item.type.name, provider = item.provider,
        episodeData = episode?.data, episodeTitle = episode?.title, seasonNumber = episode?.seasonNumber,
        episodeNumber = episode?.episodeNumber, positionMs = position.coerceAtLeast(0),
        durationMs = duration.coerceAtLeast(0), posterUrl = item.posterUrl, backdropUrl = item.backdropUrl,
        streamUrl = direct?.playableDirectUrl, streamHeaders = direct?.headers.orEmpty(),
        isM3u8 = direct?.container == StreamContainer.HLS ||
            direct?.playableDirectUrl?.substringBefore('?')?.endsWith(".m3u8", true) == true,
        subtitleUrl = sub?.url, subtitleLabel = sub?.name ?: sub?.language, profileId = profile
    ).safeForTv()
}

internal fun Settings.tvConfig(includeAddons: Boolean, provider: DebridProviderType?): TvConfigPushPayload {
    require(includeAddons || provider != null)
    if (provider != null) require(!debrid[provider].isNullOrBlank() && provider != DebridProviderType.NONE)
    val keys = if (provider == null) emptyMap() else debrid
    return TvConfigPushPayload(
        repoUrls = if (includeAddons) tvRepositories.mapNotNull(::remoteLink) else emptyList(),
        stremioAddonUrls = if (includeAddons) addons.mapNotNull(::remoteLink) else emptyList(),
        activeDebridProvider = provider?.name, realDebridApiKey = keys[DebridProviderType.REAL_DEBRID],
        allDebridApiKey = keys[DebridProviderType.ALL_DEBRID], torBoxApiKey = keys[DebridProviderType.TORBOX],
        debridEnabled = if (provider == null) null else true
    )
}
