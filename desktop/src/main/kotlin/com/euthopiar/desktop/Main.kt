@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.euthopiar.desktop

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.v2.Window
import androidx.compose.ui.window.v2.rememberWindowStateWithBounds
import com.euthopiar.core.addons.ManagedAddon
import com.euthopiar.core.model.MediaItem
import com.euthopiar.data.cache.CacheCategory
import com.euthopiar.data.local.AppDatabase
import com.euthopiar.ui.theme.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.util.concurrent.atomic.AtomicBoolean

const val DISCLAIMER = "Euthopiar does not host, provide, or distribute media content; all metadata and streams come from third-party plugins and addons configured by the user."

enum class Page { Home, Search, Library, Settings }

class Session(val platform: Platform, val paths: AppPaths, val catalog: Catalog, val cache: DesktopCache) : AutoCloseable {
    private var vault: Vault? = null
    private val codec = Json { ignoreUnknownKeys = true }
    var settings by mutableStateOf(Settings())
        private set
    var addons by mutableStateOf<List<ManagedAddon>>(emptyList())
        private set
    var page by mutableStateOf(Page.Home)
    private var selection by mutableStateOf<MediaItem?>(null)
    var selected: MediaItem?
        get() = selection
        set(value) {
            if (value == null || value.id != requestedEpisode?.mediaId) requestedEpisode = null
            selection = value
        }
    var playing by mutableStateOf<Selection?>(null)
    var warning by mutableStateOf<String?>(null)
    var busy by mutableStateOf(false)
    var unlocked by mutableStateOf(false)
        private set
    var needsPassword by mutableStateOf(false)
        private set
    val playerLocator = platform.playerLocator()
    var requestedEpisode: com.euthopiar.data.repository.PlaylistItem? = null
    val playlists = Playlists(paths.data.resolve("user_playlists.enc")) { create ->
        if (settings.playlistKey == null && create) {
            val newKey = java.util.Base64.getEncoder().encodeToString(nonce(32))
            update { it.copy(playlistKey = it.playlistKey ?: newKey) }
        }
        settings.playlistKey
    }
    val trackers = Trackers(this)
    val downloads = Downloads(this)
    val debrid = com.euthopiar.core.debrid.DebridManager()
    private val settingsLock = Mutex()
    val commands = Channel<PlayerCommand>(capacity = 32)
    var stopping by mutableStateOf(false)
    var exiting by mutableStateOf(false)
    private val closed = AtomicBoolean()

    suspend fun task(message: String, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        warning = null
        try {
            action()
        } catch (failure: TimeoutCancellationException) {
            System.err.println("event=session_timeout")
            warning = "The operation timed out. Please try again."
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: Exception) {
            System.err.println("event=session_failure cause=${failure.javaClass.simpleName} site=${failure.stackTrace.firstOrNull { it.className.startsWith("com.euthopiar.") }}")
            warning = message
        } finally {
            busy = false
        }
    }

    suspend fun open(password: CharArray? = null) {
        val store = withContext(Dispatchers.IO) {
            if (password == null) systemVault(platform, paths.config)
            else EncryptedVault(paths.config.resolve("preferences.enc"), password)
        }
        if (store == null) {
            needsPassword = true
            return
        }
        try {
            settings = withContext(Dispatchers.IO) {
                val data = store.get()
                if (data == null) Settings() else codec.decodeFromString<Settings>(data)
            }
        } catch (failure: Exception) {
            if (store is EncryptedVault) store.close()
            throw failure
        }
        vault = store
        withContext(Dispatchers.IO) { cache.maintain(settings.maxMb, settings.days) }
        try {
            playlists.load()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            System.err.println("event=playlists_unavailable cause=${failure.javaClass.simpleName}")
            warning = "Your playlist file could not be opened. It will be preserved until you restore the file or its key."
        }
        downloads.restore()
        addons = catalog.restore(settings.addons)
        if (addons.size != settings.addons.size) warning = "Some addons could not be reached. Their settings are preserved."
        // Changing this value disposes the setup coroutine's composition. Do it only
        // after the last suspending restore operation has completed.
        needsPassword = false
        unlocked = true
    }

    suspend fun update(change: (Settings) -> Settings) = settingsLock.withLock {
        val value = change(settings)
        val target = checkNotNull(vault)
        withContext(Dispatchers.IO) { target.save(codec.encodeToString(value)) }
        settings = value
    }

    suspend fun add(url: String) {
        val addon = catalog.install(url)
        update { it.copy(addons = (it.addons + addon.manifestUrl).distinct()) }
        addons = addons.filterNot { it.manifestUrl == addon.manifestUrl } + addon
        page = Page.Home
    }

    suspend fun remove(url: String) {
        update { it.copy(addons = it.addons - url) }
        addons = addons.filterNot { it.manifestUrl == url }
    }

    fun back() {
        when {
            playing != null -> stopping = true
            selected != null -> selected = null
            else -> page = Page.Home
        }
    }

    fun navigate(next: Page) {
        selected = null
        page = next
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        downloads.close()
        trackers.close()
        (vault as? EncryptedVault)?.close()
        catalog.transport.close()
        catalog.db.close()
        cache.clear(CacheCategory.P2P_TORRENT)
    }
}

fun main(args: Array<String>) {
    val platform = Platform.current()
    if (args.size == 3 && args[0] == "--playback-worker") return runPlaybackWorker(platform, args[1].toLong(), args[2])
    platform.configure()
    if (args.contentEquals(arrayOf("--check-runtime"))) {
        try {
            androidx.sqlite.driver.bundled.BundledSQLiteDriver().open(":memory:").use { db ->
                db.prepare("SELECT sqlite_version()").use {
                    check(it.step())
                    println("event=sqlite_ready version=${it.getText(0)}")
                }
            }
            Mpv(platform, headless = true).use { println("event=media_ready version=${it.probe()}") }
        } catch (failure: LinkageError) {
            System.err.println("event=runtime_link_failed cause=${failure.javaClass.simpleName}")
            kotlin.system.exitProcess(2)
        } catch (failure: Exception) {
            System.err.println("event=runtime_check_failed cause=${failure.javaClass.simpleName}")
            kotlin.system.exitProcess(3)
        }
        return
    }
    val paths = AppPaths.resolve(platform, "--portable" in args).prepare()
    val lock = try {
        paths.acquire()
    } catch (failure: IllegalStateException) {
        System.err.println("event=instance_lock_busy")
        return
    }
    lock.use {
        val cache = DesktopCache(paths.cache, paths.downloads)
        val session = Session(platform, paths, Catalog(Transport(), AppDatabase.open(paths.database)), cache)
        session.use { runDesktop(it) }
    }
}

private fun runDesktop(session: Session) = application(exitProcessOnExit = false) {
    val state = rememberWindowStateWithBounds(initialSize = DpSize(1240.dp, 820.dp))
    val fullscreen = {
        state.requestPlacement(if (state.placement == WindowPlacement.Fullscreen) WindowPlacement.Floating else WindowPlacement.Fullscreen)
    }
    LaunchedEffect(session.exiting, session.playing) {
        if (session.exiting && session.playing == null) exitApplication()
    }
    Window(
        title = "Euthopiar",
        state = state,
        minSize = DpSize(720.dp, 540.dp),
        onCloseRequest = { session.exiting = true; session.stopping = true },
        onPreviewKeyEvent = { event ->
            when {
                event.type != KeyEventType.KeyDown -> false
                event.key == Key.Escape -> {
                    if (state.placement == WindowPlacement.Fullscreen) fullscreen() else session.back()
                    true
                }
                session.playing != null -> {
                    if (event.key == Key.F) { fullscreen(); true }
                    else keyActions[event.key]?.let { session.commands.trySend(it).isSuccess } ?: false
                }
                event.isCtrlPressed && event.key in listOf(Key.K, Key.F) ||
                    (event.key == Key.Slash && session.page == Page.Home) -> {
                    session.navigate(Page.Search)
                    true
                }
                else -> false
            }
        }
    ) {
        MaterialTheme(
            typography = com.euthopiar.ui.theme.Typography.copy(
                labelLarge = AppTypography.labelLarge.copy(color = Color.Unspecified),
                labelMedium = AppTypography.labelMedium.copy(color = Color.Unspecified)
            ),
            shapes = AppShapes,
            colorScheme = darkColorScheme(primary = TextPrimary, onPrimary = Background,
                background = Background, surface = SurfaceLow, onSurface = TextPrimary)
        ) {
            Surface(Modifier.fillMaxSize(), color = Background) {
                val selection = session.playing
                if (selection == null) Browser(session) else Player(session, selection, fullscreen)
            }
        }
    }
}

private val keyActions = mapOf(
    Key.Spacebar to Control.Pause, Key.DirectionLeft to Control.Back, Key.DirectionRight to Control.Forward,
    Key.DirectionUp to Control.Louder, Key.DirectionDown to Control.Quieter, Key.M to Control.Mute,
    Key.S to Control.Subtitle, Key.A to Control.Audio, Key.LeftBracket to Control.Slower, Key.RightBracket to Control.Faster,
    Key.Comma to Control.EarlierAudio, Key.Period to Control.LaterAudio,
    Key.Minus to Control.EarlierSubtitle, Key.Equals to Control.LaterSubtitle
)
