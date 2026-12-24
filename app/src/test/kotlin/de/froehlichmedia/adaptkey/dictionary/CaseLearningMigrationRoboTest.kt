// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Robolectric pins for [CaseLearningMigration], D-646's store actions behind the retroactive
 * double-shift case change: the atomic recase of a learned entry (frequency, tags, lemma and the
 * fold-keyed bigram/trigram rows carried, the D-639 `user_edited` stamp set), the direct-learn
 * override on a bundled word (Nutzer-Call 2026-12-10: "Direkt lernen"), the reverse move deleting
 * the override, and the documented no-op halves (no store evidence, the row already carrying the
 * new casing, the word-level blacklist's veto). The purge-survival pins replay the D-639 sweep
 * against a bundled row shipped in the migration's exact new spelling - the stamp is the only
 * thing standing between the deliberate casing and that deletion.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CaseLearningMigrationRoboTest {
    
    private fun store(name: String): SqliteDictionaryStore {
        return SqliteDictionaryStore(RuntimeEnvironment.getApplication(), name)
    }
    
    @Test
    fun recaseMigratesTheLearnedEntryCarryingFrequencyAndNgramsAndStampsUserEdited() {
        val store = store("d646-recase.db")
        store.learn("msci", "mein", seedFrequency = 2L)
        store.learn("msci", "ganz", "der")
        assertEquals(3L, store.learnedFrequencyOf("msci")!!.frequency)
        
        val outcome = CaseLearningMigration.migrate(store, "msci", "MSCI")
        
        assertEquals(CaseLearningMigration.Outcome.RECASED, outcome)
        // The fold-keyed reads see the recast surface; the unigram keeps its accumulated frequency.
        assertEquals("MSCI", store.learnedCasingOf("msci"))
        assertEquals(3L, store.learnedFrequencyOf("msci")!!.frequency)
        // The bigram/trigram rows stay put (fold keys) and resolve the NEW surface on read.
        assertEquals(1L, store.learnedBigramFrequency("mein", "msci"))
        assertEquals("MSCI", store.nextWords("mein", 5).first())
        assertEquals(1L, store.trigramFrequency("der", "ganz", "msci"))
        assertEquals("MSCI", store.nextWordsTrigram("der", "ganz", 5).first())
        // D-639: the stamp survives the row when a pack update ships the new spelling exactly, but with other categories (D-691).
        store.putWord(WordEntry("MSCI", 50L, setOf(PartOfSpeech.NOUN)))
        assertTrue(store.purgeLearnedCoveredByBundled().isEmpty())
        store.close()
    }
    
    @Test
    fun bundledWordFlipLearnsTheDeliberateOverrideDirectlyWithThePurgeProtection() {
        val store = store("d646-override.db")
        store.putWord(WordEntry("msci", 40L))
        store.learnContext("msci", "mein")
        
        val outcome = CaseLearningMigration.migrate(store, "msci", "Msci")
        
        assertEquals(CaseLearningMigration.Outcome.OVERRIDE_LEARNED, outcome)
        // Nutzer-Call 2026-12-10 ("Direkt lernen"): the override stands in one write, no D-606 chip.
        assertEquals("Msci", store.learnedCasingOf("Msci"))
        assertEquals(1L, store.learnedFrequencyOf("Msci")!!.frequency)
        // The word's existing fold-keyed n-grams are untouched and resolve the new surface.
        assertEquals(1L, store.learnedBigramFrequency("mein", "msci"))
        assertEquals("Msci", store.nextWords("mein", 5).first())
        // D-639: the override row carries the same future-pack-update protection as the recase.
        store.putWord(WordEntry("Msci", 60L, setOf(PartOfSpeech.NOUN)))
        assertTrue(store.purgeLearnedCoveredByBundled().isEmpty())
        store.close()
    }
    
    @Test
    fun theReverseMoveDeletesTheOverrideAndLetsTheNgramsFallBackToTheBundledSurface() {
        val store = store("d646-reverse.db")
        store.putWord(WordEntry("msci", 40L))
        store.learn("Msci", "mein")
        
        val outcome = CaseLearningMigration.migrate(store, "Msci", "msci")
        
        assertEquals(CaseLearningMigration.Outcome.OVERRIDE_DELETED, outcome)
        assertNull(store.learnedCasingOf("msci"))
        // Deliberately no blacklist entry - a conscious take-back is not a rejection (plan §2.2).
        assertNull(store.blacklistEntry("msci"))
        // The bigram keeps its count and falls back to the bundled surface (the D-639 fallback).
        assertEquals(1L, store.learnedBigramFrequency("mein", "msci"))
        assertEquals("msci", store.nextWords("mein", 5).first())
        store.close()
    }
    
    @Test
    fun aWordWithNoStoreEvidenceLearnsNothing() {
        val store = store("d646-nothing.db")
        
        val outcome = CaseLearningMigration.migrate(store, "zzq", "Zzq")
        
        // Branch 4 of the plan: no learning base, nothing to migrate - the flip still changes the
        // text, but the store is deliberately untouched.
        assertEquals(CaseLearningMigration.Outcome.NOTHING, outcome)
        assertNull(store.learnedCasingOf("Zzq"))
        store.close()
    }
    
    @Test
    fun aFlipBackToTheRowAlreadyStoredCasingWritesNothing() {
        val store = store("d646-already.db")
        store.learn("msci", "mein")
        val before = store.learnedFrequencyOf("msci")!!
        
        val outcome = CaseLearningMigration.migrate(store, "MSCI", "msci")
        
        // The committed text was capitalised, the learned entry already spells the flip's target
        // exactly - a recase to the same surface would only churn last_touched, so nothing runs.
        assertEquals(CaseLearningMigration.Outcome.NOTHING, outcome)
        assertEquals("msci", store.learnedCasingOf("msci"))
        assertEquals(before, store.learnedFrequencyOf("msci"))
        store.close()
    }
    
    @Test
    fun aWordLevelBlacklistedWordSkipsTheOverrideLearn() {
        val store = store("d646-blacklist.db")
        store.putWord(WordEntry("msci", 40L))
        store.blacklist("msci", BlacklistCategory.USER)
        
        val outcome = CaseLearningMigration.migrate(store, "msci", "Msci")
        
        // A word the user permanently rejected is never re-learned by any path; the hand flip is
        // not promoted above that decision (the text change still works, nothing is learned).
        assertEquals(CaseLearningMigration.Outcome.NOTHING, outcome)
        assertNull(store.learnedCasingOf("Msci"))
        store.close()
    }
}
