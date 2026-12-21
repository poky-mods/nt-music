package bin.nt.plus.music.player

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Outline
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import kotlin.math.exp

class MusicDiscView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private var trackKey = ""
    private var night = MusicDiscRenderer.isNight(context)
    private var style: SmokeStyle? = null
    private var iconBitmap: Bitmap? = MusicDiscRenderer.iconBitmap(context, night)
    private var time = 0f
    private var speed = 0f
    private var lastTick = 0L
    private var running = false

    var spinning = false
        set(value) {
            if (field == value) return
            field = value
            start()
        }

    private val ticker = object : Runnable {
        override fun run() {
            running = false
            val now = SystemClock.uptimeMillis()
            val delta = if (lastTick == 0L) FRAME_SECONDS else ((now - lastTick).coerceIn(0L, 100L)) / 1000f
            lastTick = now
            val target = if (spinning) 1f else 0f
            val blend = 1f - exp(-delta / RESPONSE_SECONDS)
            speed += (target - speed) * blend
            if (!spinning && speed < MIN_SPEED) speed = 0f
            time += delta * speed
            invalidate()
            if (spinning || speed > 0f) {
                start()
            } else {
                lastTick = 0L
            }
        }
    }

    init {
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                val w = view.width.toFloat()
                val h = view.height.toFloat()
                val radius = minOf(w, h) / 2f
                val cx = w / 2f
                val cy = h / 2f
                outline.setOval(
                    (cx - radius).toInt(),
                    (cy - radius).toInt(),
                    (cx + radius).toInt(),
                    (cy + radius).toInt(),
                )
            }
        }
        clipToOutline = true
    }

    fun setTrack(key: String) {
        trackKey = key
        val next = SmokeStyle.forKey(key, night)
        if (style === next) return
        style = next
        invalidate()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val dark = (newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        if (dark == night) return
        night = dark
        iconBitmap = MusicDiscRenderer.iconBitmap(context, dark)
        style = SmokeStyle.forKey(trackKey, dark)
        invalidate()
    }

    private fun start() {
        if (running || !isAttachedToWindow || windowVisibility != VISIBLE) return
        if (!spinning && speed <= 0f) return
        running = true
        removeCallbacks(ticker)
        postDelayed(ticker, FRAME_MS)
    }

    private fun halt() {
        removeCallbacks(ticker)
        running = false
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        lastTick = 0L
        start()
    }

    override fun onDetachedFromWindow() {
        halt()
        lastTick = 0L
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) {
            lastTick = 0L
            start()
        } else {
            halt()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val current = style ?: return
        val radius = minOf(width, height) / 2f
        if (radius <= 0f) return
        val cx = width / 2f
        val cy = height / 2f
        MusicDiscRenderer.drawSmoke(canvas, cx, cy, radius, current, time)
        iconBitmap?.let { MusicDiscRenderer.drawIcon(canvas, cx, cy, radius, it, night) }
    }

    private companion object {
        const val FRAME_MS = 33L
        const val FRAME_SECONDS = 0.033f
        const val RESPONSE_SECONDS = 0.8f
        const val MIN_SPEED = 0.004f
    }
}
