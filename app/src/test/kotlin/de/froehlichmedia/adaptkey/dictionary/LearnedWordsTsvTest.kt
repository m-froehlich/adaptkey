// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Pins the D-641 M3 stock-TSV export format: exactly the bundled `dict.tsv` word-line grammar
 * [DictionaryAssetParser] reads (`word\tfreq\tpos\tlemma`, POS possibly empty, lemma omitted when
 * absent), every learned entry, lemma empty where none (the §2a call).
 */
class LearnedWordsTsvTest {
    
    @Test
    fun `a lemma-carrying entry writes all four columns`() {
        val tsv = LearnedWordsTsv.build(
            listOf(LearnedWordEntry("Nachbars", 5L, 0L, setOf(PartOfSpeech.NOUN), "nachbar"))
        )
        
        assertEquals("Nachbars\t5\tNOUN\tnachbar\n", tsv)
    }
    
    @Test
    fun `a lemma-less entry omits the fourth column`() {
        val tsv = LearnedWordsTsv.build(
            listOf(LearnedWordEntry("Hund", 12L, 0L, setOf(PartOfSpeech.NOUN, PartOfSpeech.OTHER)))
        )
        
        assertEquals("Hund\t12\tNOUN,OTHER\n", tsv)
    }
    
    @Test
    fun `an empty category writes an empty third field`() {
        val tsv = LearnedWordsTsv.build(
            listOf(LearnedWordEntry("xyzwort", 1L, 0L, emptySet()))
        )
        
        assertEquals("xyzwort\t1\t\n", tsv)
    }
    
    @Test
    fun `multiple entries separate by LF with a trailing one`() {
        val tsv = LearnedWordsTsv.build(
            listOf(
                LearnedWordEntry("Hund", 12L, 0L, setOf(PartOfSpeech.NOUN)),
                LearnedWordEntry("ging", 3L, 0L, setOf(PartOfSpeech.VERB), "gehen")
            )
        )
        
        assertEquals("Hund\t12\tNOUN\nging\t3\tVERB\tgehen\n", tsv)
    }
    
    @Test
    fun `an empty inventory exports an empty file`() {
        assertEquals("", LearnedWordsTsv.build(emptyList()))
    }
    
    @Test
    fun `the export parses back through the stock dictionary grammar`() {
        // The format's own round-trip: DictionaryAssetParser's word-line reader must read the
        // exported rows into the same entries - "ins Stock-Wörterbuch aufnehmen" is the whole point.
        val entries = listOf(
            LearnedWordEntry("Nachbars", 5L, 0L, setOf(PartOfSpeech.NOUN), "nachbar"),
            LearnedWordEntry("xyzwort", 1L, 0L, emptySet())
        )
        val parsed = DictionaryAssetParser.parseWords(LearnedWordsTsv.build(entries))
        
        assertEquals(
            listOf(
                WordEntry("Nachbars", 5L, setOf(PartOfSpeech.NOUN), "nachbar"),
                WordEntry("xyzwort", 1L, emptySet())
            ),
            parsed
        )
    }
}
