package com.alimuzaffar.lib.widgets

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat
import androidx.customview.widget.ExploreByTouchHelper
import com.alimuzaffar.lib.widgets.connectpattern.R
import com.alimuzaffar.lib.widgets.connectpattern.core.CONNECT_PATTERN_HOLD_MILLIS
import com.alimuzaffar.lib.widgets.connectpattern.core.ConnectPatternAnimation
import com.alimuzaffar.lib.widgets.connectpattern.core.ConnectPatternDots
import com.alimuzaffar.lib.widgets.connectpattern.core.ConnectPatternGrid
import com.alimuzaffar.lib.widgets.connectpattern.core.ConnectPatternMotion
import com.alimuzaffar.lib.widgets.connectpattern.core.R as CoreR

/**
 * Dots that the user connects by dragging a finger over them, like the pattern of a lock screen.
 *
 * Dots are numbered from 0 to 8, from the left to the right and the top to the bottom of a 3 by 3
 * grid, in right to left languages as well. The numbers stay the same with fewer dots: two are 0
 * and 2, three are 0, 2 and 4, five are 0, 2, 4, 6 and 8.
 *
 * @author Magda Myka
 */
public open class ConnectPatternView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
    defStyleRes: Int = 0,
) : View(context, attrs, defStyleAttr, defStyleRes) {

    public interface OnConnectPatternListener {
        /** Called shortly after the finger lifts, with the numbers of at least two dots. */
        public fun onPatternEntered(result: ArrayList<Int>)

        /** Called instead if there is only one dot, or something interrupted the gesture. */
        public fun onPatternAbandoned()
        public fun animateInStart()
        public fun animateInEnd()
        public fun animateOutStart()
        public fun animateOutEnd()
    }

    private enum class Phase {
        SHOWN,

        /** Invisible until [animateIn] has started, although the view itself may be visible. */
        WAITING_TO_ENTER,
        ENTERING,
        EXITING,

        /** Has animated out. */
        HIDDEN,
    }

    private val dots: ConnectPatternDots
    private val dotRadius: Float
    private val dotDrawable: Drawable?
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val enterMotion: ConnectPatternMotion
    private val exitMotion: ConnectPatternMotion
    private var grid: ConnectPatternGrid

    private var listener: OnConnectPatternListener? = null

    /** The pattern so far, in the order it was entered. */
    private val connected = ArrayList<Int>()
    private var activePointer = MotionEvent.INVALID_POINTER_ID
    private var fingerX = 0f
    private var fingerY = 0f

    /** True from when the finger lifts until the pattern is reported. */
    private var isFinished = false
    private val reportPattern = Runnable { reportPattern() }

    private var phase = Phase.SHOWN

    /** Drives all dots. */
    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        interpolator = null // Linear, every dot has its own easing.
        addUpdateListener { invalidate() }
        addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) = onDotsSettled()
        })
    }
    private var startsWithExit = false
    private var startDelay = 0L
    private var startsAfterLayout = false
    private val startAnimation = Runnable { startAnimation() }

    private val accessibility: DotsAccessibility

    init {
        val density = resources.displayMetrics.density
        val array = context.obtainStyledAttributes(
            attrs, R.styleable.ConnectPatternView, defStyleAttr, defStyleRes,
        )
        dots = when (array.getInt(R.styleable.ConnectPatternView_connectPatternNumber, 9)) {
            2 -> ConnectPatternDots.TWO
            3 -> ConnectPatternDots.THREE
            5 -> ConnectPatternDots.FIVE
            else -> ConnectPatternDots.NINE
        }
        val animation =
            when (array.getInt(R.styleable.ConnectPatternView_connectPatternAnimationType, 1)) {
                0 -> ConnectPatternAnimation.NONE
                2 -> ConnectPatternAnimation.BOTTOM
                else -> ConnectPatternAnimation.MIDDLE
            }
        dotRadius = array.getDimension(
            R.styleable.ConnectPatternView_connectPatternCircleRadius, 14 * density,
        )
        dotPaint.color =
            array.getColor(R.styleable.ConnectPatternView_connectPatternCircleColor, Color.BLACK)
        dotDrawable = array.getDrawable(R.styleable.ConnectPatternView_connectPatternDrawable)
        linePaint.color =
            array.getColor(R.styleable.ConnectPatternView_connectPatternLineColor, Color.LTGRAY)
        linePaint.strokeWidth = array.getDimension(
            R.styleable.ConnectPatternView_connectPatternLineWidth, 7 * density,
        )
        array.recycle()

        enterMotion = ConnectPatternMotion(dots, animation, isExiting = false)
        exitMotion = ConnectPatternMotion(dots, animation, isExiting = true)
        grid = createGrid(0, 0)

        // The helper makes the view focusable, but it does nothing with the keys of a keyboard.
        val wasFocusable = isFocusable
        accessibility = DotsAccessibility()
        isFocusable = wasFocusable
        ViewCompat.setAccessibilityDelegate(this, accessibility)
    }

    public fun setOnConnectPatternListener(l: OnConnectPatternListener?) {
        listener = l
    }

    private fun createGrid(width: Int, height: Int) = ConnectPatternGrid(
        dots = dots,
        left = paddingLeft.toFloat(),
        top = paddingTop.toFloat(),
        right = (width - paddingRight).toFloat(),
        bottom = (height - paddingBottom).toFloat(),
        height = height.toFloat(),
        dotRadius = dotRadius,
        touchRadius = dotRadius + maxOf(linePaint.strokeWidth, 4 * resources.displayMetrics.density),
    )

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        // Not in onSizeChanged, because the padding may change without the size.
        grid = createGrid(width, height)
        accessibility.invalidateRoot()
        if (startsAfterLayout) {
            startsAfterLayout = false
            postDelayed(startAnimation, startDelay)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        removeCallbacks(reportPattern)
        clearPattern()
        if (startsAfterLayout) return
        removeCallbacks(startAnimation)
        when (phase) {
            Phase.WAITING_TO_ENTER, Phase.ENTERING -> {
                super.setVisibility(VISIBLE)
                phase = Phase.SHOWN
            }
            Phase.EXITING -> phase = Phase.HIDDEN
            Phase.SHOWN, Phase.HIDDEN -> Unit
        }
        animator.cancel()
    }

    // region Animation

    /**
     * Makes the view visible and animates the dots in. Does nothing while they are animating.
     *
     * @param delay in milliseconds, from when the view has been laid out
     */
    @JvmOverloads
    public fun animateIn(delay: Long = 0) {
        if (isAnimating) return
        if (visibility == GONE) super.setVisibility(INVISIBLE)
        phase = Phase.WAITING_TO_ENTER
        invalidate()
        schedule(isExit = false, delay)
    }

    /**
     * Animates the dots out. They stay invisible until [animateIn], or until the visibility is set
     * to [VISIBLE][View.VISIBLE]. Does nothing while they are animating.
     *
     * @param delay in milliseconds, from when the view has been laid out
     */
    @JvmOverloads
    public fun animateOut(delay: Long = 0) {
        if (isAnimating) return
        schedule(isExit = true, delay)
    }

    private val isAnimating get() = phase == Phase.ENTERING || phase == Phase.EXITING

    private fun schedule(isExit: Boolean, delay: Long) {
        startsWithExit = isExit
        startDelay = delay
        removeCallbacks(startAnimation)
        startsAfterLayout = !isLaidOut
        when {
            startsAfterLayout -> Unit
            delay > 0 -> postDelayed(startAnimation, delay)
            else -> startAnimation()
        }
    }

    private fun startAnimation() {
        if (!isFinished) abandonPattern()
        if (startsWithExit) {
            phase = Phase.EXITING
            animator.duration = exitMotion.durationMillis.toLong()
            listener?.animateOutStart()
        } else {
            super.setVisibility(VISIBLE)
            phase = Phase.ENTERING
            animator.duration = enterMotion.durationMillis.toLong()
            listener?.animateInStart()
        }
        accessibility.invalidateRoot()
        animator.start()
    }

    private fun onDotsSettled() {
        if (!isAnimating) return // Detached.
        val hasExited = phase == Phase.EXITING
        phase = if (hasExited) Phase.HIDDEN else Phase.SHOWN
        invalidate()
        accessibility.invalidateRoot()
        if (hasExited) listener?.animateOutEnd() else listener?.animateInEnd()
    }

    override fun setVisibility(visibility: Int) {
        super.setVisibility(visibility)
        if (visibility == VISIBLE && phase == Phase.HIDDEN) {
            phase = Phase.SHOWN
            invalidate()
            accessibility.invalidateRoot()
        }
    }

    // endregion

    // region Drawing

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val motion = when (phase) {
            Phase.WAITING_TO_ENTER, Phase.HIDDEN -> return
            Phase.ENTERING -> enterMotion
            Phase.EXITING -> exitMotion
            Phase.SHOWN -> null
        }
        val progress = animator.animatedFraction
        drawLines(canvas, motion, progress)
        for (dot in dots.numbers) {
            drawDot(canvas, grid.x(dot, motion, progress), grid.y(dot, motion, progress))
        }
    }

    private fun drawLines(canvas: Canvas, motion: ConnectPatternMotion?, progress: Float) {
        if (connected.isEmpty()) return
        var x = grid.x(connected[0], motion, progress)
        var y = grid.y(connected[0], motion, progress)
        for (i in 1 until connected.size) {
            val nextX = grid.x(connected[i], motion, progress)
            val nextY = grid.y(connected[i], motion, progress)
            canvas.drawLine(x, y, nextX, nextY, linePaint)
            x = nextX
            y = nextY
        }
        if (activePointer != MotionEvent.INVALID_POINTER_ID) {
            canvas.drawLine(x, y, fingerX, fingerY, linePaint)
        }
    }

    private fun drawDot(canvas: Canvas, x: Float, y: Float) {
        if (dotDrawable == null) {
            canvas.drawCircle(x, y, dotRadius, dotPaint)
            return
        }
        val size = dotRadius.toInt()
        dotDrawable.setBounds(-size, -size, size, size)
        // Drawables only have whole pixels, a translation moves them smoothly.
        canvas.translate(x, y)
        dotDrawable.draw(canvas)
        canvas.translate(-x, -y)
    }

    // endregion

    // region Entering a pattern

    /** Whether the user can start a pattern, or go on with one. */
    private val isInteractive get() = isEnabled && phase == Phase.SHOWN && !isFinished

    @SuppressLint("ClickableViewAccessibility") // Dots are clickable, not the view.
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isInteractive) {
            if (!isFinished) abandonPattern()
            return false
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> return startPattern(event)
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(activePointer)
                if (index >= 0) followFinger(event, index)
            }
            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP -> {
                val index = event.actionIndex
                if (event.getPointerId(index) == activePointer) {
                    followFinger(event, index)
                    finishPattern()
                }
            }
            MotionEvent.ACTION_CANCEL -> abandonPattern()
        }
        return true
    }

    private fun startPattern(event: MotionEvent): Boolean {
        val dot = grid.dotAt(event.x, event.y)
        if (dot == ConnectPatternGrid.NO_DOT) return false
        connected.clear()
        connected += dot
        activePointer = event.getPointerId(0)
        fingerX = event.x
        fingerY = event.y
        // Or a scrolling parent takes over as soon as the finger moves.
        parent?.requestDisallowInterceptTouchEvent(true)
        onConnectedChanged()
        return true
    }

    private fun followFinger(event: MotionEvent, index: Int) {
        val countBefore = connected.size
        for (i in 0 until event.historySize) {
            moveTo(event.getHistoricalX(index, i), event.getHistoricalY(index, i))
        }
        moveTo(event.getX(index), event.getY(index))
        if (connected.size != countBefore) onConnectedChanged() else invalidate()
    }

    private fun moveTo(x: Float, y: Float) {
        grid.connect(fingerX, fingerY, x, y, connected)
        fingerX = x
        fingerY = y
    }

    /** For screen readers: connects dots one by one, and finishes with the last one again. */
    private fun clickDot(dot: Int): Boolean {
        if (!isInteractive || activePointer != MotionEvent.INVALID_POINTER_ID) return false
        when (dot) {
            connected.lastOrNull() -> finishPattern()
            in connected -> return false
            else -> {
                connected += dot
                onConnectedChanged()
            }
        }
        return true
    }

    private fun finishPattern() {
        activePointer = MotionEvent.INVALID_POINTER_ID
        isFinished = true
        invalidate()
        postDelayed(reportPattern, CONNECT_PATTERN_HOLD_MILLIS)
    }

    private fun reportPattern() {
        val result = ArrayList(connected)
        clearPattern()
        if (result.size > 1) listener?.onPatternEntered(result) else listener?.onPatternAbandoned()
    }

    private fun abandonPattern() {
        if (connected.isEmpty()) return
        clearPattern()
        listener?.onPatternAbandoned()
    }

    private fun clearPattern() {
        isFinished = false
        activePointer = MotionEvent.INVALID_POINTER_ID
        connected.clear()
        onConnectedChanged()
    }

    private fun onConnectedChanged() {
        invalidate()
        accessibility.invalidateRoot()
    }

    // endregion

    override fun dispatchHoverEvent(event: MotionEvent): Boolean =
        accessibility.dispatchHoverEvent(event) || super.dispatchHoverEvent(event)

    /** Presents every dot as a button to screen readers. */
    private inner class DotsAccessibility : ExploreByTouchHelper(this) {
        private val bounds = Rect()

        override fun getVirtualViewAt(x: Float, y: Float): Int {
            val dot = if (phase == Phase.SHOWN) grid.dotAt(x, y) else ConnectPatternGrid.NO_DOT
            return if (dot == ConnectPatternGrid.NO_DOT) INVALID_ID else dot
        }

        override fun getVisibleVirtualViews(virtualViewIds: MutableList<Int>) {
            if (phase == Phase.SHOWN) virtualViewIds.addAll(dots.numbers)
        }

        override fun onPopulateNodeForVirtualView(
            virtualViewId: Int,
            node: AccessibilityNodeInfoCompat,
        ) {
            val x = grid.x(virtualViewId)
            val y = grid.y(virtualViewId)
            val radius = grid.touchRadius
            bounds.set(
                (x - radius).toInt(), (y - radius).toInt(),
                (x + radius).toInt(), (y + radius).toInt(),
            )
            @Suppress("DEPRECATION") // The helper needs these to work out the bounds on screen.
            node.setBoundsInParent(bounds)
            node.className = Button::class.java.name
            node.contentDescription = description(virtualViewId)
            node.isEnabled = isEnabled

            val isConnected = virtualViewId in connected
            if (isConnected) {
                node.stateDescription = resources.getString(CoreR.string.connect_pattern_connected)
            }
            val isLast = virtualViewId == connected.lastOrNull()
            if (isInteractive && (isLast || !isConnected)) {
                val label = if (isLast) {
                    CoreR.string.connect_pattern_finish
                } else {
                    CoreR.string.connect_pattern_connect
                }
                node.isClickable = true
                node.addAction(
                    AccessibilityActionCompat(
                        AccessibilityNodeInfoCompat.ACTION_CLICK, resources.getString(label),
                    ),
                )
            }
        }

        private fun description(dot: Int) = resources.getString(
            CoreR.string.connect_pattern_dot, dots.numbers.indexOf(dot) + 1, dots.numbers.size,
        )

        override fun onPerformActionForVirtualView(
            virtualViewId: Int,
            action: Int,
            arguments: Bundle?,
        ): Boolean {
            if (action != AccessibilityNodeInfoCompat.ACTION_CLICK) return false
            if (!clickDot(virtualViewId)) return false
            invalidateVirtualView(
                virtualViewId, AccessibilityEvent.CONTENT_CHANGE_TYPE_STATE_DESCRIPTION,
            )
            sendEventForVirtualView(virtualViewId, AccessibilityEvent.TYPE_VIEW_CLICKED)
            return true
        }
    }
}
