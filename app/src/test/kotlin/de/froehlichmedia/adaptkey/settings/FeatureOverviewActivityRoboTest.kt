// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.widget.LinearLayout
import de.froehlichmedia.adaptkey.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Robolectric test (JVM, no emulator) driving the real [FeatureOverviewActivity] UI, to catch a lifecycle-
 * or inflation-specific bug that [FeatureCatalogTest]'s pure-data checks cannot.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FeatureOverviewActivityRoboTest {
    
    @Test
    fun `renders a header per category and a title and description view for every catalog entry`() {
        val activity = Robolectric.buildActivity(FeatureOverviewActivity::class.java).setup().get()
        
        val list = activity.findViewById<LinearLayout>(R.id.feature_overview_list)
        // D-661: one header view per section plus the entries themselves, sections in display order.
        // D-565: the feature tips' reset link remains the very last child.
        assertEquals(FeatureCatalog.ENTRIES.size + FeatureCatalog.SECTIONS.size + 1, list.childCount)
        val firstHeader = list.getChildAt(0) as android.widget.TextView
        assertEquals(activity.getString(R.string.d89_cat_01_title), firstHeader.text.toString())
        val firstEntry = list.getChildAt(1) as LinearLayout
        assertEquals(2, firstEntry.childCount)
        val lastEntry = list.getChildAt(list.childCount - 2) as LinearLayout
        assertEquals(2, lastEntry.childCount)
        val resetLink = list.getChildAt(list.childCount - 1) as android.widget.TextView
        assertEquals(activity.getString(R.string.d559_reset_link), resetLink.text.toString())
    }
}
