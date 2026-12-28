package com.alimuzaffar.lib.widgets.compose

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.alimuzaffar.lib.widgets.connectpattern.core.ConnectPatternAnimation
import com.alimuzaffar.lib.widgets.connectpattern.core.ConnectPatternDots
import com.alimuzaffar.lib.widgets.connectpattern.core.ConnectPatternGrid
import com.alimuzaffar.lib.widgets.connectpattern.core.ConnectPatternMotion
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Creates the state of a [ConnectPattern].
 *
 * Whether the dots are visible is kept when the screen rotates. A pattern that is being entered is
 * not, as it may be a secret.
 *
 * @param initiallyVisible false to show the dots with [ConnectPatternState.animateIn]
 */
@Composable
public fun rememberConnectPatternState(
    dots: ConnectPatternDots = ConnectPatternDots.NINE,
    animation: ConnectPatternAnimation = ConnectPatternAnimation.MIDDLE,
    initiallyVisible: Boolean = true,
): ConnectPatternState = rememberSaveable(
    dots, animation,
    saver = Saver(
        save = { it.isVisible },
        restore = { ConnectPatternState(dots, animation, it) },
    ),
) { ConnectPatternState(dots, animation, initiallyVisible) }

/** Shows and hides the dots of a [ConnectPattern]. */
@Stable
public class ConnectPatternState(
    public val dots: ConnectPatternDots = ConnectPatternDots.NINE,
    public val animation: ConnectPatternAnimation = ConnectPatternAnimation.MIDDLE,
    initiallyVisible: Boolean = true,
) {
    /** Whether the dots are visible, or on their way in. */
    public var isVisible: Boolean by mutableStateOf(initiallyVisible)
        private set

    /** How the dots are moving, null while they are not. */
    internal var motion by mutableStateOf<ConnectPatternMotion?>(null)
        private set
    internal var progress by mutableFloatStateOf(0f)
        private set
    private val mutex = Mutex()

    /** The pattern so far, in the order it was entered. */
    internal val connected = mutableStateListOf<Int>()

    /** Where the finger is, unspecified while there is none. */
    internal var finger by mutableStateOf(Offset.Unspecified)
        private set

    /** True from when the finger lifts until the pattern is reported. */
    internal var isFinished by mutableStateOf(false)
        private set

    internal val isInteractive get() = isVisible && motion == null && !isFinished

    /**
     * Animates the dots in and returns when they are in their place. Waits for a running animation
     * to end first, and does nothing if the dots are visible already.
     */
    public suspend fun animateIn(): Unit = animateTo(visible = true)

    /** Animates the dots out, like [animateIn]. */
    public suspend fun animateOut(): Unit = animateTo(visible = false)

    private suspend fun animateTo(visible: Boolean) = mutex.withLock {
        if (isVisible == visible) return@withLock
        if (!isFinished) clear()
        val motion = ConnectPatternMotion(dots, animation, isExiting = !visible)
        progress = 0f
        this.motion = motion
        isVisible = visible
        try {
            animate(
                initialValue = 0f,
                targetValue = 1f,
                // Every dot has its own easing.
                animationSpec = tween(motion.durationMillis, easing = LinearEasing),
            ) { value, _ -> progress = value }
        } finally {
            this.motion = null
        }
    }

    internal fun start(dot: Int, position: Offset) {
        connected.clear()
        connected += dot
        finger = position
    }

    internal fun moveTo(grid: ConnectPatternGrid, position: Offset) {
        grid.connect(finger.x, finger.y, position.x, position.y, connected)
        finger = position
    }

    /** For screen readers: connects dots one by one, and finishes with the last one again. */
    internal fun click(dot: Int): Boolean {
        if (!isInteractive || finger != Offset.Unspecified) return false
        when (dot) {
            connected.lastOrNull() -> finish()
            in connected -> return false
            else -> connected += dot
        }
        return true
    }

    internal fun finish() {
        finger = Offset.Unspecified
        isFinished = true
    }

    internal fun clear() {
        finger = Offset.Unspecified
        isFinished = false
        connected.clear()
    }
}
