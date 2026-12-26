// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.glide

/**
 * D-695 (LLM Choice for Glide): when the mini-LLM may decide between the words of a glide stroke. "dich" and "doch" have nearly the
 * same shape, but only one of them fits into the sentence. The limits are measured, see the plan.
 */
object GlideChoice {
    
    private const val MAX_WORDS = 5
    
    /** In key pitches: a word whose shape fits worse than the best one by more than this is no close case. */
    private const val MAX_SHAPE_GAP = 0.15
    
    /**
     * @param candidates the words of the stroke, the best one first
     * @param keyPitch the smallest distance of two keys
     * @param isProtected whether a word may not be replaced, such as a learned name the model cannot know
     *
     * @return the words to compare, the best one first; empty if there is nothing to decide
     */
    fun closeWords(candidates: List<GlideCandidate>, keyPitch: Double, isProtected: (String) -> Boolean): List<String> {
        val top = candidates.firstOrNull() ?: return emptyList()
        val close = candidates.take(MAX_WORDS).filter { it.geometricCost - top.geometricCost <= MAX_SHAPE_GAP * keyPitch }
        return if (close.size < 2 || isProtected(top.word)) emptyList() else close.map { it.word }
    }
    
    /**
     * The spellings the model has to score. Each word also counts with a small first letter: the dictionary keeps only one
     * spelling, so "Glaube" would lose in "ich glaube" although the stroke may well mean it.
     *
     * @param words the words from [closeWords]
     *
     * @return the spellings, each one once
     */
    fun spellings(words: List<String>): List<String> = words.flatMap { listOf(it, small(it)) }.distinct()
    
    /**
     * @param words the words from [closeWords]
     * @param scores the model's score of every spelling from [spellings]
     * @param lead how clearly the model has to prefer another word, see
     *        [de.froehlichmedia.adaptkey.language.LanguageRules.llmGlideLead]
     *
     * @return the word to take instead of the first one, or null to keep that
     */
    fun better(words: List<String>, scores: Map<String, Float>, lead: Float): String? {
        val byWord = words.map { maxOf(scores.getValue(it), scores.getValue(small(it))) }
        val best = byWord.indices.maxBy { byWord[it] }
        return if (byWord[best] - byWord[0] >= lead) words[best] else null
    }
    
    private fun small(word: String): String = word.replaceFirstChar { it.lowercaseChar() }
}
