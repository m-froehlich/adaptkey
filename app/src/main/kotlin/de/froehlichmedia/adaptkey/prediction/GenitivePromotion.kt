// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import de.froehlichmedia.adaptkey.suggestion.Suggestion

/**
 * D-654 round 9 (the user's call - "Idealerweise sollte die Grundform nicht mal mehr enthalten
 * sein"): the DETERMINISTIC genitive promotion - the casus engine's tier-1 answer for the case the
 * six device rounds proved the mini-LLM cannot judge. The device evidence (History §687): asked to
 * continue "Das ist die Nachricht des kanz", the model completed the ADJECTIVE ("kanzlerlichen") -
 * it does not resolve the Kanzler/Kanzlers question at all, and its fires/no-ops carried no
 * reliable casus verdict in six device rounds.
 *
 * The dictionary answers the question deterministically: the completions already carry BOTH forms
 * of a noun (the base "Kanzler" and the dict's own genitive entry "Kanzlers" with its lemma link
 * back to the base), and the determiner before the fragment ("des", "eines") demands the genitive.
 * The rule: after a genitive determiner, a completion pair (base, base+s/es) whose flexion's lemma
 * link confirms the base collapses to the genitive form - the genitive inherits the base's slot
 * and score, the base leaves the bar ("die Grundform nicht mal mehr enthalten").
 *
 * The suffix+lemma double check is what keeps the plural forms out: "Kanzel"+"s" is "Kanzels",
 * not the delivered "Kanzeln" (the plural, lemma "Kanzel") - the plural never collapses after
 * a genitive determiner (its genitive is "der Kanzeln"). "Monate" (lemma "Monat") fails the same
 * way. Pure, Android-free, deterministic - the ranking mechanic runs at tier-1 speed (no LLM, no
 * decode), with the case keys as per-language data at the LanguageRules seam.
 *
 * MARKED FOR REMOVAL (the release decision, 2026-12-17): the user judges this whole mechanic
 * absurd ("absurde Code, der hardcodiert auf deutsche Schlüsselkonstrukte wie 'des' geht") and
 * keeps it in the 1.5.42/727 release ONLY because it is already built - it is scheduled to be
 * excised with the overall rework of the feature. Nothing here may grow.
 */
object GenitivePromotion {
    
    /** The masculine/neuter genitive-singular suffixes (des Kindes, des Kanzlers). */
    private val GENITIVE_SUFFIXES = listOf("s", "es")
    
    /**
     * True when [determiner] (the token before the slot, case-insensitive) is one of the ACTIVE
     * language's genitive case keys ([keys] - the LanguageRules seam's per-language inventory; the
     * caller reads [de.froehlichmedia.adaptkey.language.LanguageRules.genitiveCaseKeys]). The keys
     * are DATA, never hardcoded - the user's round-9 objection: the constructions committing a
     * case are per-language and open-ended (determiners, possessives, genitive prepositions), and
     * the inventory grows as language-pack data.
     */
    fun determinerIsGenitive(determiner: String, keys: Set<String>): Boolean {
        return determiner.lowercase() in keys
    }
    
    /**
     * Collapses the delivered (base, genitive) pairs after a genitive determiner.
     *
     * @param completions the ranked completions
     * @param lemmaOf the store's lemma link for a completion word (null when unlinked)
     * @return the list with every (base, genitive) pair collapsed to the genitive form at the
     *         base's own slot and score; unchanged when no pair exists (or the lemma link does
     *         not confirm the relationship)
     */
    fun collapse(completions: List<Suggestion>, lemmaOf: (String) -> String?): List<Suggestion> {
        val byLower = completions.associateBy { it.word.lowercase() }
        val dropped = HashSet<String>()
        val inherited = HashMap<String, Suggestion>()
        for (base in completions) {
            val baseLower = base.word.lowercase()
            for (suffix in GENITIVE_SUFFIXES) {
                val genitive = byLower[baseLower + suffix] ?: continue
                val lemma = lemmaOf(genitive.word)?.lowercase()
                if (lemma != baseLower) {
                    continue
                }
                dropped.add(baseLower)
                // The genitive inherits the base's slot and score - it leads where the base led.
                inherited[genitive.word.lowercase()] = genitive.copy(score = base.score)
                break
            }
        }
        if (dropped.isEmpty()) {
            return completions
        }
        return completions.mapNotNull { candidate ->
            val lower = candidate.word.lowercase()
            when {
                lower in dropped -> null
                lower in inherited -> inherited[lower]
                else -> candidate
            }
        }
    }
}
