package com.euthopiar.desktop

import com.euthopiar.ui.player.subtitles.*
import java.nio.file.Path
import kotlinx.serialization.json.Json
import kotlin.test.*

class CaptionTest {
    @Test fun presetsKeepPlacementAndSurviveSettingsRoundTrip() {
        assertNull(Json.decodeFromString<Settings>("{}").captions)
        val placement = CaptionStyleConfig(verticalPosition = CaptionVerticalPosition.TOP,
            horizontalAlign = CaptionHorizontalAlign.END, verticalOffsetPercent = 17)
        for (preset in SubtitlePreset.entries) {
            val style = preset.toConfigPreservingPlacement(placement)
            val vault = Settings(captions = style.preferences())
            val restored = requireNotNull(Json.decodeFromString<Settings>(Json.encodeToString(vault)).captions).config()
            assertEquals(style, restored)
            assertEquals(preset, SubtitlePreset.matchingPreset(restored))
            val legacy = restored.nativeOptions(boxStyle = false, outline = false)
            assertEquals("top", legacy["sub-align-y"])
            assertEquals("right", legacy["sub-align-x"])
            assertEquals("122", legacy["sub-margin-y"])
            assertTrue("sub-border-size" in legacy)
            assertFalse("sub-border-style" in legacy)
        }
        val bad = CaptionPreferences(-1, "x", "INVALID", opacity = 400, offset = -42).config()
        assertEquals(12, bad.safeFontSizeSp)
        assertEquals(100, bad.safeBackgroundOpacityPercent)
        assertEquals(0, bad.safeVerticalOffsetPercent)
        assertEquals("sans-serif", bad.nativeOptions(true, true)["sub-font"])
    }

    @Test fun rejectedOptionRestoresPreviousStyle() {
        val defaults = CaptionPreferences().config().nativeOptions(true, true)
        val properties = defaults.toMutableMap()
        val renderer = NativeCaptions(properties::get) { key, value ->
            if (key == "sub-color" && value == "#fffacc15") -7
            else { properties[key] = value; 0 }
        }
        val initial = CaptionPreferences(fontSizeSp = 24, font = "mono")
        assertTrue(renderer.apply(initial))
        assertFalse(renderer.apply(CaptionPreferences(color = "YELLOW")))
        assertEquals(initial.config().nativeOptions(true, true), properties)
        assertTrue(renderer.apply(null))
        assertEquals(defaults, properties)
    }

    @Test fun nativePresetsAndResetDuringPlayback() {
        val file = Path.of(requireNotNull(System.getenv("EUTHOPIAR_TEST_VIDEO")))
        Mpv(Platform.current(), headless = true).use { player ->
            player.playLocal(file)
            val name = "sub-font-size"
            val initial = requireNotNull(player.captionOption(name))
            val originalColor = player.captionOption("sub-color")
            val override = player.captionOption("sub-ass-override")
            for (preset in SubtitlePreset.entries) {
                val style = preset.toConfigPreservingPlacement(CaptionStyleConfig())
                assertTrue(player.captions(style.preferences()), preset.id)
                assertEquals(preset.sizeSp * 2.0, player.captionOption(name)?.toDouble())
                assertEquals("force", player.captionOption("sub-ass-override"))
                val color = style.nativeOptions(true, true).getValue("sub-color")
                assertEquals(color, player.captionOption("sub-color")?.lowercase())
            }
            assertTrue(player.captions(null))
            assertEquals(initial, player.captionOption(name))
            assertEquals(originalColor, player.captionOption("sub-color"))
            assertEquals(override, player.captionOption("sub-ass-override"))
        }
    }
}
