// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import androidx.preference.PreferenceManager
import de.froehlichmedia.adaptkey.capitalisation.Abbreviations
import de.froehlichmedia.adaptkey.keyboard.ApostropheKeyMode
import de.froehlichmedia.adaptkey.keyboard.CombinedKeyMode
import de.froehlichmedia.adaptkey.keyboard.KeyboardLayout
import de.froehlichmedia.adaptkey.keyboard.LayoutRegistry
import de.froehlichmedia.adaptkey.language.ActiveLanguageStore
import de.froehlichmedia.adaptkey.language.DiacriticFoldingRegistry
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.suggestion.DataDiacriticFolding
import de.froehlichmedia.adaptkey.suggestion.DiacriticFolding
import de.froehlichmedia.adaptkey.suggestion.NoOpDiacriticFolding
import de.froehlichmedia.adaptkey.suggestion.SuggestionConfig
import de.froehlichmedia.adaptkey.theme.KeyboardSkin
import de.froehlichmedia.adaptkey.touch.TypingPattern

/**
 * Thin storage layer for the configurable parameters (C-01 … C-09).
 * 
 * Reads from the same default [SharedPreferences] file that the {@code androidx.preference} screen
 * writes to (via [PreferenceManager.getDefaultSharedPreferences]), so the UI and the running keyboard
 * stay in sync automatically and the service can observe changes with a single
 * [SharedPreferences.OnSharedPreferenceChangeListener]. The slider integers are decoded here and the
 * validated configuration is produced by the pure [SettingsMapper]; that mapping is what the unit tests
 * exercise, while this Android-facing IO is left to instrumented tests (like the other store layers).
 * 
 * C-05 (the blacklist) is not stored here - it lives in the SQLite dictionary.
 */
object SettingsStore {
    
    // Preference keys; must match the settings screens' XML (res/xml/settings_*.xml, see SettingsScreens).
    const val KEY_COMMA_WEIGHT = "c01_comma_weight"
    const val KEY_PERIOD_WEIGHT = "c01_period_weight"
    const val KEY_BACKSPACE_EXTRA = "c01_backspace_extra"
    const val KEY_SHIFT_EXTRA = "c01_shift_extra"
    // D-556: renamed from "c02_resort_delay_ms" so the new 0 ms default also reaches installations
    // where the old key was already persisted (a value under the old name is deliberately NOT
    // migrated); the legacy key itself is scrubbed once at load time (see removeLegacyResortDelay).
    const val KEY_RESORT_DELAY = "d556_resort_delay_ms"

    /**
     * D-556: the pre-D-556 C-02 key, kept only as the one-time cleanup source for
     * [removeLegacyResortDelay]: the rename deliberately resets the setting in existing installations
     * (the new 0 ms default replaces whatever was stored), so the old value is never read or migrated -
     * the key is only removed so no stale integer lingers in the prefs, where it would otherwise ride
     * along in every backup export as an unknown stray key. Never read.
     */
    const val KEY_LEGACY_RESORT_DELAY = "c02_resort_delay_ms"
    const val KEY_MAX_SUGGESTIONS = "c03_max_suggestions"
    const val KEY_HIGHLIGHT_COLOR = "c04_highlight_color"
    const val KEY_NUMBER_ROW = "c09_number_row"
    const val KEY_SHIFT_GRACE = "c07_shift_grace_ms"
    const val KEY_COMMA_LINE_NOT_SENTENCE_START = "c10_comma_line_not_sentence_start"

    /** D-500/C-28: the §6 auto-capitalisation switch (default on; off = nothing auto-capitalised). */
    const val KEY_AUTO_CAPITALISATION = "d500_auto_capitalisation"
    
    /** D-694: the one switch for the mini-LLM. */
    const val KEY_LLM_ENABLED = "d694_llm_enabled"
    const val KEY_PROOFREAD_SHOWS_ORIGINAL = "d673_show_original"
    
    /** The two settings it replaced; only the "off" of the first one is taken over, see [loadLlmEnabled]. */
    const val KEY_LEGACY_LLM_THRESHOLD = "c06_llm_threshold"
    const val KEY_LEGACY_LLM_NEXTWORD = "d641_llm_nextword_suggestions"
    const val KEY_KEY_SOUND = "d05_key_sound"
    const val KEY_KEY_HAPTICS = "d06_key_haptics"
    const val KEY_LONGPRESS_DELAY = "d32_longpress_delay_ms"
    // D-614: the alt-popup selection hysteresis (in dp) - how far the finger must slide past the
    // selected popup cell's edge before the neighbouring alternative is selected; the way back is
    // always half of it, hard-wired (never a second setting).
    const val KEY_ALT_POPUP_HYSTERESIS_DP = "d614_alt_popup_hysteresis_dp"
    const val KEY_DOUBLE_TAP_DELAY = "double_tap_delay_ms"
    const val KEY_CAPS_LOCK_HAPTICS = "caps_lock_haptics_enabled"
    const val KEY_SPACE_BELOW_NUMBER_ROW = "d55_space_below_number_row"
    const val KEY_SPACE_ABOVE_SPACE_ROW = "d55_space_above_space_row"
    // D-507: the combined key's slot function (off / symbol / emoji), replacing the D-59 boolean below.
    const val KEY_COMBINED_KEY_MODE = "d507_combined_key_mode"
    
    /**
     * D-59's pre-D-507 boolean, kept only as the one-time migration source (and for old backups that
     * still import it): [loadCombinedKeyMode] derives the D-507 string from it once, then removes it, so
     * no stale boolean lingers in the prefs (it would otherwise ride along in every backup export as an
     * unknown stray key). Never read once [KEY_COMBINED_KEY_MODE] exists.
     */
    const val KEY_SYMBOL_KEY = "d59_symbol_key"
    const val KEY_DIAGNOSTIC_LOG_ENABLED = "d_diag_enabled"
    // D-675: whether the diagnostic log may record at all while an incognito-effective field is
    // focused - default OFF, so incognito-field content reaches the log only on an explicit opt-in
    // (the reviewer-facing inversion of D-669's F3 call). Device-local like the log switch itself
    // (in [EXPORT_EXCLUDED_KEYS]).
    const val KEY_DIAGNOSTIC_LOG_INCOGNITO_LOGGING = "d_diag_incognito_logging"
    const val KEY_PENDING_BLACKLIST_EXPIRY_DAYS = "d177_pending_blacklist_expiry_days"
    const val KEY_SAVE_CREDENTIALS = "d224_save_credentials"
    const val KEY_CONTACTS_SUGGESTIONS_ENABLED = "d191_contacts_suggestions_enabled"
    const val KEY_CONTACT_NAMES_ENABLED = "d191_contact_names_enabled"
    const val KEY_DOUBLE_TAP_BACKSPACE_UNDO = "d348_double_tap_backspace_undo"
    // D-670/C-29: the double-space → period gesture's switch (Key behaviour screen, beside the
    // double-tap delay slider that shapes its window).
    const val KEY_DOUBLE_SPACE_PERIOD = "d670_double_space_period"
    const val KEY_BACKSPACE_STICKY_ENABLED = "d361_backspace_sticky"
    const val KEY_TOUCH_LEARNING_ENABLED = "d474_touch_learning"
    const val KEY_AUTO_SPLIT_MODE = "d352_auto_split_mode"
    // D-407: the former, separate D-234 "d234_autocorrect_enabled" toggle is gone - merged into this one
    // slider's own "Off" position (AutocorrectAggressiveness.OFF_KEY), no migration of any old stored value.
    const val KEY_AUTOCORRECT_AGGRESSIVENESS = "d353_autocorrect_aggressiveness"
    // D-391: the cross-word fusion mechanism's own dedicated setting, deliberately separate from C-22 - see
    // AutoMergeAggressiveness's own KDoc for why. Defaults to "off" in settings_correction.xml, matching
    // AdaptSettings.autoMergeEnabled's own fail-closed default for a never-touched preference.
    const val KEY_AUTO_MERGE_AGGRESSIVENESS = "d391_auto_merge_aggressiveness"
    /** D-684: the level for foreign words ([de.froehlichmedia.adaptkey.language.ForeignWordLevel.key]). */
    const val KEY_FOREIGN_WORDS = "d684_foreign_words"
    /** D-684: the second language's code; missing until the user chooses one. */
    const val KEY_SECOND_LANGUAGE = "d684_multilingual_second"
    const val KEY_SUSTAINED_LANGUAGE_SWITCH_THRESHOLD = "d398_sustained_language_switch_threshold"
    // D-615: whether an explicit language switch (G-01 space swipe, D-502 fresh install) takes the new
    // language's own physical layout with it - see AdaptSettings.layoutFollowsExplicitLanguageSwitch.
    const val KEY_LAYOUT_FOLLOWS_EXPLICIT_LANGUAGE_SWITCH = "d615_layout_follows_explicit_language_switch"
    // D-618: whether the S-06 verbatim "keep as typed" chip is surfaced when an autocorrect is pending
    // (default on - the switch's own label documents the feature; off keeps the replacement preview).
    const val KEY_SHOW_VERBATIM_CHIP = "d618_verbatim_chip"
    /** D-682: whether the emoji of the word being typed is offered. */
    const val KEY_SHOW_EMOJI_CHIPS = "d682_emoji_chips"
    const val KEY_LEARNED_WORD_EXPIRY_WINDOW = "d389_learned_word_expiry_window"
    /** D-676: whether copied texts are remembered at all. */
    const val KEY_CLIPBOARD_HISTORY = "d676_clipboard_history"
    /** D-676: how long, see [de.froehlichmedia.adaptkey.clipboard.ClipboardRetention.key]. */
    const val KEY_CLIPBOARD_RETENTION = "d676_clipboard_history_retention"
    const val KEY_CURSOR_CONTROL_ENABLED = "d401_cursor_control"
    const val KEY_SURFACE_SWIPE_ENABLED = "d19_surface_swipe"
    const val KEY_SWIPE_DOWN_DISMISS_ENABLED = "g03_swipe_down_dismiss"
    // D-516/G-09: glide typing (opt-in, default off - see the plan's §3/§8.1 for the naming).
    const val KEY_GLIDE_TYPING_ENABLED = "d516_glide_typing"
    const val KEY_SPACE_SWIPE_SCALE = "d508_space_swipe_scale"
    const val KEY_FIELD_SWIPE_SCALE = "d508_field_swipe_scale"
    const val KEY_BACKSPACE_REPEAT_INITIAL_DELAY = "d508_backspace_repeat_initial_delay_ms"
    // The repeat's tick speed in percent, stored as a string by its labelled slider (default "100").
    const val KEY_BACKSPACE_REPEAT_SPEED = "d508_backspace_repeat_speed_percent"
    const val KEY_BOTTOM_INSET_MODE = "d486_bottom_inset_mode"
    // D-681: the keyboard height preset (compact / normal / tall = 85/100/115 % of the base row
    // height; default "normal" = today's size). Only the preset key is stored, never derived px.
    const val KEY_KEYBOARD_HEIGHT = "d681_keyboard_height"
    // D-716: when a wide keyboard is split (automatic / always / never).
    const val KEY_SPLIT_MODE = "d716_split_keyboard"
    // Where the apostrophe key is shown (never / English layouts only / all layouts), replacing the
    // D-515 boolean below.
    const val KEY_APOSTROPHE_KEY_MODE = "d515_apostrophe_key_mode"
    
    /**
     * D-515's boolean (true = the key on the non-English layouts too), kept only as the one-time
     * migration source for [KEY_APOSTROPHE_KEY_MODE] (and for old backups that still import it):
     * [loadApostropheKeyMode] removes it once read.
     */
    const val KEY_LEGACY_APOSTROPHE_KEY = "d515_apostrophe_key"
    
    // D-555: the dedicated bottom-row emoji key right of the combined `!?#` key (default ON - the
    // user's revised assessment: emojis matter in some situations, and the row funds the key from
    // the L-02 widening). Hidden at runtime while C-27 puts the emoji mode in the combined key's
    // own slot (the service resolves that; the stored value stays as-is).
    const val KEY_SHOW_BOTTOM_ROW_EMOJI_KEY = "d555_bottom_row_emoji_key"
    
    // D-686: the enter key's dictation hand-off (default ON) - the corner glyph plus the long-press
    // that switches to the system's voice input. Hidden and dead at runtime while a password field is
    // focused (the service resolves that; the stored value stays as-is).
    const val KEY_ENTER_DICTATION = "d686_enter_dictation"
    const val KEY_THOROUGH_STOCK_CLEANUP = "d691_thorough_stock_cleanup"
    
    // D-636: whether the keys' corner long-press glyphs are drawn. Draw-only - the popup is unaffected.
    const val KEY_ALT_HINTS_VISIBLE = "d636_alt_hints_visible"
    
    // The keyboard skin (original / gboard - gboard follows the system night mode), see KeyboardSkin.
    const val KEY_KEYBOARD_SKIN = "d644_keyboard_skin"
    
    /**
     * D-389: epoch millis the daily [de.froehlichmedia.adaptkey.dictionary.LearnedWordExpirySweep] last
     * actually ran - internal throttling bookkeeping, not a user-facing setting (no `settings_*.xml`
     * row), same shape as [KEY_CALIBRATION_OFFERED] below. Excluded from export for the same reason: a
     * restored device should re-derive its own sweep cadence from its own recent history, not inherit
     * another device's.
     */
    const val KEY_LEARNED_WORD_EXPIRY_LAST_SWEEP = "d389_learned_word_expiry_last_sweep"
    
    /**
     * D-304: the flag of a former one-time calibration offer, which the setup wizard replaced (D-672). Nothing reads
     * it any more, but installs still hold it, and [exportableSettings] has to exclude it by name.
     */
    const val KEY_CALIBRATION_OFFERED = "k01_calibration_offered"
    
    // C-01 weights are stored as hundredths of the float weight (e.g. 3.20 -> 320) so they fit a SeekBar.
    // D-638: the space bar's weight no longer has a slider - KeyProportions pins it to its default,
    // so there is no KEY/DEF pair for it here anymore.
    const val WEIGHT_SCALE = 100f
    
    /** Default stored integer for the comma weight slider (1.40). */
    const val DEF_COMMA_WEIGHT = 140
    
    /** Default stored integer for the full-stop weight slider (1.40). */
    const val DEF_PERIOD_WEIGHT = 140
    
    /** Default stored integer for the backspace surcharge slider, in percent (10 % = L-04). */
    const val DEF_BACKSPACE_EXTRA = 10
    
    /** Default stored integer for the shift surcharge slider, in percent (D-16, off until calibration). */
    const val DEF_SHIFT_EXTRA = 0
    
    /** Default stored integer for the re-sort delay slider (C-02, 0 ms - D-556: immediate re-sorting). */
    const val DEF_RESORT_DELAY = 0
    
    /** Default stored integer for the maximum-suggestions slider (C-03, 8). */
    const val DEF_MAX_SUGGESTIONS = 8
    
    /** Default stored integer for the shift grace window slider (C-07, 300 ms). */
    const val DEF_SHIFT_GRACE = 300
    
    /** Default stored integer for the long-press delay slider (D-32, 200 ms). */
    const val DEF_LONGPRESS_DELAY = 200
    
    /** Default stored integer for the D-614 alt-popup hysteresis slider (12 dp). */
    const val DEF_ALT_POPUP_HYSTERESIS_DP = AdaptSettings.DEFAULT_ALT_POPUP_HYSTERESIS_DP
    
    /** Default stored integer for the double-tap delay slider (the generic G-05/D-348/D-361 window, 400 ms). */
    const val DEF_DOUBLE_TAP_DELAY = 400
    
    /** Default stored boolean for the Caps Lock haptic feedback (G-06, on). */
    const val DEF_CAPS_LOCK_HAPTICS = true
    
    /** Default stored integer for both D-55 extra-row-spacing sliders (7 dp). */
    const val DEF_EXTRA_SPACING = AdaptSettings.DEFAULT_EXTRA_SPACING_DP
    
    /** Default stored boolean for the D-348 double-tap Backspace undo toggle (on, D-490). */
    const val DEF_DOUBLE_TAP_BACKSPACE_UNDO = true

    /** Default stored boolean for the D-670/C-29 double-space → period switch (on - the C-20/D-490 precedent). */
    const val DEF_DOUBLE_SPACE_PERIOD = true

    /** Default stored boolean for the D-500/C-28 auto-capitalisation switch (on). */
    const val DEF_AUTO_CAPITALISATION = true
    
    /** Default stored boolean for the D-361 Backspace sticky-zone toggle (on). */
    const val DEF_BACKSPACE_STICKY_ENABLED = true
    
    /** Default stored boolean for the D-474 touch-zone learning toggle (on). */
    const val DEF_TOUCH_LEARNING_ENABLED = true
    const val DEF_CONTACT_NAMES_ENABLED = false
    
    /** Default stored boolean for the D-401 cursor-control gesture toggle (on - see AdaptSettings' own KDoc). */
    const val DEF_CURSOR_CONTROL_ENABLED = true
    
    /** Default stored boolean for the D-19 horizontal surface-swipe toggle (on). */
    const val DEF_SURFACE_SWIPE_ENABLED = true
    
    /** Default stored boolean for the G-03 swipe-down-to-dismiss toggle (on). */
    const val DEF_SWIPE_DOWN_DISMISS_ENABLED = true

    /** Default stored boolean for the D-516/G-09 glide-typing switch (off - opt-in per the plan). */
    const val DEF_GLIDE_TYPING_ENABLED = false
    
    /** Default stored integer for the D-508 space-swipe travel scaling slider (100 %). */
    const val DEF_SPACE_SWIPE_SCALE = AdaptSettings.DEFAULT_SPACE_SWIPE_SCALE
    
    /** Default stored integer for the D-508 field-swipe travel scaling slider (100 %). */
    const val DEF_FIELD_SWIPE_SCALE = AdaptSettings.DEFAULT_FIELD_SWIPE_SCALE
    
    /** Default stored integer for the D-508 backspace repeat initial delay slider (400 ms). */
    val DEF_BACKSPACE_REPEAT_INITIAL_DELAY = AdaptSettings.DEFAULT_BACKSPACE_REPEAT_INITIAL_DELAY_MS.toInt()
    
    /** Default stored value for the backspace repeat speed slider ("100" percent, the unscaled timing). */
    val DEF_BACKSPACE_REPEAT_SPEED = AdaptSettings.DEFAULT_BACKSPACE_REPEAT_SPEED_PERCENT.toString()
    
    /** Default stored integer for the D-177 pending-blacklist expiry slider (7 days). */
    const val DEF_PENDING_BLACKLIST_EXPIRY_DAYS = AdaptSettings.DEFAULT_PENDING_BLACKLIST_EXPIRY_DAYS
    
    /** Default stored integer for the D-398 sustained-language-switch-threshold slider (5 words). */
    const val DEF_SUSTAINED_LANGUAGE_SWITCH_THRESHOLD = AdaptSettings.DEFAULT_SUSTAINED_LANGUAGE_SWITCH_THRESHOLD
    
    /** Default stored boolean for the D-615 explicit-switch-layout toggle (on - the community finding's direction). */
    const val DEF_LAYOUT_FOLLOWS_EXPLICIT_LANGUAGE_SWITCH = true

    /** Default stored boolean for the D-618 verbatim-chip toggle (on - S-06 stays the default affordance). */
    const val DEF_SHOW_VERBATIM_CHIP = true
    
    /** Default of the emoji chips (on); must match the XML default in settings_correction.xml. */
    const val DEF_SHOW_EMOJI_CHIPS = true
    
    /** Default of the mini-LLM switch (on); must match the XML default in settings_correction.xml. */
    const val DEF_LLM_ENABLED = true
    const val DEF_PROOFREAD_SHOWS_ORIGINAL = true

    /** Default of the legacy D-515 boolean (off = English layouts only). */
    const val DEF_LEGACY_APOSTROPHE_KEY = false
    
    /** Default stored boolean for the D-555 bottom-row emoji-key toggle (on - default-on per the plan). */
    const val DEF_SHOW_BOTTOM_ROW_EMOJI_KEY = true
    const val DEF_ENTER_DICTATION = true
    
    // D-691: must match the XML default in settings_dictionary.xml.
    const val DEF_THOROUGH_STOCK_CLEANUP = true
    
    /** Default for [KEY_ALT_HINTS_VISIBLE] (on - today's behaviour, D-636). */
    const val DEF_ALT_HINTS_VISIBLE = true
    
    /** Default keyboard skin: original, today's look. */
    val DEF_KEYBOARD_SKIN = KeyboardSkin.DEFAULT.key
    
    /**
     * @param context any valid context
     * @return the shared default preferences backing both the settings screen and this store
     */
    fun prefs(context: Context): SharedPreferences {
        return PreferenceManager.getDefaultSharedPreferences(context)
    }
    
    /**
     * Loads and validates the full configuration.
     * 
     * @param context any valid context (the input method service)
     * @return the resolved [AdaptSettings]; missing or corrupt values fall back to the spec defaults
     */
    fun load(context: Context): AdaptSettings {
        val p = prefs(context)
        removeLegacyResortDelay(p)
        val highlightColorRaw = p.getString(KEY_HIGHLIGHT_COLOR, null)
        // D-507: captured before [loadCombinedKeyMode]'s one-time migration removes the legacy key, so
        // the RawSettings below always describes the same pre-migration snapshot.
        val legacySymbolKeyEnabled = p.getBoolean(KEY_SYMBOL_KEY, true)
        // Same for the apostrophe key's legacy boolean ([loadApostropheKeyMode]).
        val legacyApostropheKey = p.getBoolean(KEY_LEGACY_APOSTROPHE_KEY, DEF_LEGACY_APOSTROPHE_KEY)
        val raw = RawSettings(
            commaWeight = p.getInt(KEY_COMMA_WEIGHT, DEF_COMMA_WEIGHT) / WEIGHT_SCALE,
            periodWeight = p.getInt(KEY_PERIOD_WEIGHT, DEF_PERIOD_WEIGHT) / WEIGHT_SCALE,
            backspaceExtra = p.getInt(KEY_BACKSPACE_EXTRA, DEF_BACKSPACE_EXTRA) / WEIGHT_SCALE,
            shiftExtra = p.getInt(KEY_SHIFT_EXTRA, DEF_SHIFT_EXTRA) / WEIGHT_SCALE,
            maxSuggestions = p.getInt(KEY_MAX_SUGGESTIONS, DEF_MAX_SUGGESTIONS),
            reSortDelayMs = p.getInt(KEY_RESORT_DELAY, DEF_RESORT_DELAY).toLong(),
            highlightEnabled = highlightColorRaw != NO_HIGHLIGHT_VALUE,
            highlightColor = parseColor(highlightColorRaw),
            showNumberRow = p.getBoolean(KEY_NUMBER_ROW, true),
            letterHints = loadLetterHints(context),
            abbreviations = loadAbbreviations(context),
            shiftGraceWindowMs = p.getInt(KEY_SHIFT_GRACE, DEF_SHIFT_GRACE).toLong(),
            commaLineNotSentenceStart = p.getBoolean(KEY_COMMA_LINE_NOT_SENTENCE_START, true),
        autoCapitalisation = p.getBoolean(KEY_AUTO_CAPITALISATION, DEF_AUTO_CAPITALISATION),
            keySoundEnabled = p.getBoolean(KEY_KEY_SOUND, false),
            keyHapticsEnabled = p.getBoolean(KEY_KEY_HAPTICS, false),
            longPressDelayMs = p.getInt(KEY_LONGPRESS_DELAY, DEF_LONGPRESS_DELAY).toLong(),
            altPopupHysteresisDp = p.getInt(KEY_ALT_POPUP_HYSTERESIS_DP, DEF_ALT_POPUP_HYSTERESIS_DP),
            doubleTapDelayMs = p.getInt(KEY_DOUBLE_TAP_DELAY, DEF_DOUBLE_TAP_DELAY).toLong(),
            capsLockHapticsEnabled = p.getBoolean(KEY_CAPS_LOCK_HAPTICS, DEF_CAPS_LOCK_HAPTICS),
            extraSpaceBelowNumberRowDp = p.getInt(KEY_SPACE_BELOW_NUMBER_ROW, DEF_EXTRA_SPACING),
            extraSpaceAboveSpaceRowDp = p.getInt(KEY_SPACE_ABOVE_SPACE_ROW, DEF_EXTRA_SPACING),
            combinedKeyModeKey = loadCombinedKeyMode(p),
            symbolKeyEnabled = legacySymbolKeyEnabled,
            diagnosticLogEnabled = p.getBoolean(KEY_DIAGNOSTIC_LOG_ENABLED, false),
            diagnosticLogIncognitoLogging = p.getBoolean(KEY_DIAGNOSTIC_LOG_INCOGNITO_LOGGING, false),
            pendingBlacklistExpiryDays = p.getInt(KEY_PENDING_BLACKLIST_EXPIRY_DAYS, DEF_PENDING_BLACKLIST_EXPIRY_DAYS),
            saveCredentials = p.getBoolean(KEY_SAVE_CREDENTIALS, true),
            contactsSuggestionsEnabled = p.getBoolean(KEY_CONTACTS_SUGGESTIONS_ENABLED, false),
            contactNamesEnabled = p.getBoolean(KEY_CONTACT_NAMES_ENABLED, DEF_CONTACT_NAMES_ENABLED),
            doubleTapBackspaceUndo = p.getBoolean(KEY_DOUBLE_TAP_BACKSPACE_UNDO, DEF_DOUBLE_TAP_BACKSPACE_UNDO),
            doubleSpacePeriod = p.getBoolean(KEY_DOUBLE_SPACE_PERIOD, DEF_DOUBLE_SPACE_PERIOD),
            backspaceStickyEnabled = p.getBoolean(KEY_BACKSPACE_STICKY_ENABLED, DEF_BACKSPACE_STICKY_ENABLED),
            touchLearningEnabled = p.getBoolean(KEY_TOUCH_LEARNING_ENABLED, DEF_TOUCH_LEARNING_ENABLED),
            autoSplitModeKey = p.getString(KEY_AUTO_SPLIT_MODE, null),
            autocorrectAggressivenessKey = p.getString(KEY_AUTOCORRECT_AGGRESSIVENESS, null),
            autoMergeAggressivenessKey = p.getString(KEY_AUTO_MERGE_AGGRESSIVENESS, null),
            foreignWordLevelKey = p.getString(KEY_FOREIGN_WORDS, null),
            secondLanguageCode = p.getString(KEY_SECOND_LANGUAGE, null),
            sustainedLanguageSwitchThreshold = p.getInt(
                KEY_SUSTAINED_LANGUAGE_SWITCH_THRESHOLD, DEF_SUSTAINED_LANGUAGE_SWITCH_THRESHOLD
            ),
            layoutFollowsExplicitLanguageSwitch = p.getBoolean(
                KEY_LAYOUT_FOLLOWS_EXPLICIT_LANGUAGE_SWITCH, DEF_LAYOUT_FOLLOWS_EXPLICIT_LANGUAGE_SWITCH
            ),
            showVerbatimChip = p.getBoolean(KEY_SHOW_VERBATIM_CHIP, DEF_SHOW_VERBATIM_CHIP),
            showEmojiChips = p.getBoolean(KEY_SHOW_EMOJI_CHIPS, DEF_SHOW_EMOJI_CHIPS),
            llmEnabled = loadLlmEnabled(p),
            proofreadShowsOriginal = p.getBoolean(KEY_PROOFREAD_SHOWS_ORIGINAL, DEF_PROOFREAD_SHOWS_ORIGINAL),
            learnedWordExpiryWindowKey = p.getString(KEY_LEARNED_WORD_EXPIRY_WINDOW, null),
            clipboardHistoryEnabled = p.getBoolean(KEY_CLIPBOARD_HISTORY, false),
            clipboardRetentionKey = p.getString(KEY_CLIPBOARD_RETENTION, null),
            cursorControlEnabled = p.getBoolean(KEY_CURSOR_CONTROL_ENABLED, DEF_CURSOR_CONTROL_ENABLED),
            surfaceSwipeEnabled = p.getBoolean(KEY_SURFACE_SWIPE_ENABLED, DEF_SURFACE_SWIPE_ENABLED),
            swipeDownDismissEnabled = p.getBoolean(KEY_SWIPE_DOWN_DISMISS_ENABLED, DEF_SWIPE_DOWN_DISMISS_ENABLED),
            glideTypingEnabled = p.getBoolean(KEY_GLIDE_TYPING_ENABLED, DEF_GLIDE_TYPING_ENABLED),
            spaceSwipeScalePercent = p.getInt(KEY_SPACE_SWIPE_SCALE, DEF_SPACE_SWIPE_SCALE),
            fieldSwipeScalePercent = p.getInt(KEY_FIELD_SWIPE_SCALE, DEF_FIELD_SWIPE_SCALE),
            backspaceRepeatInitialDelayMs = p.getInt(KEY_BACKSPACE_REPEAT_INITIAL_DELAY, DEF_BACKSPACE_REPEAT_INITIAL_DELAY).toLong(),
            backspaceRepeatSpeedKey = p.getString(KEY_BACKSPACE_REPEAT_SPEED, null),
            bottomInsetModeKey = p.getString(KEY_BOTTOM_INSET_MODE, null),
            keyboardHeightKey = p.getString(KEY_KEYBOARD_HEIGHT, null),
            splitModeKey = p.getString(KEY_SPLIT_MODE, null),
            apostropheKeyModeKey = loadApostropheKeyMode(p),
            legacyShowApostropheKey = legacyApostropheKey,
            showBottomRowEmojiKey = p.getBoolean(KEY_SHOW_BOTTOM_ROW_EMOJI_KEY, DEF_SHOW_BOTTOM_ROW_EMOJI_KEY),
            enterDictation = p.getBoolean(KEY_ENTER_DICTATION, DEF_ENTER_DICTATION),
            showAltHints = p.getBoolean(KEY_ALT_HINTS_VISIBLE, DEF_ALT_HINTS_VISIBLE),
            keyboardSkinKey = p.getString(KEY_KEYBOARD_SKIN, DEF_KEYBOARD_SKIN)
        )
        return SettingsMapper.toAdaptSettings(raw)
    }
    
    /**
     * D-556: removes the pre-D-556 `c02_resort_delay_ms` key exactly once. The C-02 key was renamed so
     * the new 0 ms default also reaches installations where the old key was already persisted; the
     * stored value is deliberately NOT migrated - the reset is the point. The removal lives here (the
     * storage layer), mirroring [loadCombinedKeyMode]'s one-time write: old backup imports would
     * otherwise leave a dead integer behind that [exportableSettings]'s own "any other stored key"
     * fallback would re-export forever. Idempotent: a device without the legacy key never writes.
     *
     * @param p the shared default preferences
     */
    private fun removeLegacyResortDelay(p: SharedPreferences) {
        if (p.contains(KEY_LEGACY_RESORT_DELAY)) {
            p.edit().remove(KEY_LEGACY_RESORT_DELAY).apply()
        }
    }
    
    /**
     * D-507: reads the combined-key mode's stored string, migrating D-59's legacy boolean exactly once:
     * while the new key has never been written, the old boolean's meaning is persisted under the new key
     * (true = the `?123` toggle, false = hidden) and the old key is removed, so no stale boolean lingers
     * in the prefs - it would otherwise ride along in every backup export as an unknown stray key. Every
     * later load, and every load on a device whose D-507 preference already exists, is a plain read.
     * The idempotent write lives here (the storage layer) rather than in the pure mapper, mirroring how
     * this file already owns the slider decoding: [SettingsMapper.toCombinedKeyMode] re-derives the same
     * answer from the un-migrated [RawSettings] anyway, so the migration is a persistence cleanup, never
     * a correctness dependency.
     * 
     * @param p the shared default preferences
     * @return the stored D-507 value, or null while the preference has never been written
     */
    private fun loadCombinedKeyMode(p: SharedPreferences): String? {
        val stored = p.getString(KEY_COMBINED_KEY_MODE, null)
        if (stored != null) {
            return stored
        }
        if (!p.contains(KEY_SYMBOL_KEY)) {
            return null
        }
        val migrated = combinedKeyModeFromLegacy(p.getBoolean(KEY_SYMBOL_KEY, true))
        p.edit().putString(KEY_COMBINED_KEY_MODE, migrated).remove(KEY_SYMBOL_KEY).apply()
        return migrated
    }
    
    /**
     * Reads the apostrophe-key mode's stored string, migrating D-515's boolean exactly once: while the
     * new key has never been written, the old meaning is persisted under it (true = `all`, false =
     * `english_only`). The legacy key is removed whenever present, so a stale boolean (e.g. from an old
     * backup import) never lingers. Like [loadCombinedKeyMode] this is a persistence cleanup only -
     * [SettingsMapper.toApostropheKeyMode] derives the same answer from the un-migrated [RawSettings].
     * Cheap: two in-memory map reads, and an async [SharedPreferences.Editor.apply] at most once.
     *
     * @param p the shared default preferences
     * @return the stored mode value, or null while neither the mode nor the legacy boolean was written
     */
    private fun loadApostropheKeyMode(p: SharedPreferences): String? {
        val stored = p.getString(KEY_APOSTROPHE_KEY_MODE, null)
        if (!p.contains(KEY_LEGACY_APOSTROPHE_KEY)) {
            return stored
        }
        if (stored != null) {
            p.edit().remove(KEY_LEGACY_APOSTROPHE_KEY).apply()
            return stored
        }
        val migrated = apostropheKeyModeFromLegacy(p.getBoolean(KEY_LEGACY_APOSTROPHE_KEY, DEF_LEGACY_APOSTROPHE_KEY))
        p.edit().putString(KEY_APOSTROPHE_KEY_MODE, migrated).remove(KEY_LEGACY_APOSTROPHE_KEY).apply()
        return migrated
    }
    
    /**
     * Reads the mini-LLM switch. The two settings before it controlled mechanisms that no longer exist; a stored threshold "off"
     * still means that the user does not want the LLM. The old keys are removed, also those of an old backup.
     *
     * @param p the shared default preferences
     *
     * @return whether the mini-LLM may be used
     */
    private fun loadLlmEnabled(p: SharedPreferences): Boolean {
        val enabled = if (p.contains(KEY_LLM_ENABLED)) {
            p.getBoolean(KEY_LLM_ENABLED, DEF_LLM_ENABLED)
        } else {
            p.getString(KEY_LEGACY_LLM_THRESHOLD, null) != "disabled"
        }
        if (p.contains(KEY_LEGACY_LLM_THRESHOLD) || p.contains(KEY_LEGACY_LLM_NEXTWORD)) {
            p.edit().putBoolean(KEY_LLM_ENABLED, enabled).remove(KEY_LEGACY_LLM_THRESHOLD).remove(KEY_LEGACY_LLM_NEXTWORD).apply()
        }
        return enabled
    }
    
    private fun combinedKeyModeFromLegacy(symbolKey: Boolean): String =
        (if (symbolKey) CombinedKeyMode.DEFAULT else CombinedKeyMode.OFF).name.lowercase()
    
    private fun apostropheKeyModeFromLegacy(apostropheKey: Boolean): String =
        (if (apostropheKey) ApostropheKeyMode.ALL else ApostropheKeyMode.ENGLISH_ONLY).name.lowercase()
    
    /**
     * Runs the one-time legacy-boolean migrations ([loadCombinedKeyMode], [loadApostropheKeyMode]) without
     * a full [load]. The settings screen calls this before inflating, since its list preferences would
     * otherwise persist their XML default under the new key first and shadow a legacy value.
     *
     * @param p the shared default preferences
     */
    fun migrateLegacyPrefs(p: SharedPreferences) {
        loadCombinedKeyMode(p)
        loadApostropheKeyMode(p)
    }
    
    /**
     * Rewrites the legacy booleans in an imported settings map (a backup made before the mode keys
     * existed) into their mode keys, so they win over the importing device's stored mode. A mode key
     * already in the map takes precedence; the legacy keys themselves are always dropped.
     *
     * @param settings the backup's settings map
     * @return the map to apply
     */
    fun translateLegacySettings(settings: Map<String, Any>): Map<String, Any> {
        val result = LinkedHashMap(settings)
        val symbolKey = result.remove(KEY_SYMBOL_KEY)
        if (symbolKey is Boolean && KEY_COMBINED_KEY_MODE !in result) {
            result[KEY_COMBINED_KEY_MODE] = combinedKeyModeFromLegacy(symbolKey)
        }
        val apostropheKey = result.remove(KEY_LEGACY_APOSTROPHE_KEY)
        if (apostropheKey is Boolean && KEY_APOSTROPHE_KEY_MODE !in result) {
            result[KEY_APOSTROPHE_KEY_MODE] = apostropheKeyModeFromLegacy(apostropheKey)
        }
        return result
    }
    
    /**
     * Loads the C-08 per-key secondary-symbol map, always [language]'s own bundled default - no longer
     * user-configurable (the former per-key override editor combined incorrectly with a per-language
     * default, silently reintroducing cross-language hint bleed the moment any single symbol was
     * customised, so it was removed entirely rather than fixed; see D-281 for the per-language default
     * mechanism itself).
     *
     * D-513: for the Latin layouts (QWERTY/QWERTZ/AZERTY, [LayoutRegistry.consumesLatinHintOverlay])
     * the language's own file is a hints DELTA against the compiled-in universal base - the
     * Alt-Belegungs-Reform's union merge ([LetterHints.unionMerge]), removals included, so English's
     * `a=;o=;u=;s=` keeps the German umlauts out entirely (§2.10) while every other Latin language's
     * own letters win their keys' corners. The non-Latin-layout languages (Greek, Cyrillic, Azerbaijani)
     * keep the pre-reform replace semantics - their letters pages receive no reform data (§2.12), and a
     * language without any hints file of its own still falls back to the compiled-in default there.
     *
     * @param context any valid context
     * @param language the language whose own default hint set to resolve; defaults to whichever language
     *        is currently active ([ActiveLanguageStore])
     * @return [language]'s merged per-key map, or the compiled-in default when [language] has none
     */
    fun loadLetterHints(context: Context, language: Language = ActiveLanguageStore.load(context)): Map<Char, String> {
        return LanguageResourceCaches.letterHints.getOrLoad(language) { readLetterHints(context, language) }
    }
    
    private fun readLetterHints(context: Context, language: Language): Map<Char, String> {
        val delta = LanguageLetterHintsLoader.loadDeltaFor(context, language)
        return if (LayoutRegistry.consumesLatinHintOverlay(language)) {
            LetterHints.unionMerge(KeyboardLayout.DEFAULT_LETTER_HINTS, delta)
        } else {
            delta.filterValues { it != null }.mapValues { it.value!! }.ifEmpty { KeyboardLayout.DEFAULT_LETTER_HINTS }
        }
    }
    
    /**
     * D-434: loads the §6 sentence-boundary abbreviation list, always [language]'s own default - not
     * user-configurable, mirroring [loadLetterHints]'s own per-language-default (not per-key-override)
     * philosophy (D-301's own rejected override editor).
     * 
     * @param context any valid context
     * @param language the language whose own abbreviation list to resolve; defaults to whichever language
     *        is currently active ([ActiveLanguageStore])
     * @return [language]'s own abbreviation set, or [Abbreviations.GERMAN] when [language] has none
     */
    fun loadAbbreviations(context: Context, language: Language = ActiveLanguageStore.load(context)): Set<String> {
        return LanguageResourceCaches.abbreviations.getOrLoad(language) {
            LanguageAbbreviationsLoader.loadFor(context, language) ?: Abbreviations.GERMAN
        }
    }
    
    /**
     * D-436: resolves [language]'s own [DiacriticFolding] (D-435's per-language seam) - a compiled-in
     * special case (currently only [DiacriticFoldingRegistry]'s `GERMAN -> Umlaut`) always wins when one
     * exists, since it can encode real algorithmic behaviour (D-204's ß dual-convention) a plain data table
     * cannot; otherwise [language]'s own installed/bundled `diacritics.tsv` ([LanguageDiacriticsLoader]) is
     * loaded into a [DataDiacriticFolding]; a language with neither gets [NoOpDiacriticFolding] - never
     * German's own map, which would help nothing for a language that does not have German's diacritics.
     * 
     * @param context any valid context
     * @param language the language whose own diacritic folding to resolve; defaults to whichever language
     *        is currently active ([ActiveLanguageStore])
     * @return [language]'s own [DiacriticFolding]
     */
    fun loadDiacriticFolding(context: Context, language: Language = ActiveLanguageStore.load(context)): DiacriticFolding {
        return LanguageResourceCaches.diacriticFolding.getOrLoad(language) { readDiacriticFolding(context, language) }
    }
    
    private fun readDiacriticFolding(context: Context, language: Language): DiacriticFolding {
        val hardcoded = DiacriticFoldingRegistry.foldingFor(language)
        if (hardcoded !== NoOpDiacriticFolding) {
            return hardcoded
        }
        val table = LanguageDiacriticsLoader.loadFor(context, language) ?: return NoOpDiacriticFolding
        return DataDiacriticFolding(table)
    }
    
    /**
     * Loads [languages]' hints, abbreviations and diacritic folding into the in-memory cache, so later
     * loads on the main thread do no file IO. Meant for a background thread.
     */
    fun prewarmLanguageResources(context: Context, languages: Collection<Language>) {
        languages.forEach { language ->
            loadLetterHints(context, language)
            loadAbbreviations(context, language)
            loadDiacriticFolding(context, language)
        }
    }
    
    /**
     * Keys in the default preferences file that are internal bookkeeping rather than settings: writing
     * them must not reload the configuration (see [affectsSettings]).
     */
    private val NON_SETTINGS_KEYS = setOf(
        KEY_LEARNED_WORD_EXPIRY_LAST_SWEEP,
        KEY_CALIBRATION_OFFERED,
        KEY_LEGACY_RESORT_DELAY,
        de.froehlichmedia.adaptkey.onboarding.OnboardingStore.KEY_COMPLETED,
        de.froehlichmedia.adaptkey.onboarding.OnboardingStore.KEY_STEP,
        de.froehlichmedia.adaptkey.onboarding.LlmPromotion.KEY_ENDED
    )
    
    /**
     * @param key the changed key as delivered by an [SharedPreferences.OnSharedPreferenceChangeListener]
     *        (null when the whole file was cleared)
     * @return whether a change of [key] can change [load]'s result - false for feature-tip flags,
     *         setup-wizard/calibration-offer flags and the expiry-sweep stamp
     */
    fun affectsSettings(key: String?): Boolean {
        if (key == null) {
            return true
        }
        return key !in NON_SETTINGS_KEYS && !key.startsWith(de.froehlichmedia.adaptkey.onboarding.FeatureTipStore.KEY_PREFIX)
    }
    
    /**
     * D-16: presets the default key enlargement from the chosen typing hand (T-04) - a left-hand typist
     * (left index finger or left thumb) gets the enlarged backspace (right side, the awkward reach), a
     * right-hand typist an enlarged shift (left side). Writing the preferences reaches the live keyboard via
     * the service's change listener; the user can still adjust both afterwards. TWO_THUMBS / UNKNOWN have no
     * natural asymmetry and leave the current settings untouched.
     * 
     * @param context any valid context
     * @param pattern the chosen typing pattern
     */
    fun applyPatternEnlargement(context: Context, pattern: TypingPattern) {
        val editor = prefs(context).edit()
        when (pattern) {
            TypingPattern.LEFT_INDEX_FINGER, TypingPattern.LEFT_THUMB -> {
                editor.putInt(KEY_BACKSPACE_EXTRA, DEF_BACKSPACE_EXTRA)
                editor.putInt(KEY_SHIFT_EXTRA, DEF_SHIFT_EXTRA)
            }
            
            TypingPattern.RIGHT_INDEX_FINGER, TypingPattern.RIGHT_THUMB -> {
                editor.putInt(KEY_SHIFT_EXTRA, DEF_BACKSPACE_EXTRA)
                editor.putInt(KEY_BACKSPACE_EXTRA, DEF_SHIFT_EXTRA)
            }
            
            TypingPattern.TWO_THUMBS, TypingPattern.UNKNOWN -> return
        }
        editor.apply()
    }
    
    private fun parseColor(value: String?): Int {
        if (value.isNullOrBlank() || value == NO_HIGHLIGHT_VALUE) {
            return SuggestionConfig.DEFAULT_HIGHLIGHT_COLOR
        }
        return runCatching { Color.parseColor(value) }.getOrDefault(SuggestionConfig.DEFAULT_HIGHLIGHT_COLOR)
    }
    
    /**
     * D-298: the C-04 "no highlighting" list entry's own stored value - folds [RawSettings.highlightEnabled]
     * into the single `c04_highlight_color` preference instead of a separate switch, since a colour picker
     * that already has to list every real choice can list "none" as one more of them just as easily.
     * 
     * Not private: [SettingsActivity.SettingsFragment] also needs it to recognise the sentinel when
     * colouring the C-04 preference row/dialog (D-302).
     */
    const val NO_HIGHLIGHT_VALUE = "none"
    
    /**
     * D-278/D-304: the settings screens' original single-page category/row order (now split over `res/xml/settings_*.xml`),
     * used by [exportableSettings] so an exported backup file's settings section reads in the same order the
     * user actually sees on screen, not [SharedPreferences.getAll]'s own arbitrary hash order. Every key in
     * [EXPORT_EXCLUDED_KEYS] is deliberately absent - see that set's own KDoc for why.
     */
    private val EXPORT_SETTINGS_KEY_ORDER: List<String> = listOf(
        KEY_PENDING_BLACKLIST_EXPIRY_DAYS,
        KEY_LEARNED_WORD_EXPIRY_WINDOW,
        KEY_THOROUGH_STOCK_CLEANUP,
        KEY_SAVE_CREDENTIALS,
        KEY_CONTACTS_SUGGESTIONS_ENABLED,
        KEY_CONTACT_NAMES_ENABLED,
        KEY_CLIPBOARD_HISTORY,
        KEY_CLIPBOARD_RETENTION,
        KEY_AUTO_SPLIT_MODE,
        KEY_AUTOCORRECT_AGGRESSIVENESS,
        KEY_AUTO_MERGE_AGGRESSIVENESS,
        KEY_FOREIGN_WORDS,
        KEY_SECOND_LANGUAGE,
        KEY_SUSTAINED_LANGUAGE_SWITCH_THRESHOLD,
        KEY_LAYOUT_FOLLOWS_EXPLICIT_LANGUAGE_SWITCH,
        KEY_DOUBLE_TAP_BACKSPACE_UNDO,
        KEY_DOUBLE_SPACE_PERIOD,
        KEY_HIGHLIGHT_COLOR,
        KEY_RESORT_DELAY,
        KEY_MAX_SUGGESTIONS,
        KEY_SHOW_VERBATIM_CHIP,
        KEY_SHOW_EMOJI_CHIPS,
        KEY_AUTO_CAPITALISATION,
        KEY_COMMA_LINE_NOT_SENTENCE_START,
        KEY_SHIFT_GRACE,
        KEY_LLM_ENABLED,
        KEY_PROOFREAD_SHOWS_ORIGINAL,
        KEY_LONGPRESS_DELAY,
        KEY_ALT_POPUP_HYSTERESIS_DP,
        KEY_DOUBLE_TAP_DELAY,
        KEY_BACKSPACE_STICKY_ENABLED,
        KEY_TOUCH_LEARNING_ENABLED,
        KEY_CURSOR_CONTROL_ENABLED,
        KEY_SURFACE_SWIPE_ENABLED,
        KEY_SWIPE_DOWN_DISMISS_ENABLED,
        KEY_GLIDE_TYPING_ENABLED,
        KEY_SPACE_SWIPE_SCALE,
        KEY_FIELD_SWIPE_SCALE,
        KEY_BACKSPACE_REPEAT_INITIAL_DELAY,
        KEY_BACKSPACE_REPEAT_SPEED,
        KEY_KEYBOARD_SKIN,
        KEY_NUMBER_ROW,
        KEY_APOSTROPHE_KEY_MODE,
        KEY_COMBINED_KEY_MODE,
        KEY_SHOW_BOTTOM_ROW_EMOJI_KEY,
        KEY_ENTER_DICTATION,
        KEY_ALT_HINTS_VISIBLE,
        KEY_SPACE_BELOW_NUMBER_ROW,
        KEY_SPACE_ABOVE_SPACE_ROW,
        KEY_COMMA_WEIGHT,
        KEY_PERIOD_WEIGHT,
        KEY_BACKSPACE_EXTRA,
        KEY_SHIFT_EXTRA,
        KEY_KEYBOARD_HEIGHT,
        KEY_SPLIT_MODE,
        KEY_BOTTOM_INSET_MODE,
        KEY_KEY_SOUND,
        KEY_KEY_HAPTICS,
        KEY_CAPS_LOCK_HAPTICS
    )
    
    /**
     * D-304: stored keys in this default preferences file that must never leave this device via export -
     * either a per-device debugging aid ([KEY_DIAGNOSTIC_LOG_ENABLED]) or internal one-time-offer bookkeeping
     * ([KEY_CALIBRATION_OFFERED], whose own underlying data - [de.froehlichmedia.adaptkey.touch.OffsetStore] -
     * lives in a wholly separate, never-exported preferences file anyway; importing this flag alone would
     * only ever suppress the one-time K-01 offer on a device that has none of the calibration data behind it).
     * 
     * Not private: [de.froehlichmedia.adaptkey.backup.BackupImporter] also excludes these, for defence in
     * depth against a pre-D-304 export file or a hand-edited one that still carries either key.
     */
    val EXPORT_EXCLUDED_KEYS = setOf(
        KEY_DIAGNOSTIC_LOG_ENABLED, KEY_DIAGNOSTIC_LOG_INCOGNITO_LOGGING, KEY_CALIBRATION_OFFERED,
        KEY_LEARNED_WORD_EXPIRY_LAST_SWEEP, de.froehlichmedia.adaptkey.onboarding.OnboardingStore.KEY_STEP,
        de.froehlichmedia.adaptkey.onboarding.LlmPromotion.KEY_ENDED
    )
    
    /**
     * D-561: the key prefix of the feature-tip flags
     * ([de.froehlichmedia.adaptkey.onboarding.FeatureTipStore.KEY_PREFIX] - one-shot announcement
     * bookkeeping in the same default preferences file, never-exported for the same class of reason
     * as [KEY_CALIBRATION_OFFERED] above: a freshly set-up device is meant to re-show the tips,
     * deliberate re-discovery rather than carried state). Matched by PREFIX rather than added to
     * [EXPORT_EXCLUDED_KEYS] key by key, because the unknown-key fallthrough in [exportableSettings]
     * would otherwise carry every future tip id's flag into the backup until someone remembered to
     * extend that list.
     */
    private val EXPORT_EXCLUDED_KEY_PREFIXES = setOf(de.froehlichmedia.adaptkey.onboarding.FeatureTipStore.KEY_PREFIX)
    
    /**
     * D-278/D-304: every currently-stored preference value meant for the export/import backup (§21), in
     * [EXPORT_SETTINGS_KEY_ORDER]'s own display order - [de.froehlichmedia.adaptkey.backup.BackupExporter]'s
     * source for the bundle's settings section, replacing a raw [SharedPreferences.getAll] dump (whose
     * iteration order is an implementation-detail hash order, not the settings screen's own order, and would
     * carry every one of [EXPORT_EXCLUDED_KEYS] along with everything else).
     * 
     * Any stored key this build's [EXPORT_SETTINGS_KEY_ORDER] does not (yet) list, and that is not one of
     * [EXPORT_EXCLUDED_KEYS] or [EXPORT_EXCLUDED_KEY_PREFIXES] either - a future preference this list has not
     * been updated for, or a stray leftover from a removed one - is still included, appended afterwards in
     * alphabetical order, so a gap in that list can never silently drop data from an export.
     * 
     * @param context any valid context
     * @return the exportable settings, key-value pairs in display order
     */
    fun exportableSettings(context: Context): Map<String, Any> {
        val all = (prefs(context).all.filterValues { it != null }.mapValues { it.value as Any })
            .filterKeys { key -> EXPORT_EXCLUDED_KEY_PREFIXES.none { key.startsWith(it) } } -
            EXPORT_EXCLUDED_KEYS
        val result = LinkedHashMap<String, Any>()
        EXPORT_SETTINGS_KEY_ORDER.forEach { key -> all[key]?.let { result[key] = it } }
        (all.keys - result.keys).sorted().forEach { key -> result[key] = all.getValue(key) }
        return result
    }
}
