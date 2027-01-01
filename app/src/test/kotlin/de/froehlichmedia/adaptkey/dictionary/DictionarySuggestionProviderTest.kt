// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import de.froehlichmedia.adaptkey.language.GermanRules
import de.froehlichmedia.adaptkey.language.LanguageRules
import de.froehlichmedia.adaptkey.language.NoOpLanguageRules
import de.froehlichmedia.adaptkey.suggestion.Correction
import de.froehlichmedia.adaptkey.suggestion.SoundAlikeLetters
import de.froehlichmedia.adaptkey.suggestion.Umlaut
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for the tier-1 dictionary suggestion provider (n-gram ranking, A-01, A-04).
 */
class DictionarySuggestionProviderTest {
    
    private val store = InMemoryDictionaryStore()
    private val provider = DictionarySuggestionProvider(store, diacriticFolding = Umlaut)
    
    @Test
    fun `suggestionsFor ranks prefix matches by frequency`() {
        store.putWord(WordEntry("Hund", 10L))
        store.putWord(WordEntry("Haus", 100L))
        
        val words = provider.suggestionsFor("h", null).map { it.word }
        assertEquals(listOf("Haus", "Hund"), words)
    }
    
    @Test
    fun `D-698 swapped letters are corrected, also at the start of a word`() {
        store.putWord(WordEntry("nach", 90_000L))
        store.putWord(WordEntry("nahm", 5_000L))
        store.putWord(WordEntry("die", 900_000L))
        
        assertEquals("nach", provider.autocorrectFor("nahc", null))
        assertEquals("die", provider.autocorrectFor("ide", null))
        assertTrue(provider.suggestionsFor("nahc", null).any { it.word == "nach" })
    }
    
    @Test
    fun `D-698 a slip to a neighbouring key still counts more than swapped letters`() {
        store.putWord(WordEntry("nach", 90_000L))
        store.putWord(WordEntry("nahv", 5_000L))
        
        assertEquals("nahv", provider.autocorrectFor("nahc", null))
    }
    
    @Test
    fun `D-698 a known word is not taken for one with swapped letters`() {
        store.putWord(WordEntry("sei", 100L))
        store.putWord(WordEntry("sie", 900_000L))
        
        assertNull(provider.autocorrectFor("sei", null))
    }
    
    @Test
    fun `D-698 equally close words are named as alternatives, rarer and farther ones are not`() {
        store.putWord(WordEntry("nach", 90_000L))
        store.putWord(WordEntry("nahm", 5_000L))
        store.putWord(WordEntry("naht", 4_000L))
        store.putWord(WordEntry("nahe", 3_000L))
        
        assertEquals(Correction("nach", false, listOf("nahm", "naht")), provider.bestCorrectionFor("nahc", null))
        store.putWord(WordEntry("nahv", 50L))
        assertEquals(Correction("nahv", true), provider.bestCorrectionFor("nahc", null))
    }
    
    @Test
    fun `bigram context can outrank a more frequent unigram`() {
        store.putWord(WordEntry("Hund", 10L))
        store.putWord(WordEntry("Haus", 100L))
        store.putBigram("der", "Hund", 50L)
        
        assertEquals("Haus", provider.suggestionsFor("h", null).first().word)
        assertEquals("Hund", provider.suggestionsFor("h", "der").first().word)
    }
    
    @Test
    fun `D-365 a well-established learned bigram now competes fairly against a merely-bundled one`() {
        store.putWord(WordEntry("Hund", 10L))
        store.putWord(WordEntry("Haus", 10L))
        // An ordinary, unrelated bundled bigram - ranked purely on frequency, "Haus" would win a raw,
        // unscaled +1-per-use comparison against anything less than 100 personal repetitions.
        store.putBigram("mein", "Haus", 100L)
        // LearnedBigramBoost's own reference point (50 uses = "well-established") reached via a real,
        // personally-typed context, not a seeded one.
        repeat(50) { store.learnContext("Hund", "mein") }
        
        assertEquals("Hund", provider.suggestionsFor("h", "mein").first().word)
    }
    
    @Test
    fun `D-366 a personal trigram match elevates a candidate even while typing a prefix, not only at a blank slate`() {
        store.putWord(WordEntry("Schatz", 10L))
        store.putWord(WordEntry("Schuh", 10L))
        // A solidly common bundled bigram for the same "mein " context - wins the ordinary, context-free
        // comparison against a merely-learned-bigram "Schatz".
        store.putBigram("mein", "Schuh", 150L)
        // A sparse but real personal trigram: "Hallo mein Schatz", typed a handful of times.
        repeat(3) { store.learnContext("Schatz", "mein", "Hallo") }
        
        // Without the two-word context, ordinary bigram ranking alone still favours the bundled "Schuh" -
        // the exact behaviour D-366 reported as already correct at a blank slate.
        assertEquals("Schuh", provider.suggestionsFor("s", "mein").first().word)
        
        // With the very same context genuinely typed before ("Hallo mein"), the sparse personal trigram
        // match now elevates "Schatz" instead - this is the signal D-366 reported as vanishing the moment
        // the user starts typing a prefix; it must not vanish any more.
        assertEquals("Schatz", provider.suggestionsFor("s", "mein", "Hallo").first().word)
    }
    
    @Test
    fun `D-144 a prefix typed without its umlaut still reaches the correctly-spelled word`() {
        store.putWord(WordEntry("tatsächlich", 500L))
        
        val words = provider.suggestionsFor("tatsachl", null).map { it.word }
        assertTrue(words.contains("tatsächlich"))
    }
    
    @Test
    fun `D-144 a prefix typed with ss instead of ß still reaches the correctly-spelled word`() {
        store.putWord(WordEntry("Straße", 500L))
        
        // "strass" is not a literal prefix of "straße" at all - only unfolding the trailing "ss" to "ß"
        // (Umlaut.unfoldCandidates) makes "straß" reachable as a real dictionary prefix.
        val words = provider.suggestionsFor("strass", null).map { it.word }
        assertTrue(words.contains("Straße"))
    }
    
    @Test
    fun `D-328 a single-position keyboard-neighbour typo still surfaces the completion mid-word`() {
        store.putWord(WordEntry("vermutlich", 500L))
        store.putWord(WordEntry("vermuten", 300L))
        
        // "vetmut" (6 chars, typo at position 3: t for r) shares no literal prefix with "vermut..." at all,
        // so the ordinary prefix scan finds nothing; the full-token edit-distance search is still far out of
        // budget while the word is only partially typed. The neighbour-prefix escalation reaches it.
        val words = provider.suggestionsFor("vetmut", null).map { it.word }
        assertTrue(words.contains("vermutlich"))
    }
    
    @Test
    fun `D-328 a neighbour typo plus a missing umlaut are resolved together in one pass`() {
        store.putWord(WordEntry("tatsächlich", 500L))
        
        // "twtsachl": typo at position 2 (w for a) AND the ä omitted. The neighbour-substituted prefix
        // "tatsachl" fed back through Umlaut.unfoldCandidates reaches "tatsächlich".
        val words = provider.suggestionsFor("twtsachl", null).map { it.word }
        assertTrue(words.contains("tatsächlich"))
    }
    
    @Test
    fun `D-328 the neighbour-prefix escalation does not fire on a short token below the minimum length`() {
        store.putWord(WordEntry("werden", 500L))
        
        // L = 3 ("wqr") is below MIN_NEIGHBOUR_PREFIX_LENGTH (5), so the escalation is skipped; a neighbour
        // substitution on a 3-letter token would match far too much. The ordinary fuzzy search still handles
        // short tokens at the full-word stage.
        val words = provider.suggestionsFor("wqr", null).map { it.word }
        assertFalse(words.contains("werden"))
    }
    
    @Test
    fun `D-328 the escalation fires at the minimum length boundary of 5`() {
        store.putWord(WordEntry("vermutlich", 500L))
        store.putWord(WordEntry("vermuten", 300L))
        
        // L = 5 is exactly the inclusive lower bound; the neighbour variant "vermu" (t->r at position 2)
        // reaches both completions.
        val words = provider.suggestionsFor("vetmu", null).map { it.word }
        assertTrue(words.contains("vermutlich"))
    }
    
    @Test
    fun `D-453 a missing double consonant still surfaces the completion`() {
        store.putWord(WordEntry("bitte", 500L))
        
        // "bite" (missing the second t) is not a literal prefix of "bitte" at all - it mismatches exactly at
        // the position needing the double (token has "e", "bitte" has "t" there) - so only the
        // consonant-doubling escalation reaches it.
        val words = provider.suggestionsFor("bite", null).map { it.word }
        assertTrue(words.contains("bitte"))
    }
    
    @Test
    fun `D-453 a missing double consonant works for a different consonant too`() {
        store.putWord(WordEntry("tippen", 500L))
        
        val words = provider.suggestionsFor("tipen", null).map { it.word }
        assertTrue(words.contains("tippen"))
    }
    
    @Test
    fun `D-453 the doubling escalation does not fire on a token below the minimum length`() {
        store.putWord(WordEntry("ssop", 500L))
        
        // L = 2 ("so"): doubling the leading "s" would reach "sso", a real prefix of "ssop" - but real
        // German never doubles a word-initial consonant (nothing precedes it to double it "after"), so this
        // pair is synthetic by construction, purely to isolate MIN_DOUBLING_PREFIX_LENGTH's own gate. "ssop"
        // is not itself a literal prefix match for "so" (mismatch at the second character), so only the
        // escalation could ever reach it - and below the minimum length, it correctly does not.
        val words = provider.suggestionsFor("so", null).map { it.word }
        assertFalse(words.contains("ssop"))
    }
    
    @Test
    fun `D-453 the escalation fires at the minimum length boundary of 3`() {
        store.putWord(WordEntry("ebbe", 500L))
        
        // L = 3 ("ebe"): doubling the b at position 1 (not the token's last character) reaches "ebbe",
        // which is not a literal prefix of "ebe" (mismatch at the third character) - 3 is exactly
        // MIN_DOUBLING_PREFIX_LENGTH's own inclusive lower bound.
        val words = provider.suggestionsFor("ebe", null).map { it.word }
        assertTrue(words.contains("ebbe"))
    }
    
    @Test
    fun `D-457 a learned all-caps acronym reaches the candidate pool when typed lowercase`() {
        store.learn("LLM", null, null, categoryHint = PartOfSpeech.NOUN)
        
        assertTrue(provider.suggestionsFor("ll", null).map { it.word }.contains("LLM"))
        assertTrue(provider.suggestionsFor("llm", null).map { it.word }.contains("LLM"))
    }
    
    @Test
    fun `D-630 the exact acronym match outranks its longer acronym sibling after the same prefix`() {
        // The user's device: "ETF" and "ETFs" both learned (no stock rows carry them), and after a typed
        // "etf" the longer "ETFs" outranked the exact "ETF" on raw frequency alone. Among the
        // acronym-shaped siblings the exact-length match now leads - while ordinary completions keep
        // their own scores untouched (rank-preserving score boost, no general exact override).
        store.putWord(WordEntry("ETF", 3L))
        store.putWord(WordEntry("ETFs", 7L))
        
        val list = provider.suggestionsFor("etf", null)
        assertEquals(listOf("ETF", "ETFs"), list.map { it.word })
        // The first device cycle showed that a list-order-only reorder never arrives: the controller
        // re-sorts by score at S-03/S-04. The lead must live in the SCORE itself - order and pure
        // score order have to agree, or the fix would silently decay at the first resort again.
        assertEquals(list.sortedByDescending { it.score }, list,
            "the exact sibling's lead must be carried by its score, not the list order: $list")
    }
    
    @Test
    fun `A-04 blacklisted words are excluded from suggestions`() {
        store.putWord(WordEntry("Hund", 10L))
        store.putWord(WordEntry("Haus", 100L))
        store.blacklist("Haus", BlacklistCategory.USER)
        
        val words = provider.suggestionsFor("h", null).map { it.word }
        assertEquals(listOf("Hund"), words)
    }
    
    @Test
    fun `A-04 a blacklisted word is not reported as known`() {
        store.putWord(WordEntry("Haus", 100L))
        store.blacklist("Haus", BlacklistCategory.USER)
        
        assertFalse(provider.isKnownWord("Haus"))
    }
    
    @Test
    fun `isKnownWord is true for a known non-blacklisted word`() {
        store.putWord(WordEntry("Haus", 100L))
        assertTrue(provider.isKnownWord("haus"))
    }
    
    @Test
    fun `D-43 nextWordSuggestions ranks successors by bigram count`() {
        store.putWord(WordEntry("Hund", 10L))
        store.putWord(WordEntry("Hut", 10L))
        store.putBigram("der", "Hund", 40L)
        store.putBigram("der", "Hut", 5L)
        
        val words = provider.nextWordSuggestions("der").map { it.word }
        assertEquals(listOf("Hund", "Hut"), words)
    }
    
    @Test
    fun `D-438 nextWordSuggestions still surfaces a habitual personal continuation among many higher-frequency bundled ones`() {
        // The exact reported repro: "vielen" has plenty of real, high-frequency bundled Wikipedia
        // continuations (none of them "Dank" - a genuine corpus register gap, not a bug) - the personal
        // "vielen Dank" bigram, reinforced by repeated typing, must not be silently excluded from the
        // candidate pool by DictionaryStore.nextWords()'s own raw-count-based selection just because it
        // cannot yet outrank a dozen-plus bundled entries by raw count alone.
        store.putWord(WordEntry("Dank", 50L))
        for (i in 1..15) {
            val word = "Folger$i"
            store.putWord(WordEntry(word, 100L))
            store.putBigram("vielen", word.lowercase(), (500L - i))
        }
        repeat(3) { store.learn("Dank", "vielen") }
        
        val words = provider.nextWordSuggestions("vielen").map { it.word }
        assertTrue(words.contains("Dank"), "expected \"Dank\" among $words")
    }
    
    @Test
    fun `D-43 nextWordSuggestions omits blacklisted successors and unknown context`() {
        store.putWord(WordEntry("Hund", 10L))
        store.putBigram("der", "Hund", 40L)
        store.blacklist("Hund", BlacklistCategory.USER)
        assertTrue(provider.nextWordSuggestions("der").isEmpty())
        // No bigrams for an unseen context word.
        assertTrue(provider.nextWordSuggestions("völlig").isEmpty())
        assertTrue(provider.nextWordSuggestions("").isEmpty())
    }
    
    @Test
    fun `D-654 M2 the sentence-start output suppression answers empty before any query`() {
        // The D-651 legacy cross-sentence rows (already learned before the learning cut,
        // unidentifiable retroactively) must never be OUTPUT at a sentence start: the query
        // answers an empty list outright when the caller's SentenceBoundary derivation says
        // sentence start - the same live question the D-651 cut and the auto-capital arming ask.
        store.putWord(WordEntry("Hund", 10L))
        store.putBigram("der", "Hund", 40L)
        assertTrue(provider.nextWordSuggestions("der").isNotEmpty())
        assertTrue(provider.nextWordSuggestions("der", null, atSentenceStart = true).isEmpty())
    }
    
    @Test
    fun `D-246,D-429 nextWordSuggestions ranks a trigram match by its rescaled, recency-boosted count`() {
        store.putWord(WordEntry("Nachbar", 3L))
        store.putWord(WordEntry("Auto", 3L))
        repeat(5) { store.learn("Nachbar", "der", "ist") }
        // Bigram-only competitor: no trigram entry at all for the "ist der" -> ? context.
        store.putBigram("der", "Auto", 10L)
        
        val results = provider.nextWordSuggestions("der", "ist")
        assertEquals(listOf("Nachbar", "Auto"), results.map { it.word })
        // D-429: the trigram's own raw count (5) is no longer used directly - it is rescaled through
        // LearnedBigramBoost exactly like every other n-gram contribution in this class, and (since it was
        // just touched) recency-boosted too. lastTouched==now==0 forces the same "recent" branch the real
        // call above hits (it was touched moments before this assertion runs), without depending on the
        // test's own wall-clock timing.
        assertEquals(LearnedBigramBoost.boost(5L, 0L, 0L), results.first { it.word == "Nachbar" }.score, 0.001)
        // The bigram-only word is discounted (D-246: TRIGRAM_BACKOFF_WEIGHT = 0.4) since two-word context
        // was available - 10 * 0.4 = 4, still well below the trigram match's now much larger boosted score.
        assertEquals(4.0, results.first { it.word == "Auto" }.score)
    }
    
    @Test
    fun `D-246 the trigram preference is soft - an overwhelmingly frequent bigram-only word can still outrank it`() {
        store.putWord(WordEntry("Nachbar", 3L))
        store.putWord(WordEntry("Haus", 3L))
        store.learn("Nachbar", "der", "ist")
        store.putBigram("der", "Haus", 1000L)
        
        val words = provider.nextWordSuggestions("der", "ist").map { it.word }
        assertEquals(listOf("Haus", "Nachbar"), words)
    }
    
    @Test
    fun `D-246 without previousPreviousWord, ranking falls back to plain undiscounted bigram counts`() {
        store.putWord(WordEntry("Hund", 10L))
        store.putWord(WordEntry("Hut", 10L))
        store.putBigram("der", "Hund", 40L)
        store.putBigram("der", "Hut", 5L)
        
        val results = provider.nextWordSuggestions("der", null)
        assertEquals(listOf("Hund", "Hut"), results.map { it.word })
        // Undiscounted - not multiplied by TRIGRAM_BACKOFF_WEIGHT, since there is no context to back off from.
        assertEquals(40.0, results.first { it.word == "Hund" }.score)
    }
    
    @Test
    fun `A-01 a known word is never autocorrected`() {
        store.putWord(WordEntry("Haus", 100L))
        assertNull(provider.autocorrectFor("haus", null))
    }
    
    @Test
    fun `paragraph 44 A-01 is set aside for a dramatically rarer known word next to a much more common neighbour`() {
        // Reproduces the reported bug: "due" is itself a rare but real dictionary entry, so A-01 used to
        // block any correction to "die" outright - regardless of "die" being nearly 40000x more frequent.
        store.putWord(WordEntry("due", 24L))
        store.putWord(WordEntry("die", 889_897L))
        
        assertEquals("die", provider.autocorrectFor("due", null))
    }
    
    @Test
    fun `paragraph 44 A-01 still protects a known word whose frequency is only modestly lower than a neighbour's`() {
        store.putWord(WordEntry("Bad", 100L))
        store.putWord(WordEntry("Bat", 200L))
        
        assertNull(provider.autocorrectFor("Bad", null))
    }
    
    @Test
    fun `paragraph 44 shouldOverrideKnownWord matches autocorrectFor's own threshold`() {
        store.putWord(WordEntry("ddr", 4_405L))
        store.putWord(WordEntry("der", 1_004_234L))
        
        assertTrue(provider.shouldOverrideKnownWord("ddr", "der"))
        assertFalse(provider.shouldOverrideKnownWord("der", "ddr"))
    }
    
    @Test
    fun `D-113 the ratio override does not fire on a cost-2 edit even at an extreme frequency ratio`() {
        // "spreche" (a common verb form) and "Sprache" (a noun) differ by "e"->"a" - not adjacent keys on
        // QWERTZ, so this is a cost-2 edit, not the cost-1 typo class §44 was built for ("due"->"die",
        // "ddr"->"der"). A huge frequency ratio alone must not be enough to override A-01 here.
        store.putWord(WordEntry("spreche", 49L))
        store.putWord(WordEntry("Sprache", 7228L))
        
        // The ratio check alone (unchanged) still says yes - it's the new cost-2 exclusion in
        // bestCorrection() that actually blocks the override, not a change to the ratio rule itself.
        assertTrue(provider.shouldOverrideKnownWord("spreche", "Sprache"))
        assertNull(provider.autocorrectFor("spreche", null))
    }
    
    @Test
    fun `D-113 the ratio override still fires for a genuine cost-1 adjacent-key typo`() {
        store.putWord(WordEntry("due", 24L))
        store.putWord(WordEntry("die", 889_897L))
        
        // Unchanged from the original §44 behaviour: a single adjacent-key slip still overrides A-01.
        assertEquals("die", provider.autocorrectFor("due", null))
    }
    
    @Test
    fun `D-244 the raised ratio still fires for the real ddr to der case, at 228x`() {
        store.putWord(WordEntry("ddr", 4_405L))
        store.putWord(WordEntry("der", 1_004_234L))
        
        assertEquals("der", provider.autocorrectFor("ddr", null))
    }
    
    @Test
    fun `D-244 a modest 70x ratio no longer overrides A-01 (Ohren to Ihren regression)`() {
        // Real bundled frequencies: "Ohren" (ears, an entirely ordinary German word) was silently
        // autocorrected to "Ihren" ("o"/"i" are QWERTZ-adjacent, cost 1) purely because the old 50x bar was
        // too permissive for a genuine, unrelated word pair with a merely modest frequency gap.
        store.putWord(WordEntry("Ohren", 170L, partsOfSpeech = setOf(PartOfSpeech.NOUN)))
        store.putWord(WordEntry("Ihren", 11_907L))
        
        assertNull(provider.autocorrectFor("Ohren", null))
    }
    
    @Test
    fun `D-403 a learned word is never overridden by the ratio check, however low its own frequency`() {
        // A freshly-learned word's own frequency equals exactly its reinforcement count (learn() sets it to
        // 1 on first promotion) - well within a common word's 100x reach on its own, which is exactly why
        // this exemption exists: the ratio rule was calibrated against bundled corpus rarity, not a
        // personally-taught word's own necessarily tiny count.
        store.learn("kwp", null, null)
        store.putWord(WordEntry("Kap", 500L))
        
        assertFalse(provider.shouldOverrideKnownWord("kwp", "Kap"))
    }
    
    @Test
    fun `D-403 a learned word's own autocorrect protection survives an extreme frequency gap`() {
        store.learn("avd", null, null)
        // "d"/"s" are QWERTZ-adjacent (home row), so "avs" is a genuine cost-1 rival for the learned "avd" -
        // exercises the real end-to-end autocorrectFor() path, not just the ratio check in isolation.
        store.putWord(WordEntry("avs", 50_000L))
        
        assertNull(provider.autocorrectFor("avd", null))
    }
    
    @Test
    fun `D-403 the exemption is scoped to learned words only - a bundled word at the same low frequency is still overridden`() {
        // Regression guard: confirms the new learnedCasingOf() check does not accidentally widen the
        // existing bundled-word ratio override (D-244's own "due"/"ddr" cases already cover this
        // structurally, via store.putWord alone, never store.learn - this test makes the distinction
        // explicit rather than relying on that being noticed incidentally).
        store.putWord(WordEntry("due", 1L))
        store.putWord(WordEntry("die", 500L))
        
        assertTrue(provider.shouldOverrideKnownWord("due", "die"))
    }
    
    @Test
    fun `D-404-followup reproduces the real reported bug - an unlearned acronym must not be autocorrected away`() {
        // Confirmed against the real bundled German dictionary before this fix: typing "etf" (never yet
        // learned, so not protected by D-403's own learnedCasingOf() check at all) was silently
        // autocorrected to "etc" on every single attempt - a cost-1 QWERTZ-adjacent, far more frequent real
        // word - which meant "ETF" could never even accumulate a pending count through ordinary typing, let
        // alone reach W-02's promotion threshold. Reproduced here with a small, synthetic pair so the fix is
        // pinned independently of the live dictionary's own contents ever changing.
        store.putWord(WordEntry("etc", 50_000L))
        
        assertNull(provider.autocorrectFor("ETF", null))
    }
    
    @Test
    fun `D-404-followup an acronym is never autocorrected away even when typed lower-case`() {
        // The acronym veto is keyed off the original typed casing, not the lower-cased lookup token -
        // still applies as long as the whole token was typed in capitals.
        store.putWord(WordEntry("avs", 50_000L))
        
        assertNull(provider.autocorrectFor("AVD", null))
    }
    
    @Test
    fun `D-404-followup the acronym veto does not suppress correction of an ordinary lower-case typo`() {
        // Regression guard: confirms the new Acronym.isAcronym(input) check is scoped to fully-uppercase
        // input only - an ordinary lower-case typo (D-38's own "dasy" -> "dass" case) must still
        // autocorrect exactly as before.
        store.putWord(WordEntry("das", 1000L))
        store.putWord(WordEntry("dass", 50L))
        
        assertEquals("dass", provider.autocorrectFor("dasy", null))
    }
    
    @Test
    fun `D-404 Tier 2 a family sibling is never overridden however extreme the frequency ratio - Kugel to Kugeln`() {
        // The exact motivating case: the far more frequent plural must never silently replace a correctly
        // typed singular purely for being more common in the corpus - the two are the same D-412 word
        // family, not the coincidental collision the ratio rule exists to catch.
        store.putWord(WordEntry("Kugel", 50L))
        store.putWord(WordEntry("Kugeln", 500_000L, lemma = "Kugel"))
        
        assertFalse(provider.shouldOverrideKnownWord("Kugel", "Kugeln"))
    }
    
    @Test
    fun `D-404 Tier 2 two siblings of a common base never override each other - lief to lauft`() {
        // Neither side is the other's own lemma - both link to a shared third base ("laufen") - still the
        // same family and still exempt from the ratio override.
        store.putWord(WordEntry("lief", 100L, lemma = "laufen"))
        store.putWord(WordEntry("läuft", 200_000L, lemma = "laufen"))
        
        assertFalse(provider.shouldOverrideKnownWord("lief", "läuft"))
    }
    
    @Test
    fun `D-404 Tier 2 does not affect an unrelated pair with no lemma link, even at a similarly extreme ratio`() {
        // Regression guard: sameWordFamily() only ever suppresses a genuine family match - an ordinary
        // unrelated pair (D-244's own "ddr"/"der", neither lemma-linked) still overrides exactly as before.
        store.putWord(WordEntry("ddr", 4_405L))
        store.putWord(WordEntry("der", 1_004_234L))
        
        assertTrue(provider.shouldOverrideKnownWord("ddr", "der"))
    }
    
    @Test
    fun `D-114 D-353 a name at a low confidence is never offered, however good its edit cost`() {
        // Reproduces the reported bug: "vorhin" is missing from the dictionary entirely, and "Virgin" (an
        // English-proper-noun artefact of the German Wikipedia corpus, tagged as a name like the real
        // dict_de.tsv entry) was the only candidate within the edit-cost budget - low-confidence, but
        // nothing stopped it from winning by default. D-353: the confidence gate is no longer opt-in via a
        // constructor parameter - every provider now applies it, at the default (MEDIUM) aggressiveness.
        store.putWord(WordEntry("Virgin", 62L, partsOfSpeech = setOf(PartOfSpeech.NOUN, PartOfSpeech.PROPER_NOUN)))
        store.putWord(WordEntry("Vorhinein", 11L))
        
        assertNull(provider.autocorrectFor("Virhin", null))
        // A common, non-noun candidate is unaffected.
        store.putWord(WordEntry("Wort", 300L))
        assertEquals("Wort", provider.autocorrectFor("W8rt", null))
    }
    
    @Test
    fun `D-227 D-353 a non-noun cost-1 candidate still wins at a frequency where a noun-tagged one would not`() {
        // Reproduces the reported bug: "übrigebs" (a keyboard-adjacent b/n typo of "übrigens", tagged OTHER
        // like the real dict_de.tsv entry) has no dictionary entry itself, and "übrigens" (frequency 79) sat
        // below the old 300 floor purely because the corpus under-counts it relative to hyper-frequent
        // words - letting a low-quality A-05 split ("übrig"+"Ebs") win instead of this cost-1 correction.
        // Contrasted directly against the D-114 case above: same cost tier and frequency range, but
        // "übrigens" is tagged OTHER (an ordinary adverb), not NOUN, so [CorrectionConfidence] holds it to
        // a far lower frequency bar than a noun.
        store.putWord(WordEntry("übrigens", 79L, partsOfSpeech = setOf(PartOfSpeech.OTHER)))
        
        assertEquals("übrigens", provider.autocorrectFor("übrigebs", null))
    }
    
    @Test
    fun `D-116 D-353 a common, correctly-tagged noun is not held to the same bar as a rare one`() {
        // The compound-reconstruction path (D-116) routes its own "rest" correction through the exact same
        // bestCorrection() confidence gate ("jahreb" -> "Jahren", cost 1, tagged NOUN) - a flat noun penalty
        // would have wrongly punished this, ordinary, correctly-recognised noun exactly as much as a rare
        // proper-noun corpus artefact like "Virgin" above; CorrectionConfidence instead holds nouns to a
        // much higher (not unreachable) frequency bar - see its own KDoc.
        store.putWord(WordEntry("Beitrag", 500L, partsOfSpeech = setOf(PartOfSpeech.NOUN)))
        store.putWord(WordEntry("Jahren", 2_000L, partsOfSpeech = setOf(PartOfSpeech.NOUN)))
        
        assertTrue(provider.suggestionsFor("beitragsjahreb", null).map { it.word }.contains("Beitragsjahren"))
    }
    
    @Test
    fun `D-609 a first-key neighbour slip into a common noun silently autocorrects - ofeffer to Pfeffer`() {
        // The user's reported class (2026-11-30, plan `first-key-neighbour-confidence.md`): typed with the
        // left index finger, the p resolved as its neighbouring o, so the token comes out "ofeffer" - a
        // cost-1 substitution whose only difference is the very first character. "Pfeffer" (157, NOUN, real
        // bundled data) sits below MEDIUM's bar on the plain noun curve alone; the D-609 first-key bonus
        // lifts exactly this shape over it. The D-114 "Virhin"->"Virgin" pin above stays untouched: its
        // substitution is mid-word, so no flag, no bonus.
        store.putWord(WordEntry("Pfeffer", 157L, partsOfSpeech = setOf(PartOfSpeech.NOUN)))
        
        assertEquals("Pfeffer", provider.autocorrectFor("ofeffer", null))
    }
    
    @Test
    fun `D-609 D-611 a mid-word neighbour slip corrects to a noun, but not to a rarer one without the first-key bonus`() {
        // "pfefver" -> "Pfeffer" (f/v QWERTZ neighbours, cost 1 at position 4): since D-611 a noun no longer pays for the names.
        store.putWord(WordEntry("Pfeffer", 157L, partsOfSpeech = setOf(PartOfSpeech.NOUN)))
        assertEquals("Pfeffer", provider.autocorrectFor("pfefver", null))
        // The position needle: at 9 only the slip on the first key gets the bonus that clears MEDIUM.
        store.putWord(WordEntry("Pinsel", 9L, partsOfSpeech = setOf(PartOfSpeech.NOUN)))
        assertEquals("Pinsel", provider.autocorrectFor("oinsel", null))
        assertNull(provider.autocorrectFor("pindel", null))
    }
    
    @Test
    fun `D-609 at CAUTIOUS the first-key neighbour correction stays chip-only`() {
        // The aggressiveness gradation survives the bonus: CAUTIOUS's 0.90 auto threshold is deliberately
        // out of reach for a noun with 9 (0.68 + bonus ~ 0.78), so the most conservative level still only
        // offers it - never silently applies.
        val cautiousStore = InMemoryDictionaryStore()
        cautiousStore.putWord(WordEntry("Pfeffer", 9L, partsOfSpeech = setOf(PartOfSpeech.NOUN)))
        val cautious = DictionarySuggestionProvider(cautiousStore, diacriticFolding = Umlaut, aggressiveness = AutocorrectAggressiveness.CAUTIOUS)
        
        assertNull(cautious.autocorrectFor("ofeffer", null))
    }
    
    @Test
    fun `D-115 D-125 an unknown regular verb inflection is protected, not corrected to a different known word`() {
        // Reproduces the reported bug: "beurteilst" (2nd person singular, not itself in the dictionary)
        // must not autocorrect to "beurteilt" (a different real inflected form) just because the latter is
        // known and within edit-cost budget.
        store.putWord(WordEntry("beurteilen", 139L))
        store.putWord(WordEntry("beurteilt", 306L))
        
        assertNull(provider.autocorrectFor("beurteilst", null))
    }
    
    @Test
    fun `D-410 the verb-inflection protection above is German-specific - a non-German provider does not apply it`() {
        // Same data/token as the D-115/D-125 test above, but built with the no-op language rules a
        // non-German store now resolves to (LanguageRulesRegistry) - the protection must not fire, so the
        // token is free to autocorrect to the closer, more frequent known word exactly as any other
        // unrecognised token would.
        val noOpProvider = DictionarySuggestionProvider(store, languageRules = NoOpLanguageRules)
        store.putWord(WordEntry("beurteilen", 139L))
        store.putWord(WordEntry("beurteilt", 306L))
        
        assertEquals("beurteilt", noOpProvider.autocorrectFor("beurteilst", null))
    }
    
    @Test
    fun `D-252 an unknown adjective comparative is protected, not corrected to a different known word`() {
        // The adjective counterpart of the D-115/D-125 verb-inflection test above: "zuversichtlicher"
        // (comparative, not itself in the dictionary) must not autocorrect to a different known word just
        // because it is within edit-cost budget and far more frequent.
        store.putWord(WordEntry("zuversichtlich", 17L))
        store.putWord(WordEntry("zuversichtliche", 50_000L))
        
        assertNull(provider.autocorrectFor("zuversichtlicher", null))
    }
    
    @Test
    fun `autocorrectFor returns null for a too-short token`() {
        store.putWord(WordEntry("der", 100L))
        assertNull(provider.autocorrectFor("d", null))
    }
    
    @Test
    fun `D-48 diacriticRestoration restores omitted umlauts`() {
        store.putWord(WordEntry("können", 100L))
        
        assertEquals("können", provider.diacriticRestoration("konnen", null))
        // ß is a diacritic too: a typed "russ" restores to the sharp-s spelling.
        store.putWord(WordEntry("ruß", 30L))
        assertEquals("ruß", provider.diacriticRestoration("russ", null))
    }
    
    @Test
    fun `D-673 the old spelling with a sharp s is put right while typing`() {
        store.putWord(WordEntry("passt", 100L))
        store.putWord(WordEntry("Fluss", 100L))
        assertEquals("passt", provider.diacriticRestoration("paßt", null))
        assertEquals("Fluss", provider.diacriticRestoration("Fluß", null))
    }
    
    @Test
    fun `D-435 a language with no DiacriticFolding of its own never restores German umlauts`() {
        // The exact fix for the cross-language leak: before D-435, Umlaut.* was called unconditionally
        // regardless of which language's own provider this was, so a non-German language got German's
        // restoration behaviour "for free". A provider left on the NoOpDiacriticFolding default must not.
        val noOpProvider = DictionarySuggestionProvider(store)
        store.putWord(WordEntry("können", 100L))
        
        assertEquals(null, noOpProvider.diacriticRestoration("konnen", null))
    }
    
    @Test
    fun `D-154 D-155 diacriticRestoration restores uber and fur regardless of other-language homographs`() {
        // "fur" is coincidentally a real English word and "uber" a foreign-looking ASCII token - neither
        // is a reason for the German dictionary's own umlaut restoration to stay silent (AdaptKeyService's
        // finalizeAndCommit consults this provider directly, independent of cross-language suppression).
        store.putWord(WordEntry("über", 60204L))
        store.putWord(WordEntry("für", 158762L))
        
        assertEquals("über", provider.diacriticRestoration("uber", null))
        assertEquals("für", provider.diacriticRestoration("fur", null))
    }
    
    @Test
    fun `D-48 diacriticRestoration returns null for a valid word or a real typo`() {
        store.putWord(WordEntry("können", 100L))
        store.putWord(WordEntry("Masse", 100L))
        // A-01: an already-known word is left alone.
        assertNull(provider.diacriticRestoration("masse", null))
        // A pure typo that is not merely a missing diacritic has no restoration.
        assertNull(provider.diacriticRestoration("kannan", null))
    }
    
    @Test
    fun `D-204 diacriticRestoration recognises this app's own long-press-alternative typing convention`() {
        // "Grüße" (frequency 18) is far below the production autocorrect frequency floor (300) and 2
        // edits away from "große"/"größe" under the ordinary ss-fold convention - but "gruse" is this
        // app's own lazy long-press-alternative shorthand (ü on u, ß on s, both reached by long-pressing
        // the shown base key), so it must be recognised as an exact diacritic match, not a fuzzy one.
        store.putWord(WordEntry("Grüße", 18L))
        store.putWord(WordEntry("große", 11204L))
        store.putWord(WordEntry("Größe", 2769L))
        
        assertEquals("Grüße", provider.diacriticRestoration("gruse", null))
    }
    
    @Test
    fun `D-204 diacriticRestoration still restores the formal ss convention for sharp s`() {
        // The pre-existing "ruß"/"russ" convention (D-48) must keep working unchanged alongside D-204's
        // new bare-s convention - neither fold variant may crowd out the other.
        store.putWord(WordEntry("ruß", 30L))
        
        assertEquals("ruß", provider.diacriticRestoration("russ", null))
    }
    
    @Test
    fun `autocorrectFor proposes the most frequent single-edit neighbour`() {
        store.putWord(WordEntry("der", 100L))
        store.putWord(WordEntry("den", 50L))
        
        assertEquals("der", provider.autocorrectFor("dee", null))
    }
    
    @Test
    fun `A-04 a blacklisted neighbour is not proposed as an autocorrection`() {
        store.putWord(WordEntry("der", 100L))
        store.putWord(WordEntry("den", 50L))
        store.blacklist("der", BlacklistCategory.USER)
        
        assertEquals("den", provider.autocorrectFor("dee", null))
    }
    
    @Test
    fun `D-12 a close neighbour is offered even when the typed word is itself valid`() {
        store.putWord(WordEntry("Mut", 50L))
        store.putWord(WordEntry("mit", 100L))
        
        val words = provider.suggestionsFor("mut", null).map { it.word }
        assertTrue(words.contains("mit"), "the intended \"mit\" must still be offered for a valid \"mut\"")
    }
    
    // ------------------------------------------------------------------
    // D-558: the §6 rule-3 competitor gate (competingLowercaseWord) and its bar-side case-rewrite
    // demotion. Local stores throughout: the shared store above carries other rounds' fixtures, and
    // these tests need exact frequency ratios to be meaningful.
    // ------------------------------------------------------------------
    
    private fun localProvider(vararg entries: WordEntry): DictionarySuggestionProvider {
        val localStore = InMemoryDictionaryStore()
        entries.forEach { localStore.putWord(it) }
        return DictionarySuggestionProvider(localStore, diacriticFolding = Umlaut)
    }
    
    @Test
    fun `D-558 a far more frequent adjacent-key neighbour competes with a rare noun-only token`() {
        // The real-corpus shape of the user's own report: "Dur" 501 vs "dir" 12,713 (ratio 25.4x,
        // confidence 0.52 on the override curve), "u"/"i" adjacent keys - one slip apart.
        val competitorProvider = localProvider(
            WordEntry("Dur", 10L, setOf(PartOfSpeech.NOUN)),
            WordEntry("dir", 500L),
            WordEntry("durch", 5000L)
        )
        assertEquals("dir", competitorProvider.competingLowercaseWord("dur"))
    }
    
    @Test
    fun `D-558 a comparable-frequency neighbour clears no chip bar and is no competitor`() {
        // The real-corpus "werte"/"werde" shape (2,196 vs 1,691, ratio 1.3x -> confidence 0.04):
        // "werte" typed mid-sentence stays force-capitalised to "Werte", exactly as before.
        val comparableProvider = localProvider(
            WordEntry("Werte", 1000L, setOf(PartOfSpeech.NOUN)),
            WordEntry("werde", 1300L, setOf(PartOfSpeech.VERB))
        )
        assertNull(comparableProvider.competingLowercaseWord("werte"))
    }
    
    @Test
    fun `D-558 a noun-only neighbour is no lowercase reading at all`() {
        // The real-corpus "bote"/"Note" shape (both noun-only, "b"/"n" adjacent): whatever its
        // frequency, a noun-only neighbour offers no alternative reading of what was typed.
        val nounRivalProvider = localProvider(
            WordEntry("Bote", 10L, setOf(PartOfSpeech.NOUN)),
            WordEntry("Note", 5000L, setOf(PartOfSpeech.NOUN))
        )
        assertNull(nounRivalProvider.competingLowercaseWord("bote"))
    }
    
    @Test
    fun `D-558 a token that is not noun-only is never asked to compete`() {
        val prepositionProvider = localProvider(WordEntry("mit", 233577L, setOf(PartOfSpeech.PREPOSITION)))
        assertNull(prepositionProvider.competingLowercaseWord("mit"))
    }
    
    @Test
    fun `D-558 a known acronym never competes and keeps its exact-match rank`() {
        val acronymProvider = localProvider(
            WordEntry("LLM", 5L, setOf(PartOfSpeech.NOUN)),
            WordEntry("LLMs", 1L, setOf(PartOfSpeech.NOUN)),
            WordEntry("lim", 90L, setOf(PartOfSpeech.OTHER))
        )
        assertNull(acronymProvider.competingLowercaseWord("llm"))
        assertNull(acronymProvider.competingLowercaseWord("llms"))
        assertEquals("LLM", acronymProvider.suggestionsFor("llm", null, includeExpensiveFallbacks = true).first().word)
    }
    
    @Test
    fun `D-558 the canonical capital form sinks below its lowercase competitor in the deferred ranking`() {
        val competitorProvider = localProvider(
            WordEntry("Dur", 10L, setOf(PartOfSpeech.NOUN)),
            WordEntry("dir", 500L),
            WordEntry("durch", 5000L)
        )
        // Hot path unchanged: prefix completion only, the capital form keeps its exact-match rank.
        assertEquals(
            listOf("durch", "Dur"),
            competitorProvider.suggestionsFor("dur", null, includeExpensiveFallbacks = false).map { it.word }
        )
        // Deferred: once the competitor exists, the case-only rewrite scores one decay step down -
        // "dir" overtakes "Dur", exactly the user's reported "dur -> dir vor Dur". The capital chip
        // itself stays offered: a deliberate tap still commits the noun.
        val words = competitorProvider.suggestionsFor("dur", null, includeExpensiveFallbacks = true).map { it.word }
        assertEquals("durch", words.first())
        assertTrue(words.indexOf("dir") < words.indexOf("Dur"), "'dir' must rank above 'Dur': $words")
        assertTrue(words.contains("Dur"), "the capital chip must stay offered: $words")
    }
    
    @Test
    fun `D-558 without a competitor the capital canonical keeps its exact-match rank`() {
        val unrivalledProvider = localProvider(WordEntry("Bote", 10L, setOf(PartOfSpeech.NOUN)))
        assertNull(unrivalledProvider.competingLowercaseWord("bote"))
        assertEquals(
            listOf("Bote"),
            unrivalledProvider.suggestionsFor("bote", null, includeExpensiveFallbacks = true).map { it.word }
        )
    }
    
    @Test
    fun `D-12 an umlaut variant is offered for a diacritic-less prefix`() {
        store.putWord(WordEntry("grün", 80L))
        
        val words = provider.suggestionsFor("grun", null).map { it.word }
        assertTrue(words.contains("grün"), "\"grun\" must surface \"grün\"")
    }
    
    @Test
    fun `D-12 a single mistype surfaces the intended word`() {
        store.putWord(WordEntry("Default", 30L))
        
        val words = provider.suggestionsFor("defaukt", null).map { it.word }
        assertTrue(words.contains("Default"), "\"defaukt\" must surface \"Default\"")
    }
    
    @Test
    fun `D-12 autocorrect is umlaut-aware`() {
        store.putWord(WordEntry("grün", 80L))
        
        assertEquals("grün", provider.autocorrectFor("grun", null))
    }
    
    @Test
    fun `D-356 a literally-typed umlaut breaks a folded-cost tie in its own favour, even against a more frequent rival`() {
        // Real reported case: "gedrücjz" (a genuine ü, not a lazy u) is a 2-adjacent-edit typo of both
        // "gedrückt" (fix j->k, z->t) and "gedruckt" (fix j->k, z->t, plus fold ü->u) - identical folded
        // cost. "gedruckt" ("printed") is deliberately made far more frequent than "gedrückt" ("pressed") to
        // confirm the literal-distance tie-break wins over frequency, not merely happens to agree with it.
        store.putWord(WordEntry("gedrückt", 20L))
        store.putWord(WordEntry("gedruckt", 5_000L))
        
        assertEquals("gedrückt", provider.autocorrectFor("gedrücjz", null))
    }
    
    @Test
    fun `fuzzy neighbours are not offered for a one or two letter token`() {
        store.putWord(WordEntry("mit", 100L))
        
        // "mu" must not fuzzy-match "mit"; only prefix completion applies at this length.
        assertFalse(provider.suggestionsFor("mu", null).map { it.word }.contains("mit"))
    }
    
    @Test
    fun `D-28 two adjacent-key typos are corrected (komplezz to komplett)`() {
        store.putWord(WordEntry("komplett", 40L))
        
        assertTrue(provider.suggestionsFor("komplezz", null).map { it.word }.contains("komplett"))
        assertEquals("komplett", provider.autocorrectFor("komplezz", null))
    }
    
    @Test
    fun `D-28 two unrelated (non-adjacent) edits are not corrected`() {
        store.putWord(WordEntry("haus", 100L))
        
        // "hoos" is two non-adjacent substitutions from "haus" - beyond the correction budget.
        assertNull(provider.autocorrectFor("hoos", null))
        assertFalse(provider.suggestionsFor("hoos", null).map { it.word }.contains("haus"))
    }
    
    @Test
    fun `D-38 the lower-edit-cost correction wins over a more frequent one (dasy to dass)`() {
        store.putWord(WordEntry("das", 1000L))
        store.putWord(WordEntry("dass", 50L))
        
        // "das" is far more frequent, but "dass" is one adjacent edit (y->s) vs a deletion for "das".
        assertEquals("dass", provider.autocorrectFor("dasy", null))
    }
    
    @Test
    fun `D-205 a closer fuzzy candidate generally outranks a farther, more frequent one`() {
        // "vein" is one adjacent-key substitution from "bein" (v neighbours b); "sein" is a
        // non-adjacent substitution (cost 2). Despite "sein" being 20x more frequent, the ranking
        // must still favour the closer candidate - the suggestion bar's own analogue of D-38's
        // already-shipped cost-first autocorrect ranking.
        store.putWord(WordEntry("vein", 1000L))
        store.putWord(WordEntry("sein", 20000L))
        
        val words = provider.suggestionsFor("bein", null).map { it.word }
        assertEquals(listOf("vein", "sein"), words.take(2))
    }
    
    @Test
    fun `D-205 an overwhelmingly more frequent farther candidate can still win - a soft preference`() {
        // Same shape as above, but "sein" is now frequent enough (near the bundled corpus's own
        // realistic ceiling) to overcome the cost discount against a "vein" at the corpus's own
        // frequency floor - proving FUZZY_COST_DECAY is a soft preference, not a hard cost-first
        // rule like bestCorrection()'s own autocorrect ranking.
        store.putWord(WordEntry("vein", 8L))
        store.putWord(WordEntry("sein", 1_000_000L))
        
        assertEquals("sein", provider.suggestionsFor("bein", null).first().word)
    }
    
    @Test
    fun `D-272 a closer prefix completion generally outranks a farther, more frequent one from the same family`() {
        // Real bundled dict_de.tsv frequencies: "natürliche" (the adjective inflection) outscores
        // "natürlich" (the adverb) on raw corpus frequency alone - a Wikipedia-register artefact ("natürliche
        // Ressourcen" etc. is far more common in encyclopedic text than the everyday discourse-marker
        // adverb) - but "natürlich" needs one fewer additional character beyond the typed "natürl"; the
        // closer completion must still win.
        store.putWord(WordEntry("natürlich", 707L))
        store.putWord(WordEntry("natürliche", 1313L))
        
        assertEquals("natürlich", provider.suggestionsFor("natürl", null).first().word)
    }
    
    @Test
    fun `D-272 an overwhelmingly more frequent farther completion can still win - a soft preference`() {
        // Same one-character gap as above, but the farther candidate is now frequent enough to overcome the
        // decay - proving PREFIX_LENGTH_DECAY is a soft preference, not a hard "shorter always wins" rule,
        // mirroring D-205's own soft-preference shape for the fuzzy-match path.
        store.putWord(WordEntry("natürlich", 8L))
        store.putWord(WordEntry("natürliche", 1_000_000L))
        
        assertEquals("natürliche", provider.suggestionsFor("natürl", null).first().word)
    }
    
    @Test
    fun `D-272 a much longer but far more frequent completion is not crowded out once both exceed the length cap`() {
        // Real bundled dict_de.tsv frequencies for a typed "inform": "informiert" needs 4 more characters,
        // "Informationen" needs 7 - both already past PREFIX_LENGTH_DECAY_CAP, so the decay must not keep
        // compounding between them once capped. "Informationen" is both the far more frequent and, in
        // practice, the far more plausible completion - it must not fall behind purely for needing 3 more
        // characters than the cap already stops distinguishing.
        store.putWord(WordEntry("informiert", 312L))
        store.putWord(WordEntry("Informationen", 1913L))
        
        assertEquals("Informationen", provider.suggestionsFor("inform", null).first().word)
    }
    
    @Test
    fun `D-38 a first-key typo is corrected (eerden to werden)`() {
        store.putWord(WordEntry("werden", 500L))
        
        assertEquals("werden", provider.autocorrectFor("eerden", null))
    }
    
    @Test
    fun `D-38 a missing initial umlaut is corrected (Uberblick to Überblick)`() {
        store.putWord(WordEntry("Überblick", 80L))
        
        assertEquals("Überblick", provider.autocorrectFor("Uberblick", null))
    }
    
    @Test
    fun `D-40 a token with a stray digit corrects to the intended word (W8rt to Wort)`() {
        store.putWord(WordEntry("Wort", 300L))
        
        // The service keeps a mid-word digit in the token; the digit is one substitution from the letter.
        assertEquals("Wort", provider.autocorrectFor("W8rt", null))
    }
    
    @Test
    fun `D-67 highConfidenceCorrection accepts a single adjacent-key slip (kleiben to kleinen)`() {
        store.putWord(WordEntry("kleinen", 200L))
        
        // "b" and "n" are adjacent QWERTZ keys, so this is a cost-1 correction.
        assertEquals("kleinen", provider.highConfidenceCorrection("kleiben", null))
    }
    
    @Test
    fun `D-67 highConfidenceCorrection rejects a cost-2 correction that autocorrectFor still accepts`() {
        store.putWord(WordEntry("komplett", 40L))
        
        // "komplezz" is two adjacent-key substitutions from "komplett" (cost 2, two ADJACENT_SUB_COST edits):
        // still within the ordinary autocorrect budget (D-28), but above the single-adjacent-edit
        // high-confidence ceiling, so it must not veto a split.
        assertEquals("komplett", provider.autocorrectFor("komplezz", null))
        assertNull(provider.highConfidenceCorrection("komplezz", null))
    }
    
    @Test
    fun `A-01 highConfidenceCorrection never overrides an already-known word`() {
        store.putWord(WordEntry("haus", 100L))
        assertNull(provider.highConfidenceCorrection("haus", null))
    }
    
    @Test
    fun `D-207 bestCorrectionFor reports a cost-1 correction as high-confidence`() {
        store.putWord(WordEntry("kleinen", 200L))
        
        val result = provider.bestCorrectionFor("kleiben", null)
        assertEquals("kleinen", result?.word)
        assertTrue(result?.highConfidence == true)
    }
    
    @Test
    fun `D-207 bestCorrectionFor reports a cost-2-only correction as not high-confidence`() {
        store.putWord(WordEntry("komplett", 40L))
        
        // Same word pair as D-67's own two-call test above - bestCorrectionFor must agree with what
        // autocorrectFor()/highConfidenceCorrection() would separately have concluded, from one search.
        val result = provider.bestCorrectionFor("komplezz", null)
        assertEquals("komplett", result?.word)
        assertFalse(result?.highConfidence == true)
    }
    
    @Test
    fun `D-207 bestCorrectionFor returns null exactly when autocorrectFor does`() {
        store.putWord(WordEntry("haus", 100L))
        assertNull(provider.bestCorrectionFor("haus", null))
    }
    
    @Test
    fun `a cancelled bestCorrectionFor scan stops and finds nothing`() {
        store.putWord(WordEntry("kleinen", 200L))
        assertNull(provider.bestCorrectionFor("kleiben", null) { true })
        assertEquals("kleinen", provider.bestCorrectionFor("kleiben", null) { false }?.word)
    }
    
    @Test
    fun `D-116 an unlisted compound is reconstructed from a known noun first part and a correctable rest`() {
        // Reproduces the reported case: "Beitragsjahren" itself is too rare for the dictionary, but its
        // first part ("Beitrag") is known and its typo'd rest ("jahreb") is a cost-1 slip (b/n are adjacent
        // QWERTZ keys) of the known "Jahren".
        store.putWord(WordEntry("Beitrag", 500L, setOf(PartOfSpeech.NOUN)))
        store.putWord(WordEntry("Jahren", 2_000L, setOf(PartOfSpeech.NOUN)))
        
        assertTrue(provider.suggestionsFor("beitragsjahreb", null).map { it.word }.contains("Beitragsjahren"))
    }
    
    @Test
    fun `D-116 is suggestion-only - never silently autocorrected`() {
        store.putWord(WordEntry("Beitrag", 500L, setOf(PartOfSpeech.NOUN)))
        store.putWord(WordEntry("Jahren", 2_000L, setOf(PartOfSpeech.NOUN)))
        
        // The split point can be genuinely ambiguous (the classic German compound-splitting problem), so
        // this must only ever appear as a suggestion, never fire through the autocorrect/high-confidence path.
        assertNull(provider.autocorrectFor("beitragsjahreb", null))
        assertNull(provider.highConfidenceCorrection("beitragsjahreb", null))
    }
    
    @Test
    fun `D-116 a known word that is not tagged as a noun is not accepted as a compound first part`() {
        // "kaufen" is a real, known word here, but only as a verb - starting the compound search from a
        // non-noun first part is explicitly out of scope for this round.
        store.putWord(WordEntry("Kaufen", 500L, setOf(PartOfSpeech.VERB)))
        store.putWord(WordEntry("Haus", 100L, setOf(PartOfSpeech.NOUN)))
        
        assertTrue(provider.suggestionsFor("kaufenhaus", null).isEmpty())
    }
    
    @Test
    fun `D-202 looksLikeUnsplitCompound is true for a token compoundCandidate can reconstruct`() {
        store.putWord(WordEntry("Beitrag", 500L, setOf(PartOfSpeech.NOUN)))
        store.putWord(WordEntry("Jahren", 2_000L, setOf(PartOfSpeech.NOUN)))
        
        assertTrue(provider.looksLikeUnsplitCompound("beitragsjahreb"))
    }
    
    @Test
    fun `D-202 looksLikeUnsplitCompound is false when no compound reconstruction exists`() {
        store.putWord(WordEntry("Kaufen", 500L, setOf(PartOfSpeech.VERB)))
        store.putWord(WordEntry("Haus", 100L, setOf(PartOfSpeech.NOUN)))
        
        assertFalse(provider.looksLikeUnsplitCompound("kaufenhaus"))
    }
    
    @Test
    fun `D-202 looksLikeUnsplitCompound is false for an already-known word`() {
        store.putWord(WordEntry("haus", 100L, setOf(PartOfSpeech.NOUN)))
        
        assertFalse(provider.looksLikeUnsplitCompound("haus"))
    }
    
    @Test
    fun `D-117 a multi-typo word beyond the ordinary D-28 budget still surfaces as a suggestion`() {
        // "erkamm" -> "erkannt": two adjacent-key substitutions (m/n) plus an insertion (cost 4), beyond
        // the ordinary two-edit MAX_CORRECTION_COST but within the wider, suggestion-only D-117 fallback.
        store.putWord(WordEntry("erkannt", 300L))
        
        assertTrue(provider.suggestionsFor("erkamm", null).map { it.word }.contains("erkannt"))
    }
    
    @Test
    fun `D-117 is suggestion-only - never silently autocorrected`() {
        store.putWord(WordEntry("erkannt", 300L))
        
        assertNull(provider.autocorrectFor("erkamm", null))
        assertNull(provider.highConfidenceCorrection("erkamm", null))
    }
    
    @Test
    fun `D-117 does not fire once ordinary prefix or fuzzy matching already found something`() {
        store.putWord(WordEntry("erkannt", 300L))
        // "erk" is itself a prefix match for "erkannt" - the wider D-117 fallback must not additionally
        // kick in and start pulling in unrelated far-off candidates once there is already something.
        val words = provider.suggestionsFor("erk", null).map { it.word }
        assertEquals(listOf("erkannt"), words)
    }
    
    @Test
    fun `D-117 is not attempted for a token shorter than the minimum wide-fuzzy length`() {
        // "kamm" is short enough that a cost-4 budget would be far too loose to mean anything.
        store.putWord(WordEntry("kannst", 300L))
        assertTrue(provider.suggestionsFor("kamm", null).isEmpty())
    }
    
    @Test
    fun `D-431 hasObviousCandidate is true when an ordinary prefix or fuzzy match exists`() {
        store.putWord(WordEntry("Haus", 100L))
        assertTrue(provider.hasObviousCandidate("Hau", null, null))
    }
    
    @Test
    fun `D-431 hasObviousCandidate is false when nothing at all is found`() {
        assertFalse(provider.hasObviousCandidate("qxzvbklm", null, null))
    }
    
    @Test
    fun `D-431 hasObviousCandidate is false when only the D-117 wide-fuzzy fallback finds something`() {
        // "erkannt" is only reachable from "erkamm" via the D-117 wide-fuzzy fallback (see the test above) -
        // hasObviousCandidate must not count it, since A-13's own gate must not be blocked by it.
        store.putWord(WordEntry("erkannt", 300L))
        assertFalse(provider.hasObviousCandidate("erkamm", null, null))
        // Yet suggestionsFor() itself still finds it - the two must not silently drift apart on what
        // "found something" means for their own, deliberately different purposes.
        assertTrue(provider.suggestionsFor("erkamm", null).map { it.word }.contains("erkannt"))
    }
    
    @Test
    fun `D-431 the real reported repro - welxmche must not be blocked by a coincidental welsche wide-fuzzy match`() {
        // The user's own worked example (D-377): "welxmche" for "welche" (x mistyped, then a Backspace
        // attempt that landed on m instead). "welsche" is a genuine, if rare, German word that
        // coincidentally sits at a *cheaper* edit distance from "welxmche" (delete "m", substitute the
        // adjacent-key x->s) than the actually-intended two-deletion reconstruction "welche" - confirmed
        // real from a device report, not a hypothetical: before D-431, this alone silently blocked A-13's
        // own gate every time.
        store.putWord(WordEntry("welche", 500_000L))
        store.putWord(WordEntry("welsche", 50L))
        
        // The wide-fuzzy fallback genuinely does surface "welsche" (confirming the reported symptom's own
        // root cause, not just asserting the fix in isolation).
        assertTrue(provider.suggestionsFor("welxmche", null).map { it.word }.contains("welsche"))
        // But hasObviousCandidate must not count that last-resort match - A-13 still deserves its own
        // chance regardless.
        assertFalse(provider.hasObviousCandidate("welxmche", null, null))
    }
    
    @Test
    fun `D-160 the hot path with expensive fallbacks off skips the D-116 compound reconstruction`() {
        store.putWord(WordEntry("Beitrag", 500L, setOf(PartOfSpeech.NOUN)))
        store.putWord(WordEntry("Jahren", 2_000L, setOf(PartOfSpeech.NOUN)))
        
        assertTrue(provider.suggestionsFor("beitragsjahreb", null, includeExpensiveFallbacks = false).isEmpty())
    }
    
    @Test
    fun `D-160 the hot path with expensive fallbacks off skips the D-117 wide fuzzy search`() {
        store.putWord(WordEntry("erkannt", 300L))
        
        assertTrue(provider.suggestionsFor("erkamm", null, includeExpensiveFallbacks = false).isEmpty())
    }
    
    @Test
    fun `D-160 a plain prefix match is unaffected by the expensive-fallbacks flag`() {
        store.putWord(WordEntry("erkannt", 300L))
        
        // "erk" is itself a literal prefix of "erkannt" - reached via prefix completion, not fuzzy
        // matching, so this must not depend on includeExpensiveFallbacks either way.
        assertEquals(listOf("erkannt"), provider.suggestionsFor("erk", null, includeExpensiveFallbacks = false).map { it.word })
        assertEquals(listOf("erkannt"), provider.suggestionsFor("erk", null, includeExpensiveFallbacks = true).map { it.word })
    }
    
    @Test
    fun `D-208 the hot path with expensive fallbacks off skips D-12 fuzzy matching too`() {
        store.putWord(WordEntry("mit", 100L))
        
        // "mut" is a genuine fuzzy (not prefix) match for "mit" - D-208 moved this off the instant hot
        // path (its cost grows with the composing token's own length), unlike the plain-prefix case above.
        assertTrue(provider.suggestionsFor("mut", null, includeExpensiveFallbacks = false).isEmpty())
        assertEquals(listOf("mit"), provider.suggestionsFor("mut", null, includeExpensiveFallbacks = true).map { it.word })
    }
    
    @Test
    fun `D-208 fuzzy matching still applies in the deferred pass even when the hot path already found something`() {
        store.putWord(WordEntry("mut", 50L))
        store.putWord(WordEntry("mit", 100L))
        
        // Unlike D-116/D-117 (only attempted when candidates.isEmpty()), D-12 fuzzy matching must still
        // surface "mit" for "mut" even though "mut" itself is a real word with its own prefix completion.
        val words = provider.suggestionsFor("mut", null, includeExpensiveFallbacks = true).map { it.word }
        assertTrue(words.contains("mut"))
        assertTrue(words.contains("mit"))
    }
    
    @Test
    fun `D-211 the fuzzy scan stops early once isCancelled returns true`() {
        // Three fuzzy matches for "bein" (v/n/f all keyboard-neighbour "b" substitutions) - a real scan
        // would find all three; cancelling on the very first poll must stop it after at most one.
        store.putWord(WordEntry("vein", 100L))
        store.putWord(WordEntry("nein", 90L))
        store.putWord(WordEntry("fein", 80L))
        
        var calls = 0
        val words = provider.suggestionsFor("bein", null, includeExpensiveFallbacks = true) {
            calls++
            calls > 1
        }.map { it.word }
        
        assertTrue(words.size <= 1)
    }
    
    @Test
    fun `D-211 isCancelled that never returns true has no effect on the result`() {
        store.putWord(WordEntry("vein", 100L))
        store.putWord(WordEntry("nein", 90L))
        store.putWord(WordEntry("fein", 80L))
        
        val words = provider.suggestionsFor("bein", null, includeExpensiveFallbacks = true) { false }.map { it.word }
        
        assertEquals(setOf("vein", "nein", "fein"), words.toSet())
    }
    
    @Test
    fun `D-354 a prefix-changing correction is never silently applied, but still offered as a suggestion`() {
        // "aberkennen" ("ab-" + "erkennen") is unknown to the dictionary; "anerkennen" ("an-" + "erkennen")
        // is a real, far more frequent cost-1 neighbour. The typed token may itself be a genuine, simply
        // unlisted, prefixed word - never silently discarded, but still surfaced as an ordinary suggestion.
        store.putWord(WordEntry("anerkennen", 165L, partsOfSpeech = setOf(PartOfSpeech.OTHER)))
        
        assertNull(provider.autocorrectFor("aberkennen", null))
        assertTrue(provider.suggestionsFor("aberkennen", null).map { it.word }.contains("anerkennen"))
    }
    
    @Test
    fun `D-353 the Ohren to Ihren regression stays blocked end-to-end even at the most permissive aggressiveness`() {
        val aggressiveStore = InMemoryDictionaryStore()
        val aggressiveProvider = DictionarySuggestionProvider(aggressiveStore, aggressiveness = AutocorrectAggressiveness.AGGRESSIVE)
        aggressiveStore.putWord(WordEntry("Ohren", 170L, partsOfSpeech = setOf(PartOfSpeech.NOUN)))
        aggressiveStore.putWord(WordEntry("Ihren", 11_907L))
        
        assertNull(aggressiveProvider.autocorrectFor("Ohren", null))
    }
    
    @Test
    fun `D-353 a higher aggressiveness level still autocorrects a case the default one already did`() {
        val aggressiveStore = InMemoryDictionaryStore()
        val aggressiveProvider = DictionarySuggestionProvider(aggressiveStore, aggressiveness = AutocorrectAggressiveness.AGGRESSIVE)
        aggressiveStore.putWord(WordEntry("ddr", 4_405L))
        aggressiveStore.putWord(WordEntry("der", 1_004_234L))
        
        assertEquals("der", aggressiveProvider.autocorrectFor("ddr", null))
    }
    
    @Test
    fun `D-371 a digit-ending token is never silently corrected at MEDIUM, only offered as a suggestion`() {
        // A trailing digit accidentally left on an otherwise unambiguous word (e.g. a stray autocomplete/
        // stuck-key artefact, "hilfe9" for "hilfe") - the default (MEDIUM) level must not silently strip it.
        store.putWord(WordEntry("hilfe", 1_000_000L, partsOfSpeech = setOf(PartOfSpeech.OTHER)))
        
        assertNull(provider.autocorrectFor("hilfe9", null))
        assertTrue(provider.suggestionsFor("hilfe9", null).map { it.word }.contains("hilfe"))
    }
    
    @Test
    fun `D-371 the same digit-ending token auto-corrects at AGGRESSIVE`() {
        val aggressiveStore = InMemoryDictionaryStore()
        val aggressiveProvider = DictionarySuggestionProvider(aggressiveStore, aggressiveness = AutocorrectAggressiveness.AGGRESSIVE)
        aggressiveStore.putWord(WordEntry("hilfe", 1_000_000L, partsOfSpeech = setOf(PartOfSpeech.OTHER)))
        
        assertEquals("hilfe", aggressiveProvider.autocorrectFor("hilfe9", null))
    }
    
    @Test
    fun `D-411 a heavily and recently used personal word now outranks a moderately common bundled word`() {
        val now = 1_000_000_000L
        val boostStore = InMemoryDictionaryStore(clock = { now })
        val boostProvider = DictionarySuggestionProvider(boostStore, now = { now })
        boostStore.putWord(WordEntry("an", 2_000L))
        boostStore.learn("az", null, seedFrequency = 50L)
        
        val words = boostProvider.suggestionsFor("a", null).map { it.word }
        assertTrue(words.indexOf("az") < words.indexOf("an"))
    }
    
    @Test
    fun `D-411 a rarely used, long-untouched personal word still does not outrank a common bundled word`() {
        // now is well past the 14-day recency window from the touched-at-0 seed below.
        val now = 100L * 24 * 60 * 60 * 1000
        val boostStore = InMemoryDictionaryStore(clock = { 0L })
        val boostProvider = DictionarySuggestionProvider(boostStore, now = { now })
        boostStore.putWord(WordEntry("an", 2_000L))
        boostStore.learn("ay", null, seedFrequency = 2L)
        
        val words = boostProvider.suggestionsFor("a", null).map { it.word }
        assertTrue(words.indexOf("an") < words.indexOf("ay"))
    }
    
    @Test
    fun `D-429 a heavily and recently used personal bigram now outranks a moderately common bundled one`() {
        val now = 1_000_000_000L
        val boostStore = InMemoryDictionaryStore(clock = { now })
        val boostProvider = DictionarySuggestionProvider(boostStore, now = { now })
        boostStore.putWord(WordEntry("Hund", 10L))
        boostStore.putWord(WordEntry("Haus", 10L))
        // Unboosted, LearnedBigramBoost(50) = 250 - just below this bundled bigram's own 300 count, so the
        // recency multiplier is what must actually decide the ranking here, not the base scale alone.
        boostStore.putBigram("mein", "Haus", 300L)
        repeat(50) { boostStore.learnContext("Hund", "mein") }
        
        assertEquals("Hund", boostProvider.suggestionsFor("h", "mein").first().word)
    }
    
    @Test
    fun `D-429 the same well-established personal bigram loses that recency edge once long untouched`() {
        // now is well past the 14-day recency window from the touched-at-0 seed below.
        val now = 100L * 24 * 60 * 60 * 1000
        val boostStore = InMemoryDictionaryStore(clock = { 0L })
        val boostProvider = DictionarySuggestionProvider(boostStore, now = { now })
        boostStore.putWord(WordEntry("Hund", 10L))
        boostStore.putWord(WordEntry("Haus", 10L))
        boostStore.putBigram("mein", "Haus", 300L)
        repeat(50) { boostStore.learnContext("Hund", "mein") }
        
        assertEquals("Haus", boostProvider.suggestionsFor("h", "mein").first().word)
    }
    
    @Test
    fun `D-429 nextWordSuggestions rescales a raw personal trigram count instead of using it directly`() {
        // Before D-429, this was the one place in the ranking code still scoring a trigram match by its
        // literal reinforcement count - everywhere else already went through LearnedBigramBoost.
        val now = 1_000_000_000L
        val boostStore = InMemoryDictionaryStore(clock = { now })
        val boostProvider = DictionarySuggestionProvider(boostStore, now = { now })
        boostStore.putWord(WordEntry("Schatz", 10L))
        repeat(5) { boostStore.learnContext("Schatz", "mein", "Hallo") }
        
        val suggestion = boostProvider.nextWordSuggestions("mein", "Hallo").first { it.word == "Schatz" }
        assertTrue(suggestion.score > 5.0, "expected a boosted score above the raw count, was ${suggestion.score}")
    }
    
    // ---------- D-503: pinned n-gram continuations ----------
    
    @Test
    fun `D-503 a bigram continuation matching the typed prefix is pinned first even when the frequency-truncated prefix pool cannot hold it`() {
        // The reported repro: "Liebe " blank-slate offers "Gäste", but typing on ("G") made the bigram
        // vanish entirely. Root cause: the mid-word candidate pool is the top-24-by-frequency prefix
        // scan - a rare partner never survives it next to more frequent "g" words, so score()'s bigram
        // bonus (D-366) never even had a candidate to re-weight.
        store.putWord(WordEntry("Gäste", 30L))
        store.putBigram("liebe", "Gäste", 93L)
        // 30 more frequent "g" words crowd "Gäste" out of the 24-entry prefix pool entirely.
        repeat(30) { i -> store.putWord(WordEntry("gut$i", (40000L - i))) }
        
        val result = provider.suggestionsFor("g", "liebe")
        assertEquals("Gäste", result.first().word)
        assertTrue(result.first().pinned)
    }
    
    @Test
    fun `D-503 the pinned order equals the blank-slate prediction order filtered to prefix matches`() {
        store.putWord(WordEntry("Schatz", 10L))
        store.putWord(WordEntry("Schuh", 10L))
        store.putBigram("mein", "Schuh", 150L)
        repeat(3) { store.learnContext("Schatz", "mein", "Hallo") }
        
        val typed = provider.suggestionsFor("s", "mein", "Hallo")
        val blankFiltered = provider.nextWordSuggestions("mein", "Hallo")
            .filter { it.word.lowercase().startsWith("s") }
        assertEquals(blankFiltered.map { it.word }, typed.map { it.word })
        assertTrue(typed.all { it.pinned })
    }
    
    @Test
    fun `D-503 a continuation is pinned case-insensitively and across folded umlauts`() {
        store.putWord(WordEntry("Gäste", 30L))
        store.putBigram("liebe", "Gäste", 93L)
        store.putWord(WordEntry("Grüße", 30L))
        store.putBigram("liebe", "Grüße", 80L)
        
        // "gast" folds to "gast", "Gäste" folds to "gaste" - only the fold makes this a prefix match.
        assertEquals("Gäste", provider.suggestionsFor("gast", "liebe").first().word)
        // "gruss" folds to "gruss", "Grüße" folds to "grusse" (ß -> ss) - likewise only via the fold.
        assertEquals("Grüße", provider.suggestionsFor("gruss", "liebe").first().word)
        // Pure case difference: typed "G" matches a lower-cased-in-the-table continuation too.
        store.putWord(WordEntry("Herz", 30L))
        store.putBigram("mein", "Herz", 50L)
        assertEquals("Herz", provider.suggestionsFor("h", "mein").first().word)
    }
    
    @Test
    fun `D-503 a continuation typed out in full is no longer pinned (S-02, case-insensitively)`() {
        store.putWord(WordEntry("Gäste", 30L))
        store.putBigram("liebe", "Gäste", 93L)
        
        val result = provider.suggestionsFor("gäste", "liebe")
        // The complete word is never pinned back into the leading slots - but it may still appear as an
        // ordinary case-override chip (D-457's own deliberately case-sensitive S-02 in the controller).
        assertFalse(result.any { it.pinned })
        assertTrue(result.any { it.word == "Gäste" })
    }
    
    @Test
    fun `D-503 a blacklisted continuation is never pinned (A-04)`() {
        store.putWord(WordEntry("Gäste", 30L))
        store.putWord(WordEntry("gut", 20000L))
        store.putBigram("liebe", "Gäste", 93L)
        store.blacklist("Gäste", BlacklistCategory.USER)
        
        val result = provider.suggestionsFor("g", "liebe")
        assertFalse(result.any { it.word == "Gäste" })
        assertTrue(result.none { it.pinned })
    }
    
    @Test
    fun `D-503 a continuation known only as a learned bigram target still surfaces pinned`() {
        // D-494's foreign-word shape: the n-gram context is learned while the unigram is deliberately
        // not - the ordinary prefix pool can never find such a word, the continuation list can.
        store.putWord(WordEntry("Welt", 5000L))
        repeat(3) { store.learnContext("okay", "liebe") }
        
        val result = provider.suggestionsFor("o", "liebe")
        assertEquals("okay", result.first().word)
        assertTrue(result.first().pinned)
    }
    
    @Test
    fun `D-503 without a previous word nothing is pinned`() {
        store.putWord(WordEntry("Hund", 10L))
        store.putWord(WordEntry("Haus", 100L))
        
        val result = provider.suggestionsFor("h", null)
        assertTrue(result.none { it.pinned })
        assertEquals(listOf("Haus", "Hund"), result.map { it.word })
    }
    
    @Test
    fun `D-503 a prefix no continuation matches leaves the ordinary ranking untouched`() {
        store.putWord(WordEntry("Gäste", 30L))
        store.putWord(WordEntry("Hund", 500L))
        store.putBigram("liebe", "Gäste", 93L)
        
        val result = provider.suggestionsFor("h", "liebe")
        assertTrue(result.none { it.pinned })
        assertEquals(listOf("Hund"), result.map { it.word })
    }
    
    // ---------- D-503-followup: no pinning after function words (Variant B, the left-side gate) ----------
    
    @Test
    fun `D-503-followup no continuation is pinned after an article even when one matches the prefix`() {
        // The flood shape from the real bundled bigram.tsv: after "der " the corpus-generic top
        // continuations ("Stadt" 13,868) would pin themselves into the leading slots for any matching
        // prefix, and the learned article continuations accumulate without bound during ordinary use.
        // Variant B: after a function word there is no pinning at all - the bar shows exactly the
        // ordinary ranking (D-366 bonus included), the same order the blank slate shows after "der ",
        // i.e. the pre-D-503 behaviour. "Sohn"'s bundled bigram (93 x 10 weight = 960) does not
        // outrank "Stadt"'s raw 13,868 - the ranking, not a pin, decides.
        store.putWord(WordEntry("Stadt", 13868L))
        store.putBigram("der", "Stadt", 13868L)
        store.putWord(WordEntry("Sohn", 30L))
        store.putBigram("der", "Sohn", 93L)
        
        val result = provider.suggestionsFor("s", "der")
        assertTrue(result.none { it.pinned }, "no chip may be pinned after 'der', was ${result.filter { it.pinned }}")
        assertEquals(listOf("Stadt", "Sohn"), result.map { it.word })
    }
    
    @Test
    fun `D-503-followup after a conjunction the bar is the ordinary ranking again`() {
        // The real data's worst shape: after "und " the entire top-8 continuations are function words
        // themselves ("die", "der", "in", "das", ...) - the pinned group would be nothing but articles.
        store.putWord(WordEntry("die", 5000L))
        store.putWord(WordEntry("dies", 200L))
        store.putBigram("und", "die", 34578L)
        
        val result = provider.suggestionsFor("d", "und")
        assertTrue(result.none { it.pinned })
        assertEquals(listOf("die", "dies"), result.map { it.word })
    }
    
    @Test
    fun `D-503-followup the gate matches the previous word case-insensitively and umlaut-folded`() {
        store.putWord(WordEntry("Stadt", 500L))
        store.putBigram("der", "Stadt", 500L)
        
        // "Der" at a sentence start is the same function word as "der".
        val capitalised = provider.suggestionsFor("s", "Der")
        assertTrue(capitalised.none { it.pinned })
        
        // "für" carries an umlaut in the list; both sides go through the same fold ("für" -> "fur").
        store.putWord(WordEntry("Fach", 500L))
        store.putBigram("für", "Fach", 500L)
        val folded = provider.suggestionsFor("f", "für")
        assertTrue(folded.none { it.pinned })
    }
    
    @Test
    fun `D-503-followup the gate also covers a learned-only continuation after a stopword`() {
        // The user's accumulation argument: after some use, countless personal bigrams exist for
        // articles. A learned-only continuation (D-494 shape, invisible to the ordinary prefix pool)
        // must surface via pinning after "liebe" but never after "der".
        store.putWord(WordEntry("Welt", 5000L))
        repeat(3) { store.learnContext("okay", "liebe") }
        repeat(3) { store.learnContext("okay", "der") }
        
        assertTrue(provider.suggestionsFor("o", "liebe").first().pinned)
        val gated = provider.suggestionsFor("o", "der")
        assertTrue(gated.none { it.pinned })
        assertTrue(gated.none { it.word == "okay" }, "a learned-only word is unreachable without pinning")
    }
    
    @Test
    fun `D-503-followup possessive determiners are deliberately not stopwords - personal pairs still pin`() {
        // Variant B's scope decision: pronouns and possessives stay pinnable - "mein Schatz" is the
        // personal signal D-503 exists for, and their continuation counts are far too low to flood.
        store.putWord(WordEntry("Schatz", 10L))
        store.putBigram("mein", "Schatz", 5L)
        
        val result = provider.suggestionsFor("s", "mein")
        assertEquals("Schatz", result.first().word)
        assertTrue(result.first().pinned)
    }
    
    @Test
    fun `D-503-followup a language without its own stopword list keeps the unconditional pinning`() {
        // Every non-German language defaults to emptySet - D-503's pre-followup behaviour is pinned
        // here so a future stopword curation for another language stays a deliberate per-language act.
        store.putWord(WordEntry("Stadt", 500L))
        store.putBigram("der", "Stadt", 500L)
        val noopProvider = DictionarySuggestionProvider(store, diacriticFolding = Umlaut, languageRules = NoOpLanguageRules)
        
        val result = noopProvider.suggestionsFor("s", "der")
        assertEquals("Stadt", result.first().word)
        assertTrue(result.first().pinned)
    }
    
    @Test
    fun `D-503-followup the blank-slate prediction is unaffected by the gate`() {
        store.putWord(WordEntry("Stadt", 500L))
        store.putBigram("der", "Stadt", 500L)
        
        // The gate suppresses pinning while typing only; the accepted blank-slate behaviour after
        // "der " is untouched.
        assertEquals(listOf("Stadt"), provider.nextWordSuggestions("der", null).map { it.word })
    }
    
    @Test
    fun `D-544 a learned apostrophe word is completed while the apostrophe itself is still composing`() {
        // The core D-544 guarantee on the suggestion side: "ist'" no longer commits the word, so the
        // ordinary prefix scan must see the whole learned contracted form through the composing
        // apostrophe - exactly like any letter prefix.
        store.putWord(WordEntry("ist's", 500L))
        
        val words = provider.suggestionsFor("ist'", null).map { it.word }
        assertTrue(words.contains("ist's"))
    }
    
    @Test
    fun `D-544 a typo on the letter after the apostrophe still corrects to the learned word`() {
        // The apostrophe must be considered by autocorrection like the normal letters: a token
        // containing it runs the same edit-distance search, and the learned whole word ("ist's") is
        // reachable within the ordinary cost budget (the x/s substitution is a plain SUB_COST edit).
        store.putWord(WordEntry("ist's", 500L))
        
        val words = provider.suggestionsFor("ist'x", null).map { it.word }
        assertTrue(words.contains("ist's"))
    }
    
    @Test
    fun `D-544 a missing apostrophe is corrected like any other single-character slip`() {
        // "ists" (the apostrophe simply forgotten) is one insertion away from the learned "ist's" -
        // the same INDEL_COST budget any letter typo gets, no penalty for the non-letter involved.
        store.putWord(WordEntry("ist's", 500L))
        
        val words = provider.suggestionsFor("ists", null).map { it.word }
        assertTrue(words.contains("ist's"))
    }
    
    // ------------------------------------------------------------------ D-590
    
    @Test
    fun `D-590 a rare linked form inherits a damped share of its lemma's frequency for chips`() {
        // "Oktobers" (Genitiv, own 8 in the real corpus) of "Oktober": at the D-590 calibration
        // (β 0.1, cap 5,000) the inherited share lifts the form above the unrelated mid-frequency
        // completion it lost to before - the synthetic shape of the measured pack-60 case
        // (typed "Oktobe": rank 5 -> 3, History §604).
        store.putWord(WordEntry("Oktobers", 8L, setOf(PartOfSpeech.NOUN), "Oktober"))
        store.putWord(WordEntry("Oktober", 8801L, setOf(PartOfSpeech.NOUN)))
        store.putWord(WordEntry("Oktobarm", 90L, setOf(PartOfSpeech.ADJECTIVE)))
        
        val words = provider.suggestionsFor("oktob", null).map { it.word.lowercase() }
        assertEquals(listOf("oktober", "oktobers", "oktobarm"), words.take(3))
    }
    
    @Test
    fun `D-590 no inheritance across a PROPER_NOUN family`() {
        // A proper noun's family is its name, not its base word's usage mass: "dallaser" linked to the
        // proper noun "Dallas" must keep its own ranking, so the unlinked sibling still wins the bar
        // between the two rare forms. Without the guard the 90,000-frequency lemma would fling the
        // 5-frequency form to the top (capped 450 vs 4.5 at the shared decay).
        store.putWord(WordEntry("dallaser", 5L, setOf(PartOfSpeech.OTHER), "Dallas"))
        store.putWord(WordEntry("Dallas", 90000L, setOf(PartOfSpeech.PROPER_NOUN)))
        store.putWord(WordEntry("dallases", 50L, setOf(PartOfSpeech.OTHER)))
        
        val words = provider.suggestionsFor("dallas", null).map { it.word.lowercase() }
        assertTrue(words.indexOf("dallases") < words.indexOf("dallaser"),
            "the proper-noun family's rare form outranked its unlinked sibling: $words")
    }
    
    @Test
    fun `D-590 an inherited value is capped below the curated floor band`() {
        // The cap's job (plan guardrail "Cap gegen Top-Frequenz-Dominanz"): an inherited value is
        // capped at 5,000 - below every curated register floor (the D-583 contraction floors sit at
        // 6,000; the calibration's real case was Macht/machen crossing mach's, History §604) - so even
        // a million-frequency lemma cannot fling its 3-frequency form past a floor-band competitor at
        // the same decay (capped 1,500 vs 4,500; uncapped 30,000 vs 4,500 would flip it).
        store.putWord(WordEntry("xysos", 3L, setOf(PartOfSpeech.NOUN), "Xyso"))
        store.putWord(WordEntry("Xyso", 1000000L, setOf(PartOfSpeech.NOUN)))
        store.putWord(WordEntry("xysot", 15000L, setOf(PartOfSpeech.VERB)))
        
        val words = provider.suggestionsFor("xyso", null).map { it.word.lowercase() }
        assertTrue(words.indexOf("xysot") < words.indexOf("xysos"),
            "the capped inheritance should not leapfrog the floor-band word: $words")
    }
    
    @Test
    fun `D-590 a fold-equal exact surface keeps its own ranking (the D-558 slot)`() {
        // The measured flip that shaped the guard (History §604), at the real pack-60 geometry: typed
        // "machs", the case variant "Machs" (own 20, lemma `Mach` 3,000) must not inherit its way over
        // the curated contraction chip "mach's" (6,000, cost-2 from the typed token). The D-558 demotion
        // is armed exactly as on the device (the cost-1 non-nominal neighbour "mache" is the competing
        // lowercase reading), so the guard is what keeps "Machs" at 0.2 instead of 3.0.
        store.putWord(WordEntry("Machs", 20L, setOf(PartOfSpeech.NOUN), "mach"))
        store.putWord(WordEntry("mach", 3000L, setOf(PartOfSpeech.NOUN)))
        store.putWord(WordEntry("mach's", 6000L, setOf(PartOfSpeech.OTHER)))
        store.putWord(WordEntry("mache", 197L, setOf(PartOfSpeech.OTHER)))
        
        val words = provider.suggestionsFor("machs", null, null, true) { false }.map { it.word.lowercase() }
        assertTrue(words.indexOf("mach's") < words.indexOf("machs"),
            "the fold-equal exact variant inherited over the contraction chip: $words")
    }
    
    @Test
    fun `D-590 the fuzzy pool stays own-frequency-based (no inheritance at edit cost)`() {
        // The second measured crossing (History §604), at the real pack-60 geometry: the cost-1 fuzzy
        // neighbour "Siebs" (own 18, lemma `sieben` 3,644) must not inherit its way over the curated
        // contraction chip "sieh's" (2,000, cost-2 from the typed "siehs"). The literal-prefix match
        // "siehst" keeps the D-328 escalation out of the pool, so this is purely the fuzzy path - which
        // keeps the plain own-frequency ranking.
        store.putWord(WordEntry("Siebs", 18L, setOf(PartOfSpeech.NOUN), "sieben"))
        store.putWord(WordEntry("sieben", 3644L, setOf(PartOfSpeech.VERB)))
        store.putWord(WordEntry("siehst", 21L, setOf(PartOfSpeech.OTHER)))
        store.putWord(WordEntry("sieht", 2259L, setOf(PartOfSpeech.VERB)))
        store.putWord(WordEntry("sieh's", 2000L, setOf(PartOfSpeech.OTHER)))
        
        val words = provider.suggestionsFor("siehs", null, null, true) { false }.map { it.word.lowercase() }
        assertTrue(words.indexOf("sieh's") < words.indexOf("siebs"),
            "the fuzzy neighbour inherited over the contraction chip: $words")
    }
    
    @Test
    fun `D-590 an unlinked form keeps its own ranking`() {
        // The D-568 no-minting rule: the mechanism reads the lemma column as the data ships it. An
        // unlinked row (the plan's own kaemen example carries no link since D-586/D-589) must rank
        // exactly as before - no lemma is synthesised for it.
        store.putWord(WordEntry("kämen", 52L, setOf(PartOfSpeech.VERB)))
        store.putWord(WordEntry("kamen", 4198L, setOf(PartOfSpeech.VERB)))
        
        // Fold-equal (ä/a), so "kamen" is a cost-0 competitor at raw frequency - exactly the §1.10
        // shape; the answer stays the own-frequency order.
        assertEquals("kamen", provider.suggestionsFor("kämen", null).first().word.lowercase())
    }
    
    @Test
    fun `D-590 a self-linked form keeps its own ranking`() {
        // lemma == word: the max() would be a no-op, but the guard keeps the lookup from firing at all
        // and the ranking from ever depending on the merged entry's own value twice.
        store.putWord(WordEntry("gehen", 2337L, setOf(PartOfSpeech.VERB), "gehen"))
        store.putWord(WordEntry("geht", 100L, setOf(PartOfSpeech.VERB)))
        
        assertEquals("gehen", provider.suggestionsFor("gehen", null).first().word.lowercase())
    }
    
    @Test
    fun `D-641 M1 resolveSurfaceForNextWord shares the window's D-617-D-629 precedence`() {
        // A bundled-owned word: the bundled spelling is the neutral form, whatever casing arrives.
        store.putWord(WordEntry("Grüße", 20L))
        assertEquals("Grüße", provider.resolveSurfaceForNextWord("liebe", "grüße"))
        // A learned-only word (no bundled entry): the deliberately typed learned surface wins (D-629).
        store.learn("Fröhlich", null)
        assertEquals("Fröhlich", provider.resolveSurfaceForNextWord("der", "fröhlich"))
        // Unknown to both stores: the raw form stands.
        assertEquals("Xyzwort", provider.resolveSurfaceForNextWord("der", "Xyzwort"))
    }
    
    @Test
    fun `D-641 M1 the shared resolution answers exactly what the next-word window surfaces`() {
        // The drift pin for the factored-out tail: bundled word + bundled bigram + a learned
        // lowercase override - the bundled bigram owns the continuation, so both the window and the
        // M1 model-candidate resolution must land on the bundled surface (D-629's bundled-bigram
        // branch), one answer, two call sites.
        store.putWord(WordEntry("Grüße", 20L))
        store.putBigram("liebe", "Grüße", 3L)
        store.learn("grüße", null)
        
        val fromWindow = provider.nextWordSuggestions("liebe", null).single().word
        assertEquals("Grüße", fromWindow)
        assertEquals(fromWindow, provider.resolveSurfaceForNextWord("liebe", "grüße"))
    }

    // ------------------------------------------------------------------
    // D-669: the incognito read gate (bundledOnly) - the bar's answer comes from the bundled
    // dictionary and the bundled bigram tables alone: learned-only candidates are dropped, the
    // learned frequency/bigram/trigram boosts are skipped, and surfaces resolve to the bundled
    // spelling. Local store: the shared store above carries other rounds' fixtures, and these
    // tests need to control exactly which rows are bundled versus learned.
    // ------------------------------------------------------------------

    @Test
    fun `D-669 a learned-only word is never suggested under bundledOnly, but is without it`() {
        val localStore = InMemoryDictionaryStore()
        val localProvider = DictionarySuggestionProvider(localStore, diacriticFolding = Umlaut)
        localStore.putWord(WordEntry("Schaf", 10L))
        // A self-taught word (the D-37 shape): learned rows only, no bundled entry anywhere.
        repeat(3) { localStore.learn("Schatz", null) }

        assertTrue(localProvider.suggestionsFor("scha", null).map { it.word }.contains("Schatz"))
        assertFalse(localProvider.suggestionsFor("scha", null, bundledOnly = true).map { it.word }.contains("Schatz"))
        // The bundled word passes the same gate untouched.
        assertTrue(localProvider.suggestionsFor("scha", null, bundledOnly = true).map { it.word }.contains("Schaf"))
    }

    @Test
    fun `D-669 the learned bigram boost is skipped - a well-established personal pairing cannot flip the bundled ranking`() {
        val localStore = InMemoryDictionaryStore()
        val localProvider = DictionarySuggestionProvider(localStore, diacriticFolding = Umlaut)
        localStore.putWord(WordEntry("Hund", 10L))
        localStore.putWord(WordEntry("Haus", 10L))
        // The D-365 shape rebuilt locally: the learned bigram ("mein" -> "Hund", 50 uses =
        // well-established) outranks the bundled bigram ("mein" -> "Haus", 100) in the ordinary mode...
        localStore.putBigram("mein", "Haus", 100L)
        repeat(50) { localStore.learnContext("Hund", "mein") }
        assertEquals("Hund", localProvider.suggestionsFor("h", "mein").first().word)
        // ...and never under the incognito read gate: the bundled share alone ranks, so the corpus's
        // own 100-use pairing wins again.
        assertEquals("Haus", localProvider.suggestionsFor("h", "mein", bundledOnly = true).first().word)
    }

    @Test
    fun `D-669 next-word predictions answer from the bundled bigram tables only`() {
        val localStore = InMemoryDictionaryStore()
        val localProvider = DictionarySuggestionProvider(localStore, diacriticFolding = Umlaut)
        // A bundled-surface continuation ("der " -> "Hund") and a personal-only one
        // ("Marvin " -> the learned surname) for the same blank-slate moment.
        localStore.putWord(WordEntry("Hund", 50L))
        localStore.putBigram("der", "Hund", 3L)
        repeat(5) { localStore.learn("Fröhlich", "Marvin") }

        val ordinary = localProvider.nextWordSuggestions("Marvin", null).map { it.word }
        assertTrue(ordinary.contains("Fröhlich"), "the learned-only continuation must be offered in the ordinary mode")
        assertTrue(localProvider.nextWordSuggestions("Marvin", null, bundledOnly = true).isEmpty())
        assertTrue(localProvider.nextWordSuggestions("der", null, bundledOnly = true).map { it.word }.contains("Hund"))
    }

    @Test
    fun `D-669 autocorrect never targets a learned-only word under bundledOnly`() {
        val localStore = InMemoryDictionaryStore()
        val localProvider = DictionarySuggestionProvider(localStore, diacriticFolding = Umlaut)
        // The suite's own "kleiben" -> "kleinen" pair, with the correction target learned rather than
        // bundled: a real frequency via 250 reinforcements, so the ordinary mode's confidence bar passes.
        repeat(250) { localStore.learn("kleinen", null) }
        assertEquals("kleinen", localProvider.autocorrectFor("kleiben", null))
        assertNull(localProvider.autocorrectFor("kleiben", null, bundledOnly = true))
    }

    @Test
    fun `D-669 a personal casing override never surfaces in the next-word window`() {
        val localStore = InMemoryDictionaryStore()
        val localProvider = DictionarySuggestionProvider(localStore, diacriticFolding = Umlaut)
        // The D-617/D-264 personal-only continuation shape ("die " -> the typed "ETF" surface over a
        // bundled "etf" whose own corpus bigram does not exist): the ordinary window resolves the
        // learned surface (the personal tables carry the pair alone), and the incognito window answers
        // with the bundled spelling - the word itself is bundled, its casing override is personal.
        localStore.putWord(WordEntry("etf", 20L))
        localStore.learn("ETF", "die")

        assertEquals("ETF", localProvider.nextWordSuggestions("die", null).single().word)
        assertEquals("etf", localProvider.nextWordSuggestions("die", null, bundledOnly = true).single().word)
        assertEquals("etf", localProvider.resolveSurfaceForNextWord("die", "etf", bundledOnly = true))
    }
    
    private fun putFiscusWords(target: InMemoryDictionaryStore) {
        target.putWord(WordEntry("Fiskus", 42L, setOf(PartOfSpeech.NOUN)))
        target.putWord(WordEntry("Fischs", 7L, setOf(PartOfSpeech.NOUN)))
        target.putWord(WordEntry("Kabel", 588L, setOf(PartOfSpeech.NOUN)))
        target.putWord(WordEntry("Fabel", 390L, setOf(PartOfSpeech.NOUN)))
        target.putWord(WordEntry("Campus", 434L, setOf(PartOfSpeech.NOUN)))
        target.putWord(WordEntry("direkt", 4_772L))
    }
    
    @Test
    fun `D-724 c and k count like neighbouring keys, also at the start of a word`() {
        putFiscusWords(store)
        
        assertEquals(Correction("Fiskus", true), provider.bestCorrectionFor("Fiscus", null))
        assertEquals("Kabel", provider.autocorrectFor("Cabel", null))
        assertEquals("Campus", provider.autocorrectFor("Kampus", null))
        assertEquals("direkt", provider.autocorrectFor("direct", null))
        assertEquals("Fiskus", provider.suggestionsFor("fiscus", null).first().word)
    }
    
    @Test
    fun `D-724 a language without such letters corrects as before`() {
        putFiscusWords(store)
        val rules = object : LanguageRules by GermanRules {
            override fun soundAlikeLetters(): SoundAlikeLetters = SoundAlikeLetters.NONE
        }
        val without = DictionarySuggestionProvider(store, languageRules = rules, diacriticFolding = Umlaut)
        
        assertNull(without.autocorrectFor("Fiscus", null))
        assertEquals("Fabel", without.autocorrectFor("Cabel", null))
    }
    
    @Test
    fun `D-724 a swap costs as much as a neighbouring key, so the more frequent word wins`() {
        store.putWord(WordEntry("Front", 710L, setOf(PartOfSpeech.NOUN)))
        store.putWord(WordEntry("krönt", 13L))
        store.putWord(WordEntry("Fragen", 4_863L, setOf(PartOfSpeech.NOUN)))
        store.putWord(WordEntry("Kragen", 178L, setOf(PartOfSpeech.NOUN)))
        
        assertEquals("Front", provider.autocorrectFor("cront", null))
        assertEquals(Correction("Fragen", true, listOf("Kragen")), provider.bestCorrectionFor("cragen", null))
    }
    
    @Test
    fun `D-724 a known word is never replaced by one that sounds alike`() {
        store.putWord(WordEntry("Sikh", 13L, setOf(PartOfSpeech.NOUN)))
        store.putWord(WordEntry("sich", 159_213L))
        store.putWord(WordEntry("Karl", 900_000L, setOf(PartOfSpeech.PROPER_NOUN)))
        store.learn("Carl", null)
        
        assertNull(provider.autocorrectFor("Sikh", null))
        assertNull(provider.autocorrectFor("Carl", null))
    }
    
    @Test
    fun `D-724 the searches for neighbouring keys ignore letters that sound alike`() {
        putFiscusWords(store)
        
        assertEquals(listOf("Fischs"), provider.neighbouringKeyWords("fiscus").map { it.word })
        assertEquals(emptyList<String>(), provider.foreignNearMisses("direct").map { it.word })
        assertEquals(listOf("Fabel"), provider.foreignNearMisses("cabel").map { it.word })
    }
}
