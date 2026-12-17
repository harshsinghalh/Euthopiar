package com.euthopiar.desktop

import java.util.UUID
import org.freedesktop.dbus.DBusPath
import org.freedesktop.dbus.annotations.DBusBoundProperty
import org.freedesktop.dbus.annotations.DBusInterfaceName
import org.freedesktop.dbus.connections.impl.DBusConnection
import org.freedesktop.dbus.connections.impl.DBusConnectionBuilder
import org.freedesktop.dbus.interfaces.DBusInterface
import org.freedesktop.dbus.interfaces.Properties
import org.freedesktop.dbus.types.UInt32
import org.freedesktop.dbus.types.Variant

private const val ROOT = "org.mpris.MediaPlayer2"
private const val PLAYER = "$ROOT.Player"
private const val PATH = "/org/mpris/MediaPlayer2"
private const val SAVER = "org.freedesktop.ScreenSaver"

@DBusInterfaceName(SAVER)
interface ScreenSaver : DBusInterface {
    fun Inhibit(application: String, reason: String): UInt32
    fun UnInhibit(cookie: UInt32)
}

@DBusInterfaceName(ROOT)
interface MediaRoot : DBusInterface {
    @get:DBusBoundProperty val canQuit: Boolean
    @get:DBusBoundProperty val canRaise: Boolean
    @get:DBusBoundProperty val hasTrackList: Boolean
    @get:DBusBoundProperty val identity: String
    @get:DBusBoundProperty val desktopEntry: String
    @get:DBusBoundProperty val supportedUriSchemes: Array<String>
    @get:DBusBoundProperty val supportedMimeTypes: Array<String>
    fun Raise()
    fun Quit()
}

@DBusInterfaceName(PLAYER)
interface MediaPlayer : DBusInterface {
    @get:DBusBoundProperty val playbackStatus: String
    @get:DBusBoundProperty val metadata: Map<String, Variant<*>>
    @get:DBusBoundProperty val position: Long
    @get:DBusBoundProperty val minimumRate: Double
    @get:DBusBoundProperty val maximumRate: Double
    @get:DBusBoundProperty @set:DBusBoundProperty var rate: Double
    @get:DBusBoundProperty @set:DBusBoundProperty var volume: Double
    @get:DBusBoundProperty val canPlay: Boolean
    @get:DBusBoundProperty val canPause: Boolean
    @get:DBusBoundProperty val canSeek: Boolean
    @get:DBusBoundProperty val canGoNext: Boolean
    @get:DBusBoundProperty val canGoPrevious: Boolean
    @get:DBusBoundProperty val canControl: Boolean
    fun Play()
    fun Pause()
    fun PlayPause()
    fun Stop()
    fun Seek(offset: Long)
    fun SetPosition(trackId: DBusPath, position: Long)
    fun Next()
    fun Previous()
}

class LinuxMedia private constructor(
    private val connection: DBusConnection,
    private val selection: Selection,
    private val send: (PlayerCommand) -> Boolean
) : MediaIntegration, MediaRoot, MediaPlayer {
    private val track = DBusPath("$PATH/track/t" + UUID.randomUUID().toString().replace("-", ""))
    @Volatile private var state = PlaybackState(0, 0, false, null, false)
    private var cookie: UInt32? = null
    private var saver: ScreenSaver? = null

    override fun getObjectPath() = PATH
    override val canQuit = true
    override val canRaise = true
    override val hasTrackList = false
    override val identity = "Euthopiar"
    override val desktopEntry = "com.euthopiar.Desktop"
    override val supportedUriSchemes = emptyArray<String>()
    override val supportedMimeTypes = emptyArray<String>()
    override val canControl = true
    override val canGoNext = selection.neighbor(1) != null
    override val canGoPrevious = selection.neighbor(-1) != null
    override val canPlay get() = !state.finished
    override val canPause get() = !state.finished
    override val canSeek get() = state.seekable
    override val minimumRate = 0.25
    override val maximumRate = 4.0
    override var volume: Double
        get() = state.volume
        set(value) = dispatch(Adjust(Parameter.Volume, value.coerceIn(0.0, 1.0)))
    override var rate: Double
        get() = state.rate
        set(value) {
            if (value == 0.0) Pause() else dispatch(Adjust(Parameter.Rate, value.coerceIn(minimumRate, maximumRate)))
        }
    override val playbackStatus get() = when {
        state.finished -> "Stopped"
        state.paused -> "Paused"
        state.active() -> "Playing"
        else -> "Stopped"
    }
    override val position get() = state.positionMs * 1000
    override val metadata: Map<String, Variant<*>> get() = mapOf(
        "mpris:trackid" to Variant(track),
        "mpris:length" to Variant(state.durationMs * 1000),
        "xesam:title" to Variant(listOfNotNull(selection.item.title, selection.episode?.title).distinct().joinToString(" · "))
    )

    private fun dispatch(command: PlayerCommand) {
        check(send(command)) { "Playback command queue full" }
    }
    override fun Quit() = dispatch(Navigate.Quit)
    override fun Raise() = dispatch(Navigate.Raise)
    override fun Stop() = dispatch(Navigate.Stop)
    override fun Play() = dispatch(Adjust(Parameter.Paused, 0.0))
    override fun Pause() = dispatch(Adjust(Parameter.Paused, 1.0))
    override fun PlayPause() = dispatch(Control.Pause)
    override fun Next() { if (canGoNext) dispatch(Navigate.Next) }
    override fun Previous() { if (canGoPrevious) dispatch(Navigate.Previous) }
    override fun Seek(offset: Long) {
        if (!canSeek) return
        val target = state.positionMs + offset / 1000
        if (target > state.durationMs && canGoNext) Next()
        else dispatch(Adjust(Parameter.SeekMs, target.coerceIn(0, state.durationMs).toDouble()))
    }
    override fun SetPosition(trackId: DBusPath, position: Long) {
        if (canSeek && trackId.path == track.path && position >= 0 && position / 1000 <= state.durationMs) {
            dispatch(Adjust(Parameter.SeekMs, position / 1000.0))
        }
    }

    private fun inhibit(active: Boolean) {
        val service = saver ?: return
        try {
            if (active && cookie == null) cookie = service.Inhibit(identity, "Video playback")
            if (!active) cookie?.let { service.UnInhibit(it); cookie = null }
        } catch (failure: Exception) {
            System.err.println("event=screen_inhibit_unavailable cause=${failure.javaClass.simpleName}")
            saver = null
        }
    }

    override fun update(state: PlaybackState) {
        val before = this.state
        val previousStatus = playbackStatus
        this.state = state
        val changed = mutableMapOf<String, Variant<*>>()
        if (previousStatus != playbackStatus) changed["PlaybackStatus"] = Variant(playbackStatus)
        if (before.durationMs != state.durationMs) changed["Metadata"] = Variant(metadata, "a{sv}")
        if (before.rate != rate) changed["Rate"] = Variant(rate)
        if (before.volume != volume) changed["Volume"] = Variant(volume)
        if (before.seekable != canSeek) changed["CanSeek"] = Variant(canSeek)
        if (changed.isNotEmpty()) connection.sendMessage(Properties.PropertiesChanged(PATH, PLAYER, changed, emptyList()))
        inhibit(state.active())
    }

    override fun close() {
        try { inhibit(false) } finally { connection.close() }
    }

    companion object {
        fun open(selection: Selection, send: (PlayerCommand) -> Boolean): LinuxMedia? {
            if (System.getenv("DBUS_SESSION_BUS_ADDRESS").isNullOrBlank()) return null
            val connection = DBusConnectionBuilder.forSessionBus().withShared(false).build()
            try {
                val service = LinuxMedia(connection, selection, send)
                connection.exportObject(PATH, service)
                connection.requestBusName("$ROOT.euthopiar")
                service.saver = connection.getRemoteObject(SAVER, "/org/freedesktop/ScreenSaver", ScreenSaver::class.java)
                return service
            } catch (failure: Exception) {
                connection.close()
                throw failure
            }
        }
    }
}
