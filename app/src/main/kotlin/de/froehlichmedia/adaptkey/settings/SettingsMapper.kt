// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import de.froehlichmedia.adaptkey.capitalisation.Abbreviations
import de.froehlichmedia.adaptkey.dictionary.AutoMergeAggressiveness
import de.froehlichmedia.adaptkey.dictionary.AutoSplitMode
import de.froehlichmedia.adaptkey.dictionary.AutocorrectAggressiveness
import de.froehlichmedia.adaptkey.clipboard.ClipboardRetention
import de.froehlichmedia.adaptkey.dictionary.LearnedWordExpiryWindow
import de.froehlichmedia.adaptkey.keyboard.ApostropheKeyMode
import de.froehlichmedia.adaptkey.keyboard.BackspaceRepeat
import de.froehlichmedia.adaptkey.keyboard.BottomInsetMode
import de.froehlichmedia.adaptkey.keyboard.CombinedKeyMode
import de.froehlichmedia.adaptkey.keyboard.KeyProportions
import de.froehlichmedia.adaptkey.keyboard.KeyboardHeightPreset
import de.froehlichmedia.adaptkey.keyboard.SplitMode
import de.froehlichmedia.adaptkey.language.ForeignWordLevel
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.keyboard.KeyboardLayout
import de.froehlichmedia.adaptkey.suggestion.SuggestionConfig
import de.froehlichmedia.adaptkey.theme.KeyboardSkin

/**
 * Raw, primitive settings values exactly as read from persistent storage, before validation.
 * 
 * Each field defaults to its spec default, so a freshly installed app (no stored values) resolves to
 * [AdaptSettings.DEFAULT]. The float weights are already decoded from their slider integer encoding by
 * the storage layer; clamping into the spec ranges is the job of [SettingsMapper], keeping this a plain
 * value holder.
 */
data class RawSettings(
    val commaWeight: Float = KeyProportions.DEFAULT.commaWeight,
    val periodWeight: Float = KeyProportions.DEFAULT.periodWeight,
    val backspaceExtra: Float = KeyProportions.DEFAULT.backspaceExtra,
    val shiftExtra: Float = KeyProportions.DEFAULT.shiftExtra,
    val maxSuggestions: Int = SuggestionConfig().maxSuggestions,
    val reSortDelayMs: Long = SuggestionConfig().reSortDelayMs,
    val highlightEnabled: Boolean = SuggestionConfig().highlightEnabled,
    val highlightColor: Int = SuggestionConfig.DEFAULT_HIGHLIGHT_COLOR,
    val showVerbatimChip: Boolean = SuggestionConfig().showVerbatimChip,
    val showEmojiChips: Boolean = SuggestionConfig().showEmojiChips,
    val llmEnabled: Boolean = true,
    val proofreadShowsOriginal: Boolean = true,
    val showNumberRow: Boolean = true,
    val letterHints: Map<Char, String> = KeyboardLayout.DEFAULT_LETTER_HINTS,
    val abbreviations: Set<String> = Abbreviations.GERMAN,
    val shiftGraceWindowMs: Long = AdaptSettings.DEFAULT_SHIFT_GRACE_WINDOW_MS,
    val commaLineNotSentenceStart: Boolean = true,
    val keySoundEnabled: Boolean = false,
    val keyHapticsEnabled: Boolean = false,
    val longPressDelayMs: Long = AdaptSettings.DEFAULT_LONGPRESS_DELAY_MS,
    val doubleTapDelayMs: Long = AdaptSettings.DEFAULT_DOUBLE_TAP_DELAY_MS,
    val capsLockHapticsEnabled: Boolean = true,
    val extraSpaceBelowNumberRowDp: Int = AdaptSettings.DEFAULT_EXTRA_SPACING_DP,
    val extraSpaceAboveSpaceRowDp: Int = AdaptSettings.DEFAULT_EXTRA_SPACING_DP,
    
    /**
     * D-507: the combined-key mode's stored string, or null while the preference has never been written.
     * When non-null it wins over [symbolKeyEnabled] below (that legacy boolean is only read for the
     * one-time migration - see [SettingsMapper.toCombinedKeyMode]).
     */
    val combinedKeyModeKey: String? = null,
    
    /**
     * D-59's pre-D-507 stored boolean, kept as the migration source (and for old backups that still
     * import it): true = `?123` toggle, false = hidden. Never consulted once [combinedKeyModeKey] exists.
     */
    val symbolKeyEnabled: Boolean = true,
    val diagnosticLogEnabled: Boolean = false,
    val diagnosticLogIncognitoLogging: Boolean = false, // D-675: default off, see AdaptSettings
    val pendingBlacklistExpiryDays: Int = AdaptSettings.DEFAULT_PENDING_BLACKLIST_EXPIRY_DAYS,
    val saveCredentials: Boolean = true,
    val contactsSuggestionsEnabled: Boolean = false,
    val contactNamesEnabled: Boolean = false,
    val autoCapitalisation: Boolean = true, // D-500/C-28: the §6 auto-capitalisation switch (default on)
    val doubleTapBackspaceUndo: Boolean = true, // D-490: the D-348 revert is the fresh-install default
    val doubleSpacePeriod: Boolean = true, // D-670/C-29: the double-space → period gesture (default on)
    val backspaceStickyEnabled: Boolean = true,
    val touchLearningEnabled: Boolean = true,
    val autoSplitModeKey: String? = null,
    val autocorrectAggressivenessKey: String? = null,
    val autoMergeAggressivenessKey: String? = null,
    val sustainedLanguageSwitchThreshold: Int = AdaptSettings.DEFAULT_SUSTAINED_LANGUAGE_SWITCH_THRESHOLD,
    val learnedWordExpiryWindowKey: String? = null,
    val clipboardHistoryEnabled: Boolean = false,
    val clipboardRetentionKey: String? = null,
    val cursorControlEnabled: Boolean = true,
    val surfaceSwipeEnabled: Boolean = true,
    val swipeDownDismissEnabled: Boolean = true,
    val glideTypingEnabled: Boolean = false,
    val spaceSwipeScalePercent: Int = AdaptSettings.DEFAULT_SPACE_SWIPE_SCALE,
    val fieldSwipeScalePercent: Int = AdaptSettings.DEFAULT_FIELD_SWIPE_SCALE,
    val backspaceRepeatInitialDelayMs: Long = AdaptSettings.DEFAULT_BACKSPACE_REPEAT_INITIAL_DELAY_MS,
    val backspaceRepeatSpeedKey: String? = null, // the repeat speed slider's stored percent ("100" = default)
    val bottomInsetModeKey: String? = null,
    /** D-681: the stored keyboard-height preset key, or null while it has never been written. */
    val keyboardHeightKey: String? = null,
    /** D-716: when to split a wide keyboard, null while it has never been written. */
    val splitModeKey: String? = null,
    /**
     * Where the apostrophe key is shown: the stored mode string, or null while it has never been written.
     * When non-null it wins over [legacyShowApostropheKey] (see [SettingsMapper.toApostropheKeyMode]).
     */
    val apostropheKeyModeKey: String? = null,
    
    /** D-515's legacy boolean (true = all layouts, false = English only), the migration source only. */
    val legacyShowApostropheKey: Boolean = false,
    /**
     * D-555: whether the letters page's bottom row carries the dedicated emoji key right of the
     * combined `!?#` key (default ON). Pure pass-through - the C-27=Emoji suppression is resolved
     * by the service, never here (the pure layer adds no logic).
     */
    val showBottomRowEmojiKey: Boolean = true,
    
    /**
     * D-686: whether the letters pages' enter key carries the dictation corner glyph and its
     * long-press hands off to the system's voice input (default ON). Pure pass-through - the
     * password-field suppression is resolved by the service, never here (the pure layer adds no
     * logic).
     */
    val enterDictation: Boolean = true,
    
    /** Whether the keys' corner alt-hint glyphs are drawn (default ON). Pure pass-through. */
    val showAltHints: Boolean = true,
    
    /**
     * D-614: the alt-popup selection hysteresis in dp (default 12). Pure pass-through - the clamp into
     * the 4-24 dp range happens in [SettingsMapper.toAdaptSettings], like every numeric value.
     */
    val altPopupHysteresisDp: Int = AdaptSettings.DEFAULT_ALT_POPUP_HYSTERESIS_DP,
    
    /**
     * D-615: whether an explicit language switch (G-01 space swipe, D-502 fresh-install adoption) takes
     * the new language's own physical layout with it (default on). Pure pass-through - see
     * [AdaptSettings.layoutFollowsExplicitLanguageSwitch] for the full semantics.
     */
    val layoutFollowsExplicitLanguageSwitch: Boolean = true,
    /** D-684: the stored level for foreign words; unknown or missing values resolve to [ForeignWordLevel.DEFAULT]. */
    val foreignWordLevelKey: String? = null,
    /** D-684: the code of the chosen second language, or null if the user made no choice. */
    val secondLanguageCode: String? = null,
    /** The stored keyboard skin key; unknown or missing values resolve to [KeyboardSkin.DEFAULT]. */
    val keyboardSkinKey: String? = null
)

/**
 * Pure, Android-free translation of persisted [RawSettings] into the validated [AdaptSettings] the
 * keyboard consumes. Every numeric value is clamped into the spec range (§10) before it reaches the
 * data-class init contracts, so an out-of-range or corrupt stored value degrades gracefully to the
 * nearest valid value instead of crashing. This object is the unit-tested core of the settings layer.
 */
object SettingsMapper {
    
    /** C-03 minimum maximum-suggestion count (D-399: widened from 6 to include 3, §10 recommended range). */
    const val MIN_MAX_SUGGESTIONS = 3
    
    /** C-03 maximum maximum-suggestion count (§10 recommended range 6-10). */
    const val MAX_MAX_SUGGESTIONS = 10
    
    /** C-02 minimum re-sort delay in ms (§10). */
    const val MIN_RESORT_DELAY_MS = 0L
    
    /** C-02 maximum re-sort delay in ms (§10). */
    const val MAX_RESORT_DELAY_MS = 600L
    
    /** C-07 minimum shift grace window in ms (§10). */
    const val MIN_SHIFT_GRACE_MS = 0L
    
    /** C-07 maximum shift grace window in ms (§10). */
    const val MAX_SHIFT_GRACE_MS = 500L
    
    /** D-32/D-637 minimum long-press delay in ms (80: the swipe's protection is the smear-tolerance chain, not the delay). */
    const val MIN_LONGPRESS_DELAY_MS = 80L
    
    /** D-32 maximum long-press delay in ms. */
    const val MAX_LONGPRESS_DELAY_MS = 600L
    
    /** D-614 minimum alt-popup selection hysteresis in dp (still above mere sensor noise). */
    const val MIN_ALT_POPUP_HYSTERESIS_DP = 4
    
    /** D-614 maximum alt-popup selection hysteresis in dp (nearly a whole minimal cell's width). */
    const val MAX_ALT_POPUP_HYSTERESIS_DP = 24
    
    /** Minimum double-tap delay in ms (the generic window shared by G-05/D-348/D-361, see [AdaptSettings.DEFAULT_DOUBLE_TAP_DELAY_MS]). */
    const val MIN_DOUBLE_TAP_DELAY_MS = 200L
    
    /** Maximum double-tap delay in ms (the generic window shared by G-05/D-348/D-361, see [AdaptSettings.DEFAULT_DOUBLE_TAP_DELAY_MS]). */
    const val MAX_DOUBLE_TAP_DELAY_MS = 800L
    
    /** D-508 minimum swipe travel scaling (space and field) in percent. */
    const val MIN_SWIPE_SCALE_PERCENT = 80
    
    /** D-508 maximum swipe travel scaling (space and field) in percent. */
    const val MAX_SWIPE_SCALE_PERCENT = 160
    
    /** D-508 minimum backspace repeat initial delay in ms. */
    const val MIN_BACKSPACE_REPEAT_INITIAL_DELAY_MS = 200L
    
    /** D-508 maximum backspace repeat initial delay in ms. */
    const val MAX_BACKSPACE_REPEAT_INITIAL_DELAY_MS = 800L
    
    /** D-55 minimum extra row spacing in dp. */
    const val MIN_EXTRA_SPACING_DP = 0
    
    /** D-55 maximum extra row spacing in dp. */
    const val MAX_EXTRA_SPACING_DP = 25
    
    /** D-177 minimum pending-blacklist expiry, in days. */
    const val MIN_PENDING_BLACKLIST_EXPIRY_DAYS = 1
    
    /** D-177 maximum pending-blacklist expiry, in days. */
    const val MAX_PENDING_BLACKLIST_EXPIRY_DAYS = 30
    
    /** D-398 minimum sustained-foreign-language-switch threshold - 0 disables the automatic switch. */
    const val MIN_SUSTAINED_LANGUAGE_SWITCH_THRESHOLD = 0
    
    /** D-398 maximum sustained-foreign-language-switch threshold. */
    const val MAX_SUSTAINED_LANGUAGE_SWITCH_THRESHOLD = 8
    
    /** C-01 lower bound for the comma / full-stop weights. */
    const val MIN_PUNCT_WEIGHT = 0.5f
    
    /** C-01 upper bound for the comma / full-stop weights. */
    const val MAX_PUNCT_WEIGHT = 3.0f
    
    /** C-01 lower bound for the backspace surcharge (L-04). */
    const val MIN_BACKSPACE_EXTRA = 0.0f
    
    /** C-01 upper bound for the backspace surcharge (L-04). */
    const val MAX_BACKSPACE_EXTRA = 0.5f
    
    /**
     * Maps the C-01 weights, clamping each into its keyboard-sane range. Only the three spec-listed
     * configurable weights (comma, full stop, backspace surcharge) plus D-16's shift surcharge are
     * mapped; the space bar's weight is no longer among them - D-638 removed its slider and
     * [KeyProportions] pins it to its default, so nothing here feeds it.
     *
     * @param raw the raw stored values
     * @return a valid [KeyProportions]
     */
    fun toKeyProportions(raw: RawSettings): KeyProportions {
        return KeyProportions(
            commaWeight = raw.commaWeight.coerceIn(MIN_PUNCT_WEIGHT, MAX_PUNCT_WEIGHT),
            periodWeight = raw.periodWeight.coerceIn(MIN_PUNCT_WEIGHT, MAX_PUNCT_WEIGHT),
            backspaceExtra = raw.backspaceExtra.coerceIn(MIN_BACKSPACE_EXTRA, MAX_BACKSPACE_EXTRA),
            shiftExtra = raw.shiftExtra.coerceIn(MIN_BACKSPACE_EXTRA, MAX_BACKSPACE_EXTRA)
        )
    }
    
    /**
     * Maps the C-02 / C-03 / C-04 suggestion settings, clamping the count and the delay into their
     * spec ranges. Any int is a valid ARGB highlight colour, so it is passed through unchanged.
     * 
     * @param raw the raw stored values
     * @return a valid [SuggestionConfig]
     */
    fun toSuggestionConfig(raw: RawSettings): SuggestionConfig {
        return SuggestionConfig(
            maxSuggestions = raw.maxSuggestions.coerceIn(MIN_MAX_SUGGESTIONS, MAX_MAX_SUGGESTIONS),
            reSortDelayMs = raw.reSortDelayMs.coerceIn(MIN_RESORT_DELAY_MS, MAX_RESORT_DELAY_MS),
            highlightEnabled = raw.highlightEnabled,
            highlightColor = raw.highlightColor,
            showVerbatimChip = raw.showVerbatimChip,
            showEmojiChips = raw.showEmojiChips
        )
    }
    
    /**
     * Clamps the C-07 shift grace window into its spec range (0-500 ms).
     * 
     * @param raw the raw stored values
     * @return the clamped grace window in ms
     */
    fun shiftGraceWindowMs(raw: RawSettings): Long {
        return raw.shiftGraceWindowMs.coerceIn(MIN_SHIFT_GRACE_MS, MAX_SHIFT_GRACE_MS)
    }
    
    /**
     * Resolves the apostrophe-key mode. A stored value always wins (clamped via [ApostropheKeyMode.fromKey]);
     * only while it has never been written does D-515's legacy boolean decide (true = [ApostropheKeyMode.ALL],
     * false = [ApostropheKeyMode.ENGLISH_ONLY], the default).
     *
     * @param raw the raw stored values
     * @return the resolved [ApostropheKeyMode]
     */
    fun toApostropheKeyMode(raw: RawSettings): ApostropheKeyMode {
        return if (raw.apostropheKeyModeKey == null) {
            if (raw.legacyShowApostropheKey) ApostropheKeyMode.ALL else ApostropheKeyMode.DEFAULT
        } else {
            ApostropheKeyMode.fromKey(raw.apostropheKeyModeKey)
        }
    }
    
    /**
     * Resolves the D-507 combined-key mode. A stored D-507 value always wins (clamped via
     * [CombinedKeyMode.fromKey]); only while it has never been written does D-59's legacy boolean decide,
     * whose two states map losslessly onto the new enum (true = `?123` toggle, false = hidden). A fresh
     * install with neither value stored gets the default, which the legacy `true` branch reproduces
     * anyway - so all three shapes converge on the same default.
     * 
     * @param raw the raw stored values
     * @return the resolved [CombinedKeyMode]
     */
    fun toCombinedKeyMode(raw: RawSettings): CombinedKeyMode {
        return if (raw.combinedKeyModeKey == null) {
            if (raw.symbolKeyEnabled) CombinedKeyMode.DEFAULT else CombinedKeyMode.OFF
        } else {
            CombinedKeyMode.fromKey(raw.combinedKeyModeKey)
        }
    }
    
    /**
     * Resolves the D-352 auto-split mode, falling back to the spec default for an unknown, blank or
     * missing stored value (the validation point for this enum-valued setting).
     * 
     * @param raw the raw stored values
     * @return the resolved [AutoSplitMode]
     */
    fun toAutoSplitMode(raw: RawSettings): AutoSplitMode {
        return AutoSplitMode.fromKey(raw.autoSplitModeKey)
    }
    
    /**
     * Resolves the D-353 autocorrect aggressiveness, falling back to the spec default for an unknown,
     * blank or missing stored value (the validation point for this enum-valued setting).
     * 
     * @param raw the raw stored values
     * @return the resolved [AutocorrectAggressiveness]
     */
    fun toAutocorrectAggressiveness(raw: RawSettings): AutocorrectAggressiveness {
        return AutocorrectAggressiveness.fromKey(raw.autocorrectAggressivenessKey)
    }
    
    /**
     * Resolves the D-391 auto-merge aggressiveness, falling back to the spec default for an unknown, blank
     * or missing stored value (the validation point for this enum-valued setting) - the same fallback
     * [AutoMergeAggressiveness.OFF_KEY] itself resolves to, since [toAutoMergeEnabled] is the single place
     * that decides whether the mechanism runs at all.
     * 
     * @param raw the raw stored values
     * @return the resolved [AutoMergeAggressiveness]
     */
    fun toAutoMergeAggressiveness(raw: RawSettings): AutoMergeAggressiveness {
        return AutoMergeAggressiveness.fromKey(raw.autoMergeAggressivenessKey)
    }
    
    /**
     * D-391: whether the cross-word fusion mechanism may ever silently apply - true only for an explicit,
     * real level ([AutoMergeAggressiveness.CAUTIOUS]/`MEDIUM`/`AGGRESSIVE`). Deliberately the *opposite*
     * fail-safe direction from [toAutocorrectEnabled]: a missing/null stored value here means "never
     * touched this setting", which must default to **off** (a brand-new, undevice-tested mechanism that
     * rewrites already-committed text), not silently on - see [AutoMergeAggressiveness]'s own KDoc.
     * 
     * @param raw the raw stored values
     * @return true only when the stored value names a real level, never for null/blank/"off"/unrecognised
     */
    fun toAutoMergeEnabled(raw: RawSettings): Boolean {
        val key = raw.autoMergeAggressivenessKey?.trim()
        return key != null && !key.equals(AutoMergeAggressiveness.OFF_KEY, ignoreCase = true)
    }
    
    /**
     * Resolves the D-389 learned-word expiry window, falling back to the spec default for an unknown,
     * blank or missing stored value (the validation point for this enum-valued setting).
     * 
     * @param raw the raw stored values
     * @return the resolved [LearnedWordExpiryWindow]
     */
    fun toLearnedWordExpiryWindow(raw: RawSettings): LearnedWordExpiryWindow {
        return LearnedWordExpiryWindow.fromKey(raw.learnedWordExpiryWindowKey)
    }
    
    /**
     * D-407: whether autocorrect may ever silently apply a correction - derived from the *same* raw C-22
     * value [toAutocorrectAggressiveness] resolves, not a separate stored toggle any more (D-234's original,
     * now-merged setting). False only for the literal [AutocorrectAggressiveness.OFF_KEY]; every other
     * value (including unrecognised/corrupt ones, which [toAutocorrectAggressiveness] already degrades to
     * [AutocorrectAggressiveness.DEFAULT]) leaves autocorrect enabled, matching D-234's own original
     * fail-safe default.
     * 
     * @param raw the raw stored values
     * @return true unless the stored value is exactly "off"
     */
    fun toAutocorrectEnabled(raw: RawSettings): Boolean {
        return raw.autocorrectAggressivenessKey?.trim()?.equals(AutocorrectAggressiveness.OFF_KEY, ignoreCase = true) != true
    }
    
    /**
     * Resolves the full validated configuration. An empty per-key hint map falls back to the default
     * mapping so the keyboard never ends up with no secondary symbols at all; an empty abbreviation set
     * (D-434) falls back to [Abbreviations.GERMAN] the same way, so sentence-boundary detection never ends
     * up with none at all either.
     * 
     * @param raw the raw stored values
     * @return the validated [AdaptSettings]
     */
    fun toAdaptSettings(raw: RawSettings): AdaptSettings {
        val hints = raw.letterHints.takeIf { it.isNotEmpty() } ?: KeyboardLayout.DEFAULT_LETTER_HINTS
        return AdaptSettings(
            keyProportions = toKeyProportions(raw),
            suggestionConfig = toSuggestionConfig(raw),
            showNumberRow = raw.showNumberRow,
            letterHints = hints,
            abbreviations = raw.abbreviations.takeIf { it.isNotEmpty() } ?: Abbreviations.GERMAN,
            shiftGraceWindowMs = shiftGraceWindowMs(raw),
            commaLineNotSentenceStart = raw.commaLineNotSentenceStart,
            llmEnabled = raw.llmEnabled,
            proofreadShowsOriginal = raw.proofreadShowsOriginal,
            keySoundEnabled = raw.keySoundEnabled,
            keyHapticsEnabled = raw.keyHapticsEnabled,
            longPressDelayMs = raw.longPressDelayMs.coerceIn(MIN_LONGPRESS_DELAY_MS, MAX_LONGPRESS_DELAY_MS),
            doubleTapDelayMs = raw.doubleTapDelayMs.coerceIn(MIN_DOUBLE_TAP_DELAY_MS, MAX_DOUBLE_TAP_DELAY_MS),
            capsLockHapticsEnabled = raw.capsLockHapticsEnabled,
            extraSpaceBelowNumberRowDp = raw.extraSpaceBelowNumberRowDp.coerceIn(MIN_EXTRA_SPACING_DP, MAX_EXTRA_SPACING_DP),
            extraSpaceAboveSpaceRowDp = raw.extraSpaceAboveSpaceRowDp.coerceIn(MIN_EXTRA_SPACING_DP, MAX_EXTRA_SPACING_DP),
            combinedKeyMode = toCombinedKeyMode(raw),
            diagnosticLogEnabled = raw.diagnosticLogEnabled,
            diagnosticLogIncognitoLogging = raw.diagnosticLogIncognitoLogging,
            pendingBlacklistExpiryDays = raw.pendingBlacklistExpiryDays.coerceIn(MIN_PENDING_BLACKLIST_EXPIRY_DAYS, MAX_PENDING_BLACKLIST_EXPIRY_DAYS),
            saveCredentials = raw.saveCredentials,
            contactsSuggestionsEnabled = raw.contactsSuggestionsEnabled,
            contactNamesEnabled = raw.contactNamesEnabled,
            autocorrectEnabled = toAutocorrectEnabled(raw),
            autoCapitalisation = raw.autoCapitalisation,
            doubleTapBackspaceUndo = raw.doubleTapBackspaceUndo,
            doubleSpacePeriod = raw.doubleSpacePeriod,
            backspaceStickyEnabled = raw.backspaceStickyEnabled,
            touchLearningEnabled = raw.touchLearningEnabled,
            autoSplitMode = toAutoSplitMode(raw),
            autocorrectAggressiveness = toAutocorrectAggressiveness(raw),
            autoMergeEnabled = toAutoMergeEnabled(raw),
            autoMergeAggressiveness = toAutoMergeAggressiveness(raw),
            sustainedLanguageSwitchThreshold = raw.sustainedLanguageSwitchThreshold.coerceIn(
                MIN_SUSTAINED_LANGUAGE_SWITCH_THRESHOLD, MAX_SUSTAINED_LANGUAGE_SWITCH_THRESHOLD
            ),
            learnedWordExpiryWindow = toLearnedWordExpiryWindow(raw),
            clipboardRetention = if (raw.clipboardHistoryEnabled) ClipboardRetention.fromKey(raw.clipboardRetentionKey) else null,
            cursorControlEnabled = raw.cursorControlEnabled,
            surfaceSwipeEnabled = raw.surfaceSwipeEnabled,
            swipeDownDismissEnabled = raw.swipeDownDismissEnabled,
            glideTypingEnabled = raw.glideTypingEnabled,
            spaceSwipeScalePercent = raw.spaceSwipeScalePercent.coerceIn(MIN_SWIPE_SCALE_PERCENT, MAX_SWIPE_SCALE_PERCENT),
            fieldSwipeScalePercent = raw.fieldSwipeScalePercent.coerceIn(MIN_SWIPE_SCALE_PERCENT, MAX_SWIPE_SCALE_PERCENT),
            backspaceRepeatInitialDelayMs = raw.backspaceRepeatInitialDelayMs.coerceIn(
                MIN_BACKSPACE_REPEAT_INITIAL_DELAY_MS, MAX_BACKSPACE_REPEAT_INITIAL_DELAY_MS
            ),
            backspaceRepeatSpeedPercent = BackspaceRepeat.speedPercentFromKey(raw.backspaceRepeatSpeedKey),
            bottomInsetMode = BottomInsetMode.fromKey(raw.bottomInsetModeKey),
            keyboardHeight = KeyboardHeightPreset.fromKey(raw.keyboardHeightKey),
            splitMode = SplitMode.fromKey(raw.splitModeKey),
            apostropheKeyMode = toApostropheKeyMode(raw),
            showBottomRowEmojiKey = raw.showBottomRowEmojiKey,
            enterDictation = raw.enterDictation,
            showAltHints = raw.showAltHints,
            altPopupHysteresisDp = raw.altPopupHysteresisDp.coerceIn(MIN_ALT_POPUP_HYSTERESIS_DP, MAX_ALT_POPUP_HYSTERESIS_DP),
            layoutFollowsExplicitLanguageSwitch = raw.layoutFollowsExplicitLanguageSwitch,
            foreignWordLevel = ForeignWordLevel.fromKey(raw.foreignWordLevelKey),
            secondLanguage = raw.secondLanguageCode?.let(Language::fromCode),
            keyboardSkin = KeyboardSkin.fromKey(raw.keyboardSkinKey)
        )
    }
}
