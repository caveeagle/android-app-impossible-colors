package org.caveeagle.impossiblecolors

import android.content.Context
import android.util.AttributeSet
import android.view.ViewGroup
import kotlin.math.min

/**
 * Shows its single child turned 90° clockwise, so it reads upright when the phone is held with its
 * right edge up. The child's width is this view's height; its height (this view's width) wraps the
 * content up to [maxChildHeight]. Touches are delivered to the turned child by the framework.
 */
class QuarterTurnLayout(context: Context, attrs: AttributeSet?) : ViewGroup(context, attrs) {

    var maxChildHeight = Int.MAX_VALUE
        set(value) {
            field = value
            requestLayout()
        }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val child = getChildAt(0) ?: return setMeasuredDimension(0, 0)
        val childWidth = MeasureSpec.getSize(heightMeasureSpec)
        val childHeightLimit = min(maxChildHeight, MeasureSpec.getSize(widthMeasureSpec))
        child.measure(
            MeasureSpec.makeMeasureSpec(childWidth, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(childHeightLimit, MeasureSpec.AT_MOST),
        )
        setMeasuredDimension(child.measuredHeight, childWidth)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val child = getChildAt(0) ?: return
        child.layout(0, 0, child.measuredWidth, child.measuredHeight)
        // Turning around the top-left corner moves the child left of this view; shift it back in.
        child.pivotX = 0f
        child.pivotY = 0f
        child.rotation = 90f
        child.translationX = child.measuredHeight.toFloat()
    }
}
