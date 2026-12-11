// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for the D-641 M1 next-word response parser: the positional known/new split over the
 * rigid comma answer, the word-shape discipline (a multi-word comma item fails the whole item, the
 * D-544 apostrophe keeps contractions whole) and the dedup/exclusion rules.
 */
class Tier3NextWordResponseParserTest {
    
    private fun request(known: List<String> = listOf("neuen", "Hund"), previous: String? = "den") =
        Tier3NextWordRequest("Ich habe gestern den", previous, known)
    
    @Test
    fun `the first K comma items are the known forms, the rest the model's own words`() {
        val answer = Tier3NextWordResponseParser.parse(request(), "neuen, Hund, Wald, spazieren", 3)
        
        assertEquals(2, answer.knownCount)
        assertEquals(listOf("neuen", "Hund"), answer.knownForms.map { it.word })
        assertEquals(listOf("Wald", "spazieren"), answer.newWords.map { it.word })
    }
    
    @Test
    fun `confidences descend across the combined order`() {
        val answer = Tier3NextWordResponseParser.parse(request(), "neuen, Hund, Wald", 3)
        
        val confidences = answer.candidates.map { it.confidence }
        assertEquals(confidences.sortedDescending(), confidences)
    }
    
    @Test
    fun `a multi-word comma item is dropped whole, not silently split`() {
        val answer = Tier3NextWordResponseParser.parse(request(), "neuen, und dann der, Wald", 3)
        
        assertEquals(listOf("neuen"), answer.knownForms.map { it.word })
        assertEquals(listOf("Wald"), answer.newWords.map { it.word })
    }
    
    @Test
    fun `the D-544 apostrophe keeps a contracted form whole`() {
        val answer = Tier3NextWordResponseParser.parse(request(known = emptyList()), "geht's, Wochenende", 3)
        
        assertEquals(listOf("geht's", "Wochenende"), answer.newWords.map { it.word })
    }
    
    @Test
    fun `single letters and empty items never surface`() {
        val answer = Tier3NextWordResponseParser.parse(request(known = emptyList()), "a, ,, Wald", 3)
        
        assertEquals(listOf("Wald"), answer.newWords.map { it.word })
    }
    
    @Test
    fun `a model casing echo of a known word is deduped into the known slot`() {
        val answer = Tier3NextWordResponseParser.parse(request(known = listOf("Grüße")), "grüße, Wald", 3)
        
        assertEquals(1, answer.knownCount)
        assertEquals(listOf("grüße"), answer.knownForms.map { it.word })
        assertEquals(listOf("Wald"), answer.newWords.map { it.word })
    }
    
    @Test
    fun `the context word itself is never offered back`() {
        val answer = Tier3NextWordResponseParser.parse(request(), "den, neuen, Hund, Wald", 3)
        
        assertTrue(answer.candidates.none { it.word.equals("den", ignoreCase = true) })
        // The positional alignment survives the drop: "neuen"/"Hund" are still the first two items.
        assertEquals(listOf("neuen", "Hund"), answer.knownForms.map { it.word })
    }
    
    @Test
    fun `the model's own words are capped and deduped`() {
        val answer = Tier3NextWordResponseParser.parse(
            request(known = emptyList()),
            "Wald, Wald, wald, spazieren, laufen, gehen, sitzen",
            3
        )
        
        assertEquals(listOf("Wald", "spazieren", "laufen"), answer.newWords.map { it.word })
    }
    
    @Test
    fun `an empty or unusable generation answers empty`() {
        assertTrue(Tier3NextWordResponseParser.parse(request(), "", 3).candidates.isEmpty())
        // Unusable input still carries its raw text (the diagnostic log shows WHAT the model said).
        val unusable = Tier3NextWordResponseParser.parse(request(), ", , ,", 3)
        assertTrue(unusable.candidates.isEmpty())
        assertEquals(", , ,", unusable.raw)
    }
    
    @Test
    fun `a short answer shortens the known split, never misaligns it`() {
        val answer = Tier3NextWordResponseParser.parse(request(), "neuen", 3)
        
        assertEquals(1, answer.knownCount)
        assertEquals(listOf("neuen"), answer.knownForms.map { it.word })
        assertTrue(answer.newWords.isEmpty())
    }
    
    @Test
    fun `an omitted or reordered known answer cannot misalign the split`() {
        // The identity-claiming split (built initially as a purely positional one): the model skips
        // "neuen" entirely - "Hund" still claims its own known slot, nothing shifts.
        val answer = Tier3NextWordResponseParser.parse(request(), "Hund, Wald", 3)
        
        assertEquals(listOf("Hund"), answer.knownForms.map { it.word })
        assertEquals(listOf("Wald"), answer.newWords.map { it.word })
    }
    
    @Test
    fun `the raw generation travels with the answer, flattened and capped`() {
        // D-641 device round: the diagnostic log shows WHAT the model actually said - newlines
        // flattened (one log line per answer), the text capped at the named budget.
        val longGeneration = "Wald, spazieren, " + "x".repeat(600)
        val answer = Tier3NextWordResponseParser.parse(request(), longGeneration, 3)
        
        assertTrue(answer.raw.contains("Wald"))
        assertFalse(answer.raw.contains('\n'))
        assertEquals(Tier3NextWordResponseParser.RAW_LOG_MAX_CHARS, answer.raw.length)
        
        // The empty answer carries the raw text too - that is exactly the line the log needs.
        val empty = Tier3NextWordResponseParser.parse(request(), "Der Anstrich eines grünen Hauses glänzte.", 3)
        assertEquals("Der Anstrich eines grünen Hauses glänzte.", empty.raw)
        assertTrue(empty.candidates.isEmpty())
    }
}
