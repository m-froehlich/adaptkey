// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Locale

/**
 * Unit tests for the Greek key map (full Greek input): row structure, tonos accents as long-press
 * secondaries, and the shared control / bottom row.
 */
class GreekLayoutTest {
    
    private fun List<Key>.byChar(c: Char): Key {
        return first { it.char == c }
    }
    
    @Test
    fun `default layout has five rows`() {
        assertEquals(5, GreekLayout.rows().size)
    }
    
    @Test
    fun `hiding the number row drops the top row`() {
        val rows = GreekLayout.rows(showNumberRow = false)
        
        assertEquals(4, rows.size)
        assertEquals('ς', rows.first().first().char)
    }
    
    @Test
    fun `the three letter rows carry the standard Greek alphabet`() {
        val rows = GreekLayout.rows(showNumberRow = false)
        
        assertEquals("ςερτυθιοπ", rows[0].joinToString("") { it.char.toString() })
        assertEquals("ασδφγηξκλ", rows[1].filter { it.code == KeyCode.CHAR }.joinToString("") { it.char.toString() })
        assertEquals("ζχψωβνμ", rows[2].filter { it.code == KeyCode.CHAR }.joinToString("") { it.char.toString() })
    }
    
    @Test
    fun `stressed vowels carry their tonos form as a long-press secondary`() {
        val rows = GreekLayout.rows()
        
        assertEquals("ά", KeyboardLayout.longPressSymbol(rows[2].byChar('α')))
        assertEquals("έ", KeyboardLayout.longPressSymbol(rows[1].byChar('ε')))
        assertEquals("ώ", KeyboardLayout.longPressSymbol(rows[3].byChar('ω')))
    }
    
    @Test
    fun `iota and upsilon offer both tonos and diaeresis in the long-press popup`() {
        val topRow = GreekLayout.rows()[1]
        
        assertEquals(listOf("ί", "ϊ"), topRow.byChar('ι').alternatives)
        assertEquals(listOf("ύ", "ϋ"), topRow.byChar('υ').alternatives)
        // A vowel without a diaeresis keeps a single tonos secondary (no multi-alternative popup).
        assertTrue(topRow.byChar('ε').alternatives.isEmpty())
    }
    
    @Test
    fun `consonants have no accent secondary`() {
        val rows = GreekLayout.rows()
        
        assertNull(KeyboardLayout.longPressSymbol(rows[2].byChar('σ')))
        assertTrue(GreekLayout.ACCENTS['β'] == null)
    }
    
    @Test
    fun `an accented vowel is a letter, so its long-press has an action`() {
        val alpha = GreekLayout.rows()[2].byChar('α')
        
        assertTrue(KeyboardLayout.hasLongPressAction(alpha))
        assertTrue(GreekLayout.ACCENTS['α']!!.all { it.isLetter() })
    }
    
    @Test
    fun `the bottom row mirrors the Latin layout controls`() {
        val bottomRow = GreekLayout.rows().last()
        
        assertEquals(KeyCode.SYMBOL, bottomRow[0].code)
        assertEquals(KeyCode.SPACE, bottomRow[2].code)
        assertEquals(KeyCode.ENTER, bottomRow[4].code)
        assertEquals(',', bottomRow.byChar(',').char)
        assertEquals('.', bottomRow.byChar('.').char)
    }
    
    @Test
    fun `custom proportions flow into the Greek layout, the space weight stays pinned`() {
        val bottomRow = GreekLayout.rows(KeyProportions(commaWeight = 2f)).last()
        
        assertEquals(2f, bottomRow.byChar(',').weight, 1e-4f)
        // D-638: the space key reads the pinned constant.
        assertEquals(KeyProportions.SPACE_WEIGHT, bottomRow[2].weight, 1e-4f)
    }
    
    @Test
    fun `D-511 the Greek number row shares the reform's dual-corner shared row`() {
        val numberRow = GreekLayout.rows().first()
        
        assertEquals(10, numberRow.size)
        assertEquals('1', numberRow.first().char)
        assertEquals("!", numberRow.byChar('1').hint)
        assertEquals("~", numberRow.byChar('1').leftHint)
        assertEquals(listOf("!", "@", "#", "$", "%", "^", "&", "*", "(", ")"), numberRow.map { it.hint })
    }
    
    @Test
    fun `D-105 D-511 the Greek number row rides the reformed popup orders`() {
        val numberRow = GreekLayout.rows().first()
        
        assertEquals(listOf("~", "¹", "!"), numberRow.byChar('1').alternatives)
        assertEquals(listOf("=", "⁰", "]", "}", ">", ")"), numberRow.byChar('0').alternatives)
        // D-498: the backslash rides along on the shared number-row builder, all layouts alike - now with
        // the middle division sign ahead of it and the ampersand as the release default.
        assertEquals(listOf("/", "÷", "\\", "⁷", "&"), numberRow.byChar('7').alternatives)
    }
    
    @Test
    fun `D-143 urlMode gives the Greek layout the same URL bottom row as the Latin layout`() {
        val greekRow = GreekLayout.rows(urlMode = true, locale = Locale.GERMANY).last()
        val latinRow = KeyboardLayout.rows(urlMode = true, locale = Locale.GERMANY).last()
        
        assertEquals(latinRow, greekRow)
    }
    
    @Test
    fun `D-143 without urlMode the Greek bottom row is unaffected`() {
        assertEquals(GreekLayout.rows().last(), GreekLayout.rows(locale = Locale.US).last())
    }
    
    @Test
    fun `D-158 emailMode gives the Greek layout the same email bottom row as the Latin layout`() {
        val greekRow = GreekLayout.rows(emailMode = true, locale = Locale.GERMANY).last()
        val latinRow = KeyboardLayout.rows(emailMode = true, locale = Locale.GERMANY).last()
        
        assertEquals(latinRow, greekRow)
    }
    
    @Test
    fun `D-555 the emoji key rides the Greek bottom row when enabled and is absent by default`() {
        val bottomRow = GreekLayout.rows(showEmojiKey = true).last()
        
        assertEquals(KeyCode.EMOJI, bottomRow[1].code)
        assertTrue(GreekLayout.rows().last().none { it.code == KeyCode.EMOJI })
    }
}
