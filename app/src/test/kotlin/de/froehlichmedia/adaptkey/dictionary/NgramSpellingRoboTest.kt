// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import android.database.sqlite.SQLiteDatabase
import de.froehlichmedia.adaptkey.dictionary.SpellingEvidence.DECIDED
import de.froehlichmedia.adaptkey.dictionary.SpellingEvidence.NONE
import de.froehlichmedia.adaptkey.dictionary.SpellingEvidence.TYPED
import de.froehlichmedia.adaptkey.suggestion.Umlaut
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** D-723: bigrams and trigrams keep the user's spelling, in both stores alike, and the suggestions follow it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NgramSpellingRoboTest {
    
    private fun inBothStores(name: String, test: (DictionaryStore) -> Unit) {
        test(InMemoryDictionaryStore())
        SqliteDictionaryStore(RuntimeEnvironment.getApplication(), "spelling-$name.db").use(test)
    }
    
    private fun provider(store: DictionaryStore) = DictionarySuggestionProvider(store, diacriticFolding = Umlaut)
    
    @Test
    fun `a word no dictionary knows takes its spelling from the first time on`() = inBothStores("first") { store ->
        store.learnContext("Republic", "Trade", "bei", TYPED)
        assertEquals("Republic", store.spellingAfter(null, "trade", "republic"))
        assertEquals("Republic", store.spellingAfter("bei", "trade", "republic"))
        assertNull(store.spellingAfter(null, "the", "republic"))
    }
    
    @Test
    fun `a different spelling takes over when typed twice`() = inBothStores("twice") { store ->
        store.learnContext("Republic", "Trade", "bei", TYPED)
        store.learnContext("republic", "Trade", "bei", TYPED)
        assertEquals("Republic", store.spellingAfter("bei", "trade", "republic"))
        store.learnContext("Republic", "Trade", "bei", TYPED)
        store.learnContext("republic", "Trade", "bei", TYPED)
        assertEquals("the slip before does not count any more", "Republic", store.spellingAfter("bei", "trade", "republic"))
        store.learnContext("republic", "Trade", "bei", TYPED)
        assertEquals("republic", store.spellingAfter("bei", "trade", "republic"))
        assertEquals("republic", store.spellingAfter(null, "trade", "republic"))
    }
    
    @Test
    fun `a spelling the dictionary does not have needs two times as well`() = inBothStores("stock") { store ->
        store.putWord(WordEntry("grünen", 5000L, setOf(PartOfSpeech.OTHER)))
        store.learnContext("Grünen", "die", null, TYPED)
        assertNull(store.spellingAfter(null, "die", "grünen"))
        store.learnContext("Grünen", "die", null, TYPED)
        assertEquals("Grünen", store.spellingAfter(null, "die", "grünen"))
        store.learnContext("grünen", "einen", null, TYPED)
        assertEquals("grünen", store.spellingAfter(null, "einen", "grünen"))
    }
    
    @Test
    fun `an accepted suggestion neither sets nor changes a spelling`() = inBothStores("none") { store ->
        repeat(3) { store.learnContext("republic", "Trade", null, NONE) }
        assertNull(store.spellingAfter(null, "trade", "republic"))
        store.learnContext("Republic", "Trade", null, TYPED)
        repeat(3) { store.learn("republic", "Trade", null, spelling = NONE) }
        assertEquals("Republic", store.spellingAfter(null, "trade", "republic"))
        assertEquals(7L, store.learnedBigramFrequency("trade", "republic"))
    }
    
    @Test
    fun `a decided spelling holds at once and everywhere after the word`() = inBothStores("decided") { store ->
        store.learnContext("republic", "Trade", "bei", TYPED)
        store.learnContext("republic", "Trade", "mit", TYPED)
        store.learnContext("republic", "the", null, TYPED)
        store.decideSpelling("Republic", "Trade")
        store.decideSpelling("Republic", "unlearned")
        assertEquals("Republic", store.spellingAfter("bei", "trade", "republic"))
        assertEquals("Republic", store.spellingAfter("mit", "trade", "republic"))
        assertEquals("republic", store.spellingAfter(null, "the", "republic"))
        assertEquals(0L, store.learnedBigramFrequency("unlearned", "republic"))
        store.learnContext("REPUBLIC", "Trade", null, DECIDED)
        assertEquals("REPUBLIC", store.spellingAfter(null, "trade", "republic"))
    }
    
    @Test
    fun `taking back an observation drops the spelling it brought up and keeps the other`() = inBothStores("back") { store ->
        store.learnContext("Republic", "Trade", "bei", TYPED)
        store.learnContext("republic", "Trade", "bei", TYPED)
        store.unlearnContext("republic", "Trade", "bei")
        store.learnContext("republic", "Trade", "bei", TYPED)
        assertEquals("Republic", store.spellingAfter("bei", "trade", "republic"))
        repeat(2) { store.unlearnContext("republic", "Trade", "bei") }
        assertNull(store.spellingAfter("bei", "trade", "republic"))
        assertEquals(0L, store.learnedBigramFrequency("trade", "republic"))
    }
    
    @Test
    fun `a rejected spelling does not count`() = inBothStores("rejected") { store ->
        store.learnContext("Republic", "Trade", null, TYPED)
        store.blacklistCasing("Republic", BlacklistOrigin.CAPS_REJECT, 1L)
        assertNull(store.spellingAfter(null, "trade", "republic"))
    }
    
    @Test
    fun `suggestions follow the spelling, predicted as well as typed`() = inBothStores("suggestions") { store ->
        store.putWord(WordEntry("grünen", 5000L, setOf(PartOfSpeech.OTHER)))
        store.putBigram("die", "grünen", 900L)
        repeat(2) { store.learnContext("Grünen", "die", null, TYPED) }
        val provider = provider(store)
        assertEquals("Grünen", provider.nextWordSuggestions("die", null).single().word)
        // "die" is a word without pinned continuations.
        val typed = provider.suggestionsFor("gr", "die").single()
        assertEquals("Grünen", typed.word)
        assertTrue(typed.isSpelled)
        assertFalse(typed.pinned)
        assertEquals("grünen", provider.suggestionsFor("gr", "einen").single().word)
        assertEquals("the incognito field sees the dictionary only", "grünen", provider.nextWordSuggestions("die", null, bundledOnly = true).single().word)
    }
    
    @Test
    fun `an older database gets the columns and keeps its word pairs`() {
        val context = RuntimeEnvironment.getApplication()
        SqliteDictionaryStore(context, "spelling-old.db").use { it.learnContext("Republic", "Trade", "bei", TYPED) }
        SQLiteDatabase.openDatabase(context.getDatabasePath("spelling-old.db").path, null, SQLiteDatabase.OPEN_READWRITE).use { old ->
            old.execSQL("DROP TABLE learned_bigrams")
            old.execSQL("DROP TABLE learned_trigrams")
            old.execSQL("CREATE TABLE learned_bigrams (prevkey TEXT NOT NULL, wkey TEXT NOT NULL, count INTEGER NOT NULL, last_touched INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (prevkey, wkey))")
            old.execSQL("CREATE TABLE learned_trigrams (w1key TEXT NOT NULL, w2key TEXT NOT NULL, wkey TEXT NOT NULL, count INTEGER NOT NULL, last_touched INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (w1key, w2key, wkey))")
            old.execSQL("INSERT INTO learned_bigrams VALUES ('trade', 'republic', 7, 1)")
            old.execSQL("INSERT INTO learned_trigrams VALUES ('bei', 'trade', 'republic', 5, 1)")
        }
        SqliteDictionaryStore(context, "spelling-old.db").use { store ->
            assertEquals(LearnedNgram(7L, 1L), store.learnedBigramWithTimestamp("trade", "republic"))
            assertEquals(LearnedNgram(5L, 1L), store.trigramWithTimestamp("bei", "trade", "republic"))
            store.learnContext("Republic", "Trade", "bei", TYPED)
            assertEquals("Republic", store.spellingAfter("bei", "trade", "republic"))
            assertEquals(8L, store.learnedBigramFrequency("trade", "republic"))
        }
    }
    
    @Test
    fun `export, restore and the editor carry the spelling`() {
        val context = RuntimeEnvironment.getApplication()
        SqliteDictionaryStore(context, "spelling-editor.db").use { store ->
            store.restoreLearnedBigram("trade", "republic", 3L, "Republic")
            store.restoreLearnedTrigram("bei", "trade", "republic", 2L, "Republic")
            store.restoreLearnedBigram("trade", "republic", 3L, "REPUBLIC")
            assertEquals(DictionaryAssetParser.Bigram("trade", "republic", 6L, "Republic"), store.learnedBigramEntries().single())
            assertEquals(TrigramEntry("bei", "trade", "republic", 2L, "Republic"), store.learnedTrigramEntries().single())
            store.learnContext("republic", "the", null, TYPED)
            store.recaseSpellings("Republic", "RePublic")
            assertEquals("RePublic", store.spellingAfter("bei", "trade", "republic"))
            assertEquals("republic", store.spellingAfter(null, "the", "republic"))
        }
    }
}
