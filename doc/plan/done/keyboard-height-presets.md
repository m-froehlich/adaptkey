# AdaptKey — Plan: Keyboard Height Presets (D-681)

**Status: ABGESCHLOSSEN — Umsetzung + Geräteabnahme abgeschlossen (2026-12-23): die Runde 1.5.59/744
vom Nutzer geprüft — „Das hat einwandfrei funktioniert" (die §7-Checkliste; der Glide-Verify-Punkt
hatte sich schon by construction gelöst — startGlideSession liest die Geometrie pro Stroke).**

**Identifier:** D-681 (next free at plan time per `doc/books/AdaptKey-Topics.md`; parallel sessions
consume numbers — re-read the file immediately before writing any doc entry, the
`bottom-row-emoji-key.md` "identifiers re-pinned" lesson; D-678 went to `dictation-handoff.md` in
the same planning window, and this plan's own draft identifier D-679 was re-pinned to D-681 before
its commit when `one-way-download-bridge.md`/`catalog-checksum-verification.md` took D-679/D-680).
Setting key `d681_keyboard_height`. Version/History section numbers:
"next free at bump time", never hard-coded (re-read `app/build.gradle.kts` / the newest `## §`
heading in `doc/books/AdaptKey-History.md`; last known reference point 1.5.54/739).

**Related reading:** gap analysis `doc/analysis/feature-gap-vs-mainstream-keyboards.md` (Tier 2
row "Keyboard height / resize setting"); `bottom-row-emoji-key.md` (the D-only settings-key
precedent); `touch-zone-seed-gaps.md` (the fraction-model context behind decision 3).

## 1. Motivation

The gap analysis lists the height control as a Tier-2 parity row. The value discussion in the
planning chat (2026-12-22) came first, and its outcome shapes the whole plan:

- **The accuracy framing was rejected as the motivation** (user call): taller keys do not widen
  targets, and AdaptKey's T-03 touch-zone learning already adapts each user's vertical bias —
  the job a dumb height knob crudely approximates on keyboards without a touch model. A taller
  keyboard also costs visible app content. "Height improves typing" is not this feature's claim.
- **What the setting is actually for**, ranked (competitor practice and the chat's analysis):
  (1) reclaim screen space — the shorter keyboard shows more of the chat/document, the dominant
  real-world use; (2) one-handed reach — the top rows come into the thumb's arc; (3) landscape /
  large-screen proportions — fixed 54 dp rows read as a thin strip on big displays; (4)
  accessibility — T-03 corrects learned *bias*, never aim *noise* (tremor, very large fingers),
  where bigger vertical targets genuinely help; (5) switcher parity.
- **Parity, not demand:** grep-verified 2026-12-22 — zero own-tracker requests (no GitHub issue,
  no backlog line, no D-topic), while every mainstream and FOSS competitor ships the control
  (Gboard height presets, SwiftKey resize, Samsung size handles; HeliBoard's
  `prefs_keyboard_height_scale` string verified live in its `strings.xml` that day, an
  AOSP-lineage inheritance). It is a commodity trade-off knob, and that is the honest reason to
  ship it cheap or not at all.
- **Scope call: variant B, slim presets** (user call 2026-12-22). Three discrete presets, no
  continuous slider, and deliberately *no* deep absolute-dp migration of the consumer seams. The
  earlier design pass had recommended a clamped 80–120 % slider with a central geometry factory
  plus a full dp-consumer inventory (M, 2–5 rounds); that economics only turn positive once a
  second geometry feature (one-handed mode is the natural candidate) reuses the same seam. The
  slim variant lands parity in ~2 rounds; the slider/deep-migration design stays documented here
  as the expansion path, not as work.
- Verified before planning: the keyboard's row height has exactly one source —
  `AdaptKeyboardView`'s `rowHeightPx = dp(54f)` (line verified 2026-12-22, the file is actively
  edited in parallel sessions); no orientation-specific geometry code exists anywhere; no height
  setting exists. The extra row has its own fixed `ExtraRowView.ROW_HEIGHT_DP = 44`.

**Effort: two rounds.** R1 = §3–§6 (code, tests, strings, build); R2 = the §7 device checklist,
spec/Topics/History bookkeeping, plan moved to the done folder.

## 2. Agreed decisions

1. **Presets only: Compact / Normal / Tall = 85 % / 100 % / 115 %** (user call 2026-12-22,
   variant B). No slider. The range is bounded by two concrete constraints, not taste: at 85 %
   the extra row's fixed 44 dp still fits inside a letter row (54 × 0.85 ≈ 45.9 dp — at 80 %
   it would be *taller* than the rows it reveals over), and at 115 % the fixed-dp popup /
   hysteresis quirks (decision 4) stay cosmetically tolerable.
2. **One multiplier, consumed at the one height constant.** `rowHeightPx` becomes
   `dp(BASE_ROW_HEIGHT_DP) × preset.multiplier`; the only stored value is the preset key — never
   any derived px (the D-301 (Never Rewrite Slider Values) lesson).
3. **The touch model is untouched.** T-03's zones, seeds and caps are all fractions of the key's
   own size (`OffsetModel`/`PatternSeed`/`AmbiguityBands`; the D-235 (Period Zone Too Far Left)
   principle: the seed spread scales with the key's own size; the caps D-109/D-133/D-231/D-233
   are factors), and the seeds rebuild from the laid-out rects at runtime (D-656 (Touch-Zone Seed
   Gaps)). A height change therefore rescales every zone implicitly: no re-seeding, no
   recalibration prompt, no data migration, learned zones stay valid across switches, and the
   T-06 visualisation stays consistent by construction. D-649 (Touch Zone Learning Rethink)
   remains height-agnostic.
4. **The absolute-dp seams stay absolute** — the defining cut of the slim scope: D-614
   (Alt-Popup Selection Hysteresis, 4–24 dp), the D-510 (Alt Assignment: Popup Geometry) popup
   cells, the extra row's fixed 44 dp, D-508 (Slow-User Gesture Calibration) thresholds (timing +
   finger travel — user ability, not geometry), the D-055 (Row Spacing Settings) sliders and the
   inter-row gap. Accepted, bounded cosmetic shifts at the two extreme presets; the dp-consumer
   inventory/migration is shelved together with the slider (decision 1).
5. **D-only setting key in the Layout category** — the `d486`/`d507`/`d555` precedent; no new
   C-number in §20's table. A plain ListPreference whose row shows the current choice (D-419
   (Lists Show the Current Value)), stored values `compact`/`normal`/`tall`, resolved by a
   tolerant parser (the `BottomInsetMode.fromKey` pattern: blank/unknown/case → default).
6. **Same multiplier in both orientations.** There is no orientation-specific geometry code
   today (verified); a per-orientation value is a possible later add-on, out of scope.
7. **Live sync rides D-543 (Settings: Live Sync):** the preset is applied through the existing
   settings-application path with a rows-rebuilding setter (the `showEmojiKey` setter pattern);
   the keyboard resizes while the settings screen stays open.

Derived, not separately agreed but implied by the request and house conventions:

8. Placement directly above the D-055 spacing sliders (coarse-to-fine geometry order), so it is
   stable against parallel sessions inserting rows after the D-555 emoji key.
9. No feature-catalog entry this round — the next D-658 (Feature Overview Refresh) refresh, the
   `dictation-handoff.md` decision-9 precedent.
10. D-055 spacing stays an independent, unscaled user knob (two visible sliders must not couple
    silently).

## 3. Design

### 3.1 The preset (pure layer)

New `KeyboardHeightPreset.kt` in the `keyboard/` package (the `BottomInsetPolicy.kt` neighbour,
same shape): enum `COMPACT`/`NORMAL`/`TALL` with `key` (the lowercase stored name),
`multiplier: Float` (0.85f / 1.0f / 1.15f), `DEFAULT = NORMAL`, and `fromKey(String?)` tolerating
null/blank/unknown/case → default (the `BottomInsetMode.fromKey` pattern verbatim). Pure, no
Android imports, JVM-testable.

### 3.2 View consumption (the one geometry change)

- `AdaptKeyboardView`: the inline `54f` becomes the named constant `BASE_ROW_HEIGHT_DP = 54f`;
  `rowHeightPx` becomes derived — `dp(BASE_ROW_HEIGHT_DP) * heightPreset.multiplier` — and the
  view gains `var heightPreset: KeyboardHeightPreset` with a rows-rebuilding setter (the
  `showEmojiKey` setter pattern: field write, re-derive `rowHeightPx`, rows rebuild +
  invalidate/requestLayout). Contract: the service pushes the preset before the first layout
  (the existing applySettings-at-build order) and on every change.
- Everything downstream follows automatically, with **no further code**: `onMeasure`'s
  `rows.size * rowHeightPx + gapPx + extraSpacingPx()`, the laid-out key rects (hence the seeds,
  the T-06 visualisation and the D-235-tight spreads), D-260's
  `rowHeightPx * SPACE_TOUCH_EXTENSION_FACTOR` space extension, `spaceMarkerTwoLinesFit` /
  `SpaceUpdateMarker`'s fraction fit, and `glideKeyGeometry()`'s live-rect centres.
- One verify item: the service caches `glideLayout = keyboardView?.glideKeyGeometry()` at a
  single refresh site (`AdaptKeyService` — verified 2026-12-22). If that hook is layout/settings
  tied it already covers the resize; if it can fire stale after a height change, the invalidation
  joins the setter push in applySettings. Device test §7.5 decides; do not pre-build speculative
  code.

### 3.3 Settings chain

- `SettingsStore`: `KEY_KEYBOARD_HEIGHT = "d681_keyboard_height"` (string), read via
  `KeyboardHeightPreset.fromKey(p.getString(...))`, key inserted into
  `EXPORT_SETTINGS_KEY_ORDER` beside the D-055/C-01 geometry rows (display order; backup import
  is the generic upsert — verify during implementation).
- `AdaptSettings` / `RawSettings` / `SettingsMapper`: `keyboardHeight: KeyboardHeightPreset`
  field, raw pass-through with the `fromKey` fallback doing the clamping-by-default.
- `res/xml/settings_layout.xml`: `ListPreference` `d681_keyboard_height` with title/summary
  strings and entries/values arrays (the `d486` block shape, comment names D-681), placed
  directly above the `d55_space_below_number_row` seekbar (decision 8).
- `res/values/arrays.xml`: `d681_keyboard_height_labels` (3 string refs) and
  `d681_keyboard_height_values` (`compact`/`normal`/`tall`, `translatable=false`).
- `AdaptKeyService`: one push in `applySettings`, `view.heightPreset = s.keyboardHeight` (the
  `showEmojiKey = s.showBottomRowEmojiKey && …` shape), plus the §3.2 glide-refresh verification.

### 3.4 Strings (5 new, `values/` + all 31 locale files, AI drafts per D-478/N-01,
`UiLocaleConsistencyTest` enforces coverage; scripted CRLF-preserving pass like D-628/D-555's
scratchpad script). Baselines:

- `d681_keyboard_height_title` — EN "Keyboard height" / DE "Tastaturhöhe"
- `d681_keyboard_height_summary` — EN "Overall height of the keyboard. Normal is today's size;
  Compact frees screen space; Tall enlarges the rows." / DE "Gesamthöhe der Tastatur. Normal ist
  die heutige Größe; Kompakt schafft Bildschirmplatz; Hoch vergrößert die Reihen."
- `d681_keyboard_height_compact` — EN "Compact" / DE "Kompakt"
- `d681_keyboard_height_normal` — EN "Normal" / DE "Normal"
- `d681_keyboard_height_tall` — EN "Tall" / DE "Hoch"

No content-description string this round (the keyboard itself announces nothing — the known
Tier-2 accessibility gap, out of scope as in D-555). The 85/100/115 percentages are deliberately
*not* shown in the UI; the labels carry the meaning.

### 3.5 Versioning

Version bump at round end, edited BEFORE the build (house rule). Never assume the number:
re-read `app/build.gradle.kts` immediately before the bump (parallel sessions consume versions).

## 4. Deliberately unchanged

- T-03 in its entirety (decision 3): no re-seed, no recalibration, no zone data migration;
  D-508's calibration profile and D-649's convergence work untouched.
- D-614 hysteresis dp, D-510 popup geometry, `ExtraRowView.ROW_HEIGHT_DP = 44`, the D-055
  spacing sliders (absolute, uncoupled — decision 10), the inter-row gap, `KeyProportions`
  (C-01, purely horizontal), `RowGeometry` (the char→row model — despite the name it carries no
  dp and needs nothing), `BottomInsetPolicy` (D-486 is orthogonal px below the keyboard), the
  suggestion bar's own height.
- No slider, no per-orientation value (decision 6), no C-number in §20 (decision 5), no
  feature-catalog entry (decision 9), no onboarding change, no expansion of the multiplier into
  any other component. The expansion path (slider + dp-consumer migration + `KeyboardScale`
  factory) is recorded in §1 as shelved design, to be re-opened by one-handed mode or a real
  request — not by this plan.

## 5. Tests (per the pure-policy convention)

1. `KeyboardHeightPresetTest`: `fromKey` for null/blank/unknown/`"TALL"`/each valid key;
   multipliers exactly 0.85/1.0/1.15; key round-trip (`entries` of the enum carry the stored
   strings).
2. Settings mapper test: absent key → NORMAL; stored `tall` → TALL; stored garbage → NORMAL
   (the resolver fallback, not a clamp).
3. `UiLocaleConsistencyTest` stays green (5 new strings × 32 files).
4. Backup round-trip: export contains `d681_keyboard_height`; import restores it (verify the
   generic upsert path during implementation).
5. Existing suite stays green — the `rowHeightPx` derivation must not move any layout/geometry
   test at NORMAL (multiplier 1.0 is byte-identical math).
6. View dispatch (setter → resize → glide refresh) is device-verified via §7; service logic is
   not JVM-tested, the house convention — the pure layers above carry the logic.

## 6. Implementation checklist (files)

1. `KeyboardHeightPreset.kt` (new, pure) + test.
2. `AdaptKeyboardView.kt` — `BASE_ROW_HEIGHT_DP`, derived `rowHeightPx`, the
   `var heightPreset` rows-rebuilding setter.
3. Settings chain: `SettingsStore.kt` / `AdaptSettings.kt` / `RawSettings` / `SettingsMapper.kt`.
4. `res/xml/settings_layout.xml` + `res/values/arrays.xml` + the 5 strings in
   `values/strings.xml` + all 31 locale files (scripted, CRLF-preserving).
5. `AdaptKeyService.kt` — the applySettings push; the §3.2 glide-cache verification (and only if
   needed, the refresh fix).
6. Docs: new spec section (next free number after §53; re-check at write time — parallel rounds
   may have taken it; prose section near the D-055/D-486 geometry paragraphs, D-419 note that
   the current choice shows in the row), Progress stub, the next free History section, the
   `doc/books/AdaptKey-Topics.md` D-681 row + next-free marker (already landed with the plan
   commit — re-verify, don't duplicate), plan moved to the done folder at round end (`git mv`,
   nothing else).
7. Version bump (§3.5), then the standard build: `:app:assembleRelease :app:testDebugUnitTest`.
8. Commits: (a) feature + tests, (b) version bump, (c) docs — per the one-commit-per-step rule.

Sanity greps before finishing: `dp(54f)` gone (only `BASE_ROW_HEIGHT_DP` remains); no new `dp(`
constants in the `touch/` package (nothing there was scaled); the manifest still declares no
`INTERNET`; `d681` appears in exactly the intended files.

## 7. Device checklist (user)

1. The three presets are visibly distinct; switching resizes the keyboard live in the settings
   screen without dismissing it (D-543).
2. Normal is indistinguishable from today (54 dp rows; the multiplier is 1.0 exactly).
3. Compact: the D-554 extra-row reveal still fits and feels right (44 dp reveal over ~46 dp
   rows); the reveal gesture itself is untouched by design — verify it still triggers naturally.
4. Compact and Tall each with the number row (C-09) on and off; nothing clips, the suggestion
   bar and the D-055 spacing look sane between the resized rows.
5. Glide typing (G-09) still commits words correctly at Compact and Tall — the §3.2 cached
   `glideLayout` verification; if strokes mis-hit only after a height switch, the refresh fix
   goes in before the round closes.
6. Long-press popups incl. D-614 neighbour selection feel acceptable at both extremes (fixed-dp
   cells over resized keys — the accepted quirk, decision 4).
7. Type a paragraph at each height immediately after switching — no felt accuracy regression,
   no recalibration needed (T-03 rescales silently); the T-06 visualisation still matches the
   drawn keys.
8. D-486 inset modes (auto / nav-bar-only / none): the configured gap below the keyboard is
   preserved at every preset.
9. Cursor control (space long-press drag, D-401/G-08) still works at both extremes.
10. Landscape at Compact and Tall: usable and sane — the first geometry change landscape has
    ever seen in this app.
11. Settings search finds "Tastaturhöhe"; backup export carries the setting and re-imports it;
    a fresh install defaults to Normal.

## 8. Explicitly out of scope (the shelved expansion path)

For the record, so the next discussion does not restart from zero: continuous slider (80–120 %,
stored as int hundredths), a `KeyboardScale`-style geometry factory that all absolute-dp
consumers read from (D-510 popup cells, D-614 hysteresis scaled at consumption time, extra row
height, D-554 reveal threshold), per-orientation multipliers, and the one-handed-mode seam
reuse. Re-open triggers: a genuine user request, or one-handed mode entering planning.
