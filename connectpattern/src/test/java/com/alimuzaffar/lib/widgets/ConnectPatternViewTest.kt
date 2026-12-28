package com.alimuzaffar.lib.widgets

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK
import android.widget.FrameLayout
import android.widget.ScrollView
import com.alimuzaffar.lib.widgets.connectpattern.R
import java.io.File
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer

/** The view is 400 px square with a padding of 40: dots are at 68, 200 and 332. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28, 35], qualifiers = "xhdpi")
class ConnectPatternViewTest {
    private lateinit var controller: ActivityController<Activity>
    private lateinit var parent: FrameLayout
    private lateinit var view: ConnectPatternView
    private val calls = mutableListOf<String>()

    private val recorder = object : ConnectPatternView.OnConnectPatternListener {
        override fun onPatternEntered(result: ArrayList<Int>) {
            calls += result.toString()
        }
        override fun onPatternAbandoned() {
            calls += "abandoned"
        }
        override fun animateInStart() {
            calls += "in start"
        }
        override fun animateInEnd() {
            calls += "in end"
        }
        override fun animateOutStart() {
            calls += "out start"
        }
        override fun animateOutEnd() {
            calls += "out end"
        }
    }

    @Before
    fun setUp() {
        // Or an animation runs to its end as soon as it starts.
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        controller = Robolectric.buildActivity(Activity::class.java).setup()
        parent = FrameLayout(controller.get())
        controller.get().setContentView(parent)
        view = create()
        parent.addView(view)
        idle()
    }

    private fun create(number: Int = 9, animation: Int = 1, drawable: Boolean = false): ConnectPatternView {
        val attributes = Robolectric.buildAttributeSet()
            .addAttribute(R.attr.connectPatternNumber, number.toString())
            .addAttribute(R.attr.connectPatternAnimationType, animation.toString())
            .addAttribute(R.attr.connectPatternCircleColor, "#512DA8")
            .addAttribute(R.attr.connectPatternLineColor, "#8BC34A")
        if (drawable) {
            attributes.addAttribute(R.attr.connectPatternDrawable, "@android:drawable/star_big_on")
        }
        return ConnectPatternView(controller.get(), attributes.build()).apply {
            setPadding(40, 40, 40, 40)
            layoutParams = FrameLayout.LayoutParams(400, 400)
            setOnConnectPatternListener(recorder)
        }
    }

    private fun show(newView: ConnectPatternView) {
        parent.removeAllViews()
        view = newView
        parent.addView(view)
        idle()
    }

    /** Layout happens in a frame. */
    private fun idle() = advance(16)

    private fun advance(millis: Long) {
        var left = millis
        while (left > 0) {
            val step = minOf(left, 16) // Robolectric draws a single frame, however long it idles.
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(step))
            left -= step
        }
    }

    // region Pictures

    private fun picture(): Bitmap =
        Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888).also {
            val canvas = Canvas(it)
            canvas.drawColor(Color.WHITE)
            if (view.visibility == View.VISIBLE) view.draw(canvas)
        }

    private fun ink(bitmap: Bitmap): Int {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return pixels.count { it != Color.WHITE }
    }

    private fun save(name: String, frames: List<Bitmap>) {
        val strip = Bitmap.createBitmap(410 * frames.size, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(strip)
        frames.forEachIndexed { i, it -> canvas.drawBitmap(it, i * 410f, 0f, null) }
        File("build/frames").apply { mkdirs() }
            .resolve("$name-${android.os.Build.VERSION.SDK_INT}.png")
            .outputStream().use { strip.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun filmStrip(name: String, count: Int = 12, step: Long = 48): List<Bitmap> =
        List(count) { i -> if (i > 0) advance(step); picture() }.also { save(name, it) }

    // endregion

    // region Touches

    private var downTime = 0L

    private fun touch(action: Int, vararg points: Pair<Int, Int>): Boolean {
        if (action == MotionEvent.ACTION_DOWN) downTime = SystemClock.uptimeMillis()
        val event = event(action, points.toList())
        return view.dispatchTouchEvent(event).also { event.recycle() }
    }

    private fun event(action: Int, points: List<Pair<Int, Int>>): MotionEvent {
        val properties = Array(points.size) { i ->
            MotionEvent.PointerProperties().apply { id = i }
        }
        return MotionEvent.obtain(
            downTime, SystemClock.uptimeMillis(), action, points.size, properties,
            coordinates(points), 0, 0, 1f, 1f, 0, 0, 0, 0,
        )
    }

    private fun coordinates(points: List<Pair<Int, Int>>) = Array(points.size) { i ->
        MotionEvent.PointerCoords().apply {
            x = points[i].first.toFloat()
            y = points[i].second.toFloat()
        }
    }

    private fun swipe(vararg points: Pair<Int, Int>) {
        touch(MotionEvent.ACTION_DOWN, points.first())
        points.drop(1).forEach { touch(MotionEvent.ACTION_MOVE, it) }
        touch(MotionEvent.ACTION_UP, points.last())
    }

    // endregion

    @Test
    fun `every animation ends with the dots in place, or gone`() {
        for (number in listOf(2, 3, 5, 9)) {
            for (animation in 0..2) {
                show(create(number, animation))
                val still = picture()
                view.animateIn()
                val enter = filmStrip("in-$animation-$number")
                assertTrue(enter.last().sameAs(still))
                if (animation != 0) assertFalse(enter[1].sameAs(still))

                view.animateOut()
                val exit = filmStrip("out-$animation-$number", count = 15)
                assertEquals(0, ink(exit.last()))
                if (animation != 0) assertTrue(ink(exit[1]) > 0)
            }
        }
        assertEquals(12, calls.count { it == "in end" })
        assertEquals(12, calls.count { it == "out end" })
    }

    @Test
    fun `reports a pattern, then animates out with the lines gone`() {
        view.setOnConnectPatternListener(
            object : ConnectPatternView.OnConnectPatternListener by recorder {
                override fun onPatternEntered(result: ArrayList<Int>) {
                    recorder.onPatternEntered(result)
                    view.animateOut()
                }
            },
        )
        touch(MotionEvent.ACTION_DOWN, 68 to 68)
        touch(MotionEvent.ACTION_MOVE, 200 to 68)
        touch(MotionEvent.ACTION_MOVE, 200 to 200)
        touch(MotionEvent.ACTION_MOVE, 290 to 260)
        val dragging = picture()
        touch(MotionEvent.ACTION_UP, 290 to 260)
        val lifted = picture()
        advance(299)
        assertEquals(emptyList<String>(), calls)
        advance(100)
        val leaving = picture()
        save("pattern", listOf(dragging, lifted, leaving))
        assertTrue(ink(dragging) > ink(lifted))
        advance(600)
        assertEquals(listOf("[0, 1, 4]", "out start", "out end"), calls)
    }

    @Test
    fun `the result stays the caller's`() {
        var kept: ArrayList<Int>? = null
        view.setOnConnectPatternListener(
            object : ConnectPatternView.OnConnectPatternListener by recorder {
                override fun onPatternEntered(result: ArrayList<Int>) {
                    kept = result
                }
            },
        )
        swipe(68 to 68, 332 to 68)
        advance(300)
        swipe(68 to 332, 332 to 332)
        assertEquals(listOf(0, 1, 2), kept)
    }

    @Test
    fun `a fast swipe that is reported in one event connects all dots on the way`() {
        touch(MotionEvent.ACTION_DOWN, 68 to 68)
        val move = event(MotionEvent.ACTION_MOVE, listOf(332 to 80))
        move.addBatch(move.eventTime + 1, coordinates(listOf(332 to 332)), 0)
        move.addBatch(move.eventTime + 2, coordinates(listOf(200 to 200)), 0)
        assertEquals(2, move.historySize)
        view.dispatchTouchEvent(move)
        touch(MotionEvent.ACTION_UP, 200 to 200)
        advance(300)
        assertEquals(listOf("[0, 1, 2, 5, 8, 4]"), calls)
    }

    @Test
    fun `a single dot is not a pattern`() {
        swipe(68 to 68, 90 to 120)
        advance(300)
        assertEquals(listOf("abandoned"), calls)
    }

    @Test
    fun `a touch next to the dots is ignored`() {
        assertFalse(touch(MotionEvent.ACTION_DOWN, 130 to 130))
        view.invalidate()
        assertEquals(ink(picture()), ink(picture()))
        advance(500)
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun `a cancelled gesture is abandoned and leaves nothing behind`() {
        val still = picture()
        touch(MotionEvent.ACTION_DOWN, 68 to 68)
        touch(MotionEvent.ACTION_MOVE, 200 to 68)
        assertFalse(picture().sameAs(still))
        touch(MotionEvent.ACTION_CANCEL, 200 to 68)
        assertEquals(listOf("abandoned"), calls)
        assertTrue(picture().sameAs(still))
    }

    @Test
    fun `only the first finger draws`() {
        touch(MotionEvent.ACTION_DOWN, 68 to 68)
        val secondDown = MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        touch(secondDown, 68 to 68, 332 to 332)
        touch(MotionEvent.ACTION_MOVE, 200 to 68, 332 to 200)
        // The first finger lifts, the second goes on.
        touch(MotionEvent.ACTION_POINTER_UP, 200 to 68, 332 to 200)
        advance(300)
        assertEquals(listOf("[0, 1]"), calls)
    }

    @Test
    fun `a scrolling parent does not take over the gesture`() {
        parent.removeAllViews()
        val scroll = ScrollView(controller.get())
        val tall = FrameLayout(controller.get())
        scroll.addView(tall, ViewGroup.LayoutParams.MATCH_PARENT, 5000)
        tall.minimumHeight = 5000
        tall.addView(view)
        parent.addView(scroll)
        idle()
        assertTrue(scroll.canScrollVertically(1))

        downTime = SystemClock.uptimeMillis()
        for ((action, y) in listOf(
            MotionEvent.ACTION_DOWN to 332, MotionEvent.ACTION_MOVE to 250,
            MotionEvent.ACTION_MOVE to 100, MotionEvent.ACTION_MOVE to 68, MotionEvent.ACTION_UP to 68,
        )) {
            scroll.dispatchTouchEvent(event(action, listOf(68 to y)))
        }
        advance(300)
        assertEquals(0, scroll.scrollY)
        assertEquals(listOf("[6, 3, 0]"), calls)
    }

    @Test
    fun `disabling the view abandons the gesture, and the view does not enable itself`() {
        touch(MotionEvent.ACTION_DOWN, 68 to 68)
        touch(MotionEvent.ACTION_MOVE, 200 to 68)
        view.isEnabled = false
        assertFalse(touch(MotionEvent.ACTION_MOVE, 332 to 68))
        assertEquals(listOf("abandoned"), calls)

        view.isEnabled = true
        swipe(68 to 68, 200 to 68)
        view.isEnabled = false
        advance(300)
        assertEquals(listOf("abandoned", "[0, 1]"), calls)
        assertFalse(view.isEnabled)
    }

    @Test
    fun `animating in before the first layout shows no dots before they come in`() {
        parent.removeAllViews()
        view = create()
        view.visibility = View.GONE
        view.animateIn()
        assertEquals(View.INVISIBLE, view.visibility)
        parent.addView(view)
        assertEquals(emptyList<String>(), calls)
        idle()
        assertEquals(View.VISIBLE, view.visibility)
        assertEquals(listOf("in start"), calls)
        advance(400)
        assertEquals(listOf("in start", "in end"), calls)
    }

    @Test
    fun `no dots are visible while a delayed animation waits`() {
        view.animateIn(200)
        assertEquals(0, ink(picture()))
        advance(199)
        assertEquals(emptyList<String>(), calls)
        assertEquals(0, ink(picture()))
        advance(20)
        assertEquals(listOf("in start"), calls)
        assertTrue(ink(picture()) > 0)
    }

    @Test
    fun `touches and calls while animating are ignored`() {
        view.animateIn()
        view.animateOut()
        view.animateIn()
        assertFalse(touch(MotionEvent.ACTION_DOWN, 68 to 68))
        advance(1000)
        assertEquals(listOf("in start", "in end"), calls)
    }

    @Test
    fun `can be made visible again after animating out`() {
        val still = picture()
        view.animateOut()
        advance(1000)
        view.visibility = View.GONE
        view.visibility = View.VISIBLE
        assertTrue(picture().sameAs(still))
    }

    @Test
    fun `nothing is called after the view is gone from the window`() {
        val still = picture()
        swipe(68 to 68, 200 to 68)
        parent.removeView(view)
        advance(1000)
        assertEquals(emptyList<String>(), calls)

        parent.addView(view)
        idle()
        view.animateIn(100)
        parent.removeView(view)
        advance(1000)
        assertEquals(emptyList<String>(), calls)

        parent.addView(view)
        idle()
        assertTrue(picture().sameAs(still))
        view.animateIn()
        parent.removeView(view)
        advance(1000)
        assertEquals(listOf("in start"), calls)
        parent.addView(view)
        idle()
        assertTrue(picture().sameAs(still))
    }

    @Test
    fun `does not animate when animations are turned off`() {
        ValueAnimator::class.java.getMethod("setDurationScale", Float::class.java).invoke(null, 0f)
        view.animateOut()
        advance(32)
        assertEquals(listOf("out start", "out end"), calls)
    }

    @Test
    fun `resizing while animating ends in the new place`() {
        view.animateIn()
        advance(100)
        view.layoutParams = FrameLayout.LayoutParams(300, 300)
        idle()
        advance(1000)
        val resized = picture()
        view.layoutParams = FrameLayout.LayoutParams(400, 400)
        idle()
        assertFalse(resized.sameAs(picture()))
        view.layoutParams = FrameLayout.LayoutParams(300, 300)
        idle()
        assertTrue(resized.sameAs(picture()))
        assertEquals(listOf("in start", "in end"), calls)
    }

    @Test
    fun `dots keep their side in right to left languages`() {
        val still = picture()
        view.layoutDirection = View.LAYOUT_DIRECTION_RTL
        idle()
        assertTrue(picture().sameAs(still))
        swipe(68 to 68, 200 to 68)
        advance(300)
        assertEquals(listOf("[0, 1]"), calls)
    }

    @Test
    fun `draws a drawable instead of circles`() {
        show(create(number = 5, drawable = true))
        touch(MotionEvent.ACTION_DOWN, 68 to 68)
        touch(MotionEvent.ACTION_MOVE, 200 to 200)
        val dragging = picture()
        save("drawable", listOf(dragging))
        val pixel = dragging.getPixel(68, 68)
        assertTrue(pixel != Color.WHITE && pixel != Color.parseColor("#512DA8"))
    }

    // region Screen readers

    private fun click(dot: Int) = view.accessibilityNodeProvider.performAction(dot, ACTION_CLICK, null)

    private fun node(dot: Int): AccessibilityNodeInfo =
        view.accessibilityNodeProvider.createAccessibilityNodeInfo(dot)!!

    @Test
    fun `a screen reader connects dots one by one`() {
        val manager =
            controller.get().getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        shadowOf(manager).setEnabled(true)
        assertNotNull(view.accessibilityNodeProvider)
        assertFalse(view.isFocusable)
        assertEquals(9, node(View.NO_ID).childCount)
        assertEquals("Dot 5 of 9", node(4).contentDescription)
        val bounds = Rect().also { node(4).getBoundsInParent(it) }
        assertEquals(200, bounds.centerX())
        assertEquals("connect", clickLabel(4))

        assertTrue(click(4))
        assertTrue(click(8))
        assertEquals("finish the pattern", clickLabel(8))
        assertEquals(null, clickLabel(4))
        assertFalse(click(4))
        assertTrue(click(8))
        advance(300)
        assertEquals(listOf("[4, 8]"), calls)

        view.isEnabled = false
        assertFalse(click(4))
        assertFalse(node(4).isEnabled)
    }

    private fun clickLabel(dot: Int) =
        node(dot).actionList.firstOrNull { it.id == ACTION_CLICK }?.label

    // endregion
}
