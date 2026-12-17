package com.euthopiar.desktop

import com.euthopiar.core.model.EpisodeItem
import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.MediaType
import com.euthopiar.core.streams.StreamItem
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
