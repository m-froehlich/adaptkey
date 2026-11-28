// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.language.Language
import java.text.Normalizer
import java.util.Locale

/**
 * D-598: the pure text formats behind the language-pack rows (`LanguagePacksActivity`) - kept as
 * plain functions so the screen's labels are unit-testable the same way `LanguagePackCatalog` is
 * (the activity itself stays instrumented-test-only). Three concerns:
 *
 * 1. [headingText] - the row heading as `endonym (localized name)`: the endonym leads because the
 *    user who wants to *use* the language must find it under its own name, the localized name in
 *    parentheses is the readability bridge for everyone else. The parentheses are suppressed when
 *    the UI locale is the pack's own language, or when the localized name is the same **or so
 *    similar it stops informing** - "English (Englisch)" feels like a gag, not information (user
 *    call, 2026-11-28). "Similar" is offline-only string
 *    work: normalize both names (lowercase, NFD, strip combining marks, letters only), then exact
 *   equality, a shared prefix of [PREFIX_MIN_SIMILAR] characters, or a Damerau-Levenshtein
 *    similarity of at least [SIMILARITY_THRESHOLD]. Borderline cases keep the parentheses - a
 *    shown pair is information, a wrongly suppressed one is the gag.
 * 2. [statusFor] - the left half of the status line as a (string resource, format args) pair:
 *    built-in (English), not installed, `Installed: <version>`, or `Update available:
 *    <installed> -> <available>` (user call: the update info lives on the LEFT, where the install
 *    state is; the right side stays the constant availability view). The update-vs-current
 *    decision itself stays with the caller (the `buildRow()` predicate incl. D-334 suppression) -
 *    this object only formats.
 * 3. [availabilityText] - the right-aligned half, language-neutral by construction:
 *    `v<availableVersion> · Q<quality>` (available version + quality indicator of the available
 *    pack, both from the catalog entry; no translation needed, so no 32-locale pass either).
 *
 * The localized display names come from the platform's own CLDR data
 * (`Locale.getDisplayLanguage`) - offline, no new data. Android's and the desktop JVM's CLDR
 * snapshots can differ in wording for exotic pairs, but not in the identities this mechanism
 * keys on; `LanguagePackRowLabelsTest`'s snapshot pins the suppressed pairs of every
 * language x maintained-UI-locale combination for the current toolchain.
 */
object LanguagePackRowLabels {
    
    /** Shared prefix length that alone makes two names "the same name" (english/englisch = 6). */
    private const val PREFIX_MIN_SIMILAR = 5
    
    /** Minimum Damerau-Levenshtein similarity (1 - distance/max length) for "so similar". */
    private const val SIMILARITY_THRESHOLD = 0.7
    
    /** The left status line: which string resource to inflate with which format arguments. */
    data class Status(val resId: Int, val args: List<Any>)
    
    /**
     * The row heading: `endonym (localized name)`, parentheses suppressed when the localized name
     * is identical or so similar to the endonym that the pair would read as a gag - and always when
     * the UI locale IS the pack's language (its own readers need no translation of their own
     * language's name, whatever the CLDR wording says - the "Bahasa Indonesia (Indonesia)" case).
     * Never empty.
     *
     * @param language the row's language (its [Language.endonym] leads)
     * @param displayLocale the UI locale the name is localized *into* (the app's own resolved
     *        locale, not necessarily the device default)
     */
    fun headingText(language: Language, displayLocale: Locale): String {
        if (displayLocale.language == Locale.forLanguageTag(language.code).language) {
            return language.endonym
        }
        val localized = Locale.forLanguageTag(language.code).getDisplayLanguage(displayLocale)
        return if (localized.isNullOrEmpty() || similar(language.endonym, localized)) {
            language.endonym
        } else {
            "${language.endonym} ($localized)"
        }
    }
    
    /**
     * The left half of the status line. Exactly one of the four shapes:
     * built-in (English's own line, [Language.ENGLISH] only), not installed, `Installed: <v>`
     * (also the D-334-suppressed case - the caller simply reports `updateAvailable = false` then),
     * or `Update available: <installed> -> <catalog>`.
     *
     * @param language the row's language (only [Language.ENGLISH] is built-in)
     * @param isInstalled whether the pack is installed at all
     * @param installedVersion the version recorded by [de.froehlichmedia.adaptkey.language.
     *        InstalledLanguagesStore.installedVersion] - shown for the installed and the
     *        update-available shapes, never for the others
     * @param updateAvailable the caller's update predicate (catalog newer + not D-334-suppressed);
     *        only consulted when [isInstalled]
     */
    fun statusFor(
        language: Language,
        isInstalled: Boolean,
        installedVersion: Int,
        updateAvailable: Boolean,
        catalogVersion: Int
    ): Status = when {
        language == Language.ENGLISH -> Status(R.string.d280_builtin, emptyList())
        !isInstalled -> Status(R.string.d280_status_not_installed, emptyList())
        updateAvailable -> Status(
            R.string.d280_status_update_available,
            listOf(installedVersion, catalogVersion)
        )
        else -> Status(R.string.d280_status_installed, listOf(installedVersion))
    }
    
    /**
     * The right-aligned half: `v<version> · Q<quality>` - the catalog entry's available version and
     * its quality indicator. Deliberately language-neutral plain interpolation (no locale-dependent
     * formatting): the tokens are identifiers, not prose, and the deterministic shape is what the
     * unit test pins.
     */
    fun availabilityText(version: Int, quality: Int): String = "v$version · Q$quality"
    
    /**
     * "So similar it stops informing": exact match, a shared prefix of at least [PREFIX_MIN_SIMILAR]
     * normalized letters, or Damerau-Levenshtein similarity of at least [SIMILARITY_THRESHOLD].
     */
    internal fun similar(a: String, b: String): Boolean {
        val na = normalize(a)
        val nb = normalize(b)
        if (na == nb) {
            return true
        }
        if (na.isEmpty() || nb.isEmpty()) {
            return false
        }
        val prefix = na.zip(nb).takeWhile { it.first == it.second }.count()
        if (prefix >= PREFIX_MIN_SIMILAR) {
            return true
        }
        return similarity(na, nb) >= SIMILARITY_THRESHOLD
    }
    
    /** Lowercase, NFD-normalize, drop combining marks and anything that is not a letter. */
    private fun normalize(s: String): String =
        Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .filter { it.isLetter() && Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
    
    /** 1 - Damerau-Levenshtein (OSA) distance / max length; 1.0 for identical strings. */
    private fun similarity(a: String, b: String): Double {
        val distance = damerauLevenshtein(a, b)
        val longest = maxOf(a.length, b.length)
        return if (longest == 0) 1.0 else 1.0 - distance.toDouble() / longest
    }
    
    private fun damerauLevenshtein(a: String, b: String): Int {
        val aLen = a.length
        val bLen = b.length
        if (aLen == 0) return bLen
        if (bLen == 0) return aLen
        var prev2 = IntArray(bLen + 1)
        var prev = IntArray(bLen + 1) { it }
        var cur = IntArray(bLen + 1)
        for (i in 1..aLen) {
            cur[0] = i
            for (j in 1..bLen) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    cur[j] = minOf(cur[j], prev2[j - 2] + 1)
                }
            }
            prev2 = prev
            prev = cur
            cur = IntArray(bLen + 1)
        }
        return prev[bLen]
    }
}
