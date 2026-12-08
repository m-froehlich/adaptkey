// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

/**
 * Where the dedicated apostrophe key (right of `l`/`m`) is shown. Only the QWERTY, QWERTZ and AZERTY
 * geometries have the key at all; the other layouts ignore this setting.
 *
 * The stored values are `never` / `english_only` / `all` - keep them in sync with `arrays.xml`
 * (`d515_apostrophe_key_mode_values`). Default [ENGLISH_ONLY], the behaviour before this setting existed.
 */
enum class ApostropheKeyMode {
    
    /** The key is never shown; the apostrophe stays reachable from the symbol page and the `2` key's popup. */
    NEVER,
    
    /** Only the English-style QWERTY arrangement shows the key. The default. */
    ENGLISH_ONLY,
    
    /** QWERTY, QWERTZ and AZERTY all show the key. */
    ALL;
    
    /**
     * @param layoutKind the letters surface's current geometry
     * @param typingEnglish whether the active typing language is English - the ENGLISH_ONLY mode keys on
     *        this as well, because the D-400 layout pin keeps a German-system device on QWERTZ even while
     *        English is being typed (the device round's finding: an arrangement-only check hid the key
     *        everywhere on such a device)
     * @return whether that geometry's middle row carries the apostrophe key in this mode
     */
    fun showsKey(layoutKind: LayoutKind, typingEnglish: Boolean = false): Boolean {
        return when (this) {
            NEVER -> false
            ENGLISH_ONLY -> layoutKind == LayoutKind.LATIN_QWERTY || typingEnglish
            ALL -> true
        }
    }
    
    companion object {
        
        val DEFAULT = ENGLISH_ONLY
        
        /**
         * Resolves a stored preference value, tolerating case and unknown/blank input (falls back to
         * [DEFAULT], so a corrupt stored value cannot leave the setting invalid).
         */
        fun fromKey(key: String?): ApostropheKeyMode {
            if (key.isNullOrBlank()) {
                return DEFAULT
            }
            return entries.firstOrNull { it.name.equals(key.trim(), ignoreCase = true) } ?: DEFAULT
        }
    }
}
