// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.util.AttributeSet
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.VisibleForTesting
import de.froehlichmedia.adaptkey.diagnostics.DiagnosticLog
import de.froehlichmedia.adaptkey.theme.Skin
import de.froehlichmedia.adaptkey.theme.SkinResolver

/**
 * Emoji panel (L-03): a category tab bar over a scrollable emoji grid, replacing the letter
 * keyboard in the same screen area while shown. Emoji are delivered as raw Unicode codepoints via
 * [OnEmojiSelectedListener] - the caller is responsible for committing them via `commitText` (no
 * app-side support needed) and for finalising any in-progress composing token first, exactly like
 * a delimiter. A dedicated "recent" tab shows the most recently used emoji (MRU, see [RecentEmojis]).
 *
 * D-472: the panel's own former "return to keyboard" tab moved into the extra row
 * ([de.froehlichmedia.adaptkey.keyboard.ExtraRowView]), which doubles the emoji button's own slot
 * into that return button while this panel is showing - see [de.froehlichmedia.adaptkey.AdaptKeyService]'s
 * `setSurface()`. This view itself no longer offers a way back on its own.
 *
 * D-664: the dataset is the full RGI set (~3,963 emoji, incl. all skin-tone/keycap/ZWJ/flag
 * sequences), so a category tab carries a chip row of its subgroup blocks - an emoji-glyph chip
 * per block (the block's first emoji) plus the "all" chip (the category's own icon), refilling the
 * tab's grid with the block's contiguous slice. Chips are momentary view state, never persisted;
 * selecting the category tab again resets to "all". The chip row only appears for categories with
 * more than one subgroup block (with one block there is nothing to filter), and the panel's total
 * height stays what it was (tab bar + chip row + grid = the old tab bar + grid).
 *
 * Thin Android glue over the pure [EmojiDataset] / [RecentEmojis]; left to instrumented tests.
 */
class EmojiPanelView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {
    
    fun interface OnEmojiSelectedListener {
        
        fun onEmojiSelected(emoji: String)
    }
    
    /** D-317: the search tab was tapped - the panel itself hosts no search UI; the host switches to its
     * own live-search capture mode (see [de.froehlichmedia.adaptkey.AdaptKeyService]). */
    fun interface OnSearchListener {
        
        fun onSearchRequested()
    }
    
    /** D-665: a cell long-press asked to toggle [emoji]'s favorite mark - the host owns the pure
     * [FavoriteEmojis] toggle policy and the [FavoriteEmojiStore] and pushes the updated list back
     * via [favorites], mirroring how recents are owned. A long-press never commits the emoji. */
    fun interface OnFavoriteToggleListener {
        
        fun onFavoriteToggleRequested(emoji: String)
    }
    
    var onEmojiSelectedListener: OnEmojiSelectedListener? = null
    
    var onSearchListener: OnSearchListener? = null
    
    var onFavoriteToggleListener: OnFavoriteToggleListener? = null
    
    /** The bundled dataset (L-03); defaults to empty until [EmojiDatasetLoader] hands one in. */
    var dataset: EmojiDataset = EmojiDataset.EMPTY
        set(value) {
            if (field == value) {
                return
            }
            field = value
            dropCategoryGrids()
            selectTab(selectedCategory)
        }
    
    private var recentEmojis: List<String> = emptyList()
    
    /** D-665: the persisted favorites, most recently favorited first; empty hides the favorites tab. */
    var favorites: List<String> = emptyList()
        set(value) {
            if (field == value) {
                return
            }
            field = value
            favoriteSet = value.toHashSet()
            favoritesGridStale = true
            favoritesTab?.visibility = if (value.isEmpty()) View.GONE else View.VISIBLE
            if (favoritesSelected) {
                if (value.isEmpty()) {
                    // The last favorite was just removed from the favorites tab itself: fall back to
                    // the recent tab (the tab disappears, so something must show).
                    selectTab(null)
                } else {
                    fillGrid(favoritesGrid, value)
                    favoritesGridStale = false
                }
            }
            retintAttachedCells()
        }
    
    private var favoriteSet: Set<String> = emptySet()
    
    private var skin: Skin = SkinResolver.original(context)
    
    // null selects the "recent" tab; [favoritesSelected] selects the favorites tab (D-665).
    private var selectedCategory: EmojiCategory? = null
    
    private var favoritesSelected = false
    
    // D-664: the subgroup block currently filtered into the shown category grid; null = the flat
    // list ("all"). Momentary view state, reset on every tab selection and dataset swap.
    private var selectedSubgroup: String? = null
    
    private val tabBar = LinearLayout(context).apply {
        orientation = HORIZONTAL
    }
    
    // D-665: the favorites tab's view, kept to toggle its visibility as favorites come and go.
    private var favoritesTab: View? = null
    
    // D-664: the per-category subgroup filter chips; hidden unless the shown category has more
    // than one subgroup block. The scroll host is the field added to the panel (height in init).
    private val chipBar = LinearLayout(context).apply {
        orientation = HORIZONTAL
    }
    private val chipScroll = HorizontalScrollView(context).apply {
        isHorizontalScrollBarEnabled = false
        visibility = GONE
        addView(chipBar)
    }
    
    // Each tab's grid is built once and kept; a tab switch only swaps which grid is visible.
    private val gridHost = FrameLayout(context)
    private val recentGrid = newGrid()
    private var recentGridStale = true
    private val favoritesGrid = newGrid()
    private var favoritesGridStale = true
    private val categoryGrids = HashMap<EmojiCategory, GridLayout>()
    
    // What each cached category grid currently displays - the guard that lets tab switches and chip
    // taps skip fillGrid when the desired list is already on screen (cell reuse otherwise keeps a
    // refill cheap, but the skip keeps re-selection free of any work at all, the PR-30 shape).
    private val categoryGridContents = HashMap<EmojiCategory, List<String>>()
    private var shownGrid: GridLayout? = null
    
    // Detached cells kept for reuse when a grid shrinks (the recent tab), so refills create no new views.
    private val spareCells = ArrayList<TextView>()
    
    // True from ACTION_DOWN until the gesture ends; see fillGrid.
    private var touchActive = false
    
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            touchActive = true
        }
        try {
            return super.dispatchTouchEvent(ev)
        } finally {
            if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) {
                touchActive = false
            }
        }
    }
    
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        touchActive = false
    }
    
    private val cellClickListener = View.OnClickListener { cell ->
        (cell.tag as? String)?.let { onEmojiSelectedListener?.onEmojiSelected(it) }
    }
    
    init {
        orientation = VERTICAL
        setBackgroundColor(skin.emojiPanelBackground)
        
        val tabScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(TAB_BAR_HEIGHT_DP))
            addView(tabBar)
        }
        addView(tabScroll)
        
        chipScroll.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(CHIP_BAR_HEIGHT_DP))
        addView(chipScroll)
        
        val gridScroll = ScrollView(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(GRID_HEIGHT_DP))
            addView(gridHost)
        }
        addView(gridScroll)
        gridHost.addView(recentGrid)
        gridHost.addView(favoritesGrid)
        
        rebuildTabs()
    }
    
    /** Re-colours the panel, its tabs and its chips from [newSkin] (the emoji grid itself has no colours). */
    fun applySkin(newSkin: Skin) {
        skin = newSkin
        setBackgroundColor(newSkin.emojiPanelBackground)
        for (i in 0 until tabBar.childCount) {
            val tab = tabBar.getChildAt(i) as? TextView ?: continue
            tab.setTextColor(newSkin.emojiTabText)
            if (tab.background != null) {
                tab.background = framedTabBackground()
            }
        }
        for (i in 0 until chipBar.childCount) {
            val chip = chipBar.getChildAt(i) as? TextView ?: continue
            chip.setTextColor(newSkin.emojiTabText)
            chip.background = if (chip.tag == (selectedSubgroup ?: ALL_CHIP_TAG)) framedTabBackground() else null
        }
        // D-665: favorited cells' tint carries the skin palette - rebuild every attached tint.
        retintAttachedCells()
    }
    
    /**
     * Updates the recent/frequently-used emoji shown on the recent tab (MRU).
     * 
     * @param recents the current recent-emoji list, most recent first
     */
    fun setRecentEmojis(recents: List<String>) {
        if (recents == recentEmojis) {
            return
        }
        recentEmojis = recents
        recentGridStale = true
        if (selectedCategory == null) {
            selectTab(null)
        }
    }
    
    private fun rebuildTabs() {
        tabBar.removeAllViews()
        // D-318: search is an action, not a category tab like everything else in this bar - framed with a
        // visible button border so it reads as "tap to search", not as one more grid to select. D-472: the
        // back button that used to sit ahead of it here (also framed) moved into the extra row instead.
        tabBar.addView(tabButton(SEARCH_ICON, framed = true) { onSearchListener?.onSearchRequested() })
        tabBar.addView(tabButton(RECENT_ICON) { selectTab(null) })
        // D-665: the favorites tab sits beside "recent" and exists only while favorites do (the
        // zero-strings rule - an empty favorites tab would need an empty-state string).
        val favoritesTabButton = tabButton(FAVORITES_ICON) { selectFavoritesTab() }
        favoritesTab = favoritesTabButton
        favoritesTabButton.visibility = if (favorites.isEmpty()) View.GONE else View.VISIBLE
        tabBar.addView(favoritesTabButton)
        for (category in EmojiCategory.entries) {
            tabBar.addView(tabButton(category.icon) { selectTab(category) })
        }
        selectTab(selectedCategory)
    }
    
    private fun selectTab(category: EmojiCategory?) {
        val start = SystemClock.uptimeMillis()
        val built = category != null && category !in categoryGrids
        selectTabNow(category)
        // Gated like every per-interaction diagnostic (merge adaptation): a raw Log.d here would hit
        // release builds' logcat on every tab tap; DiagnosticLog.active keeps it behind the recording
        // toggle, mirroring AdaptKeyboardView's own per-event logging.
        if (DiagnosticLog.active) {
            Log.d(TAG, "selectTab: ${category ?: "RECENT"} built=$built tookMs=${SystemClock.uptimeMillis() - start}")
        }
    }
    
    private fun selectTabNow(category: EmojiCategory?) {
        selectedCategory = category
        favoritesSelected = false
        // D-664: a category tab tap is always a reset to the flat list - chip selection is momentary
        // view state (never persisted, D-301), and re-selecting the tab is the documented way back.
        selectedSubgroup = null
        val grid = if (category == null) {
            chipBar.removeAllViews()
            chipScroll.visibility = GONE
            if (recentGridStale) {
                fillGrid(recentGrid, recentEmojis)
                recentGridStale = false
            }
            recentGrid
        } else {
            rebuildChips(category)
            showInGrid(category)
        }
        if (grid !== shownGrid) {
            shownGrid?.visibility = View.GONE
            grid.visibility = View.VISIBLE
            shownGrid = grid
        }
    }
    
    /** D-665: the favorites tab was tapped - shows the favorites grid (newest first). Never reached
     * with an empty list: the tab is hidden while favorites are empty, and the setter falls back to
     * the recent tab when the last favorite is removed mid-view. */
    private fun selectFavoritesTab() {
        selectedCategory = null
        favoritesSelected = true
        selectedSubgroup = null
        chipBar.removeAllViews()
        chipScroll.visibility = GONE
        if (favoritesGridStale) {
            fillGrid(favoritesGrid, favorites)
            favoritesGridStale = false
        }
        if (favoritesGrid !== shownGrid) {
            shownGrid?.visibility = View.GONE
            favoritesGrid.visibility = View.VISIBLE
            shownGrid = favoritesGrid
        }
    }
    
    /** Builds the chip row for [category]: the "all" chip (the category's own icon) plus one
     * emoji-glyph chip per subgroup block. Hidden unless there is more than one block. */
    private fun rebuildChips(category: EmojiCategory) {
        chipBar.removeAllViews()
        val blocks = dataset.subgroupBlocks[category] ?: emptyList()
        if (blocks.size < 2) {
            chipScroll.visibility = GONE
            return
        }
        chipBar.addView(chipButton(category.icon, ALL_CHIP_TAG) { selectSubgroup(null) })
        for (block in blocks) {
            chipBar.addView(chipButton(block.representative, block.subgroupId) { selectSubgroup(block.subgroupId) })
        }
        refreshChipSelection()
        chipScroll.visibility = VISIBLE
    }
    
    /** D-664: refills the shown category's grid with [subgroupId]'s block slice, or the flat list
     * for null ("all"). Chips only exist while a category tab is shown, so the grid is cached. */
    private fun selectSubgroup(subgroupId: String?) {
        val category = selectedCategory ?: return
        selectedSubgroup = subgroupId
        refreshChipSelection()
        showInGrid(category)
    }
    
    /** The category's cached grid, refilled only when its current content differs from what the
     * chip/tab state now asks for. */
    private fun showInGrid(category: EmojiCategory): GridLayout {
        val grid = categoryGrids.getOrPut(category) {
            newGrid().also { gridHost.addView(it) }
        }
        val desired = desiredContent(category)
        if (categoryGridContents[category] != desired) {
            fillGrid(grid, desired)
            categoryGridContents[category] = desired
        }
        return grid
    }
    
    private fun desiredContent(category: EmojiCategory): List<String> {
        val flat = dataset.byCategory[category] ?: emptyList()
        if (selectedSubgroup == null) {
            return flat
        }
        return dataset.subgroupBlocks[category]
            ?.firstOrNull { it.subgroupId == selectedSubgroup }
            ?.emoji
            ?: flat
    }
    
    private fun refreshChipSelection() {
        val selected = selectedSubgroup ?: ALL_CHIP_TAG
        for (i in 0 until chipBar.childCount) {
            val chip = chipBar.getChildAt(i) as? TextView ?: continue
            chip.background = if (chip.tag == selected) framedTabBackground() else null
        }
    }
    
    private fun chipButton(glyph: String, chipTag: String, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = glyph
            tag = chipTag
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, CHIP_TEXT_SIZE_SP)
            setTextColor(skin.emojiTabText)
            setPadding(dp(CHIP_PADDING_DP), 0, dp(CHIP_PADDING_DP), 0)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT).apply {
                setMargins(dp(CHIP_MARGIN_DP), 0, dp(CHIP_MARGIN_DP), 0)
            }
            isClickable = true
            setOnClickListener { onClick() }
        }
    }
    
    private fun dropCategoryGrids() {
        for (grid in categoryGrids.values) {
            gridHost.removeView(grid)
            if (grid === shownGrid) {
                shownGrid = null
            }
        }
        categoryGrids.clear()
        categoryGridContents.clear()
    }
    
    private fun newGrid(): GridLayout {
        return GridLayout(context).apply {
            columnCount = GRID_COLUMNS
            visibility = View.GONE
        }
    }
    
    /** Shows [emoji] in [grid], reusing its existing cells and only touching cells whose emoji changed. */
    private fun fillGrid(grid: GridLayout, emoji: List<String>) {
        while (grid.childCount > emoji.size) {
            val cell = grid.getChildAt(grid.childCount - 1) as TextView
            grid.removeViewAt(grid.childCount - 1)
            spareCells.add(cell)
        }
        for ((index, item) in emoji.withIndex()) {
            if (index < grid.childCount) {
                val cell = grid.getChildAt(index) as TextView
                if (cell.tag == item) {
                    continue
                }
                if (touchActive) {
                    // A finger may be on this cell: swap in another cell instead of relabelling it, so the
                    // removal cancels that touch (as the old full rebuild did) and no other emoji is sent.
                    grid.removeViewAt(index)
                    val fresh = spareCells.removeLastOrNull() ?: emojiCell()
                    spareCells.add(cell)
                    fresh.text = item
                    fresh.tag = item
                    applyFavoriteTint(fresh)
                    grid.addView(fresh, index)
                } else {
                    cell.text = item
                    cell.tag = item
                    applyFavoriteTint(cell)
                }
            } else {
                val cell = spareCells.removeLastOrNull() ?: emojiCell()
                cell.text = item
                cell.tag = item
                applyFavoriteTint(cell)
                grid.addView(cell)
            }
        }
    }
    
    /** D-665: the favourited/unfavourited look is a subtle fill from the skin palette - the tint is
     * the whole badge (no overlay, no second view per cell). The tint depends only on the tag, so
     * fillGrid applies it exactly where a cell's emoji changed; the skip path keeps its background. */
    private fun applyFavoriteTint(cell: TextView) {
        cell.background = if (cell.tag in favoriteSet) favoriteCellBackground() else null
    }
    
    private fun retintAttachedCells() {
        for (grid in listOf(recentGrid, favoritesGrid) + categoryGrids.values) {
            for (i in 0 until grid.childCount) {
                val cell = grid.getChildAt(i) as? TextView ?: continue
                applyFavoriteTint(cell)
            }
        }
    }
    
    private fun favoriteCellBackground(): GradientDrawable {
        return GradientDrawable().apply {
            setColor(skin.emojiFramedTabFill)
            cornerRadius = dp(skin.buttonCornerRadiusDp.toInt()).toFloat()
        }
    }
    
    private fun emojiCell(): TextView {
        return TextView(context).apply {
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, EMOJI_TEXT_SIZE_SP)
            layoutParams = GridLayout.LayoutParams().apply {
                width = dp(CELL_SIZE_DP)
                height = dp(CELL_SIZE_DP)
            }
            isClickable = true
            setOnClickListener(cellClickListener)
            // D-665: long-press toggles the favorite mark and consumes the gesture - the commit
            // click can never follow it. The haptic is the host's deliberate-selection cue (the
            // service fires its CORRECTION-tier vibration in the toggle handler), not the view's.
            setOnLongClickListener { cell ->
                (cell.tag as? String)?.let { onFavoriteToggleListener?.onFavoriteToggleRequested(it) }
                true
            }
        }
    }
    
    /** The emoji currently laid out in the visible grid, in order - for tests. */
    @VisibleForTesting
    internal fun visibleGridEmoji(): List<String> {
        val grid = shownGrid ?: return emptyList()
        return (0 until grid.childCount).map { grid.getChildAt(it).tag as String }
    }
    
    /** Selects [category]'s tab (null = recent), as a tab tap would - for tests. */
    @VisibleForTesting
    internal fun selectTabForTest(category: EmojiCategory?) = selectTab(category)
    
    /** Selects the favorites tab, as a tab tap would - for tests. */
    @VisibleForTesting
    internal fun selectFavoritesTabForTest() = selectFavoritesTab()
    
    /** The favorites tab's visibility - for tests. */
    @VisibleForTesting
    internal fun favoritesTabVisibleForTest(): Boolean = favoritesTab?.visibility == View.VISIBLE
    
    /** Selects [subgroupId]'s chip on the shown category tab (null = "all"), as a chip tap would - for tests. */
    @VisibleForTesting
    internal fun selectSubgroupForTest(subgroupId: String?) = selectSubgroup(subgroupId)
    
    /** The chip row's visibility, for tests. */
    @VisibleForTesting
    internal fun chipsVisibleForTest(): Boolean = chipScroll.visibility == VISIBLE
    
    /** The chip row's glyph tags in order ("" is the "all" chip), for tests. */
    @VisibleForTesting
    internal fun chipTagsForTest(): List<String> {
        return (0 until chipBar.childCount).mapNotNull { chipBar.getChildAt(it) as? TextView }.map { it.tag as String }
    }
    
    /** The number of grid cells currently attached across all tabs - for tests. */
    @VisibleForTesting
    internal fun attachedCellCount(): Int = recentGrid.childCount + categoryGrids.values.sumOf { it.childCount }
    
    /**
     * @param framed D-318: draws a rounded, bordered button frame around the glyph (back/search) instead of
     *        the plain unadorned label every ordinary category/recent tab keeps, so the two action icons
     *        read as buttons rather than one more tab to select.
     */
    private fun tabButton(icon: String, framed: Boolean = false, onClick: () -> Unit): View {
        return TextView(context).apply {
            text = icon
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, TAB_TEXT_SIZE_SP)
            setTextColor(skin.emojiTabText)
            setPadding(dp(TAB_PADDING_DP), 0, dp(TAB_PADDING_DP), 0)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT).apply {
                if (framed) {
                    val margin = dp(FRAMED_TAB_MARGIN_DP)
                    setMargins(margin, margin, margin, margin)
                }
            }
            isClickable = true
            setOnClickListener { onClick() }
            if (framed) {
                background = framedTabBackground()
            }
        }
    }
    
    private fun framedTabBackground(): GradientDrawable {
        return GradientDrawable().apply {
            setColor(skin.emojiFramedTabFill)
            setStroke(dp(FRAMED_TAB_STROKE_DP), skin.emojiFramedTabStroke)
            cornerRadius = dp(skin.buttonCornerRadiusDp.toInt()).toFloat()
        }
    }
    
    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
    
    companion object {
        
        private const val TAG = "AdaptKeyEmoji"
        private const val GRID_COLUMNS = 7
        private const val TAB_BAR_HEIGHT_DP = 44
        private const val CHIP_BAR_HEIGHT_DP = 30
        private const val GRID_HEIGHT_DP = 186
        private const val CELL_SIZE_DP = 40
        private const val TAB_PADDING_DP = 10
        private const val CHIP_PADDING_DP = 8
        private const val CHIP_MARGIN_DP = 2
        private const val FRAMED_TAB_MARGIN_DP = 5
        private const val FRAMED_TAB_STROKE_DP = 1
        private const val EMOJI_TEXT_SIZE_SP = 22f
        private const val TAB_TEXT_SIZE_SP = 18f
        private const val CHIP_TEXT_SIZE_SP = 17f
        private const val SEARCH_ICON = "🔍"
        private const val RECENT_ICON = "🕐"
        // D-665: 🌟, not the plan's ⭐ - that glyph became the SYMBOLS tab icon in D-664, and two
        // tabs with the same glyph would read as one tab too many.
        private const val FAVORITES_ICON = "🌟"
        
        /** The "all" chip's tag (shows the category's flat list) - never a real subgroup id. */
        private const val ALL_CHIP_TAG = ""
    }
}
