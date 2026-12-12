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
 *
 * **The Qwen3 echo finding (device round 3):** on a repetitive context the 0.6B base model parrots
 * its own prompt window word for word ("Wir treffen uns am Wir treffen uns am Wir") - those tests
 * pin the echo filter: a word of the model's own context window is the echo, never the prediction.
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
    
    // ---- The Qwen3 echo finding (device round 3): the echo filter -------------------------
    
    @Test
    fun `echo candidates that stand in the model's own context window are dropped`() {
        // The echo mechanism pinned on the single-line shape (the shape the document guard now
        // feeds: the 708 multi-line echo rode the glued window, which the guard collapses - the
        // filter itself works on whatever window the model actually saw).
        val answer = Tier3NextWordResponseParser.parse(
            request(sentence = "Wir treffen uns am Das ist das Werk des ", previous = "des"),
            " Wir treffen uns am Das ist das Werk",
            maxWords = 8
        )
        assertTrue(answer.candidates.isEmpty())
        assertEquals(7, answer.echoDropped)
        assertFalse(answer.loopDetected)
    }
    
    @Test
    fun `the echo drop is case-insensitive`() {
        val answer = Tier3NextWordResponseParser.parse(
            request(sentence = "Der Anstrich eines grünen ", previous = "grünen"),
            " der Anstrich Tors",
            maxWords = 3
        )
        assertEquals(listOf("Tors"), answer.candidates.map { it.word })
        assertEquals(2, answer.echoDropped)
    }
    
    @Test
    fun `non-context words survive beside echo words and only the echo drops are counted`() {
        val answer = Tier3NextWordResponseParser.parse(
            request(sentence = "Das ist das Werk des ", previous = "des"),
            " Werk des Reißverschlusses gut",
            maxWords = 5
        )
        assertEquals(listOf("Reißverschlusses", "gut"), answer.candidates.map { it.word })
        // "Werk" is the echo (a context word); "des" is the previous word - dropped by the
        // older rule, deliberately NOT counted as an echo drop.
        assertEquals(1, answer.echoDropped)
    }
    
    @Test
    fun `words outside the model's window survive - the sentence-aligned cut bounds the echo set`() {
        // The window starts after the first sentence boundary: "Kaffee" was never fed to the
        // model, so echoing it is impossible and offering it is legal.
        val answer = Tier3NextWordResponseParser.parse(
            request(sentence = "Vorher stand hier Kaffee. Der Anstrich eines grünen ", previous = "grünen"),
            "Kaffee Tors",
            maxWords = 3
        )
        assertEquals(listOf("Kaffee", "Tors"), answer.candidates.map { it.word })
        assertEquals(0, answer.echoDropped)
    }
    
    @Test
    fun `the previous-word drop is not counted as an echo drop`() {
        val answer = Tier3NextWordResponseParser.parse(
            request(sentence = "Dies ist die Nachricht des ", previous = "des"),
            "des sagte er",
            maxWords = 3
        )
        assertEquals(listOf("sagte", "er"), answer.candidates.map { it.word })
        assertEquals(0, answer.echoDropped)
    }
    
    @Test
    fun `a duplicate of an already echo-dropped word is not counted twice`() {
        val answer = Tier3NextWordResponseParser.parse(
            request(sentence = "Das ist das Werk des ", previous = "des"),
            " Das ist das Werk des Das ist das Werk des",
            maxWords = 8
        )
        assertTrue(answer.candidates.isEmpty())
        // "Das", "ist", "Werk" echo-dropped once each; the repeats are seen-set duplicates
        // and "des" is the previous word - neither counts again.
        assertEquals(3, answer.echoDropped)
    }
    
    @Test
    fun `an empty context window filters nothing`() {
        // Defensive: no request is ever dispatched without a context word, but the filter must
        // not crash on (or invent filtering for) an empty window.
        val answer = Tier3NextWordResponseParser.parse(
            Tier3NextWordRequest("", null),
            "Wasser fließt",
            maxWords = 3
        )
        assertEquals(listOf("Wasser", "fließt"), answer.candidates.map { it.word })
        assertEquals(0, answer.echoDropped)
    }
    
    @Test
    fun `the context word set follows the parser's own word rule`() {
        // The window's word rule is the parser's own: a 1-char neighbour ("x") never makes it
        // into the set, a contracted form ("geht's") filters as the one word it is.
        val answer = Tier3NextWordResponseParser.parse(
            request(sentence = "x geht's weiter ", previous = "weiter"),
            "geht's Worte",
            maxWords = 3
        )
        assertEquals(listOf("Worte"), answer.candidates.map { it.word })
        assertEquals(1, answer.echoDropped)
    }
    
    // ---- The Qwen3 loop finding (device round 4): the trigram loop filter -----------------
    
    @Test
    fun `a repeated trigram in the continuation kills the whole answer as a loop`() {
        // The 710 device run: the model repeated its OWN run "Wir haben uns für" - with the
        // document guard feeding the collapsed single-line window, those words are NOT context
        // words (the echo filter cannot own them) - the trigram is the filter that does.
        val answer = Tier3NextWordResponseParser.parse(
            request(
                sentence = "Ich habe den\nDies ist die Nachricht des\nWir treffen uns am\nDas ist das Werk des ",
                previous = "des"
            ),
            " Wir haben uns für Wir haben uns für Wir",
            maxWords = 8
        )
        assertTrue(answer.candidates.isEmpty())
        assertTrue(answer.loopDetected)
        assertEquals(0, answer.echoDropped)
    }
    
    @Test
    fun `the pure echo run with a repeated trigram reads as a loop`() {
        // The 708/710 echo: " Wir treffen uns am Wir treffen uns am Wir" - both filters see it;
        // the echo count matches the device's (previousWord "am" deliberately not counted).
        val answer = Tier3NextWordResponseParser.parse(
            request(
                sentence = "Ich habe den\nDies ist die Nachricht des\nWir treffen uns am ",
                previous = "am"
            ),
            " Wir treffen uns am Wir treffen uns am Wir",
            maxWords = 8
        )
        assertTrue(answer.candidates.isEmpty())
        assertTrue(answer.loopDetected)
        assertEquals(3, answer.echoDropped)
    }
    
    @Test
    fun `a repeated bigram alone is not a loop - the good fur-die continuation survives`() {
        // The 708 GOOD answer repeats the bigram "für die" ("...sondern auch für die Lehr") -
        // a bigram rule would have killed a genuinely good continuation; the trigram does not.
        val answer = Tier3NextWordResponseParser.parse(
            request(sentence = "Lernen wird extrem schlecht ", previous = "schlecht"),
            " nicht nur für die Schüler, sondern auch für die Lehr",
            maxWords = 8
        )
        assertEquals(
            listOf("nicht", "nur", "für", "die", "Schüler", "sondern", "auch", "Lehr"),
            answer.candidates.map { it.word }
        )
        assertFalse(answer.loopDetected)
    }
    
    @Test
    fun `the casus-perfect single-line answer survives the loop filter`() {
        // The 710 round's win: "Der Anstrich eines grünen " -> " Kreises ist 10 cm² groß..." -
        // "groß" repeats, no trigram does.
        val answer = Tier3NextWordResponseParser.parse(
            request(sentence = "Der Anstrich eines grünen ", previous = "grünen"),
            " Kreises ist 10 cm² groß. Wie groß",
            maxWords = 5
        )
        assertEquals(listOf("Kreises", "ist", "cm", "groß", "Wie"), answer.candidates.map { it.word })
        assertFalse(answer.loopDetected)
    }
}