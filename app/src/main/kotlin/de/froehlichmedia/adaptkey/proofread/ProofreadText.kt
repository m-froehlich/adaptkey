// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.proofread

import de.froehlichmedia.adaptkey.capitalisation.SentenceBoundary

/**
 * D-673 (Proofread Panel): one word of the text that may be checked.
 *
 * @property start the place of its first letter in the whole text
 * @property isFirst whether it begins the sentence, so that its capital letter means nothing
 */
data class ProofreadWord(val text: String, val start: Int, val isFirst: Boolean) {
    
    /** The place after its last letter. */
    val end: Int
        get() = start + text.length
}

/**
 * D-673: one sentence of the text.
 *
 * @property start the place of its first character in the whole text
 * @property end the place after its last character
 * @property words the words to check; names, addresses, numbers and salutations are left out
 */
data class ProofreadSentence(val start: Int, val end: Int, val words: List<ProofreadWord>)

/** D-673 (Proofread Panel): cuts a text into sentences and decides which of its words are checked at all. */
object ProofreadText {
    
    private val TOKEN = Regex("\\S+")
    
    /** So much text before a word is enough to tell whether it starts a sentence. */
    private const val LOOKBACK = 64
    
    /** A line of at most so many words that ends with a comma is a salutation ("Hallo Frau Berger,"). */
    private const val SALUTATION_WORDS = 6
    
    private const val TERMINATORS = ".!?…"
    
    /**
     * @param text the whole text
     * @param titles words that are followed by a name, lower-cased
     * @param abbreviations the language's abbreviations, see [SentenceBoundary.isSentenceStart]
     *
     * @return the sentences in the order of the text; white space between them belongs to none
     */
    fun sentences(text: String, titles: Set<String>, abbreviations: Set<String>): List<ProofreadSentence> {
        val sentences = ArrayList<ProofreadSentence>()
        var start = -1
        var end = 0
        var words = ArrayList<ProofreadWord>()
        var previous = ""
        for (token in TOKEN.findAll(text)) {
            val at = token.range.first
            val before = text.substring(maxOf(0, at - LOOKBACK), at)
            val isNew = start < 0 || SentenceBoundary.isSentenceStart(before, true, abbreviations)
            if (isNew) {
                if (start >= 0) {
                    sentences.add(ProofreadSentence(start, end, words))
                }
                start = at
                words = ArrayList()
                previous = ""
            }
            end = token.range.last + 1
            val word = token.value.trim { !it.isLetterOrDigit() }
            if (isPlainWord(word) && previous !in titles && !isInSalutation(text, at)) {
                words.add(ProofreadWord(word, at + token.value.indexOf(word), isNew))
            }
            previous = word.lowercase()
        }
        if (start >= 0) {
            sentences.add(ProofreadSentence(start, end, words))
        }
        return sentences
    }
    
    /** Letters only, and no capitals but the first: neither an address, a number, "check-in" nor "USB". */
    private fun isPlainWord(word: String): Boolean = word.isNotEmpty() && word.all { it.isLetter() } && word.drop(1).none { it.isUpperCase() }
    
    private fun isInSalutation(text: String, at: Int): Boolean {
        val lineEnd = text.indexOf('\n', at)
        if (lineEnd < 0) {
            return false
        }
        val line = text.substring(text.lastIndexOf('\n', at) + 1, lineEnd).trim()
        return line.endsWith(',') && line.none { it in TERMINATORS } && line.count { it == ' ' } < SALUTATION_WORDS
    }
}
