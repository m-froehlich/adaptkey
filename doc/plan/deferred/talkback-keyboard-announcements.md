# AdaptKey — Plan: TalkBack — the keyboard announces itself (D-683)

**Status: DEFERRED 2026-12-31 by the user, see "Why deferred" — plan finalized 2026-12-23 (D-683). All behavioural calls were delegated to the
planning agent by the user (they do not use a screen reader themselves: "Ich verlasse mich
komplett auf deine Empfehlungen") and are recorded as the decisions in §2. No code yet —
implementation starts on the user's explicit Go. Checked against the code of 1.6.58 and corrected
2026-12-31 (reading only, no TalkBack test).**

**Why deferred:** nobody in the project uses a screen reader, so nobody can judge whether typing this way
really works, and a keyboard that promises support and then gets stuck is worse than none. Every new
surface and gesture would permanently need a second way of operating it, with its own tests. Touch
learning and glide are of no use under TalkBack, and other keyboards already support it.

**When to pick it up again:** when someone who uses TalkBack every day asks for it and is willing to test.

Origin: the gap analysis `doc/analysis/feature-gap-vs-mainstream-keyboards.md` (2026-12-21),
Tier 2 row "TalkBack accessibility of the keyboard itself", estimated **M**. Verified baseline
(grep 2026-12-21, re-checked 2026-12-23): `AdaptKeyboardView` draws every key on one canvas
(`onDraw`); no `AccessibilityNodeProvider`/`ExploreByTouchHelper`/`announceForAccessibility`
anywhere in `app/src/main/kotlin`; `contentDescription` exists only in the settings dialogs
(`DialogUiHelpers.kt`), the learned-words list and the extra-row buttons
(`ExtraRowView.buttonFor(glyph, descriptionRes)` — the D-669 (Incognito Flag Compliance +
Manual Incognito Toggle) toggle rides it). TalkBack therefore sees the keyboard body as one opaque
node: no key is announced, explorable or reachable. The suggestion bar and the emoji panel consist of
real views, but lack descriptions and a replacement for their gestures.

Since then further surfaces with real views were added: the clipboard history (D-676 (Clipboard
History + Pin)), the proofreading panel (D-673 (Proofread Panel)), the extra row's menu and the switches in the
suggestion bar (D-713 (Extra Row Cleanup)).

## 1. Motivation

For a TalkBack user AdaptKey today is not a keyboard — it is a black box between them and the
text field. Gboard/SwiftKey announce keys, expose explore-by-touch and are navigable; F-Droid
reviewers notice the difference (the gap analysis says so explicitly). The feature is pure
on-device presentation: no permission, no data flow, no learning, no new dependency expected
(`appcompat` brings androidx.customview; verified at round time) — it composes with the headline
promise instead of straining it. And it is the rare accessibility feature that costs nothing for
everyone else while no screen reader is active.

## 2. Agreed decisions

(Delegated: every decision below is the planning agent's recommendation, accepted by the user
for the plan — 2026-12-23.)

1. **Mechanism: a virtual view hierarchy via `ExploreByTouchHelper` on the canvas surface**
   (`AdaptKeyboardView`). The suggestion bar and the emoji panel are built from real `TextView`
   chips/cells (verified: `ReusableChip : TextView`, `emojiCell(): TextView`) — they get plain
   `contentDescription`s and standard accessibility actions instead of their own helper. TalkBack
   interaction rides the accessibility hook only: the ordinary touch path, the touch-zone model
   (D-649 (Touch Zone Learning Rethink) / D-656 (Touch-Zone Seed Gaps)) and the bar's gesture
   engine (D-655 (Chip Tap Smear Rescue)) are untouched by construction.
2. **Scope: full surface coverage of the keyboard itself** — every key of every surface (the
   hierarchy derives from the live `rows`/`keyRects`, so the letters surfaces, the symbol pages
   including math and the D-143 (URL Keyboard Layout) / D-158 (Email Keyboard Layout) bottom
   rows are covered by construction), Shift/Caps state changes, suggestion chips (including the
   D-682 (Emoji Chips In The Suggestion Bar) emoji chips), long-press popup selection, the emoji
   panel (cells, tabs, skin-tone row — D-664 (RGI Emoji Dataset) / D-666 (Emoji Panel Reorg)),
   the extra row, its menu, the switches in the suggestion bar and the clipboard history (mostly
   labelled already — audit only), and the P-06 autofill inline chips (check first, §3.5).
3. **Non-goals (each its own topic if ever wanted):** glide-under-TalkBack (D-516 (Glide Typing
   (Core))) — the explorer takes the touch events, so glide is unreachable under TalkBack by
   platform design; documented, not worked around. Cursor-control a11y (the D-401 (Cursor
   Control Row) crosshair). Choosing a word by touching the text of the proofreading panel (D-673):
   its previous/next buttons already step through the corrections. Braille input (gap analysis
   Tier 4, XL). Custom explorer gestures.
   Per-action Enter announcements (v1 keeps one generic Enter string).
4. **Performance per the D-138 (Backspace Jerkiness: Per-Keystroke Lookups) lesson — structural,
   not tuned:** with no screen reader connected the delegate is inert and nothing runs per
   keystroke (announcements exist only on the a11y activation path, which under exploration
   *replaces* the touch path). Labels resolve O(1); emoji descriptions bind lazily per cell —
   the 3,963-entry dataset is never materialized as nodes. Backspace: the first press announces,
   auto-repeat stays silent.
5. **Strings: one new `a11y_*` set (~35 entries × 33 string files)** for function keys, states, page
   names and chip actions. Character keys announce their character untranslated. Emoji get no strings
   of their own: first the device test whether the speech output names them well by itself (§3.4).
   `UiLocaleConsistencyTest` stays green.
6. **Backspace under TalkBack: v1 deletes per double-tap.** No synthesized hold-repeat (virtual
   views deliver no reliable UP signal to drive the existing repeat engine); the device round
   decides whether arming the repeat path from `ACTION_LONG_CLICK` is safe. If it is not,
   per-tap deletion is the accepted TalkBack behaviour — recorded in the spec section, never
   silently dropped.
7. **Typing on release (recommended 2026-12-31).** Keys that write text are marked as text entry keys
   (`isTextEntryKey`, API 29+), so that TalkBack can type when the finger is lifted instead of only on
   a double-tap. How TalkBack behaves with it is checked on the device; the double-tap always works.
8. **No settings toggle, no feature tip.** The mechanism is inert without a screen reader — a
   toggle would only add a settings surface. The D-619 (Tip Clipboard-Chips) ff. tips teach in
   the moment of use, but a TalkBack user discovers the announcements by using them, and a tip
   banner is itself an a11y test case this round does not need. One D-89 (Feature-Overview
   Catalog) entry communicates the feature.

## 3. Design

### 3.1 The gate and the hot path

One small helper owns the gate: `AccessibilityManager.isEnabled &&
isTouchExplorationEnabled`, refreshed via an accessibility-state listener so a screen reader
turning on mid-session invalidates the hierarchy instead of needing a keyboard restart. The
delegate is installed once at view construction; Android queries a node provider only when an
accessibility service is connected, so the off-path cost is zero **by construction** — no
lookup is added to `onKey`, `onTouchEvent` or the repeat loop (the D-138 discipline:
structurally excluded, not tuned).

Under exploration the explorer routes hover/click events, not the DOWN/UP stream the touch model
learns from — the a11y path is evidence-free by construction (no touch-model writes, no
calibration noise); the Robolectric suite pins this.

### 3.2 Keyboard body (`AdaptKeyboardView`) — the virtual hierarchy

- New `keyboard/KeyboardAccessibilityHelper.kt : ExploreByTouchHelper`. Virtual id space:
  row-major key indices from `keyRects` without the hidden keys (`isHiddenKey`), plus a fixed offset range for popup cells while a popup
  is open. `getVirtualViewAt` uses the plain rectangle map — deliberately NOT the touch-zone
  likelihood model (a11y must be deterministic; the D-656 zones stay a sighted-typing concept).
- Node population: className `Button`, clickable, bounds = the key's rect in view coordinates,
  `contentDescription` = the label rule below; SHIFT additionally carries `stateDescription` and
  `selected` while shifted/capsLock (the §25 border highlight gets its audible counterpart).
- **Label rule** (a pure function `Key → Char | string res`, exhaustively unit-tested):
  `CHAR`/`TEXT` → the character/label itself, never translated; `SHIFT` → the shift/caps-lock
  state strings; `DELETE` → delete; `SPACE` → space; `ENTER` → one generic enter string (v1);
  `SYMBOL` → by `combinedKeyMode` the special-characters page (drawn as `!?#`) or emoji; `LETTERS` →
  the letters page (`ABC`); `EMOJI` → emoji; the url/email/context
  keys → their strings; anything unmapped falls back to the label as-is.
- **Activation:** `ACTION_CLICK` routes into the seam the touch path already uses — the view
  calls its existing `onKeyListener` with the tapped `Key`, the **centre of the key** as coordinates,
  no ambiguity and `learned = null`. The coordinates must not be 0/0 or similar: `handleKey` keeps them
  as a `TapPoint`, and `RawCoordinateCorrection` and `MissedBackspaceRecovery` read them, so a wrong
  place could change correctly typed words. The
  ambiguity/offset machinery is bypassed deliberately: a TalkBack activation is a deliberate,
  precise selection, not a statistical event (and it must stay evidence-free, §3.1).
- **State changes** (shift/capsLock/surface switch/pending-space indicator): a
  `TYPE_WINDOW_CONTENT_CHANGED` event on the affected node, exploration-gated only.
- **Long-press popup:** `ACTION_LONG_CLICK` on a key for which `popupAlternativesFor` returns at
  least one alternative (one-cell popups are common) opens the same popup state the touch path opens (`HorizontalLongPressPopup` geometry, including the
  alternating arrangement); while open, the popup cells are virtual views announcing their
  alternative, and `ACTION_CLICK` on one routes to the existing
  `onLongPressAlternative(key, alternative)`. Clicking outside dismisses. No drag semantics
  under a11y — selection is explicit (the D-145 (Popup Centres the Preselected Cell)
  preselection is irrelevant on this path).
- **Long-press without a popup:** the same action also covers Caps Lock on Shift, the number layer on
  the `!?#` key, the pack update on the space bar (D-595 (Space Long-Press Update Shortcut)) and dictation on Enter (D-686 (Dictation
  Hand-Off)), under the conditions of `scheduleLongPress`. The decision there is shared, not copied.
  Cursor control stays out. Keys without a long-press do not offer the action.
- **Captured keys:** in the emoji search and while a word is retyped in proofreading, `captureKeys`
  swaps `onKeyListener` and clears the others. Activation works there unchanged; long-press actions
  whose listener is missing are not offered.
- **Not exposed as nodes:** the glide surface (D-516), cursor control (D-401), space-swipe
  zones. Unreachable under exploration — that IS the documented non-goal, not an omission.

### 3.3 Suggestion bar (`SuggestionBarView`) — real views, standard accessibility

- The chips are `TextView`s: TalkBack already reads their text and `performClick`s them on
  double-tap (accessibility clicks bypass the bar's `dispatchTouchEvent` interception — the
  D-655 rescue machinery never sees synthetic a11y clicks; pinned by a Robolectric test).
- **Accessibility actions replace the drag gestures** a TalkBack user cannot perform, by chip kind and
  routed to the existing listeners: `NORMAL` → `onBlacklist`; `LEARNED` → `onForgetLearned` and
  `onForbidLearned`; the two confirmation chips → reject, each to its own listener
  (`onBlacklistConfirmRejected`, `onCapsLearnConfirmRejected`), as they mean opposite things. The
  chips are reused, so `bindChip` must also remove the actions of the previous item. The
  painted trash/forget zones (D-247 (Vergessen-Zone Colour Pair)) and the D-488 (Blacklist
  Confirmation Chip) drags get button-equivalents; the takeover confirm-chips already carry
  text.
- **Amber LLM chips (D-648 (LLM Chips Amber))** get `contentDescription` "KI-Vorschlag: X" (one
  format string). The D-682 emoji chips follow the rule of the emoji panel (§3.4).

### 3.4 Emoji panel (`EmojiPanelView`) — real views, standard accessibility

- Cells (`TextView`): first test on the device whether the speech output names the emoji well by
  itself in German and English. If so, the cells get no description at all.
- Only if not: `contentDescription` = the emoji's name from `emoji.tsv`. Since D-703 (Multilingual
  Emoji Search) that is more than a lookup: the terms are in the language packs, English is built in;
  `EmojiKeywordIndex` holds them folded without accents ("lächelnd" → "lachelnd"), so the original
  spelling has to be read; there is no way from the emoji to its name yet; loading runs in the
  background, so cells may be bound before the names are there; tones are not part of the entries.
  Fallback is the emoji character itself.
- Tabs: 9 new category-name strings (the panel has no category-name strings today — the D-667
  (Feature Overview: Emoji Entry) finding), selected state via `STATE_SELECTED`. Skin-tone row
  (D-666): six tone descriptions.
- Favorites deletion (D-666's long-press → confirmation chip) works under TalkBack as-is:
  double-tap-and-hold synthesizes the long click on a real view, and the confirmation chip is a
  text chip.

### 3.5 Extra row and inline autofill bar

- All buttons of `ExtraRowView`, its menu (`ExtraRowMenuView`) and the switches in the suggestion bar (`FieldModeButton`) carry content
  descriptions since D-713 (Extra Row Cleanup) — a completeness audit only, no redesign.
- The clipboard history (`ClipboardPanelView`): real rows with click and long-click — audit only, in
  particular the pin and the actions behind the long-press.
- `InlineSuggestionsBarView` (P-06 autofill chips) is a plain container of real views that the platform
  renders, not canvas-drawn. TalkBack can probably read them already: check on the device first, and
  send ONE exploration-gated display announcement per refresh only if their appearance goes unnoticed.

### 3.6 Strings & locales

New `a11y_*` group (~35 entries): function-key labels, caps/shift state strings, page names,
Enter, the chip action labels, the amber prefix, 9 emoji category names, 6 tone names — all 33
string files, `UiLocaleConsistencyTest` green, per §18's app-localisation rules. No strings for
character keys (the character) or emoji cells (§3.4).

### 3.7 Privacy, diagnostics, the promise

- Announcements carry visible UI content only (key labels, chip words, emoji keywords). They add
  no read and no write — incognito-effective fields (D-669) behave unchanged by construction.
- Password fields produce no chips (D-650 (Password Field Hygiene)) — nothing to announce there.
- X-01 (In-App Diagnostic Log) untouched: no a11y lines, labels never logged (D-150 (Log: 1
  Minute, Passwords Never) spirit; D-675 (Incognito Diagnostics Opt-In) stands as-is).
- No new permission, no INTERNET, no learning — the promise is untouched.

## 4. Deliberately unchanged

The ordinary touch path and everything it learned (D-649/D-656), the bar's gesture engine and
rescue (D-655), flash feedback, haptics, skins (D-644 (Keyboard Skins)), the settings screens'
existing descriptions, D-670 (Double-Space → Period) and every other landed behaviour — with
TalkBack off, the build behaves byte-identically. No settings toggle, no tip, no backup change.

Non-goals (each its own topic if ever wanted): glide a11y, cursor-control a11y, braille input,
custom explorer gestures, per-action Enter announcements, hold-repeat under TalkBack (pending
the device round's evidence, §2.6), choosing words by touch in the proofreading panel.

## 5. Tests

1. Pure label-mapper unit tests: `Key` → char/resource over every `KeyCode`, both hint fields,
   TEXT/EMOJI/LETTERS/SYMBOL keys, the url/email bottom rows.
2. Robolectric `KeyboardAccessibilityTest`: delegate installed; visible node set per surface
   (letters/numbers/email/url); labels + the shift `stateDescription`; `ACTION_CLICK` reaches
   `onKeyListener` with the key's centre; hidden keys have no node; `ACTION_LONG_CLICK` opens the popup,
   also with one alternative, and the popup cells are exposed and clickable; Caps Lock, number layer and
   dictation by long-press; captured keys; exploration-off sends nothing; the a11y path writes no
   touch-model evidence. A service test: a word typed this way is not changed by the raw coordinates.
3. New `SuggestionBarAccessibilityRoboTest`: chip actions by kind, routed to the existing listeners and
   gone after reuse for another kind; the amber description.
4. `EmojiPanelViewRoboTest` additions: tab/tone descriptions, cell descriptions only if they are built
   (§3.4); the favorite long-press still never commits.
5. Existing suites stay green (`UiLocaleConsistencyTest`, `FeatureCatalogTest`, the
   `SuggestionBar*` family, `SkinViewsRoboTest`).

## 6. Implementation checklist (files)

1. `keyboard/KeyboardAccessibilityHelper.kt` (new) + `AdaptKeyboardView.kt` wiring (delegate,
   popup nodes, state events, the click seam, the gate).
2. `suggestion/SuggestionBarView.kt` — chip descriptions + accessibility actions.
3. `emoji/EmojiPanelView.kt` — tab/tone descriptions, cells only if needed (§3.4).
4. `keyboard/ExtraRowView.kt`, `keyboard/ExtraRowMenuView.kt`, `suggestion/FieldModeButton.kt`,
   `clipboard/ClipboardPanelView.kt` — description completeness audit.
5. `keyboard/InlineSuggestionsBarView.kt` — display announcement only if needed (§3.5).
6. 33 strings files — the `a11y_*` group.
7. `FeatureCatalog` — one new entry (next free f-number at round time; `FeatureCatalogTest`).
8. Tests per §5.
9. Docs: spec addendum (a new numbered section, §60 as of 2026-12-31 — verify the newest section number at
   round time), Progress stub, next free History section (verify the newest `## §`); the Topics
   row landed with the planning docs commit (2026-12-23); plan moved to done via `git mv`.
10. Version bump at round end, edited before the build; re-read `app/build.gradle.kts` for the
    next free numbers (never assume).
11. Build + unit tests green; commits per the one-commit-per-step rule.

## 7. Device checklist (user — one TalkBack round in a chat app)

1. Explore the keyboard: every key highlights and announces, row-major order; every surface
   reachable (letters → ?123 → symbol/math pages → ABC → emoji panel → back).
2. Double-tap types the character; typing on release works or is recorded as not supported (§2.7);
   Shift/Caps announce state changes; auto-caps shift announces.
3. Double-tap-and-hold opens a letter's popup; cells announce; selection commits; dismissal
   works. Caps Lock, number layer and dictation are reachable the same way.
4. Backspace deletes per double-tap without spam; the hold-repeat evidence question (§2.6)
   decided and recorded.
5. Chips: the word is announced; amber chips say AI origin; reject/forget/forbid actions are
   reachable and correct; the D-682 emoji chips announce sensibly.
6. Emoji panel: decide first whether the speech output names emoji well by itself (§3.4); tabs and the tone row described;
   favorites long-press → confirm chip works.
7. Extra row buttons announce (audit result).
8. Autofill inline chips: readable without further work? Is their appearance noticed (§3.5)?
9. TalkBack OFF: typing untouched — flash feedback, haptics, the D-655 chip taps, backspace
   hold, D-670 double-space all normal (the regression sanity).
10. Password/incognito field: no chip content from field contents (D-650), X-01 carries no a11y
    lines (D-675/D-150), nothing learned anywhere.
