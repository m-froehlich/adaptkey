// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

/**
 * D-687 (Foreign Near-Miss Words): decides what happens to a word that only another language knows, but that is one slip away
 * from a common word of the active language, such as "bite" for "bitte" or "day" for "das". Every other foreign word stays as
 * typed. The decision concerns corrections only: a foreign word is still not learned.
 */
object ForeignNearMiss {
    
    /** The slip between the typed word and the intended one. */
    enum class Kind {
        /** One consonant was typed once instead of twice. */
        DOUBLE_CONSONANT,
        /** One letter is that of a neighbouring key. */
        ADJACENT_KEY
    }
    
    enum class Verdict {
        /** The word stays, as every other foreign word does. */
        PROTECT,
        /** The word stays, but the mini-LLM may correct it if the target fits the sentence clearly better. */
        OFFER,
        CORRECT
    }
    
    enum class Reason {
        FOREIGN_CONTEXT, TAP, RATIO, NO_EVIDENCE, LOW_CONFIDENCE
    }
    
    /**
     * A common word of the active language one slip away from the typed one.
     *
     * @property word the word in its dictionary spelling
     * @property frequency its frequency
     * @property kind the slip
     * @property isTrusted whether it clears the threshold every silent correction has to clear
     */
    data class Target(val word: String, val frequency: Long, val kind: Kind, val isTrusted: Boolean)
    
    /**
     * @property target the word that was probably meant
     * @property verdict what to do
     * @property reason why, for the log
     */
    data class Result(val target: Target, val verdict: Verdict, val reason: Reason)
    
    /** How frequent a word has to be to count as a target. */
    const val MIN_TARGET_FREQUENCY = 300L
    
    /** How many times more frequent than the foreign word the word with the double consonant has to be. */
    private const val MIN_DOUBLING_RATIO = 2
    
    /** The same for a neighbouring key without evidence from the tap. "due" and "die" are at 75.6. */
    private const val MIN_ADJACENT_RATIO = 75
    
    /**
     * From which gap on (see [RawCoordinateCorrection.Respelling.gap]) a tap counts as evidence for the other key. With the default
     * spread this is a tap within about an eighth of the key width of the border.
     */
    private const val MIN_TAP_GAP = -1.5
    
    /**
     * @param foreignFrequency the frequency of the typed word in the other language
     * @param targets the common words one slip away
     * @param tapGapOf the tap's gap in favour of a target, or null if the tap does not point to it
     * @param isForeignContext whether the sentence so far is clearly in another language
     *
     * @return the decision, or null if there is no target, so that the word is not a near miss at all
     */
    fun judge(foreignFrequency: Long, targets: List<Target>, tapGapOf: (Target) -> Double?, isForeignContext: () -> Boolean): Result? {
        val ranked = targets.sortedByDescending { it.frequency }
        val doubled = ranked.firstOrNull { it.kind == Kind.DOUBLE_CONSONANT }
        val adjacent = ranked.filter { it.kind == Kind.ADJACENT_KEY }
        val tapped = adjacent.filter { (tapGapOf(it) ?: Double.NEGATIVE_INFINITY) >= MIN_TAP_GAP }.maxByOrNull { tapGapOf(it)!! }
        // A key pressed once instead of twice is more likely than a wrong key hit in its middle, however frequent that word is.
        val target = tapped ?: doubled ?: adjacent.firstOrNull() ?: return null
        val minRatio = if (target.kind == Kind.DOUBLE_CONSONANT) MIN_DOUBLING_RATIO else MIN_ADJACENT_RATIO
        return when {
            isForeignContext() -> Result(target, Verdict.PROTECT, Reason.FOREIGN_CONTEXT)
            tapped == null && target.frequency < minRatio * foreignFrequency -> Result(target, Verdict.OFFER, Reason.NO_EVIDENCE)
            !target.isTrusted -> Result(target, Verdict.OFFER, Reason.LOW_CONFIDENCE)
            else -> Result(target, Verdict.CORRECT, if (tapped != null) Reason.TAP else Reason.RATIO)
        }
    }
}
