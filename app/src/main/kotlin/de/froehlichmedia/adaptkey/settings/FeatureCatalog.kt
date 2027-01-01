// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import de.froehlichmedia.adaptkey.R

/**
 * D-89: the full list of user-facing AdaptKey features, shown on [FeatureOverviewActivity]. Kept as plain
 * data (rather than built inline in the activity) so the catalog itself - its size and the pairing of each
 * title with its description - is unit-testable without Robolectric.
 *
 * D-661: the catalog is organized into six categories and ordered by what matters most to the user, no
 * longer by feature age. As part of that reorganization the former footer note (D-518) joined the catalog
 * as a full entry (f49, "One page for everything", first section), the case-flip entry f34 (D-472-followup)
 * merged into f13, the first-line/code chips entry f31 (D-31) into f14 and the pack versions/quality entry
 * f43 (D-597..D-602) into f28, while f05/f06 (standard long-press behaviour, discoverable in seconds and
 * taught by the feature tips) and f41/f42 (app behaviour, not features) left the catalog: 48 entries
 * became 42.
 *
 * The D-661 editorial bar, binding for every future refresh - including a plain "complete the catalog"
 * request: this page is a curated pitch ordered by user value, not an exhaustive inventory of everything
 * user-facing. An entry earns its place only when it says something a user of a good third-party keyboard
 * would not already expect - a genuine AdaptKey differentiator or an everyday capability with real daily
 * value. Standard-keyboard behaviour (what Gboard & co. do the same way) is never an entry of its own,
 * however newly added it is; at most it lives on as a half-sentence inside a broader entry, the way the
 * long-press popups live inside f49's "one page for everything". App behaviour (in-app announcements,
 * hint chips, status displays) is not a feature. One capability is one entry: gestures, variants and
 * toggles of the same capability fold into that entry instead of earning their own. Entries that left
 * stay out and merged entries stay merged - a refresh adds only what passes this bar and otherwise
 * updates wording in place.
 */
object FeatureCatalog {
    
    /**
     * One entry in the overview: a short feature name and its one- or two-sentence explanation.
     * 
     * @property titleResId string resource id of the feature's name
     * @property descriptionResId string resource id of the feature's explanation
     */
    data class Entry(val titleResId: Int, val descriptionResId: Int)
    
    /**
     * One category of the overview: its header and the entries below it, in display order.
     *
     * @property titleResId string resource id of the category's header
     * @property entries the entries under the header, in display order
     */
    data class Section(val titleResId: Int, val entries: List<Entry>)
    
    /** All features, grouped into the six categories, everything in display order. */
    val SECTIONS: List<Section> = listOf(
        // D-661: "The idea" - the app's namesake leads (the adaptive touch model), the promoted
        // one-page principle follows, then the optional mini-AI grouped with its own effects.
        Section(R.string.d89_cat_01_title, listOf(
            Entry(R.string.d89_f01_title, R.string.d89_f01_desc),
            Entry(R.string.d89_f49_title, R.string.d89_f49_desc),
            Entry(R.string.d89_f16_title, R.string.d89_f16_desc),
            Entry(R.string.d89_f48_title, R.string.d89_f48_desc),
            Entry(R.string.d89_f15_title, R.string.d89_f15_desc),
            // D-673: proofreading stands in the first section below the next-word prediction, on the user's explicit call. In
            // the five languages it does not know yet, the description of that language says so. 43 entries became 44.
            Entry(R.string.d89_f51_title, R.string.d89_f51_desc),
        )),
        Section(R.string.d89_cat_02_title, listOf(
            Entry(R.string.d89_f18_title, R.string.d89_f18_desc),
            Entry(R.string.d89_f46_title, R.string.d89_f46_desc),
            // D-669: the incognito entry joins Security & control directly below the password-hygiene
            // entry (the user's explicit call 2026-12-21) - the platform flag and the manual extra-row
            // toggle are one capability, one entry. 42 entries became 43.
            Entry(R.string.d89_f50_title, R.string.d89_f50_desc),
            Entry(R.string.d89_f19_title, R.string.d89_f19_desc),
            Entry(R.string.d89_f20_title, R.string.d89_f20_desc),
            Entry(R.string.d89_f23_title, R.string.d89_f23_desc),
            Entry(R.string.d89_f22_title, R.string.d89_f22_desc),
            Entry(R.string.d89_f30_title, R.string.d89_f30_desc),
            Entry(R.string.d89_f12_title, R.string.d89_f12_desc),
            Entry(R.string.d89_f38_title, R.string.d89_f38_desc),
        )),
        Section(R.string.d89_cat_03_title, listOf(
            Entry(R.string.d89_f02_title, R.string.d89_f02_desc),
            Entry(R.string.d89_f03_title, R.string.d89_f03_desc),
            Entry(R.string.d89_f24_title, R.string.d89_f24_desc),
            Entry(R.string.d89_f25_title, R.string.d89_f25_desc),
            Entry(R.string.d89_f29_title, R.string.d89_f29_desc),
            Entry(R.string.d89_f04_title, R.string.d89_f04_desc),
            Entry(R.string.d89_f37_title, R.string.d89_f37_desc),
        )),
        Section(R.string.d89_cat_04_title, listOf(
            Entry(R.string.d89_f39_title, R.string.d89_f39_desc),
            Entry(R.string.d89_f10_title, R.string.d89_f10_desc),
            Entry(R.string.d89_f36_title, R.string.d89_f36_desc),
            Entry(R.string.d89_f08_title, R.string.d89_f08_desc),
            // D-661: f13 now carries the merged case feature - the single Shift tap and the
            // double-tap are two gestures of one capability (f34's wording lives inside it).
            Entry(R.string.d89_f13_title, R.string.d89_f13_desc),
            Entry(R.string.d89_f33_title, R.string.d89_f33_desc),
            // D-661: the persistent number row reframed around the part that is actually a
            // choice: the row is there by default, the settings can hide it.
            Entry(R.string.d89_f07_title, R.string.d89_f07_desc),
            // D-716: 46 entries became 47.
            Entry(R.string.d89_f54_title, R.string.d89_f54_desc),
            // D-677: 47 entries became 48.
            Entry(R.string.d89_f55_title, R.string.d89_f55_desc),
            Entry(R.string.d89_f11_title, R.string.d89_f11_desc),
            Entry(R.string.d89_f26_title, R.string.d89_f26_desc),
            // D-729: behind the extra row that holds its button. 48 entries became 49.
            Entry(R.string.d89_f56_title, R.string.d89_f56_desc),
            Entry(R.string.d89_f21_title, R.string.d89_f21_desc),
        )),
        Section(R.string.d89_cat_05_title, listOf(
            Entry(R.string.d89_f09_title, R.string.d89_f09_desc),
            Entry(R.string.d89_f17_title, R.string.d89_f17_desc),
            // D-684: 44 entries became 45.
            Entry(R.string.d89_f52_title, R.string.d89_f52_desc),
            // D-661: f28's description carries the former f43 as a closing sentence.
            Entry(R.string.d89_f28_title, R.string.d89_f28_desc),
        )),
        Section(R.string.d89_cat_06_title, listOf(
            // D-661: f14 now carries the merged clipboard feature (f31's first-line/code chips
            // live inside its description).
            Entry(R.string.d89_f14_title, R.string.d89_f14_desc),
            Entry(R.string.d89_f32_title, R.string.d89_f32_desc),
            Entry(R.string.d89_f35_title, R.string.d89_f35_desc),
            // D-682: directly behind the emoji panel. 45 entries became 46.
            Entry(R.string.d89_f53_title, R.string.d89_f53_desc),
            Entry(R.string.d89_f44_title, R.string.d89_f44_desc),
            Entry(R.string.d89_f45_title, R.string.d89_f45_desc),
            Entry(R.string.d89_f47_title, R.string.d89_f47_desc),
            Entry(R.string.d89_f40_title, R.string.d89_f40_desc),
            Entry(R.string.d89_f27_title, R.string.d89_f27_desc),
        )),
    )
    
    /** Every feature entry across all sections, flattened in display order. */
    val ENTRIES: List<Entry> get() = SECTIONS.flatMap { it.entries }
}
