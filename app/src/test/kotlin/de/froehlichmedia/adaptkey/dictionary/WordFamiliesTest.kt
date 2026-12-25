// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import de.froehlichmedia.adaptkey.language.GermanRules
import de.froehlichmedia.adaptkey.prediction.CasusEngineTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** D-694: forms of unknown nouns, derived from the repository's German dictionary. */
class WordFamiliesTest {
    
    /** The German dictionary without one word family. */
    private class Without(private val store: DictionaryStore) : DictionaryStore by store {
        
        var hidden: Lexeme? = null
        
        override fun readingsOf(word: String): WordFormsResult {
            val forms = (store.readingsOf(word) as? WordFormsResult.Found)?.forms.orEmpty().filter { it.lexeme != hidden }
            return if (forms.isEmpty()) WordFormsResult.UnknownWord else WordFormsResult.Found(forms)
        }
    }
    
    private val links = GermanRules.caseProbe().compoundLinks
    
    private fun WordFamilies.form(word: String, vararg features: String): String? =
        of(word)?.forms?.firstOrNull { form -> form.bundles.any { it.containsAll(features.toList()) && it.none { f -> f.startsWith('*') } } }?.text
    
    @Test
    fun `a compound is declined like its last part`() {
        val families = WordFamilies(CasusEngineTest.STORE, links)
        assertEquals("Testpakete", families.form("Testpaket", "NOM", "PL"))
        assertEquals("Testpaketen", families.form("Testpakete", "DAT", "PL"))
        assertEquals("Testpaket", families.of("Testpaketen")?.reading?.lexeme?.lemma)
        assertEquals(setOf("NEUT"), families.of("Testpaket")?.reading?.lexeme?.features?.intersect(WordFamilies.GENDERS))
        // The vowel changes at the seam.
        assertEquals("Testäpfel", families.form("Testapfel", "NOM", "PL"))
        assertEquals("Test-Pakete", families.form("Test-Paket", "NOM", "PL"))
    }
    
    @Test
    fun `an ending counts only after the preparation`() {
        val families = WordFamilies(CasusEngineTest.STORE, links)
        assertNull(families.of("Xyptierung"))
        families.prepare()
        assertEquals("Xyptierungen", families.form("Xyptierung", "DAT", "PL"))
        assertEquals("Xyptierung", families.of("Xyptierungen")?.reading?.lexeme?.lemma)
    }
    
    @Test
    fun `unclear words have no family`() {
        val families = WordFamilies(CasusEngineTest.STORE, links).apply { prepare() }
        // "Formen" are several shapes, but also "das Formen".
        listOf("Blorx", "Xq", "", "Testformen", "Xyzpaket").forEach { assertNull(families.of(it), it) }
    }
    
    @Test
    fun `nouns taken out of the dictionary get their own forms back`() {
        val store = Without(CasusEngineTest.STORE)
        val families = WordFamilies(store, links).apply { prepare() }
        val nouns = CasusEngineTest.STORE.lexemes("N", Int.MAX_VALUE).filter { FormPatterns.RARE !in it.features }
        val sample = nouns.filterIndexed { i, _ -> i % 25 == 0 }
        var answered = 0
        val wrong = ArrayList<String>()
        for (lexeme in sample) {
            store.hidden = lexeme
            if (store.readingsOf(lexeme.lemma) is WordFormsResult.Found) {
                continue
            }
            val family = families.of(lexeme.lemma) ?: continue
            answered++
            val right = store.formsOf(lexeme).flatMap { form -> form.bundles.map { it to form.text } }.groupBy({ it.first }, { it.second })
            val derived = family.forms.flatMap { form -> form.bundles.map { it to form.text } }.groupBy({ it.first }, { it.second })
            val sameGender = lexeme.features intersect WordFamilies.GENDERS == family.reading.lexeme.features intersect WordFamilies.GENDERS
            if (!sameGender || derived.any { (function, texts) -> right[function]?.none { it in texts } == true }) {
                wrong.add(lexeme.lemma)
            }
        }
        println("derived $answered of ${sample.size}, wrong ${wrong.size}: $wrong")
        assertTrue(answered >= sample.size * 0.5, "$answered of ${sample.size}")
        assertTrue(wrong.size <= answered * 0.03, "${wrong.size} of $answered: $wrong")
    }
}
