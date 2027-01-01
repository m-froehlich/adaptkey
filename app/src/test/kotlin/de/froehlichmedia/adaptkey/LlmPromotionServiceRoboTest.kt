// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import android.inputmethodservice.InputMethodService
import android.os.Looper
import android.view.View
import android.view.inputmethod.BaseInputConnection
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.emoji.EmojiDatasetLoader
import de.froehlichmedia.adaptkey.language.ActiveLanguageStore
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.language.LanguageProfileLoader
import de.froehlichmedia.adaptkey.onboarding.FeatureTipId
import de.froehlichmedia.adaptkey.onboarding.FeatureTipStore
import de.froehlichmedia.adaptkey.onboarding.FeatureTips
import de.froehlichmedia.adaptkey.onboarding.GestureTipQueue
import de.froehlichmedia.adaptkey.onboarding.LlmPromotion
import de.froehlichmedia.adaptkey.onboarding.OnboardingStore
import de.froehlichmedia.adaptkey.onboarding.OnboardingWizardState
import de.froehlichmedia.adaptkey.prediction.Tier3ModelFiles
import de.froehlichmedia.adaptkey.prediction.onnx.Tier3ModelStorage
import de.froehlichmedia.adaptkey.settings.SettingsActivity
import de.froehlichmedia.adaptkey.suggestion.SuggestionController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/** D-725: the tip about the mini-LLM in the real service. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LlmPromotionServiceRoboTest {
    
    private lateinit var service: AdaptKeyService
    
    @Before
    fun setUp() {
        // Deliberately without create(), see GlideReleaseRoboTest.
        service = Robolectric.buildService(AdaptKeyService::class.java).get()
        ActiveLanguageStore.save(service, Language.GERMAN, explicit = false)
        OnboardingStore.save(service, OnboardingWizardState(isFinished = true))
        inject(AdaptKeyService::class.java, "languageProfiles", LanguageProfileLoader.loadProfiles(service))
        inject(AdaptKeyService::class.java, "emojiDataset", EmojiDatasetLoader.load(service))
        call("installStores", mapOf(Language.ENGLISH to InMemoryDictionaryStore(), Language.GERMAN to InMemoryDictionaryStore()))
        inject(AdaptKeyService::class.java, "activeLanguage", Language.GERMAN)
        service.onCreateInputView()
        inject(InputMethodService::class.java, "mStartedInputConnection", BaseInputConnection(View(RuntimeEnvironment.getApplication()), true))
        (field("gestureTipQueue") as GestureTipQueue).onSessionStarted(emptySet())
    }
    
    private fun field(name: String): Any? = AdaptKeyService::class.java.getDeclaredField(name).apply { isAccessible = true }.get(service)
    
    private fun inject(owner: Class<*>, name: String, value: Any) {
        owner.getDeclaredField(name).apply { isAccessible = true }.set(service, value)
    }
    
    private fun call(name: String, vararg args: Any?): Any? {
        return AdaptKeyService::class.java.declaredMethods.single { it.name == name && it.parameterCount == args.size }
            .apply { isAccessible = true }
            .invoke(service, *args)
    }
    
    private fun commitWords() = repeat(GestureTipQueue.SESSION_GRACE_COMMITS) {
        call("noteWordCommitted")
    }
    
    private fun activeTip() = (field("featureTips") as FeatureTips).active
    
    @Test
    fun `the tip comes before the gestures, and its tap opens the card`() {
        commitWords()
        assertEquals(FeatureTipId.LLM_PROMOTION, activeTip()?.id)
        assertEquals(service.getString(R.string.d725_tip_proofread), activeTip()?.chipText)
        assertTrue(FeatureTipStore.isShown(service, FeatureTipId.LLM_PROMOTION))
        
        call("onSuggestionClicked", call("featureTipChip", activeTip()) as SuggestionController.DisplayItem)
        shadowOf(Looper.getMainLooper()).idle()
        assertNull(activeTip())
        val intent = shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity
        assertEquals(SettingsActivity::class.java.name, intent.component?.className)
        assertTrue(intent.getBooleanExtra(SettingsActivity.EXTRA_SHOW_TRY_IT_OUT, false))
        // The card stays until the user closes it.
        assertNotNull(LlmPromotion.offer(service))
    }
    
    @Test
    fun `a gesture tip is still only dismissed`() {
        LlmPromotion.end(service)
        commitWords()
        assertEquals(FeatureTipId.GESTURE_PAGE_SWIPE, activeTip()?.id)
        
        call("onSuggestionClicked", call("featureTipChip", activeTip()) as SuggestionController.DisplayItem)
        assertNull(activeTip())
        assertNull(shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity)
    }
    
    @Test
    fun `a model found by the keyboard ends the promotion, also when it is removed again`() {
        val model = File(Tier3ModelStorage.modelDir(service).apply { mkdirs() }, Tier3ModelFiles.MODEL_FILE)
        model.writeText("placeholder")
        call("reconcileLlmModel")
        model.delete()
        call("reconcileLlmModel")
        assertNull(LlmPromotion.offer(service))
    }
}
