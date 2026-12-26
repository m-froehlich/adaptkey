// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AutocorrectBrakeTest {
    
    private fun keeps(vararg scores: Pair<String, Float>): Boolean {
        val all = AutocorrectBrake.spellings("haltes", listOf("halten")).associateWith { -30f } + scores
        return AutocorrectBrake.keeps("haltes", "halten", all, 4f)
    }
    
    @Test
    fun `both words are scored with a small and a capital letter`() {
        assertEquals(listOf("haltes", "Haltes", "halten", "Halten"), AutocorrectBrake.spellings("haltes", listOf("halten")))
        assertEquals(listOf("Haltes", "haltes", "halten", "Halten"), AutocorrectBrake.spellings("Haltes", listOf("halten")))
    }
    
    @Test
    fun `only a clearly better correction replaces the typed word`() {
        assertFalse(keeps("haltes" to -20f, "halten" to -16f))
        assertTrue(keeps("haltes" to -20f, "halten" to -16.1f))
        assertTrue(keeps("haltes" to -10f, "halten" to -16f))
    }
    
    @Test
    fun `every word counts in its better spelling`() {
        assertTrue(keeps("Haltes" to -12f, "halten" to -10f))
        assertFalse(keeps("haltes" to -20f, "Halten" to -10f))
    }
    
    @Test
    fun `among equally close corrections another one needs a clear lead`() {
        val corrections = listOf("nahm", "nach")
        val scores = AutocorrectBrake.spellings("nahc", corrections).associateWith { -30f }
        assertEquals("nahm", AutocorrectBrake.choose(corrections, scores))
        assertEquals("nahm", AutocorrectBrake.choose(corrections, scores + mapOf("nahm" to -10f, "Nach" to -6.1f)))
        assertEquals("nach", AutocorrectBrake.choose(corrections, scores + mapOf("nahm" to -10f, "Nach" to -6f)))
    }
    
    @Test
    fun `with a smaller lead fewer typed words stay`() {
        val all = mapOf("haltes" to -20f, "Haltes" to -30f, "halten" to -17f, "Halten" to -30f)
        assertTrue(AutocorrectBrake.keeps("haltes", "halten", all, 4f))
        assertFalse(AutocorrectBrake.keeps("haltes", "halten", all, 2f))
    }
}
