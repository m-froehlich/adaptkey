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
    
    private fun assertOriginalMatchesResources(context: Context) {
        val skin = SkinResolver.resolve(KeyboardSkin.ORIGINAL, context)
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
        assertEquals(color(context, R.color.suggestion_tier3_text), skin.barTier3Text)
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
    fun originalEqualsTheDayResources() {
        val context = RuntimeEnvironment.getApplication()
        assertFalse(SkinResolver.isNight(context))
        assertOriginalMatchesResources(context)
        assertEquals(0xFFD2D5DA.toInt(), SkinResolver.original(context).keyboardBackground)
    }
    
    @Test
    @Config(qualifiers = "night")
    fun originalEqualsTheNightResources() {
        val context = RuntimeEnvironment.getApplication()
        assertTrue(SkinResolver.isNight(context))
        assertOriginalMatchesResources(context)
        assertEquals(0xFF202124.toInt(), SkinResolver.original(context).keyboardBackground)
    }
    
    @Test
    fun gboardFollowsSystemInDayMode() {
        val context = RuntimeEnvironment.getApplication()
        val skin = SkinResolver.resolve(KeyboardSkin.GBOARD, context)
        assertTrue(skin.isLight)
        // The Gboard palette differs from the original skin's day resources.
        assertNotEquals(SkinResolver.resolve(KeyboardSkin.ORIGINAL, context), skin)
    }
    
    @Test
    @Config(qualifiers = "night")
    fun gboardFollowsSystemInNightMode() {
        val context = RuntimeEnvironment.getApplication()
        val skin = SkinResolver.resolve(KeyboardSkin.GBOARD, context)
        assertFalse(skin.isLight)
        // The semantic colours come from the night palette.
        assertEquals(0xFF8AB4F8.toInt(), skin.barVerbatimText)
    }
    
    @Test
    fun `the amber origin tint resolves in both modes and keeps its distance from the loading orange`() {
        val day = RuntimeEnvironment.getApplication()
        val daySkin = SkinResolver.resolve(KeyboardSkin.ORIGINAL, day)
        assertEquals(0xFFB8860B.toInt(), daySkin.barTier3Text)
        assertNotEquals(daySkin.barLoadingText, daySkin.barTier3Text)
        
        // The gboard skin inherits the semantic bar colours from the original base (Skin.gboard copies).
        assertEquals(daySkin.barTier3Text, SkinResolver.resolve(KeyboardSkin.GBOARD, day).barTier3Text)
        
        // A night-configuration context reads the values-night resource.
        val config = android.content.res.Configuration(day.resources.configuration)
        config.uiMode = (config.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val nightCtx = day.createConfigurationContext(config)
        val nightSkin = SkinResolver.resolve(KeyboardSkin.ORIGINAL, nightCtx)
        assertEquals(0xFFD4A017.toInt(), nightSkin.barTier3Text)
        assertNotEquals(nightSkin.barLoadingText, nightSkin.barTier3Text)
        assertEquals(nightSkin.barTier3Text, SkinResolver.resolve(KeyboardSkin.GBOARD, nightCtx).barTier3Text)
    }
}
