// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import de.froehlichmedia.adaptkey.capitalisation.CapitalisationContext
import de.froehlichmedia.adaptkey.capitalisation.CapitalisationEngine
import de.froehlichmedia.adaptkey.capitalisation.CapsMode
import de.froehlichmedia.adaptkey.language.EnglishRules
import de.froehlichmedia.adaptkey.language.GermanRules
import de.froehlichmedia.adaptkey.suggestion.KeyboardProximityQwerty
import de.froehlichmedia.adaptkey.suggestion.Umlaut
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import java.io.File

/**
 * D-567/D-568/D-569/D-570/D-571/D-573/D-574/D-591 (the english-dictionary-quality plan's M9 and
 * `dictionary-quality-next-level.md`'s M11): evaluation of
 * the plan's outcomes against the *real* bundled English dictionary and the real German dictionary -
 * deliberately an evaluation in the `SplitEvaluationTest`/`FusionEvaluationTest`/
 * `JetztRankingEvaluationTest` sense, not strict unit tests. Each assertion pins an outcome that a
 * dictionary rebuild or a future data edit could silently undo, and whose undoing is exactly what
 * the plan's rounds were for. Skipped when the data trees are not reachable from the test's working
 * directory.
 */
class EnglishDictionaryQualityEvaluationTest {

    companion object {

        private lateinit var enStore: InMemoryDictionaryStore
        private lateinit var enProvider: DictionarySuggestionProvider
        private lateinit var deProvider: DictionarySuggestionProvider
        private lateinit var enFreq: Map<String, Long>
        private lateinit var deFreq: Map<String, Long>
        private lateinit var engine: CapitalisationEngine

        /**
         * D-569: the reviewed homograph whitelist - genuine English words kept on purpose (for them
         * the D-106 veto's suppression is its correct behaviour for English loans inside German
         * text). Lives in `dictionaries/en/veto_victims_whitelist.txt` as the single source of
         * truth, shared with `dictionaries/en/build_en_dict.py`'s verify. The victim census may
         * only ever contain whitelist words: any new victim is EN Rauschen deadening the veto
         * again and must fail here.
         */
        private var vetoVictimWhitelist: Set<String> = emptySet()

        /** D-568: the clean function-word top 25 the artefact sweep produced - pinned exactly. */
        private val PINNED_TOP_25 = listOf(
            "the", "of", "and", "in", "to", "is", "as", "was", "for", "by", "that", "with", "on",
            "from", "his", "are", "it", "an", "at", "he", "or", "which", "be", "were", "this",
        )

        private fun find(vararg candidates: String): File? =
            candidates.map { File(it) }.firstOrNull { it.exists() }

        @JvmStatic
        @BeforeAll
        fun load() {
            val enDict = find(
                "../app/src/main/assets/en/dict.tsv",
                "app/src/main/assets/en/dict.tsv",
                "src/main/assets/en/dict.tsv",
            )
            val deDict = find("../dictionaries/de/dict.tsv", "dictionaries/de/dict.tsv")
            val deBigram = find("../dictionaries/de/bigram.tsv", "dictionaries/de/bigram.tsv")
            val whitelist = find(
                "../dictionaries/en/veto_victims_whitelist.txt",
                "dictionaries/en/veto_victims_whitelist.txt",
            )
            assumeTrue(
                enDict != null && deDict != null && deBigram != null && whitelist != null,
                "dictionary/whitelist data not reachable from ${File(".").absolutePath}",
            )
            vetoVictimWhitelist = whitelist!!
                .readText(Charsets.UTF_8)
                .split("\n")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()

            enStore = InMemoryDictionaryStore()
            val enEntries = mutableListOf<WordEntry>()
            DictionaryAssetParser.parseWords(enDict!!.readText(Charsets.UTF_8)).forEach {
                enStore.putWord(it)
                enEntries.add(it)
            }
            enFreq = enEntries.associate { it.word to it.frequency }
            enProvider = DictionarySuggestionProvider(
                enStore,
                languageRules = EnglishRules,
                keyboardProximity = KeyboardProximityQwerty,
            )
            engine = CapitalisationEngine(enStore)

            val deStore = InMemoryDictionaryStore()
            DictionaryAssetParser.parseWords(deDict!!.readText(Charsets.UTF_8)).forEach {
                deStore.putWord(it)
            }
            // Lower-cased key map, mirroring the D-569 review generator exactly (de surfaces are
            // stored in their canonical casing, e.g. "Dur"/"mit").
            deFreq = DictionaryAssetParser.parseWords(deDict.readText(Charsets.UTF_8))
                .associate { it.word.lowercase() to it.frequency }
            DictionaryAssetParser.parseBigrams(deBigram!!.readText(Charsets.UTF_8))
                .forEach { deStore.putBigram(it.previousWord, it.word, it.count) }
            deProvider = DictionarySuggestionProvider(
                deStore,
                diacriticFolding = Umlaut,
                languageRules = GermanRules,
            )
        }

        private fun ctx(): CapitalisationContext = CapitalisationContext(
            explicitFirstUpper = false,
            sentenceStart = false,
            capsMode = CapsMode.NONE,
            afterHyphen = false,
        )
    }

    @Test
    fun `D-567 the two veto blockers stay gone from the English dictionary`() {
        assertFalse(enProvider.isKnownWord("mut"), "mut must stay removed (D-567)")
        assertFalse(enProvider.isKnownWord("dur"), "dur must stay removed (D-567)")
        assertFalse(enProvider.isKnownWord("muts"), "muts must stay removed (D-567)")
        // ... while the German correction targets stay intact on the German side.
        assertTrue(deFreq.containsKey("dir") && deFreq.containsKey("mit"))
    }

    @Test
    fun `D-567 the silent corrections fire on the German side - mut to mit, dur to dir`() {
        assertEquals("mit", deProvider.autocorrectFor("mut", null), "mut -> mit")
        assertEquals("dir", deProvider.autocorrectFor("dur", null), "dur -> dir")
    }

    @Test
    fun `D-568 the top 25 is the clean function-word list`() {
        val top = enFreq.entries.sortedByDescending { it.value }.take(25).map { it.key }
        assertEquals(PINNED_TOP_25, top, "top-25 drifted - check for artefact rows")
    }

    @Test
    fun `D-569 the veto victim census stays inside the reviewed whitelist`() {
        // D-569 removed every EN Rauschen victim; D-573's raises have meanwhile lifted 23 whitelist
        // members above the <= 20 band entirely (better than whitelist-equality - they are no
        // longer victims at all). The durable invariant: the census may only ever contain reviewed
        // genuine English words, never new Rauschen.
        val victims = enFreq.filter { (word, freq) ->
            freq <= 20 && deFreq[word.lowercase()]?.let { it >= 300 } == true
        }.keys
        assertTrue(
            victims.all { it in vetoVictimWhitelist },
            "new EN Rauschen victims appeared (not on the reviewed whitelist): "
                + victims.filterNot { it in vetoVictimWhitelist },
        )
    }

    @Test
    fun `D-571 dont reaches don't through the D-544 suggestion path`() {
        // The apostrophe insertion is an INDEL (cost 2), so the silent-autocorrect bar stays closed
        // by the cost model - exactly D-544's promise is the SUGGESTION path: "dont" reaches
        // "don't" as the bar's first chip, and "don" prefix-completes to it.
        val chips = enProvider.suggestionsFor(
            "dont", null, includeExpensiveFallbacks = true,
        ).map { it.word }
        assertEquals("don't", chips.firstOrNull(), "dont must chip to don't: $chips")
        val completions = enProvider.suggestionsFor(
            "don", null, includeExpensiveFallbacks = true,
        ).map { it.word }
        assertTrue("don't" in completions, "'don' must complete to don't: $completions")
    }

    @Test
    fun `D-573 the headline confusable pairs stay healed`() {
        // ratio <= 75 keeps every level's known-word override silent (AGGRESSIVE auto = 0.70).
        for ((rare, safe) in listOf("fir" to "for", "tic" to "tis", "wad" to "was")) {
            val rareFreq = enFreq[rare] ?: error("$rare missing from en/dict.tsv")
            val safeFreq = enFreq[safe] ?: error("$safe missing from en/dict.tsv")
            assertTrue(
                rareFreq >= safeFreq.toDouble() / 75.0,
                "$rare($rareFreq) drifted below $safe($safeFreq)/75 - the silent override re-opens",
            )
        }
    }

    @Test
    fun `D-574 china ottoman and sir stay lowercase while american and germans force-cap`() {
        assertEquals("china", engine.capitalise("china", ctx()), "the porcelain stays small")
        assertEquals("ottoman", engine.capitalise("ottoman", ctx()), "the furniture stays small")
        assertEquals("sir", engine.capitalise("sir", ctx()), "'Dear sir' stays small")
        assertEquals("American", engine.capitalise("american", ctx()), "the demonym forces up")
        assertEquals("Germans", engine.capitalise("germans", ctx()), "the demonym plural forces up")
    }

    /**
     * D-591: the colloquial register floors (Q12's EN round) - the same fold-insensitive floor map
     * the gate carries, pinned here as rot-guards with headroom. The floors are the EN anchor bands
     * of the round's census (well 18,471 / now 10,526 / very 9,077 / just 5,846 / always 3,552),
     * kept at de's D-583 figures where the same surface exists there (okay 10,000, OK 4,000).
     */
    @Test
    fun `D-591 the colloquial register floors hold`() {
        val floors = mapOf(
            "gonna" to 10000, "Wanna" to 8000, "OK" to 4000, "okay" to 10000, "really" to 10000,
            "Yeah" to 8000, "Gotta" to 6000, "Kinda" to 4000, "LOL" to 4000, "y'all" to 6000,
            "btw" to 3000, "idk" to 3000, "fyi" to 3000, "omg" to 3000, "haha" to 3000,
            "nope" to 3000, "dunno" to 3000, "c'mon" to 3000, "THX" to 3000, "PLs" to 3000,
            "IMO" to 3000,
            "BRB" to 2000, "NGL" to 2000, "tbh" to 2000, "asap" to 2000,
        )
        for ((word, floor) in floors) {
            val freq = enFreq[word] ?: error("$word missing from en/dict.tsv (D-591)")
            assertTrue(freq >= floor, "$word($freq) drifted below its D-591 floor $floor")
        }
    }

    /**
     * D-591: the ten surfaces that were MISSING entirely complete at rank 1 (their Vorher state
     * was the junk-chip fallback: btw->[BTS, bow, BT], idk->[id, JDK, ISO], fyi->[FBI, Fi, chi],
     * nope->[hope, Pope, note] with the wrong silent `hope`, asap->[swap, SAP, ASP], c'mon []
     * ...), and `thx` (lifted 10 -> 3,000) overtakes the fuzzy giant `the` it used to lose to.
     */
    @Test
    fun `D-591 the chat abbreviation surfaces complete at rank 1`() {
        for (typed in listOf(
            "btw", "idk", "fyi", "tbh", "omg", "haha", "nope", "dunno", "c'mon", "asap",
            "thx", "pls", "ok", "okay",
        )) {
            val chips = enProvider.suggestionsFor(
                typed, null, includeExpensiveFallbacks = true,
            ).map { it.word }
            assertEquals(
                typed,
                chips.firstOrNull()?.lowercase(),
                "'$typed' must complete at rank 1 after D-591: $chips",
            )
        }
    }

    /**
     * D-591: the round's two silent-path heals, pinned exactly. Vorher: `realy` silently flipped
     * to `real` (cost-1 deletion into the bigger lemma) while `really` sat at rank 6, and `nope`
     * did not exist so it silently flipped to `hope`. Nachher: `really` (10,000) wins its own
     * typo back and `nope` (3,000) is known, which closes the correction path outright.
     */
    @Test
    fun `D-591 realy silently heals to really and nope stays known`() {
        assertEquals("really", enProvider.autocorrectFor("realy", null), "realy -> really")
        assertEquals(null, enProvider.autocorrectFor("nope", null), "nope is known - no silent flip")
    }

    /**
     * D-591: the y'all contraction (the D-571 pattern's newest member). Typed with the apostrophe
     * it is known and completes at rank 1; typed as `yall` it surfaces on the bar (rank <= 5,
     * absent before the round). The documented residual: the cost-1 substitution class
     * (Hall 2,935 / tall 510 / the -all rhyme family) stays ahead of the INDEL-apostrophe
     * surface, and the wrong `Hall` silent flip predates the round unchanged (Vorher =
     * Nachher there) - the D-571 dont->don't chip-first does NOT replicate inside the -all
     * rhyme family, measured at floors 6,000 and 12,000 alike.
     */
    @Test
    fun `D-591 y'all is known and surfaces for typed yall`() {
        assertTrue(enProvider.isKnownWord("y'all"), "y'all must be a dictionary word (D-591)")
        val yall = enProvider.suggestionsFor("yall", null, includeExpensiveFallbacks = true)
            .map { it.word }
        val rank = yall.indexOfFirst { it.equals("y'all", ignoreCase = true) } + 1
        assertTrue(rank in 1..5, "typed 'yall' must surface y'all within the bar: $yall")
        val apostrophe = enProvider.suggestionsFor(
            "y'all", null, includeExpensiveFallbacks = true,
        ).map { it.word }
        assertEquals(
            "y'all",
            apostrophe.firstOrNull()?.lowercase(),
            "'y'all' must complete at rank 1: $apostrophe",
        )
    }
}
