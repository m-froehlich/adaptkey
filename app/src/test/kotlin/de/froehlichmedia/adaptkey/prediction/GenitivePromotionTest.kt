// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.language.LanguageRulesRegistry
import de.froehlichmedia.adaptkey.suggestion.Suggestion
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Pins the D-654 deterministic genitive promotion (the device round 6 call - the "Kanzlers vor
 * Kanzler" want). Round 9 moved the case keys out of the policy into the LanguageRules seam - the
 * active language's inventory travels as per-language data (the user's round-9 objection: the
 * constructions committing a case are per-language and open-ended, never hardcoded), the policy
 * takes it as a parameter. The dict delivers both forms of a noun with the lemma link confirming the
 * relationship, and after a genitive determiner the pair collapses to the genitive form at the
 * base's own slot and score, the base leaving the bar. The suffix+lemma double check keeps the
 * plural forms out ("Kanzel"+"s" is "Kanzels", not the delivered plural "Kanzeln"). The real
 * dict's data (measured 2026-12-14): Kanzlers lemma=Kanzler, Kanzeln lemma=Kanzel (the plural),
 * Monate lemma=Monat (the plural), Kindes lemma=Kind, Landes lemma=Land.
 */
class GenitivePromotionTest {
    
    private fun suggestion(word: String, score: Double) = Suggestion(word, score)
    private fun lemmaOf(vararg pairs: Pair<String, String>): (String) -> String? {
        val map = pairs.toMap()
        return { word -> map[word] ?: map[word.lowercase()] }
    }
    
    @Test
    fun `the case keys are the active language's data - German carries des and eines`() {
        // D-654 round 9: the keys come from the LanguageRules seam (per-language data - the
        // user's objection to the hardcoded German-only inventory), the policy only matches.
        // The pin goes through the registry, so the seam is covered end to end.
        val german = LanguageRulesRegistry.rulesFor(Language.GERMAN).genitiveCaseKeys()
        assertTrue(GenitivePromotion.determinerIsGenitive("des", german))
        assertTrue(GenitivePromotion.determinerIsGenitive("Des", german))
        assertTrue(GenitivePromotion.determinerIsGenitive("eines", german))
        assertTrue(GenitivePromotion.determinerIsGenitive("wegen", german))
        assertFalse(GenitivePromotion.determinerIsGenitive("der", german))
        assertFalse(GenitivePromotion.determinerIsGenitive("die", german))
        assertFalse(GenitivePromotion.determinerIsGenitive("dem", german))
        assertFalse(GenitivePromotion.determinerIsGenitive("den", german))
        assertFalse(GenitivePromotion.determinerIsGenitive("", german))
        // A language without a genitive-key inventory never fires the collapse (the empty default).
        val greek = LanguageRulesRegistry.rulesFor(Language.GREEK).genitiveCaseKeys()
        assertFalse(GenitivePromotion.determinerIsGenitive("des", greek))
    }
    
    @Test
    fun `the pair collapses to the genitive at the base's slot and score - the base leaves`() {
        // The user's "Kanz" case, verbatim from the device bar: the dict delivered Kanzler (rank
        // 2) AND the genitive Kanzlers (rank 4). After "des" the pair collapses: Kanzlers
        // inherits Kanzler's slot weight (311, not its own 62) - the weight drives the resort,
        // so Kanzlers leads where the base led - and the base form leaves the bar.
        val completions = listOf(
            suggestion("Kanzel", 103.0),
            suggestion("Kanzler", 311.0),
            suggestion("Kanzlei", 200.0),
            suggestion("Kanzlers", 62.0),
            suggestion("Kanzeln", 37.0)
        )
        val collapsed = GenitivePromotion.collapse(completions, lemmaOf("Kanzlers" to "Kanzler"))
        
        // The base form is gone; the genitive carries the base's weight.
        assertEquals(listOf("Kanzel", "Kanzlei", "Kanzlers", "Kanzeln"), collapsed.map { it.word })
        assertEquals(311.0, collapsed.first { it.word == "Kanzlers" }.score, 1e-9)
    }
    
    @Test
    fun `the es-suffix genitive collapses too`() {
        val completions = listOf(suggestion("Kind", 1540.0), suggestion("Kindes", 351.0))
        val collapsed = GenitivePromotion.collapse(completions, lemmaOf("Kindes" to "Kind"))
        assertEquals(listOf("Kindes"), collapsed.map { it.word })
        assertEquals(1540.0, collapsed[0].score, 1e-9)
    }
    
    @Test
    fun `the plural never collapses - Kanzel plus Kanzeln stays intact`() {
        // "Kanzel"+"s" is "Kanzels", not the delivered plural "Kanzeln" - and after "des" the
        // plural's genitive is "der Kanzeln" anyway. The suffix+lemma double check keeps the
        // plural beside its base.
        val completions = listOf(suggestion("Kanzel", 103.0), suggestion("Kanzeln", 37.0))
        val collapsed = GenitivePromotion.collapse(completions, lemmaOf("Kanzeln" to "Kanzel"))
        assertEquals(listOf("Kanzel", "Kanzeln"), collapsed.map { it.word })
    }
    
    @Test
    fun `the unlinked flexion never collapses`() {
        // The lemma link must CONFIRM the relationship: a +s word without the dict's own lemma
        // link is not treated as the base's genitive (the round-8 lesson - never guess).
        val completions = listOf(suggestion("Haus", 4338.0), suggestion("Hauses", 691.0))
        val collapsed = GenitivePromotion.collapse(completions, lemmaOf())
        assertEquals(listOf("Haus", "Hauses"), collapsed.map { it.word })
    }
    
    @Test
    fun `no pair - the list is returned unchanged`() {
        val completions = listOf(suggestion("Kanzel", 103.0), suggestion("Kanzler", 311.0))
        val collapsed = GenitivePromotion.collapse(completions, lemmaOf("Kanzlers" to "Kanzler"))
        assertEquals(completions, collapsed)
    }
    
    @Test
    fun `multiple pairs collapse in one pass`() {
        // The "des " word-end bar from the device log: the dict delivered the genitives already -
        // the pairs collapse wherever both forms rode the same list.
        val completions = listOf(
            suggestion("Landes", 5729.0),
            suggestion("Jahr", 33028.0),
            suggestion("Jahres", 3177.0),
            suggestion("Menschen", 900.0)
        )
        val collapsed = GenitivePromotion.collapse(
            completions,
            lemmaOf("Landes" to "Land", "Jahres" to "Jahr")
        )
        assertEquals(listOf("Landes", "Jahres", "Menschen"), collapsed.map { it.word })
        // The genitives inherited the bases' slot weights.
        assertEquals(33028.0, collapsed[1].score, 1e-9)
    }
}
