// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.proofread

import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection

/**
 * D-673 (Proofread Panel): the text of a field as it was read.
 *
 * @property text the readable text, maybe only a part of a long one
 * @property offset the place of its first character in the field
 * @property caret the caret in [text]
 */
data class ProofreadField(val text: String, val offset: Int, val caret: Int) {
    
    companion object {
        
        /** So much text before and after the caret is read from an editor that does not tell the whole one. */
        private const val WINDOW = 10_000
        
        /**
         * @param connection the field
         *
         * @return its text, or null if the editor does not tell it
         */
        fun read(connection: InputConnection): ProofreadField? {
            val extracted = connection.getExtractedText(ExtractedTextRequest().apply { hintMaxChars = Int.MAX_VALUE }, 0)
            if (extracted?.text != null) {
                val text = extracted.text.toString()
                return ProofreadField(text, extracted.startOffset, extracted.selectionEnd.coerceIn(0, text.length))
            }
            val before = connection.getTextBeforeCursor(WINDOW, 0)?.toString() ?: return null
            // Without the whole text before the caret, no place in the field is known.
            if (before.length >= WINDOW) {
                return null
            }
            val after = connection.getTextAfterCursor(WINDOW, 0)?.toString().orEmpty()
            return ProofreadField(before + after, 0, before.length)
        }
        
        /**
         * Writes changes into the field. Everything else stays untouched, and the caret keeps its place.
         *
         * @param connection the field
         * @param field the field as it is now
         * @param changes the changes from front to back, with places in the text of [field]
         */
        fun write(connection: InputConnection, field: ProofreadField, changes: List<ProofreadReview.Change>) {
            connection.beginBatchEdit()
            try {
                connection.finishComposingText()
                // From back to front, so that the places before stay valid.
                for (change in changes.asReversed()) {
                    connection.setSelection(field.offset + change.start, field.offset + change.end)
                    connection.commitText(change.replacement, 1)
                }
                val caret = field.offset + ProofreadReview.moved(field.caret, changes)
                connection.setSelection(caret, caret)
            } finally {
                connection.endBatchEdit()
            }
        }
    }
}
