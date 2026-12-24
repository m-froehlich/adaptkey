// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import java.io.IOException
import java.io.Reader

/**
 * D-688: reads a language pack's `forms.tsv` as a stream. The format is written by `dictionaries/word_forms.py`, whose
 * header describes it: a header line, then bundle sets (`B`), patterns (`P`) and lexemes (`L`), in this order.
 *
 * Unlike [DictionaryAssetParser], which skips a broken line, this parser refuses the whole file: ids are line positions, so
 * one lost line would silently shift all following ones and produce wrong word forms.
 */
object WordFormsParser {
    
    private const val HEADER = "#forms\t1"
    
    /** Receives the content in file order. */
    interface Target {
        
        /** @param texts consecutive bundle sets, see [FormPatterns.Builder.addBundles] */
        fun bundles(texts: List<String>)
        
        /** @param texts consecutive patterns, see [FormPatterns.Builder.addPattern] */
        fun patterns(texts: List<String>)
        
        /** @param rows a part of the lexemes; called several times */
        fun lexemes(rows: List<LexemeRow>)
    }
    
    /**
     * @param reader the UTF-8-decoded file (closed by this call)
     * @param chunkSize how many lexemes are handed over at once
     * @param target receives the content
     *
     * @throws IOException if the file cannot be read or does not follow the format; [target] may have received a part by then
     */
    @Throws(IOException::class)
    fun parse(reader: Reader, chunkSize: Int, target: Target) {
        reader.buffered().useLines { lines ->
            val iterator = lines.iterator()
            if (!iterator.hasNext() || iterator.next() != HEADER) {
                throw IOException("line 1: unknown header")
            }
            val bundles = ArrayList<String>()
            val patterns = ArrayList<String>()
            var check: FormPatterns.Builder? = FormPatterns.Builder()
            var patternCount = 0
            var chunk = ArrayList<LexemeRow>()
            var number = 1
            var rank = 0
            
            // Everything before the first lexeme is small; it is checked as a whole and handed over once.
            fun finishPatterns() {
                val builder = check ?: return
                patternCount = builder.patternCount
                target.bundles(bundles)
                target.patterns(patterns)
                check = null
            }
            
            iterator.forEach { line ->
                number++
                val parts = line.split('\t')
                val builder = check
                try {
                    when {
                        parts[0] == "B" && parts.size == 2 && builder != null && patterns.isEmpty() -> {
                            require(bundles.isNotEmpty() || parts[1].isEmpty()) { "bundle set 0 must be empty" }
                            builder.addBundles(parts[1])
                            bundles.add(parts[1])
                        }
                        parts[0] == "P" && parts.size == 2 && builder != null -> {
                            builder.addPattern(parts[1])
                            patterns.add(parts[1])
                        }
                        parts[0] == "L" && parts.size == 5 -> {
                            finishPatterns()
                            val pattern = parts[2].toIntOrNull()
                            require(pattern != null && pattern in 0 until patternCount) { "unknown pattern" }
                            chunk.add(LexemeRow(parts[1], pattern, parts[3], parts[4], rank++))
                            if (chunk.size == chunkSize) {
                                target.lexemes(chunk)
                                chunk = ArrayList()
                            }
                        }
                        else -> throw IllegalArgumentException("unexpected line")
                    }
                } catch (e: IllegalArgumentException) {
                    throw IOException("line $number: ${e.message}", e)
                }
            }
            finishPatterns()
            if (chunk.isNotEmpty()) {
                target.lexemes(chunk)
            }
        }
    }
}
