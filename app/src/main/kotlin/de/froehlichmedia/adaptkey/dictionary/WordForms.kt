// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

/** Kotlin makes two characters of the Turkish "İ": "i" and a loose dot. "İstanbul" would not be found as "istanbul". */
internal fun formKey(text: String): String = text.lowercase().replace("i\u0307", "i")

/**
 * D-688: one word family - a lemma with its part of speech and everything that holds for all of its forms.
 *
 * Homographs are separate lexemes: "Junge" (noun) and "jung" (adjective) both own the form "junge".
 *
 * @property stem the part shared by all forms, in its true casing; [FormPatterns] adds the rest
 * @property pattern the id of the inflection pattern in [FormPatterns]
 * @property partOfSpeech the form layer's own code ("N", "ADJ", "V", "DET", ...), as the pack writes it
 * @property features the inherent features, e.g. the gender of a noun or "GOV.WEAK" for a determiner that asks for a weak
 *           adjective
 * @property lemma the base form in its true casing
 */
data class Lexeme(
    val stem: String,
    val pattern: Int,
    val partOfSpeech: String,
    val features: Set<String>,
    val lemma: String
)

/**
 * D-688: one form of a [Lexeme].
 *
 * @property text the form in its true casing
 * @property lexeme the word family it belongs to
 * @property bundles the grammatical functions the form has; each one is complete in itself ("DAT", "PL"). Usage marks start
 *           with an asterisk ("*ARCH").
 */
data class WordForm(val text: String, val lexeme: Lexeme, val bundles: List<Set<String>>)

/** D-688: the answer to a question about word forms. It never contains a guess. */
sealed interface WordFormsResult {
    
    /** The installed dictionary has no form layer (an older pack). Nothing can be said about any word. */
    data object NoData : WordFormsResult
    
    /** The form layer does not know this word. */
    data object UnknownWord : WordFormsResult
    
    /**
     * The word is known.
     *
     * @property forms every matching form of every lexeme the word belongs to. More than one entry means that the question was
     *           ambiguous, an empty list that the word has no such form.
     */
    data class Found(val forms: List<WordForm>) : WordFormsResult
    
    /**
     * @return the word families of the answer without hardly used homographs ([FormPatterns.RARE]); empty without an answer
     */
    fun usualLexemes(): List<Lexeme> {
        return if (this is Found) forms.map { it.lexeme }.filter { FormPatterns.RARE !in it.features }.distinct() else emptyList()
    }
}

/**
 * One stored lexeme before its pattern is applied.
 *
 * @property rank the lexeme's place in the pack, which lists them from common to rare
 */
data class LexemeRow(val stem: String, val pattern: Int, val partOfSpeech: String, val features: String, val rank: Int)

/**
 * D-688: all inflection patterns of one language. A pattern is a list of cells, a cell is a prefix, a suffix and a set of
 * feature bundles; a form is prefix + stem + suffix. The first cell of a pattern is always the lemma.
 *
 * Large languages have tens of thousands of cells, so they are kept in packed arrays instead of one object per cell.
 */
class FormPatterns private constructor(
    private val affixes: Array<String>,
    private val foldedAffix: IntArray,
    private val foldedIds: Map<String, Int>,
    private val pairs: LongArray,
    private val starts: IntArray,
    private val prefixes: IntArray,
    private val suffixes: IntArray,
    private val bundleIds: IntArray,
    private val bundles: Array<List<Set<String>>>
) {
    
    /** Collects the sections of a `forms.tsv` in file order. */
    class Builder {
        
        private val affixIds = LinkedHashMap<String, Int>()
        private val starts = ArrayList<Int>().apply { add(0) }
        private val prefixes = ArrayList<Int>()
        private val suffixes = ArrayList<Int>()
        private val bundleIds = ArrayList<Int>()
        private val bundles = ArrayList<List<Set<String>>>()
        
        val patternCount: Int
            get() = starts.size - 1
        
        /**
         * @param text the bundle set, e.g. `NOM;SG|ACC;SG`; empty for the set without functions
         */
        fun addBundles(text: String) {
            bundles.add(if (text.isEmpty()) emptyList() else text.split('|').map { it.split(';').toSet() })
        }
        
        /**
         * @param text the cells, e.g. `+:1 ge+t:2`
         *
         * @throws IllegalArgumentException if a cell is malformed or names an unknown bundle set
         */
        fun addPattern(text: String) {
            text.split(' ').forEach { cell ->
                val plus = cell.indexOf('+')
                val colon = cell.lastIndexOf(':')
                require(plus >= 0 && colon > plus) { "malformed cell: $cell" }
                val bundle = cell.substring(colon + 1).toIntOrNull()
                require(bundle != null && bundle in bundles.indices) { "unknown bundle set: $cell" }
                prefixes.add(affixId(cell.substring(0, plus)))
                suffixes.add(affixId(cell.substring(plus + 1, colon)))
                bundleIds.add(bundle)
            }
            starts.add(prefixes.size)
        }
        
        private fun affixId(affix: String): Int = affixIds.getOrPut(affix) { affixIds.size }
        
        fun build(): FormPatterns {
            val affixes = affixIds.keys.toTypedArray()
            val foldedIds = HashMap<String, Int>(affixes.size * 2)
            val folded = IntArray(affixes.size) { id -> foldedIds.getOrPut(formKey(affixes[id])) { foldedIds.size } }
            val pairs = LongArray(prefixes.size) { cell -> pair(folded[prefixes[cell]], folded[suffixes[cell]]) }
            return FormPatterns(
                affixes, folded, foldedIds, pairs.distinct().sorted().toLongArray(), starts.toIntArray(),
                prefixes.toIntArray(), suffixes.toIntArray(), bundleIds.toIntArray(), bundles.toTypedArray()
            )
        }
    }
    
    /** The way a word can be split into prefix, stem and suffix so that some pattern has that prefix and suffix. */
    private class Split(val prefix: Int, val suffix: Int)
    
    private fun splits(key: String): Map<String, List<Split>> {
        val result = HashMap<String, MutableList<Split>>()
        for (start in 0..key.length) {
            val prefix = foldedIds[key.substring(0, start)] ?: continue
            for (end in start..key.length) {
                val suffix = foldedIds[key.substring(end)] ?: continue
                if (pairs.binarySearch(pair(prefix, suffix)) >= 0) {
                    result.getOrPut(key.substring(start, end)) { ArrayList() }.add(Split(prefix, suffix))
                }
            }
        }
        return result
    }
    
    /**
     * @param row a stored lexeme
     *
     * @return the lexeme, or null if its pattern does not exist
     */
    fun lexemeOf(row: LexemeRow): Lexeme? = if (row.pattern in 0 until starts.size - 1) lexeme(row) else null
    
    private fun lexeme(row: LexemeRow): Lexeme {
        val first = starts[row.pattern]
        return Lexeme(
            row.stem, row.pattern, row.partOfSpeech,
            if (row.features.isEmpty()) emptySet() else row.features.split(';').toSet(),
            affixes[prefixes[first]] + row.stem + affixes[suffixes[first]]
        )
    }
    
    /**
     * Every lexeme [word] belongs to, whatever its casing, together with the functions the word has in it.
     *
     * @param word the word to look up
     * @param rowsByStem returns the stored lexemes whose lower-cased stem is one of the given ones
     *
     * @return one [WordForm] per lexeme and casing of the form; empty if no lexeme has this form. Lexemes whose lemma is the
     *         word itself come first (same casing before other casing), then the others, each from common to rare. Hardly used
     *         homographs ([RARE]) come last.
     */
    fun readingsOf(word: String, rowsByStem: (Set<String>) -> List<LexemeRow>): List<WordForm> {
        val splits = splits(formKey(word))
        if (splits.isEmpty()) {
            return emptyList()
        }
        return rowsByStem(splits.keys).sortedBy { it.rank }.flatMap { row ->
            val possible = splits[formKey(row.stem)].orEmpty()
            if (row.pattern !in 0 until starts.size - 1) {
                return@flatMap emptyList()
            }
            val cells = (starts[row.pattern] until starts[row.pattern + 1]).filter { cell ->
                possible.any { it.prefix == foldedAffix[prefixes[cell]] && it.suffix == foldedAffix[suffixes[cell]] }
            }
            if (cells.isEmpty()) emptyList() else formsAt(lexeme(row), cells)
        }.distinct().sortedWith(
            compareBy(
                { RARE in it.lexeme.features },
                { it.lexeme.lemma != word },
                { !it.lexeme.lemma.equals(word, ignoreCase = true) }
            )
        )
    }
    
    /**
     * @param lexeme a lexeme returned by [readingsOf]
     *
     * @return all of its forms; a lemma that is no form of its own paradigm is left out
     */
    fun formsOf(lexeme: Lexeme): List<WordForm> {
        return formsAt(lexeme, (starts[lexeme.pattern] until starts[lexeme.pattern + 1]).toList())
            .filter { it.bundles.isNotEmpty() }
    }
    
    private fun formsAt(lexeme: Lexeme, cells: List<Int>): List<WordForm> {
        return cells
            .groupBy { cell -> affixes[prefixes[cell]] + lexeme.stem + affixes[suffixes[cell]] }
            .map { (text, sameText) -> WordForm(text, lexeme, sameText.flatMap { bundles[bundleIds[it]] }.distinct()) }
    }
    
    /**
     * The forms of all lexemes of [word] that have the wanted function.
     *
     * @param word any form of the word
     * @param features the wanted features; a function matches only if it has all of them at once
     * @param rowsByStem see [readingsOf]
     *
     * @return [WordFormsResult.UnknownWord] or [WordFormsResult.Found], never [WordFormsResult.NoData]. The lexemes come in the
     *         order of [readingsOf]; within a lexeme the usual form comes first and forms that only match with a usage mark last.
     */
    fun forms(word: String, features: Set<String>, rowsByStem: (Set<String>) -> List<LexemeRow>): WordFormsResult {
        val lexemes = readingsOf(word, rowsByStem).map { it.lexeme }.distinct()
        if (lexemes.isEmpty()) {
            return WordFormsResult.UnknownWord
        }
        return WordFormsResult.Found(
            lexemes.flatMap { lexeme ->
                formsOf(lexeme).mapNotNull { form ->
                    val matching = form.bundles.filter { it.containsAll(features) }
                    if (matching.isEmpty()) null else form.copy(bundles = matching)
                }.sortedBy { form -> form.bundles.all { bundle -> bundle.any { it.startsWith('*') } } }
            }
        )
    }
    
    companion object {
        
        /** The mark of a lexeme that hardly anyone uses, although it shares forms with a common one. */
        const val RARE = "*RARE"
        
        private fun pair(prefix: Int, suffix: Int): Long = (prefix.toLong() shl 32) or suffix.toLong()
    }
}
