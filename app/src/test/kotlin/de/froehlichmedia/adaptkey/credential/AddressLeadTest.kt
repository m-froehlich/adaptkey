// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.credential

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Unit tests for the D-700 memory of what was typed in front of an `@`. */
class AddressLeadTest {
    
    private val lead = AddressLead<Int>()
    
    @Test
    fun `what was typed comes back with everything learned`() {
        lead.add("", "max", ".", "Max.", listOf(1))
        assertTrue(lead.accepts("Max."))
        lead.add("Max.", "von", "-", "Max. Von-", listOf(2, 3))
        assertEquals(AddressLead.Typed("max.von-mustermann", listOf(1, 2, 3)), lead.typedUpTo("mustermann", "Mustermann", "Max. Von-Mustermann"))
    }
    
    @Test
    fun `a digit alone belongs to it too`() {
        lead.add("", "max", ".", "Max.", emptyList())
        lead.add(null, "", "2", "Max. 2", emptyList())
        assertEquals("max.2", lead.typedUpTo("", "", "Max. 2")?.text)
    }
    
    @Test
    fun `the first word of a field needs no memory`() {
        assertEquals("max", lead.typedUpTo("max", "Max", "Max")?.text)
    }
    
    @Test
    fun `any other text in front is left alone`() {
        assertFalse(lead.accepts("Hallo "))
        assertNull(lead.typedUpTo("max", "max", "Hallo max"))
        lead.add("Hallo ", "max", ".", "Hallo max.", emptyList())
        assertNull(lead.typedUpTo("m", "m", "Hallo max.m"))
    }
    
    @Test
    fun `a typed space or a text changed from outside ends it`() {
        lead.add("", "max", ".", "Max.", emptyList())
        assertNull(lead.typedUpTo("m", "M", "Moritz. M"))
        lead.add(null, "", " ", "Max. ", emptyList())
        assertNull(lead.typedUpTo("m", "M", "Max. M"))
    }
    
    @Test
    fun `a new start forgets the old one`() {
        lead.add("", "max", ".", "Max.", listOf(1))
        lead.add("", "eva", ".", "Eva.", listOf(2))
        assertEquals(AddressLead.Typed("eva.m", listOf(2)), lead.typedUpTo("m", "M", "Eva. M"))
    }
}
