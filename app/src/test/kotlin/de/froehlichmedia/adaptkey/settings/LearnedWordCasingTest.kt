// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech.ADJECTIVE
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech.NOUN
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech.OTHER
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech.PROPER_NOUN
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech.VERB
import de.froehlichmedia.adaptkey.language.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** D-692: the first letter's case follows the categories in the Learned Words editor. */
class LearnedWordCasingTest {
    
    private fun german(word: String, vararg categories: PartOfSpeech) = LearnedWordCasing.adapt(word, categories.toSet(), Language.GERMAN)
    
    private fun english(word: String, vararg categories: PartOfSpeech) = LearnedWordCasing.adapt(word, categories.toSet(), Language.ENGLISH)
    
    @Test
    fun `without a noun reading the word is written small`() {
        assertEquals("holzwerken", german("Holzwerken", VERB))
        assertEquals("krass", german("Krass", ADJECTIVE, OTHER))
        assertEquals("über", german("Über", OTHER))
        assertEquals("webhook", english("Webhook", OTHER))
    }
    
    @Test
    fun `only a noun or a name is capitalised, OTHER does not count`() {
        assertEquals("Wallbox", german("wallbox", NOUN))
        assertEquals("Wallbox", german("wallbox", NOUN, OTHER))
        assertEquals("Riester", german("riester", PROPER_NOUN))
    }
    
    @Test
    fun `with both readings, and with no category, the word stays`() {
        assertEquals("weg", german("weg", NOUN, VERB))
        assertEquals("Weg", german("Weg", NOUN, VERB))
        assertEquals("Weg", german("Weg"))
    }
    
    @Test
    fun `outside German a noun changes nothing, but a name does`() {
        assertEquals("house", english("house", NOUN))
        assertEquals("House", english("House", NOUN))
        assertEquals("London", english("london", PROPER_NOUN))
    }
    
    @Test
    fun `a spelling of its own stays`() {
        assertEquals("TK", german("TK", OTHER))
        assertEquals("iPhone", german("iPhone", NOUN))
    }
    
    @Test
    fun `the button switches the first letter only`() {
        assertEquals("weg", LearnedWordCasing.toggle("Weg", Language.GERMAN))
        assertEquals("Weg", LearnedWordCasing.toggle("weg", Language.GERMAN))
        assertEquals("IPhone", LearnedWordCasing.toggle("iPhone", Language.GERMAN))
        assertEquals("4you", LearnedWordCasing.toggle("4you", Language.GERMAN))
        assertEquals("", LearnedWordCasing.toggle("", Language.GERMAN))
    }
    
    @Test
    fun `a change that would lose the entry is not made`() {
        assertEquals("ilk", LearnedWordCasing.toggle("ilk", Language.TURKISH))
        assertEquals("Ankara", LearnedWordCasing.toggle("ankara", Language.TURKISH))
    }
}
