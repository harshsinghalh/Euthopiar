package com.euthopiar.ui.player.ambient

import kotlin.math.*

/** Linear RGB throughout. Process opposite edges independently to avoid colour leakage. */
internal class EdgeLight {
    companion object {
        const val W = 48
        const val H = 28
        const val ZONES = 12
        fun radius(width: Float, height: Float, desired: Float): Float =
            desired.coerceIn(0f, min(width, height).coerceAtLeast(0f) * .5f)
    }

    private val previous = FloatArray(ZONES * 6)
    val colors = FloatArray(previous.size)
    private val raw = FloatArray(previous.size)
    private val decision = FloatArray(2)
    private var ready = false
    private var axis = true

    fun clear() { ready = false; colors.fill(0f) }

    fun sample(rgb: FloatArray, sides: Boolean, model: Boolean = true) {
        require(rgb.size == W * H * 3)
        if (axis != sides) { clear(); axis = sides }
        val length = if (sides) H else W
        val depth = if (sides) W else H
        for (side in 0..1) for (zone in 0 until ZONES) {
            val offset = (side * ZONES + zone) * 3
            var sum = 0f
            var red = 0f
            var green = 0f
            var blue = 0f
            val mid = ((zone + .5f) * length / ZONES).toInt()
            val extent = length / 6
            // Overlapping windows, avoiding subtitle-white pixels overpowering tinted regions.
            for (y in max(0, mid - extent)..min(length - 1, mid + extent)) for (x in 0..5) {
                val d = if (side == 0) x else depth - 1 - x
                val k = (if (sides) y * W + d else d * W + y) * 3
                val r = rgb[k].safe()
                val g = rgb[k + 1].safe()
                val b = rgb[k + 2].safe()
                val peak = maxOf(r, g, b)
                val saturation = peak - minOf(r, g, b)
                val weight = (extent + 1 - abs(y - mid)) * (6 - x) *
                    (.25f + saturation * 2f) / (1f + peak * .8f)
                sum += weight
                red += weight * r
                green += weight * g
                blue += weight * b
            }
            raw[offset] = red / sum
            raw[offset + 1] = green / sum
            raw[offset + 2] = blue / sum
            val r = raw[offset]
            val g = raw[offset + 1]
            val b = raw[offset + 2]
            val light = (.2126f * r + .7152f * g + .0722f * b).coerceAtMost(1f)
            val chroma = (maxOf(r,g,b) - minOf(r,g,b)).coerceAtMost(1f)
            var delta = 0f
            for (c in offset..offset + 2) delta = max(delta, abs(raw[c] - previous[c]))
            delta = delta.coerceAtMost(1f)
            if (model) LightPolicy.predict(light, chroma, delta, (1f - delta * 3f).coerceAtLeast(0f), decision)
            else { decision[0] = .46f; decision[1] = .24f }
            // Crossfade a cut only after a second sample. Bound individual flashes.
            val blend = if (ready) decision[1] else 1f
            val gain = decision[0] * (.28f + .72f * min(1f, light * 23f))
            for (c in offset..offset + 2) {
                previous[c] = raw[c]
                val next = raw[c] * gain / (1f + .45f * maxOf(r,g,b))
                colors[c] += (next - colors[c]) * blend
            }
        }
        ready = true
    }

    fun channel(side: Int, position: Float, component: Int, diffusion: Float): Float {
        val t = (position * ZONES - .5f).coerceIn(0f, (ZONES - 1).toFloat())
        val i = t.toInt()
        val j = min(i + 1, ZONES - 1)
        val base = side * ZONES * 3 + component
        fun smooth(n: Int): Float {
            val v = colors[base + n * 3]
            val lo = colors[base + max(0, n - 2) * 3]
            val hi = colors[base + min(ZONES - 1, n + 2) * 3]
            return v + (lo + hi - v * 2f) * .34f * diffusion
        }
        val a = smooth(i)
        return a + (smooth(j) - a) * (t - i)
    }

    private fun Float.safe() = if (isFinite()) coerceIn(0f, 4f) else 0f
}
