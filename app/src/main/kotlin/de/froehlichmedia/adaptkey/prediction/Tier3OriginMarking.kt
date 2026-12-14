// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import de.froehlichmedia.adaptkey.suggestion.Suggestion
import de.froehlichmedia.adaptkey.suggestion.SuggestionController

/**
 * D-648: the narrow origin side channel between the tier-3 merge and the suggestion bar.
 *
 * The D-624 design decision "Suggestion stays origin-free" is untouched - [Suggestion] carries no
 * origin anywhere. This policy instead derives, from the two lists the merge already had in hand, the
 * set of surfaces that reached the bar ONLY through the mini-LLM (the "LLM-only" class per the user's
 * 2026-12-11 call: a chip is amber when, without the LLM, it would not be in the bar at all - a word
 * the tier-1 window offered anyway stays uncoloured even when the model agreed with it, because the
 * user reads amber as "this did not come from my dictionaries or learnt words"). The service stores
 * that set per tier-3 outcome and the render seam ([de.froehlichmedia.adaptkey.AdaptKeyService.
 * showSuggestions]) marks the matching [SuggestionController.DisplayItem]s through [marked]; the bar
 * tints those amber. Kept pure and Android-free so the marking is JVM-testable independently of the
 * service glue.
 */
object Tier3OriginMarking {
    
    /**
     * Derives the LLM-only surfaces of one tier-3 outcome: every tier-3 surface whose folded window
     * twin does not exist among [tier1]'s words. Compared case-insensitively - a model casing variant
     * of a window word ("Grüße" beside "grüße") is agreement, not an LLM-only chip: the dictionary
     * offered that word, which is exactly what amber's absence should tell the user. Pure display-side
     * bookkeeping; nothing here feeds ranking, learning or commits.
     *
     * @param tier1 the tier-1 candidates the merge merged (empty when none were offered)
     * @param tier3 the raw tier-3 result's suggestions
     * @return the lowercase surfaces that are tier-3's alone; empty when tier 3 contributed nothing
     */
    fun llmOnlyWords(tier1: List<Suggestion>, tier3: List<Tier3Suggestion>): Set<String> {
        if (tier3.isEmpty()) {
            return emptySet()
        }
        val tier1Words = tier1.mapTo(HashSet()) { it.word.lowercase() }
        return tier3.mapTo(HashSet()) { it.word.lowercase() } - tier1Words
    }
    
    /**
     * Marks the renderable items whose word carries an LLM-only surface. Only [SuggestionController.
     * Kind.NORMAL] entries are ever marked - every takeover/special chip kind (clipboard, credential,
     * learned confirmations, the feature tip, ...) is service-built content with no tier-3 origin, and
     * a matching word text alone must never tint one amber. Unmarked items are returned as the same
     * instances, so an all-white bar's render stays object-identical.
     *
     * D-654 M4: [corrections] carries the casus inflection's corrections (the corrected surface,
     * lowercase, -> the original window surface the chip stood on). A marked entry with a correction
     * is the new "LLM-changed portion" class - the dict-sourced chip with an LLM-corrected tail: its
     * [SuggestionController.DisplayItem.llmDiffStart] carries the common-prefix length of the
     * original and the corrected surface, so the render draws exactly the difference portion amber
     * ("Teufel" -> "Teufels": the "s") instead of the whole chip. The user's compromise: they want
     * to SEE the correction, and the marking is honest about what the LLM actually changed. A
     * marked entry WITHOUT a correction (the refine path's LLM-only words, or an inflection
     * correction with no common prefix - a full replacement) stays whole-chip amber
     * ([SuggestionController.DisplayItem.llmDiffStart] = -1, the D-648 semantics unchanged).
     *
     * @param items the bar's entries (the controller's display list plus any service-pinned chips)
     * @param llmOnlySurfaces the lowercase LLM-only surfaces (see [llmOnlyWords])
     * @param corrections the inflection's corrected->original surface pairs, or empty (the refine
     *        path's own call sites never carry one)
     * @return the same list with the LLM-only entries carrying [SuggestionController.DisplayItem.fromLlm]
     *         and, where a correction applies, the diff span start
     */
    fun marked(
        items: List<SuggestionController.DisplayItem>,
        llmOnlySurfaces: Set<String>,
        corrections: Map<String, String> = emptyMap()
    ): List<SuggestionController.DisplayItem> {
        if (llmOnlySurfaces.isEmpty()) {
            return items
        }
        return items.map { item ->
            if (item.kind == SuggestionController.Kind.NORMAL && item.word.lowercase() in llmOnlySurfaces) {
                val markedItem = item.copy(fromLlm = true)
                val original = corrections[item.word.lowercase()]
                if (original != null) {
                    markedItem.copy(llmDiffStart = diffStart(original, markedItem.word))
                } else {
                    markedItem
                }
            } else {
                item
            }
        }
    }
    
    /**
     * The amber diff span's start index for one correction: the common prefix's length of
     * [original] (the delivered window surface) and [corrected] (the model-corrected form), or -1
     * when no partial span applies - no common prefix (a full replacement renders all amber, the
     * D-648 whole-chip semantics) or an identical string (no diff renders nothing, though the
     * inflection policy never produces one - a fired correction always appends a head). Pure and
     * deterministic; the render seam owns nothing but drawing the span.
     */
    fun diffStart(original: String, corrected: String): Int {
        var common = 0
        val limit = minOf(original.length, corrected.length)
        while (common < limit && original[common] == corrected[common]) {
            common++
        }
        return if (common in 1 until corrected.length) common else -1
    }
}
