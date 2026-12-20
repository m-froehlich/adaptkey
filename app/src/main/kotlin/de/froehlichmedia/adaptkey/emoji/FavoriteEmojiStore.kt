// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists the favorites entries (L-03, D-666) across sessions as a compact JSON array of
 * `{e, c, t}` objects in [android.content.SharedPreferences] (the same prefs file the D-665
 * favorites and, before them, the recents used: `adaptkey_emoji`, key `"favorites"`).
 *
 * V2 semantics, both store-side by contract: a stored list that parses to nothing (nothing stored,
 * corrupt JSON, or the discarded D-665 string-array format) seeds the fresh-install defaults
 * ([FavoriteEmojis.seedEntries] - call 3: the unreleased D-665 intermediate state is thrown away),
 * and every load runs the decay sweep ([FavoriteEmojis.sweep] - idempotent by day), persisting the
 * swept state when it changed. Not part of the settings backup - favorites are device-local.
 */
object FavoriteEmojiStore {
    
    private const val PREFS = "adaptkey_emoji"
    private const val KEY_FAVORITES = "favorites"
    private const val KEY_TONE = "tone"
    private const val MIN_TONE = 0
    private const val MAX_TONE = 5
    
    /**
     * Loads the persisted entries, seeding and sweeping store-side: an empty/corrupt/legacy state
     * seeds the six defaults, and a non-empty state comes back decay-swept (persisted immediately
     * when the sweep changed something, so the file never drifts from what the panel shows).
     *
     * @param context any valid context (the input method service)
     * @return the current entries, in ranking order
     */
    fun load(context: Context): List<FavoriteEntry> {
        val json = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_FAVORITES, null)
        val parsed = json?.let(::parse) ?: emptyList()
        if (parsed.isEmpty()) {
            val seeded = FavoriteEmojis.seedEntries(FavoriteEmojis.today())
            save(context, seeded)
            return seeded
        }
        val swept = FavoriteEmojis.sweep(parsed)
        if (swept != parsed) {
            save(context, swept)
        }
        return swept
    }
    
    /**
     * @param context any valid context (the input method service)
     * @param entries the entries to persist, in ranking order
     */
    fun save(context: Context, entries: List<FavoriteEntry>) {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(JSONObject().put("e", entry.emoji).put("c", entry.count).put("t", entry.lastUsedDay))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FAVORITES, array.toString())
            .apply()
    }
    
    /**
     * D-666: the emoji panel's remembered skin tone (0 = the base forms, 1..5 = the tone variants),
     * in the same device-local prefs file - the switcher's selection survives sessions.
     */
    fun loadTone(context: Context): Int {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_TONE, MIN_TONE)
            .coerceIn(MIN_TONE, MAX_TONE)
    }
    
    /**
     * @param context any valid context (the input method service)
     * @param tone the tone index to persist (clamped to 0..5)
     */
    fun saveTone(context: Context, tone: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_TONE, tone.coerceIn(MIN_TONE, MAX_TONE))
            .apply()
    }
    
    /**
     * Parses the stored array. Every element must be an object carrying the three fields; the old
     * D-665 format (a plain string array) and any malformed element yield no entries, which the
     * caller treats as empty (and seeds over) - the deliberate discard of call 3, never a crash.
     */
    private fun parse(json: String): List<FavoriteEntry> {
        return runCatching {
            val array = JSONArray(json)
            (0 until array.length()).mapNotNull { index ->
                val obj = array.optJSONObject(index) ?: return@mapNotNull null
                val emoji = obj.optString("e")
                if (emoji.isEmpty()) {
                    return@mapNotNull null
                }
                FavoriteEntry(
                    emoji = emoji,
                    count = obj.optInt("c", 1),
                    lastUsedDay = obj.optLong("t", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }
}
