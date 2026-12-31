// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.os.Parcelable
import android.provider.Settings
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.core.os.BundleCompat
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.widget.doAfterTextChanged
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.onboarding.OnboardingStore
import de.froehlichmedia.adaptkey.onboarding.OnboardingWizardState
import de.froehlichmedia.adaptkey.onboarding.WizardStep

/**
 * D-671: the settings app's "Try it out" tab - a text field that brings up the real keyboard with every
 * current setting, below a card that leads through enabling and selecting AdaptKey first and then offers the
 * setup wizard (D-672).
 *
 * The field asks for no personalized learning, so trying things out teaches the keyboard nothing. It fills the
 * tab and carries the app version as a watermark, which makes way for text that reaches it.
 *
 * D-719: a selection box turns the field into another kind of field, see [TryItOutFieldType].
 */
class TryItOutView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : FrameLayout(context, attrs) {
    
    private val status: TextView
    private val action: Button
    private val close: View
    private val typeBox: Spinner
    private val field: EditText
    private val version: TextView
    
    /** Whether the keyboard is to open as soon as that is possible, see [openKeyboardIfPossible]. */
    private var keyboardWanted = false
    
    private var fieldType = TryItOutFieldType.NORMAL
    
    init {
        inflate(context, R.layout.view_try_it_out, this)
        status = findViewById(R.id.try_it_out_status)
        action = findViewById(R.id.try_it_out_action)
        close = findViewById(R.id.try_it_out_close)
        typeBox = findViewById(R.id.try_it_out_type)
        field = findViewById(R.id.try_it_out_field)
        version = findViewById(R.id.try_it_out_version)
        // android:imeOptions has no value for this flag.
        field.imeOptions = field.imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        action.setOnClickListener {
            onActionClicked()
        }
        close.setOnClickListener {
            OnboardingStore.save(context, OnboardingStore.load(context).finished())
            refresh()
        }
        typeBox.adapter = ArrayAdapter(
            context,
            android.R.layout.simple_spinner_dropdown_item,
            TryItOutFieldType.entries.map { context.getString(it.label) }
        )
        typeBox.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val selected = TryItOutFieldType.entries[position]
                // Also reported for the initial and for a restored selection.
                if (selected != fieldType) {
                    // The text may not fit the new type, and a password must not become readable.
                    field.text.clear()
                    applyFieldType(selected)
                    openKeyboard()
                }
            }
            
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        // Posted: the text's line layout is only up to date after the pending layout pass.
        field.doAfterTextChanged {
            field.post { updateVersionVisibility() }
        }
        field.setOnScrollChangeListener { _, _, _, _, _ -> updateVersionVisibility() }
        field.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            field.post { updateVersionVisibility() }
        }
        refresh()
    }
    
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        refresh()
    }
    
    /** Declares the field as [type], which also restarts the input, so that the keyboard follows at once. */
    private fun applyFieldType(type: TryItOutFieldType) {
        fieldType = type
        field.inputType = type.inputType
        field.updateLayoutParams {
            height = if (type == TryItOutFieldType.NORMAL) ViewGroup.LayoutParams.MATCH_PARENT else ViewGroup.LayoutParams.WRAP_CONTENT
        }
    }
    
    override fun onSaveInstanceState(): Parcelable = Bundle().apply {
        putParcelable(STATE_SUPER, super.onSaveInstanceState())
        putString(STATE_FIELD_TYPE, fieldType.name)
    }
    
    /** Runs before the field restores its own text, which therefore meets the right field type. */
    override fun onRestoreInstanceState(state: Parcelable?) {
        if (state !is Bundle) {
            super.onRestoreInstanceState(state)
            return
        }
        super.onRestoreInstanceState(BundleCompat.getParcelable(state, STATE_SUPER, Parcelable::class.java))
        val type = TryItOutFieldType.entries.find { it.name == state.getString(STATE_FIELD_TYPE) } ?: return
        applyFieldType(type)
        typeBox.setSelection(type.ordinal)
    }
    
    /** Lets the card welcome the user to the setup wizard, or offer to continue a paused one. */
    private fun showWizard(wizard: OnboardingWizardState) {
        val reached = wizard.reached
        if (reached == null) {
            status.text = "${context.getString(R.string.onboarding_welcome_title)}\n${context.getString(R.string.wizard_welcome)}"
            action.setText(R.string.tab_setup)
        } else {
            val step = context.getString(R.string.onboarding_step_indicator, reached.position, WizardStep.entries.size)
            status.text = "${context.getString(R.string.wizard_continue)}\n$step"
            action.setText(R.string.onboarding_next)
        }
    }
    
    /**
     * Re-reads whether AdaptKey is enabled and selected and updates card and field. To be called whenever that
     * may have changed: on resume, and on regained window focus, as the input-method picker is a mere dialog.
     * Once AdaptKey has just become the current keyboard, it opens.
     */
    fun refresh() {
        val state = KeyboardSetup.current(context)
        val ready = state == KeyboardSetupState.DONE
        val wizard = OnboardingStore.load(context)
        val offersWizard = ready && !wizard.isFinished
        when (state) {
            KeyboardSetupState.ENABLE -> {
                status.setText(R.string.keyboard_setup_enable_summary)
                action.setText(R.string.keyboard_setup_enable_title)
            }
            KeyboardSetupState.SWITCH -> {
                status.setText(R.string.keyboard_setup_switch_summary)
                action.setText(R.string.keyboard_setup_switch_title)
            }
            KeyboardSetupState.DONE -> if (offersWizard) showWizard(wizard) else status.setText(R.string.try_it_out_status_ready)
        }
        action.isVisible = !ready || offersWizard
        close.isVisible = offersWizard
        typeBox.isEnabled = ready
        if (field.isEnabled != ready) {
            field.isEnabled = ready
            field.isFocusable = ready
            field.isFocusableInTouchMode = ready
        }
        if (!ready) {
            keyboardWanted = true
        }
        openKeyboardIfPossible()
    }
    
    /** Shows [text] as the watermark in the field's lower right corner. */
    fun setVersion(text: CharSequence) {
        version.text = text
    }
    
    /** Focuses the field and opens the keyboard, now or as soon as AdaptKey is selected and the window has focus. */
    fun openKeyboard() {
        keyboardWanted = true
        openKeyboardIfPossible()
    }
    
    private fun openKeyboardIfPossible() {
        if (!keyboardWanted || !field.isEnabled || !isShown || !hasWindowFocus()) {
            return
        }
        keyboardWanted = false
        // On a phone held sideways the keyboard leaves no room for card and tabs.
        val screen = resources.configuration
        if (screen.orientation == Configuration.ORIENTATION_LANDSCAPE && screen.screenHeightDp < MIN_LANDSCAPE_HEIGHT_DP) {
            return
        }
        field.requestFocus()
        field.post {
            if (field.isFocused) {
                inputMethodManager()?.showSoftInput(field, 0)
            }
        }
    }
    
    /** Hides the watermark while a visible line of text (or the hint's line) reaches into it. */
    private fun updateVersionVisibility() {
        val layout = field.layout ?: return
        val textTop = field.totalPaddingTop
        val firstLineBottom = if (fieldType == TryItOutFieldType.NORMAL) field.top + textTop + field.lineHeight else field.bottom
        var covered = version.top < firstLineBottom
        if (!covered && field.length() > 0) {
            val versionTop = version.top - field.top - textTop + field.scrollY
            val versionBottom = version.bottom - field.top - textTop + field.scrollY
            val versionLeft = version.left - field.left - field.totalPaddingLeft
            covered = layout.getLineBottom(layout.lineCount - 1) > versionTop &&
                (layout.getLineForVertical(versionTop)..layout.getLineForVertical(versionBottom)).any {
                    layout.getLineRight(it) > versionLeft
                }
        }
        version.isInvisible = covered
    }
    
    /** The tab is about to be hidden: closes the keyboard, which hiding the field alone would not do reliably. */
    fun onLeft() {
        keyboardWanted = false
        field.clearFocus()
        inputMethodManager()?.hideSoftInputFromWindow(windowToken, 0)
    }
    
    private fun inputMethodManager(): InputMethodManager? = context.getSystemService(InputMethodManager::class.java)
    
    private fun onActionClicked() {
        when (KeyboardSetup.current(context)) {
            KeyboardSetupState.ENABLE -> runCatching {
                context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }
            KeyboardSetupState.SWITCH -> inputMethodManager()?.showInputMethodPicker()
            KeyboardSetupState.DONE -> {
                val wizard = OnboardingStore.load(context)
                if (wizard.isFinished) {
                    refresh()
                } else {
                    context.startActivity(SettingsScreenActivity.wizardIntent(context, wizard.openStep))
                }
            }
        }
    }
    
    private companion object {
        /** From this height on there is room for keyboard, card and tabs in landscape. */
        const val MIN_LANDSCAPE_HEIGHT_DP = 480
        
        const val STATE_SUPER = "super"
        const val STATE_FIELD_TYPE = "fieldType"
    }
}
