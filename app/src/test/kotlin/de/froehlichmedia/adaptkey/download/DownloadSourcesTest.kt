// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.download

import de.froehlichmedia.adaptkey.dictionary.LanguagePackCatalog
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

/** D-680: the registry of all internet addresses, and the proof that there are no others. */
class DownloadSourcesTest {
    
    private val downloads = DownloadSources.PACKS.values + DownloadSources.MODEL
    
    @Test
    fun `every address in the source code is in the registry`() {
        val main = listOf("src/main", "app/src/main").map { File(it) }.first { it.isDirectory }
        val sources = File(main, "kotlin").walk().filter { it.extension == "kt" }.toList()
        val resources = File(main, "res").walk().filter { it.extension == "xml" } + File(main, "AndroidManifest.xml")
        val found = sources.filter { file -> stringLiterals(file.readText()).any { ADDRESS.containsMatchIn(it) } } +
            resources.filter { ADDRESS.containsMatchIn(it.readText()) }
        assertEquals(listOf("DownloadSources.kt"), found.map { it.name })
    }
    
    @Test
    fun `the scan sees literals but no comments`() {
        val code = """
            // "https://comment.example"
            /* "https://comment.example" */
            val quote = '"'
            val protocol = "https://"
            val address = "https://host.example/a" // "https://comment.example"
        """.trimIndent()
        assertEquals(listOf("\"https://host.example/a\""), stringLiterals(code).filter { ADDRESS.containsMatchIn(it) })
    }
    
    @Test
    fun `every download is a plain address with a checksum`() {
        downloads.forEach {
            assertTrue(it.url.matches(Regex("https://[a-z.]+/[A-Za-z0-9._/-]+")), it.url)
            assertTrue(it.sha256!!.matches(Regex("[0-9a-f]{64}")), it.url)
            // A branch name would mean changing contents.
            assertTrue(it.url.contains(Regex("/[0-9a-f]{40}/")), it.url)
        }
        assertEquals(downloads.size, downloads.map { it.url }.toSet().size)
    }
    
    @Test
    fun `registry and catalog list the same languages`() {
        assertEquals(LanguagePackCatalog.ENTRIES.map { it.language }.toSet(), DownloadSources.PACKS.keys)
    }
    
    @Test
    fun `only a known checksum can fail`() {
        val download = DownloadSources.Download("https://host.example/a", "aa")
        assertTrue(download.matches("aa"))
        assertFalse(download.matches("bb"))
        assertTrue(download.copy(sha256 = null).matches("bb"))
    }
    
    @Test
    fun `copying returns the checksum of the contents`() {
        val output = ByteArrayOutputStream()
        val sha256 = ByteArrayInputStream("abc".toByteArray()).copyWithSha256(output)
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", sha256)
        assertEquals("abc", output.toString())
    }
    
    private fun stringLiterals(code: String): List<String> =
        TOKEN.findAll(code).map { it.value }.filter { it.startsWith("\"") }.toList()
    
    private companion object {
        val ADDRESS = Regex("https://[A-Za-z0-9]")
        
        /** Strings, characters and comments, whichever comes first. */
        val TOKEN = Regex("\"\"\"[\\s\\S]*?\"\"\"|\"(?:\\\\.|[^\"\\\\\\n])*+\"|'(?:\\\\.|[^'\\\\\\n])*+'|//[^\\n]*|/\\*[\\s\\S]*?\\*/")
    }
}
