// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.proofread

/**
 * D-673 (Proofread Panel): what proofreading knows about one language besides its dictionary, read from `assets/proofread/`.
 *
 * @property opening the text the mini-LLM reads before the user's own, so that it knows the language from the first word on
 * @property titles words that are followed by a name, lower-cased
 */
class ProofreadLanguage private constructor(
    val opening: String,
    val titles: Set<String>,
    private val sets: Map<String, Set<String>>,
    private val slips: Map<String, Set<String>>
) {
    
    /**
     * @param word a word in its usual casing
     *
     * @return the words it is often confused with, without itself
     */
    fun confusedWith(word: String): Set<String> = sets[word].orEmpty()
    
    /**
     * @param word a word in its usual casing
     *
     * @return the words that are really meant when so many people write this one, e.g. "dass" for "das"
     */
    fun oftenMeant(word: String): Set<String> = slips[word].orEmpty()
    
    companion object {
        
        /**
         * @param text the content of a language file: a kind, a tab and the words per line; `#` starts a comment
         *
         * @return the language, or null if the file has no opening
         */
        fun parse(text: String): ProofreadLanguage? {
            var opening = ""
            val titles = HashSet<String>()
            val sets = HashMap<String, MutableSet<String>>()
            val slips = HashMap<String, MutableSet<String>>()
            for (line in text.lineSequence().map { it.trim() }) {
                val value = line.substringAfter('\t', "")
                if (line.startsWith("#") || value.isEmpty()) {
                    continue
                }
                val words = value.split(' ').filter { it.isNotEmpty() }
                when (line.substringBefore('\t')) {
                    "opening" -> opening = value
                    "title" -> words.mapTo(titles) { it.lowercase() }
                    "slip" -> slips.getOrPut(words.first()) { LinkedHashSet() }.addAll(words.drop(1))
                    "set" -> words.forEach { word -> sets.getOrPut(word) { LinkedHashSet() }.addAll(words - word) }
                }
            }
            return if (opening.isEmpty()) null else ProofreadLanguage(opening, titles, sets, slips)
        }
    }
}
