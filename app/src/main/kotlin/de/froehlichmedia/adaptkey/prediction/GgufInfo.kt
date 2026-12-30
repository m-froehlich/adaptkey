// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * What a model file in the GGUF format says about itself (D-714), so that the settings name the model that is really installed.
 *
 * @property name the model's name ("Qwen3 0.6B Base"), or null if the file has none
 * @property quantisation how its weights are stored ("Q4_K_M"), or null if unknown
 */
data class GgufInfo(val name: String?, val quantisation: String?) {
    
    /** Name and quantisation as one text, without repeating a quantisation that is part of the name; null if both are missing. */
    val label: String?
        get() = listOfNotNull(name, quantisation?.takeUnless { name.orEmpty().contains(it, ignoreCase = true) }).joinToString(" ").ifEmpty { null }
    
    companion object {
        
        private const val KEY_NAME = "general.name"
        private const val KEY_FILE_TYPE = "general.file_type"
        private const val TYPE_UINT32 = 4
        private const val TYPE_STRING = 8
        private const val TYPE_ARRAY = 9
        private const val MAX_TEXT_BYTES = 200L
        private const val MAX_KEY_BYTES = 65_535L
        private const val MAX_ENTRIES = 10_000L
        
        /** The first version with 64-bit lengths. */
        private const val MIN_VERSION = 2
        
        /** Bytes per value of the types with a fixed size. */
        private val VALUE_SIZES = mapOf(0 to 1L, 1 to 1L, 2 to 2L, 3 to 2L, 4 to 4L, 5 to 4L, 6 to 4L, 7 to 1L, 10 to 8L, 11 to 8L, 12 to 8L)
        
        /** `llama_ftype` in llama.h. */
        private val FILE_TYPES = mapOf(
            0 to "F32", 1 to "F16", 2 to "Q4_0", 3 to "Q4_1", 7 to "Q8_0", 8 to "Q5_0", 9 to "Q5_1", 10 to "Q2_K", 11 to "Q3_K_S", 12 to "Q3_K_M",
            13 to "Q3_K_L", 14 to "Q4_K_S", 15 to "Q4_K_M", 16 to "Q5_K_S", 17 to "Q5_K_M", 18 to "Q6_K", 19 to "IQ2_XXS", 20 to "IQ2_XS",
            21 to "Q2_K_S", 22 to "IQ3_XS", 23 to "IQ3_XXS", 24 to "IQ1_S", 25 to "IQ4_NL", 26 to "IQ3_S", 27 to "IQ3_M", 28 to "IQ2_S",
            29 to "IQ2_M", 30 to "IQ4_XS", 31 to "IQ1_M", 32 to "BF16", 36 to "TQ1_0", 37 to "TQ2_0"
        )
        
        private fun DataInputStream.skipFully(count: Long) {
            if (count < 0) {
                throw IOException("negative length")
            }
            var left = count
            while (left > 0) {
                val skipped = skip(left)
                if (skipped > 0) {
                    left -= skipped
                } else {
                    // At the end of the file this throws an EOFException.
                    readByte()
                    left--
                }
            }
        }
        
        private fun DataInputStream.littleInt(): Int = Integer.reverseBytes(readInt())
        
        private fun DataInputStream.littleLong(): Long = java.lang.Long.reverseBytes(readLong())
        
        private fun DataInputStream.text(maxBytes: Long): String {
            val length = littleLong()
            if (length !in 0..maxBytes) {
                throw IOException("text of $length bytes")
            }
            return String(ByteArray(length.toInt()).also { readFully(it) }, Charsets.UTF_8)
        }
        
        private fun DataInputStream.skipValue(type: Int) {
            when (type) {
                TYPE_STRING -> skipFully(littleLong())
                TYPE_ARRAY -> {
                    val elementType = littleInt()
                    val count = littleLong()
                    val size = VALUE_SIZES[elementType]
                    when {
                        size != null -> skipFully(Math.multiplyExact(size, count))
                        elementType == TYPE_STRING -> for (i in 0 until count) skipFully(littleLong())
                        else -> throw IOException("array of type $elementType")
                    }
                }
                else -> skipFully(VALUE_SIZES[type] ?: throw IOException("type $type"))
            }
        }
        
        /**
         * Reads the entries at the start of the file, about 6 MB as they include the vocabulary; not for the main thread.
         *
         * @param file the model file
         *
         * @return what the file says about itself, as far as it is readable; null if it is no GGUF file
         */
        fun read(file: File): GgufInfo? = try {
            file.inputStream().use { read(it) }
        } catch (_: IOException) {
            null
        }
        
        /**
         * @param input the start of a model file; stays open
         *
         * @return see [read]
         *
         * @throws IOException if reading fails before the first entry
         */
        internal fun read(input: InputStream): GgufInfo? {
            val data = DataInputStream(BufferedInputStream(input, 1 shl 16))
            val magic = ByteArray(Tier3ModelFiles.GGUF_MAGIC.length)
            data.readFully(magic)
            if (!Tier3ModelFiles.isGguf(magic) || data.littleInt() < MIN_VERSION) {
                return null
            }
            data.littleLong() // the number of tensors
            val entries = data.littleLong().coerceAtMost(MAX_ENTRIES)
            var name: String? = null
            var fileType: Int? = null
            try {
                for (i in 0 until entries) {
                    val key = data.text(MAX_KEY_BYTES)
                    val type = data.littleInt()
                    when {
                        key == KEY_NAME && type == TYPE_STRING -> name = data.text(MAX_TEXT_BYTES).trim().ifEmpty { null }
                        key == KEY_FILE_TYPE && type == TYPE_UINT32 -> fileType = data.littleInt()
                        else -> data.skipValue(type)
                    }
                    if (name != null && fileType != null) {
                        break
                    }
                }
            } catch (_: IOException) {
                // A damaged file: what has been read so far still holds.
            } catch (_: ArithmeticException) {
                // Likewise.
            }
            return GgufInfo(name, FILE_TYPES[fileType])
        }
    }
}
