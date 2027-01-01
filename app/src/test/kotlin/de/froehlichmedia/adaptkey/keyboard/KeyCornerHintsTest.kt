// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Unit tests for the corner alt-hint glyph draw gate. */
class KeyCornerHintsTest {
    
    @Test
    fun `corners are drawn on ordinary keys while the setting is on`() {
        assertTrue(KeyCornerHints.visible(KeyCode.CHAR, showAltHints = true))
        assertTrue(KeyCornerHints.visible(KeyCode.SPACE, showAltHints = true))
    }
    
    @Test
    fun `the setting off hides every key's corners`() {
        for (code in KeyCode.values()) {
            assertFalse(KeyCornerHints.visible(code, showAltHints = false), code.name)
        }
    }
    
    @Test
    fun `the combined symbol key never shows a corner`() {
        assertFalse(KeyCornerHints.visible(KeyCode.SYMBOL, showAltHints = true))
    }
    
    @Test
    fun `D-727 a letter with a left corner shows no triangle beside it`() {
        fun key(char: Char, leftHint: String?) =
            Key(label = char.toString(), code = KeyCode.CHAR, char = char, leftHint = leftHint, alternatives = listOf("a", "b"))
        
        assertFalse(KeyCornerHints.showsMoreTriangle(key('m', ")")))
        assertTrue(KeyCornerHints.showsMoreTriangle(key('/', "?")))
        assertTrue(KeyCornerHints.showsMoreTriangle(key(',', null)))
        assertFalse(KeyCornerHints.showsMoreTriangle(key(',', null).copy(alternatives = emptyList())))
    }
}
