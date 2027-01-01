// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

import de.froehlichmedia.adaptkey.touch.OffsetModel
import de.froehlichmedia.adaptkey.touch.TapPoint
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for the pure D-39 raw-coordinate per-character correction.
 */
class RawCoordinateCorrectionTest {
    
    // 'a' and 'b' sit almost on top of each other (an ambiguous pair); 'x' sits far away, unambiguous.
    private val a = OffsetModel.Candidate("c:a", centerX = 0f, centerY = 0f, halfWidth = 10f, halfHeight = 10f)
    private val b = OffsetModel.Candidate("c:b", centerX = 5f, centerY = 0f, halfWidth = 10f, halfHeight = 10f)
    private val x = OffsetModel.Candidate("c:x", centerX = 100f, centerY = 0f, halfWidth = 10f, halfHeight = 10f)
    private val candidates = listOf(a, b, x)
    
    @Test
    fun `an ambiguous tap proposes the runner-up key, ranked ahead of an unambiguous one`() {
        // Position 0: typed "a", but the tap (x=3) is actually closer to "b" - a genuinely ambiguous pair.
        // Position 1: typed "x" dead-centre - completely unambiguous, its runner-up is a poor fit.
        val taps = listOf(TapPoint(3f, 0f), TapPoint(100f, 0f))
        
        val respellings = RawCoordinateCorrection.respellings("ax", taps, candidates, OffsetModel())
        
        assertEquals(listOf("bx", "ab"), respellings.map { it.word })
    }
    
    @Test
    fun `D-473 - a tap closer to the alternative than the resolved key yields a non-negative gap`() {
        // Position 0's tap (x=3) sits closer to "b" (distance 2) than to "a" (distance 3, the resolved key) -
        // the touch model's own top pick already disagrees with what was resolved.
        val taps = listOf(TapPoint(3f, 0f), TapPoint(100f, 0f))
        
        val gap = RawCoordinateCorrection.respellings("ax", taps, candidates, OffsetModel()).first().gap
        
        assertTrue(gap >= 0.0)
    }
    
    @Test
    fun `D-473 - a tap dead-centre on the resolved key yields a negative gap`() {
        // Position 0's tap sits exactly on "a" - the resolved key is unambiguously the best match, the
        // runner-up "b" (distance 5) is merely plausible, not competitive.
        val taps = listOf(TapPoint(0f, 0f), TapPoint(100f, 0f))
        
        val gap = RawCoordinateCorrection.respellings("ax", taps, candidates, OffsetModel()).first().gap
        
        assertTrue(gap < 0.0)
    }
    
    @Test
    fun `D-039-followup - a protected known word is never replaced, even on strong touch evidence`() {
        val match = RawCoordinateCorrection.Respelling("och", 0.11)
        
        assertFalse(RawCoordinateCorrection.mayApply(match, typedIsProtected = true, prefixShiftsAway = false, autoApplyThreshold = 0.75))
    }
    
    @Test
    fun `D-039-followup - known words and real inflected forms are protected, unless the candidate is far more frequent`() {
        val provider = object : SuggestionProvider {
            override fun suggestionsFor(input: String, previousWord: String?, previousPreviousWord: String?, includeExpensiveFallbacks: Boolean, bundledOnly: Boolean, isCancelled: () -> Boolean): List<Suggestion> = emptyList()
            override fun frequencyOf(word: String): Long = 0L
            override fun autocorrectFor(input: String, previousWord: String?, bundledOnly: Boolean): String? = null
            override fun isKnownWord(word: String): Boolean = word == "ich" || word == "due"
            override fun shouldOverrideKnownWord(word: String, candidate: String): Boolean = word == "due"
            override fun isUsualForm(word: String): Boolean = word == "gestelzt"
        }
        
        assertTrue(RawCoordinateCorrection.isProtected("ich", "och", provider))
        assertTrue(RawCoordinateCorrection.isProtected("gestelzt", "gestellt", provider))
        assertFalse(RawCoordinateCorrection.isProtected("due", "die", provider))
        assertFalse(RawCoordinateCorrection.isProtected("ivh", "ich", provider))
        // D-722
        assertTrue(RawCoordinateCorrection.isProtected("FSA", "GSA", provider))
        assertFalse(RawCoordinateCorrection.isProtected("Ivh", "Ich", provider))
    }
    
    @Test
    fun `D-473 - strong touch evidence on an unprotected token looks past the prefix caution, ordinary evidence does not`() {
        val strong = RawCoordinateCorrection.Respelling("abspringen", 0.0)
        val ordinary = RawCoordinateCorrection.Respelling("abspringen", -0.1)
        
        assertTrue(RawCoordinateCorrection.mayApply(strong, typedIsProtected = false, prefixShiftsAway = true, autoApplyThreshold = 0.75))
        assertFalse(RawCoordinateCorrection.mayApply(ordinary, typedIsProtected = false, prefixShiftsAway = true, autoApplyThreshold = 0.75))
        assertTrue(RawCoordinateCorrection.mayApply(ordinary, typedIsProtected = false, prefixShiftsAway = false, autoApplyThreshold = 0.75))
    }
    
    @Test
    fun `case is preserved at the substituted position`() {
        val taps = listOf(TapPoint(3f, 0f), TapPoint(100f, 0f))
        
        val respellings = RawCoordinateCorrection.respellings("Ax", taps, candidates, OffsetModel())
        
        assertEquals("Bx", respellings.first().word)
    }
    
    @Test
    fun `a position with no alternative candidate is skipped`() {
        val respellings = RawCoordinateCorrection.respellings("a", listOf(TapPoint(0f, 0f)), listOf(a), OffsetModel())
        
        assertTrue(respellings.isEmpty())
    }
    
    @Test
    fun `a tap-count mismatch yields no candidates`() {
        val taps = listOf(TapPoint(3f, 0f))
        
        assertTrue(RawCoordinateCorrection.respellings("ax", taps, candidates, OffsetModel()).isEmpty())
    }
    
    @Test
    fun `an empty token or empty key geometry yields no candidates`() {
        assertTrue(RawCoordinateCorrection.respellings("", emptyList(), candidates, OffsetModel()).isEmpty())
        assertTrue(RawCoordinateCorrection.respellings("ax", listOf(TapPoint(0f, 0f), TapPoint(0f, 0f)), emptyList(), OffsetModel()).isEmpty())
    }
}
