// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import java.text.Normalizer
import java.util.Locale
import kotlin.math.ln

/**
 * The searchable fields of a [SearchDocument], with their BM25F weights (title > keywords > summary/entries >
 * breadcrumb); the title outweighs the others combined, so a title hit beats a keyword-plus-summary hit.
 */
enum class SearchField(val weight: Double) {
    TITLE(5.0),
    KEYWORDS(2.0),
    SUMMARY(1.0),
    ENTRIES(1.0),
    BREADCRUMB(0.4)
}

/** One searchable item; [id] is opaque to the engine. */
data class SearchDocument(val id: String, val fields: Map<SearchField, String>)

/** A ranked match: [matchedTokens] of the query's distinct tokens hit the document. */
data class SearchHit(val id: String, val score: Double, val matchedTokens: Int)

/**
 * In-memory BM25F ranking over a small, fixed document set (the settings, ~100 documents) - pure Kotlin,
 * cheap enough to run on every keystroke.
 *
 * Every query token is OR'ed; a document's score is the sum over the tokens it matches, each token taking its
 * best-scoring index term, times the share of query tokens matched (so documents matching more tokens rank
 * higher). A token matches a term exactly, as a prefix if it is the token still being typed (last token, no
 * trailing separator), or - only if it is no index term itself - within one edit (transpositions included) of
 * a term, both having at least [TYPO_MIN_LENGTH] characters; the latter two are penalized. Ties keep the
 * documents' input order.
 */
class SettingsSearchEngine(documents: List<SearchDocument>, private val k1: Double = 1.2, private val b: Double = 0.75) {

    private class Posting(val doc: Int, val tf: IntArray)

    private val ids: List<String> = documents.map { it.id }
    private val fieldLengths: Array<IntArray> = Array(documents.size) { IntArray(FIELDS.size) }
    private val averageLengths = DoubleArray(FIELDS.size)
    private val postings = HashMap<String, MutableList<Posting>>()
    private val idf = HashMap<String, Double>()

    init {
        documents.forEachIndexed { doc, document ->
            val counts = HashMap<String, IntArray>()
            for ((field, text) in document.fields) {
                val tokens = tokenize(text)
                fieldLengths[doc][field.ordinal] += tokens.size
                for (token in tokens) {
                    counts.getOrPut(token) { IntArray(FIELDS.size) }[field.ordinal]++
                }
            }
            for ((term, tf) in counts) {
                postings.getOrPut(term) { mutableListOf() } += Posting(doc, tf)
            }
        }
        for (f in FIELDS.indices) {
            averageLengths[f] = if (documents.isEmpty()) 0.0 else fieldLengths.sumOf { it[f] }.toDouble() / documents.size
        }
        val n = documents.size.toDouble()
        for ((term, list) in postings) {
            val df = list.size
            idf[term] = ln(1.0 + (n - df + 0.5) / (df + 0.5))
        }
    }

    /** Number of distinct index terms (for tests/diagnostics). */
    val vocabularySize: Int
        get() = postings.size

    /**
     * @param query the raw user input; a trailing separator means the last token is complete (no prefix matching)
     * @param limit maximum number of hits
     * @return hits by descending score, ties in document order
     */
    fun search(query: String, limit: Int = Int.MAX_VALUE): List<SearchHit> {
        val rawTokens = tokenize(query)
        val tokens = rawTokens.distinct()
        if (tokens.isEmpty() || ids.isEmpty()) {
            return emptyList()
        }
        // A query ending in a letter/digit is still being typed: its last token may be a prefix.
        val typingLast = query.last().isLetterOrDigit()
        val scores = DoubleArray(ids.size)
        val matched = IntArray(ids.size)
        for (token in tokens) {
            val allowPrefix = typingLast && token == rawTokens.last()
            val best = DoubleArray(ids.size)
            for ((term, factor) in expand(token, allowPrefix)) {
                val termIdf = idf.getValue(term)
                for (posting in postings.getValue(term)) {
                    val score = factor * termIdf * saturate(posting)
                    if (score > best[posting.doc]) {
                        best[posting.doc] = score
                    }
                }
            }
            for (doc in best.indices) {
                if (best[doc] > 0.0) {
                    scores[doc] += best[doc]
                    matched[doc]++
                }
            }
        }
        return scores.indices
            .filter { matched[it] > 0 }
            .map { SearchHit(ids[it], scores[it] * matched[it] / tokens.size, matched[it]) }
            .withIndex()
            .sortedWith(compareByDescending<IndexedValue<SearchHit>> { it.value.score }.thenBy { it.index })
            .take(limit)
            .map { it.value }
    }

    /** BM25F: field-weighted, length-normalized term frequency, saturated once over all fields. */
    private fun saturate(posting: Posting): Double {
        var tf = 0.0
        for (f in FIELDS.indices) {
            val count = posting.tf[f]
            if (count == 0) {
                continue
            }
            val average = averageLengths[f].takeIf { it > 0.0 } ?: 1.0
            val norm = 1.0 - b + b * fieldLengths[posting.doc][f] / average
            tf += FIELDS[f].weight * count / norm
        }
        return tf * (k1 + 1.0) / (tf + k1)
    }

    /** @return the index terms [token] matches, each with its score factor (exact 1, prefix/typo penalized) */
    private fun expand(token: String, allowPrefix: Boolean): Map<String, Double> {
        val result = HashMap<String, Double>()
        if (token in postings) {
            result[token] = 1.0
        }
        // A correctly spelled term is not a typo of its neighbours ("sound" is not "found").
        val typo = token.length >= TYPO_MIN_LENGTH && token !in postings
        if (!allowPrefix && !typo) {
            return result
        }
        for (term in postings.keys) {
            if (term == token) {
                continue
            }
            val factor = when {
                allowPrefix && term.startsWith(token) -> PREFIX_FACTOR
                typo && term.length >= TYPO_MIN_LENGTH && withinOneEdit(token, term) -> TYPO_FACTOR
                else -> continue
            }
            result[term] = factor
        }
        return result
    }

    companion object {
        private val FIELDS = SearchField.values()

        const val PREFIX_FACTOR = 0.8
        const val TYPO_FACTOR = 0.6
        const val TYPO_MIN_LENGTH = 5

        private val COMBINING_MARKS = Regex("\\p{Mn}+")
        private val SPECIAL_FOLDS = mapOf(
            'ß' to "ss", 'æ' to "ae", 'œ' to "oe", 'ø' to "o", 'ł' to "l", 'đ' to "d", 'ð' to "d", 'þ' to "th", 'ı' to "i"
        )

        /**
         * Lowercases, folds diacritics (ä -> a, ß -> ss) and splits on everything but letters and digits; in a
         * whitespace-delimited chunk made only of symbols ("'", "(!?#)") each symbol but brackets and
         * separators ([SEPARATORS]) is a token of its own.
         */
        fun tokenize(text: String): List<String> {
            val tokens = mutableListOf<String>()
            for (chunk in text.split(WHITESPACE)) {
                if (chunk.isEmpty()) {
                    continue
                }
                val folded = fold(chunk)
                if (folded.none { it.isLetterOrDigit() }) {
                    var i = 0
                    while (i < folded.length) {
                        val end = folded.offsetByCodePoints(i, 1)
                        val symbol = folded.substring(i, end)
                        if (symbol !in SEPARATORS) {
                            tokens += symbol
                        }
                        i = end
                    }
                    continue
                }
                val current = StringBuilder()
                for (c in folded) {
                    if (c.isLetterOrDigit()) {
                        current.append(c)
                    } else if (current.isNotEmpty()) {
                        tokens += current.toString()
                        current.clear()
                    }
                }
                if (current.isNotEmpty()) {
                    tokens += current.toString()
                }
            }
            return tokens
        }

        private val WHITESPACE = Regex("\\s+")

        /** Punctuation that only structures text ("Export / import", "A › B", "(…)"); never a token. */
        private val SEPARATORS = setOf(
            "-", "–", "—", "/", "\\", "&", "›", "»", "«", "…", "·", "|", ",", ";", "(", ")", "[", "]", "{", "}"
        )

        /** Lowercase and strip diacritics: "Lautstärke" -> "lautstarke", "Größe" -> "grosse". */
        fun fold(text: String): String {
            val lower = text.lowercase(Locale.ROOT)
            val special = StringBuilder(lower.length)
            for (c in lower) {
                special.append(SPECIAL_FOLDS[c] ?: c)
            }
            return COMBINING_MARKS.replace(Normalizer.normalize(special, Normalizer.Form.NFD), "")
        }

        /** Optimal-string-alignment distance <= 1: one insertion, deletion, substitution or adjacent swap. */
        fun withinOneEdit(a: String, b: String): Boolean {
            if (a == b) {
                return true
            }
            if (kotlin.math.abs(a.length - b.length) > 1) {
                return false
            }
            var i = 0
            while (i < a.length && i < b.length && a[i] == b[i]) {
                i++
            }
            return when {
                a.length == b.length ->
                    a.regionMatches(i + 1, b, i + 1, a.length - i - 1) ||
                        (i + 1 < a.length && a[i] == b[i + 1] && a[i + 1] == b[i] &&
                            a.regionMatches(i + 2, b, i + 2, a.length - i - 2))
                a.length > b.length -> a.regionMatches(i + 1, b, i, b.length - i)
                else -> b.regionMatches(i + 1, a, i, a.length - i)
            }
        }
    }
}
