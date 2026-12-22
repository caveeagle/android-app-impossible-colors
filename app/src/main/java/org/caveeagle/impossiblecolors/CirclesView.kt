package org.caveeagle.impossiblecolors

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.abs

/**
 * Two circles of radius width/4, centred horizontally and placed symmetrically around the
 * vertical centre. A one-finger vertical drag moves them apart (finger up) or together (finger down).
 *
 * Matching mode ([matchColor] non-null): the circles are frozen, a sample rectangle of that colour is
 * drawn to the right of them, and a tap calls [onMatchTap].
 */
class CirclesView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    var pair: ColorPair? = null
        set(value) {
            field = value
            value?.let {
                topPaint.color = it.top
                bottomPaint.color = it.bottom
                it.mix?.let { mix -> mixPaint.color = mix }
            }
            invalidate()
        }

    /** Colour of the sample rectangle; null = normal mode (no rectangle, circles can be dragged). */
    var matchColor: Int? = null
        set(value) {
            field = value
            value?.let { samplePaint.color = it }
            invalidate()
        }

    /** Called on a tap in matching mode. */
    var onMatchTap: (() -> Unit)? = null

    /** Distance from the view centre to each circle centre, px; null until the first layout (then height/4). */
    var offset: Float? = null
        private set

    private val topPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bottomPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val mixPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val topCircle = Path()
    private val bottomCircle = Path()
    private val lens = Path()
    private val samplePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sampleRect = RectF()
    private val sampleCornerRadius = SAMPLE_CORNER_RADIUS_DP * resources.displayMetrics.density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    private var dragPointerId = MotionEvent.INVALID_POINTER_ID
    private var dragStartY = 0f
    private var dragStartOffset = 0f

    fun restoreOffset(saved: Float) {
        offset = saved
        invalidate()
    }

    private fun currentOffset(): Float {
        val clamped = (offset ?: height / 4f).coerceIn(0f, height / 2f)
        offset = clamped
        return clamped
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)
        val pair = pair ?: return
        if (width == 0 || height == 0) return

        val radius = width * RADIUS_TO_WIDTH
        val centreX = width / 2f
        val centreY = height / 2f
        val offset = currentOffset()

        topCircle.rewind()
        topCircle.addCircle(centreX, centreY - offset, radius, Path.Direction.CW)
        bottomCircle.rewind()
        bottomCircle.addCircle(centreX, centreY + offset, radius, Path.Direction.CW)
        canvas.drawPath(topCircle, topPaint)
        canvas.drawPath(bottomCircle, bottomPaint)

        if (pair.mix != null && lens.op(topCircle, bottomCircle, Path.Op.INTERSECT)) {
            canvas.drawPath(lens, mixPaint)
        }

        if (matchColor != null) {
            // Fixed size, centred in the free band between the circles' right edge (0.75 w) and the screen edge;
            // vertically centred: 58% of the height plus one square (side = rectangle width) at each end.
            val left = sampleLeft()
            val right = width * SAMPLE_RIGHT_TO_WIDTH
            val square = right - left
            sampleRect.set(left, height * 0.21f - square, right, height * 0.79f + square)
            canvas.drawRoundRect(sampleRect, sampleCornerRadius, sampleCornerRadius, samplePaint)
        }
    }

    /** Left edge of the sample rectangle, px; dialogs must stay left of it. */
    fun sampleLeft() = width * SAMPLE_LEFT_TO_WIDTH

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (matchColor != null) return handleMatchTouch(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dragPointerId = event.getPointerId(0)
                dragStartY = event.y
                dragStartOffset = currentOffset()
            }
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(dragPointerId)
                if (index >= 0) {
                    offset = (dragStartOffset + dragStartY - event.getY(index)).coerceIn(0f, height / 2f)
                    invalidate()
                }
            }
            MotionEvent.ACTION_POINTER_UP ->
                if (event.getPointerId(event.actionIndex) == dragPointerId) {
                    dragPointerId = MotionEvent.INVALID_POINTER_ID
                }
            MotionEvent.ACTION_UP -> {
                dragPointerId = MotionEvent.INVALID_POINTER_ID
                performClick()
            }
            MotionEvent.ACTION_CANCEL -> dragPointerId = MotionEvent.INVALID_POINTER_ID
        }
        return true
    }

    /** In matching mode a tap (not a drag) opens the picker; the circles stay where they are. */
    private fun handleMatchTouch(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> dragStartY = event.y
            MotionEvent.ACTION_UP -> if (abs(event.y - dragStartY) < touchSlop) {
                performClick()
                onMatchTap?.invoke()
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private companion object {
        const val RADIUS_TO_WIDTH = 0.25f
        const val SAMPLE_CORNER_RADIUS_DP = 8f
        const val SAMPLE_LEFT_TO_WIDTH = 0.79f
        const val SAMPLE_RIGHT_TO_WIDTH = 0.96f
    }
}
