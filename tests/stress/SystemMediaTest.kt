package com.euthopiar.desktop

import com.euthopiar.core.model.EpisodeItem
import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.MediaType
import com.euthopiar.core.streams.StreamItem
import com.sun.jna.Native
import java.awt.Canvas
import java.awt.EventQueue
import java.awt.Frame
import java.util.UUID
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.test.*

class SystemMediaTest {
    private val episodes = List(3) { EpisodeItem("id$it", "Episode $it", 1, it, "tt1:1:$it") }
    private val selection = Selection(
        MediaItem("tt1", "Test show", "", null, type = MediaType.TV_SERIES),
        episodes[1], StreamItem(addonName = "Local", addonId = "local"), episodes = episodes
    )

    @Test fun adjacentEpisodesAndPowerLifecycle() {
        assertEquals(episodes[0], selection.neighbor(-1))
        assertEquals(episodes[2], selection.neighbor(1))
        assertNull(selection.copy(episode = episodes[0]).neighbor(-1))
        assertNull(selection.copy(episode = null).neighbor(1))
        val playing = PlaybackState(1347, 120_000, false, "no", false)
        assertTrue(playing.active())
        assertFalse(playing.copy(paused = true).active())
        assertFalse(playing.copy(finished = true).active())
        assertFailsWith<IllegalArgumentException> { Adjust(Parameter.Rate, Double.NaN) }
        if (Platform.current() == Platform.Windows) {
            WindowsInhibitor().use {
                it.update(playing)
                it.update(playing.copy(paused = true))
                it.update(playing)
            }
        }
    }

    @Test fun windowsCommandsRespectSelectionStateAndLimits() {
        val playing = PlaybackState(1347, 120_000, false, "no", false, seekable = true)
        assertEquals("Test show · Episode 1", selection.displayTitle)
        val expected = listOf(Adjust(Parameter.Paused, 0.0), Adjust(Parameter.Paused, 1.0),
            Navigate.Stop, Navigate.Next, Navigate.Previous, Control.Forward, Control.Back,
            Adjust(Parameter.SeekMs, 1.25), Adjust(Parameter.Rate, 1.25))
        expected.forEachIndexed { index, action ->
            assertEquals(action, selection.windowsCommand(index + 1, 1.25, playing))
            assertNull(selection.windowsCommand(index + 1, 1.25, playing.copy(finished = true)))
        }
        for (value in listOf(-1.0, 120001.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertNull(selection.windowsCommand(8, value, playing))
            assertNull(selection.windowsCommand(9, value, playing))
        }
        for (type in 6..8) {
            assertNull(selection.windowsCommand(type, 1.0, playing.copy(seekable = false)))
            assertNull(selection.windowsCommand(type, 1.0, playing.copy(durationMs = 0)))
        }
        assertNull(selection.copy(episode = episodes.last()).windowsCommand(4, 0.0, playing))
        assertNull(selection.copy(episode = episodes.first()).windowsCommand(5, 0.0, playing))
    }

    @Test fun disconnectedWindowsMediaStillReleasesPowerRequest() {
        val calls = mutableListOf<Int>()
        val power = WindowsInhibitor(object : WindowsPower {
            override fun SetThreadExecutionState(flags: Int): Int {
                calls += flags
                return 1
            }
        })
        var closed = 0
        val transport = object : MediaIntegration {
            override fun update(state: PlaybackState) = throw TransportFailure("publish", -1)
            override fun close() { closed++ }
        }
        val playing = PlaybackState(2, 60_000, false, "no", false)
        WindowsMedia(power, transport).use {
            it.update(playing)
            assertEquals(1, closed)
            it.update(playing.copy(paused = true))
            it.update(playing)
        }
        assertEquals(1, closed)
        assertEquals(listOf(Int.MIN_VALUE or 3, Int.MIN_VALUE, Int.MIN_VALUE or 3, Int.MIN_VALUE), calls)
    }

    @Test fun windowsTransportRoundTrip() {
        org.junit.Assume.assumeTrue(Platform.current() == Platform.Windows)
        val title = "Euthopiar-SMTC-${UUID.randomUUID()} · 東京"
        val testItem = selection.copy(item = selection.item.copy(title = title), episode = null)
        val commands = LinkedBlockingQueue<PlayerCommand>()
        lateinit var frame: Frame
        lateinit var canvas: Canvas
        EventQueue.invokeAndWait {
            frame = Frame("Euthopiar SMTC test")
            canvas = Canvas()
            frame.add(canvas)
            frame.setSize(160, 120)
            frame.isVisible = true
        }
        try {
            val window = Native.getComponentID(canvas)
            val playing = PlaybackState(0, 120_000, false, "no", false, seekable = true)
            WindowsTransport.open(window, selection, commands::offer).use {
                it.update(playing.copy(durationMs = 0, seekable = false))
                it.update(playing.copy(paused = true))
                it.update(playing.copy(finished = true))
            }
            WindowsTransport.open(window, testItem, commands::offer).use { service ->
                service.update(playing)
                val observer = ProcessBuilder(requireNotNull(System.getProperty("euthopiar.smtc.observer")), title)
                    .redirectErrorStream(true).start()
                try {
                    var state = playing
                    val received = mutableListOf<PlayerCommand>()
                    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(25)
                    while (observer.isAlive || received.size < 3) {
                        service.update(state)
                        if (!observer.isAlive && observer.exitValue() != 0) break
                        assertTrue(System.nanoTime() < deadline, "SMTC deadline, received $received")
                        val action = commands.poll(40, TimeUnit.MILLISECONDS) ?: continue
                        received += action
                        when (action) {
                            is Adjust -> when (action.parameter) {
                                Parameter.Paused -> state = state.copy(paused = action.value == 1.0)
                                Parameter.SeekMs -> state = state.copy(positionMs = action.value.toLong())
                                else -> fail("Unexpected adjustment $action")
                            }
                            else -> fail("Unexpected command $action")
                        }
                    }
                    assertEquals(0, observer.exitValue(), observer.inputReader().use { it.readText() })
                    assertEquals(listOf<PlayerCommand>(Adjust(Parameter.Paused, 1.0),
                        Adjust(Parameter.SeekMs, 37000.0), Adjust(Parameter.Paused, 0.0)), received)
                } finally {
                    if (observer.isAlive) {
                        observer.destroyForcibly()
                        assertTrue(observer.waitFor(5, TimeUnit.SECONDS))
                    }
                }
            }
        } finally {
            EventQueue.invokeAndWait { frame.dispose() }
        }
    }

    @Test fun remoteControlRoundTrip() {
        org.junit.Assume.assumeTrue(System.getenv("EUTHOPIAR_DBUS_TEST") == "1")
        val commands = LinkedBlockingQueue<PlayerCommand>()
        fun call(method: String, vararg args: String): String {
            val process = ProcessBuilder("gdbus", "call", "--session", "--dest", "org.mpris.MediaPlayer2.euthopiar",
                "--object-path", "/org/mpris/MediaPlayer2", "--method", method, *args)
                .redirectErrorStream(true).start()
            try {
                assertTrue(process.waitFor(5, TimeUnit.SECONDS))
                val output = process.inputReader().use { it.readText() }
                assertEquals(0, process.exitValue(), output)
                return output
            } finally {
                if (process.isAlive) process.destroyForcibly()
            }
        }
        val service = requireNotNull(LinuxMedia.open(selection, commands::offer))
        service.use {
            val player = "org.mpris.MediaPlayer2.Player"
            it.update(PlaybackState(1347, 120_000, false, "no", false, seekable = true))
            val properties = call("org.freedesktop.DBus.Properties.GetAll", player)
            assertContains(properties, "Playing")
            assertContains(properties, "Test show")
            assertContains(properties, "1347000")
            call("$player.Pause")
            assertEquals(Adjust(Parameter.Paused, 1.0), commands.poll())
            call("$player.Seek", "2500000")
            assertEquals(Adjust(Parameter.SeekMs, 3847.0), commands.poll())
            call("org.freedesktop.DBus.Properties.Set", player, "Volume", "<0.8>")
            assertEquals(Adjust(Parameter.Volume, 0.8), commands.poll())
            call("$player.Next")
            assertEquals(Navigate.Next, commands.poll())
            call("$player.Stop")
            assertEquals(Navigate.Stop, commands.poll())
        }
    }
}
