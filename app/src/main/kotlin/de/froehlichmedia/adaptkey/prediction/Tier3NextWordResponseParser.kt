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
    val raw: String = "",
    /** How many candidates the echo filter dropped (the Qwen3 echo finding): the count that
     *  separates "the model said nothing usable" from "the model echoed and the filter caught it". */
    val echoDropped: Int = 0,
    /** True when the loop filter killed the answer: the continuation repeats its OWN word-run
     *  (a trigram occurring twice - the device round 4 signature "Wir haben uns für Wir haben
     *  uns für Wir", only partially context words, so the echo filter cannot own it). */
    val loopDetected: Boolean = false,
    /** The backend's word-choice confidence for the continuation's head (the top-1 softmax
     *  probability over the first word-start distribution, 0..1), or -1.0 when the backend
     *  reports none. The parser never sets it - a backend may (the model-agnostic default). */
    val modelConfidence: Double = -1.0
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
 * after "den" is noise, not a prediction) are dropped, and - **the Qwen3 echo finding (device
 * round 3)** - so is every word that already stands in the model's own context window (the
 * sentence-aligned prompt window): a 0.6B base model on a repetitive context sometimes parrots
 * its context word for word ("Wir treffen uns am Wir treffen uns am Wir"), and a word the model
 * just had in front of it is the echo, never the prediction. **The loop filter (device round 4):**
 * the model's remaining degeneration class repeats its OWN word-run ("Wir haben uns für Wir
 * haben uns für Wir" - only partially context words, so the echo filter cannot own it); a
 * TRIGRAM occurring twice in the continuation is the loop signature and kills the whole answer
 * (a bigram would be too sharp - the good "nicht nur für die Schüler, sondern auch für die
 * Lehr" repeats the bigram "für die"). Duplicates de-duplicated, everything
 * capped to [parse]'s maxWords and given rank-descending confidences. Kept Android-free and
 * deterministic.
 */
object Tier3NextWordResponseParser {
    
    /**
     * Parses a generation into the answer.
     *
     * @param request the request the generation answers (its [Tier3NextWordRequest.previousWord] is
     *        excluded as noise - offering the context word back is not a prediction; the echo filter
     *        widens this to every word of the model's own prompt window)
     * @param generated the raw text the model produced after the prompt
     * @param maxWords the maximum number of candidate words to surface (>= 0)
     * @return the answer; empty when nothing usable was produced (including a fully echoed
     *         generation - [Tier3NextWordAnswer.echoDropped] carries the diagnostic count)
     */
    fun parse(request: Tier3NextWordRequest, generated: String, maxWords: Int): Tier3NextWordAnswer {
        require(maxWords >= 0) { "maxWords must not be negative: $maxWords" }
        // D-641 device round: the raw generation travels with the answer, truncated and newline-flattened,
        // so the diagnostic log can show WHAT the model actually said when the candidates come out empty
        // or nonsensical - the single most valuable line for judging model quality on a device.
        val raw = generated.take(RAW_LOG_MAX_CHARS).replace("\n", " ")
        val previous = request.previousWord?.lowercase()
        // The echo filter's set: the words of the EXACT window the model saw (the sentence-aligned
        // prompt window - the model can only parrot what was in front of it; a word from before the
        // window's sentence cut was never fed and stays offerable).
        val contextWords = contextWordSet(Tier3NextWordPrompt.build(request))
        val candidates = ArrayList<Tier3Suggestion>()
        val seen = HashSet<String>()
        var echoDropped = 0
        
        // The loop filter's rolling state (device round 4): the trigram over the RAW word
        // sequence - echo-dropped and previous words included, since the loop repeats the
        // model's own OUTPUT, not the candidate list.
        val seenTrigrams = HashSet<String>()
        var prev2: String? = null
        var prev1: String? = null
        
        fun offer(word: String): Boolean {
            if (candidates.size >= maxWords) {
                return false
            }
            if (word.length < MIN_LENGTH) {
                return false
            }
            val lower = word.lowercase()
            if (lower == previous || !seen.add(lower)) {
                return false
            }
            if (contextWords.contains(lower)) {
                echoDropped++
                return false
            }
            candidates.add(Tier3Suggestion(word, 1.0))
            return candidates.size >= maxWords
        }
        
        fun completesLoop(word: String): Boolean {
            val lower = word.lowercase()
            val p2 = prev2
            val p1 = prev1
            if (p2 != null && p1 != null && !seenTrigrams.add("$p2 $p1 $lower")) {
                return true
            }
            prev2 = prev1
            prev1 = lower
            return false
        }
        
        var capReached = false
        var word = StringBuilder()
        for (ch in generated) {
            if (ch.isLetter() || ch == '\'' || ch == '\u2019') {
                word.append(ch)
            } else if (word.isNotEmpty()) {
                val w = word.toString()
                if (completesLoop(w)) {
                    return Tier3NextWordAnswer(emptyList(), raw, echoDropped, loopDetected = true)
                }
                // The cap caps the CANDIDATES, not the loop detection: the scan continues so
                // the trigram check sees the whole generation (the echo's repeat can lie
                // beyond the capped candidates - caught by the round-7 count change).
                if (!capReached && offer(w)) {
                    capReached = true
                }
                word = StringBuilder()
            }
        }
        if (word.isNotEmpty()) {
            val w = word.toString()
            if (completesLoop(w)) {
                return Tier3NextWordAnswer(emptyList(), raw, echoDropped, loopDetected = true)
            }
            if (!capReached) {
                offer(w)
            }
        }
        return finish(candidates, raw, echoDropped)
    }
    
    /**
     * The lowercase word set of a context text, extracted with the parser's own word rule (a
     * letter run plus the apostrophe, at least [MIN_LENGTH] characters) - the echo filter's set.
     */
    internal fun contextWordSet(context: String): Set<String> {
        val words = HashSet<String>()
        var word = StringBuilder()
        fun collect() {
            if (word.isNotEmpty()) {
                val w = word.toString()
                if (w.length >= MIN_LENGTH) {
                    words.add(w.lowercase())
                }
                word = StringBuilder()
            }
        }
        for (ch in context) {
            if (ch.isLetter() || ch == '\'' || ch == '\u2019') {
                word.append(ch)
            } else {
                collect()
            }
        }
        collect()
        return words
    }
    
    /** Ranks the collected candidates and packs them into the answer with the diagnostic raw text. */
    private fun finish(candidates: ArrayList<Tier3Suggestion>, raw: String, echoDropped: Int): Tier3NextWordAnswer {
        val size = candidates.size
        val ranked = candidates.mapIndexed { index, suggestion ->
            suggestion.copy(confidence = (size - index).toDouble() / size)
        }
        return Tier3NextWordAnswer(ranked, raw, echoDropped)
    }
    
    private const val MIN_LENGTH = 2
    
    /** The raw generation is kept for the diagnostic log, this many characters at most. */
    const val RAW_LOG_MAX_CHARS = 240
}
