// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

/**
 * Pure helper for §31: long-pressing the calculator page's minus key flips the sign of the number
 * directly before the caret, instead of committing text like every other long-press secondary.
 *
 * A "number" is the maximal trailing run of digits and decimal/thousands separators (`,`/`.` - either
 * one, regardless of which is the active locale's actual decimal separator, since only the number's
 * extent matters here, not its formatting) immediately before the caret. D-717: an apostrophe (`'` or the
 * Swiss `’`) belongs to it only directly between two digits, so feet (6') and quotation marks stay outside.
 */
object SignFlip {
    
    private const val APOSTROPHES = "'\u2019"
    
    /**
     * The edit to apply: delete [deleteLength] characters immediately before the caret, then insert
     * [insertText] in their place.
     */
    data class Result(val deleteLength: Int, val insertText: String)
    
    /** Whether the character at [index] belongs to the number; the character after it already does, if there is one. */
    private fun belongsToNumber(before: CharSequence, index: Int): Boolean {
        val c = before[index]
        return c.isDigit() || c == ',' || c == '.' ||
            (c in APOSTROPHES && index > 0 && before[index - 1].isDigit() && index + 1 < before.length && before[index + 1].isDigit())
    }
    
    /**
     * Computes the sign-flip edit for the text [before] the caret.
     *
     * @param before the committed text directly before the caret
     * @param minus D-720: the minus sign the field takes, see [NumericFieldInput.signFor]
     * @return the edit to apply, or null when there is no number directly before the caret
     */
    fun resultFor(before: CharSequence, minus: Char = SymbolLayout.MINUS_SIGN): Result? {
        var start = before.length
        while (start > 0 && belongsToNumber(before, start - 1)) {
            start--
        }
        val digits = before.substring(start)
        if (digits.isEmpty()) {
            return null
        }
        return if (start > 0 && before[start - 1] == minus) {
            Result(deleteLength = digits.length + 1, insertText = digits)
        } else {
            Result(deleteLength = digits.length, insertText = "$minus$digits")
        }
    }
}
