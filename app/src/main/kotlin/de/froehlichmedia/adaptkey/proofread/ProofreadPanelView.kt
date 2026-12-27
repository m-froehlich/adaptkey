// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.proofread

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.theme.Skin
import de.froehlichmedia.adaptkey.theme.SkinResolver

/**
 * D-673 (Proofread Panel): the panel above the keyboard's place. It shows the corrected text with every change marked, below it the
 * spellings of the word in focus and the button that writes everything into the field. Holds no state of its own: [render] shows
 * whatever the service hands over.
 */
class ProofreadPanelView(context: Context) : LinearLayout(context) {
    
    interface Listener {
        
        fun onClose()
        
        fun onCancelRun()
        
        /** @param position the tapped place in the text of the review */
        fun onFocus(position: Int)
        
        fun onStep(forward: Boolean)
        
        fun onChoose(choice: ProofreadReview.Choice)
        
        fun onEdit()
        
        fun onEditDone()
        
        fun onEditCancel()
        
        fun onApply()
    }
    
    /**
     * What the panel shows.
     *
     * @property showsOriginal whether a changed word has its original struck through in front of it
     * @property sentence the number of the sentence being checked and how many there are, or null while nothing runs
     * @property note a message below the text, or null
     * @property editing the word being typed, or null
     * @property isAllSelected whether the next letter replaces the whole typed word
     */
    data class State(
        val review: ProofreadReview,
        val showsOriginal: Boolean,
        val sentence: Pair<Int, Int>?,
        val note: String?,
        val editing: String?,
        val isAllSelected: Boolean
    )
    
    var listener: Listener? = null
    
    private var skin: Skin = SkinResolver.original(context)
    private var state: State? = null
    
    /** For every piece of the shown text: where it begins there, where in the review, and whether it stands for a whole word. */
    private class Piece(val shownStart: Int, val shownEnd: Int, val start: Int, val isWord: Boolean)
    
    private val pieces = ArrayList<Piece>()
    private var focusRange: IntRange? = null
    
    private val title = label(17f).apply {
        setText(R.string.d673_title)
        setTypeface(typeface, Typeface.BOLD)
    }
    private val close = icon("✕", R.string.d673_close) { listener?.onClose() }
    private val body = label(17f).apply {
        setLineSpacing(dp(3).toFloat(), 1f)
        setPadding(dp(12), dp(10), dp(12), dp(10))
    }
    private val scroll = ScrollView(context).apply {
        isFillViewport = true
        addView(body, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }
    private val note = label(14f)
    private val progress = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal)
    private val progressText = label(14f)
    private val cancel = button { listener?.onCancelRun() }.apply { setText(android.R.string.cancel) }
    private val progressRow = row(progressText to 1f, cancel to 0f)
    private val previous = icon("◀\uFE0E", R.string.d673_previous) { listener?.onStep(false) }
    private val original = button { listener?.onChoose(ProofreadReview.Choice.ORIGINAL) }
    private val correction = button { listener?.onChoose(ProofreadReview.Choice.CORRECTION) }
    private val typed = button { listener?.onChoose(ProofreadReview.Choice.TYPED) }
    private val edit = icon("✎", R.string.d673_retype) { listener?.onEdit() }
    private val next = icon("▶\uFE0E", R.string.d673_next) { listener?.onStep(true) }
    private val choiceRow = row(previous to 0f, original to 1f, correction to 1f, typed to 1f, edit to 0f, next to 0f)
    private val apply = button { listener?.onApply() }.apply { setTypeface(typeface, Typeface.BOLD) }
    private val applyRow = row(apply to 1f)
    private val back = icon("↩", R.string.d673_edit_cancel) { listener?.onEditCancel() }
    private val editedOriginal = label(15f).apply {
        gravity = Gravity.CENTER
        paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
    }
    private val done = button { listener?.onEditDone() }.apply { setText(R.string.d673_done) }
    private val editRow = row(back to 0f, editedOriginal to 1f, done to 0f)
    
    init {
        orientation = VERTICAL
        // The panel covers the app, so no touch may fall through.
        isClickable = true
        setPadding(dp(8), dp(4), dp(8), dp(8))
        addView(row(title to 1f, close to 0f))
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = dp(8) })
        addView(note, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { setMargins(dp(4), dp(8), dp(4), 0) })
        addView(progress, LayoutParams(LayoutParams.MATCH_PARENT, dp(6)).apply { topMargin = dp(8) })
        listOf(progressRow, choiceRow, applyRow, editRow).forEach { addView(it) }
        @Suppress("ClickableViewAccessibility")
        body.setOnTouchListener(::onBodyTouch)
        applySkin(skin)
    }
    
    /** Where the finger went down in the text; a scroll leaves it, a tap does not. */
    private var tapX = 0f
    private var tapY = 0f
    
    @Suppress("UNUSED_PARAMETER")
    private fun onBodyTouch(view: View, event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            tapX = event.x
            tapY = event.y
        } else if (event.actionMasked == MotionEvent.ACTION_UP && kotlin.math.hypot(event.x - tapX, event.y - tapY) < dp(12)) {
            positionAt(body.getOffsetForPosition(event.x, event.y))?.let { listener?.onFocus(it) }
        }
        return true
    }
    
    private fun positionAt(shown: Int): Int? =
        pieces.firstOrNull { shown in it.shownStart until it.shownEnd }?.let { if (it.isWord) it.start else it.start + shown - it.shownStart }
    
    /**
     * Shows a state. The scroll position stays, unless the word in focus would be out of sight.
     *
     * @param newState what to show
     */
    fun render(newState: State) {
        val focusBefore = state?.review?.focus?.start
        val hadEditing = state?.editing
        state = newState
        val review = newState.review
        val focus = review.focus
        val isEditing = newState.editing != null
        body.text = styledText(newState)
        note.text = newState.note
        note.visibility = if (newState.note != null && !isEditing) View.VISIBLE else View.GONE
        val isRunning = newState.sentence != null && !isEditing
        progress.visibility = if (isRunning) View.VISIBLE else View.GONE
        progressRow.visibility = progress.visibility
        newState.sentence?.let { (number, total) ->
            progress.max = total
            progress.progress = number - 1
            progressText.text = context.getString(R.string.d673_progress, number, total)
        }
        choiceRow.visibility = if (focus != null && !isEditing) View.VISIBLE else View.GONE
        if (focus != null) {
            show(original, focus.original, focus.choice == ProofreadReview.Choice.ORIGINAL)
            show(correction, focus.correction, focus.choice == ProofreadReview.Choice.CORRECTION)
            show(typed, focus.typed?.ifEmpty { DELETED }, focus.choice == ProofreadReview.Choice.TYPED)
            editedOriginal.text = focus.original
        }
        val stepAlpha = if (review.canStep) 1f else 0.35f
        listOf(previous, next).forEach { it.alpha = stepAlpha }
        applyRow.visibility = if (newState.sentence == null && !isEditing) View.VISIBLE else View.GONE
        apply.text = context.getString(R.string.d673_apply, review.changeCount)
        apply.isEnabled = review.changeCount > 0
        apply.alpha = if (apply.isEnabled) 1f else 0.5f
        editRow.visibility = if (isEditing) View.VISIBLE else View.GONE
        if (focus?.start != focusBefore || newState.editing != hadEditing) {
            post(::revealFocus)
        }
    }
    
    private fun show(button: TextView, text: String?, isChosen: Boolean) {
        button.visibility = if (text == null) View.GONE else View.VISIBLE
        button.text = text
        button.isSelected = isChosen
        button.background = buttonBackground(isChosen)
    }
    
    private fun styledText(state: State): CharSequence {
        val shown = SpannableStringBuilder()
        pieces.clear()
        focusRange = null
        for (segment in state.review.segments()) {
            val from = shown.length
            val word = segment.word
            if (word == null) {
                shown.append(segment.text)
                pieces.add(Piece(from, shown.length, segment.start, false))
                continue
            }
            val isFocus = word.start == state.review.focus?.start
            val editing = state.editing.takeIf { isFocus }
            if (word.isChanged && state.showsOriginal && editing == null) {
                shown.append(word.original)
                shown.style(from, StrikethroughSpan(), ForegroundColorSpan(skin.barQueryText))
                shown.append(' ')
            }
            val at = shown.length
            shown.append(editing?.plus(if (state.isAllSelected) "" else CARET) ?: word.shown.ifEmpty { DELETED })
            when {
                editing != null -> shown.style(at, ForegroundColorSpan(if (state.isAllSelected) skin.keyBackground else skin.barVerbatimText))
                word.choice == ProofreadReview.Choice.TYPED -> shown.style(at, ForegroundColorSpan(skin.barVerbatimText), StyleSpan(Typeface.BOLD))
                word.isChanged -> shown.style(at, ForegroundColorSpan(correctionColour()), StyleSpan(Typeface.BOLD))
                word.correction != null || word.typed != null -> shown.style(at, UnderlineSpan())
            }
            if (isFocus) {
                shown.style(at, BackgroundColorSpan(if (state.isAllSelected && editing != null) skin.barVerbatimText else chosenColour()))
                focusRange = at..shown.length
            }
            pieces.add(Piece(from, shown.length, word.start, true))
        }
        return shown
    }
    
    private fun SpannableStringBuilder.style(from: Int, vararg spans: Any) =
        spans.forEach { setSpan(it, from, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
    
    /** Scrolls no further than needed to show the word in focus and one line below it. */
    private fun revealFocus() {
        val range = focusRange ?: return
        val layout = body.layout ?: return
        val first = layout.getLineForOffset(range.first.coerceAtMost(layout.text.length))
        val last = (layout.getLineForOffset(range.last.coerceAtMost(layout.text.length)) + 1).coerceAtMost(layout.lineCount - 1)
        val top = body.totalPaddingTop + layout.getLineTop(first)
        val bottom = body.totalPaddingTop + layout.getLineBottom(last)
        if (bottom > scroll.scrollY + scroll.height) {
            scroll.scrollTo(0, (bottom - scroll.height).coerceAtMost(top))
        } else if (top < scroll.scrollY) {
            scroll.scrollTo(0, top)
        }
    }
    
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        // The keyboard has taken some of the room.
        post(::revealFocus)
    }
    
    /** Re-colours the panel from [newSkin]. */
    fun applySkin(newSkin: Skin) {
        skin = newSkin
        setBackgroundColor(newSkin.keyboardBackground)
        scroll.background = rounded(newSkin.keyBackground)
        listOf(title, body, close, previous, next, edit, back, original, cancel).forEach { it.setTextColor(newSkin.keyText) }
        listOf(note, progressText, editedOriginal).forEach { it.setTextColor(newSkin.keyHint) }
        correction.setTextColor(correctionColour())
        typed.setTextColor(newSkin.barVerbatimText)
        listOf(close, previous, next, edit, back, original, correction, typed, cancel).forEach { it.background = buttonBackground(it.isSelected) }
        listOf(apply, done).forEach {
            it.background = rounded(newSkin.accentKeyBackground)
            it.setTextColor(newSkin.accentKeyText)
        }
        progress.progressTintList = android.content.res.ColorStateList.valueOf(correctionColour())
        state?.let(::render)
    }
    
    /** The mini-LLM's amber; on a light panel the darker one of the extra row's button, so that whole words stay readable. */
    private fun correctionColour(): Int =
        if (Skin.luminance(skin.keyBackground) > 0.5f) context.getColor(R.color.llm_button_text_on_light) else skin.barTier3Text
    
    /** Behind the chosen spelling. In a dark skin the active colour of the buttons may be light, on which amber cannot be read. */
    private fun chosenColour(): Int =
        if (Skin.luminance(skin.keyBackground) > 0.5f) skin.extraRowButtonActive else ColorUtils.blendARGB(skin.keyBackground, skin.keyText, 0.2f)
    
    private fun buttonBackground(isChosen: Boolean) = rounded(if (isChosen) chosenColour() else skin.extraRowButton)
    
    private fun rounded(colour: Int) = GradientDrawable().apply {
        setColor(colour)
        cornerRadius = dp(skin.buttonCornerRadiusDp.toInt()).toFloat()
    }
    
    private fun label(size: Float) = TextView(context).apply { setTextSize(TypedValue.COMPLEX_UNIT_SP, size) }
    
    private fun button(onClick: () -> Unit): TextView = label(16f).apply {
        gravity = Gravity.CENTER
        minHeight = dp(BUTTON_HEIGHT_DP)
        setPadding(dp(10), 0, dp(10), 0)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.MIDDLE
        setOnClickListener { onClick() }
    }
    
    /** A button that is only as wide as it has to be, so that the words beside it get the room. */
    private fun icon(glyph: String, description: Int, onClick: () -> Unit): TextView = button(onClick).apply {
        text = glyph
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
        setPadding(0, 0, 0, 0)
        minWidth = dp(ICON_WIDTH_DP)
        contentDescription = context.getString(description)
    }
    
    private fun row(vararg views: Pair<View, Float>): LinearLayout = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(8), 0, 0)
        views.forEachIndexed { index, (view, weight) ->
            addView(view, LayoutParams(if (weight > 0f) 0 else LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, weight).apply { marginStart = if (index > 0) dp(6) else 0 })
        }
    }
    
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    
    private companion object {
        
        const val BUTTON_HEIGHT_DP = 44
        const val ICON_WIDTH_DP = 38
        const val CARET = "▏"
        
        /** Stands for a deleted word, so that it can still be tapped. */
        const val DELETED = "∅"
    }
}
