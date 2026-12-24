// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** D-691: a learned word is recognised as a stock word whatever its categories and capitalisation. */
class StockRelationTest {
    
    private val noun = setOf(PartOfSpeech.NOUN)
    private val verb = setOf(PartOfSpeech.VERB)
    
    @Test
    fun `the same spelling and categories are the same entry`() {
        assertEquals(StockRelation.SAME, StockRelation.of("Hund", noun, "Hund", noun))
        assertEquals(StockRelation.SAME, StockRelation.of("Hund", emptySet(), "Hund", emptySet()))
    }
    
    @Test
    fun `other or missing categories are told apart from the same entry`() {
        assertEquals(StockRelation.OTHER_CATEGORIES, StockRelation.of("annehme", noun, "annehme", verb))
        assertEquals(StockRelation.OTHER_CATEGORIES, StockRelation.of("annehme", emptySet(), "annehme", verb))
    }
    
    @Test
    fun `another capitalisation counts as in stock, whatever the categories`() {
        assertEquals(StockRelation.OTHER_SPELLING, StockRelation.of("weg", noun, "Weg", noun))
        assertEquals(StockRelation.OTHER_SPELLING, StockRelation.of("weg", verb, "Weg", noun))
    }
    
    @Test
    fun `a word without a stock entry is not in stock`() {
        assertEquals(StockRelation.NOT_IN_STOCK, StockRelation.of("Flauschbeere", noun, null, emptySet()))
    }
}
