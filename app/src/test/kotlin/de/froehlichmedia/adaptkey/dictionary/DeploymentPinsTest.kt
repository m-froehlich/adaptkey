// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import de.froehlichmedia.adaptkey.download.copyWithSha256
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipFile

/**
 * D-588: the deployment invariant pins (`dictionary-quality-next-level.md`, M8) - the D-578 and
 * D-579 deployment lessons turned into tests, so a forgotten bump fails the suite in the same
 * commit instead of silently never reaching an existing install:
 *
 * - **Catalog == repo source**: every [LanguagePackCatalog.Entry.version] must equal the first
 *   line of its language's `dictionaries/<code>/version.txt` (D-579's regression: the catalog sat
 *   on 52 while the packs 53/54 shipped - the "update available" hint lied in both directions).
 * - **Archive == catalog == repo source**: every hosted archive `language-packs/adaptkey-lang-<code>.zip`
 *   (the target of the catalog's own download address - the hosted archive IS this repo file served raw)
 *   must carry the same version inside its `version.txt` (D-580's regression: the hosted archive
 *   sat on 52 while device imports expected 54). The zip is rebuilt and committed in the same
 *   commit as the version.txt bump (Guide §6), so all three planes can only move together.
 * - **Bundled reseed discipline**: [DictionaryLoader.BUNDLED_DICTIONARY_VERSION] must equal the
 *   en stamp `dictionaries/en/version.txt` (D-578's regression: the bundled-EN data rounds shipped
 *   as pure asset changes until D-578's bump; the source-side stamp - created D-575 - had never
 *   moved, sitting at 1 while the counter read 5, exactly the drift this pin's first run caught
 *   and the round healed). Every EN-asset change now forces both files in the same commit.
 *
 * The test tree may run without the repo's data folders (the [PackQualityLedgerTest] precedent):
 * every pin skips via [assumeTrue] when its file is absent - CI builds from a bare checkout stay
 * green, while any tree that HAS the dictionaries (this repo's own `:app:testDebugUnitTest`) is
 * pinned hard.
 */
class DeploymentPinsTest {
    
    /** Same candidate resolution as [PackQualityLedgerTest] - the repo tree may be absent. */
    private fun find(vararg candidates: String): File? =
        candidates.map { File(it) }.firstOrNull { it.exists() }
    
    /**
     * A version.txt's payload per the D-308/D-3177 convention: first line = the version, an
     * optional second line = the declared language code (the D-309 rename dropped the filename
     * suffix; `dictionaries/de/version.txt` still rides without the second line).
     */
    private fun stampOf(text: String, source: String): Pair<Int, String?> {
        val lines = text.lines().filter { it.isNotBlank() }
        assertTrue(lines.isNotEmpty(), "$source is empty (the two-line convention: version + optional code)")
        val version = lines[0].trim().toIntOrNull()
        assertTrue(version != null, "$source first line is not a version number: ${lines[0]}")
        return version!! to lines.getOrNull(1)?.trim()
    }
    
    @Test
    fun `D-588 every catalog entry's version equals its repo version dot txt`() {
        LanguagePackCatalog.ENTRIES.forEach { entry ->
            val code = entry.language.code
            val file = find("../dictionaries/$code/version.txt", "dictionaries/$code/version.txt")
            assumeTrue(file != null, "repo tree without dictionaries/ - catalog pin not runnable")
            val (version, declaredCode) = stampOf(file!!.readText(Charsets.UTF_8), file.path)
            assertEquals(
                version,
                entry.version,
                "${entry.language}: catalog version ${entry.version} != $code/version.txt $version " +
                    "(the D-579 lesson) - bump version.txt and the catalog entry in the same commit"
            )
            if (declaredCode != null) {
                assertEquals(code, declaredCode, "${file.path} declares the wrong language code")
            }
        }
    }
    
    @Test
    fun `D-588 every hosted pack archive carries its catalog version inside`() {
        LanguagePackCatalog.ENTRIES.forEach { entry ->
            val archive = entry.download.url.substringAfterLast('/')
            val file = find("../language-packs/$archive", "language-packs/$archive")
            assumeTrue(file != null, "repo tree without language-packs/ - archive pin not runnable")
            ZipFile(file).use { zip ->
                val stamp = zip.getEntry("version.txt")
                assertTrue(stamp != null, "$archive has no version.txt entry (the flat-archive convention)")
                val (version, _) = stampOf(
                    zip.getInputStream(stamp).bufferedReader(Charsets.UTF_8).readText(),
                    "$archive!version.txt"
                )
                assertEquals(
                    version,
                    entry.version,
                    "$archive holds version $version but the catalog offers ${entry.version} " +
                        "(the D-580 lesson: the hosted archive was stale while the device imported) - " +
                        "rebuild the zip from dictionaries/ and commit it in the same bump"
                )
            }
        }
    }
    
    @Test
    fun `D-680 every hosted pack archive has its pinned checksum`() {
        LanguagePackCatalog.ENTRIES.forEach { entry ->
            val archive = entry.download.url.substringAfterLast('/')
            val file = find("../language-packs/$archive", "language-packs/$archive")
            assumeTrue(file != null, "repo tree without language-packs/ - checksum pin not runnable")
            assertEquals(
                entry.download.sha256,
                file!!.inputStream().use { it.copyWithSha256(OutputStream.nullOutputStream()) },
                "$archive has changed - run dictionaries/pack_checksum.py --update"
            )
        }
    }
    
    @Test
    fun `D-588 the bundled dictionary version equals the en version stamp`() {
        val file = find("../dictionaries/en/version.txt", "dictionaries/en/version.txt")
        assumeTrue(file != null, "repo tree without dictionaries/ - bundled pin not runnable")
        val (version, declaredCode) = stampOf(file!!.readText(Charsets.UTF_8), file.path)
        assertEquals(
            version,
            DictionaryLoader.BUNDLED_DICTIONARY_VERSION,
            "dictionaries/en/version.txt reads $version but BUNDLED_DICTIONARY_VERSION is " +
                "${DictionaryLoader.BUNDLED_DICTIONARY_VERSION} (the D-578 lesson: the source-side " +
                "stamp sat at 1 while the bundled counter read 5) - every EN-asset change forces the " +
                "stamp AND the reseed counter in the same commit (M8 pin)"
        )
        assertEquals(
            "en",
            declaredCode,
            "${file.path} must declare its language on the second line (the pack two-line convention)"
        )
    }
}
