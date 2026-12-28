// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

/**
 * Source of word suggestions and autocorrect decisions for the current input token.
 *
 * {@link StubSuggestionProvider} is a placeholder; the SQLite-backed
 * {@link de.froehlichmedia.adaptkey.dictionary.DictionarySuggestionProvider} is the real tier-1
 * predictor. The fastText language detection and the mini-LLM tiers from the specification slot in
 * later behind the same interface without changing the suggestion-bar wiring.
 */
interface SuggestionProvider {
    
    /**
     * Ranked candidates for the given input token.
     *
     * @param input the current composing token (never blank when called)
     * @param previousWord the most recently committed word for n-gram context, or null at a fresh start
     * @param previousPreviousWord D-366: the word committed two positions before, or null when unknown -
     *        lets an implementation elevate a candidate already known via the personal trigram table (the
     *        same Stupid Backoff preference [nextWordSuggestions] already applies, D-246), not only when
     *        nothing has been typed yet. Ignored by a provider with no trigram data source.
     * @param includeExpensiveFallbacks D-160/D-208: whether the implementation may also run its costlier
     *        searches - D-12's own fuzzy-neighbour matching (cost grows with the token's own length,
     *        unconditionally once long enough to qualify) and, only once those also find nothing, the
     *        expensive last-resort searches (compound reconstruction, wide-budget fuzzy matching). The
     *        per-keystroke hot path passes false (prefix completion only); the default keeps the full
     *        behaviour for every other caller. Implementations without such tiers ignore it.
     * @param isCancelled D-211: polled between candidates during the costlier searches above - true once
     *        this call has been superseded by more recent input, so a background-thread search can stop
     *        partway through instead of finishing pointless work for a token nobody is waiting on any more.
     *        Checked cooperatively, not a hard interrupt (see [de.froehlichmedia.adaptkey.AdaptKeyService]'s
     *        own KDoc on why a forcible thread kill is neither safe nor, on current JDKs, reliably possible
     *        at all). The default never cancels, since a synchronous caller has nothing to poll against.
     * @param bundledOnly D-669: answer from the bundled dictionary and the bundled bigram tables ONLY -
     *        the incognito mode's read gate. Learned-only candidates are dropped, the learned frequency
     *        and learned bigram/trigram boosts are skipped (the bundled share alone ranks), and pinned
     *        continuations resolve to bundled surfaces. The flag exists per call because one provider
     *        instance serves every field; the default keeps every existing caller's behaviour unchanged.
     *        Deliberately the second-to-last parameter, before [isCancelled]: the pipeline's call sites
     *        pass it by name with the cancellation lambda trailing, which Kotlin maps to the LAST
     *        parameter.
     * @return candidates sorted by descending [Suggestion.score]; may include or omit [input]
     *         (the controller enforces S-02)
     */
    fun suggestionsFor(
        input: String,
        previousWord: String?,
        previousPreviousWord: String? = null,
        includeExpensiveFallbacks: Boolean = true,
        bundledOnly: Boolean = false,
        isCancelled: () -> Boolean = { false }
    ): List<Suggestion>
    
    /**
     * @param word the word to check
     * @return true if [word] is a known, valid word (drives the S-05 confirmation highlight)
     */
    fun isKnownWord(word: String): Boolean
    
    /**
     * D-587: the word's own frequency in this provider's language, from the same merged
     * bundled+learned entry view [isKnownWord] reads - so the two answers are consistent by
     * construction: 0 exactly when the word is unknown here. Consulted by the D-106 stage-2
     * cross-language veto ([de.froehlichmedia.adaptkey.AdaptKeyService.knownInOtherLanguage]),
     * which since D-587 is frequency-scaled: a foreign-language entry only trips the veto once
     * it is an established word of that language (at least
     * [de.froehlichmedia.adaptkey.dictionary.CorrectionConfidence.VETO_FOREIGN_FREQUENCY]), so
     * rare-but-legitimate foreign words (the D-106 veto victim class) stop deadening German
     * silent-correction paths on their own surfaces.
     *
     * @param word the word to look up (any case)
     * @return the dictionary frequency, or 0 when the word is unknown in this language
     */
    fun frequencyOf(word: String): Long
    
    /**
     * The replacement an autocorrect would apply to [input] on the next delimiter, if any (S-06).
     *
     * @param input the current composing token
     * @param previousWord the most recently committed word for n-gram context, or null at a fresh start
     * @param bundledOnly D-669: scan bundled candidates only - the incognito read gate, so a silent
     *        rewrite in a flagged field can never target a learned-only word. See
     *        [suggestionsFor]'s own KDoc for the per-call rationale.
     * @return the proposed replacement, or null when the input is accepted as typed (A-01)
     */
    fun autocorrectFor(input: String, previousWord: String?, bundledOnly: Boolean = false): String?
    
    /**
     * The known word [input] becomes by restoring only its diacritics (D-48: umlauts / ß are first-class
     * characters). Used to veto an A-05 split so a real umlaut word (`konnen`) is corrected to `können`,
     * not cut into fragments. The default implementation reports no restoration.
     *
     * @param input the current composing token
     * @param previousWord the most recently committed word, for tie-breaking; may be null
     * @param bundledOnly D-669: restore only to a bundled word - the incognito read gate.
     * @return the diacritic-restored known word, or null when there is none
     */
    fun diacriticRestoration(input: String, previousWord: String?, bundledOnly: Boolean = false): String? = null
    
    /**
     * The autocorrection for [input], but only when it is high-confidence (D-67): a low edit cost, e.g. a
     * single neighbouring-key substitution or better. Used to veto an A-05 split so a split never beats a
     * much safer whole-word correction (`kleiben` -> `kleinen`, not `klei` + `en` - `b`/`n` are adjacent
     * keys). The default falls back to [autocorrectFor], since a placeholder provider has no cost tiers to
     * be more selective with.
     *
     * @param input the current composing token
     * @param previousWord the most recently committed word for n-gram context, or null at a fresh start
     * @param bundledOnly D-669: scan bundled candidates only - the incognito read gate.
     * @return the high-confidence autocorrect replacement, or null when none qualifies
     */
    fun highConfidenceCorrection(input: String, previousWord: String?, bundledOnly: Boolean = false): String? =
        autocorrectFor(input, previousWord, bundledOnly)
    
    /**
     * D-207: [autocorrectFor]'s own result, plus whether that exact candidate also qualifies as
     * [highConfidenceCorrection] - answered from a single search where possible, since autocorrectFor's
     * search space is already a superset of highConfidenceCorrection's tighter cost budget. Replaces the
     * call site that previously called both independently on the same input just to answer a yes/no cost
     * question about the very candidate [autocorrectFor] already found - a whole second candidate search
     * wasted on every commit. The default (no cost tiers to share) simply calls both separately.
     *
     * @param input the current composing token
     * @param previousWord the most recently committed word for n-gram context, or null at a fresh start
     * @param bundledOnly D-669: scan bundled candidates only - the incognito read gate. See
     *        [suggestionsFor]'s own KDoc for the per-call rationale.
     * @param isCancelled polled during the candidate scan; once true the caller discards the result, so
     *        the search may stop early and return anything (it must not be relied on)
     * @return the correction and whether it is high-confidence, or null when [autocorrectFor] is null
     */
    fun bestCorrectionFor(
        input: String,
        previousWord: String?,
        bundledOnly: Boolean = false,
        isCancelled: () -> Boolean = { false }
    ): Correction? {
        val word = autocorrectFor(input, previousWord, bundledOnly) ?: return null
        return Correction(word, highConfidenceCorrection(input, previousWord, bundledOnly) == word)
    }
    
    /**
     * Next-word predictions to show once a word has been committed and no token is being composed yet
     * (D-43): the most likely words to follow [previousWord], by bigram probability - or, when
     * [previousPreviousWord] is also known and a trigram match exists, elevated by that sparser but more
     * specific two-word-context signal (D-246, S-07). The default returns none, so a non-predicting
     * provider simply leaves the bar empty.
     *
     * D-654 M2 (the casus engine's word-end redesign): the sentence-start OUTPUT suppression - the
     * first word of a sentence is practically never suggestible (no casus context), and the D-651
     * legacy cross-sentence bigram rows (already learned before the learning cut, unidentifiable
     * retroactively) must never be OUTPUT there. The caller passes [atSentenceStart] from the same
     * live `SentenceBoundary` derivation the D-651 learning cut and the auto-capital arming ask; a
     * true value answers an empty list outright, before any store query runs. D-651's chain clear
     * already makes [previousWord] null at every boundary the derivation recognises - the flag is
     * the structural guarantee that no path that ever restores a non-null previous word can surface
     * rows at a sentence start.
     *
     * @param previousWord the most recently committed word
     * @param previousPreviousWord the word committed two positions before, or null when unknown/at a
     *        fresh start - ignored by a provider with no trigram data source
     * @param atSentenceStart true when the caret sits at the start of a new sentence (the D-654 M2
     *        output suppression; false by default, so existing call sites keep their behaviour)
     * @param bundledOnly D-669: predict from the bundled bigram tables only - the incognito read gate.
     *        The personal trigram pass is skipped outright, the learned bigram boost is skipped, and
     *        learned-only continuations are dropped. See [suggestionsFor]'s own KDoc for the per-call
     *        rationale.
     * @return predicted next words as ranked suggestions, most likely first - never any at a sentence
     *         start
     */
    fun nextWordSuggestions(
        previousWord: String,
        previousPreviousWord: String? = null,
        atSentenceStart: Boolean = false,
        bundledOnly: Boolean = false
    ): List<Suggestion> = emptyList()
    
    /**
     * D-641 M1: resolves a tier-3 next-word candidate to the surface the active dictionary owns for it
     * - the exact D-617/D-629 precedence the next-word window itself uses (the bundled spelling is the
     * neutral form where the bundled corpus owns the word; a learned entry's deliberately typed surface
     * wins where the personal tables carry it alone), so the model's raw output can never surface a
     * casing the dictionaries disagree with and the merge can combine an agreement candidate into its
     * window twin's slot. The default returns [word] unchanged, so a provider without the store-backed
     * resolution simply surfaces the model's own form.
     *
     * @param previousWord the most recently committed word (the resolution's bigram evidence)
     * @param word the raw model candidate
     * @param bundledOnly D-669: resolve to the bundled surface only - the incognito read gate, so a
     *        personal casing override never surfaces in a flagged field.
     * @return the resolved surface
     */
    fun resolveSurfaceForNextWord(previousWord: String, word: String, bundledOnly: Boolean = false): String = word
    
    /**
     * §44: whether a known [word] should still be treated as correctable in favour of [candidate] - true
     * only when [candidate] is dramatically more frequent, e.g. [word] is a rare dictionary entry that
     * coincidentally matches a typo of a far more common word (`due` blocking a correction to `die` purely
     * for existing in the dictionary at all, regardless of how implausible it is that `due` was intended).
     * D-404 Tier 2: never true when [word] and [candidate] belong to the same dictionary word family (e.g.
     * "Kugel"/"Kugeln") - a family sibling is never coincidental noise, so it is never overridden regardless
     * of frequency. Used by both [autocorrectFor]'s own A-01 guard and the raw-coordinate correction
     * fallback, so they agree. The default (no frequency data available) never overrides a known word.
     *
     * @param word the known word A-01 would otherwise protect
     * @param candidate the correction under consideration
     * @return true when [word]'s A-01 protection should be set aside for [candidate]
     */
    fun shouldOverrideKnownWord(word: String, candidate: String): Boolean = false
    
    /**
     * @param word the typed word, whatever its casing
     *
     * @return D-688: whether [word] is a real inflected form, even if the word list does not contain it; false if blacklisted
     */
    fun isUsualForm(word: String): Boolean = false
    
    /**
     * D-687: the common words of this language that are one slip away from [input], see [ForeignNearMiss].
     *
     * @param input the typed word, known in another language
     * @param bundledOnly whether learned words must not be used (D-669)
     *
     * @return the words; empty if this language knows [input] itself, or does not correct such words
     */
    fun foreignNearMisses(input: String, bundledOnly: Boolean = false): List<ForeignNearMiss.Target> = emptyList()
    
    /**
     * D-684: the known words that differ from [input] by one neighbouring key at most, or by diacritics only.
     *
     * @param input the typed word
     * @param bundledOnly whether learned words must not be used (D-669)
     * @param isCancelled polled during the search; once true the result is worthless
     *
     * @return the words, best first
     */
    fun neighbouringKeyWords(input: String, bundledOnly: Boolean = false, isCancelled: () -> Boolean = { false }): List<Suggestion> = emptyList()
    
    /**
     * D-558: a competing, far more frequent lowercase reading of a noun-only [input], or null.
     *
     * §6 rule 3 force-capitalises a word that exists only as a noun - a rule that is deliberately
     * frequency-blind on its own: "dur" (the rare noun "Dur", frequency 501 in the bundled corpus) was
     * force-capitalised at commit even though the one adjacent-key slip "u"->"i" produces "dir"
     * (frequency 12,713, ratio 25.4x), a far more plausible reading of what was actually typed. This
     * method is the one competitive check that repairs exactly that: among the token's own
     * adjacent-key-level (cost 1) neighbours it finds a non-noun-only word that clears
     * {@link CorrectionConfidence#forKnownWordOverride} at the current aggressiveness level's chip-offer
     * bar - the same calibrated curve as the A-01 override, deliberately compared against the *lower*
     * chip threshold, because wrongly withholding a capital costs the user nothing (the word simply stays
     * as typed) while wrongly imposing one rewrites their word. The result feeds
     * [de.froehlichmedia.adaptkey.capitalisation.CapitalisationEngine]'s rule-3 gate; it is never a
     * correction itself and never auto-applied anywhere.
     *
     * The default (no frequency/POS data to compare) reports no competitor, leaving rule 3 untouched.
     *
     * @param input the current composing token (any case)
     * @return the highest-frequency competing lowercase word in its canonical case, or null
     */
    fun competingLowercaseWord(input: String): String? = null

    /**
     * D-431: whether an ordinary candidate search for [input] already finds something "obvious", without
     * resorting to a last-resort, never-trusted-even-for-a-chip fallback (if the implementation has one at
     * all). Used by [de.froehlichmedia.adaptkey.AdaptKeyService]'s own A-13 gate
     * ([de.froehlichmedia.adaptkey.suggestion.MissedBackspaceRecovery], D-377) to decide whether that
     * evidence-based repair still deserves its own chance, independent of whether [suggestionsFor]'s own
     * last-resort tier separately, coincidentally, also turned up an unrelated real word. The default
     * (no tiered fallback to distinguish) simply reports whether [suggestionsFor] finds anything at all.
     *
     * @param input the current composing token
     * @param previousWord the most recently committed word for n-gram context, or null at a fresh start
     * @param previousPreviousWord the word committed two positions before, or null when unknown
     * @return true when an ordinary (non-last-resort) candidate search already finds something
     */
    fun hasObviousCandidate(input: String, previousWord: String?, previousPreviousWord: String? = null): Boolean {
        return suggestionsFor(input, previousWord, previousPreviousWord).isNotEmpty()
    }
    
    /**
     * D-202: whether [word] looks like a plausible but incorrectly-unsplit compound (D-116's own noun +
     * Fugenelement + resolvable-rest recognition) - used only to slow down how eagerly such a token is
     * learned as if it were a genuine single word (see [de.froehlichmedia.adaptkey.AdaptKeyService]'s D-37
     * promotion threshold), never to auto-split or suggest anything itself. The default reports no opinion
     * (a placeholder provider has no compound recognition to consult).
     *
     * @param word the word being considered for learning (any case)
     * @return true when [word] resolves to a plausible compound reconstruction
     */
    fun looksLikeUnsplitCompound(word: String): Boolean = false
}
