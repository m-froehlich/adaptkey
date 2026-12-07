// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Unit tests for the D-404-followup acronym shape check. */
class AcronymTest {
    
    @Test
    fun `a fully-uppercase word is an acronym`() {
        assertTrue(Acronym.isAcronym("ETF"))
        assertTrue(Acronym.isAcronym("AVD"))
    }
    
    @Test
    fun `a two-letter fully-uppercase word is still an acronym`() {
        assertTrue(Acronym.isAcronym("EU"))
    }
    
    @Test
    fun `a single uppercase letter is not an acronym`() {
        assertFalse(Acronym.isAcronym("E"))
    }
    
    @Test
    fun `an ordinary sentence-start-capitalised word is not an acronym`() {
        assertFalse(Acronym.isAcronym("Hund"))
    }
    
    @Test
    fun `an all-lowercase word is not an acronym`() {
        assertFalse(Acronym.isAcronym("etf"))
    }
    
    @Test
    fun `a word with one embedded capital but not fully uppercase is not an acronym`() {
        // The weaker, coincidental signal hasEmbeddedCapital() uses - a suspected unsplit compound like
        // "MeinAuto" must not be mistaken for an acronym.
        assertFalse(Acronym.isAcronym("MeinAuto"))
    }
    
    @Test
    fun `an empty string is not an acronym`() {
        assertFalse(Acronym.isAcronym(""))
    }
    
    @Test
    fun `D-630 an acronym with a trailing lowercase plural s is acronym-shaped`() {
        // The D-457/D-612 canonical restore needs to recognise a learned entry's own spelling - and an
        // acronym's German +s inflected form ("ETFs", "PKWs", "CDs") is exactly that, carrying German's
        // one lowercase declension ending in front of a full all-caps stem.
        assertTrue(Acronym.isAcronymish("ETF"))
        assertTrue(Acronym.isAcronymish("ETFs"))
        assertTrue(Acronym.isAcronymish("PKWs"))
        assertTrue(Acronym.isAcronymish("CDs"))
    }
    
    @Test
    fun `D-630 ordinary words with a trailing s are not acronym-shaped`() {
        // A sentence-start capitalised ordinary word never passes - its stem is not all-caps; nor does
        // a lowercase typing whose stem is not an acronym ("etfs" itself is a typed spelling, not the
        // entry's own shape - the restore compares the ENTRY's canonical form, not the typing).
        assertFalse(Acronym.isAcronymish("Autos"))
        assertFalse(Acronym.isAcronymish("Etfs"))
        assertFalse(Acronym.isAcronymish("etfs"))
        assertFalse(Acronym.isAcronymish("aus"))
    }
    
    @Test
    fun `D-630 mixed-case typings are not acronym-shaped`() {
        // Deliberately narrower than the restore's own intent: only the +s shape joins the plain
        // all-caps form - a stray mid-word shift stays unrecognized as an entry shape.
        assertFalse(Acronym.isAcronymish("eTF"))
        assertFalse(Acronym.isAcronymish("LlM"))
    }
}
