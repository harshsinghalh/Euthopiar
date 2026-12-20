package com.euthopiar.desktop

/** A failed cache transport can be replaced once by a fresh native player.
 * Selection, tracker, cast, downloads and TV handoff always retain the original source. */
internal class BufferedEngine(private val cache: DesktopCache, private val create: () -> MediaEngine) : MediaEngine {
    private var player = create()
    private var buffer: ProgressiveBuffer? = null
    private lateinit var original: PlaybackRequest
    private var last: PlaybackState? = null
    private var closed = false

    override fun play(request: PlaybackRequest) {
        check(!closed && !::original.isInitialized)
        original = request
        val local = ProgressiveBuffer.open(request, cache)
        buffer = local
        if (local == null) player.play(request)
        else {
            try {
                player.play(request.copy(url = local.url, headers = emptyMap()))
            } catch (failure: Exception) {
                restart(failure)
            }
        }
    }

    private fun restart(failure: Exception?) {
        val local = checkNotNull(buffer)
        buffer = null
        System.err.println("event=buffer_fallback cause=" + (failure?.javaClass?.simpleName ?: "range"))
        try { local.close() } finally { player.close() }
        player = create()
        val state = last
        player.play(original.copy(positionMs = state?.positionMs?.takeIf { it > 0 } ?: original.positionMs))
        customCaptions?.let {
            if (!player.captions(it)) System.err.println("event=caption_style_failed source=buffer_fallback")
        }
        if (state != null) {
            player.adjust(Adjust(Parameter.Rate, state.rate))
            player.adjust(Adjust(Parameter.Volume, state.volume))
            if (state.paused) player.adjust(Adjust(Parameter.Paused, 1.0))
        }
    }

    override fun poll(): PlaybackState {
        if (buffer?.failed == true) restart(null)
        val state = try {
            player.poll()
        } catch (failure: Exception) {
            if (buffer == null) throw failure
            restart(failure)
            player.poll()
        }
        if (state.finished && buffer?.failed == true) {
            restart(null)
            return player.poll()
        }
        last = state
        return state
    }

    private var customCaptions: CaptionPreferences? = null

    override fun captions(style: CaptionPreferences?): Boolean {
        if (!player.captions(style)) return false
        customCaptions = style
        return true
    }

    override fun adjust(change: Adjust) = player.adjust(change)
    override fun control(action: Control) = player.control(action)

    override fun close() {
        if (closed) return
        closed = true
        try { buffer?.close() } finally { player.close() }
    }
}
