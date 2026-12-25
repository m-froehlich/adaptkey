// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import androidx.preference.PreferenceManager
import de.froehlichmedia.adaptkey.keyboard.ApostropheKeyMode
import de.froehlichmedia.adaptkey.keyboard.CombinedKeyMode
import de.froehlichmedia.adaptkey.keyboard.KeyboardHeightPreset
import de.froehlichmedia.adaptkey.theme.KeyboardSkin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Robolectric test (JVM, no emulator) for the Android-facing [SettingsStore]: it reads the same default
 * SharedPreferences the settings screen writes and resolves them through the pure mapper. Verifies the
 * IO wiring the pure [SettingsMapperTest] cannot cover.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsStoreRoboTest {
    
    @Test
    fun defaultsResolveWhenNothingStored() {
        val context = RuntimeEnvironment.getApplication()
        val settings = SettingsStore.load(context)
        assertEquals(true, settings.llmEnabled)
        assertEquals(true, settings.commaLineNotSentenceStart)
        assertEquals(false, settings.contactNamesEnabled)
    }
    
    @Test
    fun contactNamesSwitchIsReadAndExported() {
        val context = RuntimeEnvironment.getApplication()
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putBoolean(SettingsStore.KEY_CONTACT_NAMES_ENABLED, true)
            .commit()
        assertTrue(SettingsStore.load(context).contactNamesEnabled)
        assertTrue(SettingsStore.exportableSettings(context).containsKey(SettingsStore.KEY_CONTACT_NAMES_ENABLED))
    }
    
    @Test
    fun keyboardSkinDefaultsToOriginalAndReadsStoredValue() {
        val context = RuntimeEnvironment.getApplication()
        assertEquals(KeyboardSkin.ORIGINAL, SettingsStore.load(context).keyboardSkin)
        assertEquals(KeyboardSkin.ORIGINAL.key, SettingsStore.DEF_KEYBOARD_SKIN)
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putString(SettingsStore.KEY_KEYBOARD_SKIN, "gboard")
            .commit()
        assertEquals(KeyboardSkin.GBOARD, SettingsStore.load(context).keyboardSkin)
        // A pre-rename stored value (the removed light/dark variants) falls back to the default.
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putString(SettingsStore.KEY_KEYBOARD_SKIN, "gboard_dark")
            .commit()
        assertEquals(KeyboardSkin.ORIGINAL, SettingsStore.load(context).keyboardSkin)
    }
    
    @Test
    fun d681KeyboardHeightDefaultsToNormalAndReadsAndExportsStoredValue() {
        val context = RuntimeEnvironment.getApplication()
        assertEquals(KeyboardHeightPreset.NORMAL, SettingsStore.load(context).keyboardHeight)
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putString(SettingsStore.KEY_KEYBOARD_HEIGHT, "tall")
            .commit()
        assertEquals(KeyboardHeightPreset.TALL, SettingsStore.load(context).keyboardHeight)
        // A corrupt stored value falls back to the default (the tolerant fromKey pattern).
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putString(SettingsStore.KEY_KEYBOARD_HEIGHT, "garbage")
            .commit()
        assertEquals(KeyboardHeightPreset.NORMAL, SettingsStore.load(context).keyboardHeight)
        // The key is exported (BackupImporter's generic upsert restores it on import).
        assertTrue(SettingsStore.exportableSettings(context).containsKey(SettingsStore.KEY_KEYBOARD_HEIGHT))
    }
    
    @Test
    fun onlyAStoredThresholdOffSwitchesTheLlmOff() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        for ((threshold, enabled) in listOf("disabled" to false, "low" to true)) {
            prefs.edit().clear().putString(SettingsStore.KEY_LEGACY_LLM_THRESHOLD, threshold)
                .putBoolean(SettingsStore.KEY_LEGACY_LLM_NEXTWORD, false).commit()
            assertEquals(enabled, SettingsStore.load(context).llmEnabled)
            assertEquals(setOf(SettingsStore.KEY_LLM_ENABLED), prefs.all.keys.filter { "llm" in it }.toSet())
            assertEquals(enabled, SettingsStore.load(context).llmEnabled)
        }
        // An old backup must not override what the user has chosen since.
        prefs.edit().clear().putBoolean(SettingsStore.KEY_LLM_ENABLED, true).putString(SettingsStore.KEY_LEGACY_LLM_THRESHOLD, "disabled").commit()
        assertEquals(true, SettingsStore.load(context).llmEnabled)
    }
    
    @Test
    fun storedValuesAreReadAndClamped() {
        val context = RuntimeEnvironment.getApplication()
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putBoolean(SettingsStore.KEY_LLM_ENABLED, false)
            .putInt(SettingsStore.KEY_MAX_SUGGESTIONS, 99) // out of range -> clamped
            .putBoolean(SettingsStore.KEY_COMMA_LINE_NOT_SENTENCE_START, false)
            .commit()
        
        val settings = SettingsStore.load(context)
        assertEquals(false, settings.llmEnabled)
        assertEquals(SettingsMapper.MAX_MAX_SUGGESTIONS, settings.suggestionConfig.maxSuggestions)
        assertEquals(false, settings.commaLineNotSentenceStart)
    }
    
    @Test
    fun backspaceRepeatSpeedDefaultsToTheUnscaledTimingAndAStoredValueIsRead() {
        val context = RuntimeEnvironment.getApplication()
        assertEquals(100, SettingsStore.load(context).backspaceRepeatSpeedPercent)
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putString(SettingsStore.KEY_BACKSPACE_REPEAT_SPEED, "150")
            .commit()
        assertEquals(150, SettingsStore.load(context).backspaceRepeatSpeedPercent)
    }
    
    @Test
    fun highlightDefaultsOnWithNothingStored() {
        val context = RuntimeEnvironment.getApplication()
        assertTrue(SettingsStore.load(context).suggestionConfig.highlightEnabled)
    }
    
    @Test
    fun d298TheNoHighlightSentinelDisablesHighlightingWithoutTouchingTheStoredColour() {
        val context = RuntimeEnvironment.getApplication()
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putString(SettingsStore.KEY_HIGHLIGHT_COLOR, "none")
            .commit()
        
        assertFalse(SettingsStore.load(context).suggestionConfig.highlightEnabled)
    }
    
    @Test
    fun aRealStoredColourEnablesHighlighting() {
        val context = RuntimeEnvironment.getApplication()
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putString(SettingsStore.KEY_HIGHLIGHT_COLOR, "#FF2962FF")
            .commit()
        
        val settings = SettingsStore.load(context)
        assertTrue(settings.suggestionConfig.highlightEnabled)
        assertEquals(0xFF2962FF.toInt(), settings.suggestionConfig.highlightColor)
    }
    
    @Test
    fun d19AndG03GestureTogglesDefaultOnAndRoundTripThroughTheirStoredKeys() {
        val context = RuntimeEnvironment.getApplication()
        val defaults = SettingsStore.load(context)
        assertTrue(defaults.surfaceSwipeEnabled)
        assertTrue(defaults.swipeDownDismissEnabled)
        
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putBoolean(SettingsStore.KEY_SURFACE_SWIPE_ENABLED, false)
            .putBoolean(SettingsStore.KEY_SWIPE_DOWN_DISMISS_ENABLED, false)
            .commit()
        
        val settings = SettingsStore.load(context)
        assertFalse(settings.surfaceSwipeEnabled)
        assertFalse(settings.swipeDownDismissEnabled)
    }
    
    @Test
    fun d615ExplicitSwitchLayoutToggleDefaultsOnAndRoundTripsThroughItsStoredKey() {
        val context = RuntimeEnvironment.getApplication()
        val defaults = SettingsStore.load(context)
        assertTrue(defaults.layoutFollowsExplicitLanguageSwitch)
        
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putBoolean(SettingsStore.KEY_LAYOUT_FOLLOWS_EXPLICIT_LANGUAGE_SWITCH, false)
            .commit()
        
        val settings = SettingsStore.load(context)
        assertFalse(settings.layoutFollowsExplicitLanguageSwitch)
    }
    
    @Test
    fun d490DoubleTapBackspaceUndoDefaultsOnWithNoKeyWrittenAndAnExplicitStoredValueWins() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        
        assertTrue(SettingsStore.load(context).doubleTapBackspaceUndo)
        assertFalse(prefs.contains(SettingsStore.KEY_DOUBLE_TAP_BACKSPACE_UNDO))
        
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putBoolean(SettingsStore.KEY_DOUBLE_TAP_BACKSPACE_UNDO, false)
            .commit()
        
        assertFalse(SettingsStore.load(context).doubleTapBackspaceUndo)
    }
    
    @Test
    fun d500AutoCapitalisationDefaultsOnWithNoKeyWrittenAndAnExplicitStoredValueWins() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        
        assertTrue(SettingsStore.load(context).autoCapitalisation)
        assertFalse(prefs.contains(SettingsStore.KEY_AUTO_CAPITALISATION))
        
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putBoolean(SettingsStore.KEY_AUTO_CAPITALISATION, false)
            .commit()
        
        assertFalse(SettingsStore.load(context).autoCapitalisation)
    }
    
    @Test
    fun showAltHintsDefaultsOnWithNoKeyWrittenAndAnExplicitStoredValueWins() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        
        assertTrue(SettingsStore.load(context).showAltHints)
        assertFalse(prefs.contains(SettingsStore.KEY_ALT_HINTS_VISIBLE))
        
        prefs.edit().putBoolean(SettingsStore.KEY_ALT_HINTS_VISIBLE, false).commit()
        
        assertFalse(SettingsStore.load(context).showAltHints)
    }
    
    @Test
    fun d507FreshInstallDefaultsToTheSymbolModeWithNoKeysWritten() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        
        assertEquals(CombinedKeyMode.SYMBOL, SettingsStore.load(context).combinedKeyMode)
        assertFalse(prefs.contains(SettingsStore.KEY_COMBINED_KEY_MODE))
        assertFalse(prefs.contains(SettingsStore.KEY_SYMBOL_KEY))
    }
    
    @Test
    fun d507TheLegacyTrueBooleanMigratesToTheSymbolModeAndScrubsTheOldKey() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit().putBoolean(SettingsStore.KEY_SYMBOL_KEY, true).commit()
        
        assertEquals(CombinedKeyMode.SYMBOL, SettingsStore.load(context).combinedKeyMode)
        assertTrue(prefs.contains(SettingsStore.KEY_COMBINED_KEY_MODE))
        assertEquals("symbol", prefs.getString(SettingsStore.KEY_COMBINED_KEY_MODE, null))
        assertFalse(prefs.contains(SettingsStore.KEY_SYMBOL_KEY))
        // Idempotent: every later load is a plain read of the migrated value.
        assertEquals(CombinedKeyMode.SYMBOL, SettingsStore.load(context).combinedKeyMode)
    }
    
    @Test
    fun d507TheLegacyFalseBooleanMigratesToTheOffModeAndScrubsTheOldKey() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit().putBoolean(SettingsStore.KEY_SYMBOL_KEY, false).commit()
        
        assertEquals(CombinedKeyMode.OFF, SettingsStore.load(context).combinedKeyMode)
        assertEquals("off", prefs.getString(SettingsStore.KEY_COMBINED_KEY_MODE, null))
        assertFalse(prefs.contains(SettingsStore.KEY_SYMBOL_KEY))
    }
    
    @Test
    fun d507AStoredModeWinsOverALegacyBooleanAndIsReadUnchanged() {
        val context = RuntimeEnvironment.getApplication()
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putString(SettingsStore.KEY_COMBINED_KEY_MODE, "emoji")
            .putBoolean(SettingsStore.KEY_SYMBOL_KEY, false)
            .commit()
        
        assertEquals(CombinedKeyMode.EMOJI, SettingsStore.load(context).combinedKeyMode)
    }
    
    @Test
    fun apostropheKeyModeFreshInstallIsEnglishOnlyWithNoKeysWritten() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        
        assertEquals(ApostropheKeyMode.ENGLISH_ONLY, SettingsStore.load(context).apostropheKeyMode)
        assertFalse(prefs.contains(SettingsStore.KEY_APOSTROPHE_KEY_MODE))
        assertFalse(prefs.contains(SettingsStore.KEY_LEGACY_APOSTROPHE_KEY))
    }
    
    @Test
    fun apostropheKeyModeLegacyTrueMigratesToAllAndScrubsTheOldKey() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit().putBoolean(SettingsStore.KEY_LEGACY_APOSTROPHE_KEY, true).commit()
        
        assertEquals(ApostropheKeyMode.ALL, SettingsStore.load(context).apostropheKeyMode)
        assertEquals("all", prefs.getString(SettingsStore.KEY_APOSTROPHE_KEY_MODE, null))
        assertFalse(prefs.contains(SettingsStore.KEY_LEGACY_APOSTROPHE_KEY))
        // Idempotent: later loads are a plain read of the migrated value.
        assertEquals(ApostropheKeyMode.ALL, SettingsStore.load(context).apostropheKeyMode)
    }
    
    @Test
    fun apostropheKeyModeLegacyFalseMigratesToEnglishOnly() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit().putBoolean(SettingsStore.KEY_LEGACY_APOSTROPHE_KEY, false).commit()
        
        assertEquals(ApostropheKeyMode.ENGLISH_ONLY, SettingsStore.load(context).apostropheKeyMode)
        assertEquals("english_only", prefs.getString(SettingsStore.KEY_APOSTROPHE_KEY_MODE, null))
        assertFalse(prefs.contains(SettingsStore.KEY_LEGACY_APOSTROPHE_KEY))
    }
    
    @Test
    fun apostropheKeyModeAStoredModeWinsAndAStaleLegacyKeyIsScrubbed() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit()
            .putString(SettingsStore.KEY_APOSTROPHE_KEY_MODE, "never")
            .putBoolean(SettingsStore.KEY_LEGACY_APOSTROPHE_KEY, true)
            .commit()
        
        assertEquals(ApostropheKeyMode.NEVER, SettingsStore.load(context).apostropheKeyMode)
        assertEquals("never", prefs.getString(SettingsStore.KEY_APOSTROPHE_KEY_MODE, null))
        assertFalse(prefs.contains(SettingsStore.KEY_LEGACY_APOSTROPHE_KEY))
    }
    
    @Test
    fun d556TheResortDelayDefaultsToZeroWithNoKeyWritten() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        
        assertEquals(0L, SettingsStore.load(context).suggestionConfig.reSortDelayMs)
        assertFalse(prefs.contains(SettingsStore.KEY_RESORT_DELAY))
    }
    
    @Test
    fun d556ALegacyStoredValueAloneResetsToTheNewDefaultAndTheOldKeyIsScrubbed() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit().putInt(SettingsStore.KEY_LEGACY_RESORT_DELAY, 600).commit()
        
        // The reset is the point: the stored 600 is deliberately NOT migrated - the renamed key's
        // 0 ms default applies instead.
        assertEquals(0L, SettingsStore.load(context).suggestionConfig.reSortDelayMs)
        assertFalse(prefs.contains(SettingsStore.KEY_LEGACY_RESORT_DELAY))
        assertFalse(prefs.contains(SettingsStore.KEY_RESORT_DELAY))
        // Idempotent: every later load is a plain read, still nothing written.
        assertEquals(0L, SettingsStore.load(context).suggestionConfig.reSortDelayMs)
    }
    
    @Test
    fun d556AStoredValueUnderTheRenamedKeyWinsAndSurvivesTheLegacyScrub() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit()
            .putInt(SettingsStore.KEY_LEGACY_RESORT_DELAY, 300)
            .putInt(SettingsStore.KEY_RESORT_DELAY, 150)
            .commit()
        
        assertEquals(150L, SettingsStore.load(context).suggestionConfig.reSortDelayMs)
        assertFalse(prefs.contains(SettingsStore.KEY_LEGACY_RESORT_DELAY))
        assertEquals(150, prefs.getInt(SettingsStore.KEY_RESORT_DELAY, -1))
    }
}
