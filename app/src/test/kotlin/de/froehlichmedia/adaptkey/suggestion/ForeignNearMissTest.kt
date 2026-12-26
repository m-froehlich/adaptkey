// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

import de.froehlichmedia.adaptkey.prediction.AutocorrectBrake
import de.froehlichmedia.adaptkey.suggestion.ForeignNearMiss.Kind
import de.froehlichmedia.adaptkey.suggestion.ForeignNearMiss.Reason
import de.froehlichmedia.adaptkey.suggestion.ForeignNearMiss.Target
import de.froehlichmedia.adaptkey.suggestion.ForeignNearMiss.Verdict
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ForeignNearMissTest {
    
    private fun doubled(word: String, frequency: Long, isTrusted: Boolean = true) = Target(word, frequency, Kind.DOUBLE_CONSONANT, isTrusted)
    
    private fun adjacent(word: String, frequency: Long, isTrusted: Boolean = true) = Target(word, frequency, Kind.ADJACENT_KEY, isTrusted)
    
    private fun judge(foreignFrequency: Long, vararg targets: Target, gaps: Map<String, Double> = emptyMap(), isForeignContext: Boolean = false): String? {
        return ForeignNearMiss.judge(foreignFrequency, targets.toList(), { gaps[it.word] }, { isForeignContext })
            ?.let { "${it.target.word} ${it.verdict} ${it.reason}" }
    }
    
    @Test
    fun `without a target the word is no near miss`() {
        assertNull(judge(100L))
    }
    
    @Test
    fun `a missing double consonant is corrected from twice the frequency on`() {
        assertEquals("Bett CORRECT RATIO", judge(1000L, doubled("Bett", 2000L)))
        assertEquals("Hass OFFER NO_EVIDENCE", judge(1000L, doubled("Hass", 1999L)))
    }
    
    @Test
    fun `a missing double consonant wins over a more frequent neighbouring key`() {
        assertEquals("kann CORRECT RATIO", judge(87L, adjacent("man", 78145L), doubled("kann", 71667L)))
        assertEquals("Sinn OFFER NO_EVIDENCE", judge(1077L, adjacent("ein", 145126L), doubled("Sinn", 1868L)))
    }
    
    @Test
    fun `a neighbouring key needs 75 times the frequency`() {
        assertEquals("die CORRECT RATIO", judge(11775L, adjacent("die", 889897L)))
        assertEquals("das OFFER NO_EVIDENCE", judge(11920L, adjacent("das", 250637L)))
    }
    
    @Test
    fun `or a tap near the border to that key`() {
        assertEquals("das CORRECT TAP", judge(11920L, adjacent("das", 250637L), gaps = mapOf("das" to -1.4)))
        assertEquals("das OFFER NO_EVIDENCE", judge(11920L, adjacent("das", 250637L), gaps = mapOf("das" to -1.6)))
        assertEquals("sie CORRECT TAP", judge(100L, adjacent("die", 900L), adjacent("sie", 800L), doubled("siee", 900L), gaps = mapOf("sie" to 0.0)))
    }
    
    @Test
    fun `an untrusted target is only offered and a foreign context protects`() {
        assertEquals("Grimm OFFER LOW_CONFIDENCE", judge(136L, doubled("Grimm", 437L, isTrusted = false)))
        assertEquals("bitte PROTECT FOREIGN_CONTEXT", judge(450L, doubled("bitte", 15000L), isForeignContext = true))
    }
    
    @Test
    fun `the less speaks for a slip, the larger a lead the model has to see`() {
        fun lead(target: Target, foreignFrequency: Long, gap: Double? = null) =
            AutocorrectBrake.leadFor(ForeignNearMiss.judge(foreignFrequency, listOf(target), { gap }, { false })!!)
        assertEquals(8f, lead(adjacent("das", 250637L), 11920L))
        assertEquals(6f, lead(adjacent("die", 889897L), 11775L))
        assertEquals(2f, lead(adjacent("das", 250637L), 11920L, gap = -1.0))
        assertEquals(2f, lead(doubled("bitte", 15000L), 450L))
    }
}
