// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import android.content.Context
import de.froehlichmedia.adaptkey.language.InstalledLanguagesStore
import de.froehlichmedia.adaptkey.language.Language
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * D-688, Robolectric (real SQLite and SharedPreferences): the stored form layer, the data level of a pack from its import to
 * the reseed, and that personal data survives all of it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WordFormsRoboTest {
    
    private val context: Context = RuntimeEnvironment.getApplication()
    
    private fun lemmas(store: DictionaryStore, word: String): List<String> =
        (store.readingsOf(word) as WordFormsResult.Found).forms.map { it.lexeme.lemma }.sorted()
    
    /** Imports a German pack the way the language settings do; [knownLevel] plays an older app. */
    private fun importPack(version: Int, dataLevel: Int?, forms: String?, knownLevel: Int = LanguagePackDataLevel.SUPPORTED): Boolean {
        val archive = File(context.cacheDir, "pack.zip")
        ZipOutputStream(archive.outputStream()).use { zip ->
            val entries = linkedMapOf(
                "dict.tsv" to "Junge\t100\tNOUN\nTag\t50\tNOUN\n",
                "version.txt" to listOfNotNull(version, "de", dataLevel).joinToString("\n")
            )
            if (forms != null) {
                entries["forms.tsv"] = forms
            }
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
        val header = LanguagePackInstaller.readHeader(archive, Language.GERMAN)
        val installed = Language.GERMAN in InstalledLanguagesStore.load(context)
        val check = LanguagePackInstaller.compareVersions(
            header.version,
            if (installed) InstalledLanguagesStore.installedVersion(context, Language.GERMAN) else null,
            header.dataLevel,
            InstalledLanguagesStore.installedDataLevel(context, Language.GERMAN)
        )
        if (check != LanguagePackInstaller.VersionCheck.INSTALL) {
            return false
        }
        LanguagePackInstaller.install(archive, LanguagePackStorage.packDir(context), Language.GERMAN)
        InstalledLanguagesStore.add(context, Language.GERMAN, header.version, minOf(header.dataLevel, knownLevel))
        if (knownLevel < LanguagePackDataLevel.WORD_FORMS) {
            // An older app does not extract the file at all.
            LanguagePackStorage.formsFile(context, Language.GERMAN).delete()
        }
        return true
    }
    
    private fun <T> withGerman(block: (SqliteDictionaryStore) -> T): T {
        val stores = DictionaryLoader.loadStores(context)
        try {
            return block(stores.getValue(Language.GERMAN))
        } finally {
            stores.values.forEach { it.close() }
        }
    }
    
    @Test
    fun theStoredLayerAnswersLikeTheInMemoryOne() {
        val store = SqliteDictionaryStore(context, "forms.db")
        val reference = InMemoryDictionaryStore().apply { importForms(WordFormsTest.SAMPLE.reader()) }
        assertEquals(WordFormsResult.NoData, store.readingsOf("Junge"))
        
        store.importForms(WordFormsTest.SAMPLE.reader(), 2)
        
        listOf("junge", "Jungen", "gemacht", "war", "Tags", "дома", "gibtsnicht").forEach { word ->
            assertEquals(readable(reference.readingsOf(word)), readable(store.readingsOf(word)))
            listOf("SG", "PL", "GEN").forEach { feature ->
                assertEquals(readable(reference.forms(word, setOf(feature))), readable(store.forms(word, setOf(feature))))
            }
        }
        listOf(1, 100).forEach { limit -> assertEquals(reference.lexemes("N", limit), store.lexemes("N", limit)) }
        assertEquals("Junge", store.lexemes("N", 1).single().lemma)
        store.close()
    }
    
    @Test
    fun learnedWordsAreLinkedThroughTheirFamily() {
        val store = SqliteDictionaryStore(context, "learned.db")
        store.importForms(WordFormsTest.SAMPLE.reader(), 100)
        listOf("war", "sein", "jünger", "jung", "Junge").forEach { store.learn(it, null) }
        assertEquals(listOf("sein", null, "jung", null, null), listOf("war", "sein", "jünger", "jung", "Junge").map { store.entryOf(it)?.lemma })
        store.close()
    }
    
    private fun readable(result: WordFormsResult): Any =
        if (result is WordFormsResult.Found) result.forms.toSet() else result
    
    @Test
    fun aFailedImportLeavesNoHalfLayerAndAnotherInstanceSeesTheNextOne() {
        val store = SqliteDictionaryStore(context, "broken.db")
        val other = SqliteDictionaryStore(context, "broken.db")
        store.importForms(WordFormsTest.SAMPLE.reader(), 2)
        assertEquals(listOf("Junge", "jung"), lemmas(other, "junge"))
        
        assertThrows(IOException::class.java) { store.importForms((WordFormsTest.SAMPLE + "X\n").reader(), 1) }
        assertEquals(WordFormsResult.NoData, store.readingsOf("junge"))
        assertEquals(WordFormsResult.NoData, other.readingsOf("junge"))
        
        store.importForms(WordFormsTest.SAMPLE.reader(), 100)
        assertEquals(listOf("Junge", "jung"), lemmas(other, "junge"))
        store.close()
        other.close()
    }
    
    @Test
    fun aPackAnOlderAppImportedIsCompletedWithTheSameVersion() {
        assertTrue(importPack(66, 2, WordFormsTest.SAMPLE, knownLevel = LanguagePackDataLevel.BASIC))
        withGerman { store ->
            store.learn("Adaptkey", null)
            assertEquals(WordFormsResult.NoData, store.readingsOf("Junge"))
        }
        
        assertTrue("same version, but more data", importPack(66, 2, WordFormsTest.SAMPLE))
        withGerman { store ->
            assertEquals(listOf("Junge", "jung"), lemmas(store, "Junge"))
            assertTrue(store.isKnownWord("Adaptkey"))
        }
        assertFalse("now it is complete", importPack(66, 2, WordFormsTest.SAMPLE))
    }
    
    @Test
    fun anOlderVersionIsRefusedEvenWithMoreData() {
        assertTrue(importPack(67, null, null))
        assertFalse(importPack(66, 2, WordFormsTest.SAMPLE))
    }
    
    @Test
    fun aNewerPackWithoutWordFormsRemovesTheOldOnes() {
        assertTrue(importPack(66, 2, WordFormsTest.SAMPLE))
        withGerman { assertEquals(listOf("Junge", "jung"), lemmas(it, "Junge")) }
        
        assertTrue(importPack(67, null, null))
        assertFalse(LanguagePackStorage.formsFile(context, Language.GERMAN).exists())
        withGerman { assertEquals(WordFormsResult.NoData, it.readingsOf("Junge")) }
    }
    
    @Test
    fun unusableWordFormsDoNotCostTheDictionary() {
        assertTrue(importPack(66, 2, "garbage"))
        withGerman { store ->
            assertTrue(store.isKnownWord("Junge"))
            assertEquals(WordFormsResult.NoData, store.readingsOf("Junge"))
        }
    }
    
    @Test
    fun aDatabaseUpgradeKeepsEverythingPersonal() {
        val store = SqliteDictionaryStore(context, "upgrade.db")
        store.putWord(WordEntry("Haus", 10L))
        store.importForms(WordFormsTest.SAMPLE.reader(), 100)
        store.learn("Adaptkey", "das", "ist")
        store.markLearnedUserEdited("Adaptkey")
        store.blacklist("Quatsch", BlacklistCategory.USER, BlacklistOrigin.UNKNOWN, 1L)
        store.blacklistCasing("Fröhlich", BlacklistOrigin.UNKNOWN, 1L)
        store.markPendingBlacklist("Vielleicht", 5L)
        
        // SQLiteOpenHelper always calls onUpgrade inside a transaction.
        val database = store.writableDatabase
        database.beginTransaction()
        store.onUpgrade(database, 1, 2)
        database.setTransactionSuccessful()
        database.endTransaction()
        store.close()
        
        val reopened = SqliteDictionaryStore(context, "upgrade.db")
        assertTrue("the stock part is empty and gets seeded again", reopened.isEmpty())
        assertEquals(WordFormsResult.NoData, reopened.readingsOf("Junge"))
        assertEquals(listOf("Adaptkey"), reopened.learnedWords().map { it.word })
        assertEquals(1L, reopened.learnedBigramFrequency("das", "Adaptkey"))
        assertEquals(1L, reopened.trigramFrequency("ist", "das", "Adaptkey"))
        assertTrue(reopened.isBlacklisted("Quatsch"))
        assertTrue(reopened.isCasingBlacklisted("Fröhlich"))
        assertEquals(5L, reopened.pendingBlacklistedSince("Vielleicht"))
        reopened.close()
    }
    
    @Test
    fun theDismissalOfAnOldOfferDoesNotHideMoreCompleteData() {
        val entry = LanguagePackCatalog.entryFor(Language.GERMAN)!!
        val complete = entry.copy(dataLevel = LanguagePackDataLevel.WORD_FORMS)
        fun offered(installedLevel: Int, dismissedLevel: Int, dismissedVersion: Int = entry.version) =
            LanguagePackCatalog.isUpdate(complete, entry.version, dismissedVersion, installedLevel, dismissedLevel)
        
        assertTrue(offered(LanguagePackDataLevel.BASIC, LanguagePackDataLevel.BASIC))
        assertTrue(offered(LanguagePackDataLevel.BASIC, LanguagePackDataLevel.BASIC, dismissedVersion = 0))
        assertFalse(offered(LanguagePackDataLevel.BASIC, LanguagePackDataLevel.WORD_FORMS))
        assertFalse(offered(LanguagePackDataLevel.WORD_FORMS, LanguagePackDataLevel.BASIC, dismissedVersion = 0))
        val basic = entry.copy(dataLevel = LanguagePackDataLevel.BASIC)
        assertFalse(LanguagePackCatalog.isUpdate(basic, entry.version, 0, LanguagePackDataLevel.BASIC, LanguagePackDataLevel.BASIC))
    }
    
    @Test
    fun removingALanguageForgetsItsDataLevel() {
        InstalledLanguagesStore.add(context, Language.GERMAN, 66, LanguagePackDataLevel.WORD_FORMS)
        InstalledLanguagesStore.suppressCatalogVersion(context, Language.GERMAN, 70, LanguagePackDataLevel.WORD_FORMS)
        InstalledLanguagesStore.remove(context, Language.GERMAN)
        assertEquals(LanguagePackDataLevel.BASIC, InstalledLanguagesStore.installedDataLevel(context, Language.GERMAN))
        assertEquals(LanguagePackDataLevel.BASIC, InstalledLanguagesStore.suppressedCatalogDataLevel(context, Language.GERMAN))
    }
}
