package com.euthopiar.desktop

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.WString
import com.sun.jna.ptr.DoubleByReference
import com.sun.jna.ptr.PointerByReference
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path

/** JNA loads only the architecture-specific bridge built with this application. */
internal interface WindowsTransportApi : Library {
    fun eut_version(): Int
    fun eut_open(canvas: Pointer, title: WString, adjacent: Int, session: PointerByReference): Int
    fun eut_update(session: Pointer, status: Int, seekable: Int, position: Long, duration: Long, speed: Double): Int
    fun eut_poll(session: Pointer, value: DoubleByReference): Int
    fun eut_close(session: Pointer): Int
}

private val windowsTransport by lazy {
    val jar = Path.of(WindowsTransportApi::class.java.protectionDomain.codeSource.location.toURI())
    val library = if (Files.isRegularFile(jar)) jar.resolveSibling("euthopiar_smtc.dll")
        else Path.of(requireNotNull(System.getProperty("euthopiar.smtc.library")))
    require(library.isAbsolute && Files.isRegularFile(library, NOFOLLOW_LINKS))
    Native.load(library.toString(), WindowsTransportApi::class.java).also { check(it.eut_version() == 1) }
}

internal fun verifyWindowsTransport() {
    println("event=smtc_ready abi=${windowsTransport.eut_version()}")
}

internal fun Selection.windowsCommand(type: Int, value: Double, state: PlaybackState): PlayerCommand? {
    if (state.finished) return null
    val seekable = state.seekable && state.durationMs > 0
    return when (type) {
        1 -> Adjust(Parameter.Paused, 0.0)
        2 -> Adjust(Parameter.Paused, 1.0)
        3 -> Navigate.Stop
        4 -> Navigate.Next.takeIf { neighbor(1) != null }
        5 -> Navigate.Previous.takeIf { neighbor(-1) != null }
        6 -> Control.Forward.takeIf { seekable }
        7 -> Control.Back.takeIf { seekable }
        8 -> if (seekable && value in 0.0..state.durationMs.toDouble()) Adjust(Parameter.SeekMs, value) else null
        9 -> if (value in 0.25..4.0) Adjust(Parameter.Rate, value) else null
        else -> null
    }
}

internal class TransportFailure(val operation: String, val code: Int) :
    Exception("SMTC $operation HRESULT 0x${code.toUInt().toString(16)}")

private fun checkResult(operation: String, hr: Int) {
    if (hr < 0) throw TransportFailure(operation, hr)
}

internal class WindowsTransport private constructor(
    private val api: WindowsTransportApi,
    private val session: Pointer,
    private val selection: Selection,
    private val send: (PlayerCommand) -> Boolean
) : MediaIntegration {
    private val value = DoubleByReference()
    private var published: PlaybackState? = null
    private var closed = false

    override fun update(state: PlaybackState) {
        check(!closed)
        val previous = published
        val duration = state.durationMs.coerceIn(0, Long.MAX_VALUE / 10_000L)
        val position = state.positionMs.coerceIn(0, duration)
        val seekable = state.seekable && duration > 0
        val status = when {
            state.finished -> 3
            state.paused -> 2
            state.active() -> 1
            else -> 0
        }
        // Poll at player cadence. Publish at most once per second between transport changes.
        if (previous == null || state.finished != previous.finished || state.paused != previous.paused ||
            state.active() != previous.active() || state.durationMs != previous.durationMs ||
            state.seekable != previous.seekable || state.rate != previous.rate ||
            position / 1000 != previous.positionMs / 1000 || state.paused && position != previous.positionMs) {
            checkResult("publish", api.eut_update(session, status, if (seekable) 1 else 0, position, duration,
                state.rate.takeIf { it in 0.25..4.0 } ?: 1.0))
            published = state
        }
        repeat(32) {
            val request = api.eut_poll(session, value)
            if (request == 0) return
            if (request == 10) {
                System.err.println("event=smtc_queue_full dropped=${value.value.toInt()}")
            } else {
                selection.windowsCommand(request, value.value, state)?.let { action ->
                    if (!send(action)) System.err.println("event=playback_queue_full source=smtc")
                }
            }
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        checkResult("close", api.eut_close(session))
    }

    companion object {
        fun open(windowId: Long, selection: Selection, send: (PlayerCommand) -> Boolean): WindowsTransport {
            val api = windowsTransport
            val session = PointerByReference()
            val adjacent = (if (selection.neighbor(-1) != null) 1 else 0) or
                (if (selection.neighbor(1) != null) 2 else 0)
            val title = selection.displayTitle.replace('\u0000', ' ').take(512).dropLastWhile(Char::isHighSurrogate)
            checkResult("open", api.eut_open(Pointer(windowId), WString(title), adjacent, session))
            return WindowsTransport(api, checkNotNull(session.value), selection, send)
        }
    }
}

/** Independent lifetimes keep a disconnected WinRT service from releasing the power request. */
internal class WindowsMedia(
    private val power: MediaIntegration,
    private var transport: MediaIntegration?
) : MediaIntegration {
    override fun update(state: PlaybackState) {
        power.update(state)
        val current = transport ?: return
        if (attempt { current.update(state) } == null) detach()
    }

    private fun detach() {
        val current = transport ?: return
        transport = null
        attempt { current.close() }
    }

    override fun close() {
        try { power.close() } finally { detach() }
    }

    companion object {
        fun open(windowId: Long, selection: Selection, send: (PlayerCommand) -> Boolean) =
            WindowsMedia(WindowsInhibitor(), attempt { WindowsTransport.open(windowId, selection, send) })

        private inline fun <T> attempt(block: () -> T): T? = try {
            block()
        } catch (failure: TransportFailure) {
            System.err.println("event=smtc_unavailable op=${failure.operation} hresult=0x${failure.code.toUInt().toString(16)}")
            null
        } catch (failure: LinkageError) {
            System.err.println("event=smtc_unavailable cause=${failure.javaClass.simpleName}")
            null
        } catch (failure: RuntimeException) {
            System.err.println("event=smtc_failed cause=${failure.javaClass.simpleName}")
            null
        }
    }
}
