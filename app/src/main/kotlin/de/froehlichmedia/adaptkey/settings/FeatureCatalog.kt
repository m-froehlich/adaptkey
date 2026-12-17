// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import de.froehlichmedia.adaptkey.R

/**
 * D-89: the full list of user-facing AdaptKey features, shown on [FeatureOverviewActivity]. Kept as plain
 * data (rather than built inline in the activity) so the catalog itself - its size and the pairing of each
 * title with its description - is unit-testable without Robolectric.
 */
object FeatureCatalog {
    
    /**
     * One entry in the overview: a short feature name and its one- or two-sentence explanation.
     * 
     * @property titleResId string resource id of the feature's name
     * @property descriptionResId string resource id of the feature's explanation
     */
    data class Entry(val titleResId: Int, val descriptionResId: Int)
    
    /** All features, in display order. */
    val ENTRIES: List<Entry> = listOf(
        Entry(R.string.d89_f01_title, R.string.d89_f01_desc),
        Entry(R.string.d89_f02_title, R.string.d89_f02_desc),
        Entry(R.string.d89_f03_title, R.string.d89_f03_desc),
        Entry(R.string.d89_f04_title, R.string.d89_f04_desc),
        Entry(R.string.d89_f05_title, R.string.d89_f05_desc),
        Entry(R.string.d89_f06_title, R.string.d89_f06_desc),
        Entry(R.string.d89_f07_title, R.string.d89_f07_desc),
        Entry(R.string.d89_f08_title, R.string.d89_f08_desc),
        Entry(R.string.d89_f09_title, R.string.d89_f09_desc),
        Entry(R.string.d89_f10_title, R.string.d89_f10_desc),
        Entry(R.string.d89_f11_title, R.string.d89_f11_desc),
        Entry(R.string.d89_f12_title, R.string.d89_f12_desc),
        Entry(R.string.d89_f13_title, R.string.d89_f13_desc),
        Entry(R.string.d89_f14_title, R.string.d89_f14_desc),
        Entry(R.string.d89_f15_title, R.string.d89_f15_desc),
        Entry(R.string.d89_f16_title, R.string.d89_f16_desc),
        // D-648/D-654: the mini-AI's casus engine gets its own entry, right beside the mini-AI entry itself -
        // the amber-diffed form corrections and the in-context completions are the LLM's current job description.
        Entry(R.string.d89_f48_title, R.string.d89_f48_desc),
        Entry(R.string.d89_f17_title, R.string.d89_f17_desc),
        Entry(R.string.d89_f18_title, R.string.d89_f18_desc),
        // D-192: catalog refreshed - these cover everything user-facing added since the catalog was first
        // written (D-89, v0.7.43) through D-191, none of which had ever been added here.
        Entry(R.string.d89_f19_title, R.string.d89_f19_desc),
        Entry(R.string.d89_f20_title, R.string.d89_f20_desc),
        Entry(R.string.d89_f21_title, R.string.d89_f21_desc),
        Entry(R.string.d89_f22_title, R.string.d89_f22_desc),
        Entry(R.string.d89_f23_title, R.string.d89_f23_desc),
        Entry(R.string.d89_f24_title, R.string.d89_f24_desc),
        Entry(R.string.d89_f25_title, R.string.d89_f25_desc),
        Entry(R.string.d89_f26_title, R.string.d89_f26_desc),
        // D-316: catalog refreshed again - these cover everything user-facing added since the D-192 refresh
        // (v0.8.87) through D-315 (v1.0.0), none of which had ever been added here.
        Entry(R.string.d89_f27_title, R.string.d89_f27_desc),
        Entry(R.string.d89_f28_title, R.string.d89_f28_desc),
        Entry(R.string.d89_f29_title, R.string.d89_f29_desc),
        Entry(R.string.d89_f30_title, R.string.d89_f30_desc),
        Entry(R.string.d89_f31_title, R.string.d89_f31_desc),
        Entry(R.string.d89_f32_title, R.string.d89_f32_desc),
        Entry(R.string.d89_f33_title, R.string.d89_f33_desc),
        // D-472-followup: catalog refreshed again - these cover everything user-facing added since the
        // D-316 refresh (v1.0.0) through D-472 (v1.2.46), none of which had ever been added here. f33's own
        // description was also corrected in place - it named "double-tap" but actually described G-06
        // (long-press Shift for Caps Lock); the real double-tap behaviour (G-05, flips a word's own case)
        // had no entry of its own at all and is added below instead of being conflated with it further.
        Entry(R.string.d89_f34_title, R.string.d89_f34_desc),
        Entry(R.string.d89_f35_title, R.string.d89_f35_desc),
        Entry(R.string.d89_f36_title, R.string.d89_f36_desc),
        Entry(R.string.d89_f37_title, R.string.d89_f37_desc),
        Entry(R.string.d89_f38_title, R.string.d89_f38_desc),
        // D-516/G-09: glide typing joins the catalog with its own entry.
        Entry(R.string.d89_f39_title, R.string.d89_f39_desc),
        // D-658: catalog refreshed again - these cover everything user-facing added since the D-516 glide
        // entry (v1.3.x) through D-657 (v1.5.45), none of which had ever been added here. Five existing
        // descriptions were also updated in place: f09 (the layout follows an explicit language switch,
        // D-615), f16 (the Qwen3 runtime and its current deactivation, D-652/History §690), f26 (the glide
        // button on the extra row, D-532, plus the swipe-up digits reveal, D-554), f32 (the math page's
        // auto-only navigation, D-635) and f34 (the case flip carries the learned evidence along, D-646).
        Entry(R.string.d89_f40_title, R.string.d89_f40_desc),
        Entry(R.string.d89_f41_title, R.string.d89_f41_desc),
        Entry(R.string.d89_f42_title, R.string.d89_f42_desc),
        Entry(R.string.d89_f43_title, R.string.d89_f43_desc),
        Entry(R.string.d89_f44_title, R.string.d89_f44_desc),
        Entry(R.string.d89_f45_title, R.string.d89_f45_desc),
        Entry(R.string.d89_f46_title, R.string.d89_f46_desc),
        Entry(R.string.d89_f47_title, R.string.d89_f47_desc)
    )
}
