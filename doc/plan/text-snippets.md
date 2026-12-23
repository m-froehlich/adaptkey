# AdaptKey — Plan: Text Snippets (user-defined shortcut → expansion chips, D-677)

**Status: OPEN — plan created 2026-12-22 (D-677). The design round (2026-12-21/22) is complete;
the five core calls are settled (§2). Nothing implemented yet — awaiting the user's go.**

Origin: the 2026-12-21 gap analysis `doc/analysis/feature-gap-vs-mainstream-keyboards.md`
(Tier 2, "Text shortcuts / snippets", effort **M**) plus the design discussion of 2026-12-21/22.
The user's explicit calls are quoted in §2; everything else is the round's agreed resolution.

---

## 0. Short version

- The user defines snippets in a dedicated editor: a **shortcut** ("adr") with an **expansion**
  (the full address).
- Typing the shortcut as a **standalone token** that **terminates with a delimiter** (space,
  punctuation, Enter) offers a **tap-only chip** in the suggestion bar, **pinned ahead of every
  ordinary suggestion**, labelled with the expansion's first-line preview.
- Tapping the chip **replacement-commits the expansion over the committed token** (the
  D-657 (Time Completion Chips) shape: deleteSurroundingText + commitText), arms the
  **A-07 undo** (B-03 (Proactive Completion Of A Repeated Hyphen-Compound)'s dedicated
  exception), and **learns nothing**.
- **Never a silent auto-expand.** Chip-only is the feature's whole trigger semantics.
- Snippets live in their **own global store** with their **own editor screen** — deliberately
  NOT the learned overlay, whose purge/decay machinery (D-186 (Learned-Overlay Flooding),
  D-639 (Learned Purge On Dictionary Update), D-607 (Pending Learn Expiry)) actively cleans
  learned rows and whose editor is casing-only by design (W-01 (Separate Learned-Words Store)).
- The expansion commits **verbatim** — never §6, never any casing transform. Multi-line
  expansions are allowed.
- Backup format v3 → **v4** (top-level `snippets` section, import = upsert), one
  **feature tip**, one **feature-catalog** entry, all strings in **all 32 string files**.

---

## 1. Findings — every anchor already exists

1. **The trigger gate has room for a fifth sibling.** The delimiter branch of
   `finalizeAndCommit` already reads the shared lookback (D-530 (Shared Lookback Read),
   `AdaptKeyService.kt:7254`) and serves, in one short-circuiting disjunction
   (`AdaptKeyService.kt:7259`): the calculator-eval chip, S-08's time "Uhr" suggestion
   (D-137 (Digits Never Reached the Fix Path)), S-12's speed-unit completion (D-376), and the
   time-completion chips (D-657 (Time Completion Chips)). The snippet trigger joins there —
   synchronous to the delimiter keystroke, one short read plus one map lookup, no
   composing-span architecture change. `TIME_LOOKBACK = 16` (`AdaptKeyService.kt:13057`) is
   too short for arbitrary user shortcuts, so the snippet trigger reads its own
   **`SNIPPET_LOOKBACK = 32`** at the same site: a full "left boundary + shortcut + space" is
   at most 26 chars (§3.1's alphabet and caps), so a match is always completely verifiable
   inside the window.
2. **The chip plumbing is off-the-shelf.** `SuggestionController.Kind` already hosts the
   direct-pushed chip family (CLIPBOARD, CREDENTIAL, LEARNED, COMPOUND, TIME_COMPLETION,
   TIME_COMPLETION_BARE): built outside the controller, pushed straight to the bar, pinned,
   never score-ranked. The tap commit rides a dedicated Kind branch in the service
   (`AdaptKeyService.kt:12019` serves the D-657 kinds) with the deleteSurroundingText +
   commitText replacement shape — A-07 undo armed, nothing learned.
3. **The committed-token trigger keeps D-383 (Keep List Mode: Caret+Enter)'s property 4
   satisfied by construction.** The chip exists only after the shortcut token has already
   committed; no composing text is ever deleted-then-reinserted anywhere in this path.
4. **The learned store is a hostile home for permanent user content.** Its rows are
   machine-managed: the one-time overlay purge (D-186 (Learned-Overlay Flooding)), the
   generalized purge on every dictionary update (D-639 (Learned Purge On Dictionary Update)),
   and the 7-day pending decay (D-607 (Pending Learn Expiry), riding the D-389 (Unlearn Flow
   (C-24)) daily sweep) delete or expire learned rows by design; the editor deliberately
   allows casing-only edits (W-01 (Separate Learned-Words Store)); the store is per-language,
   in the database file a pack removal deletes. A snippet is user-authored exact content —
   structurally the credential store's sibling (D-142 (Credentials: Save Immediately + Own
   List), also global), not a learned word. This inverts the gap analysis's first instinct
   ("learned-words editor + existing acronym machinery") on the store side; the
   editor-adjacent UI and the chip machinery stay.
5. **The global personal-store pattern exists**: `credential/CredentialStore.kt` — its own
   private file, JSON array, case-insensitive identity, read by the IME through an in-memory
   snapshot. The list-screen pattern exists too (`LearnedWordsActivity`,
   `BlacklistActivity`: alphanumeric list, search, per-entry dialog).
6. **The field shields exist**: `isPasswordField` (D-650 (Password Field Hygiene)) and the
   incognito-effective field mode (D-669 (Incognito Flag Compliance + Manual Incognito
   Toggle)) are exactly the two suppression gates this feature needs.
7. **D-369 (Chip Space Does Not Grow)** enumerates the chip kinds its no-growth rule covers
   (`doc/books/AdaptKey-Spec.md` §41) — the new Kind joins that enumeration.

---

## 2. The settled calls (design round 2026-12-21/22)

| # | Question | Call | Source |
|---|---|---|---|
| 1 | Trigger semantics | **Chip-only, delimiter-anchored; no silent auto-expand in this round** | the user's explicit call ("1) A Chip only", 2026-12-22) |
| 2 | Data model | **Own global store + own editor screen** (not the learned overlay, not per-language) | the user's explicit call ("2) A", 2026-12-22) |
| 3 | Expansion casing | **Verbatim, never §6-adapted** | the round's recommendation, adopted ("Ansonsten ... alles klar") |
| 4 | Bar position | **Pinned ahead of ordinary suggestions**, dedicated Kind | the round's recommendation, adopted |
| 5 | Scope defaults | No settings toggle (inert until the first snippet exists — D-665 (Emoji Favorites)'s zero-strings pattern); shortcut length 2–24; expansion cap 500 chars; 1:1 mapping; no per-snippet enable/disable; one feature tip + one catalog entry; backup v4 | stated as assumed defaults in the round; no objection |

A silent auto-expand (opt-in) remains a possible follow-up topic — deliberately not designed
here, not even sketched: it brings its own undo/never-list concept and was explicitly outside
the round's scope.

---

## 3. Behaviour

### 3.1 Trigger

- Fires **at the delimiter keystroke** (the §1/1 gate): the lookback shows
  `<token><delimiter>`; the snippet fires when `<token>` is a **complete standalone token** —
  its left neighbour inside the window is a delimiter or the window's text start, and the
  token consists only of letters, digits and underscore (the B-04 (Underscore as a
  Word-Joining Character, Never a Separator)-joining class). Hyphen is a separator (B-01), so
  shortcuts never contain one; the editor validates this alphabet.
- **Identity is case-insensitive** (the learned store's fold discipline): "adr", "Adr" and
  "ADR" all fire; the expansion commits exactly as stored. 1:1 on the folded key (§2 call 5).
- **Mid-word never fires**: "xadr" is a different token. The email-shaped edge ("mail@adr " —
  the token after "@" IS standalone in the text stream) can fire by construction; accepted,
  documented, harmless: chip-only means the worst case is an ignorable chip. No special-case
  code.
- **Window**: offered while the delimiter is the last thing typed; the first keystroke of the
  next token naturally breaks the anchored match — the same lifecycle the sibling chips have.
  D-141 (Uhr Suggestion Too Early) settled the direction: never earlier than this moment.
  Ordinary bar dismissal (D-144) applies unchanged.
- **Disjoint triggers**: the calculator/time/speed/time-completion siblings all key on digit
  shapes or typed delimiters inside the token; a letter/digit/underscore token matching a
  stored snippet can never collide with them at the same keystroke.

### 3.2 The chip

- Kind **SNIPPET**, built and pushed directly to the bar (the CREDENTIAL/COMPOUND shape),
  **pinned ahead of every ordinary suggestion**; the field-concept chips (VERBATIM/CREDENTIAL)
  keep their established precedence — a snippet chip never displaces them in a recognised
  login field. No ordering question against COMPOUND: that chip lives only while a composing
  prefix matches (B-03), the snippet chip only after a delimiter commit — disjoint moments.
- **Label**: the expansion's preview — its first line, truncated to the bar's display budget
  (the clipboard first-line discipline). **Ordinary chip colour**: amber stays LLM-reserved
  (D-648 (LLM Chips Amber)); no dim — D-657 (Time Completion Chips)'s dim marks the secondary
  variant of a pair, and there is no pair here.

### 3.3 The tap (expansion commit)

- **Replacement commit over the committed token**: `deleteSurroundingText(<token length> + 1
  when the trigger delimiter is a space)` + `commitText(expansion)` — the D-657 (Time
  Completion Chips) shape. A punctuation or Enter delimiter stays in place. The trailing
  space follows **D-369 (Chip Space Does Not Grow)** exactly: after a space delimiter the
  expansion carries a real trailing space to continue typing, except when what already follows
  makes one unwanted (the "hugs previous word" punctuation set, a hyphen) — and §41's kind
  enumeration gains the SNIPPET kind.
- **Verbatim** (§2 call 3): the expansion is never re-run through §6, the D-457 acronym
  restore, or any casing transform — committed exactly as stored. The ordinary context
  detection afterwards reads the committed expansion like any typed text: a snippet ending in
  "." arms the next sentence start naturally; no special code.
- **Multi-line expansions** commit with their `\n` (`commitText` carries them natively); with
  nothing composing anywhere in this path, D-383 (Keep List Mode: Caret+Enter)'s property 4
  is untouched by construction (§1/3).
- **Undo**: the tap arms the **A-07-style undo window** — B-03 (Proactive Completion Of A
  Repeated Hyphen-Compound)'s dedicated exception (a large, surprising insertion justifies an
  undoable bar tap): an immediate Backspace restores the token (+ its space delimiter)
  exactly. Nothing store-side needs reversing: **a snippet tap learns and reinforces
  nothing** (the D-657 (Time Completion Chips) precedent — the learning pipeline never sees
  the expansion); typing the expansion's words normally later learns them the ordinary way.

### 3.4 Field gates

- **Password fields**: no snippet chip, ever — D-650 (Password Field Hygiene)'s audit class.
- **Incognito-effective fields** (the platform `IME_FLAG_NO_PERSONALIZED_LEARNING` or the
  manual toggle): no snippet chip. The expansion is personal content the user authored —
  squarely inside D-669 (Incognito Flag Compliance + Manual Incognito Toggle)'s "READS
  nothing personal" shield, unlike that round's deliberately-kept generic D-657 (Time
  Completion Chips) time chips.

---

## 4. Data model

- **`snippet/SnippetStore.kt`** — mirroring `credential/CredentialStore.kt` (D-142 (Credentials:
  Save Immediately + Own List)): its own private file (JSON array: shortcut as typed, folded
  key, expansion, created/updated moments), entirely separate from every dictionary database
  and every other store. Reads go through an in-memory snapshot refreshed on change (the
  credential seam); writes happen only from the editor.
- Entry shape: **folded key (identity) → expansion (verbatim)**, plus the shortcut's display
  casing as first entered. **1:1**: a duplicate folded key replaces after an explicit confirm
  dialog — never a silent overwrite. No capacity cap in V1 beyond the editor's validation
  (shortcut 2–24 chars, expansion 1–500 chars); hundreds of JSON entries are harmless.
- Why not the learned overlay: §1/4 (purge/decay machinery, casing-only editor, per-language
  scope). Why not per-language: snippets are language-neutral authored content; a language
  switch must not hide them (the credential precedent).

## 5. Editor screen

- **`SnippetsActivity`** (settings package), following the `LearnedWordsActivity` /
  `BlacklistActivity` list pattern: alphanumeric sort by shortcut (the D-388 default
  discipline; no recency sort, no frequency column — there is none), search field,
  add/edit per-entry dialog (shortcut field + multi-line expansion field, live validation of
  the token alphabet and the length caps), delete with confirmation, duplicate-save confirm
  ("Replace?").
- **Entry point**: the settings' dictionary/personal-data area, alongside the learned-words
  entry. Coordination note: the settings shell is being rebuilt by `try-it-out-field.md`
  (D-671 (Try-It-Out Field), the two-tab shell) and `onboarding-wizard.md` (D-672 (Einrichten
  Accordion + Onboarding Wizard)); the activity itself is shell-independent and its entry row
  joins wherever that structure settles.
- **The feature is invisible keyboard-side until the first snippet exists** — zero chips, zero
  keyboard strings (D-665 (Emoji Favorites)'s zero-strings pattern); the editor is the
  feature's discoverable home.

## 6. Backup (Y-01 (Export / Import (D-278))): v3 → v4

- `BackupBundle` gains a **top-level `snippets` section** — the credentials precedent (global,
  not per-language). `CURRENT_FORMAT_VERSION` 3 → **4** (`BackupBundle.kt:58`) with the
  established shape discipline (v3 (D-606)'s own KDoc documents it): an older build cleanly
  rejects a v4 file via `formatVersion`; this build still reads v1–v3 (the missing section
  decodes as empty).
- **Export**: every snippet. **Import: upsert** by folded key (the §20-parameter/credential
  import semantics — the imported value wins; snippets absent from the file stay). Never a
  wholesale replace.

## 7. Feature tip, catalog, strings

- **One feature tip**: `FeatureTipId.SNIPPETS`, armed the first time a snippet chip is offered
  (the CLIPBOARD_CHIPS arming precedent), chip string `d677_tip_snippet_chip`.
- **One catalog entry** (D-661 (Feature Overview Categories)'s shape, "Typing & comfort"
  section): 42 → 43 entries.
- **All new strings** (editor screen ~10, settings entry 2, tip 1, catalog 1) go into
  **all 32 string files** (the `values` base plus the 31 locale dirs — the D-661 (Feature
  Overview Categories) count).

## 8. Tests

- **SnippetMatch** (pure object): token boundaries ("xadr" never; "mail@adr " fires — the
  documented edge), space/punctuation/Enter delimiter variants, case-insensitive fold,
  alphabet validation (underscore in, hyphen out), length bounds, the lookback-window boundary
  (a 24-char shortcut fully verifiable in 32 chars).
- **SnippetStore**: upsert / duplicate-fold replace / delete / validation; snapshot refresh.
- **Service level**: chip appears at the delimiter and dies at the next keystroke; the tap
  commits the expansion with the trailing-space rule (and no space before hugging punctuation
  or a hyphen); undo restores token + delimiter; **nothing learned** (no learned-row writes
  for any expansion word); password + incognito-effective suppression; verbatim commit (no §6
  on any casing, no acronym restore).
- **Backup**: v4 round-trip with upsert semantics; a v3 file without the section imports
  clean; the v4 shape refusal on the older reader path (codec level).

## 9. Out of scope (deliberate, this round)

- **Silent auto-expand** (opt-in or default) — its own future topic if wanted.
- Multiple expansions per shortcut (N:1), per-snippet enable/disable.
- Per-language snippets, case-sensitive shortcut identity.
- Snippet parameters/placeholders (date, clipboard insertion), Android UserDictionary shortcut
  import (the separate S-size gap-analysis idea).

## 10. Milestones

- **M1 — the feature's home**: `SnippetStore` + `SnippetsActivity` + their strings. The
  keyboard stays inert.
- **M2 — keyboard-visible**: the trigger sibling, the SNIPPET kind, the commit/undo path, the
  field gates.
- **M3 — the plumbing around it**: backup v4, feature tip, catalog entry, remaining strings;
  full suite green (Debug variant).

Effort: **M** (the gap analysis's own estimate; unchanged by the design round).
