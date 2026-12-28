package com.alimuzaffar.lib.widgets.connectpattern.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ConnectPatternGridTest {
    /** Dots at 10, 100 and 190, touched from 15 away. */
    private fun grid(dots: ConnectPatternDots = ConnectPatternDots.NINE) = ConnectPatternGrid(
        dots, left = 0f, top = 0f, right = 200f, bottom = 200f, height = 220f,
        dotRadius = 10f, touchRadius = 15f,
    )

    private fun swipe(
        fromX: Float, fromY: Float, toX: Float, toY: Float,
        dots: ConnectPatternDots = ConnectPatternDots.NINE,
        connected: List<Int> = emptyList(),
    ) = connected.toMutableList().also { grid(dots).connect(fromX, fromY, toX, toY, it) }

    @Test
    fun `dots are placed in rows, touching the edges`() {
        val grid = grid()
        assertEquals(listOf(10f, 100f, 190f, 10f), listOf(0, 1, 2, 3).map(grid::x))
        assertEquals(listOf(10f, 10f, 10f, 100f), listOf(0, 1, 2, 3).map(grid::y))
        assertEquals(190f, grid.x(8))
        assertEquals(190f, grid.y(8))
    }

    @Test
    fun `finds the dot at a position`() {
        assertEquals(4, grid().dotAt(108f, 108f))
        assertEquals(ConnectPatternGrid.NO_DOT, grid().dotAt(112f, 112f))
        assertEquals(ConnectPatternGrid.NO_DOT, grid(ConnectPatternDots.TWO).dotAt(100f, 100f))
    }

    @Test
    fun `one fast move connects all dots on the way, in the order it passes them`() {
        assertEquals(listOf(0, 1, 2), swipe(10f, 10f, 190f, 10f))
        assertEquals(listOf(2, 1, 0), swipe(190f, 10f, 10f, 10f))
        assertEquals(listOf(8, 4, 0), swipe(190f, 190f, 10f, 10f))
        assertEquals(listOf(0, 1), swipe(10f, 10f, 140f, 10f))
    }

    @Test
    fun `passing next to a dot does not connect it`() {
        assertEquals(listOf(0, 5), swipe(10f, 10f, 190f, 100f))
        assertEquals(emptyList<Int>(), swipe(55f, 0f, 55f, 200f))
    }

    @Test
    fun `a dot is only connected once, and only if it is shown`() {
        assertEquals(listOf(1, 0, 2), swipe(10f, 10f, 190f, 10f, connected = listOf(1)))
        assertEquals(listOf(0, 2), swipe(10f, 10f, 190f, 10f, ConnectPatternDots.FIVE))
    }

    @Test
    fun `a finger that does not move connects the dot it is on`() {
        assertEquals(listOf(0), swipe(10f, 10f, 10f, 10f))
        assertEquals(emptyList<Int>(), swipe(50f, 50f, 50f, 50f))
    }
}
