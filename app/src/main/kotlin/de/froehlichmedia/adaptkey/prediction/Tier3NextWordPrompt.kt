// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

/**
 * D-641 M1: pure builder for the next-word prompt, in the `Tier3FamilyPrompt` pattern (the plan's
 * §2a call: Instruct + bigram injection, a deliberately rigid answer shape a 360M model can hold -
 * "a strict format fails obviously rather than subtly"). The model is asked to continue the text
 * with the known continuations first (adjusted to the sentence's casus) and then its own words,
 * comma-separated - [Tier3NextWordResponseParser] reads the answer positionally, so no labels are
 * needed in the answer.
 *
 * The context window cuts at a sentence boundary when one exists inside the budget (the user's own
 * budget question, answered in the plan §2a): the casus anchors live in the CURRENT clause, so the
 * prompt must never begin mid-sentence when a whole sentence fits instead. Kept pure so the
 * windowing and the instruction assembly are unit-testable independently of any model.
 */
object Tier3NextWordPrompt {
    
    /** Default trailing-context window in characters (bounds per-request compute; §2a: 256). */
    const val DEFAULT_MAX_CONTEXT_CHARS = 256
    
    /** How many of the model's OWN words the prompt asks for, on top of the known continuations. */
    const val EXTRA_WORDS_REQUESTED = 3
    
    /** D-641 finding 9: the ChatML system line - the answer discipline lives here, once. */
    private const val SYSTEM_LINE =
        "Du bist die Vorschlags-Engine einer deutschen Tastatur. Du antwortest ausschließlich " +
            "mit kommagetrennten deutschen Wörtern - ohne Sätze, ohne Erklärungen."
    
    /**
     * Builds the next-word prompt from a request.
     *
     * @param request the next-word request (its [Tier3NextWordRequest.sentence] is the word-end lookback)
     * @param maxContextChars the trailing-context window (must be positive)
     * @return the prompt to feed the model
     */
    fun build(request: Tier3NextWordRequest, maxContextChars: Int = DEFAULT_MAX_CONTEXT_CHARS): String {
        require(maxContextChars > 0) { "maxContextChars must be positive: $maxContextChars" }
        val context = sentenceAlignedWindow(request.sentence, maxContextChars)
        val knownLine = if (request.knownContinuations.isEmpty()) {
            ""
        } else {
            "Bekannte Fortsetzungen: ${request.knownContinuations.joinToString(", ")}\n"
        }
        val task = "Satz: $context\n" +
            knownLine +
            "Setze den Text fort: zuerst die bekannten Fortsetzungen, an den Kasus des Textes " +
            "angepasst (unverändert, wenn bereits richtig), dann $EXTRA_WORDS_REQUESTED weitere " +
            "passende Wörter. Alles mit Kommas getrennt, ohne weiteren Text."
        // D-641 finding 9 (device): the model is SmolLM2-INSTRUCT - it answers with far more answer
        // discipline inside its native ChatML frame than to an instruction appended to raw text (the
        // raw frame produced off-target words seconds late). The tokenizer encodes the special tokens
        // verbatim, and the decode loop already stops on <|im_end|>.
        return "<|im_start|>system\n" + SYSTEM_LINE + "<|im_end|>\n" +
            "<|im_start|>user\n$task<|im_end|>\n" +
            "<|im_start|>assistant\n"
    }
    
    /**
     * D-641 finding 9: true when the decoded answer already carries the full answer shape - at least
     * the known continuations plus the model's own words, comma-separated. Pure; the decode loop's
     * early-stop calls this per token, so the typical run ends after the answer words instead of
     * draining the whole token budget (the reported ~2 s pop-in).
     *
     * @param decodedText the decoded generated tokens so far
     * @param knownCount how many known continuations were injected
     * @return true when the comma-separated answer holds the expected number of words
     */
    internal fun answerShapeReached(decodedText: String, knownCount: Int): Boolean {
        val words = decodedText.split(',').count { it.isNotBlank() }
        return words >= knownCount + EXTRA_WORDS_REQUESTED
    }
    
    /**
     * The trailing [maxContextChars] window of [sentence], advanced past the first sentence boundary
     * inside it when one exists - a window that would begin mid-sentence instead begins at the next
     * complete sentence. Only sentence-end punctuation followed by whitespace (or a line break)
     * counts as a boundary; abbreviations inside a sentence are not re-detected here (the pure
     * window cannot - and a rare mid-sentence "z.B. " cut costs a little context, never correctness).
     */
    private fun sentenceAlignedWindow(sentence: String, maxContextChars: Int): String {
        val window = sentence.takeLast(maxContextChars)
        for (i in window.indices) {
            val char = window[i]
            val isBoundary = char == '\n' ||
                (char in ".!?…" && i + 1 < window.length && window[i + 1].isWhitespace())
            if (isBoundary) {
                return window.substring(i + 1).trimStart()
            }
        }
        return window
    }
}
