package com.euthopiar.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.euthopiar.ui.player.subtitles.*
import com.euthopiar.ui.theme.SubtitleColors
import kotlin.math.roundToInt

@Composable
private fun <T> Choices(label: String, options: List<T>, current: T?, name: (T) -> String, change: (T) -> Unit) {
    Text(label, style = MaterialTheme.typography.labelLarge)
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (item in options) FilterChip(item == current, { change(item) }, { Text(name(item)) })
    }
}

@Composable
private fun Amount(label: String, value: Int, min: Int, max: Int, unit: String, change: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        Text("$value$unit", color = MaterialTheme.colorScheme.primary)
    }
    val slider = rememberSliderState(value.toFloat(), max - min - 1, min.toFloat()..max.toFloat())
    androidx.compose.runtime.LaunchedEffect(value) { slider.value = value.toFloat() }
    Slider(slider, { next ->
        slider.value = next
        change(next.roundToInt())
    })
}

@Composable
internal fun CaptionPanel(
    preferences: CaptionPreferences?, failed: Boolean, persist: Boolean, busy: Boolean,
    change: (CaptionPreferences?) -> Unit, cancel: () -> Unit, apply: () -> Unit
) {
    val style = preferences?.config() ?: CaptionStyleConfig()
    fun update(next: CaptionStyleConfig) = change(next.preferences())
    Surface(Modifier.fillMaxHeight().width(332.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Caption style", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton({ change(null) }, enabled = preferences != null) { Text("Original") }
            }
            val vertical = style.safeVerticalOffsetPercent +
                if (style.verticalPosition == CaptionVerticalPosition.LOWER_THIRD) 20 else 0
            Box(Modifier.fillMaxWidth().height(106.dp).background(Color(0xff253246), RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp)
                .padding(top = if (style.verticalPosition == CaptionVerticalPosition.TOP) vertical.dp else 0.dp,
                    bottom = if (style.verticalPosition == CaptionVerticalPosition.TOP) 0.dp else vertical.dp),
                contentAlignment = resolveEffectiveCaptionAlignment(style, null)) {
                if (preferences == null) Text("Using the video’s own style", color = Color.White)
                else AnimatedCaptionCue("A sky full of stars", style, maxLines = 2, replayKey = style.hashCode())
            }
            if (failed) {
                Text("The player rejected this style. Choose another or restore Original.",
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Column(Modifier.weight(1f).padding(top = 12.dp).verticalScroll(rememberScrollState())) {
                Choices("Presets", SubtitlePreset.entries, preferences?.let { SubtitlePreset.matchingPreset(style) },
                    { it.label }) { update(it.toConfigPreservingPlacement(style)) }
                Amount("Text size", style.safeFontSizeSp, CaptionStyleConfig.MIN_FONT_SIZE_SP,
                    CaptionStyleConfig.MAX_FONT_SIZE_SP, " sp") { update(style.copy(fontSizeSp = it)) }
                Choices("Text color", SubtitleColors.allPresets.map { it.first }, style.color,
                    SubtitleColors::displayLabel) { update(style.copy(color = it)) }
                Choices("Typeface", CaptionFontStyle.entries, style.fontStyle, { it.shortLabel }) {
                    update(style.copy(fontStyle = it))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Bold", Modifier.weight(1f))
                    Switch(style.isBold, { update(style.copy(isBold = it)) })
                }
                Choices("Edge", CaptionEdgeStyle.entries, style.edgeStyle, { it.shortLabel }) {
                    update(style.copy(edgeStyle = it))
                }
                Choices("Background", CaptionBackgroundStyle.entries, style.backgroundStyle, { it.shortLabel }) {
                    update(style.copy(backgroundStyle = it))
                }
                if (style.backgroundStyle != CaptionBackgroundStyle.NONE) {
                    Amount("Opacity", style.safeBackgroundOpacityPercent, 0, 100, "%") {
                        update(style.copy(backgroundOpacityPercent = it))
                    }
                }
                Choices("Position", CaptionVerticalPosition.entries, style.verticalPosition, { it.label }) {
                    update(style.copy(verticalPosition = it))
                }
                Choices("Alignment", CaptionHorizontalAlign.entries, style.horizontalAlign, { it.label }) {
                    update(style.copy(horizontalAlign = it))
                }
                Amount("Vertical offset", style.safeVerticalOffsetPercent, 0,
                    CaptionStyleConfig.MAX_VERTICAL_OFFSET_PERCENT, "%") { update(style.copy(verticalOffsetPercent = it)) }
                Text("The video renderer uses its own fonts and rectangular backgrounds. Motion appears in the preview only.",
                    style = MaterialTheme.typography.bodySmall)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(cancel, enabled = !busy) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
                Button(apply, enabled = !busy && !failed) {
                    Text(if (persist) "Save style" else "Use for video", color = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
    }
}
