// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import java.text.Normalizer

/**
 * Turns raw address-book name fields (given/middle/family/display name) into the word tokens the
 * keyboard should know: "Anna-Lena O'Brien" -> Anna, Lena, O'Brien.
 *
 * Rules: hyphens and other separators split; apostrophes stay inside a token (normalised to the
 * apostrophe key's own `'`); whitespace chunks that look like an email/URL are skipped; a token with a
 * digit is dropped; emoji and other symbols act as separators; tokens shorter than two letters are
 * dropped. Casing: mixed-case surfaces ("McAllister") are kept, all-lowercase ones are title-cased
 * except short particles ("van", "de", which are dropped), shouting all-caps ones of four or more
 * letters are title-cased. Deduplicated case-insensitively, first occurrence wins.
 */
object ContactNameTokenizer {

    private const val MIN_LENGTH = 2
    private const val MAX_LENGTH = 40
    private const val MAX_LOWERCASE_PARTICLE_LENGTH = 3

    /**
     * @param fields raw name fields, nulls/blank allowed
     * @param limit maximum number of distinct tokens returned
     * @return distinct name tokens in first-seen order
     */
    fun tokenize(fields: Sequence<String?>, limit: Int = Int.MAX_VALUE): List<String> {
        val seen = HashSet<String>()
        val result = ArrayList<String>()
        for (field in fields) {
            if (field.isNullOrBlank()) {
                continue
            }
            for (token in tokensOf(field)) {
                if (seen.add(token.lowercase())) {
                    result.add(token)
                    if (result.size >= limit) {
                        return result
                    }
                }
            }
        }
        return result
    }

    fun tokenize(fields: Iterable<String?>, limit: Int = Int.MAX_VALUE): List<String> = tokenize(fields.asSequence(), limit)

    /** The tokens of one raw field, in order, possibly with duplicates. */
    fun tokensOf(field: String): List<String> {
        val normalized = Normalizer.normalize(field, Normalizer.Form.NFC)
        val result = ArrayList<String>()
        for (chunk in normalized.split(WHITESPACE)) {
            if (chunk.isEmpty() || looksLikeAddress(chunk)) {
                continue
            }
            val run = StringBuilder()
            var poisoned = false
            for (c in chunk) {
                when {
                    c.isLetter() || isCombiningMark(c) -> run.append(c)
                    c in APOSTROPHES -> run.append('\'')
                    c.isDigit() -> poisoned = true
                    else -> {
                        flush(run, poisoned, result)
                        run.setLength(0)
                        poisoned = false
                    }
                }
            }
            flush(run, poisoned, result)
        }
        return result
    }

    private fun flush(run: StringBuilder, poisoned: Boolean, out: MutableList<String>) {
        if (poisoned || run.isEmpty()) {
            return
        }
        val trimmed = run.toString().trim('\'')
        if (trimmed.length < MIN_LENGTH || trimmed.length > MAX_LENGTH || trimmed.count { it.isLetter() } < MIN_LENGTH) {
            return
        }
        normalizeCase(trimmed)?.let { out.add(it) }
    }

    private fun normalizeCase(token: String): String? {
        val letters = token.filter { it.isLetter() }
        return when {
            letters.all { it.isLowerCase() } ->
                if (token.length <= MAX_LOWERCASE_PARTICLE_LENGTH) null else titleCase(token)
            letters.all { it.isUpperCase() } && letters.length >= 4 -> titleCase(token.lowercase())
            else -> token
        }
    }

    private fun titleCase(token: String): String = token.substring(0, 1).uppercase() + token.substring(1)

    private fun looksLikeAddress(chunk: String): Boolean =
        '@' in chunk || "://" in chunk || chunk.startsWith("www.", ignoreCase = true)

    private fun isCombiningMark(c: Char): Boolean {
        val type = Character.getType(c)
        return type == Character.NON_SPACING_MARK.toInt() || type == Character.COMBINING_SPACING_MARK.toInt()
    }

    private val WHITESPACE = Regex("\\s+")
    private val APOSTROPHES = setOf('\'', '’', 'ʼ', '‘')
}

/**
 * Immutable in-memory lookup over contact name surfaces: O(1) exact lookup, O(log n) prefix range
 * over the lower-cased keys, and first-character buckets for correction candidates.
 */
class ContactNameIndex private constructor(
    private val sortedKeys: Array<String>,
    private val surfaceByKey: HashMap<String, String>,
    private val byFirstChar: HashMap<Char, List<String>>
) {

    val size: Int get() = sortedKeys.size

    fun isEmpty(): Boolean = sortedKeys.isEmpty()

    /** The contact's own casing of [word], or null when it is not a contact name. */
    fun surfaceOf(word: String): String? = if (isEmpty()) null else surfaceByKey[word.lowercase()]

    fun contains(word: String): Boolean = surfaceOf(word) != null

    /** Up to [limit] surfaces whose lower-cased key starts with [prefix] (already lower-cased), alphabetical. */
    fun byPrefix(prefix: String, limit: Int): List<String> {
        if (isEmpty() || limit <= 0) {
            return emptyList()
        }
        var low = 0
        var high = sortedKeys.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (sortedKeys[mid] < prefix) low = mid + 1 else high = mid
        }
        val result = ArrayList<String>()
        var i = low
        while (i < sortedKeys.size && result.size < limit && sortedKeys[i].startsWith(prefix)) {
            result.add(surfaceByKey.getValue(sortedKeys[i]))
            i++
        }
        return result
    }

    /** Surfaces starting with one of [firstChars] (lower-case) whose length lies in [minLength]..[maxLength]. */
    fun correctionCandidates(firstChars: Set<Char>, minLength: Int, maxLength: Int): List<String> {
        if (isEmpty()) {
            return emptyList()
        }
        val result = ArrayList<String>()
        for (c in firstChars) {
            byFirstChar[c]?.forEach { if (it.length in minLength..maxLength) result.add(it) }
        }
        return result
    }

    companion object {
        val EMPTY = ContactNameIndex(emptyArray(), HashMap(), HashMap())

        /** Builds an index over [surfaces]; case-insensitive duplicates keep the first surface. */
        fun of(surfaces: Collection<String>): ContactNameIndex {
            if (surfaces.isEmpty()) {
                return EMPTY
            }
            val byKey = HashMap<String, String>(surfaces.size * 2)
            for (surface in surfaces) {
                byKey.putIfAbsent(surface.lowercase(), surface)
            }
            val keys = byKey.keys.toTypedArray().also { it.sort() }
            val buckets = HashMap<Char, MutableList<String>>()
            for (key in keys) {
                buckets.getOrPut(key[0]) { ArrayList() }.add(byKey.getValue(key))
            }
            @Suppress("UNCHECKED_CAST")
            return ContactNameIndex(keys, byKey, buckets as HashMap<Char, List<String>>)
        }
    }
}

/**
 * The shared, swappable holder every [ContactNameDictionaryStore] reads from. Written from the main
 * thread after a background load, read from the typing path and the suggestion executors.
 */
class ContactNameLexicon {
    @Volatile
    var index: ContactNameIndex = ContactNameIndex.EMPTY
}
