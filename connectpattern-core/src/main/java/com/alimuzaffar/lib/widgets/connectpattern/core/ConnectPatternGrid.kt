package com.alimuzaffar.lib.widgets.connectpattern.core

import androidx.annotation.RestrictTo
import kotlin.math.sqrt

/** How long a finished pattern stays visible before it is reported, in milliseconds. */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
public const val CONNECT_PATTERN_HOLD_MILLIS: Long = 300

/**
 * Where the dots are, and which of them a finger touches.
 *
 * @param left the edges that the outer dots touch, as are [top], [right] and [bottom]
 * @param height of the whole widget, below which dots are not visible
 * @param touchRadius how close to the centre of a dot a finger connects it
 */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
public class ConnectPatternGrid(
    private val dots: ConnectPatternDots,
    private val left: Float,
    private val top: Float,
    private val right: Float,
    private val bottom: Float,
    private val height: Float,
    private val dotRadius: Float,
    public val touchRadius: Float,
) {
    public fun x(dot: Int): Float =
        left + dotRadius + dot % 3 * (right - left - 2 * dotRadius) / 2

    public fun y(dot: Int): Float =
        top + dotRadius + dot / 3 * (bottom - top - 2 * dotRadius) / 2

    /** The same while the dots are moving. */
    public fun x(dot: Int, motion: ConnectPatternMotion?, progress: Float): Float {
        val x = x(dot)
        if (motion?.animation != ConnectPatternAnimation.MIDDLE) return x
        return x + (x(MIDDLE_DOT) - x) * motion.displacement(dot, progress)
    }

    public fun y(dot: Int, motion: ConnectPatternMotion?, progress: Float): Float {
        val y = y(dot)
        if (motion == null) return y
        val away = if (motion.animation == ConnectPatternAnimation.MIDDLE) {
            y(MIDDLE_DOT)
        } else {
            height + dotRadius
        }
        return y + (away - y) * motion.displacement(dot, progress)
    }

    /** The dot at this position, or [NO_DOT]. */
    public fun dotAt(x: Float, y: Float): Int =
        dots.numbers.firstOrNull { entry(it, x, y, x, y) == 0f } ?: NO_DOT

    /**
     * Adds the dots that a finger touches on its way between two positions to [connected], in the
     * order it gets to them. A fast finger may only be reported on either side of a dot.
     */
    public fun connect(
        fromX: Float,
        fromY: Float,
        toX: Float,
        toY: Float,
        connected: MutableList<Int>,
    ) {
        while (true) {
            var next = NO_DOT
            var nextEntry = Float.MAX_VALUE
            for (dot in dots.numbers) {
                if (dot in connected) continue
                val entry = entry(dot, fromX, fromY, toX, toY)
                if (entry < nextEntry) {
                    next = dot
                    nextEntry = entry
                }
            }
            if (next == NO_DOT) return
            connected += next
        }
    }

    /**
     * How far along the line from 0 to 1 it gets within [touchRadius] of [dot], or
     * [Float.MAX_VALUE] if it does not.
     */
    private fun entry(dot: Int, fromX: Float, fromY: Float, toX: Float, toY: Float): Float {
        val startX = fromX - x(dot)
        val startY = fromY - y(dot)
        val dx = toX - fromX
        val dy = toY - fromY
        // Solves |start + t * d| = touchRadius for t.
        val c = startX * startX + startY * startY - touchRadius * touchRadius
        if (c <= 0) return 0f
        val a = dx * dx + dy * dy
        val b = startX * dx + startY * dy
        val discriminant = b * b - a * c
        if (a == 0f || b >= 0 || discriminant < 0) return Float.MAX_VALUE
        val t = (-b - sqrt(discriminant)) / a
        return if (t <= 1) t else Float.MAX_VALUE
    }

    public companion object {
        public const val NO_DOT: Int = -1
        private const val MIDDLE_DOT = 4
    }
}
