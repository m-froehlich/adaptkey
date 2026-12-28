// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import de.froehlichmedia.adaptkey.dictionary.AutoSplitMode
import de.froehlichmedia.adaptkey.dictionary.CorrectionConfidence
import de.froehlichmedia.adaptkey.dictionary.DictionaryStore
import de.froehlichmedia.adaptkey.dictionary.SplitResult
import de.froehlichmedia.adaptkey.dictionary.TokenRepair
import de.froehlichmedia.adaptkey.language.DiacriticFoldingRegistry
import de.froehlichmedia.adaptkey.language.ForeignWordLevel
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.suggestion.Correction
import de.froehlichmedia.adaptkey.suggestion.ForeignNearMiss
import de.froehlichmedia.adaptkey.suggestion.SuggestionProvider

/**
 * An immutable view of the dictionary pipeline for one composing token, taken on the main thread so
 * background work never reads the service fields `selectActiveDictionary` reassigns on every key.
 *
 * @property tokenLanguage the language the token was routed to (A-03)
 * @property activeLanguage the user's active language when the snapshot was taken
 * @property contextSuppressesAutocorrect A-03's foreign-context verdict for the token
 * @property provider the token language's provider
 * @property store the token language's store
 * @property tokenRepair the token language's TokenRepair
 * @property providers every installed language's provider
 * @property stores every installed language's store
 * @property previousWord the word before the token
 * @property previousPreviousWord the word before that
 * @property autocorrectEnabled the autocorrect toggle
 * @property autoSplitMode the A-05 split mode
 * @property autoCapitalisation the C-28 capitalisation toggle
 * @property spaceAmbiguousIndices the token's T-05 space-ambiguous tap positions
 * @property bundledOnly D-669: whether the focused field is incognito-effective - the provider answers
 *        come from the bundled data only (captured per token, so the background passes and the commit
 *        plan see the same mode the snapshot was taken under)
 * @property tapAlternatives D-687: the token with one letter replaced by that of the next-best key for its tap, in lower case, and
 *           the gap between the two keys (see [de.froehlichmedia.adaptkey.suggestion.RawCoordinateCorrection.Respelling])
 * @property textBefore D-687: the text before the token
 * @property foreignWords D-684: what happens to words of another installed language
 * @property secondLanguage D-684: the language the bar offers one word of, or null; it never takes part in the commit decision
 */
internal class PipelineSnapshot(
    val tokenLanguage: Language,
    val activeLanguage: Language,
    val contextSuppressesAutocorrect: Boolean,
    val provider: SuggestionProvider,
    val store: DictionaryStore,
    val tokenRepair: TokenRepair,
    val providers: Map<Language, SuggestionProvider>,
    val stores: Map<Language, DictionaryStore>,
    val previousWord: String?,
    val previousPreviousWord: String?,
    val autocorrectEnabled: Boolean,
    val autoSplitMode: AutoSplitMode,
    val autoCapitalisation: Boolean,
    val spaceAmbiguousIndices: Set<Int>,
    val bundledOnly: Boolean = false,
    val tapAlternatives: Map<String, Double> = emptyMap(),
    val textBefore: String = "",
    val foreignWords: ForeignWordLevel = ForeignWordLevel.DEFAULT,
    val secondLanguage: Language? = null
) {

    /**
     * @param typed the token the plan is for
     * @param revertConfirmed whether the commit is an A-07 revert retry
     * @return the key a commit plan for [typed] under this snapshot is stored and looked up by
     */
    fun planKey(typed: String, revertConfirmed: Boolean): CommitPlanKey {
        return CommitPlanKey(
            typed, previousWord, previousPreviousWord, tokenLanguage, activeLanguage, contextSuppressesAutocorrect,
            autocorrectEnabled, autoSplitMode, autoCapitalisation, revertConfirmed, spaceAmbiguousIndices, bundledOnly, foreignWords,
            PipelineIdentity(provider, store, tokenRepair, providers, stores)
        )
    }

    /** @return the summed write generation of every store, or null when one does not track writes */
    fun storeGeneration(): Long? = CommitPlanner.storeGeneration(stores.values)
}

/**
 * Everything a commit's correction decision depends on besides the dictionary contents (which
 * [CommitPlan.generation] covers). Equal keys mean the synchronous chain would decide the same.
 * The touch-model-dependent raw-coordinate correction is not part of the plan (see [CommitPlan]).
 */
internal data class CommitPlanKey(
    val typed: String,
    val previousWord: String?,
    val previousPreviousWord: String?,
    val tokenLanguage: Language,
    val activeLanguage: Language,
    val contextSuppressesAutocorrect: Boolean,
    val autocorrectEnabled: Boolean,
    val autoSplitMode: AutoSplitMode,
    val autoCapitalisation: Boolean,
    val revertConfirmed: Boolean,
    val spaceAmbiguousIndices: Set<Int>,
    val bundledOnly: Boolean,
    val foreignWords: ForeignWordLevel,
    val pipeline: PipelineIdentity
)

/**
 * Compares the pipeline objects by identity: a rebuilt provider (e.g. a changed aggressiveness level)
 * or a reinstalled store makes an older key unequal even if it would compare equal structurally.
 */
internal class PipelineIdentity(private vararg val parts: Any) {

    override fun equals(other: Any?): Boolean {
        if (other !is PipelineIdentity || other.parts.size != parts.size) {
            return false
        }
        return parts.indices.all { parts[it] === other.parts[it] }
    }

    override fun hashCode(): Int = parts.fold(17) { hash, part -> hash * 31 + System.identityHashCode(part) }
}

/**
 * The commit decision for one token, computed off the main thread while typing.
 *
 * Covers the dictionary-only steps of `finalizeAndCommit`: the cross-language veto, diacritic
 * restoration, the edit-distance correction, the A-05 split (only when nothing else corrected), and the
 * capitalisation inputs for the word the chain is expected to commit. The raw-coordinate fallback stays
 * on the main thread: it reads the touch model, which every tap (including the commit's own) mutates.
 * When it finds a correction at commit, the split is dropped and the capitalisation inputs are
 * recomputed for its word.
 *
 * @property generation the summed store write generation the plan was computed against
 * @property nearMiss D-687: the decision about a word another language knows; if it is to be corrected, [bestCorrection] does so
 * @property split the confidence-cleared split, computed only when [splitComputed]
 * @property expectedCorrected the word the chain commits unless the raw-coordinate fallback fires
 * @property tier1KnewExpected whether the provider knew [expectedCorrected] before this commit
 * @property competitorForExpected the §6 rule-3 lowercase competitor for [expectedCorrected]
 * @property competitorComputed whether [competitorForExpected] was computed (C-28 on, not a revert)
 * @property computedAt the planner clock when the plan started; the learned-word boosts read the wall
 *        clock (recency steps), so a caller should not use a plan computed long before the commit
 */
internal class CommitPlan(
    val key: CommitPlanKey,
    val generation: Long,
    val knownElsewhere: Boolean,
    val nearMiss: ForeignNearMiss.Result?,
    val diacriticWord: String?,
    val bestCorrection: Correction?,
    val splitComputed: Boolean,
    val split: SplitResult?,
    val expectedCorrected: String,
    val tier1KnewExpected: Boolean,
    val competitorComputed: Boolean,
    val competitorForExpected: String?,
    val bestCorrectionMs: Long,
    val totalMs: Long,
    val computedAt: Long
)

/**
 * The individual steps of the commit correction chain, shared by the synchronous path in
 * `finalizeAndCommit` and the background [plan], so both decide identically.
 */
internal object CommitPlanner {

    /**
     * D-106 stage 2 / D-587: whether [token] is an established word of a language other than
     * [activeLanguage]. A token blacklisted in the token language's own store waives the shield. D-684: so does [foreignWords] if it
     * protects no foreign words.
     */
    fun knownElsewhere(
        token: String,
        tokenStore: DictionaryStore,
        providers: Map<Language, SuggestionProvider>,
        activeLanguage: Language,
        foreignWords: ForeignWordLevel = ForeignWordLevel.DEFAULT
    ): Boolean {
        if (!foreignWords.isProtecting || tokenStore.isBlacklisted(token)) {
            return false
        }
        return providers.any { (language, otherProvider) ->
            language != activeLanguage && otherProvider.isKnownWord(token) &&
                otherProvider.frequencyOf(token) >= CorrectionConfidence.VETO_FOREIGN_FREQUENCY
        }
    }

    /** The combined autocorrect suppression `finalizeAndCommit` gates every silent rewrite on. */
    fun suppressAutocorrect(
        contextSuppresses: Boolean,
        knownElsewhere: Boolean,
        autocorrectEnabled: Boolean,
        revertConfirmed: Boolean
    ): Boolean = contextSuppresses || knownElsewhere || !autocorrectEnabled || revertConfirmed

    /** D-154/D-155: the German diacritic restoration, independent of the suppression flag. */
    fun diacriticWord(
        typed: String,
        previousWord: String?,
        activeLanguage: Language,
        autocorrectEnabled: Boolean,
        revertConfirmed: Boolean,
        providers: Map<Language, SuggestionProvider>,
        bundledOnly: Boolean = false
    ): String? {
        return if (!revertConfirmed && activeLanguage == Language.GERMAN && autocorrectEnabled) {
            providers.getValue(Language.GERMAN).diacriticRestoration(typed, previousWord, bundledOnly)
        } else {
            null
        }
    }

    /** D-207: the edit-distance correction, skipped when a diacritic word won or autocorrect is held back. */
    fun bestCorrection(
        typed: String,
        previousWord: String?,
        provider: SuggestionProvider,
        diacriticWord: String?,
        suppress: Boolean,
        isCancelled: () -> Boolean = { false },
        bundledOnly: Boolean = false
    ): Correction? {
        return if (diacriticWord != null || suppress) {
            null
        } else {
            provider.bestCorrectionFor(typed, previousWord, bundledOnly, isCancelled)
        }
    }

    /**
     * D-687: the decision about [typed], a word another language knows ([knownElsewhere]).
     *
     * @param snapshot the token's pipeline
     * @param typed the word as typed
     *
     * @return null if it is not one slip away from a common word, or if nothing may be corrected here
     */
    fun nearMiss(snapshot: PipelineSnapshot, typed: String): ForeignNearMiss.Result? {
        if (!snapshot.autocorrectEnabled || snapshot.contextSuppressesAutocorrect || snapshot.tokenLanguage != snapshot.activeLanguage) {
            return null
        }
        val targets = snapshot.provider.foreignNearMisses(typed, snapshot.bundledOnly)
        if (targets.isEmpty()) {
            return null
        }
        val folding = DiacriticFoldingRegistry.foldingFor(snapshot.activeLanguage)
        val taps = snapshot.tapAlternatives.mapKeys { folding.fold(it.key) }
        val others = snapshot.providers.filterKeys { it != snapshot.activeLanguage }.values
        return ForeignNearMiss.judge(
            others.filter { it.isKnownWord(typed) }.maxOfOrNull { it.frequencyOf(typed) } ?: 0L,
            targets,
            tapGapOf = { taps[folding.fold(it.word.lowercase())] },
            isForeignContext = { isForeignContext(snapshot.textBefore, snapshot.provider, others) }
        )
    }
    
    /**
     * D-687 §3.3: whether the last telling word of the unfinished sentence belongs to another language only. A word both languages
     * know, or neither, says nothing.
     */
    private fun isForeignContext(textBefore: String, active: SuggestionProvider, others: Collection<SuggestionProvider>): Boolean {
        val sentence = textBefore.substring(textBefore.indexOfLast { it in SENTENCE_ENDS } + 1)
        for (word in WORD.findAll(sentence).map { it.value }.toList().takeLast(MAX_CONTEXT_WORDS).asReversed()) {
            val isActive = active.isKnownWord(word)
            val isForeign = others.any { it.isKnownWord(word) && it.frequencyOf(word) >= CorrectionConfidence.VETO_FOREIGN_FREQUENCY }
            if (isActive != isForeign) {
                return isForeign
            }
        }
        return false
    }
    
    /** @return what the mini-LLM may be asked about [nearMiss], a correction or only an offer; null if the word is protected */
    fun nearMissCandidate(nearMiss: ForeignNearMiss.Result?): Correction? {
        return nearMiss?.takeIf { it.verdict != ForeignNearMiss.Verdict.PROTECT }?.let { Correction(it.target.word, highConfidence = true, nearMiss = it) }
    }
    
    /** @return the correction [nearMiss] demands, or null if the word stays for now */
    fun nearMissCorrection(nearMiss: ForeignNearMiss.Result?): Correction? = nearMissCandidate(nearMiss)?.takeUnless { it.isOffer }
    
    private const val SENTENCE_ENDS = ".!?\n"
    private const val MAX_CONTEXT_WORDS = 4
    private val WORD = Regex("[\\p{L}'’]+")
    
    /** D-404/D-473/D-352: a split is only tried once every safer correction found nothing. */
    fun splitAllowed(
        diacriticWord: String?,
        autocorrected: String?,
        rawCorrected: String?,
        suppress: Boolean,
        autoSplitMode: AutoSplitMode
    ): Boolean {
        return diacriticWord == null && autocorrected == null && rawCorrected == null && !suppress &&
            autoSplitMode == AutoSplitMode.AUTOMATIC
    }

    /** D-473/D-504: the split, applied only above its own confidence bar. */
    fun split(
        typed: String,
        spaceAmbiguousIndices: Set<Int>,
        previousWord: String?,
        tokenRepair: TokenRepair,
        isCancelled: () -> Boolean = { false }
    ): SplitResult? {
        return tokenRepair.trySplit(typed, spaceAmbiguousIndices, previousWord, isCancelled)
            ?.takeIf { it.confidence >= CorrectionConfidence.SPLIT_AUTO_APPLY_CONFIDENCE }
    }

    /** @return the summed write generation of [stores], or null when one does not track writes */
    fun storeGeneration(stores: Collection<DictionaryStore>): Long? {
        var sum = 0L
        for (store in stores) {
            val generation = store.writeGeneration()
            if (generation == DictionaryStore.UNTRACKED_GENERATION) {
                return null
            }
            sum += generation
        }
        return sum
    }

    /**
     * Computes the whole plan for [typed] under [snapshot]. Blocking; meant for a background thread.
     *
     * @param clock a millisecond clock for the timings
     * @param isCancelled polled between steps; true abandons the plan
     * @return the plan, or null when cancelled or when a store does not track writes
     */
    fun plan(
        snapshot: PipelineSnapshot,
        typed: String,
        clock: () -> Long,
        isCancelled: () -> Boolean = { false }
    ): CommitPlan? {
        val generation = snapshot.storeGeneration() ?: return null
        val startedAt = clock()
        val previous = snapshot.previousWord
        val knownElsewhere = knownElsewhere(typed, snapshot.store, snapshot.providers, snapshot.activeLanguage, snapshot.foreignWords)
        val suppress = suppressAutocorrect(
            snapshot.contextSuppressesAutocorrect, knownElsewhere, snapshot.autocorrectEnabled, revertConfirmed = false
        )
        if (isCancelled()) {
            return null
        }
        val diacriticWord = diacriticWord(
            typed, previous, snapshot.activeLanguage, snapshot.autocorrectEnabled, revertConfirmed = false,
            providers = snapshot.providers, bundledOnly = snapshot.bundledOnly
        )
        if (isCancelled()) {
            return null
        }
        val bestStartedAt = clock()
        val nearMiss = if (knownElsewhere && diacriticWord == null) nearMiss(snapshot, typed) else null
        val bestCorrection = nearMissCorrection(nearMiss) ?: bestCorrection(
            typed, previous, snapshot.provider, diacriticWord, suppress, isCancelled, snapshot.bundledOnly
        )
        val bestCorrectionMs = clock() - bestStartedAt
        if (isCancelled()) {
            return null
        }
        val splitComputed = splitAllowed(diacriticWord, bestCorrection?.word, null, suppress, snapshot.autoSplitMode)
        val split = if (splitComputed) {
            split(typed, snapshot.spaceAmbiguousIndices, previous, snapshot.tokenRepair, isCancelled)
        } else {
            null
        }
        if (isCancelled()) {
            return null
        }
        val expected = diacriticWord ?: bestCorrection?.word ?: typed
        val tier1Knew = snapshot.provider.isKnownWord(expected)
        val competitorComputed = snapshot.autoCapitalisation
        val competitor = if (competitorComputed) snapshot.provider.competingLowercaseWord(expected) else null
        if (isCancelled()) {
            return null
        }
        return CommitPlan(
            snapshot.planKey(typed, revertConfirmed = false), generation, knownElsewhere, nearMiss, diacriticWord, bestCorrection,
            splitComputed, split, expected, tier1Knew, competitorComputed, competitor,
            bestCorrectionMs, clock() - startedAt, startedAt
        )
    }
}
