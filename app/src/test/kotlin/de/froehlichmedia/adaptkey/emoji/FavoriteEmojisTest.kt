// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for the pure usage-count favorites policy (L-03, D-666): the raw counter, the
 * invisible count-1 entry, the cap, the visibility threshold, the half-life ranking, the
 * floor-protected decay sweep and the seed.
 */
class FavoriteEmojisTest {
    
    // recordUse: the counter, the invisible first use, the cap.
    
    @Test
    fun `a first use enters at count one`() {
        val result = FavoriteEmojis.recordUse(emptyList(), "😀", day = 100)
        
        assertEquals(listOf(FavoriteEntry("😀", 1, 100)), result)
    }
    
    @Test
    fun `a first use is invisible - the entry sits in the store but never in the list`() {
        val entries = FavoriteEmojis.recordUse(emptyList(), "😀", day = 100)
        
        assertEquals(emptyList<String>(), FavoriteEmojis.visible(entries, day = 100))
    }
    
    @Test
    fun `a second use makes the entry visible and further uses refresh its day`() {
        var entries = FavoriteEmojis.recordUse(emptyList(), "😀", day = 100)
        assertEquals(emptyList<String>(), FavoriteEmojis.visible(entries, day = 100))
        
        entries = FavoriteEmojis.recordUse(entries, "😀", day = 101)
        assertEquals(listOf("😀"), FavoriteEmojis.visible(entries, day = 101))
        
        entries = FavoriteEmojis.recordUse(entries, "😀", day = 120)
        assertEquals(listOf(FavoriteEntry("😀", 3, 120)), entries)
    }
    
    @Test
    fun `recording beyond the cap drops the weakest entry`() {
        var entries = (1..FavoriteEmojis.MAX_SIZE).map {
            FavoriteEntry(it.toString(), count = 1, lastUsedDay = it.toLong())
        }
        // Count 1 entries are invisible but still stored; a new use must push the weakest (day 1)
        // out of the store entirely.
        entries = FavoriteEmojis.recordUse(entries, "new", day = 1000)
        
        assertEquals(FavoriteEmojis.MAX_SIZE, entries.size)
        assertTrue(entries.none { it.emoji == "1" })
        assertTrue(entries.any { it.emoji == "new" })
    }
    
    @Test
    fun `an empty emoji is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            FavoriteEmojis.recordUse(emptyList(), "", day = 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            FavoriteEmojis.remove(emptyList(), "")
        }
    }
    
    // visible: threshold, ranking order, the half-life overtaking.
    
    @Test
    fun `the list ranks by aged score - the newly-often-used overtakes the old-heavy`() {
        // 8 uses 60 days ago have decayed to 8 * 0.5^(60/14) ~ 0.85; 3 fresh uses rank far above.
        val entries = listOf(
            FavoriteEntry("old", count = 8, lastUsedDay = 0),
            FavoriteEntry("new", count = 3, lastUsedDay = 60)
        )
        
        assertEquals(listOf("new", "old"), FavoriteEmojis.visible(entries, day = 60))
    }
    
    @Test
    fun `an equal score ranks the more recently used first`() {
        val entries = listOf(
            FavoriteEntry("earlier", count = 4, lastUsedDay = 50),
            FavoriteEntry("later", count = 4, lastUsedDay = 60)
        )
        
        assertEquals(listOf("later", "earlier"), FavoriteEmojis.visible(entries, day = 60))
    }
    
    @Test
    fun `a stale one-off exot never reaches the front - threshold two on the whole list`() {
        val entries = listOf(
            FavoriteEntry("regular", count = 5, lastUsedDay = 60),
            FavoriteEntry("exot", count = 1, lastUsedDay = 60)
        )
        
        assertEquals(listOf("regular"), FavoriteEmojis.visible(entries, day = 60))
    }
    
    // sweep: the 60-day boundary and the floor.
    
    @Test
    fun `entries idle beyond sixty days are swept, but only down to the floor`() {
        val entries = (1..10).map { FavoriteEntry(it.toString(), count = 2, lastUsedDay = 0) }
        
        val swept = FavoriteEmojis.sweep(entries, day = 61)
        
        // Ten expired entries, floor six: the four weakest (stable order, equal scores) go, six stay.
        assertEquals(6, swept.size)
        assertEquals(entries.drop(4), swept)
    }
    
    @Test
    fun `entries idle within sixty days survive the sweep`() {
        val entries = (1..10).map { FavoriteEntry(it.toString(), count = 2, lastUsedDay = 0) }
        
        val swept = FavoriteEmojis.sweep(entries, day = 60)
        
        assertEquals(entries, swept)
    }
    
    @Test
    fun `the sweep stops at the floor - the top-n never expire even when all of them are expired`() {
        val entries = (1..6).map { FavoriteEntry(it.toString(), count = 2, lastUsedDay = 0) }
        
        val swept = FavoriteEmojis.sweep(entries, day = 10_000)
        
        assertEquals(entries, swept)
    }
    
    @Test
    fun `the sweep removes only down to the floor, weakest aged score first`() {
        // Ten expired entries; the six strongest (by raw count, all same-day here) must survive.
        val entries = (1..4).map { FavoriteEntry("weak$it", count = 2, lastUsedDay = 0) } +
            (1..6).map { FavoriteEntry("strong$it", count = 10, lastUsedDay = 0) }
        
        val swept = FavoriteEmojis.sweep(entries, day = 61)
        
        assertEquals(6, swept.size)
        assertTrue(swept.all { it.emoji.startsWith("strong") })
    }
    
    @Test
    fun `an explicitly deleted list below the floor is swept no further`() {
        val entries = (1..3).map { FavoriteEntry(it.toString(), count = 2, lastUsedDay = 0) }
        
        val swept = FavoriteEmojis.sweep(entries, day = 10_000)
        
        assertEquals(entries, swept)
    }
    
    // seedEntries.
    
    @Test
    fun `the seed is the six agreed emoji at the seed counter, in order, last used today`() {
        val seeded = FavoriteEmojis.seedEntries(day = 700)
        
        assertEquals(
            FavoriteEmojis.SEED_EMOJIS.map { FavoriteEntry(it, FavoriteEmojis.SEED_COUNT, 700) },
            seeded
        )
        assertEquals(listOf("👍", "😉", "😀", "😂", "❤️", "🙏"), FavoriteEmojis.SEED_EMOJIS)
        assertEquals(6, FavoriteEmojis.SEED_EMOJIS.size)
    }
    
    @Test
    fun `the seeded entries are visible and rank ahead of one fresh regular use`() {
        val seeded = FavoriteEmojis.seedEntries(day = 100)
        val afterOneUse = FavoriteEmojis.recordUse(seeded, "🫡", day = 100)
        
        assertEquals(FavoriteEmojis.SEED_EMOJIS, FavoriteEmojis.visible(afterOneUse, day = 100))
    }
    
    // remove.
    
    @Test
    fun `a confirmed delete removes the entry outright and may go below the floor`() {
        val entries = FavoriteEmojis.seedEntries(day = 100)
        
        val after = FavoriteEmojis.remove(entries, "👍")
        
        assertEquals(5, after.size)
        assertTrue(after.none { it.emoji == "👍" })
    }
    
    @Test
    fun `removing an unknown emoji is a no-op`() {
        val entries = FavoriteEmojis.seedEntries(day = 100)
        
        assertEquals(entries, FavoriteEmojis.remove(entries, "🫡"))
    }
}
