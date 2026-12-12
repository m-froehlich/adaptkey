// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

/**
 * Pure builder for the next-word prompt (D-641 M1).
 *
 * **D-641 finding 10 (device):** the prompt is the RAW trailing context and nothing else - no ChatML
 * frame, no instruction, no known-continuation injection. The device evidence: the 360M Instruct
 * model ignored the comma-list instruction entirely and echoed the context document, while its RAW
 * continuations were exactly the value ("Der Anstrich eines grünen " -> "Tors.", casus and all). The
 * model's own continuation words become the candidates; agreement with the window happens in the
 * merge, not in the prompt. (Finding 9's ChatML/early-stop frame is documented history - the frame
 * was structurally sound, the model just does not follow instructions at this size.)
 *
 * The context window cuts at a sentence boundary when one exists inside the budget (the user's own
 * budget question, answered in the plan §2a): the casus anchors live in the CURRENT clause, so the
 * prompt must never begin mid-sentence when a whole sentence fits instead. Kept pure so the
 * windowing is unit-testable independently of any model.
 */
object Tier3NextWordPrompt {
    
    /** Default trailing-context window in characters (bounds per-request compute; §2a: 256). */
    const val DEFAULT_MAX_CONTEXT_CHARS = 256
    
    /**
     * Builds the raw continuation prompt from a request.
     *
     * @param request the next-word request (its [Tier3NextWordRequest.sentence] is the word-end lookback,
     *        already ending in the committed delimiter space)
     * @param maxContextChars the trailing-context window (must be positive)
     * @return the context to feed the model, capped to the last [maxContextChars] characters
     */
    fun build(request: Tier3NextWordRequest, maxContextChars: Int = DEFAULT_MAX_CONTEXT_CHARS): String {
        require(maxContextChars > 0) { "maxContextChars must be positive: $maxContextChars" }
        // The document-shape guard (the Qwen3 device rounds 3-4): a window that still spans
        // multiple line breaks is a glued note - the base model echoes/loops it (measured on
        // the device AND reproduced on the desktop) - so it collapses to the current line, the
        // shape the model answers with casus-correct grammar. One break (the prose wrap) stays.
        return Tier3ContextShape.currentLineWhenDocument(
            sentenceAlignedWindow(request.sentence, maxContextChars)
        )
    }
    
    /**
     * D-641 finding 9/10: true when the decoded generation already carries the wanted number of
     * words (letter runs) - the decode loop's early-stop calls this per token, so a raw continuation
     * ends as soon as the candidate words exist instead of draining the whole token budget (the
     * reported ~2 s pop-in).
     *
     * @param decodedText the decoded generated tokens so far
     * @param wantedWords how many candidate words the answer needs
     * @return true when the generated text holds at least that many words
     */
    internal fun answerShapeReached(decodedText: String, wantedWords: Int): Boolean {
        var words = 0
        var inWord = false
        for (ch in decodedText) {
            if (ch.isLetter()) {
                if (!inWord) {
                    inWord = true
                    words++
                    if (words >= wantedWords) {
                        return true
                    }
                }
            } else {
                inWord = false
            }
        }
        return false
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