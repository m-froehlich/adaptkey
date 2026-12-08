// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Unit tests for the corner long-press glyph draw gate. */
class KeyCornerHintsTest {
    
    @Test
    fun `corners are drawn on ordinary keys while the setting is on`() {
        assertTrue(KeyCornerHints.visible(KeyCode.CHAR, showKeyHints = true))
        assertTrue(KeyCornerHints.visible(KeyCode.SPACE, showKeyHints = true))
    }
    
    @Test
    fun `the setting off hides every key's corners`() {
        for (code in KeyCode.values()) {
            assertFalse(KeyCornerHints.visible(code, showKeyHints = false), code.name)
        }
    }
    
    @Test
    fun `the combined symbol key never shows a corner`() {
        assertFalse(KeyCornerHints.visible(KeyCode.SYMBOL, showKeyHints = true))
    }
}
