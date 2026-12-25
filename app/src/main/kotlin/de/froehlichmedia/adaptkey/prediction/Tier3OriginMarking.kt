// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import de.froehlichmedia.adaptkey.suggestion.SuggestionController

/**
 * D-648 / D-694: marks the words in the suggestion bar that the mini-LLM changed, so that the bar can draw the changed letters in
 * amber. [de.froehlichmedia.adaptkey.suggestion.Suggestion] itself carries no origin (the D-624 design); the service passes the
 * changes beside it. A word the dictionary would have offered anyway is no change and stays uncoloured.
 */
object Tier3OriginMarking {
    
    /**
     * Marks the items that the mini-LLM put into another form. Only [SuggestionController.Kind.NORMAL] entries are ever marked:
     * every special chip kind is content of the service, and a matching word alone must never tint one amber.
     * [SuggestionController.DisplayItem.llmDiffStart] tells where the changed letters start ("Teufel" -> "Teufels": the "s"); -1
     * stands for the whole word.
     *
     * @param items the bar's entries
     * @param corrections every changed word (lower-cased) and the word it replaces
     *
     * @return the entries with their marks; the same instances where nothing changed
     */
    fun marked(items: List<SuggestionController.DisplayItem>, corrections: Map<String, String>): List<SuggestionController.DisplayItem> {
        return items.map { item ->
            val original = if (item.kind == SuggestionController.Kind.NORMAL) corrections[item.word.lowercase()] else null
            if (original == null) item else item.copy(fromLlm = true, llmDiffStart = diffStart(original, item.word))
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
