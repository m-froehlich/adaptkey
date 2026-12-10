// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import android.app.Activity
import android.graphics.Rect
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Pins [EmojiPanelView]'s per-tab grids: correct content, and no rebuild on re-selection. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EmojiPanelViewRoboTest {
    
    private val dataset = EmojiDataset(
        mapOf(
            EmojiCategory.entries[0] to listOf("😀", "😁", "😂"),
            EmojiCategory.entries[1] to listOf("🐶", "🐱")
        )
    )
    
    private fun newPanel() = EmojiPanelView(RuntimeEnvironment.getApplication()).also { it.dataset = dataset }
    
    @Test
    fun `each tab shows its category's emoji in order`() {
        val panel = newPanel()
        panel.selectTabForTest(EmojiCategory.entries[0])
        assertEquals(listOf("😀", "😁", "😂"), panel.visibleGridEmoji())
        panel.selectTabForTest(EmojiCategory.entries[1])
        assertEquals(listOf("🐶", "🐱"), panel.visibleGridEmoji())
        panel.selectTabForTest(EmojiCategory.entries[0])
        assertEquals(listOf("😀", "😁", "😂"), panel.visibleGridEmoji())
    }
    
    @Test
    fun `switching back and forth builds no extra cells`() {
        val panel = newPanel()
        panel.selectTabForTest(EmojiCategory.entries[0])
        panel.selectTabForTest(EmojiCategory.entries[1])
        val cells = panel.attachedCellCount()
        repeat(5) {
            panel.selectTabForTest(EmojiCategory.entries[0])
            panel.selectTabForTest(EmojiCategory.entries[1])
        }
        assertEquals(cells, panel.attachedCellCount())
    }
    
    @Test
    fun `recent tab follows the recent list, growing and shrinking`() {
        val panel = newPanel()
        panel.selectTabForTest(null)
        panel.setRecentEmojis(listOf("😂", "🐶"))
        assertEquals(listOf("😂", "🐶"), panel.visibleGridEmoji())
        panel.setRecentEmojis(listOf("🐱", "😂", "🐶"))
        assertEquals(listOf("🐱", "😂", "🐶"), panel.visibleGridEmoji())
        panel.setRecentEmojis(listOf("🐱"))
        assertEquals(listOf("🐱"), panel.visibleGridEmoji())
    }
    
    @Test
    fun `recent list updated while another tab is shown appears when the recent tab is selected`() {
        val panel = newPanel()
        panel.selectTabForTest(EmojiCategory.entries[1])
        panel.setRecentEmojis(listOf("😀"))
        assertEquals(listOf("🐶", "🐱"), panel.visibleGridEmoji())
        panel.selectTabForTest(null)
        assertEquals(listOf("😀"), panel.visibleGridEmoji())
    }
    
    // Attached to a window so the posted click actually runs.
    private fun layOut(panel: EmojiPanelView) {
        if (!panel.isAttachedToWindow) {
            Robolectric.buildActivity(Activity::class.java).setup().get().setContentView(panel, ViewGroup.LayoutParams(1080, ViewGroup.LayoutParams.WRAP_CONTENT))
            shadowOf(Looper.getMainLooper()).idle()
        }
        panel.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.AT_MOST)
        )
        panel.layout(0, 0, panel.measuredWidth, panel.measuredHeight)
    }
    
    /** The centre of the visible grid's cell [index], in [panel] coordinates. */
    private fun cellCentre(panel: EmojiPanelView, index: Int): Pair<Float, Float> {
        val host = (panel.getChildAt(1) as ViewGroup).getChildAt(0) as ViewGroup
        val grid = (0 until host.childCount).map { host.getChildAt(it) as ViewGroup }.first { it.visibility == View.VISIBLE }
        val cell = grid.getChildAt(index)
        val rect = Rect(0, 0, cell.width, cell.height)
        panel.offsetDescendantRectToMyCoords(cell, rect)
        return rect.exactCenterX() to rect.exactCenterY()
    }
    
    private fun touch(panel: EmojiPanelView, action: Int, at: Pair<Float, Float>, downTime: Long) {
        val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, at.first, at.second, 0)
        panel.dispatchTouchEvent(event)
        event.recycle()
    }
    
    private fun tapAcrossRecentUpdate(newRecents: List<String>?): List<String> {
        val panel = newPanel()
        val selected = ArrayList<String>()
        panel.onEmojiSelectedListener = EmojiPanelView.OnEmojiSelectedListener { selected.add(it) }
        panel.selectTabForTest(null)
        panel.setRecentEmojis(listOf("😂", "🐶"))
        layOut(panel)
        val at = cellCentre(panel, 0)
        val downTime = SystemClock.uptimeMillis()
        touch(panel, MotionEvent.ACTION_DOWN, at, downTime)
        if (newRecents != null) {
            panel.setRecentEmojis(newRecents)
            layOut(panel)
        }
        touch(panel, MotionEvent.ACTION_UP, at, downTime)
        shadowOf(Looper.getMainLooper()).idle()
        return selected
    }
    
    @Test
    fun `a tap on a recent cell sends its emoji`() {
        assertEquals(listOf("😂"), tapAcrossRecentUpdate(null))
    }
    
    @Test
    fun `a tap spanning a recent reorder never sends the emoji that moved under the finger`() {
        assertEquals(emptyList<String>(), tapAcrossRecentUpdate(listOf("🐱", "😂", "🐶")))
    }
}
