# AdaptKey — Plan: Text Snippets (user-defined shortcut → expansion chips, D-677)

**Status: DONE — plan created 2026-12-22 (D-677), revised 2027-01-01 after a check against the
code, built in 1.6.69 and refined in 1.6.70 the same day (no space behind the text, whole text in
the list). Confirmed on the phone and closed by the user 2027-01-01.**

The revision moved the trigger from "after the delimiter" to "while the shortcut is being typed":
the delimiter gate of the first version is never reached by a typed word (§1/1). Code is named by
function here, not by line, as line numbers go stale within days.

Origin: the 2026-12-21 gap analysis `doc/analysis/feature-gap-vs-mainstream-keyboards.md`
(Tier 2, "Text shortcuts / snippets", effort **M**) plus the design discussion of 2026-12-21/22.
The user's explicit calls are quoted in §2; everything else is the round's agreed resolution.

---

## 0. Short version

- The user defines snippets in a dedicated editor: a **shortcut** ("adr") with an **expansion**
  (the full address).
- As soon as the word being typed **is exactly the shortcut**, a **tap-only chip** appears in the
  suggestion bar, **pinned ahead of every ordinary suggestion**, labelled with the expansion's
  first-line preview. Typing on, including a space, removes it.
- Tapping the chip **replaces the word being typed with the expansion** (the shape of B-03
  (Proactive Completion Of A Repeated Hyphen-Compound)), arms the **A-07 undo**, and
  **learns nothing**.
- A shortcut is **never autocorrected and never learned** as a word.
- **Never a silent auto-expand.** Chip-only is the feature's whole trigger semantics.
- Snippets live in their **own global store** with their **own editor screen** — deliberately
  NOT the learned overlay, whose purge/decay machinery (D-186 (Learned-Overlay Flooding),
  D-639 (Learned Purge On Dictionary Update), D-607 (Pending Learn Expiry)) actively cleans
  learned rows and whose editor is casing-only by design (W-01 (Separate Learned-Words Store)).
- The expansion commits **verbatim** — never §6, never any casing transform. Multi-line
  expansions are allowed.
- Backup format v3 → **v4** (top-level `snippets` section, import = upsert), one
  **feature tip**, one **feature-catalog** entry, all strings in **every string file**.

---

## 1. Findings — every anchor already exists

1. **The delimiter gate does not work for words.** The trigger chain in `finalizeAndCommit` that
   serves the calculator, time and speed chips runs only when nothing is being composed. Digits
   and punctuation get there; "adr" + space takes the ordinary word-commit path instead, where
   autocorrect, split, fusion and learning may all change the token first.
2. **The typing-time chip has a model.** `hyphenCompoundSuggestion()` derives the COMPOUND chip
   from the composing text inside `showSuggestions()` and pins it in front. Because it is derived
   anew on every render, a late mini-LLM answer or a deferred search cannot wipe it. The tap
   replaces the composing text through `commitText`, arms the undo window and needs no
   `deleteSurroundingText`.
3. **No committed text is touched**, so D-383 (Keep List Mode: Caret+Enter) is not at risk, and the
   delimiter variants (punctuation, Enter that submits the field) do not arise at all.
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
   private file, JSON array, case-insensitive identity. It parses the JSON on every read; a lookup
   per keystroke needs an in-memory snapshot on top. The list-screen pattern exists too
   (`LearnedWordsActivity`, `BlacklistActivity`, `CredentialsActivity`).
6. **The field shields exist**: `isPasswordField` (D-650 (Password Field Hygiene)) and the
   incognito-effective field mode (D-669 (Incognito Flag Compliance + Manual Incognito
   Toggle)) are exactly the two suppression gates this feature needs.
7. **D-369 (Chip Space Does Not Grow)** enumerates the chip kinds its no-growth rule covers
   (`doc/books/AdaptKey-Spec.md` §41) — the new Kind is the exception, it never adds a space.
8. **Protection from autocorrect has a model**: D-225 (Reclaim-Backspace Design Implemented) commits a token containing `_` through
   `commitVerbatim( learn = false )` before any correction is computed.

---

## 2. The settled calls (design round 2026-12-21/22, revised 2027-01-01)

| # | Question | Call | Source |
|---|---|---|---|
| 1 | Trigger semantics | **Chip-only; no silent auto-expand in this round.** The chip shows while the shortcut is being typed, not after the delimiter | chip-only: the user's explicit call ("1) A Chip only", 2026-12-22); the moment: revised 2027-01-01 |
| 2 | Data model | **Own global store + own editor screen** (not the learned overlay, not per-language) | the user's explicit call ("2) A", 2026-12-22) |
| 3 | Expansion casing | **Verbatim, never §6-adapted** | the round's recommendation, adopted ("Ansonsten ... alles klar") |
| 4 | Bar position | **Pinned ahead of ordinary suggestions**, dedicated Kind | the round's recommendation, adopted |
| 5 | Scope defaults | No settings toggle (inert until the first snippet exists — D-665 (Emoji Favorites)'s zero-strings pattern); shortcut length 2–24; expansion cap 500 chars; 1:1 mapping; no per-snippet enable/disable; one feature tip + one catalog entry; backup v4 | stated as assumed defaults in the round; no objection |
| 6 | Shortcut and autocorrect | **A shortcut is never corrected and never learned** | revised 2027-01-01 |
| 7 | Leading digit | **Not allowed** ("2fa"); a digit later on is fine ("adr2") | revised 2027-01-01 |
| 8 | Settings entry | **"Personal data"**, beside the saved usernames | revised 2027-01-01 |

A silent auto-expand (opt-in) remains a possible follow-up topic — deliberately not designed
here, not even sketched: it brings its own undo/never-list concept and was explicitly outside
the round's scope.

---

## 3. Behaviour

### 3.1 Trigger

- The chip shows when the **whole composing token** equals a stored shortcut, compared
  **case-insensitively**: "adr", "Adr" and "ADR" all match; the expansion commits exactly as
  stored. A longer or shorter token never matches: "xadr" and "adre" show nothing.
- The shortcut consists of **letters, digits and underscore and starts with a letter**. A leading
  digit commits on its own and never becomes part of the composing token. Hyphen is a separator
  (B-01). The editor validates this.
- The character before the token must not be a letter or digit ("5adr" shows nothing).
- **Underscore**: `refreshSuggestions` clears the bar early for a token containing `_` (D-225 (Reclaim-Backspace Design Implemented)); the
  snippet check must come before that.
- **Lifecycle**: derived from the composing text on every render, no state of its own. The next
  letter, a space, punctuation or Enter removes the chip.
- **Accepted cost**: a shortcut that begins a longer word ("adr" in "Adresse") flashes its chip
  while that word is typed. The user picks the shortcuts, so this is theirs to avoid.

### 3.2 The chip

- Kind **SNIPPET**, built in `showSuggestions()` beside the COMPOUND chip,
  **pinned ahead of every ordinary suggestion**; the field-concept chips (VERBATIM/CREDENTIAL)
  keep their established precedence — a snippet chip never displaces them in a recognised
  login field. If a COMPOUND chip matches as well, the snippet comes first: it is an exact match,
  the compound only a prefix match. While an email address is typed, the bar belongs to
  D-700 (Email Addresses in Ordinary Fields), so "mail@adr" shows no snippet.
- It joins `STALE_BAR_WORD_KINDS`, as it acts on the composing text.
- **Label**: the expansion's preview — its first line, truncated to the bar's display budget
  (the clipboard first-line discipline). **Ordinary chip colour**: amber stays LLM-reserved
  (D-648 (LLM Chips Amber)); no dim — D-657 (Time Completion Chips)'s dim marks the secondary
  variant of a pair, and there is no pair here.

### 3.3 The tap (expansion commit)

- `commitText(expansion)` replaces the composing token. The snippet is looked up
  again from the composing text at tap time; without a match the tap does nothing. **No
  space follows** (user call 2027-01-01): the text is finished, unlike a word. Its last word is not
  reclaimed either, or the next space would correct and learn it.
- **Verbatim** (§2 call 3): no §6, no acronym restore, no casing transform. Multi-line expansions
  commit with their `\n`.
- **Undo**: the tap arms the **A-07 undo window** in the COMPOUND shape: Backspace, by default
  pressed twice quickly (D-348 (Double-Tap Backspace Revert)), brings the typed shortcut back, and it is not learned as a word.
- **Nothing is learned**, neither the shortcut nor the expansion's words. The word context
  (`previousWord`, `previousPreviousWord`) is cleared, so that the next word does not learn a pair
  with the word before the snippet.

### 3.4 Protection of the shortcut

- A token that equals a stored shortcut commits exactly as typed, through
  `commitVerbatim( learn = false )` beside the D-225 (Reclaim-Backspace Design Implemented) check: no autocorrect, diacritics, split,
  fusion or learning. The word context is cleared here too.
- The preview has to agree with the commit: no pending-correction chip and no split preview for
  such a token.
- The next word must not fuse with a shortcut before it; the cleared context ensures that.
- **Accepted cost**: a shortcut that is also a common typo is no longer corrected, and one that is
  a real word no longer gains frequency or capitalisation.
- Without snippets nothing changes.

### 3.5 Field gates

- **Password fields**: no snippet chip, ever — D-650 (Password Field Hygiene)'s audit class.
- **Login, URL and no-suggestion fields**: no snippet chip, as for the COMPOUND chip.
- **Incognito-effective fields** (the platform `IME_FLAG_NO_PERSONALIZED_LEARNING` or the
  manual toggle): no snippet chip. The expansion is personal content the user authored —
  squarely inside D-669 (Incognito Flag Compliance + Manual Incognito Toggle)'s "READS
  nothing personal" shield, unlike that round's deliberately-kept generic D-657 (Time
  Completion Chips) time chips. The protection of §3.4 rests here as well.

---

## 4. Data model

- **`snippet/SnippetStore.kt`** — mirroring `credential/CredentialStore.kt` (D-142 (Credentials:
  Save Immediately + Own List)): its own private file (JSON array: shortcut as typed, folded
  key, expansion, created/updated moments), entirely separate from every dictionary database
  and every other store. Reads go through an in-memory snapshot keyed by the folded shortcut,
  refreshed on change; writes happen only from the editor and the backup import.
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
  the token alphabet, the leading letter and the length caps), delete with confirmation, duplicate-save confirm
  ("Replace?").
- **Entry point**: the "Personal data" settings page (`settings_personal_data.xml`), beside the
  saved usernames; like them, snippets apply to all languages. The "Dictionary" page with the
  learned words is per language.
- **The feature is invisible keyboard-side until the first snippet exists** — zero chips, zero
  keyboard strings (D-665 (Emoji Favorites)'s zero-strings pattern); the editor is the
  feature's discoverable home.

## 6. Backup (Y-01 (Export / Import (D-278))): v3 → v4

- `BackupBundle` gains a **top-level `snippets` section** — the credentials precedent (global,
  not per-language). `CURRENT_FORMAT_VERSION` 3 → **4** with the
  established shape discipline (v3 (D-606)'s own KDoc documents it): an older build cleanly
  rejects a v4 file via `formatVersion`; this build still reads v1–v3 (the missing section
  decodes as empty).
- **Export**: every snippet. **Import: upsert** by folded key (the §20-parameter/credential
  import semantics — the imported value wins; snippets absent from the file stay). Never a
  wholesale replace.

## 7. Feature tip, catalog, strings

- **One feature tip**: `FeatureTipId.SNIPPETS`, armed at the **first tap** on a snippet chip, chip
  string `d677_tip_snippet_chip`. Not at the first showing: an active tip takes over the whole bar
  and would hide the very chip it explains. The tip names the undo: Backspace twice quickly, the default
  of D-348 (Double-Tap Backspace Revert).
- **One catalog entry** (D-661 (Feature Overview Categories)'s shape, "Typing & comfort"
  section): one more than at the time of the work (47 on 2027-01-01).
- **All new strings** (editor screen ~10, settings entry 2, tip 1, catalog 2) go into **every
  string file** (33 on 2027-01-01: the `values` base plus 32 locale dirs).

## 8. Tests

- **SnippetMatch** (pure object): exact match only ("xadr", "adre" never), case-insensitive fold,
  left neighbour ("5adr" never), alphabet validation (underscore in, hyphen out, leading digit
  out), length bounds.
- **SnippetStore**: upsert / duplicate-fold replace / delete / validation; snapshot refresh.
- **Service level**: the chip appears with the shortcut's last letter, survives a late mini-LLM
  answer and disappears with the next letter or a space; it also shows for a shortcut with `_`; the
  tap commits the expansion without a space, and what follows does not change its last word;
  undo brings the shortcut back; nothing is learned, no word pair across the snippet either; a shortcut commits uncorrected, unsplit and unlearned; suppression in password, login,
  URL and incognito-effective fields; verbatim commit.
- **Backup**: v4 round-trip with upsert semantics; a v3 file without the section imports
  clean; the v4 shape refusal on the older reader path (codec level).

## 9. Out of scope (deliberate, this round)

- **Silent auto-expand** (opt-in or default) — its own future topic if wanted.
- The chip after a delimiter ("adr" + space): dropped with the revision of 2027-01-01.
- Multiple expansions per shortcut (N:1), per-snippet enable/disable.
- Per-language snippets, case-sensitive shortcut identity.
- Snippet parameters/placeholders (date, clipboard insertion), Android UserDictionary shortcut
  import (the separate S-size gap-analysis idea).

## 10. Milestones

- **M1 — the feature's home**: `SnippetStore` + `SnippetsActivity` + their strings. The
  keyboard stays inert.
- **M2 — keyboard-visible**: the trigger, the SNIPPET kind, the commit/undo path, the
  protection of the shortcut, the field gates.
- **M3 — the plumbing around it**: backup v4, feature tip, catalog entry, remaining strings;
  full suite green (Debug variant).

Effort: **M** (the gap analysis's own estimate; unchanged by the design round).
