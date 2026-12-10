// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import de.froehlichmedia.adaptkey.gesture.WordExtent

/**
 * One atomic editor read: a text chunk, the selection inside it and the chunk's absolute document offset.
 * Filled either from `InputConnection.getSurroundingText` (API 31+, a bounded window around the
 * selection) or from a whole-document `getExtractedText`. Both are single round-trips, so before/after
 * and the anchor always describe the same document state (the reclaim's atomicity requirement).
 *
 * @property text the chunk
 * @property rawSelStart selection start relative to [text], exactly as the editor reported it
 * @property rawSelEnd selection end relative to [text], exactly as the editor reported it
 * @property startOffset absolute document offset of `text[0]`
 * @property bounded true when [text] is a bounded window (requested [requestedBefore]/[requestedAfter]
 *   characters around the selection) rather than the whole document
 */
class EditorSnapshot(
    val text: CharSequence,
    val rawSelStart: Int,
    val rawSelEnd: Int,
    val startOffset: Int,
    val bounded: Boolean,
    val requestedBefore: Int = 0,
    val requestedAfter: Int = 0
) {
    /** [rawSelStart] clamped into [text], for slicing. */
    val selStart: Int = rawSelStart.coerceIn(0, text.length)
    /** [rawSelEnd] clamped to `[selStart, text.length]`, for slicing. */
    val selEnd: Int = rawSelEnd.coerceIn(selStart, text.length)
    
    val before: CharSequence get() = text.subSequence(0, selStart)
    val after: CharSequence get() = text.subSequence(selEnd, text.length)
    
    /** Absolute selection start in the document (as reported, unclamped). */
    val absoluteSelStart: Int get() = ComposingAnchor.resolve(startOffset, rawSelStart, 0)
    
    /** Absolute selection end in the document (as reported, unclamped). */
    val absoluteSelEnd: Int get() = ComposingAnchor.resolve(startOffset, rawSelEnd, 0)
    
    /**
     * Whether [reclaim] (computed from [before]/[after]) may be cut off by the window edge, so the word
     * touching the caret could extend beyond what was read. Never true for a whole-document snapshot.
     * Before: the run fills the whole before-part while text exists in front of the window. After: the
     * run fills the whole after-part and the editor returned the full requested length (a shorter answer
     * means the document ends there).
     */
    fun reclaimTouchesEdge(reclaim: WordExtent.Reclaim): Boolean {
        if (!bounded) {
            return false
        }
        val beforeLength = selStart
        val afterLength = text.length - selEnd
        val beforeCut = reclaim.before.length == beforeLength && startOffset > 0
        val afterCut = reclaim.after.length == afterLength && afterLength >= requestedAfter && requestedAfter > 0
        return beforeCut || afterCut
    }
    
    /**
     * Whether the character directly after [reclaim]'s after-run is known: it is inside the chunk, or
     * the chunk provably reaches the document end. By construction of [WordExtent.reclaim] that
     * character, when present, is never a word character.
     */
    fun followerKnown(reclaim: WordExtent.Reclaim): Boolean {
        val afterLength = text.length - selEnd
        if (reclaim.after.length < afterLength) {
            return true
        }
        return !bounded || afterLength < requestedAfter
    }
}
