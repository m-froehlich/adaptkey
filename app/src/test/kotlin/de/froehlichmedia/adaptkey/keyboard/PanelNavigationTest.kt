// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Unit tests for the L-03 panel transition policy.
 */
class PanelNavigationTest {
    
    @Test
    fun `D-531 a tap on the combined key opens the special-characters page from letters`() {
        assertEquals(
            PanelNavigation.Page(InputSurface.SYMBOLS, PanelNavigation.SPECIAL_KEYS_PAGE),
            PanelNavigation.onCombinedKeyTap(InputSurface.LETTERS)
        )
    }
    
    @Test
    fun `a tap from a symbol page falls back to letters (defensive - the key does not exist there)`() {
        assertEquals(PanelNavigation.Page(InputSurface.LETTERS, 1), PanelNavigation.onCombinedKeyTap(InputSurface.SYMBOLS))
        assertEquals(PanelNavigation.Page(InputSurface.LETTERS, 1), PanelNavigation.onCombinedKeyTap(InputSurface.EMOJI))
    }
    
    @Test
    fun `D-531 D-635 a long-press goes straight to the number layer (page 1)`() {
        assertEquals(PanelNavigation.Page(InputSurface.SYMBOLS, 1), PanelNavigation.onSwitchToSymbols())
    }
    
    @Test
    fun `D-507 with the emoji mode the combined key's tap opens the emoji panel`() {
        assertEquals(PanelNavigation.Page(InputSurface.EMOJI, 1), PanelNavigation.onCombinedKeyTap(InputSurface.LETTERS, CombinedKeyMode.EMOJI))
    }
    
    @Test
    fun `D-507 the symbol mode keeps the special-characters toggle, and the off mode falls through to it defensively`() {
        // "off" never dispatches (the key is hidden then); the function stays total regardless.
        assertEquals(
            PanelNavigation.Page(InputSurface.SYMBOLS, PanelNavigation.SPECIAL_KEYS_PAGE),
            PanelNavigation.onCombinedKeyTap(InputSurface.LETTERS, CombinedKeyMode.SYMBOL)
        )
        assertEquals(
            PanelNavigation.Page(InputSurface.SYMBOLS, PanelNavigation.SPECIAL_KEYS_PAGE),
            PanelNavigation.onCombinedKeyTap(InputSurface.LETTERS, CombinedKeyMode.OFF)
        )
    }
    
    @Test
    fun `D-507 CombinedKeyMode fromKey clamps unknown, blank and missing values to the default`() {
        assertEquals(CombinedKeyMode.SYMBOL, CombinedKeyMode.fromKey(null))
        assertEquals(CombinedKeyMode.SYMBOL, CombinedKeyMode.fromKey(""))
        assertEquals(CombinedKeyMode.SYMBOL, CombinedKeyMode.fromKey("garbage"))
        assertEquals(CombinedKeyMode.OFF, CombinedKeyMode.fromKey("off"))
        assertEquals(CombinedKeyMode.SYMBOL, CombinedKeyMode.fromKey(" SYMBOL "))
        assertEquals(CombinedKeyMode.EMOJI, CombinedKeyMode.fromKey("emoji"))
    }
    
    @Test
    fun `D-19 D-635 the swipe cycle is two-part - letters and the special-characters page only`() {
        // Forward: letters -> special page -> wraps back to letters.
        assertEquals(
            PanelNavigation.Page(InputSurface.SYMBOLS, PanelNavigation.SPECIAL_KEYS_PAGE),
            PanelNavigation.swipePage(InputSurface.LETTERS, 1, forward = true)
        )
        assertEquals(PanelNavigation.Page(InputSurface.LETTERS, 1), PanelNavigation.swipePage(InputSurface.SYMBOLS, PanelNavigation.SPECIAL_KEYS_PAGE, forward = true))
        // Backward: the reverse.
        assertEquals(PanelNavigation.Page(InputSurface.LETTERS, 1), PanelNavigation.swipePage(InputSurface.SYMBOLS, PanelNavigation.SPECIAL_KEYS_PAGE, forward = false))
        assertEquals(
            PanelNavigation.Page(InputSurface.SYMBOLS, PanelNavigation.SPECIAL_KEYS_PAGE),
            PanelNavigation.swipePage(InputSurface.LETTERS, 1, forward = false)
        )
    }
    
    @Test
    fun `D-635 the number layer sits outside the cycle - a swipe from it follows its own ABC exit`() {
        // The auto-opened/long-pressed number layer (page 1) normalises to the letter view, its own
        // exit affordance: a forward swipe continues on to the special-characters page, a backward one
        // returns to letters.
        assertEquals(
            PanelNavigation.Page(InputSurface.SYMBOLS, PanelNavigation.SPECIAL_KEYS_PAGE),
            PanelNavigation.swipePage(InputSurface.SYMBOLS, 1, forward = true)
        )
        assertEquals(PanelNavigation.Page(InputSurface.LETTERS, 1), PanelNavigation.swipePage(InputSurface.SYMBOLS, 1, forward = false))
    }
    
    @Test
    fun `D-19 the emoji surface is treated as the letter view in the swipe cycle`() {
        assertEquals(
            PanelNavigation.Page(InputSurface.SYMBOLS, PanelNavigation.SPECIAL_KEYS_PAGE),
            PanelNavigation.swipePage(InputSurface.EMOJI, 1, forward = true)
        )
    }
}
