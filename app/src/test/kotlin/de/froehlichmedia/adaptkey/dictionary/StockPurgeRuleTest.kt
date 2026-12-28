// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech.ADJECTIVE
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech.NOUN
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech.OTHER
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech.PROPER_NOUN
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech.VERB
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** D-691: which learned words go after a dictionary update, with and without the thorough setting. */
class StockPurgeRuleTest {
    
    private fun check(normal: Boolean, thorough: Boolean, word: String, tags: Set<PartOfSpeech>, edited: Boolean, stock: String, stockTags: Set<PartOfSpeech>) {
        assertEquals(normal, StockPurgeRule.goes(word, tags, edited, stock, stockTags, false), "$word beside $stock")
        assertEquals(thorough, StockPurgeRule.goes(word, tags, edited, stock, stockTags, true), "$word beside $stock, thorough")
    }
    
    @Test
    fun `the same spelling stays only as an edited entry with other categories`() {
        check(true, true, "annehme", emptySet(), false, "annehme", setOf(VERB))
        check(true, true, "annehme", setOf(VERB), true, "annehme", setOf(VERB))
        check(false, true, "annehme", setOf(NOUN), true, "annehme", setOf(VERB))
    }
    
    @Test
    fun `another first letter goes, also when edited if stock offers both cases anyway`() {
        check(true, true, "weg", setOf(NOUN, ADJECTIVE), true, "Weg", setOf(NOUN, OTHER))
        check(true, true, "Vielleicht", setOf(NOUN), false, "vielleicht", setOf(OTHER))
        check(true, true, "mail", setOf(NOUN), false, "Mail", setOf(NOUN))
    }
    
    @Test
    fun `a deliberate first letter with an effect needs the thorough setting`() {
        check(false, true, "Vielleicht", setOf(NOUN), true, "vielleicht", setOf(OTHER))
    }
    
    @Test
    fun `other capitals such as those of an acronym always stay`() {
        check(false, false, "MSCI", setOf(NOUN), false, "msci", setOf(OTHER))
        check(false, false, "TK", setOf(NOUN), false, "Tk", setOf(NOUN))
        check(false, false, "IT", setOf(NOUN), true, "it", setOf(OTHER))
        check(false, false, "RyZen", setOf(NOUN), true, "Ryzen", setOf(NOUN, PROPER_NOUN))
    }
    
    @Test
    fun `a name beside an ordinary stock word always stays`() {
        check(false, false, "Fröhlich", setOf(ADJECTIVE, PROPER_NOUN), false, "fröhlich", setOf(ADJECTIVE))
        check(false, false, "Fröhlich", setOf(PROPER_NOUN), true, "fröhlich", setOf(ADJECTIVE))
    }
}
