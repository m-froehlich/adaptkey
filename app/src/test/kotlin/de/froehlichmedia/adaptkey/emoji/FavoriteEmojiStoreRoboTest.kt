// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Pins [FavoriteEmojiStore]'s persistence round trip and its corrupt-JSON resilience (D-665). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FavoriteEmojiStoreRoboTest {
    
    private val context: Context = RuntimeEnvironment.getApplication()
    
    @Test
    fun `save then load round-trips the list in order`() {
        FavoriteEmojiStore.save(context, listOf("😂", "🫡", "1️⃣"))
        
        assertEquals(listOf("😂", "🫡", "1️⃣"), FavoriteEmojiStore.load(context))
    }
    
    @Test
    fun `an empty save loads back empty`() {
        FavoriteEmojiStore.save(context, emptyList())
        
        assertEquals(emptyList<String>(), FavoriteEmojiStore.load(context))
    }
    
    @Test
    fun `a corrupt stored value loads back empty instead of crashing`() {
        context.getSharedPreferences("adaptkey_emoji", Context.MODE_PRIVATE)
            .edit()
            .putString("favorites", "not json at all")
            .commit()
        
        assertEquals(emptyList<String>(), FavoriteEmojiStore.load(context))
    }
    
    @Test
    fun `nothing stored loads empty`() {
        assertEquals(emptyList<String>(), FavoriteEmojiStore.load(context))
    }
}
