// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import de.froehlichmedia.adaptkey.gesture.WordExtent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for [EditorSnapshot]: a bounded window must reproduce the whole-document reclaim exactly,
 * flagging every case where the word touching the caret could continue past the window.
 */
class EditorSnapshotTest {
    
    /** The bounded window an editor returns for [doc] with the caret at [caret]. */
    private fun window(doc: String, caret: Int, before: Int, after: Int): EditorSnapshot {
        val start = (caret - before).coerceAtLeast(0)
        val end = (caret + after).coerceAtMost(doc.length)
        return EditorSnapshot(doc.substring(start, end), caret - start, caret - start, start, bounded = true, before, after)
    }
    
    private fun reclaimOf(s: EditorSnapshot) = WordExtent.reclaim(s.before, s.after)
    
    @Test
    fun `a window inside the text yields the same reclaim and anchor as the whole text`() {
        val doc = "Das ist ein langer Satz mit Wortende hier"
        val caret = doc.indexOf("ende") // inside "Wortende"
        val bounded = window(doc, caret, before = 16, after = 8)
        val whole = EditorSnapshot(doc, caret, caret, 0, bounded = false)
        val r = reclaimOf(bounded)
        assertEquals(reclaimOf(whole), r)
        assertFalse(bounded.reclaimTouchesEdge(r))
        assertEquals(
            ComposingAnchor.resolve(whole.startOffset, whole.selStart, r.before.length),
            ComposingAnchor.resolve(bounded.startOffset, bounded.selStart, r.before.length)
        )
        assertEquals(caret, bounded.absoluteSelStart)
    }
    
    @Test
    fun `a word filling the whole before part with text in front is cut`() {
        val doc = "xx Donaudampfschifffahrt"
        val caret = doc.length
        val bounded = window(doc, caret, before = 8, after = 8)
        assertTrue(bounded.reclaimTouchesEdge(reclaimOf(bounded)))
    }
    
    @Test
    fun `a word reaching the document start is not cut`() {
        val doc = "Wort"
        val bounded = window(doc, doc.length, before = 4, after = 8)
        assertEquals(0, bounded.startOffset)
        assertFalse(bounded.reclaimTouchesEdge(reclaimOf(bounded)))
    }
    
    @Test
    fun `a word filling the whole requested after part is cut`() {
        val doc = "ab Donaudampfschifffahrt"
        val caret = 3
        val bounded = window(doc, caret, before = 8, after = 8)
        assertTrue(bounded.reclaimTouchesEdge(reclaimOf(bounded)))
    }
    
    @Test
    fun `a short after part ending in a word is the document end, not a cut`() {
        // Editing inside the last word of the field must not force the whole-text fallback.
        val doc = "Hallo Welt"
        val caret = doc.length - 2
        val bounded = window(doc, caret, before = 64, after = 64)
        val r = reclaimOf(bounded)
        assertEquals("We", r.before)
        assertEquals("lt", r.after)
        assertFalse(bounded.reclaimTouchesEdge(r))
        assertTrue(bounded.followerKnown(r))
    }
    
    @Test
    fun `an apostrophe run counts as word for the edge`() {
        val doc = "x ist's"
        val bounded = window(doc, doc.length, before = 5, after = 4)
        assertTrue(bounded.reclaimTouchesEdge(reclaimOf(bounded)))
    }
    
    @Test
    fun `before text the editor withheld while text exists in front is treated as cut`() {
        val bounded = EditorSnapshot("", 0, 0, startOffset = 10, bounded = true, requestedBefore = 8, requestedAfter = 8)
        assertTrue(bounded.reclaimTouchesEdge(reclaimOf(bounded)))
    }
    
    @Test
    fun `a whole-document snapshot is never cut`() {
        val doc = "Donaudampfschifffahrt"
        val whole = EditorSnapshot(doc, 5, 5, 0, bounded = false)
        assertFalse(whole.reclaimTouchesEdge(reclaimOf(whole)))
        assertTrue(whole.followerKnown(reclaimOf(whole)))
    }
    
    @Test
    fun `the follower is known when a non-word character follows the run inside the window`() {
        val doc = "ein Wort, noch eins und noch viel mehr Text"
        val caret = 6 // "Wo|rt"
        val bounded = window(doc, caret, before = 8, after = 4)
        val r = reclaimOf(bounded)
        assertEquals("rt", r.after)
        assertTrue(bounded.followerKnown(r))
    }
    
    @Test
    fun `the follower is unknown when the run fills a full after window`() {
        val bounded = window("aaaaaaaaaaaa", 2, before = 2, after = 4)
        assertFalse(bounded.followerKnown(reclaimOf(bounded)))
    }
    
    @Test
    fun `selection positions are clamped for slicing but reported raw`() {
        val s = EditorSnapshot("abc", 5, 2, startOffset = 10, bounded = false)
        assertEquals(3, s.selStart)
        assertEquals(3, s.selEnd)
        assertEquals(15, s.absoluteSelStart)
        assertEquals(12, s.absoluteSelEnd)
    }
    
    @Test
    fun `a selection is excluded from before and after`() {
        val s = EditorSnapshot("Hallo Welt", 2, 7, startOffset = 0, bounded = false)
        assertEquals("Ha", s.before.toString())
        assertEquals("elt", s.after.toString())
    }
}
