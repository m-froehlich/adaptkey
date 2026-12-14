// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

/**
 * The casus inflection (D-654, the llm-casus-engine plan): the LLM's word-end job after the M2 drop
 * of the free next-word chips. The delivered tier-1 chips (the learned bigram/trigram + dictionary
 * candidates) are already real words - their FORM may be wrong for the sentence's casus - so the
 * model receives each candidate spliced into the current line ("Das ist das Werk des " + "Teufel")
 * and completes from there: the continuation's leading letter run is the CORRECTION head
 * ("s" -> "Teufels"), an EMPTY head (the continuation starts with a space/punctuation) means the
 * candidate is already in the correct form - the no-op, the chip stays unchanged.
 *
 * Everything here is measured, not assumed (the M1 desktop verification, History §679:
 * llama-server /completion, greedy, the phone's exact Q4_K_M file, 56 frames over four passes):
 * - the no-op class read 24/24 CLEAN (zero false fires in 56 frames - a correct chip is never
 *   touched; the mechanic's safety property),
 * - the real -s/-es corrections all arrived with a 1-2 letter head,
 * - the model's compound-completion misfires ("Tag" -> "Tagesschirms", "Vater" -> "Vaterlands")
 *   all carried heads >= 4 letters - so the HEAD CAP of 3 letters kills 10/10 of them while
 *   keeping 8/8 of the real corrections (every German casus ending fits: -s, -es, -n, -en, -e,
 *   -er, -ern; the shortest compound head measured was 4).
 * The corrected word deliberately passes NO dictionary gate: the whole point is that the
 * dictionary's base form is wrong in the slot - the model's casus knowledge is the value, the
 * amber diff (M4) makes the correction visible, and the tap-commit is deliberate (the M1 open
 * call resolved for the round: a completionKnown gate would starve the mechanic, since the
 * declined forms - Teufels/Todes class - are largely not dict entries).
 */
object Tier3Inflection {
    
    /**
     * The correction head's maximum length in letters (the M1-decided parameter, see the class
     * KDoc): all German casus endings fit, every measured compound-completion head starts at 4.
     */
    const val HEAD_CAP = 3
    
    /**
     * The loop's candidate cap (the plan's open-call-2 resolution for the round): the inflection
     * walks the delivered candidates in RANKING order and stops after this many - 4 candidates at
     * ~2-3 decodes each land inside the plan's ~12-decode word-end budget while keeping the
     * latency band of the round-7 candidate-count call (~200-300 ms per candidate on the phone,
     * the first correction ~300 ms after the word end). The base chips stand regardless - the
     * corrections are the pauser's reward, and a fast typist sees only the instant tier-1 bar.
     */
    const val CANDIDATE_CAP = 4
    
    /**
     * A fired correction: the delivered chip [original] and its casus-corrected form [corrected]
     * (the parser's own assembly: candidate + head, so [corrected] always starts with [original]
     * and the M4 amber diff is the common-prefix remainder).
     */
    data class Outcome(val original: String, val corrected: String)
    
    /**
     * Validates the model's completion for one candidate.
     *
     * @param candidate the delivered chip word (the frame's spliced input)
     * @param completion the completion word the provider's parser assembled (candidate + head), or
     *        null/empty when the continuation began with a space or punctuation - the no-op head
     * @return the correction outcome, or null when nothing fires: the no-op head (the chip is
     *         already in the correct form), a completion that is not the candidate + head (the
     *         parser contract guard), or a head beyond [HEAD_CAP] (the compound-completion class,
     *         measured 10/10 misfires)
     */
    fun correct(candidate: String, completion: String?): Outcome? {
        if (completion.isNullOrEmpty() || !completion.startsWith(candidate)) {
            return null
        }
        val headLength = completion.length - candidate.length
        if (headLength !in 1..HEAD_CAP) {
            return null
        }
        return Outcome(candidate, completion)
    }
    
    /**
     * Builds the inflection frame for one candidate (the M1 frame shape): the current line -
     * sentence-aligned and document-guard-collapsed exactly like the cache prime's word-end
     * window - with the candidate spliced in at the caret, NO trailing space (the Ġ rule: the
     * llama tokenizer's word-boundary distribution lives on the space-prefixed pieces, a fed
     * trailing space collapses the continuation into web text - the Qwen3 device finding 2).
     *
     * @param window the word-end lookback (the text before the caret, ending in the committed
     *        delimiter space)
     * @param candidate the delivered chip word to splice in
     * @param maxContextChars the trailing-context window (must be positive)
     * @return the frame to feed the model, or the empty string when the collapsed window is empty
     *         (the fresh-line moment after a line-break commit on a multi-line note - no context
     *         exists, no inflection fires, the warm cache is untouched)
     */
    fun frame(
        window: String,
        candidate: String,
        maxContextChars: Int = Tier3NextWordPrompt.DEFAULT_MAX_CONTEXT_CHARS
    ): String {
        require(maxContextChars > 0) { "maxContextChars must be positive: $maxContextChars" }
        val line = Tier3NextWordPrompt.build(Tier3NextWordRequest(window, null), maxContextChars).trimEnd()
        if (line.isEmpty()) {
            return ""
        }
        return "$line $candidate"
    }
}
