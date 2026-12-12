// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

/**
 * Unit tests for the validated tier-3 decoding parameters.
 */
class Tier3DecodingTest {
    
    @Test
    fun `defaults are tiny and valid`() {
        val decoding = Tier3Decoding.DEFAULT
        assertEquals(8, decoding.maxNewTokens)
        assertEquals(3, decoding.numCandidates)
    }
    
    @Test
    fun `the next-word budget stays lean`() {
        // D-641 finding 9: the next-word answer shape is satisfied long before a large budget
        // drains - the decode early-stops on the shape, and the budget is the worst-case cap.
        // 12 keeps the reported ~2 s pop-in bounded.
        val decoding = Tier3Decoding.NEXT_WORD
        assertEquals(12, decoding.maxNewTokens)
        // The alternatives rollout (the Qwen3 device round 7 latency call): the candidate count
        // IS the rollout's variable decode count (one start decode per alternative) - 10
        // candidates measured 643-883 ms per answer; 4 lands the chips in the ~400-550 ms band
        // (the fast-typist visibility trade; the two-digit floor stays the seed decode, and the
        // tier-1 window fills the rest of the bar).
        assertEquals(4, decoding.numCandidates)
    }
    
    @Test
    fun `maxNewTokens must be within range`() {
        assertThrows(IllegalArgumentException::class.java) { Tier3Decoding(maxNewTokens = 0) }
        assertThrows(IllegalArgumentException::class.java) { Tier3Decoding(maxNewTokens = Tier3Decoding.MAX_NEW_TOKENS + 1) }
    }
    
    @Test
    fun `numCandidates must be within range`() {
        assertThrows(IllegalArgumentException::class.java) { Tier3Decoding(numCandidates = 0) }
        assertThrows(IllegalArgumentException::class.java) { Tier3Decoding(numCandidates = Tier3Decoding.MAX_CANDIDATES + 1) }
    }
    
    @Test
    fun `in-range values are accepted`() {
        val decoding = Tier3Decoding(maxNewTokens = 16, numCandidates = 5)
        assertEquals(16, decoding.maxNewTokens)
        assertEquals(5, decoding.numCandidates)
    }
}
