## §700 - D-665: emoji favorites - the long-press toggle, the persisted star tab, the skin-tint badge (v1.5.52)

The second half of issue #38's organization requirement (`emoji-rgi-dataset.md`'s planning chat,
user verbatim: "Das muss übersichtlich angeboten werden mit guten Kategorien, Filtern, Suche und
Favoriten. Vieles davon gibt es schon. Es wird nur wichtiger.") - the MRU recent tab decays by
design; favorites are the missing user-curated layer. Independently shippable of D-664 (works on
any dataset), landed one round after it on the same panel.

**Mechanics.** `FavoriteEmojis` (pure, mirrors `RecentEmojis`): `toggle(current, emoji, cap 64)` -
present -> removed (un-favorite, order of the rest untouched), absent -> added at the front
(most-recently-favorited first), the 65th silently evicting the oldest. Favorites store exact
emoji strings (never indices or category references), so dataset rebuilds cannot corrupt them; an
emoji that later leaves the dataset simply remains a favorited, still-committable string - the
same free-form rule the recents keep. `FavoriteEmojiStore` mirrors `RecentEmojiStore` exactly
(the same prefs file `adaptkey_emoji`, its own `"favorites"` key, JSON array, corrupt-JSON ->
empty). Deliberately NOT part of the settings backup: favorites are device-local, exactly like
the recents beside them.

**Panel.** A favorites tab beside "recent" (glyph 🌟 - a deliberate deviation from the plan's ⭐,
which became D-664's SYMBOLS tab icon; two tabs with the same glyph would read as one tab too
many), existing only while favorites do - the zero-strings rule: an empty favorites tab would
need an empty-state string across the 32 locales, so the tab vanishes instead, and emptying the
last favorite from the tab itself falls back to the recent tab. The favorites grid rides the same
`newGrid()`/`fillGrid()` cell-reuse machinery. Every cell gains a long-press that asks the host to
toggle the tag's mark and CONSUMES the gesture - a long-press can never be followed by the commit
click (verified by a Robo pin: the commit listener stays silent across the whole gesture). The
favorited look is the whole badge: a subtle fill from the skin palette (`emojiFramedTabFill`,
D-644), applied wherever a cell's tag binds (fillGrid's three change sites - the tag-equal skip
path keeps its background) and re-applied on favorites and skin changes. Chip selection (D-664)
and favorites are independent; both reset paths behave as pinned.

**Service.** `toggleFavorite` mirrors the recents trio exactly: pure `FavoriteEmojis.toggle` ->
`FavoriteEmojiStore.save` -> `emojiPanel.favorites` push. The haptic is the keyboard view's own
`fireCorrectionHaptic()` - the CORRECTION-tier deliberate-selection cue (the same one accepting a
suggestion chip or an L-05 long-press alternative plays, D-396-followup v3), riding the whole
D-396 machinery (C-13 gate + the system intensity slider); the panel itself carries no haptics,
which is the concrete reading of the plan's "rides the panel's existing haptic convention".

**Tests.** `FavoriteEmojisTest` +8 (add/remove round trip, order stability, cap eviction of the
oldest, rejects); `FavoriteEmojiStoreRoboTest` +4 (round trip, empty save, corrupt JSON, nothing
stored); `EmojiPanelViewRoboTest` +5 (long-press toggles/tints/shows the tab and never commits;
the favorites grid lists newest-first with long-press removal; emptying hides the tab and falls
back to recent; per-cell tint honours the tag; a skin change re-tints). One robo-testing lesson
recorded for the next gesture test: View's own pre-pressed machinery is a POSTED chain here
(CheckForTap -> CheckForLongPress) - the scheduler's first `runToEndOfTasks()` applies the press
and posts the long-press check, only the SECOND drain runs it; the test helper drains twice. Full
suite 2,606 green (0 failures), `:app:assembleRelease` green.

Commits: code + tests, docs, version bump. Device checklist: the plan `emoji-favorites.md` §7
(long-press cue + tint + tab appearance, persistence across restart/reboot, the 65th-evicts-oldest
cap check, removal from the favorites tab, tap behaviour unchanged, skin-switch re-tint). Device
acceptance pending - the plan stays in `doc/plan/` until confirmed. Push rides the user.
