package com.alimuzaffar.lib.widgets.compose

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.alimuzaffar.lib.widgets.connectpattern.core.CONNECT_PATTERN_HOLD_MILLIS
import com.alimuzaffar.lib.widgets.connectpattern.core.ConnectPatternAnimation
import com.alimuzaffar.lib.widgets.connectpattern.core.ConnectPatternDots
import com.alimuzaffar.lib.widgets.connectpattern.core.ConnectPatternGrid
import com.alimuzaffar.lib.widgets.connectpattern.core.R
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * Dots that the user connects by dragging a finger over them, like the pattern of a lock screen.
 *
 * It needs a size, for example from `Modifier.size`. The outer dots touch its edges, so leave some
 * space around it with `Modifier.padding`.
 *
 * @param onPatternEntered called shortly after the finger lifts, with at least two dots in the
 * order they were connected. See [ConnectPatternDots] for their numbers.
 * @param state which dots there are, and how to show and hide them
 * @param enabled whether the user can enter a pattern
 * @param onPatternAbandoned called instead of [onPatternEntered] if there is only one dot, or
 * something interrupted the gesture
 * @param dotPainter drawn instead of circles, twice [dotRadius] wide and high
 */
@Composable
public fun ConnectPattern(
    onPatternEntered: (List<Int>) -> Unit,
    modifier: Modifier = Modifier,
    state: ConnectPatternState = rememberConnectPatternState(),
    enabled: Boolean = true,
    onPatternAbandoned: () -> Unit = {},
    dotColor: Color = Color.Black,
    dotRadius: Dp = 14.dp,
    dotPainter: Painter? = null,
    lineColor: Color = Color.LightGray,
    lineWidth: Dp = 7.dp,
) {
    val currentOnEntered by rememberUpdatedState(onPatternEntered)
    val currentOnAbandoned by rememberUpdatedState(onPatternAbandoned)
    val currentEnabled by rememberUpdatedState(enabled)
    val look = ConnectPatternLook(dotColor, dotRadius, dotPainter, lineColor, lineWidth)

    if (state.isFinished) {
        LaunchedEffect(state) {
            delay(CONNECT_PATTERN_HOLD_MILLIS)
            val result = state.connected.toList()
            state.clear()
            if (result.size > 1) currentOnEntered(result) else currentOnAbandoned()
        }
    }
    DisposableEffect(state) {
        onDispose { state.clear() }
    }

    Layout(
        content = {
            if (state.isVisible && state.motion == null) {
                for (dot in state.dots.numbers) DotSemantics(dot, state, enabled)
            }
        },
        modifier = modifier
            .drawWithCache { drawPattern(state, look) }
            .pointerInput(state, dotRadius, lineWidth) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val grid = look.grid(this, state.dots, size.width, size.height)
                    val dot = grid.dotAt(down.position.x, down.position.y)
                    if (dot == ConnectPatternGrid.NO_DOT || !currentEnabled || !state.isInteractive) {
                        return@awaitEachGesture
                    }
                    down.consume()
                    state.start(dot, down.position)
                    if (followFinger(down.id, state, grid) { currentEnabled }) {
                        state.finish()
                    } else {
                        state.clear()
                        currentOnAbandoned()
                    }
                }
            },
    ) { measurables, constraints ->
        val width = constraints.minWidth
        val height = constraints.minHeight
        val grid = look.grid(this, state.dots, width, height)
        val touchSize = (2 * grid.touchRadius).roundToInt()
        val placeables = measurables.map { it.measure(Constraints.fixed(touchSize, touchSize)) }
        layout(width, height) {
            placeables.forEachIndexed { i, placeable ->
                val dot = state.dots.numbers[i]
                placeable.place(
                    (grid.x(dot) - grid.touchRadius).roundToInt(),
                    (grid.y(dot) - grid.touchRadius).roundToInt(),
                )
            }
        }
    }
}

private data class ConnectPatternLook(
    val dotColor: Color,
    val dotRadius: Dp,
    val dotPainter: Painter?,
    val lineColor: Color,
    val lineWidth: Dp,
) {
    fun grid(density: Density, dots: ConnectPatternDots, width: Int, height: Int) = with(density) {
        ConnectPatternGrid(
            dots = dots,
            left = 0f,
            top = 0f,
            right = width.toFloat(),
            bottom = height.toFloat(),
            height = height.toFloat(),
            dotRadius = dotRadius.toPx(),
            touchRadius = (dotRadius + maxOf(lineWidth, 4.dp)).toPx(),
        )
    }
}

/** Returns true when the finger lifts, false if something else took over the gesture. */
private suspend fun AwaitPointerEventScope.followFinger(
    id: PointerId,
    state: ConnectPatternState,
    grid: ConnectPatternGrid,
    isEnabled: () -> Boolean,
): Boolean {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == id }
        if (change == null || change.isConsumed || !isEnabled() || !state.isInteractive) return false
        change.historical.forEach { state.moveTo(grid, it.position) }
        state.moveTo(grid, change.position)
        change.consume() // Or a scrolling parent takes over.
        if (!change.pressed) return true
    }
}

/** Presents a dot as a button to screen readers. */
@Composable
private fun DotSemantics(dot: Int, state: ConnectPatternState, enabled: Boolean) {
    val numbers = state.dots.numbers
    val description =
        stringResource(R.string.connect_pattern_dot, numbers.indexOf(dot) + 1, numbers.size)
    val connected = stringResource(R.string.connect_pattern_connected)
    val isConnected = dot in state.connected
    val isLast = dot == state.connected.lastOrNull()
    val clickLabel = stringResource(
        if (isLast) R.string.connect_pattern_finish else R.string.connect_pattern_connect,
    )
    Box(
        Modifier.semantics {
            role = Role.Button
            contentDescription = description
            if (isConnected) stateDescription = connected
            if (!enabled) {
                disabled()
            } else if (isLast || !isConnected) {
                onClick(clickLabel) { state.click(dot) }
            }
        },
    )
}

private fun CacheDrawScope.drawPattern(
    state: ConnectPatternState,
    look: ConnectPatternLook,
): DrawResult {
    val grid =
        look.grid(this, state.dots, size.width.roundToInt(), size.height.roundToInt())
    return onDrawBehind {
        val motion = state.motion
        if (motion == null && !state.isVisible) return@onDrawBehind
        if (motion?.animation == ConnectPatternAnimation.BOTTOM) {
            // Dots come from behind the bottom edge. The other sides are left open.
            clipRect(
                left = Float.NEGATIVE_INFINITY,
                top = Float.NEGATIVE_INFINITY,
                right = Float.POSITIVE_INFINITY,
            ) { drawPattern(state, look, grid) }
        } else {
            drawPattern(state, look, grid)
        }
    }
}

private fun DrawScope.drawPattern(
    state: ConnectPatternState,
    look: ConnectPatternLook,
    grid: ConnectPatternGrid,
) {
    val lineWidth = look.lineWidth.toPx()
    var end = Offset.Unspecified
    for (dot in state.connected) {
        val next = grid.offset(dot, state)
        if (end.isSpecified) drawLine(look.lineColor, end, next, lineWidth)
        end = next
    }
    if (end.isSpecified && state.finger.isSpecified) {
        drawLine(look.lineColor, end, state.finger, lineWidth)
    }

    val radius = look.dotRadius.toPx()
    for (dot in state.dots.numbers) {
        val center = grid.offset(dot, state)
        if (look.dotPainter == null) {
            drawCircle(look.dotColor, radius, center)
        } else {
            translate(center.x - radius, center.y - radius) {
                with(look.dotPainter) { draw(Size(2 * radius, 2 * radius)) }
            }
        }
    }
}

private fun ConnectPatternGrid.offset(dot: Int, state: ConnectPatternState) =
    Offset(x(dot, state.motion, state.progress), y(dot, state.motion, state.progress))
