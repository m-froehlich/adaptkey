// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import de.froehlichmedia.adaptkey.language.GermanRules
import de.froehlichmedia.adaptkey.suggestion.Umlaut
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.io.File
import java.util.Random

/**
 * D-688: compares variants of the German dictionary on everyday sentences (`german_typing_corpus.txt`), to see what a data
 * round does to typing before it ships. A measuring tool, not a pin: it only runs with the environment variable
 * `ADAPTKEY_TYPING_DICTS` (dict.tsv files, separated by `;`) and writes its table next to the first one.
 * A file `<name>.forms.tsv` next to `<name>.tsv` is loaded as the form layer of that variant.
 *
 * Per variant, with the preceding words as context:
 * - **letters**: after how many typed letters the word is among the first three chips (its full length if never),
 * - **changed**: correctly typed words that would be silently replaced,
 * - **typos**: one slip per word of five letters or more (neighbouring key, swapped, missing or doubled letter; the same slips
 *   for every variant): silently repaired, silently turned into another word, left alone, and whether the intended word is
 *   among the first three chips.
 */
class TypingComparisonTest {
    
    private class Result(val letters: Map<String, Int>, val changed: List<String>, val typos: Map<String, String>, val seen: Int)
    
    /** The in-memory store with the bounded searches of [SqliteDictionaryStore], so that the measurement ends today. */
    private class IndexedStore(private val store: InMemoryDictionaryStore, words: List<WordEntry>, bigrams: List<DictionaryAssetParser.Bigram>) :
        DictionaryStore by store {
        
        private val byFrequency = words.sortedWith(compareByDescending<WordEntry> { it.frequency }.thenBy { it.word.lowercase() })
        private val buckets = byFrequency.groupBy({ it.word.lowercase()[0] to it.word.length }, { it.word })
        private val prefixes = byFrequency.groupBy { it.word.lowercase().take(2) }
        private val singles = byFrequency.groupBy { it.word.lowercase().take(1) }
        private val successors = bigrams.sortedByDescending { it.count }.groupBy({ it.previousWord.lowercase() }, { it.word })
        
        private fun candidates(token: String, firstChars: Set<Char>, limit: Int): List<String> {
            val own = token.lowercase().firstOrNull()
            return firstChars.flatMap { char ->
                val bucket = (token.length - 1..token.length + 1).flatMap { buckets[char to it].orEmpty() }
                if (char == own) bucket else bucket.sortedByDescending { store.frequencyOf(it) }.take(limit)
            }
        }
        
        override fun correctionCandidates(token: String): List<String> =
            correctionCandidates(token, setOfNotNull(token.lowercase().firstOrNull()))
        
        override fun correctionCandidates(token: String, firstChars: Set<Char>): List<String> =
            candidates(token, firstChars, maxOf(300, 2000 / maxOf(1, firstChars.size)))
        
        override fun diacriticCandidates(token: String, firstChars: Set<Char>): List<String> = correctionCandidates(token, firstChars)
        
        override fun unigramsByPrefix(prefix: String, limit: Int): List<WordEntry> {
            val key = prefix.lowercase()
            val bucket = if (key.length < 2) singles[key].orEmpty() else prefixes[key.take(2)].orEmpty()
            return bucket.asSequence().filter { it.word.startsWith(key, ignoreCase = true) }.take(limit).toList()
        }
        
        override fun nextWords(previousWord: String, limit: Int): List<String> =
            successors[previousWord.lowercase()].orEmpty().take(limit).map { store.entryOf(it)?.word ?: it }
    }
    
    private fun corpus(): List<List<String>> {
        return TypingComparisonTest::class.java.getResourceAsStream("/german_typing_corpus.txt")!!
            .bufferedReader().readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split(' ') }
    }
    
    private fun slip(word: String, random: Random): String {
        val rows = listOf("qwertzuiopü", "asdfghjklöä", "yxcvbnm")
        while (true) {
            val at = 1 + random.nextInt(word.length - 1)
            val typo = when (random.nextInt(4)) {
                0 -> {
                    val row = rows.firstOrNull { word[at] in it } ?: continue
                    val key = row.getOrNull(row.indexOf(word[at]) + if (random.nextBoolean()) 1 else -1) ?: continue
                    word.replaceRange(at, at + 1, key.toString())
                }
                1 -> if (at + 1 < word.length) word.substring(0, at) + word[at + 1] + word[at] + word.substring(at + 2) else continue
                2 -> word.removeRange(at, at + 1)
                else -> word.substring(0, at) + word[at] + word.substring(at)
            }
            if (typo != word) {
                return typo
            }
        }
    }
    
    private fun measure(file: File, bigrams: File): Result {
        val store = InMemoryDictionaryStore()
        val words = DictionaryAssetParser.parseWords(file.readText())
        words.forEach(store::putWord)
        GermanRules.bundledConfusablesBlacklist().forEach {
            store.blacklist(it, BlacklistCategory.BUNDLED, BlacklistOrigin.BUNDLED_SEED, 0L)
        }
        File(file.path.removeSuffix(".tsv") + ".forms.tsv").takeIf { it.exists() }?.let { store.importForms(it.reader()) }
        val pairs = DictionaryAssetParser.parseBigrams(bigrams.readText())
        pairs.forEach { store.putBigram(it.previousWord, it.word, it.count) }
        val provider = DictionarySuggestionProvider(IndexedStore(store, words, pairs), languageRules = GermanRules, diacriticFolding = Umlaut)
        val random = Random(688)
        val letters = LinkedHashMap<String, Int>()
        val changed = ArrayList<String>()
        val typos = LinkedHashMap<String, String>()
        var seen = 0
        corpus().forEachIndexed { number, words ->
            words.forEachIndexed { i, word ->
                val previous = words.getOrNull(i - 1)
                val previous2 = words.getOrNull(i - 2)
                fun top3(typed: String) = provider.suggestionsFor(typed, previous, previous2, includeExpensiveFallbacks = true) { false }
                    .take(3).any { it.word.equals(word, ignoreCase = true) }
                
                val lower = word.lowercase()
                if (lower.length >= 4) {
                    letters["$number/$i $word"] = (1 until lower.length).firstOrNull { top3(lower.substring(0, it)) } ?: lower.length
                }
                val repaired = provider.diacriticRestoration(lower, previous) ?: provider.autocorrectFor(lower, previous)
                if (repaired != null && !repaired.equals(word, ignoreCase = true)) {
                    changed.add("$word→$repaired")
                }
                if (lower.length >= 5) {
                    val typo = slip(lower, random)
                    val result = provider.diacriticRestoration(typo, previous) ?: provider.autocorrectFor(typo, previous)
                    typos["$number/$i $typo ($word)"] = when {
                        result == null -> "left"
                        result.equals(word, ignoreCase = true) -> "repaired"
                        else -> "wrong: $result"
                    }
                    if (top3(typo)) {
                        seen++
                    }
                }
            }
        }
        return Result(letters, changed, typos, seen)
    }
    
    @Test
    fun compare() {
        val files = System.getenv("ADAPTKEY_TYPING_DICTS").orEmpty().split(';').filter { it.isNotBlank() }.map { File(it) }
        assumeTrue(files.isNotEmpty(), "ADAPTKEY_TYPING_DICTS not set")
        val bigrams = listOf("../dictionaries/de/bigram.tsv", "dictionaries/de/bigram.tsv").map { File(it) }.first { it.exists() }
        val results = files.parallelStream().map { it to measure(it, bigrams) }.toList()
        val out = StringBuilder()
        results.forEach { (file, result) ->
            val kinds = result.typos.values.groupingBy { it.substringBefore(':') }.eachCount()
            out.append(
                "${file.name}: letters ${"%.3f".format(result.letters.values.average())}, " +
                    "after 2: ${result.letters.values.count { it <= 2 }}, after 3: ${result.letters.values.count { it <= 3 }} of " +
                    "${result.letters.size}; changed ${result.changed.size} ${result.changed}; typos $kinds, " +
                    "in the first three chips ${result.seen} of ${result.typos.size}\n"
            )
        }
        val (_, first) = results.first()
        results.drop(1).forEach { (file, result) ->
            val moved = first.letters.keys.filter { first.letters[it] != result.letters[it] }
            out.append("\n${file.name} against ${results.first().first.name}\n")
            out.append("earlier: ${moved.filter { result.letters[it]!! < first.letters[it]!! }.map { "$it ${first.letters[it]}→${result.letters[it]}" }}\n")
            out.append("later: ${moved.filter { result.letters[it]!! > first.letters[it]!! }.map { "$it ${first.letters[it]}→${result.letters[it]}" }}\n")
            out.append("typos: ${first.typos.keys.filter { first.typos[it] != result.typos[it] }.map { "$it ${first.typos[it]} → ${result.typos[it]}" }}\n")
        }
        File(files.first().absoluteFile.parentFile, "typing_comparison.txt").writeText(out.toString())
    }
}
