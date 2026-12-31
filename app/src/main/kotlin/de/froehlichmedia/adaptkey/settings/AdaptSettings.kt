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
 * Fully resolved and validated keyboard configuration (C-01 … C-10).
 * 
 * This is the bundle the running keyboard consumes: it is produced from the raw, persisted values by
 * [SettingsMapper], which clamps every value into the spec ranges (§10) so a corrupt or out-of-range
 * stored value can never violate the data-class init contracts of [KeyProportions] / [SuggestionConfig].
 * C-05 (the blacklist) lives in the SQLite dictionary, not here.
 * 
 * @property keyProportions the key-proportion configuration (C-01)
 * @property suggestionConfig the suggestion-bar configuration (C-02 / C-03 / C-04)
 * @property showNumberRow whether the persistent number row is shown (C-09)
 * @property letterHints the per-letter secondary-symbol map (C-08), always the active language's own
 *           bundled default - no longer user-configurable
 * @property abbreviations D-434: the active language's own §6 sentence-boundary abbreviation list (e.g.
 *           German's `usw.`/`bzgl.`) - always the active language's own bundled/installed default, never
 *           user-configurable, mirroring [letterHints]. Falls back to [Abbreviations.GERMAN] for a language
 *           with no abbreviation file of its own, exactly like [letterHints] falls back to
 *           [KeyboardLayout.DEFAULT_LETTER_HINTS] - before D-434 this fallback was not a fallback at all but
 *           the *only* behaviour, unconditionally, regardless of the active language.
 * @property shiftGraceWindowMs the shift grace window against surprising field capitalisation (C-07,
 *           0-500 ms); persisted only, the consuming logic does not exist yet
 * @property commaLineNotSentenceStart whether the content line after a comma-terminated line is not a
 *           sentence start (§6, e-mail salutation; C-10, default on)
 * @property llmEnabled D-694: the one switch for the mini-LLM, in the settings and in the extra row (default on; without an
 *           installed model it has no effect)
 * @property proofreadShowsOriginal D-673: whether the proofreading panel shows the original of a corrected word struck through in
 *           front of it (default on)
 * @property keySoundEnabled whether a click sound plays on each key press (D-05, default off)
 * @property keyHapticsEnabled whether a short vibration fires on each key press (D-06, default off)
 * @property extraSpaceBelowNumberRowDp extra vertical spacing (dp) inserted below the number row (D-55,
 *           0-25, default 7), to cut mis-taps between the digits and the top letter row
 * @property extraSpaceAboveSpaceRowDp extra vertical spacing (dp) inserted above the space/enter row
 *           (D-55, 0-25, default 7), to cut accidental Enter presses
 * @property combinedKeyMode D-507: what the bottom-row combined key's slot carries (default
 *           [CombinedKeyMode.DEFAULT], the `?123` toggle) - the numeric/symbol layer, the emoji panel, or
 *           nothing (key drawn blank, slot kept). Replaces D-59's boolean; the legacy stored value is
 *           migrated on load. The §48 settings row's emoji button is unaffected either way (unconditionally
 *           visible, deliberately redundant alongside the emoji slot).
 * @property diagnosticLogEnabled D-139/D-110: whether the in-memory diagnostic log records while typing
 *           (default off - it captures raw composing/committed text). A rolling 5-minute window
 *           ([de.froehlichmedia.adaptkey.diagnostics.DiagnosticLog]), never written to disk, viewable and
 *           shareable from Settings - an alternative to `adb logcat` that needs no PC/USB tether.
 * @property pendingBlacklistExpiryDays D-177: how long a word stays provisionally forgotten
 *           ([de.froehlichmedia.adaptkey.dictionary.DictionaryStore.markPendingBlacklist]) before the
 *           mark simply expires unused, rather than ever becoming a real, permanent blacklist entry -
 *           default 7 days. Exposed as a setting mainly so the mechanism itself is discoverable, not
 *           because frequent retuning is expected once a value has proven itself.
 * @property saveCredentials D-190/D-224: whether [de.froehlichmedia.adaptkey.AdaptKeyService.captureCredentialIfLoginField]
 *           is allowed to run at all (default **on**, matching every other toggle's own "on = feature
 *           active" convention - renamed from the original, inverted `neverRecordCredentials`, whose "on
 *           means suppressed" phrasing read backwards next to every other setting in this screen). Never
 *           affects PASSWORD fields, which are never recorded regardless of this setting; only gates
 *           whether a recognised username/email value gets saved for later suggestion. Already-saved
 *           values keep being suggested either way - turning this off only stops new ones from being added.
 * @property contactsSuggestionsEnabled D-191: whether the address book's own email addresses are merged
 *           into the EMAIL-field credential suggestion list - default **off**, opt-in only. The user's
 *           stated preference, not a live permission check by itself; every actual read still re-checks
 *           `READ_CONTACTS` at the point of use (defence in depth against a permission revoked externally
 *           after this was turned on). Contacts are read fresh at suggestion time and never persisted -
 *           storing them locally would be redundant with the address book itself.
 * @property contactNamesEnabled whether address-book names are known words for suggestion and
 *           correction in every language (default **off**, opt-in, needs `READ_CONTACTS`). The names
 *           are held in memory only - never written to the dictionary database or a backup.
 * @property autocorrectEnabled D-234/D-407: whether a commit may ever silently replace what was typed -
 *           diacritic restoration, dictionary/raw-coordinate autocorrect, and the A-05/A-06 retroactive
 *           split/merge (default **on**). D-407: no longer its own stored toggle - derived from
 *           [autocorrectAggressiveness]'s own raw stored value being exactly C-22's "Off" position
 *           ([de.froehlichmedia.adaptkey.dictionary.AutocorrectAggressiveness.OFF_KEY], merged into the same
 *           slider so there is one setting to reason about, not two that could disagree); see
 *           [de.froehlichmedia.adaptkey.settings.SettingsMapper.toAutocorrectEnabled] for the resolution.
 *           With this off, every one of those candidates is still computed and offered through the ordinary
 *           suggestion bar/S-06 chip (never suppressed - the corresponding checks live in
 *           `refreshSuggestions()`, independent of this flag) and the composing-token S-05 highlight still
 *           recognises a correct word live, but the token itself always commits exactly as typed; applying a
 *           correction becomes a deliberate tap instead of an automatic substitution. The A-05 split and A-06
 *           merge have no suggestion-bar alternative of their own yet outside a mid-word re-edit (D-122) -
 *           with this off, that specific class of typo (a missed/spurious space) commits uncorrected and
 *           unoffered, a known, disclosed gap rather than a silent one.
 * @property autoCapitalisation D-500/C-28: whether AdaptKey automatically capitalises anything the user
 *           did not type uppercase itself (default **on** - mirrored-polarity plain switch like
 *           Gboard/iOS/Samsung's own "Auto-capitalisation"). Off, it is a deliberately coarse gate with
 *           no per-field distinction: no live Shift-arming happens anywhere (sentence starts, field
 *           starts, after-punctuation, caret re-derivations - [de.froehlichmedia.adaptkey.AdaptKeyService.
 *           armShiftForNextWord] derives no arm in any caps mode), and the ordinary commit skips the
 *           linguistic force-capitalisation rules (§6 noun-only, the LLM rule-6 lift, the D-457 acronym
 *           restore) so what was typed is what commits. Unaffected either way: manual Shift presses and
 *           Caps Lock, D-406's delete-restore half, the editor mandates at commit (§6 rule 2 - an
 *           app-demanded capital is never lost), chip/preview casing, the A-05/A-06/fusion casings
 *           (their own settings), autocorrect (C-22), W-04 learned casing, and the verbatim fields' own
 *           bypass (D-288).
 * @property doubleTapBackspaceUndo D-348: whether A-07's post-commit undo requires a double-tap of
 *           Backspace instead of a single press (default **on**, D-490 - the revert is the fresh-install
 *           default; an explicitly stored Off keeps working). When on, the first Backspace at the
 *           armed undo tail is a no-op (the key re-flashes as a visual hint); only a second Backspace
 *           within the [doubleTapDelayMs] window fires the revert. Trailing whitespace beyond the armed
 *           tail is still consumed ordinarily by the first press. Reuses the G-05 double-tap delay setting.
 * @property backspaceStickyEnabled D-361: whether a fast Backspace tap/hold temporarily biases key
 *           resolution toward Backspace itself for whichever key geometrically sits next to it on the
 *           active layout (default **on**), so a mistimed re-tap right after Backspace does not land on
 *           Enter/a punctuation key/etc. instead. Reuses [doubleTapDelayMs] as the "how recent counts as
 *           fast" window rather than its own separately tuned duration - the user's own call, that window
 *           already having proven itself for the same class of decision (G-05/A-07).
 * @property touchLearningEnabled D-474: whether every ordinary key tap keeps refining the personal touch
 *           zones (T-03) - default **on**. When off, nothing already learned is discarded and key resolution
 *           still uses the seed plus what was learned so far; new taps are simply no longer recorded, so the zones stay exactly where
 *           they are (the seed plus whatever was learned so far).
 * @property autoSplitMode D-352: how eagerly the A-05 retroactive word split may act (default
 *           [AutoSplitMode.AUTOMATIC], unchanged A-05 behaviour). [AutoSplitMode.CHIP_ONLY] still finds and
 *           offers a split as a suggestion chip, never silently applying it; [AutoSplitMode.OFF] disables
 *           the mechanism outright, chip included. Scoped to A-05 alone - A-06 merge and the D-122 mid-word
 *           connector-split suggestion (a deliberate re-edit, not ordinary forward typing) are unaffected.
 * @property autocorrectAggressiveness D-353: how eagerly the dictionary autocorrect (including the A-01
 *           known-word override, §44/D-244) may silently apply a correction versus merely offering it as a
 *           suggestion-bar candidate (default [AutocorrectAggressiveness.MEDIUM], reproducing the pre-D-353
 *           behaviour exactly). See [AutocorrectAggressiveness] and
 *           [de.froehlichmedia.adaptkey.dictionary.CorrectionConfidence] for the full mechanism. D-407: C-22's
 *           slider also carries the "Off" position [autocorrectEnabled] is derived from - this field itself
 *           only ever resolves to one of the three real levels ([AutocorrectAggressiveness.OFF_KEY] falls
 *           back to [AutocorrectAggressiveness.DEFAULT] here), so suggestion ranking stays sensible even
 *           while [autocorrectEnabled] is off.
 * @property autoMergeEnabled D-391: whether [de.froehlichmedia.adaptkey.dictionary.TokenRepair.
 *           tryFuseAcrossSpace]'s cross-word fusion may ever silently apply (default **off** - see
 *           [AutoMergeAggressiveness]'s own KDoc for why this, unlike [autocorrectEnabled], fails closed).
 * @property autoMergeAggressiveness D-391: how eagerly the fusion applies once [autoMergeEnabled] is on
 *           (default [AutoMergeAggressiveness.DEFAULT] - only consulted while [autoMergeEnabled] is true).
 * @property sustainedLanguageSwitchThreshold D-398: how many consecutive commits routed to a foreign
 *           language (A-03's per-token routing, D-130) promote that to a real active-language switch
 *           (default [DEFAULT_SUSTAINED_LANGUAGE_SWITCH_THRESHOLD], the former hardcoded value); a stored
 *           `0` disables the automatic switch entirely - only the manual G-01 swipe still changes the
 *           active language.
 * @property learnedWordExpiryWindow D-389: how long a learned word may go untouched before the daily
 *           [de.froehlichmedia.adaptkey.dictionary.LearnedWordExpirySweep] un-learns it (default
 *           [LearnedWordExpiryWindow.DEFAULT]) - a coarse früh/mittel/spät choice, not a raw duration.
 * @property clipboardRetention D-676: how long the clipboard history keeps what was copied, or null while the history is switched off
 *           (the default, because it stores personal texts).
 * @property cursorControlEnabled D-401: whether a long-press on the space bar arms the cursor/selection
 *           control gesture (default **on**, D-401-followup - the user's own explicit call: genuine
 *           accidental activation is unlikely (G-01's own language swipe is a plain swipe, not a long-press,
 *           so the two do not actually compete) and a useful feature should default to discoverable rather
 *           than hidden behind an opt-in).
 * @property surfaceSwipeEnabled whether a horizontal swipe across the key field switches between the
 *           letters and the numeric/symbol pages (D-19, default **on**). When off, only the `?123` / `ABC`
 *           key switches surfaces, and a horizontal swipe on an ordinary key falls back to a plain tap.
 * @property swipeDownDismissEnabled whether a downward swipe dismisses the keyboard (G-03, default **on**).
 *           When off, a downward swipe still closes an open extra row (§48) but never hides the keyboard,
 *           and on an ordinary key it falls back to a plain tap.
 * @property spaceSwipeScalePercent D-508: percentage scaling of the G-01 space-bar language swipe's own
 *           travel requirement (the 44 dp base × its D-57 factor), 80-160 % (default 100). Raising it makes
 *           the language swipe need more travel - the deliberate-speed direction of the D-57 tuning, now
 *           user-adjustable.
 * @property fieldSwipeScalePercent D-508: percentage scaling of the field gestures' own travel requirement
 *           (dismiss-down, horizontal page swipe, backspace word-delete; the 110 dp / three-key-width base
 *           with its D-57 page factor), 80-160 % (default 100).
 * @property backspaceRepeatInitialDelayMs D-508: how long the backspace key must be held before the
 *           accelerating repeat delete (D-07) fires its first tick (default 400 ms, the former hardcoded
 *           [de.froehlichmedia.adaptkey.keyboard.BackspaceRepeat.INITIAL_DELAY_MS]) - the third leg of the
 *           "slow press" complaint family, so a slow single deletion does not accidentally repeat.
 * @property backspaceRepeatSpeedPercent the speed of the accelerating repeat delete's ticks once it runs, in
 *           percent (default 100 = the unscaled [de.froehlichmedia.adaptkey.keyboard.BackspaceRepeat] timing,
 *           one of [de.froehlichmedia.adaptkey.keyboard.BackspaceRepeat.SPEED_STEPS_PERCENT]): every tick delay
 *           is divided by percent / 100. Not part of the input-tempo profiles.
 * @property bottomInsetMode D-486: how much room is kept free below the keyboard (default
 *           [BottomInsetMode.DEFAULT], automatic) - a three-position slider, last in the Layout category, for
 *           phones whose reported navigation/gesture insets do not match what is really on screen.
 * @property keyboardHeight D-681: the keyboard height preset (default [KeyboardHeightPreset.DEFAULT],
 *           Normal = today's 54 dp size) - Compact/Tall scale the one row-height constant by
 *           0.85/1.15; only the preset key is stored, the px derive at runtime.
 * @property splitMode D-716: when a wide keyboard is split into halves (default [SplitMode.DEFAULT], by typing style).
 * @property apostropheKeyMode where the dedicated apostrophe key (D-512 §2.2) sits right of `l`/`m`:
 *           never, on the English-style QWERTY arrangement only (default, D-515's original behaviour), or
 *           on QWERTZ/AZERTY too.
 * @property showAltHints D-636: whether the keys' corner alt-hint glyphs are drawn (default **ON**). Draw-only:
 *           the long-press popup and its default commit work either way.
 * @property showBottomRowEmojiKey D-555: whether the letters page's bottom row carries the dedicated
 *           emoji key right of the combined `!?#` key (default **ON** - the user's revised assessment:
 *           emojis matter, and the row funds the key from the L-02 widening via
 *           [KeyProportions.fundedBottomRow], never from the space bar). At runtime the key is
 *           additionally hidden while C-27 puts the emoji mode in the combined key's own slot - the
 *           service resolves that; this stored value stays as-is.
 * @property enterDictation D-686: whether the letters pages' enter key carries the dictation corner
 *           glyph and its long-press hands off to the system's voice input (default **ON**). At
 *           runtime the glyph is additionally hidden and the long-press dead while a password field is
 *           focused (D-650 - dictated text would land with an external service); the service resolves
 *           that, this stored value stays as-is.
 * @property altPopupHysteresisDp D-614: the alt-popup selection hysteresis in dp (4-24, default 12) -
 *           how far the finger must penetrate past the selected popup cell's shared boundary before
 *           the neighbouring entry is selected; the way back to the cell just left always needs half.
 * @property layoutFollowsExplicitLanguageSwitch D-615: whether an EXPLICIT language switch takes the new
 *           language's own physical layout with it (default **on** - the community finding behind D-615:
 *           the D-400 pin had also swallowed the layout change the manual G-01 space swipe always
 *           performed before D-400, e.g. QWERTZ -> QWERTY when swiping German -> English). Explicit means
 *           the G-01 swipe and D-502's fresh-install adoption; the automatic switches (the D-130
 *           sustained-language promotion, the removed-language fallback) never rearrange keys, setting on
 *           or off - the original D-400 rationale stays true exactly for the case it was made for. The
 *           non-Latin override (Greek, Cyrillic) is unaffected either way: it is a physical necessity,
 *           not a preference.
 * @property foreignWordLevel D-684: what happens to words of another installed language (default [ForeignWordLevel.DEFAULT]).
 * @property secondLanguage D-684: the chosen second language for [ForeignWordLevel.SUGGEST], or null if the user made no choice (see
 *           [de.froehlichmedia.adaptkey.language.SecondLanguage]).
 * @property keyboardSkin the keyboard's look (default [KeyboardSkin.ORIGINAL], today's colours and shapes).
 */
data class AdaptSettings(
    val keyProportions: KeyProportions = KeyProportions.DEFAULT,
    val suggestionConfig: SuggestionConfig = SuggestionConfig(),
    val showNumberRow: Boolean = true,
    val letterHints: Map<Char, String> = KeyboardLayout.DEFAULT_LETTER_HINTS,
    val abbreviations: Set<String> = Abbreviations.GERMAN,
    val shiftGraceWindowMs: Long = DEFAULT_SHIFT_GRACE_WINDOW_MS,
    val commaLineNotSentenceStart: Boolean = true,
    val llmEnabled: Boolean = true,
    val proofreadShowsOriginal: Boolean = true, // D-673
    val keySoundEnabled: Boolean = false,
    val keyHapticsEnabled: Boolean = false,
    val longPressDelayMs: Long = DEFAULT_LONGPRESS_DELAY_MS,
    val doubleTapDelayMs: Long = DEFAULT_DOUBLE_TAP_DELAY_MS,
    val capsLockHapticsEnabled: Boolean = true,
    val extraSpaceBelowNumberRowDp: Int = DEFAULT_EXTRA_SPACING_DP,
    val extraSpaceAboveSpaceRowDp: Int = DEFAULT_EXTRA_SPACING_DP,
    val combinedKeyMode: CombinedKeyMode = CombinedKeyMode.DEFAULT,
    val diagnosticLogEnabled: Boolean = false,
    // D-675: whether the diagnostic log may record while an incognito-effective field (the platform
    // flag, the manual extra-row toggle) is focused - default OFF, the reviewer-facing opt-in that
    // revises D-669's F3 call. Password fields stay excluded unconditionally regardless (D-150).
    val diagnosticLogIncognitoLogging: Boolean = false,
    val pendingBlacklistExpiryDays: Int = DEFAULT_PENDING_BLACKLIST_EXPIRY_DAYS,
    val saveCredentials: Boolean = true,
    val contactsSuggestionsEnabled: Boolean = false,
    val contactNamesEnabled: Boolean = false,
    val autocorrectEnabled: Boolean = true,
    val autoCapitalisation: Boolean = true, // D-500/C-28: the §6 auto-capitalisation switch (default on)
    val doubleTapBackspaceUndo: Boolean = true, // D-490: the D-348 revert is the fresh-install default
    // D-670/C-29: the double-space → period gesture (default on - the C-20/D-490 precedent: the
    // muscle-memory feature is the point; an explicitly stored Off keeps the space key byte-identical
    // to today).
    val doubleSpacePeriod: Boolean = true,
    val backspaceStickyEnabled: Boolean = true,
    val touchLearningEnabled: Boolean = true,
    val autoSplitMode: AutoSplitMode = AutoSplitMode.DEFAULT,
    val autocorrectAggressiveness: AutocorrectAggressiveness = AutocorrectAggressiveness.DEFAULT,
    val autoMergeEnabled: Boolean = false,
    val autoMergeAggressiveness: AutoMergeAggressiveness = AutoMergeAggressiveness.DEFAULT,
    val sustainedLanguageSwitchThreshold: Int = DEFAULT_SUSTAINED_LANGUAGE_SWITCH_THRESHOLD,
    val learnedWordExpiryWindow: LearnedWordExpiryWindow = LearnedWordExpiryWindow.DEFAULT,
    val clipboardRetention: ClipboardRetention? = null,
    val cursorControlEnabled: Boolean = true,
    val surfaceSwipeEnabled: Boolean = true,
    val swipeDownDismissEnabled: Boolean = true,
    val glideTypingEnabled: Boolean = false, // D-516/G-09: glide typing (opt-in, default off)
    val spaceSwipeScalePercent: Int = DEFAULT_SPACE_SWIPE_SCALE,
    val fieldSwipeScalePercent: Int = DEFAULT_FIELD_SWIPE_SCALE,
    val backspaceRepeatInitialDelayMs: Long = DEFAULT_BACKSPACE_REPEAT_INITIAL_DELAY_MS,
    val backspaceRepeatSpeedPercent: Int = DEFAULT_BACKSPACE_REPEAT_SPEED_PERCENT,
    val bottomInsetMode: BottomInsetMode = BottomInsetMode.DEFAULT,
    val keyboardHeight: KeyboardHeightPreset = KeyboardHeightPreset.DEFAULT, // D-681: Compact/Normal/Tall
    val splitMode: SplitMode = SplitMode.DEFAULT,
    val apostropheKeyMode: ApostropheKeyMode = ApostropheKeyMode.DEFAULT,
    val showBottomRowEmojiKey: Boolean = true, // D-555: the dedicated bottom-row emoji key (default on)
    val enterDictation: Boolean = true, // D-686: the enter key's dictation hand-off (default on)
    val showAltHints: Boolean = true, // D-636: corner alt-hint glyphs drawn on keys (draw-only, default on)
    val altPopupHysteresisDp: Int = DEFAULT_ALT_POPUP_HYSTERESIS_DP, // D-614: the alt-popup smear hysteresis
    val layoutFollowsExplicitLanguageSwitch: Boolean = true, // D-615: explicit switches take their layout along
    val foreignWordLevel: ForeignWordLevel = ForeignWordLevel.DEFAULT,
    val secondLanguage: Language? = null,
    val keyboardSkin: KeyboardSkin = KeyboardSkin.DEFAULT
) {
    
    companion object {
        
        /**
         * Default D-614 alt-popup selection hysteresis, in dp - how far the finger must slide past the
         * selected popup cell's edge before the neighbouring alternative is selected (the way back to
         * the cell just left always needs half of it). 12 dp sits comfortably above the ~8 dp system
         * touch slop the D-198 gate already demands, while a deliberate neighbour-bound move still
         * lands well within the ~40 dp-minimal popup cells.
         */
        const val DEFAULT_ALT_POPUP_HYSTERESIS_DP = 12
        
        /** Default shift grace window (C-07, 300 ms per §10). */
        const val DEFAULT_SHIFT_GRACE_WINDOW_MS = 300L
        
        /** Default long-press delay (D-32, half the typical system timeout). */
        const val DEFAULT_LONGPRESS_DELAY_MS = 200L
        
        /**
         * Default double-tap delay (originally G-05's own hardcoded 400 ms) - the generic "how fast counts
         * as a double-tap" window, shared by G-05 (Shift word-start-case toggle), D-348 (double-tap
         * Backspace undo) and D-361 (sticky Backspace), not a Shift-specific value.
         */
        const val DEFAULT_DOUBLE_TAP_DELAY_MS = 400L
        
        /** Default D-508 space-bar language-swipe travel scaling, in percent (today's hardcoded distance). */
        const val DEFAULT_SPACE_SWIPE_SCALE = 100
        
        /** Default D-508 field-gesture travel scaling, in percent (today's hardcoded distance). */
        const val DEFAULT_FIELD_SWIPE_SCALE = 100
        
        /**
         * Default D-508 backspace repeat initial delay - deliberately the same value as
         * [BackspaceRepeat.INITIAL_DELAY_MS], which this setting makes user-configurable.
         */
        const val DEFAULT_BACKSPACE_REPEAT_INITIAL_DELAY_MS = BackspaceRepeat.INITIAL_DELAY_MS
        
        /** Default backspace repeat speed in percent - the unscaled [BackspaceRepeat] tick timing. */
        const val DEFAULT_BACKSPACE_REPEAT_SPEED_PERCENT = BackspaceRepeat.DEFAULT_SPEED_PERCENT
        
        /** Default extra row spacing in dp (D-55). */
        const val DEFAULT_EXTRA_SPACING_DP = 7
        
        /** Default D-177 pending-blacklist expiry, in days - the user's own proposed starting value. */
        const val DEFAULT_PENDING_BLACKLIST_EXPIRY_DAYS = 7
        
        /** Default D-398 sustained-foreign-language-switch threshold (D-130's former hardcoded value). */
        const val DEFAULT_SUSTAINED_LANGUAGE_SWITCH_THRESHOLD = 5
        
        /** The all-defaults configuration, equivalent to a freshly installed app. */
        val DEFAULT = AdaptSettings()
    }
}
