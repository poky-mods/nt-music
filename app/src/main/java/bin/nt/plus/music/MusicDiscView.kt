package bin.nt.plus.music

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import androidx.appcompat.widget.AppCompatImageView

class MusicDiscView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : AppCompatImageView(context, attrs) {

    private val discPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        alpha = (255 * 0.34f).toInt()
    }
    private val shaderMatrix = Matrix()
    private var fallbackShader: Shader? = null
    private var source: Bitmap? = null
    private var sourceDrawable: Drawable? = null
    private var iconBitmap: Bitmap? = null
    private var angle = 0f
    private var lastFrame = 0L

    var spinning = false
        set(value) {
            if (field == value) return
            field = value
            if (value) {
                lastFrame = SystemClock.uptimeMillis()
                postInvalidate()
            } else {
                invalidate()
            }
        }

    init {
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setOval(0, 0, view.width.coerceAtLeast(1), view.height.coerceAtLeast(1))
            }
        }
        clipToOutline = true
        iconBitmap = MusicDiscRenderer.iconBitmap(context)
    }

    fun setArtwork(bitmap: Bitmap?, key: String) {
        if (bitmap != null) {
            setImageBitmap(bitmap)
        } else {
            setImageBitmap(null)
            buildFallbackShader(key)
            invalidate()
        }
    }

    override fun setImageBitmap(bm: Bitmap?) {
        super.setImageBitmap(bm)
        rebuildSource()
    }

    override fun setImageResource(resId: Int) {
        super.setImageResource(resId)
        rebuildSource()
    }

    override fun setImageDrawable(drawable: Drawable?) {
        super.setImageDrawable(drawable)
        rebuildSource()
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        val current = sourceDrawable
        if (current != null && current !is BitmapDrawable && current !is ColorDrawable) {
            rebuildSource()
        }
        if (source == null) buildFallbackShader(lastArtKey)
        updateShader()
    }

    private var lastArtKey: String = ""

    private fun buildFallbackShader(key: String) {
        lastArtKey = key
        val radius = minOf(width, height) / 2f
        if (radius <= 0f) {
            fallbackShader = null
            return
        }
        var hash = 0x811C9DC5.toInt()
        for (byte in key.toByteArray()) {
            hash = ((hash xor byte.toInt()) * 0x01000193) and 0x7FFFFFFF
        }
        val rotation = Math.floorMod(hash, 360).toFloat()
        val radians = Math.toRadians(rotation.toDouble())
        val dx = (Math.cos(radians) * radius).toFloat()
        val dy = (Math.sin(radians) * radius).toFloat()
        val colors = SMOKE_PALETTES[Math.floorMod(hash, SMOKE_PALETTES.size)]
        fallbackShader = LinearGradient(
            width / 2f - dx,
            height / 2f - dy,
            width / 2f + dx,
            height / 2f + dy,
            colors,
            null,
            Shader.TileMode.CLAMP,
        )
    }

    private fun rebuildSource() {
        val current = drawable
        sourceDrawable = current
        source = when (current) {
            null -> null
            is BitmapDrawable -> current.bitmap
            is ColorDrawable -> Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).apply {
                eraseColor(current.color)
            }
            else -> drawableToBitmap(current, maxOf(width, height).takeIf { it > 0 } ?: 256)
        }
        discPaint.shader = null
        invalidate()
    }

    private fun drawableToBitmap(drawable: Drawable?, size: Int): Bitmap? {
        if (drawable == null) return null
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(canvas)
        return bitmap
    }

    private fun updateShader() {
        val bitmap = source
        val radius = minOf(width, height) / 2f
        if (bitmap == null || radius <= 0f) {
            discPaint.shader = null
            return
        }
        val scale = maxOf(radius * 2f / bitmap.width, radius * 2f / bitmap.height)
        shaderMatrix.reset()
        shaderMatrix.setScale(scale, scale)
        shaderMatrix.postTranslate(
            width / 2f - bitmap.width * scale / 2f,
            height / 2f - bitmap.height * scale / 2f,
        )
        discPaint.shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(shaderMatrix)
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (spinning) {
            val now = SystemClock.uptimeMillis()
            val next = lastFrame + FRAME_MS
            if (now >= next) {
                angle = (angle + STEP_DEGREES) % 360f
                lastFrame = now
            }
            postInvalidateDelayed(if (now >= next) FRAME_MS else next - now)
        }

        val centerX = width / 2f
        val centerY = height / 2f
        val radius = minOf(width, height) / 2f
        if (radius <= 0f) return

        if (discPaint.shader == null) updateShader()
        fallbackPaint.shader = fallbackShader

        canvas.save()
        if (angle != 0f) canvas.rotate(angle, centerX, centerY)
        if (discPaint.shader != null) {
            canvas.drawCircle(centerX, centerY, radius, discPaint)
        } else {
            canvas.drawCircle(centerX, centerY, radius, fallbackPaint)
        }
        canvas.restore()

        val icon = iconBitmap ?: return
        val iconSize = radius * 0.42f
        canvas.drawBitmap(
            icon,
            null,
            RectF(
                centerX - iconSize / 2f,
                centerY - iconSize / 2f,
                centerX + iconSize / 2f,
                centerY + iconSize / 2f,
            ),
            iconPaint,
        )
    }

    private companion object {
        const val FRAME_MS = 16L
        const val STEP_DEGREES = 0.6f
        val SMOKE_PALETTES = arrayOf(
            intArrayOf(0xFF14213D.toInt(), 0xFF3E2C5A.toInt(), 0xFF6D3B73.toInt(), 0xFF1F3A5F.toInt()),
            intArrayOf(0xFF101820.toInt(), 0xFF2D4263.toInt(), 0xFF4B3F72.toInt(), 0xFF1E4D4B.toInt()),
            intArrayOf(0xFF1A1423.toInt(), 0xFF4A2545.toInt(), 0xFF743259.toInt(), 0xFF2F3A5C.toInt()),
            intArrayOf(0xFF0F2027.toInt(), 0xFF203A43.toInt(), 0xFF3D2C4F.toInt(), 0xFF5B3A56.toInt()),
            intArrayOf(0xFF151515.toInt(), 0xFF3B2A4D.toInt(), 0xFF6A3D5A.toInt(), 0xFF243B55.toInt()),
            intArrayOf(0xFF191A2E.toInt(), 0xFF352F5C.toInt(), 0xFF5E3A6E.toInt(), 0xFF2C5364.toInt()),
        )
    }
}
