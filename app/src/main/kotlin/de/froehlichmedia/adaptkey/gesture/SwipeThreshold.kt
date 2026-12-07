// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.gesture

import de.froehlichmedia.adaptkey.keyboard.KeyCode

/**
 * Pure per-gesture swipe-travel requirement (§4 / D-20 / D-35): given the key a swipe started on and
 * its [SwipeDirection], how far the dominant-axis travel must clear before the release may classify as
 * that gesture. Extracted verbatim from the view's own `when` so the calibrated shape stays unit-pinned
 * ([AdaptKeyboardView] remains the project's untested Android-glue layer).
 *
 * Four classes live here:
 *
 * - The **space-bar language swipe** (G-01, [KeyCode.SPACE] horizontal): the small
 *   [spaceSwipeThresholdPx] base hardened by [SPACE_SWIPE_FACTOR] (D-57: +15%), scaled by the D-508
 *   language-swipe percentage.
 * - The **word-delete swipe** (G-02, [KeyCode.DELETE] horizontal, D-631): the [wordDeleteSwipeThresholdPx]
 *   base in the same 44 dp world as the direction-detection floor, scaled by the D-508 field-gesture
 *   percentage. A per-key swipe measured at the three-key-width field distance was design-error
 *   suspect and device-confirmed unreachable: the finger would have to cross roughly a third of the
 *   keyboard for a gesture whose key sits at the very edge. The touch-slop and D-380 smear tolerances
 *   stay untouched - a sub-distance drift still classifies as nothing (and the classify floor below
 *   means a user scaling under 100% never gets an accidental delete from it).
 * - The **horizontal page swipe** (D-19, every other key horizontal): the three-key-width field
 *   distance (D-46; a key width is a tenth of the keyboard width, the top row holding ten keys) -
 *   `max(fieldSwipeThresholdPx, 3 × width/10)` - trimmed by [PAGE_SWIPE_FACTOR] (D-57: -15%), scaled
 *   by the D-508 field percentage.
 * - The **vertical field gestures** (G-03 dismiss-down, §48 up-to-settings, L-03 up-to-symbols): the
 *   plain three-key-width field distance (D-57 left these untouched), scaled by the D-508 field
 *   percentage.
 *
 * Pure by design (no Android types): the caller feeds the measured keyboard width and the
 * dp-resolved base distances; unit-tested directly, same shape as [SwipeGesture] and
 * [TouchSequenceTracker].
 */
object SwipeThreshold {
    
    /**
     * D-57: the horizontal page swipe was a touch too wide - shorten it by 15%. The space-bar language
     * swipe, still too easy to trigger by accident, is made 15% harder in [SPACE_SWIPE_FACTOR].
     */
    const val PAGE_SWIPE_FACTOR = 0.85f
    
    /** D-57: the space-bar language swipe's own hardening - see [PAGE_SWIPE_FACTOR]. */
    const val SPACE_SWIPE_FACTOR = 1.15f
    
    /**
     * The travel [direction] from [keyCode] must clear on its dominant axis before it classifies.
     *
     * The caller's [SwipeGesture.classify] step already floors every direction at
     * [wordDeleteSwipeThresholdPx]'s 44 dp world (it classifies with the space base), so a
     * below-floor required distance can never make a gesture easier to recognise than the floor -
     * the word-delete class rides that floor at its 100% D-508 scale, exactly as intended.
     *
     * @param keyCode the functional category of the key the swipe started on (T-01 contact point)
     * @param direction the classified swipe direction (never [SwipeDirection.NONE] here)
     * @param keyboardWidthPx the measured keyboard width; 0 before the first layout pass, where the
     *        fixed field base is used instead of the three-key-width distance (the view's own fallback)
     * @param fieldSwipeThresholdPx the fixed field-gesture base (110 dp in the view)
     * @param spaceSwipeThresholdPx the fixed space-bar base (44 dp in the view)
     * @param wordDeleteSwipeThresholdPx D-631: the fixed word-delete base (44 dp in the view)
     * @param fieldSwipeScaleFactor the D-508 field-gesture scale (1 = 100%)
     * @param spaceSwipeScaleFactor the D-508 language-swipe scale (1 = 100%)
     * @return the required travel in pixels
     */
    fun requiredTravelPx(
        keyCode: KeyCode,
        direction: SwipeDirection,
        keyboardWidthPx: Int,
        fieldSwipeThresholdPx: Float,
        spaceSwipeThresholdPx: Float,
        wordDeleteSwipeThresholdPx: Float,
        fieldSwipeScaleFactor: Float,
        spaceSwipeScaleFactor: Float
    ): Float {
        val horizontal = direction == SwipeDirection.LEFT || direction == SwipeDirection.RIGHT
        val isLanguageSwipe = keyCode == KeyCode.SPACE && horizontal
        // D-46: a field swipe must travel roughly three key-widths before it counts, so a short drift no
        // longer flips the page. A key-width is a tenth of the keyboard width (the top row holds ten keys);
        // fall back to the fixed distance until the view has been measured.
        val fieldRequired = if (keyboardWidthPx > 0) {
            maxOf(fieldSwipeThresholdPx, 3f * (keyboardWidthPx / 10f))
        } else {
            fieldSwipeThresholdPx
        }
        // D-508: both bases are additionally scaled by their user-facing percentage settings, applied to
        // the whole per-gesture requirement (key-width fallback and D-57 factors included), so the
        // calibrated shape survives scaling unchanged.
        return when {
            isLanguageSwipe -> spaceSwipeThresholdPx * SPACE_SWIPE_FACTOR * spaceSwipeScaleFactor
            // D-631: the word-delete swipe travels in the small per-key class - measured at the field
            // distance it was unreachable (see the class KDoc).
            horizontal && keyCode == KeyCode.DELETE -> wordDeleteSwipeThresholdPx * fieldSwipeScaleFactor
            horizontal -> fieldRequired * PAGE_SWIPE_FACTOR * fieldSwipeScaleFactor
            else -> fieldRequired * fieldSwipeScaleFactor
        }
    }
}
