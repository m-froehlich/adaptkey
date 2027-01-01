// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.snippet

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * D-677: the user's text snippets in a private file of their own, for all languages. Nothing but the editor and the backup import
 * writes here; unlike learned words, snippets never expire.
 */
object SnippetStore {
    
    private const val PREFS = "adaptkey_snippets"
    private const val KEY_ENTRIES = "entries"
    private const val FIELD_SHORTCUT = "shortcut"
    private const val FIELD_EXPANSION = "expansion"
    private const val FIELD_CREATED_AT = "createdAtMillis"
    private const val FIELD_UPDATED_AT = "updatedAtMillis"
    
    /** The snippets by key, together with the stored text they were read from. */
    private class Snapshot(val json: String?, val byKey: Map<String, Snippet>)
    
    @Volatile
    private var snapshot = Snapshot(null, emptyMap())
    
    /**
     * @param context any valid context
     *
     * @return every snippet, in no particular order
     */
    fun all(context: Context): List<Snippet> = byKey(context).values.toList()
    
    /**
     * Cheap enough for every keystroke: the stored text is parsed only after a change.
     *
     * @param context any valid context
     * @param shortcut the word being typed, in any casing
     *
     * @return the snippet with exactly this shortcut, or null
     */
    fun find(context: Context, shortcut: String): Snippet? {
        val snippets = byKey(context)
        return if (snippets.isEmpty()) null else snippets[Snippet.keyOf(shortcut)]
    }
    
    /**
     * Adds a snippet or replaces the one with the same shortcut.
     *
     * @param context any valid context
     * @param shortcut the shortcut
     * @param expansion the text to insert
     * @param nowMillis the time of the change
     * @param replacedShortcut the shortcut the edited snippet had before, or null for a new one
     *
     * @throws IllegalArgumentException if the shortcut or the text is not valid
     */
    fun put(context: Context, shortcut: String, expansion: String, nowMillis: Long, replacedShortcut: String? = null) {
        require(Snippet.isValidShortcut(shortcut)) { "invalid shortcut" }
        require(Snippet.isValidExpansion(expansion)) { "invalid expansion" }
        val snippets = LinkedHashMap(byKey(context))
        val edited = replacedShortcut?.let { snippets.remove(Snippet.keyOf(it)) }
        val createdAt = (edited ?: snippets[Snippet.keyOf(shortcut)])?.createdAtMillis ?: nowMillis
        val snippet = Snippet(shortcut, expansion, createdAt, nowMillis)
        snippets[snippet.key] = snippet
        save(context, snippets.values)
    }
    
    /**
     * @param context any valid context
     * @param shortcut the shortcut of the snippet to delete, in any casing
     */
    fun remove(context: Context, shortcut: String) {
        val snippets = LinkedHashMap(byKey(context))
        if (snippets.remove(Snippet.keyOf(shortcut)) != null) {
            save(context, snippets.values)
        }
    }
    
    /**
     * Takes over the snippets of a backup: an imported one replaces the one with the same shortcut, all others stay. Entries that are not
     * valid are skipped.
     *
     * @param context any valid context
     * @param imported the snippets of the backup
     */
    fun restoreAll(context: Context, imported: List<Snippet>) {
        val valid = imported.filter { Snippet.isValidShortcut(it.shortcut) && Snippet.isValidExpansion(it.expansion) }
        if (valid.isNotEmpty()) {
            save(context, (byKey(context) + valid.associateBy { it.key }).values)
        }
    }
    
    /**
     * @param snippets the snippets to write, here or into a backup
     *
     * @return the snippets as JSON
     */
    fun encode(snippets: Collection<Snippet>): JSONArray {
        val array = JSONArray()
        snippets.forEach { snippet ->
            val obj = JSONObject()
            obj.put(FIELD_SHORTCUT, snippet.shortcut)
            obj.put(FIELD_EXPANSION, snippet.expansion)
            obj.put(FIELD_CREATED_AT, snippet.createdAtMillis)
            obj.put(FIELD_UPDATED_AT, snippet.updatedAtMillis)
            array.put(obj)
        }
        return array
    }
    
    /**
     * @param array what [encode] has written
     *
     * @return the snippets
     *
     * @throws org.json.JSONException if an entry has no shortcut or no text
     */
    fun decode(array: JSONArray): List<Snippet> {
        return (0 until array.length()).map { index ->
            val obj = array.getJSONObject(index)
            Snippet(obj.getString(FIELD_SHORTCUT), obj.getString(FIELD_EXPANSION), obj.optLong(FIELD_CREATED_AT), obj.optLong(FIELD_UPDATED_AT))
        }
    }
    
    private fun byKey(context: Context): Map<String, Snippet> {
        val json = prefs(context).getString(KEY_ENTRIES, null)
        val current = snapshot
        if (current.json == json) {
            return current.byKey
        }
        val snippets = runCatching { decode(JSONArray(json)) }.getOrDefault(emptyList()).associateBy { it.key }
        snapshot = Snapshot(json, snippets)
        return snippets
    }
    
    private fun save(context: Context, snippets: Collection<Snippet>) {
        prefs(context).edit().putString(KEY_ENTRIES, encode(snippets).toString()).apply()
    }
    
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
