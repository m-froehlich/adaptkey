# AdaptKey — Plan: UserDictionary Import (Migration Aid)

**Status: OPEN — design phase only, intentionally parked for a later review round:
EVERY design decision below (F1–F10) is unresolved, including whether to add the
permission at all. No code, no strings, no schema change has been made.**

Origin: gap analysis `doc/analysis/feature-gap-vs-mainstream-keyboards.md` (row
"Android UserDictionary import (migration aid)", size estimate **S**); user request
(2026-12-21) to prepare the topic. The design discussion (2026-12-21/22) ended with
the user undecided — **this plan documents positions, not agreements**. Theme:
**D-678**.

---

## 0. Goal

One import path that migrates the words the user grew in *another* keyboard into
AdaptKey's own learned stores (W-01), as a migration aid. Explicitly **not** a data
source, not a live integration, and not a replacement for the bundled dictionaries
(see §2). If the permission decision (F1) lands on "no permission", the topic dies
entirely and nothing else here matters.

---

## 1. Verified facts (research round 2026-12-21/22)

- The only system surface is the UserDictionary content provider
  `content://user_dictionary/words` (`android.provider.UserDictionary.Words`):
  columns `word` / `shortcut` / `freq` (0–255, often unset) / `locale` (optional,
  empty = "global" in Android's semantics).
- Reading *other apps'* rows requires `READ_USER_DICTIONARY` (protection level
  "normal" → granted at install time, no runtime dialog). Without it the provider
  returns only the reading app's own rows. There is no zero-permission route; a
  SAF export-file round-trip only helps if the old keyboard can export at all,
  which virtually none can.
- What this is **not**: GBoard's (or Samsung Keyboard's etc.) real learned
  language models. Those live in the vendor keyboard's private app storage in
  proprietary formats. The provider only exposes the small shared *personal*
  dictionary that keyboards/apps write user words into.
- The provider carries no part-of-speech tags, no bigram/trigram data, no casing
  beyond the stored surface, and no calibrated frequencies — it cannot feed §6
  capitalization (POS-driven), next-word prediction, or the D-494/D-639 logic
  beyond word/freq/locale.

---

## 2. Why the bundled stores stay (the question behind the park)

User question that triggered parking this plan (2026-12-21): *"if the system
dictionary is readable via a permission, why do we have our own dictionaries at
all — wouldn't the system's be better, at least outside German?"* Answer,
documented so the later review round does not re-litigate it:

- **Fresh-install base:** on a new device the UserDictionary is empty or
  near-empty. The bundles ARE the offline base vocabulary from the first
  keystroke — versioned, quality-swept, per-language TSVs with version.txt
  (the D-610 / D-643 quality lineage).
- **Schema depth:** bundles carry POS tags + casing surfaces + fold keys +
  calibrated frequencies (`dict.tsv`) and `bigram.tsv` for next-word. §6
  capitalization, D-606 casing confirmation, D-494 cross-language shield and
  D-639 purge semantics all read these fields. The provider schema cannot.
- **Quality:** the shared personal dictionary is uncalibrated and noisy
  (autocorrect artifacts, words injected by apps, freq often 0). Our corpus
  pipeline is curable at the source (D-643 precedent); vendor keyboards' models
  are neither readable nor fixable.
- **Isolation:** W-01's structural separation (learned vs bundled) is what makes
  dictionary updates safe (D-639). Using an external mutable store as a source
  would entangle personal data with it.
- **License/control:** bundles are ours (GPL-3.0 corpus rounds); GBoard's models
  are proprietary and unreadable by construction.

Consequence: the topic stays what the gap analysis sized it as — a small
S-sized *migration aid*, never an alternative dictionary strategy.

**The counter-case (user, 2026-12-22, unresolved):** the W-01 stores also start
empty — that is normal for personal data, and a fresh personal store is not an
argument for importing a foreign one. The import's real value case is narrower
than §2's bundle defense: only the *non-noise residue* (names, places, craft and
technical terms) is worth anything, and that residue is exactly the class that
re-earns slowly here — W-02 demands uncorrected occurrences, autocorrect pulls
unusual personal words toward bundled neighbours, and the D-494 shield
permanently blocks words another language's bundle knows. The noise share is
unproven, and if the predecessor keyboard is GBoard, the shared list may be
near-empty (GBoard keeps its learnings private) — then the topic delivers
nothing for those users, and the value window concentrates on the first weeks
after a switch. Consequence: the go/no-go should ride on a **one-time read-only
census of a real device list** (the D-643 census discipline — `adb shell content
query --uri content://user_dictionary/words`, or a minimal debug build if shell
is denied), not on the agent's characterization; F1c (no permission, topic
dropped) remains a full option. A noisy import is at least reviewable by
construction: opt-in preview before anything is written (F8/F9) and the result
lands in the W-01 editor, word-wise forgettable.

---

## 3. Open decisions (all of them)

Options record the discussion positions (2026-12-21/22); nothing is agreed.
Where the agent had a recommendation it is marked *position* — that is not a
decision.

### F1 — Existence & permission (gates everything)
- **A)** Declare `READ_USER_DICTIONARY` (normal, install-time, no runtime
  dialog) — would be the app's **first manifest permission ever**. Rationale
  text in the import screen *before* the first scan; F-Droid metadata
  justification line. *Position:* acceptable, cleanly explainable ("reads only
  the system personal dictionary; nothing leaves the device" — the no-INTERNET
  promise is untouched).
- **B)** Zero-permission fallback via manual export file (SAF) — only works if
  the old keyboard can export; nearly none can. *Position:* fails the purpose
  (one-tap migration).
- **C)** No permission at all → topic dropped. *Position:* perfectly defensible
  given the project's zero-permission story to date; costs a migration nicety
  only.
- Open sub-point even under "yes": whether the first-permission optics are
  acceptable for the F-Droid listing and the app's self-description.

### F2 — Shortcut column
A) discard + count in the report; B) also import into the Snippets store —
breaks the topic boundary, snippets have landed as their own theme with their
own store (D-677, `text-snippets.md`); C) discard silently. *Position:* A.

### F3 — Promoted vs pending (freq → count)
- **A)** Import all **promoted**: monotone freq→count mapping (floor = W-02
  threshold), `last_touched` = import time (recency sort, W-05 machinery work
  unchanged; permanent under W-05's default "never").
- **B)** All pending — and D-607 is actively hostile here: counts stamped at
  import expire after 7 untouched days; the user would "re-earn" words they
  already used daily for years.
- **C)** Hybrid by freq threshold — artificial boundary, complicates report and
  expectation.
*Position:* A.

### F4 — Casing vs W-04/D-606
- **A)** Trust Android casing: non-bundled surface → own learned entry; bundled
  word in a different casing → W-04 override, imported **without** the D-606
  confirmation chip ("bulk consent" — years of evidence in the other keyboard
  replace the fresh-learn protection; includes the first-char-only class, for
  which no sentence context exists at import). Counted in the report.
- **B)** Import the override but re-confirm via the D-606 chip at its next
  occurrence — truer to D-606, double confirmation, extra machine.
- **C)** Fold to lowercase and re-learn casing — loses acronyms ("MSCI") and
  name casing immediately.
*Position:* A.

### F5 — Exclusions, dedup, re-import (D-639 semantics applied at import time)
- Exact bundled surface → skip, counted (the word works natively; a later pack
  update would purge it anyway via D-639).
- A-04 folded blacklist **and** `blacklist_casing` veto rows (D-606, origin
  CAPS_REJECT) → skip, counted — explicitly rejected surfaces are never
  re-imported.
- **D-494 cross-language shield** with the word's own locale tag substituting
  for the active language → skip, counted. **Most contentious sub-point:**
  faithful migration (never learn what AdaptKey itself wouldn't have learned —
  no editor flooding) vs. waiving the shield at import (user-grown words, e.g.
  English tech vocabulary typed in German contexts, survive). *Position:* apply
  the shield; explicitly flagged for pushback.
- Existing learned entry → **max(count, mapped value)** merge: idempotent delta
  re-import (alternatives: add = inflation on re-runs, skip-existing = delta
  imports do nothing).

### F6 — Quality gate against bulk noise
The shared personal dictionary is noisy (autocorrect artifacts, app-injected
words).
- **A)** Verbatim — editor flooding, the D-494 story at scale.
- **B)** Minimal deterministic filters: length ≥ 2, no digits/`@`/URL shapes,
  no single letters (D-247 mirror); otherwise trust the row.
- **C)** Full W-02-style classification (compound re-thresholds etc.) —
  overkill for an import.
*Position:* B.

### F7 — Locale mapping
- **A)** Exact pack fit, else base-language prefix (de_DE → de); language
  without an installed pack → skip + report line; **empty locale (Android
  "global") → import into all installed packs** (Android's global semantics:
  "appears in every language" — reproduce exactly; duplicate rows are
  irrelevant at this size).
- **B)** Empty locale → active pack only — cheaper, falsifies the earlier
  behaviour.
- **C)** Empty locale → skip — loses typically the most personal rows (names).
*Position:* A.

### F8 — Entry point, discoverability, delta
- **A)** Settings entry near languages/words; re-runnable assistant with
  per-language preview; one-time feature tip for discoverability; no onboarding
  hook (F-Droid users arrive at any point in time).
- **B)** Inside the W-01 editor per language — contextually close, but hides
  the whole-device migration and invites partial runs.
- **C)** One-shot assistant without re-import — an aborted/partial import stays
  incomplete forever.
*Position:* A — its concrete location must be re-decided against the new
settings shell (D-671 two-tab + D-672 accordion; deep links now activate
Einrichten and expand a section).

### F9 — Flow & execution (D-505 / D-663 / D-668 lessons)
- **A)** Two streaming passes: pass 1 aggregates per-language counts (preview
  "N words found", filterable, without materializing the list); pass 2 writes
  the selected subset in chunked transactions (~200 rows) with progress +
  cancel. Process death mid-import is harmless because of F5's max-merge
  idempotency (re-run completes) — the D-663 lesson absorbed. No WorkManager;
  realistic volumes run seconds to a few minutes.
- **B)** Single pass with a fully materialized in-memory set — the D-668
  failure shape in miniature.
- **C)** Background job — complexity without measurable benefit at this size.
*Position:* A. Writes go through the normal W-01 store APIs only (cache
invalidation, backup §21 v3, recency sort come for free).

### F10 — Read-once vs continuous (raised by the system-dictionary question)
- **A)** One-time / re-runnable import only; the permission is exercised only
  while the assistant is open.
- **B)** Continuous integration of the system dictionary into suggestions —
  permanent permission exposure, schema-poor source (§1), entangles W-01's
  isolation, and adds nothing the bundles + learned stores don't already cover
  better.
*Position:* A — and B is rejected on the §2 facts regardless of how F1 lands.

---

## 4. Scope notes (agreed in the discussion, not decisions)

- No bigrams imported (Android has none); next-word stays personally sparse.
- Shortcut data (F2) is explicitly deferred to the Snippets theme (D-677,
  `text-snippets.md`); a later follow-up may migrate discarded shortcuts into
  its own store.
- Any UI surface (settings entry, assistant, report) means new strings in all
  32 locale files.
- Size estimate stays **S**, contingent on F1 landing "yes" (C shrinks it to
  nothing).

---

## 5. References

`doc/books/AdaptKey-Spec.md` — W-01, W-02, W-04, W-05, A-04, §6 (capitalization
hierarchy), §21 (backups). `doc/books/AdaptKey-Topics.md` — D-106, D-186, D-247,
D-389, D-439, D-494, D-505, D-606, D-607, D-639, D-663, D-668, D-677, D-671,
D-672. `doc/plan/text-snippets.md` (Snippets boundary).
`doc/analysis/feature-gap-vs-mainstream-keyboards.md` (origin row).
