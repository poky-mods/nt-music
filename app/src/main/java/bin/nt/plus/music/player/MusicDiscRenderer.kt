package bin.nt.plus.music.player

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.content.ContextCompat
import bin.nt.plus.music.R
import java.util.WeakHashMap
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

object MusicDiscRenderer {

    private const val ICON_ALPHA = 0.62f
    private const val ICON_FRACTION = 0.42f
    private const val LIGHT_CLOUD_ALPHA = 0.55f
    private const val LIGHT_STREAMER_ALPHA = 2.25f
    private const val LIGHT_ACCENT_ALPHA = 1.95f
    private val PI_F = PI.toFloat()
    private val RAD_TO_DEG = (180.0 / PI).toFloat()
    private val ICON_LIGHT_TINT = Color.rgb(27, 31, 38)

    private val lock = Any()
    private val dst = RectF()
    private val circle = Path()

    private val puffPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val screenPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
    }
    private val shaderPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private val darkHaloShader = RadialGradient(
        0f,
        0f,
        0.48f,
        intArrayOf(
            Color.argb(77, 4, 4, 8),
            Color.argb(69, 4, 4, 8),
            Color.argb(50, 4, 4, 8),
            Color.argb(27, 4, 4, 8),
            Color.argb(8, 4, 4, 8),
            Color.argb(0, 4, 4, 8),
        ),
        floatArrayOf(0f, 0.2f, 0.4f, 0.6f, 0.8f, 1f),
        Shader.TileMode.CLAMP,
    )

    private val lightHaloShader = RadialGradient(
        0f,
        0f,
        0.48f,
        intArrayOf(
            Color.argb(156, 255, 255, 255),
            Color.argb(138, 255, 255, 255),
            Color.argb(100, 255, 255, 255),
            Color.argb(54, 255, 255, 255),
            Color.argb(16, 255, 255, 255),
            Color.argb(0, 255, 255, 255),
        ),
        floatArrayOf(0f, 0.2f, 0.4f, 0.6f, 0.8f, 1f),
        Shader.TileMode.CLAMP,
    )

    private val sheenShader = RadialGradient(
        -0.42f,
        -0.48f,
        0.85f,
        intArrayOf(
            Color.argb(26, 255, 255, 255),
            Color.argb(12, 255, 255, 255),
            Color.argb(0, 255, 255, 255),
        ),
        floatArrayOf(0f, 0.5f, 1f),
        Shader.TileMode.CLAMP,
    )

    private val shaderCache = WeakHashMap<SmokeStyle, Shaders>()

    private class Shaders(val base: Shader, val vignette: Shader)

    fun isNight(context: Context): Boolean {
        val mode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return mode == Configuration.UI_MODE_NIGHT_YES
    }

    fun iconBitmap(context: Context, night: Boolean): Bitmap? {
        val drawable = ContextCompat.getDrawable(context, R.drawable.ic_type_audio)?.mutate() ?: return null
        val size = 96
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setTint(if (night) Color.WHITE else ICON_LIGHT_TINT)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(canvas)
        return bitmap
    }

    fun render(context: Context, key: String, size: Int = 256): Bitmap {
        val night = isNight(context)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val radius = size / 2f
        drawSmoke(canvas, radius, radius, radius, SmokeStyle.forKey(key, night), 0f)
        iconBitmap(context, night)?.let { drawIcon(canvas, radius, radius, radius, it, night) }
        return bitmap
    }

    internal fun drawSmoke(canvas: Canvas, cx: Float, cy: Float, radius: Float, style: SmokeStyle, time: Float) {
        if (radius <= 0f) return
        val t = time * style.timeScale
        synchronized(lock) {
            val layer = shaders(style)
            circle.reset()
            circle.addCircle(cx, cy, radius, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(circle)
            canvas.translate(cx, cy)
            canvas.scale(radius, radius)

            shaderPaint.alpha = 255
            shaderPaint.shader = layer.base
            canvas.drawPaint(shaderPaint)

            drawClouds(canvas, style, t)
            drawStreamers(canvas, style, t)
            drawAccents(canvas, style, t)

            shaderPaint.shader = layer.vignette
            canvas.drawPaint(shaderPaint)
            shaderPaint.shader = sheenShader
            canvas.drawPaint(shaderPaint)

            canvas.restore()
        }
    }

    fun drawIcon(canvas: Canvas, cx: Float, cy: Float, radius: Float, icon: Bitmap, night: Boolean) {
        if (radius <= 0f) return
        synchronized(lock) {
            haloPaint.shader = if (night) darkHaloShader else lightHaloShader
            canvas.save()
            canvas.translate(cx, cy)
            canvas.scale(radius, radius)
            canvas.drawPaint(haloPaint)
            canvas.restore()

            val half = radius * ICON_FRACTION * 0.5f
            dst.set(cx - half, cy - half, cx + half, cy + half)
            iconPaint.alpha = (255f * ICON_ALPHA).roundToInt()
            canvas.drawBitmap(icon, null, dst, iconPaint)
        }
    }

    private fun shaders(style: SmokeStyle): Shaders {
        shaderCache[style]?.let { return it }
        val base = RadialGradient(
            0f,
            0f,
            1.12f,
            intArrayOf(style.baseCenter, style.baseMid, style.baseEdge),
            floatArrayOf(0f, 0.464f, 1f),
            Shader.TileMode.CLAMP,
        )
        val vignette = if (style.night) {
            val scale = 0.22f
            val tone = Color.rgb(
                (Color.red(style.baseEdge) * scale).roundToInt(),
                (Color.green(style.baseEdge) * scale).roundToInt(),
                (Color.blue(style.baseEdge) * scale).roundToInt(),
            )
            RadialGradient(
                0f,
                0f,
                1.04f,
                intArrayOf(
                    withAlpha(tone, 0),
                    withAlpha(tone, 0),
                    withAlpha(tone, 16),
                    withAlpha(tone, 32),
                    withAlpha(tone, 48),
                    withAlpha(tone, 58),
                ),
                floatArrayOf(0f, 0.84f, 0.905f, 0.95f, 0.98f, 1f),
                Shader.TileMode.CLAMP,
            )
        } else {
            val scale = 0.62f
            val tone = Color.rgb(
                (Color.red(style.baseEdge) * scale).roundToInt(),
                (Color.green(style.baseEdge) * scale).roundToInt(),
                (Color.blue(style.baseEdge) * scale).roundToInt(),
            )
            RadialGradient(
                0f,
                0f,
                1.04f,
                intArrayOf(
                    withAlpha(tone, 0),
                    withAlpha(tone, 0),
                    withAlpha(tone, 10),
                    withAlpha(tone, 22),
                    withAlpha(tone, 36),
                    withAlpha(tone, 44),
                ),
                floatArrayOf(0f, 0.84f, 0.905f, 0.95f, 0.98f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        return Shaders(base, vignette).also { shaderCache[style] = it }
    }

    private fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha shl 24)

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun smokePaint(style: SmokeStyle): Paint = if (style.night) screenPaint else puffPaint

    private fun drawClouds(canvas: Canvas, style: SmokeStyle, t: Float) {
        val scale = if (style.night) 1f else LIGHT_CLOUD_ALPHA
        for (c in style.clouds) {
            val ang = c.phase + c.speed * t + c.wobAmp * sin(c.wobFreq * t + c.wobPhase)
            val orbit = c.orbit * (1f + 0.18f * sin(c.wobFreq * 0.7f * t + c.wobPhase * 1.7f))
            val px = cos(ang) * orbit
            val py = sin(ang) * orbit
            val size = c.size * (1f + 0.10f * sin(c.breathFreq * t + c.breathPhase))
            val alpha = c.alpha * scale * (0.78f + 0.22f * sin(c.breathFreq * 0.8f * t + c.breathPhase * 1.3f))
            val rotation = (c.rot0 + c.spin * t) * RAD_TO_DEG
            drawPuff(canvas, style.textures[c.color][c.variant], px, py, size, size * 0.92f, rotation, alpha, puffPaint)
        }
    }

    private fun drawStreamers(canvas: Canvas, style: SmokeStyle, t: Float) {
        val scale = if (style.night) 1f else LIGHT_STREAMER_ALPHA
        val paint = smokePaint(style)
        for (s in style.streamers) {
            val wave = s.bendPhase + s.bendFreq * t
            val swing = s.angle + s.speed * t + s.wobAmp * sin(s.wobFreq * t + s.wobPhase)
            val pulse = 1f + s.pulseAmp * sin(s.pulseFreq * t + s.pulsePhase)
            val last = (s.count - 1).coerceAtLeast(1)
            for (i in 0..last) {
                val u = i / last.toFloat()
                val phase = u * PI_F * s.bendK + wave
                val theta = swing + (u - 0.5f) * s.span + 0.16f * sin(phase)
                val r = (s.r0 + (s.r1 - s.r0) * u + s.bendAmp * sin(phase + 1.6f)) * pulse
                val radial = ((s.r1 - s.r0) + s.bendAmp * s.bendK * PI_F * cos(phase + 1.6f)) * pulse
                val angular = s.span + 0.16f * s.bendK * PI_F * cos(phase)
                val cosT = cos(theta)
                val sinT = sin(theta)
                val px = cosT * r
                val py = sinT * r
                val dx = radial * cosT - r * sinT * angular
                val dy = radial * sinT + r * cosT * angular
                val taper = 0.38f + 0.62f * smoothstep(0f, 0.55f, u)
                val flow = 0.78f + 0.22f * sin(u * PI_F * 3f + s.flowFreq * t + s.flowPhase)
                val size = s.size * taper * flow
                val alpha = s.alpha * scale * taper * (0.78f + 0.22f * sin(u * 7f + t * s.flowFreq + s.flowPhase))
                val color = if (u < 0.45f) s.colorA else s.colorB
                val rotation = atan2(dy, dx) * RAD_TO_DEG + 10f * sin(t * 0.2f + u * 4f + s.flowPhase)
                drawPuff(canvas, style.textures[color][s.variant], px, py, size * s.stretch, size, rotation, alpha, paint)
            }
        }
    }

    private fun drawAccents(canvas: Canvas, style: SmokeStyle, t: Float) {
        val scale = if (style.night) 1f else LIGHT_ACCENT_ALPHA
        val paint = smokePaint(style)
        for (a in style.accents) {
            val wave = a.bendPhase + a.bendFreq * t
            val swing = a.angle + a.speed * t + a.wobAmp * sin(a.wobFreq * t + a.wobPhase)
            val pulse = 1f + a.pulseAmp * sin(a.pulseFreq * t + a.pulsePhase)
            val last = (a.count - 1).coerceAtLeast(1)
            for (i in 0..last) {
                val u = i / last.toFloat()
                val phase = u * PI_F * a.bendK + wave
                val theta = swing + (u - 0.5f) * a.span + 0.16f * sin(phase)
                val r = (a.r0 + (a.r1 - a.r0) * u + a.bendAmp * sin(phase + 1.6f)) * pulse
                val radial = ((a.r1 - a.r0) + a.bendAmp * a.bendK * PI_F * cos(phase + 1.6f)) * pulse
                val angular = a.span + 0.16f * a.bendK * PI_F * cos(phase)
                val cosT = cos(theta)
                val sinT = sin(theta)
                val px = cosT * r
                val py = sinT * r
                val dx = radial * cosT - r * sinT * angular
                val dy = radial * sinT + r * cosT * angular
                val taper = 0.42f + 0.58f * smoothstep(0f, 0.5f, u)
                val flow = 0.76f + 0.24f * sin(u * PI_F * 2.6f + a.flowFreq * t + a.flowPhase)
                val size = a.size * taper * flow
                val alpha = a.alpha * scale * taper * (0.78f + 0.22f * sin(u * 6f + t * a.flowFreq + a.flowPhase))
                val rotation = atan2(dy, dx) * RAD_TO_DEG + 14f * sin(t * 0.22f + u * 3f + a.flowPhase)
                drawPuff(canvas, style.textures[a.color][a.variant], px, py, size * a.stretch, size, rotation, alpha, paint)
            }
        }
    }

    private fun drawPuff(
        canvas: Canvas,
        texture: Bitmap,
        x: Float,
        y: Float,
        rx: Float,
        ry: Float,
        rotation: Float,
        alpha: Float,
        paint: Paint,
    ) {
        if (alpha <= 0.003f || rx <= 0f || ry <= 0f) return
        paint.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(rotation)
        dst.set(-rx, -ry, rx, ry)
        canvas.drawBitmap(texture, null, dst, paint)
        canvas.restore()
    }
}
