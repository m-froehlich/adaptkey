// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import android.content.Context
import de.froehlichmedia.adaptkey.dictionary.LanguagePackStorage
import de.froehlichmedia.adaptkey.language.Language

/**
 * Reads the emoji search terms of a language (L-03, D-317, D-703): English is built in, every other language brings them in its
 * language pack.
 */
object EmojiKeywordLoader {
    
    private const val ENGLISH_ASSET = "en/emoji.tsv"
    
    /**
     * @param context any valid context
     * @param language the language
     * @return its index, or null if its pack has no emoji terms, as in packs from before D-703
     */
    fun load(context: Context, language: Language): EmojiKeywordIndex? = read(context, language) { EmojiKeywordParser.parse(it, language) }
    
    /**
     * @param context any valid context
     * @param language the language
     * @return D-682: its chip words, or null if there is no file to read them from
     */
    fun loadChipWords(context: Context, language: Language): EmojiChipWords? = read(context, language) { EmojiChipWords.parse(it, language) }
    
    private fun <T> read(context: Context, language: Language, parse: (Sequence<String>) -> T): T? {
        return runCatching {
            val input = if (language == Language.ENGLISH) {
                context.assets.open(ENGLISH_ASSET)
            } else {
                LanguagePackStorage.emojiFile(context, language).inputStream()
            }
            input.bufferedReader(Charsets.UTF_8).useLines(parse)
        }.getOrNull()
    }
}
