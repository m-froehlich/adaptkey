// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import de.froehlichmedia.adaptkey.capitalisation.CasingRulesRegistry
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech
import de.froehlichmedia.adaptkey.language.Language

/** D-692: the first letter's case in the edit dialog of the Learned Words editor. */
object LearnedWordCasing {
    
    private val NOMINAL = setOf(PartOfSpeech.NOUN, PartOfSpeech.PROPER_NOUN)
    
    /**
     * Adapts the first letter to categories the user has just changed. A word that is a noun or name and nothing else (but
     * [PartOfSpeech.OTHER]) is capitalised, one that is neither is written small. A word with both readings stays as it is, since
     * the keyboard offers both cases for it.
     *
     * Only German capitalises its nouns. In other languages the category noun alone therefore changes nothing. A word with a
     * capital after the first letter ("TK", "iPhone") has a spelling of its own and stays, too.
     *
     * @param word the word as it stands in the text field
     * @param categories the categories ticked now
     * @param language the language of the word
     *
     * @return the word, its first letter adapted if necessary
     */
    fun adapt(word: String, categories: Set<PartOfSpeech>, language: Language): String {
        if (categories.isEmpty() || word.drop(1).any { it.isUpperCase() }) {
            return word
        }
        val casing = CasingRulesRegistry.rulesFor(language)
        val nominal = categories.intersect(NOMINAL)
        return when {
            nominal.isEmpty() -> sameWord(word, casing.lowercaseFirst(word))
            (categories - NOMINAL - PartOfSpeech.OTHER).isNotEmpty() -> word
            PartOfSpeech.PROPER_NOUN in nominal || language == Language.GERMAN -> sameWord(word, casing.uppercaseFirst(word))
            else -> word
        }
    }
    
    /**
     * Switches the first letter's case.
     *
     * @param word the word as it stands in the text field
     * @param language the language of the word
     *
     * @return the word with the other case of its first letter, or the word itself if that letter has no case
     */
    fun toggle(word: String, language: Language): String {
        val casing = CasingRulesRegistry.rulesFor(language)
        val isUpper = word.firstOrNull()?.isUpperCase() ?: return word
        return sameWord(word, if (isUpper) casing.lowercaseFirst(word) else casing.uppercaseFirst(word))
    }
    
    /** The store finds a word by its lower-cased form, so a change that touches that form (Turkish "I") would lose the entry. */
    private fun sameWord(word: String, changed: String): String = if (changed.lowercase() == word.lowercase()) changed else word
}
