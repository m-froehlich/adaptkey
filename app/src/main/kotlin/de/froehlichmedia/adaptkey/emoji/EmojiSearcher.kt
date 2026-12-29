// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import de.froehlichmedia.adaptkey.language.Language
import java.util.concurrent.Executor

/**
 * D-703: loads the terms of the emoji search when they are needed, searches off the main thread and gives the memory back.
 * The public functions belong to the main thread.
 *
 * @param background runs one task after the other; the loaded terms are only touched there
 * @param main delivers the results
 * @param load the terms of a language, null if it has none
 * @param baseForms see [EmojiSearch.search]
 */
class EmojiSearcher(
    private val background: Executor,
    private val main: Executor,
    private val load: (Language) -> EmojiKeywordIndex?,
    private val baseForms: (Language, String) -> List<String>
) {
    
    private val loaded = HashMap<Language, EmojiKeywordIndex?>()
    private var latest = 0
    
    /**
     * Loads the terms in advance.
     *
     * @param languages the languages to search
     */
    fun prepare(languages: List<Language>) {
        background.execute { indexes(languages) }
    }
    
    /**
     * @param query what the user typed
     * @param languages the languages to search, the most important one first
     * @param onResult gets the emoji without skin tones, unless a newer search or [release] came in between
     */
    fun search(query: String, languages: List<Language>, onResult: (List<String>) -> Unit) {
        val request = ++latest
        background.execute {
            val result = EmojiSearch.search(query, indexes(languages), baseForms)
            main.execute {
                if (request == latest) {
                    onResult(result)
                }
            }
        }
    }
    
    /** Forgets the terms, because the search is over or a language pack has changed. A running search has no result any more. */
    fun release() {
        latest++
        background.execute { loaded.clear() }
    }
    
    private fun indexes(languages: List<Language>): Map<Language, EmojiKeywordIndex> {
        val indexes = LinkedHashMap<Language, EmojiKeywordIndex>()
        for (language in languages) {
            // Not getOrPut(), which would look for the missing terms of a language again and again.
            if (language !in loaded) {
                loaded[language] = load(language)
            }
            loaded[language]?.let { indexes[language] = it }
        }
        return indexes
    }
}
