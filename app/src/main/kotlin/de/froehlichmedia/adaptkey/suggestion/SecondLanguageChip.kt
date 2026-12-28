// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

/**
 * D-684: which word of the second language the bar offers beside those of the active one, and where.
 *
 * It decides by the typed letters alone, never by the detected language: the text around a foreign word is in the active
 * language, and that is just the case this chip is for. The frequencies of the two languages are never compared.
 */
object SecondLanguageChip {
    
    /** From this many letters on a word is offered; fewer would disturb the active language too often, see SecondLanguageChipTest. */
    const val MIN_LENGTH = 4
    
    /** How frequent a word must be in its own language. */
    const val MIN_FREQUENCY = 300L
    
    /** The chip's place in the bar, counted from zero. */
    const val POSITION = 2
    
    /**
     * @param typed the letters typed so far
     * @param active the provider of the language the word belongs to
     * @param second the provider of the second language
     * @param includeSlips whether to look for one-key slips as well, which takes longer
     * @param bundledOnly whether learned words must not be used (D-669)
     * @param isCancelled polled during the search; once true the result is worthless
     *
     * @return the best completion, otherwise the best word one neighbouring key away, or null
     */
    fun choose(
        typed: String,
        active: SuggestionProvider,
        second: SuggestionProvider,
        includeSlips: Boolean,
        bundledOnly: Boolean,
        isCancelled: () -> Boolean = { false }
    ): Suggestion? {
        if (typed.length < MIN_LENGTH || !typed.all { it.isLetter() || it == '\'' }) {
            return null
        }
        val completion = second.suggestionsFor(typed, null, null, includeExpensiveFallbacks = false, bundledOnly = bundledOnly, isCancelled = isCancelled)
            .firstOrNull { isOffered(it, typed, second) }
        if (completion != null || !includeSlips || isCancelled()) {
            return completion
        }
        // A word either language knows, or the beginning of one of the active language, is no slip.
        if (active.isKnownWord(typed) || second.isKnownWord(typed) ||
            active.suggestionsFor(typed, null, null, includeExpensiveFallbacks = false, isCancelled = isCancelled).isNotEmpty()
        ) {
            return null
        }
        return second.neighbouringKeyWords(typed, bundledOnly, isCancelled).firstOrNull { isOffered(it, typed, second) }
    }
    
    private fun isOffered(suggestion: Suggestion, typed: String, second: SuggestionProvider): Boolean {
        return !suggestion.word.equals(typed, ignoreCase = true) && second.frequencyOf(suggestion.word) >= MIN_FREQUENCY
    }
    
    /**
     * @param items the bar without the chip
     * @param chip the chip
     * @param maxSuggestions the most entries the bar may have (C-03)
     * @param fold makes two spellings of the same word equal
     *
     * @return the bar with [chip] in third place, or [items] if they already offer the word
     */
    fun insert(
        items: List<SuggestionController.DisplayItem>,
        chip: SuggestionController.DisplayItem,
        maxSuggestions: Int,
        fold: (String) -> String
    ): List<SuggestionController.DisplayItem> {
        val word = fold(chip.word)
        if (items.any { fold(it.word) == word }) {
            return items
        }
        val kept = if (items.size >= maxSuggestions) items.dropLast(1) else items
        val position = minOf(POSITION, kept.size)
        return kept.take(position) + chip + kept.drop(position)
    }
}
