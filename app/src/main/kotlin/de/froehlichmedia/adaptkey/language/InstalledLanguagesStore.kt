// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.language

import android.content.Context
import android.content.SharedPreferences
import de.froehlichmedia.adaptkey.dictionary.LanguagePackCatalog
import de.froehlichmedia.adaptkey.dictionary.LanguagePackDataLevel
import de.froehlichmedia.adaptkey.settings.LanguageResourceCaches

/**
 * D-280: which languages beyond the always-bundled [Language.ENGLISH] (see
 * [de.froehlichmedia.adaptkey.dictionary.DictionaryLoader.BUNDLED_LANGUAGES]) currently have an installed
 * language pack ([de.froehlichmedia.adaptkey.dictionary.LanguagePackStorage]) - the single source of truth
 * [LanguageCycle] (G-01) and [de.froehlichmedia.adaptkey.dictionary.DictionaryLoader] both read.
 *
 * Kept in its own private SharedPreferences file, like [ActiveLanguageStore], so a change here can be
 * observed with its own listener ([de.froehlichmedia.adaptkey.AdaptKeyService] reloads the dictionary
 * stores when it fires) without also reacting to every ordinary settings change.
 */
object InstalledLanguagesStore {
    
    private const val PREFS = "adaptkey_installed_languages"
    private const val KEY_INSTALLED = "installed"
    private const val KEY_VERSION_PREFIX = "version_"
    private const val KEY_SUPPRESSED_CATALOG_PREFIX = "suppressed_catalog_"
    private const val KEY_DATA_LEVEL_PREFIX = "data_level_"
    private const val KEY_SUPPRESSED_DATA_LEVEL_PREFIX = "suppressed_data_level_"
    
    /**
     * D-307: the default version assumed for an install with no version recorded at all - every language
     * pack in [de.froehlichmedia.adaptkey.dictionary.LanguagePackCatalog] started at version 1 before this
     * mechanism existed, so an existing install (from before this feature shipped) correctly reads as
     * "version 1" rather than as a spurious "unknown" state, and is offered an update the moment the
     * catalog's own version for that language moves past 1.
     */
    const val DEFAULT_VERSION = 1
    
    /**
     * @param context any valid context
     * @return the private preferences file backing this store, so a caller can register/unregister its own
     *         [SharedPreferences.OnSharedPreferenceChangeListener]
     */
    fun prefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }
    
    /**
     * @param context any valid context
     * @return the installed languages (never includes [Language.ENGLISH], which is always bundled and never
     *         tracked here as a separate install)
     */
    fun load(context: Context): Set<Language> {
        val stored = prefs(context).getStringSet(KEY_INSTALLED, emptySet()) ?: emptySet()
        return stored.mapNotNull { name -> Language.entries.firstOrNull { it.name == name } }
            .filter { it != Language.ENGLISH }
            .toSet()
    }
    
    /**
     * Marks [language] as installed at [version] - the caller (the D-280 import flow) passes the catalog
     * entry's own current [de.froehlichmedia.adaptkey.dictionary.LanguagePackCatalog.Entry.version], since
     * whatever archive was just imported is, by construction, that version.
     *
     * @param context any valid context
     * @param language the newly installed language
     * @param version D-307: the installed pack's own version; defaults to [DEFAULT_VERSION] for call sites
     *        that do not care about version tracking (e.g. test fixtures)
     * @param dataLevel D-688: the data level this app really read out of the pack, see [LanguagePackDataLevel]
     */
    fun add(
        context: Context,
        language: Language,
        version: Int = DEFAULT_VERSION,
        dataLevel: Int = LanguagePackDataLevel.BASIC
    ) {
        save(context, load(context) + language)
        prefs(context).edit()
            .putInt(KEY_VERSION_PREFIX + language.name, version)
            .putInt(KEY_DATA_LEVEL_PREFIX + language.name, dataLevel)
            .apply()
        LanguageResourceCaches.invalidateAll()
    }
    
    /**
     * D-688: the data level recorded with [language]'s install. An app version from before this mechanism recorded none,
     * which correctly reads as [LanguagePackDataLevel.BASIC]: it skipped everything beyond that.
     *
     * @param context any valid context
     * @param language the language to check
     *
     * @return the recorded data level
     */
    fun installedDataLevel(context: Context, language: Language): Int {
        return prefs(context).getInt(KEY_DATA_LEVEL_PREFIX + language.name, LanguagePackDataLevel.BASIC)
    }
    
    /**
     * D-688: whether the catalog offers something newer or more complete for [language] than what is installed - the one
     * answer for both the language settings and the marker on the space bar.
     *
     * @param context any valid context
     * @param language the language to check
     *
     * @return true if an update should be offered
     */
    fun updateAvailable(context: Context, language: Language): Boolean {
        return LanguagePackCatalog.updateAvailableFor(
            language = language,
            isInstalled = language in load(context),
            installedVersion = installedVersion(context, language),
            suppressedCatalogVersion = suppressedCatalogVersion(context, language),
            installedDataLevel = installedDataLevel(context, language),
            suppressedCatalogDataLevel = suppressedCatalogDataLevel(context, language)
        )
    }
    
    /**
     * D-307: the version of [language]'s installed pack, as recorded by the [add] call that installed it -
     * [DEFAULT_VERSION] for an install predating this mechanism, or for a language that is not installed at
     * all (the caller is expected to check [load] first if that distinction matters).
     *
     * @param context any valid context
     * @param language the language to check
     * @return the recorded installed version
     */
    fun installedVersion(context: Context, language: Language): Int {
        return prefs(context).getInt(KEY_VERSION_PREFIX + language.name, DEFAULT_VERSION)
    }
    
    /**
     * D-334: the catalog version whose "update available" hint the user has already dismissed by
     * attempting an import that turned out to be already current (the hosted archive was stale relative to
     * the compiled-in [de.froehlichmedia.adaptkey.dictionary.LanguagePackCatalog.Entry.version]), or 0 when
     * no dismissal has been recorded. A future app release with a higher catalog version re-arms the hint
     * automatically, since the suppression only matches the exact version the user already checked.
     * 
     * @param context any valid context
     * @param language the language to check
     * @return the suppressed catalog version, or 0 if none is recorded
     */
    fun suppressedCatalogVersion(context: Context, language: Language): Int {
        return prefs(context).getInt(KEY_SUPPRESSED_CATALOG_PREFIX + language.name, 0)
    }
    
    /**
     * D-334: records that the user has already checked for an update to [language] at [catalogVersion] and
     * found the hosted archive not newer than what is installed, so the "update available" hint stays
     * suppressed until the catalog itself moves past [catalogVersion].
     * 
     * @param context any valid context
     * @param language the language whose hint to suppress
     * @param catalogVersion the catalog version the user dismissed
     * @param catalogDataLevel D-688: the catalog's data level at that moment, so that an older dismissal cannot hide a
     *        later offer of more complete data
     */
    fun suppressCatalogVersion(
        context: Context,
        language: Language,
        catalogVersion: Int,
        catalogDataLevel: Int = LanguagePackDataLevel.BASIC
    ) {
        prefs(context).edit()
            .putInt(KEY_SUPPRESSED_CATALOG_PREFIX + language.name, catalogVersion)
            .putInt(KEY_SUPPRESSED_DATA_LEVEL_PREFIX + language.name, catalogDataLevel)
            .apply()
    }
    
    /**
     * D-688: the data level that belongs to [suppressedCatalogVersion].
     *
     * @param context any valid context
     * @param language the language to check
     *
     * @return the dismissed data level, [LanguagePackDataLevel.BASIC] if none is recorded
     */
    fun suppressedCatalogDataLevel(context: Context, language: Language): Int {
        return prefs(context).getInt(KEY_SUPPRESSED_DATA_LEVEL_PREFIX + language.name, LanguagePackDataLevel.BASIC)
    }
    
    /**
     * Marks [language] as no longer installed.
     *
     * @param context any valid context
     * @param language the removed language
     */
    fun remove(context: Context, language: Language) {
        save(context, load(context) - language)
        prefs(context).edit()
            .remove(KEY_VERSION_PREFIX + language.name)
            .remove(KEY_SUPPRESSED_CATALOG_PREFIX + language.name)
            .remove(KEY_DATA_LEVEL_PREFIX + language.name)
            .remove(KEY_SUPPRESSED_DATA_LEVEL_PREFIX + language.name)
            .apply()
        LanguageResourceCaches.invalidateAll()
    }
    
    private fun save(context: Context, languages: Set<Language>) {
        prefs(context).edit()
            .putStringSet(KEY_INSTALLED, languages.map { it.name }.toSet())
            .apply()
    }
}
