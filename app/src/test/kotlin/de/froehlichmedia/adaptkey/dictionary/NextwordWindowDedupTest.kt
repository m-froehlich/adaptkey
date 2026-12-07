// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import de.froehlichmedia.adaptkey.language.GermanRules
import de.froehlichmedia.adaptkey.suggestion.Umlaut
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * D-603: the next-word window dedups fold-variant duplicates to one slot. The learned overlay and
 * the bundled rows are the same candidate at different surfaces (a learned "Der" over the bundled
 * "der" row, "Gäste"/"Gaste", trigram path vs. bigram path) - before the fix each surface burned
 * its own window slot, and on a real device with months of history that floods the window with
 * die/Der + in/In + das/Das-style pairs while the genuinely next-ranked bundled candidate falls out
 * (History §593's device reading; the user's call to soften the both-surfaces rule for this window:
 * once an n-gram exists for one surface, only that surface is offered - the higher-scoring surface
 * wins and keeps its word). Chip typing keeps its own surface rules (S-02/D-196 untouched).
 *
 * The fold-variant pair ("Gäste" vs. "Gaste": distinct wkeys, identical after `Umlaut.fold`) is the
 * deterministic in-store stand-in for the device's learned-vs-bundled case duplicates - same dedup
 * code path (`DictionarySuggestionProvider.orderedContinuations`), same fold comparison.
 *
 * D-617 adds the surface side of the same window: §597's bundled-casing resolution stays for
 * corpus-owned continuations (bundled bigram carries prev->word), while a personal-only one keeps
 * the learned entry's own casing - the deliberately typed D-439 surface the bundled adjective's
 * lowercase must not erase.
 */
class NextwordWindowDedupTest {

    private fun store(): InMemoryDictionaryStore {
        val store = InMemoryDictionaryStore()
        store.putWord(WordEntry("wie", 50000, setOf(PartOfSpeech.OTHER)))
        store.putWord(WordEntry("Gäste", 5870, setOf(PartOfSpeech.OTHER)))
        store.putWord(WordEntry("Gaste", 900, setOf(PartOfSpeech.OTHER)))
        store.putWord(WordEntry("toll", 2500, setOf(PartOfSpeech.OTHER)))
        store.putBigram("wie", "Gäste", 5870)
        store.putBigram("wie", "Gaste", 900)
        store.putBigram("wie", "toll", 2500)
        return store
    }

    private fun provider(store: InMemoryDictionaryStore) = DictionarySuggestionProvider(
        store,
        languageRules = GermanRules,
        diacriticFolding = Umlaut,
    )

    @Test
    fun `fold-variant continuations share one window slot`() {
        val list = provider(store()).nextWordSuggestions("wie", null)
        val folded = list.map { Umlaut.fold(it.word.lowercase()) }
        assertEquals(folded.size, folded.toSet().size, "duplicate fold-variants in the window: $list")
        assertFalse(list.any { it.word == "Gaste" }, "the losing surface must not surface: $list")
    }

    @Test
    fun `the higher scoring surface keeps its word and the freed slot goes to the next candidate`() {
        val list = provider(store()).nextWordSuggestions("wie", null)
        assertEquals("Gäste", list.first().word)
        assertEquals("toll", list[1].word)
    }

    @Test
    fun `next-word surfaces resolve to the bundled casing, not the typed learned casing`() {
        val store = InMemoryDictionaryStore()
        store.putWord(WordEntry("wie", 50000, setOf(PartOfSpeech.OTHER)))
        store.putWord(WordEntry("der", 3078, setOf(PartOfSpeech.OTHER)))
        store.putBigram("wie", "der", 3078)
        // D-264: the learned entry keeps the casing actually typed (a sentence-start "Der")
        store.learn("Der", "wie", null, seedFrequency = 0, categoryHint = null)
        val list = provider(store).nextWordSuggestions("wie", null)
        assertFalse(
            list.any { it.word == "Der" },
            "the typed learned casing must not surface in the next-word window: $list"
        )
        assertTrue(
            list.any { it.word == "der" },
            "the bundled dictionary's own spelling surfaces: $list"
        )
    }

    @Test
    fun `a mature learned set cannot starve the bundled continuations out of the window`() {
        val store = InMemoryDictionaryStore()
        store.putWord(WordEntry("wie", 50000, setOf(PartOfSpeech.OTHER)))
        store.putWord(WordEntry("geht's", 2400, setOf(PartOfSpeech.OTHER)))
        store.putBigram("wie", "geht's", 2400)
        // a mature device: 15 learned wie-continuations (>= the 12-candidate window), none of them geht's
        repeat(15) { i ->
            val w = "word$i"
            store.putWord(WordEntry(w, 100, setOf(PartOfSpeech.OTHER)))
            store.learn(w, "wie", null, seedFrequency = 0, categoryHint = null)
        }
        val list = provider(store).nextWordSuggestions("wie", null)
        assertTrue(
            list.any { it.word == "geht's" },
            "bundled wie->geht's starved out of the window by the learned set: $list"
        )
        assertEquals(
            "geht's", list.first().word,
            "bundled 2400 must outrank the learned-boost shares in the score merge: $list"
        )
    }

    @Test
    fun `D-617 a personal-only bigram keeps the learned entry's own casing`() {
        // The user's device state: the bundled corpus carries NO bigram rows for "Marvin" at all, so
        // the (Marvin -> Fröhlich) continuation is carried by the learned bigram table alone, and the
        // learned entry's casing is the deliberately typed D-439 surface (the surname, typed
        // capitalized mid-sentence - the bundled dictionary only knows the adjective "fröhlich").
        // §597's unconditional bundled-casing resolution erased exactly this surface; the window must
        // keep the learned casing for a personal-only continuation (show = commit, D-196: the tap
        // commits the shown surface for next-word chips, D-440-followup).
        val store = InMemoryDictionaryStore()
        store.putWord(WordEntry("Marvin", 400, setOf(PartOfSpeech.NOUN, PartOfSpeech.PROPER_NOUN)))
        store.putWord(WordEntry("fröhlich", 62, setOf(PartOfSpeech.ADJECTIVE, PartOfSpeech.OTHER)))
        store.learn("Fröhlich", "Marvin", null, seedFrequency = 3, categoryHint = PartOfSpeech.NOUN)
        // guard the fixture: no bundled bigram row may carry marvin -> anything
        assertEquals(0L, store.bundledBigramFrequency("Marvin", "fröhlich"))
        val list = provider(store).nextWordSuggestions("Marvin", null)
        assertTrue(
            list.any { it.word == "Fröhlich" },
            "the deliberately typed learned surname must survive in a personal-only continuation: $list"
        )
        assertFalse(
            list.any { it.word == "fröhlich" },
            "the bundled adjective's lowercase must not replace the learned surface here: $list"
        )
    }

    @Test
    fun `D-629 a bundle-less continuation keeps the learned entry's own casing`() {
        // The reported regression: "MSCI " surfaced the raw lowercase wkey "world". de carries neither
        // an msci bigram nor a "world" entry at all (one store per language - DictionaryLoader's
        // adaptkey_dictionary_<code>.db - so the nl corpus's msci->world row never reaches the German
        // store), so the candidate arrives through the learned bigram alone - and the D-617 shape
        // gated the learnedCasingOf lookup on a bundled entry existing, so the deliberately learned
        // "World" was never even asked. With no bundled entry there is no corpus rival: the learned
        // surface is the only casing evidence, and the bundle-less branch keeps it.
        val store = InMemoryDictionaryStore()
        store.putWord(WordEntry("MSCI", 120, setOf(PartOfSpeech.PROPER_NOUN)))
        store.learn("World", "MSCI", null, seedFrequency = 4, categoryHint = PartOfSpeech.PROPER_NOUN)
        // guard the fixture: no bundled trace of the continuation at all
        assertNull(store.bundledCasingOf("World"))
        assertEquals(0L, store.bundledBigramFrequency("MSCI", "World"))
        val list = provider(store).nextWordSuggestions("MSCI", null)
        assertTrue(
            list.any { it.word == "World" },
            "the learned surface must survive the bundle-less branch: $list"
        )
        assertFalse(
            list.any { it.word == "world" },
            "the raw lowercase wkey must not replace the learned surface here: $list"
        )
    }

    @Test
    fun `D-643 corrected stock proposes the capitalised continuation without any personal evidence`() {
        // The user's rule: the bigram must never suggest the wrong spelling. After the D-643 stock
        // repair the bundled surface itself is the noun ("Dank" as the fold-key entry's own spelling,
        // replacing the lowercase konposition), so the window proposes it with NO learned rows at all -
        // every user, every context, personal evidence or not.
        val store = InMemoryDictionaryStore()
        store.putWord(WordEntry("vielen", 80000, setOf(PartOfSpeech.OTHER)))
        store.putWord(WordEntry("Dank", 945, setOf(PartOfSpeech.NOUN, PartOfSpeech.OTHER)))
        store.putBigram("vielen", "dank", 600)
        // guard the fixture: no personal evidence whatsoever
        assertEquals(0L, store.learnedBigramFrequency("vielen", "Dank"))
        val list = provider(store).nextWordSuggestions("vielen", null)
        assertTrue(
            list.any { it.word == "Dank" },
            "the corrected bundled surface must surface as the continuation: $list"
        )
        assertFalse(
            list.any { it.word == "dank" },
            "the lowercase konposition surface must not survive the repair: $list"
        )
    }
}
