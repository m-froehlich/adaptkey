// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.credential

/**
 * D-700: recognises an e-mail address being typed in an ordinary text field, from the text before the caret alone. Nothing is
 * remembered between two keys, so the answer is also right after a backspace or a caret move.
 */
object EmailTokenPolicy {
    
    private const val AT = '@'
    
    /**
     * @param char the character to classify
     * @return true when [char] may stand in front of the `@`
     */
    fun isLocalPartChar(char: Char): Boolean = char.isLetterOrDigit() || char in "._%+-"
    
    /**
     * @param char the character to classify
     * @return true when [char] may stand behind the `@`
     */
    fun isDomainChar(char: Char): Boolean = char.isLetterOrDigit() || char == '.' || char == '-'
    
    private fun runBefore(textBeforeCaret: CharSequence): String =
        textBeforeCaret.takeLastWhile { isLocalPartChar(it) || it == AT }.toString()
    
    /**
     * @param textBeforeCaret the text up to the caret
     * @return the address as typed so far, or null when the caret is not behind the `@` of one
     */
    fun addressBefore(textBeforeCaret: CharSequence): String? {
        val run = runBefore(textBeforeCaret)
        val at = run.indexOf(AT)
        if (at <= 0 || run.substring(0, at).none { it.isLetterOrDigit() }) {
            return null
        }
        return run.takeIf { it.substring(at + 1).all(::isDomainChar) }
    }
    
    /**
     * @param textBeforeCaret the text up to the caret
     * @return true when an `@` typed now starts the domain of an address, unlike the one of a mention ("@peter")
     */
    fun startsAddress(textBeforeCaret: CharSequence): Boolean {
        val run = runBefore(textBeforeCaret)
        return AT !in run && run.any { it.isLetterOrDigit() }
    }
}
