package com.euthopiar.desktop

import com.euthopiar.core.debrid.DebridProviderType
import com.euthopiar.core.model.*
import com.euthopiar.core.streams.StreamItem
import com.euthopiar.core.streams.StreamSubtitle
import com.euthopiar.data.tv.*
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withLock

internal fun Session.prepareHandoff(item: MediaItem, episode: EpisodeItem?, source: StreamItem?,
    position: Long, duration: Long) {
    try {
        showRemote(handoff(item, episode, profileId, source, position, duration))
    } catch (failure: IllegalArgumentException) {
        System.err.println("event=tv_invalid_handoff cause=" + failure.javaClass.simpleName)
        warning = "This source cannot be shared. Try another stream or send the title from Details."
    }
}

internal suspend fun Session.prepareDetailsHandoff(item: MediaItem, episode: EpisodeItem?, source: StreamItem?) {
    var resume: Pair<Long, Long>? = null
    task("Could not read progress for this title. Please retry.") {
        val progress = catalog.tvProgress(item, episode)
        resume = (progress?.currentPositionMs ?: 0L) to (progress?.durationMs ?: 0L)
    }
    resume?.let { (position, duration) ->
        if (selected == item && playing == null) prepareHandoff(item, episode, source, position, duration)
    }
}

internal suspend fun Session.startReceiver(lan: Lan, port: Int = TvCompanionProtocol.DEFAULT_PORT,
    advertise: Boolean = true, clock: () -> Long = { System.nanoTime() / 1_000_000 }) {
    check(canManage && tvAllowed && receiver == null && lan.privateNetwork())
    val id = settings.receiverId ?: UUID.randomUUID().toString().also { value ->
        update { it.copy(receiverId = value) }
    }
    val new = TvServer(this, lan, id, port, clock)
    var installed = false
    try {
        withContext(Dispatchers.IO) { new.start(advertise) }
        check(canManage && tvAllowed && receiver == null)
        receiver = new
        installed = true
    } finally {
        if (!installed) withContext(NonCancellable + Dispatchers.IO) { new.close() }
    }
}

internal suspend fun Session.stopReceiver() {
    val previous = receiver
    receiver = null
    allowTvConfig = false
    withContext(NonCancellable + Dispatchers.IO) { previous?.close() }
}

internal fun Session.receiverActive() = canManage && tvAllowed && !managing && receiver != null

internal suspend fun Session.remoteCommand(command: TvRemoteCommand): Boolean = withContext(Dispatchers.Main) {
    if (!receiverActive() || busy || remoteDialog) return@withContext false
    val key = command.command
    if (playing != null) {
        val action = when (key) {
            "pause" -> Adjust(Parameter.Paused, 1.0)
            "play" -> Adjust(Parameter.Paused, 0.0)
            "play_pause", "dpad_center" -> Control.Pause
            "dpad_left" -> Control.Back
            "dpad_right" -> Control.Forward
            "volume_up", "dpad_up" -> Control.Louder
            "volume_down", "dpad_down" -> Control.Quieter
            "mute" -> Control.Mute
            "stop", "back", "home" -> Navigate.Stop
            "next_episode" -> Navigate.Next
            "prev_episode" -> Navigate.Previous
            "seek_relative", "seek_to" -> {
                val state = receiver?.now?.value ?: return@withContext false
                val amount = command.valueMs?.coerceIn(-86_400_000L, 86_400_000L) ?: return@withContext false
                val target = if (key == "seek_relative") state.positionMs + amount else amount
                Adjust(Parameter.SeekMs, target.coerceIn(0L, state.durationMs.takeIf { it > 0 } ?: 86_400_000L).toDouble())
            }
            else -> return@withContext false
        }
        return@withContext commands.trySend(action).isSuccess
    }
    when (key) {
        "back" -> back()
        "home" -> navigate(Page.Home)
        "menu" -> navigate(Page.Search)
        "text_input" -> {
            val query = command.text ?: return@withContext false
            if (query.length > 2048 || query.any(Char::isISOControl)) return@withContext false
            navigate(Page.Search)
            remoteSearch = query
        }
        "dpad_up", "dpad_down", "dpad_left", "dpad_right", "dpad_center" -> {
            if (page == Page.Settings || addons.isEmpty()) return@withContext false
            return@withContext moveRemoteFocus?.invoke(key) == true
        }
        else -> return@withContext false
    }
    true
}

private fun remoteHttps(url: String?): String? = remoteLink(url)?.takeIf { checkedUrl(it).isHttps }

internal suspend fun Session.receiveHandoff(payload: TvHandoffPayload): Boolean = remoteChanges.withLock {
    val owner = receiver ?: return@withLock false
    if (!receiverActive() || busy || playing != null) return@withLock false
    val value = payload.safeForTv()
    // Remote profile IDs are metadata only. A controller cannot switch, create or unlock local profiles.
    val item = MediaItem(value.mediaId, value.title.ifBlank { value.mediaId }, "", value.posterUrl,
        value.backdropUrl, MediaType.valueOf(value.mediaType.uppercase()), provider = value.provider)
    val playingEpisode = value.episodeData?.let {
        require(it.length <= 8192)
        EpisodeItem(it, value.episodeTitle.orEmpty(), value.seasonNumber ?: 1, value.episodeNumber ?: 1, it)
    }
    val url = value.streamUrl?.takeIf { it.startsWith("https://", true) }?.let(::remoteHttps)
    var episodes = emptyList<EpisodeItem>()
    var episode = playingEpisode
    val source = if (url != null) {
        val sub = value.subtitleUrl?.takeIf { it.startsWith("https://", true) }?.let(::remoteHttps)
        StreamItem(url = url, addonId = "companion", addonName = "TV Companion", headers = value.streamHeaders,
            externalSubtitles = if (sub != null) listOf(StreamSubtitle(sub, "und", value.subtitleLabel)) else emptyList(),
            container = if (value.isM3u8) StreamContainer.HLS else StreamContainer.AUTO)
    } else {
        if (item.type == MediaType.TV_SERIES || item.type == MediaType.ANIME) {
            episodes = catalog.detail(addons, item)?.episodes.orEmpty()
            episode = episodes.find { it.data == value.episodeData } ?: episodes.find {
                it.seasonNumber == value.seasonNumber && it.episodeNumber == value.episodeNumber
            } ?: playingEpisode
        }
        catalog.streams(addons, item, episode).firstOrNull {
            it.playableDirectUrl?.startsWith("https://", true) == true && remoteLink(it.playableDirectUrl) != null
        } ?: return@withLock false
    }
    val direct = requireNotNull(source.playableDirectUrl)
    require(!source.isTorrentStream && source.container != StreamContainer.P2P &&
        !direct.substringBefore('?').endsWith(".torrent", true))
    validateStreamHeaders(source.headers)
    withContext(Dispatchers.Main) {
        if (receiver !== owner || !receiverActive() || busy || playing != null) return@withContext false
        val position = value.positionMs.coerceAtMost(value.durationMs.takeIf { it > 0 } ?: 86_400_000L)
        remoteDialog = false
        playing = Selection(item, episode, source, episodes = episodes, startMs = position)
        true
    }
}

internal suspend fun Session.receiveConfig(incoming: TvConfigPushPayload): TvAck = remoteChanges.withLock {
    val owner = receiver
    check(receiverActive() && allowTvConfig && !busy)
    require(incoming.repoUrls.size <= 20 && incoming.stremioAddonUrls.size <= 20)
    val repos = incoming.repoUrls.map { requireNotNull(remoteHttps(it)) }.distinct() - settings.tvRepositories.toSet()
    val urls = incoming.stremioAddonUrls.map { requireNotNull(remoteHttps(it)) }.distinct() - settings.addons.toSet()
    val keys = mapOf(DebridProviderType.REAL_DEBRID to incoming.realDebridApiKey,
        DebridProviderType.ALL_DEBRID to incoming.allDebridApiKey, DebridProviderType.TORBOX to incoming.torBoxApiKey)
        .mapNotNull { (kind, key) -> key?.trim()?.takeIf { it.isNotEmpty() }?.let {
            require(it.length <= 4096 && it.none(Char::isISOControl))
            kind to it
        } }.toMap()
    val installed = withTimeout(7500) { urls.map { catalog.install(it) } }
    withContext(Dispatchers.Main) {
        check(receiver === owner && receiverActive() && allowTvConfig && !busy)
        allowTvConfig = false
        update {
            check(receiver === owner && receiverActive())
            it.copy(addons = (it.addons + installed.map { addon -> addon.manifestUrl }).distinct(),
                tvRepositories = (it.tvRepositories + repos).distinct(), debrid = it.debrid + keys,
                importedDebridEnabled = incoming.debridEnabled ?: it.importedDebridEnabled,
                tvProvider = incoming.activeDebridProvider?.let(DebridProviderType::fromId) ?: it.tvProvider)
        }
        acceptImported(installed)
        TvAck(true, reposAdded = repos.size, addonsAdded = installed.size, debridUpdated = keys.isNotEmpty())
    }
}
