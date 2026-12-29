// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import de.froehlichmedia.adaptkey.suggestion.Umlaut
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * D-306: verifies the actual bundled/repo `dict.tsv` data files (German's under `dictionaries/de/`,
 * English's under `assets/en/`, D-310) - not just the pure
 * parsing/split logic they are read through - so a data-quality regression (a missing/malformed
 * part-of-speech tag able to defeat [TokenRepair]'s own "not both nouns" split gate, exactly how the
 * mistagged "til" entry produced the reported "Tippstil" -> "Tipp"/"til" false-positive split) is caught
 * here rather than only rediscovered on a real device.
 */
class BundledDictionaryDataTest {
    
    private fun read(vararg candidates: String): String {
        val file = candidates.map { File(it) }.firstOrNull { it.exists() }
            ?: error("none of $candidates found (cwd=${File(".").absolutePath})")
        return file.readText(Charsets.UTF_8)
    }
    
    @Test
    fun `dict_de has no entries with a missing or malformed part-of-speech tag`() {
        val entries = DictionaryAssetParser.parseWords(read("../dictionaries/de/dict.tsv", "dictionaries/de/dict.tsv"))
        val untagged = entries.filter { it.partsOfSpeech.isEmpty() }
        assertTrue(untagged.isEmpty(), "untagged entries slipped back in: ${untagged.take(10)}")
    }
    
    @Test
    fun `dict_en has no entries with a missing or malformed part-of-speech tag`() {
        val entries = DictionaryAssetParser.parseWords(read("src/main/assets/en/dict.tsv", "app/src/main/assets/en/dict.tsv"))
        val untagged = entries.filter { it.partsOfSpeech.isEmpty() }
        assertTrue(untagged.isEmpty(), "untagged entries slipped back in: ${untagged.take(10)}")
    }
    
    @Test
    fun `D-306 typing Tippstil no longer splits into Tipp and til against the real bundled German dictionary`() {
        val store = InMemoryDictionaryStore()
        DictionaryAssetParser.parseWords(read("../dictionaries/de/dict.tsv", "dictionaries/de/dict.tsv"))
            .forEach { store.putWord(it) }
        val repair = TokenRepair(store, diacriticFolding = Umlaut)
        
        // Index 4 is the 's' between "Tipp" and "til" - flagged space-ambiguous in the real device report.
        assertNull(repair.trySplit("Tippstil", setOf(4)))
    }

    @Test
    fun `D-611 names split by chance into compound parts are PROPER_NOUN and real compounds stay plain nouns`() {
        val byWord = DictionaryAssetParser.parseWords(read("../dictionaries/de/dict.tsv", "dictionaries/de/dict.tsv"))
            .associateBy { it.word }
        // "petro" + "grad" and "mich" + "elle" had passed as compounds in D-610.
        for (name in listOf("Petrograd", "Michelle", "Murrhardt")) {
            assertTrue(byWord.getValue(name).partsOfSpeech.contains(PartOfSpeech.PROPER_NOUN), name)
        }
        for (noun in listOf("Entstehungsort", "Nobelpreis", "Bart")) {
            assertTrue(byWord.containsKey(noun), noun)
        }
        for (noun in listOf("Nobelpreis", "Bart", "Pfeffer")) {
            assertFalse(byWord.getValue(noun).partsOfSpeech.contains(PartOfSpeech.PROPER_NOUN), noun)
        }
        assertFalse(byWord.containsKey("Hubbard"))
    }

    @Test
    fun `D-610 rot-guards - Pfeffer stays a plain NOUN and Virgin is PROPER_NOUN-tagged`() {
        // The plain-Noun Noise Purge's contract, pinned against the real data: the reference
        // word of the noun-curve calibration ("Pfeffer", 157) must never gain PROPER_NOUN (the
        // D-609 first-key bonus and any later curve split are calibrated on it staying plain),
        // and the D-114 horror pair's own name surface ("Virgin", 62) must carry PROPER_NOUN -
        // the tag that keeps it chip-only under every aggressiveness level once the curves split.
        val byWord = DictionaryAssetParser
            .parseWords(read("../dictionaries/de/dict.tsv", "dictionaries/de/dict.tsv"))
            .associateBy { it.word }
        assertEquals(setOf(PartOfSpeech.NOUN), byWord.getValue("Pfeffer").partsOfSpeech)
        assertTrue(
            byWord.getValue("Virgin").partsOfSpeech.contains(PartOfSpeech.PROPER_NOUN),
            "Virgin lost its PROPER_NOUN tag - the D-114 class is unprotected again",
        )
    }
}
