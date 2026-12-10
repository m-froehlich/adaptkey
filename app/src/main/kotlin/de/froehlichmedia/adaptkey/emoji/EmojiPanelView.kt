// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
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
            field = value
            rebuildTabs()
        }
    
    private var recentEmojis: List<String> = emptyList()
    
    private var skin: Skin = SkinResolver.original(context)
    
    // null selects the "recent" tab.
    private var selectedCategory: EmojiCategory? = null
    
    private val tabBar = LinearLayout(context).apply {
        orientation = HORIZONTAL
    }
    
    private val gridContainer = GridLayout(context).apply {
        columnCount = GRID_COLUMNS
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
            addView(gridContainer)
        }
        addView(gridScroll)
        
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
        recentEmojis = recents
        if (selectedCategory == null) {
            showGrid(recentEmojis)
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
        selectedCategory = category
        val emoji = if (category == null) recentEmojis else dataset.byCategory[category] ?: emptyList()
        showGrid(emoji)
    }
    
    private fun showGrid(emoji: List<String>) {
        gridContainer.removeAllViews()
        for (item in emoji) {
            gridContainer.addView(emojiCell(item))
        }
    }
    
    private fun emojiCell(emoji: String): View {
        return TextView(context).apply {
            text = emoji
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, EMOJI_TEXT_SIZE_SP)
            layoutParams = GridLayout.LayoutParams().apply {
                width = dp(CELL_SIZE_DP)
                height = dp(CELL_SIZE_DP)
            }
            isClickable = true
            setOnClickListener { onEmojiSelectedListener?.onEmojiSelected(emoji) }
        }
    }
    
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
