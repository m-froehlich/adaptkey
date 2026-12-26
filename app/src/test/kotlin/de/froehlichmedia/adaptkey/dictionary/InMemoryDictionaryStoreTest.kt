// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for the in-memory dictionary store (and, by proxy, the store contract).
 */
class InMemoryDictionaryStoreTest {
    
    private val store = InMemoryDictionaryStore()
    
    @Test
    fun `putWord stores frequency and part-of-speech case-insensitively`() {
        store.putWord(WordEntry("Haus", 5L, setOf(PartOfSpeech.NOUN)))
        
        assertTrue(store.isKnownWord("haus"))
        assertEquals(5L, store.frequencyOf("HAUS"))
        assertEquals(setOf(PartOfSpeech.NOUN), store.partsOfSpeech("haus"))
    }
    
    @Test
    fun `learn creates an unknown word with frequency one`() {
        store.learn("neu", null)
        assertEquals(1L, store.frequencyOf("neu"))
    }
    
    @Test
    fun `D-388 learn seeds a brand new word with the given seedFrequency instead of one`() {
        store.learn("kwp", null, seedFrequency = 4L)
        assertEquals(4L, store.frequencyOf("kwp"))
    }
    
    @Test
    fun `D-388 learn ignores seedFrequency when reinforcing an already-learned word`() {
        store.learn("neu", null)
        store.learn("neu", null, seedFrequency = 99L)
        assertEquals(2L, store.frequencyOf("neu"))
    }
    
    @Test
    fun `learn increments an existing word and its bigram`() {
        store.putWord(WordEntry("hund", 3L))
        store.learn("hund", "der")
        store.learn("hund", "der")
        
        assertEquals(5L, store.frequencyOf("hund"))
        assertEquals(2L, store.bigramFrequency("der", "hund"))
    }
    
    @Test
    fun `unlearn reverses a learn that created a brand new word`() {
        store.learn("neu", "ganz")
        store.unlearn("neu", "ganz")
        
        assertFalse(store.isKnownWord("neu"))
        assertEquals(0L, store.bigramFrequency("ganz", "neu"))
    }
    
    @Test
    fun `unlearn reverses a learn that reinforced an already-known word`() {
        store.putWord(WordEntry("hund", 3L))
        store.learn("hund", "der")
        store.unlearn("hund", "der")
        
        assertTrue(store.isKnownWord("hund"))
        assertEquals(3L, store.frequencyOf("hund"))
        assertEquals(0L, store.bigramFrequency("der", "hund"))
    }
    
    @Test
    fun `unlearn on an unknown word is a harmless no-op`() {
        store.unlearn("nie-gelernt", "kontext")
        
        assertFalse(store.isKnownWord("nie-gelernt"))
    }
    
    @Test
    fun `unigramsByPrefix returns case-insensitive prefix matches sorted by descending frequency`() {
        store.putWord(WordEntry("Haus", 5L))
        store.putWord(WordEntry("Hund", 9L))
        store.putWord(WordEntry("Auto", 100L))
        
        val words = store.unigramsByPrefix("h", 10).map { it.word }
        assertEquals(listOf("Hund", "Haus"), words)
    }
    
    @Test
    fun `unigramsByPrefix honours the limit`() {
        store.putWord(WordEntry("ha", 1L))
        store.putWord(WordEntry("hb", 2L))
        store.putWord(WordEntry("hc", 3L))
        
        assertEquals(2, store.unigramsByPrefix("h", 2).size)
    }
    
    @Test
    fun `bigramFrequency defaults to zero`() {
        assertEquals(0L, store.bigramFrequency("der", "hund"))
    }
    
    @Test
    fun `D-365 learnedBigramFrequency defaults to zero`() {
        assertEquals(0L, store.learnedBigramFrequency("der", "hund"))
    }
    
    @Test
    fun `D-365 learnedBigramFrequency reports only the learned share, not the bundled one`() {
        store.putWord(WordEntry("hund", 3L))
        store.putBigram("der", "hund", 40L)
        store.learn("hund", "der")
        store.learn("hund", "der")
        
        assertEquals(42L, store.bigramFrequency("der", "hund"))
        assertEquals(2L, store.learnedBigramFrequency("der", "hund"))
    }
    
    @Test
    fun `D-429 learnedBigramWithTimestamp defaults to null`() {
        assertNull(store.learnedBigramWithTimestamp("der", "hund"))
    }
    
    @Test
    fun `D-429 learnedBigramWithTimestamp reports the count and last-touched timestamp`() {
        val now = 42_000L
        val touchStore = InMemoryDictionaryStore(clock = { now })
        touchStore.putWord(WordEntry("hund", 3L))
        touchStore.learn("hund", "der")
        
        val bigram = touchStore.learnedBigramWithTimestamp("der", "hund")
        assertEquals(1L, bigram?.count)
        assertEquals(now, bigram?.lastTouched)
    }
    
    @Test
    fun `D-429 unlearn updates the bigram's last-touched timestamp on a decrement, and removes it once forgotten`() {
        var now = 1_000L
        val touchStore = InMemoryDictionaryStore(clock = { now })
        touchStore.putWord(WordEntry("hund", 3L))
        touchStore.learn("hund", "der")
        touchStore.learn("hund", "der")
        now = 5_000L
        touchStore.unlearn("hund", "der")
        
        val bigram = touchStore.learnedBigramWithTimestamp("der", "hund")
        assertEquals(1L, bigram?.count)
        assertEquals(5_000L, bigram?.lastTouched)
        
        now = 9_000L
        touchStore.unlearn("hund", "der")
        assertNull(touchStore.learnedBigramWithTimestamp("der", "hund"))
    }
    
    @Test
    fun `nextWords returns canonical-case successors ordered by count - D-43`() {
        store.putWord(WordEntry("Hund", 10L))
        store.putWord(WordEntry("Hut", 10L))
        store.putBigram("der", "hund", 40L)
        store.putBigram("der", "hut", 5L)
        // A different context that must not leak into "der".
        store.putBigram("dere", "hut", 99L)
        
        assertEquals(listOf("Hund", "Hut"), store.nextWords("der", 10))
        assertEquals(listOf("Hund"), store.nextWords("der", 1))
        assertEquals(emptyList<String>(), store.nextWords("der", 0))
        assertEquals(emptyList<String>(), store.nextWords("", 10))
    }
    
    @Test
    fun `D-438 a learned continuation is never crowded out by many higher-frequency bundled ones`() {
        // The exact reported shape: "vielen" has plenty of real, high-frequency bundled Wikipedia
        // continuations (none of them "dank" - a corpus register gap, not a bug) - a personal "dank" learned
        // from repeated typing must still surface even though its own raw count is far lower than any of them.
        store.putWord(WordEntry("Dank", 50L))
        for (i in 1..12) {
            val word = "Folger$i"
            store.putWord(WordEntry(word, 100L))
            store.putBigram("vielen", word.lowercase(), (500L - i))
        }
        store.learn("Dank", "vielen")
        
        assertTrue(store.nextWords("vielen", 12).contains("Dank"))
    }
    
    @Test
    fun `D-438 the bundled-only remainder still fills the leftover slots around a kept learned entry`() {
        store.putWord(WordEntry("Dank", 50L))
        for (i in 1..5) {
            val word = "Folger$i"
            store.putWord(WordEntry(word, 100L))
            store.putBigram("vielen", word.lowercase(), (100L - i))
        }
        store.learn("Dank", "vielen")
        
        val result = store.nextWords("vielen", 3)
        assertEquals(3, result.size)
        assertTrue(result.contains("Dank"))
    }
    
    @Test
    fun `learn with two-word context records a trigram alongside the bigram - D-246`() {
        store.putWord(WordEntry("Nachbar", 3L))
        store.learn("Nachbar", "der", "ist")
        store.learn("Nachbar", "der", "ist")
        
        assertEquals(2L, store.trigramFrequency("ist", "der", "Nachbar"))
        assertEquals(2L, store.bigramFrequency("der", "Nachbar"))
    }
    
    @Test
    fun `learnedFollowers tells only what the user has written - D-694`() {
        store.putWord(WordEntry("Nachbar", 3L))
        store.putBigram("der", "Hund", 50L)
        store.learn("Nachbar", "der", "ist")
        store.learn("Nachbar", "der", "mit")
        store.learnContext("tag", "der", "ist")
        
        assertEquals(listOf("Nachbar", "tag"), store.learnedFollowers(null, "Der", 10))
        assertEquals(listOf("Nachbar"), store.learnedFollowers(null, "der", 1))
        assertEquals(setOf("Nachbar", "tag"), store.learnedFollowers("ist", "der", 10).toSet())
        assertEquals(listOf("Nachbar"), store.learnedFollowers("mit", "der", 10))
        assertEquals(emptyList<String>(), store.learnedFollowers("von", "der", 10))
    }
    
    @Test
    fun `learn without previousPreviousWord records no trigram - D-246`() {
        store.learn("Nachbar", "der")
        
        assertEquals(0L, store.trigramFrequency("ist", "der", "Nachbar"))
        assertEquals(1L, store.bigramFrequency("der", "Nachbar"))
    }
    
    @Test
    fun `unlearn reverses a trigram exactly once - D-246`() {
        store.learn("Nachbar", "der", "ist")
        store.learn("Nachbar", "der", "ist")
        store.unlearn("Nachbar", "der", "ist")
        
        assertEquals(1L, store.trigramFrequency("ist", "der", "Nachbar"))
        assertEquals(1L, store.bigramFrequency("der", "Nachbar"))
    }
    
    @Test
    fun `unlearn removes a trigram entry entirely once its count reaches zero - D-246`() {
        store.learn("Nachbar", "der", "ist")
        store.unlearn("Nachbar", "der", "ist")
        
        assertEquals(0L, store.trigramFrequency("ist", "der", "Nachbar"))
    }
    
    @Test
    fun `D-429 trigramWithTimestamp defaults to null`() {
        assertNull(store.trigramWithTimestamp("ist", "der", "Nachbar"))
    }
    
    @Test
    fun `D-429 trigramWithTimestamp reports the count and last-touched timestamp`() {
        val now = 99_000L
        val touchStore = InMemoryDictionaryStore(clock = { now })
        touchStore.putWord(WordEntry("Nachbar", 3L))
        touchStore.learn("Nachbar", "der", "ist")
        
        val trigram = touchStore.trigramWithTimestamp("ist", "der", "Nachbar")
        assertEquals(1L, trigram?.count)
        assertEquals(now, trigram?.lastTouched)
    }
    
    @Test
    fun `learnContext records a bigram without reinforcing the unigram - D-327`() {
        store.putWord(WordEntry("Schatz", 134L, setOf(PartOfSpeech.NOUN)))
        store.learnContext("Schatz", "mein")
        store.learnContext("Schatz", "mein")
        
        // The unigram is deliberately not reinforced (D-186/D-327) - only its n-gram context is.
        assertEquals(134L, store.frequencyOf("Schatz"))
        assertEquals(2L, store.bigramFrequency("mein", "Schatz"))
    }
    
    @Test
    fun `learnContext with two-word context records a trigram alongside the bigram - D-327`() {
        store.learnContext("Schatz", "mein", "ach")
        
        assertEquals(1L, store.bigramFrequency("mein", "Schatz"))
        assertEquals(1L, store.trigramFrequency("ach", "mein", "Schatz"))
    }
    
    @Test
    fun `learnContext without previousWord records nothing - D-327`() {
        store.putWord(WordEntry("Schatz", 134L, setOf(PartOfSpeech.NOUN)))
        store.learnContext("Schatz", null, "ach")
        
        assertEquals(134L, store.frequencyOf("Schatz"))
        assertEquals(0L, store.bigramFrequency("ach", "Schatz"))
    }
    
    @Test
    fun `learnContext lets a bundled word surface as a next-word suggestion - D-327`() {
        store.putWord(WordEntry("Schatz", 134L, setOf(PartOfSpeech.NOUN)))
        store.learnContext("Schatz", "mein")
        
        assertEquals(listOf("Schatz"), store.nextWords("mein", 10))
    }
    
    @Test
    fun `nextWordsTrigram returns canonical-case successors ordered by count, scoped to the exact pair - D-246`() {
        store.putWord(WordEntry("Nachbar", 3L))
        store.putWord(WordEntry("Nachbarin", 2L))
        store.learn("Nachbar", "der", "ist")
        store.learn("Nachbar", "der", "ist")
        store.learn("Nachbarin", "der", "ist")
        // A different two-word context that must not leak in.
        store.learn("Nachbarin", "der", "hier")
        
        assertEquals(listOf("Nachbar", "Nachbarin"), store.nextWordsTrigram("ist", "der", 10))
        assertEquals(listOf("Nachbar"), store.nextWordsTrigram("ist", "der", 1))
        assertEquals(emptyList<String>(), store.nextWordsTrigram("ist", "der", 0))
        assertEquals(emptyList<String>(), store.nextWordsTrigram("", "der", 10))
    }
    
    @Test
    fun `blacklist add check category and remove`() {
        store.blacklist("Daß", BlacklistCategory.OLD_SPELLING)
        
        assertTrue(store.isBlacklisted("daß"))
        assertEquals(BlacklistCategory.OLD_SPELLING, store.blacklistCategory("daß"))
        
        store.unblacklist("daß")
        assertFalse(store.isBlacklisted("daß"))
    }
    
    @Test
    fun `blacklistedWords lists stored keys sorted and empty by default`() {
        assertTrue(store.blacklistedWords().isEmpty())
        
        store.blacklist("Zebra", BlacklistCategory.USER)
        store.blacklist("Apfel", BlacklistCategory.PROFANITY)
        
        assertEquals(listOf("apfel", "zebra"), store.blacklistedWords())
    }
    
    @Test
    fun `allKnownWords returns canonical forms`() {
        store.putWord(WordEntry("Berlin", 1L, setOf(PartOfSpeech.PROPER_NOUN)))
        assertEquals(listOf("Berlin"), store.allKnownWords())
    }
    
    @Test
    fun `isEmpty reflects whether unigrams exist`() {
        assertTrue(store.isEmpty())
        store.putWord(WordEntry("a", 1L))
        assertFalse(store.isEmpty())
    }
    
    @Test
    fun `isBundledWord is true only for words added via putWord - D-177`() {
        store.putWord(WordEntry("hund", 3L))
        store.learn("aks", null)
        
        assertTrue(store.isBundledWord("hund"))
        assertFalse(store.isBundledWord("aks"))
    }
    
    @Test
    fun `isBundledWord stays true after a bundled word is also learned - D-177`() {
        store.putWord(WordEntry("hund", 3L))
        store.learn("hund", null)
        
        assertTrue(store.isBundledWord("hund"))
    }
    
    @Test
    fun `forget removes a learned word outright regardless of accumulated frequency - D-177`() {
        store.learn("aks", null)
        store.learn("aks", null)
        store.learn("aks", null)
        
        store.forget("aks")
        
        assertFalse(store.isKnownWord("aks"))
    }
    
    @Test
    fun `forget on a bundled word leaves its bundled frequency untouched - D-177`() {
        store.putWord(WordEntry("hund", 3L))
        store.learn("hund", null)
        
        store.forget("hund")
        
        assertTrue(store.isKnownWord("hund"))
        assertEquals(3L, store.frequencyOf("hund"))
    }
    
    @Test
    fun `learnedWords returns only learned entries sorted by descending frequency - D-177`() {
        store.putWord(WordEntry("hund", 100L))
        store.learn("aks", null)
        store.learn("neu", null)
        store.learn("neu", null)
        
        val words = store.learnedWords().map { it.word }
        assertEquals(listOf("neu", "aks"), words)
    }
    
    @Test
    fun `learnedWords is empty by default`() {
        assertTrue(store.learnedWords().isEmpty())
    }
    
    @Test
    fun `pending blacklist mark check and clear round-trip - D-177`() {
        assertEquals(null, store.pendingBlacklistedSince("aks"))
        
        store.markPendingBlacklist("aks", 12345L)
        assertEquals(12345L, store.pendingBlacklistedSince("aks"))
        
        store.clearPendingBlacklist("aks")
        assertEquals(null, store.pendingBlacklistedSince("aks"))
    }
    
    @Test
    fun `a word that is both bundled and learned reports the summed frequency - D-177`() {
        store.putWord(WordEntry("hund", 3L))
        store.learn("hund", null)
        store.learn("hund", null)
        
        assertEquals(5L, store.frequencyOf("hund"))
        assertEquals(listOf("hund"), store.unigramsByPrefix("h", 10).map { it.word })
        assertEquals(5L, store.unigramsByPrefix("h", 10).first().frequency)
    }
    
    @Test
    fun `bundledCasingOf reports the bundled entry's own stored spelling - D-264`() {
        store.putWord(WordEntry("Msci", 12L))
        
        assertEquals("Msci", store.bundledCasingOf("msci"))
        assertEquals("Msci", store.bundledCasingOf("MSCI"))
        assertEquals(null, store.bundledCasingOf("unbekannt"))
    }
    
    @Test
    fun `learnedCasingOf reports the learned entry's own stored spelling - D-264`() {
        assertEquals(null, store.learnedCasingOf("msci"))
        
        store.learn("MSCI", null)
        
        assertEquals("MSCI", store.learnedCasingOf("msci"))
    }
    
    @Test
    fun `learn on a word already bundled under a different casing keeps the typed casing - D-264`() {
        // Previously fell back to the bundled entry's own casing ("Msci") - the whole point of a
        // differently-cased learned override is that the typed casing wins instead.
        store.putWord(WordEntry("Msci", 12L))
        store.learn("MSCI", null)
        
        assertEquals("MSCI", store.learnedCasingOf("msci"))
    }
    
    @Test
    fun `entryOf prefers the learned entry's own casing over a differently-cased bundled one - D-264`() {
        store.putWord(WordEntry("Msci", 12L))
        store.learn("MSCI", null)
        
        val entry = store.entryOf("msci")
        assertEquals("MSCI", entry?.word)
        assertEquals(13L, entry?.frequency)
    }
    
    @Test
    fun `unigramsByPrefix prefers the learned entry's own casing over a differently-cased bundled one - D-264`() {
        store.putWord(WordEntry("Msci", 12L))
        store.learn("MSCI", null)
        
        val words = store.unigramsByPrefix("ms", 10)
        assertEquals(listOf("MSCI"), words.map { it.word })
        assertEquals(13L, words.first().frequency)
    }
    
    @Test
    fun `D-412 putWord stores and entryOf returns a lemma link`() {
        store.putWord(WordEntry("gehen", 500L, setOf(PartOfSpeech.OTHER, PartOfSpeech.VERB)))
        store.putWord(WordEntry("ging", 100L, setOf(PartOfSpeech.OTHER, PartOfSpeech.VERB), lemma = "gehen"))
        
        assertEquals("gehen", store.entryOf("ging")?.lemma)
        assertEquals(null, store.entryOf("gehen")?.lemma)
    }
    
    @Test
    fun `D-412 a bundled entry's lemma survives entryOf's merge with a learned override of the same word`() {
        store.putWord(WordEntry("Ging", 100L, setOf(PartOfSpeech.OTHER, PartOfSpeech.VERB), lemma = "gehen"))
        store.learn("GING", null)
        
        val entry = store.entryOf("ging")
        assertEquals("GING", entry?.word)
        assertEquals("gehen", entry?.lemma)
    }
    
    @Test
    fun `D-412 a bundled entry's lemma survives unigramsByPrefix's merge with a learned override`() {
        store.putWord(WordEntry("Ging", 100L, setOf(PartOfSpeech.OTHER, PartOfSpeech.VERB), lemma = "gehen"))
        store.learn("GING", null)
        
        val words = store.unigramsByPrefix("gin", 10)
        assertEquals("gehen", words.first().lemma)
    }
    
    @Test
    fun `D-404 learn sets categoryHint only when no category is known yet`() {
        store.learn("Baum", null, categoryHint = PartOfSpeech.NOUN)
        assertEquals(setOf(PartOfSpeech.NOUN), store.partsOfSpeech("baum"))
    }
    
    @Test
    fun `D-404 learn never overrides an already-known category with a later categoryHint`() {
        store.learn("Baum", null, categoryHint = PartOfSpeech.NOUN)
        store.learn("Baum", null, categoryHint = PartOfSpeech.VERB)
        
        assertEquals(setOf(PartOfSpeech.NOUN), store.partsOfSpeech("baum"))
    }
    
    @Test
    fun `D-404 learn without a categoryHint leaves the category unset (unbekannt)`() {
        store.learn("baum", null)
        assertTrue(store.partsOfSpeech("baum").isEmpty())
    }
    
    @Test
    fun `D-547 a fresh learned entry for a bundled word inherits the bundled reading plus the hint`() {
        // The reported "Jetzt" case: the bundled dictionary knows lowercase "jetzt" (OTHER), the
        // mid-sentence capital promotes "Jetzt" with a NOUN hint - the learned entry must carry the
        // honest union at birth (NOUN first per the enum-order convention), never the hint alone.
        store.putWord(WordEntry("jetzt", 15000L, setOf(PartOfSpeech.OTHER)))
        store.learn("Jetzt", null, null, categoryHint = PartOfSpeech.NOUN)
        
        val entry = store.learnedWords().single()
        assertEquals("Jetzt", entry.word) // D-264: the learned casing wins
        assertEquals(setOf(PartOfSpeech.NOUN, PartOfSpeech.OTHER), entry.partsOfSpeech)
    }
    
    @Test
    fun `D-547 a fresh learned entry for a bundled word without a hint carries just the bundled reading`() {
        store.putWord(WordEntry("jetzt", 15000L, setOf(PartOfSpeech.OTHER)))
        store.learn("Jetzt", null, null)
        
        assertEquals(setOf(PartOfSpeech.OTHER), store.learnedWords().single().partsOfSpeech)
    }
    
    @Test
    fun `D-547 an unknown word keeps hint-only tags (no bundled reading to inherit)`() {
        store.learn("Qxyz", null, null, categoryHint = PartOfSpeech.NOUN)
        
        assertEquals(setOf(PartOfSpeech.NOUN), store.partsOfSpeech("qxyz"))
    }
    
    @Test
    fun `D-404 learn links a newly-learned inflected form to an already-learned base - forward direction`() {
        store.learn("Hund", null)
        store.learn("Hundes", null)
        
        assertEquals("hund", store.entryOf("Hundes")?.lemma)
        assertEquals(null, store.entryOf("Hund")?.lemma)
    }
    
    @Test
    fun `D-404 learn links an already-learned inflected form to a newly-learned base - reverse direction`() {
        // The opening example: "Hundes" already learned standalone, "Hund" learned only afterwards.
        store.learn("Hundes", null)
        store.learn("Hund", null)
        
        assertEquals("hund", store.entryOf("hundes")?.lemma)
        assertEquals(null, store.entryOf("hund")?.lemma)
    }
    
    @Test
    fun `D-404 learn links a plausible weak-verb inflection to its already-learned infinitive`() {
        store.learn("kaufen", null)
        store.learn("kaufte", null)
        
        assertEquals("kaufen", store.entryOf("kaufte")?.lemma)
    }
    
    @Test
    fun `D-404 an already-set lemma link is never overwritten by a later reinforcement`() {
        store.learn("Hund", null)
        store.learn("Hundes", null)
        // A manual correction (mirrors the editor's own Grundform dropdown) must survive reinforcement.
        store.learn("Hundes", null)
        
        assertEquals("hund", store.entryOf("hundes")?.lemma)
    }
    
    @Test
    fun `D-404 no lemma link is created when no plausible base or inflection is already learned`() {
        store.learn("Giraffe", null)
        assertEquals(null, store.entryOf("giraffe")?.lemma)
    }
    
    @Test
    fun `D-404 setLearnedLemma links an already-learned word to an arbitrary base`() {
        store.learn("Hunde", null)
        store.setLearnedLemma("hunde", "hund")
        
        assertEquals("hund", store.entryOf("hunde")?.lemma)
    }
    
    @Test
    fun `D-404 setLearnedLemma clears an existing link when given null`() {
        store.learn("Hund", null)
        store.learn("Hundes", null)
        assertEquals("hund", store.entryOf("hundes")?.lemma)
        
        store.setLearnedLemma("hundes", null)
        
        assertEquals(null, store.entryOf("hundes")?.lemma)
    }
    
    @Test
    fun `D-404 setLearnedLemma on a word that is not a learned entry is a harmless no-op`() {
        store.setLearnedLemma("nie-gelernt", "irgendwas")
        assertFalse(store.isKnownWord("nie-gelernt"))
    }
    
    @Test
    fun `D-389-followup learnedWordsWithTimestamp carries frequency, category and lemma alongside the timestamp`() {
        store.learn("Hund", null, categoryHint = PartOfSpeech.NOUN)
        store.learn("Hunde", null)
        store.setLearnedLemma("hunde", "hund")
        
        val entries = store.learnedWordsWithTimestamp().associateBy { it.word.lowercase() }
        
        assertEquals(1L, entries.getValue("hund").frequency)
        assertEquals(setOf(PartOfSpeech.NOUN), entries.getValue("hund").partsOfSpeech)
        assertEquals(null, entries.getValue("hund").lemma)
        assertEquals("hund", entries.getValue("hunde").lemma)
        assertTrue(entries.getValue("hund").lastTouched > 0L)
    }
    
    @Test
    fun `D-488 blacklist records the origin and timestamp it was written with`() {
        store.blacklist("unwort", BlacklistCategory.USER, BlacklistOrigin.ESCALATION, 1234L)
        
        val entry = store.blacklistEntry("UNWORT")
        
        assertEquals(BlacklistEntry("unwort", BlacklistCategory.USER, BlacklistOrigin.ESCALATION, 1234L), entry)
    }
    
    @Test
    fun `D-488 re-blacklisting keeps the original provenance and only updates the category`() {
        store.blacklist("unwort", BlacklistCategory.USER, BlacklistOrigin.GESTURE_G04, 1234L)
        
        store.blacklist("unwort", BlacklistCategory.BUNDLED, BlacklistOrigin.BUNDLED_SEED, 9999L)
        
        assertEquals(
            BlacklistEntry("unwort", BlacklistCategory.BUNDLED, BlacklistOrigin.GESTURE_G04, 1234L),
            store.blacklistEntry("unwort")
        )
    }
    
    @Test
    fun `D-488 unblacklisting clears the provenance so a re-add starts fresh`() {
        store.blacklist("unwort", BlacklistCategory.USER, BlacklistOrigin.GESTURE_G04, 1234L)
        store.unblacklist("unwort")
        
        assertNull(store.blacklistEntry("unwort"))
        
        store.blacklist("unwort", BlacklistCategory.USER, BlacklistOrigin.EDITOR_MANUAL, 5555L)
        assertEquals(BlacklistOrigin.EDITOR_MANUAL, store.blacklistEntry("unwort")?.origin)
    }
    
    @Test
    fun `D-488 blacklistedEntries carries every row with its provenance`() {
        store.blacklist("a", BlacklistCategory.USER, BlacklistOrigin.ESCALATION, 1L)
        store.blacklist("b", BlacklistCategory.BUNDLED, BlacklistOrigin.BUNDLED_SEED, 2L)
        
        val entries = store.blacklistedEntries().associateBy { it.word }
        
        assertEquals(2, entries.size)
        assertEquals(BlacklistOrigin.ESCALATION, entries.getValue("a").origin)
        assertEquals(BlacklistOrigin.BUNDLED_SEED, entries.getValue("b").origin)
    }
    
    @Test
    fun `D-606 casing blacklist matches the exact surface and folds nothing`() {
        store.blacklistCasing("Fröhlich", BlacklistOrigin.CAPS_REJECT, 1234L)
        
        assertTrue(store.isCasingBlacklisted("Fröhlich"))
        assertEquals(
            BlacklistEntry("Fröhlich", BlacklistCategory.USER, BlacklistOrigin.CAPS_REJECT, 1234L),
            store.casingBlacklistEntry("Fröhlich")
        )
        // The entire point: neither the capitalization nor the stock word folds into the veto.
        assertFalse(store.isCasingBlacklisted("fröhlich"))
        assertFalse(store.isCasingBlacklisted("FRÖHLICH"))
        assertFalse(store.isBlacklisted("fröhlich"))
        assertFalse(store.isBlacklisted("Fröhlich"))
        assertEquals(emptyList<String>(), store.blacklistedWords())
    }
    
    @Test
    fun `D-606 re-rejecting keeps the original provenance`() {
        store.blacklistCasing("Jetzt", BlacklistOrigin.CAPS_REJECT, 1234L)
        
        store.blacklistCasing("Jetzt", BlacklistOrigin.BACKUP_IMPORT, 9999L)
        
        assertEquals(
            BlacklistEntry("Jetzt", BlacklistCategory.USER, BlacklistOrigin.CAPS_REJECT, 1234L),
            store.casingBlacklistEntry("Jetzt")
        )
    }
    
    @Test
    fun `D-606 unblacklisting the exact surface re-admits it to the learning pipeline`() {
        store.blacklistCasing("Fröhlich", BlacklistOrigin.CAPS_REJECT, 1234L)
        
        store.unblacklistCasing("Fröhlich")
        
        assertFalse(store.isCasingBlacklisted("Fröhlich"))
        assertNull(store.casingBlacklistEntry("Fröhlich"))
        assertEquals(emptyList<BlacklistEntry>(), store.casingBlacklistedEntries())
    }
    
    @Test
    fun `D-606 casing entries never mix with the folded blacklist table`() {
        store.blacklist("fröhlich", BlacklistCategory.USER, BlacklistOrigin.GESTURE_G04, 1L)
        store.blacklistCasing("Fröhlich", BlacklistOrigin.CAPS_REJECT, 2L)
        
        // Both rows coexist independently; removing the casing row must not touch the folded one and
        // vice versa.
        store.unblacklistCasing("Fröhlich")
        assertTrue(store.isBlacklisted("fröhlich"))
        assertFalse(store.isCasingBlacklisted("Fröhlich"))
    }
}
