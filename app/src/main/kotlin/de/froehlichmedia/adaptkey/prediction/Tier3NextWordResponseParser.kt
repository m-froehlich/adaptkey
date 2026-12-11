// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

/**
 * D-641 M1: the parsed answer to a [Tier3NextWordRequest] - the model's raw continuation words as
 * ranked candidates. **D-641 finding 10 (device):** the candidates are simply the FIRST words of the
 * raw continuation (the model continues the context text; its continuation words ARE the
 * predictions) - the comma-answer protocol with known-form claiming is gone with the known
 * continuation injection that demanded it.
 */
data class Tier3NextWordAnswer(
    val candidates: List<Tier3Suggestion>,
    val raw: String = ""
) {
    companion object {
        
        /** The empty answer: nothing usable was produced (an inert backend or a failed generation). */
        val EMPTY = Tier3NextWordAnswer(emptyList())
    }
}

/**
 * Pure parser that turns the raw next-word continuation into the [Tier3NextWordAnswer]
 * (**D-641 finding 10:** raw continuation mode - the model continues the context text and its first
 * words are the predictions; no answer protocol, no known-form claiming. The device evidence: the
 * 360M Instruct model ignored the comma-list instruction entirely and echoed the context document,
 * while its raw continuations were exactly the value).
 *
 * Word rules: a word is a letter run plus the D-544 apostrophe (a contracted form like "geht's"
 * stays one word), at least two characters; words equal to the context word itself (offering "den"
 * after "den" is noise, not a prediction) are dropped, duplicates de-duplicated, everything capped
 * to [parse]'s maxWords and given rank-descending confidences. Kept Android-free and deterministic.
 */
object Tier3NextWordResponseParser {
    
    /**
     * Parses a generation into the answer.
     *
     * @param request the request the generation answers (its [Tier3NextWordRequest.previousWord] is
     *        excluded as noise - offering the context word back is not a prediction)
     * @param generated the raw text the model produced after the prompt
     * @param maxWords the maximum number of candidate words to surface (>= 0)
     * @return the answer; empty when nothing usable was produced
     */
    fun parse(request: Tier3NextWordRequest, generated: String, maxWords: Int): Tier3NextWordAnswer {
        require(maxWords >= 0) { "maxWords must not be negative: $maxWords" }
        // D-641 device round: the raw generation travels with the answer, truncated and newline-flattened,
        // so the diagnostic log can show WHAT the model actually said when the candidates come out empty
        // or nonsensical - the single most valuable line for judging model quality on a device.
        val raw = generated.take(RAW_LOG_MAX_CHARS).replace("\n", " ")
        val previous = request.previousWord?.lowercase()
        val candidates = ArrayList<Tier3Suggestion>()
        val seen = HashSet<String>()
        var word = StringBuilder()
        for (ch in generated) {
            if (ch.isLetter() || ch == '\'' || ch == '\u2019') {
                word.append(ch)
            } else if (word.isNotEmpty()) {
                if (addWord(candidates, seen, word.toString(), previous, maxWords)) {
                    return finish(candidates, raw)
                }
                word = StringBuilder()
            }
        }
        if (word.isNotEmpty()) {
            addWord(candidates, seen, word.toString(), previous, maxWords)
        }
        return finish(candidates, raw)
    }
    
    /** Adds one candidate; returns true when the cap is reached and parsing can stop early. */
    private fun addWord(
        candidates: ArrayList<Tier3Suggestion>,
        seen: HashSet<String>,
        word: String,
        previousLower: String?,
        maxWords: Int
    ): Boolean {
        if (candidates.size >= maxWords) {
            return false
        }
        if (word.length < MIN_LENGTH) {
            return false
        }
        val lower = word.lowercase()
        if (lower == previousLower || !seen.add(lower)) {
            return false
        }
        candidates.add(Tier3Suggestion(word, 1.0))
        return candidates.size >= maxWords
    }
    
    /** Ranks the collected candidates and packs them into the answer with the diagnostic raw text. */
    private fun finish(candidates: ArrayList<Tier3Suggestion>, raw: String): Tier3NextWordAnswer {
        val size = candidates.size
        val ranked = candidates.mapIndexed { index, suggestion ->
            suggestion.copy(confidence = (size - index).toDouble() / size)
        }
        return Tier3NextWordAnswer(ranked, raw)
    }
    
    private const val MIN_LENGTH = 2
    
    /** The raw generation is kept for the diagnostic log, this many characters at most. */
    const val RAW_LOG_MAX_CHARS = 240
}
