// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import de.froehlichmedia.adaptkey.capitalisation.Abbreviations
import de.froehlichmedia.adaptkey.dictionary.AutoMergeAggressiveness
import de.froehlichmedia.adaptkey.dictionary.AutoSplitMode
import de.froehlichmedia.adaptkey.dictionary.AutocorrectAggressiveness
import de.froehlichmedia.adaptkey.dictionary.LearnedWordExpiryWindow
import de.froehlichmedia.adaptkey.keyboard.ApostropheKeyMode
import de.froehlichmedia.adaptkey.keyboard.BottomInsetMode
import de.froehlichmedia.adaptkey.keyboard.CombinedKeyMode
import de.froehlichmedia.adaptkey.keyboard.KeyProportions
import de.froehlichmedia.adaptkey.keyboard.KeyboardHeightPreset
import de.froehlichmedia.adaptkey.keyboard.SplitMode
import de.froehlichmedia.adaptkey.keyboard.KeyboardLayout
import de.froehlichmedia.adaptkey.suggestion.SuggestionConfig
import de.froehlichmedia.adaptkey.theme.KeyboardSkin
import de.froehlichmedia.adaptkey.language.ForeignWordLevel
import de.froehlichmedia.adaptkey.language.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow

/**
 * Unit tests for the pure settings mapper (C-01 … C-09): validation, clamping and default fallbacks.
 */
class SettingsMapperTest {
    
    @Test
    fun `default raw settings resolve to the spec defaults`() {
        val resolved = SettingsMapper.toAdaptSettings(RawSettings())
        
        assertEquals(KeyProportions.DEFAULT, resolved.keyProportions)
        assertEquals(SuggestionConfig(), resolved.suggestionConfig)
        assertTrue(resolved.showNumberRow)
        assertEquals(KeyboardLayout.DEFAULT_LETTER_HINTS, resolved.letterHints)
        assertEquals(AdaptSettings.DEFAULT_SHIFT_GRACE_WINDOW_MS, resolved.shiftGraceWindowMs)
        assertTrue(resolved.commaLineNotSentenceStart)
        assertTrue(resolved.llmEnabled)
    }
    
    @Test
    fun `the comma-line rule flag passes through (C-10)`() {
        assertFalse(SettingsMapper.toAdaptSettings(RawSettings(commaLineNotSentenceStart = false)).commaLineNotSentenceStart)
    }
    
    @Test
    fun `D-500 autoCapitalisation defaults to on and an explicit value passes through`() {
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings()).autoCapitalisation)
        assertTrue(AdaptSettings().autoCapitalisation)
        assertFalse(SettingsMapper.toAdaptSettings(RawSettings(autoCapitalisation = false)).autoCapitalisation)
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings(autoCapitalisation = true)).autoCapitalisation)
    }
    
    @Test
    fun `apostropheKeyMode defaults to English only at every site`() {
        assertEquals(ApostropheKeyMode.ENGLISH_ONLY, SettingsMapper.toAdaptSettings(RawSettings()).apostropheKeyMode)
        assertEquals(ApostropheKeyMode.ENGLISH_ONLY, AdaptSettings().apostropheKeyMode)
        assertEquals(ApostropheKeyMode.ENGLISH_ONLY, ApostropheKeyMode.DEFAULT)
    }
    
    @Test
    fun `apostropheKeyMode falls back to the legacy D-515 boolean only while no mode is stored`() {
        assertEquals(ApostropheKeyMode.ALL, SettingsMapper.toApostropheKeyMode(RawSettings(legacyShowApostropheKey = true)))
        assertEquals(ApostropheKeyMode.ENGLISH_ONLY, SettingsMapper.toApostropheKeyMode(RawSettings(legacyShowApostropheKey = false)))
        assertEquals(
            ApostropheKeyMode.NEVER,
            SettingsMapper.toApostropheKeyMode(RawSettings(apostropheKeyModeKey = "never", legacyShowApostropheKey = true))
        )
        assertEquals(ApostropheKeyMode.ALL, SettingsMapper.toAdaptSettings(RawSettings(apostropheKeyModeKey = "all")).apostropheKeyMode)
        // A corrupt stored value falls back to the default, not to the legacy boolean.
        assertEquals(
            ApostropheKeyMode.ENGLISH_ONLY,
            SettingsMapper.toApostropheKeyMode(RawSettings(apostropheKeyModeKey = "bogus", legacyShowApostropheKey = true))
        )
    }
    
    @Test
    fun `D-555 showBottomRowEmojiKey defaults to on and an explicit value passes through`() {
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings()).showBottomRowEmojiKey)
        assertTrue(AdaptSettings().showBottomRowEmojiKey)
        assertFalse(SettingsMapper.toAdaptSettings(RawSettings(showBottomRowEmojiKey = false)).showBottomRowEmojiKey)
    }
    
    @Test
    fun `D-686 enterDictation defaults to on and an explicit value passes through`() {
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings()).enterDictation)
        assertTrue(AdaptSettings().enterDictation)
        assertTrue(SettingsStore.DEF_ENTER_DICTATION)
        assertFalse(SettingsMapper.toAdaptSettings(RawSettings(enterDictation = false)).enterDictation)
    }
    
    @Test
    fun `showAltHints defaults to on and an explicit value passes through`() {
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings()).showAltHints)
        assertTrue(AdaptSettings().showAltHints)
        assertTrue(SettingsStore.DEF_ALT_HINTS_VISIBLE)
        assertFalse(SettingsMapper.toAdaptSettings(RawSettings(showAltHints = false)).showAltHints)
    }
    
    @Test
    fun `D-614 altPopupHysteresisDp defaults to 12 and clamps into 4-24`() {
        assertEquals(AdaptSettings.DEFAULT_ALT_POPUP_HYSTERESIS_DP, SettingsMapper.toAdaptSettings(RawSettings()).altPopupHysteresisDp)
        assertEquals(AdaptSettings.DEFAULT_ALT_POPUP_HYSTERESIS_DP, AdaptSettings().altPopupHysteresisDp)
        assertEquals(SettingsMapper.MIN_ALT_POPUP_HYSTERESIS_DP, SettingsMapper.toAdaptSettings(RawSettings(altPopupHysteresisDp = 1)).altPopupHysteresisDp)
        assertEquals(SettingsMapper.MAX_ALT_POPUP_HYSTERESIS_DP, SettingsMapper.toAdaptSettings(RawSettings(altPopupHysteresisDp = 99)).altPopupHysteresisDp)
        assertEquals(18, SettingsMapper.toAdaptSettings(RawSettings(altPopupHysteresisDp = 18)).altPopupHysteresisDp)
    }

    @Test
    fun `D-637 longPressDelayMs defaults to 200 and clamps into the 80-600 ms range`() {
        assertEquals(AdaptSettings.DEFAULT_LONGPRESS_DELAY_MS, SettingsMapper.toAdaptSettings(RawSettings()).longPressDelayMs)
        assertEquals(200L, AdaptSettings().longPressDelayMs)
        assertEquals(SettingsMapper.MIN_LONGPRESS_DELAY_MS, SettingsMapper.toAdaptSettings(RawSettings(longPressDelayMs = 10L)).longPressDelayMs)
        assertEquals(SettingsMapper.MAX_LONGPRESS_DELAY_MS, SettingsMapper.toAdaptSettings(RawSettings(longPressDelayMs = 900L)).longPressDelayMs)
        // the new floor itself passes through, and so does every value stored before the floor moved
        // (an old 150 ms setting loads unchanged - D-637 lowers only the slider's reachable minimum)
        assertEquals(80L, SettingsMapper.toAdaptSettings(RawSettings(longPressDelayMs = 80L)).longPressDelayMs)
        assertEquals(150L, SettingsMapper.toAdaptSettings(RawSettings(longPressDelayMs = 150L)).longPressDelayMs)
    }
    
    @Test
    fun `maxSuggestions is clamped into the recommended range`() {
        assertEquals(SettingsMapper.MIN_MAX_SUGGESTIONS, SettingsMapper.toSuggestionConfig(RawSettings(maxSuggestions = 0)).maxSuggestions)
        assertEquals(SettingsMapper.MAX_MAX_SUGGESTIONS, SettingsMapper.toSuggestionConfig(RawSettings(maxSuggestions = 99)).maxSuggestions)
        assertEquals(7, SettingsMapper.toSuggestionConfig(RawSettings(maxSuggestions = 7)).maxSuggestions)
    }
    
    @Test
    fun `reSortDelay is clamped into the spec range`() {
        assertEquals(SettingsMapper.MIN_RESORT_DELAY_MS, SettingsMapper.toSuggestionConfig(RawSettings(reSortDelayMs = -50L)).reSortDelayMs)
        assertEquals(SettingsMapper.MAX_RESORT_DELAY_MS, SettingsMapper.toSuggestionConfig(RawSettings(reSortDelayMs = 5_000L)).reSortDelayMs)
        assertEquals(250L, SettingsMapper.toSuggestionConfig(RawSettings(reSortDelayMs = 250L)).reSortDelayMs)
    }
    
    @Test
    fun `highlight flag and colour pass through unchanged`() {
        val config = SettingsMapper.toSuggestionConfig(RawSettings(highlightEnabled = true, highlightColor = 0x12345678))
        assertTrue(config.highlightEnabled)
        assertEquals(0x12345678, config.highlightColor)
    }

    @Test
    fun `D-618 showVerbatimChip passes through unchanged and defaults to on`() {
        assertTrue(SettingsMapper.toSuggestionConfig(RawSettings(showVerbatimChip = true)).showVerbatimChip)
        assertFalse(SettingsMapper.toSuggestionConfig(RawSettings(showVerbatimChip = false)).showVerbatimChip)
        assertTrue(SettingsMapper.toSuggestionConfig(RawSettings()).showVerbatimChip)
    }
    
    @Test
    fun `D-682 showEmojiChips passes through unchanged and defaults to on`() {
        assertTrue(SettingsMapper.toSuggestionConfig(RawSettings()).showEmojiChips)
        assertFalse(SettingsMapper.toSuggestionConfig(RawSettings(showEmojiChips = false)).showEmojiChips)
    }
    
    @Test
    fun `D-55 extra row spacing is clamped into the 0-25 range`() {
        val low = SettingsMapper.toAdaptSettings(RawSettings(extraSpaceBelowNumberRowDp = -5, extraSpaceAboveSpaceRowDp = -1))
        assertEquals(SettingsMapper.MIN_EXTRA_SPACING_DP, low.extraSpaceBelowNumberRowDp)
        assertEquals(SettingsMapper.MIN_EXTRA_SPACING_DP, low.extraSpaceAboveSpaceRowDp)
        val high = SettingsMapper.toAdaptSettings(RawSettings(extraSpaceBelowNumberRowDp = 99, extraSpaceAboveSpaceRowDp = 40))
        assertEquals(SettingsMapper.MAX_EXTRA_SPACING_DP, high.extraSpaceBelowNumberRowDp)
        assertEquals(SettingsMapper.MAX_EXTRA_SPACING_DP, high.extraSpaceAboveSpaceRowDp)
        val ok = SettingsMapper.toAdaptSettings(RawSettings(extraSpaceBelowNumberRowDp = 12, extraSpaceAboveSpaceRowDp = 3))
        assertEquals(12, ok.extraSpaceBelowNumberRowDp)
        assertEquals(3, ok.extraSpaceAboveSpaceRowDp)
    }
    
    @Test
    fun `D-507 combinedKeyMode resolves the stored key, defaulting to the symbol toggle`() {
        assertEquals(CombinedKeyMode.SYMBOL, SettingsMapper.toAdaptSettings(RawSettings()).combinedKeyMode)
        assertEquals(
            CombinedKeyMode.OFF,
            SettingsMapper.toAdaptSettings(RawSettings(combinedKeyModeKey = "off")).combinedKeyMode
        )
        assertEquals(
            CombinedKeyMode.EMOJI,
            SettingsMapper.toAdaptSettings(RawSettings(combinedKeyModeKey = "emoji")).combinedKeyMode
        )
        assertEquals(
            CombinedKeyMode.SYMBOL,
            SettingsMapper.toAdaptSettings(RawSettings(combinedKeyModeKey = "  SYMBOL ")).combinedKeyMode
        )
        assertEquals(
            CombinedKeyMode.SYMBOL,
            SettingsMapper.toAdaptSettings(RawSettings(combinedKeyModeKey = "garbage")).combinedKeyMode
        )
    }
    
    @Test
    fun `D-507 the stored combined-key value wins over D-59's legacy boolean`() {
        // A stored D-507 value is authoritative; the legacy boolean is only consulted while the new
        // preference has never been written (the one-time migration).
        assertEquals(
            CombinedKeyMode.EMOJI,
            SettingsMapper.toAdaptSettings(RawSettings(combinedKeyModeKey = "emoji", symbolKeyEnabled = true)).combinedKeyMode
        )
    }
    
    @Test
    fun `D-507 the legacy D-59 boolean maps losslessly while the new key is unset`() {
        // true = the ?123 toggle (also a fresh install's default), false = hidden.
        assertEquals(
            CombinedKeyMode.SYMBOL,
            SettingsMapper.toAdaptSettings(RawSettings(symbolKeyEnabled = true)).combinedKeyMode
        )
        assertEquals(
            CombinedKeyMode.OFF,
            SettingsMapper.toAdaptSettings(RawSettings(symbolKeyEnabled = false)).combinedKeyMode
        )
    }
    
    @Test
    fun `D-139 diagnosticLogEnabled flag passes through unchanged, defaulting to off`() {
        assertFalse(SettingsMapper.toAdaptSettings(RawSettings()).diagnosticLogEnabled)
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings(diagnosticLogEnabled = true)).diagnosticLogEnabled)
    }
    
    @Test
    fun `D-675 diagnosticLogIncognitoLogging flag passes through unchanged, defaulting to off`() {
        assertFalse(SettingsMapper.toAdaptSettings(RawSettings()).diagnosticLogIncognitoLogging)
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings(diagnosticLogIncognitoLogging = true)).diagnosticLogIncognitoLogging)
    }
    
    @Test
    fun `D-190-D-224 saveCredentials flag passes through unchanged, defaulting to on`() {
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings()).saveCredentials)
        assertFalse(SettingsMapper.toAdaptSettings(RawSettings(saveCredentials = false)).saveCredentials)
    }
    
    @Test
    fun `D-191 contactsSuggestionsEnabled flag passes through unchanged, defaulting to off`() {
        assertFalse(SettingsMapper.toAdaptSettings(RawSettings()).contactsSuggestionsEnabled)
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings(contactsSuggestionsEnabled = true)).contactsSuggestionsEnabled)
    }
    
    @Test
    fun `contactNamesEnabled flag passes through unchanged, defaulting to off`() {
        assertFalse(SettingsMapper.toAdaptSettings(RawSettings()).contactNamesEnabled)
        assertFalse(AdaptSettings.DEFAULT.contactNamesEnabled)
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings(contactNamesEnabled = true)).contactNamesEnabled)
    }
    
    @Test
    fun `D-234 D-407 autocorrectEnabled is derived from the merged C-22 value, defaulting to on`() {
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings()).autocorrectEnabled)
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings(autocorrectAggressivenessKey = "aggressive")).autocorrectEnabled)
        assertFalse(SettingsMapper.toAdaptSettings(RawSettings(autocorrectAggressivenessKey = "off")).autocorrectEnabled)
        assertFalse(SettingsMapper.toAdaptSettings(RawSettings(autocorrectAggressivenessKey = "  OFF ")).autocorrectEnabled)
    }
    
    @Test
    fun `D-407 autocorrectAggressiveness still resolves to a real level when the merged value is off`() {
        // "off" only ever disables autocorrectEnabled - suggestion ranking must still use a sensible,
        // real confidence level (falls back to AutocorrectAggressiveness.DEFAULT, same as any other
        // unrecognised key), not something that would starve every suggestion.
        assertEquals(
            AutocorrectAggressiveness.DEFAULT,
            SettingsMapper.toAdaptSettings(RawSettings(autocorrectAggressivenessKey = "off")).autocorrectAggressiveness
        )
    }
    
    @Test
    fun `D-348 doubleTapBackspaceUndo flag passes through unchanged, defaulting to on (D-490)`() {
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings()).doubleTapBackspaceUndo)
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings(doubleTapBackspaceUndo = true)).doubleTapBackspaceUndo)
        assertFalse(SettingsMapper.toAdaptSettings(RawSettings(doubleTapBackspaceUndo = false)).doubleTapBackspaceUndo)
        assertTrue(AdaptSettings().doubleTapBackspaceUndo)
    }
    
    @Test
    fun `D-474 touchLearningEnabled flag passes through unchanged, defaulting to on`() {
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings()).touchLearningEnabled)
        assertFalse(SettingsMapper.toAdaptSettings(RawSettings(touchLearningEnabled = false)).touchLearningEnabled)
    }
    
    @Test
    fun `D-486 bottomInsetMode resolves the stored key, defaulting to automatic`() {
        assertEquals(BottomInsetMode.AUTO, SettingsMapper.toAdaptSettings(RawSettings()).bottomInsetMode)
        assertEquals(
            BottomInsetMode.NONE,
            SettingsMapper.toAdaptSettings(RawSettings(bottomInsetModeKey = "none")).bottomInsetMode
        )
        assertEquals(
            BottomInsetMode.AUTO,
            SettingsMapper.toAdaptSettings(RawSettings(bottomInsetModeKey = "garbage")).bottomInsetMode
        )
    }
    
    @Test
    fun `keyboardSkin resolves the stored key, defaulting to original`() {
        assertEquals(KeyboardSkin.ORIGINAL, SettingsMapper.toAdaptSettings(RawSettings()).keyboardSkin)
        assertEquals(KeyboardSkin.ORIGINAL, AdaptSettings().keyboardSkin)
        for (skin in KeyboardSkin.entries) {
            assertEquals(skin, SettingsMapper.toAdaptSettings(RawSettings(keyboardSkinKey = skin.key)).keyboardSkin)
        }
        assertEquals(KeyboardSkin.ORIGINAL, SettingsMapper.toAdaptSettings(RawSettings(keyboardSkinKey = "garbage")).keyboardSkin)
    }
    
    @Test
    fun `D-681 keyboardHeight resolves the stored key, defaulting to Normal`() {
        assertEquals(KeyboardHeightPreset.NORMAL, SettingsMapper.toAdaptSettings(RawSettings()).keyboardHeight)
        assertEquals(KeyboardHeightPreset.NORMAL, AdaptSettings().keyboardHeight)
        for (preset in KeyboardHeightPreset.entries) {
            assertEquals(preset, SettingsMapper.toAdaptSettings(RawSettings(keyboardHeightKey = preset.key)).keyboardHeight)
        }
        assertEquals(KeyboardHeightPreset.NORMAL, SettingsMapper.toAdaptSettings(RawSettings(keyboardHeightKey = "garbage")).keyboardHeight)
    }
    
    @Test
    fun `D-716 splitMode resolves the stored key, defaulting to automatic`() {
        assertEquals(SplitMode.AUTOMATIC, SettingsMapper.toAdaptSettings(RawSettings()).splitMode)
        assertEquals(SplitMode.AUTOMATIC, AdaptSettings().splitMode)
        for (mode in SplitMode.entries) {
            assertEquals(mode, SettingsMapper.toAdaptSettings(RawSettings(splitModeKey = mode.key)).splitMode)
        }
    }
    
    @Test
    fun `D-361 backspaceStickyEnabled flag passes through unchanged, defaulting to on`() {
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings()).backspaceStickyEnabled)
        assertFalse(SettingsMapper.toAdaptSettings(RawSettings(backspaceStickyEnabled = false)).backspaceStickyEnabled)
    }
    
    @Test
    fun `D-19 surfaceSwipeEnabled flag passes through unchanged, defaulting to on`() {
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings()).surfaceSwipeEnabled)
        assertFalse(SettingsMapper.toAdaptSettings(RawSettings(surfaceSwipeEnabled = false)).surfaceSwipeEnabled)
    }
    
    @Test
    fun `D-615 layoutFollowsExplicitLanguageSwitch flag passes through unchanged, defaulting to on`() {
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings()).layoutFollowsExplicitLanguageSwitch)
        assertFalse(SettingsMapper.toAdaptSettings(RawSettings(layoutFollowsExplicitLanguageSwitch = false)).layoutFollowsExplicitLanguageSwitch)
    }
    
    @Test
    fun `G-03 swipeDownDismissEnabled flag passes through unchanged, defaulting to on`() {
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings()).swipeDownDismissEnabled)
        assertFalse(SettingsMapper.toAdaptSettings(RawSettings(swipeDownDismissEnabled = false)).swipeDownDismissEnabled)
    }
    
    @Test
    fun `D-516 glideTypingEnabled flag passes through unchanged, defaulting to off`() {
        assertFalse(SettingsMapper.toAdaptSettings(RawSettings()).glideTypingEnabled)
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings(glideTypingEnabled = true)).glideTypingEnabled)
    }
    
    @Test
    fun `D-352 autoSplitMode resolves from the stored key, defaulting to AUTOMATIC`() {
        assertEquals(AutoSplitMode.AUTOMATIC, SettingsMapper.toAdaptSettings(RawSettings()).autoSplitMode)
        assertEquals(
            AutoSplitMode.CHIP_ONLY,
            SettingsMapper.toAdaptSettings(RawSettings(autoSplitModeKey = "chip_only")).autoSplitMode
        )
        assertEquals(AutoSplitMode.OFF, SettingsMapper.toAutoSplitMode(RawSettings(autoSplitModeKey = "off")))
    }
    
    @Test
    fun `D-352 an unknown autoSplitMode key falls back to the default`() {
        assertEquals(AutoSplitMode.DEFAULT, SettingsMapper.toAutoSplitMode(RawSettings(autoSplitModeKey = "bogus")))
    }
    
    @Test
    fun `D-353 autocorrectAggressiveness resolves from the stored key, defaulting to MEDIUM`() {
        assertEquals(AutocorrectAggressiveness.MEDIUM, SettingsMapper.toAdaptSettings(RawSettings()).autocorrectAggressiveness)
        assertEquals(
            AutocorrectAggressiveness.CAUTIOUS,
            SettingsMapper.toAdaptSettings(RawSettings(autocorrectAggressivenessKey = "cautious")).autocorrectAggressiveness
        )
        assertEquals(
            AutocorrectAggressiveness.AGGRESSIVE,
            SettingsMapper.toAutocorrectAggressiveness(RawSettings(autocorrectAggressivenessKey = "aggressive"))
        )
    }
    
    @Test
    fun `D-353 an unknown autocorrectAggressiveness key falls back to the default`() {
        assertEquals(
            AutocorrectAggressiveness.DEFAULT,
            SettingsMapper.toAutocorrectAggressiveness(RawSettings(autocorrectAggressivenessKey = "bogus"))
        )
    }
    
    @Test
    fun `D-391 autoMergeEnabled defaults to off, unlike the fail-open C-22 autocorrectEnabled`() {
        assertFalse(SettingsMapper.toAdaptSettings(RawSettings()).autoMergeEnabled)
        assertFalse(SettingsMapper.toAdaptSettings(RawSettings(autoMergeAggressivenessKey = "off")).autoMergeEnabled)
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings(autoMergeAggressivenessKey = "cautious")).autoMergeEnabled)
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings(autoMergeAggressivenessKey = "  AGGRESSIVE ")).autoMergeEnabled)
    }
    
    @Test
    fun `D-391 autoMergeAggressiveness resolves from the stored key, defaulting to MEDIUM`() {
        assertEquals(AutoMergeAggressiveness.MEDIUM, SettingsMapper.toAdaptSettings(RawSettings()).autoMergeAggressiveness)
        assertEquals(
            AutoMergeAggressiveness.CAUTIOUS,
            SettingsMapper.toAdaptSettings(RawSettings(autoMergeAggressivenessKey = "cautious")).autoMergeAggressiveness
        )
        assertEquals(
            AutoMergeAggressiveness.AGGRESSIVE,
            SettingsMapper.toAutoMergeAggressiveness(RawSettings(autoMergeAggressivenessKey = "aggressive"))
        )
    }
    
    @Test
    fun `D-391 an unknown autoMergeAggressiveness key falls back to the default`() {
        assertEquals(
            AutoMergeAggressiveness.DEFAULT,
            SettingsMapper.toAutoMergeAggressiveness(RawSettings(autoMergeAggressivenessKey = "bogus"))
        )
    }
    
    @Test
    fun `D-684 a missing or unknown level leaves foreign words as they were before the setting existed`() {
        assertEquals(ForeignWordLevel.ACCEPT, SettingsMapper.toAdaptSettings(RawSettings()).foreignWordLevel)
        assertEquals(ForeignWordLevel.ACCEPT, SettingsMapper.toAdaptSettings(RawSettings(foreignWordLevelKey = "?")).foreignWordLevel)
        assertEquals(ForeignWordLevel.CORRECT, SettingsMapper.toAdaptSettings(RawSettings(foreignWordLevelKey = "correct")).foreignWordLevel)
        assertEquals(ForeignWordLevel.SUGGEST, SettingsMapper.toAdaptSettings(RawSettings(foreignWordLevelKey = "suggest")).foreignWordLevel)
        assertEquals(null, SettingsMapper.toAdaptSettings(RawSettings()).secondLanguage)
        assertEquals(Language.FRENCH, SettingsMapper.toAdaptSettings(RawSettings(secondLanguageCode = "fr")).secondLanguage)
    }
    
    @Test
    fun `D-398 sustainedLanguageSwitchThreshold defaults to 5 and is clamped into the 0-8 range`() {
        assertEquals(
            AdaptSettings.DEFAULT_SUSTAINED_LANGUAGE_SWITCH_THRESHOLD,
            SettingsMapper.toAdaptSettings(RawSettings()).sustainedLanguageSwitchThreshold
        )
        assertEquals(
            SettingsMapper.MIN_SUSTAINED_LANGUAGE_SWITCH_THRESHOLD,
            SettingsMapper.toAdaptSettings(RawSettings(sustainedLanguageSwitchThreshold = -3)).sustainedLanguageSwitchThreshold
        )
        assertEquals(
            SettingsMapper.MAX_SUSTAINED_LANGUAGE_SWITCH_THRESHOLD,
            SettingsMapper.toAdaptSettings(RawSettings(sustainedLanguageSwitchThreshold = 99)).sustainedLanguageSwitchThreshold
        )
        assertEquals(0, SettingsMapper.toAdaptSettings(RawSettings(sustainedLanguageSwitchThreshold = 0)).sustainedLanguageSwitchThreshold)
        assertEquals(3, SettingsMapper.toAdaptSettings(RawSettings(sustainedLanguageSwitchThreshold = 3)).sustainedLanguageSwitchThreshold)
    }
    
    @Test
    fun `D-389 learnedWordExpiryWindow resolves from the stored key, defaulting to NEVER`() {
        assertEquals(LearnedWordExpiryWindow.NEVER, SettingsMapper.toAdaptSettings(RawSettings()).learnedWordExpiryWindow)
        assertEquals(
            LearnedWordExpiryWindow.EARLY,
            SettingsMapper.toAdaptSettings(RawSettings(learnedWordExpiryWindowKey = "early")).learnedWordExpiryWindow
        )
        assertEquals(
            LearnedWordExpiryWindow.LATE,
            SettingsMapper.toLearnedWordExpiryWindow(RawSettings(learnedWordExpiryWindowKey = "late"))
        )
    }
    
    @Test
    fun `D-389 an unknown learnedWordExpiryWindow key falls back to the default`() {
        assertEquals(
            LearnedWordExpiryWindow.DEFAULT,
            SettingsMapper.toLearnedWordExpiryWindow(RawSettings(learnedWordExpiryWindowKey = "bogus"))
        )
    }
    
    
    @Test
    fun `shiftGraceWindow is clamped into the spec range`() {
        assertEquals(SettingsMapper.MIN_SHIFT_GRACE_MS, SettingsMapper.shiftGraceWindowMs(RawSettings(shiftGraceWindowMs = -1L)))
        assertEquals(SettingsMapper.MAX_SHIFT_GRACE_MS, SettingsMapper.shiftGraceWindowMs(RawSettings(shiftGraceWindowMs = 9_000L)))
        assertEquals(120L, SettingsMapper.shiftGraceWindowMs(RawSettings(shiftGraceWindowMs = 120L)))
    }
    
    @Test
    fun `G-05 doubleTapDelay is clamped into the 200-800 range`() {
        assertEquals(SettingsMapper.MIN_DOUBLE_TAP_DELAY_MS, SettingsMapper.toAdaptSettings(RawSettings(doubleTapDelayMs = 50L)).doubleTapDelayMs)
        assertEquals(SettingsMapper.MAX_DOUBLE_TAP_DELAY_MS, SettingsMapper.toAdaptSettings(RawSettings(doubleTapDelayMs = 9_000L)).doubleTapDelayMs)
        assertEquals(AdaptSettings.DEFAULT_DOUBLE_TAP_DELAY_MS, SettingsMapper.toAdaptSettings(RawSettings()).doubleTapDelayMs)
        assertEquals(350L, SettingsMapper.toAdaptSettings(RawSettings(doubleTapDelayMs = 350L)).doubleTapDelayMs)
    }
    
    @Test
    fun `D-508 spaceSwipeScalePercent is clamped into the 80-160 percent range`() {
        assertEquals(
            SettingsMapper.MIN_SWIPE_SCALE_PERCENT,
            SettingsMapper.toAdaptSettings(RawSettings(spaceSwipeScalePercent = 10)).spaceSwipeScalePercent
        )
        assertEquals(
            SettingsMapper.MAX_SWIPE_SCALE_PERCENT,
            SettingsMapper.toAdaptSettings(RawSettings(spaceSwipeScalePercent = 500)).spaceSwipeScalePercent
        )
        assertEquals(
            AdaptSettings.DEFAULT_SPACE_SWIPE_SCALE,
            SettingsMapper.toAdaptSettings(RawSettings()).spaceSwipeScalePercent
        )
        assertEquals(
            120,
            SettingsMapper.toAdaptSettings(RawSettings(spaceSwipeScalePercent = 120)).spaceSwipeScalePercent
        )
    }
    
    @Test
    fun `D-508 fieldSwipeScalePercent is clamped into the 80-160 percent range`() {
        assertEquals(
            SettingsMapper.MIN_SWIPE_SCALE_PERCENT,
            SettingsMapper.toAdaptSettings(RawSettings(fieldSwipeScalePercent = 10)).fieldSwipeScalePercent
        )
        assertEquals(
            SettingsMapper.MAX_SWIPE_SCALE_PERCENT,
            SettingsMapper.toAdaptSettings(RawSettings(fieldSwipeScalePercent = 500)).fieldSwipeScalePercent
        )
        assertEquals(
            AdaptSettings.DEFAULT_FIELD_SWIPE_SCALE,
            SettingsMapper.toAdaptSettings(RawSettings()).fieldSwipeScalePercent
        )
        assertEquals(
            90,
            SettingsMapper.toAdaptSettings(RawSettings(fieldSwipeScalePercent = 90)).fieldSwipeScalePercent
        )
    }
    
    @Test
    fun `D-508 backspaceRepeatInitialDelay is clamped into the 200-800 ms range`() {
        assertEquals(
            SettingsMapper.MIN_BACKSPACE_REPEAT_INITIAL_DELAY_MS,
            SettingsMapper.toAdaptSettings(RawSettings(backspaceRepeatInitialDelayMs = 50L)).backspaceRepeatInitialDelayMs
        )
        assertEquals(
            SettingsMapper.MAX_BACKSPACE_REPEAT_INITIAL_DELAY_MS,
            SettingsMapper.toAdaptSettings(RawSettings(backspaceRepeatInitialDelayMs = 9_000L)).backspaceRepeatInitialDelayMs
        )
        assertEquals(
            AdaptSettings.DEFAULT_BACKSPACE_REPEAT_INITIAL_DELAY_MS,
            SettingsMapper.toAdaptSettings(RawSettings()).backspaceRepeatInitialDelayMs
        )
        assertEquals(
            600L,
            SettingsMapper.toAdaptSettings(RawSettings(backspaceRepeatInitialDelayMs = 600L)).backspaceRepeatInitialDelayMs
        )
    }
    
    @Test
    fun `backspace repeat speed defaults to 100 percent and accepts only the selectable steps`() {
        assertEquals(100, AdaptSettings.DEFAULT_BACKSPACE_REPEAT_SPEED_PERCENT)
        assertEquals(100, SettingsMapper.toAdaptSettings(RawSettings()).backspaceRepeatSpeedPercent)
        assertEquals(100, AdaptSettings.DEFAULT.backspaceRepeatSpeedPercent)
        assertEquals(200, SettingsMapper.toAdaptSettings(RawSettings(backspaceRepeatSpeedKey = "200")).backspaceRepeatSpeedPercent)
        assertEquals(100, SettingsMapper.toAdaptSettings(RawSettings(backspaceRepeatSpeedKey = "5")).backspaceRepeatSpeedPercent)
        assertEquals(100, SettingsMapper.toAdaptSettings(RawSettings(backspaceRepeatSpeedKey = "900")).backspaceRepeatSpeedPercent)
        assertEquals(100, SettingsMapper.toAdaptSettings(RawSettings(backspaceRepeatSpeedKey = "garbage")).backspaceRepeatSpeedPercent)
    }
    
    @Test
    fun `G-06 capsLockHapticsEnabled defaults on and passes through`() {
        assertTrue(SettingsMapper.toAdaptSettings(RawSettings()).capsLockHapticsEnabled)
        assertFalse(SettingsMapper.toAdaptSettings(RawSettings(capsLockHapticsEnabled = false)).capsLockHapticsEnabled)
    }
    
    @Test
    fun `out-of-range weights are clamped and never violate the KeyProportions contract`() {
        val raw = RawSettings(
            commaWeight = -3f,
            periodWeight = 0f,
            backspaceExtra = 9f
        )
        val proportions = assertDoesNotThrow { SettingsMapper.toKeyProportions(raw) }
        
        assertEquals(SettingsMapper.MIN_PUNCT_WEIGHT, proportions.commaWeight)
        assertEquals(SettingsMapper.MIN_PUNCT_WEIGHT, proportions.periodWeight)
        assertEquals(SettingsMapper.MAX_BACKSPACE_EXTRA, proportions.backspaceExtra)
        // D-638: there is no space weight to pin here anymore - RawSettings has no such field, so
        // this very construction is the compile-time proof that the mapper never feeds one.
    }
    
    @Test
    fun `in-range weights pass through unchanged`() {
        val raw = RawSettings(commaWeight = 1.2f, periodWeight = 1.6f, backspaceExtra = 0.2f)
        val proportions = SettingsMapper.toKeyProportions(raw)
        
        assertEquals(1.2f, proportions.commaWeight)
        assertEquals(1.6f, proportions.periodWeight)
        assertEquals(0.2f, proportions.backspaceExtra)
    }
    
    @Test
    fun `an empty hint map falls back to the default mapping`() {
        val resolved = SettingsMapper.toAdaptSettings(RawSettings(letterHints = emptyMap()))
        assertEquals(KeyboardLayout.DEFAULT_LETTER_HINTS, resolved.letterHints)
    }
    
    @Test
    fun `a custom hint map is preserved`() {
        val custom = mapOf('q' to "!", 'e' to "?")
        val resolved = SettingsMapper.toAdaptSettings(RawSettings(letterHints = custom))
        assertEquals(custom, resolved.letterHints)
    }
    
    @Test
    fun `D-434 an empty abbreviation set falls back to the default GERMAN set`() {
        val resolved = SettingsMapper.toAdaptSettings(RawSettings(abbreviations = emptySet()))
        assertEquals(Abbreviations.GERMAN, resolved.abbreviations)
    }
    
    @Test
    fun `D-434 a custom abbreviation set is preserved`() {
        val custom = setOf("etc.", "vs.")
        val resolved = SettingsMapper.toAdaptSettings(RawSettings(abbreviations = custom))
        assertEquals(custom, resolved.abbreviations)
    }
    
    @Test
    fun `number row toggle passes through`() {
        val resolved = SettingsMapper.toAdaptSettings(RawSettings(showNumberRow = false))
        assertFalse(resolved.showNumberRow)
    }
    
    @Test
    fun `the feedback toggles default off and pass through when set (D-05, D-06)`() {
        val defaults = SettingsMapper.toAdaptSettings(RawSettings())
        assertFalse(defaults.keySoundEnabled)
        assertFalse(defaults.keyHapticsEnabled)
        
        val enabled = SettingsMapper.toAdaptSettings(RawSettings(keySoundEnabled = true, keyHapticsEnabled = true))
        assertTrue(enabled.keySoundEnabled)
        assertTrue(enabled.keyHapticsEnabled)
    }
}
