// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.proofread

import de.froehlichmedia.adaptkey.capitalisation.Abbreviations
import de.froehlichmedia.adaptkey.prediction.llama.FormScores
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** D-673: the way from the model's scores to the findings, with a made-up model. */
class ProofreadCheckerTest {
    
    private val language = checkNotNull(ProofreadLanguage.parse("opening\tText.\ntitle\tFrau\nset\tdas dass\nset\tseit seid\nset\tden dem"))
    private val alternatives = ProofreadAlternatives(ProofreadMeasurementTest.STORE, language)
    private var question = ""
    
    /** [lead] gets the sentence with an alternative in it. */
    private fun checker(text: String, lead: (String) -> Float) = ProofreadChecker(text, language, Abbreviations.GERMAN, alternatives) { before, sentence, variants ->
        question = "$before|$sentence"
        FormScores.Scored(variants.map { lead(sentence.replaceRange(it.start, it.start + it.length, it.word)) })
    }
    
    private fun findings(checker: ProofreadChecker): List<String> = checker.sentences.flatMap { sentence ->
        (checker.check(sentence) as ProofreadResult.Checked).findings.map { "${it.word.text}@${it.word.start}>${it.correction}" }
    }
    
    @Test
    fun `a clearly better sentence is found at its place`() {
        val checker = checker("Gut.\nIch hoffe das er kommt. Ja.") { if (it == "Ich hoffe dass er kommt.") 9f else -1f }
        assertEquals(listOf("das@15>dass"), findings(checker))
    }
    
    @Test
    fun `a slightly better one is not shown`() {
        assertEquals(emptyList<String>(), findings(checker("Ich hoffe das er kommt.") { if ("dass" in it) 3.9f else -1f }))
        // The dictionary does not know the word: it may be a name or slang.
        assertEquals(emptyList<String>(), findings(checker("Der Termn passt.") { if ("Termin" in it) 5.9f else -1f }))
        assertEquals(listOf("Termn@4>Termin"), findings(checker("Der Termn passt.") { if (it == "Der Termin passt.") 6f else -1f }))
        assertEquals(emptyList<String>(), findings(checker("Ich hoffe das er kommt.") { Float.NEGATIVE_INFINITY }))
    }
    
    @Test
    fun `a frequent slip needs less evidence and wins against its neighbour`() {
        val slips = checkNotNull(ProofreadLanguage.parse("opening\tText.\nslip\tdas dass\nset\tden dem"))
        val checker = ProofreadChecker("Ich weiß, das den Leuten.", slips, Abbreviations.GERMAN, ProofreadAlternatives(ProofreadMeasurementTest.STORE, slips)) { _, sentence, variants ->
            FormScores.Scored(variants.map { if (it.word == "dass") 3.4f else if (it.word == "dem" && "das " in sentence) 4.4f else -9f })
        }
        assertEquals(listOf("das@10>dass"), findings(checker))
    }
    
    @Test
    fun `an error beside another one is found in the corrected sentence`() {
        val asked = ArrayList<String>()
        val checker = ProofreadChecker("Ich hoffe das den Leute.", language, Abbreviations.GERMAN, alternatives) { _, sentence, variants ->
            asked.add(sentence)
            FormScores.Scored(variants.map {
                val written = sentence.substring(it.start, it.start + it.length)
                if (it.word == "dass") 9f else if (it.word == "dem" && written == "den") 5f else -9f
            })
        }
        assertEquals(listOf("das@10>dass", "den@14>dem"), findings(checker))
        assertEquals(listOf("Ich hoffe das den Leute.", "Ich hoffe dass den Leute."), asked)
    }
    
    @Test
    fun `the verb after a pronoun needs less evidence`() {
        val pronouns = checkNotNull(ProofreadLanguage.parse("opening\tText.\npronoun\tich j er\nelision\tj"))
        fun found(text: String) = findings(ProofreadChecker(text, pronouns, Abbreviations.GERMAN, alternatives) { _, _, variants ->
            FormScores.Scored(variants.map { if (it.word == "mache") 3f else -9f })
        })
        assertEquals(listOf("macht@15>mache"), found("Es stimmt, ich macht das."))
        assertEquals(listOf("macht@7>mache"), found("Oui, J'macht das."))
        assertEquals(emptyList<String>(), found("Es macht das."))
        assertEquals(emptyList<String>(), found("Wo ist-er macht das."))
        assertEquals(emptyList<String>(), found("Es stimmt, ich, macht das."))
    }
    
    @Test
    fun `a space inside a word is one finding`() {
        assertEquals(listOf("Zwischensta nd@4>Zwischenstand"), findings(checker("Der Zwischensta nd hier.") { if (it == "Der Zwischenstand hier.") 12f else if ("Zwischenstand" in it) -1f else 7f }))
    }
    
    @Test
    fun `the model reads the opening and one line`() {
        findings(checker("Hallo  Frau Berger,\nich hoffe,\tdas 😀 passt.") { 0f })
        assertEquals("\nText.|Hallo  Frau Berger, ich hoffe, das    passt.", question)
        findings(checker("Gut.\n\nIch hoffe das.") { 0f })
        assertEquals("\nText. Gut.|Ich hoffe das.", question)
    }
    
    @Test
    fun `of two neighbours only the clearer one is shown`() {
        val checker = checker("Ich sehe den das er.") { if (it == "Ich sehe dem das er.") 6f else if (it == "Ich sehe den dass er.") 9f else 0f }
        assertEquals(listOf("das@13>dass"), findings(checker))
    }
    
    @Test
    fun `the trace names what was close and what had no alternative`() {
        val lines = ArrayList<String>()
        val checker = ProofreadChecker("Ich hoffe das Xqzwvk Termn kommt.", language, Abbreviations.GERMAN, alternatives, lines::add) { _, _, variants ->
            FormScores.Scored(variants.map { if (it.word == "dass") 9f else if (it.word == "Termin") 5f else -9f })
        }
        checker.check(checker.sentences.single())
        val line = lines.single()
        assertTrue("+das>dass CONFUSED 9.0/4.0" in line && "-Termn>Termin TYPO 5.0/6.0" in line && line.endsWith("nothing for: Xqzwvk"), line)
        assertFalse("hoffe" in line)
    }
    
    @Test
    fun `a returning unknown name is not checked`() {
        val text = "Gestern kam Termn. Heute kommt Termn auch."
        assertEquals(emptyList<String>(), findings(checker(text) { 9f }).filter { it.startsWith("Termn") })
    }
    
    @Test
    fun `a missing answer skips the sentence or ends the run`() {
        val answers = mapOf(
            FormScores.Late to ProofreadResult.Skipped, FormScores.Failed to ProofreadResult.Skipped,
            FormScores.Cancelled to ProofreadResult.Stopped, FormScores.Unavailable to ProofreadResult.Stopped
        )
        for ((answer, expected) in answers) {
            val checker = ProofreadChecker("Ich hoffe das er kommt.", language, Abbreviations.GERMAN, alternatives) { _, _, _ -> answer }
            assertEquals(expected, checker.check(checker.sentences.single()))
        }
    }
    
    @Test
    fun `the text before is cut at a word`() {
        val checker = checker("Wort. ".repeat(200) + "Ich hoffe das.") { 0f }
        checker.check(checker.sentences.last())
        val before = question.substringBefore('|')
        assertTrue(before.length in 240..500 && before.startsWith("\nText. Wort. ") && before.endsWith("Wort."), before)
    }
}
