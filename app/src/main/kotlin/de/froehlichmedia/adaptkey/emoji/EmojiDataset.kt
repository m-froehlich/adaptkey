// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

/**
 * One contiguous subgroup block of a category's emoji list (D-664): the parser guarantees that
 * every category's emoji arrive in subgroup-block order, so [emoji] is a contiguous slice of the
 * category's flat list. [representative] is the block's first emoji - the glyph the panel's
 * filter chip shows (machine-chosen, never user-facing text, so no strings are involved).
 */
data class SubgroupBlock(val subgroupId: String, val emoji: List<String>) {
    val representative: String
        get() = emoji.first()
}

/**
 * The bundled emoji dataset (L-03, D-664), grouped by [EmojiCategory] in curation order.
 *
 * @property byCategory every [EmojiCategory] mapped to its emoji; a category with no entries maps
 *           to an empty list rather than being absent. The lists carry the full RGI set since
 *           D-664 (3,963 entries incl. all skin-tone/keycap/ZWJ/flag sequences) in subgroup-block
 *           order - the order the panel's "all" grid and every consumer read.
 * @property subgroupBlocks per category, the emoji of §3.3's contiguous subgroup blocks in official
 *           order - the panel's subgroup filter chips slice the grid by them. Empty when the
 *           parser found no subgroup data (a legacy/absent asset degrades to the flat view).
 */
data class EmojiDataset(
    val byCategory: Map<EmojiCategory, List<String>>,
    val subgroupBlocks: Map<EmojiCategory, List<SubgroupBlock>> = emptyMap()
) {
    
    /**
     * @return true when every category is empty
     */
    fun isEmpty(): Boolean = byCategory.values.all { it.isEmpty() }
    
    companion object {
        
        /** An empty dataset, used when the bundled asset is missing or unparseable. */
        val EMPTY = EmojiDataset(emptyMap())
    }
}
