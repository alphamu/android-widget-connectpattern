package com.alimuzaffar.lib.widgets.compose

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.alimuzaffar.lib.widgets.connectpattern.core.ConnectPatternAnimation
import com.alimuzaffar.lib.widgets.connectpattern.core.ConnectPatternDots
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The pattern is 320 px square, within a padding of 40: dots are at 28, 160 and 292. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28, 35], qualifiers = "xhdpi")
class ConnectPatternTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val calls = mutableListOf<String>()
    private lateinit var scope: CoroutineScope
    private var enabled by mutableStateOf(true)
    private var state by mutableStateOf(ConnectPatternState())

    private fun setContent(
        direction: LayoutDirection = LayoutDirection.Ltr,
        scroll: ScrollState = ScrollState(0),
    ) {
        rule.setContent {
            scope = rememberCoroutineScope()
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                Column(Modifier.background(Color.White).verticalScroll(scroll)) {
                    Box(Modifier.testTag("box")) {
                        ConnectPattern(
                            onPatternEntered = { calls += it.toString() },
                            modifier = Modifier.padding(20.dp).size(160.dp).testTag("pattern"),
                            state = state,
                            enabled = enabled,
                            onPatternAbandoned = { calls += "abandoned" },
                            dotColor = Color(0xFF512DA8),
                            lineColor = Color(0xFF8BC34A),
                        )
                    }
                    Box(Modifier.height(5000.dp))
                }
            }
        }
        rule.waitForIdle()
    }

    private fun picture(): Bitmap {
        val bounds = rule.onNodeWithTag("box").fetchSemanticsNode().boundsInWindow
        return rule.runOnUiThread {
            Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888).also {
                val canvas = Canvas(it)
                canvas.translate(-bounds.left, -bounds.top)
                rule.activity.window.decorView.draw(canvas)
            }
        }
    }

    private fun ink(bitmap: Bitmap): Int {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return pixels.count { it != android.graphics.Color.WHITE }
    }

    private fun save(name: String, frames: List<Bitmap>) {
        val strip = Bitmap.createBitmap(410 * frames.size, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(strip)
        frames.forEachIndexed { i, it -> canvas.drawBitmap(it, i * 410f, 0f, null) }
        File("build/frames").apply { mkdirs() }
            .resolve("$name-${android.os.Build.VERSION.SDK_INT}.png")
            .outputStream().use { strip.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun filmStrip(name: String, count: Int, change: suspend () -> Unit): List<Bitmap> {
        picture()
        rule.mainClock.autoAdvance = false
        scope.launch { change() }
        val frames = List(count) { rule.mainClock.advanceTimeBy(48); picture() }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        save(name, frames)
        return frames
    }

    private fun touch(block: TouchInjectionScope.() -> Unit) =
        rule.onNodeWithTag("pattern").performTouchInput(block)

    private fun TouchInjectionScope.swipe(start: Offset, vararg points: Pair<Float, Float>) {
        down(start)
        points.forEach { (x, y) -> moveTo(Offset(x, y)) }
        up()
    }

    /** Waiting for idle does not include delays. */
    private fun waitForReport() {
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(400)
        rule.waitForIdle()
    }

    @Test
    fun `every animation ends with the dots in place, or gone`() {
        setContent()
        for (dots in ConnectPatternDots.entries) {
            for (animation in ConnectPatternAnimation.entries) {
                state = ConnectPatternState(dots, animation)
                rule.waitForIdle()
                val still = picture()
                val exit = filmStrip("out-$animation-$dots", 15) { state.animateOut() }
                assertEquals(0, ink(exit.last()))
                assertFalse(state.isVisible)
                val enter = filmStrip("in-$animation-$dots", 11) { state.animateIn() }
                assertTrue(enter.last().sameAs(still))
                assertTrue(state.isVisible)
                if (animation != ConnectPatternAnimation.NONE) {
                    assertTrue(ink(exit[1]) > 0)
                    assertFalse(enter[1].sameAs(still))
                }
            }
        }
    }

    @Test
    fun `animations wait for each other`() {
        setContent()
        val still = picture()
        scope.launch { state.animateOut() }
        scope.launch { state.animateIn() }
        rule.waitForIdle()
        assertTrue(state.isVisible)
        assertTrue(picture().sameAs(still))
    }

    @Test
    fun `reports a pattern shortly after the finger lifts`() {
        setContent()
        val still = picture()
        rule.mainClock.autoAdvance = false
        touch {
            down(Offset(28f, 28f))
            moveTo(Offset(160f, 28f))
            moveTo(Offset(160f, 160f))
            moveTo(Offset(250f, 220f))
        }
        rule.mainClock.advanceTimeByFrame()
        val dragging = picture()
        touch { up() }
        rule.mainClock.advanceTimeBy(100)
        val lifted = picture()
        save("pattern", listOf(dragging, lifted))
        assertTrue(ink(dragging) > ink(lifted))
        assertTrue(ink(lifted) > ink(still))
        assertEquals(emptyList<String>(), calls)
        rule.mainClock.advanceTimeBy(400)
        assertEquals(listOf("[0, 1, 4]"), calls)
        assertTrue(picture().sameAs(still))
    }

    /** With a real event, as moveWithHistory of the test API ignores where the node is. */
    @Test
    fun `a fast swipe that is reported in one event connects all dots on the way`() {
        setContent()
        val origin = rule.onNodeWithTag("pattern").fetchSemanticsNode().boundsInWindow.topLeft
        rule.runOnUiThread {
            val time = SystemClock.uptimeMillis()
            fun event(action: Int, x: Float, y: Float) =
                MotionEvent.obtain(time, time, action, origin.x + x, origin.y + y, 0)
            val move = event(MotionEvent.ACTION_MOVE, 292f, 28f)
            move.addBatch(time + 1, origin.x + 292, origin.y + 292, 1f, 1f, 0)
            move.addBatch(time + 2, origin.x + 160, origin.y + 292, 1f, 1f, 0)
            for (event in listOf(
                event(MotionEvent.ACTION_DOWN, 28f, 28f), move,
                event(MotionEvent.ACTION_UP, 160f, 292f),
            )) {
                rule.activity.window.decorView.dispatchTouchEvent(event)
            }
        }
        waitForReport()
        assertEquals(listOf("[0, 1, 2, 5, 8, 7]"), calls)
    }

    @Test
    fun `a single dot is not a pattern, and other touches are ignored`() {
        setContent()
        touch { swipe(Offset(90f, 90f), 28f to 28f, 160f to 28f) }
        waitForReport()
        assertEquals(emptyList<String>(), calls)
        touch { swipe(Offset(28f, 28f), 60f to 90f) }
        waitForReport()
        assertEquals(listOf("abandoned"), calls)
    }

    @Test
    fun `a cancelled gesture is abandoned and leaves nothing behind`() {
        setContent()
        val still = picture()
        touch {
            down(Offset(28f, 28f))
            moveTo(Offset(160f, 28f))
            cancel()
        }
        waitForReport()
        assertEquals(listOf("abandoned"), calls)
        assertTrue(picture().sameAs(still))
    }

    @Test
    fun `only the first finger draws`() {
        setContent()
        touch {
            down(0, Offset(28f, 28f))
            down(1, Offset(292f, 292f))
            moveTo(1, Offset(292f, 160f))
            moveTo(0, Offset(160f, 28f))
            up(0)
            moveTo(1, Offset(160f, 160f))
            up(1)
        }
        waitForReport()
        assertEquals(listOf("[0, 1]"), calls)
    }

    @Test
    fun `a scrolling parent does not take over the gesture, unless it starts next to the dots`() {
        val scroll = ScrollState(0)
        setContent(scroll = scroll)
        touch { swipe(Offset(28f, 292f), 28f to 200f, 28f to 100f, 28f to 28f) }
        waitForReport()
        assertEquals(0, scroll.value)
        assertEquals(listOf("[6, 3, 0]"), calls)
        touch { swipe(Offset(90f, 292f), 90f to 200f, 90f to 100f) }
        rule.waitForIdle()
        assertTrue(scroll.value > 0)
    }

    @Test
    fun `disabling it abandons the gesture`() {
        setContent()
        touch {
            down(Offset(28f, 28f))
            moveTo(Offset(160f, 28f))
        }
        enabled = false
        rule.waitForIdle()
        touch {
            moveTo(Offset(292f, 28f))
            up()
        }
        waitForReport()
        assertEquals(listOf("abandoned"), calls)
        touch { swipe(Offset(28f, 28f), 160f to 28f) }
        waitForReport()
        assertEquals(listOf("abandoned"), calls)
    }

    @Test
    fun `dots keep their side in right to left languages`() {
        setContent(LayoutDirection.Rtl)
        touch { swipe(Offset(28f, 28f), 160f to 28f) }
        waitForReport()
        assertEquals(listOf("[0, 1]"), calls)
        val first = rule.onNodeWithContentDescription("Dot 1 of 9").fetchSemanticsNode()
        val pattern = rule.onNodeWithTag("pattern").fetchSemanticsNode()
        assertEquals(28f, first.boundsInRoot.center.x - pattern.boundsInRoot.left, 1f)
    }

    @Test
    fun `a screen reader connects dots one by one`() {
        setContent()
        fun dot(number: Int) = rule.onNodeWithContentDescription("Dot $number of 9")
        dot(5).assert(clickLabel("connect")).performSemanticsAction(SemanticsActions.OnClick)
        dot(9).performSemanticsAction(SemanticsActions.OnClick)
        dot(5).assertHasNoClickAction().assert(hasStateDescription("Connected"))
        dot(9).assert(clickLabel("finish the pattern"))
            .performSemanticsAction(SemanticsActions.OnClick)
        waitForReport()
        assertEquals(listOf("[4, 8]"), calls)

        enabled = false
        rule.waitForIdle()
        dot(5).assertIsNotEnabled()
        scope.launch { state.animateOut() }
        rule.waitForIdle()
        rule.onAllNodesWithContentDescription("Dot", substring = true).assertCountEquals(0)
    }

    private fun clickLabel(label: String) = SemanticsMatcher("click label is $label") {
        it.config.getOrNull(SemanticsActions.OnClick)?.label == label
    }

    @Test
    fun `restores whether the dots are visible, but no pattern`() {
        val tester = StateRestorationTester(rule)
        lateinit var restored: ConnectPatternState
        tester.setContent {
            scope = rememberCoroutineScope()
            restored = rememberConnectPatternState(ConnectPatternDots.FIVE)
            ConnectPattern({}, Modifier.size(160.dp), restored)
        }
        rule.runOnIdle { restored.start(0, Offset(28f, 28f)) }
        tester.emulateSavedInstanceStateRestore()
        rule.runOnIdle { assertEquals(emptyList<Int>(), restored.connected.toList()) }
        scope.launch { restored.animateOut() }
        rule.waitForIdle()
        val before = restored
        tester.emulateSavedInstanceStateRestore()
        rule.runOnIdle {
            assertTrue(before !== restored)
            assertFalse(restored.isVisible)
            assertEquals(ConnectPatternDots.FIVE, restored.dots)
        }
    }
}
