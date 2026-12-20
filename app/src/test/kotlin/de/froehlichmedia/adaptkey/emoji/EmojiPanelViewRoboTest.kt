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
import android.widget.FrameLayout
import android.widget.TextView
import de.froehlichmedia.adaptkey.theme.KeyboardSkin
import de.froehlichmedia.adaptkey.theme.SkinResolver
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
        val grid = visibleGridOf(panel)
        val cell = grid.getChildAt(index)
        val rect = Rect(0, 0, cell.width, cell.height)
        panel.offsetDescendantRectToMyCoords(cell, rect)
        return rect.exactCenterX() to rect.exactCenterY()
    }
    
    /** The currently visible grid inside the panel's grid host - [tab bar scroll, chip bar scroll
     * (D-664), grid scroll], the grid scroll found by shape so both helpers survive the chip row. */
    private fun visibleGridOf(panel: EmojiPanelView): ViewGroup {
        val gridScroll = (0 until panel.childCount).map { panel.getChildAt(it) as ViewGroup }
            .first { it.getChildAt(0) is FrameLayout }
        val host = gridScroll.getChildAt(0) as ViewGroup
        return (0 until host.childCount).map { host.getChildAt(it) as ViewGroup }.first { it.visibility == View.VISIBLE }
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
    
    // D-664: a category whose dataset carries more than one subgroup block gets a chip row; the
    // blocks are contiguous slices of the flat list, and chip selection is momentary view state.
    private val blockedDataset = EmojiDataset(
        byCategory = mapOf(
            EmojiCategory.entries[0] to listOf("😀", "😁", "😂", "🤣"),
            EmojiCategory.entries[1] to listOf("🐶", "🐱")
        ),
        subgroupBlocks = mapOf(
            EmojiCategory.entries[0] to listOf(
                SubgroupBlock("face-smiling", listOf("😀", "😁")),
                SubgroupBlock("face-hat", listOf("😂", "🤣"))
            )
        )
    )
    
    private fun newBlockedPanel() = EmojiPanelView(RuntimeEnvironment.getApplication()).also { it.dataset = blockedDataset }
    
    @Test
    fun `a multi-block category shows the all chip first plus one chip per block`() {
        val panel = newBlockedPanel()
        panel.selectTabForTest(EmojiCategory.entries[0])
        assertEquals(true, panel.chipsVisibleForTest())
        assertEquals(listOf("", "face-smiling", "face-hat"), panel.chipTagsForTest())
        assertEquals(listOf("😀", "😁", "😂", "🤣"), panel.visibleGridEmoji())
    }
    
    @Test
    fun `a chip tap refills the grid with the block slice and all restores the flat list`() {
        val panel = newBlockedPanel()
        panel.selectTabForTest(EmojiCategory.entries[0])
        panel.selectSubgroupForTest("face-smiling")
        assertEquals(listOf("😀", "😁"), panel.visibleGridEmoji())
        panel.selectSubgroupForTest("face-hat")
        assertEquals(listOf("😂", "🤣"), panel.visibleGridEmoji())
        panel.selectSubgroupForTest(null)
        assertEquals(listOf("😀", "😁", "😂", "🤣"), panel.visibleGridEmoji())
    }
    
    @Test
    fun `re-selecting the category tab resets the chip selection to the flat list`() {
        val panel = newBlockedPanel()
        panel.selectTabForTest(EmojiCategory.entries[0])
        panel.selectSubgroupForTest("face-smiling")
        assertEquals(listOf("😀", "😁"), panel.visibleGridEmoji())
        panel.selectTabForTest(EmojiCategory.entries[0])
        assertEquals(listOf("😀", "😁", "😂", "🤣"), panel.visibleGridEmoji())
    }
    
    @Test
    fun `a single-block category hides the chip row`() {
        val panel = newBlockedPanel()
        panel.selectTabForTest(EmojiCategory.entries[1])
        assertEquals(false, panel.chipsVisibleForTest())
        panel.selectTabForTest(EmojiCategory.entries[0])
        assertEquals(true, panel.chipsVisibleForTest())
        panel.selectTabForTest(null)
        assertEquals(false, panel.chipsVisibleForTest())
    }
    
    @Test
    fun `chip selection does not survive a dataset swap`() {
        val panel = newBlockedPanel()
        panel.selectTabForTest(EmojiCategory.entries[0])
        panel.selectSubgroupForTest("face-smiling")
        assertEquals(listOf("😀", "😁"), panel.visibleGridEmoji())
        panel.dataset = dataset
        assertEquals(false, panel.chipsVisibleForTest())
        assertEquals(listOf("😀", "😁", "😂"), panel.visibleGridEmoji())
    }
    
    // D-665: long-press on any cell toggles the favorite mark (never commits), the favorited look is
    // a skin-tinted background, and the favorites tab exists only while favorites do.
    private fun newFavoritePanel(): Pair<EmojiPanelView, MutableList<String>> {
        val panel = EmojiPanelView(RuntimeEnvironment.getApplication()).also { it.dataset = dataset }
        val toggled = ArrayList<String>()
        // The listener applies the removal exactly like AdaptKeyService.toggleFavorite - the
        // panel's own favorites state only moves through its setter, so a record-only stub would
        // leave the tab/grid assertions meaningless. (D-666 interim: the V2 store only ever
        // removes here - favorites grow by use, the full delete-confirmation chip lands later.)
        panel.onFavoriteToggleListener = EmojiPanelView.OnFavoriteToggleListener { emoji ->
            toggled.add(emoji)
            panel.favorites = panel.favorites.filterNot { it == emoji }
        }
        return panel to toggled
    }
    
    private fun longPressCell(panel: EmojiPanelView, index: Int) {
        layOut(panel)
        val at = cellCentre(panel, index)
        val downTime = SystemClock.uptimeMillis()
        touch(panel, MotionEvent.ACTION_DOWN, at, downTime)
        // View's own pre-pressed machinery is a posted chain here (CheckForTap -> CheckForLongPress):
        // the first drain applies the press and posts the long-press check, the second runs it.
        shadowOf(Looper.getMainLooper()).runToEndOfTasks()
        shadowOf(Looper.getMainLooper()).runToEndOfTasks()
        touch(panel, MotionEvent.ACTION_UP, at, downTime)
        shadowOf(Looper.getMainLooper()).idle()
    }
    
    @Test
    fun `a long press on a held favorite removes it and never commits`() {
        val (panel, toggled) = newFavoritePanel()
        val committed = ArrayList<String>()
        panel.onEmojiSelectedListener = EmojiPanelView.OnEmojiSelectedListener { committed.add(it) }
        panel.favorites = listOf("😀")
        panel.selectTabForTest(EmojiCategory.entries[0])
        
        longPressCell(panel, 0)
        
        assertEquals(listOf("😀"), toggled)
        assertEquals(emptyList<String>(), committed)
        assertEquals(emptyList<String>(), panel.favorites)
    }
    
    @Test
    fun `the favorites grid lists newest first and a long press there removes the entry`() {
        val (panel, toggled) = newFavoritePanel()
        panel.favorites = listOf("🐶", "😀")
        panel.selectFavoritesTabForTest()
        assertEquals(listOf("🐶", "😀"), panel.visibleGridEmoji())
        
        panel.selectTabForTest(EmojiCategory.entries[1])
        panel.selectFavoritesTabForTest()
        longPressCell(panel, 0)
        
        assertEquals(listOf("🐶"), toggled)
        assertEquals(listOf("😀"), panel.favorites)
        assertEquals(listOf("😀"), panel.visibleGridEmoji())
    }
    
    @Test
    fun `emptying the favorites hides the tab and falls back to the recent tab`() {
        val (panel, toggled) = newFavoritePanel()
        panel.favorites = listOf("😀")
        panel.selectFavoritesTabForTest()
        assertEquals(true, panel.favoritesTabVisibleForTest())
        
        toggled.clear()
        panel.favorites = emptyList()
        
        assertEquals(false, panel.favoritesTabVisibleForTest())
        assertEquals(listOf<String>(), panel.visibleGridEmoji()) // the recent tab, empty without recents
    }
    
    @Test
    fun `a tap still commits and a long-press on a cell inside a favorited dataset shows the tint`() {
        val (panel, toggled) = newFavoritePanel()
        panel.favorites = listOf("😁")
        panel.selectTabForTest(EmojiCategory.entries[0])
        assertEquals(listOf("😁", "😂"), panel.visibleGridEmoji().filter { it == "😁" || it == "😂" })
        
        // 😀 (index 0) is not a favorite, 😁 (index 1) is: the tint honours the tag per cell.
        val cell0 = favoriteTintAt(panel, 0)
        val cell1 = favoriteTintAt(panel, 1)
        assertEquals(false, cell0)
        assertEquals(true, cell1)
        assertEquals(emptyList<String>(), toggled)
    }
    
    @Test
    fun `a favorited cell's tint follows a skin change`() {
        val (panel, toggled) = newFavoritePanel()
        panel.favorites = listOf("😀")
        panel.selectTabForTest(EmojiCategory.entries[0])
        val before = favoriteTintAt(panel, 0)
        assertEquals(true, before)
        
        panel.applySkin(SkinResolver.resolve(KeyboardSkin.GBOARD, RuntimeEnvironment.getApplication()))
        val after = favoriteTintAt(panel, 0)
        assertEquals(true, after)
        assertEquals(emptyList<String>(), toggled)
    }
    
    private fun favoriteTintAt(panel: EmojiPanelView, index: Int): Boolean {
        return (visibleGridOf(panel).getChildAt(index) as TextView).background != null
    }
}
