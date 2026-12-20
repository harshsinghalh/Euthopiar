package com.euthopiar.desktop

import com.sun.jna.Native
import com.sun.jna.win32.StdCallLibrary
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel

interface MediaIntegration : AutoCloseable {
    fun update(state: PlaybackState)
}

/** Never block the decoder or UI on a suspended D-Bus service. Windows requires thread affinity. */
class SystemMedia(open: () -> MediaIntegration?) : AutoCloseable {
    private val states = Channel<PlaybackState>(Channel.CONFLATED)
    private val executor = Executors.newSingleThreadExecutor { job -> Thread(job, "media-controls").apply { isDaemon = true } }
    private val dispatcher = executor.asCoroutineDispatcher()
    private val job = CoroutineScope(dispatcher).launch {
        try {
            open()?.use { service -> for (state in states) service.update(state) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            System.err.println("event=media_controls_failed cause=${failure.javaClass.simpleName}")
        } catch (failure: LinkageError) {
            System.err.println("event=media_controls_unavailable cause=${failure.javaClass.simpleName}")
        }
    }

    fun update(state: PlaybackState) {
        if (job.isActive) check(states.trySend(state).isSuccess)
    }

    override fun close() {
        states.close()
        job.invokeOnCompletion { dispatcher.close() }
        if (!executor.awaitTermination(2, TimeUnit.SECONDS)) {
            System.err.println("event=media_controls_shutdown_timeout")
            job.cancel()
            executor.shutdownNow()
        }
    }
}

internal val Selection.displayTitle: String
    get() = listOfNotNull(item.title, episode?.title).distinct().joinToString(" · ")

internal fun PlaybackState.active() = !finished && !paused && (durationMs > 0 || positionMs > 0 || decoder != null)

internal interface WindowsPower : StdCallLibrary {
    fun SetThreadExecutionState(flags: Int): Int
}

internal class WindowsInhibitor(
    private val power: WindowsPower = Native.load("kernel32", WindowsPower::class.java)
) : MediaIntegration {
    private var inhibited = false
    private fun set(active: Boolean) {
        if (inhibited == active) return
        val continuous = Int.MIN_VALUE
        val flags = if (active) continuous or 0x00000003 else continuous
        check(power.SetThreadExecutionState(flags) != 0) { "SetThreadExecutionState failed" }
        inhibited = active
    }
    override fun update(state: PlaybackState) = set(state.active())
    override fun close() = set(false)
}
