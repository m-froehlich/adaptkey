// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.onboarding

import android.content.Context
import androidx.core.content.edit
import androidx.preference.PreferenceManager

/** Persists the [OnboardingWizardState] in the default shared preferences. */
object OnboardingStore {
    
    /**
     * The wizard is over. The introduction above the keyboard, which the wizard replaced (D-672), used the same
     * flag, so whoever had finished that one is not offered the wizard.
     */
    const val KEY_COMPLETED = "onboarding_completed"
    
    /** Name of the [WizardStep] shown last; absent if the wizard was never started or is over. */
    const val KEY_STEP = "onboarding_step"
    
    /**
     * @param context any valid context
     *
     * @return the stored state
     */
    fun load(context: Context): OnboardingWizardState {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val step = prefs.getString(KEY_STEP, null)
        return OnboardingWizardState(prefs.getBoolean(KEY_COMPLETED, false), WizardStep.entries.firstOrNull { it.name == step })
    }
    
    /**
     * @param context any valid context
     * @param state the state to store
     */
    fun save(context: Context, state: OnboardingWizardState) {
        PreferenceManager.getDefaultSharedPreferences(context).edit {
            putBoolean(KEY_COMPLETED, state.isFinished)
            putString(KEY_STEP, state.reached?.name)
        }
    }
    
    /**
     * Ends the setup wizard for good. The user has just decided about the mini-LLM, so it is not promoted any more (D-725).
     *
     * @param context any valid context
     */
    fun finish(context: Context) {
        save(context, load(context).finished())
        LlmPromotion.end(context)
    }
}
