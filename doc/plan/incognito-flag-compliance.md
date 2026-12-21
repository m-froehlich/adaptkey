# AdaptKey — Plan: Incognito Flag Compliance + Manual Incognito Toggle (D-669)

**Status: IMPLEMENTIERT (2026-12-21, v1.5.54/739, 2,636 tests green in both variants) — device
acceptance pending (the §7 checklist); the plan stays here until the user confirms, then moves to
done with the ABGESCHLOSSEN header.**

Origin: the gap analysis `doc/analysis/feature-gap-vs-mainstream-keyboards.md` (Tier 2,
"Incognito flag compliance", effort S) — a platform expectation (private-browser tabs and many
apps send `EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING`), an exact fit with the provably-offline
promise, and an F-Droid reviewer item. Verified before planning: the flag is never read today
(grep-verified; the only `imeOptions` read is G-07's enter-action, `AdaptKeyService.kt:4719`).
The seam is D-650 (Password Field Hygiene)'s field-concept architecture: the `isPasswordField`
property computed in `onStartInput` beside `urlMode`/`emailMode`, the pure decision class
(`DeferredSpacePolicy`), the D-150 (Log: 1 Minute, Passwords Never) `diag()` choke point, the
ordered field-change cleanup block, and the audit-table format of `password-field-hygiene.md`
§4. This mode joins that architecture; it does not add scattered ifs.

## 1. Interpretation (nothing personal goes in, nothing personal comes out)

- The flag is its own field mode, deliberately NOT merged with `TYPE_TEXT_FLAG_NO_SUGGESTIONS`:
  the platform documentation says an IME with a distinct personalized-learning concept must keep
  the two apart — AdaptKey has that concept. External `NO_SUGGESTIONS` fields stay exactly as
  today (`noSuggestionsField` remains own-app-only per D-303 (Google Keep Retest Confirmed); its
  package check is load-bearing, not defensive).
- In an incognito-effective field:
  - **Nothing is learned** from the field (word/bigram/trigram writes, pending counts, casing
    overrides, credentials, blacklist writes — the §4 table).
  - **Nothing personal is read**: suggestion candidates come from the bundled dictionary and the
    packs' own bundled bigrams only; the learned store (W-01, structurally isolated) is not
    queried for this field. Autocorrect stays active on that bundled basis.
  - **The mini-LLM stays active** (user call): inference only — no persistence, no network; under
    the bundled-only candidate rule it inflects/completes over bundled chips exactly as
    D-654 (Qwen3 Casus Engine) describes ("exactly the delivered candidates"). The KV-cache holds
    field text in RAM only; the existing field-change invalidation stands.
- What the flag does NOT change (all stay active in flagged fields): suggestions/autocorrect from
  bundled data, §6 capitalization, the D-416 (Auto-Space Delayed) auto-space line, D-657 (Time
  Completion Chips), the V-01 clipboard chip, glide inference, and tap resolution from the
  existing touch model (the write/read split, §4).

## 2. The manual incognito toggle (user design, 2026-12-21)

- A new extra-row toggle button, placed at the row's left side directly next to the 🔑
  credential-mode button. Glyph consistent with the row's existing text glyphs (🔑/🎯/⚙): preset
  🕶, with a vector drawable as the fallback if the device check shows inconsistent rendering
  (confirmed call). Inserting it shifts the 🌐/emoji buttons one slot right via the existing
  dynamic `slotMarginStart` mechanic (re-localized at implementation).
- The button is control AND indicator: pressed = incognito effective, whatever the origin.
- **Row pinning (confirmed call):** while incognito is effective, the extra row stays open — the
  row's open state becomes a derived property of the mode ("effective ⇒ row open whenever the
  keyboard presents"), an explicit exception to the §48 "never carry an open extra row into a
  fresh field" close (`AdaptKeyService.kt:3500`). The swipe-down dismiss is suspended while
  pinned; the toggle is the only off-switch. The deactivation tap closes the row immediately
  (confirmed call), reusing the existing close path (the D-554 number-row reveal dies with it,
  as at every row close).
- Manual activation reaches the row through the established open paths (D-554 swipe-up reveal,
  the credential/URL auto-opens) or the flag's own auto-open below.
- Strings: ONE new string (the button's content description, "Inkognito-Modus") × 32 locale files
  (`UiLocaleConsistencyTest` chases it). No feature-catalog/tips entry this round (deferred
  follow-up).

## 3. State model (confirmed calls, 2026-12-21)

3.1 Sources:
- `flagField` — per-field, decoded from `EditorInfo.imeOptions` at `onStartInput` (beside
  `isPasswordField`).
- `sessionIncognito` — the manual session state: ON until the user taps it off; persists across
  field changes (this is what pins the row); in-memory for the service's lifetime, not persisted
  across service restarts.
- `fieldOverrideOff` — a per-field OFF override, set only by tapping the flag-pressed button off;
  cleared at every `onStartInput` (the `credentialModeManuallyActivated` reset precedent).

3.2 `effective = sessionIncognito || (flagField && !fieldOverrideOff)`; tap semantics:

| Tap in | Effect |
|---|---|
| unflagged field, session off | `sessionIncognito = true` — row opens (if closed) and pins |
| unflagged field, session on | `sessionIncognito = false` — row closes immediately |
| flagged field, session off (flag-pressed) | `fieldOverrideOff = true` — button unpressed; row stays open for this field only |
| flagged field, `fieldOverrideOff` set | override cleared — button pressed again |
| flagged field, session on | `sessionIncognito = false` **and** `fieldOverrideOff = true` — the just-expressed wish holds for this field; the next flagged field re-presses |

- Flagged fields auto-press the button and auto-open the row (the credential/URL auto-open
  precedent), so the indicator is always visible and reachable where the flag applies.
- Password fields: the toggle stays reachable and harmless — password hygiene short-circuits
  first and dominates; pressing it there changes nothing observable (documented in §4).

## 4. Suppression audit (the round's core work; D-650 §4 table format)

Derived terms (the incognito bit joins the field-concept architecture as derived shield terms,
not scattered ifs), computed in `onStartInput` beside `isPasswordField`:
- `incognitoEffective` (per §3.2),
- `learningSuppressed = isPasswordField || loginFieldKind != NONE || urlMode || noSuggestionsField || incognitoEffective`
  — the ONE term every content-learning write consults,
- `candidatesBundledOnly = incognitoEffective` (the login/URL/own-noSuggestions/password fields
  keep their existing full verbatim bypass),
- `touchLearningAllowed = !incognitoEffective` (user call: touch-zone learning suspended) beside
  the existing C-26 switch — pushed to the view like `glideFieldAllowed`.

| Mechanism | Today | Measure |
|---|---|---|
| `learnWord`/`learnWordStrong` (+ PendingLearnStore increments, W-02 threshold, W-03 "Gelernt" chip arming) | guarded via the login verbatim short-circuit / password fields | `learningSuppressed` gate at the entry |
| `learnContext` (bigram/trigram writes) | same paths | same gate |
| `reinforceFromTier3` + the verdict cache | same paths | same gate |
| A-07/D-140 (Rejected Words Are Unlearned) undo-relearn paths, A-05/A-06 split/merge learns | same paths | same gate |
| Credential capture (`captureCredentialIfLoginField`, P-02/P-04) | PASSWORD excluded unconditionally | incognito joined to the exclusion; the manual credential toggle cannot override incognito — the flag wins absolutely (confirmed call) |
| D-646 (Double-Shift Case Learning Migration) | whole action no-ops in password fields | the flip STAYS in incognito (a visible, deliberate text edit — unlike the masked password case), the three store writes behind it are suppressed |
| G-04 trash-drag blacklist / pending-blacklist writes | reachable wherever chips show | suppressed in incognito — no personalization writes at all; the ephemeral chip rejection itself still works (confirmed call) |
| Suggestion pipeline | learned store queried alongside the bundled one | read gate at the learned-store query seam: not queried when `candidatesBundledOnly` |
| Touch-zone learning (T-03/T-04, `OffsetModel.record`) | gated only by C-26 (D-474 (Touch-Zone Learning Freezable)) | additionally gated on `touchLearningAllowed`; the D-474 freeze semantics apply unchanged (nothing discarded, `unrecord()` treats never-recorded taps as no-op, mid-field switching safe); the learned model is still READ for key resolution and raw-coordinate correction — suppression is write-only |
| Touch-zone seed retro-fill (D-656 (Touch-Zone Seed Gaps)) | seed-side, not tap-derived | confirmed untouched |
| Diagnostics X-01 | password-only exclusion at the `diag()` choke point (D-150 (Log: 1 Minute, Passwords Never)) | deliberately UNCHANGED — user call 2026-12-21: the log is settings-gated, default off, on-device only; "who needs it, wants it here". Documented so a reviewer question has an answer in the docs |
| §48 close / D-554 (Swipe Up: Number Row + Extra Row) reveal invariant | row closes at every field change | the §2 pinning exception; "revealed ⇒ row open" still holds (the reveal itself still dies at every row close) |
| Both flags together | password hygiene strictest | password short-circuits before incognito is consulted; incognito adds nothing inside a password field |

## 5. Implementation sketch

1. `IncognitoPolicy` (pure, `DeferredSpacePolicy` pattern): flag decode from the raw `imeOptions`
   Int (`EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING`), the §3.2 effective/transition function,
   the shield derivations. Plain JUnit — no framework types beyond the Int (the
   `LoginFieldDetector` raw-Int precedent).
2. Service: `onStartInput` — clear `fieldOverrideOff`, decode, evaluate `effective`, run the
   existing field-change cleanup block, push the state to the view (`touchLearningAllowed`) and
   the extra row (pressed state, open/pin).
3. `ExtraRowView`: the new button (glyph, pressed visual per the `credentialModeActive` background
   pattern), the pinning exception, the swipe-down suspension, the slot shift.
4. Guards: `learningSuppressed` at the write entry points; the read gate at the learned-store
   seam; the view touch gate.
5. Tests: `IncognitoPolicyTest` (decode, transitions, derivations). No service harness
   (D-619/D-632/D-642/D-647 precedent) — the field-change and row sequences stay device-list
   items.
6. Strings: 1 × 32 locale files.

## 6. Docs, number, commits, version

- Topics row D-669 booked in the intro commit; History § and Progress entry at round end.
- `rules/version-bump.md`: one closing bump as its own commit after a green suite (both variants),
  before the device-glance build.
- Plan moves per the established pattern: IMPLEMENTIERT header while device acceptance is pending,
  `git mv` to done/ with the ABGESCHLOSSEN header after the user confirms.

## 7. Device list (device confirmation, round rhythm)

1. Private tab of the installed browser (Chrome/Firefox): the toggle auto-presses, the row
   auto-opens; the bar shows bundled suggestions; no learned-word or learned-bigram chips.
2. Type a new word repeatedly in a flagged field: no "Gelernt: X" chip; the Learned-Words editor
   stays without it afterwards; pending counts untouched.
3. A learned bigram from an ordinary session produces no chip in a flagged field; the same pair
   still chips in an ordinary field.
4. Manual toggle in an ordinary field (via swipe-up row reveal): session pins across a field
   change (row stays open, button pressed); tap off closes the row immediately.
5. Flagged field, tap off: button unpressed, full suggestions (incl. learned) return for this
   field only; the next flagged field re-presses.
6. Touch zones: after typing in incognito the calibration statistics are unchanged; the next
   ordinary field learns again; tap resolution feels unchanged.
7. A password field that also sends the flag: password hygiene unchanged (auto-space, empty bar,
   no learning).
8. LLM in a flagged field: chips appear (bundled-only sources), the amber casus correction works.
9. Diag log enabled in a flagged field: content still logged (per the F3 call).
10. Suite green in both variants; `UiLocaleConsistencyTest` green with the new string in all 32
    locale files.
