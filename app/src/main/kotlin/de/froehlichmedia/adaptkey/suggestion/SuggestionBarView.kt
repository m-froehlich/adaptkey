// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.util.AttributeSet
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.VisibleForTesting
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.diagnostics.DiagnosticLog
import de.froehlichmedia.adaptkey.gesture.DragToTrash
import de.froehlichmedia.adaptkey.gesture.SwipeDirection
import de.froehlichmedia.adaptkey.gesture.SwipeGesture
import de.froehlichmedia.adaptkey.gesture.TouchSequenceTracker
import de.froehlichmedia.adaptkey.theme.Skin
import de.froehlichmedia.adaptkey.theme.SkinResolver
import kotlin.math.abs

/**
 * Horizontally scrollable suggestion strip (S-01).
 * 
 * Renders the entries produced by {@link SuggestionController}; the most probable suggestion is at
 * the far left and the strip scrolls horizontally when entries overflow. The verbatim "keep as
 * typed" chip (S-06) is rendered in a distinct style. Tapping an entry notifies [onItemClick].
 * 
 * G-04: dragging an ordinary suggestion upward past a threshold arms a trash drop zone that is drawn
 * over the bar; releasing while armed notifies [onBlacklist] so the word is permanently blacklisted
 * (A-04). The gesture is intentionally a deliberate upward drag (not a swipe) and never fires on the
 * verbatim chip, so it cannot be triggered accidentally while scrolling or tapping.
 * 
 * D-247: a [SuggestionController.Kind.LEARNED] chip ("Gelernt: X") gets its own, deliberately different
 * two-zone variant of the same upward drag instead of G-04's single-zone one: a shallow "Vergessen" zone
 * (green, [onForgetLearned] - unlearns only) and, past a second, deeper threshold, a "Verbieten" zone
 * (reuses G-04's own red styling, [onForbidLearned] - permanent blacklist). Scoped to this one chip kind
 * only - an ordinary suggestion keeps exactly G-04's original single-zone behaviour.
 * 
 * D-606: a [SuggestionController.Kind.LEARNED_CAPS_CONFIRM] chip ("Groß gelernt: X") is the D-488 chip's
 * keep/reject twin with the opposite polarity - its drag-down into the keyboard is the *rejection* of the
 * just-written capitalized override ([onCapsLearnConfirmRejected]), its tap/typing-on keeps it. Same
 * collision contract as D-488: a down-drag starting on this chip is never a G-03 dismiss.
 * 
 * D-144: a downward swipe anywhere on the bar (any chip, the verbatim chip, or an empty gap) notifies
 * [onSwipeDown] - mirroring [de.froehlichmedia.adaptkey.keyboard.AdaptKeyboardView]'s own G-03
 * swipe-down-to-dismiss, which previously only reacted on the keyboard's own key field, not this row.
 *
 * D-655: the bar's smear deadzone - the keyboard body's own philosophy applied to the strip. Until
 * D-655 every claim (trash drag, reject, swipe-down) and the native horizontal scroll gated at the
 * system touch slop (~8 dp), so a chip tap whose release smeared more than slop but less than the
 * claim's real arm threshold died silently: the click was cancelled and no gesture committed - the
 * user's "vermeintlich einen Chip angenommen" while the word kept composing. Now everything gates
 * at [tapRescueFloorPx], the same 44 dp world as the keyboard body's per-key direction floor
 * (`swipeGate`'s `below_direction_floor`): below the floor nothing claims and the strip does not
 * scroll, and a release that started on a chip is rescued into the acceptance when the chip's own
 * click died from the drift (the bar's `releaseTap` mirror). The deliberate gestures keep their
 * exact arm/confirm thresholds - only their earliest possible start moves to the floor, which also
 * repairs the D-488 contract's documented "release before it falls back to a tap" (the slop claim
 * had silently broken it for the confirm chips).
 */
class SuggestionBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : HorizontalScrollView(context, attrs, defStyleAttr) {
    
    /** Invoked when the user taps a suggestion entry. */
    fun interface OnItemClickListener {
        
        fun onItemClick(item: SuggestionController.DisplayItem)
    }
    
    /** Invoked when a suggestion is dragged into the trash zone (G-04 / A-04). */
    fun interface OnBlacklistListener {
        
        fun onBlacklist(word: String)
    }
    
    /** D-247: invoked when a [SuggestionController.Kind.LEARNED] chip is dragged into its shallow
     * "Vergessen" zone - unlearn only, no blacklist mark. */
    fun interface OnForgetLearnedListener {
        
        fun onForgetLearned(word: String)
    }
    
    /** D-247: invoked when a [SuggestionController.Kind.LEARNED] chip is dragged into its deep "Verbieten"
     * zone - permanent blacklist, bypassing G-04's own bundled/self-taught origin check. */
    fun interface OnForbidLearnedListener {
        
        fun onForbidLearned(word: String)
    }
    
    /** D-488: invoked when a [SuggestionController.Kind.BLACKLIST_CONFIRM] chip is dragged down into the
     * keyboard area and released there - rejects the pending blacklist (the word is kept). By contract,
     * a down-drag starting on this chip is ALWAYS this reject and never D-144's swipe-down-to-dismiss. */
    fun interface OnBlacklistConfirmRejectedListener {
        
        fun onBlacklistConfirmRejected(word: String)
    }
    
    /** D-606: invoked when a [SuggestionController.Kind.LEARNED_CAPS_CONFIRM] chip is dragged down into
     * the keyboard area and released there - rejects the pending learned-capitalized override (unlearn +
     * casing-scoped veto). By contract, a down-drag starting on this chip is ALWAYS this reject and never
     * D-144's swipe-down-to-dismiss, exactly mirroring the D-488 chip's own collision rule. */
    fun interface OnCapsLearnConfirmRejectedListener {
        
        fun onCapsLearnConfirmRejected(word: String)
    }
    
    /** D-144: invoked when a downward swipe anywhere on the bar dismisses/closes, mirroring G-03. */
    fun interface OnSwipeDownListener {
        
        fun onSwipeDown()
    }
    
    var onItemClick: OnItemClickListener? = null
    
    var onBlacklist: OnBlacklistListener? = null
    
    var onForgetLearned: OnForgetLearnedListener? = null
    
    var onForbidLearned: OnForbidLearnedListener? = null
    
    var onBlacklistConfirmRejected: OnBlacklistConfirmRejectedListener? = null
    
    // D-606: the "Groß gelernt: X" chip's own reject drag (drag down into the keyboard area).
    var onCapsLearnConfirmRejected: OnCapsLearnConfirmRejectedListener? = null
    
    var onSwipeDown: OnSwipeDownListener? = null
    
    private val container = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT)
    }
    
    // The entries currently rendered, in the same order as the container's child chips, so a touch
    // can be mapped back to the suggestion it lands on (G-04).
    private val items = ArrayList<SuggestionController.DisplayItem>()
    
    /** D-247: the drop zone currently armed by an upward drag - [BLACKLIST] is the only zone an ordinary
     * (G-04) suggestion ever reaches; [FORGET] exists only for a [SuggestionController.Kind.LEARNED] chip. */
    private enum class DragZone { NONE, FORGET, BLACKLIST }
    
    // G-04 drag-to-trash state, and D-144's downward-swipe-to-dismiss - both track the same touch-down
    // point (dragDownX/dragDownY), just resolved against opposite vertical directions.
    private var dragDownX = 0f
    private var dragDownY = 0f
    private var dragWord: String? = null
    // D-247: which kind is being dragged decides both the zone thresholds (zoneFor()) and what a release
    // in each zone means (onTouchEvent's ACTION_UP branch) - null while nothing is being dragged.
    private var dragKind: SuggestionController.Kind? = null
    private var dragIntercepting = false
    private var swipeDownIntercepting = false
    private var dragZone = DragZone.NONE
    // D-488: the blacklist-confirmation chip's own reject drag. A downward drag STARTING ON the confirm
    // chip (decided at ACTION_DOWN) is always this reject and never D-144's swipe-down-to-dismiss - the
    // two share the same direction classifier, so the reject claim below must run ahead of it.
    // D-606: the "Groß gelernt: X" chip claims the very same gesture; [rejectKind] remembers which chip
    // the claim started on, so the release routes to the right listener and the armed overlay paints the
    // right label (the D-488 reject keeps the word, the D-606 reject unlearns it - the zones must not
    // share one wording).
    private var rejectWord: String? = null
    private var rejectKind: SuggestionController.Kind? = null
    private var rejectIntercepting = false
    private var rejectArmed = false
    // D-495: single-pointer-per-gesture tracking - the same tap-composition guard the keyboard body and
    // the extra row got. Without it, a second finger landing while the first is down leaves dragDownX/Y
    // pointing at the first finger while a later event's coordinates belong to the second, so a claimed
    // drag/reject/swipe-down could fire (or a claim could arm) from two different fingers' taps.
    private val touchTracker = TouchSequenceTracker()
    // D-247: also G-04's own single-zone arm distance, reused as-is for a LEARNED chip's shallow "Vergessen"
    // zone entry point per the user's own request ("das hat immer gut gepasst").
    private val dragThresholdPx = dp(48).toFloat()
    // D-247: the LEARNED chip's own deeper "Verbieten" zone - double the shallow entry point.
    private val learnedForbidThresholdPx = dragThresholdPx * 2f
    // D-144: the confirm distance for the downward dismiss swipe - matches AdaptKeyboardView's own
    // fieldSwipeThresholdPx, so the gesture feels consistent whether it starts on the keyboard body or here.
    private val swipeDownThresholdPx = dp(110).toFloat()
    // D-655: the bar's smear deadzone - the same 44 dp world as the keyboard body's per-key direction
    // floor (perKeySwipeThresholdPx's base, D-631/D-632; the D-380 smear philosophy), resolved with this
    // view's own dp() exactly like the thresholds above. Every claim (trash drag, reject, swipe-down)
    // and the native horizontal scroll gate here instead of at the system touch slop: below the floor
    // nothing claims and the strip does not scroll - the release decides (the chip's own click, or the
    // D-655 tap rescue), never a mid-gesture claim that silently kills the chip click. Deliberately not
    // user-configurable this round (the body's floor is not either); a D-508-style scale can follow if
    // the device round wants one.
    private val tapRescueFloorPx = dp(44).toFloat()
    
    private var skin: Skin = SkinResolver.original(context)
    
    private val trashPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    
    private val trashTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = dp(16).toFloat()
    }
    
    // D-247: the LEARNED chip's own shallow "Vergessen" zone - a fixed green, independent of the
    // user-configurable C-04/S-05 highlight colour (see the colour resource's own comment).
    private val forgetPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    
    private val forgetTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = dp(16).toFloat()
    }
    
    // §56 (was D-88's flash, replaced per user feedback): the colour of the accepted word as it flies up
    // and out - defaults to the same green as the C-04/S-05 recognised-word highlight for visual
    // consistency; the service pushes the user's actual configured highlight colour here
    // (settings.highlightColor) so a customised colour matches too.
    var flyColor: Int = SuggestionConfig.DEFAULT_HIGHLIGHT_COLOR
    
    private val flyTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        alpha = 0
    }
    private var flyWord: String? = null
    private var flyOriginX = 0f
    private var flyProgress = 0f
    private var flyAnimator: ValueAnimator? = null
    
    init {
        isFillViewport = true
        isHorizontalScrollBarEnabled = false
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(44))
        addView(container)
        applySkin(skin)
    }
    
    /** Re-colours the bar from [newSkin]; chips pick it up on the next [setItems], current ones are re-tinted. */
    fun applySkin(newSkin: Skin) {
        skin = newSkin
        setBackgroundColor(newSkin.barBackground)
        trashPaint.color = newSkin.trashBackground
        trashTextPaint.color = newSkin.trashText
        forgetPaint.color = newSkin.forgetBackground
        forgetTextPaint.color = newSkin.forgetText
        if (items.size == container.childCount) {
            for (i in items.indices) {
                // D-654 M4: the re-tint goes through the full bind - a displayed amber-diff chip
                // must rebuild its span with the NEW skin's colours, not only swap the text colour.
                val child = container.getChildAt(i)
                if (child is ReusableChip) {
                    bindChip(child, items[i])
                } else if (child is TextView) {
                    child.setTextColor(chipTextColor(items[i]))
                }
            }
        }
        invalidate()
    }
    
    /**
     * Replaces the displayed entries.
     * 
     * @param items the ordered entries from the controller (left to right)
     */
    fun setItems(items: List<SuggestionController.DisplayItem>) {
        scrollX = 0
        cancelDrag()
        this.items.clear()
        this.items.addAll(items)
        // Ordinary chips are restyled in place instead of being recreated; only the special chips
        // (loading ticker, feature-tip pill) are built fresh, as before.
        for ((index, item) in items.withIndex()) {
            val existing = container.getChildAt(index)
            // While a finger is down, a chip showing a different item is replaced, not relabelled: removing
            // it cancels its touch, so the release can never commit a word the user did not see.
            if (existing is ReusableChip && isReusableKind(item) && (!touchActive || existing.tag == item)) {
                bindChip(existing, item)
                continue
            }
            if (existing != null) {
                container.removeViewAt(index)
            }
            container.addView(chipFor(item), index)
        }
        while (container.childCount > items.size) {
            container.removeViewAt(container.childCount - 1)
        }
    }
    
    private fun isReusableKind(item: SuggestionController.DisplayItem): Boolean {
        return item.kind != SuggestionController.Kind.LOADING && item.kind != SuggestionController.Kind.FEATURE_TIP
    }
    
    private val reusableChipClickListener = View.OnClickListener { chip ->
        (chip.tag as? SuggestionController.DisplayItem)?.let { chipClickedByTap(it) }
    }
    
    /**
     * D-655: the single acceptance path of BOTH chip click listeners (the reusable chips' and the
     * special chips' inline one). Marks the gesture clicked so [evaluateTapRescue] stands down - the
     * chip's own click has already accepted, and exactly one acceptance may fire per tap.
     */
    private fun chipClickedByTap(item: SuggestionController.DisplayItem) {
        tapRescueClicked = true
        logTouch("barTap: item=${item.word} verdict=clicked")
        onItemClick?.onItemClick(item)
    }
    
    /** Restyles a reusable chip for [item] - the same result [chipFor] produces for these kinds.
     * Merge adaptation: colours come from the skin palette like every chip on main - the PR branched
     * before D-644's skins moved chip colours off the fixed colour resources. */
    private fun bindChip(chip: ReusableChip, item: SuggestionController.DisplayItem) {
        chip.tag = item
        val whole = chipTextColor(item)
        // D-654 M4: the amber diff span - a casus-corrected chip renders exactly the DIFFERENCE
        // PORTION amber ("Teufel" -> "Teufels": the "s"), the dict-sourced prefix keeps the
        // ordinary colour. The D-648 semantics extend from "LLM-only word" to "LLM-changed
        // portion" - the marking (Tier3OriginMarking.marked) carries the span start; a whole-chip
        // amber entry (fromLlm without a diff start) and every unmarked chip render as before.
        if (item.llmDiffStart > 0 && item.llmDiffStart < item.text.length) {
            // The prefix is the dictionary's own word (the ordinary kind palette - deliberately
            // NOT [chipTextColor], whose fromLlm branch would amber the whole chip); the corrected
            // tail is the LLM's difference and renders the D-648 amber.
            val prefixColour = kindTextColor(item)
            val spannable = SpannableString(item.text)
            spannable.setSpan(
                ForegroundColorSpan(prefixColour),
                0,
                item.llmDiffStart,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            spannable.setSpan(
                ForegroundColorSpan(skin.barTier3Text),
                item.llmDiffStart,
                item.text.length,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            chip.text = spannable
            chip.setTextColor(prefixColour)
        } else {
            chip.text = labelled(item)
            chip.setTextColor(whole)
        }
        val style = when (item.kind) {
            SuggestionController.Kind.VERBATIM,
            SuggestionController.Kind.BLACKLIST_CONFIRM,
            SuggestionController.Kind.LEARNED_CAPS_CONFIRM,
            // D-666: the favorites-delete confirmation reads bold for the D-488 reason - a
            // decision demanding action, not one more suggestion.
            SuggestionController.Kind.FAVORITE_DELETE,
            SuggestionController.Kind.CLIP_DELETE,
            SuggestionController.Kind.CLIP_CLEAR -> Typeface.BOLD
            SuggestionController.Kind.EMOJI_SEARCH_QUERY -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        chip.setTypeface(chip.baseTypeface, style)
    }
    
    /** The chip's text; D-684: with the language's short label behind it if the word belongs to the second language. */
    private fun labelled(item: SuggestionController.DisplayItem): CharSequence {
        if (item.languageLabel.isEmpty()) {
            return item.text
        }
        val text = SpannableString("${item.text} ${item.languageLabel}")
        text.setSpan(RelativeSizeSpan(LANGUAGE_LABEL_SCALE), item.text.length, text.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        return text
    }
    
    private fun chipTextColor(item: SuggestionController.DisplayItem): Int {
        // D-648: the amber origin tint outranks the kind-based palette - a fromLlm entry is always a
        // Kind.NORMAL chip (see Tier3OriginMarking), so this branch can never re-colour a special kind,
        // and the ordinary colour semantics below stay exactly as documented.
        if (item.fromLlm && item.kind == SuggestionController.Kind.NORMAL) {
            return skin.barTier3Text
        }
        return kindTextColor(item)
    }
    
    /**
     * The kind-based palette WITHOUT the D-648 origin override - the colour a chip's dict-sourced
     * portion renders in. D-654 M4: the amber diff span reads this for the corrected chip's common
     * prefix (the prefix is the dictionary's own word - it keeps the ordinary colour; only the
     * LLM-corrected tail renders amber, so a diff chip must not route its prefix through
     * [chipTextColor], whose fromLlm branch would amber the whole chip).
     */
    private fun kindTextColor(item: SuggestionController.DisplayItem): Int {
        return when {
            item.kind == SuggestionController.Kind.VERBATIM -> skin.barVerbatimText
            // D-247: a fixed green, independent of the C-04/S-05 highlight colour - colours the text only.
            item.kind == SuggestionController.Kind.LEARNED -> skin.barLearnedText
            // D-401-followup: the same green as the gesture's own Stage 2 crosshair colour (AdaptKeyboardView)
            // - "confirmed/active", reused rather than a new dedicated colour.
            item.kind == SuggestionController.Kind.CURSOR_CONTROL_DONE -> skin.barLearnedText
            item.kind == SuggestionController.Kind.EMOJI_SEARCH_QUERY -> skin.barQueryText
            item.kind == SuggestionController.Kind.LOADING -> skin.barLoadingText
            // D-488: the blacklist confirmation chip - a dedicated, strong red ("stop, decide first"),
            // its own colour rather than a reuse: verbatim's blue already means "keep as typed",
            // learned's green means "just learned", and the trash overlay's red-on-red would vanish.
            item.kind == SuggestionController.Kind.BLACKLIST_CONFIRM -> skin.barConfirmText
            // D-606: the "Groß gelernt: X" confirmation chip - the same "stop, decide first" red and
            // the same bold treatment: it is the bar's full takeover demanding a decision, and a new
            // colour would imply a third semantic that does not exist (it is the learned chip's green
            // twin wearing the confirm chip's urgency).
            item.kind == SuggestionController.Kind.LEARNED_CAPS_CONFIRM -> skin.barConfirmText
            // D-666: the favorites-delete confirmation chip - the same "stop, decide first" red
            // and bold as the D-488/D-606 confirmations: it is the bar's takeover demanding a
            // decision, and "deleting" has exactly the urgency the confirm red already encodes.
            item.kind == SuggestionController.Kind.FAVORITE_DELETE ||
                item.kind == SuggestionController.Kind.CLIP_DELETE ||
                item.kind == SuggestionController.Kind.CLIP_CLEAR -> skin.barConfirmText
            // D-564: the feature-tip chip - violet, the bar's first free chip semantics (discovery/
            // hint), deliberately not a reuse of any belegte colour (blue=verbatim, green=learned/
            // confirm, orange=loading, red=decide/blacklist).
            item.kind == SuggestionController.Kind.FEATURE_TIP -> skin.featureTipText
            // D-657: the bare (suffix-free) time-completion chip - the quiet secondary variant of
            // TIME_COMPLETION, in the muted query grey ("informational/quiet", the emoji-search-query
            // chip's own semantics; the two can never share a bar). Deliberately NOT a new skin colour:
            // the two families must read as "full form vs. bare form", not as a third colour semantic,
            // and amber/loading orange stay reserved (D-648/D-362). The suffix variant itself keeps the
            // ordinary chip colour (the else branch below).
            item.kind == SuggestionController.Kind.TIME_COMPLETION_BARE -> skin.barQueryText
            // D-684: quiet like the bare time, never amber, which marks the mini-LLM.
            item.kind == SuggestionController.Kind.SECOND_LANGUAGE -> skin.barQueryText
            else -> skin.barText
        }
    }
    
    private fun chipFor(item: SuggestionController.DisplayItem): View {
        if (isReusableKind(item)) {
            val chip = ReusableChip(context).apply {
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                setPadding(dp(16), 0, dp(16), 0)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT)
                isClickable = true
                setOnClickListener(reusableChipClickListener)
            }
            bindChip(chip, item)
            return chip
        }
        return specialChipFor(item)
    }
    
    /** The chip the non-reusing builder produces for [item] - for tests comparing it with a reused chip. */
    @VisibleForTesting
    internal fun unpooledChipForTest(item: SuggestionController.DisplayItem): TextView = specialChipFor(item) as TextView
    
    /** An ordinary suggestion chip that [setItems] restyles in place. */
    private class ReusableChip(context: Context) : TextView(context) {
        val baseTypeface: Typeface? = typeface
    }
    
    private fun specialChipFor(item: SuggestionController.DisplayItem): View {
        val verbatim = item.kind == SuggestionController.Kind.VERBATIM
        val query = item.kind == SuggestionController.Kind.EMOJI_SEARCH_QUERY
        val loading = item.kind == SuggestionController.Kind.LOADING
        return TextView(context).apply {
            // D-362-followup: the loading chip starts directly in the tick animation's own first frame
            // (three dots, matching the Runnable's own starting `dots = LOADING_MAX_DOTS` below), not
            // item.text's static "…" glyph - previously shown as a static placeholder until the view's
            // onAttachStateChangeListener fired and posted the first real tick, a visible gap before the
            // animation actually started.
            text = if (loading) ".".repeat(LOADING_MAX_DOTS) else labelled(item)
            gravity = Gravity.CENTER
            setTextColor(chipTextColor(item))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (loading) LOADING_TEXT_SP else 16f)
            if (verbatim) {
                setTypeface(typeface, Typeface.BOLD)
            }
            // D-488: bold - the confirmation chip must read as an action demanding a decision, not as one
            // more suggestion in the row.
            // D-606: the "Groß gelernt: X" chip reads bold for the identical reason.
            if (item.kind == SuggestionController.Kind.BLACKLIST_CONFIRM ||
                item.kind == SuggestionController.Kind.LEARNED_CAPS_CONFIRM
            ) {
                setTypeface(typeface, Typeface.BOLD)
            }
            // D-564: the feature-tip chip is bold too - not "decide now" urgency but "this is not one
            // more prediction"; the pill background below carries the rest of the prominence, so the
            // type size stays the ordinary 16sp (larger reads loud fast, the opposite of "nicht nerven").
            // The pill is a rounded GradientDrawable (the clearClipboardButtonView precedent from the
            // service's own suggestion row), vertically inset so it reads as a capsule, not a full-row
            // band; the trailing margin gives it air against the neighbours like a pinned chip deserves.
            if (item.kind == SuggestionController.Kind.FEATURE_TIP) {
                setTypeface(typeface, Typeface.BOLD)
                background = GradientDrawable().apply {
                    setColor(skin.featureTipBackground)
                    cornerRadius = dp(FEATURE_TIP_CORNER_RADIUS_DP).toFloat()
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.MATCH_PARENT
                ).apply { setMargins(0, dp(FEATURE_TIP_VERTICAL_INSET_DP), dp(FEATURE_TIP_TRAILING_GAP_DP), dp(FEATURE_TIP_VERTICAL_INSET_DP)) }
            }
            // D-318: italic marks it as "what you typed", not another tappable emoji result next to it.
            if (query) {
                setTypeface(typeface, Typeface.ITALIC)
            }
            // D-362: bold + larger + a ticking "..." -> ".." -> "." -> ".." -> "..." animation, replacing
            // D-346's original static, italic, muted-grey "…" - confirmed too subtle to actually notice next
            // to ordinary suggestions of the same size. Tied to the view's own attach state (not, e.g., a
            // field on this outer class) so the ticker starts and stops automatically as setItems() rebuilds
            // the bar's children - no separate cleanup call needed, and no risk of a leaked callback still
            // firing against a chip that has already been removed from the tree.
            //
            // D-362-followup: starts full (3 dots) and bounces down to 1 and back, rather than cycling
            // 1 -> 2 -> 3 -> 1 - the chip is very often visible for only one or two ticks (the search
            // resolves quickly), so a forward-only cycle was, in practice, mostly seen frozen at a single
            // lone dot, which read as a rendering glitch rather than an animation.
            if (loading) {
                setTypeface(typeface, Typeface.BOLD)
                val tick = object : Runnable {
                    var dots = LOADING_MAX_DOTS
                    var direction = -1
                    override fun run() {
                        text = ".".repeat(dots)
                        if (dots == LOADING_MAX_DOTS) {
                            direction = -1
                        } else if (dots == 1) {
                            direction = 1
                        }
                        dots += direction
                        postDelayed(this, LOADING_TICK_MS)
                    }
                }
                addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                    override fun onViewAttachedToWindow(v: View) {
                        post(tick)
                    }
                    
                    override fun onViewDetachedFromWindow(v: View) {
                        removeCallbacks(tick)
                    }
                })
            }
            setPadding(dp(16), 0, dp(16), 0)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT)
            // D-655: special chips carry their item in the tag too (the reusable chips always did) - the
            // tap rescue's integrity check reads it, so a verbatim/confirm/query chip's sub-floor smear
            // can be rescued exactly like an ordinary chip's.
            tag = item
            isClickable = true
            setOnClickListener { chipClickedByTap(item) }
        }
    }
    
    // True from ACTION_DOWN until the gesture ends; see setItems.
    private var touchActive = false
    
    /** D-694: true while a finger is on the bar; no chip may change under it. */
    val isTouched: Boolean
        get() = touchActive
    
    // D-655: the tap-rescue state, recorded at ACTION_DOWN in dispatchTouchEvent - the one level that
    // sees every event regardless of who ends up owning the stream. The chip under the touch is the
    // rescue candidate; a release that drifted below [tapRescueFloorPx] without any claim taking the
    // stream is synthesized into its acceptance even when the chip's own click died from the finger
    // leaving its bounds (the interception-free fourth kill path). [tapRescueClicked] is set by the
    // chip's own click listener during the UP dispatch, so the rescue stands down and exactly one
    // acceptance fires per tap.
    private var tapRescueItem: SuggestionController.DisplayItem? = null
    private var tapRescueChip: View? = null
    private var tapRescueClicked = false
    // D-655: set the moment ANY claim takes the stream (the three vertical claims, the background
    // fallback's swipe-down, the HSV scroll's own interception). The per-claim flags are consumed by
    // their UP handlers (cancelDrag) before dispatch's finally evaluates the rescue, so the rescue
    // must not read them - this flag survives the whole gesture until the next DOWN clears it.
    private var tapRescueClaimed = false
    // D-655: the gesture generation token. The rescue decision is POSTED (see evaluateTapRescue) and
    // must never act on a gesture that is no longer the current one - a fast next DOWN (before the
    // queued decision runs) invalidates it by moving the generation forward.
    private var tapRescueGeneration = 0L
    
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            touchActive = true
            // D-655: record the candidate while the bar is still in its DOWN-time geometry - setItems
            // can rebuild the strip mid-gesture, and the release's tag check then decides whether the
            // chip the user touched still shows the item they saw at DOWN.
            tapRescueGeneration++
            tapRescueItem = itemAt(ev.x)
            tapRescueChip = childAt(ev.x)
            tapRescueClicked = false
            tapRescueClaimed = false
            logTouch("barDown: item=${tapRescueItem?.word ?: "-"} x=${ev.x.toInt()} y=${ev.y.toInt()}")
        }
        try {
            return super.dispatchTouchEvent(ev)
        } finally {
            when (ev.actionMasked) {
                MotionEvent.ACTION_UP -> {
                    evaluateTapRescue(ev)
                    touchActive = false
                }
                
                MotionEvent.ACTION_CANCEL -> {
                    clearTapRescue()
                    touchActive = false
                }
            }
        }
    }
    
    /**
     * D-655: the release-time evaluation behind the tap rescue. The facts are captured HERE,
     * synchronously, while the UP event is still alive (the caller recycles it); the DECISION is then
     * posted with [post]. The ordering reason: a surviving chip's own click is View's POSTED
     * `mPerformClick`, not synchronous code - a decision run before it would read `tapRescueClicked`
     * too early and rescue a tap the chip already accepted (double acceptance on every plain tap).
     * Posting into the same queue behind it makes the two verdicts partition cleanly: the click fired
     * (`clicked`), a claim owned the gesture (`claim_owned`), the pointer identity is lost to D-495
     * (`pointer_lost`), the release drifted past the floor (`over_floor`), the DOWN chip no longer
     * shows the DOWN item (`item_changed`), or the acceptance is synthesized (`rescued` - the bar's
     * `releaseTap` mirror). Gap/empty-bar starts (no candidate) stay silent.
     */
    private fun evaluateTapRescue(ev: MotionEvent) {
        val item = tapRescueItem ?: return
        val chip = tapRescueChip ?: return
        val generation = tapRescueGeneration
        val pointerIndex = ev.findPointerIndex(touchTracker.trackedPointerId)
        val ownsRelease = touchTracker.hasSequence &&
            pointerIndex >= 0 &&
            touchTracker.ownsRelease(ev.getPointerId(ev.actionIndex))
        val dx = if (pointerIndex >= 0) ev.getX(pointerIndex) - dragDownX else 0f
        val dy = if (pointerIndex >= 0) ev.getY(pointerIndex) - dragDownY else 0f
        val tail = "item=${item.word} dx=${dx.toInt()} dy=${dy.toInt()} floor=${tapRescueFloorPx.toInt()}"
        post {
            // A newer gesture owns the state - this decision is stale (the fast-double-tap case) and
            // must not touch anything the new DOWN has already reset.
            if (generation != tapRescueGeneration) {
                return@post
            }
            when {
                tapRescueClicked -> logTouch("barTap: $tail verdict=clicked")
                tapRescueClaimed -> logTouch("barTap: $tail verdict=declined reason=claim_owned")
                !ownsRelease -> logTouch("barTap: $tail verdict=declined reason=pointer_lost")
                maxOf(abs(dx), abs(dy)) >= tapRescueFloorPx ->
                    logTouch("barTap: $tail verdict=declined reason=over_floor")
                chip.tag != item || chip.parent !== container ->
                    logTouch("barTap: $tail verdict=declined reason=item_changed")
                else -> {
                    logTouch("barTap: $tail verdict=rescued")
                    onItemClick?.onItemClick(item)
                }
            }
            clearTapRescue()
        }
    }
    
    private fun clearTapRescue() {
        tapRescueItem = null
        tapRescueChip = null
        tapRescueClicked = false
        tapRescueClaimed = false
    }
    
    /**
     * D-655: the dual-output touch diagnostic for the bar (D-631 style) - logcat tag `AdaptKeyTouch`
     * plus the in-app rolling log, so the field log stays ONE touch stream across keyboard body and
     * suggestion bar. No password-field guard needed, same rationale as the view's own logTouch: a
     * raw coordinate and the chip label under it are surface facts, never typed content, and the chip
     * words are already logged openly by [SuggestionController]'s `final=[...]` lines.
     */
    private fun logTouch(message: String) {
        if (!DiagnosticLog.active) {
            return
        }
        Log.d("AdaptKeyTouch", message)
        DiagnosticLog.record("[AdaptKeyTouch] $message")
    }
    
    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchTracker.onDown(ev.getPointerId(ev.actionIndex))
                dragDownX = ev.x
                dragDownY = ev.y
                // Only an ordinary or LEARNED suggestion can be dragged (never the verbatim chip).
                val draggable = draggableItemAt(ev.x)
                dragWord = draggable?.word
                dragKind = draggable?.kind
                dragIntercepting = false
                swipeDownIntercepting = false
                setDragZone(DragZone.NONE)
                // D-488: a touch starting on the confirmation chip is tracked for its own downward
                // reject drag - independent of the upward G-04/D-247 machinery above (the confirm chip
                // is deliberately not upward-draggable; dragging it up means nothing). D-606: the
                // "Groß gelernt: X" chip claims the same gesture, with the kind recorded so the
                // release dispatches to the right listener.
                val underTouch = itemAt(ev.x)
                val rejectCandidate = if (underTouch?.kind == SuggestionController.Kind.BLACKLIST_CONFIRM ||
                    underTouch?.kind == SuggestionController.Kind.LEARNED_CAPS_CONFIRM
                ) {
                    underTouch
                } else {
                    null
                }
                rejectWord = rejectCandidate?.word
                rejectKind = rejectCandidate?.kind
                rejectIntercepting = false
                rejectArmed = false
            }
            
            MotionEvent.ACTION_MOVE -> {
                // D-495: claims arm only for a live, still-single-pointer sequence, measured against the
                // tracked pointer's own coordinates - never another finger's position against this
                // finger's origin. An unclaimed dead stream falls through to super as before.
                val pointerIndex = ev.findPointerIndex(touchTracker.trackedPointerId)
                if (!touchTracker.hasSequence || pointerIndex < 0) {
                    return super.onInterceptTouchEvent(ev)
                }
                // D-655: the deadzone gate. Below the floor nothing claims and the HorizontalScrollView
                // is NOT offered the stream (no native micro-scroll either) - returning false without
                // super keeps the chip's own stream alive so its click, or the release-time rescue, can
                // decide. D-64's original race still holds at/above the floor: these vertical-dominant
                // claims run before the super fallthrough, so a real upward drag claims ahead of the
                // scroll view exactly as before - the claim level moved from touch slop to the floor,
                // the arm thresholds (zoneFor etc.) are untouched.
                val dx = ev.getX(pointerIndex) - dragDownX
                val dy = ev.getY(pointerIndex) - dragDownY
                if (maxOf(abs(dx), abs(dy)) < tapRescueFloorPx) {
                    return false
                }
                if (dragWord != null && DragToTrash.isArmed(dx, dy, tapRescueFloorPx)) {
                    dragIntercepting = true
                    tapRescueClaimed = true
                    setDragZone(zoneFor(dx, dy))
                    logTouch("barClaim: gesture=trash dx=${dx.toInt()} dy=${dy.toInt()}")
                    return true
                }
                // D-488: claimed AHEAD of the swipe-down check below - a downward drag starting on the
                // confirmation chip is its reject, never D-144's dismiss (the standing collision
                // contract). The reject's own arm threshold is dragThresholdPx, checked in onTouchEvent.
                if (rejectWord != null && SwipeGesture.classify(dx, dy, tapRescueFloorPx) == SwipeDirection.DOWN) {
                    rejectIntercepting = true
                    tapRescueClaimed = true
                    logTouch("barClaim: gesture=reject dx=${dx.toInt()} dy=${dy.toInt()}")
                    return true
                }
                // D-144: the same early-claim reasoning as G-04 above, mirrored for the opposite (downward)
                // direction - regardless of dragWord, so this also fires over the verbatim chip or a gap.
                // D-488: except over the confirmation chip - that case was claimed as the reject above.
                if (rejectWord == null && SwipeGesture.classify(dx, dy, tapRescueFloorPx) == SwipeDirection.DOWN) {
                    swipeDownIntercepting = true
                    tapRescueClaimed = true
                    logTouch("barClaim: gesture=dismiss dx=${dx.toInt()} dy=${dy.toInt()}")
                    return true
                }
            }
            
            // D-495: a second pointer lands - the touch stream's sequence dies, and every claimed gesture
            // drops with it (a claimed drag/reject/swipe-down was never this surviving finger's own
            // continuous motion, so it must not fire from mixed-finger coordinates at release).
            MotionEvent.ACTION_POINTER_DOWN -> {
                touchTracker.onExtraPointerDown()
                cancelDrag()
                return true
            }
        }
        // D-655: an HSV scroll interception owns the stream like any claim does - the release's
        // rescue must know it was never a tap. (Below the floor the MOVE gate above never reaches
        // this fallthrough, so the scroll view cannot claim a sub-floor smear at all.)
        val intercepted = super.onInterceptTouchEvent(ev)
        if (intercepted) {
            tapRescueClaimed = true
        }
        return intercepted
    }
    
    /**
     * D-247: which [DragZone] the current displacement arms, given [dragKind] - [SuggestionController.
     * Kind.LEARNED] gets the two-zone "Vergessen"/"Verbieten" variant, an ordinary suggestion (G-04) keeps
     * the original single [DragZone.BLACKLIST] zone at [dragThresholdPx] with no [DragZone.FORGET] stage at
     * all.
     */
    private fun zoneFor(dx: Float, dy: Float): DragZone {
        return when (dragKind) {
            SuggestionController.Kind.LEARNED -> when {
                DragToTrash.isArmed(dx, dy, learnedForbidThresholdPx) -> DragZone.BLACKLIST
                DragToTrash.isArmed(dx, dy, dragThresholdPx) -> DragZone.FORGET
                else -> DragZone.NONE
            }
            SuggestionController.Kind.NORMAL -> if (DragToTrash.isArmed(dx, dy, dragThresholdPx)) DragZone.BLACKLIST else DragZone.NONE
            else -> DragZone.NONE
        }
    }
    
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        // D-488: the confirmation chip's reject drag, fully owned here once claimed - arm the "keep"
        // zone past the same distance G-04's trash zone uses (the mirror-image gesture feels consistent
        // at the same threshold), release inside it rejects, release before it falls back to a tap
        // (the chip's own click listener confirms).
        if (rejectIntercepting) {
            when (ev.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    // D-495: only the tracked pointer's own motion extends the reject drag.
                    val pointerIndex = ev.findPointerIndex(touchTracker.trackedPointerId)
                    if (pointerIndex < 0) {
                        return true
                    }
                    val dy = ev.getY(pointerIndex) - dragDownY
                    val armed = dy >= dragThresholdPx && dy >= kotlin.math.abs(ev.getX(pointerIndex) - dragDownX)
                    if (armed != rejectArmed) {
                        rejectArmed = armed
                        invalidate()
                    }
                    return true
                }
                
                MotionEvent.ACTION_POINTER_DOWN -> {
                    // D-495: a second finger lands - the claimed reject drops (see the intercept handler).
                    cancelDrag()
                    touchTracker.onExtraPointerDown()
                    return true
                }
                
                MotionEvent.ACTION_UP -> {
                    val word = rejectWord
                    val kind = rejectKind
                    val armed = rejectArmed && touchTracker.ownsRelease(ev.getPointerId(ev.actionIndex)) &&
                        ev.findPointerIndex(touchTracker.trackedPointerId) >= 0
                    cancelDrag()
                    touchTracker.end()
                    if (word != null && armed) {
                        // D-606: the "Groß gelernt: X" chip's release routes to its own listener - the
                        // two rejects look identical but settle different machines with opposite
                        // polarity (keep vs unlearn), so they must never share a callback.
                        if (kind == SuggestionController.Kind.LEARNED_CAPS_CONFIRM) {
                            onCapsLearnConfirmRejected?.onCapsLearnConfirmRejected(word)
                        } else {
                            onBlacklistConfirmRejected?.onBlacklistConfirmRejected(word)
                        }
                    }
                    return true
                }
                
                MotionEvent.ACTION_CANCEL -> {
                    cancelDrag()
                    touchTracker.end()
                    return true
                }
            }
            return true
        }
        if (dragIntercepting) {
            when (ev.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    // D-495: only the tracked pointer's own motion moves the drop zone.
                    val pointerIndex = ev.findPointerIndex(touchTracker.trackedPointerId)
                    if (pointerIndex < 0) {
                        return true
                    }
                    setDragZone(zoneFor(ev.getX(pointerIndex) - dragDownX, ev.getY(pointerIndex) - dragDownY))
                    return true
                }
                
                MotionEvent.ACTION_POINTER_DOWN -> {
                    // D-495: a second finger lands - the claimed drag drops (see the intercept handler).
                    cancelDrag()
                    touchTracker.onExtraPointerDown()
                    return true
                }
                
                MotionEvent.ACTION_UP -> {
                    val pointerIndex = ev.findPointerIndex(touchTracker.trackedPointerId)
                    val word = dragWord
                    val kind = dragKind
                    val zone = if (touchTracker.ownsRelease(ev.getPointerId(ev.actionIndex)) && pointerIndex >= 0) {
                        zoneFor(ev.getX(pointerIndex) - dragDownX, ev.getY(pointerIndex) - dragDownY)
                    } else {
                        DragZone.NONE
                    }
                    cancelDrag()
                    touchTracker.end()
                    // D-247: a LEARNED chip's two zones route to two different listeners; an ordinary
                    // suggestion only ever reaches BLACKLIST (zoneFor() never arms FORGET for it) and keeps
                    // G-04's original onBlacklist callback exactly as before.
                    if (word != null) {
                        when {
                            kind == SuggestionController.Kind.LEARNED && zone == DragZone.FORGET ->
                                onForgetLearned?.onForgetLearned(word)
                            kind == SuggestionController.Kind.LEARNED && zone == DragZone.BLACKLIST ->
                                onForbidLearned?.onForbidLearned(word)
                            zone == DragZone.BLACKLIST -> onBlacklist?.onBlacklist(word)
                        }
                    }
                    return true
                }
                
                MotionEvent.ACTION_CANCEL -> {
                    cancelDrag()
                    touchTracker.end()
                    return true
                }
            }
            return true
        }
        // D-144: only the confirm distance differs from the interception check above - the direction must
        // still hold at release, exactly mirroring AdaptKeyboardView's own resolveSwipe() two-stage pattern.
        if (swipeDownIntercepting) {
            when (ev.actionMasked) {
                MotionEvent.ACTION_POINTER_DOWN -> {
                    // D-495: a second finger lands - the claimed swipe-down drops (see the intercept handler).
                    swipeDownIntercepting = false
                    touchTracker.onExtraPointerDown()
                    return true
                }
                
                MotionEvent.ACTION_UP -> {
                    val pointerIndex = ev.findPointerIndex(touchTracker.trackedPointerId)
                    val direction = if (touchTracker.ownsRelease(ev.getPointerId(ev.actionIndex)) && pointerIndex >= 0) {
                        SwipeGesture.classify(
                            ev.getX(pointerIndex) - dragDownX,
                            ev.getY(pointerIndex) - dragDownY,
                            swipeDownThresholdPx
                        )
                    } else {
                        SwipeDirection.NONE
                    }
                    swipeDownIntercepting = false
                    touchTracker.end()
                    if (direction == SwipeDirection.DOWN) {
                        onSwipeDown?.onSwipeDown()
                    }
                    return true
                }
                
                MotionEvent.ACTION_CANCEL -> {
                    swipeDownIntercepting = false
                    touchTracker.end()
                    return true
                }
            }
            return true
        }
        // D-144 follow-up (second pass - the first attempt below wasn't enough): a touch that starts on the
        // bar's own empty background (no chip under it - most notably an entirely empty bar, D-50) is never
        // offered to a clickable child, so ViewGroup's own dispatch never establishes a touch target for it
        // at ACTION_DOWN. Per Android's own documented dispatchTouchEvent() contract, onInterceptTouchEvent()
        // is only re-consulted for a later event when a touch target already exists ("intercepted =
        // mFirstTouchTarget == null || onInterceptTouchEvent(ev)" only runs that check at all when a target
        // is present; otherwise it is forced true and every event goes straight to this view's own
        // onTouchEvent()) - so the ACTION_MOVE-based detection in onInterceptTouchEvent() above is
        // structurally *unreachable* for exactly this case, no matter how correct it is. Claiming
        // ACTION_DOWN alone (this fix's first attempt) was not enough on its own: it satisfied the "someone
        // claims it" requirement, but the swipe-direction check itself still only lived in
        // onInterceptTouchEvent(), which this exact scenario never calls again. This branch is the
        // necessary, fully self-contained fallback: it re-implements the same detection directly against
        // whichever events onTouchEvent() itself receives, only ever reached when nothing else claimed the
        // gesture (a touch landing on a chip is claimed by the chip itself long before dispatch would reach
        // here).
        // D-162: this fallback previously consumed every ACTION_DOWN/ACTION_MOVE unconditionally, which
        // was necessary for the D-144 swipe-down-on-background case but also silently swallowed an
        // ordinary horizontal scroll drag starting off a chip - HorizontalScrollView's own onTouchEvent()
        // never got a chance to run at all. super.onTouchEvent() is now always fed every event first (so
        // native scrolling tracks and responds normally); only a confirmed downward swipe is additionally
        // claimed here, everything else falls through to whatever the scroll view itself decided.
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                super.onTouchEvent(ev)
                return true
            }
            
            MotionEvent.ACTION_MOVE -> {
                // D-495: the fallback swipe-down claim arms only for a live, still-single-pointer
                // sequence, measured against the tracked pointer's own coordinates.
                val pointerIndex = ev.findPointerIndex(touchTracker.trackedPointerId)
                if (!touchTracker.hasSequence || pointerIndex < 0) {
                    return super.onTouchEvent(ev)
                }
                // D-655: the same deadzone as the intercept path - below the floor the scroll view is
                // not fed (no micro-scroll from a gap smear) and the swipe-down check does not run;
                // crossing the floor hands the stream over in one piece.
                val dx = ev.getX(pointerIndex) - dragDownX
                val dy = ev.getY(pointerIndex) - dragDownY
                if (maxOf(abs(dx), abs(dy)) < tapRescueFloorPx) {
                    return true
                }
                val scrolled = super.onTouchEvent(ev)
                if (SwipeGesture.classify(dx, dy, tapRescueFloorPx) == SwipeDirection.DOWN) {
                    swipeDownIntercepting = true
                    tapRescueClaimed = true
                    return true
                }
                return scrolled
            }
            
            // D-495: a second pointer lands mid-stream - the sequence dies, so neither this fallback nor
            // a later claim can classify across two fingers.
            MotionEvent.ACTION_POINTER_DOWN -> {
                touchTracker.onExtraPointerDown()
                return true
            }
            
            MotionEvent.ACTION_CANCEL -> return true
        }
        return super.onTouchEvent(ev)
    }
    
    override fun draw(canvas: Canvas) {
        super.draw(canvas)
        // D-488: while the reject drag has armed its zone, paint the same green styling D-247's
        // "Vergessen" zone uses - the semantic is the mirror image ("Behalten": release keeps the word,
        // nothing is blacklisted). Drawn before the G-04 zones below can never matter - the two drags
        // are mutually exclusive by direction, and rejectArmed is only ever true while the reject owns
        // the gesture. D-606: the "Groß gelernt: X" chip's release in this same zone *unlearns*, so its
        // overlay reads "Nicht lernen" instead - the two zones must never share one wording.
        if (rejectArmed) {
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), forgetPaint)
            val keepBaseline = height / 2f - (forgetTextPaint.descent() + forgetTextPaint.ascent()) / 2f
            val keepLabelRes = if (rejectKind == SuggestionController.Kind.LEARNED_CAPS_CONFIRM) {
                R.string.suggestion_caps_reject_label
            } else {
                R.string.suggestion_keep_label
            }
            canvas.drawText(context.getString(keepLabelRes), width / 2f, keepBaseline, forgetTextPaint)
        }
        // G-04 / D-247: while armed, paint the current drop zone over the visible bar (drawn after the
        // children, in view coordinates so it stays fixed regardless of horizontal scroll). FORGET only
        // ever arms for a LEARNED chip; BLACKLIST's own label differs by kind (an ordinary suggestion keeps
        // G-04's original "🗑 Delete", a LEARNED chip's deeper zone reads "Verbieten" instead).
        when (dragZone) {
            DragZone.FORGET -> {
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), forgetPaint)
                val baseline = height / 2f - (forgetTextPaint.descent() + forgetTextPaint.ascent()) / 2f
                canvas.drawText(context.getString(R.string.suggestion_forget_label), width / 2f, baseline, forgetTextPaint)
            }
            DragZone.BLACKLIST -> {
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), trashPaint)
                val labelRes = if (dragKind == SuggestionController.Kind.LEARNED) {
                    R.string.suggestion_forbid_label
                } else {
                    R.string.suggestion_trash_label
                }
                val baseline = height / 2f - (trashTextPaint.descent() + trashTextPaint.ascent()) / 2f
                canvas.drawText(context.getString(labelRes), width / 2f, baseline, trashTextPaint)
            }
            DragZone.NONE -> {}
        }
        // §56: the accepted word, if currently flying - drawn last so it is visible over the chips. Negative
        // y values (above the bar's own top edge) are deliberate and only reach the screen because root
        // (AdaptKeyService.onCreateInputView()) already disables clipChildren for the same reason the D-53
        // long-press popup escapes upward over this same bar - a sibling view's overflow is not clipped by
        // a ViewGroup with clipChildren = false, only its own explicit bounds would be.
        val word = flyWord
        if (word != null && flyTextPaint.alpha > 0) {
            val progress = flyProgress
            val y = height / 2f - progress * dp(FLY_RISE_DP)
            flyTextPaint.textSize = dp(FLY_BASE_TEXT_DP) * (1f - progress * FLY_SHRINK_FRACTION)
            canvas.drawText(word, flyOriginX, y, flyTextPaint)
        }
    }
    
    /**
     * §56 (replaces D-88's flat bar flash, per user feedback that it read as too minimal), §57 (anchored to
     * the accepted suggestion's own position, per further feedback that a fixed centre origin felt too
     * detached from the bar): the accepted word rises from where its own chip currently sits - or the bar's
     * horizontal centre when no matching chip is found (§57's own "ungefähre Position reicht" allowance,
     * see [originXFor]) - shrinking and fading out as it exits upward past the bar's own top edge. Visible,
     * but deliberately subtle ([FLY_RISE_DP] is modest, [FLY_DURATION_MS] short). Played independently of
     * [de.froehlichmedia.adaptkey.keyboard.AdaptKeyboardView.playSuggestionAcceptedSound] - always,
     * regardless of whether key-press sound (D-05) is on. A flight already in progress is replaced outright
     * rather than left to layer with the new one.
     */
    fun flyAccepted(word: String) {
        flyAnimator?.cancel()
        flyWord = word
        flyOriginX = originXFor(word)
        flyAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = FLY_DURATION_MS
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                flyProgress = it.animatedValue as Float
                flyTextPaint.color = flyColor
                flyTextPaint.alpha = ((1f - flyProgress) * 255).toInt().coerceIn(0, 255)
                invalidate()
            }
            start()
        }
    }
    
    /**
     * §57: the horizontal centre (in this view's own coordinates, i.e. already offset by [scrollX]) of the
     * currently displayed chip whose [SuggestionController.DisplayItem.word] matches [word] - the tapped
     * suggestion for a bar-tap acceptance, or (since [notifySuggestionAccepted] fires before the bar's next
     * refresh) still the top suggestion chip for an autocorrect-on-commit acceptance, when it happens to be
     * the same word. Falls back to the bar's own horizontal centre when no chip matches (the exact
     * "ungefähre Position reicht" case named in the request) rather than searching further or guessing.
     */
    private fun originXFor(word: String): Float {
        val index = items.indexOfFirst { it.word.equals(word, ignoreCase = true) }
        val child = if (index >= 0) container.getChildAt(index) else null
        return if (child != null) (child.left + child.right) / 2f - scrollX else width / 2f
    }
    
    /**
     * Maps a touch x (in this view's coordinates) to whichever entry is displayed there (D-488's reject
     * drag needs the confirm chip; [draggableItemAt] narrows to its own draggable kinds).
     * 
     * @param viewX the touch x in view coordinates
     * @return the entry at that position, or null for a gap or an empty bar
     */
    private fun itemAt(viewX: Float): SuggestionController.DisplayItem? {
        val child = childAt(viewX) ?: return null
        return items.getOrNull(container.indexOfChild(child))
    }
    
    /**
     * D-655: the chip View at a touch x (in this view's coordinates) - [itemAt] maps it back to its
     * entry; the tap rescue needs the View itself so the release can check the tag still shows the
     * item the user saw at DOWN.
     */
    private fun childAt(viewX: Float): View? {
        val contentX = viewX + scrollX
        for (index in 0 until container.childCount) {
            val child = container.getChildAt(index)
            if (contentX >= child.left && contentX <= child.right) {
                return child
            }
        }
        return null
    }
    
    /**
     * Maps a touch x (in this view's coordinates) to the draggable suggestion under it (G-04 / D-247).
     * 
     * @param viewX the touch x in view coordinates
     * @return the ordinary or LEARNED entry at that position, or null for the verbatim chip, a
     *         CLIPBOARD/CREDENTIAL chip, a gap, or an empty bar
     */
    private fun draggableItemAt(viewX: Float): SuggestionController.DisplayItem? {
        val item = itemAt(viewX) ?: return null
        return if (item.kind == SuggestionController.Kind.NORMAL || item.kind == SuggestionController.Kind.LEARNED) {
            item
        } else {
            null
        }
    }
    
    private fun setDragZone(value: DragZone) {
        if (dragZone != value) {
            dragZone = value
            invalidate()
        }
    }
    
    private fun cancelDrag() {
        dragWord = null
        dragKind = null
        dragIntercepting = false
        // D-144: setItems() (a fresh suggestion refresh mid-gesture) also calls this - a stale downward-swipe
        // interception should not carry over into whatever now occupies the bar.
        swipeDownIntercepting = false
        // D-488: same staleness reasoning for the reject drag - a bar rebuild mid-gesture cancels it.
        // D-606: the kind rides along, so a cancelled claim cannot leak into the next release's dispatch.
        rejectWord = null
        rejectKind = null
        rejectIntercepting = false
        rejectArmed = false
        setDragZone(DragZone.NONE)
    }
    
    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
    
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        // §56: an in-flight animation must not keep posting invalidate() against a detached view.
        flyAnimator?.cancel()
        touchActive = false
    }
    
    companion object {
        
        // §56: how far the accepted word rises (in dp, from the bar's vertical centre) and how long the
        // whole flight takes - both deliberately modest ("dezent") so it stays a quiet confirmation rather
        // than something that draws attention on every single acceptance.
        private const val FLY_RISE_DP = 34
        private const val FLY_DURATION_MS = 380L
        private const val FLY_BASE_TEXT_DP = 15
        private const val FLY_SHRINK_FRACTION = 0.22f
        
        // D-362: the loading chip's own size (vs. every ordinary chip's plain 16f) and dot-tick timing.
        private const val LOADING_TEXT_SP = 20f
        private const val LOADING_TICK_MS = 400L
        private const val LOADING_MAX_DOTS = 3
        
        // D-564: the feature-tip pill's own shaping - a fully-round capsule corner (half the bar's
        // 44dp row, vertically inset by the same 4dp on top and bottom) and an 8dp trailing gap so
        // the pinned takeover chip keeps a little air against whatever neighbour follows it later.
        private const val FEATURE_TIP_CORNER_RADIUS_DP = 18
        
        /** D-684: the language label's size compared with the word's. */
        private const val LANGUAGE_LABEL_SCALE = 0.65f
        private const val FEATURE_TIP_VERTICAL_INSET_DP = 4
        private const val FEATURE_TIP_TRAILING_GAP_DP = 8
    }
}
