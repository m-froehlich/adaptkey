// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.theme

import de.froehlichmedia.adaptkey.keyboard.KeyCode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Pure tests for the skin model: key styling roles and the Gboard palettes. */
class SkinTest {
    
    private val base = Skin(
        keyboardBackground = 0xFFD2D5DA.toInt(), keyBackground = 1, modifierKeyBackground = 2, switchKeyBackground = 2,
        accentKeyBackground = 2, keyPressedBackground = 3, keyText = 4, switchKeyText = 4, accentKeyText = 4, keyHint = 5,
        capsLockBorder = 6, keyBorder = 7, keyBorderWidthDp = 0f, keyShadow = 7, keyShadowDp = 0f, keyCornerRadiusDp = 6f,
        keyInsetHorizontalDp = 0f, keyInsetVerticalDp = 0f, pillSwitchAndAccentKeys = false, punctuationAsModifier = false,
        spaceAndEmojiAsLetter = false, labelWeight = 400, popupBackground = 1, popupSelected = 3, popupBorder = 7,
        cursorAccent = 8, glideTrail = 5, spaceUpdateBackground = 9, spaceUpdateText = 10, spaceInstalledFlash = 11,
        touchModelFill = 12, touchModelStroke = 13, touchModelDot = 14, barBackground = 15, barText = 16,
        barVerbatimText = 17, barLearnedText = 18, barQueryText = 19, barLoadingText = 20, barConfirmText = 21,
        barTier3Text = 31, featureTipText = 22, featureTipBackground = 23, trashBackground = 24, trashText = 25, forgetBackground = 26,
        forgetText = 27, barButtonBackground = 2, extraRowBackground = 28, extraRowButton = 2, extraRowButtonActive = 3,
        extraRowButtonText = 4, buttonCornerRadiusDp = 8f, emojiPanelBackground = 28, emojiTabText = 4,
        emojiFramedTabFill = 2, emojiFramedTabStroke = 5
    )
    
    @Test
    fun `original styling keeps the letter versus special split`() {
        assertEquals(KeyStyle.LETTER, base.styleFor(KeyCode.CHAR, 'a', true))
        assertEquals(KeyStyle.LETTER, base.styleFor(KeyCode.CHAR, ',', true))
        assertEquals(KeyStyle.LETTER, base.styleFor(KeyCode.TEXT, null, false))
        assertEquals(KeyStyle.MODIFIER, base.styleFor(KeyCode.SPACE, null, true))
        assertEquals(KeyStyle.MODIFIER, base.styleFor(KeyCode.SHIFT, null, true))
        // Enter and the switch keys get their own roles, but the original skin paints them with the special colour.
        assertEquals(KeyStyle.ACCENT, base.styleFor(KeyCode.ENTER, null, true))
        assertEquals(KeyStyle.SWITCH, base.styleFor(KeyCode.SYMBOL, null, true))
        assertEquals(base.modifierKeyBackground, base.accentKeyBackground)
        assertEquals(base.modifierKeyBackground, base.switchKeyBackground)
    }
    
    @Test
    fun `gboard styling tints punctuation and keeps space and emoji white`() {
        val gboard = Skin.gboard(base, dark = false)
        assertEquals(KeyStyle.MODIFIER, gboard.styleFor(KeyCode.CHAR, ',', true))
        assertEquals(KeyStyle.MODIFIER, gboard.styleFor(KeyCode.CHAR, '.', true))
        assertEquals(KeyStyle.LETTER, gboard.styleFor(KeyCode.CHAR, 'q', true))
        assertEquals(KeyStyle.LETTER, gboard.styleFor(KeyCode.SPACE, null, true))
        assertEquals(KeyStyle.LETTER, gboard.styleFor(KeyCode.EMOJI, null, true))
        assertEquals(KeyStyle.MODIFIER, gboard.styleFor(KeyCode.DELETE, null, true))
        assertTrue(gboard.pillSwitchAndAccentKeys)
        // Off the letters page, '.' and ',' stay plain keys among the digits and symbols.
        assertEquals(KeyStyle.LETTER, gboard.styleFor(KeyCode.CHAR, '.', true, lettersSurface = false))
        assertEquals(KeyStyle.LETTER, gboard.styleFor(KeyCode.CHAR, ',', true, lettersSurface = false))
        assertEquals(KeyStyle.ACCENT, gboard.styleFor(KeyCode.ENTER, null, true, lettersSurface = false))
    }
    
    @Test
    fun `gboard keeps the base semantic colours and differs between light and dark`() {
        val light = Skin.gboard(base, dark = false)
        val dark = Skin.gboard(base, dark = true)
        assertEquals(base.barVerbatimText, light.barVerbatimText)
        // D-648: the amber origin tint is a semantic bar colour - the gboard skin inherits it too.
        assertEquals(base.barTier3Text, light.barTier3Text)
        assertEquals(base.touchModelDot, dark.touchModelDot)
        assertEquals(0xFFF1F0F7.toInt(), light.keyboardBackground)
        assertEquals(0xFF1A1B20.toInt(), dark.keyboardBackground)
        assertTrue(light.isLight)
        assertFalse(dark.isLight)
    }
    
    @Test
    fun `fromKey maps stored values and falls back to original`() {
        assertEquals(KeyboardSkin.GBOARD, KeyboardSkin.fromKey("gboard"))
        assertEquals(KeyboardSkin.ORIGINAL, KeyboardSkin.fromKey("original"))
        assertEquals(KeyboardSkin.ORIGINAL, KeyboardSkin.fromKey(null))
        // Pre-rename or removed values fall back to the default.
        assertEquals(KeyboardSkin.ORIGINAL, KeyboardSkin.fromKey("neon"))
        assertEquals(KeyboardSkin.ORIGINAL, KeyboardSkin.fromKey(" GBOARD_LIGHT "))
        assertEquals(KeyboardSkin.ORIGINAL, KeyboardSkin.fromKey("classic"))
    }
}
