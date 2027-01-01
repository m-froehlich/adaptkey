// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.TextView
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.codemode.CodeModeSign
import de.froehlichmedia.adaptkey.gesture.SwipeDirection
import de.froehlichmedia.adaptkey.gesture.SwipeGesture
import de.froehlichmedia.adaptkey.gesture.TouchSequenceTracker
import de.froehlichmedia.adaptkey.theme.Skin
import de.froehlichmedia.adaptkey.theme.SkinResolver

/**
 * §48 / §51: the swipe-up extra row - the buttons needed while writing, and a three-dot menu (right edge),
 * revealed above the suggestion bar (the topmost row while open) by an upward swipe anywhere on the
 * keyboard (mirroring G-03's downward-dismiss-anywhere).
 * 
 * D-267: the clear-clipboard button (§69) that used to sit here moved into the suggestion bar itself,
 * shown only alongside the clipboard chips it actually clears - see
 * [de.froehlichmedia.adaptkey.suggestion.SuggestionBarView]'s own KDoc.
 * 
 * D-189: renamed from `SettingsRowView` - the row grew well past its original settings-button-only purpose
 * (emoji/clear-clipboard/touch-zone/credential-mode/URL-mode buttons all followed), and "settings" as the
 * name kept reading as narrower than what the row actually does, by direct request.
 * 
 * D-713: buttons that belong to the focused field (login suggestions, keyboard for web addresses) sit in the suggestion bar's row, see
 * [de.froehlichmedia.adaptkey.suggestion.FieldModeButton]; what is rarely needed (settings, touch zones) sits in the three-dot menu.
 * 
 * D-132 (second pass - the first attempt below didn't fix the reported "pops in" complaint): the row sits
 * in the same parent [android.widget.LinearLayout] as the suggestion bar and keyboard *below* it, so the
 * originally-D-86-inspired "jump `layoutParams.height` to the target immediately, only animate content
 * afterwards" approach made the suggestion bar and keyboard visibly jump down by the row's full height the
 * instant the swipe was recognised - the row's own background was never actually the problem (it happens
 * to match the root view's own background colour exactly, so it was never visually distinguishable in the
 * first place; the *device-visible* pop was the sibling views jumping, not a background appearing). D-86's
 * "resize right away" shortcut works for [AdaptKeyboardView]'s own self-contained page-slide, which has no
 * siblings to push around - it does not transfer to a row stacked above other views.
 * 
 * Fixed properly: [layoutParams] `height` itself is now animated (`ValueAnimator.ofInt` +
 * `requestLayout()` per frame, the standard Android pattern for an animatable view height - there is no
 * dedicated height property to animate directly), so the suggestion bar and keyboard shift down/up in the
 * very same motion as the row's own growth. [content] keeps a *fixed* [ROW_HEIGHT_DP] height, anchored to
 * the row's bottom edge (`Gravity.BOTTOM`) rather than stretching with it - as the row's own (animating,
 * smaller-than-`content`) bounds clip `content` (a `ViewGroup`'s default `clipChildren`), progressively more
 * of it becomes visible from the bottom up as the row grows, which is what makes the buttons read as
 * sliding up into place without any separate `translationY` animation being needed at all.
 * 
 * D-144: a downward swipe anywhere on the row (over any button, or the gaps between them) notifies
 * [onSwipeDown] - mirroring [AdaptKeyboardView]'s own G-03 swipe-down-to-dismiss, which previously only
 * reacted on the keyboard's own key field, not this row.
 */
class ExtraRowView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {
    
    /** Invoked when the emoji button is tapped. */
    fun interface OnEmojiClickListener {
        
        fun onEmojiClick()
    }
    
    /** D-713: invoked when the three-dot button is tapped. */
    fun interface OnMenuClickListener {
        
        fun onMenuClick()
    }
    
    /** D-532: invoked when the glide-typing toggle button is tapped. */
    fun interface OnGlideToggleClickListener {
        
        fun onGlideToggleClick()
    }
    
    /** D-694: invoked when the mini-LLM toggle button is tapped. */
    fun interface OnLlmToggleClickListener {
        
        fun onLlmToggleClick()
    }
    
    /** D-673: invoked when the proofreading button is tapped. */
    fun interface OnProofreadClickListener {
        
        fun onProofreadClick()
    }
    
    /** D-676: invoked when the clipboard history's button is tapped. */
    fun interface OnClipboardClickListener {
        
        fun onClipboardClick()
    }
    
    /** D-729: invoked when the mode button is tapped. */
    fun interface OnModeClickListener {
        
        fun onModeClick()
    }
    
    /**
     * D-729: the modes in effect for the focused field.
     *
     * @property isIncognito D-669: whether nothing is learned here, set by the app or by hand
     * @property isCode whether the code mode is on
     * @property isCodeForApp whether it is on because the app is remembered
     */
    data class Modes(val isIncognito: Boolean = false, val isCode: Boolean = false, val isCodeForApp: Boolean = false)
    
    /** D-144: invoked when a downward swipe anywhere on the row dismisses/closes, mirroring G-03. */
    fun interface OnSwipeDownListener {
        
        fun onSwipeDown()
    }
    
    var onEmojiClick: OnEmojiClickListener? = null
    
    var onMenuClick: OnMenuClickListener? = null
    
    var onGlideToggleClick: OnGlideToggleClickListener? = null
    
    var onLlmToggleClick: OnLlmToggleClickListener? = null
    
    var onModeClick: OnModeClickListener? = null
    
    var onProofreadClick: OnProofreadClickListener? = null
    
    var onClipboardClick: OnClipboardClickListener? = null
    
    var onSwipeDown: OnSwipeDownListener? = null
    
    /** Whether the row is currently open (or mid-opening); false once fully closed. */
    var isOpen: Boolean = false
        private set
    
    private var skin: Skin = SkinResolver.original(context)
    
    /**
     * D-156: reflects whether the live D-24 touch-zone overlay is currently showing on the keyboard itself (as opposed to
     * [de.froehlichmedia.adaptkey.settings.TouchModelActivity]'s own, separate preview keyboard). D-713: its switch is in the menu, so
     * the three-dot button shows the state.
     */
    var touchZoneVisible: Boolean = false
        set(value) {
            field = value
            menuButton.background = buttonBackground(value)
        }
    
    /**
     * D-532: reflects whether glide typing is currently enabled (the `d516_glide_typing` setting) -
     * the button's background shows it. The
     * service sets this from its settings reload and again directly on a tap, so the button always
     * agrees with the setting itself (which the tap writes straight to the preferences).
     */
    var glideTypingActive: Boolean = false
        set(value) {
            field = value
            glideToggleButton.background = buttonBackground(value)
        }
    
    /** D-694: reflects whether the mini-LLM is switched on and has a model; the button's background shows it. */
    var llmActive: Boolean = false
        set(value) {
            field = value
            llmToggleButton.background = buttonBackground(value)
            llmToggleButton.setTextColor(llmTextColor(value))
        }
    
    /** D-729: the modes in effect, whatever switched them on. The mode button shows them. */
    var modes: Modes = Modes()
        set(value) {
            if (field == value) {
                return
            }
            field = value
            showModes()
        }
    
    /**
     * D-669: while incognito is effective the row is pinned - the mode button's menu is its only off-switch, so the
     * D-144 swipe-down dismiss claims nothing here (the service's [dismissKeyboardOrCloseExtraRow]
     * counterpart skips its own row-close step as well). The emoji panel's D-507 escape is unaffected:
     * the service still dismisses from the panel, and this suspension only ever concerns this row's own
     * close gesture.
     */
    var swipeDownSuspended: Boolean = false
    
    /** D-673: whether the text of this field can be proofread; without it the button takes no room. */
    var proofreadButtonVisible: Boolean = false
        set(value) {
            field = value
            proofreadButton.visibility = if (value) View.VISIBLE else View.GONE
            placeButtons(placedWidth)
        }
    
    /**
     * D-472: whether the emoji panel is currently showing - [emojiButton] doubles as the "return to
     * keyboard" button while true, so its own glyph swaps to match (the panel's former back button, itself
     * removed, used to sit at the same spot the emoji button was tapped from - see
     * [de.froehlichmedia.adaptkey.emoji.EmojiPanelView]'s own KDoc). [onEmojiClick] still fires unchanged
     * either way; the caller (the one place that actually knows the current surface) decides what a tap
     * means from there.
     */
    var emojiPanelActive: Boolean = false
        set(value) {
            field = value
            emojiButton.text = if (value) BACK_TO_KEYBOARD_ICON else EMOJI_ICON
            emojiButton.contentDescription = if (value) context.getString(R.string.d713_back_to_keyboard) else EMOJI_DESCRIPTION
        }
    
    /** D-676: whether there is a clipboard history to open; without one the button takes no room. */
    var clipboardButtonVisible: Boolean = false
        set(value) {
            if (field == value) {
                return
            }
            field = value
            clipboardButton.visibility = if (value) View.VISIBLE else View.GONE
            placeButtons(placedWidth)
        }
    
    /** D-676: whether the clipboard history is showing; its button then leads back to the keys, like the emoji button (D-472). */
    var clipboardPanelActive: Boolean = false
        set(value) {
            field = value
            clipboardButton.text = if (value) BACK_TO_KEYBOARD_ICON else CLIPBOARD_ICON
            clipboardButton.contentDescription = context.getString(if (value) R.string.d713_back_to_keyboard else R.string.d676_title)
        }
    
    private val buttonSizePx = dp(BUTTON_SIZE_DP)
    
    /** The row width the buttons are placed for, 0 before the first layout. */
    private var placedWidth = 0
    
    private val emojiButton = buttonFor(EMOJI_ICON) { onEmojiClick?.onEmojiClick() }.apply {
        contentDescription = EMOJI_DESCRIPTION
    }
    private val menuButton = buttonFor(MENU_ICON, R.string.d713_menu) { onMenuClick?.onMenuClick() }
    
    // D-532: the glide-typing toggle. Same glyph as the settings screen's own glide switch icon ([GLIDE_ICON]), so the shortcut and
    // the setting read as one function.
    private val glideToggleButton = buttonFor(GLIDE_ICON, R.string.d516_glide_typing_title) { onGlideToggleClick?.onGlideToggleClick() }
    
    // D-694: the mini-LLM's switch, labelled in letters because no glyph says it, and in the amber of the words it changes.
    private val llmToggleButton = buttonFor(LlmSign.text(context), R.string.c06_model_title) { onLlmToggleClick?.onLlmToggleClick() }.apply {
        setTextColor(llmTextColor(false))
    }
    
    // D-729: opens the menu with the modes, in the place of D-669's incognito toggle.
    private val modeButton = buttonFor(MODES_ICON, R.string.d729_modes) { onModeClick?.onModeClick() }
    
    private val proofreadButton = buttonFor(PROOFREAD_ICON, R.string.d673_title) { onProofreadClick?.onProofreadClick() }.apply {
        visibility = View.GONE
    }
    
    private val clipboardButton = buttonFor(CLIPBOARD_ICON, R.string.d676_title) { onClipboardClick?.onClipboardClick() }.apply {
        visibility = View.GONE
    }
    
    /** From the left edge inwards. */
    private val startButtons = listOf(emojiButton, proofreadButton, clipboardButton)
    
    /** From the right edge inwards: what switches a mode, while functions are on the left (D-729). */
    private val endButtons = listOf(menuButton, modeButton, llmToggleButton, glideToggleButton)
    
    private val content = FrameLayout(context)
    
    /** The row is never higher than this; a wide keyboard on a low screen has lower rows (D-716). */
    var maxHeightPx: Int = Int.MAX_VALUE
        set(value) {
            if (field == value) {
                return
            }
            field = value
            content.layoutParams = content.layoutParams.apply { height = openHeightPx }
            if (isOpen && heightAnimator == null) {
                layoutParams = layoutParams.apply { height = openHeightPx }
            }
        }
    
    /** The height of the open row. */
    private val openHeightPx: Int
        get() = dp(ROW_HEIGHT_DP).coerceAtMost(maxHeightPx)
    
    private var heightAnimator: ValueAnimator? = null
    
    // D-144: downward-swipe-to-dismiss state, mirroring SuggestionBarView's own D-144 handling and
    // AdaptKeyboardView's resolveSwipe() two-stage claim-early/confirm-late pattern.
    private var touchDownX = 0f
    private var touchDownY = 0f
    private var swipeDownIntercepting = false
    private val interceptThresholdPx = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val swipeDownThresholdPx = dp(110).toFloat()
    
    // D-495: single-pointer-per-gesture tracking - the same tap-composition guard AdaptKeyboardView's
    // own touch path got. Without it, a second finger landing while the first is down (overlapping
    // fast taps) leaves touchDownX/Y pointing at the first finger while a later event's coordinates
    // belong to the second - composing two taps into one displacement, i.e. a phantom swipe-down
    // (row close / keyboard dismiss) measured across two different fingers.
    private val touchTracker = TouchSequenceTracker()
    
    init {
        content.setBackgroundColor(skin.extraRowBackground)
        for (button in startButtons + endButtons) {
            content.addView(button, LayoutParams(buttonSizePx, buttonSizePx, Gravity.CENTER_VERTICAL))
        }
        placeButtons(0)
        // D-132: a fixed height, bottom-anchored - see the class KDoc for why this (not a translationY
        // slide) is what actually makes the buttons read as rising into place as the row itself grows.
        addView(content, LayoutParams(LayoutParams.MATCH_PARENT, dp(ROW_HEIGHT_DP), Gravity.BOTTOM))
        visibility = View.GONE
    }
    
    /**
     * D-144: claims a downward swipe away from whichever button would otherwise track it as a press
     * (every button here is plain-clickable) - the same early-claim reasoning
     * [de.froehlichmedia.adaptkey.suggestion.SuggestionBarView] uses for its own D-144 handling and
     * [AdaptKeyboardView.resolveSwipe] already uses for the keyboard body.
     */
    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchTracker.onDown(ev.getPointerId(ev.actionIndex))
                touchDownX = ev.x
                touchDownY = ev.y
                swipeDownIntercepting = false
            }
            
            MotionEvent.ACTION_MOVE -> {
                // D-495: classify only a live, still-single-pointer sequence, and only against the
                // tracked pointer's own coordinates - never another finger's position measured against
                // this finger's origin.
                val pointerIndex = ev.findPointerIndex(touchTracker.trackedPointerId)
                if (!touchTracker.hasSequence || pointerIndex < 0) {
                    return super.onInterceptTouchEvent(ev)
                }
                val direction = SwipeGesture.classify(
                    ev.getX(pointerIndex) - touchDownX,
                    ev.getY(pointerIndex) - touchDownY,
                    interceptThresholdPx
                )
                // D-669: while the incognito mode pins the row, its swipe-down dismiss claims nothing -
                // the toggle is the only off-switch.
                if (direction == SwipeDirection.DOWN && !swipeDownSuspended) {
                    swipeDownIntercepting = true
                    return true
                }
            }
            
            // D-495: a second pointer lands - the sequence dies, and an already-claimed swipe-down
            // drops with it (it can no longer be this finger's own continuous motion).
            MotionEvent.ACTION_POINTER_DOWN -> {
                touchTracker.onExtraPointerDown()
                swipeDownIntercepting = false
                return true
            }
        }
        return super.onInterceptTouchEvent(ev)
    }
    
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (swipeDownIntercepting) {
            when (ev.actionMasked) {
                MotionEvent.ACTION_POINTER_DOWN -> {
                    // D-495: a second finger lands - the claimed gesture was never this finger's own
                    // continuous motion, so it is dropped outright instead of being classified from
                    // mixed-finger coordinates at release.
                    swipeDownIntercepting = false
                    touchTracker.onExtraPointerDown()
                    return true
                }
                
                MotionEvent.ACTION_UP -> {
                    val pointerIndex = ev.findPointerIndex(touchTracker.trackedPointerId)
                    val direction = if (touchTracker.ownsRelease(ev.getPointerId(ev.actionIndex)) && pointerIndex >= 0) {
                        SwipeGesture.classify(
                            ev.getX(pointerIndex) - touchDownX,
                            ev.getY(pointerIndex) - touchDownY,
                            swipeDownThresholdPx
                        )
                    } else {
                        SwipeDirection.NONE
                    }
                    touchTracker.end()
                    swipeDownIntercepting = false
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
        // row's own empty background (not on any button) is never offered to a clickable child, so
        // ViewGroup's own dispatch never establishes a touch target for it at ACTION_DOWN. Per Android's own
        // documented dispatchTouchEvent() contract, onInterceptTouchEvent() is only re-consulted for a later
        // event when a touch target already exists ("intercepted = mFirstTouchTarget == null ||
        // onInterceptTouchEvent(ev)" only runs that check at all when a target is present; otherwise it is
        // forced true and every event goes straight to this view's own onTouchEvent()) - so the
        // ACTION_MOVE-based detection in onInterceptTouchEvent() above is structurally *unreachable* for
        // exactly this case, no matter how correct it is. Claiming ACTION_DOWN alone (this fix's first
        // attempt) was not enough on its own: it satisfied the "someone claims it" requirement, but the
        // swipe-direction check itself still only lived in onInterceptTouchEvent(), which this exact
        // scenario never calls again. This branch is the necessary, fully self-contained fallback: it
        // re-implements the same detection directly against whichever events onTouchEvent() itself receives,
        // only ever reached when nothing else claimed the gesture (a touch landing on a button is claimed by
        // the button itself long before dispatch would reach here).
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> return true
            
            // D-495 follow-up (review §514): the fallback path must kill the sequence on a second finger
            // exactly like onInterceptTouchEvent's own (and SuggestionBarView's fallback does) - a
            // gap-started stream otherwise survives the overlap and can still arm/fire a swipe-down from
            // an overlapped stream, while the same gesture starting over a button is dropped.
            MotionEvent.ACTION_POINTER_DOWN -> {
                swipeDownIntercepting = false
                touchTracker.onExtraPointerDown()
                return true
            }
            
            MotionEvent.ACTION_MOVE -> {
                // D-495: the same live-sequence and tracked-pointer guard as onInterceptTouchEvent's own
                // MOVE - the fallback path must not arm a swipe-down from a second finger's coordinates.
                val pointerIndex = ev.findPointerIndex(touchTracker.trackedPointerId)
                if (!touchTracker.hasSequence || pointerIndex < 0) {
                    return true
                }
                if (SwipeGesture.classify(
                        ev.getX(pointerIndex) - touchDownX,
                        ev.getY(pointerIndex) - touchDownY,
                        interceptThresholdPx
                    ) == SwipeDirection.DOWN && !swipeDownSuspended
                ) {
                    swipeDownIntercepting = true
                }
                return true
            }
            
            MotionEvent.ACTION_CANCEL -> return true
        }
        return super.onTouchEvent(ev)
    }
    
    /**
     * Reveals the row: animates its reserved layout height from 0 up to [ROW_HEIGHT_DP], so the suggestion
     * bar/keyboard below it shift down in the same motion as the row's own content becoming visible.
     */
    fun open() {
        if (isOpen) {
            return
        }
        isOpen = true
        visibility = View.VISIBLE
        animateHeight(from = 0, to = openHeightPx) {}
    }
    
    /**
     * Animates the reserved height back down to 0. [onClosed] runs once fully collapsed (also invoked
     * synchronously when already closed).
     */
    fun close(onClosed: () -> Unit = {}) {
        if (!isOpen) {
            onClosed()
            return
        }
        isOpen = false
        animateHeight(from = openHeightPx, to = 0) {
            visibility = View.GONE
            onClosed()
        }
    }
    
    /**
     * Resets the row to closed with no animation - a fresh keyboard presentation should never carry over
     * an extra row left open from a previous session (e.g. the keyboard was dismissed some other way while
     * the row was showing).
     */
    fun closeImmediately() {
        // Already fully closed: nothing to reset (avoids a requestLayout on every keyboard show).
        if (!isOpen && heightAnimator == null && visibility == View.GONE && (layoutParams?.height ?: 0) == 0) {
            swipeDownIntercepting = false
            return
        }
        heightAnimator?.cancel()
        heightAnimator = null
        isOpen = false
        swipeDownIntercepting = false
        visibility = View.GONE
        layoutParams = layoutParams?.apply { height = 0 }
        requestLayout()
    }
    
    /**
     * How much taller (positive) or shorter (negative) the row's reserved height will be once a running
     * open/close animation ends - 0 when idle. Lets the service report the final keyboard top to the host
     * app once instead of on every animation frame.
     */
    val pendingHeightDeltaPx: Int
        get() {
            if (heightAnimator == null) {
                return 0
            }
            val target = if (isOpen) openHeightPx else 0
            return target - (layoutParams?.height ?: 0)
        }
    
    /**
     * D-132: animates [layoutParams]' `height` itself from [from] to [to] px, so the row's reserved space
     * in its parent [android.widget.LinearLayout] grows/shrinks smoothly (the standard `ValueAnimator.ofInt`
     * + `requestLayout()`-per-frame pattern - there is no dedicated Android height property to animate).
     */
    private fun animateHeight(from: Int, to: Int, onEnd: () -> Unit) {
        heightAnimator?.cancel()
        layoutParams = layoutParams.apply { height = from }
        requestLayout()
        val animator = ValueAnimator.ofInt(from, to)
        animator.duration = SLIDE_DURATION_MS
        animator.addUpdateListener {
            layoutParams = layoutParams.apply { height = it.animatedValue as Int }
            requestLayout()
        }
        animator.addListener(object : AnimatorListenerAdapter() {
            
            override fun onAnimationEnd(animation: Animator) {
                heightAnimator = null
                onEnd()
            }
        })
        heightAnimator = animator
        animator.start()
    }
    
    private fun buttonBackground(active: Boolean): GradientDrawable {
        return GradientDrawable().apply {
            setColor(if (active) skin.extraRowButtonActive else skin.extraRowButton)
            cornerRadius = dp(skin.buttonCornerRadiusDp.toInt()).toFloat()
        }
    }
    
    /** D-729: incognito comes first, as it is about privacy; the code mode still shows in the suggestion bar then. */
    private fun showModes() {
        modeButton.text = when {
            modes.isIncognito -> INCOGNITO_ICON
            modes.isCode -> CodeModeSign.text(context, modes.isCodeForApp)
            else -> MODES_ICON
        }
        val isActive = modes.isIncognito || modes.isCode
        modeButton.setTextColor(if (isActive) skin.extraRowActiveText else skin.extraRowButtonText)
        modeButton.background = buttonBackground(isActive)
        val active = listOfNotNull(
            R.string.d669_extra_row_incognito.takeIf { modes.isIncognito },
            (if (modes.isCodeForApp) R.string.d729_code_mode_app else R.string.d729_code_mode).takeIf { modes.isCode }
        )
        val title = context.getString(R.string.d729_modes)
        modeButton.contentDescription = if (active.isEmpty()) title else active.joinToString(prefix = "$title: ") { context.getString(it) }
    }
    
    /** The mini-LLM's amber, darker on a light button so that the small letters stay readable. */
    private fun llmTextColor(active: Boolean): Int {
        val isLight = Skin.luminance(if (active) skin.extraRowButtonActive else skin.extraRowButton) > 0.5f
        return if (isLight) context.getColor(R.color.llm_button_text_on_light) else skin.barTier3Text
    }
    
    private fun buttonFor(glyph: CharSequence, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = glyph
            gravity = Gravity.CENTER
            setTextColor(skin.extraRowButtonText)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, glyphSizePx(context))
            background = buttonBackground(false)
            isClickable = true
            setOnClickListener { onClick() }
        }
    }
    
    /**
     * D-669: [buttonFor] with a TalkBack content description, as the glyph is the sole visual.
     */
    private fun buttonFor(glyph: CharSequence, descriptionRes: Int, onClick: () -> Unit): TextView {
        return buttonFor(glyph, onClick).apply {
            contentDescription = context.getString(descriptionRes)
        }
    }
    
    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
    
    /** Re-colours the row and its buttons (active states kept) from [newSkin]. */
    fun applySkin(newSkin: Skin) {
        skin = newSkin
        content.setBackgroundColor(newSkin.extraRowBackground)
        for (button in listOf(emojiButton, proofreadButton, clipboardButton)) {
            button.setTextColor(newSkin.extraRowButtonText)
            button.background = buttonBackground(false)
        }
        menuButton.background = buttonBackground(touchZoneVisible)
        glideToggleButton.background = buttonBackground(glideTypingActive)
        llmToggleButton.background = buttonBackground(llmActive)
        for (button in listOf(menuButton, glideToggleButton)) {
            button.setTextColor(newSkin.extraRowButtonText)
        }
        llmToggleButton.setTextColor(llmTextColor(llmActive))
        showModes()
    }
    
    /**
     * Places the visible buttons at both edges of the row. The gaps shrink where the row is too narrow for all of them.
     *
     * @param rowWidth the row's width in pixels, 0 before the first layout
     */
    private fun placeButtons(rowWidth: Int) {
        placedWidth = rowWidth
        val visible = startButtons.count { it.visibility != View.GONE } + endButtons.size
        val fitting = (rowWidth - visible * buttonSizePx) / (visible + 1)
        val gap = if (rowWidth > 0) dp(BUTTON_MARGIN_DP).coerceAtMost(fitting.coerceAtLeast(0)) else dp(BUTTON_MARGIN_DP)
        for ((buttons, edge) in listOf(startButtons to Gravity.START, endButtons to Gravity.END)) {
            buttons.filter { it.visibility != View.GONE }.forEachIndexed { index, button ->
                button.layoutParams = (button.layoutParams as LayoutParams).apply {
                    gravity = edge or Gravity.CENTER_VERTICAL
                    marginStart = if (edge == Gravity.START) gap + index * (buttonSizePx + gap) else 0
                    marginEnd = if (edge == Gravity.END) gap + index * (buttonSizePx + gap) else 0
                }
            }
        }
    }
    
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        if (width != placedWidth) {
            placeButtons(width)
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }
    
    companion object {
        
        /** D-732: the size of a button's sign. It follows the user's font size only as far as the button, which does not grow, has room. */
        internal fun glyphSizePx(context: Context): Float {
            val metrics = context.resources.displayMetrics
            return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 22f, metrics).coerceAtMost(MAX_GLYPH_DP * metrics.density)
        }
        
        private const val MAX_GLYPH_DP = 26
        
        /** The row's open height in dp, matching the suggestion bar's own height. */
        const val ROW_HEIGHT_DP = 44
        
        private const val BUTTON_SIZE_DP = 36
        private const val BUTTON_MARGIN_DP = 7
        // D-472: matches EmojiPanelView's own former back-button glyph, so the relocated button reads as
        // "the same button, moved" rather than a new, different action. Shared with AdaptKeyboardView's
        // D-507 bottom-row emoji slot, so the two entry points can never drift apart glyph-wise.
        internal const val EMOJI_ICON = "😊"
        private const val BACK_TO_KEYBOARD_ICON = "⌨"
        private const val MENU_ICON = "⋮"
        
        /** The same in every language. */
        private const val EMOJI_DESCRIPTION = "Emoji"
        // D-532: the glide-typing icon - the wavy dash (U+3030), the one continuous stroke drawn across
        // the letters, standing in for Gboard-style gesture typing. A deliberate Unicode glyph rather
        // than a bundled image asset (the D-361-followup precedent: no asset pipeline, no extra
        // licence), shared by this button and the settings screen's own glide switch so the two can
        // never drift apart. No standard single icon for glide typing exists in Unicode; among the
        // stroke/wave candidates this is the boldest-shaped one (the thin mathematical/arrows glyphs
        // were already rejected once for reading too faint on a real device, D-361-followup v2).
        internal const val GLIDE_ICON = "〰"
        
        private const val PROOFREAD_ICON = "📝"
        private const val CLIPBOARD_ICON = "📋"
        
        /** D-729: the mode button while no mode is on. */
        internal const val MODES_ICON = "🎭"
        // D-669: the incognito icon - the dark sunglasses (U+1F576), the one incognito-shaped glyph every
        // user already knows from the private tabs that SEND the platform flag. Same deliberate-Unicode-
        // glyph precedent as GLIDE_ICON (no asset pipeline, no extra licence); the device list checks the
        // emoji-font rendering, with a vector drawable as the documented fallback if it renders
        // inconsistently across skins.
        // D-675 (user device feedback, 2026-12-22): 🕶 read as "three dots" at the corner of the eye -
        // the ellipsis/typing-indicator shape, wrongly suggesting "something is pending here". The icon
        // swaps to 🕵️ (U+1F575 + VS16, sleuth or spy) - the COMPLETE head with hat, collar and
        // sunglasses, the figure Firefox/Samsung's private modes draw, one codepoint up from 🕶 in the
        // same block and part of the D-664 RGI set, so the rendering is a known quantity on device.
        // D-669's vector-fallback note carries over unchanged.
        internal const val INCOGNITO_ICON = "🕵️"
        
        // D-58 precedent (AdaptKeyboardView's own page-slide): quick enough to stay snappy, slow enough
        // to actually be seen.
        private const val SLIDE_DURATION_MS = 180L
    }
}
