// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.io.IOException

/**
 * D-688: the word-form query and its file format. [SAMPLE] was written by `dictionaries/word_forms.py`, so the Python writer
 * and this reader are tested against each other.
 */
class WordFormsTest {
    
    private fun store(text: String = SAMPLE) = InMemoryDictionaryStore().apply { importForms(text.reader()) }
    
    private fun texts(result: WordFormsResult): List<String> =
        (result as WordFormsResult.Found).forms.map { it.text }.sorted()
    
    private fun lemmas(word: String, store: DictionaryStore = store()): List<String> =
        (store.readingsOf(word) as WordFormsResult.Found).forms.map { it.lexeme.lemma }.sorted()
    
    @Test
    fun `a word belongs to all its families whatever its casing`() {
        assertEquals(listOf("Junge", "jung"), lemmas("junge"))
        assertEquals(listOf("Junge", "jung"), lemmas("Junge"))
        assertEquals(listOf("Junge", "jung"), lemmas("JUNGE"))
    }
    
    @Test
    fun `prefix umlaut and suppletive forms are found`() {
        assertEquals(listOf("machen"), lemmas("gemacht"))
        assertEquals(listOf("jung"), lemmas("jünger"))
        assertEquals(listOf("sein"), lemmas("war"))
        assertEquals(listOf("дом"), lemmas("ДОМА"))
    }
    
    @Test
    fun `a combination no pattern has is unknown`() {
        assertEquals(WordFormsResult.UnknownWord, store().readingsOf("gemachen"))
        assertEquals(WordFormsResult.UnknownWord, store().forms("Jungenen", setOf("DAT")))
        assertEquals(WordFormsResult.UnknownWord, store().readingsOf(""))
    }
    
    @Test
    fun `without a form layer there is no data`() {
        val empty = InMemoryDictionaryStore()
        assertEquals(WordFormsResult.NoData, empty.readingsOf("Junge"))
        assertEquals(WordFormsResult.NoData, empty.forms("Junge", setOf("DAT")))
    }
    
    @Test
    fun `variants are all returned in their true casing`() {
        assertEquals(listOf("Tages", "Tags"), texts(store().forms("tag", setOf("GEN", "SG"))))
    }
    
    @Test
    fun `the wanted features must come from one function`() {
        // "Jungen" is ACC;SG and NOM;PL here - it must not answer a question for ACC;PL.
        assertEquals(emptyList<String>(), texts(store().forms("Junge", setOf("ACC", "PL"))))
        assertEquals(listOf("Jungen"), texts(store().forms("Junge", setOf("ACC", "SG"))))
    }
    
    @Test
    fun `an answer carries only the matching functions and the inherent features`() {
        val form = (store().forms("Junge", setOf("PL")) as WordFormsResult.Found).forms.single { it.lexeme.lemma == "Junge" }
        assertEquals(listOf(setOf("NOM", "PL")), form.bundles)
        assertEquals(setOf("MASC"), form.lexeme.features)
        assertEquals("N", form.lexeme.partOfSpeech)
    }
    
    @Test
    fun `the whole family contains every form once`() {
        val store = store()
        val lexeme = (store.readingsOf("gemacht") as WordFormsResult.Found).forms.single().lexeme
        assertEquals(listOf("gemacht", "machen", "macht"), store.formsOf(lexeme).map { it.text }.sorted())
    }
    
    @Test
    fun `families come from common to rare with the word's own lemma first and rare homographs last`() {
        // "Polen" is a country, a form of "Pole" and one of "Pol"; here "polen" is a verb nobody uses.
        val store = store(
            """
            #forms→1
            B→
            B→NOM;SG
            B→NOM;PL
            B→NFIN
            P→+en:3
            P→+e:1 +en:2
            P→+:1 +e:2 +en:2
            P→+en:1
            L→pol→0→V→*RARE
            L→Pol→1→N→MASC
            L→Pol→2→N→MASC
            L→Pol→3→PROPN→NEUT
            """.trimIndent().replace('→', '\t')
        )
        val readings = (store.readingsOf("Polen") as WordFormsResult.Found).forms
        assertEquals(listOf("Polen", "Pole", "Pol", "polen"), readings.map { it.lexeme.lemma })
    }
    
    @Test
    fun `the usual form comes first and marked ones last`() {
        val store = store(
            """
            #forms→1
            B→
            B→NOM;SG|DAT;SG
            B→GEN;SG
            B→DAT;SG;*ARCH|GEN;SG;*RARE
            P→+:1 +e:3 +es:2 +s:2
            L→Tag→0→N→MASC
            """.trimIndent().replace('→', '\t')
        )
        val genitive = (store.forms("Tag", setOf("GEN")) as WordFormsResult.Found).forms
        assertEquals(listOf("Tages", "Tags", "Tage"), genitive.map { it.text })
        assertEquals(listOf("Tag", "Tage"), (store.forms("Tag", setOf("DAT")) as WordFormsResult.Found).forms.map { it.text })
    }
    
    @Test
    fun `broken files are refused as a whole and name the line`() {
        mapOf(
            "" to "line 1",
            "#forms\t2\n" to "line 1",
            "#forms\t1\nB\tNOM\n" to "line 2",
            "#forms\t1\nB\t\nP\t+:7\n" to "line 3",
            "#forms\t1\nB\t\nP\tx:0\n" to "line 3",
            "#forms\t1\nB\t\nP\t+:0\nL\tx\t3\tN\t\n" to "line 4",
            "#forms\t1\nB\t\nP\t+:0\nL\tx\n" to "line 4",
            "#forms\t1\nB\t\nP\t+:0\nL\tx\t0\tN\t\nB\tNOM\n" to "line 5"
        ).forEach { (text, line) ->
            val store = store()
            val error = assertThrows(IOException::class.java) { store.importForms(text.reader()) }
            assertEquals(line, error.message!!.substringBefore(':'))
            assertEquals(WordFormsResult.NoData, store.readingsOf("Junge"))
        }
    }
    
    companion object {
        
        val SAMPLE = """
#forms→1
B→
B→NOM;SG
B→GEN;SG
B→IND;PRS;3;SG
B→NFIN
B→ACC;SG|NOM;PL
B→CMPR;PRED
B→GEN;SG|NOM;PL
B→IND;PST;3;SG
B→POS;PRED
B→POS;STR;NOM;PL
B→PTCP;PST
P→+:1 +es:2 +s:2
P→+:1 +n:5
P→+:1 +а:7
P→+en:4 +t:3 ge+t:11
P→+sein:4 +ist:3 +war:8
P→ju+:9 ju+e:10 jü+er:6
L→→4→V→
L→Junge→1→N→MASC
L→mach→3→V→
L→ng→5→ADJ→
L→Tag→0→N→MASC
L→дом→2→N→MASC
""".trimStart().replace('→', '\t')
    }
}
