// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

/**
 * D-641 M3: builds the stock-dictionary TSV over the learned words - the user's own request ("so
 * dass ich sie ins Stock-Wörterbuch aufnehmen kann"), served from the Learned Words editor. The
 * format is exactly the bundled `dict.tsv` word-line grammar [DictionaryAssetParser] reads:
 * `<word>\t<frequency>\t<pos,comma,separated>\t<lemma>` - the POS field may be empty, the lemma
 * field is optional and OMITTED when the entry carries no link (the stock format's dominant shape),
 * so an exported file ingests like any other stock fragment. Every learned entry is exported
 * (§2a call: the full inventory, lemma empty where none), frequencies in the store's own scale.
 * Kept pure so the format is JVM-testable against the asset parser's grammar.
 */
object LearnedWordsTsv {
    
    /**
     * @param entries the learned entries (any order - the stock ingestion re-sorts; the caller
     *        decides the export order)
     * @return the dict.tsv-shaped file content, one word line per entry, LF-separated, trailing LF
     */
    fun build(entries: List<LearnedWordEntry>): String {
        return entries.joinToString(separator = "\n", postfix = if (entries.isEmpty()) "" else "\n") { entry ->
            val pos = entry.partsOfSpeech.joinToString(separator = ",")
            val base = "${entry.word}\t${entry.frequency}\t$pos"
            if (entry.lemma.isNullOrEmpty()) base else "$base\t${entry.lemma}"
        }
    }
}
