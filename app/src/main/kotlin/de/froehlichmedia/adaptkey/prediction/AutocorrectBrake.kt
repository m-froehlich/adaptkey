// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

/**
 * D-695 (LLM Choice for Glide and Autocorrect): keeps a correctly typed word the dictionary does not know ("gestelzt") from being
 * corrected into a similar one ("gestellt"). The mini-LLM compares both in the sentence. It only prevents corrections, it never
 * makes one.
 */
object AutocorrectBrake {
    
    /**
     * @param typed the word as typed
     * @param correction the word autocorrect wants to write instead
     *
     * @return what the model has to score: both words with a small and a capital first letter, as the case is decided later
     */
    fun spellings(typed: String, correction: String): List<String> = (variants(typed) + variants(correction)).distinct()
    
    /**
     * @param typed the word as typed
     * @param correction the word autocorrect wants to write instead
     * @param scores the model's score of every spelling from [spellings]
     * @param lead how much more likely the correction has to be, see
     *        [de.froehlichmedia.adaptkey.language.LanguageRules.llmBrakeLead]
     *
     * @return true if the typed word is to stay
     */
    fun keeps(typed: String, correction: String, scores: Map<String, Float>, lead: Float): Boolean {
        fun score(word: String): Float = variants(word).maxOf { scores.getValue(it) }
        return score(correction) - score(typed) < lead
    }
    
    private fun variants(word: String): List<String> = listOf(word, word.replaceFirstChar { it.lowercaseChar() }, word.replaceFirstChar { it.uppercaseChar() })
}
