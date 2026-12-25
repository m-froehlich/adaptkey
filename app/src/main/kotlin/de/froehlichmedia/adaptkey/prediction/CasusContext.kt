// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

/** D-694 (LLM Integration): the part of the text before a word that the mini-LLM reads. */
object CasusContext {
    
    /** How much text before the caret has to be handed over. */
    const val LOOKBACK = 256
    
    /** A long paragraph is cut at a sentence start within this many characters. The cut stays put while the sentence is typed. */
    private const val LONG = 200
    
    private const val MIN_COMPARABLE = 20
    
    private val SENTENCE_START = Regex("(?<=[.!?…] )")
    
    /**
     * @param before the text before the word, at most [LOOKBACK] characters
     *
     * @return the current line, or null if there is nothing to tell a case from: an empty line or a new sentence
     */
    fun of(before: CharSequence): String? {
        val line = before.toString().substringAfterLast('\n').trimEnd()
        if (line.isEmpty() || line.last() in ".!?…" || line.none { it.isLetter() }) {
            return null
        }
        if (before.length < LOOKBACK || '\n' in before) {
            return "\n" + line
        }
        // The window is full, so its first word may be cut in half.
        val start = SENTENCE_START.findAll(line).map { it.range.first }.firstOrNull { it >= line.length - LONG && it < line.length }
            ?: (line.indexOf(' ') + 1)
        return "\n" + line.substring(start)
    }
    
    /**
     * @param text a text returned by [of]
     * @param before the end of the text before the word, maybe shorter than [LOOKBACK]
     *
     * @return whether both mean the same place, so that no longer text has to be read to find out
     */
    fun isSamePlace(text: String, before: String): Boolean {
        val line = before.substringAfterLast('\n').trimEnd()
        return if ('\n' in before) text == "\n" + line else line.length >= MIN_COMPARABLE && text.endsWith(line) || text == "\n" + line
    }
}
