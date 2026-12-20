// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

/**
 * Pure parser for the bundled emoji dataset asset (L-03, D-664): one
 * `<CATEGORY>\t<emoji>\t<subgroup-id>` line per emoji. Blank lines and lines naming an unknown
 * category (or carrying fewer than the three columns, or an empty emoji/subgroup column) are
 * skipped, so a malformed line never crashes the panel - it just loses that one entry. The emoji
 * is taken verbatim from column 2: since D-664 the dataset carries the full RGI set, whose
 * multi-codepoint sequences (skin-tone modifiers, keycaps, ZWJ sequences, flags, FE0F forms) pass
 * through untouched. The subgroup column feeds [EmojiDataset.subgroupBlocks]; because the builder
 * emits each category's emoji in subgroup-block order, one pass builds both the flat per-category
 * lists and the contiguous blocks.
 */
object EmojiDatasetParser {
    
    private const val SEPARATOR = '\t'
    
    /**
     * Parses the raw asset text into a dataset.
     *
     * @param raw the asset file content, one `<CATEGORY>\t<emoji>\t<subgroup-id>` triple per line
     * @return a dataset with every [EmojiCategory] present, populated in file order
     */
    fun parse(raw: String): EmojiDataset {
        val byCategory = LinkedHashMap<EmojiCategory, MutableList<String>>()
        for (category in EmojiCategory.entries) {
            byCategory[category] = ArrayList()
        }
        val blocks = LinkedHashMap<EmojiCategory, MutableList<SubgroupBlock>>()
        val openBlocks = HashMap<EmojiCategory, SubgroupBlock>()
        raw.lineSequence().forEach { line -> parseLine(line, byCategory, blocks, openBlocks) }
        return EmojiDataset(byCategory, blocks)
    }
    
    private fun parseLine(
        line: String,
        byCategory: MutableMap<EmojiCategory, MutableList<String>>,
        blocks: MutableMap<EmojiCategory, MutableList<SubgroupBlock>>,
        openBlocks: MutableMap<EmojiCategory, SubgroupBlock>
    ) {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) {
            return
        }
        val parts = trimmed.split(SEPARATOR)
        if (parts.size < 3) {
            return
        }
        val category = runCatching { EmojiCategory.valueOf(parts[0]) }.getOrNull() ?: return
        val emoji = parts[1]
        val subgroupId = parts[2]
        if (emoji.isEmpty() || subgroupId.isEmpty()) {
            return
        }
        byCategory.getValue(category).add(emoji)
        // Contiguous-block accumulation: a new subgroupId starts a new block, a repeated one
        // appends to the block currently open for this category.
        val open = openBlocks[category]
        if (open == null || open.subgroupId != subgroupId) {
            val block = SubgroupBlock(subgroupId, mutableListOf(emoji))
            openBlocks[category] = block
            blocks.getOrPut(category) { mutableListOf() }.add(block)
        } else {
            (open.emoji as MutableList<String>).add(emoji)
        }
    }
}
