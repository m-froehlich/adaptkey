// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Pins [FavoriteEmojiStore]'s V2 persistence (D-666): the `{e, c, t}` round trip, the tone key,
 * the corrupt/legacy resilience and the store-side seed-on-empty. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FavoriteEmojiStoreRoboTest {
    
    private val context: Context = RuntimeEnvironment.getApplication()
    
    @Test
    fun `save then load round-trips the entries in order`() {
        val entries = listOf(
            FavoriteEntry("😂", 3, 700),
            FavoriteEntry("🫡", 12, 690),
            FavoriteEntry("1️⃣", 2, 680)
        )
        FavoriteEmojiStore.save(context, entries)
        
        assertEquals(entries, FavoriteEmojiStore.load(context))
    }
    
    @Test
    fun `nothing stored seeds the six defaults as ordinary entries`() {
        val loaded = FavoriteEmojiStore.load(context)
        
        assertEquals(FavoriteEmojis.seedEntries(FavoriteEmojis.today()), loaded)
        assertEquals(FavoriteEmojis.SEED_EMOJIS, FavoriteEmojis.visible(loaded))
        // The seed is persisted, not recomputed on every load.
        assertEquals(loaded, FavoriteEmojiStore.load(context))
    }
    
    @Test
    fun `a corrupt stored value seeds instead of crashing`() {
        context.getSharedPreferences("adaptkey_emoji", Context.MODE_PRIVATE)
            .edit()
            .putString("favorites", "not json at all")
            .commit()
        
        assertEquals(FavoriteEmojis.seedEntries(FavoriteEmojis.today()), FavoriteEmojiStore.load(context))
    }
    
    @Test
    fun `the discarded D-665 string-array format seeds instead of restoring`() {
        // Call 3: the unreleased D-665 intermediate state (a plain JSON string array) is thrown away.
        context.getSharedPreferences("adaptkey_emoji", Context.MODE_PRIVATE)
            .edit()
            .putString("favorites", "[\"😀\",\"🐶\"]")
            .commit()
        
        assertEquals(FavoriteEmojis.seedEntries(FavoriteEmojis.today()), FavoriteEmojiStore.load(context))
    }
    
    @Test
    fun `a load sweeps expired entries and persists the swept state`() {
        // Eight expired entries: the sweep may remove down to the floor of six.
        val entries = (1..8).map { FavoriteEntry(it.toString(), count = 2, lastUsedDay = 0) }
        FavoriteEmojiStore.save(context, entries)
        
        val loaded = FavoriteEmojiStore.load(context)
        
        assertEquals(6, loaded.size)
        assertEquals(FavoriteEmojis.sweep(entries), loaded)
        // The swept state was written back - a fresh parse of the file finds it.
        assertEquals(loaded, FavoriteEmojiStore.load(context))
    }
    
    @Test
    fun `the tone key round-trips and clamps`() {
        FavoriteEmojiStore.saveTone(context, 3)
        assertEquals(3, FavoriteEmojiStore.loadTone(context))
        
        FavoriteEmojiStore.saveTone(context, 9)
        assertEquals(5, FavoriteEmojiStore.loadTone(context))
        
        FavoriteEmojiStore.saveTone(context, -1)
        assertEquals(0, FavoriteEmojiStore.loadTone(context))
    }
    
    @Test
    fun `an absent tone key loads as the base tone`() {
        assertEquals(0, FavoriteEmojiStore.loadTone(context))
        assertTrue(FavoriteEmojiStore.load(context).isNotEmpty()) // the favorites key is untouched
    }
}
