// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import de.froehlichmedia.adaptkey.language.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * D-703: the emoji terms of a language pack are installed, replaced and removed with it, and its data level says whether they are
 * there.
 */
class EmojiPackTest {
    
    @TempDir
    lateinit var folder: File
    
    private fun pack(level: Int, vararg files: String): File {
        val archive = File(folder, "pack.zip")
        ZipOutputStream(archive.outputStream()).use { zip ->
            for (name in listOf("dict.tsv", "version.txt") + files) {
                zip.putNextEntry(ZipEntry(name))
                zip.write((if (name == "version.txt") "80\nde\n$level\n" else "content of $name").toByteArray())
                zip.closeEntry()
            }
        }
        return archive
    }
    
    private fun level(archive: File) = LanguagePackInstaller.readHeader(archive, Language.GERMAN).dataLevel
    
    @Test
    fun `the data level counts only what the archive contains`() {
        assertEquals(LanguagePackDataLevel.EMOJI, level(pack(3, "forms.tsv", "emoji.tsv")))
        assertEquals(LanguagePackDataLevel.WORD_FORMS, level(pack(3, "forms.tsv")))
        assertEquals(LanguagePackDataLevel.BASIC, level(pack(3, "emoji.tsv")))
        assertEquals(LanguagePackDataLevel.WORD_FORMS, level(pack(2, "forms.tsv", "emoji.tsv")))
        assertEquals(LanguagePackDataLevel.EMOJI, level(pack(4, "forms.tsv", "emoji.tsv")))
    }
    
    @Test
    fun `the terms come and go with the pack`() {
        val packs = File(folder, "packs")
        val terms = File(packs, "de/emoji.tsv")
        LanguagePackInstaller.install(pack(3, "forms.tsv", "emoji.tsv"), packs, Language.GERMAN)
        assertEquals("content of emoji.tsv", terms.readText())
        
        LanguagePackInstaller.install(pack(2, "forms.tsv"), packs, Language.GERMAN)
        assertFalse(terms.exists())
        
        LanguagePackInstaller.install(pack(3, "forms.tsv", "emoji.tsv"), packs, Language.GERMAN)
        LanguagePackInstaller.clear(packs, Language.GERMAN)
        assertFalse(File(packs, "de").exists())
    }
}
