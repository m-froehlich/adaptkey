// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.clipboard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

class ClipboardHistoryTest {
    
    private fun texts(entries: List<ClipEntry>) = entries.map { it.text }
    
    private fun copied(vararg texts: String): List<ClipEntry> {
        return texts.foldIndexed(emptyList()) { index, entries, text -> ClipboardHistory.capture(entries, text, index + 1L) }
    }
    
    @Test
    fun `the last copied text is on top and a repeated one is not added again`() {
        val entries = copied("A", "B", "A")
        assertEquals(listOf("A", "B"), texts(entries))
        assertEquals(3L, entries[0].capturedAt)
    }
    
    @Test
    fun `texts copied in the same millisecond keep their order`() {
        val entries = ClipboardHistory.capture(ClipboardHistory.capture(emptyList(), "A", 1), "B", 1)
        assertEquals(listOf("B", "A"), texts(entries))
    }
    
    @Test
    fun `only the exact text is a repetition`() {
        assertEquals(listOf("a ", "A", "a"), texts(copied("a", "A", "a ")))
    }
    
    @Test
    fun `the oldest text makes room and pinned ones do not count`() {
        val pinned = ClipboardHistory.pin(copied("pinned"), "pinned", 1)!!
        val entries = (1..25).fold(pinned) { all, index -> ClipboardHistory.capture(all, "text $index", 10L + index) }
        assertEquals(1 + ClipboardHistory.MAX_UNPINNED, entries.size)
        assertEquals("pinned", entries[0].text)
        assertEquals("text 25", entries[1].text)
        assertEquals("text 6", entries.last().text)
    }
    
    @Test
    fun `a pinned text goes to the top and keeps its place when copied again`() {
        var entries = copied("A", "B", "C")
        entries = ClipboardHistory.pin(entries, "A", 10)!!
        entries = ClipboardHistory.pin(entries, "B", 11)!!
        assertEquals(listOf("B", "A", "C"), texts(entries))
        entries = ClipboardHistory.capture(entries, "A", 12)
        assertEquals(listOf("B", "A", "C"), texts(entries))
        assertEquals(12L, entries[1].capturedAt)
        assertEquals(10L, entries[1].pinnedAt)
    }
    
    @Test
    fun `a pin beyond the limit is refused`() {
        val names = (1..ClipboardHistory.MAX_PINNED + 1).map { "text $it" }
        var entries = copied(*names.toTypedArray())
        for (name in names.dropLast(1)) {
            entries = ClipboardHistory.pin(entries, name, 100)!!
        }
        assertNull(ClipboardHistory.pin(entries, names.last(), 100))
        assertSame(entries, ClipboardHistory.pin(entries, names.first(), 100), "already pinned")
        assertSame(entries, ClipboardHistory.pin(entries, "unknown", 100))
    }
    
    @Test
    fun `an unpinned text starts its time anew`() {
        val day = ClipboardRetention.DAY.durationMs!!
        val pinned = ClipboardHistory.pin(copied("A"), "A", 2)!!
        assertEquals(pinned, ClipboardHistory.purge(pinned, ClipboardRetention.DAY, 10 * day))
        val unpinned = ClipboardHistory.unpin(pinned, "A", 10 * day)
        assertEquals(listOf(ClipEntry("A", 10 * day)), unpinned)
        assertEquals(unpinned, ClipboardHistory.purge(unpinned, ClipboardRetention.DAY, 11 * day - 1))
        assertEquals(emptyList<ClipEntry>(), ClipboardHistory.purge(unpinned, ClipboardRetention.DAY, 11 * day))
    }
    
    @Test
    fun `nothing expires within a session`() {
        val entries = copied("A")
        assertEquals(entries, ClipboardHistory.purge(entries, ClipboardRetention.SESSION, Long.MAX_VALUE))
    }
    
    @Test
    fun `clearing leaves the pinned texts and removing takes any`() {
        val entries = ClipboardHistory.pin(copied("A", "B"), "A", 10)!!
        assertEquals(listOf("A"), texts(ClipboardHistory.clearUnpinned(entries)))
        assertEquals(listOf("B"), texts(ClipboardHistory.remove(entries, "A")))
    }
    
    @Test
    fun `an unset or unknown retention is a day`() {
        assertEquals(ClipboardRetention.WEEK, ClipboardRetention.fromKey("week"))
        assertEquals(ClipboardRetention.DAY, ClipboardRetention.fromKey(null))
        assertEquals(ClipboardRetention.DAY, ClipboardRetention.fromKey("forever"))
    }
}
