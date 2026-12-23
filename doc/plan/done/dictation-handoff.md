# AdaptKey — Plan: Dictation Hand-Off via Enter Long-Press (D-686)

**Status: ABGESCHLOSSEN (2026-12-23) — die Geräterunde (§7) bestätigt, der Nutzer: „Wow, das hat
absolut großartig funktioniert. Bitte abschließen und den Plan nach done verschieben." —
History §709, Spec §56, Progress GERÄTE-BESTÄTIGT; implementiert als 1.5.61 (suite 2.755 green +
assembleRelease green).**

**Identifier:** D-686 (re-pinned TWICE, the parallel-session hazard in full: D-678 -> D-681 before
this plan's first commit — the topics rows committed meanwhile had taken D-678 (UserDictionary
Import, `user-dictionary-import.md`) and D-679/D-680 (the download-bridge plans) — then
D-681 -> D-686 before implementation — the height-preset round had taken D-681, and
emoji-chips/TalkBack/multilingual/sliders took D-682..D-685; the `bottom-row-emoji-key.md`
"identifiers re-pinned" lesson twice over). Setting key `d686_enter_dictation`.
Version/History section numbers: "next free at bump time", never hard-coded (re-read
`app/build.gradle.kts` / the newest `## §` heading in `doc/books/AdaptKey-History.md`).

**Implementation notes (2026-12-23, the two deviations on record):**

1. §3.3's step order refined while writing the code: `finalizeAndCommit`/`clearSuggestions` run only
   when a hand-off actually happens (Direct or Picker), never on the None/toast path — a toast must
   not commit the word the user is still typing, since the field stays ours.
2. `InputMethodSubtype.SUBTYPE_MODE_VOICE` never became public API (both the MODE_/SUBTYPE_ spellings
   refuse to resolve against the compileSdk 35 stubs) — the detection compares the subtype mode
   against the stable literal `"voice"`, the platform contract the hidden constant stands for.

**Related reading:** gap analysis `doc/analysis/feature-gap-vs-mainstream-keyboards.md`
(Tier 1 "Voice dictation (mic button)"); `bottom-row-emoji-key.md` (settings/layout-push precedent);
`double-space-period.md` (tip + field-gate precedent, D-670).

## 1. Motivation

Voice dictation is the single most-missed feature when switching from mainstream keyboards (gap
analysis Tier 1). AdaptKey cannot do network STT — no `INTERNET` permission, by design, and that
stays — but the recognition does not have to be AdaptKey's: the system's voice input method
(e.g. Google Voice Typing) is an ordinary IME with its own network permission. A hand-off costs
nothing of the headline promise: AdaptKey switches the input method and remains completely
offline. Grep-verified before planning: no `RecognizerIntent`/`SpeechRecognizer`/voice code exists
anywhere in the app.

Placement decision (user call, 2026-12-22): **not** the extra row (not reachable enough for a
feature used often, and the row is already filling up — D-669 (Incognito Flag Compliance), D-673
(Proofread Panel) and D-676 (Clipboard History + Pin) each add occupants), **not** a dedicated
bottom-row key, but a **long-press on the enter key**, made discoverable by a small microphone
glyph in the enter key's corner — the glyph promises exactly what the long-press delivers.

## 2. Agreed decisions

1. **Entry point: enter-key long-press with a corner glyph** (user call 2026-12-22, option C of the
   design chat). The glyph is the only visible affordance; the long-press is its contract.
2. **Hand-off: detect the installed/enabled voice IME and switch to it directly;** system picker as
   fallback when zero or several voice IMEs are enabled; explanatory toast when none is enabled
   (user call 2026-12-22, option A). `switchToNextInputMethod` is never used (its order is
   uncontrolled).
3. **Return: the system lifecycle does everything.** AdaptKey only finalises the word currently
   being composed before the switch (exactly what `toggleLanguageNow` does via
   `finalizeAndCommit(ic, "")`, the V-04/D-130 precedent) and restores nothing else — no
   dictation-mode state machine (user call 2026-12-22, option A).
4. **Setting: a D-number-only switch, default ON**, Layout category, directly after the D-555
   emoji-key row — the `bottom-row-emoji-key.md` precedent (no C-number in §20's table). The
   one-time feature tip IS in scope with an offline-honesty text (chat recommendation, user
   delegated: "was du empfiehlst").
5. **Password fields: hidden and disabled** (user call 2026-12-22, option A) — dictated text would
   land with an external service; that contradicts P-02's promise class. Gate on the D-650
   (Password Field Hygiene) password-field concept only.

Derived, not separately agreed but implied by the request and house conventions:

6. **Incognito-effective fields do NOT gate the hand-off** (the D-670 reasoning verbatim: neither
   learning nor a personal read — AdaptKey transfers no data, the switch is user-initiated, and the
   recognition happens in the other app under its own rules regardless of AdaptKey's field state).
7. **Letters pages only.** The glyph sits on the ordinary letters bottom row's enter key (the
   `lettersBottomRow` builder, all six geometries, universal like the D-555 emoji key). URL rows,
   email rows, symbol pages and the calculator carry hint-less enter keys, so they get no glyph and
   no long-press — by construction, not by extra code (the D-555 scope shape).
8. **No new key, no geometry change.** No `KeyCode` addition, no width funding, no touch-model
   impact (ENTER is already seeded in `SEEDED_FUNCTION_KEYS`; the hint is a pure overlay).
9. **No feature-catalog entry this round** — deferred to the next D-658 (Feature Overview Refresh)
   refresh. Four new strings total (§3.5), not a bigger pass.

## 3. Design

### 3.1 The glyph on the enter key (layout layer)

- `KeyboardLayout.lettersBottomRow(...)` gains a `showDictationHint: Boolean = false` parameter
  (default false keeps every existing call site and test green, the D-555 pattern). When true, the
  enter key is built with `hint = MIC_HINT` — the same drawn-corner-hint slot the `!?#` key already
  uses as a control key (`SYMBOL_KEY_HINT` at `KeyboardLayout.kt:389` renders through the generic
  `key.hint` branch in `AdaptKeyboardView`'s draw, top-right corner, `hintPaint`, muted
  skin-coloured — no emoji colour font).
- `MIC_HINT = "🎙"` (U+1F399) is the considered starting point; render size/tinting through
  `hintPaint` and `cornerHintDisplayTextFor`/`uppercaseSingleGlyph` must be verified on device, and
  a glyph swap (e.g. U+1F3A4 or a VS16 variant) is a device-feedback change exactly like D-675's
  incognito-glyph swap. The `rows(...)` methods of `KeyboardLayout` and the five sibling layouts
  gain the same trailing `showDictationHint: Boolean = false` parameter and pass it through to the
  shared builder; `urlBottomRow`/`emailBottomRow` are untouched (decision 7).
- The layout layer knows nothing about settings or password fields — it renders the flag it is told,
  the D-555 discipline.

### 3.2 The long-press arm (view layer)

- `AdaptKeyboardView` gains `var dictationEnabled: Boolean` with a rows-rebuilding setter (the
  `showEmojiKey` setter pattern). `scheduleLongPress` gains a third feature-gated candidate beside
  D-401's cursor control and D-595's update-navigate:
  `key.code == KeyCode.ENTER && dictationEnabled && key.hint != null` — the hint condition ties the
  arm to the visible affordance (only the letters enter ever carries it), so URL/email/symbol/
  calculator enters can never fire even if the flag is stale.
- `KeyboardLayout.hasLongPressAction` stays untouched — the D-401 comment already pins the house
  rule that this function deliberately remains unaware of feature-toggle-gated candidates.
- On fire: set `longPressFired = true` (shared skeleton), the plain system
  `LONG_PRESS` haptic (exactly the D-401/D-595 no-popup form — no dedicated haptic setting), then
  the listener callback. A dedicated `onDictationListener` (the `onSpaceUpdateNavigateListener`
  pattern); the popup `when` below is never reached for ENTER (`popupAlternativesFor` is
  CHAR/TEXT-gated — no popup coupling, and the hint never leaks into popup content).

### 3.3 The hand-off (service + pure policy)

- New pure policy `DictationHandoffPolicy` (JVM-testable, the `DoubleSpacePeriodPolicy` class of
  seam): input is a snapshot list of enabled IMEs (`id`, `hasVoiceSubtype` — any subtype with
  `mode == InputMethodSubtype.MODE_VOICE`; per-IME dedup, so Google Voice Typing's many locale
  subtypes count once); output is sealed: `Direct(imId)` (exactly one voice IME),
  `ShowPicker` (two or more), `None` (zero). AdaptKey itself never counts (no voice subtypes).
- Service side, one `performDictationHandoff()`:
  1. `finalizeAndCommit(ic, "")` + `clearSuggestions()` (the `toggleLanguageNow` neighbours minus
     the language-specific parts) — the V-04/D-130 precedent for finalising a word before handing
     the field elsewhere.
  2. Build the snapshot from `InputMethodManager.getEnabledInputMethodList()` (plus each IME's
     subtypes), apply the policy:
     - `Direct` → `switchInputMethod(imId)` — the `InputMethodService` method (minSdk 26-safe;
       `InputMethodManager.switchToInputMethod` would need API 28, do not use it). Verify on device
       that the direct switch to Google Voice Typing works on the current Android; if a ROM ever
       refuses the direct switch silently, the picker fallback is the documented escape hatch
       (a user-report-triggered tweak, not speculative code).
     - `ShowPicker` → `showInputMethodPicker()` — the `KeyboardSetup` precedent already in the app.
     - `None` → the explanatory toast (§3.5), no switch.
  3. On any actual switch (Direct or Picker shown): set the session flag
     `dictationHandoffJustHappened` (a plain field, never persisted) — see §3.4.
- **No voice code enters the app**: no `RecognizerIntent`, no `SpeechRecognizer`, no
  `RECORD_AUDIO`. The manifest stays permission-clean (VIBRATE + READ_CONTACTS); the sanity-grep
  list at the end of §6 enforces this.
- Robustness note: Android 10+ restricts IME switching for *apps*, but the *current IME* remains
  allowed to switch to an enabled IME (this is how Gboard's and OpenBoard's mic buttons work).

### 3.4 Return behaviour and the tip (service)

- No state is restored (decision 3): the system brings AdaptKey back when the voice IME finishes;
  the existing `onStartInputView`/`onFinishInput` paths (shift-arm, suggestion refresh, persistence)
  run exactly as after any field event. The extra row is never open across field changes (the
  fresh-field reset), so there is nothing extra to restore.
- Feature tip (one-time, `FeatureTipId.DICTATION` appended at the enum end): armed at the **return**,
  not at the tap — the demonstration is the lesson (the D-620 "proof of value" discipline, D-670's
  tip phrasing). Mechanics: the §3.3 session flag is consumed in `onStartInputView`
  (non-restarting): if set → clear it, then `maybeArmFeatureTip(FeatureTipId.DICTATION,
  getString(R.string.d686_tip_dictation_chip))` — the flag is written at arming (D-561), the chip
  lands on the next ordinary refresh, i.e. right when the user is back and looking at the keyboard.
  Arming only happens when a switch actually occurred (the toast case arms nothing).
- The tip text is the brand moment: it says plainly that the recognition runs in the system's voice
  app while AdaptKey itself stays offline.

### 3.5 Settings chain and strings

- `SettingsStore`: `KEY_ENTER_DICTATION = "d686_enter_dictation"`, `DEF_ENTER_DICTATION = true`,
  plain `getBoolean` in `load()`, key inserted into `EXPORT_SETTINGS_KEY_ORDER` directly after
  `KEY_SHOW_BOTTOM_ROW_EMOJI_KEY` (display order — it sits beside the D-555 row in the Layout
  category). Backup import needs no per-key list (generic upsert; verify during implementation).
- `settings_preferences.xml`: `SwitchPreferenceCompat`, `android:defaultValue="true"`, Layout
  category directly after the d555 emoji-key row. A boolean switch — no D-419 "Currently: X" line.
- Service push (one place, `applySettings` + re-pushed on field change before the rebuild, the
  `showEmojiKey = s.showBottomRowEmojiKey && …` shape):
  `view.dictationEnabled = s.enterDictation && !passwordFieldEffective` — the password term comes
  from the D-650 field concept's derived terms (decision 5). Rows rebuild per field change anyway
  (URL/email detection), so the glyph hides the moment a password field opens.
- Strings (4 new, `values/` + all 31 locale files, AI drafts per D-478/N-01,
  `UiLocaleConsistencyTest` enforces coverage; scripted CRLF-preserving pass like D-628/D-555's
  scratchpad script). Baselines:
  - `d686_dictation_title` — EN "Dictation (long-press ↵)" / DE "Diktat (↵ lange drücken)"
  - `d686_dictation_summary` — EN "Long-press the enter key (microphone glyph in its corner) to
    hand over to the system's voice input — recognition runs in that app under its own
    permissions; AdaptKey itself stays completely offline. Off: no glyph, no long-press." /
    DE "↵-Taste lange drücken (Mikrofon-Symbol in der Ecke), um an die System-Spracheingabe zu
    übergeben — die Erkennung läuft in dieser App mit deren eigenen Berechtigungen; AdaptKey selbst
    bleibt komplett offline. Aus: kein Symbol, kein Long-Press."
  - `d686_no_voice_ime_toast` — EN "No voice input found. Enable a voice-typing app in the system
    settings." / DE "Keine Spracheingabe gefunden. Aktiviere eine Spracheingabe-App in den
    Systemeinstellungen."
  - `d686_tip_dictation_chip` — EN "Dictation runs in the system's voice app — AdaptKey itself
    stays offline." / DE "Diktieren läuft in der System-Spracheingabe — AdaptKey selbst bleibt
    offline."
- No content-description string this round (the keyboard itself announces nothing — the known
  Tier-2 accessibility gap, out of scope here as in D-555).

### 3.6 Field gates (recap, all decided above)

| Field state | glyph | long-press | why |
|---|---|---|---|
| ordinary letters field | shown | hand-off | the feature |
| password field (D-650 concept) | hidden | dead (no arm, no haptic) | decision 5 |
| incognito-effective field (D-669) | shown | hand-off | decision 6 (D-670 reasoning) |
| URL/email fields, symbol pages, calculator | none | dead by construction | decision 7 |

### 3.7 Versioning

Version bump at round end, edited BEFORE the build (house rule). Never assume the number: re-read
`app/build.gradle.kts` immediately before the bump (parallel sessions consume versions; the last
known reference point is 1.5.54/739 from the D-671 device confirmation).

## 4. Deliberately unchanged

- `KeyboardLayout.hasLongPressAction` (the D-401 "deliberately unaware" rule); all gestures on the
  enter key (UP/horizontal/DOWN stay generic); glide (G-09 starts on letter keys only, and a
  long-press is not a stroke); sticky-backspace D-361 neighbourhoods; C-11's long-press delay is
  simply the arm delay.
- The extra row (no new occupant — that was the placement decision), the bottom-row geometry (no
  second D-555-style funding), C-27/D-555 interplay, the calculator layer (its enter stays
  evaluation-only, D-635/D-674 territory).
- D-669 incognito: no gating of the hand-off (decision 6); D-670 double-space: untouched.
- No feature-catalog entry (D-658's next refresh), no onboarding change.

## 5. Tests (per the pure-policy convention)

1. `DictationHandoffPolicyTest`: zero voice IMEs → `None`; exactly one (deduped across its locale
   subtypes) → `Direct(id)`; two → `ShowPicker`; the voice detection keyed on
   `mode == "voice"`; a keyboard IME without voice subtypes never counts.
2. `KeyboardLayoutTest`: default `rows()` byte-identical to today — enter key without hint (the
   guard that keeps every existing test green); with `showDictationHint=true` the letters bottom
   row's enter carries `MIC_HINT` and nothing else in the row changes; `urlBottomRow`/
   `emailBottomRow` carry hint-less enters regardless of the flag. One compact sibling check for a
   non-QWERTZ geometry (the `AzertyLayoutTest` pattern).
3. Settings mapper test: default true; stored false → false (raw pass-through).
4. `UiLocaleConsistencyTest` stays green (4 new strings × 32 files).
5. Service dispatch (long-press → hand-off) and the return-arm of the tip are device-verified via
   §7 — service logic itself is not JVM-tested, the house convention; the policy and layout layers
   above carry the logic.

## 6. Implementation checklist (files)

1. `DictationHandoffPolicy.kt` (new, pure) + test.
2. `KeyboardLayout.kt` — `MIC_HINT`, `lettersBottomRow(..., showDictationHint)`, `rows(...)` passthrough;
   the five sibling layouts' `rows(...)` passthrough.
3. `AdaptKeyboardView.kt` — `var dictationEnabled` (rows-rebuilding setter), the
   `isDictationCandidate` branch in `scheduleLongPress` (+ haptic + `onDictationListener`),
   `rowsFor` hint push.
4. `AdaptKeyService.kt` — `performDictationHandoff()` (finalize → policy → switch/picker/toast →
   session flag), the listener wiring, the applySettings + field-change push with the D-650 term,
   the `onStartInputView` tip arm, `FeatureTipId.DICTATION` (in `FeatureTips.kt`) + the
   `maybeArmFeatureTip` call.
5. `SettingsStore.kt` / `AdaptSettings.kt` / `RawSettings` / `SettingsMapper.kt` (the D-555 chain).
6. `res/xml/settings_preferences.xml` + the 4 strings in `values/strings.xml` + all 31 locale files
   (scripted, CRLF-preserving).
7. Docs: new spec section (next free number after §53; re-check at write time — parallel rounds
   like D-670/D-676 may have taken it), one L-03 addendum sentence for the enter-key glyph beside
   the D-555 addendum, Progress stub, the next free History section, the `doc/books/AdaptKey-Topics.md`
   D-686 row + the next-free marker(s) updated; plan moved to the done folder at round end
   (`git mv`, nothing else).
8. Version bump (§3.7), then the standard build: `:app:assembleRelease :app:testDebugUnitTest`.
9. Commits: (a) feature + tests, (b) version bump, (c) docs — per the one-commit-per-step rule.

Sanity greps before finishing: `RecognizerIntent|SpeechRecognizer|RECORD_AUDIO` — zero hits in
`app/src/main`; the manifest still declares no `INTERNET`; no remaining hint-less assumptions in
the bottom-row tests (grep `ENTER` in `KeyboardLayoutTest`).

## 7. Device checklist (user)

1. Letters page: enter key shows the 🎙 corner glyph; long-press → Google Voice Typing opens
   (or the picker, if several voice IMEs); dictation commits into the field; AdaptKey comes back
   afterwards on its own.
2. Glyph look: size/tint/glyph choice feel right next to the ↵ label (swap candidate per §3.1).
3. Mid-word hand-off: the composed word is finalised first; dictated text appends cleanly.
4. Password field: no glyph, long-press completely dead (no haptic either).
5. Setting off: glyph gone everywhere, long-press dead (live via the settings listener); on: back.
6. Device without an enabled voice IME (e.g. de-googled ROM): the explanatory toast, no switch.
7. Two voice IMEs enabled: the system picker opens.
8. URL field, email field, symbol pages, calculator: no glyph, no long-press.
9. At least one non-QWERTZ geometry (pack language) shows the glyph too.
10. The tip chip appears once, after the first return, and never again.
11. Backup export/import carries `d686_enter_dictation`; the tip flag does not travel.
