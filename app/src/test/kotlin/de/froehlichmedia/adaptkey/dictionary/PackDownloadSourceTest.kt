// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import de.froehlichmedia.adaptkey.download.DownloadValidators
import de.froehlichmedia.adaptkey.language.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** The remembered download source of an installed pack - what makes an update a conditional request. */
class PackDownloadSourceTest {
    
    private val url = "https://raw.githubusercontent.com/example/packs/main/fr.zip"
    private val validators = DownloadValidators("\"abc\"", "Tue, 01 Dec 2026 10:00:00 GMT", 1234)
    
    private fun zipOf(dir: File, vararg entries: Pair<String, String>): File {
        val archive = File(dir, "pack.zip")
        ZipOutputStream(archive.outputStream()).use { zip ->
            for ((name, content) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return archive
    }
    
    @Test
    fun `validators round-trip for the same URL only`(@TempDir dir: File) {
        PackDownloadSource.write(dir, url, validators)
        assertEquals(validators, PackDownloadSource.read(dir, url))
        assertNull(PackDownloadSource.read(dir, "https://raw.githubusercontent.com/example/packs/v2/fr.zip"))
    }
    
    @Test
    fun `a date-only or ETag-only source is kept, one without either is not stored`(@TempDir dir: File) {
        PackDownloadSource.write(dir, url, DownloadValidators(null, "Tue, 01 Dec 2026 10:00:00 GMT", -1))
        assertEquals(DownloadValidators(null, "Tue, 01 Dec 2026 10:00:00 GMT", -1), PackDownloadSource.read(dir, url))
        PackDownloadSource.write(dir, url, DownloadValidators("\"x\"", null, 5))
        assertEquals(DownloadValidators("\"x\"", null, 5), PackDownloadSource.read(dir, url))
        PackDownloadSource.write(dir, url, DownloadValidators(null, null, 1234))
        assertNull(PackDownloadSource.read(dir, url))
        assertFalse(File(dir, PackDownloadSource.FILE_NAME).exists())
    }
    
    @Test
    fun `a missing or unreadable file means no validators`(@TempDir dir: File) {
        assertNull(PackDownloadSource.read(dir, url))
        File(dir, PackDownloadSource.FILE_NAME).writeText("url=\\u12")
        assertNull(PackDownloadSource.read(dir, url))
    }
    
    @Test
    fun `any install, including a manual import, forgets the remembered source`(@TempDir dir: File) {
        val packDir = File(dir, "packs").apply { mkdirs() }
        val archive = zipOf(dir, "dict.tsv" to "bonjour\t100\n")
        LanguagePackInstaller.install(archive, packDir, Language.FRENCH)
        val languageDir = File(packDir, Language.FRENCH.code)
        PackDownloadSource.write(languageDir, url, validators)
        assertEquals(validators, PackDownloadSource.read(languageDir, url))
        
        LanguagePackInstaller.install(archive, packDir, Language.FRENCH)
        
        assertNull(PackDownloadSource.read(languageDir, url))
    }
    
    @Test
    fun `removing the pack removes the remembered source and the folder`(@TempDir dir: File) {
        val packDir = File(dir, "packs").apply { mkdirs() }
        LanguagePackInstaller.install(zipOf(dir, "dict.tsv" to "bonjour\t100\n"), packDir, Language.FRENCH)
        val languageDir = File(packDir, Language.FRENCH.code)
        PackDownloadSource.write(languageDir, url, validators)
        
        LanguagePackInstaller.clear(packDir, Language.FRENCH)
        
        assertFalse(File(languageDir, PackDownloadSource.FILE_NAME).exists())
        assertFalse(languageDir.exists())
    }
}
