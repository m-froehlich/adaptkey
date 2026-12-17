// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

import android.app.Activity
import android.graphics.Rect
import android.os.Looper
import android.view.InputDevice
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.View
import android.widget.TextView
import de.froehlichmedia.adaptkey.diagnostics.DiagnosticLog
import de.froehlichmedia.adaptkey.suggestion.SuggestionController.DisplayItem
import de.froehlichmedia.adaptkey.suggestion.SuggestionController.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * D-655: the bar's smear deadzone and the tap rescue. The device under test resolves the 44 dp
 * floor against Robolectric's density (1.0), so the floor measures 44 px and the system touch slop
 * 8 px - the pins use travels clearly on either side, in the exact window where the old behaviour
 * silently killed the chip tap (between slop and the claims' arm thresholds). Every test drives the
 * full dispatch chain (bar.dispatchTouchEvent) against a REALLY laid-out bar, so interception,
 * chip click and the release-time rescue race exactly like on device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SuggestionBarTapRescueRoboTest {
    
    private val context = RuntimeEnvironment.getApplication()
    
    private val accepted = ArrayList<DisplayItem>()
    private val blacklisted = ArrayList<String>()
    private var swipeDowns = 0
    private var rejects = 0
    
    private fun newBar(vararg items: DisplayItem): SuggestionBarView {
        accepted.clear()
        blacklisted.clear()
        swipeDowns = 0
        rejects = 0
        val bar = SuggestionBarView(context)
        bar.onItemClick = SuggestionBarView.OnItemClickListener { accepted.add(it) }
        bar.onBlacklist = SuggestionBarView.OnBlacklistListener { blacklisted.add(it) }
        bar.onSwipeDown = SuggestionBarView.OnSwipeDownListener { swipeDowns++ }
        bar.onBlacklistConfirmRejected = SuggestionBarView.OnBlacklistConfirmRejectedListener { rejects++ }
        bar.setItems(items.toList())
        layOut(bar)
        return bar
    }
    
    private fun chips(bar: SuggestionBarView): List<TextView> {
        val container = bar.getChildAt(0) as ViewGroup
        return (0 until container.childCount).map { container.getChildAt(it) as TextView }
    }
    
    private fun item(word: String, kind: Kind = Kind.NORMAL) = DisplayItem(word, kind, word)
    
    /** A bar with two natural-width chips (chip 0 at the far left, chip 1 right after it). */
    private fun twoChipBar(vararg items: DisplayItem): SuggestionBarView = newBar(*items)
    
    /** Attached to a window so the posted click (and the posted rescue decision) actually run. */
    private fun layOut(bar: SuggestionBarView) {
        if (!bar.isAttachedToWindow) {
            Robolectric.buildActivity(Activity::class.java).setup().get()
                .setContentView(bar, ViewGroup.LayoutParams(1080, ViewGroup.LayoutParams.WRAP_CONTENT))
            shadowOf(Looper.getMainLooper()).idle()
        }
        bar.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(150, View.MeasureSpec.EXACTLY)
        )
        bar.layout(0, 0, bar.measuredWidth, bar.measuredHeight)
    }
    
    /** The chip's rect in the bar's own coordinates, from the real layout pass. */
    private fun chipRect(bar: SuggestionBarView, index: Int): Rect {
        val chip = chips(bar)[index]
        val rect = Rect(0, 0, chip.width, chip.height)
        bar.offsetDescendantRectToMyCoords(chip, rect)
        return rect
    }
    
    private var eventTime = 0L
    
    private fun touch(action: Int, x: Float, y: Float): MotionEvent {
        eventTime += 16
        return MotionEvent.obtain(0, eventTime, action, x, y, 0)
    }
    
    private fun multi(action: Int, vararg points: Pair<Float, Float>): MotionEvent {
        eventTime += 16
        val props = Array(points.size) { index ->
            MotionEvent.PointerProperties().apply {
                id = index
                toolType = MotionEvent.TOOL_TYPE_FINGER
            }
        }
        val coords = Array(points.size) { index ->
            MotionEvent.PointerCoords().apply {
                x = points[index].first
                y = points[index].second
                pressure = 1f
                size = 1f
            }
        }
        return MotionEvent.obtain(
            0, eventTime, action, points.size, props, coords,
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0
        )
    }
    
    private fun pointerUp(index: Int, vararg points: Pair<Float, Float>): MotionEvent =
        multi(MotionEvent.ACTION_POINTER_UP or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), *points)
    
    /**
     * D-655: the rescue decision (and a surviving chip's own click) are POSTED runnables, not
     * synchronous code - every test must drain the main looper after its final UP before asserting.
     */
    private fun settle() {
        shadowOf(Looper.getMainLooper()).idle()
    }
    
    @Test
    fun `the field log carries barDown and the rescued barTap verdict (D-631-style lines)`() {
        DiagnosticLog.enabled = true
        DiagnosticLog.clear()
        try {
            val bar = twoChipBar(item("a"), item("b"))
            val rect = chipRect(bar, 0)
            bar.dispatchTouchEvent(touch(MotionEvent.ACTION_DOWN, rect.right - 15f, rect.exactCenterY()))
            bar.dispatchTouchEvent(touch(MotionEvent.ACTION_MOVE, rect.right + 25f, rect.exactCenterY()))
            bar.dispatchTouchEvent(touch(MotionEvent.ACTION_UP, rect.right + 25f, rect.exactCenterY()))
            settle()
            val lines = DiagnosticLog.snapshot().map { it.message }
            assertTrue(lines.any { it.startsWith("[AdaptKeyTouch] barDown: item=a") })
            assertTrue(lines.any { it.startsWith("[AdaptKeyTouch] barTap: item=a") && it.contains("verdict=rescued") })
        } finally {
            DiagnosticLog.enabled = false
        }
    }
    
    @Test
    fun `a sub-floor smear out of the chip bounds rescues the acceptance exactly once`() {
        // DOWN just inside chip 0's right edge, drift 40 px diagonally (below the 44 px floor, well
        // past the 8 px slop): the chip's own press is bounds-cancelled, the release is rescued into
        // the tap.
        val bar = twoChipBar(item("a"), item("b"))
        val rect = chipRect(bar, 0)
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_DOWN, rect.right - 15f, rect.exactCenterY()))
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_MOVE, rect.right + 25f, rect.exactCenterY() + 40f))
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_UP, rect.right + 25f, rect.exactCenterY() + 40f))
        settle()
        assertEquals(listOf("a"), accepted.map { it.word })
        assertTrue(blacklisted.isEmpty())
    }
    
    @Test
    fun `a sub-floor horizontal smear accepts and does not scroll the strip`() {
        val bar = twoChipBar(item("a"), item("b"))
        val rect = chipRect(bar, 0)
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_DOWN, rect.right - 15f, rect.exactCenterY()))
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_MOVE, rect.right + 25f, rect.exactCenterY()))
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_UP, rect.right + 25f, rect.exactCenterY()))
        settle()
        assertEquals(listOf("a"), accepted.map { it.word })
        assertEquals(0, bar.scrollX)
    }
    
    @Test
    fun `a plain tap accepts exactly once - click and rescue never double-fire`() {
        val bar = twoChipBar(item("a"), item("b"))
        val rect = chipRect(bar, 0)
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_DOWN, rect.exactCenterX(), rect.exactCenterY()))
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_UP, rect.exactCenterX(), rect.exactCenterY()))
        settle()
        assertEquals(listOf("a"), accepted.map { it.word })
    }
    
    @Test
    fun `an over-floor horizontal flick does not accept - the scroll owns the gesture`() {
        val bar = twoChipBar(item("a"), item("b"))
        val rect = chipRect(bar, 0)
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_DOWN, rect.exactCenterX(), rect.exactCenterY()))
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_MOVE, rect.exactCenterX() + 120f, rect.exactCenterY()))
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_UP, rect.exactCenterX() + 120f, rect.exactCenterY()))
        settle()
        assertTrue(accepted.isEmpty())
    }
    
    @Test
    fun `the trash drag still blacklists and does not accept`() {
        val bar = twoChipBar(item("a"), item("b"))
        val rect = chipRect(bar, 0)
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_DOWN, rect.exactCenterX(), rect.exactCenterY()))
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_MOVE, rect.exactCenterX(), rect.exactCenterY() - 150f))
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_UP, rect.exactCenterX(), rect.exactCenterY() - 150f))
        settle()
        assertEquals(listOf("a"), blacklisted)
        assertTrue(accepted.isEmpty())
    }
    
    @Test
    fun `the swipe-down dismiss still fires and does not accept`() {
        val bar = twoChipBar(item("a"), item("b"))
        val rect = chipRect(bar, 0)
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_DOWN, rect.exactCenterX(), rect.exactCenterY()))
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_MOVE, rect.exactCenterX(), rect.exactCenterY() + 200f))
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_UP, rect.exactCenterX(), rect.exactCenterY() + 200f))
        settle()
        assertEquals(1, swipeDowns)
        assertTrue(accepted.isEmpty())
    }
    
    @Test
    fun `a confirm chip's tap still confirms`() {
        val bar = twoChipBar(item("Behalten", Kind.BLACKLIST_CONFIRM), item("b"))
        val rect = chipRect(bar, 0)
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_DOWN, rect.exactCenterX(), rect.exactCenterY()))
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_UP, rect.exactCenterX(), rect.exactCenterY()))
        settle()
        assertEquals(listOf("Behalten"), accepted.map { it.word })
        assertEquals(0, rejects)
    }
    
    @Test
    fun `a confirm chip's sub-arm down-smear now confirms - the D-488 tap fallback is repaired`() {
        // 35 px down: past the old slop claim (dead before D-655), below the floor, inside the chip's
        // bounds - the click confirms, the reject stays unarmed.
        val bar = twoChipBar(item("Behalten", Kind.BLACKLIST_CONFIRM), item("b"))
        val rect = chipRect(bar, 0)
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_DOWN, rect.exactCenterX(), rect.exactCenterY()))
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_MOVE, rect.exactCenterX(), rect.exactCenterY() + 35f))
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_UP, rect.exactCenterX(), rect.exactCenterY() + 35f))
        settle()
        assertEquals(listOf("Behalten"), accepted.map { it.word })
        assertEquals(0, rejects)
    }
    
    @Test
    fun `a second finger kills the rescue - no acceptance from the dead sequence`() {
        val bar = twoChipBar(item("a"), item("b"))
        val rect = chipRect(bar, 0)
        val downX = rect.right - 15f
        val downY = rect.exactCenterY()
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_DOWN, downX, downY))
        bar.dispatchTouchEvent(
            multi(
                MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                downX to downY, 700f to 75f
            )
        )
        // The tracked finger smears out of its chip's bounds (press cancelled), lifts, and the
        // surviving finger ends the stream elsewhere: no click, and the rescue must not fire.
        bar.dispatchTouchEvent(multi(MotionEvent.ACTION_MOVE, downX + 40f to downY, 700f to 75f))
        bar.dispatchTouchEvent(pointerUp(0, downX + 40f to downY, 700f to 75f))
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_UP, 700f, 75f))
        settle()
        assertTrue(accepted.isEmpty())
        assertTrue(blacklisted.isEmpty())
        assertEquals(0, swipeDowns)
    }
    
    @Test
    fun `a mid-gesture refresh that changes the DOWN chip blocks the rescue`() {
        val bar = twoChipBar(item("a"), item("b"))
        val rect = chipRect(bar, 0)
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_DOWN, rect.right - 15f, rect.exactCenterY()))
        // The finger is down, so the changing chip is replaced, not relabelled - its touch dies and
        // the release must not commit the item the user no longer sees.
        bar.setItems(listOf(item("x"), item("y")))
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_UP, rect.right + 25f, rect.exactCenterY() + 40f))
        settle()
        assertTrue(accepted.isEmpty())
    }
    
    @Test
    fun `a mid-gesture same-item refresh keeps the rescue`() {
        val bar = twoChipBar(item("a"), item("b"))
        val rect = chipRect(bar, 0)
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_DOWN, rect.right - 15f, rect.exactCenterY()))
        // Fresh instances, identical values: the chip is reused in place and re-tagged - the user saw
        // the same suggestion the whole time, so the acceptance is still legitimate.
        bar.setItems(listOf(item("a"), item("b")))
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_UP, rect.right + 25f, rect.exactCenterY() + 40f))
        settle()
        assertEquals(listOf("a"), accepted.map { it.word })
    }
    
    @Test
    fun `a sub-floor smear on the verbatim chip accepts as typed`() {
        val bar = twoChipBar(item("hallo", Kind.VERBATIM), item("Hallo"))
        val rect = chipRect(bar, 0)
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_DOWN, rect.right - 15f, rect.exactCenterY()))
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_MOVE, rect.right + 25f, rect.exactCenterY()))
        bar.dispatchTouchEvent(touch(MotionEvent.ACTION_UP, rect.right + 25f, rect.exactCenterY()))
        settle()
        assertEquals(listOf("hallo"), accepted.map { it.word })
    }
}
