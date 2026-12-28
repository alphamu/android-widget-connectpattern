package com.alimuzaffar.lib.widgets

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import com.alimuzaffar.lib.widgets.connectpattern.R
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Robolectric can not render on these versions, this checks that no newer API is called. It does not
 * support API 23, which is left to lint.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24, 25])
class ConnectPatternOldestAndroidTest {
    @Test
    fun `animates, and is connected by touch and by a screen reader`() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val calls = mutableListOf<String>()
        for (animation in 0..2) {
            val attributes = Robolectric.buildAttributeSet()
                .addAttribute(R.attr.connectPatternAnimationType, animation.toString()).build()
            val view = ConnectPatternView(activity, attributes)
            view.setOnConnectPatternListener(object : ConnectPatternView.OnConnectPatternListener {
                override fun onPatternEntered(result: ArrayList<Int>) {
                    calls += result.toString()
                }
                override fun onPatternAbandoned() = Unit
                override fun animateInStart() = Unit
                override fun animateInEnd() {
                    calls += "in"
                }
                override fun animateOutStart() = Unit
                override fun animateOutEnd() {
                    calls += "out"
                }
            })
            activity.setContentView(view, FrameLayout.LayoutParams(300, 300))
            view.animateIn()
            drawFrames(view)
            for ((action, x) in listOf(
                MotionEvent.ACTION_DOWN to 14f, MotionEvent.ACTION_MOVE to 280f,
                MotionEvent.ACTION_UP to 280f,
            )) {
                val now = SystemClock.uptimeMillis()
                view.dispatchTouchEvent(MotionEvent.obtain(now, now, action, x, 14f, 0))
            }
            drawFrames(view)
            val nodes = view.accessibilityNodeProvider
            nodes.createAccessibilityNodeInfo(4)
            for (dot in listOf(4, 5, 5)) {
                nodes.performAction(dot, AccessibilityNodeInfo.ACTION_CLICK, null)
            }
            drawFrames(view)
            view.animateOut()
            drawFrames(view)
        }
        assertEquals(List(3) { listOf("in", "[0, 1, 2]", "[4, 5]", "out") }.flatten(), calls)
    }

    private fun drawFrames(view: ConnectPatternView) {
        val canvas = Canvas(Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888))
        repeat(20) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(40))
            view.draw(canvas)
        }
    }
}
