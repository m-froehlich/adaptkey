// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.credential

/**
 * D-700: remembers what was really typed from the start of a field on, as long as it may still become the local part of an e-mail
 * address. Once the `@` follows, autocorrections, automatic capitals and automatic spaces can be taken back: "Max. Mustermann"
 * was typed as "max.mustermann".
 *
 * @param R what the caller remembers of the learning done for a word
 */
class AddressLead<R> {
    
    /**
     * @property text what was typed
     * @property learned what was learned on the way, oldest first
     */
    data class Typed<R>(val text: String, val learned: List<R>)
    
    private var isOpen = false
    private var shown = ""
    private val typed = StringBuilder()
    private val learned = ArrayList<R>()
    
    /** Forgets everything. The next word at the start of a field starts anew. */
    fun close() {
        isOpen = false
        shown = ""
        typed.setLength(0)
        learned.clear()
    }
    
    /**
     * @param context the text before a word
     * @return true when a word behind [context] can be part of the lead, so that [add] is worth calling
     */
    fun accepts(context: String): Boolean = context.isEmpty() || isOpen && context == shown
    
    /**
     * Adds a committed word with the character that ended it, or that character alone.
     *
     * @param context the text that stood before the word when it was started, null when [word] is empty
     * @param word the word as typed, without an automatic capital
     * @param delimiter the character that ended the word
     * @param shownNow the text before the caret after the commit
     * @param learnedNow what this commit has learned
     */
    fun add(context: String?, word: String, delimiter: String, shownNow: String, learnedNow: List<R>) {
        val isStart = if (context != null) context.isEmpty() else shownNow == delimiter
        val continues = isOpen && if (context != null) context == shown else isBehindShown(shownNow, delimiter)
        if (delimiter.isEmpty() || !delimiter.all(EmailTokenPolicy::isLocalPartChar) || !isStart && !continues) {
            close()
            return
        }
        if (isStart) {
            close()
            isOpen = true
        }
        shown = shownNow
        typed.append(word).append(delimiter)
        learned.addAll(learnedNow)
    }
    
    /**
     * @param word the word being typed, without an automatic capital, or an empty text
     * @param shownWord the same word as the field shows it
     * @param shownNow the whole text before the caret
     * @return what was typed since the start of the field, or null when that is unknown
     */
    fun typedUpTo(word: String, shownWord: String, shownNow: String): Typed<R>? {
        if (shownNow == shownWord && word.isNotEmpty()) {
            return Typed(word, emptyList())
        }
        return if (isOpen && isBehindShown(shownNow, shownWord)) Typed(typed.toString() + word, learned.toList()) else null
    }
    
    /** The only space that can stand in between is an automatic one, since a typed one closes the lead. */
    private fun isBehindShown(shownNow: String, tail: String): Boolean = shownNow == shown + tail || shownNow == "$shown $tail"
}
