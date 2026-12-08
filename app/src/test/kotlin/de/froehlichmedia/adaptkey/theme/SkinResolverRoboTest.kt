// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.theme

import android.content.Context
import androidx.core.content.ContextCompat
import de.froehlichmedia.adaptkey.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Skin resolution against the real colour resources, in day and night configurations. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SkinResolverRoboTest {
    
    private fun color(context: Context, id: Int) = ContextCompat.getColor(context, id)
    
    private fun assertClassicMatchesResources(context: Context) {
        val skin = SkinResolver.resolve(KeyboardSkin.CLASSIC, context)
        assertEquals(color(context, R.color.keyboard_background), skin.keyboardBackground)
        assertEquals(color(context, R.color.key_background), skin.keyBackground)
        assertEquals(color(context, R.color.key_background_special), skin.modifierKeyBackground)
        assertEquals(color(context, R.color.key_background_special), skin.switchKeyBackground)
        assertEquals(color(context, R.color.key_background_special), skin.accentKeyBackground)
        assertEquals(color(context, R.color.key_background_pressed), skin.keyPressedBackground)
        assertEquals(color(context, R.color.key_text), skin.keyText)
        assertEquals(color(context, R.color.key_text), skin.accentKeyText)
        assertEquals(color(context, R.color.key_hint), skin.keyHint)
        assertEquals(color(context, R.color.caps_lock_border), skin.capsLockBorder)
        assertEquals(color(context, R.color.suggestion_divider), skin.popupBorder)
        assertEquals(color(context, R.color.suggestion_bar_background), skin.barBackground)
        assertEquals(color(context, R.color.suggestion_text), skin.barText)
        assertEquals(color(context, R.color.suggestion_verbatim_text), skin.barVerbatimText)
        assertEquals(color(context, R.color.link_text), skin.cursorAccent)
        assertEquals(color(context, R.color.key_text), skin.switchKeyText)
        assertEquals(color(context, R.color.suggestion_divider), skin.keyBorder)
        assertEquals(color(context, R.color.suggestion_divider), skin.keyShadow)
        assertEquals(color(context, R.color.key_background), skin.popupBackground)
        assertEquals(color(context, R.color.key_background_pressed), skin.popupSelected)
        assertEquals(color(context, R.color.key_hint), skin.glideTrail)
        assertEquals(color(context, R.color.space_update_background), skin.spaceUpdateBackground)
        assertEquals(color(context, R.color.space_update_text), skin.spaceUpdateText)
        assertEquals(color(context, R.color.space_installed_flash), skin.spaceInstalledFlash)
        assertEquals(color(context, R.color.touch_model_fill), skin.touchModelFill)
        assertEquals(color(context, R.color.touch_model_stroke), skin.touchModelStroke)
        assertEquals(color(context, R.color.touch_model_dot), skin.touchModelDot)
        assertEquals(color(context, R.color.suggestion_learned_text), skin.barLearnedText)
        assertEquals(color(context, R.color.suggestion_search_query_text), skin.barQueryText)
        assertEquals(color(context, R.color.suggestion_loading_text), skin.barLoadingText)
        assertEquals(color(context, R.color.suggestion_blacklist_confirm_text), skin.barConfirmText)
        assertEquals(color(context, R.color.suggestion_feature_tip_text), skin.featureTipText)
        assertEquals(color(context, R.color.suggestion_feature_tip_background), skin.featureTipBackground)
        assertEquals(color(context, R.color.suggestion_trash_background), skin.trashBackground)
        assertEquals(color(context, R.color.suggestion_trash_text), skin.trashText)
        assertEquals(color(context, R.color.suggestion_forget_background), skin.forgetBackground)
        assertEquals(color(context, R.color.suggestion_forget_text), skin.forgetText)
        assertEquals(color(context, R.color.key_background_special), skin.barButtonBackground)
        assertEquals(color(context, R.color.keyboard_background), skin.extraRowBackground)
        assertEquals(color(context, R.color.key_background_special), skin.extraRowButton)
        assertEquals(color(context, R.color.key_background_pressed), skin.extraRowButtonActive)
        assertEquals(color(context, R.color.key_text), skin.extraRowButtonText)
        assertEquals(color(context, R.color.keyboard_background), skin.emojiPanelBackground)
        assertEquals(color(context, R.color.key_text), skin.emojiTabText)
        assertEquals(color(context, R.color.key_background_special), skin.emojiFramedTabFill)
        assertEquals(color(context, R.color.key_hint), skin.emojiFramedTabStroke)
        assertEquals(8f, skin.buttonCornerRadiusDp)
        assertEquals(0f, skin.keyInsetHorizontalDp)
        assertEquals(6f, skin.keyCornerRadiusDp)
        assertEquals(0f, skin.keyInsetVerticalDp)
        assertEquals(0f, skin.keyBorderWidthDp)
        assertEquals(0f, skin.keyShadowDp)
        assertFalse(skin.pillSwitchAndAccentKeys)
        assertFalse(skin.punctuationAsModifier)
        assertFalse(skin.spaceAndEmojiAsLetter)
        assertEquals(400, skin.labelWeight)
    }
    
    @Test
    fun classicEqualsTheDayResources() {
        val context = RuntimeEnvironment.getApplication()
        assertFalse(SkinResolver.isNight(context))
        assertClassicMatchesResources(context)
        assertEquals(0xFFD2D5DA.toInt(), SkinResolver.classic(context).keyboardBackground)
    }
    
    @Test
    @Config(qualifiers = "night")
    fun classicEqualsTheNightResources() {
        val context = RuntimeEnvironment.getApplication()
        assertTrue(SkinResolver.isNight(context))
        assertClassicMatchesResources(context)
        assertEquals(0xFF202124.toInt(), SkinResolver.classic(context).keyboardBackground)
    }
    
    @Test
    fun gboardFollowsSystemInDayMode() {
        val context = RuntimeEnvironment.getApplication()
        val skin = SkinResolver.resolve(KeyboardSkin.GBOARD, context)
        assertEquals(SkinResolver.resolve(KeyboardSkin.GBOARD_LIGHT, context), skin)
        assertTrue(skin.isLight)
    }
    
    @Test
    @Config(qualifiers = "night")
    fun gboardFollowsSystemInNightMode() {
        val context = RuntimeEnvironment.getApplication()
        val skin = SkinResolver.resolve(KeyboardSkin.GBOARD, context)
        assertEquals(SkinResolver.resolve(KeyboardSkin.GBOARD_DARK, context), skin)
        assertFalse(skin.isLight)
    }
    
    @Test
    fun fixedGboardVariantsIgnoreTheSystemMode() {
        val context = RuntimeEnvironment.getApplication()
        val dark = SkinResolver.resolve(KeyboardSkin.GBOARD_DARK, context)
        assertFalse(dark.isLight)
        // The semantic colours come from the night palette even while the system is in day mode.
        assertEquals(0xFF8AB4F8.toInt(), dark.barVerbatimText)
        assertNotEquals(SkinResolver.resolve(KeyboardSkin.GBOARD_LIGHT, context), dark)
    }
}
