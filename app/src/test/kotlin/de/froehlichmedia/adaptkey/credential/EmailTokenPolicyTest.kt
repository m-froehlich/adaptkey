// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.credential

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Unit tests for the D-700 recognition of an address in ordinary text. */
class EmailTokenPolicyTest {
    
    @Test
    fun `behind the @ of an address the address so far is found`() {
        assertEquals("max@", EmailTokenPolicy.addressBefore("max@"))
        assertEquals("max.m+x@web.de", EmailTokenPolicy.addressBefore("Schreib an max.m+x@web.de"))
        assertEquals("max@web.de.", EmailTokenPolicy.addressBefore("max@web.de."))
        assertEquals("max@web", EmailTokenPolicy.addressBefore("(max@web"))
        assertEquals("jörg@müller-söhne.de", EmailTokenPolicy.addressBefore("jörg@müller-söhne.de"))
    }
    
    @Test
    fun `anything else is no address`() {
        for (text in listOf("", "max", "@peter", "Hallo @peter", "max @web", "max@web.de,", "(max@web.de)", "max@web.de ", "a@b@c", "@a@b", "-@web", "a@b_c")) {
            assertNull(EmailTokenPolicy.addressBefore(text), text)
        }
    }
    
    @Test
    fun `an @ starts an address only directly behind a word`() {
        assertTrue(EmailTokenPolicy.startsAddress("Hallo max"))
        assertTrue(EmailTokenPolicy.startsAddress("max_1"))
        for (text in listOf("", "Hallo ", "max.m@web", "@peter", "(", "5€", "--")) {
            assertFalse(EmailTokenPolicy.startsAddress(text), text)
        }
    }
}
