// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.onboarding.FeatureTipStore
import de.froehlichmedia.adaptkey.onboarding.OnboardingStore
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LanguageResourceCacheTest {
    
    @Test
    fun `loads once per language and serves later reads from memory`() {
        val cache = LanguageResourceCache<String>()
        var loads = 0
        repeat(3) { assertEquals("de", cache.getOrLoad(Language.GERMAN) { loads++; "de" }) }
        assertEquals("en", cache.getOrLoad(Language.ENGLISH) { loads++; "en" })
        assertEquals(2, loads)
    }
    
    @Test
    fun `invalidate forces a reload`() {
        val cache = LanguageResourceCache<String>()
        cache.getOrLoad(Language.GERMAN) { "old" }
        cache.invalidate()
        assertFalse(cache.isCached(Language.GERMAN))
        assertEquals("new", cache.getOrLoad(Language.GERMAN) { "new" })
    }
    
    @Test
    fun `a load racing with an invalidation is returned but not cached`() {
        val cache = LanguageResourceCache<String>()
        val value = cache.getOrLoad(Language.GERMAN) {
            cache.invalidate()
            "stale"
        }
        assertEquals("stale", value)
        assertFalse(cache.isCached(Language.GERMAN))
    }
    
    @Test
    fun `bookkeeping keys do not reload settings`() {
        assertFalse(SettingsStore.affectsSettings(FeatureTipStore.KEY_PREFIX + "alt_swipe"))
        assertFalse(SettingsStore.affectsSettings(SettingsStore.KEY_LEARNED_WORD_EXPIRY_LAST_SWEEP))
        assertFalse(SettingsStore.affectsSettings(SettingsStore.KEY_CALIBRATION_OFFERED))
        assertFalse(SettingsStore.affectsSettings(SettingsStore.KEY_LEGACY_RESORT_DELAY))
        assertFalse(SettingsStore.affectsSettings(OnboardingStore.KEY_COMPLETED))
        assertFalse(SettingsStore.affectsSettings(OnboardingStore.KEY_STEP))
    }
    
    @Test
    fun `real settings keys, unknown keys and a cleared file reload settings`() {
        assertTrue(SettingsStore.affectsSettings(SettingsStore.KEY_GLIDE_TYPING_ENABLED))
        assertTrue(SettingsStore.affectsSettings(SettingsStore.KEY_NUMBER_ROW))
        assertTrue(SettingsStore.affectsSettings(SettingsStore.KEY_SYMBOL_KEY))
        assertTrue(SettingsStore.affectsSettings("some_future_setting"))
        assertTrue(SettingsStore.affectsSettings(null))
    }
}
