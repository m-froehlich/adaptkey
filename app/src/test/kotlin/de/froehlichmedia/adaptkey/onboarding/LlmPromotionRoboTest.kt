// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.onboarding

import android.app.Application
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.prediction.LlmAbilities
import de.froehlichmedia.adaptkey.prediction.Tier3ModelFiles
import de.froehlichmedia.adaptkey.prediction.onnx.Tier3ModelStorage
import de.froehlichmedia.adaptkey.settings.SettingsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/** D-725: who is told about the mini-LLM, and when that ends. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LlmPromotionRoboTest {
    
    private val application: Application = RuntimeEnvironment.getApplication()
    
    /** An installation from before the promotion existed. */
    private fun setUpLongAgo() = OnboardingStore.save(application, OnboardingWizardState(isFinished = true))
    
    private fun offer(language: Language = Language.GERMAN) = LlmPromotion.offer(application, language)
    
    private fun modelFile() = File(Tier3ModelStorage.modelDir(application).apply { mkdirs() }, Tier3ModelFiles.MODEL_FILE)
    
    @Test
    fun `each condition alone prevents the promotion`() {
        val all = LlmAbilities(canProofread = true, fitsWordForms = true, brakesAutocorrect = true)
        val none = LlmAbilities(canProofread = false, fitsWordForms = false, brakesAutocorrect = false)
        assertTrue(LlmPromotion.isDue(isSetUp = true, hasEnded = false, hasModel = false, abilities = all))
        assertFalse(LlmPromotion.isDue(isSetUp = false, hasEnded = false, hasModel = false, abilities = all))
        assertFalse(LlmPromotion.isDue(isSetUp = true, hasEnded = true, hasModel = false, abilities = all))
        assertFalse(LlmPromotion.isDue(isSetUp = true, hasEnded = false, hasModel = true, abilities = all))
        assertFalse(LlmPromotion.isDue(isSetUp = true, hasEnded = false, hasModel = false, abilities = none))
    }
    
    @Test
    fun `the offer names what the mini-LLM can do for the language`() {
        setUpLongAgo()
        assertEquals(LlmAbilities(canProofread = true, fitsWordForms = true, brakesAutocorrect = true), offer(Language.GERMAN))
        assertEquals(LlmAbilities(canProofread = true, fitsWordForms = false, brakesAutocorrect = true), offer(Language.ENGLISH))
        assertEquals(LlmAbilities(canProofread = true, fitsWordForms = false, brakesAutocorrect = false), offer(Language.BOSNIAN))
        assertEquals(LlmAbilities(canProofread = false, fitsWordForms = true, brakesAutocorrect = true), offer(Language.SERBIAN))
    }
    
    @Test
    fun `a language that gains nothing gets no offer, but does not end the promotion`() {
        setUpLongAgo()
        for (language in listOf(Language.ESTONIAN, Language.SWAHILI, Language.UZBEK)) {
            assertNull(language.name, offer(language))
        }
        assertNotNull(offer(Language.GERMAN))
    }
    
    @Test
    fun `whoever finishes the wizard now has decided`() {
        assertNull(offer())
        OnboardingStore.finish(application)
        assertTrue(OnboardingStore.load(application).isFinished)
        assertNull(offer())
    }
    
    @Test
    fun `a model pauses the offer, its discovery by the keyboard ends it for good`() {
        setUpLongAgo()
        modelFile().writeText("placeholder")
        assertNull(offer())
        LlmPromotion.end(application)
        modelFile().delete()
        assertNull(offer())
    }
    
    @Test
    fun `the end does not travel with a backup and reloads no settings`() {
        LlmPromotion.end(application)
        assertFalse(LlmPromotion.KEY_ENDED in SettingsStore.exportableSettings(application).keys)
        assertFalse(SettingsStore.affectsSettings(LlmPromotion.KEY_ENDED))
    }
}
