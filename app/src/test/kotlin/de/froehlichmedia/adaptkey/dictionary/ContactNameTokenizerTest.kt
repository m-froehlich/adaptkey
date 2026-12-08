// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ContactNameTokenizerTest {

    private fun tokens(vararg fields: String?) = ContactNameTokenizer.tokenize(fields.asList())

    @Test
    fun `multi-part names split into their words`() {
        assertEquals(listOf("Anna", "Maria", "Schmidt"), tokens("Anna Maria Schmidt"))
    }

    @Test
    fun `hyphens split, apostrophes stay inside the token`() {
        assertEquals(listOf("Anna", "Lena", "Müller", "Lüdenscheidt"), tokens("Anna-Lena Müller-Lüdenscheidt"))
        assertEquals(listOf("Sinéad", "O'Connor", "D'Angelo"), tokens("Sinéad O’Connor", "'D'Angelo'"))
    }

    @Test
    fun `diacritics are kept and normalised to composed form`() {
        assertEquals(listOf("Zoë", "Øystein", "Đorđe"), tokens("Zoë", "Øystein", "Đorđe"))
    }

    @Test
    fun `numbers, emails, urls, emoji and initials are ignored`() {
        assertEquals(
            listOf("Max", "Mama", "Paul"),
            tokens("Max 2", "Bob123", "anna@example.com", "Mama 🎉❤️", "+49 170 1234567", "www.example.com", "J. R. Paul")
        )
    }

    @Test
    fun `casing - mixed case kept, lowercase and shouting names title-cased, particles dropped`() {
        assertEquals(listOf("McAllister", "Sabine", "Ludwig", "Beethoven", "IBM"), tokens("McAllister", "SABINE", "Ludwig van beethoven", "IBM"))
    }

    @Test
    fun `particles and titles are dropped whatever their case`() {
        assertEquals(
            listOf("Leonardo", "Vinci", "Ana", "Armas", "John", "Smith", "Jane", "Doe", "Pierre", "Lefèvre"),
            tokens("Leonardo Da Vinci", "Ana De Armas", "St.John Smith", "Dr. Jane Doe Jr", "Pierre le Lefèvre")
        )
    }

    @Test
    fun `short tokens follow one rule regardless of case`() {
        assertEquals(listOf("Tom", "Eva", "Max", "Wei"), tokens("tom", "eva max", "Li Wei", "Al"))
    }

    @Test
    fun `a whole given or family field is kept even when short or a particle`() {
        val fields = sequenceOf(
            ContactNameField("Li", isNamePart = true),
            ContactNameField("do", isNamePart = true),
            ContactNameField("TOM", isNamePart = true),
            ContactNameField("de la Cruz", isNamePart = true),
            ContactNameField("Ed", isNamePart = false)
        )
        assertEquals(listOf("Li", "Do", "Tom", "Cruz"), ContactNameTokenizer.tokenizeFields(fields))
    }

    @Test
    fun `duplicates are removed case-insensitively, first occurrence wins`() {
        assertEquals(listOf("Sabine", "Meyer"), tokens("Sabine", null, "", "SABINE Meyer", "sabine meyer"))
    }

    @Test
    fun `limit caps the distinct token count`() {
        assertEquals(listOf("Anna", "Ben"), ContactNameTokenizer.tokenize(listOf("Anna Ben Carl"), limit = 2))
    }

    @Test
    fun `index finds exact names, prefixes and correction candidates`() {
        val index = ContactNameIndex.of(listOf("Sabine", "Sabrina", "McAllister", "Tom"))
        assertEquals("McAllister", index.surfaceOf("mcallister"))
        assertNull(index.surfaceOf("sab"))
        assertEquals(listOf("Sabine", "Sabrina"), index.byPrefix("sab", 10))
        assertEquals(listOf("Sabine"), index.byPrefix("sabi", 10))
        assertTrue(index.byPrefix("x", 10).isEmpty())
        assertEquals(listOf("Sabine"), index.correctionCandidates(setOf('s'), 5, 6))
        assertTrue(ContactNameIndex.EMPTY.byPrefix("", 10).isEmpty())
    }
}
