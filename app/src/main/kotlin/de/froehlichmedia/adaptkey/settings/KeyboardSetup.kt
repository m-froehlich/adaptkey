// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import de.froehlichmedia.adaptkey.AdaptKeyService

/** What the settings root's keyboard-setup row offers. */
enum class KeyboardSetupState {
    /** AdaptKey is not an enabled input method: the row opens the system keyboard settings. */
    ENABLE,
    
    /** AdaptKey is enabled but not the current keyboard: the row opens the input-method picker. */
    SWITCH,
    
    /** AdaptKey is the current keyboard: the row is hidden. */
    DONE
}

/**
 * Reads whether AdaptKey is enabled / the current keyboard, for the settings root's setup row. Both reads
 * are cheap (an in-process list and one secure setting) and safe on the main thread.
 */
object KeyboardSetup {
    
    /** The pure decision: not enabled wins over not default. */
    fun state(enabled: Boolean, isDefault: Boolean): KeyboardSetupState = when {
        !enabled -> KeyboardSetupState.ENABLE
        !isDefault -> KeyboardSetupState.SWITCH
        else -> KeyboardSetupState.DONE
    }
    
    /** @return the setup state of this installation right now */
    fun current(context: Context): KeyboardSetupState = state(isEnabled(context), isDefault(context))
    
    /** @return whether an input-method id names our own service */
    fun isOwnId(context: Context, id: String?): Boolean {
        val component = id?.let { ComponentName.unflattenFromString(it) } ?: return false
        return component.packageName == context.packageName && component.className == AdaptKeyService::class.java.name
    }
    
    private fun isEnabled(context: Context): Boolean {
        val imm = context.getSystemService(InputMethodManager::class.java) ?: return false
        return imm.enabledInputMethodList.any { isOwnId(context, it.id) }
    }
    
    private fun isDefault(context: Context): Boolean =
        isOwnId(context, Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD))
}
