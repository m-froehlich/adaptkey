# AdaptKey — Plan: Einrichten Accordion + Onboarding Wizard (D-672)

**Status: OPEN — plan created 2026-12-22 (D-672), execution-ready, waiting for the round's go.
Companion plan: `try-it-out-field.md` (D-671) — its two-tab shell (Ausprobieren | Einrichten) and
version footer are the hard precondition and must land first; this plan marries the onboarding
into the Einrichten tab and dissolves the root list into the accordion.**

Origin: the destination concept worked out in the planning chats of 2026-12-21/22 — the app's
entry experience is the try-it-out tab (D-671), and the onboarding becomes a walkthrough through
the REAL settings categories, hosted by the new Einrichten tab. Two decisions shaped this plan:
no parallel onboarding UI (the wizard walks through the settings everyone uses afterwards — the
same dogfooding discipline as the demo field), and no gating (the wizard is guidance, never a
lock).

## 1. The Einrichten accordion

- The Einrichten tab's root list (today's eight entry rows) becomes a classic accordion: the eight
  screens' preferences render inline as collapsible sections, **one open at a time**, in the
  established `SettingsScreens.all` order (Kalibrierung is already first). Section headers carry
  today's glyph + title + summary (the root rows become the headers); the page scrolls normally.
- **Internal per-category orders stay untouched** — the D-300 (Two Reorder Requests) discipline:
  the accordion re-homes the categories onto one page, it does not re-invent their contents.
- **The screen XMLs remain the single source of truth**: the search index (`SettingsScreens.entriesOf`),
  the persisted defaults and `UiLocaleConsistencyTest` keep working unchanged. Recommended
  implementation: one hosted preference hierarchy per section, merged programmatically into the
  fragment (each screen's XML inflated under its toggleable section wrapper); the micro-mechanics
  are an implementation decision with this approach as the recommendation.
- Sub-screen fragment navigation on the Einrichten tab retires. Separate activities (Languages,
  Learned Words, Blacklist, the tier-3 model screens, the feature catalog) keep opening as today.
- Deep links (`EXTRA_SCREEN` + `EXTRA_PREFERENCE_KEY`, used by the settings search, tips and the
  catalog) become: activate the Einrichten tab → expand the target section → scroll to the key
  (the existing scroll-once machinery adapts to section coordinates).

## 2. The wizard (the walkthrough)

- Four steps, in the chat's decided order — each targets REAL settings:
  1. **Tippmuster** → the Kalibrierung section (the typing-style picker lives in the section,
     D-068 (Calibration: Ask the Typing Style)).
  2. **Tippgeschwindigkeit** → its section after the minimal re-bundling (§5).
  3. **Sprachwahl** → the Languages screen (activity step).
  4. **LLM-Verwaltung** → the tier-3 model screen (activity step; import happens there as today).
- The wizard is a slim **banner on the Einrichten tab**, above the accordion:
  "Schritt n/4 · \<step title\>" with **Weiter** and **Überspringen**. Section steps expand their
  section inline; activity steps open the activity, and in wizard mode the activity shows the SAME
  slim banner footer (the intent carries the wizard context — the generalized
  `EXTRA_FROM_ONBOARDING` pattern), so Weiter/Überspringen work identically on every step type and
  "hat man es bestätigt, wird man weitergeleitet" holds everywhere.
- **Auto-start:** first app open with no completed/dismissed flag → the Einrichten tab with step 1
  (Kalibrierung expanded) instead of the Ausprobieren start tab, once AdaptKey is the current
  keyboard. **Start-tab rule from here on**, first match wins (replacing D-671's rule):
  1. `KeyboardSetup` is not `DONE` (AdaptKey not enabled or not selected) → Ausprobieren, because the
     activation card sits there and nothing else works without it.
  2. Wizard incomplete → Einrichten with the banner.
  3. Otherwise → Ausprobieren.

  The rule only picks the tab when the app is opened; activating the keyboard does not switch tabs by
  itself. D-671's exceptions stay: the gear button and deep links always open Einrichten.
- **Completion:** all four steps seen — visited or skipped — retires the banner (a short visible
  completion beat is welcome). Nothing is gated: the checklist is guidance, never a lock; every
  navigation away pauses, never aborts.
- **State:** a tiny persisted step-flags set (the tip-store shown-flags precedent), consulted for
  the banner, the start tab and the completion. The step machine (flags, next/skip/resume) is a
  pure class, JVM-unit-tested per the house split (the `IncognitoPolicy`/`LoginFieldDetector`
  precedent).

## 3. Re-entry — always available (the skip-repair AND the testability path)

- The Info screen's `onboarding_replay` entry (`onboarding_replay_title`/`_summary`/`_done`, the
  D-625 (Onboarding Step "Gestures") era) is re-worded into the **"Einrichtungs-Assistent"**: always
  reachable, it opens the wizard in **review mode** — all four steps freely visitable in any order,
  banner shown, and a review run does NOT touch the completion state. This is both the "I skipped
  something unintentionally" repair and the repeatable path that makes the wizard testable at all.
- Named, deliberately small follow-up candidate (not built in V1): a persistent "Einrichtung
  fortsetzen" pill on the Ausprobieren tab while the wizard is incomplete. V1 ships the banner +
  the Info entry.

## 4. The keyboard-side residual card (nothing from the old intro is silently lost)

- While the wizard is incomplete, the first KEYBOARD open in any app shows ONE lightweight card —
  replacing today's multi-step intro: "Tastatur ist aktiv — Einrichtung in der App fertigstellen"
  + button → opens the app (Einrichten tab, wizard at the last open step). Never blocks typing,
  dismissible, a shown-once flag per install (the Info entry covers every further re-entry).
- Where every old intro step went:
  - **Language selection** → wizard step 3 (the Languages screen stays reachable any time).
  - **Model import** → wizard step 4 (import happens on the model screen as today).
  - **Typing style / calibration** → wizard step 1, visited inline in the Kalibrierung section; the
    `EXTRA_FROM_ONBOARDING` exit behaviour of `CalibrationActivity` (D-485) retires as dead code
    together with the old intro (the activity keeps its normal settings entry).
  - **Gestures** (D-625 (Onboarding Step "Gestures")) → teaching moves entirely to the tip queue
    (D-626 (Gesture-Tip-Queue), fires while typing anywhere — the demo field included) plus the
    gesture cheat-sheet on the Ausprobieren tab as the named follow-up candidate (§3's neighbor).
  - **Replay** → the Einrichtungs-Assistent (§3).

## 5. The "Tippgeschwindigkeit" re-bundling (minimal principle)

- Re-bundle ONLY where the wizard narrative and the everyday logic agree. The concrete move list
  (candidates today: the long-press delay and kin are scattered across Kalibrierung/Tasten/Feedback)
  is a small analysis at implementation start, bounded by three rules: internal per-category orders
  stay (D-300 (Two Reorder Requests) discipline), the search index rides automatically (it reads
  the XMLs), and 32-locale strings change only where a title/summary actually changes.
- Explicit alternative kept open: wizard step 2 simply VISITS the two existing places without any
  move (zero re-bundling). If the device round prefers that, §5 shrinks to nothing.

## 6. FAQ

- **Does the wizard block the settings?** No — it is a banner over the normal accordion; the user
  can adjust anything, anytime, and the wizard pauses/resumes around it.
- **What if the user never completes it?** The banner keeps riding the Einrichten tab (and the
  start-tab rule keeps opening Einrichten once the keyboard is active) until completed or explicitly
  dismissed — the explicit "never again" lives at the re-entry point (the assistant entry), not in every step.
- **Interaction with the tips?** Untouched — the tip queue (D-626 (Gesture-Tip-Queue)) keeps its
  own once-per-session rhythm; the wizard does not arm or suppress tips.
- **Strings × 32 locale files** (`UiLocaleConsistencyTest` chases them).

## 7. Implementation sketch

1. Accordion host on the Einrichten tab: merged per-section hierarchies, toggleable wrappers,
   deep-link expand + scroll.
2. `OnboardingWizardState` (pure) + tests: flags, next/skip/pause/resume/completion, review mode.
3. The banner (Einrichten tab + the activity footer variant), step targeting, start-tab rule.
4. The keyboard-side residual card in the service's first-open slot; retire the old intro flow,
   the `EXTRA_FROM_ONBOARDING` branch and the sub-screen root list.
5. §5's re-bundling (if the move list survives the analysis).
6. Strings × 32 locale files; `UiLocaleConsistencyTest`; suite green in both variants.
7. History § and Progress entry at round end.

## 8. Device list (device confirmation, round rhythm)

1. Fresh install, first app open: Ausprobieren with the activation card. After enabling and selecting
   AdaptKey, the next app open: Einrichten tab, banner "Schritt 1/4 · Tippmuster", Kalibrierung
   expanded; Weiter walks 1 → 4 (Tippmuster → Tippgeschwindigkeit → Sprachwahl → LLM-Verwaltung),
   landing on the right target each time and returning; the activity steps carry the banner footer.
2. Überspringen marks a step seen and advances; the flow reaches completion and the banner retires;
   afterwards the app starts on the Ausprobieren tab.
3. X (or a tab switch) pauses; the next app entry resumes at the last open step; nothing was lost.
4. **Re-entry via Info works REPEATEDLY** (the testability requirement): the assistant opens any
   step in any order, the completion state stays untouched.
5. Keyboard-side residual card: fresh activation + first keyboard open while incomplete → the card
   once, it opens the app in the wizard; typing was never blocked; the old multi-step intro does
   not appear (no double onboarding).
6. Accordion: exactly one section open at a time; scroll behaviour sane; a deep link (search
   result, tip, catalog) activates Einrichten, expands the right section and lands on the key.
7. Separate activities (Languages, model screens, Learned Words, Blacklist, catalog) open fine from
   their sections/rows.
8. Internal category orders unchanged versus today; search finds everything it found before.
9. Strings × 32 green (`UiLocaleConsistencyTest`), suite green in both variants.

## 9. Number, commits, version

- Topics row D-672 is booked together with this plan file (the topics rule: a new number gets its
  row in the same Docs-Commit; the file-end marker moves on).
- `rules/version-bump.md`: one closing bump as its own commit after a green suite (both variants),
  before the device-glance build.
- Plan moves to done/ (`git mv`, ABGESCHLOSSEN header) after the user's device confirmation.
