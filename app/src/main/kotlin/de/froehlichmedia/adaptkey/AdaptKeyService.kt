// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import android.Manifest
import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.provider.ContactsContract
import android.os.Build
import android.graphics.drawable.GradientDrawable
import android.graphics.Rect
import android.inputmethodservice.InputMethodService
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.util.Log
import android.util.Size
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.CursorAnchorInfo
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InlineSuggestionsRequest
import android.view.inputmethod.InlineSuggestionsResponse
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.widget.inline.InlinePresentationSpec
import androidx.annotation.RequiresApi
import androidx.autofill.inline.UiVersions
import androidx.autofill.inline.v1.InlineSuggestionUi
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.FutureTask
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import de.froehlichmedia.adaptkey.capitalisation.CapitalisationContext
import de.froehlichmedia.adaptkey.capitalisation.CapitalisationEngine
import de.froehlichmedia.adaptkey.capitalisation.CapsMode
import de.froehlichmedia.adaptkey.capitalisation.CasingRulesRegistry
import de.froehlichmedia.adaptkey.capitalisation.SentenceBoundary
import de.froehlichmedia.adaptkey.capitalisation.ShiftGrace
import de.froehlichmedia.adaptkey.capitalisation.WordEndShift
import de.froehlichmedia.adaptkey.clipboard.ClipEntry
import de.froehlichmedia.adaptkey.clipboard.ClipboardCapturePolicy
import de.froehlichmedia.adaptkey.clipboard.ClipboardHistory
import de.froehlichmedia.adaptkey.clipboard.ClipboardHistoryStore
import de.froehlichmedia.adaptkey.clipboard.ClipboardPanelView
import de.froehlichmedia.adaptkey.codemode.CodeModeAppStore
import de.froehlichmedia.adaptkey.codemode.CodeModePolicy
import de.froehlichmedia.adaptkey.codemode.CodeModeSign
import de.froehlichmedia.adaptkey.credential.AddressLead
import de.froehlichmedia.adaptkey.credential.CredentialEntry
import de.froehlichmedia.adaptkey.credential.CredentialRanking
import de.froehlichmedia.adaptkey.credential.CredentialStore
import de.froehlichmedia.adaptkey.credential.EmailTokenPolicy
import de.froehlichmedia.adaptkey.credential.LoginFieldDetector
import de.froehlichmedia.adaptkey.diagnostics.DiagnosticLog
import de.froehlichmedia.adaptkey.credential.LoginFieldKind
import de.froehlichmedia.adaptkey.dictionary.AutoMergeAggressiveness
import de.froehlichmedia.adaptkey.dictionary.AutoSplitMode
import de.froehlichmedia.adaptkey.dictionary.AutocorrectAggressiveness
import de.froehlichmedia.adaptkey.dictionary.CaseLearningMigration
import de.froehlichmedia.adaptkey.dictionary.BlacklistCategory
import de.froehlichmedia.adaptkey.dictionary.BlacklistOrigin
import de.froehlichmedia.adaptkey.dictionary.ContactNameDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.ContactNameLexicon
import de.froehlichmedia.adaptkey.dictionary.ContactNamesSource
import de.froehlichmedia.adaptkey.dictionary.CorrectionConfidence
import de.froehlichmedia.adaptkey.dictionary.DictionaryLoader
import de.froehlichmedia.adaptkey.dictionary.DictionaryWriter
import de.froehlichmedia.adaptkey.dictionary.DictionaryStore
import de.froehlichmedia.adaptkey.dictionary.DictionarySuggestionProvider
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.LearnedWordExpirySweep
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech
import de.froehlichmedia.adaptkey.dictionary.PendingLearnStore
import de.froehlichmedia.adaptkey.dictionary.SpellingEvidence
import de.froehlichmedia.adaptkey.dictionary.SplitResult
import de.froehlichmedia.adaptkey.dictionary.SqliteDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.TokenRepair
import de.froehlichmedia.adaptkey.emoji.EmojiChipWords
import de.froehlichmedia.adaptkey.emoji.EmojiDataset
import de.froehlichmedia.adaptkey.emoji.EmojiDatasetLoader
import de.froehlichmedia.adaptkey.emoji.EmojiKeywordLoader
import de.froehlichmedia.adaptkey.emoji.EmojiPanelView
import de.froehlichmedia.adaptkey.emoji.EmojiSearcher
import de.froehlichmedia.adaptkey.emoji.EmojiTones
import de.froehlichmedia.adaptkey.emoji.FavoriteEmojiStore
import de.froehlichmedia.adaptkey.emoji.FavoriteEmojis
import de.froehlichmedia.adaptkey.emoji.FavoriteEntry
import de.froehlichmedia.adaptkey.gesture.GestureAction
import de.froehlichmedia.adaptkey.gesture.KeyGesture
import de.froehlichmedia.adaptkey.gesture.SwipeDirection
import de.froehlichmedia.adaptkey.gesture.WordBoundary
import de.froehlichmedia.adaptkey.gesture.WordExtent
import de.froehlichmedia.adaptkey.glide.GlideCandidate
import de.froehlichmedia.adaptkey.glide.GlideChoice
import de.froehlichmedia.adaptkey.glide.GlideCommitPolicy
import de.froehlichmedia.adaptkey.glide.GlideKeyGeometry
import de.froehlichmedia.adaptkey.glide.GlidePoint
import de.froehlichmedia.adaptkey.glide.GlideRecognizer
import de.froehlichmedia.adaptkey.glide.GlideTrace
import de.froehlichmedia.adaptkey.keyboard.AdaptKeyboardView
import de.froehlichmedia.adaptkey.keyboard.BlockBarView
import de.froehlichmedia.adaptkey.keyboard.AlternativeScript
import de.froehlichmedia.adaptkey.keyboard.BackspaceRepeat
import de.froehlichmedia.adaptkey.keyboard.BottomInsetPolicy
import de.froehlichmedia.adaptkey.keyboard.CombinedKeyMode
import de.froehlichmedia.adaptkey.keyboard.CursorControlGesture
import de.froehlichmedia.adaptkey.keyboard.CursorLineBounds
import de.froehlichmedia.adaptkey.keyboard.InlineSuggestionsBarView
import de.froehlichmedia.adaptkey.keyboard.InputSurface
import de.froehlichmedia.adaptkey.keyboard.Key
import de.froehlichmedia.adaptkey.keyboard.KeyCode
import de.froehlichmedia.adaptkey.keyboard.InputRootLayout
import de.froehlichmedia.adaptkey.keyboard.KeyboardArrangement
import de.froehlichmedia.adaptkey.keyboard.KeyboardContainer
import de.froehlichmedia.adaptkey.keyboard.LayoutKind
import de.froehlichmedia.adaptkey.keyboard.LayoutRegistry
import de.froehlichmedia.adaptkey.keyboard.NavigationModeReader
import de.froehlichmedia.adaptkey.keyboard.PanelNavigation
import de.froehlichmedia.adaptkey.keyboard.ExtraRowMenuView
import de.froehlichmedia.adaptkey.keyboard.ExtraRowView
import de.froehlichmedia.adaptkey.keyboard.HapticTier
import de.froehlichmedia.adaptkey.keyboard.CalculatorLocale
import de.froehlichmedia.adaptkey.keyboard.MathTerm
import de.froehlichmedia.adaptkey.keyboard.NumericFieldInput
import de.froehlichmedia.adaptkey.keyboard.SignFlip
import de.froehlichmedia.adaptkey.keyboard.SpaceUpdateMarker
import de.froehlichmedia.adaptkey.keyboard.SymbolLayout
import de.froehlichmedia.adaptkey.keyboard.VisualCaretServo
import de.froehlichmedia.adaptkey.language.ActiveLanguageStore
import de.froehlichmedia.adaptkey.language.CharNgramProfile
import de.froehlichmedia.adaptkey.language.ForeignWordLevel
import de.froehlichmedia.adaptkey.language.InstalledLanguagesStore
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.language.LanguageClassifier
import de.froehlichmedia.adaptkey.language.LanguageCycle
import de.froehlichmedia.adaptkey.language.LanguageProfileLoader
import de.froehlichmedia.adaptkey.language.LanguageRules
import de.froehlichmedia.adaptkey.language.LanguageRulesRegistry
import de.froehlichmedia.adaptkey.language.SecondLanguage
import de.froehlichmedia.adaptkey.language.SpaceInstallFlashStore
import de.froehlichmedia.adaptkey.onboarding.ActiveTip
import de.froehlichmedia.adaptkey.onboarding.DoubleShiftTipPolicy
import de.froehlichmedia.adaptkey.onboarding.FeatureTipId
import de.froehlichmedia.adaptkey.onboarding.FeatureTips
import de.froehlichmedia.adaptkey.onboarding.FeatureTipStore
import de.froehlichmedia.adaptkey.onboarding.GestureTipQueue
import de.froehlichmedia.adaptkey.onboarding.LlmPromotion
import de.froehlichmedia.adaptkey.prediction.AutocorrectBrake
import de.froehlichmedia.adaptkey.prediction.CasusAssistant
import de.froehlichmedia.adaptkey.prediction.CasusContext
import de.froehlichmedia.adaptkey.prediction.CasusEngine
import de.froehlichmedia.adaptkey.prediction.LlmStatistics
import de.froehlichmedia.adaptkey.prediction.Tier3OriginMarking
import de.froehlichmedia.adaptkey.prediction.llama.FormScores
import de.froehlichmedia.adaptkey.prediction.llama.LlamaNwpEngine
import de.froehlichmedia.adaptkey.prediction.llama.LlmSession
import de.froehlichmedia.adaptkey.prediction.Tier3ModelFiles
import de.froehlichmedia.adaptkey.prediction.onnx.Tier3ModelStorage
import de.froehlichmedia.adaptkey.prediction.onnx.Tier3RuntimeState
import de.froehlichmedia.adaptkey.proofread.ProofreadAlternatives
import de.froehlichmedia.adaptkey.proofread.ProofreadChecker
import de.froehlichmedia.adaptkey.proofread.ProofreadField
import de.froehlichmedia.adaptkey.proofread.ProofreadFinding
import de.froehlichmedia.adaptkey.proofread.ProofreadLanguage
import de.froehlichmedia.adaptkey.proofread.ProofreadLanguages
import de.froehlichmedia.adaptkey.proofread.ProofreadLearning
import de.froehlichmedia.adaptkey.proofread.ProofreadPanelView
import de.froehlichmedia.adaptkey.proofread.ProofreadReview
import de.froehlichmedia.adaptkey.proofread.ProofreadRun
import de.froehlichmedia.adaptkey.proofread.ProofreadText
import de.froehlichmedia.adaptkey.settings.AdaptSettings
import de.froehlichmedia.adaptkey.settings.LanguagePacksActivity
import de.froehlichmedia.adaptkey.settings.SettingsActivity
import de.froehlichmedia.adaptkey.settings.SettingsStore
import de.froehlichmedia.adaptkey.settings.Tier3ModelActivity
import de.froehlichmedia.adaptkey.snippet.Snippet
import de.froehlichmedia.adaptkey.snippet.SnippetStore
import de.froehlichmedia.adaptkey.suggestion.Acronym
import de.froehlichmedia.adaptkey.suggestion.AmbiguousCasingPlacement
import de.froehlichmedia.adaptkey.suggestion.BlacklistConfirmation
import de.froehlichmedia.adaptkey.suggestion.BlacklistConfirmationOutcome
import de.froehlichmedia.adaptkey.suggestion.BlacklistConfirmationRequest
import de.froehlichmedia.adaptkey.suggestion.BlacklistConfirmationResult
import de.froehlichmedia.adaptkey.suggestion.Correction
import de.froehlichmedia.adaptkey.suggestion.DiacriticFolding
import de.froehlichmedia.adaptkey.suggestion.LearnedCasingConfirmation
import de.froehlichmedia.adaptkey.suggestion.LearnedCasingConfirmationOutcome
import de.froehlichmedia.adaptkey.suggestion.LearnedCasingConfirmationRequest
import de.froehlichmedia.adaptkey.suggestion.LearnedCasingConfirmationResult
import de.froehlichmedia.adaptkey.suggestion.ClipboardExtraction
import de.froehlichmedia.adaptkey.suggestion.ClipboardPreview
import de.froehlichmedia.adaptkey.suggestion.ForeignNearMiss
import de.froehlichmedia.adaptkey.suggestion.KeyboardProximityRegistry
import de.froehlichmedia.adaptkey.suggestion.MissedBackspaceRecovery
import de.froehlichmedia.adaptkey.suggestion.PendingPreview
import de.froehlichmedia.adaptkey.suggestion.RawCoordinateCorrection
import de.froehlichmedia.adaptkey.suggestion.FieldModeButton
import de.froehlichmedia.adaptkey.suggestion.SuggestionBarView
import de.froehlichmedia.adaptkey.suggestion.SuggestionConfig
import de.froehlichmedia.adaptkey.suggestion.SecondLanguageChip
import de.froehlichmedia.adaptkey.suggestion.Suggestion
import de.froehlichmedia.adaptkey.suggestion.SuggestionController
import de.froehlichmedia.adaptkey.suggestion.SuggestionProvider
import de.froehlichmedia.adaptkey.suggestion.EmojiChipPlacement
import de.froehlichmedia.adaptkey.suggestion.EmojiReplacement
import de.froehlichmedia.adaptkey.suggestion.SpeedUnitCompletion
import de.froehlichmedia.adaptkey.suggestion.TimeCompletion
import de.froehlichmedia.adaptkey.suggestion.TimePattern
import de.froehlichmedia.adaptkey.theme.KeyboardSkin
import de.froehlichmedia.adaptkey.theme.SkinResolver
import de.froehlichmedia.adaptkey.touch.AmbiguityResult
import de.froehlichmedia.adaptkey.touch.OffsetModel
import de.froehlichmedia.adaptkey.touch.OffsetStore
import de.froehlichmedia.adaptkey.touch.TapAmbiguity
import de.froehlichmedia.adaptkey.touch.TapPoint
import de.froehlichmedia.adaptkey.touch.TypingPattern

/**
 * AdaptKey input method.
 * 
 * Letters accumulate in a composing token; on a delimiter the token is finalised by applying the
 * pending autocorrect (A-01: known words are never overwritten) and the capitalisation hierarchy
 * (§6, using the dictionary's part-of-speech tags), then committed. A single backspace tap directly
 * after such a commit restores the originally typed word (A-07). Raw taps continuously train the
 * personal offset model (T-03). Suggestions follow the stabilisation policy (S-01 … S-06) and are
 * fed by the SQLite personal dictionary (tier-1 n-gram), which learns committed words.
 * 
 * Taps in the bottom-row space/letter ambiguity bands (T-05) are flagged per character; on a delimiter
 * the token may be retroactively split (A-05) or merged onto a spurious space (A-06) when the
 * dictionary confirms a valid result. Swipe gestures (§4) are handled too: swipe-left on backspace
 * deletes a word (G-02), swipe-down dismisses the keyboard (G-03), and a horizontal swipe on the space
 * bar switches the input alphabet between German and Greek (G-01), with Greek vowels taking their tonos
 * form via long-press. Pressing
 * Shift at the end of a word toggles its first-letter case or starts camelCase depending on the next
 * key (G-05), and dragging a suggestion into the trash zone blacklists it (G-04 / A-04). The combined
 * emoji / ?123 key (L-03) opens the emoji panel on a tap, or the numeric/symbol layer on a long-press
 * or an upward swipe; the emoji panel commits Unicode codepoints directly and finalises any
 * in-progress composing token first, exactly like a delimiter. The on-device language detector (A-03)
 * watches the recent context and switches the active lexicon per language — German by default, English
 * when the context is confidently English, Greek in the G-01 Greek mode — so each language gets its own
 * real Wikipedia-derived suggestions, autocorrect and capitalisation; a confidently-foreign but
 * unsupported language simply leaves the text as typed. A tier-3 mini-LLM orchestration (§9 / C-06) is
 * wired in behind a pluggable backend: when the tier-1 confidence falls below the configured threshold
 * it may merge LLM suggestions, capitalise at high certainty (§6 rule 6) and feed results back as an
 * n-gram learning signal — all inert with the default no-op backend until a real model is installed.
 */
class AdaptKeyService : InputMethodService() {
    
    private var keyboardView: AdaptKeyboardView? = null
    private var suggestionBar: SuggestionBarView? = null
    // D-488: the blacklist confirmation chip's state machine - armed by the G-04 drag of a bundled word,
    // the W-03 "Verbieten" deep zone, or the D-177 recurrence escalation; resolved by a tap (confirm),
    // a drag-down (reject) or typing on / leaving the field (ignore). Nothing ever writes the blacklist
    // until the tap - see confirmBlacklistConfirmation().
    private val blacklistConfirmation = BlacklistConfirmation()
    
    // D-606: the "Groß gelernt: X" confirmation chip's state machine - armed by the promotion of the
    // §6-shaped capitalization of a bundled non-noun word (isSuspiciousCapitalizedOverride); resolved by
    // the tap or typing on (keep - the entry was written first), a field change (keep, chip dismissed) or
    // the drag-down (reject: unlearn + casing-scoped veto). Mirror of the D-488 machine with the opposite
    // polarity; the two machines exclude each other (one takeover chip at a time).
    private val capsLearnConfirmation = LearnedCasingConfirmation()
    // D-559/D-560: the feature-tip machine - at most one first-use announcement chip ("look what the
    // app can do") active at a time, armed by the install's first still-unannounced silent correction
    // (FeatureTipStore decides whether a trigger may arm at all; the flag is written at arming, D-561).
    // Resolved by a tap, the D-563 two-commit budget (ticked in noteWordCommitted) or the field change.
    // Never blocks typing: the chip rides the ordinary render pipeline (D-562) and yields to a pending
    // S-06 replacement preview, so autocorrect itself stays fully functional underneath it.
    private val featureTips = FeatureTips()
    // D-686: set when a dictation hand-off actually switched away (direct switch or picker shown,
    // never the no-voice-IME toast), consumed in onStartInputView on the return - the one-time tip's
    // arming moment (the demonstration is the lesson). A plain field, never persisted: a process
    // death mid-dictation simply loses the tip, exactly like any other never-armed first-use event.
    private var dictationHandoffJustHappened = false
    // D-626/D-627: the gesture-tip queue for existing installs - one gesture tip per keyboard
    // session, in the fixed GestureTipQueue.SESSION_ORDER, until every gesture has been announced.
    // The session starts in onCreate (remaining derived from the store's shown-flags), and the
    // queue is served from the word-commit tail (noteWordCommitted), always after the tick and
    // only when no event tip is active - event tips always outrank it.
    private val gestureTipQueue = GestureTipQueue()
    // D-488: true for exactly the one learnWord()/learnHyphenCompound() call that ARMED the chip from the
    // escalation branch - the arming commit itself must not count toward the chip's two-commit yield
    // threshold (the user has not typed past the chip yet at that moment); noteWordCommitted()
    // consumes it once and skips that count.
    private var blacklistConfirmArmedDuringCommit = false
    // D-606: the same single-shot skip, for the "Groß gelernt: X" chip - its arming promotion is the very
    // commit that would otherwise tick the yield counter (noteWordCommitted's tail), so the
    // flag tells that tail to consume the tick once.
    private var capsConfirmArmedDuringCommit = false
    // D-323: the fixed-height row hosting suggestionBar plus clearClipboardButtonView/cancelEmojiSearchButtonView
    // (see onCreateInputView) - a sibling of inlineSuggestionsBar in inputRoot with its own non-zero height that
    // never depended on its children's visibility, so hiding only suggestionBar left this row's own reserved
    // height standing empty whenever inlineSuggestionsBar took over the slot. Now toggled together with
    // inlineSuggestionsBar wherever that field is (see onInlineSuggestionsResponse/resetInlineSuggestions).
    private var suggestionRow: LinearLayout? = null
    
    /** D-716: the keys above the number block of a wide keyboard. */
    private var blockBar: BlockBarView? = null
    // D-267: sits to the right of suggestionBar (see onCreateInputView) - VISIBLE only while the bar shows
    // the clipboard chips it clears, see setSuggestionBarItems().
    private var clearClipboardButtonView: View? = null
    // D-317: sits to the right of suggestionBar, mirroring clearClipboardButtonView - VISIBLE only while
    // emoji-search capture mode is active (see enterEmojiSearch()/exitEmojiSearch()).
    private var cancelEmojiSearchButtonView: View? = null
    // D-36-followup: sits to the right of suggestionBar, in the exact same square clearClipboardButtonView
    // occupies - the two are mutually exclusive (see setSuggestionBarItems()): this one reopens the D-36/
    // D-267 clipboard chips mid-text, whenever the clipboard still holds a fresh clip and the chips are not
    // already showing; clearClipboardButtonView takes the slot back the moment they are. GONE by default.
    private var clipboardPeekButtonView: View? = null
    // D-36-followup: cached result of the clipboard-freshness check (updateClipboardPeekAvailability()) -
    // setSuggestionBarItems() reads this on every keystroke and must stay IPC-free, so the actual
    // ClipboardManager query only happens at the handful of points the answer could plausibly have changed
    // (see that function's own KDoc for the full list), never in this hot per-keystroke path itself.
    private var clipboardPeekAvailable = false
    private var emojiPanel: EmojiPanelView? = null
    private var extraRow: ExtraRowView? = null
    private var extraRowMenu: ExtraRowMenuView? = null
    
    // D-713: to the left of suggestionBar, only in fields they belong to - see showFieldModeButtons().
    private var credentialModeButton: FieldModeButton? = null
    private var urlModeButton: FieldModeButton? = null
    private var codeModeButton: FieldModeButton? = null
    private var proofreadPanel: ProofreadPanelView? = null
    
    /** The letters, the symbols and the emoji panel. */
    private var keyboardContainer: View? = null
    // D-135: platform-rendered Autofill inline suggestions (a saved username/password), shown instead of
    // the ordinary suggestion bar whenever at least one is available for the current field.
    private var inlineSuggestionsBar: InlineSuggestionsBarView? = null
    // D-325: bumped on every onInlineSuggestionsResponse() call (and by resetInlineSuggestions() on a field
    // change) so a delayed takeover (see that function's own KDoc) can recognise it has been superseded by a
    // newer call and quietly no-op, without needing a tracked Runnable reference to cancel.
    private var inlineSuggestionsGeneration = 0
    private var inputRoot: InputRootLayout? = null
    
    // The skin choice + night mode the current input view was last painted with (null = not yet).
    private var appliedSkinKey: Pair<KeyboardSkin, Boolean>? = null
    private var offsetModel: OffsetModel? = null
    // D-74: the typing pattern the currently-held offsetModel was loaded under, so a later save can detect
    // whether the calibration screen has since replaced the persisted model with a different pattern from
    // some other Activity while this long-lived service instance kept its own (now stale) copy in memory -
    // see persistOffsetModel().
    private var offsetModelPattern = TypingPattern.UNKNOWN
    
    private var settings = AdaptSettings.DEFAULT
    private var config = SuggestionConfig()
    // D-353: tracked separately from config/suggestionConfig (a different AdaptSettings field entirely) so
    // applySettings() can tell whether the providers need rebuilding even when suggestionConfig itself
    // hasn't changed - see applySettings()'s own rebuild condition.
    private var autocorrectAggressiveness = AutocorrectAggressiveness.DEFAULT
    private var controller = SuggestionController(config)
    // The active-language views of the dictionary pipeline; re-pointed per token by selectActiveDictionary.
    private lateinit var dictionaryStore: DictionaryStore
    private lateinit var provider: SuggestionProvider
    private lateinit var capitalisation: CapitalisationEngine
    private lateinit var tokenRepair: TokenRepair
    // Per-language diacritic folding, resolved once per installStores (the loader reads an asset or pack
    // file), and the (language, layout) tokenRepair was last built for, so a token does not rebuild it.
    private var diacriticFoldings: Map<Language, DiacriticFolding> = emptyMap()
    private var tokenRepairKey: Pair<Language, LayoutKind>? = null
    // Real per-language lexicons (A-03): German default, English auto-detected, Greek via the G-01 mode.
    private lateinit var stores: Map<Language, DictionaryStore>
    private lateinit var providers: Map<Language, DictionarySuggestionProvider>
    private lateinit var engines: Map<Language, CapitalisationEngine>
    private var previousWord: String? = null
    // D-246: S-07 trigram support - the word committed two positions before previousWord, shifted in
    // lockstep with it (see learnWord()/learnWordStrong()) and reset alongside it everywhere previousWord
    // itself resets.
    private var previousPreviousWord: String? = null
    // D-289 (B-03): the words committed so far in the currently-running, unbroken hyphen-joined chain (e.g.
    // ["Trogata"] right after "Trogata-" commits, extended further for a three/four-part compound) - reset
    // at exactly the same points previousWord/previousPreviousWord themselves reset, since it is the same
    // kind of running-context state. See updateHyphenChain()'s own KDoc for how it grows and closes.
    private val hyphenChain = mutableListOf<String>()
    
    // A-03: on-device language detector. Starts empty (every result UNKNOWN -> guard is a no-op) and is
    // rebuilt with the profile-backed classifier by installStores()'s D-608 rebuild below. When the recent
    // context is confidently non-German, the German autocorrect is held back so foreign words are not mangled.
    private var languageClassifier = LanguageClassifier(emptyMap())
    
    // D-608: the bundled per-language char-trigram profiles (LanguageProfileLoader's parse of the
    // language_profiles.tsv asset), loaded once in onCreate and re-filtered per classifier rebuild - the
    // asset itself covers every language the dictionary build ever produced a profile for, which is NOT
    // the set of languages this user has actually installed (see rebuildLanguageClassifiers's own KDoc).
    private lateinit var languageProfiles: Map<Language, CharNgramProfile>
    
    // D-450-followup: a SECOND classifier instance, scoped to only LayoutRegistry.CYRILLIC_LANGUAGES's own
    // profiles (built in onCreate from the same asset languageClassifier itself loads from) - used
    // exclusively by resolveDict()'s own Cyrillic-sibling branch, never consulted while a Latin language is
    // active. A dedicated instance rather than filtering languageClassifier's own profiles per call: the
    // filtered map is identical on every call (it depends only on which language packs are installed, not on
    // typed text), so building it once is strictly better than repeating the filter on every keystroke, and
    // keeping two named instances makes each call site's own intent obvious without a comment every time.
    // D-608: both instances are rebuilt from the installed-language subset by installStores().
    private var cyrillicClassifier = LanguageClassifier(emptyMap())
    
    // D-694 (LLM Integration): the mini-LLM. All native work runs on this one thread; a question that has become pointless is
    // aborted instead of piling up behind the next one.
    private val llmExecutor = Executors.newSingleThreadExecutor()
    private val llmSession = LlmSession(
        LlamaNwpEngine.create(),
        { Tier3ModelStorage.modelFile(this).takeIf { Tier3ModelStorage.isModelInstalled(this) }?.absolutePath },
        SystemClock::elapsedRealtime
    )
    private val casus = CasusAssistant(
        score = { text, forms, limitMs ->
            scoreForms(text, forms, limitMs, isOptional = LanguageRulesRegistry.rulesFor(activeLanguage).caseProbe()?.keepsOtherForms == true)
        },
        abort = { llmSession.cancel() },
        inBackground = ::runLlm,
        onMain = { delayMs, task ->
            val runnable = Runnable { task() }
            handler.postDelayed(runnable, delayMs);
            { handler.removeCallbacks(runnable) }
        },
        onAnswer = ::onCasusAnswer,
        onSource = { learned ->
            llmStatistics.add((if (learned) LlmStatistics.Count.LEARNED_ANSWERS else LlmStatistics.Count.LLM_ANSWERS) to 1L)
            if (learned) {
                diag("AdaptKeySuggest") { "casus: learned, without the llm" }
            }
        }
    )
    
    private val llmStatistics by lazy { LlmStatistics.of(this) }
    
    /**
     * D-695: a correction the mini-LLM is asked about.
     *
     * @property isOffer D-687: the word stays without an answer, only the model can bring the correction about
     */
    private data class BrakeQuestion(val text: String, val typed: String, val corrections: List<String>, val isOffer: Boolean)
    
    /** The latest question; an older one still waiting is dropped. */
    @Volatile
    private var brakeQuestion: BrakeQuestion? = null
    
    /** The question to which the mini-LLM has answered with another word than autocorrect, and that word. */
    private var brakeAnswer: Pair<BrakeQuestion, String>? = null
    
    /** The words in the bar at the last count, so that each one counts once as long as it stays there. */
    private var countedChips = emptySet<String>()
    
    /** One engine per dictionary; a dictionary without word forms has none. */
    private val casusEngines = ConcurrentHashMap<DictionaryStore, CasusEngine>()
    
    /** When the installed model file was written, or 0 without a model; a new file means a new model. */
    private var llmModelStamp = 0L
    
    /** Set once the model could not be loaded, so that not every word tries again. */
    @Volatile
    private var llmLoadFailed = false
    private var llmWarm = false
    private var llmWarmLanguage: Language? = null
    private val llmIdleRunnable = Runnable {
        runLlm {
            if (llmSession.releaseIfIdle()) {
                handler.post { llmWarm = false }
            }
        }
    }
    
    /** The next-word predictions in the bar, as the dictionary delivered them; null while the bar shows something else. */
    private class NextWords(val text: String?, val continuations: List<Suggestion>, val extras: List<Suggestion>, val justPromoted: String?)
    
    private var nextWords: NextWords? = null
    
    /** The suggestions for the word being typed, as the search delivered them. An answer only puts them into another form. */
    private class TypedWords(
        val input: String,
        val candidates: List<Suggestion>,
        val extras: List<Suggestion>,
        var pending: String?,
        val ambiguousCasing: List<SuggestionController.DisplayItem>
    ) {
        
        /** The words as they are in the bar. */
        var shown: List<String> = emptyList()
    }
    
    private var typedWords: TypedWords? = null
    
    /** Set while the cursor gesture has just ended: the user has let go, so there is no need to wait for the caret to rest. */
    private var caretRests = false
    
    // D-641 finding 5: a native crash inside the model's Run() cannot be caught - the process just
    // dies. The persisted in-flight marker (Tier3RuntimeState) survives as the witness, and these
    // three fields carry the session's verdict: once the crash streak reaches the limit, generation
    // stays parked for this whole process (the crash loop is the thing being guarded), the marker is
    // re-armed only by a model re-import, and the first-generation canary makes the next log show
    // exactly where the death happened.
    private var llmGenerationSuspended = false
    private var firstGenerationLogged = false
    
    // D-694 / D-648: the words that the mini-LLM put into another form (lower-cased) and the word each one replaces. The bar draws
    // the letters that differ in amber. Display state only: Suggestion itself stays origin-free (the D-624 design).
    private var lastLlmCorrections: Map<String, String> = emptyMap()
    // D-404-followup: the §6-rule-5-ambiguous-noun dual-casing chips (see ambiguousCasingChips()) computed
    // for the current composing token by the most recent refreshSuggestions() call - showSuggestions() reads
    // this rather than recomputing it, since it is derived from that same call's own already-fetched
    // candidate list (no separate dictionary query). D-546: placed at their candidate's own ranked slot by
    // AmbiguousCasingPlacement.insertInPlace() while typing, no longer appended at the back.
    private var pendingAmbiguousCasingChips: List<SuggestionController.DisplayItem> = emptyList()
    
    // G-01: the active alphabet/input language, toggled by the space-bar swipe (see LayoutRegistry for the
    // layout each one uses). Kept for the service lifetime; this field-initialiser default is overwritten
    // by onCreate()'s own ActiveLanguageStore.load() before anything else can read it - D-280: defaults to
    // English here too, the one language DictionaryLoader.BUNDLED_LANGUAGES always guarantees is loaded.
    private var activeLanguage = Language.ENGLISH
    
    // D-615: whether activeLanguage was reached by an EXPLICIT user choice (the G-01 space swipe or
    // D-502's fresh-install adoption) or by an automatic one (the D-130 sustained-language promotion,
    // the removed-language fallback). With layoutFollowsExplicitLanguageSwitch on, only an explicit
    // choice takes its own physical layout with it; automatic switches keep the D-400 pin to the system
    // language. In-memory mirror of ActiveLanguageStore's persisted bit - the store is the source of
    // truth across restarts (loaded in onCreate next to activeLanguage itself), this field serves every
    // derivation in between, and every switch site updates both together. Defaults to false (the same
    // conservative direction as the store's own missing-bit default).
    private var activeLanguageExplicit = false
    
    // D-130/D-398: consecutive commits routed to some language OTHER than activeLanguage by A-03/resolveDict()
    // - once this reaches settings.sustainedLanguageSwitchThreshold, trackSustainedLanguageUsage() promotes
    // it to a real switch (a stored threshold of 0 disables the mechanism entirely). Originally English-only
    // (the field was consecutiveEnglishWords - A-03 could only ever route to English while some other Latin
    // language stayed active); D-450-followup generalised it to track WHICH language is accumulating too,
    // once resolveDict() gained a second routing target (a Cyrillic sibling) that is not always the same one
    // - see trackSustainedLanguageUsage()'s own KDoc for why this is a safe, behaviour-preserving
    // generalisation for the pre-existing English case.
    private var consecutiveForeignWords = 0
    private var consecutiveForeignLanguage: Language? = null
    
    // L-03: which layer is shown, the numeric/symbol layer's current page, the bundled emoji dataset
    // and the persisted recent/frequently-used emoji (MRU).
    private var surface = InputSurface.LETTERS
    private var symbolPage = 1
    
    // D-143: whether the currently-focused field is a recognised URL-entry field (TYPE_TEXT_VARIATION_URI)
    // - re-determined fresh per field in onStartInput, mirroring surface/loginFieldKind. Drives the letters
    // surface's URL-mode bottom row (KeyboardLayout.urlBottomRow) and short-circuits autocorrect/
    // capitalisation/suggestions exactly like a recognised login field (see finalizeAndCommit/
    // refreshSuggestions) - a domain/path is not natural-language prose either.
    private var urlMode = false
    
    // D-185: whether the focused field is a web address field, no matter whether [urlMode] has been switched off in it.
    private var isUrlVariationField = false
    
    // D-516/G-09: whether the currently-focused field allows glide strokes at all - re-derived
    // per field in onStartInput and refreshed at the two mid-field toggles that change the field's
    // own kind (the extra row's credential/URL buttons), pushed into the view (the actual arming
    // gate) every time. False for every verbatim surface (login/URL/email, no-suggestions flag).
    private var glideFieldAllowed = false
    
    // D-293/D-303: whether the currently-focused field is one of THIS APP's OWN fields that explicitly
    // declares InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS (e.g. the Learned Words casing-edit field) -
    // re-determined fresh per field in onStartInput, mirroring urlMode. Treated the same as a login/URL
    // field by every §6/learning/suggestion bypass in this file (verbatim commit, no learning, no
    // suggestions).
    //
    // D-303: MUST also check the field's own package against this app's - TYPE_TEXT_FLAG_NO_SUGGESTIONS
    // alone is not a reliable "disable AdaptKey's own smart typing" signal in the wild. A real device log
    // caught Google Keep's own note-body field setting this exact flag on itself (almost certainly only to
    // suppress Android's native spell-checker underline, not to opt out of IME-level autocorrect/
    // capitalisation/suggestions) - without the package check, D-293's bypass silently degraded every such
    // third-party field to verbatim-only commits, the reported regression: suggestions, autocorrect, and
    // even sentence/field-start capitalisation all stopped working there. Scoping to this app's own package
    // keeps the mechanism doing exactly what D-293 was actually built and confirmed for (the Learned Words
    // field) without ever matching an unrelated third-party field again.
    private var noSuggestionsField = false
    
    /**
     * D-729: whether the field takes what is typed as it stands: no correction, no automatic capitals, spaces or suggestions, nothing
     * learned. Places that mean only some of these fields ask for those instead, such as [isPasswordField] or the layout's [urlMode].
     */
    private val isVerbatimField: Boolean
        get() = loginFieldKind != LoginFieldKind.NONE || urlMode || noSuggestionsField || isCodeMode
    
    // D-729: the code mode as it was switched, and the field that belongs to. It outlives an input start that reports the same field again.
    private var codeMode = CodeModePolicy.State()
    private var codeModeField: CodeModePolicy.Field? = null
    private val codeModeApps get() = CodeModeAppStore.of(this)
    
    /** D-729: password, login and web address fields and AdaptKey's own verbatim fields keep their own behaviour instead. */
    private val isCodeModePossible: Boolean
        get() = !isPasswordField && loginFieldKind == LoginFieldKind.NONE && !urlMode && !isUrlVariationField && !noSuggestionsField
    
    private val isCodeMode: Boolean
        get() = isCodeModePossible && codeMode.effective
    
    // D-351: whether the reactive D-62 reclaim-on-caret-move (reclaimWordAtCaretRunnable, D-350) is
    // suppressed for the currently-focused field - re-determined fresh per field in onStartInput. A
    // confirmed, Gemini-specific quirk (this exact field has behaved unusually around composing-state
    // changes since the D-139/§99-101 saga): calling ic.setComposingRegion() from a reactive caret-move
    // reclaim - even once the D-350 debounce has settled - makes the field's own cursor-handle disappear and
    // its drag gesture stop mid-motion. Scoped to this one package by name, not a general mechanism: no
    // structural EditorInfo signal distinguishes "this field's handle cannot tolerate a composing-region
    // change" from an ordinary one, and every other tested app tolerates it fine. Typing-triggered reclaim
    // (handleKey's CHAR branch, appendLongPressLetter) is unaffected either way - only the D-62 "instant live
    // correction the moment the caret lands on a word with nothing typed" convenience is lost, in this one
    // app. Flagged as a special case to keep watching, not a settled, final answer - see spec §33.
    private var reclaimOnCaretMoveSuppressed = false
    
    // D-421: true from the moment a non-suppressed field's own automatic reclaim (reclaimWordAtCaretRunnable)
    // is scheduled until reclaimWordAtCaret() actually runs (successfully or not) - read by reclaimPossible()
    // so the manual chip never renders for a position the automatic reclaim is about to resolve on its own a
    // moment later, only to immediately hide again. Never set while reclaimOnCaretMoveSuppressed is true
    // (Gemini): there, nothing is ever "pending" since the automatic reclaim never runs at all, so the chip
    // must stay immediately available.
    private var reclaimPending = false
    
    // D-492 (2026-10-28): whether the AUTOMATIC composing-region reclaim must stay off for the focused
    // field because AdaptKey must never take composing ownership of text it did not write. Login-relevant
    // fields (USERNAME/EMAIL/PASSWORD), urlMode and noSuggestionsField are exactly the surfaces where an
    // external writer legitimately puts the value into the field: the system credential manager's autofill
    // fill lands, its caret echo arms the debounced reclaim, and ~100 ms later reclaimSurroundingWord()
    // marked the freshly filled value's trailing letter run (an all-letter password: the whole value) as
    // AdaptKey's own composing token - from which the next editor-side write that kills the span (a second
    // autofill pass, a form re-render) leaves a stale model the commit path later re-materialises at the
    // caret: the reported doubled password. Identical condition to reclaimPossible()'s own existing
    // exclusion (the manual chip never offered a reclaim here either) - the automatic path simply never
    // got the same rule. Typing-triggered reclaim (handleKey's CHAR branch) is unaffected: a token the
    // keyboard itself started stays owned by the keyboard.
    private val reclaimSuppressedForFieldKind: Boolean
        get() = isVerbatimField
    
    // D-158: whether the currently-focused field is a recognised email-address field - unlike urlMode,
    // this is *derived* from loginFieldKind (already reliably detected via InputType for D-142's own
    // purposes, see LoginFieldDetector's KDoc) rather than re-parsing EditorInfo a second time; re-derived
    // fresh alongside loginFieldKind in onStartInput. Drives only the letters surface's email-mode bottom
    // row (KeyboardLayout.emailBottomRow) and the G-01 space-swipe suppression - autocorrect/suggestions
    // suppression for an email field is already fully handled by the existing D-142 credential pipeline
    // (loginFieldKind != LoginFieldKind.NONE), so this flag has no role there at all.
    private var emailMode = false
    
    // D-650: whether the currently-focused field is a password field - the one common field notion,
    // computed in onStartInput beside urlMode/emailMode from the raw InputType through
    // LoginFieldDetector.isPasswordField (the D-142 credentials detection lifted to a single term:
    // TYPE_TEXT_VARIATION_PASSWORD, VISIBLE_PASSWORD, and the 0xe0 variation shared by WEB_PASSWORD and
    // NUMBER_VARIATION_PASSWORD - the user's 2026-12-11 call keeps a "show password" field a credential
    // field). Consistent with `loginFieldKind == LoginFieldKind.PASSWORD` by construction - both funnel
    // through LoginFieldDetector.classify - but held as its own property so the guards this round puts
    // behind it (the deferred auto-space materialisation, the double-shift case flip) state their intent
    // in field terms instead of re-deriving the classification at every site. Deliberately NARROWER than
    // the file's usual [isVerbatimField] bypass
    // condition: the D-650 scope is password fields - a username/email field's verbatim commit and a
    // URL field's own documented bypass behaviour are untouched (each site's own comment says which
    // condition it uses and why).
    private var isPasswordField = false
    
    // D-669: the incognito mode's three sources, held beside isPasswordField like the other field
    // concepts. [incognitoSessionOn] is the manual session state (persists across field changes until
    // tapped off - what pins the extra row open); [incognitoFieldOverrideOff] is the per-field OFF
    // override a tap sets on a flag-pressed field (cleared at every onStartInput); [incognitoFlagField]
    // is the focused field's own `IME_FLAG_NO_PERSONALIZED_LEARNING` (decoded in onStartInput from
    // imeOptions - NOT inputType - through IncognitoPolicy). [incognitoEffective] is what every guard
    // consults, re-derived in onStartInput and on every toggle tap via IncognitoPolicy.onToggle's
    // state machine. What effective means is the audit table's business (see the plan's §4): learning
    // writes are suppressed (learningSuppressed below), suggestion candidates come from the bundled
    // data only (the provider's bundledOnly flag), touch-zone learning freezes write-only, diagnostics
    // deliberately keep logging (the user's 2026-12-21 call), and the extra row pins open.
    private var incognitoSessionOn = false
    private var incognitoFieldOverrideOff = false
    private var incognitoFlagField = false
    private var incognitoEffective = false
    
    // D-671: whether the focused field is one of this app's own - in the try-it-out field, incognito does not
    // pin the extra row (see IncognitoPolicy.pinsRow).
    private var incognitoOwnField = false
    private val incognitoRowPinned: Boolean
        get() = IncognitoPolicy.pinsRow(
            IncognitoPolicy.State(incognitoSessionOn, incognitoFieldOverrideOff, incognitoFlagField), incognitoOwnField
        )
    
    // D-669-followup (user call 2026-12-21): the deactivation tap must not close the extra row
    // instantly - the row would slide away (180 ms) before the button's un-pressed background ever
    // registers, and the user could not see that the toggle actually answered. The close is therefore
    // scheduled a short, perceivable beat later (one and a half of the D-142 flash's 220 ms beats);
    // the pending close is cancelled on re-activation and at every field change, where the row's own
    // close/open logic takes over, and re-checks the mode before acting.
    private var pendingIncognitoRowClose: Runnable? = null
    
    // D-669: the one term every content-learning write consults - the D-650 audit's learning paths
    // (learnWord/learnWordStrong) plus the credential capture and the G-04
    // blacklist writes. The login/URL/own-noSuggestions/password members are belt-and-suspenders:
    // those fields' learning is already fully suppressed by the verbatim commit short-circuit and
    // the D-142/D-650 guards upstream, and restating them here changes nothing for those fields -
    // the term exists so the INCOGNITO state does not have to be spelled out at every site.
    private val learningSuppressed: Boolean
        get() = isPasswordField || isVerbatimField || incognitoEffective
    
    private lateinit var emojiDataset: EmojiDataset
    
    // D-666: the persisted favorites entries (usage counts + last-use days); the panel's favorites
    // tab shows [FavoriteEmojis.visible] of these. The seed-on-empty and the decay sweep both live
    // in [FavoriteEmojiStore.load].
    private var favoriteEntries: List<FavoriteEntry> = emptyList()
    
    // D-666: the emoji panel's remembered skin tone (0 = base forms, 1..5 = the tone variants),
    // persisted device-locally in the same prefs file as the favorites.
    private var emojiTone: Int = 0
    
    // D-666: the favorites entry whose removal the confirmation chip is waiting on - armed by a
    // favorites-grid long-press, resolved by the chip's tap, discarded untouched by every panel
    // tab switch, the panel closing, and every field change. One entry, never a list.
    private var pendingFavoriteDelete: String? = null
    // D-317/D-703: L-03's emoji search over the installed languages. Its terms are in memory only while the panel or the search shows.
    private val emojiSearchExecutor = Executors.newSingleThreadExecutor()
    private val emojiSearcher = EmojiSearcher(
        { task -> if (!emojiSearchExecutor.isShutdown) emojiSearchExecutor.execute(task) },
        { task -> handler.post(task) },
        { language -> EmojiKeywordLoader.load(this, language) },
        { language, word -> runCatching { stores[language]?.readingsOf(word)?.usualLexemes()?.map { it.lemma } }.getOrNull().orEmpty() }
    )
    private val emojiTones by lazy { EmojiTones(emojiDataset.byCategory.values.flatten()) }
    private var emojiSearchResults: List<String> = emptyList()
    // D-682: the chip words of the languages typed so far; a language is in here with null while it loads or if it has none.
    private val emojiChipWords = HashMap<Language, EmojiChipWords?>()
    // D-317: whether the keyboard is currently capturing keystrokes into emojiSearchQuery instead of the
    // real InputConnection - see enterEmojiSearch()/exitEmojiSearch() for the listener-swap mechanism.
    private var emojiSearchActive = false
    private var emojiSearchQuery = ""
    
    // D-36: system clipboard, for the direct-paste chip.
    private val clipboardManager by lazy { getSystemService(ClipboardManager::class.java) }
    // D-36-followup: keeps clipboardPeekAvailable current the moment the clipboard content actually changes,
    // without polling it - registered once for the service's lifetime in onCreate()/unregistered in
    // onDestroy(), mirroring prefsListener's own registration discipline below.
    private val clipboardPrimaryClipListener = ClipboardManager.OnPrimaryClipChangedListener { refreshClipboardSnapshotAsync() }
    
    // D-676: the clipboard history (V-05, V-06). Its file is written on a thread of its own, which finishes its work after onDestroy().
    private val clipboardHistoryWriter = Executors.newSingleThreadExecutor()
    private val clipboardHistory by lazy {
        ClipboardHistoryStore(ClipboardHistoryStore.file(this), { task ->
            if (!clipboardHistoryWriter.isShutdown) {
                clipboardHistoryWriter.execute(task)
            }
        })
    }
    private var clipboardPanel: ClipboardPanelView? = null
    
    /** D-676: between [onStartInput] and [onFinishInput]. What is known about the field, e.g. [isPasswordField], outlives it. */
    private var isFieldActive = false
    
    /** D-676: what the suggestion bar offers to do with the clipboard history, or null. */
    private var pendingClipAction: PendingClipAction? = null
    
    /**
     * An action on the clipboard history that waits for a tap in the suggestion bar.
     *
     * @property text the text of the clip that was long-pressed, or null if the whole history is to be cleared
     */
    private class PendingClipAction(val text: String?)
    
    // Only real settings keys reload the configuration (not feature-tip/setup-wizard/sweep bookkeeping),
    // and a burst of writes (backup import, migrations) is coalesced into one reload on the next loop.
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (SettingsStore.affectsSettings(key) && !settingsReloadPending) {
            settingsReloadPending = true
            handler.post(settingsReloadRunnable)
        }
    }
    private var settingsReloadPending = false
    private val settingsReloadRunnable = Runnable {
        settingsReloadPending = false
        val start = SystemClock.uptimeMillis()
        val reloaded = SettingsStore.load(this)
        val changed = reloaded != settings
        settings = reloaded
        if (changed) {
            applySettings()
        }
        diag("AdaptKey", "settingsReload: changed=$changed tookMs=${SystemClock.uptimeMillis() - start}")
    }
    
    /**
     * D-239: lets this long-lived, resident service notice a touch-calibration change made from a
     * completely different screen (`CalibrationActivity`'s style switch/reset) immediately, rather than
     * only at this service's own fixed reload points (`onCreate`, a non-restarting `onStartInputView`) -
     * see [reloadOffsetModel]'s own updated KDoc for why those alone were not reliably enough.
     */
    private val offsetModelPrefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        // Our own persistOffsetModel() write already matches the live model - no need to re-parse it.
        if (!persistingOffsetModel) {
            reloadOffsetModel()
        }
    }
    private var persistingOffsetModel = false
    
    /**
     * D-280: mirrors [offsetModelPrefsListener] - a language pack installed or removed from
     * `LanguagePacksActivity` (or the setup wizard, D-672) reloads the dictionary stores right away,
     * rather than only the next time this service happens to restart.
     */
    private val installedLanguagesPrefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        loadDictionariesAsync()
    }
    
    private val composing = StringBuilder()
    private val composingFlags = ArrayList<TapAmbiguity>()
    // D-39: the raw ACTION_DOWN tap for each composing character, in lockstep with composing/composingFlags
    // (same index, mutated at every site that mutates composingFlags) - lets an unknown token be corrected
    // from where the taps actually landed (T-02), not just the committed spelling.
    private val composingTaps = ArrayList<TapPoint>()
    // D-62: the logical edit point within composing - equal to composing.length while typing normally
    // extends the token at its end, but short of it while editing mid-word (an untouched "after" fragment,
    // reclaimed from the surrounding text, still follows). composingAnchor is the absolute document offset
    // of the composing region's start - resolved by reclaimSurroundingWord() whenever composing text
    // exists (D-159), not only during a genuine mid-word reclaim: used both to place the real cursor back
    // at composingCursor after every setComposingText() call (which otherwise always leaves it at the end)
    // and, more fundamentally, by onUpdateSelection's ownEdit check to recognise our own edits without
    // relying on the target editor's own reported composing span. -1 only while composing is empty, or if
    // an ExtractedText read genuinely failed.
    private var composingCursor = 0
    private var composingAnchor = -1
    
    // D-139: see the KDoc on its use in onUpdateSelection().
    private val selectionUpdateBurstGuard = CallbackBurstGuard()
    
    // D-149: whether the most recent onUpdateSelection - the IME's own authoritative source for selection
    // state - reported a real, non-collapsed selection. See handleBackspace() for why this is trusted over
    // a fresh InputConnection.getSelectedText(0) call.
    private var selectionCollapsed = true
    
    // D-401: the most recent onUpdateSelection's own newSelEnd, tracked unconditionally the same way
    // selectionCollapsed is - the cursor-control gesture's own live baseline (see cursorControlPosition's
    // own note for why it is only actually applied while a session is active, not read here).
    private var liveSelectionEnd = 0
    
    // D-699: the start of the live selection, or -1 while the caret is collapsed. The next letter replaces the
    // selection, so this - not the end the user happens to drag - is the position Shift is derived for.
    private var liveSelectionStart = -1
    
    // D-699: the selection changed its start, and rearmShiftForCaretMoveRunnable has not derived Shift for it yet.
    private var selectionShiftPending = false
    
    // D-492 (2026-10-30 paste shape): whether the most recent onUpdateSelection echo reported a live
    // editor-side composing span (candidatesStart/candidatesEnd both >= 0). Recorded unconditionally like
    // selectionCollapsed/liveSelectionEnd above, so it always reflects the most recently confirmed
    // reality regardless of how the callback is handled. This is the ONLY signal that distinguishes
    // "our span is still live" from "the editor killed our span" when the caret still matches the
    // expected position (the captured paste shape: candidates=[9,15] -> [-1,-1] at an unchanged caret -
    // the caret check alone kept a stale model, and the next setComposingText INSERTED at the caret
    // instead of replacing). Never used to tear anything down (spec invariant 2 - remote candidates are
    // not trusted to decide destructively); only consumed by reMarkComposingSpanIfKilled(), which
    // restores ownership additively after a synchronous content/caret verification, and by the cosmetic
    // rewrite gate in composingPreviewRunnable. Defaults to true: until an echo says otherwise, the
    // conservative assumption is a live span, so neither the gate nor the re-mark can fire from stale
    // absence of evidence.
    private var lastEchoComposingSpanPresent = true
    
    // Editor IPC accounting: every read/write through currentInputConnection is tallied by the
    // CountingInputConnection wrapper (see getCurrentInputConnection). mutations doubles as a write serial.
    private val editorIpc = EditorIpcCounter()
    private var countingIc: CountingInputConnection? = null
    // Set once this connection's getSurroundingText answered null or without an offset: offset-needing
    // reads then go straight to getExtractedText instead of paying two round-trips each time.
    private var surroundingOffsetUnsupported = false
    // Marks for the per-word tallies logged with finalizeAndCommit's timing line.
    private var wordIpcReadsMark = 0L
    private var wordIpcFullExtractsMark = 0L
    
    // Carets our own edits are expected to produce - lets onUpdateSelection classify stale echoes and
    // lets the post-commit reclaim skip its read without IPC. See ExpectedCaretLedger.
    private val caretLedger = ExpectedCaretLedger()
    // Bumped on every onUpdateSelection; keys reclaimPossibleCache together with editorIpc.mutations.
    private var selectionEchoSerial = 0L
    private var reclaimPossibleCacheEcho = -1L
    private var reclaimPossibleCacheMutation = -1L
    private var reclaimPossibleCacheValue = false
    
    // True while the character after the composing token's end is known (from the reclaim read at
    // token start) - it is then never a word character (WordExtent's run stops before it), so
    // isEditingMidWord needs no per-letter IPC. Reset with the token.
    private var tokenEndFollowerKnown = false
    
    // composingCaseLocked marks a token whose casing the user fixed explicitly (G-05 double-tap Shift
    // toggle), so it is committed verbatim (bypassing autocorrect and §6).
    private var composingCaseLocked = false
    
    private var capsMode = CapsMode.NONE
    private var tokenSentenceStart = false
    private var tokenAfterHyphen = false
    
    // D-373: the hyphen segment's own predecessor, and whether that predecessor was itself at a sentence
    // start - see captureTokenContext()'s own D-373 note and CapitalisationEngine's own
    // previousSegmentPropagates() for how these two are actually used.
    private var tokenPreviousHyphenSegment: String? = null
    private var tokenPreviousHyphenSegmentAtSentenceStart = false
    
    // D-373-followup (v2): true when captureTokenContext() just live-armed Shift for the D-373
    // hyphen-propagation case - consumed by reclaimWordAtCaret() the same way shiftArmedByDelete already is,
    // so its own subsequent armShiftForNextWord() call (D-313's reactive re-derivation, for a genuinely
    // different reason) does not immediately overwrite it back to the generic "not a sentence start" answer.
    // Root-caused from a real device log: the debounced D-62 reclaim fires ~100ms after the hyphen commits
    // (composing is empty there too) and calls captureTokenContext() a second time, then armShiftForNextWord()
    // right after silently clobbered what the first call had just armed - functionally invisible by the time
    // the user actually typed the next letter (captureTokenContext() runs a third time, right at that
    // keystroke, correctly re-arming again), but visibly flickered true->false on the keyboard in between.
    private var tokenShiftLiveArmed = false
    
    // D-378-followup (v2): mirrors tokenShiftLiveArmed above for the *other* Shift-preservation case -
    // armShiftForNextWordUnlessOpener() sets this to whether the delimiter it was just asked about was a
    // recognised opener, so reclaimWordAtCaret()'s own armShiftForNextWord() call (D-313's reactive
    // re-derivation, unrelated to D-378) does not clobber a Shift state D-378 deliberately left untouched a
    // moment earlier. Root-caused from a real device log identical in shape to D-373-followup (v2): the
    // debounced D-62 reclaim fires ~100ms after the opener commits and, until this fix, always re-derived
    // fresh regardless - correctly leaving Shift alone right at commit time, then silently turning it off a
    // moment later. Always reassigned (not just set true) on every commit, opener or not, so a later
    // non-opener commit correctly clears a still-pending true from an earlier one.
    private var shiftPreservedAfterOpener = false
    
    // D-142: the currently focused field's login-relevance, classified from EditorInfo in onStartInput.
    // Drives both the suggestion pipeline (the credential list instead of the dictionary for USERNAME/
    // EMAIL, nothing at all for PASSWORD) and what gets learned (see captureCredentialIfLoginField).
    private var loginFieldKind = LoginFieldKind.NONE
    
    // D-142: whether this field's value has already been captured once - prevents double-reinforcing the
    // same observation should both handleEnter() and onFinishInput() fire for the same field.
    private var credentialCaptured = false
    
    // D-142: what LoginFieldDetector.weakSignalKind() found for the current field (only ever computed when
    // loginFieldKind is still NONE) - drives the button and its flash nudge in the suggestion bar's row
    // (onStartInputView()), never suggestion behaviour by itself; also what toggleCredentialMode()
    // activates into when the user actually taps the nudged button.
    private var weakSignalKind = LoginFieldKind.NONE
    
    // D-142: whether the current loginFieldKind was switched on by hand rather than
    // reliably detected from InputType - only a manually-activated mode can be toggled back off again by
    // the same button (a reliably-detected EMAIL/PASSWORD field is never user-toggleable).
    private var credentialModeManuallyActivated = false
    
    // D-174: a running in-memory copy of every fragment [commitVerbatimFieldFragment] has committed into
    // the current login-relevant field (reset per field in onStartInput) - [captureCredentialIfLoginField]'s
    // fallback when InputConnection.getTextBeforeCursor() itself is already unusable (see that function's
    // own KDoc for why this is needed at all, confirmed from a real device log: some editors - K9 Mail's
    // recipient field, converting the typed address into a chip - tear the connection down for that field
    // so fast that even onFinishInput()'s own read of it comes back null).
    private val credentialSnapshot = StringBuilder()
    
    // D-191: contact-derived email addresses for the currently focused EMAIL field, loaded once per field
    // focus (see loadContactEmailsAsync/onStartInput) rather than per keystroke, mirroring D-160's own
    // "not on the hot path" reasoning for an external, unpredictably-sized read. null until the async load
    // for the current field completes (or was never started); never persisted - see the class's own KDoc
    // reference to D-191 in AdaptSettings.
    private var contactEmailCache: List<String>? = null
    
    // D-700: an e-mail address typed in an ordinary field, see EmailTokenPolicy. addressActive is only the last answer for what
    // the bar and the glide gate show; everything that changes text asks addressBefore().
    private var addressActive = false
    private var addressContactsRequested = false
    private val addressLead = AddressLead<LearnRecord>()
    private var addressLeadPossible = false
    
    // D-700: what the commits have learned since the outermost finalizeAndCommit started, for addressLead.
    private val commitLearnRecords: MutableList<LearnRecord> = ArrayList()
    
    // D-700: whether Shift was armed by a press, and whether the composing word got its capital without one.
    private var shiftPressed = false
    private var tokenAutoCapital = false
    private val contactsExecutor = Executors.newSingleThreadExecutor()
    
    // Address-book names as in-memory known words (d191_contact_names_enabled): one lexicon shared by the
    // per-language read-side decorators the providers and capitalisation engines run on. Never persisted.
    private val contactNameLexicon = ContactNameLexicon()
    private var contactNameStores: Map<Language, ContactNameDictionaryStore> = emptyMap()
    private val contactNamesSource by lazy {
        ContactNamesSource(this, handler, contactsExecutor, contactNameLexicon) { prewarmContactNameStores() }
    }
    
    // A-03: the text before the cursor captured at token start, so the language of the recent context
    // (this text plus the token being typed) can be judged without re-reading the field per keystroke.
    // Capped like captureTokenContext's own read, also for the reclaim path's whole-text extract.
    private var tokenContextBefore = ""

        set(value) {
            field = if (value.length > MAX_CONTEXT_LOOKBACK) value.takeLast(MAX_CONTEXT_LOOKBACK) else value
        }
    
    // T-05 / A-06: the letter inferred for the most recently committed letter-ambiguous space; armed for
    // the immediately following token, which may be merged back onto it (e.g. "aber  ald" -> "aber bald").
    private var pendingMergeChar: Char? = null
    
    // C-07: shift-grace state. The current word start may be auto-armed to uppercase by a field mandate
    // (§6); shiftGuardedArm marks a "surprising" mid-sentence arm whose disarming Shift press is ignored
    // during settings.shiftGraceWindowMs (measured from shiftArmTime). A press accepted after the window
    // that lowers a guarded arm is a deliberate override and neutralises the mandate for this token.
    private var shiftArmTime = 0L
    private var shiftGuardedArm = false
    private var fieldMandateOverridden = false
    
    // Time of the last Shift press, for detecting a double-tap that toggles the current word's first
    // character (G-05). The double-tap window length is configurable via settings.doubleTapDelayMs.
    private var lastShiftTime = 0L
    
    // D-348: time of the last Backspace press, for detecting a double-tap that triggers A-07's undo
    // when settings.doubleTapBackspaceUndo is on. Reuses the same doubleTapDelayMs window as G-05.
    private var lastBackspaceTime = 0L
    
    // D-670: time of the last space written into the document by one of the app's own commit paths -
    // the ordinary Space press, or a chip/glide acceptance's suggestionTrailingSpace (the D-416
    // materialisation sites are deliberately NOT anchors: a materialised space is always followed by
    // composing text within the same keystroke, so the composing-empty guard makes them unreachable
    // as the gesture's first space). This is the "first space" of the double-space → period gesture:
    // a second Space press within settings.doubleTapDelayMs of this timestamp converts the trailing
    // space into a sentence period through the ordinary punctuation path. Zeroed at every break site,
    // mirroring D-489's own rule for the Shift pair: any keystroke on a key other than Space (the
    // block at the top of handleKey), a long-press and its popup alternative, the D-269 selection
    // consumption, a genuine external caret move - broken in reclaimWordAtCaret's genuine-move
    // branch, where the ledger's own-commit early-out has already exempted our own commit's echo
    // (breaking in onUpdateSelection instead killed every pair: the first Space's own caret echo
    // looks exactly like an external move there) - and every field change: no arming state of any
    // kind crosses a field boundary.
    private var lastSpaceWriteTime = 0L
    
    // D-335: set by applyShiftAfterDelete() when the deleted character was uppercase, so the immediately
    // following reclaimWordAtCaret() (triggered by onUpdateSelection once composing empties) does not call
    // armShiftForNextWord() and overwrite the delete-derived Shift state with a fresh sentence-start
    // derivation - the D-313 armShiftForNextWord call in reclaimWordAtCaret was added for tap-into-word
    // caret moves, but onUpdateSelection cannot distinguish that from a backspace that just emptied
    // composing, so it clobbered the G-05 addendum's re-arm every time. Consumed once in reclaimWordAtCaret,
    // and also cleared at the top of handleKey as a safety net for the case no reclaim fires.
    private var shiftArmedByDelete = false
    
    // D-491: set by handleShift()'s ordinary toggle branch on every manual Shift press, in BOTH directions
    // (the arm and the deliberate disarm alike - a registered input must never be retroactively undone).
    // The commit echo of the word typed just before the press schedules the debounced caret re-derivation
    // (reclaimWordAtCaret's / rearmShiftForCaretMoveWhenReclaimSuppressed's rearmShiftForCaretMove, fired
    // ~RECLAIM_DEBOUNCE_MS later while composing is still empty), and that derivation overwrote the fresh
    // manual state with the position-derived answer - mid-sentence almost always lowercase. A Shift press
    // landing inside that ~100 ms window was therefore silently wiped ("was ich angetippt habe, darf nicht
    // durch Verschmieren wieder aufgelöst werden"); the confirming device log (§513): SHIFT processed 99 ms
    // after the commit echo -> derivation fired 1 ms later -> next letter lowercase, while the same press
    // 260 ms / 378 ms after its echo survived and capitalised. Consumed once by rearmShiftForCaretMove(),
    // which then skips armShiftForNextWord() exactly once; the derivation for any LATER genuine caret move
    // still runs (D-313 preserved), and Shift is a one-shot consumed by the next letter anyway, so the one
    // skipped derivation can never strand a stale arm. Safety nets: cleared at the top of handleKey (next
    // to shiftArmedByDelete's own) and in onStartInput, so an unconsumed flag at most suppresses one
    // derivation and can never outlive the field.
    private var shiftSetByManualPress = false
    
    // D-07: characters removed during the current accelerating backspace hold; drives the switch from
    // character-wise to word-wise deletion once roughly three words have gone.
    private var backspaceHeldChars = 0
    
    // D-29: armed right after a suggestion is accepted (which appends a space); an immediately following
    // punctuation mark removes that space. Cleared as soon as anything else is typed.
    private var pendingSuggestionSpace = false
    
    // D-123: a suggestion-bar tap's own commitText() generates an asynchronous onUpdateSelection callback
    // that, since composing is already empty by the time it lands, calls reclaimWordAtCaret() - which
    // would otherwise unconditionally clear pendingSuggestionSpace above before the very punctuation check
    // it exists for ever gets to run. Armed for exactly the one reclaim call that follows a suggestion tap.
    private var suppressNextReclaimSpaceReset = false
    
    // D-36-followup: the same D-123 echo problem, but for openClipboardPeek()'s own directly-built bar
    // content instead of pendingSuggestionSpace - see scheduleReclaimAndChipRefresh()'s own KDoc for why a
    // time window is used here rather than a single-consume flag like suppressNextReclaimSpaceReset above.
    private var reclaimChipRefreshSuppressedUntil = 0L
    
    // D-416: no live flag lives here any more for the sentence-punctuation auto-space (formerly
    // pendingPunctuationSpace/pendingPunctuationSpacePos, D-262/D-279/D-320) - the deferred model never
    // physically inserts the space until the next real character resolves it, so "is a space pending right
    // here" is simply re-derived on demand from the real document (composing empty, the character right
    // before the cursor is in SENTENCE_PUNCTUATION) wherever it is needed, the same "read fresh, never trust
    // a stored flag" philosophy A-07's own undo already applies. See handlePunctuationDelimiter and
    // armShiftForNextWord for the full account.
    
    // A-07 post-commit autocorrect undo state, armed only for the keystroke directly after a commit.
    private var undoTyped: String? = null
    // D-682: the word the last emoji chip replaced, for Backspace. Ends together with the other undo state.
    private var emojiReplacement: EmojiReplacement? = null
    private var undoCommitted = ""
    private var undoDelimiter = ""
    // D-13: set when the armed undo would revert an A-05 split; undoing it then learns the rejoined word,
    // so a real word the split mangled (e.g. "Backspace" -> "Back Space") is trained and never split again.
    private var undoWasSplit = false
    // D-289: set when the armed undo would revert accepting a B-03 hyphen-compound chip - unlike an ordinary
    // correction/split, undoCommitted's own "typed" counterpart is only the partial prefix that was composing
    // at tap time (e.g. "Tro"), never a real, complete word, so performAutocorrectUndo() must not re-learn it
    // or shift the bigram context onto it the way the ordinary/split branches do (see that function's own
    // KDoc). Only ever set by onSuggestionClicked()'s Kind.COMPOUND branch.
    private var undoWasCompound = false
    // D-391: set when the armed undo would revert a cross-word fusion (applyFusion) - unlike an ordinary
    // correction/split, the restored text spans two words (previousWord's own text plus the current token,
    // joined by a real space), so performAutocorrectUndo() must split undoTyped back apart and re-derive
    // previousWord/previousPreviousWord itself, rather than treating the whole restored text as one word the
    // way the plain/split branches do.
    private var undoWasFusion = false
    // D-391: the fragment applyFusion() actually un-learned (because it did not independently resolve as a
    // real word), if any - re-learned on undo via learnWordStrong(), mirroring undoWasSplit's own
    // learnWordStrong(typed) precedent. Null when the fusion touched no such fragment (e.g. "Ar" in the
    // reported "Ar eitstag" -> "Arbeitstag" example, which is itself a real word and was left untouched).
    private var undoFusionUnlearntWord: String? = null
    // D-140: exactly what learnWord() did for the committed word(s) - one entry for a plain correction,
    // two (left, right) for a split - so performAutocorrectUndo() can precisely un-learn it, rather than
    // leaving the rejected commit's dictionary/bigram reinforcement in place forever.
    private var undoLearnRecords: List<LearnRecord> = emptyList()
    // D-140: the single touch-model sample a D-39 raw-coordinate correction actually changed, so it alone
    // (never the whole token - an ordinary dictionary/diacritic/split correction is never a touch-
    // resolution error) can be un-trained on undo. Null whenever the correction was not raw-coordinate-based.
    private var undoRawCorrection: OffsetModel.LearnedTap? = null
    
    /**
     * The text before the caret whose last word is finished: the text last inserted for a shortcut in this field (D-677), or what stood there
     * when the code mode ended (D-729). See [isBehindFinishedText].
     */
    private var finishedText = ""
    
    // D-403/D-359: armed by performAutocorrectUndo() with the exact text just reverted to - the very next
    // finalizeAndCommit() call for a matching token bypasses every correction mechanism (diacritic
    // restoration, autocorrect, A-05 split, A-06 merge) so it reaches the ordinary learnWord() path
    // uncorrected, giving the reverted word a fair, ordinary +1 towards promotion instead of being silently
    // re-corrected away again before it can ever count a second time. Consumed (cleared) by the very next
    // finalizeAndCommit() call regardless of whether it actually matches - a one-shot protection for exactly
    // one retry, never a standing suppression; a retry that differs from the reverted text in any way is
    // simply not protected, and ordinary correction rules apply to it immediately.
    private var revertSuppressedWord: String? = null
    
    // D-248: the last few LearnRecords learnWord()/learnWordStrong() produced (every outcome except
    // LearnOutcome.SKIPPED, which changed nothing) - unlike the A-07 undo state above, this deliberately
    // survives any number of intervening keystrokes, not just the one directly after the commit. Checked by
    // maybeUnlearnOnBackspaceReturn() whenever a plain backspace lands with the caret back at the end of one
    // of these words - most commonly after backspacing back through one or more stray Enters that
    // prematurely committed a half-typed word, but not scoped to that shape specifically. Newest last,
    // capped at RECENT_LEARN_HISTORY_SIZE.
    private val recentLearnRecords: MutableList<LearnRecord> = ArrayList()
    
    private val handler = Handler(Looper.getMainLooper())
    private val resortRunnable = Runnable {
        controller.resort()
        showSuggestions()
    }
    // D-347/D-350: debounces the D-62 reactive reclaim-on-caret-move (reclaimWordAtCaret(), scheduled below
    // whenever composing is empty and the caret lands somewhere new) - firing it synchronously on every
    // single intermediate position during an active cursor-handle drag repeatedly touched the composing
    // region (setComposingRegion()) in the Gemini search field, which - confirmed from a real device log -
    // stalled that field's own drag-handle tracking (not observed elsewhere). Only the position that is
    // still current once the debounce elapses is ever reclaimed; an ordinary single tap into a word settles
    // well within the delay and reads as instant. Cancelled in clearComposing() so a stale reclaim can never
    // fire once the caret has since moved on to something else (a keystroke, a fresh field).
    private val reclaimWordAtCaretRunnable = Runnable { reclaimWordAtCaret() }
    
    // D-414-followup: a *separate* debounced runnable, scheduled alongside reclaimWordAtCaretRunnable above
    // but never gated by reclaimOnCaretMoveSuppressed - the manual Reclaim chip's own visibility must stay
    // live even in a field (Gemini) where the reactive *reclaim itself* is deliberately suppressed, otherwise
    // the chip can never appear in exactly the situation it exists for. Kept genuinely separate from - not
    // folded into - the reclaim runnable above: it only ever reads (reclaimPossible() never calls
    // setComposingRegion), so it carries none of D-351's own risk, but it still needs the same debounce
    // discipline (not fired on every intermediate position during a drag) for the same performance reason the
    // reclaim runnable was debounced for in the first place (D-347/D-350).
    // D-416-followup: also re-checks the pending-space dot for the same reason - a plain caret move away
    // from a sentence-ending mark previously left it lit, since armShiftForNextWord() (the only other place
    // that updates it) is never called for a mere caret move either.
    private val reclaimEnabledRunnable = Runnable {
        currentInputConnection?.let { updatePendingSpaceIndicator(it) }
        // D-36-followup: also the natural re-check point for the peek button's own 5-minute staleness - the
        // caret settling on a new position happens often enough during real typing that a dedicated timer
        // would add for no real benefit; see updateClipboardPeekAvailability()'s own KDoc. Served from the
        // cached clipboard snapshot here (no clipboard IPC on every caret settle).
        updateClipboardPeekAvailability(useCache = true)
        showSuggestions()
    }
    
    // D-455: a third debounced runnable alongside the two above, scheduled only in a
    // reclaimOnCaretMoveSuppressed field (Gemini) where reclaimWordAtCaretRunnable itself never runs - the
    // composing-region reclaim must stay suppressed there (D-351), but Shift/Caps still needs re-deriving
    // fresh for the new caret position (D-313/D-406's own "every newly-reached position gets Shift
    // re-derived" principle), which was previously only ever done as a side effect of the now-suppressed
    // reclaim. See rearmShiftForCaretMoveWhenReclaimSuppressed()'s own KDoc. Cancelled in clearComposing()
    // for the identical reason reclaimWordAtCaretRunnable is.
    private val rearmShiftForCaretMoveRunnable = Runnable { rearmShiftForCaretMoveWhenReclaimSuppressed() }
    
    // D-211: the actual search now runs on this dedicated background thread (mirroring the existing
    // llmExecutor precedent), so it never blocks the main thread (or the key-press flash render)
    // the way D-160's original Handler.postDelayed-on-the-main-thread debounce still did once its delay
    // elapsed.
    //
    // A genuinely forced thread kill was considered and rejected: Thread.stop() has been deprecated since
    // Java 1.2 for good reason (it can tear a shared data structure - a SQLite cursor mid-iteration, a
    // mutable map - apart at an arbitrary point) and is not reliably available on current JDKs at all.
    // Cooperative cancellation is used instead: expensiveSuggestionSeq is bumped on every fresh (non-
    // deferred) keystroke, and the background search polls it - once at the very start (a call that is
    // already stale before it even begins never touches the database at all) and again once per candidate
    // inside DictionarySuggestionProvider's own costlier searches (see their KDoc), so a call superseded
    // partway through stops there rather than finishing pointless work. The result is checked for
    // staleness a third time, on the main thread, right before it would ever be applied - so a callback
    // that still manages to "funk rein" late (the background thread finished just as, or just after,
    // another keystroke landed) is recognised as stale and discarded rather than overwriting a newer state.
    //
    // D-215: D-211/D-213 also removed the delay *before* dispatching to this executor entirely, reasoning
    // that a background thread never blocks the main one, so nothing was left for a fixed wait to protect
    // against - true, but incomplete: a real device log of genuinely *slow*, deliberate typing (so no
    // stale-request backlog could exist to explain it) still showed the same per-character slowdown,
    // proving the dominant cost was never wasted/discarded work in the first place, but the *necessary*
    // computation itself scaling with token length (O(token length x per-position store round-trips) -
    // see TokenRepair's own D-214 KDoc). The user's own diagnosis: while genuinely typing fast, the eyes
    // are on the keyboard, not the suggestion bar - a fuzzy chip, a raw-coordinate correction chip (D-39/
    // T-02/T-03), or a highlight colour that flashes in and out between keystrokes cannot be perceived or
    // acted on in time, so computing any of it at all - even off-thread, even for a token that is *not*
    // stale - is spent for nothing during a fast burst. The delay is restored below (dispatchExpensiveSuggestionSearch()),
    // now purely to decide *whether it is worth computing this at all*, not to protect the main thread -
    // that job stays with the background executor and the staleness checks above.
    private val expensiveSuggestionExecutor = Executors.newSingleThreadExecutor()
    private val expensiveSuggestionSeq = AtomicInteger(0)
    private val expensiveSuggestionRunnable = Runnable {
        dispatchExpensiveSuggestionSearch(composing.toString(), previousWord, previousPreviousWord)
    }
    
    // D-346: true while a deferred expensive-suggestion search is scheduled (or in flight) and its result
    // has not yet been applied back on the main thread. Drives the "…" loading placeholder in the bar when
    // the hot path found nothing - cleared when the deferred result lands, when composing is cleared, or
    // when a backspace-repeat suppresses the deferred pass entirely.
    private var expensiveSuggestionPending = false
    
    /**
     * §125 / D-194: the cached result of the S-05/§47 split-preview/highlight colouring decision for
     * exactly one composing token's text, alongside [composingPreviewFor] which records which text it was
     * computed for. See [composingPreviewRunnable].
     * 
     * @property split the live A-05-split colour preview, or null when none applies
     * @property highlighted whether the whole token should render in the recognised-word colour
     */
    private data class ComposingPreview(val split: SplitResult?, val highlighted: Boolean)
    
    // D-213: §125/D-194 originally judged this "cheap enough" to leave on the main thread, debounced only
    // (not backgrounded like D-211's own suggestion search) - wrong, confirmed only after D-211/D-212
    // (background thread + WAL for the *suggestion* search) still showed no improvement on a fresh device
    // log. Traced from there: trySplit() tries every split point of the composing token (candidateAt()'s
    // own KDoc: up to ~8 store round-trips each - resolveWord() x2, frequencyOf() x3, partsOfSpeech() x2,
    // bigramFrequency()), so a ~10-character token can cost 50+ SQLite reads in one call - the exact same
    // "cost scales with token length, never short-circuits for an unresolved token" shape D-208 already
    // fixed for fuzzy matching, just in a different function this project's own prior reasoning had not
    // actually measured. Runs on this dedicated executor now, mirroring expensiveSuggestionExecutor's own
    // shape and sharing its staleness signal (expensiveSuggestionSeq) - a fresh keystroke invalidates both
    // kinds of deferred work identically, so one counter is enough. Kept as a *separate* executor (not
    // reusing expensiveSuggestionExecutor itself) so the two searches can run concurrently with each other
    // under WAL (D-212) instead of queueing behind one another on a shared thread.
    private val composingPreviewExecutor = Executors.newSingleThreadExecutor()
    
    // The per-key hot candidate search (see dispatchHotSuggestionPass); results are applied only while
    // their generation is still current.
    private val suggestExecutor = Executors.newSingleThreadExecutor()
    private val hotSuggestionGate = GenerationGate()
    // The composing text whose hot pass is dispatched but not yet rendered: while it equals composing, the
    // bar still shows chips built for an earlier text (see onSuggestionClicked).
    private var hotPassPendingInput: String? = null
    // D-657: the current time-completion chips, while a bare digit run sits directly before the caret.
    // The chips do NOT live in SuggestionController state (their kinds are not representable through
    // update()/displayed) - they are stored here and re-asserted by showSuggestions()'s own takeover
    // branch, because a digit commit's echo renders (the D-123 reclaim/shift-arm renders firing on the
    // commit's own onUpdateSelection) rebuild the bar from controller state and would otherwise wipe a
    // bare setSuggestionBarItems push within the same beat (the first device round's finding: "Bei guten
    // Zahlen kommen leider keine Chips" - the chips never survived past the echo). The takeover SYNCs
    // against the live document on every render: identical chips re-assert, a different valid run is
    // adopted (a Backspace shortening "1536" to the equally valid "153" is a mutation the gate never
    // sees - the second/third device-round findings), no run drops the state. Cleared by
    // clearSuggestions(), by refreshSuggestions()'s entry (ordinary typing always wins), and by the tap
    // branch once a chip is accepted; re-set on every digit-commit gate re-evaluation.
    private var timeCompletionItems: List<SuggestionController.DisplayItem>? = null
    
    // D-674: the calculator evaluation chip's one alive state - the anchored term plus its
    // result (formatted) or its error message; null when no chip is armed. Every render and
    // every tap re-derives the anchor from the live document (MathTerm.anchor) - this field
    // carries no caret positions, it is dead by derivation, never by a stored position.
    private var calcEvalChip: CalcEvalChip? = null
    
    /** D-674: see [calcEvalChip]. [formatted] is null exactly when this is the error chip
     * ([errorText] carries the localized message, ÷0/∞/NaN); a result chip carries [formatted]
     * and no error text. */
    private class CalcEvalChip(val term: String, val formatted: String?, val errorText: String?)
    // The token's pipeline as of the latest hot dispatch, reused by the deferred pass for the same input.
    private var lastPipelineSnapshot: PipelineSnapshot? = null
    private var lastPipelineInput: String? = null
    
    // The precomputed commit decision for the composing token (see requestCommitPlan / finalizeAndCommit).
    private val commitPlanExecutor = Executors.newSingleThreadExecutor()
    private val commitPlanSlot = LatestTaskSlot<CommitPlanKey, CommitPlan>()
    
    // Learning writes (learn/learnContext/unlearn/reinforcement) run here, in commit order, one
    // transaction each - see DictionaryWriter for the ordering and read-after-write rules.
    private val dictionaryWriter = DictionaryWriter(Executors.newSingleThreadExecutor()) { e ->
        Log.w("AdaptKeyLearn", "dictionary write failed", e)
    }
    
    // D-213: composingPreviewRunnable's own InputConnection-touching work (isEditingMidWord, updateComposing)
    // stays on the main thread - Android's InputConnection contract expects the IME's own main thread, not
    // an arbitrary background one - only the dictionary computation (trySplit()/isKnownWord()) is dispatched
    // to composingPreviewExecutor. D-215: dispatching itself still waits for EXPENSIVE_SUGGESTION_DELAY_MS
    // of real stability (scheduleComposingPreviewRefresh) - D-213 had removed that delay on the reasoning
    // that the background thread never blocks the main one, which is true but incomplete: a device log of
    // genuinely slow, deliberate typing (so no stale-request backlog could explain it) still showed the
    // same per-character slowdown, and while typing fast the eyes are on the keyboard anyway - a highlight
    // colour flashing in and out between keystrokes cannot be seen in time, so it is not worth computing at
    // all until there is real evidence of a pause, not just worth computing off-thread. See ComposingPreview
    // / scheduleComposingPreviewRefresh / updateComposing().
    private var composingPreviewToken: String? = null
    private var composingPreviewFor: String? = null
    private var composingPreview = ComposingPreview(null, false)
    private val composingPreviewRunnable = Runnable {
        val expected = composingPreviewToken
        composingPreviewToken = null
        val ic = currentInputConnection
        if (expected == null || ic == null || expected != composing.toString()) {
            return@Runnable
        }
        // D-213: only the cheap, InputConnection-dependent reads happen here, on the main thread - the
        // actual dictionary work (trySplit()/isKnownWord(), see splitPreview()/shouldHighlightComposing()'s
        // own former bodies) is dispatched below. composingTaps/composingFlags are mutable fields the main
        // thread keeps editing on every subsequent keystroke, so spaceAmbiguousIndices() must be snapshotted
        // into a plain, no-longer-shared Set here too - reading it from the background thread later would
        // be a genuine data race, not just a staleness risk.
        val editingMidWord = isEditingMidWord(ic)
        val ambiguous = spaceAmbiguousIndices()
        val previous = previousWord
        val highlightEnabled = config.highlightEnabled
        val autoSplitMode = settings.autoSplitMode
        // D-238: also compute the split when autocorrect is disabled, even with the S-05 highlight off -
        // this same cached value now also backs the position-1 split-suggestion chip that stands in for
        // the silently-suppressed A-05 auto-apply (see refreshSuggestions()). D-352: also computed whenever
        // the mode is explicitly CHIP_ONLY, independent of the highlight/autocorrect settings - and never
        // computed at all when the mode is OFF, regardless of either of those (an explicit "off" must mean
        // off, not merely "no longer auto-applied"). Must not otherwise depend on the unrelated highlight
        // display preference.
        val needsSplit = autoSplitMode != AutoSplitMode.OFF &&
            (highlightEnabled || !settings.autocorrectEnabled || autoSplitMode == AutoSplitMode.CHIP_ONLY) &&
            !editingMidWord
        // D-352: the split-chip refresh (below) must also fire for CHIP_ONLY, not only the older
        // "autocorrect disabled entirely" case.
        val needsSplitChipRefresh = !settings.autocorrectEnabled || autoSplitMode == AutoSplitMode.CHIP_ONLY
        val seq = expensiveSuggestionSeq.get()
        // Captured here: selectActiveDictionary reassigns both on every key.
        val repair = tokenRepair
        val previewProvider = provider
        val barrier = dictionaryWriter.barrier()
        composingPreviewExecutor.execute {
            if (seq != expensiveSuggestionSeq.get()) {
                return@execute
            }
            awaitQuietly(barrier)
            val split = if (needsSplit) {
                repair.trySplit(expected, ambiguous, previous) { seq != expensiveSuggestionSeq.get() }
            } else {
                null
            }
            val highlighted = highlightEnabled && !editingMidWord && previewProvider.isKnownWord(expected)
            handler.post {
                val freshIc = currentInputConnection
                if (seq == expensiveSuggestionSeq.get() && freshIc != null && composing.toString() == expected) {
                    // D-492 (2026-10-30 paste shape): this rewrite is purely cosmetic (the same text,
                    // re-sent only to apply colour styling), but setComposingText over a dead editor-side
                    // span INSERTS at the caret - the captured duplication. reMarkComposingSpanIfKilled()
                    // restores a verified-dead span first; when it cannot (unverifiable no-span echo),
                    // the rewrite is skipped: a false skip loses only a colour update, a false pass
                    // duplicates text. A live-span or empty-composing state passes through unchanged.
                    if (reMarkComposingSpanIfKilled(freshIc)) {
                        composingPreviewFor = expected
                        composingPreview = ComposingPreview(split, highlighted)
                        updateComposing(freshIc)
                        // D-238/D-352: the split-suggestion chip is read directly from composingPreview inside
                        // refreshSuggestions() - without this, it would only appear once the *next* keystroke
                        // happened to call refreshSuggestions() again, not as soon as this debounced result
                        // actually lands.
                        if (needsSplitChipRefresh) {
                            refreshSuggestions()
                        }
                    } else {
                        diag(
                            "AdaptKeyJitter",
                            "composingPreviewRunnable: styled rewrite skipped - editor span dead and not restorable " +
                                "(setComposingText would insert), token=\"$expected\""
                        )
                    }
                }
            }
        }
    }
    
    // D-161/D-250: reported sporadically, no repro yet - the keyboard occasionally appears to render
    // underneath the gesture navigation bar until the first touch. Candidate mechanism (from reading the
    // code, not yet confirmed from a device log): onApplyWindowInsets is not guaranteed to be delivered
    // before the input view's first visible frame, so applyWindowInsetsPadding() may not have run yet at
    // that point. This recheck, scheduled from onStartInputView, re-reads the real current insets directly
    // (no dependency on a further callback) and self-heals a stale padding if one is found - logging only
    // when it actually corrects something, so a real occurrence is finally caught rather than guessed at.
    // D-250: a single one-shot check (§104) did not catch the race reliably enough - retuned to
    // WINDOW_INSETS_RECHECK_MAX_ATTEMPTS repeats, WINDOW_INSETS_RECHECK_DELAY_MS apart, since the check
    // itself is already cheap and idempotent (a no-op once the padding is already correct), so the repeated
    // polling costs nothing worth worrying about. windowInsetsRecheckAttempt is reset to 0 alongside every
    // (re)scheduling in onStartInputView, so a fast field/app switch always gets its own full run of retries.
    private var windowInsetsRecheckAttempt = 0
    
    // D-274: the actual bottom padding applyWindowInsetsPadding() last applied to inputRoot reclaims
    // lastAppliedSpaceExtensionPx of the raw inset for AdaptKeyboardView's own D-260 space-touch-extension
    // padding instead - windowInsetsRecheckRunnable's own "expected" value must account for that same
    // subtraction, or it permanently disagrees with the correct, already-applied padding (see the runnable's
    // own comment for the full story). Updated only from applyWindowInsetsPadding() itself, never guessed.
    private var lastAppliedSpaceExtensionPx = 0
    
    private val windowInsetsRecheckRunnable: Runnable = Runnable {
        // D-275: the actual check/correct logic is nested inside these guards rather than early-returning
        // out of the whole runnable, specifically because "the view is not attached yet" / "insets have not
        // been delivered yet" is not a reason to skip - it is *exactly* the race this mechanism exists to
        // outlast. An early return here used to also skip windowInsetsRecheckAttempt++/the reschedule below,
        // silently abandoning the entire retry chain the moment the very first tick happened to land before
        // the view was ready - which is precisely the scenario most likely to need a second, third, ... try.
        val root = inputRoot
        if (root != null && root.isAttachedToWindow) {
            val insets = ViewCompat.getRootWindowInsets(root)
            if (insets != null) {
                val expectedTop = topInsetPaddingFor(insets)
                // D-274: mirrors applyWindowInsetsPadding()'s own bottomInset computation exactly, including
                // its D-260 space-touch-extension subtraction - see lastAppliedSpaceExtensionPx's own comment
                // above for why comparing against the raw, un-subtracted inset here was wrong. D-486: the
                // shared resolveBottomInset() keeps the two in step.
                val expectedBottom = (resolveBottomInset(insets).totalPx - lastAppliedSpaceExtensionPx).coerceAtLeast(0)
                val sides = sideInsets(insets)
                if (root.paddingTop != expectedTop || root.paddingBottom != expectedBottom ||
                    root.paddingLeft != sides.left || root.paddingRight != sides.right
                ) {
                    diag(
                        "AdaptKey",
                        "windowInsetsRecheck: stale padding corrected - top ${root.paddingTop}->$expectedTop, " +
                            "bottom ${root.paddingBottom}->$expectedBottom",
                        warn = true
                    )
                    applyWindowInsetsPadding(root, insets)
                }
            }
        }
        windowInsetsRecheckAttempt++
        if (windowInsetsRecheckAttempt < WINDOW_INSETS_RECHECK_MAX_ATTEMPTS) {
            handler.postDelayed(windowInsetsRecheckRunnable, WINDOW_INSETS_RECHECK_DELAY_MS)
        }
    }
    
    override fun onCreate() {
        super.onCreate()
        DiagnosticLog.debugBuild = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        settings = SettingsStore.load(this)
        config = settings.suggestionConfig
        controller = SuggestionController(config)
        clipboardHistory.configure(settings.clipboardRetention)
        // D-729: read here, so that the first field does not have to wait for the file.
        codeModeApps
        // D-626/D-627: a new keyboard session - the remaining gesture queue is derived from the
        // store's shown-flags (no separate queue persistence), and the grace counter resets.
        gestureTipQueue.onSessionStarted(FeatureTipStore.shownIds(this))
        offsetModel = OffsetStore.load(this)
        offsetModelPattern = OffsetStore.loadDetectedPattern(this)
        // Restore the alphabet the user last switched to (G-01), so it survives a service restart - loaded
        // before the installStores() call below, which validates it against what is actually installed.
        activeLanguage = ActiveLanguageStore.load(this)
        // D-615: and how it was reached (explicit G-01 swipe / D-502 fresh install vs. the automatic
        // D-130 promotion / removed-language fallback) - the persisted bit drives the layout derivation
        // across restarts, see activeLanguageExplicit's own comment.
        activeLanguageExplicit = ActiveLanguageStore.loadExplicit(this)
        // Start with instant empty in-memory stores so the keyboard is responsive immediately, then load
        // the real per-language lexicons off the main thread — importing ~0.5M rows into SQLite on the
        // main thread would ANR. Until the load finishes (first run only) there are simply no suggestions.
        // D-608: the A-03 profiles load before installStores() so that call's own classifier rebuild can
        // already see them (the asset parse is tiny - it was loaded inline in onCreate before this round).
        languageProfiles = LanguageProfileLoader.loadProfiles(this)
        installStores(DictionaryLoader.activeLanguages(this).associateWith { InMemoryDictionaryStore() })
        loadDictionariesAsync()
        emojiDataset = EmojiDatasetLoader.load(this)
        favoriteEntries = FavoriteEmojiStore.load(this)
        emojiTone = FavoriteEmojiStore.loadTone(this)
        // The qwen3-model-transfer plan (M5): the ONNX runtime is gone - any Alt-ONNX still sitting in
        // the slot directory is dead weight no code can load, so the first start sweeps it before the
        // provider build reads the (then honest) file state.
        reconcileLegacyModelFiles()
        parkLlmAfterCrashes()
        reconcileLlmModel()
        SettingsStore.prefs(this).registerOnSharedPreferenceChangeListener(prefsListener)
        OffsetStore.prefs(this).registerOnSharedPreferenceChangeListener(offsetModelPrefsListener)
        // D-280: a language pack installed/removed from LanguagePacksActivity while this long-lived service
        // is already resident reloads the dictionary stores immediately, mirroring offsetModelPrefsListener's
        // own "notice a change made from a completely different screen right away" reasoning.
        InstalledLanguagesStore.prefs(this).registerOnSharedPreferenceChangeListener(installedLanguagesPrefsListener)
        clipboardManager?.addPrimaryClipChangedListener(clipboardPrimaryClipListener)
    }
    
    /**
     * D-641 finding 5: a marker left behind by a dead process means that the model crashed it. After several such deaths in a row
     * the mini-LLM stays off for this process instead of crashing the keyboard in a loop.
     */
    private fun parkLlmAfterCrashes() {
        val streak = Tier3RuntimeState.consumeDanglingGenerationMarker(this)
        Tier3RuntimeState.recordTooSlow(this, false)
        llmGenerationSuspended = streak >= Tier3RuntimeState.GENERATION_CRASH_LIMIT
        if (streak > 0) {
            diag("AdaptKeySuggest") { "llm: crash streak=$streak suspended=$llmGenerationSuspended" }
        }
    }
    
    /** Runs native work, one task after the other. After [onDestroy] nothing starts any more. */
    private fun runLlm(task: () -> Unit) {
        try {
            llmExecutor.execute(task)
        } catch (_: RejectedExecutionException) {
            diag("AdaptKeySuggest") { "llm: service is gone" }
        }
    }
    
    /** Loads the model unless it is in memory. Blocks. The crash guard's marker covers it, since loading is native work too. */
    private fun loadLlm(): Boolean {
        val startedAt = SystemClock.elapsedRealtime()
        noteGenerationAttempt()
        val loaded = llmSession.warmUp()
        noteGenerationCompleted(success = loaded)
        val ms = SystemClock.elapsedRealtime() - startedAt
        if (!loaded && !llmSession.isPaused) {
            llmLoadFailed = true
        }
        if (!loaded || ms > 50) {
            // D-641 finding 3: the model screens read the file, this is the one place that knows whether it works.
            Tier3RuntimeState.recordBuild(this, if (loaded || llmSession.isPaused) null else "load failed, cpu=${llmSession.cpuVariant()}")
            diag("AdaptKeySuggest") { "llm: loaded=$loaded cpu=${llmSession.cpuVariant()} ms=$ms" }
        }
        return loaded
    }
    
    /** Asks the model and blocks, see [CasusAssistant] and [LlmSession.score]. */
    private fun scoreForms(text: String, forms: List<String>, limitMs: Int, isOptional: Boolean = false): FormScores {
        if (!loadLlm()) {
            return FormScores.Unavailable
        }
        val startedAt = SystemClock.elapsedRealtime()
        noteGenerationAttempt()
        val answer = llmSession.score(text, forms, limitMs, isOptional)
        llmStatistics.add(LlmStatistics.Count.MODEL_MS to SystemClock.elapsedRealtime() - startedAt)
        if (llmSession.isPaused) {
            Tier3RuntimeState.recordTooSlow(this, true)
        }
        noteGenerationCompleted(success = answer !is FormScores.Failed)
        diag("AdaptKeySuggest") {
            "casus: ${answer.javaClass.simpleName} forms=${forms.size} chars=${text.length} " +
                "ms=${SystemClock.elapsedRealtime() - startedAt} paused=${llmSession.isPaused}"
        }
        return answer
    }
    
    /**
     * Whether the mini-LLM may be used for the current field and word.
     *
     * @param task whether it can do the task in question in a language, see [LanguageRules]
     */
    private fun canAskLlm(task: (LanguageRules) -> Boolean): Boolean {
        return settings.llmEnabled && llmModelStamp != 0L && !llmLoadFailed && !llmGenerationSuspended && !llmSession.isPaused &&
            !isPasswordField && !isCodeMode && task(LanguageRulesRegistry.rulesFor(activeLanguage)) &&
            (getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode != true
    }
    
    private fun canAskForCase(): Boolean = canAskLlm { it.caseProbe() != null }
    
    /**
     * Counts a finished word that autocorrect wanted to change.
     *
     * @param prevented whether the mini-LLM left it as typed
     */
    private fun countCorrection(prevented: Boolean) {
        if (settings.llmEnabled && llmModelStamp != 0L) {
            llmStatistics.add(LlmStatistics.Count.CORRECTIONS to 1L, LlmStatistics.Count.PREVENTED_CORRECTIONS to if (prevented) 1L else 0L)
        }
    }
    
    /** Counts the words that are new in the bar, and those of them the mini-LLM changed. */
    private fun countChips(items: List<SuggestionController.DisplayItem>) {
        if (!settings.llmEnabled || llmModelStamp == 0L) {
            return
        }
        val words = items.filter { it.kind in COUNTED_KINDS }
        val added = words.filter { it.text !in countedChips }
        countedChips = words.mapTo(HashSet()) { it.text }
        if (added.isNotEmpty()) {
            llmStatistics.add(LlmStatistics.Count.CHIPS to added.size.toLong(), LlmStatistics.Count.LLM_CHIPS to added.count { it.fromLlm }.toLong())
        }
    }
    
    /**
     * D-695: asks the mini-LLM whether the typed word should stay, see [AutocorrectBrake]. Nothing waits for the answer: a word
     * boundary that comes first corrects as before. Restored umlauts are not asked about; there the typed word is no word.
     *
     * D-698: among several equally close corrections the model may also prefer another one than the most frequent.
     *
     * @param typed the word as typed so far
     * @param correction what autocorrect would write instead
     */
    private fun askBrake(typed: String, correction: Correction) {
        val folding = diacriticFoldingFor(activeLanguage)
        if (composing.toString() != typed || !canAskLlm { it.llmBrakeLead() != null } || folding.fold(typed.lowercase()) == folding.fold(correction.word.lowercase())) {
            return
        }
        val rules = LanguageRulesRegistry.rulesFor(activeLanguage)
        val lead = correction.nearMiss?.let(AutocorrectBrake::leadFor) ?: rules.llmBrakeLead() ?: return
        val question = BrakeQuestion(textBeforeToken() ?: return, typed, listOf(correction.word) + if (rules.llmChoosesCorrection()) correction.alternatives else emptyList(), correction.isOffer)
        if (question == brakeQuestion) {
            return
        }
        brakeQuestion = question
        keepLlmWarm()
        runLlm {
            if (brakeQuestion === question) {
                val spellings = AutocorrectBrake.spellings(typed, question.corrections)
                val scores = (scoreForms(question.text, spellings, LlamaNwpEngine.SCORE_LIMIT_MS) as? FormScores.Scored)?.values
                if (scores != null) {
                    val bySpelling = spellings.zip(scores).toMap()
                    val keeps = AutocorrectBrake.keeps(typed, correction.word, bySpelling, lead)
                    val result = if (keeps) typed else AutocorrectBrake.choose(question.corrections, bySpelling)
                    handler.post { onBrakeAnswer(question, result) }
                }
            }
        }
    }
    
    private fun onBrakeAnswer(question: BrakeQuestion, result: String) {
        diag("AdaptKeySuggest") { "brake: ${question.typed} -> ${question.corrections} keeps=${result == question.typed} result=$result" }
        val isDefault = result == if (question.isOffer) question.typed else question.corrections.first()
        if (isDefault || brakeQuestion !== question || composing.toString() != question.typed) {
            return
        }
        brakeAnswer = question to result
        val words = typedWords?.takeIf { it.input == question.typed && (question.isOffer || it.pending != null) } ?: return
        // The bar no longer announces the correction, or another one. A capital letter that is due stays announced.
        words.pending = capitalisation.capitalise(result, contextFor(words.input)).takeIf { it != words.input }
        controller.update(words.input, fitCasus(casusWhileTyping(words.input), words.candidates, words.input) + words.extras, words.pending)
        showSuggestions()
    }
    
    /** The correction the mini-LLM prefers for the word being typed (lower-cased) and the one it replaces, for the amber letters. */
    private fun chosenCorrection(): Map<String, String> {
        val (question, result) = brakeAnswer ?: return emptyMap()
        return if (result == question.typed || question.typed != composing.toString()) emptyMap() else mapOf(result.lowercase() to if (question.isOffer) question.typed else question.corrections.first())
    }
    
    /**
     * What the mini-LLM wants instead of this correction: the typed word or an equally close correction; null if it agrees or has not
     * answered. D-687: without a correction, the one it was offered and found clearly better.
     */
    private fun llmInsteadOf(typed: String, correction: String?): String? =
        brakeAnswer?.takeIf { (question, _) -> question.typed == typed && correction == if (question.isOffer) null else question.corrections.first() }?.second
    
    /** The engine of the active dictionary. The returned function reads the dictionary and belongs in the background. */
    private fun casusEngine(): () -> CasusEngine? {
        val store = dictionaryStore
        val probe = LanguageRulesRegistry.rulesFor(activeLanguage).caseProbe()
        return { casusEngines[store] ?: probe?.let { CasusEngine.create(it, store) }?.also { casusEngines[store] = it } }
    }
    
    /** Loads model and word forms when typing starts, and gives the model back after a pause. */
    private fun keepLlmWarm() {
        handler.removeCallbacks(llmIdleRunnable)
        handler.postDelayed(llmIdleRunnable, LlmSession.IDLE_MS + 1000L)
        if (!llmWarm || llmWarmLanguage != activeLanguage) {
            llmWarm = true
            llmWarmLanguage = activeLanguage
            val engine = casusEngine()
            runLlm {
                val casusEngine = engine()
                loadLlm()
                if (casusEngine != null) {
                    val startedAt = SystemClock.elapsedRealtime()
                    casusEngine.prepareUnknownNouns()
                    diag("AdaptKeySuggest") { "casus: endings ms=${SystemClock.elapsedRealtime() - startedAt}" }
                }
            }
        }
    }
    
    /** The text before the current word as the mini-LLM reads it, see [CasusContext.of]. */
    private fun textBeforeToken(): String? {
        // The token's own context is short; a longer text is read only once per place.
        val short = tokenContextBefore.length < MAX_CONTEXT_LOOKBACK || '\n' in tokenContextBefore
        val before = if (short || CasusContext.of(tokenContextBefore) == null) {
            tokenContextBefore
        } else {
            currentInputConnection?.getTextBeforeCursor(CasusContext.LOOKBACK + composingCursor, 0)?.dropLast(composingCursor) ?: ""
        }
        return CasusContext.of(before)
    }
    
    /**
     * Asks for the case of the word being typed, unless that has happened already.
     *
     * @param input the letters of the word so far
     *
     * @return the answer, or null as long as there is none
     */
    private fun casusWhileTyping(input: String): CasusEngine.Answer? {
        val asked = casus.currentText?.takeIf { CasusContext.isSamePlace(it, tokenContextBefore) }
        asked?.let { casus.answerFor(it) }?.let { return it }
        if (!canAskForCase()) {
            // The other tasks begin in the middle of a word. The model is loaded now, so that they need not wait for it.
            if (canAskLlm { it.llmBrakeLead() != null }) {
                keepLlmWarm()
            }
            return null
        }
        keepLlmWarm()
        val text = asked ?: textBeforeToken() ?: return null
        // The first letter means typing. A longer word was tapped into, and the finger may still be moving the caret.
        val restMs = if (input.length <= 1 || caretRests) 0L else CASUS_REST_MS
        casus.ask(text, casusEngine(), restMs, CASUS_LIMIT_WHILE_TYPING_MS, useLearned = !incognitoEffective)
        return null
    }
    
    /** The answer has arrived: puts the words in the bar into the right form, but never under the user's finger. */
    private fun onCasusAnswer() {
        if (suggestionBar?.isTouched == true) {
            handler.postDelayed(::onCasusAnswer, CASUS_RETRY_MS)
            return
        }
        val typed = typedWords
        if (composing.isEmpty()) {
            nextWords?.let { showNextWords(it) }
        } else if (typed != null && typed.input == composing.toString()) {
            // No new search: it would show its quick, incomplete result first and make the bar flicker.
            showTypedWords(typed, casusWhileTyping(typed.input), rebuild = true)
        }
        // Otherwise the search for the latest letter is under way and picks the answer up itself.
    }
    
    /**
     * Shows the suggestions for the word being typed in the form that fits.
     *
     * @param words the suggestions
     * @param answer what is known about the word, or null for no change
     * @param rebuild true if only the forms change, so that every word keeps its place; false after a search
     */
    private fun showTypedWords(words: TypedWords, answer: CasusEngine.Answer?, rebuild: Boolean) {
        val fitting = fitCasus(answer, words.candidates, words.input)
        val shown = fitting.map { it.word }
        if (rebuild && shown == words.shown) {
            return
        }
        words.shown = shown
        pendingAmbiguousCasingChips = if (answer == null) {
            words.ambiguousCasing
        } else {
            val remaining = shown.mapTo(HashSet()) { it.lowercase() } + words.input.lowercase()
            words.ambiguousCasing.filter { it.word.lowercase() in remaining }
        }
        if (rebuild) {
            controller.clear()
        }
        controller.update(words.input, fitting + words.extras, words.pending)
        showSuggestionsAndScheduleResort()
    }
    
    /**
     * Puts suggestions into the form that fits, and remembers which words changed for the amber letters.
     *
     * @param answer what is known about the word, or null for no change
     * @param suggestions the suggestions, the best one first
     * @param typed the letters of the word so far
     *
     * @return the suggestions to show
     */
    private fun fitCasus(answer: CasusEngine.Answer?, suggestions: List<Suggestion>, typed: String): List<Suggestion> {
        val (fitting, changes) = answer?.apply(suggestions, typed) ?: (suggestions to emptyMap())
        lastLlmCorrections = changes
        if (answer != null && fitting.take(config.maxSuggestions).any { answer.needsAdjectives(it.word) }) {
            casus.askAdjectives(casusEngine(), LlamaNwpEngine.SCORE_LIMIT_MS)
        }
        if (changes.isNotEmpty()) {
            maybeArmLlmTip()
            diag("AdaptKeySuggest") { "casus: changed=${changes.size} of ${suggestions.size}" }
        }
        return fitting
    }
    
    /**
     * The qwen3-model-transfer plan (M5): the ONNX runtime is gone, so any Alt-ONNX still sitting in
     * the slot directory is dead weight no code can load any more - the first start after this build
     * sweeps it, honouring the plan's user requirement that the ~273 MB / ~1.1 GB legacy files never
     * linger even for installs that never re-import. The check runs per MAGIC, not just the file
     * name: [Tier3ModelFiles.MODEL_FILE] and any file carrying the GGUF signature stay (they are
     * model bytes), everything else in the slot directory (the legacy ONNX graph, a stale `.part`
     * leftover of its own) is deleted. The "installed" state rides the existing removal reconcile
     * from here: with no GGUF present the provider build finds nothing and the model screen reads
     * the honest "not set up" - no half-alive legacy state anywhere.
     */
    private fun reconcileLegacyModelFiles() {
        val files = Tier3ModelStorage.modelDir(this).listFiles() ?: return
        var freedBytes = 0L
        var removed = 0
        for (file in files) {
            if (!file.isFile || file.name == Tier3ModelFiles.MODEL_FILE) {
                continue
            }
            val header = file.inputStream().use { input ->
                val buffer = ByteArray(Tier3ModelFiles.GGUF_MAGIC.length)
                var read = 0
                while (read < buffer.size) {
                    val n = input.read(buffer, read, buffer.size - read)
                    if (n < 0) {
                        break
                    }
                    read += n
                }
                buffer.copyOf(read)
            }
            if (Tier3ModelFiles.isGguf(header)) {
                continue  // model bytes with a stray name: conservative keep, never delete weights
            }
            val length = file.length()
            if (file.delete()) {
                freedBytes += length
                removed++
            }
        }
        if (removed > 0) {
            // D-641 finding 3's store must not outlive its model: a stale built/failed record belongs
            // to the removed legacy era, and the screens read the honest file state from here.
            Tier3RuntimeState.clear(this)
            diag("AdaptKeySuggest") {
                "tier3 startup reconcile: legacy files removed=$removed freedBytes=$freedBytes"
            }
        }
    }
    
    /**
     * D-641 finding 5: arms the persisted in-flight marker before a model Run() call and logs the
     * process's FIRST generation as a canary - a native crash leaves no Java trace in the app's own
     * log channel, so the marker (surviving the death) and this line are what the next log reads.
     */
    private fun noteGenerationAttempt() {
        if (!firstGenerationLogged) {
            diag("AdaptKeySuggest") { "tier3: first generation starting (native run)" }
        }
        Tier3RuntimeState.recordGenerationAttempt(this)
    }
    
    /**
     * D-641 finding 5: disarms the in-flight marker after a generation the process survived - a
     * handled Java failure counts (the marker must not dangle), while only a real answer resets the
     * persisted crash streak. The first one also completes the generation canary.
     */
    private fun noteGenerationCompleted(success: Boolean) {
        Tier3RuntimeState.recordGenerationCompleted(this, success)
        if (!firstGenerationLogged) {
            firstGenerationLogged = true
            diag("AdaptKeySuggest") { "tier3: first generation survived" }
        }
    }
    
    /**
     * D-722: looks up how the other installed languages spell a word; the one that knows it best decides.
     *
     * @param language the language whose own store is left out
     * @param stores the installed languages' stores
     *
     * @return the lookup, which answers null for a word no other language knows as an established one
     */
    private fun foreignCasingFor(language: Language, stores: Map<Language, DictionaryStore>): (String) -> String? {
        val others = stores.filterKeys { it != language }.values
        return { word ->
            others.filter { it.bundledCasingOf(word) != null && it.frequencyOf(word) >= CorrectionConfidence.VETO_FOREIGN_FREQUENCY }
                .maxByOrNull { it.frequencyOf(word) }?.bundledCasingOf(word)
        }
    }
    
    /**
     * Points the dictionary pipeline at [newStores]: builds a provider and a capitalisation engine per
     * language and bootstraps the active-language views onto English - the one language
     * [DictionaryLoader.BUNDLED_LANGUAGES] guarantees is always present; [selectActiveDictionary] corrects
     * the language per token immediately afterwards, so this is only ever the value in between. Called on
     * the main thread with the instant empty stores first, then again once the real lexicons have loaded
     * (D-280: and again whenever a language pack is installed/removed while this service stays resident).
     * 
     * D-280: if [activeLanguage] itself is no longer among [newStores] - its own language pack having been
     * removed since it was last persisted - it is reset to English here too, the single choke point this
     * can happen from (a fresh load and a later reload alike).
     * 
     * D-502: the persisted active language is re-read on every call and adopted when it differs - the store
     * is the single source of truth, and this is what makes a pack freshly installed from
     * `LanguagePacksActivity` while this service stays resident become active immediately (no keyboard
     * restart). Every writer on the service side ([toggleLanguage], the sustained-language promotion, the
     * removed-language fallback below) keeps the store in sync with [activeLanguage], so outside the fresh-
     * install case this re-read is a no-op. The switched language gets its view/label refresh here, the same
     * pair of calls every other language-switch path already runs.
     */
    private fun installStores(newStores: Map<Language, DictionaryStore>) {
        stores = newStores
        // D-703: a language pack may have changed.
        emojiSearcher.release()
        emojiChipWords.clear()
        casusEngines.clear()
        // The next word prepares the new engine; a loaded model stays loaded.
        llmWarm = false
        contactNameStores = newStores.mapValues { (_, store) -> ContactNameDictionaryStore(store, contactNameLexicon) }
        diacriticFoldings = newStores.mapValues { (language, _) -> SettingsStore.loadDiacriticFolding(this, language) }
        autocorrectAggressiveness = settings.autocorrectAggressiveness
        providers = contactNameStores.mapValues { (language, store) ->
            DictionarySuggestionProvider(
                store, config.maxSuggestions * 2, autocorrectAggressiveness,
                LanguageRulesRegistry.rulesFor(language), diacriticFoldingFor(language),
                keyboardProximity = KeyboardProximityRegistry.forLayoutKind(LayoutRegistry.kindFor(language)),
                foreignCasing = foreignCasingFor(language, newStores)
            )
        }
        engines = contactNameStores.mapValues { (language, store) -> CapitalisationEngine(store, CasingRulesRegistry.rulesFor(language)) }
        if (!contactNameLexicon.index.isEmpty()) {
            prewarmContactNameStores()
        }
        rebuildLanguageClassifiers()
        var activeLanguageChanged = false
        val persisted = ActiveLanguageStore.load(this)
        if (persisted != activeLanguage) {
            activeLanguage = persisted
            // D-615: adopt the persisted bit together with the language - the D-502 fresh-install
            // adoption (the one external writer, LanguagePacksActivity's import flow) persists
            // explicit = true, so the resident service counts that switch as explicit from the same
            // moment it adopts the language itself. A language-unchanged re-read keeps the in-memory
            // bit as-is: no external writer touches the bit without also changing the language.
            activeLanguageExplicit = ActiveLanguageStore.loadExplicit(this)
            activeLanguageChanged = true
        }
        if (activeLanguage !in newStores) {
            activeLanguage = Language.ENGLISH
            // D-615: the removed-language fallback is an automatic switch - it keeps the D-400 pin
            // (layout stays with the system language), in-memory and persisted alike.
            activeLanguageExplicit = false
            ActiveLanguageStore.save(this, activeLanguage, explicit = false)
            activeLanguageChanged = true
        }
        if (activeLanguageChanged) {
            applyActiveLanguageToView()
            updateSpaceLabel()
        }
        val english = newStores.getValue(Language.ENGLISH)
        dictionaryStore = english
        provider = providers.getValue(Language.ENGLISH)
        capitalisation = engines.getValue(Language.ENGLISH)
        // The name-aware store, so a contact name counts as recognised and is never split.
        tokenRepair = TokenRepair(
            contactNameStores.getValue(Language.ENGLISH), LanguageRulesRegistry.rulesFor(Language.ENGLISH), diacriticFoldingFor(Language.ENGLISH),
            activeLayoutKind()
        )
        tokenRepairKey = null
        newStores.forEach { (language, store) -> seedBundledBlacklist(language, store) }
    }
    
    /**
     * D-608 (user finding 2026-11-30): rebuilds both A-03 classifiers from the profiles of the languages
     * that are actually INSTALLED ([providers]'s own key set - the just-installed stores), not from every
     * profile the bundled language_profiles.tsv asset happens to carry. Previously both instances were
     * built once in onCreate from the full asset (25 languages) and never revisited, so a language the
     * user never installed could still WIN the classification and - the harmful direction - suppress
     * autocorrect outright: the reported device case typed "Raum rin" (a Google Notes list item, German
     * active, the field exposing only the current line) and ROMANIAN - never installed, never typed by
     * this user - won the out-of-place comparison at 0.02 confidence, so resolveDict() returned
     * suppressAutocorrect=true and the token committed verbatim even though the German correction
     * ("ein") stood ready. The same logic applies to every other direction of the guard: the D-106
     * veto already consults only installed languages' dictionaries ("English is always consulted, and
     * so is every other language reachable via the G-01 cycle" - read: providers' own keys), so the
     * classifier that FEEDS resolveDict() judging uninstalled languages was the inconsistent half. A
     * user's installed packs are exactly the languages they understand or at least intend to type;
     * anything else cannot plausibly be what they meant, and must never block a correction.
     *
     * Deliberately called from [installStores] rather than onCreate: that is the one point every
     * installed-language change flows through (the initial bootstrap AND the D-280
     * installedLanguagesPrefsListener's reload for a pack installed/removed while the service is
     * resident), so a pack added or removed mid-session re-scopes the classifier the same moment its
     * dictionary appears/disappears - previously only the stores were refreshed there.
     *
     * The Cyrillic sibling instance keeps its own CYRILLIC_LANGUAGES scope (D-450-followup) on top of
     * the installed filter; resolveDict()'s own `providers.containsKey` guard there already made the
     * routing installed-aware, so this only aligns the classifier's internal ranking with the same
     * boundary (behaviour for the reported class is unchanged - a non-installed sibling could never be
     * routed to anyway).
     */
    private fun rebuildLanguageClassifiers() {
        languageClassifier = LanguageClassifier(languageProfiles.filterKeys { it in providers.keys })
        cyrillicClassifier = LanguageClassifier(
            languageProfiles.filterKeys { it in LayoutRegistry.CYRILLIC_LANGUAGES && it in providers.keys }
        )
    }
    
    /**
     * D-391/D-397: the physical row geometry actually being typed on right now
     * ([AdaptKeyboardView.layoutKind], D-400 - pinned to the system language, independent of whichever
     * dictionary language is active for suggestion purposes) - deliberately *not* re-derived from
     * [choice].language at [selectActiveDictionary]'s own call site, since [TokenRepair]'s space-row
     * connector letters must always match the keys physically rendered, not whichever language a single
     * token happens to route to. Falls back to [LayoutKind.LATIN_QWERTZ] (mirroring [TokenRepair]'s own
     * default) before the view exists yet, e.g. during [installStores]'s initial bootstrap.
     */
    private fun activeLayoutKind(): LayoutKind {
        return keyboardView?.layoutKind ?: LayoutKind.LATIN_QWERTZ
    }
    
    /**
     * D-280/D-281/D-400: applies the actual layout kind ([LayoutRegistry.kindFor], pinned to the system
     * language rather than [activeLanguage] in the ordinary case - see that function's own KDoc for the
     * full reasoning) and [activeLanguage]'s own default L-05/C-08 letter-hint set to the keyboard view -
     * the single place [AdaptKeyboardView.layoutKind]/[AdaptKeyboardView.letterHints] are derived, instead
     * of repeating the comparison at every call site ([onStartInputView], [toggleLanguage],
     * [onConfigurationChanged], and [installStores]'s own removed-language fallback above). `applySettings()`
     * separately reapplies the same [SettingsStore.loadLetterHints] result whenever any setting changes -
     * both paths agree, since either resolves for the same [activeLanguage].
     *
     * D-615: the D-400 pin now yields for an explicit language switch - when [activeLanguageExplicit]
     * says the language was reached by the G-01 swipe or D-502's fresh-install adoption AND the
     * [AdaptSettings.layoutFollowsExplicitLanguageSwitch] setting is on, the derivation passes
     * `explicit = true` and the active language's own layout wins (DE->EN: QWERTY, DE->FR: AZERTY).
     * Automatic switches keep the full pin, and the setting off reproduces today's behaviour exactly.
     * The letter hints below always follow the active language regardless - that half was never pinned.
     */
    private fun applyActiveLanguageToView() {
        keyboardView?.batchUpdate {
            layoutKind = LayoutRegistry.kindFor(
                Locale.getDefault(),
                activeLanguage,
                explicit = activeLanguageExplicit && settings.layoutFollowsExplicitLanguageSwitch
            )
            // D-515-followup: the apostrophe key's ENGLISH_ONLY mode follows the typing language too - the
            // layout pin above can keep QWERTZ while English is being typed, and the key must still show.
            apostropheTypingEnglish = activeLanguage == Language.ENGLISH
            letterHints = SettingsStore.loadLetterHints(this@AdaptKeyService, activeLanguage)
        }
        // D-434: also refresh settings' own abbreviations (§6 sentence-boundary detection) here -
        // toggleLanguage() never calls applySettings()/reloads settings wholesale on a plain G-01 swipe
        // (only the view needs an immediate visual update), so without this the previous language's
        // abbreviation list would keep being used until some unrelated setting change next reloaded settings.
        settings = settings.copy(abbreviations = SettingsStore.loadAbbreviations(this, activeLanguage))
        showProofreadButton()
    }
    
    /**
     * D-400: the layout is pinned to the system language ([applyActiveLanguageToView] /
     * [LayoutRegistry.kindFor]), not to [activeLanguage] - so a system language change while the keyboard
     * happens to already be open (rare; a settings-app round-trip, not something that occurs mid-typing)
     * must re-derive it too, exactly the same way a fresh [onStartInputView] would.
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyActiveLanguageToView()
    }
    
    /**
     * D-176: seeds the small, reviewed set of app-bundled per-language blacklist entries - see
     * [BlacklistCategory.BUNDLED]'s own KDoc and [knownInOtherLanguage]'s for the full reasoning behind
     * each word; the word list itself lives in each language's own [de.froehlichmedia.adaptkey.language.
     * LanguageRules] implementation (D-410) - [de.froehlichmedia.adaptkey.language.GermanRules] and
     * (D-number, this round) [de.froehlichmedia.adaptkey.language.EnglishRules] today, empty for every
     * language without a real curated list yet ([de.froehlichmedia.adaptkey.language.NoOpLanguageRules]'s
     * `bundledConfusablesBlacklist()` returns `emptySet()`, so calling this for such a language is a cheap
     * no-op, not a special case this function needs to know about). D-number: generalised from a
     * German-only call - previously the one production caller resolved `Language.GERMAN`'s own rules
     * unconditionally regardless of [language], silently never seeding any other language's list even
     * once one existed. Called from every [installStores] - both the initial synchronous in-memory stores
     * and the real SQLite stores once [loadDictionariesAsync] finishes - so a fresh install, an
     * already-populated existing install, and even the transient in-memory placeholder all end up with
     * these entries, with no `DATABASE_VERSION` bump (and the destructive full reimport that would
     * entail) needed. `blacklist()` is a plain upsert (`INSERT OR REPLACE`), so calling this on every
     * install is cheap and idempotent - never wipes or duplicates anything.
     */
    private fun seedBundledBlacklist(language: Language, store: DictionaryStore) {
        for (word in LanguageRulesRegistry.rulesFor(language).bundledConfusablesBlacklist()) {
            // D-488: the seed records its own provenance - though an already-existing row keeps its
            // original one regardless (blacklist()'s contract), so a reseed can never reset an entry's
            // age or origin.
            store.blacklist(word, BlacklistCategory.BUNDLED, BlacklistOrigin.BUNDLED_SEED, System.currentTimeMillis())
        }
        // D-687: an entry the user has made has another category and stays.
        for (word in LanguageRulesRegistry.rulesFor(language).retiredConfusablesBlacklist()) {
            if (store.blacklistCategory(word) == BlacklistCategory.BUNDLED) {
                store.unblacklist(word)
            }
        }
    }
    
    /**
     * Loads the real per-language SQLite lexicons (importing the bundled assets on first run) on a
     * background thread and swaps them in on the main thread, so the heavy first-run import never
     * blocks the UI thread.
     *
     * Loads run one at a time: every write to the installed-languages prefs triggers one (an install
     * writes several keys, an "already up to date" check writes one), and two overlapping loads opening
     * or importing the same new database crash with "table already exists" / SQLITE_BUSY.
     */
    private fun loadDictionariesAsync() {
        Thread {
            // Warm the per-language hint/abbreviation/diacritic caches off the main thread.
            SettingsStore.prewarmLanguageResources(this, DictionaryLoader.activeLanguages(this))
            synchronized(dictionaryLoadLock) {
                val loaded = DictionaryLoader.loadStores(this)
                maybeRunDailyExpirySweeps(loaded)
                handler.post { installStores(loaded) }
                // D-688: the first question about word forms reads the inflection patterns; done here, no key waits for it.
                loaded.values.forEach { it.isUsualForm("a") }
            }
        }.start()
    }
    
    private val dictionaryLoadLock = Any()
    
    /**
     * D-389: once a day (throttled against the last real run, not this service's own lifecycle - a
     * short-lived service restarting repeatedly must not re-run this every time it starts), un-learns
     * every learned word - across every installed language, not only the currently active one - that has
     * gone untouched longer than [AdaptSettings.learnedWordExpiryWindow] (see [LearnedWordExpirySweep] for
     * the actual sweep logic). D-607: the same pass also reclaims [PendingLearnStore]'s own expired
     * pending counts (7 untouched days, hard-wired there) - pure storage reclaim, the store's own lazy
     * check at increment time is the correctness anchor - so both expiry mechanisms share one throttle
     * and one key ([SettingsStore.KEY_LEARNED_WORD_EXPIRY_LAST_SWEEP], no migration; a per-mechanism
     * stamp would buy nothing for two once-a-day passes that are allowed to run together). Called from
     * the same background thread [loadDictionariesAsync] already
     * loads the real per-language stores on, before they are ever installed onto the main thread - a rare
     * first run (or one after a long gap) could otherwise un-learn a meaningful number of words in one
     * pass, and per-word `forget()` SQLite deletes belong off the main thread the same way every other
     * per-language load already is.
     * 
     * @param loadedStores the just-loaded real per-language stores, not yet installed onto [stores]
     */
    private fun maybeRunDailyExpirySweeps(loadedStores: Map<Language, DictionaryStore>) {
        val prefs = SettingsStore.prefs(this)
        val now = System.currentTimeMillis()
        val lastSweep = prefs.getLong(SettingsStore.KEY_LEARNED_WORD_EXPIRY_LAST_SWEEP, 0L)
        if (now - lastSweep < DAY_MILLIS) {
            return
        }
        loadedStores.values.forEach { store -> LearnedWordExpirySweep.sweep(store, now, settings.learnedWordExpiryWindow) }
        PendingLearnStore.sweepExpired(this, now)
        prefs.edit().putLong(SettingsStore.KEY_LEARNED_WORD_EXPIRY_LAST_SWEEP, now).apply()
    }
    
    override fun onCreateInputView(): View {
        val view = AdaptKeyboardView(this)
        // The pattern rides along, because the view derives the model's seeds from it.
        view.typingPattern = offsetModelPattern
        view.offsetModel = offsetModel
        keyboardView = view
        wireLetterKeyListeners()
        
        val panel = EmojiPanelView(this)
        panel.dataset = emojiDataset
        panel.favorites = FavoriteEmojis.visible(favoriteEntries)
        panel.tone = emojiTone
        panel.onEmojiSelectedListener = EmojiPanelView.OnEmojiSelectedListener { emoji -> commitEmoji(emoji) }
        panel.onSearchListener = EmojiPanelView.OnSearchListener { enterEmojiSearch() }
        panel.onFavoriteDeleteListener = EmojiPanelView.OnFavoriteDeleteListener { emoji -> requestFavoriteDelete(emoji) }
        panel.onToneSelectedListener = EmojiPanelView.OnToneSelectedListener { tone -> setEmojiTone(tone) }
        // D-666: every genuine panel tab switch discards an armed favorites-delete confirmation
        // (the search tab included - it leaves the panel entirely).
        panel.onTabSwitchListener = EmojiPanelView.OnTabSwitchListener { discardFavoriteDelete() }
        panel.visibility = View.GONE
        emojiPanel = panel
        
        val clipboard = ClipboardPanelView(this)
        clipboard.listener = clipboardPanelListener
        clipboard.visibility = View.GONE
        clipboardPanel = clipboard
        
        val container = KeyboardContainer(this, view, listOf(panel, clipboard))
        // D-53: let the keyboard's long-press popup draw outside the keyboard bounds - a number-row popup
        // reaches up over the suggestion bar rather than being clipped or flipped below the key.
        container.clipChildren = false
        container.clipToPadding = false
        keyboardContainer = container
        
        // While the proofreading panel is stacked above the keyboard, the whole input view is forced to the screen
        // height (root minimumHeight) and the panel takes all the space above the keys (weight 1); when hidden, the
        // root collapses to the keyboard.
        val root = InputRootLayout(this, view)
        // D-53: the keyboard container's popup overflow must also escape the root, so it can overlap the
        // suggestion bar row (the keyboard is drawn after the bar, so its popup lands on top of it).
        root.clipChildren = false
        root.clipToPadding = false
        // §42: root's own background, not just AdaptKeyboardView's - the bottom system-gesture-inset
        // padding below (see the OnApplyWindowInsetsListener below) falls outside every child's bounds, so
        // without this it let whatever sits behind the IME window show through underneath the keyboard.
        root.setBackgroundColor(ContextCompat.getColor(this, R.color.keyboard_background))
        inputRoot = root
        val proofread = ProofreadPanelView(this)
        proofread.listener = proofreadPanelListener
        proofread.visibility = View.GONE
        proofreadPanel = proofread
        
        // Suggestion bar (S-01…S-06) embedded as a row directly above the keyboard, rather than the
        // legacy onCreateCandidatesView / setCandidatesViewShown mechanism, which is unreliable on modern
        // Android (edge-to-edge, gesture nav) and left the bar missing entirely on device. D-50: the bar
        // stays permanently visible (even when empty) so the row never appears/disappears and the keyboard
        // below it never jumps.
        val bar = SuggestionBarView(this)
        bar.onItemClick = SuggestionBarView.OnItemClickListener { item -> onSuggestionClicked(item) }
        bar.onBlacklist = SuggestionBarView.OnBlacklistListener { word -> onBlacklistWord(word) }
        // D-247: the D-246 "Gelernt: X" chip's own two-zone drag (Kind.LEARNED only, see SuggestionBarView).
        bar.onForgetLearned = SuggestionBarView.OnForgetLearnedListener { word -> onForgetLearnedWord(word) }
        bar.onForbidLearned = SuggestionBarView.OnForbidLearnedListener { word -> onForbidLearnedWord(word) }
        // D-488: the blacklist confirmation chip's reject drag (drag down into the keyboard area).
        bar.onBlacklistConfirmRejected =
            SuggestionBarView.OnBlacklistConfirmRejectedListener { word -> rejectBlacklistConfirmation(word) }
        // D-606: the "Groß gelernt: X" chip's reject drag (same gesture, own listener - the two rejects
        // settle different machines with opposite polarity).
        bar.onCapsLearnConfirmRejected =
            SuggestionBarView.OnCapsLearnConfirmRejectedListener { word -> rejectCapsLearnConfirmation(word) }
        // D-144: a downward swipe on the bar itself dismisses/closes too, not only on the keyboard body.
        bar.onSwipeDown = SuggestionBarView.OnSwipeDownListener { dismissKeyboardOrCloseExtraRow() }
        bar.visibility = View.VISIBLE
        suggestionBar = bar
        
        // D-267: the clear-clipboard button used to live in the extra row (§69); moved here, right next to
        // the clipboard chips it actually clears, so it is both easier to reach (no swipe-up needed) and
        // self-explanatory (its purpose is obvious sitting directly beside them). GONE by default; shown
        // only alongside the clipboard chips themselves (setSuggestionBarItems()).
        val clearClipboard = clearClipboardButton()
        clearClipboard.setOnClickListener { clearClipboardFromSuggestionBar() }
        clearClipboardButtonView = clearClipboard
        
        // D-317: the one, always-visible way back to ordinary typing while emoji-search capture mode is
        // active (see enterEmojiSearch()) - a gesture-only escape (e.g. G-03's swipe-down-to-dismiss) would
        // leave no obvious path back to *typing* rather than closing the keyboard outright. GONE by default.
        val cancelEmojiSearch = cancelEmojiSearchButton()
        cancelEmojiSearch.setOnClickListener { exitEmojiSearch() }
        cancelEmojiSearchButtonView = cancelEmojiSearch
        
        // D-36-followup: the way back into the clipboard chips mid-text - shares clearClipboard's own square
        // (mutually exclusive visibility, see setSuggestionBarItems()), so adding it costs no extra row width.
        val clipboardPeek = clipboardPeekButton()
        clipboardPeek.setOnClickListener { openClipboardPeek() }
        clipboardPeekButtonView = clipboardPeek
        
        val suggestionRow = LinearLayout(this)
        suggestionRow.orientation = LinearLayout.HORIZONTAL
        this.suggestionRow = suggestionRow
        // D-713: the switches of the focused field's own mode.
        val credentialMode = FieldModeButton(this, "🔑", getString(R.string.d713_login_data))
        credentialMode.setOnClickListener { toggleCredentialMode() }
        credentialModeButton = credentialMode
        val urlKeyboard = FieldModeButton(this, "🌐", getString(R.string.d713_url_keyboard))
        urlKeyboard.setOnClickListener { toggleUrlMode() }
        urlModeButton = urlKeyboard
        // D-729: the quick way out of the code mode.
        val code = FieldModeButton(this, CodeModeSign.text(this, isForApp = false), getString(R.string.d729_code_mode))
        code.setOnClickListener { toggleCodeMode() }
        codeModeButton = code
        for (button in listOf(credentialMode, urlKeyboard, code)) {
            suggestionRow.addView(button, LinearLayout.LayoutParams(SUGGESTION_BAR_HEIGHT_DP.dpToPx(), LinearLayout.LayoutParams.MATCH_PARENT))
        }
        suggestionRow.addView(bar, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
        suggestionRow.addView(clearClipboard, LinearLayout.LayoutParams(SUGGESTION_BAR_HEIGHT_DP.dpToPx(), LinearLayout.LayoutParams.MATCH_PARENT))
        suggestionRow.addView(clipboardPeek, LinearLayout.LayoutParams(SUGGESTION_BAR_HEIGHT_DP.dpToPx(), LinearLayout.LayoutParams.MATCH_PARENT))
        suggestionRow.addView(cancelEmojiSearch, LinearLayout.LayoutParams(SUGGESTION_BAR_HEIGHT_DP.dpToPx(), LinearLayout.LayoutParams.MATCH_PARENT))
        
        // D-135: the inline-suggestions row occupies the same slot as the ordinary suggestion bar, shown
        // instead of it whenever a real autofill suggestion is available (see onInlineSuggestionsResponse).
        val inlineBar = InlineSuggestionsBarView(this)
        inlineBar.visibility = View.GONE
        inlineSuggestionsBar = inlineBar
        
        // §48 / §51: the swipe-up extra row - sits above the suggestion bar (the topmost row while
        // open), reserved at zero height and hidden until an upward swipe opens it.
        val row = ExtraRowView(this)
        row.onEmojiClick = ExtraRowView.OnEmojiClickListener { toggleEmojiPanelFromExtraRow() }
        row.onMenuClick = ExtraRowView.OnMenuClickListener { openExtraRowMenu() }
        // D-532: the glide-typing shortcut - flips the persisted setting directly.
        row.onGlideToggleClick = ExtraRowView.OnGlideToggleClickListener { toggleGlideTypingFromExtraRow() }
        // D-694: the mini-LLM's switch.
        row.onLlmToggleClick = ExtraRowView.OnLlmToggleClickListener { toggleLlmFromExtraRow() }
        row.onProofreadClick = ExtraRowView.OnProofreadClickListener { startProofreading() }
        row.onClipboardClick = ExtraRowView.OnClipboardClickListener { toggleClipboardPanel() }
        row.onModeClick = ExtraRowView.OnModeClickListener { openModeMenu() }
        // D-144: a downward swipe on the row itself closes it too, not only on the keyboard body below.
        row.onSwipeDown = ExtraRowView.OnSwipeDownListener { dismissKeyboardOrCloseExtraRow() }
        extraRow = row
        
        val barHeight = (SUGGESTION_BAR_HEIGHT_DP * resources.displayMetrics.density).toInt()
        root.addView(proofread, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0))
        // D-716: whichever bar is shown shares its row with the keys above the number block.
        val blockKeys = BlockBarView(this) { key -> onBlockBarKey(key) }
        blockBar = blockKeys
        val barSlot = FrameLayout(this)
        barSlot.clipChildren = false
        barSlot.clipToPadding = false
        for (barView in listOf(suggestionRow, inlineBar, blockKeys)) {
            barSlot.addView(barView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, barHeight, Gravity.LEFT))
        }
        root.addView(barSlot, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        root.lettersOnly = listOf(row, suggestionRow, inlineBar)
        root.extraRow = row
        root.blockBar = blockKeys
        root.addView(container, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        stretchInputView(proofreading != null)
        
        // Android 15 (targetSdk 35) draws edge-to-edge, so the input view would otherwise extend under the
        // gesture navigation pill / IME-switch button, which then overlap the bottom row (space / full stop)
        // and steal taps. Pad the whole input view up by the bottom system-bar + gesture inset. D-81: while
        // proofreading is shown, root is stretched to the full screen height (stretchInputView()), so its
        // top can now also reach the status bar / a front-camera cutout - pad that too. During ordinary
        // typing root only wraps the (bottom-anchored) keyboard, so the window never overlaps the top
        // inset region and this reports (and adds) zero padding there, exactly like the bottom inset
        // already behaves.
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            applyWindowInsetsPadding(v, insets)
            insets
        }
        // D-136: the gesture-area controls' light/dark appearance is set from the skin (applySkinIfChanged,
        // run by applySettings below); the framework recreates this view on a day/night flip.
        appliedSkinKey = null
        applySettings()
        // D-03: show the input language on the space bar from the first frame.
        updateSpaceLabel()
        // D-673: a view created anew, e.g. after turning the phone, shows the proofreading that is going on.
        if (proofreading != null) {
            proofreading?.editing = null
            layOutForProofreading()
            showProofreading()
        }
        // A transparent full-height wrapper (see applyStableWindowLayout); it clips like the old
        // wrap-content window did, so nothing draws above the keyboard's own top edge.
        val wrapper = FrameLayout(this)
        wrapper.addView(root, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM
        ))
        val menu = ExtraRowMenuView(this)
        wrapper.addView(menu, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        extraRowMenu = menu
        inputWrapper = wrapper
        return wrapper
    }
    
    /** D-716: a key above the number block goes the way of every other key, but it has no touch zone to learn. */
    private fun onBlockBarKey(key: Key) {
        val view = keyboardView ?: return
        view.playKeyFeedback()
        view.onKeyListener?.onKey(key, 0f, 0f, AmbiguityResult(TapAmbiguity.NONE), null)
    }
    
    /** D-716: the keys above the number block are shown while the keys are, and while there is a bar beside them. */
    private fun showBlockBar() {
        inputRoot?.blockBarAllowed = proofreading == null && !surface.isPanel
    }
    
    /** Stretches the input view to the screen height for a panel above the keyboard, or lets it wrap the keyboard. */
    private fun stretchInputView(isStretched: Boolean) {
        inputRoot?.let { root ->
            root.minimumHeight = if (isStretched) resources.displayMetrics.heightPixels else 0
            // The top padding depends on whether a panel is shown (topInsetPaddingFor).
            if (stableWindowActive && root.isAttachedToWindow) {
                ViewCompat.getRootWindowInsets(root)?.let { insets -> applyWindowInsetsPadding(root, insets) }
            }
            root.requestLayout()
        }
    }
    
    /** Whether the IME window is kept at full height ([applyStableWindowLayout]): true once the input view exists. */
    private var stableWindowActive = false
    private var inputWrapper: FrameLayout? = null
    private val insetsLocation = IntArray(2)
    private var lastReportedContentTop = -1
    
    override fun setInputView(view: View?) {
        super.setInputView(view)
        applyStableWindowLayout()
    }
    
    /**
     * D-716: never. On a low screen Android would otherwise put a text field of its own above the keyboard and hide the app, on
     * tablets as well. The keyboard keeps low enough by itself instead, see [KeyboardArrangement.rowHeight].
     */
    override fun onEvaluateFullscreenMode(): Boolean = false
    
    override fun updateFullscreenMode() {
        super.updateFullscreenMode()
        applyStableWindowLayout()
    }
    
    /**
     * Keeps the IME window at a constant full height with the keyboard bottom-aligned in a transparent
     * wrapper, so page/tab/extra-row height changes only re-lay out our own views instead of resizing the
     * window on every change (and every animation frame). [onComputeInsets] reports the visible keyboard
     * top to the host and limits touches to it.
     */
    private fun applyStableWindowLayout() {
        val win = window?.window ?: return
        val wrapper = inputWrapper ?: return
        val stable = STABLE_WINDOW_HEIGHT
        val height = if (stable) ViewGroup.LayoutParams.MATCH_PARENT else ViewGroup.LayoutParams.WRAP_CONTENT
        if (stable && win.attributes.height != ViewGroup.LayoutParams.MATCH_PARENT) {
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        win.findViewById<View>(android.R.id.inputArea)?.let { area ->
            area.layoutParams?.let { lp ->
                if (lp.height != height) {
                    lp.height = height
                    area.layoutParams = lp
                }
            }
        }
        wrapper.layoutParams?.let { lp ->
            if (lp.height != height) {
                lp.height = height
                wrapper.layoutParams = lp
            }
        }
        if (stableWindowActive != stable) {
            stableWindowActive = stable
            inputRoot?.let { root ->
                if (root.isAttachedToWindow) {
                    ViewCompat.getRootWindowInsets(root)?.let { insets -> applyWindowInsetsPadding(root, insets) }
                }
            }
        }
    }
    
    override fun onComputeInsets(outInsets: InputMethodService.Insets) {
        super.onComputeInsets(outInsets)
        if (!stableWindowActive) {
            return
        }
        val decor = window?.window?.decorView ?: return
        val root = inputRoot
        if (root == null || !root.isShown || root.height == 0) {
            // Nothing laid out yet: super would report the full-height window's top (0) and swallow every
            // touch on the app, so report no keyboard area at all.
            outInsets.contentTopInsets = decor.height
            outInsets.visibleTopInsets = decor.height
            outInsets.touchableInsets = InputMethodService.Insets.TOUCHABLE_INSETS_REGION
            outInsets.touchableRegion.setEmpty()
            return
        }
        root.getLocationInWindow(insetsLocation)
        val actualTop = insetsLocation[1]
        // While the extra row animates, report where the keyboard top ends up, so the host app re-lays
        // out once per open/close instead of on every frame.
        val finalTop = (actualTop - (extraRow?.pendingHeightDeltaPx ?: 0)).coerceIn(0, decor.height)
        // D-673: the panel covers the app, but the app must not lay itself out into nothing for it.
        val reportedTop = if (proofreading != null && lastReportedContentTop >= 0) lastReportedContentTop else finalTop
        outInsets.contentTopInsets = reportedTop
        outInsets.visibleTopInsets = reportedTop
        if (reportedTop != lastReportedContentTop) {
            // One line per host-visible keyboard-top change (the host app re-lays out on each).
            diag("AdaptKey", "insets: contentTop $lastReportedContentTop -> $finalTop (window ${decor.height})")
            lastReportedContentTop = finalTop
        }
        outInsets.touchableInsets = InputMethodService.Insets.TOUCHABLE_INSETS_REGION
        // The union of the current and final keyboard area: constant while the row opens.
        outInsets.touchableRegion.set(0, minOf(actualTop, finalTop).coerceAtLeast(0), decor.width, decor.height)
    }
    
    /**
     * §42 / D-136: pads the whole input view up by the bottom system-bar + gesture inset (and, while
     * proofreading stretches [inputRoot] to the full screen height, the top status-bar/cutout inset too) -
     * see the KDoc above the [ViewCompat.setOnApplyWindowInsetsListener] call in [onCreateInputView] for
     * the full reasoning. Extracted so [windowInsetsRecheckRunnable] (D-161) can re-apply the exact same
     * computation from a fresh, synchronously-read [WindowInsetsCompat], not only from the listener's own
     * callback.
     * 
     * D-260: `gestures.bottom` beyond `bars.bottom` is the OS's own gesture-recognition strip, not a
     * rendered system UI element (the opaque nav bar/pill itself is already fully covered by `bars.bottom`
     * alone) - a plain tap landing there should still reach the app, but nothing in this view's own bounds
     * currently extends that far down to receive it (device log evidence for D-259: zero raw taps logged
     * for several keystrokes in a row, consistent with the touch never reaching [AdaptKeyboardView.onTouchEvent]
     * at all). [AdaptKeyboardView.setSpaceTouchExtension] reclaims part of that reclaimable strip as its own
     * padding, extending only the space key's own hit zone into it (see that function's own KDoc for why this
     * never shifts anything visually) - the *actual* amount it applied (capped by both a quarter row height
     * and the reclaimable strip's own size) is subtracted from this view's own bottom padding below, so the
     * two always sum back to exactly the original, full inset regardless of either cap. Zero on a device
     * with no gesture navigation (`bars.bottom >= gestures.bottom` there) - deliberately: the shift must not
     * happen at all when there is no gesture strip to reclaim, or the keyboard would visibly sit higher than
     * the real nav bar for no reason.
     */
    private fun applyWindowInsetsPadding(view: View, insets: WindowInsetsCompat) {
        val inset = resolveBottomInset(insets)
        val appliedExtensionPx = keyboardView?.setSpaceTouchExtension(inset.reclaimableGestureZonePx) ?: 0
        // D-274: recorded so windowInsetsRecheckRunnable's own "expected" computation can mirror this exact
        // subtraction instead of permanently disagreeing with it - see that field's own comment.
        lastAppliedSpaceExtensionPx = appliedExtensionPx
        val bottomInset = (inset.totalPx - appliedExtensionPx).coerceAtLeast(0)
        val sides = sideInsets(insets)
        view.setPadding(sides.left, topInsetPaddingFor(insets), sides.right, bottomInset)
        logBottomInsets(insets, inset, appliedExtensionPx, bottomInset)
    }
    
    /**
     * D-486: the bottom room to keep free, from the reported insets, the user's "room below the keyboard"
     * choice and the navigation mode the phone reports - see [BottomInsetPolicy.resolve]. The one shared
     * computation of [applyWindowInsetsPadding] and [windowInsetsRecheckRunnable], so the two cannot drift
     * apart.
     */
    /**
     * The status-bar/cutout padding at the top of [inputRoot]. With the stable full-height window the
     * window always overlaps the status bar, so the padding only applies while proofreading stretches the
     * input view to the top - the only case in which the old wrap-content window reached it.
     */
    private fun topInsetPaddingFor(insets: WindowInsetsCompat): Int {
        if (stableWindowActive && proofreading == null) {
            return 0
        }
        val statusBars = insets.getInsets(WindowInsetsCompat.Type.statusBars())
        val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
        return maxOf(statusBars.top, cutout.top)
    }
    
    /** D-716: what a navigation bar or a camera cutout takes from the sides while the device is held sideways. */
    private fun sideInsets(insets: WindowInsetsCompat): androidx.core.graphics.Insets {
        return insets.getInsets(WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.displayCutout())
    }
    
    private fun resolveBottomInset(insets: WindowInsetsCompat): BottomInsetPolicy.Result {
        val bars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
        val gestures = insets.getInsets(WindowInsetsCompat.Type.systemGestures())
        return BottomInsetPolicy.resolve(settings.bottomInsetMode, bars.bottom, gestures.bottom, NavigationModeReader.read(this))
    }
    
    // D-486: the last inset line written to the diagnostic log, so an unchanged situation is logged once
    // (per keyboard/settings change), not on every insets callback or recheck tick.
    private var lastLoggedInsets: String? = null
    
    /**
     * D-486: writes every raw value the bottom padding is derived from to the diagnostic log (only when
     * they change), so a phone whose reported insets do not match what is on screen can be understood from
     * a shared log instead of needing a device to be probed. `mandatory`/`tappable` are not used by the
     * computation - they only show what else the ROM reports.
     */
    private fun logBottomInsets(insets: WindowInsetsCompat, inset: BottomInsetPolicy.Result, extensionPx: Int, paddingPx: Int) {
        val bars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
        val gestures = insets.getInsets(WindowInsetsCompat.Type.systemGestures())
        val mandatory = insets.getInsets(WindowInsetsCompat.Type.mandatorySystemGestures())
        val tappable = insets.getInsets(WindowInsetsCompat.Type.tappableElement())
        val raw = NavigationModeReader.readRaw(this)
        val line = "insets: sdk=${Build.VERSION.SDK_INT} vendor=${Build.MANUFACTURER} " +
            "navBar.bottom=${bars.bottom} gestures.bottom=${gestures.bottom} " +
            "mandatory.bottom=${mandatory.bottom} tappable.bottom=${tappable.bottom} " +
            "navigation_mode=${raw.navigationMode} vendorGestures=${raw.vendorFullScreenGestures} " +
            "mode=${settings.bottomInsetMode} -> total=${inset.totalPx} reclaimable=${inset.reclaimableGestureZonePx} " +
            "extension=$extensionPx padding=$paddingPx"
        if (line != lastLoggedInsets) {
            lastLoggedInsets = line
            diag("AdaptKey", line)
        }
    }
    
    /**
     * Launches one of the app's activities from the keyboard (a service context needs a new task).
     * D-385-followup: an optional [configureIntent] block can add extras (e.g. a language code to highlight)
     * before the intent is dispatched - every existing call site without one is unaffected.
     */
    private fun launchFromKeyboard(activity: Class<*>, configureIntent: (Intent.() -> Unit)? = null) {
        val intent = Intent(this, activity).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        configureIntent?.invoke(intent)
        startActivity(intent)
    }
    
    /**
     * Reloads the persisted configuration (C-01 … C-09) and pushes it into the live keyboard: the view
     * proportions / number row / corner hints, and the suggestion pipeline. The suggestion controller
     * and provider are only rebuilt when the relevant config actually changed, so applying settings
     * mid-session is cheap and does not disturb an in-progress token.
     */
    private fun applySettings() {
        val start = SystemClock.uptimeMillis()
        // One row rebuild for all view setters below (and applyActiveLanguageToView at the end).
        val view = keyboardView
        if (view == null) {
            applySettingsNow()
        } else {
            view.batchUpdate { applySettingsNow() }
        }
        diag("AdaptKey", "applySettings: tookMs=${SystemClock.uptimeMillis() - start}")
    }
    
    private fun applySettingsNow() {
        val s = settings
        // D-353: also rebuilds when only autocorrectAggressiveness changed - a separate AdaptSettings field
        // from suggestionConfig, so the original suggestionConfig-only guard would silently never apply a
        // changed aggressiveness level to the live providers until some other setting happened to change too.
        if (config != s.suggestionConfig || autocorrectAggressiveness != s.autocorrectAggressiveness) {
            config = s.suggestionConfig
            autocorrectAggressiveness = s.autocorrectAggressiveness
            controller = SuggestionController(config)
            if (this::stores.isInitialized) {
                providers = contactNameStores.mapValues { (language, store) ->
                    DictionarySuggestionProvider(
                        store, config.maxSuggestions * 2, autocorrectAggressiveness,
                        LanguageRulesRegistry.rulesFor(language), diacriticFoldingFor(language),
                        // D-545: the keyboardProximity argument installStores() passes was missed here -
                        // the D-353-era rebuild predates the parameter. Without it every provider silently
                        // fell back to the QWERTZ default after any suggestion/autocorrect settings change,
                        // so a Greek/Serbian/other-layout session's fuzzy neighbours and correction costs
                        // were computed with German key adjacency until the stores were reinstalled.
                        keyboardProximity = KeyboardProximityRegistry.forLayoutKind(LayoutRegistry.kindFor(language)),
                        foreignCasing = foreignCasingFor(language, stores)
                    )
                }
                // Re-point the active provider onto English (always present); selectActiveDictionary
                // corrects the language per token immediately afterwards, same reasoning as installStores.
                provider = providers.getValue(Language.ENGLISH)
            }
        }
        contactNamesSource.setEnabled(s.contactNamesEnabled)
        keyboardView?.let { view ->
            view.proportions = s.keyProportions
            view.showNumberRow = s.showNumberRow
            view.letterHints = s.letterHints
            // Where the apostrophe key shows - the view resolves it per layout kind.
            view.apostropheKeyMode = s.apostropheKeyMode
            view.apostropheTypingEnglish = activeLanguage == Language.ENGLISH
            // D-05 / D-06: optional key-press sound + haptics (both default off).
            view.soundEnabled = s.keySoundEnabled
            view.hapticsEnabled = s.keyHapticsEnabled
            // G-06: Caps Lock haptic confirmation (separate from per-key haptics).
            view.capsLockHapticsEnabled = s.capsLockHapticsEnabled
            // D-396: re-reads the OS's own haptic-intensity slider - cheap, so doing it on every settings
            // reload (not just once at startup) picks up a mid-session change without extra plumbing.
            view.refreshSystemHapticLevel()
            // D-32: configurable long-press delay.
            view.longPressDelayMs = s.longPressDelayMs
            // D-614: the alt-popup selection hysteresis (12 dp default; the way back is always half).
            view.altPopupHysteresisDp = s.altPopupHysteresisDp
            // D-361: whether/how long a fast Backspace tap/hold biases resolution toward Backspace for
            // whichever key sits next to it - reuses the double-tap delay setting's own current value as
            // the window, per the user's own call, rather than a separately tuned duration.
            view.backspaceStickyEnabled = s.backspaceStickyEnabled
            view.backspaceStickyDelayMs = s.doubleTapDelayMs
            // D-474: freezes T-03's touch-zone learning without discarding anything already learned.
            view.touchLearningEnabled = s.touchLearningEnabled
            // D-401: gated off outright while emoji search owns the keyboard (enterEmojiSearch()'s own
            // note) - a settings reload mid-search would otherwise silently re-enable it there too.
            view.cursorControlEnabled = s.cursorControlEnabled && !areKeysCaptured
            // D-516/G-09: the same emoji-search gate the cursor gesture uses - the capture mode's
            // letters surface must never arm glide strokes either.
            view.glideTypingEnabled = s.glideTypingEnabled && !areKeysCaptured
            // D-508: the user-facing swipe travel scaling (space language swipe, field gestures) - applied
            // to the whole per-gesture requirement inside the view, so D-46/D-57's calibrated shape survives.
            view.spaceSwipeScaleFactor = s.spaceSwipeScalePercent / 100f
            view.fieldSwipeScaleFactor = s.fieldSwipeScalePercent / 100f
            // D-508: the backspace repeat's first tick waits this long (D-07's former hardcoded value).
            view.backspaceRepeatInitialDelayMs = s.backspaceRepeatInitialDelayMs
            // D-507: the combined key's slot function - the `!?#` special-characters-page toggle
            // (D-531), the emoji panel, or hidden.
            view.combinedKeyMode = s.combinedKeyMode
            // D-555: the dedicated bottom-row emoji key - the resolved setting AND not the C-27
            // emoji mode (the combined key then shows the emoji glyph itself; a second adjacent
            // 😊 key would be redundant). The service resolves the effective flag; the layouts
            // never see CombinedKeyMode.
            view.showEmojiKey = s.showBottomRowEmojiKey && s.combinedKeyMode != CombinedKeyMode.EMOJI
            // D-686: the enter key's dictation hand-off - the setting AND not a password field (the
            // D-650 term: dictated text would land with an external service, the P-02 promise class).
            // applySettings runs at every onStartInputView, so the flag re-derives per field start and
            // the glyph follows the field.
            view.dictationEnabled = s.enterDictation && !isPasswordField
            view.showAltHints = s.showAltHints
            view.heightPreset = s.keyboardHeight // D-681: Compact/Normal/Tall over the base row height
            view.splitMode = s.splitMode // D-716
            // D-92: the calculator page's currency/decimal-separator keys follow the device's system
            // locale (not the active keyboard alphabet - German and Greek never disagree on either point).
            view.systemLocale = resources.configuration.locales.get(0)
            // D-55: extra spacing below the number row and above the space row.
            view.extraSpaceBelowNumberRowDp = s.extraSpaceBelowNumberRowDp
            view.extraSpaceAboveSpaceRowDp = s.extraSpaceAboveSpaceRowDp
        }
        // D-532: the extra row's glide toggle mirrors the setting, so a change made on the settings
        // screen (or by the toggle itself) keeps the button's state honest whenever the row is open.
        extraRow?.glideTypingActive = s.glideTypingEnabled
        // D-676: switching the clipboard history off forgets it at once.
        clipboardHistory.configure(s.clipboardRetention)
        if (!clipboardHistory.isEnabled && surface == InputSurface.CLIPBOARD) {
            setSurface(InputSurface.LETTERS)
        }
        showClipboardHistory()
        applySkinIfChanged(s.keyboardSkin)
        // §56: the accepted-word flight matches the user's actual configured highlight colour (C-04/S-05),
        // not just its default.
        suggestionBar?.flyColor = config.highlightColor
        // D-126 / D-694: switching the mini-LLM takes effect immediately, not only on the next field focus.
        reconcileLlmModel()
        // D-139/D-110: toggling diagnostic recording takes effect immediately; turning it off also clears
        // whatever was recorded so far (DiagnosticLog.enabled's own setter), not just stops adding to it.
        DiagnosticLog.enabled = s.diagnosticLogEnabled
        // D-675-followup: the incognito opt-in is one of the settings this wholesale reload carries -
        // flipping the switch while an incognito field is focused takes effect immediately.
        refreshIncognitoDiagnosticSuppression()
        // D-615: the layout derivation now consults a setting, so flipping it on the settings screen must
        // re-derive at once (the same immediate-effect convention the toggles above follow) - re-running
        // the single derivation keeps the view honest for the unchanged language, just with the new
        // explicit-switch layout answer.
        applyActiveLanguageToView()
        // D-486: a changed "room below the keyboard" choice applies at once, on the insets the window already
        // has - not only when the system next happens to deliver new ones.
        inputRoot?.let { root ->
            if (root.isAttachedToWindow) {
                ViewCompat.getRootWindowInsets(root)?.let { insets -> applyWindowInsetsPadding(root, insets) }
            }
        }
    }
    
    /**
     * Resolves the chosen skin for the current night mode and pushes it into every keyboard surface -
     * only when the choice or the night mode changed since the last push (applySettings runs often).
     */
    private fun applySkinIfChanged(choice: KeyboardSkin) {
        val key = choice to SkinResolver.isNight(this)
        if (key == appliedSkinKey || inputRoot == null) {
            return
        }
        appliedSkinKey = key
        val skin = SkinResolver.resolve(choice, this)
        keyboardView?.applySkin(skin)
        suggestionBar?.applySkin(skin)
        extraRow?.applySkin(skin)
        credentialModeButton?.applySkin(skin)
        urlModeButton?.applySkin(skin)
        codeModeButton?.applySkin(skin)
        emojiPanel?.applySkin(skin)
        proofreadPanel?.applySkin(skin)
        clipboardPanel?.applySkin(skin)
        blockBar?.applySkin(skin)
        for (button in listOfNotNull(clearClipboardButtonView, cancelEmojiSearchButtonView, clipboardPeekButtonView)) {
            (button.background as? GradientDrawable)?.setColor(skin.barButtonBackground)
            val frame = button as? ViewGroup ?: continue
            for (i in 0 until frame.childCount) {
                (frame.getChildAt(i) as? TextView)?.setTextColor(skin.barText)
            }
        }
        inputRoot?.let { root ->
            root.setBackgroundColor(skin.keyboardBackground)
            // D-136: the system's gesture-area controls contrast with whatever the skin paints beneath them.
            window?.window?.let { win ->
                WindowInsetsControllerCompat(win, root).isAppearanceLightNavigationBars = skin.isLight
            }
        }
    }
    
    /**
     * D-88 / §56: feedback when a correction or suggestion is accepted - previously "too dry", silent and
     * visually unremarkable. [word] flies up out of the suggestion bar and fades, always, regardless of the
     * D-05 key-sound setting - §56 decoupled this from sound entirely, per feedback that a purely
     * sound-gated flash was too easy to miss and read as tied to the wrong toggle. The distinct "plop"
     * sample plays in addition, only when key-press sound is actually on. D-396: a
     * [HapticTier.CORRECTION]-tier vibration plays alongside, gated internally by
     * [AdaptKeyboardView.fireCorrectionHaptic] on the same per-key haptics toggle - covers both a silent
     * autocorrection (finalizeAndCommit) and an explicit chip tap (onSuggestionClicked), the two call
     * shapes that already flow through this one function.
     */
    private fun notifySuggestionAccepted(word: String) {
        suggestionBar?.flyAccepted(word)
        keyboardView?.fireCorrectionHaptic()
        if (settings.keySoundEnabled) {
            keyboardView?.playSuggestionAcceptedSound()
        }
    }
    
    /**
     * Handles a G-04 drag-to-trash. D-488: the bundled-word half no longer blacklists outright - the
     * drag arms the D-488 confirmation chip instead, and only an explicit tap on that chip writes the
     * permanent entry ([BlacklistOrigin.GESTURE_G04]). A single drag - deliberate as the gesture tries
     * to be - can therefore no longer silently condemn a normal word. The self-taught half is unchanged:
     * it never wrote a blacklist entry in the first place, only the D-177 provisional forget, whose
     * recurrence escalation is itself now chip-guarded (see [learnWord]).
     */
    private fun onBlacklistWord(word: String) {
        if (word.isBlank() || !this::dictionaryStore.isInitialized) {
            return
        }
        // D-669: no personalization writes at all in an incognito field (the confirmed call) - a
        // blacklist or pending-blacklist entry is persisted personalization derived from this field's
        // activity, exactly what the flag suspends. The drag itself stays an ephemeral rejection: the
        // dragged chip is gone from the bar, nothing was written.
        if (incognitoEffective) {
            diag("AdaptKey") { "onBlacklistWord: no-op - incognito effective, word=\"$word\" not written" }
            return
        }
        // D-177: a real dictionary word must be permanently blacklisted to ever be suppressed - there is
        // nothing to "forget", it will always be in the bundled asset regardless. A purely self-taught
        // word (never in the bundled asset, only ever reached D-37's own learning threshold through the
        // user's own typing) is instead forgotten outright and only provisionally marked - see
        // learnWord()'s own isPendingBlacklistRecurrence() check for what happens if it gets learned
        // again before the mark expires.
        //
        // D-606 Nebenbefund (documented, deliberately NOT fixed in the D-606 round): whatever this path
        // eventually writes goes through DictionaryStore.blacklist, which folds its key to lowercase - so
        // a trash-drag (or the W-03 deep zone) aimed at the capitalized "Fröhlich" permanently condemns
        // the bundled stock adjective "fröhlich" with it, same key. D-606's own chip was built precisely
        // so a *learning* rejection never has that collateral (its veto lives in the exact-match
        // blacklist_casing table instead); this gesture path still has it. Healing it means routing
        // casing-sensitive rejections through that same exact-match table - a deliberate future round of
        // its own, with BlacklistActivity/backup semantics to carry along; see also the mirrored note at
        // SqliteDictionaryStore.blacklist().
        // A contact name keeps coming back from the address book after a forget, so it takes the
        // bundled-word route: the confirmed blacklist entry hides it like any other word.
        if (dictionaryStore.isBundledWord(word) || contactNameLexicon.index.contains(word)) {
            armBlacklistConfirm(word, BlacklistOrigin.GESTURE_G04, clearsPendingMark = false)
        } else {
            forgetSelfTaughtWord(word)
        }
        refreshSuggestions()
    }
    
    /**
     * D-177: the self-taught half of [onBlacklistWord] - forgets [word] outright and marks it provisionally
     * pending-blacklist, so a genuine recurrence within the window escalates it to a real, permanent
     * blacklist entry (see [learnWord]'s own [isPendingBlacklistRecurrence] check). Correct here: G-04's
     * ordinary drag-to-trash has only one zone, no immediate "make this permanent" option at all, so the
     * recurrence escalation is its *only* path to permanence.
     * 
     * D-254: deliberately **not** reused by [onForgetLearnedWord] any more (D-247's original design had it
     * share this exact function) - the D-246 "Gelernt: X" chip already offers an explicit, immediate
     * permanent option of its own ("Verbieten", [onForbidLearnedWord]), which makes this function's own
     * recurrence-escalation safety net redundant on that chip's shallow zone, and actively surprising: a
     * word freshly promoted via a premature Enter mid-word (the very case A-11 exists to smooth over) is
     * typically retyped correctly again moments later - the same "recurrence" the escalation is designed to
     * catch for a genuinely unwanted *suggestion* here just means "still fumbling with the same typo", not
     * "this word is unwanted". Confirmed against a real repro (see history D-253/D-254) before splitting the
     * two: dragging "Vergessen" then retyping the word enough times to re-promote it, then un-teaching it
     * again via A-11's own backspace unlearn, silently left it permanently blacklisted.
     */
    private fun forgetSelfTaughtWord(word: String) {
        dictionaryWriter.awaitIdle()
        dictionaryStore.forget(word)
        dictionaryStore.markPendingBlacklist(word, System.currentTimeMillis())
    }
    
    /**
     * D-247 / D-254: the D-246 "Gelernt: X" chip's shallow drag zone ("Vergessen") - a plain, consequence-
     * free forget, deliberately **not** [forgetSelfTaughtWord]'s own pending-blacklist marking (see that
     * function's own KDoc for why the two must not share behaviour here, unlike D-247's original design).
     * 
     * @param word the just-promoted word to unlearn
     */
    private fun onForgetLearnedWord(word: String) {
        if (word.isBlank() || !this::dictionaryStore.isInitialized) {
            return
        }
        dictionaryWriter.awaitIdle()
        dictionaryStore.forget(word)
        showNextWordPredictions()
    }
    
    /**
     * D-247: the D-246 "Gelernt: X" chip's deep drag zone ("Verbieten"). D-488: the deep drag no longer
     * blacklists outright - it arms the D-488 confirmation chip instead ([BlacklistOrigin.W03_FORBID]),
     * and only an explicit tap writes. The word simply stays learned until then; a reject or ignore
     * changes nothing at all. Deliberately still routed through the chip despite the gesture already
     * being two-step (promotion chip + deep zone): the standing D-488 invariant is "no permanent entry
     * without an explicit chip tap", with no exception carved out for this path.
     * 
     * @param word the just-promoted word to blacklist
     */
    private fun onForbidLearnedWord(word: String) {
        if (word.isBlank() || !this::dictionaryStore.isInitialized) {
            return
        }
        armBlacklistConfirm(word, BlacklistOrigin.W03_FORBID, clearsPendingMark = false)
        showNextWordPredictions()
    }
    
    /**
     * D-488: arms the blacklist confirmation chip for [word], unless one is already pending (the first
     * armed request wins - a word re-committed while its own chip is up must not reset the yield
     * counter). Logs the arming, and refreshes the bar immediately when [refreshNow] is set - the
     * commit-path arming sites pass false, since their caller's own next suggestion render picks the
     * chip up through [setSuggestionBarItems]'s pinning anyway (and a mid-commit [refreshSuggestions]
     * re-entry is exactly the class of reentrancy this service avoids).
     */
    private fun armBlacklistConfirm(word: String, origin: BlacklistOrigin, clearsPendingMark: Boolean, refreshNow: Boolean = true): Boolean {
        // D-606: the two takeover chips exclude each other in both directions - while a "Groß gelernt: X"
        // chip is up, a G-04/W-03 drag finds a pending machine and must not stack a second takeover over
        // it (the first armed chip wins, mirroring BlacklistConfirmation.arm's own first-one-wins rule).
        if (capsLearnConfirmation.pending != null) {
            return false
        }
        if (!blacklistConfirmation.arm(BlacklistConfirmationRequest(word, origin, clearsPendingMark))) {
            return false
        }
        diag("AdaptKeyBlacklist", "blacklist-confirm armed: word=$word origin=$origin")
        if (refreshNow) {
            refreshSuggestions()
        }
        return true
    }
    
    /**
     * D-488: the D-177 escalation branch's arming variant - the flag tells this same commit's own tail
     * [noteWordCommitted] call not to count the arming commit toward the yield threshold.
     * Set only when the arm actually landed (a chip already pending for another word leaves the count
     * untouched).
     */
    private fun armBlacklistConfirmDuringCommit(word: String) {
        if (armBlacklistConfirm(word, BlacklistOrigin.ESCALATION, clearsPendingMark = true, refreshNow = false)) {
            blacklistConfirmArmedDuringCommit = true
        }
    }
    
    /**
     * D-488: the chip's "confirm" resolution - the ONLY path in the app that writes a
     * [BlacklistCategory.USER] entry outside the explicit editor/backup UIs. Writes with the request's
     * own origin and timestamp, clears a pending D-177 mark when the request carries one, and returns
     * the bar to ordinary content.
     */
    private fun confirmBlacklistConfirmation() {
        settleBlacklistConfirmation(blacklistConfirmation.confirm())
    }
    
    /**
     * D-488: the chip's "reject" resolution - the drag-down into the keyboard area. Never writes;
     * clears a pending D-177 mark when the request carries one, so the chip does not re-fire on every
     * subsequent typing of the word.
     */
    private fun rejectBlacklistConfirmation(word: String) {
        settleBlacklistConfirmation(blacklistConfirmation.reject())
    }
    
    /**
     * D-488: applies one [BlacklistConfirmationResult] - the store write on [BlacklistConfirmationOutcome.
     * CONFIRMED] (with the request's origin/provenance), the pending-mark cleanup on
     * [BlacklistConfirmationOutcome.REJECTED] (reject and ignore share the same safe default), nothing
     * on [BlacklistConfirmationOutcome.NONE] - then refreshes the bar so the chip (or its absence) is
     * rendered.
     */
    private fun settleBlacklistConfirmation(result: BlacklistConfirmationResult, refreshBar: Boolean = true) {
        val request = result.request ?: return
        when (result.outcome) {
            BlacklistConfirmationOutcome.CONFIRMED -> {
                dictionaryWriter.awaitIdle()
                dictionaryStore.blacklist(request.word, BlacklistCategory.USER, request.origin, System.currentTimeMillis())
                if (request.clearsPendingMark) {
                    dictionaryStore.clearPendingBlacklist(request.word)
                }
                diag("AdaptKeyBlacklist", "blacklist-write: word=${request.word} origin=${request.origin}")
            }
            
            BlacklistConfirmationOutcome.REJECTED -> {
                if (request.clearsPendingMark) {
                    dictionaryStore.clearPendingBlacklist(request.word)
                }
                diag("AdaptKeyBlacklist", "blacklist-confirm rejected: word=${request.word} origin=${request.origin}")
            }
            
            BlacklistConfirmationOutcome.NONE -> return
        }
        if (refreshBar) {
            refreshSuggestions()
        }
    }
    
    /**
     * D-488: every ordinary word commit counts toward the pending chip's yield threshold
     * ([BlacklistConfirmation.onCommit]) - two commits typed on past the chip count as "ignored", which
     * rejects it (never blacklists) exactly like the drag-down would. The commit that ARMED the chip
     * from the escalation branch is skipped once via [blacklistConfirmArmedDuringCommit]: at that
     * moment the user has not typed past the chip yet.
     *
     * D-606: the "Groß gelernt: X" chip ticks with the same commit tail - its own arming promotion is
     * skipped once via the flag, and the two-commit yield resolves as an explicit KEPT (no store
     * write either way; a KEPT settle only clears the chip). The if/else keeps the tick itself (not
     * just the settle) off the arming commit, exactly like the D-488 skip above.
     *
     * D-563: the feature-tip machine ticks in the same tail - a word committed while a tip is up is
     * exactly the "next word" its budget counts ([FeatureTips.onWordCommitted]). It needs no skip
     * flag of its own: every feature-tip arming site runs in finalizeAndCommit's own tail, AFTER this
     * commit's learnWord() (and therefore this tick) has already returned, so the triggering commit
     * can never tick the tip it just armed. Renamed from noteCommitForBlacklistConfirm: since D-563
     * this is the ordinary word commit's shared bookkeeping tail, not a blacklist-only one.
     */
    private fun noteWordCommitted() {
        if (blacklistConfirmArmedDuringCommit) {
            blacklistConfirmArmedDuringCommit = false
        } else {
            settleBlacklistConfirmation(blacklistConfirmation.onCommit())
        }
        if (capsConfirmArmedDuringCommit) {
            capsConfirmArmedDuringCommit = false
        } else {
            settleCapsLearnConfirmation(capsLearnConfirmation.onCommit())
        }
        featureTips.onWordCommitted()
        // D-626/D-627: the gesture-tip queue is served in the same tail, strictly AFTER the tick -
        // the serving commit can never count toward the tip it just armed. At most once per session,
        // never while an event tip is active (event tips always outrank the queue), and only after
        // the session's grace commits; a missed slot lapses with the session.
        val queuedTip = gestureTipQueue.onWordCommitted(featureTips.active != null) { LlmPromotion.offer(this, activeLanguage) != null }
        if (queuedTip != null) {
            maybeArmFeatureTip(queuedTip, getString(queuedTipChipRes(queuedTip)))
        }
    }
    
    /**
     * D-606: the shared tail of [promoteOrCountPending]'s promotion branch - arms the "Groß gelernt: X"
     * confirmation over a just-written capitalized override, unless a chip is already up (the D-488
     * escalation's own, or a previous caps one - the first armed takeover wins, see
     * [armBlacklistConfirm]'s mirrored guard). The caller maps the returned boolean onto
     * [LearnOutcome.PROMOTED_CAPS_CONFIRM] vs. the ordinary [LearnOutcome.PROMOTED].
     */
    private fun armCapsLearnConfirmDuringCommit(word: String, context: String?, contextContext: String?): Boolean {
        if (!capsLearnConfirmation.arm(LearnedCasingConfirmationRequest(word, context, contextContext))) {
            return false
        }
        capsConfirmArmedDuringCommit = true
        diag("AdaptKeyBlacklist", "caps-learn-confirm armed: word=$word")
        return true
    }
    
    /**
     * D-606: the "Groß gelernt: X" chip's tap resolution - an explicit keep. Nothing is written or
     * undone: the entry the arming promotion wrote simply stands (the write-first polarity - the mirror
     * image of [confirmBlacklistConfirmation], whose tap is the only write).
     */
    private fun keepCapsLearnConfirmation() {
        settleCapsLearnConfirmation(capsLearnConfirmation.confirm())
    }
    
    /**
     * D-606: the chip's "reject" resolution - the drag-down into the keyboard area. Unlearns the entry
     * the arming promotion wrote, clears its pending count, and writes the casing-scoped veto for the
     * exact surface ([DictionaryStore.blacklistCasing] with [BlacklistOrigin.CAPS_REJECT]) - so the
     * spelling can never be promoted again while the bundled stock word (a different surface, never
     * consulted by the exact-match veto) keeps working untouched. This is the round's entire point: the
     * previously silent path either asked (chip up) or, once rejected, never came back.
     */
    private fun rejectCapsLearnConfirmation(word: String) {
        settleCapsLearnConfirmation(capsLearnConfirmation.reject())
    }
    
    /**
     * D-606: applies one [LearnedCasingConfirmationResult] - the store writes on REJECTED (unlearn of
     * exactly the promotion's own n-gram context, pending-count clear, casing veto with provenance),
     * nothing on KEPT/NONE - then refreshes the bar so the chip (or its absence) is rendered.
     */
    private fun settleCapsLearnConfirmation(result: LearnedCasingConfirmationResult, refreshBar: Boolean = true) {
        val request = result.request ?: return
        when (result.outcome) {
            LearnedCasingConfirmationOutcome.KEPT -> {
                diag("AdaptKeyBlacklist", "caps-learn-confirm kept: word=${request.word}")
            }
            
            LearnedCasingConfirmationOutcome.REJECTED -> {
                // Unlearn the promotion's own writes (frequency + this promotion's n-gram context) with
                // the request's recorded context, the same exactness A-07's own LearnRecord-driven
                // unlearn works with - then make the surface permanently unpromotable, scoped to its
                // exact spelling.
                dictionaryWriter.awaitIdle()
                dictionaryStore.unlearn(request.word, request.previousWord, request.previousPreviousWord)
                PendingLearnStore.clear(this, request.word)
                dictionaryStore.blacklistCasing(request.word, BlacklistOrigin.CAPS_REJECT, System.currentTimeMillis())
                diag("AdaptKeyBlacklist", "caps-learn-confirm rejected: word=${request.word}")
            }
            
            LearnedCasingConfirmationOutcome.NONE -> return
        }
        if (refreshBar) {
            refreshSuggestions()
        }
    }
    
    /**
     * D-139/D-110: routes one diagnostic line to both `adb logcat` (for anyone who has it set up) and the
     * in-app [DiagnosticLog] ring buffer (a rolling, in-memory, 1-minute log viewable/shareable from
     * Settings - needs no PC/USB tether at all, unlike logcat). [DiagnosticLog.record] is a cheap no-op
     * unless the user has actually turned recording on (off by default).
     * 
     * D-150: neither destination is written to at all while the focused field is a password - many
     * `diag()` call sites (`finalizeAndCommit`, `updateComposing`, ...) log the literal typed/committed
     * text, and [LoginFieldKind.PASSWORD] is reliably detected from `InputType` (§82), so this is a single
     * choke point every current and future call site is automatically covered by, rather than trusting each
     * one to remember an individual check. Unconditional - independent of [DiagnosticLog.enabled] and of
     * whether `adb logcat` happens to be attached, since a password must never reach *either* log.
     *
     * D-675: the same choke point also carries the incognito recording opt-in - while an
     * incognito-effective field is focused (the platform flag or the manual extra-row toggle), no line
     * is written unless the user has explicitly switched on `d_diag_incognito_logging` (default OFF,
     * the reviewer-facing inversion of D-669's F3 call). Like the password exclusion this gates the
     * whole line stream, not just content-bearing lines - with the switch off, an incognito field
     * simply produces no log lines at all. D-675-followup: the touch-stream lines outside this gate
     * (`AdaptKeyTouch`, D-655/D-631) are covered separately at the sink itself -
     * [DiagnosticLog.incognitoSuppressed] - so the switch silences the whole in-app log either way;
     * the choke-point gate remains the one that also keeps this service's own lines out of `logcat`.
     *
     * @param tag the logcat tag (also prefixed onto the in-app entry, so both views group the same way)
     * @param message the diagnostic text
     * @param warn true to log at `Log.w` instead of `Log.d` (used for the one entry that is close to a
     *        smoking gun for the D-139 cascade if it ever actually fires)
     */
    /**
     * D-675: the single acceptance test both [diag] overloads consult before writing a line - the
     * D-150 password exclusion, the recording toggle and the D-675 incognito opt-in in one term, so
     * the three gates can never drift apart. Order matters for the story, not for the boolean: a
     * password field is excluded even with the incognito switch on (it is never incognito-gated
     * content that escapes, it is password content that never escapes), and an incognito field is
     * gated regardless of what the field's own kind is (a flagged USERNAME field learns nothing and
     * logs nothing either).
     */
    private val diagLineAllowed: Boolean
        get() = DiagnosticLog.active && loginFieldKind != LoginFieldKind.PASSWORD &&
            (!incognitoEffective || settings.diagnosticLogIncognitoLogging)
    
    /**
     * D-675-followup: keeps [DiagnosticLog.incognitoSuppressed] in sync with the current field state
     * and the recording opt-in. Called wherever either input changes - every field entry, every toggle
     * tap, and every settings reload (so flipping the switch while an incognito field is focused takes
     * effect immediately). The suppression stands at the LOG SINK, covering the whole line stream
     * including the keyboard body's and the bar's own touch-stream lines that bypass the service's
     * diag() choke point - the boundary the first D-675 cut missed, which the user saw as "the log
     * keeps recording".
     */
    private fun refreshIncognitoDiagnosticSuppression() {
        DiagnosticLog.incognitoSuppressed = incognitoEffective && !settings.diagnosticLogIncognitoLogging
    }
    
    private fun diag(tag: String, message: String, warn: Boolean = false) {
        if (!diagLineAllowed) {
            return
        }
        if (warn) Log.w(tag, message) else Log.d(tag, message)
        DiagnosticLog.record("[$tag] $message")
    }
    
    /** [diag] for the per-key call sites: [message] is only built when a line is actually written. */
    private inline fun diag(tag: String, warn: Boolean = false, message: () -> String) {
        if (diagLineAllowed) {
            diag(tag, message(), warn)
        }
    }
    
    /**
     * Wraps the framework's connection in a [CountingInputConnection] (one wrapper per underlying
     * connection, reused) so every editor read/write is tallied in [editorIpc]. Pure delegation otherwise.
     */
    override fun getCurrentInputConnection(): InputConnection? {
        val raw = super.getCurrentInputConnection() ?: return null
        val cached = countingIc
        if (cached != null && cached.target === raw) {
            return cached
        }
        surroundingOffsetUnsupported = false
        return CountingInputConnection(raw, editorIpc).also { countingIc = it }
    }
    
    /**
     * The editor reads since the previous word's commit (includes that commit's post-commit reclaim and
     * this word's own per-letter reads), formatted for the timing line, and restarts the tally.
     */
    private fun takeWordIpcTally(): String {
        val line = "wordEditorReads=${editorIpc.reads - wordIpcReadsMark} " +
            "wordFullExtracts=${editorIpc.fullExtracts - wordIpcFullExtractsMark}"
        wordIpcReadsMark = editorIpc.reads
        wordIpcFullExtractsMark = editorIpc.fullExtracts
        return line
    }
    
    /**
     * One atomic editor read around the selection. On API 31+ a bounded `getSurroundingText(before,
     * after)` window; falls back to the whole-document `getExtractedText` (the only option below API 31)
     * when the editor answers null or cannot report the window's absolute offset (the framework's default
     * implementation, used by editors that do not override it, reports -1). Such an answer is remembered
     * per connection ([surroundingOffsetUnsupported]) so later offset-needing reads cost one round-trip.
     *
     * @param needOffset false when the caller only slices around the selection and never uses absolute
     *   positions - then a window without a known offset is accepted too
     * @return the snapshot, or null when the editor provides no ground truth at all
     */
    private fun readEditorSnapshot(ic: InputConnection, before: Int, after: Int, needOffset: Boolean = true): EditorSnapshot? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !(needOffset && surroundingOffsetUnsupported)) {
            editorIpc.reads++
            val surrounding = ic.getSurroundingText(before, after, 0)
            if (needOffset && (surrounding == null || surrounding.offset < 0)) {
                surroundingOffsetUnsupported = true
            }
            if (surrounding != null && (surrounding.offset >= 0 || !needOffset)) {
                return EditorSnapshot(
                    text = surrounding.text,
                    rawSelStart = surrounding.selectionStart,
                    rawSelEnd = surrounding.selectionEnd,
                    startOffset = surrounding.offset,
                    bounded = true,
                    requestedBefore = before,
                    requestedAfter = after
                )
            }
        }
        val extracted = ic.getExtractedText(ExtractedTextRequest(), 0) ?: return null
        return EditorSnapshot(
            text = extracted.text ?: "",
            rawSelStart = extracted.selectionStart,
            rawSelEnd = extracted.selectionEnd,
            startOffset = extracted.startOffset,
            bounded = false
        )
    }
    
    override fun onStartInput(info: EditorInfo?, restarting: Boolean) {
        super.onStartInput(info, restarting)
        isFieldActive = true
        // Positions from the previous field/connection mean nothing here.
        caretLedger.clear()
        reclaimPossibleCacheEcho = -1L
        surroundingOffsetUnsupported = false
        // D-110 (temporary diagnostic): a fixed root cause was found and fixed in ShiftGrace for fields
        // that declare no caps flag at all, but it is not certain that is the *whole* story for the
        // originally-reported eBay Kleinanzeigen field - this logs exactly the EditorInfo fields
        // capsModeFor()/D-142's field-kind detection actually consult, so a `adb logcat -s AdaptKey:D` (or
        // the in-app diagnostic log, Settings -> Diagnostics) while focusing that field can finally confirm
        // or rule out a deeper cause. Remove once D-110 is closed.
        // D-324 (temporary diagnostic): restarting added - working hypothesis for the reported "clipboard
        // chip flashes then disappears" symptom is a second onStartInput(restarting=true) firing (this
        // function's own unconditional clearSuggestions() below wipes the chip) with no following
        // onStartInputView() to restore it (see that function's own D-324 diag call) - confirmed real in
        // this app before, on a different field (D-239/§166), just not yet tied to this symptom.
        diag(
            "AdaptKey",
            "onStartInput: package=${info?.packageName} fieldName=${info?.fieldName} " +
                "inputType=0x${Integer.toHexString(info?.inputType ?: 0)} hintText=${info?.hintText} " +
                "restarting=$restarting t=${SystemClock.uptimeMillis()}"
        )
        clearComposing()
        resetWordEndShift()
        pendingMergeChar = null
        pendingSuggestionSpace = false
        // D-650: the rest of the arming state dies with the field too - D-123's one-shot suppress flag is
        // armed for exactly the one reclaim call that follows a suggestion tap in the OLD field; a field
        // switch in between must not let it eat the NEW field's first reclaim's own reset (harmless today
        // only because pendingSuggestionSpace above is already false here - the explicit clear keeps the
        // flag's own contract true instead of relying on that accident). The space bar's deferred-space
        // dot is document-derived and a new field's document cannot owe the old field's space, but the
        // indicator itself is view state that would otherwise stay lit until the first
        // armShiftForNextWord of the new field (the onStartInputView guard branch) got around to
        // clearing it - clearing it here makes the D-29/D-123/D-416 cleanup one explicit, ordered block:
        // no arming state of any kind crosses a field boundary.
        suppressNextReclaimSpaceReset = false
        keyboardView?.pendingSpaceIndicator = false
        // D-670: the double-space window dies with the field too - the same doctrine. A field change
        // is never a keystroke of this one, so the gesture cannot carry across the boundary.
        lastSpaceWriteTime = 0L
        previousWord = null
        previousPreviousWord = null
        hyphenChain.clear()
        tokenContextBefore = ""
        // D-152: a fresh field's own initial selection is delivered via EditorInfo, not a guaranteed
        // onUpdateSelection callback beforehand - selectionCollapsed must not be left stale from whatever
        // the *previous* field's last reported selection happened to be. Left stale as false (e.g. the
        // previous field ended on a genuine drag-selection), handleBackspace()'s D-149 guard would wrongly
        // still trust getSelectedText() for this field's very first Backspace - most visibly hit right after
        // the field's first word gets D-62-reclaimed on focus, deleting that whole word instead of one
        // character. A fresh field is assumed collapsed until its own onUpdateSelection says otherwise,
        // matching every other real editor's default caret state.
        selectionCollapsed = true
        liveSelectionStart = -1
        cancelShiftForSelection()
        // D-401-followup: the exact same staleness gap as selectionCollapsed above, just for
        // liveSelectionEnd - a fresh field's own initial caret is delivered via EditorInfo only, never
        // guaranteed through a subsequent onUpdateSelection callback (D-421's own note on this same fact,
        // right below in onStartInputView). Left unseeded, liveSelectionEnd kept whatever the *previous*
        // field's last reported position happened to be (or its 0 default on the very first field this
        // session) - confirmed real on a device: the cursor-control gesture arms from liveSelectionEnd, and
        // a long-press right after focusing a field with existing text (no intervening onUpdateSelection
        // yet) seeded a wildly wrong starting position, then immediately warped the real caret there on the
        // gesture's very first move - the actual root cause behind the reported "cursor jumps/flips
        // unpredictably", not (only) a clamping bug. initialSelEnd is -1 when the field does not report one.
        liveSelectionEnd = if (info != null && info.initialSelEnd >= 0) info.initialSelEnd else 0
        capsMode = capsModeFor(info)
        clearUndo()
        revertSuppressedWord = null
        finishedText = ""
        keyboardView?.shifted = false
        // D-491: a fresh field must not inherit the previous field's manual-press guard - the new field's
        // own initial position derivation (onStartInputView's armShiftForNextWord, then its debounced
        // caret reclaim) must never be skipped because of a press made somewhere else.
        shiftSetByManualPress = false
        // D-15: a new field starts without Caps Lock.
        keyboardView?.capsLock = false
        // D-143 / D-158: recognised fresh per field, mirroring surface below - pushed to the view before
        // setSurface() so its own rebuildRows() (triggered by the surface/symbolPage property setters
        // inside switchPage()) already reads the correct value.
        isUrlVariationField = isUrlField(info)
        urlMode = isUrlVariationField
        keyboardView?.urlMode = urlMode
        // D-293/D-303: one of THIS APP's OWN fields (e.g. the Learned Words casing-edit field) explicitly
        // declaring TYPE_TEXT_FLAG_NO_SUGGESTIONS is treated the same as a login/URL field for every §6/
        // learning/suggestion bypass in this file, see [isVerbatimField]. D-303: the package check is load-bearing, not defensive - see [noSuggestionsField]'s
        // own field KDoc for the real-device regression (Google Keep) this guards against.
        noSuggestionsField = info != null && info.packageName == packageName &&
            (info.inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0
        // D-351: see reclaimOnCaretMoveSuppressed's own field KDoc.
        reclaimOnCaretMoveSuppressed = info?.packageName == GEMINI_PACKAGE_NAME
        emailMode = isEmailField(info)
        keyboardView?.emailMode = emailMode
        // A field that primarily wants digits (phone number, plain numeric entry, date/time) opens
        // straight to the calculator page instead of the letters surface.
        setSurface(initialSurfaceFor(info), targetSymbolPage = 1)
        // D-142: classify the field once per focus - drives both the suggestion pipeline and what gets
        // learned for the rest of this field's session (see refreshSuggestions/captureCredentialIfLoginField).
        // EMAIL/PASSWORD are reliably signalled by InputType; USERNAME has no such signal at all (verified
        // against the real SDK, see LoginFieldDetector's own KDoc), and not even EMAIL is always set on a
        // field that is visibly labelled as one (confirmed on device) - both are only ever reached via the
        // manual toggle, optionally nudged by the weak weakSignalKind() below.
        loginFieldKind = LoginFieldDetector.classify((info?.inputType ?: 0) and InputType.TYPE_MASK_VARIATION)
        // D-650: the one common password-field notion, beside urlMode/emailMode above - from the same
        // raw InputType, through the detector's own isPasswordField (all three password variation
        // families, VISIBLE_PASSWORD per the user's 2026-12-11 call included). Deliberately narrower
        // than the D-142 login bypass: this guard's scope is password fields only (see the property's
        // own KDoc).
        isPasswordField = LoginFieldDetector.isPasswordField(info?.inputType ?: 0)
        // D-669: the incognito mode joins the field concept here - the flag rides imeOptions (the same
        // seam G-07's enter-action reads), not inputType; the per-field override dies, the session
        // state persists across the field change, and the effective mode is re-derived. The extra
        // row's own close/open (the pinning exception) is onStartInputView's business; the button's
        // pressed state and the view's touch-learning gate are pushed from here so they are correct
        // even before the view (re)presents.
        incognitoFlagField = IncognitoPolicy.isFlagged(info?.imeOptions ?: 0)
        incognitoOwnField = info?.packageName == packageName
        incognitoFieldOverrideOff = false
        incognitoEffective = IncognitoPolicy.State(incognitoSessionOn, incognitoFieldOverrideOff, incognitoFlagField).effective
        // D-669-followup: a scheduled deactivation close belongs to the OLD field's tap moment - the new
        // field's row handling (onStartInputView's close/open) owns the row from here.
        cancelPendingIncognitoRowClose()
        keyboardView?.touchLearningFieldAllowed = !incognitoEffective
        // D-675-followup: the log sink's suppression follows the field state at every entry.
        refreshIncognitoDiagnosticSuppression()
        startCodeMode(info, restarting)
        showModes()
        extraRow?.swipeDownSuspended = incognitoRowPinned
        if (incognitoEffective) {
            diag("AdaptKey") {
                "onStartInput: incognito effective - flag=$incognitoFlagField session=$incognitoSessionOn " +
                    "package=${info?.packageName}"
            }
        }
        // D-516/G-09: glide runs only on ordinary letters-surface text fields - every verbatim
        // surface (login/URL/email, the no-suggestions flag) and any login-relevant field forbids
        // it, mirroring the plan's §3 surface list. Also kills any stroke still live from the
        // previous field (D-534: logged by the view).
        keyboardView?.resetGlideStroke()
        // D-539: a fresh field gets fresh touch-loss detection - the degraded mode (cursor-control
        // arm skipped, long-press-fired strands committing) is scoped to the session where the loss
        // was actually observed, and a HEALTHY field re-enables the full feature set.
        keyboardView?.touchUpLossDetected = false
        addressActive = false
        shiftPressed = false
        refreshGlideFieldAllowed()
        credentialCaptured = false
        credentialModeManuallyActivated = false
        credentialSnapshot.setLength(0)
        weakSignalKind = if (loginFieldKind == LoginFieldKind.NONE) {
            LoginFieldDetector.weakSignalKind(info?.hintText, info?.fieldName)
        } else {
            LoginFieldKind.NONE
        }
        // D-191: a fresh field's contact cache is always stale (different field, possibly different kind);
        // re-loaded from scratch only for a genuine EMAIL field, never per keystroke - see
        // loadContactEmailsAsync's own KDoc.
        contactEmailCache = null
        addressContactsRequested = false
        addressLead.close()
        commitLearnRecords.clear()
        val inputType = info?.inputType ?: 0
        addressLeadPossible = !isPasswordField && inputType and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_TEXT &&
            inputType and (InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_IME_MULTI_LINE) == 0
        if (loginFieldKind == LoginFieldKind.EMAIL) {
            loadContactEmailsAsync()
        }
        clearSuggestions()
    }
    
    /**
     * Keeps the in-progress composing token in sync when the caret moves for a reason other than our own
     * typing — e.g. the user taps into the middle of the text to correct something. Without this the
     * composing region is left stale and further edits jump the caret to the old position (mid-sentence
     * editing was impossible). When the caret is no longer at the end of our composing region, we finish
     * composing (leaving the text in place) and reset the token state so the next keystroke starts fresh
     * at the new caret.
     */
    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        // D-149: recorded unconditionally, before the burst-guard/ownEdit branches below, so it always
        // reflects the most recently confirmed reality regardless of how this particular call is handled.
        selectionCollapsed = newSelStart == newSelEnd
        val selectionStart = if (selectionCollapsed) -1 else minOf(newSelStart, newSelEnd)
        val selectionStartChanged = selectionStart != liveSelectionStart
        liveSelectionStart = selectionStart
        liveSelectionEnd = newSelEnd
        if (selectionCollapsed) {
            cancelShiftForSelection()
        }
        selectionEchoSerial++
        // Only the next echo in issue order, on an editor that has echoed every own caret so far, proves a
        // stale echo; anything else keeps the ground-truth read below.
        val echoMatchesOwnEdit = caretLedger.onEcho(newSelStart, newSelEnd, SystemClock.uptimeMillis()) == 0 &&
            caretLedger.echoesInOrder
        // D-492 (2026-10-30 paste shape): the editor's own composing-span report, recorded the same
        // unconditional way - see lastEchoComposingSpanPresent's own field KDoc for what consumes it
        // (and what must never: any destructive decision, per spec invariant 2).
        lastEchoComposingSpanPresent = candidatesStart >= 0 && candidatesEnd >= 0
        // D-401-followup (bug fix, superseded): every setSelection() this gesture issues - character-based
        // or, since D-401-followup's DPAD removal, line-based too - is applied synchronously and computed
        // entirely by this code itself, so cursorControlPosition is never resynced from this callback at
        // all; onUpdateSelection is asynchronous and not guaranteed to arrive in the order a fast drag's own
        // rapid-fire setSelection() calls were issued in, and an earlier round resyncing unconditionally on
        // every callback raced against its own already-correct value this exact way (confirmed as the real
        // reason that round's clamp fix produced no observable change on a real device). The DPAD-driven line
        // jump this resync originally existed for is gone entirely now (see applyCursorControlMove()'s own
        // KDoc) - nothing left needs it.
        // D-139 (temporary diagnostic): every call, with enough state to reconstruct what happened -
        // `adb logcat -s AdaptKeyJitter:D` while typing, to finally catch the reported "text jitters,
        // characters get scrambled" glitch in the act. Remove once D-139 is closed for good.
        diag(
            "AdaptKeyJitter",
            "onUpdateSelection t=${SystemClock.uptimeMillis()} old=[$oldSelStart,$oldSelEnd] " +
                "new=[$newSelStart,$newSelEnd] candidates=[$candidatesStart,$candidatesEnd] " +
                "composing=\"$composing\" anchor=$composingAnchor cursor=$composingCursor"
        )
        // D-139: a defensive circuit breaker, not a confirmed fix - no repro exists yet for the reported
        // "text jitters, characters get scrambled" glitch, but this function's own reactive mutations
        // (reclaimWordAtCaret() below / finishComposingText() further down) could in principle re-trigger
        // this very callback, and this codebase has hit a genuinely self-triggering onUpdateSelection
        // cascade before (a different specific bug, §32's D-87, but the same class of risk). If this ever
        // fires abnormally often in a short window, stop reacting rather than let a possible cascade
        // continue to escalate - see CallbackBurstGuard for the threshold reasoning.
        if (selectionUpdateBurstGuard.isBurst(SystemClock.uptimeMillis())) {
            // D-139 (temporary diagnostic): if this ever actually fires, it is close to a smoking gun for
            // the suspected self-triggering cascade - flagged at warning level so it stands out in logcat.
            diag("AdaptKeyJitter", "onUpdateSelection: CallbackBurstGuard TRIPPED - suppressing reactive branches", warn = true)
            return
        }
        if (composing.isEmpty()) {
            // §58: the caret may have just landed on an existing committed word - a tap, or our own
            // backspace removing a trailing delimiter - with no new character typed at all. D-62's reclaim
            // was only ever wired to run on the *next* keystroke; do it right now instead, so mid-word live
            // correction also works the instant the caret touches a word.
            // D-347/D-350: debounced rather than fired synchronously - see reclaimWordAtCaretRunnable's own
            // KDoc for why (a cursor-handle drag reports many intermediate positions in quick succession, and
            // reactively reclaiming every one of them was observed corrupting - and, once that was fixed,
            // stalling - the Gemini search field's own drag-handle rendering).
            // D-670: deliberately NO double-space break here - this callback cannot tell our own commit's
            // echo (the first Space's own caret update arrives exactly like this) from a genuine external
            // move; that distinction only exists in reclaimWordAtCaret's ledger check, where the break
            // lives instead. Breaking here killed every double-space pair on the first device round.
            if (newSelStart == newSelEnd) {
                scheduleReclaimAndChipRefresh()
            } else if (selectionStartChanged) {
                scheduleShiftForSelection()
            }
            return
        }
        // Our own edits leave the caret collapsed at the end of the composing region - or, D-62, at the
        // logical mid-word edit point we deliberately placed it at via setSelection() when a reclaimed
        // "after" fragment still follows; anything else is a user-initiated caret move or selection.
        // §100 (D-139): composingAnchor is resolved locally by reclaimSurroundingWord() whenever composing
        // text exists, not only for a genuine mid-word reclaim - candidatesEnd (the target editor's own,
        // remotely-reported composing span) is deliberately not consulted here at all, since it is not
        // guaranteed to arrive in sync with the selection-update stream. When composingAnchor is unknown
        // (-1, e.g. an ExtractedText read failed), there is nothing reliable to compare against - stay
        // conservative and do not react at all, since wrongly wiping a live composing token is the
        // destructive branch.
        if (composingAnchor < 0) {
            return
        }
        val expected = composingAnchor + composingCursor
        if (SelectionTruth.isAtExpectedCaret(expected, newSelStart, newSelEnd)) {
            // D-492 (2026-10-30 paste shape): a matching caret no longer proves the span is alive - the
            // captured paste shape killed the span (echo candidates=[-1,-1]) at an unchanged, matching
            // caret, and the stale model's next write duplicated text. Restore ownership additively when
            // the echo says the span is gone; the helper verifies synchronously before touching anything
            // and never tears down (spec invariant 2). On the overwhelmingly common paths (live span,
            // empty composing, unknown anchor) this is one boolean check.
            reMarkComposingSpanIfKilled(currentInputConnection)
            return
        }
        // §101 (D-139): a mismatching callback alone proves nothing - callbacks lag behind the IME's own
        // local state during fast typing (a commit's echoes can arrive after the next token has already
        // started composing) and some editors report a batch edit's transient intermediate states as their
        // own updates (observed live: the reclaim's deleteSurroundingText() step echoed separately by the
        // Gemini search field). Treating any such stale echo of our own edit as an external caret move
        // wiped the live token and re-triggered reclaimWordAtCaret()'s identical-race rebuild, forming the
        // reported multi-second jitter loop (traced end-to-end from four real device logs, see spec
        // §99-§101). Synchronous InputConnection reads, unlike callbacks, are answered only after every
        // previously-sent mutation has been applied - so read the editor's true current selection now and
        // let reality decide: truth at the expected caret means this callback was a stale echo of our own
        // edit (ignore it, newer state is already correct); truth elsewhere means a genuinely external
        // change that must reset the composing state exactly as before. The extra IPC read only ever
        // happens for mismatching callbacks - the in-sync common case above stays read-free.
        // An in-order echo of a caret one of our own edits produced, on an editor that never skipped an
        // own echo, is such a stale echo by construction - no ground-truth read needed (ExpectedCaretLedger).
        if (echoMatchesOwnEdit) {
            diag("AdaptKeyJitter", "onUpdateSelection: STALE ECHO of own edit (ledger, expected=$expected, reported=[$newSelStart,$newSelEnd]) - ignored without IPC")
            return
        }
        val ic = currentInputConnection ?: return
        // Only the selection is needed: a zero-width bounded read where supported, else the whole extract.
        val truth = readEditorSnapshot(ic, 0, 0)
        if (truth == null) {
            // No ground truth available (rare editor quirk) - same conservative do-nothing as the unknown-
            // anchor case above, for the same reason.
            diag("AdaptKeyJitter", "onUpdateSelection: mismatch (expected=$expected) but ground truth unavailable - ignored conservatively")
            return
        }
        val actualStart = truth.absoluteSelStart
        val actualEnd = truth.absoluteSelEnd
        if (SelectionTruth.isAtExpectedCaret(expected, actualStart, actualEnd)) {
            diag("AdaptKeyJitter", "onUpdateSelection: STALE ECHO of own edit (expected=$expected, reported=[$newSelStart,$newSelEnd]) - ignored")
            return
        }
        // D-139 (temporary diagnostic): this branch wipes the in-progress token - exactly what a
        // reported scramble/jitter would look like if it fires when it should not.
        diag("AdaptKeyJitter", "onUpdateSelection: EXTERNAL (expected=$expected, actual=[$actualStart,$actualEnd]) - finishing+clearing composing=\"$composing\"")
        ic.finishComposingText()
        clearComposing()
        // D-694: only here is it certain that someone else moved the caret; the callback also echoes our own commits. While a
        // finger drags the caret from word to word, this runs for every word on the way.
        casus.forget()
        pendingMergeChar = null
        resetWordEndShift()
        clearUndo()
        previousWord = null
        previousPreviousWord = null
        hyphenChain.clear()
        clearSuggestions()
        // D-421-followup: schedules the same debounced reclaim/chip-refresh the "composing already empty"
        // path below already uses for a fresh caret position - clearComposing() just above reset
        // reclaimPending to false, so without this, the immediate armShiftForNextWord(ic) call right after
        // renders the suggestion bar with reclaimPending still false and the position not yet reclaimed,
        // showing the chip a moment before the (until now, never actually scheduled) reclaim quietly
        // resolved it - reported directly, a flash on tapping from one already-composing word straight onto
        // another. Called *before* armShiftForNextWord(ic) so its own showSuggestions() call already sees
        // reclaimPending correctly set. Gated on a genuinely collapsed caret, mirroring the "composing
        // already empty" path's own identical guard - a real external selection is not a reclaim target.
        if (actualStart == actualEnd) {
            scheduleReclaimAndChipRefresh()
        }
        // D-406: this is the *other* place (besides reclaimWordAtCaret(), D-313) a caret can land on a
        // genuinely new position with no keystroke of its own - reached only while composing was still
        // active when the external move happened (reclaimWordAtCaret's own debounced path only ever fires
        // while composing is already empty). D-313 never covered this one - Shift was left exactly as it
        // was before the move, the same class of stale-state bug D-313 fixed for the other path.
        armShiftForNextWord(ic)
    }
    
    /**
     * D-492 (2026-10-30 paste shape): restores composing ownership in place when the editor has silently
     * killed the span the model still believes it owns. The captured repro: a paste into an ordinary
     * Chrome field, the debounced D-62 caret-move reclaim took the pasted word's trailing fragment, the
     * editor then reported `candidates=[-1,-1]` at an *unchanged, matching* caret (the early return above
     * kept the stale model - the text itself was still intact at the anchor, so a content-only check
     * would have passed too), and the next `setComposingText` - here the purely cosmetic
     * [composingPreviewRunnable] rewrite, 200 ms later - *inserted* at the caret instead of replacing:
     * "BesuchBesuch", committed outright by the EXTERNAL branch's finishComposingText().
     * 
     * All decision logic lives in the pure [ComposingSpanReMark.decide]. On its [ComposingSpanReMark.Decision.ReMark]
     * verdict this re-marks the verified absolute range via `setComposingRegion` - the same established
     * idiom reclaimSurroundingWord (D-182) and splitComposingAtCaretAndCommit's D-383 branch already use:
     * it never inserts or deletes a character, so it can neither duplicate nor lose text, and it is safe
     * even against a stale no-span report (re-marking the range a live span already covers is a no-op
     * re-assert). A [ComposingSpanReMark.Decision.Unverifiable] verdict changes nothing - the caller
     * (the cosmetic gate below) must then skip any *optional* composing-text write instead, since
     * re-sending composing text over a dead span inserts it. Nothing here ever tears the token down:
     * a mismatching/external change keeps flowing through the unchanged EXTERNAL branch above (spec
     * invariant 2 - the remote span report is never allowed to decide destructively).
     * 
     * @return true when a subsequent replacing `setComposingText` is safe (span live, or restored here);
     *   false when the situation is unverifiable and optional writes must be skipped.
     */
    private fun reMarkComposingSpanIfKilled(ic: InputConnection?): Boolean {
        if (ic == null) {
            return false
        }
        // The window exactly covers the token when the caret sits at the expected edit point - the only
        // case the decider can verify; any other caret is Unverifiable whatever the window size.
        val extracted = if (composing.isNotEmpty() && composingAnchor >= 0 && !lastEchoComposingSpanPresent) {
            readEditorSnapshot(ic, composingCursor, composing.length - composingCursor)
        } else {
            null
        }
        val decision = ComposingSpanReMark.decide(
            composing = composing,
            composingAnchor = composingAnchor,
            expectedCaret = composingAnchor + composingCursor,
            lastEchoSpanPresent = lastEchoComposingSpanPresent,
            extractedStartOffset = extracted?.startOffset ?: 0,
            extractedText = extracted?.text ?: "",
            extractedSelStart = extracted?.rawSelStart ?: 0,
            extractedSelEnd = extracted?.rawSelEnd ?: 0
        )
        return when (decision) {
            is ComposingSpanReMark.Decision.NothingToDo -> true
            is ComposingSpanReMark.Decision.Unverifiable -> {
                diag(
                    "AdaptKeyJitter",
                    "reMarkComposingSpanIfKilled: no-span echo not verifiable against ground truth " +
                        "(composing=\"$composing\" anchor=$composingAnchor) - conservative skip"
                )
                false
            }
            is ComposingSpanReMark.Decision.ReMark -> {
                diag(
                    "AdaptKeyJitter",
                    "reMarkComposingSpanIfKilled: editor reported no span while \"$composing\" is intact " +
                        "at anchor=$composingAnchor - re-marking [${decision.start},${decision.end})"
                )
                ic.setComposingRegion(decision.start, decision.end)
                lastEchoComposingSpanPresent = true
                true
            }
        }
    }
    
    /**
     * §58: reclaims the word the caret currently touches (D-62), purely from a caret move rather than a
     * keystroke - mirrors the reclaim-then-render sequence [handleKey]'s `CHAR` branch runs when a new token
     * starts mid-word, minus inserting a character (nothing was typed). A no-op when the caret touches no
     * word ([WordExtent.reclaim], via [reclaimSurroundingWord], finds nothing on either side) - batched for
     * the same D-87 reason: [reclaimSurroundingWord]'s own `deleteSurroundingText()` must not reach the app
     * as a standalone edit, or its callback can arrive after `composing` has already advanced and wipe what
     * this very call just built.
     * 
     * D-313: also re-derives the Shift-armed state for wherever the caret actually landed, via
     * [armShiftForNextWord] - before this, a tap into an already-typed word (e.g. to swap one letter) left
     * whatever Shift state happened to be active from *before* the tap untouched, so a field/sentence-start
     * auto-capital armed earlier in the field could stay stuck active deep inside an unrelated word, silently
     * uppercasing the next character typed there. [armShiftForNextWord] already does exactly the right
     * thing for this - re-reading [sentenceStartBefore] fresh from the real caret position - it was simply
     * never called from this, the other place besides a delimiter-driven word boundary that a caret can end
     * up needing a freshly-derived Shift state. Read before [reclaimSurroundingWord] runs, while the caret is
     * still exactly where the user tapped - the reclaim below only re-marks existing text as composing, it
     * does not move anything, so the ordering does not matter for correctness, but reads more naturally this
     * way (derive Shift for the position first, then act on it).
     */
    /**
     * D-421: schedules both the reactive D-62 reclaim itself and the manual chip's own visibility refresh,
     * debounced identically - extracted so [onUpdateSelection] and [onStartInputView]'s own initial-focus
     * reclaim (see that function's own D-421 note) share one single scheduling point rather than two
     * independently-maintained copies of the same two `postDelayed` calls.
     * 
     * D-351: the composing-region reclaim itself is skipped in a field where it is suppressed (Gemini); the
     * chip's own refresh is scheduled unconditionally regardless - see [reclaimEnabledRunnable]'s own KDoc
     * for why. [reclaimPending] is set only in the non-suppressed branch, matching that same distinction -
     * see its own field KDoc. D-455: a suppressed field still gets its own debounced
     * [rearmShiftForCaretMoveRunnable] instead - Shift/Caps must still be re-derived fresh for the new caret
     * position even though the composing-region reclaim itself stays suppressed there.
     * 
     * D-492 (2026-10-28): login-relevant fields (`reclaimSuppressedForFieldKind`) route into that same
     * Shift-only branch - the composing-region reclaim must never take ownership of externally written text
     * there (the system credential manager's autofill fill above all; see the field's own KDoc), while the
     * Shift re-derivation keeps happening exactly as D-455 requires.
     * 
     * D-36-followup: a no-op while [reclaimChipRefreshSuppressedUntil] is still in the future -
     * [openClipboardPeek] arms a short window there right before its own `finalizeAndCommit()` call, whose
     * `commitText()` generates an asynchronous `onUpdateSelection` echo (composing already empty by the time
     * it lands, exactly [suppressNextReclaimSpaceReset]'s own D-123 precedent) that would otherwise reach
     * this method and, ~[RECLAIM_DEBOUNCE_MS] later, silently wipe the clipboard chips that call just set -
     * reported directly ("kurz angezeigt, verschwinden aber sofort wieder"). A single-consume flag like
     * [suppressNextReclaimSpaceReset] was considered and rejected here: unlike an ordinary suggestion tap,
     * whether this particular `commitText("")` actually produces an echo at all depends on the target editor
     * (composing may already have been empty with nothing to commit), so a flag that is only ever cleared by
     * the echo it is waiting for could otherwise stay wrongly armed and swallow the next genuine caret move
     * indefinitely. A short, self-expiring time window degrades safely either way.
     * 
     * D-401-followup: also a no-op for as long as [cursorControlSessionActive] is true - the user's own
     * explicit call, reported directly ("verwirrt und macht die Sache nicht schneller und kann auch dazu
     * führen, dass ungewollt Wörter verstümmelt werden"). The gesture already leaves composing state
     * untouched by design (its own class KDoc), but this reactive reclaim is a *second*, independent path
     * that would otherwise still fire on every intermediate caret position the gesture passes through - the
     * exact same "many intermediate positions in quick succession" shape [reclaimWordAtCaretRunnable] was
     * already found to corrupt/stall for a cursor-handle drag (D-347/D-350's own Gemini finding), just from
     * a different trigger this time. [onCursorControlEnded] resyncs the suggestion bar itself once the
     * gesture ends; a genuinely still-relevant reclaim is picked up again from the very next ordinary caret
     * move or keystroke after that, same as it always would be.
     */
    private fun scheduleReclaimAndChipRefresh() {
        if (cursorControlSessionActive || SystemClock.uptimeMillis() < reclaimChipRefreshSuppressedUntil) {
            return
        }
        if (!reclaimOnCaretMoveSuppressed && !reclaimSuppressedForFieldKind) {
            reclaimPending = true
            handler.removeCallbacks(reclaimWordAtCaretRunnable)
            handler.postDelayed(reclaimWordAtCaretRunnable, RECLAIM_DEBOUNCE_MS)
        } else {
            handler.removeCallbacks(rearmShiftForCaretMoveRunnable)
            handler.postDelayed(rearmShiftForCaretMoveRunnable, RECLAIM_DEBOUNCE_MS)
        }
        // D-414-followup: scheduled unconditionally - see reclaimEnabledRunnable's own KDoc for why the
        // chip's visibility must not share the reclaim runnable's own suppression gate above.
        handler.removeCallbacks(reclaimEnabledRunnable)
        handler.postDelayed(reclaimEnabledRunnable, RECLAIM_DEBOUNCE_MS)
    }
    
    /**
     * D-699: derives Shift for a new selection as if the selected text were gone and the caret stood at its start, since the
     * next letter replaces it. Debounced like a caret move, because a handle drag reports many positions. Only called when
     * the start changed: dragging the other end keeps the position, and with it a Shift the user pressed for it.
     *
     * A selection is never reclaimed into the composing token, so a reclaim still waiting for the caret position before it is
     * dropped. The one-shot guards belong to that older position too. The cursor-control gesture always ends with a
     * collapsed caret and needs nothing here.
     */
    private fun scheduleShiftForSelection() {
        if (cursorControlSessionActive) {
            return
        }
        handler.removeCallbacks(reclaimWordAtCaretRunnable)
        reclaimPending = false
        shiftSetByManualPress = false
        shiftArmedByDelete = false
        shiftPreservedAfterOpener = false
        selectionShiftPending = true
        handler.removeCallbacks(rearmShiftForCaretMoveRunnable)
        handler.postDelayed(rearmShiftForCaretMoveRunnable, RECLAIM_DEBOUNCE_MS)
    }
    
    /** D-699: drops a derivation [scheduleShiftForSelection] still has waiting, if any. */
    private fun cancelShiftForSelection() {
        if (selectionShiftPending) {
            selectionShiftPending = false
            handler.removeCallbacks(rearmShiftForCaretMoveRunnable)
        }
    }
    
    /** D-699: runs a derivation [scheduleShiftForSelection] still has waiting now, for a key faster than the debounce. */
    private fun settleShiftForSelection() {
        if (selectionShiftPending) {
            cancelShiftForSelection()
            rearmShiftForCaretMoveWhenReclaimSuppressed()
        }
    }
    
    /**
     * D-455: the Shift/Caps re-derivation core shared between [reclaimWordAtCaret] (the composing-region
     * reclaim, every ordinary field) and [rearmShiftForCaretMoveWhenReclaimSuppressed] (Shift only, the
     * `reclaimOnCaretMoveSuppressed` fields where the composing-region reclaim itself must stay suppressed)
     * - both callers already read+consume [shiftPreservedAfterOpener] and check [composing]'s own emptiness
     * themselves before calling this, and already run inside their own `ic.beginBatchEdit()`.
     */
    private fun rearmShiftForCaretMove(ic: InputConnection, preserveShiftAfterOpener: Boolean) {
        captureTokenContext(ic)
        resetWordEndShift()
        // D-335: when a backspace just deleted an uppercase character (applyShiftAfterDelete armed Shift
        // and set shiftArmedByDelete), skip the fresh sentence-start derivation here - it would
        // overwrite the delete-derived Shift state with whatever sentenceStartBefore() reports for the
        // caret's current position, which is not a sentence start in the common case (the cursor sits
        // where the just-deleted capital was), un-arming Shift and lowercasing the user's very next
        // keystroke. The flag is consumed here so a subsequent genuine tap-into-word reclaim still
        // re-derives Shift normally (D-313's own purpose).
        if (shiftArmedByDelete) {
            shiftArmedByDelete = false
            // D-491 follow-up (review D-496, §515): this branch can win the very derivation the manual-press
            // guard was armed for - backspace undoes an uppercase, then a manual Shift press lands inside
            // the same ~100 ms reclaim window (both flags set). The guard must be consumed here too:
            // left set, it would survive past the one derivation it belonged to and silently skip the
            // NEXT genuine, different-position re-derivation - the exact bug class D-491 fixed, one step
            // later.
            shiftSetByManualPress = false
        } else if (shiftSetByManualPress) {
            // D-491: a manual Shift press made after this re-derivation was scheduled - the press itself is
            // the strictly newer evidence about this same position, so skip the derivation exactly once
            // rather than overwrite the pressed state (arm or deliberate disarm alike). Consumed here, so a
            // later genuine caret move re-derives normally; see the flag's own KDoc for the full mechanism
            // and the confirming device log.
            shiftSetByManualPress = false
            diag("AdaptKeyJitter", "rearmShiftForCaretMove: skipped - manual Shift press guard (D-491)")
        } else if (!tokenShiftLiveArmed && !preserveShiftAfterOpener) {
            // D-373-followup (v2) / D-378-followup (v2): captureTokenContext() just above may have
            // already live-armed Shift for the D-373 hyphen-propagation case (tokenShiftLiveArmed), or
            // the most recent commit may have been a D-378 opener whose whole point was leaving Shift
            // untouched (preserveShiftAfterOpener) - re-deriving here (D-313's own reactive purpose, for
            // a caret landing on an existing word) would silently overwrite either back to the generic
            // "not a sentence start" answer, exactly mirroring the shiftArmedByDelete protection right
            // above for the delete-driven case. Root-caused from two real device logs: the debounced D-62
            // reclaim fires here ~100ms after the hyphen/opener commits (composing is empty there too),
            // so this was clobbering both every time.
            armShiftForNextWord(ic)
        }
    }
    
    /**
     * D-677, D-729: whether the caret stands right behind an inserted text snippet or behind code. Its last word is not taken up again
     * there, or the next space would correct and learn it. A letter typed right behind it does continue the word.
     */
    private fun isBehindFinishedText(ic: InputConnection): Boolean {
        return finishedText.isNotEmpty() && ic.getTextBeforeCursor(finishedText.length, 0)?.toString() == finishedText
    }
    
    /**
     * D-455: in a `reclaimOnCaretMoveSuppressed` field (Gemini), [scheduleReclaimAndChipRefresh] never
     * schedules the ordinary [reclaimWordAtCaretRunnable] - the composing-region reclaim (WordExtent-based,
     * mutates the document's own composing span) must stay suppressed there (D-351: the cursor-handle-drag
     * case). But a caret move into a genuinely new position must still re-derive Shift fresh regardless
     * (D-313/D-406's own "every newly-reached position gets Shift re-derived" principle), which used to only
     * ever happen as a side effect of the now-suppressed reclaim itself. Runs exactly [reclaimWordAtCaret]'s
     * own Shift-only half ([rearmShiftForCaretMove]) - never [reclaimSurroundingWord]/[updateComposing].
     *
     * D-699: also serves a selection in every field, see [scheduleShiftForSelection].
     */
    private fun rearmShiftForCaretMoveWhenReclaimSuppressed() {
        selectionShiftPending = false
        val ic = currentInputConnection ?: return
        val preserveShiftAfterOpener = shiftPreservedAfterOpener
        shiftPreservedAfterOpener = false
        if (composing.isNotEmpty()) {
            return
        }
        ic.beginBatchEdit()
        try {
            rearmShiftForCaretMove(ic, preserveShiftAfterOpener)
        } finally {
            ic.endBatchEdit()
        }
    }
    
    private fun reclaimWordAtCaret(fromDoubleShift: Boolean = false) {
        val ic = currentInputConnection ?: return
        // D-421: this position's own automatic reclaim (if one was scheduled at all - see
        // scheduleReclaimAndChipRefresh()) is no longer pending the moment this function actually runs,
        // successfully or not - see reclaimPending's own field KDoc for why reclaimPossible() needs this.
        reclaimPending = false
        // D-378-followup (v2): captured into a local and cleared unconditionally here, before the
        // composing.isNotEmpty() early-return right below can skip past it - otherwise a stale true would
        // survive (never consumed) whenever the user starts typing before this debounced call fires at all,
        // wrongly protecting some later, unrelated re-derivation this function would otherwise correctly do.
        val preserveShiftAfterOpener = shiftPreservedAfterOpener
        shiftPreservedAfterOpener = false
        // D-492 (2026-10-28): defensive second gate at the mutation site itself, not only at the scheduling
        // point - a login-relevant field's composing-region reclaim must never run, no matter how this call
        // was reached (scheduleReclaimAndChipRefresh() already routes such fields into the Shift-only rearm
        // branch). AdaptKey must not take composing ownership of a credential the system password manager
        // just filled - see reclaimSuppressedForFieldKind's own KDoc for the full mechanism.
        if (reclaimSuppressedForFieldKind) {
            return
        }
        // D-699: the text on both sides of a selection is not one word, and the composing token cannot represent the gap.
        if (!selectionCollapsed) {
            return
        }
        // D-347/D-350: this call is now debounced (see reclaimWordAtCaretRunnable) - by the time it actually
        // fires, a keystroke may already have started a real composing token in the meantime, which this
        // function must not append reclaimed text onto.
        if (composing.isNotEmpty()) {
            return
        }
        ic.beginBatchEdit()
        try {
            rearmShiftForCaretMove(ic, preserveShiftAfterOpener)
            // D-123 / D-416: skip the reset exactly once when this call is only the echo of a
            // suggestion-bar tap's own commit, not a genuine subsequent caret move - otherwise D-29's
            // space-eating flag never survives to see the very keystroke it is meant to react to. (Before
            // D-416 this guard was shared with a second, punctuation-auto-space concern, removed since there
            // is no longer a comparable physical commit to echo for that case.)
            if (suppressNextReclaimSpaceReset) {
                suppressNextReclaimSpaceReset = false
            } else {
                pendingSuggestionSpace = false
            }
            // The usual post-commit case: the caret is exactly where our own commit put it, confirmed by
            // its echo, nothing was written since, and the commit already knew no word touches that caret
            // - the reclaim would be a no-op, so take its result without the editor read.
            val ownNoOpCaret = caretLedger.settledNoOpCaret(editorIpc.mutations)
            if (ownNoOpCaret >= 0 && selectionCollapsed && liveSelectionEnd == ownNoOpCaret) {
                composingAnchor = ownNoOpCaret
                diag("AdaptKeyJitter", "reclaimWordAtCaret: caret $ownNoOpCaret is our own commit's, nothing to reclaim - read skipped")
            } else {
                // D-670: a genuine external caret move breaks the double-space window - the gesture's
                // two Spaces must be consecutive keystrokes at one position. Our own commit's echo
                // never reaches this branch (the ledger's own-commit early-out above takes it), so a
                // fast second Space after an ordinary word commit still finds the window armed. The
                // first device round had this break in onUpdateSelection instead, where our own echo
                // is indistinguishable from an external move - it zeroed the window on every commit
                // and killed every double-space pair (log-confirmed: 183 ms between the presses, the
                // second fell through as ordinary).
                lastSpaceWriteTime = 0L
                if (fromDoubleShift || !isBehindFinishedText(ic)) {
                    reclaimSurroundingWord(ic, tap = null)
                }
            }
            if (composing.isEmpty()) {
                return
            }
            updateComposing(ic)
        } finally {
            ic.endBatchEdit()
        }
        refreshSuggestions()
        // D-647: the reclaim-case tip arms at the first successful retroactive reclaim - a committed
        // word is back in composing, whatever path did it (manual chip, reactive caret-move reclaim,
        // backspace). Armed after the reclaim's own refresh, never over the action moment itself
        // (the D-619 discipline). The double-shift's own internal reclaim passes fromDoubleShift and
        // skips this: that action continues into the case change, whose tip owns the arming, and the
        // Nutzer-Vorgabe suppression (demonstration replaces the lesson) lives in
        // maybeArmReclaimCaseTip.
        if (!fromDoubleShift) {
            maybeArmReclaimCaseTip()
        }
    }
    
    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        // D-324 (temporary diagnostic): every call logged with a timestamp, matched against onStartInput's
        // own D-324 log line by t= to see whether the two ever fall out of the 1:1 pairing this function's
        // own showClipboardChipIfAvailable()/showCredentialSuggestions() call below implicitly assumes -
        // remove once D-324 is closed.
        diag(
            "AdaptKey",
            "onStartInputView: package=${info?.packageName} restarting=$restarting t=${SystemClock.uptimeMillis()}"
        )
        // D-161/D-250: see windowInsetsRecheckRunnable's own comment - cancel any still-pending check from a
        // previous, faster field/app switch before scheduling this one, so only the most recent survives, and
        // reset the attempt counter so this field/app switch gets its own full run of retries.
        handler.removeCallbacks(windowInsetsRecheckRunnable)
        windowInsetsRecheckAttempt = 0
        handler.postDelayed(windowInsetsRecheckRunnable, WINDOW_INSETS_RECHECK_DELAY_MS)
        // Pick up any changes made in the settings screen since the keyboard was last shown.
        settings = SettingsStore.load(this)
        // applySettings() already ends with applyActiveLanguageToView().
        applySettings()
        // D-686: the dictation hand-off's return moment - the voice IME finished and the system handed
        // the field back to us. The session flag converts the return into the one-time tip's arming
        // (the demonstration is the lesson, the D-620 discipline); the toast case never set it, so it
        // arms nothing. Only a fresh field start (not an in-field restart) is a genuine return.
        if (!restarting && dictationHandoffJustHappened) {
            dictationHandoffJustHappened = false
            maybeArmFeatureTip(FeatureTipId.DICTATION, getString(R.string.d686_tip_dictation_chip))
        }
        // Refresh caches made stale by the settings editors (e.g. the blacklist) before typing starts.
        if (::stores.isInitialized) {
            val warm = stores.values.toList()
            expensiveSuggestionExecutor.execute { warm.forEach { runCatching { it.warmCaches() } } }
        }
        // D-143: same defensive re-push, in case the view was (re)created after onStartInput already
        // computed this field's urlMode.
        keyboardView?.urlMode = urlMode
        // D-03: label the space bar with the current input language.
        updateSpaceLabel()
        // D-596: the one-shot green confirmation after a language-pack install, now that the fresh
        // field focus has (re)computed the marker itself.
        maybeFlashSpaceInstalled()
        // Pick up an offset model seeded by the calibration screen (K-01). Safe on a fresh field (not a
        // restart): the live model was persisted on the previous onFinishInput, so storage is current.
        if (!restarting) {
            reloadOffsetModel()
        }
        // D-126: applySettings() above already calls reconcileLlmModel() (it must also re-check on an
        // ordinary settings-screen change while the service stays resident, not only per field focus).
        currentInputConnection?.let { armShiftForNextWord(it) }
        // D-36-followup: refreshed on every fresh field, independently of showedSpecialInitialChip below -
        // the peek button lives in its own square, not the suggestion-bar slot the special initial chips
        // compete for, and stays relevant even while one of those is showing.
        updateClipboardPeekAvailability()
        // D-142: a recognised login field shows its own credential suggestions immediately, even before
        // anything is typed (the user's usual identifiers, most-used first) - takes priority over the
        // generic D-36 paste chip below, which would otherwise compete for the same bar slot.
        // D-401-followup: both skipped entirely while the cursor-control gesture is active - this device-
        // confirmed real: onStartInputView can fire *mid-gesture* in a multi-field editor (Google Keep's
        // Title/Body are separate fields; the gesture's own line movement briefly focused one, then the
        // other), and either call would silently overwrite the gesture's own checkmark/hint bar content with
        // a credential list or the clipboard paste chip - the exact "clipboard chips keep reappearing, the
        // checkmark never stays" symptom reported on a real device. Neither special chip is worth showing
        // over the gesture's own content regardless - see showCursorControlHint()'s own KDoc for why.
        val showedSpecialInitialChip = if (cursorControlSessionActive) {
            true
        } else if (loginFieldKind == LoginFieldKind.USERNAME || loginFieldKind == LoginFieldKind.EMAIL) {
            showCredentialSuggestions()
            true
        } else {
            // D-36: offer a direct-paste chip when the field opens and the clipboard holds text.
            showClipboardChipIfAvailable()
        }
        // D-421: a fresh field's own INITIAL caret position is delivered via EditorInfo only (D-152's own
        // note in onStartInput above) - never guaranteed through a subsequent onUpdateSelection callback. A
        // word already touching the caret the very first time a field is focused (e.g. tapping directly into
        // existing text, which brings up the keyboard right where tapped) was previously never reclaimed
        // until the caret moved a second time - onUpdateSelection's own reactive path was simply never
        // reached for this first position at all. Reuses scheduleReclaimAndChipRefresh() - the exact same
        // debounced scheduling the reactive path uses, not a second, differently-timed reclaim mechanism -
        // for consistency with D-347/D-350's own debounce discipline, even though a single call here (not a
        // rapid drag) would not strictly need one.
        // D-421-followup: gated on !showedSpecialInitialChip - reported as a regression, the credential list
        // and the clipboard chip (both built directly against suggestionBar, bypassing the ordinary
        // showSuggestions()/controller pipeline entirely, D-142's own KDoc) were being silently wiped back to
        // an empty bar ~100ms later by this call's own debounced reclaimEnabledRunnable, which always
        // re-renders through that ordinary pipeline and has no idea either special chip was ever there. A
        // field with one of them already showing has nothing left for the reclaim/chip-refresh to usefully
        // add - and a genuinely empty field (the only case reclaim could matter for) never has a special chip
        // to protect in the first place, so nothing is lost by skipping.
        if (!showedSpecialInitialChip && info != null && info.initialSelStart >= 0 && info.initialSelStart == info.initialSelEnd) {
            scheduleReclaimAndChipRefresh()
        }
        extraRowMenu?.dismiss()
        // §48: never carry an open extra row over into a fresh keyboard presentation - with the D-669
        // pinning exception: an incognito-effective field KEEPS the row open (the mode's toggle is its
        // only off-switch, so the pressed indicator must stay reachable; a flagged field's row
        // auto-opens here), everything else closes exactly as before.
        if (incognitoEffective) {
            extraRow?.open()
        } else {
            extraRow?.closeImmediately()
        }
        // D-554: the number row rides the extra row's whole lifecycle - the swipe-open reveal closes
        // with the row here too (plan decision §7.1: a fresh field closes the swipe-open pair), so the
        // invariant "revealed ⇒ extra row open" holds across field changes as well.
        keyboardView?.numberRowRevealed = false
        // D-713: the login and web address switches show up in the suggestion bar's row, so the extra row stays closed for them.
        showFieldModeButtons()
        // D-142: an uncertain signal only points at the button, the user decides.
        if (weakSignalKind != LoginFieldKind.NONE) {
            credentialModeButton?.flash()
        }
        showProofreadButton()
        // D-135: never carry a previous field's autofill suggestions over into a fresh one - a new
        // onCreateInlineSuggestionsRequest()/onInlineSuggestionsResponse() round-trip supplies fresh ones
        // (or none) for whatever field is now focused.
        resetInlineSuggestions()
        if (proofreading != null) {
            // D-673: the same field again, e.g. after the keyboard was hidden; the panel is still open.
            layOutForProofreading()
        }
    }
    
    /**
     * D-135: builds the request declaring how AdaptKey wants Autofill inline suggestions presented -
     * called by the platform (API 30+ only; never invoked at all on older devices) whenever the focused
     * field is autofill-relevant. One shared [InlinePresentationSpec] sized to the ordinary suggestion
     * bar's own height, with the standard [UiVersions] v1 style so the active autofill service renders a
     * suggestion compatible with what most services already expect.
     * 
     * D-326: only actually requests anything for a field P-01 already classifies as a real credential field
     * ([LoginFieldKind.USERNAME]/[LoginFieldKind.EMAIL]/[LoginFieldKind.PASSWORD]) - a real device log traced
     * an active autofill service answering for an entirely ordinary field (Signal's message compose box,
     * `loginFieldKind == NONE`) with a genuinely unstable response, repeatedly evicting a V-01 clipboard chip
     * (D-324/D-325). Since [loginFieldKind] is already known synchronously by the time this is called (set in
     * `onStartInput()`, well before any Autofill round-trip could ever begin), declining outright for an
     * ordinary field is both simpler and stronger than D-325's own debounce: no request is ever sent, so
     * [onInlineSuggestionsResponse] is never even invoked for that field, and the ordinary suggestion bar
     * (including a clipboard chip) can be shown immediately with no risk of a later eviction at all - nothing
     * to debounce against in the first place. Returning `null` is the platform's own documented way to decline
     * inline suggestions for the current field entirely.
     */
    @RequiresApi(Build.VERSION_CODES.R)
    override fun onCreateInlineSuggestionsRequest(uiExtras: Bundle): InlineSuggestionsRequest? {
        if (loginFieldKind == LoginFieldKind.NONE) {
            return null
        }
        val barHeight = (SUGGESTION_BAR_HEIGHT_DP * resources.displayMetrics.density).toInt()
        val style = UiVersions.newStylesBuilder()
            .addStyle(InlineSuggestionUi.newStyleBuilder().build())
            .build()
        val spec = InlinePresentationSpec.Builder(
            Size(0, 0),
            Size(resources.displayMetrics.widthPixels, barHeight)
        ).setStyle(style).build()
        return InlineSuggestionsRequest.Builder(listOf(spec))
            .setMaxSuggestionCount(INLINE_SUGGESTION_MAX_COUNT)
            .build()
    }
    
    /**
     * D-135: receives the autofill service's actual suggestions (a saved username/email or password,
     * depending on the focused field) - each one is an opaque view the platform itself renders
     * ([InlineSuggestion.inflate]); AdaptKey never sees the underlying credential text, only places the
     * inflated views once ready. Shown in [inlineSuggestionsBar] instead of the ordinary suggestion bar for
     * as long as at least one is present; reverts to the ordinary bar once cleared (a fresh, empty response,
     * or the field changing via [resetInlineSuggestions]).
     * 
     * D-325: taking over the slot is debounced by [INLINE_SUGGESTIONS_DEBOUNCE_MS] rather than immediate - a
     * real device log (Signal's message-compose field, some active autofill service on that device) showed a
     * genuinely unstable responder: a non-empty response immediately followed, within a couple hundred
     * milliseconds, by an empty one, then another non-empty one, repeating for several seconds - each
     * non-empty response hid [suggestionRow] (evicting e.g. a V-01 clipboard chip) only for the very next
     * empty one to restore it, over and over, read by the user as the whole row visibly flickering. AdaptKey
     * cannot inspect what an inline suggestion actually renders ([InlineSuggestion.inflate] delivers an opaque,
     * remotely-drawn [View] by design - a deliberate privacy boundary, not something this app can see into),
     * so "was this suggestion actually worth showing" is not answerable directly; *stability* is the
     * closest available proxy, and directly targets what the log actually showed. [inlineSuggestionsGeneration]
     * is bumped on every call (empty or not); the delayed commit below only takes effect if nothing has bumped
     * it again by the time it fires - a newer call arriving first (superseding this response, empty or not)
     * makes the check below a no-op, naturally cancelling the pending takeover without needing a tracked
     * [Runnable] reference to remove. A genuinely stable, real suggestion (the ordinary login-field case this
     * mechanism exists for) is delayed by only [INLINE_SUGGESTIONS_DEBOUNCE_MS] before still winning, same as
     * before.
     * 
     * @return true only when at least one suggestion is being shown - false (nothing to display) when the
     *         response is empty, per the API contract
     */
    @RequiresApi(Build.VERSION_CODES.R)
    override fun onInlineSuggestionsResponse(response: InlineSuggestionsResponse): Boolean {
        val bar = inlineSuggestionsBar ?: return false
        val myGeneration = ++inlineSuggestionsGeneration
        bar.clearSuggestions()
        val suggestions = response.inlineSuggestions
        if (suggestions.isEmpty()) {
            bar.visibility = View.GONE
            suggestionRow?.visibility = View.VISIBLE
            suggestionBar?.visibility = View.VISIBLE
            return false
        }
        val barHeight = (SUGGESTION_BAR_HEIGHT_DP * resources.displayMetrics.density).toInt()
        val size = Size(INLINE_SUGGESTION_WIDTH_DP.dpToPx(), barHeight)
        for (suggestion in suggestions.take(INLINE_SUGGESTION_MAX_COUNT)) {
            suggestion.inflate(this, size, mainExecutor) { view ->
                // D-325: a stale, already-superseded response's own late-arriving inflate must not add its
                // view into a bar a newer response has already cleared/is building its own content into.
                if (view == null || myGeneration != inlineSuggestionsGeneration) {
                    return@inflate
                }
                bar.addSuggestion(view)
            }
        }
        handler.postDelayed({
            if (myGeneration == inlineSuggestionsGeneration) {
                diag("AdaptKey", "onInlineSuggestionsResponse: response stable after ${INLINE_SUGGESTIONS_DEBOUNCE_MS}ms - taking over the slot")
                bar.visibility = View.VISIBLE
                // D-323: suggestionRow (the whole ordinary-bar row, a fixed-height sibling of this bar in
                // inputRoot) never collapsed on its own just because suggestionBar inside it went GONE - it
                // must be hidden explicitly, or its own reserved height stacks on top of this bar's as a
                // second, empty row.
                suggestionRow?.visibility = View.GONE
                suggestionBar?.visibility = View.GONE
            }
        }, INLINE_SUGGESTIONS_DEBOUNCE_MS)
        return true
    }
    
    /** D-135: converts a dp value to pixels, for the inline-suggestion inflate size. */
    private fun Int.dpToPx(): Int {
        return (this * resources.displayMetrics.density).toInt()
    }
    
    /**
     * D-135: clears any inline suggestions and restores the ordinary suggestion bar. D-325: also bumps
     * [inlineSuggestionsGeneration], so a still-pending debounced takeover from the *previous* field can
     * never fire after the field has already changed underneath it.
     */
    private fun resetInlineSuggestions() {
        inlineSuggestionsGeneration++
        inlineSuggestionsBar?.clearSuggestions()
        inlineSuggestionsBar?.visibility = View.GONE
        suggestionRow?.visibility = View.VISIBLE
        suggestionBar?.visibility = View.VISIBLE
    }
    
    /**
     * D-36 / D-266 / D-36-followup: the shared clipboard-chip builder behind both [showClipboardChipIfAvailable]
     * (the field-open case) and [openClipboardPeek] (the D-36-followup mid-text case) - a direct-paste chip,
     * plus "Erste Zeile" (the clipboard's first line) and "Erster Code" (the first plausible "code" token,
     * [ClipboardExtraction.firstCode]) whenever their own extraction actually differs from the full clipboard
     * text, so a single-line/single-token clipboard does not grow redundant duplicate chips of the main one.
     * Sensitive content (e.g. a password) is masked in every chip's preview. §40: null once the clip is older
     * than [ClipboardPreview.MAX_AGE_MS] - a long-forgotten clipboard entry should not keep resurfacing.
     * 
     * @return the chips to show, or null when there is nothing fresh/readable to offer
     */
    private fun buildClipboardChips(): List<SuggestionController.DisplayItem>? {
        val snapshot = resolveClipboardSnapshot(readableClip())
        clipboardSnapshotGeneration++
        clipboardSnapshot = snapshot
        return snapshot.freshChips(System.currentTimeMillis())
    }
    
    /**
     * The resolved clipboard chips and the clip's timestamp, so the freshness re-check at caret settles
     * needs no clipboard IPC. Refreshed synchronously wherever chips are about to be shown, and in the
     * background whenever the clip changes.
     */
    private class ClipboardSnapshot(val timestamp: Long, val chips: List<SuggestionController.DisplayItem>?) {
        fun freshChips(now: Long): List<SuggestionController.DisplayItem>? =
            chips?.takeIf { ClipboardPreview.isFresh(timestamp, now) }
    }
    
    private var clipboardSnapshot: ClipboardSnapshot? = null
    private var clipboardSnapshotGeneration = 0
    private val clipboardExecutor = Executors.newSingleThreadExecutor()
    
    /**
     * The clipboard has changed: adopts the new clip for the chips and, D-676, for the history. What may be read and remembered is decided
     * by the field that is focused now, not by the one focused when the clip has been read.
     */
    private fun refreshClipboardSnapshotAsync() {
        val generation = ++clipboardSnapshotGeneration
        val field = clipboardField()
        if (!ClipboardCapturePolicy.mayRead(field)) {
            clipboardSnapshot = ClipboardSnapshot(0L, null)
            clipboardPeekAvailable = false
            return
        }
        val mayCapture = clipboardHistory.isEnabled && ClipboardCapturePolicy.mayCapture(field)
        clipboardExecutor.execute {
            val clip = runCatching { primaryClip() }.getOrNull()
            if (mayCapture && clip != null) {
                runCatching { capturableText(clip) }.getOrNull()?.let { text -> handler.post { rememberClip(text) } }
            }
            val snapshot = runCatching { resolveClipboardSnapshot(clip) }.getOrNull() ?: return@execute
            handler.post {
                if (generation == clipboardSnapshotGeneration) {
                    clipboardSnapshot = snapshot
                    clipboardPeekAvailable = snapshot.freshChips(System.currentTimeMillis()) != null
                }
            }
        }
    }
    
    private fun clipboardField() = ClipboardCapturePolicy.Field(isFieldActive, isPasswordField, incognitoEffective, incognitoSessionOn)
    
    private fun primaryClip(): ClipData? = clipboardManager?.takeIf { it.hasPrimaryClip() }?.primaryClip
    
    /** D-676: the current clip, or null in a password field, where the clipboard is not read at all. */
    private fun readableClip(): ClipData? = if (ClipboardCapturePolicy.mayRead(clipboardField())) primaryClip() else null
    
    /** D-676: the text of [clip] as the clipboard history would remember it, or null if it must not. */
    private fun capturableText(clip: ClipData): String? {
        val item = clip.takeIf { it.itemCount > 0 }?.getItemAt(0) ?: return null
        val isReference = item.uri != null || item.intent != null
        val text = if (isReference) null else item.coerceToText(this)
        val facts = ClipboardCapturePolicy.Clip(isTextMimeType(clip), isReference, isSensitiveClip(clip))
        return text?.takeIf { ClipboardCapturePolicy.accepts(facts, it) }?.toString()
    }
    
    /** Turns the clip into chips (possibly a file read) - callable from any thread. */
    private fun resolveClipboardSnapshot(clip: ClipData?): ClipboardSnapshot {
        clip ?: return ClipboardSnapshot(0L, null)
        if (clip.itemCount == 0) {
            return ClipboardSnapshot(0L, null)
        }
        val timestamp = clip.description.timestamp
        // A stale clip never becomes fresh again - skip reading it.
        if (!ClipboardPreview.isFresh(timestamp, System.currentTimeMillis())) {
            return ClipboardSnapshot(timestamp, null)
        }
        return ClipboardSnapshot(timestamp, clipboardChipsFor(clip))
    }
    
    private fun clipboardChipsFor(clip: ClipData): List<SuggestionController.DisplayItem>? {
        val text = resolveClipboardText(clip, clip.getItemAt(0)) ?: return null
        val sensitive = isSensitiveClip(clip)
        val label = ClipboardPreview.label(text, sensitive) ?: return null
        val fullText = text.toString().trim()
        val chips = ArrayList<SuggestionController.DisplayItem>()
        chips.add(SuggestionController.DisplayItem("📋 $label", SuggestionController.Kind.CLIPBOARD, ""))
        ClipboardExtraction.firstLine(text)?.takeIf { it != fullText }?.let { line ->
            ClipboardPreview.label(line, sensitive)?.let { lineLabel ->
                chips.add(SuggestionController.DisplayItem("📄 $lineLabel", SuggestionController.Kind.CLIPBOARD_FIRST_LINE, ""))
            }
        }
        ClipboardExtraction.firstCode(text)?.takeIf { it != fullText }?.let { code ->
            ClipboardPreview.label(code, sensitive)?.let { codeLabel ->
                chips.add(SuggestionController.DisplayItem("🔡 $codeLabel", SuggestionController.Kind.CLIPBOARD_FIRST_CODE, ""))
            }
        }
        return chips
    }
    
    /**
     * D-36: shows a direct-paste chip in the suggestion bar when a fresh field opens and the clipboard
     * holds text; a tap pastes it. Typing anything replaces the chip with the normal suggestions - unlike
     * [openClipboardPeek], this field-open case never finalises a composing token (there is none yet).
     * 
     * @return true when a chip was actually shown - D-421-followup: [onStartInputView] uses this to decide
     *         whether it is safe to also schedule the reclaim/chip-refresh debounce (which would otherwise
     *         silently wipe this chip again ~100ms later, see that call site's own note)
     */
    private fun showClipboardChipIfAvailable(): Boolean {
        if (composing.isNotEmpty()) {
            return false
        }
        val chips = buildClipboardChips() ?: return false
        setSuggestionBarItems(chips)
        suggestionBar?.visibility = View.VISIBLE
        // D-619: the chips are on the bar - the one teachable clipboard moment. Arming here means
        // the takeover shows on the NEXT ordinary refresh, after the user has seen the chips work
        // (they themselves push directly past the tip injector, so this moment is never covered).
        maybeArmClipboardTip()
        return true
    }
    
    /**
     * D-36-followup: [clipboardPeekButtonView]'s own tap handler - reopens the clipboard chips mid-text, not
     * only right when a field first opens ([showClipboardChipIfAvailable]'s own field-open-only trigger). Any
     * in-progress composing token is finalised first via [finalizeAndCommit] with an empty delimiter - the
     * exact same "commit whatever is being typed before switching context" call [toggleLanguage] already
     * relies on - so the [SuggestionController.Kind.CLIPBOARD]/[..._FIRST_LINE]/[..._FIRST_CODE] tap handlers
     * a chip tap reaches afterwards never have to reason about a still-live composing span; those were written
     * assuming one never exists, true under the field-open-only trigger but not here.
     * 
     * The [reclaimChipRefreshSuppressedUntil] window is armed *before* [finalizeAndCommit] - see
     * [scheduleReclaimAndChipRefresh]'s own KDoc for the race it closes (reported directly: the chips flashed
     * and immediately vanished again). The cursor genuinely moving back off this position afterwards still
     * needs no dedicated code of its own to revert the bar (the user's own "kehrt die Darstellung wieder
     * zurück auf das normale Verhalten") - once the window has passed, the very next real
     * [onUpdateSelection] -> [scheduleReclaimAndChipRefresh] -> [reclaimEnabledRunnable] -> [showSuggestions]
     * cycle overwrites whatever this call put in the bar exactly like it would any other stale content.
     */
    private fun openClipboardPeek() {
        val ic = currentInputConnection ?: return
        val chips = buildClipboardChips() ?: return
        reclaimChipRefreshSuppressedUntil = SystemClock.uptimeMillis() + RECLAIM_DEBOUNCE_MS + CLIPBOARD_PEEK_ECHO_GUARD_MARGIN_MS
        finalizeAndCommit(ic, "")
        setSuggestionBarItems(chips)
    }
    
    /**
     * D-36-followup: recomputes [clipboardPeekAvailable] from the real clipboard - the only place this class
     * actually queries [clipboardManager] for the peek button's own sake, called from the handful of points
     * the answer could plausibly have changed: a fresh field opening ([onStartInputView]), the clipboard
     * content itself changing ([clipboardPrimaryClipListener]), the caret settling on a new position
     * ([reclaimEnabledRunnable], which also catches the "5 minutes passed with no clipboard change" staleness
     * case at the next natural opportunity, without a dedicated timer), and clearing the clipboard from the
     * suggestion bar's own clear button (D-428: [clearClipboardFromSuggestionBar] - [clipboardPrimaryClipListener]
     * alone would eventually catch this too, but only asynchronously, after its own render has already gone
     * stale). Deliberately not called from [setSuggestionBarItems] itself - see [clipboardPeekAvailable]'s
     * own KDoc for why that hot path must stay IPC-free.
     */
    private fun updateClipboardPeekAvailability(useCache: Boolean = false) {
        val cached = clipboardSnapshot
        clipboardPeekAvailable = if (useCache && cached != null) {
            cached.freshChips(System.currentTimeMillis()) != null
        } else {
            buildClipboardChips() != null
        }
    }
    
    /**
     * D-142: replaces the ordinary suggestion pipeline entirely while a recognised login field is
     * focused. A password field ([LoginFieldKind.PASSWORD]) shows nothing at all - offering suggestions
     * while typing a password would be a pointless information leak, and this feature never learns from
     * one anyway (see [captureCredentialIfLoginField]). A username/email field shows the saved credential
     * list instead of the ordinary dictionary - a normal word is never something the user would want to
     * type here. Once the value typed so far in an email field contains `@`, the user's own most-used
     * domains completing the address follow the matching saved addresses (D-700).
     * 
     * Reads the field's own text via [InputConnection.getTextBeforeCursor] rather than [composing]:
     * [commitVerbatimFieldFragment] commits every `.`/`@`/`-`/`_` as its own delimiter, so `composing` alone
     * only ever holds the current fragment (e.g. just `"e"` of `"peter@e"`) - the field's real text
     * already includes both the earlier committed fragments and the live composing span, in one read.
     * 
     * Built and pushed directly to [suggestionBar], bypassing [controller] entirely (mirrors how the D-36
     * clipboard chip is already handled) - S-03's position stabilisation exists to smooth prose-typing
     * suggestion flicker, which a short, freshly-ranked credential list has no need for.
     */
    private fun showCredentialSuggestions() {
        handler.removeCallbacks(resortRunnable)
        controller.clear()
        lastLlmCorrections = emptyMap()
        nextWords = null
        // D-669: the incognito read gate wins over the credential bypass - a flagged field never shows
        // saved credentials (nothing personal is read into the bar, whatever kind the field is). The
        // login field's own empty-bar treatment in the ordinary pipeline takes over from here.
        if (incognitoEffective) {
            setSuggestionBarItems(emptyList())
            suggestionBar?.visibility = View.VISIBLE
            return
        }
        if (loginFieldKind == LoginFieldKind.PASSWORD) {
            setSuggestionBarItems(emptyList())
            suggestionBar?.visibility = View.VISIBLE
            return
        }
        val input = currentInputConnection?.getTextBeforeCursor(CREDENTIAL_LOOKBACK, 0)?.toString()
            ?.takeLastWhile { !it.isWhitespace() }
            .orEmpty()
        val entries = mergedCredentialEntries()
        val atIndex = input.indexOf('@')
        val values = if (loginFieldKind == LoginFieldKind.EMAIL && atIndex >= 0) {
            CredentialRanking.addressesFor(entries, input, config.maxSuggestions)
        } else {
            CredentialRanking.suggestionsFor(entries, input, config.maxSuggestions)
        }
        val items = values
            .filterNot { it.equals(input, ignoreCase = true) }
            .map { SuggestionController.DisplayItem(it, SuggestionController.Kind.CREDENTIAL, it) }
        setSuggestionBarItems(items)
        suggestionBar?.visibility = View.VISIBLE
    }
    
    /**
     * D-700: the e-mail address being typed at the caret of an ordinary field. While a word is composing, this needs no editor read.
     *
     * @param ic the current input connection
     *
     * @return the address up to the caret, or null when there is none or the whole field has rules of its own
     */
    private fun addressBefore(ic: InputConnection): String? {
        if (isVerbatimField) {
            return null
        }
        return EmailTokenPolicy.addressBefore(textBeforeForAddress(ic))
    }
    
    private fun textBeforeForAddress(ic: InputConnection): CharSequence {
        return if (composing.isNotEmpty()) {
            tokenContextBefore + composing.substring(0, composingCursor)
        } else {
            ic.getTextBeforeCursor(CREDENTIAL_LOOKBACK, 0) ?: ""
        }
    }
    
    /** D-700: whether [delimiter] is typed inside an address, starts one or ends its last part, so that nothing may be changed or learned. */
    private fun commitsAddress(ic: InputConnection, delimiter: String): Boolean {
        if (addressBefore(ic) != null) {
            return composing.isNotEmpty() || delimiter.isNotEmpty() && delimiter.all(EmailTokenPolicy::isDomainChar)
        }
        return startsAddress(ic, delimiter)
    }
    
    private fun startsAddress(ic: InputConnection, delimiter: String): Boolean {
        return delimiter == "@" && !isVerbatimField &&
            EmailTokenPolicy.startsAddress(textBeforeForAddress(ic))
    }
    
    /**
     * D-700: commits a part of an address exactly as typed. The address is no context for the words behind it.
     *
     * @param ic the current input connection
     * @param delimiter the character behind the part
     *
     * @return the number of characters committed, see [finalizeAndCommit]
     */
    private fun commitAddressPart(ic: InputConnection, delimiter: String): Int {
        val length = if (composing.isEmpty()) {
            ic.commitText(delimiter, 1)
            clearUndo()
            delimiter.length
        } else {
            commitVerbatimFieldFragment(ic, delimiter)
        }
        pendingSuggestionSpace = false
        previousWord = null
        previousPreviousWord = null
        hyphenChain.clear()
        casus.forget()
        clearSuggestions()
        armShiftForNextWordUnlessOpener(ic, delimiter)
        return length
    }
    
    /**
     * D-700: takes back what was changed and learned in front of an `@` that is about to be typed, if everything since the start of
     * a single-line field belongs to the local part: "Max. Mustermann" becomes "max.mustermann" again.
     */
    private fun restoreTypedLocalPart(ic: InputConnection) {
        if (!addressLeadPossible || composingCursor != composing.length || !startsAddress(ic, "@")) {
            return
        }
        val shown = ic.getTextBeforeCursor(CREDENTIAL_LOOKBACK, 0)?.toString().orEmpty()
        val typed = addressLead.typedUpTo(typedToken(), composing.toString(), shown)
        addressLead.close()
        if (typed == null || shown.length >= CREDENTIAL_LOOKBACK) {
            return
        }
        typed.learned.asReversed().forEach {
            unlearnWord(it)
            recentLearnRecords.remove(it)
        }
        if (typed.text != shown) {
            ic.beginBatchEdit()
            try {
                ic.finishComposingText()
                clearComposing()
                ic.deleteSurroundingText(shown.length, 0)
                ic.commitText(typed.text, 1)
            } finally {
                ic.endBatchEdit()
            }
        }
    }
    
    /** D-700: the composing word without a capital the user has not asked for. */
    private fun typedToken(): String {
        val word = composing.toString()
        return if (tokenAutoCapital) word.replaceFirstChar { it.lowercaseChar() } else word
    }
    
    private fun setAddressActive(active: Boolean) {
        if (addressActive != active) {
            addressActive = active
            refreshGlideFieldAllowed()
        }
    }
    
    /**
     * D-700: fills the bar with addresses while one is typed in an ordinary field, in place of words.
     *
     * @return false when no address is being typed, the bar is then untouched
     */
    private fun showAddressSuggestions(): Boolean {
        val typed = currentInputConnection?.let { addressBefore(it) }
        setAddressActive(typed != null)
        if (typed == null) {
            return false
        }
        clearSuggestions()
        // Text of the address behind the caret would stay behind an accepted one.
        if (incognitoEffective || isPasswordField || composingCursor < composing.length) {
            return true
        }
        if (!addressContactsRequested) {
            addressContactsRequested = true
            loadContactEmailsAsync()
        }
        setSuggestionBarItems(
            CredentialRanking.addressesFor(mergedCredentialEntries(), typed, config.maxSuggestions)
                .map { SuggestionController.DisplayItem(it, SuggestionController.Kind.CREDENTIAL, it) }
        )
        return true
    }
    
    /** Resolves each contact name's dictionary membership per language off the main thread. */
    private fun prewarmContactNameStores() {
        val targets = contactNameStores.values.toList()
        contactsExecutor.execute { targets.forEach { it.prewarm() } }
    }
    
    /**
     * D-191: [CredentialStore]'s own entries plus any already-loaded [contactEmailCache] addresses, wrapped
     * as ordinary (never-persisted) [CredentialEntry] values with `frequency = 0` so they flow through
     * [CredentialRanking]'s existing ranking/domain-completion logic unchanged - a real learned entry always
     * outranks a contact-derived one with the same value, and the two are deduplicated by value so an
     * address that is both a saved credential and a contact is never offered twice.
     */
    private fun mergedCredentialEntries(): List<CredentialEntry> {
        val stored = CredentialStore.all(this)
        val contacts = contactEmailCache
        if (contacts.isNullOrEmpty()) {
            return stored
        }
        val storedValues = stored.mapTo(HashSet()) { it.value.lowercase() }
        val extra = contacts
            .filterNot { it.lowercase() in storedValues }
            .map { CredentialEntry(it, LoginFieldKind.EMAIL, frequency = 0L) }
        return stored + extra
    }
    
    /**
     * D-191: kicks off a background `ContactsContract` query for every address-book email (capped at
     * [CONTACT_EMAIL_LIMIT]), applied to [contactEmailCache] on the main thread once it completes - run
     * once per EMAIL field focus (see `onStartInput`) or, D-700, at the first address in another field, never per keystroke,
     * mirroring D-160's own
     * "not on the hot path" reasoning for an external, unpredictably-sized read (a large address book read
     * synchronously could jank the very moment a field gains focus). A no-op unless both the user's own
     * [AdaptSettings.contactsSuggestionsEnabled] preference and the actual live `READ_CONTACTS` grant are
     * present - the live check is deliberate defence in depth against the permission having been revoked
     * (via system settings) since the preference was last turned on. Nothing is ever written back to
     * contacts, and the read addresses are never persisted anywhere in this app - see
     * [AdaptSettings.contactsSuggestionsEnabled]'s own KDoc for why.
     */
    private fun loadContactEmailsAsync() {
        if (!settings.contactsSuggestionsEnabled ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        contactsExecutor.execute {
            val addresses = runCatching {
                val projection = arrayOf(ContactsContract.CommonDataKinds.Email.ADDRESS)
                contentResolver.query(ContactsContract.CommonDataKinds.Email.CONTENT_URI, projection, null, null, null)?.use { cursor ->
                    val addressIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Email.ADDRESS)
                    val result = LinkedHashSet<String>()
                    while (cursor.moveToNext() && result.size < CONTACT_EMAIL_LIMIT) {
                        cursor.getString(addressIndex)?.takeIf { it.contains('@') }?.let { result.add(it) }
                    }
                    result.toList()
                }.orEmpty()
            }.getOrElse { emptyList() }
            handler.post {
                contactEmailCache = addresses
                if (addressActive) {
                    showSuggestions()
                }
            }
        }
    }
    
    /**
     * D-142: saves the value just entered into a recognised username/email field, immediately (no D-37
     * count-up threshold - deliberate credential input is precise by construction). Called from both
     * [handleEnter] (the common case - the field's own "Weiter"/"Login" submit) and [onFinishInput] (the
     * field losing focus some other way, e.g. tapping an on-screen button instead) - [credentialCaptured]
     * makes the second call a no-op when the first already ran for this field. Best-effort: if the target
     * app clears the field's content before either of these fires, there is nothing left to read.
     * 
     * @param ic the current input connection
     */
    private fun captureCredentialIfLoginField(ic: InputConnection) {
        // D-174: confirmed from a real device log (K9 Mail's recipient field) - getTextBeforeCursor()
        // itself can already return null by the time this runs. K9 converts the typed address into a
        // recipient "chip" the instant focus leaves the field, tearing the InputConnection down faster
        // than onFinishInput()'s own read of it - the log showed a burst of onUpdateSelection callbacks
        // with "ground truth unavailable" immediately before this exact null. loginFieldKind classification
        // itself was never the problem (confirmed EMAIL in the same log). Falls back to credentialSnapshot
        // (an in-memory record of what was actually committed, unaffected by the connection dying) below.
        val kind = loginFieldKind
        // D-190/D-224: PASSWORD is excluded unconditionally above, regardless of this setting - the toggle
        // only ever gates whether a recognised USERNAME/EMAIL value gets saved.
        if (kind == LoginFieldKind.NONE || kind == LoginFieldKind.PASSWORD || credentialCaptured ||
            !settings.saveCredentials || incognitoEffective
        ) {
            diag(
                "AdaptKey",
                "captureCredentialIfLoginField: skipped - kind=$kind credentialCaptured=$credentialCaptured " +
                    "saveCredentials=${settings.saveCredentials}"
            )
            return
        }
        credentialCaptured = true
        ic.finishComposingText()
        val before = ic.getTextBeforeCursor(CREDENTIAL_LOOKBACK, 0)?.toString()
        // A login field's own content is normally the whole field (no internal spaces) - only the
        // trailing run of non-whitespace characters right before the cursor is the credential value.
        // D-174: when the read above already succeeded, it already reflects the real document - including
        // whatever composing held, since finishComposingText() just finalised it there - so composing is
        // NOT appended too, or the still-pending tail would be duplicated. Only the snapshot fallback
        // (which by construction never includes that same not-yet-committed tail) needs it appended.
        val value = if (before != null) {
            before.takeLastWhile { !it.isWhitespace() }
        } else {
            diag("AdaptKey", "captureCredentialIfLoginField: getTextBeforeCursor null, using snapshot - kind=$kind", warn = true)
            (credentialSnapshot.toString() + composing).takeLastWhile { !it.isWhitespace() }
        }
        if (value.length < MIN_CREDENTIAL_LENGTH) {
            diag("AdaptKey", "captureCredentialIfLoginField: value too short (len=${value.length}) - kind=$kind")
            return
        }
        // A field classified as USERNAME may still be where the user typed their email as the identifier
        // (common on real login forms) - reclassify from the value itself so it is stored (and later
        // offered for @-domain completion) correctly.
        val actualKind = if (value.contains('@')) LoginFieldKind.EMAIL else kind
        diag("AdaptKey", "captureCredentialIfLoginField: learning value=\"$value\" kind=$actualKind")
        CredentialStore.learn(this, value, actualKind)
    }
    
    /**
     * §60 / D-124: the clipboard text to preview - or null when nothing should be offered at all. D-124:
     * the clip must genuinely declare a text-family MIME type ([isTextMimeType]) *regardless* of whether
     * this particular [item] carries a [android.content.ClipData.Item.getUri] or plain
     * [android.content.ClipData.Item.getText] - checked first, before branching on which one this item
     * has, since some file-sharing/copy paths populate [ClipData.Item.getText] directly (a filename, a
     * content-URI string, or worse) rather than using the URI field the original §60 fix only ever
     * gated - the reported "an APK file is still offered" bug survived §60's own fix because it only
     * checked the MIME type on the URI branch, leaving the plain-text branch completely ungated. An
     * ordinary text copy (selecting text, `ClipData.newPlainText(...)`) always declares `text/plain` or
     * similar, so this costs the common case nothing.
     * 
     * A URI item (real *file* content, e.g. copied in a Files app) is read directly, capped at
     * [CLIPBOARD_FILE_PREVIEW_CHARS] - only the chip's own short, already-truncated preview
     * ([ClipboardPreview.label]) needs the content; the actual paste (§38's native paste action) resolves
     * the file itself through the target app, not through this read.
     * 
     * @param clip the current primary clip
     * @param item its first (and only ever considered) item
     * @return the text to preview/offer, or null to show no chip at all
     */
    private fun resolveClipboardText(clip: ClipData, item: ClipData.Item): CharSequence? {
        if (!isTextMimeType(clip)) {
            return null
        }
        val uri = item.uri ?: return item.coerceToText(this)
        return runCatching {
            contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                val buffer = CharArray(CLIPBOARD_FILE_PREVIEW_CHARS)
                val read = reader.read(buffer)
                if (read <= 0) null else String(buffer, 0, read)
            }
        }.getOrNull()
    }
    
    /**
     * D-266: commits the result of running [extract] over the current clipboard's text directly
     * ([ic.commitText]) rather than the native paste action [Kind.CLIPBOARD] uses - a native paste has no
     * way to paste only part of the clipboard. A no-op when the clipboard is gone/empty or [extract] finds
     * nothing. Mirrors [Kind.CLIPBOARD]'s own sensitive-clip auto-clear (§38).
     */
    private fun commitClipboardExtraction(ic: InputConnection, extract: (CharSequence) -> String?) {
        val clip = readableClip()?.takeIf { it.itemCount > 0 } ?: return
        val text = resolveClipboardText(clip, clip.getItemAt(0)) ?: return
        val extracted = extract(text) ?: return
        ic.commitText(extracted, 1)
        if (isSensitiveClip(clip)) {
            scheduleClipboardClear(text.toString())
        }
    }
    
    /**
     * D-124: whether [clip] genuinely declares a text-family MIME type - checked against its own concrete
     * declared type(s) directly, *not* via [ClipDescription.hasMimeType], whose documented wildcard
     * matching treats [ClipDescription.MIMETYPE_UNKNOWN] (a generic "unknown type" declaration some
     * file-sharing apps use, e.g. for a copied APK) as matching any requested pattern, including a
     * `text` request - exactly the reported bug (an APK file was offered via Quick Paste). That generic
     * wildcard declaration is therefore explicitly excluded here, not treated as a text match.
     */
    private fun isTextMimeType(clip: ClipData): Boolean {
        val description = clip.description
        return (0 until description.mimeTypeCount).any { i ->
            val type = description.getMimeType(i)
            type != ClipDescription.MIMETYPE_UNKNOWN && type.startsWith("text/")
        }
    }
    
    /**
     * §38 (was D-36): whether [clip]'s content is sensitive (e.g. a password) - flagged by the app that
     * *copied* it, via the OS-level [ClipDescription.EXTRA_IS_SENSITIVE] (Android 13+ only; there is no
     * signal at all on older platforms, or from a copying app that does not set it - neither the clipboard
     * content itself nor the current paste target's field type is consulted). The same flag drives both the
     * D-36 chip's bullet-masked preview ([ClipboardPreview]) and, from §38, whether a paste auto-clears the
     * clipboard afterward.
     */
    private fun isSensitiveClip(clip: ClipData): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            clip.description?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true
    }
    
    /**
     * §38: schedules a clipboard clear [CLIPBOARD_CLEAR_DELAY_MS] after a sensitive paste - long enough for
     * the target app's asynchronous [InputConnection.performContextMenuAction] paste handling to have
     * actually read the clipboard first (see the `CLIPBOARD` branch of `handleSuggestionTap()` for why that
     * call, not `commitText()`, is used), short enough to keep the exposure window for the sensitive content
     * small. Skips clearing if the clipboard no longer holds [expectedText] by the time it fires - something
     * else was copied in the meantime, and that must not be silently wiped.
     */
    private fun scheduleClipboardClear(expectedText: String) {
        // D-676: what is sensitive now may have been copied without the mark before.
        clipboardHistory.remove(expectedText)
        showClipboardHistory()
        handler.postDelayed({
            val current = clipboardManager
                ?.takeIf { it.hasPrimaryClip() }
                ?.primaryClip
                ?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)
                ?.coerceToText(this)
                ?.toString()
            if (current == expectedText) {
                clearClipboard()
            }
        }, CLIPBOARD_CLEAR_DELAY_MS)
    }
    
    /**
     * D-36: clears the clipboard, so a sensitive paste (a password, §38) does not linger.
     */
    private fun clearClipboard() {
        val cm = clipboardManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                cm.clearPrimaryClip()
            } else {
                cm.setPrimaryClip(ClipData.newPlainText("", ""))
            }
        }
    }
    
    /**
     * D-267: the clipboard-chip row's own clear button - a "ligature" of two glyphs (📋 filling the whole
     * button, a small 🗑 badge in the bottom-right corner), matching the icon design that already proved
     * clear on the extra row (§83/§84) this button was moved from. GONE by default -
     * [setSuggestionBarItems] shows it only alongside the clipboard chips it clears.
     */
    private fun clearClipboardButton(): View {
        val base = TextView(this).apply {
            text = "📋"
            gravity = Gravity.CENTER
            setTextColor(ContextCompat.getColor(this@AdaptKeyService, R.color.suggestion_text))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        }
        val badge = TextView(this).apply {
            text = "🗑"
            gravity = Gravity.CENTER
            setTextColor(ContextCompat.getColor(this@AdaptKeyService, R.color.suggestion_text))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        }
        val badgeSizePx = CLEAR_CLIPBOARD_BADGE_SIZE_DP.dpToPx()
        val badgeMarginPx = CLEAR_CLIPBOARD_BADGE_MARGIN_DP.dpToPx()
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(ContextCompat.getColor(this@AdaptKeyService, R.color.key_background_special))
                cornerRadius = CLEAR_CLIPBOARD_CORNER_RADIUS_DP.dpToPx().toFloat()
            }
            isClickable = true
            visibility = View.GONE
            addView(base, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            addView(
                badge,
                FrameLayout.LayoutParams(badgeSizePx, badgeSizePx, Gravity.BOTTOM or Gravity.END).apply {
                    marginEnd = badgeMarginPx
                    bottomMargin = badgeMarginPx
                }
            )
        }
    }
    
    /**
     * D-317: the emoji-search capture mode's own always-visible way back to ordinary typing - a plain "✕"
     * on the same button styling [clearClipboardButton] already established for this row. GONE by default;
     * [enterEmojiSearch]/[exitEmojiSearch] are the only two places that toggle it.
     */
    private fun cancelEmojiSearchButton(): View {
        val glyph = TextView(this).apply {
            text = "✕"
            gravity = Gravity.CENTER
            setTextColor(ContextCompat.getColor(this@AdaptKeyService, R.color.suggestion_text))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        }
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(ContextCompat.getColor(this@AdaptKeyService, R.color.key_background_special))
                cornerRadius = CLEAR_CLIPBOARD_CORNER_RADIUS_DP.dpToPx().toFloat()
            }
            isClickable = true
            visibility = View.GONE
            addView(glyph, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }
    }
    
    /**
     * D-36-followup: the way back into the clipboard chips mid-text - a plain "📋" (deliberately without
     * [clearClipboardButton]'s own 🗑 badge, so the two are never mistaken for each other) on the same button
     * styling this row already established. GONE by default; [setSuggestionBarItems] is the only place that
     * toggles it, alongside [clearClipboardButtonView] which occupies the same square (mutually exclusive).
     */
    private fun clipboardPeekButton(): View {
        val glyph = TextView(this).apply {
            text = "📋"
            gravity = Gravity.CENTER
            setTextColor(ContextCompat.getColor(this@AdaptKeyService, R.color.suggestion_text))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        }
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(ContextCompat.getColor(this@AdaptKeyService, R.color.key_background_special))
                cornerRadius = CLEAR_CLIPBOARD_CORNER_RADIUS_DP.dpToPx().toFloat()
            }
            isClickable = true
            visibility = View.GONE
            addView(glyph, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }
    }
    
    /**
     * D-267: the single choke point every suggestion-bar content update now goes through, instead of
     * calling [SuggestionBarView.setItems] directly - keeps [clearClipboardButtonView]'s own visibility
     * correctly in sync with whatever is actually displayed, without having to remember to toggle it at
     * every call site individually. Shown exactly when [items] contains a clipboard chip
     * ([SuggestionController.Kind.CLIPBOARD]/[SuggestionController.Kind.CLIPBOARD_FIRST_LINE]/
     * [SuggestionController.Kind.CLIPBOARD_FIRST_CODE]), hidden otherwise.
     * 
     * D-319: also unconditionally hides [inlineSuggestionsBar] - every call site here is, by definition,
     * about to show ordinary suggestion-bar content, which the D-135 Autofill inline row must never be
     * visible alongside (P-06: it occupies "the same slot ... instead of" the ordinary bar, not beside it).
     * [onInlineSuggestionsResponse] still has the final say for its own field - it runs asynchronously,
     * always after this method's own synchronous callers, and does not go through this method itself - so
     * this only closes the actual gap: a stale, still-visible inline row left over from a *previous* field
     * (never reset by this method before) staying up at the same time this method now shows the new field's
     * own ordinary content, doubling the row visually. See [resetInlineSuggestions] for the field-change case
     * this complements, not replaces.
     * 
     * D-36-followup: also keeps [clipboardPeekButtonView] in sync, in the same square - shown exactly when
     * [showsClipboard] is false and [clipboardPeekAvailable] is true, i.e. the bar is showing something other
     * than the clipboard chips themselves while the clipboard still holds a fresh clip worth reopening. Reads
     * the already-cached [clipboardPeekAvailable] rather than querying the clipboard again here - this method
     * runs on every keystroke and must stay IPC-free (see that field's own KDoc).
     */
    /**
     * D-488: the confirmation chip itself - a red exclamation, then the localized "Blacklist: X" label
     * (the user's own requested wording). Tapping confirms, dragging down rejects, typing on ignores -
     * see [BlacklistConfirmation] and the two settle functions.
     */
    private fun blacklistConfirmChip(request: BlacklistConfirmationRequest): SuggestionController.DisplayItem {
        return SuggestionController.DisplayItem(
            text = "❗ " + getString(R.string.suggestion_blacklist_confirm_label, request.word),
            kind = SuggestionController.Kind.BLACKLIST_CONFIRM,
            word = request.word
        )
    }
    
    /**
     * D-606: the "Groß gelernt: X" confirmation chip itself - a red exclamation, then the localized
     * "learned capitalized" question (the same ❗ treatment the D-488 chip gets, for the same reason:
     * this bar is a takeover demanding a decision, and unlike the informational green "Gelernt: X" chip
     * it can still be answered). Tapping keeps, dragging down rejects, typing on keeps - see
     * [LearnedCasingConfirmation] and the two settle functions.
     */
    private fun capsLearnConfirmChip(word: String): SuggestionController.DisplayItem {
        return SuggestionController.DisplayItem(
            text = "❗ " + getString(R.string.suggestion_learned_caps_confirm_label, word),
            kind = SuggestionController.Kind.LEARNED_CAPS_CONFIRM,
            word = word
        )
    }
    
    // D-529: the effective list pushed by the last [setSuggestionBarItems] call. After every word
    // commit the same content currently reaches this one choke point 2-4 times (showNextWordPredictions
    // and armShiftForNextWord both call showSuggestions(); the debounced Shift re-derivation adds
    // more), each push re-running the adapter submit and the visibility syncs below for zero visual
    // change - an identical consecutive push is skipped outright. The blacklist takeover rides in the
    // same comparison: its chip differs from the ordinary list at every entry/exit transition, so
    // takeover changes are never swallowed. The bar itself stays always-visible (D-50), so skipping a
    // push can never change its visibility state either.
    private var lastPushedSuggestionItems: List<SuggestionController.DisplayItem>? = null

    private fun setSuggestionBarItems(items: List<SuggestionController.DisplayItem>) {
        // D-488: while a blacklist confirmation is pending, the chip IS the bar (full takeover, the same
        // slot precedence the loading/clipboard/credential chips' dedicated takeovers use) - pinned here,
        // at the one choke point every ordinary refresh funnels through, so no keystroke's refresh can
        // push it off the bar. Resolved via confirmBlacklistConfirmation()/rejectBlacklistConfirmation()
        // or the two-commit yield. D-606: the "Groß gelernt: X" confirmation gets the same takeover when
        // ITS machine is the one pending (the two machines exclude each other, so at most one branch
        // below can ever fire); a KEPT resolution restores ordinary content exactly like a rejection.
        val effectiveItems = blacklistConfirmation.pending?.let { listOf(blacklistConfirmChip(it)) }
            ?: capsLearnConfirmation.pending?.let { listOf(capsLearnConfirmChip(it.word)) }
            ?: items
        if (effectiveItems == lastPushedSuggestionItems) {
            return
        }
        lastPushedSuggestionItems = effectiveItems
        suggestionBar?.setItems(effectiveItems)
        inlineSuggestionsBar?.visibility = View.GONE
        // D-323: the mirror of the line above - this is the one choke point every ordinary suggestion update
        // funnels through (D-267), so it is also the one place that must undo onInlineSuggestionsResponse()'s
        // own suggestionRow?.visibility = GONE once real content replaces the inline-suggestions takeover.
        suggestionRow?.visibility = if (proofreading == null) View.VISIBLE else View.GONE
        val showsClipboard = items.any {
            it.kind == SuggestionController.Kind.CLIPBOARD ||
                it.kind == SuggestionController.Kind.CLIPBOARD_FIRST_LINE ||
                it.kind == SuggestionController.Kind.CLIPBOARD_FIRST_CODE
        }
        clearClipboardButtonView?.visibility = if (showsClipboard) View.VISIBLE else View.GONE
        // D-401-followup: the peek button never shows while the cursor-control gesture is active - explicit
        // user request ("die müssen innerhalb des Tools genauso wie andere Chips unterdrückt werden"): it
        // competes for the same bar area as the gesture's own checkmark/hint content, and tapping it
        // (openClipboardPeek()) would replace that content with clipboard chips exactly like every other
        // suppressed trigger already gated elsewhere for this gesture.
        clipboardPeekButtonView?.visibility =
            if (!cursorControlSessionActive && !showsClipboard && clipboardPeekAvailable) View.VISIBLE else View.GONE
        showFieldModeButtons()
    }
    
    /** D-729: shows the modes of the focused field on the mode button. */
    private fun showModes() {
        extraRow?.modes = ExtraRowView.Modes(incognitoEffective, isCodeMode, isCodeMode && codeMode.appRemembered)
    }
    
    /**
     * D-713: shows the login and the web address switch at the left of the suggestion bar in the fields they belong to. The login
     * switch is there once the field is known or suspected to be a login field, or the user has switched the mode on; in incognito it
     * could do nothing. D-729: the switch of the code mode is there while that mode is on. While the emoji search or the cursor control
     * owns the bar, all are hidden.
     */
    private fun showFieldModeButtons() {
        val isBarTaken = emojiSearchActive || cursorControlSessionActive
        val isLoginField = loginFieldKind != LoginFieldKind.NONE
        credentialModeButton?.active = isLoginField
        credentialModeButton?.visibility =
            if (!isBarTaken && !incognitoEffective && (isLoginField || weakSignalKind != LoginFieldKind.NONE)) View.VISIBLE else View.GONE
        urlModeButton?.active = urlMode
        urlModeButton?.visibility = if (!isBarTaken && isUrlVariationField) View.VISIBLE else View.GONE
        showModes()
        codeModeButton?.let { button ->
            val isOn = isCodeMode
            if (button.active != isOn || button.tag != codeMode.appRemembered) {
                button.active = isOn
                button.tag = codeMode.appRemembered
                button.glyph = CodeModeSign.text(this, codeMode.appRemembered)
                button.contentDescription = getString(if (codeMode.appRemembered) R.string.d729_code_mode_app else R.string.d729_code_mode)
            }
            button.visibility = if (!isBarTaken && isOn) View.VISIBLE else View.GONE
        }
    }
    
    /**
     * D-694: adopts what changed about the mini-LLM: the switch, and a model that the user has imported, replaced or removed in
     * the settings. Without the switch or the model its memory is given back.
     */
    private fun reconcileLlmModel() {
        val stamp = if (Tier3ModelStorage.isModelInstalled(this)) Tier3ModelStorage.modelFile(this).lastModified().coerceAtLeast(1L) else 0L
        if (stamp != llmModelStamp) {
            diag("AdaptKeySuggest") { "llm: model installed=${stamp != 0L}" }
            llmLoadFailed = false
            if (stamp == 0L) {
                // D-641 finding 3: no stale failure may outlive its model.
                Tier3RuntimeState.clear(this)
            }
        }
        if (stamp != 0L) {
            // D-725: also after the model has been removed again, there is nothing left to tell.
            LlmPromotion.end(this)
        }
        if (stamp != llmModelStamp || !settings.llmEnabled) {
            llmModelStamp = stamp
            casus.forget()
            if (llmWarm) {
                llmWarm = false
                runLlm(llmSession::release)
            }
        }
        extraRow?.llmActive = settings.llmEnabled && stamp != 0L
        showWhetherLlmRuns()
    }
    
    /**
     * D-694: the line in the space bar. Unlike the button it follows what really happens: no line in password fields, in
     * battery-saver mode, for a language without the mini-LLM, or after it has paused. Checked anew with every field and word.
     */
    private fun showWhetherLlmRuns() {
        keyboardView?.llmRunning = canAskLlm { it.caseProbe() != null || it.llmGlideLead() != null || it.llmBrakeLead() != null }
    }
    
    /** D-694: gives the model's memory back when the system runs short; the next word loads it again. */
    // The levels for running apps are deprecated, because Android 14 no longer sends them; older versions still do.
    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // TRIM_MEMORY_UI_HIDDEN only says that the keyboard was closed, which happens all the time.
        if (level != ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN && level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW && llmWarm) {
            diag("AdaptKeySuggest") { "llm: released, trim level=$level" }
            llmWarm = false
            runLlm(llmSession::release)
        }
    }
    
    /**
     * Reloads the personal offset model from storage and re-attaches it to the view, so a model the
     * calibration screen merged or reset (T-03 / K-01) is adopted even when this service instance was
     * already resident.
     * 
     * D-239: called from two independent triggers now, not just the `onStartInputView` one - a reported
     * bug traced to the `!restarting` guard there being skipped exactly when Android reports the same field
     * session as resuming (the common case right after returning from Settings), which left a fresh
     * calibration-screen reset invisible to the live keyboard indefinitely. [offsetModelPrefsListener] fires
     * on the actual underlying storage write itself, independent of that view-lifecycle nuance, and is the
     * mechanism this bug actually needed - the `onStartInputView` call site is kept as a second, harmless
     * belt-and-braces reload, not removed.
     */
    private fun reloadOffsetModel() {
        val model = OffsetStore.load(this)
        offsetModel = model
        offsetModelPattern = OffsetStore.loadDetectedPattern(this)
        // The pattern rides along, because the view derives the model's seeds from it.
        keyboardView?.typingPattern = offsetModelPattern
        keyboardView?.offsetModel = model
    }
    
    /**
     * D-74: persists what [offsetModel] learned (T-03) - but only when it is still current. This
     * long-lived service instance can sit resident across a calibration-screen visit (K-01), which
     * **replaces** the whole persisted model from a separate Activity; if the persisted pattern no longer
     * matches [offsetModelPattern], that replacement happened after this model was loaded, so saving it now
     * would silently clobber the fresh calibration with stale data (the symptom reported: after switching
     * pattern, the D-24 touch-model visualisation still showed the previous, skewed pattern). In that case
     * the fresh model is adopted instead (mirroring what a new field's [reloadOffsetModel] would do anyway)
     * rather than saved over.
     */
    private fun persistOffsetModel() {
        val model = offsetModel ?: return
        if (OffsetStore.loadDetectedPattern(this) != offsetModelPattern) {
            reloadOffsetModel()
            return
        }
        // apply() notifies listeners synchronously on the main thread, so the flag covers our own write.
        persistingOffsetModel = true
        try {
            OffsetStore.save(this, model)
        } finally {
            persistingOffsetModel = false
        }
    }
    
    override fun onFinishInput() {
        super.onFinishInput()
        isFieldActive = false
        // Positions from the previous field/connection mean nothing here.
        caretLedger.clear()
        reclaimPossibleCacheEcho = -1L
        surroundingOffsetUnsupported = false
        // D-317: never carry emoji-search capture mode over into the next field - leaving the field entirely
        // (e.g. the target app finishes, or focus moves via any path other than this keyboard's own cancel
        // button/Enter) must not strand the next field's keyboard with keystrokes still being captured
        // instead of reaching it. Idempotent; a no-op when search was not active.
        exitEmojiSearch()
        // D-673: the panel belongs to the field; without applying, nothing is written.
        closeProofreading()
        proofreadUndo = null
        fieldLearnings = emptyList()
        // D-142: catches leaving a login field WITHOUT pressing Enter (e.g. tapping an on-screen "Login"
        // button) - must run before the connection below is torn down, and before composing is cleared.
        // D-416: the field being left no longer needs any comparable A-12 cleanup - the deferred auto-space
        // is never physically written, so there is nothing left behind to abandon (formerly D-279).
        currentInputConnection?.let { ic ->
            captureCredentialIfLoginField(ic)
        }
        composing.setLength(0)
        casus.forget()
        // D-536: same rule as clearComposing's own - the pending glide word dies with the field.
        glidePendingCommit = null
        glideFinalPass = null
        brakeQuestion = null
        brakeAnswer = null
        // D-563: same rule - the feature tip dies with the field, never resumes in the next one (the
        // shown flag is already persisted, so nothing is ever re-shown because of this).
        featureTips.onFieldFinished()
        // D-666: so does an armed favorites-delete confirmation - the next field never inherits it.
        discardFavoriteDelete()
        discardClipAction()
        clearSuggestions()
        // D-68: the typing pattern (T-04) is no longer re-derived here - it is now an explicit user choice
        // (see CalibrationActivity), not something inferred from live typing.
        persistOffsetModel()
    }
    
    override fun onDestroy() {
        handler.removeCallbacks(resortRunnable)
        SettingsStore.prefs(this).unregisterOnSharedPreferenceChangeListener(prefsListener)
        handler.removeCallbacks(settingsReloadRunnable)
        settingsReloadPending = false
        OffsetStore.prefs(this).unregisterOnSharedPreferenceChangeListener(offsetModelPrefsListener)
        InstalledLanguagesStore.prefs(this).unregisterOnSharedPreferenceChangeListener(installedLanguagesPrefsListener)
        clipboardManager?.removePrimaryClipChangedListener(clipboardPrimaryClipListener)
        persistOffsetModel()
        casus.forget()
        handler.removeCallbacks(llmIdleRunnable)
        runLlm(llmSession::close)
        llmExecutor.shutdown()
        // Queued learns still complete; only new submissions run inline from here on.
        dictionaryWriter.shutdown()
        suggestExecutor.shutdownNow()
        commitPlanExecutor.shutdownNow()
        expensiveSuggestionExecutor.shutdownNow()
        composingPreviewExecutor.shutdownNow()
        contactNamesSource.release()
        contactsExecutor.shutdownNow()
        clipboardExecutor.shutdownNow()
        clipboardHistoryWriter.shutdown()
        emojiSearchExecutor.shutdownNow()
        super.onDestroy()
    }
    
    private fun handleKey(key: Key, x: Float, y: Float, ambiguity: AmbiguityResult, learned: OffsetModel.LearnedTap?) {
        // D-528: this bail sits before the D-217 finally below, so a key dropped here used to be
        // completely invisible in the log - exactly the gap the fast-typing community repro could not
        // close. Logged so a device log can prove (or rule out) this path.
        val ic = currentInputConnection
        if (ic == null) {
            diag("AdaptKeyJitter", "handleKey: dropped key=${key.code} reason=no_input_connection")
            return
        }
        // D-335: safety-net clear for shiftArmedByDelete - if reclaimWordAtCaret never fired (e.g. the
        // CallbackBurstGuard tripped, or composing stayed non-empty), the flag must not persist past this
        // keystroke and suppress a later genuine tap-into-word Shift derivation.
        shiftArmedByDelete = false
        // D-491: the same safety net for the manual-press guard - if no rearmShiftForCaretMove() ever fires,
        // the flag must not persist past this keystroke and suppress a later genuine re-derivation. The
        // Shift key itself is unaffected: its press is dispatched to handleShift() below, which re-sets the
        // flag after this clear.
        shiftSetByManualPress = false
        // D-489: a keystroke on any key other than Shift itself breaks G-05's double-tap pair. The window
        // in handleShift() is purely time-based (lastShiftTime is only ever written inside handleShift), so
        // fast letter-Shift-letter-Shift typing met "two presses within doubleTapDelayMs" literally and fired
        // the word-case toggle - with its case-locked verbatim commit - even though a real key was tapped
        // between the two Shift presses. Zeroing the timestamp here makes that second Shift fall through the
        // double-tap branch into the ordinary toggle (arm/disarm). Shift itself must not reset it - its press
        // is dispatched to handleShift() below, which re-stamps lastShiftTime - so a genuine tap-tap-toggle
        // pair (and G-05's own toggle-again continuation) stays intact, since no other key intervenes there.
        if (key.code != KeyCode.SHIFT) {
            lastShiftTime = 0L
        }
        // D-670: the same D-489 rule for the double-space → period window - a keystroke on any key
        // other than Space itself breaks the pair (a Space press must not clear it: it is either the
        // pair's own second press, or the fresh first one that re-arms below).
        if (key.code != KeyCode.SPACE) {
            lastSpaceWriteTime = 0L
        }
        // D-217 (temporary diagnostic): the actual per-key processing cost the user asked to see alongside
        // AdaptKeyJitter's own per-call timestamps - everything below runs synchronously on the main thread
        // between the tap being resolved and this function returning, so `finally` (covering every branch's
        // return, including the A-07 undo one right below) is the one choke point that always logs it,
        // mirroring `diag()`'s own single-choke-point reasoning. Remove once D-217 is closed for good.
        val handledAt = SystemClock.uptimeMillis()
        val ipcReadsAtStart = editorIpc.reads
        val ipcFullExtractsAtStart = editorIpc.fullExtracts
        try {
            // D-536: a pending glide word commits at any word-boundary key - a letter (which would
            // otherwise extend the preview token), a digit/punctuation delimiter, Space, Enter, or a
            // verbatim text key. Backspace deliberately does NOT go through here: it edits the preview
            // (dropping the pending outright), and the page/Shift keys deliberately neither commit nor
            // clear it - the pending word survives a surface switch.
            if (key.code == KeyCode.CHAR || key.code == KeyCode.TEXT ||
                key.code == KeyCode.SPACE || key.code == KeyCode.ENTER
            ) {
                finalizePendingGlideCommit(ic)
            }
            // D-269: a genuine editor text selection takes priority over every other special mechanism
            // (A-07 undo, ...) - Backspace must bluntly delete it, any other key must simply replace it, and
            // neither may trigger anything else for this one keystroke; special handling resumes cleanly
            // from the next keystroke. Checked before the A-07 gate right below, which would otherwise
            // hijack a Backspace meant for the selection.
            // D-699: only a key that writes or deletes text does so. Shift and the page keys leave the selection alone.
            val replacesSelection = key.code in SELECTION_REPLACING_KEYS && takeSelection(ic)
            if (replacesSelection && key.code == KeyCode.DELETE) {
                return
            }
            // Every other key continues below against a clean, collapsed caret.
            // D-416: the former D-273 priority carve-out ("a still-pending A-12 auto-space takes priority
            // over A-07's undo, even when a split armed both at once") is gone, not merely simplified - it
            // existed only because the eager model physically inserted a space the undo-window's own armed
            // tail then had to be dug out from under. Under the deferred model there is no such space: a
            // sentence-ending mark IS the armed tail's own trailing character already (D-358 already made
            // the general undo-window logic below tolerate a punctuation delimiter directly, no space
            // required), so the ordinary A-07 handling right below already does the right thing on its own.
            emojiReplacement?.let { replacement ->
                if (key.code == KeyCode.DELETE) {
                    if (undoEmojiReplacement(ic, replacement)) {
                        return
                    }
                } else if (key.code != KeyCode.SPACE && key.code != KeyCode.ENTER) {
                    emojiReplacement = null
                }
            }
            // A-07: a plain backspace tap immediately after an autocorrect commit restores the typed word.
            if (undoTyped != null) {
                when (key.code) {
                    KeyCode.DELETE -> {
                        // D-348: when double-tap-backspace-undo is on, a single Backspace at the armed tail
                        // is a no-op (the key re-flashes as a visual hint "press again"); only a second
                        // Backspace within the doubleTapDelayMs window fires the revert. Trailing whitespace
                        // beyond the armed tail is still consumed ordinarily by the first press. When off,
                        // the original single-Backspace revert behaviour (D-286/D-277 below) is unchanged.
                        val now = SystemClock.uptimeMillis()
                        val isDoubleTap = now - lastBackspaceTime <= settings.doubleTapDelayMs
                        lastBackspaceTime = now
                        if (settings.doubleTapBackspaceUndo) {
                            if (isDoubleTap) {
                                // Double-tap: fire the revert. The first tap (below) deleted the
                                // delimiter as an ordinary single-character delete, so the armed tail's
                                // own delimiter is gone — performAutocorrectUndo's allowConsumedDelimiter
                                // path re-checks against just undoCommitted alone in that case.
                                // D-269: a reclaim triggered by the first tap's onUpdateSelection may have
                                // re-entered composing for the committed word — finish it first so the
                                // deleteSurroundingText/commitText below operate on clean, non-composing
                                // text (an active composing span would cause commitText to re-insert the
                                // committed word alongside the typed one, duplicating it).
                                if (composing.isNotEmpty()) {
                                    ic.finishComposingText()
                                    clearComposing()
                                }
                                if (!performAutocorrectUndo(ic, allowConsumedDelimiter = true)) {
                                    handleBackspace(ic)
                                }
                                return
                            }
                            // Single tap: an ordinary single-character delete — no revert, no no-op.
                            // D-358: undoDelimiter is not always whitespace - a word can be committed
                            // directly by a punctuation mark (e.g. a period), and checking only "is the
                            // preceding character whitespace" wrongly treated that punctuation as real
                            // content and closed the window on this very first tap, before a second tap
                            // ever got a chance to fire the revert. Checked against the full armed tail
                            // instead (mirrors the atArmedTail check in the non-double-tap branch below):
                            // still exactly at undoCommitted+undoDelimiter (the delimiter not yet touched,
                            // whatever character it is) or genuinely extra whitespace typed beyond it (an
                            // A-12 auto-space, a manual extra Space/Enter) both keep the window armed;
                            // anything else (already eating into the committed word itself, or unrelated
                            // text) closes it.
                            val armedTail = undoCommitted + undoDelimiter
                            val atArmedTail = ic.getTextBeforeCursor(armedTail.length, 0)?.toString() == armedTail
                            if (atArmedTail || ic.getTextBeforeCursor(1, 0)?.singleOrNull()?.isWhitespace() == true) {
                                handleBackspace(ic)
                            } else {
                                clearUndo()
                                handleBackspace(ic)
                            }
                            return
                        }
                        // D-286: only whitespace *beyond* the armed undoCommitted+undoDelimiter tail (an
                        // extra Space/Enter pressed after the commit, while the window stayed open) is
                        // pre-consumed ordinarily here - checked by comparing the real document against that
                        // exact tail first. D-277's own single-character "is the preceding char whitespace"
                        // check could not tell that apart from undoDelimiter's own whitespace (a plain " "
                        // word delimiter, the overwhelmingly common case, or the split-commit delimiter
                        // exactly the same way): it pre-consumed *that* too on the very first Backspace,
                        // after which performAutocorrectUndo()'s own ground-truth check - which still expects
                        // undoDelimiter's own character to be there - could never match again, permanently
                        // discarding an otherwise perfectly live window. Only genuinely extra whitespace still
                        // falls through to the ordinary single-character delete below; once the caret is
                        // already exactly adjacent to the armed tail, the very first Backspace reverts
                        // directly, matching A-07's own "a backspace issued after the commit restores the
                        // originally typed text" (§7).
                        val armedTail = undoCommitted + undoDelimiter
                        val atArmedTail = ic.getTextBeforeCursor(armedTail.length, 0)?.toString() == armedTail
                        if (!atArmedTail && ic.getTextBeforeCursor(1, 0)?.singleOrNull()?.isWhitespace() == true) {
                            handleBackspace(ic)
                        } else if (!performAutocorrectUndo(ic)) {
                            // D-277: the window turned out to be stale (already discarded by
                            // performAutocorrectUndo() itself) - this Backspace still has to do *something*
                            // sensible with the keystroke rather than silently no-op, exactly like it would
                            // have if undoTyped had never been armed in the first place.
                            handleBackspace(ic)
                        }
                        return
                    }
                    // D-265: Space/Enter must not foreclose the undo window - only the next genuine
                    // non-whitespace character should, mirroring A-11/D-248's own "survives any number of
                    // intervening keystrokes, consumed only by the one that actually matters" shape. An
                    // accidental Enter reaching for Backspace instead must not permanently lose the revert.
                    KeyCode.SPACE, KeyCode.ENTER -> Unit
                    else -> clearUndo()
                }
            }
            when (key.code) {
                KeyCode.CHAR -> {
                    val raw = key.char ?: return
                    // A key is only alphabetic text when it actually lives on the letters surface - a Greek
                    // letter or other case-mapped glyph reused as a plain symbol on the calculator/catch-all
                    // pages (e.g. π, ƒ) is not a word-forming letter there, and must not be auto-capitalised
                    // or treated as continuing a composing word just because Char.isLetter() happens to be
                    // true for it.
                    val isWordLetter = raw.isLetter() && surface == InputSurface.LETTERS
                    // D-40: a digit typed between letters (composing non-empty) is almost certainly an unwanted
                    // key, so it is kept in the token and corrected like any other typo ("W8rt" -> "Wort");
                    // a leading or standalone digit keeps its normal delimiter behaviour.
                    // D-544: since the apostrophe has its own letters-surface key (D-512 §2.2/D-515), its
                    // character is an ordinary word character and must never be a commit character: exactly
                    // like a letter it composes into the token (a leading one too - "'s ist" composes as one
                    // fragment), participates in autocorrect/suggestions as a plain character of that token,
                    // and is learned as part of the whole word ("ist's", "sieht's"). The same surface guard
                    // as a letter applies, so an apostrophe reached through a long-press popup or the symbol
                    // page (a genuine quote use) keeps its delimiter behaviour. isWordLetter itself stays
                    // named apart only because the uppercasing below must stay letter-only (an apostrophe
                    // has no case).
                    val isWordChar = WordExtent.isWordChar(raw) && surface == InputSurface.LETTERS
                    val extendsToken = isWordChar || (raw.isDigit() && composing.isNotEmpty())
                    if (extendsToken) {
                        // D-87: a reclaim's own deleteSurroundingText() must not be allowed to reach the app as
                        // a standalone edit - batched together with the setComposingText/setSelection that
                        // follow, the app coalesces all three into one update and reports only the final,
                        // consistent selection. Unbatched, its own onUpdateSelection callback can arrive after
                        // composing/composingAnchor have already advanced, so onUpdateSelection's ownEdit check
                        // (comparing against the now-current, not the delete-time, expected cursor) mismatches
                        // and wipes the token it is itself in the middle of building.
                        ic.beginBatchEdit()
                        try {
                            if (composing.isEmpty()) {
                                captureTokenContext(ic)
                                resetWordEndShift()
                                // D-29: a new word after the accepted suggestion keeps its leading space (correct);
                                // the eat-the-space rule was only for an immediately following punctuation.
                                pendingSuggestionSpace = false
                                // D-416: a letter starting a brand-new word materialises the deferred A-12
                                // space now, if one is genuinely pending right here - nothing was physically
                                // written when the punctuation mark itself committed, so this is the first
                                // point that actually needs the separator to exist. Read fresh from the real
                                // document rather than any stored flag.
                                // D-416-followup: shouldMaterializeSpace() also covers the explicit-lower-case
                                // override (see its own KDoc) - typing straight through a sentence-ending mark
                                // with Caps deliberately disarmed no longer forces a space in first.
                                // D-370: pendingSentenceMark() also sees the mark underneath a closing quote
                                // (e.g. `"Ja."` -> the new word after it), not only a bare mark directly before.
                                val pendingMark = pendingSentenceMark(ic.getTextBeforeCursor(2, 0)?.toString() ?: "")
                                // D-699: no space was owed in front of a text that is being replaced.
                                if (!replacesSelection && shouldMaterializeSpace(pendingMark, ic)) {
                                    ic.commitText(" ", 1)
                                }
                                // D-416: the pending state is resolved either way the instant a new word
                                // actually starts composing - clear the space-key dot immediately rather than
                                // leaving it lit until the whole word finishes (armShiftForNextWord is not
                                // called again until the next delimiter/commit, so nothing else would clear it).
                                keyboardView?.pendingSpaceIndicator = false
                                // D-62: the caret may sit inside (or against) an already-committed word - reclaim
                                // it so autocorrect/suggestions see the whole word, not just what gets typed from
                                // here.
                                reclaimSurroundingWord(ic, TapPoint(x, y, learned))
                            }
                            val ch = if (isWordLetter && isUpperArmed()) raw.uppercaseChar() else raw
                            noteTokenStart()
                            // T-05 / D-39 / D-62: keeps composingFlags/composingTaps in lockstep and lands the new
                            // character at the logical edit point (the end, unless a reclaim left a tail after it).
                            insertComposingChar(ch, ambiguity.kind, TapPoint(x, y, learned))
                            consumeShift()
                            updateComposing(ic)
                        } finally {
                            ic.endBatchEdit()
                        }
                        refreshSuggestions()
                    } else {
                        // Punctuation and a leading digit are delimiters; they finalise the current token.
                        // D-262: routed through a dedicated helper for the sentence-punctuation auto-space.
                        handlePunctuationDelimiter(ic, raw, replacesSelection)
                    }
                }
                
                KeyCode.SPACE -> {
                    // T-05: a space tapped in the upper band carries the letter inferred for a possible merge (A-06).
                    // D-119: finalizeAndCommit() itself splits at the caret when it is mid-word.
                    val inferred = ambiguity.inferredChar.takeIf { ambiguity.kind == TapAmbiguity.LETTER_AMBIGUOUS }
                    // D-670: the double-space → period gesture. The first Space behaves exactly as
                    // today in every case; this second Space press is reinterpreted as a period commit
                    // only when the whole trigger contract holds (C-29 on, field gates pass, the
                    // window from the last space write is open, the document genuinely trails the
                    // written space with a word character before it, nothing composing, no T-05
                    // ambiguity) - see DoubleSpacePeriodPolicy for the guard order and rationale.
                    // The conversion deletes the trailing space and feeds '.' through the ordinary
                    // punctuation path, so the post-gesture document is byte-identical to a manually
                    // typed period: the D-416 pending auto-space arms (the space-key dot lights - the
                    // gesture's own visible confirmation), the §6 sentence-start capital arms live,
                    // D-651 cuts the n-gram chain, D-370's closing-quote carry applies, and the
                    // non-whitespace commit closes any A-07/D-348 window still armed by the preceding
                    // word's commit (D-265's foreclosure rule inside finalizeAndCommit). Because the
                    // char before the mark is a word character, handlePunctuationDelimiter's own
                    // pending-materialisation branch no-ops here. pendingSuggestionSpace is disarmed
                    // before the call: in the chip case the deleted space IS the armed one, and D-29's
                    // space-eater (keyed on the flag inside finalizeAndCommit) must not delete a second
                    // character behind this code's own pre-delete.
                    val now = SystemClock.uptimeMillis()
                    val lookback = if (composing.isEmpty()) ic.getTextBeforeCursor(2, 0)?.toString() ?: "" else ""
                    if (DoubleSpacePeriodPolicy.shouldConvert(
                            featureEnabled = settings.doubleSpacePeriod,
                            fieldAllowsConversion = !isVerbatimField && !isPasswordField,
                            withinWindow = lastSpaceWriteTime != 0L && now - lastSpaceWriteTime <= settings.doubleTapDelayMs,
                            trailingChar = lookback.getOrNull(lookback.length - 1),
                            charBeforeTrailing = lookback.getOrNull(lookback.length - 2),
                            composingEmpty = composing.isEmpty(),
                            letterAmbiguousTap = ambiguity.kind == TapAmbiguity.LETTER_AMBIGUOUS
                        )
                    ) {
                        ic.beginBatchEdit()
                        try {
                            pendingSuggestionSpace = false
                            suppressNextReclaimSpaceReset = true
                            ic.deleteSurroundingText(1, 0)
                            handlePunctuationDelimiter(ic, '.')
                            // D-700: a period may continue an address and so owes no space, but here a sentence has ended.
                            if (addressActive) {
                                finalizeAndCommit(ic, " ")
                            }
                        } finally {
                            ic.endBatchEdit()
                        }
                        // The document no longer trails a written space - the next Space press is a
                        // fresh first press (the document read would refuse anyway: it trails the
                        // period now).
                        lastSpaceWriteTime = 0L
                        // D-670 tip: armed at the first successful conversion - the demonstration is
                        // the lesson (the D-619/D-647 discipline), never at the settings switch.
                        maybeArmFeatureTip(
                            FeatureTipId.DOUBLE_SPACE_PERIOD,
                            getString(R.string.d670_tip_double_space_period_chip)
                        )
                    } else {
                        // D-416: an explicit Space right after sentence punctuation needs no special handling any
                        // more - nothing was physically inserted for the deferred model to double up on, so this
                        // is simply an ordinary Space press (formerly D-262's own empty-delimiter special case).
                        finalizeAndCommit(ic, " ", inferred)
                        // D-670: this just-written space arms the gesture's window - it is the valid
                        // "first space" a fast second press converts.
                        lastSpaceWriteTime = now
                    }
                }
                
                KeyCode.ENTER -> handleEnter(ic)
                
                KeyCode.DELETE -> handleBackspace(ic)
                
                KeyCode.SHIFT -> handleShift()
                
                // L-03 / D-507 / D-531: the combined key's slot carries the `!?#` special-characters-page
                // toggle, or - when the combined-key setting says so - opens the emoji panel (the same
                // [InputSurface.EMOJI] switch the §48 extra-row button drives, so every entry point shares
                // one choke point). In the "off" mode the key is hidden and never dispatches;
                // [PanelNavigation.onCombinedKeyTap]'s default keeps the ordinary toggle for that
                // unreachable case.
                KeyCode.SYMBOL -> {
                    val page = PanelNavigation.onCombinedKeyTap(surface, settings.combinedKeyMode)
                    setSurface(page.surface, targetSymbolPage = page.symbolPage)
                }
                
                // D-555: the dedicated bottom-row emoji key opens the panel through the same one
                // choke point as the extra-row button and the combined key's emoji mode above, so
                // the D-507 rules apply identically (the panel always brings the extra row with it,
                // D-472's return button stays reachable). No toggle check: the keyboard view is
                // GONE while the panel shows, so the key can never be tapped while it is open.
                KeyCode.EMOJI -> setSurface(InputSurface.EMOJI)
                
                // L-03: the symbol pages' "ABC" keys return to letters (page 1's column key, and -
                // D-635 - page 2's own key, which was the `?123` hop on to the number layer before
                // the number layer left the manual chain).
                KeyCode.LETTERS -> setSurface(InputSurface.LETTERS)
                
                // §53 (D-103/D-104): a multi-character key (e.g. the calculator page's sin/deg) commits its
                // own label verbatim, exactly like any other symbol - finalising whatever token was in
                // progress first, never extending it.
                KeyCode.TEXT -> finalizeAndCommit(ic, key.label)
            }
        } finally {
            diag("AdaptKeyHaptics") {
                "handleKey: key=${key.code}${key.char?.let { " '$it'" } ?: ""} t=$handledAt processed in " +
                    "${SystemClock.uptimeMillis() - handledAt}ms editorReads=${editorIpc.reads - ipcReadsAtStart} " +
                    "fullExtracts=${editorIpc.fullExtracts - ipcFullExtractsAtStart}"
            }
        }
    }
    
    /**
     * D-61: handles the Enter key. In a real multi-line field it inserts a newline as before. In a
     * single-line field it commits the pending word and then submits, honouring the editor's requested IME
     * action (Go / Search / Send / Done) via [InputConnection.performEditorAction]; when the field declares no
     * action (e.g. a browser address bar) a real Enter key event is sent, which such fields treat as submit.
     * This replaces the old unconditional committing of a literal `\n`, which many search / URL fields
     * ignored, so Enter appeared to do nothing.
     */
    private fun handleEnter(ic: InputConnection) {
        // D-416: the former D-270 guard (removing a still-pending auto-space before the newline, so it
        // would not dangle at the end of the line) is gone, not merely simplified - the deferred model never
        // physically writes that space in the first place, so there is nothing here to remove; a bare
        // sentence-punctuation mark simply stays as the last character of the line, exactly as if the user
        // had pressed Enter right after any other ordinary character.
        val editorInfo = currentInputEditorInfo
        val imeOptions = editorInfo?.imeOptions ?: 0
        val action = imeOptions and EditorInfo.IME_MASK_ACTION
        val noEnterAction = (imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        val hasRealAction = !noEnterAction && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED
        val multiLine = ((editorInfo?.inputType ?: 0) and InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        // D-393: MULTI_LINE alone is not a reliable "this field wants a literal newline" signal - confirmed
        // from a real device log that the Google Play Store's own search field sets it despite being a
        // single-line, submit-on-enter search box, silently swallowing Enter as a newline before the action
        // handling below was ever reached. A field that declares a genuine action (Go/Search/Send/Done)
        // without opting out via IME_FLAG_NO_ENTER_ACTION always submits on Enter now, MULTI_LINE or not; a
        // field wanting real newlines despite having its own action button elsewhere (e.g. a chat app's
        // multi-line compose box) already sets that flag for exactly this purpose, so it is unaffected.
        if (multiLine && !hasRealAction) {
            finalizeAndCommit(ic, "\n")
            // D-651: the same n-gram cut as a committed sentence terminator - a deliberate line break
            // also begins a new sentence (§6 rule 2), so the next line's first word must not learn a
            // bigram/trigram against the previous line's last word. [sentenceStartBefore] answers the
            // question for the committed newline exactly the way the capitalisation arming inside the
            // commit above already did: a comma-terminated line (the C-10 salutation, default on) keeps
            // the chain. [finalizeAndCommit]'s own render pass ran with the old context; this refresh
            // re-renders the empty-composing bar with it cleared.
            if (sentenceStartBefore(ic)) {
                previousWord = null
                previousPreviousWord = null
                showSuggestions()
            }
            return
        }
        // Single-line field, or a multi-line one with a real action it did not opt out of: commit the
        // pending word without a newline, then submit.
        finalizeAndCommit(ic, "")
        // D-142: a login field's value is typically finished right here (Enter/"Weiter"/"Login"), before
        // the app's own submit action can navigate away or clear the field.
        captureCredentialIfLoginField(ic)
        if (hasRealAction) {
            ic.performEditorAction(action)
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        }
    }
    
    /**
     * Handles a long-press (L-05 / L-06 secondary symbols: finalises the current token, so a held key
     * mid-word commits the word first, then commits the symbol exactly like typing a delimiter; L-03:
     * holding the combined emoji / ?123 key switches straight to the numeric/symbol layer; §31: holding
     * the calculator's minus key flips the sign of the number before the caret instead of committing text;
     * or G-06: holding the Shift key engages Caps Lock).
     */
    private fun handleLongPress(key: Key) {
        // D-489: a long-press is its own intent (Caps Lock on Shift, a sign flip or symbol commit on a CHAR
        // key, a layer switch on SYMBOL) and breaks G-05's double-tap pair exactly like any other keystroke
        // on a non-Shift key - a Shift tap followed by a long-press followed by another quick tap must not
        // toggle the word's case. D-670: the same applies to the double-space window - a long-press is a
        // keystroke on another key.
        lastShiftTime = 0L
        lastSpaceWriteTime = 0L
        when (key.code) {
            KeyCode.CHAR -> {
                if (key.char == SymbolLayout.MINUS_SIGN) {
                    val ic = currentInputConnection ?: return
                    clearUndo()
                    flipSignBeforeCaret(ic)
                    return
                }
                val symbol = key.hint ?: return
                val ic = currentInputConnection ?: return
                clearUndo()
                commitLongPressSymbol(ic, symbol, key.code)
            }
            
            KeyCode.SHIFT -> {
                val view = keyboardView ?: return
                view.capsLock = true
                view.shifted = false
            }
            
            // D-507: a long-press must never leak the symbol-layer function into a key whose slot carries
            // something else now - only the genuine `!?#` mode switches; emoji/off are a deliberate no-op
            // (unreachable in practice: "off" hides the key, and the emoji glyph has no long-press action
            // of its own, but [KeyboardLayout.hasLongPressAction] is still true for KeyCode.SYMBOL).
            // D-531: the shortcut goes straight to the number layer (page 1). D-635: the user kept this
            // long-press deliberately ("kann mal praktisch sein") - with the up-swipe retired and the
            // `?123` hop gone, it is the number layer's one manual route.
            KeyCode.SYMBOL -> {
                if (settings.combinedKeyMode == CombinedKeyMode.SYMBOL) {
                    val page = PanelNavigation.onSwitchToSymbols()
                    setSurface(page.surface, targetSymbolPage = page.symbolPage)
                }
            }
            
            else -> Unit
        }
    }
    
    // D-401-followup: complete rearchitecture around the user's own direct correction - this gesture
    // positions the caret directly and absolutely, never by stepping it incrementally through the
    // document's own text flow (see CursorControlGesture's own class KDoc for the full reasoning; three
    // earlier rounds of incremental-delta bugs, echo races, and clamp edge cases all trace back to the old
    // "apply a delta, clamp, hope it stays consistent" model). cursorControlOriginColumn is the column
    // (characters from line start) the caret was actually at when the gesture last established its own
    // origin (arm time, or any later re-touch) - characters (the *total* signed offset from that same
    // origin, from CursorControlGesture.stepsFor()) is added to it fresh on every single move and
    // re-clamped to whichever line is currently active, never accumulated. cursorControlAppliedLines is the
    // one piece of real incremental state left, and only because a line change genuinely has to walk the
    // real InputConnection one line at a time to discover each line's own bounds - it tracks how many of
    // the gesture's own total line-offset have actually been walked so far. cursorControlPosition is simply
    // "where is the real caret right now" (needed since every InputConnection text read is relative to it,
    // never to an arbitrary offset), never overwritten by a later onUpdateSelection echo - see that
    // callback's own note on why that raced. cursorControlAnchor is the fixed end of the selection range,
    // frozen the moment Stage 2 begins.
    private var cursorControlSessionActive = false
    private var cursorControlPosition = 0
    private var cursorControlAnchor = 0
    private var cursorControlOriginColumn = 0
    private var cursorControlAppliedLines = 0
    
    // D-401-followup (§473): the screen-space model's own state - see driveCursorControlServo() for the
    // loop and VisualCaretServo's own class KDoc for why it is a loop at all. cursorControlOrigin{X,Y} is
    // where the caret was *drawn* when the current drag began (arm time, or any later re-touch), which the
    // finger's own travel is added to; it is only knowable once the editor has actually reported a caret
    // position, hence the separate "known" flag rather than a sentinel value. cursorControlTarget{X,Y} is
    // the point the caret is currently being driven towards, kept between moves so that a report arriving
    // while the finger holds still can carry on converging on it. cursorControlServoPasses caps how many
    // proposals one target may produce, so a pathological editor cannot turn the loop into a livelock.
    private val cursorControlServo = VisualCaretServo()
    private var cursorControlOriginX = 0f
    private var cursorControlOriginY = 0f
    private var cursorControlOriginKnown = false
    private var cursorControlTargetX = 0f
    private var cursorControlTargetY = 0f
    private var cursorControlTargetActive = false
    private var cursorControlServoPasses = 0
    
    // D-516/G-09: the glide session's own state. glideSessionActive spans one claimed stroke (claim
    // to commit/cancel) and gates the ordinary suggestion pipeline off the bar; glideGeneration
    // supersedes in-flight live-recognition passes (the cooperative-cancellation pattern: a stale
    // result is dropped instead of racing the preview); glideCandidates is the latest session's
    // ranked list, rewritten by every live pass and consumed at release. D-533 removed the former
    // lazy auto-space pair (the one-shot flag + last-committed-word). D-536: the release commits
    // NOTHING any more - it resolves the word and parks it in glidePendingCommit; the physical
    // commit happens at the next word boundary (the next stroke's claim, an ordinary delimiter, or
    // an explicit chip accept), so the lifted word stays a correctable composing preview.
    private val glideExecutor = Executors.newSingleThreadExecutor()
    private var glideSessionActive = false
    
    // Volatile: a live pass polls it on the glide executor to abandon itself once superseded (D-690).
    @Volatile
    private var glideGeneration = 0
    private var glideLayout: GlideKeyGeometry? = null
    
    /** D-695: serves one stroke, only on [glideExecutor]; it keeps the words between the stroke's end keys. */
    private var glideRecognizer: GlideRecognizer? = null
    
    /** D-695: the text before the stroke's word for the mini-LLM, or null if it is not to be asked. */
    private var glideText: String? = null
    private var glideCandidates: List<GlideCandidate> = emptyList()
    
    /**
     * D-536: the previous stroke's word, resolved at its release (casing incl. the pre-armed Shift's
     * first-character spend, and the learn flag - the D-517 rules), waiting for its boundary commit.
     * The preview stays a live composing token the whole time - editable via Backspace (which drops
     * the pending), replaceable via a chip tap, committable by Space/punctuation/Enter (which
     * finalize the composing token anyway) or by the next stroke's claim. null when nothing is
     * pending.
     */
    private var glidePendingCommit: GlidePendingCommit? = null
    
    private data class GlidePendingCommit(val word: String, val learn: Boolean)
    
    /**
     * D-690: the released stroke's definitive pass over ALL its points, while its result is still outstanding.
     * Until then the last live pass's word is the pending one. Dropped together with the pending word, so a late
     * result never overwrites anything; a word boundary settles it first ([finalizePendingGlideCommit]).
     */
    private var glideFinalPass: GlideFinalPass? = null
    
    /**
     * @param task the recognition over the complete stroke
     * @param inferredSequence the stroke's inferred letter sequence, the unknown-word fallback
     * @param upperArmed whether Shift was armed at the release (it is spent there)
     * @param preview the composing text at the release - a result only applies while it is unchanged
     * @param text D-695: the text before the word if the mini-LLM may be asked, else null
     */
    private class GlideFinalPass(
        val task: FutureTask<List<GlideCandidate>>,
        val inferredSequence: String,
        val upperArmed: Boolean,
        val preview: String,
        val text: String?
    ) {
        
        /** D-695: the word the mini-LLM prefers to the stroke's best one. */
        var choice: String? = null
        
        /** The words shown and the word parked once the pass was applied; the parked one tells whether a late answer still matters. */
        var results: List<GlideCandidate> = emptyList()
        var pending: GlidePendingCommit? = null
        
        /** @return the words with the preferred one in front */
        fun ranked(): List<GlideCandidate> = results.sortedByDescending { it.word == choice }
    }
    
    // D-401-followup: the newline-based fallback path's own de-duplication, now that the view reports every
    // motion event rather than only the ones that changed these totals (the screen-space path needs the
    // unquantised ones in between). Purely an optimisation - applying the same totals twice is harmless by
    // construction in the direct-positioning model, just pointless work and log noise.
    private var cursorControlLastAppliedCharacters = Int.MIN_VALUE
    private var cursorControlLastAppliedLines = Int.MIN_VALUE
    
    // D-401-followup: the newest totals the view has reported, whichever path consumed them - needed only
    // to hand a drag over from the screen-space path to the newline-based one when Stage 2 begins mid-drag.
    // The fallback's own formula is "origin column + total characters", so its origin has to be re-based
    // onto wherever the servo actually left the caret, or the handover would jump.
    private var cursorControlLatestCharacters = 0
    private var cursorControlLatestLines = 0
    
    private val cursorControlListener = object : AdaptKeyboardView.OnCursorControlListener {
        override fun onCursorControlArmed() {
            cursorControlSessionActive = true
            casus.forget()
            cursorControlPosition = liveSelectionEnd
            cursorControlAnchor = cursorControlPosition
            cursorControlAppliedLines = 0
            currentInputConnection?.let { cursorControlOriginColumn = currentColumn(it) }
            resetCursorControlServo(forgetLayout = true)
            // D-401-followup: cancels whatever was left over from typing right before the long-press - the
            // refreshSuggestions()/showSuggestions() gates below already stop any of these from ever
            // touching the bar while the gesture is active, but there is no reason to still let the
            // now-pointless background computation run at all (the user's own "keine Chips berechnet
            // werden" request, taken literally).
            handler.removeCallbacks(resortRunnable)
            handler.removeCallbacks(reclaimEnabledRunnable)
            handler.removeCallbacks(reclaimWordAtCaretRunnable)
            handler.removeCallbacks(expensiveSuggestionRunnable)
            startCursorAnchorInfoUpdates()
            showCursorControlHint(CursorControlGesture.Stage.CURSOR)
        }
        
        override fun onCursorControlReTouched() {
            // D-401-followup: a fresh drag origin - the column/line-offset reference this mechanism adds
            // the gesture's own total (dx, dy)-derived offset to must reset here too, to wherever the caret
            // actually is right now, exactly like onCursorControlArmed() establishes it the first time.
            cursorControlAppliedLines = 0
            currentInputConnection?.let { cursorControlOriginColumn = currentColumn(it) }
            // D-401-followup: a re-touch re-anchors *where the finger started*, exactly like lifting and
            // re-placing a mouse - but deliberately keeps everything the servo has learned about this
            // field's own layout (forgetLayout = false), since that is a property of the text on screen and
            // not of any one drag. Re-touching therefore now makes the gesture more accurate rather than
            // resetting its knowledge, the opposite of the newline-based model, where each re-touch
            // re-established a guessed column reference from scratch.
            resetCursorControlServo(forgetLayout = false)
        }
        
        override fun onCursorControlMove(stage: CursorControlGesture.Stage, characters: Int, lines: Int, dx: Float, dy: Float) {
            applyCursorControlMove(stage, characters, lines, dx, dy)
        }
        
        override fun onCursorControlStageChanged(stage: CursorControlGesture.Stage) {
            if (stage == CursorControlGesture.Stage.SELECTION) {
                cursorControlAnchor = cursorControlPosition
                // D-401-followup (§473): Stage 2 runs on the newline-based path even when Stage 1 ran on the
                // screen-space one, so its "origin column + total characters" reference is re-based here onto
                // wherever the caret actually ended up - the drag's own totals keep counting from the touch
                // origin, and without this the first Stage 2 move would jump back to what those totals meant
                // under the other model.
                currentInputConnection?.let { cursorControlOriginColumn = currentColumn(it) - cursorControlLatestCharacters }
                cursorControlAppliedLines = cursorControlLatestLines
                cursorControlLastAppliedCharacters = Int.MIN_VALUE
                cursorControlLastAppliedLines = Int.MIN_VALUE
                cursorControlTargetActive = false
            }
            showCursorControlHint(stage)
        }
        
        override fun onCursorControlSelectionReleased() {
            val ic = currentInputConnection ?: return
            ic.setSelection(cursorControlPosition, cursorControlPosition)
        }
        
        override fun onCursorControlEnded() {
            cursorControlSessionActive = false
            stopCursorAnchorInfoUpdates()
            resetCursorControlServo(forgetLayout = true)
            // D-401: the user's own explicit call - the gesture never touches composing state itself, so
            // ending it simply resyncs the ordinary suggestion bar from whatever composing/caret state
            // already is, exactly like any other external caret move already would.
            // D-694: the finger is off the space bar, so the caret rests now.
            caretRests = true
            val hadNoWord = composing.isEmpty()
            if (hadNoWord && selectionCollapsed && !reclaimOnCaretMoveSuppressed) {
                // The first move of the gesture let go of the word, and its further moves took up no other one.
                reclaimWordAtCaret()
            }
            if (!hadNoWord || composing.isEmpty()) {
                refreshSuggestions()
            }
            caretRests = false
            handler.removeCallbacks(reclaimEnabledRunnable)
            handler.postDelayed(reclaimEnabledRunnable, RECLAIM_DEBOUNCE_MS)
        }
    }
    
    /**
     * D-516/G-09: the glide stroke lifecycle's service half - see the session methods below
     * ([startGlideSession]/[scheduleGlideRecognition]/[finishGlideSession]/[discardGlidePreview]).
     * The view owns touch, classification and trail; this object only receives the already-classified
     * events and owns recognition plus every composing/commit side.
     */
    private val glideListener = object : AdaptKeyboardView.OnGlideListener {
        override fun onGlideStrokeStarted() {
            startGlideSession()
        }
        
        override fun onGlideUpdate(points: List<GlidePoint>) {
            scheduleGlideRecognition(points)
        }
        
        override fun onGlideReleased(points: List<GlidePoint>, inferredSequence: String) {
            finishGlideSession(points, inferredSequence)
        }
        
        override fun onGlideCancelled() {
            discardGlidePreview()
        }
    }
    
    /**
     * D-516/G-09: a stroke just claimed - the session starts. D-536: FIRST the previous stroke's
     * pending word commits (the boundary the deferred-commit model is built on: the word becomes real
     * text at the moment the next word begins, with its trailing space so the new word starts fresh -
     * and the space armed for a following punctuation to eat, D-29-style), then the ordinary
     * fresh-token steps ([captureTokenContext]/[resetWordEndShift]/[reclaimSurroundingWord] - the
     * reclaim with no tap of its own, the long-press-letter precedent: a glide stroke is never tap
     * data). The composing token itself is seeded only once the first candidate result arrives, so a
     * stroke that dies before any result (a second finger, a cancel) never touched the document.
     */
    private fun startGlideSession() {
        val ic = currentInputConnection ?: return
        glideSessionActive = true
        glideGeneration++
        glideCandidates = emptyList()
        glideLayout = keyboardView?.glideKeyGeometry()
        diag("AdaptKeyGlide", "sessionStart")
        // A fresh token starts clean - but BEFORE the boundary commit below re-arms the flag with its
        // own trailing space (the previous eager ordering wiped it again).
        pendingSuggestionSpace = false
        keyboardView?.pendingSpaceIndicator = false
        finalizePendingGlideCommit(ic)
        settleShiftForSelection()
        captureTokenContext(ic)
        resetWordEndShift()
        if (composing.isEmpty() && !selectionCollapsed && !ic.getSelectedText(0).isNullOrEmpty()) {
            // D-699: the first preview replaces exactly the selection. A reclaim would take the rest of a partly selected word.
            composingAnchor = liveSelectionStart
            tokenEndFollowerKnown = false
        } else {
            reclaimSurroundingWord(ic, null)
        }
        glideRecognizer = glideLayout?.let { GlideRecognizer(dictionaryStore, it, diacriticFoldingFor(activeLanguage)) }
        glideText = if (canAskLlm { it.llmGlideLead() != null }) textBeforeToken() else null
        glideText?.let { text ->
            // Lets the model read the text while the finger is still moving; at the release only the words are left to compare.
            keepLlmWarm()
            runLlm { scoreForms(text, listOf(GLIDE_WARM_UP_WORD), LlamaNwpEngine.SCORE_LIMIT_MS) }
        }
    }
    
    /**
     * D-536: the pending glide word's boundary commit - word + trailing space in one write through
     * the chip-commit machinery ([suggestionTrailingSpace], the armed [pendingSuggestionSpace] so an
     * immediately following sentence punctuation eats the space per D-29, and D-123's suppress guard
     * keeping this commit's own reclaim echo from clearing the flag). Called at every boundary:
     * the next stroke's claim, a typed letter/digit/punctuation, Space, Enter, or the pinned
     * candidate chip's explicit accept. No-op without a pending word. D-690: a definitive pass still
     * running is waited for first, at most [GLIDE_FINAL_PASS_MAX_WAIT_MS].
     */
    private fun finalizePendingGlideCommit(ic: InputConnection) {
        glideFinalPass?.let { settleGlideFinalPass(it) }
        val pending = glidePendingCommit ?: return
        glidePendingCommit = null
        if (composing.isEmpty()) {
            // The preview was torn down meanwhile (a caret-move reclaim, a field edge) - the word is
            // already gone as a token; committing the stored form now would insert a ghost.
            diag("AdaptKeyGlide", "boundaryCommit: dropped - composing already empty")
            return
        }
        val trailingSpace = suggestionTrailingSpace(ic)
        ic.commitText(pending.word + trailingSpace, 1)
        clearComposing()
        if (pending.learn) {
            learnWord(pending.word)
        }
        notifySuggestionAccepted(pending.word)
        pendingSuggestionSpace = trailingSpace.isNotEmpty()
        // D-670: this just-written trailing space is a valid "first space" of the double-space
        // gesture - a fast Space press right after it converts it (see DoubleSpacePeriodPolicy).
        if (trailingSpace.isNotEmpty()) noteSpaceWritten()
        suppressNextReclaimSpaceReset = true
        diag(
            "AdaptKeyGlide",
            "boundaryCommit: word=${pending.word} learned=${pending.learn} trailingSpace=${trailingSpace.isNotEmpty()}"
        )
    }
    
    /**
     * D-516/G-09: one throttled live-recognition request (the view already throttles to
     * [GlideGestureController.UPDATE_THROTTLE_MS]). Runs on the single-thread glide executor - the
     * store-backed recognizer is the same shape of work the suggestion provider's background passes
     * do - and posts the result back to the main thread, where a superseded generation (a newer
     * request, or the session already over) is dropped instead of racing the preview. D-534: the
     * request and its posted result are logged (the result on the main thread, where `diag()`'s
     * password guard reads consistent field state), so a repro shows the whole recognition flow -
     * what went in, what came out, what was superseded.
     */
    private fun scheduleGlideRecognition(points: List<GlidePoint>) {
        val recognizer = glideRecognizer ?: return
        val trace = GlideTrace.resample(points) ?: return
        val generation = ++glideGeneration
        val previous = previousWord
        val previousPrevious = previousPreviousWord
        diag(
            "AdaptKeyGlide",
            "recognize: gen=$generation resampled=${trace.points.size} arcPx=${trace.arcLength.toInt()} " +
                "prev=$previous prevPrev=$previousPrevious"
        )
        glideExecutor.execute {
            val results = recognizer.candidates(
                trace, previous, previousPrevious, isCancelled = { generation != glideGeneration }
            )
            handler.post {
                if (generation != glideGeneration || !glideSessionActive) {
                    diag("AdaptKeyGlide", "superseded: gen=$generation (current=$glideGeneration active=$glideSessionActive)")
                    return@post // superseded while in flight
                }
                glideCandidates = results
                diag(
                    "AdaptKeyGlide",
                    "candidates: gen=$generation n=${results.size} " + results.take(3).joinToString(" ") {
                        "${it.word}(${it.score.toInt()}/${it.geometricCost.toInt()})"
                    }
                )
                applyGlidePreview(results)
            }
        }
    }
    
    /**
     * D-516/G-09: rewrites the composing token to the current top candidate - the ordinary
     * composing-rewrite path ([updateComposing]), the same mechanism every keystroke uses, so the
     * §1 invariants are untouched (the anchor was resolved at claim; no new commit/teardown path
     * exists). No candidates yet (the very first request still in flight): nothing is shown and
     * nothing is written.
     */
    private fun applyGlidePreview(results: List<GlideCandidate>, choice: String? = null) {
        val ic = currentInputConnection ?: return
        val top = results.firstOrNull() ?: return
        val word = top.word
        if (composing.isEmpty()) {
            composing.append(word)
            composingFlags.addAll(List(word.length) { TapAmbiguity.NONE })
        } else {
            composing.replace(0, composing.length, word)
            composingFlags.clear()
            composingFlags.addAll(List(word.length) { TapAmbiguity.NONE })
        }
        // composingTaps deliberately stays empty: a glide stroke has no tap data (plan §3, T-03) -
        // every tap-coordinate consumer already treats the length mismatch as "no candidates".
        composingCursor = composing.length
        updateComposing(ic)
        showGlideChips(results, choice)
    }
    
    /**
     * Shows the words of a stroke.
     *
     * @param results the words, the one in the preview first
     * @param choice D-695: the word the mini-LLM preferred; the letters that differ from the stroke's best word are amber
     */
    private fun showGlideChips(results: List<GlideCandidate>, choice: String?) {
        val replaced = results.filter { it.word != choice }.maxByOrNull { it.score }?.word
        // The pinned live candidate ahead of its alternates (plan §3: S-01/S-06 alternate-content
        // precedence, pushed directly past the ordinary pipeline like every other takeover).
        val chips = results.take(GLIDE_BAR_CANDIDATES).mapIndexed { index, candidate ->
            SuggestionController.DisplayItem(
                candidate.word,
                if (index == 0) SuggestionController.Kind.GLIDE_CANDIDATE else SuggestionController.Kind.NORMAL,
                candidate.word,
                fromLlm = candidate.word == choice,
                llmDiffStart = if (candidate.word == choice && replaced != null) Tier3OriginMarking.diffStart(replaced, candidate.word) else -1
            )
        }
        // D-682: only for the finished stroke, as the word still changes during it.
        setSuggestionBarItems(if (glideSessionActive) chips else withEmojiChip(chips))
        suggestionBar?.visibility = View.VISIBLE
    }
    
    /** Resolves the released stroke's word from [results] and parks it as pending (D-536); see [finishGlideSession]. */
    private fun resolveGlideRelease(results: List<GlideCandidate>, inferredSequence: String, upperArmed: Boolean) {
        val top = results.firstOrNull()
        val word = GlideCommitPolicy.resolve(
            top?.word, inferredSequence, composing.toString()
        ) { candidate -> capitalisation.capitalise(candidate, contextFor(composing.toString())) }
        // The pre-armed Shift spends itself on glide's first character exactly like on a typed one -
        // the live-only sentence-start capitalisation (D-405) materialises here, at the only place a
        // glide word has a "first keystroke". The same plain uppercaseChar() the CHAR handler uses.
        var cased = word.word
        if (cased.isNotEmpty() && cased[0].isLetter() && upperArmed && !cased[0].isUpperCase()) {
            cased = cased[0].uppercaseChar() + cased.substring(1)
        }
        if (composing.isEmpty() || cased.isEmpty()) {
            // No preview landed (yet), or the recognizer found nothing and inferred nothing.
            diag("AdaptKeyGlide", "release: nothing pending (top=${top?.word ?: "none"} inferred=$inferredSequence)")
            return
        }
        glidePendingCommit = GlidePendingCommit(cased, word.learn)
        diag(
            "AdaptKeyGlide",
            "release: pending word=$cased learned=${word.learn} top=${top?.word ?: "none"} " +
                "inferred=$inferredSequence n=${results.size}"
        )
        // The bar keeps exactly what the last preview pass left: the pinned candidate plus its
        // alternates - the correctable state the user explicitly asked for.
    }
    
    /**
     * D-516/G-09: the release - the plan's one definitive recognition pass (D-690: always over the
     * complete stroke, on the glide executor; the last live word stands in until
     * [settleGlideFinalPass] applies the result) and the
     * word's resolution via [GlideCommitPolicy] (D-440's gate on the live composing text), with the
     * pre-armed Shift capitalising the first character exactly like a typed one (D-405's live-only
     * rule, materialised at the only place a glide word has a first keystroke), no autocorrect/A-01
     * intervention, and the learn flag decided here (dictionary candidate learns, the unknown-word
     * fallback never does).
     * 
     * D-536: the release commits NOTHING - the resolved word parks in [glidePendingCommit] and the
     * composing preview stays exactly that: provisional, editable (Backspace drops the pending),
     * replaceable (the bar keeps the pinned candidate plus its alternates as chips), and committed
     * only at the next word boundary ([finalizePendingGlideCommit] - the next stroke's claim, a
     * delimiter, or the candidate chip's explicit accept). This is the user's own corrected commit
     * model, replacing D-533's commit-at-lift: "wenn ich den Finger absetze, darf das Wort keinesfalls
     * schon committet werden". The D-533 trailing-space commit moved to the boundary with it, and the
     * D-533 Space-swallow stays - it is what makes a habitual Space tap after the lift finalize the
     * word naturally (the finalize's own trailing space plus the tap's delimiter collapse into one).
     */
    private fun finishGlideSession(points: List<GlidePoint>, inferredSequence: String) {
        if (!glideSessionActive) {
            return
        }
        glideSessionActive = false
        glideGeneration++ // any still-in-flight live pass is now stale
        if (currentInputConnection == null) {
            glidePendingCommit = null
            diag("AdaptKeyGlide", "release: dropped - no input connection")
            return
        }
        clearUndo()
        pendingMergeChar = null
        val upperArmed = isUpperArmed()
        consumeShift()
        resolveGlideRelease(glideCandidates, inferredSequence, upperArmed)
        val recognizer = glideRecognizer ?: return
        val keyPitch = glideLayout?.minKeyPitch ?: return
        val trace = GlideTrace.resample(points) ?: return
        val store = dictionaryStore
        val previous = previousWord
        val previousPrevious = previousPreviousWord
        val pass = GlideFinalPass(
            FutureTask { recognizer.candidates(trace, previous, previousPrevious) },
            inferredSequence, upperArmed, composing.toString(), glideText
        )
        glideFinalPass = pass
        glideExecutor.execute {
            val startedAt = SystemClock.elapsedRealtime()
            pass.task.run()
            val passMs = SystemClock.elapsedRealtime() - startedAt
            val close = if (pass.text == null) {
                emptyList()
            } else {
                // The model does not know learned names. A word of the dictionary may be replaced, however often it was written.
                GlideChoice.closeWords(runCatching { pass.task.get() }.getOrDefault(emptyList()), keyPitch) { !store.isBundledWord(it) }
            }
            handler.post {
                diag("AdaptKeyGlide", "final: ms=$passMs close=$close")
                askAboutGlide(pass, close)
            }
        }
    }
    
    /**
     * D-695: lets the mini-LLM decide a close case. The preview waits for it a moment, so that it changes only once after the
     * release. A later answer still counts, see [onGlideChoice].
     *
     * @param pass the finished pass
     * @param close the words to compare, empty if there is nothing to decide
     */
    private fun askAboutGlide(pass: GlideFinalPass, close: List<String>) {
        val text = pass.text
        val lead = LanguageRulesRegistry.rulesFor(activeLanguage).llmGlideLead()
        if (close.isEmpty() || text == null || lead == null || glideFinalPass !== pass) {
            settleGlideFinalPass(pass)
            return
        }
        handler.postDelayed({ if (glideFinalPass === pass) settleGlideFinalPass(pass) }, GLIDE_CHOICE_HOLD_MS)
        runLlm {
            val spellings = GlideChoice.spellings(close)
            val scores = (scoreForms(text, spellings, LlamaNwpEngine.SCORE_LIMIT_MS) as? FormScores.Scored)?.values
            val choice = scores?.let { GlideChoice.better(close, spellings.zip(it).toMap(), lead) }
            handler.post { onGlideChoice(pass, choice) }
        }
    }
    
    /**
     * D-695: the mini-LLM's answer. In time it is applied together with the complete stroke. After that it still changes the
     * preview if that has not changed since the release, otherwise only the chips. A committed or edited word stays.
     *
     * @param pass the pass of the stroke
     * @param choice the better word, or null to keep the stroke's best one
     */
    private fun onGlideChoice(pass: GlideFinalPass, choice: String?) {
        pass.choice = choice
        diag("AdaptKeyGlide", "llm: choice=$choice late=${glideFinalPass !== pass}")
        if (glideFinalPass === pass) {
            settleGlideFinalPass(pass)
        } else if (choice != null && pass.pending != null && glidePendingCommit === pass.pending) {
            if (pass.results.first().word == pass.preview) {
                applyGlidePreview(pass.ranked(), choice)
                resolveGlideRelease(pass.ranked(), pass.inferredSequence, pass.upperArmed)
            } else {
                val ranked = pass.ranked()
                showGlideChips(listOf(ranked[1], ranked[0]) + ranked.drop(2), choice)
            }
        }
    }
    
    /**
     * D-690: applies the definitive pass of the released stroke - preview, chips and pending word follow the complete
     * stroke. Does nothing once [pass] was dropped (Backspace, chip tap, field change) or the preview changed. A pass
     * that finds nothing, fails or exceeds [GLIDE_FINAL_PASS_MAX_WAIT_MS] leaves the last live word pending. Only a
     * word boundary ever waits here; the posted call finds the result ready.
     */
    private fun settleGlideFinalPass(pass: GlideFinalPass) {
        if (glideFinalPass !== pass) {
            diag("AdaptKeyGlide", "final: superseded")
            return
        }
        glideFinalPass = null
        val results = try {
            pass.task.get(GLIDE_FINAL_PASS_MAX_WAIT_MS, TimeUnit.MILLISECONDS)
        } catch (e: TimeoutException) {
            diag("AdaptKeyGlide", "final: timed out")
            emptyList()
        } catch (e: ExecutionException) {
            diag("AdaptKeyGlide", "final: failed ${e.cause}", warn = true)
            emptyList()
        }
        if (results.isNotEmpty() && composing.toString() == pass.preview) {
            pass.results = results
            applyGlidePreview(pass.ranked(), pass.choice)
            resolveGlideRelease(pass.ranked(), pass.inferredSequence, pass.upperArmed)
            pass.pending = glidePendingCommit
        }
        // D-623: the stroke resolved to a real word - the "mein Wisch hat funktioniert" moment,
        // whatever path later commits it (the delimiter via finalizeAndCommit or the GLIDE_CANDIDATE
        // tap). Never reachable without the glide opt-in, so the tip cannot fire for users who
        // never turned glide on.
        glidePendingCommit?.let { maybeArmGlideTip(it.word) }
    }
    
    /**
     * D-516/G-09: the stroke died after candidates were already shown (a second finger, a system
     * cancel) - the preview is provisional text this session wrote, so it is removed outright
     * (never finishComposingText, which would keep it as real text the finger never chose; the
     * empty-write is the established delete-composing-content mechanism, and nothing is ever
     * re-inserted afterwards, which is the case D-383 guards against). D-534: logged with what the
     * preview had shown, so a repro distinguishes a discarded stroke from a committed one.
     */
    private fun discardGlidePreview() {
        glideSessionActive = false
        glideGeneration++
        val ic = currentInputConnection ?: run {
            diag("AdaptKeyGlide", "discard: reason=no_input_connection previewWas=${composing.toString()}")
            clearComposing()
            return
        }
        if (composing.isNotEmpty()) {
            ic.setComposingText("", 1)
        }
        diag("AdaptKeyGlide", "discard: previewWas=${composing.toString()}")
        clearComposing()
        setSuggestionBarItems(emptyList())
    }
    
    /**
     * D-401-followup: asks the target editor to report where it actually *draws* the caret, for as long as
     * one cursor-control gesture is running - the single piece of information the screen-space model is
     * built on, since it makes a soft wrap observable (as a jump in the caret's own y coordinate) without
     * the app's text layout ever being exposed.
     * 
     * Requested per gesture rather than permanently: an editor that honours this recomputes and reports on
     * every caret move, scroll and layout pass, which is real work for the target app and is of no use to
     * this keyboard at any other time.
     * 
     * Not every editor honours it (the return value says whether this one accepted at all, and some accept
     * and then report nothing). That needs no handling here - [applyCursorControlMove] simply keeps using
     * the newline-based model for as long as [cursorControlServo] has been told nothing.
     */
    private fun startCursorAnchorInfoUpdates() {
        val ic = currentInputConnection ?: return
        ic.requestCursorUpdates(InputConnection.CURSOR_UPDATE_IMMEDIATE or InputConnection.CURSOR_UPDATE_MONITOR)
    }
    
    /** D-401-followup: stops those reports again, so they cost the target app nothing between gestures. */
    private fun stopCursorAnchorInfoUpdates() {
        currentInputConnection?.requestCursorUpdates(0)
    }
    
    /**
     * D-401-followup: feeds each reported caret position into [cursorControlServo] as one "text offset N is
     * drawn at screen point (x, y)" fact, and drives the loop a step further towards its target.
     * 
     * **Only a collapsed selection is usable here, and that is a device-confirmed property of the reports
     * rather than caution** (§475): while a selection exists, the reported insertion marker sits at its
     * *anchor*, not at the end being dragged - so Stage 2's moving end is not observable at all, which is
     * why it stays on the newline-based model (see [applyCursorControlMove]).
     * 
     * Ignored entirely outside an active gesture, since [startCursorAnchorInfoUpdates] is the only caller
     * that ever asks for these reports in the first place.
     */
    override fun onUpdateCursorAnchorInfo(cursorAnchorInfo: CursorAnchorInfo?) {
        super.onUpdateCursorAnchorInfo(cursorAnchorInfo)
        if (!cursorControlSessionActive) {
            return
        }
        val info = cursorAnchorInfo ?: return
        val markerX = info.insertionMarkerHorizontal
        val markerTop = info.insertionMarkerTop
        val markerBottom = info.insertionMarkerBottom
        if (info.selectionStart != info.selectionEnd || markerX.isNaN() || markerTop.isNaN() || markerBottom.isNaN()) {
            return
        }
        // The reported marker is in the editor view's own coordinates; info.matrix maps it to screen
        // coordinates, which is the space this gesture's own finger deltas already live in.
        val screen = floatArrayOf(markerX, markerTop)
        info.matrix.mapPoints(screen)
        cursorControlServo.observe(info.selectionStart, screen[0], screen[1], screen[1] + (markerBottom - markerTop))
        if (!cursorControlOriginKnown) {
            cursorControlServo.currentObservation()?.let {
                cursorControlOriginX = it.x
                cursorControlOriginY = it.top + (it.bottom - it.top) / 2f
                cursorControlOriginKnown = true
            }
        }
        // D-401-followup: what makes this a closed loop rather than a one-shot estimate - a fresh report is
        // exactly the new information the previous proposal was missing, so the target is re-approached
        // here too, not only when the finger next moves. That is what lets the caret settle onto a target
        // while the finger is held completely still.
        if (cursorControlTargetActive) {
            driveCursorControlServo()
        }
    }
    
    /**
     * D-401-followup (§473): clears the screen-space model's own per-drag state. [forgetLayout] separates
     * the two genuinely different resets: a re-touch only re-anchors where the finger started, while arming
     * or ending the gesture also discards everything learned about the field's own text layout, which may
     * belong to an entirely different field by the time the gesture next arms.
     */
    private fun resetCursorControlServo(forgetLayout: Boolean) {
        if (forgetLayout) {
            cursorControlServo.reset()
        }
        cursorControlOriginKnown = false
        cursorControlTargetActive = false
        cursorControlServoPasses = 0
        cursorControlLastAppliedCharacters = Int.MIN_VALUE
        cursorControlLastAppliedLines = Int.MIN_VALUE
    }
    
    /**
     * D-401-followup (§473): one pass of the screen-space loop - ask [cursorControlServo] where the caret
     * should go to get closer to the target point, and put it there. Proposing nothing means "already
     * there", which is the loop's own termination condition; [CURSOR_CONTROL_SERVO_MAX_PASSES] is the
     * safety net for an editor whose reports never converge, so a pathological one costs a few wasted
     * `setSelection()` calls rather than a livelock.
     * 
     * The addressable range is derived from what can actually be read around the caret rather than assumed:
     * `getTextBeforeCursor()`/`getTextAfterCursor()` return however much text exists, so their lengths bound
     * the document exactly whenever it is shorter than the scan window, and harmlessly under-report it when
     * it is longer (the caret simply cannot be driven more than one window's worth in a single pass).
     */
    private fun driveCursorControlServo() {
        val ic = currentInputConnection ?: return
        val observed = cursorControlServo.currentObservation() ?: return
        if (cursorControlServoPasses >= CURSOR_CONTROL_SERVO_MAX_PASSES) {
            return
        }
        val before = ic.getTextBeforeCursor(CURSOR_CONTROL_LINE_SCAN_WINDOW, 0)?.length ?: return
        val after = ic.getTextAfterCursor(CURSOR_CONTROL_LINE_SCAN_WINDOW, 0)?.length ?: return
        val next = cursorControlServo.targetOffset(
            cursorControlTargetX,
            cursorControlTargetY,
            observed.offset - before,
            observed.offset + after
        ) ?: return
        cursorControlServoPasses++
        cursorControlServo.expect(next)
        cursorControlPosition = next
        ic.setSelection(next, next)
    }
    
    /**
     * D-401-followup (§473): routes the drag to whichever of the two models can actually serve it.
     * 
     * **The screen-space model** ([VisualCaretServo]) applies whenever the target app reports caret
     * coordinates and this drag has an origin to measure from - then the finger's own travel, scaled by
     * [CursorControlGesture.SCREEN_SPACE_GAIN_HORIZONTAL] and its own lower vertical counterpart, names a
     * point on screen and the caret is driven towards it.
     * That is the only one of the two that can express a *visible* line, so it is the one that matches what
     * the user is actually dragging against.
     * 
     * **The newline-based model below** is the fallback, unchanged, for an editor that reports nothing (and,
     * deliberately, for Stage 2 in every editor: while a selection exists, the reported insertion marker
     * sits at its *anchor* rather than at the end being dragged - device-confirmed in §475 - so Stage 2's
     * moving end is not observable and there is nothing for the screen-space model to steer towards. That
     * is a structural property of the reports, not a deferral).
     * 
     * D-401-followup: applies the gesture's own current total offset directly and absolutely - never as an
     * incremental delta - matching the user's own explicit correction of this whole mechanism's mental
     * model: dragging right always means "as far right as the current line allows," independent of how far
     * that ends up being, and a line change is a distinct action ([CursorControlGesture.stepsFor]'s own
     * dominant-axis gate already keeps it from ever being a side effect of horizontal dragging) rather than
     * something layered on top of the same incremental character-stepping this used to share.
     * 
     * A line change is still walked one real line at a time via [adjacentLineStart] - `InputConnection` has
     * no way to jump to an arbitrary line directly, every read is relative to wherever the real caret
     * currently is - but no longer needs to preserve "column" itself: once however many line-steps [lines]
     * calls for have been walked, the exact same direct column computation below re-clamps
     * [cursorControlOriginColumn] `+` [characters] to whichever line was landed on, exactly as it would for
     * an ordinary horizontal-only move. This also removes the need to ever combine or sequence the two axes
     * specially - a line change and a column fix simply both apply, in that order, every time.
     */
    private fun applyCursorControlMove(stage: CursorControlGesture.Stage, characters: Int, lines: Int, dx: Float, dy: Float) {
        val ic = currentInputConnection ?: return
        cursorControlLatestCharacters = characters
        cursorControlLatestLines = lines
        if (stage == CursorControlGesture.Stage.CURSOR && cursorControlOriginKnown && cursorControlServo.isReady()) {
            val target = CursorControlGesture.targetPointFor(
                cursorControlOriginX,
                cursorControlOriginY,
                dx,
                dy,
                cursorControlServo.rowHeight()
            )
            if (target.x != cursorControlTargetX || target.y != cursorControlTargetY) {
                cursorControlServoPasses = 0
            }
            cursorControlTargetX = target.x
            cursorControlTargetY = target.y
            cursorControlTargetActive = true
            driveCursorControlServo()
            return
        }
        if (characters == cursorControlLastAppliedCharacters && lines == cursorControlLastAppliedLines) {
            return
        }
        cursorControlLastAppliedCharacters = characters
        cursorControlLastAppliedLines = lines
        val lineStepsNeeded = lines - cursorControlAppliedLines
        if (lineStepsNeeded != 0) {
            repeat(abs(lineStepsNeeded)) {
                val next = adjacentLineStart(ic, up = lineStepsNeeded < 0) ?: return@repeat
                cursorControlPosition = next
                commitCursorControlSelection(ic, stage)
            }
            cursorControlAppliedLines = lines
        }
        val bounds = lineBoundsFor(ic, stage) ?: return
        val targetColumn = (cursorControlOriginColumn + characters).coerceIn(0, bounds.last - bounds.first)
        cursorControlPosition = bounds.first + targetColumn
        commitCursorControlSelection(ic, stage)
    }
    
    /** D-401-followup: the one `setSelection()` call both branches of [applyCursorControlMove] end with. */
    private fun commitCursorControlSelection(ic: InputConnection, stage: CursorControlGesture.Stage) {
        when (stage) {
            CursorControlGesture.Stage.CURSOR -> ic.setSelection(cursorControlPosition, cursorControlPosition)
            CursorControlGesture.Stage.SELECTION -> ic.setSelection(cursorControlAnchor, cursorControlPosition)
        }
    }
    
    /**
     * D-401-followup: the column (characters from line start) of [cursorControlPosition] within its own
     * current line - [applyCursorControlMove]'s own reference point, re-established fresh on arm and on
     * every re-touch, never incremented. Falls back to 0 (line start) on a read failure, the safest default
     * for a value only ever used as an addend.
     */
    private fun currentColumn(ic: InputConnection): Int {
        val before = ic.getTextBeforeCursor(CURSOR_CONTROL_LINE_SCAN_WINDOW, 0)?.toString() ?: return 0
        val newlineBefore = before.lastIndexOf('\n')
        return before.length - (newlineBefore + 1)
    }
    
    /**
     * D-401-followup: the absolute offset of the start of the line immediately above/below
     * [cursorControlPosition] - entirely from text read via `getTextBeforeCursor()`/`getTextAfterCursor()`,
     * never a synthetic DPAD key event (confirmed real on a device, Google Keep: a DPAD event moved system
     * focus to an entirely different sibling field at the top of a multi-field note editor's body, not
     * merely an imprecise vertical jump - every symptom reported against this gesture at the time traced
     * back to that). Deliberately does not compute or preserve "column" itself any more - the caller's own
     * subsequent, always-direct column clamp in [applyCursorControlMove] settles the exact position once
     * the caret has actually landed on the target line.
     * 
     * @return the target line's own start offset, or null if there is no further line in that direction
     *         within [CURSOR_CONTROL_LINE_SCAN_WINDOW] (including an `InputConnection` read failure) - the
     *         caller then leaves [cursorControlPosition] on whichever line it already reached
     */
    private fun adjacentLineStart(ic: InputConnection, up: Boolean): Int? {
        val position = cursorControlPosition
        if (up) {
            val before = ic.getTextBeforeCursor(CURSOR_CONTROL_LINE_SCAN_WINDOW, 0)?.toString() ?: return null
            val currentLineStartInBefore = before.lastIndexOf('\n') + 1
            if (currentLineStartInBefore == 0) {
                return null
            }
            val previousLineStartInBefore = if (currentLineStartInBefore <= 1) {
                0
            } else {
                before.lastIndexOf('\n', currentLineStartInBefore - 2) + 1
            }
            return position - (before.length - previousLineStartInBefore)
        }
        val after = ic.getTextAfterCursor(CURSOR_CONTROL_LINE_SCAN_WINDOW, 0)?.toString() ?: return null
        val currentLineEndInAfter = after.indexOf('\n')
        if (currentLineEndInAfter == -1) {
            return null
        }
        return position + currentLineEndInAfter + 1
    }
    
    /**
     * D-401-followup: the start and end of the line [cursorControlPosition] currently sits on - both at
     * once, since [applyCursorControlMove]'s direct-positioning model needs both on every move to clamp
     * [cursorControlOriginColumn] `+` `characters` into whichever line is active.
     * 
     * All this does is read the three pieces of text `InputConnection` can supply and hand them to
     * [CursorLineBounds], which owns the actual reasoning (and its unit tests). The one non-obvious part is
     * *which* piece is which: both read calls are anchored to the selection's own ends, not to the moving
     * end - `getTextBeforeCursor()` returns the text before the selection's start and
     * `getTextAfterCursor()` the text after its end - so in Stage 2 the selection's own content sits
     * between the moving end and one of the two, and has to be stitched back in on that side.
     * 
     * **Fixes a device-reported freeze (§475).** The previous version split this into two functions that
     * searched *only* the selection for a line break on that side, and returned null - abandoning the move
     * outright - whenever it found none. Since a selection almost never spans a line break, Stage 2 stopped
     * responding after its very first move, in both directions ("line bounds unavailable - column
     * unchanged", repeated for every subsequent move in the log). Stage 1 was never affected: its selection
     * is always collapsed, so it always took the other branch.
     * 
     * A zero-width (empty) line's own start and end are the exact same offset, so the caret cannot leave a
     * blank line via horizontal dragging at all, only via a vertical (line) move - the user's own explicit,
     * repeated requirement that a horizontal drag must never cross a line boundary under any circumstances;
     * "getting stuck" on a blank line until a vertical move actually leaves it is correct, intended
     * behaviour, not a bug (two earlier rounds tried unclamping this case specifically and both reopened
     * the flip this whole mechanism exists to prevent).
     * 
     * @return the line's own first and last addressable offset, or null if the text could not be read at
     *         all (in which case the caller leaves the caret where it is)
     */
    private fun lineBoundsFor(ic: InputConnection, stage: CursorControlGesture.Stage): IntRange? {
        val position = cursorControlPosition
        // Stage 1's selection is always collapsed at `position` itself, so its direction never matters;
        // taking the forward branch there keeps the anchor - which stays frozen at arm time throughout
        // Stage 1 - from being consulted at all, the mistake behind an earlier round's "still flips" report.
        val movingEndIsSelectionEnd = stage == CursorControlGesture.Stage.CURSOR || position >= cursorControlAnchor
        val before = ic.getTextBeforeCursor(CURSOR_CONTROL_LINE_SCAN_WINDOW, 0)?.toString() ?: return null
        val after = ic.getTextAfterCursor(CURSOR_CONTROL_LINE_SCAN_WINDOW, 0)?.toString() ?: return null
        // Only ever non-empty in Stage 2; a null here (an editor that declines to hand over its selection)
        // degrades to treating it as empty rather than abandoning the move, which is the far better failure
        // mode - the clamp then simply misses by the selection's own length instead of freezing outright.
        val selected = if (stage == CursorControlGesture.Stage.SELECTION) ic.getSelectedText(0)?.toString().orEmpty() else ""
        return CursorLineBounds.of(position, before, selected, after, movingEndIsSelectionEnd)
    }
    
    /**
     * D-401: swaps the suggestion bar to the gesture's own short explanation text for [stage] - S-01's
     * already-established "alternate content in the same slot" shape (Autofill/credentials/emoji search).
     * D-401-followup: a green checkmark chip is pinned first, ahead of the hint text - an explicit,
     * discoverable way to end the gesture on tap (the user's own report: the gesture-only ways to end it,
     * waiting out the lift-grace window or releasing a Stage 2 drag, were not obvious on their own).
     */
    private fun showCursorControlHint(stage: CursorControlGesture.Stage) {
        val textRes = if (stage == CursorControlGesture.Stage.SELECTION) R.string.d401_hint_stage2 else R.string.d401_hint_stage1
        setSuggestionBarItems(
            listOf(
                SuggestionController.DisplayItem(text = "✓", kind = SuggestionController.Kind.CURSOR_CONTROL_DONE, word = ""),
                SuggestionController.DisplayItem(text = getString(textRes), kind = SuggestionController.Kind.CURSOR_CONTROL_HINT, word = "")
            )
        )
    }
    
    /** The current field's declared `inputType`, or [InputType.TYPE_NULL] without a field. */
    private fun fieldInputType(): Int = currentInputEditorInfo?.inputType ?: InputType.TYPE_NULL
    
    /**
     * §31: flips the sign of the number immediately before the caret - long-pressing the calculator's
     * minus key. Does nothing if there is no number directly before the caret. See [SignFlip] for the
     * pure logic.
     */
    private fun flipSignBeforeCaret(ic: InputConnection) {
        val before = ic.getTextBeforeCursor(MAX_CONTEXT_LOOKBACK, 0)?.toString() ?: return
        val result = SignFlip.resultFor(before, NumericFieldInput.signFor(fieldInputType())) ?: return
        ic.deleteSurroundingText(result.deleteLength, 0)
        ic.commitText(result.insertText, 1)
    }
    
    /**
     * Handles a D-01 popup selection: commits the chosen [alternative] exactly like a single long-press
     * secondary (D-02 full-stop punctuation is a delimiter; a letter alternative would extend the word).
     * [key] is the popup's originating key, needed to recognise a §53 [KeyCode.TEXT] alternative (e.g.
     * `cos`/`tan`/`log` on the calculator's `sin` key) as a symbol commit, never word-extending text.
     */
    private fun handleLongPressAlternative(key: Key, alternative: String) {
        val ic = currentInputConnection ?: return
        // D-489: committing a popup alternative is a keystroke on another key - it breaks G-05's double-tap
        // pair the same way an ordinary handleKey() press does. D-670: and the double-space window with it.
        lastShiftTime = 0L
        lastSpaceWriteTime = 0L
        clearUndo()
        commitLongPressSymbol(ic, alternative, key.code)
    }
    
    /**
     * Commits a long-press secondary [symbol]: a letter secondary that is genuine language text (a Greek
     * accented vowel, G-01, while actually in Greek mode) extends the composing word exactly like typing
     * that letter, while any other symbol - an AltGr glyph, a D-02 punctuation mark, a Greek letter
     * borrowed as a math symbol on the Latin keyboard (§35, π/α/β/γ/δ/λ/ω on the `p` key's popup), or a §53
     * [KeyCode.TEXT] alternative (`cos`/`tan`/`log`, `rad`) - finalises the current token and commits like
     * a delimiter, verbatim and immune to auto-capitalisation. [sourceCode] is the originating key's code;
     * a [KeyCode.TEXT] key's alternatives are always symbols, regardless of script, since `cos`/`tan`/`log`
     * are ordinary Latin letters [AlternativeScript] would otherwise treat as genuine word text. See
     * [AlternativeScript] for why case is significant for the Greek case (Π ≠ π) but not for an ordinary word.
     * 
     * D-225: `_` is the one non-letter symbol that also extends the composing token - a technical
     * identifier ("MEINE_VARIABLE") is a single token, not two words joined by a delimiter, unlike every
     * other punctuation mark this app treats as a word boundary. [finalizeAndCommit] separately recognises
     * any token containing `_` and skips autocorrect/§6 capitalisation/token-repair/learning for it entirely.
     */
    private fun commitLongPressSymbol(ic: InputConnection, symbol: String, sourceCode: KeyCode) {
        val extendsWord = symbol == "_" ||
            (sourceCode != KeyCode.TEXT && AlternativeScript.extendsWord(symbol, activeLanguage == Language.GREEK))
        if (extendsWord) {
            appendLongPressLetter(ic, symbol)
        } else if (symbol.length == 1) {
            // D-262: "!" and "?" (L-02's own full-stop popup) reach the delimiter path through here, not
            // through the ordinary CHAR handler - the sentence-punctuation auto-space must apply to them too.
            handlePunctuationDelimiter(ic, symbol[0])
        } else {
            finalizeAndCommit(ic, symbol)
        }
    }
    
    /**
     * Appends a letter secondary (a Greek accented vowel, G-01) into the composing token, mirroring
     * the normal character path: it starts a token if none is open, honours a pending Shift for the
     * upper-case accented form, and refreshes the composing text and suggestions.
     * 
     * D-62: also reclaims a mid-word caret like the ordinary character path, but leaves the reclaimed
     * (and these appended) characters untracked in composingTaps - there is no raw tap coordinate for a
     * long-press secondary, matching this path's pre-existing gap (see [insertComposingChar]).
     */
    private fun appendLongPressLetter(ic: InputConnection, letters: String) {
        // D-87: see the CHAR handler in handleKey for why the reclaim's deleteSurroundingText() must be
        // batched together with the setComposingText/setSelection that follow.
        ic.beginBatchEdit()
        try {
            val replacesSelection = takeSelection(ic)
            if (composing.isEmpty()) {
                captureTokenContext(ic)
                resetWordEndShift()
                // D-416: a long-press alternative (e.g. ä/ö/ü/ß) starting a brand-new word materialises the
                // deferred A-12 space too, exactly like an ordinary letter does in handleKey's CHAR branch -
                // this is the other typing-triggered entry point D-351's own KDoc already names.
                // D-416-followup: shouldMaterializeSpace() also covers the explicit-lower-case override here.
                // D-370: pendingSentenceMark() also sees the mark underneath a closing quote, not only a bare
                // mark directly before - see handleKey's CHAR branch for the identical, primary case.
                val pendingMark = pendingSentenceMark(ic.getTextBeforeCursor(2, 0)?.toString() ?: "")
                if (!replacesSelection && shouldMaterializeSpace(pendingMark, ic)) {
                    ic.commitText(" ", 1)
                }
                keyboardView?.pendingSpaceIndicator = false
                reclaimSurroundingWord(ic, tap = null)
            }
            val upper = isUpperArmed()
            noteTokenStart()
            for (ch in letters) {
                composing.insert(composingCursor, if (upper) ch.uppercaseChar() else ch)
                composingFlags.add(composingCursor, TapAmbiguity.NONE)
                composingCursor++
            }
            consumeShift()
            updateComposing(ic)
        } finally {
            ic.endBatchEdit()
        }
        refreshSuggestions()
    }
    
    /**
     * Delivers [emoji] as a raw Unicode codepoint via `commitText` (L-03): no app-side support is
     * needed. Any in-progress composing token is finalised first, exactly like a delimiter, so it is
     * not silently dropped, then the emoji itself is committed and recorded as the most recent use.
     * 
     * D-469: an emoji is exactly as much a new "word" as a typed letter for A-12's deferred
     * sentence-punctuation space - see [handleKey]'s CHAR branch / [appendLongPressLetter] for the
     * identical idiom at the other two typing-triggered entry points. Without this, a bare mark
     * (`.`/`!`/`?`/`,`) left pending right before the emoji panel is opened never gets its trailing
     * space materialised, since committing an emoji previously went straight through `commitText`
     * with no awareness of the pending state at all.
     */
    private fun commitEmoji(emoji: String) {
        val ic = currentInputConnection ?: return
        finalizeAndCommit(ic, "")
        val pendingMark = pendingSentenceMark(ic.getTextBeforeCursor(2, 0)?.toString() ?: "")
        if (shouldMaterializeSpace(pendingMark, ic)) {
            ic.commitText(" ", 1)
        }
        keyboardView?.pendingSpaceIndicator = false
        ic.commitText(emoji, 1)
        recordEmojiUse(emoji)
    }
    
    private fun recordEmojiUse(emoji: String) {
        // D-666: the use feeds the favorites V2 counter (a first use enters invisible at count 1,
        // the second makes the entry visible) - the one list the panel keeps; the MRU recents and
        // their store are gone with this round.
        favoriteEntries = FavoriteEmojis.recordUse(favoriteEntries, emoji)
        FavoriteEmojiStore.save(this, favoriteEntries)
        emojiPanel?.favorites = FavoriteEmojis.visible(favoriteEntries)
    }
    
    /**
     * D-666: a favorites-grid long-press armed [emoji]'s removal - the bar's takeover chip
     * ("<emoji> · Löschen bestätigen") is the confirmation; nothing is removed until its tap.
     * One pending entry, never a list (a second long-press re-arms over it). The CORRECTION-tier
     * haptic here is the deliberate-selection cue of the arming gesture itself, riding the
     * keyboard view's own gated helper - the panel carries no haptics.
     */
    private fun requestFavoriteDelete(emoji: String) {
        pendingFavoriteDelete = emoji
        keyboardView?.fireCorrectionHaptic()
        setSuggestionBarItems(listOf(favoriteDeleteChip(emoji)))
        suggestionBar?.visibility = View.VISIBLE
    }
    
    /**
     * D-666: the confirmation chip's tap - the one write. The entry leaves the favorites outright
     * (below the floor, if the user says so - a deleted seed returns later as an ordinary count
     * entry when use earns it back), the chip dies, and the ordinary bar content returns.
     */
    private fun confirmFavoriteDelete() {
        val emoji = pendingFavoriteDelete ?: return
        pendingFavoriteDelete = null
        favoriteEntries = FavoriteEmojis.remove(favoriteEntries, emoji)
        FavoriteEmojiStore.save(this, favoriteEntries)
        emojiPanel?.favorites = FavoriteEmojis.visible(favoriteEntries)
        keyboardView?.fireCorrectionHaptic()
        showSuggestions()
    }
    
    /**
     * D-666: discards an armed favorites-delete confirmation untouched - every panel tab switch
     * (the panel's own callback), the panel closing ([setSurfaceNow] away from EMOJI), and every
     * field change ([onFinishInput]) discard; so does any other use of the bar, which simply
     * renders over the takeover the moment the pending state is gone. No-op when nothing is armed.
     */
    private fun discardFavoriteDelete() {
        if (pendingFavoriteDelete == null) {
            return
        }
        pendingFavoriteDelete = null
        showSuggestions()
    }
    
    private fun favoriteDeleteChip(emoji: String): SuggestionController.DisplayItem {
        return SuggestionController.DisplayItem(
            text = "$emoji · " + getString(R.string.d666_favorite_confirm_delete),
            kind = SuggestionController.Kind.FAVORITE_DELETE,
            word = emoji
        )
    }
    
    /**
     * D-666: the tone switcher's persistence - the panel applies its own tap immediately (its
     * [EmojiPanelView.tone] setter re-tones the grid in place); this only remembers the index
     * device-locally and mirrors it back (a no-op through the setter's equality guard).
     */
    private fun setEmojiTone(tone: Int) {
        emojiTone = tone
        FavoriteEmojiStore.saveTone(this, tone)
        emojiPanel?.tone = tone
    }
    
    /**
     * Wires [keyboardView]'s ordinary listeners to their handlers - the ones that read the real
     * [currentInputConnection] and touch composing state. Factored out of [onCreateInputView] so
     * [exitEmojiSearch] can restore exactly the same wiring [enterEmojiSearch] replaced, without
     * duplicating the listener assignments in two places.
     */
    private fun wireLetterKeyListeners() {
        val view = keyboardView ?: return
        view.onKeyListener = AdaptKeyboardView.OnKeyListener { key, x, y, ambiguity, learned -> handleKey(key, x, y, ambiguity, learned) }
        view.onLongPressListener = AdaptKeyboardView.OnLongPressListener { key -> handleLongPress(key) }
        view.onSwipeListener = AdaptKeyboardView.OnSwipeListener { key, direction -> handleSwipe(key, direction) }
        view.onBackspaceRepeatListener = AdaptKeyboardView.OnBackspaceRepeatListener { step -> handleBackspaceRepeat(step) }
        // D-414-followup: fires once, after a genuine hold ends - see handleBackspaceRepeatEnd()'s own KDoc.
        view.onBackspaceRepeatEndListener = AdaptKeyboardView.OnBackspaceRepeatEndListener { handleBackspaceRepeatEnd() }
        view.onLongPressPopupListener = AdaptKeyboardView.OnLongPressPopupListener { key, alternative -> handleLongPressAlternative(key, alternative) }
        view.onCursorControlListener = cursorControlListener
        // D-595: the space-bar update marker's navigation shortcut - always wired (the override applies
        // regardless of the cursor-control setting); emoji search nulls it again while it captures.
        view.onSpaceUpdateNavigateListener = AdaptKeyboardView.OnSpaceUpdateNavigateListener { openLanguagePacksFromSpaceMarker() }
        // D-686: the enter key's dictation hand-off - always wired (the effective flag rides
        // applySettings); emoji search nulls it again while it captures.
        view.onDictationListener = AdaptKeyboardView.OnDictationListener { performDictationHandoff() }
        // D-632: the swipe-opened period/comma popup is the ALT_SWIPE feature tip's trigger site.
        view.onAltSwipeListener = AdaptKeyboardView.OnAltSwipeListener { maybeArmAltSwipeTip() }
        // D-516/G-09: the glide stroke lifecycle (null while emoji search captures the keyboard).
        view.onGlideListener = glideListener
    }
    
    /**
     * D-317: leaves the emoji panel's own category grid and switches to the letter keyboard in a dedicated
     * search-capture mode - SwiftKey-style emoji search. [keyboardView]'s listeners are swapped to
     * [handleEmojiSearchKey] (letters/backspace/space only) and `null` for everything else
     * ([wireLetterKeyListeners]'s long-press/swipe/backspace-repeat/popup handlers), so nothing from those
     * paths can reach the real [currentInputConnection] or composing state while search is active - the
     * guarantee this mode depends on, since a typed search query must never land in the actual document.
     * The suggestion bar - normally word suggestions - shows the live matching emoji instead, exactly the
     * same "alternate content in the same slot" shape S-01 already documents for Autofill/credentials.
     */
    private fun enterEmojiSearch() {
        emojiSearchActive = true
        emojiSearchQuery = ""
        emojiSearchResults = emptyList()
        setSurface(InputSurface.LETTERS)
        captureKeys(::handleEmojiSearchKey)
        cancelEmojiSearchButtonView?.visibility = View.VISIBLE
        showFieldModeButtons()
        updateEmojiSearchResults()
    }
    
    /** Whether the keys go to the emoji search or to the word being retyped (D-673) instead of the field. */
    private val areKeysCaptured: Boolean
        get() = emojiSearchActive || proofreading?.editing != null
    
    /** Hands every key to [onKey] and switches off all gestures, so that nothing reaches the field until [releaseKeys]. */
    private fun captureKeys(onKey: (Key) -> Unit) {
        val view = keyboardView
        view?.onKeyListener = AdaptKeyboardView.OnKeyListener { key, _, _, _, _ -> onKey(key) }
        view?.onLongPressListener = null
        view?.onSwipeListener = null
        view?.onBackspaceRepeatListener = null
        view?.onLongPressPopupListener = null
        view?.onGlideListener = null
        // D-595: the same for the space-bar update marker's navigation shortcut - the capture mode's
        // space long-press stays a plain no-op exactly as before (the view-side candidate checks the
        // listener, so no space long-press is even scheduled). Restored by wireLetterKeyListeners().
        view?.onSpaceUpdateNavigateListener = null
        // D-686: the same for the dictation hand-off - the capture mode's own ENTER leaves search, so
        // its long-press must never hand the field to the voice IME mid-query (the view-side candidate
        // checks the listener, the D-595 shape). Restored by wireLetterKeyListeners().
        view?.onDictationListener = null
        // D-632: the same for the instant-popup tip's trigger - the capture mode's swipe-opened popup
        // announces nothing (its commit is a local search action, restored by wireLetterKeyListeners()).
        view?.onAltSwipeListener = null
        // D-401: the space-bar cursor-control gesture must never arm while search captures every keystroke
        // locally (see this function's own class KDoc) - cursorControlEnabled is the one flag the view
        // itself gates arming on, so forcing it off here is enough; restored from the real setting in
        // exitEmojiSearch() below.
        view?.cursorControlEnabled = false
        // D-516/G-09: the same for glide strokes - the capture mode's letters surface is only shown for
        // its key geometry, never as a glide surface.
        view?.glideTypingEnabled = false
        view?.resetGlideStroke()
    }
    
    /** The way back from [captureKeys]: every listener, and the gestures as the settings say. */
    private fun releaseKeys() {
        wireLetterKeyListeners()
        // D-401: restores whatever the real setting says, mirroring the forced-off in captureKeys().
        keyboardView?.cursorControlEnabled = settings.cursorControlEnabled
        // D-516/G-09: likewise restores the real glide switch.
        keyboardView?.glideTypingEnabled = settings.glideTypingEnabled
    }
    
    /**
     * D-317: the one safe way back to ordinary typing - restores every listener [enterEmojiSearch]
     * replaced ([wireLetterKeyListeners]) and clears the search buffer/results. Idempotent (a no-op when
     * search is not active), so every call site - the dedicated cancel button, picking a result
     * ([onSuggestionClicked]'s `EMOJI_SEARCH_RESULT` branch), Enter ([handleEmojiSearchKey]), and the
     * defensive reset in [onFinishInput] - can call it unconditionally without checking [emojiSearchActive]
     * itself first.
     */
    private fun exitEmojiSearch() {
        if (!emojiSearchActive) {
            return
        }
        emojiSearchActive = false
        emojiSearchQuery = ""
        emojiSearchResults = emptyList()
        emojiSearcher.release()
        releaseKeys()
        cancelEmojiSearchButtonView?.visibility = View.GONE
        showFieldModeButtons()
        clearSuggestions()
    }
    
    /**
     * D-317: the emoji-search capture mode's own key handler - deliberately narrow (letters, digits and
     * punctuation via [KeyCode.CHAR], [KeyCode.SPACE], [KeyCode.DELETE], [KeyCode.ENTER] to leave search)
     * and never touches [currentInputConnection]. Every other key ([KeyCode.SHIFT] - search is already
     * case-insensitive - [KeyCode.SYMBOL]/[KeyCode.LETTERS]/[KeyCode.TEXT]) is a no-op: the letters surface
     * is shown purely for its key geometry here, not for symbol-page/case navigation.
     */
    private fun handleEmojiSearchKey(key: Key) {
        when (key.code) {
            KeyCode.CHAR -> key.char?.let { emojiSearchQuery += it }
            KeyCode.SPACE -> emojiSearchQuery += ' '
            KeyCode.DELETE -> if (emojiSearchQuery.isNotEmpty()) emojiSearchQuery = emojiSearchQuery.dropLast(1)
            KeyCode.ENTER -> {
                exitEmojiSearch()
                return
            }
            else -> return
        }
        updateEmojiSearchResults()
    }
    
    /**
     * D-317: searches for [emojiSearchQuery] and pushes the matches directly to
     * the suggestion bar, bypassing [controller] entirely - the same "built outside SuggestionController"
     * shape [Kind.CREDENTIAL]/[Kind.CLIPBOARD] already use, since there is no composing token to rank
     * these against. D-703: the search runs in the background; until it answers, the previous matches stay.
     */
    private fun updateEmojiSearchResults() {
        showEmojiSearchResults()
        emojiSearcher.search(emojiSearchQuery, emojiSearchLanguages()) { emoji ->
            emojiSearchResults = emoji
            showEmojiSearchResults()
        }
    }
    
    /** D-703: every installed language, the active one first and English last. */
    private fun emojiSearchLanguages(): List<Language> =
        (listOf(activeLanguage) + stores.keys - Language.ENGLISH).distinct() + Language.ENGLISH
    
    private fun showEmojiSearchResults() {
        // D-318: pinned first, always shown (even for an as-yet-empty query, right when search mode is
        // entered) - reported as "typing into nothing" otherwise, since the capture buffer has no on-screen
        // representation of its own. word is unused (onSuggestionClicked's EMOJI_SEARCH_QUERY branch is a
        // no-op), so it just carries the query text again for consistency with DisplayItem's own shape.
        val queryChip = SuggestionController.DisplayItem(
            "$EMOJI_SEARCH_ICON $emojiSearchQuery".trimEnd(),
            SuggestionController.Kind.EMOJI_SEARCH_QUERY,
            emojiSearchQuery
        )
        val results = emojiSearchResults.map { base ->
            val emoji = emojiTones.inTone(base, emojiTone)
            SuggestionController.DisplayItem(emoji, SuggestionController.Kind.EMOJI_SEARCH_RESULT, emoji)
        }
        setSuggestionBarItems(listOf(queryChip) + results)
        suggestionBar?.visibility = View.VISIBLE
    }
    
    /**
     * Switches the visible input surface (L-03): shows/hides the letter+symbol keyboard vs. the emoji
     * panel, and resets the numeric/symbol layer back to its first page whenever it is not the target.
     * 
     * D-58: the keyboard-view switch (letters <-> symbols) is animated with a perceptible slide; [forward]
     * defaults to "entering the numeric/symbol layer slides in from the right, leaving it slides in from
     * the left" and [targetSymbolPage] defaults to the current page, so ordinary callers need not think
     * about it. The D-19 horizontal-swipe cycle passes both explicitly, mirroring the actual swipe.
     * 
     * @param next the surface to show
     * @param forward the D-58 slide direction
     * @param targetSymbolPage the numeric/symbol page to show; only meaningful when [next] is
     *        [InputSurface.SYMBOLS]
     */
    private fun setSurface(next: InputSurface, forward: Boolean = next == InputSurface.SYMBOLS, targetSymbolPage: Int = symbolPage) {
        val start = SystemClock.uptimeMillis()
        val previous = surface
        setSurfaceNow(next, forward, targetSymbolPage)
        diag("AdaptKey", "setSurface: $previous -> $next page=$symbolPage tookMs=${SystemClock.uptimeMillis() - start}")
    }
    
    private fun setSurfaceNow(next: InputSurface, forward: Boolean, targetSymbolPage: Int) {
        surface = next
        showBlockBar()
        extraRowMenu?.dismiss()
        val page = if (next == InputSurface.SYMBOLS) targetSymbolPage else 1
        if (!next.isPanel) {
            keyboardView?.switchPage(next, page, forward)
        }
        if (next != InputSurface.CLIPBOARD) {
            discardClipAction()
        }
        if (next != InputSurface.EMOJI) {
            // D-666: the panel closing takes an armed favorites-delete confirmation with it.
            discardFavoriteDelete()
            if (!emojiSearchActive) {
                emojiSearcher.release()
            }
        } else {
            emojiSearcher.prepare(emojiSearchLanguages())
        }
        keyboardView?.visibility = if (next.isPanel) View.GONE else View.VISIBLE
        emojiPanel?.visibility = if (next == InputSurface.EMOJI) View.VISIBLE else View.GONE
        clipboardPanel?.visibility = if (next == InputSurface.CLIPBOARD) View.VISIBLE else View.GONE
        if (next == InputSurface.EMOJI) {
            emojiPanel?.favorites = FavoriteEmojis.visible(favoriteEntries)
            // D-666: the panel opens on the favorites tab, every time - no state is remembered
            // across openings.
            emojiPanel?.showFavoritesTab()
            // D-507: the panel can now be opened while the extra row is closed (the combined key's emoji
            // slot). While it shows, the keyboard view is GONE, so the row's own swipe-up can never bring
            // it back - and with the row closed, D-472's return button would be unreachable, stranding the
            // user on the panel. Every open therefore brings the row with it (a no-op when it is already
            // open, i.e. the ordinary extra-row path), and [dismissKeyboardOrCloseExtraRow] keeps the row
            // from being closed again for exactly as long as the panel shows. This also heals the
            // pre-existing edge where closing the row manually while the panel was open produced the same
            // stranded state.
            openExtraRow()
        } else if (next == InputSurface.CLIPBOARD) {
            // D-676: for the same reason, the way back is in the row.
            openExtraRow()
        }
        showClipboardHistory()
        extraRow?.clipboardPanelActive = next == InputSurface.CLIPBOARD
        // D-472: the extra row's own emoji button doubles as the panel's "return to keyboard" button while
        // it is showing - the single choke point every surface change already goes through, so every path
        // (the field-reset in onStartInputView, emoji search's own setSurface(LETTERS), the ordinary back
        // tap) keeps it correctly in sync without needing its own separate reset.
        extraRow?.emojiPanelActive = next == InputSurface.EMOJI
        symbolPage = page
    }
    
    /**
     * D-106 stage 1: steps the input language through the [LanguageCycle] (German, English, Greek) via
     * G-01. Any in-progress token is finalised first in the current language (so a word being typed is
     * committed with its own rules before the switch), then the keyboard shows the new alphabet and a
     * short toast confirms the change.
     * 
     * @param forward true for a right swipe (advances through the cycle), false for a left swipe (goes back)
     */
    /**
     * D-686: the enter key's long-press hand-off - AdaptKey switches the input method to the system's
     * voice input (the recognition runs THERE, under its own network permission; AdaptKey itself stays
     * completely offline - no INTERNET, no microphone permission, no recognizer intents of any kind).
     * The decision is [DictationHandoffPolicy]'s, from a fresh enabled-IME snapshot per press.
     *
     * The composing word is finalised only when a hand-off actually happens (the V-04/D-130 seam -
     * `finalizeAndCommit` is what a language switch does): the no-voice-IME toast case must not commit
     * a word the user is still typing, since the field stays ours.
     *
     * The return needs no machinery of its own (the plan's decision 3): the system brings AdaptKey
     * back when the voice IME finishes, the ordinary `onStartInputView` paths re-derive everything,
     * and the session flag [dictationHandoffJustHappened] arms the one-time tip there.
     */
    private fun performDictationHandoff() {
        val imm = getSystemService(InputMethodManager::class.java) ?: return
        val snapshot = imm.enabledInputMethodList.map { imi ->
            DictationHandoffPolicy.EnabledIme(
                imi.id,
                // "voice" - the mode string InputMethodSubtype.SUBTYPE_MODE_VOICE stands for; that
                // constant itself never became public API, the literal is the platform contract
                // (Google Voice Typing declares it on every one of its voice subtypes).
                (0 until imi.subtypeCount).any { imi.getSubtypeAt(it).mode == "voice" }
            )
        }
        when (val decision = DictationHandoffPolicy.decide(snapshot)) {
            is DictationHandoffPolicy.Decision.Direct -> {
                diag("AdaptKey", "dictationHandoff: direct switch")
                currentInputConnection?.let {
                    finalizeAndCommit(it, "")
                    clearSuggestions()
                }
                switchInputMethod(decision.imId)
                dictationHandoffJustHappened = true
            }
            DictationHandoffPolicy.Decision.ShowPicker -> {
                diag("AdaptKey", "dictationHandoff: picker (${snapshot.count { it.hasVoiceSubtype }} voice IMEs)")
                currentInputConnection?.let {
                    finalizeAndCommit(it, "")
                    clearSuggestions()
                }
                imm.showInputMethodPicker()
                dictationHandoffJustHappened = true
            }
            DictationHandoffPolicy.Decision.None -> {
                diag("AdaptKey", "dictationHandoff: no enabled voice IME")
                Toast.makeText(this, R.string.d686_no_voice_ime_toast, Toast.LENGTH_SHORT).show()
            }
        }
    }
    
    private fun toggleLanguage(ic: InputConnection, forward: Boolean) {
        val start = SystemClock.uptimeMillis()
        toggleLanguageNow(ic, forward)
        diag("AdaptKey", "toggleLanguage: now=$activeLanguage tookMs=${SystemClock.uptimeMillis() - start}")
    }
    
    private fun toggleLanguageNow(ic: InputConnection, forward: Boolean) {
        val installed = InstalledLanguagesStore.load(this)
        // D-502: with no language pack beyond the always-bundled English the cycle cannot reach a different
        // language at all - swallow the swipe silently (this function returning normally still counts the
        // gesture as consumed, so it never falls back to inserting a space) instead of fading the label and
        // toasting the very language that was already active. The space bar's swipe chevrons are hidden in
        // exactly this state, so the keyboard never advertises a gesture that does nothing.
        if (!LanguageCycle.alternativeExists(installed)) {
            return
        }
        finalizeAndCommit(ic, "")
        // D-130: acknowledge the switch on the space bar - captures the outgoing label before it changes.
        keyboardView?.beginLanguageChangeFade()
        activeLanguage = if (forward) LanguageCycle.next(activeLanguage, installed) else LanguageCycle.previous(activeLanguage, installed)
        // Persist the switch so the chosen alphabet survives a service restart. D-615: it was reached
        // EXPLICITLY (the G-01 swipe itself), so it takes its own layout with it whenever
        // layoutFollowsExplicitLanguageSwitch is on - both in this moment and after a restart, via the
        // persisted bit applyActiveLanguageToView() re-reads through [activeLanguageExplicit].
        activeLanguageExplicit = true
        ActiveLanguageStore.save(this, activeLanguage, explicit = true)
        applyActiveLanguageToView()
        // D-03: keep the space-bar language label in sync with the switch.
        updateSpaceLabel()
        clearSuggestions()
        Toast.makeText(this, languageLabel(activeLanguage), Toast.LENGTH_SHORT).show()
        armShiftForNextWord(ic)
    }
    
    /**
     * D-03: pushes the current input language's display label onto the space bar. D-502: this is the space
     * bar's one language-affordance choke point, so it also pushes the swipe-chevron availability (at least
     * one other language installed) - the two must never disagree, since the chevrons advertise exactly the
     * gesture the label's language participates in. D-593: it likewise pushes the update marker's signal
     * ([InstalledLanguagesStore.updateAvailable], the exact `LanguagePacksActivity.buildRow()` predicate
     * incl. D-334 suppression, for the active language) - every existing refresh point (language change,
     * first frame, each fresh field) re-reads the stores here, so the marker cannot outlive a completed
     * install even when the pack page's import flow never notifies the service directly. D-642: right
     * after that push, the same refresh arms the space-update-shortcut tip behind the marker's own
     * visibility policy - the trigger is the visible marker event, not the catalog's mere knowledge.
     */
    private fun updateSpaceLabel() {
        val label = languageLabel(activeLanguage)
        keyboardView?.spaceLabel = label
        keyboardView?.languageSwipeAvailable = LanguageCycle.alternativeExists(InstalledLanguagesStore.load(this))
        val spaceUpdateAvailable = InstalledLanguagesStore.updateAvailable(this, activeLanguage)
        keyboardView?.spaceUpdateAvailable = spaceUpdateAvailable
        showWhetherLlmRuns()
        maybeArmSpaceUpdateTip(
            SpaceUpdateMarker.visible(
                surface,
                urlMode,
                emailMode,
                languageLabelShown = label.isNotEmpty(),
                updateAvailable = spaceUpdateAvailable
            )
        )
    }
    
    /**
     * The human-readable name of an input language, shown on the space bar (D-03) and in the G-01
     * switch toast. D-106 stage 1 / D-280: any [Language] can become user-selectable via the
     * [LanguageCycle] once its language pack is installed - delegates to [Language.endonym], the single
     * source of truth every language-selecting screen shares.
     * 
     * @param language the active input language
     * @return the label to display
     */
    private fun languageLabel(language: Language): String = language.endonym
    
    /**
     * D-595: the space-bar update marker's long-press target - straight into the language packs screen
     * with the active language highlighted, the same launch-and-highlight shape the setup wizard's own
     * language step already uses. The predicate only ever marks the *active* language, so the highlight
     * names exactly the one row the user came here for.
     */
    private fun openLanguagePacksFromSpaceMarker() {
        launchFromKeyboard(LanguagePacksActivity::class.java) {
            putExtra(LanguagePacksActivity.EXTRA_HIGHLIGHT_LANGUAGE_CODE, activeLanguage.code)
        }
    }
    
    /**
     * D-596: consumes the one-shot post-install flag ([SpaceInstallFlashStore]) and flashes the space
     * bar green exactly once - the brief "done" acknowledgement that green exists for here, never a
     * persistent state. Consumed only where the acknowledgement is actually visible: the letters
     * surface's space key, the same key state D-594's marker occupies. A field focus that opens on a
     * symbol page, in URL-/email-mode, or inside the emoji-search capture leaves the flag armed for the
     * next ordinary field - the confirmation is delayed, never lost.
     *
     * Called from [onStartInputView] right after [updateSpaceLabel]: the marker has just been
     * recomputed (and after an install is already false), so the flash plays on the ordinary key and
     * never fights the marker's fill.
     */
    private fun maybeFlashSpaceInstalled() {
        if (!SpaceInstallFlashStore.isPending(this)) {
            return
        }
        val view = keyboardView
        val spaceKeyVisible = view != null &&
            !emojiSearchActive &&
            surface == InputSurface.LETTERS &&
            !urlMode &&
            !emailMode
        if (!spaceKeyVisible) {
            return
        }
        SpaceInstallFlashStore.clear(this)
        view?.flashSpaceInstalled()
    }
    
    /**
     * Handles a swipe gesture (§4 G-01 … G-03, the L-03 upward swipe to the symbol layer, and §48's
     * upward-swipe extra row) reported by the keyboard view. Resolves it to an action via
     * [KeyGesture] and executes it.
     * 
     * @param key the key the swipe started on (T-01 contact point)
     * @param direction the recognised swipe direction
     * @return true when the swipe carried an action and was consumed (suppressing the tap), false
     *         when it should fall back to a normal tap
     */
    private fun handleSwipe(key: Key, direction: SwipeDirection): Boolean {
        val ic = currentInputConnection ?: return false
        return when (KeyGesture.resolve(key.code, direction, surface, urlMode, emailMode)) {
            // G-02: delete the whole previous word.
            GestureAction.DELETE_WORD -> {
                clearUndo()
                deleteWord(ic)
                true
            }
            
            // G-03: dismiss the keyboard - §48: unless the extra row is open, in which case this
            // downward swipe closes the row first; only a second one (row already closed) reaches here
            // again to actually dismiss. KeyGesture.resolve() is a pure function with no row-open state of
            // its own, so this re-routing happens here rather than as a distinct GestureAction.
            // With swipe-down dismissal turned off in settings, a swipe that would hide the keyboard is not
            // consumed and falls back to a tap; closing an open extra row still works.
            GestureAction.DISMISS_KEYBOARD -> {
                if (!settings.swipeDownDismissEnabled && extraRow?.isOpen != true) return false
                dismissKeyboardOrCloseExtraRow()
                true
            }
            
            // G-01 / D-106 stage 1: switch the input language / alphabet, stepping the LanguageCycle in
            // the swipe's own direction (left = previous, right = next).
            GestureAction.LANGUAGE_PREV -> {
                toggleLanguage(ic, forward = false)
                true
            }
            
            GestureAction.LANGUAGE_NEXT -> {
                toggleLanguage(ic, forward = true)
                true
            }
            
            // L-03/D-635: the combined key's upward swipe no longer carries the layer switch - the
            // OPEN_SYMBOL_LAYER action retired with the two-part cycle, and the long-press (which the
            // user kept, 2026-12-08) is the one manual route onto the number layer. The KEY_GESTURE
            // exclusion that keeps the combined key from opening the extra row on an up-swipe stays as
            // it is; the swipe is swallowed without acting, exactly like in the emoji/off modes.
            
            // §48: upward swipe anywhere else reveals the extra row. D-554 (plan
            // `swipe-up-number-row.md`): when C-09 hides the number row, a swipe started on the letters
            // surface also reveals it - the pair opens together. Every extra-row close path
            // ([closeExtraRow], the fresh-field closeImmediately reset) clears the reveal again, keeping
            // the invariant "revealed ⇒ extra row open": a de-synced state would make the next downward
            // swipe dismiss the keyboard out from under an open number row. The reveal is gesture-only -
            // the programmatic extra-row opens (D-142 credential, D-185 URL, D-507 emoji) never set it,
            // so an auto-opened row never grows the keyboard by a row on its own - and it is set
            // regardless of whether the row was already open (the swipe is the opening act, decision
            // §7.3 of the plan): "swipe up = both on" stays the one rule.
            GestureAction.OPEN_SETTINGS_ROW -> {
                openExtraRow()
                if (!settings.showNumberRow && surface == InputSurface.LETTERS) {
                    keyboardView?.numberRowRevealed = true
                }
                true
            }
            
            // D-19: a full-field horizontal swipe cycles the surface/page (letters ↔ symbols ↔ numbers).
            // D-94: the page-index step (which page to land on) is action-based - NEXT/PREV, per D-91's
            // mapping - but the slide *animation* must follow the finger's actual physical direction
            // (D-76), which D-91 decoupled from the action: a right swipe always slides "forward"
            // (RIGHT swipes NEXT), regardless of whether that swipe means NEXT or PREV.
            // With the surface swipe turned off in settings, the swipe is not consumed and falls back to a tap.
            GestureAction.SWITCH_SURFACE_NEXT -> {
                if (!settings.surfaceSwipeEnabled) return false
                applySwipePage(PanelNavigation.swipePage(surface, symbolPage, forward = true), forward = direction == SwipeDirection.RIGHT)
                true
            }
            
            GestureAction.SWITCH_SURFACE_PREV -> {
                if (!settings.surfaceSwipeEnabled) return false
                applySwipePage(PanelNavigation.swipePage(surface, symbolPage, forward = false), forward = direction == SwipeDirection.RIGHT)
                true
            }
            
            GestureAction.NONE -> false
            
            // D-632: the letters surface's period/comma instant alt-popup swipe never reaches here -
            // the view consumes the OPEN_ALT_POPUP verdict itself (the popup is view mechanics: it opens
            // mid-stroke, the same touch's release commits through the D-614 hysteresis, and the
            // fast-flick release commit runs inside the view's own resolveSwipe), so this arm exists to
            // keep the exhaustive when honest rather than as a live path.
            GestureAction.OPEN_ALT_POPUP -> false
        }
    }
    
    /**
     * Applies a D-19 surface/page switch from the horizontal-swipe cycle: shows the target surface and,
     * for the numeric/symbol layer, its specific page. D-58 / D-94: [forward] carries the actual physical
     * swipe direction through to the slide animation (true = swiped right), so the page visibly moves the
     * way the finger did - independent of whether that swipe meant NEXT or PREV (D-91).
     * 
     * @param page the surface/page to switch to
     * @param forward whether the triggering swipe was a right swipe (true) or a left swipe (false)
     */
    private fun applySwipePage(page: PanelNavigation.Page, forward: Boolean) {
        setSurface(page.surface, forward, page.symbolPage)
    }
    
    /**
     * §48: opens the extra row (an upward swipe anywhere on the keyboard, except the combined key).
     */
    private fun openExtraRow() {
        extraRow?.open()
    }
    
    /**
     * §48: closes the extra row - a downward swipe while it is open (see
     * [dismissKeyboardOrCloseExtraRow]), or the fresh-field reset in `onStartInputView`. [onClosed] runs
     * once the close animation has finished collapsing the reserved space. D-187: every individual row
     * button used to call this on tap too (§48's original design) - dropped by direct request, reported as
     * generally wrong and confirmed at least for the toggle buttons,
     * where it also fought the toggle's own purpose (e.g. hiding the touch-zone overlay behind the row it
     * was meant to reveal). Left in place only for the swipe-down gesture and the field-reset path; a
     * specific action button (emoji/settings/clear-clipboard) auto-closing again is a possible future
     * exception, not reinstated speculatively here.
     *
     * D-554 (plan `swipe-up-number-row.md`): every close through here also clears the swipe-open
     * number-row reveal ([AdaptKeyboardView.numberRowRevealed]) - the pair the gesture opened closes
     * together, keeping the invariant "revealed ⇒ extra row open".
     */
    private fun closeExtraRow(onClosed: () -> Unit = {}) {
        // D-554: the swipe-open number row is part of this close - see the invariant note in
        // [handleSwipe]'s own OPEN_SETTINGS_ROW branch. The reveal never outlives its row.
        keyboardView?.numberRowRevealed = false
        extraRow?.close(onClosed) ?: onClosed()
    }
    
    /**
     * G-03 / §48 / D-144: a downward swipe closes the extra row first when it is open; only a second
     * one (row already closed) actually dismisses the keyboard. Shared by every downward-swipe source -
     * the keyboard body ([AdaptKeyboardView.OnSwipeListener] via [handleSwipe]), the suggestion bar
     * ([de.froehlichmedia.adaptkey.suggestion.SuggestionBarView.OnSwipeDownListener]) and the extra row
     * itself ([ExtraRowView.OnSwipeDownListener]) - previously only the keyboard body reacted at all.
     * The keyboard itself is only hidden while [AdaptSettings.swipeDownDismissEnabled] is on.
     * 
     * D-507: while the emoji panel shows, the row-close step is deliberately skipped - the row carries
     * D-472's return button, which must stay reachable for exactly as long as the panel shows (the
     * keyboard view is GONE then, so a closed row could never be re-opened). A downward swipe in that
     * state goes straight to the dismissal step instead.
     */
    private fun dismissKeyboardOrCloseExtraRow() {
        // D-669: while incognito is effective the row is pinned - the toggle is its only off-switch, so
        // the swipe-down row-close step moves nothing. Deliberately only on the ordinary surfaces: the
        // emoji panel's own D-507 escape (straight to the dismissal step) still works, a pinned mode
        // must not trap the keyboard's own dismissal path. D-671: nor does the app's own try-it-out field pin it.
        if (incognitoRowPinned && !surface.isPanel) {
            return
        }
        if (extraRow?.isOpen == true && !surface.isPanel) {
            closeExtraRow()
        } else if (settings.swipeDownDismissEnabled) {
            requestHideSelf(0)
        }
    }
    
    /**
     * §48: the extra row's emoji button - opens the emoji panel, exactly like the combined key used to
     * before §49 retired its dual purpose. D-187: no longer closes the row - see [closeExtraRow]'s own
     * KDoc for why button taps stopped auto-closing it.
     * 
     * D-472: the same button slot now also returns to the letter keyboard while the panel is already
     * showing (the panel's own former back tab, moved here) - [ExtraRowView.emojiPanelActive] swaps the
     * button's glyph to match, driven from [setSurface] itself, so this function only ever needs to check
     * the current [surface] to know which direction a tap means.
     */
    private fun toggleEmojiPanelFromExtraRow() {
        setSurface(if (surface == InputSurface.EMOJI) InputSurface.LETTERS else InputSurface.EMOJI)
    }
    
    /** D-676: remembers a copied text. The log names its length only. */
    private fun rememberClip(text: String) {
        clipboardHistory.capture(text)
        diag("AdaptKey") { "clipboardHistory: captured length=${text.length} entries=${clipboardHistory.entries.size}" }
        showClipboardHistory()
    }
    
    /** D-676: brings the button in the extra row and the open panel in line with the history. */
    private fun showClipboardHistory() {
        val entries = clipboardHistory.entries
        // While the panel is open the button is the way back, also after the last clip has been deleted.
        extraRow?.clipboardButtonVisible = entries.isNotEmpty() || surface == InputSurface.CLIPBOARD
        if (surface == InputSurface.CLIPBOARD) {
            clipboardPanel?.show(entries, System.currentTimeMillis(), pendingClipAction?.text)
        }
    }
    
    /** D-676: the extra row's clipboard button: opens the history, and leads back to the keys from there. */
    private fun toggleClipboardPanel() {
        if (surface == InputSurface.CLIPBOARD) {
            setSurface(InputSurface.LETTERS)
            return
        }
        exitEmojiSearch()
        clipboardHistory.purge()
        setSurface(InputSurface.CLIPBOARD)
        if (maybeArmFeatureTip(FeatureTipId.CLIPBOARD_HISTORY, getString(R.string.d676_tip))) {
            showSuggestions()
        }
    }
    
    private val clipboardPanelListener = object : ClipboardPanelView.Listener {
        
        override fun onPaste(entry: ClipEntry) = pasteFromHistory(entry)
        
        override fun onActions(entry: ClipEntry) = offerClipAction(PendingClipAction(entry.text))
        
        override fun onClear() = offerClipAction(PendingClipAction(null))
    }
    
    /**
     * D-676: inserts a remembered text and returns to the keys. The clip that is still in the clipboard goes through the app's own paste,
     * like V-01's chip; an older one can only be written as text, because a paste always takes the current clip.
     */
    private fun pasteFromHistory(entry: ClipEntry) {
        val ic = currentInputConnection ?: return
        finalizeAndCommit(ic, "")
        clearUndo()
        pendingMergeChar = null
        hyphenChain.clear()
        pendingSuggestionSpace = false
        if (readableClip()?.let(::capturableText) == entry.text) {
            ic.performContextMenuAction(android.R.id.paste)
        } else {
            ic.commitText(entry.text, 1)
        }
        setSurface(InputSurface.LETTERS)
        clearSuggestions()
    }
    
    private fun offerClipAction(action: PendingClipAction) {
        pendingClipAction = action
        keyboardView?.fireCorrectionHaptic()
        showClipboardHistory()
        showSuggestions()
    }
    
    private fun discardClipAction() {
        if (pendingClipAction != null) {
            pendingClipAction = null
            showSuggestions()
        }
    }
    
    /** The chips for [action], none if its clip is gone. */
    private fun clipActionChips(action: PendingClipAction): List<SuggestionController.DisplayItem> {
        fun chip(glyph: String, label: Int, kind: SuggestionController.Kind) = SuggestionController.DisplayItem("$glyph ${getString(label)}", kind, "")
        val text = action.text ?: return listOf(chip("🗑", R.string.d676_clear_confirm, SuggestionController.Kind.CLIP_CLEAR))
        val entry = clipboardHistory.entries.firstOrNull { it.text == text } ?: return emptyList()
        val pin = if (entry.isPinned) {
            chip("📌", R.string.d676_unpin, SuggestionController.Kind.CLIP_UNPIN)
        } else {
            chip("📌", R.string.d676_pin, SuggestionController.Kind.CLIP_PIN)
        }
        return listOf(pin, chip("🗑", R.string.d676_delete, SuggestionController.Kind.CLIP_DELETE))
    }
    
    /** D-676: carries out what the tapped chip of [clipActionChips] stands for. */
    private fun runClipAction(kind: SuggestionController.Kind) {
        val action = pendingClipAction ?: return
        pendingClipAction = null
        val text = action.text
        when {
            text == null -> clipboardHistory.clearUnpinned()
            kind == SuggestionController.Kind.CLIP_UNPIN -> clipboardHistory.unpin(text)
            kind == SuggestionController.Kind.CLIP_DELETE -> clipboardHistory.remove(text)
            !clipboardHistory.pin(text) ->
                Toast.makeText(this, getString(R.string.d676_pins_full, ClipboardHistory.MAX_PINNED), Toast.LENGTH_SHORT).show()
        }
        keyboardView?.fireCorrectionHaptic()
        showClipboardHistory()
        showSuggestions()
    }
    
    /**
     * §48: the extra row menu's settings entry - launches [SettingsActivity], the same `launchFromKeyboard`
     * mechanism already used for the model-import screen. D-187: no longer closes
     * the row - see [closeExtraRow]'s own KDoc. D-671: opens the setup tab; single-top, so a tap while typing
     * in the settings app's own try-it-out field switches the running screen instead of stacking a second one.
     */
    private fun openSettingsApp() {
        launchFromKeyboard(SettingsActivity::class.java) {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(SettingsActivity.EXTRA_SHOW_SETUP, true)
        }
    }
    
    /** D-725: shows the card about the mini-LLM, which is on the "Try it out" tab. */
    private fun openLlmPromotion() {
        launchFromKeyboard(SettingsActivity::class.java) {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(SettingsActivity.EXTRA_SHOW_TRY_IT_OUT, true)
        }
    }
    
    /**
     * D-267 (was §69's extra-row button, moved into the suggestion bar itself): immediately wipes the
     * clipboard, reusing the same [clearClipboard] the D-36/D-38 quick-paste flow already calls after a
     * paste (P+ `clearPrimaryClip()` / the pre-P `newPlainText("", "")` fallback), just triggered directly
     * by the user instead of automatically after a paste. The clipboard chips this button sits next to are
     * now stale (there is nothing left to show), so the bar reverts to its own ordinary empty state - the
     * exact same state a fresh field opens with when the clipboard already happens to be empty.
     */
    private fun clearClipboardFromSuggestionBar() {
        clearClipboard()
        // D-428: clearClipboard()'s own Binder call has already emptied the clipboard synchronously by the
        // time it returns, but clipboardPeekAvailable is otherwise only refreshed by the *asynchronous*
        // OnPrimaryClipChangedListener notification - reading the stale (still-true) value here would flash
        // the peek button in clearSuggestions()'s own setSuggestionBarItems() call below, right before that
        // listener eventually fires and corrects it. Recomputing it explicitly here closes that window.
        updateClipboardPeekAvailability()
        clearSuggestions()
    }
    
    /**
     * D-156: the extra row menu's touch-zone-visualisation toggle - flips [AdaptKeyboardView.showTouchModel]
     * live, unlike its only prior use (D-24) which was confined to a separate, non-live preview keyboard in
     * [de.froehlichmedia.adaptkey.settings.TouchModelActivity]. Session-only, like
     * [credentialModeManuallyActivated] - resets on the next keyboard presentation. D-187: no longer closes
     * the row - see [closeExtraRow]'s own KDoc.
     */
    private fun toggleTouchZoneVisualization() {
        val visible = !(keyboardView?.showTouchModel ?: false)
        keyboardView?.showTouchModel = visible
        extraRow?.touchZoneVisible = visible
        // D-541: the same snap-in vibration the glide toggle plays, on engage only.
        if (visible) {
            keyboardView?.playToggleSnapHaptic()
        }
    }
    
    /**
     * D-142: the credential-mode switch (D-713: in the suggestion bar's row and in the extra row's menu) - manually switches the currently focused field
     * into credential mode (the saved-username/email suggestion list, immediate learning on submit) when
     * it could not be auto-detected (see [LoginFieldDetector] - `InputType` has no signal for a plain
     * username field at all, and real apps do not always set it even for an email field). Activates as
     * [weakSignalKind] when that nudge is what prompted the tap (so domain completion still works for a
     * weak-signal *email* field, not just a generic username fallback), or plain [LoginFieldKind.USERNAME]
     * when tapped with no signal at all. A no-op for a field already reliably classified as EMAIL/PASSWORD -
     * those are not user-toggleable. Tapping again while manually active switches back off.
     */
    private fun toggleCredentialMode() {
        // D-669: the flag wins absolutely - a manual credential activation in an incognito-effective
        // field would read the saved credential store straight into the bar (the one suggestion source
        // that bypasses the bundled-only provider gate), so the tap no-ops there. The confirmed 2026-12-21
        // call; the button stays reachable but changes nothing in this mode.
        if (incognitoEffective) {
            diag("AdaptKey") { "toggleCredentialMode: no-op - incognito effective" }
            return
        }
        if (credentialModeManuallyActivated) {
            loginFieldKind = LoginFieldKind.NONE
            credentialModeManuallyActivated = false
        } else if (loginFieldKind == LoginFieldKind.NONE) {
            loginFieldKind = weakSignalKind.takeIf { it != LoginFieldKind.NONE } ?: LoginFieldKind.USERNAME
            credentialModeManuallyActivated = true
        }
        rearmShiftForFieldMode()
        showFieldModeButtons()
        refreshGlideFieldAllowed()
        refreshSuggestions()
    }
    
    /** D-731: an automatic capital does not outlast the switch to a mode without any, and comes back after it. A Shift tapped by hand stays. */
    private fun rearmShiftForFieldMode() {
        if (composing.isEmpty() && !shiftPressed) {
            currentInputConnection?.let { armShiftForNextWord(it) }
        }
    }
    
    /** D-713: the lines of the menu behind the extra row's three dots. The login entry is only there where it has an effect. */
    private fun extraRowMenuItems(): List<ExtraRowMenuView.Item> {
        val items = mutableListOf(
            ExtraRowMenuView.Item("⚙", getString(R.string.d713_settings), null) { openSettingsApp() },
            ExtraRowMenuView.Item("🎯", getString(R.string.d713_touch_zones), keyboardView?.showTouchModel == true) { toggleTouchZoneVisualization() }
        )
        val canSwitchLogin = loginFieldKind == LoginFieldKind.NONE || credentialModeManuallyActivated
        if (canSwitchLogin && !isPasswordField && !incognitoEffective && !urlMode && !noSuggestionsField) {
            items += ExtraRowMenuView.Item("🔑", getString(R.string.d713_login_data), credentialModeManuallyActivated) { toggleCredentialMode() }
        }
        return items
    }
    
    /** D-729: the lines of the mode button's menu. The code mode is left out where the field has a behaviour of its own. */
    private fun modeMenuItems(): List<ExtraRowMenuView.Item> {
        val items = mutableListOf(
            ExtraRowMenuView.Item(ExtraRowView.INCOGNITO_ICON, getString(R.string.d669_extra_row_incognito), incognitoEffective) { toggleIncognito() }
        )
        if (isCodeModePossible) {
            items += ExtraRowMenuView.Item(CodeModeSign.text(this, isForApp = false), getString(R.string.d729_code_mode), isCodeMode) { toggleCodeMode() }
            val app = codeModeField?.packageName
            if (app != null && app != packageName) {
                items += ExtraRowMenuView.Item(CodeModeSign.text(this, isForApp = true), getString(R.string.d729_code_mode_app), codeMode.appRemembered) {
                    toggleCodeModeForApp(app)
                }
            }
        }
        return items
    }
    
    /** D-729: opens the menu of the mode button. */
    private fun openModeMenu() = openRowMenu(modeMenuItems(), getString(R.string.d729_modes))
    
    /** D-713: opens the menu of the extra row's three dots. */
    private fun openExtraRowMenu() = openRowMenu(extraRowMenuItems(), getString(R.string.d713_menu))
    
    private fun openRowMenu(items: List<ExtraRowMenuView.Item>, title: String) {
        val menu = extraRowMenu ?: return
        val row = extraRow ?: return
        val wrapper = inputWrapper ?: return
        val start = SystemClock.uptimeMillis()
        val bounds = Rect(0, 0, row.width, row.height)
        wrapper.offsetDescendantRectToMyCoords(row, bounds)
        menu.show(items, bounds.bottom, if (row.width > 0) bounds.right else wrapper.width, SkinResolver.resolve(settings.keyboardSkin, this), title)
        diag("AdaptKey") { "openRowMenu: tookMs=${SystemClock.uptimeMillis() - start}" }
    }
    
    /** D-729: takes over what is known about the mode into the field that starts now. */
    private fun startCodeMode(info: EditorInfo?, restarting: Boolean) {
        val next = CodeModePolicy.Field(info?.packageName, info?.fieldId ?: 0)
        val isSameField = CodeModePolicy.isSameField(restarting, codeModeField, next)
        codeMode = CodeModePolicy.onFieldStart(codeMode, isSameField, codeModeApps.contains(next.packageName))
        codeModeField = next
        if (codeMode.effective) {
            diag("AdaptKey") { "startCodeMode: effective=$isCodeMode sameField=$isSameField $codeMode" }
        }
    }
    
    /** D-729: the code mode for the current field, from the mode button's menu or from the button in the suggestion bar. */
    private fun toggleCodeMode() = changeCodeMode(CodeModePolicy.onToggle(codeMode))
    
    private fun toggleCodeModeForApp(app: String) {
        val next = CodeModePolicy.onToggleApp(codeMode)
        if (next.appRemembered) codeModeApps.add(app) else codeModeApps.remove(app)
        changeCodeMode(next)
    }
    
    /**
     * D-729: switches the code mode. The word being typed stays as it stands, in both directions, and nothing that came before the
     * switch can change the text after it: neither a correction to be undone nor a space that is still due.
     */
    private fun changeCodeMode(next: CodeModePolicy.State) {
        val ic = currentInputConnection
        ic?.finishComposingText()
        clearComposing()
        casus.forget()
        addressLead.close()
        pendingMergeChar = null
        resetWordEndShift()
        clearUndo()
        revertSuppressedWord = null
        pendingSuggestionSpace = false
        lastSpaceWriteTime = 0L
        previousWord = null
        previousPreviousWord = null
        hyphenChain.clear()
        codeMode = next
        finishedText = if (isCodeMode) "" else ic?.getTextBeforeCursor(MAX_CONTEXT_LOOKBACK, 0)?.toString().orEmpty()
        refreshGlideFieldAllowed()
        showProofreadButton()
        showWhetherLlmRuns()
        clearSuggestions()
        ic?.let { armShiftForNextWord(it) }
        showFieldModeButtons()
        if (isCodeMode && maybeArmFeatureTip(FeatureTipId.CODE_MODE, getString(R.string.d729_tip))) {
            showSuggestions()
        }
        diag("AdaptKey") { "changeCodeMode: effective=$isCodeMode $codeMode" }
    }
    
    /** D-729: the code mode offers nothing; only a tip may stand in the bar. */
    private fun clearBarInCodeMode() {
        clearSuggestions()
        if (featureTips.active != null) {
            showSuggestions()
        }
    }
    
    /**
     * D-669: the incognito toggle of the mode button's menu - the manual origin of the same field mode the platform
     * flag auto-activates. The tap semantics are [IncognitoPolicy.onToggle]'s confirmed state machine
     * (the tap always flips the effective mode; where the mode came from decides what the tap moves).
     * The deactivation tap closes the row immediately (the confirmed call), the activation/override
     * paths keep it open and pressed; the view's touch-learning gate and the bar re-render follow the
     * new mode at once, so a mid-word toggle switches the visible candidate source without a keystroke.
     */
    private fun toggleIncognito() {
        val after = IncognitoPolicy.onToggle(
            IncognitoPolicy.State(incognitoSessionOn, incognitoFieldOverrideOff, incognitoFlagField)
        )
        incognitoSessionOn = after.sessionOn
        incognitoFieldOverrideOff = after.fieldOverrideOff
        applyIncognitoState()
        diag("AdaptKey") {
            "toggleIncognito: effective=$incognitoEffective session=$incognitoSessionOn " +
                "override=$incognitoFieldOverrideOff flag=$incognitoFlagField"
        }
    }
    
    /**
     * D-669: pushes the current incognito mode everywhere it is consumed - the effective property, the
     * view's touch-learning gate, the extra row's pressed state and swipe-down suspension, and the row
     * itself (open while effective; on deactivation, closed after the short perceivable delay so the
     * un-pressed button stays visible - the D-669-followup). Toggle-only: the per-field derivation lives
     * in onStartInput (the state) and onStartInputView (the row).
     */
    private fun applyIncognitoState() {
        incognitoEffective = IncognitoPolicy.State(incognitoSessionOn, incognitoFieldOverrideOff, incognitoFlagField).effective
        keyboardView?.touchLearningFieldAllowed = !incognitoEffective
        showModes()
        extraRow?.swipeDownSuspended = incognitoRowPinned
        // D-675-followup: a mid-field toggle changes the log sink's suppression with the mode.
        refreshIncognitoDiagnosticSuppression()
        if (incognitoEffective) {
            cancelPendingIncognitoRowClose()
            extraRow?.open()
        } else {
            scheduleIncognitoRowClose()
        }
        showFieldModeButtons()
        refreshSuggestions()
    }
    
    /**
     * D-669-followup: schedules the deactivation close one visible beat later - see
     * [pendingIncognitoRowClose]. The runnable re-checks the mode (a tap within the window may have
     * re-activated it) and the row's own state before closing.
     */
    private fun scheduleIncognitoRowClose() {
        cancelPendingIncognitoRowClose()
        val runnable = Runnable {
            pendingIncognitoRowClose = null
            if (!incognitoEffective && extraRow?.isOpen == true) {
                closeExtraRow()
            }
        }
        pendingIncognitoRowClose = runnable
        handler.postDelayed(runnable, INCOGNITO_ROW_CLOSE_DELAY_MS)
    }
    
    private fun cancelPendingIncognitoRowClose() {
        pendingIncognitoRowClose?.let { handler.removeCallbacks(it) }
        pendingIncognitoRowClose = null
    }
    
    /**
     * D-185: the URL-keyboard toggle (D-713: in the suggestion bar's row) - flips [urlMode] itself (the same flag
     * [isUrlField] seeds it with on field entry), so every consumer that already reads it
     * (the view's own D-143 bottom row, [finalizeAndCommit]'s verbatim-commit branch, [refreshSuggestions]'
     * empty-bar branch) picks up the change with no separate state to keep in sync. Only reachable while
     * [showFieldModeButtons] is showing the button, i.e. only in a real URL-variation
     * field - [urlMode] reverts to the field's own default (on) the next time any field is focused.
     */
    private fun toggleUrlMode() {
        urlMode = !urlMode
        keyboardView?.urlMode = urlMode
        rearmShiftForFieldMode()
        showFieldModeButtons()
        refreshGlideFieldAllowed()
        refreshSuggestions()
    }
    
    /**
     * D-532/D-541: the extra row's glide-typing toggle - writes the `d516_glide_typing` setting
     * itself (the persisted boolean the settings screen's own switch reads back), so the shortcut and
     * the setting can never disagree.
     *
     * D-541 hardening: the stored truth is read DIRECTLY from the preferences (never the service's
     * settings snapshot) for the flip direction, and the reload + [applySettings] push into the view
     * happens SYNCHRONOUSLY here instead of relying only on the async shared-preferences listener
     * round-trip - the reported "kein Effekt" state (button snaps in, glide stays off) is exactly
     * what a broken async link would look like, and with the full post-state in the log a repeat
     * names its broken link from the log alone. The button state is also set directly here, so the
     * visual feedback is immediate. D-187: no longer closes the row - see [closeExtraRow]'s own KDoc.
     */
    private fun toggleGlideTypingFromExtraRow() {
        val prefs = SettingsStore.prefs(this)
        val stored = prefs.getBoolean(SettingsStore.KEY_GLIDE_TYPING_ENABLED, SettingsStore.DEF_GLIDE_TYPING_ENABLED)
        val next = !stored
        prefs.edit().putBoolean(SettingsStore.KEY_GLIDE_TYPING_ENABLED, next).apply()
        settings = SettingsStore.load(this)
        applySettings()
        extraRow?.glideTypingActive = next
        // D-541: the snap-in vibration - the Shift-Caps-Lock engagement feedback, on engage only.
        if (next) {
            keyboardView?.playToggleSnapHaptic()
        }
        diag(
            "AdaptKeyGlide",
            "extraRowToggle: stored=$stored pref=$next readback=" +
                "${prefs.getBoolean(SettingsStore.KEY_GLIDE_TYPING_ENABLED, SettingsStore.DEF_GLIDE_TYPING_ENABLED)} " +
                "settings=${settings.glideTypingEnabled} view=${keyboardView?.glideTypingEnabled} " +
                "fieldAllowed=${keyboardView?.glideFieldAllowed} surface=$surface"
        )
    }
    
    /**
     * D-694: switches the mini-LLM on or off from the extra row, the same setting as in the settings screen. Without a model there
     * is nothing to switch, so the tap opens the screen that explains how to get one.
     */
    private fun toggleLlmFromExtraRow() {
        if (llmModelStamp == 0L) {
            launchFromKeyboard(Tier3ModelActivity::class.java)
            return
        }
        val next = !settings.llmEnabled
        SettingsStore.prefs(this).edit().putBoolean(SettingsStore.KEY_LLM_ENABLED, next).apply()
        settings = SettingsStore.load(this)
        applySettings()
        if (next) {
            keyboardView?.playToggleSnapHaptic()
        }
        diag("AdaptKeySuggest") { "llm: switched on=$next" }
        if (composing.isNotEmpty()) {
            refreshSuggestions()
        } else {
            nextWords?.let { showNextWords(it) }
        }
    }
    
    // D-673 (Proofread Panel): one proofreading, from the tap on the button until its panel closes.
    private class Proofreading(val field: ProofreadField, val text: String, val review: ProofreadReview) {
        
        var run: ProofreadRun? = null
        var sentence: Pair<Int, Int>? = null
        var note: String? = null
        
        /** The word being typed, or null. */
        var editing: String? = null
        var isAllSelected = false
        
        /** What the checker says about each sentence. The log forgets after a minute, a run can take longer: so it is written at the end. */
        val trace = ConcurrentLinkedQueue<String>()
    }
    
    private var proofreading: Proofreading? = null
    
    /** What the last proofreading has done: the text after it, the changes that lead back, and the way back in the dictionary. */
    private class ProofreadUndo(val applied: String, val changes: List<ProofreadReview.Change>, val learning: List<() -> Unit>)
    
    private var proofreadUndo: ProofreadUndo? = null
    
    /** The language files read so far; without one the language cannot be proofread. */
    private val proofreadLanguages = HashMap<Language, ProofreadLanguage?>()
    
    private fun proofreadLanguage(): ProofreadLanguage? = proofreadLanguages.getOrPut(activeLanguage) {
        ProofreadLanguages.load(this, activeLanguage)
    }
    
    /** The button is there where the text can be proofread, with or without a model: the tap explains how to get one. */
    private fun showProofreadButton() {
        extraRow?.proofreadButtonVisible = !isPasswordField && !isCodeMode && !urlMode && !isUrlVariationField && proofreadLanguage() != null
    }
    
    /**
     * D-673: reads the whole field and checks it in the panel. The mini-LLM's switch does not matter here, because the tap asks for it
     * (the user's decision). Nothing gets into the field before the user applies it.
     */
    private fun startProofreading() {
        val language = proofreadLanguage()
        val ic = currentInputConnection
        if (language == null || ic == null || proofreading != null) {
            return
        }
        if (llmModelStamp == 0L) {
            launchFromKeyboard(Tier3ModelActivity::class.java)
            return
        }
        val isSaving = (getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
        if (llmLoadFailed || llmGenerationSuspended || llmSession.isPaused || isSaving) {
            Toast.makeText(this, R.string.d673_unavailable, Toast.LENGTH_LONG).show()
            return
        }
        finalizeAndCommit(ic, "")
        clearSuggestions()
        val field = ProofreadField.read(ic)
        if (field == null || field.text.isBlank()) {
            Toast.makeText(this, if (field == null) R.string.d673_unreadable else R.string.d673_empty, Toast.LENGTH_LONG).show()
            return
        }
        val isLong = field.text.length > PROOFREAD_MAX_CHARS
        val text = if (isLong) field.text.take(PROOFREAD_MAX_CHARS).substringBeforeLast(' ') else field.text
        val current = Proofreading(field, text, ProofreadReview(text))
        if (isLong) {
            current.note = getString(R.string.d673_truncated, text.length)
        }
        current.sentence = 1 to ProofreadText.sentences(text, language, settings.abbreviations).size
        val store = stores.getValue(activeLanguage)
        val folding = diacriticFoldingFor(activeLanguage)
        val abbreviations = settings.abbreviations
        val startedAt = SystemClock.elapsedRealtime()
        var modelMs = 0L
        val trace: ((String) -> Unit)? = if (diagLineAllowed) { line -> current.trace.add("$line at=${SystemClock.elapsedRealtime() - startedAt}") } else null
        val run = ProofreadRun(
            prepare = {
                val isLoaded = loadLlmForReading()
                diag("AdaptKeySuggest") { "proofread: loaded=$isLoaded ms=${SystemClock.elapsedRealtime() - startedAt} chars=${text.length}" }
                if (isLoaded) {
                    ProofreadChecker(text, language, abbreviations, ProofreadAlternatives(store, language, folding), trace) { before, sentence, variants ->
                        val askedAt = SystemClock.elapsedRealtime()
                        noteGenerationAttempt()
                        val answer = llmSession.scoreSentence(before, sentence, variants, PROOFREAD_LIMIT_MS)
                        noteGenerationCompleted(success = answer !is FormScores.Failed)
                        val ms = SystemClock.elapsedRealtime() - askedAt
                        modelMs += ms
                        llmStatistics.add(LlmStatistics.Count.MODEL_MS to ms)
                        answer
                    }
                } else {
                    null
                }
            },
            inBackground = ::runLlm,
            onMain = { task -> handler.post(task) },
            abort = { llmSession.cancel() },
            listener = object : ProofreadRun.Listener {
                
                override fun onSentence(number: Int, total: Int) {
                    current.sentence = number to total
                    showProofreading()
                }
                
                override fun onFindings(findings: List<ProofreadFinding>) {
                    current.review.add(findings)
                    showProofreading()
                }
                
                override fun onEnd(end: ProofreadRun.End, skipped: Int) {
                    diag("AdaptKeySuggest") {
                        "proofread: end=$end sentences=${current.sentence?.second} skipped=$skipped changes=${current.review.changeCount} " +
                            "ms=${SystemClock.elapsedRealtime() - startedAt} model=$modelMs"
                    }
                    val result = when {
                        end == ProofreadRun.End.FAILED -> getString(R.string.d673_failed)
                        skipped > 0 -> getString(R.string.d673_skipped, skipped)
                        current.review.changeCount == 0 -> getString(R.string.d673_none)
                        else -> null
                    }
                    endProofreadRun(current, result)
                }
            }
        )
        current.run = run
        proofreading = current
        proofreadUndo = null
        layOutForProofreading()
        showProofreading()
        run.start()
    }
    
    /** Loads the model, with the faster copy of its weights if there is plenty of memory. Blocks. */
    private fun loadLlmForReading(): Boolean {
        val memory = ActivityManager.MemoryInfo()
        (getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.getMemoryInfo(memory)
        val hasRoom = !memory.lowMemory && memory.availMem >= PROOFREAD_COPY_MIN_FREE
        noteGenerationAttempt()
        val loaded = llmSession.warmUpForReading(hasRoom)
        noteGenerationCompleted(success = loaded)
        diag("AdaptKeySuggest") { "proofread: free=${memory.availMem shr 20} MB copy=$hasRoom" }
        return loaded
    }
    
    /** The run is over: its memory goes back, the panel stays with what was found. */
    private fun endProofreadRun(current: Proofreading, message: String?) {
        if (current.run == null) {
            return
        }
        current.run = null
        current.trace.forEach { line -> diag("AdaptKeySuggest") { "proofread: $line" } }
        current.trace.clear()
        current.sentence = null
        current.note = listOfNotNull(current.note, message).joinToString("\n").ifEmpty { null }
        llmWarm = false
        runLlm(llmSession::release)
        showProofreading()
    }
    
    private fun cancelProofreadRun() {
        val current = proofreading ?: return
        current.run?.cancel()
        endProofreadRun(current, null)
    }
    
    private fun showProofreading() {
        val current = proofreading ?: return
        proofreadPanel?.render(
            ProofreadPanelView.State(
                current.review, settings.proofreadShowsOriginal, current.sentence, current.note, current.editing, current.isAllSelected
            )
        )
    }
    
    /** Gives the panel all the room, or shares it with the keyboard while a word is being typed; without a panel everything as usual. */
    private fun layOutForProofreading() {
        val current = proofreading
        showBlockBar()
        proofreadPanel?.visibility = if (current != null) View.VISIBLE else View.GONE
        keyboardContainer?.visibility = if (current == null || current.editing != null) View.VISIBLE else View.GONE
        suggestionRow?.visibility = if (current == null) View.VISIBLE else View.GONE
        if (current != null) {
            resetInlineSuggestions()
            suggestionRow?.visibility = View.GONE
            keyboardView?.numberRowRevealed = false
            extraRow?.closeImmediately()
        } else if (incognitoEffective) {
            extraRow?.open()
        }
        stretchInputView(current != null)
    }
    
    /** D-673: "back" leaves the word being typed, then the panel, and only then the keyboard. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean = proofreading != null && keyCode == KeyEvent.KEYCODE_BACK || super.onKeyDown(keyCode, event)
    
    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        val current = proofreading
        if (current == null || keyCode != KeyEvent.KEYCODE_BACK) {
            return super.onKeyUp(keyCode, event)
        }
        if (current.editing != null) finishRetyping(isKept = false) else closeProofreading()
        return true
    }
    
    /**
     * Learns and forgets what follows from the corrections that go into the field, see [ProofreadLearning]. Words of the mini-LLM only
     * change the word sequences; a word the user has typed counts like any other typed word.
     *
     * @return the way back, step by step
     */
    private fun learnFromProofreading(current: Proofreading): List<() -> Unit> {
        if (learningSuppressed) {
            return emptyList()
        }
        val before = fieldLearnings
        val back = ArrayList<() -> Unit>()
        back.add { fieldLearnings = before }
        inLearningOf(stores.getValue(activeLanguage)) { store ->
            val known = before.map { if (it.store === store) it.record else null }
            val learned = known.map { ProofreadLearning.InContext(it?.word.orEmpty(), it?.previousWord, it?.previousPreviousWord) }
            val kept: MutableList<FieldLearning?> = before.toMutableList()
            fieldLearnings = emptyList()
            for (step in ProofreadLearning.plan(current.review.text, current.review.words, learned)) {
                val old = step.learned?.let { known[it] }
                if (!step.isReplaced && old != null) {
                    val new = step.words.single()
                    moveContext(old, new)
                    back.add { moveContext(old.copy(previousWord = new.previous, previousPreviousWord = new.beforePrevious), learned[step.learned]) }
                    kept[step.learned] = FieldLearning(old.copy(previousWord = new.previous, previousPreviousWord = new.beforePrevious), store)
                    continue
                }
                if (old != null) {
                    takeBack(old)
                    back.add { giveBack(old) }
                    kept[step.learned] = null
                }
                for (word in step.words) {
                    val record = if (step.isTyped) learnInContext(word) else learnContextOf(word)
                    record?.let { back.add { takeBack(it) } }
                }
            }
            fieldLearnings = kept.filterNotNull() + fieldLearnings
        }
        diag("AdaptKeySuggest") { "proofread: learning steps=${back.size - 1}" }
        return back.asReversed()
    }
    
    /** Runs [block] with [store] as the active dictionary and leaves the state of the text being typed as it was. */
    private fun inLearningOf(store: DictionaryStore, block: (DictionaryStore) -> Unit) {
        val savedStore = dictionaryStore
        val savedWords = previousWord to previousPreviousWord
        val savedStart = tokenSentenceStart
        val savedRecent = recentLearnRecords.toList()
        dictionaryStore = store
        try {
            block(store)
        } finally {
            dictionaryStore = savedStore
            previousWord = savedWords.first
            previousPreviousWord = savedWords.second
            tokenSentenceStart = savedStart
            recentLearnRecords.clear()
            recentLearnRecords.addAll(savedRecent)
        }
    }
    
    private fun moveContext(old: LearnRecord, new: ProofreadLearning.InContext) {
        // A word that is still being counted has no word sequence yet.
        if (old.outcome != LearnOutcome.PENDING || old.isPendingInContext) {
            queueDictionaryWrite(old.word) {
                it.unlearnContext(old.word, old.previousWord, old.previousPreviousWord)
                it.learnContext(old.word, new.previous, new.beforePrevious)
            }
        }
    }
    
    private fun takeBack(record: LearnRecord) {
        if (record.isContextOnly) {
            queueDictionaryWrite(record.word) { it.unlearnContext(record.word, record.previousWord, record.previousPreviousWord) }
        } else {
            reverseLearning(record)
        }
    }
    
    private fun giveBack(record: LearnRecord) {
        when {
            record.isContextOnly -> queueDictionaryWrite(record.word) { it.learnContext(record.word, record.previousWord, record.previousPreviousWord) }
            record.outcome == LearnOutcome.PENDING -> {
                PendingLearnStore.increment(this, record.word)
                if (record.isPendingInContext) {
                    queueDictionaryWrite(record.word) { it.learnContext(record.word, record.previousWord, record.previousPreviousWord) }
                }
            }
            record.outcome != LearnOutcome.SKIPPED -> queueDictionaryWrite(record.word) { it.learn(record.word, record.previousWord, record.previousPreviousWord) }
        }
    }
    
    private fun learnInContext(word: ProofreadLearning.InContext): LearnRecord {
        previousWord = word.previous
        previousPreviousWord = word.beforePrevious
        tokenSentenceStart = word.previous == null
        return learnWord(word.word, SpellingEvidence.TYPED)
    }
    
    private fun learnContextOf(word: ProofreadLearning.InContext): LearnRecord? {
        if (word.previous == null || dictionaryStore.isBlacklisted(word.word)) {
            return null
        }
        queueDictionaryWrite(word.word) { it.learnContext(word.word, word.previous, word.beforePrevious) }
        return LearnRecord(word.word, word.previous, word.beforePrevious, LearnOutcome.SKIPPED, isContextOnly = true).also(::noteFieldLearning)
    }
    
    /** An unknown word the user has kept against a correction is right, e.g. a name. It is learned at once and not questioned again. */
    private fun learnKeptWords(current: Proofreading) {
        val kept = current.review.words.filter { it.correction != null && it.choice == ProofreadReview.Choice.ORIGINAL }
        val language = proofreadLanguage()
        if (learningSuppressed || kept.isEmpty() || language == null) {
            return
        }
        inLearningOf(stores.getValue(activeLanguage)) { store ->
            val alternatives = ProofreadAlternatives(store, language)
            for (word in kept.filter { alternatives.isUnknown(it.original) }) {
                val inContext = ProofreadLearning.inContext(current.review.text, word.start) ?: continue
                previousWord = inContext.previous
                previousPreviousWord = inContext.beforePrevious
                tokenSentenceStart = inContext.previous == null
                val isLearned = learnWordStrong(word.original)
                diag("AdaptKeySuggest") { "proofread: kept word learned=$isLearned" }
            }
        }
    }
    
    /** Closes the panel. The field stays as it is. */
    private fun closeProofreading() {
        val current = proofreading ?: return
        learnKeptWords(current)
        if (current.editing != null) {
            releaseKeys()
        }
        cancelProofreadRun()
        proofreading = null
        setSurface(InputSurface.LETTERS)
        layOutForProofreading()
    }
    
    private val proofreadPanelListener = object : ProofreadPanelView.Listener {
        
        override fun onClose() = closeProofreading()
        
        override fun onCancelRun() = cancelProofreadRun()
        
        override fun onFocus(position: Int) = changeReview { if (proofreading?.editing == null) it.focusAt(position) }
        
        override fun onStep(forward: Boolean) = changeReview { it.step(forward) }
        
        override fun onChoose(choice: ProofreadReview.Choice) = changeReview { it.choose(choice) }
        
        override fun onEdit() = startRetyping()
        
        override fun onEditDone() = finishRetyping(isKept = true)
        
        override fun onEditCancel() = finishRetyping(isKept = false)
        
        override fun onApply() = applyProofreading()
    }
    
    private fun changeReview(change: (ProofreadReview) -> Unit) {
        proofreading?.let { change(it.review) }
        showProofreading()
    }
    
    /** The word in focus can be typed anew: only this word, without suggestions and corrections. The keys do not reach the field. */
    private fun startRetyping() {
        val current = proofreading ?: return
        val word = current.review.focus ?: return
        current.editing = word.shown
        current.isAllSelected = word.shown.isNotEmpty()
        captureKeys(::handleRetypingKey)
        keyboardView?.onLongPressPopupListener = AdaptKeyboardView.OnLongPressPopupListener { _, alternative -> typeIntoWord(alternative) }
        keyboardView?.onBackspaceRepeatListener = AdaptKeyboardView.OnBackspaceRepeatListener { _ ->
            deleteFromWord()
            BackspaceRepeat.wordDelayMs(settings.backspaceRepeatSpeedPercent / 100.0)
        }
        setSurface(InputSurface.LETTERS)
        keyboardView?.capsLock = false
        keyboardView?.shifted = word.original.first().isUpperCase()
        layOutForProofreading()
        showProofreading()
    }
    
    private fun handleRetypingKey(key: Key) {
        val view = keyboardView ?: return
        when (key.code) {
            KeyCode.CHAR -> key.char?.let { typeIntoWord((if (view.shifted) it.uppercaseChar() else it).toString()) }
            KeyCode.TEXT -> typeIntoWord(key.label)
            KeyCode.SPACE -> typeIntoWord(" ")
            KeyCode.DELETE -> deleteFromWord()
            KeyCode.ENTER -> finishRetyping(isKept = true)
            KeyCode.SHIFT -> view.shifted = !view.shifted
            KeyCode.SYMBOL -> setSurface(InputSurface.SYMBOLS)
            KeyCode.LETTERS -> setSurface(InputSurface.LETTERS)
            KeyCode.EMOJI -> Unit
        }
    }
    
    private fun typeIntoWord(typed: String) {
        val current = proofreading ?: return
        val before = current.editing ?: return
        current.editing = (if (current.isAllSelected) "" else before) + typed
        current.isAllSelected = false
        keyboardView?.shifted = false
        showProofreading()
    }
    
    private fun deleteFromWord() {
        val current = proofreading ?: return
        val before = current.editing ?: return
        current.editing = if (current.isAllSelected) "" else before.dropLast(1)
        current.isAllSelected = false
        showProofreading()
    }
    
    private fun finishRetyping(isKept: Boolean) {
        val current = proofreading ?: return
        val typed = current.editing ?: return
        if (isKept) {
            current.review.retype(typed)
        }
        current.editing = null
        current.isAllSelected = false
        releaseKeys()
        setSurface(InputSurface.LETTERS)
        layOutForProofreading()
        showProofreading()
    }
    
    /** Writes the text into the field as the panel shows it, unless the field has changed meanwhile. */
    private fun applyProofreading() {
        val current = proofreading ?: return
        val ic = currentInputConnection ?: return
        val field = ProofreadField.read(ic)
        val changes = current.review.changes()
        closeProofreading()
        if (field == null || field.text != current.field.text || field.offset != current.field.offset) {
            diag("AdaptKeySuggest") { "proofread: field changed, nothing applied" }
            Toast.makeText(this, R.string.d673_stale, Toast.LENGTH_LONG).show()
            return
        }
        writeProofread(ic, field, changes)
        diag("AdaptKeySuggest") { "proofread: applied changes=${changes.size}" }
        proofreadUndo = ProofreadUndo(
            ProofreadReview.applied(field.text, changes), ProofreadReview.inverse(field.text, changes), learnFromProofreading(current)
        )
        // The editor reports the moved caret, and that clears the bar; the chip has to come after it.
        handler.postDelayed(::showProofreadUndo, PROOFREAD_UNDO_DELAY_MS)
    }
    
    private fun writeProofread(ic: InputConnection, field: ProofreadField, changes: List<ProofreadReview.Change>) {
        // The word at the caret may have been taken up again meanwhile; it can be one of those that change now.
        clearComposing()
        clearUndo()
        ProofreadField.write(ic, field, changes)
    }
    
    private fun showProofreadUndo() {
        if (proofreadUndo != null && proofreading == null) {
            val text = getString(R.string.d685_undo) + " · " + getString(R.string.d673_title)
            setSuggestionBarItems(listOf(SuggestionController.DisplayItem(text, SuggestionController.Kind.PROOFREAD_UNDO, "")))
        }
    }
    
    private fun undoProofreading() {
        val undo = proofreadUndo ?: return
        proofreadUndo = null
        val ic = currentInputConnection ?: return
        val field = ProofreadField.read(ic)
        clearSuggestions()
        if (field?.text == undo.applied) {
            writeProofread(ic, field, undo.changes)
            inLearningOf(stores.getValue(activeLanguage)) { undo.learning.forEach { it() } }
        } else {
            Toast.makeText(this, R.string.d673_stale, Toast.LENGTH_LONG).show()
        }
    }
    
    /**
     * D-516/G-09: re-derives the glide field gate from the current field kind/mode state and pushes
     * it into the view. Called wherever the state it reads changes: at the field start, by the extra row's two
     * toggles and, D-700, when an e-mail address begins or ends.
     */
    private fun refreshGlideFieldAllowed() {
        glideFieldAllowed = !isVerbatimField && !emailMode && !addressActive
        keyboardView?.glideFieldAllowed = glideFieldAllowed
    }
    
    /**
     * Deletes the whole previous word (G-02). An in-progress composing token is dropped outright;
     * otherwise the committed previous word (and the whitespace before the cursor) is removed via
     * [WordBoundary].
     */
    private fun deleteWord(ic: InputConnection) {
        pendingMergeChar = null
        resetWordEndShift()
        if (composing.isNotEmpty()) {
            clearComposing()
            ic.setComposingText("", 1)
            ic.finishComposingText()
            clearSuggestions()
        } else {
            val before = ic.getTextBeforeCursor(MAX_CONTEXT_LOOKBACK, 0) ?: ""
            val count = WordBoundary.wordDeleteLength(before)
            if (count > 0) {
                ic.deleteSurroundingText(count, 0)
            }
        }
        previousWord = null
        previousPreviousWord = null
        hyphenChain.clear()
    }
    
    /**
     * D-269: bluntly deletes a genuine, non-collapsed editor text selection and resets every pending
     * special-behaviour flag along with it (A-07's undo window, D-29's own pending auto-space, A-06's
     * pending merge char) - a selection takes priority over all of them, and none may fire for the
     * keystroke that acts on it. Called from [handleKey] before any of those would otherwise get a chance
     * to intercept the key first.
     */
    private fun consumeSelection(ic: InputConnection) {
        if (composing.isNotEmpty()) {
            ic.finishComposingText()
            clearComposing()
            clearSuggestions()
        }
        pendingMergeChar = null
        pendingSuggestionSpace = false
        // D-670: the selection gesture also breaks the double-space window - it is a caret
        // interaction, not typing, and the keystroke that acts on the selection must not see a
        // still-armed "first space" from before the selection was made.
        lastSpaceWriteTime = 0L
        clearUndo()
        ic.commitText("", 1)
        // D-699: the echo comes later, but the rest of this keystroke already asks about the collapsed caret.
        selectionCollapsed = true
        liveSelectionStart = -1
    }
    
    /**
     * D-699: deletes a genuine selection for a keystroke that replaces it, see [consumeSelection]. Shift is derived for the
     * start of the selection first, should the keystroke be faster than the debounce.
     *
     * @param ic the current input connection
     *
     * @return true when there was a selection
     */
    private fun takeSelection(ic: InputConnection): Boolean {
        if (selectionCollapsed || ic.getSelectedText(0).isNullOrEmpty()) {
            return false
        }
        settleShiftForSelection()
        consumeSelection(ic)
        return true
    }
    
    private fun handleBackspace(ic: InputConnection) {
        // D-536: the pending glide word is being hand-edited from now on - whatever the preview ends
        // up as, it is no longer the stroke's resolved word, so the boundary commit must commit the
        // EDITED token (ordinary composing semantics) instead of the stored form. The ordinary single
        // delete below edits the composing preview in place.
        glidePendingCommit = null
        glideFinalPass = null
        // D-416: the former D-262/D-406 guard here (a Backspace right after a still-pending A-12 auto-space
        // removes only that forced space, not cascading into the ordinary delete below) is gone, not merely
        // simplified - the deferred model never physically writes that space, so there is nothing to
        // intercept before the ordinary single-character delete below runs; a Backspace right after a bare
        // sentence-punctuation mark now simply deletes that mark, on the very first press, exactly like any
        // other character.
        // §41: a real, non-collapsed text selection takes priority over the ordinary single-character
        // delete below - Backspace must remove the selection itself, matching every other editor, not the
        // character before the cursor (which the selection may not even be adjacent to).
        //
        // D-149: gated on selectionCollapsed (the IME's own onUpdateSelection-confirmed state) rather than
        // trusting a bare InputConnection.getSelectedText(0) call alone - traced from a precise repro (a
        // D-62 mid-word reclaim, e.g. tapping into "diecwird" right after the "c", then Backspace): with
        // composingCursor mid-word and the caret genuinely collapsed (confirmed by the immediately preceding
        // onUpdateSelection), getSelectedText(0) still returned the whole reclaimed word non-empty on the
        // device tested (Google Keep) - taking this branch then wiped the entire reclaimed token via
        // commitText("", 1) instead of removing the single intended character, which is exactly the
        // "text gets shaken/rearranged" symptom reported as part of D-139. A genuine drag-selection is
        // unaffected - it always reports its non-collapsed bounds via onUpdateSelection first, which is
        // exactly how an IME learns about a selection in the first place.
        val selected = if (!selectionCollapsed) ic.getSelectedText(0) else null
        if (!selected.isNullOrEmpty()) {
            if (composing.isNotEmpty()) {
                ic.finishComposingText()
                clearComposing()
                clearSuggestions()
            }
            pendingMergeChar = null
            ic.commitText("", 1)
            return
        }
        // A backspace breaks the immediate context a pending merge (A-06) would have relied on.
        pendingMergeChar = null
        // D-45 / D-406: deleting a character (typically the punctuation just typed at a line/sentence
        // start) can leave the cursor back at a sentence start, where auto-capital must re-arm - this used
        // to be a standalone re-check right here, only for this one call site and only in the "re-arm on"
        // direction; folded into applyShiftAfterDelete() itself (called from both deleteComposingChar() and
        // deleteOneBefore() below), which now re-derives Shift fully, in both directions, for every deleted
        // character that is not itself a letter - see its own KDoc.
        if (composing.isNotEmpty()) {
            deleteComposingChar(ic)
        } else {
            deleteOneBefore(ic)
            // D-414-followup: a plain (non-held) Backspace deliberately still reclaims even where the
            // reactive caret-move path is suppressed (Gemini) - D-351's suppression exists only for the
            // cursor-handle-drag case, which a single keystroke never triggers; confirmed harmless in
            // practice by the manual Reclaim button already performing this exact reclaim safely right after
            // the same kind of delete. Immediate, not debounced - a single keystroke, not a rapid sequence
            // (see handleBackspaceRepeat/onBackspaceRepeatEnd for the held-repeat case, which must wait for
            // release instead, to avoid reclaiming on every tick of a fast hold - a real, previously-felt
            // performance cost, see AdaptKey-Progress.md's own note on this).
            // D-414-followup-2: no longer gated on reclaimOnCaretMoveSuppressed - the exact same "a single
            // keystroke is never a drag" reasoning above holds regardless of field, and restricting the eager
            // call to suppressed fields only left ordinary fields relying entirely on a subsequent
            // onUpdateSelection callback to reschedule scheduleReclaimAndChipRefresh() at the new (post-
            // delete) position; reported as a brief Reclaim-chip flash right after backspacing up to a word
            // boundary (behind a just-deleted punctuation mark, or a chip-accepted word's own forced trailing
            // space) - the callback-driven reschedule was not reliably fast/consistent enough across editors
            // to close that gap. Calling reclaimWordAtCaret() here directly, synchronously, removes the gap
            // entirely: composing becomes non-empty immediately when a word is actually found, so
            // reclaimPossible()'s own composing.isNotEmpty() guard hides the chip outright rather than
            // showing it for one frame first.
            reclaimWordAtCaret()
        }
    }
    
    /**
     * Removes the character immediately before the composing token's logical edit point (D-62: this may
     * be mid-word, not the end, while a reclaimed "after" fragment still follows), keeping the ambiguity
     * flags (A-05) in step and refreshing the composing text / suggestions. Re-arms Shift when the removed
     * character was uppercase (G-05 addendum).
     * 
     * When the edit point is already at the very start of composing - nothing left to remove on this side,
     * though a reclaimed "after" fragment may still be sitting there - the real character just before the
     * composing region is deleted instead, via [deleteOneBefore]. D-357: that deletion can expose a
     * *different* letter now sitting directly against composing with no delimiter between them (e.g.
     * deleting the space between "foo" and a reclaimed "ar" leaves "foo"'s own trailing "o" directly glued
     * to it) - the same boundary [de.froehlichmedia.adaptkey.gesture.WordExtent.reclaim] itself draws. Left
     * alone, that newly-adjacent word must be absorbed into composing (the document now reads one
     * continuous word, "fooar"), but composing's own text never grows to match, so [flipFirstInComposing]
     * (G-05's double-tap Shift) goes on to flip a character that is no longer the now-longer word's real
     * first letter. Real repro, traced from a real device log: reclaim "bar", Backspace once (composing
     * becomes "ar"), Backspace again at composing's own start deletes the delimiter before it and exposes a
     * directly-adjacent preceding letter; composing still reads "ar" (soon "bar" again once retyped) even
     * though the visible word is now longer. Handled by re-deriving the composing token from scratch via
     * [reclaimWordAtCaret] - the same mechanism a fresh tap into the word already uses - rather than
     * hand-rolling a character-by-character merge (and its own [composingFlags]/[composingTaps]
     * bookkeeping); [reclaimWordAtCaret] already correctly defers to [applyShiftAfterDelete]'s own
     * `shiftArmedByDelete` result from the deletion just above (D-335), so Shift state is unaffected by
     * going through it here. A non-word-character newly exposed (the ordinary case - the deleted character
     * merely uncovers a genuine word boundary, e.g. another space or the start of the field) keeps the
     * original, simpler behaviour unchanged; a word character is a letter or, since D-544, the plain
     * apostrophe - backspacing up against "ist'" while composing "s" must absorb the whole "ist's", not
     * stop at the apostrophe as if it were a delimiter.
     * 
     * @param duringRepeat D-138: true when called from [handleBackspaceRepeat] - passed through to
     *        [refreshSuggestions] to skip its more expensive per-keystroke lookups for this tick (see there)
     */
    private fun deleteComposingChar(ic: InputConnection, duringRepeat: Boolean = false) {
        if (composingCursor == 0) {
            // D-62: batched so the app never observes the selection mid-shift - deleteOneBefore()'s
            // deleteSurroundingText() moves the still-active composing region (holding the untouched
            // "after" fragment) left by one character before composingAnchor is adjusted to match.
            ic.beginBatchEdit()
            try {
                if (deleteOneBefore(ic)) {
                    // D-357: checked *after* the deletion - it is whatever character the deletion just
                    // exposed immediately before composing, not the deleted character itself, that decides
                    // whether composing must now absorb an adjacent word (see this function's own KDoc).
                    val exposedChar = ic.getTextBeforeCursor(1, 0)?.singleOrNull()
                    if (exposedChar != null && WordExtent.isWordChar(exposedChar)) {
                        ic.finishComposingText()
                        clearComposing()
                        reclaimWordAtCaret()
                    } else if (composingAnchor >= 0) {
                        composingAnchor--
                    }
                }
            } finally {
                ic.endBatchEdit()
            }
            return
        }
        val index = composingCursor - 1
        val deleted = composing[index]
        composingFlags.removeAt(index)
        if (index < composingTaps.size) {
            composingTaps.removeAt(index)
        }
        composing.deleteCharAt(index)
        composingCursor--
        if (composing.isEmpty()) {
            ic.setComposingText("", 1)
            ic.finishComposingText()
            clearSuggestions()
            composingAnchor = -1
        } else {
            updateComposing(ic, duringRepeat)
            refreshSuggestions(duringRepeat)
        }
        applyShiftAfterDelete(deleted, ic)
    }
    
    /**
     * Deletes the single character before the cursor. When there is nothing to delete in the current
     * editable (the cursor is at the very start of the entry), a real DEL key event is sent instead so
     * the editor can join with the previous line/entry if it supports it (D-10).
     * 
     * D-248: when [composing] is empty, this is a plain backspace into already-committed text (as opposed
     * to this function's other call site inside [deleteComposingChar], reached only while [composing] is
     * still non-empty, i.e. actively re-editing an already-open token, not "returning" to a finished word) -
     * checked via [maybeUnlearnOnBackspaceReturn].
     * 
     * @return true when a character was removed from the editable, false when the DEL fallback was used
     */
    private fun deleteOneBefore(ic: InputConnection): Boolean {
        val before = ic.getTextBeforeCursor(1, 0)
        if (before.isNullOrEmpty()) {
            // D-10: nothing to delete here; let the editor decide (e.g. merge list items / lines).
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
            return false
        }
        val wasComposingEmpty = composing.isEmpty()
        val deleted = before[0]
        ic.deleteSurroundingText(1, 0)
        applyShiftAfterDelete(deleted, ic)
        if (wasComposingEmpty) {
            maybeUnlearnOnBackspaceReturn(ic)
        }
        return true
    }
    
    /**
     * Handles one tick of an accelerating backspace hold (D-07 / D-31). The first tick (step 0) resets the
     * hold state. While a composing token is present its characters are removed first; afterwards the
     * committed text is deleted character-wise, switching to word-wise once [BackspaceRepeat.deletesWord].
     * 
     * D-255: [BackspaceRepeat.deletesWord] is checked *before* `composing.isNotEmpty()`, not after - once
     * past the word-mode threshold, a whole word must be removed every tick regardless of whether §58's own
     * reactive [reclaimWordAtCaret] (fired from the previous tick's own `onUpdateSelection` callback, since
     * every plain single-character/word deletion below briefly leaves the caret collapsed on a word
     * boundary) has since refilled [composing] with the next word. Confirmed via a real device log: once
     * `backspaceHeldChars` crossed [BackspaceRepeat.WORD_MODE_AFTER_CHARS], the repeat cadence correctly
     * slowed to [BackspaceRepeat.WORD_DELAY_MS] (proving `deletesWord` was already returning true), but
     * deletion kept removing exactly one character per tick anyway - the reactive reclaim had refilled
     * `composing` in between ticks, so the old branch order took the character-wise path unconditionally
     * whenever `composing` was non-empty, permanently locking the hold into the slow, single-character
     * cadence the word-mode switch was meant to avoid.
     * 
     * @param step the 0-based repeat index (0 resets the hold)
     * @return the delay in milliseconds before the next repeat tick
     */
    private fun handleBackspaceRepeat(step: Int): Long {
        val speedFactor = settings.backspaceRepeatSpeedPercent / 100.0
        val ic = currentInputConnection ?: return BackspaceRepeat.wordDelayMs(speedFactor)
        if (step == 0) {
            backspaceHeldChars = 0
            clearUndo()
        }
        pendingMergeChar = null
        if (BackspaceRepeat.deletesWord(backspaceHeldChars)) {
            if (composing.isNotEmpty()) {
                // D-255: discard a composing token §58 may have reactively reclaimed since the previous
                // tick - finishComposingText() only un-marks it as composing, it does not change any
                // characters, so the real document text (about to be read and bulk-deleted below) is
                // unaffected either way.
                ic.finishComposingText()
                clearComposing()
            }
            val before = ic.getTextBeforeCursor(MAX_CONTEXT_LOOKBACK, 0) ?: ""
            val count = WordBoundary.wordDeleteLength(before)
            if (count > 0) {
                ic.deleteSurroundingText(count, 0)
                backspaceHeldChars += count
            } else {
                // Nothing left in this editable: fall back to a DEL key event (D-10).
                sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
            }
        } else if (composing.isNotEmpty()) {
            deleteComposingChar(ic, duringRepeat = true)
            backspaceHeldChars++
        } else if (deleteOneBefore(ic)) {
            backspaceHeldChars++
        }
        // D-657: a hold deleting through a digit run must not strand stale chips between ticks - the
        // ticks themselves render nothing while composing stays empty, so one validated render per tick
        // while the state is live (showSuggestions' own takeover validation drops or keeps it).
        if (timeCompletionItems != null) {
            showSuggestions()
        }
        // D-31: the next-tick delay follows the char/word-wise phase from the running deletion count,
        // scaled by the user's repeat speed setting.
        return BackspaceRepeat.nextDelayMs(backspaceHeldChars, speedFactor)
    }
    
    /**
     * D-414-followup: fires exactly once, when a genuine backspace *hold* ends (see
     * [AdaptKeyboardView.OnBackspaceRepeatEndListener]'s own KDoc) - the held-repeat counterpart to
     * [handleBackspace]'s own single-tap reclaim bypass right below it. Deliberately does **not** reclaim on
     * every [handleBackspaceRepeat] tick - a fast hold can tick every 35-330ms (see [BackspaceRepeat]), and
     * reclaiming that often was a real, previously-felt performance cost for an unrelated reason (D-138) this
     * project is not about to reintroduce for a new one. Only actually reclaims where the reactive path is
     * suppressed in the first place (Gemini) - for every other app, the reactive mechanism has already kept
     * up throughout the hold, so this would be a harmless but pointless no-op there.
     */
    private fun handleBackspaceRepeatEnd() {
        if (reclaimOnCaretMoveSuppressed) {
            reclaimWordAtCaret()
        }
    }
    
    /**
     * D-406: what Shift should become once the position right before it is reached by deleting [deleted],
     * per §6/G-05's own two-tier model - a position reached by deleting a *letter* is a deliberate exception
     * to the ordinary "derive from context" rule (the deleted letter's own case is the only signal, so a
     * delete-then-retype reproduces exactly what was there); a position reached by deleting anything else
     * (punctuation, whitespace, a digit) is not special at all and gets the same context re-derivation any
     * other newly-reached position does ([armShiftForNextWord]).
     * 
     * Addendum to G-05 (+ D-08): when the deleted character was an uppercase letter, Shift is re-armed so
     * the next keystroke reproduces an uppercase character. A deleted lowercase letter sets Shift off
     * outright - not merely left alone, which is the exact bug this reworks: a stale "on" from elsewhere
     * (e.g. a sentence-start arm that never got the chance to re-derive before the delete) must not survive
     * past deleting an ordinary lowercase letter, since a plain letter deletion is never itself a sentence
     * start.
     * 
     * D-406: no longer a third, hard "off" branch for whitespace - the deliberately-simpler fix. Deleting
     * punctuation or whitespace was never actually a sentence-start signal by itself (unlike a deleted
     * letter, whose own case *is* the whole signal) - re-deriving from [armShiftForNextWord] already yields
     * the right answer in both directions (on when the resulting position genuinely is a sentence start,
     * off otherwise) without a separate hard-coded "off" step first. This also folds in and replaces D-45's
     * former standalone re-check in [handleBackspace] (which only ever handled the "on" direction, gated to
     * one call site) - every caller of this function now gets the same full, bidirectional re-derivation.
     * 
     * @param ic threaded through to [armShiftForNextWord] for the non-letter case
     */
    private fun applyShiftAfterDelete(deleted: Char, ic: InputConnection) {
        when {
            // D-729: no capital that was not asked for, also not the one just deleted.
            isCodeMode -> keyboardView?.shifted = false
            deleted.isUpperCase() -> {
                keyboardView?.shifted = true
                shiftArmedByDelete = true
                // D-404-followup: also arms the C-07 grace guard, exactly like a surprising field-mandated
                // arm does - confirmed directly with the user as a real, recurring case: a reflexive Shift
                // press, learned from years of other keyboards defaulting back to lower-case here (this
                // app's own D-335/D-406 fix deliberately does not), un-does the now-correct re-armed capital
                // before the user consciously registers it is already right. Without this, shiftGuardedArm/
                // shiftArmTime stay at whatever stale value the last genuine word-start armShiftForNextWord()
                // call left them at, so the very next Shift press was never actually guarded at all.
                shiftGuardedArm = true
                shiftArmTime = SystemClock.uptimeMillis()
            }
            deleted.isLowerCase() -> keyboardView?.shifted = false
            else -> armShiftForNextWord(ic)
        }
    }
    
    /**
     * D-370: resolves the [SENTENCE_PUNCTUATION] mark an A-12 deferred space is actually pending against,
     * skipping over a single trailing closing double-quote first. [handlePunctuationDelimiter] commits such
     * a quote without materialising the space (it glues onto the mark, same as a punctuation run) - so
     * whatever commits next must still see the mark underneath the quote, not the quote itself, to know a
     * space is still owed. A quote right after a bare `SENTENCE_PUNCTUATION` mark with nothing composing is
     * structurally unambiguous as closing - nobody opens a new quote with no space directly after `.`/`!`/
     * `?`/`,`.
     * 
     * @param textBeforeCursor the last one or two characters immediately before the cursor
     * @return the pending mark, or `null` when no space is actually pending here
     */
    private fun pendingSentenceMark(textBeforeCursor: String): Char? {
        val last = textBeforeCursor.lastOrNull() ?: return null
        if (last in SENTENCE_PUNCTUATION) {
            return last
        }
        if (last == '"' && textBeforeCursor.length >= 2) {
            val beforeQuote = textBeforeCursor[textBeforeCursor.length - 2]
            if (beforeQuote in SENTENCE_PUNCTUATION) {
                return beforeQuote
            }
        }
        return null
    }
    
    /** The decimal separator of the system region, as on the number page's key. */
    private fun decimalSeparator(): Char = CalculatorLocale.resolve(resources.configuration.locales.get(0)).decimalSeparator
    
    /**
     * D-720: writes the region's decimal [separator] into a number field. Most number fields take only the full
     * stop, whatever the region, and silently drop anything else; which ones do is not declared anywhere. So the
     * field is asked: if the text before the caret is unchanged afterwards, the full stop follows.
     * 
     * Deliberately without a batch edit, as some editors (Jetpack Compose) apply a batch only at its end and
     * would still report the old text here.
     * 
     * @param ic the current input connection
     * @param separator the decimal separator of the system region, not the full stop
     */
    private fun commitDecimalSeparator(ic: InputConnection, separator: Char) {
        val before = ic.getTextBeforeCursor(MAX_CONTEXT_LOOKBACK, 0)?.toString()
        finalizeAndCommit(ic, separator.toString())
        if (before != null && ic.getTextBeforeCursor(MAX_CONTEXT_LOOKBACK, 0)?.toString() == before) {
            finalizeAndCommit(ic, ".")
        }
    }
    
    /**
     * D-416: commits a punctuation (or leading-digit) delimiter under the **deferred** auto-space model - no
     * space is ever inserted eagerly. Instead, "is a space (and, for `.`/`!`/`?`, a capital) pending right
     * here" is re-derived live from the real document on every call: composing empty (a genuine boundary,
     * not mid-word) and the character immediately before the cursor already a bare mark from
     * `SENTENCE_PUNCTUATION` (`.!?,`) with nothing materialised after it yet.
     * 
     * When a space is pending, [raw] decides what happens to it:
     * - another mark from `SENTENCE_PUNCTUATION` glues directly onto the previous one (a run, e.g. `"!?"`) -
     *   no space is ever inserted between them;
     * - a digit that [PunctuationSpaceGlue] recognises as continuing a decimal number in progress
     *   (`3.14`/`3,14`) glues directly onto the mark too - D-320's own case, folded into the same general
     *   "does this next character actually want a space before it" decision every other case already needs,
     *   rather than a separate insert-then-detect-and-retract mechanism;
     * - D-370: a closing double-quote glues directly onto the mark too, exactly like a punctuation run -
     *   materialising the space here would land it inside the quotes (`"Ja. "` instead of `"Ja."`);
     * - anything else materialises the pending space now, right before committing [raw] - the first point
     *   that genuinely needs the separator to exist.
     * 
     * D-370: "pending right here" is resolved via [pendingSentenceMark], which looks one character further
     * back when the character immediately before the cursor is a `"` left behind by the bullet above - so
     * whatever commits *after* the quote (another mark, or the next word's first letter via
     * [shouldMaterializeSpace]) still sees the mark underneath the quote and knows a space is still owed.
     * 
     * D-119/D-120: deliberately skipped when the delimiter would land mid-word (the caret sits before the
     * composing token's own end, so [finalizeAndCommit] delegates to `splitComposingAtCaretAndCommit`) - a
     * mid-word delimiter inserts the mark somewhere in the *middle* of the reconstructed text, where a
     * materialised space would land in the wrong place entirely.
     * 
     * E-01/U-01/P-01: also skipped entirely for a login/URL field - a `.` inside an e-mail address or a
     * domain name must never grow an uninvited space into the middle of it.
     * 
     * Shift is armed ([armShiftForNextWord]) immediately after a sentence-ending mark commits - safe to do
     * right away under the deferred model, unlike the old eager one, since [sentenceStartBefore]'s own
     * virtual-trailing-space handling (D-416) no longer needs a physical space to already exist first.
     * 
     * @param ic the current input connection
     * @param raw the punctuation (or leading-digit) character that delimits the token
     * @param replacesSelection D-699: whether [raw] replaces a selection, in front of which no space is pending
     */
    private fun handlePunctuationDelimiter(ic: InputConnection, raw: Char, replacesSelection: Boolean = false) {
        val fieldType = fieldInputType()
        val fieldChar = NumericFieldInput.charFor(raw, fieldType)
        if (fieldChar != raw) {
            handlePunctuationDelimiter(ic, fieldChar, replacesSelection)
            return
        }
        if (raw != '.' && NumericFieldInput.isNumber(fieldType) && raw == decimalSeparator()) {
            commitDecimalSeparator(ic, raw)
            return
        }
        // D-720: a separator in a number field never ends a sentence, so no space is owed in front of the next digit,
        // whatever the typing language's own decimal separator is.
        if (raw.isDigit() && NumericFieldInput.isNumber(fieldType)) {
            finalizeAndCommit(ic, raw.toString())
            return
        }
        if (isVerbatimField) {
            finalizeAndCommit(ic, raw.toString())
            return
        }
        // D-700: inside an address nothing is owed and nothing ends. A character that ends one is handled as usual.
        val insideAddress = addressBefore(ic) != null
        val belongsToAddress = if (insideAddress) EmailTokenPolicy.isDomainChar(raw) else startsAddress(ic, raw.toString())
        if (belongsToAddress) {
            ic.beginBatchEdit()
            try {
                if (!insideAddress) {
                    restoreTypedLocalPart(ic)
                }
                finalizeAndCommit(ic, raw.toString())
            } finally {
                ic.endBatchEdit()
            }
            return
        }
        ic.beginBatchEdit()
        try {
            val lookback = if (composing.isEmpty()) ic.getTextBeforeCursor(2, 0)?.toString() ?: "" else ""
            val pendingMark = pendingSentenceMark(lookback)
            val pending = pendingMark != null && !replacesSelection && !insideAddress
            val continuesRun = pending && raw in SENTENCE_PUNCTUATION
            val gluesDigit = pending && raw.isDigit() &&
                PunctuationSpaceGlue.gluesDigit(
                    ic.getTextBeforeCursor(2, 0)?.toString() ?: "",
                    LanguageRulesRegistry.rulesFor(activeLanguage).decimalCommaGluesDigits()
                )
            // D-370: a closing quote right after a still-pending mark glues onto it directly - see this
            // function's own KDoc for why the space must not materialise here.
            val closesQuote = raw == '"'
            if (pending && !continuesRun && !gluesDigit && !closesQuote) {
                ic.commitText(" ", 1)
                // D-269: guard the reactive reclaimWordAtCaret() this extra, now-batched commit's own
                // callback triggers - it is only an echo of this very commit, not a genuine subsequent caret
                // move (mirrors the identical D-123 guard for pendingSuggestionSpace). Only needed for this
                // branch, the one case that commits more than the mark alone.
                suppressNextReclaimSpaceReset = true
            }
            val atTokenEnd = composingCursor == composing.length
            finalizeAndCommit(ic, raw.toString())
            // D-651: a genuine sentence terminator also ends the n-gram chain. Until now, only a field
            // change, an external caret move and the G-02 whole-word delete cleared
            // previousWord/previousPreviousWord (S-07's own reset list) - a `.`, `!` or `?` committed the
            // next sentence's first word with the previous sentence's last word still in context, so
            // ordinary typing silently taught cross-sentence bigrams/trigrams ("Ende. Naechstes" learned
            // "ende -> naechstes") whose second element is whatever word happened to open the next
            // sentence - pure noise in the learned tables, surfaced verbatim by S-07's next-word chips at
            // every sentence boundary. The cut asks the same live question the capitalisation arming below
            // asks ([sentenceStartBefore]): bare `.`/`!`/`?` only - a comma is never a terminator, so it
            // never passes and A-02's "punctuation is not a context reset" comma behaviour is untouched -
            // with abbreviations/enumerators ("usw.", "1.") and the C-10 comma-line exception excluded by
            // the very same derivation. The word the mark itself delimits learned its ordinary mid-sentence
            // context inside [finalizeAndCommit] above; only the chain it hands forward dies here. Reset
            // BEFORE [armShiftForNextWord], so the bar's own refresh already renders with the cleared
            // context (no stale prediction chips at the pending boundary).
            if (raw != ',' && sentenceStartBefore(ic)) {
                previousWord = null
                previousPreviousWord = null
            }
            if (atTokenEnd && raw in SENTENCE_PUNCTUATION) {
                armShiftForNextWord(ic)
            }
            // D-674: the calculator evaluation. The '=' itself always committed verbatim above
            // (nothing is ever withheld); now the term boundary before the caret is walked,
            // parsed and evaluated, and a valid result arms the additive chip. Reaching here
            // means the field passed this function's own login/URL/no-suggestions gate; the
            // remaining gates (password field) live inside the call.
            if (raw == '=') {
                showCalcEvalChip()
            }
        } finally {
            ic.endBatchEdit()
        }
    }
    
    /**
     * D-677: the text snippet the word being typed stands for. Snippets are personal, so incognito fields do not read them; the fields
     * without ordinary suggestions do not offer them either.
     *
     * @return the snippet whose shortcut is exactly the composing token, or null
     */
    private fun composingSnippet(): Snippet? {
        if (composing.isEmpty() || incognitoEffective || isPasswordField || isVerbatimField) {
            return null
        }
        // "5adr" is not the shortcut "adr": a leading digit is committed on its own.
        if (tokenContextBefore.lastOrNull()?.isLetterOrDigit() == true) {
            return null
        }
        return SnippetStore.find(this, composing.toString())
    }
    
    /**
     * Finalises the composing token. First the retroactive token-repair rules are tried: a merge back
     * onto a preceding spurious letter-ambiguous space (A-06), then a split at a space-ambiguous tap or
     * a fully missed space (A-05). Failing those, the pending autocorrect and the capitalisation
     * hierarchy are applied; the result is committed followed by [delimiter], the committed word is
     * learned and the A-07 undo is armed when the committed form differs from what was typed.
     * 
     * @param spaceInferred when this delimiter is a standalone letter-ambiguous space, the letter
     *        inferred from the tap; armed for a possible merge of the next token (A-06)
     * @return D-122: the net number of characters this call actually inserted into the document (the
     *         committed word plus [delimiter], minus any characters it deleted immediately before the
     *         former composing token) - used by [splitComposingAtCaretAndCommit] to compute the "after"
     *         half's new anchor arithmetically instead of re-reading the editor's state after several
     *         prior edits in the same batch, see its own KDoc for why that mattered
     */
    private fun finalizeAndCommit(ic: InputConnection, delimiter: String, spaceInferred: Char? = null): Int {
        val startedAt = SystemClock.uptimeMillis()
        val outerTrace = commitPlanTrace
        commitPlanTrace = null
        // D-700: the word as typed, for a later "@" at the start of a single-line field.
        val context = if (composing.isEmpty()) null else tokenContextBefore
        val word = typedToken()
        val isWhole = composingCursor == composing.length
        val learnedBefore = commitLearnRecords.size
        try {
            val length = commitComposingToken(ic, delimiter, spaceInferred)
            if (addressLeadPossible) {
                val learned = commitLearnRecords.drop(learnedBefore)
                if (!isWhole || context != null && !addressLead.accepts(context) || !delimiter.all(EmailTokenPolicy::isLocalPartChar)) {
                    addressLead.close()
                } else {
                    addressLead.add(context, word, delimiter, ic.getTextBeforeCursor(CREDENTIAL_LOOKBACK, 0)?.toString().orEmpty(), learned)
                }
            }
            return length
        } finally {
            commitLearnRecords.subList(learnedBefore, commitLearnRecords.size).clear()
            // One line per word commit that reached the correction chain: main-thread time of the whole
            // commit vs the background time of the plan it used.
            commitPlanTrace?.let { trace ->
                diag("AdaptKeyHaptics") {
                    "pipeline commit: plan=${trace.status} mainMs=${SystemClock.uptimeMillis() - startedAt} " +
                        "bgMs=${trace.bgMs} planWaitMs=${trace.waitMs}"
                }
            }
            commitPlanTrace = outerTrace
        }
    }
    
    /** How the commit plan lookup of the commit in progress went, for its timing line. */
    private class CommitPlanTrace(val status: LatestTaskSlot.Status, val waitMs: Long, val bgMs: Long)
    
    private var commitPlanTrace: CommitPlanTrace? = null
    
    /** [finalizeAndCommit]'s body. */
    private fun commitComposingToken(ic: InputConnection, delimiter: String, spaceInferred: Char?): Int {
        val mergeChar = pendingMergeChar
        pendingMergeChar = null
        
        // D-142 / D-143: a login field's value, or a URL being entered, must never be touched by
        // autocorrect/capitalisation/token-repair, and (for a login field) must never be learned
        // fragment-by-fragment into the ordinary dictionary - each `.`/`@`/`-`/`_` is its own delimiter
        // under the ordinary composing-token model, so without this short-circuit an email address or a
        // domain name would be autocorrected/capitalised piecemeal as it is typed. Every fragment commits
        // exactly as typed instead; a login field's whole value is captured once, separately, from the
        // field's own committed text (see captureCredentialIfLoginField), never here - a URL is simply
        // never learned into the dictionary at all, matching how it is never suggested from either
        // (refreshSuggestions).
        if (isVerbatimField) {
            if (composing.isEmpty()) {
                ic.commitText(delimiter, 1)
                clearUndo()
                return delimiter.length
            }
            return commitVerbatimFieldFragment(ic, delimiter)
        }
        
        if (commitsAddress(ic, delimiter)) {
            return commitAddressPart(ic, delimiter)
        }
        
        if (composing.isEmpty()) {
            // D-533: a manual Space right after a glide commit's own trailing space is swallowed -
            // the separation already physically exists, so the habitual press (muscle memory from
            // typing, where the Space key IS the word separator) must not double it. Verified
            // against the real document (the D-29 precedent's ground-truth read), only in this
            // armed state - a space before anything else is never swallowed in general. Disarms the
            // flag, so a deliberate second Space still commits a real second space.
            if (pendingSuggestionSpace && delimiter == " " && ic.getTextBeforeCursor(1, 0)?.toString() == " ") {
                pendingSuggestionSpace = false
                return 0
            }
            // D-29: a punctuation mark right after an accepted suggestion removes the auto-added trailing
            // space, so it attaches to the word. Only in this armed state - spaces before a typed
            // punctuation are never stripped in general.
            if (pendingSuggestionSpace && isSpaceEatingPunctuation(delimiter)) {
                if (ic.getTextBeforeCursor(1, 0) == " ") {
                    ic.deleteSurroundingText(1, 0)
                }
            }
            pendingSuggestionSpace = false
            ic.commitText(delimiter, 1)
            // D-276/D-277: only a genuine non-whitespace character closes the A-07 undo window - a Space or
            // a blank Enter (delimiter "" or "\n") must not, so an accidental one reaching for Backspace
            // instead does not permanently forfeit the revert. Nothing needs recording at all any more
            // (D-276 dropped undoTrailingChars, D-277 dropped the single-shot suppressNextUndoClear guard
            // that briefly replaced it - see performAutocorrectUndo()'s own KDoc): the window's Backspace
            // handling in handleKey() only ever reverts once every trailing whitespace character, including
            // this one, has already been removed ordinarily, and performAutocorrectUndo() itself verifies
            // the caret is genuinely adjacent to undoCommitted/undoDelimiter before ever touching anything -
            // nothing needs to be armed or tracked here beyond simply not closing the window.
            if (delimiter.isNotEmpty() && delimiter.any { !it.isWhitespace() }) {
                clearUndo()
            }
            // D-137: a standalone digit or punctuation mark - composing was already empty - is exactly how
            // typing a time ("14:30") actually reaches this function: per the KeyCode.CHAR handler's own
            // "a leading digit is a delimiter" rule, digits (and punctuation like `:`) never sit in
            // `composing` when typed as a fresh token, so the ordinary word-commit path further below -
            // where showNextWordPredictions() normally runs - is never reached by a time at all. This is
            // why the original wiring inside showNextWordPredictions() alone never fired for the reported
            // case; checked here too, where digit/punctuation commits actually land. D-376: showSpeedUnitSuggestion()
            // rides along here for the identical structural reason - see its own KDoc.
            // D-530: one shared lookback read for all triggers - a null read behaves exactly like the
            // functions' own null reads used to (neither fires, the bar clears).
            // D-657: showTimeCompletionSuggestion() rides along as the third sibling - a bare digit run
            // (or its dot spelling) just before the caret offers the clock-time completion chips. The
            // shapes are disjoint by construction: D-137 needs the typed colon plus a following
            // whitespace, D-376 needs the trailing "km/", D-657 needs the run itself at the very end -
            // so at most one of the three can ever fire for one lookback.
            val beforeCursor = ic.getTextBeforeCursor(TIME_LOOKBACK, 0)
            // D-674: the calculator chip rides this chain as the fourth sibling - a delimiter
            // commit behind an anchored "=" must re-assert (never clear) the alive chip, because
            // a Space typed behind the "=" keeps it alive by explicit design. It reads its own
            // wider lookback, so the shared 16-char read below stays untouched.
            if (beforeCursor == null || (!showCalcEvalChip() && !showTimeSuggestion(beforeCursor) && !showSpeedUnitSuggestion(beforeCursor) && !showTimeCompletionSuggestion(beforeCursor))) {
                clearSuggestions()
            }            // A standalone letter-ambiguous space is a spurious space the next token may merge back onto.
            pendingMergeChar = spaceInferred
            armShiftForNextWordUnlessOpener(ic, delimiter)
            return delimiter.length
        }
        // D-119 / D-120: a caret sitting mid-word (not at the composing token's true end - a common state
        // since §58's reclaim-on-caret-move) means this delimiter must split the token at the caret,
        // rather than finalising the whole token with the delimiter appended at its end - previously true
        // regardless of caret position, for every delimiter (SPACE, typed punctuation, a long-press
        // symbol via commitLongPressSymbol()), since they all funnel through here.
        if (composingCursor != composing.length) {
            pendingMergeChar = mergeChar // restore for the recursive "before" finalisation below
            return splitComposingAtCaretAndCommit(ic, delimiter, spaceInferred)
        }
        pendingSuggestionSpace = false
        
        val typed = composing.toString()
        // D-403/D-359: a word just reverted via A-07 (performAutocorrectUndo) gets exactly one further,
        // unimpeded attempt at being committed as originally typed - see revertSuppressedWord's own KDoc.
        // Consumed here unconditionally, one-shot, regardless of whether it actually matches typed, so it
        // can never protect anything beyond this one next commit.
        val revertConfirmed = typed == revertSuppressedWord
        revertSuppressedWord = null
        // D-677: what stands for a text snippet is kept as typed and not learned. The context ends here, so that the next word
        // neither merges with the shortcut nor learns a pair with the word before it.
        if (composingSnippet() != null) {
            hyphenChain.clear()
            previousWord = null
            previousPreviousWord = null
            return commitVerbatim(ic, delimiter, learn = false)
        }
        // G-05 / D-263: a word-end Shift made this token's own casing explicit; commit it exactly as
        // composed, bypassing autocorrect, capitalisation (§6) and single-word correction — the user has
        // hand-finished it. This does NOT bypass A-05 split, though: a case lock only speaks to the FIRST
        // character's casing, not to whether the token is genuinely one word at all. A T-05 space-ambiguous
        // mistouch landing right where the user happens to press Shift can trigger the camelCase resolution
        // (Shift, then the next letter) by coincidence even though the real intent was two separate words -
        // root-caused from a real device log (see AdaptKey-History.md D-263): the live composing-preview
        // (§47/§49) never consulted composingCaseLocked and kept showing the split as pending, while this
        // function silently disagreed and committed the token verbatim, unsplit. Checked first, and only
        // here, so the ordinary (non-case-locked) path below is untouched.
        if (composingCaseLocked) {
            // D-352: a case-locked commit still respects the auto-split mode - only AUTOMATIC still applies
            // a found split silently here; CHIP_ONLY/OFF fall through to the plain commitVerbatim() below,
            // exactly like the ordinary (non-case-locked) path further down.
            // D-473: no competing whole-word correction is ever computed on this path (a case-locked token
            // bypasses autocorrect entirely, by design) - so CorrectionConfidence.forSplit is the only gate
            // available here, same backstop role it plays below (D-504: against the split's own
            // SPLIT_AUTO_APPLY_CONFIDENCE bar, no longer the aggressiveness level's).
            val split = if ('_' in typed || settings.autoSplitMode != AutoSplitMode.AUTOMATIC) {
                null
            } else {
                tokenRepair.trySplit(typed, spaceAmbiguousIndices(), previousWord)
                    ?.takeIf { it.confidence >= CorrectionConfidence.SPLIT_AUTO_APPLY_CONFIDENCE }
            }
            if (split != null) {
                val committedLength = applySplit(ic, split, delimiter, typed)
                armShiftForNextWordUnlessOpener(ic, delimiter)
                // D-559: the case-locked commit's own silent A-05 split is still an automatic
                // correction (the case lock only ever spoke to the casing, never to whether the
                // token is one word) - arm after applySplit returned, so this commit's own tick
                // (inside its learnWord calls) ran before the tip armed and can never count toward
                // it. The chip shows the resolved halves, the linguistic fix itself; their §6
                // casing lives inside applySplit and is deliberately not duplicated here.
                maybeArmAutocorrectTip(typed, split.resolvedLeft + " " + split.resolvedRight)
                return committedLength
            }
            return commitVerbatim(ic, delimiter)
        }
        // D-225: a token containing `_` is a technical identifier, not prose - no autocorrect, §6
        // capitalisation, token repair or dictionary learning of any kind must ever apply to it (unlike
        // commitVerbatim() above, which still learns the word - this is deliberately stronger). Checked
        // here, before dictChoice/diacriticWord/bestCorrection are even computed, so none of that search
        // runs for a token that can never resolve to a real dictionary word anyway.
        if ('_' in typed) {
            return commitVerbatim(ic, delimiter, learn = false)
        }
        // A-03: pick the dictionary/capitalisation for the recent context (German default, English or
        // Greek when explicitly active, English also auto-detected while German is active); suppress = a
        // confidently-foreign but unsupported language. D-106 stage 2: also suppressed when the token is
        // already a known word in some other consulted language (mandatory English + every G-01-cycle
        // language) - an embedded loanword like "Word" must never be silently corrected away.
        // D-458: tokenContextBefore is real document text (captureTokenContext() sets it straight from
        // getTextBeforeCursor()), already ending in whatever real whitespace actually precedes the caret
        // (e.g. "Test " right after committing "Test" + a space) - concatenating a further literal space
        // here produced a spurious double space ("Test  " + typed) once a second word was reached, never on
        // a field's very first word (tokenContextBefore == "" there, so only a harmless single leading
        // space resulted) - exactly why this silently escaped notice until now. The same bug existed at
        // refreshSuggestions()'s own identical call site (see its own D-458 note); this app already has the
        // correct, no-extra-space convention elsewhere (the sentence string built for the tier-3 prompt).
        val dictChoice = selectActiveDictionary("$tokenContextBefore$typed")
        // The decision reads below must see earlier commits' queued learning writes, as when those ran
        // synchronously; at typing speed they have long finished.
        dictionaryWriter.awaitIdle()
        // The background plan for exactly this key, if it read the same store generation (waited for when
        // it is already running, never when it is still queued); otherwise every step below runs
        // synchronously as before.
        val commitSnapshot = pipelineSnapshot(dictChoice)
        val planWaitStartedAt = SystemClock.uptimeMillis()
        val taken = commitPlanSlot.take(commitSnapshot.planKey(typed, revertConfirmed), COMMIT_PLAN_MAX_WAIT_MS) {
            isPlanUsable(it, commitSnapshot)
        }
        val plan = taken.value
        commitPlanSlot.clear()
        commitPlanTrace = CommitPlanTrace(taken.status, SystemClock.uptimeMillis() - planWaitStartedAt, plan?.totalMs ?: 0L)
        // D-172 (temporary diagnostic): the previous round's diag only showed the OR'd suppressAutocorrect,
        // which conflates two entirely different sources (A-03's foreign-language classification vs D-106
        // stage 2's cross-language protection) and never showed tokenContextBefore itself - needed now that
        // dictChoice.suppressAutocorrect was confirmed true for a context that should be a single word
        // (isForeign()'s own minWords=2 gate re-verified by hand against the current source and should not
        // have fired) - logging the raw context string is the only way to actually see why.
        val knownElsewhere = if (plan != null) {
            // The verdict cache reinforceFromTier3 reads, written here on the main thread.
            knownElsewhereVerdictToken = typed
            knownElsewhereVerdict = plan.knownElsewhere
            plan.knownElsewhere
        } else {
            knownInOtherLanguage(typed)
        }
        diag("AdaptKeyJitter") {
            "finalizeAndCommit: tokenContextBefore=\"$tokenContextBefore\" dictChoice.suppressAutocorrect=" +
                "${dictChoice.suppressAutocorrect} knownInOtherLanguage=$knownElsewhere"
        }
        // D-234: the user-facing autocorrect toggle folds into the exact same suppression flag D-106
        // stage 2 already uses - bestCorrection/rawCoordinateCorrection/trySplit (below) all already gate on
        // this one variable, so disabling autocorrect entirely reuses that existing architecture instead of
        // threading a new check through each of them separately. D-403/D-359: revertConfirmed folds into
        // the exact same variable for the exact same reason - a confirmed revert-retry is verbatim exactly
        // like the toggle-off case, it just needs one commit's worth of it rather than a standing setting.
        val suppressAutocorrect = CommitPlanner.suppressAutocorrect(
            dictChoice.suppressAutocorrect, knownElsewhere, settings.autocorrectEnabled, revertConfirmed
        )
        
        // A-06: merge the token onto a preceding spurious letter-ambiguous space, when linguistically valid.
        // D-234: also gated - a merge silently substitutes different text for what was typed, exactly the
        // behaviour the toggle promises to suppress. D-403/D-359: revertConfirmed gated the same way, for
        // the same reason.
        if (mergeChar != null && settings.autocorrectEnabled && !revertConfirmed) {
            val merged = tokenRepair.tryMerge(previousWord, mergeChar, typed)
            if (merged != null) {
                val committedLength = applyMerge(ic, merged, delimiter)
                armShiftForNextWordUnlessOpener(ic, delimiter)
                // D-559: the A-06 merge is a silent correction - arm after applyMerge returned
                // (see the case-locked split site for the tick-before-arm reasoning). The chip
                // shows the raw reconstruction; the §6 casing lives inside applyMerge.
                maybeArmAutocorrectTip(typed, merged)
                return committedLength
            }
        }
        
        // D-391: a broader cross-word fusion with the previously-committed word - unlike A-06 above, tries
        // every space-row connector unconditionally (no single evidence-gated inferred letter needed) and
        // genuinely merges both words into one, rather than only ever repairing the right-hand one. Gated on
        // its own dedicated setting (deliberately separate from C-21/C-22, see AutoMergeAggressiveness's own
        // KDoc for why) plus the same suppressAutocorrect this function's other silent-correction mechanisms
        // already respect.
        // D-477: deliberately NOT gated on dictChoice.suppressAutocorrect (A-03's "this context is foreign"
        // verdict). That verdict is computed from a context that includes the very token suspected of being
        // a typo - "Na hbarn" alone classifies as Tagalog on the real profiles - and a fusion is validated
        // against the *active* dictionary anyway (the fused word must exist there), which already
        // contradicts "this text is foreign". knownElsewhere, the autocorrect toggle and a confirmed revert
        // still veto it.
        val suppressFusion = knownElsewhere || !settings.autocorrectEnabled || revertConfirmed
        val previousWordForFusion = previousWord
        if (settings.autoMergeEnabled && !suppressFusion && previousWordForFusion != null) {
            val fusion = tokenRepair.tryFuseAcrossSpace(previousWordForFusion, typed)
            val level = settings.autoMergeAggressiveness
            val rejection = fusion?.let { level.rejection(it) }
            if (fusion != null) {
                diag("AdaptKeyJitter") {
                    "finalizeAndCommit: fusion candidate previous=\"$previousWordForFusion\" typed=\"$typed\" " +
                        "fused=\"${fusion.fused}\" frequency=${fusion.frequency} fragments=${fusion.fragments} " +
                        "oneLetter=${fusion.oneLetterFragment} level=$level " +
                        (rejection?.let { "rejected: $it" } ?: "accepted") +
                        " a03Foreign=${dictChoice.suppressAutocorrect}"
                }
            }
            if (fusion != null && rejection == null) {
                val committedLength = applyFusion(ic, previousWordForFusion, typed, fusion.fused, delimiter)
                if (committedLength != null) {
                    armShiftForNextWordUnlessOpener(ic, delimiter)
                    // D-559: the D-391 fusion is a silent correction - arm after applyFusion returned
                    // (the tick-before-arm reasoning of the split sites applies identically). The
                    // chip shows the two typed words joining into the fused one; the §6 casing of
                    // what landed lives inside applyFusion.
                    maybeArmAutocorrectTip("$previousWordForFusion $typed", fusion.fused)
                    return committedLength
                }
            }
        }
        
        // A-05: split the token at a space-ambiguous tap or a fully missed space, when valid. D-48: a token
        // that is a real word once its German diacritics are restored (umlauts / ß are first-class
        // characters) is never split - "konnen" is "können", not "ko nen". D-67 generalises this: a split
        // is also vetoed when a high-confidence single-word autocorrect exists (a low edit cost, e.g. a
        // single adjacent-key slip) - "kleiben" is "kleinen" (b/n are adjacent keys), not "klei" + "en".
        // D-154/D-155: diacriticWord is now also the actual correction below (not only a split veto), and
        // is deliberately evaluated against the German dictionary specifically and independent of
        // suppressAutocorrect/knownInOtherLanguage - "uber" (a bare ASCII token) reads as foreign to the
        // A-03 classifier without its umlaut, and "fur" happens to be a real English word, but neither is a
        // stronger signal than the umlauted form being an unambiguous, high-frequency German dictionary
        // entry - this project's own founding "umlauts are ordinary characters" principle says the restored
        // form should win. Confirmed via the bundled dict_en.tsv/dict_de.tsv: "fur" is a real (frequency
        // 366) English word, "uber" is in neither dictionary at all, while "für"/"über" are common German
        // words - Umlaut.fold() already round-trips both back to the bare ASCII form. Left off outside
        // German mode (G-01) - a user who explicitly switched to English/Greek does not want German umlaut
        // restoration forced onto their own explicit choice.
        // D-220 (temporary diagnostic): D-217's own handleKey timing log pointed at SPACE/punctuation as the
        // one keystroke class still slow after D-214/D-218 - this is the commit-time search chain behind it
        // (diacriticRestoration/bestCorrectionFor/trySplit/rawCoordinateCorrection below), never touched by
        // any of that work since a commit's own correction must stay synchronous. Timed per stage rather
        // than guessed, matching this project's own root-cause-before-fix convention - `adb logcat -s
        // AdaptKeyHaptics:D` shows the breakdown. Remove once D-220 is closed.
        val diacriticStartedAt = SystemClock.uptimeMillis()
        // D-234: diacriticWord is deliberately independent of suppressAutocorrect (see the comment on its
        // own use below) - the user-facing toggle is the one exception that must still gate it, since it is
        // itself a silent substitution the toggle promises to suppress. D-403/D-359: revertConfirmed is a
        // second, narrower such exception, for the same reason - checked explicitly rather than folded into
        // suppressAutocorrect, mirroring how the toggle itself is handled.
        val diacriticWord = if (plan != null) {
            plan.diacriticWord
        } else {
            CommitPlanner.diacriticWord(
                typed, previousWord, activeLanguage, settings.autocorrectEnabled, revertConfirmed, providers,
                incognitoEffective
            )
        }
        val diacriticMs = SystemClock.uptimeMillis() - diacriticStartedAt
        // D-207: a single search now answers both "what's the best correction" and "is it high-confidence
        // enough to veto a split" - previously two independent bestCorrection() searches for the exact
        // same token (highConfidenceCorrection() then autocorrectFor()), each running its own
        // store.correctionCandidates() scan, on every single commit. Gated on diacriticWord too (not just
        // suppressAutocorrect, as the old highConfidenceWord alone was) - split is vetoed by diacriticWord
        // regardless, so computing this at all in that case was already pure waste.
        val bestCorrectionStartedAt = SystemClock.uptimeMillis()
        // D-687: a word another language knows, but one slip away from a common one.
        val nearMiss = if (plan != null) {
            plan.nearMiss
        } else if (knownElsewhere && diacriticWord == null && !revertConfirmed) {
            CommitPlanner.nearMiss(commitSnapshot, typed)
        } else {
            null
        }
        val bestCorrection = if (plan != null) {
            plan.bestCorrection
        } else {
            CommitPlanner.nearMissCorrection(nearMiss) ?: CommitPlanner.bestCorrection(typed, previousWord, provider, diacriticWord, suppressAutocorrect, bundledOnly = incognitoEffective)
        }
        val bestCorrectionMs = SystemClock.uptimeMillis() - bestCorrectionStartedAt
        val bgBestCorrectionMs = plan?.bestCorrectionMs ?: 0L
        // A-03: an unsupported foreign context leaves the token as typed; otherwise the selected language's
        // autocorrect applies (A-01 enforced in provider). D-39: when the ordinary edit-distance autocorrect
        // finds nothing, fall back to raw-coordinate correction - walk the token's actual raw taps (T-02) and
        // see whether the geometrically next-most-plausible key at any one position (T-03) produces a known
        // word. This recovers slips the static keyboard-adjacency map cannot see, since that map never looks
        // at where the tap actually landed. D-154/D-155: diacriticWord (computed above, independent of
        // suppressAutocorrect) wins outright when present - skipping autocorrectFor/rawCoordinateCorrection
        // entirely in that case, not just as a tie-breaker, since an unambiguous umlaut restoration is a
        // strictly stronger signal than either.
        // D-404-followup: moved ahead of the split decision below (was previously computed only afterwards,
        // as a last resort once a split had already had its own, unprotected chance to win) - see trySplit's
        // own gating comment right below for why.
        // D-695: the mini-LLM prefers the typed word. Then no other search may rewrite it either.
        val preferred = if (bestCorrection == null && nearMiss?.verdict != ForeignNearMiss.Verdict.OFFER) null else llmInsteadOf(typed, bestCorrection?.word)
        val braked = preferred == typed
        val autocorrected = (preferred ?: bestCorrection?.word)?.takeUnless { braked }
        val rawCorrectedStartedAt = SystemClock.uptimeMillis()
        val rawCorrected = if (diacriticWord == null && !suppressAutocorrect && !braked && autocorrected == null) rawCoordinateCorrection(typed) else null
        val rawCorrectedMs = SystemClock.uptimeMillis() - rawCorrectedStartedAt
        val splitStartedAt = SystemClock.uptimeMillis()
        // D-226: suppressAutocorrect/knownElsewhere must veto a split exactly like it already vetoes
        // bestCorrection()/rawCoordinateCorrection() below - a token known in another consulted language
        // (D-106 stage 2, e.g. "commits", a real English word split into "com"+"its" against the German
        // dictionary) was never actually protected here, since this condition only ever checked
        // diacriticWord/bestCorrection's own confidence, not the same suppression flag every other
        // correction path in this function already respects.
        // D-352: CHIP_ONLY/OFF must never silently apply a split at commit either - the CHIP_ONLY case still
        // offers it via refreshSuggestions()'s own autocorrectSplitChip (reading the same debounced
        // composingPreviewRunnable result), never computed a second time here.
        // D-404-followup: rawCorrected != null now also vetoes a split, not only bestCorrection's own
        // highConfidence flag - explicit user design decision, confirmed from a real report ("Trobaner"
        // splitting at the "b" instead of correcting to "Trojaner", a genuine adjacent-key slip T-02's own
        // raw-coordinate search would have found). A split may only ever be attempted once every other
        // correction mechanism - diacritic restoration, the dictionary/edit-distance search, and now the
        // raw-coordinate fallback too - has already had its own chance and found nothing; it must never win
        // merely because it was decided first, only because nothing safer was actually available.
        // D-473: the veto above was never actually reaching that stated intent - bestCorrection?.highConfidence
        // means "the correction is a pure single adjacent-key edit" (cost <= ADJACENT_SUB_COST), not "the
        // correction is confidence-cleared". A cost-2 correction (e.g. a missing letter - "trotzde" ->
        // "trotzdem", "allerding" -> "allerdings", "direk" -> "direkt") could clear the same
        // AutocorrectAggressiveness.autoApplyThreshold every other silent correction needs and still be
        // discarded outright in favour of a split with no confidence check of its own at all. Widened to
        // autocorrected != null - any correction bestCorrection() actually returned already cleared that
        // exact threshold internally, so "found at all" and "confidence-cleared" are the same condition here.
        val split = if (
            !CommitPlanner.splitAllowed(diacriticWord, autocorrected, rawCorrected, suppressAutocorrect || braked, settings.autoSplitMode)
        ) {
            null
        } else if (plan != null && plan.splitComputed) {
            plan.split
        } else {
            // D-473: the backstop for when no competing correction exists at all to veto against (e.g.
            // "Schwimmtasche" -> "schwimmt"+"Asche", where nothing else in this chain found anything) -
            // TokenRepair.trySplit()'s own structural gates (frequency floor, not-both-nouns, ...) never had
            // an aggregate confidence check of their own; this compares the winning split's own
            // CorrectionConfidence.forSplit score rather than applying unconditionally once structurally
            // valid. D-504: the split now answers to its own bar instead of riding this function's
            // aggressiveness level - SPLIT_AUTO_APPLY_CONFIDENCE (0.90; a split rewrites two words, not
            // one) on top of forSplit's own SPLIT_SILENT_HALF_FREQUENCY floor (300; both halves of this
            // very example sit below it, so it can no longer apply silently at all).
            CommitPlanner.split(typed, spaceAmbiguousIndices(), previousWord, tokenRepair)
        }
        val splitMs = SystemClock.uptimeMillis() - splitStartedAt
        // The PR computed the per-word editor-read tally eagerly inside its plain-string diag lines;
        // main's gated lambda form would only restart it when a line is actually written, so the tally
        // is taken here once per finalizeAndCommit instead - identical numbers, correct even when the
        // recording toggle is off for a while and then switched on mid-session.
        val wordIpcTally = takeWordIpcTally()
        if (split != null) {
            // D-220: the split path returns before the dict=/suppressAutocorrect=/... diag further below is
            // ever reached, so it gets its own timing line here instead.
            diag("AdaptKeyHaptics") {
                "finalizeAndCommit: timing diacriticMs=$diacriticMs bestCorrectionMs=$bestCorrectionMs " +
                    "rawCorrectedMs=$rawCorrectedMs splitMs=$splitMs (split found) $wordIpcTally " +
                    "bgBestCorrectionMs=$bgBestCorrectionMs plan=${taken.status}"
            }
            val committedLength = applySplit(ic, split, delimiter, typed)
            armShiftForNextWordUnlessOpener(ic, delimiter)
            // D-559: the ordinary path's silent A-05 split - arm after applySplit returned (the
            // tick-before-arm reasoning of the case-locked split site applies identically). The chip
            // shows the resolved halves, the linguistic fix itself; their §6 casing lives inside
            // applySplit and is deliberately not duplicated here.
            maybeArmAutocorrectTip(typed, split.resolvedLeft + " " + split.resolvedRight)
            return committedLength
        }
        
        val corrected = diacriticWord ?: autocorrected ?: rawCorrected ?: typed
        if (bestCorrection != null || autocorrected != null) {
            countCorrection(braked)
        }
        if (nearMiss != null) {
            diag("AdaptKeyJitter") {
                "nearMiss: typed=$typed target=${nearMiss.target.word} kind=${nearMiss.target.kind} verdict=${nearMiss.verdict} " +
                    "reason=${nearMiss.reason} llm=$preferred corrected=$corrected taps=${commitSnapshot.tapAlternatives}"
            }
        }
        // D-172 (temporary diagnostic): reported that an unknown-but-clearly-close-to-a-common-word token
        // (e.g. "aks" -> "als") sometimes never autocorrects at all, despite every gate traced by hand
        // (cost, frequency, blacklist, foreign-language classification) looking like it should fire. The
        // one variable this log did not previously show is which dictionary actually ran the check -
        // logged here so the next repro settles it instead of guessing further.
        diag("AdaptKeyJitter") {
            "finalizeAndCommit: dict=${dictChoice.language} suppressAutocorrect=$suppressAutocorrect " +
                "diacriticWord=$diacriticWord autocorrected=$autocorrected rawCorrected=$rawCorrected"
        }
        // D-220: see the split path's own timing line above for context - this is the same breakdown for
        // the non-split path, the one D-217's own handleKey timing log actually pointed at.
        diag("AdaptKeyHaptics") {
            "finalizeAndCommit: timing diacriticMs=$diacriticMs bestCorrectionMs=$bestCorrectionMs " +
                "splitMs=$splitMs rawCorrectedMs=$rawCorrectedMs $wordIpcTally bgBestCorrectionMs=$bgBestCorrectionMs plan=${taken.status}"
        }
        // D-140: when the D-39 raw-coordinate fallback (not an ordinary dictionary/diacritic correction)
        // produced this correction, capture the single tap it actually changed - before clearComposing()
        // below wipes composingTaps - so a rejected correction can precisely un-train just that one
        // touch-model sample later (see performAutocorrectUndo). An ordinary autocorrect is never a
        // touch-resolution error, so it never gets a raw-correction undo at all.
        val rawCorrectionUndo = if (rawCorrected != null) rawCorrectionUndoFor(typed, rawCorrected) else null
        // The plan's capitalisation inputs hold for its expected word only (not a raw-coordinate one).
        val planForCorrected = plan?.takeIf { it.expectedCorrected == corrected }
        // D-403/D-359-followup: a confirmed revert-retry (revertConfirmed) already forces corrected == typed
        // (every substitution mechanism above is gated on suppressAutocorrect/revertConfirmed) - but
        // capitalisation.capitalise() itself was never part of that protection, and §6 rules 3/4 (pure/proper
        // noun) fire completely unconditionally, regardless of suppressAutocorrect. Root-caused from a real
        // device log: typing "abt", auto-capitalised to "Abt" (a real NOUN,PROPER_NOUN dictionary entry, per
        // §6 rule 3), reverted via A-07 - the very next retry of "abt" was silently re-capitalised to "Abt"
        // again, every single time, defeating the revert entirely even though the dictionary-correction side
        // was correctly bypassed throughout. The spec's own promise ("every correction mechanism is bypassed"
        // for this one retry) must cover §6 capitalisation too, not just dictionary/diacritic/split/merge/
        // fusion - explicit user confirmation: this must be treated exactly like an autocorrect. Commits
        // typed verbatim, mirroring how a case-locked word already bypasses "autocorrect, capitalisation
        // (§6) and single-word correction entirely" (G-05) for the identical "the user has hand-finished
        // this" reason.
        // D-500: the ordinary commit is the ONE capitalise() call that carries the C-28 switch - the
        // linguistic force-capitalisation rules (noun-only, LLM lift, D-457 acronym restore) are skipped
        // when it is off, so what the user typed is what commits. Every chip/preview/split/merge call
        // keeps the default (they reproduce what the user explicitly tapped or what their own setting
        // allows), and the editor mandates (rule 2) stay honoured either way.
        val finalWord = if (revertConfirmed) {
            typed
        } else {
            // D-558: the §6 rule-3 gate's competing lowercase reading, resolved from the same provider
            // the correction chain above used. Computed only when rule 3 could fire at all (C-28 on) and
            // never for a revert-confirmed retry (that path bypasses capitalisation entirely, D-359 -
            // and this branch is not even reached there). The provider itself pre-checks the token's own
            // part-of-speech tags, so every non-noun-only commit exits after one indexed lookup; for a
            // noun-only token the memoised gate scan answers (see
            // DictionarySuggestionProvider.competingLowercaseWord's own cost note).
            capitalisation.capitalise(
                corrected,
                contextFor(typed),
                autoCapsEnabled = settings.autoCapitalisation,
                lowercaseCompetitor = when {
                    !settings.autoCapitalisation -> null
                    planForCorrected != null && planForCorrected.competitorComputed -> planForCorrected.competitorForExpected
                    else -> provider.competingLowercaseWord(corrected)
                }
            )
        }
        // D-139 (temporary diagnostic): the actual permanent write to the field - typed vs. what got
        // committed, so a scramble that only shows up in the final text (not just while composing) is
        // still caught here.
        diag("AdaptKeyJitter") { "finalizeAndCommit: typed=\"$typed\" -> finalWord=\"$finalWord\" delimiter=\"$delimiter\"" }
        
        val recased = if (finalWord == typed) recasedLastWord(ic, typed) else null
        val spelling = when {
            recased != null -> SpellingEvidence.DECIDED
            finalWord == typed -> typedSpelling(typed)
            else -> SpellingEvidence.NONE
        }
        val commitAnchor = composingAnchor
        val commitFollowerKnown = tokenEndFollowerKnown
        ic.setComposingText(finalWord, 1)
        ic.finishComposingText()
        clearComposing()
        ic.commitText(delimiter, 1)
        if (commitAnchor >= 0) {
            // The commit's own caret; a reclaim there is a no-op when the committed text ends in a
            // non-word character and the token's follower (never a word character) is known.
            val committedLength = finalWord.length + delimiter.length
            val lastCommitted = if (delimiter.isNotEmpty()) delimiter.last() else finalWord.lastOrNull()
            val reclaimNoOp = commitFollowerKnown && lastCommitted != null && !WordExtent.isWordChar(lastCommitted)
            caretLedger.record(commitAnchor + committedLength, SystemClock.uptimeMillis(), editorIpc.mutations, reclaimNoOp)
        }
        if (recased != null) {
            previousWord = recased.previous
            previousPreviousWord = recased.beforePrevious
        }
        val learnRecord = learnWord(finalWord, spelling)
        recased?.previous?.let { decideSpelling(finalWord, it) }
        
        if (finalWord != typed) {
            undoTyped = typed
            undoCommitted = finalWord
            undoDelimiter = delimiter
            undoWasSplit = false
            undoWasCompound = false
            undoWasFusion = false
            undoLearnRecords = listOf(learnRecord)
            undoRawCorrection = rawCorrectionUndo
            // D-88: the word actually changed - this is an accepted correction, not a plain commit.
            notifySuggestionAccepted(finalWord)
        } else {
            clearUndo()
        }
        // B-03/D-289: the compound chain update runs regardless of whether this word's own correction/undo
        // just got armed above - a hyphen chain's own promotion is a fully independent event from any
        // single word's own A-07 window.
        val compoundRecord = updateHyphenChain(finalWord, delimiter)
        // D-43: predict the next word instead of leaving the bar blank. D-247: a genuinely fresh promotion
        // this commit takes priority over the ordinary predictions (shown pinned ahead of them, not instead).
        // B-03/D-289: a fresh compound promotion takes priority over the ordinary word's own, mirroring how
        // A-05's split already prioritises its own right half - both promoting in the same commit is a rare
        // enough edge case not to need its own UI.
        val justPromoted = compoundRecord?.word?.takeIf { compoundRecord.outcome == LearnOutcome.PROMOTED }
            ?: learnRecord.word.takeIf { learnRecord.outcome == LearnOutcome.PROMOTED }
        // D-559: this commit silently replaced the typed word - arm the autocorrect tip (exactly the
        // correction chain here; §6 capitalisation alone never triggers, a different feature with its
        // own future tip and one that fires at nearly every sentence start). The commit's budget tick
        // already ran inside learnWord()/noteWordCommitted, and arming only happens after it - so the
        // triggering commit itself can never count toward the fresh tip's budget (D-563's no-skip-flag
        // reasoning). The chip shows the real pair, what landed (finalWord) over what was typed.
        if (corrected != typed) {
            maybeArmAutocorrectTip(typed, finalWord)
        }
        showNextWordPredictions(justPromoted)
        armShiftForNextWordUnlessOpener(ic, delimiter)
        trackSustainedLanguageUsage(ic, dictChoice.language)
        return finalWord.length + delimiter.length
    }
    
    /**
     * D-130: promotes A-03's per-token routing to some language other than [activeLanguage] to a real
     * active-language switch after [AdaptSettings.sustainedLanguageSwitchThreshold] consecutive commits
     * routed to that SAME other language - the existing per-token routing, and D-106 stage 2's cross-language
     * autocorrect protection, already work well for a single embedded loanword/sibling-language word; a
     * sustained run of them is a different, stronger signal that the user has genuinely switched languages,
     * not just borrowed one word. D-398: a stored threshold of 0 disables this promotion entirely - only the
     * manual G-01 swipe still changes the active language.
     * 
     * D-450-followup: generalised from `trackSustainedEnglishUsage` (English was the only possible
     * [tokenLanguage] `resolveDict()` could ever route to while some other Latin language stayed active,
     * so the old field only needed a plain counter) once `resolveDict()` gained a second routing target -
     * a Cyrillic sibling, which is not always the SAME sibling from one call to the next the way the target
     * was always English before. [consecutiveForeignLanguage] tracks which language is currently
     * accumulating so a run of Russian-routed commits does not silently count towards an unrelated prior
     * Ukrainian run (or vice versa); resets to [tokenLanguage] whenever it changes rather than continuing an
     * unrelated tally. Behaviour for the pre-existing English case is unchanged: [tokenLanguage] there is
     * always either [activeLanguage] itself (resets the counter, exactly as `!= Language.ENGLISH` used to)
     * or [Language.ENGLISH] (accumulates, exactly as before) - it is never a third value, so this
     * generalisation is a strict superset of the old logic, not a behaviour change for it.
     * 
     * D-400: [applyActiveLanguageToView] IS now called here (the old English-only version deliberately did
     * NOT, since "this promotion can only ever fire between already-Latin-typeable languages... the layout
     * ... is already correct and simply stays exactly as it was" - true for English, since it needs no
     * layout of its own, but NOT true for a Cyrillic-sibling promotion: Russian and Ukrainian are both
     * [LayoutRegistry.Script.CYRILLIC] but genuinely different [de.froehlichmedia.adaptkey.keyboard.LayoutKind]s
     * (`JcukenLayout`'s own `ukrainian` flag), so the physical keys really must change too. Calling it
     * unconditionally is still safe for the English case - [LayoutRegistry.kindFor] pins the layout to the
     * system language regardless of [activeLanguage] whenever [activeLanguage] itself is not
     * [LayoutRegistry.NON_LATIN_LANGUAGES], so re-deriving it for an English promotion yields the identical
     * result the old code left untouched, just computed instead of assumed.
     * 
     * @param ic the current input connection
     * @param tokenLanguage the language [finalizeAndCommit] actually routed the just-committed token to
     */
    private fun trackSustainedLanguageUsage(ic: InputConnection, tokenLanguage: Language) {
        val threshold = settings.sustainedLanguageSwitchThreshold
        if (threshold <= 0 || tokenLanguage == activeLanguage) {
            consecutiveForeignWords = 0
            consecutiveForeignLanguage = null
            return
        }
        if (tokenLanguage != consecutiveForeignLanguage) {
            consecutiveForeignLanguage = tokenLanguage
            consecutiveForeignWords = 0
        }
        consecutiveForeignWords++
        if (consecutiveForeignWords < threshold) {
            return
        }
        consecutiveForeignWords = 0
        consecutiveForeignLanguage = null
        // D-130: acknowledge the switch on the space bar, the same way the manual G-01 swipe now does.
        keyboardView?.beginLanguageChangeFade()
        activeLanguage = tokenLanguage
        // D-615: this promotion is AUTOMATIC - the active language changes, but the layout must keep the
        // D-400 pin to the system language (typing five English words must never rearrange the keys),
        // in-memory and persisted alike so a restart reproduces the same pinned layout. The one automatic
        // layout change that still happens is the non-Latin override inside [LayoutRegistry.kindFor]:
        // a Cyrillic-sibling promotion (Russian typed while Ukrainian is active, say) genuinely needs its
        // own layout to stay typeable at all - physical necessity, not the preference this bit gates.
        activeLanguageExplicit = false
        ActiveLanguageStore.save(this, activeLanguage, explicit = false)
        applyActiveLanguageToView()
        updateSpaceLabel()
        clearSuggestions()
        Toast.makeText(this, languageLabel(activeLanguage), Toast.LENGTH_SHORT).show()
        // D-622: beside the toast, not instead of it (Nutzer-Call §4 call 3 of plan
        // `feature-tips-rollout.md`) - the toast is the immediate feedback, the tip is the
        // explanation, and its text teaches the G-01 space swipe. No commit runs in this function,
        // so there is no tick interplay at all.
        maybeArmLanguagePromotionTip()
        armShiftForNextWord(ic)
    }
    
    /**
     * D-39: raw-coordinate fallback correction, tried only once the ordinary edit-distance autocorrect has
     * found nothing. Generates respellings of [typed] from where its composing taps actually landed (T-02),
     * scored against the personal offset model (T-03), and returns the first one that is a known,
     * non-blacklisted word - or null when none qualifies.
     * 
     * D-473: previously applied that first respelling unconditionally whenever [typed] was itself not a
     * known word - bypassing [CorrectionConfidence.prefixShiftsAway]'s protection entirely, unlike the
     * ordinary edit-distance search right above it. Confirmed root cause of a real report: `"anspringen"`
     * (absent from the dictionary) silently corrected to `"abspringen"` - a genuine prefix-changing
     * substitution ([provider.bestCorrectionFor] already declines this exact pair for that reason, at
     * confidence 0.55). Two tiers now, both keyed off [RawCoordinateCorrection.Respelling.gap]:
     * - **Strong touch evidence** (`gap >= 0` - the touch model's own top pick for that exact tap already
     *   disagreed with what was resolved): trusted past the prefix caution below - this is direct evidence
     *   about which key was actually pressed, not a guess from spelling closeness, and this app's own
     *   founding signal (T-01/T-02/T-03) earns real weight for it. D-039-followup: no longer past A-01 - a
     *   real word stays protected in both tiers ("ich" was replaced by "och").
     * - **Ordinary evidence** (`gap < 0`, ambiguous but not overturning): unchanged behaviour otherwise -
     *   [CorrectionConfidence.forRawCoordinateCorrection]'s own prefix cap for an unknown [typed], the
     *   existing [provider.shouldOverrideKnownWord] ratio check for a known one.
     * 
     * @param typed the composing token as typed
     * @return a raw-coordinate-derived correction, or null when there is none
     */
    private fun rawCoordinateCorrection(typed: String): String? {
        val model = offsetModel ?: return null
        val geometry = keyboardView?.charResolveCandidates() ?: return null
        val match = RawCoordinateCorrection.respellings(typed, composingTaps, geometry, model)
            .firstOrNull { provider.isKnownWord(it.word) } ?: return null
        val typedIsProtected = RawCoordinateCorrection.isProtected(typed, match.word, provider)
        val prefixShiftsAway = CorrectionConfidence.prefixShiftsAway(typed.lowercase(), match.word.lowercase())
        // D-722: an acronym is no better guess than the unknown word itself ("fsa" -> "GSA"), unless the tap speaks for it.
        val isAcronym = dictionaryStore.entryOf(match.word)?.let { Acronym.isAcronym(it.word) } == true
        val applies = RawCoordinateCorrection.mayApply(match, typedIsProtected, prefixShiftsAway || isAcronym, settings.autocorrectAggressiveness.autoApplyThreshold)
        diag("AdaptKeyJitter") {
            "rawCoordinateCorrection: typed=\"$typed\" candidate=\"${match.word}\" gap=${match.gap} " +
                "typedIsProtected=$typedIsProtected prefixShiftsAway=$prefixShiftsAway isAcronym=$isAcronym applies=$applies"
        }
        return if (applies) match.word else null
    }
    
    /**
     * D-377: [rawCoordinateCorrection]'s own sibling for a badly garbled token where a Backspace was missed
     * and a neighbouring key was hit instead (e.g. `"welxmche"` for `"welche"`) - tried only once the caller
     * has already confirmed the ordinary/fuzzy search found nothing at all (same gate as
     * [rawCoordinateCorrection]'s own call site). Evidence-gated at the input level exactly like
     * [rawCoordinateCorrection] - see [MissedBackspaceRecovery]'s own KDoc for why this is not a generic
     * fuzzy-dictionary widen.
     * 
     * @param typed the composing token as typed
     * @return a missed-Backspace-derived correction, or null when there is none
     */
    private fun missedBackspaceCorrection(typed: String): String? {
        val backspace = keyboardView?.deleteKeyGeometry() ?: return null
        return MissedBackspaceRecovery.recover(typed, composingTaps, backspace)
            .firstOrNull { provider.isKnownWord(it) }
    }
    
    /**
     * D-140: finds the single character position where [rawCorrected] (a D-39 [rawCoordinateCorrection]
     * result) actually differs from [typed], and looks up the raw tap and key geometry recorded for it -
     * so a later rejected-correction undo can reverse exactly that one touch-model sample, not the whole
     * token. Must be called before [clearComposing] runs (it reads [composingTaps], which that clears).
     * Returns null when no single differing position can be identified (defensive; [rawCoordinateCorrection]
     * only ever produces a single-position substitution, so this should always succeed when it fires).
     * 
     * @param typed the token as typed, before the raw-coordinate correction
     * @param rawCorrected the raw-coordinate-corrected word
     * @return the learned tap to take back on undo, or null when there is none, e.g. because it was not learned
     */
    private fun rawCorrectionUndoFor(typed: String, rawCorrected: String): OffsetModel.LearnedTap? {
        if (typed.length != rawCorrected.length) {
            return null
        }
        val index = typed.indices.firstOrNull { typed[it] != rawCorrected[it] } ?: return null
        // Reclaimed characters carry the tap of the character typed next to them, hence the check of the id.
        return composingTaps.getOrNull(index)?.learned?.takeIf { it.id == "c:${typed[index].lowercaseChar()}" }
    }
    
    /**
     * Commits the composing token exactly as composed, followed by [delimiter] (G-05): no autocorrect,
     * no §6 capitalisation and no token repair. Used when the user fixed the token's casing explicitly
     * via a word-end Shift, which ranks as explicit input and must be preserved in both directions.
     * 
     * @param learn D-225: false for a technical token containing `_` - such a token must never be learned
     *        into the personal dictionary either, unlike an ordinary hand-finished (G-05) word, which still
     *        is. Defaults to true so every pre-existing call site is unaffected.
     * @return D-122: the number of characters committed (`word.length + delimiter.length`) - see
     *         [finalizeAndCommit]'s own return contract
     */
    private fun commitVerbatim(ic: InputConnection, delimiter: String, learn: Boolean = true): Int {
        val word = composing.toString()
        ic.setComposingText(word, 1)
        ic.finishComposingText()
        clearComposing()
        resetWordEndShift()
        ic.commitText(delimiter, 1)
        if (learn) {
            learnWord(word, SpellingEvidence.DECIDED)
        }
        clearUndo()
        // D-43: predict the next word instead of leaving the bar blank.
        showNextWordPredictions()
        armShiftForNextWordUnlessOpener(ic, delimiter)
        return word.length + delimiter.length
    }
    
    /**
     * D-142 / D-143: commits the composing fragment exactly as typed, followed by [delimiter], with no
     * autocorrect, §6 capitalisation, token-repair or dictionary learning at all - the [finalizeAndCommit]
     * short-circuit for every login-relevant field (username/email/password) and, since D-143, every
     * URL-mode field too. Neither a login field's value nor a URL is prose: both must never be silently
     * "corrected", and since the ordinary composing-token model treats every `.`/`@`/`-`/`_`/`/` as its own
     * delimiter, letting the normal pipeline touch even one fragment would risk corrupting the value across
     * several separately-finalised pieces. A login field's whole value is learned once, separately, from
     * the field's own committed text (see [captureCredentialIfLoginField]) - never per-fragment here, and
     * never into the ordinary dictionary; a URL is simply never learned into the dictionary at all.
     * 
     * @return D-122: the number of characters committed (`word.length + delimiter.length`) - matches
     *         [finalizeAndCommit]'s own return contract
     */
    private fun commitVerbatimFieldFragment(ic: InputConnection, delimiter: String): Int {
        // D-170: finalizeAndCommit()'s login/urlMode branch returns before its own D-119/D-120 mid-word
        // split check ever runs, so this path never respected composingCursor at all - a delimiter typed
        // while the caret sits mid-fragment (e.g. repositioned via a tap to insert "@" between an
        // already-typed "foo" and "bar") always committed after the *whole* fragment instead of exactly
        // where the caret was. Mirrors splitComposingAtCaretAndCommit's own before/after split and
        // arithmetic anchor, without the recursive finalizeAndCommit()/autocorrect step this verbatim path
        // never uses anyway - a login/email/URL fragment is never autocorrected or capitalised.
        val splitAt = composingCursor
        val beforeAnchor = composingAnchor
        val beforeText = composing.substring(0, splitAt)
        val afterText = composing.substring(splitAt)
        val afterFlags = ArrayList(composingFlags.subList(splitAt, composingFlags.size))
        val afterTaps = if (splitAt < composingTaps.size) {
            ArrayList(composingTaps.subList(splitAt, composingTaps.size))
        } else {
            ArrayList()
        }
        ic.beginBatchEdit()
        try {
            // D-492 (2026-10-28): at the fragment's end (the common case - the in-flight login fragment
            // fully composing, caret at its end) this path must NOT rewrite the model's text.
            // setComposingText() only ever replaces a LIVE editor-side span; once an external write (the
            // system credential manager's autofill fill above all) has killed the span, it INSERTS at the
            // caret instead - re-materialising the model's stale token at the end of the freshly filled
            // value, i.e. the reported doubled password. finishComposingText() commits the live span in
            // place and is a harmless no-op once the span is dead, and the document already holds exactly
            // [beforeText] in both cases - the delimiter is the only thing this path ever needs to add.
            // The genuine mid-fragment split (afterText non-empty) keeps the shrink-write below, since the
            // real span must actually be cut down to the before-half for the split to be visible at all.
            if (afterText.isEmpty()) {
                ic.finishComposingText()
            } else {
                ic.setComposingText(beforeText, 1)
                ic.finishComposingText()
            }
        clearComposing()
        // D-488: a field change resolves a pending blacklist confirmation as an ignore - never writes,
        // clears the escalation's pending mark, and must never carry the chip over into the next field
        // (the same defensive field-exit rule emoji-search capture mode follows). No bar refresh here:
        // this field's own clearSuggestions() below rebuilds it anyway.
        // D-606: the "Groß gelernt: X" chip exits the same way - but as a DISMISS, not a reject: a
        // learning that already happened is not retracted by leaving a field (the machine's
        // opposite-polarity counterpart of this exact rule).
        settleBlacklistConfirmation(blacklistConfirmation.reject(), refreshBar = false)
        blacklistConfirmArmedDuringCommit = false
        settleCapsLearnConfirmation(capsLearnConfirmation.dismiss(), refreshBar = false)
        capsConfirmArmedDuringCommit = false
        resetWordEndShift()
            ic.commitText(delimiter, 1)
            // D-174 / D-190: mirror what just landed in the real document into the in-memory fallback
            // snapshot - see captureCredentialIfLoginField's own KDoc. Only login-relevant fields ever get
            // read back out of it, so a pure urlMode fragment is skipped to avoid pointlessly accumulating
            // it; likewise skipped outright when the user has disabled credential recording entirely - it
            // would never be read, only held in memory for nothing.
            if (loginFieldKind != LoginFieldKind.NONE && settings.saveCredentials) {
                credentialSnapshot.append(beforeText).append(delimiter)
            }
            if (afterText.isNotEmpty()) {
                captureTokenContext(ic)
                composing.append(afterText)
                composingFlags.addAll(afterFlags)
                composingTaps.addAll(afterTaps)
                composingCursor = 0
                composingAnchor = if (beforeAnchor >= 0) beforeAnchor + beforeText.length + delimiter.length else -1
                updateComposing(ic)
            }
        } finally {
            ic.endBatchEdit()
        }
        clearUndo()
        if (isCodeMode) {
            // Here the tip's two words are counted, as the ordinary commit is never reached.
            featureTips.onWordCommitted()
        }
        return beforeText.length + delimiter.length
    }
    
    /**
     * Applies an A-06 merge: drops the composing token, removes the spurious preceding space and
     * commits the reconstructed word (cased per §6) followed by [delimiter].
     * 
     * @return D-122: the net number of characters committed, accounting for the deleted preceding space
     *         (`cased.length + delimiter.length - 1`) - see [finalizeAndCommit]'s own return contract
     */
    private fun applyMerge(ic: InputConnection, merged: String, delimiter: String): Int {
        ic.setComposingText("", 1)
        ic.finishComposingText()
        clearComposing()
        ic.deleteSurroundingText(1, 0)
        val cased = capitalisation.capitalise(merged, contextFor(merged))
        ic.commitText(cased + delimiter, 1)
        val learnRecord = learnWord(cased)
        clearUndo()
        // D-43: predict the next word instead of leaving the bar blank. D-247: pin the "Gelernt: X"
        // confirmation ahead of it when this merge is what just crossed the promotion threshold.
        showNextWordPredictions(learnRecord.word.takeIf { learnRecord.outcome == LearnOutcome.PROMOTED })
        return cased.length + delimiter.length - 1
    }
    
    /**
     * D-391: capitalisation context for a fusion's own committed word - deliberately its own function, not
     * [contextFor], since that one reads *this token's own* live context fields ([tokenSentenceStart] etc.),
     * which describe the position where [typed] (the just-committed right-hand word) started, not where
     * [previousWordText] (already committed, potentially several actions ago) started. That earlier
     * position's own real context (was it a genuine sentence start?) is not retained anywhere - the
     * pragmatic, honestly-approximate choice here is Rule 1 (explicit input always wins, read from
     * [previousWordText]'s own already-typed first character) plus the ordinary linguistic rules (a pure
     * noun still capitalises, an editor's field mandate still applies); [sentenceStart] is conservatively
     * assumed false, since a genuine sentence start immediately followed by another already-committed word
     * that then gets fused is a rare edge case, and the fallback (no forced capital) is the safe direction.
     * 
     * @param previousWordText the already-committed word whose own first character now leads the fused word
     * @return the context [capitalisation.capitalise] should use for the fused word
     */
    private fun fusionContext(previousWordText: String): CapitalisationContext {
        val effectiveCaps = if (fieldMandateOverridden) CapsMode.NONE else capsMode
        return CapitalisationContext(
            explicitFirstUpper = previousWordText.firstOrNull()?.isUpperCase() == true,
            sentenceStart = false,
            capsMode = effectiveCaps,
            afterHyphen = false
        )
    }
    
    /**
     * D-391: applies a cross-word fusion - [previousWordText] (already committed) and [typed] (the current
     * token, still composing) are replaced together by [fused], the reverse of [applySplit]. Unlike every
     * other `apply*` function in this class, this one reaches *backward* past the composing token's own
     * anchor into already-committed text, so the expected span is verified against the real document first
     * (mirrors [performAutocorrectUndo]'s own "verify against ground truth before touching anything"
     * discipline) - [previousWord] is instance-tracked state, never re-read from the document at the moment
     * it was set, so it must not be trusted blindly for a deletion reaching this far back.
     * 
     * @param previousWordText the word committed immediately before [typed] (any case, as it actually reads
     *        in the document)
     * @param typed the just-composed current token, exactly as typed (restored on undo)
     * @param fused [TokenRepair.FusionCandidate.fused] - the reconstructed word, lower-case
     * @param delimiter the delimiter [typed] is committing with
     * @return the net number of characters committed, accounting for the deleted previous word and space
     *         (mirrors [applyMerge]'s own "accounting for what was deleted" contract), or null when the real
     *         document text right before the caret does not actually match `"$previousWordText "` - the
     *         fusion is silently abandoned rather than risking corrupting unrelated text
     */
    private fun applyFusion(ic: InputConnection, previousWordText: String, typed: String, fused: String, delimiter: String): Int? {
        val deleteLen = previousWordText.length + 1
        // D-477: the composing token is still part of the document at this point, so the text right before
        // the caret ends with [typed], not with "$previousWordText " - the original check compared only the
        // last previousWordText.length + 1 characters (the tail of typed) against that, which can never
        // match, so every fusion was silently abandoned. Verify the whole span, composing token included.
        val expectedSpan = TokenRepair.fusionSpan(previousWordText, typed)
        val actualSpan = ic.getTextBeforeCursor(expectedSpan.length, 0)?.toString()
        if (actualSpan != expectedSpan) {
            diag("AdaptKeyJitter", "applyFusion: abandoned - document before caret is \"$actualSpan\", expected \"$expectedSpan\"")
            return null
        }
        val cased = capitalisation.capitalise(fused, fusionContext(previousWordText))
        resetWordEndShift()
        ic.beginBatchEdit()
        try {
            ic.setComposingText("", 1)
            ic.finishComposingText()
            clearComposing()
            ic.deleteSurroundingText(deleteLen, 0)
            ic.commitText(cased + delimiter, 1)
        } finally {
            ic.endBatchEdit()
        }
        // D-391: previousWordText's own already-applied learning (from its own, separate, earlier commit) is
        // reversed here whenever it does not independently resolve as a real word - "Ar" (a genuine word)
        // stays untouched even though it is consumed by the fusion; a nonsense fragment that had
        // nonetheless accumulated pending/learned progress (e.g. through a habitual, identically-repeated
        // typo) has that progress un-learned, exactly like A-11's own reach-back mechanism.
        val previousRecord = recentLearnRecords.lastOrNull { it.word == previousWordText }
        dictionaryWriter.awaitWritesTouching(previousWordText)
        val unlearntWord = if (previousRecord != null && !dictionaryStore.isKnownWord(previousWordText.lowercase())) {
            unlearnWord(previousRecord)
            recentLearnRecords.remove(previousRecord)
            previousWordText
        } else {
            null
        }
        val fusedRecord = learnWord(cased)
        undoTyped = "$previousWordText $typed"
        undoCommitted = cased
        undoDelimiter = delimiter
        undoWasSplit = false
        undoWasCompound = false
        undoWasFusion = true
        undoFusionUnlearntWord = unlearntWord
        undoLearnRecords = listOf(fusedRecord)
        undoRawCorrection = null
        showNextWordPredictions(fusedRecord.word.takeIf { fusedRecord.outcome == LearnOutcome.PROMOTED })
        return cased.length + delimiter.length - deleteLen
    }
    
    /**
     * Applies an A-05 split: drops the composing token and commits the two words (each cased per §6)
     * separated by a space, followed by [delimiter]. A-07: the split is armed for undo, so a single
     * backspace immediately after rejoins the two words back into the originally typed token.
     * 
     * @param typed the original token as typed, restored if the following key is a backspace undo
     * @return D-122: the number of characters committed (`committed.length + delimiter.length`) - see
     *         [finalizeAndCommit]'s own return contract
     */
    private fun applySplit(ic: InputConnection, split: SplitResult, delimiter: String, typed: String): Int {
        // D-268: resolvedLeft/resolvedRight (not left/right) carry the umlaut/ß-restored spelling when
        // that is what actually made the half resolve to a real word (e.g. "gehort" -> "gehört") - left/
        // right themselves stay the literal typed substrings, needed only for spanRanges()' live-preview
        // colouring over the still-composing text, not for what is actually committed here.
        // D-420: contextFor(typed), not contextFor(split.resolvedLeft) - SplitResult's own halves are
        // always lower-case by contract (see its own KDoc), so probing resolvedLeft's first character can
        // never see an explicit capital the user actually typed there (e.g. a sentence-start "Komischer-
        // weise" split into "komischer weise" instead of "Komischer Weise"). typed is the original token,
        // whose first character is exactly the split's own left-half first character (the split only ever
        // cuts somewhere after it), so this is Rule 1 ("explicit user input always wins") reaching the
        // left half correctly - the right half is never a sentence start, so followingPartContext() below
        // is correctly untouched by this.
        val left = capitalisation.capitalise(split.resolvedLeft, contextFor(typed))
        val right = capitalisation.capitalise(split.resolvedRight, followingPartContext())
        val committed = left + " " + right
        // D-263: a split always resolves any pending/locked G-05 word-end-Shift state - the token just
        // turned out to be two words, not one, so a case lock scoped to a single word's first character no
        // longer applies to either half. Mirrors commitVerbatim()'s own reset; needed here now that this
        // function can be reached directly from a case-locked commit (see finalizeAndCommit).
        resetWordEndShift()
        // D-245: setComposingText("")/finishComposingText() and commitText() batched into one editor
        // update - unbatched (as before), some editors report the intermediate "composing just wiped"
        // state as its own onUpdateSelection callback, arriving before the real, final commit's own
        // callback. reclaimWordAtCaret() runs on *both*, but the D-123 suppressNextReclaimSpaceReset guard
        // is single-shot - the first (spurious, intermediate) callback consumed it, leaving the second
        // (real) callback to hit the unguarded else branch and silently clear pendingSuggestionSpace before
        // the next keystroke (e.g. a period right after the D-122 split chip) ever saw it armed. Mirrors the
        // D-87 batching precedent (spec §1) - the app coalesces every batched edit into one reported update.
        ic.beginBatchEdit()
        try {
            ic.setComposingText("", 1)
            ic.finishComposingText()
            clearComposing()
            ic.commitText(committed + delimiter, 1)
        } finally {
            ic.endBatchEdit()
        }
        val leftRecord = learnWord(left)
        val rightRecord = learnWord(right)
        // A-07: arm the undo so the next backspace reverts the split (see performAutocorrectUndo).
        undoTyped = typed
        undoCommitted = committed
        undoDelimiter = delimiter
        // D-13: mark this as a split, so undoing it trains the rejoined word.
        undoWasSplit = true
        // D-391: explicitly cleared here (unlike undoWasCompound, a pre-existing gap this change does not
        // otherwise touch) since this flag is new - left stale, a prior fusion's armed undo could otherwise
        // wrongly survive into this split's own undo state once undoCommitted/undoDelimiter happen to still
        // pass performAutocorrectUndo's tailPresent check.
        undoWasFusion = false
        // D-140: precisely un-learn both halves on undo, see performAutocorrectUndo. A split never
        // involves the D-39 raw-coordinate path, so there is no touch-model sample to un-train here.
        undoLearnRecords = listOf(leftRecord, rightRecord)
        undoRawCorrection = null
        // D-43: predict the next word (following the right-hand split part) instead of a blank bar. D-247:
        // pin the "Gelernt: X" confirmation ahead of it when either half just crossed the promotion
        // threshold - the right half takes priority (it is the word actually adjacent to what comes next);
        // both promoting in the very same commit is a rare enough edge case not to need its own UI.
        val justPromoted = rightRecord.word.takeIf { rightRecord.outcome == LearnOutcome.PROMOTED }
            ?: leftRecord.word.takeIf { leftRecord.outcome == LearnOutcome.PROMOTED }
        showNextWordPredictions(justPromoted)
        return committed.length + delimiter.length
    }
    
    /**
     * D-122: commits a tapped mid-word connector-split suggestion (a [SuggestionController.Kind.NORMAL]
     * bar word containing a space - see [midWordConnectorSplitSuggestion], the only source of such a word)
     * via the same [applySplit] the automatic A-05 commit-time path uses, so per-half capitalisation, the
     * A-07 undo arming and D-13 learning all match exactly. [word] is already display-capitalised
     * (`"$left $right"`); [applySplit] recomputes the same capitalisation itself from the lower-cased
     * [SplitResult] it expects, which is deterministic against the still-current context and therefore
     * harmless, not merely redundant.
     * 
     * D-201: [delimiter] is the caller's own D-144/D-183 "don't double an already-present space" result -
     * this path used to hardcode a trailing space unconditionally, exactly the class of gap §117/D-183 had
     * already flagged as present but unreproduced here ("applyMidWordSplitSuggestion()/applySplit() ... have
     * the same class of gap but were not touched"). Applying `"der Kinderarzt"` mid-word into
     * `"dervKinderarzt "` (a real space already follows) was silently doubling it.
     * 
     * @param ic the current input connection
     * @param word the pre-capitalised `"$left $right"` suggestion text
     * @param delimiter the delimiter to commit after [word]: `" "` normally, or `""` when the document
     *        already has whitespace right after the (possibly mid-word) composing token
     */
    private fun applyMidWordSplitSuggestion(ic: InputConnection, word: String, delimiter: String) {
        val (left, right) = word.split(' ', limit = 2)
        applySplit(ic, SplitResult(left.lowercase(), right.lowercase()), delimiter = delimiter, typed = composing.toString())
        // D-88: tapping a bar suggestion is always an accepted suggestion, regardless of whether it happens
        // to match what was typed.
        notifySuggestionAccepted(word)
        // D-29 / D-201: arm the trailing space applySplit's own delimiter added, so immediate punctuation
        // removes it - only when a space was actually added; a pre-existing one mid-text is real document
        // content, not ours to eat (mirrors the ordinary NORMAL branch's identical guard).
        pendingSuggestionSpace = delimiter.isNotEmpty()
        // D-123: guard applySplit's own commitText() echo against clearing the flag just armed (mirrors the
        // matching guard in the ordinary NORMAL branch).
        suppressNextReclaimSpaceReset = true
        armShiftForNextWord(ic)
    }
    
    private fun spaceAmbiguousIndices(): Set<Int> {
        val indices = HashSet<Int>()
        composingFlags.forEachIndexed { index, flag ->
            if (flag == TapAmbiguity.SPACE_AMBIGUOUS) {
                indices.add(index)
            }
        }
        return indices
    }
    
    /**
     * D-276: [handleKey]'s own A-07 gate only ever calls this once every whitespace character typed/inserted
     * while the undo window stayed open has *already* been removed ordinarily (see that gate's own comment) -
     * so the caret is always, by construction, exactly adjacent to [undoCommitted]/[undoDelimiter] here,
     * regardless of how many Enters/Spaces piled up and were then backspaced away again in between. No
     * separate accounting of that trailing whitespace is needed any more (dropped the old undoTrailingChars
     * counter entirely) - deleting exactly [undoCommitted]'s and [undoDelimiter]'s own combined length is
     * always correct, *provided* the text actually there still matches what was armed.
     * 
     * D-286: that "already removed ordinarily" precondition itself was wrong whenever [undoDelimiter] is
     * itself whitespace (an ordinary " " word delimiter, or a split's own - the overwhelmingly common case,
     * not the exception) - the caller's own single-character check could not tell undoDelimiter's own
     * whitespace apart from genuinely *extra* whitespace typed beyond it, so it pre-consumed undoDelimiter
     * itself on the very first Backspace, after which the check below could never match again (it still
     * expects that now-deleted character). Fixed at the call site, not here - see [handleKey]'s own D-286
     * comment; this function's own contract (verify, then delete exactly [undoCommitted]/[undoDelimiter]'s
     * combined length) did not need to change, only the caller's guarantee that the precondition actually
     * holds before ever calling this.
     * 
     * D-277: that proviso is verified here directly against the real document, synchronously, rather than
     * trusted blindly - a first attempt instead tried to detect "did the caret move away in the meantime" the
     * same way [onUpdateSelection]'s composing-*non*-empty branch does (a single-shot echo guard, consumed by
     * the next reactive callback) and broke A-07 outright: an ordinary commit routinely delivers *two*
     * `onUpdateSelection` callbacks for what is conceptually one edit (an echo, then the real position - the
     * same fact D-270's own KDoc already documents), not one, so the single-shot guard was consumed by the
     * first of them and left `undoTyped` armed but visibly "closed" by the second, which found the window
     * already unusable before the user ever pressed Backspace at all - confirmed by the user's own repro
     * ("Das ist ein Satzz." -> "Satz" corrected, auto-space added, Backspace removes only the space, a further
     * Backspace only ever deletes the period, never reverts). A position-tracking fix in that style would need
     * to survive an unknown, possibly-multiple number of callbacks per edit, which is exactly the class of bug
     * D-270 already had to fight once. Verifying against ground truth at the one moment it actually matters -
     * immediately before deleting anything - sidesteps that whole class of problem entirely: it does not
     * depend on how many callbacks fired, or when, only on what is actually in the document right now.
     * 
     * @return true if the revert was applied; false if the expected text was not found immediately before the
     *         caret (the window is discarded either way - a stale window is never left armed after a
     *         Backspace attempted to use it)
     */
    private fun performAutocorrectUndo(ic: InputConnection, allowConsumedDelimiter: Boolean = false): Boolean {
        val typed = undoTyped ?: return false
        val wasSplit = undoWasSplit
        val wasCompound = undoWasCompound
        val wasFusion = undoWasFusion
        val fusionUnlearntWord = undoFusionUnlearntWord
        val learnRecords = undoLearnRecords
        val rawCorrection = undoRawCorrection
        val expectedTail = undoCommitted + undoDelimiter
        val tailPresent = ic.getTextBeforeCursor(expectedTail.length, 0)?.toString() == expectedTail
        // D-348: in double-tap-backspace-undo mode, the first tap deleted the undoDelimiter (an ordinary
        // single-character delete of the whitespace delimiter), so the full armed tail is no longer
        // intact. When allowConsumedDelimiter is true, fall back to verifying just undoCommitted alone,
        // and delete/commit without the delimiter (it was already removed by the first tap — re-adding
        // it would contradict the user's deliberate single-Backspace deletion).
        // D-677: behind a text snippet there is no delimiter, so the first tap took the last character of the text itself.
        val remaining = if (undoDelimiter.isEmpty()) undoCommitted.dropLast(1) else undoCommitted
        val delimiterConsumed = allowConsumedDelimiter && !tailPresent &&
            remaining.isNotEmpty() &&
            ic.getTextBeforeCursor(remaining.length, 0)?.toString() == remaining
        if (!tailPresent && !delimiterConsumed) {
            // The caret is not actually where the window assumes - moved away since it was armed (a tap
            // elsewhere), or the document changed unexpectedly underneath it. Reverting blindly here would
            // corrupt whatever text genuinely precedes the caret now; discard the window instead.
            clearUndo()
            return false
        }
        val deleteLen = if (delimiterConsumed) remaining.length else undoCommitted.length + undoDelimiter.length
        val commitText = if (delimiterConsumed) typed else typed + undoDelimiter
        // D-289: captured before anything below ever touches previousWord/previousPreviousWord - a B-03
        // compound-chip acceptance never advanced either field in the first place (see
        // learnHyphenCompound's own KDoc), so undoing one must restore them exactly as they already were,
        // never whatever the ordinary/split path further below would otherwise compute for a real word.
        val previousWordBeforeUndo = previousWord
        val previousPreviousWordBeforeUndo = previousPreviousWord
        ic.deleteSurroundingText(deleteLen, 0)
        ic.commitText(commitText, 1)
        clearUndo()
        // D-331 (temporary diagnostic): log the revert so the user can confirm the fix on-device -
        // whether the undo actually fired, what was re-learned, and the pending count afterwards.
        diag("AdaptKeyJitter", "performAutocorrectUndo: typed=\"$typed\" committedWas=\"$undoCommitted\" wasSplit=$wasSplit wasCompound=$wasCompound wasFusion=$wasFusion")
        // D-140: un-learn exactly what the rejected commit persisted (whether it reinforced an
        // already-known word or newly promoted/counted an unknown one) before re-learning what the user
        // insisted on - otherwise a wrong correction/pairing keeps being reinforced every time it is
        // typed and rejected, even though the user never actually accepted it.
        learnRecords.forEach { unlearnWord(it) }
        // D-140: a rejected D-39 raw-coordinate correction means the touch model resolved this one tap to
        // the wrong key - reverse just that single sample. An ordinary dictionary/diacritic/split
        // correction never sets this (see rawCorrectionUndoFor's call site), so this only ever fires for
        // the raw-coordinate path, never for a purely linguistic correction the user happened to reject.
        if (rawCorrection != null) {
            offsetModel?.unrecord(rawCorrection)
        }
        if (wasFusion) {
            // D-391: typed here is "$previousWordText $currentToken" (the two original words, joined by the
            // real space applyFusion() verified before deleting it) - split back apart so previousWord/
            // previousPreviousWord are restored to genuine single-word values, not the whole two-word string
            // the generic (non-fusion) branches below would otherwise assign via `previousWord = typed`.
            val spaceIndex = typed.indexOf(' ')
            val left = if (spaceIndex >= 0) typed.substring(0, spaceIndex) else typed
            val right = if (spaceIndex >= 0) typed.substring(spaceIndex + 1) else ""
            // D-391: re-teaches the fragment applyFusion() had un-learned (if any), mirroring undoWasSplit's
            // own learnWordStrong(typed) precedent below - a deliberate user rejection of the fusion is
            // exactly the same kind of authoritative "the user just confirmed this is right" signal D-13
            // already treats a rejected split's rejoined word with.
            if (fusionUnlearntWord != null) {
                learnWordStrong(fusionUnlearntWord)
            }
            previousWord = right
            previousPreviousWord = left
            showNextWordPredictions()
            armShiftForNextWordUnlessOpener(ic, undoDelimiter)
            return true
        }
        if (wasCompound) {
            // D-289: unlike the ordinary/split cases below, `typed` here is only the partial prefix that
            // was composing at tap time (e.g. "Tro"), never a real, complete word - it must never be
            // re-learned as one, and the context restored above is left untouched rather than pointed at
            // it. The caret now sits right after that restored prefix; the existing D-62 reclaim-on-next-
            // keystroke mechanism picks it back up into composing the moment the user resumes typing,
            // exactly as it already does for any other plain text immediately before the caret.
            previousWord = previousWordBeforeUndo
            previousPreviousWord = previousPreviousWordBeforeUndo
            clearSuggestions()
            // D-657: a reverted time chip restored the bare digit run right before the caret - re-run
            // the trigger so the chips come back, exactly the state a fresh typing of the same run would
            // have (a no-op for a reverted hyphen compound: its restored prefix is never a digit run).
            currentInputConnection?.getTextBeforeCursor(TIME_LOOKBACK, 0)?.let {
                showTimeCompletionSuggestion(it)
            }
            return true
        }
        previousWord = typed
        if (wasSplit) {
            // D-13: undoing a wrong A-05 split trains the rejoined word at once, so it is never split again.
            // D-494 follow-up (review D-496, §515): the pop below assumes the record learnWordStrong just added
            // actually exists - condition it on the learn having happened. A gated bail-out (cross-language
            // shield, bundled casing, blacklisted word) adds no record, and popping anyway would delete an
            // unrelated older record and corrupt D-248's maybeUnlearnOnBackspaceReturn bookkeeping.
            if (learnWordStrong(typed)) {
                // D-331: the just-reverted word was explicitly chosen by the user over the autocorrection/split,
                // not merely committed and then accidentally backspaced into - remove the record
                // rememberForBackspaceUnlearn added inside learnWordStrong so a subsequent plain
                // backspace (the user getting back to the word) does not fire maybeUnlearnOnBackspaceReturn
                // (D-248) and immediately unlearn what the revert just learned. Without this, every revert's
                // pending count is zeroed on the very next backspace, so a cost-2 word like "GLM" (compound
                // threshold 4) never accumulates past 1 and is autocorrected to "vom" every single time.
                recentLearnRecords.removeLastOrNull()
            }
        } else {
            // D-403/D-359: the revert itself deliberately learns nothing at all any more - it previously
            // called learnWord(typed) here, which combined with the ordinary learnWord() call the very next
            // successful retry would also trigger to silently double-count, reaching the ordinary promotion
            // threshold by coincidence (exactly matching a 2-strike threshold, not by design - a 4-strike
            // compound-suspect word would not have been affected the same way). Arming
            // revertSuppressedWord instead defers the entire learning decision to that one ordinary retry
            // commit in finalizeAndCommit() - an ordinary +1 towards promotion, exactly like any other
            // first-time, never-corrected word, never a shortcut around the usual threshold.
            revertSuppressedWord = typed
        }
        previousWord = typed
        // D-246: learnWord()/learnWordStrong() above just shifted previousPreviousWord from the transient
        // (self-referential) state this function set just above, not the real word that preceded the
        // now-undone commit - restore it from the first LearnRecord's own previousWord, captured back when
        // the original (now-rejected) commit actually happened, before undo touched anything.
        previousPreviousWord = learnRecords.firstOrNull()?.previousWord
        // D-43: predict the next word (following the word the user insisted on) instead of a blank bar.
        showNextWordPredictions()
        armShiftForNextWordUnlessOpener(ic, undoDelimiter)
        return true
    }
    
    /**
     * @param duringRepeat D-153: true while called from an active [handleBackspaceRepeat] tick - skips the
     *        colour-preview rendering below entirely (never even reads [composingPreview]), since it is
     *        never actually read mid-repeat (the composing text is changing every 45-330ms, see
     *        [BackspaceRepeat]) - the same D-138 diagnosis (uncached per-keystroke dictionary lookups
     *        competing with the repeat's fastest tick interval), but for a call site D-138 itself never
     *        covered (it only gated [refreshSuggestions]'s two additions). Every other call site keeps the
     *        full live preview (the default `false`) - "live" now meaning the cached, debounced result from
     *        [scheduleComposingPreviewRefresh] (§125 / D-194), not a fresh computation every call; see there.
     */
    private fun updateComposing(ic: InputConnection, duringRepeat: Boolean = false) {
        val text = composing.toString()
        // D-139 (temporary diagnostic): the exact string pushed to the field as composing text, on every
        // call - a scrambled/reordered result should show up directly in this sequence of log lines.
        diag("AdaptKeyJitter") { "updateComposing: text=\"$text\" anchor=$composingAnchor cursor=$composingCursor" }
        // D-62: setComposingText always leaves the real cursor at the end of the composed text; while
        // editing mid-word (a reclaimed "after" fragment still follows composingCursor) a follow-up
        // setSelection() must pull it back to the logical edit point. Both calls are batched so the app
        // only ever observes the final, consistent selection - never the transient end-of-text one
        // setComposingText alone would produce, which onUpdateSelection's ownEdit check (D-62) would not
        // recognise as ours and would wipe the token it is itself in the middle of updating.
        val needsCursorFixup = composingAnchor >= 0 && composingCursor != composing.length
        if (needsCursorFixup) {
            ic.beginBatchEdit()
        }
        try {
            // S-05 / D-25: colour the recognised word's TEXT (not its background) while composing (C-04).
            // §47: a token about to A-05-split if finalised now gets the same colour over each resulting
            // half instead, with the dropped character / boundary left uncoloured between them - checked
            // first, since trySplit() never matches an already-known word (mutually exclusive by
            // construction with the single-word case below).
            // §125 / D-194 / D-213: neither lookup runs here anymore - both read composingPreview, computed
            // off-thread by composingPreviewRunnable (see its own field-level KDoc). D-242: the split
            // preview still requires composingPreviewFor to exactly match text (a stale, different-length
            // split's span ranges are not safe to reapply); the plain highlight instead tolerates a
            // same-token-but-stale preview - see previewForSameToken below.
            if (!duringRepeat) {
                scheduleComposingPreviewRefresh(text)
            }
            val split = if (!duringRepeat && composingPreviewFor == text && composingSnippet() == null) composingPreview.split else null
            // D-242: the plain whole-word highlight (unlike the split preview just above, which needs an
            // exact text match - applying stale span ranges to a since-changed-length token risks a real
            // out-of-bounds/misplaced-span bug, not just a stale-looking display) now tolerates a
            // *stale-but-still-the-same-token* preview: composingPreviewFor is a prefix of text (the user
            // kept extending the token since the last completed background pass) or vice versa (a character
            // was deleted since). Reported bug: typing slowly enough that each keystroke's gap exceeds the
            // ~200ms debounce made the highlight flash green-black-green on every letter, since the old
            // strict equality reset to plain the instant any keystroke landed, even mid-word. Confirmed
            // accepted trade-off: a token can now stay shown as highlighted for up to one debounce cycle
            // after it has actually stopped being a real word (e.g. "Test" then "x" appended) - user-approved
            // as clearly preferable to the flicker.
            val previewForSameToken = composingPreviewFor?.let { text.startsWith(it) || it.startsWith(text) } == true
            val highlighted = !duringRepeat && previewForSameToken && composingPreview.highlighted
            if (split != null) {
                val (leftRange, rightRange) = split.spanRanges(text)
                val span = SpannableString(text)
                span.setSpan(ForegroundColorSpan(config.highlightColor), leftRange.first, leftRange.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                span.setSpan(ForegroundColorSpan(config.highlightColor), rightRange.first, rightRange.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                ic.setComposingText(span, 1)
            } else if (highlighted) {
                val span = SpannableString(text)
                span.setSpan(ForegroundColorSpan(config.highlightColor), 0, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                ic.setComposingText(span, 1)
            } else {
                // D-229: a bare String here (as opposed to every other branch above, which always sends a
                // Spanned) is what makes the target editor apply its own default composing-text underline
                // decoration - suppressed once the IME supplies any explicit character styling. Since D-194
                // moved the S-05 highlight decision onto a ~200ms debounce, this branch is now what every
                // keystroke sends *first* (the styled branches above only apply once the debounce catches
                // up), so the editor's own underline now visibly flashes in and out on every keystroke that
                // does not yet have a settled highlight decision - never a deliberate cue this app intended,
                // just an accidental side effect of no longer sending a Spanned unconditionally. Wrapping in
                // an unstyled SpannableString (identical rendering otherwise) keeps every keystroke already
                // "styled" from the editor's point of view, so it never adds its own underline in the first
                // place - regardless of whether a highlight is pending or never comes at all.
                ic.setComposingText(SpannableString(text), 1)
            }
            if (needsCursorFixup) {
                val absolute = composingAnchor + composingCursor
                ic.setSelection(absolute, absolute)
            }
        } finally {
            if (needsCursorFixup) {
                ic.endBatchEdit()
            }
        }
        if (composingAnchor >= 0) {
            caretLedger.record(composingAnchor + composingCursor, SystemClock.uptimeMillis(), editorIpc.mutations)
        }
    }
    
    /**
     * §125 / D-194 / D-213 / D-215: (re-)schedules [composingPreviewRunnable] to compute the real S-05/§47
     * colour preview for [text], unless it is already scheduled for that exact text or already cached for
     * it ([composingPreviewFor]). Called only from [updateComposing]'s non-repeat path, so the previous
     * pending callback (for whatever the token was before this keystroke) is implicitly superseded.
     * D-215: waits [EXPENSIVE_SUGGESTION_DELAY_MS] before dispatching, restored after D-213 removed it -
     * the runnable's own expensive part already runs off the main thread on [composingPreviewExecutor], so
     * the delay is no longer about protecting the UI thread, only about not bothering to compute a colour
     * nobody can see flash past mid-burst (see [expensiveSuggestionExecutor]'s own field KDoc for the full
     * reasoning, which applies identically here).
     * 
     * @param text the current composing token
     */
    private fun scheduleComposingPreviewRefresh(text: String) {
        if (composingPreviewFor == text || composingPreviewToken == text) {
            return
        }
        handler.removeCallbacks(composingPreviewRunnable)
        composingPreviewToken = text
        handler.postDelayed(composingPreviewRunnable, EXPENSIVE_SUGGESTION_DELAY_MS)
    }
    
    /**
     * Resets the in-progress composing token to empty, including the D-62 mid-word edit-point state kept
     * in step with it. Every commit / cancel / caret-move path that discards the current token calls this
     * instead of repeating the field-by-field reset.
     */
    private fun clearComposing() {
        composing.setLength(0)
        composingFlags.clear()
        composingTaps.clear()
        composingCursor = 0
        composingAnchor = -1
        tokenAutoCapital = false
        tokenEndFollowerKnown = false
        // D-536: the pending glide word's whole point is its still-live composing preview - no
        // preview, no boundary commit. Every teardown path that goes through here (field changes,
        // caret-move reclaims, selection consumption, the finalize itself) therefore drops the
        // pending with the token; handleBackspace and onFinishInput clear it at their own sites
        // (one edits without clearing the buffer, the other does not run clearComposing at all).
        glidePendingCommit = null
        glideFinalPass = null
        // D-695: the answer belongs to this word in this sentence.
        brakeQuestion = null
        brakeAnswer = null
        // §125 / D-194 / D-215: not required for correctness (composingPreviewFor/expensiveSuggestionSeq are
        // always checked against the current composing text/generation before use) but avoids leaving a
        // pointless callback scheduled for a token that no longer exists.
        handler.removeCallbacks(composingPreviewRunnable)
        handler.removeCallbacks(expensiveSuggestionRunnable)
        // D-347/D-350: unlike the two above, this one *is* required for correctness - reclaimWordAtCaret()'s
        // own composing.isEmpty() guard only protects against a keystroke starting a new token in the
        // meantime, not against this exact field session ending; cancelling here (reached from onStartInput
        // on every fresh field, among other paths) keeps a debounced reclaim from ever firing into whatever
        // comes next.
        handler.removeCallbacks(reclaimWordAtCaretRunnable)
        // D-421: the cancelled callback above will now never run to clear this itself - a stale "pending" for
        // a position that no longer exists must not suppress the chip in whatever field/word comes next.
        reclaimPending = false
        // D-414-followup: same reasoning as reclaimWordAtCaretRunnable above - a stale enabled-state push
        // must never land on whatever field/word comes next.
        handler.removeCallbacks(reclaimEnabledRunnable)
        // D-455: same reasoning again - a stale Shift re-derivation for a position that no longer exists
        // must never land on whatever field/word comes next.
        handler.removeCallbacks(rearmShiftForCaretMoveRunnable)
        composingPreviewToken = null
        composingPreviewFor = null
        // D-346: no token left to search for - any pending deferred search is now moot.
        expensiveSuggestionPending = false
        // D-463: these belong to the token that just ended. Only refreshSuggestions() ever fills this, and
        // only clearSuggestions() used to empty it again - but the ordinary commit path runs
        // clearComposing() -> showNextWordPredictions() -> showSuggestions(), and that middle step only
        // reaches clearSuggestions() when there is no prediction at all. So committing an ambiguous word
        // with a real prediction following it left its chips standing, appended to the next word's own bar,
        // while the exclusion filter of the time simultaneously dropped a legitimate prediction for the
        // same word from the ranked list (the filter itself removed in D-546). Clearing here ends them
        // with the token they describe.
        pendingAmbiguousCasingChips = emptyList()
    }
    
    /**
     * Inserts [ch] into the composing token at the current logical edit point (D-62: this may be mid-word,
     * not the end, while a reclaimed "after" fragment still follows), keeping [ambiguity] (A-05) and the
     * raw [tap] (T-02 / D-39) in lockstep, then advances the edit point past the inserted character.
     */
    private fun insertComposingChar(ch: Char, ambiguity: TapAmbiguity, tap: TapPoint) {
        composing.insert(composingCursor, ch)
        composingFlags.add(composingCursor, ambiguity)
        // composingTaps can trail composing/composingFlags in length (appendLongPressLetter does not track
        // taps at all, D-39's pre-existing scope) - clamp so a stale index never throws; RawCoordinateCorrection
        // already treats any length mismatch as "no candidates" rather than risk a wrong substitution.
        composingTaps.add(composingCursor.coerceAtMost(composingTaps.size), tap)
        composingCursor++
    }
    
    /**
     * D-62: when a new composing token starts with the caret sitting inside (or directly against) an
     * already-committed word, reclaims that word's letters on both sides of the caret into the composing
     * token - via [WordExtent] - so the autocorrect / suggestion pipeline sees the whole word being edited,
     * not just whatever gets typed from here on. A no-op when the caret touches no word.
     * 
     * The reclaimed text is deleted from the real editable and re-added to [composing] (with a neutral
     * A-05 flag, since it was not actually just tapped); [tap] seeds the raw taps for the reclaimed
     * characters when available (the ordinary character path always has one), or is left untracked when
     * not (the long-press-letter path, matching its pre-existing composingTaps gap).
     * 
     * D-159: the absolute document offset of the new composing region's start is now resolved here
     * unconditionally, from the same atomic read (see [readEditorSnapshot]) - not only when letters follow the caret too
     * - since [onUpdateSelection]'s ownEdit check depends on it for every composing token, not only a
     * genuine mid-word reclaim (see [composingAnchor]'s own KDoc). When extraction is unavailable (a rare
     * editor quirk) the anchor is simply left unresolved (-1) rather than aborting the reclaim outright;
     * [onUpdateSelection] already treats an unresolved anchor conservatively (never wipes), so this degrades
     * gracefully instead of silently orphaning the surrounding text in the document.
     * 
     * Perf: on API 31+ the read is a bounded `getSurroundingText` window (one round-trip, so D-347's
     * atomicity holds), re-read whole only when the word reaches the window edge. Accepted difference:
     * [tokenContextBefore] then holds at most the window's text before the word (~256 chars, versus the
     * whole document before) - more than the 80 chars [captureTokenContext] gives every other token, and
     * the language classifier only uses the last [LANGUAGE_WINDOW] words; only a tier-3 model sees less.
     * 
     * @param ic the current input connection
     * @param tap the raw tap to record for the reclaimed characters, or null to leave them untracked
     */
    private fun reclaimSurroundingWord(ic: InputConnection, tap: TapPoint?) {
        // D-347 (v2): before/after and the anchor must come from ONE atomic InputConnection round-trip, not
        // several. The v1 fix (reading before/after back-to-back, still two separate calls) was disproven by a
        // second real device log showing the identical splice-from-two-caret-positions corruption while the
        // cursor nub was being actively dragged - two calls issued right next to each other in source are
        // still two independent Binder round-trips, with a real gap between them a fast-moving drag can still
        // move through. getExtractedText() already returns text and selection together in a single round-trip
        // (read before any mutation below, matching this class's established read-before-mutating convention -
        // see splitComposingAtCaretAndCommit's own D-122 note); deriving both fragments from its own `.text`
        // (sliced at its own `.selectionStart`/`.selectionEnd`) guarantees they describe the exact same
        // document snapshot, closing the race for real instead of merely narrowing it further.
        // Perf: on API 31+ a bounded getSurroundingText window (equally one round-trip) replaces the
        // whole-document extract; when the word touching the caret reaches the window edge it may extend
        // further, so the whole extract is re-read instead (rare: a run of RECLAIM_WINDOW_* letters).
        var extracted = readEditorSnapshot(ic, RECLAIM_WINDOW_BEFORE, RECLAIM_WINDOW_AFTER)
        var reclaim = WordExtent.reclaim(extracted?.before ?: "", extracted?.after ?: "")
        if (extracted != null && extracted.reclaimTouchesEdge(reclaim)) {
            diag("AdaptKeyJitter", "reclaimSurroundingWord: word reaches the read window's edge - whole-text fallback")
            extracted = ic.getExtractedText(ExtractedTextRequest(), 0)?.let {
                EditorSnapshot(it.text ?: "", it.selectionStart, it.selectionEnd, it.startOffset, bounded = false)
            }
            reclaim = WordExtent.reclaim(extracted?.before ?: "", extracted?.after ?: "")
        }
        val before = extracted?.before?.toString() ?: ""
        // D-87 / D-159: see ComposingAnchor for why startOffset must be added, not just selectionStart alone.
        val anchor = if (extracted != null) {
            ComposingAnchor.resolve(extracted.startOffset, extracted.selStart, reclaim.before.length)
        } else {
            -1
        }
        // The read saw past the word's end, so the token's follower is known (see the field).
        tokenEndFollowerKnown = anchor >= 0 && extracted?.followerKnown(reclaim) == true
        if (reclaim.before.isEmpty() && reclaim.after.isEmpty()) {
            composingAnchor = anchor
            return
        }
        // D-139 (temporary diagnostic): a reclaim mutates the real editable, then rebuilds composing from
        // these two fragments - exactly the mechanism §73/§76 suspect for the reported jitter/scramble, so
        // every actual reclaim (not the common no-op above) is logged.
        diag("AdaptKeyJitter", "reclaimSurroundingWord: before=\"${reclaim.before}\" after=\"${reclaim.after}\"")
        // D-182: mark the already-existing text as the composing region in place, rather than deleting and
        // re-inserting it - the delete step briefly left the reclaimed span empty before updateComposing()'s
        // follow-up setComposingText() restored it, which some editors (observed live: the Gemini search
        // field) rendered as a visible flash, and in one captured case even echoed that transient
        // collapsed-at-anchor state back as a *third*, differently-stale onUpdateSelection call whose own
        // ground-truth read then agreed with it - fooling §101's verification into misreading the
        // correctly-rebuilt reclaim as a genuine external change and tearing it down. setComposingRegion()
        // never removes a character, so there is no transient empty state left for any of this to observe
        // in the first place. Falls back to the old delete/reinsert only when the anchor could not be
        // resolved at all (anchor < 0, e.g. a failed ExtractedText read) - the same rare, already-
        // conservative case this method already treats specially just above.
        if (anchor >= 0) {
            ic.setComposingRegion(anchor, anchor + reclaim.before.length + reclaim.after.length)
        } else {
            ic.deleteSurroundingText(reclaim.before.length, reclaim.after.length)
        }
        // D-84: the reclaimed "before" fragment moves into composing now, so it is no longer part of the
        // context *preceding* the token - trim it from tokenContextBefore too, or it would appear twice
        // (once here at its tail, once inside composing) in every "$tokenContextBefore $typed"-style string
        // built later (refreshSuggestions(), finalizeAndCommit()). That duplication was silently confusing
        // the A-03 language classifier into misreading the context as foreign and suppressing suggestions
        // and autocorrect entirely for the rest of the token - the reported "no suggestions at all" bug.
        tokenContextBefore = before.dropLast(reclaim.before.length)
        composing.append(reclaim.before)
        composingFlags.addAll(List(reclaim.before.length) { TapAmbiguity.NONE })
        if (tap != null) {
            composingTaps.addAll(List(reclaim.before.length) { tap })
        }
        composingCursor = composing.length
        composing.append(reclaim.after)
        composingFlags.addAll(List(reclaim.after.length) { TapAmbiguity.NONE })
        if (tap != null) {
            composingTaps.addAll(List(reclaim.after.length) { tap })
        }
        composingAnchor = anchor
    }
    
    /**
     * D-119 / D-120: called by [finalizeAndCommit] when a delimiter (SPACE, typed punctuation, or a
     * long-press symbol) arrives while the caret sits mid-word (not at the composing token's true end) -
     * a common state since §58's reclaim-on-caret-move. Previously every delimiter unconditionally
     * finalised the *whole* composing token with itself appended at the end, regardless of where the
     * caret actually was - wrongly turning "insert this character here" into "I have finished typing this
     * word" (D-119: SPACE), and always landing the delimiter after the whole word instead of at the caret
     * (D-120: e.g. a quote typed before an existing word ended up after it).
     * 
     * Splits the composing token in two at the caret: the part before it is finalised exactly like any
     * ordinary word (autocorrect, capitalisation, committed with [delimiter] via a recursive
     * [finalizeAndCommit] call - so the delimiter lands exactly where the caret was, between the two
     * halves); the part after it becomes a fresh composing token, re-seeded at the caret's own new
     * position (via the same [composingAnchor] mid-word-edit-point mechanism [reclaimSurroundingWord]
     * already uses) so editing continues right where the caret was - never jumped to the token's end.
     * 
     * D-122 fix: the "after" half's new anchor is computed **arithmetically** - the "before" half's own
     * anchor (captured before it is finalised) plus however many characters [finalizeAndCommit] reports
     * actually landed in the document - rather than by re-reading [InputConnection.getExtractedText] right
     * after that recursive call. The previous version did exactly that re-read, still inside the same batch
     * edit and after several prior [InputConnection] mutations (the recursive finalise's own
     * `setComposingText`/`finishComposingText`/`commitText` calls) - a markedly riskier pattern than every
     * other same-batch state read in this class, which all read *before* mutating rather than after several
     * mutations. Confirmed bug (not a guess): typing "Testcwort", deleting the `c` mid-word and pressing
     * SPACE left the caret *before* the just-inserted space instead of after it, in a case where the
     * "before" half ("Test") does not even change length under autocorrect - ruling out an autocorrect-
     * length-mismatch explanation and pointing squarely at the anchor computation itself. The arithmetic
     * form needs no such read at all.
     * 
     * @param ic the current input connection
     * @param delimiter the character(s) to commit between the split halves
     * @param spaceInferred forwarded to the recursive [finalizeAndCommit] call for the "before" half (A-06)
     * @return the number of characters [finalizeAndCommit] committed for the "before" half, so an outer,
     *         top-level caller of `finalizeAndCommit` that happens to land here still gets a meaningful
     *         value under the same return contract (see there)
     */
    private fun splitComposingAtCaretAndCommit(ic: InputConnection, delimiter: String, spaceInferred: Char?): Int {
        val splitAt = composingCursor
        val beforeAnchor = composingAnchor
        val beforeText = composing.substring(0, splitAt)
        val beforeFlags = ArrayList(composingFlags.subList(0, splitAt))
        val beforeTaps = ArrayList(composingTaps.subList(0, splitAt.coerceAtMost(composingTaps.size)))
        val afterText = composing.substring(splitAt)
        val afterFlags = ArrayList(composingFlags.subList(splitAt, composingFlags.size))
        val afterTaps = if (splitAt < composingTaps.size) {
            ArrayList(composingTaps.subList(splitAt, composingTaps.size))
        } else {
            ArrayList()
        }
        var committedLength: Int
        ic.beginBatchEdit()
        try {
            // Shrink the real composing region to just the "before" half first - otherwise finalising it
            // below would replace the *whole* existing composing span (before+after) and silently discard
            // the "after" half, which only exists in memory here, never yet committed anywhere.
            // D-383: when "before" is empty (the caret sits at the composing word's own start, nothing to
            // split off), shrinking to an empty composing text would genuinely delete the whole word from
            // the real document, only to re-insert it moments later as fresh, still-provisional composing
            // text - if the host reacts to the delimiter itself by tearing down its own InputConnection
            // before that re-insertion lands (confirmed from a real device log: Google Keep's list mode
            // does exactly this on Enter), the word is permanently lost. finishComposingText() commits it
            // for real instead, at the exact same position, so nothing is at risk from this point on, even
            // if the host discards everything that follows.
            if (beforeText.isEmpty()) {
                ic.finishComposingText()
            } else {
                ic.setComposingText(beforeText, 1)
            }
            composing.setLength(0)
            composing.append(beforeText)
            composingFlags.clear()
            composingFlags.addAll(beforeFlags)
            composingTaps.clear()
            composingTaps.addAll(beforeTaps)
            composingCursor = beforeText.length
            composingAnchor = -1
            committedLength = finalizeAndCommit(ic, delimiter, spaceInferred)
            
            // Re-seed the "after" half as a fresh composing token, right where the caret was - mirroring
            // how a brand-new word normally starts (D-62). The new anchor is simply where "before" itself
            // started plus however much it (and the delimiter) actually added to the document - see the
            // D-122 note above for why this is no longer a getExtractedText() read.
            captureTokenContext(ic)
            resetWordEndShift()
            val anchor = if (beforeAnchor >= 0) beforeAnchor + committedLength else -1
            composing.append(afterText)
            composingFlags.addAll(afterFlags)
            composingTaps.addAll(afterTaps)
            composingCursor = 0
            composingAnchor = anchor
            if (beforeText.isEmpty() && anchor >= 0) {
                // D-383: "afterText" is already sitting in the real document (committed above via
                // finishComposingText(), never deleted) - mark the existing range as composing directly
                // instead of routing through updateComposing()'s ordinary setComposingText(), which would
                // insert a second, duplicate copy at the cursor rather than recognising the text already
                // there.
                ic.setComposingRegion(anchor, anchor + afterText.length)
            } else {
                updateComposing(ic)
            }
        } finally {
            ic.endBatchEdit()
        }
        refreshSuggestions()
        return committedLength
    }
    
    /**
     * D-26: whether the cursor sits inside an existing word rather than at its end - a word character
     * immediately following the cursor means the current edit is correcting mid-word, so the composing
     * fragment must not be coloured (C-04/S-05). D-213: the highlight/split-colour decision itself (formerly
     * `shouldHighlightComposing()`/`splitPreview()`) now lives inline in [composingPreviewRunnable], since
     * both need this InputConnection-dependent check done on the main thread before the rest of the
     * decision can move to [composingPreviewExecutor]. D-544: the apostrophe counts as a word character
     * here too - a caret parked between "ist'" and "s" of a committed "ist's" is genuinely mid-word.
     */
    private fun isEditingMidWord(ic: InputConnection): Boolean {
        // Perf: while composing with a known anchor, updateComposing keeps the real caret at
        // anchor + composingCursor, so the character after it is either the token's own next character
        // or - at the token's end - the follower the reclaim read already saw (never a word character).
        if (tokenEndFollowerKnown && composing.isNotEmpty() && composingAnchor >= 0) {
            return composingCursor < composing.length && WordExtent.isWordChar(composing[composingCursor])
        }
        val after = ic.getTextAfterCursor(1, 0)
        return !after.isNullOrEmpty() && WordExtent.isWordChar(after[0])
    }
    
    /**
     * @param duringRepeat D-138: true while called from an active [handleBackspaceRepeat] tick - skips the
     *        D-106-stage-2 / D-111-D-112 lookups below, which are never actually read mid-repeat (the bar
     *        is changing every 45-330ms, see [BackspaceRepeat]) but add several extra per-keystroke
     *        dictionary round-trips that measurably compete with the repeat's own fastest tick interval -
     *        a plausible, traced (not guessed) explanation for backspace-hold feeling jerky after they were
     *        added. §125 / D-194: also now skips the `pending` autocorrect-preview lookup, which had been
     *        left unconditional by oversight (the same expensive search this whole gate exists to avoid).
     *        Every other call site keeps the full live preview (the default `false`).
     * @param includeExpensiveFallbacks D-160/D-208/D-211: true only when re-entering after the background
     *        [expensiveSuggestionExecutor] search below has finished - runs D-12 fuzzy matching and, once
     *        that also finds nothing, the expensive empty-candidates fallbacks (D-116 compound split,
     *        D-117 wide fuzzy, D-131 raw-coordinate) the per-keystroke hot path skips entirely. Traced from
     *        a real device log (spec §102): for a long unknown compound the empty-candidates gate is true
     *        on every keystroke, so exactly the worst-case token ran the whole chain per keystroke,
     *        saturating the main thread badly enough to starve callback delivery for seconds; D-208/D-211
     *        later found the same was true of fuzzy matching itself, and moved the search off the main
     *        thread entirely rather than only delaying when it ran there (see
     *        [expensiveSuggestionExecutor]'s own field KDoc).
     * @param precomputedExpensiveCandidates D-211: the background search's own already-computed result,
     *        supplied only by its own re-entrant call below - used in place of calling
     *        `provider.suggestionsFor()` a second time. Every other caller leaves this null.
     * @param precomputedHasObviousCandidate D-452-followup: the background search's own already-computed
     *        `hasObviousCandidate()` result, supplied only by its own re-entrant call below - used in place
     *        of calling `provider.hasObviousCandidate()` synchronously on the main thread. Device-confirmed
     *        (§ real log, `input="Habeck"`) as the actual extrasMs=1335 stall D-452's own diagnostic
     *        instrumentation flagged, superseding that round's own ambiguousCasingChips()/partsOfSpeech()
     *        suspicion (ambiguousCasingMs was 1ms in the same log): the extras block below used to call
     *        `provider.hasObviousCandidate()` twice - once for [rawCoordinateSuggestion]'s own gate, once
     *        more for [missedBackspaceSuggestion]'s - and each call independently re-ran the *entire*
     *        expensive candidate search (prefix + D-328 neighbour-prefix + D-453 doubled-consonant
     *        escalation + D-12 fuzzy + D-116 compound) from scratch, synchronously, on the main thread - for
     *        a token nothing matches (a rare surname, an unknown compound) every escalation stage runs to
     *        completion, and it ran twice. [dispatchExpensiveSuggestionSearch] already computes this exact
     *        value once on [expensiveSuggestionExecutor] anyway (moved there for exactly this reason, see
     *        [includeExpensiveFallbacks]'s own KDoc) - passing it through here removes both synchronous
     *        main-thread calls entirely rather than merely deduplicating them. Every other caller leaves
     *        this null, in which case the one synchronous call below is unavoidable (there is no background
     *        result to reuse) but still runs at most once, not twice.
     */
    private fun refreshSuggestions(
        duringRepeat: Boolean = false,
        includeExpensiveFallbacks: Boolean = false,
        precomputedExpensiveCandidates: List<Suggestion>? = null,
        precomputedPendingCandidate: String? = null,
        precomputedHasObviousCandidate: Boolean? = null,
        precomputedAmbiguousCasing: List<SuggestionController.DisplayItem>? = null,
        precomputedHot: HotPassResult? = null
    ) {
        val refreshStartedAt = SystemClock.uptimeMillis()
        // D-211: any fresh (non-deferred) refresh reflects a state change that supersedes a background
        // expensive-fallback search already in flight - bumping the sequence here (before every early
        // return below) is what that search polls to recognise itself as stale, both before it starts and
        // partway through (see expensiveSuggestionSeq's own field KDoc). The hot pass's own result landing
        // is not a new state - it belongs to the refresh that dispatched it.
        if (!includeExpensiveFallbacks && precomputedHot == null) {
            expensiveSuggestionSeq.incrementAndGet()
        }
        // Every other refresh (including the deferred result landing) supersedes a hot pass in flight.
        if (precomputedHot == null) {
            hotSuggestionGate.advance()
        }
        // Set again below if this call dispatches a new hot pass.
        hotPassPendingInput = null
        // D-657: ordinary typing supersedes the digit-run state - the time-completion chips belong to
        // the "bare digit run directly before the caret" moment only, and a fresh composing token (a
        // letter typed after the run, a reclaim into a word) always renders its own bar. Cleared here
        // rather than left to the render, so no later re-entrant path of this very refresh can
        // re-assert stale chips.
        timeCompletionItems = null
        // D-401-followup: the cursor/selection-control gesture's own explicit request - no suggestion
        // computation at all (dictionary lookups, chip refresh) while it is active, not merely a hidden
        // bar - this is the single choke point every trigger (reclaim, the deferred/expensive background
        // search's own re-entrant call, a late mini-LLM answer) ultimately funnels through, so gating here
        // covers all of them regardless of which one fires mid-gesture. The sequence bump just above still
        // runs first, so a background search already in flight when the gesture armed correctly recognises
        // itself as stale instead of silently overwriting the gesture's own hint chip once it completes.
        // onCursorControlEnded() resyncs everything with a fresh call once the gesture ends.
        if (cursorControlSessionActive) {
            return
        }
        // D-516/G-09: the same choke-point gate for an active glide stroke - the bar belongs to the
        // stroke's pinned candidate while it lives, and no keystroke-driven trigger can fire mid-stroke
        // anyway (the finger owns the keyboard). finishGlideSession()/discardGlidePreview() restore the
        // ordinary pipeline afterwards.
        if (glideSessionActive) {
            return
        }
        // D-143: a URL is not natural-language prose - no dictionary word or autocorrect candidate is ever
        // useful while entering one, so the bar simply stays empty. D-293: a field explicitly opted out of
        // suggestions (TYPE_TEXT_FLAG_NO_SUGGESTIONS) gets the identical bare-bar treatment.
        if (urlMode || noSuggestionsField) {
            clearSuggestions()
            return
        }
        if (isCodeMode) {
            clearBarInCodeMode()
            return
        }
        // D-142: a recognised login field replaces the entire ordinary pipeline below - offering a normal
        // dictionary word while entering a username/email is never useful, and a password field shows no
        // suggestions at all (see showCredentialSuggestions).
        if (loginFieldKind != LoginFieldKind.NONE) {
            showCredentialSuggestions()
            return
        }
        if (showAddressSuggestions()) {
            return
        }
        val input = composing.toString()
        if (input.isEmpty()) {
            clearSuggestions()
            return
        }
        // D-225: a technical identifier containing `_` is never prose - no dictionary/fuzzy/compound-split
        // suggestion and no pending-correction chip is ever useful for it, mirroring urlMode's own bypass
        // above. Checked before the A-03 dictionary lookup so no store query runs for it at all.
        if ('_' in input) {
            clearSuggestions()
            // D-677: except for the text snippet it may stand for.
            if (composingSnippet() != null) {
                showSuggestions()
            }
            return
        }
        // A-03: pick the dictionary for the recent context; a confidently foreign context holds autocorrect
        // back - and, since D-557, nothing else. D-458: tokenContextBefore is real document text, already
        // ending in whatever real whitespace precedes the caret - concatenated with no separator of its own
        // added (see finalizeAndCommit()'s own identical call site for the full history of why an extra
        // space here was a real, confirmed bug).
        val activeDict = selectActiveDictionary("$tokenContextBefore$input")
        // D-557: the foreign verdict no longer empties the suggestion bar. Chips are display-only - they
        // can never rewrite text - so A-03's own purpose ("leave the text as typed") is fully served by
        // holding autocorrect back at commit time (finalizeAndCommit()'s own gate, untouched), and the old
        // clearSuggestions() here was a disproportionate consequence of the same verdict. The verdict is
        // also statistically noisy on short contexts: a word plus one or two typed letters is a
        // two-"word" sample the classifier can misread as foreign (measured with the 30-profile bundle
        // across 20 everyday words x 26 first letters: 37% of word+first-letter contexts fire, e.g.
        // "Brot m" as Czech, "Teile m" as Romanian - D-458's own "suppressing every suggestion" report in
        // its sharpest form: the user typed a word, then the next word's first letter, and got an empty
        // bar). The one chip that DOES promise a rewrite is the S-06 pending preview below, which stays
        // gated on [foreignContext]: it may only ever show what commit will actually apply, and commit
        // holds autocorrect back in exactly this context. The deferred pass still runs (its expanded chip
        // list is wanted here too); its own pendingCorrectionCandidate result simply never reaches the
        // preview - the same background cost every ordinary token already pays.
        val foreignContext = activeDict.suppressAutocorrect
        val casusAnswer = if (duringRepeat || foreignContext) null else casusWhileTyping(input)
        // The hot candidate search runs on suggestExecutor; the bar keeps its last state until the result
        // re-enters here as [precomputedHot] (see dispatchHotSuggestionPass).
        if (!duringRepeat && !includeExpensiveFallbacks && precomputedHot == null && dictionaryStore.isThreadSafe) {
            scheduleExpensiveSuggestionSearch()
            dispatchHotSuggestionPass(input, activeDict, refreshStartedAt, casusAnswer)
            return
        }
        // D-153: provider.suggestionsFor() runs several uncached dictionary lookups per call (a prefix
        // scan, fuzzy-neighbour edit-distance search, and conditionally a compound-split attempt - see its
        // own KDoc, which already names D-138's exact lesson) and grew heavier still after D-138 shipped
        // (D-116's compound split, D-147's Umlaut.unfoldCandidates) without ever being added to this
        // function's own duringRepeat gate - a plausible, traced explanation for backspace-hold feeling
        // jerky again. The bar it populates is changing every 45-330ms mid-repeat regardless (unreadable),
        // exactly the same reasoning already applied to every other addition below.
        // D-211: precomputedExpensiveCandidates, when given, is the background search's own already-final
        // result (see the dispatch below) - used as-is instead of calling suggestionsFor() a second time.
        // D-452 (temporary diagnostic): timed the same way D-217/D-220 already time handleKey()/
        // finalizeAndCommit() - this is the single call D-153/D-207/D-211's own comments above already
        // name as the per-keystroke cost driver, so measuring it directly (not guessing from candidate
        // count alone) is the fastest way to confirm or rule it out against a real reported stall. Remove
        // once D-452 is closed.
        val candidatesStartedAt = SystemClock.uptimeMillis()
        val candidates = when {
            duringRepeat -> emptyList()
            precomputedHot != null -> precomputedHot.candidates
            precomputedExpensiveCandidates != null -> precomputedExpensiveCandidates
            else -> provider.suggestionsFor(
                input, previousWord, previousPreviousWord, includeExpensiveFallbacks, bundledOnly = incognitoEffective
            )
        }
        val candidatesMs = SystemClock.uptimeMillis() - candidatesStartedAt
        diag("AdaptKeySuggest") { "refreshSuggestions: candidates=${candidates.size} tookMs=$candidatesMs for input=\"$input\" duringRepeat=$duringRepeat includeExpensiveFallbacks=$includeExpensiveFallbacks" }
        // D-404-followup: computed from this call's own candidates above (no separate dictionary query) -
        // see ambiguousCasingChips()'s own KDoc. showSuggestions() reads the stored result. D-546: the
        // matching word(s) are no longer excluded from the ordinary candidate list - the chips take their
        // candidate's own ranked slot at display time (AmbiguousCasingPlacement.insertInPlace), so the
        // exclusion would leave nothing for them to replace and the pair would fall back to the back-append
        // shape this round removed.
        // D-452-followup: ambiguousCasingChips() was this round's own leading suspect (dictionaryStore.
        // partsOfSpeech() runs two uncached SQLite queries per candidate) for the ~1.3s unaccounted-for gap
        // a real device log (§457) found between the already-instrumented candidates= and showSuggestions()
        // timings, with includeExpensiveFallbacks=true as the trigger - device-DISPROVEN by a second log
        // (input="Habeck", a genuinely unknown surname): ambiguousCasingMs measured 1ms there, not the
        // culprit. extrasMs measured 1335ms in that same log instead - see refreshSuggestions()'s own extras
        // block further down (and [precomputedHasObviousCandidate]'s own KDoc) for the actual cause, now
        // fixed: `provider.hasObviousCandidate()` was being called twice there, each call independently
        // re-running the entire expensive candidate search from scratch. Timers kept in place (cheap) to
        // confirm the fix on the next real device log, same as this project's own standing convention.
        val ambiguousCasingStartedAt = SystemClock.uptimeMillis()
        pendingAmbiguousCasingChips = when {
            duringRepeat -> emptyList()
            precomputedHot != null -> precomputedHot.ambiguousCasing
            precomputedAmbiguousCasing != null -> precomputedAmbiguousCasing
            else -> ambiguousCasingChips(input, candidates, dictionaryStore)
        }
        val ambiguousCasingMs = SystemClock.uptimeMillis() - ambiguousCasingStartedAt
        // D-160/D-208/D-211/D-215: schedule the deferred pass (fuzzy neighbours plus, once those also find
        // nothing, the expensive last-resort fallbacks) whenever the hot path ran without them - no longer
        // gated on candidates.isEmpty(): D-208 moved fuzzy matching itself into this tier, so a prefix
        // completion finding something on the hot path must not skip fuzzy's own chance to contribute too
        // (D-12: "mut" must still surface "mit" alongside "mut"'s own prefix completions). D-215: waits for
        // EXPENSIVE_SUGGESTION_DELAY_MS of real stability before dispatching anything at all - not to
        // protect the main thread (expensiveSuggestionExecutor already does that, see its own field KDoc),
        // but because none of this is perceivable mid-burst, so it is not worth computing yet either.
        // The hot dispatch above schedules it itself, and its result landing here must not reschedule it.
        if (!duringRepeat && !includeExpensiveFallbacks && precomputedHot == null) {
            scheduleExpensiveSuggestionSearch()
        } else if (duringRepeat) {
            // D-346: a backspace-repeat refresh never schedules a deferred pass (and just bumped the seq
            // above), so any previously-pending search is now stale with no replacement scheduled.
            expensiveSuggestionPending = false
        }
        // D-122 / D-131: both kept out of `candidates` itself so neither ever enters the tier-1/tier-3
        // merge's own score normalisation (SuggestionMerger normalises every tier-1 score against the
        // list's own maximum, so one inflated synthetic entry would compress every real candidate's
        // contribution toward zero) - added only to what is actually displayed, at every
        // controller.update() call site below (see extraSuggestions()).
        // D-452 (temporary diagnostic): the whole extras block below (split/raw-coordinate/autocorrect-chip/
        // speed-unit/missed-backspace) as one combined measurement - see ambiguousCasingMs's own note above.
        val extrasStartedAt = SystemClock.uptimeMillis()
        // D-452-followup: computed at most once, and only when actually needed by a gate below (both gates
        // already short-circuit past this on duringRepeat/!includeExpensiveFallbacks, so the expensive call
        // itself is skipped entirely on the hot path) - see [precomputedHasObviousCandidate]'s own KDoc for
        // why this replaced two independent, full-cost calls to `provider.hasObviousCandidate()`.
        val hasObviousCandidate = if (duringRepeat || !includeExpensiveFallbacks) {
            true // Unused: both consumers below already short-circuit on duringRepeat/!includeExpensiveFallbacks first.
        } else {
            precomputedHasObviousCandidate ?: provider.hasObviousCandidate(input, previousWord, previousPreviousWord)
        }
        val splitSuggestion = if (duringRepeat) null else midWordConnectorSplitSuggestion(input)
        // D-131: D-39's raw-coordinate fallback becomes a live, incremental signal instead of only ever
        // resolving at the final delimiter - reuses rawCoordinateCorrection() exactly as finalizeAndCommit()
        // already does at commit time (same A-01/§44 checks inside it), just consulted here too. Gated on
        // emptiness and !duringRepeat like D-116/D-117: it needs composingTaps/keyboard-geometry lookups,
        // and D-138 already flagged stacking extra per-keystroke lookups as a real, previously-felt cost.
        // D-160: part of the same empty-candidates escalation, so it now also waits for the deferred pass.
        // D-432: same hasObviousCandidate() gate D-431 already gave missedBackspaceSuggestion below, for the
        // identical reason - a coincidental D-117 wide-fuzzy match must not hide this live preview chip
        // either, even though (unlike A-13) the actual commit-time application of this same correction was
        // never affected, since finalizeAndCommit()'s own call site gates on autocorrected == null (the
        // tight bestCorrection() search), not on this candidates list at all.
        val rawCoordinateSuggestion = if (duringRepeat || !includeExpensiveFallbacks || hasObviousCandidate) {
            null
        } else {
            rawCoordinateCorrection(input)?.let { word -> Suggestion(word, MAX_PRIORITY_SUGGESTION_SCORE) }
        }
        // D-377/D-431: deferred pass only, and only once the ordinary/fuzzy search has already found
        // nothing *obvious* - "alle anderen Versuche zur Reparatur müssen vorher gescheitert sein" (the
        // user's own original condition) never meant the whole bar had to end up empty; something can
        // almost always be suggested. D-431 corrected the gate from candidates.isNotEmpty() (which a
        // coincidental, last-resort wide-fuzzy match alone could already satisfy, wrongly suppressing a
        // genuine missed-Backspace recovery - see provider.hasObviousCandidate()'s own KDoc for the
        // concrete "welxmche" repro this closes) to this narrower, "was anything obvious found" check.
        // Whatever wideFuzzyNeighbours separately, coincidentally also found stays in candidates/the bar
        // regardless - deliberately not suppressed, both chips are simply offered together.
        val missedBackspaceSuggestion = if (duringRepeat || !includeExpensiveFallbacks || hasObviousCandidate) {
            null
        } else {
            missedBackspaceCorrection(input)?.let { word -> Suggestion(word, MAX_PRIORITY_SUGGESTION_SCORE) }
        }
        // D-238: with autocorrect disabled, A-05/A-06 no longer auto-apply (see finalizeAndCommit()'s
        // suppressAutocorrect/mergeChar gates) - "everything must go through the suggestions" (the user's
        // own words) means the split/merge candidate that *would* have silently applied is instead offered
        // as a position-1 chip, exactly like D-122's own mid-word connector-split chip. The split reads the
        // already-computed, debounced composingPreviewRunnable result (D-125/D-213) rather than running
        // trySplit() a second time - it is the exact same computation finalizeAndCommit() would have used,
        // since suppressAutocorrect is unconditionally true in this state (no diacriticWord/bestCorrection
        // veto ever applies here either). Tapping it is handled for free by the existing D-122
        // `item.word.contains(' ')` branch in onSuggestionClicked() - no new click-handling needed.
        // D-352: also shown whenever autoSplitMode is explicitly CHIP_ONLY, independent of the global
        // autocorrect toggle - composingPreview.split is already null when autoSplitMode is OFF (see
        // composingPreviewRunnable's own needsSplit gate), so no separate OFF exclusion is needed here.
        // D-677: a shortcut is committed as typed, so nothing may announce a correction of it.
        val isSnippet = composingSnippet() != null
        val autocorrectSplitChip = if (
            !duringRepeat && !isSnippet &&
            (!settings.autocorrectEnabled || settings.autoSplitMode == AutoSplitMode.CHIP_ONLY) &&
            composingPreviewFor == input
        ) {
            composingPreview.split?.let { split ->
                // D-268: resolvedLeft/resolvedRight, matching applySplit()'s own note - this chip's text
                // must not disagree with what tapping it (via applySplit()) actually commits.
                // D-420: contextFor(input), not contextFor(split.resolvedLeft) - see applySplit()'s own note.
                val left = capitalisation.capitalise(split.resolvedLeft, contextFor(input))
                val right = capitalisation.capitalise(split.resolvedRight, followingPartContext())
                Suggestion("$left $right", MAX_PRIORITY_SUGGESTION_SCORE)
            }
        } else {
            null
        }
        // D-238: the A-06 counterpart - cheap enough (no diacritic/bestCorrection dependency) to compute
        // directly here rather than via the debounced pipeline. Tapping it is handled by a dedicated check
        // in onSuggestionClicked() (a merge candidate is a single word, unlike the split's own two-word
        // text, so it cannot be told apart from an ordinary dictionary completion by shape alone).
        val autocorrectMergeChip = if (!duringRepeat && !settings.autocorrectEnabled) {
            pendingMergeChar?.let { mc ->
                tokenRepair.tryMerge(previousWord, mc, input)?.let { merged ->
                    Suggestion(capitalisation.capitalise(merged, contextFor(merged)), MAX_PRIORITY_SUGGESTION_SCORE)
                }
            }
        } else {
            null
        }
        // D-376: offered whenever the composing token is exactly "km" - competes directly with the plain
        // "km" completion, since "km/h" (containing "/") can never itself be a tokenisable dictionary word
        // the ordinary candidate search could find on its own. See SpeedUnitCompletion's own KDoc for
        // Trigger 2 (right after "km/" itself commits), handled separately in finalizeAndCommit().
        val speedUnitSuggestion = if (duringRepeat) {
            null
        } else {
            SpeedUnitCompletion.completionForComposing(input)?.let { Suggestion(it, MAX_PRIORITY_SUGGESTION_SCORE) }
        }
        val extras = listOfNotNull(
            splitSuggestion, rawCoordinateSuggestion, autocorrectSplitChip, autocorrectMergeChip, speedUnitSuggestion, missedBackspaceSuggestion
        )
        val extrasMs = SystemClock.uptimeMillis() - extrasStartedAt
        // §125 / D-194: duringRepeat used to still call provider.autocorrectFor() here unconditionally -
        // the exact same expensive bestCorrection() search (a store query plus a banded edit-distance scan
        // per candidate) this function's own KDoc already gates everything else behind, simply missed when
        // the duringRepeat branch was introduced (D-138/D-153). Its result (the impending-autocorrect
        // preview chip) is exactly as unreadable mid-repeat as every other lookup already skipped here.
        //
        // D-218: the same expensive diacriticRestoration()/autocorrectFor() search used to also run here
        // unconditionally on every ordinary keystroke (not gated on includeExpensiveFallbacks at all) - it
        // was never moved off this synchronous path by D-207-D-217, which all focused on `candidates` and
        // the composing-preview split highlight; AdaptKeyHaptics's own new handleKey() timing log (D-217) is
        // what actually pointed at it as the still-unaddressed dominant per-keystroke cost. The hot/immediate
        // path now shows only the cheap capitalisation-only preview (e.g. a sentence-start capital, D-111/
        // D-112) computed directly from `input`; the expensive whole-word replacement only appears once
        // dispatchExpensiveSuggestionSearch() has actually searched for one on the background executor and
        // supplied it as [precomputedPendingCandidate] - exactly as imperceptible mid-burst as every other
        // expensive search this investigation already deferred.
        // D-452 (temporary diagnostic): see ambiguousCasingMs's own note above.
        val pendingStartedAt = SystemClock.uptimeMillis()
        val pending = if (duringRepeat || isSnippet) {
            null
        } else {
            // D-111 / D-112: run the eventual committed form through the same §6 capitalisation
            // finalizeAndCommit() will apply, so a pending *case-only* change (D-111 - e.g. an ordinary noun
            // about to be auto-capitalised) is visible as the existing S-06 pending chip before it is ever
            // silently applied, and a spelling correction's own case already follows the sentence/field
            // context (D-112 - "Fur" at a sentence start previews as "Für", not "für"). Deliberately mirrors
            // only the autocorrectFor/diacritic-fold path (cost-0 within it, so already covered) and not the
            // rarer raw-coordinate-correction fallback, which needs the real composing taps/geometry and
            // isn't worth computing on every keystroke just for this preview.
            // D-557: under a foreign verdict the background replacement is ignored (see the gate above) -
            // the preview then promises only the capitalisation-only change, the one thing commit still
            // applies unconditionally in that context. Pure policy in suggestion/PendingPreview.
            // D-558: the rule-3 competitor gate is consulted only on the deferred re-entry
            // (includeExpensiveFallbacks) - the hot path keeps its zero-added-cost preview (D-218/D-111)
            // and at most shows the S-06 pair for the ~200 ms until this pass lands with the gate's
            // answer, which is the order the user actually reads. Without a competitor this resolves
            // exactly as before.
            PendingPreview.resolve(
                input,
                (llmInsteadOf(input, precomputedPendingCandidate) ?: precomputedPendingCandidate).takeUnless { it == input },
                foreignContext,
                lowercaseCompetitor = if (includeExpensiveFallbacks) provider.competingLowercaseWord(input) else null
            ) {
                capitalisation.capitalise(it, contextFor(input))
            }
        }
        val pendingMs = SystemClock.uptimeMillis() - pendingStartedAt
        diag("AdaptKeySuggest") {
            "refreshSuggestions: timing ambiguousCasingMs=$ambiguousCasingMs extrasMs=$extrasMs pendingMs=$pendingMs"
        }
        // D-694: nouns and adjectives in the form that fits after the text before the word.
        val words = TypedWords(input, candidates, extras, pending, pendingAmbiguousCasingChips)
        typedWords = words
        showTypedWords(words, casusAnswer, rebuild = false)
    }
    
    /** D-160/D-215: (re)starts the debounce before the deferred pass for the current token. */
    private fun scheduleExpensiveSuggestionSearch() {
        handler.removeCallbacks(expensiveSuggestionRunnable)
        handler.postDelayed(expensiveSuggestionRunnable, EXPENSIVE_SUGGESTION_DELAY_MS)
        expensiveSuggestionPending = true
    }
    
    /**
     * The hot candidate search's background result, handed back to [refreshSuggestions].
     *
     * @property candidates `suggestionsFor` without the expensive fallbacks
     * @property ambiguousCasing [ambiguousCasingChips] for [candidates]
     */
    private class HotPassResult(
        val candidates: List<Suggestion>,
        val ambiguousCasing: List<SuggestionController.DisplayItem>
    )
    
    /**
     * Runs the per-key candidate search ([SuggestionProvider.suggestionsFor] plus the ambiguous-casing
     * lookups) on [suggestExecutor] and re-enters [refreshSuggestions] with the result on the main thread.
     * Everything after the candidate search (extras, pending preview, tier 3, rendering) then runs exactly
     * as in the synchronous version, so the bar ends up identical, only a few milliseconds later.
     *
     * A result is dropped when another refresh started meanwhile ([hotSuggestionGate]) or the composing
     * text changed. The commit plan for the token is requested here too, in parallel.
     *
     * @param refreshStartedAt when the dispatching [refreshSuggestions] call started, for the timing line
     */
    private fun dispatchHotSuggestionPass(input: String, choice: DictChoice, refreshStartedAt: Long, casusAnswer: CasusEngine.Answer?) {
        val token = hotSuggestionGate.current()
        val snapshot = pipelineSnapshot(choice)
        lastPipelineSnapshot = snapshot
        lastPipelineInput = input
        hotPassPendingInput = input
        // Background reads see every learning write queued before this key, as the synchronous search did.
        val barrier = dictionaryWriter.barrier()
        requestCommitPlan(input, snapshot, barrier)
        val dispatchedAt = SystemClock.uptimeMillis()
        val dispatchMs = dispatchedAt - refreshStartedAt
        suggestExecutor.execute {
            if (!hotSuggestionGate.isCurrent(token)) {
                return@execute
            }
            awaitQuietly(barrier)
            val startedAt = SystemClock.uptimeMillis()
            val candidates = snapshot.provider.suggestionsFor(
                input, snapshot.previousWord, snapshot.previousPreviousWord,
                includeExpensiveFallbacks = false, bundledOnly = snapshot.bundledOnly
            ) { !hotSuggestionGate.isCurrent(token) }
            val ambiguousCasing = ambiguousCasingChips(input, candidates, snapshot.store)
            val foreign = foreignSuggestion(input, snapshot, includeSlips = false) { !hotSuggestionGate.isCurrent(token) }
            // D-694: looked up here, so that the main thread finds the answers ready.
            casusAnswer?.let { answer -> candidates.forEach { answer.rightForm(it.word) } }
            val bgMs = SystemClock.uptimeMillis() - startedAt
            handler.post {
                if (!hotSuggestionGate.isCurrent(token) || composing.toString() != input) {
                    diag("AdaptKeySuggest") { "pipeline key: input=\"$input\" dropped stale bgMs=$bgMs" }
                    return@post
                }
                val applyStartedAt = SystemClock.uptimeMillis()
                foreignSuggestion = foreign
                refreshSuggestions(precomputedHot = HotPassResult(candidates, ambiguousCasing))
                val appliedAt = SystemClock.uptimeMillis()
                diag("AdaptKeyHaptics") {
                    "pipeline key: input=\"$input\" mainMs=${dispatchMs + appliedAt - applyStartedAt} " +
                        "dispatchMainMs=$dispatchMs applyMainMs=${appliedAt - applyStartedAt} bgMs=$bgMs " +
                        "latencyMs=${appliedAt - dispatchedAt}"
                }
            }
        }
    }
    
    /**
     * D-684: a word of the second language for the letters [typed].
     *
     * @property typed the letters it was looked up for
     * @property language its language
     * @property word the word in its dictionary's casing
     */
    private class ForeignSuggestion(val typed: String, val language: Language, val word: String)
    
    /** D-684: the last answer of the background search; valid only while its letters are still the ones being typed. */
    private var foreignSuggestion: ForeignSuggestion? = null
    
    /** D-684: looks up the second language's word. Runs in the background. */
    private fun foreignSuggestion(input: String, snapshot: PipelineSnapshot, includeSlips: Boolean, isCancelled: () -> Boolean): ForeignSuggestion? {
        val language = snapshot.secondLanguage ?: return null
        val startedAt = SystemClock.uptimeMillis()
        val word = SecondLanguageChip.choose(
            input, snapshot.provider, snapshot.providers.getValue(language), includeSlips, snapshot.bundledOnly, isCancelled
        )?.word
        diag("AdaptKeySuggest") { "secondLanguage: input=\"$input\" language=${language.code} slips=$includeSlips word=$word tookMs=${SystemClock.uptimeMillis() - startedAt}" }
        return word?.let { ForeignSuggestion(input, language, it) }
    }
    
    /**
     * D-684: puts the second language's word into [items], in that language's casing. Not beside a pending correction; a mere change
     * of case is none.
     */
    private fun withSecondLanguage(items: List<SuggestionController.DisplayItem>): List<SuggestionController.DisplayItem> {
        val typed = composing.toString()
        val foreign = foreignSuggestion?.takeIf { it.typed == typed && typed.isNotEmpty() } ?: return items
        val engine = engines[foreign.language] ?: return items
        if (controller.pendingAutocorrect?.equals(typed, ignoreCase = true) == false) {
            return items
        }
        val word = engine.capitalise(foreign.word, contextFor(typed))
        val chip = SuggestionController.DisplayItem(
            text = word, kind = SuggestionController.Kind.SECOND_LANGUAGE, word = word, languageLabel = foreign.language.code.uppercase()
        )
        val folding = diacriticFoldingFor(activeLanguage)
        val shown = SecondLanguageChip.insert(items, chip, config.maxSuggestions) { folding.fold(it.lowercase()) }
        if (shown !== items) {
            maybeArmSecondLanguageTip(foreign.language)
        }
        return shown
    }
    
    /** D-682: reads the chip words of [language] in the background. Until then its words have no chip. */
    private fun loadEmojiChipWords(language: Language) {
        if (language in emojiChipWords || emojiSearchExecutor.isShutdown) {
            return
        }
        emojiChipWords[language] = null
        val installed = stores
        emojiSearchExecutor.execute {
            val words = EmojiKeywordLoader.loadChipWords(this, language)
            // Built here, as it takes a moment.
            emojiTones
            handler.post {
                // A language pack that changed meanwhile has cleared the words; they are read anew with the next word.
                if (stores === installed) {
                    emojiChipWords[language] = words
                    diag("AdaptKeySuggest") { "emojiChips: language=$language words=${words?.size}" }
                }
            }
        }
    }
    
    /**
     * D-682: the emoji for the word at the caret, in the skin tone chosen in the panel: the word being typed or glided, or a finished one
     * with a single space behind it. Not beside a pending correction, as the typed word is not the one that will stand there.
     */
    private fun emojiAtCaret(): String? {
        val words = emojiChipWords[activeLanguage] ?: return null
        val typed = glidePendingCommit?.word ?: composing.toString()
        val base = if (typed.isEmpty()) {
            if (!selectionCollapsed) {
                return null
            }
            currentInputConnection?.getTextBeforeCursor(EMOJI_WORD_LOOKBACK, 0)?.let(words::emojiBehind)
        } else if (composingCursor != composing.length || controller.pendingAutocorrect?.equals(typed, ignoreCase = true) == false) {
            null
        } else {
            words.emojiFor(typed)
        }
        return base?.let { emojiTones.inTone(it, emojiTone) }
    }
    
    /**
     * D-682: a Backspace after an emoji chip has replaced a word.
     *
     * @param ic the current input connection
     * @param replacement the replaced word
     *
     * @return whether the Backspace is done; otherwise it goes its ordinary way
     */
    private fun undoEmojiReplacement(ic: InputConnection, replacement: EmojiReplacement): Boolean {
        val now = SystemClock.uptimeMillis()
        val isSecondTap = now - lastBackspaceTime <= settings.doubleTapDelayMs
        lastBackspaceTime = now
        val text = ic.getTextBeforeCursor(replacement.lookback, 0)?.toString().orEmpty()
        val emojiLength = if (replacement.isEmojiDeleted) 0 else replacement.emoji.length
        when (replacement.step(text, settings.doubleTapBackspaceUndo, isSecondTap)) {
            EmojiReplacement.Step.RESTORE -> {
                emojiReplacement = null
                ic.deleteSurroundingText(emojiLength, 0)
                ic.commitText(replacement.word, 1)
                clearSuggestions()
            }
            EmojiReplacement.Step.DELETE_EMOJI -> {
                emojiReplacement = replacement.copy(isEmojiDeleted = true)
                ic.deleteSurroundingText(emojiLength, 0)
            }
            EmojiReplacement.Step.ORDINARY -> return false
            EmojiReplacement.Step.OVER -> {
                emojiReplacement = null
                return false
            }
        }
        return true
    }
    
    /** D-682: puts the emoji for the word at the caret into [items]. */
    private fun withEmojiChip(items: List<SuggestionController.DisplayItem>): List<SuggestionController.DisplayItem> {
        if (!config.showEmojiChips || isPasswordField || isVerbatimField || addressActive) {
            return items
        }
        loadEmojiChipWords(activeLanguage)
        val emoji = emojiAtCaret() ?: return items
        maybeArmEmojiChipTip()
        val chip = SuggestionController.DisplayItem(text = emoji, kind = SuggestionController.Kind.EMOJI_CHIP, word = emoji)
        return EmojiChipPlacement.insert(items, chip, config.maxSuggestions)
    }
    
    /** D-684: the language the bar may offer one word of; null if the word already goes to that language's dictionary. */
    private fun secondLanguageFor(choice: DictChoice): Language? {
        if (settings.foreignWordLevel != ForeignWordLevel.SUGGEST) {
            return null
        }
        return SecondLanguage.of(settings.secondLanguage, providers.keys, activeLanguage)?.takeIf { it != choice.language }
    }
    
    /**
     * Takes the token's [PipelineSnapshot]. Call right after [selectActiveDictionary] returned [choice],
     * so the active provider/store/token repair are the ones for that choice.
     */
    private fun pipelineSnapshot(choice: DictChoice): PipelineSnapshot {
        return PipelineSnapshot(
            tokenLanguage = choice.language,
            activeLanguage = activeLanguage,
            contextSuppressesAutocorrect = choice.suppressAutocorrect,
            provider = provider,
            store = dictionaryStore,
            tokenRepair = tokenRepair,
            providers = providers,
            stores = stores,
            previousWord = previousWord,
            previousPreviousWord = previousPreviousWord,
            autocorrectEnabled = settings.autocorrectEnabled,
            autoSplitMode = settings.autoSplitMode,
            autoCapitalisation = settings.autoCapitalisation,
            spaceAmbiguousIndices = spaceAmbiguousIndices(),
            bundledOnly = incognitoEffective,
            tapAlternatives = tapAlternatives(),
            textBefore = tokenContextBefore,
            foreignWords = settings.foreignWordLevel,
            secondLanguage = secondLanguageFor(choice)
        )
    }
    
    /** D-687: the word being typed with the next-best key for each tap, see [PipelineSnapshot.tapAlternatives]. */
    private fun tapAlternatives(): Map<String, Double> {
        val model = offsetModel
        val keys = keyboardView?.charResolveCandidates()
        if (model == null || keys == null || !LanguageRulesRegistry.rulesFor(activeLanguage).correctsForeignNearMisses()) {
            return emptyMap()
        }
        return RawCoordinateCorrection.respellings(composing.toString(), composingTaps, keys, model).associate { it.word.lowercase() to it.gap }
    }
    
    /**
     * Starts computing the commit decision for [input] on [commitPlanExecutor], unless one for the same
     * key is already held; a request for a different key cancels the older one. [finalizeAndCommit] uses
     * it when its own key and the store generation still match.
     */
    private fun requestCommitPlan(input: String, snapshot: PipelineSnapshot, barrier: Future<*>?) {
        if (composingCaseLocked || '_' in input || !snapshot.stores.values.all { it.isThreadSafe }) {
            return
        }
        val key = snapshot.planKey(input, revertConfirmed = false)
        // A finished plan a commit would reject (a store write landed since, or it is too old) is redone.
        if (commitPlanSlot.holds(key) { isPlanUsable(it, snapshot) }) {
            return
        }
        val task = commitPlanSlot.request(key) { isCancelled ->
            awaitQuietly(barrier)
            CommitPlanner.plan(snapshot, input, SystemClock::uptimeMillis, isCancelled)
        }
        commitPlanExecutor.execute(task)
        commitPlanExecutor.execute {
            val plan = runCatching { task.get() }.getOrNull()
            val correction = plan?.bestCorrection ?: CommitPlanner.nearMissCandidate(plan?.nearMiss)
            // As long as the letters are the beginning of a known word, the word is probably unfinished. D-687: a foreign word is a
            // whole word itself, only very short ones are too often the beginning of another.
            if (correction != null && if (correction.nearMiss != null) input.length >= MIN_NEAR_MISS_QUESTION_LENGTH else snapshot.store.unigramsByPrefix(input, 1).isEmpty()) {
                handler.post { askBrake(input, correction) }
            }
        }
    }
    
    /**
     * @return whether [plan] still decides exactly as the synchronous chain would now: it read the store
     *         generation [snapshot] sees and is recent enough for the learned-word recency boosts
     */
    private fun isPlanUsable(plan: CommitPlan, snapshot: PipelineSnapshot): Boolean {
        return plan.generation == snapshot.storeGeneration() &&
            SystemClock.uptimeMillis() - plan.computedAt <= COMMIT_PLAN_MAX_AGE_MS
    }
    
    /** Waits for [future] on a background thread; its outcome is irrelevant, only its completion. */
    private fun awaitQuietly(future: Future<*>?) {
        future?.let { runCatching { it.get() } }
    }
    
    /**
     * D-211/D-215: the actual deferred-pass search, dispatched only once [expensiveSuggestionRunnable]
     * fires (i.e. [input] has been stable for [EXPENSIVE_SUGGESTION_DELAY_MS]) - runs entirely on
     * [expensiveSuggestionExecutor], never the main thread. A superseded call bails before touching the
     * database, or partway through its own candidate scan (see [DictionarySuggestionProvider]'s own KDoc
     * on `isCancelled`); the result is applied via one more [refreshSuggestions] call, re-entering on the
     * main thread through `handler.post`, only if [expensiveSuggestionSeq] and the composing text are both
     * still exactly what they were when this was dispatched.
     * 
     * D-218: also runs [pendingCorrectionCandidate] here now, alongside `suggestionsFor` - the same
     * background executor, the same staleness guard, and the same single `refreshSuggestions` call applies
     * both results together, rather than a second independent dispatch that would recompute `activeLanguage`
     * a second time for no reason. The whole pipeline (provider, stores, active language) is read once
     * here, on the main thread, as a [PipelineSnapshot] - the live fields are reassigned on every key.
     * 
     * @param input the composing token this search is for
     * @param previous the preceding word for n-gram context, or null at a fresh start
     * @param previousPrevious D-366: the word before that, threaded through so the provider's own ranking
     *        can elevate a genuine personal trigram match - read on the main thread here, before the
     *        executor lambda starts, exactly like [previous] itself
     */
    private fun dispatchExpensiveSuggestionSearch(input: String, previous: String?, previousPrevious: String?) {
        val seq = expensiveSuggestionSeq.get()
        // Reused only while the live pipeline is still the one it captured (no installStores, language or
        // A-03 routing change since the hot dispatch).
        val snapshot = lastPipelineSnapshot?.takeIf {
            lastPipelineInput == input && it.previousWord == previous && it.previousPreviousWord == previousPrevious &&
                it.provider === provider && it.store === dictionaryStore && it.tokenRepair === tokenRepair &&
                it.providers === providers && it.stores === stores && it.activeLanguage == activeLanguage &&
                // D-669: a mid-field toggle re-derived the mode - the reused snapshot must not carry
                // the old bundled-only answer into the new mode's bar (or vice versa).
                it.bundledOnly == incognitoEffective && it.foreignWords == settings.foreignWordLevel
        } ?: pipelineSnapshot(selectActiveDictionary("$tokenContextBefore$input"))
        val barrier = dictionaryWriter.barrier()
        // Usually already held from the hot pass; covers a token no hot pass ran for.
        requestCommitPlan(input, snapshot, barrier)
        expensiveSuggestionExecutor.execute {
            if (seq != expensiveSuggestionSeq.get()) {
                return@execute
            }
            awaitQuietly(barrier)
            val provider = snapshot.provider
            val expanded = provider.suggestionsFor(
                input, previous, previousPrevious, includeExpensiveFallbacks = true, bundledOnly = snapshot.bundledOnly
            ) {
                seq != expensiveSuggestionSeq.get()
            }
            // The bootstrap store is not thread-safe: its chips are built on the main thread, as before.
            val ambiguousCasing = if (snapshot.store.isThreadSafe) {
                ambiguousCasingChips(input, expanded, snapshot.store)
            } else {
                null
            }
            val foreign = foreignSuggestion(input, snapshot, includeSlips = true) { seq != expensiveSuggestionSeq.get() }
            val pendingCandidate = pendingCorrectionCandidate(input, previous, snapshot)
            // D-452-followup: computed here, on this same background executor, rather than left for
            // refreshSuggestions()'s own extras block to call synchronously on the main thread (twice, per
            // its own prior form) - see [precomputedHasObviousCandidate]'s own KDoc for the device-confirmed
            // cost this removes.
            val hasObviousCandidate = provider.hasObviousCandidate(input, previous, previousPrevious)
            handler.post {
                if (seq == expensiveSuggestionSeq.get() && composing.toString() == input) {
                    // D-346: the deferred search's result is about to be applied - the loading placeholder
                    // (if shown) will be replaced by the real results (or an empty bar) in refreshSuggestions.
                    expensiveSuggestionPending = false
                    foreignSuggestion = foreign
                    pendingCandidate?.let { askBrake(input, it) }
                    refreshSuggestions(
                        includeExpensiveFallbacks = true,
                        precomputedExpensiveCandidates = expanded,
                        precomputedAmbiguousCasing = ambiguousCasing,
                        precomputedPendingCandidate = pendingCandidate?.takeUnless { it.isOffer }?.word,
                        precomputedHasObviousCandidate = hasObviousCandidate
                    )
                }
            }
        }
    }
    
    /**
     * D-218: the raw (not yet capitalised) impending-autocorrect/diacritic-restoration replacement for
     * [input] - the whole-word search half of [refreshSuggestions]'s own `pending` preview, split out so
     * [dispatchExpensiveSuggestionSearch] can run it on the background executor exactly like it already does
     * for [SuggestionProvider.suggestionsFor]. Capitalisation is deliberately not applied here - it reads
     * [capsMode]/[tokenSentenceStart]/[tokenAfterHyphen]/[fieldMandateOverridden] (see [contextFor]), all
     * mutable main-thread fields, so it stays a main-thread step applied once the result is back, exactly
     * like [composingPreviewRunnable]'s own split result.
     * 
     * @param input the composing token to search a replacement for
     * @param previousWord the preceding word for n-gram tie-breaking, or null at a fresh start
     * @param snapshot the token's pipeline, taken on the main thread (providers, store, active language)
     * @return the replacement word in its own canonical case, or null when none applies; D-687: one that is only an offer
     *         ([Correction.isOffer]) must not be announced
     */
    private fun pendingCorrectionCandidate(input: String, previousWord: String?, snapshot: PipelineSnapshot): Correction? {
        val language = snapshot.activeLanguage
        // D-204: mirrors finalizeAndCommit()'s own diacriticWord-first precedence - diacriticRestoration has
        // no confidence gate at all (D-114), while autocorrectFor()/bestCorrection() always applies one
        // (D-353), so a rare-but-exact diacritic match (e.g. "Grüße", frequency 18) must be consulted
        // separately rather than assumed to already be covered by the cost-0 case below.
        val diacriticCandidate = if (language == Language.GERMAN) {
            snapshot.providers.getValue(Language.GERMAN)
                .diacriticRestoration(input, previousWord, snapshot.bundledOnly)
        } else {
            null
        }
        // D-106 stage 2: never pend a silent replacement for a word already known in another consulted
        // language (mandatory English + every G-01-cycle language) - the active language's own completions
        // are still shown as usual, only the impending-autocorrect chip is suppressed.
        if (diacriticCandidate != null) {
            return Correction(diacriticCandidate, highConfidence = true)
        }
        val knownElsewhere = CommitPlanner.knownElsewhere(input, snapshot.store, snapshot.providers, language, snapshot.foreignWords)
        return if (knownElsewhere) {
            CommitPlanner.nearMissCandidate(CommitPlanner.nearMiss(snapshot, input))
        } else {
            snapshot.provider.bestCorrectionFor(input, previousWord, snapshot.bundledOnly)
        }
    }
    
    /**
     * D-122: while the user is actively re-editing an existing word mid-word ([isEditingMidWord] - a much
     * stronger "please fix this word" signal than ordinary forward typing), offers a would-be split at an
     * unresolved space-row connector even without [TokenRepair.trySplit]'s usual
     * bigram-co-occurrence requirement (relaxing that gate for *ordinary* typing would reopen the exact
     * "any two known fragments get cut apart" false-positive problem §45 fixed - restricting it to this
     * deliberate re-edit moment is what makes it safe). Suggestion-only, exactly like D-116's compound
     * recognition - never silently applied, only ever offered, with a deliberately maximal score so it
     * sorts first ("noticeably higher priority", as requested). Already capitalised as it would actually
     * commit (mirroring [applySplit]'s own two calls), matched by [onSuggestionClicked]'s own tap handling
     * for such a candidate.
     * 
     * @param input the composing token
     * @return the split suggestion, pre-capitalised as `"$left $right"`, or null when none applies
     */
    private fun midWordConnectorSplitSuggestion(input: String): Suggestion? {
        if (currentInputConnection?.let { isEditingMidWord(it) } != true) {
            return null
        }
        val split = tokenRepair.splitAtUnresolvedConnector(input, previousWord) ?: return null
        // D-268: see applySplit()'s own note - resolvedLeft/resolvedRight carry the umlaut/ß-restored
        // spelling, matching exactly what applySplit()/applyMidWordSplitSuggestion() actually commit on tap.
        // D-420: contextFor(input), not contextFor(split.resolvedLeft) - see applySplit()'s own note.
        val left = capitalisation.capitalise(split.resolvedLeft, contextFor(input))
        val right = capitalisation.capitalise(split.resolvedRight, followingPartContext())
        return Suggestion("$left $right", MAX_PRIORITY_SUGGESTION_SCORE)
    }
    
    /**
     * [showSuggestions] then [scheduleResort], rendering once instead of twice when the re-sort is
     * immediate (S-04 at 0 ms): the first render would be replaced within the same frame.
     */
    private fun showSuggestionsAndScheduleResort() {
        if (config.reSortDelayMs == 0L) {
            handler.removeCallbacks(resortRunnable)
            controller.resort()
            showSuggestions()
        } else {
            showSuggestions()
            scheduleResort()
        }
    }
    
    private fun scheduleResort() {
        handler.removeCallbacks(resortRunnable)
        // S-04: 0 ms means immediate re-sorting; otherwise re-sort after the configured input pause.
        if (config.reSortDelayMs == 0L) {
            controller.resort()
            showSuggestions()
        } else {
            handler.postDelayed(resortRunnable, config.reSortDelayMs)
        }
    }
    
    /**
     * D-559/D-560/D-561: the one arming seam for the autocorrect feature tip, called from
     * [finalizeAndCommit]'s four silent-correction sites (the replacement chain, the A-05 split, the
     * A-06 merge, the D-391 fusion) - always AFTER the commit itself has run, so the commit's own
     * [noteWordCommitted] tick can never count toward the tip armed here (D-563 needs no skip flag
     * for exactly that reason). Whether the trigger may arm at all is re-read from the store at this
     * moment, never cached: only the install's FIRST still-unannounced correction shows the tip
     * (the user's explicit requirement), and the feature-overview page's reset must take effect
     * without any restart.
     *
     * @param typed exactly what the user typed
     * @param committed what the app silently put in its place (as it actually landed where knowable;
     *        the split's resolved halves and the merge/fusion's raw reconstruction stand in where the
     *        §6 casing is applied inside the apply* helpers) - the chip shows this real pair, per the
     *        Nutzer-Call of 2026-11-18 ("mit echtem Beispiel")
     */
    private fun maybeArmAutocorrectTip(typed: String, committed: String) {
        maybeArmFeatureTip(
            FeatureTipId.AUTOCORRECT,
            getString(R.string.d559_tip_autocorrect_chip, typed, committed)
        )
    }
    
    /**
     * D-619: the clipboard-chips tip, armed the first time [showClipboardChipIfAvailable] actually
     * pushes the chips. Deliberately armed at the SHOWING (Nutzer-Call 2026-12-04, §4 call 1): the
     * tap might never happen, the showing always does - and the takeover lands on the next ordinary
     * refresh, never over the chip moment itself (the clipboard chips push directly past the tip
     * injector, so the user first SEES the feature, then gets it explained).
     */
    private fun maybeArmClipboardTip() {
        maybeArmFeatureTip(FeatureTipId.CLIPBOARD_CHIPS, getString(R.string.d619_tip_clipboard_chip))
    }
    
    /**
     * D-620: the emoji-search tip, armed at the first RESULT commit (Nutzer-Call §4 call 2: the
     * proof of value, not merely entering the capture mode). The commit and the way back to the
     * ordinary pipeline have both already run when this fires.
     */
    private fun maybeArmEmojiSearchTip() {
        maybeArmFeatureTip(FeatureTipId.EMOJI_SEARCH, getString(R.string.d620_tip_emoji_search_chip))
    }
    
    /**
     * D-621: the next-word tip, armed at the first prediction acceptance (a [SuggestionController.
     * Kind.NORMAL] tap with empty composing - the discriminator is captured BEFORE
     * clearComposing(), the arming runs AFTER the commit's own [noteWordCommitted] tick, so the
     * accepting commit never counts toward the fresh tip).
     */
    private fun maybeArmNextWordTip() {
        maybeArmFeatureTip(FeatureTipId.NEXTWORD_ACCEPT, getString(R.string.d621_tip_nextword_chip))
    }
    
    /**
     * D-622: the language-promotion tip, armed at the first D-130 sustained-language promotion,
     * beside the existing toast (Nutzer-Call §4 call 3: toast = immediate feedback, tip =
     * explanation). There is no commit in that function, so no tick interplay at all; the chip
     * text carries the promoted language's label and teaches the G-01 space swipe.
     */
    private fun maybeArmLanguagePromotionTip() {
        maybeArmFeatureTip(
            FeatureTipId.LANGUAGE_PROMOTION,
            getString(R.string.d622_tip_language_chip, languageLabel(activeLanguage))
        )
    }
    
    /**
     * D-623: the glide tip, armed at the first successfully resolved stroke - the "mein Wisch hat
     * funktioniert" moment, whatever path later commits the word (delimiter via finalizeAndCommit
     * or the GLIDE_CANDIDATE tap). Never reachable without the glide opt-in.
     */
    private fun maybeArmGlideTip(word: String) {
        maybeArmFeatureTip(FeatureTipId.GLIDE, getString(R.string.d623_tip_glide_chip, word))
    }
    
    /** D-684: the tip for the second language, armed when its first chip is shown; it appears with the next refresh. */
    private fun maybeArmSecondLanguageTip(language: Language) {
        maybeArmFeatureTip(FeatureTipId.SECOND_LANGUAGE, getString(R.string.d684_tip_second_language_chip, languageLabel(language)))
    }
    
    /** D-682: the tip for the emoji chips, armed when the first one is shown; it appears with the next refresh. */
    private fun maybeArmEmojiChipTip() {
        maybeArmFeatureTip(FeatureTipId.EMOJI_CHIP, getString(R.string.d682_tip_emoji_chip))
    }
    
    /** D-624 / D-694: the mini-LLM tip, armed when it changes a word in the bar for the first time. It explains the amber letters. */
    private fun maybeArmLlmTip() {
        maybeArmFeatureTip(FeatureTipId.TIER3_REFINE, getString(R.string.d641_tip_tier3_nextword_chip))
    }
    
    /**
     * D-632: the instant alt-popup tip, armed at the first swipe-opened period/comma popup - both of
     * the view's swipe-open sites report through [de.froehlichmedia.adaptkey.keyboard.
     * AdaptKeyboardView.OnAltSwipeListener] (the mid-stroke open and the fast-flick release commit are
     * the same gesture opening the same popup). Armed at the OPENING, never at the commit: the popup
     * moment belongs to the finger, and the takeover lands on the next ordinary refresh (the D-619
     * shape), so the freshly discovered gesture is never covered by its own explanation.
     */
    private fun maybeArmAltSwipeTip() {
        maybeArmFeatureTip(FeatureTipId.ALT_SWIPE, getString(R.string.d632_tip_alt_swipe_chip))
    }
    
    /**
     * D-642: the space-update-shortcut tip, armed at the space-bar update marker's first VISIBLE
     * switch-on - the trigger is the visible marker event (the frame the user actually sees the
     * marker's fill), never the catalog's mere knowledge of a pending update. [updateSpaceLabel] calls
     * this right after its marker push, in the same refresh, gated behind [SpaceUpdateMarker.visible]
     * fed with the very values just pushed: exactly the condition the view's draw evaluates, so the
     * arming moment is the genuine visible transition. It hangs on the value recomputation, never on
     * a rebuild side effect - PR 30's equality guards can skip redundant rebuilds and invalidations,
     * never this fresh check. The D-334-suppressed case never reaches here (the predicate is false
     * there by construction, so no arming in the suppressed branch). Existing installs arm at their
     * NEXT pending-update display - documented intent, no retroactive arming; a discarded arming
     * (another tip active) leaves the store flag unwritten, and the next marker-visible refresh
     * tries again (self-healing from the arming semantics, D-561's write-at-arming-time).
     */
    private fun maybeArmSpaceUpdateTip(markerVisible: Boolean) {
        if (!markerVisible) {
            return
        }
        maybeArmFeatureTip(FeatureTipId.SPACE_UPDATE_SHORTCUT, getString(R.string.d642_tip_space_update_chip))
    }
    
    /**
     * D-647: the case-change tip, armed after the first completed retroactive double-shift case
     * change - the flip's text rewrite and its D-646 learning migration have both run when this
     * fires, and the takeover lands on the next ordinary refresh, never over the action moment
     * itself (the D-619 discipline). The chip explains the trick in full: repeated flips cycle the
     * case, suggestions and learnings follow the text (Nutzer-Call 2026-12-10 on the wording).
     */
    private fun maybeArmCaseChangeTip() {
        maybeArmFeatureTip(FeatureTipId.CASE_CHANGE, getString(R.string.d647_tip_case_change_chip))
    }
    
    /**
     * D-647: the reclaim-case tip, armed at the first successful retroactive reclaim - a committed
     * word pulled back into composing, whatever path performed it (the manual Reclaim chip, the
     * reactive caret-move reclaim, the backspace reclaims; every successful
     * [reclaimWordAtCaret] call). Armed AFTER the reclaim's own [refreshSuggestions], so the tip
     * never covers the reclaim's own fresh suggestions (the D-619 shape).
     *
     * The Nutzer-Vorgabe suppression runs first: once the case change has been demonstrated
     * directly (the D-647 CASE_CHANGE tip fired), the demonstration replaces the lesson and this
     * tip never arms ([DoubleShiftTipPolicy] over the fresh store-flag read - never cached, so the
     * feature-overview reset keeps working without a restart).
     */
    private fun maybeArmReclaimCaseTip() {
        if (!DoubleShiftTipPolicy.mayArmReclaimTip(FeatureTipStore.isShown(this, FeatureTipId.CASE_CHANGE))) {
            return
        }
        maybeArmFeatureTip(FeatureTipId.RECLAIM_CASE, getString(R.string.d647_tip_reclaim_case_chip))
    }
    
    /**
     * D-670: records that a space was just written into the document by one of the app's own commit
     * paths - the "first space" of the double-space → period gesture. Called from the ordinary Space
     * branch and from the chip/glide acceptance paths that commit a suggestionTrailingSpace; the
     * window it opens is `settings.doubleTapDelayMs` (G-05's shared slider), and every break site
     * listed on [lastSpaceWriteTime]'s own KDoc zeroes it.
     */
    private fun noteSpaceWritten() {
        lastSpaceWriteTime = SystemClock.uptimeMillis()
    }

    /**
     * D-560/D-561: the shared arming seam behind every [maybeArm*Tip] helper - store check fresh
     * at the trigger moment (the overview page's reset works without a restart), one-active rule
     * via [FeatureTips.arm], and the persistence write exactly at arming (the first display,
     * never at dismissal - D-561's "Schreibzeitpunkt" reasoning).
     *
     * @return whether the tip was armed (and therefore just persisted as shown)
     */
    private fun maybeArmFeatureTip(id: FeatureTipId, chipText: String): Boolean {
        if (FeatureTipStore.isShown(this, id)) {
            return false
        }
        if (!featureTips.arm(id, chipText)) {
            return false
        }
        FeatureTipStore.markShown(this, id)
        diag("AdaptKeySuggest", "featureTip armed: $id")
        return true
    }
    
    /**
     * D-626/D-725: the chip text resource for a queued tip - the ids only ever reach
     * this mapping through [GestureTipQueue.onWordCommitted]'s returns, so the `else` arm is a
     * programming-error guard, never a runtime path.
     */
    private fun queuedTipChipRes(id: FeatureTipId): Int = when (id) {
        FeatureTipId.LLM_PROMOTION ->
            if (ProofreadLanguages.isSupported(this, activeLanguage)) R.string.d725_tip_proofread else R.string.d725_tip_typing
        FeatureTipId.GESTURE_PAGE_SWIPE -> R.string.d626_tip_gesture_page_swipe
        FeatureTipId.GESTURE_WORD_DELETE -> R.string.d626_tip_gesture_word_delete
        FeatureTipId.GESTURE_CURSOR_CONTROL -> R.string.d626_tip_gesture_cursor_control
        FeatureTipId.GESTURE_LANGUAGE_SWIPE -> R.string.d626_tip_gesture_language_swipe
        FeatureTipId.GESTURE_DISMISS -> R.string.d626_tip_gesture_dismiss
        else -> error("not a queued tip: $id")
    }
    
    /**
     * D-562: the takeover chip for an active tip - built directly against the bar (the etablierte
     * "built outside SuggestionController" shape of LEARNED/CREDENTIAL/LOADING), [SuggestionController.
     * Kind.FEATURE_TIP] is purely informational and its [DisplayItem.word] deliberately empty: a tap
     * dismisses, it never commits anything.
     */
    private fun featureTipChip(tip: ActiveTip): SuggestionController.DisplayItem {
        return SuggestionController.DisplayItem(
            text = tip.chipText,
            kind = SuggestionController.Kind.FEATURE_TIP,
            word = ""
        )
    }
    
    private fun showSuggestions() {
        // D-401-followup: the same gate refreshSuggestions() has, repeated here as the actual rendering
        // choke point - resortRunnable (S-04's deferred re-sort, scheduled *before* the gesture armed) calls
        // straight into this function without going through refreshSuggestions() at all, so a resort left
        // over from typing right before the long-press was overwriting the gesture's own hint/checkmark chip
        // once its own delay elapsed mid-gesture (confirmed device-reported: "der Häkchen Button wird nur
        // ganz am Anfang... angezeigt"). showCursorControlHint() itself never reaches this function - it
        // pushes directly via setSuggestionBarItems() - so this gate cannot suppress the gesture's own bar
        // content, only every other, now-stale caller.
        if (cursorControlSessionActive) {
            return
        }
        // D-516/G-09: the same rendering choke-point gate for an active glide stroke - the bar belongs
        // to the stroke's pinned candidate while it lives. applyGlidePreview() pushes directly via
        // setSuggestionBarItems(), so this gate cannot suppress the stroke's own bar content; only the
        // stale callers are held off. finishGlideSession()/discardGlidePreview() restore the ordinary
        // pipeline afterwards.
        if (glideSessionActive) {
            return
        }
        // D-676: the actions on the clipboard history the user has just asked for, ahead even of the tip that explains them.
        pendingClipAction?.let { action ->
            val chips = clipActionChips(action)
            if (chips.isNotEmpty()) {
                setSuggestionBarItems(chips)
                suggestionBar?.visibility = View.VISIBLE
                return
            }
            pendingClipAction = null
        }
        // D-562: the feature-tip takeover - while a tip is active, it IS the bar's content (the
        // Nutzer-Call of 2026-11-18: takeover, not a pinned chip), re-asserted on every ordinary
        // refresh so no keystroke can push it off. Everything dedicated keeps its precedence for
        // free: cursor-control/glide never reach this point (the two gates above), the blacklist
        // takeover replaces the whole push at setSuggestionBarItems' own choke point, and the direct
        // pushers (clipboard/credential/emoji-search/glide candidate) simply run past the tip while
        // they live - the tip is back on the next ordinary refresh as long as its budget runs.
        // The one deliberate yield: the S-06 verbatim "keep as typed" chip (showsVerbatimChip - the
        // D-618 setting-off case is deliberately NOT a yield: there is no escape hatch to protect,
        // the user chose "never ask", so the tip takes over as D-618's own Progress entry expects).
        // The tip stays armed; only this one word shows ordinary content.
        val featureTip = featureTips.active
        if (featureTip != null && !controller.showsVerbatimChip) {
            setSuggestionBarItems(listOf(featureTipChip(featureTip)))
            suggestionBar?.visibility = View.VISIBLE
            return
        }
        // D-666: the favorites-delete confirmation's own takeover - while armed, it IS the bar's
        // content, re-asserted on every ordinary render (the same echo-render protection the
        // time-completion chips needed: a bare push survives less than a beat). The discards live
        // elsewhere (the panel's tab switches, the panel closing, a field change), so this branch
        // is only ever reachable while the panel shows; the tap resolves it in
        // onSuggestionClicked's own branch.
        pendingFavoriteDelete?.let { emoji ->
            setSuggestionBarItems(listOf(favoriteDeleteChip(emoji)))
            suggestionBar?.visibility = View.VISIBLE
            return
        }
        // D-700: as long as an address is typed, the bar belongs to it, whatever renders in between.
        if (addressActive && showAddressSuggestions()) {
            return
        }
        // D-657: the digit-run state's own takeover - while time-completion chips are live, they ARE
        // the bar's content, re-asserted on every ordinary render. This is the whole point of the
        // field: a digit commit's own echo renders (the D-123 reclaim/shift-arm renders on the commit's
        // onUpdateSelection, and the debounced reclaim render ~100 ms later) rebuild the bar from
        // controller state, which the chips deliberately do not live in - without this re-assertion a
        // bare setSuggestionBarItems push survives less than a beat (the first device round's finding).
        // Precedence: the cursor-control/glide gates above and the feature-tip takeover keep theirs;
        // the blacklist/caps-confirm takeovers replace the whole push at setSuggestionBarItems' own
        // choke point as usual. A tap is still guarded by its own fresh lookback re-derivation, so a
        // stale render can never commit a chip the current document no longer matches.
        //
        // The re-assertion is a full SYNC against the live document, not a blind or drop-only replay
        // (the second and third device-round findings): every render re-derives the match from the
        // document - the exact same pure call the gate ran. An identical chip set re-asserts as is; a
        // DIFFERENT valid run adopts the fresh chips - the gate only re-fires on digit commits, so a
        // Backspace shortening "1536" to the equally valid "153" (-> "1:53 Uhr") would otherwise leave
        // the bar empty until the next digit keystroke (the third finding: stale chip gone, but no new
        // chip); no run at all drops the state and falls through to the ordinary pipeline, which renders
        // the bar the position actually deserves. This also covers the caret-moved-elsewhere staleness
        // (the chips follow or leave with the caret's own lookback) and the G-02 word-delete swipe.
        // D-674: the calculator chip's takeover re-assertion, the D-657 shape: every render
        // re-derives the anchor from the live document - whitespace typed behind the "=" and
        // whitespace-only backspaces keep the chip alive (the label re-renders with the live
        // whitespace run), while a non-whitespace keystroke, a backspace past the "=", a caret
        // move away or a field change kills it. A dead chip falls through to the ordinary
        // pipeline; the tap has its own fresh re-derivation, so a stale render can never commit.
        calcEvalChip?.let { chip ->
            val ic = currentInputConnection
            val anchor = if (ic == null || isVerbatimField || isPasswordField) {
                null
            } else {
                ic.getTextBeforeCursor(MathTerm.LOOKBACK, 0)?.toString()?.let { MathTerm.anchor(it, chip.term) }
            }
            if (anchor == null) {
                calcEvalChip = null
            } else {
                renderCalcEvalChip(chip, anchor)
                return
            }
        }
        timeCompletionItems?.let { items ->
            val ic = currentInputConnection
            val fresh = if (ic == null || isVerbatimField || isPasswordField) {
                null
            } else {
                ic.getTextBeforeCursor(TIME_LOOKBACK, 0)?.let {
                    TimeCompletion.completionFor(it, LanguageRulesRegistry.rulesFor(activeLanguage).timeSuggestionWord())
                }
            }
            if (fresh == null) {
                timeCompletionItems = null
            } else {
                var rendered = items
                if (fresh.chips.map { it.text } != items.map { it.word }) {
                    val adopted = fresh.chips.map { chip ->
                        SuggestionController.DisplayItem(
                            text = chip.text,
                            kind = if (chip.bare) {
                                SuggestionController.Kind.TIME_COMPLETION_BARE
                            } else {
                                SuggestionController.Kind.TIME_COMPLETION
                            },
                            word = chip.text
                        )
                    }
                    timeCompletionItems = adopted
                    rendered = adopted
                }
                setSuggestionBarItems(rendered)
                suggestionBar?.visibility = View.VISIBLE
                return
            }
        }
        // D-452 (temporary diagnostic): total wall time for this function - see refreshSuggestions()'s own
        // timing note right above it. Remove once D-452 is closed.
        val showSuggestionsStartedAt = SystemClock.uptimeMillis()
        // D-196: SuggestionController itself stays free of any capitalisation/Android dependency (its own
        // S-02/S-03 identity and dedup logic already relies on comparing raw canonical dictionary words, not
        // display text - capitalising earlier would break that), so every Kind.NORMAL entry's *display* text
        // is derived here, right before rendering, via the exact same capitalisation.capitalise(word,
        // contextFor(...)) call onSuggestionClicked() already uses to decide what actually gets committed on
        // a tap - the same formula, the same live `composing` state, so what is shown and what would commit
        // can no longer diverge. The already-capitalised S-06 pending-replacement item (also Kind.NORMAL,
        // D-111/D-112) is safely re-capitalised too: capitalise() is a pure function of (word, context), so
        // reapplying it to its own prior output yields the identical string back.
        //
        // D-440: this re-derivation must not run at all while composing is empty - the one case that is true
        // for is S-07's own next-word predictions (showNextWordPredictions() -> controller.update("", ...)),
        // never ordinary typing. capitalise()'s own rule 1 ("explicit user input is never changed") relies on
        // context.explicitFirstUpper faithfully reflecting what the user actually typed - meaningless with
        // nothing typed at all, so it silently falls through to the ordinary linguistic default instead
        // (lower-case for a genuinely ambiguous noun, isAmbiguousNoun -> false). That default is correct for
        // a freshly-typed token with nothing yet to go on, but next-word candidates are not that: `Suggestion.
        // word` already comes back correctly cased from DictionarySuggestionProvider/SqliteDictionaryStore's
        // own canonicalWordFor() (the learned/bundled entry's own real casing, e.g. "Grüße"/"Fröhlich") -
        // re-running it through capitalise() here silently discarded that and replaced it with the generic
        // ambiguous-noun default, confirmed via real device diagnostic logging (D-440) that canonicalWordFor()
        // itself was already returning the correct casing before this step overwrote it.
        val context = contextFor(composing.toString())
        // D-694 / D-648: mark the words the mini-LLM changed before the casing re-derivation - the copy below preserves the mark.
        val items = Tier3OriginMarking.marked(controller.displayed(), lastLlmCorrections + chosenCorrection()).map { item ->
            // D-503 (v1.2.86): a PINNED continuation is exempt from the mid-word re-derivation - the typed
            // prefix only selected the partner, it says nothing about its casing (D-440's own
            // "explicitFirstUpper is meaningless for a prediction" reasoning, extended to the pinned case).
            // item.word already carries the continuation's canonical casing from canonicalWordFor(), and
            // that is exactly what must show (and commit, see onSuggestionClicked's matching exemption):
            // "Liebe gr" must offer "Grüße", not the ambiguous-noun lower-case default the re-derivation
            // falls through to.
            if (item.kind == SuggestionController.Kind.NORMAL && !item.pinned && composing.isNotEmpty()) {
                item.copy(text = capitalisation.capitalise(item.word, context))
            } else {
                item
            }
        }
        // D-404-followup: appended, not pinned - explicit user decision that these may be crowded out by
        // more important ordinary suggestions once every slot is already taken, unlike every other special
        // chip in this function (which are either always shown or shown only in an otherwise-empty bar).
        // Already pre-cased (see ambiguousCasingChips()) - never routed through the NORMAL re-capitalisation
        // above, which would collapse both variants back to the same ambiguous-default-lowercase text.
        //
        // D-463: that appended shape is right for a next-word prediction's neighbours and wrong for the
        // prediction itself, so the two cases are split here on the same `composing.isEmpty()` discriminator
        // D-440 already uses directly above. A prediction can itself be the single best thing in the bar -
        // appending would demote it to last place - so its two casings replace it in place, at its own rank.
        //
        // D-546: the typing path turned out to have the identical defect, reported from the real device -
        // a learned differently-cased override ("Jetzt" over bundled "jetzt", D-264/D-439) makes the merged
        // entry §6-rule-5-ambiguous via entryOf's tag union, so while typing its own prefix the bar's single
        // best candidate was pulled from its ranked slot and its two casings appended behind every fuzzy
        // neighbour, where a full bar cut them entirely: "jetzt" komplett aus den Chips verdrängt. The
        // typing path now inserts the chips at their candidate's own ranked slot too (lower first, exactly
        // the user's own stated order - "jetzt" gewinnt, das große Jetzt dahinter); only a chip whose
        // candidate was never displayed (an exact-match alternate the S-02 filter removed as the typed
        // spelling itself) keeps the historical back-append shape, since it has no slot to take.
        val withAmbiguousCasing = if (composing.isEmpty()) {
            // D-603-followup (user call 2026-11-28, superseding D-463's "always offer both" answer):
            // the next-word window offers a candidate's own surface only. The expansion doubled every
            // §6-ambiguous prediction into two slots (the device's Der/der, In/in, Das/das pairs after
            // "wie" - learned NOUN-category entries over the bundled article rows) and, capped at C-03,
            // crowded the genuinely next-ranked candidates (geht's after "wie") out of the bar. The
            // commit outcome is unchanged: with an empty composing the NORMAL branch already capitalises
            // per §6 at tap time (D-440-followup), so "das" commits as "Das" at a sentence start exactly
            // like its removed dual chip did. The typing-time path below keeps both surfaces (D-404-
            // followup design, untouched).
            items
        } else {
            AmbiguousCasingPlacement.insertInPlace(items, pendingAmbiguousCasingChips, config.maxSuggestions)
        }
        // B-03/D-289: pinned ahead of everything else, the same "built outside SuggestionController, never
        // ranked against the ordinary candidates" shape CREDENTIAL/LEARNED already use - see
        // hyphenCompoundSuggestion()'s own KDoc for why a score-based approach could not reliably win here.
        // D-617: except when the ordinary list already surfaces the same word - the learned compound row
        // also reaches the prefix candidates, and the unconditional prepend produced the reported
        // duplicate ("Trogata-bitte" twice on one bar, the pin in front plus its own ordinary chip
        // behind). The pin exists to guarantee visibility when ranking would bury the compound; where
        // the bar already shows it at its own ranked slot, that slot is the guarantee.
        val compoundChip = hyphenCompoundSuggestion()
        val withCompound = if (compoundChip != null &&
            withAmbiguousCasing.none { it.word.equals(compoundChip.word, ignoreCase = true) }
        ) {
            listOf(compoundChip) + withAmbiguousCasing
        } else {
            withAmbiguousCasing
        }
        // D-346: when the bar would otherwise be empty and a deferred fuzzy/expensive search is still in
        // flight, show a "…" placeholder so the user knows the keyboard is still looking - replaced by the
        // real results (or an empty bar) once the deferred search completes (expensiveSuggestionPending is
        // cleared before the deferred refreshSuggestions re-enters, so this never shows alongside real
        // results, nor lingers after the search is done).
        // D-677: the text snippet comes first of all, as it is the only exact match the user has defined.
        val snippetChip = composingSnippet()?.let { SuggestionController.DisplayItem(it.chipLabel, SuggestionController.Kind.SNIPPET, "") }
        val withForeign = listOfNotNull(snippetChip) + withEmojiChip(withSecondLanguage(withCompound))
        val withLoading = if (withForeign.isEmpty() && expensiveSuggestionPending) {
            listOf(SuggestionController.DisplayItem(text = "…", kind = SuggestionController.Kind.LOADING, word = ""))
        } else {
            withForeign
        }
        // D-414-followup: migrated from the extra row's own dedicated button - a true visibility toggle
        // instead of an enabled/disabled one, and shown right where the reclaim would actually land instead
        // of requiring an extra swipe-up to reach it. Only ever shown when the bar would otherwise be empty
        // (never displaces a real suggestion/LOADING/COMPOUND chip) and reclaimPossible() is true - see that
        // function's own KDoc for why the two are structurally close to mutually exclusive already (an
        // ordinary commit leaves a delimiter, not a letter, touching the caret, so S-07's own next-word
        // predictions and this chip are almost never both live at once).
        val ic = currentInputConnection
        val withReclaim = if (withLoading.isEmpty() && ic != null && reclaimPossible(ic)) {
            listOf(SuggestionController.DisplayItem(text = "🧲", kind = SuggestionController.Kind.RECLAIM, word = ""))
        } else {
            withLoading
        }
        // D-457 (temporary diagnostic): see refreshSuggestions()'s own note.
        diag("AdaptKeySuggest") { "showSuggestions: items=${items.size} withAmbiguousCasing=${withAmbiguousCasing.size} withCompound=${withCompound.size} withLoading=${withLoading.size} withReclaim=${withReclaim.size} tookMs=${SystemClock.uptimeMillis() - showSuggestionsStartedAt} final=${withReclaim.map { it.text }}" }
        countChips(withReclaim)
        setSuggestionBarItems(withReclaim)
        // D-50: the bar stays visible even when empty, so its slot never collapses and the keyboard below
        // it never jumps.
        suggestionBar?.visibility = View.VISIBLE
    }
    
    /**
     * B-03/D-289: a previously-learned hyphen-compound (e.g. "Trogata-Team") matching the current composing
     * prefix, as a dedicated [SuggestionController.Kind.COMPOUND] chip - built directly rather than fed into
     * [SuggestionController] as a highly-scored [Suggestion], since the existing prefix-distance ranking
     * (D-272/D-192) discounts a candidate needing many more additional characters far too aggressively for a
     * plain frequency multiplier to reliably overcome (a multi-segment compound needs several times as many
     * extra characters as an ordinary same-prefix word, well past [DictionarySuggestionProvider]'s own
     * decay cap) - a design discussion concluded a dedicated, unranked slot is the robust shape instead,
     * mirroring how [SuggestionController.Kind.LEARNED]/[SuggestionController.Kind.CREDENTIAL] already bypass
     * ranking entirely.
     * 
     * @return the highest-frequency matching compound as a pinned chip, or null when composing is empty, the
     *         field is a login/URL field (matching every other §6/learning bypass in this file), or no
     *         compound matches the current prefix at all
     */
    private fun hyphenCompoundSuggestion(): SuggestionController.DisplayItem? {
        val input = composing.toString()
        if (input.isEmpty() || isVerbatimField) {
            return null
        }
        val compound = dictionaryStore.learnedHyphenCompoundsByPrefix(input, 1).firstOrNull() ?: return null
        return SuggestionController.DisplayItem(text = compound.word, kind = SuggestionController.Kind.COMPOUND, word = compound.word)
    }
    
    /**
     * D-404-followup: §6 rule 5 says a genuinely ambiguous noun ([CapitalisationEngine.isAmbiguousCasing],
     * e.g. "Weg"/"weg", `NOUN,OTHER`) gets no automatic casing correction - but the ordinary suggestion
     * pipeline still only ever shows *one* casing of it, since [CapitalisationEngine.capitalise] derives
     * purely from the live typing context at render time, never from a candidate's own already-cased
     * [Suggestion.word] - both would collapse to the identical (ambiguous-default-lowercase) text.
     * Confirmed directly with the user: both casings must be independently offered, since the app can never
     * know from context alone which one is actually meant.
     * 
     * - While [input] is only a genuine *prefix* of the ambiguous word (not yet an exact match): both
     *   casings are offered, so either can be picked while still typing.
     * - Once [input] exactly matches the ambiguous word (case-insensitively): only the *other* casing is
     *   offered - the one actually typed is never duplicated as its own suggestion (S-02), matching every
     *   other suggestion kind's "not the current input" rule, unconditionally (checked directly with the
     *   user - no exception for the autocorrect setting being off). D-463 re-confirmed this deliberately
     *   when the user asked for "always both": a chip for the spelling already on screen would only do what
     *   Space already does, and - since an ambiguous word is by definition never force-cased at commit
     *   (§6 rule 5, D-461) - simply typing on cannot corrupt the typed casing either, so nothing is lost by
     *   leaving that slot to a real alternative.
     * - While nothing is composing at all (a next-word prediction): handled by
     *   [expandAmbiguousCasingInPlace] instead of here, because a prediction must keep its own rank rather
     *   than be appended - see that function. The empty-[input] early return below is the boundary between
     *   the two, not a gap.
     * 
     * Scans [candidates] (this call's own already-fetched suggestion list) rather than issuing a separate
     * dictionary query - an ambiguous word only matters here if the ordinary search already considered it
     * relevant enough to surface, with no extra ranking logic of its own. D-546: the chips are placed at
     * their candidate's own ranked slot while typing ([AmbiguousCasingPlacement.insertInPlace], superseding
     * D-404-followup's append-at-the-back, whose slot-budget crowding cut a top-ranked ambiguous word's
     * chips entirely - the reported "jetzt" case), and expanded in place for predictions
     * ([expandAmbiguousCasingInPlace], D-463).
     *
     * @param input the composing token
     * @param candidates this call's own ordinary ranked candidates
     * @return the dual-casing chips to offer - one per genuinely ambiguous candidate word once [input]
     *         matches it exactly, two while [input] is still only a prefix of it
     */
    private fun ambiguousCasingChips(
        input: String,
        candidates: List<Suggestion>,
        store: DictionaryStore
    ): List<SuggestionController.DisplayItem> {
        if (input.isEmpty()) {
            return emptyList()
        }
        val chips = mutableListOf<SuggestionController.DisplayItem>()
        val seen = HashSet<String>()
        for (candidate in candidates) {
            // D-548: pinned continuations produce chips like every other candidate. The v1.2.85 exemption
            // (single canonical casing, never pulled out) existed because the old back-append shape cut the
            // pair past the slot budget - but since D-546 the pair takes its candidate's OWN slot, and for
            // a pinned continuation that slot is the bar's FRONT, so the exemption had flipped into the
            // reported defect: the pinned capital reading sat in front (unreplaced) while the pair built
            // from its non-pinned twin landed later and duplicated it ("Jetzt" an Position 2 UND 6, das
            // kleine "jetzt" erst an Position 5). A pinned ambiguous word is the user's most prominent
            // candidate - both its casings belong exactly there, lower first.
            val word = candidate.word
            val key = word.lowercase()
            if (!seen.add(key) || !CapitalisationEngine.isAmbiguousCasing(store.partsOfSpeech(word))) {
                continue
            }
            val lower = word.replaceFirstChar { it.lowercaseChar() }
            val upper = if (candidate.isSpelled) word else word.replaceFirstChar { it.uppercaseChar() }
            if (key == input.lowercase()) {
                val alternate = if (input.first().isUpperCase()) lower else upper
                chips += SuggestionController.DisplayItem(
                    text = alternate, kind = SuggestionController.Kind.AMBIGUOUS_CASE, word = alternate
                )
            } else {
                // D-723: the user's own spelling leads.
                for (casing in if (candidate.isSpelled) listOf(upper, lower) else listOf(lower, upper)) {
                    chips += SuggestionController.DisplayItem(text = casing, kind = SuggestionController.Kind.AMBIGUOUS_CASE, word = casing)
                }
            }
        }
        return chips
    }
    
    /**
     * D-463: the next-word-prediction counterpart of [ambiguousCasingChips]. S-11's dual chips used to be
     * skipped entirely while nothing is composing (that function returns early on an empty input), so a
     * prediction for a §6-rule-5-ambiguous word only ever offered the single casing
     * `SqliteDictionaryStore.canonicalWordFor()` happened to resolve - the open design question D-440
     * closed with, now answered by the user directly: always offer both.
     * 
     * Expands **in place** rather than appending, unlike the typing-time path. While typing, the ambiguous
     * word is pulled out of the ranked list and its chips go to the back, where a better ordinary
     * suggestion may crowd them out (D-404-followup's own explicit design). A prediction can itself be the
     * single best entry in the bar, so appending would demote it to last place - here each ambiguous
     * prediction is replaced by its two casings at its own rank instead, leaving every other prediction's
     * position untouched.
     * 
     * The store's own resolved casing keeps the original slot and the alternate follows directly after it,
     * so the ranking's own best guess still reads first. Both are emitted as
     * [SuggestionController.Kind.AMBIGUOUS_CASE] so a tap commits the chosen spelling verbatim - the
     * `NORMAL` branch reaches the identical outcome for an empty `composing` (D-440-followup), but saying
     * so in the kind keeps it from depending on that.
     * 
     * @param items the already-rendered display items for this bar
     * @return the same list with every ambiguous entry expanded into both casings, capped at C-03
     */
    private fun expandAmbiguousCasingInPlace(
        items: List<SuggestionController.DisplayItem>
    ): List<SuggestionController.DisplayItem> {
        if (items.isEmpty()) {
            return items
        }
        val out = mutableListOf<SuggestionController.DisplayItem>()
        val emitted = HashSet<String>()
        for (item in items) {
            if (out.size >= config.maxSuggestions) {
                break
            }
            val ambiguous = item.kind == SuggestionController.Kind.NORMAL &&
                CapitalisationEngine.isAmbiguousCasing(dictionaryStore.partsOfSpeech(item.word))
            if (!ambiguous) {
                if (emitted.add(item.word)) {
                    out += item
                }
                continue
            }
            val lower = item.word.replaceFirstChar { it.lowercaseChar() }
            val upper = item.word.replaceFirstChar { it.uppercaseChar() }
            val alternate = if (item.word == upper) lower else upper
            for (word in listOf(item.word, alternate)) {
                if (out.size >= config.maxSuggestions) {
                    break
                }
                if (emitted.add(word)) {
                    out += SuggestionController.DisplayItem(
                        text = word, kind = SuggestionController.Kind.AMBIGUOUS_CASE, word = word
                    )
                }
            }
        }
        return out
    }
    
    // D-546: the D-404-followup excludeAmbiguousCasingWords() filter was removed with the placement
    // change - the ambiguous candidate stays ranked in the controller (so the S-03 stabilisation keeps
    // tracking it), and its chips replace it wholesale at display time (see
    // AmbiguousCasingPlacement.insertInPlace's own KDoc for why the exclusion would have defeated that
    // placement), so the word is never shown a second time, wrongly single-cased.
    
    private fun clearSuggestions() {
        handler.removeCallbacks(resortRunnable)
        controller.clear()
        lastLlmCorrections = emptyMap()
        nextWords = null
        typedWords = null
        pendingAmbiguousCasingChips = emptyList()
        timeCompletionItems = null
        calcEvalChip = null
        setSuggestionBarItems(emptyList())
        // D-50: keep the (now empty) bar visible rather than hiding it.
        suggestionBar?.visibility = View.VISIBLE
    }
    
    /**
     * D-43: fills the (otherwise empty) suggestion bar with next-word predictions after a word has been
     * committed - the most likely words to follow [previousWord] by bigram probability. Falls back to an
     * empty bar when there is no context word or no prediction (e.g. at the very start of an entry). D-694:
     * the bar appears at once; the mini-LLM's answer changes the words in their places when it arrives.
     */
    /**
     * @param justPromoted D-247: when a word was just promoted to the learned dictionary this exact commit
     *        (see [LearnOutcome.PROMOTED]), the D-246 "Gelernt: X" confirmation chip for it - pinned ahead
     *        of the ordinary predictions below, never subject to their own ranking. Null (the default) for
     *        every ordinary call site, which keeps this function's prior behaviour unchanged.
     */
    private fun showNextWordPredictions(justPromoted: String? = null) {
        if (isCodeMode) {
            clearBarInCodeMode()
            return
        }
        handler.removeCallbacks(resortRunnable)
        showWhetherLlmRuns()
        val previous = previousWord
        // D-530: one shared lookback read feeds both just-typed-shape triggers - both patterns are
        // end-anchored, so a longer window is behaviour-identical for the speed-unit check and
        // strictly more correct for its letter lookbehind. (The read also served the D-641 next-word
        // LLM's casus budget until the D-654 M2 drop; it now serves the triggers and the prime.)
        val beforeCursor = currentInputConnection?.getTextBeforeCursor(NEXT_WORD_LOOKBACK, 0)
        val nextWordStartedAt = SystemClock.uptimeMillis()
        // D-654 M2: the sentence-start OUTPUT suppression - the first word of a sentence is
        // practically never suggestible (no casus context), and the D-651 legacy cross-sentence
        // bigram rows (already learned before the learning cut, unidentifiable retroactively) must
        // never be OUTPUT. The flag asks the same live SentenceBoundary derivation the D-651
        // learning cut and the auto-capital arming ask; the provider answers an empty list outright
        // when it fires. D-651's chain clear already makes [previousWord] null at every boundary
        // the derivation recognises - the flag is the structural guarantee behind that bookkeeping,
        // computed only when a non-null previous word could still carry rows.
        val atSentenceStart = previous != null &&
            (currentInputConnection?.let { sentenceStartBefore(it) } ?: false)
        if (atSentenceStart) {
            diag("AdaptKeySuggest") { "showNextWordPredictions: sentenceStartSuppressed" }
        }
        val continuations = if (previous == null) {
            emptyList()
        } else {
            provider.nextWordSuggestions(previous, previousPreviousWord, atSentenceStart, incognitoEffective)
        }
        diag("AdaptKeySuggest") { "showNextWordPredictions: nextWordMs=${SystemClock.uptimeMillis() - nextWordStartedAt} count=${continuations.size}" }
        val extraSuggestions = listOfNotNull(
            beforeCursor?.let { timeSuggestion(it) },
            beforeCursor?.let { speedUnitSuffixSuggestion(it) }
        )
        // D-694: the question about the case of the next word. Its answer also serves the completions of that word.
        val casusText = beforeCursor?.takeIf { previous != null && !atSentenceStart }?.let { CasusContext.of(it) }
        if (casusText != null && canAskForCase()) {
            keepLlmWarm()
            casus.ask(casusText, casusEngine(), 0L, LlamaNwpEngine.SCORE_LIMIT_MS, useLearned = !incognitoEffective)
        }
        showNextWords(NextWords(casusText, continuations, extraSuggestions, justPromoted))
    }
    
    /** Fills the bar with next-word predictions, in the right form as far as it is known. Called again when the answer arrives. */
    private fun showNextWords(words: NextWords) {
        nextWords = words
        val answer = words.text?.takeIf { canAskForCase() }?.let { casus.answerFor(it) }
        val predictions = fitCasus(answer, words.continuations, "") + words.extras
        controller.clear()
        controller.update("", predictions, null)
        // D-562: the tip takeover outranks this function's own content - both the fresh D-247 "Gelernt:
        // X" chip and the predictions. The takeover is momentary (tap / two-commit budget / field
        // change), and the controller state built above stays intact: the tip's tap branch restores the
        // bar with a fresh showNextWordPredictions(), the budget path with the committing word's own.
        // No S-06 yield is needed at this site: update("", ...) has just cleared any pending
        // replacement - this function only ever runs right after a commit.
        val featureTip = featureTips.active
        if (featureTip != null) {
            setSuggestionBarItems(listOf(featureTipChip(featureTip)))
            suggestionBar?.visibility = View.VISIBLE
            return
        }
        if (words.justPromoted != null) {
            // D-247: Kind.LEARNED needs its own DisplayItem, not just a high-scoring Suggestion, so it is
            // built directly and prepended - the same "built outside SuggestionController" shape D-36/D-142's
            // own CLIPBOARD/CREDENTIAL chips already use - regardless of whether any ordinary prediction
            // exists to follow it (unlike the empty-predictions early-out below, this must never be silently
            // dropped just because there happens to be nothing else to predict).
            val chip = SuggestionController.DisplayItem(
                text = getString(R.string.suggestion_learned_label, words.justPromoted),
                kind = SuggestionController.Kind.LEARNED,
                word = words.justPromoted
            )
            setSuggestionBarItems(withEmojiChip(listOf(chip) + controller.displayed()))
            suggestionBar?.visibility = View.VISIBLE
            return
        }
        if (predictions.isEmpty()) {
            clearSuggestions()
            setSuggestionBarItems(withEmojiChip(emptyList()))
            return
        }
        showSuggestions()
    }
    
    /**
     * D-137 / D-410: a typed time (`14:30`) is essentially always followed by a fixed word in a language
     * that has one ("Uhr" in German - see [de.froehlichmedia.adaptkey.language.LanguageRules.
     * timeSuggestionWord]) - offered with a deliberately maximal score, same reasoning as D-122's split
     * suggestion, so it always sorts first among whatever [showNextWordPredictions] otherwise finds. Null
     * for a language with no such convention (D-410 fix: previously offered unconditionally regardless of
     * [activeLanguage]).
     * 
     * @param textBeforeCursor the shared lookback read (D-530) - the text immediately before the cursor
     * @return the time-suggestion word, or null when the text just committed does not end in a time or the
     *         active language has no such convention
     */
    private fun timeSuggestion(textBeforeCursor: CharSequence): Suggestion? {
        val word = LanguageRulesRegistry.rulesFor(activeLanguage).timeSuggestionWord() ?: return null
        return if (TimePattern.endsWithTime(textBeforeCursor)) Suggestion(word, MAX_PRIORITY_SUGGESTION_SCORE) else null
    }
    
    /**
     * D-376: [timeSuggestion]'s own Trigger-2 twin - offered right after `"km/"` itself commits (the user
     * typed the `/` themselves instead of tapping [SpeedUnitCompletion.completionForComposing]'s own
     * Trigger-1 chip), completing to `"km/h"` with the glued remainder `"h"`. Deliberately not gated through
     * [de.froehlichmedia.adaptkey.language.LanguageRules] unlike [timeSuggestion] - see
     * [SpeedUnitCompletion]'s own KDoc for why `"km/h"` is not treated as a German-specific word here.
     * 
     * @param textBeforeCursor the shared lookback read (D-530) - the text immediately before the cursor
     * @return the `"h"` completion, or null when the text just committed does not end in a word-bounded
     *         `"km/"`
     */
    private fun speedUnitSuffixSuggestion(textBeforeCursor: CharSequence): Suggestion? {
        return SpeedUnitCompletion.suffixAfterSlash(textBeforeCursor)?.let { Suggestion(it, MAX_PRIORITY_SUGGESTION_SCORE) }
    }
    
    /**
     * D-137 / D-410: the empty-composing branch's own equivalent of [timeSuggestion] - called right after a
     * standalone digit/punctuation commit (see [finalizeAndCommit]'s own call site for why that path, not
     * [showNextWordPredictions], is what actually needs this for a typed time). Null for a language with
     * no time-suggestion word, same as [timeSuggestion].
     * 
     * @param textBeforeCursor the shared lookback read (D-530) - the text immediately before the cursor
     * @return true when a time was found and the suggestion bar now shows the time-suggestion prediction
     */
    private fun showTimeSuggestion(textBeforeCursor: CharSequence): Boolean {
        val word = LanguageRulesRegistry.rulesFor(activeLanguage).timeSuggestionWord() ?: return false
        if (!TimePattern.endsWithTime(textBeforeCursor)) {
            return false
        }
        handler.removeCallbacks(resortRunnable)
        lastLlmCorrections = emptyMap()
        nextWords = null
        controller.clear()
        controller.update("", listOf(Suggestion(word, MAX_PRIORITY_SUGGESTION_SCORE)), null)
        showSuggestions()
        return true
    }
    
    /**
     * D-376: [showTimeSuggestion]'s own Trigger-2 twin for the rarer case a standalone `/` commits with
     * composing already empty (e.g. `"km"` was finalised by a Space first, then `/` typed separately) - the
     * common case, `/` typed immediately after `"km"` with nothing in between, instead reaches
     * [speedUnitSuffixSuggestion] via the ordinary word-commit path's own [showNextWordPredictions] call, the
     * same split [timeSuggestion]/[showTimeSuggestion] already have for the identical structural reason.
     * 
     * @param textBeforeCursor the shared lookback read (D-530) - the text immediately before the cursor
     * @return true when a word-bounded `"km/"` was found and the suggestion bar now shows the `"h"` completion
     */
    private fun showSpeedUnitSuggestion(textBeforeCursor: CharSequence): Boolean {
        val suffix = SpeedUnitCompletion.suffixAfterSlash(textBeforeCursor) ?: return false
        handler.removeCallbacks(resortRunnable)
        lastLlmCorrections = emptyMap()
        nextWords = null
        controller.clear()
        controller.update("", listOf(Suggestion(suffix, MAX_PRIORITY_SUGGESTION_SCORE)), null)
        showSuggestions()
        return true
    }
    
    /**
     * D-657: the digit-commit gate's third sibling - a bare digit run (or its dot spelling, "08.25")
     * sitting directly before the caret with no delimiter typed offers the clock-time completion
     * chips (suffix variant per [TimeCompletion], bare variant always; the suffix word comes from
     * [de.froehlichmedia.adaptkey.language.LanguageRulesRegistry]-resolved [de.froehlichmedia.adaptkey.language.LanguageRules.timeSuggestionWord],
     * null for a language without the convention - bare chips only). Offer-only, never autocorrect:
     * the run itself commits exactly as typed; only a tap applies a chip, replacing the run.
     *
     * The chips are stored in [timeCompletionItems] and rendered via [showSuggestions]'s own
     * takeover branch - never pushed bare past the ordinary render pipeline, because a digit commit's
     * own echo renders (the D-123 reclaim/shift-arm renders on the commit's onUpdateSelection, and the
     * debounced reclaim render ~100 ms later) rebuild the bar from controller state and would wipe a
     * bare setSuggestionBarItems push within the same beat (the first device round's finding: "Bei
     * guten Zahlen kommen leider keine Chips" - the chips never survived past the echo). The takeover
     * keeps them alive across those renders; the tap is still guarded by its own fresh lookback
     * re-derivation.
     *
     * Field guards mirror [hyphenCompoundSuggestion]'s own set plus the password field (D-650's
     * hygiene; URL mode keeps its "bar stays empty" contract, login/password fields never show
     * content-derived chips). The diag line fires only when the lookback actually ends in a digit or
     * point, so ordinary delimiter commits stay quiet; never in a password field (D-150).
     *
     * @param beforeCursor the shared lookback read (D-530) - the text immediately before the cursor
     * @return true when a valid in-range run was found and the bar now shows the completion chips
     */
    private fun showTimeCompletionSuggestion(beforeCursor: CharSequence): Boolean {
        if (isVerbatimField || isPasswordField) {
            return false
        }
        val suffixWord = LanguageRulesRegistry.rulesFor(activeLanguage).timeSuggestionWord()
        val result = TimeCompletion.completionFor(beforeCursor, suffixWord)
        val tail = beforeCursor.takeLast(12).toString()
        if (tail.isNotEmpty() && (tail.last().isDigit() || tail.last() == '.')) {
            diag("AdaptKeySuggest") {
                "timeCompletion: tail=\"$tail\" fired=${result != null} chips=${result?.chips?.joinToString(prefix = "[", postfix = "]") { it.text }}"
            }
        }
        if (result == null) {
            return false
        }
        timeCompletionItems = result.chips.map { chip ->
            SuggestionController.DisplayItem(
                text = chip.text,
                kind = if (chip.bare) {
                    SuggestionController.Kind.TIME_COMPLETION_BARE
                } else {
                    SuggestionController.Kind.TIME_COMPLETION
                },
                word = chip.text
            )
        }
        showSuggestions()
        return true
    }
    
    /**
     * D-674: the calculator evaluation chip (plan `calculator-evaluation.md`) — armed by the
     * committed `=` ([handlePunctuationDelimiter]'s own tail) and re-asserted as the delimiter
     * chain's fourth sibling, so a Space typed behind the `=` re-asserts the alive chip instead
     * of clearing it into [clearSuggestions]. One function for both shapes: with a live chip the
     * anchor is re-derived ([MathTerm.anchor] — whitespace kept, everything else kills), with
     * none the lookback must end with the just-committed `=` and a term with math intent
     * ([MathTerm.evaluate]). Field gates mirror [showTimeCompletionSuggestion]'s own set plus
     * the password field (D-650's hygiene: a password field never shows content-derived chips;
     * the `=` itself committed verbatim regardless). No chip is ever an error: an unparseable
     * term keeps the verbatim `=` and shows nothing; only a parseable ÷0/∞/NaN term shows the
     * localized error chip.
     *
     * @return true when the bar now shows the chip
     */
    private fun showCalcEvalChip(): Boolean {
        if (isVerbatimField || isPasswordField) {
            calcEvalChip = null
            return false
        }
        val ic = currentInputConnection
        val before = ic?.getTextBeforeCursor(MathTerm.LOOKBACK, 0)?.toString()
        if (ic == null || before == null) {
            calcEvalChip = null
            return false
        }
        val existing = calcEvalChip
        if (existing != null) {
            val anchor = MathTerm.anchor(before, existing.term)
            if (anchor == null) {
                calcEvalChip = null
                return false
            }
            renderCalcEvalChip(existing, anchor)
            return true
        }
        val evaluation = MathTerm.evaluate(before, decimalSeparator()) ?: return false
        val chip = if (evaluation.formatted != null) {
            CalcEvalChip(evaluation.term, evaluation.formatted, null)
        } else {
            CalcEvalChip(evaluation.term, null, getString(R.string.d674_calc_not_computable))
        }
        calcEvalChip = chip
        renderCalcEvalChip(chip, MathTerm.anchor(before, chip.term)!!)
        return true
    }
    
    /**
     * D-674: renders the chip for [chip] at [anchor] — the insertion preview with the live
     * whitespace run mirrored into the label ("=46", "= 46", "=  46"), or the error message.
     * Re-rendering on every alive render is what keeps the label truthful while the user types
     * or removes spaces behind the `=`.
     */
    private fun renderCalcEvalChip(chip: CalcEvalChip, anchor: MathTerm.Anchor) {
        val label = if (chip.errorText != null) {
            chip.errorText
        } else {
            // The preview mirrors the actual insertion: the typed whitespace run as-is, or the
            // mirrored one space when none sits behind the '=' yet.
            val gap = if (anchor.whitespace.isNotEmpty()) anchor.whitespace else anchor.insertionPrefix
            "=$gap${chip.formatted}"
        }
        setSuggestionBarItems(
            listOf(
                SuggestionController.DisplayItem(
                    text = label,
                    kind = SuggestionController.Kind.CALC_EVAL,
                    word = chip.formatted ?: ""
                )
            )
        )
        suggestionBar?.visibility = View.VISIBLE
    }
    
    
    /**
     * D-140: what [learnWord] actually did for one word, so a later A-07 undo can reverse exactly that
     * and nothing else.
     */
    private enum class LearnOutcome {
        /** Not a letters-only token, too short (D-247), or blank - [learnWord] did nothing. */
        SKIPPED,
        
        /** [DictionaryStore.learn] was called to reinforce an *already-known* word (already learned or
         * bundled-and-known regardless). Distinct from [PROMOTED] - see D-247's own confirmation chip,
         * which must fire only on a genuinely new promotion, never on every reinforcement of a word
         * already typed a hundred times before. Undoes via [DictionaryStore.unlearn], same as [PROMOTED]. */
        LEARNED,
        
        /** [DictionaryStore.learn] was called because a new word was just promoted past
         * [LEARN_THRESHOLD]/[COMPOUND_LEARN_THRESHOLD] this exact commit (D-37) - the one moment D-247's
         * "Gelernt: X" confirmation chip fires for. Undoes identically to [LEARNED] via
         * [DictionaryStore.unlearn]. */
        PROMOTED,
        
        /**
         * D-606: exactly [PROMOTED] - [DictionaryStore.learn] wrote the fresh entry, the pending count
         * was cleared, family learning is dispatched, A-07's undo reverses it identically - plus the
         * "Groß gelernt: X" confirmation chip armed over it (see [isSuspiciousCapitalizedOverride] for
         * the trigger). The one behavioural difference to [PROMOTED]: the ordinary "Gelernt: X" chip is
         * deliberately NOT pinned for this outcome - the takeover chip replaces it, and after its
         * resolution the ordinary predictions render without a redundant informational chip (the entry's
         * existence is what the takeover just told the user about).
         */
        PROMOTED_CAPS_CONFIRM,
        
        /** The word was new and not yet promoted - only [PendingLearnStore] was incremented. */
        PENDING
    }
    
    /** One word [learnWord] processed, with the context it used, for a precise [unlearnWord]. */
    private data class LearnRecord(
        val word: String,
        val previousWord: String?,
        val previousPreviousWord: String?,
        val outcome: LearnOutcome,
        // D-673: SKIPPED, but the words before it were learned all the same.
        val isContextOnly: Boolean = false,
        // D-723: PENDING, but the words before it were learned already, as only the casing is new.
        val isPendingInContext: Boolean = false
    )
    
    /** D-673: what has been learned in this field so far, and in which dictionary; never stored. */
    private class FieldLearning(val record: LearnRecord, val store: DictionaryStore)
    
    private var fieldLearnings: List<FieldLearning> = emptyList()
    
    private fun noteFieldLearning(record: LearnRecord) {
        if (record.outcome != LearnOutcome.SKIPPED || record.isContextOnly) {
            fieldLearnings = (fieldLearnings + FieldLearning(record, dictionaryStore)).takeLast(FIELD_LEARNINGS_MAX)
        }
    }
    
    /**
     * D-202: the D-37 promotion threshold to use for [word] - re-evaluated fresh on every call, never
     * cached or persisted anywhere, so a later change to either signal below reclassifies an
     * already-pending word retroactively with no data migration needed.
     * 
     * Two signals, cheapest first: an embedded capital past the first character
     * ([hasEmbeddedCapital]) - a near-certain "this was meant to be two words" sign, a pure string scan with
     * no dictionary lookup at all - and, when that alone is not conclusive,
     * [SuggestionProvider.looksLikeUnsplitCompound] (D-116's own noun + Fugenelement + resolvable-rest
     * compound recognition, confirmed sufficient on its own). This is a *learning-throttle* decision only -
     * unrelated to D-167's own, separate and still-undecided question of whether such a token should also
     * auto-split more aggressively while typing. A false positive here just delays an ordinary word's
     * promotion by a couple more repetitions, not a real loss - traded deliberately for fewer incorrectly
     * glued-together compounds ending up in the learned-words list.
     * 
     * D-404-followup: checked first, ahead of both compound signals - a fully-uppercase token
     * ([Acronym.isAcronym]) is never a suspected unsplit compound (its embedded capitals are exactly what
     * *makes* it an acronym, not evidence of a missing space), so it always gets the ordinary
     * [LEARN_THRESHOLD] regardless of what either compound signal below would otherwise say. Without this,
     * "ETF"/"AVD"-style acronyms needed [COMPOUND_LEARN_THRESHOLD] repetitions to promote purely because
     * [hasEmbeddedCapital] cannot tell "two words glued together" apart from "an acronym, entirely on
     * purpose" - the same embedded-capital signal that correctly flags "MeinAuto" is a false positive for
     * "ETF". [Acronym] is shared with [DictionarySuggestionProvider.bestCorrection]'s own identical check,
     * which vetoes autocorrect against an acronym outright - see its own KDoc.
     * 
     * @param word the word being considered for learning (any case)
     * @return [LEARN_THRESHOLD] for an acronym, [COMPOUND_LEARN_THRESHOLD] for a suspected compound, or the
     *         ordinary [LEARN_THRESHOLD] otherwise
     */
    private fun learnThresholdFor(word: String): Int {
        return if (Acronym.isAcronym(word)) {
            LEARN_THRESHOLD
        } else if (hasEmbeddedCapital(word) || provider.looksLikeUnsplitCompound(word)) {
            COMPOUND_LEARN_THRESHOLD
        } else {
            LEARN_THRESHOLD
        }
    }
    
    /** D-202: whether [word] carries a capital letter anywhere past its first character. */
    private fun hasEmbeddedCapital(word: String): Boolean {
        return word.drop(1).any { it.isUpperCase() }
    }
    
    /**
     * D-271: whether [word] and [bundledCasing] are identical except possibly for their first character's
     * case - exactly the shape every ordinary §6 capitalisation decision produces for an already-bundled
     * word (sentence start, a pure/proper noun, an editor's field mandate all only ever touch the first
     * character; see [de.froehlichmedia.adaptkey.capitalisation.CapitalisationEngine.capitalise]), as
     * opposed to a genuinely different, deliberately typed casing (an acronym like "MSCI" vs. a bundled
     * "Msci") which differs beyond the first character too. [learnWord]/[learnWordStrong] use this to tell
     * "this word only looks differently-cased because it happened to start a sentence" apart from "the user
     * is deliberately typing this word in its own, different casing" - without it, D-264's differently-cased
     * learning path wrongly treated *every* sentence-start-capitalised ordinary word (bundled lower-case) as
     * a deliberate casing override and started promoting it as one.
     * 
     * Both strings always share the same length here (they come from the same case-insensitive dictionary
     * key, and a case change never alters length), so no length check is needed beyond the empty guard.
     * 
     * D-439: this check alone cannot tell "capitalised only because of sentence start" apart from "a
     * homograph proper noun deliberately capitalised mid-sentence" (e.g. the surname "Fröhlich" against the
     * bundled adjective "fröhlich") - both callers must also require [tokenSentenceStart] themselves before
     * treating a match here as nothing to learn; a genuine mid-sentence match must fall through to the
     * ordinary not-yet-known-word path instead, so it can accumulate its own, separately-cased learned entry.
     * 
     * @param word the word actually committed/typed
     * @param bundledCasing the bundled entry's own exact stored casing for the same word
     * @return true when the two differ only in their first character's case (or not at all)
     */
    private fun differsOnlyInFirstChar(word: String, bundledCasing: String): Boolean {
        return word.isNotEmpty() && word.drop(1) == bundledCasing.drop(1)
    }
    
    /**
     * D-544: the shared learnable-word gate behind [learnWord]/[learnWordStrong] - a word token is
     * learnable when it is long enough ([MIN_LEARN_LENGTH]), consists only of word characters
     * ([WordExtent.isWordChar]: letters plus, since the dedicated apostrophe key, the plain apostrophe)
     * and contains at least one real letter (so a bare apostrophe run like "''" is never a word; the
     * any-letter requirement is what makes "ist's"/"sieht's" learnable as whole words while keeping
     * punctuation-only fragments out). Every character check reads [WordExtent.isWordChar] rather than
     * a local predicate, so this gate can never drift apart from the composing/reclaim semantics that
     * decide what a token may contain in the first place. Callers keep their own null guard ahead of
     * this (see them), mirroring the original inline checks' exact shape.
     *
     * @param word the word a commit (or a correction/undo-relearn) wants to learn
     * @return true when the word may enter the learned dictionary
     */
    private fun isLearnableWord(word: String): Boolean {
        return word.length >= MIN_LEARN_LENGTH &&
            word.all { WordExtent.isWordChar(it) } &&
            word.any { it.isLetter() }
    }
    
    /**
     * Queues [write] against the store active right now (captured here, on the main thread).
     *
     * @param word the word whose rows [write] changes, so dependent decisions can wait for it
     */
    private fun queueDictionaryWrite(word: String, write: (DictionaryStore) -> Unit) {
        val store = dictionaryStore
        if (!store.isThreadSafe) {
            // The in-memory bootstrap store: written on the main thread, as its readers are.
            dictionaryWriter.awaitIdle()
            write(store)
            return
        }
        dictionaryWriter.submit(listOf(word)) { store.inWriteTransaction { write(store) } }
    }
    
    /**
     * @param word the committed word
     * @param spelling D-723: what its casing says about how the user spells it here; nothing if it comes from a suggestion or a rule
     *
     * @return what was learned
     */
    private fun learnWord(word: String?, spelling: SpellingEvidence = SpellingEvidence.NONE): LearnRecord {
        // D-669: the incognito read/write shield - nothing from a flagged (or otherwise
        // learning-suppressed) field ever reaches the store. A SKIPPED record is the exact outcome an
        // unlearnable word produces, so the A-07 undo machinery downstream sees a shape it already
        // handles; nothing here ever armed a chip or a pending count.
        if (learningSuppressed) {
            return LearnRecord(word ?: "", previousWord, previousPreviousWord, LearnOutcome.SKIPPED)
        }
        // D-674: the calculator grammar's own function/angle words never learn - a term like
        // "sin30" commits through the ordinary delimiter path, and a bare "sin"/"rad"/"log"
        // typed while composing it is a letters-only token that would otherwise learn. Nothing
        // from a term ever reaches the stores (the plan's fixed promise); the capitalised
        // German "Rad" is unaffected - the set is case-sensitive exactly like the segmentation.
        if (word in MathTerm.FUNCTION_TOKENS) {
            return LearnRecord(word ?: "", previousWord, previousPreviousWord, LearnOutcome.SKIPPED)
        }
        // Adaptive learning: only learn pure word-character tokens of at least MIN_LEARN_LENGTH (D-247;
        // D-544 widened the character set from letters-only to letters + the apostrophe key's own
        // character, so a contracted form is learned whole) - updates the n-gram context (tier 1). A
        // single letter is never a real word; the most common source is a fragment left over from an
        // unintended Enter mid-word, not anything meant to be learned.
        if (word.isNullOrEmpty() || !isLearnableWord(word)) {
            return LearnRecord(word ?: "", previousWord, previousPreviousWord, LearnOutcome.SKIPPED)
        }
        // The decision below reads rows earlier commits' queued writes change (learned casing, compound
        // fragments), so it waits for them; at typing speed they finished long ago. This commit's own
        // write is queued below and never waited for here.
        dictionaryWriter.awaitIdle()
        // D-37: an already-*learned* word is reinforced immediately; a genuinely new word is only counted
        // up and promoted once it has been committed learnThresholdFor(word) times (D-202: higher for a
        // suspected unsplit compound), so a one-off typo is not eagerly learned as a real word.
        val context = learningContext(previousWord)
        val contextContext = context?.let { learningContext(previousPreviousWord) }
        // D-404 (tier 3, non-LLM path): a word typed capitalised at its first letter, but only mid-sentence
        // (never at sentence start, where every word is capitalised regardless of its real category) is
        // assumed to be a noun - passed as a hint only, never overriding an already-known category (see
        // DictionaryStore.learn()'s own KDoc).
        val categoryHint = if (word.first().isUpperCase() && !tokenSentenceStart) PartOfSpeech.NOUN else null
        // D-264: a bundled word typed in its own exact bundled casing has nothing to learn (D-186's
        // original reasoning, preserved exactly - avoids flooding the Learned Words editor with plain
        // vocabulary reinforcement). Typed in a persistently *different* casing (e.g. a preferred all-caps
        // acronym spelling the bundled asset happens to store differently), it is instead treated like any
        // other not-yet-known word below - the same W-02 threshold applies, and once promoted it becomes
        // its own, case-sensitive learned entry that wins over the bundled one in ranking/suggestions (see
        // DictionaryStore.learn()/entryOf()/unigramsByPrefix()).
        // D-271: a casing difference confined to the first character (differsOnlyInFirstChar) is excepted
        // too - §6 (sentence start, a pure/proper noun, an editor's field mandate) only ever recases that
        // one character, so a plain bundled-lowercase word that merely happened to start a sentence must not
        // be mistaken for a deliberate casing override and start counting toward promotion.
        // D-439: but only when the token genuinely was at a sentence start - without tokenSentenceStart here,
        // a homograph proper noun deliberately capitalised mid-sentence (e.g. "Fröhlich" as a surname against
        // the bundled adjective "fröhlich") was wrongly swallowed by this same exception and could never
        // accumulate its own, separately-cased learned entry no matter how many times it was typed.
        val bundledCasing = dictionaryStore.bundledCasingOf(word)
        var isContextOnly = false
        val outcome = if (bundledCasing == word ||
            (bundledCasing != null && tokenSentenceStart && differsOnlyInFirstChar(word, bundledCasing))
        ) {
            // D-327: the unigram is deliberately not reinforced (D-186), but the word's n-gram context
            // (which word follows it) must still be learned (S-07) - without this, next-word prediction
            // never accumulated for ordinary bundled vocabulary typed in its own casing, so e.g. "Mein
            // Schatz" typed dozens of times never produced a "Schatz" suggestion after "Mein". learnContext
            // records only the bigram/trigram, not the unigram, so the Learned Words editor stays clean; a
            // blacklisted word's context is never recorded, mirroring learn()'s own caller-side guard.
            if (!dictionaryStore.isBlacklisted(word)) {
                queueDictionaryWrite(word) { it.learnContext(word, context, contextContext, spelling) }
                isContextOnly = true
            }
            LearnOutcome.SKIPPED
        } else if (bundledCasing == null && isContactOnlyName(word)) {
            // A contact name the dictionary does not know is already known in memory; learning it (or its
            // context) would copy the address book into the on-disk store.
            LearnOutcome.SKIPPED
        } else if (bundledCasing == null && knownInOtherLanguage(word) && shieldedByOtherLanguageCasing(word)) {
            // D-494: a word that is a known word in some OTHER language's bundled dictionary - English above
            // all, which is always consulted here - must never enter this language's learned store. The D-106
            // stage-2 shield existed on the correction side only (the autocorrect veto, the D-477 fusion
            // veto's knownElsewhere), so an English term typed twice in a German text walked every guard below
            // and was promoted through the ordinary W-02 threshold straight into the German Learned Words
            // list, flooding it. The gate reuses that same shield rather than a parallel check; placement
            // BEFORE the learnedCasingOf branch means an entry learned through the old unguarded path is no
            // longer reinforced either (forget it once via the editor and it stays forgotten), and placement
            // before promoteOrCountPending() means no pending count silently accumulates for a shielded word
            // either.
            // D-494 follow-up (review D-496, §515): the shield is waived for a word the ACTIVE language's own
            // bundled dictionary knows in some casing (bundledCasing != null) - the reported flood was
            // words the active language does NOT have, and gating those would have silently disabled the
            // documented D-439/D-264 deliberately-different-casing override learning for the whole
            // German/English homograph class (hose, Gift, bald, Rat, Hut, Boot, ...): such a word typed in
            // a non-bundled casing falls through to the ordinary learnedCasingOf/promotion branches below
            // and keeps forming its own, case-sensitive learned entry.
            // The shield's active-language blacklist waiver is already the right semantics here: a
            // word blacklisted in THIS language falls through to the blacklist branch below and is skipped
            // there. The outcome follows the D-327 split: the unigram is skipped, but the n-gram context is
            // still recorded, so next-word prediction keeps improving without flooding the editor.
            // D-629b (the user's reviewed call after the first 1.4.27 device cycle): the shield narrows to
            // its own flood class via [shieldedByOtherLanguageCasing] - a word typed in some other
            // language's OWN bundled casing ("world" beside the English "world") still skips the unigram,
            // but a mid-sentence DIFFERENTLY-cased typing ("MSCI World" beside the English "world") is a
            // deliberate D-439/D-264 casing override and falls through to the ordinary promotion path
            // below. Without it, the learned "World" entry that the bundle-less next-word branch (D-629)
            // needs to surface was structurally impossible: only the casing-less bigram ever existed, so
            // the chip kept showing the raw wkey. The W-02 threshold plus the D-606 confirmation chip keep
            // the slip class out, the D-494 flood (foreign words typed in their own casing) stays closed,
            // and German orthography agrees with the new learnings - a substantivised anglicism ("der
            // Download", "das Meeting") is capitalised. One retype of the pair after the update seeds the
            // entry: the casing of past typings was never stored anywhere (bigrams carry fold keys only).
            queueDictionaryWrite(word) { it.learnContext(word, context, contextContext, spelling) }
            isContextOnly = true
            LearnOutcome.SKIPPED
        } else if (dictionaryStore.isCasingBlacklisted(word)) {
            // D-606: this exact surface was rejected via the "Groß gelernt: X" chip's drag-down - the
            // casing-scoped veto forbids every future promotion of precisely this spelling. Placement
            // BEFORE the learnedCasingOf branch: a removed entry (forget, editor) must stay removed, and
            // a still-existing one (reachable only through an editor/backup write that predates the
            // veto) must not be reinforced either. Branch shape mirrors the blacklist branch below:
            // clear any stale pending count and skip the unigram outright - the n-gram context is
            // deliberately NOT recorded either, since the whole point of the veto is "this surface's
            // personal history ends here" while the bundled stock word (a different surface) keeps
            // learning its own context in the bundled-casing branch above.
            PendingLearnStore.clear(this, word)
            LearnOutcome.SKIPPED
        } else if (dictionaryStore.learnedCasingOf(word) != null) {
            // Already has a learned entry - either a genuinely previously-learned word (not bundled at
            // all), or an already-established differently-cased override of a bundled one - reinforce it
            // directly; learn() itself keeps that entry's own already-established casing fixed regardless
            // of this exact call's casing (see its own KDoc).
            queueDictionaryWrite(word) { it.learn(word, context, contextContext, categoryHint = categoryHint, spelling = spelling) }
            LearnOutcome.LEARNED
        } else if (isPendingBlacklistRecurrence(word)) {
            // D-177 / D-488: this exact word was provisionally forgotten (G-04 drag-to-trash, or the
            // learned-words editor) and is now trying to get learned again within the pending window -
            // a recurrence the mark was betting on being a genuine mistake. This branch USED to escalate
            // straight to a permanent blacklist entry with no UI at all - the verified root cause behind
            // "a completely normal word is on the blacklist and I never put it there" (the D-253/D-254
            // repro class, still reachable via this path and the editor's own forget button). Now
            // nothing is written here at all: the D-488 confirmation chip is armed instead (a tap on it
            // is the only way the entry is ever written, with the ESCALATION origin), and the word goes
            // through the ordinary learn path below - the user keeps typing their word normally, and a
            // reject/ignore clears the stale mark together with the chip.
            armBlacklistConfirmDuringCommit(word)
            promoteOrCountPending(word, context, contextContext, categoryHint, spelling)
        } else if (dictionaryStore.isBlacklisted(word)) {
            // D-253: an already permanently blacklisted word (typically from the isPendingBlacklistRecurrence
            // escalation just above, an earlier commit) must never be allowed to count back up through the
            // ordinary PendingLearnStore path either - without this, simply retyping it enough times silently
            // promoted it straight back into the learned dictionary, defeating the blacklist entirely. Also
            // clears any stale pending count, so a later removal from the blacklist (BlacklistActivity) does
            // not resume counting from wherever it happened to be left off.
            PendingLearnStore.clear(this, word)
            LearnOutcome.SKIPPED
        } else {
            promoteOrCountPending(word, context, contextContext, categoryHint, spelling)
        }
        // D-246: shift the two-word trigram context in lockstep, oldest value first.
        previousPreviousWord = previousWord
        previousWord = word
        // D-723: a known word in a casing of its own is no typo, so its context counts from the first time on.
        val isPendingInContext = outcome == LearnOutcome.PENDING && bundledCasing != null
        if (isPendingInContext) {
            queueDictionaryWrite(word) { it.learnContext(word, context, contextContext, spelling) }
        }
        val record = LearnRecord(word, context, contextContext, outcome, isContextOnly, isPendingInContext)
        rememberForBackspaceUnlearn(record)
        noteFieldLearning(record)
        // D-488: this commit counts toward the pending confirmation chip's yield threshold (two commits
        // typed on past the chip = ignored). The arming commit itself is skipped once via the flag the
        // escalation branch set - the user had not typed past the chip yet at that point. D-563: the
        // feature-tip budget ticks in the same tail (see noteWordCommitted).
        noteWordCommitted()
        return record
    }
    
    /**
     * D-488: the shared tail of [learnWord]'s two "not learned yet" branches - the D-177 escalation
     * branch (after arming its chip instead of writing) and the ordinary unknown-word branch. Counts the
     * word up through the D-37 pending store and promotes it once [learnThresholdFor] is reached, seeding
     * the new entry's frequency with the count it actually took (D-388).
     */
    private fun promoteOrCountPending(
        word: String,
        context: String?,
        contextContext: String?,
        categoryHint: PartOfSpeech?,
        spelling: SpellingEvidence
    ): LearnOutcome {
        val pendingCount = PendingLearnStore.increment(this, word)
        if (pendingCount >= learnThresholdFor(word)) {
            queueDictionaryWrite(word) {
                it.learn(word, context, contextContext, seedFrequency = pendingCount.toLong(), categoryHint = categoryHint, spelling = spelling)
            }
            PendingLearnStore.clear(this, word)
            // D-606: a promotion whose surface is the §6-shaped capitalization of a bundled word the
            // dictionary knows only as a NON-noun is exactly the "Groß gelernt" class whose wrongly
            // learned entries later interfere (D-439's mid-sentence override path is the intended
            // feature; auto-caps slips and German nominalizations are the false-positive sides of the
            // same coin). The entry IS written (write-first - a learning is ordinary typing's status
            // quo), but the confirmation chip arms over the bar: tap/typing-on keeps it, the drag-down
            // unlearns it and vetoes the exact surface. An already-armed D-488 chip (the escalation
            // branch above) wins - one takeover chip at a time, the first one armed.
            if (isSuspiciousCapitalizedOverride(word) &&
                armCapsLearnConfirmDuringCommit(word, context, contextContext)
            ) {
                return LearnOutcome.PROMOTED_CAPS_CONFIRM
            }
            return LearnOutcome.PROMOTED
        }
        return LearnOutcome.PENDING
    }
    
    /**
     * D-606: whether [word]'s promotion is the "groß gelerntes Nicht-Nomen" shape the confirmation chip
     * exists for - and nothing else. Four conditions, each with its own escape hatch:
     *
     * 1. The word is a bundled entry in some casing ([bundledCasingOf]) - the chip's question ("the
     *    dictionary knows this word only as a non-noun, is this capital right?") is meaningless for a
     *    word with no stock reading at all, and the D-404 noun hint already covers those.
     * 2. Only the first character differs from the bundled casing ([differsOnlyInFirstChar]) - anything
     *    beyond that (an acronym's "MSCI", a stylised "FRoh") is recognisably deliberate and keeps the
     *    ordinary silent D-264 override learning.
     * 3. The token was NOT at a sentence start - there, D-271 already prevents the learning outright, so
     *    there is nothing to confirm (and without this guard the chip could never fire at all, since
     *    every sentence-start commit of a bundled word takes the skip branch above instead).
     * 4. The bundled stock word's own tags (a folded read - the stock entry's readings) carry NO noun
     *    reading. `NOUN` covers D-342's NOUN_OR_VERB rework's outputs (those rows carry both tags), and
     *    [PartOfSpeech.PROPER_NOUN] counts as noun-capable too; an empty/unannotated entry never
     *    triggers the chip ("bekannt als nicht-Nomen" requires knowing, not guessing).
     *
     * False positives are accepted by design and resolved BY the chip: a homograph surname (D-439's own
     * "Fröhlich") and a German nominalization are legitimate capitalizations a deliberate user keeps
     * with one tap or by simply typing on - while an accidental one (a repeated auto-caps slip, a
     * wrongly-tagged noun the data gap class keeps producing) is now one drag away from permanently
     * fixed. Deliberately NOT part of the trigger: the mirrored lowercase-override-of-a-noun case
     * (typing "fröhlich" over a bundled capitalized noun) - that surface carries no wrong-capital
     * interference, so it keeps learning silently.
     *
     * @param word the word just promoted (its exact committed casing)
     * @return true when the D-606 confirmation chip must arm over this promotion
     */
    private fun isSuspiciousCapitalizedOverride(word: String): Boolean {
        if (!word.first().isUpperCase()) {
            return false
        }
        if (tokenSentenceStart) {
            return false
        }
        val bundledCasing = dictionaryStore.bundledCasingOf(word) ?: return false
        if (bundledCasing == word) {
            return false
        }
        if (!differsOnlyInFirstChar(word, bundledCasing)) {
            return false
        }
        // Read after the promotion's own queued learn, as before the writes moved off the main thread.
        dictionaryWriter.awaitWritesTouching(word)
        val tags = dictionaryStore.partsOfSpeech(word)
        if (tags.isEmpty()) {
            return false
        }
        return tags.none { it == PartOfSpeech.NOUN || it == PartOfSpeech.PROPER_NOUN }
    }
    
    /**
     * B-03/D-289: extends the running hyphen-compound chain ([hyphenChain]) by [word] - or, once [delimiter]
     * genuinely ends it (anything but another hyphen) while at least one segment has already accumulated,
     * appends [word] as the chain's closing segment and learns the whole joined compound
     * ([learnHyphenCompound]) before resetting. A lone pending segment that never gets a second one (e.g.
     * "Trogata-" followed directly by a plain space) is simply dropped - nothing meaningful to learn from a
     * single segment alone. No cap on chain length (design decision: "in der Praxis kaum Relevanz, aber ein
     * 5-teiliges Wort soll nicht zufällig enden").
     * 
     * @param word the word [finalizeAndCommit] just committed
     * @param delimiter the delimiter it committed with
     * @return the compound's own [LearnRecord] the moment a chain of two or more segments actually closes,
     *         so the caller can pin its own "Gelernt: X" confirmation the same way an ordinary word's does;
     *         null otherwise (chain still open, or nothing closed this commit)
     */
    private fun updateHyphenChain(word: String, delimiter: String): LearnRecord? {
        if (delimiter == "-") {
            hyphenChain.add(word)
            return null
        }
        val record = if (hyphenChain.isNotEmpty()) {
            hyphenChain.add(word)
            learnHyphenCompound(hyphenChain.joinToString("-"))
        } else {
            null
        }
        hyphenChain.clear()
        return record
    }
    
    /**
     * D-617: the chip-tap twin of [finalizeAndCommit]'s own [updateHyphenChain] call - see
     * [onSuggestionClicked]'s head comment for the leak this closes. [openChain] is the chain
     * captured (and already cleared) when the tap arrived; empty means no chain was open and the
     * call is a no-op returning null without any write, so the word-committing branches can call
     * it unconditionally. Re-arming the captured segments keeps [updateHyphenChain]'s own
     * semantics verbatim: the tapped word + trailing space is its closing delimiter, exactly the
     * manual path's plain commit.
     *
     * @param word the word the tap just committed
     * @param openChain the chain segments captured at tap time (empty when none was open)
     * @return the compound's own [LearnRecord] the moment the chain actually closed (including a
     *         fresh promotion), or null (no chain was open, or the close stayed pending)
     */
    private fun closeHyphenChainOnTap(word: String, openChain: List<String>): LearnRecord? {
        if (openChain.isEmpty()) {
            return null
        }
        hyphenChain.addAll(openChain)
        return updateHyphenChain(word, " ")
    }

    /**
     * B-03/D-289: learns [compound] (a full hyphen-joined chain, e.g. "Trogata-Team", already reconstructed
     * exactly as typed/cased by [updateHyphenChain]) into the same learned-word overlay an ordinary word
     * uses - promoted after only [HYPHEN_COMPOUND_LEARN_THRESHOLD] confirmations, deliberately lower than
     * [COMPOUND_LEARN_THRESHOLD] (D-291): an accidentally-typed hyphen chain in exactly this spelling,
     * repeated this many times, is vanishingly unlikely - unlike an *ordinary* word merely *suspected* of
     * being an unsplit compound (where a false-positive-prone heuristic, not a literal typed hyphen, is
     * doing the guessing, so the higher bar exists to protect against it) (design decision, confirmed with
     * the user).
     * 
     * Deliberately does not touch [previousWord]/[previousPreviousWord] - the compound is not itself "the
     * previous word" for ordinary bigram/next-word purposes, each individual segment already updated that
     * separately via its own [learnWord] call - and is never passed to [rememberForBackspaceUnlearn]: A-11
     * must never un-teach the compound just because the caret backspaced back through a normally-typed
     * segment, only [Kind.COMPOUND]'s own dedicated A-07-style undo (see [performAutocorrectUndo]) may ever
     * reverse it (design decision, confirmed with the user).
     * 
     * @param compound the full joined string to learn/reinforce
     * @return the outcome, for the caller's own promotion-chip/undo-arming decision
     */
    private fun learnHyphenCompound(compound: String): LearnRecord {
        dictionaryWriter.awaitWritesTouching(compound)
        if (dictionaryStore.isBlacklisted(compound) || compound.split('-').any { isContactOnlyName(it) }) {
            return LearnRecord(compound, null, null, LearnOutcome.SKIPPED)
        }
        if (isPendingBlacklistRecurrence(compound)) {
            // D-488: the same de-escalation learnWord()'s own D-177 branch got - the chip is armed (a
            // tap on it writes, with the same ESCALATION origin), the compound itself flows into the
            // ordinary pending path below, and nothing is written here.
            armBlacklistConfirmDuringCommit(compound)
        }
        val outcome = if (dictionaryStore.learnedCasingOf(compound) != null) {
            queueDictionaryWrite(compound) { it.learn(compound, null, null) }
            LearnOutcome.LEARNED
        } else {
            val pendingCount = PendingLearnStore.increment(this, compound)
            if (pendingCount >= HYPHEN_COMPOUND_LEARN_THRESHOLD) {
                // D-388: see learnWord()'s own identical reasoning.
                queueDictionaryWrite(compound) { it.learn(compound, null, null, seedFrequency = pendingCount.toLong()) }
                PendingLearnStore.clear(this, compound)
                LearnOutcome.PROMOTED
            } else {
                LearnOutcome.PENDING
            }
        }
        return LearnRecord(compound, null, null, outcome).also { commitLearnRecords.add(it) }
    }
    
    /**
     * D-177: whether [word] currently carries an unexpired pending-blacklist mark
     * ([DictionaryStore.markPendingBlacklist]), checked before every promotion attempt in [learnWord] so a
     * recurring mistake escalates to a real blacklist entry instead of quietly being learned again. Also
     * clears an expired mark as a side effect (it no longer matters either way), so a stale entry does not
     * linger in the store forever once its window has passed.
     * 
     * @param word the word about to be learned
     * @return true when the mark exists and is still within [AdaptSettings.pendingBlacklistExpiryDays]
     */
    private fun isPendingBlacklistRecurrence(word: String): Boolean {
        val markedAt = dictionaryStore.pendingBlacklistedSince(word) ?: return false
        val expiryMillis = settings.pendingBlacklistExpiryDays * DAY_MILLIS
        if (System.currentTimeMillis() - markedAt > expiryMillis) {
            dictionaryStore.clearPendingBlacklist(word)
            return false
        }
        return true
    }
    
    /**
     * D-140: reverses exactly what [learnWord] did for [record] - the un-learn half of A-07's undo.
     * Whatever training an autocorrect/split persisted must be un-learned when the user rejects it via
     * backspace, or the wrong word/pairing keeps getting reinforced every time it is typed and rejected.
     * 
     * @param record the outcome to reverse, as returned by the original [learnWord] call
     */
    private fun unlearnWord(record: LearnRecord) {
        fieldLearnings.indexOfLast { it.record == record }.takeIf { it >= 0 }?.let { at -> fieldLearnings = fieldLearnings.filterIndexed { i, _ -> i != at } }
        reverseLearning(record)
    }
    
    private fun reverseLearning(record: LearnRecord) {
        when (record.outcome) {
            LearnOutcome.SKIPPED -> {}
            // D-606: PROMOTED_CAPS_CONFIRM reverses identically - the entry behind it was written the
            // same way; only the chip over it differed.
            LearnOutcome.LEARNED, LearnOutcome.PROMOTED, LearnOutcome.PROMOTED_CAPS_CONFIRM ->
                queueDictionaryWrite(record.word) { it.unlearn(record.word, record.previousWord, record.previousPreviousWord) }
            LearnOutcome.PENDING -> {
                PendingLearnStore.decrement(this, record.word)
                if (record.isPendingInContext) {
                    queueDictionaryWrite(record.word) { it.unlearnContext(record.word, record.previousWord, record.previousPreviousWord) }
                }
            }
        }
    }
    
    /**
     * D-248: remembers [record] for [maybeUnlearnOnBackspaceReturn], unless it is a [LearnOutcome.SKIPPED]
     * no-op that changed nothing. Called from both [learnWord] and [learnWordStrong] - the single choke
     * point behind every call site of either (finalizeAndCommit's ordinary word-commit path, an A-05 split's
     * two halves, A-07's own re-learn of a restored word, D-13's authoritative promotion, ...), so none of
     * them need their own bookkeeping. Oldest entry evicted once [RECENT_LEARN_HISTORY_SIZE] is exceeded.
     */
    private fun rememberForBackspaceUnlearn(record: LearnRecord) {
        if (record.outcome == LearnOutcome.SKIPPED) {
            return
        }
        recentLearnRecords.add(record)
        commitLearnRecords.add(record)
        while (recentLearnRecords.size > RECENT_LEARN_HISTORY_SIZE) {
            recentLearnRecords.removeAt(0)
        }
    }
    
    /**
     * D-248: whenever a plain backspace lands with composing empty (checked by the caller, [deleteOneBefore])
     * - i.e. not a correction-undo, which A-07 short-circuits entirely before this is ever reached (see
     * [handleKey]) - checks whether the caret now sits right at the end of one of [recentLearnRecords].
     * [WordExtent.reclaim] finds the exact word-character run now touching the caret, purely from the
     * already-committed text; a plain, case-sensitive match against a still-remembered record's own word is
     * unlearned immediately (count--, exactly mirroring A-07's own [unlearnWord]) and dropped so it cannot
     * fire twice. This is deliberately independent of whatever happened in between - most commonly reached
     * by backspacing back through one or more stray Enters that prematurely committed a half-typed word, but
     * not scoped to that shape specifically: the same "backspaced back into a recently-learned word" signal
     * is just as valid regardless of the intervening keystrokes. Fires at most once per backspace, since a
     * match is only possible for exactly one keystroke - one backspace earlier the trailing run still carries
     * an extra character, one backspace later it is already missing the word's own last letter. A matched
     * [LearnOutcome.PROMOTED] word's "Gelernt: X" chip (W-03), if still showing, is dropped along with it via
     * the ordinary [showNextWordPredictions] refresh.
     */
    private fun maybeUnlearnOnBackspaceReturn(ic: InputConnection) {
        if (recentLearnRecords.isEmpty()) {
            return
        }
        val before = ic.getTextBeforeCursor(MAX_CONTEXT_LOOKBACK, 0) ?: return
        val wordAtCaret = WordExtent.reclaim(before, "").before
        if (wordAtCaret.isEmpty()) {
            return
        }
        val record = recentLearnRecords.lastOrNull { it.word == wordAtCaret } ?: return
        unlearnWord(record)
        recentLearnRecords.remove(record)
        showNextWordPredictions()
    }
    
    /**
     * Learns [word] authoritatively (D-13): a deliberate user correction (undoing a wrong split) promotes
     * the word to the dictionary immediately, bypassing the D-37 count-up threshold.
     * 
     * D-253: also bails out for a blacklisted word, mirroring [learnWord]'s own guard - blacklisting is
     * meant to be a lasting exclusion from every learning pipeline, not merely the ordinary threshold one.
     * 
     * D-264: bails out only when [word] matches the bundled entry's own exact casing, mirroring
     * [learnWord]'s own distinction - a deliberate correction that happens to differ only in casing from a
     * bundled entry is still worth promoting.
     * 
     * D-271: also bails out when the casing difference is confined to the first character AND the token was
     * genuinely at a sentence start ([differsOnlyInFirstChar]), mirroring [learnWord]'s own exception - see
     * its KDoc, including D-439's own fix for the mid-sentence homograph gap.
     * 
     * @param word the word to promote
     * @return whether the word was actually learned - false on every bail-out gate. D-494 follow-up
     *         (review D-496, §515): the undo-relearn caller must condition its D-331 record pop on this, since
     *         the pop assumes the record `rememberForBackspaceUnlearn` just added actually exists.
     */
    private fun learnWordStrong(word: String?): Boolean {
        // D-669: the same shield as learnWord()'s own - the authoritative path must never bypass it.
        if (learningSuppressed) {
            return false
        }
        // D-674: the same calculator-word lockout as learnWord()'s - the authoritative path
        // (undo-relearn, fusion fragments) must not bypass it either.
        if (word in MathTerm.FUNCTION_TOKENS) {
            return false
        }
        word?.let { dictionaryWriter.awaitWritesTouching(it) }
        if (word.isNullOrEmpty() || !isLearnableWord(word) ||
            dictionaryStore.isBlacklisted(word) || dictionaryStore.isCasingBlacklisted(word)
        ) {
            // D-606: the casing-scoped veto gates this authoritative path exactly like the folded one -
            // the undo-relearn and fusion-fragment callers are deliberate user corrections, but a surface
            // the user explicitly rejected via the D-606 chip stays rejected ("blacklisting is meant to be
            // a lasting exclusion from every learning pipeline", the D-253 reasoning extended to casings).
            return false
        }
        val bundledCasing = dictionaryStore.bundledCasingOf(word)
        if (bundledCasing == word ||
            (bundledCasing != null && tokenSentenceStart && differsOnlyInFirstChar(word, bundledCasing))
        ) {
            return false
        }
        // D-494: the same cross-language gate learnWord() applies - this path learns outright, past the W-02
        // threshold, so a foreign-dictionary word must be refused here all the more (its callers are the
        // undo-relearn and fusion-fragment paths; the ordinary commit-time learnWord() has already recorded
        // the n-gram context for this word).
        if (knownInOtherLanguage(word) || isContactOnlyName(word)) {
            return false
        }
        val context = learningContext(previousWord)
        val contextContext = context?.let { learningContext(previousPreviousWord) }
        // D-404: see learnWord()'s own identical categoryHint reasoning.
        val categoryHint = if (word.first().isUpperCase() && !tokenSentenceStart) PartOfSpeech.NOUN else null
        queueDictionaryWrite(word) { it.learn(word, context, contextContext, categoryHint = categoryHint, spelling = SpellingEvidence.TYPED) }
        PendingLearnStore.clear(this, word)
        previousPreviousWord = previousWord
        previousWord = word
        val record = LearnRecord(word, context, contextContext, LearnOutcome.LEARNED)
        rememberForBackspaceUnlearn(record)
        noteFieldLearning(record)
        return true
    }
    
    /**
     * A contact name ([contactNameLexicon]) the active on-disk dictionary does not know. Such a name is
     * never learned, neither as a word nor as n-gram context ([learningContext]), so the address book
     * never reaches the learned store or backups.
     */
    private fun isContactOnlyName(word: String): Boolean = contactNameLexicon.isNameOnly(word, dictionaryStore)

    private fun learningContext(word: String?): String? = contactNameLexicon.learningContext(word, dictionaryStore)
    
    private fun onSuggestionClicked(item: SuggestionController.DisplayItem) {
        val ic = currentInputConnection ?: return
        // The bar has not caught up with the composing text yet (its hot pass is still running), so a word
        // chip on it belongs to an earlier text - e.g. a next-word prediction after the next word's first
        // letter. The synchronous pipeline never showed such a chip; ignore the tap rather than replace the
        // typed text with it. The current chips land within milliseconds.
        if (hotPassPendingInput != null && hotPassPendingInput == composing.toString() &&
            item.kind in STALE_BAR_WORD_KINDS
        ) {
            return
        }
        if (item.kind in COUNTED_KINDS && settings.llmEnabled && llmModelStamp != 0L) {
            llmStatistics.add(LlmStatistics.Count.TAPS to 1L, LlmStatistics.Count.LLM_TAPS to if (item.fromLlm) 1L else 0L)
        }
        clearUndo()
        pendingMergeChar = null
        // D-617: a chip tap never flows through finalizeAndCommit, so an open hyphen-compound chain
        // (typed "Trogata-" still waiting for its closing segment) must be resolved here and now -
        // dropped for every tap that does not land a word after the open hyphen, closed with the
        // committed word where one does (the word-committing branches below call
        // closeHyphenChainOnTap with the captured chain). Cleared first, so even an early-return
        // branch can never leave the chain open across the tap - the reported class: the chain
        // stayed open across the habitual "Team" chip tap after "Trogata-", and the NEXT committed
        // word silently closed it as an invented compound ("Trogata-bitte" / "Trogata-Elena", both
        // promoted at HYPHEN_COMPOUND_LEARN_THRESHOLD and never typed with a hyphen by anyone),
        // while the intended "Trogata-Team" never learned at all.
        val openHyphenChain = hyphenChain.toList()
        hyphenChain.clear()
        // D-621: captured while composing still holds the tap-time state - a NORMAL tap with empty
        // composing is definitionally a next-word prediction acceptance (D-43's own path, incl. the
        // D-410/D-376 time and speed-unit suggestions). Everything the commit below does wipes the
        // discriminator (clearComposing), so this is the only moment to know it.
        val nextWordAcceptance = composing.isEmpty() && item.kind == SuggestionController.Kind.NORMAL
        when (item.kind) {
            // S-06: keep exactly what was typed and cancel the pending autocorrect for this occurrence.
            SuggestionController.Kind.VERBATIM -> {
                val typed = composing.toString()
                // D-618: the verbatim tap commits like any chip acceptance - the kept word plus the
                // context-aware trailing space. suggestionTrailingSpace is evaluated BEFORE the
                // finishComposingText below (it reads composing + the document around the caret, exactly
                // when NORMAL/COMPOUND evaluate it before their own commit): no space mid-text or when
                // whitespace/'-'/space-eating punctuation already follows, so the kept word never glues
                // or doubles a separator.
                val trailingSpace = suggestionTrailingSpace(ic)
                val spelling = typedSpelling(typed)
                ic.finishComposingText()
                if (trailingSpace.isNotEmpty()) {
                    ic.commitText(trailingSpace, 1)
                }
                clearComposing()
                controller.declineAutocorrect()
                // S-06: repeated verbatim confirmation is a learning signal (cf. B-03).
                learnWord(typed, spelling)
                // D-617: the verbatim word landed directly after an open hyphen exactly like a
                // manually typed close would ("Trogata-" + verbatim-kept "Team" reads
                // "Trogata-Team" in the field) - the chain closes with it, never leaking into a
                // later unrelated word.
                closeHyphenChainOnTap(typed, openHyphenChain)
                // D-618: the same post-commit steps every chip acceptance runs: an immediately
                // following punctuation removes the space we just added (D-29), the commit's own
                // onUpdateSelection echo must not reset that flag (D-123's reclaim guard), and the
                // next word gets the sentence-start shift treatment.
                pendingSuggestionSpace = trailingSpace.isNotEmpty()
                // D-670: this just-written trailing space is a valid "first space" of the double-space
                // gesture - a fast Space press right after it converts it (see DoubleSpacePeriodPolicy).
                if (trailingSpace.isNotEmpty()) noteSpaceWritten()
                suppressNextReclaimSpaceReset = true
                armShiftForNextWord(ic)
                clearSuggestions()
            }
            
            // Complete the token with the chosen word (cased per §6) and start a new one.
            SuggestionController.Kind.NORMAL -> {
                // D-144/D-183/D-201/D-369: applying a suggestion mid-text (the composing token sits
                // before real, already-typed text) must not grow a space into text that already needs
                // none right there - checked against the document's current state, before either branch
                // below replaces the composing span, since the real text immediately following it is
                // untouched by that replace. Hoisted above the D-122 branch split below - both branches
                // need the identical check, and it depends only on composing/composingCursor/the
                // document, never on item.word. See suggestionTrailingSpace()'s own KDoc for exactly what
                // "already needs none" covers.
                val trailingSpace = suggestionTrailingSpace(ic)
                // D-122: a suggestion word containing a space can only be the mid-word connector-split
                // candidate (see midWordConnectorSplitSuggestion) - no other suggestion source in this
                // codebase ever produces a multi-word candidate - so it needs applySplit()'s own per-half
                // capitalisation and undo/learn wiring, not the single-word path below.
                if (item.word.contains(' ')) {
                    // D-617: the chain was already dropped in onSuggestionClicked's head - a
                    // multi-word split chip is never a single hyphen-chain closing segment.
                    applyMidWordSplitSuggestion(ic, item.word, trailingSpace)
                    return
                }
                // D-238: the position-1 A-06 merge-suggestion chip (autocorrect disabled, see
                // refreshSuggestions()) is a single word, unlike the split chip above, so it cannot be told
                // apart from an ordinary dictionary completion by shape - re-derive the merge fresh from
                // pendingMergeChar/previousWord (cheap, deterministic) and only take this branch when it
                // actually reproduces the exact tapped text, mirroring how the split branch above also
                // trusts the tapped text rather than any separately cached state.
                val mergeChar = pendingMergeChar
                if (mergeChar != null) {
                    val merged = tokenRepair.tryMerge(previousWord, mergeChar, composing.toString())
                    if (merged != null && capitalisation.capitalise(merged, contextFor(merged)) == item.word) {
                        pendingMergeChar = null
                        applyMerge(ic, merged, trailingSpace)
                        notifySuggestionAccepted(item.word)
                        armShiftForNextWord(ic)
                        return
                    }
                }
                // D-440-followup: the exact same bug as showSuggestions()'s own D-440 fix, an independent
                // second call site - a next-word-prediction chip's item.word already comes fully resolved
                // from canonicalWordFor() (composing is empty, nothing was typed to derive casing from), so
                // re-running it through capitalise() here hit the identical "explicitFirstUpper meaningless
                // with nothing typed" fallthrough and silently re-lowercased an already-correct casing right
                // before committing it - confirmed from a real device report (tapping the correctly-cased
                // "Fröhlich"/"Grüße" chip still inserted "fröhlich"/"grüße"). Only an ordinary typing-time
                // candidate (composing non-empty) still needs fresh derivation here.
                // D-503 (v1.2.86): a PINNED continuation is exempt too, and now also mid-word - the typed
                // prefix only selected the partner and says nothing about its casing, so item.word's
                // canonical casing is what commits ("Liebe gr" + tap = "Grüße", never the ambiguous-noun
                // lower-case default). What is shown and what commits stay identical (D-196), since
                // showSuggestions()'s own matching exemption above renders the same canonical text.
                val word = if (composing.isNotEmpty() && !item.pinned) {
                    capitalisation.capitalise(item.word, contextFor(composing.toString()))
                } else {
                    item.word
                }
                ic.commitText(word + trailingSpace, 1)
                clearComposing()
                learnWord(word)
                // D-617: the tap landed word + trailing space after an open hyphen exactly like a
                // manual finalizeAndCommit would - the chain closes with the committed word (the
                // habitual "Trogata-" + chip "Team" flow finally learns "Trogata-Team", the same
                // event a manual typing close always was).
                val compoundRecord = closeHyphenChainOnTap(word, openHyphenChain)
                // D-88: tapping a bar suggestion is always an accepted suggestion, regardless of whether it
                // happens to match what was typed.
                notifySuggestionAccepted(word)
                // D-621: this tap accepted a next-word prediction - armed AFTER the commit's own tick
                // (learnWord/noteWordCommitted ran above), so the accepting commit never counts toward
                // the fresh tip; showNextWordPredictions below renders the takeover in the same beat.
                if (nextWordAcceptance) {
                    maybeArmNextWordTip()
                }
                // D-43: after accepting a bar word, predict the next one so the flow continues.
                // D-617: a fresh compound promotion from the chain close outranks the word's own,
                // mirroring finalizeAndCommit's own priority.
                showNextWordPredictions(compoundRecord?.word?.takeIf { compoundRecord.outcome == LearnOutcome.PROMOTED })
                // D-29: arm the trailing space added here so an immediately following punctuation removes
                // it - only when a space was actually added above; a pre-existing one mid-text is real
                // document content, not ours to eat.
                pendingSuggestionSpace = trailingSpace.isNotEmpty()
                // D-670: and the same just-written trailing space is a valid "first space" of the
                // double-space gesture - a fast Space press right after it converts it.
                if (trailingSpace.isNotEmpty()) noteSpaceWritten()
                // D-123: this commitText() above will generate its own onUpdateSelection callback shortly,
                // which - composing already empty by then - calls reclaimWordAtCaret(); guard it against
                // clearing the flag just armed, since that callback is only the echo of this very commit,
                // not a genuine subsequent tap elsewhere.
                suppressNextReclaimSpaceReset = true
                armShiftForNextWord(ic)
            }
            
            // B-03/D-289: accepts a proactively-suggested hyphen-compound (hyphenCompoundSuggestion()).
            // Unlike every other suggestion kind, this arms its own dedicated undo window (see
            // performAutocorrectUndo()'s own undoWasCompound branch) - a design decision, since a proactive
            // completion is a bigger, more surprising insertion than an ordinary suggestion tap, so an
            // immediate "take it back" affordance is worth the exception. item.word is already correctly
            // cased exactly as learned - never re-run through capitalisation.capitalise(), which assumes a
            // single, plain word, not a multi-segment compound.
            SuggestionController.Kind.COMPOUND -> {
                val priorComposing = composing.toString()
                // D-144/D-183/D-369: identical check the NORMAL branch above already uses - see
                // suggestionTrailingSpace()'s own KDoc.
                val trailingSpace = suggestionTrailingSpace(ic)
                ic.commitText(item.word + trailingSpace, 1)
                clearComposing()
                // D-617: the accepted compound supersedes any open chain's pending segments - the
                // whole hyphen-joined word is what landed, nothing of the old chain remains to
                // close (the chain was already dropped in onSuggestionClicked's head).
                val learnRecord = learnHyphenCompound(item.word)
                notifySuggestionAccepted(item.word)
                undoTyped = priorComposing
                undoCommitted = item.word
                undoDelimiter = trailingSpace
                undoWasSplit = false
                undoWasCompound = true
                undoWasFusion = false
                undoLearnRecords = listOf(learnRecord)
                undoRawCorrection = null
                showNextWordPredictions()
                pendingSuggestionSpace = trailingSpace.isNotEmpty()
                // D-670: a valid "first space" of the double-space gesture, exactly like the
                // ordinary chip acceptance above.
                if (trailingSpace.isNotEmpty()) noteSpaceWritten()
                suppressNextReclaimSpaceReset = true
                armShiftForNextWord(ic)
            }
            
            // D-677: replaces the shortcut with its text. Like a COMPOUND tap it can be taken back by Backspace, and nothing is learned.
            // The context ends here, as the next word does not follow the word before the shortcut.
            SuggestionController.Kind.SNIPPET -> {
                val snippet = composingSnippet()
                if (snippet != null) {
                    val shortcut = composing.toString()
                    // No space behind it: the text is finished as saved, and often a full stop or a new line follows.
                    ic.commitText(snippet.expansion, 1)
                    finishedText = snippet.expansion
                    clearComposing()
                    previousWord = null
                    previousPreviousWord = null
                    notifySuggestionAccepted(snippet.chipLabel)
                    undoTyped = shortcut
                    undoCommitted = snippet.expansion
                    undoDelimiter = ""
                    undoWasSplit = false
                    undoWasCompound = true
                    undoWasFusion = false
                    undoLearnRecords = emptyList()
                    undoRawCorrection = null
                    maybeArmFeatureTip(FeatureTipId.SNIPPETS, getString(R.string.d677_tip_snippet_chip))
                    showNextWordPredictions()
                    pendingSuggestionSpace = false
                    armShiftForNextWord(ic)
                }
            }
            
            // D-404-followup: accepts one of ambiguousCasingChips()'s own dual-casing chips - item.word
            // already carries its own deliberately forced casing (see that function's own KDoc for why it
            // must never be re-run through capitalisation.capitalise(), which would derive a different
            // casing from context and silently discard the very choice this chip exists to offer).
            // Otherwise mirrors the ordinary NORMAL tap exactly (learn, notify, next-word predictions, arm
            // Shift) - an ordinary suggestion pick, not the "bigger, more surprising insertion" COMPOUND's
            // own dedicated undo window exists for.
            SuggestionController.Kind.AMBIGUOUS_CASE -> {
                // D-144/D-183/D-369: identical check the NORMAL branch above already uses - see
                // suggestionTrailingSpace()'s own KDoc.
                val trailingSpace = suggestionTrailingSpace(ic)
                ic.commitText(item.word + trailingSpace, 1)
                clearComposing()
                learnWord(item.word)
                // D-617: same chain close as the NORMAL branch - the casing chip commits a real
                // word + space, exactly a manual close when a chain is open.
                closeHyphenChainOnTap(item.word, openHyphenChain)
                notifySuggestionAccepted(item.word)
                showNextWordPredictions()
                pendingSuggestionSpace = trailingSpace.isNotEmpty()
                // D-670: a valid "first space" of the double-space gesture, exactly like the
                // ordinary chip acceptance above.
                if (trailingSpace.isNotEmpty()) noteSpaceWritten()
                suppressNextReclaimSpaceReset = true
                armShiftForNextWord(ic)
            }
            
            // D-684: a word of the second language. Nothing is learned, not even as a word pair: the active language's dictionary must
            // not take it up, so the chain of previous words ends here as at the start of a sentence.
            SuggestionController.Kind.SECOND_LANGUAGE -> {
                val trailingSpace = suggestionTrailingSpace(ic)
                ic.commitText(item.word + trailingSpace, 1)
                clearComposing()
                previousWord = null
                previousPreviousWord = null
                noteWordCommitted()
                notifySuggestionAccepted(item.word)
                showNextWordPredictions()
                pendingSuggestionSpace = trailingSpace.isNotEmpty()
                if (trailingSpace.isNotEmpty()) noteSpaceWritten()
                suppressNextReclaimSpaceReset = true
                armShiftForNextWord(ic)
            }
            
            // D-682: the emoji takes the place of an unfinished word, which is not learned, and stands behind a finished one.
            SuggestionController.Kind.EMOJI_CHIP -> {
                if (emojiAtCaret() != item.word) {
                    // The text has changed since the bar was filled.
                    showSuggestions()
                    return
                }
                if (composing.isEmpty()) {
                    val glues = ic.getTextAfterCursor(1, 0)?.firstOrNull()?.isLetterOrDigit() == true
                    ic.commitText(if (glues) "${item.word} " else item.word, 1)
                } else {
                    val word = glidePendingCommit?.word ?: composing.toString()
                    glidePendingCommit = null
                    glideFinalPass = null
                    ic.commitText(item.word, 1)
                    clearComposing()
                    val before = ic.getTextBeforeCursor(EmojiReplacement.LOOKBACK + item.word.length, 0)?.toString().orEmpty()
                    if (before.endsWith(item.word)) {
                        emojiReplacement = EmojiReplacement(word, item.word, before.removeSuffix(item.word))
                    }
                }
                pendingSuggestionSpace = false
                notifySuggestionAccepted(item.word)
                if (!incognitoEffective) {
                    recordEmojiUse(item.word)
                }
                suppressNextReclaimSpaceReset = true
                clearSuggestions()
            }
            
            // §38 (reverted from D-36 / D-60's commitText()): fires the editor's own native paste action
            // instead of committing the clipboard text directly, so an app whose paste handling does
            // something beyond plain text insertion (e.g. a notes app splitting pasted lines into separate
            // list entries the way it would for the user's own long-press "Paste") sees that too - a plain
            // commitText() call looks like nothing more than fast typing to such an app. D-36 / D-60's two
            // original objections to this: (1) performContextMenuAction(paste) is not honoured by every
            // field, silently doing nothing there - still true, and not fixed here; accepted as a known risk
            // now that the Notes-app benefit outweighs it. (2) it races an immediate clearClipboard() - the
            // field often read an already-emptied clipboard - fixed by delaying the clear instead
            // (scheduleClipboardClear(), §38), long enough for the target's async paste handling to have
            // actually read the clipboard first. Non-sensitive content is no longer cleared at all (only a
            // password, or anything else the copying app flagged sensitive, ever gets cleared - see
            // isSensitiveClip()).
            SuggestionController.Kind.CLIPBOARD -> {
                val clip = readableClip()?.takeIf { it.itemCount > 0 }
                val text = clip?.getItemAt(0)?.coerceToText(this)
                if (!text.isNullOrEmpty()) {
                    ic.performContextMenuAction(android.R.id.paste)
                    if (isSensitiveClip(clip)) {
                        scheduleClipboardClear(text.toString())
                    }
                }
                clearSuggestions()
            }
            
            // D-266: unlike Kind.CLIPBOARD above, these commit only an extracted substring - a native
            // paste has no way to paste part of the clipboard, so `commitText()` is the only option here.
            SuggestionController.Kind.CLIPBOARD_FIRST_LINE -> {
                commitClipboardExtraction(ic, ClipboardExtraction::firstLine)
                clearSuggestions()
            }
            
            SuggestionController.Kind.CLIPBOARD_FIRST_CODE -> {
                commitClipboardExtraction(ic, ClipboardExtraction::firstCode)
                clearSuggestions()
            }
            
            
            // D-142: commits the tapped credential value exactly as stored - never §6-capitalised, and
            // reinforced in the credential store, never the ordinary dictionary (learnWord). item.word is
            // always the *whole* intended value (e.g. a full "local@domain" completion), but the field may
            // already hold several already-committed fragments of it (commitVerbatimFieldFragment commits
            // each `.`/`@`/`-`/`_` as its own delimiter) plus whatever is still composing - all of that is
            // deleted first, so the tap replaces the value typed so far instead of appending after it.
            SuggestionController.Kind.CREDENTIAL -> {
                ic.finishComposingText()
                clearComposing()
                val address = addressBefore(ic)
                val existing = address ?: ic.getTextBeforeCursor(CREDENTIAL_LOOKBACK, 0)?.toString()
                    ?.takeLastWhile { !it.isWhitespace() }.orEmpty()
                if (existing.isNotEmpty()) {
                    ic.deleteSurroundingText(existing.length, 0)
                }
                ic.commitText(item.word, 1)
                val actualKind = if (item.word.contains('@')) LoginFieldKind.EMAIL else loginFieldKind
                if (address == null || settings.saveCredentials) {
                    CredentialStore.learn(this, item.word, actualKind)
                }
                credentialCaptured = address == null
                clearSuggestions()
            }
            
            // D-488: the explicit confirm - the ONLY tap that ever leads to a blacklist write from the
            // keyboard surface (see settleBlacklistConfirmation for what it writes).
            SuggestionController.Kind.BLACKLIST_CONFIRM -> confirmBlacklistConfirmation()
            
            // D-606: the explicit keep - the mirror image of the tap above with the opposite polarity:
            // the entry was already written, so this tap only confirms the status quo (the mirror of
            // "the tap is the only write" is "the drag-down is the only unlearn").
            SuggestionController.Kind.LEARNED_CAPS_CONFIRM -> keepCapsLearnConfirmation()
            
            // D-666: the favorites-delete confirmation - the one write the armed chip waits for.
            // item.word is the armed emoji (the chip's text is built around it), so a stale render
            // tapping a chip for an already-discarded arming finds no pending entry and does nothing.
            SuggestionController.Kind.FAVORITE_DELETE -> confirmFavoriteDelete()
            
            SuggestionController.Kind.CLIP_PIN,
            SuggestionController.Kind.CLIP_UNPIN,
            SuggestionController.Kind.CLIP_DELETE,
            SuggestionController.Kind.CLIP_CLEAR -> runClipAction(item.kind)
            
            SuggestionController.Kind.PROOFREAD_UNDO -> undoProofreading()
            
            // D-247: purely informational + a drag target (see SuggestionBarView's own two-zone handling) -
            // a plain tap commits nothing; it just dismisses the confirmation back to ordinary predictions,
            // matching "if you do nothing, it stays learned" (doing nothing includes tapping it away).
            SuggestionController.Kind.LEARNED -> {
                showNextWordPredictions()
            }
            
            // D-317: item.word/item.text are both the emoji itself (updateEmojiSearchResults()) - commit it
            // exactly like an ordinary emoji-panel grid tap, then leave search mode the same safe way the
            // cancel button does.
            SuggestionController.Kind.EMOJI_SEARCH_RESULT -> {
                commitEmoji(item.word)
                exitEmojiSearch()
                // D-620: the first result landed and the ordinary pipeline is back - the proof-of-value
                // moment (Nutzer-Call §4 call 2: the result, not the mode entry).
                maybeArmEmojiSearchTip()
            }
            
            // D-318: purely informational (the query typed so far) - a tap does nothing, mirroring LEARNED.
            SuggestionController.Kind.EMOJI_SEARCH_QUERY -> Unit
            
            // D-346: purely informational placeholder - a tap does nothing.
            SuggestionController.Kind.LOADING -> Unit
            
            // D-562/D-563: the feature-tip chip's tap - dismiss and bring the ordinary next-word
            // predictions right back (the same restore the LEARNED branch runs). Nothing is ever
            // committed by a tip, and the head-of-function clearUndo() is as harmless here as it is
            // for LEARNED; the open hyphen chain dropped in the head stays dropped, exactly the
            // D-617 contract every early-return branch already lives with.
            SuggestionController.Kind.FEATURE_TIP -> {
                val tip = featureTips.active?.id
                featureTips.onTap()
                showNextWordPredictions()
                if (tip == FeatureTipId.LLM_PROMOTION) {
                    openLlmPromotion()
                }
            }
            
            // D-414-followup: migrated from the extra row's own button - the identical, always-immediate,
            // suppression-bypassing reclaim a tap there used to perform.
            SuggestionController.Kind.RECLAIM -> reclaimWordAtCaret()
            
            // D-401: purely informational (the gesture's own explanation text) - a tap does nothing.
            SuggestionController.Kind.CURSOR_CONTROL_HINT -> Unit
            
            // D-401-followup: the explicit "done" chip - ends the gesture the same way the grace-window
            // timeout or a Stage 2 release already do (dismissCursorControl() is a no-op if the gesture
            // somehow already ended, e.g. a stale tap racing the timeout).
            SuggestionController.Kind.CURSOR_CONTROL_DONE -> keyboardView?.dismissCursorControl()
            
            // D-536: the pinned glide candidate is the pending word's explicit "accept now". The
            // stroke's release deliberately left the word uncommitted (a correctable composing
            // preview), and this tap commits the resolved word immediately instead of waiting for
            // the next word boundary - the release's own resolution (casing incl. the Shift spend,
            // the learn flag) commits verbatim, never a re-derivation: the word the user saw is the
            // word that lands. A tap with nothing pending (a stale tap from the stroke itself, which
            // could never reach its own chip - D-495) does nothing.
            SuggestionController.Kind.GLIDE_CANDIDATE -> {
                val pending = glidePendingCommit
                if (pending != null) {
                    glidePendingCommit = null
                    val trailingSpace = suggestionTrailingSpace(ic)
                    ic.commitText(pending.word + trailingSpace, 1)
                    clearComposing()
                    if (pending.learn) {
                        learnWord(pending.word)
                    }
                    // D-617: the glide release's word landed after an open hyphen exactly like a
                    // manual close - the chain resolves with it (learning is independent of the
                    // pending word's own learn flag: the compound event is the chain's own).
                    closeHyphenChainOnTap(pending.word, openHyphenChain)
                    notifySuggestionAccepted(pending.word)
                    pendingSuggestionSpace = trailingSpace.isNotEmpty()
                    // D-670: this just-written trailing space is a valid "first space" of the
                    // double-space gesture - a fast Space press right after it converts it.
                    if (trailingSpace.isNotEmpty()) noteSpaceWritten()
                    suppressNextReclaimSpaceReset = true
                    diag(
                        "AdaptKeyGlide",
                        "accept: word=${pending.word} learned=${pending.learn} trailingSpace=${trailingSpace.isNotEmpty()}"
                    )
                    showNextWordPredictions()
                    armShiftForNextWord(ic)
                }
            }
            
            // D-657: a time completion chip replaces the just-typed digit run (or its dot spelling)
            // before the caret with the formatted clock time. The match is re-derived fresh from the
            // lookback at tap time - the merge branch's own trust pattern - and the branch only fires
            // when the tapped text is one of the chips the CURRENT lookback still produces, so a stale
            // tap can never rewrite unrelated text (the chips are deliberately not in
            // STALE_BAR_WORD_KINDS: they act on committed text, not composing, and this re-derivation
            // is their own staleness guard). Nothing is learned: the digits were never a word and the
            // chip must not teach the dictionary a time format. The A-07 undo window arms in the
            // COMPOUND shape - undoTyped is the digit run, which must never be re-learned as a word on
            // revert, exactly like a compound's partial prefix; previousWord/previousPreviousWord never
            // advanced for a standalone digit run in the first place, so the compound branch's context
            // restore is the exact right shape. The open hyphen chain deliberately stays dropped (the
            // head already cleared it): a time chip closing a hyphen ("Trogata-0825") is not a compound
            // worth learning. Both chip families commit identically - only the text differs - so one
            // branch serves TIME_COMPLETION and TIME_COMPLETION_BARE.
            SuggestionController.Kind.TIME_COMPLETION, SuggestionController.Kind.TIME_COMPLETION_BARE -> {
                val beforeCursor = ic.getTextBeforeCursor(TIME_LOOKBACK, 0)
                if (beforeCursor != null) {
                    val suffixWord = LanguageRulesRegistry.rulesFor(activeLanguage).timeSuggestionWord()
                    val result = TimeCompletion.completionFor(beforeCursor, suffixWord)
                    if (result != null && result.chips.any { it.text == item.word }) {
                        val trailingSpace = suggestionTrailingSpace(ic)
                        val typedRun = beforeCursor.takeLast(result.replaceLength).toString()
                        ic.deleteSurroundingText(result.replaceLength, 0)
                        ic.commitText(item.word + trailingSpace, 1)
                        undoTyped = typedRun
                        undoCommitted = item.word
                        undoDelimiter = trailingSpace
                        undoWasSplit = false
                        undoWasCompound = true
                        undoWasFusion = false
                        undoLearnRecords = emptyList()
                        undoRawCorrection = null
                        notifySuggestionAccepted(item.word)
                        // D-657: the digit-run state ends with the acceptance - the takeover field must
                        // not re-assert the consumed chips on the next render (showNextWordPredictions
                        // below renders the ordinary bar).
                        timeCompletionItems = null
                        pendingSuggestionSpace = trailingSpace.isNotEmpty()
                        // D-670: a valid "first space" of the double-space gesture, exactly like the
                        // ordinary chip acceptance above.
                        if (trailingSpace.isNotEmpty()) noteSpaceWritten()
                        suppressNextReclaimSpaceReset = true
                        showNextWordPredictions()
                        armShiftForNextWord(ic)
                    }
                }
            }
            
            // D-674: the calculator chip's tap inserts the formatted result right after the
            // committed '=', honoring the whitespace the user typed behind it (the mirror rule
            // lives in MathTerm.anchor). The anchor is re-derived fresh from the lookback - a
            // stale render can never commit. Nothing is learned and no A-07 window arms: the
            // insertion is plain committed text, deletable by ordinary backspace. The error chip
            // (÷0/∞/NaN) is informational: a tap dismisses it and the text stays untouched.
            SuggestionController.Kind.CALC_EVAL -> {
                val chip = calcEvalChip
                if (chip != null) {
                    val anchor = ic.getTextBeforeCursor(MathTerm.LOOKBACK, 0)?.toString()
                        ?.let { MathTerm.anchor(it, chip.term) }
                    if (anchor == null) {
                        calcEvalChip = null
                    } else if (chip.formatted == null) {
                        calcEvalChip = null
                        showNextWordPredictions()
                    } else {
                        ic.commitText(anchor.insertionPrefix + chip.formatted, 1)
                        calcEvalChip = null
                        showNextWordPredictions()
                    }
                }
            }
        }
    }
    
    /**
     * D-29: whether [delimiter] is a punctuation mark that should absorb the trailing space left by an
     * accepted suggestion (sentence / clause punctuation, not a space, newline or opening bracket).
     * 
     * @param delimiter the committed delimiter
     * @return true when it should eat a preceding accepted-suggestion space
     */
    private fun isSpaceEatingPunctuation(delimiter: String): Boolean {
        return delimiter.length == 1 && delimiter[0] in SPACE_EATING_PUNCTUATION
    }
    
    /**
     * D-369: the trailing space to append when a suggestion chip is accepted mid-text (the composing
     * token sits before real, already-typed text) - "" when the real document text immediately
     * following the token already makes one unwanted, " " otherwise. "Unwanted" covers three cases:
     * genuine whitespace already there (D-144/D-183, the original check); punctuation that must hug the
     * word with no space in front of it, the same set [isSpaceEatingPunctuation] already uses for the
     * mirror-image case (eating a space just inserted, once that punctuation is typed afterwards); and a
     * hyphen (B-01) - a token reclaimed directly before an existing hyphen-compound continuation must
     * never grow a space into the middle of it. D-183: a D-62 mid-word reclaim leaves the real cursor
     * *inside* the composing token, not at its end - the remaining-composing-chars skip lands the check
     * on the real document position right after the whole token regardless of where inside it the tap
     * happened.
     * 
     * @param ic the current input connection
     * @return " " when a real trailing space belongs here, "" when the position already needs none
     */
    private fun suggestionTrailingSpace(ic: InputConnection): String {
        val remainingComposingChars = composing.length - composingCursor
        val nextChar = ic.getTextAfterCursor(remainingComposingChars + 1, 0)?.getOrNull(remainingComposingChars)
        val alreadySpaced = nextChar != null &&
            (nextChar.isWhitespace() || nextChar == '-' || isSpaceEatingPunctuation(nextChar.toString()))
        return if (alreadySpaced) "" else " "
    }
    
    private fun captureTokenContext(ic: InputConnection) {
        val before = ic.getTextBeforeCursor(MAX_CONTEXT_LOOKBACK, 0)?.toString() ?: ""
        tokenSentenceStart = SentenceBoundary.isSentenceStart(before, settings.commaLineNotSentenceStart, settings.abbreviations)
        tokenAfterHyphen = before.endsWith("-")
        // D-373: only meaningful directly after a hyphen - see SentenceBoundary.previousHyphenSegment()'s
        // own KDoc and CapitalisationEngine.previousSegmentPropagates() for how these two are used.
        val previousSegment = if (tokenAfterHyphen) {
            SentenceBoundary.previousHyphenSegment(before, settings.commaLineNotSentenceStart, settings.abbreviations)
        } else {
            null
        }
        tokenPreviousHyphenSegment = previousSegment?.first
        tokenPreviousHyphenSegmentAtSentenceStart = previousSegment?.second == true
        // D-373-followup: live-arms Shift too, mirroring CapitalisationEngine's own commit-time propagation
        // - the first fix only ever changed the eventual committed casing, never what the keyboard shows
        // armed while the word is still being typed. Scoped to the non-sentence-start branch only,
        // deliberately: that one needs no dictionary lookup at all (the identical raw signal
        // CapitalisationEngine.previousSegmentPropagates() itself uses for that branch), while the
        // sentence-start branch needs the real dictionary noun/proper-noun check and stays commit-time-only
        // for now - exactly like B-02's own pre-existing proper-noun exception already was, silently
        // capitalising at commit without ever live-arming Shift either.
        tokenShiftLiveArmed = tokenPreviousHyphenSegment != null && !tokenPreviousHyphenSegmentAtSentenceStart &&
            tokenPreviousHyphenSegment?.firstOrNull()?.isUpperCase() == true && !isVerbatimField && EmailTokenPolicy.addressBefore(before) == null
        if (tokenShiftLiveArmed) {
            keyboardView?.shifted = true
            // D-404-followup: also arms the C-07 grace guard - a hyphen-chain segment capitalising only
            // because the previous one was explicitly capitalised ("Bahnhof-Nord") is exactly the same
            // "surprising, app-imposed arm the user did not consciously choose for *this* word" shape
            // isGuardedArm() already protects for a CAP_WORDS field, confirmed directly with the user as the
            // motivating case. Set unconditionally here rather than via ShiftGrace.isGuardedArm() - that
            // helper's own capsMode/sentenceStart signature does not apply to this trigger at all, this arm
            // is guarded by construction whenever it fires.
            shiftGuardedArm = true
            shiftArmTime = SystemClock.uptimeMillis()
        }
        tokenContextBefore = before
    }
    
    /** Which language's dictionary a token should use, and whether autocorrect must be held back. */
    private data class DictChoice(val language: Language, val suppressAutocorrect: Boolean)
    
    /**
     * A-03 / D-106 stage 1 / D-280: chooses the dictionary for the recent [context]. A non-Latin active
     * language (D-450-followup: generalised from a Greek-only check - see [LayoutRegistry.NON_LATIN_LANGUAGES])
     * and English mode (an explicit G-01 language choice now, promoted from an auto-detected-only fallback)
     * force their own lexicon unconditionally; otherwise the detector decides while whichever *other*
     * language is active (German, or any further installed language reached via [LanguageCycle]) - a
     * confidently English context uses the English lexicon, a confidently other-foreign context (one the
     * classifier's own limited [languageClassifier] profiles cannot place at all, e.g. French while it is
     * not the active language) keeps the active store but holds back autocorrect so the text is left as
     * typed, and everything else stays on the active language. D-280: generalised from an originally
     * German-literal fallback to [activeLanguage] itself - the classifier only ever distinguishes German
     * from English regardless of which other language is actually active, so this must route to whatever
     * *is* active rather than assuming it is always German. Conservative by construction (see
     * [LanguageClassifier.isForeign]).
     * 
     * D-450-followup: the non-Latin branch below is NOT "these languages can never be auto-switched away
     * from" in general - it is "[languageClassifier]'s own n-gram profiles are exclusively Latin-script and
     * its [LanguageClassifier.isForeign] guard specifically measures GERMAN's own margin, so consulting
     * either one while a non-Latin language is active would compare that script's text against a mechanism
     * that has nothing meaningful to say about it - almost certainly misfiring rather than helping." That
     * reasoning still holds for Greek (no sibling script exists to compare it against), but no longer for
     * [LayoutRegistry.Script.CYRILLIC]: Serbian, Russian, and Ukrainian are three real, distinct
     * [de.froehlichmedia.adaptkey.keyboard.LayoutKind]s sharing one script (see [LayoutRegistry.scriptFor]),
     * and once real `language_profiles.tsv` trigram data existed for all three (D-450-followup's own
     * Russian/Ukrainian dictionary rounds, plus Serbian's own profile built specifically to unblock this),
     * [cyrillicClassifier] - the same generic [LanguageClassifier] mechanism [languageClassifier] already
     * uses, just constructed from [LayoutRegistry.CYRILLIC_LANGUAGES]'s own profiles only, mirroring
     * [ScriptDetector]'s existing Greek-fraction fast path's spirit (script-scoped comparison) rather than
     * its literal mechanism (there is no cheap character-set test that tells Russian from Ukrainian the way
     * Greek's own disjoint alphabet does, so this needs the real n-gram distance, not a fast path) - became
     * buildable and now IS consulted below, exactly like English is for the Latin branch. A confident result
     * for a DIFFERENT, currently-INSTALLED Cyrillic sibling routes this token to it (mirroring the English
     * case's own `suppressAutocorrect = false` - the sibling's own dictionary is perfectly usable, nothing
     * about this text is actually foreign to that language); everything else - Greek, an uninstalled
     * sibling, or [cyrillicClassifier] itself returning [Language.UNKNOWN] (too little text, or genuinely
     * ambiguous between siblings) - falls through to trusting the active language, unchanged from before.
     *
     * D-684: at [ForeignWordLevel.CORRECT] every word belongs to the active language, among Cyrillic siblings as well.
     */
    private fun resolveDict(context: String): DictChoice {
        if (!settings.foreignWordLevel.isProtecting) {
            return DictChoice(activeLanguage, suppressAutocorrect = false)
        }
        if (activeLanguage in LayoutRegistry.CYRILLIC_LANGUAGES) {
            val sibling = cyrillicClassifier.classify(LanguageClassifier.lastWords(context, LANGUAGE_WINDOW))
            if (sibling.language != activeLanguage && sibling.language in LayoutRegistry.CYRILLIC_LANGUAGES &&
                sibling.confidence >= CYRILLIC_SIBLING_MARGIN && providers.containsKey(sibling.language)
            ) {
                return DictChoice(sibling.language, suppressAutocorrect = false)
            }
            return DictChoice(activeLanguage, suppressAutocorrect = false)
        }
        if (activeLanguage in LayoutRegistry.NON_LATIN_LANGUAGES) {
            return DictChoice(activeLanguage, suppressAutocorrect = false)
        }
        if (activeLanguage == Language.ENGLISH) {
            return DictChoice(Language.ENGLISH, suppressAutocorrect = false)
        }
        if (!languageClassifier.isForeign(context)) {
            return DictChoice(activeLanguage, suppressAutocorrect = false)
        }
        val best = languageClassifier.classify(LanguageClassifier.lastWords(context, LANGUAGE_WINDOW)).language
        return if (best == Language.ENGLISH) {
            DictChoice(Language.ENGLISH, suppressAutocorrect = false)
        } else {
            DictChoice(activeLanguage, suppressAutocorrect = true)
        }
    }
    
    /**
     * Re-points the active dictionary pipeline (provider / capitalisation / store / token repair) to the
     * language of the recent [context] (A-03) and returns the full [DictChoice] - the caller reads
     * [DictChoice.suppressAutocorrect] for the autocorrect gate and, since D-130, [DictChoice.language]
     * to track sustained per-token English routing towards a real active-language switch.
     * 
     * D-287: [tokenRepair] was missing from this list entirely - [installStores] only ever bootstraps it
     * onto English (like the other three, but unlike them, nothing ever corrected it afterwards), so A-05/
     * A-06/A-10 silently kept checking every token against the English dictionary no matter which language
     * was actually active. See that field's own KDoc for the full repro and root-cause trace.
     * 
     * @param context the recent text (context before the token plus the token itself)
     * @return the resolved choice for this token
     */
    private fun selectActiveDictionary(context: String): DictChoice {
        val choice = resolveDict(context)
        provider = providers.getValue(choice.language)
        capitalisation = engines.getValue(choice.language)
        dictionaryStore = stores.getValue(choice.language)
        // TokenRepair is stateless, so the instance for an unchanged (language, layout) is reused.
        val repairKey = choice.language to activeLayoutKind()
        if (repairKey != tokenRepairKey) {
            tokenRepair = TokenRepair(
                contactNameStores.getValue(choice.language), LanguageRulesRegistry.rulesFor(choice.language), diacriticFoldingFor(choice.language),
                repairKey.second
            )
            tokenRepairKey = repairKey
        }
        return choice
    }
    
    private fun diacriticFoldingFor(language: Language): DiacriticFolding {
        return diacriticFoldings[language] ?: SettingsStore.loadDiacriticFolding(this, language)
    }
    
    /**
     * D-106 stage 2: whether [token] is a known word in some bundled dictionary other than the one
     * currently active for it - English is always consulted, and so is every other language reachable
     * via the G-01 [LanguageCycle] (currently every bundled language is simultaneously reachable there).
     * A deliberately plain "known anywhere" check, not a cross-language suggestion ranking: an embedded
     * loanword like "Word" is protected from autocorrect exactly like a locally-known word (A-01),
     * instead of being silently corrected to the nearest similarly-spelled active-language word ("wird").
     * 
     * D-157/D-164/D-176: a token blacklisted (A-04) in the *currently active* language's own store waives
     * this shield - originally a short hardcoded exception list ([CROSS_LANGUAGE_CONFUSABLES], now
     * removed), redesigned per direct instruction into a real, data-driven `BlacklistCategory.BUNDLED`
     * entry in the active dictionary itself: "sue" is blacklisted in German so it loses to
     * "sie" while German is active ("due" until D-687, see [ForeignNearMiss]), without touching their own standing as real, fully protected
     * English words the moment English actually becomes the active language for a token - `dictionaryStore`
     * at this point in the call always already reflects [DictChoice.language] (see
     * [selectActiveDictionary]), so the check is inherently scoped to whichever language is active for
     * *this* token, not hardcoded to German - any bundled language could carry its own such entries the
     * same way. Listing a word here does not touch its cross-language *suggestions* or its own-language
     * A-01 protection - only this specific "never autocorrect it away" shield. "ddr" is a different,
     * simpler case entirely - a real German dictionary word that is blacklisted for the ordinary A-01 gate
     * in [DictionarySuggestionProvider.isKnownWord] directly, not through this cross-language path at all;
     * mentioned here only because it is seeded alongside "due"/"sue" in the same place
     * ([installStores]'s `seedBundledBlacklist`).
     * 
     * D-587: the "known" verdict is frequency-scaled - a foreign entry only trips the veto once it
     * is an established word of its language, at least
     * [CorrectionConfidence.VETO_FOREIGN_FREQUENCY] (50). The plain known-anywhere check let the
     * D-106 zensus's residue (34 whitelisted legitimate English words, every EN frequency <= 20)
     * deaden German silent corrections on exactly their own surfaces, and no data-side cure exists
     * for them - pruning would damage real English typing, and raising a real word's frequency to
     * defeat a code-side gate is the wrong tool (D-569's whitelist is their home). Established
     * words keep full protection: the D-164 `sue`/`due` class stays armed at its real frequencies
     * (189/11,775) on top of the blacklist waiver above, and the bar applies per consulted
     * language, so an installed pack's own established word keeps protecting its users. The D-494
     * learning gates below inherit the same verdict deliberately: a rare foreign word typed
     * deliberately and repeatedly now learns into the active store like any other unknown word,
     * instead of staying permanently shielded by a frequency-1 foreign entry.
     * 
     * D-218: [activeLang] is an explicit parameter (defaulting to the live [activeLanguage] field for every
     * existing call site) rather than always reading [activeLanguage] directly, so [pendingCorrectionCandidate]
     * can pass in a value already snapshotted on the main thread before dispatching to the background
     * executor - never racing a later keystroke's own reassignment of that field.
     * 
     * @param token the composing token (any case)
     * @param activeLang the language to treat as "active" for this check
     * @return true when any non-active language's dictionary knows this word as an established
     *         entry (D-587: its own frequency at least [CorrectionConfidence.VETO_FOREIGN_FREQUENCY])
     */
    // D-494 follow-up (review D-496, §515): per-token cache of the cross-language verdict. finalizeAndCommit()
    // runs learnWord() and reinforceFromTier3() back-to-back in the same synchronous commit for the SAME
    // word - AdaptiveLearning.learningSignal returns the committed word itself - so the reinforcement's
    // re-ask would repeat the full scan (blacklist query + isKnownWord/frequencyOf per installed language, all
    // main-thread SQLite) milliseconds after the identical one. Any call for a different token naturally
    // invalidates the cache via the token check at the reader.
    private var knownElsewhereVerdictToken: String? = null
    private var knownElsewhereVerdict = false
    
    private fun knownInOtherLanguage(token: String, activeLang: Language = activeLanguage): Boolean {
        // Main thread only (it writes the verdict cache); background work calls CommitPlanner.knownElsewhere
        // with a PipelineSnapshot instead.
        val known = CommitPlanner.knownElsewhere(token, dictionaryStore, providers, activeLang, settings.foreignWordLevel)
        knownElsewhereVerdictToken = token
        knownElsewhereVerdict = known
        return known
    }
    
    /**
     * D-629b: whether [word] is actually shielded by the D-494 other-language gate. The shield's flood
     * class is a foreign word typed in its OWN bundled casing ("world" beside the English "world") -
     * that still skips the unigram. A mid-sentence DIFFERENTLY-cased typing ("MSCI World" beside the
     * English "world") is a deliberate D-439/D-264 casing override, not a stray foreign word, and must
     * reach the ordinary promotion path: it is the only way the learned entry that the bundle-less
     * next-word branch (D-629) surfaces can ever come to exist, and the W-02 threshold plus the D-606
     * confirmation chip keep one-off slips out. A sentence-start capital is never a casing choice
     * (the pre-armed shift, D-405/D-406 - mirroring the bundled-branch's own D-271 exception), so it
     * stays shielded whatever the casing.
     *
     * Only called after `knownInOtherLanguage(word)` returned true, so the scan below runs for the
     * narrow set of foreign words on an otherwise-native keyboard.
     *
     * @param word the committed token (the casing actually typed)
     * @return true when the token keeps its D-494 unigram shield
     */
    private fun shieldedByOtherLanguageCasing(word: String): Boolean {
        if (tokenSentenceStart) {
            return true
        }
        return stores.any { (language, store) ->
            language != activeLanguage && store.bundledCasingOf(word) == word
        }
    }
    
    private fun contextFor(typed: String): CapitalisationContext {
        // C-07: once the user has deliberately overridden a surprising field mandate for this word, the
        // mandate no longer forces an uppercase; the linguistic rules (sentence start, nouns) still apply.
        val effectiveCaps = if (fieldMandateOverridden) CapsMode.NONE else capsMode
        return CapitalisationContext(
            explicitFirstUpper = typed.firstOrNull()?.isUpperCase() == true,
            sentenceStart = tokenSentenceStart,
            capsMode = effectiveCaps,
            afterHyphen = tokenAfterHyphen,
            previousHyphenSegment = tokenPreviousHyphenSegment,
            previousHyphenSegmentAtSentenceStart = tokenPreviousHyphenSegmentAtSentenceStart
        )
    }
    
    /**
     * Capitalisation context for the second word of an A-05 split: never a sentence start or explicit
     * capital, but still subject to any field mandate (§6) unless the user overrode it (C-07).
     * 
     * @return the context for a split's following part
     */
    private fun followingPartContext(): CapitalisationContext {
        val effectiveCaps = if (fieldMandateOverridden) CapsMode.NONE else capsMode
        return CapitalisationContext(
            explicitFirstUpper = false,
            sentenceStart = false,
            capsMode = effectiveCaps,
            afterHyphen = false
        )
    }
    
    /**
     * Arms Shift for the word about to start, per the field mandate (§6 / C-07), and resets the grace
     * state: records whether the arm is guarded and the time it was armed, and clears any previous
     * override. Called after every commit and when the input view (re)starts.
     */
    private fun armShiftForNextWord(ic: InputConnection) {
        shiftPressed = false
        setAddressActive(addressBefore(ic) != null)
        // D-163: an email address is conventionally lower-case throughout - auto-capitalising the first
        // word (field entry) or the word after every `.`/`-`/`_` segment (every commit) would fight the
        // user constantly. This runs after every commit as well as on field entry, so the one guard here
        // covers the whole field's lifetime, not only its very first word. A manually engaged Caps Lock
        // (D-15) is the user's own explicit choice and is untouched - only the automatic arm is suppressed.
        //
        // D-288: widened from `loginFieldKind == LoginFieldKind.EMAIL` to every field E-01/U-01/P-01 already
        // promise "commit verbatim, no capitalisation transform of any kind" for - the narrower check missed
        // this guard's own actual effect entirely: even though finalizeAndCommit()'s own separate
        // loginFieldKind/urlMode bypass already commits verbatim, an auto-armed Shift key changes what the
        // very *next* raw key press itself produces (isUpperArmed() -> raw.uppercaseChar() in the CHAR
        // handler) - before any composing/commit logic ever runs, so "commit verbatim" alone could not save a
        // URL field's very first character from arriving pre-capitalised (reported directly: a browser
        // address bar auto-capitalising its first letter). Matches the exact
        // [isVerbatimField] condition already used consistently at every
        // other §6-bypass point in this file (finalizeAndCommit, handlePunctuationDelimiter).
        if (isVerbatimField || addressActive) {
            keyboardView?.shifted = false
            keyboardView?.pendingSpaceIndicator = false
            shiftGuardedArm = false
            shiftArmTime = SystemClock.uptimeMillis()
            fieldMandateOverridden = false
            showSuggestions()
            return
        }
        val sentenceStart = sentenceStartBefore(ic)
        // D-500: the C-28 auto-capitalisation switch - a deliberately coarse gate. With it off, no
        // automatic arm is derived in ANY caps mode (field mandates included - their commit-time §6
        // rule-2 handling is unaffected, so an app that demands capitals still gets them). The write is
        // the same write today's mid-sentence derivation already performs, so the D-491/D-335/D-373/D-378
        // one-shot guards ahead of this call keep protecting a manual press exactly as before; D-406's
        // restore half (a deleted uppercase keeps shift lit) never reaches this gate.
        keyboardView?.shifted = ShiftGrace.autoArmAtWordStart(capsMode, sentenceStart, settings.autoCapitalisation)
        shiftGuardedArm = ShiftGrace.isGuardedArm(capsMode, sentenceStart)
        shiftArmTime = SystemClock.uptimeMillis()
        fieldMandateOverridden = false
        updatePendingSpaceIndicator(ic)
        showSuggestions()
    }
    
    /**
     * D-378: [armShiftForNextWord], except when [delimiter] is a recognised opener (see
     * [OPENING_PUNCTUATION]'s own KDoc) - the single choke point every `finalizeAndCommit()`-family commit
     * path re-arms Shift through, so a future new commit branch cannot reintroduce this gap by calling
     * [armShiftForNextWord] directly. D-378 was first fixed only at [finalizeAndCommit]'s own
     * composing-empty branch - too narrow: every other commit branch (split, merge, verbatim, the ordinary
     * word-commit path, the A-07 revert retry) still called [armShiftForNextWord] directly and still
     * clobbered Shift, confirmed by a real device report right after that first, incomplete fix.
     * 
     * D-378-followup (v2): confirmed by a real device log still broken even after the above - this function
     * itself was already correctly leaving Shift untouched at commit time, but [reclaimWordAtCaret]'s own
     * `armShiftForNextWord` call, ~100ms later via the debounced D-62 reactive reclaim (fires because
     * composing is empty right after the opener too), was never taught about the opener at all and silently
     * turned Shift back off. [shiftPreservedAfterOpener] carries the decision forward to that one call site.
     */
    private fun armShiftForNextWordUnlessOpener(ic: InputConnection, delimiter: String) {
        val isOpener = delimiter.length == 1 && delimiter[0] in OPENING_PUNCTUATION
        shiftPreservedAfterOpener = isOpener
        if (!isOpener) {
            armShiftForNextWord(ic)
        }
    }
    
    /**
     * D-416/D-416-followup: mirrors the live deferred-space state on the space bar itself (a quiet visual
     * confirmation that a space is genuinely pending, since nothing is written to the document yet to show
     * it) - the same live check [handlePunctuationDelimiter] itself uses: composing empty (a genuine
     * boundary) and [pendingSentenceMark] resolving a real pending mark right before the cursor.
     * Factored out of [armShiftForNextWord] so it can also be refreshed from [reclaimEnabledRunnable] - a
     * plain caret move away from the punctuation mark (no typing, no commit) previously left the dot lit
     * indefinitely, since nothing else re-evaluates this outside a commit/field-entry. Never armed in a
     * login/URL/no-suggestions field - those bypass A-12's deferred-space mechanism entirely (see
     * [handlePunctuationDelimiter]'s own guard), so the dot would be actively misleading there.
     * 
     * D-370: also stays lit through a closing double-quote (`pendingSentenceMark` sees the mark underneath
     * it) - the space really is still pending at that point, only deferred past the quote, not resolved.
     */
    private fun updatePendingSpaceIndicator(ic: InputConnection) {
        keyboardView?.pendingSpaceIndicator = !isVerbatimField &&
            composing.isEmpty() && selectionCollapsed &&
            pendingSentenceMark(ic.getTextBeforeCursor(2, 0)?.toString() ?: "") != null && addressBefore(ic) == null
    }
    
    /**
     * D-414/D-414-followup: whether the manual Reclaim chip (migrated from the extra row's own button into
     * the suggestion bar itself, see [SuggestionController.Kind.RECLAIM]) should currently show - checked
     * from [showSuggestions] on every call, and refreshed reactively via a direct [showSuggestions] call from
     * both [armShiftForNextWord] and [reclaimEnabledRunnable] (a *separate*, always-on debounced path that is
     * never gated by [reclaimOnCaretMoveSuppressed] - see that runnable's own KDoc for why the chip must stay
     * live even where the reactive *reclaim itself* is deliberately suppressed, e.g. Gemini). A login/URL/
     * no-suggestions field never offers it, matching every other §6-bypass point in this file. Composing must
     * be empty too - an already-reclaimed/composing word has nothing further to reclaim.
     * 
     * D-414-followup (v2): reported visible with no word anywhere near the caret. Root cause: the first
     * version read `getTextBeforeCursor`/`getTextAfterCursor` as two separate calls - exactly the pattern
     * [reclaimSurroundingWord]'s own D-347 v2 fix deliberately moved away from, after a real device log
     * showed two independent Binder round-trips observing two different document snapshots on a fast-moving
     * caret in Gemini's own search field (the same field this chip most needed to work correctly in). Now
     * reuses [reclaimSurroundingWord]'s mechanism: one atomic round-trip, sliced at its own reported
     * selection, fed straight into [WordExtent.reclaim] - the identical ground-truth
     * function the real reclaim commits with, not a hand-rolled reimplementation of the same "is there a
     * word touching the caret" truth value that could silently drift out of sync with it. Purely a read,
     * never `setComposingRegion` - safe to call regardless of suppression.
     * 
     * Perf: the read is [readEditorSnapshot]'s one-character `getSurroundingText(1, 1)` window (API 31+;
     * else the whole extract), no offset needed. Even an editor relying on the framework's default
     * `getSurroundingText` (three local reads) stays atomic: the IME side issues ONE Binder call, which the
     * editor answers in a single dispatch on its own thread - nothing can move the caret in between, unlike
     * separate `getTextBefore/AfterCursor` calls from here. Cached per (echo, write serial).
     * 
     * D-421: reported showing briefly, then hiding again, right after tapping into a *second* word (the
     * first tap into a fresh field never auto-reclaimed at all - see [onStartInputView]'s own D-421 note -
     * so the chip that call should have shown correctly stayed visible into the second tap, then vanished
     * once *that* word's own reclaim resolved, reading as a flash). Root cause: this function is re-checked
     * live on every [showSuggestions] call, with no awareness of [reclaimWordAtCaretRunnable]'s own debounce
     * - so the very first render after a caret move could see "nothing composing yet, a word touches the
     * caret" and show the chip, only for the scheduled automatic reclaim to resolve the same position a
     * moment later and hide it again. [reclaimPending] closes that gap directly.
     */
    private fun reclaimPossible(ic: InputConnection): Boolean {
        if (isVerbatimField || composing.isNotEmpty() || reclaimPending) {
            return false
        }
        // Perf: our own settled commit already proved no word touches the caret - no read needed.
        val ownNoOpCaret = caretLedger.settledNoOpCaret(editorIpc.mutations)
        if (ownNoOpCaret >= 0 && selectionCollapsed && liveSelectionEnd == ownNoOpCaret) {
            return false
        }
        // Perf: the answer only changes with the selection (a new echo) or our own writes - cached per
        // (echo, write serial), since showSuggestions re-asks several times per caret position.
        if (reclaimPossibleCacheEcho == selectionEchoSerial && reclaimPossibleCacheMutation == editorIpc.mutations) {
            return reclaimPossibleCacheValue
        }
        if (isBehindFinishedText(ic)) {
            return false
        }
        // Only the characters directly at the caret decide, so a one-character window suffices.
        val snapshot = readEditorSnapshot(ic, 1, 1, needOffset = false)
        val result = if (snapshot == null) {
            false
        } else {
            val reclaim = WordExtent.reclaim(snapshot.before, snapshot.after)
            reclaim.before.isNotEmpty() || reclaim.after.isNotEmpty()
        }
        reclaimPossibleCacheEcho = selectionEchoSerial
        reclaimPossibleCacheMutation = editorIpc.mutations
        reclaimPossibleCacheValue = result
        return result
    }
    
    /**
     * Handles a Shift key press. Three non-competing intents, resolved by input modality:
     * 
     * 1. **Caps Lock release** — a simple tap while Caps Lock is engaged releases it.
     * 2. **Double-tap** — two Shift presses within [settings.doubleTapDelayMs] toggle the first
     *    character's case of the current composing word, then immediately commit it verbatim.
     *    Works regardless of cursor position within the word. No provisional state.
     * 3. **Ordinary toggle** — a single tap toggles Shift for the next letter (subject to the C-07
     *    grace guard against surprising field-mandated capitalisation).
     * 
     * Caps Lock itself is engaged via *long-press* on Shift, not double-tap — see [handleLongPress].
     */
    private fun handleShift() {
        val view = keyboardView ?: return
        val now = SystemClock.uptimeMillis()
        val sincePreviousShift = now - lastShiftTime
        lastShiftTime = now
        // Caps Lock engaged: a simple tap releases it (checked first).
        if (view.capsLock) {
            view.capsLock = false
            // D-392: releasing Caps Lock unconditionally cleared Shift with no re-derivation - unlike every
            // other place a position is (re)reached (D-313/D-406), so releasing it right at a genuine
            // sentence start left the next letter lowercase instead of re-arming. Re-derives fresh, exactly
            // like a fresh field/commit already does, only when nothing is composing - mid-word (e.g.
            // releasing Caps Lock partway through an ALL-CAPS word) has no well-defined "next word" position
            // to re-derive against, so that case keeps the previous plain disarm.
            val ic = currentInputConnection
            if (composing.isEmpty() && ic != null) {
                armShiftForNextWord(ic)
            } else {
                view.shifted = false
            }
            return
        }
        // Double-tap: toggle the first character's case of the current word and commit immediately.
        // The first tap armed Shift (ordinary toggle); this undoes that arm and applies the toggle instead.
        if (sincePreviousShift <= settings.doubleTapDelayMs) {
            toggleWordStartImmediate(view)
            return
        }
        val elapsed = now - shiftArmTime
        if (ShiftGrace.suppressesShiftPress(shiftGuardedArm, view.shifted, settings.shiftGraceWindowMs, elapsed)) {
            return
        }
        // D-699: a derivation still waiting for a new selection must not undo this press.
        cancelShiftForSelection()
        val wasUpper = view.shifted
        view.shifted = !view.shifted
        // D-491: guard the outcome of this press (arm or deliberate disarm) against the debounced caret
        // re-derivation the previous commit's echo has already scheduled - without this, a Shift press
        // landing inside the ~100 ms reclaim window was silently wiped moments later. See the flag's own
        // KDoc; rearmShiftForCaretMove() consumes it and skips exactly one derivation.
        shiftSetByManualPress = true
        shiftPressed = view.shifted
        diag("AdaptKeyJitter", "handleShift: manual toggle -> shifted=${view.shifted}, caret re-derivation guarded")
        if (shiftGuardedArm && wasUpper && !view.shifted) {
            fieldMandateOverridden = true
        }
    }
    
    /**
     * G-05: toggles the case of the composing token's first character and updates the live composing
     * text immediately (visible at once, no waiting for a delimiter). The token is marked case-locked,
     * so the next delimiter or letter commits it verbatim — no autocorrect, no §6 capitalisation, no
     * camelCase continuation. The token stays composing, so a further double-tap toggles the same word
     * again (upper → lower → upper …). A no-op (just disarming Shift) when no word is currently composing.
     */
    private fun toggleWordStartImmediate(view: AdaptKeyboardView) {
        val ic = currentInputConnection
        // D-650: a password field's composing token is the masked password value itself (the
        // typing-triggered D-62 reclaim inside the CHAR branch can own it even where the automatic
        // caret-move reclaim is suppressed - reclaimSuppressedForFieldKind gates only the caret-move
        // path, not the keyboard's own token). A double-shift here would silently rewrite what the
        // user is typing - invisible under the mask, and a wrong password as the direct result - and
        // the D-646 migration below would write password-derived text into the learned store (a
        // bundled word's flipped surface as an override, an existing learned entry recased). The
        // whole action therefore no-ops in a password field; the D-150 principle this round extends:
        // nothing typed in a password field is ever learned, altered behind the mask included.
        // Deliberately narrower than the file's login bypass: a username/email field's flip stays a
        // plain, verbatim text edit the user deliberately performs (its migration note lives at the
        // call site below).
        if (isPasswordField) {
            view.shifted = false
            return
        }
        // D-414-followup: an explicit double-tap is exactly the kind of deliberate user action that should
        // reclaim even where the reactive caret-move path is suppressed (Gemini) - mirrors the same reasoning
        // already applied to a plain Backspace and the manual Reclaim button itself, so the toggle works
        // regardless of whether the word already happens to be composing. reclaimWordAtCaret() is a safe
        // no-op when there is nothing to reclaim at the caret.
        if (composing.isEmpty()) {
            // D-647: the double-shift's own internal reclaim - the action continues into the case
            // change, whose D-647 tip owns the arming; the reclaim-teaching tip must never fire
            // mid-action for exactly the flip the user is performing right now (and the
            // Nutzer-Vorgabe suppression in maybeArmReclaimCaseTip covers the flag half).
            reclaimWordAtCaret(fromDoubleShift = true)
        }
        if (composing.isNotEmpty() && ic != null) {
            // D-646: the pre-flip token is the migration's source evidence - captured before the flip
            // rewrites composing, because nothing downstream ever sees the old casing again.
            val preFlip = composing.toString()
            flipFirstInComposing()
            composingCaseLocked = true
            updateComposing(ic)
            if (composing.toString() != preFlip) {
                // D-646: a genuine flip - migrate the store evidence with the text (learned entry recased,
                // bundled word's new casing learned as an explicit override, the reverse move deleting the
                // override; a no-op when the store has no evidence for the word at all). Runs after the
                // text rewrite, per the plan's call-site decision. The D-647 tip arms on this same
                // completed action, after the migration call, never over the action moment itself.
                // D-650: password fields never reach this point at all (the guard at this function's top
                // returns before any flip). USERNAME/EMAIL/urlMode/noSuggestions fields deliberately keep
                // today's behaviour - the flip there is a plain, verbatim text edit of the user's own
                // identifier, and the D-646 feature's device-confirmed semantics are untouched outside
                // this round's password-field scope.
                // D-669: an incognito field keeps the flip (a visible, deliberate text edit on visible
                // text - unlike the masked password case) but suppresses the store writes behind it:
                // no casing override is learned, no entry recased, no override deleted. Deliberately
                // the narrow [incognitoEffective], not the broad learningSuppressed - the login-field
                // behaviour above is D-646's own confirmed semantics and stays untouched. D-729: code teaches nothing either.
                if (!incognitoEffective && !isCodeMode) {
                    migrateLearnedCasing(preFlip, composing.toString())
                    contextInText(ic, composing.toString())?.previous?.let { decideSpelling(composing.toString(), it) }
                }
                maybeArmCaseChangeTip()
            }
        }
        view.shifted = false
    }
    
    private fun flipFirstInComposing() {
        if (composing.isEmpty()) {
            return
        }
        val flipped = WordEndShift.flipFirst(composing.toString())
        tokenAutoCapital = false
        composing.setLength(0)
        composing.append(flipped)
    }
    
    /**
     * D-646: queues the learning migration behind one completed double-shift case flip - the store
     * actions (recase of a learned entry, direct-learn of a bundled word's deliberate new casing,
     * the reverse move deleting an override) live in [CaseLearningMigration]; this wrapper only
     * fits them into the established write order.
     *
     * Writer-Ordnung (PR 33): the decision reads exactly [oldWord]'s rows, which earlier commits'
     * queued writes may still be rewriting, so it waits under [DictionaryWriter.awaitWritesTouching]
     * - the same await convention [learnWord]'s own decision read and the D-606 promotion read run
     * under. The migration itself is then submitted as ONE write task (one non-exclusive write
     * transaction), ordered with every other dictionary write; this commit's own `learnWord`
     * reinforcement waits behind it via its own `awaitIdle`.
     *
     * The in-memory bootstrap store ([queueDictionaryWrite]'s non-threadsafe branch) is skipped: it
     * lives milliseconds at startup before the real stores load, carries no learned evidence yet,
     * and the migration object is Sqlite-typed like [LearnedStockPurge]'s sweep parameter.
     */
    private fun migrateLearnedCasing(oldWord: String, newWord: String) {
        val store = dictionaryStore as? SqliteDictionaryStore ?: return
        dictionaryWriter.awaitWritesTouching(oldWord)
        dictionaryWriter.submit(listOf(oldWord)) {
            store.inWriteTransaction { CaseLearningMigration.migrate(store, oldWord, newWord) }
        }
        diag("AdaptKeyDict", "case-learning-migration queued: \"$oldWord\" -> \"$newWord\"")
    }
    
    /** D-723: the casing just chosen for [word] holds from now on after the words before it. */
    private fun decideSpelling(word: String, previous: String) {
        if (!learningSuppressed) {
            queueDictionaryWrite(word) { it.decideSpelling(word, previous) }
        }
    }
    
    /** The composing [word] with the words that stand before it in the text, which are not always the last ones committed. */
    private fun contextInText(ic: InputConnection, word: String): ProofreadLearning.InContext? {
        val before = ic.getTextBeforeCursor(MAX_CONTEXT_LOOKBACK, 0)?.toString()?.dropLast(composingCursor) ?: return null
        return ProofreadLearning.inContext(before + word, before.length)
    }
    
    /**
     * D-723: whether [typed] replaces the word committed last by the same one in another casing. That is a correction by hand and as
     * clear as a double shift; [previousWord] still is the word replaced, not the one before it.
     *
     * @return the word in its real context, or null if it is an ordinary word
     */
    private fun recasedLastWord(ic: InputConnection, typed: String): ProofreadLearning.InContext? {
        val last = previousWord
        if (last == null || last == typed || !last.equals(typed, ignoreCase = true)) {
            return null
        }
        return contextInText(ic, typed)?.takeIf { it.previous != null && !it.previous.equals(last, ignoreCase = true) }
    }
    
    /**
     * D-723: whether the casing of the word being committed is the user's. It is not at the start of a sentence, where the field
     * asks for capitals, and in a text written in capitals throughout. Ask before the composing text is cleared.
     */
    private fun typedSpelling(typed: String): SpellingEvidence {
        val isShouting = keyboardView?.capsLock == true && Acronym.isAcronym(typed) && previousWord?.let(Acronym::isAcronym) == true
        val isFieldCasing = capsMode != CapsMode.NONE && !fieldMandateOverridden
        return if (tokenSentenceStart || tokenAutoCapital || isFieldCasing || isShouting) SpellingEvidence.NONE else SpellingEvidence.TYPED
    }
    
    private fun resetWordEndShift() {
        composingCaseLocked = false
    }
    
    private fun sentenceStartBefore(ic: InputConnection): Boolean {
        val before = ic.getTextBeforeCursor(MAX_CONTEXT_LOOKBACK, 0)?.toString() ?: ""
        // D-416: under the deferred auto-space model a bare `.`/`!`/`?` with nothing physically typed after
        // it yet is already a pending sentence boundary - SentenceBoundary.withPendingTerminatorSpace
        // appends a virtual, never-written trailing space for exactly that case before delegating, so every
        // caller of this function (armShiftForNextWord's ~25 call sites) gets the correct answer without
        // needing to know about the deferred model itself.
        // D-699: a selection directly behind such a mark is existing text without a space ("example.|de|"), nothing is pending.
        return SentenceBoundary.isSentenceStart(
            if (selectionCollapsed) SentenceBoundary.withPendingTerminatorSpace(before) else before,
            settings.commaLineNotSentenceStart,
            settings.abbreviations
        )
    }
    
    /**
     * Whether the next typed letter should be uppercase: either a one-shot Shift is armed or Caps Lock
     * is engaged (D-15).
     * 
     * @return true when the letter should be capitalised
     */
    private fun isUpperArmed(): Boolean {
        val view = keyboardView ?: return false
        return view.shifted || view.capsLock
    }
    
    /**
     * D-416-followup: whether a deferred A-12 space (see [SENTENCE_PUNCTUATION]) should actually be
     * materialised before the letter about to start composing, given [pendingMark] - the caller's own
     * [pendingSentenceMark] resolution of the real document, read fresh at the caller. The pure decision
     * (including the D-650 password-field gate that keeps all three of this function's call sites - the
     * ordinary CHAR branch, `appendLongPressLetter`, `commitEmoji` - behind the one answer) lives in
     * [DeferredSpacePolicy]; this wrapper only supplies the two live reads, both re-derived fresh from
     * the real document/keyboard state under the D-416 "read fresh, never trust a stored flag"
     * philosophy.
     *
     * D-650: the reported bug closed here. The deferred model reads the document fresh on every call, so
     * a bare `.`/`,` right before the cursor armed a materialisation with no field awareness at all -
     * in a password field ("abc," + next password character grew "abc, " under the mask, exactly the
     * reported symptom), and equally from marks the field already contained before this round's arming
     * site ever saw them. The arming site (`handlePunctuationDelimiter`) has always bypassed
     * login/URL/no-suggestions fields; the materialisation was the unguarded half of the same mechanism.
     *
     * @param pendingMark the mark a space is pending against, from [pendingSentenceMark], or `null` when
     *        none is pending
     * @param ic the current input connection, for the fresh [sentenceStartBefore] re-derivation
     * @return true when a real space should actually be committed before the next character
     */
    private fun shouldMaterializeSpace(pendingMark: Char?, ic: InputConnection): Boolean {
        // D-700: the period inside an address owes nothing. D-729, D-731: in a field that takes the text as typed nothing does, whoever wrote the mark.
        return !isVerbatimField && (pendingMark == null || addressBefore(ic) == null) && DeferredSpacePolicy.shouldMaterializeSpace(
            isPasswordField = isPasswordField,
            pendingMark = pendingMark,
            upperArmed = isUpperArmed(),
            sentenceStart = sentenceStartBefore(ic)
        )
    }
    
    /** D-700: called before each letter, notes for the first one of a word whether its capital is automatic. */
    private fun noteTokenStart() {
        if (composing.isEmpty()) {
            tokenAutoCapital = keyboardView?.shifted == true && keyboardView?.capsLock != true && !shiftPressed
        }
    }
    
    private fun consumeShift() {
        shiftPressed = false
        // D-15: Caps Lock is persistent, so only the one-shot Shift is cleared after a letter.
        if (keyboardView?.shifted == true) {
            keyboardView?.shifted = false
        }
    }
    
    private fun clearUndo() {
        emojiReplacement = null
        undoTyped = null
        undoCommitted = ""
        undoDelimiter = ""
        undoWasSplit = false
        undoWasCompound = false
        undoWasFusion = false
        undoFusionUnlearntWord = null
        undoLearnRecords = emptyList()
        undoRawCorrection = null
    }
    
    private fun capsModeFor(info: EditorInfo?): CapsMode {
        val type = info?.inputType ?: return CapsMode.NONE
        if (type and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT) {
            return CapsMode.NONE
        }
        return when {
            type and InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS != 0 -> CapsMode.CHARACTERS
            type and InputType.TYPE_TEXT_FLAG_CAP_WORDS != 0 -> CapsMode.WORDS
            type and InputType.TYPE_TEXT_FLAG_CAP_SENTENCES != 0 -> CapsMode.SENTENCES
            else -> CapsMode.NONE
        }
    }
    
    /**
     * A field whose declared type primarily wants digits (a phone number, a plain numeric field, or a
     * date/time field) opens straight to the calculator page instead of the letters surface.
     * 
     * @param info the newly focused field's editor info, or null
     * @return the surface [onStartInput] should open the keyboard on
     */
    private fun initialSurfaceFor(info: EditorInfo?): InputSurface {
        val type = info?.inputType ?: return InputSurface.LETTERS
        return when (type and InputType.TYPE_MASK_CLASS) {
            InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_DATETIME -> InputSurface.SYMBOLS
            else -> InputSurface.LETTERS
        }
    }
    
    /**
     * D-143: whether [info] is a recognised URL-entry field (`TYPE_TEXT_VARIATION_URI`) - drives the
     * letters surface's URL-mode bottom row instead of a separate surface, since a URL still needs the
     * full alphabet for its domain/path (see [urlMode]).
     * 
     * Compares against the real, unmasked `InputType.TYPE_TEXT_VARIATION_URI` constant, not a hand-rolled
     * literal - see [de.froehlichmedia.adaptkey.credential.LoginFieldDetector]'s own KDoc for the exact
     * class-bit-masking mistake this avoids.
     * 
     * @param info the newly focused field's editor info, or null
     * @return true when the field's own declared type is a URI-variation text field
     */
    private fun isUrlField(info: EditorInfo?): Boolean {
        val type = info?.inputType ?: return false
        if (type and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT) {
            return false
        }
        return (type and InputType.TYPE_MASK_VARIATION) == InputType.TYPE_TEXT_VARIATION_URI
    }
    
    /**
     * D-158: whether the currently-focused field is a recognised email-address field, mirroring
     * [isUrlField]'s own direct-`InputType` check exactly. The same reliable variation bits
     * `LoginFieldDetector.classify()` already uses for D-142's own EMAIL detection (verified against the
     * real SDK there) - checked directly here too, rather than deriving from `loginFieldKind`, only
     * because that field is not computed until after `setSurface()` runs below and this must be pushed to
     * the keyboard view before it, exactly like [urlMode].
     * 
     * @return true when the field's own declared type is an email-address-variation text field
     */
    private fun isEmailField(info: EditorInfo?): Boolean {
        val type = info?.inputType ?: return false
        if (type and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT) {
            return false
        }
        val variation = type and InputType.TYPE_MASK_VARIATION
        return variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
    }
    
    companion object {
        
        /** D-694: so long the caret has to rest in a word before the mini-LLM is asked. */
        private const val CASUS_REST_MS = 250L
        
        /** D-694: after a jump into a word more text has to be read, and the answer still helps while typing on. */
        private const val CASUS_LIMIT_WHILE_TYPING_MS = 1500
        
        /** D-694: how soon to look again whether the finger has left the bar. */
        private const val CASUS_RETRY_MS = 100L
        
        // D-669-followup: the deactivation close's visible beat - long enough for the extra row button's
        // un-pressed background to register before the 180 ms slide-away starts (one and a half of the
        // D-142 flash's 220 ms beats), short enough to still feel immediate.
        private const val INCOGNITO_ROW_CLOSE_DELAY_MS = 350L
        
        private const val MAX_CONTEXT_LOOKBACK = 80
        
        /** D-687: from this length on the mini-LLM is asked about a foreign word while it is being typed. */
        private const val MIN_NEAR_MISS_QUESTION_LENGTH = 3
        // Bounded reclaim read (API 31+): before leaves well over MAX_CONTEXT_LOOKBACK of context beside a
        // word, since a reclaim takes tokenContextBefore from it; a word reaching either edge re-reads the
        // whole text (EditorSnapshot.reclaimTouchesEdge).
        private const val RECLAIM_WINDOW_BEFORE = 256
        private const val RECLAIM_WINDOW_AFTER = 64
        
        // A-03: how many trailing words of context feed the language detector (spec: last 3-5 words).
        private const val LANGUAGE_WINDOW = 5
        
        // D-450-followup: how much better a Cyrillic sibling must beat the runner-up (LanguageClassifier's
        // own [0,1] confidence measure) before resolveDict() routes a token to it instead of the active
        // language - reuses LanguageClassifier.isForeign()'s own default germanMargin value rather than
        // inventing a separate number, since both answer the same shape of question ("is the alternative
        // clearly better, not just a near-tie") against the same underlying distance metric.
        private const val CYRILLIC_SIBLING_MARGIN = 0.15
        
        // Height of the embedded suggestion strip.
        private const val SUGGESTION_BAR_HEIGHT_DP = 44
        
        // D-267: the clear-clipboard button's own badge sizing, matching the extra row's own former values.
        private const val CLEAR_CLIPBOARD_BADGE_SIZE_DP = 18
        private const val CLEAR_CLIPBOARD_BADGE_MARGIN_DP = 1
        private const val CLEAR_CLIPBOARD_CORNER_RADIUS_DP = 8
        
        // D-318: prefixes the emoji-search query chip (updateEmojiSearchResults()).
        private const val EMOJI_SEARCH_ICON = "🔍"
        
        
        // §38: how long a sensitive clipboard paste is left in place before it is auto-cleared - long
        // enough for the target app's async performContextMenuAction(paste) handling to have actually read
        // it (typically single-digit milliseconds for a plain text field), short enough to keep the window
        // a malicious clipboard-reading app could grab it in small.
        private const val CLIPBOARD_CLEAR_DELAY_MS = 300L
        
        // D-160/D-215: how long the composing token must stay unchanged before the deferred, off-main-
        // thread suggestion/preview searches (D-12 fuzzy matching, D-116/D-117/D-131 fallbacks, the S-05/
        // §47 highlight/split preview) are even attempted - not to protect the main thread (D-211/D-213
        // already moved the actual work off it), but because none of it is perceivable while genuinely
        // typing fast (the user's own point, D-215): a chip or highlight colour that flashes in and out
        // between keystrokes cannot be seen or acted on in time, so it is not worth computing at all until
        // there is real evidence of a pause. Longer than the gap between keystrokes of fluent typing, short
        // enough that the bar/preview still fills at any natural pause. A starting value, easy to retune.
        private const val EXPENSIVE_SUGGESTION_DELAY_MS = 200L
        
        // How long a commit waits for its background plan once that plan is running (a plan still queued
        // is never waited for, see LatestTaskSlot.take). A running plan does the same work the synchronous
        // chain would, and has already done part of it, so finishing it is always the cheaper option; this
        // bound only guards against a plan that hangs, and is not expected to be reached.
        private const val COMMIT_PLAN_MAX_WAIT_MS = 1_000L
        
        // A plan older than this is redone/ignored: the learned-word boosts read the wall clock.
        private const val COMMIT_PLAN_MAX_AGE_MS = 60_000L
        
        /** D-694: the suggested words, which are what the mini-LLM may change. */
        private val COUNTED_KINDS = setOf(SuggestionController.Kind.NORMAL, SuggestionController.Kind.AMBIGUOUS_CASE)
        
        // Chips that act on the composing text, ignored while the bar is behind it (see onSuggestionClicked).
        private val STALE_BAR_WORD_KINDS = setOf(
            SuggestionController.Kind.NORMAL,
            SuggestionController.Kind.VERBATIM,
            SuggestionController.Kind.COMPOUND,
            SuggestionController.Kind.AMBIGUOUS_CASE,
            SuggestionController.Kind.SECOND_LANGUAGE,
            SuggestionController.Kind.EMOJI_CHIP,
            SuggestionController.Kind.SNIPPET
        )
        
        // D-401-followup: the text-window size lineBoundsFor()/adjacentLineStart() request
        // via getTextBeforeCursor()/getTextAfterCursor() to find line-boundary newlines - generous enough
        // for any realistic single line/paragraph on a mobile field without requesting the whole document.
        private const val CURSOR_CONTROL_LINE_SCAN_WINDOW = 2000
        
        // D-516/G-09: how many glide candidates the bar shows at once - the pinned live chip plus its
        // alternates, mirroring the ordinary bar's own handful.
        private const val GLIDE_BAR_CANDIDATES = 8
        
        // D-690: how long a word boundary reached right after the release waits for the definitive pass.
        private const val GLIDE_FINAL_PASS_MAX_WAIT_MS = 100L
        
        /** D-695: so long the preview waits after the release for the mini-LLM's decision. */
        private const val GLIDE_CHOICE_HOLD_MS = 250L
        
        /** D-695: any short word; asking about it makes the model read the text before. */
        private const val GLIDE_WARM_UP_WORD = "und"
        
        // D-401-followup (§473): how many proposals driveCursorControlServo() may make for one target point
        // before giving up on it. Only ever reached by an editor whose reported caret positions do not
        // converge (one that reports a stale position indefinitely, say); an ordinary drag settles in two or
        // three, and the counter resets the moment the finger names a new target anyway.
        private const val CURSOR_CONTROL_SERVO_MAX_PASSES = 12
        
        // D-347/D-350: how long the caret must sit still (composing empty) before reclaimWordAtCaret() runs -
        // see reclaimWordAtCaretRunnable's own field KDoc. Shorter than EXPENSIVE_SUGGESTION_DELAY_MS at the
        // user's own explicit request: a cursor-handle drag reports intermediate positions much faster than
        // fluent typing does, so a shorter delay is both sufficient to let a drag pass through untouched and
        // still short enough that an ordinary settled tap reads as instant.
        private const val RECLAIM_DEBOUNCE_MS = 100L
        
        // D-699: the keys that write or delete text, and so replace a selection.
        private val SELECTION_REPLACING_KEYS = setOf(KeyCode.CHAR, KeyCode.TEXT, KeyCode.SPACE, KeyCode.ENTER, KeyCode.DELETE)
        
        // D-36-followup: see reclaimChipRefreshSuppressedUntil's own field KDoc and
        // scheduleReclaimAndChipRefresh()'s own KDoc for the race this closes. On top of RECLAIM_DEBOUNCE_MS
        // itself (the delay scheduleReclaimAndChipRefresh() would otherwise wait before actually overwriting
        // the bar), this is the extra margin covering how long the asynchronous onUpdateSelection echo of
        // openClipboardPeek()'s own commitText() call may take to actually arrive and reach that scheduling
        // call in the first place - generous on purpose, since a wrongly-short margin reintroduces exactly
        // the reported bug (chips flash and vanish), while a wrongly-long one only risks a genuine cursor
        // move right after the tap taking a little longer than ideal to revert the bar.
        private const val CLIPBOARD_PEEK_ECHO_GUARD_MARGIN_MS = 250L
        
        // D-351: see reclaimOnCaretMoveSuppressed's own field KDoc - the one package this app has confirmed
        // cannot tolerate a reactive setComposingRegion() call from a caret move without losing its own
        // cursor-handle drag.
        private const val GEMINI_PACKAGE_NAME = "com.google.android.googlequicksearchbox"
        
        // D-161: how long after the keyboard is shown, and D-250: how far apart each repeat check runs -
        // long enough that a normally-delivered onApplyWindowInsets callback has certainly already run
        // before the first check, short enough that a real correction (the rare case) is barely noticeable.
        // Retuned 1000->500ms per direct request - the user's own first keystroke usually lands before a
        // full second elapses, which would make the correction moot by the time it ran.
        private const val WINDOW_INSETS_RECHECK_DELAY_MS = 500L
        
        /** Kill switch for the constant-height IME window ([applyStableWindowLayout]). */
        private const val STABLE_WINDOW_HEIGHT = true
        
        // D-250: a single one-shot check (§104) did not catch the race reliably enough - retuned to this
        // many repeat checks, WINDOW_INSETS_RECHECK_DELAY_MS apart, on the assumption that the repeated
        // polling costs nothing worth worrying about since each check is already cheap and idempotent.
        private const val WINDOW_INSETS_RECHECK_MAX_ATTEMPTS = 5
        
        // §60: how much of a clipboard *file*'s content to read for the chip's own already-truncated
        // preview - generous relative to ClipboardPreview.MAX_LENGTH (24), but still a small, bounded read
        // regardless of the file's real size.
        private const val CLIPBOARD_FILE_PREVIEW_CHARS = 512
        
        // D-37: how many times a new word must be committed (without being reverted) before it is promoted
        // to the learned dictionary, so a one-off typo is not eagerly learned.
        private const val LEARN_THRESHOLD = 2
        
        // D-202: the same D-37 promotion threshold, but for a word that looksLikeUnsplitCompound() -
        // higher on purpose, so a repeatedly mistyped, incorrectly-glued-together compound (e.g.
        // "dervKinderarzt") is not learned as if it were a genuine single word before the user notices and
        // starts fixing it. A false positive here only delays an ordinary word's promotion by a couple more
        // repetitions - accepted as harmless (see learnThresholdFor's own KDoc).
        private const val COMPOUND_LEARN_THRESHOLD = 4
        
        // D-291 (B-03): a literal, deliberately-typed hyphen chain needs far less evidence than an ordinary
        // word merely *suspected* of being an unsplit compound (COMPOUND_LEARN_THRESHOLD above) - the user's
        // own reasoning: an accidental hyphen chain in exactly this spelling, repeated this many times, is
        // vanishingly unlikely, so there is no false-positive risk this higher bar exists to guard against.
        private const val HYPHEN_COMPOUND_LEARN_THRESHOLD = 2
        
        // D-247: a single letter is never a real word - the most common source is a fragment left behind
        // by an unintended Enter mid-word (autocomplete-triggered send, accidental keypress), not anything
        // meant to be learned. Applies to learnWord()/learnWordStrong() alike.
        private const val MIN_LEARN_LENGTH = 2
        
        // D-248: how many of the most recent learnWord()/learnWordStrong() outcomes maybeUnlearnOnBackspaceReturn()
        // can still reach - a small, cheap bound, not tuned against any particular repro; five comfortably
        // covers "typed a fragment, hit Enter by accident a few times while reaching for Backspace instead".
        private const val RECENT_LEARN_HISTORY_SIZE = 5
        
        // D-177: converts AdaptSettings.pendingBlacklistExpiryDays (whole days) to milliseconds.
        private const val DAY_MILLIS = 24 * 60 * 60 * 1000L
        
        // D-29: sentence / clause punctuation that absorbs an accepted suggestion's trailing space.
        private const val SPACE_EATING_PUNCTUATION = ".,!?;:)"
        
        // D-262/D-320: punctuation that auto-inserts (and, in a run, re-inserts) its own trailing space -
        // narrower than SPACE_EATING_PUNCTUATION above (still no semicolon/colon/closing parenthesis). D-320
        // added the comma to this set at the user's explicit request, to be treated exactly like `.`/`!`/`?`
        // for the auto-space itself - armShiftForNextWord() re-derives capitalisation fresh from the real
        // document text (SentenceBoundary), so a comma never arms an auto-capital purely by being in this set.
        private const val SENTENCE_PUNCTUATION = ".!?,"
        
        // D-378: characters that only ever open something (a quote, a bracket) - typing one, with nothing
        // composing, must not disturb whatever Shift state already correctly reflects the real position
        // (see finalizeAndCommit's own D-378 note). Deliberately excludes the plain apostrophe: unlike
        // these, it is genuinely ambiguous between opening and closing a quote, so treating it as an opener
        // would risk the opposite mistake for a closing use.
        private const val OPENING_PUNCTUATION = "\"([{<"
        
        // D-135: at most this many Autofill inline suggestions are requested/shown at once; each is
        // inflated at this width (a reasonable single-suggestion chip width - the platform itself decides
        // the actual rendered content within it).
        private const val INLINE_SUGGESTION_MAX_COUNT = 3
        private const val INLINE_SUGGESTION_WIDTH_DP = 160
        
        // D-325: how long a non-empty Autofill inline-suggestions response must remain uncontested by a
        // newer call (empty or not) before it actually takes over the ordinary suggestion bar's slot - see
        // onInlineSuggestionsResponse's own KDoc for the real device log (an unstable responder flickering
        // the row) this debounce answers. Short enough that a genuinely stable, real suggestion is delayed
        // imperceptibly; comfortably above the ~100-200ms oscillation the log actually showed.
        private const val INLINE_SUGGESTIONS_DEBOUNCE_MS = 400L
        
        // D-122 / D-137: comfortably above any real dictionary frequency (the largest bundled entries sit
        // around 1e6) so a synthesised, always-right
        // suggestion (the mid-word connector-split candidate; the language's own time suggestion word) always
        // sorts first, without using an extreme value (Double.MAX_VALUE) that could risk odd behaviour in
        // any future score arithmetic.
        private const val MAX_PRIORITY_SUGGESTION_SCORE = 1_000_000_000.0
        
        // D-137: how far back to look for a trailing typed time - long enough for "14:30" plus a
        // reasonable amount of trailing punctuation/whitespace, short enough to stay a cheap read.
        // D-530: this single read is shared with the speed-unit trigger, whose own dedicated constant
        // is gone - both patterns are end-anchored, so the longer window is behaviour-identical there
        // (and strictly more correct for the km/ lookbehind's preceding-letter check).
        private const val TIME_LOOKBACK = 16
        
        // D-673 (Proofread Panel).
        private const val PROOFREAD_MAX_CHARS = 10_000
        
        /** More words than [PROOFREAD_MAX_CHARS] can hold. */
        private const val FIELD_LEARNINGS_MAX = 3_000
        
        /** The slowest sentence of the phone measurement took 4.9 s. */
        private const val PROOFREAD_LIMIT_MS = 30_000
        
        /** The copy takes 370 MB; far more has to be free, or Android ends other apps for it. */
        private const val PROOFREAD_COPY_MIN_FREE = 1_500_000_000L
        private const val PROOFREAD_UNDO_DELAY_MS = 400L
        
        /**
         * D-641 M1: the shared word-end lookback budget (D-530's read, widened) - the next-word
         * LLM's own casus context (§2a: 256 characters, the plan's answer to the user's budget
         * question; the real bottleneck was this service-side cap, not the prompt window). The
         * trigger checks fed from the same read are strictly end-anchored, so the longer window is
         * behaviour-identical for them.
         */
        private const val NEXT_WORD_LOOKBACK = 256
        
        // D-682: no word with an emoji is longer.
        private const val EMOJI_WORD_LOOKBACK = 40
        
        // D-142: how far back to read for a login field's own value - generous enough for a realistic
        // email address or username, short enough to stay a cheap read.
        private const val CREDENTIAL_LOOKBACK = 128
        
        // D-142: a single stray character is not a plausible credential value worth saving.
        private const val MIN_CREDENTIAL_LENGTH = 2
        
        // D-191: a generous bound on how many address-book email rows a single background query reads,
        // so even a very large contacts list stays a bounded, one-off cost rather than unbounded per field.
        private const val CONTACT_EMAIL_LIMIT = 2000
    }
}
