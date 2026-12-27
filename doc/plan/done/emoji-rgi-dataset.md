# AdaptKey — Plan: RGI Emoji Dataset (D-664)

**Status: DONE — implemented 2026-12-20 (History §699, v1.5.51). The 2026-12-20 device feedback to
this panel became the reorg round `emoji-panel-reorg.md` (D-666, device-confirmed, done), and the
RGI panel has been in device use since. Closed and moved to done on the user's instruction,
2026-12-27.**

Origin: GitHub issue #38 (2026-12-16, besenstue) — "could you please add more emojis. For example
the saluting face emoji and other colours than the yellow ones"; the follow-up names Melting Face,
Nerd Face, Face with Monocle, Collision and the number-keycap emoji, and asks "why are not all the
noto-emojis added? I thaught they are all fair use." Follow-up planning chat with the user
(2026-12-19) pinned the scope, the F-Droid constraint, and the organization requirement ("Wichtig
ist natürlich insbesondere dann eine saubere Organisation. niemand will Tausende Einträge
durchforsten. Das muss übersichtlich angeboten werden mit guten Kategorien, Filtern, Suche und
Favoriten. Vieles davon gibt es schon. Es wird nur wichtiger.").

## 1. Motivation

The bundled emoji dataset (`app/src/main/assets/emoji_dataset.tsv`, L-03) is a **hand-curated list
of 508 entries, every one of them a single code point**. Audited 2026-12-19 against the file:

- **0 skin-tone variants** (no U+1F3FB..U+1F3FF modifiers) — the issue's "other colours than the
  yellow ones" is structurally impossible today.
- **0 keycap sequences** (1️⃣..🔟), **0 ZWJ sequences**, **0 flag sequences** — all multi-codepoint
  emoji are absent by construction (the original authoring pass validated "exactly one grapheme
  cluster" per entry).
- Gaps even among **old, established single-codepoint emoji**: Nerd Face (Emoji 1.0, 2015), Tired
  Face (1.0), Skull (Emoji 1.0), Collision (1.0), Face with Monocle (Emoji 11.0, 2018), Shushing
  Face (Emoji 13.0) — all missing. The hand curation was simply incomplete.

The licence analysis (2026-12-19, recorded here because the issue itself asks the licence
question):

- AdaptKey **bundles no emoji artwork**. The panel delivers raw Unicode code points via
  `commitText`; the receiving app/font does all rendering. Noto's OFL 1.1 / Apache 2.0 therefore
  never applies to us, and no "fair use" claim is needed anywhere — F-Droid-safe by construction.
- The emoji **characters** themselves are free to use (Unicode, Inc. claims no rights over the
  characters). The **data files** we derive from (`emoji-test.txt`, CLDR annotations) are under
  **Unicode License v3** (SPDX `Unicode-3.0`, MIT-family, permissive; sole obligation: keep the
  copyright/permission notice in copies or associated documentation — satisfied by CREDITS.md,
  which has carried exactly this attribution for `emoji_keywords.tsv` since D-317/v1.0.2 without
  F-Droid objections; the app is an active F-Droid package, see D-660).
- The curation/grouping remains AdaptKey's own work under the app's GPL-3.0-or-later.
- What we deliberately never do: bundle Noto PNGs/fonts (would activate OFL/Apache obligations and
  bloat the APK for nothing, since the system font supplies the artwork).

## 2. Agreed decisions

1. **Full RGI set, code points only.** The dataset is rebuilt from Unicode's official
   `emoji-test.txt` ("latest" build fetched 2026-12-19: **3,963 fully-qualified RGI emoji**;
   file header date 2026-04-30), not from a hand list. Never bundle artwork (decision, F-Droid).
2. **Ship everything, no SDK gating.** Emojis newer than the device's font (Emoji 14.0 needs
   Android 13+) render as tofu boxes in the panel on older devices. Accepted deliberately: no
   filtering code, no per-version dataset forks; messengers with their own emoji fonts render the
   committed code point correctly regardless.
3. **Organization is the core requirement**, not a garnish: category restructure (§3.2), subgroup
   filter chips (§3.5) and full-coverage search keywords (§3.4) are part of this round. Favorites
   are the user's second named requirement and live in their own plan `emoji-favorites.md`
   (D-665) — independent of this plan, either can ship first.
4. **F-Droid constraints:** no new libraries (THIRD-PARTY-LICENSES.md untouched), builder scripts
   kept in-repo (scratchpad convention, like the dictionary builders), raw Unicode files not
   committed, derived files + scripts + attribution committed (reproducible from the repository).

Derived, not separately agreed but implied — flagged for device confirmation in §7:

5. **Category restructure** (§3.2): `SMILEYS_PEOPLE` splits into `SMILEYS` + `PEOPLE_BODY`; the
   Unicode `Flags` group becomes its own `FLAGS` tab; `SYMBOLS`' tab icon changes from ❤ (which
   lives in Smileys & Emotion upstream and moves to `SMILEYS` with the rebuild) to ⭐.
6. **Component group excluded** — automatically: components carry "component" status in
   emoji-test.txt and the builder takes only "fully-qualified" rows (§3.1). Skin-tone swatches and
   ZWJ pieces are not standalone emoji.
7. **Presentation form normalisation:** entries become the file's exact fully-qualified sequences,
   i.e. the FE0F forms (today's file uses bare forms like ✈ without U+FE0F). Committing the FE0F
   form is the correct emoji-presentation form everywhere. Persisted recents are free-form strings
   (RecentEmojiStore does not filter against the dataset — verified), so existing recents survive
   byte-identical; only their glyph style may differ cosmetically. No migration.

## 3. Design

### 3.1 Data source and builder (`scratchpad/build_emoji_dataset.py`)

- Fetches `https://www.unicode.org/Public/emoji/latest/emoji-test.txt` (the only stable path since
  16.0 — the versioned `17.0`/`18.0` directories 404 as of 2026-12-19; provenance recorded by the
  file's own `# Date:` header line, which the builder prints for CREDITS.md).
- Takes **only rows with `; fully-qualified`** status (3,963 as of the 2026-04-30 build) — this
  single filter also excludes the Component group and all non-RGI/minimally-qualified forms.
- Maps the file's Unicode groups to the categories of §3.2 (§3.2's table) and emits
  `app/src/main/assets/emoji_dataset.tsv` in file order — **subgroup order preserved**, so every
  base emoji is immediately followed by its five skin-tone variants and every category's blocks
  are the subgroups in official order. This order is what makes §3.5's chips data-driven.
- Validations at build time (all hard failures): row count matches the parsed fully-qualified
  count; no duplicate emoji across the whole file; every emitted line parses against the §3.3
  parser; per-category counts printed; emoji-test source line count reconciled.
- The old "exactly one grapheme cluster" authoring rule is dead: multi-codepoint sequences are
  now the point.

### 3.2 Category restructure (`EmojiCategory`)

Unicode group → category mapping (exact sizes from the 2026-04-30 build):

| Unicode group       | category (enum)   | tab icon | entries (approx) | change |
|---------------------|-------------------|----------|------------------|--------|
| Smileys & Emotion   | `SMILEYS`         | 😀       | 172              | renamed from `SMILEYS_PEOPLE` (loses People & Body; gains ❤ and the other emotion glyphs) |
| People & Body       | `PEOPLE_BODY`     | 🧑       | 2,430            | new tab (all hand gestures, people, body parts, with skin-tone variants inline) |
| Animals & Nature    | `ANIMALS_NATURE`  | 🐻       | 161              | unchanged |
| Food & Drink        | `FOOD_DRINK`      | 🍔       | 132              | unchanged |
| Activities          | `ACTIVITIES`      | ⚽       | 85               | unchanged |
| Travel & Places     | `TRAVEL_PLACES`   | ✈️       | 221              | unchanged (never contained flags) |
| Objects             | `OBJECTS`         | 💡       | 268              | unchanged |
| Symbols             | `SYMBOLS`         | ⭐       | 224              | icon changes ❤ → ⭐ (❤ is upstream in Smileys & Emotion; ⭐ is a Symbols-group emoji) |
| Flags               | `FLAGS`           | 🏁       | 270              | new tab (country + subdivision flag sequences) |

Tab-bar order: recent tab, ★ favorites tab (D-665, only when that plan ships), then
`SMILEYS, PEOPLE_BODY, ANIMALS_NATURE, FOOD_DRINK, ACTIVITIES, TRAVEL_PLACES, OBJECTS, SYMBOLS,
FLAGS`. The tab bar is a `HorizontalScrollView` and scrolls — 9 category tabs are fine, confirmed
against today's 7; §7 asks for a feel check.

Enum changes are additive plus one rename; **nothing persists category names** (recents and
favorites store emoji strings, settings reference no category; verified `EmojiCategory` usage:
panel tabs, dataset parser/model, tests only). `SMILEYS_PEOPLE → SMILEYS` is a rename with the
TSV rebuilt atomically in the same round.

### 3.3 Dataset schema: 3-column TSV + parser/model

One source of truth, no companion file (the D-301 lesson — no derived second storage):

```
<CATEGORY>\t<emoji>\t<subgroup-id>
```

- `<subgroup-id>` is the ASCII subgroup label from emoji-test.txt itself (`face-smiling`,
  `hand-fingers-open`, `country-flag`, ...) — stable, machine-only, **never user-facing** (§3.5's
  chips carry emoji glyphs, so no new translatable strings anywhere).
- `EmojiDatasetParser` gains the third column: lines with fewer than 3 parts are skipped (same
  never-crash contract), category looked up as today, emoji taken verbatim from column 2
  (multi-codepoint strings pass through untouched — the parser never restricted length; the old
  one-grapheme rule was authoring-time only), subgroup id from column 3.
- `EmojiDataset` keeps `byCategory: Map<EmojiCategory, List<String>>` (flat, subgroup-block order —
  recents, search and the grid's "all" view consume it unchanged) and gains the parsed subgroup
  structure per category (`subgroupBlocks: Map<EmojiCategory, List<SubgroupBlock>>`, block =
  subgroupId + its emoji slice) for §3.5. One parser pass produces both views.

### 3.4 Search keywords: full RGI coverage

`scratchpad/build_emoji_keywords.py` is extended minimally — its matching logic is already
sequence-safe (CLDR annotation `cp` values keep ZWJ and modifiers and strip only U+FE0F; the
builder strips U+FE0F on both sides when joining, which reconciles emoji-test's full sequences
with CLDR's normalised ones):

- Additionally fetch `common/annotationsDerived/{de,en}.xml` (today only `common/annotations/` is
  read; the derived file is where CLDR carries the bulk sequence annotations that full RGI
  coverage needs). `annotations` entries take precedence over `annotationsDerived` per emoji;
  both languages merge into the existing deduplicated per-emoji term list.
- Regenerate `emoji_keywords.tsv` against the new dataset; the builder's stderr report lists every
  dataset emoji with no term in either language (target: none; a leftovers list is acceptable only
  with a documented reason per emoji in the round's History entry).
- Kotlin side (`EmojiKeywordLoader`/`Parser`/`Index`) needs no change — pure string matching over
  the same file format.

### 3.5 Subgroup filter chips (the "Filtern" requirement)

The issue's organization requirement verbatim: nobody should have to sift thousands of entries.
Beyond the 9 tabs, each category tab gets a **chip row** of its subgroups:

- A `HorizontalScrollView` chip row sits between tab bar and grid, built per category from
  §3.3's subgroup blocks. First chip = the category's own tab icon and means "all" (the flat list);
  every further chip shows the block's **first emoji** as its representative glyph. Tapping a chip
  refills the grid with just that block (§3.1's order makes this a contiguous slice — no re-sorting);
  tapping the category tab again resets to "all". Selection is momentary view state, **never
  persisted** (no stored second truth, D-301).
- All emoji-glyph chips, zero new translatable strings; chips adopt the existing skin palette
  (D-644) for selected/unselected states, same discipline as the tab bar.
- The chip row is cleanly severable: the grid works without it (then every tab is simply its flat
  list). If the round grows too large at review time, §3.5 can move to its own follow-up round
  without touching §3.1-§3.4/§3.6 — but it is the answer to the issue's "durchforsten" concern for
  the 2,430-entry `PEOPLE_BODY` tab, so it is planned as in-scope here.

### 3.6 Panel performance (honest risk, measured, not assumed)

The panel keeps its PR-30 model: one grid per visited tab, cells reused via `fillGrid`, built on
first visit. That makes **first-visit inflation cost** the one real risk: `PEOPLE_BODY` is ~2,430
`TextView` cells (25× today's biggest tab) and `SMILEYS`/`OBJECTS` land at 170-270.

- `GRID_COLUMNS` (7) unchanged; cell reuse unchanged.
- Measured on device in §7 (first open of `PEOPLE_BODY`, timed); if the hitch is noticeable, the
  pinned fallback (next round, not smuggled into this one): chunked fill — inflate rows in
  `post()` batches so the first frame stays cheap. The §3.5 chips also shrink the cost to a block
  slice whenever a chip is active.
- Explicitly not built now: RecyclerView recycling (rewrite), per-SDK dataset filtering
  (contradicts decision 2), subgroup-named text labels (would need 32-locale strings).

### 3.7 Android-version coverage (documentation, no code)

For CREDITS.md/feature docs: Emoji 5.0 (2017) and older render on every supported device (minSdk
26); Emoji 11 → Android 9, 12 → 10, 13 → 11, 14 → 13, 15 → 14/15, 16/17 → newest. Consequence of
decision 2: on pre-13 devices, newer emoji show as boxes in this app's panel while still committing
correctly into apps that ship their own emoji fonts. Documented, not engineered around.

### 3.8 F-Droid and licence compliance (this round's paperwork)

- `CREDITS.md` emoji section rewritten: source `emoji-test.txt` (URL, `# Date:` build stamp,
  3,963 fully-qualified entries), CLDR `annotations` + `annotationsDerived` (both Unicode License
  v3), the explicit "code points only, no artwork bundled" sentence, and the derivation statement
  (dataset = AdaptKey's own grouping; keywords = CLDR-derived).
- `THIRD-PARTY-LICENSES.md` untouched (no new libraries). No new assets beyond the two TSVs.
- Builder scripts live in `scratchpad/` per the dictionary-builder convention; raw Unicode/CLDR
  files are not committed.
- No internet permission involved — all fetching happens at build time on the maintainer machine.

## 4. Deliberately unchanged

- The search UX flow (D-317/D-318): same tab, same suggestion-bar result list, same three ways
  back; only the underlying data grows.
- Recents: MRU cap 30, semantics, persistence — untouched (and dataset-rebuild-proof per decision
  7's note).
- `GRID_COLUMNS`, cell rendering (plain emoji `TextView`s), panel entry points (D-507/D-555/R-01),
  `RecentEmojis`, all settings, backup format (no settings in this round), D-644 skins.
- No subgroup-name labels, no tone-picker gestures, no long-press on grid cells (that is
  `emoji-favorites.md`'s gesture), no SDK filtering.

## 5. Tests

1. `EmojiDatasetParserTest`: 3-column lines parse (category, verbatim multi-codepoint emoji,
   subgroup id); 2-column/blank/unknown-category lines still skipped without crashing; empty
   categories stay present in the dataset; sequence entries (keycap `1️⃣`, ZWJ, flag pair, FE0F
   form) survive byte-identical.
2. Dataset asset integrity test (Robolectric, reads the real asset like the other asset-backed
   tests): every line parses; no emoji duplicated across categories; every category non-empty;
   per-category counts match the builder's printed numbers (pinned constants — the guard that
   makes a silent half-rebuild impossible); every subgroup block is contiguous within its
   category.
3. `EmojiSubgroupBlocks`/model test: blocks tile the flat list exactly (concatenation equals
   `byCategory`, order preserved).
4. `EmojiKeywordParserTest`/`EmojiKeywordIndexTest`: sequence emoji carry terms and are found by
   substring search ("nerd" → 🤓, "salute" → 🫡, "one" → 1️⃣).
5. Asset-backed keyword coverage test: every dataset emoji has at least one keyword — the full
   RGI set must not grow silent search holes (if a genuine CLDR hole ever appears, the test's
   allow-list makes it explicit, per §3.4).
6. `EmojiPanelViewRoboTest` stays green by construction (it addresses categories by
   `entries[i]`); add: chips render for a multi-block category, chip tap refills the grid with the
   block slice, category-tab tap resets to the flat list, chip selection never persists across
   dataset swap.

## 6. Implementation checklist (files)

1. `scratchpad/build_emoji_dataset.py` (new, §3.1) — fetch, filter, map, validate, emit.
2. `scratchpad/build_emoji_keywords.py` (extend, §3.4) — annotationsDerived fetch + precedence.
3. `app/src/main/assets/emoji_dataset.tsv` — regenerated (3 columns, 3,963 entries).
4. `app/src/main/assets/emoji_keywords.tsv` — regenerated (full coverage).
5. `EmojiCategory.kt` — rename + `PEOPLE_BODY` + `FLAGS` + icons (§3.2).
6. `EmojiDatasetParser.kt`, `EmojiDataset.kt` — third column, subgroup blocks (§3.3).
7. `EmojiPanelView.kt` — chip row (§3.5) only; grid/tabs otherwise untouched.
8. Tests per §5.
9. Docs: `CREDITS.md` (§3.8), spec L-03 revision, Topics rows (D-664/D-665 land in the same docs
   commit as the plans), Progress stub, next free History section (verify the newest `## §`
   heading at round time — §678 as of planning), plan moved to done via `git mv`.
10. Version bump at round end, edited before the build; re-read `app/build.gradle.kts` for the
    next free versionCode/versionName (1.5.50/735 as of planning — never assume, parallel rounds
    consume numbers).
11. `JAVA_HOME="/c/Program Files/Android/Android Studio/jbr" ANDROID_HOME=/d/Android/Sdk ./gradlew
    :app:assembleRelease :app:testDebugUnitTest`.
12. Commits per the one-commit-per-step rule: (a) builder scripts + data, (b) code + tests,
    (c) docs, (d) version bump.

## 7. Device checklist (user)

1. Tab bar: 9 category tabs readable and reachable; horizontal scrolling feels okay.
2. `PEOPLE_BODY` first open: timed feel (this is §3.6's measurement; "zu heavy" triggers the
   chunked-fill fallback round).
3. Skin tones: thumb/hand emoji show all five variants right after the base emoji; tapping a
   non-yellow variant commits the right sequence into a chat app.
4. Keycaps 1️⃣..🔟 under `SYMBOLS`; flags under `FLAGS` (incl. subdivision flags like Scotland).
5. `SYMBOLS` tab icon is ⭐; ❤ is found under `SMILEYS` (and via search "heart").
6. Search: "nerd", "salute", "melting", "monocle", "collision", German terms ("salutieren",
   "Nerd") all find results; picking a sequence result commits correctly.
7. On an older (pre-Android-13) device if available: newer emoji show as boxes in the panel but
   commit correctly into WhatsApp/Telegram.
8. Existing recents still render and commit after the update.
9. Chip row (§3.5): chips reflect the tab's subgroups, tap filters, tab tap resets, nothing
   persists across panel reopen.
