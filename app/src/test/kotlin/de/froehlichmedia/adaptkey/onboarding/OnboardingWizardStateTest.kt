// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.onboarding

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** D-672: the setup wizard's order of steps and what pausing, continuing and finishing leave behind. */
class OnboardingWizardStateTest {
    
    @Test
    fun `the steps are language, typing and model`() {
        assertEquals(listOf(WizardStep.LANGUAGE, WizardStep.TYPING, WizardStep.MODEL), WizardStep.entries.toList())
        assertEquals(listOf(1, 2, 3), WizardStep.entries.map { it.position })
        assertEquals(WizardStep.TYPING, WizardStep.LANGUAGE.next)
        assertEquals(WizardStep.MODEL, WizardStep.TYPING.next)
        assertNull(WizardStep.MODEL.next)
    }
    
    @Test
    fun `a fresh wizard starts with the first step`() {
        val state = OnboardingWizardState()
        assertFalse(state.isFinished)
        assertNull(state.reached)
        assertEquals(WizardStep.LANGUAGE, state.openStep)
    }
    
    @Test
    fun `a paused wizard continues with the step shown last`() {
        assertEquals(WizardStep.TYPING, OnboardingWizardState().shown(WizardStep.LANGUAGE).shown(WizardStep.TYPING).openStep)
    }
    
    @Test
    fun `a finished wizard stays finished when it is opened again`() {
        val finished = OnboardingWizardState().shown(WizardStep.MODEL).finished()
        assertTrue(finished.isFinished)
        assertEquals(finished, finished.shown(WizardStep.TYPING))
        assertEquals(finished, finished.shown(WizardStep.TYPING).finished())
    }
}
