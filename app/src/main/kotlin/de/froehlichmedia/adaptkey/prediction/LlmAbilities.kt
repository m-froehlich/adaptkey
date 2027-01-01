// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import android.content.Context
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.language.LanguageRulesRegistry
import de.froehlichmedia.adaptkey.proofread.ProofreadLanguages

/**
 * D-725: what the mini-LLM can do for one language.
 *
 * @property canProofread whether it proofreads texts (D-673)
 * @property fitsWordForms whether it picks the word form that fits the sentence (D-694)
 * @property brakesAutocorrect whether it holds back autocorrections that do not fit the sentence (D-697)
 */
data class LlmAbilities(val canProofread: Boolean, val fitsWordForms: Boolean, val brakesAutocorrect: Boolean) {
    
    /** Whether the language gains anything from the mini-LLM. */
    val hasAny: Boolean
        get() = canProofread || fitsWordForms || brakesAutocorrect
    
    companion object {
        
        /**
         * @param context any valid context
         * @param language a typing language
         *
         * @return what the mini-LLM can do for [language], whether or not there is a model
         */
        fun of(context: Context, language: Language): LlmAbilities {
            val rules = LanguageRulesRegistry.rulesFor(language)
            return LlmAbilities(ProofreadLanguages.isSupported(context, language), rules.caseProbe() != null, rules.llmBrakeLead() != null)
        }
    }
}
