// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.language

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import java.io.File

/**
 * D-608: the device-reported A-03 routing repro (Google Notes list item, German active, the editor
 * exposing only the current line), pinned against the real bundled `language_profiles.tsv` profiles
 * with the shipped classifier configuration (the D-608 minWords=3 default, profiles filtered to the
 * installed packs {German, English} - the default de+en device).
 *
 * Before this round the full-asset classifier (25 languages, most never installed) let uninstalled
 * languages decide and block: "Test rin" won ENGLISH at 0.04 confidence and routed to the English
 * store (autocorrected rin->run), "Raum rin" won ROMANIAN at 0.02 (never installed, never typed by
 * this user) and suppressed autocorrect outright, "gerade Test rin" won DUTCH the same way. All three
 * now stay German - the correction ("ein") stands, and a genuinely English context still routes.
 *
 * The classifier is language-pure, so this harness wires the installed-language filter exactly the
 * way [de.froehlichmedia.adaptkey.AdaptKeyService.rebuildLanguageClassifiers] does; skipped when the
 * profile asset is not reachable from the test's working directory.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class InstalledLanguageRoutingTest {

    private lateinit var installedClassifier: LanguageClassifier

    @BeforeAll
    fun load() {
        val file = listOf(
            File("src/main/assets/language_profiles.tsv"),
            File("app/src/main/assets/language_profiles.tsv")
        ).firstOrNull { it.exists() }
        assumeTrue(file != null, "language_profiles.tsv not reachable from ${File(".").absolutePath}")
        val profiles = LanguageProfileParser.parse(file!!.readText(Charsets.UTF_8))
        // The default de+en device's installed set - what rebuildLanguageClassifiers() receives from
        // providers.keys on such an install (English bundled, German the base language pack).
        val installed = setOf(Language.GERMAN, Language.ENGLISH)
        installedClassifier = LanguageClassifier(profiles.filterKeys { it in installed })
    }

    private fun lastWords(context: String) = LanguageClassifier.lastWords(context, 5)

    @Test
    fun `the device repro stays German - no uninstalled language decides or blocks`() {
        // Two-word contexts (previous word + the token under correction) sit below the D-608
        // minWords=3 guard outright: the guard fires before any language comparison runs.
        assertFalse(installedClassifier.isForeign("Test rin"), "'Test rin' routed foreign - the rin->run repro regressed")
        assertEquals(Language.UNKNOWN, installedClassifier.classify("Test rin").language)
        assertFalse(installedClassifier.isForeign("Raum rin"), "'Raum rin' routed foreign - the suppressed-correction repro regressed")
        assertEquals(Language.UNKNOWN, installedClassifier.classify("Raum rin").language)
        // Three-word German list-item contexts: formerly ROMANIAN/DUTCH wins on the full-asset
        // classifier suppressed these outright; on the installed-only field they stay German.
        assertFalse(installedClassifier.isForeign("gerade Test rin"))
        assertFalse(installedClassifier.isForeign("kleiner Raum rin"))
        assertFalse(installedClassifier.isForeign("ich gehe jetzt gleich rin"))
    }

    @Test
    fun `a genuinely English context still routes to English`() {
        val result = installedClassifier.classify(lastWords("hey are you coming rin"))
        assertEquals(Language.ENGLISH, result.language)
        assertTrue(installedClassifier.isForeign("hey are you coming rin"))
    }

    @Test
    fun `the installed-only field can never elect an uninstalled language`() {
        // The structural guarantee this round exists for: with the profile map filtered to installed
        // packs, every winner IS an installed language - a Romanian/Dutch/... "win" (the old
        // suppression class) is unrepresentable, not merely unlikely.
        val installed = setOf(Language.GERMAN, Language.ENGLISH)
        val contexts = listOf(
            "Raum rin", "gerade Test rin", "kleiner Raum rin", "let us go rin",
            "ich hoffe es passt rin", "sag bescheid ich komm dann rin",
        )
        for (context in contexts) {
            val winner = installedClassifier.classify(lastWords(context)).language
            assertTrue(
                winner == Language.UNKNOWN || winner in installed,
                "uninstalled language $winner won for '$context'"
            )
        }
    }
}
