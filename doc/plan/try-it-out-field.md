# AdaptKey — Plan: Try-It-Out Tab + Settings Shell (D-671)

**Status: OPEN — plan created 2026-12-21 (D-671); scope revised 2026-12-22 in the planning chat:
the field no longer sits as a header above the old root list — this plan now builds the settings
app's two-tab shell (Ausprobieren | Einrichten) plus the always-visible version footer. It is the
foundation the companion plan `onboarding-wizard.md` needs: that plan marries the onboarding into
the Einrichten tab and dissolves the root list into the accordion. Execution-ready, waiting for the
round's go. The precondition `incognito-flag-compliance.md` is landed and device-confirmed
(1.5.54/739) — this plan is a pure consumer of that machinery and changes nothing in it.**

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
- **F4 — consumers.** Self-contained component; the tips need no code (§5).

From the 2026-12-22 chat (the shell revision):

- **S1 — the tab bar is THIS plan's job.** "Ausprobieren" must not later be re-homed into a shell
  built by another plan: the tab bar over the settings ships here, the field lives in its tab from
  day one. The Einrichten tab shows today's root content unchanged; the accordion conversion is
  `onboarding-wizard.md`'s job.
- **S2 — version footer here.** The app version moves into an always-visible footer below both
  tabs — deliberately redundant to the Info screen's `info_version` entry, which STAYS. The
  motivation: the version had been displaced into Info (position 8 of 8 in the root order), and
  bug reports need it at a glance.
- **S3 — no collapse.** The chevron/collapse mechanics of the original header design die: a
  full-height tab needs no collapsing, and the field may grow to three lines.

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
  `android:imeOptions` attr does not carry the platform flag, and the programmatic own-field flag
  has its precedent in the W-01 casing-edit field (`LearnedWordsActivity.kt:253`). The service side
  needs zero changes: `IncognitoPolicy.isFlagged` masks and decodes the bit from the raw
  `imeOptions` on every API level.
- The field deliberately does NOT set `TYPE_TEXT_FLAG_NO_SUGGESTIONS`: that would trigger the
  D-303 (Google Keep Retest Confirmed) own-package verbatim bypass (`AdaptKeyService.kt:500`) and
  turn the demo into a dead field. Everything displayable must stay displayable — the incognito
  profile alone handles the personal side.
- Multi-line demo field: `textCapSentences | textMultiLine`, `minLines 1`, `maxLines 3` — newline
  commits let the user exercise sentence-start behaviour (the D-651 (Sentence Boundary Cuts the
  N-Gram Chain) chain cut included). No special enter action, no collapse semantics.

## 3. The status card (the activation funnel)

- States, evaluated on attach and on every `onResume` (returning from the system settings must
  re-evaluate without a restart):
  1. **Not enabled:** no entry for our package in `InputMethodManager.getEnabledInputMethodList()`
     → line + button into the system IME settings (`Settings.ACTION_INPUT_METHOD_SETTINGS`). The
     field is not focusable.
  2. **Enabled, not selected:** enabled, but `Settings.Secure.DEFAULT_INPUT_METHOD` is not our
     `AdaptKeyService` component → line + button into the IME picker
     (`InputMethodManager.showInputMethodPicker()`). The field is not focusable.
  3. **Ready:** the card shrinks to a one-liner ("AdaptKey is active — every setting applies live
     in this field"); the field becomes focusable.
- Rationale: without steps 1–2 the whole feature is dead (the real keyboard renders only as the
  selected IME); the funnel is the installed-but-never-activated problem turned into an affordance,
  visible on the first app open of every fresh install.

## 4. The shell: two tabs + version footer

- `activity_settings.xml` becomes a vertical shell: the tab row on top, the tab content container
  in the middle (weight = 1), the version footer at the bottom. Implementation shape: a two-slot
  segmented tab row (Material `TabLayout` or a simple two-button toggle — implementation choice,
  criteria: always visible, ime-inset aware, selected state announced for accessibility); the two
  tabs are two RETAINED child fragments shown/hidden (never replaced), so both tabs keep their
  scroll position and state.
- **Tab „Ausprobieren" (start tab):** the `TryItOutView` at full height — funnel card (§3) above
  the field (§2). Reserve breathing room below the field for the later gesture cheat-sheet named
  in `onboarding-wizard.md` (nothing built there in this plan).
- **Tab „Einrichten":** today's root content, unchanged: the argument-less `SettingsFragment` with
  the eight entry rows; tapping a category still opens its sub-screen fragment (replace + back
  stack) INSIDE the tab. Sub-screen navigation, the search flow and the settings themselves stay
  exactly as today — the accordion conversion is `onboarding-wizard.md`'s job.
- **Start-tab rule in this plan: Ausprobieren, always.** (The wizard's start-tab rule — incomplete
  onboarding opens Einrichten — rides `onboarding-wizard.md` and will replace this rule there.)
- **Version footer:** versionName + versionCode, rendered programmatically the same way the Info
  entry renders them, below the tab content on BOTH tabs, always visible. `info_version` in
  settings_info.xml stays (deliberate redundancy).
- **Search:** the search menu item stays bound to the Einrichten tab's root page only (today's
  `onScreenShown` condition gains the active-tab check); the Ausprobieren tab shows no search.
- **Deep links:** `EXTRA_SCREEN` intents (settings search results, tips, the catalog) activate the
  Einrichten tab first, then open the sub-screen as today.
- **Back:** inside Einrichten sub-screens the back stack pops as today; from a tab's root state
  (both tabs) back leaves the app — unchanged semantics.
- **Insets:** the tab row must stay above the keyboard; the footer sits below the ime inset so the
  keyboard covers it while typing (the D-80/D-151/D-188 edge-to-edge seam applies).

## 5. Component and consumers

- `TryItOutView` (a FrameLayout in the settings package) inflating `view_try_it_out.xml`: status
  card (line + button), the EditText (§2). All state logic lives inside the component; the shell
  only embeds it.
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
- **Tab switch while the keyboard is open:** focus leaves the field, the IME closes naturally — no
  special handling.
- **The Einrichten search field stays an ordinary field** (not flagged) — deliberate; the demo
  field is the app's only flagged field.
- **Strings × 32 locale files** (`UiLocaleConsistencyTest` chases them).

## 7. Strings (8 × 32)

Reference wording (English source strings; final wording at implementation):

1. `try_it_out_hint` — "Type here to try AdaptKey"
2. `try_it_out_status_not_enabled` — "AdaptKey is not enabled yet"
3. `try_it_out_action_enable` — "Enable keyboard"
4. `try_it_out_status_not_selected` — "AdaptKey is enabled, but not selected as your keyboard"
5. `try_it_out_action_select` — "Select AdaptKey"
6. `try_it_out_status_ready` — "AdaptKey is active — every setting applies live in this field"
7. `tab_try_it_out` — "Try it out"
8. `tab_setup` — "Set up"

The version footer renders programmatically (no string); the field is not a preference, so it
joins neither the settings search index nor the catalog.

## 8. Implementation sketch

1. `activity_settings.xml` — the shell: tab row, retained-fragment tab container, version footer.
2. `settings/TryItOutView.kt` + `res/layout/view_try_it_out.xml` — the component: the flag (§2),
   the funnel (§3).
3. `SettingsActivity.kt` — tab hosting (two retained child fragments), start-tab rule, search-menu
   tab condition, deep-link tab activation, saved-instance-state for the active tab.
4. Strings × 32 locale files.
5. Tests: no service harness (the D-619/D-632/D-642/D-647 precedent) — the funnel state is two
   system reads, and the behavior lives on the device list. The suite must stay green in both
   variants; `UiLocaleConsistencyTest` with the 8 strings.
6. History § and Progress entry at round end.

## 9. Number, commits, version

- Topics row D-671 (revised to this scope) is booked together with this plan file; the companion
  plan books D-672 (`onboarding-wizard.md`).
- `rules/version-bump.md`: one closing bump as its own commit after a green suite (both variants),
  before the device-glance build.
- Plan moves to done/ (`git mv`, ABGESCHLOSSEN header) after the user's device confirmation.

## 10. Device list (device confirmation, round rhythm)

1. Start tab: every app open lands on Ausprobieren; the field sits at full height, the version
   footer below; the Einrichten tab shows today's root list unchanged and its sub-screens open
   with back navigation as today.
2. Ready state: tap → the real keyboard opens; the extra row auto-opens with the pressed 🕶
   toggle; the bar shows bundled-only suggestions (no learned chips) — the landed indicator story,
   now in our own field.
3. Live sync: with the keyboard open, change a tactile setting (key widths C-01, long-press delay,
   a skin D-644 (Keyboard Skins), haptics — via the Einrichten tab or a sub-screen) → the field's
   keyboard reflects it immediately (D-543 (Settings: Live Sync)).
4. Both modes live: tap the pressed 🕶 in the field → unpressed, full suggestions incl. learned
   for exactly this field; tap again → pressed, bundled-only again.
5. Nothing personal sticks: type a new word repeatedly plus full sentences → no "Gelernt" chip;
   the Learned-Words editor stays without it; calibration statistics unchanged (touch freeze is
   write-only — existing zones still resolve).
6. Funnel 1 (AdaptKey disabled in system settings first): the card shows "not enabled", the button
   opens the system IME settings; returning flips the card to funnel 2 without a restart.
7. Funnel 2: the button opens the IME picker; choosing AdaptKey collapses the card to the ready
   one-liner and the field becomes focusable.
8. Tab state: switch tabs and back — scroll positions, entered field text and open sub-screens
   survive; rotation/process death restores active tab and content sensibly.
9. Search: the search menu shows only on the Einrichten tab's root page; a search result deep link
   activates Einrichten and opens the right sub-screen.
10. Footer: version + code match the Info screen's `info_version` entry on both tabs.
11. A gesture tip armed in the queue appears while typing in the field and can be tried in place.
12. Suite green in both variants; `UiLocaleConsistencyTest` green with the 8 new strings in all 32
    locale files.
