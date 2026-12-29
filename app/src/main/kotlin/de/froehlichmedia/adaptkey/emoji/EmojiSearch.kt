// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import de.froehlichmedia.adaptkey.language.Language

/**
 * D-703: the emoji search over several languages. The best match of an emoji decides its place:
 *
 * 1. a chip word equals the query
 * 2. a term equals it
 * 3. a word inside a term equals it
 * 4. a term or a word starts with it
 * 5. it occurs inside a word, only from [MIN_INSIDE_LENGTH] letters on
 *
 * Within one step an emoji whose name contains the word comes first, then the order of the languages counts, then the order of
 * the dataset. Of several words each has to match, and the weakest match counts.
 */
object EmojiSearch {
    
    /** The suggestion bar builds a view per result. */
    const val MAX_RESULTS = 100
    
    private const val MIN_INSIDE_LENGTH = 3
    
    private const val CHIP = 0
    private const val TERM = 1
    private const val WORD = 2
    private const val START = 3
    private const val INSIDE = 4
    private const val NONE = 5
    
    private val SPACES = Regex("\\s+")
    private val GERMAN_DIGRAPHS = mapOf("ae" to "a", "oe" to "o", "ue" to "u")
    
    /** Sorts by step, then name, language and dataset position. */
    private data class Rank(val step: Int, val name: Int, val language: Int, val position: Int) : Comparable<Rank> {
        override fun compareTo(other: Rank): Int = ORDER.compare(this, other)
        
        companion object {
            private val ORDER = compareBy(Rank::step, Rank::name, Rank::language, Rank::position)
        }
    }
    
    /**
     * @param query what the user typed
     * @param indexes the terms per language, in the order the languages count. Only emoji of the English index are found,
     *        so that a newer pack cannot bring emoji this app does not know.
     * @param baseForms the base forms of a word in a language, asked only if nothing better than a match inside a word is found
     *
     * @return the emoji without skin tones, best match first, at most [MAX_RESULTS]
     */
    fun search(query: String, indexes: Map<Language, EmojiKeywordIndex>, baseForms: (Language, String) -> List<String> = { _, _ -> emptyList() }): List<String> {
        val folded = EmojiSearchText.fold(query)
        if (folded.isEmpty()) {
            return emptyList()
        }
        val positions = HashMap<String, Int>()
        indexes[Language.ENGLISH]?.entries?.forEachIndexed { position, entry -> positions[entry.emoji] = position }
        val best = HashMap<String, Rank>()
        indexes.entries.forEachIndexed { order, (language, index) ->
            for (spelling in spellings(folded, language)) {
                collect(spelling, index, order, positions, best)
            }
        }
        if (best.values.none { it.step < INSIDE }) {
            indexes.entries.forEachIndexed { order, (language, index) ->
                for (base in baseForms(language, query.trim()).map(EmojiSearchText::fold).distinct()) {
                    // A base form only counts as a whole word: its beginning says nothing about the typed word.
                    collect(base, index, order, positions, best, WORD)
                }
            }
        }
        return best.entries.sortedBy { it.value }.take(MAX_RESULTS).map { it.key }
    }
    
    /** With "ae" for "ä" as many type it; the terms have "a" there. */
    private fun spellings(query: String, language: Language): Set<String> {
        val plain = GERMAN_DIGRAPHS.entries.fold(query) { text, (digraph, letter) -> text.replace(digraph, letter) }
        return if (language == Language.GERMAN) setOf(query, plain) else setOf(query)
    }
    
    private fun collect(
        query: String, index: EmojiKeywordIndex, language: Int, positions: Map<String, Int>, best: MutableMap<String, Rank>, weakest: Int = INSIDE
    ) {
        val words = query.split(SPACES)
        index.chipWords[query]?.let { emoji -> add(emoji, CHIP, 0, language, positions, best) }
        for (entry in index.entries) {
            val step = step(query, words, entry)
            if (step <= weakest) {
                val inName = (0 until entry.nameCount).any { stepIn(entry.terms[it], query) <= WORD }
                add(entry.emoji, step, if (inName) 0 else 1, language, positions, best)
            }
        }
    }
    
    private fun add(emoji: String, step: Int, name: Int, language: Int, positions: Map<String, Int>, best: MutableMap<String, Rank>) {
        val rank = Rank(step, name, language, positions[emoji] ?: return)
        val known = best[emoji]
        if (known == null || rank < known) {
            best[emoji] = rank
        }
    }
    
    private fun step(query: String, words: List<String>, entry: EmojiKeywordIndex.Entry): Int {
        val whole = entry.terms.minOf { stepIn(it, query) }
        if (words.size == 1 || whole <= WORD) {
            return whole
        }
        return minOf(whole, words.maxOf { word -> entry.terms.minOf { stepIn(it, word) } }.coerceAtLeast(WORD))
    }
    
    private fun stepIn(term: String, needle: String): Int {
        var best = NONE
        var at = term.indexOf(needle)
        while (at >= 0) {
            val end = at + needle.length
            val starts = at == 0 || !term[at - 1].isLetterOrDigit()
            val ends = end == term.length || !term[end].isLetterOrDigit()
            val step = when {
                needle.length == term.length -> TERM
                starts && ends -> WORD
                starts -> START
                needle.length >= MIN_INSIDE_LENGTH -> INSIDE
                else -> NONE
            }
            best = minOf(best, step)
            at = term.indexOf(needle, at + 1)
        }
        return best
    }
}
