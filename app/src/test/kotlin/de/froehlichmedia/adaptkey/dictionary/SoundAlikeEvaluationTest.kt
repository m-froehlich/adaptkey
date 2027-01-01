// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import de.froehlichmedia.adaptkey.keyboard.LayoutRegistry
import de.froehlichmedia.adaptkey.language.DiacriticFoldingRegistry
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.language.LanguageRules
import de.froehlichmedia.adaptkey.language.LanguageRulesRegistry
import de.froehlichmedia.adaptkey.suggestion.KeyboardProximityRegistry
import de.froehlichmedia.adaptkey.suggestion.SoundAlikeLetters
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.io.File
import java.util.Random

/**
 * D-724: evaluates the letters that sound alike with the real dictionary of every language that books them: words with c and k
 * swapped must be corrected more often than without the feature, and not wrongly more often. Skipped when a dictionary is not
 * reachable from the test's working directory.
 */
class SoundAlikeEvaluationTest {
    
    /** Cuts the candidates like [SqliteDictionaryStore] does; the in-memory store returns the whole dictionary, which takes far too long. */
    private class BucketedStore(private val words: InMemoryDictionaryStore, entries: List<WordEntry>) : DictionaryStore by words {
        
        private val buckets = entries.sortedByDescending { it.frequency }.map { it.word }.groupBy { it.lowercase().first() to it.length }
        
        override fun correctionCandidates(token: String): List<String> = correctionCandidates(token, setOf(token.first()))
        
        override fun correctionCandidates(token: String, firstChars: Set<Char>): List<String> {
            return firstChars.flatMap { first ->
                val bucket = (token.length - 1..token.length + 1).flatMap { buckets[first to it].orEmpty() }
                if (first == token.first()) bucket else bucket.sortedByDescending { words.frequencyOf(it) }.take(BUCKET_LIMIT)
            }
        }
    }
    
    private data class Result(val right: Int, val wrong: Int)
    
    private fun find(vararg candidates: String): File? = candidates.map { File(it) }.firstOrNull { it.exists() }
    
    /** Words of some frequency with one c written as k or the other way round, if that is no word itself; never "ch" or "ck". */
    private fun misspellings(entries: List<WordEntry>, store: DictionaryStore, meant: Char, typed: Char): List<Pair<String, String>> {
        return entries.filter { it.frequency >= 20 && it.word.length >= 4 }.map { it.word.lowercase() }.flatMap { word ->
            word.indices
                .filter { word[it] == meant && word.getOrNull(it + 1) !in setOf('h', 'k') && word.getOrNull(it - 1) != 'c' }
                .map { word.replaceRange(it, it + 1, typed.toString()) to word }
        }.filter { !store.isKnownWord(it.first) }.shuffled(Random(1)).take(SAMPLE)
    }
    
    private fun correct(provider: DictionarySuggestionProvider, cases: List<Pair<String, String>>): Result {
        val answers = cases.mapNotNull { (typed, word) -> provider.autocorrectFor(typed, null)?.let { it.lowercase() == word } }
        return Result(answers.count { it }, answers.count { !it })
    }
    
    @ParameterizedTest
    @CsvSource("GERMAN, de", "ENGLISH, en", "DUTCH, nl", "DANISH, da", "NORWEGIAN, nb", "SWEDISH, sv")
    fun `swapped c and k are corrected more often and not more wrongly`(language: Language, code: String) {
        val file = find("../dictionaries/$code/dict.tsv", "dictionaries/$code/dict.tsv", "src/main/assets/$code/dict.tsv", "app/src/main/assets/$code/dict.tsv")
        assumeTrue(file != null, "dictionary $code not reachable from ${File(".").absolutePath}")
        val entries = DictionaryAssetParser.parseWords(file!!.readText(Charsets.UTF_8))
        val store = BucketedStore(InMemoryDictionaryStore().also { words -> entries.forEach(words::putWord) }, entries)
        val rules = LanguageRulesRegistry.rulesFor(language)
        val rulesWithout = object : LanguageRules by rules {
            override fun soundAlikeLetters(): SoundAlikeLetters = SoundAlikeLetters.NONE
        }
        fun provider(languageRules: LanguageRules) = DictionarySuggestionProvider(
            store,
            languageRules = languageRules,
            diacriticFolding = DiacriticFoldingRegistry.foldingFor(language),
            keyboardProximity = KeyboardProximityRegistry.forLayoutKind(LayoutRegistry.kindFor(language))
        )
        
        for ((meant, typed) in listOf('k' to 'c', 'c' to 'k')) {
            val cases = misspellings(entries, store, meant, typed)
            val before = correct(provider(rulesWithout), cases)
            val after = correct(provider(rules), cases)
            val report = "$code, $typed for $meant, ${cases.size} words: $before -> $after"
            println(report)
            assertTrue(after.right >= before.right + cases.size / 4, report)
            assertTrue(after.wrong <= before.wrong, report)
        }
    }
    
    private companion object {
        
        const val SAMPLE = 150
        const val BUCKET_LIMIT = 300
    }
}
