// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction.llama

/** D-694 (LLM Integration): the answer to the question how well given word forms continue a text. */
sealed interface FormScores {
    
    /**
     * @property values one score per form in the order of the question: the log probability of the whole form including the
     *           end of the word. Only differences between forms after the same text have a meaning.
     */
    data class Scored(val values: List<Float>) : FormScores
    
    /** The time limit was reached. The chips stay as they are. */
    data object Late : FormScores
    
    /** The question was withdrawn, because a newer one makes it pointless. */
    data object Cancelled : FormScores
    
    /** No model is loaded, or the LLM pauses on this phone. */
    data object Unavailable : FormScores
    
    /** The model could not answer. */
    data object Failed : FormScores
}
