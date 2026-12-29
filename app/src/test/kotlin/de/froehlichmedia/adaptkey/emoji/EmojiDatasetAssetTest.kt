// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import de.froehlichmedia.adaptkey.language.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * D-664: verifies the actual bundled asset files (dataset + the emoji terms of every language) - not just the pure parsing
 * they are read through - so a silent half-rebuild (a category losing its entries, a duplicate
 * emoji, a broken subgroup-block order, a keyword hole that silences search for an emoji) is
 * caught here rather than only rediscovered on a real device. The per-category counts are the
 * builder's printed numbers of the rebuild this round pins; they change only with a deliberate
 * dataset rebuild, and that change must land in this test in the same commit.
 */
class EmojiDatasetAssetTest {
    
    private fun read(vararg candidates: String): String {
        val file = candidates.map { File(it) }.firstOrNull { it.exists() }
            ?: error("none of $candidates found (cwd=${File(".").absolutePath})")
        return file.readText(Charsets.UTF_8)
    }
    
    private val dataset: EmojiDataset by lazy {
        EmojiDatasetParser.parse(read("src/main/assets/emoji_dataset.tsv", "app/src/main/assets/emoji_dataset.tsv"))
    }
    
    /** The English asset and the working file of every language pack. */
    private val termFiles: Map<Language, String> by lazy {
        Language.entries.filter { it != Language.UNKNOWN }.associateWith { language ->
            if (language == Language.ENGLISH) {
                read("src/main/assets/en/emoji.tsv", "app/src/main/assets/en/emoji.tsv")
            } else {
                read("../dictionaries/${language.code}/emoji.tsv", "dictionaries/${language.code}/emoji.tsv")
            }
        }
    }
    
    private fun index(language: Language) = EmojiKeywordParser.parse(termFiles.getValue(language).lineSequence(), language)
    
    @Test
    fun `the bundled asset is the full RGI set the builder printed`() {
        val total = dataset.byCategory.values.sumOf { it.size }
        assertEquals(3963, total)
        assertEquals(
            mapOf(
                EmojiCategory.SMILEYS to 172,
                EmojiCategory.PEOPLE_BODY to 2430,
                EmojiCategory.ANIMALS_NATURE to 161,
                EmojiCategory.FOOD_DRINK to 132,
                EmojiCategory.ACTIVITIES to 85,
                EmojiCategory.TRAVEL_PLACES to 221,
                EmojiCategory.OBJECTS to 268,
                EmojiCategory.SYMBOLS to 224,
                EmojiCategory.FLAGS to 270
            ),
            dataset.byCategory.mapValues { it.value.size }.filterValues { it > 0 }
        )
    }
    
    @Test
    fun `every category is non-empty`() {
        for (category in EmojiCategory.entries) {
            assertFalse(dataset.byCategory.getValue(category).isEmpty(), "$category lost its entries")
        }
    }
    
    @Test
    fun `no emoji is duplicated across the whole dataset`() {
        val all = dataset.byCategory.values.flatten()
        assertEquals(all.size, all.toSet().size, "duplicates: ${all.groupBy { it }.filterValues { it.size > 1 }.keys.take(10)}")
    }
    
    @Test
    fun `every category's subgroup blocks are contiguous and tile its flat list exactly`() {
        for (category in EmojiCategory.entries) {
            val flat = dataset.byCategory.getValue(category)
            val blocks = dataset.subgroupBlocks.getValue(category)
            assertEquals(flat, blocks.flatMap { it.emoji }, "$category's blocks do not tile its flat list")
            // Contiguity: each block's emoji must occupy one contiguous run of the flat list.
            var cursor = 0
            for (block in blocks) {
                assertTrue(cursor + block.emoji.size <= flat.size, "$category block ${block.subgroupId} overruns the flat list")
                for (emoji in block.emoji) {
                    assertEquals(emoji, flat[cursor], "$category block ${block.subgroupId} is not contiguous")
                    cursor++
                }
            }
        }
    }
    
    @Test
    fun `the terms of every language cover each emoji exactly once in dataset order`() {
        // Emoji that exist only with two skin tones have no base form and stay out (D-703).
        val bases = dataset.byCategory.values.flatten().filterNot(EmojiTones::hasTone)
        termFiles.forEach { (language, text) ->
            val emoji = text.lineSequence().filter { it.startsWith("S\t") }.map { it.split('\t')[1] }.toList()
            assertEquals(bases, emoji, language.code)
        }
    }
    
    @Test
    fun `terms and chip words are clean in every language`() {
        val known = dataset.byCategory.values.flatten().toSet()
        termFiles.forEach { (language, text) ->
            val chipWords = mutableListOf<String>()
            text.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.forEach { line ->
                val fields = line.split('\t')
                assertEquals(3, fields.size, "${language.code}: $line")
                val terms = if (fields[0] == "S") fields[2].split('|') else listOf(fields[1])
                assertEquals(terms.distinct(), terms, "${language.code}: $line")
                for (term in terms) {
                    assertTrue(term.isNotBlank() && term == term.trim(), "${language.code}: $line")
                    assertFalse(term.split(Regex("[^\\p{L}]+")).any(::mixesScripts), "${language.code}: '$term' mixes scripts")
                }
                if (fields[0] == "C") {
                    chipWords += fields[1]
                    assertTrue(fields[2] in known, "${language.code}: $line")
                }
            }
            assertEquals(chipWords.distinct(), chipWords, language.code)
        }
    }
    
    private fun mixesScripts(word: String): Boolean {
        val scripts = word.codePoints().mapToObj(Character.UnicodeScript::of).toList().toSet()
        return Character.UnicodeScript.LATIN in scripts && Character.UnicodeScript.CYRILLIC in scripts
    }
    
    @Test
    fun `everyday words find a fitting emoji first`() {
        val english = Language.ENGLISH to index(Language.ENGLISH)
        fun first(language: Language, query: String): String? =
            EmojiSearch.search(query, linkedMapOf(language to index(language), english)).firstOrNull()
        
        assertEquals("🥅", first(Language.GERMAN, "tor"))
        assertEquals("🥚", first(Language.GERMAN, "ei"))
        assertEquals("☕", first(Language.GERMAN, "kaffee"))
        assertEquals("🇩🇪", first(Language.GERMAN, "deutschland"))
        assertEquals("🇩🇰", first(Language.DANISH, "danmark"))
        assertEquals("☕", first(Language.SERBIAN, "кафа"))
        assertEquals("☕", first(Language.SERBIAN, "kafa"))
        assertEquals("👋", first(Language.GERMAN, "grusse"))
        for (query in listOf("guten morgen", "ostern", "urlaub", "viel gluck", "scheisse")) {
            assertTrue(first(Language.GERMAN, query) != null, query)
        }
        for (query in listOf("nerd", "salute", "melting", "monocle", "collision", "good luck", "thank you")) {
            assertTrue(EmojiSearch.search(query, mapOf(english)).isNotEmpty(), query)
        }
    }
    
    @Test
    fun `every language has chip words, without those that mostly mean something else`() {
        fun words(language: Language) = EmojiChipWords.parse(termFiles.getValue(language).lineSequence(), language)
        
        for ((language, text) in termFiles) {
            assertTrue(text.lineSequence().count { it.startsWith("C\t") } >= 150, language.code)
        }
        val traps = mapOf(
            Language.GERMAN to "die war hat was der ich du", Language.ENGLISH to "die war hat not up man", Language.SERBIAN to "тако када tako kada",
            Language.GREEK to "πάντα", Language.DANISH to "får and tog", Language.FINNISH to "voi tuli", Language.ESTONIAN to "või tee"
        )
        for ((language, list) in traps) {
            list.split(' ').forEach { assertEquals(null, words(language).emojiFor(it), "${language.code}: $it") }
        }
        assertEquals("👋", words(Language.GERMAN).emojiFor("Grüße"))
        assertEquals("🙏", words(Language.FRENCH).emojiFor("Merci"))
    }
    
    @Test
    fun `the issue's named emoji are present`() {
        val all = dataset.byCategory.values.flatten()
        for (emoji in listOf("🫡", "🫠", "🤓", "🧐", "💥", "1️⃣", "🔟", "👍🏽", "🇩🇪")) {
            assertTrue(emoji in all, "expected RGI emoji missing from the dataset: $emoji")
        }
    }
    
    @Test
    fun `every person with five variants takes on the remembered tone`() {
        val people = dataset.byCategory.getValue(EmojiCategory.PEOPLE_BODY)
        val tones = EmojiTones(people)
        for (emoji in listOf("👍", "🎅", "🏃", "🏄", "🖐️")) {
            assertTrue(EmojiTones.hasTone(tones.inTone(emoji, 3)), emoji)
        }
    }
}
