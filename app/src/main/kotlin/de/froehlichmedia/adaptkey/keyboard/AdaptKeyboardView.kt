// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.Handler
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.AttributeSet
import android.util.Log
import android.util.SparseArray
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.annotation.VisibleForTesting
import kotlin.math.abs
import kotlin.math.sqrt
import java.util.Locale
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.diagnostics.DiagnosticLog
import de.froehlichmedia.adaptkey.gesture.GestureAction
import de.froehlichmedia.adaptkey.gesture.KeyGesture
import de.froehlichmedia.adaptkey.gesture.OverlapRescuePolicy
import de.froehlichmedia.adaptkey.gesture.SwipeDirection
import de.froehlichmedia.adaptkey.gesture.SwipeGesture
import de.froehlichmedia.adaptkey.gesture.SwipeThreshold
import de.froehlichmedia.adaptkey.gesture.TouchSequenceTracker
import de.froehlichmedia.adaptkey.glide.GlideGestureController
import de.froehlichmedia.adaptkey.glide.GlideKeyGeometry
import de.froehlichmedia.adaptkey.glide.GlidePoint
import de.froehlichmedia.adaptkey.theme.KeyStyle
import de.froehlichmedia.adaptkey.theme.Skin
import de.froehlichmedia.adaptkey.theme.SkinResolver
import de.froehlichmedia.adaptkey.touch.AmbiguityBands
import de.froehlichmedia.adaptkey.touch.AmbiguityResult
import de.froehlichmedia.adaptkey.touch.KeyBox
import de.froehlichmedia.adaptkey.touch.MistapCorrectionTracker
import de.froehlichmedia.adaptkey.touch.OffsetModel
import de.froehlichmedia.adaptkey.touch.TapAmbiguity
import de.froehlichmedia.adaptkey.touch.TypingPattern

/**
 * D-396: the three levels the OS's own "Haptic feedback" intensity slider offers (Settings > Sound &
 * vibration), matching `Vibrator.VIBRATION_INTENSITY_LOW/MEDIUM/HIGH` (1/2/3) - see
 * [AdaptKeyboardView.systemHapticLevel]. [minSystemLevel] is the lowest system level at which this tier
 * of event still vibrates: the rarer/more significant the event, the lower its own threshold, so a user
 * who has turned the system slider down still feels a mode change while ordinary key presses fall silent
 * first.
 */
enum class HapticTier(val minSystemLevel: Int) {
    MODE_SWITCH(1),
    POPUP_OPEN(1),
    CORRECTION(2),
    KEY_PRESS(3)
}

/**
 * Self-drawn keyboard view.
 * 
 * Lays each row out horizontally by [Key.weight] (proportions from [proportions], L-02 / L-04)
 * and resolves a tap from the initial contact point only (T-01): the key is decided at
 * [MotionEvent.ACTION_DOWN]; subsequent movement is ignored and does not trigger swipe
 * behaviour. When an [offsetModel] is attached it both refines the resolution (T-03) and is fed
 * the confirmed tap so it keeps learning. The raw down coordinates are also forwarded to the
 * listener for later token-level correction (T-02).
 * 
 * The resolved character is emitted on release ([MotionEvent.ACTION_UP]); holding a key past the
 * long-press timeout instead fires [onLongPressListener] (L-05 / L-06 secondary symbols, or the L-03
 * combined key switching to the numeric/symbol layer) and suppresses the tap. Resolution and
 * offset-model learning still happen at ACTION_DOWN, so T-01 / T-03 are unaffected.
 * 
 * [surface] selects which layout is drawn: the letter view or the [SymbolLayout] numeric/symbol
 * layer (L-03); the emoji panel itself is a separate view swapped in by the caller.
 */
class AdaptKeyboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {
    
    /**
     * Callback invoked once per resolved tap, on release (carrying the ACTION_DOWN coordinates).
     * 
     * @param weight D-159: the weight [OffsetModel.record] applied to this tap at ACTION_DOWN time (`1.0`
     *        when no model was recorded into at all, e.g. an ambiguous T-05 tap) - the caller must retain
     *        this alongside the coordinates if it may ever need to [OffsetModel.unrecord] this exact
     *        sample later (D-140), since the weight cannot be re-derived afterwards.
     */
    fun interface OnKeyListener {
        
        fun onKey(key: Key, downX: Float, downY: Float, ambiguity: AmbiguityResult, weight: Double)
    }
    
    /**
     * Callback invoked when a key is held past the long-press timeout (L-05 / L-06 secondary
     * symbols, or the L-03 combined key switching to the numeric/symbol layer); see
     * [KeyboardLayout.hasLongPressAction] for which keys this fires on.
     */
    fun interface OnLongPressListener {
        
        fun onLongPress(key: Key)
    }
    
    /**
     * Callback invoked on release when the touch travelled far enough to be a swipe gesture (§4).
     * Returning true marks the swipe as consumed, which suppresses the would-be tap; returning false
     * lets the tap fire normally.
     */
    fun interface OnSwipeListener {
        
        fun onSwipe(key: Key, direction: SwipeDirection): Boolean
    }
    
    /**
     * Callback invoked repeatedly while the backspace key is held (D-07 / D-31). [step] is the 0-based
     * repeat index (step 0 resets the hold). The service performs the deletion and returns the delay in
     * milliseconds before the next repeat, so the cadence follows the character/word-wise phase.
     */
    fun interface OnBackspaceRepeatListener {
        
        fun onBackspaceRepeat(step: Int): Long
    }
    
    /**
     * D-414-followup: invoked exactly once, when a genuine backspace *hold* (D-07/D-31 - at least one
     * repeat tick actually fired) ends, whether by release or by the gesture being cancelled - never for an
     * ordinary single tap, which never reaches [scheduleBackspaceRepeat]'s own initial delay in the first
     * place. Deliberately not fired per repeat tick, only once at the very end - see the caller's own KDoc
     * for why a per-tick reaction here would reintroduce a real, previously-felt performance cost.
     */
    fun interface OnBackspaceRepeatEndListener {
        
        fun onBackspaceRepeatEnd()
    }
    
    /**
     * Callback invoked when a D-01 multi-alternative long-press popup is released on an alternative
     * (finger-tracking selection): carries the pressed key and the chosen alternative string.
     */
    fun interface OnLongPressPopupListener {
        
        fun onLongPressAlternative(key: Key, alternative: String)
    }
    
    /**
     * D-595: invoked when the space key's long-press fires while the active language's pack has a
     * pending update ([AdaptKeyboardView.spaceUpdateAvailable]) - the marker's own navigation shortcut
     * to the language packs screen. While the update is pending the D-401 cursor-control long-press is
     * deliberately paused in favour of this (Nutzer-Call 2026-11-28: the override applies regardless of
     * the cursor-control setting); only once the pack is installed does the space long-press arm cursor
     * control again. Nulled while emoji search captures the keyboard, so capture mode's space long-press
     * stays a no-op exactly as before.
     */
    fun interface OnSpaceUpdateNavigateListener {
        
        fun onSpaceUpdateNavigate()
    }
    
    /**
     * D-632: invoked when a swipe opened a period/comma alt popup - the instant-popup gesture's own
     * event, the feature tip's trigger site (the service arms its first-use announcement here). Fired
     * from both of the view's swipe-open sites (the mid-stroke open and the fast-flick release commit):
     * both ARE the swipe opening the popup. Nulled while emoji search captures the keyboard, like the
     * other listeners.
     */
    fun interface OnAltSwipeListener {
        
        fun onAltSwipePopupOpened()
    }

    /**
     * D-686: invoked when the enter key's long-press fires while dictation is enabled - the hand-off
     * to the system's voice input method (the recognition runs there, under its own permissions;
     * AdaptKey itself stays completely offline). Nulled while emoji search captures the keyboard,
     * like the other listeners - the capture mode's own ENTER is how search is left.
     */
    fun interface OnDictationListener {
        
        fun onDictation()
    }
    
    /**
     * D-516/G-09: callbacks for the glide-typing stroke lifecycle. The view owns the touch stream,
     * the claim classification ([GlideGestureController]) and the trail drawing; the listener (the
     * service) owns recognition and every composing/commit side. [onGlideReleased] carries the
     * stroke's inferred letter sequence for the unknown-word fallback (plan §8.3) - computed at
     * release time, since the stroke's own geometry dies with it.
     */
    interface OnGlideListener {
        
        /** The stroke just claimed as glide: the session may start (auto-space, composing seed). */
        fun onGlideStrokeStarted()
        
        /** A throttled live-recognition request; [points] is the stroke so far. */
        fun onGlideUpdate(points: List<GlidePoint>)
        
        /** The claimed stroke released: commit the top candidate (or the [inferredSequence]). */
        fun onGlideReleased(points: List<GlidePoint>, inferredSequence: String)
        
        /** The claimed stroke died without its release (a second finger, a system cancel): discard. */
        fun onGlideCancelled()
    }
    
    /**
     * D-401: callbacks for the space-bar cursor/selection-control gesture (see [CursorControlGesture] for
     * the underlying stage/timing policy). D-401-followup: [onCursorControlMove]'s own `characters`/`lines`
     * are the *total* signed offset from the gesture's own origin (this view's own running "already sent"
     * comparison only ever decides whether to call at all, purely to avoid redundant no-op calls) - the
     * caller re-derives its own absolute target position fresh from these totals every time, never by
     * accumulating a delta, per this gesture's own new direct-positioning model (see
     * [CursorControlGesture]'s own class KDoc).
     */
    interface OnCursorControlListener {
        
        /** The gesture just armed (its long-press fired) - e.g. show the bar's own Stage 1 hint text. */
        fun onCursorControlArmed()
        
        /**
         * D-401-followup: a re-touch within the lift-grace window - a fresh drag origin (this view's own
         * `downX`/`downY` reset to the new touch point), so the listener's own "total offset from origin"
         * reference must reset here too, to wherever the caret actually is right now - otherwise the very
         * next move would jump the caret back to whatever the *original* touch-down's own reference implied.
         */
        fun onCursorControlReTouched()
        
        /**
         * D-401-followup: the drag's own current state, reported on every motion event past the touch slop.
         * Both descriptions of the same drag, for the listener to pick between: [characters]/[lines] are the
         * document-relative totals the newline-based model needs, [dx]/[dy] the raw finger travel the
         * screen-space model ([VisualCaretServo]) needs - which one applies depends on whether the target
         * app reports caret coordinates at all, and only the listener knows that.
         * 
         * @param characters total horizontal offset from the gesture's own origin, absolute, never a delta
         * @param lines total vertical (line) offset from the gesture's own origin, likewise absolute
         * @param dx raw horizontal finger travel since the origin, in pixels, unquantised and unscaled
         * @param dy raw vertical finger travel since the origin, in pixels, unquantised and unscaled
         */
        fun onCursorControlMove(stage: CursorControlGesture.Stage, characters: Int, lines: Int, dx: Float, dy: Float)
        
        fun onCursorControlStageChanged(stage: CursorControlGesture.Stage)
        
        /**
         * D-401-followup: any release while [CursorControlGesture.Stage.SELECTION] is active - collapses
         * the selection to its current end. Named for what actually ends Stage 2 now (any lift, not only a
         * strict zero-movement tap - see the call site's own note for why).
         */
        fun onCursorControlSelectionReleased()
        
        /** The gesture has ended (grace window expired with no re-touch, or a Stage 2 release) - restore the ordinary bar. */
        fun onCursorControlEnded()
    }
    
    var onKeyListener: OnKeyListener? = null
    
    var onLongPressListener: OnLongPressListener? = null
    
    var onSwipeListener: OnSwipeListener? = null
    
    var onBackspaceRepeatListener: OnBackspaceRepeatListener? = null
    
    var onBackspaceRepeatEndListener: OnBackspaceRepeatEndListener? = null
    
    var onLongPressPopupListener: OnLongPressPopupListener? = null

    var onCursorControlListener: OnCursorControlListener? = null

    /** D-595: the space-bar update marker's navigation shortcut (see [OnSpaceUpdateNavigateListener]). */
    var onSpaceUpdateNavigateListener: OnSpaceUpdateNavigateListener? = null

    /** D-686: the enter key's dictation hand-off (see [OnDictationListener]). */
    var onDictationListener: OnDictationListener? = null

    /** D-632: the swipe-opened period/comma popup event (see [OnAltSwipeListener]). */
    var onAltSwipeListener: OnAltSwipeListener? = null

    /** D-516/G-09: the glide-typing stroke lifecycle; null while the feature or the field forbids it. */
    var onGlideListener: OnGlideListener? = null
    
    /**
     * D-03: the label drawn on the space bar, showing the current input language (e.g. "Deutsch",
     * "English", "Ελληνικά") instead of the word "Space". Set by the service when the language changes.
     */
    var spaceLabel: String = ""
        set(value) {
            field = value
            invalidate()
        }
    
    // D-130: space-bar acknowledgement fade for a language change (automatic sustained-English switch or
    // manual G-01 swipe) - the previous label fades out, then the new one (already pushed via [spaceLabel]
    // by the time this runs) fades back in.
    private var spaceLabelFadeFrom: String? = null
    private var spaceLabelFadeProgress = 0f
    private var spaceLabelAnimator: ValueAnimator? = null
    
    /**
     * D-130: starts the space-bar fade acknowledging a language change. Call this *before* pushing the new
     * value into [spaceLabel] - it captures whatever the label currently shows as the fade-out source; the
     * fade-in target is simply [spaceLabel] itself, read live as the animation progresses past its midpoint.
     */
    fun beginLanguageChangeFade() {
        spaceLabelAnimator?.cancel()
        spaceLabelFadeFrom = spaceLabel
        spaceLabelFadeProgress = 0f
        val animator = ValueAnimator.ofFloat(0f, 1f)
        animator.duration = LANGUAGE_FADE_DURATION_MS
        animator.addUpdateListener {
            spaceLabelFadeProgress = it.animatedValue as Float
            invalidate()
        }
        animator.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                spaceLabelFadeFrom = null
                spaceLabelAnimator = null
                invalidate()
            }
        })
        spaceLabelAnimator = animator
        animator.start()
    }
    
    /** D-130: draws the space key's label cross-fading from [spaceLabelFadeFrom] to the current [spaceLabel]. */
    private fun drawFadingSpaceLabel(canvas: Canvas, cx: Float, baseline: Float) {
        val from = spaceLabelFadeFrom ?: return
        val progress = spaceLabelFadeProgress
        if (progress < 0.5f) {
            textPaint.alpha = (255 * (1f - progress * 2f)).toInt().coerceIn(0, 255)
            canvas.drawText(from, cx, baseline, textPaint)
        } else {
            textPaint.alpha = (255 * ((progress - 0.5f) * 2f)).toInt().coerceIn(0, 255)
            canvas.drawText(spaceLabel, cx, baseline, textPaint)
        }
        textPaint.alpha = 255
    }
    
    /**
     * D-502: whether [key] is the space key the G-01 language-swipe chevrons belong on right now. The
     * policy itself is pure ([SpaceSwipeHints], unit-tested); this wrapper adds the one thing the policy
     * cannot know - that this is the space key being drawn.
     */
    private fun showsLanguageSwipeHints(key: Key): Boolean {
        return key.code == KeyCode.SPACE && SpaceSwipeHints.visible(
            surface,
            urlMode,
            emailMode,
            languageLabelShown = spaceLabel.isNotEmpty(),
            alternativeLanguageExists = languageSwipeAvailable
        )
    }
    
    /**
     * D-502: draws the subtle left/right swipe chevrons flanking the space key's language label - « and »,
     * the << and >> ligature glyphs the user chose over single-angle chevrons for their narrower footprint.
     * Vertically centred on the key like the label, inset a little from the key's own edges so they never
     * crowd the label even on the narrowest space-bar proportion.
     */
    private fun drawSpaceSwipeHints(canvas: Canvas, rect: RectF) {
        val baseline = rect.centerY() - (spaceSwipeHintPaint.descent() + spaceSwipeHintPaint.ascent()) / 2f
        val inset = dp(12f)
        canvas.drawText(LANGUAGE_SWIPE_LEFT_GLYPH, rect.left + inset, baseline, spaceSwipeHintPaint)
        canvas.drawText(LANGUAGE_SWIPE_RIGHT_GLYPH, rect.right - inset, baseline, spaceSwipeHintPaint)
    }
    
    /**
     * D-594: whether [key] is the space key the update marker belongs on right now - [SpaceUpdateMarker]
     * 's tested policy plus the one thing the policy cannot know, that this is the space key being drawn.
     */
    private fun showsSpaceUpdateMarker(key: Key): Boolean {
        return key.code == KeyCode.SPACE && SpaceUpdateMarker.visible(
            surface,
            urlMode,
            emailMode,
            languageLabelShown = spaceLabel.isNotEmpty(),
            updateAvailable = spaceUpdateAvailable
        )
    }
    
    /**
     * D-594: whether the marker's two lines fit the space key's height ([SpaceUpdateMarker.fits]) -
     * false means the marker draws as blue fill + endonym at the ordinary centred baseline only,
     * never as a clipped second line.
     */
    private fun spaceMarkerTwoLinesFit(keyHeightPx: Float): Boolean {
        return SpaceUpdateMarker.fits(
            keyHeightPx = keyHeightPx,
            mainAscentPx = textPaint.ascent(),
            mainDescentPx = textPaint.descent(),
            subAscentPx = spaceUpdateTextPaint.ascent(),
            subDescentPx = spaceUpdateTextPaint.descent(),
            lineGapPx = dp(SpaceUpdateMarker.LINE_GAP_DP)
        )
    }
    
    /**
     * D-594: draws the marker's two-line label - the endonym on its raised baseline, the localized
     * "update available" line beneath it, the block as a whole vertically centred on the key
     * (Nutzer-Call 2026-11-28: the two lines must not read as "pushed down"). Only called once
     * [spaceMarkerTwoLinesFit] confirmed the room. The D-130 language-change fade keeps playing on the
     * marker's own (raised) endonym baseline, so the label swap animates inside the marked state
     * instead of dropping the marker for the fade's duration.
     */
    private fun drawSpaceUpdateMarkerLabel(canvas: Canvas, cx: Float, centerY: Float) {
        val twoLine = SpaceUpdateMarker.twoLineBaselines(
            centerY = centerY,
            mainAscent = textPaint.ascent(),
            mainDescent = textPaint.descent(),
            subAscent = spaceUpdateTextPaint.ascent(),
            subDescent = spaceUpdateTextPaint.descent(),
            lineGap = dp(SpaceUpdateMarker.LINE_GAP_DP)
        )
        if (spaceLabelFadeFrom != null) {
            drawFadingSpaceLabel(canvas, cx, twoLine.mainBaseline)
        } else {
            canvas.drawText(spaceLabel, cx, twoLine.mainBaseline, textPaint)
        }
        canvas.drawText(spaceUpdateMarkerText, cx, twoLine.subBaseline, spaceUpdateTextPaint)
    }
    
    /**
     * Personal offset model (T-03); when null the view resolves taps purely geometrically.
     *
     * D-649: setting it (re-)installs the model's seed anchors from [typingPattern] and the live
     * geometry - the anchor dilution and the return spring read them from the model itself.
     */
    var offsetModel: OffsetModel? = null
        set(value) {
            field = value
            // D-702: a tap recorded into the previous model must not be taken out of the new one.
            mistapTracker.reset()
            installSeedAnchors()
        }

    /**
     * D-649: the typing pattern the attached [offsetModel]'s seed anchors are derived from - pushed
     * by the service (and the calibration screen) alongside the model, since [PatternSeed] is
     * deterministic from the pattern plus the live key geometry. Changing it (re-)installs the
     * anchors; the default leaves the spring working against the geometric centre.
     */
    var typingPattern: TypingPattern = TypingPattern.UNKNOWN
        set(value) {
            field = value
            installSeedAnchors()
        }

    /**
     * D-649: re-derives [offsetModel]'s per-key seed anchors via [OffsetModel.installSeeds]. An empty
     * geometry (the view is not laid out yet) is a no-op inside the model, so a model attached before
     * the first layout simply keeps its state until [layoutKeys] re-runs this after building the rects.
     */
    private fun installSeedAnchors() {
        val model = offsetModel ?: return
        if (surface == InputSurface.LETTERS) {
            // D-656: on the letters surface (incl. URL/email modes) the seed covers the extended
            // geometry - every char key plus Backspace and Enter, the keys the likelihood contest
            // actually runs over that a user deliberately aims for. The reference statistics stay
            // computed over the CHAR subset, so every existing key's seed is unchanged (M1).
            model.installSeeds(typingPattern, seedGeometry(), charKeyGeometry())
            // D-656 M3: a key the persisted model has no stats for (Backspace/Enter on pre-D-656
            // installs, the apostrophe whose calibration snapshot missed it) gets its pattern seed
            // retro-filled here - learned keys are never touched, and the fill is what persists
            // through the service's own save points.
            model.fillMissingSeedStats(typingPattern, seedGeometry(), charKeyGeometry())
        } else {
            // Every other surface keeps the pre-D-656 behaviour exactly: char-key anchors only, no
            // seed stats - an all-unseeded page contests fairly on equal terms, and nobody has
            // reported it otherwise.
            model.installSeeds(typingPattern, charKeyGeometry())
        }
    }
    
    var shifted: Boolean = false
        set(value) {
            field = value
            invalidate()
        }
    
    /**
     * D-416: a quiet, S-05-style confirmation that a deferred A-12 auto-space (and, where applicable, a
     * capital) is genuinely pending right at the caret - nothing else on screen shows this any more once the
     * space stopped being inserted eagerly. Drawn as a small dot above the space key's own label; pushed
     * live from [de.froehlichmedia.adaptkey.AdaptKeyService.armShiftForNextWord].
     */
    var pendingSpaceIndicator: Boolean = false
        set(value) {
            field = value
            invalidate()
        }
    
    /**
     * D-502: whether the space key should show the G-01 language-swipe chevrons (see [SpaceSwipeHints] for
     * the full visibility policy) - pushed from the service alongside [spaceLabel], since both describe the
     * same language affordance. The service derives it from the installed language packs; with no pack
     * beyond the always-bundled English the chevrons stay off, because a swipe could not reach a different
     * language at all.
     */
    var languageSwipeAvailable: Boolean = false
        set(value) {
            field = value
            invalidate()
        }
    
    /**
     * D-593/D-594: whether the active input language's installed pack has a strictly newer catalog
     * version that the user has not already D-334-checked - the exact `LanguagePacksActivity.buildRow()`
     * predicate, pushed by the service from its own `updateSpaceLabel()` language-affordance choke point
     * so every label refresh recomputes it. While true, the letters surface's space bar draws the blue
     * update marker ([SpaceUpdateMarker]) and its long-press navigates to the language packs screen
     * ([onSpaceUpdateNavigateListener]) instead of arming the D-401 cursor control - until the pack is
     * installed and the next push clears it.
     */
    var spaceUpdateAvailable: Boolean = false
        set(value) {
            field = value
            invalidate()
        }
    
    /**
     * D-694: whether the mini-LLM works in the current field. While true, a short amber line lies in the space key, below its
     * label. The update marker needs that room for its second line and hides it.
     */
    var llmRunning: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }
    
    /** D-15: Caps Lock - persistent uppercase (engaged by a double-tap of Shift) until Shift is pressed again. */
    var capsLock: Boolean = false
        set(value) {
            field = value
            invalidate()
        }
    
    var proportions: KeyProportions = KeyProportions.DEFAULT
        set(value) {
            if (field == value) {
                return
            }
            field = value
            rebuildRows()
        }
    
    var showNumberRow: Boolean = true
        set(value) {
            if (field == value) {
                return
            }
            field = value
            rebuildRows()
        }
    
    /**
     * D-554 (plan `swipe-up-number-row.md`): whether the swipe-open number-row reveal currently rides
     * along with the open extra row - the C-09-off user's one-swipe path back to digits. Set by the
     * service from the §48 upward swipe itself, and only when the swipe starts on the letters surface
     * (on a symbol page the digits are already there, so the flag would be a no-op anyway), and cleared
     * by every extra-row close path (G-03's swipe-down chain and the fresh-field reset alike): the
     * invariant "revealed ⇒ extra row open" keeps a stray reveal from ever outliving its row, which
     * would turn the next downward swipe into a keyboard dismissal from under an open number row.
     * Deliberately transient - never persisted, never in the backup: it is the gesture's own state,
     * not a second, shadow copy of C-09.
     */
    var numberRowRevealed: Boolean = false
        set(value) {
            if (field == value) {
                return
            }
            field = value
            rebuildRows()
        }
    
    /**
     * D-554: what every letters-surface row consumer reads - the C-09 setting OR the swipe-open reveal.
     * The revealed row is, by construction, indistinguishable from a C-09-on one: same keys (the shared
     * L-06 number-row builder), same D-55 spacing ([extraSpacingPx] keys off the built rows, not the
     * flag), same D-397 row caps (the [RowGeometry] call sites read this too), same T-03 geometry to
     * learn digit strikes against. [InputSurface.SYMBOLS] ignores C-09 either way (its pages always
     * carry their digit rows), so only [rowsFor]'s letters branch consults this.
     */
    private val effectiveShowNumberRow: Boolean
        get() = showNumberRow || numberRowRevealed
    
    /** Which layout is drawn (L-03): the letter view or the numeric/symbol layer. */
    var surface: InputSurface = InputSurface.LETTERS
        set(value) {
            if (field == value) {
                return
            }
            field = value
            rebuildRows()
        }
    
    /** The active numeric/symbol layer page (L-03), 1 or 2; only relevant while [surface] is SYMBOLS. */
    var symbolPage: Int = 1
        set(value) {
            if (field == value) {
                return
            }
            field = value
            rebuildRows()
        }
    
    /**
     * D-58: switches to [newSurface] (and, for the numeric/symbol layer, [newSymbolPage]) with a
     * perceptible slide, instead of the instant [surface] / [symbolPage] swap - the plain redraw was easy
     * to miss. [forward] mirrors the swipe/tap that triggered the change - matching a page-swipe's usual
     * "content follows the finger" feel (D-76): a forward transition (a right swipe / D-19 next, or
     * drilling into the numeric layer) slides the outgoing page off to the **right** and brings the new
     * page in from the **left**; backward is the mirror image. A no-op switch (already showing the target)
     * is skipped, and the very first switch - before the view has a width to animate across - falls back to
     * an immediate change.
     * 
     * D-76 / D-86: letters and the numeric/symbol layer do not have the same row count (the number row is
     * optional on letters but always shown on symbols), so [surface] / [symbolPage]'s own `requestLayout()`
     * (via [rebuildRows]) needs care around the slide: resizing *immediately* when growing into more rows
     * means the incoming page never has to wait for extra space, while resizing only *after* the slide when
     * shrinking into fewer rows avoids visibly jumping the whole view's height out from under the
     * still-running slide. Either way, [layoutKeys] lays rows out bottom-up, so whichever page has fewer
     * rows than the view's current (possibly not yet resized) height keeps its bottom-most row - typically
     * space/enter - pinned to its usual position, with any slack as blank space above the top row, instead
     * of the whole page jumping to sit at the top edge of an oversized container. [onDraw] additionally
     * clips key drawing to the view's own bounds as a last-resort safety net against the brief mismatch
     * window `requestLayout()`'s inherently asynchronous re-measure leaves even for the "resize immediately"
     * case.
     * 
     * @param newSurface the surface to show
     * @param newSymbolPage the numeric/symbol page to show; only meaningful when [newSurface] is
     *        [InputSurface.SYMBOLS]
     * @param forward true when the new page conceptually lies "ahead" of the current one
     */
    fun switchPage(newSurface: InputSurface, newSymbolPage: Int = 1, forward: Boolean = true) {
        if (newSurface == surface && (newSurface != InputSurface.SYMBOLS || newSymbolPage == symbolPage)) {
            return
        }
        if (width <= 0) {
            surface = newSurface
            symbolPage = newSymbolPage
            return
        }
        slideAnimator?.cancel()
        val outgoing = ArrayList(keyRects)
        val outgoingLetters = surface == InputSurface.LETTERS
        // D-86: growing into more rows resizes right away, so the incoming page is never short on space;
        // shrinking into fewer still defers the resize until the slide ends (D-76's original fix, avoiding
        // a visible mid-slide jump).
        val newRows = rowsFor(newSurface, newSymbolPage)
        val growing = newRows.size > rows.size
        deferRequestLayout = true
        batchDepth++
        surface = newSurface
        symbolPage = newSymbolPage
        batchDepth--
        rebuildPending = false
        rebuildRows(newRows)
        deferRequestLayout = false
        if (growing) {
            requestLayout()
        }
        slideOutKeyRects = outgoing
        slideOutLettersSurface = outgoingLetters
        // D-76: forward slides the outgoing page off to the right (matching a right/"next" swipe dragging
        // it away) and brings the new page in from the left - see drawKeys()'s use of slideSign.
        slideSign = if (forward) -1f else 1f
        slideT = 0f
        val animator = ValueAnimator.ofFloat(0f, 1f)
        animator.duration = SLIDE_DURATION_MS
        animator.addUpdateListener {
            slideT = it.animatedValue as Float
            invalidate()
        }
        animator.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                slideAnimator = null
                slideOutKeyRects = emptyList()
                // D-76: the resize deferred above is applied now that the slide has finished.
                requestLayout()
                invalidate()
            }
        })
        slideAnimator = animator
        animator.start()
    }
    
    /**
     * D-280/D-314: which compiled-in letters-surface geometry is active ([LayoutRegistry]) - German
     * QWERTZ, English/most-languages QWERTY, French AZERTY, or the Greek alphabet (G-01). Replaced the
     * former separate `greek`/`qwerty` booleans once a second non-QWERTZ-variant geometry (AZERTY) needed
     * its own row set, per the language-contribution guide's own §5 instruction to generalise at that point
     * rather than add a third ad-hoc flag.
     */
    var layoutKind: LayoutKind = LayoutKind.LATIN_QWERTZ
        set(value) {
            if (field == value) {
                return
            }
            field = value
            rebuildRows()
        }
    
    /**
     * D-143/D-222: whether the current field is a recognised URL-entry field - replaces the letters
     * surface's bottom row (comma/space/period) with the URL-mode row (www. (with a protocol long-press
     * popup) / / / a full-width space / a TLD-popup period). Stays on [InputSurface.LETTERS] - not a
     * separate surface, since a URL still needs the full alphabet for its domain/path.
     */
    var urlMode: Boolean = false
        set(value) {
            if (field == value) {
                return
            }
            field = value
            rebuildRows()
        }
    
    /**
     * D-158: whether the current field is a recognised email-address field - replaces the letters
     * surface's bottom row (comma/space/period) with the email-mode row (@ / a new dash key / a narrower
     * space / a TLD-popup period, mirroring [urlMode]'s own reasoning). Stays on [InputSurface.LETTERS] -
     * not a separate surface, since an email address still needs the full alphabet.
     */
    var emailMode: Boolean = false
        set(value) {
            if (field == value) {
                return
            }
            field = value
            rebuildRows()
        }
    
    /**
     * Where the dedicated apostrophe key (D-512 §2.2) sits right of `l`/`m`: never, on the English-style
     * QWERTY arrangement or English typing only (default), or on QWERTZ/AZERTY too. [rowsFor] resolves it
     * per [layoutKind] and [apostropheTypingEnglish] via [ApostropheKeyMode.showsKey]; the service pushes
     * the setting here.
     */
    var apostropheKeyMode: ApostropheKeyMode = ApostropheKeyMode.DEFAULT
        set(value) {
            if (field == value) {
                return
            }
            field = value
            rebuildRows()
        }
    
    /**
     * D-515-followup (device round 1.4.36/672): whether the active typing language is English. The
     * ENGLISH_ONLY mode resolves against the arrangement OR this bit - the D-400 layout pin keeps a
     * German-system device on QWERTZ even while typing English, so an arrangement-only check hid the key
     * from English text (and, with no explicit D-615 switch, from every surface the user could reach).
     * Rebuilds only when the mode's resolved visibility actually flips, so the ordinary language
     * promotions never rebuild the letters page.
     */
    var apostropheTypingEnglish: Boolean = false
        set(value) {
            val before = field
            field = value
            if (before != value &&
                apostropheKeyMode.showsKey(layoutKind, before) != apostropheKeyMode.showsKey(layoutKind, value)
            ) {
                rebuildRows()
            }
        }
    
    
    /** Per-letter secondary-symbol map drawn as corner hints (L-05 / C-08), always [language]'s own default. */
    var letterHints: Map<Char, String> = KeyboardLayout.DEFAULT_LETTER_HINTS
        set(value) {
            if (field == value) {
                return
            }
            field = value
            rebuildRows()
        }
    
    /**
     * D-24: draws the learned touch model (expected strike point + spread per key) as an overlay. D-712: switching it on
     * also writes the model to the diagnostic log.
     */
    var showTouchModel: Boolean = false
        set(value) {
            if (value && !field) {
                logTouchModel()
            }
            field = value
            invalidate()
        }
    
    /** Whether the corner alt-hint glyphs are drawn ([KeyCornerHints]); draw-only, the popup is unaffected. */
    var showAltHints: Boolean = true
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }
    
    /**
     * D-507 (replacing D-59's `symbolKeyEnabled` boolean): what the bottom-row combined key's slot
     * carries - the `?123` numeric/symbol toggle (the default), the emoji panel, or nothing. Only the
     * "off" mode hides the key (drawn blank with taps ignored, slot kept - D-59's original hidden
     * treatment); the emoji mode shows it with the emoji glyph and makes its tap open the panel. In
     * both non-symbol modes the symbol pages' `ABC` keys hide - those pages are unreachable without
     * the `?123` key either way (the D-19 horizontal swipe, when enabled, is the one remaining way
     * onto them, exactly as before this change).
     */
    var combinedKeyMode: CombinedKeyMode = CombinedKeyMode.DEFAULT
        set(value) {
            if (field == value) {
                return
            }
            field = value
            invalidate()
        }
    
    /**
     * D-555: whether the letters page's bottom row carries the dedicated emoji key right of the
     * combined `!?#` key. The service pushes the EFFECTIVE flag - the setting (default ON) AND
     * combinedKeyMode != EMOJI, so the C-27 emoji mode never grows a second adjacent 😊 key. The
     * key's width is funded from the L-02 widening inside [KeyboardLayout.lettersBottomRow]
     * ([KeyProportions.fundedBottomRow]); hiding it rebuilds the row exactly as configured.
     */
    var showEmojiKey: Boolean = false
        set(value) {
            if (field == value) {
                return
            }
            field = value
            rebuildRows()
        }
    
    /**
     * D-686: whether the letters page's enter key carries the dictation corner glyph and its
     * long-press hands off to the system's voice input. The service pushes the EFFECTIVE flag - the
     * setting (default ON) AND not a password field (D-650: dictated text would land with an external
     * service). The flag rides the letters bottom row's build ([KeyboardLayout.MIC_HINT]); the
     * long-press arm additionally keys on the hint's presence, so URL/email rows, symbol pages and
     * the calculator - hint-less enters - can never fire even if the flag is stale.
     */
    var dictationEnabled: Boolean = false
        set(value) {
            if (field == value) {
                return
            }
            field = value
            rebuildRows()
        }
    
    /**
     * D-92: the system locale the calculator page's currency key and decimal/thousands separators are
     * resolved from ([CalculatorLocale]) - deliberately the device's system locale, not the active
     * keyboard alphabet (German/Greek never disagree on either point, see [CalculatorLocale]).
     */
    var systemLocale: Locale = Locale.getDefault()
        set(value) {
            if (field == value) {
                return
            }
            field = value
            // The rows embed locale-dependent keys (calculator currency/separators).
            rebuildRows()
        }
    
    /** D-55: extra vertical spacing (dp) below the number row. */
    var extraSpaceBelowNumberRowDp: Int = 7
        set(value) {
            if (field == value) {
                return
            }
            field = value
            requestLayout()
            invalidate()
        }
    
    /** D-55: extra vertical spacing (dp) above the space/enter row. */
    var extraSpaceAboveSpaceRowDp: Int = 7
        set(value) {
            if (field == value) {
                return
            }
            field = value
            requestLayout()
            invalidate()
        }
    
    /**
     * D-681: the active keyboard height preset (Compact/Normal/Tall = 85/100/115 % of the base row
     * height). The preset is a pure geometry change - the rows' *content* is identical at every
     * height, so the setter re-derives [rowHeightPx] and lets [rebuildRows]'s rect pass plus the
     * relayout carry it (the same shape as the D-55 spacing setters, which also only move geometry).
     * Everything downstream follows automatically: onMeasure, the laid-out rects, the T-03 seeds
     * (they rebuild from the rects, D-656), the T-06 visualisation, D-260's rowHeightPx-fraction
     * extension and [glideKeyGeometry]'s live-rect centres.
     */
    var heightPreset: KeyboardHeightPreset = KeyboardHeightPreset.DEFAULT
        set(value) {
            if (field == value) {
                return
            }
            field = value
            rowHeightPx = baseRowHeightPx * value.multiplier
            rebuildRows()
            requestLayout()
            invalidate()
        }
    
    /** D-05: whether a click sound plays on each key press (default off). */
    var soundEnabled: Boolean = false
        set(value) {
            field = value
            // D-83: pre-warm the async SoundPool decode the moment the setting turns on, instead of only
            // on the first key press - removes a decode-related delay on that very first tap.
            if (value) {
                ensureClickSoundLoaded()
            }
        }
    
    /** D-06: whether a short vibration fires on each key press (default off). */
    var hapticsEnabled: Boolean = false
    
    /** G-06: whether a short vibration fires when Caps Lock engages via long-press on Shift (default on,
     *  independent of [hapticsEnabled]). */
    var capsLockHapticsEnabled: Boolean = true
    
    /**
     * D-396: the OS's own "Haptic feedback" intensity level (0 off - 3 high, [refreshSystemHapticLevel]),
     * gating which [HapticTier] still vibrates - see that enum. Defaults to 3 (the maximum) so a system
     * this has not yet been read for behaves exactly like before this feature existed, never silently
     * below what [hapticsEnabled]/[capsLockHapticsEnabled] already promise.
     */
    private var systemHapticLevel: Int = HapticTier.KEY_PRESS.minSystemLevel
    
    // Built exactly like rebuildRows() would, so the changed-value guards on the setters never leave
    // a differently-built initial row set in place.
    private var rows = rowsFor(surface, symbolPage)
    private val keyRects = ArrayList<Pair<Key, RectF>>()
    private var pressedKey: Key? = null
    // D-108: the pressed key's own bounds, so a small in-key smear does not cancel a pending long-press.
    private var pressedKeyRect: RectF? = null
    
    // D-58: the perceptible slide animation for a surface/page change (see switchPage()). slideOutKeyRects
    // holds the outgoing page's geometry for the duration of the animation; empty when no slide is active.
    private var slideAnimator: ValueAnimator? = null
    private var slideOutKeyRects: List<Pair<Key, RectF>> = emptyList()
    private var slideOutLettersSurface = true
    private var slideSign = 1f
    private var slideT = 0f
    // D-76: while true, requestLayout() (below) is a no-op - see switchPage()'s KDoc for why.
    private var deferRequestLayout = false
    
    override fun requestLayout() {
        if (deferRequestLayout) {
            return
        }
        super.requestLayout()
    }
    
    // T-05: classifies a bottom-row tap into the space/letter ambiguity bands. Computed at ACTION_DOWN
    // from the raw contact point and carried to the listener on release for later token-level repair.
    private val ambiguityBands = AmbiguityBands()
    private var pendingAmbiguity = AmbiguityResult(TapAmbiguity.NONE)
    
    // D-159: the weight OffsetModel.record() applied for this tap at ACTION_DOWN, carried to the listener
    // on release exactly like pendingAmbiguity above - OffsetModel.NOT_RECORDED_WEIGHT when nothing was
    // recorded (T-05 ambiguity, learning switched off (D-474), or no model attached), so a later
    // unrecord() for this tap is a no-op instead of subtracting a sample that was never added.
    private var pendingRecordWeight = OffsetModel.NOT_RECORDED_WEIGHT
    
    // D-516/G-09: the contact area recorded with this tap at ACTION_DOWN (event.size), retained so a
    // claimed glide stroke can unrecord the exact sample (T-03: a glide is never tap training data) -
    // unrecord() needs every argument the original record() call used, size included.
    private var pendingRecordSize = 0f
    
    private val longPressHandler = Handler(Looper.getMainLooper())
    private var longPressRunnable: Runnable? = null
    private var longPressFired = false
    
    // D-04: keeps a just-tapped key highlighted for a brief moment after release, so even a very quick
    // tap (down and up within a frame) produces a visible flash acknowledging the press.
    private var flashKey: Key? = null
    private val flashRunnable = Runnable {
        flashKey = null
        invalidate()
    }
    // D-04 / D-28 (§13/§14): a very short, Gboard-like flash - just long enough to be seen but short enough
    // that typing feels snappy and a rapid double-tap shows two distinct blinks. D-219: shortened further at
    // the user's own explicit request - GBoard's own acknowledgement (a popup, not a flash) dismisses almost
    // instantly, and that snappiness, not merely a highlight that avoids looking sluggish, was the actual
    // goal - one frame at a typical 60Hz refresh is the shortest duration still reliably visible at all.
    private val flashDurationMs = 16L
    
    // D-217 (temporary diagnostic): flash()'s own invalidate()->onDraw() latency, separate from the
    // service's own AdaptKeyHaptics processing-time log - a busy main thread can just as easily delay the
    // next frame being painted at all, even once handleKey() has already returned, so this is a genuinely
    // distinct number from "how fast was the letter processed". flashTimingPending guards against logging
    // every subsequent frame the flash stays lit for, not just the first one that actually shows it.
    private var flashRequestedAt = 0L
    private var flashTimingPending = false
    
    // D-184: a same-key re-press arriving while [flashKey] is still lit from the immediately preceding
    // release used to merge into one continuous highlight - ACTION_DOWN sets pressedKey to the same key
    // before the single resulting invalidate() ever renders an "off" frame, so a fast double-tap never
    // actually blinked twice despite flashDurationMs already being very short. paintSuppressedKey masks
    // JUST the paint for that one key for one frame so a genuine off-frame renders first; pressedKey and
    // all touch/keystroke handling (long-press, backspace repeat, release) are set immediately as before,
    // so this cannot drop or delay an actual keypress - only its highlight briefly blinks off then on.
    private var paintSuppressedKey: Key? = null
    private val paintSuppressEndRunnable = Runnable {
        paintSuppressedKey = null
        invalidate()
    }
    
    // D-596: the one-shot green confirmation flash after a language-pack install - green in its correct
    // role as the brief "done", never the persistent state (that is D-594's blue marker). Replaces the
    // ordinary space-key fill for spaceInstalledFlashDurationMs; much longer than the D-04 press flash
    // because it must be read as an acknowledgement, not merely seen.
    private var spaceInstalledFlashActive = false
    private val spaceInstalledFlashRunnable = Runnable {
        spaceInstalledFlashActive = false
        invalidate()
    }
    private val spaceInstalledFlashDurationMs = 600L
    private val repressGapMs = 16L
    
    // D-07: the accelerating backspace-on-hold repeat. Scheduled on ACTION_DOWN of the backspace key and
    // cancelled on release / move; backspaceRepeated suppresses the would-be single-delete tap once at
    // least one repeat has fired, so a hold never double-counts the initial deletion.
    private var backspaceRepeatRunnable: Runnable? = null
    private var backspaceStep = 0
    private var backspaceRepeated = false
    
    // D-631 (restoring D-07 / D-539): whether at least one repeat tick fired during THIS backspace press -
    // deliberately surviving cancelBackspaceRepeat(), which resets [backspaceRepeated] so its END event
    // fires exactly once. The release paths read the flag AFTER that reset ran (the top of ACTION_UP), so
    // reading [backspaceRepeated] there always saw false ever since the reset moved into the cancel
    // (v1.0.93's D-414-followup) - the hold's tap suppression was structurally dead and every hold release
    // fired one extra single delete on top of the ticks' deletions. Set at the first tick, cleared only in
    // beginPress (every new press starts clean, the D-30 precedent); read at this press's release paths
    // only, so a stale true can never leak into another key's tap.
    private var backspaceHoldFired = false
    
    // D-361 / D-702: how far Backspace currently reaches into its neighbour keys - resolveKey() consults this.
    private val stickyBackspaceZone = StickyBackspaceZone()
    
    private var downX = 0f
    private var downY = 0f
    private val touchSlopPx = ViewConfiguration.get(context).scaledTouchSlop
    
    // D-495: single-pointer-per-gesture tracking for the touch stream - see TouchSequenceTracker's own
    // KDoc for the tap-composition bug it closes. Shared between the ordinary key-press path below and
    // the D-401 cursor-control path: the two never both own a stream at once, because
    // handleCursorControlTouch() claims every event while the mode is armed.
    private val touchTracker = TouchSequenceTracker()
    
    // D-528: when a second pointer lands while a clean tap is still down, that first press is parked
    // intact instead of being lost (D-495's conservative kill) and commits as a plain tap at its own
    // finger's lift. Every field is frozen at park time, because the incoming pointer's ACTION_DOWN
    // overwrites the view's live press state immediately afterwards.
    private class ParkedPress(
        val pointerId: Int,
        val key: Key,
        val keyRect: RectF?,
        val downX: Float,
        val downY: Float,
        val ambiguity: AmbiguityResult,
        val recordWeight: Double,
        val recordSize: Float,
        val downAtMs: Long
    )
    
    private var parkedPress: ParkedPress? = null
    private var pressDownAtMs = 0L
    
    // D-702: recognises a mistap that is corrected at once.
    private val mistapTracker = MistapCorrectionTracker()
    
    /**
     * D-539: whether this field session has demonstrably lost touch UPs (any recovery fired). While
     * set, the D-401 cursor-control arm is skipped ([armCursorControl]'s own guard) - an orphaned
     * SPACE press must not capture the following taps - and stranded presses commit as taps even
     * when their long-press had already fired (a fingerless popup commits nothing, so the base
     * letter is the best available outcome). Reset per field from the service's onStartInput.
     */
    var touchUpLossDetected: Boolean = false
    
    /**
     * D-32: delay before a long-press fires (the alt char / popup). Set from the settings; defaults to
     * ~20 % below the system long-press timeout so the popup comes up sooner even without a stored value.
     */
    var longPressDelayMs: Long = (ViewConfiguration.getLongPressTimeout() * 0.8f).toLong()
    
    /**
     * D-614: the alt-popup selection hysteresis, in dp - how far the finger must penetrate past the
     * shared boundary of the currently selected popup cell before the neighbouring entry is selected;
     * the way back to the cell just left always needs half of it. Set from the settings; defaults to
     * 12 dp (comfortably above the ~8 dp system touch slop the D-198 gate already demands, well below
     * a deliberate neighbour-bound slide of the ~40 dp-minimal cells). The literal mirrors the shipped
     * default AdaptSettings.DEFAULT_ALT_POPUP_HYSTERESIS_DP - this view deliberately does not import
     * the settings layer (the service pushes every value in), so the pairing stays a documented one.
     */
    var altPopupHysteresisDp: Int = 12
    
    /**
     * D-361: whether a Backspace tap/repeat tick temporarily biases [resolveKey] toward Backspace itself
     * for any key geometrically adjacent to it - set from the settings (default on).
     */
    var backspaceStickyEnabled: Boolean = true
    
    /**
     * D-474: whether an ordinary key tap is fed into [offsetModel] (T-03) - set from the settings (default
     * on). Off means nothing new is recorded; what the model already holds still drives key resolution.
     */
    var touchLearningEnabled: Boolean = true
    
    /**
     * D-669: whether the currently focused field allows touch-zone learning AT ALL - the service pushes
     * false for an incognito-effective field (the user's 2026-12-21 call: the wide reading of "no
     * personalized learning" freezes the calibration there too), true everywhere else. Write-only, in
     * the same sense [touchLearningEnabled] is: what the model already holds still drives key resolution
     * and the raw-coordinate correction (a frozen model is still a usable model), and an unrecorded tap
     * carries [OffsetModel.NOT_RECORDED_WEIGHT] exactly like a learning-switched-off one already does.
     */
    var touchLearningFieldAllowed: Boolean = true
    
    /**
     * D-361: how long after the last Backspace activation the sticky zone above stays active. Set from the
     * settings - deliberately the same value as [de.froehlichmedia.adaptkey.settings.AdaptSettings.doubleTapDelayMs]
     * rather than its own separately tuned duration, per the user's own call: that window "hat sich gut
     * bewährt" for the same class of "was this really a second, deliberate tap" decision (G-05/A-07).
     */
    var backspaceStickyDelayMs: Long = 400L
    
    /** D-401: whether a long-press on the space bar arms the cursor/selection-control gesture (default off). */
    var cursorControlEnabled: Boolean = false
    
    /**
     * D-516/G-09: whether glide typing is switched on (the `d516_glide_typing` setting, default off).
     * The view gates stroke arming on this alone; whether the current *field* allows glide is the
     * separate [glideFieldAllowed] flag below, which the service re-derives per field.
     */
    var glideTypingEnabled: Boolean = false
    
    /**
     * D-516/G-09: whether the currently focused field allows glide at all - false for the verbatim
     * surfaces (login/URL/email fields, the no-suggestions flag) and the emoji-search capture mode.
     * Re-derived per field by the service; never true together with a password field.
     */
    var glideFieldAllowed: Boolean = false
    
    /**
     * D-508: percentage scaling (1.0 = the hardcoded base distance) of the G-01 space-bar language
     * swipe's own travel requirement. Set from the settings; the D-57 per-gesture factor applies on
     * top of this, so the calibrated relationship between the gestures survives scaling unchanged.
     */
    var spaceSwipeScaleFactor: Float = 1f
    
    /**
     * D-508: percentage scaling (1.0 = the hardcoded base distance) of the field gestures' own travel
     * requirement (dismiss-down, horizontal page swipe, backspace word-delete). Set from the settings.
     */
    var fieldSwipeScaleFactor: Float = 1f
    
    /**
     * D-508: how long the backspace key must be held before the accelerating repeat delete (D-07) fires
     * its first tick - deliberately the same default as [BackspaceRepeat.INITIAL_DELAY_MS], which this
     * setting makes user-configurable (and the D-508 profiles vary). Set from the settings.
     */
    var backspaceRepeatInitialDelayMs: Long = BackspaceRepeat.INITIAL_DELAY_MS
    
    // D-401: the space-bar cursor/selection-control gesture's own running state - see armCursorControl()/
    // handleCursorControlTouch() and CursorControlGesture's own class KDoc for the full mechanism. Reuses
    // downX/downY as its own origin (T-01's already-recorded initial contact point) rather than a second,
    // redundant pair of fields.
    private var cursorControlActive = false
    private var cursorControlStage = CursorControlGesture.Stage.CURSOR
    private var cursorControlGraceActive = false
    
    // D-516/G-09: the glide stroke's own state. The pure [GlideGestureController] owns the claim
    // and throttle decisions (see its own class KDoc); the trail below is this view's own drawing
    // state - segment-wise alpha by age (plan §4.4: fade ~0.6-0.8 s, thin line, hint colour), kept
    // fading after the stroke ends until the last segment expires.
    private val glideController = GlideGestureController()
    private val glideTrail = ArrayList<GlideTrailPoint>()
    
    /** One drawn trail sample; age-driven alpha comes from [GlideTrailPoint.atMs]. */
    private class GlideTrailPoint(val x: Float, val y: Float, val atMs: Long)
    
    // D-508: true only for the very touch that armed the gesture (the finger was still down when the
    // long-press fired) and reset by the first ACTION_DOWN afterwards - so a lift-grace re-touch, which
    // is an explicitly deliberate gesture entry, can never be mistaken for the slow-tap case the
    // "empty arm" rescue below exists for.
    private var cursorControlArmingTouchActive = false
    private var cursorControlCrosshairX = 0f
    private var cursorControlCrosshairY = 0f
    private var cursorControlCrosshairAnimator: ValueAnimator? = null
    private val cursorControlStillnessRunnable = Runnable {
        if (cursorControlActive && cursorControlStage == CursorControlGesture.Stage.CURSOR) {
            cursorControlStage = CursorControlGesture.Stage.SELECTION
            playCursorControlStageHaptic()
            onCursorControlListener?.onCursorControlStageChanged(cursorControlStage)
            invalidate()
        }
    }
    private val cursorControlGraceRunnable = Runnable { endCursorControl() }
    
    // D-20 / D-35: field gestures (dismiss-down, surface swipe, word-delete) need a clearly larger travel
    // so a faint motion no longer triggers them; the space-bar language swipe (G-01) stays smaller,
    // proportional to the narrow space bar, but still deliberate.
    // D-631/D-632: the per-key swipes (the word-delete swipe, G-02, and the period/comma instant
    // alt-popup swipe) are the field gestures that leave that larger world - measured at the
    // three-key-width field distance the word delete was device-unreachable (the finger would have to
    // cross roughly a third of the keyboard) and the alt-popup swipe would be far too slow for a
    // feature whose whole point is "ohne Verzögerung" - so both live in the same 44 dp world as the
    // space class's base, beside which the constant lives, and the pure SwipeThreshold shares
    // KeyGesture.isAltPopupSwipeKey so policy and threshold can never disagree about its keys. The
    // touch-slop and D-380 smear tolerances are untouched: a sub-distance drift still classifies as
    // nothing, so a smeared backspace tap never becomes a word deleter and a smeared period tap never
    // becomes a popup open.
    private val fieldSwipeThresholdPx = dp(110f)
    private val spaceSwipeThresholdPx = dp(44f)
    private val perKeySwipeThresholdPx = dp(44f)
    
    // D-05: lazily resolved so SoundPool is only built when the sound feedback is actually used. D-05/D-06
    // (§14 fix): the toggles must be authoritative, so the feedback bypasses the system "touch sounds" /
    // "touch vibration" settings that silenced AudioManager.playSoundEffect and performHapticFeedback on
    // device. Sound is now a short, bundled typewriter-click sample (D-70) instead of a synthesised
    // ToneGenerator DTMF-style beep, which cannot render anything but a pure/dual sine tone; haptic is the
    // Vibrator directly (below).
    private val soundPool by lazy {
        runCatching {
            // D-83: USAGE_GAME routes through the audio policy's lowest-latency path for short one-shot
            // effects (SoundPool's own reference usage) - a key click is exactly that kind of sound, and
            // USAGE_ASSISTANCE_SONIFICATION was measurably slower to start on device.
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            SoundPool.Builder().setMaxStreams(SOUND_MAX_STREAMS).setAudioAttributes(attributes).build().also { pool ->
                // D-88: one shared listener for every sample this pool ever loads (SoundPool keeps only the
                // most recently registered listener, so installing a fresh one per sample in each
                // ensure*Loaded() would silently drop an earlier sample's "loaded" flip on the next call) -
                // it just checks which of the (possibly still-zero) ids the completed sample matches.
                pool.setOnLoadCompleteListener { _, sampleId, status ->
                    if (status != 0) {
                        return@setOnLoadCompleteListener
                    }
                    when (sampleId) {
                        clickSoundId -> clickSoundLoaded = true
                        acceptSoundId -> acceptSoundLoaded = true
                    }
                }
            }
        }.getOrNull()
    }
    
    // D-70: SoundPool.load() decodes off-thread; a key pressed before it finishes must not crash or play
    // garbage, so playback is gated on this flag rather than assuming the id is ready once loaded() returns.
    private var clickSoundId = 0
    private var clickSoundLoaded = false
    
    // D-88: same idea, for the separate "suggestion accepted" sample.
    private var acceptSoundId = 0
    private var acceptSoundLoaded = false
    // D-66: Context.getSystemService(Vibrator::class.java) is deprecated from API 31 (S) onward in favour
    // of VibratorManager.getDefaultVibrator() - on some OEM builds targeting the newer API the legacy path
    // silently produced no vibration at all, which matches the on-device symptom (D-06/D-34's amplitude and
    // duration tuning never mattered because nothing reached the hardware).
    private val vibrator: Vibrator? by lazy {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Vibrator::class.java)
            }
        }.getOrNull()
    }
    
    // D-681: the base row height (BASE_ROW_HEIGHT_DP = today's Normal size) and the effective one -
    // the base scaled by the active height preset's multiplier (1.0 at Normal, so today's math is
    // unchanged). Only the preset key is stored, never any derived px (the D-301 lesson).
    private val baseRowHeightPx = dp(BASE_ROW_HEIGHT_DP)
    private var rowHeightPx = baseRowHeightPx
    // D-21 (§13): a few px of cell padding between keys (Gboard-like) so they read as separate keys.
    private val gapPx = dp(5f)
    private var keyRadiusPx = dp(6f)
    
    // The resolved skin (colours, key shapes); [applySkin] pushes it into the Paints below.
    private var skin: Skin = SkinResolver.original(context)
    private var keyInsetXPx = 0f
    private var keyInsetYPx = 0f
    private var keyShadowPx = 0f
    // Scratch rects for the per-key draw, so onDraw allocates nothing.
    private val keyDrawRect = RectF()
    private val keyShadowRect = RectF()
    private val popupCellRect = RectF()
    
    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    
    private val specialKeyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val switchKeyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val accentKeyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val keyShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val keyBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    
    // D-04: a distinct pressed colour (not key_background_special, which the special keys already use at
    // rest) so every key - including the space bar, shift and enter - visibly flashes when pressed.
    private val pressedKeyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    
    // D-337: a bold stroked border drawn around the Shift key while Caps Lock is engaged (Option A: a
    // persistent frame, visually distinct from the momentary pressedKeyPaint fill flash). Does not change the
    // key's size or position - only an overlay stroke, so neighbour keys and hit-targets stay untouched.
    private val capsLockBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(3f)
    }
    
    // D-416: the quiet dot drawn above the space key's label while pendingSpaceIndicator is armed - reuses
    // the same subtle colour as the corner hint glyphs (key_hint) rather than a new accent colour, since the
    // whole point is a quiet confirmation, not a loud one.
    private val pendingSpaceIndicatorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    
    // D-502: the space key's language-swipe chevrons - same deliberately quiet key_hint colour as the
    // pendingSpaceIndicator dot above (a discovery affordance, not an accent), between the corner hint
    // size (11dp) and the key label size (20dp) so they read at a glance without competing with the label.
    // Sized and positioned as considered starting points, easy to retune on device feedback - same
    // precedent as every other visual constant in this file.
    private val spaceSwipeHintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = dp(14f)
    }
    
    // D-594: the space-bar update marker - a full blue fill plus the second line's own dark ink (a
    // dedicated colour, not key_text: the night palette's light key_text would vanish on the blue).
    // The second line is sized between the corner hints (11dp) and the label (20dp), same
    // considered-starting-point precedent as every other visual constant in this file.
    private val spaceUpdateBackgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val spaceUpdateTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = dp(SpaceUpdateMarker.SUB_TEXT_SIZE_DP)
    }
    private val llmLinePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val spaceUpdateMarkerText: String = context.getString(R.string.d594_space_update_label)
    
    // D-596: the one-shot green "install confirmed" fill, replacing the space key's ordinary paint for
    // the flash duration (see spaceInstalledFlashActive above).
    private val spaceInstalledFlashPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    
    // D-401: the cursor-control gesture's own crosshair - Stage 1 (moving the caret) reuses the app's
    // established accent blue (link_text/caps_lock_border's own colour); Stage 2 (selecting) switches to
    // the already-established "confirmed/active" green (suggestion_learned_text's own colour) rather than
    // introducing either as a new, dedicated colour resource.
    private val cursorControlCursorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2.5f)
    }
    private val cursorControlSelectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2.5f)
    }
    
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = dp(20f)
    }
    
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.RIGHT
        textSize = dp(11f)
    }
    
    // D-509: the left corner's own paint - identical to [hintPaint] except its alignment, so a left-corner
    // glyph starts at the key's left-edge inset (the right corner keeps ending at the right-edge inset).
    private val leftHintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.LEFT
        textSize = dp(11f)
    }
    
    // D-516/G-09: the glide trail's own paint - thin rounded line in the hint colour (the plan's
    // "Farbe aus dem Hint/Akzent-Repertoire"; dark theme inherits it like every other key_hint user),
    // per-segment alpha set at draw time, so the shared Paint is mutated only inside this view's own
    // draw call, never while other draws hold it.
    private val glideTrailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2.5f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    
    // D-01 / D-44: the horizontal long-press popup. Active while popupKey is non-null. The alternatives are
    // a single row of cells above the key, centred over the stem so the pre-selected cell (the key's own
    // character) sits over the finger; sliding the finger left/right below the row changes popupSelectedIndex
    // (the cell above the pointer x), and release commits it.
    private var popupKey: Key? = null
    private var popupAlternatives: List<String> = emptyList()
    // D-144: each cell's own width, sized to its own text content (computed once in openPopup(), since the
    // alternatives never change while a popup is showing) - previously a single uniform popupCellWidthPx,
    // which overflowed for wide multi-character content (e.g. a URL protocol popup's "https://"/"ftp://").
    private var popupCellWidths: List<Float> = emptyList()
    private var popupSelectedIndex = 0
    
    /**
     * D-520: the alternating popup's "no cell selected" sentinel - the popup opened but the finger
     * never slid to a cell, so a release commits the key's own release default ([Key.defaultCornerHint],
     * the corner currency drawn on the key, deliberately absent from this popup's cells). Once the
     * finger moves, [updatePopupSelection] resolves a real cell index from the pointer x through the
     * D-614 hysteresis, exactly like every other popup's selection, and that cell commits. The same
     * value doubles as [popupCameFromIndex]'s "no known departure cell" state.
     */
    private val POPUP_NO_CELL_SELECTED = HorizontalLongPressPopup.NO_CELL_SELECTED
    // D-614: the selection's hysteresis state - the cell the current selection came from (the way back
    // to it is discounted to the half threshold), and the anchor cell the hops start from while the
    // D-520 sentinel above still holds (the cell over the host key, set in openPopup()).
    private var popupCameFromIndex = POPUP_NO_CELL_SELECTED
    private var popupAnchorIndex = 0
    private var popupRowLeft = 0f
    private var popupRowTop = 0f
    // D-144: the floor every cell width is coerced to, and the horizontal padding added around a cell's own
    // measured text - a single glyph (e.g. "!") still gets a comfortably tappable cell, not just its own
    // tight text bounds.
    private val popupCellMinWidthPx = dp(40f)
    private val popupCellPaddingPx = dp(10f)
    private val popupCellHeightPx = dp(42f)
    // D-54: how far a single-cell popup is nudged towards the keyboard centre so the finger does not hide it
    // (5 units - a little less than the D-55 space-row gap; a half-cell was too much).
    private val popupSingleNudgePx = dp(5f)
    
    private val popupBackgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    
    private val popupSelectedPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    
    private val popupBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }
    
    // D-24: touch-model overlay - a translucent spread ellipse plus a solid dot at the expected strike point.
    // D-501: the colours are resources (values-night adapts them to the dark palette) rather than the
    // former literals, like every other colour this view draws.
    private val touchModelFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    
    private val touchModelStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }
    
    private val touchModelDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    // D-649: the seed marker - a small hollow ring at the seed strike point, plus the tension line
    // drawn from the learned strike point to it while the learned centre sits beyond the spring gate.
    // Deliberately the touch-model dot's own colour: the marker is part of the T-06 overlay's existing
    // palette, no new skin resource needed.
    private val touchModelSeedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }
    
    init {
        applySkin(skin)
    }
    
    /** Updates every skinned Paint and dimension in place and redraws; never called from onDraw. */
    fun applySkin(newSkin: Skin) {
        skin = newSkin
        setBackgroundColor(newSkin.keyboardBackground)
        keyPaint.color = newSkin.keyBackground
        specialKeyPaint.color = newSkin.modifierKeyBackground
        switchKeyPaint.color = newSkin.switchKeyBackground
        accentKeyPaint.color = newSkin.accentKeyBackground
        pressedKeyPaint.color = newSkin.keyPressedBackground
        keyShadowPaint.color = newSkin.keyShadow
        keyBorderPaint.color = newSkin.keyBorder
        keyBorderPaint.strokeWidth = dp(newSkin.keyBorderWidthDp)
        capsLockBorderPaint.color = newSkin.capsLockBorder
        pendingSpaceIndicatorPaint.color = newSkin.keyHint
        spaceSwipeHintPaint.color = newSkin.keyHint
        spaceUpdateBackgroundPaint.color = newSkin.spaceUpdateBackground
        spaceUpdateTextPaint.color = newSkin.spaceUpdateText
        llmLinePaint.color = newSkin.barTier3Text
        llmLinePaint.alpha = LLM_LINE_ALPHA
        spaceInstalledFlashPaint.color = newSkin.spaceInstalledFlash
        cursorControlCursorPaint.color = newSkin.cursorAccent
        cursorControlSelectionPaint.color = newSkin.barLearnedText
        textPaint.color = newSkin.keyText
        hintPaint.color = newSkin.keyHint
        leftHintPaint.color = newSkin.keyHint
        glideTrailPaint.color = newSkin.glideTrail
        popupBackgroundPaint.color = newSkin.popupBackground
        popupSelectedPaint.color = newSkin.popupSelected
        popupBorderPaint.color = newSkin.popupBorder
        touchModelFillPaint.color = newSkin.touchModelFill
        touchModelStrokePaint.color = newSkin.touchModelStroke
        touchModelDotPaint.color = newSkin.touchModelDot
        touchModelSeedPaint.color = newSkin.touchModelDot
        val typeface = if (newSkin.labelWeight == 400 || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            null
        } else {
            Typeface.create(Typeface.DEFAULT, newSkin.labelWeight, false)
        }
        textPaint.typeface = typeface
        keyRadiusPx = dp(newSkin.keyCornerRadiusDp)
        keyInsetXPx = dp(newSkin.keyInsetHorizontalDp)
        keyInsetYPx = dp(newSkin.keyInsetVerticalDp)
        keyShadowPx = dp(newSkin.keyShadowDp)
        invalidate()
    }
    
    /**
     * Applies several row-affecting properties with at most one [rebuildRows] at the end, instead of one
     * rebuild (rows + key rects + requestLayout) per property. Nestable.
     */
    fun batchUpdate(block: AdaptKeyboardView.() -> Unit) {
        batchDepth++
        try {
            block()
        } finally {
            batchDepth--
            if (batchDepth == 0 && rebuildPending) {
                rebuildPending = false
                rebuildRows()
            }
        }
    }
    
    private var batchDepth = 0
    private var rebuildPending = false
    
    /** Number of [rebuildRows] runs so far - for tests that pin the changed-value guards. */
    @VisibleForTesting
    internal var rebuildCount = 0
        private set
    
    private fun rebuildRows(precomputed: List<List<Key>>? = null) {
        if (batchDepth > 0) {
            rebuildPending = true
            return
        }
        rebuildCount++
        rows = precomputed ?: rowsFor(surface, symbolPage)
        if (width > 0) {
            layoutKeys(width)
        }
        requestLayout()
        invalidate()
    }
    
    /**
     * The key rows for [targetSurface] / [targetSymbolPage], without touching [rows] itself (D-86: lets
     * [switchPage] compare the target's row count against the current one before committing to it, to
     * decide whether the resize should happen before or after the slide).
     */
    private fun rowsFor(targetSurface: InputSurface, targetSymbolPage: Int): List<List<Key>> {
        return when (targetSurface) {
            // G-01/D-314: the letter surface is the Greek alphabet, French AZERTY, or the Latin QWERTZ/
            // QWERTY layout (D-106 stage 1's own y/z-swap variant flag).
            // The apostrophe key (QWERTY/QWERTZ/AZERTY only) follows [apostropheKeyMode].
            InputSurface.LETTERS -> when (layoutKind) {
                // D-555: the emoji key rides every geometry - universal like the number row (C-09),
                // never per-layout gated.
                LayoutKind.GREEK -> GreekLayout.rows(proportions, effectiveShowNumberRow, urlMode, emailMode, systemLocale, showEmojiKey = showEmojiKey, showDictationHint = dictationEnabled)
                LayoutKind.SERBIAN_CYRILLIC -> SerbianLayout.rows(proportions, effectiveShowNumberRow, urlMode, emailMode, systemLocale, showEmojiKey = showEmojiKey, showDictationHint = dictationEnabled)
                LayoutKind.RUSSIAN_CYRILLIC -> JcukenLayout.rows(proportions, effectiveShowNumberRow, urlMode, emailMode, systemLocale, ukrainian = false, showEmojiKey = showEmojiKey, showDictationHint = dictationEnabled)
                LayoutKind.UKRAINIAN_CYRILLIC -> JcukenLayout.rows(proportions, effectiveShowNumberRow, urlMode, emailMode, systemLocale, ukrainian = true, showEmojiKey = showEmojiKey, showDictationHint = dictationEnabled)
                LayoutKind.LATIN_AZERTY -> AzertyLayout.rows(proportions, effectiveShowNumberRow, letterHints, urlMode, emailMode, systemLocale, showApostropheKey = apostropheKeyMode.showsKey(layoutKind, apostropheTypingEnglish), showEmojiKey = showEmojiKey, showDictationHint = dictationEnabled)
                LayoutKind.LATIN_AZERBAIJANI -> AzerbaijaniLayout.rows(proportions, effectiveShowNumberRow, letterHints, urlMode, emailMode, systemLocale, showEmojiKey = showEmojiKey, showDictationHint = dictationEnabled)
                LayoutKind.LATIN_QWERTZ -> KeyboardLayout.rows(proportions, effectiveShowNumberRow, letterHints, qwerty = false, urlMode = urlMode, emailMode = emailMode, locale = systemLocale, showApostropheKey = apostropheKeyMode.showsKey(layoutKind, apostropheTypingEnglish), showEmojiKey = showEmojiKey, showDictationHint = dictationEnabled)
                LayoutKind.LATIN_QWERTY -> KeyboardLayout.rows(proportions, effectiveShowNumberRow, letterHints, qwerty = true, urlMode = urlMode, emailMode = emailMode, locale = systemLocale, showApostropheKey = apostropheKeyMode.showsKey(layoutKind, apostropheTypingEnglish), showEmojiKey = showEmojiKey, showDictationHint = dictationEnabled)
            }
            
            InputSurface.SYMBOLS -> SymbolLayout.rows(targetSymbolPage, proportions, systemLocale)
            // The emoji panel is a separate view; this surface is never actually drawn.
            InputSurface.EMOJI -> emptyList()
        }
    }
    
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = (rows.size * rowHeightPx + gapPx + extraSpacingPx()).toInt() + paddingTop + paddingBottom
        setMeasuredDimension(width, height)
    }
    
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        layoutKeys(w)
    }
    
    private fun layoutKeys(totalWidth: Int) {
        keyRects.clear()
        val left = paddingLeft.toFloat()
        val usableWidth = totalWidth - paddingLeft - paddingRight
        // D-86: anchored to the bottom (just above paddingBottom), not the top - see switchPage() for why:
        // whenever this view's current height doesn't (yet) match what `rows` needs (a page switch mid-
        // slide), the bottom-most row (typically space/enter) stays pinned to its usual position and any
        // slack lands as blank space above the top row, instead of the whole page sitting at the
        // container's top edge. Exactly reproduces the old top-down result once height matches rows again
        // (onMeasure() sizes the view to that same contentHeight plus padding, so top ends up at
        // paddingTop + gapPx either way in the steady state).
        val contentHeight = rows.size * rowHeightPx + gapPx + extraSpacingPx()
        var top = height - paddingBottom - contentHeight + gapPx
        
        for (row in rows) {
            // D-55: extra gap directly above the space/enter row.
            if (isSpaceRow(row)) {
                top += dp(extraSpaceAboveSpaceRowDp.toFloat())
            }
            val totalWeight = row.sumOf { it.weight.toDouble() }.toFloat()
            val unit = (usableWidth - gapPx * (row.size + 1)) / totalWeight
            var x = left + gapPx
            for (key in row) {
                val keyWidth = unit * key.weight
                val rect = RectF(x, top, x + keyWidth, top + rowHeightPx - gapPx)
                keyRects.add(key to rect)
                x += keyWidth + gapPx
            }
            top += rowHeightPx
            // D-55: extra gap directly below the number row.
            if (isNumberRow(row)) {
                top += dp(extraSpaceBelowNumberRowDp.toFloat())
            }
        }
        // D-649: the geometry just changed - re-derive the seed anchors so the return spring and the
        // T-06 seed marker always work against the current live layout (key-enlargement sliders and
        // page switches included).
        installSeedAnchors()
    }
    
    /** D-55: total extra vertical spacing added by the number-row / space-row gaps, in pixels. */
    private fun extraSpacingPx(): Float {
        var extra = 0f
        for (row in rows) {
            if (isNumberRow(row)) {
                extra += dp(extraSpaceBelowNumberRowDp.toFloat())
            }
            if (isSpaceRow(row)) {
                extra += dp(extraSpaceAboveSpaceRowDp.toFloat())
            }
        }
        return extra
    }
    
    private fun isNumberRow(row: List<Key>): Boolean {
        return row.isNotEmpty() && row.all { it.code == KeyCode.CHAR && it.char?.isDigit() == true }
    }
    
    private fun isSpaceRow(row: List<Key>): Boolean {
        return row.any { it.code == KeyCode.SPACE }
    }
    
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        // D-82: the container disables clipChildren (D-53) so the long-press popup can overflow upward
        // over the suggestion bar - but that same permissiveness let D-76's deferred-resize slide bleed
        // past this view's own (temporarily stale) bounds into the bottom gesture-nav inset padding when
        // growing into a page with more rows. Key drawing is explicitly clipped to the view's own current
        // bounds to prevent that, regardless of the container's clipChildren setting; the popup below is
        // deliberately drawn outside this clip so its own overflow keeps working.
        canvas.save()
        canvas.clipRect(0f, 0f, width.toFloat(), height.toFloat())
        // D-401: every key dims to 30% opacity while the cursor-control gesture is active - a single alpha
        // layer around the ordinary key drawing below, rather than touching drawKeys()'s own per-key Paint
        // objects (which are shared, reused instances, not safe to mutate here).
        if (cursorControlActive) {
            canvas.saveLayerAlpha(0f, 0f, width.toFloat(), height.toFloat(), (255 * CursorControlGesture.DIMMED_KEY_ALPHA).toInt())
        }
        // D-58: while a page switch is animating, the outgoing page slides out and the current (new) page
        // slides in from the opposite edge; slideSign carries the direction (see switchPage()).
        if (slideOutKeyRects.isNotEmpty()) {
            canvas.save()
            canvas.translate(-slideT * width * slideSign, 0f)
            drawKeys(canvas, slideOutKeyRects, slideOutLettersSurface)
            canvas.restore()
            canvas.save()
            canvas.translate((1f - slideT) * width * slideSign, 0f)
            drawKeys(canvas, keyRects, surface == InputSurface.LETTERS)
            canvas.restore()
        } else {
            drawKeys(canvas, keyRects, surface == InputSurface.LETTERS)
        }
        if (cursorControlActive) {
            canvas.restore()
        }
        // D-516/G-09: the glide trail, clipped like the keys (it belongs to the keyboard body).
        drawGlideTrail(canvas)
        canvas.restore()
        if (showTouchModel) {
            drawTouchModel(canvas)
        }
        drawLongPressPopup(canvas)
        drawCursorControlOverlay(canvas)
    }
    
    /** D-129: identifies the calculator minus key by its own character, matching [KeyboardLayout.hasLongPressAction]. */
    private fun isSignFlipKey(key: Key): Boolean {
        return key.code == KeyCode.CHAR && key.char == SymbolLayout.MINUS_SIGN
    }
    
    private fun drawKeys(canvas: Canvas, rects: List<Pair<Key, RectF>>, lettersSurface: Boolean) {
        // textPaint's size is fixed, so its vertical centring offset is the same for every key.
        val textCenterOffset = (textPaint.descent() + textPaint.ascent()) / 2f
        for ((key, slotRect) in rects) {
            // D-59: the disabled combined key is drawn as empty space, keeping its slot (neighbours do not grow).
            if (isHiddenKey(key)) {
                continue
            }
            // The skin's visual inset; the slot rect itself (touch geometry) stays untouched.
            val rect = if (keyInsetXPx == 0f && keyInsetYPx == 0f) {
                slotRect
            } else {
                keyDrawRect.set(slotRect.left + keyInsetXPx, slotRect.top + keyInsetYPx, slotRect.right - keyInsetXPx, slotRect.bottom - keyInsetYPx)
                keyDrawRect
            }
            val style = skin.styleFor(key.code, key.char, key.specialStyling, lettersSurface)
            val restPaint = when (style) {
                KeyStyle.LETTER -> keyPaint
                KeyStyle.MODIFIER -> specialKeyPaint
                KeyStyle.SWITCH -> switchKeyPaint
                KeyStyle.ACCENT -> accentKeyPaint
            }
            // D-594: the space bar's blue update-marker fill - below the press feedback (a pressed
            // space must keep its ordinary flash) but above the ordinary paints.
            val spaceMarker = showsSpaceUpdateMarker(key)
            val paint = when {
                // D-184: this key is mid-repress-gap - paint it as unpressed for one frame even though
                // pressedKey already points at it, so the following frame's highlight reads as a new blink.
                // D-527: a §53 TEXT key may opt out of the special function-key styling - the currency
                // key is an ordinary symbol key in role and paints like any character key.
                key === paintSuppressedKey -> restPaint
                key === pressedKey || key === flashKey -> pressedKeyPaint
                // D-596: the one-shot green install confirmation outranks the marker fill - the install
                // has just happened, the "done" flash is the more current truth (and the service has
                // already recomputed the marker off by the time this can show).
                key.code == KeyCode.SPACE && spaceInstalledFlashActive -> spaceInstalledFlashPaint
                key.code == KeyCode.SPACE && spaceMarker -> spaceUpdateBackgroundPaint
                else -> restPaint
            }
            // D-217 (temporary diagnostic): the first frame that actually paints flashKey is the answer to
            // "how fast did the flash effect update" - logged once per flash (flashTimingPending), not on
            // every subsequent frame it stays lit for.
            if (key === flashKey && flashTimingPending) {
                flashTimingPending = false
                if (DiagnosticLog.active) logHaptics(
                    "flash painted key=${key.id} requested at $flashRequestedAt, visible after " +
                        "${SystemClock.uptimeMillis() - flashRequestedAt}ms",
                    prefix = "flash"
                )
            }
            val radius = if (skin.pillSwitchAndAccentKeys && (style == KeyStyle.SWITCH || style == KeyStyle.ACCENT)) {
                minOf(rect.width(), rect.height()) / 2f
            } else {
                keyRadiusPx
            }
            if (keyShadowPx > 0f) {
                keyShadowRect.set(rect.left, rect.top + keyShadowPx, rect.right, rect.bottom + keyShadowPx)
                canvas.drawRoundRect(keyShadowRect, radius, radius, keyShadowPaint)
            }
            canvas.drawRoundRect(rect, radius, radius, paint)
            if (keyBorderPaint.strokeWidth > 0f) {
                canvas.drawRoundRect(rect, radius, radius, keyBorderPaint)
            }
            // D-337: a bold border around the Shift key while Caps Lock is engaged - drawn after the
            // background fill so the stroke sits on top of it, but before the label so the glyph stays clear.
            if (key.code == KeyCode.SHIFT && capsLock) {
                canvas.drawRoundRect(rect, radius, radius, capsLockBorderPaint)
            }
            // D-416: a quiet dot above the space key's own label while a deferred A-12 auto-space is
            // genuinely pending - the only on-screen confirmation left now that the space is no longer
            // inserted eagerly (see pendingSpaceIndicator's own KDoc).
            if (key.code == KeyCode.SPACE && pendingSpaceIndicator) {
                canvas.drawCircle(rect.centerX(), rect.top + dp8Px, dp2_5Px, pendingSpaceIndicatorPaint)
            }
            if (key.code == KeyCode.SPACE && llmRunning && !spaceMarker) {
                val halfWidth = dp(LLM_LINE_WIDTH_DP) / 2
                val bottom = rect.bottom - dp(LLM_LINE_BOTTOM_DP)
                val height = dp(LLM_LINE_HEIGHT_DP)
                canvas.drawRoundRect(rect.centerX() - halfWidth, bottom - height, rect.centerX() + halfWidth, bottom, height / 2, height / 2, llmLinePaint)
            }
            
            val label = labelFor(key)
            val cx = rect.centerX()
            val baseline = rect.centerY() - textCenterOffset
            // D-594: the marker's two-line block replaces the ordinary single-centred label when the
            // key is tall enough; below it, the existing single-line behaviour (including the D-130
            // fade) is untouched.
            if (spaceMarker && spaceMarkerTwoLinesFit(rect.height())) {
                drawSpaceUpdateMarkerLabel(canvas, cx, rect.centerY())
            } else if (key.code == KeyCode.SPACE && spaceLabelFadeFrom != null) {
                // D-130: the space key's own label cross-fades while a language-change acknowledgement
                // is playing, instead of jumping straight to the new text.
                drawFadingSpaceLabel(canvas, cx, baseline)
            } else {
                // Pressed/flashed keys share the pressed fill, so they take the ordinary label colour.
                val labelColor = when {
                    paint !== restPaint -> skin.keyText
                    style == KeyStyle.SWITCH -> skin.switchKeyText
                    style == KeyStyle.ACCENT -> skin.accentKeyText
                    else -> skin.keyText
                }
                if (labelColor != skin.keyText) {
                    textPaint.color = labelColor
                    canvas.drawText(label, cx, baseline, textPaint)
                    textPaint.color = skin.keyText
                } else {
                    canvas.drawText(label, cx, baseline, textPaint)
                }
            }
            
            // D-502: the G-01 language-swipe chevrons flanking the language label, shown only where the
            // gesture itself exists (SpaceSwipeHints' tested policy).
            if (showsLanguageSwipeHints(key)) {
                drawSpaceSwipeHints(canvas, rect)
            }
            
            val hint = key.hint
            val leftHint = key.leftHint
            if (KeyCornerHints.visible(key.code, showAltHints)) {
                if (hint != null) {
                    canvas.drawText(cornerHintDisplayTextFor(key, hint), rect.right - dp6Px, rect.top + dp14Px, hintPaint)
                } else if (isSignFlipKey(key)) {
                    // D-129 (second pass): the calculator minus key's own long-press sign-flip (§31) has
                    // neither a hint nor alternatives - §31 deliberately kept it that way, since giving it
                    // either would wrongly route its long-press through the hint/alternatives commit-text
                    // pipeline instead of SignFlip. The first attempt reused MORE_ALTERNATIVES_GLYPH (the
                    // generic "a D-01 alternatives popup awaits" triangle) here, but that is actively
                    // misleading for this key - no popup ever appears. SIGN_FLIP_GLYPH ("±", the plus/minus
                    // ligature the user asked for) reads directly as "flips the sign" instead.
                    canvas.drawText(SIGN_FLIP_GLYPH, rect.right - dp6Px, rect.top + dp14Px, hintPaint)
                } else if (key.alternatives.size >= 2) {
                    // D-98: a key with no corner glyph but a multi-alternative popup (D-01) - comma,
                    // period, the calculator page's ×/÷/=/currency keys, etc. - still gets a corner
                    // indicator instead of no visual cue at all, Gboard/AOSP-style.
                    // D-509: corner-aware - the triangle only fills a corner slot no real corner glyph
                    // occupies; a key showing a corner advertises its popup through that corner itself.
                    // The RIGHT corner is the one it fills, and it stays free even when the LEFT corner
                    // carries a glyph: D-633's URL-mode `/` key is left-only (`?` as its left corner) and
                    // keeps its triangle here, so the popup stays advertised on the triangle side the
                    // user asked to keep. Dual-corner keys never reach this branch - their own `hint`
                    // is drawn by the first branch above.
                    canvas.drawText(MORE_ALTERNATIVES_GLYPH, rect.right - dp6Px, rect.top + dp14Px, hintPaint)
                }
                if (leftHint != null) {
                    // D-509: the left corner drawn independently of the right one - same baseline, same
                    // 6dp inset mirrored to the key's left edge. Never suppresses (or is suppressed by)
                    // the right corner, the sign-flip glyph, or the triangle above.
                    canvas.drawText(cornerHintDisplayTextFor(key, leftHint), rect.left + dp6Px, rect.top + dp14Px, leftHintPaint)
                }
            }
        }
    }
    
    /**
     * D-24: draws the learned touch model over the keys - for every key that has ever recorded a tap
     * ([OffsetModel.record] runs for any resolved key, not only [KeyCode.CHAR] ones), a translucent ellipse
     * of the tap spread (per-axis std deviation) centred on the expected strike point (key centre plus the
     * learned mean offset), with a solid dot at that point.
     * 
     * D-109: the centre uses [OffsetModel.cappedMeanOffset], the same bound [OffsetModel]'s own key
     * resolution applies internally - not the raw, uncapped [OffsetModel.Spread.meanDx]/`meanDy] - so the
     * visualisation never shows a drift more extreme than what the model will actually do when resolving
     * a real tap. D-133/D-231/D-233: every one of the four directional bounds is included, for the same
     * reason.
     * 
     * D-236: previously filtered to `key.code == KeyCode.CHAR` only - silently hid Shift/Backspace/Enter/
     * Space (and the calculator page's `sin`/`deg` [KeyCode.TEXT] keys) even though they are trained exactly
     * like any other key, which made D-231's/D-233's own Enter/Backspace/`m` drift impossible to actually
     * see. Removed entirely - [OffsetModel.spreadFor] already returns null for a genuinely untrained (or
     * unreachable/hidden) key, so no separate filter is needed.
     *
     * D-649: where a seed anchor is installed (a pattern was calibrated), a hollow ring marks the seed
     * strike point, and a tension line connects it to the learned dot while the learned centre sits
     * beyond [OffsetModel.CENTER_GATE_FRACTION] of the half-size away - the return spring's "Feder",
     * visible as it pulls a frayed dot back onto its ring.
     */
    private fun drawTouchModel(canvas: Canvas) {
        val model = offsetModel ?: return
        val minRadius = dp(3f)
        for ((key, rect) in keyRects) {
            // The untrained guard stays exactly as it was: a key with no stats at all draws nothing.
            // D-656: seeded keys (now including Backspace/Enter) carry seed stats, so their ellipses
            // and seed rings appear from the first paint.
            if (model.spreadFor(key.id) == null) continue
            val capXLeft = (rect.width() / 2f).toDouble() * (leftwardOffsetFactorFor(key) ?: model.maxOffsetFactor)
            val capYUp = (rect.height() / 2f).toDouble() * (upwardOffsetFactorFor(key) ?: model.maxOffsetFactor)
            val capYDown = (rect.height() / 2f).toDouble() * (downwardOffsetFactorFor(key) ?: model.maxOffsetFactor)
            val capXRight = (rect.width() / 2f).toDouble() * (rightwardOffsetFactorFor(key) ?: model.maxOffsetFactor)
            val (cappedDx, cappedDy) = model.cappedMeanOffset(key.id, capXLeft, capYUp, capYDown, capXRight)
            val cx = rect.centerX() + cappedDx.toFloat()
            val cy = rect.centerY() + cappedDy.toFloat()
            // D-656: the ellipse draws the variance the likelihood actually scores with - floor and
            // ceiling applied ([OffsetModel.effectiveVariances]) - not the raw m2 state, which an
            // absorbing neighbour could inflate far beyond anything resolve ever uses.
            val (varX, varY) = model.effectiveVariances(key.id, rect.width() / 2f, rect.height() / 2f)
            val rx = maxOf(kotlin.math.sqrt(varX).toFloat(), minRadius)
            val ry = maxOf(kotlin.math.sqrt(varY).toFloat(), minRadius)
            val oval = scratchRect
            oval.set(cx - rx, cy - ry, cx + rx, cy + ry)
            canvas.drawOval(oval, touchModelFillPaint)
            canvas.drawOval(oval, touchModelStrokePaint)
            canvas.drawCircle(cx, cy, dp2_5Px, touchModelDotPaint)
            // D-649: the seed marker - a hollow ring at the seed strike point (centre + the seed's own
            // mean), drawn only where a seed is actually installed (a pattern was calibrated; an
            // UNKNOWN pattern has no prior to compare against). While the learned centre sits beyond
            // the spring gate away from the seed, a tension line connects the dot to the ring - the
            // Feder drawn literally - so the device round can watch a frayed zone's dot travel back
            // onto its ring as the return spring heals it.
            val seed = model.seedFor(key.id)
            if (seed != null) {
                val sx = rect.centerX() + seed.meanDx.toFloat()
                val sy = rect.centerY() + seed.meanDy.toFloat()
                val tensionX = (cappedDx - seed.meanDx) / (rect.width() / 2f).toDouble()
                val tensionY = (cappedDy - seed.meanDy) / (rect.height() / 2f).toDouble()
                val tension = kotlin.math.sqrt(tensionX * tensionX + tensionY * tensionY)
                if (tension > OffsetModel.CENTER_GATE_FRACTION) {
                    canvas.drawLine(cx, cy, sx, sy, touchModelSeedPaint)
                }
                canvas.drawCircle(sx, sy, dp(4f), touchModelSeedPaint)
            }
        }
    }
    
    /**
     * D-44: draws the horizontal long-press popup (when active) on top of the keys - the alternatives in a
     * single row above the key, left to right, with the selected cell highlighted.
     */
    private fun drawLongPressPopup(canvas: Canvas) {
        if (popupKey == null || popupAlternatives.isEmpty()) {
            return
        }
        var left = popupRowLeft
        popupAlternatives.forEachIndexed { index, text ->
            val cellWidth = popupCellWidths[index]
            drawPopupCell(canvas, left, popupRowTop, cellWidth, popupDisplayTextFor(text), index == popupSelectedIndex)
            left += cellWidth
        }
    }
    
    /**
     * D-401: the cursor-control gesture's own crosshair, drawn under wherever the finger currently is (or,
     * mid-lift-grace, animating back toward the space key's own centre) - on top of the dimmed keys below,
     * outside the clip [onDraw] applies to ordinary key drawing, matching [drawLongPressPopup]'s own
     * deliberate overflow allowance.
     */
    private fun drawCursorControlOverlay(canvas: Canvas) {
        if (!cursorControlActive) {
            return
        }
        val paint = if (cursorControlStage == CursorControlGesture.Stage.SELECTION) {
            cursorControlSelectionPaint
        } else {
            cursorControlCursorPaint
        }
        val armLength = dp(20f)
        val cx = cursorControlCrosshairX
        val cy = cursorControlCrosshairY
        canvas.drawLine(cx - armLength, cy, cx + armLength, cy, paint)
        canvas.drawLine(cx, cy - armLength, cx, cy + armLength, paint)
        canvas.drawCircle(cx, cy, dp(14f), paint)
    }
    
    /**
     * D-168: applies the same Shift/Caps-Lock case rule [labelFor] already applies to the main key label -
     * but only to a genuine word-forming letter alternative, using the identical
     * [AlternativeScript.extendsWord] predicate [commitLongPressSymbol][de.froehlichmedia.adaptkey.AdaptKeyService.commitLongPressSymbol]
     * already consults to decide whether picking this alternative extends the composing word (a Greek
     * accented vowel while actually in Greek mode: yes; a Greek letter borrowed as a math symbol, or any
     * other punctuation/currency/corner-hint glyph: no). A §53 [KeyCode.TEXT] key's alternatives
     * (`cos`/`tan`/`log`/`rad`) always commit as symbols regardless of script - excluded here the same way
     * [de.froehlichmedia.adaptkey.AdaptKeyService.commitLongPressSymbol] excludes them, since
     * [AlternativeScript.extendsWord] alone would otherwise wrongly accept them (they are ordinary Latin
     * letters). Cell width stays based on the untransformed text (computed once in [openPopup]) - a
     * negligible, purely cosmetic width difference for a single letter, not worth reflowing the row for.
     */
    private fun popupDisplayTextFor(text: String): String {
        if (!(shifted || capsLock) || popupKey?.code == KeyCode.TEXT || !AlternativeScript.extendsWord(text, layoutKind == LayoutKind.GREEK)) {
            return text
        }
        return uppercaseSingleGlyph(text, textPaint)
    }
    
    /**
     * D-284: the same [popupDisplayTextFor] case rule, applied to a key's static corner hint glyph (L-05)
     * instead of a long-press popup entry - a genuine letter hint (`ä`/`ö`/`ü`/`ß`, or any per-language
     * equivalent, D-281) shows uppercase while Shift/Caps Lock is armed, matching [labelFor]'s own treatment
     * of the key's main label, rather than only the popup that already did this (D-168). Gated on
     * [AlternativeScript.extendsWord] - not a bare [Char.isLetter] check - for the identical reason D-168
     * excludes a Greek letter borrowed as a math symbol (`p`'s own `π` hint, and - since D-285 on the
     * hint, D-605 on the corner - `f`'s `ƒ` function-symbol glyph, today its left corner): those are
     * different symbols, not an upper-case form of the same one, so
     * they must never be shown uppercased here. Restricted to the letters surface's own char keys, mirroring
     * [labelFor]'s identical guard for the identical reason (a symbol/calculator-page key's hint must never
     * gain a case it has no business having).
     *
     * D-509: applied per corner - the drawing loop invokes it separately for the right corner and the left
     * one ([Key.leftHint]), so a dual-corner key's two glyphs get the identical case treatment independently.
     */
    private fun cornerHintDisplayTextFor(key: Key, hint: String): String {
        if (!(shifted || capsLock) || key.code != KeyCode.CHAR || surface != InputSurface.LETTERS || !AlternativeScript.extendsWord(hint, layoutKind == LayoutKind.GREEK)) {
            return hint
        }
        return uppercaseSingleGlyph(hint, hintPaint)
    }
    
    /**
     * D-285: [String.uppercase]'s standard, locale-independent mapping for `ß` is the two-character `"SS"` -
     * nonsensical for a single-glyph corner hint or popup cell, which is built around exactly one character
     * per entry (D-144's own per-cell sizing notwithstanding). The single-character capital `ẞ` (U+1E9E) is
     * the actual answer the user asked for, but no standard Char/String case-mapping function produces it
     * (ß has no simple 1:1 uppercase mapping in the Unicode casing tables, only the locale-aware "SS" full
     * mapping) - substituted explicitly here instead, and only when [paint]'s own typeface can actually
     * render it ([Paint.hasGlyph]); otherwise `ß` is left exactly as typed rather than showing `"SS"`.
     * 
     * @param text the already-lower-case glyph to uppercase for display
     * @param paint the paint that will actually draw [text], whose typeface [Paint.hasGlyph] is checked
     * @return [text] uppercased, `ẞ` for a renderable `ß`, or [text] unchanged for a non-renderable `ß`
     */
    private fun uppercaseSingleGlyph(text: String, paint: Paint): String {
        if (text == SHARP_S) {
            return if (paint.hasGlyph(CAPITAL_SHARP_S)) CAPITAL_SHARP_S else text
        }
        return upperGlyphs.getOrPut(text) { text.uppercase() }
    }
    
    // Per-frame label/hint case mapping is cached so drawing a shifted keyboard allocates nothing.
    private val upperLabels = SparseArray<String>()
    private val upperGlyphs = HashMap<String, String>()
    
    // Draw-time constants and scratch objects (no allocations in onDraw).
    private val scratchRect = RectF()
    private val dp6Px = dp(6f)
    private val dp8Px = dp(8f)
    private val dp14Px = dp(14f)
    private val dp2_5Px = dp(2.5f)
    
    private fun drawPopupCell(canvas: Canvas, left: Float, top: Float, cellWidth: Float, text: String, selected: Boolean) {
        val cell = popupCellRect
        cell.set(left, top, left + cellWidth, top + popupCellHeightPx)
        canvas.drawRoundRect(cell, keyRadiusPx, keyRadiusPx, popupBackgroundPaint)
        if (selected) {
            canvas.drawRoundRect(cell, keyRadiusPx, keyRadiusPx, popupSelectedPaint)
        }
        canvas.drawRoundRect(cell, keyRadiusPx, keyRadiusPx, popupBorderPaint)
        val baseline = cell.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(text, cell.centerX(), baseline, textPaint)
    }
    
    /**
     * D-144: the cell width for a popup entry - its own measured text plus [popupCellPaddingPx] on each
     * side, floored at [popupCellMinWidthPx] so a single short glyph (e.g. `!`) still gets a comfortably
     * tappable cell rather than shrinking to its tight text bounds.
     */
    private fun popupCellWidthFor(text: String): Float {
        return maxOf(popupCellMinWidthPx, textPaint.measureText(text) + 2f * popupCellPaddingPx)
    }
    
    override fun onTouchEvent(event: MotionEvent): Boolean {
        // D-537: the delivery diagnostic - every non-MOVE action logged at entry, so the in-app log
        // shows exactly WHICH events this view receives. The reported broken state looked precisely
        // like lost UPs: rawTaps (DOWN processed) with zero handleKey lines and no other exit line.
        // With these lines, the next repro names the delivery pattern definitively: "UP missing",
        // "CANCEL delivered", or "UP delivered" (which would point the search back into this file).
        // MOVE stays unlogged - it is the bulk volume and never commits anything on its own.
        if (DiagnosticLog.active) when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> logTouch(
                "touchEvent: action=DOWN pointers=${event.pointerCount} pointerId=${event.getPointerId(event.actionIndex)}"
            )
            MotionEvent.ACTION_UP -> logTouch(
                "touchEvent: action=UP pointers=${event.pointerCount} pointerId=${event.getPointerId(event.actionIndex)}"
            )
            MotionEvent.ACTION_CANCEL -> logTouch(
                "touchEvent: action=CANCEL pointers=${event.pointerCount} pointerId=${event.getPointerId(event.actionIndex)}"
            )
            MotionEvent.ACTION_POINTER_DOWN -> logTouch(
                "touchEvent: action=POINTER_DOWN pointers=${event.pointerCount} pointerId=${event.getPointerId(event.actionIndex)}"
            )
            MotionEvent.ACTION_POINTER_UP -> logTouch(
                "touchEvent: action=POINTER_UP pointers=${event.pointerCount} pointerId=${event.getPointerId(event.actionIndex)}"
            )
        }
        // D-538: the delivery fix for the delayed-pairing pattern the D-537 logs exposed - UPs arriving
        // only together with the NEXT gesture's DOWN (space taps becoming cursor-control holds, taps
        // landing one-behind). Requesting unbuffered dispatch for the stream is the sanctioned knob:
        // events are delivered as soon as they arrive instead of being batched - exactly right for a
        // self-drawing keyboard whose handling is strictly per-event anyway.
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            requestUnbufferedDispatch(event)
        }
        // D-537: the stranded-press recovery must run BEFORE any routing decision - an orphaned SPACE
        // press (its UP lost) otherwise survives into the D-401 cursor-control arm and the machine then
        // eats the next taps. Recovered here - at the next tap, typically ~250 ms in, well before the
        // ~400-500 ms arm - the space commits as a tap and its long-press arm dies with the press.
        // In cursor mode the recovery is a no-op (armCursorControl clears pressedKey), so the
        // machine's own re-touch DOWN handling is untouched.
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            recoverStrandedPressIfAny()
        }
        // D-401: once armed, every motion event for this gesture is its own self-contained state machine,
        // routed here instead of the ordinary key-press handling below - see handleCursorControlTouch()'s
        // own KDoc for why this is a separate function rather than more conditionals threaded through it.
        if (cursorControlActive) {
            return handleCursorControlTouch(event)
        }
        when (event.actionMasked) {
            // T-01: the initial contact point is the authoritative tap coordinate.
            // D-528: the body lives in beginPress() so a rescued second pointer's press (the D-495
            // overlap, now parked instead of killed) runs the exact same steps.
            // D-537: a stale press at a fresh DOWN means its UP was lost - never delivered, or delivered
            // as a silent CANCEL (the reported broken build's log showed rawTaps with no handleKey at
            // all and no other exit line). Recover what that press earned instead of silently
            // overwriting it: the previous letter still types (one tap behind), a stuck backspace's
            // repeat terminates HERE at the latest, and a fingerless popup dies. Then the new press
            // begins normally.
            MotionEvent.ACTION_DOWN -> {
                recoverStrandedPressIfAny()
                beginPress(
                    event.getPointerId(event.actionIndex),
                    event.x,
                    event.y,
                    event.size
                )
                // D-540: THE fix for the broken-build round (§549-§552) - §546's beginPress extraction
                // dropped the explicit `return true` the inline DOWN body always ended with, so this
                // branch fell through to onTouchEvent's tail `super.onTouchEvent(event)`, which is
                // FALSE for a non-clickable view. Returning false on DOWN declines the gesture: the
                // framework never delivered MOVE or UP to this view again (the reported rawTap-only
                // logs, `motion=false` everywhere, stranded presses, the Dauer-Backspace wipe), while
                // the next physical touch arrived as a fresh DOWN (pointers=1) - and UPs only ever
                // surfaced while the cursor-control machine owned the stream, because ITS handling
                // returns true. One line, restoring 1.3.6's exact return behaviour.
                return true
            }
            
            MotionEvent.ACTION_MOVE -> {
                // D-528: with two live presses (a parked one plus the active one) this event carries
                // both pointers' coordinates - the active sequence's own pointer is read explicitly,
                // never pointer 0 blindly (which belonged to the parked finger). Without a live
                // sequence the legacy behaviour is kept unchanged.
                val activeIndex = if (touchTracker.hasSequence) event.findPointerIndex(touchTracker.trackedPointerId) else -1
                val x = if (activeIndex >= 0) event.getX(activeIndex) else event.x
                val y = if (activeIndex >= 0) event.getY(activeIndex) else event.y
                // D-44: while the alternatives popup is open the finger slides left/right to pick a cell.
                // D-198: only once the finger has actually moved beyond the system touch slop since the
                // original ACTION_DOWN - previously every ACTION_MOVE re-derived the selection from the raw
                // pointer x regardless of magnitude, so an essentially stationary hold (real touch input
                // still delivers incidental sub-slop jitter) could silently drift the selection away from
                // preSelectedIndexFor's own promise ("a straight release types the key's own value"),
                // especially for a popup row wide enough to have been clamped off-centre from the pressed
                // key (e.g. the email period key's 4-entry TLD list sitting near the keyboard's right edge -
                // reported as ".net" ending up selected over the intended ".de"). Mirrors movedBeyondSlop's
                // own downX/downY-relative threshold, already established for the identical D-108 long-press
                // smear tolerance just below.
                if (popupKey != null) {
                    if (movedBeyondSlop(x, y)) {
                        updatePopupSelection(x)
                    }
                    return true
                }
                // D-495: the continuity gate's raw input - one MOVE beyond the slop marks this sequence
                // as genuinely moving, which alone lets a later release classify as a swipe at all.
                // Popup sequences return above (they commit on release, never swipe), so they need no
                // note here.
                if (movedBeyondSlop(x, y)) {
                    touchTracker.onMoveBeyondSlop()
                }
                // D-516/G-09: feed the live stroke. A claimed glide owns the stream from here on -
                // it un-taps the origin key (T-03: the stroke's ACTION_DOWN tap sample is unrecorded,
                // a glide is never training data per the plan's §3) and hands the session to the
                // listener; an unclaimed stroke keeps behaving exactly like an ordinary press.
                if (glideController.hasStroke) {
                    val decision = glideController.move(x, y, SystemClock.uptimeMillis())
                    if (decision == GlideGestureController.Decision.CLAIMED) {
                        cancelPendingLongPress()
                        // D-534: the claim line - with the stroke's facts at claim time, so a
                        // repro shows exactly how far the stroke had travelled when it claimed
                        // (or that it claimed on a barely-qualifying smear).
                        logGlide("claimed: ${glideController.strokeSummary()}")
                        // T-03: the ACTION_DOWN tap this stroke began as was recorded into the offset
                        // model - a claimed glide is not a tap and must never train it (plan §3).
                        // unrecord() is the exact algebraic inverse and needs the original record()
                        // arguments, all of which this view still holds; it no-ops on the
                        // NOT_RECORDED sentinel (ambiguous taps, D-474-off).
                        pressedKey?.let { key ->
                            val rect = pressedKeyRect
                            if (rect != null && pendingRecordWeight != OffsetModel.NOT_RECORDED_WEIGHT) {
                                offsetModel?.unrecord(
                                    key.id,
                                    rect.centerX(),
                                    rect.centerY(),
                                    downX,
                                    downY,
                                    pendingRecordWeight,
                                    pendingRecordSize
                                )
                            }
                        }
                        pendingRecordWeight = OffsetModel.NOT_RECORDED_WEIGHT
                        pressedKey = null
                        pressedKeyRect = null
                        onGlideListener?.onGlideStrokeStarted()
                    }
                    if (glideController.claimed) {
                        glideTrail.add(GlideTrailPoint(x, y, SystemClock.uptimeMillis()))
                        if (decision == GlideGestureController.Decision.UPDATE) {
                            onGlideListener?.onGlideUpdate(glideController.points.toList())
                        }
                        invalidate()
                    }
                }
                // Movement does not change the resolved key (T-01). D-108: a small smear that has not
                // actually left the pressed key's own bounds must not cancel a pending long-press - only
                // leaving the key does. D-380: leaving the key is not enough by itself either - only a
                // smear that has already travelled far enough to plausibly become a real swipe (the same
                // distance resolveSwipe() will eventually require at release) cancels the long-press; a
                // small smear off the key's own edge (e.g. into the inter-key/inter-row gap) that never
                // comes close to a genuine swipe distance must still let the popup open - there is nothing
                // more sensible to do with it than treat it as a held key regardless. Backspace repeat
                // still reacts to the tighter system touch-slop (a swipe on backspace is a deliberate G-02
                // word-delete gesture, not a hold, and should still be recognised promptly) - but only
                // before the first repeat tick has fired (D-340): once the hold is genuinely active,
                // sliding the finger off the key must not abort the repeat; it continues until the finger
                // is lifted (ACTION_UP/ACTION_CANCEL). D-631 (§2.3) refines exactly that case: a movement
                // that leaves the key AND already clears the swipe's own required distance is a genuine
                // directed stroke - a G-02 word-delete attempt, not a hold - and ends the repeat, while
                // every sub-distance slide-off keeps deleting until the lift.
                if (pressedKey != null) {
                    val heldKey = pressedKey!!
                    // D-632: on the letters surface's period/comma keys a swipe that has cleared the
                    // per-key distance IS the popup request - it opens right here, mid-stroke, instead of
                    // waiting for the long-press timeout: the pending long-press arm dies, the popup
                    // opens through the exact long-press path, and the ongoing touch continues as the
                    // popup's own selection drag (the MOVE branch at the top of this action picks it up);
                    // the release commits the reached cell. A downward stroke is no popup request - G-03's
                    // dismissal owns it (KeyGesture resolves DOWN to DISMISS_KEYBOARD and the release
                    // dispatch forwards it to the service as before), so only left/right/up open here.
                    if (KeyGesture.isAltPopupSwipeKey(heldKey.code, heldKey.char, surface, urlMode, emailMode)) {
                        val altDirection = swipeDirectionIfFarEnough(heldKey, x - downX, y - downY)
                        if (altDirection != null && altDirection != SwipeDirection.DOWN) {
                            cancelPendingLongPress()
                            openAltSwipePopup(heldKey)
                            return true
                        }
                    }
                    // D-508: the D-380 smear protection deliberately does not apply to the space bar -
                    // its purpose (a smeared hold still opens a letter key's popup) has no meaning on a
                    // key with no long-press popup, whose width lets a real gesture travel its whole
                    // qualifying distance inside the key. Space's only pending long-press is the D-401
                    // cursor-control arm, so there motion alone cancels it: the finger leaving the key
                    // OR movement beyond the system touch slop - the same rule the backspace repeat
                    // already uses, making "a moving finger is no hold intent" uniform. A deliberate
                    // cursor gesture is unaffected: hold still to the haptic, then drag (sub-slop
                    // wobble during the hold keeps arming).
                    // D-632 (corrected on device feedback 2026-12-08, superseding the plan §2.3
                    // recommendation): the period/comma keys keep the exact D-380 smear-hold protection
                    // of every letter key. With the instant-popup feature both triggers open the SAME
                    // popup, so the smear protection no longer fights anything: a slow smear (toward a
                    // neighbour key or wherever) keeps the long-press arm alive and the popup opens at
                    // the long-press timeout counted from ACTION_DOWN, mid-smear - the user's explicit
                    // request ("der Longpress sollte auch in so einer Situation ab dem Tab Down zählen"),
                    // where the space-like motion rule had killed the arm on the first sub-distance move
                    // and delayed the popup until the stroke cleared the 44 dp distance (very late or
                    // never for a short slow smear). A stroke that clears the per-key distance has
                    // opened the popup instantly above and cancelled the arm itself, so this gate's
                    // distance check never even sees those; for these keys it only ever fires on a
                    // downward stroke that leaves the key and clears the dismissal's own field distance
                    // (G-03's escape hatch stays prompt).
                    val cancelLongPress = if (heldKey.code == KeyCode.SPACE) {
                        movedOutsideKey(x, y) || movedBeyondSlop(x, y)
                    } else if (glideEligible(heldKey)) {
                        // D-516/G-09 conflict matrix (plan §4.1, D-380 row): while glide is on, a
                        // letter key's smear protection applies only within the key - a smear that
                        // leaves it already cancels the long-press arm (the glide user opted against
                        // popups on a smeared hold). Glide off, and every non-letter key, keep the
                        // exact D-380 rule below.
                        movedOutsideKey(x, y)
                    } else {
                        movedOutsideKey(x, y) &&
                            swipeDirectionIfFarEnough(heldKey, x - downX, y - downY) != null
                    }
                    if (cancelLongPress) {
                        cancelPendingLongPress()
                    }
                }
                if (pressedKey != null && movedBeyondSlop(x, y)) {
                    val heldKey = pressedKey!!
                    if (!backspaceRepeated) {
                        // D-340 (unchanged): only before the first repeat tick fires can a finger
                        // movement still cancel the hold - preserving G-02's prompt recognition for a
                        // genuine swipe that happens before the 400 ms INITIAL_DELAY_MS.
                        cancelBackspaceRepeat()
                    } else if (heldKey.code == KeyCode.DELETE &&
                        movedOutsideKey(x, y) &&
                        swipeDirectionIfFarEnough(heldKey, x - downX, y - downY) != null
                    ) {
                        // D-631 (§2.3): once the hold is repeating, only a genuinely directed stroke -
                        // outside the key AND already clearing the swipe's own required distance, the
                        // exact bar the D-380 long-press gate established - ends the repeat and frees
                        // the release to classify as the word delete (the release gate no longer blocks
                        // on the repeat, and backspaceHoldFired keeps the tap fallback quiet). A
                        // sub-distance slide-off keeps deleting until the finger lifts (D-340's own
                        // request), a still finger keeps accelerating (D-07) - all three coexist.
                        cancelBackspaceRepeat()
                    }
                }
                return true
            }
            
            // D-495: a second pointer landing while the key-touch is live (overlapping taps - routine in
            // fast rolling/two-thumb typing) kills the sequence outright. Previously this action fell
            // through unnoticed and the stream's remembered state survived until the LAST pointer's
            // ACTION_UP, whose coordinates belonged to the *other* finger - so release-minus-down became
            // the distance between two separate taps and classified as a swipe (the reported "a then
            // quick SPACE flips to the numbers page", and the vertical twin "fast top-row/bottom-row
            // typing dismisses the keyboard"). Nothing about a dead sequence may commit: neither tap,
            // swipe, nor an open popup's selection.
            // D-528: the kill now only applies to the states that genuinely need single-pointer
            // exclusivity (OverlapRescuePolicy); a still-clean tap is parked intact instead and commits
            // as a plain tap at its own finger's lift, while the incoming pointer begins a normal
            // press. The swipe mis-composition stays impossible because parked presses never swipe and
            // every refusal keeps the full kill. Each outcome is logged (D-243 style) instead of
            // staying silent.
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (touchTracker.hasSequence) {
                    val refusal = OverlapRescuePolicy.refusalFor(
                        activePressExists = pressedKey != null,
                        parkedAlreadyExists = parkedPress != null,
                        longPressFired = longPressFired,
                        popupOpen = popupKey != null,
                        activePressIsDelete = pressedKey?.code == KeyCode.DELETE,
                        glideStrokeClaimed = glideController.claimed
                    )
                    if (refusal == null) {
                        parkActivePress()
                        logTouch("tapParked: key=${parkedPress?.key?.id}")
                        beginPress(
                            event.getPointerId(event.actionIndex),
                            event.getX(event.actionIndex),
                            event.getY(event.actionIndex),
                            event.getSize(event.actionIndex)
                        )
                    } else {
                        logTouch(
                            "dropTap: reason=second_pointer_down refused=$refusal key=${pressedKey?.id} " +
                                "heldMs=${SystemClock.uptimeMillis() - pressDownAtMs}"
                        )
                        cancelActiveTouchSequence()
                    }
                }
                return true
            }
            
            // D-495: multi-touch streams only - a single-pointer stream never delivers this action. The
            // sequence is already dead (cancelled at ACTION_POINTER_DOWN); this case exists so mid-stream
            // events stop falling through to super unhandled.
            // D-528: except a rescued press's own lift mid-stream - that one commits as the plain tap
            // it was parked as, without touching the active press still in flight.
            MotionEvent.ACTION_POINTER_UP -> {
                if (parkedPress?.pointerId == event.getPointerId(event.actionIndex)) {
                    commitParkedPress()
                    return true
                }
                // D-535: the ACTIVE press's own finger lifting first (the parked companion still down)
                // used to fall through both this branch and the parked-commit one above - §546 handled
                // only the parked finger's lift and the last finger's ACTION_UP. The active press was
                // stranded: its key stayed pressed (no release ever cleared it), a held backspace's
                // accelerating repeat kept firing with NO finger on the key - the reported whole-list
                // Dauer-Backspace wipe (real data loss) - and a held long-press's popup stayed open
                // fingerless. The release now runs the same teardown ACTION_UP's top runs, plus the
                // clean-tap commit the press earned (D-528's own "both letters type" promise). Never a
                // swipe: classifying a swipe inside an overlapped stream is exactly the D-495 hazard,
                // so observed motion drops the action with a log instead.
                if (touchTracker.hasSequence && touchTracker.trackedPointerId == event.getPointerId(event.actionIndex)) {
                    cancelPendingLongPress()
                    cancelBackspaceRepeat()
                    dismissPopup()
                    // The same glide teardown cancelActiveTouchSequence runs - an unclaimed stroke may
                    // still be live (a claimed one refused the park, D-528's exclusivity list, so it
                    // cannot coexist with a parked press).
                    if (glideController.hasStroke) {
                        val wasClaimed = glideController.claimed
                        val summary = glideController.strokeSummary()
                        glideController.end()
                        if (wasClaimed) {
                            logGlide("cancelled: reason=pointer_up_over_stream $summary")
                            onGlideListener?.onGlideCancelled()
                        } else {
                            logGlide("aborted: reason=pointer_up_over_stream claimed=false $summary")
                        }
                    }
                    val key = pressedKey
                    pressedKey = null
                    pressedKeyRect = null
                    invalidate()
                    if (key != null && !longPressFired && !backspaceRepeated && !touchTracker.motionWasObserved) {
                        // The clean overlapped tap commits - flash first, then the key posted (the
                        // D-219 frame-order pattern, mirroring the ACTION_UP tap path exactly).
                        flash(key)
                        val tapX = downX
                        val tapY = downY
                        val ambiguity = pendingAmbiguity
                        val weight = pendingRecordWeight
                        forgetCorrectedMistap(key)
                        longPressHandler.post { onKeyListener?.onKey(key, tapX, tapY, ambiguity, weight) }
                    } else if (key != null) {
                        logTouch(
                            "dropTap: reason=pointer_up_over_stream key=${key.id} " +
                                "heldMs=${SystemClock.uptimeMillis() - pressDownAtMs} " +
                                "longPress=$longPressFired repeat=$backspaceRepeated motion=${touchTracker.motionWasObserved}"
                        )
                    }
                }
                return true
            }
            
            MotionEvent.ACTION_UP -> {
                // D-631 diagnosis: captured BEFORE cancelBackspaceRepeat() below resets the flag - at
                // the release decision further down it would always read false (the reset runs at the
                // top of this action), and showing the release-time value is exactly what the field
                // log has to reveal. Pure capture: nothing below reads it for a decision.
                val repeatFiredBeforeRelease = backspaceRepeated
                cancelPendingLongPress()
                cancelBackspaceRepeat()
                // D-528: the last pointer lifting may be a parked press's own finger (its companion was
                // already released, which ended the tracker). Commit the plain tap it was parked as -
                // everything it needs was frozen at park time.
                if (parkedPress?.pointerId == event.getPointerId(event.actionIndex)) {
                    touchTracker.end()
                    commitParkedPress()
                    return true
                }
                // D-495: only the tracked pointer's own release, from a sequence that never went
                // multi-touch, may act on the stream's state at all. Both flags are read before the
                // stream ends - end() clears them. (A multi-touch stream had its sequence cancelled at
                // ACTION_POINTER_DOWN already; this guard additionally keeps any foreign pointer from
                // acting on whatever pressed state it might still find.)
                val ownsRelease = touchTracker.ownsRelease(event.getPointerId(event.actionIndex))
                val continuousMotion = touchTracker.motionWasObserved
                touchTracker.end()
                // D-516/G-09: a claimed glide stroke owns this release entirely - commit through the
                // listener; never a tap, never a swipe, never a popup (plan §4.1.3). An unclaimed
                // stroke falls through to the ordinary resolution below, where the D-19/G-03 gates
                // apply. D-534: both outcomes logged - the unclaimed release is THE diagnostic for
                // "I glided but it typed/behaved like a tap": its summary shows which claim gate
                // (path width, distinct keys, duration) the stroke failed.
                if (glideController.hasStroke) {
                    val wasClaimed = glideController.claimed
                    val points = glideController.points.toList()
                    val sequence = if (wasClaimed) glideController.inferredLetterSequence() else ""
                    val summary = glideController.strokeSummary()
                    glideController.end()
                    if (wasClaimed && ownsRelease) {
                        logGlide("release: $summary sequence=$sequence")
                        onGlideListener?.onGlideReleased(points, sequence)
                        return true
                    }
                    if (wasClaimed) {
                        logGlide("dropGlide: reason=foreign_release $summary")
                    } else {
                        logGlide("notClaimed: $summary -> tap/swipe resolution " +
                            "glideOn=${glideTypingEnabled} fieldAllowed=${glideFieldAllowed}")
                    }
                }
                // D-01: releasing over the alternatives popup commits the highlighted alternative.
                if (popupKey != null && ownsRelease) {
                    commitPopupSelection()
                    pressedKey = null
                    invalidate()
                    return true
                }
                val key = pressedKey
                pressedKey = null
                pressedKeyRect = null
                invalidate()
                if (key != null && !ownsRelease) {
                    // D-528: a live press whose sequence died anyway - exactly the silent loss the
                    // community repro could never show. Defensive: the rescue paths above should have
                    // parked or killed it visibly already.
                    logTouch("dropTap: reason=dead_release key=${key.id} heldMs=${SystemClock.uptimeMillis() - pressDownAtMs}")
                }
                // D-07: once a backspace hold has repeated, the release must not also fire a tap delete -
                // the tap fallback below is guarded by backspaceHoldFired, which (unlike the dead
                // backspaceRepeated read this gate used to carry) survives cancelBackspaceRepeat()'s
                // reset at the top of this action (D-631). Swipe ELIGIBILITY no longer depends on the
                // repeat at all: a held backspace whose finger genuinely moved (the continuity gate
                // below) classifies exactly like any other release, and a stationary hold release falls
                // through the tap fallback's suppression - nothing, exactly what a hold should do.
                // D-495: a dead or foreign release acts on nothing (`ownsRelease`); and even an owned
                // release only classifies as a swipe when its own sequence was observed moving beyond
                // the slop (the continuity gate) - a stationary release is a tap, exactly the outcome
                // resolveSwipe's below-threshold case always had.
                // D-631 diagnosis: the release displacement hoisted once - the same values
                // resolveSwipe() consumes below, so the log lines report exactly the numbers the
                // decision saw.
                val swipeDx = event.x - downX
                val swipeDy = event.y - downY
                if (key != null && ownsRelease && !longPressFired) {
                    // §4 / D-20: a swipe is offered to the listener only once it clears the per-gesture
                    // threshold (small for the space-bar language swipe, large for the field gestures); if
                    // consumed it suppresses the tap, otherwise the resolved key is emitted as usual (T-01).
                    val consumed = if (continuousMotion) {
                        resolveSwipe(key, swipeDx, swipeDy)
                    } else {
                        false
                    }
                    if (consumed) {
                        // D-631 diagnosis: the swipe was recognised and consumed - the gate/threshold
                        // facts themselves rode the swipeGate line out of swipeDirectionIfFarEnough.
                        logTouch("releaseSwipe: key=${key.id} dx=${swipeDx.toInt()} dy=${swipeDy.toInt()}")
                    } else if (!backspaceHoldFired) {
                        // D-631 diagnosis: a swipe-attempt release that fell back to a tap (motion was
                        // observed but a gate or the threshold said no) - exactly the shapes the G-02
                        // round has to see in the field log. A plain no-motion tap stays silent (the
                        // established log style).
                        if (continuousMotion) {
                            logTouch(
                                "releaseTap: key=${key.id} dx=${swipeDx.toInt()} dy=${swipeDy.toInt()} " +
                                    "motion=$continuousMotion repeat=$repeatFiredBeforeRelease"
                            )
                        }
                        // D-04: briefly flash the key so even a fast tap is visibly acknowledged.
                        flash(key)
                        // D-219: the actual key processing is posted rather than called inline, so it can
                        // never delay the flash's own paint - flash()'s invalidate() above schedules a
                        // traversal behind a sync barrier that Android guarantees runs before any regular
                        // Handler message posted afterwards (including this one), so the flashed frame is
                        // always drawn first regardless of how long handleKey() takes downstream. Everything
                        // the listener needs is captured into locals now, before posting - downX/downY/
                        // pendingAmbiguity/pendingRecordWeight are view fields the very next ACTION_DOWN
                        // could already have overwritten by the time this runs.
                        val tapX = downX
                        val tapY = downY
                        val ambiguity = pendingAmbiguity
                        val weight = pendingRecordWeight
                        forgetCorrectedMistap(key)
                        longPressHandler.post { onKeyListener?.onKey(key, tapX, tapY, ambiguity, weight) }
                    } else {
                        // D-07 restored (D-631): a release whose press repeated acts on nothing beyond the
                        // ticks' own deletions - the exact suppression the gate's dead backspaceRepeated
                        // read used to provide before the D-414-followup reset made it vacuous (v1.0.93).
                        // Covers both a stationary hold and a sub-threshold slide; the field log shows
                        // the release was seen and swallowed instead of silently re-tapping.
                        logTouch(
                            "holdRelease: key=${key.id} dx=${swipeDx.toInt()} dy=${swipeDy.toInt()} " +
                                "motion=$continuousMotion repeat=$repeatFiredBeforeRelease"
                        )
                    }
                } else if (key != null) {
                    // D-631 diagnosis: a press release the gate itself refused (a foreign release, or a
                    // fired long-press arm). repeat= shows the PRE-cancel capture from the top of this
                    // action: the release decision's own backspaceRepeated read is always false, because
                    // cancelBackspaceRepeat() above already reset it - the field log makes that visible
                    // instead of hiding it.
                    logTouch(
                        "dropSwipe: reason=release_gate key=${key.id} dx=${swipeDx.toInt()} dy=${swipeDy.toInt()} " +
                            "owns=$ownsRelease longPress=$longPressFired repeat=$repeatFiredBeforeRelease " +
                            "motion=$continuousMotion"
                    )
                }
                return true
            }
            
            MotionEvent.ACTION_CANCEL -> {
                cancelActiveTouchSequence()
                return true
            }
        }
        return super.onTouchEvent(event)
    }
    
    /**
     * D-702: feeds the tap that is just being committed to [mistapTracker] and takes an earlier tap out of the touch
     * model when this one corrects it. Must run before the next press overwrites the pending tap data.
     *
     * @param key the key being committed
     */
    private fun forgetCorrectedMistap(key: Key) {
        if (key.code == KeyCode.DELETE) {
            mistapTracker.onBackspaceTap()
            return
        }
        val rect = keyRects.firstOrNull { it.first.id == key.id }?.second
        if (key.code != KeyCode.CHAR || rect == null) {
            return
        }
        val tap = MistapCorrectionTracker.Tap(key.id, rect.centerX(), rect.centerY(), downX, downY, pendingRecordWeight, pendingRecordSize)
        val mistap = mistapTracker.onCharTap(tap, pressDownAtMs, ::areNeighbours) ?: return
        offsetModel?.unrecord(mistap.id, mistap.centerX, mistap.centerY, mistap.x, mistap.y, mistap.weight, mistap.size)
        logTouch("mistapForgotten: key=${mistap.id} correctedTo=${key.id} weight=${mistap.weight}")
    }
    
    /** Whether the keys with the ids [first] and [second] touch each other, diagonally included. */
    private fun areNeighbours(first: String, second: String): Boolean {
        val a = keyRects.firstOrNull { it.first.id == first }?.second ?: return false
        val b = keyRects.firstOrNull { it.first.id == second }?.second ?: return false
        val tolerance = gapPx * 2f
        return a.left - tolerance <= b.right && b.left <= a.right + tolerance && a.top - tolerance <= b.bottom && b.top <= a.bottom + tolerance
    }
    
    /**
     * D-537: the silent-loss safety net - a press still held in the view's state at a FRESH
     * ACTION_DOWN means its UP was lost (not delivered, or delivered as a silent system CANCEL; the
     * view has no silent clearing path of its own, and the reported broken build's logs matched this
     * shape exactly). The stranded press is recovered instead of being silently overwritten: it
     * commits as a plain tap (the letter still types - one tap behind), the stuck key un-presses, a
     * running backspace repeat terminates here at the latest, and a fingerless popup dies - so the
     * next press always starts from a clean state.
     *
     * D-539: a long-press-fired strand commits too - the popup it opened was fingerless and commits
     * nothing, so the base tap is the best available outcome; only an active backspace repeat still
     * drops (its deletes already happened; committing would double them). The recovery can only ever
     * run in the UP-loss state anyway - in a healthy session the UP always cleared `pressedKey`
     * before any fresh DOWN - which is exactly why this doubles as the D-539 degraded mode's own
     * commit path for the cursor-arm skip.
     *
     * Runs only at ACTION_DOWN (a new gesture can begin there only after the previous pointer left
     * the stream), never on the rescue path - an overlapped second finger goes through
     * ACTION_POINTER_DOWN's park/refusal machinery instead.
     */
    private fun recoverStrandedPressIfAny() {
        val key = pressedKey ?: return
        touchUpLossDetected = true
        val strandedLongPress = longPressFired
        logTouch(
            "touchRecovered: reason=down_with_stuck_press key=${key.id} " +
                "heldMs=${SystemClock.uptimeMillis() - pressDownAtMs} " +
                "longPress=$strandedLongPress repeat=$backspaceRepeated motion=${touchTracker.motionWasObserved}"
        )
        cancelPendingLongPress()
        cancelBackspaceRepeat()
        dismissPopup()
        pressedKey = null
        pressedKeyRect = null
        invalidate()
        // D-537: a stranded press whose hold repeated drops exactly like the ordinary release path's
        // D-07 suppression - its deletes already happened, committing would double them. backspaceHoldFired
        // survives the cancelBackspaceRepeat() above (D-631), so the guard actually sees the hold; the
        // backspaceRepeated read this used to carry was always false by the time it ran.
        if (!backspaceHoldFired) {
            flash(key)
            val tapX = downX
            val tapY = downY
            val ambiguity = pendingAmbiguity
            val weight = pendingRecordWeight
            forgetCorrectedMistap(key)
            longPressHandler.post { onKeyListener?.onKey(key, tapX, tapY, ambiguity, weight) }
        }
    }
    
    private fun cancelActiveTouchSequence() {
        cancelPendingLongPress()
        cancelBackspaceRepeat()
        dismissPopup()
        // D-516/G-09: a claimed glide stroke dies with the sequence (D-495, unchanged - a second
        // finger kills the stroke, plan §4.1.3). The listener discards the preview; an unclaimed
        // stroke just ends silently. D-534: both outcomes visible in the field log now.
        if (glideController.hasStroke) {
            val wasClaimed = glideController.claimed
            val summary = glideController.strokeSummary()
            glideController.end()
            if (wasClaimed) {
                logGlide("cancelled: reason=sequence_cancelled $summary")
                onGlideListener?.onGlideCancelled()
            } else {
                logGlide("aborted: reason=sequence_cancelled claimed=false $summary")
            }
        }
        touchTracker.end()
        // D-528: a cancel or a refused rescue takes any parked press with it - visibly, since a lost
        // parked tap is exactly the loss class this whole change makes observable.
        parkedPress?.let { parked ->
            logTouch("dropTap: reason=sequence_cancelled key=${parked.key.id} heldMs=${SystemClock.uptimeMillis() - parked.downAtMs}")
        }
        parkedPress = null
        // D-537: an active press dying through the silent path (a system CANCEL with nothing parked)
        // is the exact shape the broken build hid - visible now, with the press's own facts.
        pressedKey?.let { key ->
            logTouch(
                "touchCancelled: key=${key.id} heldMs=${SystemClock.uptimeMillis() - pressDownAtMs} " +
                    "longPress=$longPressFired repeat=$backspaceRepeated"
            )
        }
        pressedKey = null
        pressedKeyRect = null
        invalidate()
    }
    
    /**
     * D-528: the whole ordinary ACTION_DOWN press body, extracted so the overlap rescue path (a second
     * pointer landing while a clean tap is still down) can begin the incoming pointer's press through
     * the exact same steps instead of duplicating them. Everything is read from the parameters, never
     * from the event, because an ACTION_POINTER_DOWN's coordinates belong to its own action pointer.
     *
     * @param pointerId the touch stream this press belongs to
     * @param x the initial contact point (T-01: the authoritative tap coordinate)
     * @param y the initial contact point
     * @param contactSize the contact area (T-04), fed to the personal offset model
     */
    private fun beginPress(pointerId: Int, x: Float, y: Float, contactSize: Float) {
        // D-495: the stream is tracked before anything else, so even an unclaimed DOWN (no key
        // resolved below) can never leave the previous stream's identity behind.
        touchTracker.onDown(pointerId)
        pressDownAtMs = SystemClock.uptimeMillis()
        val nowMs = pressDownAtMs
        val stickyLevel = if (stickyBackspaceZone.isOpen(nowMs, backspaceStickyDelayMs)) stickyBackspaceZone.level else null
        val resolved = resolveKey(x, y) ?: return
        val (key, rect) = resolved
        mistapTracker.onPress()
        when {
            resolved.redirectedFrom != null -> stickyBackspaceZone.onRedirectedTap(nowMs)
            key.code == KeyCode.DELETE -> stickyBackspaceZone.onBackspaceTap(nowMs, backspaceStickyDelayMs)
            else -> stickyBackspaceZone.onOtherKey()
        }
        // D-184: this exact key is still showing its previous tap's flash - force one off-frame
        // so the new press reads as a distinct second blink instead of a continuation of the first.
        if (flashKey === key) {
            longPressHandler.removeCallbacks(paintSuppressEndRunnable)
            paintSuppressedKey = key
            longPressHandler.postDelayed(paintSuppressEndRunnable, repressGapMs)
        }
        cancelFlash()
        dismissPopup()
        // D-30: clear the backspace-repeat suppression from any previous hold, so a new touch is
        // never wrongly swallowed (otherwise the keyboard freezes after a held backspace).
        backspaceRepeated = false
        // D-631: the release-suppression twin (D-07) resets with it - every new press starts clean.
        backspaceHoldFired = false
        // D-05 / D-06: optional press feedback (both default off). D-396: SYMBOL/LETTERS (the D-531
        // page chain's keys) are mode switches; every other key is ordinary press feedback.
        playKeyFeedback(
            if (key.code == KeyCode.SYMBOL || key.code == KeyCode.LETTERS) {
                HapticTier.MODE_SWITCH
            } else {
                HapticTier.KEY_PRESS
            }
        )
        pressedKey = key
        pressedKeyRect = rect
        longPressFired = false
        downX = x
        downY = y
        invalidate()
        // T-05: classify the raw contact point into the space/letter ambiguity bands - checked
        // before recording (D-109) so an ambiguous tap never trains the resolved key's model below.
        pendingAmbiguity = ambiguityBands.classify(key.id, x, y, bottomLetterBoxes(), spaceBox(), offsetModel)
        // T-03: feed the confirmed tap back into the personal offset model.
        // contactSize (T-04) lets the model track contact area for typing-pattern detection.
        // D-109: never for an ambiguous tap (T-05) - it might genuinely have meant the *other* key
        // (space vs. a bottom-row letter, or vice versa), so training the resolved key on it risks
        // reinforcing exactly the wrong lesson; this is what drove the reported bottom-row-into-space
        // drift from repeated space mistaps.
        // D-474: nor while the user has switched touch-zone learning off.
        // D-669: nor while the focused field is incognito-effective (the per-field freeze).
        // D-702: nor for a tap the sticky zone took from a neighbour key.
        pendingRecordSize = contactSize
        pendingRecordWeight = if (touchLearningEnabled && touchLearningFieldAllowed && pendingAmbiguity.kind == TapAmbiguity.NONE && resolved.redirectedFrom == null) {
            offsetModel?.record(
                key.id,
                rect.centerX(),
                rect.centerY(),
                x,
                y,
                contactSize,
                rect.width() / 2f,
                rect.height() / 2f
            ) ?: OffsetModel.NOT_RECORDED_WEIGHT
        } else {
            OffsetModel.NOT_RECORDED_WEIGHT
        }
        // D-243: every raw ACTION_DOWN, resolved or ambiguous alike - lets the user see exactly
        // where a tap actually landed relative to the key it resolved to (e.g. a chronically missed
        // space bar) directly from the in-app log (Settings -> Diagnostics), no PC/`adb` needed.
        logTouch(
            "rawTap: key=${key.id} x=$x y=$y centerX=${rect.centerX()} " +
                "centerY=${rect.centerY()} halfWidth=${rect.width() / 2f} halfHeight=${rect.height() / 2f} " +
                "ambiguity=${pendingAmbiguity.kind}" +
                (pendingAmbiguity.inferredChar?.let { " inferredChar=$it" } ?: "") +
                (stickyLevel?.let { " stickyLevel=$it" } ?: "") +
                (resolved.redirectedFrom?.let { " redirectedFrom=$it" } ?: "")
        )
        scheduleLongPress(key)
        // D-516/G-09: a stroke starting on a letter key of the letters surface is a
        // potential glide - the pure controller records it. Nothing else changes until it
        // claims: the long-press stays armed, the tap stays pending, T-01 is untouched.
        // D-534: logged, so a repro shows what the stroke started from. D-542: the geometry facts
        // ride along - a repeat of the distinctKeys=0 round names its broken link directly
        // (empty centres vs pitch scale vs the passing test itself).
        if (glideEligible(key)) {
            glideTrail.clear()
            val geometry = glideKeyGeometry()
            glideController.begin(geometry, rect.width(), x, y, SystemClock.uptimeMillis())
            logGlide(
                "begin: key=${key.id} x=${x.toInt()} y=${y.toInt()} " +
                    "centers=${geometry.centers.size} minPitch=${geometry.minKeyPitch.toInt()} " +
                    "glideOn=${glideTypingEnabled} fieldAllowed=${glideFieldAllowed}"
            )
        }
        // D-07: holding the backspace key starts an accelerating repeat delete.
        if (key.code == KeyCode.DELETE) {
            scheduleBackspaceRepeat()
        }
    }
    
    /**
     * D-528: freezes the live clean-tap press into [parkedPress] so the incoming second pointer can
     * begin its own press through [beginPress]. The parked press's pending long-press arm dies with
     * the park (a parked press is a plain tap by construction), and an unclaimed glide stroke ends
     * silently - a claimed stroke never reaches here, because [OverlapRescuePolicy] refuses it
     * (plan §4.1.3: a second finger kills the stroke).
     */
    private fun parkActivePress() {
        cancelPendingLongPress()
        resetGlideStroke(reason = "parked")
        pressedKey?.let { key ->
            parkedPress = ParkedPress(
                pointerId = touchTracker.trackedPointerId,
                key = key,
                keyRect = pressedKeyRect,
                downX = downX,
                downY = downY,
                ambiguity = pendingAmbiguity,
                recordWeight = pendingRecordWeight,
                recordSize = pendingRecordSize,
                downAtMs = pressDownAtMs
            )
        }
        // D-535: the press is parked - the active-press state must not keep referencing it. A stale
        // pressedKey fed ACTION_UP's dead_release diagnostics and the pressed-key highlight after the
        // rescue (a parked press can never be a backspace - the BACKSPACE_HOLD refusal - so the repeat
        // guard was never at risk, but the state still had to go); the incoming pointer's beginPress
        // re-seats both fields anyway.
        pressedKey = null
        pressedKeyRect = null
    }
    
    /**
     * D-528: commits a parked press exactly like an ordinary tap release - flash first (D-04), then
     * the key posted so the flash's own frame paints first (D-219). Everything the listener needs was
     * frozen at park time, so no live view state is read here and the very next press can never
     * corrupt the commit.
     */
    private fun commitParkedPress() {
        val parked = parkedPress ?: return
        parkedPress = null
        flash(parked.key)
        longPressHandler.post {
            onKeyListener?.onKey(parked.key, parked.downX, parked.downY, parked.ambiguity, parked.recordWeight)
        }
    }
    
    private fun scheduleLongPress(key: Key) {
        // D-401: a candidate for the cursor-control gesture even though space itself has no ordinary
        // long-press action (KeyboardLayout.hasLongPressAction deliberately stays unaware of this
        // feature-toggle-gated case - see that function's own KDoc).
        val isCursorControlCandidate = key.code == KeyCode.SPACE && cursorControlEnabled
        // D-595: while the active language's pack has a pending update, the space long-press is the
        // update marker's own navigation shortcut instead - D-401 stays paused until the pack is
        // installed, regardless of the cursor-control setting (Nutzer-Call 2026-11-28). Requires a live
        // listener so the emoji-search capture mode (which nulls it) schedules no space long-press at
        // all, exactly as before; after the install clears spaceUpdateAvailable, cursor control returns.
        val isUpdateNavigateCandidate = key.code == KeyCode.SPACE && spaceUpdateAvailable &&
            onSpaceUpdateNavigateListener != null
        // D-686: the enter key's dictation hand-off - the third feature-gated candidate beside the two
        // space ones. The hint condition ties the arm to the visible affordance (only the letters enter
        // ever carries [KeyboardLayout.MIC_HINT]), so URL/email rows, symbol pages and the calculator
        // can never fire even if dictationEnabled were stale; the listener check is the D-595 shape
        // (emoji search nulls the listener, so its own ENTER long-press schedules nothing at all).
        val isDictationCandidate = key.code == KeyCode.ENTER && dictationEnabled && key.hint != null &&
            onDictationListener != null
        if (!KeyboardLayout.hasLongPressAction(key) && !isCursorControlCandidate && !isUpdateNavigateCandidate &&
            !isDictationCandidate
        ) {
            return
        }
        val runnable = Runnable {
            if (pressedKey === key) {
                longPressFired = true
                if (isUpdateNavigateCandidate) {
                    // D-595: the same plain system long-press haptic the D-401 arm uses - the
                    // navigation is a deliberate action and should feel like one.
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    onSpaceUpdateNavigateListener?.onSpaceUpdateNavigate()
                    return@Runnable
                }
                if (isCursorControlCandidate) {
                    // D-401: the plain system long-press haptic, exactly like any other no-popup long-press
                    // below - this feature has no dedicated haptic setting of its own.
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    armCursorControl()
                    return@Runnable
                }
                if (isDictationCandidate) {
                    // D-686: the plain system long-press haptic, the D-401/D-595 no-popup form - the
                    // hand-off is a deliberate action and should feel like one. No popup (ENTER carries
                    // no alternatives), and the switch itself happens in the service's listener.
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    onDictationListener?.onDictation()
                    return@Runnable
                }
                // D-01 / D-14: any key with an alternative shows the popup - a visible on-keyboard preview
                // (Gboard-style) that confirms the long-press and commits on release. A single-alternative
                // key shows a one-cell popup; a key with no alternative (the combined ?123 key, or Shift)
                // falls back to its listener action.
                val alternatives = popupAlternativesFor(key)
                // G-06: the Shift long-press engages Caps Lock — its haptic confirmation is governed by
                // capsLockHapticsEnabled (a separate setting), not the system long-press feedback.
                // D-396-followup (v3) had removed the popup-open haptic entirely ("beim Aufpoppen braucht es
                // keins, aber beim Annehmen fehlt eins") - the initial tap-down KEY_PRESS feedback already
                // confirmed the press, and commitPopupSelection() fires its own confirmation once an
                // alternative is actually accepted. D-451 reinstates it on the user's own later reversal of
                // that call: opening the popup should also carry its own confirmation, the same click as an
                // ordinary key touch (see playPopupOpenHaptic()) - just gated to still fire at the OS's
                // lowest "Haptic feedback" slider setting (HapticTier.POPUP_OPEN) rather than KEY_PRESS's own
                // highest. The plain system long-press haptic below is kept for the one remaining case that
                // never shows a popup at all (a key whose only long-press action is the listener callback).
                when {
                    key.code == KeyCode.SHIFT -> playCapsLockHaptic()
                    alternatives.isEmpty() -> performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    else -> playPopupOpenHaptic()
                }
                if (alternatives.isNotEmpty()) {
                    openPopup(key, alternatives)
                } else {
                    onLongPressListener?.onLongPress(key)
                }
            }
        }
        longPressRunnable = runnable
        longPressHandler.postDelayed(runnable, longPressDelayMs)
    }
    
    /**
     * D-401: arms the space-bar cursor/selection-control gesture right where its long-press fired - the
     * crosshair's own origin is [downX]/[downY], the exact point T-01 already recorded at ACTION_DOWN, so
     * no separate origin field is needed. Deliberately does not touch [pressedKey]/composing state at all
     * (the user's own explicit call): the document caret is free to move exactly like any other external
     * caret change (a tap, a drag, an arrow key) already is, and the existing onUpdateSelection-driven
     * reconciliation (D-313/D-406) handles a still-composing word the same way it always has - no new
     * special case here, and specifically no commit of whatever word is currently composing.
     */
    private fun armCursorControl() {
        // D-539: in a field session where touch UPs have demonstrably been lost (any recovery fired),
        // an orphaned SPACE press arms cursor control and the machine then eats the following taps -
        // Space becomes untypeable (the reported "Space löst immer gleich den Longpress aus"). The arm
        // is skipped for the rest of the session instead, and the stranded press commits as a tap
        // right here: the space types ~one arm-delay late, and the next taps stay ordinary letters.
        // A genuine cursor-control hold in a HEALTHY session is unaffected - the flag only flips when
        // a recovery proved the UP-loss condition, and resets at the next field.
        if (touchUpLossDetected) {
            logTouch(
                "cursorControlArmSkipped: reason=touch_up_loss heldMs=${SystemClock.uptimeMillis() - pressDownAtMs}"
            )
            recoverStrandedPressIfAny()
            return
        }
        // D-528: the gesture mode owns the stream from here - a parked press cannot survive it (its
        // finger's lift is routed to the cursor-control machine and would otherwise dangle forever).
        parkedPress?.let { parked ->
            logTouch("dropTap: reason=cursor_control_armed key=${parked.key.id} heldMs=${SystemClock.uptimeMillis() - parked.downAtMs}")
        }
        parkedPress = null
        pressedKey = null
        pressedKeyRect = null
        cursorControlActive = true
        cursorControlStage = CursorControlGesture.Stage.CURSOR
        cursorControlArmingTouchActive = true
        cursorControlCrosshairX = downX
        cursorControlCrosshairY = downY
        longPressHandler.postDelayed(cursorControlStillnessRunnable, CursorControlGesture.HOLD_STILL_TO_SELECT_MS)
        onCursorControlListener?.onCursorControlArmed()
        invalidate()
    }
    
    /**
     * D-401: every motion event for an armed cursor-control gesture, from [armCursorControl] until
     * [endCursorControl] - a deliberately separate, self-contained state machine (mirroring
     * [BackspaceRepeat]'s own split: this view owns the timers/raw state, [onCursorControlListener]
     * performs the actual document mutation) rather than threading yet more conditionals through the
     * already finely-tuned ordinary key-press handling in [onTouchEvent].
     */
    private fun handleCursorControlTouch(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // D-401: a re-touch within the lift-grace window - a fresh origin, the same stage, free to
                // swipe in any new direction (never routed through ordinary key resolution at all).
                if (cursorControlGraceActive) {
                    longPressHandler.removeCallbacks(cursorControlGraceRunnable)
                    cursorControlGraceActive = false
                    // D-508: a re-touch is an explicitly deliberate gesture entry - from here on the
                    // "empty arm" rescue in the ACTION_UP branch no longer applies, whatever happens
                    // during this touch.
                    cursorControlArmingTouchActive = false
                    cursorControlCrosshairAnimator?.cancel()
                    // D-495: the re-touch is a new stream - it is tracked before its coordinates become
                    // the new origin, so the fresh origin can never be a second finger's position.
                    touchTracker.onDown(event.getPointerId(event.actionIndex))
                    downX = event.x
                    downY = event.y
                    cursorControlCrosshairX = event.x
                    cursorControlCrosshairY = event.y
                    // D-401-followup: the listener's own "offset from origin" reference must reset here too,
                    // now that the origin itself just did - see onCursorControlReTouched()'s own KDoc.
                    onCursorControlListener?.onCursorControlReTouched()
                    invalidate()
                }
                return true
            }
            
            // D-495: a second finger landing while the mode is armed is not a supported steering gesture -
            // ending the mode outright is the predictable outcome (a second finger's coordinates must
            // never be measured against the first finger's origin, which this mode's DOWN branch would
            // previously even have adopted as its own new origin).
            MotionEvent.ACTION_POINTER_DOWN -> {
                endCursorControl()
                return true
            }
            
            MotionEvent.ACTION_MOVE -> {
                // D-495: only the tracked pointer steers. With no live sequence (or a pointer id the
                // stream no longer carries) the event is ignored outright - belt and braces; the mode
                // ends at ACTION_POINTER_DOWN before a multi-pointer stream can persist here.
                val pointerIndex = event.findPointerIndex(touchTracker.trackedPointerId)
                if (pointerIndex < 0) {
                    return true
                }
                val dx = event.getX(pointerIndex) - downX
                val dy = event.getY(pointerIndex) - downY
                if (dx * dx + dy * dy <= touchSlopPx * touchSlopPx) {
                    return true
                }
                // D-401-followup: reported on *every* move past the slop, unquantised - the screen-space
                // model works in raw pixels and would otherwise only ever see the drag in whole-character
                // jumps, throwing away exactly the precision it exists for. The listener's own newline-based
                // fallback path de-duplicates the step totals on its own side instead.
                val steps = CursorControlGesture.stepsFor(dx, dy, resources.displayMetrics.density)
                onCursorControlListener?.onCursorControlMove(cursorControlStage, steps.characters, steps.lines, dx, dy)
                // D-401: genuine movement (beyond slop, checked above) resets the "holding still" clock -
                // only reached while still in Stage 1, matching CursorControlGesture's own class KDoc.
                if (cursorControlStage == CursorControlGesture.Stage.CURSOR) {
                    longPressHandler.removeCallbacks(cursorControlStillnessRunnable)
                    longPressHandler.postDelayed(cursorControlStillnessRunnable, CursorControlGesture.HOLD_STILL_TO_SELECT_MS)
                }
                cursorControlCrosshairX = event.getX(pointerIndex)
                cursorControlCrosshairY = event.getY(pointerIndex)
                invalidate()
                return true
            }
            
            MotionEvent.ACTION_UP -> {
                longPressHandler.removeCallbacks(cursorControlStillnessRunnable)
                // D-495: the stream ends with this release, whichever stage path follows.
                touchTracker.end()
                // D-508: the "empty arm" rescue for the slow-space-tap case. The gesture armed from a
                // still hold that never moved beyond the touch slop and never reached Stage 2, and this
                // release is still the original arming touch (a lift-grace re-touch is a deliberate
                // gesture entry and excluded via cursorControlArmingTouchActive). Such a touch was a
                // slow tap the arm deadline stole from under it - it commits the ordinary Space the
                // user meant and ends the mode, instead of leaving a stolen, silently swallowed space
                // behind. pendingAmbiguity/pendingRecordWeight belong to exactly this arming touch's
                // ACTION_DOWN, so the commit carries the same data an ordinary space tap would.
                if (cursorControlStage == CursorControlGesture.Stage.CURSOR &&
                    cursorControlArmingTouchActive &&
                    !movedBeyondSlop(event.x, event.y)
                ) {
                    cursorControlArmingTouchActive = false
                    endCursorControl()
                    spaceKeyForCommit()?.let { spaceKey ->
                        flash(spaceKey)
                        val tapX = downX
                        val tapY = downY
                        val ambiguity = pendingAmbiguity
                        val weight = pendingRecordWeight
                        longPressHandler.post { onKeyListener?.onKey(spaceKey, tapX, tapY, ambiguity, weight) }
                    }
                    return true
                }
                // D-401-followup: any release while Stage 2 is active ends the mode outright and collapses
                // the selection - device-reported: the original "zero movement since touch-down" reading of
                // "a tap ends the mode" was almost never reachable in practice (reaching Stage 2 at all
                // normally means the user already dragged to get there and/or to extend the selection, so
                // this touch-down's own applied-step counters are essentially never still zero by the time
                // it lifts) - the user's own report was "I can only end it by waiting". Releasing after
                // extending a selection reads as "I'm done" far more naturally than requiring a second,
                // separate zero-movement tap the user has no way to discover. Stage 1 is unaffected - a
                // lift there still waits out the ordinary re-touch grace window below.
                if (cursorControlStage == CursorControlGesture.Stage.SELECTION) {
                    onCursorControlListener?.onCursorControlSelectionReleased()
                    endCursorControl()
                } else {
                    beginCursorControlLiftGrace()
                }
                return true
            }
            
            MotionEvent.ACTION_CANCEL -> {
                endCursorControl()
                return true
            }
        }
        return true
    }
    
    /**
     * D-401: the finger lifted but the gesture stays armed for [CursorControlGesture.LIFT_GRACE_MS], waiting
     * for a possible re-touch - the crosshair fades back to the space key's own centre meanwhile, matching
     * the spec's own "geometric centre" wording exactly (falling back to wherever it already was if the
     * space key's geometry cannot be resolved, e.g. mid-page-switch).
     */
    private fun beginCursorControlLiftGrace() {
        cursorControlGraceActive = true
        longPressHandler.postDelayed(cursorControlGraceRunnable, CursorControlGesture.LIFT_GRACE_MS)
        val spaceRect = spaceBox()
        val targetX = spaceRect?.centerX ?: cursorControlCrosshairX
        val targetY = spaceRect?.let { (it.top + it.bottom) / 2f } ?: cursorControlCrosshairY
        val startX = cursorControlCrosshairX
        val startY = cursorControlCrosshairY
        cursorControlCrosshairAnimator?.cancel()
        val animator = ValueAnimator.ofFloat(0f, 1f)
        animator.duration = CursorControlGesture.CROSSHAIR_FADE_MS
        animator.addUpdateListener {
            val t = it.animatedValue as Float
            cursorControlCrosshairX = startX + (targetX - startX) * t
            cursorControlCrosshairY = startY + (targetY - startY) * t
            invalidate()
        }
        cursorControlCrosshairAnimator = animator
        animator.start()
    }
    
    /**
     * D-401-followup: ends the cursor-control gesture from outside this view's own touch handling - the
     * suggestion bar's own explicit checkmark chip (`Kind.CURSOR_CONTROL_DONE`), tapped through the normal
     * suggestion-bar/InputConnection path in `AdaptKeyService`. A no-op while no gesture is active.
     */
    fun dismissCursorControl() {
        if (cursorControlActive) {
            endCursorControl()
        }
    }
    
    /** D-401: ends the cursor-control gesture outright - the grace window expired, or a Stage 2 release. */
    private fun endCursorControl() {
        longPressHandler.removeCallbacks(cursorControlStillnessRunnable)
        longPressHandler.removeCallbacks(cursorControlGraceRunnable)
        cursorControlCrosshairAnimator?.cancel()
        cursorControlCrosshairAnimator = null
        cursorControlActive = false
        cursorControlGraceActive = false
        // D-495: every mode end also ends the tracked stream, so a still-down finger's remaining events
        // can never act on a sequence this mode no longer owns.
        touchTracker.end()
        onCursorControlListener?.onCursorControlEnded()
        invalidate()
    }
    
    /** D-401: the second vibration, confirming the Stage 1 -> Stage 2 (selection) transition. */
    private fun playCursorControlStageHaptic() {
        if (!hapticsEnabled) {
            return
        }
        fireHaptic(HapticTier.MODE_SWITCH, "playCursorControlStageHaptic")
    }
    
    /**
     * The long-press popup alternatives for [key] (D-01 / D-14): its explicit [Key.alternatives] when
     * present, otherwise its default corner glyph (D-509 corner model - the right corner, falling back to
     * the left one) as a one-item list for a character or §53 [KeyCode.TEXT] key. Empty for a key with no
     * secondary (e.g. the combined ?123 key), which falls back to its listener action.
     * 
     * @param key the pressed key
     * @return the alternatives to show in the popup, or empty when there is none
     */
    private fun popupAlternativesFor(key: Key): List<String> {
        return when {
            key.alternatives.isNotEmpty() -> key.alternatives
            key.code == KeyCode.CHAR || key.code == KeyCode.TEXT -> key.defaultCornerHint?.let { listOf(it) } ?: emptyList()
            else -> emptyList()
        }
    }
    
    /**
     * D-44: opens the horizontal long-press popup for [key] showing [alternatives] as a row of cells above
     * the key. The row is centred over the stem so the pre-selected cell (the key's own character, or the
     * first alternative when the key's character is not among them) sits over the finger; the row is clamped
     * to stay within the view.
     * 
     * D-510 (plan §2.11): the right-edge overflow handling is a drift-gated clamp replacing D-282's
     * unconditional reversal. [HorizontalLongPressPopup.placementStrategy] decides: centring while it fits;
     * a shift left by exactly the missing pixels when that keeps the pre-selected cell's centre within the
     * pressed key's own bounds (the o key's fix - natural order preserved, so the extra cell lands to the
     * RIGHT of the pre-selected one, away from the smear path); and only when even that drift would push
     * the pre-selected cell past the key's left edge does D-282's own order reversal remain the last
     * resort, so the p key keeps its observed, user-approved shape (π right-aligned over the key, Greek
     * letters growing left). A geometry-based rule like D-282's, working for any key's popup including
     * one a language pack's own data (D-281) might put on a right-edge key.
     * D-526 (the confirmed strategy; superseding the D-510 grow split and the brief D-525 symmetric
     * interleave): a dual-corner key's own popup row ([HorizontalLongPressPopup.isDualCornerStraddle])
     * keeps its corner pair CENTRED over the host key in every arrangement - the left-corner cell over
     * the key's left corner, the pre-selected right-corner cell (the release default) over its right
     * corner, exactly where the two-symbol popup puts them. From the third symbol on, the extras queue
     * outward around that pair, alternating right-first (the 7 key renders `\ / & ÷ ⁷`, the 2 key
     * `² " @ ' ₂`); a side that has run out of room at the screen edge receives all remaining extras
     * alone (the 1 key's `~ ! ¹`, the 0 key's `⁰ = )`).
     * 
     * D-53: the row always sits above the key. For the number row this reaches above the keyboard into the
     * suggestion-bar area; the service disables child-clipping on the container/root so it is drawn on top
     * rather than clipped. D-54: a single-cell popup is nudged a few units towards the keyboard centre (right
     * on the left half, left on the right half) so the finger does not cover it.
     */
    private fun openPopup(key: Key, alternatives: List<String>) {
        val rect = keyRects.firstOrNull { it.first === key }?.second ?: return
        // D-144: each cell sized to its own text content instead of a single uniform width, so wide entries
        // (a URL protocol popup's "https://"/"ftp://") are no longer cramped/overflowing.
        val cellWidthsRaw = alternatives.map { popupCellWidthFor(it) }
        val rowWidth = cellWidthsRaw.sum()
        val maxLeft = (width - gapPx - rowWidth).coerceAtLeast(gapPx)
        // D-520: the currency slot's alternating popup - the anchor cell (the key's most relevant other
        // currency, the first entry past the key's own left corner) is kept directly over the host key
        // and the rest alternate left/right around it in relevance order. NO cell is pre-selected: the
        // key's own release default - the corner currency drawn on the key itself, deliberately absent
        // from this popup - commits on a straight release (the D-509 corner contract), while a slide
        // commits whichever cell the finger reached (the sentinel's meaning, see commitPopupSelection).
        if (key.alternatingPopup) {
            popupRowTop = rect.top - gapPx - popupCellHeightPx
            val anchorIndex = alternatives.indexOfFirst { it != key.leftHint }.coerceAtLeast(0)
            val placement = HorizontalLongPressPopup.alternatingRow(alternatives, anchorIndex)
            val displayWidths = placement.row.map { popupCellWidthFor(it) }
            popupRowLeft = HorizontalLongPressPopup.rowLeft(rect.centerX(), displayWidths, placement.anchorIndex, gapPx, maxLeft)
            popupAlternatives = placement.row
            popupCellWidths = displayWidths
            popupSelectedIndex = POPUP_NO_CELL_SELECTED
            // D-614: the first selection must survive a sub-threshold smear - the D-520 sentinel stays
            // until the finger genuinely enters a cell, measured from the anchor over the host key.
            popupCameFromIndex = POPUP_NO_CELL_SELECTED
            popupAnchorIndex = placement.anchorIndex
            popupKey = key
            invalidate()
            return
        }
        // D-526 (the confirmed strategy, superseding the D-510 grow split and the brief D-525
        // symmetric interleave): the corner pair stays CENTRED over the host key in every arrangement
        // - exactly where the two-symbol popup puts it - and from the third symbol on the extras queue
        // outward around it, alternating right-first (the 7 key renders `\ / & ÷ ⁷` with / & over the
        // host, the 2 key `² " @ ' ₂`); a side that has run out of room at the screen edge receives
        // all remaining extras alone (the 1 key's `~ ! ¹`, the 0 key's `⁰ = )`).
        // The pre-selection always stays the right-corner cell (the release default).
        if (HorizontalLongPressPopup.isDualCornerStraddle(key, alternatives)) {
            popupRowTop = rect.top - gapPx - popupCellHeightPx
            val placement = HorizontalLongPressPopup.cornerRowPlacement(rect.centerX(), alternatives, cellWidthsRaw, gapPx, width - gapPx)
            popupRowLeft = placement.rowLeft
            popupAlternatives = placement.alternatives
            popupCellWidths = placement.cellWidths
            popupSelectedIndex = placement.preSelectedIndex
            // D-614: a fresh popup starts with no departure cell - the first move pays the full threshold.
            popupCameFromIndex = POPUP_NO_CELL_SELECTED
            popupAnchorIndex = placement.preSelectedIndex
            popupKey = key
            invalidate()
            return
        }
        val preSelectedRaw = preSelectedIndexFor(key, alternatives)
        // D-54: only single-cell popups are nudged; multi-cell popups stay centred over the stem (D-44).
        val nudge = if (alternatives.size == 1) {
            if (rect.centerX() < width / 2f) popupSingleNudgePx else -popupSingleNudgePx
        } else {
            0f
        }
        val finalAlternatives: List<String>
        val finalCellWidths: List<Float>
        val preSelected: Int
        when (HorizontalLongPressPopup.placementStrategy(rect.centerX() + nudge, rect.left, cellWidthsRaw, preSelectedRaw, maxLeft)) {
            HorizontalLongPressPopup.PopupRowStrategy.CENTRED -> {
                finalAlternatives = alternatives
                finalCellWidths = cellWidthsRaw
                preSelected = preSelectedRaw
                popupRowLeft = HorizontalLongPressPopup.rowLeft(rect.centerX() + nudge, finalCellWidths, preSelected, gapPx, maxLeft)
            }
            HorizontalLongPressPopup.PopupRowStrategy.DRIFT_CLAMPED -> {
                // §2.11.3: natural order kept, the whole row shifted left by exactly the overflow.
                finalAlternatives = alternatives
                finalCellWidths = cellWidthsRaw
                preSelected = preSelectedRaw
                popupRowLeft = maxLeft
            }
            HorizontalLongPressPopup.PopupRowStrategy.REVERSED -> {
                // §2.11.4: D-282's own last resort, unchanged from before D-510 - the pre-selected cell
                // stays under the finger and the extras extend left instead.
                finalAlternatives = alternatives.reversed()
                finalCellWidths = cellWidthsRaw.reversed()
                preSelected = finalAlternatives.size - 1 - preSelectedRaw
                popupRowLeft = HorizontalLongPressPopup.rowLeft(rect.centerX() + nudge, finalCellWidths, preSelected, gapPx, maxLeft)
            }
        }
        // D-53: always place the row above the key. For the number row this reaches above the keyboard, which
        // is fine: the service disables child-clipping on the container/root, so the popup draws over the
        // suggestion bar rather than being clipped.
        popupRowTop = rect.top - gapPx - popupCellHeightPx
        popupAlternatives = finalAlternatives
        popupCellWidths = finalCellWidths
        popupSelectedIndex = preSelected
        // D-614: a fresh popup starts with no departure cell - the first move pays the full threshold.
        popupCameFromIndex = POPUP_NO_CELL_SELECTED
        popupAnchorIndex = preSelected
        popupKey = key
        invalidate()
    }
    
    /**
     * The pre-selected cell for [key]'s [alternatives] (D-44): the index of the key's own character (or,
     * §53, a [KeyCode.TEXT] key's own [Key.label], e.g. `sin` among `sin`/`cos`/`tan`/`log`), so a
     * straight-up release types the key's normal glyph; falls back to the first alternative (index 0) when
     * that self-value is not in the list (e.g. a letter whose only alternative is its umlaut).
     * 
     * D-145: the one exception is the URL-mode period key, whose alternatives deliberately never contain
     * `.` itself (D-144 - repeating it would be redundant) - the generic index-0 fallback would wrongly
     * pre-select a mere top-level-domain default there. [UrlLocale.periodAlternatives] places the
     * locale-specific ccTLD suggestion (the one entry that is neither `.com` nor `.org`) at this key's own
     * historical, pre-URL-mode centre position, so it is pre-selected here the same way - falling back to
     * index 0 only when no such locale-specific entry exists at all (e.g. `en_US`).
     */
    private fun preSelectedIndexFor(key: Key, alternatives: List<String>): Int {
        val self = key.char?.toString() ?: key.label
        val index = alternatives.indexOf(self)
        if (index >= 0) {
            return index
        }
        if (key.code == KeyCode.CHAR && key.char == '.') {
            // D-158 follow-up: email mode's own `.net` addition (UrlLocale.emailPeriodAlternatives) is not
            // the locale's ccTLD either - excluded here too, or a ccTLD-less locale would wrongly pre-select
            // `.net` instead of falling back to `.com` below.
            val ccTldIndex = alternatives.indexOfFirst { it != ".com" && it != ".org" && it != ".net" }
            if (ccTldIndex >= 0) {
                return ccTldIndex
            }
        }
        return 0
    }
    
    private fun updatePopupSelection(pointerX: Float) {
        if (popupKey == null || popupAlternatives.isEmpty()) {
            return
        }
        // D-614: the raw containment result only wins once the finger has penetrated deeper than the
        // configured hysteresis past the shared cell boundary - the light smear of a held long-press
        // keeps the release default selected, while the way back to the cell just left is discounted
        // to half the threshold so backtracking stays forgiving without flip-flopping at the boundary.
        val enterPx = dp(altPopupHysteresisDp.coerceAtLeast(0).toFloat())
        val next = HorizontalLongPressPopup.resolveIndexWithHysteresis(
            pointerX = pointerX,
            rowLeft = popupRowLeft,
            cellWidths = popupCellWidths,
            currentIndex = popupSelectedIndex,
            cameFromIndex = popupCameFromIndex,
            anchorIndex = popupAnchorIndex,
            enterPx = enterPx,
            returnPx = enterPx / 2f
        )
        if (next.index != popupSelectedIndex) {
            popupSelectedIndex = next.index
            popupCameFromIndex = next.cameFromIndex
            invalidate()
        }
    }
    
    private fun commitPopupSelection() {
        val key = popupKey
        val alternative = if (popupSelectedIndex >= 0) {
            popupAlternatives.getOrNull(popupSelectedIndex)
        } else {
            // D-520: the alternating popup's sentinel - no cell was ever selected, so the release
            // commits the key's own release default: its corner where one exists (the corner glyph
            // drawn on the key), otherwise - the special-characters page's currency key has no corner
            // (its label already IS the primary, D-523) - the key's own symbol.
            key?.defaultCornerHint ?: key?.char?.toString() ?: key?.label
        }
        dismissPopup()
        if (key != null && alternative != null) {
            // D-396-followup (v3): the one genuinely missing haptic in this flow - accepting an alt-char
            // was previously silent (only the initial tap-down and the now-removed popup-open cue fired).
            // HapticTier.CORRECTION, the same "a deliberate selection was just accepted" tier a suggestion
            // chip already uses - this is not routine typing (KEY_PRESS) nor a mode change (MODE_SWITCH).
            if (hapticsEnabled) {
                fireHaptic(HapticTier.CORRECTION, "commitPopupSelection")
            }
            onLongPressPopupListener?.onLongPressAlternative(key, alternative)
        }
    }
    
    private fun dismissPopup() {
        if (popupKey != null) {
            popupKey = null
            popupAlternatives = emptyList()
            popupCellWidths = emptyList()
            // D-614: the hysteresis state dies with the popup (openPopup() re-seeds it anyway).
            popupCameFromIndex = POPUP_NO_CELL_SELECTED
            invalidate()
        }
    }
    
    private fun cancelPendingLongPress() {
        longPressRunnable?.let { longPressHandler.removeCallbacks(it) }
        longPressRunnable = null
    }
    
    /**
     * D-04: highlights [key] for a brief moment after a tap, then repaints, so a quick press produces a
     * visible flash. Replaces any previous lingering flash.
     */
    private fun flash(key: Key) {
        longPressHandler.removeCallbacks(flashRunnable)
        flashKey = key
        // D-217 (temporary diagnostic): marks the moment the flash was requested, so drawKeys() can log how
        // long it actually took to reach the screen once this invalidate() is serviced.
        flashRequestedAt = SystemClock.uptimeMillis()
        flashTimingPending = true
        invalidate()
        longPressHandler.postDelayed(flashRunnable, flashDurationMs)
    }
    
    private fun cancelFlash() {
        longPressHandler.removeCallbacks(flashRunnable)
        flashKey = null
    }
    
    /**
     * D-596: flashes the space bar green once, acknowledging a just-completed language-pack install -
     * the caller (the service, at the next field focus where the letters surface's space key is
     * actually visible) decides *whether* to flash; this only draws. Replaces any previous still-lit
     * flash of its own kind; an ordinary D-04 press flash arriving mid-flash simply wins for its 16 ms
     * and the green resumes for the rest of its duration.
     */
    fun flashSpaceInstalled() {
        longPressHandler.removeCallbacks(spaceInstalledFlashRunnable)
        spaceInstalledFlashActive = true
        invalidate()
        longPressHandler.postDelayed(spaceInstalledFlashRunnable, spaceInstalledFlashDurationMs)
    }
    
    /**
     * D-05 / D-06: plays the optional key-press sound (default off, independent of haptics). Goes
     * straight to hardware - a bundled sample via [SoundPool] - bypassing the system "touch sounds"
     * toggle that silenced {@code android.media.AudioManager.playSoundEffect} on device (D-06/D-34).
     * D-396: [tier] classifies this press for [systemHapticLevel] gating - see [fireHaptic].
     */
    private fun playKeyFeedback(tier: HapticTier) {
        if (soundEnabled) {
            ensureClickSoundLoaded()
            if (clickSoundLoaded) {
                runCatching { soundPool?.play(clickSoundId, CLICK_VOLUME, CLICK_VOLUME, 1, 0, 1f) }
            }
        }
        if (hapticsEnabled) {
            fireHaptic(tier, "playKeyFeedback")
        }
    }
    
    /**
     * D-451: fires when the L-05 alternatives popup itself opens, confirming the long-press the same way an
     * ordinary key touch does - [HapticTier.POPUP_OPEN] plays [HapticTier.KEY_PRESS]'s own click effect (see
     * [fireHaptic]), just gated to register at the OS's lowest "Haptic feedback" slider setting
     * ([HapticTier.POPUP_OPEN]'s own `minSystemLevel` = 1) rather than [HapticTier.KEY_PRESS]'s highest (3) -
     * a deliberate, rarer event, unlike routine typing. Gated on [hapticsEnabled] exactly like
     * [playKeyFeedback] - conceptually still an ordinary key-touch confirmation, not a setting of its own.
     */
    private fun playPopupOpenHaptic() {
        if (hapticsEnabled) {
            fireHaptic(HapticTier.POPUP_OPEN, "playPopupOpenHaptic")
        }
    }
    
    /**
     * G-06: plays a short vibration when Caps Lock engages via long-press on Shift. Governed by
     * [capsLockHapticsEnabled] (default on), independent of [hapticsEnabled] — confirming a deliberate
     * Caps Lock engagement should feel the same whether or not per-key haptics are turned on. Classified
     * [HapticTier.MODE_SWITCH] (D-396) - a genuine mode change, so it survives the system slider being
     * turned down further than ordinary key presses do.
     */
    private fun playCapsLockHaptic() {
        if (!capsLockHapticsEnabled) {
            return
        }
        fireHaptic(HapticTier.MODE_SWITCH, "playCapsLockHaptic")
    }
    
    /**
     * D-541: the extra-row toggle buttons' snap-in vibration - the same feedback the Shift key's
     * Caps-Lock engagement plays (MODE_SWITCH tier, governed by [capsLockHapticsEnabled], independent
     * of per-key haptics, same system-slider gate). Fired by the service when one of its extra-row
     * toggles ENGAGES (the snap-in); snapping back off stays silent, mirroring Caps Lock's own
     * engage-only confirmation.
     */
    fun playToggleSnapHaptic() {
        if (!capsLockHapticsEnabled) {
            return
        }
        fireHaptic(HapticTier.MODE_SWITCH, "playToggleSnapHaptic")
    }
    
    /**
     * D-396/D-88: fires a [HapticTier.CORRECTION]-tier vibration for a silently-applied autocorrection or
     * an accepted suggestion chip - called by [AdaptKeyService.notifySuggestionAccepted], the single
     * existing choke point both already flow through. Gated internally on [hapticsEnabled] exactly like
     * [playKeyFeedback], so the caller needs no gating of its own. [commitPopupSelection] fires the same
     * tier directly (D-396-followup v3) for the third case it covers - accepting an L-05 long-press
     * alternative.
     */
    fun fireCorrectionHaptic() {
        if (hapticsEnabled) {
            fireHaptic(HapticTier.CORRECTION, "fireCorrectionHaptic")
        }
    }
    
    /**
     * D-396: re-reads the OS's own "Haptic feedback" intensity slider (0 off - 3 high) into
     * [systemHapticLevel], gating which [HapticTier] still vibrates. Cheap enough to call from
     * `AdaptKeyService.applySettings()` on every settings reload - a single [android.provider.Settings]
     * content-provider read, not a per-keystroke cost. `"haptic_feedback_intensity"` is not a named public
     * `Settings.System` constant - confirmed instead directly against AOSP's own `VibratorService` source,
     * which reads this exact key server-side to scale every short vibration it receives. Falls back to 3
     * (the maximum, today's always-on behaviour) whenever the read fails or the key is absent on this
     * device/OEM skin, so a platform quirk this app cannot control never silently reduces feedback below
     * what [hapticsEnabled]/[capsLockHapticsEnabled] already promise.
     */
    fun refreshSystemHapticLevel() {
        systemHapticLevel = runCatching {
            Settings.System.getInt(context.contentResolver, SYSTEM_HAPTIC_INTENSITY_KEY, HapticTier.KEY_PRESS.minSystemLevel)
        }.getOrDefault(HapticTier.KEY_PRESS.minSystemLevel)
    }
    
    /**
     * D-396: the shared vibration dispatch behind [playKeyFeedback]/[playCapsLockHaptic]/
     * [fireCorrectionHaptic] - each already confirmed its own setting is on before calling this; this
     * function only still applies the [systemHapticLevel] gate (shared by all three, unlike the
     * per-feature settings above) before actually reaching hardware.
     * 
     * D-193 (temporary diagnostic): D-06/D-34/D-66/D-75 have now failed three separate device rounds
     * without ever confirming what actually happens at runtime - this very `runCatching` previously
     * swallowed everything silently, including the exception itself. Every branch below is now logged
     * (vibrator availability, which attributes path was taken, and any exception) so a single Settings ->
     * Diagnostics repro can finally show where it actually breaks, instead of guessing a fourth
     * hypothesis. Remove once D-193 is closed.
     */
    private fun fireHaptic(tier: HapticTier, prefix: String) {
        if (systemHapticLevel < tier.minSystemLevel) {
            logHaptics("suppressed by systemHapticLevel=$systemHapticLevel < ${tier.name}(${tier.minSystemLevel})", prefix = prefix)
            return
        }
        // D-66: wrapped like the tone generator in playKeyFeedback - a SecurityException or vendor-specific
        // failure in the vibration path must never take down key handling with it.
        val v = vibrator
        if (v == null || !v.hasVibrator()) {
            logHaptics("no vibrator available - vibrator=$v hasVibrator=${v?.hasVibrator()}", warn = true, prefix = prefix)
            return
        }
        runCatching {
            // D-396-followup (v2): KEY_PRESS should read as a short click/detent, not a brief buzz - a
            // manually-timed createOneShot() can only approximate that (it is just an on/off motor pulse),
            // whereas EFFECT_TICK is a real, hardware-tuned predefined effect (API 29+) built for exactly
            // this "light click" feel, and createPredefined()'s own documented behaviour already falls back
            // to a generic pattern on a device with no dedicated implementation - no capability check of our
            // own needed. Still respects the OS's own per-level scaling (VibrationScaler translates the
            // system's intensity setting directly to the predefined effect's own LIGHT/MEDIUM/STRONG hardware
            // strength for a Prebaked effect, the same mechanism D-396-followup (v1) already confirmed for a
            // plain amplitude), so HapticTier's quantity gating above is unaffected either way. Below API 29,
            // createOneShot() is the only option - KEY_PRESS_FALLBACK_DURATION_MS/KEY_PRESS_AMPLITUDE are
            // shortened/quietened starting points (not yet device-tuned) to approximate the same short, quiet
            // feel as closely as a plain on/off pulse can. MODE_SWITCH is unaffected by any of this - still
            // the ordinary HAPTIC_DURATION_MS/DEFAULT_AMPLITUDE one-shot, confirmed already fine.
            // D-396-followup (v5): CORRECTION was still DEFAULT_AMPLITUDE too - fine as the rarer suggestion-
            // chip-acceptance cue alone, but reusing it for commitPopupSelection() (v3, above) made a second,
            // much more frequent everyday action (every accepted alt-char) carry the same "heavy" amplitude,
            // and the user reported it as considerably too pronounced once actually felt that often. Lowered
            // to CORRECTION_AMPLITUDE - a considered starting point, not yet device-tuned - deliberately still
            // a bit firmer than KEY_PRESS_AMPLITUDE (a still-rarer, more deliberate action than routine
            // typing), not reduced all the way down to it.
            val effect = when (tier) {
                // D-451: POPUP_OPEN plays the exact same click as KEY_PRESS - only fireHaptic()'s own
                // systemHapticLevel gate above (via HapticTier.minSystemLevel) tells the two apart.
                HapticTier.KEY_PRESS, HapticTier.POPUP_OPEN -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
                } else {
                    VibrationEffect.createOneShot(KEY_PRESS_FALLBACK_DURATION_MS, KEY_PRESS_AMPLITUDE)
                }
                HapticTier.CORRECTION -> VibrationEffect.createOneShot(HAPTIC_DURATION_MS, CORRECTION_AMPLITUDE)
                HapticTier.MODE_SWITCH -> VibrationEffect.createOneShot(HAPTIC_DURATION_MS, VibrationEffect.DEFAULT_AMPLITUDE)
            }
            // D-75 (D-66 still not firing on device): a plain vibrate(VibrationEffect) with no attributes
            // falls into an unclassified usage bucket that some OEM vibration-intensity settings scale to
            // zero independently of the (already-bypassed) "touch vibration" toggle. USAGE_TOUCH/
            // USAGE_ASSISTANCE_SONIFICATION are the categories Android itself documents for on-screen-
            // keyboard-style UI feedback, so one of them is always explicitly requested rather than ever
            // calling the bare, unclassified vibrate(effect) overload.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
                logHaptics("vibrate() called with USAGE_TOUCH, sdk=${Build.VERSION.SDK_INT}", prefix = prefix)
            } else {
                // D-396: below API 33, VibrationAttributes does not exist yet - the AudioAttributes-based
                // overload is the only classified path available, so its deprecation (superseded by
                // VibrationAttributes on API 33+) is unavoidable here, not a sign it should be replaced.
                @Suppress("DEPRECATION")
                v.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build())
                logHaptics("vibrate() called with USAGE_ASSISTANCE_SONIFICATION, sdk=${Build.VERSION.SDK_INT} (< 33)", prefix = prefix)
            }
        }.onFailure { e ->
            logHaptics("vibrate() threw ${e::class.simpleName}: ${e.message}", warn = true, prefix = prefix)
        }
    }
    
    /**
     * D-193 (temporary diagnostic): dual-output like `AdaptKeyService.diag()` - logcat (`adb logcat -s
     * AdaptKeyHaptics:D`) plus the in-app rolling log (Settings -> Diagnostics), so a repro needs no PC/USB
     * tether. No password-field guard here (unlike the service's own `diag()`) - haptics fire identically
     * on every key regardless of field kind, and none of these messages ever include typed content. Remove
     * once D-193 is closed.
     * 
     * D-217: [prefix] defaults to the original `playKeyFeedback` label; the flash-timing call site in
     * [drawKeys] passes `"flash"` instead, since that log line has nothing to do with haptic feedback and
     * the old hardcoded prefix would have been actively misleading there.
     */
    private fun logHaptics(message: String, warn: Boolean = false, prefix: String = "playKeyFeedback") {
        if (!DiagnosticLog.active) {
            return
        }
        val full = "$prefix: $message"
        if (warn) Log.w("AdaptKeyHaptics", full) else Log.d("AdaptKeyHaptics", full)
        DiagnosticLog.record("[AdaptKeyHaptics] $full")
    }
    
    /**
     * D-243: the raw-touch diagnostic (X-01) - user-requested, to analyse where a tap actually lands
     * (e.g. missed space-bar taps) directly from the in-app log, without a PC/`adb` tether. Mirrors
     * [logHaptics]'s own dual-output shape; no password-field guard needed for the same reason - a raw tap
     * coordinate and which key it resolved to is never typed content.
     */
    private fun logTouch(message: String) {
        if (!DiagnosticLog.active) {
            return
        }
        Log.d("AdaptKeyTouch", message)
        DiagnosticLog.record("[AdaptKeyTouch] $message")
    }
    
    /**
     * D-712 (Touch Learning Core): writes one line per key with the learned offset before (`raw`) and after (`used`) the
     * caps, the seed's offset and the spread the resolution works with. The overlay cannot show an offset beyond a cap.
     * All values are fractions of the key's half-width (x) and half-height (y).
     */
    private fun logTouchModel() {
        val model = offsetModel ?: return
        if (!DiagnosticLog.active) {
            return
        }
        logTouch("touchModel: pattern=$typingPattern surface=$surface width=$width height=$height")
        for ((key, rect) in keyRects) {
            val stat = model.statFor(key.id) ?: continue
            val halfWidth = rect.width() / 2.0
            val halfHeight = rect.height() / 2.0
            val candidate = resolveCandidateFor(key, rect)
            val usedX = stat.meanDx.coerceIn(
                -halfWidth * (candidate.maxLeftwardOffsetFactor ?: model.maxOffsetFactor),
                halfWidth * (candidate.maxRightwardOffsetFactor ?: model.maxOffsetFactor)
            )
            val usedY = stat.meanDy.coerceIn(
                -halfHeight * (candidate.maxUpwardOffsetFactor ?: model.maxOffsetFactor),
                halfHeight * (candidate.maxDownwardOffsetFactor ?: model.maxOffsetFactor)
            )
            val seed = model.seedFor(key.id)
            val (varX, varY) = model.effectiveVariances(key.id, rect.width() / 2f, rect.height() / 2f)
            logTouch(
                "touchModel: key=${key.id} taps=${stat.count} " +
                    "raw=${fractions(stat.meanDx / halfWidth, stat.meanDy / halfHeight)} " +
                    "used=${fractions(usedX / halfWidth, usedY / halfHeight)} " +
                    "seed=${seed?.let { fractions(it.meanDx / halfWidth, it.meanDy / halfHeight) } ?: "none"} " +
                    "spread=${fractions(sqrt(varX) / halfWidth, sqrt(varY) / halfHeight)}"
            )
        }
    }
    
    private fun fractions(x: Double, y: Double): String = String.format(Locale.ROOT, "%.3f/%.3f", x, y)
    
    /**
     * D-534: the glide-stroke diagnostic - the same dual-output shape (logcat tag `AdaptKeyGlide` plus
     * the in-app rolling log, Settings -> Diagnostics), so a community glide repro needs no PC tether.
     * No password-field guard needed: [glideEligible] forbids strokes on every non-letters surface and
     * every field the service marks `glideFieldAllowed = false` (password fields included), so no
     * password-field stroke can ever reach any of this logging's call sites; the stroke facts
     * (point/path/key counts) are geometry, not typed content.
     */
    private fun logGlide(message: String) {
        if (!DiagnosticLog.active) {
            return
        }
        Log.d("AdaptKeyGlide", message)
        DiagnosticLog.record("[AdaptKeyGlide] $message")
    }
    
    /**
     * D-70: kicks off the (idempotent, async) decode of the bundled click sample the first time sound
     * feedback is actually used, rather than eagerly in the constructor - most sessions never enable it.
     * [clickSoundLoaded] only flips once [SoundPool.setOnLoadCompleteListener] confirms the sample is
     * actually ready, so a key pressed in the brief window before that just stays silent instead of risking
     * a play() call on a not-yet-decoded sample.
     */
    private fun ensureClickSoundLoaded() {
        val pool = soundPool ?: return
        if (clickSoundId != 0) {
            return
        }
        clickSoundId = runCatching { pool.load(context, R.raw.key_click, 1) }.getOrDefault(0)
    }
    
    /**
     * D-88: plays a distinct "plop" sample (separate from the D-70/D-83/D-85 key-click sample) when a
     * correction or suggestion is accepted, gated on the same [soundEnabled] setting (D-05) - the visual
     * flash on the suggestion bar is used instead when sound is off. A no-op until the async decode
     * completes, exactly like [playKeyFeedback]'s click sample.
     */
    fun playSuggestionAcceptedSound() {
        if (!soundEnabled) {
            return
        }
        ensureAcceptSoundLoaded()
        if (acceptSoundLoaded) {
            runCatching { soundPool?.play(acceptSoundId, CLICK_VOLUME, CLICK_VOLUME, 1, 0, 1f) }
        }
    }
    
    private fun ensureAcceptSoundLoaded() {
        val pool = soundPool ?: return
        if (acceptSoundId != 0) {
            return
        }
        acceptSoundId = runCatching { pool.load(context, R.raw.suggestion_accept, 1) }.getOrDefault(0)
    }
    
    /**
     * D-07: schedules the accelerating backspace repeat. The first repeat fires after
     * [BackspaceRepeat.INITIAL_DELAY_MS]; each tick reports its step to the listener (which performs the
     * deletion) and reschedules at the next, shorter [BackspaceRepeat] interval until the key is released.
     */
    private fun scheduleBackspaceRepeat() {
        backspaceStep = 0
        backspaceRepeated = false
        val runnable = object : Runnable {
            override fun run() {
                if (pressedKey?.code != KeyCode.DELETE) {
                    return
                }
                backspaceRepeated = true
                // D-631: the release-suppression flag - unlike backspaceRepeated above, this one must
                // survive cancelBackspaceRepeat()'s reset (see its own KDoc).
                backspaceHoldFired = true
                // D-361 / D-702: a still-active hold keeps the time window open, but the zone starts small again.
                stickyBackspaceZone.onHoldTick(SystemClock.uptimeMillis())
                // D-31: the service deletes and returns the delay before the next repeat (char/word phase).
                val next = onBackspaceRepeatListener?.onBackspaceRepeat(backspaceStep) ?: return
                backspaceStep++
                longPressHandler.postDelayed(this, next)
            }
        }
        backspaceRepeatRunnable = runnable
        longPressHandler.postDelayed(runnable, backspaceRepeatInitialDelayMs)
    }
    
    private fun cancelBackspaceRepeat() {
        backspaceRepeatRunnable?.let { longPressHandler.removeCallbacks(it) }
        backspaceRepeatRunnable = null
        // D-414-followup: only when a genuine hold actually happened (at least one repeat tick fired) - an
        // ordinary single tap never sets backspaceRepeated at all, so this never fires for it.
        if (backspaceRepeated) {
            backspaceRepeated = false
            onBackspaceRepeatEndListener?.onBackspaceRepeatEnd()
        }
    }
    
    private fun movedBeyondSlop(x: Float, y: Float): Boolean {
        val dx = x - downX
        val dy = y - downY
        return dx * dx + dy * dy > touchSlopPx * touchSlopPx
    }
    
    /**
     * D-108: whether the touch has left the pressed key's own bounds - used to decide whether a smear
     * should still count as a held long-press, rather than the much smaller system touch-slop
     * ([movedBeyondSlop]), which could cancel a long-press well before the finger leaves the key at all.
     */
    private fun movedOutsideKey(x: Float, y: Float): Boolean {
        return pressedKeyRect?.contains(x, y) == false
    }
    
    /**
     * The swipe direction [dx]/[dy] resolves to for [key], if the travel already clears that gesture's own
     * required distance - the direction is first detected with the small threshold, then the dominant-axis
     * travel must clear the threshold that applies to that specific gesture: the small
     * [spaceSwipeThresholdPx] (D-57: +15%) for the space-bar language swipe (G-01), the same 44 dp world
     * for the per-key swipes (the word-delete swipe on backspace, G-02/D-631 - the one field gesture that
     * never scales with the keyboard width - and D-632's instant alt-popup swipe on the period/comma keys),
     * a three-key-width distance (D-46; D-57: -15%) for the horizontal page swipe, and the plain
     * three-key-width field distance for the vertical field gestures (dismiss-down, up-to-settings). The
     * per-gesture selection itself lives in the pure [SwipeThreshold] (unit-pinned); this function only
     * feeds it the measured geometry and applies the verdict.
     * 
     * D-380: shared between [resolveSwipe]'s own release-time dispatch and the ACTION_MOVE handler's own
     * long-press-cancel gate - a smear that has left the pressed key's bounds but not yet reached here
     * (returns null) is not a real swipe attempt, so it must not cancel a pending long-press either; only a
     * smear that already clears the exact distance a real release would need to consume as a swipe should.
     * 
     * @param key the key the gesture started on
     * @param dx the horizontal displacement so far
     * @param dy the vertical displacement so far
     * @param verbose D-631 diagnosis: emit the swipeGate log line at whichever exit the call takes -
     *        the direction floor or the per-gesture distance, with the travel, the effective required
     *        distance and the verdict. Only the release-time dispatch ([resolveSwipe]) passes true; the
     *        ACTION_MOVE long-press gate calls per move event and must stay silent.
     * @return the swipe direction, or null when [dx]/[dy] do not clear its own required distance yet
     */
    private fun swipeDirectionIfFarEnough(key: Key, dx: Float, dy: Float, verbose: Boolean = false): SwipeDirection? {
        val direction = SwipeGesture.classify(dx, dy, spaceSwipeThresholdPx)
        if (direction == SwipeDirection.NONE) {
            if (verbose) {
                logTouch(
                    "swipeGate: key=${key.id} dir=NONE dx=${dx.toInt()} dy=${dy.toInt()} " +
                        "required=${spaceSwipeThresholdPx.toInt()} clear=false reason=below_direction_floor"
                )
            }
            return null
        }
        val horizontal = direction == SwipeDirection.LEFT || direction == SwipeDirection.RIGHT
        val travel = if (horizontal) abs(dx) else abs(dy)
        // D-46/D-57/D-508/D-631/D-632: the per-gesture selection (including the D-46 key-width fallback,
        // both D-508 percentage scales and the D-632 surface/mode gating) is the pure SwipeThreshold's
        // own pinned logic.
        val required = SwipeThreshold.requiredTravelPx(
            keyCode = key.code,
            direction = direction,
            keyboardWidthPx = width,
            fieldSwipeThresholdPx = fieldSwipeThresholdPx,
            spaceSwipeThresholdPx = spaceSwipeThresholdPx,
            perKeySwipeThresholdPx = perKeySwipeThresholdPx,
            fieldSwipeScaleFactor = fieldSwipeScaleFactor,
            spaceSwipeScaleFactor = spaceSwipeScaleFactor,
            char = key.char,
            surface = surface,
            urlMode = urlMode,
            emailMode = emailMode
        )
        val cleared = travel >= required
        if (verbose) {
            logTouch(
                "swipeGate: key=${key.id} dir=$direction travel=${travel.toInt()} " +
                    "required=${required.toInt()} clear=$cleared"
            )
        }
        return if (cleared) direction else null
    }
    
    /**
     * Resolves a release displacement into a swipe and offers it to the listener (§4 / D-20).
     * 
     * @param key the key the swipe started on
     * @param dx the horizontal release displacement
     * @param dy the vertical release displacement
     * @return true when the swipe was recognised and consumed (suppressing the tap)
     */
    private fun resolveSwipe(key: Key, dx: Float, dy: Float): Boolean {
        val direction = swipeDirectionIfFarEnough(key, dx, dy, verbose = true) ?: return false
        // D-632: the fast-flick completion. A stroke whose MOVE events never cleared the per-key
        // distance mid-stroke reaches its release with the displacement over the line - the popup opens
        // here at the release, selects the cell the release point reached (the same D-614 rules as any
        // popup move) and commits it, exactly what the same gesture would have done had the finger been
        // a touch slower: the popup mechanics are the view's own, so the view consumes the verdict
        // KeyGesture.resolve() reports and the action never reaches the service's swipe dispatch.
        if (KeyGesture.resolve(key.code, direction, surface, urlMode, emailMode, key.char) ==
            GestureAction.OPEN_ALT_POPUP
        ) {
            commitAltSwipeAtRelease(key, downX + dx)
            return true
        }
        // D-516/G-09 conflict matrix (plan §4.1): while glide is on, a letters-surface letter-key
        // stroke can never be a page swipe - it is either a glide (which never reaches this method,
        // its release commits instead) or falls back to a plain tap, exactly like the D-19
        // switch-off behaviour. The D-19 switch itself stays effective and visible for every other
        // origin, and the space-bar language swipe is untouched (G-01 never starts on a letter).
        val isLetterStroke = surface == InputSurface.LETTERS &&
            key.code == KeyCode.CHAR && key.char?.isLetter() == true
        if (glideTypingEnabled && isLetterStroke) {
            if (direction == SwipeDirection.LEFT || direction == SwipeDirection.RIGHT) {
                return false
            }
            // G-03 dominance gate: a down-swipe from a letter key dismisses only when the vertical
            // travel clearly dominates the horizontal - a real down-zopfer from the keyboard's
            // middle, not a glide that merely runs out downwards (the stroke claimed here would
            // never have reached resolveSwipe). Considered starting point, R3-calibrated.
            if (direction == SwipeDirection.DOWN && abs(dy) < GLIDE_DISMISS_DOMINANCE * abs(dx)) {
                return false
            }
        }
        return onSwipeListener?.onSwipe(key, direction) == true
    }
    
    /**
     * D-632: opens [key]'s alt popup on a swipe - the exact long-press open path (same [openPopup]
     * placement, D-44 centring and D-451 popup-open haptic included), just triggered by the stroke
     * crossing the per-key distance instead of by the hold timeout. Reported to
     * [onAltSwipeListener] so the service can arm its first-use feature tip (D-632's ALT_SWIPE).
     *
     * @return whether the popup actually opened (the two period/comma keys always carry alternatives;
     *         the guard keeps a key without any from opening an empty popup)
     */
    private fun openAltSwipePopup(key: Key): Boolean {
        val alternatives = popupAlternativesFor(key)
        if (alternatives.isEmpty()) {
            return false
        }
        playPopupOpenHaptic()
        logTouch("altSwipeOpen: key=${key.id}")
        openPopup(key, alternatives)
        onAltSwipeListener?.onAltSwipePopupOpened()
        return true
    }
    
    /**
     * D-632: the fast-flick completion of the instant alt-popup swipe - see [resolveSwipe]. Opens the
     * popup, lets the release point select the cell it reached (the ordinary D-614 hysteresis rules)
     * and commits through the ordinary release path, all within this one call: the finger is already
     * up, so nothing is left waiting - the popup that opens and closes here is the same mechanics a
     * slower stroke would have driven live.
     */
    private fun commitAltSwipeAtRelease(key: Key, x: Float) {
        if (!openAltSwipePopup(key)) {
            return
        }
        updatePopupSelection(x)
        logTouch("altSwipeCommit: key=${key.id} cell=$popupSelectedIndex")
        commitPopupSelection()
    }
    
    private fun bottomLetterBoxes(): List<KeyBox> {
        return keyRects
            .filter { (key, _) -> key.code == KeyCode.CHAR && key.char in BOTTOM_ROW_LETTERS }
            .map { (key, rect) -> KeyBox(key.id, key.char, rect.left, rect.top, rect.right, rect.bottom) }
    }
    
    private fun spaceBox(): KeyBox? {
        val match = keyRects.firstOrNull { (key, _) -> key.code == KeyCode.SPACE } ?: return null
        val (key, rect) = match
        return KeyBox(key.id, key.char, rect.left, rect.top, rect.right, rect.bottom)
    }
    
    /**
     * D-508: the space bar's own [Key], for the cursor-control "empty arm" rescue's space commit.
     * Null when no space key is showing (its geometry cannot be resolved) - the rescue then simply
     * ends the mode without committing, exactly the pre-D-508 behaviour.
     */
    private fun spaceKeyForCommit(): Key? {
        return keyRects.firstOrNull { (key, _) -> key.code == KeyCode.SPACE }?.first
    }
    
    /**
     * Geometry of the char keys, for typing-pattern detection (T-04). Empty until the view is laid out.
     * 
     * @return one [OffsetModel.Candidate] per char key, with the centre and half-size in view pixels
     */
    fun charKeyGeometry(): List<OffsetModel.Candidate> {
        return keyRects
            .filter { (key, _) -> key.code == KeyCode.CHAR }
            .map { (key, rect) -> OffsetModel.Candidate(key.id, rect.centerX(), rect.centerY(), rect.width() / 2f, rect.height() / 2f) }
    }
    
    /**
     * D-516/G-09: the letters surface's letter-key centres, as a pure [GlideKeyGeometry] for the
     * glide recognizer and stroke controller. Rebuilt per stroke begin - the map copy is a few
     * dozen entries. Only genuine letters count (the number row's digit keys and every
     * symbol-surface key are excluded; a glide never starts on, nor scores against, them).
     *
     * D-542 (the R3-calibration finding): the centres are the PERSONAL strike points - the
     * geometric centre plus the learned T-03 mean offset, capped by the exact same bounds the tap
     * resolution and the touch-zone visualisation use ([OffsetModel.cappedMeanOffset] with the
     * per-direction offset factors). A real thumb strikes keys consistently OFF their geometric
     * centres (the user's own ~50 px up-right bias made every point of a 415 px stroke miss the
     * 46.75 px passing radius - `distinctKeys=0`, no claim, nothing typed), so the stroke must be
     * scored against the keys where THIS user actually strikes them. Untrained keys resolve to a
     * (0,0) offset and sit exactly where they always did; the pitch scale stays the geometric one
     * (see [GlideKeyGeometry]'s override), so tolerances cannot shrink with the drift.
     */
    fun glideKeyGeometry(): GlideKeyGeometry {
        val geometric = LinkedHashMap<Char, GlidePoint>()
        val adjusted = LinkedHashMap<Char, GlidePoint>()
        val model = offsetModel
        for ((key, rect) in keyRects) {
            val c = key.char
            if (key.code == KeyCode.CHAR && c != null && c.isLetter() && c !in geometric) {
                val cx = rect.centerX().toDouble()
                val cy = rect.centerY().toDouble()
                geometric[c] = GlidePoint(cx, cy)
                if (model != null) {
                    val capXLeft = (rect.width() / 2f).toDouble() * (leftwardOffsetFactorFor(key) ?: model.maxOffsetFactor)
                    val capYUp = (rect.height() / 2f).toDouble() * (upwardOffsetFactorFor(key) ?: model.maxOffsetFactor)
                    val capYDown = (rect.height() / 2f).toDouble() * (downwardOffsetFactorFor(key) ?: model.maxOffsetFactor)
                    val capXRight = (rect.width() / 2f).toDouble() * (rightwardOffsetFactorFor(key) ?: model.maxOffsetFactor)
                    val (dx, dy) = model.cappedMeanOffset(key.id, capXLeft, capYUp, capYDown, capXRight)
                    adjusted[c] = GlidePoint(cx + dx, cy + dy)
                } else {
                    adjusted[c] = GlidePoint(cx, cy)
                }
            }
        }
        // The pitch scale is taken from the geometric map: stable, unaffected by learned drift.
        return GlideKeyGeometry(adjusted, GlideKeyGeometry(geometric).minKeyPitch)
    }
    
    /** D-516/G-09: whether a touch starting on [key] can become a glide stroke at all. */
    private fun glideEligible(key: Key): Boolean {
        return glideTypingEnabled && glideFieldAllowed &&
            surface == InputSurface.LETTERS &&
            key.code == KeyCode.CHAR && key.char?.isLetter() == true
    }
    
    /**
     * D-516/G-09: silently ends any live glide stroke - the service's field-change defensive reset.
     * No listener callbacks (the field they would talk to is gone); the trail keeps fading.
     * D-534: visible in the field log now, with the stroke's own facts and the caller's reason - a
     * stroke dying here is a committed-looking stroke whose word never appears, exactly the repro
     * class the log must be able to distinguish from a stroke that never claimed at all.
     *
     * @param reason why the stroke is being ended (logged verbatim; the park path passes its own)
     */
    fun resetGlideStroke(reason: String = "field_reset") {
        mistapTracker.reset()
        if (glideController.hasStroke) {
            val summary = glideController.strokeSummary()
            val claimed = glideController.claimed
            glideController.end()
            logGlide("aborted: reason=$reason claimed=$claimed $summary")
        }
    }
    
    /**
     * D-516/G-09: draws the stroke trail - a thin rounded line whose segments fade with their age
     * (plan §4.4: ~0.6-0.8 s, then gone). Points only ever accumulate while a stroke is claimed, so
     * a live stroke fades at its tail exactly like a finished one fades as a whole. Keeps itself
     * scheduled until the last segment expires.
     */
    private fun drawGlideTrail(canvas: Canvas) {
        if (glideTrail.isEmpty()) {
            return
        }
        val now = SystemClock.uptimeMillis()
        var expired = 0
        while (expired < glideTrail.size && now - glideTrail[expired].atMs >= GLIDE_TRAIL_FADE_MS) {
            expired++
        }
        if (expired > 0) {
            glideTrail.subList(0, expired).clear()
        }
        if (glideTrail.isEmpty()) {
            return
        }
        for (i in 1 until glideTrail.size) {
            val a = glideTrail[i - 1]
            val b = glideTrail[i]
            val age = (now - b.atMs).coerceIn(0L, GLIDE_TRAIL_FADE_MS).toFloat()
            glideTrailPaint.alpha = (255f * (1f - age / GLIDE_TRAIL_FADE_MS)).toInt()
            canvas.drawLine(a.x, a.y, b.x, b.y, glideTrailPaint)
        }
        postInvalidateOnAnimation()
    }
    
    /**
     * D-039-followup: the char keys exactly as [resolveKey] scores them - [charKeyGeometry] plus every
     * direction-specific cap (D-133/D-233/D-397/D-649). Any re-scoring of a retained tap (T-02) must use this
     * one: without the caps a learned offset counts further than it did at tap time, so the re-scoring could
     * prefer a different key for the very same tap.
     * 
     * @return one capped [OffsetModel.Candidate] per char key; empty until the view is laid out
     */
    fun charResolveCandidates(): List<OffsetModel.Candidate> {
        return keyRects
            .filter { (key, _) -> key.code == KeyCode.CHAR }
            .map { (key, rect) -> resolveCandidateFor(key, rect) }
    }
    
    /** The candidate [resolveKey] scores for [key], with all direction-specific offset caps applied. */
    private fun resolveCandidateFor(key: Key, rect: RectF): OffsetModel.Candidate {
        return OffsetModel.Candidate(
            key.id, rect.centerX(), rect.centerY(), rect.width() / 2f, rect.height() / 2f,
            maxDownwardOffsetFactor = downwardOffsetFactorFor(key),
            maxUpwardOffsetFactor = upwardOffsetFactorFor(key),
            maxRightwardOffsetFactor = rightwardOffsetFactorFor(key),
            maxLeftwardOffsetFactor = leftwardOffsetFactorFor(key)
        )
    }
    
    /**
     * D-377: Backspace's own geometry, for [de.froehlichmedia.adaptkey.suggestion.MissedBackspaceRecovery] -
     * mirrors [charKeyGeometry] exactly, just filtered to [KeyCode.DELETE] instead of [KeyCode.CHAR] (there is
     * always at most one). Null until the view is laid out, same as [charKeyGeometry] returning empty.
     */
    fun deleteKeyGeometry(): OffsetModel.Candidate? {
        return keyGeometryFor(KeyCode.DELETE)
    }

    /**
     * D-656: the geometry the touch-zone SEED covers on the letters surface - every char key plus the
     * function keys [SEEDED_FUNCTION_KEYS], i.e. every key the tap resolution's likelihood contest
     * runs over that a user can deliberately aim for. The space bar is deliberately absent: it
     * resolves geometrically before the model ever runs (D-27) and needs no model zone. Without this
     * extension the action keys started from the bare default Gaussian - narrow, unbiased, but
     * *wide* wherever their key is wide - while their seeded neighbours contested with pattern-shape
     * Gaussians: Backspace/Enter lost the edges of their own keycaps from the very first tap ("Backspace
     * ist so klein im Seed"), and comma/period - themselves seeded since D-68, but deliberately
     * D-235-tight against their widened keycaps - lost their outward edges to the unseeded wide
     * defaults beside them (`!?#` left of the comma, `↵` right of the period).
     *
     * The companion reference statistics stay [charKeyGeometry]'s CHAR subset (see [PatternSeed]'s
     * D-656 note), so extending the seeded set cannot move any existing key's seed.
     */
    fun seedGeometry(): List<OffsetModel.Candidate> {
        return buildList {
            addAll(charKeyGeometry())
            for (code in SEEDED_FUNCTION_KEYS) {
                keyGeometryFor(code)?.let { add(it) }
            }
        }
    }

    /** D-656: the one laid-out key's geometry for [code], or null when the current layout has none. */
    private fun keyGeometryFor(code: KeyCode): OffsetModel.Candidate? {
        val (key, rect) = keyRects.firstOrNull { (key, _) -> key.code == code } ?: return null
        return OffsetModel.Candidate(key.id, rect.centerX(), rect.centerY(), rect.width() / 2f, rect.height() / 2f)
    }
    
    /**
     * D-133: the bottom letter row (`c v b n m`, the row directly above the space bar) gets a harder,
     * direction-specific bound on its own learned downward drift, on top of [OffsetModel]'s ordinary
     * isotropic [OffsetModel.maxOffsetFactor] cap (D-109) - repeated mistaps that get silently corrected
     * elsewhere (T-05 / A-05) could still walk a key's effective zone far enough downward to encroach on
     * the space bar's own territory before D-109's general cap kicks in. [BOTTOM_ROW_DOWNWARD_OFFSET_FACTOR]
     * keeps the learned centre from ever drifting past the vertical middle between a key's own centre and
     * its bottom edge - a considered starting point, not yet device-tuned, easy to retune later (a single
     * constant, same precedent as this project's other threshold tunings).
     * 
     * D-231: also applies to Backspace (`KeyCode.DELETE`), which sits directly above Enter at the same
     * right-hand column (third row vs. the bottom row) - reported drifting down into Enter's own territory
     * the same way the bottom letter row drifted into the space bar.
     * 
     * @return the tighter downward factor for a bottom-row over-space-bar letter key or Backspace; failing
     *         that, D-397's generic [GENERIC_VERTICAL_OFFSET_FACTOR] for any char key with a genuine row
     *         below it on the active layout ([RowGeometry.hasRowBelow]); or null (meaning "use the model's
     *         own [OffsetModel.maxOffsetFactor], same as every other direction") otherwise
     */
    private fun downwardOffsetFactorFor(key: Key): Double? {
        if ((key.code == KeyCode.CHAR && key.char in BOTTOM_ROW_LETTERS) || key.code == KeyCode.DELETE) {
            return if (key.code == KeyCode.DELETE) ENTER_BACKSPACE_OFFSET_FACTOR else BOTTOM_ROW_DOWNWARD_OFFSET_FACTOR
        }
        return genericVerticalOffsetFactorFor(key) { c -> RowGeometry.hasRowBelow(layoutKind, effectiveShowNumberRow, c) }
    }
    
    /**
     * D-231: Enter (bottom row, right edge) gets a harder, direction-specific bound on its own learned
     * *upward* drift, mirroring [downwardOffsetFactorFor]'s own reasoning - Backspace sits directly above it
     * at the same column, one row up, and was reported bleeding into it the same way the bottom letter row
     * bled into the space bar (D-109/D-133).
     * 
     * @return the tighter upward factor for Enter; failing that, D-397's generic
     *         [GENERIC_VERTICAL_OFFSET_FACTOR] for any char key with a genuine row above it
     *         ([RowGeometry.hasRowAbove] - the persistent number row counts here exactly like any other
     *         row, whenever it shows: C-09 on, or D-554's swipe-open reveal - both read as
     *         [effectiveShowNumberRow]); or null (meaning "use the model's own
     *         [OffsetModel.maxOffsetFactor]") otherwise
     */
    private fun upwardOffsetFactorFor(key: Key): Double? {
        if (key.code == KeyCode.ENTER) {
            return ENTER_BACKSPACE_OFFSET_FACTOR
        }
        return genericVerticalOffsetFactorFor(key) { c -> RowGeometry.hasRowAbove(layoutKind, effectiveShowNumberRow, c) }
    }
    
    /**
     * D-397: the shared generic-cap check both [downwardOffsetFactorFor] and [upwardOffsetFactorFor] fall
     * through to once their own tighter, hand-confirmed special cases don't match - a char key (letter or
     * digit) whose active layout geometry ([RowGeometry]) genuinely has another row on the queried side gets
     * [GENERIC_VERTICAL_OFFSET_FACTOR] instead of the model's full isotropic [OffsetModel.maxOffsetFactor],
     * so a key's learned zone reaches less far into whichever row happens to sit next to it - on every
     * layout this app builds, present or future, with no per-key/per-language list to maintain (unlike the
     * hand-picked overrides above, each added for one specific device-reported pair).
     * 
     * Only ever consulted for [KeyCode.CHAR] keys - the symbol/calculator surfaces reuse some of the same
     * characters (digits especially) in an entirely different, unrelated grid that [RowGeometry] knows
     * nothing about, so this is scoped to [InputSurface.LETTERS] (which url/email mode also stays on, per
     * [KeyboardLayout]/[GreekLayout]/etc. - their letter rows are unchanged, only the bottom control row
     * differs).
     * 
     * @param key the candidate key
     * @param hasNeighborRow [RowGeometry.hasRowAbove] or [RowGeometry.hasRowBelow], whichever direction is
     *        being asked about
     * @return [GENERIC_VERTICAL_OFFSET_FACTOR] when applicable, otherwise null
     */
    private fun genericVerticalOffsetFactorFor(key: Key, hasNeighborRow: (Char) -> Boolean): Double? {
        val char = key.char
        if (surface != InputSurface.LETTERS || key.code != KeyCode.CHAR || char == null) {
            return null
        }
        return if (hasNeighborRow(char)) GENERIC_VERTICAL_OFFSET_FACTOR else null
    }
    
    /**
     * D-233: `m` (the last/rightmost letter of the bottom letter row, both QWERTY and QWERTZ - see
     * [KeyboardLayout]) gets a harder, direction-specific bound on its own learned *rightward* drift -
     * Backspace sits directly beside it at the row's right edge and was reported bleeding into it far
     * enough to make Backspace hard to hit, the same class of problem as D-109/D-133/D-231, just on the
     * horizontal axis this time.
     *
     * D-649: failing that, D-397's generic cap is applied to the horizontal axis as well - a char key
     * (on the letters surface) with a genuine key sitting directly beside it gets
     * [GENERIC_HORIZONTAL_OFFSET_FACTOR], mirroring [genericVerticalOffsetFactorFor]'s row logic on the
     * x-axis, so no key's learned zone can drift sideways into a neighbour as far as the old 0.5
     * isotropic cap allowed (the gap D-233's own report left open for every key except `m`).
     *
     * @return the tighter rightward factor for `m`; failing that, D-649's generic horizontal factor
     *         when a genuine right-hand neighbour exists; or null (meaning "use the model's own
     *         [OffsetModel.maxOffsetFactor]") otherwise
     */
    private fun rightwardOffsetFactorFor(key: Key): Double? {
        if (key.code == KeyCode.CHAR && key.char == 'm') {
            return M_BACKSPACE_OFFSET_FACTOR
        }
        return genericHorizontalOffsetFactorFor(key, rightward = true)
    }

    /**
     * D-233: Backspace gets the mirrored bound on its own learned *leftward* drift, toward `m`.
     *
     * D-649: failing that, the same generic horizontal cap as [rightwardOffsetFactorFor] (char keys
     * only - Backspace itself keeps the model's isotropic bound for its leftward direction beyond the
     * D-233 special case, as before).
     *
     * @return the tighter leftward factor for Backspace; failing that, D-649's generic horizontal
     *         factor when a genuine left-hand neighbour exists; or null (meaning "use the model's own
     *         [OffsetModel.maxOffsetFactor]") otherwise
     */
    private fun leftwardOffsetFactorFor(key: Key): Double? {
        if (key.code == KeyCode.DELETE) {
            return M_BACKSPACE_OFFSET_FACTOR
        }
        return genericHorizontalOffsetFactorFor(key, rightward = false)
    }

    /**
     * D-649: the shared generic-cap check [rightwardOffsetFactorFor]/[leftwardOffsetFactorFor] fall
     * through to once their own tighter, hand-confirmed special cases don't match - the horizontal
     * mirror of D-397's [genericVerticalOffsetFactorFor]: a char key (letter or digit) on the letters
     * surface with a genuine key sitting directly beside it in the queried direction gets
     * [GENERIC_HORIZONTAL_OFFSET_FACTOR] instead of the model's full isotropic
     * [OffsetModel.maxOffsetFactor], so a key's learned zone reaches less far into whichever key
     * happens to sit next to it - on every layout this app builds, with no per-key/per-language list
     * to maintain. The neighbour is derived from the live [keyRects] geometry (meaningful same-row
     * vertical overlap + a gap-bounded horizontal distance), the same live-geometry derivation
     * D-361's sticky zone uses.
     *
     * @param key the candidate key
     * @param rightward which side to check for the neighbour
     * @return [GENERIC_HORIZONTAL_OFFSET_FACTOR] when applicable, otherwise null
     */
    private fun genericHorizontalOffsetFactorFor(key: Key, rightward: Boolean): Double? {
        val char = key.char
        if (surface != InputSurface.LETTERS || key.code != KeyCode.CHAR || char == null) {
            return null
        }
        return if (hasHorizontalNeighbor(key, rightward)) GENERIC_HORIZONTAL_OFFSET_FACTOR else null
    }

    /**
     * D-649: whether a genuine key sits directly beside [key] in the queried direction - same-row
     * (at least half the key's own height of vertical overlap, so keys of a different row never
     * qualify even under rounding) and horizontally adjacent within [gapPx]'s own spacing plus slack
     * for rounding. Deliberately derived from the live, currently-rendered [keyRects] rather than a
     * hardcoded per-layout neighbour list - holds for whichever key genuinely sits next to the
     * queried one on the active layout/surface.
     *
     * @param key the key to check around
     * @param rightward true checks the right side, false the left
     * @return true when a genuine horizontal neighbour exists on that side
     */
    private fun hasHorizontalNeighbor(key: Key, rightward: Boolean): Boolean {
        val entry = keyRects.firstOrNull { it.first === key } ?: return false
        val rect = entry.second
        val tolerance = gapPx * 2f
        for ((other, otherRect) in keyRects) {
            if (other === key) {
                continue
            }
            val verticalOverlap = minOf(rect.bottom, otherRect.bottom) - maxOf(rect.top, otherRect.top)
            if (verticalOverlap <= rect.height() / 2f) {
                continue
            }
            val adjacent = if (rightward) {
                otherRect.left >= rect.right - tolerance && otherRect.left - rect.right <= tolerance
            } else {
                otherRect.right <= rect.left + tolerance && rect.left - otherRect.right <= tolerance
            }
            if (adjacent) {
                return true
            }
        }
        return false
    }
    
    /**
     * D-260: how far this view's own touchable bounds - via [paddingBottom] - reach past the drawn bottom
     * edge of its last row, so a Space tap landing just past the visible key row (most plausibly inside the
     * OS's own bottom gesture-recognition strip, which a plain tap should still reach) is not silently
     * dropped before [onTouchEvent] is ever even called. [onMeasure]/[layoutKeys] already fold
     * [paddingBottom] into `height` and into the row-anchoring math symmetrically (D-86's own bottom
     * anchoring: `top = height - paddingBottom - contentHeight + gapPx`), so this is invariant under
     * `height += X, paddingBottom += X` for any row set - growing it here never moves any row's actual
     * screen position, on any surface/page, which is also why it is safe to leave constant across
     * [switchPage]'s own slide animation rather than needing to be gated per-page itself (only
     * [isWithinSpaceHitZone]'s *use* of it is surface-gated, not this value). Capped to a quarter of a row's
     * own height, so even an unusually tall gesture inset never meaningfully changes the space bar's own
     * footprint; the caller ([AdaptKeyService.applyWindowInsetsPadding]) is responsible for only ever
     * passing a positive [availableGestureZonePx] when gesture navigation is genuinely active, and for
     * subtracting the returned, *actually applied* value - not [availableGestureZonePx] itself - from its
     * own bottom padding, so the two always sum back to the original, full inset regardless of either cap.
     * 
     * @param availableGestureZonePx the reclaimable portion of the bottom inset (already computed by the
     *        caller from the real WindowInsets); zero or negative leaves this view's own padding at 0
     * @return the extension actually applied, in pixels - always `<= availableGestureZonePx`
     */
    fun setSpaceTouchExtension(availableGestureZonePx: Int): Int {
        val extensionPx = minOf(rowHeightPx * SPACE_TOUCH_EXTENSION_FACTOR, availableGestureZonePx.toFloat().coerceAtLeast(0f)).toInt()
        if (extensionPx != paddingBottom) {
            setPadding(paddingLeft, paddingTop, paddingRight, extensionPx)
        }
        return extensionPx
    }
    
    /**
     * D-260: whether [x]/[y] hits [rect] directly, or falls within the space key's own extended zone -
     * [paddingBottom] worth of invisible extra height below its drawn bottom edge (see
     * [setSpaceTouchExtension]) - restricted to the main letters row exactly (mirrors the space glyph/label
     * condition elsewhere in this class): not URL mode, not email mode, and not any symbol/calculator/emoji
     * surface, all of which either lay their own bottom row out differently or do not have this space-key
     * shape at all.
     */
    private fun isWithinSpaceHitZone(rect: RectF, x: Float, y: Float): Boolean {
        if (rect.contains(x, y)) {
            return true
        }
        if (paddingBottom <= 0 || surface != InputSurface.LETTERS || urlMode || emailMode) {
            return false
        }
        return x >= rect.left && x <= rect.right && y > rect.bottom && y <= rect.bottom + paddingBottom
    }
    
    /**
     * D-361: whether [x]/[y] falls within the portion of [neighbor] nearest to [backspace] - only true when
     * [neighbor] is actually adjacent to it (an edge lining up within [gapPx] plus the D-55 extra-spacing
     * sliders' own currently configured values - see the D-361-followup (v5) note below - and a little slack
     * for rounding) on one of the four sides, with genuine overlap on the perpendicular axis too (so two keys
     * whose edges merely happen to line up numerically without actually facing each other never match).
     * Deliberately derived from the live, currently-rendered [keyRects] geometry rather than a hardcoded
     * per-layout/per-language neighbour list - holds for whichever key genuinely sits next to Backspace on
     * the active layout/surface (a punctuation key, Enter, a differently-shaped calculator-page neighbour,
     * ...) without any changes here.
     * 
     * D-361-followup (v5): the fixed `gapPx * 1.5f` tolerance this shipped with only ever covered the plain
     * inter-row gap [layoutKeys] always leaves - never the *additional* D-55 gap it adds specifically above
     * the space/Enter row ([extraSpaceAboveSpaceRowDp], 7dp by default, up to 25dp) or below the number row
     * ([extraSpaceBelowNumberRowDp]). Enter sits directly below Backspace across exactly that first,
     * widened gap - real device feedback confirmed the zone bled sideways (toward `m`) but never vertically
     * at all, i.e. never into Enter, the one neighbour D-361 actually exists for. Both D-55 values are added
     * to the tolerance now (defensively, both directions, rather than assuming which specific boundary a
     * given neighbour sits across).
     * 
     * D-361-followup (v6): a real device log (`AdaptKeyTouch`) found the actual remaining gap - this
     * originally required the raw tap to land literally inside [neighbor]'s own rect before considering it at
     * all (`neighbor.contains(x, y)`). A raw tap during fast repeated Backspace tapping very often lands in
     * the *gap itself* between two rows, matching no key's rect at all (confirmed directly in the log: several
     * `underKey=null` entries for taps a few px above Backspace's own top edge) - `resolveKey()` then fell
     * through past this check entirely to the personal offset model, which duly resolved the gap tap to
     * whichever key's *learned* zone was nearest (`l`/`k`), typing a letter instead of deleting. Rewritten to
     * build the sticky zone as an explicit rect per direction - the neighbour's own near portion *plus* the
     * gap all the way to Backspace's own edge - and test that directly, so a tap landing anywhere in the gap
     * is already unambiguously claimed before the offset model ever gets a chance to pull it elsewhere.
     */
    private fun isWithinBackspaceStickyZone(backspace: RectF, neighbor: RectF, fraction: Float, x: Float, y: Float): Boolean {
        val tolerance = gapPx * 1.5f + dp(extraSpaceAboveSpaceRowDp.toFloat()) + dp(extraSpaceBelowNumberRowDp.toFloat())
        val overlapsHorizontally = neighbor.right > backspace.left && neighbor.left < backspace.right
        val overlapsVertically = neighbor.bottom > backspace.top && neighbor.top < backspace.bottom
        return when {
            overlapsHorizontally && abs(neighbor.bottom - backspace.top) <= tolerance -> {
                // Neighbour sits above Backspace: its own near (bottom) portion, plus the whole gap down to
                // Backspace's own top edge.
                val zoneTop = neighbor.bottom - neighbor.height() * fraction
                x in neighbor.left..neighbor.right && y in zoneTop..backspace.top
            }
            overlapsHorizontally && abs(neighbor.top - backspace.bottom) <= tolerance -> {
                val zoneBottom = neighbor.top + neighbor.height() * fraction
                x in neighbor.left..neighbor.right && y in backspace.bottom..zoneBottom
            }
            overlapsVertically && abs(neighbor.right - backspace.left) <= tolerance -> {
                val zoneLeft = neighbor.right - neighbor.width() * fraction
                y in neighbor.top..neighbor.bottom && x in zoneLeft..backspace.left
            }
            overlapsVertically && abs(neighbor.left - backspace.right) <= tolerance -> {
                val zoneRight = neighbor.left + neighbor.width() * fraction
                y in neighbor.top..neighbor.bottom && x in backspace.right..zoneRight
            }
            else -> false
        }
    }
    
    /**
     * The key a tap was given to.
     *
     * @property redirectedFrom D-702: the id of the key the tap would have gone to without the sticky zone of Backspace,
     *           or null when the zone did not change the outcome
     */
    private data class ResolvedKey(val key: Key, val rect: RectF, val redirectedFrom: String? = null)
    
    private fun resolveKey(x: Float, y: Float): ResolvedKey? {
        if (keyRects.isEmpty()) {
            return null
        }
        // D-27: a tap geometrically inside the (large) space bar always resolves to space - the personal
        // offset model must not pull a clear space tap, e.g. one near the space bar's top edge, up to the
        // letter above it (c / v ...). The T-05 letter-ambiguity flag is still computed separately. D-260:
        // also matches the space key's own extended zone (isWithinSpaceHitZone), not just its drawn rect.
        val spaceHit = keyRects.firstOrNull { it.first.code == KeyCode.SPACE && isWithinSpaceHitZone(it.second, x, y) }
        if (spaceHit != null) {
            return ResolvedKey(spaceHit.first, spaceHit.second)
        }
        val regular = resolveRegularKey(x, y)
        // D-361: right after fast Backspace activity, a tap landing in the near portion of whichever key
        // currently sits next to Backspace resolves to Backspace itself instead, whatever the offset model says.
        // D-702: that portion grows with the series, see StickyBackspaceZone.
        if (backspaceStickyEnabled && regular?.first?.code != KeyCode.DELETE) {
            val backspaceEntry = keyRects.firstOrNull { it.first.code == KeyCode.DELETE }
            if (backspaceEntry != null) {
                val nowMs = SystemClock.uptimeMillis()
                val stickyHit = keyRects.firstOrNull { (key, rect) ->
                    val fraction = stickyBackspaceZone.fractionFor(key.code == KeyCode.ENTER, nowMs, backspaceStickyDelayMs)
                    key.code != KeyCode.DELETE && fraction > 0f && isWithinBackspaceStickyZone(backspaceEntry.second, rect, fraction, x, y)
                }
                if (stickyHit != null) {
                    return ResolvedKey(backspaceEntry.first, backspaceEntry.second, redirectedFrom = (regular ?: stickyHit).first.id)
                }
            }
        }
        return regular?.let { ResolvedKey(it.first, it.second) }
    }
    
    /** The key a tap goes to without the special treatment of the space bar and of Backspace. */
    private fun resolveRegularKey(x: Float, y: Float): Pair<Key, RectF>? {
        val model = offsetModel
        if (model != null) {
            val candidates = keyRects.map { (key, rect) -> resolveCandidateFor(key, rect) }
            val chosen = model.resolve(candidates, x, y)
            if (chosen != null) {
                val match = keyRects.firstOrNull { it.first.id == chosen.id }
                if (match != null && !isHiddenKey(match.first)) {
                    return match
                }
            }
        }
        // D-59: a tap on a reserved (hidden) key slot resolves to nothing, so it is inert.
        return keyRects.firstOrNull { it.second.contains(x, y) && !isHiddenKey(it.first) }
    }
    
    /**
     * D-59 / D-100 (correction), D-507, D-531, D-635: whether [key] occupies a slot that is currently
     * disabled but must stay reserved rather than collapse - the combined key (only the "off" mode hides
     * it; the emoji mode SHOWS it, drawn with the emoji glyph - it is the panel's second entry point,
     * not a disabled slot), or either symbol page's own back key: page 1's `ABC` (return to letters),
     * and page 2's key - `?123` under D-531 (on to the number layer), `ABC` since D-635 (the direct
     * return, the number layer no longer reachable from here) - both hide in the non-symbol modes,
     * since without the letters page's `!?#` key the symbol layers are unreachable and the chain
     * breaks. Page 1's `ABC` must keep its slot so the D-100 column/grid layout's per-row cell count
     * stays consistent; page 2's key keeps its slot too (a later correction) purely so its
     * neighbouring `space` key doesn't grow to fill the gap and end up looking oversized - both now
     * use this same reserved-but-inert treatment instead of D-93's original omit-and-grow.
     */
    private fun isHiddenKey(key: Key): Boolean {
        return (key.code == KeyCode.SYMBOL && combinedKeyMode == CombinedKeyMode.OFF) ||
            (key.code == KeyCode.LETTERS && surface == InputSurface.SYMBOLS && combinedKeyMode != CombinedKeyMode.SYMBOL)
    }
    
    private fun labelFor(key: Key): String {
        val ch = key.char
        return when {
            // D-03: the letters surface's space bar shows the current input language instead of its
            // layout label. D-97: the symbol pages' (smaller, secondary) space keys have no language of
            // their own to show, so they fall through to the plain space glyph instead - D-143's narrower
            // URL-mode space key is the same case, even though it stays on the letters surface; D-158's
            // email-mode space key mirrors it identically.
            key.code == KeyCode.SPACE && surface == InputSurface.LETTERS && !urlMode && !emailMode && spaceLabel.isNotEmpty() -> spaceLabel
            key.code == KeyCode.SPACE && (surface != InputSurface.LETTERS || urlMode || emailMode) -> SPACE_GLYPH
            // D-15: the Shift key shows a lock glyph while Caps Lock is engaged.
            key.code == KeyCode.SHIFT && capsLock -> "⇪"
            // D-47 / §49 / D-507 / D-531: the combined key reads "!?#" in its symbol-layer mode (the
            // special-characters-page toggle - the number layer is reserved for genuinely numeric
            // fields, which open it themselves) and the emoji glyph in its emoji mode (the same glyph
            // the §48 extra-row button shows, so the two entry points read as one function); the "off"
            // mode never draws (the key is hidden then).
            key.code == KeyCode.SYMBOL ->
                if (combinedKeyMode == CombinedKeyMode.EMOJI) ExtraRowView.EMOJI_ICON else "!?#"
            // A char key only has case on the letters surface - a symbol/calculator-page character that
            // happens to be a Unicode letter with a case mapping (e.g. π) must not be shown uppercased.
            key.code == KeyCode.CHAR && surface == InputSurface.LETTERS && (shifted || capsLock) && ch != null && ch.isLetter() ->
                upperLabels.get(ch.code) ?: ch.uppercaseChar().toString().also { upperLabels.put(ch.code, it) }
            else -> key.label
        }
    }
    
    private fun dp(value: Float): Float {
        return value * resources.displayMetrics.density
    }
    
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        // D-05 / D-70: release SoundPool's decoded sample and native resources when the view goes away.
        runCatching { soundPool?.release() }
        // D-58: an in-flight page-slide must not keep animating (or later invalidate()) a detached view.
        slideAnimator?.cancel()
    }
    
    companion object {
        
        /** D-694: the line that shows a running mini-LLM. */
        private const val LLM_LINE_WIDTH_DP = 28f
        private const val LLM_LINE_HEIGHT_DP = 2f
        private const val LLM_LINE_BOTTOM_DP = 4f
        private const val LLM_LINE_ALPHA = 190
        
        // D-681: the base row height in dp - the multiplier-free Normal size the height presets scale.
        private const val BASE_ROW_HEIGHT_DP = 54f
        
        // The bottom letter keys that sit directly above the space bar (T-05 ambiguity zone).
        private val BOTTOM_ROW_LETTERS = setOf('c', 'v', 'b', 'n', 'm', 'x')
        
        // D-133: caps how far these keys' own learned centre may drift *downward* (toward the space bar)
        // - the vertical midpoint between a key's own centre and its bottom edge, tighter than D-109's
        // general 0.5 isotropic cap. A considered starting point, not yet device-tuned.
        private const val BOTTOM_ROW_DOWNWARD_OFFSET_FACTOR = 0.25
        
        // D-231: Enter (bottom row, right edge) and Backspace (third row, right edge) sit directly on top
        // of each other - reported drifting into one another the same way the bottom letter row drifted
        // into the space bar (D-109/D-133). Enter is capped upward (toward Backspace), Backspace downward
        // (toward Enter); same considered-starting-point value and reasoning as BOTTOM_ROW_DOWNWARD_OFFSET_FACTOR.
        private const val ENTER_BACKSPACE_OFFSET_FACTOR = 0.25
        
        // D-233: `m` (bottom row, right edge) and Backspace (third row, right edge) sit directly beside
        // each other horizontally - reported drifting into one another the same way Enter/Backspace already
        // did vertically (D-231). `m` is capped rightward (toward Backspace), Backspace leftward (toward
        // `m`); same considered-starting-point value and reasoning as the other two offset-cap constants.
        private const val M_BACKSPACE_OFFSET_FACTOR = 0.25
        
        // D-397: the generic cap for any char key with a genuine row above/below it on the active layout
        // (RowGeometry) that has no tighter, hand-confirmed override of its own above - e.g. the top row's
        // own downward drift into the middle row (reported: `q` reaching far enough down to register as `a`).
        // Deliberately looser than the three device-confirmed 0.25 overrides above (those are each tuned
        // against a specific reported over-drift into a specific neighbour), tighter than D-109's own general
        // 0.5 isotropic cap. A considered starting point, not yet device-tuned, easy to retune later - same
        // precedent as every other threshold constant in this file.
        private const val GENERIC_VERTICAL_OFFSET_FACTOR = 0.3

        // D-649: the generic cap for any char key (letters surface) with a genuine key directly beside
        // it - the horizontal mirror of GENERIC_VERTICAL_OFFSET_FACTOR (D-397), closing the sideways gap
        // the D-233 pair left open for every key except `m`/Backspace: a row's interior letter can now
        // only drift 0.3 of its half-width toward a neighbour instead of 0.5. Same value as its vertical
        // twin, deliberately looser than the three device-confirmed 0.25 overrides, tighter than D-109's
        // general 0.5 isotropic cap. A considered starting point, not yet device-tuned, easy to retune
        // later - same precedent as every other threshold constant in this file.
        private const val GENERIC_HORIZONTAL_OFFSET_FACTOR = 0.3

        // D-656: the letters surface's non-char keys that join the seed set ([seedGeometry]) - every
        // deliberately aimable key except the space bar, which resolves geometrically first (D-27) and
        // needs no model zone. Backspace/Enter were the reported seedless keys; shift, `!?#` and the
        // emoji key join for the same reason plus their own neighbour role: comma/period were seeded
        // all along (CHAR keys), but their D-235-tight seeds lost their outward edges to these
        // neighbours' bare wide-default Gaussians.
        private val SEEDED_FUNCTION_KEYS = listOf(KeyCode.SHIFT, KeyCode.DELETE, KeyCode.SYMBOL, KeyCode.EMOJI, KeyCode.ENTER)
        
        // D-260: the maximum share of a row's own height the space key's touch zone may extend downward
        // into the reclaimable part of the bottom gesture inset (setSpaceTouchExtension()'s own cap,
        // alongside the inset's own actual size) - a considered starting point, not yet device-tuned.
        private const val SPACE_TOUCH_EXTENSION_FACTOR = 0.25f
        
        // D-516/G-09: the G-03 dominance gate's factor (plan §4.1) - a letter-key down-swipe
        // dismisses only when the vertical travel is at least this multiple of the horizontal one,
        // so a glide-shaped stroke never dismisses by "running out downwards". Considered starting
        // point, R3-calibrated.
        private const val GLIDE_DISMISS_DOMINANCE = 2f
        
        // D-516/G-09: the glide trail's fade window (plan §4.4/§8.6: ~0.6-0.8 s, hardcoded - Gboard
        // likewise fades the trail quickly, no switch of its own).
        private const val GLIDE_TRAIL_FADE_MS = 700L
        
        // D-05 / D-70 / D-83 / D-85: key-click sample playback volume (SoundPool's 0f..1f linear range -
        // not dB, so this is a much bigger perceived cut than the number alone suggests) and concurrent
        // stream budget (an accidental rapid multi-touch must not drop/queue clicks awkwardly). History:
        // 0.9 (D-70) -> 0.3 (D-83, confirmed better but still not subtle) -> 0.15 (D-85, halved again).
        // D-06: haptic pulse duration (D-34: long enough to actually be felt - a very short pulse was
        // imperceptible).
        private const val CLICK_VOLUME = 0.15f
        private const val SOUND_MAX_STREAMS = 4
        private const val HAPTIC_DURATION_MS = 40L
        
        // D-396-followup (v2): below API 29 there is no VibrationEffect.EFFECT_TICK (see fireHaptic()'s own
        // comment) - createOneShot() with a short duration/low amplitude is the closest a plain on/off motor
        // pulse can get to the same short, quiet "tick" feel. Both are considered starting points, not yet
        // device-tuned - note D-06/D-34's own older finding (above) that a *very* short pulse could read as
        // imperceptible on that device, so this fallback path specifically deserves its own real check if it
        // is ever exercised on genuinely old (API 26-28) hardware, unlike EFFECT_TICK's own device-tuned,
        // graceful degradation on every device new enough to reach it.
        private const val KEY_PRESS_FALLBACK_DURATION_MS = 15L
        
        // D-396-followup (v1 -> v2): deliberately quiet fixed amplitude (of 1..255), lowered further per the
        // user's own on-device feel-check, so the OS's own 0.6x-1.4x per-level scaling (VibrationScaler)
        // stays in a comfortably subtle range on the API 26-28 fallback path above - a considered starting
        // point, not yet device-tuned; see fireHaptic()'s own comment for the reasoning.
        private const val KEY_PRESS_AMPLITUDE = 30
        
        // D-396-followup (v5): CORRECTION (suggestion-chip acceptance, and since v3 also accepting an L-05
        // alt-char) felt considerably too pronounced at DEFAULT_AMPLITUDE once it started firing for the more
        // frequent alt-char case too - a considered starting point, not yet device-tuned, deliberately still
        // a bit firmer than KEY_PRESS_AMPLITUDE (a rarer, more deliberate action than routine typing).
        private const val CORRECTION_AMPLITUDE = 70
        
        // D-396: the OS's own per-usage vibration-intensity key (0 off - 3 high) - not a named public
        // Settings.System constant, confirmed instead directly against AOSP's VibratorService source
        // (updateVibrationIntensityLocked()), which reads this exact raw key.
        private const val SYSTEM_HAPTIC_INTENSITY_KEY = "haptic_feedback_intensity"
        
        // D-58: the page-change slide - quick enough to stay snappy, slow enough to actually be seen.
        private const val SLIDE_DURATION_MS = 180L
        
        // D-130: the space-bar language-change fade - out then back in, so both halves stay quick.
        private const val LANGUAGE_FADE_DURATION_MS = 260L
        
        // D-502: the space key's language-swipe chevrons (G-01 discovery) - « and », the << and >>
        // ligature glyphs the user chose over single-angle ‹ › for their narrower footprint. Drawn at the
        // spaceSwipeHintPaint size/colour; the 12dp edge inset lives in drawSpaceSwipeHints().
        private const val LANGUAGE_SWIPE_LEFT_GLYPH = "«"
        private const val LANGUAGE_SWIPE_RIGHT_GLYPH = "»"
        
        // D-97: the plain space-bar glyph (U+2423 OPEN BOX) shown on the symbol pages' space keys, which
        // have no language of their own to display.
        private const val SPACE_GLYPH = "␣"
        
        // D-98: the "there's more on long-press" corner indicator for a multi-alternative key with no
        // single corner hint of its own.
        private const val MORE_ALTERNATIVES_GLYPH = "◢"
        
        // D-129 (second pass): the calculator minus key's own sign-flip corner hint - a genuine plus/minus
        // ligature, not the generic "there's a popup" triangle a sign-flip never actually shows.
        private const val SIGN_FLIP_GLYPH = "±"
        
        // D-285: ß (U+00DF) and its own single-character capital ẞ (U+1E9E) - see uppercaseSingleGlyph()'s
        // own KDoc for why this substitution has to be explicit rather than going through String.uppercase().
        private const val SHARP_S = "ß"
        private const val CAPITAL_SHARP_S = "ẞ"
    }
}
