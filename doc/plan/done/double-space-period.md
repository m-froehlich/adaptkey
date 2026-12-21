# AdaptKey — Plan: Double-Space → Period (D-670)

**Status: ABGESCHLOSSEN (2026-12-21, device-confirmed auf 1.5.55/740: "Funktioniert perfekt. Bitte
abschließen und den Plan nach done verschieben." — die §8-Checkliste bestätigt, inklusive der
Round-1-Nachbesserung: der Caret-Move-Bruch lag in `onUpdateSelection`, wo das Eigen-Echo des ersten
Space-Commits als externe Bewegung das Fenster nullte, und sitzt jetzt in `reclaimWordAtCaret`s
Genuine-Move-Zweig unter der Ledger-Eigen-Commit-Prüfung). Umsetzung: Intro-Commit (Plan, Topics-Zeile,
`DoubleSpacePeriodPolicy` + 13 Tests), Strings-Commit × 32, Settings-Commit (C-29), Code-Commit
(Space-Zweig, Bruch-/Arm-Stellen, `DOUBLE_SPACE_PERIOD`), Docs-Commit (Spec-Subsection, §20-Zeile,
History §704, Progress), Bump-Commit 1.5.55/740, Nachbesserungs-Commit (Geräte-Runde 1),
Abschluss-Commit (dieser Header).**

Origin: the feature-gap analysis of 2026-12-21 (Tier 1, "everyone expects it", grep-verified absent —
no `doubleSpace`/related symbol anywhere under `app/src`). Classic smart punctuation: two fast Spaces
at a word end turn the first Space into a period, Gboard/SwiftKey muscle memory. The session agreed
the interaction design against the existing mechanics; the three genuinely open calls (conversion
semantics, trigger alphabet, default) were put to the user and answered:

1. **Conversion semantics: A — the second Space becomes a genuine period commit** through the
   existing sentence-punctuation path (option B, a physical `". "` commit, was declined).
2. **Trigger alphabet: B — letters and digits** before the first Space (letters-only declined; the
   `"1. "` list idiom is wanted; D-320's decimal glue is untouched since a Space separates here).
3. **Default: ON** (new setting C-29, the C-20/D-490 precedent: default on, an explicitly stored
   Off keeps working).

---

## 1. Motivation

Switchers from Gboard/SwiftKey type `"Wort"` + Space + Space expecting `"Wort. "` and get two bare
spaces. AdaptKey already has every downstream piece of "a sentence just ended" — D-416 (Auto-Space
Delayed) pending arming, the §6 auto-capital arm (D-405/D-406 live-only), D-651 (Sentence Boundary
Cuts the N-Gram Chain), the space-key pending dot — it only lacks the trigger. The design goal is
that the gesture produces **exactly the state a manually typed `.` produces**, so not one existing
mechanism needs touching; the feature only adds a place that triggers them.

## 2. Agreed decisions

1. **The second Space is reinterpreted as a period keystroke.** The first Space behaves exactly as
   today in every case. When the second Space lands inside the window, the trailing space is deleted
   and `"."` is committed through the same path the period key uses (`handlePunctuationDelimiter`) —
   so D-416's pending auto-space arms (the space-key dot lights: visible confirmation of the
   gesture), the §6 sentence-start capital arms, D-651 cuts the n-gram chain, D-370's closing-quote
   carry-forward applies, and the A-12 Backspace rule governs cleanup. No new state kind, no second
   flavour of "sentence end", no `". "` opaque commit.
2. **Trigger precondition: a word character immediately before the first space** — a letter of the
   active language's word-letter class or a Unicode digit. Punctuation (`)`, `-`, `"`, `…`), another
   space, an emoji: never a trigger. The character is read before the *first* space (the one being
   replaced), i.e. lookback two chars with the caret after the trailing space.
3. **Window: the shared `doubleTapDelayMs`** (G-05, 200–800 ms, default 400) — the existing "one
   generic double-tap setting" (already shared with D-348 and D-361). No new threshold.
4. **The pair breaks like D-489's Shift pair:** any other keystroke between the two Spaces (letter,
   punctuation, Backspace, Enter, Shift, layer switch, long-press usage on any key) breaks it; an
   external caret move, a selection becoming active (D-269) and a field change break it too.
   Suggestion-bar taps do **not** break it (D-489 precedent: not keystrokes) — a next-word chip's
   own trailing space *is* a valid "first space", so `"gut"` + chip + fast Space converts.
5. **The D-416 case is no special case:** after `"Wort."`, the first Space resolves the pending
   state ordinarily; the char before the second Space is now `.`, so the precondition fails and both
   are ordinary Spaces (`"Wort.  "`). A `".."` can never be produced. Same for the `...` run.
6. **No undo of its own.** No A-07 window is armed by the gesture, and D-348 has nothing to revert
   (no autocorrected word). The conversion commits non-whitespace at the tail, so an A-07/D-348
   window still armed by the *preceding* word's commit closes right there (the D-265/Progress
   "window closes at the sentence mark" rule) — see the honesty note in §4.7. Cleanup needs **one**
   Backspace: nothing has been typed since the mark committed, so A-12's direct-mark-delete rule
   removes the period outright (better than Gboard's two presses).
7. **New setting C-29 "double-space makes a period", default ON**, a `SwitchPreferenceCompat` in the
   Key behaviour screen (`settings_keys.xml`), placed next to the double-tap-delay slider that
   shapes its window. (C-20/D-348 itself lives in the Correction screen; this is a key behaviour,
   and its knob is the delay slider — if the device round prefers the Correction screen, that is a
   one-line move.) Off = exactly today's behaviour.
8. **Feature tip, no catalog entry.** One tip on the generic FeatureTips channel (D-560/D-561), armed
   at the **first successful conversion** — the demonstration is the lesson (D-619/D-647 pattern),
   never at the settings switch. *Planning correction (2026-12-21, before implementation): the
   originally planned FeatureCatalog entry (f51, "Tippen & Komfort") is dropped — the D-661 editorial
   bar binding for every catalog refresh says standard-keyboard behaviour (what Gboard & co. do the
   same way) never earns an entry of its own, and double-space → period is that case by definition
   (the gap analysis lists it as Tier 1, "everyone expects it"). The tip carries the discovery load
   instead.*

Derived, not separately agreed but implied:

9. **Field gates:** the conversion only exists where `handlePunctuationDelimiter` itself runs its
   full path — URL mode, email/login fields (E-01/U-01) and no-suggestion fields are excluded, and
   password fields are excluded through the D-650 (Password Field Hygiene) field concept
   (`isPasswordField`), joining the same gate family as the deferred-space line. Defense in depth:
   `handlePunctuationDelimiter`'s own login-field early-out would catch a missed gate, but the
   conversion check must gate *before* deleting the space.
10. **A tap carrying a letter-ambiguity verdict (T-05/A-06's `LETTER_AMBIGUOUS` upper-band Space)
    never converts** — that tap carries merge intent; it falls through to the ordinary space path.
11. **The gesture is a soft-key behaviour only**; physical/hardware keyboards are out of scope.
12. **Nothing is ever learned across the gesture** — D-651 cuts the chain as part of the reused
    path; no learning hook is added anywhere.

## 3. Mechanics

### 3.1 Trigger definition (normative)

A Space press at time *t* converts when **all** of these hold:

- C-29 is on;
- the previous Space (the trailing space at the caret) was written by one of the app's own commit
  paths — the ordinary space key branch, or a chip/glide acceptance's `suggestionTrailingSpace` —
  at *t* − `doubleTapDelayMs` or later, and **no other keystroke, external caret move or selection
  event happened in between** (one timestamp updated at those commit sites and cleared at every
  break site — the `lastBackspaceTime` pattern the D-348 window already uses). *Implementation note
  (2026-12-21): the D-416 materialisation sites are deliberately NOT anchors — a materialised space
  is always followed by composing text within the same keystroke (and the emoji commit lands the
  emoji after it), so the composing-empty guard makes them unreachable as the gesture's first
  space; anchoring them would only add dead state writes.*
- `composing` is empty (the first Space finalised the word; anything else would have broken the
  window anyway) and the tap carries no letter ambiguity (decision 10);
- no genuine selection is active (D-269);
- the field gates of decision 9 pass;
- the character before the trailing space is a word character (decision 2).

Otherwise the Space press falls through to the ordinary path unchanged — in particular every case
in A-12's "explicit Space" bullet stays literally true.

#### Round-1 device finding & fix (2026-12-21)

The gesture never fired on the device (log: 183 ms between the two presses, well inside the window, the
second fell through as ordinary). Root cause: the external-caret-move break sat in `onUpdateSelection`,
where **our own commit's echo is indistinguishable from a genuine external move** — the first Space's own
caret update arrives exactly like that, and for ordinary typing the D-123 suppress flag is *not* set (it
only guards the chip commits), so the window was zeroed on every word commit before the second press could
arrive. Fix: the break moved into `reclaimWordAtCaret`'s genuine-move branch, *below* the ledger's
own-commit early-out ("caret N is our own commit's, nothing to reclaim"), which exempts the echo;
`onUpdateSelection` stays break-free — matching D-489's own fine print ("caret taps into the text and
suggestion-bar taps are not keystrokes and do not break the pair"). The agreed semantics ("a genuine
external caret move breaks it") are unchanged; only the site and the echo-exemption mechanism moved.

### 3.2 Conversion (normative)

`deleteSurroundingText(1)` (the trailing space), then `handlePunctuationDelimiter(ic, '.')`.
Because the character before the mark is a word char, that path's pending-materialisation branch
no-ops; it runs its ordinary tail: `finalizeAndCommit(".")`, the D-651 chain cut
(`raw != ',' && sentenceStartBefore(ic)`), and `armShiftForNextWord`. The result state is
indistinguishable from having typed `.` manually: pending auto-space armed (dot lit), capital
armed, prediction context cleared, D-370 quote carry armed for a following `"`. The reclaim-echo
single-shot guards (the D-123/D-269 family, `suppressNextReclaimSpaceReset`) apply to the batched
delete+commit the same way the D-416 branch inside `handlePunctuationDelimiter` already applies
them.

### 3.3 Worked cases

| Input sequence | Result | Why |
|---|---|---|
| `Wort` + Space + Space (fast) | `Wort.` + pending space + capital armed, dot lit | the gesture |
| … then letter `N` | `Wort. N` | D-416 materialisation + §6 capital |
| … then Backspace | `Wort` (one press, dot clears) | A-12 mark-delete, decision 6 |
| `Wort` + Space + Space (slow) | `Wort  ` | window expired, ordinary |
| `Wort.` + Space + Space | `Wort.  ` | decision 5, precondition reads `.` |
| `1` + Space + Space + `Test` | `1. Test` (capital T) | decision 2's list idiom |
| `3` + Space + Space + `14` | `3. 14` | list, not decimal; D-320 untouched (needs digit before the mark) |
| `3` + `.` + `1` + `4` | `3.14` | D-320, untouched by this feature |
| `Wort` + Space + `X` + Space + Space | `Wort X.` | the first pressed space is a valid "first space" |
| chip `"gut "` + Space (fast) | `gut. ` | decision 4 |
| `Wort -` + Space + Space | `Wort -  ` | `-` is not a word character |
| URL/email field, password field, selection active, C-29 off | ordinary spaces | decisions 9/10/7 |

## 4. Interplay inventory (verified against code and spec)

4.1 **A-12/D-416 (Deferred Auto-Space):** untouched. The first Space keeps A-12's "explicit Space =
ordinary press" semantics; the gesture only ever *replaces* the second Space press and arms the
pending state through the standard path. The three materialisation sites and
`DeferredSpacePolicy` keep their exact behaviour; the new gate is a sibling of the password gate,
not a modification.

4.2 **D-651 (Sentence Boundary Cuts the N-Gram Chain):** free. The cut lives inside
`handlePunctuationDelimiter` and asks `sentenceStartBefore` — the conversion lands there with a
bare `.` word-ender, so the chain cuts exactly as for a typed period. No second cut site.

4.3 **Auto-caps (§6, D-405/D-406):** free. The capital arms via `armShiftForNextWord` inside the
same path; live-only semantics, D-404-followup abbreviation/override refinements and the C-10
comma-line exception apply unchanged; C-28 off simply means no capital arms — the period itself is
independent of C-28.

4.4 **D-269 (Selection Overrides Undo/Pending Space):** both guards respected — a genuine
selection blocks the conversion outright, and the conversion's batched delete+commit suppresses
the reactive reclaim echo like the existing D-416 branch does.

4.5 **D-348/C-20 + the shared window:** the delay slider gains a third named consumer in its
summary string (§5). The Backspace window machinery itself is untouched; `lastBackspaceTime` and
`lastSpaceTime`-style state are independent.

4.6 **D-650 (Password Field Hygiene):** the audit's suppression family extends by one member: no
conversion, ever, in a password field (no arming exists there anyway — the precondition could not
be met meaningfully, but the gate is explicit at the check).

4.7 **A-07 undo — honesty note from the session:** for an *autocorrected* word followed
immediately by the gesture, the conversion closes the revert window (non-whitespace at the tail),
whereas today's bare double-space leaves the tail consumable across extra whitespace. That corner
changes by design (decision 6 was agreed in this shape): the correction stays fixable by ordinary
deleting — `"word."` → Backspace → `"word"` — it just loses the one-gesture A-07 revert in that
corner. Gboard has no revert at all; re-targeting the A-07 tail onto `". "` (D-358-adjacent) was
considered and declined.

4.8 **FeatureTips (D-560/D-561/D-563):** new id on the existing enum + one `maybeArmFeatureTip`
call at the conversion site (budget/lifetime rules ride the channel). No catalog entry — the
D-661 editorial bar excludes standard-keyboard behaviour (decision 8's planning correction).

## 5. Implementation seams (verified this session)

- Space branch: `KeyCode.SPACE ->` in `handleKey` in
  `app/src/main/kotlin/de/froehlichmedia/adaptkey/AdaptKeyService.kt` — the hook point before the
  ordinary `finalizeAndCommit(ic, " ", inferred)`.
- Conversion target: `handlePunctuationDelimiter(ic, raw)` (same file) — carries the login-field
  early-out, the D-416 pending branch, the D-651 cut and the capital arm.
- Window state: the `lastBackspaceTime` pattern beside the D-348 handling (same file, the
  `doubleTapDelayMs` comment block); break sites cleared in the sibling key branches and on
  caret-move/field-change/selection paths.
- Field gates: `loginFieldKind`/`urlMode`/`noSuggestionsField` (as read by
  `handlePunctuationDelimiter`) plus `isPasswordField` (D-650, computed in `onStartInput`).
- Pure policy extraction in the `DeferredSpacePolicy.kt` style (a small decision object, exhaustively
  unit-tested; the service keeps only the wiring) — the house pattern this feature should mirror.
- Setting: `settings_keys.xml` (below the `double_tap_delay_ms` slider), `SettingsStore.kt` +
  `SettingsMapper.kt` (`doubleSpacePeriod`, default `true`), Y-01 backup/restore parameter list.
- Tips: `FeatureTipId` + `arm(id, chipText)` in `onboarding/FeatureTips.kt`.

## 6. Strings (all 32 locale files)

| String | Kind | Content |
|---|---|---|
| `d670_double_space_period_title` | new | toggle title, e.g. "Doppel-Leertaste macht Punkt" |
| `d670_double_space_period_summary` | new | toggle summary: two fast spaces at a word end make the first one a period; shares the double-tap window |
| `double_tap_delay_summary` | **edit** | the consumer list gains the double-space gesture (currently: Shift case toggle, D-348 revert, D-361 sticky Backspace) |
| `d670_tip_double_space_period_chip` | new | the once-per-feature tip, armed at the first conversion |

Three new strings + one edit, × 32 locale files.

The `UiLocaleConsistencyTest` chases the pass; the byte-level CRLF-preserving script pattern from
the D-661 round (`scratchpad/d661_strings.py`) is the tool to reuse.

## 7. Tests

- **Pure policy** (`DoubleSpacePeriodPolicy` or equivalent): window boundary (just inside/just
  outside), precondition alphabet (letters, digits, punctuation, second space, quote, hyphen,
  emoji, nothing), composing-empty guard, letter-ambiguity guard, selection/field gates, C-29 off.
- **Service wiring:** per the D-669 round's own precedent (plain JUnit policy, no Robolectric
  service harness), the wiring is pinned by the exhaustive policy tests plus the device round —
  the conversion commits the period through `handlePunctuationDelimiter` (capital armed, D-651
  cut, pending dot lit), one-Backspace cleanup, F5's `"Wort." + Space + Space`, window-break
  cases, chip-trailing-space trigger, tip armed exactly once, C-29 off = byte-identical old
  behaviour are all on the §8 checklist.
- Full suite green on the Debug variant before the closing bump (house convention).

## 8. Device-round checklist (Gerätebestätigung)

1. `Wort` + Space + Space fast → `Wort.` with lit pending dot; next letter lands capitalised after
   a materialised space.
2. Same slowly → two ordinary spaces.
3. `Wort.` + Space + Space → `Wort.  `, never `..`.
4. `1` + Space + Space → `1. `, next letter capitalised; `3.14` typing untouched.
5. URL field, email field, password field: no conversion, ever.
6. Selection active: no conversion.
7. One Backspace after the gesture restores `Wort` and the dot clears.
8. Autocorrected word + the gesture: conversion happens; a later double-Backspace no longer
   reverts the correction (accepted corner, §4.7) — manual deletion works.
9. After a next-word chip with trailing space: conversion works.
10. Tip shows once at the first conversion, never again (no catalog entry exists — decision 8).
11. C-28 off: period still inserts, no capital.
12. C-29 off: behaviour identical to today.
13. Two sentences via the gesture: no cross-sentence bigram learned (S-07 chips clean).

## 9. Out of scope (this round)

Typographic quotes and `--` → dash conversion — that is the Tier-3 "smart punctuation package"
(its natural home once C-29 exists is a future group toggle); a physical-keyboard path; any
learning-side change; a second threshold.

## 10. Close-out routine

History entry; D-670 row in `doc/books/AdaptKey-Topics.md` (label: "Double-Space → Period"); spec:
a sentence in A-12's explicit-Space bullet, a new `### D-670` subsection beside A-12 in §7
(window, precondition, gates, tip), the C-29 row in §20's table; closing version bump as its own
commit after the green suite (release glance build afterwards, as usual); the plan moves to
`done/` only on the user's device confirmation.
