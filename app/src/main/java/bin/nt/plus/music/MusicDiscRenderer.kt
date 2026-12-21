package bin.nt.plus.music

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.content.ContextCompat
import bin.nt.plus.R
import kotlin.math.max

object MusicDiscRenderer {

    fun iconBitmap(context: Context): Bitmap? {
        val drawable = ContextCompat.getDrawable(context, R.drawable.ic_type_audio)?.mutate() ?: return null
        val size = 96
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setTint(Color.WHITE)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(canvas)
        return bitmap
    }

    fun render(context: Context, artwork: Bitmap?, key: String, size: Int = 256): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val radius = size / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (artwork != null) {
            val scale = maxOf(size / artwork.width.toFloat(), size / artwork.height.toFloat())
            val width = artwork.width * scale
            val height = artwork.height * scale
            paint.shader = null
            canvas.drawBitmap(
                artwork,
                null,
                RectF(
                    radius - width / 2f,
                    radius - height / 2f,
                    radius + width / 2f,
                    radius + height / 2f,
                ),
                paint,
            )
        } else {
            paint.shader = shader(key, size)
            canvas.drawCircle(radius, radius, radius, paint)
        }
        paint.shader = null
        paint.alpha = (255 * 0.34f).toInt()
        ContextCompat.getDrawable(context, R.drawable.ic_type_audio)?.mutate()?.let { icon ->
            val iconSize = size * 0.42f
            icon.setTint(Color.WHITE)
            icon.setBounds(
                (radius - iconSize / 2f).toInt(),
                (radius - iconSize / 2f).toInt(),
                (radius + iconSize / 2f).toInt(),
                (radius + iconSize / 2f).toInt(),
            )
            icon.draw(canvas)
        }
        return bitmap
    }

    private fun shader(key: String, size: Int): Shader {
        var hash = 0x811C9DC5.toInt()
        for (byte in key.toByteArray()) {
            hash = ((hash xor byte.toInt()) * 0x01000193) and 0x7FFFFFFF
        }
        val radians = Math.toRadians(Math.floorMod(hash, 360).toDouble())
        val dx = (Math.cos(radians) * size / 2f).toFloat()
        val dy = (Math.sin(radians) * size / 2f).toFloat()
        return LinearGradient(
            size / 2f - dx,
            size / 2f - dy,
            size / 2f + dx,
            size / 2f + dy,
            PALETTES[Math.floorMod(hash, PALETTES.size)],
            null,
            Shader.TileMode.CLAMP,
        )
    }

    private val PALETTES = arrayOf(
        intArrayOf(0xFF14213D.toInt(), 0xFF3E2C5A.toInt(), 0xFF6D3B73.toInt(), 0xFF1F3A5F.toInt()),
        intArrayOf(0xFF101820.toInt(), 0xFF2D4263.toInt(), 0xFF4B3F72.toInt(), 0xFF1E4D4B.toInt()),
        intArrayOf(0xFF1A1423.toInt(), 0xFF4A2545.toInt(), 0xFF743259.toInt(), 0xFF2F3A5C.toInt()),
        intArrayOf(0xFF0F2027.toInt(), 0xFF203A43.toInt(), 0xFF3D2C4F.toInt(), 0xFF5B3A56.toInt()),
        intArrayOf(0xFF151515.toInt(), 0xFF3B2A4D.toInt(), 0xFF6A3D5A.toInt(), 0xFF243B55.toInt()),
        intArrayOf(0xFF191A2E.toInt(), 0xFF352F5C.toInt(), 0xFF5E3A6E.toInt(), 0xFF2C5364.toInt()),
    )
}
