package com.alimuzaffar.lib.widgets.connectpattern.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectPatternMotionTest {
    private val animated = listOf(ConnectPatternAnimation.MIDDLE, ConnectPatternAnimation.BOTTOM)

    @Test
    fun `dots come in from away and go back there`() {
        for (dots in ConnectPatternDots.entries) {
            for (animation in animated) {
                val enter = ConnectPatternMotion(dots, animation, isExiting = false)
                val exit = ConnectPatternMotion(dots, animation, isExiting = true)
                for (dot in dots.numbers) {
                    val name = "$dots $animation $dot"
                    assertEquals(name, 1f, enter.displacement(dot, 0f), 0.001f)
                    assertEquals(name, 0f, enter.displacement(dot, 1f), 0.001f)
                    assertEquals(name, 0f, exit.displacement(dot, 0f), 0.001f)
                    assertEquals(name, 1f, exit.displacement(dot, 1f), 0.001f)
                }
            }
        }
    }

    @Test
    fun `dots overshoot only when they come in from the middle`() {
        fun lowest(animation: ConnectPatternAnimation) = (0..100).minOf {
            ConnectPatternMotion(ConnectPatternDots.NINE, animation, isExiting = false)
                .displacement(0, it / 100f)
        }
        assertTrue(lowest(ConnectPatternAnimation.MIDDLE) < -0.1f)
        assertEquals(0f, lowest(ConnectPatternAnimation.BOTTOM), 0.001f)
    }

    @Test
    fun `dots leave one after the other`() {
        val exit = ConnectPatternMotion(
            ConnectPatternDots.NINE, ConnectPatternAnimation.MIDDLE, isExiting = true,
        )
        assertEquals(300 + 8 * 33, exit.durationMillis)
        val halfway = (0..8).map { exit.displacement(it, 0.5f) }
        assertEquals(halfway.sortedDescending(), halfway)
        assertTrue(halfway.first() > halfway.last())
    }

    @Test
    fun `without animation dots are there or gone at once`() {
        val none = ConnectPatternAnimation.NONE
        val enter = ConnectPatternMotion(ConnectPatternDots.TWO, none, isExiting = false)
        assertEquals(0, enter.durationMillis)
        assertEquals(0f, enter.displacement(0, 0f))
        val exit = ConnectPatternMotion(ConnectPatternDots.TWO, none, isExiting = true)
        assertEquals(1f, exit.displacement(0, 0f))
    }
}
