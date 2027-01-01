// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.backup

import de.froehlichmedia.adaptkey.credential.CredentialEntry
import de.froehlichmedia.adaptkey.dictionary.BlacklistEntry
import de.froehlichmedia.adaptkey.dictionary.DictionaryAssetParser
import de.froehlichmedia.adaptkey.dictionary.PendingBlacklistEntry
import de.froehlichmedia.adaptkey.dictionary.TrigramEntry
import de.froehlichmedia.adaptkey.dictionary.WordEntry
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.snippet.Snippet

/**
 * D-278: the full export/import bundle (§21) - everything AdaptKey has personally learned or the user has
 * configured, carryable to a second device. Deliberately excludes the bundled dictionary/bigram data and
 * bundled blacklist entries, since those already ship with the app or a language pack and would only bloat
 * the file; only the genuinely personal overlay travels (see [SqliteDictionaryStore.userBlacklistedWords]'s
 * own KDoc for the same reasoning applied to the blacklist specifically).
 *
 * A [languages] entry only ever exists for a language this device actually has data for at export time -
 * [BackupImporter] separately decides, at import time, whether the *target* device can accept each one.
 *
 * @property formatVersion this bundle's own schema version - bumped only when the JSON shape itself changes,
 *           independently of [appVersionName]
 * @property appVersionName the exporting app's `versionName`, carried purely for diagnostic purposes; import
 *           logic does not currently branch on it
 * @property exportedAtEpochMillis when this bundle was created ([System.currentTimeMillis] at export time)
 * @property settings every exportable preference key/value pair
 *           ([de.froehlichmedia.adaptkey.settings.SettingsStore.exportableSettings]), in the settings
 *           screen's own display order - deliberately excludes the diagnostics-logging toggle and the
 *           one-time K-01 calibration-offer flag (D-304)
 * @property credentials every learned username/email entry ([de.froehlichmedia.adaptkey.credential.CredentialStore])
 * @property snippets the text snippets (D-677)
 * @property languages per-language personal data, keyed by the language it belongs to
 */
data class BackupBundle(
    val formatVersion: Int,
    val appVersionName: String,
    val exportedAtEpochMillis: Long,
    val settings: Map<String, Any>,
    val credentials: List<CredentialEntry>,
    val snippets: List<Snippet> = emptyList(),
    val languages: Map<Language, LanguageSection>
) {
    
    companion object {
        
        /**
         * The schema version this build writes and can read; see [formatVersion]'s own KDoc. v2 (D-488):
         * the blacklist section carries provenance objects instead of plain word strings - an older
         * build cleanly rejects a v2 file via [formatVersion] instead of crashing on the new shape,
         * while this build still reads v1 files (their blacklist words import as
         * [de.froehlichmedia.adaptkey.dictionary.BlacklistOrigin.BACKUP_IMPORT], origin-wise).
         * v3 (D-606): each language section additionally carries its casing-scoped blacklist
         * (`casingBlacklist`, the exact rejected surfaces) - an older build rejects a v3 file the same
         * clean way, while this build still reads v1/v2 (the missing section decodes as empty, the
         * established optional-shape pattern the v1 blacklist strings already follow). v4 (D-677): the text
         * snippets; older files simply have none.
         */
        const val CURRENT_FORMAT_VERSION = 4
    }
}

/**
 * One language's personal data within a [BackupBundle] - the learned overlay, the user blacklist, and any
 * still-pending blacklist marks, read directly from that language's own
 * [de.froehlichmedia.adaptkey.dictionary.SqliteDictionaryStore].
 *
 * @property learnedWords every row of the learned-word overlay (W-01)
 * @property learnedBigrams every learned bigram row
 * @property learnedTrigrams every learned trigram row (S-07)
 * @property blacklist every [de.froehlichmedia.adaptkey.dictionary.BlacklistCategory.USER] blacklist
 *           entry, each with its own D-488 provenance (origin + when it was added)
 * @property pendingBlacklist every still-pending provisional-blacklist mark (G-04/W-01)
 * @property casingBlacklist every D-606 casing-scoped rejection of this language (the exact surfaces the
 *           "Groß gelernt: X" chip's drag-down vetoed) - optional in the decode path so a v1/v2 file's
 *           missing section reads as empty; written since v3
 */
data class LanguageSection(
    val learnedWords: List<WordEntry>,
    val learnedBigrams: List<DictionaryAssetParser.Bigram>,
    val learnedTrigrams: List<TrigramEntry>,
    val blacklist: List<BlacklistEntry>,
    val pendingBlacklist: List<PendingBlacklistEntry>,
    val casingBlacklist: List<BlacklistEntry> = emptyList()
)
