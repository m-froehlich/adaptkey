# AdaptKey — Plan: TalkBack — the keyboard announces itself (D-683)

**Status: OPEN — plan finalized 2026-12-23 (D-683). All behavioural calls were delegated to the
planning agent by the user (they do not use a screen reader themselves: "Ich verlasse mich
komplett auf deine Empfehlungen") and are recorded as the decisions in §2. No code yet —
implementation starts on the user's explicit Go.**

Origin: the gap analysis `doc/analysis/feature-gap-vs-mainstream-keyboards.md` (2026-12-21),
Tier 2 row "TalkBack accessibility of the keyboard itself", estimated **M**. Verified baseline
(grep 2026-12-21, re-checked 2026-12-23): `AdaptKeyboardView` draws every key on one canvas
(`onDraw`); no `AccessibilityNodeProvider`/`ExploreByTouchHelper`/`announceForAccessibility`
anywhere in `app/src/main/kotlin`; `contentDescription` exists only in the settings dialogs
(`DialogUiHelpers.kt`), the learned-words list and the extra-row buttons
(`ExtraRowView.buttonFor(glyph, descriptionRes)` — the D-669 (Incognito Flag Compliance +
Manual Incognito Toggle) toggle rides it). TalkBack therefore sees the keyboard body, the
suggestion bar and the emoji panel as three opaque nodes: nothing is announced, nothing is
explorable, nothing is reachable.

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
   the extra row (mostly labelled already — audit only), and a display announcement for the
   P-06 autofill inline chips.
3. **Non-goals (each its own topic if ever wanted):** glide-under-TalkBack (D-516 (Glide Typing
   (Core))) — the explorer takes the touch events, so glide is unreachable under TalkBack by
   platform design; documented, not worked around. Cursor-control a11y (the D-401 (Cursor
   Control Row) crosshair). Braille input (gap analysis Tier 4, XL). Custom explorer gestures.
   Per-action Enter announcements (v1 keeps one generic Enter string).
4. **Performance per the D-138 (Backspace Jerkiness: Per-Keystroke Lookups) lesson — structural,
   not tuned:** with no screen reader connected the delegate is inert and nothing runs per
   keystroke (announcements exist only on the a11y activation path, which under exploration
   *replaces* the touch path). Labels resolve O(1); emoji descriptions bind lazily per cell —
   the 3,963-entry dataset is never materialized as nodes. Backspace: the first press announces,
   auto-repeat stays silent.
5. **Strings: one new `a11y_*` set (~35 entries × 32 locales)** for function keys, states, page
   names and chip actions. Character keys announce their character untranslated; emoji
   descriptions ride the existing D-317 (Emoji Search (SwiftKey Style)) keyword asset — one
   source of truth with search, zero per-emoji strings. `UiLocaleConsistencyTest` stays green.
6. **Backspace under TalkBack: v1 deletes per double-tap.** No synthesized hold-repeat (virtual
   views deliver no reliable UP signal to drive the existing repeat engine); the device round
   decides whether arming the repeat path from `ACTION_LONG_CLICK` is safe. If it is not,
   per-tap deletion is the accepted TalkBack behaviour — recorded in the spec section, never
   silently dropped.
7. **No settings toggle, no feature tip.** The mechanism is inert without a screen reader — a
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
  row-major key indices from `keyRects`, plus a fixed offset range for popup cells while a popup
  is open. `getVirtualViewAt` uses the plain rectangle map — deliberately NOT the touch-zone
  likelihood model (a11y must be deterministic; the D-656 zones stay a sighted-typing concept).
- Node population: className `Button`, clickable, bounds = the key's rect in view coordinates,
  `contentDescription` = the label rule below; SHIFT additionally carries `stateDescription` and
  `selected` while shifted/capsLock (the §25 border highlight gets its audible counterpart).
- **Label rule** (a pure function `Key → Char | string res`, exhaustively unit-tested):
  `CHAR`/`TEXT` → the character/label itself, never translated; `SHIFT` → the shift/caps-lock
  state strings; `DELETE` → delete; `SPACE` → space; `ENTER` → one generic enter string (v1);
  `SYMBOL`/`LETTERS` → the page names ("?123", "ABC"); `EMOJI` → emoji; the url/email/context
  keys → their strings; anything unmapped falls back to the label as-is.
- **Activation:** `ACTION_CLICK` routes into the seam the touch path already uses — the view
  calls its existing `onKeyListener` with the tapped `Key` and neutral coordinates. The
  ambiguity/offset machinery is bypassed deliberately: a TalkBack activation is a deliberate,
  precise selection, not a statistical event (and it must stay evidence-free, §3.1).
- **State changes** (shift/capsLock/surface switch/pending-space indicator): a
  `TYPE_WINDOW_CONTENT_CHANGED` event on the affected node, exploration-gated only.
- **Long-press popup:** `ACTION_LONG_CLICK` on a key with `alternatives.size >= 2` opens the
  same popup state the touch path opens (`HorizontalLongPressPopup` geometry, including the
  alternating arrangement); while open, the popup cells are virtual views announcing their
  alternative, and `ACTION_CLICK` on one routes to the existing
  `onLongPressAlternative(key, alternative)`. Clicking outside dismisses. No drag semantics
  under a11y — selection is explicit (the D-145 (Popup Centres the Preselected Cell)
  preselection is irrelevant on this path).
- **Not exposed as nodes:** the glide surface (D-516), cursor control (D-401), space-swipe
  zones. Unreachable under exploration — that IS the documented non-goal, not an omission.

### 3.3 Suggestion bar (`SuggestionBarView`) — real views, standard accessibility

- The chips are `TextView`s: TalkBack already reads their text and `performClick`s them on
  double-tap (accessibility clicks bypass the bar's `dispatchTouchEvent` interception — the
  D-655 rescue machinery never sees synthetic a11y clicks; pinned by a Robolectric test).
- **Accessibility actions replace the drag gestures** a TalkBack user cannot perform: reject
  ("Nicht übernehmen"), forget, forbid/lock — one `addAccessibilityAction` per chip, routed to
  the existing `onForgetLearned`/`onForbidLearned`/`onBlacklist`/reject listener seams. The
  painted trash/forget zones (D-247 (Vergessen-Zone Colour Pair)) and the D-488 (Blacklist
  Confirmation Chip) drags get button-equivalents; the takeover confirm-chips already carry
  text.
- **Amber LLM chips (D-648 (LLM Chips Amber))** get `contentDescription` "KI-Vorschlag: X" (one
  format string). The D-682 emoji chips get the same keyword-derived description the emoji panel
  uses (§3.4) — same asset, one rule.

### 3.4 Emoji panel (`EmojiPanelView`) — real views, standard accessibility

- Cells (`TextView`): `contentDescription` = keyword-derived description from the D-317/D-664
  keyword asset (primary keyword, DE with EN fallback — the same language behaviour as search),
  resolved at the existing cell-bind time (lazy; never a bulk materialization), fallback the
  emoji character itself.
- Tabs: 9 new category-name strings (the panel has no category-name strings today — the D-667
  (Feature Overview: Emoji Entry) finding), selected state via `STATE_SELECTED`. Skin-tone row
  (D-666): six tone descriptions.
- Favorites deletion (D-666's long-press → confirmation chip) works under TalkBack as-is:
  double-tap-and-hold synthesizes the long click on a real view, and the confirmation chip is a
  text chip.

### 3.5 Extra row and inline autofill bar

- All buttons of `ExtraRowView`, its menu (`ExtraRowMenuView`) and the switches in the suggestion bar (`FieldModeButton`) carry content
  descriptions since D-713 (Extra Row Cleanup) — a completeness audit only, no redesign.
- `InlineSuggestionsBarView` (P-06 autofill chips; canvas-drawn per its own KDoc): v1 sends ONE
  exploration-gated display announcement per refresh (few, short-lived items); full virtual
  views are deliberately not built for v1.

### 3.6 Strings & locales

New `a11y_*` group (~35 entries): function-key labels, caps/shift state strings, page names,
Enter, the chip action labels, the amber prefix, 9 emoji category names, 6 tone names — all 32
locale files, `UiLocaleConsistencyTest` green, per §18's app-localisation rules. No strings for
character keys (the character) or emoji cells (the keyword asset).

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
the device round's evidence, §2.6), full virtual views for the inline autofill bar.

## 5. Tests

1. Pure label-mapper unit tests: `Key` → char/resource over every `KeyCode`, both hint fields,
   TEXT/EMOJI/LETTERS/SYMBOL keys, the url/email bottom rows.
2. Robolectric `KeyboardAccessibilityTest`: delegate installed; visible node set per surface
   (letters/numbers/email/url); labels + the shift `stateDescription`; `ACTION_CLICK` reaches
   `onKeyListener`; `ACTION_LONG_CLICK` opens the popup and the popup cells are exposed and
   clickable; exploration-off sends nothing; the a11y path writes no touch-model evidence.
3. `SuggestionBarViewRoboTest` additions: chip actions present and routed to the existing
   listeners; the amber description; the D-682 chip description.
4. `EmojiPanelViewRoboTest` additions: cell/tab/tone descriptions from the keyword asset; the
   favorite long-press still never commits.
5. Existing suites stay green (`UiLocaleConsistencyTest`, `FeatureCatalogTest`, the
   `SuggestionBar*` family, `SkinViewsRoboTest`).

## 6. Implementation checklist (files)

1. `keyboard/KeyboardAccessibilityHelper.kt` (new) + `AdaptKeyboardView.kt` wiring (delegate,
   popup nodes, state events, the click seam, the gate).
2. `suggestion/SuggestionBarView.kt` — chip descriptions + accessibility actions.
3. `emoji/EmojiPanelView.kt` — cell/tab/tone descriptions.
4. `keyboard/ExtraRowView.kt` — description completeness audit.
5. `keyboard/InlineSuggestionsBarView.kt` — display announcement.
6. 32 strings files — the `a11y_*` group.
7. `FeatureCatalog` — one new entry (next free f-number at round time; `FeatureCatalogTest`).
8. Tests per §5.
9. Docs: spec addendum (a new numbered section after §53 — verify the newest section number at
   round time), Progress stub, next free History section (verify the newest `## §`); the Topics
   row landed with the planning docs commit (2026-12-23); plan moved to done via `git mv`.
10. Version bump at round end, edited before the build; re-read `app/build.gradle.kts` for the
    next free numbers (never assume).
11. Build + unit tests green; commits per the one-commit-per-step rule.

## 7. Device checklist (user — one TalkBack round in a chat app)

1. Explore the keyboard: every key highlights and announces, row-major order; every surface
   reachable (letters → ?123 → symbol/math pages → ABC → emoji panel → back).
2. Double-tap types the character; Shift/Caps announce state changes; auto-caps shift announces.
3. Double-tap-and-hold opens a letter's popup; cells announce; selection commits; dismissal
   works.
4. Backspace deletes per double-tap without spam; the hold-repeat evidence question (§2.6)
   decided and recorded.
5. Chips: the word is announced; amber chips say AI origin; reject/forget/forbid actions are
   reachable and correct; the D-682 emoji chips announce sensibly.
6. Emoji panel: cells announce keyword names (German); tabs and the tone row described;
   favorites long-press → confirm chip works.
7. Extra row buttons announce (audit result).
8. Autofill inline chips announce once per display.
9. TalkBack OFF: typing untouched — flash feedback, haptics, the D-655 chip taps, backspace
   hold, D-670 double-space all normal (the regression sanity).
10. Password/incognito field: no chip content from field contents (D-650), X-01 carries no a11y
    lines (D-675/D-150), nothing learned anywhere.
