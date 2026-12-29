// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import de.froehlichmedia.adaptkey.language.Language
import java.util.Locale

/**
 * D-682: the words of one language that offer an emoji while they are typed. Unlike in the emoji search, accents count: "pêche" is
 * not "péché".
 */
class EmojiChipWords private constructor(private val language: Language, private val emojiByWord: Map<String, String>) {
    
    /** The number of words. */
    val size: Int get() = emojiByWord.size
    
    /**
     * @param typed the word as typed
     * @return its emoji without a skin tone, or null if the word has none
     */
    fun emojiFor(typed: String): String? = if (typed.isEmpty()) null else emojiByWord[key(typed, language)]
    
    /**
     * @param text the text before the caret
     * @return the emoji of its last word if exactly one space follows that word, otherwise null
     */
    fun emojiBehind(text: CharSequence): String? = WORD_AND_SPACE.find(text)?.let { emojiFor(it.groupValues[1]) }
    
    companion object {
        
        // The word stands alone: not the end of an address or of a word with a hyphen.
        private val WORD_AND_SPACE = Regex("(?:^|[\\s\\p{Ps}\\p{Pi}\"'])(\\p{L}+(?:['’`´]\\p{L}+)*) $")
        private const val CHIP_LINE = "C\t"
        private val APOSTROPHES = Regex("[’‘ʻʼ`´]")
        
        /**
         * @param lines the lines of an `emoji.tsv`, see [EmojiKeywordParser]
         * @param language the language of the words; Serbian ones are found in Latin letters as well
         *
         * @return the words, none for a file without chip lines
         */
        fun parse(lines: Sequence<String>, language: Language): EmojiChipWords {
            val words = HashMap<String, String>()
            for (line in lines) {
                val fields = if (line.startsWith(CHIP_LINE)) line.trimEnd('\r').split('\t') else continue
                if (fields.size != 3 || fields[1].isBlank() || fields[2].isBlank()) {
                    continue
                }
                val word = key(fields[1], language)
                words[word] = fields[2]
                if (language == Language.SERBIAN) {
                    words.putIfAbsent(EmojiSearchText.serbianLatin(word), fields[2])
                }
            }
            return EmojiChipWords(language, words)
        }
        
        // In the language's own way, as a Turkish capital I belongs to the dotless ı.
        private fun key(word: String, language: Language): String {
            return word.lowercase(Locale.forLanguageTag(language.code)).replace(APOSTROPHES, "'")
        }
    }
}
