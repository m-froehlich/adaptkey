package de.froehlichmedia.adaptkey.theme

import de.froehlichmedia.adaptkey.keyboard.KeyCode
import kotlin.math.abs

/** The user-selectable keyboard skin (pref `d644_keyboard_skin`). */
enum class KeyboardSkin(val key: String) {

    /** The original AdaptKey look; follows the system night mode through the values-night colour resources. */
    ORIGINAL("original"),

    /** Gboard-style colours and shapes, following the system night mode. */
    GBOARD("gboard");

    companion object {

        val DEFAULT = ORIGINAL

        fun fromKey(key: String?): KeyboardSkin {
            if (key.isNullOrBlank()) {
                return DEFAULT
            }
            return entries.firstOrNull { it.key.equals(key.trim(), ignoreCase = true) } ?: DEFAULT
        }
    }
}

/** How a key's background and label are styled. */
enum class KeyStyle {
    LETTER,
    MODIFIER,

    /** The layer switch keys (`?123`, `ABC`). */
    SWITCH,

    /** The Enter key. */
    ACCENT
}

/**
 * An immutable, fully resolved keyboard skin: every colour (ARGB) and shape parameter the keyboard
 * surfaces draw with. Resolved once per settings / night-mode change ([SkinResolver]) and pushed into
 * the views, which update their existing Paints from it.
 */
data class Skin(
    val keyboardBackground: Int,
    val keyBackground: Int,
    val modifierKeyBackground: Int,
    val switchKeyBackground: Int,
    val accentKeyBackground: Int,
    val keyPressedBackground: Int,
    val keyText: Int,
    val switchKeyText: Int,
    val accentKeyText: Int,
    val keyHint: Int,
    val capsLockBorder: Int,
    /** Key outline; drawn only when [keyBorderWidthDp] > 0. */
    val keyBorder: Int,
    val keyBorderWidthDp: Float,
    /** A flat drop shadow under each key, offset down by [keyShadowDp]; none when 0. */
    val keyShadow: Int,
    val keyShadowDp: Float,
    val keyCornerRadiusDp: Float,
    /** Visual-only inset of the key body inside its slot; touch geometry is unaffected. */
    val keyInsetHorizontalDp: Float,
    val keyInsetVerticalDp: Float,
    /** Draw the switch and accent keys as fully rounded pills. */
    val pillSwitchAndAccentKeys: Boolean,
    /** Comma and period take the modifier style (Gboard) instead of the letter style. */
    val punctuationAsModifier: Boolean,
    /** Space and the emoji key take the letter style (Gboard) instead of the modifier style. */
    val spaceAndEmojiAsLetter: Boolean,
    /** Key label font weight (400 = the default typeface, untouched). */
    val labelWeight: Int,
    val popupBackground: Int,
    val popupSelected: Int,
    val popupBorder: Int,
    val cursorAccent: Int,
    val glideTrail: Int,
    val spaceUpdateBackground: Int,
    val spaceUpdateText: Int,
    val spaceInstalledFlash: Int,
    val touchModelFill: Int,
    val touchModelStroke: Int,
    val touchModelDot: Int,
    val barBackground: Int,
    val barText: Int,
    val barVerbatimText: Int,
    val barLearnedText: Int,
    val barQueryText: Int,
    val barLoadingText: Int,
    val barConfirmText: Int,
    /** D-648: the amber origin tint for tier-3-only suggestion chips (LLM-Herkunft). */
    val barTier3Text: Int,
    val featureTipText: Int,
    val featureTipBackground: Int,
    val trashBackground: Int,
    val trashText: Int,
    val forgetBackground: Int,
    val forgetText: Int,
    /** Fill of the suggestion row's own buttons (clipboard, cancel search). */
    val barButtonBackground: Int,
    val extraRowBackground: Int,
    val extraRowButton: Int,
    val extraRowButtonActive: Int,
    val extraRowButtonText: Int,
    val buttonCornerRadiusDp: Float,
    val emojiPanelBackground: Int,
    val emojiTabText: Int,
    val emojiFramedTabFill: Int,
    val emojiFramedTabStroke: Int
) {

    /** Whether the keyboard surface is light (dark system-bar controls belong on top of it). */
    val isLight: Boolean
        get() = luminance(keyboardBackground) > 0.5f

    /**
     * D-729: the colour of a sign without colours of its own on a button that is on. That button is light in some dark skins as well, where
     * the colour of the button at rest is easier to read than the one of its text.
     */
    val extraRowActiveText: Int
        get() = listOf(extraRowButtonText, extraRowButton).maxBy { abs(luminance(it) - luminance(extraRowButtonActive)) }

    /**
     * The key's style role. [lettersSurface] limits [punctuationAsModifier] to the letters page, so the
     * symbol and numeric pages' '.' and ',' stay plain keys among their digit/symbol neighbours.
     */
    fun styleFor(code: KeyCode, char: Char?, specialStyling: Boolean, lettersSurface: Boolean = true): KeyStyle {
        return when {
            code == KeyCode.CHAR || !specialStyling ->
                if (punctuationAsModifier && lettersSurface && (char == ',' || char == '.')) KeyStyle.MODIFIER else KeyStyle.LETTER
            code == KeyCode.ENTER -> KeyStyle.ACCENT
            code == KeyCode.SYMBOL || code == KeyCode.LETTERS -> KeyStyle.SWITCH
            spaceAndEmojiAsLetter && (code == KeyCode.SPACE || code == KeyCode.EMOJI) -> KeyStyle.LETTER
            else -> KeyStyle.MODIFIER
        }
    }

    companion object {

        fun luminance(argb: Int): Float {
            val r = (argb shr 16 and 0xFF) / 255f
            val g = (argb shr 8 and 0xFF) / 255f
            val b = (argb and 0xFF) / 255f
            return 0.2126f * r + 0.7152f * g + 0.0722f * b
        }

        /**
         * The Gboard-style look on top of [base] (the original skin resolved for the same light/dark
         * mode, which keeps the semantic colours: suggestion kinds, touch model, update marker).
         * Colours sampled from reference screenshots; no assets are reused.
         */
        fun gboard(base: Skin, dark: Boolean): Skin {
            val p = if (dark) GboardPalette.DARK else GboardPalette.LIGHT
            return base.copy(
                keyboardBackground = p.background,
                keyBackground = p.key,
                modifierKeyBackground = p.modifier,
                switchKeyBackground = p.switch,
                accentKeyBackground = p.accent,
                keyPressedBackground = p.pressed,
                keyText = p.text,
                switchKeyText = p.onSwitch,
                accentKeyText = p.onAccent,
                keyHint = p.hint,
                capsLockBorder = p.capsLock,
                keyBorderWidthDp = 0f,
                keyShadowDp = 0f,
                keyCornerRadiusDp = 8f,
                keyInsetHorizontalDp = 0f,
                keyInsetVerticalDp = 2f,
                pillSwitchAndAccentKeys = true,
                punctuationAsModifier = true,
                spaceAndEmojiAsLetter = true,
                labelWeight = 400,
                popupBackground = p.key,
                popupSelected = p.popupSelected,
                popupBorder = p.popupBorder,
                glideTrail = p.hint,
                barBackground = p.background,
                barText = p.text,
                barButtonBackground = p.modifier,
                extraRowBackground = p.background,
                extraRowButton = p.background,
                extraRowButtonActive = p.toolActive,
                extraRowButtonText = p.text,
                buttonCornerRadiusDp = 18f,
                emojiPanelBackground = p.background,
                emojiTabText = p.text,
                emojiFramedTabFill = p.modifier,
                emojiFramedTabStroke = p.popupBorder
            )
        }
    }
}

/** Gboard-style colours, sampled from light and dark reference screenshots. */
internal class GboardPalette(
    val background: Int,
    val key: Int,
    val modifier: Int,
    val switch: Int,
    val accent: Int,
    val pressed: Int,
    val text: Int,
    val onSwitch: Int,
    val onAccent: Int,
    val hint: Int,
    val capsLock: Int,
    val popupSelected: Int,
    val popupBorder: Int,
    val toolActive: Int
) {

    companion object {

        val LIGHT = GboardPalette(
            background = 0xFFF1F0F7.toInt(),
            key = 0xFFFFFFFF.toInt(),
            modifier = 0xFFDCE2F9.toInt(),
            switch = 0xFFC0C6DC.toInt(),
            accent = 0xFFB0C6FF.toInt(),
            pressed = 0xFFC6CAD6.toInt(),
            text = 0xFF1A1B20.toInt(),
            onSwitch = 0xFF1A1B20.toInt(),
            onAccent = 0xFF1A1B20.toInt(),
            hint = 0xFF48494D.toInt(),
            capsLock = 0xFF415F91.toInt(),
            popupSelected = 0xFFB0C6FF.toInt(),
            popupBorder = 0xFFC4C6D0.toInt(),
            toolActive = 0xFFB0C6FF.toInt()
        )

        val DARK = GboardPalette(
            background = 0xFF1A1B20.toInt(),
            key = 0xFF2F3036.toInt(),
            modifier = 0xFF45464C.toInt(),
            switch = 0xFFA4ABC1.toInt(),
            accent = 0xFFD9E2FF.toInt(),
            pressed = 0xFF5D5E66.toInt(),
            text = 0xFFF1F0F7.toInt(),
            onSwitch = 0xFF1A1B20.toInt(),
            onAccent = 0xFF1A1B20.toInt(),
            hint = 0xFFCACAD1.toInt(),
            capsLock = 0xFFAAC7FF.toInt(),
            popupSelected = 0xFF3E4A6E.toInt(),
            popupBorder = 0xFF45464C.toInt(),
            toolActive = 0xFF45464C.toInt()
        )
    }
}
