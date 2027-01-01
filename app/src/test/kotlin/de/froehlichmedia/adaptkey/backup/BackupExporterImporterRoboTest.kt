// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.backup

import de.froehlichmedia.adaptkey.credential.CredentialEntry
import de.froehlichmedia.adaptkey.credential.CredentialStore
import de.froehlichmedia.adaptkey.credential.LoginFieldKind
import de.froehlichmedia.adaptkey.dictionary.BlacklistCategory
import de.froehlichmedia.adaptkey.dictionary.BlacklistEntry
import de.froehlichmedia.adaptkey.dictionary.BlacklistOrigin
import de.froehlichmedia.adaptkey.dictionary.DictionaryLoader
import de.froehlichmedia.adaptkey.dictionary.PendingBlacklistEntry
import de.froehlichmedia.adaptkey.dictionary.SpellingEvidence
import de.froehlichmedia.adaptkey.dictionary.SqliteDictionaryStore
import de.froehlichmedia.adaptkey.language.InstalledLanguagesStore
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.keyboard.KeyProportions
import de.froehlichmedia.adaptkey.settings.SettingsStore
import de.froehlichmedia.adaptkey.snippet.Snippet
import de.froehlichmedia.adaptkey.snippet.SnippetStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Robolectric test (JVM, real SQLite/SharedPreferences) for the [BackupExporter]/[BackupImporter] round
 * trip (D-278, §21) - in particular the two direct user requirements from the design discussion: a re-import
 * merges additively rather than replacing, and a language section for a language not installed on *this*
 * device is skipped rather than crashing or silently force-installing it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupExporterImporterRoboTest {
    
    @Test
    fun reimportingTheSameBundleAddsToAlreadyLearnedDataInsteadOfReplacingIt() {
        val context = RuntimeEnvironment.getApplication()
        InstalledLanguagesStore.add(context, Language.GERMAN)
        val germanStore = SqliteDictionaryStore(context, DictionaryLoader.databaseName(Language.GERMAN))
        germanStore.learn("Nachbar", "der")
        germanStore.learn("Nachbar", "der")
        // D-641 M3: a family member with a lemma link, seeded locally so the round-trip proves the
        // link SURVIVES the export/import (and that the importer's fill never overwrites it).
        germanStore.learn("Nachbars", "der")
        germanStore.setLearnedLemma("nachbars", "nachbar")
        germanStore.blacklist("unwort", BlacklistCategory.USER, BlacklistOrigin.GESTURE_G04, 777L)
        SettingsStore.prefs(context).edit().putInt(SettingsStore.KEY_MAX_SUGGESTIONS, 6).apply()
        CredentialStore.learn(context, "user@example.com", LoginFieldKind.EMAIL)
        
        val bundle = BackupExporter.export(context)
        val roundTripped = BackupJsonCodec.decode(BackupJsonCodec.encode(bundle))
        requireNotNull(roundTripped)
        val result = BackupImporter.import(context, roundTripped)
        
        assertTrue(Language.GERMAN in result.importedLanguages)
        assertTrue(result.skippedLanguages.isEmpty())
        assertFalse(result.formatTooNew)
        // Additive: the re-import doubled the frequency the export itself had already captured.
        assertEquals(4L, germanStore.learnedWords().first { it.word == "Nachbar" }.frequency)
        // D-641 M3: the lemma link travelled with the row and survived the round-trip.
        assertEquals("nachbar", germanStore.learnedWords().first { it.word == "Nachbars" }.lemma)
        // Blacklisting/settings/credentials are idempotent upserts, so a re-import leaves them unchanged
        // rather than duplicating - still correct, not a regression of the additive-merge requirement.
        // D-488: the backup round-trip also preserves the entry's provenance (origin AND timestamp).
        val blacklisted = germanStore.userBlacklistEntries().single()
        assertEquals("unwort", blacklisted.word)
        assertEquals(BlacklistOrigin.GESTURE_G04, blacklisted.origin)
        assertEquals(777L, blacklisted.addedAtMillis)
        assertEquals(6, SettingsStore.prefs(context).getInt(SettingsStore.KEY_MAX_SUGGESTIONS, -1))
        assertEquals(2L, CredentialStore.all(context).single().frequency)
    }
    
    @Test
    fun snippetsSurviveTheRoundTripAndAnImportKeepsTheOthers() {
        val context = RuntimeEnvironment.getApplication()
        SnippetStore.put(context, "adr", "Main Street 1\nSpringfield", 5L)
        val json = BackupJsonCodec.encode(BackupExporter.export(context))
        SnippetStore.put(context, "ADR", "changed", 6L)
        SnippetStore.put(context, "sig", "Kind regards", 7L)
        
        BackupImporter.import(context, requireNotNull(BackupJsonCodec.decode(json)))
        
        assertEquals(Snippet("adr", "Main Street 1\nSpringfield", 5L, 5L), SnippetStore.find(context, "adr"))
        assertEquals("Kind regards", SnippetStore.find(context, "sig")?.expansion)
        InstalledLanguagesStore.add(context, Language.GERMAN)
        assertTrue(BackupExporter.exportLanguage(context, Language.GERMAN).snippets.isEmpty())
    }
    
    @Test
    fun aVersion3FileWithoutSnippetsLeavesThemAlone() {
        val context = RuntimeEnvironment.getApplication()
        SnippetStore.put(context, "adr", "Main Street 1", 5L)
        val bundle = BackupJsonCodec.decode("""{"formatVersion":3,"settings":{},"credentials":[],"languages":{}}""")
        
        assertFalse(BackupImporter.import(context, requireNotNull(bundle)).formatTooNew)
        assertEquals(1, SnippetStore.all(context).size)
    }
    
    @Test
    fun spellingsOfWordPairsSurviveTheExportImportRoundTrip() {
        val context = RuntimeEnvironment.getApplication()
        InstalledLanguagesStore.add(context, Language.GERMAN)
        val germanStore = SqliteDictionaryStore(context, DictionaryLoader.databaseName(Language.GERMAN))
        // D-723
        germanStore.learnContext("Republic", "Trade", "bei", SpellingEvidence.TYPED)
        germanStore.learnContext("haus", "das", null)
        val json = BackupJsonCodec.encode(BackupExporter.export(context))
        repeat(2) { germanStore.unlearnContext("Republic", "Trade", "bei") }
        assertEquals(null, germanStore.spellingAfter("bei", "Trade", "republic"))
        
        BackupImporter.import(context, requireNotNull(BackupJsonCodec.decode(json)))
        
        assertEquals("Republic", germanStore.spellingAfter(null, "Trade", "republic"))
        assertEquals("Republic", germanStore.trigramWithTimestamp("bei", "Trade", "republic")?.spelling)
        assertEquals(null, germanStore.spellingAfter(null, "das", "haus"))
    }
    
    @Test
    fun theCasingBlacklistSurvivesTheExportImportRoundTripOnTheExactSurface() {
        val context = RuntimeEnvironment.getApplication()
        InstalledLanguagesStore.add(context, Language.GERMAN)
        val germanStore = SqliteDictionaryStore(context, DictionaryLoader.databaseName(Language.GERMAN))
        // D-606: the exact rejected surface (capitalized) - the round trip must preserve it byte-for-byte,
        // provenance included.
        germanStore.blacklistCasing("Fröhlich", BlacklistOrigin.CAPS_REJECT, 555L)
        
        val bundle = BackupExporter.export(context)
        val roundTripped = BackupJsonCodec.decode(BackupJsonCodec.encode(bundle))
        requireNotNull(roundTripped)
        BackupImporter.import(context, roundTripped)
        
        assertTrue(germanStore.isCasingBlacklisted("Fröhlich"))
        assertFalse(germanStore.isCasingBlacklisted("fröhlich"))
        assertFalse(germanStore.isBlacklisted("fröhlich"))
        val entry = germanStore.userCasingBlacklistEntries().single()
        assertEquals("Fröhlich", entry.word)
        assertEquals(BlacklistOrigin.CAPS_REJECT, entry.origin)
        assertEquals(555L, entry.addedAtMillis)
    }
    
    @Test
    fun anImportedCasingEntryWithoutProvenanceBecomesABackupImport() {
        val context = RuntimeEnvironment.getApplication()
        InstalledLanguagesStore.add(context, Language.GERMAN)
        val germanStore = SqliteDictionaryStore(context, DictionaryLoader.databaseName(Language.GERMAN))
        val bundle = BackupBundle(
            formatVersion = BackupBundle.CURRENT_FORMAT_VERSION,
            appVersionName = "0.9.2",
            exportedAtEpochMillis = 0L,
            settings = emptyMap(),
            credentials = emptyList(),
            languages = mapOf(
                Language.GERMAN to LanguageSection(
                    learnedWords = emptyList(),
                    learnedBigrams = emptyList(),
                    learnedTrigrams = emptyList(),
                    blacklist = emptyList(),
                    pendingBlacklist = emptyList(),
                    // D-606: an UNKNOWN origin (a hand-edited file, or a future forward-compat case)
                    // stamps BACKUP_IMPORT, mirroring the folded blacklist's own rule.
                    casingBlacklist = listOf(BlacklistEntry("Jetzt", BlacklistCategory.USER, BlacklistOrigin.UNKNOWN, 0L))
                )
            )
        )
        
        BackupImporter.import(context, bundle)
        
        val entry = germanStore.userCasingBlacklistEntries().single()
        assertEquals("Jetzt", entry.word)
        assertEquals(BlacklistOrigin.BACKUP_IMPORT, entry.origin)
        assertTrue(germanStore.isCasingBlacklisted("Jetzt"))
    }
    
    @Test
    fun importSkipsALanguageSectionForALanguageNotInstalledOnThisDevice() {
        val context = RuntimeEnvironment.getApplication()
        // Deliberately not installed: InstalledLanguagesStore has nothing added, and Greek is never bundled.
        val bundle = BackupBundle(
            formatVersion = BackupBundle.CURRENT_FORMAT_VERSION,
            appVersionName = "0.9.2",
            exportedAtEpochMillis = 0L,
            settings = emptyMap(),
            credentials = emptyList(),
            languages = mapOf(
                Language.GREEK to LanguageSection(
                    learnedWords = emptyList(),
                    learnedBigrams = emptyList(),
                    learnedTrigrams = emptyList(),
                    blacklist = listOf(BlacklistEntry("κακή", BlacklistCategory.USER, BlacklistOrigin.UNKNOWN, 0L)),
                    pendingBlacklist = emptyList()
                )
            )
        )
        
        val result = BackupImporter.import(context, bundle)
        
        assertEquals(listOf(Language.GREEK), result.skippedLanguages)
        assertTrue(result.importedLanguages.isEmpty())
        assertFalse(result.formatTooNew)
    }
    
    @Test
    fun exportedSettingsFollowTheSettingsScreensOwnDisplayOrderNotAnArbitraryHashOrder() {
        val context = RuntimeEnvironment.getApplication()
        // Deliberately written in reverse-of-screen-order, so a hash-based (or insertion-based) export
        // order would not accidentally happen to match the expected one below.
        val prefs = SettingsStore.prefs(context).edit()
        prefs.putBoolean(SettingsStore.KEY_KEY_HAPTICS, true)
        prefs.putInt(SettingsStore.KEY_SHIFT_EXTRA, 5)
        prefs.putInt(SettingsStore.KEY_MAX_SUGGESTIONS, 6)
        prefs.putBoolean(SettingsStore.KEY_SAVE_CREDENTIALS, false)
        prefs.apply()
        
        val bundle = BackupExporter.export(context)
        
        // D-304: KEY_SAVE_CREDENTIALS precedes KEY_MAX_SUGGESTIONS precedes KEY_SHIFT_EXTRA precedes
        // KEY_KEY_HAPTICS on the settings screen itself - the export must reproduce exactly that relative
        // order for these four keys, regardless of the order they were written above.
        val orderedKeys = bundle.settings.keys.filter {
            it in setOf(SettingsStore.KEY_SAVE_CREDENTIALS, SettingsStore.KEY_MAX_SUGGESTIONS, SettingsStore.KEY_SHIFT_EXTRA, SettingsStore.KEY_KEY_HAPTICS)
        }
        assertEquals(
            listOf(SettingsStore.KEY_SAVE_CREDENTIALS, SettingsStore.KEY_MAX_SUGGESTIONS, SettingsStore.KEY_SHIFT_EXTRA, SettingsStore.KEY_KEY_HAPTICS),
            orderedKeys
        )
    }
    
    @Test
    fun exportNeverIncludesAnyExcludedKey() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = SettingsStore.prefs(context).edit()
        SettingsStore.EXPORT_EXCLUDED_KEYS.forEach { key -> prefs.putBoolean(key, true) }
        prefs.apply()
        
        val bundle = BackupExporter.export(context)
        
        SettingsStore.EXPORT_EXCLUDED_KEYS.forEach { key ->
            assertFalse("$key must never be exported", key in bundle.settings)
        }
    }
    
    @Test
    fun importingABundleNeverTouchesTheTargetDevicesOwnValueForAnExcludedKey() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = SettingsStore.prefs(context).edit()
        SettingsStore.EXPORT_EXCLUDED_KEYS.forEach { key -> prefs.putBoolean(key, true) }
        prefs.apply()
        val bundle = BackupBundle(
            formatVersion = BackupBundle.CURRENT_FORMAT_VERSION,
            appVersionName = "0.9.16",
            exportedAtEpochMillis = 0L,
            // Simulates a pre-D-304 export, or a hand-edited file, that still carries these keys - even then,
            // import must not let either override the importing device's own value.
            settings = SettingsStore.EXPORT_EXCLUDED_KEYS.associateWith { false as Any },
            credentials = emptyList(),
            languages = emptyMap()
        )
        
        BackupImporter.import(context, bundle)
        
        SettingsStore.EXPORT_EXCLUDED_KEYS.forEach { key ->
            assertTrue("$key must keep the importing device's own value", SettingsStore.prefs(context).getBoolean(key, false))
        }
    }
    
    @Test
    fun importRefusesABundleWithANewerFormatVersionAndAppliesNothing() {
        val context = RuntimeEnvironment.getApplication()
        SettingsStore.prefs(context).edit().putInt(SettingsStore.KEY_MAX_SUGGESTIONS, 8).apply()
        val bundle = BackupBundle(
            formatVersion = BackupBundle.CURRENT_FORMAT_VERSION + 1,
            appVersionName = "99.0",
            exportedAtEpochMillis = 0L,
            settings = mapOf<String, Any>(SettingsStore.KEY_MAX_SUGGESTIONS to 6),
            credentials = listOf(CredentialEntry("later@example.com", LoginFieldKind.EMAIL, 1L)),
            languages = emptyMap()
        )
        
        val result = BackupImporter.import(context, bundle)
        
        assertTrue(result.formatTooNew)
        assertTrue(result.importedLanguages.isEmpty())
        assertTrue(result.skippedLanguages.isEmpty())
        assertEquals(8, SettingsStore.prefs(context).getInt(SettingsStore.KEY_MAX_SUGGESTIONS, -1))
        assertTrue(CredentialStore.isEmpty(context))
    }
    
    @Test
    fun importingAnOldBackupTranslatesTheLegacyBooleansOverTheDevicesStoredModes() {
        val context = RuntimeEnvironment.getApplication()
        SettingsStore.prefs(context).edit()
            .putString(SettingsStore.KEY_APOSTROPHE_KEY_MODE, "english_only")
            .putString(SettingsStore.KEY_COMBINED_KEY_MODE, "symbol")
            .apply()
        val bundle = BackupBundle(
            formatVersion = BackupBundle.CURRENT_FORMAT_VERSION,
            appVersionName = "1.4.0",
            exportedAtEpochMillis = 0L,
            settings = mapOf<String, Any>(SettingsStore.KEY_LEGACY_APOSTROPHE_KEY to true, SettingsStore.KEY_SYMBOL_KEY to false),
            credentials = emptyList(),
            languages = emptyMap()
        )
        
        BackupImporter.import(context, bundle)
        
        val prefs = SettingsStore.prefs(context)
        assertEquals("all", prefs.getString(SettingsStore.KEY_APOSTROPHE_KEY_MODE, null))
        assertEquals("off", prefs.getString(SettingsStore.KEY_COMBINED_KEY_MODE, null))
        assertFalse(prefs.contains(SettingsStore.KEY_LEGACY_APOSTROPHE_KEY))
        assertFalse(prefs.contains(SettingsStore.KEY_SYMBOL_KEY))
    }
    
    @Test
    fun importingAnOldBackupStillCarryingTheRemovedSpaceWeightKeyImportsWithoutError() {
        val context = RuntimeEnvironment.getApplication()
        val bundle = BackupBundle(
            formatVersion = BackupBundle.CURRENT_FORMAT_VERSION,
            appVersionName = "1.4.40",
            exportedAtEpochMillis = 0L,
            // D-638: a pre-D-638 export can still carry the removed slider's key. The documented
            // unknown-key fallthrough applies - no migration construct, by decision: the import
            // writes the integer verbatim into the prefs (where exportableSettings' own
            // any-other-key fallback carries it along on later exports), and nothing reads it
            // anymore - the keyboard's space weight stays the pinned SPACE_WEIGHT (3.2) constant.
            // The key is a literal on purpose: nothing in main code may reference it.
            settings = mapOf<String, Any>("c01_space_weight" to 250),
            credentials = emptyList(),
            languages = emptyMap()
        )
        
        BackupImporter.import(context, bundle)
        
        assertEquals(250, SettingsStore.prefs(context).getInt("c01_space_weight", -1))
        assertEquals(KeyProportions.DEFAULT, SettingsStore.load(context).keyProportions)
    }
    
    @Test
    fun aModeKeyInTheBackupWinsOverItsLegacyBoolean() {
        val translated = SettingsStore.translateLegacySettings(
            mapOf(SettingsStore.KEY_LEGACY_APOSTROPHE_KEY to true, SettingsStore.KEY_APOSTROPHE_KEY_MODE to "never")
        )
        assertEquals(mapOf<String, Any>(SettingsStore.KEY_APOSTROPHE_KEY_MODE to "never"), translated)
    }
}
