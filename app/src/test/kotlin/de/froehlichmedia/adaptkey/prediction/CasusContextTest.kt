// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** D-694: which text the mini-LLM reads. */
class CasusContextTest {
    
    @Test
    fun `only the current line counts, without the trailing space`() {
        assertEquals("\nmit dem", CasusContext.of("Liebe Grüße\nmit dem "))
        assertEquals("\nHallo Anna, mit dem", CasusContext.of("Hallo Anna, mit dem"))
    }
    
    @Test
    fun `an empty line and a new sentence give no context`() {
        assertNull(CasusContext.of(""))
        assertNull(CasusContext.of("Hallo\n"))
        assertNull(CasusContext.of("Das war gut. "))
        assertNull(CasusContext.of("- "))
    }
    
    @Test
    fun `the start of a long paragraph stays put while a sentence is typed`() {
        val paragraph = "Das ist ein Satz mit einigen Wörtern. ".repeat(12)
        val starts = "Wir fahren morgen mit den Kindern in den Zoo und danach zu den Großeltern".split(' ')
            .runningReduce { a, b -> "$a $b" }.map { checkNotNull(CasusContext.of((paragraph + it).takeLast(CasusContext.LOOKBACK))) }
        assertTrue(starts.map { it.take(30) }.distinct().size <= 3, starts.joinToString("\n"))
        assertTrue(starts.all { it.startsWith("\nDas ist ein") && it.length <= 202 })
    }
    
    @Test
    fun `without a sentence start the half word at the edge is dropped`() {
        val text = checkNotNull(CasusContext.of("abcdefg ".repeat(50).takeLast(CasusContext.LOOKBACK - 3) + "mit"))
        assertTrue(text.startsWith("\nabcdefg ") && text.endsWith(" mit"))
    }
    
    @Test
    fun `the same place is recognised from less text`() {
        val text = "\nWir fahren morgen mit den Kindern in den"
        assertTrue(CasusContext.isSamePlace(text, "gen mit den Kindern in den "))
        assertTrue(CasusContext.isSamePlace("\nin den", "in den "))
        assertTrue(CasusContext.isSamePlace("\nin den", "Hallo\nin den "))
        assertFalse(CasusContext.isSamePlace(text, "in den "))
        assertFalse(CasusContext.isSamePlace(text, "Hallo\nin den "))
        assertFalse(CasusContext.isSamePlace(text, "Wir fahren morgen mit den Kindern in die "))
    }
}
