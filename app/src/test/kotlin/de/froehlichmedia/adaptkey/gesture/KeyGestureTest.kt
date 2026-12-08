// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.gesture

import de.froehlichmedia.adaptkey.keyboard.InputSurface
import de.froehlichmedia.adaptkey.keyboard.KeyCode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Unit tests for the pure swipe-to-action policy (§4 G-01 … G-03).
 */
class KeyGestureTest {
    
    @Test
    fun `a downward swipe dismisses the keyboard from any key`() {
        assertEquals(GestureAction.DISMISS_KEYBOARD, KeyGesture.resolve(KeyCode.CHAR, SwipeDirection.DOWN))
        assertEquals(GestureAction.DISMISS_KEYBOARD, KeyGesture.resolve(KeyCode.SPACE, SwipeDirection.DOWN))
        assertEquals(GestureAction.DISMISS_KEYBOARD, KeyGesture.resolve(KeyCode.DELETE, SwipeDirection.DOWN))
    }
    
    @Test
    fun `swipe left on backspace deletes a word`() {
        assertEquals(GestureAction.DELETE_WORD, KeyGesture.resolve(KeyCode.DELETE, SwipeDirection.LEFT))
    }
    
    @Test
    fun `other swipes on backspace carry no action, except up which opens the settings row`() {
        assertEquals(GestureAction.NONE, KeyGesture.resolve(KeyCode.DELETE, SwipeDirection.RIGHT))
        // §48: an upward swipe is not backspace-specific - it opens the settings row from anywhere.
        assertEquals(GestureAction.OPEN_SETTINGS_ROW, KeyGesture.resolve(KeyCode.DELETE, SwipeDirection.UP))
    }
    
    @Test
    fun `horizontal swipes on the space bar switch language`() {
        assertEquals(GestureAction.LANGUAGE_PREV, KeyGesture.resolve(KeyCode.SPACE, SwipeDirection.LEFT))
        assertEquals(GestureAction.LANGUAGE_NEXT, KeyGesture.resolve(KeyCode.SPACE, SwipeDirection.RIGHT))
    }
    
    @Test
    fun `an upward swipe on the space bar opens the settings row (paragraph 48)`() {
        assertEquals(GestureAction.OPEN_SETTINGS_ROW, KeyGesture.resolve(KeyCode.SPACE, SwipeDirection.UP))
    }
    
    @Test
    fun `D-92 horizontal swipes on the space key only switch language on the letters surface`() {
        assertEquals(
            GestureAction.LANGUAGE_PREV,
            KeyGesture.resolve(KeyCode.SPACE, SwipeDirection.LEFT, InputSurface.LETTERS)
        )
        assertEquals(
            GestureAction.SWITCH_SURFACE_NEXT,
            KeyGesture.resolve(KeyCode.SPACE, SwipeDirection.LEFT, InputSurface.SYMBOLS)
        )
        assertEquals(
            GestureAction.SWITCH_SURFACE_PREV,
            KeyGesture.resolve(KeyCode.SPACE, SwipeDirection.RIGHT, InputSurface.SYMBOLS)
        )
    }
    
    @Test
    fun `D-143 a horizontal swipe on the URL-mode space key switches surface, not language`() {
        assertEquals(
            GestureAction.SWITCH_SURFACE_NEXT,
            KeyGesture.resolve(KeyCode.SPACE, SwipeDirection.LEFT, InputSurface.LETTERS, urlMode = true)
        )
        assertEquals(
            GestureAction.SWITCH_SURFACE_PREV,
            KeyGesture.resolve(KeyCode.SPACE, SwipeDirection.RIGHT, InputSurface.LETTERS, urlMode = true)
        )
        // Confirms the default (urlMode = false) is unaffected - still the ordinary language swipe.
        assertEquals(
            GestureAction.LANGUAGE_PREV,
            KeyGesture.resolve(KeyCode.SPACE, SwipeDirection.LEFT, InputSurface.LETTERS)
        )
    }
    
    @Test
    fun `D-158 a horizontal swipe on the email-mode space key switches surface, not language`() {
        assertEquals(
            GestureAction.SWITCH_SURFACE_NEXT,
            KeyGesture.resolve(KeyCode.SPACE, SwipeDirection.LEFT, InputSurface.LETTERS, emailMode = true)
        )
        assertEquals(
            GestureAction.SWITCH_SURFACE_PREV,
            KeyGesture.resolve(KeyCode.SPACE, SwipeDirection.RIGHT, InputSurface.LETTERS, emailMode = true)
        )
    }
    
    
    @Test
    fun `D-19 and D-91 a horizontal swipe on a letter switches surface`() {
        assertEquals(GestureAction.SWITCH_SURFACE_NEXT, KeyGesture.resolve(KeyCode.CHAR, SwipeDirection.LEFT))
        assertEquals(GestureAction.SWITCH_SURFACE_PREV, KeyGesture.resolve(KeyCode.CHAR, SwipeDirection.RIGHT))
    }
    
    @Test
    fun `an upward swipe on a letter opens the settings row (paragraph 48)`() {
        assertEquals(GestureAction.OPEN_SETTINGS_ROW, KeyGesture.resolve(KeyCode.CHAR, SwipeDirection.UP))
    }
    
    @Test
    fun `a NONE direction never carries an action`() {
        assertEquals(GestureAction.NONE, KeyGesture.resolve(KeyCode.DELETE, SwipeDirection.NONE))
        assertEquals(GestureAction.NONE, KeyGesture.resolve(KeyCode.SPACE, SwipeDirection.NONE))
    }
    
    @Test
    fun `D-635 the combined key's upward swipe is swallowed - no layer switch, no settings row`() {
        // D-635 retired the L-03 layer switch (the long-press is the kept manual route onto the number
        // layer). The §48 exclusion keeps applying to the key in every one of its modes, so the swipe
        // resolves to NONE rather than falling through to the settings row - D-507's "its tap is its
        // whole function" now covers all of them.
        assertEquals(GestureAction.NONE, KeyGesture.resolve(KeyCode.SYMBOL, SwipeDirection.UP))
    }
    
    @Test
    fun `horizontal swipes on the combined key switch surface (D-19 and D-91), NONE carries no action`() {
        assertEquals(GestureAction.SWITCH_SURFACE_NEXT, KeyGesture.resolve(KeyCode.SYMBOL, SwipeDirection.LEFT))
        assertEquals(GestureAction.SWITCH_SURFACE_PREV, KeyGesture.resolve(KeyCode.SYMBOL, SwipeDirection.RIGHT))
        assertEquals(GestureAction.NONE, KeyGesture.resolve(KeyCode.SYMBOL, SwipeDirection.NONE))
    }
    
    @Test
    fun `a downward swipe on the combined key still dismisses the keyboard`() {
        assertEquals(GestureAction.DISMISS_KEYBOARD, KeyGesture.resolve(KeyCode.SYMBOL, SwipeDirection.DOWN))
    }
    
    @Test
    fun `paragraph 48 an upward swipe opens the settings row from any key except the combined key`() {
        assertEquals(GestureAction.OPEN_SETTINGS_ROW, KeyGesture.resolve(KeyCode.CHAR, SwipeDirection.UP))
        assertEquals(GestureAction.OPEN_SETTINGS_ROW, KeyGesture.resolve(KeyCode.SPACE, SwipeDirection.UP))
        assertEquals(GestureAction.OPEN_SETTINGS_ROW, KeyGesture.resolve(KeyCode.DELETE, SwipeDirection.UP))
        // The combined key stays excluded in every mode since D-635: its upward swipe is swallowed
        // outright (its own layer switch retired, its tap is its whole function).
        assertEquals(GestureAction.NONE, KeyGesture.resolve(KeyCode.SYMBOL, SwipeDirection.UP))
    }
    
    @Test
    fun `D-555 the emoji key's gestures are all generic - no action of its own`() {
        // Up reveals the extra row like from any ordinary key (never a layer switch).
        assertEquals(GestureAction.OPEN_SETTINGS_ROW, KeyGesture.resolve(KeyCode.EMOJI, SwipeDirection.UP))
        // Horizontal is the ordinary D-19 surface swipe.
        assertEquals(GestureAction.SWITCH_SURFACE_NEXT, KeyGesture.resolve(KeyCode.EMOJI, SwipeDirection.LEFT))
        assertEquals(GestureAction.SWITCH_SURFACE_PREV, KeyGesture.resolve(KeyCode.EMOJI, SwipeDirection.RIGHT))
        assertEquals(GestureAction.NONE, KeyGesture.resolve(KeyCode.EMOJI, SwipeDirection.NONE))
        // Down dismisses like from everywhere.
        assertEquals(GestureAction.DISMISS_KEYBOARD, KeyGesture.resolve(KeyCode.EMOJI, SwipeDirection.DOWN))
    }
    
    @Test
    fun `D-632 a swipe on period and comma opens the alt popup instantly on the letters surface`() {
        // Every popup direction - left, right and up - opens the popup; the plan's test list pins the
        // up-swipe explicitly ("Aufwisch auf `.` schlägt die Settings-Reihe").
        assertEquals(GestureAction.OPEN_ALT_POPUP, KeyGesture.resolve(KeyCode.CHAR, SwipeDirection.LEFT, char = '.'))
        assertEquals(GestureAction.OPEN_ALT_POPUP, KeyGesture.resolve(KeyCode.CHAR, SwipeDirection.RIGHT, char = '.'))
        assertEquals(GestureAction.OPEN_ALT_POPUP, KeyGesture.resolve(KeyCode.CHAR, SwipeDirection.UP, char = '.'))
        assertEquals(GestureAction.OPEN_ALT_POPUP, KeyGesture.resolve(KeyCode.CHAR, SwipeDirection.LEFT, char = ','))
        assertEquals(GestureAction.OPEN_ALT_POPUP, KeyGesture.resolve(KeyCode.CHAR, SwipeDirection.RIGHT, char = ','))
        assertEquals(GestureAction.OPEN_ALT_POPUP, KeyGesture.resolve(KeyCode.CHAR, SwipeDirection.UP, char = ','))
        // The downward dismissal is the global escape hatch and stays global - exactly these two keys
        // bypass the page swipe and the settings row, never G-03.
        assertEquals(GestureAction.DISMISS_KEYBOARD, KeyGesture.resolve(KeyCode.CHAR, SwipeDirection.DOWN, char = '.'))
        assertEquals(GestureAction.DISMISS_KEYBOARD, KeyGesture.resolve(KeyCode.CHAR, SwipeDirection.DOWN, char = ','))
        // An unclassified direction carries no action, like everywhere else.
        assertEquals(GestureAction.NONE, KeyGesture.resolve(KeyCode.CHAR, SwipeDirection.NONE, char = '.'))
    }
    
    @Test
    fun `D-632 other letter keys, URL mode, email mode and non-letters surfaces keep their old swipes`() {
        // Every other CHAR key keeps the D-19 page swipe / §48 settings row.
        assertEquals(GestureAction.SWITCH_SURFACE_NEXT, KeyGesture.resolve(KeyCode.CHAR, SwipeDirection.LEFT, char = 'a'))
        assertEquals(GestureAction.OPEN_SETTINGS_ROW, KeyGesture.resolve(KeyCode.CHAR, SwipeDirection.UP, char = 'a'))
        // URL/email mode reshapes the letters surface's bottom row: their period key carries the TLD
        // popups with its own mechanics, and the page swipe stays there - the D-143/D-158 shape.
        assertEquals(GestureAction.SWITCH_SURFACE_NEXT, KeyGesture.resolve(KeyCode.CHAR, SwipeDirection.LEFT, urlMode = true, char = '.'))
        assertEquals(GestureAction.OPEN_SETTINGS_ROW, KeyGesture.resolve(KeyCode.CHAR, SwipeDirection.UP, urlMode = true, char = '.'))
        assertEquals(GestureAction.SWITCH_SURFACE_PREV, KeyGesture.resolve(KeyCode.CHAR, SwipeDirection.RIGHT, emailMode = true, char = '.'))
        // A non-letters surface likewise (the D-19 world; the symbol pages carry no period key today,
        // but the gate is the surface, not the layout).
        assertEquals(GestureAction.SWITCH_SURFACE_NEXT, KeyGesture.resolve(KeyCode.CHAR, SwipeDirection.LEFT, InputSurface.SYMBOLS, char = '.'))
        assertEquals(GestureAction.OPEN_SETTINGS_ROW, KeyGesture.resolve(KeyCode.CHAR, SwipeDirection.UP, InputSurface.SYMBOLS, char = ','))
    }
}
