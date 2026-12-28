# AdaptKey — Plan: Try-It-Out Tab + Settings Shell (D-671)

**Status: DONE — implemented and confirmed on the phone 2026-12-27 (1.6.20). Plan created 2026-12-21
(D-671); scope revised 2026-12-22 in the planning chat, checked against the code and corrected 2026-12-27 (§0, "From the 2026-12-27 chat"):
the field no longer sits as a header above the old root list — this plan now builds the settings
app's two-tab shell (Ausprobieren | Einrichten) plus the always-visible version footer. It is the
foundation the companion plan `onboarding-wizard.md` needs: that plan marries the onboarding into
the Einrichten tab and dissolves the root list into the accordion. The precondition
`incognito-flag-compliance.md` is landed and device-confirmed
(1.5.54/739) — this plan consumes that machinery and changes one thing in it: the swipe-down
exception for this field (§2).**

**Revised 2026-12-28 (1.6.21) after the first use, by the user's decision, and confirmed on the phone; where the
text below differs, this applies:** the field is a large outlined box that fills the tab instead of one to three lines (S3, §2). It has the
focus and the keyboard opens on app start, on every switch to the tab and right after AdaptKey has been selected
(K5, §4), except in landscape. The version stands in the box as a watermark that makes way for text; the footer
is shown on Einrichten only (S2, §4).

Origin: chat meeting 2026-12-21 (the SwiftKey pattern — the app opens not with a bare settings
list but with a "try it out" text field; typing into it brings up the real keyboard with every
currently active setting). The problem it solves: the feedback loop for tactile settings (C-01 key
widths, long-press delay, popup hysteresis, haptics, skins D-644 (Keyboard Skins), glide) is open
today — change a setting, leave the app, type somewhere else. The infrastructure exists: D-543
(Settings: Live Sync) mirrors every change into the running IME instantly. The 2026-12-22 chat
promoted the field from a root-page header to the entry experience of the whole app. Size S-M.

## 0. Design calls

From the 2026-12-21 chat:

- **F0 — real IME.** The field shows the REAL keyboard through the platform IME path — no embedded
  preview view (a preview would be a second implementation drifting against the real pipeline
  forever). The price is the activation funnel, which §3 turns into the feature's own win (the
  most common IME problem: installed but never activated).
- **F1 — field signal: consume the landed mode as-is.** The field sets
  `EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING` and nothing else — no extras key, no own DEMO
  field mode. The state display is the landed extra-row behavior: a flagged field auto-presses the
  🕶 toggle and auto-opens the row, so the state is visible exactly where it applies
  (`incognito-flag-compliance.md` §2/§3). This call dissolves the meeting's original
  "incognito + touch-learning exception" idea: the landed `touchLearningAllowed = !incognitoEffective`
  freezes touch-zone learning in flagged fields (write-only), so the demo field learns no touch
  zones either — a deliberate known property (§1).
- **F2 — status card.** The three-state activation card, collapsing to a one-liner when ready (§3).
  It is built on the existing `KeyboardSetup` and replaces the setup row of the settings root (K1).
- **F4 — consumers.** Self-contained component; the tips need no code (§5).

From the 2026-12-22 chat (the shell revision):

- **S1 — the tab bar is THIS plan's job.** "Ausprobieren" must not later be re-homed into a shell
  built by another plan: the tab bar over the settings ships here, the field lives in its tab from
  day one. The Einrichten tab shows today's root content (without the setup row, K1); the accordion conversion is
  `onboarding-wizard.md`'s job.
- **S2 — version footer here.** The app version moves into an always-visible footer below both
  tabs — deliberately redundant to the Info screen's `info_version` entry, which STAYS. The
  motivation: the version had been displaced into Info (position 8 of 8 in the root order), and
  bug reports need it at a glance. Only the open keyboard hides it (§4, "Insets").
- **S3 — no collapse.** The chevron/collapse mechanics of the original header design die: a
  full-height tab needs no collapsing, and the field may grow to three lines.

From the 2026-12-27 chat (check against the code):

- **K1 — reuse `KeyboardSetup`.** The settings root already has a keyboard-setup row with exactly the
  three states, its strings in all languages and its tests. The card takes over that logic and those
  strings, and the row is removed, so the hint does not appear twice (§3).
- **K2 — swipe down works in this field.** Incognito pins the extra row and thereby blocks swiping
  down, which would make that gesture impossible to try here of all places. It is released for this
  field only; the incognito flag stays (§2).
- **K3 — the keyboard's gear button opens Einrichten**, not the start tab (§4).
- **K4 — no nested fragments.** `TryItOutView` sits beside the existing `settings_container`; the tabs
  only switch which of the two is visible (§4).
- **K5 — the keyboard comes back with the tab.** Leaving Ausprobieren hides the keyboard; returning
  reopens it if it was open (§4).

## 1. Interpretation — what the field demonstrates (and what it deliberately doesn't)

- From the IME's point of view the demo field is an ordinary third-party incognito field. Every
  landed D-669 (Incognito Flag Compliance + Manual Incognito Toggle) behavior applies unchanged:
  nothing personal is learned (word/bigram/trigram writes, pending counts, casing overrides,
  credentials, blacklist writes), nothing personal is read (bundled-only suggestions — learned-only
  candidates dropped, learned boosts skipped), the mini-LLM stays active inference-only over
  bundled chips, tap resolution keeps using the learned touch model, and ONLY the recording of new
  touch samples pauses.
- The live both-modes demo comes free with the landed tap semantics: in a flagged field, tapping
  the pressed 🕶 toggle sets the per-field OFF override — full suggestions incl. learned return
  for exactly this field; tapping again re-presses. The field is thus the one place where the user
  can flip between the incognito and the full personal keyboard in one spot and SEE the difference.
- **Known property, deliberate:** the field demonstrates the incognito-filtered keyboard. Learned
  word/bigram chips, learned casing overrides and new touch-zone samples are absent BY DESIGN, and
  the pressed 🕶 button is the visible why.

## 2. The field (the signal)

- The `TryItOutView` component's EditText sets
  `imeOptions |= EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING` programmatically — the XML
  `android:imeOptions` attr does not carry the platform flag. The service needs no change to
  recognise it: `IncognitoPolicy.isFlagged` masks and decodes the bit from the raw `imeOptions` on
  every API level.
- **Swipe-down exception (K2), the only service change for the field.** Today
  `dismissKeyboardOrCloseExtraRow()` returns early while `incognitoEffective`, and
  `ExtraRowView.swipeDownSuspended` blocks the same swipe on the row itself. In a flagged field of our
  own package without a manual incognito session, neither applies: the first swipe down closes the
  extra row, the second hides the keyboard, subject to the user's swipe-down setting as everywhere.
  Incognito itself stays effective, also with the row closed. A manual incognito session keeps the row
  pinned here too, and flagged fields of other apps behave as before. The decision whether the row is
  pinned becomes one pure function in `IncognitoPolicy`, used by both places.
- The field deliberately does NOT set `TYPE_TEXT_FLAG_NO_SUGGESTIONS`: that would trigger the
  D-303 (Google Keep Retest Confirmed) own-package verbatim bypass (`AdaptKeyService.kt:500`) and
  turn the demo into a dead field. Everything displayable must stay displayable — the incognito
  profile alone handles the personal side.
- Multi-line demo field: `textCapSentences | textMultiLine`, `minLines 1`, `maxLines 3` — newline
  commits let the user exercise sentence-start behaviour (the D-651 (Sentence Boundary Cuts the
  N-Gram Chain) chain cut included). No special enter action, no collapse semantics.

## 3. The status card (the activation funnel)

- The state comes from the existing `KeyboardSetup.current( context )`; no second implementation:
  1. **`ENABLE`** (not an enabled input method) → line + button into the system IME settings
     (`Settings.ACTION_INPUT_METHOD_SETTINGS`). The field is not focusable.
  2. **`SWITCH`** (enabled, not the current keyboard) → line + button into the IME picker
     (`InputMethodManager.showInputMethodPicker()`). The field is not focusable.
  3. **`DONE`** → the card shrinks to a one-liner ("AdaptKey is active — every setting applies live
     in this field"); the field becomes focusable.
- **Re-evaluated on attach, in `onResume` and in `onWindowFocusChanged( true )`.** The last one is
  required: the IME picker is only a dialog over the activity, so choosing a keyboard there does not
  pass through `onResume`. `SettingsActivity` already does this for the setup row.
- **The card replaces the setup row** of the settings root: `addKeyboardSetupRow`,
  `refreshKeyboardSetup`, `onKeyboardSetupClicked` and their constants leave `SettingsFragment`;
  the cases of `KeyboardSetupRowRoboTest` move to the card.
- Rationale: without steps 1–2 the whole feature is dead (the real keyboard renders only as the
  selected IME); the funnel is the installed-but-never-activated problem turned into an affordance,
  visible on the first app open of every fresh install.
- **With `onboarding-wizard.md`:** its start-tab rule opens Einrichten while the wizard is incomplete,
  but only once `KeyboardSetup` is `DONE`; until then Ausprobieren opens, so this card stays visible on
  a fresh install.

## 4. The shell: two tabs + version footer

- `activity_settings.xml` becomes a vertical shell: the tab row on top, the tab content in the middle
  (weight = 1), the version footer at the bottom. The tab row is a Material `TabLayout` (the library
  is already a dependency; it announces the selected state for accessibility).
- **Tab content (K4):** a `FrameLayout` with two children, `TryItOutView` and the existing
  `settings_container`; switching tabs only toggles their visibility. The settings fragments stay in
  the activity's own fragment manager under the same container id, so navigation, search and the
  existing tests keep working, and both tabs keep their scroll position and state. The active tab is
  part of the saved instance state.
- **Tab „Ausprobieren" (start tab):** the `TryItOutView` at full height — funnel card (§3) above
  the field (§2). Reserve breathing room below the field for the later gesture cheat-sheet named
  in `onboarding-wizard.md` (nothing built there in this plan).
- **Tab „Einrichten":** today's root content without the setup row (§3): the argument-less
  `SettingsFragment` with the eight entry rows; tapping a category still opens its sub-screen fragment
  (replace + back stack) INSIDE the tab. Sub-screen navigation, the search flow and the settings
  themselves stay exactly as today — the accordion conversion is `onboarding-wizard.md`'s job.
- **Start-tab rule in this plan: Ausprobieren**, except for the gear button and deep links below. (The
  wizard's start-tab rule rides `onboarding-wizard.md` and will replace this rule there.)
- **Gear button (K3):** `openSettingsAppFromExtraRow` passes an extra that activates Einrichten; an
  open sub-screen there stays open. The intent also gets `FLAG_ACTIVITY_SINGLE_TOP`, so a tap while
  typing in the field itself reaches `onNewIntent` of the running activity instead of stacking a second
  one. `onNewIntent` ignores intents without `EXTRA_SCREEN` today and has to handle the new extra.
- **Toolbar:** title, up arrow and search depend on the active tab AND the shown screen. The settings
  fragment also resumes while its tab is hidden and then calls `onScreenShown`; that call must only
  record the screen, never change the toolbar over Ausprobieren. Ausprobieren shows the app's settings
  title, no up arrow and no search; switching tabs closes an open search.
- **Calibration offer:** `maybeOfferCalibration` runs in the root fragment's `onResume` and would
  therefore open its dialog over Ausprobieren on the first start. It moves to the first time Einrichten
  is actually shown; the shown-once flag is set only then.
- **Deep links:** `EXTRA_SCREEN` intents activate the Einrichten tab first, then open the sub-screen
  as today. The only user today is the settings search.
- **Back:** inside Einrichten sub-screens the back stack pops as today; from the root it leaves the
  app. On Ausprobieren back always leaves the app, also while a sub-screen is open in the hidden
  Einrichten tab: a callback registered after the fragment manager's own one takes the event, so the
  hidden back stack is never popped unseen.
- **Keyboard and tab switch (K5):** leaving Ausprobieren remembers whether the keyboard was open,
  clears the field's focus and hides the keyboard explicitly (hiding a view does not reliably do so).
  Returning focuses the field and shows the keyboard again if it was open. A plain app start does not
  open the keyboard.
- **Version footer:** versionName + versionCode, read from the installed package, below the tab content
  on BOTH tabs. `info_version` in settings_info.xml stays as it is and keeps showing the versionName
  only (deliberate redundancy).
- **Insets:** the tab row stays visible above the keyboard. The footer pads the navigation bar; while
  the keyboard is open the footer is hidden and the content ends above the keyboard, so the field and
  search results are never covered (the D-80/D-151/D-188 edge-to-edge seam applies; `targetSdk` 35
  enforces edge-to-edge on Android 15, older versions may already resize the window, so the inset must
  not be applied twice).

## 5. Component and consumers

- `TryItOutView` (a FrameLayout in the settings package) inflating `view_try_it_out.xml`: status
  card (line + button), the EditText (§2). The state comes from `KeyboardSetup` (§3); the shell embeds
  the component and tells it when to re-check and when its tab is shown or left.
- Named consumers, per F4: the gesture-tip machinery (D-625 (Onboarding Step "Gestures"),
  D-626 (Gesture-Tip-Queue)) uses the field as the sandbox with NO code — tips fire wherever the
  user types, and the field guarantees a place to try each gesture immediately. A gesture
  cheat-sheet on this tab is `onboarding-wizard.md`'s named follow-up candidate, not built here.
- Boundary to the feature catalog D-89 (Feature-Overview Catalog): the catalog explains (f50
  already names the incognito field behavior, landed with D-669), the field exercises. No catalog
  entry for the tab itself — it is visible by construction.

## 6. FAQ (approved calls)

- **Gesture tips fire in the field: yes.** The once-per-session queue (D-626 (Gesture-Tip-Queue))
  is untouched; a tip shown while typing in the field lands exactly where the gesture can be tried.
- **Full keyboard: yes.** Extra row, gestures, popups, glide, skins — there is no reduced "demo
  keyboard". The only field-specific property is the flag (§2); the difference lives in the field's
  learning profile, never in the keyboard's feature set.
- **What the USER learns vs. what the KEYBOARD learns:** the user learns features and gestures (the
  tips are the teachers); the keyboard learns nothing personal in this field and no new touch
  samples (§1).
- **No onboarding dialogs over the field:** the tab is modal-free; nothing blocks typing;
  suggestion-bar chips are the only teacher in the field.
- **Tab switch while the keyboard is open:** the keyboard closes and comes back on return (§4).
- **Why is swiping down allowed here but not in other incognito fields?** There the pinned row shows
  the user that another app asked for incognito. Here the state is known, and the gesture is one of the
  things to be tried (§2).
- **The Einrichten search field stays an ordinary field** (not flagged) — deliberate; the demo
  field is the app's only flagged field.
- **Strings × 32 locale files** (`UiLocaleConsistencyTest` chases them).

## 7. Strings (4 × 32)

The two inactive states reuse the existing strings, already present in all languages:
`keyboard_setup_enable_summary` / `keyboard_setup_switch_summary` as the line,
`keyboard_setup_enable_title` / `keyboard_setup_switch_title` as the button.

New, reference wording (English source strings; final wording at implementation):

1. `try_it_out_hint` — "Type here to try AdaptKey"
2. `try_it_out_status_ready` — "AdaptKey is active — every setting applies live in this field"
3. `tab_try_it_out` — "Try it out"
4. `tab_setup` — "Set up"

The version footer renders programmatically (no string); the field is not a preference, so it
joins neither the settings search index nor the catalog.

## 8. Implementation sketch

1. `activity_settings.xml` — the shell: tab row, `TryItOutView` beside `settings_container`, footer.
2. `settings/TryItOutView.kt` + `res/layout/view_try_it_out.xml` — the component: the flag (§2),
   the card on top of `KeyboardSetup` (§3).
3. `SettingsActivity.kt` — tab switching and saved tab, toolbar per tab, back callback, gear extra and
   deep-link tab activation, calibration offer, keyboard on tab switch, insets; the setup row goes.
4. `IncognitoPolicy.kt`, `AdaptKeyService.kt` — the swipe-down exception (§2) and the gear extra (§4).
5. Strings × 32 locale files.
6. Tests:
   - JVM: the pinning decision in `IncognitoPolicy` (own flagged field, foreign flagged field, manual
     session in both, override off).
   - Robolectric, following the existing settings tests: start tab; gear extra and deep link activate
     Einrichten, on start and via `onNewIntent`; back on Ausprobieren with an open hidden sub-screen
     leaves the app and does not pop it; toolbar and search per tab; no calibration offer before
     Einrichten is shown; the active tab survives recreation; the footer text; the three card states
     including the re-check on window focus; the field carries the incognito flag.
   - Existing tests of the settings root adapt where they assume that it is the start page.
   - The suite must stay green in both variants, `UiLocaleConsistencyTest` with the 4 strings.
   - Keyboard behaviour in the field stays on the device list (no service harness).
7. History § and Progress entry at round end.

## 9. Number, commits, version

- Topics row D-671 (revised to this scope) is booked together with this plan file; the companion
  plan books D-672 (`onboarding-wizard.md`).
- `rules/version-bump.md`: one closing bump as its own commit after a green suite (both variants),
  before the device-glance build.
- Plan moves to done/ (`git mv`, ABGESCHLOSSEN header) after the user's device confirmation.

## 10. Device list (device confirmation, round rhythm)

1. Start tab: opening the app lands on Ausprobieren without a dialog over it; the version footer
   sits below; the Einrichten tab shows today's root list and its sub-screens open with back
   navigation as today. On a fresh install the calibration offer appears on first opening Einrichten.
2. Ready state: tap → the real keyboard opens; the extra row auto-opens with the pressed 🕶
   toggle; the bar shows bundled-only suggestions (no learned chips) — the landed indicator story,
   now in our own field.
3. Live sync: with the keyboard open, switch to Einrichten (the keyboard closes), change a tactile
   setting (key widths C-01, long-press delay, a skin D-644 (Keyboard Skins), haptics), switch back →
   the keyboard reopens by itself and reflects the change (D-543 (Settings: Live Sync)).
4. Both modes live: tap the pressed 🕶 in the field → unpressed, full suggestions incl. learned
   for exactly this field; tap again → pressed, bundled-only again.
5. Nothing personal sticks (with 🕶 pressed): type a new word repeatedly plus full sentences → no "Gelernt" chip;
   the Learned-Words editor stays without it; calibration statistics unchanged (touch freeze is
   write-only — existing zones still resolve).
6. Funnel 1 (AdaptKey disabled in system settings first): the card shows "not enabled", the button
   opens the system IME settings; returning flips the card to funnel 2 without a restart.
7. Funnel 2: the button opens the IME picker; choosing AdaptKey collapses the card to the ready
   one-liner and the field becomes focusable.
8. Tab state: switch tabs and back — scroll positions, entered field text and open sub-screens
   survive; rotation/process death restores active tab and content sensibly. With a sub-screen open
   in Einrichten, back on Ausprobieren leaves the app.
9. Search: the search menu shows only on the Einrichten tab's root page; a search result deep link
   activates Einrichten and opens the right sub-screen.
10. Footer: shows version and code of the installed build on both tabs; the version matches the Info
    screen. With the keyboard open, neither the field nor the search results are covered, on Android 15
    and on an older version.
11. A gesture tip armed in the queue appears while typing in the field and can be tried in place.
12. Swipe down in the field: closes the extra row, then hides the keyboard; swiping up reopens the
    row, 🕶 still pressed. In an incognito field of another app and in a manual incognito session the
    row stays pinned as before.
13. Gear button: opens Einrichten, from another app and from the field itself; back then does not
    lead through a second copy of the settings.
14. Suite green in both variants; `UiLocaleConsistencyTest` green with the 4 new strings in all 32
    locale files.
