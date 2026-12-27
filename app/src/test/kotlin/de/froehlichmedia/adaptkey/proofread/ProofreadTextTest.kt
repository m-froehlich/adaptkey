// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.proofread

import de.froehlichmedia.adaptkey.capitalisation.Abbreviations
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** D-673: which words of a text are checked. */
class ProofreadTextTest {
    
    private fun sentences(text: String) = ProofreadText.sentences(text, setOf("frau", "herr"), Abbreviations.GERMAN)
    
    private fun words(text: String) = sentences(text).map { sentence -> sentence.words.map { it.text } }
    
    @Test
    fun `sentences end at a terminator or a line break`() {
        assertEquals(listOf(listOf("Es", "regnet"), listOf("Kommst", "du"), listOf("Ja")), words("Es regnet. Kommst du?\nJa"))
        assertEquals(listOf(listOf("Wir", "kaufen", "Brot", "usw", "im", "Laden")), words("Wir kaufen Brot usw. im Laden."))
        assertEquals(emptyList<List<String>>(), words("  \n "))
    }
    
    @Test
    fun `every word knows its place`() {
        val text = "Hallo!\n\n Er sagte: „Komm (bald) her.“"
        val sentences = sentences(text)
        sentences.flatMap { it.words }.forEach { assertEquals(it.text, text.substring(it.start, it.end)) }
        assertEquals("Er sagte: „Komm (bald) her.“", text.substring(sentences[1].start, sentences[1].end))
        assertEquals(listOf(true, false, false, false, false), sentences[1].words.map { it.isFirst })
    }
    
    @Test
    fun `names addresses numbers and compounds with a hyphen are left out`() {
        assertEquals(listOf(listOf("Schreib", "Frau", "an", "oder", "ruf")), words("Schreib Frau Berger an info@test.de oder ruf 0171 ABC iPhone E-Mail"))
        assertEquals(listOf(listOf("Siehe")), words("Siehe https://test.de/seite"))
    }
    
    @Test
    fun `words with one wrong key in them are checked, short forms are not`() {
        assertEquals(listOf(listOf("Sie", "entschu'digen", "W8rt", "dieserStelle")), words("Sie entschu'digen W8rt dieserStelle"))
        assertEquals(listOf(listOf("Wie")), words("Wie geht's seh'n l'eau 3D B2B 24h iPhone USB-C"))
    }
    
    @Test
    fun `a salutation is not checked but the text after it is`() {
        val sentences = sentences("Liebe Oma Kowalski,\nvielen Dank.")
        assertEquals(listOf(listOf("vielen", "Dank")), sentences.map { sentence -> sentence.words.map { it.text } })
        assertTrue(sentences.single().words.none { it.isFirst })
        // Only a line of its own is a salutation.
        assertEquals(listOf(listOf("Liebe", "Oma", "vielen", "Dank")), words("Liebe Oma, vielen Dank."))
    }
}
