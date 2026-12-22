package org.caveeagle.impossiblecolors

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

/**
 * Two circles of radius width/4, centred horizontally and placed symmetrically around the
 * vertical centre. A one-finger vertical drag moves them apart (finger up) or together (finger down).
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

    /** Distance from the view centre to each circle centre, px; null until the first layout (then height/4). */
    var offset: Float? = null
        private set

    private val topPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bottomPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val mixPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val topCircle = Path()
    private val bottomCircle = Path()
    private val lens = Path()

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
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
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

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private companion object {
        const val RADIUS_TO_WIDTH = 0.25f
    }
}
