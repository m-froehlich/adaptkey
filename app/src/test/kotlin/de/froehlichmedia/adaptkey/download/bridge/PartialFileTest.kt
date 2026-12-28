// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.download.bridge

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException

/** Adapted from the test in Fetchling's demo app. */
class PartialFileTest {
    
    @TempDir
    lateinit var folder: File
    
    private val file by lazy { File(folder, "partial") }
    
    @BeforeEach
    fun create() = file.writeText("abc")
    
    private fun append(text: String, offset: Long) = PartialFile(file).append(ByteArrayInputStream(text.toByteArray()), offset) {}
    
    @Test
    fun `resumes at the end`() {
        assertEquals(2L, append("de", 3))
        assertEquals("abcde", file.readText())
    }
    
    @Test
    fun `starts again at zero`() {
        assertEquals(2L, append("xy", 0))
        assertEquals("xy", file.readText())
    }
    
    @Test
    fun `refuses any other offset`() {
        assertThrows(IOException::class.java) { append("de", 2) }
        assertThrows(IOException::class.java) { append("de", 4) }
        assertEquals("abc", file.readText())
    }
    
    @Test
    fun `writes nothing after stopping`() {
        val partial = PartialFile(file)
        partial.stop()
        assertThrows(IOException::class.java) { partial.append(ByteArrayInputStream(byteArrayOf(1)), 3) {} }
        assertEquals("abc", file.readText())
    }
    
    @Test
    fun `calculates the checksum`() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", PartialFile(file).sha256())
    }
}
