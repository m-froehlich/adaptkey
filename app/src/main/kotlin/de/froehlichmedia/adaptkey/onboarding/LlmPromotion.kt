// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.onboarding

import android.content.Context
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import de.froehlichmedia.adaptkey.language.ActiveLanguageStore
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.prediction.LlmAbilities
import de.froehlichmedia.adaptkey.prediction.onnx.Tier3ModelStorage

/**
 * D-725: tells users who finished the setup before the mini-LLM became useful what it can do, with a card in "Try it out" and
 * one tip in the suggestion bar.
 */
object LlmPromotion {
    
    /** Set once the promotion is over for good. Not part of a backup, as that does not contain the model either. */
    const val KEY_ENDED = "llm_promotion_ended"
    
    /**
     * @param isSetUp whether the setup wizard is over
     * @param hasEnded whether the promotion is over for good
     * @param hasModel whether a model is installed
     * @param abilities what the mini-LLM can do for the active language
     *
     * @return whether the mini-LLM is to be promoted now
     */
    fun isDue(isSetUp: Boolean, hasEnded: Boolean, hasModel: Boolean, abilities: LlmAbilities): Boolean =
        isSetUp && !hasEnded && !hasModel && abilities.hasAny
    
    /**
     * @param context any valid context
     * @param language the active typing language
     *
     * @return what to promote for [language], or null if nothing is to be promoted now
     */
    fun offer(context: Context, language: Language = ActiveLanguageStore.load(context)): LlmAbilities? {
        val abilities = LlmAbilities.of(context, language)
        val isSetUp = OnboardingStore.load(context).isFinished
        return abilities.takeIf { isDue(isSetUp, hasEnded(context), Tier3ModelStorage.isModelInstalled(context), it) }
    }
    
    private fun hasEnded(context: Context): Boolean = PreferenceManager.getDefaultSharedPreferences(context).getBoolean(KEY_ENDED, false)
    
    /**
     * Ends the promotion for good: the user has closed the card, has a model, or has just decided in the setup wizard.
     *
     * @param context any valid context
     */
    fun end(context: Context) {
        if (!hasEnded(context)) {
            PreferenceManager.getDefaultSharedPreferences(context).edit {
                putBoolean(KEY_ENDED, true)
            }
        }
    }
}
