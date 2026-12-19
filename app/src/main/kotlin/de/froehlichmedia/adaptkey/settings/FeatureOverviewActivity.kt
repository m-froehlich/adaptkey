// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.onboarding.FeatureTipStore

/**
 * D-89: a full, scrollable overview of every AdaptKey feature (see [FeatureCatalog]), so a feature a user
 * never happened to discover on their own does not simply stay hidden. Launched from the settings screen's
 * "Info & Privacy" category.
 */
class FeatureOverviewActivity : SettingsScreenActivity() {
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_feature_overview)
        title = getString(R.string.d89_title)
        
        // D-478 (found while reviewing the app's UI): the only sub-screen without any inset handling - with
        // targetSdk 35's enforced edge-to-edge its heading slid under the status bar / display cutout. Same fix
        // as LanguagePacksActivity's own D-188 one: the root's own padding plus the system-bar/cutout insets.
        val root = findViewById<View>(R.id.feature_overview_root)
        val basePadding = root.paddingTop
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val navBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            val gestures = insets.getInsets(WindowInsetsCompat.Type.systemGestures())
            v.setPadding(
                basePadding,
                basePadding,
                basePadding,
                basePadding + maxOf(navBars.bottom, gestures.bottom)
            )
            insets
        }
        
        val list = findViewById<LinearLayout>(R.id.feature_overview_list)
        val topMarginPx = (ENTRY_SPACING_DP * resources.displayMetrics.density).toInt()
        // D-661: the page renders six category sections - a bold header line, then the entries
        // below it - with the catalog's own order standing for importance.
        FeatureCatalog.SECTIONS.forEach { section ->
            list.addView(buildSectionHeaderView(section.titleResId, topMarginPx))
            section.entries.forEach { entry -> list.addView(buildEntryView(entry, topMarginPx)) }
        }
        // D-565: the feature tips' dezent reset - a plain link-styled afterword, not a
        // numbered entry and not a main-menu item (the user's own placement request). Tap = confirm
        // dialog (what resetting means), then FeatureTipStore.resetAll + a toast; the running keyboard
        // service reads the flags freshly at its trigger sites, so the next correction announces again
        // without any restart - exactly the demo/lecture flow the reset exists for.
        val resetLink = TextView(this)
        resetLink.setText(R.string.d559_reset_link)
        resetLink.setTextColor(ContextCompat.getColor(this, R.color.link_text))
        resetLink.setTextSize(TypedValue.COMPLEX_UNIT_SP, RESET_LINK_SP)
        resetLink.setOnClickListener { confirmResetFeatureTips() }
        val resetParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = (RESET_SPACING_DP * resources.displayMetrics.density).toInt() }
        resetLink.layoutParams = resetParams
        list.addView(resetLink)
    }
    
    /**
     * D-565: the reset's confirmation step - the flag clear is one tap and irreversible for the
     * current state (until each feature triggers again), so it gets the app's standard dialog shape
     * and a toast confirmation, mirroring the settings screen's own onboarding replay entry.
     */
    private fun confirmResetFeatureTips() {
        AlertDialog.Builder(this)
            .setTitle(R.string.d559_reset_dialog_title)
            .setMessage(R.string.d559_reset_dialog_message)
            .setPositiveButton(R.string.d559_reset_dialog_confirm) { _, _ ->
                FeatureTipStore.resetAll(this)
                Toast.makeText(this, R.string.d559_reset_done, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.d559_reset_dialog_cancel, null)
            .show()
    }
    
    /**
     * D-661: a category's header line - bold and slightly larger than an entry's title, so a
     * section start reads at a glance.
     */
    private fun buildSectionHeaderView(titleResId: Int, topMarginPx: Int): TextView {
        val header = TextView(this)
        header.setText(titleResId)
        header.setTypeface(header.typeface, Typeface.BOLD)
        header.setTextSize(TypedValue.COMPLEX_UNIT_SP, SECTION_HEADER_SP)
        header.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = topMarginPx }
        return header
    }
    
    private fun buildEntryView(entry: FeatureCatalog.Entry, topMarginPx: Int): LinearLayout {
        val container = LinearLayout(this)
        container.orientation = LinearLayout.VERTICAL
        container.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = topMarginPx }
        
        val titleView = TextView(this)
        titleView.setText(entry.titleResId)
        titleView.setTypeface(titleView.typeface, Typeface.BOLD)
        
        val descriptionView = TextView(this)
        descriptionView.setText(entry.descriptionResId)
        
        container.addView(titleView)
        container.addView(descriptionView)
        return container
    }
    
    companion object {
        
        private const val ENTRY_SPACING_DP = 16f
        
        // D-661: the section headers' text size, a step above the entries' bold titles.
        private const val SECTION_HEADER_SP = 18f
        
        // D-565: the reset link - deliberately smaller than the entries' text and a full spacing step
        // below the last section: dezent, but coloured (link_text) so it still reads as klickbar (the
        // D-192 "Learn more" precedent's own trick).
        private const val RESET_LINK_SP = 14f
        private const val RESET_SPACING_DP = 24f
    }
}
