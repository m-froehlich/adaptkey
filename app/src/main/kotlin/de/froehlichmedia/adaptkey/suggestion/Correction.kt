// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

/**
 * D-207: [SuggestionProvider.bestCorrectionFor]'s result - the best autocorrect candidate for a token,
 * plus whether it also qualifies as a high-confidence (D-67) correction, from a single search.
 *
 * @property word the proposed correction
 * @property highConfidence true when [word] would also qualify as [SuggestionProvider.highConfidenceCorrection]'s
 *           tighter cost budget
 * @property alternatives D-698: other words exactly as close to the typed one and as trustworthy, the best first. [word] won only
 *           by its frequency, so the mini-LLM may prefer one of them.
 * @property nearMiss D-687: set if the typed word is known in another language
 */
data class Correction(
    val word: String,
    val highConfidence: Boolean,
    val alternatives: List<String> = emptyList(),
    val nearMiss: ForeignNearMiss.Result? = null
) {
    
    /** D-687: whether [word] is no correction yet, but only a proposal to the mini-LLM. */
    val isOffer: Boolean
        get() = nearMiss?.verdict == ForeignNearMiss.Verdict.OFFER
}
