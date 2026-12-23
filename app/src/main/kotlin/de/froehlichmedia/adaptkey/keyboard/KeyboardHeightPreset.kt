// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

/**
 * D-681: the keyboard height presets - three discrete steps over the one row-height constant
 * (`AdaptKeyboardView`'s base 54 dp), variant B of the plan `keyboard-height-presets.md`: no
 * continuous slider, and deliberately no scaling of the absolute-dp seams (D-614's hysteresis,
 * D-510's popup geometry, the extra row's fixed 44 dp, D-508's calibration, the D-055 spacing).
 *
 * The range is bounded by two concrete constraints, not taste: at 85 % the extra row's fixed 44 dp
 * still fits inside a letter row (54 x 0.85 = 45.9 dp - at 80 % the reveal row would be taller than
 * the rows it opens over), and at 115 % the fixed-dp quirks stay cosmetically tolerable.
 *
 * The T-03 touch model is deliberately untouched by any of this: its zones, seeds and caps are
 * fractions of the key's own size (the D-235 principle) and rescale implicitly with the geometry -
 * no re-seed, no recalibration, no data migration.
 *
 * Only [key] is ever stored; the px always derive at runtime (the D-301 lesson - no derived value
 * becomes a second stored source of truth). Resolution is tolerant (the `BottomInsetMode.fromKey`
 * pattern): a corrupt stored value cannot leave the setting invalid.
 *
 * @property key the lowercase stored preference value
 * @property multiplier the factor on the base row height (1.0 = Normal = today's size)
 */
enum class KeyboardHeightPreset(
    val key: String,
    val multiplier: Float
) {
    COMPACT("compact", 0.85f),
    NORMAL("normal", 1.0f),
    TALL("tall", 1.15f);
    
    companion object {
        
        val DEFAULT = NORMAL
        
        /**
         * Resolves a stored preference value, tolerating case and unknown/blank input (falls back
         * to [DEFAULT], so a corrupt stored value cannot leave the setting invalid).
         */
        fun fromKey(key: String?): KeyboardHeightPreset {
            if (key.isNullOrBlank()) {
                return DEFAULT
            }
            return entries.firstOrNull { it.name.equals(key.trim(), ignoreCase = true) } ?: DEFAULT
        }
    }
}
