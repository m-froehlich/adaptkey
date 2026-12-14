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
 * The corrected word passes the DICTIONARY GATE (the device round 2 call, reversing the M1
 * round's no-gate resolution): the model's casus knowledge supplies the FORM, the dictionary
 * decides what is a word - a junk head the cap cannot catch dies when the dictionary does not
 * own the result. The gate lives on the service (it wires the store); this policy stays pure.
 * The walk covers the DELIVERED candidates (the displayed bar set - the service's
 * maxSuggestions bound): the casus displacement needs the back ranks evaluated too (the user's
 * call, History §682).
 *
 * The PROMOTION FREQUENCY FLOOR (the device round 3 call - the user's "Torsos rescue anchor"):
 * a fired, dictionary-owned correction promotes its form into the leading slots only when the
 * dictionary carries the form at [PROMOTION_FREQUENCY_FLOOR] or above - below it, the LLM's
 * finding is not trusted enough to flush a rare word forward over more relevant completions
 * ("das LLM ist nachweislich nicht so klug, dass man sich auf die Findings verlassen kann").
 * The floor is calibrated on the real German dict's own data (measured 2026-12-14, see the
 * constant's KDoc).
 */
object Tier3Inflection {
    
    /**
     * The correction head's maximum length in letters (the M1-decided parameter, see the class
     * KDoc): all German casus endings fit, every measured compound-completion head starts at 4.
     */
    const val HEAD_CAP = 3
    
    /**
     * The promotion frequency floor (the device round 3 call - the user's "Torsos rescue
     * anchor"): a fired, dictionary-owned correction promotes its form into the leading slots
     * only when the frequency gate passes. Since the device round 4 call the gated frequency is
     * resolved through the LEMMA LINKS (their first production use): the LLM finds the flexion
     * form, the lemma link finds the base form, and the BASE form carries the robust frequency -
     * declined forms are systematically rarer than their base, and the surface floor blocked
     * legitimate corrections ("Kabels" 22 whose lemma "Kabel" sits at 270). The calibration on
     * the real German dict's own data (measured 2026-12-14, the lemma path): the failure class
     * the floor must block sits below it - Torsos->Torso 33, Kuckuck 19 - while the legitimate
     * casus corrections sit above it - Kabels->Kabel 270, Teufels->Teufel 344, Professors->
     * Professor 873, Mondes->Mond 961, Kindes->Kind 1540, Tages->Tag 4879, Wortes->Wort 4084,
     * Landes->Land 9335. Below the floor, the LLM's finding is not trusted enough to flush a
     * rare word forward over more relevant completions; the service's
     * floor=[original->corrected lemma=X freq=N] diagnostic shows what was blocked on which path
     * (the lemma path vs the no-lemma conservative path), and the device round tunes the value
     * against the logged frequencies.
     */
    const val PROMOTION_FREQUENCY_FLOOR = 50L
    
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
