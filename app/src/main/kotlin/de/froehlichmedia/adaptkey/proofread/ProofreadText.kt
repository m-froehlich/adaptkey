// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.proofread

import de.froehlichmedia.adaptkey.capitalisation.SentenceBoundary

/**
 * D-673 (Proofread Panel): one word of the text that may be checked.
 *
 * @property start the place of its first letter in the whole text
 * @property isFirst whether it begins the sentence, so that its capital letter means nothing
 * @property whole the word with hyphens this one is a part of, otherwise null
 */
data class ProofreadWord(val text: String, val start: Int, val isFirst: Boolean, val whole: String? = null) {
    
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
    
    internal const val APOSTROPHES = "'’"
    private const val MIN_SLIPPED = 4
    private const val MIN_PART = 3
    
    private const val TERMINATORS = ".!?…"
    
    /**
     * @param text the whole text
     * @param language what is known about the language
     * @param abbreviations the language's abbreviations, see [SentenceBoundary.isSentenceStart]
     *
     * @return the sentences in the order of the text; white space between them belongs to none
     */
    fun sentences(text: String, language: ProofreadLanguage, abbreviations: Set<String>): List<ProofreadSentence> {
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
            if (previous !in language.titles && !isInSalutation(text, at)) {
                addWords(words, ProofreadWord(word, at + token.value.indexOf(word), isNew), language)
            }
            previous = word.lowercase()
        }
        if (start >= 0) {
            sentences.add(ProofreadSentence(start, end, words))
        }
        return sentences
    }
    
    /** Adds the word, or what there is to check in it: "l'eau" is "eau", and "quarta-reira" has two parts. */
    private fun addWords(words: MutableList<ProofreadWord>, word: ProofreadWord, language: ProofreadLanguage) {
        val text = word.text
        val apostrophe = text.indexOfFirst { it in APOSTROPHES }
        val isElided = apostrophe > 0 && language.allSmall(text.take(apostrophe)) in language.elisions
        when {
            language.names(text) || isPlainWord(text, language.signs) -> words.add(word)
            isElided -> text.drop(apostrophe + 1).takeIf { isPlainWord(it, language.signs) }
                ?.let { words.add(ProofreadWord(it, word.start + apostrophe + 1, false)) }
            isSlippedWord(text) -> words.add(word)
            text.contains('-') -> {
                var at = 0
                for (part in text.split('-')) {
                    if (part.length >= MIN_PART && isPlainWord(part, language.signs)) {
                        words.add(ProofreadWord(part, word.start + at, word.isFirst && at == 0, text))
                    }
                    at += part.length + 1
                }
            }
        }
    }
    
    /** Letters only, and no capitals but the first: neither an address, a number nor "USB". See also [isSlippedWord]. */
    private fun isPlainWord(word: String, signs: String): Boolean = word.isNotEmpty() && word.all { it.isLetter() || it in signs } && word.drop(1).none { it.isUpperCase() }
    
    /**
     * A word with one wrong key in it ("entschu'digen", "W8rt") or without the space before a noun ("dieserStelle"). Not the short forms of
     * a language ("geht's", "l'eau") and nothing that begins or ends with the sign.
     */
    private fun isSlippedWord(word: String): Boolean {
        val signs = word.indices.filter { !word[it].isLetter() }
        val sign = signs.singleOrNull()
        return if (signs.isEmpty()) {
            // One capital inside, letters on both sides of it.
            val capitals = word.indices.filter { it > 0 && word[it].isUpperCase() }
            capitals.singleOrNull()?.let { it >= MIN_PART && word.length - it >= MIN_PART } == true
        } else {
            val isInside = when {
                sign == null -> false
                word[sign].isDigit() -> sign > 0 && word.length - sign > 2
                else -> word[sign] in APOSTROPHES && sign > 2 && word.length - sign > 3
            }
            isInside && word.length >= MIN_SLIPPED && word.drop(1).none { it.isUpperCase() }
        }
    }
    
    private fun isInSalutation(text: String, at: Int): Boolean {
        val lineEnd = text.indexOf('\n', at)
        if (lineEnd < 0) {
            return false
        }
        val line = text.substring(text.lastIndexOf('\n', at) + 1, lineEnd).trim()
        return line.endsWith(',') && line.none { it in TERMINATORS } && line.count { it == ' ' } < SALUTATION_WORDS
    }
}
