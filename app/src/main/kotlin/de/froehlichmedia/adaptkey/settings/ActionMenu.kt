// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.res.ColorStateList
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.Menu
import android.view.View
import androidx.appcompat.widget.PopupMenu
import androidx.core.view.MenuItemCompat
import com.google.android.material.R as MaterialR
import com.google.android.material.color.MaterialColors
import de.froehlichmedia.adaptkey.R

/** D-710: the menu behind the three dots of a language pack and of the mini-LLM, for what is needed less often. */
internal object ActionMenu {
    
    /**
     * Opens the menu.
     *
     * @param anchor the button with the three dots
     * @param onDownload opens the download in the browser, or null with a download bridge
     * @param onImport imports a file, the second step after such a download
     * @param onRemove removes what is installed, or null to leave that out
     */
    fun show(anchor: View, onDownload: (() -> Unit)?, onImport: () -> Unit, onRemove: (() -> Unit)?) {
        val popup = PopupMenu(anchor.context, anchor, Gravity.END)
        popup.setForceShowIcon(true)
        val neutral = MaterialColors.getColor(anchor, MaterialR.attr.colorOnSurfaceVariant)
        if (onDownload != null) {
            add(popup.menu, anchor.context.getString(R.string.d280_download), R.drawable.ic_action_download, neutral, onDownload)
        }
        add(popup.menu, anchor.context.getString(R.string.d679_import_file), R.drawable.ic_action_import, neutral, onImport)
        if (onRemove != null) {
            val color = anchor.context.getColor(R.color.suggestion_blacklist_confirm_text)
            val title = SpannableString(anchor.context.getString(R.string.d280_remove))
            title.setSpan(ForegroundColorSpan(color), 0, title.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            add(popup.menu, title, R.drawable.ic_action_remove, color, onRemove)
        }
        popup.show()
    }
    
    private fun add(menu: Menu, title: CharSequence, icon: Int, iconColor: Int, action: () -> Unit) {
        val item = menu.add(title).setIcon(icon).setOnMenuItemClickListener {
            action()
            true
        }
        MenuItemCompat.setIconTintList(item, ColorStateList.valueOf(iconColor))
    }
}
