// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import android.content.Context
import org.json.JSONArray

/**
 * Persists the favorites list (L-03, D-665) across sessions as a compact JSON array in
 * [android.content.SharedPreferences], mirroring [RecentEmojiStore] exactly: the same prefs file
 * (`adaptkey_emoji`), its own key, the same corrupt-JSON resilience (an unreadable value degrades
 * to an empty list, never a crash). Not part of the settings backup - favorites are device-local,
 * exactly like the recents they sit beside.
 */
object FavoriteEmojiStore {
    
    private const val PREFS = "adaptkey_emoji"
    private const val KEY_FAVORITES = "favorites"
    
    /**
     * @param context any valid context (the input method service)
     * @return the persisted favorites list (most recently favorited first), or empty when nothing is stored
     */
    fun load(context: Context): List<String> {
        val json = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_FAVORITES, null)
            ?: return emptyList()
        return runCatching {
            val array = JSONArray(json)
            (0 until array.length()).map { array.getString(it) }
        }.getOrDefault(emptyList())
    }
    
    /**
     * @param context any valid context (the input method service)
     * @param favorites the favorites list to persist (most recently favorited first)
     */
    fun save(context: Context, favorites: List<String>) {
        val array = JSONArray()
        favorites.forEach { array.put(it) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FAVORITES, array.toString())
            .apply()
    }
}
