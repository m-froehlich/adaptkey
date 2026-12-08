package de.froehlichmedia.adaptkey.theme

import android.content.Context
import android.content.res.Configuration
import androidx.core.content.ContextCompat
import de.froehlichmedia.adaptkey.R

/** Resolves a [KeyboardSkin] choice to a concrete [Skin] for the context's current configuration. */
object SkinResolver {

    fun resolve(skin: KeyboardSkin, context: Context): Skin {
        return when (skin) {
            KeyboardSkin.CLASSIC -> classic(context)
            KeyboardSkin.GBOARD -> gboard(context, isNight(context))
            KeyboardSkin.GBOARD_LIGHT -> gboard(context, false)
            KeyboardSkin.GBOARD_DARK -> gboard(context, true)
        }
    }

    fun isNight(context: Context): Boolean {
        return (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
    }

    private fun gboard(context: Context, dark: Boolean): Skin {
        val base = if (isNight(context) == dark) context else withNightMode(context, dark)
        return Skin.gboard(classic(base), dark)
    }

    private fun withNightMode(context: Context, night: Boolean): Context {
        val config = Configuration(context.resources.configuration)
        config.uiMode = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
            (if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
        return context.createConfigurationContext(config)
    }

    /** Today's look, read straight from the colour resources (values-night included). */
    fun classic(context: Context): Skin {
        fun c(id: Int) = ContextCompat.getColor(context, id)
        val special = c(R.color.key_background_special)
        val text = c(R.color.key_text)
        val hint = c(R.color.key_hint)
        return Skin(
            keyboardBackground = c(R.color.keyboard_background),
            keyBackground = c(R.color.key_background),
            modifierKeyBackground = special,
            switchKeyBackground = special,
            accentKeyBackground = special,
            keyPressedBackground = c(R.color.key_background_pressed),
            keyText = text,
            switchKeyText = text,
            accentKeyText = text,
            keyHint = hint,
            capsLockBorder = c(R.color.caps_lock_border),
            keyBorder = c(R.color.suggestion_divider),
            keyBorderWidthDp = 0f,
            keyShadow = c(R.color.suggestion_divider),
            keyShadowDp = 0f,
            keyCornerRadiusDp = 6f,
            keyInsetHorizontalDp = 0f,
            keyInsetVerticalDp = 0f,
            pillSwitchAndAccentKeys = false,
            punctuationAsModifier = false,
            spaceAndEmojiAsLetter = false,
            labelWeight = 400,
            popupBackground = c(R.color.key_background),
            popupSelected = c(R.color.key_background_pressed),
            popupBorder = c(R.color.suggestion_divider),
            cursorAccent = c(R.color.link_text),
            glideTrail = hint,
            spaceUpdateBackground = c(R.color.space_update_background),
            spaceUpdateText = c(R.color.space_update_text),
            spaceInstalledFlash = c(R.color.space_installed_flash),
            touchModelFill = c(R.color.touch_model_fill),
            touchModelStroke = c(R.color.touch_model_stroke),
            touchModelDot = c(R.color.touch_model_dot),
            barBackground = c(R.color.suggestion_bar_background),
            barText = c(R.color.suggestion_text),
            barVerbatimText = c(R.color.suggestion_verbatim_text),
            barLearnedText = c(R.color.suggestion_learned_text),
            barQueryText = c(R.color.suggestion_search_query_text),
            barLoadingText = c(R.color.suggestion_loading_text),
            barConfirmText = c(R.color.suggestion_blacklist_confirm_text),
            featureTipText = c(R.color.suggestion_feature_tip_text),
            featureTipBackground = c(R.color.suggestion_feature_tip_background),
            trashBackground = c(R.color.suggestion_trash_background),
            trashText = c(R.color.suggestion_trash_text),
            forgetBackground = c(R.color.suggestion_forget_background),
            forgetText = c(R.color.suggestion_forget_text),
            barButtonBackground = special,
            extraRowBackground = c(R.color.keyboard_background),
            extraRowButton = special,
            extraRowButtonActive = c(R.color.key_background_pressed),
            extraRowButtonText = text,
            buttonCornerRadiusDp = 8f,
            emojiPanelBackground = c(R.color.keyboard_background),
            emojiTabText = text,
            emojiFramedTabFill = special,
            emojiFramedTabStroke = hint
        )
    }
}
