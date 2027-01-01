// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.app.Activity
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.provider.Settings
import android.view.View
import android.view.inputmethod.InputMethodInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.TextView
import androidx.preference.Preference
import androidx.preference.PreferenceManager
import de.froehlichmedia.adaptkey.AdaptKeyService
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.onboarding.OnboardingStore
import de.froehlichmedia.adaptkey.onboarding.OnboardingWizardState
import de.froehlichmedia.adaptkey.onboarding.WizardStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** D-672: the setup wizard from the card on the try-it-out tab through its three screens. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SetupWizardRoboTest {
    
    private val application: Application = RuntimeEnvironment.getApplication()
    
    private fun selectAdaptKey() {
        val ime = ComponentName(application.packageName, AdaptKeyService::class.java.name)
        shadowOf(application.getSystemService(InputMethodManager::class.java))
            .setEnabledInputMethodInfoList(listOf(InputMethodInfo(ime.packageName, ime.className, "AdaptKey", null)))
        Settings.Secure.putString(application.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD, ime.flattenToShortString())
    }
    
    private fun openApp(): SettingsActivity = Robolectric.buildActivity(SettingsActivity::class.java).setup().windowFocusChanged(true).get()
    
    private fun action(activity: Activity): Button = activity.findViewById(R.id.try_it_out_action)
    
    private fun close(activity: Activity): View = activity.findViewById(R.id.try_it_out_close)
    
    private fun status(activity: Activity): String = activity.findViewById<TextView>(R.id.try_it_out_status).text.toString()
    
    private fun stepText(position: Int): String = application.getString(R.string.onboarding_step_indicator, position, 3)
    
    private fun startedScreen(activity: Activity): Pair<String?, Intent> {
        val intent = shadowOf(activity).nextStartedActivity
        return intent.component?.className to intent
    }
    
    @Test
    fun `the card waits until AdaptKey is selected`() {
        val activity = openApp()
        assertEquals(application.getString(R.string.keyboard_setup_enable_title), action(activity).text.toString())
        assertEquals(View.GONE, close(activity).visibility)
    }
    
    @Test
    fun `the card leads through language, typing and model and is gone afterwards`() {
        selectAdaptKey()
        val app = openApp()
        assertTrue(status(app).contains(application.getString(R.string.wizard_welcome)))
        action(app).performClick()
        
        val (languageScreen, languageIntent) = startedScreen(app)
        assertEquals(LanguagePacksActivity::class.java.name, languageScreen)
        val language = Robolectric.buildActivity(LanguagePacksActivity::class.java, languageIntent).setup().get()
        assertEquals(stepText(1), language.findViewById<TextView>(R.id.wizard_step).text.toString())
        language.findViewById<View>(R.id.wizard_next).performClick()
        assertTrue(language.isFinishing)
        
        val (typingScreen, typingIntent) = startedScreen(language)
        assertEquals(CalibrationActivity::class.java.name, typingScreen)
        val typing = Robolectric.buildActivity(CalibrationActivity::class.java, typingIntent).setup().get()
        typing.findViewById<View>(R.id.wizard_next).performClick()
        
        val (modelScreen, modelIntent) = startedScreen(typing)
        assertEquals(Tier3ModelActivity::class.java.name, modelScreen)
        val model = Robolectric.buildActivity(Tier3ModelActivity::class.java, modelIntent).setup().get()
        val done = model.findViewById<Button>(R.id.wizard_next)
        assertEquals(application.getString(R.string.onboarding_finish), done.text.toString())
        done.performClick()
        assertTrue(model.isFinishing)
        assertNull(shadowOf(model).nextStartedActivity)
        
        assertTrue(OnboardingStore.load(application).isFinished)
        app.onWindowFocusChanged(true)
        assertEquals(View.GONE, action(app).visibility)
        assertEquals(View.GONE, close(app).visibility)
    }
    
    @Test
    fun `a paused wizard continues with the open step`() {
        selectAdaptKey()
        Robolectric.buildActivity(CalibrationActivity::class.java, SettingsScreenActivity.wizardIntent(application, WizardStep.TYPING)).setup().get().finish()
        
        val app = openApp()
        assertTrue(status(app).contains(stepText(2)))
        action(app).performClick()
        assertEquals(CalibrationActivity::class.java.name, startedScreen(app).first)
    }
    
    @Test
    fun `the cross on the card and the one in a step end the wizard for good`() {
        selectAdaptKey()
        val app = openApp()
        close(app).performClick()
        assertTrue(OnboardingStore.load(application).isFinished)
        assertEquals(View.GONE, action(app).visibility)
        
        OnboardingStore.save(application, OnboardingWizardState())
        val step = Robolectric.buildActivity(Tier3ModelActivity::class.java, SettingsScreenActivity.wizardIntent(application, WizardStep.MODEL)).setup().get()
        step.findViewById<View>(R.id.wizard_close).performClick()
        assertTrue(step.isFinishing)
        assertTrue(OnboardingStore.load(application).isFinished)
    }
    
    @Test
    fun `whoever finished the former introduction is not offered the wizard`() {
        selectAdaptKey()
        PreferenceManager.getDefaultSharedPreferences(application).edit().putBoolean("onboarding_completed", true).commit()
        // The card tells about the mini-LLM instead (D-725).
        assertEquals(application.getString(R.string.c06_model_pref_setup_now), action(openApp()).text.toString())
    }
    
    @Test
    fun `the first settings row opens the wizard again without bringing back the card`() {
        OnboardingStore.save(application, OnboardingWizardState(isFinished = true))
        val app = Robolectric.buildActivity(SettingsActivity::class.java, Intent(application, SettingsActivity::class.java).putExtra(SettingsActivity.EXTRA_SHOW_SETUP, true)).setup().get()
        app.supportFragmentManager.executePendingTransactions()
        val fragment = app.supportFragmentManager.findFragmentById(R.id.settings_container) as SettingsActivity.SettingsFragment
        fragment.findPreference<Preference>(SettingsScreens.WIZARD_KEY)!!.performClick()
        
        val (screen, intent) = startedScreen(app)
        assertEquals(LanguagePacksActivity::class.java.name, screen)
        Robolectric.buildActivity(LanguagePacksActivity::class.java, intent).setup()
        assertEquals(OnboardingWizardState(isFinished = true), OnboardingStore.load(application))
    }
    
    @Test
    @Config(qualifiers = "de")
    fun `the language step points to the phone's own language`() {
        val intent = SettingsScreenActivity.wizardIntent(application, WizardStep.LANGUAGE)
        assertEquals("de", intent.getStringExtra(LanguagePacksActivity.EXTRA_HIGHLIGHT_LANGUAGE_CODE))
    }
    
    @Test
    fun `only the end of the wizard travels with a backup, not the open step`() {
        OnboardingStore.save(application, OnboardingWizardState().shown(WizardStep.TYPING))
        val keys = SettingsStore.exportableSettings(application).keys
        assertTrue(OnboardingStore.KEY_COMPLETED in keys)
        assertFalse(OnboardingStore.KEY_STEP in keys)
    }
}
