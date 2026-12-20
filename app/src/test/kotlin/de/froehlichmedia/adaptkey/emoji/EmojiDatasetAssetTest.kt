// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * D-664: verifies the actual bundled asset files (dataset + keywords) - not just the pure parsing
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
    
    private val keywordIndex: EmojiKeywordIndex by lazy {
        EmojiKeywordParser.parse(read("src/main/assets/emoji_keywords.tsv", "app/src/main/assets/emoji_keywords.tsv"))
    }
    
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
    fun `the keyword asset covers exactly the dataset emoji, one entry each`() {
        // Exact order equality against the dataset's emoji column: the parser stores only lines
        // with at least one term, so any emoji without a keyword (or out of dataset order) breaks
        // this equality - the full-coverage guarantee, no separate hole list needed.
        val keywords = read("src/main/assets/emoji_keywords.tsv", "app/src/main/assets/emoji_keywords.tsv")
            .lineSequence().filter { it.isNotBlank() }.map { it.substringBefore('\t') }.toList()
        val datasetEmoji = dataset.byCategory.values.flatten()
        assertEquals(datasetEmoji, keywords)
    }
    
    @Test
    fun `the issue's named emoji are present and searchable`() {
        val all = dataset.byCategory.values.flatten()
        for (emoji in listOf("🫡", "🫠", "🤓", "🧐", "💥", "1️⃣", "🔟", "👍🏽", "🇩🇪")) {
            assertTrue(emoji in all, "expected RGI emoji missing from the dataset: $emoji")
        }
        for (term in listOf("nerd", "salute", "melting", "monocle", "collision")) {
            assertTrue(keywordIndex.search(term).isNotEmpty(), "no keyword hit for '$term'")
        }
    }
}
