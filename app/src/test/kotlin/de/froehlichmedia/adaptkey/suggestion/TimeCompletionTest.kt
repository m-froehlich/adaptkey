// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** Unit tests for the D-657 time completion recognition. */
class TimeCompletionTest {
    
    private fun texts(result: TimeCompletion.Result?): List<String> = result?.chips?.map { it.text } ?: emptyList()
    
    @Test
    fun `a four digit run offers the typed form with suffix and bare`() {
        val result = TimeCompletion.completionFor("um 0825", "Uhr")!!
        assertEquals(listOf("08:25 Uhr", "08:25"), texts(result))
        assertEquals(4, result.replaceLength)
        assertEquals(listOf(false, true), result.chips.map { it.bare })
    }
    
    @Test
    fun `another four digit run keeps its own hour`() {
        assertEquals(listOf("16:03 Uhr", "16:03"), texts(TimeCompletion.completionFor("1603", "Uhr")))
    }
    
    @Test
    fun `a three digit run offers the full padding matrix`() {
        val result = TimeCompletion.completionFor("825", "Uhr")!!
        assertEquals(listOf("8:25 Uhr", "08:25 Uhr", "8:25", "08:25"), texts(result))
        assertEquals(3, result.replaceLength)
        assertEquals(listOf(false, false, true, true), result.chips.map { it.bare })
    }
    
    @Test
    fun `a three digit run starting with zero offers both near-identical paddings`() {
        assertEquals(
            listOf("0:25 Uhr", "00:25 Uhr", "0:25", "00:25"),
            texts(TimeCompletion.completionFor("025", "Uhr"))
        )
    }
    
    @Test
    fun `without a suffix word only bare chips are offered`() {
        val result = TimeCompletion.completionFor("0825", null)!!
        assertEquals(listOf("08:25"), texts(result))
        assertEquals(2, TimeCompletion.completionFor("825", null)!!.chips.size)
    }
    
    @Test
    fun `an out of range hour offers nothing`() {
        assertNull(TimeCompletion.completionFor("3516", "Uhr"))
        assertNull(TimeCompletion.completionFor("2400", "Uhr"))
    }
    
    @Test
    fun `an out of range minute offers nothing`() {
        assertNull(TimeCompletion.completionFor("0875", "Uhr"))
    }
    
    @Test
    fun `range boundaries hold`() {
        assertEquals(listOf("00:00 Uhr", "00:00"), texts(TimeCompletion.completionFor("0000", "Uhr")))
        assertEquals(listOf("23:59 Uhr", "23:59"), texts(TimeCompletion.completionFor("2359", "Uhr")))
    }
    
    @Test
    fun `a two digit hour dot form offers the typed colon form`() {
        val result = TimeCompletion.completionFor("08.25", "Uhr")!!
        assertEquals(listOf("08:25 Uhr", "08:25"), texts(result))
        assertEquals(5, result.replaceLength)
    }
    
    @Test
    fun `a one digit hour dot form offers the full matrix`() {
        val result = TimeCompletion.completionFor("8.25", "Uhr")!!
        assertEquals(listOf("8:25 Uhr", "08:25 Uhr", "8:25", "08:25"), texts(result))
        assertEquals(4, result.replaceLength)
    }
    
    @Test
    fun `an out of range dot minute offers nothing`() {
        assertNull(TimeCompletion.completionFor("08.75", "Uhr"))
    }
    
    @Test
    fun `a run preceded by a digit never leaks its tail`() {
        assertNull(TimeCompletion.completionFor("10825", "Uhr"))
        assertNull(TimeCompletion.completionFor("50825", "Uhr"))
    }
    
    @Test
    fun `a run preceded by a dot never offers itself`() {
        assertNull(TimeCompletion.completionFor("1.0825", "Uhr"))
        assertNull(TimeCompletion.completionFor("1.08.25", "Uhr"))
    }
    
    @Test
    fun `a run preceded by a comma never offers itself`() {
        assertNull(TimeCompletion.completionFor("12,5021", "Uhr"))
    }
    
    @Test
    fun `a run glued onto a word never offers itself`() {
        assertNull(TimeCompletion.completionFor("abc825", "Uhr"))
    }
    
    @Test
    fun `a trailing delimiter kills the trigger`() {
        assertNull(TimeCompletion.completionFor("0825 ", "Uhr"))
        assertNull(TimeCompletion.completionFor("08:25 ", "Uhr"))
    }
    
    @Test
    fun `too few or too many digits offer nothing`() {
        assertNull(TimeCompletion.completionFor("25", "Uhr"))
        assertNull(TimeCompletion.completionFor("08253", "Uhr"))
    }
    
    @Test
    fun `a double dot neighbour never offers itself`() {
        assertNull(TimeCompletion.completionFor("08.2.55", "Uhr"))
    }
    
    @Test
    fun `a run at the very start of the text still matches`() {
        assertEquals(listOf("08:25 Uhr", "08:25"), texts(TimeCompletion.completionFor("0825", "Uhr")))
    }
}
