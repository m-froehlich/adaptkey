// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import de.froehlichmedia.adaptkey.suggestion.Suggestion

/**
 * The outcome of running the tier-3 orchestration for one token.
 *
 * @property suggestions the suggestions to display: the tier-1 list unchanged when tier 3 was not
 *           activated, otherwise the tier-1 + tier-3 merge
 * @property capitalisation the §6 rule-6 capitalisation proposal, or null when none was made
 * @property activated whether tier 3 was actually consulted
 * @property tier1Confidence the computed tier-1 confidence (the value the C-06 threshold was gated on)
 * @property tier3 the raw tier-3 result (empty when not activated), for the adaptive-learning feedback
 */
data class Tier3Outcome(
    val suggestions: List<Suggestion>,
    val capitalisation: CapitalisationProposal?,
    val activated: Boolean,
    val tier1Confidence: Double,
    val tier3: Tier3Result
)

/**
 * Pure orchestration of the three-tier prediction pipeline (§9), composing the tier-1 confidence
 * measure, the C-06 activation policy, the tier-3 backend and the tier-1/tier-3 merge.
 *
 * The Android service supplies the tier-1 candidates and the context; this class decides whether the
 * mini-LLM is worth waking (per the C-06 threshold and backend availability), consults it when so, and
 * returns the merged suggestions plus the §6 capitalisation proposal. With the default
 * [NoopTier3Provider] the backend is never available, so [predict] always returns the tier-1 list
 * untouched and no proposal — the pipeline is present but completely inert until a real backend is
 * installed.
 *
 * @property provider the tier-3 backend (defaults to the inert [NoopTier3Provider])
 * @property completionKnown the completion gate (the Qwen3 device round 8 call): the model
 *           continues ANY fragment - a typo's letter run gets a plausible letter appended
 *           ("dmm" -> "dmmk") and the refinement weight would promote that echo to the bar's
 *           first slot. A completion the gate does not know is the model amplifying noise, not
 *           completing a word, and is dropped; a known completion (the casus-aware form the
 *           dictionary catalogues) survives and rides the refinement weight. The service wires
 *           the dictionary store here; the default lets everything through (the tests).
 * @property fragmentIsDictPrefix the gate's PREFIX clause (the plan's M5, the user's call to
 *           build): a completion survives when the completed word is dict-known OR the typed
 *           fragment is itself a dictionary prefix - re-opening the completions of real-word
 *           prefixes ("Künstl" -> "Künstlerin") while the pure-noise fragments ("dmm" - a prefix
 *           of nothing) stay dead. The service wires the store's prefix query here; the default
 *           (false) keeps the known-only gate (the tests).
 */
class Tier3Orchestrator(
    private val provider: Tier3Provider = NoopTier3Provider,
    private val completionKnown: (String) -> Boolean = { true },
    private val fragmentIsDictPrefix: (String) -> Boolean = { false }
) {
    
    /**
     * The refinement merge's tier-3 weight (the Qwen3 device round 7 call): the completion is
     * CONTEXT-CONDITIONED - the model saw the whole sentence, so its form carries the casus the
     * dictionary completions cannot know ("Das Kabel des" + "t" -> "türkischen", a declined
     * form, while the dictionary offers the base forms Tod/Teil/Tag). Weighted above the
     * dictionary's normalised maximum (1.0), the completion displaces the base-form chips to
     * the trailing slots whenever the C-06 gate fired - the gate is what makes the displacement
     * safe: the model only speaks when the dictionary was unsure. Dictionary quality decides
     * only whether the completion AGREES with a dict entry (merged, non-amber) or stands alone
     * (amber) - the displacement holds in both cases, which keeps it language-independent
     * (a sparsely-catalogued language gains the most: every context-aware form is amber).
     */
    private val refinementTier3Weight = 1.25
    
    /**
     * Runs the pipeline for one token.
     *
     * @param input the current composing token
     * @param previousWord the most recently committed word, or null
     * @param sentence the full-sentence context for tier 3 (A-02, no reset at punctuation)
     * @param tier1 the ranked tier-1 candidates
     * @param threshold the configured C-06 activation threshold
     * @param limit the maximum number of merged suggestions to return
     * @return the [Tier3Outcome] for this token
     */
    fun predict(
        input: String,
        previousWord: String?,
        sentence: String,
        tier1: List<Suggestion>,
        threshold: LlmActivationThreshold,
        limit: Int
    ): Tier3Outcome {
        val confidence = Tier1Confidence.confidence(tier1)
        if (!Tier3Activation.shouldActivate(confidence, threshold, provider.isAvailable)) {
            return Tier3Outcome(tier1, null, activated = false, tier1Confidence = confidence, tier3 = Tier3Result.EMPTY)
        }
        val result = provider.predict(Tier3Request(input, previousWord, sentence))
        // The completion gate (the device round 8 call): the model continues ANY fragment, so
        // an unknown completion is the model amplifying the user's noise - dropped before the
        // merge can promote it (the refinement weight would put the echo in the first slot).
        // M5's PREFIX clause: the gate opens when the typed fragment is itself a dictionary
        // prefix - the completions of real-word prefixes survive even when the completed word
        // is unknown to the dictionary, while the pure-noise fragments (a prefix of nothing)
        // stay dead. The clause is input-dependent, evaluated once per request.
        val prefixSurvives = fragmentIsDictPrefix(input)
        val gated = result.copy(suggestions = result.suggestions.filter { prefixSurvives || completionKnown(it.word) })
        // The refinement weight (the device round 7 call): the surviving completion is context-
        // conditioned (the casus the dictionary cannot know) and displaces the context-free base
        // forms - see [refinementTier3Weight].
        val merged = SuggestionMerger.merge(tier1, gated.suggestions, limit, refinementTier3Weight)
        return Tier3Outcome(merged, gated.capitalisation, activated = true, tier1Confidence = confidence, tier3 = gated)
    }
}
