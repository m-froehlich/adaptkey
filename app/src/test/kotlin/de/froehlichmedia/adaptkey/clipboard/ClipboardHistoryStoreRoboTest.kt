// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.clipboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ClipboardHistoryStoreRoboTest {
    
    private val context = RuntimeEnvironment.getApplication()
    private val file: File = ClipboardHistoryStore.file(context)
    private var now = 1_000L
    
    private fun store() = ClipboardHistoryStore(file, { it.run() }, { now })
    
    private fun store(retention: ClipboardRetention?) = store().apply { configure(retention) }
    
    private fun texts(store: ClipboardHistoryStore) = store.entries.map { it.text }
    
    @Before
    fun setUp() {
        file.delete()
    }
    
    @Test
    fun `the file is outside of what Android backs up`() {
        assertEquals(context.noBackupFilesDir, file.parentFile)
    }
    
    @Test
    fun `nothing is remembered while the history is off`() {
        for (store in listOf(store(), store(null))) {
            store.capture("A")
            assertTrue(store.entries.isEmpty())
            assertFalse(file.exists())
        }
    }
    
    @Test
    fun `texts and pins survive a restart`() {
        val first = store(ClipboardRetention.DAY)
        first.capture("A \"quoted\"\nümläut 😀")
        now++
        first.capture("B")
        assertTrue(first.pin("A \"quoted\"\nümläut 😀"))
        assertEquals(first.entries, store(ClipboardRetention.DAY).entries)
        assertEquals(2, first.entries.size)
    }
    
    @Test
    fun `old texts are gone after a restart and pinned ones are not`() {
        val first = store(ClipboardRetention.DAY)
        first.capture("A")
        first.capture("B")
        first.pin("A")
        now += ClipboardRetention.DAY.durationMs!!
        assertEquals(listOf("A"), texts(store(ClipboardRetention.DAY)))
        assertEquals("the file no longer contains it either", listOf("A"), texts(store(ClipboardRetention.WEEK)))
    }
    
    @Test
    fun `switching off forgets everything, also at the first start after it`() {
        val first = store(ClipboardRetention.WEEK)
        first.capture("A")
        first.pin("A")
        first.configure(null)
        assertTrue(first.entries.isEmpty())
        assertFalse(file.exists())
        store(ClipboardRetention.WEEK).capture("B")
        assertTrue(file.exists())
        store(null)
        assertFalse(file.exists())
        assertTrue(store(ClipboardRetention.WEEK).entries.isEmpty())
    }
    
    @Test
    fun `a session never touches the disk`() {
        val store = store(ClipboardRetention.DAY)
        store.capture("A")
        store.configure(ClipboardRetention.SESSION)
        assertFalse(file.exists())
        store.capture("B")
        assertFalse(file.exists())
        assertEquals(setOf("A", "B"), texts(store).toSet())
        store.configure(ClipboardRetention.DAY)
        assertEquals(store.entries, store(ClipboardRetention.DAY).entries)
    }
    
    @Test
    fun `a shorter time takes effect at once`() {
        val store = store(ClipboardRetention.WEEK)
        store.capture("A")
        now += ClipboardRetention.DAY.durationMs!!
        store.configure(ClipboardRetention.DAY)
        assertTrue(store.entries.isEmpty())
        assertFalse("an empty history leaves no file", file.exists())
    }
    
    @Test
    fun `an unreadable file counts as empty`() {
        file.writeText("[{\"text\":\"A\"")
        val store = store(ClipboardRetention.DAY)
        assertTrue(store.entries.isEmpty())
        store.capture("B")
        assertEquals(listOf("B"), texts(store(ClipboardRetention.DAY)))
    }
    
    @Test
    fun `the age is given in the largest full unit and in the language of the app`() {
        val minute = 60_000L
        val english = ClipAge(Locale.ENGLISH)
        assertEquals("now", english.text(0, minute - 1))
        assertTrue(english.text(0, 59 * minute).startsWith("59 min"))
        assertTrue(english.text(0, 60 * minute).startsWith("1 h"))
        assertTrue(english.text(0, 24 * 60 * minute).startsWith("1 day"))
        assertTrue(ClipAge(Locale.GERMAN).text(0, 5 * minute), ClipAge(Locale.GERMAN).text(0, 5 * minute).startsWith("vor 5 Min"))
    }
}
