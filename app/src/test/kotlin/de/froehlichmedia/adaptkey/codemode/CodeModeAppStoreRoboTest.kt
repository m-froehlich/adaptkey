// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.codemode

import de.froehlichmedia.adaptkey.backup.BackupExporter
import de.froehlichmedia.adaptkey.backup.BackupJsonCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/** D-729: the list of the apps that start in code mode, and that it stays on the device. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CodeModeAppStoreRoboTest {
    
    private val context = RuntimeEnvironment.getApplication()
    private val file: File = CodeModeAppStore.file(context)
    
    private fun store() = CodeModeAppStore(file) { it.run() }
    
    @Test
    fun `apps are remembered and forgotten across a restart`() {
        store().add("com.example.one")
        store().add("com.example.two")
        assertEquals(2, store().size)
        assertTrue(store().contains("com.example.one"))
        assertFalse(store().contains("com.example"))
        assertFalse(store().contains(null))
        store().remove("com.example.one")
        assertFalse(store().contains("com.example.one"))
        assertTrue(store().contains("com.example.two"))
    }
    
    @Test
    fun `the file holds package names only and goes with the last one`() {
        val store = store()
        store.add("com.example.one")
        store.add("com.example.one")
        assertEquals("com.example.one", file.readText())
        store.clear()
        assertEquals(0, store.size)
        assertFalse(file.exists())
    }
    
    @Test
    fun `the file is read once`() {
        val store = store()
        file.writeText("com.example.one")
        assertFalse(store.contains("com.example.one"))
    }
    
    @Test
    fun `the running app has one store`() {
        assertSame(CodeModeAppStore.of(context), CodeModeAppStore.of(context))
        assertNotSame(store(), CodeModeAppStore.of(context))
    }
    
    @Test
    fun `no backup contains the apps`() {
        store().add("com.example.one")
        assertEquals("outside of what Android backs up", context.noBackupFilesDir, file.parentFile)
        val preferences = File(context.dataDir, "shared_prefs").listFiles().orEmpty()
        assertTrue(preferences.none { "com.example.one" in it.readText() })
        assertFalse("com.example.one" in BackupJsonCodec.encode(BackupExporter.export(context)))
    }
}
