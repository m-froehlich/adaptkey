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
 * - The **per-key swipes** (D-631/D-632): the [perKeySwipeThresholdPx] base in the same 44 dp world as
 *   the direction-detection floor, scaled by the D-508 field-gesture percentage. Two swipes share the
 *   class - the word delete (G-02, [KeyCode.DELETE] horizontal, D-631) and the instant alt-popup swipe
 *   on the letters surface's period/comma keys (D-632, any direction but down, same
 *   [KeyGesture.isAltPopupSwipeKey] predicate as the policy itself). A per-key swipe measured at the
 *   three-key-width field distance was design-error suspect and device-confirmed unreachable: the
 *   finger would have to cross roughly a third of the keyboard for a gesture whose key sits at the
 *   very edge - the D-632 swipe wants to be even faster than that ("ohne Verzögerung"). The touch-slop
 *   and D-380 smear tolerances stay untouched - a sub-distance drift still classifies as nothing (and
 *   the classify floor below means a user scaling under 100% never gets an accidental delete from it).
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
     * [perKeySwipeThresholdPx]'s 44 dp world (it classifies with the space base), so a
     * below-floor required distance can never make a gesture easier to recognise than the floor -
     * the per-key class rides that floor at its 100% D-508 scale, exactly as intended.
     *
     * @param keyCode the functional category of the key the swipe started on (T-01 contact point)
     * @param direction the classified swipe direction (never [SwipeDirection.NONE] here)
     * @param keyboardWidthPx the measured keyboard width; 0 before the first layout pass, where the
     *        fixed field base is used instead of the three-key-width distance (the view's own fallback)
     * @param fieldSwipeThresholdPx the fixed field-gesture base (110 dp in the view)
     * @param spaceSwipeThresholdPx the fixed space-bar base (44 dp in the view)
     * @param perKeySwipeThresholdPx D-631/D-632: the fixed per-key swipe base (44 dp in the view)
     * @param fieldSwipeScaleFactor the D-508 field-gesture scale (1 = 100%)
     * @param spaceSwipeScaleFactor the D-508 language-swipe scale (1 = 100%)
     * @param char D-632: the key's own character, recognising the letters surface's period/comma keys;
     *        defaults to null, i.e. no character
     * @param surface D-632: the surface the swipe happened on (the alt-popup swipe is a letters-surface
     *        feature); defaults to [de.froehlichmedia.adaptkey.keyboard.InputSurface.LETTERS]
     * @param urlMode D-143: true while a URL-mode field is focused; defaults to false
     * @param emailMode D-158: true while an email-mode field is focused; defaults to false
     * @return the required travel in pixels
     */
    fun requiredTravelPx(
        keyCode: KeyCode,
        direction: SwipeDirection,
        keyboardWidthPx: Int,
        fieldSwipeThresholdPx: Float,
        spaceSwipeThresholdPx: Float,
        perKeySwipeThresholdPx: Float,
        fieldSwipeScaleFactor: Float,
        spaceSwipeScaleFactor: Float,
        char: Char? = null,
        surface: de.froehlichmedia.adaptkey.keyboard.InputSurface = de.froehlichmedia.adaptkey.keyboard.InputSurface.LETTERS,
        urlMode: Boolean = false,
        emailMode: Boolean = false
    ): Float {
        val horizontal = direction == SwipeDirection.LEFT || direction == SwipeDirection.RIGHT
        val isLanguageSwipe = keyCode == KeyCode.SPACE && horizontal
        // D-632: the period/comma instant alt-popup swipe rides the same per-key class in every
        // direction but down - the downward dismissal keeps its field distance (G-03 untouched; resolve()
        // checks DOWN before its own rule, this selector has no such early exit), and the predicate keeps
        // URL/email mode and every non-letters surface in their ordinary classes.
        val isAltPopupSwipe = direction != SwipeDirection.DOWN &&
            KeyGesture.isAltPopupSwipeKey(keyCode, char, surface, urlMode, emailMode)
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
            // D-631/D-632: the per-key swipes travel in the small per-key class - measured at the field
            // distance they were unreachable / far too slow (see the class KDoc).
            (horizontal && keyCode == KeyCode.DELETE) || isAltPopupSwipe -> perKeySwipeThresholdPx * fieldSwipeScaleFactor
            horizontal -> fieldRequired * PAGE_SWIPE_FACTOR * fieldSwipeScaleFactor
            else -> fieldRequired * fieldSwipeScaleFactor
        }
    }
}
