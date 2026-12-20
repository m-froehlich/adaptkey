// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for the pure emoji dataset asset parser (L-03, D-664's three-column schema).
 */
class EmojiDatasetParserTest {
    
    @Test
    fun `parses category-tab-emoji-subgroup lines into the dataset in file order`() {
        val raw = "SMILEYS\t😀\tface-smiling\nSMILEYS\t😄\tface-smiling\nANIMALS_NATURE\t🐻\tanimal-mammal"
        
        val dataset = EmojiDatasetParser.parse(raw)
        
        assertEquals(listOf("😀", "😄"), dataset.byCategory[EmojiCategory.SMILEYS])
        assertEquals(listOf("🐻"), dataset.byCategory[EmojiCategory.ANIMALS_NATURE])
    }
    
    @Test
    fun `multi-codepoint sequences pass through byte-identical`() {
        val raw = "SYMBOLS\t1️⃣\tkeycap\nPEOPLE_BODY\t👋🏽\thand-fingers-open\nFLAGS\t🇩🇪\tcountry-flag\n" +
            "SMILEYS\t🫠\tface-smiling\nSMILEYS\t❤️\temotion"
        
        val dataset = EmojiDatasetParser.parse(raw)
        
        assertEquals(listOf("1️⃣"), dataset.byCategory[EmojiCategory.SYMBOLS])
        assertEquals(listOf("👋🏽"), dataset.byCategory[EmojiCategory.PEOPLE_BODY])
        assertEquals(listOf("🇩🇪"), dataset.byCategory[EmojiCategory.FLAGS])
        assertEquals(listOf("🫠", "❤️"), dataset.byCategory[EmojiCategory.SMILEYS])
    }
    
    @Test
    fun `every category is present even without an entry`() {
        val dataset = EmojiDatasetParser.parse("SMILEYS\t😀\tface-smiling")
        
        assertTrue(dataset.byCategory.containsKey(EmojiCategory.SYMBOLS))
        assertEquals(emptyList<String>(), dataset.byCategory[EmojiCategory.SYMBOLS])
    }
    
    @Test
    fun `blank lines and unknown categories are skipped without failing`() {
        val raw = "\nNOT_A_CATEGORY\t🙂\tface-smiling\n\nSMILEYS\t😀\tface-smiling\n"
        
        val dataset = EmojiDatasetParser.parse(raw)
        
        assertEquals(listOf("😀"), dataset.byCategory[EmojiCategory.SMILEYS])
    }
    
    @Test
    fun `a line without the three columns, or with an empty emoji or subgroup column, is skipped`() {
        val raw = "SMILEYS\nSMILEYS\t\nSMILEYS\t😀\t\nSMILEYS\t\tface-smiling\nSMILEYS\t😄\tface-smiling"
        
        val dataset = EmojiDatasetParser.parse(raw)
        
        assertEquals(listOf("😄"), dataset.byCategory[EmojiCategory.SMILEYS])
    }
    
    @Test
    fun `an empty input yields an empty dataset`() {
        val dataset = EmojiDatasetParser.parse("")
        
        assertTrue(dataset.isEmpty())
    }
    
    @Test
    fun `consecutive same-subgroup lines accumulate into one block, a new subgroup starts a new block`() {
        val raw = "SMILEYS\t😀\tface-smiling\nSMILEYS\t😄\tface-smiling\nSMILEYS\t🤣\tface-hat\n" +
            "ANIMALS_NATURE\t🐻\tanimal-mammal\nANIMALS_NATURE\t🐯\tanimal-mammal\nFLAGS\t🇩🇪\tcountry-flag"
        
        val dataset = EmojiDatasetParser.parse(raw)
        
        assertEquals(
            listOf(
                SubgroupBlock("face-smiling", listOf("😀", "😄")),
                SubgroupBlock("face-hat", listOf("🤣"))
            ),
            dataset.subgroupBlocks[EmojiCategory.SMILEYS]
        )
        assertEquals(
            listOf(SubgroupBlock("animal-mammal", listOf("🐻", "🐯"))),
            dataset.subgroupBlocks[EmojiCategory.ANIMALS_NATURE]
        )
        assertEquals(
            listOf(SubgroupBlock("country-flag", listOf("🇩🇪"))),
            dataset.subgroupBlocks[EmojiCategory.FLAGS]
        )
    }
    
    @Test
    fun `the blocks tile their category's flat list exactly, in order`() {
        val raw = "SMILEYS\t😀\tface-smiling\nSMILEYS\t😄\tface-smiling\nSMILEYS\t🤣\tface-hat\n" +
            "SMILEYS\t💤\temotion"
        
        val dataset = EmojiDatasetParser.parse(raw)
        
        val tiled = dataset.subgroupBlocks.getValue(EmojiCategory.SMILEYS).flatMap { it.emoji }
        assertEquals(dataset.byCategory.getValue(EmojiCategory.SMILEYS), tiled)
        assertEquals("😀", dataset.subgroupBlocks.getValue(EmojiCategory.SMILEYS).first().representative)
    }
    
    @Test
    fun `a directly constructed dataset without blocks leaves subgroupBlocks empty while the flat lists stand`() {
        // The parser always derives the blocks from the asset's subgroup column; the block-free
        // shape exists only through the constructor default (a legacy/absent asset degrades to it).
        val dataset = EmojiDataset(mapOf(EmojiCategory.SMILEYS to listOf("😀")))
        
        assertEquals(emptyMap<EmojiCategory, List<SubgroupBlock>>(), dataset.subgroupBlocks)
        assertEquals(listOf("😀"), dataset.byCategory[EmojiCategory.SMILEYS])
    }
}
