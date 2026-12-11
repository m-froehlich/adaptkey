// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

/**
 * Pure parser that turns a raw tier-3 continuation string into ranked candidate words (§9).
 *
 * The mini-LLM produces free text continuing the prompt; this extracts usable word candidates from it:
 * if the continuation begins with letters it completes the current token (`"wor"` + `"ld"` →
 * `"world"`). **D-641 finding 8 (device):** with a composing token the refinement yields ONLY that
 * completion — the model's continuation beyond the letter head is next-word material, and the
 * dedicated next-word path owns that production (surfacing model "next words" as chips while the user
 * is still typing a word was the reported misbehaviour). Only the empty-input contract keeps the
 * D-4xx-era continuation-words behavior. Candidates are de-duplicated, capped, and given
 * rank-descending confidences.
 *
 * The confidences are **rank-derived**, not true model probabilities — a text-only continuation carries
 * no token scores. A scored decode (top-k over the first-token logits) can supply real confidences later
 * without changing this contract. Kept Android-free and deterministic so it is fully unit-testable.
 */
object Tier3ResponseParser {
    
    /**
     * Parses a continuation into ranked candidates.
     *
     * @param input the current composing token the continuation follows
     * @param generated the raw text the model produced after the prompt
     * @param maxCandidates the maximum number of candidates to return (>= 0)
     * @return the candidate words, most confident first; empty when nothing usable was produced
     */
    fun parse(input: String, generated: String, maxCandidates: Int): List<Tier3Suggestion> {
        require(maxCandidates >= 0) { "maxCandidates must not be negative: $maxCandidates" }
        if (maxCandidates == 0) {
            return emptyList()
        }
        val words = ArrayList<String>()
        val firstBoundary = generated.indexOfFirst { !it.isLetter() }
        val head = if (firstBoundary < 0) generated else generated.substring(0, firstBoundary)
        if (head.isNotEmpty()) {
            // A letter-initial continuation completes the current token; otherwise it stands alone.
            words.add(if (input.isNotEmpty()) input + head else head)
        }
        if (input.isEmpty()) {
            // The empty-input contract: continuation words are next-word predictions. The refine
            // reality never passes an empty input (input IS the composing token), and finding 8
            // removed the next-word spillover for the composing case - the next-word path owns it.
            val rest = if (firstBoundary < 0) "" else generated.substring(firstBoundary)
            for (word in rest.split(NON_LETTER)) {
                if (word.isNotEmpty()) {
                    words.add(word)
                }
            }
        }
        val unique = words.distinct().take(maxCandidates)
        return unique.mapIndexed { index, word -> Tier3Suggestion(word, rankConfidence(index, unique.size)) }
    }
    
    private fun rankConfidence(index: Int, size: Int): Double {
        return (size - index).toDouble() / size
    }
    
    private val NON_LETTER = Regex("[^\\p{L}]+")
}
