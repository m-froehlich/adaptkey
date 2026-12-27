// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Typeface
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
import de.froehlichmedia.adaptkey.gesture.SwipeDirection
import de.froehlichmedia.adaptkey.gesture.SwipeGesture
import de.froehlichmedia.adaptkey.gesture.TouchSequenceTracker
import de.froehlichmedia.adaptkey.theme.Skin
import de.froehlichmedia.adaptkey.theme.SkinResolver

/**
 * §48 / §51: the swipe-up extra row - the emoji button (left edge) and a settings gear (right edge),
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
 * D-532: the glide-typing toggle joins the right-edge pair - the glide icon directly left of the
 * settings gear (second from right, the user's own placement), flipping the `d516_glide_typing`
 * setting directly as a shortcut (persisted, so the settings screen's own switch always agrees).
 * The touch-zone toggle shifted one slot further left to make room.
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
    
    /** Invoked when the settings gear is tapped. */
    fun interface OnSettingsClickListener {
        
        fun onSettingsClick()
    }
    
    /** D-142: invoked when the credential-mode button is tapped. */
    fun interface OnCredentialModeClickListener {
        
        fun onCredentialModeClick()
    }
    
    /** D-156: invoked when the touch-zone-visualisation toggle button is tapped. */
    fun interface OnTouchZoneToggleClickListener {
        
        fun onTouchZoneToggleClick()
    }
    
    /** D-185: invoked when the URL-keyboard toggle button is tapped. */
    fun interface OnUrlModeToggleClickListener {
        
        fun onUrlModeToggleClick()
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
    
    /** D-669: invoked when the incognito toggle button is tapped. */
    fun interface OnIncognitoToggleClickListener {
        
        fun onIncognitoToggleClick()
    }
    
    /** D-144: invoked when a downward swipe anywhere on the row dismisses/closes, mirroring G-03. */
    fun interface OnSwipeDownListener {
        
        fun onSwipeDown()
    }
    
    var onEmojiClick: OnEmojiClickListener? = null
    
    var onSettingsClick: OnSettingsClickListener? = null
    
    var onCredentialModeClick: OnCredentialModeClickListener? = null
    
    var onTouchZoneToggleClick: OnTouchZoneToggleClickListener? = null
    
    var onUrlModeToggleClick: OnUrlModeToggleClickListener? = null
    
    var onGlideToggleClick: OnGlideToggleClickListener? = null
    
    var onLlmToggleClick: OnLlmToggleClickListener? = null
    
    var onIncognitoToggleClick: OnIncognitoToggleClickListener? = null
    
    var onProofreadClick: OnProofreadClickListener? = null
    
    var onSwipeDown: OnSwipeDownListener? = null
    
    /** Whether the row is currently open (or mid-opening); false once fully closed. */
    var isOpen: Boolean = false
        private set
    
    private var skin: Skin = SkinResolver.original(context)
    
    /**
     * D-142: reflects whether credential mode is currently active for the focused field, so the button's
     * own background shows the state - reliably-detected email/password fields set this without the
     * button ever being tapped; a weak-signal or undetected field only sets it once the user actually taps.
     */
    var credentialModeActive: Boolean = false
        set(value) {
            field = value
            credentialModeButton.background = credentialModeBackground(value)
        }
    
    /**
     * D-156: reflects whether the live D-24 touch-zone overlay is currently showing on the keyboard itself
     * (as opposed to [de.froehlichmedia.adaptkey.settings.TouchModelActivity]'s own, separate preview
     * keyboard) - the button's background mirrors [credentialModeButton]'s own active/inactive styling.
     */
    var touchZoneVisible: Boolean = false
        set(value) {
            field = value
            touchZoneToggleButton.background = credentialModeBackground(value)
        }
    
    /**
     * D-185: reflects whether the URL keyboard is currently active for the focused field (vs. toggled off
     * to the ordinary letter keyboard while still inside the same URL field) - the button's background
     * mirrors [credentialModeButton]'s own active/inactive styling. Independent of [urlModeButtonVisible]:
     * a URL field always starts with this true (D-185's own "defaults to on" rule), so it only actually
     * matters once the row has been opened and the user can see it.
     */
    var urlModeActive: Boolean = false
        set(value) {
            field = value
            urlModeToggleButton.background = credentialModeBackground(value)
        }
    
    /**
     * D-532: reflects whether glide typing is currently enabled (the `d516_glide_typing` setting) -
     * the button's background mirrors [credentialModeButton]'s own active/inactive styling. The
     * service sets this from its settings reload and again directly on a tap, so the button always
     * agrees with the setting itself (which the tap writes straight to the preferences).
     */
    var glideTypingActive: Boolean = false
        set(value) {
            field = value
            glideToggleButton.background = credentialModeBackground(value)
        }
    
    /** D-694: reflects whether the mini-LLM is switched on and has a model; the button's background shows it. */
    var llmActive: Boolean = false
        set(value) {
            field = value
            llmToggleButton.background = credentialModeBackground(value)
            llmToggleButton.setTextColor(llmTextColor(value))
        }
    
    /**
     * D-669: reflects whether incognito is currently effective for the focused field (the platform flag
     * or the manual session) - the button is control AND indicator, so this is pressed whatever the
     * origin. The service sets it per field in onStartInput and again on every toggle tap.
     */
    var incognitoActive: Boolean = false
        set(value) {
            field = value
            incognitoToggleButton.background = credentialModeBackground(value)
        }
    
    /**
     * D-669: while incognito is effective the row is pinned - the toggle is its only off-switch, so the
     * D-144 swipe-down dismiss claims nothing here (the service's [dismissKeyboardOrCloseExtraRow]
     * counterpart skips its own row-close step as well). The emoji panel's D-507 escape is unaffected:
     * the service still dismisses from the panel, and this suspension only ever concerns this row's own
     * close gesture.
     */
    var swipeDownSuspended: Boolean = false
    
    /**
     * D-185: whether the URL-keyboard toggle button is shown at all - only while the focused field is
     * itself a URL-variation field (reserving no space in the row otherwise, unlike every other button
     * here which is always present). Tracks the field's own type, not the live toggle state
     * ([urlModeActive]) - the button must stay reachable after being toggled off, so the user can toggle
     * it back on without leaving the field. Since [content] is a [FrameLayout] (fixed per-child margins,
     * not a flow layout), [urlModeToggleButton] permanently occupies [emojiButton]'s original slot
     * (immediately after the D-669 incognito toggle, per D-185's original mechanic); [emojiButton] itself
     * is shifted one slot further right for as long as this is visible, and restored to its original slot
     * when it is not.
     */
    var urlModeButtonVisible: Boolean = false
        set(value) {
            field = value
            urlModeToggleButton.visibility = if (value) View.VISIBLE else View.GONE
            placeButtons(placedWidth)
        }
    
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
        }
    
    private val buttonSizePx = dp(BUTTON_SIZE_DP)
    
    /** The row width the buttons are placed for, 0 before the first layout. */
    private var placedWidth = 0
    
    private val credentialModeButton = buttonFor("🔑") { onCredentialModeClick?.onCredentialModeClick() }
    private val emojiButton = buttonFor(EMOJI_ICON) { onEmojiClick?.onEmojiClick() }
    private val settingsButton = buttonFor("⚙") { onSettingsClick?.onSettingsClick() }
    private val touchZoneToggleButton = buttonFor("🎯") { onTouchZoneToggleClick?.onTouchZoneToggleClick() }
    
    // D-532: the glide-typing toggle - second from the right, directly left of the settings gear (the
    // user's own placement), sharing the gear's edge pair; the touch-zone toggle moved one slot further
    // left to make room. Same glyph as the settings screen's own glide switch icon ([GLIDE_ICON]), so
    // the shortcut and the setting read as one function.
    private val glideToggleButton = buttonFor(GLIDE_ICON) { onGlideToggleClick?.onGlideToggleClick() }
    
    // D-694: the mini-LLM's switch, labelled in letters because no glyph says it, and in the amber of the words it changes.
    private val llmToggleButton = buttonFor(LLM_LABEL, R.string.c06_model_title) { onLlmToggleClick?.onLlmToggleClick() }.apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(llmTextColor(false))
    }
    
    // D-669: the incognito toggle - second from the left, directly next to the credential-mode button
    // (the user's own placement, 2026-12-21). The row's other left-cluster buttons shift one slot right
    // (see the init block and [urlModeButtonVisible]). Glyph per the same precedent as GLIDE_ICON: a
    // deliberate Unicode glyph instead of a bundled asset (no asset pipeline, no extra licence) - the
    // dark sunglasses, the one incognito-shaped glyph every user already knows from the browsers that
    // SEND this very flag. The device check confirms the rendering; a vector drawable is the fallback
    // if it renders inconsistently.
    private val incognitoToggleButton =
        buttonFor(INCOGNITO_ICON, R.string.d669_extra_row_incognito) { onIncognitoToggleClick?.onIncognitoToggleClick() }
    
    // D-185: sits between credentialModeButton and emojiButton (see [urlModeButtonVisible]) - GONE by
    // default, since it must not appear at all outside a URL field.
    private val urlModeToggleButton = buttonFor("🌐") { onUrlModeToggleClick?.onUrlModeToggleClick() }.apply {
        visibility = View.GONE
    }
    
    private val proofreadButton = buttonFor(PROOFREAD_ICON, R.string.d673_title) { onProofreadClick?.onProofreadClick() }.apply {
        visibility = View.GONE
    }
    
    /** From the left edge inwards. */
    private val startButtons = listOf(credentialModeButton, incognitoToggleButton, urlModeToggleButton, emojiButton, proofreadButton)
    
    /** From the right edge inwards. */
    private val endButtons = listOf(settingsButton, touchZoneToggleButton, llmToggleButton, glideToggleButton)
    
    private val content = FrameLayout(context)
    private var heightAnimator: ValueAnimator? = null
    private var credentialFlashAnimator: ValueAnimator? = null
    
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
        // Left edge: D-142 credential mode, D-669 incognito (always present: every field can reach the mode, and its pressed state
        // shows it), D-185 URL keyboard (only in a URL field), emoji, D-673 proofreading (not there). Right edge, from the right (D-694):
        // settings, touch zones, mini-LLM, glide typing.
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
     * [onOpened] runs once fully expanded (also invoked synchronously when already open) - D-189: needed so
     * a caller-triggered effect on one of the row's own buttons (e.g. [flashCredentialModeButton]) can wait
     * until the row is actually visible, instead of running while it is still sliding into place.
     */
    fun open(onOpened: () -> Unit = {}) {
        if (isOpen) {
            onOpened()
            return
        }
        isOpen = true
        visibility = View.VISIBLE
        animateHeight(from = 0, to = dp(ROW_HEIGHT_DP), onOpened)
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
        animateHeight(from = dp(ROW_HEIGHT_DP), to = 0) {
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
            val target = if (isOpen) dp(ROW_HEIGHT_DP) else 0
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
    
    /**
     * D-142: briefly pulses the credential-mode button's opacity a few times - used when a weak signal
     * suggests the focused field might be a username field, but the signal is not reliable enough to
     * switch suggestion behaviour automatically; this nudges the user toward the manual toggle instead of
     * silently guessing. Independent of [credentialModeActive]'s own background state.
     */
    fun flashCredentialModeButton() {
        credentialFlashAnimator?.cancel()
        val animator = ValueAnimator.ofFloat(1f, 0.3f)
        animator.duration = FLASH_DURATION_MS
        animator.repeatMode = ValueAnimator.REVERSE
        animator.repeatCount = FLASH_REPEAT_COUNT
        animator.addUpdateListener { credentialModeButton.alpha = it.animatedValue as Float }
        animator.addListener(object : AnimatorListenerAdapter() {
            
            override fun onAnimationEnd(animation: Animator) {
                credentialModeButton.alpha = 1f
                credentialFlashAnimator = null
            }
        })
        credentialFlashAnimator = animator
        animator.start()
    }
    
    private fun credentialModeBackground(active: Boolean): GradientDrawable {
        return GradientDrawable().apply {
            setColor(if (active) skin.extraRowButtonActive else skin.extraRowButton)
            cornerRadius = dp(skin.buttonCornerRadiusDp.toInt()).toFloat()
        }
    }
    
    /** The mini-LLM's amber, darker on a light button so that the small letters stay readable. */
    private fun llmTextColor(active: Boolean): Int {
        val isLight = Skin.luminance(if (active) skin.extraRowButtonActive else skin.extraRowButton) > 0.5f
        return if (isLight) context.getColor(R.color.llm_button_text_on_light) else skin.barTier3Text
    }
    
    private fun buttonFor(glyph: String, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = glyph
            gravity = Gravity.CENTER
            setTextColor(skin.extraRowButtonText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            background = credentialModeBackground(false)
            isClickable = true
            setOnClickListener { onClick() }
        }
    }
    
    /**
     * D-669: [buttonFor] with a TalkBack content description - the incognito toggle is the row's first
     * described button (the row's own TalkBack support is the separate accessibility round), so its
     * a11y label ships with the button itself. The glyph is the sole visual, same as every sibling.
     */
    private fun buttonFor(glyph: String, descriptionRes: Int, onClick: () -> Unit): TextView {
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
        for (button in listOf(emojiButton, settingsButton, proofreadButton)) {
            button.setTextColor(newSkin.extraRowButtonText)
            button.background = credentialModeBackground(false)
        }
        credentialModeButton.background = credentialModeBackground(credentialModeActive)
        touchZoneToggleButton.background = credentialModeBackground(touchZoneVisible)
        urlModeToggleButton.background = credentialModeBackground(urlModeActive)
        glideToggleButton.background = credentialModeBackground(glideTypingActive)
        llmToggleButton.background = credentialModeBackground(llmActive)
        incognitoToggleButton.background = credentialModeBackground(incognitoActive)
        for (button in listOf(credentialModeButton, touchZoneToggleButton, urlModeToggleButton, glideToggleButton, incognitoToggleButton)) {
            button.setTextColor(newSkin.extraRowButtonText)
        }
        llmToggleButton.setTextColor(llmTextColor(llmActive))
    }
    
    /**
     * Places the visible buttons at both edges of the row. The gaps shrink where the row is too narrow for all of them: in a URL
     * field eight buttons need 360 dp.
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
        
        /** The row's open height in dp, matching the suggestion bar's own height. */
        const val ROW_HEIGHT_DP = 44
        
        private const val BUTTON_SIZE_DP = 36
        private const val BUTTON_MARGIN_DP = 8
        // D-472: matches EmojiPanelView's own former back-button glyph, so the relocated button reads as
        // "the same button, moved" rather than a new, different action. Shared with AdaptKeyboardView's
        // D-507 bottom-row emoji slot, so the two entry points can never drift apart glyph-wise.
        internal const val EMOJI_ICON = "😊"
        private const val BACK_TO_KEYBOARD_ICON = "⌨"
        // D-532: the glide-typing icon - the wavy dash (U+3030), the one continuous stroke drawn across
        // the letters, standing in for Gboard-style gesture typing. A deliberate Unicode glyph rather
        // than a bundled image asset (the D-361-followup precedent: no asset pipeline, no extra
        // licence), shared by this button and the settings screen's own glide switch so the two can
        // never drift apart. No standard single icon for glide typing exists in Unicode; among the
        // stroke/wave candidates this is the boldest-shaped one (the thin mathematical/arrows glyphs
        // were already rejected once for reading too faint on a real device, D-361-followup v2).
        internal const val GLIDE_ICON = "〰"
        
        private const val PROOFREAD_ICON = "📝"
        
        /** D-694: the same in every language. */
        private const val LLM_LABEL = "LLM"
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
        // D-142: three reverse-repeats of a 220ms fade reads as a clear, brief pulse without lingering.
        private const val FLASH_DURATION_MS = 220L
        private const val FLASH_REPEAT_COUNT = 3
        
        // D-58 precedent (AdaptKeyboardView's own page-slide): quick enough to stay snappy, slow enough
        // to actually be seen.
        private const val SLIDE_DURATION_MS = 180L
    }
}
