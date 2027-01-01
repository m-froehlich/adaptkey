// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import de.froehlichmedia.adaptkey.suggestion.Umlaut
import de.froehlichmedia.adaptkey.settings.SettingsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Robolectric test (JVM, real SQLite, no emulator) for the SQLite store's bounded autocorrect candidate
 * query — the fix for the per-keystroke whole-lexicon scan that made typing laggy with the real
 * dictionaries — and the end-to-end single-edit autocorrect over the SQLite store.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SqliteDictionaryStoreRoboTest {
    
    private fun store(name: String): SqliteDictionaryStore {
        return SqliteDictionaryStore(RuntimeEnvironment.getApplication(), name)
    }
    
    @Test
    fun unlearnReversesALearnThatCreatedABrandNewWord() {
        val store = store("unlearn-new.db")
        store.learn("neu", "ganz")
        store.unlearn("neu", "ganz")
        
        assertFalse(store.isKnownWord("neu"))
        assertEquals(0L, store.bigramFrequency("ganz", "neu"))
        store.close()
    }
    
    @Test
    fun unlearnReversesALearnThatReinforcedAnAlreadyKnownWord() {
        val store = store("unlearn-reinforce.db")
        store.putWord(WordEntry("hund", 3L))
        store.learn("hund", "der")
        store.unlearn("hund", "der")
        
        assertTrue(store.isKnownWord("hund"))
        assertEquals(3L, store.frequencyOf("hund"))
        assertEquals(0L, store.bigramFrequency("der", "hund"))
        store.close()
    }
    
    @Test
    fun correctionCandidatesAreBoundedByFirstCharAndLength() {
        val store = store("cand.db")
        listOf("haus", "hase", "maus", "h", "hausboot").forEach { store.putWord(WordEntry(it, 10L, emptySet())) }
        
        val candidates = store.correctionCandidates("haus")
        
        assertTrue(candidates.contains("haus"))
        assertTrue(candidates.contains("hase")) // same first char, length within one
        assertFalse(candidates.contains("maus")) // different first char
        assertFalse(candidates.contains("hausboot")) // length differs by more than one
        assertFalse(candidates.contains("h")) // length differs by more than one
        store.close()
    }
    
    @Test
    fun neighbourBucketFloorKeepsALowFrequencyCandidateReachable() {
        // D-609: the D-209 share formula (CANDIDATE_LIMIT / buckets) left the real bundled candidate
        // "pfeffer" (157) at rank 217 of its p-bucket against a 222-seat cut for "ofeffer"'s 9 buckets -
        // five seats from starvation. This replays the shape with the same margins: 290 more frequent
        // same-bucket words (rank 291 for "pfeffer") against an 8-bucket search (old cut 250 -> dropped,
        // new floor 300 -> kept). The own-char bucket is unaffected (D-209's uncapping still wins).
        val store = store("d609-floor.db")
        for (i in 1..290) {
            store.putWord(WordEntry("pqw%03d".format(i), 400L, emptySet()))
        }
        store.putWord(WordEntry("pfeffer", 157L, emptySet()))
        
        val candidates = store.correctionCandidates("ofeffer", setOf('o', 'p', 'i', 'l', '8', '9', '0', 'ö'))
        
        assertTrue(
            "expected the 300-seat neighbour floor to keep pfeffer (rank 291) reachable",
            candidates.contains("pfeffer")
        )
        store.close()
    }
    
    @Test
    fun digitFirstCandidatesStayReachableInTheNeighbourBuckets() {
        // D-041's own needle, re-pinned under D-609's bucket floor: a digit stays an ordinary neighbour
        // character in correction, so a digit-initial candidate must keep coming back from the digit
        // buckets whatever their budget ends up being (2/3 are QWERTZ-adjacent in the digit row).
        val store = store("d609-digit.db")
        store.putWord(WordEntry("3tage", 12L, emptySet()))
        
        val candidates = store.correctionCandidates("2tage", setOf('2', '3', '1', '4', 'w', 'e'))
        
        assertTrue(candidates.contains("3tage"))
        store.close()
    }
    
    @Test
    fun diacriticCandidatesAreBoundedByFrequencyInAnOrdinaryKeyboardNeighbourBucket() {
        val store = store("diacritic-cand-neighbour.db")
        // D-221: unlike the umlaut-variant bucket (see the dedicated test below), an ordinary keyboard-
        // neighbour bucket unrelated to any umlaut variant stays capped in diacriticCandidates() -
        // mirroring correctionCandidates()'s own D-209 reasoning - the double coincidence of a first-key
        // typo AND that word also needing umlaut restoration is rarer still than a first-key typo alone.
        // D-609: correctionCandidates()'s own neighbour buckets now carry the
        // FIRST_CHAR_NEIGHBOUR_MIN_LIMIT floor under the share formula, so the correction-side assertion
        // this test used to also make against the same seeding no longer holds there - by design; the
        // correction side is pinned by neighbourBucketFloorKeepsALowFrequencyCandidateReachable instead.
        // D-209: the token itself ("zobel", not a real word) starts with 'z', not 'h' - so the 'h' bucket
        // here is reached only as a synthetic keyboard-neighbour char, exercising the still-capped case.
        listOf("haupt" to 500L, "hafen" to 400L, "hallo" to 300L, "hemde" to 200L, "hitze" to 100L, "hobel" to 1L)
            .forEach { (word, freq) -> store.putWord(WordEntry(word, freq, emptySet())) }
        // A large synthetic firstChars set (only 'h' actually matches any seeded word; the other 399 are
        // disjoint Unicode code points no real word ever starts with) forces diacriticCandidates()'s own
        // perBucketLimit down to CANDIDATE_LIMIT(2000)/400 = 5 - fewer than the six seeded words - without
        // needing to seed thousands of real words to reach the real per-bucket cap in a fast unit test.
        val firstChars = (setOf('h') + (1..399).map { offset -> Char(8000 + offset) }).toSet()
        
        val bounded = store.diacriticCandidates("zobel", firstChars)
        
        assertFalse(bounded.contains("hobel"))
        store.close()
    }
    
    @Test
    fun diacriticCandidatesAreNotBoundedByFrequencyInTheUmlautVariantBucket() {
        val store = store("diacritic-cand-umlaut.db")
        // D-221: the umlaut-variant bucket ('ü' for a token starting with 'u') is not a rare edge case for
        // diacritic restoration the way a keyboard-neighbour typo is - it is the *expected*, ordinary path,
        // since a user typing the ASCII-folded form of an umlaut word (e.g. "uber" for "über") has their
        // token classified under the plain letter while the real word lives under its own umlaut. Six
        // same-bucket ("ü", length 4-6) words at descending frequency; "üobel" (the lowest) plays the role
        // of a rare-but-correctly-spelled diacritic candidate (D-197 / spec §126) that a frequency-truncated
        // LIMIT would starve out before diacriticRestoration ever gets a chance to compare it against the
        // token - same structure as the keyboard-neighbour test above, just under 'ü' instead of 'h'.
        listOf("üaupt" to 500L, "üafen" to 400L, "üallo" to 300L, "üemde" to 200L, "üitze" to 100L, "üobel" to 1L)
            .forEach { (word, freq) -> store.putWord(WordEntry(word, freq, emptySet())) }
        // Same large-synthetic-firstChars trick as above, now including both 'u' (the token's own literal
        // first character - itself already uncapped, see correctionCandidatesAreNotBoundedByFrequencyInThe
        // TokenSOwnBucket) and 'ü' (its umlaut variant, the one this test is actually about).
        val firstChars = (setOf('u', 'ü') + (1..398).map { offset -> Char(8000 + offset) }).toSet()
        
        val unbounded = store.diacriticCandidates("uobel", firstChars)
        
        assertTrue(unbounded.containsAll(listOf("üaupt", "üafen", "üallo", "üemde", "üitze", "üobel")))
        store.close()
    }
    
    @Test
    fun correctionCandidatesAreNotBoundedByFrequencyInTheTokenSOwnBucket() {
        val store = store("cand-primary.db")
        // D-209: the real "Kita"-shaped repro - a rare-but-correct word (frequency 17 in the real bundled
        // dictionary; "hobel" here at frequency 1) crowded out of its own first-letter bucket by hundreds
        // of more frequent same-letter/same-length-window words, before ever reaching the edit-distance
        // comparison. Same six-word "h" bucket as the neighbour-bucket comparison test above, but the token
        // itself ("hobel") now shares that bucket's own first character - so, unlike a neighbour bucket,
        // the frequency cap must not apply here at all.
        listOf("haupt" to 500L, "hafen" to 400L, "hallo" to 300L, "hemde" to 200L, "hitze" to 100L, "hobel" to 1L)
            .forEach { (word, freq) -> store.putWord(WordEntry(word, freq, emptySet())) }
        val firstChars = (setOf('h') + (1..399).map { offset -> Char(8000 + offset) }).toSet()
        
        val candidates = store.correctionCandidates("hobel", firstChars)
        
        assertTrue(candidates.containsAll(listOf("haupt", "hafen", "hallo", "hemde", "hitze", "hobel")))
        store.close()
    }
    
    @Test
    fun autocorrectSuggestsTheSingleEditNeighbour() {
        val store = store("auto.db")
        store.putWord(WordEntry("haus", 100L, emptySet()))
        val provider = DictionarySuggestionProvider(store, diacriticFolding = Umlaut)
        
        assertEquals("haus", provider.autocorrectFor("hous", null))
        assertEquals(null, provider.autocorrectFor("haus", null)) // A-01: a known word is not corrected
        store.close()
    }
    
    @Test
    fun missingUmlautCorrectsToTheUmlautWordNotAShapeAlike() {
        // D-65 / D-63: "konnen" must correct to "können" (missing umlaut, fold-distance 0), never to the
        // real-but-wrong "kannen" (Kannen, distance 2). This reproduces the device condition: enough plain
        // ASCII "k…" words to overflow the per-bucket candidate LIMIT. Because ö (U+00F6) sorts after every
        // ASCII letter, "können" is the very last "k" word in wkey order and was dropped past the LIMIT -
        // only the frequency-ordered scan (high-frequency "können" first) keeps it reachable.
        val store = store("umlaut.db")
        store.putWord(WordEntry("können", 5000L, emptySet()))
        store.putWord(WordEntry("kannen", 3L, emptySet()))
        store.putWord(WordEntry("müssen", 4000L, emptySet()))
        // Filler: 400 distinct length-6 ASCII "k" words (all sort before "kö…"), more than the per-bucket
        // LIMIT, each rarer than "können", so without ORDER BY freq the umlaut word falls off the end.
        val letters = "abcdefghijklmnopqrstuvwxy"
        var seeded = 0
        for (a in letters) {
            for (b in letters) {
                if (seeded >= 400) {
                    break
                }
                store.putWord(WordEntry("k" + a + b + "xyz", 1L, emptySet()))
                seeded++
            }
        }
        val provider = DictionarySuggestionProvider(store, diacriticFolding = Umlaut)
        
        assertEquals("können", provider.autocorrectFor("konnen", null))
        assertEquals("müssen", provider.autocorrectFor("mussen", null))
        store.close()
    }
    
    @Test
    fun ambiguousUmlautWordIsSuggestedButNotAutoCorrected() {
        // D-63: "konnten" is itself a valid word, so it must NOT be auto-corrected (A-01), but "könnten"
        // must still be offered in the suggestions.
        val store = store("umlaut-ambiguous.db")
        store.putWord(WordEntry("konnten", 200L, emptySet()))
        store.putWord(WordEntry("könnten", 900L, emptySet()))
        val provider = DictionarySuggestionProvider(store, diacriticFolding = Umlaut)
        
        assertEquals(null, provider.autocorrectFor("konnten", null))
        assertTrue(provider.suggestionsFor("konnten", null).any { it.word == "könnten" })
        store.close()
    }
    
    @Test
    fun nextWordsReturnsCanonicalSuccessorsByCount() {
        val store = store("next.db")
        store.putWord(WordEntry("Hund", 10L, emptySet()))
        store.putWord(WordEntry("Hut", 10L, emptySet()))
        store.putBigram("der", "Hund", 40L)
        store.putBigram("der", "Hut", 5L)
        
        assertEquals(listOf("Hund", "Hut"), store.nextWords("der", 10))
        assertEquals(listOf("Hund"), store.nextWords("der", 1))
        assertTrue(store.nextWords("unbekannt", 10).isEmpty())
        store.close()
    }
    
    @Test
    // D-438: the exact reported shape - "vielen" has plenty of real, high-frequency bundled Wikipedia
    // continuations (none of them "dank" - a corpus register gap, not a bug) - a personal "dank" learned
    // from repeated typing must still surface even though its own raw count is far lower than any of them.
    fun learnedContinuationIsNeverCrowdedOutByManyHigherFrequencyBundledOnes() {
        val store = store("crowd-out.db")
        store.putWord(WordEntry("Dank", 50L, emptySet()))
        for (i in 1..12) {
            val word = "Folger$i"
            store.putWord(WordEntry(word, 100L, emptySet()))
            store.putBigram("vielen", word.lowercase(), (500L - i))
        }
        store.learn("Dank", "vielen")
        
        assertTrue(store.nextWords("vielen", 12).contains("Dank"))
        store.close()
    }
    
    @Test
    fun learnWithTwoWordContextRecordsATrigramAlongsideTheBigram() {
        val store = store("trigram-learn.db")
        store.putWord(WordEntry("Nachbar", 3L, emptySet()))
        store.learn("Nachbar", "der", "ist")
        store.learn("Nachbar", "der", "ist")
        
        assertEquals(2L, store.trigramFrequency("ist", "der", "Nachbar"))
        assertEquals(2L, store.bigramFrequency("der", "Nachbar"))
        store.close()
    }
    
    @Test
    fun learnedBigramWithTimestampReportsCountAndARecentTimestampD429() {
        val store = store("bigram-with-timestamp.db")
        store.putWord(WordEntry("hund", 3L, emptySet()))
        val before = System.currentTimeMillis()
        store.learn("hund", "der")
        val after = System.currentTimeMillis()
        
        val bigram = store.learnedBigramWithTimestamp("der", "hund")
        assertEquals(1L, bigram?.count)
        assertTrue((bigram?.lastTouched ?: 0L) in before..after)
        store.close()
    }
    
    @Test
    fun learnedBigramWithTimestampReturnsNullWhenNeverLearnedD429() {
        val store = store("bigram-with-timestamp-null.db")
        assertEquals(null, store.learnedBigramWithTimestamp("der", "hund"))
        store.close()
    }
    
    @Test
    fun trigramWithTimestampReportsCountAndARecentTimestampD429() {
        val store = store("trigram-with-timestamp.db")
        store.putWord(WordEntry("Nachbar", 3L, emptySet()))
        val before = System.currentTimeMillis()
        store.learn("Nachbar", "der", "ist")
        val after = System.currentTimeMillis()
        
        val trigram = store.trigramWithTimestamp("ist", "der", "Nachbar")
        assertEquals(1L, trigram?.count)
        assertTrue((trigram?.lastTouched ?: 0L) in before..after)
        store.close()
    }
    
    @Test
    fun wordsBetweenFindsEveryWordOnceWithTheLearnedSpellingD695() {
        val store = store("between.db")
        listOf("Hund" to 50L, "hand" to 20L, "Hunde" to 30L, "rund" to 9L, "Übel" to 5L).forEach { (word, frequency) -> store.putWord(WordEntry(word, frequency)) }
        store.learn("HUND", null)
        store.learn("Hild", null)
        val words = store.wordsBetween(setOf('h'), setOf('d')).associate { it.word to it.frequency }
        assertEquals(setOf("HUND", "hand", "Hild"), words.keys)
        assertTrue(words.getValue("HUND") > 50L)
        assertEquals(listOf("Übel"), store.wordsBetween(setOf('u', 'ü'), setOf('l')).map { it.word })
        store.close()
    }
    
    @Test
    fun learnedFollowersTellsOnlyWhatTheUserHasWrittenD694() {
        val store = store("learned-followers.db")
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
        store.close()
    }
    
    @Test
    fun trigramWithTimestampReturnsNullWhenNeverObservedD429() {
        val store = store("trigram-with-timestamp-null.db")
        assertEquals(null, store.trigramWithTimestamp("ist", "der", "Nachbar"))
        store.close()
    }
    
    @Test
    fun unlearnReversesATrigramExactlyOnceAndRemovesItAtZero() {
        val store = store("trigram-unlearn.db")
        store.learn("Nachbar", "der", "ist")
        store.learn("Nachbar", "der", "ist")
        store.unlearn("Nachbar", "der", "ist")
        assertEquals(1L, store.trigramFrequency("ist", "der", "Nachbar"))
        
        store.unlearn("Nachbar", "der", "ist")
        assertEquals(0L, store.trigramFrequency("ist", "der", "Nachbar"))
        store.close()
    }
    
    @Test
    fun nextWordsTrigramReturnsCanonicalSuccessorsScopedToTheExactPair() {
        val store = store("trigram-next.db")
        store.putWord(WordEntry("Nachbar", 3L, emptySet()))
        store.putWord(WordEntry("Nachbarin", 2L, emptySet()))
        store.learn("Nachbar", "der", "ist")
        store.learn("Nachbar", "der", "ist")
        store.learn("Nachbarin", "der", "ist")
        // A different two-word context that must not leak in.
        store.learn("Nachbarin", "der", "hier")
        
        assertEquals(listOf("Nachbar", "Nachbarin"), store.nextWordsTrigram("ist", "der", 10))
        assertEquals(listOf("Nachbar"), store.nextWordsTrigram("ist", "der", 1))
        assertTrue(store.nextWordsTrigram("unbekannt", "der", 10).isEmpty())
        store.close()
    }
    
    @Test
    fun isBundledWordDistinguishesBundledFromLearnedOnly() {
        val store = store("bundled-flag.db")
        store.putWord(WordEntry("hund", 3L))
        store.learn("aks", null)
        
        assertTrue(store.isBundledWord("hund"))
        assertFalse(store.isBundledWord("aks"))
        store.close()
    }
    
    @Test
    fun forgetRemovesALearnedWordRegardlessOfAccumulatedFrequency() {
        val store = store("forget.db")
        store.learn("aks", null)
        store.learn("aks", null)
        store.learn("aks", null)
        
        store.forget("aks")
        
        assertFalse(store.isKnownWord("aks"))
        store.close()
    }
    
    @Test
    fun forgetOnABundledWordLeavesItsBundledFrequencyUntouched() {
        val store = store("forget-bundled.db")
        store.putWord(WordEntry("hund", 3L))
        store.learn("hund", null)
        
        store.forget("hund")
        
        assertTrue(store.isKnownWord("hund"))
        assertEquals(3L, store.frequencyOf("hund"))
        store.close()
    }
    
    @Test
    fun learnedWordsReturnsOnlyLearnedEntriesSortedByDescendingFrequency() {
        val store = store("learned-words.db")
        store.putWord(WordEntry("hund", 100L))
        store.learn("aks", null)
        store.learn("neu", null)
        store.learn("neu", null)
        
        assertEquals(listOf("neu", "aks"), store.learnedWords().map { it.word })
        store.close()
    }
    
    @Test
    fun pendingBlacklistMarkCheckAndClearRoundTrip() {
        val store = store("pending-blacklist.db")
        
        assertEquals(null, store.pendingBlacklistedSince("aks"))
        
        store.markPendingBlacklist("aks", 12345L)
        assertEquals(12345L, store.pendingBlacklistedSince("aks"))
        
        store.clearPendingBlacklist("aks")
        assertEquals(null, store.pendingBlacklistedSince("aks"))
        store.close()
    }
    
    @Test
    fun aWordThatIsBothBundledAndLearnedReportsTheSummedFrequency() {
        val store = store("merged-frequency.db")
        store.putWord(WordEntry("hund", 3L))
        store.learn("hund", null)
        store.learn("hund", null)
        
        assertEquals(5L, store.frequencyOf("hund"))
        store.close()
    }
    
    @Test
    fun bundledCasingOfReportsTheBundledEntrysOwnStoredSpelling() {
        val store = store("bundled-casing.db")
        store.putWord(WordEntry("Msci", 12L))
        
        assertEquals("Msci", store.bundledCasingOf("msci"))
        assertEquals("Msci", store.bundledCasingOf("MSCI"))
        assertEquals(null, store.bundledCasingOf("unbekannt"))
        store.close()
    }
    
    @Test
    fun learnedCasingOfReportsTheLearnedEntrysOwnStoredSpelling() {
        val store = store("learned-casing.db")
        assertEquals(null, store.learnedCasingOf("msci"))
        
        store.learn("MSCI", null)
        
        assertEquals("MSCI", store.learnedCasingOf("msci"))
        store.close()
    }
    
    @Test
    fun learnOnAWordAlreadyBundledUnderADifferentCasingKeepsTheTypedCasing() {
        // D-264: previously fell back to the bundled entry's own casing ("Msci") - a differently-cased
        // learned override's whole point is that the typed casing wins instead.
        val store = store("learn-different-casing.db")
        store.putWord(WordEntry("Msci", 12L))
        store.learn("MSCI", null)
        
        assertEquals("MSCI", store.learnedCasingOf("msci"))
        store.close()
    }
    
    @Test
    fun entryOfPrefersTheLearnedEntrysOwnCasingOverADifferentlyCasedBundledOne() {
        val store = store("entry-of-casing.db")
        store.putWord(WordEntry("Msci", 12L))
        store.learn("MSCI", null)
        
        val entry = store.entryOf("msci")
        assertEquals("MSCI", entry?.word)
        assertEquals(13L, entry?.frequency)
        store.close()
    }
    
    @Test
    fun unigramsByPrefixPrefersTheLearnedEntrysOwnCasingOverADifferentlyCasedBundledOne() {
        val store = store("prefix-casing.db")
        store.putWord(WordEntry("Msci", 12L))
        store.learn("MSCI", null)
        
        val words = store.unigramsByPrefix("ms", 10)
        assertEquals(listOf("MSCI"), words.map { it.word })
        assertEquals(13L, words.first().frequency)
        store.close()
    }
    
    @Test
    fun d547AFreshLearnedEntryForABundledWordInheritsTheBundledReadingPlusTheHint() {
        val store = store("d547-learn-tags.db")
        store.putWord(WordEntry("jetzt", 15000L, setOf(PartOfSpeech.OTHER)))
        store.learn("Jetzt", null, null, categoryHint = PartOfSpeech.NOUN)
        
        val entry = store.entryOf("Jetzt")
        assertEquals("Jetzt", entry?.word) // D-264: the learned casing wins
        assertEquals(setOf(PartOfSpeech.NOUN, PartOfSpeech.OTHER), entry?.partsOfSpeech)
        store.close()
    }
    
    @Test
    fun d547AFreshLearnedEntryForABundledWordWithoutAHintCarriesJustTheBundledReading() {
        val store = store("d547-learn-tags-nohint.db")
        store.putWord(WordEntry("jetzt", 15000L, setOf(PartOfSpeech.OTHER)))
        store.learn("Jetzt", null, null)
        
        assertEquals(setOf(PartOfSpeech.OTHER), store.entryOf("Jetzt")?.partsOfSpeech)
        store.close()
    }
    
    
    @Test
    fun bundledContentVersionDefaultsToZeroForAStoreThatNeverRecordedOne() {
        val store = store("version-default.db")
        
        assertEquals(0, store.bundledContentVersion())
        store.close()
    }
    
    @Test
    fun setBundledContentVersionAndBundledContentVersionRoundTrip() {
        val store = store("version-roundtrip.db")
        
        store.setBundledContentVersion(3)
        assertEquals(3, store.bundledContentVersion())
        
        store.setBundledContentVersion(4)
        assertEquals(4, store.bundledContentVersion())
        store.close()
    }
    
    @Test
    fun D334installedPackVersionDefaultsToZeroForAStoreThatNeverRecordedOne() {
        val store = store("pack-version-default.db")
        
        assertEquals(0, store.installedPackVersion())
        store.close()
    }
    
    @Test
    fun D334setInstalledPackVersionAndInstalledPackVersionRoundTrip() {
        val store = store("pack-version-roundtrip.db")
        
        store.setInstalledPackVersion(3)
        assertEquals(3, store.installedPackVersion())
        
        store.setInstalledPackVersion(5)
        assertEquals(5, store.installedPackVersion())
        store.close()
    }
    
    @Test
    fun D334installedPackVersionIsIndependentFromBundledContentVersion() {
        val store = store("pack-version-independent.db")
        store.setBundledContentVersion(2)
        store.setInstalledPackVersion(5)
        
        assertEquals(2, store.bundledContentVersion())
        assertEquals(5, store.installedPackVersion())
        store.close()
    }
    
    @Test
    fun resetBundledWordsWipesOnlyTheBundledTablesLeavingLearnedWordsIntact() {
        val store = store("reset-bundled.db")
        store.putWord(WordEntry("hund", 3L))
        store.putBigram("der", "hund", 10L)
        store.learn("aks", "der")
        
        store.resetBundledWords()
        
        assertFalse(store.isKnownWord("hund"))
        assertEquals(0L, store.bigramFrequency("der", "hund"))
        assertTrue(store.isKnownWord("aks"))
        assertEquals(1L, store.bigramFrequency("der", "aks"))
        store.close()
    }
    
    @Test
    fun learnedCleanupVersionDefaultsToZeroForAStoreThatNeverRecordedOne() {
        val store = store("cleanup-version-default.db")
        
        assertEquals(0, store.learnedCleanupVersion())
        store.close()
    }
    
    @Test
    fun setLearnedCleanupVersionAndLearnedCleanupVersionRoundTrip() {
        val store = store("cleanup-version-roundtrip.db")
        
        store.setLearnedCleanupVersion(1)
        assertEquals(1, store.learnedCleanupVersion())
        
        store.setLearnedCleanupVersion(2)
        assertEquals(2, store.learnedCleanupVersion())
        store.close()
    }
    
    @Test
    fun purgeBundledDuplicatesFromLearnedRemovesOnlyWordsAlsoInTheBundledDictionary() {
        val store = store("purge-bundled-duplicates.db")
        store.putWord(WordEntry("hund", 3L))
        store.learn("hund", "der")
        store.learn("flauschbeere", "die")
        
        store.purgeBundledDuplicatesFromLearned()
        
        assertFalse(store.learnedWords().any { it.word == "hund" })
        assertTrue(store.learnedWords().any { it.word == "flauschbeere" })
        // "hund" is still known - it comes from the untouched bundled table, not the purged overlay.
        assertTrue(store.isKnownWord("hund"))
        store.close()
    }
    
    @Test
    fun learnContextRecordsABigramWithoutReinforcingTheUnigram() {
        val store = store("learn-context.db")
        store.putWord(WordEntry("kampf", 1917L, setOf(PartOfSpeech.NOUN)))
        
        store.learnContext("kampf", "mein")
        
        assertEquals(1917L, store.frequencyOf("kampf"))
        assertEquals(1L, store.bigramFrequency("mein", "kampf"))
        store.close()
    }
    
    @Test
    fun purgeBigramRemovesTheBundledAndLearnedBigramRows() {
        val store = store("purge-bigram.db")
        store.putBigram("mein", "kampf", 93L)
        store.learn("kampf", "mein")
        
        // Case-insensitive lookup, like every other store query.
        store.purgeBigram("Mein", "Kampf")
        
        assertEquals(0L, store.bigramFrequency("mein", "kampf"))
        store.close()
    }
    
    @Test
    fun setBigramCleanupVersionAndBigramCleanupVersionRoundTrip() {
        val store = store("bigram-cleanup-version-roundtrip.db")
        
        store.setBigramCleanupVersion(1)
        assertEquals(1, store.bigramCleanupVersion())
        
        store.setBigramCleanupVersion(2)
        assertEquals(2, store.bigramCleanupVersion())
        store.close()
    }
    
    @Test
    fun learnedBigramEntriesReturnsEveryLearnedBigramRow() {
        val store = store("backup-bigram-entries.db")
        store.learn("Hund", "der")
        store.learn("Hut", "der")
        
        val entries = store.learnedBigramEntries()
        
        assertEquals(2, entries.size)
        assertTrue(entries.contains(DictionaryAssetParser.Bigram("der", "hund", 1L)))
        assertTrue(entries.contains(DictionaryAssetParser.Bigram("der", "hut", 1L)))
        store.close()
    }
    
    @Test
    fun learnedTrigramEntriesReturnsEveryLearnedTrigramRow() {
        val store = store("backup-trigram-entries.db")
        store.learn("Nachbar", "der", "ist")
        store.learn("Nachbar", "der", "ist")
        
        val entries = store.learnedTrigramEntries()
        
        assertEquals(1, entries.size)
        assertEquals(TrigramEntry("ist", "der", "nachbar", 2L), entries.single())
        store.close()
    }
    
    @Test
    fun userBlacklistEntriesExcludesBundledEntries() {
        val store = store("backup-user-blacklist.db")
        store.blacklist("due", BlacklistCategory.BUNDLED, BlacklistOrigin.BUNDLED_SEED, 1L)
        store.blacklist("unwort", BlacklistCategory.USER, BlacklistOrigin.GESTURE_G04, 2L)
        
        assertEquals(
            listOf(BlacklistEntry("unwort", BlacklistCategory.USER, BlacklistOrigin.GESTURE_G04, 2L)),
            store.userBlacklistEntries()
        )
        store.close()
    }
    
    @Test
    fun pendingBlacklistEntriesReturnsEveryMark() {
        val store = store("backup-pending-entries.db")
        store.markPendingBlacklist("aks", 111L)
        store.markPendingBlacklist("bla", 222L)
        
        val entries = store.pendingBlacklistEntries().associate { it.word to it.timestampMillis }
        
        assertEquals(mapOf("aks" to 111L, "bla" to 222L), entries)
        store.close()
    }
    
    @Test
    fun restoreLearnedWordKeepsTheHigherFrequency() {
        val store = store("restore-learned-word.db")
        store.learn("aks", null)
        
        store.restoreLearnedWord("aks", 4L, emptySet())
        store.restoreLearnedWord("aks", 4L, emptySet())
        assertEquals(4L, store.learnedWords().single { it.word == "aks" }.frequency)
        
        store.restoreLearnedWord("aks", 2L, emptySet())
        assertEquals(4L, store.learnedWords().single { it.word == "aks" }.frequency)
        store.close()
    }
    
    @Test
    fun restoreLearnedWordCreatesAFreshEntryWhenNotYetKnown() {
        val store = store("restore-learned-word-fresh.db")
        
        store.restoreLearnedWord("aks", 3L, emptySet())
        
        assertEquals(3L, store.learnedWords().single { it.word == "aks" }.frequency)
        store.close()
    }
    
    @Test
    fun restoreLearnedBigramKeepsTheHigherCount() {
        val store = store("restore-learned-bigram.db")
        store.learn("Hund", "der")
        
        store.restoreLearnedBigram("der", "hund", 4L)
        store.restoreLearnedBigram("der", "hund", 2L)
        
        assertEquals(4L, store.bigramFrequency("der", "hund"))
        store.close()
    }
    
    @Test
    fun restoreLearnedTrigramKeepsTheHigherCount() {
        val store = store("restore-learned-trigram.db")
        store.learn("Nachbar", "der", "ist")
        
        store.restoreLearnedTrigram("ist", "der", "nachbar", 4L)
        store.restoreLearnedTrigram("ist", "der", "nachbar", 2L)
        
        assertEquals(4L, store.trigramFrequency("ist", "der", "nachbar"))
        store.close()
    }
    
    @Test
    fun learnedHyphenCompoundsByPrefixFindsAMatchingCompound() {
        val store = store("hyphen-compound-prefix.db")
        store.learn("Trogata-Team", null)
        
        val matches = store.learnedHyphenCompoundsByPrefix("trog", 10)
        
        assertEquals(listOf("Trogata-Team"), matches.map { it.word })
        store.close()
    }
    
    @Test
    fun learnedHyphenCompoundsByPrefixExcludesAnOrdinaryLearnedWordWithoutAHyphen() {
        val store = store("hyphen-compound-prefix-exclude.db")
        store.learn("Trogata", null)
        
        assertEquals(emptyList<String>(), store.learnedHyphenCompoundsByPrefix("trog", 10))
        store.close()
    }
    
    @Test
    fun learnedHyphenCompoundsByPrefixOrdersByDescendingFrequency() {
        val store = store("hyphen-compound-prefix-order.db")
        store.learn("Trogata-Team", null)
        store.learn("Trogata-Abteilung", null)
        store.learn("Trogata-Abteilung", null)
        
        val matches = store.learnedHyphenCompoundsByPrefix("trog", 10)
        
        assertEquals(listOf("Trogata-Abteilung", "Trogata-Team"), matches.map { it.word })
        store.close()
    }
    
    @Test
    fun recaseLearnedWordChangesCasingWhileKeepingFrequencyAndPos() {
        val store = store("recase-learned-word.db")
        store.learn("msci", null)
        store.learn("msci", null)
        
        store.recaseLearnedWord("msci", "MSCI")
        
        val entry = store.learnedWords().single()
        assertEquals("MSCI", entry.word)
        assertEquals(2L, entry.frequency)
        store.close()
    }
    
    @Test
    fun recaseLearnedWordIsANoOpWhenTheWordIsNotLearned() {
        val store = store("recase-learned-word-missing.db")
        
        store.recaseLearnedWord("nachbar", "Nachbar")
        
        assertTrue(store.learnedWords().isEmpty())
        store.close()
    }
    
    /**
     * D-465: the prefix query became a half-open key range so SQLite can actually use its own index on
     * wkey - `LIKE` could not, being case-insensitive against a BINARY-collated index, and fell back to a
     * full scan of the whole lexicon on every keystroke. These cases pin the *behaviour* that replacement
     * has to preserve, since the change is invisible to every existing test (they all pass either way).
     */
    @Test
    fun unigramsByPrefixReturnsExactlyTheWordsCarryingThatPrefix() {
        val store = store("prefix-range.db")
        store.putWord(WordEntry("be", 5L))
        store.putWord(WordEntry("beben", 4L))
        store.putWord(WordEntry("bergen", 3L))
        store.putWord(WordEntry("bd", 9L))
        store.putWord(WordEntry("bf", 9L))
        store.putWord(WordEntry("azubi", 9L))
        
        val words = store.unigramsByPrefix("be", 10).map { it.word }.sorted()
        
        // The prefix itself is a match; the immediate neighbours on either side must not leak in.
        assertEquals(listOf("be", "beben", "bergen"), words)
        store.close()
    }
    
    @Test
    fun unigramsByPrefixStaysCaseInsensitiveForTheQuery() {
        val store = store("prefix-range-case.db")
        store.putWord(WordEntry("Berlin", 7L))
        
        assertEquals(listOf("Berlin"), store.unigramsByPrefix("BER", 10).map { it.word })
        assertEquals(listOf("Berlin"), store.unigramsByPrefix("ber", 10).map { it.word })
        store.close()
    }
    
    @Test
    fun unigramsByPrefixFindsAWordWhoseNextCharacterIsHighInTheBmp() {
        // The range's own upper bound is U+FFFF, so everything below it must still be reachable - an umlaut
        // or ß right after the prefix is the everyday case this must never regress (see the guiding
        // principle in spec §1).
        val store = store("prefix-range-bmp.db")
        store.putWord(WordEntry("straße", 6L))
        store.putWord(WordEntry("stück", 5L))
        store.putWord(WordEntry("stand", 4L))
        
        assertEquals(listOf("straße"), store.unigramsByPrefix("stra", 10).map { it.word })
        assertEquals(listOf("stück"), store.unigramsByPrefix("stü", 10).map { it.word })
        assertEquals(listOf("straße", "stück", "stand").sorted(), store.unigramsByPrefix("st", 10).map { it.word }.sorted())
        store.close()
    }
    
    @Test
    fun unigramsByPrefixStillRanksByFrequencyAndHonoursTheLimit() {
        val store = store("prefix-range-rank.db")
        store.putWord(WordEntry("bau", 10L))
        store.putWord(WordEntry("baum", 30L))
        store.putWord(WordEntry("bauer", 20L))
        
        assertEquals(listOf("baum", "bauer"), store.unigramsByPrefix("bau", 2).map { it.word })
        store.close()
    }
    
    @Test
    fun unigramsByPrefixReturnsNothingForAPrefixNoWordCarries() {
        val store = store("prefix-range-empty.db")
        store.putWord(WordEntry("haus", 4L))
        
        assertTrue(store.unigramsByPrefix("xyz", 10).isEmpty())
        store.close()
    }
    
    @Test
    fun blacklistProvenanceRoundTripsAndSurvivesAReBlacklist() {
        val store = store("blacklist-provenance.db")
        
        store.blacklist("unwort", BlacklistCategory.USER, BlacklistOrigin.ESCALATION, 1234L)
        assertEquals(
            BlacklistEntry("unwort", BlacklistCategory.USER, BlacklistOrigin.ESCALATION, 1234L),
            store.blacklistEntry("UNWORT")
        )
        
        // D-488: the idempotent D-278 reseed (and any repeat write) must not reset when/how the row
        // came to be - only the category updates.
        store.blacklist("unwort", BlacklistCategory.BUNDLED, BlacklistOrigin.BUNDLED_SEED, 9999L)
        assertEquals(
            BlacklistEntry("unwort", BlacklistCategory.BUNDLED, BlacklistOrigin.ESCALATION, 1234L),
            store.blacklistEntry("unwort")
        )
        assertEquals(1, store.blacklistedEntries().size)
        store.close()
    }
    
    @Test
    fun casingBlacklistRoundTripsCaseSensitivelyAndNeverTouchesTheFoldedTable() {
        val store = store("blacklist-casing.db")
        
        store.blacklistCasing("Fröhlich", BlacklistOrigin.CAPS_REJECT, 1234L)
        assertEquals(
            BlacklistEntry("Fröhlich", BlacklistCategory.USER, BlacklistOrigin.CAPS_REJECT, 1234L),
            store.casingBlacklistEntry("Fröhlich")
        )
        // The entire point (D-606): the veto is exact-match only - no casing folds into it, and no
        // folded lookup ever consults it.
        assertTrue(store.isCasingBlacklisted("Fröhlich"))
        assertFalse(store.isCasingBlacklisted("fröhlich"))
        assertFalse(store.isCasingBlacklisted("FRÖHLICH"))
        assertFalse(store.isBlacklisted("fröhlich"))
        assertFalse(store.isBlacklisted("Fröhlich"))
        assertTrue(store.blacklistedWords().isEmpty())
        
        // D-606: the provenance contract mirrors blacklist()'s own - a repeat write keeps the original.
        store.blacklistCasing("Fröhlich", BlacklistOrigin.BACKUP_IMPORT, 9999L)
        assertEquals(BlacklistOrigin.CAPS_REJECT, store.casingBlacklistEntry("Fröhlich")?.origin)
        assertEquals(1234L, store.casingBlacklistEntry("Fröhlich")?.addedAtMillis)
        assertEquals(1, store.casingBlacklistedEntries().size)
        
        // The editor's removal path re-admits the surface.
        store.unblacklistCasing("Fröhlich")
        assertFalse(store.isCasingBlacklisted("Fröhlich"))
        assertNull(store.casingBlacklistEntry("Fröhlich"))
        store.close()
    }
    
    @Test
    fun preD606DatabasesGetTheCasingTableAdditivelyOnFirstOpen() {
        // Build a pre-D-606 database by hand - exactly the on-disk shape an already-installed device
        // carries: every table of the previous schema, no blacklist_casing anywhere.
        val context = RuntimeEnvironment.getApplication()
        val name = "blacklist-casing-migration.db"
        context.deleteDatabase(name)
        val oldDb = context.openOrCreateDatabase(name, android.content.Context.MODE_PRIVATE, null)
        oldDb.execSQL("CREATE TABLE words (wkey TEXT PRIMARY KEY, word TEXT NOT NULL, freq INTEGER NOT NULL, pos TEXT NOT NULL, lemma TEXT)")
        oldDb.execSQL("CREATE TABLE bigrams (prevkey TEXT NOT NULL, wkey TEXT NOT NULL, count INTEGER NOT NULL, PRIMARY KEY (prevkey, wkey))")
        oldDb.execSQL("CREATE TABLE blacklist (wkey TEXT PRIMARY KEY, category TEXT NOT NULL, origin TEXT, added_at INTEGER)")
        oldDb.execSQL("CREATE TABLE learned (wkey TEXT PRIMARY KEY, word TEXT NOT NULL, freq INTEGER NOT NULL, pos TEXT NOT NULL, last_touched INTEGER NOT NULL DEFAULT 0, lemma TEXT)")
        oldDb.execSQL("CREATE TABLE learned_bigrams (prevkey TEXT NOT NULL, wkey TEXT NOT NULL, count INTEGER NOT NULL, last_touched INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (prevkey, wkey))")
        oldDb.execSQL("CREATE TABLE learned_trigrams (w1key TEXT NOT NULL, w2key TEXT NOT NULL, wkey TEXT NOT NULL, count INTEGER NOT NULL, last_touched INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (w1key, w2key, wkey))")
        oldDb.execSQL("CREATE TABLE pending_blacklist (wkey TEXT PRIMARY KEY, ts INTEGER NOT NULL)")
        oldDb.execSQL("CREATE TABLE meta (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
        oldDb.version = 1
        oldDb.close()
        
        val store = store(name)
        
        // The additive CREATE TABLE IF NOT EXISTS must have brought the table up without any destructive
        // version bump, and the first rejection writes and reads straight through.
        store.blacklistCasing("Jetzt", BlacklistOrigin.CAPS_REJECT, 777L)
        assertTrue(store.isCasingBlacklisted("Jetzt"))
        assertFalse(store.isCasingBlacklisted("jetzt"))
        store.close()
    }
    
    @Test
    fun preD488BlacklistRowsMigrateToUnknownProvenanceWithoutAnyBackfill() {
        // Build a pre-D-488 database by hand: the old two-column blacklist table with one row, exactly
        // what an already-installed device has on disk before this version's first store open.
        val context = RuntimeEnvironment.getApplication()
        val name = "blacklist-migration.db"
        context.deleteDatabase(name)
        val oldDb = context.openOrCreateDatabase(name, android.content.Context.MODE_PRIVATE, null)
        // Every table in its pre-D-488 shape (all other migrations already applied - exactly what an
        // already-installed device has on disk), plus the old two-column blacklist table with one row.
        oldDb.execSQL("CREATE TABLE words (wkey TEXT PRIMARY KEY, word TEXT NOT NULL, freq INTEGER NOT NULL, pos TEXT NOT NULL, lemma TEXT)")
        oldDb.execSQL("CREATE TABLE bigrams (prevkey TEXT NOT NULL, wkey TEXT NOT NULL, count INTEGER NOT NULL, PRIMARY KEY (prevkey, wkey))")
        oldDb.execSQL("CREATE TABLE blacklist (wkey TEXT PRIMARY KEY, category TEXT NOT NULL)")
        oldDb.execSQL("CREATE TABLE learned (wkey TEXT PRIMARY KEY, word TEXT NOT NULL, freq INTEGER NOT NULL, pos TEXT NOT NULL, last_touched INTEGER NOT NULL DEFAULT 0, lemma TEXT)")
        oldDb.execSQL("CREATE TABLE learned_bigrams (prevkey TEXT NOT NULL, wkey TEXT NOT NULL, count INTEGER NOT NULL, last_touched INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (prevkey, wkey))")
        oldDb.execSQL("CREATE TABLE learned_trigrams (w1key TEXT NOT NULL, w2key TEXT NOT NULL, wkey TEXT NOT NULL, count INTEGER NOT NULL, last_touched INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (w1key, w2key, wkey))")
        oldDb.execSQL("CREATE TABLE pending_blacklist (wkey TEXT PRIMARY KEY, ts INTEGER NOT NULL)")
        oldDb.execSQL("CREATE TABLE meta (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
        oldDb.execSQL("INSERT INTO blacklist (wkey, category) VALUES ('unwort', 'USER')")
        // user_version at the current DATABASE_VERSION, so the helper opens this as an UP-TO-DATE
        // database (no onCreate, no onUpgrade - the version stays 1) and only init's additive column
        // migration runs. Left at 0, the framework would treat the file as brand-new and call
        // onCreate, whose CREATE TABLE then collides with the hand-made table.
        oldDb.version = 1
        oldDb.close()
        
        val store = store(name)
        
        // The guarded ALTER must have added both columns without touching the row, and the row must
        // read back as "unknown origin, no timestamp" - never crash, never guess a fake provenance.
        assertEquals(
            BlacklistEntry("unwort", BlacklistCategory.USER, BlacklistOrigin.UNKNOWN, 0L),
            store.blacklistEntry("unwort")
        )
        assertTrue(store.isBlacklisted("unwort"))
        store.close()
    }
    
    @Test
    fun blacklistSetFollowsWritesFromEveryInstanceOnTheSameFile() {
        val service = store("bl-shared.db")
        val editor = store("bl-shared.db")
        assertFalse(service.isBlacklisted("Unwort"))
        
        editor.blacklist("Unwort", BlacklistCategory.USER)
        assertTrue(service.isBlacklisted("unwort"))
        assertEquals(BlacklistCategory.USER, service.blacklistCategory("UNWORT"))
        
        service.unblacklist("unwort")
        assertFalse(service.isBlacklisted("unwort"))
        assertFalse(editor.isBlacklisted("unwort"))
        assertNull(editor.blacklistEntry("unwort"))
        
        service.blacklist("zwei", BlacklistCategory.BUNDLED)
        service.blacklist("zwei", BlacklistCategory.USER)
        assertEquals(BlacklistCategory.USER, editor.blacklistCategory("zwei"))
        assertEquals(listOf("zwei"), service.blacklistedWords())
        service.close()
        editor.close()
    }
    
    @Test
    fun blacklistIsLoadedFromAnExistingDatabaseAtOpen() {
        val first = store("bl-reopen.db")
        first.blacklist("alt", BlacklistCategory.USER)
        first.close()
        
        val second = store("bl-reopen.db")
        assertTrue(second.isBlacklisted("alt"))
        assertFalse(second.isBlacklisted("neu"))
        second.close()
    }
    
    @Test
    fun cachedWordReadsFollowEveryWrite() {
        val service = store("rows.db")
        val editor = store("rows.db")
        service.putWord(WordEntry("hund", 3L, setOf(PartOfSpeech.NOUN)))
        assertEquals(3L, service.frequencyOf("Hund"))
        assertNull(service.learnedFrequencyOf("hund"))
        
        service.learn("Hund", "der")
        assertEquals(4L, service.frequencyOf("hund"))
        assertEquals("Hund", service.entryOf("hund")?.word)
        assertEquals(1L, service.learnedFrequencyOf("hund")?.frequency)
        assertEquals("Hund", service.learnedCasingOf("hund"))
        assertEquals("hund", service.bundledCasingOf("HUND"))
        assertEquals(setOf(PartOfSpeech.NOUN), service.partsOfSpeech("hund"))
        
        editor.forget("hund")
        assertEquals(3L, service.frequencyOf("hund"))
        assertNull(service.learnedCasingOf("hund"))
        
        assertFalse(service.isKnownWord("katze"))
        editor.learn("katze", null)
        assertTrue(service.isKnownWord("katze"))
        assertFalse(service.isBundledWord("katze"))
        service.close()
        editor.close()
    }
    
    @Test
    fun writeGenerationMovesOnWritesOnly() {
        val store = store("generation.db")
        val start = store.writeGeneration()
        store.isKnownWord("x")
        store.bigramFrequency("a", "b")
        assertEquals(start, store.writeGeneration())
        store.learn("x", "a")
        val afterLearn = store.writeGeneration()
        assertTrue(afterLearn > start)
        store.blacklist("x", BlacklistCategory.USER)
        assertTrue(store.writeGeneration() > afterLearn)
        store.close()
    }
    
    @Test
    fun compiledBigramLookupsSurviveCloseAndMissingRows() {
        val store = store("bigram-stmt.db")
        store.putBigram("vielen", "Dank", 7L)
        assertEquals(7L, store.bigramFrequency("Vielen", "dank"))
        assertEquals(0L, store.bigramFrequency("vielen", "spass"))
        store.close()
        
        assertEquals(7L, store.bundledBigramFrequency("vielen", "dank"))
        store.learn("dank", "vielen")
        assertEquals(1L, store.learnedBigramFrequency("vielen", "dank"))
        assertEquals(8L, store.bigramFrequency("vielen", "dank"))
        store.close()
    }
    
    @Test
    fun writeTransactionCommitsTogetherAndInvalidatesCachedRows() {
        val store = store("write-tx.db")
        assertFalse(store.isKnownWord("haus"))
        val before = store.writeGeneration()
        store.inWriteTransaction {
            store.learn("haus", "das")
            store.learn("haus", "das")
        }
        assertTrue(store.writeGeneration() > before)
        assertEquals(2L, store.frequencyOf("haus"))
        assertEquals(2L, store.learnedBigramFrequency("das", "haus"))
        store.close()
    }
    
    @Test
    fun writeTransactionRollsBackWhenItThrows() {
        val store = store("write-tx-rollback.db")
        val result = runCatching {
            store.inWriteTransaction {
                store.learn("maus", null)
                throw IllegalStateException("boom")
            }
        }
        assertTrue(result.isFailure)
        assertFalse(store.isKnownWord("maus"))
        store.close()
    }
    
    // D-639: the learned-words stock purge - exact-surface rows die, casing overrides and editor-flagged
    // rows survive, bigrams/blacklist/pending are untouched, the affected wkeys come back for the caller's
    // pending reset.
    
    @Test
    fun purgeLearnedCoveredByBundledDeletesOnlyTheExactSurface() {
        val store = store("stock-purge-exact.db")
        store.putWord(WordEntry("hund", 3L))
        store.learn("hund", "der")
        store.learn("flauschbeere", "die")
        
        val purged = store.purgeLearnedCoveredByBundled()
        
        assertEquals(listOf("hund"), purged)
        assertFalse(store.learnedWords().any { it.word == "hund" })
        assertTrue(store.learnedWords().any { it.word == "flauschbeere" })
        // The stock entry itself is untouched - "hund" stays known via the bundled table.
        assertTrue(store.isKnownWord("hund"))
        // Idempotent: a second pass finds nothing.
        assertTrue(store.purgeLearnedCoveredByBundled().isEmpty())
        store.close()
    }
    
    @Test
    fun purgeLearnedCoveredByBundledDeletesAFirstLetterVariantAndReadsStockTags() {
        val store = store("stock-purge-casing.db")
        store.putWord(WordEntry("hund", 3L, setOf(PartOfSpeech.NOUN)))
        // D-691: only the first letter differs, and nobody chose that deliberately.
        store.learn("Hund", "der")
        
        assertEquals(setOf(PartOfSpeech.NOUN), store.bundledPartsOfSpeechOf("hund"))
        assertNull(store.bundledPartsOfSpeechOf("flauschbeere"))
        
        assertEquals(listOf("hund"), store.purgeLearnedCoveredByBundled())
        assertNull(store.learnedCasingOf("hund"))
        store.close()
    }
    
    @Test
    fun purgeLearnedCoveredByBundledKeepsAUserEditedRow() {
        val store = store("stock-purge-flag.db")
        store.putWord(WordEntry("hund", 3L))
        store.putWord(WordEntry("katze", 4L))
        store.learn("hund", "der")
        store.learn("katze", "die")
        // Only "hund" was deliberately corrected in the editor (the flag's only writer).
        store.setLearnedCategories("hund", setOf(PartOfSpeech.NOUN))
        store.markLearnedUserEdited("hund")
        
        val purged = store.purgeLearnedCoveredByBundled()
        
        assertEquals(listOf("katze"), purged)
        assertTrue(store.learnedWords().any { it.word == "hund" })
        assertFalse(store.learnedWords().any { it.word == "katze" })
        store.close()
    }
    
    @Test
    fun purgeLearnedCoveredByBundledDeletesAUserEditedRowThatEqualsTheStockEntry() {
        // D-691: nothing of the user's correction is left to protect; the order of the categories does not matter.
        val store = store("stock-purge-flag-same.db")
        store.putWord(WordEntry("hund", 3L, setOf(PartOfSpeech.NOUN, PartOfSpeech.OTHER)))
        store.learn("hund", "der")
        store.setLearnedCategories("hund", linkedSetOf(PartOfSpeech.OTHER, PartOfSpeech.NOUN))
        store.markLearnedUserEdited("hund")
        
        assertEquals(listOf("hund"), store.purgeLearnedCoveredByBundled())
        assertTrue(store.learnedWords().isEmpty())
        assertTrue(store.isKnownWord("hund"))
        store.close()
    }
    
    @Test
    fun purgeLearnedCoveredByBundledKeepsLearnedBigramsAndTheBlacklist() {
        val store = store("stock-purge-keep.db")
        store.putWord(WordEntry("hund", 3L))
        store.learn("hund", "der")
        store.blacklist("hund", BlacklistCategory.USER)
        
        store.purgeLearnedCoveredByBundled()
        
        // The unigram row died, but the personal context row and the rejection both stay.
        assertFalse(store.learnedWords().any { it.word == "hund" })
        assertEquals(1L, store.learnedBigramFrequency("der", "hund"))
        assertNotNull(store.blacklistEntry("hund"))
        store.close()
    }
    
    @Test
    fun userEditedFlagSurvivesReinforceUnlearnAndRecase() {
        val store = store("stock-purge-flag-carry.db")
        store.putWord(WordEntry("hund", 9L))
        store.learn("Hund", "der")
        store.setLearnedCategories("hund", setOf(PartOfSpeech.NOUN))
        store.markLearnedUserEdited("hund")
        // Reinforcement and decrement both rewrite the whole row - the flag must ride along.
        store.learn("Hund", "der")
        store.unlearn("Hund", "der")
        // Re-casing onto the exact stock surface turns the row into a purge target - the carried flag
        // is the only thing keeping it alive now.
        store.recaseLearnedWord("Hund", "hund")
        
        assertTrue(store.purgeLearnedCoveredByBundled().isEmpty())
        assertEquals("hund", store.learnedCasingOf("hund"))
        store.close()
    }
    
    @Test
    fun d547CasingOverrideSurvivesThePurgeOnceConfirmedWithItsBundledReadings() {
        val store = store("stock-purge-d547.db")
        store.putWord(WordEntry("jetzt", 5L, setOf(PartOfSpeech.OTHER)))
        
        store.learn("Jetzt", null, seedFrequency = 3L, categoryHint = PartOfSpeech.NOUN)
        
        // D-547: the fresh override entry carries the stock readings alongside the hint. D-691: it only survives the purge
        // because the user saved it, and not in thorough mode.
        store.markLearnedUserEdited("Jetzt")
        assertTrue(store.purgeLearnedCoveredByBundled().isEmpty())
        assertEquals("Jetzt", store.learnedCasingOf("jetzt"))
        assertEquals(setOf(PartOfSpeech.NOUN, PartOfSpeech.OTHER), store.partsOfSpeech("jetzt"))
        assertEquals(listOf("jetzt"), store.purgeLearnedCoveredByBundled(thorough = true))
        store.close()
    }
    
    @Test
    fun stockPurgeSweepFollowsTheThoroughSetting() {
        val context = RuntimeEnvironment.getApplication()
        val store = store("stock-purge-setting.db")
        store.putWord(WordEntry("Tk", 3L, setOf(PartOfSpeech.NOUN)))
        store.learn("TK", "die")
        store.putWord(WordEntry("vielleicht", 3L, setOf(PartOfSpeech.OTHER)))
        store.learn("Vielleicht", null, categoryHint = PartOfSpeech.NOUN)
        store.markLearnedUserEdited("Vielleicht")
        
        SettingsStore.prefs(context).edit().putBoolean(SettingsStore.KEY_THOROUGH_STOCK_CLEANUP, false).commit()
        assertTrue(LearnedStockPurge.sweep(context, store).isEmpty())
        SettingsStore.prefs(context).edit().remove(SettingsStore.KEY_THOROUGH_STOCK_CLEANUP).commit()
        assertEquals("on by default", listOf("vielleicht"), LearnedStockPurge.sweep(context, store))
        assertEquals("other capitals stay", "TK", store.learnedCasingOf("tk"))
        store.close()
    }
    
    @Test
    fun stockPurgeSweepResetsPendingCountsOfPurgedWords() {
        val context = RuntimeEnvironment.getApplication()
        val store = store("stock-purge-sweep.db")
        store.putWord(WordEntry("hund", 3L))
        store.learn("hund", "der")
        PendingLearnStore.increment(context, "hund")
        PendingLearnStore.increment(context, "hund")
        assertEquals(2, PendingLearnStore.count(context, "hund"))
        
        val purged = LearnedStockPurge.sweep(context, store)
        
        assertEquals(listOf("hund"), purged)
        assertFalse(store.learnedWords().any { it.word == "hund" })
        // The now-bundled word needs no promotion any more - its accumulated count is gone.
        assertEquals(0, PendingLearnStore.count(context, "hund"))
        store.close()
    }
    
    @Test
    fun learnedWordsCarriesTheLemmaLinkAndRestoreFillsAnEmptyOne() {
        val store = store("learned-lemma.db")
        store.learn("Nachbar", "der")
        store.setLearnedLemma("nachbar", "nachbar-base")
        
        // D-641 M3: the backup export's read now selects the lemma column, so the families leave the
        // device with the row.
        assertEquals("nachbar-base", store.learnedWords().single().lemma)
        
        // A restore into an entry WITHOUT a local link fills it from the imported row...
        val fresh = store("learned-lemma-import.db")
        fresh.restoreLearnedWord("Nachbar", 5L, setOf(PartOfSpeech.NOUN), "nachbar-base")
        assertEquals("nachbar-base", fresh.learnedWords().single().lemma)
        
        // ...while an entry WITH a local link keeps it - the manual editor correction is never
        // overwritten (Tier3FamilyApplier's own caution, one call site later).
        fresh.restoreLearnedWord("Nachbar", 5L, setOf(PartOfSpeech.NOUN), "foreign-link")
        assertEquals("nachbar-base", fresh.learnedWords().single().lemma)
        assertEquals(5L, fresh.learnedWords().single().frequency)
        store.close()
        fresh.close()
    }
    
    @Test
    fun aRareWordIsFoundByAnInitialThatSoundsAlike() {
        // D-724: 400 more frequent words with k would push "Kabel" out of a neighbour's bucket (300 seats).
        val store = store("d724-initial.db")
        for (i in 1..400) {
            store.putWord(WordEntry("kq%03d".format(i), 900L, emptySet()))
        }
        store.putWord(WordEntry("Kabel", 588L, emptySet()))
        
        assertEquals("Kabel", DictionarySuggestionProvider(store, diacriticFolding = Umlaut).autocorrectFor("Cabel", null))
        store.close()
    }
}
