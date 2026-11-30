// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.language

import android.content.Context

/**
 * Persists the active input language / alphabet (G-01) across service restarts, in a small private
 * SharedPreferences file of its own (kept out of the settings prefs so it does not trigger the settings
 * change listener). D-280: defaults to English - the one language always bundled - rather than German, now
 * that German is an installable language pack like any other; [de.froehlichmedia.adaptkey.AdaptKeyService]
 * separately falls back to English too if the persisted value is no longer installed at all (its own
 * language pack having been removed since).
 *
 * D-615: alongside the language, the store persists HOW it was reached - by an explicit user choice
 * (the G-01 space swipe, D-502's fresh-install adoption) or by an automatic switch (the D-130
 * sustained-language promotion, the removed-language fallback). That bit is what keeps the D-615
 * layout semantics consistent across service restarts: with the layout-follows-explicit-switch setting
 * on, an explicitly chosen English stays QWERTY after a restart, while an auto-promoted English stays
 * pinned to the system language (QWERTZ on a German device) exactly as it was at the moment of the
 * promotion. Pre-D-615 installs have no stored bit; it reads as false - the conservative direction that
 * reproduces the D-400 pin until the user's next explicit switch writes it.
 */
object ActiveLanguageStore {
    
    private const val PREFS = "adaptkey_state"
    private const val KEY_ACTIVE_LANGUAGE = "active_language"
    private const val KEY_ACTIVE_LANGUAGE_EXPLICIT = "active_language_explicit"
    
    /**
     * Persists the active input language and how it was reached.
     *
     * @param context any valid context
     * @param language the active input language
     * @param explicit D-615: whether [language] was reached by an explicit user choice (true: the G-01
     *        space swipe, D-502's fresh-install adoption; false: the D-130 promotion, the removed-language
     *        fallback) - see the class KDoc for why this is persisted, not just kept in memory
     */
    fun save(context: Context, language: Language, explicit: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_LANGUAGE, language.name)
            .putBoolean(KEY_ACTIVE_LANGUAGE_EXPLICIT, explicit)
            .apply()
    }
    
    /**
     * Loads the persisted active input language.
     *
     * @param context any valid context
     * @return the stored language, or [Language.ENGLISH] when none is stored or it is unrecognised
     */
    fun load(context: Context): Language {
        val stored = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_LANGUAGE, null)
        return Language.entries.firstOrNull { it.name == stored } ?: Language.ENGLISH
    }
    
    /**
     * D-615: loads the persisted explicit-switch bit written by [save]. False when nothing is stored
     * (pre-D-615 installs, a wiped state file) - see the class KDoc for the conservative-default reasoning.
     *
     * @param context any valid context
     * @return whether the persisted active language was reached by an explicit user choice
     */
    fun loadExplicit(context: Context): Boolean {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ACTIVE_LANGUAGE_EXPLICIT, false)
    }
}
