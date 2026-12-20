## §699 - D-664: the emoji dataset becomes the full RGI set - 3,963 emoji, nine categories, subgroup filter chips (v1.5.51)

GitHub issue #38 (besenstue, 2026-12-16): "could you please add more emojis. For example the
saluting face emoji and other colours than the yellow ones", naming Melting Face, Nerd Face, Face
with Monocle, Collision and the number-keycap emoji, and asking "why are not all the noto-emojis
added? I thaught they are all fair use." Scope and licence basis agreed with the user in the
planning chat (2026-12-19), with the organization requirement verbatim: "Wichtig ist natürlich
insbesondere dann eine saubere Organisation. niemand will Tausende Einträge durchforsten. Das muss
übersichtlich angeboten werden mit guten Kategorien, Filtern, Suche und Favoriten. Vieles davon
gibt es schon. Es wird nur wichtiger." Favorites split off into their own plan (`emoji-favorites.md`,
D-665, independent - works on today's dataset too, either plan can ship first).

**The licence answer (the issue's own question, settled before any code):** AdaptKey bundles no
emoji artwork - the panel hands out Unicode code points via `commitText` and the receiving
app/font renders - so Noto's OFL/Apache never applies and no "fair use" claim is needed anywhere.
The derived data comes from Unicode sources under the Unicode License v3 (MIT-family, attribution
in CREDITS.md, carried since D-317 without F-Droid objections; the app is an active F-Droid
package per D-660). What we deliberately never do: bundle Noto PNGs/fonts (would activate OFL/
Apache obligations and bloat the APK for nothing).

**The audit that justified the round:** the bundled dataset was a hand-curated 508-entry list,
every entry a single code point - 0 skin-tone variants (the issue's "other colours" structurally
impossible), 0 keycaps, 0 ZWJ sequences, 0 flags, and gaps even among old established emoji
(Nerd Face 2015, Skull/Collision 2010, Face with Monocle 2018 - all missing).

**Data builder (`scratchpad/build_emoji_dataset.py`, new):** fetches Unicode's official
`emoji-test.txt` "latest" (build 2026-04-30, 22:40:18 GMT - the only stable URL, the versioned
17.0/18.0 directories 404), takes ONLY the `; fully-qualified` rows (which excludes the Component
group and every non-RGI form by construction - validated: a fully-qualified row under Component
hard-fails), maps the Unicode groups to AdaptKey's categories, and emits the 3-column schema
`<CATEGORY>\t<emoji>\t<subgroup-id>` in exact file order - every base emoji immediately followed
by its five skin-tone variants, every category's subgroup blocks contiguous (the property the
chips filter by). Hard validations: duplicate emoji, duplicate VS16-stripped keys (the keyword
builder's join key), unmapped groups, row-count reconciliation. 3,963 entries: SMILEYS 172/16
subgroups, PEOPLE_BODY 2,430/16, ANIMALS_NATURE 161/8, FOOD_DRINK 132/7, ACTIVITIES 85/5,
TRAVEL_PLACES 221/11, OBJECTS 268/18, SYMBOLS 224/14, FLAGS 270/3.

**Keyword builder (`scratchpad/build_emoji_keywords.py`, extended):** additionally fetches CLDR
`common/annotationsDerived/{de,en}.xml` alongside the hand-curated `annotations/{de,en}.xml`
(precedence per emoji, derived fills the gaps - the derived file is where CLDR carries the bulk
sequence annotations). The VS16-stripped join already reconciled emoji-test's fully-qualified
sequences with CLDR's normalised cp values by construction. Coverage 3,963/3,963 - zero holes,
no leftovers list needed. Kotlin keyword loader/parser/index untouched (pure string matching).

**Code:** `EmojiCategory` 7 -> 9 - `SMILEYS_PEOPLE` renamed `SMILEYS` (People & Body is its own
Unicode group now), new `PEOPLE_BODY` and `FLAGS`, icons re-pinned to their groups (SYMBOLS
❤ -> ⭐: ❤ is upstream in Smileys & Emotion; TRAVEL_PLACES ✈ -> ✈️, the FE0F form the rebuilt
dataset carries). Nothing persists category names (recents store emoji strings - verified), so
the rename is code+data only. `EmojiDataset`/`EmojiDatasetParser`: the 3-column schema with the
never-crash skip contract (<3 columns / unknown category / empty emoji or subgroup column), one
parse pass building both the flat per-category lists and the contiguous `SubgroupBlock` slices.
`EmojiPanelView`: the chip row between tab bar and grid - the "all" chip (the category's own
icon) plus one emoji-glyph chip per block (the block's first emoji), refilling the tab's grid
with the block slice through the existing cell-reusing `fillGrid` behind a content-equality guard
(re-selection stays free of work, the PR-30 shape). Chips are momentary view state (never
persisted, the D-301 lesson), reset on every tab selection and dataset swap, hidden for
single-block categories and the recent tab; the selected chip wears the framed-tab skin pair
(`emojiFramedTabFill`/`emojiFramedTabStroke`, D-644) - zero new colour resources, zero new
strings. The panel's total height stays exactly what it was (44 + 30 chip row + 186 grid = the
old 44 + 216) - no window-height risk.

**Deliberately not built (per the agreed decisions):** no SDK gating - Emoji 14+ code points
render as boxes in the panel on pre-Android-13 devices while committing correctly into apps with
their own emoji fonts (documented in CREDITS/spec, not engineered around); no RecyclerView
recycling; no subgroup text labels (would need 32-locale strings - chips carry glyphs); no
long-press on grid cells (that gesture is D-665's favorites); the pinned performance fallback
(chunked fill) waits for the device measurement of PEOPLE_BODY's ~2,430-cell first open.

**Presentation-form note:** entries are now the file's exact fully-qualified sequences (FE0F
forms; the old file used bare forms like ✈). Persisted recents are free-form strings
(RecentEmojiStore does not filter against the dataset) and survive byte-identical; only their
glyph style may differ cosmetically. No migration.

**Tests:** `EmojiDatasetParserTest` rewritten for the 3-column schema (byte-identical sequences,
block accumulation, block tiling); new `EmojiDatasetAssetTest` pinning the real assets (3,963
total + the builder's per-category numbers, no duplicates, blocks contiguous and tiling their
flat lists, the keyword asset exactly covering the dataset in order - which is the full-coverage
guarantee, since the keyword parser stores only term-bearing lines - and the issue's named emoji
present and searchable); `EmojiPanelViewRoboTest` +4 chip pins (multi-block row, slice refill,
tab-tap reset, dataset-swap reset, single-block hide) with the tap-test helper re-finding the
grid past the chip row. Full suite 2,589 green (0 failures), `:app:assembleRelease` green, and
the built APK verified to carry both assets with 3,963 entries.

Commits per the one-step rule: planning docs (plans + Topics D-664/D-665 rows), builder scripts +
data, code + tests, docs, version bump. Device checklist: the plan `emoji-rgi-dataset.md` §7
(tab-bar feel, the PEOPLE_BODY first-open timing, skin tones through to a chat app, keycaps under
SYMBOLS, flags incl. subdivision flags, ⭐ icon, search hits, recents survival, chip behaviour).
Device acceptance pending - the plan stays in `doc/plan/` until confirmed. Push rides the user.
