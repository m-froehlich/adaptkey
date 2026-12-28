// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

import de.froehlichmedia.adaptkey.dictionary.BlacklistCategory
import de.froehlichmedia.adaptkey.dictionary.BlacklistOrigin
import de.froehlichmedia.adaptkey.dictionary.DictionaryAssetParser
import de.froehlichmedia.adaptkey.dictionary.DictionarySuggestionProvider
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.WordEntry
import de.froehlichmedia.adaptkey.language.EnglishRules
import de.froehlichmedia.adaptkey.language.GermanRules
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.io.File

/** D-684: which word of the second language is offered, where it stands, and how often it appears in purely German text. */
class SecondLanguageChipTest {
    
    private val german = InMemoryDictionaryStore()
    private val english = InMemoryDictionaryStore()
    private val active = DictionarySuggestionProvider(german, languageRules = GermanRules, diacriticFolding = Umlaut)
    private val second = DictionarySuggestionProvider(english, languageRules = EnglishRules, keyboardProximity = KeyboardProximityQwerty)
    
    private fun choose(typed: String, includeSlips: Boolean = false, bundledOnly: Boolean = false): String? =
        SecondLanguageChip.choose(typed, active, second, includeSlips, bundledOnly)?.word
    
    private fun item(word: String, kind: SuggestionController.Kind = SuggestionController.Kind.NORMAL) = SuggestionController.DisplayItem(word, kind, word)
    
    private fun insert(words: List<String>, max: Int = 8, chip: String = "whatever"): List<String> =
        SecondLanguageChip.insert(words.map { item(it) }, item(chip, SuggestionController.Kind.SECOND_LANGUAGE), max) { Umlaut.fold(it.lowercase()) }.map { it.word }
    
    @Test
    fun `the beginning of a word is completed, but not before the fourth letter`() {
        english.putWord(WordEntry("whatever", 5000L))
        assertEquals("whatever", choose("what"))
        assertNull(choose("wha"))
        assertNull(choose("whatever"))
        assertNull(choose("Whatever"))
        assertNull(choose("wha7"))
    }
    
    @Test
    fun `a rare word is not offered`() {
        english.putWord(WordEntry("whatnot", SecondLanguageChip.MIN_FREQUENCY - 1))
        assertNull(choose("whatn"))
        english.putWord(WordEntry("whatnot", SecondLanguageChip.MIN_FREQUENCY))
        assertEquals("whatnot", choose("whatn"))
    }
    
    @Test
    fun `a neighbouring key is forgiven in the slow search only, a missing letter never`() {
        english.putWord(WordEntry("weather", 5000L))
        assertNull(choose("weathet"))
        assertEquals("weather", choose("weathet", includeSlips = true))
        assertNull(choose("wether", includeSlips = true))
    }
    
    @Test
    fun `a word of the active language or its beginning is no slip`() {
        english.putWord(WordEntry("weather", 5000L))
        german.putWord(WordEntry("weathete", 10L))
        assertNull(choose("weathet", includeSlips = true))
        german.putWord(WordEntry("weatjer", 10L))
        assertNull(choose("weatjer", includeSlips = true))
    }
    
    @Test
    fun `learned and blacklisted words`() {
        repeat(400) { english.learn("whatsapping", null) }
        assertEquals("whatsapping", choose("whats"))
        assertNull(choose("whats", bundledOnly = true))
        english.putWord(WordEntry("weather", 5000L))
        english.blacklist("weather", BlacklistCategory.BUNDLED, BlacklistOrigin.BUNDLED_SEED, 0L)
        assertNull(choose("weat"))
        assertNull(choose("weathet", includeSlips = true))
    }
    
    @Test
    fun `the chip takes the third place, or the last if there are fewer`() {
        assertEquals(listOf("whatever"), insert(emptyList()))
        assertEquals(listOf("a", "whatever"), insert(listOf("a")))
        assertEquals(listOf("a", "b", "whatever"), insert(listOf("a", "b")))
        assertEquals(listOf("a", "b", "whatever", "c"), insert(listOf("a", "b", "c")))
    }
    
    @Test
    fun `a full bar gives up its last word`() {
        assertEquals(listOf("a", "b", "whatever"), insert(listOf("a", "b", "c"), max = 3))
        assertEquals(listOf("a", "b", "whatever", "c"), insert(listOf("a", "b", "c", "d"), max = 4))
    }
    
    @Test
    fun `a word the bar already shows is not offered twice`() {
        val items = listOf(item("a"), item("b"), item("c"), item("Cafe"))
        assertSame(items, SecondLanguageChip.insert(items, item("cafe", SuggestionController.Kind.SECOND_LANGUAGE), 8) { Umlaut.fold(it.lowercase()) })
    }
    
    /**
     * The start values are chosen by this measurement: German everyday texts typed letter by letter with the real dictionaries must
     * stay calm, and common English words must still be offered before they are finished.
     */
    @Test
    fun `German text stays calm and English words are offered in time`() {
        fun file(path: String): File? = listOf("../$path", path).map(::File).firstOrNull { it.exists() }
        val germanDict = file("dictionaries/de/dict.tsv")
        val englishDict = file("app/src/main/assets/en/dict.tsv")
        val texts = file("doc/examples/texts/de")
        assumeTrue(germanDict != null && englishDict != null && texts != null, "dictionaries not reachable")
        DictionaryAssetParser.parseWords(germanDict!!.readText()).forEach { german.putWord(it) }
        DictionaryAssetParser.parseWords(englishDict!!.readText()).forEach { english.putWord(it) }
        val shown = HashMap<String, String?>()
        
        fun chip(typed: String): String? = shown.getOrPut(typed) {
            choose(typed)?.takeIf { word ->
                active.suggestionsFor(typed, null, null, includeExpensiveFallbacks = false).take(8).none { Umlaut.fold(it.word.lowercase()) == Umlaut.fold(word.lowercase()) }
            }
        }
        
        val words = texts!!.listFiles()!!.filter { "tippfehler" !in it.name }.sortedBy { it.name }.take(3)
            .flatMap { Regex("\\p{L}+").findAll(it.readText()).map { word -> word.value.lowercase() } }
        val keys = words.sumOf { it.length }
        val disturbed = words.sumOf { word -> (1..word.length).count { chip(word.take(it)) != null } }
        val slips = words.distinct().filter { it.length >= SecondLanguageChip.MIN_LENGTH && choose(it, includeSlips = true) != null && chip(it) == null }
        val offered = ENGLISH_WORDS.associateWith { word -> (1 until word.length).firstOrNull { chip(word.take(it)) == word } }
        val inGermanBar = ENGLISH_WORDS.filter { word ->
            (1 until word.length).any { n -> active.suggestionsFor(word.take(n), null, null, includeExpensiveFallbacks = false).take(8).any { it.word.equals(word, ignoreCase = true) } }
        }
        println("SECOND LANGUAGE: $disturbed of $keys German keys show a chip: ${words.distinct().mapNotNull { w -> (1..w.length).firstNotNullOfOrNull { n -> chip(w.take(n))?.let { "$w>$it" } } }}")
        println("SECOND LANGUAGE: slips at finished German words: $slips")
        println("SECOND LANGUAGE: offered $offered")
        println("SECOND LANGUAGE: already in the German bar: $inGermanBar")
        assertTrue(disturbed <= keys * 0.03, "$disturbed of $keys")
        assertTrue(offered.count { (word, _) -> offered[word] != null || word in inGermanBar } >= ENGLISH_WORDS.size * 0.75, "$offered")
    }
    
    private companion object {
        
        val ENGLISH_WORDS = listOf(
            "meeting", "tomorrow", "anyway", "actually", "whatever", "already", "sorry", "please", "thanks", "awesome", "amazing", "definitely",
            "probably", "because", "something", "nothing", "everything", "everyone", "someone", "between", "without", "through", "should", "really",
            "never", "always", "maybe", "weekend", "birthday", "happy", "together", "forever", "remember", "understand", "question", "answer",
            "schedule", "available", "beautiful", "honestly", "obviously", "literally", "exactly", "basically", "seriously", "although", "however", "enough"
        )
    }
}
