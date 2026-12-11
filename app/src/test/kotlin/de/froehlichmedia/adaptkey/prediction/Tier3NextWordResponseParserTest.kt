// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for the D-641 next-word continuation parser. **Finding 10 (device):** raw continuation
 * mode - the model continues the context text and its FIRST words are the predictions; no answer
 * protocol, no known-form claiming (the 360M Instruct model ignored the comma-list instruction and
 * echoed the context document, while its raw continuations were exactly the value).
 */
class Tier3NextWordResponseParserTest {
    
    private fun request(sentence: String = "Dies ist die Nachricht des ", previous: String? = "des") =
        Tier3NextWordRequest(sentence, previous)
    
    @Test
    fun `the first words of the continuation become the candidates in order`() {
        val answer = Tier3NextWordResponseParser.parse(request(), "Bundespräsidialamt und seine Bewohner", maxWords = 3)
        assertEquals(listOf("Bundespräsidialamt", "und", "seine"), answer.candidates.map { it.word })
    }
    
    @Test
    fun `candidates are ranked by descending confidence`() {
        val answer = Tier3NextWordResponseParser.parse(request(), "Tors Gebäude Fassaden", maxWords = 3)
        assertTrue(answer.candidates[0].confidence > answer.candidates[1].confidence)
        assertTrue(answer.candidates[1].confidence > answer.candidates[2].confidence)
    }
    
    @Test
    fun `a casus-adjusted continuation of the context is taken as-is`() {
        // "Der Anstrich eines grünen " -> "Tors." : the model's continuation completes the sentence.
        val answer = Tier3NextWordResponseParser.parse(
            request(sentence = "Der Anstrich eines grünen ", previous = "grünen"),
            "Tors. Das",
            maxWords = 3
        )
        assertEquals(listOf("Tors", "Das"), answer.candidates.map { it.word })
    }
    
    @Test
    fun `offering the context word back is dropped as noise`() {
        val answer = Tier3NextWordResponseParser.parse(request(previous = "den"), "den sagte er", maxWords = 3)
        assertEquals(listOf("sagte", "er"), answer.candidates.map { it.word })
    }
    
    @Test
    fun `the context word comparison is case-insensitive`() {
        val answer = Tier3NextWordResponseParser.parse(request(previous = "Den"), "DEN sagte", maxWords = 3)
        assertEquals(listOf("sagte"), answer.candidates.map { it.word })
    }
    
    @Test
    fun `single-character noise is dropped and duplicates are de-duplicated`() {
        val answer = Tier3NextWordResponseParser.parse(request(), "e und und e Wasser", maxWords = 4)
        assertEquals(listOf("und", "Wasser"), answer.candidates.map { it.word })
    }
    
    @Test
    fun `a contracted form stays one word`() {
        val answer = Tier3NextWordResponseParser.parse(request(previous = "sie"), "geht's vorbei", maxWords = 3)
        assertEquals(listOf("geht's", "vorbei"), answer.candidates.map { it.word })
    }
    
    @Test
    fun `the candidate count is capped to maxWords`() {
        val answer = Tier3NextWordResponseParser.parse(request(), "abc bde cef dgh eij", maxWords = 2)
        assertEquals(listOf("abc", "bde"), answer.candidates.map { it.word })
    }
    
    @Test
    fun `zero maxWords yields nothing`() {
        assertTrue(Tier3NextWordResponseParser.parse(request(), "Wasser fließt", maxWords = 0).candidates.isEmpty())
    }
    
    @Test
    fun `a negative maxWords is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Tier3NextWordResponseParser.parse(request(), "Wasser", maxWords = -1)
        }
    }
    
    @Test
    fun `the raw generation travels truncated and newline-flattened`() {
        val long = "Wasser\n".repeat(60)
        val answer = Tier3NextWordResponseParser.parse(request(), long, maxWords = 5)
        assertEquals(240, answer.raw.length)
        assertFalse(answer.raw.contains('\n'))
    }
    
    @Test
    fun `an empty generation yields the empty answer`() {
        val answer = Tier3NextWordResponseParser.parse(request(), "", maxWords = 3)
        assertTrue(answer.candidates.isEmpty())
        assertEquals("", answer.raw)
    }
}