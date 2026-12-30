// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.app.Activity
import android.os.Looper
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.core.view.allViews
import androidx.core.view.children
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.language.Language
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** The row of a language on the page for language packs. */
internal fun packRow(activity: Activity, language: Language): View =
    activity.findViewById<LinearLayout>(R.id.language_packs_container).children.first { row ->
        row.allViews.filterIsInstance<TextView>().first().text.contains(language.endonym)
    }

/** All buttons below this view, from top to bottom. */
internal fun View.buttons(): List<Button> = allViews.filterIsInstance<Button>().toList()

/** D-710: whether this is the button for an action, by its label or, for a round one, by its description. */
internal fun Button.does(action: String): Boolean = text.toString() == action || contentDescription?.startsWith(action) == true

/** The button with the three dots below this view, or null. */
internal fun View.menuButton(): Button? =
    buttons().find { it.does(context.getString(androidx.appcompat.R.string.abc_action_menu_overflow_description)) }

/** Opens the menu of this button and returns its list. */
private fun Button.openMenu(): ListView {
    performClick()
    shadowOf(Looper.getMainLooper()).idle()
    return shadowOf(RuntimeEnvironment.getApplication()).latestPopupWindow.contentView.allViews.filterIsInstance<ListView>().first()
}

private fun ListView.titles(): List<String> = (0 until adapter.count).map { (adapter.getItem(it) as MenuItem).title.toString() }

/** Opens the menu of this button and returns what it offers. */
internal fun Button.menuTitles(): List<String> = openMenu().titles()

/** Opens the menu of this button and chooses an action. */
internal fun Button.choose(action: String) {
    val list = openMenu()
    val position = list.titles().indexOf(action)
    list.performItemClick(list.adapter.getView(position, null, list), position, position.toLong())
    shadowOf(Looper.getMainLooper()).idle()
}
