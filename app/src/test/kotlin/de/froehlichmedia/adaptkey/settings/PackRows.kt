// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.app.Activity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.allViews
import androidx.core.view.children
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.language.Language

/** The row of a language on the page for language packs. */
internal fun packRow(activity: Activity, language: Language): View =
    activity.findViewById<LinearLayout>(R.id.language_packs_container).children.first { row ->
        row.allViews.filterIsInstance<TextView>().first().text.contains(language.endonym)
    }

/** All buttons below this view, from top to bottom. */
internal fun View.buttons(): List<Button> = allViews.filterIsInstance<Button>().toList()
