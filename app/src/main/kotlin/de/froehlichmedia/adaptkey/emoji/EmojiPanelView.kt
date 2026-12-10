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
 * app-side support needed) and for finalising any in-progress composing token first, exactly like a
 * delimiter. A dedicated "recent" tab shows the most recently used emoji (MRU, see [RecentEmojis]).
 * 
 * D-472: the panel's own former "return to keyboard" tab moved into the extra row
 * ([de.froehlichmedia.adaptkey.keyboard.ExtraRowView]), which doubles the emoji button's own slot
 * into that return button while this panel is showing - see [de.froehlichmedia.adaptkey.AdaptKeyService]'s
 * `setSurface()`. This view itself no longer offers a way back on its own.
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
    
    var onEmojiSelectedListener: OnEmojiSelectedListener? = null
    
    var onSearchListener: OnSearchListener? = null
    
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
    
    private var skin: Skin = SkinResolver.original(context)
    
    // null selects the "recent" tab.
    private var selectedCategory: EmojiCategory? = null
    
    private val tabBar = LinearLayout(context).apply {
        orientation = HORIZONTAL
    }
    
    // Each tab's grid is built once and kept; a tab switch only swaps which grid is visible.
    private val gridHost = FrameLayout(context)
    private val recentGrid = newGrid()
    private var recentGridStale = true
    private val categoryGrids = HashMap<EmojiCategory, GridLayout>()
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
        
        val gridScroll = ScrollView(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(GRID_HEIGHT_DP))
            addView(gridHost)
        }
        addView(gridScroll)
        gridHost.addView(recentGrid)
        
        rebuildTabs()
    }
    
    /** Re-colours the panel and its tabs from [newSkin] (the emoji grid itself has no colours). */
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
        val grid = if (category == null) {
            if (recentGridStale) {
                fillGrid(recentGrid, recentEmojis)
                recentGridStale = false
            }
            recentGrid
        } else {
            categoryGrids.getOrPut(category) {
                newGrid().also { grid ->
                    fillGrid(grid, dataset.byCategory[category] ?: emptyList())
                    gridHost.addView(grid)
                }
            }
        }
        if (grid !== shownGrid) {
            shownGrid?.visibility = View.GONE
            grid.visibility = View.VISIBLE
            shownGrid = grid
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
                    grid.addView(fresh, index)
                } else {
                    cell.text = item
                    cell.tag = item
                }
            } else {
                val cell = spareCells.removeLastOrNull() ?: emojiCell()
                cell.text = item
                cell.tag = item
                grid.addView(cell)
            }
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
        private const val GRID_HEIGHT_DP = 216
        private const val CELL_SIZE_DP = 40
        private const val TAB_PADDING_DP = 10
        private const val FRAMED_TAB_MARGIN_DP = 5
        private const val FRAMED_TAB_STROKE_DP = 1
        private const val EMOJI_TEXT_SIZE_SP = 22f
        private const val TAB_TEXT_SIZE_SP = 18f
        private const val SEARCH_ICON = "🔍"
        private const val RECENT_ICON = "🕐"
    }
}
