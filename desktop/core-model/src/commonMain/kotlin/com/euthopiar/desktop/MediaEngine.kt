package com.euthopiar.desktop

@kotlinx.serialization.Serializable
data class PlaybackRequest(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val positionMs: Long = 0,
    val subtitle: String? = null,
    val offline: Boolean = false
)

@kotlinx.serialization.Serializable
data class PlaybackState(
    val positionMs: Long, val durationMs: Long, val paused: Boolean,
    val decoder: String?, val finished: Boolean
)

enum class Control {
    Pause, Forward, Back, Louder, Quieter, Mute, Subtitle, Audio, Faster, Slower,
    EarlierAudio, LaterAudio, EarlierSubtitle, LaterSubtitle
}

interface MediaEngine : AutoCloseable {
    fun play(request: PlaybackRequest)
    fun control(action: Control)
    fun poll(): PlaybackState
}
