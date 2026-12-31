// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import de.froehlichmedia.adaptkey.dictionary.DictionaryStore
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech
import de.froehlichmedia.adaptkey.dictionary.WordEntry
import de.froehlichmedia.adaptkey.language.CaseProbe
import de.froehlichmedia.adaptkey.language.CzechRules
import de.froehlichmedia.adaptkey.language.GermanRules
import de.froehlichmedia.adaptkey.language.SlovenianRules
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
    fun `an acronym stays, with the right form after it`() {
        val (suggestions, changes) = answer("Das ist gut für", "Männer").apply(listOf(Suggestion("LLM", 2.0), Suggestion("Kind", 1.0)), "")
        assertEquals(listOf("LLM", "LLMs", "Kinder"), suggestions.map { it.word })
        assertEquals(mapOf("llms" to "LLM", "kinder" to "Kind"), changes)
        assertEquals(listOf("LLM", "LLMs"), answer("Das ist gut für", "Männer").words("llm", "LLM", "LLMs"))
        assertEquals(listOf("LLM"), answer("Das ist ein", "Mann").words("llm", "LLM"))
    }
    
    @Test
    fun `typed letters are never taken back`() {
        assertEquals(listOf("Kinder"), answer("Ich sehe das", "Mann").words("Kinde", "Kinder"))
        assertEquals(listOf("Kind"), answer("Ich sehe das", "Mann").words("Kin", "Kinder"))
        // The vowel may change, the user is still typing the base form.
        assertEquals(listOf("Häuser", "Haus"), answer("Dort stehen drei", "Männer").words("Hau", "Haus"))
    }
    
    /** An answer for a text after which the model prefers "Frauen" to "Frau" by the given lead. */
    private fun pluralAnswer(text: String, lead: Float): CasusEngine.Answer {
        val engine = engine()
        val scores = mapOf("Frauen" to 0f, "Frau" to -lead, "Männer" to 0f, "Mann" to -lead, "Kinder" to 0f, "Kind" to -lead, "Kunden" to 0f, "Kunde" to -lead)
        return engine.questionFor(text).withNouns(engine.nounForms.map { scores[it] ?: -9f })
    }
    
    @Test
    fun `while typing, singular and plural are both offered if the article allows both`() {
        val answer = pluralAnswer("Das ist die", 0.5f)
        assertEquals(listOf("Zahlen", "Zahl"), answer.words("Zah", "Zahl", "Zahlen"))
        assertEquals(listOf("Zahlen", "Zahl"), answer.words("Zah", "Zahl"))
        // Only what the model has brought in is marked.
        assertEquals(mapOf("zahlen" to "Zahl"), answer.apply(listOf(Suggestion("Zahl", 1.0)), "Zah").second)
        assertEquals(emptyMap<String, String>(), answer.apply(listOf(Suggestion("Zahl", 2.0), Suggestion("Zahlen", 1.0)), "Zah").second)
        // A predicted word takes one place only.
        assertEquals(listOf("Zahlen"), answer.words("", "Zahl", "Zahlen"))
    }
    
    @Test
    fun `the other number is dropped if the model is sure or the article excludes it`() {
        assertEquals(listOf("Zahlen"), pluralAnswer("Das sind die", 4f).words("Zah", "Zahl", "Zahlen"))
        // "die" allows no singular of a masculine noun.
        assertEquals(listOf("Hunde"), pluralAnswer("Das ist die", 0.5f).words("Hun", "Hund", "Hunde"))
    }
    
    @Test
    fun `few words of the user do not drop the other number`() {
        val plurals = listOf("Bücher", "Kinder", "Hunde", "Häuser", "Tage", "Männer", "Bilder", "Tische", "Bäume", "Berge")
        val few = engineAfter("mag die" to plurals.take(4))
        assertEquals(listOf("Zahlen", "Zahl"), checkNotNull(few.learnedAnswer(few.questionFor("Ich mag die"))).words("Zah", "Zahl"))
        val many = engineAfter("mag die" to plurals)
        assertEquals(listOf("Zahlen"), checkNotNull(many.learnedAnswer(many.questionFor("Ich mag die"))).words("Zah", "Zahl"))
        // The same after exactly this noun in the plural.
        val used = engineAfter("mag die" to listOf("Zahlen"))
        val answer = used.questionFor("Ich mag die").withNouns(used.nounForms.map { if (it == "Frau") 0f else -1f })
        assertEquals(listOf("Zahlen", "Zahl"), answer.words("Zah", "Zahl", "Zahlen"))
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
    
    /** The dictionary after a user has written the followers after the words before them, each one once. */
    private fun engineAfter(vararg texts: Pair<String, List<String>>): CasusEngine {
        val learned = object : DictionaryStore by STORE {
            override fun learnedFollowers(previousPreviousWord: String?, previousWord: String, limit: Int): List<String> {
                val before = listOfNotNull(previousPreviousWord, previousWord).joinToString(" ")
                return texts.filter { it.first == before || previousPreviousWord == null && it.first.endsWith(" $before") }.flatMap { it.second }.take(limit)
            }
        }
        return checkNotNull(CasusEngine.create(GermanRules.caseProbe(), learned))
    }
    
    private fun CasusEngine.learnedWords(text: String, vararg words: String): List<String>? =
        learnedAnswer(questionFor(text))?.words("", *words)
    
    @Test
    fun `what the user has written tells the case without the model`() {
        val engine = engineAfter("arbeite mit" to listOf("Kollegen", "Freunden", "Kindern", "Büchern", "viel"))
        assertEquals(listOf("Hunden", "Frauen"), engine.learnedWords("Ich arbeite mit", "Hund", "Frau"))
        // The word before is enough if the one before that is new.
        assertEquals(listOf("Hunden"), engine.learnedWords("Wir spielen mit", "Hund"))
        assertNull(engine.learnedWords("Wir spielen ohne", "Hund"))
        // Nothing is known across a comma.
        assertNull(engine.learnedWords("Ich arbeite mit,", "Hund"))
    }
    
    @Test
    fun `few or contradicting nouns do not tell the case`() {
        assertNull(engineAfter("in den" to listOf("Urlaub", "Garten")).learnedWords("Wir fahren in den", "Berg"))
        assertNull(engineAfter("in den" to listOf("Urlaub", "Garten", "Keller", "Bergen", "Ferien", "Wäldern")).learnedWords("Wir fahren in den", "Hund"))
        assertEquals(listOf("Hund"), engineAfter("in den" to listOf("Urlaub", "Garten", "Keller", "Wald")).learnedWords("Wir fahren in den", "Hund"))
        // Wrong forms from earlier days do not count: "mit den" allows no singular.
        assertNull(engineAfter("mit den" to listOf("Kind", "Hund", "Haus", "Auto")).learnedWords("Wir spielen mit den", "Tag"))
    }
    
    @Test
    fun `a form the user has written here wins over the model`() {
        val engine = engineAfter("in den" to listOf("Bergen"))
        val answer = engine.questionFor("Wir fahren in den").withNouns(engine.nounForms.map { if (it == "Mann") 0f else -5f })
        val (suggestions, changes) = answer.apply(listOf(Suggestion("Berg", 2.0), Suggestion("Wälder", 1.0)), "")
        assertEquals(listOf("Bergen", "Wald"), suggestions.map { it.word })
        // Only what the model changed is marked.
        assertEquals(mapOf("wald" to "Wälder"), changes)
        // Both forms written: the model decides.
        val both = engineAfter("in den" to listOf("Bergen", "Berg"))
        assertEquals(listOf("Berg"), both.questionFor("Wir fahren in den").withNouns(both.nounForms.map { if (it == "Mann") 0f else -5f }).words("", "Bergen"))
    }
    
    @Test
    fun `where the user never writes a noun, words stay and the model is not asked`() {
        val words = listOf("schon", "nicht", "gerade", "heute", "hier", "immer", "noch", "wieder")
        assertEquals(listOf("Kinder"), engineAfter("ich bin" to words).learnedWords("ich bin", "Kinder"))
        assertNull(engineAfter("ich bin" to words.drop(1)).learnedWords("ich bin", "Kinder"))
        assertNull(engineAfter("ich bin" to words + "Lehrer").learnedWords("ich bin", "Kinder"))
    }
    
    @Test
    fun `an incognito field uses nothing the user has written`() {
        val engine = engineAfter("arbeite mit" to listOf("Kollegen", "Freunden", "Kindern", "Büchern", "Bergen"))
        val question = engine.questionFor("Ich arbeite mit", useLearned = false)
        assertNull(engine.learnedAnswer(question))
        assertEquals(listOf("Berg"), question.withNouns(engine.nounForms.map { if (it == "Mann") 0f else -5f }).words("", "Berg"))
    }
    
    /** Czech words after a text for which the model prefers the given form of the probe word. */
    private fun czech(vararg preferred: Pair<String, Float>): CasusEngine.Answer {
        val engine = checkNotNull(CasusEngine.create(CzechRules.caseProbe(), CZECH))
        val scores = mapOf(*preferred)
        return engine.questionFor("Vidím").withNouns(engine.nounForms.map { scores[it] ?: -9f })
    }
    
    @Test
    fun `with many cases the right form comes first and the others stay`() {
        val answer = czech("knihu" to 0f, "kniha" to -5f, "muže" to 0f)
        assertEquals(listOf("ženu", "žena", "ženy"), answer.words("že", "žena", "ženy"))
        assertEquals(mapOf("ženu" to "žena"), answer.apply(listOf(Suggestion("žena", 9.0)), "že").second)
    }
    
    @Test
    fun `with many cases a small lead changes nothing`() {
        assertEquals(listOf("žena", "ženy"), czech("knihu" to 0f, "kniha" to -1f, "knihy" to -1f, "muže" to 0f, "muž" to -1f).words("že", "žena", "ženy"))
    }
    
    @Test
    fun `with many cases predictions stay and adjectives are not asked about`() {
        val answer = czech("knihu" to 0f)
        assertEquals(listOf("žena"), answer.words("", "žena"))
        assertFalse(answer.needsAdjectives("nová"))
    }
    
    @Test
    fun `the dual is a number of its own`() {
        val engine = checkNotNull(CasusEngine.create(SlovenianRules.caseProbe(), SLOVENIAN))
        // "knjigama" is only a dual: neither the singular "hišo" nor the plural "hišami" may profit from its score.
        val answer = engine.questionFor("med").withNouns(engine.nounForms.map { if (it == "knjigama" || it == "prijateljema") 0f else -9f })
        assertEquals(listOf("hišama", "hiša", "hišo", "hišami"), answer.words("hi", "hiša", "hišo", "hišami"))
    }
    
    companion object {
        
        val SLOVENIAN: DictionaryStore = InMemoryDictionaryStore().apply {
            importForms(listOf("../dictionaries/sl/forms.tsv", "dictionaries/sl/forms.tsv").map(::File).first { it.isFile }.reader())
        }
        
        val CZECH: DictionaryStore = InMemoryDictionaryStore().apply {
            importForms(listOf("../dictionaries/cs/forms.tsv", "dictionaries/cs/forms.tsv").map(::File).first { it.isFile }.reader())
        }
        
        /** Another file can be tried with the environment variable. */
        val STORE: DictionaryStore = InMemoryDictionaryStore().apply {
            val file = System.getenv("ADAPTKEY_FORMS_DE")?.let(::File)
                ?: listOf("../dictionaries/de/forms.tsv", "dictionaries/de/forms.tsv").map(::File).first { it.isFile }
            importForms(file.reader())
        }
    }
}
