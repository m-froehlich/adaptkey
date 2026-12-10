// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.suggestion.DiacriticFolding
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * In-memory per-language cache for the asset/pack-file backed resources [SettingsStore] resolves
 * (letter hints, abbreviations, diacritic folding), so repeated settings loads and language switches do
 * no file IO. Thread-safe: values may be loaded on a background thread (prewarm) and read on the main
 * thread. [invalidate] bumps a generation, so a load that raced with an invalidation never stores its
 * (possibly stale) result.
 */
class LanguageResourceCache<V : Any> {

    private val values = ConcurrentHashMap<Language, V>()
    private val generation = AtomicInteger()

    /** @return the cached value for [language], loading (and caching) it with [loader] on a miss */
    fun getOrLoad(language: Language, loader: () -> V): V {
        values[language]?.let { return it }
        val startGeneration = generation.get()
        val loaded = loader()
        if (generation.get() == startGeneration) {
            values.putIfAbsent(language, loaded)?.let { return it }
        }
        return loaded
    }

    /** Drops every cached value (a language pack was installed, updated or removed). */
    fun invalidate() {
        generation.incrementAndGet()
        values.clear()
    }

    /** @return whether a value for [language] is currently cached */
    fun isCached(language: Language): Boolean = values.containsKey(language)
}

/** The caches behind [SettingsStore]'s per-language loads, invalidated together on any pack change. */
object LanguageResourceCaches {
    val letterHints = LanguageResourceCache<Map<Char, String>>()
    val abbreviations = LanguageResourceCache<Set<String>>()
    val diacriticFolding = LanguageResourceCache<DiacriticFolding>()

    /** Call after any language-pack file change (install, update, removal). */
    fun invalidateAll() {
        letterHints.invalidate()
        abbreviations.invalidate()
        diacriticFolding.invalidate()
    }
}
