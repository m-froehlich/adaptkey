// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import de.froehlichmedia.adaptkey.dictionary.DictionaryStore
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech
import de.froehlichmedia.adaptkey.dictionary.WordEntry
import de.froehlichmedia.adaptkey.language.CaseProbe
import de.froehlichmedia.adaptkey.language.GermanRules
import de.froehlichmedia.adaptkey.suggestion.Suggestion
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * D-694: the choice of the right form. The scores of `german_casus_scores.tsv` come from the shipped model and the shipped
 * scoring code (`form-scorer.cpp`), run on the desktop; the dictionary is the repository's German one.
 */
class CasusEngineTest {
    
    private class Row(val set: String, val text: String, val word: String, val accepted: List<String>, val scores: Map<String, Float>)
    
    private fun rows(): List<Row> {
        val lines = CasusEngineTest::class.java.getResourceAsStream("/german_casus_scores.tsv")!!.bufferedReader().readLines()
        val forms = lines[0].removePrefix("#").split(' ')
        return lines.drop(1).map { line ->
            val (set, text, word, accepted, scores) = line.split('\t')
            Row(set, text, word, accepted.split(','), forms.zip(scores.split(' ').map { it.toFloat() }).toMap())
        }
    }
    
    private fun engine(): CasusEngine = checkNotNull(CasusEngine.create(GermanRules.caseProbe(), STORE))
    
    private fun answer(text: String, noun: String, adjective: String = "neu"): CasusEngine.Answer {
        val engine = engine()
        return engine.questionFor(text)
            .withNouns(engine.nounForms.map { if (it == noun) 0f else -5f })
            .withAdjectives(engine.adjectiveForms.map { if (it == adjective) 0f else -5f })
    }
    
    private fun CasusEngine.Answer.words(typed: String, vararg words: String): List<String> =
        apply(words.mapIndexed { i, word -> Suggestion(word, 100.0 - i) }, typed).first.map { it.word }
    
    @Test
    fun `the forms of the test sentences are right`() {
        val engine = engine()
        val wrong = HashMap<String, MutableList<String>>()
        var spoiled = 0
        val rows = rows()
        for (row in rows) {
            val answer = engine.questionFor(row.text)
                .withNouns(engine.nounForms.map(row.scores::getValue))
                .withAdjectives(engine.adjectiveForms.map(row.scores::getValue))
            val word = answer.apply(listOf(Suggestion(row.word, 1.0)), "").first.single().word
            // Both genitives are right: "Tags" and "Tages".
            if (word !in row.accepted && row.accepted.none { word.replace(Regex("es$"), "s") == it.replace(Regex("es$"), "s") }) {
                wrong.getOrPut(row.set) { ArrayList() }.add("${row.text} $word (${row.accepted.joinToString("/")})")
                spoiled += if (row.word in row.accepted) 1 else 0
            }
        }
        val report = wrong.entries.joinToString("\n") { "${it.key}: ${it.value}" }
        // The published dictionary still lacks "am", "ins" and the like (branch `dictionary-languages`).
        assertTrue(wrong["B"].orEmpty().size <= 7, report)
        assertTrue(wrong.values.sumOf { it.size } <= 14, report)
        assertTrue(spoiled <= 4, "$spoiled\n$report")
    }
    
    @Test
    fun `without a form layer or a probe word there is no engine`() {
        assertNull(CasusEngine.create(GermanRules.caseProbe(), InMemoryDictionaryStore()))
        assertNull(CasusEngine.create(CaseProbe(listOf("Quatschwort"), "neu"), STORE))
        assertNotNull(engine())
    }
    
    @Test
    fun `without scores every word stays as it is`() {
        val answer = engine().questionFor("Das Dach des")
        assertEquals(listOf("Haus", "neue"), answer.words("", "Haus", "neue"))
        assertTrue(answer.needsAdjectives("neue"))
        assertFalse(answer.needsAdjectives("neu"))
        assertFalse(answer.needsAdjectives("Haus"))
        assertFalse(answer("Das Dach des", "Mannes").needsAdjectives("neue"))
    }
    
    @Test
    fun `the article rules out what the model prefers`() {
        assertEquals(listOf("Hauses"), answer("Das Dach des", "Mann").words("", "Haus"))
        assertEquals(listOf("Hauses"), answer("Das Dach des großen", "Mann").words("", "Haus"))
        // No form of a feminine noun fits, so nothing changes.
        assertEquals(listOf("Republik"), answer("Die Tür des", "Männer").words("", "Republik"))
        // A comma ends the influence of the article.
        assertEquals(listOf("Haus"), answer("wegen des,", "Mann").words("", "Haus"))
    }
    
    @Test
    fun `a word family is offered once in its best place`() {
        val (suggestions, changes) = answer("Wir spielen mit den", "Männern")
            .apply(listOf(Suggestion("Kind", 9.0), Suggestion("und", 8.0), Suggestion("Kinder", 7.0), Suggestion("Hund", 6.0)), "")
        assertEquals(listOf("Kindern", "und", "Hunden"), suggestions.map { it.word })
        assertEquals(listOf(9.0, 8.0, 6.0), suggestions.map { it.score })
        assertEquals(mapOf("kindern" to "Kind", "hunden" to "Hund"), changes)
    }
    
    @Test
    fun `a form that was offered anyway is no change by the model`() {
        val (suggestions, changes) = answer("Das Dach des", "Mannes").apply(listOf(Suggestion("Haus", 2.0), Suggestion("Hauses", 1.0)), "H")
        assertEquals(listOf("Hauses"), suggestions.map { it.word })
        assertEquals(emptyMap<String, String>(), changes)
    }
    
    @Test
    fun `typed letters are never taken back`() {
        assertEquals(listOf("Kinder"), answer("Ich sehe das", "Mann").words("Kinde", "Kinder"))
        assertEquals(listOf("Kind"), answer("Ich sehe das", "Mann").words("Kin", "Kinder"))
        // The vowel may change, the user is still typing the base form.
        assertEquals(listOf("Häuser"), answer("Dort stehen drei", "Männer").words("Hau", "Haus"))
    }
    
    @Test
    fun `a learned noun follows, but no other unknown word`() {
        val entries = mapOf(
            "Testpaket" to setOf(PartOfSpeech.NOUN), "Blorx" to setOf(PartOfSpeech.NOUN), "Testmann" to setOf(PartOfSpeech.NOUN, PartOfSpeech.PROPER_NOUN),
            "Testweg" to emptySet(), "deswegen" to setOf(PartOfSpeech.OTHER), "Prüfpaket" to setOf(PartOfSpeech.NOUN)
        )
        val learned = object : DictionaryStore by STORE {
            override fun entryOf(word: String): WordEntry? = entries[word]?.let { WordEntry(word, 5, it) }
            override fun learnedCasingOf(word: String): String? = word.takeIf { it in entries && it != "Prüfpaket" }
        }
        val engine = checkNotNull(CasusEngine.create(GermanRules.caseProbe(), learned))
        fun form(text: String, noun: String, word: String): String {
            val answer = engine.questionFor(text).withNouns(engine.nounForms.map { if (it == noun) 0f else -5f })
            return answer.apply(listOf(Suggestion(word, 1.0)), "").first.single().word
        }
        assertEquals("Testpaketen", form("Wir arbeiten mit den", "Männern", "Testpaket"))
        assertEquals("Testpakets", form("Der Inhalt des", "Mannes", "Testpaket"))
        assertEquals("Testmann", form("Wir arbeiten mit den", "Männern", "Testmann"))
        // No noun, not learned, or no known kind of word.
        listOf("Blorx", "Testweg", "deswegen", "Deswegen", "Prüfpaket").forEach { word ->
            assertEquals(word, form("Wir arbeiten mit den", "Männern", word))
        }
    }
    
    @Test
    fun `weak nouns change in the singular too`() {
        assertEquals(listOf("Jungen"), answer("Wir helfen dem", "Mann").words("", "Junge"))
        assertEquals(listOf("Junge"), answer("Da kommt der", "Mann").words("", "Junge"))
    }
    
    @Test
    fun `adjectives follow, but adverbs and comparatives stay`() {
        val answer = answer("Mit einem", "Mann", "neuen")
        assertEquals(listOf("schönen"), answer.words("", "schöne"))
        assertEquals(listOf("schön"), answer.words("", "schön"))
        assertEquals(listOf("schöner"), answer.words("", "schöner"))
        assertEquals(listOf("schönsten"), answer.words("", "schönste"))
    }
    
    @Test
    fun `words of other kinds and unknown words stay`() {
        assertEquals(listOf("der", "ging", "Xyzzy"), answer("Das Dach des", "Mannes").words("", "der", "ging", "Xyzzy"))
    }
    
    companion object {
        
        /** Another file can be tried with the environment variable. */
        val STORE: DictionaryStore = InMemoryDictionaryStore().apply {
            val file = System.getenv("ADAPTKEY_FORMS_DE")?.let(::File)
                ?: listOf("../dictionaries/de/forms.tsv", "dictionaries/de/forms.tsv").map(::File).first { it.isFile }
            importForms(file.reader())
        }
    }
}
