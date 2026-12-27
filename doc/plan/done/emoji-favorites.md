# AdaptKey — Plan: Emoji Favorites (D-665)

**Status: DONE — implemented 2026-12-20 (History §700, v1.5.52). The V1 mechanics documented below
were reworked one round later by the panel reorg (D-666, `emoji-panel-reorg.md`, done,
device-confirmed in 1.5.53), whose device round also covered the favourites. Closed and moved to
done on the user's instruction, 2026-12-27.**

Origin: the same planning chat as `emoji-rgi-dataset.md` (GitHub issue #38's organization
follow-up). The user's requirement, quoted: "Das muss übersichtlich angeboten werden mit guten
Kategorien, Filtern, Suche und **Favoriten**. Vieles davon gibt es schon. Es wird nur wichtiger."
Categories and search exist (L-03/D-317/D-318); the MRU recent tab is automatic and fades;
favorites are the missing user-curated layer. Split off into its own plan (the
`qwen3-model-transfer.md`/`qwen3-fim-infill.md` precedent) because it is independently shippable:
it works on today's 508-entry dataset just as well as on D-664's full RGI set, so either plan can
land first.

## 1. Motivation

The panel's only personal layer today is the recent tab: an MRU list of the last 30 used emoji
(`RecentEmojis`, persisted by `RecentEmojiStore`). It decays by definition — an emoji used once
two weeks ago is gone, and there is no way to pin the ten emoji someone actually lives on.
With D-664's dataset the grid grows by ~8×, which raises the value of a curated fast lane: a
favorites tab the user fills by choice, ordered by their own newest picks, that never decays.

## 2. Agreed decisions

1. **A ★ favorites tab beside the recent tab** in `EmojiPanelView`, fed by a user-curated,
   persisted set.
2. **Long-press on any grid cell toggles favorite.** The cells are plain clickable `TextView`s
   today (verified: `setOnClickListener` only, no long-press listener, no competing gesture), so
   the gesture is free of conflicts. Long-press never commits the emoji.
3. **Favorites persist** in SharedPreferences as a JSON array via a new store mirroring the
   `RecentEmojiStore` pattern exactly (same prefs file `adaptkey_emoji`, own key). Capacity cap
   64, ordered most-recently-favorited first; favoriting a 65th evicts the oldest (same
   move-to-front + cap model as `RecentEmojis.recordUse`).
4. **Visual state: a subtle background tint on favorited cells**, drawn from the D-644 skin
   palette (never a hard-coded color), refreshed wherever the emoji currently shows (category
   grids and favorites grid). No ★ overlay, no new cell layout — the tint is the whole badge.
5. **The tab appears only once favorites exist** and disappears again if the last favorite is
   removed. This keeps the feature zero-strings: no empty-state text, nothing for the
   `UiLocaleConsistencyTest` to chase across the 32 locale files.

Derived, not separately agreed but implied:

6. **Favorites store exact emoji strings**, never indices or category references — so dataset
   rebuilds (`emoji-rgi-dataset.md`) cannot corrupt them; an emoji that later leaves the dataset
   simply remains a favorited, still-committable string (recents already behave exactly this way).
7. **Haptic feedback on the toggle** rides the panel's existing haptic convention (the same tier
   the keyboard's mode switches use) — one call, no new setting.
8. **Un-favoriting happens from the favorites tab the same way** (long-press there too), so the
   user never needs to hunt the emoji's home category to remove it.

## 3. Design

### 3.1 Pure logic (`FavoriteEmojis`, mirrors `RecentEmojis`)

`toggle(current, emoji, maxSize = 64)`: present → remove (un-favorite, returns updated list);
absent → add at front, dedupe, cap at 64. Pure, Android-free, exhaustively unit-tested (toggle
on/off round-trip, dedupe on re-favorite, cap eviction of the oldest, empty-list behaviour, order
stability for untouched entries).

### 3.2 Persistence (`FavoriteEmojiStore`, mirrors `RecentEmojiStore`)

Same file (`adaptkey_emoji`), key `"favorites"`, JSON array, `load`/`save` with the same
`runCatching` resilience (corrupt JSON → empty list, never a crash).

### 3.3 Panel (`EmojiPanelView`)

- `var favorites: List<String>` (setter invalidates the favorites grid and re-tints visible
  cells — the same setter-driven rebuild shape the `dataset` setter already uses).
- Cells gain `setOnLongClickListener`: toggle via the service-side handler (the panel stays thin
  glue — it exposes an `OnFavoriteToggleListener` like its existing listeners; the service owns
  store + pure logic, mirroring how recents are owned today), then feed the updated list back.
- New ★ tab (glyph "⭐") next to the recent tab; a per-panel favorites grid built with the same
  `newGrid()`/`fillGrid()` machinery and cached like category grids; **tab hidden while the list
  is empty** (decision 5).
- Tint: a `GradientDrawable`/background tint on favorited cells in every grid they appear in,
  resolved through the current `Skin` (the panel already re-receives skin — D-644 — so a skin
  change re-tints via the existing update path).
- Long-press on a favorites-grid cell un-favorites (decision 8) and refreshes the grid.

### 3.4 Service wiring

`AdaptKeyService` loads favorites alongside recents at the existing panel-setup point, hands them
to the view, and implements the toggle callback: pure `FavoriteEmojis.toggle` → store save →
push the new list to the view. No settings, no backup format change (the store is not part of
the settings backup, same as recents today — deliberate: favorites are device-local like
recents, noted for the History entry).

## 4. Deliberately unchanged

- Search (D-317/D-318), recents semantics, dataset content (this plan is dataset-agnostic),
  panel entry points, GRID_COLUMNS, settings/backup (nothing new persisted there), strings (the
  feature adds none), the keyboard-side D-555 emoji key.
- No favorite-sync across devices, no per-category favorites, no drag-to-reorder (order is
  most-recently-favorited first, same mental model as recents).

## 5. Tests

1. `FavoriteEmojisTest`: §3.1's contract exhaustively (pure logic, no Android).
2. `FavoriteEmojiStoreTest` (Robolectric): persist/load round-trip; corrupt JSON → empty.
3. `EmojiPanelViewRoboTest` additions: long-press toggles tint + ★ tab appears; last un-favorite
   hides the ★ tab again; favorites grid shows the list newest-first; long-press there removes;
   tint follows a skin change; long-press never fires the commit listener.

## 6. Implementation checklist (files)

1. `emoji/FavoriteEmojis.kt` (new, pure), `emoji/FavoriteEmojiStore.kt` (new).
2. `emoji/EmojiPanelView.kt` — ★ tab, favorites grid, cell long-press listener, tint.
3. `AdaptKeyService.kt` — load/wire/toggle callback.
4. Tests per §5.
5. Docs: spec L-03 addendum, Progress stub, next free History section (verify newest `## §` at
   round time), plan moved to done via `git mv`; Topics row landed with the planning docs commit.
6. Version bump at round end, edited before the build; re-read `app/build.gradle.kts` for the
   next free numbers (1.5.50/735 as of planning — never assume).
7. Build + unit tests green; commits per the one-commit-per-step rule.

## 7. Device checklist (user)

1. Long-press a cell: haptic ticks, cell tints, ★ tab appears next to "recent".
2. Favorites survive keyboard restart and reboot; order is newest-favorited first.
3. 65th favorite evicts the oldest silently (cap check).
4. Long-press in the favorites tab removes; emptying favorites hides the ★ tab.
5. Tap behaviour unchanged everywhere (long-press never sends the emoji).
6. Skin switch (D-644) re-tints favorited cells consistently.
