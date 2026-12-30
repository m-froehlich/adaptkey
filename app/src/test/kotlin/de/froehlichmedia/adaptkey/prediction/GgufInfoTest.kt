// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** D-714: name and quantisation from the header of a model file. */
class GgufInfoTest {
    
    private val out = ByteArrayOutputStream()
    
    private fun int(value: Int) = out.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array())
    
    private fun long(value: Long) = out.write(ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(value).array())
    
    private fun text(value: String) {
        val bytes = value.toByteArray()
        long(bytes.size.toLong())
        out.write(bytes)
    }
    
    private fun header(entries: Long, version: Int = 3) {
        out.write("GGUF".toByteArray())
        int(version)
        long(310)
        long(entries)
    }
    
    private fun name(value: String) {
        text("general.name")
        int(8)
        text(value)
    }
    
    private fun fileType(value: Int) {
        text("general.file_type")
        int(4)
        int(value)
    }
    
    private fun read(): GgufInfo? = GgufInfo.read(out.toByteArray().inputStream())
    
    @Test
    fun `name and quantisation are found around the vocabulary`() {
        header(5)
        name("Qwen3 0.6B Base")
        text("tokenizer.ggml.tokens")
        int(9)
        int(8)
        long(3)
        listOf("a", "", "ccc").forEach { text(it) }
        text("tokenizer.ggml.token_type")
        int(9)
        int(5)
        long(2)
        int(1)
        int(1)
        text("tokenizer.ggml.add_bos_token")
        int(7)
        out.write(0)
        fileType(15)
        assertEquals(GgufInfo("Qwen3 0.6B Base", "Q4_K_M"), read())
        assertEquals("Qwen3 0.6B Base Q4_K_M", read()!!.label)
    }
    
    @Test
    fun `missing and unknown entries are left out`() {
        header(1)
        fileType(999)
        assertEquals(GgufInfo(null, null), read())
        assertNull(read()!!.label)
        assertEquals("Q8_0", GgufInfo(null, "Q8_0").label)
        assertEquals("Model q8_0", GgufInfo("Model q8_0", "Q8_0").label)
    }
    
    @Test
    fun `a truncated file keeps what was readable`() {
        header(3)
        name("Model")
        text("broken")
        int(8)
        long(-1)
        assertEquals(GgufInfo("Model", null), read())
        out.reset()
        header(3)
        name("Model")
        text("cut off")
        int(8)
        long(50)
        assertEquals(GgufInfo("Model", null), read())
    }
    
    @Test
    fun `other files are no models`(@TempDir dir: File) {
        header(1, version = 1)
        assertNull(read())
        assertNull(GgufInfo.read(File(dir, "x").apply { writeText("placeholder") }))
        assertNull(GgufInfo.read(File(dir, "empty").apply { writeText("") }))
        assertNull(GgufInfo.read(File(dir, "missing")))
    }
}
