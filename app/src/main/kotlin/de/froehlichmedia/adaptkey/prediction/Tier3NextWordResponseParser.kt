// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

/**
 * D-641 M1: the parsed answer to a [Tier3NextWordRequest] - the model's comma-separated continuation
 * words, split by identity: [knownForms] are the answer items that case-insensitively CLAIM one of
 * the request's known continuations (the model returned that word unchanged or in a casing echo),
 * [newWords] are the model's own words beyond them. [candidates] carries the combined list with
 * rank-descending confidences.
 *
 * A genuinely casus-adjusted form ("Wald" -> "Waldes") matches nothing and therefore surfaces as an
 * LLM-only candidate - which is exactly the bar treatment the §2a design gives it (own chip, amber),
 * and any store-known surface it resolves to re-combines with its window twin in the merge. The
 * identity-claiming split (built initially as a purely positional one) cannot be broken by the model
 * omitting or reordering its answer: a dropped item just leaves its known slot unclaimed.
 */
data class Tier3NextWordAnswer(
    val candidates: List<Tier3Suggestion>,
    val knownCount: Int,
    val raw: String = ""
) {
    
    /** The claimed known continuations (the model echoed them, casus-adjusted or unchanged). */
    val knownForms: List<Tier3Suggestion> get() = candidates.take(knownCount)
    
    /** The model's own words beyond the known continuations. */
    val newWords: List<Tier3Suggestion> get() = candidates.drop(knownCount)
    
    companion object {
        
        /** The empty answer: nothing usable was produced (an inert backend or a failed generation). */
        val EMPTY = Tier3NextWordAnswer(emptyList(), 0)
    }
}

/**
 * Pure parser that turns the raw next-word generation into the [Tier3NextWordAnswer]
 * (D-641 M1, the `Tier3FamilyPrompt` rigid-format discipline: the answer is one comma-separated
 * list - anything else in the generation fails obviously into fewer or empty candidates, never into
 * subtly wrong ones).
 *
 * Item rules: a comma item must be a single word (embedded whitespace drops the whole item), must
 * carry at least two characters, and must consist of letters plus the D-544 apostrophe (a contracted
 * form like "geht's" stays one word). Each item claims at most one known continuation
 * (case-insensitively, first unclaimed match); everything unclaimed is a model-own word, deduped
 * against itself, the claimed forms and the context word itself (offering "den" after "den" is
 * noise, not a prediction), capped to [parse]'s maxNewWords. Kept Android-free and deterministic.
 */
object Tier3NextWordResponseParser {
    
    /**
     * Parses a generation into the answer.
     *
     * @param request the request the generation answers (its [Tier3NextWordRequest.knownContinuations]
     *        define the claimable known forms; its [Tier3NextWordRequest.previousWord] is excluded)
     * @param generated the raw text the model produced after the prompt
     * @param maxNewWords the maximum number of the model's OWN words to surface (>= 0)
     * @return the answer; empty when nothing usable was produced
     */
    fun parse(request: Tier3NextWordRequest, generated: String, maxNewWords: Int): Tier3NextWordAnswer {
        require(maxNewWords >= 0) { "maxNewWords must not be negative: $maxNewWords" }
        // D-641 device round: the raw generation travels with the answer, truncated and newline-flattened,
        // so the diagnostic log can show WHAT the model actually said when the candidates come out empty
        // or nonsensical - the single most valuable line for judging prompt/model quality on a device.
        val raw = generated.take(RAW_LOG_MAX_CHARS).replace("\n", " ")
        val items = generated.split(',', '\n')
            .map { it.trim() }
            .filter { isUsableWord(it) }
        val previous = request.previousWord?.lowercase()
        val knownLower = request.knownContinuations.map { it.lowercase() }
        val claimed = BooleanArray(knownLower.size)
        val knownForms = ArrayList<Tier3Suggestion>()
        val newWords = ArrayList<Tier3Suggestion>()
        val seen = HashSet<String>()
        for (item in items) {
            val lower = item.lowercase()
            if (lower == previous || !seen.add(lower)) {
                continue
            }
            var knownIndex = -1
            for (i in knownLower.indices) {
                if (!claimed[i] && knownLower[i] == lower) {
                    knownIndex = i
                    break
                }
            }
            if (knownIndex >= 0) {
                claimed[knownIndex] = true
                knownForms.add(Tier3Suggestion(item, 1.0))
            } else if (newWords.size < maxNewWords) {
                newWords.add(Tier3Suggestion(item, 1.0))
            }
        }
        val combined = knownForms + newWords
        val size = combined.size
        val ranked = combined.mapIndexed { index, suggestion ->
            suggestion.copy(confidence = rankConfidence(index, size))
        }
        return Tier3NextWordAnswer(ranked, knownForms.size, raw)
    }
    
    /** One single word of at least two characters: letters plus the D-544 apostrophe, nothing else. */
    private fun isUsableWord(item: String): Boolean {
        if (item.isEmpty() || item.contains(' ')) {
            return false
        }
        if (item.length < MIN_LENGTH) {
            return false
        }
        return item.all { it.isLetter() || it == '\'' || it == '\u2019' }
    }
    
    private fun rankConfidence(index: Int, size: Int): Double {
        return (size - index).toDouble() / size
    }
    
    private const val MIN_LENGTH = 2
    
    /** The raw generation is kept for the diagnostic log, this many characters at most. */
    const val RAW_LOG_MAX_CHARS = 240
}
