// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import de.froehlichmedia.adaptkey.language.Language

/**
 * Pure parser for `emoji.tsv` (L-03, D-317, D-703), the emoji search terms of one language:
 *
 * - `S<TAB>emoji<TAB>name|term|...`: a search line
 * - `C<TAB>word<TAB>emoji`: a chip word (D-682)
 *
 * Every other line is skipped, so a malformed file never breaks the search and the format can grow.
 */
object EmojiKeywordParser {
    
    private const val SEARCH_LINE = "S"
    private const val CHIP_LINE = "C"
    
    /**
     * @param lines the lines of the file
     * @param language the language of the terms; Serbian ones are additionally indexed in Latin letters
     *
     * @return the index, empty if no line is usable
     */
    fun parse(lines: Sequence<String>, language: Language): EmojiKeywordIndex {
        val entries = ArrayList<EmojiKeywordIndex.Entry>()
        val chipWords = HashMap<String, String>()
        for (line in lines) {
            val fields = line.trimEnd('\r').split('\t')
            if (fields.size != 3 || fields[1].isBlank() || fields[2].isBlank()) {
                continue
            }
            when (fields[0]) {
                SEARCH_LINE -> entry(fields[1], fields[2], language)?.let(entries::add)
                CHIP_LINE -> spellings(fields[1], language).forEach { chipWords[it] = fields[2] }
            }
        }
        return EmojiKeywordIndex(entries, chipWords)
    }
    
    private fun entry(emoji: String, field: String, language: Language): EmojiKeywordIndex.Entry? {
        val terms = field.split('|').filter { it.isNotBlank() }.map { spellings(it, language) }
        if (terms.isEmpty()) {
            return null
        }
        return EmojiKeywordIndex.Entry(emoji, terms.flatten().distinct(), terms.first().size)
    }
    
    private fun spellings(term: String, language: Language): List<String> {
        val folded = EmojiSearchText.fold(term)
        if (language != Language.SERBIAN) {
            return listOf(folded)
        }
        return listOf(folded, EmojiSearchText.fold(EmojiSearchText.serbianLatin(term.lowercase()))).distinct()
    }
}
