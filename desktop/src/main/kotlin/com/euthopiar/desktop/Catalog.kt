package com.euthopiar.desktop

import com.euthopiar.core.addons.*
import com.euthopiar.core.model.*
import com.euthopiar.core.streams.StreamItem
import com.euthopiar.core.streams.StreamParser
import com.euthopiar.data.local.*
import com.euthopiar.data.sync.SyncCoordinator
import com.euthopiar.ui.search.rankSearchResultsBestMatch
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.Serializable

@Serializable
data class Settings(
    val captions: CaptionPreferences? = null,
    val pairedTv: TvLink? = null,
    val tvRepositories: List<String> = emptyList(),
    val receiverId: String? = null,
    val tvControllers: List<TvController> = emptyList(),
    val importedDebridEnabled: Boolean = true,
    val tvProvider: com.euthopiar.core.debrid.DebridProviderType? = null,
    val addons: List<String> = emptyList(),
    val downloads: List<Transfer> = emptyList(),
    val classifications: Map<String, String> = emptyMap(),
    val customPlayer: ExternalPlayer? = null,
    val playlistKey: String? = null,
    val cacheKey: String? = null,
    val scale: String = "balanced",
    val maxMb: Int = 500,
    val days: Int = 7,
    val trakt: com.euthopiar.core.sync.trakt.TraktTokenResponse? = null,
    val simkl: com.euthopiar.core.sync.simkl.SimklTokenResponse? = null,
    val redirect: String? = null,
    val debrid: Map<com.euthopiar.core.debrid.DebridProviderType, String> = emptyMap()
)

data class Shelf(val name: String, val items: List<MediaItem>)
data class Selection(val item: MediaItem, val episode: EpisodeItem?, val source: StreamItem, val local: java.nio.file.Path? = null,
    val episodes: List<EpisodeItem> = emptyList(), val startMs: Long? = null) {
    fun neighbor(offset: Int): EpisodeItem? {
        val index = episodes.indexOf(episode ?: return null)
        return if (index < 0) null else episodes.getOrNull(index + offset)
    }
}

fun MediaItem.resourceType() = url.removePrefix("stremio_type:").takeIf {
    url.startsWith("stremio_type:") && it.matches(Regex("[a-zA-Z0-9_-]+"))
} ?: when (type) {
    MediaType.TV_SERIES -> "series"
    MediaType.MOVIE -> "movie"
    MediaType.ANIME -> "anime"
    MediaType.LIVE_TV -> "tv"
}

private fun mediaType(name: String?) = MediaType.entries.find { it.name == name } ?: MediaType.MOVIE

fun WatchlistEntity.asItem() = MediaItem(mediaId, title, "", posterUrl, backdropUrl, mediaType(mediaType), year, rating?.toString())
fun PlaybackHistoryEntity.asItem() = MediaItem(mediaId, title, "", posterUrl, backdropUrl, mediaType(mediaType), provider = provider)

class Catalog(val transport: Transport, val db: AppDatabase, private val profile: DesktopProfile) {
    private val denied = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    fun permits(item: MediaItem) = !profile.kids || (item.id !in denied && FamilyFilter.accepts(item))

    fun restoreClassifications(entries: Map<String, String>) {
        if (profile.kids) denied.addAll(entries.filterValues { it == "blocked" }.keys)
    }
    private fun providers(addons: List<ManagedAddon>) =
        if (profile.kids) addons.filter(FamilyFilter::accepts) else addons
    private val requests = Semaphore(6)

    private suspend fun <I, T> collect(
        inputs: List<I>, block: suspend (I) -> T
    ): List<T> = coroutineScope {
        val responses = inputs.map { arg ->
            async(Dispatchers.IO) {
                requests.withPermit {
                    try {
                        Result.success(block(arg))
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        System.err.println("event=addon_request_failed cause=${error.javaClass.simpleName}")
                        Result.failure<T>(error)
                    }
                }
            }
        }.awaitAll()
        if (responses.isNotEmpty() && responses.none { it.isSuccess }) {
            throw IllegalStateException("No configured addon responded successfully.", responses.first().exceptionOrNull())
        }
        responses.mapNotNull { it.getOrNull() }
    }

    suspend fun install(url: String): ManagedAddon = withContext(Dispatchers.IO) {
        val normalized = checkedUrl(url.trim()).toString()
        val manifest = AddonManifestParser.parse(normalized, transport.json(normalized))
        require(!manifest.behaviorHints.configurationRequired) { "Configure this addon on its provider site first." }
        require(manifest.catalogs.size <= 250 && manifest.catalogs.all { it.type.matches(Regex("[A-Za-z0-9_-]+")) })
        ManagedAddon(normalized, manifest)
    }

    suspend fun restore(urls: List<String>) = providers(collect(urls) { install(it) })

    suspend fun rows(addons: List<ManagedAddon>, query: String): List<Shelf> {
        val definitions = if (query.isBlank()) buildHomeCatalogDefinitions(providers(addons)) else buildSearchCatalogDefinitions(providers(addons))
        val shelves = collect(definitions) { row ->
            val url = row.buildCatalogUrl(search = query)
            val raw = if (query.isBlank()) transport.metadata(url) else transport.json(url)
            val items = HomeCatalogParser.parseCatalog(raw, row.addonName)
            Shelf(row.defaultTitle, items.filter(::permits))
        }.filter { it.items.isNotEmpty() }
        if (query.isBlank()) return shelves
        val results = shelves.flatMap { it.items }.distinctBy { it.id to it.type }
        return listOf(Shelf("Search results", rankSearchResultsBestMatch(results, query)))
    }

    suspend fun detail(addons: List<ManagedAddon>, item: MediaItem): MediaDetail? {
        require(permits(item))
        val type = item.resourceType()
        val providers = providers(addons).filter { it.manifest?.supportsResource("meta", type, item.id) == true }
            .sortedByDescending { it.displayTitle == item.provider }
        val details = collect(providers) {
            val url = buildAddonResourceUrl(it.manifestUrl, "meta", type, item.id)
            requireNotNull(AddonMetaParser.parseMeta(transport.metadata(url), it.displayTitle))
        }
        if (profile.kids && details.any { !FamilyFilter.accepts(item, it) }) {
            denied.add(item.id)
            throw RestrictedTitle()
        }
        return details.firstOrNull()
    }

    suspend fun streams(addons: List<ManagedAddon>, item: MediaItem, episode: EpisodeItem?): List<StreamItem> {
        val id = episode?.data ?: item.id
        require(permits(item))
        val type = item.resourceType()
        return collect(providers(addons).filter { it.manifest?.supportsStream(type, id) == true }) {
            val raw = transport.json(buildAddonResourceUrl(it.manifestUrl, "stream", type, id))
            StreamParser.parse(raw, it.displayTitle, requireNotNull(it.manifest).id)
        }.flatten().filter { stream ->
            val url = stream.playableDirectUrl
            url != null && !stream.isTorrentStream && stream.container != StreamContainer.P2P &&
                !url.substringBefore('?').endsWith(".torrent", true)
        }
    }

    suspend fun toggle(item: MediaItem) = SyncCoordinator.dataMutex.withLock {
        require(!profile.guest && permits(item))
        val dao = db.watchlistDao()
        val current = dao.getRawItem(item.id, profile.id)
        if (current != null && !current.isDeleted) dao.softDelete(item.id, profile.id)
        else dao.insert(WatchlistEntity(profileId = profile.id,
            mediaId = item.id, title = item.title, posterUrl = item.posterUrl, backdropUrl = item.backdropUrl,
            mediaType = item.type.name, rating = item.rating?.toDoubleOrNull(), year = item.year,
            clientUpdatedAtMs = maxOf(System.currentTimeMillis(), (current?.clientUpdatedAtMs ?: 0L) + 1)
        ))
    }

    private fun Selection.historyId() = PlaybackHistoryEntity.buildId(
        item.provider, item.id, episode?.seasonNumber, episode?.episodeNumber, profile.id
    )

    suspend fun tvProgress(item: MediaItem, episode: EpisodeItem?) = db.playbackHistoryDao().getProgress(
        PlaybackHistoryEntity.buildId(item.provider, item.id, episode?.seasonNumber, episode?.episodeNumber, profile.id)
    )?.takeUnless { it.isCompleted }

    suspend fun resume(selection: Selection) = if (profile.guest) 0L else db.playbackHistoryDao().getProgress(selection.historyId())
        ?.takeUnless { it.isCompleted }?.currentPositionMs ?: 0L

    suspend fun record(selection: Selection, state: PlaybackState) = SyncCoordinator.dataMutex.withLock {
        if (profile.guest || !permits(selection.item)) return@withLock
        if (state.positionMs <= 1000 && !state.finished) return@withLock
        val item = selection.item
        val ep = selection.episode
        val dao = db.playbackHistoryDao()
        val key = selection.historyId()
        val previous = dao.getRawById(key)
        val now = maxOf(System.currentTimeMillis(), (previous?.clientUpdatedAtMs ?: 0L) + 1)
        dao.upsert(PlaybackHistoryEntity(profileId = profile.id,
            id = key, mediaId = item.id, title = item.title, episodeTitle = ep?.title, seasonNumber = ep?.seasonNumber,
            episodeNumber = ep?.episodeNumber, posterUrl = item.posterUrl, backdropUrl = item.backdropUrl,
            currentPositionMs = state.positionMs, durationMs = state.durationMs, isCompleted = state.finished,
            provider = item.provider, mediaType = item.type.name, episodeData = ep?.data, clientUpdatedAtMs = now
        ))
    }
}

internal class RestrictedTitle : IllegalStateException("Age classification unavailable for this profile")
