// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.proofread

import de.froehlichmedia.adaptkey.gesture.WordExtent

/**
 * D-673 (Proofread Panel): decides what the dictionary has to forget and to learn once corrections get into the field. AdaptKey learned
 * the wrong words and the words before them while they were typed. Only what it learned in this very field is taken back; pasted text
 * and texts from earlier have no part in it.
 */
object ProofreadLearning {
    
    /** A word with the one or two words before it, null where a sentence begins. */
    data class InContext(val word: String, val previous: String?, val beforePrevious: String?)
    
    /**
     * One word of the old text.
     *
     * @property learned its place in the list of learned words, or null if it was not typed here
     * @property isReplaced false if the word stays and only the words before it have changed
     * @property isTyped whether the user has typed the new word in the panel
     * @property words what takes its place; empty for a deleted word
     */
    data class Step(val learned: Int?, val isReplaced: Boolean, val isTyped: Boolean, val words: List<InContext>)
    
    private class Token(val text: String, val start: Int, val end: Int)
    
    /** A word of the new text and the number of the old one it comes from. */
    private class Result(val text: String, val origin: Int)
    
    private fun tokens(text: String): List<Token> {
        val tokens = ArrayList<Token>()
        var start = 0
        while (start < text.length) {
            if (!WordExtent.isWordChar(text[start])) {
                start++
                continue
            }
            var end = start
            while (end < text.length && WordExtent.isWordChar(text[end])) {
                end++
            }
            tokens.add(Token(text.substring(start, end), start, end))
            start = end
        }
        return tokens
    }
    
    /**
     * @param text the text before the corrections
     * @param words the words of the panel; those that have not changed do not matter
     * @param learned the words learned in this field, in the order they were typed
     *
     * @return what to do, from front to back
     */
    fun plan(text: String, words: List<ProofreadReview.Word>, learned: List<InContext>): List<Step> {
        val tokens = tokens(text)
        val changes = words.filter { it.isChanged }
        val changeOf = tokens.map { token -> changes.firstOrNull { it.start <= token.start && token.end <= it.end } }
        val results = ArrayList<Result>()
        val firstResult = IntArray(tokens.size)
        tokens.forEachIndexed { i, token ->
            firstResult[i] = results.size
            val change = changeOf[i]
            if (change == null) {
                results.add(Result(token.text, i))
            } else if (i == 0 || changeOf[i - 1] !== change) {
                tokens(change.shown).forEach { results.add(Result(it.text, i)) }
            }
        }
        // A learned word can only belong to one place. The latest one counts, as the same words may have been typed and deleted before.
        val places = arrayOfNulls<Int>(tokens.size)
        val free = learned.indices.toMutableSet()
        for (i in tokens.indices.reversed()) {
            places[i] = learned.indices.reversed().firstOrNull { it in free && fits(learned[it], tokens, i) }?.also(free::remove)
        }
        val steps = ArrayList<Step>()
        for (i in tokens.indices) {
            val change = changeOf[i]
            if (change == null && (maxOf(0, i - 2) until i).none { changeOf[it] != null }) {
                continue
            }
            val old = places[i]?.let { learned[it] }
            val isTyped = change?.choice == ProofreadReview.Choice.TYPED
            if (old == null && !isTyped) {
                continue
            }
            val hasPrevious = if (old != null) old.previous != null else i > 0 && isSameSentence(text, tokens[i - 1], tokens[i])
            val hasBeforePrevious = if (old != null) old.beforePrevious != null else hasPrevious && i > 1 && isSameSentence(text, tokens[i - 2], tokens[i - 1])
            val new = results.withIndex().filter { it.value.origin == i }.map { (at, result) ->
                val own = at - firstResult[i]
                InContext(
                    result.text,
                    results.getOrNull(at - 1)?.text?.takeIf { own > 0 || hasPrevious },
                    results.getOrNull(at - 2)?.text?.takeIf { own > 1 || own == 1 && hasPrevious || own == 0 && hasBeforePrevious }
                )
            }
            if (change != null || new.single() != old) {
                steps.add(Step(places[i], change != null, isTyped, new))
            }
        }
        return steps
    }
    
    private fun fits(learned: InContext, tokens: List<Token>, at: Int): Boolean = learned.word == tokens[at].text &&
        (learned.previous == null || at > 0 && learned.previous.equals(tokens[at - 1].text, ignoreCase = true))
    
    private fun isSameSentence(text: String, first: Token, second: Token): Boolean = text.substring(first.end, second.start).none { it in ".!?…:\n" }
    
    /**
     * @param text a text
     * @param start the place of a word in it
     *
     * @return the word with the ones before it in the same sentence, or null if there is no word
     */
    fun inContext(text: String, start: Int): InContext? {
        val tokens = tokens(text)
        val at = tokens.indexOfFirst { it.start == start }.takeIf { it >= 0 } ?: return null
        val previous = tokens.getOrNull(at - 1)?.takeIf { isSameSentence(text, it, tokens[at]) }
        val beforePrevious = previous?.let { tokens.getOrNull(at - 2) }?.takeIf { isSameSentence(text, it, tokens[at - 1]) }
        return InContext(tokens[at].text, previous?.text, beforePrevious?.text)
    }
}
