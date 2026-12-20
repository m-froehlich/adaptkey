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
 * a delimiter. D-666: the panel opens on the favorites tab ([showFavoritesTab], called by the host
 * on every open), the favorites tab is a permanent member of the bar, and the one selected tab
 * wears the framed-tab fill - the search tab keeps its own permanent frame (D-318), it is an
 * action, never a selection.
 *
 * D-472: the panel's own former "return to keyboard" tab moved into the extra row
 * ([de.froehlichmedia.adaptkey.keyboard.ExtraRowView]), which doubles the emoji button's own slot
 * into that return button while this panel is showing - see [de.froehlichmedia.adaptkey.AdaptKeyService]'s
 * `setSurface()`. This view itself no longer offers a way back on its own.
 *
 * D-664: the dataset is the full RGI set (~3,963 emoji, incl. all skin-tone/keycap/ZWJ/flag
 * sequences). Its subgroup blocks were D-664's per-category chip row; the device feedback to the
 * reorg round removed that mechanism completely (§8 of the reorg round): every category tab shows
 * exactly its full list - the model's [EmojiDataset.subgroupBlocks] stays (builder validation
 * output), only every panel consumption is gone.
 *
 * D-666: the one second row left is PEOPLE_BODY's skin-tone switcher - six chips (the plain hand
 * plus the five tone-hand glyphs), and the tab's grid shows the category's deduplicated base
 * emoji (2,430 -> 402 on the real dataset, every emoji exactly once, dataset order preserved). A
 * tone selection only ever swaps the visible cell texts (`fillGrid`'s in-place relabel - cell
 * count and order stay, so the scroll position is stable by construction); the committed emoji is
 * the shown variant. The chosen tone persists device-locally via [FavoriteEmojiStore]'s tone key
 * (host-side). The row reads as a control strip (§8 variant A): a solid `modifierKeyBackground`
 * field behind it and the inactive glyphs dimmed to the `keyHint` colour - bright = active, dark
 * = switchable; the selected tone keeps its frame.
 *
 * Thin Android glue over the pure [EmojiDataset] / [FavoriteEmojis]; left to instrumented tests.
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
    
    /** D-666: a long-press in the favorites grid asked to delete [emoji] from the favorites - the host
     * owns the removal flow (the confirmation chip) and pushes the updated list back via [favorites].
     * The gesture is consumed: it never commits the emoji. Only favorites-grid cells carry the
     * long-press - category cells are plain tap targets. */
    fun interface OnFavoriteDeleteListener {
        
        fun onFavoriteDeleteRequested(emoji: String)
    }
    
    /** D-666: a tone chip was tapped in the PEOPLE_BODY tab - the host persists the index
     * (device-local, the store's tone key) and pushes it back via [tone]. */
    fun interface OnToneSelectedListener {
        
        fun onToneSelected(tone: Int)
    }
    
    /** D-666: a tab switch happened - the host discards any armed bar takeover (the favorites
     * delete confirmation) that belonged to the tab just left. Not fired for the programmatic
     * [showFavoritesTab] open - only for genuine user tab taps. */
    fun interface OnTabSwitchListener {
        
        fun onTabSwitched()
    }
    
    var onEmojiSelectedListener: OnEmojiSelectedListener? = null
    
    var onSearchListener: OnSearchListener? = null
    
    var onFavoriteDeleteListener: OnFavoriteDeleteListener? = null
    
    var onToneSelectedListener: OnToneSelectedListener? = null
    
    var onTabSwitchListener: OnTabSwitchListener? = null
    
    /** The bundled dataset (L-03); defaults to empty until [EmojiDatasetLoader] hands one in. */
    var dataset: EmojiDataset = EmojiDataset.EMPTY
        set(value) {
            if (field == value) {
                return
            }
            field = value
            dropCategoryGrids()
            peopleBases = null
            toneIndex = null
            selectTab(selectedCategory)
        }
    
    /**
     * D-666: the persisted favorites (the visible entries in ranking order, pushed by the host).
     * The favorites tab is a permanent member of the tab bar - an empty list simply shows an
     * empty grid (the seed covers the fresh-install state).
     */
    var favorites: List<String> = emptyList()
        set(value) {
            if (field == value) {
                return
            }
            field = value
            favoriteSet = value.toHashSet()
            favoritesGridStale = true
            if (selectedCategory == null) {
                selectTab(null)
            }
            retintAttachedCells()
        }
    
    private var favoriteSet: Set<String> = emptySet()
    
    /**
     * D-666: the remembered skin tone (0 = the base forms, 1..5 = the tone variants). Only ever
     * affects the PEOPLE_BODY grid, and only its cell texts - never the cell count or order.
     */
    var tone: Int = 0
        set(value) {
            val clamped = value.coerceIn(MIN_TONE, MAX_TONE)
            if (field == clamped) {
                return
            }
            field = clamped
            if (selectedCategory == EmojiCategory.PEOPLE_BODY) {
                refreshChipSelection()
                showInGrid(EmojiCategory.PEOPLE_BODY)
            } else {
                refreshChipSelection()
            }
        }
    
    private var skin: Skin = SkinResolver.original(context)
    
    // null selects the favorites tab (D-666); a category selects its own tab.
    private var selectedCategory: EmojiCategory? = null
    
    private val tabBar = LinearLayout(context).apply {
        orientation = HORIZONTAL
    }
    
    // D-666: the PEOPLE_BODY tone switcher - the only second row the panel has (§8 removed the
    // D-664 subgroup chips everywhere). The scroll host is the field added to the panel (height
    // in init), its solid skin field rides applySkin.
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
    private val favoritesGrid = newGrid()
    private var favoritesGridStale = true
    private val categoryGrids = HashMap<EmojiCategory, GridLayout>()
    
    // What each cached category grid currently displays - the guard that lets tab switches, chip
    // taps and tone changes skip fillGrid when the desired list is already on screen (cell reuse
    // otherwise keeps a refill cheap, but the skip keeps re-selection free of any work at all,
    // the PR-30 shape).
    private val categoryGridContents = HashMap<EmojiCategory, List<String>>()
    private var shownGrid: GridLayout? = null
    
    // D-666: the deduplicated PEOPLE_BODY base list and the tone-variant index, both derived from
    // the dataset once (rebuilt on dataset swap). The index maps a tone+FE0F-stripped key to its
    // exactly-five tone entries; keys with any other tone count (the two-hand ZWJ families) have
    // no unique per-tone variant and never re-tone.
    private var peopleBases: List<String>? = null
    private var toneIndex: Map<String, List<String>>? = null
    
    // Detached cells kept for reuse when a grid shrinks (the favorites tab), so refills create no new views.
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
    
    // D-666: the favorites grid's long-press - asks the host for the removal and consumes the
    // gesture, so the commit click can never follow it. Set (and cleared) per cell in fillGrid,
    // because the spare-cell pool is shared across grids: a reused cell must land with the right
    // gesture set for the grid it joins.
    private val favoriteDeleteListener = View.OnLongClickListener { cell ->
        (cell.tag as? String)?.let { onFavoriteDeleteListener?.onFavoriteDeleteRequested(it) }
        true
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
        // D-666 §8 variant A: the tone row reads as a control strip - its own solid field from the
        // skin, kept in step by applySkin.
        chipScroll.setBackgroundColor(skin.modifierKeyBackground)
        addView(chipScroll)
        
        val gridScroll = ScrollView(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(GRID_HEIGHT_DP))
            addView(gridHost)
        }
        addView(gridScroll)
        gridHost.addView(favoritesGrid)
        
        rebuildTabs()
    }
    
    /** Re-colours the panel, its tabs and its chips from [newSkin] (the emoji grid itself has no colours). */
    fun applySkin(newSkin: Skin) {
        skin = newSkin
        setBackgroundColor(newSkin.emojiPanelBackground)
        refreshTabFrames()
        // D-666 §8 variant A: the tone row's own solid field (the control-strip semantics) rides
        // the skin like every colour, and the chips' dimmed/selected split re-derives with it.
        chipScroll.setBackgroundColor(newSkin.modifierKeyBackground)
        refreshChipSelection()
        // D-665: favorited cells' tint carries the skin palette - rebuild every attached tint.
        retintAttachedCells()
    }
    
    /**
     * D-666: shows the favorites tab - what the host calls on every panel open ("the panel opens
     * on favorites, every time"), and what the favorites tab's own tap runs.
     */
    fun showFavoritesTab() {
        selectTab(null)
    }
    
    private fun rebuildTabs() {
        tabBar.removeAllViews()
        // D-666 §8: the search tab is a plain tab again - its D-318 permanent frame deliberately
        // reversed, because the selected frame is now the bar's one emphasis signal and a second,
        // always-on frame right beside it read as "another selected category". D-472: the back
        // button that used to sit ahead of it (also framed, back then) moved into the extra row.
        tabBar.addView(tabButton(SEARCH_ICON, SEARCH_TAB_KEY) { onSearchListener?.onSearchRequested() })
        // D-666: the favorites tab is a permanent member of the bar (the seed covers the empty state).
        tabBar.addView(tabButton(FAVORITES_ICON, FAVORITES_TAB_KEY) { selectTab(null) })
        for (category in EmojiCategory.entries) {
            tabBar.addView(tabButton(category.icon, category.name) { selectTab(category) })
        }
        refreshTabFrames()
        selectTab(selectedCategory)
    }
    
    /**
     * D-666: the selected tab wears the framed-tab fill (frame + fill, the D-644 pair) - the
     * one place a "which tab am I on" answer is drawn, and the bar's ONLY emphasis signal since
     * the D-318 search frame's deliberate reversal (§8).
     */
    private fun refreshTabFrames() {
        val selected = selectedCategory?.name ?: FAVORITES_TAB_KEY
        for (i in 0 until tabBar.childCount) {
            val tab = tabBar.getChildAt(i) as? TextView ?: continue
            tab.background = if (tab.tag as? String == selected) framedTabBackground() else null
        }
    }
    
    private fun selectTab(category: EmojiCategory?) {
        val start = SystemClock.uptimeMillis()
        val built = category != null && category !in categoryGrids
        selectTabNow(category)
        // Gated like every per-interaction diagnostic (merge adaptation): a raw Log.d here would hit
        // release builds' logcat on every tab tap; DiagnosticLog.active keeps it behind the recording
        // toggle, mirroring AdaptKeyboardView's own per-event logging.
        if (DiagnosticLog.active) {
            Log.d(TAG, "selectTab: ${category ?: "FAVORITES"} built=$built tookMs=${SystemClock.uptimeMillis() - start}")
        }
    }
    
    private fun selectTabNow(category: EmojiCategory?) {
        selectedCategory = category
        refreshTabFrames()
        val grid = if (category == null) {
            chipBar.removeAllViews()
            chipScroll.visibility = GONE
            if (favoritesGridStale) {
                fillGrid(favoritesGrid, favorites)
                favoritesGridStale = false
            }
            favoritesGrid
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
    
    /** Builds the chip row for [category]: the tone switcher on PEOPLE_BODY - and nothing
     * anywhere else (D-666 §8: the D-664 subgroup chips are gone completely, "es reicht
     * vollkommen die eine Seite pro Kategorie"; the model keeps its blocks, the panel no longer
     * consumes them). A second row that switches the DISPLAY COLOUR is not a list slice. */
    private fun rebuildChips(category: EmojiCategory) {
        chipBar.removeAllViews()
        if (category != EmojiCategory.PEOPLE_BODY) {
            chipScroll.visibility = GONE
            return
        }
        TONE_CHIP_GLYPHS.forEachIndexed { index, glyph ->
            chipBar.addView(chipButton(glyph, TONE_CHIP_TAG_PREFIX + index) { selectTone(index) })
        }
        refreshChipSelection()
        chipScroll.visibility = VISIBLE
    }
    
    /** D-666: a tone chip tap - the switcher's whole semantics live in [tone]'s setter (the grid
     * re-tones in place); the listener only lets the host persist the choice. */
    private fun selectTone(value: Int) {
        tone = value
        onToneSelectedListener?.onToneSelected(value)
    }
    
    /** The category's cached grid, refilled only when its current content differs from what the
     * tab/tone state now asks for. */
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
        if (category == EmojiCategory.PEOPLE_BODY) {
            val bases = peopleBaseList()
            if (tone in 1..MAX_TONE) {
                return bases.map { tonedVariant(it, tone) ?: it }
            }
            return bases
        }
        // §8: no subgroup slices - every category tab shows exactly its full dataset list.
        return dataset.byCategory[category] ?: emptyList()
    }
    
    /**
     * D-666: the PEOPLE_BODY grid's content - the category's emoji deduplicated to one cell per
     * tone family (2,430 -> 402 on the real dataset, every emoji exactly once at any tone, dataset
     * order preserved: the file keeps every base immediately ahead of its tone variants, so the
     * first occurrence per key is the base). The key strips the tone modifiers AND FE0F - the same
     * key the tone index uses - because the FE0F-quirk class's toned forms (🖐🏻, no FE0F in RGI)
     * must join their FE0F base's cell (🖐️) instead of becoming cells of their own: the switcher,
     * not the grid, is where those variants live. (The plan's raw facts counted 419 distinct
     * tone-stripped keys, which double-counts exactly those 17 quirk bases - once per family and
     * again inside the tone-less band.)
     */
    private fun peopleBaseList(): List<String> {
        peopleBases?.let { return it }
        val bases = (dataset.byCategory[EmojiCategory.PEOPLE_BODY] ?: emptyList()).distinctBy(::toneKey)
        peopleBases = bases
        return bases
    }
    
    /**
     * D-666: the tone-variant index over PEOPLE_BODY - key = the emoji stripped of its tone
     * modifiers AND FE0F, value = the key's exactly-five tone entries (null for keys with any
     * other tone count: the two-hand ZWJ families - handshakes, people-holding-hands, couples -
     * have 20/25 tone combinations and no unique per-tone form, so their cells never re-tone).
     */
    private fun toneVariantIndex(): Map<String, List<String>> {
        toneIndex?.let { return it }
        val groups = LinkedHashMap<String, MutableList<String>>()
        for (emoji in dataset.byCategory[EmojiCategory.PEOPLE_BODY] ?: emptyList()) {
            groups.getOrPut(toneKey(emoji)) { ArrayList() }.add(emoji)
        }
        val index = groups
            .mapValues { (_, group) -> group.filter(::hasToneModifier) }
            .filterValues { it.size == MAX_TONE }
        toneIndex = index
        return index
    }
    
    /** The toned variant of [base] for 1..5, or null when the base has no unique variant for it. */
    private fun tonedVariant(base: String, tone: Int): String? {
        return toneVariantIndex()[toneKey(base)]?.getOrNull(tone - 1)
    }
    
    private fun refreshChipSelection() {
        val selected = selectedChipTag()
        for (i in 0 until chipBar.childCount) {
            val chip = chipBar.getChildAt(i) as? TextView ?: continue
            val isSelected = chip.tag == selected
            chip.background = if (isSelected) framedTabBackground() else null
            // D-666 §8 variant A: "hell = aktiv, dunkel = umschaltbar" - the inactive tone glyphs
            // sit dimmed in the hint colour, the selected one stays bright behind its frame.
            chip.setTextColor(if (isSelected) skin.emojiTabText else skin.keyHint)
        }
    }
    
    /** The chip tag the shown tab currently considers selected - the tone index on PEOPLE_BODY,
     * nothing anywhere else (no subgroup chips remain, §8). */
    private fun selectedChipTag(): String? {
        return if (selectedCategory == EmojiCategory.PEOPLE_BODY) TONE_CHIP_TAG_PREFIX + tone else null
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
        val inFavoritesGrid = grid === favoritesGrid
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
                    bindCell(fresh, item, inFavoritesGrid)
                    grid.addView(fresh, index)
                } else {
                    bindCell(cell, item, inFavoritesGrid)
                }
            } else {
                val cell = spareCells.removeLastOrNull() ?: emojiCell()
                bindCell(cell, item, inFavoritesGrid)
                grid.addView(cell)
            }
        }
    }
    
    /** Labels [cell] with [emoji] and arms it with the right gesture for [inFavoritesGrid] (the
     * delete long-press) - the shared spare-cell pool makes both the gesture and the tint a
     * per-assignment decision, never a per-view one. */
    private fun bindCell(cell: TextView, emoji: String, inFavoritesGrid: Boolean) {
        cell.text = emoji
        cell.tag = emoji
        cell.setOnLongClickListener(if (inFavoritesGrid) favoriteDeleteListener else null)
        applyFavoriteTint(cell, inFavoritesGrid)
    }
    
    /**
     * D-665: the favourited look is a subtle fill from the skin palette - the tint is the whole
     * badge (no overlay, no second view per cell), the "is favorited" signal in the CATEGORY grids.
     * D-666 §8: the favorites grid itself carries no tints any more - every cell there is a
     * favorite by definition, so the mark is pure information noise on that page (and with the
     * old toggle gone, a never-tinted favorites grid also matches the store's one-way flow).
     * The tint depends only on the tag and the grid, so fillGrid applies it exactly where a
     * cell's emoji changed; the skip path keeps its background.
     */
    private fun applyFavoriteTint(cell: TextView, inFavoritesGrid: Boolean) {
        cell.background = if (!inFavoritesGrid && cell.tag in favoriteSet) favoriteCellBackground() else null
    }
    
    private fun retintAttachedCells() {
        // The favorites grid passes true: its cells never tint (see applyFavoriteTint).
        for ((grid, inFavorites) in (listOf(favoritesGrid to true) + categoryGrids.values.map { it to false })) {
            for (i in 0 until grid.childCount) {
                val cell = grid.getChildAt(i) as? TextView ?: continue
                applyFavoriteTint(cell, inFavorites)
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
        }
    }
    
    /** The emoji currently laid out in the visible grid, in order - for tests. */
    @VisibleForTesting
    internal fun visibleGridEmoji(): List<String> {
        val grid = shownGrid ?: return emptyList()
        return (0 until grid.childCount).map { grid.getChildAt(it).tag as String }
    }
    
    /** Selects [category]'s tab (null = favorites), as a tab tap would - for tests. */
    @VisibleForTesting
    internal fun selectTabForTest(category: EmojiCategory?) = selectTab(category)
    
    /** The tab bar's button glyphs in order - for tests. */
    @VisibleForTesting
    internal fun tabGlyphsForTest(): List<String> {
        return (0 until tabBar.childCount).map { (tabBar.getChildAt(it) as TextView).text.toString() }
    }
    
    /** The framed tab keys, in bar order - for tests. */
    @VisibleForTesting
    internal fun framedTabKeysForTest(): List<String> {
        return (0 until tabBar.childCount)
            .mapNotNull { tabBar.getChildAt(it) as? TextView }
            .filter { it.background != null }
            .mapNotNull { it.tag as? String }
    }
    
    /** The chip row's visibility, for tests. */
    @VisibleForTesting
    internal fun chipsVisibleForTest(): Boolean = chipScroll.visibility == VISIBLE
    
    /** The tone row's own solid background colour - for tests (§8 variant A's control-strip field). */
    @VisibleForTesting
    internal fun toneRowBackgroundForTest(): Int? {
        if (!chipsVisibleForTest()) {
            return null
        }
        return (chipScroll.background as? android.graphics.drawable.ColorDrawable)?.color
    }
    
    /** The chip row's glyph tags in order (all "tone:N" - no other chips remain), for tests. */
    @VisibleForTesting
    internal fun chipTagsForTest(): List<String> {
        return (0 until chipBar.childCount).mapNotNull { chipBar.getChildAt(it) as? TextView }.map { it.tag as String }
    }
    
    /** A tone chip's current text colour by tag - for tests (the §8 dimmed/selected split). */
    @VisibleForTesting
    internal fun chipTextColorForTest(tag: String): Int? {
        return (0 until chipBar.childCount)
            .mapNotNull { chipBar.getChildAt(it) as? TextView }
            .firstOrNull { it.tag == tag }
            ?.currentTextColor
    }
    
    /** The chip tag the shown tab currently considers selected - for tests. */
    @VisibleForTesting
    internal fun selectedChipTagForTest(): String? = selectedChipTag()
    
    /** The number of grid cells currently attached across all tabs - for tests. */
    @VisibleForTesting
    internal fun attachedCellCount(): Int = favoritesGrid.childCount + categoryGrids.values.sumOf { it.childCount }
    
    /** The plain tab button - every glyph identical, no per-tab formatting at all (D-318's frame
     * deliberately reversed in the reorg round's §8: the selection frame is the bar's only
     * emphasis signal). */
    private fun tabButton(icon: String, key: String, onClick: () -> Unit): View {
        return TextView(context).apply {
            text = icon
            tag = key
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, TAB_TEXT_SIZE_SP)
            setTextColor(skin.emojiTabText)
            setPadding(dp(TAB_PADDING_DP), 0, dp(TAB_PADDING_DP), 0)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT)
            isClickable = true
            setOnClickListener {
                // Every tab tap (search included - it leaves the panel entirely) discards an
                // armed takeover; idempotent when none is armed.
                onTabSwitchListener?.onTabSwitched()
                onClick()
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
        private const val FRAMED_TAB_STROKE_DP = 1
        private const val EMOJI_TEXT_SIZE_SP = 22f
        private const val TAB_TEXT_SIZE_SP = 18f
        private const val CHIP_TEXT_SIZE_SP = 17f
        private const val SEARCH_ICON = "🔍"
        // D-665: 🌟, not the plan's ⭐ - that glyph became the SYMBOLS tab icon in D-664, and two
        // tabs with the same glyph would read as one tab too many.
        private const val FAVORITES_ICON = "🌟"
        
        private const val SEARCH_TAB_KEY = "search"
        private const val FAVORITES_TAB_KEY = "favorites"
        
        /** D-666: the tone chip tag prefix ("tone:0".."tone:5"). */
        private const val TONE_CHIP_TAG_PREFIX = "tone:"
        
        private const val MIN_TONE = 0
        private const val MAX_TONE = 5
        
        /**
         * D-666: the tone switcher's six glyphs - the plain hand (tone 0, the base forms) plus the
         * five tone-hand glyphs in the dataset's own FE0F-loose RGI spelling (verified against the
         * built file: that class's tone forms carry no FE0F). Hardcoded like every tab icon, so the
         * chips render even over an empty dataset.
         */
        private val TONE_CHIP_GLYPHS = listOf("✋", "🖐🏻", "🖐🏼", "🖐🏽", "🖐🏾", "🖐🏿")
        
        // U+1F3FB..U+1F3FF (the five tone modifiers) as a string - each is a surrogate pair, so no
        // character literal can carry one; membership checks run per char (both halves match).
        private const val TONE_MODIFIERS = "🏻🏼🏽🏾🏿"
        
        private fun hasToneModifier(emoji: String): Boolean = emoji.any { it in TONE_MODIFIERS }
        
        /** [emoji] stripped of its skin-tone modifiers AND FE0F - the one key both the base-grid
         * dedup and the tone-variant index use. */
        private fun toneKey(emoji: String): String = emoji.filterNot { it in TONE_MODIFIERS || it == '\uFE0F' }
    }
}
