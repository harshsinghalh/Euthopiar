package com.euthopiar.desktop

import com.euthopiar.core.model.StreamContainer

@kotlinx.serialization.Serializable
data class PlaybackRequest(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val positionMs: Long = 0,
    val subtitle: String? = null,
    val offline: Boolean = false,
    val container: StreamContainer = StreamContainer.AUTO
)

@kotlinx.serialization.Serializable
data class PlaybackState(
    val positionMs: Long, val durationMs: Long, val paused: Boolean,
    val decoder: String?, val finished: Boolean,
    val rate: Double = 1.0, val volume: Double = 1.0, val seekable: Boolean = false
)

sealed interface PlayerCommand
enum class Parameter { SeekMs, Volume, Rate, Paused }
@kotlinx.serialization.Serializable
data class Adjust(val parameter: Parameter, val value: Double) : PlayerCommand {
    init { require(value.isFinite()) }
}
enum class Navigate : PlayerCommand { Stop, Next, Previous, Quit, Raise }

enum class Control : PlayerCommand {
    Pause, Forward, Back, Louder, Quieter, Mute, Subtitle, Audio, Faster, Slower,
    EarlierAudio, LaterAudio, EarlierSubtitle, LaterSubtitle
}

@kotlinx.serialization.Serializable
data class CaptionPreferences(
    val fontSizeSp: Int = 18,
    val color: String = "WHITE",
    val font: String = "sans",
    val bold: Boolean = true,
    val edge: String = "drop_shadow",
    val background: String = "none",
    val opacity: Int = 60,
    val animation: String = "fade",
    val vertical: String = "bottom",
    val horizontal: String = "center",
    val offset: Int = 6
)

interface MediaEngine : AutoCloseable {
    /** Null restores the media renderer's original options. */
    fun captions(style: CaptionPreferences?): Boolean
    fun play(request: PlaybackRequest)
    fun control(action: Control)
    fun adjust(change: Adjust)
    fun poll(): PlaybackState
}
