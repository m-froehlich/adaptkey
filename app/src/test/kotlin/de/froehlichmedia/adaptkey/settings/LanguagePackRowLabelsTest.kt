// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.dictionary.LanguagePackCatalog
import de.froehlichmedia.adaptkey.language.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Locale

/**
 * D-598: unit tests for [LanguagePackRowLabels] - the language-pack rows' pure text formats.
 * The snapshot test renders every SCREEN language (the 32 catalog packs + bundled English;
 * [Language.UNKNOWN] is a classifier sentinel that never gets a row) against every maintained UI
 * locale (the 33 `values-*` locales + the English default) and pins exactly which pairs suppress
 * the localized parenthetical name - that list is the user-call review artifact ("so similar it
 * stops informing"): `English (Englisch)` must be suppressed, `Ελληνικά (Griechisch)` must not.
 * A diff in that list means the JVM/CLDR wording moved or the similarity rule moved - re-review
 * the printed pairs before re-pinning, never silently.
 */
class LanguagePackRowLabelsTest {
    
    private val uiLocaleCodes = listOf(
        "", "az", "bs", "cs", "da", "de", "el", "es", "et", "fi", "fil", "fr", "hr", "hu", "id",
        "it", "lt", "lv", "ms", "nb", "nl", "pl", "pt", "ro", "ru", "sk", "sl", "sr", "sv", "sw", "tr",
        "uk", "uz"
    )
    
    private val screenLanguages: List<Language> =
        LanguagePackCatalog.ENTRIES.map { it.language } + Language.ENGLISH
    
    private fun locale(code: String): Locale = if (code.isEmpty()) Locale.ENGLISH else Locale.forLanguageTag(code)
    
    /** The snapshot's own display code for a UI locale ("" is the English default). */
    private fun uiKey(code: String): String = if (code.isEmpty()) "en" else code
    
    /** Suppression as the row actually renders it: heading without a parenthetical. */
    private fun parentheticalSuppressed(language: Language, uiCode: String): Boolean =
        LanguagePackRowLabels.headingText(language, locale(uiCode)) == language.endonym
    
    private fun suppressedPairs(): Set<String> =
        screenLanguages.flatMap { language ->
            uiLocaleCodes.mapNotNull { ui ->
                if (parentheticalSuppressed(language, ui)) "${uiKey(ui)}->${language.code}" else null
            }
        }.toSet()
    
    /**
     * The pinned review artifact: every pair `<uiLocale>-><packLanguage>` whose parenthetical
     * localized name is suppressed. Established 2026-11-28 on the round's own JBR (JDK 21, CLDR);
     * re-review on any diff, do not re-pin blind. Note: the desktop JVM lacks CLDR translations for
     * some maintained UI locales (tl/fil/...) and falls back to the English name there, which
     * suppresses a few pairs (e.g. `en->tl`) that Android's fuller CLDR will likely render as a
     * parenthesis - cosmetic either way, the pin documents the toolchain's behavior.
     */
    private val pinnedSuppressed: Set<String> = setOf(
        "az->az", "az->it", "az->pt", "az->tl", "bs->bs", "bs->da", "bs->fr", "bs->hr",
        "bs->it", "bs->lv", "bs->nb", "bs->pl", "bs->pt", "bs->sv", "bs->tl", "cs->cs",
        "cs->fr", "cs->nb", "cs->pt", "cs->sk", "cs->tl", "da->da", "da->it", "da->nl",
        "da->pl", "da->pt", "da->sv", "da->sw", "da->tl", "de->de", "de->en", "de->it",
        "de->nl", "de->pt", "de->tl", "el->el", "en->en", "en->it", "en->lv", "en->pt",
        "en->ro", "en->sw", "en->tl", "es->es", "es->fr", "es->it", "es->nl", "es->pt",
        "es->tl", "et->en", "et->et", "et->nb", "et->pt", "et->tl", "fi->es", "fi->fi",
        "fi->it", "fi->lv", "fi->nb", "fi->pt", "fi->ro", "fi->sw", "fi->tl", "fil->it",
        "fil->lv", "fil->pt", "fil->ro", "fil->sw", "fil->tl", "fr->es", "fr->fr", "fr->it",
        "fr->nl", "fr->pt", "fr->sw", "fr->tl", "hr->bs", "hr->da", "hr->fr", "hr->hr",
        "hr->lv", "hr->nb", "hr->pl", "hr->pt", "hr->sv", "hr->tl", "hu->es", "hu->fr",
        "hu->hu", "hu->nb", "hu->pt", "hu->ro", "hu->tl", "id->da", "id->es", "id->et",
        "id->fi", "id->fr", "id->id", "id->it", "id->lv", "id->pl", "id->pt", "id->ro",
        "id->sw", "id->tl", "it->fr", "it->it", "it->pt", "it->sw", "it->tl", "lt->fi",
        "lt->lt", "lt->lv", "lt->pt", "lt->tl", "lv->fr", "lv->lt", "lv->lv", "lv->pt",
        "lv->tl", "ms->es", "ms->it", "ms->lv", "ms->ms", "ms->pt", "ms->ro", "ms->sw",
        "ms->tl", "nb->da", "nb->it", "nb->lv", "nb->nb", "nb->nl", "nb->pl", "nb->pt",
        "nb->sv", "nb->sw", "nb->tl", "nl->it", "nl->nb", "nl->nl", "nl->pt", "nl->sw",
        "nl->tl", "pl->fr", "pl->nb", "pl->pl", "pl->pt", "pl->tl", "pt->es", "pt->fr",
        "pt->it", "pt->pt", "pt->tl", "ro->fr", "ro->it", "ro->pt", "ro->ro", "ro->sw",
        "ro->tl", "ru->ru", "sk->cs", "sk->fr", "sk->pt", "sk->sk", "sk->tl", "sr->ru",
        "sr->sr", "sv->da", "sv->it", "sv->nb", "sv->nl", "sv->pl", "sv->pt", "sv->sv",
        "sv->sw", "sv->tl", "sw->it", "sw->sw", "sw->tl", "tr->tl", "tr->tr", "uk->uk",
        "uz->it", "uz->nb", "uz->nl", "uz->pt", "uz->tl", "uz->uz",
        // D-704: Slovenian, as a pack and as a language of the app's screens. Reviewed 2026-12-29: "Slovenščina" and the names shown for it look alike.
        "az->sl", "bs->sl", "cs->sl", "da->sl", "en->sl", "et->sl", "fi->sl", "fil->sl",
        "fr->sl", "hr->sl", "id->sl", "it->sl", "lt->sl", "lv->sl", "ms->sl", "nb->sl",
        "nl->sl", "ro->sl", "sk->sl", "sl->bs", "sl->cs", "sl->fr", "sl->it", "sl->lv",
        "sl->pt", "sl->sk", "sl->sl", "sl->tl", "sv->sl", "tr->sl", "uz->sl",
    )
    
    @Test
    fun `D-598 snapshot - suppressed parenthetical pairs match the pinned review list`() {
        val actual = suppressedPairs()
        assertEquals(
            pinnedSuppressed,
            actual,
            "suppressed-pair drift. NEW (showing a name the pin did not expect):\n" +
                (actual - pinnedSuppressed).sorted().joinToString("\n") +
                "\nGONE (suppressing a name the pin expected):\n" +
                (pinnedSuppressed - actual).sorted().joinToString("\n")
        )
    }
    
    @Test
    fun `D-598 the gag pairs are suppressed and the informative pairs are not`() {
        // The user's own example: English viewer's own language, and the German viewer on English.
        assertTrue(parentheticalSuppressed(Language.ENGLISH, "en"))
        assertTrue(parentheticalSuppressed(Language.ENGLISH, "de"))
        // Every language's own UI locale must suppress (its readers need no translation of their own
        // language's name - CLDR wording differences like "Bahasa Indonesia (Indonesia)" included).
        Language.entries.filter { it != Language.UNKNOWN }.forEach { language ->
            assertTrue(
                parentheticalSuppressed(language, language.code),
                "${language.endonym} on its own locale must suppress the parenthetical"
            )
        }
        // The readability bridge must survive for unrelated names.
        assertFalse(parentheticalSuppressed(Language.GREEK, "de")) // Ελληνικά (Griechisch)
        assertFalse(parentheticalSuppressed(Language.GERMAN, "en")) // Deutsch (German)
        assertFalse(parentheticalSuppressed(Language.GREEK, "en")) // Ελληνικά (Greek)
    }
    
    @Test
    fun `D-598 headings - endonym leads, localized name follows in parentheses, deduped`() {
        assertEquals("Ελληνικά (Griechisch)", LanguagePackRowLabels.headingText(Language.GREEK, Locale.forLanguageTag("de")))
        assertEquals("Deutsch", LanguagePackRowLabels.headingText(Language.GERMAN, Locale.forLanguageTag("de")))
        assertEquals("English", LanguagePackRowLabels.headingText(Language.ENGLISH, Locale.forLanguageTag("en")))
        assertEquals("Deutsch (German)", LanguagePackRowLabels.headingText(Language.GERMAN, Locale.ENGLISH))
    }
    
    @Test
    fun `D-598 status shapes - builtin, not installed, installed with version, update with arrow`() {
        // English's own line, no args.
        assertEquals(
            LanguagePackRowLabels.Status(R.string.d280_builtin, emptyList()),
            LanguagePackRowLabels.statusFor(Language.ENGLISH, isInstalled = false, installedVersion = 0, updateAvailable = false, catalogVersion = 0)
        )
        // Not installed: no version leak (the store's DEFAULT_VERSION must not show as if installed).
        assertEquals(
            LanguagePackRowLabels.Status(R.string.d280_status_not_installed, emptyList()),
            LanguagePackRowLabels.statusFor(Language.GERMAN, isInstalled = false, installedVersion = 1, updateAvailable = false, catalogVersion = 55)
        )
        // Installed and current: the installed version, the D-334-suppressed case included (the caller
        // reports updateAvailable = false then).
        assertEquals(
            LanguagePackRowLabels.Status(R.string.d280_status_installed, listOf(55)),
            LanguagePackRowLabels.statusFor(Language.GERMAN, isInstalled = true, installedVersion = 55, updateAvailable = false, catalogVersion = 56)
        )
        // Update available: installed -> catalog on the LEFT (user call).
        assertEquals(
            LanguagePackRowLabels.Status(R.string.d280_status_update_available, listOf(54, 56)),
            LanguagePackRowLabels.statusFor(Language.GERMAN, isInstalled = true, installedVersion = 54, updateAvailable = true, catalogVersion = 56)
        )
    }
    
    @Test
    fun `D-598 availability text - language-neutral v-dot-Q shape`() {
        assertEquals("v55 · Q23", LanguagePackRowLabels.availabilityText(55, 23))
        assertEquals("v1 · Q11", LanguagePackRowLabels.availabilityText(1, 11))
    }
    
    @Test
    fun `D-598 similarity - exact, prefix and threshold cases`() {
        assertTrue(LanguagePackRowLabels.similar("English", "Englisch"))
        assertTrue(LanguagePackRowLabels.similar("Deutsch", "Deutsch"))
        assertTrue(LanguagePackRowLabels.similar("Norsk bokmål", "norsk bokmål"))
        assertTrue(LanguagePackRowLabels.similar("Türkçe", "Türkçe"))
        // Informative pairs must stay shown.
        assertFalse(LanguagePackRowLabels.similar("Ελληνικά", "Griechisch"))
        assertFalse(LanguagePackRowLabels.similar("Deutsch", "German"))
        assertFalse(LanguagePackRowLabels.similar("Svenska", "Schwedisch"))
        // Borderline pairs keep the parentheses (shown beats suppressed) ...
        assertFalse(LanguagePackRowLabels.similar("Polski", "Polnisch"))
        // ... but quasi-identical names at distance 4 of 14 (similarity 0.714) ARE suppressed:
        // Dutch viewer's "Nederlands (Niederländisch)" reads as a gag, exactly the user's call.
        assertTrue(LanguagePackRowLabels.similar("Nederlands", "Niederländisch"))
    }
}
