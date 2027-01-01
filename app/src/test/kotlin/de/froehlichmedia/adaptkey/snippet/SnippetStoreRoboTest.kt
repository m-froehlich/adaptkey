// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.snippet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SnippetStoreRoboTest {
    
    private val context get() = RuntimeEnvironment.getApplication()
    
    @Test
    fun `a snippet is found by exactly its shortcut in any casing`() {
        assertNull(SnippetStore.find(context, "adr"))
        SnippetStore.put(context, "Adr", "Main Street 1\nSpringfield", 5L)
        
        assertEquals(Snippet("Adr", "Main Street 1\nSpringfield", 5L, 5L), SnippetStore.find(context, "ADR"))
        assertNull(SnippetStore.find(context, "ad"))
        assertNull(SnippetStore.find(context, "adre"))
    }
    
    @Test
    fun `the same shortcut replaces the text and keeps the creation time`() {
        SnippetStore.put(context, "adr", "old", 5L)
        SnippetStore.put(context, "ADR", "new", 9L)
        
        assertEquals(listOf(Snippet("ADR", "new", 5L, 9L)), SnippetStore.all(context))
    }
    
    @Test
    fun `a renamed snippet leaves nothing behind and may take the place of another one`() {
        SnippetStore.put(context, "adr", "home", 5L)
        SnippetStore.put(context, "work", "office", 6L)
        SnippetStore.put(context, "work", "home", 9L, replacedShortcut = "adr")
        
        assertEquals(listOf(Snippet("work", "home", 5L, 9L)), SnippetStore.all(context))
    }
    
    @Test
    fun `a removed snippet is gone`() {
        SnippetStore.put(context, "adr", "home", 5L)
        SnippetStore.remove(context, "ADR")
        
        assertNull(SnippetStore.find(context, "adr"))
    }
    
    @Test
    fun `invalid input is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { SnippetStore.put(context, "2fa", "x", 1L) }
        assertThrows(IllegalArgumentException::class.java) { SnippetStore.put(context, "adr", " ", 1L) }
    }
    
    @Test
    fun `an import wins for the same shortcut, keeps the others and skips invalid entries`() {
        SnippetStore.put(context, "adr", "old", 1L)
        SnippetStore.put(context, "sig", "signature", 2L)
        SnippetStore.restoreAll(context, listOf(Snippet("ADR", "new", 3L, 4L), Snippet("2fa", "x", 3L, 4L)))
        
        assertEquals(setOf(Snippet("ADR", "new", 3L, 4L), Snippet("sig", "signature", 2L, 2L)), SnippetStore.all(context).toSet())
    }
}
