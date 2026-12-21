package bin.nt.plus.music.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.util.AttributeSet
import android.view.MotionEvent
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class FastScrollerRecyclerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0,
) : RecyclerView(context, attrs, defStyle) {

    private companion object {
        private const val HOLD_MILLIS = 1500
        private const val FADE_MILLIS = 300
        private const val MIN_SCREENS = 4
        private const val THUMB_WIDTH_DP = 8f
        private const val THUMB_HEIGHT_DP = 48f
    }

    private val thumbColor = 0xDD666666.toInt()
    private val dragColor = 0xFF1E88E5.toInt()
    private val trackColor = 0x11000000

    private val density = context.resources.displayMetrics.density
    private val thumbWidth = THUMB_WIDTH_DP * density
    private val thumbHeight = THUMB_HEIGHT_DP * density

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbRect = RectF()

    private var scrollerEnabled = true
    private var dragging = false
    private var visible = false
    private var lastScrollPosition = -1
    private var lastInteractionTime = 0L
    private var touchOffset = 0f
    private var platformBarEnabled = true

    init {
        setWillNotDraw(false)

        addOnScrollListener(object : OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (!dragging) lastInteractionTime = SystemClock.uptimeMillis()
                invalidate()
            }
        })

        layoutManager = LinearLayoutManager(context)
        itemAnimator = null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val listAdapter = adapter
        if (!scrollerEnabled || listAdapter == null) return

        val itemCount = listAdapter.itemCount
        val rows = childCount

        if (rows <= 0 || itemCount - rows <= 0 || itemCount / rows <= MIN_SCREENS) {
            if (!platformBarEnabled) {
                platformBarEnabled = true
                isVerticalScrollBarEnabled = true
            }
            visible = false
            return
        }

        val scrollableRange = computeVerticalScrollRange() - computeVerticalScrollExtent()
        if (scrollableRange <= 0) {
            visible = false
            return
        }
        val offset = computeVerticalScrollOffset()

        val alpha = currentAlpha()
        if (alpha <= 0f) {
            visible = false
            return
        }

        visible = true
        if (platformBarEnabled) {
            platformBarEnabled = false
            isVerticalScrollBarEnabled = false
        }

        val w = width.toFloat()
        val h = height.toFloat()

        paint.color = withAlpha(trackColor, alpha)
        val trackLeft = w - thumbWidth * alpha
        canvas.drawRect(trackLeft, 0f, w, h, paint)

        paint.color = withAlpha(if (dragging) dragColor else thumbColor, alpha)
        val thumbTop = offset.toFloat() / scrollableRange * (h - thumbHeight)
        val thumbBottom = thumbTop + thumbHeight

        thumbRect.set(w - thumbWidth * 2f, thumbTop, w, thumbBottom)
        canvas.drawRect(trackLeft, thumbTop, w, thumbBottom, paint)

        if (alpha < 1f) postInvalidateOnAnimation()
    }

    private fun currentAlpha(): Float {
        if (dragging) return 1f
        val idle = (SystemClock.uptimeMillis() - lastInteractionTime).toInt()
        if (idle <= HOLD_MILLIS) return 1f
        val fadeTime = idle - HOLD_MILLIS
        return if (fadeTime < FADE_MILLIS) 1f - fadeTime / FADE_MILLIS.toFloat() else 0f
    }

    private fun withAlpha(color: Int, alpha: Float): Int {
        val a = (Color.alpha(color) * alpha).toInt()
        return (a shl 24) or (color and 0x00FFFFFF)
    }

    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        if (scrollerEnabled && visible && e.actionMasked == MotionEvent.ACTION_DOWN &&
            thumbRect.contains(e.x, e.y)
        ) {
            dragging = true
            touchOffset = thumbRect.top - e.y
            parent?.requestDisallowInterceptTouchEvent(true)
            return true
        }
        return super.onInterceptTouchEvent(e)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!dragging) return super.onTouchEvent(e)

        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastScrollPosition = -1
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val listAdapter = adapter ?: return true
                val manager = layoutManager as? LinearLayoutManager ?: return true
                val travel = height - thumbHeight
                if (travel <= 0f) return true

                val fraction = ((e.y + touchOffset) / travel).coerceIn(0f, 1f)
                val position = ((listAdapter.itemCount - 1) * fraction).toInt()
                if (position != lastScrollPosition) {
                    lastScrollPosition = position
                    manager.scrollToPositionWithOffset(position, 0)
                }
                invalidate()
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragging = false
                lastInteractionTime = SystemClock.uptimeMillis()
                parent?.requestDisallowInterceptTouchEvent(false)
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(e)
    }
}
