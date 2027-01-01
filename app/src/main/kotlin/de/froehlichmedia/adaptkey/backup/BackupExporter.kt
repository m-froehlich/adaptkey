// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.backup

import android.content.Context
import de.froehlichmedia.adaptkey.credential.CredentialEntry
import de.froehlichmedia.adaptkey.credential.CredentialStore
import de.froehlichmedia.adaptkey.dictionary.DictionaryLoader
import de.froehlichmedia.adaptkey.dictionary.SqliteDictionaryStore
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.settings.SettingsStore
import de.froehlichmedia.adaptkey.snippet.Snippet
import de.froehlichmedia.adaptkey.snippet.SnippetStore

/**
 * D-278: gathers the current device's [BackupBundle] (§21) - the Android-facing counterpart to the pure
 * [BackupJsonCodec]. Reads every currently active language's store via [DictionaryLoader.loadStores], the
 * same set the running keyboard itself uses, so an export always reflects exactly what is genuinely on this
 * device (see [SqliteDictionaryStore.userBlacklistedWords] for why bundled data is excluded).
 */
object BackupExporter {
    
    /**
     * @param context any valid context (the input method service, or a settings [android.app.Activity])
     * @return the full backup bundle for this device's current state
     */
    fun export(context: Context): BackupBundle {
        return bundle(
            context, SettingsStore.exportableSettings(context), CredentialStore.all(context), SnippetStore.all(context),
            DictionaryLoader.loadStores(context).mapValues { (_, store) -> section(store) }
        )
    }
    
    /**
     * D-689: a backup of one language only, without settings, credentials and snippets, so that importing it later changes nothing else.
     *
     * @param context any valid context
     * @param language an installed language
     *
     * @return the bundle; [BackupImporter] reads it like a full one
     */
    fun exportLanguage(context: Context, language: Language): BackupBundle {
        return bundle(context, emptyMap(), emptyList(), emptyList(), mapOf(language to languageSection(context, language)))
    }
    
    /**
     * @param context any valid context
     * @param language an installed language
     *
     * @return D-689: everything personal in that language's dictionary, i.e. what removing the language deletes
     */
    fun languageSection(context: Context, language: Language): LanguageSection {
        val store = SqliteDictionaryStore(context, DictionaryLoader.databaseName(language))
        try {
            return section(store)
        } finally {
            store.close()
        }
    }
    
    private fun section(store: SqliteDictionaryStore): LanguageSection {
        return LanguageSection(
            learnedWords = store.learnedWords(),
            learnedBigrams = store.learnedBigramEntries(),
            learnedTrigrams = store.learnedTrigramEntries(),
            blacklist = store.userBlacklistEntries(),
            pendingBlacklist = store.pendingBlacklistEntries(),
            // D-606: a rejected "Fröhlich" must survive a device switch like any other personal
            // exclusion - without it the target device would silently re-promote the surface.
            casingBlacklist = store.userCasingBlacklistEntries()
        )
    }
    
    private fun bundle(
        context: Context, settings: Map<String, Any>, credentials: List<CredentialEntry>, snippets: List<Snippet>,
        languages: Map<Language, LanguageSection>
    ): BackupBundle {
        return BackupBundle(
            formatVersion = BackupBundle.CURRENT_FORMAT_VERSION,
            appVersionName = currentAppVersionName(context),
            exportedAtEpochMillis = System.currentTimeMillis(),
            settings = settings,
            credentials = credentials,
            snippets = snippets,
            languages = languages
        )
    }
    
    // Read live from the actual installed package rather than a hand-maintained constant - mirrors
    // SettingsActivity's own "info_version" resolution.
    private fun currentAppVersionName(context: Context): String {
        return runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: ""
    }
}
