// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for the letters a language writes for the same sound (D-724).
 */
class SoundAlikeLettersTest {
    
    private val letters = SoundAlikeLetters("ck", "zc")
    
    @Test
    fun `a pair works in both directions`() {
        assertTrue(letters.soundAlike('c', 'k'))
        assertTrue(letters.soundAlike('k', 'c'))
        assertFalse(letters.soundAlike('k', 'z'))
        assertFalse(letters.soundAlike('c', 'c'))
    }
    
    @Test
    fun `a letter may belong to several pairs`() {
        assertEquals(setOf('k', 'z'), letters.partnersOf('c'))
        assertEquals(setOf('c'), letters.partnersOf('k'))
        assertEquals(emptySet<Char>(), letters.partnersOf('a'))
    }
    
    @Test
    fun `words are searched for letters of a pair`() {
        assertTrue(letters.occursIn("fiskus"))
        assertFalse(letters.occursIn("haus"))
        assertFalse(SoundAlikeLetters.NONE.occursIn("fiskus"))
    }
    
    @Test
    fun `only two different letters are a pair`() {
        assertThrows(IllegalArgumentException::class.java) { SoundAlikeLetters("c") }
        assertThrows(IllegalArgumentException::class.java) { SoundAlikeLetters("sch") }
        assertThrows(IllegalArgumentException::class.java) { SoundAlikeLetters("cc") }
    }
}
