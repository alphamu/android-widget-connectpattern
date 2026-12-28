package com.alimuzaffar.lib.widgets.connectpattern.core

import androidx.annotation.RestrictTo

/**
 * Which dots of the 3 by 3 grid are shown.
 *
 * Dots are numbered like this, and always from the left, also in right to left languages. So a
 * stored pattern means the same shape in every language.
 *
 * ```
 * 0 1 2
 * 3 4 5
 * 6 7 8
 * ```
 */
public enum class ConnectPatternDots(vararg numbers: Int) {
    /** 0 and 2. */
    TWO(0, 2),

    /** 0, 2 and 4. */
    THREE(0, 2, 4),

    /** 0, 2, 4, 6 and 8. */
    FIVE(0, 2, 4, 6, 8),

    NINE(0, 1, 2, 3, 4, 5, 6, 7, 8);

    @get:RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
    public val numbers: List<Int> = numbers.asList()
}
