package com.euthopiar.ui.player.ambient

import android.content.Context
import android.graphics.*
import android.os.*
import android.util.Half
import android.view.*
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.euthopiar.ui.theme.isLowEndHardware
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** Child of the existing PlayerView. It only paints uncovered pixels and four quarter arcs. */
@UnstableApi
internal class AmbientView(context: Context, private val host: PlayerView) : View(context) {
    private val prefs = context.getSharedPreferences("cinema", 0)
    private val power = context.getSystemService(android.os.PowerManager::class.java)
    private val budget = context.isLowEndHardware()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val rect = Rect()
    private val window = RectF()
    private val mask = Path()
    private val light = EdgeLight()
    private val rgb = FloatArray(EdgeLight.W * EdgeLight.H * 3)
    private val linear = ColorSpace.get(ColorSpace.Named.LINEAR_EXTENDED_SRGB)
    private val samples = Bitmap.createBitmap(EdgeLight.W, EdgeLight.H, Bitmap.Config.RGBA_F16, false, linear)
    private val field = Bitmap.createBitmap(64, 40, Bitmap.Config.RGBA_F16, false, linear)
    private val buffer = ByteBuffer.allocateDirect(field.byteCount).order(ByteOrder.nativeOrder())
    private val downsample = ByteBuffer.allocateDirect(samples.byteCount).order(ByteOrder.nativeOrder())
    private val handler = Handler(Looper.getMainLooper())
    private var active = false
    private var pending = false
    private var epoch = 0
    private var valid = false
    private var cornersOnly = false
    private var sides = true
    private var pausedAt = Long.MIN_VALUE
    private var failures = 0
    private val tick = Runnable { capture() }

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO; isClickable = false }

    fun enable(value: Boolean) {
        if (value == active) return
        active = value
        reset()
        if (active && isAttachedToWindow) post(tick)
    }

    private fun reset() {
        epoch++
        light.clear()
        valid = false
        cornersOnly = false
        pausedAt = Long.MIN_VALUE
        failures = 0
        removeCallbacks(tick)
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (active) { removeCallbacks(tick); post(tick) }
    }

    override fun onDetachedFromWindow() { reset(); super.onDetachedFromWindow() }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w,h,oldw,oldh)
        reset()
        if (active && isAttachedToWindow) post(tick)
    }

    private fun schedule(ms: Long) {
        removeCallbacks(tick)
        if (isAttachedToWindow && active) postDelayed(tick, ms)
    }

    private fun clearLight() {
        if (valid || cornersOnly) { valid = false; cornersOnly = false; light.clear(); invalidate() }
    }

    private fun capture() {
        if (!active || !isAttachedToWindow) return
        val player = host.player
        val texture = host.videoSurfaceView as? TextureView
        val hot = Build.VERSION.SDK_INT >= 29 && power.currentThermalStatus >= PowerManager.THERMAL_STATUS_SEVERE
        if (!isShown || windowVisibility != VISIBLE || texture == null || !texture.isAvailable ||
            player == null || isProtected(player) || hot || width == 0 || height == 0 ||
            !prefs.getBoolean("enabled", true)) {
            clearLight()
            return schedule(800L)
        }
        texture.getDrawingRect(rect)
        host.offsetDescendantRectToMyCoords(texture, rect)
        if (rect.isEmpty) {
            clearLight()
            return schedule(500L)
        }
        // With no bars, round the image without reading or scaling a single video pixel.
        if (width - rect.width() < 4 && height - rect.height() < 4) {
            if (!cornersOnly) {
                clearLight()
                cornersOnly = true
                window.set(0f, 0f, width.toFloat(), height.toFloat())
                invalidate()
            }
            return schedule(500L)
        }
        if (cornersOnly) clearLight()
        val changed = window.left != rect.left.toFloat() || window.top != rect.top.toFloat() ||
            window.width() != rect.width().toFloat() || window.height() != rect.height().toFloat()
        if (changed) {
            window.set(rect)
            sides = width - rect.width() > height - rect.height()
            clearLight()
        }
        val pos = player.currentPosition
        if (!player.isPlaying && pausedAt == pos && valid) return schedule(350L)
        if (pending) return schedule(80L)
        val quality = prefs.getInt("quality", 1)
        val interval = when {
            power.isPowerSaveMode || budget || quality == 0 -> 130L
            quality == 2 -> 50L
            else -> 83L
        }
        val id = epoch
        val textureSource = texture.surfaceTexture ?: return schedule(400L)
        val source = runCatching { Surface(textureSource) }.getOrNull() ?: return schedule(400L)
        pending = true
        try {
            PixelCopy.request(source, samples, { result ->
                source.release()
                pending = false
                if (epoch != id || !active || !isAttachedToWindow) return@request
                if (host.player !== player || isProtected(player) || texture.surfaceTexture !== textureSource) {
                    clearLight()
                    return@request schedule(500L)
                }
                // Some TextureView producers already consumed the queued buffer.
                // Never retry a protected or invalid surface using this path.
                val success = result == PixelCopy.SUCCESS ||
                    (result == PixelCopy.ERROR_SOURCE_NO_DATA && texture.isAvailable &&
                        runCatching { texture.getBitmap(samples) === samples }.getOrDefault(false))
                if (success) {
                    runCatching { renderField() }.onSuccess {
                        valid = true
                        failures = 0
                        pausedAt = pos
                        postInvalidateOnAnimation()
                    }.onFailure { failures++; clearLight() }
                } else {
                    failures++
                    clearLight()
                }
                schedule(if (failures == 0) interval else min(2500L, 250L * failures))
            }, handler)
        } catch (_: RuntimeException) {
            source.release()
            pending = false
            clearLight()
            schedule(1200L)
        }
    }

    private fun isProtected(player: androidx.media3.common.Player): Boolean =
        player.currentMediaItem?.localConfiguration?.drmConfiguration != null ||
            player.currentTracks.groups.any { group ->
                (0 until group.length).any { group.isTrackSelected(it) && group.getTrackFormat(it).drmInitData != null }
            }

    private fun renderField() {
        downsample.clear()
        samples.copyPixelsToBuffer(downsample)
        downsample.rewind()
        for (i in rgb.indices step 3) {
            rgb[i] = Half.toFloat(downsample.short)
            rgb[i+1] = Half.toFloat(downsample.short)
            rgb[i+2] = Half.toFloat(downsample.short)
            downsample.short // alpha
        }
        light.sample(rgb, sides, prefs.getBoolean("model", true))
        val softness = prefs.getInt("diffusion", 70).coerceIn(0,100) * .01f
        val level = prefs.getInt("strength", 68).coerceIn(0,100) * .01f
        val extent = if (sides) width.toFloat() else height.toFloat()
        val edge = if (sides) window.left else window.top
        val far = if (sides) window.right else window.bottom
        buffer.clear()
        for (row in 0 until field.height) for (col in 0 until field.width) {
            val x = (col + .5f) / field.width
            val y = (row + .5f) / field.height
            val p = if (sides) y else x
            val d = (if (sides) x else y) * extent
            val side = if (d < extent * .5f) 0 else 1
            val f = if (side == 0) d / max(1f, edge) else (extent - d) / max(1f, extent - far)
            val t = f.coerceIn(0f, 1f)
            val falloff = (.08f + .92f * (t * t + softness * (t - t*t))) * level
            for (i in 0..2) buffer.putShort(Half.toHalf(light.channel(side, p, i, softness) * falloff))
            buffer.putShort(Half.toHalf(1f))
        }
        buffer.flip()
        field.copyPixelsFromBuffer(buffer)
    }

    private val target = Rect()
    override fun onDraw(canvas: Canvas) {
        if ((!valid && !cornersOnly) || !active) return
        val r = EdgeLight.radius(window.width(), window.height(),
            resources.displayMetrics.density * prefs.getInt("radius", 16).coerceIn(0, 36))
        mask.reset()
        mask.addRoundRect(window, r, r, Path.Direction.CW)
        val saved = canvas.save()
        canvas.clipOutPath(mask)
        target.set(0,0,width,height)
        if (cornersOnly) canvas.drawColor(Color.BLACK) else canvas.drawBitmap(field, null, target, paint)
        canvas.restoreToCount(saved)
    }
}
