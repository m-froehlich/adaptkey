// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * D-688: a catalogue entry that promises another data level than its pack contains would offer an update that can never be
 * installed, or never offer it at all.
 */
class PackDataLevelPinTest {
    
    @Test
    fun `every catalog entry states the version and data level of its hosted pack`() {
        val folder = listOf("../language-packs", "language-packs").map(::File).firstOrNull { it.isDirectory }
        assumeTrue(folder != null, "repo tree without language-packs/ - pin not runnable")
        LanguagePackCatalog.ENTRIES.forEach { entry ->
            val header = LanguagePackInstaller.readHeader(File(folder, "adaptkey-lang-${entry.language.code}.zip"), entry.language)
            assertEquals(LanguagePackInstaller.Header(entry.version, entry.dataLevel), header, entry.language.code)
        }
    }
}
