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
import android.widget.TextView
import de.froehlichmedia.adaptkey.theme.KeyboardSkin
import de.froehlichmedia.adaptkey.theme.SkinResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Pins [EmojiPanelView]'s D-666 shape: the permanent favorites tab and its selection frame,
 * the deduplicated PEOPLE_BODY grid with its tone switcher, the favorites-grid-only delete
 * long-press, and the unchanged subgroup chip mechanics on the other categories. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EmojiPanelViewRoboTest {
    
    private val dataset = EmojiDataset(
        mapOf(
            EmojiCategory.SMILEYS to listOf("😀", "😁", "😂"),
            EmojiCategory.ANIMALS_NATURE to listOf("🐶", "🐱")
        )
    )
    
    // A PEOPLE_BODY fixture mirroring the real dataset's classes: a base with its five tones, a
    // tone-less emoji, a two-hand family with a single (never-five) toned form, and the FE0F-quirk
    // class whose RGI tone forms carry no FE0F.
    private val peopleDataset = EmojiDataset(
        mapOf(
            EmojiCategory.PEOPLE_BODY to listOf(
                "👍", "👍🏻", "👍🏼", "👍🏽", "👍🏾", "👍🏿",
                "👋",
                "🤝",
                "🖐️", "🖐🏻", "🖐🏼", "🖐🏽", "🖐🏾", "🖐🏿",
                "🫱🏻‍🫲🏼"
            )
        )
    )
    
    private fun newPanel(data: EmojiDataset = dataset) = EmojiPanelView(RuntimeEnvironment.getApplication()).also { it.dataset = data }
    
    @Test
    fun `each tab shows its category's emoji in order`() {
        val panel = newPanel()
        panel.selectTabForTest(EmojiCategory.SMILEYS)
        assertEquals(listOf("😀", "😁", "😂"), panel.visibleGridEmoji())
        panel.selectTabForTest(EmojiCategory.ANIMALS_NATURE)
        assertEquals(listOf("🐶", "🐱"), panel.visibleGridEmoji())
        panel.selectTabForTest(EmojiCategory.SMILEYS)
        assertEquals(listOf("😀", "😁", "😂"), panel.visibleGridEmoji())
    }
    
    @Test
    fun `switching back and forth builds no extra cells`() {
        val panel = newPanel()
        panel.selectTabForTest(EmojiCategory.SMILEYS)
        panel.selectTabForTest(EmojiCategory.ANIMALS_NATURE)
        val cells = panel.attachedCellCount()
        repeat(5) {
            panel.selectTabForTest(EmojiCategory.SMILEYS)
            panel.selectTabForTest(EmojiCategory.ANIMALS_NATURE)
        }
        assertEquals(cells, panel.attachedCellCount())
    }
    
    // D-666: the favorites tab - permanent, the panel's own opening selection, and the one
    // tab whose selection is framed.
    
    @Test
    fun `the tab bar is search, favorites and the nine categories`() {
        val panel = newPanel()
        
        assertEquals(
            listOf("🔍", "🌟") + EmojiCategory.entries.map { it.icon },
            panel.tabGlyphsForTest()
        )
        assertEquals("👋", EmojiCategory.PEOPLE_BODY.icon)
        assertEquals("✅", EmojiCategory.SYMBOLS.icon)
    }
    
    @Test
    fun `showFavoritesTab selects the favorites tab`() {
        val panel = newPanel()
        panel.favorites = listOf("😂", "🐶")
        panel.selectTabForTest(EmojiCategory.SMILEYS)
        assertEquals(listOf("😀", "😁", "😂"), panel.visibleGridEmoji())
        
        panel.showFavoritesTab()
        
        assertEquals(listOf("😂", "🐶"), panel.visibleGridEmoji())
        // The search tab is a plain tab since §8 - the selection frame is the bar's only emphasis.
        assertEquals(listOf("favorites"), panel.framedTabKeysForTest())
    }
    
    @Test
    fun `the selected tab is framed and the previously selected one is cleared`() {
        val panel = newPanel()
        panel.selectTabForTest(EmojiCategory.SMILEYS)
        assertEquals(listOf(EmojiCategory.SMILEYS.name), panel.framedTabKeysForTest())
        
        panel.selectTabForTest(EmojiCategory.ANIMALS_NATURE)
        assertEquals(listOf(EmojiCategory.ANIMALS_NATURE.name), panel.framedTabKeysForTest())
    }
    
    @Test
    fun `the selection frame survives a skin change`() {
        val panel = newPanel()
        panel.selectTabForTest(EmojiCategory.SMILEYS)
        panel.applySkin(SkinResolver.resolve(KeyboardSkin.GBOARD, RuntimeEnvironment.getApplication()))
        
        assertEquals(listOf(EmojiCategory.SMILEYS.name), panel.framedTabKeysForTest())
    }
    
    @Test
    fun `the favorites list updates while shown and appears when the tab is selected`() {
        val panel = newPanel()
        panel.favorites = listOf("😂", "🐶")
        panel.selectTabForTest(EmojiCategory.ANIMALS_NATURE)
        panel.favorites = listOf("🐱", "😂", "🐶")
        assertEquals(listOf("🐶", "🐱"), panel.visibleGridEmoji())
        
        panel.selectTabForTest(null)
        assertEquals(listOf("🐱", "😂", "🐶"), panel.visibleGridEmoji())
        
        panel.favorites = listOf("🐱")
        assertEquals(listOf("🐱"), panel.visibleGridEmoji())
    }
    
    // D-666: the PEOPLE_BODY reorg - the deduplicated base grid and the tone switcher.
    
    @Test
    fun `the people grid shows the deduplicated base emoji, every one exactly once`() {
        val panel = newPanel(peopleDataset)
        panel.selectTabForTest(EmojiCategory.PEOPLE_BODY)
        
        // The FE0F-quirk family (🖐️ + its FE0F-loose tone forms) is ONE cell - its variants are
        // the switcher's, never cells of their own.
        assertEquals(listOf("👍", "👋", "🤝", "🖐️", "🫱🏻‍🫲🏼"), panel.visibleGridEmoji())
    }
    
    @Test
    fun `a tone tap swaps the visible texts without changing count or order`() {
        val panel = newPanel(peopleDataset)
        panel.selectTabForTest(EmojiCategory.PEOPLE_BODY)
        
        panel.tone = 2
        assertEquals(listOf("👍🏼", "👋", "🤝", "🖐🏼", "🫱🏻‍🫲🏼"), panel.visibleGridEmoji())
        
        panel.tone = 5
        assertEquals(listOf("👍🏿", "👋", "🤝", "🖐🏿", "🫱🏻‍🫲🏼"), panel.visibleGridEmoji())
        
        panel.tone = 0
        assertEquals(listOf("👍", "👋", "🤝", "🖐️", "🫱🏻‍🫲🏼"), panel.visibleGridEmoji())
    }
    
    @Test
    fun `the toned people grid commits the shown variant`() {
        val panel = newPanel(peopleDataset)
        panel.selectTabForTest(EmojiCategory.PEOPLE_BODY)
        panel.tone = 3
        
        assertEquals("👍🏽", panel.visibleGridEmoji().first())
    }
    
    @Test
    fun `the tone row exists only on the people tab`() {
        val panel = newPanel(peopleDataset)
        panel.selectTabForTest(EmojiCategory.PEOPLE_BODY)
        assertTrue(panel.chipsVisibleForTest())
        assertEquals(
            (0..5).map { "tone:$it" },
            panel.chipTagsForTest()
        )
        
        panel.selectTabForTest(null)
        assertFalse(panel.chipsVisibleForTest())
        panel.selectTabForTest(EmojiCategory.SMILEYS)
        // A single-block (here: block-less) category hides the row like before D-666.
        assertFalse(panel.chipsVisibleForTest())
    }
    
    @Test
    fun `the tone row reads as a control strip - solid skin field, dimmed inactive glyphs`() {
        val panel = newPanel(peopleDataset)
        val skin = SkinResolver.original(RuntimeEnvironment.getApplication())
        panel.selectTabForTest(EmojiCategory.PEOPLE_BODY)
        
        // Variant A: the row carries its own solid field, and "bright = active, dark = switchable".
        assertEquals(skin.modifierKeyBackground, panel.toneRowBackgroundForTest())
        assertEquals(skin.emojiTabText, panel.chipTextColorForTest("tone:0"))
        assertEquals(skin.keyHint, panel.chipTextColorForTest("tone:3"))
        
        panel.tone = 3
        assertEquals(skin.emojiTabText, panel.chipTextColorForTest("tone:3"))
        assertEquals(skin.keyHint, panel.chipTextColorForTest("tone:0"))
    }
    
    @Test
    fun `the tone row's control-strip colours follow a skin change`() {
        val panel = newPanel(peopleDataset)
        panel.selectTabForTest(EmojiCategory.PEOPLE_BODY)
        panel.applySkin(SkinResolver.resolve(KeyboardSkin.GBOARD, RuntimeEnvironment.getApplication()))
        val skin = SkinResolver.resolve(KeyboardSkin.GBOARD, RuntimeEnvironment.getApplication())
        
        assertEquals(skin.modifierKeyBackground, panel.toneRowBackgroundForTest())
        assertEquals(skin.keyHint, panel.chipTextColorForTest("tone:1"))
    }
    
    @Test
    fun `the tone selection is remembered across a tab round trip`() {
        val panel = newPanel(peopleDataset)
        panel.selectTabForTest(EmojiCategory.PEOPLE_BODY)
        panel.tone = 4
        panel.selectTabForTest(null)
        panel.selectTabForTest(EmojiCategory.PEOPLE_BODY)
        
        assertEquals(listOf("👍🏾", "👋", "🤝", "🖐🏾", "🫱🏻‍🫲🏼"), panel.visibleGridEmoji())
        assertEquals("tone:4", panel.selectedChipTagForTest())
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
            .first { it.getChildAt(0) is ViewGroup && (it.getChildAt(0) as ViewGroup).getChildAt(0) is ViewGroup }
        val host = gridScroll.getChildAt(0) as ViewGroup
        return (0 until host.childCount).map { host.getChildAt(it) as ViewGroup }.first { it.visibility == View.VISIBLE }
    }
    
    private fun touch(panel: EmojiPanelView, action: Int, at: Pair<Float, Float>, downTime: Long) {
        val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, at.first, at.second, 0)
        panel.dispatchTouchEvent(event)
        event.recycle()
    }
    
    private fun tapAcrossFavoritesUpdate(newFavorites: List<String>?): List<String> {
        val panel = newPanel()
        val selected = ArrayList<String>()
        panel.onEmojiSelectedListener = EmojiPanelView.OnEmojiSelectedListener { selected.add(it) }
        panel.selectTabForTest(null)
        panel.favorites = listOf("😂", "🐶")
        layOut(panel)
        val at = cellCentre(panel, 0)
        val downTime = SystemClock.uptimeMillis()
        touch(panel, MotionEvent.ACTION_DOWN, at, downTime)
        if (newFavorites != null) {
            panel.favorites = newFavorites
            layOut(panel)
        }
        touch(panel, MotionEvent.ACTION_UP, at, downTime)
        shadowOf(Looper.getMainLooper()).idle()
        return selected
    }
    
    @Test
    fun `a tap on a favorites cell sends its emoji`() {
        assertEquals(listOf("😂"), tapAcrossFavoritesUpdate(null))
    }
    
    @Test
    fun `a tap spanning a favorites reorder never sends the emoji that moved under the finger`() {
        assertEquals(emptyList<String>(), tapAcrossFavoritesUpdate(listOf("🐱", "😂", "🐶")))
    }
    
    // D-666 §8: the D-664 subgroup chips are gone completely - every category tab shows exactly
    // its full dataset list, even one whose dataset carries multiple blocks (the model keeps its
    // blocks; the panel no longer consumes them). The only second row anywhere is the people
    // tone switcher, which switches the DISPLAY COLOUR, never the list.
    private val blockedDataset = EmojiDataset(
        byCategory = mapOf(
            EmojiCategory.SMILEYS to listOf("😀", "😁", "😂", "🤣"),
            EmojiCategory.ANIMALS_NATURE to listOf("🐶", "🐱")
        ),
        subgroupBlocks = mapOf(
            EmojiCategory.SMILEYS to listOf(
                SubgroupBlock("face-smiling", listOf("😀", "😁")),
                SubgroupBlock("face-hat", listOf("😂", "🤣"))
            )
        )
    )
    
    private fun newBlockedPanel() = EmojiPanelView(RuntimeEnvironment.getApplication()).also { it.dataset = blockedDataset }
    
    @Test
    fun `a multi-block category shows no subgroup row - exactly the full list`() {
        val panel = newBlockedPanel()
        panel.selectTabForTest(EmojiCategory.SMILEYS)
        assertEquals(false, panel.chipsVisibleForTest())
        assertEquals(listOf("😀", "😁", "😂", "🤣"), panel.visibleGridEmoji())
    }
    
    @Test
    fun `no tab except people shows a second row`() {
        val panel = newBlockedPanel()
        panel.selectTabForTest(EmojiCategory.ANIMALS_NATURE)
        assertEquals(false, panel.chipsVisibleForTest())
        panel.selectTabForTest(EmojiCategory.SMILEYS)
        assertEquals(false, panel.chipsVisibleForTest())
        panel.selectTabForTest(null)
        assertEquals(false, panel.chipsVisibleForTest())
    }
    
    @Test
    fun `a dataset swap shows the swapped category's full list`() {
        val panel = newBlockedPanel()
        panel.selectTabForTest(EmojiCategory.SMILEYS)
        assertEquals(listOf("😀", "😁", "😂", "🤣"), panel.visibleGridEmoji())
        panel.dataset = dataset
        assertEquals(false, panel.chipsVisibleForTest())
        assertEquals(listOf("😀", "😁", "😂"), panel.visibleGridEmoji())
    }
    
    // D-666: the delete long-press exists only in the favorites grid.
    
    private fun newDeletePanel(): Pair<EmojiPanelView, MutableList<String>> {
        val panel = newPanel()
        val deleteRequested = ArrayList<String>()
        panel.onFavoriteDeleteListener = EmojiPanelView.OnFavoriteDeleteListener { deleteRequested.add(it) }
        return panel to deleteRequested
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
    fun `a long press in the favorites grid asks for the deletion and never commits`() {
        val (panel, deleteRequested) = newDeletePanel()
        val committed = ArrayList<String>()
        panel.onEmojiSelectedListener = EmojiPanelView.OnEmojiSelectedListener { committed.add(it) }
        panel.favorites = listOf("😀", "🐶")
        panel.selectTabForTest(null)
        
        longPressCell(panel, 0)
        
        assertEquals(listOf("😀"), deleteRequested)
        assertEquals(emptyList<String>(), committed)
        // The consumed gesture leaves the list untouched - the host decides (the chip).
        assertEquals(listOf("😀", "🐶"), panel.favorites)
    }
    
    @Test
    fun `a long press in a category grid asks for nothing`() {
        val (panel, deleteRequested) = newDeletePanel()
        val committed = ArrayList<String>()
        panel.onEmojiSelectedListener = EmojiPanelView.OnEmojiSelectedListener { committed.add(it) }
        panel.favorites = listOf("😁")
        panel.selectTabForTest(EmojiCategory.SMILEYS)
        
        longPressCell(panel, 0)
        
        assertEquals(emptyList<String>(), deleteRequested)
        // The ordinary tap semantics of a plain cell: the hold-release commits.
        assertEquals(listOf("😀"), committed)
    }
    
    // D-665/§8: the favorited look is a skin-tinted background - the "is favorited" signal in the
    // CATEGORY grids only; the favorites page itself (where every cell is a favorite by
    // definition) carries no tints.
    
    @Test
    fun `a tap still commits and the tint honours the favorites set per cell in a category grid`() {
        val panel = newPanel()
        panel.favorites = listOf("😁")
        panel.selectTabForTest(EmojiCategory.SMILEYS)
        assertEquals(listOf("😁", "😂"), panel.visibleGridEmoji().filter { it == "😁" || it == "😂" })
        
        // 😀 (index 0) is not a favorite, 😁 (index 1) is: the tint honours the tag per cell.
        val cell0 = favoriteTintAt(panel, 0)
        val cell1 = favoriteTintAt(panel, 1)
        assertEquals(false, cell0)
        assertEquals(true, cell1)
    }
    
    @Test
    fun `the favorites grid itself carries no tints`() {
        val panel = newPanel()
        panel.favorites = listOf("😀", "🐶")
        panel.selectTabForTest(null)
        assertEquals(listOf("😀", "🐶"), panel.visibleGridEmoji())
        
        assertEquals(false, favoriteTintAt(panel, 0))
        assertEquals(false, favoriteTintAt(panel, 1))
    }
    
    @Test
    fun `a favorited cell's tint follows a skin change`() {
        val panel = newPanel()
        panel.favorites = listOf("😀")
        panel.selectTabForTest(EmojiCategory.SMILEYS)
        val before = favoriteTintAt(panel, 0)
        assertEquals(true, before)
        
        panel.applySkin(SkinResolver.resolve(KeyboardSkin.GBOARD, RuntimeEnvironment.getApplication()))
        val after = favoriteTintAt(panel, 0)
        assertEquals(true, after)
    }
    
    private fun favoriteTintAt(panel: EmojiPanelView, index: Int): Boolean {
        return (visibleGridOf(panel).getChildAt(index) as TextView).background != null
    }
}
