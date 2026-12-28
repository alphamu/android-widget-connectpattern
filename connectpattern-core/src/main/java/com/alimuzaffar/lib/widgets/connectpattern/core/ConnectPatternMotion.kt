package com.alimuzaffar.lib.widgets.connectpattern.core

import androidx.annotation.RestrictTo

/** The movement of all dots while they come in, or go out if [isExiting]. */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
public class ConnectPatternMotion(
    private val dots: ConnectPatternDots,
    public val animation: ConnectPatternAnimation,
    public val isExiting: Boolean,
) {
    public val durationMillis: Int =
        if (animation == ConnectPatternAnimation.NONE) {
            0
        } else {
            DOT_MILLIS + dots.numbers.indices.maxOf(::delayMillis)
        }

    /** Dots do not all start at the same time. */
    private fun delayMillis(index: Int): Int {
        val step = DOT_MILLIS / dots.numbers.size
        return when (animation) {
            ConnectPatternAnimation.NONE -> 0
            ConnectPatternAnimation.MIDDLE -> if (isExiting) step * index else 0
            ConnectPatternAnimation.BOTTOM -> step * (index % 3)
        }
    }

    /**
     * How far [dot] is from its place in the grid: 0 is in its place, 1 is where it comes from or
     * goes to. Negative when it overshoots its place.
     *
     * @param progress 0 to 1 through [durationMillis]
     */
    public fun displacement(dot: Int, progress: Float): Float {
        val elapsed = progress * durationMillis - delayMillis(dots.numbers.indexOf(dot))
        val t = (elapsed / DOT_MILLIS).coerceIn(0f, 1f)
        return when (animation) {
            ConnectPatternAnimation.NONE -> if (isExiting) 1f else 0f
            ConnectPatternAnimation.MIDDLE -> if (isExiting) decelerate(t) else 1 - overshoot(t)
            ConnectPatternAnimation.BOTTOM -> if (isExiting) t * t else 1 - decelerate(t)
        }
    }

    private fun decelerate(t: Float): Float = 1 - (1 - t) * (1 - t)

    /** Goes slightly past 1 before settling, same curve as Android's OvershootInterpolator. */
    private fun overshoot(t: Float): Float {
        val u = t - 1
        return u * u * (3 * u + 2) + 1
    }

    private companion object {
        const val DOT_MILLIS = 300
    }
}
