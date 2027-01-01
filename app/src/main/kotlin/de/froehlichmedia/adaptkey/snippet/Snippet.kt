// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.snippet

import de.froehlichmedia.adaptkey.suggestion.ClipboardExtraction
import de.froehlichmedia.adaptkey.suggestion.ClipboardPreview
import java.util.Locale

/**
 * D-677: a text snippet. Typing [shortcut] offers [expansion] as a chip.
 *
 * @property shortcut the short form as the user entered it; two shortcuts that differ only in case are the same one
 * @property expansion the text to insert, never changed in any way
 * @property createdAtMillis when the snippet was created
 * @property updatedAtMillis when it was last changed
 */
data class Snippet(val shortcut: String, val expansion: String, val createdAtMillis: Long, val updatedAtMillis: Long) {
    
    /** What identifies the snippet. */
    val key: String
        get() = keyOf(shortcut)
    
    /** The first line of the text, shortened. */
    val preview: String
        get() = ClipboardPreview.label(ClipboardExtraction.firstLine(expansion), sensitive = false).orEmpty()
    
    /** The label of the chip: a pencil that marks it as a snippet, and the start of the text. It ends in "…" only when there is more. */
    val chipLabel: String
        get() {
            val line = ClipboardExtraction.firstLine(expansion).orEmpty().replace(BLANKS, " ")
            val start = shorten(line)
            return if (start.length < line.length || expansion.trim().contains('\n')) "$CHIP_MARK $start…" else "$CHIP_MARK $start"
        }
    
    companion object {
        
        const val MIN_SHORTCUT_LENGTH = 2
        const val MAX_SHORTCUT_LENGTH = 24
        const val MAX_EXPANSION_LENGTH = 500
        
        /** The same sign as in the settings. */
        private const val CHIP_MARK = "✎"
        private const val MAX_CHIP_LENGTH = 16
        private val BLANKS = Regex("\\s+")
        
        /** Cuts [line] to [MAX_CHIP_LENGTH], between two words unless that would leave less than half of it. */
        private fun shorten(line: String): String {
            if (line.length <= MAX_CHIP_LENGTH) {
                return line
            }
            // One character more, as a blank right behind the limit ends a word as well.
            val wordEnd = line.take(MAX_CHIP_LENGTH + 1).lastIndexOf(' ')
            val start = line.take(if (wordEnd >= MAX_CHIP_LENGTH / 2) wordEnd else MAX_CHIP_LENGTH)
            return if (start.last().isHighSurrogate()) start.dropLast(1) else start
        }
        
        /**
         * @param shortcut a shortcut or the word being typed
         *
         * @return the form in which shortcuts are compared
         */
        fun keyOf(shortcut: String): String = shortcut.lowercase(Locale.ROOT)
        
        /**
         * @param shortcut the shortcut to check
         *
         * @return true for letters, digits and underscores starting with a letter, as only such a token is typed as one word
         */
        fun isValidShortcut(shortcut: String): Boolean {
            return shortcut.length in MIN_SHORTCUT_LENGTH..MAX_SHORTCUT_LENGTH && shortcut.first().isLetter() &&
                shortcut.all { it.isLetterOrDigit() || it == '_' }
        }
        
        /**
         * @param expansion the text to check
         *
         * @return true when there is something to insert and it is not too long
         */
        fun isValidExpansion(expansion: String): Boolean = expansion.isNotBlank() && expansion.length <= MAX_EXPANSION_LENGTH
    }
}
