@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.euthopiar.desktop

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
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
import java.util.concurrent.atomic.AtomicBoolean

const val DISCLAIMER = "Euthopiar does not host, provide, or distribute media content; all metadata and streams come from third-party plugins and addons configured by the user."

enum class Page { Home, Search, Library, Settings }

class DesktopHost(val platform: Platform, private val root: AppPaths) : AutoCloseable {
    val profiles = Profiles()
    var current by mutableStateOf(create(PRIMARY_ID))
        private set

    private fun create(id: String): Session {
        val profile = profiles.profile(id)
        val paths = profile.paths(root)
        val cache = DesktopCache(paths.cache, paths.downloads)
        return Session(this, id, paths, Catalog(Transport(if (profile.guest) null else cache), AppDatabase.open(paths.database), profile), cache)
    }

    suspend fun enter(from: Session, id: String, pin: String): Boolean {
        check(from === current && from.gated && from.unlocked && from.playing == null)
        if (!profiles.authenticate(id, pin)) return false
        if (from.profileId == id && !from.profile.guest) {
            if (!from.ready) from.restore()
            from.gated = false
            from.tv.restore()
            return true
        }
        val next = withContext(NonCancellable + Dispatchers.IO) { create(id) }
        var restored = false
        try {
            currentCoroutineContext().ensureActive()
            next.restore()
            restored = true
        } finally {
            if (!restored) withContext(NonCancellable + Dispatchers.IO) { next.close() }
        }
        withContext(NonCancellable) {
            next.exiting = from.exiting
            current = next
            next.tv.restore()
            withContext(Dispatchers.IO) { from.close() }
        }
        return true
    }

    override fun close() {
        try { current.close() } finally { profiles.close() }
    }
}

class Session(val host: DesktopHost, val profileId: String, val paths: AppPaths, val catalog: Catalog,
    val cache: DesktopCache) : AutoCloseable {
    val platform get() = host.platform
    val profiles get() = host.profiles
    val profile get() = profiles.profile(profileId)
    val canManage get() = unlocked && !gated && profile.administrator && host.current === this
    val hasPreferences get() = !profile.kids && !profile.guest
    var gated by mutableStateOf(false)
    var managing by mutableStateOf(false)
        private set
    var ready = false
        private set

    fun lock() {
        if (busy || !unlocked || playing != null) return
        warning = null
        selected = null
        page = Page.Home
        managing = false
        gated = true
        tv.suspendLink()
        shutdownReceiver()
    }

    fun manage() {
        check(canManage)
        warning = null
        managing = true
    }

    var settings by mutableStateOf(Settings())
        private set
    var addons by mutableStateOf<List<ManagedAddon>>(emptyList())
        private set
    var page by mutableStateOf(Page.Home)
    private var selection by mutableStateOf<MediaItem?>(null)
    var selected: MediaItem?
        get() = selection
        set(value) {
            if (value != null && (gated || !permitted(value))) {
                warning = "This title is unavailable for this profile."
                return
            }
            if (value == null || value.id != requestedEpisode?.mediaId) requestedEpisode = null
            selection = value
        }
    private var playback by mutableStateOf<Selection?>(null)
    var playing: Selection?
        get() = playback
        set(value) {
            if (value != null && (gated || !permitted(value.item))) {
                warning = "This title is unavailable for this profile."
                return
            }
            captionPanel = false
            playback = value
        }

    fun permitted(item: MediaItem) = catalog.permits(item) &&
        (!profile.kids || settings.classifications[item.id] != "blocked")

    // Room v8 stores only the numeric score. Restore the age classification from
    // the profile vault, never by interpreting the numeric score as an age.
    fun libraryItem(item: MediaItem): MediaItem? {
        if (!profile.kids) return item
        return item.copy(contentRating = settings.classifications[item.id]).takeIf(::permitted)
    }

    suspend fun rememberRating(item: MediaItem, blocked: Boolean = false) {
        if (!profile.kids) return
        check(blocked || permitted(item))
        val rating = if (blocked) "blocked" else requireNotNull(item.contentRating).trim().uppercase()
        if (settings.classifications[item.id] != rating) update {
            check(blocked || it.classifications[item.id] != "blocked")
            it.copy(classifications = it.classifications + (item.id to rating))
        }
    }
    var warning by mutableStateOf<String?>(null)
    var busy by mutableStateOf(false)
    var unlocked by mutableStateOf(false)
        private set
    var needsPassword by mutableStateOf(false)
        private set
    val playerLocator = platform.playerLocator()
    internal val dlna = Dlna()
    internal val tv = TvClient(this)
    internal var receiver by mutableStateOf<TvServer?>(null)
    internal var allowTvConfig by mutableStateOf(false)
    internal var remoteDialog by mutableStateOf(false)
    internal var tvPlayback: PlaybackState? = null
    internal var tvHandoff by mutableStateOf<com.euthopiar.data.tv.TvHandoffPayload?>(null)
    internal fun showRemote(value: com.euthopiar.data.tv.TvHandoffPayload? = null) {
        if (!tvAllowed || busy || managing) return
        tvHandoff = value
        remoteDialog = true
    }
    internal fun hideRemote() {
        remoteDialog = false
        tvHandoff = null
    }
    internal var remoteSearch by mutableStateOf<String?>(null)
    internal var moveRemoteFocus: ((String) -> Boolean)? = null
    internal val remoteChanges = Mutex()
    private var closingReceiver: Thread? = null
    private fun shutdownReceiver() {
        hideRemote()
        allowTvConfig = false
        val server = receiver ?: return
        receiver = null
        closingReceiver = Thread.startVirtualThread { server.close() }
    }
    internal val tvAllowed get() = ready && unlocked && !gated && !exiting && hasPreferences &&
        host.current === this && !closed.get()
    internal fun canCast(selection: Selection) =
        unlocked && ready && !gated && !managing && host.current === this && hasPreferences &&
            playing == null && dlna.active == null && selection.local == null && permitted(selection.item) &&
            selection.source.castUrl() != null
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
    var captionPanel by mutableStateOf(false)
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
            profiles.open(store)
        } catch (failure: Exception) {
            if (store is EncryptedVault) store.close()
            throw failure
        }
        if (profiles.gate(PRIMARY_ID) != null || profiles.rows.size > 2) {
            needsPassword = false
            gated = true
            unlocked = true
        } else {
            restore()
            tv.restore()
        }
    }

    internal suspend fun restore() {
        check(!ready)
        settings = profiles.settings(profileId)
        catalog.restoreClassifications(settings.classifications)
        try {
            if (!profile.guest) {
                if (settings.cacheKey == null) {
                    val key = java.util.Base64.getEncoder().encodeToString(nonce(32))
                    update { it.copy(cacheKey = it.cacheKey ?: key) }
                }
                val key = java.util.Base64.getDecoder().decode(requireNotNull(settings.cacheKey))
                try { cache.unlock(key) } finally { key.fill(0) }
            }
            withContext(Dispatchers.IO) {
                cache.clear(CacheCategory.P2P_TORRENT)
                val result = cache.maintain(settings.maxMb, settings.days)
                if (result.lowStorageTriggered)
                    System.err.println("event=low_storage reclaimed=" + result.reclaimedBytes)
            }
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: Exception) {
            System.err.println("event=cache_start_failed cause=" + failure.javaClass.simpleName)
            warning = "Some cache files are unavailable. Check storage permissions in Settings."
        }
        try {
            playlists.load()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            System.err.println("event=playlists_unavailable cause=${failure.javaClass.simpleName}")
            warning = "Your playlist file could not be opened. It will be preserved until you restore the file or its key."
        }
        downloads.restore()
        addons = try {
            catalog.restore(settings.addons)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            System.err.println("event=addon_restore_failed cause=${failure.javaClass.simpleName}")
            emptyList()
        }
        ready = true
        if (!profile.kids && addons.size != settings.addons.size) warning = "Some addons could not be reached. Their settings are preserved."
        // Changing this value disposes the setup coroutine's composition. Do it only
        // after the last suspending restore operation has completed.
        needsPassword = false
        unlocked = true
    }

    suspend fun update(change: (Settings) -> Settings) = settingsLock.withLock {
        val value = change(settings)
        withContext(NonCancellable) {
            profiles.persist(profileId, value)
            settings = value
        }
    }

    suspend fun add(url: String) {
        check(hasPreferences && !gated)
        val addon = catalog.install(url)
        update { it.copy(addons = (it.addons + addon.manifestUrl).distinct()) }
        addons = addons.filterNot { it.manifestUrl == addon.manifestUrl } + addon
        page = Page.Home
    }

    suspend fun remove(url: String) {
        check(hasPreferences && !gated)
        update { it.copy(addons = it.addons - url) }
        addons = addons.filterNot { it.manifestUrl == url }
    }

    internal fun acceptImported(installed: List<ManagedAddon>) {
        addons = (addons + installed).distinctBy { it.manifestUrl }.filter { it.manifestUrl in settings.addons }
    }

    fun back() {
        when {
            gated || busy -> return
            managing -> managing = false
            playing != null -> stopping = true
            selected != null -> selected = null
            else -> page = Page.Home
        }
    }

    fun navigate(next: Page) {
        if (!unlocked || gated || managing || (next == Page.Settings && !hasPreferences) ||
            (next == Page.Library && profile.guest)) return
        selected = null
        page = next
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        tv.close()
        shutdownReceiver()
        closingReceiver?.join()
        downloads.close()
        trackers.close()
        dlna.close()
        catalog.transport.close()
        catalog.db.close()
        try {
            cache.clear(CacheCategory.P2P_TORRENT)
        } catch (failure: Exception) {
            System.err.println("event=cache_exit_failed cause=" + failure.javaClass.simpleName)
        } finally {
            cache.close()
        }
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
            if (platform == Platform.Windows) verifyWindowsTransport()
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
        DesktopHost(platform, paths).use { runDesktop(it) }
    }
}

private fun runDesktop(host: DesktopHost) = application(exitProcessOnExit = false) {
    val session = host.current
    val state = rememberWindowStateWithBounds(initialSize = DpSize(1240.dp, 820.dp))
    val fullscreen = {
        state.requestPlacement(if (state.placement == WindowPlacement.Fullscreen) WindowPlacement.Floating else WindowPlacement.Fullscreen)
    }
    LaunchedEffect(session, session.unlocked, session.gated) {
        if (session.unlocked && !session.gated) while (isActive) {
            delay(12 * 60 * 60 * 1000L)
            val options = session.settings
            try {
                withContext(Dispatchers.IO) { session.cache.maintain(options.maxMb, options.days) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                System.err.println("event=cache_maintenance_failed cause=" + failure.javaClass.simpleName)
                session.warning = "Automatic cleanup failed. Check your cache in Settings."
            }
        }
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
                session.playing != null && event.isCtrlPressed && event.key == Key.S -> {
                    session.captionPanel = !session.captionPanel
                    true
                }
                session.captionPanel && event.key == Key.Escape -> { session.captionPanel = false; true }
                session.captionPanel -> false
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
                key(session) {
                    val focus = LocalFocusManager.current
                    DisposableEffect(session, focus) {
                        session.moveRemoteFocus = { direction ->
                            when (direction) {
                                "dpad_up" -> focus.moveFocus(FocusDirection.Up)
                                "dpad_down" -> focus.moveFocus(FocusDirection.Down)
                                "dpad_left" -> focus.moveFocus(FocusDirection.Left)
                                "dpad_right" -> focus.moveFocus(FocusDirection.Right)
                                else -> {
                                    val owner = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().focusOwner
                                    val app = owner?.let { javax.swing.SwingUtilities.getWindowAncestor(it) }
                                    if (owner == null || app !is java.awt.Frame || app.title != "Euthopiar" || !app.isActive) false
                                    else {
                                        for (type in listOf(java.awt.event.KeyEvent.KEY_PRESSED, java.awt.event.KeyEvent.KEY_RELEASED)) {
                                            owner.dispatchEvent(java.awt.event.KeyEvent(owner, type, System.currentTimeMillis(),
                                                0, java.awt.event.KeyEvent.VK_ENTER, '\n'))
                                        }
                                        true
                                    }
                                }
                            }
                        }
                        onDispose { session.moveRemoteFocus = null }
                    }
                    val selection = session.playing
                    if (session.remoteDialog && session.tvAllowed) {
                        TvPanel(session, session.tvHandoff, session::hideRemote) {
                            if (selection != null) session.commands.trySend(Adjust(Parameter.Paused, 1.0))
                            else session.warning = "TV accepted the handoff. Check the remote for playback status."
                        }
                    }
                    when {
                        session.gated || session.managing -> ProfileStudio(session)
                        selection != null -> Player(session, selection, fullscreen)
                        else -> Browser(session)
                    }
                }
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
