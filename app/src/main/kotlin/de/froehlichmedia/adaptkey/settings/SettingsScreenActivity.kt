// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.Context
import android.content.Intent
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.dictionary.LanguagePackCatalog
import de.froehlichmedia.adaptkey.language.SuggestedLanguages
import de.froehlichmedia.adaptkey.onboarding.OnboardingStore
import de.froehlichmedia.adaptkey.onboarding.WizardStep

/**
 * D-484: common base of every settings screen (the settings root and its nine sub-screens). The app theme
 * is `NoActionBar`, so none of these screens had any visible title or way back other than the system back
 * gesture - users found that odd. This class wraps whatever layout the subclass passes to [setContentView]
 * in a vertical container with a [MaterialToolbar] on top, registered as the support action bar so the
 * activity's own `title` is shown automatically and the up arrow (with AppCompat's own, already localised
 * "Navigate up" description) comes for free.
 * 
 * The toolbar also owns the top system-bar/cutout inset, which is why the sub-screens' own edge-to-edge
 * listeners (D-188/D-151/D-80) no longer pad their content for the status bar - otherwise the gap would
 * appear twice. Their bottom (navigation bar/gesture) handling is unchanged. The insets are passed on
 * unmodified, so those listeners keep receiving the full values.
 * 
 * D-672: opened as a step of the setup wizard ([wizardIntent]), the screen carries a banner below the toolbar
 * that leads to the next step or ends the wizard.
 * 
 * The settings root shows the title only ([showUpButton] = false): back there leaves the app.
 */
abstract class SettingsScreenActivity : AppCompatActivity() {
    
    /** Whether the toolbar shows an up arrow; only the settings root turns it off. */
    protected open val showUpButton: Boolean
        get() = true
    
    /** The wizard step this screen was opened for, or null outside the setup wizard. */
    protected val wizardStep: WizardStep? by lazy {
        val name = intent.getStringExtra(EXTRA_WIZARD_STEP)
        WizardStep.entries.firstOrNull { it.name == name }
    }
    
    private var wizardNext: Button? = null
    
    /** The bar at the top, available once the layout is set. */
    protected lateinit var toolbar: MaterialToolbar
        private set
    
    /** Called when the user moves on from this screen's wizard step, before the next one opens. */
    protected open fun onWizardNext() = Unit
    
    /** Blocks moving on while the screen is importing something it may still have to ask about. */
    protected fun setWizardNextEnabled(isEnabled: Boolean) {
        wizardNext?.isEnabled = isEnabled
    }
    
    private fun finishWizard() {
        OnboardingStore.save(this, OnboardingStore.load(this).finished())
        finish()
    }
    
    private fun goToNextStep(step: WizardStep) {
        onWizardNext()
        val next = step.next
        if (next == null) {
            finishWizard()
        } else {
            startActivity(wizardIntent(this, next))
            finish()
        }
    }
    
    private fun createWizardBanner(step: WizardStep): View {
        val padding = (16 * resources.displayMetrics.density).toInt()
        val banner = LinearLayout(this)
        banner.gravity = Gravity.CENTER_VERTICAL
        banner.setPaddingRelative(padding, 0, 0, 0)
        val label = TextView(this)
        label.id = R.id.wizard_step
        label.text = getString(R.string.onboarding_step_indicator, step.position, WizardStep.entries.size)
        banner.addView(label, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val next = MaterialButton(this, null, androidx.appcompat.R.attr.borderlessButtonStyle)
        next.id = R.id.wizard_next
        next.setText(if (step.next == null) R.string.onboarding_finish else R.string.onboarding_next)
        next.setOnClickListener { goToNextStep(step) }
        banner.addView(next)
        val close = MaterialButton(this, null, androidx.appcompat.R.attr.borderlessButtonStyle)
        close.id = R.id.wizard_close
        close.text = "✕"
        close.contentDescription = getString(R.string.wizard_close)
        close.setOnClickListener { finishWizard() }
        banner.addView(close)
        wizardNext = next
        return banner
    }
    
    override fun setContentView(layoutResID: Int) {
        val content = layoutInflater.inflate(layoutResID, null)
        toolbar = MaterialToolbar(this)
        val barHeight = actionBarHeightPx()
        
        val screen = LinearLayout(this)
        screen.orientation = LinearLayout.VERTICAL
        screen.addView(toolbar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, barHeight))
        wizardStep?.let { step ->
            screen.addView(createWizardBanner(step))
            OnboardingStore.save(this, OnboardingStore.load(this).shown(step))
        }
        screen.addView(content, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        
        // The toolbar grows by the status bar/cutout height and pads its own top by the same amount, so its
        // background also fills the area behind the status bar.
        ViewCompat.setOnApplyWindowInsetsListener(toolbar) { v: View, insets: WindowInsetsCompat ->
            val statusBars = insets.getInsets(WindowInsetsCompat.Type.statusBars())
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val top = maxOf(statusBars.top, cutout.top)
            v.setPadding(v.paddingLeft, top, v.paddingRight, 0)
            v.layoutParams = v.layoutParams.apply { height = barHeight + top }
            insets
        }
        
        super.setContentView(screen)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(showUpButton)
    }
    
    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
    
    private fun actionBarHeightPx(): Int {
        val value = TypedValue()
        return if (theme.resolveAttribute(android.R.attr.actionBarSize, value, true)) {
            TypedValue.complexToDimensionPixelSize(value.data, resources.displayMetrics)
        } else {
            (56 * resources.displayMetrics.density).toInt()
        }
    }
    
    companion object {
        
        private const val EXTRA_WIZARD_STEP = "de.froehlichmedia.adaptkey.settings.EXTRA_WIZARD_STEP"
        
        /**
         * D-672: opens [step] as part of the setup wizard. The language step points to the language that suits the
         * phone's own settings, if there is a pack for it.
         *
         * @param context any valid context
         * @param step the step to open
         *
         * @return the intent for the step's settings screen
         */
        fun wizardIntent(context: Context, step: WizardStep): Intent {
            val screen = when (step) {
                WizardStep.LANGUAGE -> LanguagePacksActivity::class.java
                WizardStep.TYPING -> CalibrationActivity::class.java
                WizardStep.MODEL -> Tier3ModelActivity::class.java
            }
            val intent = Intent(context, screen).putExtra(EXTRA_WIZARD_STEP, step.name)
            if (step == WizardStep.LANGUAGE) {
                val locales = context.resources.configuration.locales
                val suggested = SuggestedLanguages.from((0 until locales.size()).map { locales[it] }, LanguagePackCatalog.ENTRIES.map { it.language })
                intent.putExtra(LanguagePacksActivity.EXTRA_HIGHLIGHT_LANGUAGE_CODE, suggested.firstOrNull()?.code)
            }
            return intent
        }
    }
}
