// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.AttributeSet
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import de.froehlichmedia.adaptkey.R

/**
 * D-671: the settings app's "Try it out" tab - a text field that brings up the real keyboard with every
 * current setting, below a card that leads through enabling and selecting AdaptKey first.
 *
 * The field asks for no personalized learning, so trying things out teaches the keyboard nothing.
 */
class TryItOutView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : FrameLayout(context, attrs) {
    
    private val status: TextView
    private val action: Button
    private val field: EditText
    
    /** Whether the keyboard was open when the tab was left, and is to come back with it. */
    private var reopenKeyboard = false
    
    init {
        inflate(context, R.layout.view_try_it_out, this)
        status = findViewById(R.id.try_it_out_status)
        action = findViewById(R.id.try_it_out_action)
        field = findViewById(R.id.try_it_out_field)
        // android:imeOptions has no value for this flag.
        field.imeOptions = field.imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        action.setOnClickListener {
            onActionClicked()
        }
        refresh()
    }
    
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        refresh()
    }
    
    /**
     * Re-reads whether AdaptKey is enabled and selected and updates card and field. To be called whenever that
     * may have changed: on resume, and on regained window focus, as the input-method picker is a mere dialog.
     */
    fun refresh() {
        val state = KeyboardSetup.current(context)
        val ready = state == KeyboardSetupState.DONE
        when (state) {
            KeyboardSetupState.ENABLE -> {
                status.setText(R.string.keyboard_setup_enable_summary)
                action.setText(R.string.keyboard_setup_enable_title)
            }
            KeyboardSetupState.SWITCH -> {
                status.setText(R.string.keyboard_setup_switch_summary)
                action.setText(R.string.keyboard_setup_switch_title)
            }
            KeyboardSetupState.DONE -> status.setText(R.string.try_it_out_status_ready)
        }
        action.isVisible = !ready
        if (field.isEnabled != ready) {
            field.isEnabled = ready
            field.isFocusable = ready
            field.isFocusableInTouchMode = ready
        }
    }
    
    /** The tab is about to be hidden: closes the keyboard, which hiding the field alone would not do reliably. */
    fun onLeft() {
        reopenKeyboard = field.isFocused && ViewCompat.getRootWindowInsets(this)?.isVisible(WindowInsetsCompat.Type.ime()) == true
        field.clearFocus()
        inputMethodManager()?.hideSoftInputFromWindow(windowToken, 0)
    }
    
    /** The tab was shown: brings the keyboard back if it was open when the tab was left. */
    fun onShown() {
        if (reopenKeyboard && field.requestFocus()) {
            field.post {
                inputMethodManager()?.showSoftInput(field, 0)
            }
        }
        reopenKeyboard = false
    }
    
    private fun inputMethodManager(): InputMethodManager? = context.getSystemService(InputMethodManager::class.java)
    
    private fun onActionClicked() {
        when (KeyboardSetup.current(context)) {
            KeyboardSetupState.ENABLE -> runCatching {
                context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }
            KeyboardSetupState.SWITCH -> inputMethodManager()?.showInputMethodPicker()
            KeyboardSetupState.DONE -> refresh()
        }
    }
}
