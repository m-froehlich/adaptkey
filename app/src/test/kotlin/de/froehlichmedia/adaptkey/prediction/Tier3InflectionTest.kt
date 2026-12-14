// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * JVM tests for the D-654 casus inflection policy (the llm-casus-engine plan's M3): the frame
 * splice (the current line + the candidate, NO trailing space - the Ġ rule), the head rule (the
 * leading letter run = the correction, the empty head = the no-op) and the M1-decided head cap
 * (all German casus endings fit in 3 letters, every measured compound-completion head starts at
 * 4 - the cap kills the compound class and keeps every real correction). The numbers are the M1
 * desktop table's, not assumptions (History §679).
 */
class Tier3InflectionTest {
    
    // ---- The frame splice -------------------------------------------------------------------
    
    @Test
    fun `the frame splices the candidate into the current line without a trailing space`() {
        val frame = Tier3Inflection.frame("Das ist das Werk des ", "Teufel")
        assertEquals("Das ist das Werk des Teufel", frame)
        assertFalseEndsWithSpace(frame)
    }
    
    @Test
    fun `the frame rides the sentence-aligned document-guard window`() {
        // The glued multi-line note collapses to its current line (the same shape the cache
        // prime builds) before the splice.
        val frame = Tier3Inflection.frame(
            "Der Anstrich eines grünen\nIch habe den\nDies ist die Nachricht des\nDas Kabel des ",
            "Drucker"
        )
        assertEquals("Das Kabel des Drucker", frame)
    }
    
    @Test
    fun `the fresh-line window builds no frame`() {
        // The fresh-line moment after a line-break commit on a multi-line note: the guard
        // collapses to the empty current line - no context to splice into, no inflection.
        assertEquals("", Tier3Inflection.frame("Der Anstrich eines grünen\nIch habe den\nDas ist das Werk des\n", "Teufel"))
    }
    
    // ---- The head rule -----------------------------------------------------------------------
    
    @Test
    fun `the correction fires - the leading letter head extends the candidate`() {
        val outcome = Tier3Inflection.correct("Teufel", "Teufels")
        assertNotNull(outcome)
        assertEquals("Teufel", outcome!!.original)
        assertEquals("Teufels", outcome.corrected)
    }
    
    @Test
    fun `the two-letter es head fires`() {
        val outcome = Tier3Inflection.correct("Kind", "Kindes")
        assertNotNull(outcome)
        assertEquals("Kindes", outcome!!.corrected)
    }
    
    @Test
    fun `the empty head is the no-op - the chip stays unchanged`() {
        // The continuation began with a space or punctuation: the candidate is already in the
        // correct form (the M1 table: 24/24 clean, zero false fires).
        assertNull(Tier3Inflection.correct("Jahres", null))
        assertNull(Tier3Inflection.correct("Jahres", ""))
    }
    
    @Test
    fun `a completion that is not the candidate plus head never fires`() {
        // The parser contract guard: the completion is candidate + head by construction; anything
        // else is not a correction. (An equal string is the zero-head no-op by the same rule.)
        assertNull(Tier3Inflection.correct("Teufel", "Hundes"))
        assertNull(Tier3Inflection.correct("Teufel", "Teufel"))
    }
    
    @Test
    fun `the compound-completion class dies at the head cap`() {
        // The M1 table's measured misfires: "Tag" -> "esschirms" (Tagesschirms), "Vater" ->
        // "lands" (Vaterlands), "Garten" -> "baus" (Gartenbaus) - every compound head starts at
        // 4 letters, every real casus ending fits in 3.
        assertNull(Tier3Inflection.correct("Tag", "Tagesschirms"))
        assertNull(Tier3Inflection.correct("Vater", "Vaterlands"))
        assertNull(Tier3Inflection.correct("Garten", "Gartenbaus"))
    }
    
    @Test
    fun `the cap keeps every real casus ending`() {
        assertNotNull(Tier3Inflection.correct("Kabel", "Kabels"))
        assertNotNull(Tier3Inflection.correct("Haus", "Hauses"))
        assertNotNull(Tier3Inflection.correct("Kinder", "Kindern"))
        assertNotNull(Tier3Inflection.correct("Junge", "Jungen"))
    }
    
    @Test
    fun `the mechanic parameters carry the M1-decided values`() {
        assertEquals(3, Tier3Inflection.HEAD_CAP)
    }
    
    @Test
    fun `the promotion frequency floor sits between the measured failure and good classes`() {
        // The "Torsos rescue anchor" (the device round 3 call), calibrated on the real German
        // dict's own data (measured 2026-12-14). Since the round-4 lemma refinement the gated
        // frequency is the BASE form's (the lemma links' first production use): the failure class
        // the floor must block - Torsos->Torso 33, Kuckuck 19 - sits BELOW the floor; the
        // legitimate casus corrections sit ABOVE it - Kabels->Kabel 270, Teufels->Teufel 344,
        // Professors->Professor 873, Mondes->Mond 961, Kindes->Kind 1540, Tages->Tag 4879,
        // Wortes->Wort 4084, Landes->Land 9335. The device round tunes the value against the
        // logged floor=[...] frequencies.
        assertEquals(50L, Tier3Inflection.PROMOTION_FREQUENCY_FLOOR)
        assertTrue(Tier3Inflection.PROMOTION_FREQUENCY_FLOOR > 33L)   // above Torso, the failure class's max
        assertTrue(Tier3Inflection.PROMOTION_FREQUENCY_FLOOR <= 270L) // below Kabel, the good class's lemma min
    }
    
    private fun assertFalseEndsWithSpace(value: String) {
        assertTrue(value.isNotEmpty() && !value.endsWith(" "), "must not end on a fed space: $value")
    }
}
