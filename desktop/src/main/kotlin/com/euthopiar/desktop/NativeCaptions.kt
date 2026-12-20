package com.euthopiar.desktop

import androidx.compose.ui.graphics.toArgb
import com.euthopiar.ui.player.subtitles.*
import com.euthopiar.ui.theme.SubtitleColors

internal fun CaptionPreferences.config() = CaptionStyleConfig(
    fontSizeSp = fontSizeSp, color = color, fontStyle = CaptionFontStyle.fromId(font), isBold = bold,
    edgeStyle = CaptionEdgeStyle.fromId(edge), backgroundStyle = CaptionBackgroundStyle.fromId(background),
    backgroundOpacityPercent = opacity, animationStyle = CaptionAnimationStyle.fromId(animation),
    verticalPosition = CaptionVerticalPosition.fromId(vertical),
    horizontalAlign = CaptionHorizontalAlign.fromId(horizontal), verticalOffsetPercent = offset
)

internal fun CaptionStyleConfig.preferences() = CaptionPreferences(
    safeFontSizeSp, color, fontStyle.id, isBold, edgeStyle.id, backgroundStyle.id,
    safeBackgroundOpacityPercent, animationStyle.id, verticalPosition.id, horizontalAlign.id,
    safeVerticalOffsetPercent
)

private fun argb(value: Int) = "#" + value.toUInt().toString(16).padStart(8, '0')

// libass uses a 720-unit reference height. Only fixed property names and values
// derived from bounded controls ever reach mpv. A font ID cannot become a path.
internal fun CaptionStyleConfig.nativeOptions(boxStyle: Boolean, outline: Boolean) = buildMap {
    put("sub-ass-override", "force")
    put("sub-font", when (fontStyle) {
        CaptionFontStyle.SANS -> "sans-serif"
        CaptionFontStyle.SERIF -> "serif"
        CaptionFontStyle.CONDENSED -> "sans-serif-condensed"
        CaptionFontStyle.MONO -> "monospace"
    })
    put("sub-font-size", (safeFontSizeSp * 2).toString())
    put("sub-bold", if (isBold) "yes" else "no")
    put("sub-color", argb(SubtitleColors.resolve(color).toArgb()))
    val glow = edgeStyle == CaptionEdgeStyle.SOFT_GLOW
    val shadow = edgeStyle == CaptionEdgeStyle.DROP_SHADOW
    val edge = if (outline) "outline" else "border"
    put("sub-$edge-size", when (edgeStyle) {
        CaptionEdgeStyle.CRISP_OUTLINE -> "2"
        CaptionEdgeStyle.SOFT_GLOW -> "3"
        else -> "0"
    })
    put("sub-$edge-color", if (glow) "#9fffffff" else "#ff000000")
    put("sub-blur", if (glow) "1.5" else "0")
    put("sub-shadow-offset", if (shadow && !backgroundEnabled) "2" else "0")
    val tint = if (backgroundStyle == CaptionBackgroundStyle.GLASS_PILL) 0x182033 else 0
    val box = if (backgroundEnabled) argb(((safeBackgroundOpacityPercent * 255 / 100) shl 24) or tint) else "#00000000"
    if (boxStyle) {
        put("sub-border-style", if (backgroundEnabled) "background-box" else "outline-and-shadow")
        put("sub-back-color", if (backgroundEnabled) box else "#b0000000")
    } else {
        put("sub-shadow-color", "#b0000000")
        put("sub-back-color", box)
    }
    put("sub-align-x", when (horizontalAlign) {
        CaptionHorizontalAlign.START -> "left"
        CaptionHorizontalAlign.CENTER -> "center"
        CaptionHorizontalAlign.END -> "right"
    })
    put("sub-align-y", if (verticalPosition == CaptionVerticalPosition.TOP) "top" else "bottom")
    val offset = safeVerticalOffsetPercent + if (verticalPosition == CaptionVerticalPosition.LOWER_THIRD) 20 else 0
    put("sub-margin-y", (720 * offset / 100).toString())
}

/** Per-player snapshot. Restore the active style if the runtime rejects one option. */
internal class NativeCaptions(
    private val read: (String) -> String?,
    private val write: (String, String) -> Int
) {
    private var original: Map<String, String>? = null
    private val supportsBox by lazy { read("sub-border-style") != null }
    private val supportsOutline by lazy { read("sub-outline-size") != null }

    fun apply(style: CaptionPreferences?): Boolean {
        val target = style?.config()?.nativeOptions(supportsBox, supportsOutline) ?: original ?: return true
        val prior = target.keys.associateWith { key ->
            read(key) ?: run {
                System.err.println("event=caption_property_unavailable option=$key")
                return false
            }
        }
        for ((name, value) in target) {
            val result = write(name, value)
            if (result < 0) {
                System.err.println("event=caption_property_failed option=$name status=$result")
                for ((key, before) in prior) {
                    val rollback = write(key, before)
                    if (rollback < 0) System.err.println("event=caption_restore_failed option=$key status=$rollback")
                }
                return false
            }
        }
        if (original == null) original = prior
        if (style == null) original = null
        return true
    }
}
