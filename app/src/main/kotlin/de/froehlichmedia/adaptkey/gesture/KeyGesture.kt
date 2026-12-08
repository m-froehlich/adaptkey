// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.gesture

import de.froehlichmedia.adaptkey.keyboard.InputSurface
import de.froehlichmedia.adaptkey.keyboard.KeyCode

/**
 * Pure policy mapping a swipe (the key it started on, plus its [SwipeDirection]) onto a
 * [GestureAction] (§4 G-01 … G-03, §48's upward-swipe settings row, D-632's instant alt-popup swipe
 * on the period/comma keys; the L-03 upward layer switch on the combined emoji / ?123 key retired
 * with D-635).
 *
 * A downward swipe dismisses the keyboard regardless of the key underneath (G-03); an upward swipe
 * reveals the settings row regardless of the key underneath too (§48), with two exceptions ranked
 * before it: the letters surface's period/comma keys, whose swipe opens their alt popup immediately
 * (D-632 - the one per-key override, exactly like the Space language swipe is), and the combined key,
 * whose upward swipe stays swallowed - D-635 retired its layer switch (the user kept the long-press
 * instead), so the key's tap is its whole function, D-507's reasoning now in every of its modes. A
 * horizontal swipe is key-specific: left on backspace deletes a word (G-02), left / right on the space
 * bar switches language (G-01) - but only on the letters surface, and not while D-143's URL mode is
 * active there either (D-92 / D-143: the smaller space keys on the symbol pages, and the narrower
 * URL-mode space key, have no language of their own to switch, so a horizontal swipe there is an
 * ordinary surface swipe like everywhere else). A horizontal swipe anywhere else on the key field
 * switches the surface/page (D-19 - since D-635 between the letters page and the special-characters
 * page only). Everything else carries no gesture and resolves to [GestureAction.NONE], leaving the
 * touch to be handled as a tap.
 */
object KeyGesture {
    
    /**
     * D-632: whether a swipe starting on the [keyCode]/[char] key is one of the instant alt-popup
     * swipes - the letters surface's period/comma keys only, and not while URL/email mode reshapes
     * that surface's bottom row (their period keys carry the TLD popups with their own mechanics,
     * and the page swipe stays there exactly like G-01's language swipe stays off in these modes).
     * Shared by [resolve]'s own rule and [SwipeThreshold]'s per-key travel class, so the policy and
     * the threshold can never disagree about which keys the feature covers.
     *
     * @param keyCode the functional category of the key the swipe started on (T-01 contact point)
     * @param char the key's character, or null for control keys
     * @param surface the surface the swipe happened on
     * @param urlMode D-143: true while a URL-mode field is focused
     * @param emailMode D-158: true while an email-mode field is focused
     */
    fun isAltPopupSwipeKey(
        keyCode: KeyCode,
        char: Char?,
        surface: InputSurface,
        urlMode: Boolean,
        emailMode: Boolean
    ): Boolean {
        return keyCode == KeyCode.CHAR && (char == '.' || char == ',') &&
            surface == InputSurface.LETTERS && !urlMode && !emailMode
    }
    
    /**
     * Resolves a swipe into its action.
     *
     * @param keyCode the functional category of the key the swipe started on (T-01 contact point)
     * @param direction the recognised swipe direction
     * @param surface the surface the swipe happened on; defaults to [InputSurface.LETTERS], since G-01's
     *        language swipe only applies there (D-92)
     * @param urlMode D-143: true while a URL-mode field is focused - suppresses G-01's language swipe on
     *        the (narrower, letters-surface) URL-mode space key the same way a non-letters surface already
     *        does; defaults to false
     * @param emailMode D-158: true while an email-mode field is focused - suppresses G-01's language swipe
     *        on the (narrower, letters-surface) email-mode space key, identical reasoning to [urlMode];
     *        defaults to false
     * @param char D-632: the key's own character, distinguishing the letters surface's period/comma keys
     *        (whose swipe opens their alt popup) from every other [KeyCode.CHAR] key; defaults to null,
     *        i.e. no character - every pre-D-632 call site keeps compiling untouched
     * @return the mapped action, or [GestureAction.NONE] when the swipe has no meaning here
     */
    fun resolve(
        keyCode: KeyCode,
        direction: SwipeDirection,
        surface: InputSurface = InputSurface.LETTERS,
        urlMode: Boolean = false,
        emailMode: Boolean = false,
        char: Char? = null
    ): GestureAction {
        // G-03: a downward swipe dismisses the keyboard from anywhere (§48: AdaptKeyService.handleSwipe()
        // re-routes this to closing the settings row first when it is open, before it ever reaches here -
        // this resolver has no row-open state to gate on, so it always reports the plain dismiss).
        if (direction == SwipeDirection.DOWN) {
            return GestureAction.DISMISS_KEYBOARD
        }
        // D-632: a swipe on the letters surface's period/comma keys opens their alt popup immediately -
        // exactly these two keys bypass the D-19 page swipe AND the §48 settings row (an upward swipe on
        // `.` beats the extra row, per the plan's own test list). The rule deliberately sits BEHIND the
        // DOWN check above: the downward dismissal is the global escape hatch and stays global. URL/email
        // mode stays untouched (shared predicate above), as does every non-letters surface - and an
        // unclassified NONE direction carries no action here just like everywhere else.
        if (direction != SwipeDirection.NONE && isAltPopupSwipeKey(keyCode, char, surface, urlMode, emailMode)) {
            return GestureAction.OPEN_ALT_POPUP
        }
        // §48: an upward swipe reveals the settings row from anywhere, mirroring G-03 above - except the
        // combined emoji/?123 key, whose upward swipe stays swallowed: D-635 retired the L-03 layer
        // switch (the long-press is the kept manual route onto the number layer), and the D-507
        // reasoning - the key's tap is its whole function, no second hidden gesture - now covers every
        // one of its modes.
        if (direction == SwipeDirection.UP && keyCode != KeyCode.SYMBOL) {
            return GestureAction.OPEN_SETTINGS_ROW
        }
        return when (keyCode) {
            // G-02: swipe left on backspace deletes the whole previous word (right is not a surface swipe
            // here, to keep the backspace key unambiguous).
            KeyCode.DELETE -> if (direction == SwipeDirection.LEFT) GestureAction.DELETE_WORD else GestureAction.NONE
            // G-01: swipe left / right on the letters surface's space bar switches the input language
            // (never a surface swipe there). D-92: on any other surface, the space key has no language of
            // its own, so it falls through to an ordinary surface swipe (D-19) like every other key there -
            // D-143 / D-158: the URL-mode / email-mode space key is the same case, even though it stays
            // on the letters surface.
            KeyCode.SPACE -> if (surface == InputSurface.LETTERS && !urlMode && !emailMode) {
                when (direction) {
                    SwipeDirection.LEFT -> GestureAction.LANGUAGE_PREV
                    SwipeDirection.RIGHT -> GestureAction.LANGUAGE_NEXT
                    else -> GestureAction.NONE
                }
            } else {
                surfaceSwipe(direction)
            }
            
            // L-03/D-635: the combined emoji/?123 key has no vertical gesture of its own any more - the
            // up-swipe's layer switch retired with the two-part cycle; a horizontal swipe there is an
            // ordinary surface swipe (D-19).
            KeyCode.SYMBOL -> surfaceSwipe(direction)
            
            // D-19: left / right anywhere else on the key field switches the surface/page.
            else -> surfaceSwipe(direction)
        }
    }
    
    /**
     * Maps a horizontal swipe on an ordinary field key to a surface/page switch (D-19); a non-horizontal
     * direction carries no surface action.
     *
     * D-91: a **left** swipe advances forward through the letters → symbols-page-1 → symbols-page-2 cycle,
     * and **right** goes back - reversed from the original D-19 mapping per user request.
     *
     * @param direction the recognised swipe direction
     * @return the surface-switch action, or [GestureAction.NONE]
     */
    private fun surfaceSwipe(direction: SwipeDirection): GestureAction {
        return when (direction) {
            SwipeDirection.LEFT -> GestureAction.SWITCH_SURFACE_NEXT
            SwipeDirection.RIGHT -> GestureAction.SWITCH_SURFACE_PREV
            else -> GestureAction.NONE
        }
    }
}
