// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

import android.app.Activity
import android.graphics.Rect
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import de.froehlichmedia.adaptkey.suggestion.SuggestionController.DisplayItem
import de.froehlichmedia.adaptkey.suggestion.SuggestionController.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Pins [SuggestionBarView.setItems]' in-place chip reuse: same rendering, no new views per update. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SuggestionBarChipReuseRoboTest {
    
    private fun newBar() = SuggestionBarView(RuntimeEnvironment.getApplication())
    
    private fun chips(bar: SuggestionBarView): List<TextView> {
        val container = bar.getChildAt(0) as ViewGroup
        return (0 until container.childCount).map { container.getChildAt(it) as TextView }
    }
    
    private fun item(text: String, kind: Kind = Kind.NORMAL) = DisplayItem(text, kind, text)
    
    @Test
    fun `chips show the items in order and are reused across updates`() {
        val bar = newBar()
        bar.setItems(listOf(item("hallo", Kind.VERBATIM), item("Hallo"), item("halle")))
        val first = chips(bar)
        assertEquals(listOf("hallo", "Hallo", "halle"), first.map { it.text.toString() })
        
        bar.setItems(listOf(item("hall", Kind.VERBATIM), item("Halle")))
        val second = chips(bar)
        assertEquals(listOf("hall", "Halle"), second.map { it.text.toString() })
        assertSame(first[0], second[0])
        assertSame(first[1], second[1])
    }
    
    private fun styleOf(chip: TextView) =
        listOf(chip.typeface, chip.paint.isFakeBoldText, chip.paint.textSkewX, chip.currentTextColor, chip.textSize)
    
    @Test
    fun `a reused chip renders exactly like the unpooled builder's chip`() {
        val kinds = listOf(
            Kind.VERBATIM, Kind.NORMAL, Kind.EMOJI_SEARCH_QUERY, Kind.LEARNED, Kind.BLACKLIST_CONFIRM,
            Kind.LEARNED_CAPS_CONFIRM, Kind.CURSOR_CONTROL_DONE, Kind.CLIPBOARD, Kind.NORMAL
        )
        val reused = newBar()
        for (kind in kinds) {
            reused.setItems(listOf(item("w", kind)))
            val expected = newBar().unpooledChipForTest(item("w", kind))
            val actual = chips(reused)[0]
            assertEquals(kind.name, styleOf(expected), styleOf(actual))
            assertEquals(kind.name, listOf(expected.paddingLeft, expected.paddingRight, expected.gravity), listOf(actual.paddingLeft, actual.paddingRight, actual.gravity))
        }
    }
    
    @Test
    fun `clicking a reused chip reports the current item`() {
        val bar = newBar()
        val clicked = ArrayList<DisplayItem>()
        bar.onItemClick = SuggestionBarView.OnItemClickListener { clicked.add(it) }
        bar.setItems(listOf(item("a")))
        bar.setItems(listOf(item("b")))
        chips(bar)[0].performClick()
        assertEquals(listOf(item("b")), clicked)
    }
    
    @Test
    fun `special chips are replaced and an empty list clears the bar`() {
        val bar = newBar()
        bar.setItems(listOf(item("a"), item("…", Kind.LOADING)))
        assertEquals(2, chips(bar).size)
        bar.setItems(listOf(item("tip", Kind.FEATURE_TIP), item("b")))
        assertEquals(listOf("tip", "b"), chips(bar).map { it.text.toString() })
        bar.setItems(emptyList())
        assertEquals(0, chips(bar).size)
    }
    
    // Attached to a window so the posted click actually runs.
    private fun layOut(bar: SuggestionBarView) {
        if (!bar.isAttachedToWindow) {
            Robolectric.buildActivity(Activity::class.java).setup().get().setContentView(bar, ViewGroup.LayoutParams(1080, ViewGroup.LayoutParams.WRAP_CONTENT))
            shadowOf(Looper.getMainLooper()).idle()
        }
        bar.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(150, View.MeasureSpec.EXACTLY)
        )
        bar.layout(0, 0, bar.measuredWidth, bar.measuredHeight)
    }
    
    private fun touch(bar: SuggestionBarView, action: Int, x: Float, y: Float, downTime: Long) {
        val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, y, 0)
        bar.dispatchTouchEvent(event)
        event.recycle()
    }
    
    private fun tapAcrossUpdate(update: List<DisplayItem>?): List<DisplayItem> {
        val bar = newBar()
        val clicked = ArrayList<DisplayItem>()
        bar.onItemClick = SuggestionBarView.OnItemClickListener { clicked.add(it) }
        bar.setItems(listOf(item("hallo"), item("halle")))
        layOut(bar)
        val chip = chips(bar)[0]
        val rect = Rect(0, 0, chip.width, chip.height)
        bar.offsetDescendantRectToMyCoords(chip, rect)
        val downTime = SystemClock.uptimeMillis()
        touch(bar, MotionEvent.ACTION_DOWN, rect.exactCenterX(), rect.exactCenterY(), downTime)
        if (update != null) {
            bar.setItems(update)
            layOut(bar)
        }
        touch(bar, MotionEvent.ACTION_UP, rect.exactCenterX(), rect.exactCenterY(), downTime)
        shadowOf(Looper.getMainLooper()).idle()
        return clicked
    }
    
    @Test
    fun `a tap on a chip reports its item`() {
        assertEquals(listOf(item("hallo")), tapAcrossUpdate(null))
    }
    
    @Test
    fun `a tap spanning an update that keeps the chip's item still reports it`() {
        assertEquals(listOf(item("hallo")), tapAcrossUpdate(listOf(item("hallo"), item("Halle"))))
    }
    
    @Test
    fun `a tap spanning an update never reports the word that replaced the one under the finger`() {
        assertEquals(emptyList<DisplayItem>(), tapAcrossUpdate(listOf(item("hello"), item("halle"))))
    }
}
