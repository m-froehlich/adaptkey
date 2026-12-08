// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.Context
import android.content.res.ColorStateList
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors

/**
 * The one button hierarchy of the install screens (language packs, mini-LLM), in both build flavors:
 * the main action is a filled [MaterialButton] ([primary]), the secondary actions - the manual browser
 * download + import, Cancel, the disabled "built-in" marker - are outlined ([secondary]), and a removal is
 * outlined with error-coloured text ([destructive]), never filled. All sentence case (Material 3 labels).
 * The XML layouts use the same styles (`?attr/materialButtonOutlinedStyle` + [applyDestructive]).
 */
object SettingsButtons {
    
    /** The screen's main action: a filled button. */
    fun primary(context: Context): MaterialButton = MaterialButton(context)
    
    /** A secondary action: an outlined button. */
    fun secondary(context: Context): MaterialButton =
        MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle)
    
    /** A removal: an outlined button with error-coloured text. */
    fun destructive(context: Context): MaterialButton = secondary(context).also(::applyDestructive)
    
    /**
     * Gives an (outlined) button the theme's error colour as its text colour, keeping the usual dimmed look
     * while disabled.
     */
    fun applyDestructive(button: TextView) {
        val error = MaterialColors.getColor(button, androidx.appcompat.R.attr.colorError)
        val onSurface = MaterialColors.getColor(button, com.google.android.material.R.attr.colorOnSurface)
        button.setTextColor(
            ColorStateList(
                arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
                intArrayOf(ColorUtils.setAlphaComponent(onSurface, DISABLED_ALPHA), error)
            )
        )
    }
    
    /** Material's 38 % opacity of disabled content. */
    private const val DISABLED_ALPHA = 97
}
