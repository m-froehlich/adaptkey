// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import de.froehlichmedia.adaptkey.R
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for the D-89 feature catalog data itself, independent of the Android glue that renders it
 * ([FeatureOverviewActivity], covered separately by Robolectric).
 */
class FeatureCatalogTest {
    
    @Test
    fun `the catalog is not empty and every entry has a title and a description`() {
        assertTrue(FeatureCatalog.ENTRIES.isNotEmpty())
        FeatureCatalog.ENTRIES.forEach { entry ->
            assertTrue(entry.titleResId != 0)
            assertTrue(entry.descriptionResId != 0)
        }
    }
    
    @Test
    fun `no entry repeats the same title or description resource`() {
        val titleIds = FeatureCatalog.ENTRIES.map { it.titleResId }
        val descriptionIds = FeatureCatalog.ENTRIES.map { it.descriptionResId }
        
        assertEquals(titleIds.size, titleIds.toSet().size)
        assertEquals(descriptionIds.size, descriptionIds.toSet().size)
    }
    
    @Test
    fun `proofreading follows the next-word prediction in the first section`() {
        // D-673: prominent, but below the entries the user considers more important.
        val titles = FeatureCatalog.SECTIONS.first().entries.map { it.titleResId }
        assertEquals(listOf(R.string.d89_f15_title, R.string.d89_f51_title), titles.takeLast(2))
    }
    
    @Test
    fun `the sections carry the entries without overlap or gaps`() {
        // D-661: the page renders category by category, so the flattened view the rest of the app
        // and the tests see must be exactly the sections' concatenation.
        assertEquals(FeatureCatalog.ENTRIES, FeatureCatalog.SECTIONS.flatMap { it.entries })
        
        assertTrue(FeatureCatalog.SECTIONS.isNotEmpty())
        val sectionTitles = FeatureCatalog.SECTIONS.map { it.titleResId }
        assertEquals(sectionTitles.size, sectionTitles.toSet().size)
        FeatureCatalog.SECTIONS.forEach { section ->
            assertTrue(section.titleResId != 0)
            assertTrue(section.entries.isNotEmpty())
        }
    }
}
