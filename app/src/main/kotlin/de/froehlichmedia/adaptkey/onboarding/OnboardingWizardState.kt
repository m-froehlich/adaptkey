// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.onboarding

/** D-672: the steps of the setup wizard in their order; each one is a real settings screen. */
enum class WizardStep {
    LANGUAGE,
    TYPING,
    MODEL;
    
    /** The 1-based position, for the "2 / 3" display. */
    val position: Int
        get() = ordinal + 1
    
    /** The following step, or null for the last one. */
    val next: WizardStep?
        get() = entries.getOrNull(ordinal + 1)
}

/**
 * D-672: how far the user got in the setup wizard. The wizard only guides, so nothing depends on the choices
 * made in a step. Once finished it stays finished, also when it is opened again from the Info screen.
 *
 * @property isFinished whether the last step was completed or the wizard was closed for good
 * @property reached the step shown last, or null if the wizard was never started
 */
data class OnboardingWizardState(val isFinished: Boolean = false, val reached: WizardStep? = null) {
    
    /** The step to start or continue with. */
    val openStep: WizardStep
        get() = reached ?: WizardStep.entries.first()
    
    /**
     * @param step the step now shown
     *
     * @return the state to continue from there; unchanged if the wizard is finished
     */
    fun shown(step: WizardStep): OnboardingWizardState = if (isFinished) this else copy(reached = step)
    
    /** @return the state of a wizard that is over and no longer offered */
    fun finished(): OnboardingWizardState = OnboardingWizardState(isFinished = true)
}
