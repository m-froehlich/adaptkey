// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.proofread

import de.froehlichmedia.adaptkey.proofread.ProofreadAlternatives.Source
import de.froehlichmedia.adaptkey.suggestion.Umlaut
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/** D-673: the alternatives of German words, taken from the repository's dictionary and the shipped language file. */
class ProofreadAlternativesTest {
    
    private val language = checkNotNull(ProofreadLanguage.parse(File("src/main/assets/proofread/de.tsv").readText()))
    private val alternatives = ProofreadAlternatives(ProofreadMeasurementTest.STORE, language, Umlaut)
    
    private fun of(word: String, isFirst: Boolean = false) = alternatives.of(word, isFirst)
    
    @Test
    fun `confused words`() {
        assertEquals(Source.SLIP, of("das")["dass"])
        assertEquals(Source.CONFUSED, of("dass")["das"])
        assertEquals(Source.SLIP, of("Seit", isFirst = true)["Seid"])
        assertEquals(Source.CONFUSED, of("mich")["mir"])
        assertFalse("wir" in of("mich"))
    }
    
    @Test
    fun `other forms of the same word`() {
        assertEquals(Source.FORM, of("mein")["meinem"])
        assertEquals(Source.FORM, of("Kinder")["Kindern"])
        assertEquals(Source.FORM, of("kommen")["kommt"])
        assertEquals(Source.FORM, of("verkaufen")["verkauft"])
        assertEquals(Source.FORM, of("neuen")["neues"])
        assertEquals(Source.FORM, of("Ältere", isFirst = true)["Älteren"])
    }
    
    @Test
    fun `nothing that would be just as right`() {
        // Another tense or mood, another degree, a second spelling of the same form, an old form.
        assertFalse("ging" in of("geht"))
        assertFalse("wäre" in of("war"))
        assertFalse("größere" in of("große"))
        assertFalse("Theaterstückes" in of("Theaterstücks"))
        assertFalse("Hause" in of("Haus"))
        assertFalse("Kinder" in of("Kinder"))
    }
    
    @Test
    fun `small and capital letters`() {
        assertEquals(Source.CASING, of("essen")["Essen"])
        assertEquals(Source.CASING, of("flur")["Flur"])
        assertFalse("Der" in of("der"))
        assertFalse("essen" in of("Essen", isFirst = true))
    }
    
    @Test
    fun `only unknown words have neighbours`() {
        assertEquals(Source.TYPO, of("Termn")["Termin"])
        assertEquals(Source.TYPO, of("nohc")["noch"])
        assertEquals(Source.TYPO, of("Abendschulle")["Abendschule"])
        assertFalse(of("Tisch").containsValue(Source.TYPO))
        assertTrue(alternatives.isUnknown("Antwrot"))
        assertFalse(alternatives.isUnknown("Antwort"))
    }
    
    @Test
    fun `letters without their marks`() {
        assertEquals(Source.UNMARKED, of("moglichst")["möglichst"])
        assertEquals(Source.SLIP, of("Aussentasche")["Außentasche"])
        // These exist without the marks, too.
        assertEquals(Source.MARK, of("futtern")["füttern"])
        assertEquals(Source.MARK, of("Schon", isFirst = true)["Schön"])
        assertFalse(of("Messer").containsValue(Source.MARK))
    }
    
    @Test
    fun `after a pronoun all persons of the verb are asked for`() {
        assertEquals(Source.AGREEMENT, alternatives.of("macht", false, isAfterPronoun = true)["mache"])
        assertEquals(Source.FORM, of("macht")["mache"])
        assertFalse(alternatives.of("Kinder", false, isAfterPronoun = true).containsValue(Source.AGREEMENT))
        assertFalse("ging" in alternatives.of("gehe", false, isAfterPronoun = true))
    }
    
    @Test
    fun `other marks than the right ones`() {
        assertEquals(Source.UNMARKED, of("paßt")["passt"])
        assertEquals(Source.UNMARKED, of("daß")["dass"])
    }
    
    @Test
    fun `a name does not make the small word known`() {
        assertTrue(alternatives.isUnknown("wills"))
        assertEquals(Source.TYPO, of("wills")["willst"])
        assertFalse(alternatives.isUnknown("Wills"))
        assertEquals(Source.CASING, of("berlin")["Berlin"])
        assertFalse("Mark" in of("mir"))
    }
    
    @Test
    fun `short words have very common neighbours only`() {
        assertEquals(Source.TYPO, of("ed")["es"])
        assertTrue(of("ed").size <= 12 && of("ed").keys.none { it.length < 2 })
    }
    
    @Test
    fun `a missing space`() {
        assertEquals(Source.SPACE, of("dieserStelle")["dieser Stelle"])
        assertEquals(Source.SPACE, of("ungefährbeiner")["ungefähr einer"])
        assertEquals(Source.SPACE, of("immernoch")["immer noch"])
        // A compound, whether the dictionary knows it or not.
        assertFalse(of("Vereinsheim").containsValue(Source.SPACE))
        assertFalse(of("Gartenparty").containsValue(Source.SPACE))
    }
    
    @Test
    fun `a space inside a word`() {
        assertEquals("Zwischenstand", alternatives.joined("Zwischensta", "nd"))
        assertEquals("habe", alternatives.joined("ha", "be"))
        assertEquals("zusammen", alternatives.joined("zu", "sammen"))
        assertNull(alternatives.joined("sehr", "gut"))
        assertNull(alternatives.joined("Tisch", "Bein"))
    }
    
    @Test
    fun `an English verb keeps its tense`() {
        val english = checkNotNull(ProofreadLanguage.parse(File("src/main/assets/proofread/en.tsv").readText()))
        val words = ProofreadAlternatives(ProofreadMeasurementTest.read(File("src/main/assets/en")), english)
        assertFalse("said" in words.of("says", false))
        assertTrue("say" in words.of("says", false))
        assertEquals(Source.SLIP, words.of("isnt", false)["isn't"])
        assertEquals(Source.CONFUSED, words.of("I", false)["me"])
    }
    
    @Test
    fun `what a language file can say`() {
        val parsed = checkNotNull(ProofreadLanguage.parse(
            "opening\tHi.\nslip\therşey her_şey\nlimit\tFORM 6\nending\ter é ez\nforms\tnear\nlocale\ttr\ncapital\tLei\nspace\tчс"
        ))
        assertEquals(setOf("her şey"), parsed.oftenMeant("herşey"))
        assertEquals(6f, parsed.limitOf(Source.FORM))
        assertNull(parsed.limitOf(Source.TYPO))
        assertEquals(listOf("mangé", "mangez"), parsed.soundingAlike("manger"))
        assertEquals(emptyList<String>(), parsed.soundingAlike("maison"))
        assertTrue(parsed.hasNearFormsOnly)
        assertEquals("İyi", parsed.capital("iyi"))
        assertEquals("ısı", parsed.allSmall("ISI"))
        assertEquals(setOf("Lei"), parsed.capitals)
        assertEquals("чс", parsed.besideSpace)
    }
    
    @Test
    fun `a wrong or missing first letter`() {
        assertEquals(Source.TYPO, of("Xohnung")["Wohnung"])
        assertEquals(Source.TYPO, of("ohnung")["Wohnung"])
    }
    
    @Test
    fun `every language file can be read`() {
        val files = File("src/main/assets/proofread").listFiles().orEmpty()
        // The others wait until the model or the dictionary is good enough, see `proofread-panel.md`.
        val locked = File("src/test/resources/proofread/locked").listFiles().orEmpty()
        assertEquals(27, files.size)
        assertEquals(setOf("az", "et", "sr", "sw", "uz"), locked.map { it.nameWithoutExtension }.toSet())
        for (file in files.toList() + locked) {
            val parsed = ProofreadLanguage.parse(file.readText())
            assertNotNull(parsed, file.name)
            assertTrue(file.readLines().none { it.isNotEmpty() && !it.startsWith("#") && it.count { c -> c == '\t' } != 1 }, file.name)
        }
    }
    
    @Test
    fun `a language file needs an opening`() {
        assertNull(ProofreadLanguage.parse("# nothing\nset\tdas dass"))
        val parsed = ProofreadLanguage.parse("opening\tHello there.\r\ntitle\tMr Mrs\r\nset\tits it's\r\nset\tits his\r\n")
        assertNotNull(parsed)
        assertEquals("Hello there.", parsed?.opening)
        assertEquals(setOf("mr", "mrs"), parsed?.titles)
        assertEquals(setOf("it's", "his"), parsed?.confusedWith("its"))
        assertEquals(emptySet<String>(), parsed?.confusedWith("hers"))
    }
}
