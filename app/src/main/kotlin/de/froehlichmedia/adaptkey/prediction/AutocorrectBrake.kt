// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import de.froehlichmedia.adaptkey.suggestion.ForeignNearMiss

/**
 * D-695 (LLM Choice for Glide and Autocorrect): keeps a correctly typed word the dictionary does not know ("gestelzt") from being
 * corrected into a similar one ("gestellt"). The mini-LLM compares both in the sentence. It never makes a correction of its own, but
 * D-698 among several equally close ones it may prefer another than the most frequent one, and D-687 it may bring about one that was
 * only offered, see [ForeignNearMiss.Verdict.OFFER].
 */
object AutocorrectBrake {
    
    /** How much more likely another equally close word has to be than the most frequent one. Measured, see the plan. */
    private const val CHOICE_LEAD = 4f
    
    // D-687, measured, see the plan `foreign-near-miss-words.md`.
    private const val OFFER_LEAD = 8f
    private const val RATIO_LEAD = 6f
    private const val SLIP_LEAD = 2f
    
    /**
     * @param nearMiss the decision about a word another language knows
     *
     * @return how much more likely than the typed word its target has to be. It is large where nothing but the frequency, or nothing
     *         at all, speaks for a slip.
     */
    fun leadFor(nearMiss: ForeignNearMiss.Result): Float = when {
        nearMiss.verdict == ForeignNearMiss.Verdict.OFFER -> OFFER_LEAD
        nearMiss.reason == ForeignNearMiss.Reason.RATIO && nearMiss.target.kind == ForeignNearMiss.Kind.ADJACENT_KEY -> RATIO_LEAD
        else -> SLIP_LEAD
    }
    
    /**
     * @param typed the word as typed
     * @param corrections the word autocorrect wants to write instead, and the equally close ones
     *
     * @return what the model has to score: all words with a small and a capital first letter, as the case is decided later
     */
    fun spellings(typed: String, corrections: List<String>): List<String> = (listOf(typed) + corrections).flatMap(::variants).distinct()
    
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
        return score(correction, scores) - score(typed, scores) < lead
    }
    
    /**
     * @param corrections the word autocorrect wants to write, and the equally close ones
     * @param scores the model's score of every spelling from [spellings]
     *
     * @return the word to write: the first one unless another one is clearly more likely in the sentence
     */
    fun choose(corrections: List<String>, scores: Map<String, Float>): String {
        val best = corrections.maxBy { score(it, scores) }
        return if (score(best, scores) - score(corrections.first(), scores) >= CHOICE_LEAD) best else corrections.first()
    }
    
    private fun score(word: String, scores: Map<String, Float>): Float = variants(word).maxOf { scores.getValue(it) }
    
    private fun variants(word: String): List<String> = listOf(word, word.replaceFirstChar { it.lowercaseChar() }, word.replaceFirstChar { it.uppercaseChar() })
}
