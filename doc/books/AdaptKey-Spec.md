# AdaptKey - Requirements Specification

**Platform:** Android (Kotlin, InputMethodService)
**Base:** AOSP LatinIME (conceptual)
**Status:** Implemented, actively maintained (not a concept document - see [`AdaptKey-Progress.md`](AdaptKey-Progress.md) for the current build/version/test-count status; never frozen here)

This document describes the app's **current, crystallised feature set only** - what AdaptKey does today.
The reasoning behind *why* each feature looks the way it does - device-feedback rounds, rejected
alternatives, bugs traced and fixed - lives separately in [`AdaptKey-History.md`](AdaptKey-History.md),
an append-only design journal. Requirement IDs (`L-`/`T-`/`G-`/`S-`/`A-`/`B-`/`C-`/`K-`, plus the newer
`E-`/`U-`/`P-`/`W-`/`R-`/`V-`/`N-`/`X-`/`Y-` domains below) are shared between both documents, so a `D-xx`/`§N`
citation in the history can always be traced back to the requirement it ultimately shaped. Every `D-xxx`
topic also carries a short label - the decoder table is
[`AdaptKey-Topics.md`](AdaptKey-Topics.md); a topic is cited as `D-xxx (Short Label)`.

---

## 1. Motivation

Every available Android keyboard implicitly assumes a particular input gesture - thumb typing, two-handed use, or a right-handed index finger. No existing product learns neutrally how a given user actually types. Workarounds such as shifted mini-layouts are not an acceptable solution.

Beyond this, off-the-shelf keyboards fail systematically at context-sensitive capitalisation, hyphenated compound words, punctuation as a prediction signal, and stability of the suggestion bar.

### Guiding Principle - Umlauts Are Ordinary Characters (the spirit of the app)

`ä ö ü ß` (and, by extension, the accented characters of every supported language) must be treated as
completely **normal characters** everywhere in the app. They must never come as a surprise to any feature,
never throw the autocorrect off its stride, and never produce an effect that a German user would find
unexpected. For a German, an umlaut is not exotic - a keyboard that stumbles over `ä`/`ö`/`ü`/`ß` (fails to
correct `konnen` → `können`, splits a word rather than restoring its umlaut, ranks a diacritic-less form
oddly, etc.) is simply broken. This principle overrides convenience shortcuts and will shape several
features (correction ranking, folding, split-vs-correct priority, suggestions).

Two independent, equally legitimate conventions exist for typing a diacritic character without holding for
it, and both must be recognised as an exact (not merely close) match: the formal orthographic substitution
(`ß` → `"ss"`, e.g. `"straße"`/`"strasse"`, the spelling used when `ß` is genuinely unavailable) **and** this
app's own long-press-alternative shorthand (`ß` sits as the long-press alternative directly on the `s` key,
mirroring `ä`/`ö`/`ü` on `a`/`o`/`u` - a lazily-tapped bare `s` is a direct stand-in for it, e.g.
`"gruse"` for `"Grüße"`). Neither convention may crowd out the other, and a match under either must never be
demoted to a frequency-ranked fuzzy candidate - it is exact, and must be offered as such (see A-01/S-06).

D-435: the mechanism behind this principle (`Umlaut`, D-144/D-204's fold/unfold/restoration) is resolved per
the active language via `SettingsStore.loadDiacriticFolding()`, exactly the way L-05's AltGr hints and the
D-410 `LanguageRules` seam already are - **not** a global, unconditional mechanism any more. A language
without its own real implementation gets a no-op default, never German's own `ä`/`ö`/`ü`/`ß` map (that map
would help nothing for, say, Turkish or Polish).

D-436: a language pack's own optional `diacritics.tsv` (base letter -> known variants, e.g. French's
`e` -> `é è ê ë`) generalises this beyond the no-op default via `DataDiacriticFolding` - see
`AdaptKey-Language-Contribution-Guide.md` §3/§8 for the file format and how to derive it. `Umlaut` itself
stays the permanent, hardcoded special case for German alone (including D-204's `ß` dual ASCII-convention
mechanism, which `DataDiacriticFolding` deliberately does not generalise - every diacritic it knows about has
exactly one ASCII substitution, its own base letter). No language beyond German has real `diacritics.tsv`
content yet; adding one is D-387's originally-requested extension, now a normal content contribution rather
than an open architecture question.

D-356 (§45): a literal diacritic the user actually typed - not an ASCII stand-in - is itself real evidence
of intent, and autocorrect's own candidate ranking must not silently discard it in favour of a same-cost
rival that happens to be more frequent. See §45 for the concrete case and mechanism.

### Guiding Principle - `onUpdateSelection`'s Self-Recognition Mechanism Is Foundational

Getting `AdaptKeyService.onUpdateSelection()` to correctly recognise the IME's own edits took three full
device-log tracing rounds against two independently observed, genuinely different race shapes (a lagging
commit echo; an un-coalesced batch edit's transient intermediate state, from an editor that does not merge
the reclaim's delete/set/select sequence into one callback). Not a blanket "don't touch this file" - but
any future change that touches composing state, `onUpdateSelection`, `reclaimSurroundingWord`, or the
batch-edit sequencing in `AdaptKeyService` must keep these four properties intact, and should be weighed
against them before shipping (the full history entries for this fix are the cheap, sufficient check - not
an exhaustive whole-file re-audit every time):

1. `composingAnchor` (the absolute document offset of the composing region's start) must be resolved for
   *every* composing token, not only a mid-word one - `reclaimSurroundingWord()` reads it unconditionally,
   before any mutation in that same call.
2. `onUpdateSelection`'s `ownEdit`/truth check must never decide anything from the target editor's own
   remotely-reported `candidatesStart`/`candidatesEnd` - that value is not guaranteed to arrive in sync
   with the selection-update stream.
3. A callback whose reported positions mismatch the expected caret must be verified against a synchronous
   ground-truth read (`getExtractedText()`) before the composing state is torn down - simple positional
   equality against only the latest expected value is insufficient, proven by two distinct real echo
   shapes that a naive "belated update" interval heuristic (considered and rejected) would *not* both have
   caught.
4. **D-383**: existing, already-real document content must never be routed through a delete-then-reinsert
   sequence (a composing region collapsed to empty text, only to be re-established moments later) merely to
   reposition it around a delimiter - the re-insertion half is provisional (composing) text, not committed,
   and is silently lost if the host tears down/replaces its own `InputConnection` in reaction to the
   delimiter itself before that second half ever lands. Confirmed from a real device log: pressing Enter
   with the caret sitting right before a reclaimed word, in Google Keep's list mode, deleted the word
   outright - Keep recreates the list item's own `InputConnection` (a fresh `onStartInput`) the moment the
   committed `"\n"` splits the line, arriving before `splitComposingAtCaretAndCommit()`'s own re-seeded
   composing text (the word, meant to reappear right after the newline) could ever reach the document.
   `finishComposingText()` (commits content in place, deletes nothing) instead of `setComposingText("", 1)`
   whenever the "before" half of a caret-split is empty - see `splitComposingAtCaretAndCommit()` - closes
   this: the word becomes real, committed text before the delimiter is ever touched, so nothing is at risk
   even if the host discards everything from that point on.

If a change would make any of these four no longer hold, stop and re-derive against the original device
logs (see `AdaptKey-History.md`) rather than guessing - this class of bug reproduces silently and took real
device logs, not code review alone, to find each time.

**D-492 (paste shape) addendum:** the editor's own composing-span report (the callback's
`candidatesStart`/`candidatesEnd`) is additionally recorded per echo (`lastEchoComposingSpanPresent`,
unconditionally, default true) and consumed only additively, never destructively: a span the editor
silently killed (captured repro: paste into an ordinary Chrome field, the debounced D-62 caret-move
reclaim takes the pasted word's trailing fragment, the editor reports `candidates=[-1,-1]` at an
unchanged, still-matching caret, and the next deferred `setComposingText` - the purely cosmetic
`composingPreviewRunnable` rewrite - *inserts* at the caret, duplicating the word) is re-marked in place
via `setComposingRegion` over a synchronously caret- and content-verified range
(`ComposingSpanReMark.decide` - the same non-inserting idiom the reclaim itself uses), and an optional
cosmetic rewrite is skipped when the situation is unverifiable (a false skip loses only a colour update;
a false pass duplicates text). The mechanism restores ownership only where ground truth confirms the
model's own token still sits verbatim at the believed anchor; it never tears a token down from the remote
span report, keeping invariant 2 intact.

---

## 2. Layout & Key Assignment

### L-01 - Base Layout: Language-Conditional
German uses the Gboard QWERTZ layout as its base - key sizes, spacing, and access to special characters -
except where this specification explicitly diverges. English uses its own QWERTY row layout (differing
from German only in the `y`/`z` position); every further Latin-script language (see §9's language packs) also
uses this same QWERTY row geometry, unless its own physical-layout convention genuinely differs (French's
AZERTY being the obvious case) - `LayoutRegistry` maps a language to its geometry, defaulting to QWERTY for
anything without its own entry. A language that fits an existing geometry needs no dedicated layout code at
all, only a dictionary and its own AltGr hint set (L-05/D-281); a language needing its own geometry (a new
Latin arrangement, or a genuinely different alphabet) does need new, compiled layout code - see
`AdaptKey-Language-Contribution-Guide.md` for exactly which case applies and why an existing `Language` enum
entry does not by itself guarantee the geometry question is already settled. Greek uses a dedicated layout
(see L-02 in §4/G-01 for language switching), the one non-Latin exception today. Because the personal offset
model (T-03) is keyed by character identity, `y`/`z` carry over their German-position offsets for a short,
self-healing period immediately after switching to English.

### L-02 - Narrower Space Bar, Wider Comma & Full Stop
The space bar is narrower than the Gboard default; the comma and full-stop keys are widened accordingly.
Two additional spacing sliders control the gap below the number row and the gap above the space-bar row
(default 7 dp each, range 0-25 dp), specifically to reduce mis-taps in that zone. The full-stop key's
long-press popup and the comma key's long-press popup are separate lists: full stop offers `! . ?`, comma
offers `/ - , : ; _` (D-499: the slash was re-added leftmost, deliberately re-introducing the redundancy
§39 removed when the slash moved to the `7` key's hint - the comma stays pre-selected by value, so a
straight-up release still types `,`). All proportions and spacings are user-configurable (C-01).

### L-03 - Symbol/Numeric-Layer Key

**D-531 addendum - the page chain reform (user request, 2026-11-12).** The navigation between the
three pages is a fixed chain now, no longer a plain letters↔symbols toggle: the letters page's
combined key reads **`!?#`** and opens the **special-characters page** (L-08's page 2) - the number
layer itself is reserved for genuinely numeric input, which the keyboard already opens on its own
(phone/number/date fields open straight onto the calculator page, `initialSurfaceFor`). That page's
bottom-row key reads **`?123`** and opens the **number layer** (the calculator page, page 1), whose
own **`ABC`** key returns to letters - so the accessible key path visits every page exactly once
(`letters !?# → special characters ?123 → number layer ABC → letters`), while the D-19 swipe stays
the fast path that jumps directly. A long-press or upward swipe on the combined key goes straight to
the number layer (the one page no key leads to from letters any more, `PanelNavigation.onSwitchToSymbols`).
The D-507 mode labels and every string naming the letters page's key were reworded accordingly.

**D-555 addendum - the dedicated bottom-row emoji key.** The letters page's bottom row carries a
dedicated emoji key directly right of the combined `!?#` key (setting `d555_bottom_row_emoji_key`,
default **on**; hidden at runtime while C-27 puts the emoji mode in the combined key's own slot - the
combined key then shows the emoji glyph itself, and no second adjacent 😊 key appears). A tap opens the
panel through the same one entry choke point as the extra-row button and the C-27 emoji mode, so this
is the third entry point beside those two and the extra-row button stays un-gated (R-01, D-472's
return button included). The key carries no long-press action and no gestures of its own - up reveals
the extra row, horizontal is the ordinary D-19 surface swipe, down dismisses. Its width is funded from
the L-02 widening, never from the space bar: comma and full stop give up exactly their surplus above
the letter weight (`KeyProportions.fundedBottomRow`, the plan's variant-A rule - defaults 1.4 -> 1.1,
deliberately narrow keys are never touched, a key is never widened, and the space bar keeps its exact
weight), as a pure build-time overlay - the C-01 slider values themselves are never rewritten, so
switching the key off rebuilds the row byte-identically. The key rides every letter geometry
(universal like the number row, C-09); URL mode, email mode and the symbol pages never carry it.

**D-664 addendum - the full RGI dataset and the nine-category panel.** The panel's dataset is the
complete official Unicode RGI set (generated from `emoji-test.txt`, 3,963 fully-qualified entries:
all skin-tone variants, keycaps 1️⃣-🔟, ZWJ sequences, and flag sequences - code points only, no
bundled artwork, so only the CLDR/Unicode data attribution applies). The categories mirror
Unicode's own emoji groups: `SMILEYS` (ex `SMILEYS_PEOPLE`, now Smileys & Emotion only) +
`PEOPLE_BODY` as its own tab, a dedicated `FLAGS` tab, the other six groups name-identical - nine
category tabs in all; since D-666 `PEOPLE_BODY`'s tab icon is 👋 (the device feedback behind that
round had read the former 🧑 icon as "a smiley with hair" standing in for the category) and, per
the reorg round's §8 rework, `SYMBOLS`' tab icon is ✅ (the former ⭐ collided almost identically
with the favorites tab's 🌟 - which even sits in Unicode's Smileys group, so the star never
appeared in SYMBOLS' own grid; the check mark is a Symbol-group emoji findable in that tab and
nothing else carries it). The D-664 subgroup chip rows are gone completely since that same §8
rework ("es reicht vollkommen die eine Seite pro Kategorie"): every category tab shows exactly
its full dataset list - the dataset model keeps its subgroup blocks (builder validation output),
only every panel consumption ended. `PEOPLE_BODY`'s own second row is D-666's skin-tone switcher,
and its grid is the tone-family dedup (see the D-666 addendum). Search keywords cover the whole
set (CLDR `annotations` + `annotationsDerived`, merged, no hole). Emoji newer than the device's
font (Emoji 14.0 needs Android 13+) render as boxes in the panel on older devices - deliberately
shipped unfiltered: they commit correctly into apps with their own emoji fonts, and no per-SDK
dataset filtering exists.

**D-666 addendum - the panel reorg: one personal list, favorites first, the tone switcher.** The
device feedback to D-664/D-665 reorganized the panel around the messenger shape the user actually
wanted. The recents tab (🕐, the v0.7-era MRU) is gone entirely - `RecentEmojis`/`RecentEmojiStore`
deleted, one personal list remains: the favorites. The bar is 🔍 search | 🌟 favorites | the nine
categories - every tab a plain glyph since the §8 rework took the search tab's D-318 frame away
(see the D-317/D-318 addendum below), and the one selected tab wears the framed fill
(`framedTabBackground`, the D-644 pair) as the bar's only emphasis signal - the panel opens on the
favorites tab every time (`setSurface(EMOJI)` calls `showFavoritesTab()`; no state is remembered
across openings).

Favorites V2 replaces the D-665 toggle list with a usage-count model: `FavoriteEntry(emoji, count,
lastUsedDay)`, grown only by use (`recordUse` - a first use enters invisible at count 1, the second
makes the entry visible, the W-02 precedence: a one-off exot never reaches the front), ranked by a
half-life decay over idle days (`count * 0.5^(idleDays/14)`, `HALF_LIFE_DAYS = 14` - the D-411
family; ranking-only, the stored counter stays raw), expiring after 60 idle days (`EXPIRY_DAYS`)
except that the sweep never shrinks the list below **n = 6** (`FLOOR_SIZE` - the user's own floor
rule: the current top-n simply never expire, no flag, no immune seeds; explicit deletion may go
below, and from there only use refills the list), capped at 64. Two tone variants of one emoji are
two entries (independent sequences). The fresh-install seed is 👍 😉 😀 😂 ❤️ 🙏 at count 8,
written as ordinary entries on the first empty state (the discarded D-665 intermediate state never
seeds anything). Persistence: a JSON array of `{e, c, t}` objects in the `adaptkey_emoji` prefs
file's `"favorites"` key - corrupt/legacy values seed instead of crashing; device-local, never in
the settings backup.

The long-press lives only in the favorites grid now, and only as the removal path: it arms the
bar's takeover chip (`<emoji> · "Löschen bestätigen"`, the user's own label, `FAVORITE_DELETE` -
the D-488 confirmation shape with one pending entry, never a list). The tap is the one write (the
entry leaves outright, even a seed - which returns later as an ordinary count entry when use earns
it back); every panel tab switch, the panel closing, a field change and any other use of the bar
discard it untouched. Category cells are plain tap targets again.

`PEOPLE_BODY` is de-massed: its grid shows the tone-family dedup - one cell per tone+FE0F-stripped
key (402 on the real dataset, every emoji exactly once at any tone; the raw distinct-key count 419
double-counts the 17 FE0F-quirk bases, whose FE0F-loose tone forms 🖐🏻-class must join their
base's 🖐️ cell rather than become cells of their own). Its D-664 chip row is replaced by the
skin-tone switcher: six chips (✋ + the five tone-hand glyphs), selected chip framed, visible only
in the PEOPLE_BODY tab - and, per the §8 rework, the row reads as a control strip: a solid
`modifierKeyBackground` field behind it, the inactive glyphs dimmed to the `keyHint` colour, the
selected tone bright behind its frame ("hell = aktiv, dunkel = umschaltbar"), the field riding the
skin like every colour. It is the only second row the panel has anywhere. A tone selection swaps
the grid's visible cell texts in place (cell count and order unchanged, scroll position stable by
construction), is remembered device-locally (the store's `"tone"` key, 0..5), and commits send the
shown variant - a toned commit counts into the favorites as its own exact-string entry. The favorited
fill is the "is favorited" signal in the CATEGORY grids only; the favorites grid itself carries no
tints (every cell there is a favorite by definition). The search stays the documented exception
(D-317/D-318: it still shows every variant including the tones).

A single key in the bottom row switches pages. What the key's slot carries is one three-valued setting
(D-507's `CombinedKeyMode` - `!?#` / Emoji / Off, default `!?#`; a plain ListPreference per C-27, with
D-59's former boolean migrated on load). In the Off mode the key is drawn blank and inert while its slot
stays reserved rather than collapsing the row (D-59/D-100); the Emoji mode shows it with the emoji glyph
as the panel's own second entry point. In both non-`!?#` modes the symbol pages' own page-switch keys
(page 1's "ABC", page 2's `?123`) hide - they are unreachable without the combined key either way (the
D-19 horizontal swipe, when enabled, remains the one way onto those pages). The emoji mode re-introduces the combined key's pre-§49
emoji function as a dedicated mode of its own - deliberately as a **redundant second** entry point
beside the always-visible emoji button in the swipe-up extra row (§14, R-01), which keeps needing no
setting of its own since it costs no keyboard-row space while closed. Because the panel can now be
opened while the extra row is closed - and a closed row cannot be re-opened while the keyboard view is
hidden - opening the panel always brings the extra row with it, and the row cannot be closed while the
panel shows, so D-472's return button stays reachable for exactly as long as the panel is showing.

**Emoji search (D-317):** a dedicated magnifying-glass tab in the emoji panel's own tab bar (alongside
the favorites tab and the category tabs) starts a live text search over every bundled emoji's own search
terms in all installed languages plus English (D-703 below), so a colloquial term (e.g. English "poop") and
a formal one (e.g. German "Kothaufen") both find the same entry. Tapping it leaves the emoji panel's own
grid and switches back to the ordinary letter keyboard for typing, with the live matches shown where the
suggestion bar's ordinary word suggestions normally appear (S-01's own "the bar's slot can show alternate
content" precedent, alongside Autofill/credentials) - keys typed while searching never reach the actual
document; only Space, Backspace and letters/digits/punctuation are active (no long-press popups, no swipe
gestures, no symbol layer) while search is active. Tapping a result commits it exactly like an ordinary
emoji-panel tap and leaves search mode; a dedicated cancel button next to the suggestion bar, and Enter, are
the two other ways back to ordinary typing - search mode is also defensively cleared whenever the field
itself is left, so it can never carry over into the next field. The search tab itself is a plain glyph
since the D-666 reorg's §8 rework: D-318's original visible button frame was deliberately reversed
(the D-451 precedent of a legitimate later reversal) once the selected frame became the tab bar's
only emphasis signal - a second, always-on frame beside the one selected tab read as "another
selected category". D-318's other half is untouched: the query typed so far is
always shown as its own pinned, italicised, non-tappable
chip at the left of the result list (even while still empty, right when search mode is entered), so search
never runs with no visible feedback of what has been typed.

**D-703 (multilingual emoji search).** The terms of a language come with its language pack (`emoji.tsv`, data level 3); only English is
built in. A pack without the file adds nothing. The best match decides the order: a chip word (D-682) equals the query, a term equals it, a
word inside a term equals it, a term or word starts with it, and from three letters on it occurs inside a word. Within a step an emoji
whose name contains the word comes first, then the active language, the others and English, then the order of the dataset. Case,
accents and umlauts do not matter; with German installed "ae", "oe" and "ue" count for the umlauts too, and Serbian is found in both
scripts. Of several words each has to match. If nothing but a match inside a word is found, the base form from the dictionary is searched
("Glückwünsche" → "Glückwunsch"). Each emoji appears once, in the remembered skin tone; emoji with two different tones are not found.
At most 100 results are shown. The terms are loaded when the panel opens and released when panel and search are closed.

**Returning to the keyboard (D-472):** the panel's own tab bar no longer carries a back button - see R-01's
own D-472 addendum for where it moved.

### L-04 - Enlarged Backspace
The backspace key is widened relative to the Gboard default (recommended ~10%) to reduce mis-hits. The
additional width is taken from its neighbours within the third row and is independent of the bottom-row
layout. The exact proportion is user-configurable (C-01). The chosen typing style (T-04) pre-selects
whether the extra width favours the backspace side or the Shift side by default, matching which hand/finger
is expected to reach that corner.

D-361 ("Sticky Backspace", default **on**, toggle in the Key Behaviour settings category): fast Backspace
activity temporarily biases key resolution toward Backspace itself for whichever key currently sits next to it, so a
mistimed re-tap in a fast series does not land on a neighbour (Enter being the reported case) instead. A tap in the
portion of that neighbour nearest Backspace, within the sticky window, resolves to Backspace; the neighbour's own far
portion stays normally reachable. The neighbour itself is never a fixed, per-language list - it is derived from the actually
rendered key layout each time, so this holds unchanged on every surface (letters, symbols, calculator, ...) and
every language's own geometry. The sticky window reuses the double-tap delay setting's own current value
rather than a separately tuned duration of its own.

**D-702 (the zone grows with the series).** The portion is not fixed: after one Backspace the zone is off, and every
further one within the window enlarges it, to 5, 15, 30 and at most 45 % of the neighbour key. A pause or any other key
sets it back to off. A **redirected** tap, one that would have gone to another key without the zone, deletes and keeps the
window open but makes the zone one step smaller, so typing on after a fast series gets through after a few taps instead of
deleting on and on. Enter is guarded with at least 15 % from the first Backspace on, since a mistap there can send a
message, but not right after a redirected tap. Holding Backspace lets nothing grow; after it only Enter is guarded. The
diagnostic log names the step (`stickyLevel`) and the key a redirected tap was taken from (`redirectedFrom`).

### L-05 - Secondary Symbols via Long-Press (AltGr-Style)

**D-509 addendum - the corner model (the Alt-Belegungs-Reform's foundation).** Every key carries up to two
corner glyphs: a RIGHT corner (the legacy `hint`, the release default) and a LEFT corner (`leftHint`). One
rule for every layout: the right corner is what a plain long-press release commits; a key with only a left
corner commits that instead. A dual-corner key's own popup is its corner pair as explicit straddle data
`[leftCorner, extras…, rightCorner]`, with the right-corner cell pre-selected (D-510's placement, below).
The "more alternatives" triangle (D-98) is corner-aware: it only fills a corner slot no real corner glyph
occupies.

**D-510 addendum - the drift-gated clamp replaces D-282's unconditional reversal.** The passage below
described the pre-reform behaviour. Since D-510, a right-edge overflow no longer reverses the popup order
outright: the row shifts left by exactly the missing pixels as long as the pre-selected cell's centre stays
within the pressed key's own horizontal bounds (the o key's fix: natural order kept, so the extra cell lands
to the RIGHT of the pre-selected one, away from the left index finger's smear path). Only when even that
drift would push the pre-selected cell past the key's left edge does D-282's own reversal remain the last
resort (the p key keeps its observed shape: π over the key, Greek letters growing left). Single-cell rows
are never reversed - the plain clamp they always had is the same position the drift produces.

**D-510 follow-up (device-corrected, v1.2.103/104) - the corner row keeps its corners over the host key.**
The first implementation had left-aligned the corner row at the key's left edge, which pushed the trailing
cells far from the host. As placed on the device: with at most ONE extra (two or three cells) the row is
CENTRED over the key - the left-corner symbol lands over the key's left half, the right-corner symbol over
its right edge, the extra in between; at a screen-edge overflow the row grows fully away from that edge and
the extra flips to the far side so both corner symbols stay near the host: at the left edge it trails
behind the right corner (the `1` key's `~ ¹ !` shows as `~ ! ¹`), at the right edge it leads ahead of the
left corner (the `0` key's `= ⁰ )` shows as `⁰ = )`) - the release default stays the right corner in every
order. With TWO OR MORE extras (four or more cells) they cannot all fit between the corners over the host;
so the row GROWS toward the screen centre (a key in the left half grows right, a key in the right half
grows left): the FIRST extra stays in the middle between the two corners directly over the host, the
remaining extras attach on the grow side, and the placement anchors that middle cell over the key centre -
the `7` key renders as `\ ⁷ / ÷ &` with `/ ÷ &` directly over the host (slash left, division sign centre,
ampersand right) and the backslash/superscript hanging left; the `2` key mirrors it as `" ' @ ² ₂`
growing right. **D-526 superseded this wide case (and the brief D-525 symmetric interleave)**: the
corner pair stays CENTRED over the host key in every arrangement - exactly where the two-symbol popup
puts it - and from the third symbol on the extras queue OUTWARD around it, alternating right-first
(the `7` key as `\ / & ÷ ⁷` with `/ &` centred over the host, the `2` key as `² " @ ' ₂`); a side that
has run out of room at the screen edge receives all remaining extras alone (the `1` key keeps
`~ ! ¹`, the `0` key keeps `⁰ = )`). See L-05's D-519..D-527 addendum.

Frequently used symbols are placed as secondary characters on letter keys, reachable by long-press and shown
as a small hint glyph in the corner of the key - analogous to the AltGr labels on a hardware QWERTZ
keyboard. The default mapping is now per-language (D-281) rather than one single set for every language: it
ships as data alongside the dictionary (bundled for English, part of the language pack for every other
language - see `AdaptKey-Language-Contribution-Guide.md`), precisely because a set tuned for German
(umlauts/ß on their own keys) is not what a language without those characters needs. German's own mapping -
still the fallback used whenever no per-language set is available - remains: `@`/Q, `€`/E, `#`/H, `-`/M,
`+`/N, `°`/D, `×`/X, `÷`/C, `/`/V, `*`/B, `ƒ`/F, `π`/P, `ä`/A, `ö`/O, `ü`/U, `ß`/S, plus a Greek-letter popup
(`α β γ δ λ ω`) and a second alternative on `O` (`ö` then `Ø`) - Greek itself does not use this mechanism at
all, having its own accent system instead (§4/G-01). Symbols already carried by the number row (L-06) - such
as `/` and `&` - are not duplicated here. Keys with more than one secondary alternative show a full popup
(horizontal, centred over the stem key, growing into available screen space), not just a single-tap hint; a
key with several alternatives but no natural single hint glyph shows a small corner "more alternatives"
triangle instead. Whenever the popup would run out of room to grow towards one side (a key near that edge of
the row) it is drawn reversed instead (D-282), so the key's own primary glyph still ends up nearest the
finger rather than pushed away by the clamp - determined dynamically from the actual popup width and the
key's own screen position, not by which specific key it happens to be, so this holds for any key's popup
regardless of what a language pack's own data puts on it. The popup tolerates a small amount of finger
movement during the hold without cancelling or mis-selecting - D-108: as long as the touch stays inside the
pressed key's own bounds; D-380/D-437: a smear that *does* leave the key's own bounds (e.g. into the inter-
key/inter-row gap, reported as an intermittent failure on the `o` key specifically) still does not cancel the
hold either, unless it has already travelled far enough to plausibly become a genuine swipe - the same
distance a release would need to actually trigger one (§4's own G-01/G-02/field-gesture thresholds). A smear
that never reaches that distance has nothing more sensible to become than a held key, so the popup opens
regardless of the finger no longer being over the key by the time it does; only a smear already clearing a
real swipe's own required distance still cancels the hold in favour of that swipe. D-497: a pack's
`hints.tsv` value may carry comma-separated **variants** (`e=ę,ė`) - such a key becomes a real popup like
the compiled-in cases above, with the first variant as its corner hint and pre-selected popup cell (the
base letter itself is deliberately not among the variants: a plain tap types it, the popup exists for the
variants). Lithuanian closed the reported "ė unreachable / ū missing" gap first, and the D-497-followup
round rolled the same shape out to every diacritic-rich pack - Czech ě/ů, Slovak ä/ô/ĺ, Croatian/Bosnian
ć, Polish ź, Estonian ö, Hungarian ö/ő and ü/ű (the one 3-variant case), Romanian â, Danish/Norwegian æ,
Swedish/Finnish å, Portuguese, Italian, French - so a language's full native alphabet is reachable from
the base keys without holding for anything. The mapping is always the
active language's own default; it is not user-configurable (D-301: a former per-key override editor combined
incorrectly with the per-language default above, silently reintroducing cross-language hint bleed the moment
any single symbol was customised, so the override layer was removed entirely rather than fixed).

**D-614 addendum - the alt-popup selection hysteresis (user request, 2026-11-30).** Within an open multi-entry
popup the selection itself becomes hysteretic, on top of the smear tolerances above: the finger must penetrate
deeper than a configurable threshold past the selected cell's shared boundary (measured into the neighbour's
own span, not as total travel from the touch-down point) before the neighbouring entry is selected - the light
smear of a held long-press keeps the release default selected, while a small but deliberate move still reaches
the neighbour. The way back to the cell just left always needs only half the threshold (hard-wired 2:1,
deliberately never a second setting), and a fast sweep across several cells resolves hop by hop, each hop gated
by its own boundary, so the selection lands on the deepest cell the finger genuinely reached. Slider
`d614_alt_popup_hysteresis_dp`, 4-24 dp, default **12** (comfortably above the ~8 dp system touch slop the
D-198 gate already demands, well below a deliberate neighbour-bound slide of the ~40 dp-minimal cells); the
D-520 alternating popup's no-cell sentinel resolves only past the same threshold measured from its anchor
cell, so a straight release still commits the corner default. Single-entry popups need no guard - with no
neighbour there is nothing to mis-select.

**D-512/D-513 addendum - the reform's letters page, and the base+delta union merge.** The letters page's
corner assignment is the reform's §3 base map, explicit per key: `d` carries `°` as its left corner with `$`
as the new release default (° was), `n` carries `(` left with the universally-added `ñ` right (the plus that
used to live there moved to the digit row), `m` is left-corner-only `)` (so it releases `)`), `s` carries `*`
left beside its `ß`/`š`/`ś` right corner (the one operator rescued from a hidden number row), the geometry's
first third-row key (`y` QWERTZ, `z` QWERTY, `w` AZERTY - screen-stable as a slot) carries `+` left and
gains a long-press it never had, `v`/`b`/`c` are freed entirely (no corners, no popups - their `/` `*` `÷`
live on the reformed digit row, `×` stays on `x`), and a dedicated apostrophe key sits right of `l`
(QWERTY/QWERTZ) or right of `m` (AZERTY) - D-524: single-cornered with `"` as its right corner and
release default (the reform's original `" | '` pair made the apostrophe its own long-press release
default, re-committing what a plain tap already types; now a long-press commits the double quote
directly). A language's own letter always
wins its key's right corner (pl ń / cs ň / lv ņ take n's corner with ñ demoted to the popup's first extra;
their `+`-slot and other letters keep their corners too).

**D-515 addendum - the apostrophe key is gated for the non-English layouts (default off).** The English-style
QWERTY arrangement always shows the `'` key; on QWERTZ and AZERTY it appears only when the Layout-category
switch ("Apostrophe key", `d515_apostrophe_key`, default **off**) is on - a German/AZERTY middle row keeps
its canonical length unless the user opts in, since the changed home row is exactly what a German-speaking
community would take against the reform. The switch is Layout-category-scoped and rides in backups.

**D-544 addendum - the apostrophe is an ordinary word character.** Since the key has a home of its own
(D-512/D-524 above), its character is treated exactly like a letter everywhere a word's extent matters -
it is **never a commit character**: a plain tap on the letters surface composes into the current token
(a leading one too, so the elision shape "'s ist" composes as one fragment) instead of finalising it the
way punctuation does. It participates in autocorrection and suggestions as a plain character of the token
(the same edit-distance budget, cost weights and candidate search as any letter - a learned "ist's" is
reached from "ists" (apostrophe forgotten) and from "ist'x" (slipped letter) alike, and typing "ist'"
still completes to the whole form), and the learning gates accept it, so contracted forms are learned and
counted as whole words ("ist's", "geht's", "sieht's" - none of which any bundled dictionary carries, so
learning is the only way they become known). Word-boundary semantics agree: a caret reclaim and the
backspace-absorb check keep "ist's" in one piece (WordExtent's word-character run = letters + the plain
apostrophe, the shared definition every consumer reads), and the mid-word composing-colour check counts
it too. Deliberately unchanged: an apostrophe reached through a long-press popup (e.g. the `2` key's
D-382/D-417 extra) or the symbol page still commits as a delimiter - that is the genuine quote use, not
word formation; and D-378's opener/closer exclusion (the apostrophe is neither) stands. A bare
apostrophe-only token is never learned (every learned word must contain at least one letter).

**D-688 addendum - Turkish names with an ending.** Turkish attaches the endings of a name after an apostrophe: "Ankara'da" (in Ankara). No
dictionary can list them, so the language's rules recognise them (`TurkishNameEndings`): such a word is neither corrected nor split, it gets
the capital its name has in the dictionary, and from the apostrophe on the fitting endings of a known name are offered, the most common
first. While correcting, a foreign name may have any ending ("Mary'nin", "Stockholm'e"), since that depends on how it is spoken.
Turkish and Azerbaijani words are looked up with their own pairs of letters, I/ı and İ/i: "Irak" is "ırak" in the dictionary, not "irak".

**D-519..D-527 addendum - the currency key on the special-characters page, the ampersand and caret on the
letters page, the apostrophe key's corner, and the confirmed wide-popup arrangement.** The mechanisms from
the layout rounds (the D-520 attempt that first put the currency on the d key was reverted by D-523 - the
letters page is back to the reform's exact data, and the currency key lives on the special-characters page):

- **D-523 (the currency key, on the special-characters page's shifted-symbols row).** The row's own `$`
  position is the currency key: its identity IS the system region's currency symbol, resolved by
  `CurrencyLocale` from the locale's REGION component (curated country table > JDK short symbol >
  currency-code fallback > euro; the D-92 device-system-locale precedent) - a §53 [KeyCode.TEXT] key
  whose label commits verbatim on a plain tap, so the two-glyph "Fr"/"R$" primaries work. Its long-press
  popup is exactly the world's ten most relevant currencies minus the primary
  (`CurrencyLocale.RELEVANCE_ORDER`: $ € ¥ £ ₹ ₩ ₽ ₺ Fr R$, glyph-deduplicated - ¥ covers Yuan/Yen, $
  every dollar sign) in the dedicated alternating arrangement: the ANCHOR cell (the most relevant other
  currency) sits directly over the key and the rest alternate left/right around it in relevance order
  (German: dollar above the key, yuan immediately left, pound immediately right). The primary
  deliberately has NO popup cell ("darf nicht im Popup enthalten sein"), so this popup carries no
  pre-selected cell: a straight long-press release commits the key's own symbol (the view's sentinel
  fallback), and only a genuine slide selects and commits a cell (`Key.alternatingPopup` is the view's
  placement flag; `HorizontalLongPressPopup.alternatingRow` the pure placement). The plain `$` stays
  reachable one slide away (the popup's anchor cell for every non-dollar region) and on the number row's
  4-right-corner. "Fr" is excluded from the word-text case machinery (`AlternativeScript`'s symbol
  words) so Shift/Caps never uppercase it and it commits verbatim.
- **D-521 (the ampersand).** k joins the base map with `&` as its right corner - redundant to the number
  row's 7-right-corner &, which stays put (C-09's hidden-row motivation). A pack owning k keeps its own
  letter as the release default, the universal base symbol appending to its popup per the standing
  union-merge rule (German's own pack data carries `k=&` as of version 51 for base-map parity).
- **D-522 (the caret slot).** The reform's second geometry-stable slot beside the + slot: the top-row
  key sitting under the number row's 6 (`z` QWERTZ, `y` QWERTY, `y` AZERTY) carries `^` as its LEFT
  corner - deliberately the left one, so a language letter owning the right corner (cs z=ž, fr y=â,
  pl z=ż,ź) keeps it as the release default, while a key with no right corner (German/English z/y) makes
  the lone left corner its release default. The number row's 6-right-corner ^ stays.
- **D-519 (page 2 row 1).** The special-characters page's row 1 leads with the tilde now (see L-08).
- **D-524 (the apostrophe key).** Single-cornered with `"` as the right corner and release default (see
  the D-512/D-513 addendum above): a long-press commits the double quote directly - the reform's
  original `" | '` pair made the apostrophe its own long-press release default, which re-committed what
  a plain tap already types.
- **D-526 (the confirmed wide-popup arrangement).** A dual-corner key's popup keeps the CORNER PAIR
  CENTRED over the host key in every arrangement - exactly where the two-symbol popup puts it (the
  left-corner cell over the key's left corner, the pre-selected right-corner cell over its right
  corner). From the THIRD symbol on, the extras queue OUTWARD around that pair, alternately: the first
  extra immediately RIGHT of the pair, the second immediately LEFT, the third right again outside the
  first (`HorizontalLongPressPopup.cornerRowPlacement`; the `7` key renders as `\ / & ÷ ⁷` with `/ &`
  centred over the host, the `2` key as `² " @ ' ₂`). When one side has run out of room (the screen
  edge), all remaining extras queue only on the other side - the `1` key keeps `~ ! ¹` and the `0` key
  keeps `⁰ = )`, the same shapes the old edge flips produced, now as the general rule. The release
  default stays the right-corner cell in every arrangement. (Supersedes the D-510 grow split and the
  brief D-525 symmetric interleave.)
- **D-527 (the currency key's paint).** The currency key is a §53 [KeyCode.TEXT] key - the only reason
  is the two-glyph primaries - and TEXT keys otherwise wear the special function-key styling (the
  muted background of sin/deg/ABC/www.). The key opts out via `Key.specialStyling = false` and paints
  like any character key: an ordinary symbol key in role, no grey.

**D-605 addendum - the operator relocation round (user request, 2026-11-29).** The letters page's
operator corners move to where the frequency is: `f` releases `*` as its right corner - deliberately
no longer semantically derivable, simply frequent - and its former `ƒ` function-symbol corner moves to
f's LEFT corner in exchange, so f is a dual-corner straddle `[ƒ | *]` with the star as the release
default; the star leaves s's left corner with the same round (s releases its `ß` directly again). The
D-512 §2.8 `+` slot (the first third-row key: `y` QWERTZ, `z` QWERTY, `w` AZERTY) is retired - the
plus rides `c`'s LEFT corner as per-key data now (c sits at the same third-row position in all three
Latin geometries anyway): on a key with no pack letter (German/English c) the lone left corner is the
release default and commits `+` directly on a long-press, while a pack letter (fr ç, cs č, tr ç,
pl ć...) keeps its right corner/release default with the `+` as the popup's first cell - the user's
explicit corner call. `-` joins `g` and `/` joins `v` as RIGHT corners, both redundant to the comma
popup (which keeps them, as do the digit row's 6/7-left corners; `×` on x, `÷` on the 7-middle and
`&` on k are unchanged, `b` stays freed entirely). The reach-across-languages half: every overlay
pack's `hints.tsv` carried `f=ƒ` as a verbatim copy of the OLD base right corner - left in place, the
union merge would have kept the ƒ as the release default and the reform would never have reached
these languages - so the stale copy drops from every carrier: 24 pure drops, de via its exact
base-parity rewrite (`f=*` added, `g=-`/`v=/` with it; `c` stays out of the hints data - its `+` is
code-side), 25 packs bumped (de 60→61, all others +1), archives rebuilt and verified by reading the
hints/version stamps back out. lv's own `f=„` low-quote typography (Latvian quotes read
low...high) is never a base copy and keeps its corner, the base star appending to its popup; the
non-Latin layouts (Greek, Cyrillic, Azerbaijani) receive no letters-page reform data (§2.12) and are
untouched, as is az's own pack data. A language-letter rot-guard pins the drop for every overlay
pack (`merged f == *`), mirroring the D-513 §7.5 retirement pins.

**D-727 addendum - brackets in the popups (user proposal, 2027-01-01).** The square and angle brackets join the popups that
already hold the round ones, always on the outside, so the cells known before keep their places and a straight release
types what it did before (bold): `9` shows `< [` **`(`** `⁹`, `0` shows `> ] ⁰ =` **`)`**, `n` shows `< [ (` **`ñ`**, `m` shows
**`)`** `] >`. They are in no corner, and `m` shows no triangle either, so its `)` stays easy to read. Three rules carry this:
- `Key.extraSides` keeps a popup cell on one side of the corner pair instead of the D-526 alternation: `[ <` left, `] >` right.
  Where that side has no room, the cell goes to the other one, as on the `0` key at the right screen edge.
- A popup that contains the key's own corner glyph pre-selects it, wherever it stands in the row (`9`).
- A row that overflows at the right edge keeps its order as long as the key's centre is still on the pre-selected cell. On
  screens narrower than about 400 dp `m` therefore turns around to `> ]` **`)`**.
On `n` and `m` the brackets belong to the left corner and stay whatever letter a language pack puts there (Polish: `< [ ( ń ñ`).
The Azerbaijani letters have no such corners; Greek, Cyrillic and Azerbaijani get the brackets on `9` and `0` only.

**D-728 addendum - curly brackets in the popups (user proposal, 2027-01-01).** For typing code, `{` and `}` join the same four
popups, between the square and the angle bracket, the order of the symbols page. This replaces the rows above: `9` shows
`< { [` **`(`** `⁹`, `0` shows `> } ] ⁰ =` **`)`**, `n` shows `< { [ (` **`ñ`**, `m` shows `> } ]` **`)`**. With four cells the
row of `m` has no room on the right of any phone in portrait, so it turns around there; on a wide screen it is **`)`** `] } >`.
Sides, pre-selection and the missing triangle on `m` follow D-727.

Operationally this is a compiled-in universal BASE (the reformed German map, right corners + the per-key
left corners as code) plus every pack's `hints.tsv` as a DELTA, merged by UNION - not the pre-reform
whole-map replace: a delta entry's first variant becomes the right corner with the remaining variants as
first extras and the base value appended last when genuinely new (`e=é,è,ê,ë` merges to
`é è ê ë €`), an EMPTY value is an explicit removal (`a=`), and the four German umlaut letters (`ä ö ü ß`)
never append over a key the language owns (L-05's own per-language rationale). English's whole delta is four
removals (`a=;o=;u=;s=` - it gains no umlauts, §2.10), German's file is the base map itself; the
non-Latin layouts (Greek, Cyrillic, Azerbaijani) receive no reform data at all - only their digit rows
moved (L-06's D-511 note). Together with L-03 and L-06 this removes the need to switch to `?123` for most
everyday input.

### L-06 - Persistent Number Row
A dedicated number row (`1`-`0`) is shown at the top of the alpha view by default and can be toggled off in
Settings (C-09). D-511: the row is the Alt-Belegungs-Reform's dual-corner row - each digit carries a RIGHT
corner (the US shifted row `! @ # $ % ^ & * ( )` on `1…0`, each also its digit's release default - "US holy
cows stay put") and, where assigned, a LEFT corner (the German-QWERTZ survivors `~ " § =` plus the math
singles `+ - /`), with `÷` as the row's one middle glyph on `7` (the accepted ×÷ split: `×` stays on `x`).
The release-default shifts against the old German-QWERTZ row: `2 "→@`, `3 §→#`, `6 &→^`, `7 /→&`, `8 (→*`,
`9 )→(`, `0 =→)` (`1`/`4`/`5` unchanged); slide-left now delivers `" § =` and the math singles `+ - /`.
It behaves like an ordinary key row (full height, its own long-press popups): a dual-corner digit's popup is
the corner-aligned straddle `[leftCorner, extras…, rightCorner]` - e.g. `2` = `" ' ² ₂ @`, `7` = `/ ÷ \ ⁷ &` -
while the right-corner-only digits (`4`/`8`/`9`) keep the pre-reform `[corner, superscript]` shape with the
corner pre-selected. D-382: the `2` key additionally offers an apostrophe (`'`) and its own subscript (`₂`)
as extras - D-417's order kept (apostrophe ahead of the superscript, subscript last). D-498: the `7` key
still carries the backslash, with the middle `÷` inserted ahead of it. The superscript/subscript
alternatives (D-105) all stay. D-314/D-498/D-511: all six layouts share one number-row builder by
construction, so Greek/Jcuken/Serbian/Azerbaijani/AZERTY ride along - the reform's row is universal
(§2.12), the non-Latin layouts' LETTER pages are not. C-09 governs only the main letters page; the dedicated URL-mode and email-mode
bottom rows never show
a number row at all, and symbol page 2 (§15) always shows a digit row regardless of C-09, as a guaranteed
fallback when the main row is off (that page deliberately keeps the PRE-D-511 symbols - nobody reaches it
to long-press things).

D-554: C-09-off users get the main letters page's row back by gesture - a §14 upward swipe on the letters
surface temporarily reveals it (an ordinary C-09-on row in every respect; cleared again by §14/G-03's
close paths and the fresh-field reset, never persisted, never backed up).

D-674: the row's 0-left `=` is the calculator evaluation's door into ordinary prose fields - see L-07's
own addendum for the whole mechanism.

### L-07 - Calculator Layer
A dedicated calculator layout is reachable from the symbol pages (§15): a 4×4 digit/operator grid with a
persistent right-hand column (backspace, space, currency glyph, `ABC`, Enter), plus `sin`/`cos`/`tan`/`log`
and `deg`/`rad` keys. D-394: the digit block reads `1 2 3` / `4 5 6` / `7 8 9` / `0` top to bottom - the
now-converged phone-style order - rather than the calculator-style `7 8 9` / `4 5 6` / `1 2 3` / `0` order it
originally shipped with; the operator column (`+ − × ÷` top to bottom) and every other key's row position are
unaffected by this mirror. The minus key's sign flips via long-press. D-498: the `÷` key's popup offers
`/ \ ÷ :` (the backslash directly after the slash; `÷` itself stays pre-selected by value). Currency glyph
and decimal/thousands separators are resolved from the device locale. D-717: the decimal separator key has the
plain apostrophe `'` as a fixed left corner (1'250, 6'); its right corner, the release default, stays the
thousands separator. The sign flip takes a number with `'` or `’` directly between two digits as a whole.

D-720: in number, phone and date fields the minus key writes the plain hyphen `-`, as Android's filters drop the typographic
`−` there; the sign flip uses the hyphen in number fields only, as in a phone number or a date it is a separator. In a number
field the region's decimal separator is written first, and if the field drops it, the full stop follows, so the comma key
always gives a decimal point the field accepts. The thousands separator is never replaced: where the field drops it, as with the Swiss apostrophe, 1'250 becomes 1250. No space is ever put in front of a
digit in a number field. A field that takes the comma at first and removes it later on its own cannot be recognised.

D-674: the layer's `=` — and the number row's 0-left `=` (L-06's own corner, the door that carries this
feature into ordinary prose fields) — is the calculator evaluation's explicit trigger now. Every commit of
a bare `=` runs through one handler that first commits the character verbatim (nothing is ever withheld; a
literal `=` needs no fallback path) and then walks the term boundary backwards from the caret over term
tokens only (`MathTerm`, the `SignFlip` precedent): digits plus the CalculatorLocale decimal separator,
the operators `+ − × ÷ / ^` (both minus forms; `^` the one operator reachable from the number row's 6-left
corner), parentheses, `π`, `√` (prefix), superscript digits as postfix powers, `%` (postfix ÷100, the
Gboard/Samsung convention, deliberately NOT the additive reading), `°` (a degrees annotation: "90°" prints
90, while "sin90°" converts regardless of the mode), spaces between tokens, and the six lowercase
function/angle words `sin cos tan log deg rad` — a letter run joins the term only when it fully segments
case-sensitively into that vocabulary ("degsin30" parses, the deg/rad keys committing their labels
verbatim, while "blog", "radar", "tangent", "logic" and the capitalised German "Rad" reject). A term
without math intent ("42=", "Blog 100 =", the "30" a time pattern walks down to) stays literal with no
chip and no message; a parseable term evaluating to ÷0/∞/NaN arms the error chip (one localized string).
Valid results arm the additive suggestion-bar chip: the tap inserts the formatted result right after the
committed `=` — whitespace typed behind the `=` is kept as-is and nothing extra is added, otherwise one
space is mirrored exactly when whitespace sat immediately before the `=` ("12+34=" → "12+34=46",
"12 + 34 =" → "12 + 34 = 46"). The chip survives spaces typed behind the `=` and whitespace-only
backspaces (its label re-renders with the live whitespace run) and dies on any non-whitespace keystroke
behind the `=`, a backspace past the `=` or into the term, a caret move away, a field change, or a fresh
`=`; every render and the tap itself re-derive the anchor from the live document, so a stale render can
never commit. Grammar precedence, tightest first: postfix (`² ³ ⁿ % °`), `^` (right-associative, binding
tighter than unary minus: "-2^2" = -4, "2^-3" legal), unary minus, implicit multiplication (a value
followed by π, `(`, `√` or a function: "2π", "3(4+5)", "2sin30" — never a bare number), `× ÷ /`, `+ −`;
trig defaults to degrees (the angle-unit key's own label) with a last-wins `deg`/`rad` token; results
format per CalculatorLocale at 12 significant digits with float noise stripped (0,1+0,2 → 0,3), integers
without a fraction and ASCII-minus negatives, no scientific notation (documented limit). Nothing learns:
neither terms nor results reach the dictionary, touch model or n-grams, the six function tokens never
learn anywhere, and no A-07 window arms (the insertion is plain committed text, deletable by ordinary
backspace). Field gates: login/URL/no-suggestions fields and password fields keep the bare verbatim `=`
and never show the chip (D-650's hygiene); with C-09 off the letters page has no `=` at all and prose
simply lacks the feature (accepted dependency). Explicitly out of scope: variables/memory/ANS, factorial,
ln and log bases, scientific notation, currency glyphs or thousands separators inside terms (they end the
walk), ASCII `*`/`&`, any implicit detection (without a deliberate `=` nothing ever evaluates), and any
setting.

D-718: a character that ends the walk directly between two digits offers no chip at all, if it is one of
`.` `,` `'` `’` `*` `:`. It is part of a number or a calculation there, and evaluating only the rest gave a
wrong result ("12+3.5+2=" with a German system region: 7; "1'250+1=": 251; "3*4+5=": 9). Spaces around a `*` or on
both sides of a `:` make no difference ("3 * 4+5=", "10 : 2+3="), a line break does. For `*` it is enough that a
value ends before it ("2*(3+4)=", "(1+2)*3+4="). Punctuation of the
prose before a term still just ends the walk ("Das sind. 5+2=" and "Teil 3: 5+2=" offer 7).

### L-08 - Catch-All Symbol Page
A second symbol page always shows a digit row plus shifted symbols as a guaranteed fallback for when L-06's
main-page number row is disabled. D-531: this page is the letters page's own `!?#` destination now (the
reform's "Sonderzeichen-Seite"), and its bottom-row key is the `?123` number-layer toggle (was `ABC` - back
to letters goes via the number layer's own ABC, or a swipe), completing the D-531 chain
`letters → this page → number layer → letters`. D-498: the shifted-symbols row's own `/` key carries `\` as its single
direct-commit long-press hint - the slash is a primary key here, so the backslash lands next to it as a
hint rather than a popup cell. D-519: the page's first row now leads with the tilde - the euro key that
used to sit there (with its own common-currency popup) is gone, while ~ keeps its other homes (the number
row's 1-left corner, page 1's row 1) and gains this direct-tap one, this page being the guaranteed
fallback when the main number row is hidden. D-523: the shifted-symbols row's `$` position is the
currency key now (see L-05's D-519..D-525 addendum) - the region's own currency symbol as the key's
identity (a §53 TEXT key, committing verbatim on a plain tap), the world's ten most relevant currencies
minus the primary above it in the alternating popup arrangement, and the plain `$` itself one slide away
in that popup (its anchor cell for every non-dollar region) plus on the number row's 4-right-corner.

---

## 3. Touch Capture & Learning Model

### T-01 - ACTION_DOWN as the Canonical Tap Point
The initial contact point (`MotionEvent.ACTION_DOWN`) is used as the authoritative tap coordinate. Subsequent movement up to `ACTION_UP` does not influence key resolution and does not trigger implicit swipe behaviour.

### T-02 - Retroactive Character Correction
The most recently entered character is held in composing state until sufficient context is available (e.g.
the start of the next word). If context subsequently points to a more probable neighbouring character, the
entry is corrected via `setComposingText`/`commitText`. The raw touch coordinate is retained until the final
decision is made. This extends to a raw-coordinate fallback: while composing, the token's own retained raw
taps are walked and the geometrically nearest neighbouring key is considered live, not only at commit time.

D-432: the live, mid-word preview chip for this fallback is gated the same way A-13's own gate was corrected
(D-431) - a coincidental last-resort wide-fuzzy dictionary match (A-09) must not hide it either. The actual
silent correction applied at commit time was never affected by this - it has always used its own, separately
and more tightly gated condition (nothing found by the ordinary, close-cost autocorrect search) - only the
live chip previewing that upcoming correction while still typing could go missing.

D-473: **the silent commit-time correction previously applied its first known-word respelling**
**unconditionally whenever the typed token was itself unknown, bypassing every other correction mechanism's**
**prefix-shift protection entirely.** Real report: `"anspringen"` (absent from the dictionary) silently
corrected to `"abspringen"` - a genuine prefix-changing substitution (`"an-"` -> `"ab-"`) the ordinary
edit-distance search already correctly declines. Fixed with real weight given to the touch evidence itself,
not merely a borrowed cap: each candidate now also carries the exact gap between the touch model's own score
for the key actually resolved and its runner-up at that tap (previously computed only to *rank* candidates,
then discarded). A non-negative gap - the touch model's own top pick for that exact tap already disagreed with
what was resolved - is direct evidence about which key was actually pressed, not a guess from spelling
closeness, and is trusted past the ordinary prefix-shift caution; this app's own founding touch-evidence
signal (T-01/T-03) earns real weight for the first time here. An ordinary (negative) gap keeps exactly the previous ratio-based protection for an already-known
typed word, and gains the same `prefixShiftsAway` cap every other correction mechanism already has for an
unknown one.

D-039-followup: **a real typed word is protected (A-01) whatever the gap says** - `"ich"` was silently replaced by
`"och"`. This covers known words and the inflected forms only the form layer knows (D-688); as everywhere, a known
word gives way only to a dramatically more frequent one. The gap itself was an artefact: the tap was scored again
with the model's general 0.5 offset cap, while the original resolution had used the tighter direction-specific
ones, so the same tap could go to another key. Both now score the same candidates
(`AdaptKeyboardView.charResolveCandidates`), and a non-negative gap has become rare.

D-722: **a word typed in capitals is never replaced here either** (§40) - `"FSA"` silently became `"GSA"`, which the German
dictionary knows with a frequency of 8. In lower case, an acronym as the target needs the same evidence as a changed prefix, so an
ordinary gap no longer turns `"fsa"` into `"GSA"`.

### T-04 - Typing Style (Explicit Selection, Load-Bearing for T-03)
The typing style is **not** auto-detected from taps - it is chosen explicitly in the setup wizard or the settings
(K-01) from an ordered list: Both Thumbs, Right Thumb, Left Thumb, Right Index, Left Index (ordered by
real-world prevalence; no option is marked "recommended"). Skipping the picker silently seeds "Both Thumbs"
rather than leaving the model cold. The chosen style directly seeds T-03's per-key offset model: home-row
keys get tight, centred zones; keys further from the typing hand get progressively wider zones with a
directional bias shifting the expected strike point back toward home, reflecting the physical arc of a
reaching finger/thumb ("Both Thumbs" keeps a flat, unbiased spread). This is a load-bearing input to the
touch model, not merely informational - it materially shapes T-03's starting state and is listed before
T-03 here for that reason.

### T-03 - Personal Offset Model
The model learns, per key, **where** the user strikes it, and gives a tap to the key that explains it best: a 2D Gaussian per key
around the expected strike point. Its starting point is the seed of T-04's typing style. (D-712)

- **The size of a zone is never learned.** It always comes from the seed. A learned size made the most typed keys shrink, while
  their rarely typed neighbours stayed large and took their taps.
- **Learning step:** every tap counts the same and moves the strike point by `1 / (min(n, 300) + 25)` of its distance, `n` being
  the key's taps plus the 25 the seed counts as. A few stray taps hardly move a zone, a habit wins over the seed, and old taps
  fade after about 300 newer ones.
- **Stored as fractions** of the key's half-width and half-height, separately for each form of the keyboard (D-716), so the offsets hold for
  every keyboard height and key size.
- **Only the letters page learns** (URL and email mode included). The symbol pages resolve taps by the key areas alone; their keys
  share ids with the number row and the punctuation keys, but lie elsewhere.
- **Caps** bound the offset that is used, not the learned one: 0.5 of the key's half-size in general, 0.3 toward a neighbouring row
  (§43), 0.25 from the bottom letter row toward the space bar, between Enter and Backspace, and between `m` and
  Backspace.
- **Not learned:** T-05-ambiguous taps, taps redirected to Backspace, everything in an incognito field, and everything while the
  user has switched learning off (D-474, §48). A learned tap can be taken back (`unrecord()`): by A-07's undo of a raw-coordinate
  correction, by a claimed glide, and by a mistap corrected at once.

**D-702:** The apostrophe key right of `l`/`m` is seeded narrow (0.35 of a key's half-width) and without a sideways shift in
every typing style, because it is aimed at deliberately; seeded like a letter it took taps inside `l`. A tap redirected to
Backspace (L-04) is not learned. A mistap that is corrected at once - a character, exactly one Backspace, then a key directly
next to the first one, all within 3 s - is taken out of the model again; deleting alone unlearns nothing.

### T-05 - Space/Letter Confusion in the Bottom Row
The boundary between the space bar and the bottom letter row (`c v b n m`) is treated as a high-risk zone for swapped space/letter input - a risk aggravated by the narrower space bar (L-02). Two ambiguous bands are defined:

- **Space-ambiguous tap:** A `MotionEvent.ACTION_DOWN` in the lower edge band of `c`, `v`, `b`, `n`, or `m`. The committed letter may in fact be an intended space.
- **Letter-ambiguous tap:** An `ACTION_DOWN` in the upper edge band of the space bar. The committed space may in fact be an intended letter; the nearest letter key is inferred from the tap's x-coordinate via the offset model (T-03).

Taps in either band are flagged accordingly and their raw coordinates are retained (T-02), so that a later
token-level decision can retroactively replace a letter with a space (A-05) or a space with a letter (A-06).
The band widths scale with the configured key proportions (C-01) and are refined by the personal offset
model. A flagged tap is excluded from T-03's own training data (see T-03).

### K-01 - Initial Calibration / Typing-Style Selection *(skippable)*
On first launch, the user is offered a short setup step: pick a typing style from T-04's list. There is no
sentence-typing exercise - the style choice alone seeds the offset model (T-03). Skipping silently applies
"Both Thumbs"; the model still converges during normal use, just somewhat more slowly. The step can be
repeated at any time from Settings. The touch-zone visualisation screen (§17, T-06) doubles as the result
view after a (re-)selection. It is a step of the setup wizard (§58), where moving on without a choice applies "Both
Thumbs" but never overwrites an existing style or learned touch zones (D-485). Opened from Settings it has a plain "OK" that just closes the
screen (everything is already saved). D-508: the screen also carries the input-tempo profiles (Standard / Deliberate / Quick) below
the style picker - an apply-once action writing concrete values into the delay/swipe settings (see
G-01's D-508 addendum and G-08's; deliberately no persistent profile state, the sliders stay the
single source of truth per the D-301 lesson). Tapping a profile takes effect immediately (a toast
confirms); no confirmation dialog, since nothing already-learned is replaced and every profiled
slider stays individually adjustable afterwards. The same three profiles are reachable any time as a
dialog on the settings' own "Input tempo profile" row.

---

## 4. Gestures

**D-495 addendum - a swipe is one continuous single-pointer motion.** Every gesture in this section is
classified from the displacement between one finger's own contact point and that same finger's release.
A second finger landing while a key-touch is live (overlapping taps - routine in fast rolling/two-thumb
typing) cancels that touch sequence outright: it can commit neither a tap, a swipe, nor a popup
selection, and neither finger's later release may act on the first finger's remembered contact point.
This is what closed the reported "tap `a`, then very quickly SPACE → the page flips to numbers/symbols"
and its vertical twin "fast top-row/bottom-row typing dismisses the keyboard" - two separate taps could
compose into one field-swipe displacement. Additionally, a release from a sequence that never moved
beyond the touch slop can only ever be a tap, never a swipe (the continuity gate; real swipes always
deliver move events, including the short G-01).

**D-528 addendum - the overlapped first tap is rescued instead of lost.** The above kill now applies
only to the states that genuinely need single-pointer exclusivity (a fired long-press, an open
alternatives popup, a held backspace, a claimed glide stroke, an already-parked press): a still-clean
tap is **parked** intact - its pointer id, key, contact point, ambiguity and tap record frozen - and
the incoming pointer begins an ordinary press of its own. A parked press commits as a plain tap at its
own finger's lift (never as a swipe; its long-press arm dies with the park), so two fast overlapping
taps now type both letters instead of dropping the first. The swipe mis-composition D-495 closed stays
impossible by construction: swipe classification remains per-press, and every exclusivity state keeps
the full kill. Every outcome is logged (`tapParked` / `dropTap: reason=... refused=...`) - the silent
losses the D-495 era left invisible in field logs are now distinguishable on device, as is the
service-side no-input-connection bail in `handleKey()`. MOVE handling reads the live sequence's own
pointer explicitly, so a parked finger's coordinates can never feed the active press's stroke,
long-press-cancel, or popup selection gates.

**D-535 addendum - the active press's own finger lifting first no longer strands it.** D-528's rescue
handled the parked finger's lift and the last finger's ACTION_UP - but when the ACTIVE (second,
tracked) press's finger lifted FIRST while the parked companion was still down, the release fell
through both branches unhandled: the key stayed pressed indefinitely, and a held backspace's
accelerating repeat (D-07/D-31, by then in its word-deleting phase) kept firing with NO finger on the
key - the reported whole-list wipe (real data loss). The ACTION_POINTER_UP branch now runs the same
teardown ACTION_UP's top runs (long-press arm, backspace repeat, popup, glide stroke, pressed state)
plus the clean-tap commit the press earned (D-528's own "both letters type" promise) - never a swipe
(classifying a swipe inside an overlapped stream is exactly the D-495 hazard; observed motion drops
the action with a log line instead, `dropTap: reason=pointer_up_over_stream`). Parking itself also
clears the parked key from the active-press state, so no stale reference can feed the repeat guard or
the release diagnostics after the rescue.

**D-537 addendum - lost touch UPs are recovered at the next DOWN, and every event's delivery is
logged.** The broken-build logs (§549+§550) showed the conclusive shape: DOWNs processed (rawTap +
haptics, long-press popup haptics on held keys), but not one handleKey line and no exit line for any
release - the UPs were never reaching the view (lost outright, or arriving as a silent system CANCEL
whose log only fires with a parked press present). Every new DOWN then silently overwrote the
stranded press: the letter lost without a trace, the key visually stuck, a held backspace's
accelerating repeat still armed with `pressedKey` still reading DELETE - the whole-list wipe. No
change between the working and broken builds touches event delivery (sdk=37 is an Android preview
build; a system/driver-level cause is plausible), so the response is two-fold: at every fresh
ACTION_DOWN a stranded press is recovered instead of overwritten (`recoverStrandedPressIfAny` - a
clean tap commits as a plain tap, one tap behind; a fired long-press/repeat strand drops; the stuck
key un-presses, the backspace repeat terminates, a fingerless popup dies), and every non-MOVE touch
action is logged at entry (`touchEvent: action=...`), with the silent CANCEL path naming its active
press (`touchCancelled:`) and each recovery logging its own facts (`touchRecovered:`) - so the next
repro names the real delivery pattern (UP present / UP absent / CANCEL) definitively.

**D-538 addendum - the pattern named, and the two-level response.** The 1.3.11 log proved UPs arrive
LATE - paired with the next gesture's DOWN - and a SPACE tap's orphaned press therefore arms the
D-401 cursor-control long-press and the machine eats the next taps (Space untypeable). Response:
`requestUnbufferedDispatch(event)` at every ACTION_DOWN (deliver-as-they-arrive instead of batched -
the sanctioned knob, and exactly right for this per-event self-drawing view), and the stranded-press
recovery runs BEFORE every routing decision, so the next tap normalizes an orphaned space press and
cancels its long-press arm before the ~400-500 ms arm fires in normal rhythm. In cursor mode the
recovery stays a no-op (the arm clears `pressedKey`), leaving the machine's Stage-2 re-touch
untouched.

**D-539 addendum - the degraded mode: no cursor-control arm while UPs are being lost.** A space tap
is the worst case of the lost-UP state (a word boundary invites a pause, the orphaned press arms the
D-401 gesture, the machine eats the next taps, and the caret teleports). Per-field state
(`touchUpLossDetected`, set by any recovery, reset per field): while set, `armCursorControl` skips
arming and commits the stranded press as a tap at the arm moment; a long-press-fired strand commits
too in a recovery (the popup was fingerless), backspace-repeat strands still drop. Healthy sessions
are byte-identical - the flag resets per field and the recovery only runs when the UP failed to
clear `pressedKey`.

**D-540 addendum - THE root cause of the broken round: the declined DOWN.** §546's beginPress
extraction dropped the ACTION_DOWN branch's explicit `return true`; the branch fell through to
`super.onTouchEvent(event)` = false, which declines the gesture - no touch target, no MOVE, no UP
delivered to this view again. DOWNs are still delivered fresh per gesture (their side effects ran:
rawTap, haptics, timer arms - hence rawTap-only logs, stranded presses, and the orphaned
Dauer-Backspace wipe via its own Handler timer), the next physical touch is a fresh DOWN
(pointers=1), and UPs surfaced only while the cursor-control machine owned the stream (its handling
returns true). One line - an explicit `return true` after `beginPress()` - restores 1.3.6's exact
behaviour; the D-535/D-537/D-538/D-539 additions stay as inert-under-healthy-delivery safety nets.
DEVICE-CONFIRMED (2026-11-13).

**D-541 addendum - the extra-row toggles: synchronous push and snap-in haptics.** The extra-row
glide toggle reads the stored preference directly for its flip direction, reloads the settings and
runs `applySettings` synchronously in the tap (never hanging its effect on the async
shared-preferences listener round-trip), and logs the full post-state. Both extra-row toggles
(glide, touch-zone overlay) play the Shift-Caps-Lock engagement vibration on ENGAGE
(`playToggleSnapHaptic`: MODE_SWITCH tier, `capsLockHapticsEnabled` gate, engage-only - mirroring
Caps Lock's own confirmation).

**D-542 addendum - the glide geometry is personal (offset-compensated centres, geometric pitch
scale).** The stroke is scored against the keys where the user actually strikes them: the glide
geometry's centres are the geometric centre plus the learned T-03 mean offset, capped by the same
bounds the tap resolution uses; the pitch scale stays the geometric one (constructor override), so
tolerances cannot shrink with compensated drift. Untrained keys sit exactly where they always did.
The R3 device finding behind this: a genuine 415 px stroke produced `distinctKeys=0` because the
user's personal strike bias (~50 px up-right) exceeded the 46.75 px passing radius - the claim gate
never opened and gliding appeared dead even though the feature was on.

**D-543 addendum - the settings screen live-syncs with the keyboard-side toggles.** The settings
fragment registers a SharedPreferences listener (onResume/onPause) mirroring keyboard-side
`d516_glide_typing` writes into the rendered switch - an androidx preference fragment does not
re-read SharedPreferences on resume, so a screen kept open across a keyboard-side toggle rendered a
stale switch. The stroke log lines (`begin:`/`notClaimed:`/`release:`) additionally carry
`glideOn=`/`fieldAllowed=`, naming the view state at stroke time for any "greift mal nicht" repro.

### G-01 - Language Switch
Swiping left or right on the space bar cycles the active input language through English (always first, the
one language always available) plus every currently installed language pack (§9), in a fixed declaration
order (direction determines forward/back) - German and Greek before D-280 were the fixed, only-possible
result of this cycle; installing or removing a language pack now changes what the cycle actually contains.
The gesture only fires on the letters surface's own space key; the
symbol/calculator pages and the dedicated URL-mode/email-mode space keys have no language of their own, so a
swipe there falls through to the ordinary page-switch gesture (G-06... see D-19-style full-field swipe,
§4 note below) instead.

**D-19 addendum (v1.2.79, §520): the full-field page swipe itself is switchable.** A separate
gesture-settings switch ("Wischen zum Seitenwechsel", key `d19_surface_swipe`, default **on**) turns the
horizontal full-field page swipe between the letters and the symbol pages off; the pages' own keys
(`!?#` / `?123` / `ABC`, D-531) are then the only way to switch surfaces, and a horizontal swipe on an
ordinary key - the URL/email-mode
space key's fall-through to the page swipe included - falls back to a plain tap of that key. The space-bar
language swipe above and the backspace word-delete swipe (G-02) are distinct gesture actions and are
unaffected by the switch. In addition to this manual switch, the active language switches automatically after
a configurable number of consecutive words committed in a different language than the one currently active
(C-23, D-398: a slider from 0 to 8, default 5 - a stored `0` disables the automatic switch entirely, leaving
only the manual swipe; it rests as well while foreign words are corrected, C-31, §59); every switch - manual or automatic - cross-fades the space-bar's language label
(260 ms) as a visible acknowledgement.

**D-531 addendum: the swipe cycle follows the D-531 key chain.** The cycle is
`letters → special-characters page (2) → number layer (1)` (was `letters → 1 → 2`), so a right swipe is
simply the fast-forward of the button path - from letters it lands on the same page the `!?#` key opens,
from there on the page the `?123` key opens, and wrapping brings it back to letters.

**D-400: switching the active language does not, by itself, switch the physical key layout.** The layout
(`LayoutRegistry.kindFor`) is pinned to the device's own system language, independent of whichever language
is actually active for dictionary/suggestion purposes - so neither the automatic switch above nor an
ordinary manual swipe between two Latin-script languages ever rearranges keys the user did not ask to
rearrange (system language German, active language cycling between German/English/French: always QWERTZ).
One exception: switching into a language with its own non-Latin alphabet (Greek, the only one today) always
shows that language's own dedicated layout, since it would otherwise be physically impossible to type at
all - reachable only via an explicit G-01 swipe, never the automatic promotion above (which only ever
targets English, and can only ever fire from an already-Latin active language, since typing the English
words that would trigger it is itself impossible on a non-Latin layout). Symmetrically, when the system
language itself has no sensible Latin layout to fall back to (the system language is Greek, or a language
this app has no layout convention for at all) and the user explicitly switches to a genuine Latin-script
language, the layout follows *that* language's own convention directly rather than defaulting to plain
QWERTY - an explicit switch is already a deliberate choice, so it may as well land on the right layout.

**D-615 addendum: an explicit language switch takes its layout along after all - the user decides.** The
community finding behind D-615 is that the D-400 pin also swallowed the layout change the manual G-01
space swipe had always performed before D-400 (QWERTZ -> QWERTY when swiping German -> English) - collateral
of the same fix, not something anyone had asked for, since the D-400 complaint was only ever about the
automatic promotion. The D-400 pin therefore now yields for explicit switches, gated by the new boolean
setting (default on): an *explicit* switch - the G-01 space swipe, and D-502's fresh-install adoption -
shows the new language's own layout (German -> English: QWERTY, German -> French: AZERTY), while the
automatic switches (the D-130 sustained-language promotion, the removed-language fallback) keep the pin
exactly as above, setting on or off - the original rationale stays true exactly for the case it was made
for. Which of the two ways the active language was reached is persisted next to the language itself
(`ActiveLanguageStore`'s explicit bit), so the distinction survives service restarts: an explicitly
chosen English stays QWERTY after a reboot, an auto-promoted English stays QWERTZ on a German device.
Pre-D-615 installs read the absent bit as false - the conservative direction that reproduces the plain
D-400 pin until the user's next explicit switch writes it. The non-Latin override above is unaffected
either way: it is a physical necessity, not a preference.

**D-502 addendum: a freshly installed language pack becomes the active language.** Installing a language
pack for a language not installed before (a genuine first install - never an update of an existing pack,
which must not yank the keyboard out from under the language currently being typed) selects that language
in the keyboard immediately: `LanguagePacksActivity`'s import flow persists the switch via
`ActiveLanguageStore`, and `AdaptKeyService.installStores()` re-reads that store on every reload (it is the
single source of truth; every service-side writer keeps it in sync), so the resident service adopts the
switch without a keyboard restart and the next keyboard opening shows the new language's endonym on the
space bar. Removing a pack keeps the existing rule: if the removed language was active, the active language
falls back to English.

**D-502 addendum (part 2): the space bar advertises the swipe.** The letters surface's own space key shows
a subtle but visible swipe glyph on each side of the language label - « on the left, » on the right (the
`<<`/`>>` ligature glyphs, chosen over single-angle chevrons for their narrower footprint), drawn in the
same quiet hint colour as the other discovery affordances (D-416's dot, the corner hints). They signal
G-01: swiping left/right on the space bar cycles the language. The chevrons appear exactly where the
gesture exists and nowhere else (pure, unit-tested policy): only on the letters surface's own space key
(never the symbol pages' space keys, nor URL/email mode, whose horizontal swipes are not language swipes),
only while the language label itself is shown, and only while at least one language pack beyond the
always-bundled English is installed - a one-entry cycle can never reach a different language, so in that
state the chevrons stay hidden and a swipe fired anyway is swallowed silently (consumed, no fade, no toast
re-announcing the already-active language) rather than advertised.

**D-508 addendum: the swipe travel is user-scalable, and a moving finger no longer arms the space
long-press.** Two user-facing percentage settings scale the per-gesture travel requirements:
`d508_space_swipe_scale` scales G-01's own requirement (the 44 dp base × D-57's 1.15 factor),
`d508_field_swipe_scale` scales the field gestures' shared requirement (G-03's dismiss-down, D-19's
horizontal page swipe, G-02's word-delete; the 110 dp / three-key-width base with D-57's 0.85 page
factor) - applied to the whole requirement including the key-width fallback, so the calibrated shape
survives scaling unchanged. Together with the arm rule below (see G-08's D-508 addendum), this is
the user-adjustable half of the community report's "slow user" calibration. In addition, D-380's
smear protection deliberately does not apply to the space bar: the pending D-401 long-press arm is
cancelled by motion alone (the finger leaving the key, or travel beyond the system touch slop - the
same rule the D-07 backspace repeat already uses, making "a moving finger is no hold intent"
uniform), so a language swipe at any speed disarms the gesture before the arm deadline instead of
being claimed by it mid-swipe. The D-401-followup rationale that the two gestures "never actually
compete" held only for swipes faster than the long-press delay; deliberately slow swipes were
exactly the case this fixes.

### G-02 - Delete Whole Word
Swiping left on the backspace key deletes the entire previous word rather than a single character. This is independent of - and takes priority in recognition over - the accelerating repeat-on-hold behaviour of a plain backspace press/hold. D-508: the word-delete swipe's own travel distance scales with the field-swipe percentage setting (see G-01's D-508 addendum).

### G-03 - Dismiss Keyboard
Swiping downward dismisses the keyboard - recognised on the keyboard body, the suggestion bar, and the
swipe-up extra row (§14) alike. When the extra row is open, a downward swipe closes the row first; only a
second downward swipe (with the row already closed) dismisses the keyboard. The swipe-open number row
(L-06's D-554 reveal) is part of that first step - one downward swipe clears row and revealed digits
together, and the second swipe dismisses exactly as before. D-488: a downward drag that
*starts on the D-488 blacklist confirmation chip* is that chip's reject gesture, never a G-03 dismiss -
the collision contract is a stated rule, not an implementation accident.

**Settings toggle (v1.2.80, §520).** The dismissal half of the gesture is governed by a switch in the
gesture settings category ("Nach unten wischen schließt die Tastatur", key `g03_swipe_down_dismiss`,
default **on**). When off, a downward swipe still closes an open extra row (the layered row-first behaviour
above is unchanged) but never hides the keyboard: on an ordinary key the swipe falls back to a plain tap of
that key instead, and the keyboard is closed via the system back button. The D-488 chip's reject-drag
contract is unaffected either way, and the two downward-swipe sources that bypass the keyboard body (the
suggestion bar and the extra row's own listeners) are gated by the same switch, since all three share one
action. D-508: the dismiss-down's own travel distance scales with the field-swipe percentage setting
(see G-01's D-508 addendum).

### G-04 - Remove/Un-learn a Suggestion (Drag-to-Trash)
A suggestion in the suggestion bar can be dragged upward into a trash area that appears during the drag; a
simple swipe is not sufficient - the deliberate drag-and-drop action prevents accidental removal. The
outcome depends on the word's origin: a bundled dictionary word is blacklisted immediately (A-04). A word
the keyboard learned from the user's own typing is instead un-learned and marked provisionally pending
blacklist for a configurable window (default 7 days, editable 1-30); only a genuine recurrence within that
window escalates it to a permanent blacklist entry, so a single accidental drag does not permanently condemn
a self-taught word. Because a word matching the current input can never appear as a suggestion (S-02), a
dedicated review screen (§13, W-01) exists as the only way to remove such a word directly. The W-03 promotion
confirmation chip is the one exception to this single-zone behaviour, offering an explicit two-zone drag of
its own instead - see §13.

**D-488 addendum - no blacklist write without an explicit chip tap.** The escalation above no longer writes
silently either, and G-04's bundled-word drag no longer writes at all: both arm the D-488 confirmation chip
instead (as does W-03's "Verbieten" deep zone), a red "❗ Blacklist: X" chip that takes over the suggestion
bar completely (S-01's alternate-content slot) until resolved - **tap = the only write** (permanently,
with D-488 provenance recorded: origin + when, visible via the Blacklist editor's per-entry "ⓘ" popup and
preserved through backups); **drag down into the keyboard = reject** (a down-drag starting on this chip is
by contract never a G-03 dismiss); **typing on = ignore**, also rejecting: a field change or two committed
words yield the chip, never writing. Reject/ignore also clear the escalation's provisional mark, so the chip
never re-fires on the word; the escalation leaves the word learned, not forgotten-upfront. The D-177 window
itself is unchanged. Companion rule (the round's root-cause fix): the Learned Words editor's "Vergessen" only
sets the provisional mark for a word with no bundled entry in *any* casing - a learned casing variant of a
bundled word can never be escalated into the blacklist any more. Every write site logs
`blacklist-confirm`/`blacklist-write` diagnostics (D-150's password guard applies).

### G-05 - Double-Tap Shift to Toggle Word-Start Capitalisation
A double-tap on Shift (two presses within the configurable double-tap delay, default 400 ms, range 200-800 ms)
toggles the capitalisation of the current word's first character — in both directions: "Upper" becomes
"upper", "lower" becomes "Lower". The flip is **immediately visible** in the composing text, and the token is
marked case-locked so the next delimiter or letter commits it verbatim — bypassing autocorrect, §6
capitalisation, and single-word correction entirely. There is no camelCase continuation, and the three Shift
intents (Caps Lock via long-press, word-start toggle via double-tap, next-letter case via single tap) no
longer compete with each other.

The token stays composing after the toggle, so a further double-tap toggles the same word again (upper →
lower → upper …), regardless of where the caret sits within it. When no word is currently composing but one
genuinely touches the caret, the double-tap first reclaims it (D-62) before toggling — see the D-414-followup
addendum below; this works independent of claim state, including where the reactive reclaim-on-caret-move is
suppressed (D-351). Only when nothing at all touches the caret does the double-tap fall back to simply
disarming the first tap's ordinary Shift arm — a no-op beyond cancelling the one-shot uppercase.

**D-489:** the double-tap is genuinely a *pair of consecutive Shift presses*: any keystroke on a key other
than Shift between the two taps — a letter, space, delimiter, backspace, a layer switch, a long-press on any
key, or a long-press popup selection — breaks the pair, and the second Shift tap acts as the ordinary
single-tap toggle instead. Without this rule, fast letter-Shift-letter-Shift typing of a capital-heavy word
met the window condition literally and flipped the case of the word being typed (case-locking it into a
verbatim commit along the way). A further Shift tap directly after a real toggle still toggles the same word
again, since no other key intervened; the three Shift intents (single tap, double-tap toggle, long-press
Caps Lock) remain independent. Caret taps into the text and suggestion-bar taps are not keystrokes and do not
break the pair.

The double-tap delay is configurable via a slider in the Key Behaviour settings category, placed directly
below the long-press delay slider. Default: 400 ms. Range: 200-800 ms, in 10 ms steps. Shared with the D-348
double-tap-Backspace-undo window and the D-361 sticky-Backspace window - one generic "how fast counts as a
double-tap" setting, not a Shift-specific one, even though this is the only place it is derived (G-05).

Committing a case-locked token (one toggled via this gesture) still bypasses autocorrect, §6 capitalisation,
and single-word correction entirely — "the user has hand-finished it" — **except** for A-05 retroactive word
splitting: a case lock speaks only to the first character's own casing, not to whether the token is genuinely
one word at all, so a genuine two-word split is still found and applied. A token that does split this way is
no longer case-locked — the split halves go through the ordinary per-half capitalisation like any other A-05
split.

### G-06 - Long-Press Shift for Caps Lock
Holding the Shift key past the long-press timeout engages Caps Lock (persistent uppercase). A simple tap on
Shift while Caps Lock is engaged releases it. When Caps Lock engages, a short vibration confirms it — this
haptic feedback is governed by a separate setting ("Caps Lock vibration", default on) in the Feedback
category, independent of whether the per-key vibration (D-06) is enabled. The vibration uses the same direct
`Vibrator` path as D-06, bypassing the system "touch vibration" toggle.

D-392: releasing Caps Lock re-derives Shift fresh from the real caret position exactly like every other
position-reached event does ([armShiftForNextWord] — D-313/D-406's own mechanism), rather than unconditionally
clearing it. Releasing Caps Lock right at a genuine sentence start now correctly leaves the next letter
auto-armed instead of forcing it lowercase. Scoped to a genuine word boundary (nothing composing) - releasing
Caps Lock mid-word (e.g. partway through an ALL-CAPS word) has no well-defined "next word" position to
re-derive against, so that case keeps the plain disarm.

### Addendum to G-05 - Shift State After Backspace, and After a Caret Tap Into Existing Text
D-406: a position is reached one of two ways, each with its own rule - both ultimately answered by
[armShiftForNextWord], §6 rule 2's own live-arming mechanism, reused verbatim rather than re-derived
separately:

- **Deleting a letter** is a deliberate exception to ordinary context derivation: the deleted letter's own
  case is the only signal. An uppercase letter deleted arms Shift on - the next keystroke reproduces an
  uppercase character, the case information is carried by the deleted character itself. A lowercase letter
  deleted sets Shift off outright, unconditionally - not merely "left as it was" (a stale "on" from
  elsewhere must not survive past deleting an ordinary lowercase letter).
- **Deleting anything else** (punctuation, whitespace, a digit) is not special at all - the resulting
  position gets the same context re-derivation any other newly-reached position does (see below), in both
  directions: on when the resulting position genuinely is a sentence start, off otherwise. No separate
  hard-coded "off" step is needed first - re-deriving from context alone already answers both directions
  correctly.

D-313 / D-406: reaching a new caret position with **no keystroke of its own** - a tap into an already-typed
word (§58/D-62's reclaim), a drag, an arrow-key move, or an external caret change while a composing token
was still active - re-derives Shift fresh from the caret's own new position exactly the same way, via
[armShiftForNextWord]: mostly lowercase, uppercase only where the position genuinely is a line/sentence
start. D-313 originally fixed only the "composing was already empty" side of this (the reactive
[reclaimWordAtCaret] path); D-406 closed the other side - an external caret move away while a composing
token was *still* active (handled inline in `onUpdateSelection`, not via [reclaimWordAtCaret] at all) never
re-derived Shift either, the identical class of stale-state bug reaching the position by a different route.
D-406 also fixed a related timing gap: a Backspace pressed faster than [reclaimWordAtCaret]'s own debounce
window could still hit a now-stale pending-auto-space guard in `handleBackspace()` and be silently swallowed
- consuming the flag without deleting anything and without ever reaching the delete-driven re-derivation
above. (D-416 removed that guard entirely along with the eager auto-space mechanism it protected - this
specific timing gap can no longer recur, since there is no stored flag left to go stale.) All three symptoms were reported together from one real repro: typing a sentence-ending period (which
arms Shift for the next word), tapping back into the previous word to fix a typo, and backspacing to correct
it - the first Backspace was silently swallowed, the second deleted correctly but left Shift wrongly armed,
and the wrongly-capitalised state then persisted even after tapping back to the genuine sentence start.

### Addendum to G-05 - Shift for a Selection
D-699: the next letter replaces a selection, so Shift is derived as if the selected text were gone and the caret stood at its start -
by the rules above, ~100 ms after the selection was made or its start was dragged. A letter typed faster than that gets the same
answer. The casing of the selected word plays no part: replacing "Haus" in mid-sentence starts lowercase, and the noun rule
capitalises at the commit as usual. Dragging only the end of the selection changes nothing, so a manual Shift press made for it stays.

- **Directly behind `.`/`!`/`?` without a space** ("example.|de|") a selection is not a sentence start, and no pending A-12 space is
  written before the replacement, the space key's dot stays off. The selection is existing text that never had that space.
- **Only keys that write or delete text consume the selection** (D-269). Shift, the page keys and the emoji key leave it alone.
- **Glide typing and long-press letters** replace exactly the selection too, also when it is only a part of a word. A selection is
  never reclaimed into the composing token.

### Addendum to G-05 - Double-Tap Works Independent of Claim State
D-414-followup: the toggle previously only flipped the currently-*composing* word's first character, so it
silently did nothing when tapping into an existing word in a field where the reactive caret-move reclaim is
suppressed (Gemini, D-351) — the word never became composing on its own there, only an explicit action (the
Reclaim chip, a Backspace) reclaimed it. The toggle now reclaims first whenever nothing is composing yet: the
same unconditional, suppression-bypassing [reclaimWordAtCaret] the Reclaim chip and a plain Backspace already
use for exactly this kind of deliberate user action. A word genuinely touching the caret is reclaimed and
toggled in the same tap-pair; with nothing to reclaim, the call is a safe no-op and the toggle correctly does
nothing, unchanged from before.

### Addendum to G-05 - An Opening Quote or Bracket Never Disturbs Shift
D-378: typing an opening quote or bracket (`"`/`(`/`[`/`{`/`<`) with nothing composing must not change
whatever Shift state already correctly reflects the position it is about to introduce a word into - neither
an auto-armed capital at a genuine sentence start nor an explicit Shift press the user made specifically to
capitalise the upcoming quoted/bracketed word. The general "re-derive fresh on every word boundary" mechanism
([armShiftForNextWord]) is deliberately *not* invoked at all for one of these characters: re-deriving would
either wrongly de-arm an already-correct auto-arm (the sentence-boundary check sees the opener itself as
still-mid-token, not yet followed by real whitespace) or silently overwrite an explicit press with the
freshly-derived value, which is usually "off" mid-sentence. The plain apostrophe is deliberately excluded -
unlike these, it genuinely closes a quote as often as it opens one, so treating it as an opener would risk the
opposite mistake.

D-378-followup: still reproduced after the fix above, which only guarded [finalizeAndCommit]'s own
composing-*empty* commit branch - every other commit branch it has (a token-repair split, an A-06 merge, the
ordinary word-commit path, verbatim commit, the A-07 undo retry) called [armShiftForNextWord] directly and
still clobbered Shift, confirmed once a real device report showed the bug persisting after the first,
too-narrow fix. All of them now funnel through one shared choke point instead
(`armShiftForNextWordUnlessOpener`), so a future new commit branch cannot reintroduce this same gap by simply
calling [armShiftForNextWord] directly.

D-378-followup (v2): a real device log (identical in shape to D-373-followup's own v2) showed
`armShiftForNextWordUnlessOpener` itself was already working correctly at commit time - Shift genuinely stayed
untouched right when the opener committed - but the debounced D-62 reactive reclaim
([reclaimWordAtCaret]) fires ~100ms later (composing is empty right after an opener too, the same trigger
condition) and calls the raw [armShiftForNextWord] directly for its own, unrelated D-313 reason (a caret
landing on an existing word), with no awareness of the opener at all - silently turning Shift back off a
moment after the commit correctly left it alone. A new one-shot flag, consumed exactly like the existing
`shiftArmedByDelete`/D-373-followup's own `tokenShiftLiveArmed` guards right next to it, carries the "this was
just an opener" decision forward to that one call site.

**D-491:** a manual Shift press is never retroactively undone by AdaptKey. The caret re-derivation that the
previous word's commit echo schedules (~100 ms later, while nothing is composing yet) used to overwrite a
fresh press made inside that window back to the position-derived answer - mid-sentence almost always
lowercase - so a Shift tapped right after a Space silently did nothing ("was ich angetippt habe, darf nicht
durch Verschmieren wieder aufgelöst werden"). A manual press in either direction (arm or deliberate disarm)
now guards itself against exactly the one re-derivation already scheduled for the same position - the same
one-shot-guard pattern as D-335/D-373/D-378. D-496 (review §515): the guard is consumed by whichever branch
of that re-derivation runs, so it protects exactly one derivation even when D-406's delete-derived guard
wins the same window. Any later, genuinely new caret position still re-derives fresh
(D-313), and a Backspace's delete-derived Shift (D-406) keeps its own rules.

### Addendum to G-05 - A Backspace That Absorbs an Adjacent Word Re-Derives Composing First
D-357: reported repro - place the caret mid-word in an existing word, delete past the token's own start (so
the next Backspace reaches into the document before it), retype, then double-tap Shift: the first character
of the *retyped* portion is capitalised instead of the now-longer word's genuine start. Closed once as not
reproducible (no code change), reopened on a real device log: Backspace at `composingCursor == 0` (nothing
left inside composing to remove) deletes the character immediately before the composing region via
`deleteOneBefore` - normally an ordinary word-boundary delimiter, in which case only `composingAnchor` shifts
to match, correctly. When that deletion instead exposes a *letter* directly against composing with no
delimiter left between them (e.g. deleting the space between "foo" and a reclaimed "ar" leaves "foo"'s own
trailing "o" glued to it - the document now reads one continuous word, "fooar") the fix from before this
addendum only ever shifted `composingAnchor` to match, never extending composing's own text to absorb the
newly-adjacent word - so `flipFirstInComposing` (this section's own double-tap-Shift toggle) went on to flip
a character that was no longer the now-longer word's real first letter. Fixed by re-deriving the composing
token from scratch via the same `reclaimWordAtCaret` mechanism a fresh tap into the word already uses -
checked after the deletion (it is whichever character the deletion exposes that decides this, not the
deleted character itself) - rather than hand-rolling a character-by-character merge of composing's own
per-character bookkeeping (`composingFlags`/`composingTaps`). `reclaimWordAtCaret` already correctly defers
to the deletion's own `shiftArmedByDelete` result (D-335, directly above), so Shift state is unaffected by
going through it here.

### Addendum to G-05 - Shift Re-Derives on a Caret Move Even Where the Reclaim Itself Is Suppressed
D-455: S-10's `reclaimOnCaretMoveSuppressed` (Gemini, D-351) only ever suppresses the composing-region reclaim
itself - moving the caret from one existing word into another there must still re-derive Shift/Caps fresh for
the new position (the same D-313/D-406 principle every other newly-reached position already gets), which
previously only ever happened as a side effect of the now-suppressed reclaim. A caret move in such a field now
schedules a dedicated, debounced Shift-only re-derivation instead - exactly `reclaimWordAtCaret`'s own
Shift-arming logic, run standalone, never the composing-region reclaim (`reclaimSurroundingWord`/
`updateComposing`) itself, which stays suppressed there as before.

### G-07 - Enter Key: Submit vs. Newline
Pressing Enter either inserts a literal newline or submits the field, depending on what the target editor
itself declares - never on a fixed per-app or per-field-type assumption. A field that declares a genuine IME
action (Go/Search/Send/Done) and does not opt out via `IME_FLAG_NO_ENTER_ACTION` always submits on Enter
(`performEditorAction`), regardless of whether it also carries `TYPE_TEXT_FLAG_MULTI_LINE` - D-393: confirmed
from a real device log that the Google Play Store's own search field sets `MULTI_LINE` despite being a
single-line, submit-on-enter search box, so `MULTI_LINE` alone is not a reliable "wants a literal newline"
signal. Only a field with `MULTI_LINE` set and no such action (or one that explicitly opts out via
`IME_FLAG_NO_ENTER_ACTION` - e.g. a chat app's own multi-line compose box with a separate on-screen Send
button) gets a real newline instead. A single-line field with no meaningful action at all (e.g. a browser
address bar) still submits, via a real `KEYCODE_ENTER` key event rather than `performEditorAction`, since such
fields typically treat the raw key event itself as their own submit trigger.

### G-08 - Space-Bar Cursor/Selection Control (D-401)
A long-press on the space bar (a Settings toggle, default **on** - D-401-followup: genuine accidental
activation is unlikely, since G-01's own language-switch gesture is a plain swipe, not a long-press, so the
two never actually compete) arms a two-stage touch-driven cursor mode, reached
without leaving the keyboard: a short vibration confirms the arm, every key dims to 30% opacity, the
suggestion bar's own slot switches to a short explanation of the current stage (S-01's established
"alternate content in the same slot" mechanism), and a crosshair appears under the finger as the gesture's
own origin.

- **Stage 1 - cursor.** D-401-followup: rearchitected around the user's own direct correction of this whole
  gesture's mental model, after three earlier rounds of incremental-stepping bugs, echo races, and clamp
  edge cases (each fixing a real symptom without ever landing on a stable whole): **the caret is positioned
  directly and absolutely, never by moving it through the document's own text flow.** Dragging horizontally
  always means "put the caret as far right/left within the *current* line as this drag distance allows,
  however far that is" - the total horizontal offset from the gesture's own origin is added to the column
  the caret started at and re-clamped fresh to whichever line is currently active on every single move,
  never accumulated as a running delta (eliminating the whole earlier class of incremental-state bugs at
  once: nothing is ever "applied" and later found inconsistent, since every move recomputes the absolute
  target from scratch). A line change is a distinct action, never a side effect of horizontal dragging: it
  only ever happens when the drag's own vertical distance from origin genuinely *dominates* the horizontal
  one (see `CursorControlGesture.stepsFor()`'s own dominant-axis gate) - a real device log had shown a line
  change firing from vertical hand-wobble that was small in absolute terms but still large enough to cross
  the line-step threshold, in the middle of a drag that was overwhelmingly horizontal (514px sideways
  against 42px of drift) - wobble that accumulates over any sufficiently long horizontal drag, not
  deliberate vertical intent. Once a line change is under way, it is still walked one real line at a time
  (`InputConnection` has no way to jump to an arbitrary line directly - every read is relative to wherever
  the real caret currently is) via `getTextBeforeCursor()`/`getTextAfterCursor()`, never a synthetic
  `KEYCODE_DPAD_UP`/`DOWN` key event (confirmed real on a device, Google Keep: a DPAD event moved system
  focus to an entirely different sibling field at the top of a multi-field note editor's body, not merely an
  imprecise vertical jump); the exact same direct column computation then settles the final position once
  the caret has landed on the target line, so "preserve column across a line change" falls out of the model
  for free rather than needing its own dedicated logic. Holding still for 800 ms promotes to Stage 2 (a
  second vibration, the crosshair changes colour, the hint text updates).

  A horizontal drag can never cross into the previous/next line on its own, with no exception - including a
  genuinely zero-width (empty) line, whose own start and end are the exact same offset: the column clamp
  collapses to that single point regardless of direction, so the caret cannot leave a blank line via
  horizontal dragging at all, only via a genuine line change. This is the user's own explicit, repeated
  requirement (dragging right never means "wander further right in the document's own text flow, wherever
  that leads") - "getting stuck" on a blank line until a vertical drag actually leaves it is correct,
  intended behaviour, not a bug. Two earlier rounds tried unclamping this one case specifically, to avoid
  exactly that "stuck" feeling, and both reopened the flip this whole mechanism exists to prevent - a
  single-sided boundary check cannot reliably tell a genuinely empty line apart from the caret simply
  sitting at the very start/end of an ordinary line (both look identical from one direction alone), and even
  a corrected two-sided check was still the wrong fix for the wrong problem: a device test right after
  showed the caret still flipping between ordinary lines during plainly horizontal drags, which is what
  led to the dominant-axis gate above and, from there, to this whole rearchitecture.
  **Screen-space positioning where the editor reports caret coordinates (v1.2.33, D-401-followup).** The
  description above is the *fallback*. Its structural limitation is that `'\n'` is the only line structure
  `InputConnection` exposes, so a paragraph the target app soft-wraps across several visible lines is one
  single line to it - dragging horizontally then runs the full width of the whole paragraph, and a line
  change jumps to the next paragraph rather than the next visible line. That is exactly the reported "the
  caret flips" / "changing lines is nearly impossible" behaviour.

  Where the app reports the caret's own drawn position (`CursorAnchorInfo`/`requestCursorUpdates` -
  device-confirmed in Google Keep), Stage 1 instead works in screen space: the finger's travel, scaled by a
  gain **deliberately below 1** (the caret must move *less* than the finger - the gesture exists for
  precision, and reach is restored by lifting and re-touching, like lifting a mouse; the vertical gain is
  lower still than the horizontal one, because a pivoting thumb makes a long sideways drag arc, so vertical
  travel during one is mostly drift rather than intent), names a target point,
  and the caret is driven towards it in a feedback loop - each applied move is reported back, and the error
  refines the next one. A soft wrap is observable there as a jump in the caret's own y coordinate, so a
  *visible* line becomes a real line. The two rules then follow from geometry rather than thresholds:
  dragging sideways names a point on the same row and so cannot change lines (the row's own offset range is
  learned from real reports, not guessed), and dragging down names a point one row height lower and so moves
  exactly one visible line. Column is preserved across a line change for free, since the target point
  carries it.

  Vertical travel is quantised into **whole rows** before it becomes a target: a line change costs a full
  row's worth of scaled travel from the drag's own origin, and the target always lands on a row's centre, so
  the caret is never left balanced on a boundary. Sideways movement stays continuous - the caret follows the
  finger smoothly.

  Stage 2 (selection) keeps the fallback model in every app, and this is structural rather than a deferral:
  device-confirmed, the reported insertion marker sits at the selection's **anchor**, never at the end being
  dragged - so the moving end is not observable, and there is nothing for the screen-space model to steer
  towards. Selection therefore still works in real paragraphs, not visible lines.

- **Stage 2 - selection.** Dragging instead extends a text selection from wherever Stage 1 left the caret.
  D-401-followup: **any** release while Stage 2 is active ends the mode outright and collapses the selection
  to the current position - the original "only a strict zero-movement tap ends it" reading was reported as
  effectively unreachable in practice (reaching Stage 2, and extending a selection there, both already require
  dragging, so the touch that arrived at Stage 2 essentially never lifts with zero movement recorded) and left
  the user with no working way to end the mode short of waiting out the grace window below.
- **Lifting and re-touching.** Lifting the finger keeps the gesture armed for ~1000 ms, during which the
  crosshair fades (250 ms) back to the space key's own geometric centre. Re-touching within that window -
  anywhere on the keyboard, not only the space key - jumps the crosshair straight to the new point (a fresh
  origin, free to swipe in any direction, same stage as before). If nothing re-touches in time, the mode ends;
  if a real selection is active at that point, the platform's own text-selection context menu is expected to
  appear on its own (not explicitly triggered by this app - a real `InputConnection.setSelection()` call with
  a genuine range is normally enough for the target view's own floating toolbar, though - like any
  `InputConnection` behaviour - this has not been confirmed identical across every app).
- **Explicit "done" chip (D-401-followup).** A green checkmark is pinned first in the suggestion bar's own
  hint slot, in both stages - an explicit, discoverable way to end the gesture on tap, on top of (not instead
  of) the gesture-only ways above. Its first version was only ever visible right when the gesture armed, then
  disappeared during use (a resort/reclaim-chip refresh left pending from typing right before the long-press
  silently overwrote it once its own delay elapsed) - fixed by extending the suppression below to the actual
  rendering choke point every such stale caller shares, not only the reclaim dispatcher itself.
- **No reactive reclaim or suggestion-chip computation (or display) while armed (D-401-followup).** The
  user's own explicit call: the D-62 reactive reclaim (already known to mis-fire on many fast intermediate
  caret positions in quick succession, per its own D-347/D-350 history) is suppressed for the gesture's entire
  duration, not only the composing-state protection above - it "verwirrt und macht die Sache nicht schneller
  und kann auch dazu führen, dass ungewollt Wörter verstümmelt werden." Every path that could otherwise touch
  the suggestion bar mid-gesture is gated the same way, including ones that bypass the ordinary suggestion
  pipeline entirely (a deferred re-sort, a reclaim chip's own visibility refresh) - and every such pending
  background computation is cancelled outright the moment the gesture arms, not merely hidden. The D-36
  clipboard-peek button is included too - it lives outside the ordinary suggestion pipeline as its own
  dedicated view, so needed its own explicit suppression rather than being caught by the gates above.
  D-401-followup: `onStartInputView`'s own credential-list/clipboard-paste chip is gated the same way too -
  belt-and-suspenders against the DPAD-driven field-focus-change bug above, which could otherwise re-trigger it
  mid-gesture regardless of every other gate here. A genuinely still-relevant reclaim/suggestion is picked up
  again from the very next ordinary caret move or keystroke once the gesture ends.

**Arm-time caret seeding (D-401-followup).** The gesture's own starting position is seeded from the last
caret position this app has actually observed - which, like S-01's own `selectionCollapsed` state, is only
ever guaranteed fresh via `EditorInfo`'s initial-selection fields on field focus, never a subsequent
`onUpdateSelection` callback (not every field re-reports its already-current caret position on focus).
Left unseeded on field focus the way `selectionCollapsed` already was, a long-press struck soon after
focusing a field with existing text could arm from a stale position (0, or wherever the *previous* field's
caret happened to be) and warp the real caret there on the gesture's very first move - a second, independent
real cause behind the reported unpredictable caret jumps, on top of the DPAD field-focus bug above.

**Deliberately does not touch composing state.** Unlike every other long-press action in this app (L-05/L-06,
which finalise the current token first), arming this gesture leaves whatever word is currently composing
completely untouched - the user's own explicit call: the caret is free to move away exactly like any other
external caret change (a tap, a drag, an arrow key) already is, relying entirely on the existing
`onUpdateSelection`-driven reconciliation (D-313/D-406, spec §1's own guiding principle) rather than a new
commit-then-move special case, which would also risk an unwanted autocorrect firing before the user has a
chance to reject it.

**Calibration status, stated plainly.** The drag-distance-per-character/per-line constants are a first-pass
value carried over from Gboard's own spacebar cursor glide, adopted deliberately as the starting point (the
user's own explicit call: "ich muss es benutzen, um zu sagen, was ich anders haben will") rather than
independently invented - expected to be retuned once tried on a real device, not claimed to be final. The
per-line distance was raised from an original 32dp to 200dp during tuning, and D-401-followup's
dominant-axis gate (above) was added on top of that same constant, not instead of it - both work together to
keep an ordinary horizontal drag from ever being misread as a line change.

**D-508 addendum: the arm requires stillness, and a never-moved slow tap types its space.** Two changes to
the arming above, from the community report that slow swiping on the space bar activated this gesture.
First, the pending arm is cancelled by motion alone - the finger leaving the space bar's bounds OR travel
beyond the system touch slop (the D-380 smear protection deliberately does not apply to the space bar; see
G-01's D-508 addendum for the rationale) - so only a genuinely still hold arms the gesture, and a slow
G-01 language swipe keeps its swipe instead of being claimed mid-drag: after arming, `cursorControlActive`
owns the stream and `longPressFired` blocks both the tap and the swipe resolution, which was the reported
loss. The D-401-followup rationale above ("the two never actually compete") was true only for swipes
faster than the long-press delay and is superseded by this rule. Second, the "empty arm" rescue: when the
gesture armed from the original still touch and that same touch releases without ever having moved beyond
the slop, while still in Stage 1 (the 800 ms stillness timer never promoted it to Stage 2), the release
commits an ordinary space - carrying the arming touch's own T-01/T-05 tap data - instead of entering the
lift-grace with nothing achieved. This closes the companion finding that a slow tap on space (> the
long-press delay, no movement) armed the gesture and silently swallowed the space outright. A lift-grace
re-touch is an explicitly deliberate gesture entry and excluded from the rescue.

### G-09 - Glide Typing (D-516/D-517, "Gesteeneingabe")

Drawing a word in one continuous stroke across the letter keys types it - Gboard-style glide typing, the
community feature request behind the swipe-typing plan. **Opt-in**: a switch in the gesture settings
category (`d516_glide_typing`, DE title "Gesteeneingabe (Glide-Typing)" - the established Gboard
DE/AOSP product term, §8.1's naming call; English "Glide typing"), default **off**. With the switch off,
AdaptKey behaves byte-identically to the pre-D-516 build: the stroke classification is never armed, no
trail is drawn, no overhead of any kind.

**Where glide works**: only the letters surface, only one finger (a second finger kills the stroke,
D-495 unchanged), only as a stroke that *begins* on a letter key. Symbol/calculator pages, URL/email
mode, emoji search (D-317), and every login-relevant or no-suggestions field never run glide
(`glideFieldAllowed`, re-derived per field and at the two mid-field kind toggles).

**What becomes a glide**: a stroke claims as glide once it has passed at least two different letter keys
in sufficient proximity (within half the layout's own minimum key pitch), its path clearly exceeds the
origin key's own width, and it has lasted longer than a minimum duration separating glide from the
fastest legitimate tap-sweep - all hardcoded starting points (`GlideGestureController`), deliberately
NOT coupled to `d508_field_swipe_scale` (which calibrates a different question), R3-calibrated on the
device. Before the claim the stroke is an ordinary tap candidate - existing behaviour for short strokes
is intact - and a stroke that never claims falls back to the ordinary tap/swipe resolution. After the
claim: no tap, no popup, no page swipe, no dismiss from this stroke. The unrecorded claim also un-taps
the origin key's ACTION_DOWN sample (T-03): a glide is never tap training data, and the same holds
through commit (no composingTaps) - T-01/T-02/T-03 untouched.

**Recognition core** (D-516's R1, pure `glide/` package): the stroke is resampled to constant
arc-length spacing (speed-invariant); each dictionary candidate's ideal path is the polyline through the
rendered key centres of its folded spelling (the active `DiacriticFolding` - a trace over `a` matches
ä-words at zero geometric penalty, the umlauts-are-ordinary principle); a simplified DTW aligns the two;
the mean aligned distance plus a small length-ratio penalty compete against a log-scaled frequency prior
(the D-411/D-365 curve family) and a personal bigram/trigram context bonus (the existing
`LearnedBigramBoost` rescaling). No kernel, no neural net, no precomputed tables. A doubled letter's
waypoints collapse under arc resampling, so that family separates by frequency/context exactly like the
other adversarial identical-line pairs the synthetic-trace tests pin.

**Live behaviour**: while the stroke is claimed, the suggestion bar shows the current top candidate
pinned first (a `GLIDE_CANDIDATE` chip, informational; alternates follow as ordinary chips), and the
field shows the candidate as a composing preview, throttled (~40 ms) on a dedicated executor with
superseded generations dropped, rewritten through the ordinary `updateComposing` path - the anchor is
resolved at the claim, no new commit/teardown path exists, and the §1 invariants are untouched. The
drawn trail is a thin hint-coloured line fading segment-wise (~0.7 s), hardcoded, no switch of its own
(§8.6).

**Release**: the top candidate commits through the chip-commit semantics (`GlideCommitPolicy`) -
resolved casing via `capitalise()` keyed on the live composing text (D-440's gate), with the pre-armed
Shift spending itself on the word's first character exactly like a typed one (D-405's live-only rule,
materialised at the only place a glide word has a first keystroke), no autocorrect/A-01 intervention,
n-gram learning over the ordinary commit. **Unknown word**: the stroke's
inferred letter sequence (the clearly-visited key centres) is inserted as a word - like other
keyboards, without being auto-added to the personal dictionary, without a toast; alternatives stay in
the bar as ordinary chips to pick instead.

**D-536 addendum (supersedes D-533's mechanism, same goal - the user's corrected commit model,
2026-11-12): the release commits NOTHING; the word commits at the next word boundary.** When the
finger lifts, the resolved word (casing incl. the pre-armed Shift's first-character spend, and the
learn flag - decided at the release, `GlideCommitPolicy`) parks in the service's pending state and the
composing preview stays exactly that: editable (Backspace drops the pending and the token becomes an
ordinary hand-edited one), replaceable (the bar keeps the pinned candidate plus its alternates; the
pinned chip is now the word's explicit "accept now" - a tap commits the stored word immediately, the
release's own resolution verbatim), and uncommitted. The physical commit - word + trailing space
through the chip machinery (`suggestionTrailingSpace`, the armed `pendingSuggestionSpace` so an
immediately following sentence punctuation eats the space per D-29, D-123's suppress guard) - happens
at the first word boundary: the next stroke's claim (its `startGlideSession` finalizes the pending
word first, then begins the new token), a typed letter/digit/punctuation (which would otherwise
extend or delimit the preview token), Space, Enter, or the chip accept. The D-533 Space-swallow
stays and now serves the natural flow: after the boundary commit a habitual Space tap collapses into
the finalize's own trailing space (armed flag + ground-truth read), and a comma eats it. A pending
word whose preview was torn down meanwhile (field edge, external edit) is dropped, never ghost-inserted.
D-533's commit-at-lift was wrong on exactly this point: lifting must leave the word correctable.

**D-690 addendum - the release evaluates the complete stroke.** The live passes are throttled and one may
still be running when the finger lifts, so their last result can miss the stroke's end - and since a
candidate's last letter must match the end key, a stale end excludes the right word outright. Every release
therefore runs one definitive pass over all points on the glide executor. Until its result arrives the last
live word is the pending one; then preview, chips and pending word follow the complete stroke, still
uncommitted. Backspace, a chip tap or a field change in between drops the outstanding result. A word boundary
(the D-536 list) waits for it, at most 100 ms, and otherwise commits the last live word; so does a pass that
finds no candidate. A stroke released before any live result now gets its word from this pass too.

**D-695 (LLM Choice for Glide): all words, and the mini-LLM for close cases.** Every word with the stroke's first and last letter counts,
not only the 2000 most frequent ones per first letter; a rough comparison sorts out most of them. If several of the best words have nearly
the same shape (0.15 key pitches), the mini-LLM scores them as the next word, and one with a clear lead goes to the front, in amber. A
word only the user has taught is never replaced. The preview changes at most once after the release: it waits up to 250 ms for the
answer, and a later one changes the preview only if that has not changed yet, otherwise the chips. Not at a sentence start.

**D-532 addendum - the glide icon and the extra-row shortcut.** The feature has its own icon now: the
wavy dash `〰` (U+3030) - the one continuous stroke drawn across the letters - used both as the
settings switch's icon (`GlyphIconDrawable`, no bundled asset, the D-361-followup precedent; no
standard Unicode glide icon exists) and on an extra-row toggle button (§14, R-01 for its place). The button flips the same
`d516_glide_typing` boolean directly as a shortcut (persisted via the ordinary preferences write, so
the settings screen's own switch always agrees), styled like the row's other toggles (pressed
background while on).

**D-534 addendum - the field-debug log.** Every glide stroke logs into the in-app diagnostic log
(Settings -> Diagnostics, tag `AdaptKeyGlide`), so community repros need no PC tether: stroke begin
(origin key, contact point), the claim (point/path/distinct-key/duration facts from
`GlideGestureController.strokeSummary()`, locale-free), every throttled recognition pass (resampled
size, arc length, context words) with its posted candidate list (word, score, geometric cost), the
commit decision (top candidate vs unknown-word fallback, casing, learned, trailing space), and every
non-commit end - a stroke that never claimed (with the failed gate visible in its facts), a
second-finger/system cancel, a field-change abort, a discarded preview. The view-side lines carry no
password guard because glide can never arm on a password field (`glideFieldAllowed`), and the
stroke facts are geometry, not typed content.

**Conflict matrix** (each case pinned by the plan's unit-test list): D-19's horizontal page swipe is
fully swallowed on the letters surface while glide is on - a letter-key-origin stroke is either a glide
or falls back to a plain tap, and only the page keys switch pages (the D-19 switch stays
effective and visible; its summary carries a hint sentence, §8.5 - no graying-out, the D-301 lesson).
G-03's dismiss-down gains a dominance gate on letter-key strokes (vertical travel must clearly dominate
the horizontal, and a claimed stroke never dismisses at all). G-01/G-02/G-08 are untouched (none starts
on a letter key). D-380's smear protection narrows while glide is on: for a letter key, leaving the
key's own bounds already cancels the long-press arm (the glide user opted against popups on a smeared
hold); glide off means byte-identical D-380 behaviour (§8.7). Glide candidates are displayed outside
S-03's position stabilisation, the same display-time exception family as S-06/S-08.

---

## 5. Suggestion Bar

### S-01 - Horizontally Scrollable, Configurable Maximum
The bar shows as many ordinary (tier-1/tier-3) suggestions as are meaningful and scrolls horizontally.
Default: 8 entries. Maximum is user-configurable (range 3-10, D-399: widened from a 6 floor). Sorted by descending
probability; the most probable suggestion appears at the far left. "Probability" is not raw dictionary
frequency alone: closeness to what has actually been typed so far weighs in too, always as a soft
preference (a much closer candidate generally outranks a farther one even when the farther one is far more
frequent, though an overwhelmingly more frequent farther candidate can still occasionally win - never an
absolute cost-first rule), in two distinct forms depending on the candidate's own source. For a
correction/fuzzy candidate, closeness means edit distance from the typed token. For a plain prefix
completion (D-272), closeness means how many additional characters the candidate still needs beyond the
prefix already typed - within a shared-prefix word family, the completion needing fewer further characters
generally wins even over a more frequent, longer sibling (e.g. `"natürlich"` before `"natürliche"` for a
typed `"natürl"`), though this only distinguishes candidates up to a handful of extra characters; two
candidates that both still need substantially more than that fall back to plain, undistorted frequency
ranking against each other, so a genuinely longer completion is never crowded out purely for its length once
both are already "far" in this sense.

D-411: "frequency" for ranking purposes is not a learned word's own raw personal-use count either - that
count (single/low-double digits in practice) would never meaningfully compete against the bundled
dictionary's own corpus-scale frequencies (up to roughly 1,000,000) otherwise, so a genuinely often-typed
personal word could never rank near the front no matter how often it is used. Instead it is log-scaled to a
value that competes naturally alongside bundled frequencies once genuinely well-established (calibrated so
a word used 50 times reaches a value comparable to an ordinary, moderately common dictionary word - not
automatically ahead of a common one), with a further, temporary boost (×1.5) while the word was last
touched within the past 14 days - a word used heavily long ago settles back to its plain scaled value once
that window passes, rather than staying inflated forever. Deliberately ranking-only: this adjustment plays
no part in any correctness decision (A-01's known-word-override check, S-06's pending-replacement logic) -
those still read a word's real, unscaled frequency directly, exactly as before.

D-545: a word this common must lead its own prefixes - the report that named this round ("Spätestens bei
'jetz' MUSS 'jetzt' da stehen") was traced, not guessed: with the bundled data the provider already ranked
`jetzt` first for `jet`/`jetz` (a throwaway diagnostic over the real dict.tsv + bigram.tsv), so a device
showing otherwise was on stale personal state (an old installed pack DB, or a personally learned `Jetzt`
casing override, D-264, whose merged entry then carries the learned casing - the lowercase spelling still
returns through the fuzzy path behind it). The German `jetzt` frequency was nevertheless raised
1,499 -> 15,000 per the user's explicit "viel höher gewichten und gewinnen" instruction - the same
Wikipedia register skew D-473 fixed for `dich`/`dir` and D-480 for `wer` (an encyclopedic corpus rates it
below written-register rivals like `jedoch` 27,743 it never loses to in real typing). Calibration-neutral
for every `CorrectionConfidence` gate (`frequencyFactor` saturates at frequency 25 for a non-noun), it
only strengthens the prefix/fuzzy ranking; no adjacent-key real-word rival at cost 1 exists (`hetzt`/
`ketzt` are not in the dictionary), so A-01's override exposes nothing new. Pinned by
`JetztRankingEvaluationTest` (de pack version 52).

The bar's row is always reserved even when momentarily empty.
Depending on the focused field, the bar's slot can instead show a platform-rendered Autofill
inline-suggestions row, or a credential-suggestion list (§12) - S-01's own scrolling/sorting behaviour
describes the ordinary dictionary/tier-3 case specifically.

### S-02 - No Duplicate of the Current Input
The word exactly as typed does not appear as a suggestion. That slot belongs to genuine alternatives.
Exception: when an autocorrection is pending, the verbatim input is surfaced as defined in S-06. This is the
only case in which the typed word appears in the bar. (A direct consequence: a word matching the current
input can never be reached via drag-to-trash - see G-04/W-01.)

### S-03 - Position Stabilisation
The visible top-N ordinary suggestions may not change position while the user is actively typing. New
suggestions are appended at the right end of the scrollable list. Re-sorting only occurs after a
configurable pause with no input. Several newer suggestion kinds are deliberately built outside this
mechanism so as not to distort it: a mid-word connector-split suggestion (A-10), the raw-coordinate
suggestion (T-02), the time-pattern "Uhr" suggestion (S-08), the credential list (§12), and the B-03
hyphen-compound chip are all appended at display time with a maximal score (or, for the hyphen-compound chip,
pinned ahead of everything else without a score at all) rather than participating in the ordinary
ranking/stabilisation.

### S-04 - Re-sort Delay *(configurable)*
Slider from 0 to 600 ms. A value of 0 means immediate re-sorting. Default: 0 ms (D-556: the former 300 ms
default is retired - it deferred the score re-sort to exactly the pause where the user starts tapping, reading
as a late jump, while typing-time stability is already S-03's job; the setting key was renamed
`c02_resort_delay_ms` -> `d556_resort_delay_ms`, deliberately resetting existing installations rather than
migrating stored values, and the legacy key is scrubbed once at load time).

### S-05 - Word Confirmation Highlight *(configurable, default on)*
The word currently being typed is highlighted, via font colour, as soon as the system recognises it as
correct and complete (no correction planned). The highlight clears on the next delimiter (space,
punctuation, hyphen). While a retroactive split (A-05) is pending, a live two-span colour preview is shown
instead - both halves coloured, the dropped/boundary character left uncoloured - mutually exclusive with the
ordinary single-word highlight. During a fast continuous typing burst, recomputation is debounced (~200 ms
after the token stops changing) for performance, so the highlight can lag briefly in that case. Feature is
toggleable; colour is user-selectable. Confirmed by the user (see `AdaptKey-History.md`) that green meaning
"safe, no correction planned" is the correct, settled reading - the alternative ("about to be
auto-corrected") is not adopted.

D-416 applies the same "quiet, automatic confirmation" philosophy to a different, non-word state: a small dot
above the space key's own label while A-12's deferred auto-space is genuinely pending at the caret - not
configurable, not S-05's own colour setting, but drawn from the same instinct that the system should visibly
(if quietly) confirm what it is about to do automatically, rather than leaving it entirely invisible until the
next keystroke resolves it.

### S-06 - Verbatim "Keep As Typed" Affordance
Whenever autocorrect intends to replace the current token on the next delimiter - including a pending
capitalisation-only change (e.g. an ordinary noun about to be auto-capitalised) - the literal typed string
is surfaced as a dedicated, visually distinct
chip (e.g. in quotation marks), pinned at the far left of the suggestion bar and exempt from position
stabilisation (S-03). The pending replacement is shown alongside it. Tapping the verbatim chip commits the
literal input and cancels the pending change for this occurrence. This is the only case in which S-02 is
overridden. Repeated verbatim confirmation of the same string feeds a learning signal and may add it to the
personal dictionary (cf. B-03), after which it is no longer autocorrected. This affordance mirrors the
ordinary autocorrect candidate and a pending diacritic restoration alike (see the "Umlauts Are Ordinary
Characters" guiding principle) - the latter takes precedence whenever both would apply, matching what
actually wins at commit time - but it does not preview the rarer raw-coordinate fallback (T-02) or a
high-certainty tier-3 capitalisation exception.

D-364: the pending-replacement chip and S-01's own ordinary ranked list compare candidates
case-insensitively when deciding whether a word is already shown - the replacement is previewed already
cased as it would actually commit (D-111/D-112, directly above), while the ordinary list still holds each
word in its raw, uncapitalised dictionary form; without this, the same underlying correction could appear
twice (e.g. "Text" as the replacement, "text" - not yet recognised as the same word - as an ordinary
suggestion too).

D-618: surfacing the verbatim chip itself is a user setting (`d618_verbatim_chip`, default on, the
SwitchPreferenceCompat beside D-353's aggressiveness slider - the switch's own label documents the
affordance). Off hides only the verbatim chip: the pending replacement stays pinned first and tappable, and
D-364's dedupe is unaffected - the bar still shows (and accepts) exactly what the next delimiter would
silently apply, so the switch removes the "keep as typed" escape hatch (and the chip's own learn-on-tap
channel), never the preview of the pending change. The verbatim tap commits like any chip acceptance: the
literal typed word is what finishComposingText leaves, plus the same context-aware trailing space every
chip acceptance adds (`suggestionTrailingSpace`'s own guard - no space mid-text or where whitespace/'-'/space-eating
punctuation already follows), with the shared post-commit steps (D-29's punctuation-eats-space arming,
D-123's reclaim echo guard, the next-word shift arm). declineAutocorrect, the learn-on-tap signal (B-03)
and D-617's hyphen-chain close are unchanged, and the tap still arms no dedicated undo window (the NORMAL
shape - only the COMPOUND acceptance keeps its own, D-289).


### S-07 - Next-Word Prediction
A genuine next-word suggestion (not merely a completion of the current token) is offered before the next
word is typed, using a bigram baseline elevated by tier-3 when available. When a personal (learned-only, no
bundled seed) two-word-context trigram match also exists, it is preferred over the bigram baseline via a
Stupid Backoff blend (D-246): a candidate with a real trigram match scores by its own trigram count (D-429:
rescaled and recency-boosted, not raw); a candidate reached only through the bigram signal is discounted, so
a trigram match generally - but not absolutely - wins over a merely more frequent bigram-only candidate (an
overwhelmingly more frequent bigram-only word can still outrank a barely-seen trigram one, matching this
app's established soft-preference
philosophy for a more-specific-but-sparse signal, see S-01/A-05). The trigram table starts empty and grows
purely from the user's own typing (no bundled trigram data is shipped); a two-word context resets everywhere
the existing one-word bigram context already does (field change, an external caret move, the G-02 whole-word
delete), and since D-651 also at every genuine sentence boundary: a committed `.`/`!`/`?` terminator or a
deliberate line break clears previousWord/previousPreviousWord, so the next sentence's first word never
learns a bigram/trigram against the previous sentence's last word. The cut asks exactly the question the
capitalisation arming already asks (`SentenceBoundary` with the D-416 pending-terminator space, the D-434
abbreviation set and the C-10 comma-line exception) - the chain now cuts precisely where the auto-capital
arms: a comma is never a reset (A-02 unchanged), and an abbreviation/enumerator period (`usw.`, `1.`) keeps
the chain like it never arms a capital. Already-learned pairings are untouched; the cut only stops new
cross-sentence rows from forming.

D-365: a self-learned bigram's own raw reinforcement count (+1 per use) is rescaled the same way D-411
already rescales a learned unigram - log-scaled so a well-established personal pairing (50 uses, matching
D-411's own reference point) competes fairly against the bundled corpus's own bigram counts, instead of an
unscaled flat sum letting an unrelated but merely-common bundled pairing swamp it outright. Ranking only,
same as D-411 - never a gate (A-06's own bigram-count merge threshold keeps reading the raw, unscaled count
directly).

D-366: this Stupid Backoff blend is no longer limited to the blank-slate prediction shown before a word is
typed - the same personal trigram signal now also elevates a matching candidate's ranking in the ordinary
prefix-completion/fuzzy-suggestion list while the word is actively being typed, and in autocorrect's own
candidate ordering, rather than silently falling back to the plain (now-rescaled) bigram signal the moment
the first letter lands.

D-429: a learned bigram and a learned trigram each now carry their own last-touched timestamp too (the same
`last_touched` tracking D-388 already established for individual learned words), and D-365/D-411's own
recency boost (an additional ×1.5 while touched within the past 14 days, settling back to the plain scaled
value once that window passes) now applies to both alongside the existing frequency rescaling - a
frequently-used bigram/trigram pairing that has gone quiet is no longer permanently as competitive as one
still in active use. This also closed the one remaining place still scoring a trigram match by its literal,
unscaled raw count directly (S-07's own blank-slate prediction before a word is typed) - it now goes through
the identical rescaled, recency-aware value every other n-gram contribution in this ranking already uses.

D-327: the bigram and trigram context is learned for *every* committed word, including a bundled word typed
in its own already-canonical casing (W-04) - only its *unigram* frequency is deliberately not reinforced (to
keep the Learned Words editor free of plain vocabulary), but which word follows it is still recorded, so
next-word prediction accumulates for ordinary everyday vocabulary ("Mein" -> "Schatz") the same way it does
for a genuinely self-taught word. Before D-327, the unigram-skip path also skipped the n-gram context
entirely, so no next-word prediction ever built up for bundled vocabulary typed in its canonical casing -
defeating S-07's own purpose for the most common words in the language.

D-438: recording a learned bigram (D-327) is not by itself enough to ever *see* it suggested - the candidate
*selection* step (which words are even considered for a given previous word, before D-365's own rescaling
ever runs) must never let a previous word's high-frequency bundled continuations exclude a personal one from
the pool outright. A previous word that is itself common and richly attested in the bundled (Wikipedia-
derived) corpus - "vielen"/"viele" being the reported case, both with two dozen-plus real bundled
continuations - can otherwise squeeze out a habitual personal phrase the corpus's own encyclopedic register
simply never contains ("vielen Dank", "viele Grüße"), no matter how many times it is actually typed, since
raw personal counts (a handful to a few dozen uses) never compete with corpus-scale bundled ones on raw count
alone. Every learned continuation for a given previous word is therefore always included in the candidate
pool, never subject to the same raw-count cut the bundled continuations compete for; D-365's rescaling then
decides its actual rank exactly as before. A previous word with few or no bundled continuations at all (e.g.
a person's first name) was never affected by this gap in the first place, since nothing there ever competed
away the learned continuation's own slot.

D-440: D-438 fixed *which* candidates reach the suggestion, but a real device report ("vielen Dank"/"viele
Grüße" chips appearing yet always lower-case, "dank"/"grüße", never learnable) found a second, independent bug
right after it in the *display* of an already-correctly-cased candidate. `SqliteDictionaryStore.
canonicalWordFor()` (resolving a bigram's own casing-blind lowercase key back to the learned-or-bundled
entry's real casing, e.g. `"grüße"` -> `"Grüße"`) was confirmed correct via real device diagnostic logging
before looking any further - the actual bug is one step later, in `AdaptKeyService.showSuggestions()`'s own
blanket re-capitalisation of every `Kind.NORMAL` chip via `CapitalisationEngine.capitalise(word, context)`.
That function's rule 1 ("explicit user input is never changed", see `capitalise()`'s own KDoc) relies on
`context.explicitFirstUpper` faithfully reflecting what the user actually typed - meaningless while nothing
has been typed at all (a next-word prediction's defining condition, `composing` empty), so it silently fell
through to the ordinary linguistic default for a genuinely ambiguous noun (`isAmbiguousNoun -> false`,
unconditionally lower-case) - discarding the already-correct casing `canonicalWordFor()` had just supplied.
Fixed by gating `showSuggestions()`'s re-capitalisation step on `composing.isNotEmpty()`, the exact condition
that distinguishes an ordinary in-progress typing suggestion (which still needs fresh §6 derivation from live
context - that half of the design is correct and unchanged) from a next-word prediction (already fully
resolved, must be shown exactly as `canonicalWordFor()` returned it).

**"dank" itself needs no further fix and stays as designed**: its only bundled dictionary entry is genuinely
ambiguous (`NOUN,PREPOSITION,OTHER`, ordinary lower-case §6-rule-5 territory, the same class as "Weg"/"weg")
- `canonicalWordFor()` correctly returns its lower-case base form, since there is no more-specific casing to
prefer. The existing dual-casing-chip mechanism for exactly this ambiguity (`ambiguousCasingChips()`,
D-404-followup) is scoped to *typing* only (returns `emptyList()` outright for an empty `input`) and does not
extend to next-word predictions - whether it should is an open, separate design question (dual chips before
anything is even typed, vs. a single best-guess reading), not part of D-440's fix.

**D-440-followup: the display fix above was not the whole bug - a real device report showed the *tap* still
committing the wrong casing** (the chip itself correctly showed "Fröhlich"/"Grüße", but tapping it inserted
"fröhlich"/"grüße"). A second, independent call site carries the identical failure shape:
`onSuggestionClicked()`'s own `Kind.NORMAL` handler unconditionally re-derives `val word = capitalisation.
capitalise(item.word, contextFor(composing.toString()))` before committing - for an ordinary typing-time
candidate this is correct and necessary (the same live-context derivation `showSuggestions()` still performs
for that case), but for a next-word-prediction chip tapped with `composing` empty it is the exact same
meaningless-`explicitFirstUpper` fallthrough as before, silently re-lowercasing `item.word` right before
`commitText()`. Fixed the same way: `composing.isNotEmpty()` decides whether to re-derive or to trust
`item.word` as already resolved.

D-503: a previous word's n-gram continuations hold the suggestion bar's **first slots while the next word
is being typed**, not only at the blank slate. The continuations that case-insensitively - and
umlaut-insensitively, via the same diacritic fold the rest of the suggestion pipeline uses (a typed
"gast" matches a continuation "Gäste", a typed "gruss" matches "Grüße") - start with the currently typed
prefix are **pinned** ahead of the ordinary score-ranked suggestions, in their own n-gram order (the same
trigram-first Stupid Backoff blend `nextWordSuggestions()` uses), so the bar while typing is exactly the
blank-slate prediction list filtered down to prefix matches. The pinning is strict: exempt from S-03
position stabilisation and from S-04's score-only re-sort, so a partner takes its leading slot on the very
first keystroke, and a partner typed past (no longer matching the prefix) drops out again. A-04 (blacklist)
and S-02 (a continuation typed out in full is never pinned back; it may still surface as an ordinary
case-override chip per D-457's deliberately case-sensitive controller rule) apply unchanged. Casing follows
the ordinary mid-word `capitalise()` derivation (D-440's gate), so typed "g" shows "Gäste". The one
ordering consequence: pinned partners take the leading slots ahead of the D-122/D-238 repair-extras chips,
whose "position 1" property yields whenever a partner matches the typed prefix; the S-06
verbatim-plus-replacement pair still precedes everything. This closes the gap D-366 left: its bonus only
re-weights candidates already in the pool, and the mid-word pool is a frequency-truncated prefix scan a
mid-frequency partner never survives.

D-503-followup (v1.2.85): a pinned partner that happens to be a §6-rule-5-ambiguous noun ("Grüße",
`NOUN,VERB`) is exempt from the typing-time ambiguous-casing pull-out (D-404-followup/D-463) - it keeps
its pinned leading slot with its single canonical casing instead of being stripped and re-appended (and
dropped) at the back of the bar. The dual-casing affordance applies unchanged once the word is typed out
in full: no longer pinned then, it goes through the ordinary exact-match branch like any other candidate.

D-503-followup (v1.2.86): a pinned partner's casing is the canonical casing of the bigram/learned entry
itself (`canonicalWordFor()`), never re-derived from the typed prefix - both at display and at commit
(the two mid-word `capitalise()` re-derivations skip pinned entries). The typed prefix only selects the
partner; it says nothing about its casing (D-440's prediction principle, extended from the empty-
composing case), so "Liebe gr" offers and commits "Grüße".

D-722: a continuation the active language knows neither from its dictionary nor from the learned words takes the spelling of the
other installed language that knows it best, from a frequency of 50 on: "Trade" offers "Republic", not "republic". Word pairs are
stored in lower case, and a foreign word typed in its own spelling is not learned (D-494), so no other source has the capital.
A spelling learned by the user still comes first.

D-723: **a learned bigram or trigram stores how the user spells its last word** (`NgramSpelling`), and this spelling comes before every
dictionary and the learned words, in predictions as well as for the completions of a typed prefix; the trigram counts before the bigram.
Everything above about the casing of a continuation only holds as long as the n-gram has no spelling, as with all rows from before 1.6.66.

- **What counts:** the word as typed. A tapped chip, a glide, a correction and a capital set by a rule say nothing; neither does the
  start of a sentence, a field that asks for capitals, or a text in capitals throughout.
- **Change:** a spelling known for the word, or any spelling of an unknown word, is taken over at once. A different one has to be typed
  twice in a row. A double shift, or deleting the word and typing it again in another casing, decides at once, for all trigrams of the pair too.
- **First time:** a dictionary word in a casing of its own records its word pair from the first time on, no longer only once the casing is learned.
- **Typing is never changed:** the spelling only affects suggestions. One without capitals stays open to the rules for capitals, e.g. after Shift.
- A casing rejected by the user (D-606) is not offered, one corrected in the Learned Words editor is taken over, and the backup carries it as
  the optional field `spelling`. Incognito fields do not see it.

**D-503-followup: after a function word there is no pinning at all (Variant B, the left-side gate).** The
pinning above is switched off entirely whenever the *previous* word is one of the active language's own
function words - articles, determiners, prepositions, conjunctions - resolved via the `LanguageRules` seam
(`pinnedContinuationStopwords()`; a language without its own list keeps the unconditional pinning, so the
gate is a deliberate per-language curation, not a global rule). The rationale is informational, not
aesthetic: the continuation distribution after an article or a preposition is near-flat over a huge
vocabulary, so its top continuations are corpus/usage noise, not the personal signal D-503 exists for -
and the problem compounds on the learned side, because personal n-grams never decay, so article
continuations accumulate without bound during ordinary use and would progressively colonise the pinned
slots. The gate deliberately asks about the previous word only (never about the continuation itself), so
it covers the bundled tables, the learned bigram/trigram tables and the Stupid Backoff blend alike
without any per-source reasoning. The continuation data itself is untouched: the words keep surfacing
through the ordinary frequency ranking (D-366's bigram bonus still applies) and the blank-slate
prediction keeps showing them - only the *pinning* is suppressed, so the bar after "der " behaves exactly
as it did before D-503. German's own list (curated in `GermanRules`, matched case-insensitively and
umlaut-folded) covers the article families, the demonstrative determiners, the common prepositions
including the fused contractions ("im"/"am"/"zum"/...) and the conjunctions; personal pronouns ("ich" ->
"bin/habe" is a genuine signal) and the possessive determiners ("mein Schatz" is personal signal, and
their continuation counts are far too low to flood) are deliberately not on it.

D-572: English joins the gate - `EnglishRules.pinnedContinuationStopwords()`, the same Variant B
left-side gate, closing the plan `english-dictionary-quality.md`'s finding that after
`the`/`of`/`and` the Wiktionary-corpus nouns pinned the EN bar with corpus-generic continuations
(the German D-503 problem, previously unsolved for English because `EnglishRules` inherited the
empty default). The list mirrors German's shape - articles, prepositions, conjunctions,
demonstrative determiners - and deliberately goes one step FURTHER: the pronouns/possessives
(`it`, `they`, `we`, `you`, `he`, `she`, `their`, ...) and the auxiliary/copula/negation family
(`is`, `was`, `be`, `have`, `do`, `not`, ...) are on it too, because the English
Wiktionary-corpus continuations after pronouns are equally corpus-generic ("they have been",
"it was the") and flood the pinned slots exactly like an article does - unlike German, where the
pronouns' continuations are a genuine personal signal. The modals (`will`, `would`, `can`,
`could`, `should`, `may`, `might`, `must`) are deliberately left pinnable on that same
personal-signal rationale. Unit-pinned in `LanguageRulesTest`.

### S-08 - Time-Pattern "Uhr" Suggestion
A typed time in `HH:MM ` form (trailing space required) always suggests the German word "Uhr" as a
completion, independent of the ordinary dictionary/n-gram ranking - only while German is the active language
(D-410: previously offered regardless of active language, a genuine cross-language leak, not a deliberate
design choice).

### S-12 - "km/h" Speed-Unit Completion (D-376)
Two independent trigger points, both offered with a deliberately maximal score so either always sorts first,
mirroring S-08's own reasoning - `"km/h"`, containing `/`, can never itself be a tokenisable dictionary word
the ordinary candidate search could find on its own. Unlike S-08's "Uhr", not gated by active language -
`"km/h"` is the identical SI notation in German and English alike, not a genuinely language-specific word.

- **Trigger 1**: the composing token is exactly `"km"` - `"km/h"` is offered as a completion competing
  directly with the plain `"km"` candidate.
- **Trigger 2**: `"km/"` has just been committed (the user typed the `/` themselves instead of tapping the
  Trigger-1 chip) - the glued remainder `"h"` is offered, with no leading space inserted (the `/` is already
  there), completing to `"km/h"`.

### S-13 - Emoji of the Typed Word (D-682)
When the word at the caret is a chip word of the active language, the bar offers its one emoji in third place, or at the end of a shorter
bar; in a full bar the last word gives way (C-03). The space decides what a tap does:

- Before the space, the emoji replaces the typed or glided word. The word is not learned. Backspace brings it back like a rejected
  correction: at once, or with two fast taps if set so (D-348); then the first tap only deletes the emoji.
- Directly behind a single space, the emoji is appended. The word in the text counts, also after a correction or a tap in the bar.

No space follows the emoji, except before a following word. The use counts for the favorites, except in an incognito field.

- The chip words are short curated lists in `emoji.tsv` (lines with `C`), one emoji per word; English is built in, every other language
  brings them in its pack. Only the active language counts. Case does not matter, accents do. Serbian works in both scripts.
- The emoji has the skin tone chosen in the panel.
- No chip beside a pending correction, during a glide stroke, in the middle of a word, and in password, login, URL, e-mail address and
  no-suggestions fields. Off with C-33.

### S-09 - Early Typo Recovery via Neighbour-Prefix Escalation (D-328)
A single keyboard-neighbour typo early in a long word ("vetmut…" for "vermut…") is invisible to both the
literal prefix scan (no shared prefix) and the full-token edit-distance search (still far out of budget while
the word is only partially typed), so the intended completion would not surface until the whole token was
typed. D-328 adds an escalation: when the literal (and umlaut-unfolded, D-144) prefix found nothing at all
and the token is at least 5 characters long, prefix completions of every single-position neighbour-substituted
prefix are also tried (e.g. "vetmut" → "vermut" → "vermutlich"), each fed back through the same
Umlaut.unfoldCandidates + unigramsByPrefix loop, so a typo plus a missing umlaut is resolved together
("twtsachl" → "tatsächlich"). Digit neighbours are skipped (never a word-initial letter); the number of
variants is capped. Suggestion-only by construction — S-02 (never the exact input) and A-04 (blacklist) apply
unchanged. Runs in the deferred/background pass (no main-thread cost), so it adds no per-keystroke latency.

D-453 adds a second escalation of the same shape, for the opposite typo class: a consonant German spelling
doubles after a short stressed vowel that a fast/careless typist left single ("tipen" → "tippen", "bite" →
"bitte"). Tried only when the literal prefix still found nothing (same gate as D-328's own escalation, run
directly after it), for every single-position "double this consonant" variant of the token, restricted to the
consonants German spelling actually doubles (`b d f g k l m n p r s t`) and never re-doubling a position
already doubled. The minimum token length (3) is lower than D-328's own (5) - the shortest real example
("bite") is only 4 characters, and unlike a neighbour substitution (which multiplies by every adjacent key)
this variant set is already naturally bounded by the token's own length, so a shorter minimum does not risk
the same combinatorial noise. Not language-gated (like D-328's own mechanism) - purely a keyboard/spelling
heuristic that only ever matters when the resulting variant happens to match the active language's own real
dictionary.

### S-10 - Manual Reclaim Chip
D-62's reclaim (§58) normally fires reactively the moment the caret lands on an existing word - but D-351/
D-351-followup found real fields (Gemini's search field; Total Commander's rename-date field) whose own
cursor-handle rendering cannot tolerate that reactive composing-region change, so the reactive mechanism is
deliberately suppressed there (`reclaimOnCaretMoveSuppressed`). This chip is the explicit, always-available
workaround: tapping it fires the same underlying reclaim immediately (no debounce - a deliberate single tap
needs none) and unconditionally, ignoring the suppression entirely, since bypassing it is the chip's whole
purpose. Not gated to the suppressed fields specifically; available in every field as a general manual
trigger.

D-414 originally shipped this as a dedicated button in the extra row (§14); D-414-followup migrated it into
the suggestion bar itself as a true *visibility* toggle rather than an enabled/disabled one - shown only when
the bar would otherwise be empty (never displaces a real suggestion) and a reclaim is genuinely possible right
now (composing empty, a real word touches the caret on either side), gone entirely rather than dimmed
otherwise. The chip and S-07's own post-commit next-word predictions are structurally close to mutually
exclusive already: an ordinary commit leaves a delimiter, not a letter, touching the caret, so the two are
almost never both live at once. Its visibility is tracked by a debounced check that is deliberately *never*
gated by `reclaimOnCaretMoveSuppressed` - only the reactive *reclaim itself* is suppressed in Gemini/Total
Commander, not this read-only check, so the chip correctly appears exactly where it is needed (a plain tap
into an older word there) instead of staying hidden until some unrelated action happens to trigger it.

D-414-followup (v2): the visibility check reads the caret's surrounding text via one atomic
`getExtractedText()` round-trip fed into `WordExtent.reclaim()` - the same mechanism the real reclaim commits
with - rather than two separate `getTextBeforeCursor`/`getTextAfterCursor` calls, which could observe two
different document snapshots on a fast-moving caret (the same class of staleness D-347 v2 already fixed for
the real reclaim itself) and briefly show the chip with nothing genuinely at the caret.

Separately, D-62's own reclaim now also runs, deliberately, in three more cases that used to stay suppressed
too: a single (non-held) Backspace always reclaims immediately, even in a suppressed field - the suppression
exists only for the cursor-handle-*drag* case a single keystroke never triggers; a genuine backspace *hold*
reclaims exactly once, when the hold ends, never on every repeat tick (reclaiming per tick would reintroduce a
real, previously-felt performance cost for an unrelated reason, D-138); and G-05's double-tap-Shift toggle
reclaims first when nothing is composing yet (see that addendum).

A Reclaim/Cycle combination (tapping again to cycle through suggestion candidates once already reclaimed) was
discussed and deliberately not pursued - a real design problem surfaced (a cycled candidate would need its
own frozen candidate-list snapshot, independent of the live suggestion recomputation the changing composing
text would otherwise trigger, plus open questions around Backspace-during-cycle and casing) with no
sufficiently clean resolution yet. Left for a possible future round with a cleaner concept, not implemented.

D-421: two further gaps, both reported from real Google Keep use. First, a field's own *initial* caret
position - the very first tap that focuses a field and places the caret at the same time - is delivered only
through `EditorInfo`'s `initialSelStart`/`initialSelEnd`, never guaranteed through a subsequent
`onUpdateSelection` callback; the reactive reclaim was only ever wired to that callback, so a word already
touching the caret the first time a field was focused was never reclaimed until the caret moved a *second*
time. `onStartInputView` now schedules the same reclaim (and the chip's own visibility refresh) from the
field's initial selection directly, through the identical debounced path the reactive caret-move case already
uses. Second, because that first, never-auto-reclaimed position left the chip visibly showing, a subsequent
tap into a *different* word - which does reclaim normally - read as the chip flashing on and immediately off,
though the true general cause is broader than that one leftover case: the chip's own visibility check is
re-evaluated live on every suggestion-bar render, with no awareness of whether an automatic reclaim for the
same position is already scheduled and about to resolve a moment later. A new `reclaimPending` flag, set for
the duration of the reactive reclaim's own debounce window (never set at all in a suppressed field, where
nothing is ever automatically pending), now suppresses the chip for exactly that window, closing the race
regardless of which caret move triggered it.

D-421-followup: the flash still reproduced - the `reclaimPending` guard above only protects the *debounced*
path, but tapping from one still-composing word straight onto another reaches a genuinely different,
synchronous path (`onUpdateSelection`'s own "external caret move while composing" handling, D-406): it clears
the just-abandoned word's composing state (resetting `reclaimPending` to false along with it) and calls
`armShiftForNextWord` immediately, whose own `showSuggestions()` call renders with the new position not yet
reclaimed at all - `scheduleReclaimAndChipRefresh()` was never wired into this path in the first place, so no
reclaim was actually pending yet for the chip's own guard to catch. Now schedules the identical debounced
reclaim/chip-refresh here too (gated on a genuinely collapsed caret, mirroring the "composing already empty"
path's own guard) before the existing immediate re-arm, so the chip's own next render already sees a pending
reclaim rather than a resolved-but-untouched position.

D-421-followup (v2) - regression: `onStartInputView` scheduling the reclaim/chip-refresh unconditionally on
every fresh field broke D-36's own direct-paste chip and D-142's own credential list - both are built directly
against the suggestion bar, deliberately bypassing the ordinary `showSuggestions()`/`SuggestionController`
pipeline entirely (D-142's own KDoc), but the scheduled debounce's own `reclaimEnabledRunnable` still
unconditionally re-renders through exactly that ordinary pipeline ~100ms later, which knows nothing about
either special chip and silently wiped whichever one had just been shown back to an empty bar. Fixed by
gating the scheduling on whether the field's own initial display already claimed the bar - a field with a
credential list or paste chip showing has nothing useful left for the reclaim/chip-refresh to add, and a
genuinely empty field (the only case reclaim on initial focus could ever matter for) never has one of these
special chips to protect against in the first place.

### S-11 - Dual-Casing Chips for a Genuinely Ambiguous Noun (D-404-followup)
§6 rule 5 leaves a genuinely ambiguous noun (`CapitalisationEngine.isAmbiguousCasing`, `NOUN,OTHER` - e.g.
"Weg"/"weg") with no automatic casing correction, since context alone cannot decide which is meant - but the
ordinary suggestion pipeline still only ever showed *one* casing of such a word, since capitalisation is
derived purely from the live typing context at render time, never from a candidate's own already-cased form;
both collapsed to the identical ambiguous-default-lowercase text. A dedicated, unranked chip slot (mirroring
how the "Gelernt: X"/credential chips already bypass ranking entirely) now offers both casings independently
while the composing token is only a genuine *prefix* of the ambiguous word, so either can be picked while
still typing; once the token exactly matches the ambiguous word (case-insensitively), only the *other* casing
is offered - the one actually typed is never duplicated as its own suggestion (S-02), unconditionally, with no
exception for the autocorrect setting being off. Scans the call's own already-fetched ranked candidates rather
than issuing a separate dictionary query, so an ambiguous word only ever gets its dual chips when the ordinary
search already considered it relevant enough to surface - naturally subject to the same suggestion-bar
slot-budget crowding as everything else, with no extra ranking logic of its own. A tap commits the chip's own
already-cased word verbatim, never re-run through `capitalise()` (which would derive a different casing from
context and silently discard the very choice the chip exists to offer).

**D-463: this now covers next-word predictions too, and the "exact match" carve-out is confirmed
deliberate.** Two separate questions, answered separately:

- **Nothing composing (a next-word prediction).** Previously skipped entirely, so a prediction for an
  ambiguous word only ever offered the single casing the store's own `canonicalWordFor()` resolved - the
  open design question D-440 closed with. Both casings are now offered, but **expanded in place rather than
  appended**: while typing, the chips go to the back where a better ordinary suggestion may crowd them out
  (the deliberate D-404-followup design above), whereas a prediction can itself be the best entry in the
  bar, so appending would demote it to last place. Each ambiguous prediction is therefore replaced by its
  two casings at its own rank, the store-resolved casing first, leaving every other prediction's position
  untouched. This became materially more visible with D-461, which made far more words genuinely ambiguous.
- **The typed spelling is still never offered back to itself.** Once the token exactly matches, only the
  *other* casing appears, unchanged. A chip for what is already on screen would do only what Space already
  does, and - because an ambiguous word is by definition never force-cased at commit (§6 rule 5, D-461) -
  simply typing on cannot corrupt the typed casing either. Nothing is lost by leaving that slot to a real
  alternative.

**A lifecycle bug fixed alongside it.** The stored chips were filled only while typing and emptied only by
`clearSuggestions()`, but the ordinary commit path runs `clearComposing()` -> next-word predictions ->
render, and that middle step only reaches `clearSuggestions()` when there is no prediction at all. So
committing an ambiguous word with a real prediction after it left its chips standing, appended to the *next*
word's bar, while the same word's legitimate prediction was simultaneously filtered out of the ranked list.
The chips now end with the token they describe.

**D-546: the typing path takes D-463's placement too, and the ranked-list exclusion is gone.** The original
D-404-followup shape (candidate pulled from the ranked list, both casings appended at the back, where a
better ordinary suggestion may crowd them out) was reported broken from the real device with a sharper
instance of D-463's own objection: a learned differently-cased override (`"Jetzt"` over the bundled
`"jetzt"`, D-264/D-439) unions its nominal tag into the merged entry at `entryOf`, making the word
§6-rule-5-ambiguous - so while typing its own prefix, the bar's single best candidate (highest-frequency
`jet*` word by far, see the D-545 raise) was pulled from rank 1 and its two casings appended behind every
fuzzy neighbour, where a full bar cut them entirely: "jetzt" komplett aus den Chips verdrängt. The typing
path now inserts the chips **at their candidate's own ranked slot** (`AmbiguousCasingPlacement.insertInPlace`,
lower first - exactly the user's stated order), and the exclusion filter is removed outright: the candidate
stays ranked in the controller (S-03 stabilisation keeps tracking it) and its chips replace it wholesale at
display time, so the word is never shown a second time, wrongly single-cased. An exact-match alternate whose
candidate the controller's own case-sensitive S-02 filter removed (the typed spelling itself) has no slot to
take and keeps the historical back-append shape. Pinned continuations keep D-503-followup's exemption (never
replaced, single canonical casing); a chip duplicating a text the bar already shows is swallowed. The chip
computation itself is untouched - prefix match offers both casings, an exact match only the other one, a tap
commits verbatim.

---

## 6. Capitalisation

### Autocorrect Hierarchy

1. **Explicit user input always wins.** The token's own first character, exactly as it stands once typed, is never changed by any rule below - symmetric in both directions (D-405): an explicit uppercase is never lowercased, and an explicit lowercase is never uppercased either.
2. **Sentence start is a *live* typing aid only, never a commit-time correction (D-405).** The first word after `.`, `!`, or `?` followed by a space - or after a deliberate line break, which also begins a new sentence (see the comma-terminated-line exception below) - has Shift pre-armed *before* the word is typed, so an ordinary "forgot to capitalise" keystroke already lands upper-case without any further action. This is the entire mechanism: once a token reaches commit, whatever casing it already carries **is** the answer, under rule 1 above - there is no second, independent re-derivation from sentence position at commit time any more. A user who explicitly Shift-disarms the pre-armed capital and types lower-case on purpose gets exactly that, permanently, not silently overwritten back. (Before D-405, this rule doubled as a commit-time override with no protection for a deliberate lower-case choice - the change is a bug fix, not a new feature: rule 1's "explicit input always wins" was never actually symmetric until now.)
3. **Pure nouns:** A word that exists exclusively as a noun (no verb, adjective, or preposition form) is capitalised automatically.
4. **Known proper nouns:** Are capitalised - but only under the same condition rule 3 imposes on a common noun. D-461: a proper noun carrying any *other* reading (`"Weg"` `NOUN,VERB,PROPER_NOUN`, `"Recht"` `NOUN,PROPER_NOUN,OTHER`) is exactly as ambiguous as a common noun that does, and falls to rule 5 instead. Rules 3 and 4 are therefore one condition in the code, not two ranked branches - see §46.
5. **Ambiguous words** (existing as both a noun and another part of speech): No automatic correction. Capitalisation is offered as a suggestion in the bar (S-06). Example: "gegenüber" (opposite/facing) - its prepositional use is far more frequent than its nominal use, so no intervention occurs.
6. **LLM exception:** If the sentence context is unambiguously nominal and LLM confidence is high, the LLM may capitalise - never as a default, only at high certainty.

Part-of-speech annotations and frequency distributions are derived from the bundled dictionary. Rules 3/4
depend on this tagging being unambiguous; a genuine noun/verb homograph mis-tagged as a pure noun will
mis-fire rule 3. This is a recognised, only partially addressed data-quality issue (a handful of confirmed
homograph pairs have been re-tagged to the ambiguous case; a scan found roughly 140 further candidate words
of the same shape, deliberately left unfixed as an open safety-vs-fluency product decision, not a bug to be
silently resolved).

D-441: rules 3/4 are **not** gated by [`Language`](language/Language.kt) anywhere in
`CapitalisationEngine.capitalise()` - "a pure noun is capitalised automatically" fires for any word whose
only tags are `NOUN`/`PROPER_NOUN`, in any active language's own dictionary. German capitalising every common
noun is therefore not a special case the code recognises - it is simply the outcome of German's own `dict.tsv`
tagging real common nouns as a bare `NOUN`. A language that does not share German's orthographic convention
(French, like English, does not capitalise common nouns) must tag its own common nouns `NOUN,OTHER` instead
of a bare `NOUN` - `isNounOnly` requires *every* tag to be `NOUN`/`PROPER_NOUN`, so pairing with `OTHER` keeps
the real `NOUN` signal for A-05's split-safety gate (`PartOfSpeech.contains(NOUN)` still true) while correctly
falling through to rule 5's "ambiguous, no automatic correction" outcome instead of rule 3. D-461: a genuine
proper noun is unaffected by this *only while it carries no further tag* - the former "`isProper` is checked
ahead of `isPureNoun`" exemption is gone (§46), so adding `OTHER` to a `PROPER_NOUN` row now switches its
capitalisation off too. Apply the mechanical bare-`NOUN` widening to non-proper rows only. This is the concrete mechanism behind the Language Contribution Guide's own §8 step 8
("capitalisation-rule applicability is an explicit per-language decision, not a silent default") - see
`dictionaries/fr/dict.tsv` for the first real non-German example.

Rules 3/4's outcome is now visible in the suggestion bar *before* it silently applies, via S-06's extended
scope covering pending capitalisation-only changes - not only pending spelling substitutions. Rule 2 has no
equivalent pending state to preview any more (D-405) - it is resolved live, before the word is even typed,
so there is nothing left pending by the time a suggestion could show one.

D-558: rule 3 gains one competitive check - it is the only rule 3 ever got, because the rule is
deliberately frequency-blind on its own and that blindness showed in the field. Typing "dur" mid-sentence
force-capitalised to "Dur" (a real, rare noun, frequency 501 in the bundled corpus) although the one
adjacent-key slip "u"->"i" produces "dir" (frequency 12,713, 25.4x more frequent) - a far more plausible
reading of what was actually typed, and the wrongly imposed capital then cascaded (delete-to-fix re-arms
Shift, the retyped word lands as "Dir"). The gate: before rule 3 fires, the suggestion provider looks for
a competing word within a single adjacent-key edit of the token that (a) carries at least one non-nominal
reading and (b) clears CorrectionConfidence's A-01 override curve at the current aggressiveness level's
*chip-offer* bar - the lower of the two bars, deliberately, because wrongly withholding a capital costs
the user nothing (the word simply stays as typed, the capital chip stays offered) while wrongly imposing
one rewrites their word. Real-corpus calibration: "dur"/"dir" 25.4x -> 0.52 (gate fires at every level,
MEDIUM's 0.30 included); "werte"/"werde" 1.3x -> 0.04 and "tag"/"tat" (competitor less frequent than the
noun) -> 0.0 stay force-capitalised exactly as before; a noun-only neighbour ("bote"/"Note") is no
lowercase reading at all and never competes. The same verdict drives the bar itself: the canonical capital
form of the typed token ("Dur" for a typed "dur") loses its cost-0 exact-match rank once a competitor
exists and is scored one fuzzy-decay step down, so "dir" ranks above "Dur" while both chips stay offered;
and the S-06 pending pair (the verbatim "keep as typed" chip exists only for a pending replacement) is
correctly absent, since the commit side now applies no change for such a token. Without a competitor
nothing changes: "haus" still force-capitalises to "Haus" and the capital chip keeps its exact rank.
A known acronym (`Acronym.isAcronymish`) has no competitor at all: its capitals are its spelling, and the commit restores them
before this gate anyway (D-457/D-612). A typed "llm" keeps its "LLM" chip whatever lies next to it on the keyboard.

D-457: a candidate word that is itself a deliberate all-caps acronym (`Acronym.isAcronym()`, D-403/
D-404-followup - at least two letters, every one uppercase) is never touched by `capitalise()`'s own "no
signal, lowercase it" fallback, regardless of what rules 3-5 above conclude for it. That fallback only ever
mutates a word's first character (correct for an ordinary word, where the rest is already lowercase either
way), but a learned acronym with no noun/proper-noun tag of its own used to be silently mangled into a
nonsensical hybrid this way (`"LLM"` -> `"lLM"`) rather than left alone - confirmed via direct tracing that
this is where the defect actually lived, not the dictionary lookup or the suggestion-bar pipeline, both of
which already handled the differently-cased candidate correctly on their own.

D-457-followup: the fix above only helps once `word` already carries the acronym's own spelling - typing the
*entire* word in lower case (e.g. `"llm"` for a learned `"LLM"`) still reached the ordinary per-first-
character hierarchy, which can only ever adjust `word[0]` and so could never reconstruct a multi-capital
canonical form from a fully lower-case string, tagged as a noun or not. `capitalise()` now checks
`store.entryOf(word)` first (case-insensitive lookup, resolves to the entry's own real casing regardless of
the query's casing) - if that canonical form is itself an acronym, it is returned directly, bypassing the
whole hierarchy for it. Skipped whenever the caller's own first character was an explicit, deliberate choice
(`context.explicitFirstUpper`) - rule 1 keeps its existing absolute priority.

D-612: that skip is gone - the restore fires for every typed casing of a known all-caps entry. The old
rule-1 skip kept exactly the reported gap: `"Etf"`/`"Ter"`/`"Msci"` showed the all-caps chip but committed
half-cased, mid-sentence under a deliberate Shift and at a sentence start alike (the pre-armed Shift,
D-405/D-406, lands an uppercase first character that is not the user's own casing choice at all - the
distinction "explicit vs. auto-armed" was not representable in `explicitFirstUpper` anyway). The canonical
spelling of a known all-caps entry is dictionary data, not a casing *choice*, so the restore replaces a
differently-cased typing of it whatever the casing; rule 1 keeps ruling every casing decision below (an
explicit uppercase is still never lowercased). The user's own trade-off call: the revert (A-07/D-348) takes
a wrongly-applied restore back in one gesture, so the every-typing miss class outweighed the rare deliberate
first-upper spelling of an acronym-shaped entry (`"Nato"` for a learned `"NATO"` now also restores). The
C-28 off state keeps skipping the restore entirely (D-500), and an already all-caps token is never touched
(D-404's own veto).

D-630: the entry-shape check widens from `isAcronym(canonical)` to `Acronym.isAcronymish(canonical)` - an
acronym's own German +s inflected form ("ETFs", "PKWs", "CDs": the all-caps acronym stem plus one trailing
lowercase s) is acronym data like "LLM", but the plain check rejected it, so the typed "etfs"/"Etfs" never
restored and showed/committed the §6-noun-shaped "Etfs" (the user's report). Deliberately narrow: an
ordinary word's +s form ("Autos" over "Auto") never passes - its stem is not all-caps - and a mixed-case
typing that is not the +s shape is not recognized either, since the restore compares the ENTRY's canonical
form, not the typing. The C-28 off state keeps skipping the restore entirely (D-500), and the D-457
all-caps veto is untouched.

D-449-followup: the single-character mapping every rule above ultimately applies (upper-casing/lower-casing a
word's first character, or the whole word under C-04's `CHARACTERS` mode) is itself a per-language convention,
not a universal constant - Turkish (and the closely related Azerbaijani, should it ever be built) distinguish
a dotted `İ`/`i` pair from a dotless `I`/`ı` pair, where every other implemented language treats `I`/`i` as one
pair. `CapitalisationEngine` delegates this single step to a `CasingRules` seam
(`capitalisation/CasingRules.kt`, resolved per active language exactly like `LanguageRules`/`DiacriticFolding`
already are) rather than hardcoding Kotlin's own locale-invariant `Char.uppercaseChar()`/`lowercaseChar()` -
`TurkishCasingRules` is the one real implementation so far; every other language keeps the original behaviour
unchanged via the default. This is orthogonal to rules 1-6 above: it changes *which character* a rule's
decision produces, never *whether* a rule fires.

This entire section (all of §6) is bypassed for email-mode, URL-mode, and login-field fragments (§10-§12),
and for one of the app's *own* fields that explicitly declares itself opted out of suggestions
(`TYPE_TEXT_FLAG_NO_SUGGESTIONS`, the standard Android signal for this - e.g. the Learned-Words casing-edit
field, W-01): all of these commit verbatim, with no capitalisation transform, autocorrect, or dictionary
learning of any kind. D-303: the `TYPE_TEXT_FLAG_NO_SUGGESTIONS` check is scoped to the app's own package -
several real third-party apps (confirmed: Google Keep's own note-body field) set this exact flag for
unrelated reasons of their own (typically only to suppress Android's native spell-checker underline), so the
bypass must never fire for a field outside this app or it silently disables AdaptKey's own suggestions/
autocorrect/capitalisation in ordinary third-party apps.

### Addendum to G-05 - Shift State After Backspace
See §4.

### Editor-Mandated Capitalisation
When the target field declares `TYPE_TEXT_FLAG_CAP_SENTENCES`, `TYPE_TEXT_FLAG_CAP_WORDS`, or `TYPE_TEXT_FLAG_CAP_CHARACTERS` (read from `EditorInfo` and queried per position via `InputConnection.getCursorCapsMode()`), the case the field requires is treated as an authoritative baseline, ranking directly below explicit user input (hierarchy rule 1). The remaining linguistic rules (nouns, proper nouns, ambiguous words) never lowercase a position the field requires to be capitalised. A field reporting no caps flag at all (`CapsMode.NONE`) still gets Shift live-armed at a genuine sentence start, exactly as if the field had requested sentence-case (D-405: this is the same live-arming mechanism rule 2 above now relies on exclusively, not a separate commit-time behaviour) - AdaptKey's own rules apply regardless of what the target field requests, unless overridden by the email/URL/login bypass above.

### Auto-Capitalisation Switch *(configurable, default on)* (D-500, C-28)
A plain on/off switch directly above C-10, mirroring the big keyboards' own "Auto-capitalisation" toggles (Gboard/iOS/Samsung: default on, no sub-options). The off state is a deliberately coarse gate with no per-field or per-language distinction - AdaptKey adds no capital anywhere that the user did not type themselves: (1) no live Shift-arming happens in any caps mode (sentence starts, field starts, after sentence punctuation, caret re-derivations - `armShiftForNextWord` derives no arm, so the field mandates lose only their live pre-arm); (2) the ordinary commit skips the linguistic force-capitalisation rules (§6 rules 3+4 noun-only, the rule-6 LLM lift, and the D-457 acronym canonical restore), so "tisch" commits as "tisch" and "llm" as "llm". Unaffected either way: manual Shift presses and Caps Lock, D-406's delete-restore half, the editor mandates at commit (rule 2 - an app-demanded capital is never lost; `CAP_WORDS`/`CAP_CHARACTERS` keep working), chip/preview casing (reproducing what the user explicitly tapped), the A-05/A-06/fusion casings (their own settings C-21/C-25), autocorrect (C-22), W-04 learned casing, and the verbatim fields' bypass (D-288). C-10 and the C-07 grace guard become inert under the off state (nothing is armed to refine or guard) with no code change.

### Delayed Shift Against Surprising Field Capitalisation *(configurable)*
With `TYPE_TEXT_FLAG_CAP_WORDS` or `TYPE_TEXT_FLAG_CAP_CHARACTERS`, every word start is auto-armed to uppercase - including mid-sentence words, which is surprising relative to normal typing. A user who reflexively presses Shift to capitalise the next word would instead toggle the already-armed uppercase back to lowercase. To prevent this, a Shift press that would switch from a field-mandated uppercase to lowercase is ignored during a short grace window after the word start. Once the window elapses, Shift toggles normally, so a deliberate lowercase override remains possible. The guard applies only to field-mandated capitalisation outside a regular sentence start; ordinary sentence-start capitalisation is unaffected. The window length is configurable via a slider from 0 to 500 ms (C-07); a value of 0 disables the guard entirely.

### No Sentence Start After a Comma-Terminated Line *(configurable, default on)*
In multi-line text (typically e-mails), a line whose last non-whitespace character is a comma does **not** end a sentence: the next line that contains text - blank lines in between are skipped - is **not** treated as a sentence start and is therefore **not** auto-capitalised. This covers the standard German salutation, where the greeting line ends in a comma and the body continues in lower case:

```
Hallo Max Mustermann,

danke für deine schnelle Antwort.
```

Here "danke" must stay lower case. No semantic recognition of the salutation is required; the purely structural rule *"a content line immediately following a comma-terminated line is not a sentence start"* is sufficient, and this pattern does not occur in any other everyday context. The remaining linguistic rules still apply (nouns and proper nouns are still capitalised; explicit user input still wins). This behaviour is bound to a boolean setting (C-10) so it can be disabled, but the **default is on**.

### No Sentence Start After Known Abbreviations and Enumerators
A period does **not** start a new sentence when it terminates a known abbreviation or an enumerator, so the following word is **not** auto-capitalised (unless another rule - a noun, a proper noun, or explicit user input - independently applies).

- **Known abbreviations:** abbreviations whose canonical form always ends in a period, either already present in the dictionary (e.g. `usw.`, `z. B.`, `d. h.`, `ca.`, `Nr.`) or learned from the user's own input. Such an entry is flagged as *abbreviation* so its trailing period is understood as part of the token rather than a sentence terminator.
- **Enumerators:** a run of digits followed by a period at a list position (e.g. `1.`, `2.`, `10.`) is an ordinal / list marker, not a sentence end.

D-434: the known-abbreviation list itself is the active language's own - not, as before this fix, always
German's regardless of which language is actually active (a genuine cross-language leak: any non-German text
silently had its sentence-boundary detection run against German abbreviations like `bzgl.`/`zzgl.`). Bundled
for English inside the APK, or an installable language pack's own optional `abbreviations.tsv` (D-280/D-281's
same per-language-file convention as the L-05 AltGr hint set) for every other language; a language with no
file of its own falls back to the compiled-in German list - functional but not tailored, the same fallback
role `KeyboardLayout.DEFAULT_LETTER_HINTS` already plays for L-05 - rather than having no abbreviation
handling at all.

---

## 7. Autocorrect Policy

### A-01 - Valid Words Are Protected, With a Bounded Override
D-688: a real inflected form is protected like this too, even if the word list does not contain it ("neurotischem"): never
autocorrected, never split. It needs a language pack with word forms. Rare homographs and archaic forms do not count, and a
blacklisted form has no protection. A known word is also never replaced by one that shares a word family with it.

If the typed word exists in the dictionary, no automatic substitution occurs by default - even if a similar
word is more frequent. This is not an absolute veto: a known word can be overridden by a correction
candidate that is (a) a cost-1 (single adjacent-key) edit, **and** (b) confident enough per D-353's own
graduated confidence measure (§36) - originally a flat "100× more frequent" bar (D-244, raised from an
original 50× after a real regression, see `AdaptKey-History.md`), now a log-scaled ratio score compared
against C-22's own configurable threshold, calibrated to the same real cases the flat bar was. An
unknown-but-plausible regular-verb inflection of a known infinitive (e.g. "beurteilst" from "beurteilen")
is protected unconditionally, with no ratio check, since it has no independent frequency to compare. The
same protection applies to an unknown-but-plausible regular adjective comparative/superlative of a known
positive (e.g. "zuversichtlicher" from "zuversichtlich") - excluding a positive that resolves to a noun,
since German nouns take no comparative/superlative degree at all. This
protection is removed entirely for a blacklisted word (A-04) - the bundled blacklist deliberately includes a
few cross-language confusables (e.g. `sue`, `ddr`, `aks`) specifically so ordinary autocorrect can win
over them despite each being a genuine dictionary entry in some language.

D-687: **a foreign word one slip away from a common German word is corrected if something speaks for the slip.** Otherwise a word
that another installed language knows (frequency 50 and more) stays as typed. The exception needs a German word with a frequency of
300 and more (`ForeignNearMiss`):
- **One consonant typed once instead of twice** ("bite" gives "bitte"): corrected if the German word is at least twice as frequent. It wins
  over a word with a neighbouring key, however frequent that is ("kan" gives "kann", not "man").
- **A neighbouring key** ("day" gives "das"): corrected if the tap was near the border to that key, or if the German word is at least 75
  times as frequent ("due" gives "die").
- **Everything else** is left to the mini-LLM, see §53. Without it the word stays.
- **Nothing is corrected** after a clearly foreign word: the last word of the sentence so far that only one of the languages knows
  decides, looking back four words. The same holds for words in capitals, for a word German knows itself ("vpn", "kit"), and after an undo (A-07).
- A foreign word is still never learned. The commit log shows the decision as `nearMiss:`.
- Only in German; other languages need a review of their word pairs first (`LanguageRules.correctsForeignNearMisses`).

D-403: the 100× override above never fires against a word the user has personally taught the keyboard -
whether fully self-taught (W-01) or a deliberately different-cased override of an otherwise-bundled entry
(W-04) - regardless of how low its own frequency is. This is a deliberate exception to the ratio itself, not
merely a higher bar: a freshly-learned word's own frequency is set to exactly its reinforcement count
(starting at 1, see W-02), a fundamentally different kind of number than a bundled dictionary's real corpus
frequency, the thing the 100× ratio was actually calibrated against - without this exception, almost any
newly-promoted word (an acronym, an abbreviation) stayed permanently vulnerable to being silently corrected
away by any ordinary, moderately common cost-1-adjacent word, no matter how many times it had already been
deliberately taught.

D-404 Tier 2: the ratio override also never fires when the typed word and the candidate belong to the same
dictionary word family - resolved via the D-412 `lemma` link (either side is the other's base form, or both
link to a shared third base, e.g. "lief"/"läuft" both under "laufen"). This closes the exact gap D-404
originally named: a far more frequent inflected sibling (e.g. plural "Kugeln" against a typed singular
"Kugel") must never silently replace a correctly-typed word purely for being more common in the corpus - a
family sibling is by definition a genuine, currently-in-use word, never the coincidental dictionary-noise
collision the ratio rule exists to catch (`due`/`ddr`), so no ratio is even computed once a family match is
found. Coverage follows wherever the D-412 linking/generation passes actually reached - German (§305-§322,
§360), English (D-422), Greek (D-424), and - since D-444 - French and Spanish are all lemma-populated; since
D-445, Portuguese is lemma-populated for VERBS from Wiktionary directly - its own native Wiktionary source
does not document regular noun/adjective inflection as generatable form data at all (a confirmed source
limitation, not a scope choice - see `AdaptKey-Progress.md`'s D-445 entry). D-445-followup added a further,
narrower noun/adjective family signal via a conservative rule-based PLURAL generator (singular<->plural only,
not full paradigms, and only for the mechanical suffix classes that generator judges safe - see that entry's
own scope limits), so a noun/adjective family match can fire for Portuguese today in that one narrow case,
still well short of German/English/Greek/French/Spanish/Italian/Dutch's own full Wiktionary-sourced coverage.
Since D-446, Italian is fully lemma-populated (nouns, verbs, and
adjectives alike - its own native Wiktionary source documents all three richly, unlike Portuguese). Since
D-447, Dutch is likewise fully lemma-populated (nouns, verbs, and adjectives alike). Since D-448, Polish is
likewise fully lemma-populated (nouns, verbs, and adjectives alike - the richest inflectional coverage of any
language built so far). Since D-449, Turkish is likewise fully lemma-populated for nouns, verbs, and
adjectives (though, unlike every other implemented language, it has no `PREPOSITION`-tagged words at all - a
postpositional language, see that entry's own note). Since D-450, Swedish is only partially lemma-populated -
no native Swedish Wiktionary edition exists, so the thinner English-Wiktionary-of-Swedish fallback source
only documents real grammatical/lemma links for about 8.4% of the dictionary's base entries (44,084 lemmas +
2,287 proper nouns of 374,316); the remaining words carry no `NOUN`/`lemma` data at all, a confirmed, honestly
documented source limitation with concrete app-level impact (see `AdaptKey-Progress.md`'s D-450 entry) - not
a scope choice, and not the same "fully lemma-populated" state as any native-edition language above. Norwegian
Bokmål shares the identical, honestly documented thin-fallback state (18,794 lemmas + 1,138 proper nouns of
220,865, about 9.0%). Since D-450, Danish is likewise only partially lemma-populated (18,715 lemmas + 1,553
proper nouns of 138,330, about 14.7% - the richest ratio of the three Nordic fallback-sourced languages so
far, still well short of a native-edition language's full coverage). Finnish is likewise only partially
lemma-populated (89,509 lemmas + 7,260 proper nouns of 380,516, about 25.5% - richer than the other three
Nordic languages, reflecting its own particularly rich fallback source), with a second, genuinely different
limitation on top: per an explicit user decision (D-450, the paradigm-size structural finding), Finnish's own
noun/adjective Wortfamilien generation was deliberately capped to the core case x number paradigm, excluding
real possessive-suffixed forms (e.g. "taloni") - so even a tagged Finnish lemma's family-match override will
not recognise its own possessive-suffixed forms, a bounded, user-approved scope limit distinct from the
"thin source" limitation the other fallback-sourced languages document. Since D-450, Czech - despite having a
real NATIVE Wiktionary edition, unlike the Nordic languages above - is similarly only partially
lemma-populated (32,140 lemmas + 3 proper nouns of 353,591, about 9.1%): here the limiting factor is this
native source's own coverage BREADTH (how much of the real corpus vocabulary it documents at all, including
an unusually thin proper-noun catalogue - only 7 raw entries in the whole file), not richness per documented
word the way a fallback source is thin - a genuinely different reason for a similarly low ratio, see
`AdaptKey-Progress.md`'s own D-450 entry. Slovak is likewise only partially lemma-populated (6,314 lemmas +
3,044 proper nouns of 144,615, about 6.5% - the lowest ratio of any fallback-sourced language in this round,
directly reflecting its own source being the smallest fallback source checked so far). Hungarian is likewise
only partially lemma-populated (26,115 lemmas + 2,435 proper nouns of 362,799, about 7.4%), with the same
possessive-suffix-form scope limit Finnish documents (D-450, applied consistently to Hungarian's own
identical agglutinative structure - see `AdaptKey-Progress.md`'s own D-450 entry). Romanian is likewise only
partially lemma-populated but with the RICHEST fallback-source ratio of any language in this round (46,888
lemmas + 14,200 proper nouns of 210,494, about 29.1%). Croatian is likewise only partially lemma-populated
(17,856 lemmas + 2,013 proper nouns of 149,011, about 12.0%), sourced from the shared Croatian/Bosnian/
Serbian "Serbo-Croatian" Wiktionary edition (D-450). Bosnian is likewise only partially lemma-populated
(15,953 lemmas + 1,931 proper nouns of 88,637, about 18.0%), sharing the identical Wiktionary source.
Estonian (5,362 lemmas + 1,394 proper nouns of 165,557, ~4.1%), Latvian (7,534 lemmas + 1,156 proper nouns
of 88,979, ~8.5%), and Lithuanian (5,274 lemmas + 1,614 proper nouns of 113,936, ~6.0%) are likewise only
partially lemma-populated (D-450). Malay - despite having a real NATIVE Wiktionary edition - is likewise
only partially lemma-populated (5,713 lemmas + 233 proper nouns of 79,621, ~7.5%): here the limiting factor
is this native source's own real, honestly-documented Wortfamilien scope for verbs/adjectives (near-zero
conjugation data - Malay's real affixation-based verb morphology is catalogued as separate lemmas, not
inflected forms), not source thinness the way a fallback source is thin (D-450). Indonesian - also a real
NATIVE edition - is likewise only partially lemma-populated (12,916 lemmas + 2 proper nouns of 188,870,
~6.8%), limited by this source's own thin proper-noun coverage and a real calibration-bug fix (D-450: a
self-reduplication backwards-lemma pattern shared with Malay, found and fixed) that left 0 adjective
family-match signal. Swahili (7,059 lemmas + 406 proper nouns of 27,677, ~27.0%) and Tagalog (15,498 lemmas
+ 3,027 proper nouns of 36,957, ~41.9% - the richest fallback-source ratio of this entire 18-language round)
are likewise only partially lemma-populated (D-450). A word/language pair the
linking passes never reached simply yields no family match, leaving the ratio check as
the only signal, exactly as before D-404 Tier 2. Scoped deliberately narrowly to this one ratio-override gate
(§44) - D-404's own tier-2 framing never proposed touching ordinary suggestion-bar ranking or the unrelated
unknown-token confidence formula (D-353's `forUnknownToken`), and neither was touched here.

### A-02 - Punctuation Is Not a Context Reset
A comma does not clear the prediction context. N-gram patterns such as `", dass"` or `", die"` are trained and suggested as independent entries. The mini-LLM sees the full sentence and is not subject to this limitation in any case.

### A-03 - Language Detection from Context
A character-trigram classifier identifies the current writing language from recent words, gated to at least
two words of context (a single word's own sample is too statistically noisy). Suggestions and autocorrect
are filtered per language. The classifier's own per-token routing interacts with the explicit active-language
toggle (G-01): a configurable run of consecutive words classified in a different language than the one
currently active (C-23, D-398, default 5) triggers a real language switch, not merely per-token filtering -
or never does, when that threshold is set to 0 (off).

D-458: the context string fed to the classifier is the real, already-committed document text immediately
preceding the token plus the token itself, joined with no separator of its own added - the preceding text
already carries whatever real whitespace actually separates it from the token (e.g. a previous word's own
trailing space), so inserting an additional one produces a spurious double space from the second word of a
field onward. A real device log confirmed this genuinely confuses the classifier's own matching into reading
an otherwise perfectly ordinary short second word as foreign, suppressing every suggestion for it - fixed at
both call sites that build this string.

D-684: the whole detection rests while the setting "Foreign words" is at "Correct" (C-31, §59).

D-557: the verdict's reach is narrowed to what A-03 always meant. Holding autocorrect back at commit time
stays (that is "leave the text as typed"); emptying the suggestion bar on the same verdict is gone - chips
are display-only and can never rewrite text, so a foreign context now shows the ordinary completions, pinned
continuations and repair chips as usual (the user's decision: it does not matter if autocorrect misses in
such a context, but the chips must be unimpressed by it). The one chip that promises a rewrite stays gated:
the S-06 pending preview degrades to the capitalisation-only preview under a foreign verdict, so the bar
never promises a correction the commit side will not make. The narrowing also closes the sharpest form of
the D-458 report: the verdict itself is noisy on short samples - a word plus the next word's first letter is
already a two-"word" context the 30-profile bundle misreads as foreign for 37% of all letter combinations
(measured: "Brot m" as Czech, "Teile m" as Romanian, `Kaffee `/`Problem ` with every first letter) - and
that used to read as "sometimes no chips at all".

### A-04 - Blacklist for Unwanted Words
Words can be permanently excluded from suggestions and autocorrect. The blacklist is persisted in SQLite and
survives app updates, with a category distinction between a bundled entry and a user-added one. A small
bundled cross-language-confusables set (`sue`, `ddr`, `aks`, ...) is seeded by default (see A-01).
Blacklisting keeps a word typeable/known while it can never surface as its own suggestion again. D-442:
English curates its own small, separate bundled set too (`ij`, `iz`, `iy`, `ae`, `ne` - short tokens confirmed
not to be real standalone English words, found via a real QWERTY-keyboard-adjacency confusables scan) - each
language's own list is independent and never shared or generalised across languages (confirmed explicit
design intent, see the A-04 closure note in `AdaptKey-Progress.md`). The blacklist editor (C-05) shows only
user-added entries by default - a bundled entry is rarely of interest and should rarely be removed at all -
with an explicit toggle to reveal bundled entries too. Its own language selector opens on whichever language
the keyboard itself currently/last had active (G-01), not always the first entry in the list - the same
default the Learned Words editor (W-01) also uses. Also interacts with the provisional pending-blacklist
mechanism for a self-taught word (G-04/W-01). The exclusion is lasting across every learning pipeline, not
merely suggestions/autocorrect: a blacklisted word is never counted toward W-02's promotion threshold and
never force-learned (D-13) either, so simply retyping it enough times cannot silently promote it straight
back into the learned dictionary.

D-473-followup: pre-1996-spelling-reform relics of otherwise ordinary common words (e.g. `daß`, `muß`,
`Rußland`) are **not** a blacklist mechanism any more - they were originally seeded as a curated bundled
blacklist entry set, but this kept each word typeable/known by design, which turned out to be the wrong
shape for what was actually wanted: these words should not exist in the dictionary at all, so that someone
who deliberately wants the archaic spelling has to teach it to their own personal dictionary first. Removed
from the dictionary outright instead (data-only; the modern spelling was independently confirmed to already
be the dominant, living form in the same corpus before any of this was curated, and stays completely
untouched either way, as does any proper noun/surname/place name sharing the same ß-vs-ss shape, whose own
spelling was never an error to correct in the first place).

D-473-followup: the blacklist editor's own per-entry dialog (tapping an entry to remove it) now matches the
Learned Words editor's (W-01) dialog shape, for consistent usability between the two screens - a neutral
title (not repeating the tapped word, unlike W-01's own word-as-title), the word itself shown directly below
exactly as W-01 shows it, next to the same copy-to-clipboard button, but read-only here (there is nothing to
save, unlike W-01's own casing-correction field) with no positive/save button at all. "Remove" takes the same
position W-01's own "Forget" occupies; Cancel is unchanged.

D-606: the blacklist has a second, case-sensitive half - each language's store carries a `blacklist_casing`
table of exact surfaces (never lowered), consulted only by the learning pipeline's promotion gate, written by
the "Groß gelernt: X" confirmation chip's drag-down rejection (origin `CAPS_REJECT`, see W-04's addendum).
Where the folded table above cannot express "only the capitalized spelling" (its key is lowered at write and
at every lookup, so a row for "Fröhlich" would also condemn the stock word "fröhlich"), the casing table
matches exactly: a rejected "Fröhlich" can never be promoted again while the bundled stock word keeps its
readings, suggestions and next-word context untouched. The editor lists these rows beside the folded ones,
under their exact surface with an "exact spelling only" suffix; removal goes through the exact-match API and
never touches a folded row that may legitimately coexist. They travel through backups (§21, v3) like any
other personal exclusion. Documented for a future round, deliberately not fixed here: the folded table's
conflation also exists on the GESTURE path - a trash-drag/forbid aimed at a capitalized bundled word writes
the folded key and takes the stock word with it (marked at [SqliteDictionaryStore.blacklist] and the
service's onBlacklistWord entry).

### A-05 - Retroactive Word Split on Missed Space
D-410: the inseparable-verb-prefix veto, the feminine-`-in` exception, and the regular-verb/adjective-
inflection protections described below are all specifically German grammar - they apply only while German is
the active language (`LanguageRules`, resolved per active language; every other language gets a no-op that
never vetoes a split on these grounds). Before D-410 these ran unconditionally regardless of active language.

When the current token is not a valid word and is not a plausible regular-verb inflection or adjective
comparative/superlative (see A-01), and it can be split into two dictionary words at (or near) the position
of a space-ambiguous tap (T-05) or a fully missed
space, the offending character is replaced with a space (or a space is inserted) and the token is committed
as two words. The current gating: each half must individually clear a minimum frequency floor; a split where
**both** halves are nouns is rejected (a function-word-plus-noun pair, e.g. "und"/"das", is accepted); prior
bigram co-occurrence between the two halves is a scoring signal only, never a gate, so a first-time-typed
compound typo can still split correctly even with no recorded history. A left half that is one of a fixed set
of German inseparable verb prefixes or productive negation/intensifying prefixes (`ver-`, `zer-`, `ent-`,
`emp-`, `be-`, `ge-`, `miss-`, `er-`, `un-`, `ur-`, `wider-`) is rejected outright (e.g. "unglücklich" is never
split into "un"/"glücklich") - deliberately excluding the variable separable-or-inseparable prefixes
(`über-`/`um-`/`durch-`/`unter-`/`voll-`/`hinter-`/`wieder-`), each of which is also, itself, a common
standalone German word, so blocking them would reject far more genuine two-word missed-space splits than the
compound-prefix false positives it would prevent (`"wieder holen"` vs. `"wiederholen"` being the textbook
case). A prefix in the protected set is itself exempted from this rule once its own standalone dictionary
frequency exceeds a fixed ceiling - `er-` (the pronoun) is the one case in practice, since blocking it
unconditionally would prevent a genuine split like "erkommt" -> "er kommt". Symmetrically, a right half of
exactly `-in` is rejected when the left half is a plausible German masculine agent/relation noun stem - the
single most productive German feminisation pattern (a known noun ending in `-er`: "Lehrerin", "Spielerin",
"Fahrerin") plus a curated set of common non-`-er` stems (e.g. "Arzt"/"Chef"/"Koch"/"Nachbar"/"Student") -
so "Schneiderin"/"Zuschauerin"-shaped words are never torn into a noun plus the standalone preposition "in".
Unlike the left-prefix case, no frequency-ceiling exemption applies here: "in" is always an extremely common
standalone word regardless of context, so the same mechanism cannot separate a genuine "noun in" phrase from
a feminine-noun false positive - checked, not guessed. Half resolution also tries
umlaut/ß-unfolding (e.g. "uber" resolves via "über") before giving up, per the umlaut guiding principle - the
restored, diacritic-complete spelling is what actually gets committed for that half (e.g. "gehortes" ->
"gehört es", not the literal "gehort es"), while the still-composing preview's own colour spans (S-05) stay
positioned over the literal typed characters, since that is what is actually on screen while the token is
still being edited. A split is vetoed whenever any confidence-cleared single-word correction exists at all, and - when nothing
vetoes it - the split itself must also clear its own confidence bar before it may apply silently (D-473, see
below). A live two-span colour preview is shown while composing (S-05). Spatial proximity alone is never
sufficient - a valid linguistic split is required.

D-352: a configurable mode (C-21) governs how eagerly this whole mechanism may act, independent of the
gating above - **Automatic** (the default, described above), **Chip only** (a found split is never applied
silently; it is instead offered as a pinned, position-1 suggestion chip - S-01's own "a mid-word connector
split" precedent, D-122 - so the user decides), or **Off** (the mechanism does not run at all, no chip
either). Scoped to A-05 alone; A-06 and D-122's own mid-word connector-split suggestion (triggered only by
the user deliberately re-editing an existing word, never by ordinary forward typing) are unaffected.

D-306: the "not both nouns" gate is only as good as the bundled dictionaries' own part-of-speech tags - a
mistagged or untagged entry can defeat it. Reported directly: a learned compound ("Tippstil") split into
"Tipp"/"til" because "til" (a rare given-name fragment, frequency 26) carried no proper-noun tag at all.
Root-caused to a bundled-dictionary data-quality issue, not a code bug: both `dict_de.tsv`/`dict_en.tsv` are
Wikipedia-corpus extractions and carried thousands of untagged rows (markup tokens, foreign proper nouns,
scientific epithets, software names) that could never be rejected by this gate in the first place, since an
empty part-of-speech set can never match "noun". Cleaned up once (D-306) - every remaining entry in both
dictionaries carries a valid tag - but a mistagged-yet-tagged entry (like "til" itself, retagged `NOUN`) could
still recur; a bundled-dictionary contribution should always carry a real part-of-speech tag, never leave it
blank, per `AdaptKey-Language-Contribution-Guide.md`.

D-420: the left half's own capitalisation context now derives from the original typed token's first
character, not from `SplitResult.resolvedLeft` (always lower-case by contract). Reported directly: a
sentence-start "Komischerweise" split into "komischer weise" instead of "Komischer Weise" - the split's own
first-character explicit-capital signal was silently discarded, since it was being probed against the
already-lower-cased left half instead of the real typed text. Closes the previously-open design question
here (a split now preserves whatever capitalisation the user actually had at the split point - a sentence-
start-armed capital or a deliberately hand-typed one are structurally identical signals) without needing any
sentence-start-specific logic: Rule 1 ("explicit user input always wins") simply reaches the left half
correctly now. The right half is never a sentence start by construction, so its own context is unaffected.

D-404-followup: **a split may now only be attempted once every other correction mechanism has already had its
own chance and found nothing** - reported directly from a real repro ("Trobaner" splitting at the "b" instead
of correcting to "Trojaner", a genuine adjacent-key slip T-02's own raw-coordinate search would have found).
The raw-coordinate-correction search (T-02/T-03) is now computed *before* the split decision (previously
computed only afterwards, as a last resort once a split had already had its own, unprotected chance to win),
and a non-null result vetoes the split exactly like `bestCorrection()`'s own high-confidence flag already did -
a split must never win merely because it was decided first, only because nothing safer was actually available.

D-404-followup: a curated set of common German adverbs/particles that frequently form the first element of a
genuine compound noun (`schon`, `wohl`, `hoch`, `tief`, `voll`, `halb`, `fern`, `nah`, `kaum`, `fast`) is
rejected as a split's left half whenever the right half is itself a known noun (e.g. "Schonfenster" is never
split into "schon"/"Fenster") - bound to the German `LanguageRules` implementation (D-410), like every other
grammar-specific veto in this section, not applied cross-language. Unlike the inseparable-verb-prefix set
above, each of these is also an entirely ordinary standalone word, so the veto only fires when immediately
glued to a noun - the shape a genuine compound takes, since normal phrase syntax requires an inflected ending
before a noun ("volles Glas", never bare "voll Glas"); the same particle followed by something that is not a
noun ("schon gut") still splits normally. Curated by hand, not algorithmically derived, and not claimed to be
exhaustive.

D-473: **the split-veto condition and the split's own confidence were both real gaps, closed together after a
real-device false-positive report batch.** Previously, a competing single-word correction only vetoed a split
when it was found within a single adjacent-key edit (`bestCorrectionFor().highConfidence`) - a cost-2
correction (e.g. a missing letter: `"trotzde"` -> `"trotzdem"`, `"allerding"` -> `"allerdings"`, `"direk"` ->
`"direkt"`) could already clear the same confidence bar every other silent correction in this app needs, and
still be discarded outright in favour of a split with no confidence check of its own at all. Two fixes,
addressing each half of that gap:
- The veto now fires whenever *any* confidence-cleared correction was found, not only a single-adjacent-edit
  one - "found at all" and "confidence-cleared" are the same condition by construction, since the correction
  search itself already requires clearing that bar to return non-null.
- `CorrectionConfidence.forSplit` gives the split candidate itself a real, graduated `[0, 1]` score for the
  first time - each half's dictionary frequency run through the same noun-aware curve `forUnknownToken`
  already applies to an ordinary correction candidate (D-227's "a rare noun is disproportionately a Wikipedia
  extraction artefact" reasoning), multiplied together so the split is only as confident as its weakest half.
  Compared against the active `AutocorrectAggressiveness` level's own auto-apply threshold before the split
  may apply silently - `TokenRepair.trySplit()` itself is never filtered by it, so a low-confidence split
  still surfaces as a chip/live preview exactly as before, only silent auto-apply is newly gated. This is the
  backstop for the case the veto above cannot reach: no competing correction exists at all (`"Schwimmtasche"`
  -> `"schwimmt"` + `"Asche"`, the other reported case) - confidence 0.73 there, clearing only the most
  permissive level, down from firing at every level unconditionally before this fix.

D-504: the split's silent application is decoupled from the aggressiveness level and gets its own,
much stricter bar. Two halves, one code one data: (1) `CorrectionConfidence.forSplit` returns exactly
0.0 when either half's own resolved dictionary frequency is below 300 (the established "trustworthy"
bar), and the two silent call sites compare the winning split against the split-specific
`SPLIT_AUTO_APPLY_CONFIDENCE = 0.90` instead of the active `AutocorrectAggressiveness` level's
auto-apply threshold - a split rewrites two words, so it no longer scales with C-22's slider (C-21
still governs Automatic/Chip only/Off). Chips and the live preview are untouched: `TokenRepair`
never filters on confidence, so a sub-floor split is still offered, just never applied silently. The
product structure alone protects nothing - the non-noun frequency curve saturates at 25, so one
reasonably frequent noun half carried any partner silently (the measured D-493 case: "sch" 84 ×
"Meißen" 352 = 0.77 ≥ 0.75). (2) The dictionary data itself: `dictionaries/clean_dict.py` (see the
contribution guide's cleanup section) removes the corpus noise those gates had been working on -
vowel-less split-half fragments ("sch" itself), zero-doubt foreign strays, and the uncommon-proper-
noun population below frequency 500, decided word-vs-name by the curated Wiktionary noun-lemma
shield (German surnames ARE common nouns - frequency alone cannot make that call) with a
hand-reviewed band; 193,814 → 189,781 German rows, pack version 49. Validated in both directions on
the real dictionary: usage-weighted silent recall over 37,851 joined attested bigrams 84.7%
(wrong-position silent share 2.7%); on the broad random population 139 of 35,280 structural splits
would still apply silently.

### A-06 - Retroactive Word Merge on Spurious Space
The inverse of A-05. When a space was registered from a letter-ambiguous tap (T-05) and the following token is not a valid word, the system tests whether removing that space and prepending the letter inferred from the tap's x-coordinate yields a valid or high-probability word. If so, the spurious space is removed and the reconstructed word is committed (e.g. `aber  ald` -> `aber bald`, where the intended `b` landed on the space bar). As with A-05, a valid linguistic result is mandatory; the spatial signal only nominates the candidate.

D-391 (§44) generalises this beyond A-06's own narrow, tap-evidence-gated scope: at the ordinary commit of
any token that is not itself already a valid word, every letter physically sitting in the row above the
space bar on the active layout is tried as a connector between the *previously committed* word and the
current one - not just one inferred letter, and the two words genuinely fuse into a single result rather
than only ever repairing the right-hand one (e.g. `Ar eitstag` -> `Arbeitstag`, where neither fragment makes
sense alone but the fused word does). Gated by its own confidence measure and a dedicated, off-by-default
setting - see §44 for the full mechanism.

### A-07 - Post-Commit Autocorrect Undo
After a commit that involved any correction - spelling autocorrect, diacritic/umlaut restoration, an A-05
split, or a D-391 cross-word fusion (§44) - a backspace issued after the commit restores the originally
typed text, including rejoining a split back into one word or a fusion back into its two original words.
One deliberate exception widens this beyond "a correction": accepting a B-03
hyphen-compound chip also arms this same window, even though it replaces typed text with something the user
chose rather than something the app silently changed - see B-03 for why. The undo window survives any number
of intervening **whitespace** keystrokes (Space,
Enter) rather than closing on the very next keystroke regardless of kind - only a genuine non-whitespace
character (a letter, digit, or punctuation mark) closes it, or the caret being moved away explicitly (see
below). While any such whitespace still sits between the caret and the committed text, a Backspace removes
only that one character ordinarily - exactly as any other Backspace would - and the window stays armed;
only once the caret is genuinely back at the committed text itself, with nothing left in between, does a
further Backspace trigger the actual revert. This is why an accidental Enter reached for while meaning
Backspace, or several of them, does not permanently forfeit the revert - each is simply backspaced away
normally first, the revert only firing once, at the real boundary. This applies only to a plain tap after the
commit; it does not affect the whole-word delete gesture (G-02) or the ordinary shift-state-after-backspace
behaviour (Addendum to G-05). The undo also:

- **Un-learns the dictionary side** exactly, symmetrically reversing whatever unigram/bigram reinforcement
  or brand-new-entry creation that commit had just caused, deleting an entry outright if its count reaches
  zero rather than leaving a zero-frequency ghost. A split's undo reverses both halves. A D-391 fusion's
  undo reverses the fused word's own learning and, symmetrically, re-teaches whichever of the two original
  fragments the fusion itself had un-learned (see §44) - a fragment that independently resolved as a real
  word (never un-learned by the fusion in the first place) is simply left untouched either way.
- **Un-learns the touch model, but only narrowly:** only if the correction came from the raw-coordinate
  fallback (T-02) is the one substituted tap position reversed via T-03's exact algebraic inverse. An
  ordinary spelling/diacritic/split correction never touches T-03, since it carries no information about
  which physical key was mistouched.
- **Decrements the pending-learn counter** correctly, respecting the variable threshold (W-02: 2 for an
  ordinary word, 4 for a token recognised as a suspected unsplit compound or carrying an embedded mid-word
  capital).

D-403/D-359: the revert itself learns nothing towards the originally-typed word - not the unigram, not even
its n-gram context (the next confirmed retry, below, learns that anyway, so nothing is lost by not doing it
twice). Instead, exactly one further commit of that same, unchanged text is granted a single unimpeded
attempt: every correction mechanism (autocorrect, diacritic restoration, A-05 split, A-06/D-391 merge/fusion,
**and §6 capitalisation itself**) is bypassed for it, so it reaches the ordinary commit-time learning
pipeline uncorrected - an ordinary +1 towards promotion, identical to any other first-time, never-corrected
word, never a shortcut around W-02's usual threshold. This one-shot protection is consumed by the very next
commit regardless of whether it actually matches the reverted text - typing anything different in the
meantime simply is not protected, and ordinary correction rules apply to it immediately. (This exception is
scoped to an ordinary corrected-word revert; a revert of a wrongly-applied A-05 split still force-learns the
rejoined word immediately, as it always has.)

D-403/D-359-followup: **the retry was not actually protected against §6 capitalisation** until this
follow-up - root-caused from a real device log, not guessed: typing `"abt"`, auto-capitalised to `"Abt"`
(a real `NOUN,PROPER_NOUN` dictionary entry - §6 rule 3 fires unconditionally for a pure noun, entirely
independent of `suppressAutocorrect`), reverted via this very mechanism - the very next retry of `"abt"` was
silently re-capitalised to `"Abt"` again, every time, since `capitalisation.capitalise()` was never actually
part of the "every correction mechanism is bypassed" promise above, only the dictionary-substitution side
was. Every substitution mechanism already forces `corrected == typed` for a confirmed retry, so the fix
commits `typed` verbatim in that case, skipping `capitalise()` entirely - mirroring how a case-locked word
already bypasses "autocorrect, capitalisation (§6) and single-word correction entirely" (G-05) for the
identical "the user has hand-finished this" reason. Explicit user confirmation: a confirmed revert-retry
must be treated exactly like an autocorrect in this respect.

This mechanism depends on the `onUpdateSelection` self-recognition guiding principle (§1) and on a correct
single-character delete immediately after a mid-word reclaim (never deleting the whole reclaimed word) - both
must be kept intact by any future change in this area.

A genuine, non-collapsed text selection always takes priority over this mechanism - and over every other
pending special state (A-06's pending merge) - regardless of what happened just before it. (A-12's own
deferred space, D-416, needs no comparable carve-out here - it is never physically present to begin with, so
there is nothing a selection could collide with.) Backspace on a selection bluntly deletes it; any other key
bluntly replaces it. Neither
triggers the undo (or any other special behaviour) for that one keystroke; ordinary handling, including
whatever pending state a *later* commit newly arms, resumes cleanly from the next keystroke.

D-416: an A-05 split that also happens to end a sentence (e.g. `"ehvnicht."` -> `"eh nicht."`) needs no special
priority rule against this mechanism any more - A-12's deferred space is never physically in the document to
compete with the undo window's own armed tail in the first place, so the ordinary Backspace/undo handling
above already does the right thing unassisted: the first Backspace deletes the bare trailing mark itself (per
A-12's own new Backspace behaviour), a later one lands exactly at the split boundary and triggers the undo
normally. (Before D-416, the eager model's own physically-inserted space needed a dedicated carve-out here -
removed along with the eager mechanism itself, not merely relocated.)

Moving the caret away from an undo-eligible commit explicitly - a tap elsewhere - never lets a later Backspace
revert the wrong text. Rather than trying to catch the exact moment the caret moves (unreliable - an ordinary
edit can itself generate more than one reactive selection-update callback, so a single "was this expected"
check can be consumed by the wrong one and misfire), the revert verifies directly against the real document
immediately before ever touching it: only if the text right before the caret still exactly matches what the
window armed does the revert proceed; otherwise it is discarded outright and the Backspace falls back to an
ordinary single-character delete instead, exactly as if no window had ever been armed. This also covers any
other way the document could have changed underneath the window, not only an explicit tap.

### A-08 - Compound-Word Peeling (Suggestion Only)
For an unrecognised token, a known noun (4+ characters), optionally preceded by a German linking element
(Fugenelement), is peeled off the token's front and offered as a compound-split suggestion. Never applied
automatically.

### A-09 - Wide Fuzzy Match for Long Unknown Tokens (Suggestion Only)
A long unrecognised token is additionally matched against the dictionary with a wider edit-cost budget
(cost-4) than the ordinary correction search uses. Suggestion only, never auto-applied.

### A-13 - Missed-Backspace Recovery (Suggestion Only, D-377)
Recovers a badly garbled token where a Backspace was missed and a neighbouring key was hit instead (e.g.
`"welxmche"` for `"welche"` - an accidental `x` for `c`, then a Backspace attempt that landed on `m` instead).
Deliberately evidence-gated at the input level rather than a generic dictionary-coincidence search (a wider
A-09 candidate window was considered and rejected on false-positive-risk grounds - removing arbitrary
character pairs until something spells a known word has no real connection to what the user actually typed):
a token position only ever becomes a removal candidate when the *real recorded tap* that produced it landed
within one key's own width/height of Backspace's actual on-screen position - "one key away" is sufficient,
resolution-independent by construction (scales with the key's own measured size, not a fixed pixel radius).
Only that character and its immediate predecessor are ever removed together (mirroring what a real Backspace
press would have deleted right there), never an arbitrary window.

Gated identically to A-09: only attempted once the ordinary/fuzzy dictionary search has found nothing
*obvious* for the token - a real prefix completion (including a D-144 umlaut-unfolded or D-328 neighbour-
substituted-prefix variant), a close (cost ≤ 2) fuzzy match, or a recognised unhyphenated compound - and only
during the deferred/expensive fallback pass, never on the hot per-keystroke path. D-431: this is deliberately
*not* the same as the suggestion bar ending up completely empty - something can almost always be suggested,
including via A-09's own wider (cost ≤ 4), suggestion-only, "never trusted enough for autocorrect" last-resort
fallback. A coincidental last-resort match must not by itself veto A-13's own evidence-based recovery (e.g.
the `"welxmche"` example above: a genuine but rare German word, `"welsche"`, sits at a cheaper generic edit
distance than the correct `"welche"` reconstruction, purely because one of its differing letters happens to
sit on a keyboard-adjacent key - a coincidence with no bearing on what A-13's own tap-geometry evidence
already establishes). When both a last-resort match and an A-13 recovery exist side by side, both are offered
- A-13's own chip is simply pinned ahead, not exclusive. Suggestion only, exactly like A-09 - deliberately
never wired into the silent-correction chain, since even strong input-level evidence is not judged safe
enough to auto-apply without confirmation.

D-431-followup: a genuine, structural limitation, not a bug - device-confirmed by a real repro. The evidence
this mechanism needs (one real recorded tap per character, in lockstep with the token) only exists for
characters typed continuously within the current composing session. A word reclaimed from already-existing
document text (a tap into old text, or a field reopening with the caret already resting inside a word, D-421)
carries no tap history for its reclaimed portion at all - deliberately never fabricated (see
`reclaimSurroundingWord`'s own `tap` parameter) rather than guessed - so a single reclaimed character anywhere
in the token is enough to make the whole token ineligible, per the exact-length-match requirement both this
mechanism and T-02's raw-coordinate fallback share. Typing the same garbled word freshly, in one unbroken
session, is unaffected.

### A-10 - Mid-Word Connector-Split Suggestion
While re-editing mid-word, an unresolved bottom-row connector character (`c v b n m`, per T-05) between two
otherwise-recognisable halves is offered directly as a split suggestion, bypassing the ordinary bar-evidence
ranking entirely.

### A-11 - Backspacing Back Into a Recently-Learned Word Un-Teaches It
The last few words the app's own learning pipeline actually acted on (reinforced, counted toward promotion,
or promoted - whichever of A-07's own three outcomes applies) are remembered a while past the moment they were
committed. Whenever a plain backspace subsequently lands with the caret sitting right at the end of one of
these words again, it is un-learned on the spot - exactly the same reversal A-07 performs (count decremented,
an entry removed outright once its count reaches zero), just triggered differently. Unlike A-07, this is not
tied to the one keystroke directly after the commit: it survives any number of intervening keystrokes and
fires whenever the caret eventually returns, most commonly after backspacing back through one or more stray
line breaks that prematurely committed (and so, by the ordinary learning pipeline, also reinforced) a
half-typed word. No judgement about whether the word "looks like" a real one is ever made - a word that was
never actually reinforced or counted (e.g. one already shipped in the bundled dictionary) simply has nothing
to undo. A "Gelernt: X" chip (W-03) still showing for a word that gets un-learned this way is removed from the
bar immediately. Never interferes with an A-07 undo already in progress right after a commit - the two never
compete for the same keystroke.

This is a plain, symmetric reversal only - it never marks the word pending-blacklist and never blacklists it,
unlike a deliberate forget through drag-to-trash (G-04) or a removal from the Learned Words review screen
(W-01), both of which *do* mark the word pending-blacklist as a deliberate-intent signal (D-254: the "Gelernt:
X" chip's own shallow "Vergessen" zone, W-03, is deliberately exempt from this too now, for the same reason -
see W-03). Backspacing back into a word is the opposite kind of signal - typically just a typo/false-start
being cleaned up mid-flow, with no implication the word itself is unwanted - so treating it as a recurrence
candidate would risk escalating an ordinary word straight to a permanent blacklist entry the next time it is
typed (and, for the motivating half-typed-word case, it usually *is* typed
again immediately afterwards, correctly this time).

### A-12 - Deferred Auto-Space After Sentence Punctuation, With a Punctuation-Run Mode
D-416 replaced this feature's original eager mechanism (auto-inserting a real space the instant the mark
commits) with a **deferred** one: a sentence-ending punctuation mark (`.`, `!`, or `?`) - and, since D-320, a
comma too, treated identically for the space itself (see below for the one respect in which it differs) -
inserts nothing physically when it commits. It only arms a standing mode - the position right after the mark
is a genuine pending boundary, exactly like §6 rule 2's own live capitalisation pre-arm already works, just
now covering the space as well as the capital. The space (and, for `.`/`!`/`?`, the capital) is materialised
only once the very next real keystroke resolves what actually belongs there:

- **A letter or digit** that genuinely starts a new word, **or an emoji tapped from the emoji panel** (L-03,
  D-470 - the identical entry point [commitEmoji] shares with the letter/long-press-letter paths, since an
  emoji is exactly as much a new "word" for this purpose as a typed character): a real space is inserted
  first, then the character/emoji (capitalised per the already-armed Shift state, same as always, for a
  letter). **Exception (D-416-followup):** for a genuine sentence-ending mark (`.`/`!`/`?`, never a comma - a comma never arms a capital in the first place),
  if Shift's own auto-armed capital has been explicitly disarmed right there before the letter is typed, no
  space is materialised either - continuing directly with no separator, on the understanding that a deliberate
  lower-case override at exactly this position means "carry on, do not start a new, separated word". Whether
  Shift is currently armed is read live at the same moment the space decision itself is made, no state stored.
  **D-404-followup refinement:** Shift being off is only treated as that deliberate override when this position
  would genuinely have auto-armed a capital in the first place (re-derived fresh here, the same
  `sentenceStartBefore` check `armShiftForNextWord` itself uses) - for a known abbreviation/enumerator (§6's
  own "No Sentence Start After Known Abbreviations and Enumerators" rule, e.g. `"bzgl."`), Shift is correctly
  never armed to begin with, so there is nothing to override there: the space still materialises normally,
  even though Caps stays off, since two genuinely separate tokens are still being typed. Reported directly: the
  space-key's own pending dot stayed lit (a space genuinely was still pending) but no space actually
  materialised once the next letter arrived after a protected abbreviation - the original version could not
  tell "never armed" apart from "deliberately overridden".
- **Another mark from the same set**: glues directly onto the previous one (`"!?"`, not `"! ?"`) - no space
  is ever materialised between them, and the mode re-arms at the new position, so a run of any length
  (`"!?!"`, `"..."`, `".,"`) still glues together exactly as before, the eventual space only ever trailing the
  whole run.
- **A digit that continues a decimal number in progress** (D-320): glues directly onto the mark instead of
  getting a leading space - `"3"` `"."` `"1"` `"4"` (or the German `"3"` `","` `"14"`) comes out as
  `"3.14"`/`"3,14"`, not `"3. 14"`/`"3, 14"` - only when the mark was specifically `.` or `,` (never `!`/`?`,
  which carry no numeric meaning) **and** the character immediately before the mark was itself a digit. This
  is a soft, position-based heuristic, not a semantic one: a genuine new sentence that happens to start with a
  bare digit immediately after a numbered enumerator (e.g. `"Kapitel 3."` followed by a fresh sentence
  `"2 Punkte..."`) is a rare, accepted false-glue risk, matching this app's established soft-preference
  philosophy elsewhere (S-01/A-05/S-07) rather than an absolute rule.
- **A closing double-quote** (D-370): glues directly onto the mark too, exactly like another mark from the same
  set - materialising the space here would land it inside the quotes (`"Ja. "` instead of `"Ja."`). The pending
  mode carries forward past the quote rather than resolving at it: the very next keystroke that actually starts
  a new word (or continues the run) still sees the mark underneath the quote and materialises the space (and,
  where applicable, the capital) exactly as if the quote had never been typed. A quote landing directly after a
  bare mark with nothing composing is structurally unambiguous as closing - opening a new quote there with no
  space in between does not occur in ordinary text - so no open/close tracking is needed to make this call.
- **An explicit Space**: needs no special handling at all - nothing was physically written to reconcile, so it
  is simply an ordinary Space press. (D-670: such an ordinary Space press is also what arms the double-space →
  period window - a fast second Space press converts it into a sentence period; see §7's own D-670 subsection.
  The pending boundary itself stays resolved exactly as before either way.)
- **A Backspace**, with nothing typed since the mark committed: deletes the mark itself directly, on the very
  first press - there is no phantom space in the way any more to consume first. This is the one deliberate,
  permanent behaviour change from the eager mechanism this replaced.
- **Enter**, or the caret moving away/the field being left with nothing typed since: nothing was ever
  physically written, so there is nothing to clean up or leave dangling - a bare mark simply sits as the last
  character typed, exactly as if any other character had been typed there instead.

For `.`/`!`/`?`, capitalisation is armed for the next word immediately on committing the mark - safe to do
right away under this deferred model, unlike the eager one, since the position already counts as a pending
sentence boundary the moment the mark lands (see [SentenceBoundary.withPendingTerminatorSpace]). A comma's
own pending space never arms capitalisation - comma was never one of [SentenceBoundary]'s own terminator
characters, so a word typed straight after a comma's (eventually materialised) space is capitalised no
differently than after any ordinary Space, matching how a comma is never a sentence terminator regardless of
what triggers the space after it. Does not apply inside a login/URL field (E-01/U-01/P-01) - a `.` inside an
e-mail address or domain name must never grow an uninvited space into the middle of it - nor when the
punctuation lands mid-word (re-editing an existing token, D-119/D-120's own split-at-caret case).

A small, quiet dot above the space key's own label (see S-05's own "quiet confirmation" precedent) is the one
on-screen indication that the pending state is armed at all, since - unlike the former eager mechanism - there
is otherwise nothing visible to confirm it before the next real keystroke resolves it.

D-416-followup: the dot is also re-evaluated - and correctly cleared - after a plain caret move away from the
punctuation mark with nothing typed (a tap elsewhere, a drag), not only once a new word starts composing. It
previously stayed lit indefinitely in that case, since nothing re-checked it outside a commit/field-entry or
an actual keystroke starting a new word. Refreshed on the same debounced, composing-empty-caret-move cadence
S-10's own Reclaim chip already uses.

D-370: the dot also stays lit through a closing double-quote committed right after the mark, matching the
closing-quote bullet above - the space really is still pending at that point, only deferred past the quote, not
resolved, so the dot going dark there would be actively misleading.

D-470: an emoji committed via this app's own emoji panel (L-03) now materialises a genuinely pending mark's
trailing space exactly like a letter does - previously `commitEmoji` went straight to `commitText` with no
awareness of the pending state at all, so a period followed immediately by an emoji tap committed with no
space in between (`"Ja.😀"` instead of `"Ja. 😀"`). Scoped deliberately narrowly to this app's own panel: an
emoji inserted by a third-party app's own picker (e.g. WhatsApp's in-chat emoji button, which - where it
draws its own picker rather than deferring to this app's soft-keyboard emoji layer - writes directly into the
target field, bypassing this app's `InputConnection.commitText` calls entirely) is invisible to this
mechanism the same way any other externally-inserted text already is; there is no reliable, already-considered
hook for it that does not touch the composing-state/`onUpdateSelection` area §1's guiding principle flags as
historically fragile - left as a known, out-of-scope gap rather than guessed at.

### D-670 - Double-Space → Period, The Classic Smart-Punctuation Gesture [Double-Space Period]

D-670: two fast Spaces at a word end make the first one a sentence period - the Gboard/SwiftKey muscle
memory. The design keeps exactly one mental model: **the second Space press is reinterpreted as a period
keystroke**, not as a physical `". "` write. The service deletes the trailing space and feeds `'.'` through
the ordinary `handlePunctuationDelimiter` path, so the post-gesture document is byte-identical to a manually
typed period and every downstream mechanism rides the shared path untouched: D-416's pending auto-space arms
(the space-key dot lights - the gesture's own visible confirmation), the §6 sentence-start capital arms live
(D-405/D-406), D-651 cuts the n-gram chain, D-370's closing-quote carry applies, and the non-whitespace
commit forecloses any A-07/D-348 revert window still armed by the preceding word's commit (D-265's rule
inside `finalizeAndCommit`). No new state kind, no second flavour of "sentence end".

The **first Space behaves exactly as today in every case**; only the second press is reinterpreted, and only
under the full trigger contract (the pure decision lives in `DoubleSpacePeriodPolicy`, guard order there):

- **C-29 on** (the setting below) - an explicitly stored Off keeps the space key byte-identical to today;
- **field gates pass**: no conversion in URL/email/login fields (E-01/U-01, the same exclusion A-12's
  deferred space applies), no-suggestions fields, or password fields (the D-650 field concept); the
  incognito mode (D-669) deliberately does NOT gate the gesture - it is neither learning nor a personal
  read, and D-669 left the auto-space line unchanged in incognito fields;
- **the window is open**: the trailing space was written within `doubleTapDelayMs` (the shared G-05 slider,
  already D-348's/D-361's window - no new threshold) by one of the app's own commit paths (the ordinary
  Space branch, or a chip/glide acceptance's `suggestionTrailingSpace` - `"gut"` + chip + fast Space
  converts), and **no break site fired since**: any keystroke on a key other than Space, a long-press and
  its popup alternative, the D-269 selection consumption, a genuine external caret move — broken in the
  debounced caret-move reclaim's genuine-move branch, where the ledger's own-commit early-out has already
  exempted our own commit's echo (breaking in `onUpdateSelection` itself is indistinguishable from that
  echo and is what killed every pair in the first device round) — and every field change: the D-489
  mirror;
- **the precondition reads the real document** (the D-416 discipline): the character before the caret must
  genuinely be the written space, and the character before *that* one a word character - a letter of any
  script, or a digit (the `"1. "` enumerator idiom; D-320's decimal glue untouched, a space separates
  there). Punctuation (`"…"`, `")"`, `"-"`, a quote), an emoji and a second space never trigger - which is
  what makes `"Wort." + Space + Space` a non-case: the first Space resolves the pending state ordinarily,
  the second reads a `.` and stays ordinary (`"Wort.  "`, never `".."`);
- **nothing is composing** (a Space that would finalise a composing word is always a delimiter press) and
  **the tap carries no T-05 `LETTER_AMBIGUOUS` verdict** (that tap holds A-06's merge intent).

In the chip case the conversion disarms `pendingSuggestionSpace` before its own pre-delete: the deleted
space *is* the armed one, and D-29's space-eater (keyed on that flag inside `finalizeAndCommit`) must not
delete a second character behind it. A D-416 materialised space is deliberately NOT a window anchor - it is
always followed by composing text within the same keystroke, so the composing-empty guard makes it
unreachable as a first space.

**No undo machinery of its own** (the user's call): nothing is reverted by D-348, nothing re-targeted. The
accepted corner: an autocorrected word followed immediately by the gesture loses the one-gesture A-07
revert (the window forecloses at the period; today's bare double-space keeps it consumable across extra
whitespace) - the correction stays fixable by ordinary deletion, and Gboard has no revert at all. Cleanup
needs **one** Backspace: nothing has been typed since the mark committed, so A-12's direct-mark-delete rule
removes the period outright.

The C-29 switch ("Double-space makes a period", default **on** - the C-20/D-490 precedent) lives in the Key
behaviour screen beside the double-tap-delay slider, whose own summary names the gesture as the window's
newest consumer. One feature tip arms at the **first successful conversion** (the demonstration is the
lesson - the D-619/D-647 discipline). No feature-catalog entry: the D-661 editorial bar excludes
standard-keyboard behaviour.

---

## 8. Hyphen Handling

### B-01 - Hyphen as a Segment Separator
A hyphen splits a compound word into independent tokens for dictionary lookup, the learning model, and the
suggestion bar. "XYZ-Anteil" trains "Anteil", not "XYZ-Anteil" as a unit. A hyphen-committed fragment is
treated identically to a space-committed one by both bigram learning and next-word prediction (S-07).

### B-02 - No Automatic Capitalisation After a Hyphen
The segment following a hyphen is lowercase by default at commit time. Exception: the segment is a known
proper noun. A suggestion-bar chip for any candidate always displays its capitalised form through the same
§6 pipeline the commit path uses, so a chip can never visually disagree with what will actually be committed.

D-373: a second, independent exception - a segment whose own predecessor in the same hyphen chain was itself
capitalised also capitalises, even when the segment itself carries no proper-noun tag of its own ("Nord" in
"München-Nord", never independently tagged proper, still capitalises because "München" was). Two different
checks depending on *why* the predecessor was capitalised, a deliberate hybrid design: if the predecessor was
itself at a sentence start, a bare capital there proves nothing about its own grammatical status (any word can
open a sentence) - only propagates when the predecessor is independently a known noun/proper noun in the
dictionary, the same signal the plain B-02 exception above already uses. Anywhere else in the chain, the
predecessor's capital is trusted directly - a hyphen chain reads as one unit, so once one segment's
capitalisation is settled (however it got there, including a further D-373 propagation earlier in a longer
chain), the next segment should agree.

D-373-followup: reported not working at all - the fix above only ever changed the eventual *committed*
casing, never what Shift shows armed while the next segment is still being typed, so a user watching the
keyboard (rather than the finished word) saw nothing happen. Shift is now live-armed too, the moment the
hyphen's own next segment starts composing, mirroring what a genuine sentence start already does - but
deliberately only for the non-sentence-start branch above, the one that needs no dictionary lookup at all
(the identical raw signal the commit-time check itself uses there). The sentence-start branch still needs its
real dictionary check and stays commit-time-only, exactly like B-02's own original proper-noun exception
already was, silently capitalising at commit without ever live-arming Shift either - an existing, already-
accepted asymmetry this follow-up does not change.

D-373-followup (v2): a real device log showed the live-arm above was actually taking effect - the next
letter *did* commit correctly capitalised - but the keyboard's own Shift indicator visibly flickered on then
off in between, reading as "not working" even though the end result was right. Root cause: the debounced D-62
reactive reclaim ([reclaimWordAtCaret]) fires ~100ms after the hyphen commits (composing is empty there too,
the same trigger condition the live-arm above uses) and calls the same context-capture a second time - which
re-arms Shift correctly - immediately followed by its own, differently-motivated re-derivation
([armShiftForNextWord], D-313's reactive purpose for a caret landing on an existing word), which silently
overwrote it back to the generic "not a sentence start" answer. A new one-shot flag, consumed exactly like the
existing [shiftArmedByDelete] guard right next to it, tells that re-derivation to stand down when the arm it
would otherwise clobber was this specific hyphen-propagation case.

### B-03 - Proactive Completion Of A Repeated Hyphen-Compound
Each individual segment of a hyphen-joined chain is still learned/suggested exactly as B-01 already
describes - unchanged. Independently, the whole chain itself (two segments, or more - "Rhein-Main-Gebiet" is
no different in kind from "Trogata-Team", just longer) is *also* learned as one combined unit once it has been
typed out in full, unbroken by any non-hyphen delimiter, at least twice. Deliberately lower than W-02's own
"suspected compound" threshold (4): that higher bar exists to protect against a heuristic *guessing* wrong
about an ordinary token, whereas a literal, deliberately-typed hyphen chain repeated in exactly this spelling
carries no such false-positive risk - an accidental match is vanishingly unlikely. There is no cap on how many
segments a chain may have; a longer chain simply needs more hyphens typed in an unbroken run to close.

Once promoted, the full compound is offered proactively while typing a *prefix of its first segment alone* -
e.g. typing "Trog" alone can already surface the complete "Trogata-Team" as a suggestion, before its own
hyphen has been typed at all. This suggestion is a dedicated, always-pinned chip shown ahead of every ordinary
suggestion for the same token - never competing with them by score, since a completion needing this many
additional characters would otherwise be discounted far too aggressively by S-01's own prefix-distance
ranking to reliably win. The first time a given compound is promoted, it gets the same "Gelernt: X"
confirmation (W-03) an ordinary word's own promotion does.

Tapping the compound chip commits it in full and, uniquely among every suggestion kind in this app, arms a
dedicated A-07-style undo window of its own: an immediate Backspace right after reverts exactly that
acceptance (restoring the partial prefix that was actually composing beforehand) and un-reinforces the
compound's own count by exactly what accepting it just added. This is a deliberate exception to the rule that
an ordinary suggestion-bar tap is never undoable (the user's own deliberate choice, not a correction) - a
proactive whole-compound completion is a large enough, more surprising insertion that an immediate "take it
back" is worth the exception.

Typing the segments out normally (not via the chip) never triggers this undo, and never lets A-11 (backspacing
back into a recently-learned word) un-teach the compound's own count either - only each individual segment's
own count is affected the same way it always has been. The compound's own count is only ever reversed through
the chip's own dedicated undo above.

### B-04 - Underscore as a Word-Joining Character, Never a Separator
Unlike every other punctuation mark - including the hyphen (B-01) - the underscore never ends the composing
token: it extends it exactly like a letter, so a technical identifier (`MEINE_VARIABLE`) composes as a single
token rather than being torn into fragments at every underscore. A token containing `_` is additionally treated
as fully opaque technical content: no autocorrect, no fuzzy/compound-split suggestion, no §6 capitalisation
transform, and no personal-dictionary learning of any kind applies to it - stronger than the hyphen's own
segment-by-segment treatment, and closer in spirit to how an email/URL/login fragment bypasses §6 entirely
(§10-§12), but scoped by token shape (contains `_`) rather than by field type.

---

## 9. Word Prediction & Adaptive Learning

### Three-Tier Architecture

| Tier | Technology | Latency | Activation |
|---|---|---|---|
| 1 - N-gram | Personal dictionary (SQLite) | <5 ms | Always active |
| 2 - Language detection | Character-trigram classifier (on-device) | <10 ms | After punctuation, on suspected language switch |
| 3 - Mini-LLM | llama.cpp (GGUF; the vendored native runtime, the qwen3-model-transfer round) | 150 ms per word (Pixel 9a) | Once per finished word, only if enabled and installed (§53) |

The tier-3 model is not bundled with the app: it is installed by the user via a browser download plus a
system file picker (no `INTERNET` permission is used by the app itself), and can be independently enabled
or disabled (default on) regardless of whether a model file happens to be installed.

### Language Packs *(D-280)*
Only English's dictionary (tier 1) ships inside the app - every further language's dictionary, including
German's and Greek's, is an optional install, mirroring the tier-3 model's own browser-download-plus-
file-picker mechanism exactly (no `INTERNET` permission needed for this either). A pack also carries that
language's own AltGr/long-press hint set (L-05/D-281) alongside its dictionary, so a language's typing
experience - not only its dictionary - is tailored to it, not a one-size-fits-all German-derived default.
A settings screen (reachable at any time, not only in the setup wizard) lists every language with a real,
hosted pack, shows whether it is currently installed, and offers install/remove per language; installing or
removing one takes effect immediately, without restarting the keyboard. The setup wizard (§58) opens the same
screen as its first step, pre-suggesting a language purely from the device's own configured system languages (no network
call - the app already knows in code which languages it could ever offer).

D-385-followup: when the device's system locales suggest a real, matching pack, the wizard
opens the language-pack screen scrolled and
visually highlighted straight to that one row, instead of the plain alphabetical list of every language.
Generalises what D-385 originally discussed only for German to every installable pack alike, exactly the way
[`SuggestedLanguages`](../app/src/main/kotlin/de/froehlichmedia/adaptkey/language/SuggestedLanguages.kt) (the
underlying locale-matching mechanism, unchanged) already always worked. Where the device's locales match more
than one installable pack, only the top-ranked suggestion is highlighted this way - every other match stays
reachable exactly as before, one tap into the ordinary list, not hidden or demoted. The `INTERNET`-permission
constraint above still applies unchanged: this shortens the path to the right language's own Download/Import
buttons, it does not turn install into a single tap. See
[`AdaptKey-Language-Contribution-Guide.md`](AdaptKey-Language-Contribution-Guide.md) for exactly what a new
language needs (a dictionary and hint set always; a new compiled keyboard layout only when no existing row
geometry - QWERTY, QWERTZ, ... - is suitable, e.g. a language expecting AZERTY or a non-Latin alphabet - see
L-01) and how to contribute one.

D-307: since the app has no `INTERNET` permission at all, a language pack's own update state is tracked
entirely locally - each catalog entry carries a version number, bumped by hand whenever its hosted content
actually changes (e.g. D-306's dictionary-data cleanup), and compared against whatever version was recorded
at the last successful install. An already-installed pack whose catalog version has since moved on shows
"update available" instead of "installed" - a lightweight, no-download-needed hint, requiring an AdaptKey app
release to move (the version lives in this app's own compiled code) - no separate "check for updates" network
step, and no polling. An install predating this mechanism is simply assumed to be version 1 (every pack's own
starting version), so it reads correctly the moment its catalog version moves past 1, without needing any
migration step of its own.

D-308: the *authoritative* version is not this compiled-in hint, but a `version.txt` entry inside the
archive itself, so a language pack can be revised by its own maintainer (e.g. a community contribution)
without requiring a new AdaptKey release at all. The Download/Import buttons stay available for every
language at any time, even one that already reads as "installed" with no hint of an update - re-importing
always re-reads the freshly downloaded archive's own version and only actually applies it (overwriting the
installed files, reseeding the dictionary database) when that version is strictly newer than what was last
recorded; otherwise nothing on disk changes and the user is told it is already current. An archive with no
version file at all is treated as version 1, matching a first install's own default - see the language
contribution guide for why this makes omitting the file a real, if not fatal, mistake for a maintainer who
intends to ever revise their pack later.

D-310: every file inside a language-pack archive (`dict.tsv`/`bigram.tsv`/`hints.tsv`/`version.txt`) uses a
fixed, un-suffixed name - a downloaded pack is extracted into its own per-language subfolder on the device
rather than a shared flat directory, and the same fixed names are used for the bundled-English assets too
(one naming convention regardless of whether a language ships inside the APK or is downloaded separately).

D-505: the whole import/seeding pipeline streams - no pack's content is ever fully materialised in memory.
The original flow read every zip entry into a `ByteArray` first and then seeded the dictionary database from
whole-`String` files plus fully-built entry lists, which put the largest packs' *unpacked* content straight
into `OutOfMemoryError` territory (the Russian pack: 73 MB `dict.tsv` + 141 MB `bigram.tsv` = 214 MB
simultaneously against the ~256 MiB app heap; a community report confirmed the "Import failed" crash exactly
there, while the much smaller Serbian pack imported fine). Import now works in three narrow steps -
`readVersion` (a `ZipFile` random-access read of the tiny `version.txt` entry, so the version/language check
runs *before* any large work and an "already current" re-check extracts nothing at all), `extract`
(a `ZipInputStream` copy loop streaming each entry into the target language's subfolder as `.part` files,
keeping both the per-entry CRC verification of the original implementation and the `.part`-rename
atomicity, with the staged files cleaned up on any mid-stream failure), and `write` (the atomic renames).
The staged archive itself is a fixed-name copy in the app's own cache directory, deleted again on every
outcome. Dictionary seeding (`DictionaryLoader`) equally streams both TSV sources line by line and feeds
`SqliteDictionaryStore.bulkImport` in fixed-size chunk transactions (~20k entries each - bulk speed kept,
constant heap), still guarded by the old all-or-nothing rule that bigrams are only imported when at least
one word was seeded; a partially seeded database self-heals, since the store's installed-pack version is
only recorded after a fully successful seed (the D-334 reseed path). Verified against the real Russian
archive: a full install extract completes in a 64 MB heap - the old code needed the full 214 MB.

D-454: the settings screen itself no longer describes English in its intro paragraph - it gets its own row,
identical in shape to every other language's (a flag glyph + bold endonym heading) but with a single,
permanently disabled button reading "Built-in" in place of the usual status text and install/remove/download
buttons, since it can be neither installed nor removed. Every row - English included - is sorted into one
list: available-for-typing-right-now (English, or an installed pack) before everything else, each half then
alphabetical by the language's own endonym. Removing an installed pack now asks for confirmation first.
D-689: the question names how many learned words and blacklist entries go with the language, and "Back up first" saves exactly that
language's personal data to a file. The language is only ever removed by the button "Remove". The file is imported on the backup
screen once the language is installed again. Every
row's heading is preceded by a single, editorially-chosen flag glyph (two for English - the UK's and the
US's, shown together rather than picking one) - not a claim about where a language is actually spoken, just a
recognisable per-row visual anchor; which single country stands in for a language with no obviously "correct"
one (e.g. Portuguese, Spanish) is a deliberate editorial call, not a derived fact.

### Adaptive Learning
The mini-LLM only chooses among forms the dictionary knows (§53), so it teaches the dictionary no new words. Taking over its
work step by step is planned (`llm-integration.md`, M5).

---

## 10. Email Mode

### E-01 - Email-Mode Keyboard
A dedicated bottom row (`?123`, `@`, `-`, a narrow space, `.`, Enter) replaces the ordinary bottom row for a
field detected as an email address. Detection is reliable for a field whose `InputType` variation declares
`TYPE_TEXT_VARIATION_EMAIL_ADDRESS`/`WEB_EMAIL_ADDRESS`; for an ambiguous field, a weak hint-text keyword
signal (checked across supported UI languages) shows and flashes a manual toggle in the suggestion bar (§14, R-01) rather
than auto-activating. `@` takes the comma key's primary slot (comma is demoted to its own popup); the dash
key is funded from the space key's own width, not by growing the row, and carries `_` as its single
alternative. The period key's long-press popup is a locale-resolved TLD list (`.com`, the device country's
own ccTLD, `.net`, `.org`) with the ccTLD pre-selected at the popup's centred position. The space key shows
only a plain glyph (never the language label) and the language-switch swipe (G-01) is disabled on it. All
fragments commit verbatim: no autocorrect, no §6 capitalisation, no learning, and Shift is never auto-armed.

### E-02 - E-Mail Addresses in Ordinary Fields
D-700: many fields expect an e-mail address without declaring it. In every ordinary text field, an `@` typed directly behind a
letter, a digit or one of `._%+-` therefore starts an address, at any position in the text. A mention (`@peter`) does not.

- **Extent:** the address goes on as long as letters, digits, `.` and `-` follow. This is read from the text before the caret, so it
  also holds after a backspace or a caret move. Any other character ends it and behaves as usual: `a@x.de,` owes a space before the
  next word, `max@web.de?` arms Shift.
- **Inside an address**, including the word directly before the `@`: verbatim, no autocorrect, no capital, no automatic space, no
  learning. Glide typing is off. The bottom row stays as it is.
- **A period behind an address** may continue it, so it owes no space. The double-space period (D-670) writes the space at once there.
- **Repair at the start of a single-line field:** if everything typed so far belongs to the local part, the `@` takes back
  autocorrections, automatic capitals, automatic spaces and what was learned: `Eva. Mustermann` becomes `eva.mustermann@`. A capital
  typed on purpose stays. A typed space, an edit or a caret move in between ends this. Multi-line fields are never repaired, since
  `Danke.max@web.de` at the start of a message looks the same.
- **Bar:** saved addresses as in P-02, with contacts if P-03 is on. Nothing in incognito and password fields. A freely typed address is not
  saved; an accepted one counts, unless P-04 forbids it.

---

## 11. URL Mode

### U-01 - URL-Mode Keyboard
A dedicated bottom row (`?123`, `https://`, `www.`, `/`, a narrow space, `.`, Enter) replaces the ordinary
bottom row for a field detected via `TYPE_TEXT_VARIATION_URI`, sharing the same locale-resolved TLD popup
mechanism as email mode (E-01). A manual toggle in the suggestion bar (§14, R-01) lets the user switch back to the ordinary letter keyboard
while still inside a URL field (e.g. to type a search query in a browser's address bar); it defaults on
whenever a URL field is entered and resets per field visit. Autocorrect and suggestions are fully suppressed
(the bar holds nothing but that toggle), but the clipboard-paste chip (§16, V-01) is not suppressed.

D-731: here and in every login or password field (§12, P-01) no mark owes a space and no capital is set automatically, also not behind a
hyphen ("a,b", "X-foo"). Switching such a mode by hand re-derives Shift, unless the user has tapped it. Only a capital that was deleted
comes back with the next letter (the user's decision; in code mode, §62, it does not).

---

## 12. Credential & Privacy Management

### P-01 - Login-Field Detection
A focused field is classified as one of: none, username, email, or password. Email and password variants
are detected reliably from `InputType`; username has no reliable field-level signal and relies on a weak
hint-text keyword match or a manual toggle in the suggestion bar or the extra row's menu (§14, R-01).

### P-02 - Separate Credential Learning & Storage
Username/email values typed into a detected login field are learned immediately (no threshold) into a
credential store entirely separate from the ordinary dictionary; while such a field is focused, its
suggestions are drawn exclusively from this store, bypassing the ordinary dictionary/tier-1/tier-3 pipeline.
A password field is never learned from and never offered suggestions, unconditionally. After `@` in an
email-shaped login field, the matching saved addresses are offered, then the typed local part with previously seen domains, both
ranked by frequency (D-700).

### P-03 - Opt-In Contact-Derived Email Suggestions *(default off)*
When enabled, on-device contacts are read live (never persisted) to widen email-suggestion ranking. The
permission is requested only from the Settings screen, never proactively while typing.

### P-04 - Never Save Credentials *(default off)*
When enabled, stops recording any *new* credential entries; does not remove or hide already-stored entries
or suggestions.

### P-05 - Credentials Review Screen
A dedicated settings screen lists stored credential entries, with a "Delete all" action and a per-entry
long-press remove action offering a "Copy" option first.

### P-06 - Autofill Inline Suggestions
On API 30+, a field P-01 classifies as a real credential field (username/e-mail/password -
`loginFieldKind != NONE`) can render the platform's own opaque, platform-drawn inline-suggestions view in the
suggestion bar's slot (e.g. surfacing a password manager's own entries) instead of AdaptKey's ordinary
suggestions. D-326: inline suggestions are never even requested for an ordinary field - a real device log
traced an active autofill service answering, unstably, for an entirely ordinary text field (Signal's message
compose box), repeatedly evicting whatever the ordinary bar was showing (e.g. a V-01 clipboard chip);
`loginFieldKind` is already known synchronously by the time the request would be built, so declining outright
for a non-credential field is both simpler and stronger than merely delaying the takeover - there is then
nothing left that could ever evict the ordinary bar for that field. D-325: as a remaining safety net for a
genuine credential field itself, a non-empty response only actually takes over the slot once it has gone
unchallenged (by a further response, empty or not) for a short debounce window, in case even a real
credential-field responder answers unstably - AdaptKey has no way to inspect what an inline suggestion
actually renders (the view is opaque, drawn remotely by the autofill service itself), so response *stability*
is the closest available proxy for "is this worth displaying" rather than any content inspection. A genuinely
stable suggestion (the ordinary case this feature exists for) is simply delayed by the debounce window before
still winning.

### P-07 - Incognito Mode (Platform Flag + Manual Toggle) *(D-669)*
A focused field is incognito-effective when the app marks it private (`IME_FLAG_NO_PERSONALIZED_LEARNING`,
read from `imeOptions` - deliberately NOT merged with `TYPE_TEXT_FLAG_NO_SUGGESTIONS`: the platform doc says
an IME with a distinct personalized-learning concept keeps the two apart, and AdaptKey has that concept) or
the user switches incognito on in the menu of the extra row's mode button (R-01; the manual session persists across field changes
until tapped off, while a tap on a flag-pressed field only sets a per-field override that dies at the next
field change). In an incognito-effective field nothing is learned - word/bigram/trigram writes, pending
counts, credential capture, blacklist writes, and the D-646 casing migration behind a double-shift flip whose
visible text edit itself stays allowed - and nothing personal is read: suggestion candidates come from the
bundled dictionary and the bundled bigram tables only (learned-only candidates, the learned frequency/bigram
boosts and the personal trigram pass are skipped; autocorrect scans bundled candidates only). The mini-LLM
stays active (inference only; its chips derive from the delivered bundled-only candidates). What is copied is not remembered (V-05). Diagnostics record
nothing while an incognito-effective field stays focused unless the diagnostics settings page's own switch
(C-30, default off - D-675's reviewer-facing opt-in that revises D-669's F3 call) is explicitly on; the D-150
password exclusion stays unconditional regardless of that switch, and the D-655/D-631 touch-stream lines keep
their documented surface-facts boundary, exactly as they do for password fields.
Touch-zone learning pauses write-only: the typing profile and the learned touch zones keep driving key
resolution exactly as in any ordinary field, so an incognito field stays fully usable. Password hygiene
short-circuits first - incognito adds nothing inside a password field. The settings app's own try-it-out field
(§57) is flagged too, but there the extra row is not pinned.

---

## 13. Learned-Words Management

### W-01 - Separate Learned-Words Store
Every word the keyboard has personally learned from typing lives in its own store, structurally isolated
from the bundled dictionary so that a bundled-dictionary update or reimport can never affect it. A dedicated
review/edit screen lists and allows removing learned words directly - the only way to remove a word that
currently matches the live input, since S-02 prevents such a word from ever appearing as a suggestion (and
therefore from ever being reachable via drag-to-trash, G-04). Tapping an entry also allows its own casing to
be corrected in place (e.g. fixing a preferred all-caps acronym spelling that was learned with the wrong
casing) - deliberately restricted to a casing-only edit: the save action stays disabled unless the edited text
is case-insensitively identical to the original entry, so this can never be used to substitute an entirely
different word under the original's own frequency/history. A genuinely different word still has to be typed
and learned normally. The screen's own language selector opens on whichever language the keyboard itself
currently/last had active (G-01), not always the first entry in the list.

D-388: a second selector next to it sorts the list either alphanumerically (case-insensitive, locale-aware -
an umlaut/accent sorts at its natural alphabetic position, not by raw byte value) or by recency (most
recently touched - promoted, reinforced, re-cased, or restored from a backup - first), defaulting to
alphanumeric (this screen's primary use is browsing/searching for a specific word, not reviewing recent
activity). Frequency is not shown at all - internal bookkeeping the promotion threshold uses, not something a
user reviewing this list needs to see - and is not offered as a sort option either. The Blacklist editor
(C-05) and the saved-credentials screen (D-142) are both always sorted the same alphanumeric, case-insensitive
way, with no picker of their own - both stay small enough that browsing them any other way was never asked
for.

D-691: a word that is also in the language's stock dictionary carries a coloured mark, whatever its categories or
capitalisation: a green "=" for the same entry, an orange "!" for other categories, an orange "→ Weg" for a word the
stock spells with another capitalisation. The edit dialog explains the mark in the same colour, and each category that
differs from the stock entry is orange with a "≠". A third sort order, "In stock first", lists these words at the top.
After a dictionary update, learned words are deleted that match the stock entry exactly or differ only in the case of the first
letter; deliberate changes with an effect, other capitals ("TK") and names stay. The setting "Remove stock duplicates
thoroughly" (default on) also deletes deliberate changes of the first letter or the categories; other capitals ("MSCI" beside
"msci") and names always stay.

D-692: in the edit dialog, ticking categories adapts the first letter's case at once: small without a noun or name reading, capital
if the word is only that (OTHER does not count). In languages other than German, only a name is capitalised, there and while typing. Words with a capital
further inside ("TK", "iPhone") are left alone. An "Aa" button beside the field switches the first letter; from then on, or once the
user has typed in the field, the categories no longer change it. Nothing is stored before Save.

D-693: once at least 25 learned words of a language would be ticked for sharing (see below), a circled exclamation
mark appears beside the export button. It explains the request, then lists these words for selection. Possible names (category name,
a capital that is not a German noun's), words with digits and words shared before are not ticked; anything that looks like an address
is not listed. The selection is copied, one word per line with its categories, in alphabetical order, without frequencies, and
the project's form on GitHub opens in the browser. The words are never part of the link. The mark needs a dictionary with
word forms (D-688) and can be switched off with "Don't ask again".

### W-02 - Variable Learn-Promotion Threshold
A word is ordinarily promoted from "pending" to permanently learned after 2 uncorrected occurrences. A token
recognised as a suspected unsplit compound, or one carrying an embedded mid-word capital, instead requires 4
occurrences before promotion - both checks are re-evaluated fresh each time (nothing cached), so a later
change in the detection logic reclassifies an already-pending word retroactively. A-07's undo correctly
decrements this counter regardless of which threshold applies. A single letter is never eligible for learning
at all (D-247) - the most common source is a fragment left behind by an unintended Enter mid-word, not
anything meant to be learned.

D-388: a word's frequency, once promoted, starts at however many times it was actually seen while pending
(2 or 4, per the threshold above) rather than always resetting to 1 - a small fidelity fix with no effect on
promotion timing itself, only on the starting count a freshly-promoted word carries forward.

D-494: promotion never happens for a word that is a known word in some OTHER language's bundled dictionary
(the D-106 cross-language shield, English always consulted, case-insensitive) - the shield previously existed
on the correction side only (autocorrect, the D-477 fusion veto), so English terms typed in German texts
walked every guard and flooded the German Learned Words editor after their second uncorrected occurrence.
As with a bundled word (D-327), such a word's n-gram context is still learned so next-word prediction keeps
improving; an entry that slipped in through the old unguarded path is no longer reinforced and can be
forgotten once via the editor. Both learn entry points gate on the same shield - the ordinary W-02 path and
the learn-outright path used by the undo-relearn/fusion-fragment callers and the tier-3 reinforcement.
D-494 follow-up (review D-496, §515): the shield is waived for a word the ACTIVE language's own bundled dictionary
knows in some casing - the flood was words the active language does not have, and gating the active-language
homographs (hose, Gift, bald, Rat, Hut, Boot, ...) would have silently disabled D-439/D-264's deliberately-
different-casing override learning for that whole class. A verdict is computed once per token and shared
between the ordinary commit's `learnWord`/`reinforceFromTier3` pair, and `learnWordStrong`'s callers can
tell whether it actually learned (the undo-relearn path must only pop its D-331 record when it did).

D-607: a pending count is a clocked state, not an immortal one. Every increment stamps its own moment, and
a count untouched for **7 days** expires - deliberately hard-wired (no setting, explicit user call),
mirroring D-177's provisional-forgotten mark at its 7-day default. The expiry is enforced lazily at the
next increment: a stale count no longer silently completes its threshold months later (a word typed once
and once again half a year apart used to promote on that second commit - a count was bare storage since
D-37, with no timestamp and no sweep); instead it restarts at 1, so the candidate must earn every
occurrence of its threshold inside the window. Every increment refreshes the stamp for free, so a word
typed once every few days keeps counting up. A decrement (A-07's undo) is not a touch: it leaves the stamp
alone while the count stays above zero. Entries written before D-607 carry no stamp and are deliberately
treated as freshly touched - the sweep skips them and the next increment seeds the stamp with "now" (the
user's explicit migration call: already-earned candidates must not vanish with the app update); their
7-day clock starts at their first post-update touch. Storage reclaim rides the D-389 sweep's once-a-day
throttle (see W-05).

### W-03 - "Gelernt: X" Promotion Confirmation *(D-247)*
The moment a word is genuinely promoted to the learned dictionary (W-02's threshold crossed this exact
commit - never on an ordinary reinforcement of an already-learned word, which would fire constantly and add
no information) shows a dedicated, distinctly-coloured "Gelernt: X" chip in the suggestion bar, pinned ahead
of the ordinary next-word predictions rather than participating in their ranking. A plain tap dismisses it
(nothing changes - "doing nothing" already means "stays learned", matching the rest of this affordance's own
logic). Dragging it upward arms a two-zone variant of G-04's own drag-to-trash gesture, distinct from the
single-zone behaviour every ordinary suggestion keeps: a shallow zone unlearns the word only - a plain,
consequence-free forget with no blacklist involvement of any kind, not even the provisional pending-blacklist
mark G-04's own ordinary drag-to-trash uses for a self-taught word (D-254: deliberately different here, not a
mirror of G-04 as originally designed - this chip already offers its own explicit, immediate path to
permanence one zone down, which makes G-04's own recurrence-escalation safety net redundant on this shallow
zone, and actively surprising in practice: a word freshly promoted via a premature commit is often retyped
correctly again moments later, and treating that as a "recurrence" of an unwanted word silently ended it up
permanently blacklisted); a deeper zone blacklists it immediately and permanently, bypassing G-04's own
bundled-vs-self-taught origin check entirely (a freshly-promoted word is never bundled, so that check would
otherwise always resolve to the shallow outcome regardless of how far the drag travelled) - deliberately
stronger than the shallow zone, for when the user is certain the word should never be reconsidered even if it
recurs. **D-488 addendum:** the deep zone no longer writes outright - it arms the same confirmation chip
G-04's own bundled-word drag arms (origin `W03_FORBID`), and only the chip tap writes; until then the word
simply stays learned. No exception is carved out for this path: the D-488 invariant is "no permanent entry
without an explicit chip tap", uniformly. **D-606 addendum:** a promotion of the W-04 non-noun-capital shape
does NOT pin this chip at all - it arms its own takeover confirmation instead (see W-04's addendum); the
write-first polarity is the mirror image of this one ("the tap is the only write" becomes "the drag-down is
the only unlearn").

### W-04 - Case-Sensitive Override of a Bundled Word's Own Casing
A bundled word typed in its own already-canonical casing has nothing to learn (unchanged - see A-04's own
learning-pipeline exclusions for the analogous blacklist case) - except that its *n-gram context* (which
word follows it) is still recorded (D-327, see S-07), so next-word prediction works for ordinary bundled
vocabulary too. Typed persistently in a *different* casing
(e.g. a preferred all-caps acronym spelling - "MSCI", "MCU" - the bundled asset happens to store differently),
it is instead promoted through the same W-02 threshold as any other not-yet-known word, becoming its own
case-sensitive learned entry. Once such an override exists, it - not the bundled entry - is what the
suggestion bar offers and what an edit-distance correction resolves to; the bundled entry's own frequency and
part-of-speech tags still contribute to ranking underneath it. A-01's own case-insensitive "is this word
known" check is unaffected either way - both the bundled and the overriding casing are always recognised
regardless of which one the user happens to type on a given occasion.

A casing difference confined to the word's first character does *not* count as a persistently different
casing and is never promoted this way - every mechanism that can recase a word (live sentence-start Shift
arming, D-405; a pure/proper noun via §6's own hierarchy; an editor's field mandate) only ever touches that
one character, so an ordinary bundled-lowercase word
that merely happened to start a sentence (`"das"` -> `"Das"`) must not be mistaken for a deliberate override
and start counting toward promotion. Only a difference reaching beyond the first character (as any genuine
deliberately-typed casing like an acronym does) is eligible.

D-439: the first-character exception above only actually applies while the token genuinely *is* at a sentence
start - a first-character-only casing difference occurring *mid-sentence* is a different situation entirely
(a homograph proper noun deliberately capitalised where nothing forces a capital at all, e.g. the surname
"Fröhlich" against the bundled adjective "fröhlich", typed directly after a first name) and must be eligible
for its own, separately-cased promotion through the ordinary W-02 threshold exactly like any other genuinely
different casing - not swallowed by this exception just because the difference happens to sit on the first
character. Reaching the same casing decision at a sentence start (where §6 would supply a capital regardless
of what the word actually is) still counts as nothing to learn, as before.

**D-606 addendum - a capitalized override of a known non-noun needs its own confirmation, and its rejection
vetoes the exact surface.** When the promotion crossing W-02's threshold is the §6-shaped capitalization of a
bundled word whose own tags carry no noun reading (no `NOUN`/`PROPER_NOUN`; `NOUN_OR_VERB`-rework rows carry
both tags and count as noun-capable; empty tags never trigger), the entry is still written (write-first - a
learning is ordinary typing's status quo), but the "❗ Groß gelernt: X – behalten?" chip takes over the
suggestion bar over it (the D-488 chip's takeover precedence, the two machines excluding each other). Tap,
typing past it (the same two-commit yield) and a field change all KEEP the entry; only the drag-down into the
keyboard rejects it - forget, pending-count clear, and a casing-scoped veto. The trigger is deliberately
narrow: only a first-character-only difference (an acronym-style deeper override is recognisably deliberate and
keeps silent learning), only mid-sentence (at a sentence start D-271 prevents the learning outright), and only
when the stock word's knowledge actually says non-noun. The mirrored lowercase-override-of-a-noun case stays
silent - that surface carries no wrong-capital interference.

### W-05 - Automatic Expiry of Unused Learned Words *(D-389, C-24)*
A learned word that has gone untouched (never reinforced by a further commit, re-cased, or otherwise
re-learned) longer than a configurable window is automatically un-learned - the same permanent, irreversible
removal G-04's drag-to-trash performs, not a mere frequency demotion. "Untouched" reads the same
`last_touched` stamp D-388's own recency sort already uses, so ordinary continued use of a word resets its
own clock for free; nothing separate tracks "usage count" for this purpose.

The window is a coarse choice (C-24: 1 month / 4 months / 1 year / never, in that order), not a raw
duration control, per the user's own explicit preference - default **"never"**: expiring the user's own
accumulated vocabulary is an opt-in behaviour, never something that happens silently unless deliberately
turned on. Shown as concrete durations, not abstract labels - the user explicitly asked to see plainly how
long an entry actually survives, not have to infer it. What is actually *stored*, however, stays the
abstract level (`early`/`medium`/`late`/`never`), deliberately decoupled from the displayed duration text -
if the concrete meaning of a level is ever redefined in a later app update, a device that already has e.g.
`medium` saved picks up the new meaning immediately, with no migration needed; only the hand-maintained label
strings need updating alongside the code change to keep what is shown in sync with what actually happens.
The setting sits directly beneath the Learned Words editor's own entry in the Dictionary settings category,
immediately visible from the one place a user would think to look for it, and (D-419) shows its own
currently selected duration directly in the settings list, not only once its dialog is opened.

Runs as a small, once-a-day housekeeping sweep (throttled against the real time it last actually ran, not
this service's own process lifecycle), across every installed language's own learned-word store, not only
the currently active one - each language accumulates its own learned vocabulary independently (§10/D-280),
so a language not currently in use would otherwise never have its own stale entries swept at all.
D-607: the same pass also reclaims [PendingLearnStore]'s own expired pending counts (W-02's 7-day window,
hard-wired there) - pure storage reclaim, since the pending store's own lazy check at increment time is
the correctness anchor; the sweep exists only so a count that is never touched again does not sit in the
file forever. Deliberately
scoped to individual learned words alone, not the learned bigram/trigram tables (S-07) - D-429 gave those
their own `last_touched` column too, but only for S-07's own ranking-recency boost (D-365/D-411's mechanism);
extending this expiry sweep itself to bigrams/trigrams remains a deliberately separate, not-yet-built
extension.

D-389-followup: a word that is part of a W-04-style word family (linked via the same base-form link D-404's
family reprocessing/lookup-linker/manual "Grundform" edit establishes) is never expired on its own - explicit
user request, so a single stale member does not tear a hole in an otherwise-alive family. A family's own
effective last-touched moment is the *most recent* stamp among all its members; the whole family is only
un-learned together, once every single member has individually gone untouched past the window. In practice
this means a frequently-used family member (e.g. a common inflected form) indefinitely keeps its rarer
siblings alive too - the intended effect, not a side effect to work around. A word with no family link at
all (the common case) is simply a family of one, expiring exactly as it would without this rule.

---

## 14. Extra Row (Swipe-Up Panel)

### R-01 - Extra Row
An upward swipe anywhere on the keyboard reveals a row above the suggestion bar with the functions needed while writing. A downward
swipe closes the row first, and a second one (with the row already closed) dismisses the keyboard (G-03). Activating a button does not
close the row.

**Buttons (D-713, D-729).** Functions are on the left, what switches a mode is on the right. From the left: the emoji panel (no setting
gates it - opening the panel is described under L-03), proofreading where the text can be proofread (D-673), and the clipboard history
while there is one (V-05, D-676). From the right: the three-dot menu, the mode button, the mini-LLM and glide typing. Where the row is too
narrow for all buttons, the gaps shrink. The signs follow the system font size only as far as the button has room (D-732).

- **Mode button (D-729)** opens a menu like that of the three dots, with a check mark at what is on: incognito (§12, P-07), code mode, and
  code mode for this app (§62). It shows 🎭 while nothing is on; otherwise it looks pressed and shows 🕵️ for incognito, also together with
  the code mode, `</>` for the code mode, or `</>` with a small lock if the app is remembered. A screen reader hears the active modes.
- **Incognito (D-669)** shows on the mode button whenever it is effective, whatever its origin (the platform flag also opens the row). The
  row is pinned open meanwhile, as the button's menu is the only off-switch (the swipe-down close steps out of its way; except in the
  app's own try-it-out field, §57). Switching it off closes the row after a short visible beat, so that the change on the button registers.
- **LLM (D-694)** switches the mini-LLM (C-06), its letters drawn as an icon that never wraps (D-732); without an installed model a tap opens the model screen.
- **Glide typing (D-532)** flips the persisted `d516_glide_typing` setting, its icon the same wavy dash the settings switch shows (G-09).
- **Three-dot menu (D-713)**, for what is rarely needed. It opens downwards over the keys and moves up where the keyboard is too low for
  it; a tap beside it closes it without typing, and it is as wide as its longest entry. Its entries: the settings app; the session-only touch-zone visualisation (§17, T-06), and
  while that is on, the three dots look pressed; and "Login data", the manual credential mode (§12, P-01) for fields that are not
  recognised. The last one is left out where it has no effect: in recognised login fields, in incognito, in URL mode and in fields without
  suggestions.

**Switches of the focused field (D-713)** sit at the left of the suggestion bar instead of in the row, only in the fields they belong to:

- **Login data (key):** pressed in a recognised login field; in a suspected one it flashes, and a tap switches the credential mode on and
  off. It also appears once the mode was switched on in the menu. Hidden in incognito. The platform's autofill suggestions (P-06) replace
  the whole bar, including the key.
- **Web address (globe):** in every URL field, pressed while the URL keyboard is on (§11, U-01). It stays after switching to the ordinary
  keyboard; the suggestions then have less room by its width.
- **Code mode (`</>`, D-729):** only while that mode is on (§62); a tap switches it off for the field.

All are hidden while the emoji search or the cursor control uses the bar. The extra row no longer opens by itself in login and URL
fields. The clear-clipboard button also sits in the suggestion bar (§16, V-03), as does the manual Reclaim chip (D-414, §5, S-10).

**D-472: the emoji-panel button doubles as its own return button.** While the emoji panel is showing, the
same slot's glyph swaps from the emoji icon to a keyboard icon, and a tap now returns to the letter keyboard
instead of opening the panel - it reads as though the button itself changed meaning in place, not a second,
separate control appearing elsewhere. This replaces the emoji panel's own former back tab (L-03), which is
gone; the panel itself no longer offers a way back on its own. The row is never auto-closed by this (D-187's
existing rule, unchanged) - it stays open exactly as it was, so the return button stays reachable the whole
time the panel is shown.

**D-555: the emoji-panel button is one of three entry points now.** The letters page's bottom row
carries its own dedicated emoji key right of the `!?#` key (L-03's D-555 addendum), and C-27's emoji
mode keeps its combined-key entry - neither replaces this button, which stays visible and un-gated and
keeps the D-472 return-button role for exactly as long as the panel shows.

**D-554: the number row rides the letters surface's swipe-up.** When C-09 hides the persistent number row
(L-06), an upward swipe started on the letters surface reveals it together with the row - the pair opens
with one gesture, and every extra-row close (the downward-swipe chain above, and the fresh-field reset that
never carries an open row into a new field) closes the revealed digits with it: the reveal never outlives
the row it opened alongside, so the row-first downward-swipe order above stays unambiguous. The reveal is
gesture-only - the row's automatic openings (incognito and the emoji panel's forced
row) never grow the keyboard by a row on their own - and a swipe up from a symbol page opens only the row
(those pages carry their digit rows anyway; once revealed, the letters surface's row survives an emoji
round-trip, since only a close clears it). The revealed row is transient state, not a settings change: it
is never persisted and never exported in a backup, and it is in every other respect an ordinary C-09-on row
(same keys via L-06's shared builder, same D-55 spacing, same §43 row-crossing caps).

---

## 15. Symbol Layer & Calculator

See L-03 (`?123` key), L-06/L-08 (number row / catch-all page), and L-07 (calculator layer) in §2.

---

## 16. Clipboard Paste

### V-01 - Direct-Paste Chip
When the clipboard holds content, a direct-paste chip occupies the suggestion bar's slot, using the
target field's native paste action (rather than committing the clipboard text as a literal string) so that
app-specific paste behaviour is preserved. The chip is suppressed for a stale clip (older than 5 minutes)
and for a genuine non-text file clip. A sensitive clip (flagged by the platform) shows a masked preview.
Clipboard content is auto-cleared after a deferred, content-matched check for sensitive material. A
dedicated clear-clipboard button lives in the extra row (§14, R-01).

### V-02 - "Erste Zeile" and "Erster Code" Chips
Alongside V-01's own whole-clipboard chip, up to two further chips can appear in the same bar slot, each
shown only when its own extraction actually differs from the full clipboard text (so a single-line/
single-token clipboard does not grow redundant duplicate chips): "Erste Zeile" commits just the clipboard's
first non-blank line; "Erster Code" commits the first plausible "code" token, found via a chain of
specialised parsers tried in order (a URL-aware parser first, extracting a query-parameter's value or the
last path segment; a generic fallback last, pulling the first contiguous alphanumeric run, ignoring
surrounding punctuation). Unlike V-01's native-paste action, both commit the extracted text directly, since a
native paste cannot paste only part of the clipboard. Sensitive-clip masking and the post-paste auto-clear
both apply identically to these chips. An explicitly iterative feature - the "code" extraction in particular
is expected to need further tuning as real examples surface, not a closed, exhaustively-designed parser.

**D-676:** in a password field the clipboard is not read at all while the field is active, so neither V-01 nor V-02 nor V-04 offers
anything there. Pasting works through the field's own long-press menu.

### V-03 - Clipboard-Bar Clear Button
Whenever the suggestion bar shows at least one clipboard chip (V-01/V-02), a dedicated clear button occupies
the bar's own right edge, reserved space so the chips themselves keep only the row's remaining, still
horizontally-scrollable width. Tapping it wipes the clipboard (same effect as R-01's former clear-clipboard
button, which this replaces) and the bar reverts to its own ordinary state, since there is nothing left to
offer a chip for. The clipboard history (V-05) is not touched. Not shown at any other time - no space is reserved for it while the bar holds ordinary
suggestions, a credential list, or a "Gelernt: X" chip.

### V-04 - Clipboard Peek Button (D-36-followup)
V-01's own direct-paste chip only ever appears once, right when a field first opens with the clipboard
already holding a fresh clip - typing anything replaces it with ordinary suggestions, with no way back to it
short of leaving and re-entering the field. A second button occupies the exact same square V-03's clear
button does (the two are mutually exclusive: whichever applies at a given moment takes the slot) whenever the
clipboard still holds a clip fresher than V-01's own 5-minute window and the chips are not already showing -
independent of composing state, so it stays reachable mid-text, not only at field-open. Tapping it finalises
any word currently being typed (exactly as a language switch already does) and shows the V-01/V-02 chips
exclusively, with V-03's clear button taking the shared square back. The bar reverts to its own ordinary
state on its own the moment the caret next moves - no dedicated "close peek mode" affordance is needed, since
the existing caret-settle suggestion refresh already overwrites whatever was shown before it. The freshness
check is re-run whenever the answer could plausibly have changed (a fresh field opening, the clipboard
content itself changing, the caret settling on a new position, and V-03's own clear button being tapped -
D-428) rather than on every keystroke, so the button never costs a live clipboard query on the hot typing
path.

D-428: tapping V-03's clear button while V-04's peek chips are showing must not let this button flash back
visible for a moment before disappearing again - the freshness check above is re-run synchronously right
after clearing the clipboard, rather than waiting for the asynchronous clipboard-change notification the
ordinary case relies on, which would otherwise still report the clip as fresh for one render.

### V-05 - Clipboard History *(default off)* (D-676)
With C-34 on, the keyboard remembers the last 20 copied texts for the time set in C-35. Android lets the selected keyboard read the
clipboard at any time, so this works while the keyboard is closed too, e.g. for text copied from a web page or a received message. What is
copied while the keyboard's process is not running is missed.

**Never remembered** (`ClipboardCapturePolicy`): clips the copying app marked as sensitive (Android 13 and later; V-01), what is copied while a
password field or an incognito field (P-07) is active or while the user has switched incognito on, with or without a field, copied files,
and texts longer than 10,000 characters. A limit: text from a private browser page is remembered if no text field is active, because nothing
tells the keyboard that the page is private.

**Order and limits.** The last copied text is on top. A text that is there already is not added again but moves up; only the exact
same text counts as a repetition. Beyond 20 the oldest goes. What has expired is dropped at the next opportunity, without a timer. A text that a
sensitive paste clears from the clipboard is dropped from the history as well.

**Storage.** One file in `noBackupFilesDir`, which Android's own backup leaves out; the export (Y-01) does not contain it either. With "This session
only" nothing is written to disk. Switching C-34 off deletes everything at once. The diagnostic log names lengths only, never a text.

**The panel** takes the place of the keys and, like the emoji panel, is exactly as high as they are, with the number row (C-09) if it is
shown, so that nothing moves when it opens or closes. A button in the extra row (R-01) opens it; it is there only while there
is something to show, and leads back to the keys while the panel is open (as in D-472). One line per text with its age ("5 min. ago", in
the system's own words). A tap inserts the text and returns to the keys: the text that is still in the clipboard through the app's own
paste (V-01), an older one as typed text, because a paste always takes the current clip. A long press offers "Pin" or "Unpin" and "Delete" in the
suggestion bar. The bin in the title line deletes everything except pinned texts, after a tap on the chip that says so. A tip explains
tap and long press when the panel is opened for the first time.

### V-06 - Pinned Clips (D-676)
Up to 6 texts can be pinned. They stand above the others, the last pinned one first, do not count towards the 20, never expire and survive V-03 and
the clearing of the history. A seventh is refused with a short message. An unpinned text counts as copied just now. With "This session only"
pinned texts end with the session as well.

---

## 17. Touch-Pattern Visualisation

### T-06 - Touch-Zone Overlay
A settings screen and a live, on-keyboard toggle draw a coloured circle at each key's currently-learned
expected strike point, sourced directly from T-03's model; the circle's size and the hollow ring show the seed. Doubles as the
result view after a typing-style (re-)selection (K-01).

---

## 18. App Localisation (I18N)

### N-01 - App-Chrome Localisation
The app's own UI strings (settings, onboarding, dialogs, calibration) are localised into **every language the
keyboard itself supports** (§9/G-01): English is the reference and default (`values/strings.xml`); every other
`Language` has its own `values-xx/strings.xml` (Filipino: `values-fil`, since Android resolves the system locale
`fil`, not the pack code `tl`). German and Greek are maintained by the maintainer; all other translations are
draft translations written by an AI assistant and corrected as native speakers report problems - a UI draft
needs no native-speaker sign-off before release (unlike a dictionary, D-280). A string missing from a locale
falls back to English at run time.

- **Selection.** The UI language follows the system language. On Android 13+ the user can also pick a UI
  language for AdaptKey alone (`android:localeConfig` -> `res/xml/locales_config.xml`); an "App language"
  entry in the Info category opens that system screen (`Settings.ACTION_APP_LOCALE_SETTINGS`) and is hidden
  below API 33. This choice is independent of which input languages are installed (§9/G-01).
- **UI strings are never part of a language pack.** The language-pack download screen is itself UI, and
  `@string` references in preference screens and layouts are resolved from the APK's own resources.
- **Consistency is a test, not a habit.** `UiLocaleConsistencyTest` requires every `values-xx` to define exactly
  English's string names with the same format placeholders, `locales_config.xml` to list English plus exactly
  the translation directories, and every `Language` (except English/UNKNOWN) to have a UI translation.
- **Contribution path:** `AdaptKey-Language-Contribution-Guide.md` §9.

---

## 19. Diagnostic Logging

### X-01 - In-App Diagnostic Log
A settings-gated (default off) ring buffer logs composing/selection/commit state and key-vibration outcomes,
retained for a short rolling window, viewable/copyable/exportable entirely on-device without a PC or `adb`.
Unconditionally excludes any content typed into a password field, regardless of the toggle state.

D-712: Switching on the touch-zone overlay (T-06) writes one line per key with the learned offset before and after the caps,
the seed and the spread, as fractions of the key's half-size.

---

## 20. Configurable Parameters

| ID | Parameter | Type | Default |
|---|---|---|---|
| C-01 | Key proportions (space bar / comma / full stop / backspace) + the two L-02 spacing sliders | Slider | Gboard-like |
| C-02 | Suggestion re-sort delay | 0-600 ms | 0 ms (D-556: key renamed, stored values not migrated) |
| C-03 | Maximum number of suggestions | Integer (3-10, D-399: widened from a 6 floor) | 8 |
| C-04 | Word confirmation highlight colour, or "no highlighting" (D-298: folds the former separate on/off toggle into this one list); the settings row and its picker dialog preview each colour directly as its own entry's text colour (D-302) | Colour, or off | Green |
| C-05 | Word blacklist | List + categories (bundled/user), editor defaults to user-only view | Seeded with a small bundled cross-language-confusables set only (D-473-followup: the archaic-spelling set is now a dictionary removal, not a blacklist) |
| C-06 | Mini-LLM (D-694: one switch, also as a button in the extra row; replaces the activation threshold and the next-word switch) | On/Off | On |
| C-07 | Shift grace window vs. surprising field capitalisation | 0-500 ms | 300 ms |
| C-09 | Persistent number row (with shifted-symbol long-press; when off, §14's swipe-up reveals it transiently, D-554) | On/Off | On |
| C-10 | No sentence start after a comma-terminated line (§6, e-mail salutation) | On/Off | On |
| C-11 | Long-press popup delay | Slider | see platform default |
| C-12 | Key sound | On/Off | Off |
| C-13 | Haptic feedback | On/Off | Off |
| C-15 | Diagnostic log enabled | On/Off | Off |
| C-16 | Never save credentials | On/Off | Off |
| C-17 | Contact-derived email suggestions | On/Off (permission-gated) | Off |
| C-18 | Pending-blacklist expiry window (G-04) | Days (1-30) | 7 |
| C-19 | Installed language packs (§9) | Install/remove per language | English only |
| C-20 | Double-tap Backspace for autocorrect revert (D-348) | On/Off | On (D-490) |
| C-21 | Auto-split mode (A-05, D-352) | Automatic / Chip only / Off | Automatic |
| C-22 | Autocorrect (A-01, §36, D-353/D-407) | Off / Cautious / Medium / Aggressive | Medium |
| C-23 | Automatic language switch threshold (G-01, D-130/D-398) | Consecutive foreign words (0-8, 0 = off) | 5 |
| C-24 | Learned-word expiry window (W-05, D-389) | 1 month / 4 months / 1 year / Never | Never |
| C-25 | Cross-word merge across space (A-06, D-391, §44) | Off / Cautious / Medium / Aggressive | Off |
| C-26 | Keep learning touch zones (T-03, D-474, §48) | On / Off | On |

| C-27 | Combined bottom-row key's slot (L-03, D-507) | ?123 / Emoji / Off | ?123 |
| C-28 | Auto-capitalisation (§6, D-500) | On / Off | On |
| C-29 | Double-space makes a period (the gesture, D-670) | On / Off | On |
| C-30 | Record diagnostics in incognito fields (X-01, D-675) | On / Off | Off |
| C-31 | Foreign words (§59, D-684) | Correct / Accept / Suggest | Accept |
| C-32 | Second language (§59, D-684), shown at "Suggest" only | One of the installed languages | English, or the first other one if English is active |
| C-33 | Emoji suggestions (S-13, D-682) | On / Off | On |
| C-34 | Clipboard history (V-05, D-676) | On / Off | Off |
| C-35 | Keep copied texts (V-05, D-676), shown while C-34 is on | This session only / 24 hours / 7 days | 24 hours |

Individual feature sections above also document domain-specific, non-configurable defaults (e.g. the
calculator layout's fixed key weights) that intentionally are not exposed here.

D-419: any setting offered as a discrete list of named choices (C-04, C-06, C-24 above; C-21/C-22's own
`LabeledSeekBarPreference` sliders already show their current position inline on the slider itself) shows
its own currently selected entry directly in the settings screen's main list, not only once its own dialog
is opened - explicit user request, since otherwise the only way to check a setting is to tap into it. C-04
does this via its own bespoke coloured-summary preview (D-302); every other such setting appends a fully
**bold** "Currently: X" line beneath its own static, plain-text description instead - bold rather than
plain, so it visibly stands apart from the description above it instead of blending in (also an explicit
user request).

---

## 21. Backup & Restore

### Y-01 - Export / Import (D-278)
A dedicated Settings screen exports every genuinely personal piece of state - every configurable parameter
(§20), the saved username/email store (§12/P-02), the text snippets (§61), and each installed language's own learned-word overlay
(W-01), learned bigrams/trigrams (S-07), user-added blacklist entries (A-04), and still-pending provisional-
blacklist marks (G-04/W-01) - into a single JSON file, and imports one back in. Deliberately excludes the
bundled dictionary/bigram data and bundled/pre-1996-spelling blacklist entries (A-04): those already ship
with the app or a language pack and would only bloat the file with data the target device already has by
other means.

Import never replaces wholesale, for every kind of data it touches - where this device already has a count for a
learned word, bigram/trigram or saved username/email, the higher of the two stays (D-726), so importing the same
file again changes nothing and an old file never lowers what was learned since; a blacklist entry or setting is upserted; a still-pending blacklist
mark is only adopted when this device has no mark of its own yet for that word (so a re-import can never make
an already-pending word look freshly marked, which would delay G-04's expiry window). A configurable
parameter (§20) is the one exception where "import" and "overwrite" are the same operation, since a single-
valued preference has no meaningful separate merge behaviour - the imported value simply wins, exactly as if
the user had changed it themselves in Settings.

Text snippets (D-677) are the other exception: an imported snippet replaces the one with the same shortcut, all others stay. The file format is
version 4 since then; files of versions 1 to 3 simply have none.

A language section only ever exists in an *exported* file for a language the exporting device actually had
installed at export time. On *import*, that section is only applied if the *importing* device currently has
that same language installed (English, always bundled, always counts as installed) - a language pack the
importing device lacks is skipped outright, listed back to the user, and never force-installed or silently
discarded. This matters because every per-language personal store lives in that language's own SQLite
database file, the same one a language-pack removal deletes outright (§9) - so the alternative (creating a
store for an uninstalled language) would either silently resurrect data with no dictionary behind it, or
require inventing a wholly separate "orphaned import" state this feature does not otherwise need.

The file's own format carries a schema version, independent of the app's `versionName`, bumped only if the
JSON shape itself ever changes; a file whose version is newer than the running app understands is refused
outright, with nothing applied, rather than partially imported.

D-304: the exported configurable-parameter section is written in the settings screen's own current display
order (§20), not an arbitrary storage-order dump, so an exported file reads the way the screen itself does.
Two internal flags are never included in an export and never applied on import even if present in an older
or hand-edited file: the diagnostics-logging toggle (§20) - whether a given device records a diagnostic log
is that device's own debugging aid, not a preference a backup should carry to a second device - and the
one-time K-01 calibration-offer flag, whose own underlying calibration data never travels with a backup
either (it lives in its own, separate, never-exported preferences file), so carrying only the "already
offered" flag would silently suppress that one-time offer on a device that has no calibration data behind it.

Stored and transmitted as plain, unencrypted JSON, by explicit user decision: a saved username/email alone is
not considered sensitive enough to warrant it, and password values are never stored by this app in the first
place regardless of this setting (P-02). Copied texts can be passwords, so the clipboard history (V-05) is never part of the file, and neither are the apps remembered for the code mode (§62).

### Y-02 - Android's Own Backup (D-733)
Nothing of AdaptKey goes into Android's cloud backup, not even the settings (user decision, 2027-01-01): usernames, text snippets and learned
words in a cloud contradict the offline promise. The direct transfer to a new device takes everything along, because the user starts it and
it replaces the manual export.

| Android | Cloud | Direct transfer |
|---|---|---|
| 12 and newer | nothing | everything |
| 9 to 11 | nothing | everything |
| 8 | nothing | nothing, as it cannot tell the two apart |

Neither way takes what lies in `noBackupFilesDir`: the clipboard history (V-05) and the apps remembered for the code mode (§62). `allowBackup`
stays on, because switching it off does not reliably separate the two ways. A backup program that presents itself as a direct transfer gets
the data; where it puts them is up to its user. The backup screen says that nothing comes back by itself after a reinstallation.

---

## 22. Language Pack Update Safety (D-334) [Language Pack Update Safety]

D-334: installing a newer language-pack archive (§9, D-280) must never destroy the user's own learned data,
and the "update available" hint must clear once the user has actually checked, even when the hosted archive
turns out to be stale relative to the compiled-in catalog version.

- **Learned-data preservation on pack update.** Reseeding a pack's bundled tables
  (`TABLE_WORDS`/`TABLE_BIGRAMS`) after a real update wipes only those seeded tables and rewrites them from
  the freshly-imported TSV files - the learned overlay (`TABLE_LEARNED`/`TABLE_LEARNED_BIGRAMS`/
  `TABLE_LEARNED_TRIGRAMS`), the blacklist, and the pending-blacklist marks all stay untouched, exactly as the
  bundled-language reseed (§9, D-178) already does. A whole-database wipe (`deleteDatabase`) is never used for
  an update of an already-installed language - only for a clean removal (§9), where losing learned data is the
  explicit intent.

- **Update-hint suppression after a stale check.** When the user imports an archive that turns out not to be
  newer than what is already installed (the hosted `.zip` is behind the compiled-in catalog version, a known
  operational gap while a rebuilt archive is awaiting its push to `origin/main`), the "update available" hint is
  suppressed for that exact catalog version. The hint re-arms automatically once a future app release raises the
  catalog version past what was dismissed - the user is never permanently stuck with a hint they cannot clear,
  nor silently shown one they already dismissed.

---

## 23. Backspace-Shift Carry (D-335) [Backspace-Shift Carry]

D-335: deleting an uppercase character must leave Shift armed so the next keystroke reproduces an uppercase
character (the G-05 addendum). The reactive `onUpdateSelection`-triggered reclaim path (§58) must not
overwrite that delete-derived Shift state with a fresh sentence-start derivation, since the caret sitting
where a capital just was is not a sentence start in the common case. A one-shot flag (`shiftArmedByDelete`)
records that the current armed state came from a backspace, consumed by the next `reclaimWordAtCaret` to skip
its own `armShiftForNextWord` derivation; a subsequent genuine caret move re-derives Shift normally (D-313).

---

## 24. Extended Letter Long-Press Popups (D-336) [Extended Letter Popups]

D-336: the German QWERTZ layout (and AZERTY, which reuses the same letter-key builder) gained additional
long-press popup alternatives on three letters, appended after each key's existing single secondary hint:

- **a** — `ä` (umlaut, the existing corner hint) plus the Nordic ligatures `æ` and `å`.
- **e** — `€` (currency, the existing corner hint) plus the French diacritics `é`, `è`, `ê`, `ë`.
- **n** — `+` (plus, the existing corner hint) plus the Spanish tilde-n `ñ`.
  D-512: replaced by the reform's corner pair - `n` now carries `(` as its left corner with the
  universally-added `ñ` as its right corner (the plus moved to the digit row's `5`-left), so this key's
  long-press is the `[( | ñ ]` corner-pair straddle; the languages owning an n-letter (pl ń, cs ň, lv ņ)
  keep it as the release default with ñ as the first extra (§2.6).

Each popup pre-selects the key's own secondary hint (the first entry), so a straight-up release still types
the familiar secondary. The remaining entries are reached by sliding. Upper-case forms (`Æ`/`Å`, `É`/`È`/`Ê`/
`Ë`, `Ñ`) are produced automatically when Shift or Caps Lock is armed — the existing case machinery
(`popupDisplayTextFor` for display, `appendLongPressLetter` via `isUpperArmed()` for commit) already
uppercases genuine Latin letters, no per-entry casing data was needed. A user who reassigns a key via the
C-08 editor loses the popup (same invariant as the existing `p`/`o` popups).

The row-agnostic `letterKey` builder (generalised from the former top-row-only `topRowKey`) applies the
(char, hint) → alternatives decision regardless of which row a letter sits in — `a` is QWERTZ middle row but
AZERTY top row, `n` is third row, `e` is top row; the popup set never depended on row position.

---

## 25. Caps-Lock Border Highlight (D-337) [Caps-Lock Border Highlight]

D-337: while Caps Lock is engaged, the Shift key draws a bold stroked border (accent blue `#1565C0`,
3dp stroke) around itself — visually distinct from the momentary light-blue fill flash of a plain key press
(`key_background_pressed` `#A6C8FF`). The border is an overlay stroke only; the key's size, position and
hit-target are unchanged, so neighbour keys are unaffected. Drawn after the background fill and before the
label glyph, so the `⇪` lock indicator stays clear. A brief press still flashes with `pressedKeyPaint` as
before; the persistent border is the additional Caps-Lock-only cue.

---

## 26. Backspace Hold — Slide-Off Continuation (D-340) [Backspace Hold: Slide-Off]

D-340: when the user holds backspace and slides their finger off the key without lifting it, the
accelerating backspace-repeat behaviour continues as long as the finger remains in contact with the
touch surface anywhere on the keyboard, only stopping once the finger is actually lifted (`ACTION_UP` /
`ACTION_CANCEL`). A slide-off never aborts the repeat mid-deletion — broadly equivalent to how a
hardware key's auto-repeat stays active while any part of the finger remains down. The repeat's
slide-off cancellation (which previously fired on the system touch-slop, so a small smear already
killed the hold) is now gated on `!backspaceRepeated`: only before the first repeat tick has fired can
a finger movement still cancel it (matching the G-02 word-delete swipe gesture's own prompt
recognition). Refines D-07/D-31/D-56.

---

## 27. Additional Long-Press `à`/`À` on the 'a' Key (D-341) [à/À on the a Key]

D-341: the German QWERTZ layout's `a` key has `à` (lowercase) and `À` (uppercase) as an additional
alternative at the end of its long-press popup, after the existing entries (`ä`, `æ`, `å` and their
upper-case forms). Extends D-336's popup set.

---

## 28. German Dictionary — NOUN_OR_VERB Rework (D-342) [German NOUN_OR_VERB Rework]

D-342: the German bundled dictionary must be reworked so that every word that can serve as both a verb
and a noun is:
- stored in lowercase as the base form,
- attributed with a new compound tag `NOUN_OR_VERB`.

Verb nominalisations (e.g. "Stelle" as the noun derived from "stellen") must be handled the same way.
The goal is to eliminate unwanted automatic capitalisation corrections for words in this class: when a
token like "stelle" is typed and the dictionary knows it can be both the imperative verb "stelle" (lowercase)
and the noun "Stelle" (uppercase), no single autocorrect direction is unambiguous — instead the word is
handled like the existing §6 rule 5 (ambiguous words): two suggestion chips (lowercase and capitalised)
appear, and no automatic capitalisation correction is applied. This is a data-driven fix, not primarily a
code change; the `PartOfSpeech` enum and the split/autocorrect gates that consult POS tags may need
extension to recognise the new compound tag. See also the existing §6 rule 5 / A-05 "not both nouns" gate.

---

## 29. Caps Lock Vibration — Direct Vibrator, Subtle Effect (D-343) [Caps-Lock Vibration Subtle]

D-343: the short vibration that confirms Caps Lock engagement (G-06/D-337) must use the direct `Vibrator`
path (bypassing the system's own touch-vibration toggle), so it fires even when system haptics are
disabled. The vibration effect itself must be distinctly more subtle than the ordinary per-key haptic
(D-06) — a shorter pulse, lower amplitude, or both — so the user can feel the confirmation without it
being startling. Refines G-06/D-337.

---

## 30. Download Directory Control for Dictionaries / LLM Model (D-344 / D-386 / D-413) [Download Directory Control]

The app has no internet permission, so downloading the language pack / tier-3 model happens in the user's
own browser; "Import" then needs to get at that downloaded file. Current, crystallised mechanism: a plain
`ACTION_OPEN_DOCUMENT` single-file picker, launched fresh on every "Import" tap - the user picks the exact
file each time, the same system-picker consent flow used throughout, needing no manifest-declared
`<uses-permission>` (the app's own "no internet, no storage permission" story is unaffected). Deliberately no
extras at all since D-640: the former `EXTRA_INITIAL_URI` Downloads hint landed the hint-driven Downloads
entry alphabetically sorted, burying the just-downloaded archive - without it the picker starts on its own
Recent root, newest first, the fresh file on top. The intent requests
`FLAG_GRANT_WRITE_URI_PERMISSION` so the post-import cleanup below can actually delete the picked document.

**D-344/D-386, tried and reverted (D-413).** An intermediate design used `ACTION_OPEN_DOCUMENT_TREE` (a
one-time folder grant, persisted and reused by both `LanguagePacksActivity` and `Tier3ModelActivity`) plus
automatic filename-pattern resolution within that folder (`DuplicateDownloadMatcher`, tolerating a
browser-inserted `" (N)"` duplicate suffix) - built specifically so the user would never have to hunt for a
file Samsung One UI's own download sandboxing had silently renamed. On a real device this failed outright:
a recent Android version (further tightened by Samsung's own sandboxing) refuses to let `ACTION_OPEN_
DOCUMENT_TREE` grant the Downloads folder itself at all ("Dieser Ordner kann nicht verwendet werden. Zum
Schutz deiner Daten einen anderen Ordner auswählen.") - a platform-level SAF restriction on exactly the
folder the whole mechanism needed, not a bug in the app's own resolution logic. D-413 reverted to the direct
single-file picker described above; `download.DownloadFolderStore` (the persisted tree grant) and
`download.DuplicateDownloadMatcher` (the duplicate-suffix matching) are gone, along with the upfront "why
we need a folder" rationale dialog a folder-grant request warranted but a single-file pick does not.

**Cleanup (kept from D-386).** `download.DownloadFileSupport.deleteIfRecentlyCreated()` deletes the picked
file via `DocumentsContract.deleteDocument` when its own `COLUMN_LAST_MODIFIED` is no more than
`DELETE_MAX_AGE_MILLIS` (60 seconds, the user's own explicit figure) old - a failed/aborted import leaves the
file alone (for inspection), but a genuinely successful one cleans up immediately. This still works
unchanged against a single `ACTION_OPEN_DOCUMENT` result, needing no folder grant of its own.

**D-386-followup, kept as a safety net even after D-413.** A manually re-picked file is no stronger a
guarantee of correctness than the automatic resolution it replaced - a stale same-named copy from an earlier
download, or the wrong language's archive, are both still one wrong tap away - so both content-level checks
introduced for the automatic-resolution design remain in place for language packs specifically (the LLM
model has no version/language concept to check against):
- **Staleness is reported accurately, not collapsed into one message.** `LanguagePackInstaller.
  compareVersions(packVersion, installedVersion)` (pure, unit-tested) distinguishes three outcomes -
  `INSTALL` (nothing installed yet, or the picked archive is strictly newer), `ALREADY_CURRENT` (exactly the
  same version), and `OLDER_THAN_INSTALLED` (the picked archive is strictly *older*) - where a prior `<=`
  check collapsed the latter two into the same "already up to date" message. An accidental downgrade is now
  surfaced distinctly, never silently treated as "nothing to do".
- **Language identity is verified, not assumed.** `version.txt` gained an optional second line - the pack's
  own declared language code (`"de"`, `"el"`, ...) - which `LanguagePackInstaller.parse()` cross-checks
  against the language actually being imported, throwing `LanguageMismatchException` (a distinct, specific
  "wrong language" message, not a generic import failure) on an actual mismatch. Tolerant of an archive with
  no second line at all (every archive built before this convention existed - never rejected on a missing
  declaration, only a present and wrong one). Both hosted packs (German, Greek) were rebuilt with this line
  (`dictionaries/de/version.txt` 33 -> 34, `dictionaries/el/version.txt` 1 -> 2 - `dict.tsv`/`bigram.tsv`/
  `hints.tsv` themselves byte-identical, verified after rebuild); the language-contribution guide documents
  the format for future community packs.

**Considered and explicitly declined (D-344's original two alternatives to a picker-based fix)**: HTTP
header control (`Content-Disposition`/`Content-Type` tuning on the hosted download) - the app does not
control every possible hosting surface a future community-contributed language pack might use (D-344's own
motivating case was GitHub raw content URLs). A raw-repository-path/Release-Asset approach was similarly
declined - the actual problem was never *where* the file is hosted, only *getting at* it again after the
browser saves it, which any picker-based approach already solves regardless of hosting.

**D-680 (checksums and one place for all addresses).** Every internet address the app knows is in `download.DownloadSources`;
`DownloadSourcesTest` fails if one appears anywhere else in the source code. The language packs and the mini-LLM are downloaded from a
fixed commit instead of `main`, and their SHA-256 is known, so each app version always gets exactly the files that belong to it. The
checksum is calculated while the picked file is copied. If it does not match, the user is warned that the file may be damaged,
outdated or manipulated, and can import it anyway: packs built by the user and other quantisations of the model stay usable. The
other checks (language, version, GGUF signature) come first and cannot be overridden. A pack without a checksum is imported as before.

**D-679 (download bridge).** If an app is installed that implements the Download Bridge Contract, such as Fetchling, the pages for
language packs and for the mini-LLM offer one button "Get with <name of the app>" instead of the browser download; importing a file stays possible. Without
such an app everything is as described above.
- **Finding it:** `BridgeClient.findBridges` asks Android's PackageManager for services with the contract's action; the manifest
  names this action under `queries`. There is no broadcast, and the app still has no internet permission. With several bridges, the user chooses.
- **Trust:** the bridge learns only the address from `DownloadSources`, word for word. A file whose checksum does not match is always
  discarded, without the "Import anyway" of a picked file. Which bridge it is does not matter, so its signature is not checked.
- **Course:** `BridgeDownload` belongs to the process, so rotating or leaving the page does not end a download. One runs at a time. The
  bridge asks the user itself; the page only opens its question.
- **Resuming:** what has arrived is kept in `noBackupFilesDir/downloads` under the checksum as its name, and the next attempt continues
  there. Parts of other versions and parts older than a week are deleted. The finished model is moved into place, not copied.
- **Failure:** every failure is explained and offers another attempt or the browser. Cancelling, here or in the bridge, is no failure. An up-to-date pack and a working model have no such button.
- **Pointing to it:** without a bridge, a card at the top of both pages offers downloads without the browser through a download app and names
  Fetchling as one such app, not as the only one or as a part of AdaptKey. "View" opens its F-Droid page
  (`DownloadSources.FETCHLING_PAGE`), "No, thanks" hides the card on both pages for good. A line at the end of the settings' info page
  always leads there, too. A bridge installed later is found regardless. There is deliberately no step in the setup wizard and no
  tip in the suggestion bar: it must never look as if AdaptKey needed two apps.
- **Telling who downloads (D-701):** with a bridge, another card takes that place: "Direct downloads with <name of the app>. AdaptKey only
  passes on the address of the requested file, never what you type. AdaptKey stays offline." The bridge may be any app, so the text
  promises only what AdaptKey itself does. It has no buttons, stays for good and does not depend on "No, thanks".
  The texts that describe the way through the browser are hidden meanwhile.
- **What may be opened:** only addresses from `DownloadSources`: the downloads, the form for sharing words (D-693) and the page of
  Fetchling. Typed words are never part of a link.

**D-701, D-710 (what the buttons look like).** On both pages, `ButtonRole` tells by the look of a button what it does:
- **Pale mint, arrow down:** gets a pack or the model that is not there yet. It is an offer, so it stays quiet, and it is deliberately not
  the green with which the space bar says "installed".
- **The blue of the space bar's update marker, circular arrow:** the step to take now, for an outdated pack, an old model file or a model that
  does not start. The status line begins with "Update: 76 → 77" in blue; the failed start is written in red.
- **Three dots:** the menu (`ActionMenu`) with importing a file and, for what is installed, "Remove" in red. Removing asks first.
- **Cross:** cancels a download, next to its progress bar.
All are round buttons without a label at the end of the line; screen readers and tooltips name them. A row without anything to do has only
the three dots, the built-in English not even those.

**Without a bridge**, the way through the browser takes two steps with the same button: it opens the download, with the arrow down also for an
update, as the colour tells what it is about and the icon what a tap does, and then becomes "Import the
downloaded file" with a sheet and a plus, which the status line names in blue, too. `BrowserDownloads` remembers the opened address until the
file is imported or the language or model is removed, also when the app ends meanwhile. The menu always offers both steps.

**D-710 (order of the languages).** "Installed" comes first, with outdated packs at the top, then "Available", each by the language's own name.
A row has one status line: "Installed: 84 · Q73", or "v77 · Q29" for a pack that is not there.

**D-663 (the import survives the picker's process death).** The language a pack row's Import button was
tapped for (`LanguagePacksActivity.pendingImportEntry`) rides the saved instance state and is restored in
`onCreate`, so a freshly-picked archive is still imported when the system kills and recreates the activity
while the picker is in the foreground - the reported issue-#40 shape on a low-RAM Android-Go device, where
the old code's picker callback fired with a null entry and silently dropped the RESULT_OK result (no
import, no toast). The restore is guaranteed to precede the callback by construction: the framework
delivers an activity result only between `onStart` and `onResume`, and the lifecycle-aware registration
defers anything that arrives earlier into the next ON_START - both strictly after `onCreate` has run.
Deliberately unchanged: the silent no-op for a result that arrives with nothing to attribute it to (a
cancel is a cancel; a recreated-without-state instance has no row to import for), and the tier-3 model
screen needs no counterpart - its picker carries no pending per-row state at all. Pinned by
`ImportStateRestorationRoboTest`.

---

## 31. Dictionary Noise — "Bri" Blacklist + Candidate Scan (D-345) [Dictionary Noise Scan]

D-345: "Bri" must be added to the bundled blacklist or removed from the bundled German dictionary
outright — it is not a real word and at best an obscure abbreviation, causing only false-positive
autocorrect/split interference. More broadly, the bundled German (and English) dictionaries should be
scanned for every remaining Wikipedia-corpus-extraction-noise entry of the same class: fragments, obscure
acronyms, and markup tokens that carry no real linguistic value. Each candidate should be listed and
confirmed with the user before removal (to avoid silently dropping a genuine rare word someone might type).
Truly obscure acronyms can always be learned individually by the user on demand (D-13/W-01). Extends the
data-quality work started in D-306.

---

## 32. Fuzzy Search Loading Indicator in the Suggestion Bar (D-346) [Fuzzy Loading Indicator]

D-346: when S-09's neighbour-prefix escalation (D-328) — or any other deferred/background fuzzy search —
is still running and has not yet returned a result for the current token, and the hot path found
nothing (the bar would otherwise be empty), the suggestion bar shows a loading placeholder pinned in the
bar's slot. Once the background search either finds a candidate or definitively finds nothing, the
indicator is replaced by the ordinary bar content (or an empty bar). The indicator never appears alongside
real suggestions, never blocks user input, and never delays the next keystroke.

D-362: the placeholder's own visual treatment - bold, noticeably larger than an ordinary suggestion, in a
dedicated warm amber, and animating through `...`/`..`/`.`/`..`/`...` (bouncing, not cycling forward-only)
every 400 ms - deliberately replaces the original static, italic, muted-grey "…" (confirmed too subtle to
actually notice next to ordinary suggestions of the same size and weight). The colour is its own, distinct
from every other chip's meaning - not S-06's verbatim-chip blue, not the muted grey still used for the
emoji-search-query chip. The animation starts full (three dots) and bounces down to one and back, rather
than starting at one dot and cycling up - the chip is often visible only briefly, and a forward-only cycle
was, in practice, mostly seen frozen at a single lone dot, reading as a rendering glitch rather than motion.

---

## 33. Gemini App — Cursor Nub Keeps Disappearing (D-347) [Gemini Cursor Nub]

D-347: in the Gemini app (Google's own conversational AI app), the cursor-positioning nub (the small
handle above the insertion caret used to drag the cursor around) flickers briefly and then disappears,
making cursor positioning effectively unusable. Reported by the user on their device, observed with
AdaptKey as the active IME.

A related, more serious data-loss bug was found and fixed from a real device log captured while
reproducing this: dragging the nub could corrupt the surrounding text outright (e.g. `"Test test. "`
losing its space and gaining a duplicated character). Root-caused to `reclaimSurroundingWord()` (§58)
combining a `before` fragment with an `after` fragment read from two different caret positions - the live
caret can genuinely move again, mid-drag, between two separate `InputConnection` reads. A first fix
narrowed the gap (reading `before` immediately before `after`/the anchor) but a second real device log
showed the identical corruption again - two calls issued back-to-back in source are still two independent
round-trips, with a real gap a fast drag can still move through. Fixed for real by deriving `before` and
`after` from the single `getExtractedText()` call already made for the anchor (its own `.text`, sliced at
its own `.selectionStart`/`.selectionEnd`) - one atomic read instead of several, so both fragments
provably describe the same document snapshot. Confirmed on device: the corruption is gone.

The original flicker/disappear symptom itself turned out to be a distinct, real issue with the same root
cause class: the D-62 reactive reclaim (`reclaimWordAtCaret()`) fired synchronously on every single
intermediate caret position reported while the nub was being dragged, and each firing that found a word to
reclaim called `setComposingRegion()` on the real, already-committed text - the Gemini field's own
drag-handle tracking stalls whenever that happens (confirmed: a position where nothing is reclaimed, e.g.
right after a period, never stalls). Debouncing the reclaim (100ms, tuned down from the usual 200ms
elsewhere in this app since a drag reports positions much faster than fluent typing does) removed the
churn *during* continuous movement, but confirmed on device: even the debounced call, the moment it
actually fires once the caret briefly settles, still stops the drag dead right there - Gemini's own handle
appears unable to tolerate a `setComposingRegion()` call at all while a drag might still be in progress,
regardless of timing.

**D-351: the reactive caret-move reclaim is now suppressed entirely for this one field**, identified by
package name (`com.google.android.googlequicksearchbox`) - no structural `EditorInfo` signal distinguishes
"this field's handle cannot tolerate a composing-region change" from an ordinary one, and no other tested
app has shown this behaviour. Typing-triggered reclaim (mid-word live correction once a character is
actually typed) is unaffected everywhere, including Gemini; only the D-62 "instant live correction the
moment the caret lands on a word with nothing typed" convenience is lost in this one app. Explicitly a
special case to keep watching, not a settled, final answer - the user is monitoring real-world use before
deciding whether anything further is needed.

---

## 34. Optional Double-Tap Backspace for Autocorrect Revert (D-348) [Double-Tap Backspace Revert]

D-348: an optional setting (default **on** since D-490 - the revert is the fresh-install default; an
explicitly stored Off keeps working) changes A-07's post-commit undo trigger from a single Backspace
to a double-tap — two Backspace presses within the existing `doubleTapDelayMs` window (G-05, 200-800 ms,
default 400 ms). When on, the first Backspace at the armed undo tail is an ordinary single-character delete
of the delimiter (D-348 v4: not a no-op — matches the plain single-tap behaviour exactly for that one
character) while the window stays armed; only the second Backspace within the window fires the actual
revert. Trailing whitespace beyond the armed tail is still consumed ordinarily by the first press (same as
the single-tap mode's own D-286/D-277 whitespace consumption). When off, the original
single-Backspace revert behaviour is unchanged. The motivation: a single-Backspace revert can conflict
with the user's intent to simply delete one character, and a deliberate double-tap is a clearer, less
surprising trigger for an action that replaces an entire word.

D-358: the delimiter a word was committed with is not always whitespace — a word committed directly by a
punctuation mark (e.g. a period) has that punctuation as its own delimiter. The first tap's "keep the window
armed" decision is judged against the delimiter's own real character, whatever it is, not merely "is it
whitespace" — otherwise a punctuation-committed word's very first tap wrongly reads as eating into real
content and discards the window before a second tap ever gets the chance to revert it.

---

## 35. Sentence-Start Capitalisation Is A Live-Only Mechanism, Never A Commit-Time Override (D-405) [Sentence Start Live Only, Never at Commit]

D-405: before this change, §6 hierarchy rule 1 ("explicit user input always wins") only ever protected an
*uppercase* choice - a token starting a sentence/line was force-capitalised again at commit regardless of
what was actually typed, silently overwriting a deliberate lower-case choice (e.g. explicitly Shift-disarming
a pre-armed capital and typing lower-case on purpose). Root-caused from a real device log: composing stayed
`"test"` throughout typing, yet the committed result was `"Test"` anyway.

Fixed by making rule 1 genuinely symmetric: sentence/line-start capitalisation is now applied **only** live,
by pre-arming Shift before the word is typed (the existing `armShiftForNextWord`/`ShiftGrace` mechanism,
unchanged) - the ordinary "forgot to capitalise" case is already fully handled by the time the first
keystroke lands, since the pre-armed Shift makes that keystroke land upper-case without any further user
action. `CapitalisationEngine.capitalise()` no longer independently re-derives capitalisation from sentence
position at commit time at all - whatever casing the token already carries by then is final, exactly like an
explicit uppercase already was. Every other §6 rule (editor-mandated `CapsMode`, proper/pure noun, B-02,
the LLM rule-6 exception) is unaffected - this is scoped specifically to the sentence-start mechanism.

A real trade-off, accepted deliberately: the removed commit-time check was also an unconditional backstop
for any *unrelated* gap in the live-arming path itself (this project has hit several such gaps before -
D-45, D-313, D-335) - such a gap would previously have been silently papered over by the commit-time
override; it now surfaces directly as a visible under-capitalised sentence start instead, which is
considered the more honest failure mode (traceable and fixable at its actual source, rather than masked).
If a genuine live-arming gap resurfaces, the fix is to trace and repair `armShiftForNextWord`/
`sentenceStartBefore`, not to reinstate a blanket commit-time override, which would silently reopen this
exact issue for every deliberate lower-case choice again.

D-406 is exactly this predicted scenario materialising - two genuine live-arming gaps, previously masked by
the removed commit-time override, surfaced directly once it was gone. See §37 for the fix (which stays true
to the "repair the live-arming path, don't reinstate the override" instruction above).

---

## 36. Autocorrect Confidence — A Unified, Graduated Measure Replacing Ad Hoc Gates (D-353/D-354/D-371/D-407) [Autokorrektur-Vertrauen]

D-353: the dictionary autocorrect previously decided whether to trust a candidate through several
independent, ad hoc gates evolved one at a time over many rounds - D-114/D-227's absolute frequency floor
(with a noun-tagged exemption), D-244's flat 100× A-01 override ratio, D-113's cost-2 override exclusion.
Each was individually correct against the case that motivated it, but the pile as a whole had no single
place answering "how confident are we in this specific correction" - which made both device-reported false
positives (e.g. D-244's own "Ohren"→"Ihren" regression) and the new C-22 setting below hard to reason about.

Replaced by `CorrectionConfidence`, a pure `[0, 1]` score computed one of two ways depending on the typed
token:

- **Unknown token** (no dictionary entry of its own): confidence is the edit cost (a cost-2 correction
  scores lower than an otherwise-identical cost-1 one) times how far the candidate's own frequency clears a
  reference point - a *much* higher reference for a noun-tagged candidate than a non-noun one, since a rare
  noun in the bundled Wikipedia-derived corpus is disproportionately a proper-noun artefact (D-227's own
  finding), while a common, correctly-recognised noun ("Jahren", A-08's own compound-rest correction) is not
  penalised once its own frequency clears that higher bar - a flat noun penalty would have punished both
  alike. D-611: since the dictionaries tell names from nouns, only a name has that higher bar (2000). For a single slip a noun has
  the bar of any other word and applies silently at Medium from frequency 12 on; with two edits, and in a split, it keeps the bar
  of the names.
- **Known token** (A-01's own override case): confidence is the edit cost times a log-scaled function of how
  many times more frequent the candidate is than the typed word itself, replacing D-244's flat 100× cutoff -
  calibrated so the confirmed-bad "Ohren"/"Ihren" case (70×) sits below the score every C-22 level requires,
  while the confirmed-good "ddr"/"der" (228×) and "due"/"die" (37,000×+) cases clear it.

Two thresholds, both exposed through **C-22 (Autocorrect)** - Off / Cautious / Medium (default) / Aggressive -
govern what the score is used for: at or above the **auto-apply** threshold, the correction is applied
silently at commit exactly as before; at or above the (always lower) **chip-offer** threshold, it is still
surfaced as an ordinary suggestion-bar candidate even when it falls short of silent application - an unwanted
suggestion is merely ignorable, unlike an unwanted silent replacement. Medium reproduces the pre-D-353
behaviour exactly against every existing regression case; Cautious/Aggressive are new, bounded by one rule
that holds regardless of which level is chosen: **no level may silently apply a correction shape already
confirmed to be a false positive** (the "Ohren"/"Ihren" case specifically) - Aggressive only ever admits more
of the previously-*untested* grey zone above that floor, never reopens a confirmed mistake purely because a
more permissive level was chosen. A standing regression test asserts this floor directly against Aggressive
(the most permissive level), so a future retuning of the formula's own constants cannot silently reopen it
again without that test failing first.

D-407: **Off** merges in the former, separate D-234 "Autocorrect" toggle - one slider instead of two settings
that could otherwise disagree. It is not a fifth confidence level at all (`AutocorrectAggressiveness` itself
still has exactly the three real levels above) - it independently disables silent application altogether
([AdaptSettings.autocorrectEnabled], derived from the same one stored value), while the underlying confidence
level used for ranking suggestions/chips still falls back to Medium, so the suggestion bar stays just as
useful with autocorrect off as it always was. Rendered as a slider (`LabeledSeekBarPreference`) rather than a
list, narrow enough that the selected level's name still fits beside it.

D-354: a typed token that is not itself a dictionary word may still be a genuine, simply unlisted German word
- most commonly, one built from a common prefix (`ab-`, `an-`, `ent-`, `über-`, `wieder-`, and similar) the
dictionary happens not to carry every combination of. When a correction candidate changes that recognisable
leading prefix (e.g. "aberkennen" → "anerkennen": "ab-" replaced by "an-"), the candidate's score is capped
below every C-22 level's auto-apply threshold - deliberately a cap on the auto-relevant score alone, not a
reduction applied uniformly, so the candidate still clears every level's chip-offer threshold and remains an
ordinary tappable suggestion; it is only ever silent application that is foreclosed. This prefix set is
deliberately broader than A-05's own `ver-`/`zer-`/`ent-`/etc. list (§7) - that list exists to gate a *split*,
where the variable separable prefixes (`über-`/`um-`/`durch-`/etc.) are deliberately excluded because each is
also a common standalone word; that reasoning does not apply to a soft plausibility cap on a whole-word
substitution, so the broader set is used here without contradiction.

D-371: a typed token ending in a digit (a house/model/version number glued onto a word without a separating
space, e.g. "Str12") gets its own cap in `CorrectionConfidence.forUnknownToken`, deliberately placed
*differently* from D-354's: strictly between C-22's Medium and Aggressive auto-apply thresholds, rather than
below every level's. A digit suffix is not evidence the whole token is a plausible unlisted word the way a
recognised prefix is (D-354's reasoning) - it is simply a shape autocorrect has historically been too eager to
silently strip - so an otherwise high-confidence candidate may still auto-apply, but only at Aggressive, the
level whose user has explicitly opted into the most permissive silent-correction behaviour; Cautious/Medium
are held to a chip offer only (the cap sits comfortably above every level's chip-offer threshold, so the chip
is never suppressed either). Reuses C-22 rather than a dedicated setting - a deliberate choice discussed
directly: this is a graduated risk-tolerance question C-22 already models end to end, not a genuinely
independent axis that would need its own control.

D-609: a cost-1 substitution whose only difference is the very first character, with those two characters
keyboard neighbours, is a first-key slip and earns a bounded +0.10 bonus in `CorrectionConfidence.forUnknownToken`
- the user's reported class (a shifted finger pattern makes the outermost second-row keys commit as their
neighbour: "ofeffer" for "Pfeffer", mirror-cased q/w for the other hand). The position is evidence the formula
previously ignored, and it is exactly what separates this admitted class from D-114's protected
"Virhin" → "Virgin" case (substitution at position 3, so the flag is never set - and even a wrongly-set flag
would keep frequency 62 below every auto threshold). "Pfeffer" (157, NOUN, real bundled data) moves from below
every auto threshold (~0.665) to clearing Medium/Aggressive (0.765); Cautious keeps it chip-only, so the level
gradation survives; nouns are newly silent at Medium from frequency ~140 (was ~300), at Aggressive from ~96;
non-nouns from ~9 (was ~12), consistent with D-227's own under-counted-real-word reading. The bonus is applied
*before* the D-354/D-371 caps, which keep winning over it. The same round floors `correctionCandidates`' capped
keyboard-neighbour first-char buckets at 300 (`FIRST_CHAR_NEIGHBOUR_MIN_LIMIT`): the pure share formula
(2000/9 = 222 for "ofeffer") had left the real candidate "pfeffer" (157) at rank 217 of its bucket, five seats
from silent starvation (D-209's shape, reached from the neighbour side); the own-character (D-209) and
umlaut-variant (D-221) buckets stay uncapped. The noun-penalty question the round explicitly examined - whether
the dictionary cleanup rounds made the noun curve obsolete - is answered no for now: the tagged PROPER_NOUN class
is clean, but the effective protection lives in the still artifact-contaminated plain-NOUN class and the pinned
D-114 case itself; differentiating the curve (retag + split reference frequencies) is a registered backlog idea,
deliberately not part of this round. (Done with D-611, see above; "Pfeffer" no longer needs the bonus.)

---

## 37. Auto-Caps Is A Position Property, Not An Event - Closing D-405's Predicted Live-Arming Gaps (D-406) [Auto-Caps: A Position Property]

D-406: a real device repro exposed that Auto-Caps had, in practice, drifted from the model §6/G-05 already
describe (a position's Shift state is derived fresh every time that position is reached) toward something
closer to "an event (typing punctuation, entering a field) sets a state that then persists" - the two are
usually indistinguishable, since the position most commonly *is* reached right after the triggering event,
but diverge sharply the moment a caret move or a delete lands somewhere else first. Three gaps, found by
tracing one real repro end to end (type a sentence-ending period, tap back into the previous word to fix a
typo, Backspace to correct it):

1. **A caret reaching a new position with no keystroke of its own** is only re-derived
   ([armShiftForNextWord]) on one of its two code paths. `reclaimWordAtCaret()` (§58/D-62, reached while no
   composing token was active) already did this correctly since D-313. The other path - an external caret
   move away while a composing token *was* still active, handled inline inside `onUpdateSelection` itself -
   never re-derived Shift at all; whatever state happened to be active before the move simply stayed.
2. **A stale pending-auto-space guard could swallow a Backspace entirely.** `handleBackspace()`'s existing
   D-262 guard (a Backspace right after a still-pending sentence-punctuation auto-space removes only that
   space) trusted the pending flag unconditionally. `reclaimWordAtCaret()`'s own debounce
   (`RECLAIM_DEBOUNCE_MS`, tuned for an unrelated reason, D-347/D-350) means a Backspace pressed faster than
   that window could still hit this guard with a caret that had already moved away - consuming the flag,
   deleting nothing, and returning before ever reaching the ordinary delete/re-derive path below. Fixed by
   verifying the caret is genuinely still at the auto-space position before intercepting the keystroke;
   otherwise the flag is treated as stale and the keystroke falls through to an ordinary Backspace. (D-416
   later removed this whole guard, flag and all, along with the eager auto-space mechanism it protected - see
   A-12 for the current, deferred model, which has no comparable stale-flag risk left to guard against.)
3. **Deleting a non-letter character had no re-derivation at all in the "off" direction.** The pre-existing
   D-45 fix only ever re-armed Shift *on* when deleting a character revealed a genuine sentence start
   (checked via one standalone, single-call-site re-check); there was no equivalent for the "not a sentence
   start" direction, so a stale "on" could survive deleting punctuation or whitespace unchanged.

The fix generalises rather than patches each symptom individually - `applyShiftAfterDelete()` (Addendum to
G-05) now has exactly two cases: a deleted **letter** is a genuine, deliberate exception to context
derivation (its own case is the only signal - uppercase arms Shift on, lowercase sets it off outright, never
merely "left as it was"); a deleted **anything else** (punctuation, whitespace, a digit) is not special at
all and gets the exact same [armShiftForNextWord] re-derivation every other newly-reached position gets, in
both directions. This single change subsumes D-45's own former standalone re-check (removed - it only ever
covered the "on" direction, from one call site) and applies consistently everywhere a character is deleted,
not only the one path D-45 originally patched.

Together with (1) and (2) above, every way a caret can reach a new position - typed forward, tapped, dragged,
moved by an arrow key, or backspaced into - now consistently answers the same question the same way: what
should Shift be *at this position*, derived fresh, never carried over from wherever it happened to be before.

---

## 38. Bundled-Dictionary Lemma Link (D-412) [Lemma Column + Verb Sweep]

D-412: `WordEntry` gained an optional `lemma` field - for a bundled entry that is itself an inflected
form of another bundled word (e.g. `ging` of `gehen`), that base form's own key; `null` for a base form
itself or any entry with no recorded link. Bundled-dictionary-only (`SqliteDictionaryStore`'s
`TABLE_WORDS`) - never set on a learned entry, and the learned table (`TABLE_LEARNED`) gained no such
column at all. `dict.tsv`'s word-line format gained a matching optional 4th column
(`<word>\t<freq>\t<pos>\t<lemma>`), parsed by `DictionaryAssetParser` exactly like the POS column: absent
or empty means no link, backward-compatible with every existing row in every language's asset.

Motivation: laid down as groundwork for D-404 Tier 1 (generative morphology) while the German dictionary's
verb-inflection tagging work (D-412's own sibling effort, see `AdaptKey-Progress.md`) is under way anyway -
the base-form link for each inflected form found during that work is recorded directly as a byproduct,
rather than needing a separate future pass to re-derive it. As of this writing the field has **no reader
anywhere in the app** - purely descriptive metadata until a future feature consumes it, the same status
D-368's own `VERB` tag had before this round.

D-404 Tier 1 (see `AdaptKey-Progress.md`) later used this same column, first for the complete noun/verb
paradigms and subsequently for adjectives: every declined/degree form generated for an already-bundled
adjective lemma (full 4-case x singular/plural x strong/weak/mixed declension across Positiv/Komparativ/
Superlativ) is lemma-linked here exactly like a noun or verb form, and the lemma's own row gained the
`ADJECTIVE` POS tag alongside whatever it already carried (`OTHER,ADJECTIVE` for a word like `schön`,
mirroring the existing `NOUN,OTHER` multi-tag convention). Still no code reader anywhere in the app for any
part of speech - remains descriptive metadata.

Migration mechanics deliberately mirror D-388's `last_touched` column precedent, not the more destructive
`onUpgrade`/`DATABASE_VERSION` path: this project never bumps `DATABASE_VERSION`, since `onUpgrade` drops
every table including `TABLE_LEARNED` (the user's real, irreplaceable learned words and blacklist) and
rebuilds it empty - a guarded `ALTER TABLE ADD COLUMN` in a new `ensureLemmaColumn()`, called unconditionally
from `init {}` exactly like `ensureLastTouchedColumn()`, is the safe, established pattern for evolving this
schema without ever risking that data. Unlike `last_touched`, no existing-row backfill is needed: `TABLE_WORDS`
is entirely reseedable from the language-pack asset (`resetBundledWords()` + `bulkImport()`), so a `NULL`
default for every pre-existing row is simply correct until the next reimport populates real links.

The lemma value itself is stored as a plain word string (matching how `dict.tsv`/the TSV parser already
treat the POS field, not as a `rowid`/integer foreign key) - `TABLE_WORDS.wkey` is already the indexed
primary key, so a text-keyed lookup is no slower in practice, and every other cross-reference in this schema
(`TABLE_BIGRAMS`, `TABLE_LEARNED_TRIGRAMS`, `TABLE_BLACKLIST`) already keys by the same lower-cased text
form rather than by rowid - a rowid-based reference would also not survive `TABLE_WORDS`'s routine
wipe-and-reseed cycle in any well-defined way, since SQLite gives no guarantee that rowids are stable across
a `DELETE`+bulk-`INSERT` pair.

**D-467/D-468 (2026-09-10): structural invariants, and why a one-hop resolver makes them matter.**
`AdaptKeyService` resolves a word family with exactly ONE hop (`entry.lemma ?: entry.word`) - so a `lemma`
column that is internally inconsistent produces two concrete, silent failure modes rather than a crash: a
**chain** (the lemma itself has a lemma) hands two members of the same real family two different family
keys, so D-404 Tier 2's veto silently fails to fire between them; a **cycle** (A's lemma is B and B's lemma
is A) can never hang the one-hop resolver, but still makes two words look related (or unrelated) when they
are not. A **self-link** is a degenerate one-member cycle. `dictionaries/lemma_check.py` checks all three as
hard PASS/FAIL, and `dictionaries/lemma_repair.py` fixes them mechanically: chains always flatten onto their
deepest root (asserts nothing new, exactly what §320/§321 already required); cycle direction is decided,
where decidable, from the language's own retained Wiktionary paradigm extract (which of the two forms is
attested as a paradigm headword with the other listed among its own forms) - undecidable cycles have every
link among their members dropped, failing open to pre-D-404-Tier-2 behaviour for that pair rather than
asserting a guessed direction. German (§482) got all 27 of its cycles decided this way, because its own
`wiktionary_verben.tsv` lists only genuine infinitives (conjugated forms are never given their own row) -
the attestation check can only be one-sided there. **Confirmed NOT to generalise to the other 30 packs**
(§484/D-468): their own extraction gives an inflected form its own full paradigm entry too (e.g. French
`grandes` has its own Wiktionary page listing `grand` among ITS forms, exactly as `grand`'s page lists
`grandes`), so a cycle's two directions end up equally "attested" by construction - proof, not just
observation: a 2-cycle A<->B can only exist in the first place if `forms(A)` contains B AND `forms(B)`
contains A, which is precisely the condition the attestation check requires to decide a direction, so it is
guaranteed to tie for essentially every real case. Frequency-ratio tie-breaking was considered and rejected
for the same reason the `--suspects` screen is explicitly out of scope for D-468: a suppletive paradigm
(`is`<-`be`) looks identical to a mis-link by shape alone, and only a speaker of the language can tell them
apart - using frequency to force a direction would silently reintroduce exactly that judgement call.

---

## 39. Learned-Words Base-Form Consolidation — Tier 3, Non-LLM Path (D-404) [Learned Flooding: Three-Tier Plan]

D-404's backlog item lists three tiers of inflection-awareness; this is Tier 3, scoped purely to the Learned
Words list (`TABLE_LEARNED`) and its own editor - not the bundled dictionary's ranking/override logic (Tier
2, untouched) and not full generative runtime morphology (Tier 1, untouched). Motivation: an inflected form
typed enough times to promote (e.g. a genitive "Hundes") used to sit in the learned list as its own,
unrelated-looking entry even after the base form ("Hund") was also learned - flooding the list with what is,
to the user, the same word.

`TABLE_LEARNED` gained its own `lemma` column (a guarded `ALTER TABLE ADD COLUMN`, `ensureLearnedLemmaColumn()`,
called unconditionally from `init {}` exactly like D-412's `ensureLemmaColumn()` for the bundled table -
`DATABASE_VERSION` is still never bumped, so the user's real, irreplaceable learned words are never at risk).
Unlike the bundled table, `TABLE_LEARNED` cannot simply be reseeded, so every pre-existing row gets a one-time,
maximally conservative consolidation pass right inside the migration - see below.

**Category ("unbekannt" until determined).** `WordEntry.partsOfSpeech` already defaults to the empty set; a
freshly learned word already started there. What's new is a single non-LLM heuristic in `AdaptKeyService.
learnWord()`/`learnWordStrong()`: a word typed capitalised at its first letter, but only when this happens
*mid-sentence* (`!tokenSentenceStart` - a sentence-start capital says nothing about the real category, since
every word gets one) and only while the category is still unset, is assumed to be a `NOUN` (`categoryHint`,
a new optional parameter on `DictionaryStore.learn()`). Never overrides an already-known category, and is
re-applied on every reinforcement, not only at first promotion - a word first learned at a sentence start
stays "unbekannt" and can still resolve itself the first time it is later typed mid-sentence. The editor
(§13) shows an entry with no category with a trailing asterisk, so a power user knows to check it.

**Base-form linking (`LearnedLemmaLinking`).** Extremely conservative and lookup-only, mirroring D-115/D-125's
existing `RegularVerbInflection` pattern (strip a closed set of endings, check whether the reconstructed
candidate is already known) but for the learned lexicon specifically, in both directions:
- *Forward* (`findLemma`): the word just learned is itself checked against a set of noun endings
  (genitive/dative/plural-style: `-s -es -e -en -er -n -nen -ern`), then a set of adjective declension/degree
  endings (D-404-followup: plain declined Positiv `-em`; Komparativ `-er -ere -eren -erem -erer -eres`;
  Superlativ, both the regular `-ste -sten -stem -ster -stes` family and the dental/sibilant-extended `-este
  -esten -estem -ester -estes` one, e.g. `heiß` -> `heißesten` - both tried unconditionally rather than
  picking the grammatically correct one for a given stem, since this lookup has no way to know it), and, when
  none of those match either, `RegularVerbInflection`'s own personal-ending set - if a stripped candidate
  already exists as its own `TABLE_LEARNED` entry, the new word links to it. Deliberately does not attempt
  e-elision (`dunkel` -> `dunkler`) - a plain suffix strip cannot recover an elided stem, so an e-eliding
  adjective falls outside this conservative linker's reach, the same kind of accepted scope boundary
  `RegularVerbInflection` already draws around strong/ablaut verbs.
- *Reverse* (`candidateInflections`): the word just learned may itself be the base a not-yet-linked existing
  entry is an inflection of (the "Hundes" learned first, "Hund" learned afterwards" case) - every plausible
  inflected form of the new word (noun and adjective endings, plus verb-personal forms when it looks like an
  infinitive) is checked against the existing lexicon, and any match still missing its own link is linked back
  to it.

All three endings families are tried unconditionally, rather than gating on a suspected category first -
a coincidental match against an unrelated learned word is possible in principle (the same accepted trade-off
`RegularVerbInflection` already documents for its own narrower case) but only ever links two words the user
has genuinely typed and had learned already, never fabricates an entry. A link, once set, is never overwritten
by a later automatic pass (only the editor's own manual "Grundform" correction can change it) - `putWordInternal`'s
own `INSERT OR REPLACE` semantics mean every `TABLE_LEARNED` write must now explicitly carry the entry's
current lemma forward (mirrors how `last_touched` and, for the bundled table, `lemma` itself already had to be
carried forward the same way), or an established link would be silently wiped on the very next reinforcement.

**Migration's own one-time pass.** After the `ALTER TABLE`, every existing row starts with `lemma = NULL`;
`ensureLearnedLemmaColumn()` then runs the *forward* check for every row against every other row already in
the table - lookup-only, same as the ongoing per-`learn()`-call check. Running it forward for every row
already covers both directions across the whole existing set (an inflected form's own row finds its base; a
base form's own row is found *by* the inflected form's row when that one runs its own check), so no separate
reverse sweep is needed here the way a single freshly-learned word needs one. A future LLM-aware reprocessing
pass superseding this conservative one when a tier-3 model is already installed at migration time is part of
the design (see below) but not yet implemented.

**Editor (§13).** The list itself now shows only entries with no base-form link (`lemma == null`) as their
own row - a linked inflected form no longer clutters the list once its base is also known. Known limitation:
a linked ("child") entry that was mis-linked has no direct path back into the editor's own tap-to-edit dialog
today, since it no longer appears as its own row - only reachable indirectly, by relinking the correct entry.
The existing tap-to-edit dialog (D-292/D-294) gained a category multi-select (one checkbox per
`PartOfSpeech` tag) and a "Grundform" dropdown (every other learned word, plus "unbekannt" for no link) -
`SqliteDictionaryStore.setLearnedCategories()`/`setLearnedLemma()`, both plain column updates, let a power
user review or correct either by hand. Framed explicitly as a power-user-only surface (low impact on a normal
user, who has no reason to open this screen at all) - the rough edge above was accepted on that basis rather
than building a "reveal hidden family members" affordance for it.

**With-LLM path (removed, D-694).** The mini-LLM was meant to write whole word families as text; it never produced a usable one.
The forms of learned nouns are now derived from known ones while typing (§53), without the mini-LLM and without storing them.

---

## 40. Acronym Protection - Never Autocorrected, Learns at the Ordinary Threshold (D-404-followup) [Acronym Protection]

A word typed entirely in capitals ("ETF", "AVD" - at least two letters, so a lone capitalised initial does
not count) is the user's own deliberate, explicit signal for "this is an acronym" - recognised by a small,
shared, pure shape check, `suggestion.Acronym.isAcronym()`, with no dictionary lookup at all. Confirmed as a
genuine, currently-reproducible bug before this fix, not a hypothetical: run against the real bundled German
dictionary, typing `"etf"` was silently autocorrected to `"etc"` (a common, cost-1-QWERTZ-adjacent word) on
*every* attempt - since the acronym was never yet learned, W-02's own promotion counter for it could never
even begin to move (each commit became "etc", not "etf"), so the acronym could never be learned through
ordinary typing at all, no matter how many times the user retyped it.

Two call sites share this one check, deliberately kept in lockstep rather than duplicated:

- `DictionarySuggestionProvider.bestCorrection()` (backs `autocorrectFor`/`bestCorrectionFor`/
  `highConfidenceCorrection` - A-01/A-07's single choke point) refuses outright to ever autocorrect an
  acronym away - checked against the *original* typed casing, ahead of every other branch including the
  ordinary known-word-override check, and regardless of how confident or how much more frequent a rival
  candidate looks. This is an absolute veto, stronger than D-403's own `learnedCasingOf` exemption (which
  only protects a word already learned) - an acronym is protected on its very first, not-yet-learned typing
  too, which is the exact case the reproduced bug fell through.
- `AdaptKeyService.learnThresholdFor()` (W-02) checks the acronym signal first, ahead of both existing
  compound-suspicion signals (`hasEmbeddedCapital`/`looksLikeUnsplitCompound`) - an acronym is never treated
  as a suspected unsplit compound (its embedded capitals are exactly what make it an acronym, not evidence
  of a missing space, the same embedded-capital shape `hasEmbeddedCapital` alone cannot tell apart), so it
  promotes after the ordinary two repetitions (`LEARN_THRESHOLD`) rather than four
  (`COMPOUND_LEARN_THRESHOLD`).

Once learned this way, the acronym is found and offered normally under a later lower-case typing too - no
special handling needed, already an existing property of the store/suggestion design: a word's lookup key is
always its lower-cased form regardless of stored casing (`wkey`), so `"etf"` and `"ETF"` resolve to the same
row, and the suggestion filter (S-02) only ever drops a candidate that is an *exact* (case-sensitive) match of
the current input - `"ETF"` therefore still surfaces as an ordinary, unfiltered, high-priority suggestion chip
when `"etf"` is typed later, exactly like any other completion. Deliberately not silently auto-substituted for
the user on commit, consistent with A-01's own "explicit input is never silently changed" principle applied in
the other direction - the user taps the chip (or keeps typing) to get the correct casing, the same way any
other suggestion is accepted.

Accepted trade-off, confirmed with the user: a stuck Caps Lock would make every subsequent word match this
same all-uppercase shape, disabling ordinary typo-autocorrection for as long as it stays engaged - matches
how other mainstream keyboards already treat all-caps input, and the user explicitly weighed this against the
alternative (acronyms permanently vulnerable) and preferred it.

---

## 41. Suggestion-Chip Trailing Space Never Grows Into Adjacent Punctuation or a Hyphen (D-369) [Chip Space Does Not Grow]

D-369: accepting a suggestion-bar chip (S-01's ordinary word/completion chips, B-03's compound chip, and
S-11's dual-casing chip alike) mid-text - the composing token sits before real, already-typed text, most
commonly a D-62 reclaim - adds a real trailing space to continue typing, except when the document text
immediately following the composing token already makes one unwanted. This already covered genuine
whitespace (D-144/D-183); D-369 widens it to two further cases where a leading space would visibly break
what already follows:

- **Sentence/clause punctuation with no space in front of it** - the same set A-12/D-29 already treats as
  "hugs the previous word" (`.`, `,`, `!`, `?`, `;`, `:`, `)`). Reclaiming a word that already sits directly
  before one of these (e.g. fixing a typo in a sentence's last word before its full stop) must not shove a
  space in between them.
- **A hyphen (B-01)** - reclaiming a segment of an already-typed hyphen-compound (e.g. fixing a typo in
  `"Rhein"` within `"Rhein-Main-Gebiet"`) must not grow a space into the middle of the compound.

Text snippets (§61) never get a space.

A closing quote is deliberately excluded, consistent with D-370's own resolution (open/close-quote
disambiguation was judged not worth the added complexity there) - not reopened here.

---

## 42. Haptic Feedback Respects the OS's Own Intensity Slider (D-396) [Haptics Follow the OS Slider]

D-396: the per-key/Caps-Lock vibration (D-06/G-06) previously fired identically regardless of the OS's own
"Haptic feedback" intensity setting (Settings > Sound & vibration - off/low/medium/high, `Vibrator.
VIBRATION_INTENSITY_OFF/LOW/MEDIUM/HIGH` = 0-3). Researched directly against AOSP source before
implementing, not guessed: the read-back API a normal app would want
(`Vibrator.getDefaultVibrationIntensity(usage)`) is `@hide`/`@TestApi`, not public SDK - but the underlying
`Settings.System` key it reads (`"haptic_feedback_intensity"`, confirmed live in `VibratorService.
updateVibrationIntensityLocked()`) is an ordinary, unrestricted-read provider value, just not exposed as a
named public constant. Two independent mechanisms now apply this level, corresponding to the two things it
can mean:

- **Strength (automatic, no code change beyond correct classification):** the system itself scales a
  vibration's amplitude according to this slider, but only for a vibration it recognises as touch feedback.
  Every vibrate() call now explicitly classifies itself for this - `VibrationAttributes.
  createForUsage(USAGE_TOUCH)` on API 33+ (already in place before D-396), and, newly, `AudioAttributes.
  USAGE_ASSISTANCE_SONIFICATION` via the deprecated-but-still-only-available `vibrate(VibrationEffect,
  AudioAttributes)` overload below API 33 (minSdk 26) - previously an entirely unclassified `vibrate(effect)`
  call on those API levels, meaning the system's own scaling never reached it at all pre-D-396.
- **Quantity (new, explicit in-app logic):** a new `HapticTier` enum (`MODE_SWITCH` < `CORRECTION` <
  `KEY_PRESS`, thresholds 1/2/3) classifies every vibration-triggering event by how significant/rare it is;
  `AdaptKeyboardView.refreshSystemHapticLevel()` reads the raw settings key (re-read on every
  `applySettings()` reload, cheap - not a per-keystroke cost) and an event only fires when the current system
  level meets its tier's own threshold. At system level 1 only a genuine mode switch (`?123`/ABC toggle,
  Caps Lock engage) still vibrates; level 2 adds a silently-applied autocorrection or an accepted suggestion
  chip; level 3 (the maximum, and the fallback whenever the read fails or the key is absent) adds every
  ordinary key press - today's original, always-on behaviour. Level 0 (system off) silences everything,
  independent of the app's own C-13 toggle.

The correction/chip-acceptance tier is genuinely new wiring, not a reclassification of something that
already vibrated - `AdaptKeyService.notifySuggestionAccepted()` (D-88/§56's existing single choke point for
both a silent `finalizeAndCommit()` correction and an explicit `onSuggestionClicked()` chip tap) now also
calls the new `AdaptKeyboardView.fireCorrectionHaptic()`, alongside the flying-chip animation and optional
sound it already triggered there.

C-13 (the app's own per-key haptics toggle, default off) and G-06's separate, independent Caps-Lock-haptic
toggle (default on) are both unchanged and still gate everything first, exactly as before - D-396 only adds
a further, system-level filter on top of whichever of those the user has already turned on; it introduces no
new setting of its own.

Device-confirmed (2026-09-04, Pixel 9a): the quantity gate above works exactly as described - fewer of the
app's own event tiers vibrate at a lower system level. The *strength* half needed a follow-up though: the
`HapticTier.KEY_PRESS` feedback felt too strong at the system's own high level. Researched directly against
AOSP's `VibrationScaler` source before changing anything, not guessed: the OS's own per-level scaling is a
modest 0.6x-1.4x delta around whatever amplitude the app itself requests - never an exemption, and never
avoidable by deliberately going unclassified either (every usage category, including "unknown", goes through
the identical scaling computation), which would only reopen the D-06/D-34/D-66/D-75 OEM-mute risk this
project already fixed once. So `HapticTier.KEY_PRESS` (the frequent, should-stay-subtle tier) now requests a
deliberately low, fixed amplitude (`KEY_PRESS_AMPLITUDE`, a considered starting point, not yet individually
device-tuned) instead of `VibrationEffect.DEFAULT_AMPLITUDE`, keeping its whole 0.6x-1.4x range comfortably
quiet; `MODE_SWITCH`/`CORRECTION` are unaffected, still `DEFAULT_AMPLITUDE` - firmer confirmation for their
rarer, more significant events, matching what the user actually reported as fine.

Further feedback (still same session): the user wanted `HapticTier.KEY_PRESS` to read as a short click/detent
rather than a brief buzz, and quieter still. A manually-timed `createOneShot()` pulse is just an on/off motor
tap - it cannot really render a "click" feel on its own. `VibrationEffect.EFFECT_TICK` (API 29+) is a real,
hardware-tuned predefined effect built for exactly this lighter click/detent sensation, with `createPredefined
()`'s own documented graceful fallback to a generic pattern on a device without a dedicated implementation -
no capability check of the app's own needed - and it still respects the OS's own per-level scaling (confirmed
against source: `VibrationScaler` maps the system's intensity setting directly to a predefined effect's own
hardware LIGHT/MEDIUM/STRONG strength, the prebaked-effect equivalent of the plain-amplitude scaling already
confirmed above), so `HapticTier`'s own quantity gating is unaffected either way. `KEY_PRESS` now uses
`EFFECT_TICK` on API 29+; below that (no predefined effects at all), `createOneShot()` remains the only
option, with its own duration/amplitude both further shortened/lowered (`KEY_PRESS_FALLBACK_DURATION_MS`/
`KEY_PRESS_AMPLITUDE`, both considered starting points, not device-tuned) to approximate the same short, quiet
feel as closely as a plain pulse can - noting D-06/D-34's own older, opposite-direction finding that a *very*
short pulse could read as imperceptible on that device, so this specific fallback path deserves its own real
check if ever exercised on genuinely old (API 26-28) hardware.

Device-confirmed (2026-09-04, Pixel 9a): `EFFECT_TICK` gives exactly the click/detent feel and quietness the
user wanted ("das gefällt mir richtig gut") - genuinely `EFFECT_TICK` itself, not the pre-API-29 fallback, on
this device.

**D-396-followup (v3): the L-05 long-press-popup flow's own haptics, raised by the user in the same round.**
Three distinct moments exist around a popup - the initial tap-down, the popup opening, and an alternative
being accepted - and only one of the three actually needed a vibration:

- **Tap-down** (already `HapticTier.KEY_PRESS`, unchanged): correctly kept - delaying it until a long-press
  is confirmed would make every ordinary, non-held tap feel unacknowledged.
- **Popup opening**: previously fired the platform's own generic `performHapticFeedback(HapticFeedbackConstants
  .LONG_PRESS)` unconditionally for every non-Shift long-press with alternatives - judged redundant by the
  user (the tap-down cue already confirmed the press) and removed for that case. Still kept for the one
  remaining branch that shows no popup at all (a key whose only long-press action is the listener callback,
  `onLongPressListener`) - untouched, since the user's own complaint was specifically about the popup case.
- **Accepting an alternative** (`AdaptKeyboardView.commitPopupSelection()`, on release with a real
  `popupKey`/selected alternative): previously silent - the one genuinely missing cue. Now fires
  `HapticTier.CORRECTION`, the same "a deliberate selection was just accepted" tier a suggestion chip already
  uses - not routine typing (`KEY_PRESS`), not a mode change (`MODE_SWITCH`).

G-06's own Caps Lock long-press is unaffected by any of this - it already had its own dedicated
`playCapsLockHaptic()`/`MODE_SWITCH` call at the long-press-fires moment, never the generic
`performHapticFeedback` call this change removes.

**D-396-followup (v5):** device feedback on the above - the popup-open cue's removal was confirmed correct,
but accepting an alt-char (still `DEFAULT_AMPLITUDE`, unchanged since D-396's own original round) turned out
considerably too pronounced once the user actually felt it fire for this much more frequent everyday action,
not just for the rarer suggestion-chip case `CORRECTION` was originally tuned for. `CORRECTION` now uses a
new, explicitly lowered `CORRECTION_AMPLITUDE` instead of `DEFAULT_AMPLITUDE` (a considered starting point,
not yet device-tuned) - deliberately kept a bit firmer than `KEY_PRESS_AMPLITUDE`, since accepting a selection
is still a rarer, more deliberate action than routine typing. `MODE_SWITCH` is untouched, still
`DEFAULT_AMPLITUDE`.

**D-451: the popup-opening cue from D-396-followup (v3) is reinstated - the user's own later reversal of**
**that earlier call.** Opening the L-05 alternatives popup now fires a haptic again, via a new
`HapticTier.POPUP_OPEN` that plays the identical click effect `KEY_PRESS` does (`EFFECT_TICK` on API 29+,
the same timed fallback below it) - "the same system-standard click, with fallback" the user asked for -
but with its own `minSystemLevel` of 1 rather than `KEY_PRESS`'s own 3, so it still registers even with the
OS's "Haptic feedback" slider turned down to its lowest setting, the same way `MODE_SWITCH` already does.
Gated on the ordinary `hapticsEnabled` toggle, exactly like `KEY_PRESS` - conceptually still an ordinary
key-touch confirmation, not a setting of its own.

---

## 43. Generic Row-Crossing Vertical Touch-Drift Cap (D-397) [Row Drift Cap]

D-397: the T-03 personal offset model's existing tighter direction-specific caps (D-133's bottom-row-into-
space-bar case, D-231/D-233's Enter/Backspace pair) were each added individually, for one specific
device-reported over-drift - every other row boundary was left at the model's full isotropic 0.5 cap, so a
key with no reported problem of its own (the named example: `q` reaching far enough downward to register as
`a`) had no protection at all. Discussed directly rather than adding one more hand-picked pair: a genuinely
*generic* rule was preferred - "reach less into whichever row happens to be there," for every key, on every
layout, present or future, without a per-character list to maintain per layout.

**Mechanism.** [`RowGeometry`](app/src/main/kotlin/de/froehlichmedia/adaptkey/keyboard/RowGeometry.kt) is a
new, purely static, Android-free row/column position model - one `List<String>` of letter rows per
[`LayoutKind`](app/src/main/kotlin/de/froehlichmedia/adaptkey/keyboard/LayoutRegistry.kt), plus the shared
digit row - extracted from [`KeyboardProximity`](app/src/main/kotlin/de/froehlichmedia/adaptkey/suggestion/KeyboardProximity.kt)'s
own per-layout `ROWS` lists (D-442), which used to duplicate this exact geometry purely for typo-adjacency
scoring (D-28/D-38). Both purposes now read from this one shared source, so the two can never silently
disagree about a layout's own row geometry; `KeyboardProximity`'s eight per-layout objects were updated to
build their `ROWS` from `RowGeometry.rowsFor(...)` instead of a hand-duplicated literal, with no change to
their own observable adjacency behaviour (confirmed by the existing `KeyboardProximity*Test` suites, which
exercise only the public `adjacent()`/`neighboursOf()` API and pass unchanged).

`AdaptKeyboardView`'s `downwardOffsetFactorFor()`/`upwardOffsetFactorFor()` (the functions T-03's
per-candidate cap already dispatches through) now fall through to a new, shared
`genericVerticalOffsetFactorFor()` once their own existing tighter special cases don't match: for a
[`KeyCode.CHAR`] key on the ordinary letters surface (`InputSurface.LETTERS` - which URL/email mode also
stays on, since only their bottom control row differs, per L-01/E-01/U-01), if `RowGeometry.hasRowAbove()`/
`hasRowBelow()` says the active layout genuinely has another row on that side, the key's own drift in that
direction is capped at a new `GENERIC_VERTICAL_OFFSET_FACTOR = 0.3` (looser than the three existing
0.25-tuned special cases, tighter than the model's own general 0.5) instead of the full isotropic cap.
Deliberately scoped to `InputSurface.LETTERS` only - the symbol/calculator surfaces reuse some of the same
characters (digits especially) in an entirely different, unrelated grid `RowGeometry` knows nothing about.

**The persistent number row (L-06/C-09) is treated exactly like any other row, per explicit user
instruction** - when shown, it participates in `RowGeometry`'s row list like the three letter rows do, so
the top letter row gets the same generic upward cap toward it that any other row boundary gets, and the
digit row itself gets the same generic downward cap toward the top letter row; when the number row is
hidden (C-09 off), the top letter row simply has no row above it and gets no upward cap, exactly as before.
D-554's swipe-open reveal counts as "shown" for this rule: both `RowGeometry` call sites read the
effective flag (C-09 setting OR the transient reveal), so the revealed row gets the same caps a
permanently-shown row gets, and a C-09-off letters surface without the reveal keeps its no-cap state.

**Deliberately not modelled**: the boundary between the third letter row and the space bar below it - that
boundary already has its own tighter, device-confirmed 0.25 override (D-133), checked first, so
`RowGeometry.hasRowBelow()` for the third letter row correctly stays out of scope for it (see that
function's own KDoc) rather than silently loosening an already-tuned value. The three existing 0.25
special cases (D-133, D-231, D-233) are all unchanged, and continue to win over this generic rule wherever
they apply, since they are each checked first.

0.3 is a considered starting point (explicit user sign-off on the value, not yet device-tuned beyond that),
the same status every other threshold constant in this file already carries - easy to retune later, a
single constant.

---

## 44. Cross-Word Fusion Across a Spurious Space (D-391) [Cross-Word Fusion]

D-391: A-06 (§7) only ever repairs a spurious space evidenced by a real T-05 letter-ambiguous tap, and only
ever by prepending one inferred letter to the *following* word - the *preceding* word is never itself
examined, and the two never genuinely merge into one committed word. Real motivating example, discussed
directly with the user before design: typing `"Ar eitstag"` - neither `"Ar"` (itself a real, if obscure,
German word - a unit of area) nor `"eitstag"` (nonsense on its own) is a sensible reading, but inserting
`"b"` between them spells the everyday compound `"Arbeitstag"`. Because the evidence this needs (the second
word already committed) only exists *after* that commit, a suggestion-bar chip is not a realistic UI for
it - by the time enough evidence exists, chip-and-tap is already too late, unlike A-05's own chip mode
(C-21), which still has a genuinely composing token to offer a chip for. The mechanism is therefore always
either silent or nothing at all, never a suggestion.

**Trigger and candidate search.** At the ordinary commit of a token, `TokenRepair.tryFuseAcrossSpace()` tries
every letter physically sitting in the bottom letter row *on the active layout* (D-397's `RowGeometry`, not a
fixed character list - the same shared row model D-397 built for the touch-drift cap) as a connector between
the *immediately preceding already-committed word* and the current token, testing whether the fused result
resolves to a real dictionary or learned word (through the same diacritic-aware lookup A-05's own halves
use); the most frequent match wins. Both tokens must consist of letters only. Deliberately broader than A-06
in every respect: no raw-tap evidence is required at all (any ordinary space qualifies), every connector
letter is tried rather than one inferred one, and the winning candidate replaces *both* original words with
one fused result rather than only ever correcting the right-hand one.

**The evidence is which of the two tokens are real words, not the fused word's frequency (D-477).** The
first design (D-391) scored the fused candidate by its absolute frequency alone. Measured on the real German
dictionary that signal barely discriminates - the fused words of realistic errors have a median frequency of
about 22 whichever class they fall in, and `Nachbarn` (418) or `Arbeitstag` scored below the thresholds - while
a different fact does: how many of the two tokens are recognised words (`FusionClass`). Two unrecognised
fragments that jointly spell a word are essentially never a coincidence (2 in 6.25 M candidate pairs); exactly
one unrecognised fragment coincides about once in 100,000; two real words coincide in 0.1-0.2 % of *real*
phrases (`der er`, `den er`, `sei er` -> `seiner`). `tryFuseAcrossSpace()` therefore returns the raw
evidence (fused word and frequency, the class, whether either token is a single letter, the two tokens' own
frequencies, whether the pair is an attested bigram) and `AutoMergeAggressiveness.rejection()` decides per
level:

- **Cautious** - both tokens unrecognised; fused frequency at least 30 (1,000 for a single-letter token).
  About 18 % of realistic errors recovered (weighted by how often each word is typed), no false merge in any
  measured set.
- **Medium** - at least one token unrecognised; the same floors. About 64 % recovered, roughly one coincidence
  per 100,000 candidate pairs.
- **Aggressive** - additionally two real words, but only when the fused word is at least as frequent as the
  *rarer* of the two and the pair is not already an attested bigram (this refuses `der er`); floors 10 (300
  for a single letter). About 86 % recovered, a few more coincidences accepted.

The floors are a junk-row guard (they exclude generated low-frequency rows such as `derbster`), not a score -
frequency is deliberately a *degressive* contribution: strongest at Cautious, weakest at Aggressive. A
single-letter token (`"au h"` -> `"auch"`) coincides with some word about a hundred times as often as a longer
one and is 32 % of the real error weight, so it carries its own higher floor per level; a very frequent fused
word such as `auch` clears it easily. All figures come from `FusionEvaluationTest`, which measures recall
against the real dictionary and pins the levels' shape (no level fuses a real attested phrase or a random pair
of common words).

**A dedicated setting (C-25), not C-21 or C-22.** Discussed directly and agreed: this is *not* folded into
A-05's own C-21 (Automatic/Chip only/Off - the "Chip only" tier makes no sense here, see above) nor into
C-22's ordinary autocorrect aggressiveness, even though both are graduated-confidence mechanisms of the same
general shape - this mechanism's risk profile is genuinely different (it reaches backward into already-
committed, finished text, not the still-composing current token), so it gets its own axis, placed directly
beneath C-21 in the settings screen. Shaped like C-22 (Off/Cautious/Medium/Aggressive, a `LabeledSeekBarPreference`
slider), but **defaults to Off** - deliberately the opposite fail-safe direction from C-22's own fail-open
default, since this is a brand-new, undevice-tested mechanism silently rewriting text the user has already
finished typing, unlike the already-mature ordinary autocorrect toggle.

**Learning reversal is symmetric and derived from the same validity check that gates the fusion itself.**
When the fusion applies, each of the two original words is independently checked against the dictionary: a
fragment that resolves as a real word (like `"Ar"`) is left completely untouched, exactly as if it had never
been consumed by the fusion at all; a fragment that does *not* resolve (nonsense, e.g. `"eitstag"`, or - the
case this was actually designed to close - a nonsense fragment that had nonetheless accumulated real
pending/learned progress through a habitual, identically-repeated typo) has that progress reversed. The
already-committed preceding word's own learning happened at its own, separate, earlier commit - reaching
back to reverse it reuses A-11's existing `recentLearnRecords` mechanism (the same reach-back buffer A-11
already uses to un-teach a recently-learned word on a plain Backspace return) rather than inventing new
bookkeeping.

**Full A-07 undo**, exactly like an A-05 split: a Backspace immediately after a fusion restores the original
two-word text (with its original space) and reverses the fused word's own learning; if the fusion had
un-learned a fragment, that fragment is re-taught via `learnWordStrong()` on undo - the same authoritative,
threshold-bypassing treatment D-13 already gives a rejected split's rejoined word, since a deliberate
Backspace right after a fusion is exactly the same kind of "the user just confirmed this is right" signal.

**Shared infrastructure with D-397 (§43).** `KeyboardProximity`'s per-layout adjacency and this mechanism's
own connector-letter search both need "which letters sit in which row for the active layout" - both now
read from the one shared `RowGeometry`, rather than each maintaining its own copy. As a side effect, A-05's
own long-standing `OVER_SPACE_LETTERS` (a hardcoded QWERTZ-only six-letter set, silently wrong for AZERTY/
Greek/Cyrillic layouts, and missing `y`/`z` even for QWERTZ/QWERTY themselves) was replaced by the same
layout-derived row at the same time, rather than leaving that inconsistency to be fixed in a later,
separate pass - the user's own explicit call, made once it became clear the fix would otherwise touch the
same code twice.

**D-477 addendum - two defects found the first time this was actually exercised on a device.** (1) The
fusion is no longer gated on A-03's "this context is foreign" verdict (`dictChoice.suppressAutocorrect`).
That verdict is computed from a context containing the very token suspected of being a typo - on the real
bundled profiles the two-word context `"Na hbarn"` classifies as Tagalog and is flagged foreign - and a
fusion is validated against the *active* dictionary anyway (the fused word has to exist there), which already
contradicts "this text is foreign". The other vetoes stay: the token being a known word in another language,
the autocorrect toggle, and a just-confirmed A-07 revert. (2) `applyFusion()`'s pre-deletion document check
compared the text before the caret against `"$previousWord "` while the current token was still composing -
so the last `previousWord.length + 1` characters were the *tail of the composing token* and the check could
never match, silently abandoning every fusion. It now verifies the whole span
(`TokenRepair.fusionSpan(previousWord, typed)` = `"$previousWord $typed"`). A `finalizeAndCommit: fusion
candidate ...` diagnostic line (previous word, token, fused word, frequency, class, level, verdict and
reason, A-03 verdict) and an `applyFusion: abandoned ...` line make the outcome visible in the in-app log.

---

## 45. A Literally-Typed Umlaut Breaks an Autocorrect Tie in Its Own Favour (D-356) [Umlaut Breaks the Correction Tie]

D-356: finally got a concrete, real example after being open since §277 with no repro to design against.
Typing `"gedrücjz"` (intending `"gedrückt"`, a genuine `ü` actually typed, not a lazy `u`) was silently
autocorrected to `"gedruckt"` instead - both `"gedruckt"` ("printed") and `"gedrückt"` ("pressed") were
correctly offered as chips, but the wrong one was the one silently applied.

**Root cause.** `DictionarySuggestionProvider.correctionCost()` folds *both* the typed token and every
candidate (umlaut/ß -> ASCII) before computing edit distance (D-12/D-28's own established mechanism, needed
so a diacritic-free typing like `"grun"` still finds `"grün"` at zero cost). Folding both sides means a
candidate that keeps the umlaut (`"gedrückt"`) and one that discards it (`"gedruckt"`) become
edit-cost-*identical* - the fact that the token actually contained a real `ü`, not a plain `u`, is folded
away before it can ever influence the comparison. With costs tied, the ranking fell through to raw
dictionary frequency alone, and the unrelated, more common word won.

**Fix - a literal-spelling tie-break, not a change to the primary cost model.** A new
`DictionarySuggestionProvider.literalDistance()` computes the *unfolded* weighted edit distance between what
was actually typed and each candidate's own real spelling (no folding on either side) - deliberately a
whole-string comparison, not a per-character positional check, so `ß`'s own two-character fold (`"ss"`) is
handled by the edit distance's ordinary insert/delete step, with no special case needed. `CandidateCost`
gained this as `literalCost`, consulted as a second sort key - `compareBy({ cost }, { literalCost }, { -score
})` - strictly *between* the existing folded cost and frequency, never replacing either. Because it is
compared only after the primary (folded) cost, it can never change which candidates qualify or let a
candidate with a genuinely lower folded cost lose to one with a higher folded cost but a "better" literal
spelling - it only ever reorders candidates that already tie exactly, which is precisely (and only) the
shape of the reported bug. This makes it structurally incapable of reopening any of `CorrectionConfidence`'s
own calibrated regression cases (Ohren/Ihren, ddr/der, due/die, ...) - none of those tie on cost with a
rival candidate in the first place.

**A deeper alternative was discussed and deliberately declined.** The user's own first instinct: bake a real
keyboard-reachability cost into the *primary* cost model itself - a character only reachable via long-press/
AltGr on the active layout would carry a cost surcharge there, reflecting that producing it took genuine
extra effort and is therefore stronger evidence of intent than a bare frequency comparison. Confirmed
plausible in principle, but declined for now: it would need an entirely new, currently-nonexistent per-
layout/per-language character-reachability cost table, and it would touch the same primary cost computation
`CorrectionConfidence`/`AutocorrectAggressiveness` already calibrated against a real regression corpus -
risking reopening one of those confirmed-good/confirmed-bad cases for a benefit that remains, so far, purely
hypothetical (no confirmed case exists where the tie-break above is actually insufficient). Recorded as a
Reserve Idea (`AdaptKey-Progress.md`) rather than implemented - revisit only if a future concrete report
shows a diacritic-preserving candidate losing *outright* (not merely tied) to a diacritic-discarding rival at
a genuinely different folded cost, a case the tie-break cannot reach by construction.

---

## 46. Automatic Capitalisation Requires Genuine Unambiguity (D-461) [Auto-Caps Only When Unambiguous]

D-461: §6's rules 3 (pure noun) and 4 (proper noun) used to be two independent branches, with the
proper-noun check ranked *above* the pure-noun one. That ordering meant a `PROPER_NOUN` tag overrode an
otherwise correctly-detected ambiguity outright, which silently defeated D-368's own retagging work: `"Weg"`
was given `NOUN,VERB` precisely so that `"weg sein"` would stop being capitalised, a later corpus pass added
`PROPER_NOUN` to the same row, and the force-capitalisation came back unnoticed. `"wir waren"` committed as
`"wir Waren"` for the same reason. The corpus hands a proper-noun tag to almost any word that ever appeared
as a surname or a place name, so this was not a rare edge case - 159 German rows, including everyday ones
(`Arbeit`, `Rolle`, `Bau`, `Band`, `Park`, `Liebe`, `Recht`, `Alter`).

**The rule now, stated once:** a word is automatically capitalised exactly when it has **no reading at all
beyond noun and/or proper noun**. Anything else - a verb reading, an adjective reading, a preposition
reading - makes it ambiguous, and an ambiguous word is never auto-capitalised; both spellings are offered
as their own chips instead (S-11). This is the user's own formulation: automatic capitalisation is for
cases with genuinely no doubt, because a wrongly forced capital on a word the user deliberately typed
lower-case is worse than one chip tap - it is the kind of error that makes people switch autocorrect off
entirely.

Implemented as a single `CapitalisationEngine.isNounOnly(pos)` predicate replacing the former separate
`isProper`/`isPureNoun` branches. An empty tag set (an unknown word) is deliberately false - nothing is
known about it, so nothing may force a capital.

D-500/C-28: this entire rule sits behind the Auto-Capitalisation Switch - with the switch off, the
noun-only force-capitalisation (like the rule-6 LLM lift and the D-457 acronym canonical restore) does
not fire at the ordinary commit, and what the user typed is what commits. See the switch's own section
above for the exact boundary (editor mandates, chips, split/merge, autocorrect all stay).

**Rule 1 is unaffected and still wins outright:** an explicitly typed capital is never lowercased, so
`"Weg"` typed with a capital stays capitalised. Editor-mandated capitalisation (`CAP_WORDS`/`CAP_CHARACTERS`)
also still ranks above this. A-05's own split gate (`contains(NOUN)`) and `CorrectionConfidence`'s
`isNounLike` (`NOUN || PROPER_NOUN`) read different questions and were not touched.

**B-02 is deliberately *not* widened.** The hyphen branch still tests the proper-noun exception
specifically (`isProper && isNounOnly`), never `isNounOnly` on its own: B-02's default after a hyphen is
lower-case for an ordinary noun too, so using the general rule there would capitalise the second half of
any plain compound (`"Haus-tür"` → `"Haus-Tür"`).

**S-11's own gate was corrected in lockstep.** `isAmbiguousCasing` previously excluded `isProper` outright,
on the reasoning that a place name which also happens to be a common noun must always force upper-case -
the same premise this section removes. Without that correction the newly-freed words would have lost their
automatic capital *and* gained no chips.

### Per-language data consequence

`CapitalisationEngine` is shared across every language, and the languages disagree about which readings
justify a capital. German writes no adjective capitalised; English capitalises nationality adjectives. The
engine rule stays language-neutral and the exception is expressed in each language's own dictionary, exactly
as D-441 already established for common nouns:

- German is the only language whose every `PROPER_NOUN` row also carries `NOUN`, so nothing there depends on
  the removed branch. 57 genuine proper nouns (`Ben`, `Nova`, `Terra`, `Ella`, `Papa`, ...) carried a
  spurious `OTHER` tag from corpus noise and had it removed, so the new rule still capitalises them.
- English needed five rows corrected the other way (`German`, `Jewish`, `Mussolini`, `Lindy`, `Frenchy`):
  their `ADJECTIVE` tag is either outright wrong or, for `German`/`Jewish`, linguistically right but
  irrelevant to English capitalisation, so it is dropped to let the rule reach the correct outcome.
- Every other language keeps bare `PROPER_NOUN` rows (English 29,458, Greek 29,963, French 24,854), which
  `isNounOnly` covers unchanged - removing the proper-noun branch entirely, as first considered, would have
  disabled proper-noun capitalisation everywhere but German.

A surname that is genuinely also an ordinary word (`Ehrlich`, `Rau`, `Kühn`, `Jung`, `Kluge`, `Wunderlich`,
`Treuen`, `Frechen`) is deliberately left ambiguous rather than "fixed" in either direction - that is the
intended outcome of this rule, not a gap. W-04 then learns the user's own preferred casing from real use.

---

## 47. Prefix Lookup Is Index-Backed (D-465) [Prefix Lookup Indexed]

D-465: the suggestion pipeline's own hottest query - "every word starting with this prefix, most frequent
first" (`SqliteDictionaryStore.queryByPrefix`, behind `unigramsByPrefix`) - was written as
`WHERE wkey LIKE 'prefix%'` and was therefore executing a **full scan of the entire lexicon on every
keystroke**. SQLite's `LIKE` is case-insensitive by default, the table's own `PRIMARY KEY` index on `wkey`
uses `BINARY` collation, and SQLite's well-known LIKE-to-range optimisation only applies when those agree -
so the planner fell back to `SCAN words`. Confirmed with `EXPLAIN QUERY PLAN`, not inferred.

This is per keystroke and then multiplied: S-09's own escalations (D-328's neighbour-prefix variants,
D-453's doubled-consonant variants) each issue their own lookup, up to a couple of dozen per pass.

Replaced by a half-open key range (`wkey >= prefix AND wkey < prefix + U+FFFF`), which the existing index
does serve. Measured against the real German dictionary with the identical schema and query: `LIKE` cost the
same ~12 ms for every prefix regardless of how many rows it actually matched (`"denk"`, 71 matches, as
expensive as `"be"`, 6,002); the range form cost 0.04-1.9 ms - between 5.6x and 1045x less, and now
proportional to what the prefix genuinely matches rather than to the dictionary's total size.

Equivalent by construction, not by luck: `wkey` is always written as `word.lowercase()` (every insert path
goes through one function), so a `BINARY` range over lower-cased keys selects exactly what the
case-insensitive `LIKE` prefix did. Result equality was verified across every tested prefix before the
replacement landed.

**One documented limitation, deliberately accepted** (explicit user decision - "halten wir es einfach"): the
upper bound appends `U+FFFF`, which is exact for every key inside the BMP but would miss a key whose very
next character after the prefix sits above it (an emoji). Dictionary keys are words, so this is theoretical;
the alternative - incrementing the last code point - buys only that case at the cost of real surrogate
handling.

**Why this belongs in the spec rather than only in the code**: it changes what "adding vocabulary" costs. A
dictionary that grows by 64% used to make every keystroke 64% more expensive, because the scan was over the
whole table; now the cost tracks the prefix's own match count. That is the standing constraint any future
decision about importing more words (see `AdaptKey-Progress.md`'s own D-462) has to be weighed against.

---

## 48. Touch-Zone Learning Can Be Frozen (D-474) [Touch-Zone Learning Freezable]

T-03's personal offset model learns from every ordinary tap, and its "confirmed key" is simply the key the
model itself resolved at `ACTION_DOWN` - the learning is unsupervised. Long-term device use showed the cost:
mistaps that land in one key's zone but were meant for its neighbour train that key toward the neighbour, and
the zones eventually bleed far enough into adjacent keys to *cause* further mistaps. The seed (T-04) is
already a good starting point, so for most typing styles further learning may not help at all - it may only
be worthwhile for Both Thumbs, whose seed is flat and unbiased. The existing caps (D-109/D-133/D-231/D-233/
D-397) bound only the learned mean offset; see `AdaptKey-Progress.md`'s backlog item D-475 for why that is
not the whole story and for the candidate root-cause fixes. Since D-712 zones no longer grow or shrink by learning.

**The setting** (`d474_touch_learning`, C-26): a switch in the Calibration category directly below the typing
style entry, default **on** - a keyboard called AdaptKey does not ship its core feature disabled.
Switched off, `AdaptKeyboardView` simply does not call `OffsetModel.record()` at `ACTION_DOWN`:

- **Nothing is discarded.** The model keeps the seed plus everything learned so far and key resolution
  (T-01/T-03) uses it exactly as before; the touch-zone overview (§17, T-06) still renders it.
- Choosing a typing style (D-68) still re-seeds, and "Reset calibration" (D-237) still resets to the current
  style's seed - both are independent of this switch. Freezing an already-bled state keeps it bled, so the
  recommended way to test the seed alone is Reset calibration first, then switch learning off.
- **A-07's undo of a raw-coordinate correction (D-140)** reverses one recorded sample through
  `OffsetModel.unrecord()`. A tap that was never recorded (learning off, or a T-05-ambiguous tap) carries no
  `LearnedTap`, so there is nothing to take back. Switching the setting mid-word is safe in both directions.

---

## 49. Settings Screens: Launcher Label, Toolbar With Back, Calibration Exit (D-483/D-484/D-485) [Einstellungs-Bedienbarkeit]

**Launcher label (D-483).** The launcher entry is `SettingsActivity`; its manifest label is the plain app
name (`@string/app_name`, "AdaptKey"). It used to be the settings screen's own translated title ("AdaptKey
Settings"), which a Ukrainian tester found truncated in the app drawer ("Налаштуван…") and easy to mistake for
the system Settings - the problem applies to every language, since the title is translated into all of them.
The screen's own title (`settings_title`) is unchanged and is set in code.

**Toolbar with a back arrow (D-484).** The app theme has no action bar, so no settings screen had a title or a
way back other than the system gesture. Every settings screen - the root `SettingsActivity` and its nine
sub-screens - now extends `SettingsScreenActivity`, which wraps the screen's layout in a `MaterialToolbar` and
registers it as the support action bar: the activity title is shown, and sub-screens get an up arrow (AppCompat's
own localised "Navigate up" description; the system back behaviour is used, so it behaves exactly like the back
gesture). The settings root shows the title only - back there leaves the app. The toolbar owns the top
status-bar/cutout inset; the sub-screens' own edge-to-edge handling (D-80/D-151/D-188) keeps only its bottom
(navigation bar/gesture) part, otherwise the gap would appear twice.

**Calibration exit (D-485).** See K-01: "OK" (`android.R.string.ok`, system-localised) only closes the screen. In the
setup wizard (§58) its banner takes that place; moving on applies the both-thumbs default (D-73) only if no style has
been chosen yet, so an existing style and its learned touch zones are never replaced.

---

## 50. Room Below the Keyboard (D-486) [Space Below the Keyboard]

Android 15 draws the input view edge-to-edge, so the service pads it up by the bottom system-bar/gesture inset
(D-136, D-260). The original rule - `max(navigation-bar inset, system-gesture inset)`, of which up to a quarter
key height is handed to the space key as an invisible touch strip (D-260) - assumed that a phone without a
gesture bar reports a gesture inset no larger than its navigation bar. A phone (seen on a Chinese ROM, without
gesture navigation) that reports one anyway made the keyboard sit a gesture-bar-height too high for nothing.

**The setting** (`d486_bottom_inset_mode`, last entry of the Layout category): a plain
`ListPreference` like the mini-LLM threshold (c06) - an inline `DropDownPreference` was tried first (§509) and
rejected by the user on the device - listing "none" first and running from least to most room, stored as `none` /
`nav_bar_only` / `auto` (default **auto**). Its row shows the description plus the current choice (D-419). The
`BottomInsetMode` enum is declared in the same order:

- **None** - nothing is kept free; the keyboard extends to the very bottom edge.
- **Navigation bar** - only the reported navigation-bar inset is kept free, never the gesture-recognition
  strip; D-260's space-key touch extension is then off.
- **Automatic** - the pre-D-486 behaviour (whole `max(bar, gesture)`, strip beyond the bar reclaimable by D-260),
  with one exception: when the phone explicitly reports **three-button navigation** (`Settings.Secure`
  `navigation_mode` = 0) there is no gesture bar, so it behaves like *Navigation bar*. Two-button navigation
  still has a swipe-up home pill and keeps the strip. A phone whose own full-screen gestures are on (Xiaomi's
  `force_fsg_nav_bar`) counts as gestural whatever `navigation_mode` says, and an unreadable mode is treated
  like a gesture phone - so a gesture phone never loses its reserved strip through this automatism.

The decision is the pure `BottomInsetPolicy.resolve`, shared by the insets listener and the D-161/D-250
recheck so the two cannot disagree; changing the setting re-applies the padding immediately on the window's
current insets. Every time the reported values change, one `insets: ...` line goes to the diagnostic log (SDK,
manufacturer, navigation-bar/gesture/mandatory-gesture/tappable-element bottom insets, the navigation-mode
values, the chosen mode and the resulting padding), so a phone whose insets do not match what is on screen can
be understood from a shared log.

---

## 51. Dark Theme Follows the System (D-501) [Dark Theme Follows the System]

The keyboard's colours follow the system's dark mode: when the system renders dark, every keyboard
surface renders dark, and there is deliberately no setting of any kind to override that (the
original three-way System/Light/Dark switch request was simplified away before any code - nobody
wants dark keys on a light system or vice versa, so the system's own choice is the only mode that
needs to exist). The settings screens already followed the system through their
`Theme.Material3.DayNight` base; this section closes the same behaviour for the self-drawn surfaces
(`AdaptKeyboardView`, the suggestion bar and its chips, the extra row, the emoji panel, the
long-press popups, the D-24 touch-model overlay), which resolve every colour from `R.color.*`
resources at view-construction time.

**Mechanics.** The palette is carried entirely by the `values-night/` resource qualifier:
`values-night/colors.xml` overrides the existing colour names (never new names), so no call site
changed for the palette itself. Tokens whose value is deliberately identical in both modes stay
absent from the night file so there is no second place to keep in sync: the pale-blue press flash
(`key_background_pressed`), the white-on-red trash pair, D-247's fixed-green forget pair, and the
launcher icon's brand background. D-337's Caps-Lock border remains visibly distinct from the press
flash in dark mode as well (#4285F4 against #A6C8FF). The D-24 overlay's colours are resources
(`touch_model_fill`/`touch_model_stroke`/`touch_model_dot`, formerly the view's only three
hardcoded literals) and adapt like everything else. The user-configurable C-04/S-05 highlight
colour stays theme-independent user data (D-247's rule, deliberately not night-aware), and emoji
glyphs are coloured images regardless of mode.

**Gesture-area contrast (D-136 reworked).** The navigation-bar appearance flag that D-136
introduced unconditionally (dark controls on the then always-light keyboard) now derives from the
configuration the input view is being created with: dark-on-light in day mode, light-on-dark at
night. A mid-session system flip needs no extra machinery - the framework `InputMethodService`
recreates the input view on the configuration change, which re-resolves every colour and this flag
through the recreated views.

---

## 52. Amber Marks the LLM-Origin Chips (D-648) [Amber = LLM-Herkunft]

The letters of a suggestion that the mini-LLM changed are amber ("Teufel" → "Teufel**s**"); a shortened or completely different
word is amber as a whole. A form the bar would have shown anyway stays uncoloured, so the user can tell which suggestions come
from their own dictionaries and learnt words alone.

**Mechanics.** `Suggestion` itself stays origin-free (the D-624 design decision). The service keeps, for the words in the bar,
the changed form and the word it replaces; `prediction/Tier3OriginMarking` marks the matching `SuggestionController.DisplayItem`s
(`fromLlm`, `llmDiffStart`) and `SuggestionBarView` tints them. Only Kind.NORMAL is ever marked, so the special chips can never
take the tint. An amber chip is an ordinary chip otherwise: same tap, same drag zones, same learning.

**Colour.** A new semantic bar token `barTier3Text` (`suggestion_tier3_text`): #B8860B (dark gold)
in light mode, #D4A017 in night mode, resolved by the original skin and inherited by the Gboard
skin like every semantic bar colour. Deliberately NOT a reuse of the loading chip's Material Amber
700 (#F57C00/#FFB74D), which is the bar's "in progress" class: the amber drops the red channel
245 -> 184 (hue ~45° vs ~30°) and reads as gold rather than orange, and the two semantics never
share a bar moment - the loading ticker only ever fills an otherwise empty bar, amber chips exist
only once real content landed. The full bar colour inventory: blue (verbatim), green
(learned/confirm-done), orange (loading), red (blacklist/caps confirmations), violet (feature tip),
amber (LLM origin), ordinary text for everything the dictionaries own.

---

## 53. The Mini-LLM Chooses the Case (D-694) [LLM Integration]

The mini-LLM never writes a word. It is asked which form of a few probe words fits best after the text ("Mann", "Mannes",
"Männer", ... and "neu", "neue", ...); from the best form follows the grammatical function of the next word, and the
dictionary's word families (D-688) supply the form of any other word for it. The probe words are language data
(`LanguageRules.caseProbe`); a language without them, or a dictionary without word families, works as if there were no mini-LLM.
That is every language but German and the six with many cases below; in ten others the bar got worse with it as in German (D-697).

- **Polish, Czech, Slovak, Croatian, Serbian** (D-698, `CaseProbe.keepsOtherForms`) **and Slovenian** (D-704): with many cases the model errs too often to offer one form
  only. While a noun is typed, the form that fits is placed before the offered one, which stays behind it, and only if it is clearly
  better. Predictions, adjectives and learned contexts are left out. The question is longer than the German one. A phone that is too
  slow for it stops asking it after five late answers in a row; the other tasks go on.

- **What the article excludes** is dropped first ("des" allows only the genitive singular). Adjectives between article and word
  are skipped. If the article excludes every form of a noun, the noun stays as it is.
- **Which words change:** nouns, and adjectives that already have an ending. "gut" stays, since it may be an adverb; "schöner"
  stays, since it may be a comparative. Verbs and names stay.
- **Learned nouns the word families do not know** (tagged as noun, not as proper noun) get their forms derived from known nouns (`WordFamilies`): from the
  last part of a compound ("Testpaket" like "Paket", if "Test" is a word too) or from an ending that nearly always behaves the same
  ("-ung"). If two readings lead to different forms, or none is found ("Blorx"), the word stays as it is. The mini-LLM has no part in
  this, and nothing is stored: a better dictionary replaces the derivation by itself.
- **One suggestion per word family**, in the right form and in the best place of the family. Acronyms are the exception: the offered form
  stays, and the right one follows it ("für llm" offers "LLM", then "LLMs").
- **Singular beside plural** (D-721): while a noun is typed, a suggested form in the other number stays behind the right one if the
  article allows it and the right one leads by less than 2 ("die Zah" offers "Zahlen" and "Zahl"). After "die" the probe words "Mann",
  "Kind" and "Kunde" fit in the plural only, which shifts the result toward the plural by up to 1.55. If the answer comes from the user's
  own texts, the lead has to be eight nouns; a form written there before comes first, but does not drop the other one either.
  Predictions still take one place per word family.
- **When it is asked:** once at every word end, except at a sentence start. The bar stands at once; the words change in their
  places when the answer arrives. The same answer serves the completions of the next word. Whoever taps into a word triggers one
  question about the text before it as soon as the caret has rested for a moment; typing on in the word keeps it. While a finger
  drags the caret nothing is asked, and lifting it from the space-bar gesture counts as resting.
- **The user's own texts come first** (`CasusEngine.learnedAnswer`). The learned word sequences already contain the case: whoever has
  written several different nouns after "mit" has written them in the dative. If at least three nouns after the same two words, or
  else after the same last word, agree on one form of every probe word (90 %, and three more than for the next best form), the
  mini-LLM is not asked. Every noun counts once, so "in den Urlaub" alone is no rule. If at least eight different words, but no noun,
  have followed there ("ich bin"), it is not asked either, and nouns stay as they are.
- **The form written before wins:** if the user has written exactly one form of a noun after the same two words, that form is
  offered, whatever the mini-LLM prefers ("in den Bergen"). Forms the article excludes never count.
- **Amber marks only the mini-LLM's changes.** A form that comes from the user's own texts has the normal colour.
- **The LLM button's letters are amber too,** a darker amber where the button is light. Its background shows on and off as with the
  other buttons.
- **A short amber line in the space bar** shows that the mini-LLM really works in this field: not in password fields, in battery-saver
  mode, for a language it does not know, or after it has paused. It gives way to the dictionary update marker, which is blue, so that
  amber stands for the mini-LLM only.
- **The settings page of the mini-LLM shows statistics of the last 7 days** (`LlmStatistics`): how many suggested words the mini-LLM changed, how many of
  the tapped ones, how many word forms were known from the user's own texts, how many of the
  corrections autocorrect wanted to make at the end of a word it prevented, and the estimated battery use per day. A word counts once
  as long as it stays in the bar. The battery use is computing time (measured) times 1900 mA (measured roughly on a Pixel 9a), so other
  phones may differ; loading the model is not included. Only numbers per day are stored. The word sequences are those the
  next-word prediction has always learned, so deleting them there deletes them here.
- **Adjectives** cost a second question, asked only if one is among the suggestions.
- **Typed letters are never taken back,** but the vowel may change ("Hau" offers "Häuser" after "drei").
- **No silent changes:** the mini-LLM never changes committed text and never makes up a correction of its own.
- **A brake for autocorrect** (D-695, `AutocorrectBrake`): before a word the dictionary does not know is corrected, the mini-LLM compares it
  with the correction in the sentence. Unless the correction is clearly better, the typed word stays, is not split either, and the bar
  no longer announces a correction. It is asked in the background once the letters are no longer the beginning of a known word, or after
  a short pause. A word boundary never waits: without an answer the correction is made as before. Restored umlauts are exempt.
- **Equally close corrections** (D-698, `Correction.alternatives`): if up to two other words are exactly as close to the typed one and as
  trustworthy, they are scored with the same question. One of them replaces the most frequent one if it is clearly better, and the bar
  announces it with amber letters. German, English, Spanish, French, Portuguese, Romanian, Russian, Greek, Polish, Indonesian
  (`LanguageRules.llmChoosesCorrection`). The brake decides first and as before.
- **Foreign near-miss words** (D-687, A-01): the brake also works for them, but the correction needs a lead of 6 if only its frequency
  speaks for it, and of 2 after a slip with a double consonant or a tap near the border. If nothing speaks for a slip ("word" or "wird"), the
  mini-LLM may bring the correction about with a lead of 8. The bar then announces it with amber letters. Without an answer the word stays.
- **Swapped letters** (D-698, without the mini-LLM): two neighbouring letters that changed places count as one slip with the cost of a
  missing letter, in autocorrect and in the bar ("nahc" gives "nach"), also at the start of a word ("ide" gives "die"). A slip to a
  neighbouring key still counts as closer, and a known word is never corrected this way.
- **Letters that sound alike** (D-724, `LanguageRules.soundAlikeLetters`, without the mini-LLM): writing c for k or k for c in an unknown
  word counts as little as a neighbouring key, in autocorrect and in the bar, also at the start of a word: "Fiscus" gives "Fiskus",
  "Cabel" gives "Kabel". Against a neighbouring key the more frequent word wins ("Cragen" gives "Fragen"), and the mini-LLM may choose
  the other one. A known word is never corrected this way, and the protection of foreign words (D-687) is not loosened by it. Each
  language books its own pairs: c/k in German, English, Dutch, Danish, Norwegian and Swedish.
- **Other languages** (D-697): glide typing and the brake need no word forms, but the model knows the languages differently well. Each
  language has its own measured limits (`LanguageRules.llmGlideLead`, `llmBrakeLead`); null switches the task off. Glide typing: German,
  English, Greek, French, Italian, Portuguese, Spanish, Romanian, Indonesian. The brake: all languages except Estonian, Uzbek, Tagalog,
  Swahili, and Malay and Bosnian, which could not be measured. The amber line in the space bar shows if at least one task is available.
- **Limits:** an answer after 600 ms is dropped, after a jump into a word 1.5 s. After five late answers in a row the mini-LLM
  pauses until the keyboard restarts, and the model screen says so.
- **Memory:** the model is loaded when typing starts (0.5 s) and given back after five minutes without a question or when the
  system runs short.
- **Never** in password fields and in battery-saver mode. In incognito fields it works, since it only
  reads and learns nothing, but the user's own texts are not used there.

**Export.** The families leave the device in two shapes: the backup carries every learned word's
lemma link as an optional field (older backups decode lemma-free; an import fills only EMPTY local
links - a manual editor link is never overwritten), and the Learned Words editor exports the full
inventory as a stock-dictionary TSV in the exact `dict.tsv` grammar (word/frequency/POS/lemma, the
lemma column omitted where no link exists), ready for stock ingestion.

---

## 54. Keyboard Height Presets (D-681) [Keyboard Height Presets]

The keyboard's overall height is adjustable in three discrete presets - **Compact / Normal / Tall =
85 % / 100 % / 115 %** of the base row height - the gap-analysis Tier-2 parity row, deliberately
landed as the slim variant B: no continuous slider, and no scaling of the absolute-dp seams. The
feature's motivation is deliberately NOT typing accuracy: taller keys widen nothing, and the T-03
touch-zone learning already adapts each user's vertical bias - what the setting actually trades is
screen space (a compact keyboard leaves more of the app's content visible, the dominant real-world
use), one-handed thumb reach, landscape/large-screen proportions and accessibility for users whose
aim *noise* (tremor, very large fingers - unlike learned bias, something no touch model can absorb)
benefits from bigger vertical targets.

**The setting** (`d681_keyboard_height`, directly above the D-055 spacing sliders in the Layout
category): a plain `ListPreference` (the d486/d507/d555 precedent) whose row shows the current
choice (D-419), stored as `compact` / `normal` / `tall` (default **normal** = today's size). Only
the preset key is stored - the px derive at runtime (the D-301 lesson). The range is bounded by two
concrete constraints, not taste: at 85 % the extra row's fixed 44 dp (D-554) still fits inside a
letter row (54 × 0.85 ≈ 45.9 dp - at 80 % the reveal row would be taller than the rows it opens
over), and at 115 % the fixed-dp popup/hysteresis quirks stay cosmetically tolerable.

**Mechanics.** `AdaptKeyboardView`'s `rowHeightPx` becomes `dp(BASE_ROW_HEIGHT_DP) ×
preset.multiplier` - a pure geometry change everything downstream follows for free: `onMeasure`, the
laid-out key rects, the T-03 seeds (they rebuild from the rects at runtime, D-656), the T-06
visualisation, D-260's rowHeightPx-fraction space extension and `glideKeyGeometry`'s live-rect
centres (the service's cached `glideLayout` snapshot is taken per stroke session, so a height change
flows into the next stroke by construction). The same multiplier applies in both orientations; on a
wide keyboard the preset is the upper limit, as the rows also depend on the height of the screen (D-716).

**Deliberately untouched - the defining slim-scope cut.** The touch model needs nothing: T-03's
zones and caps are fractions of the key's own size (the D-235 principle; the D-109/D-133/D-231/D-233
factors), so a height change rescales every zone implicitly - no re-seed, no recalibration prompt,
no data migration. The absolute-dp seams stay absolute: D-614's hysteresis, the D-510 popup cells,
the extra row's fixed 44 dp, D-508's calibration thresholds (timing + finger travel - user ability,
not geometry), the D-055 spacing sliders and the inter-row gap. The shelved expansion path (a
clamped 80-120 % slider, a `KeyboardScale`-style geometry factory that every absolute-dp consumer
reads from, per-orientation multipliers) re-opens by a genuine user request or one-handed mode
entering planning - not before.

---

## 55. Settings Sliders: Accident Undo & Real Snap Steps (D-685) [Slider Undo & Snap Steps]

The settings screens' sliders carry two protections against the accidental change - the
gesture-bar swipe meant for switching apps landing on the slider underneath - and against the
granularity problem that made every declared step meaningless on touch.

**Real snap steps.** In androidx preference 1.2.1 `app:seekBarIncrement` governs only
keyboard/D-Pad input (`setKeyProgressIncrement`); the touch path takes the raw thumb position, so
every declared 10/50/5-step was effectively delta 1. Every plain slider is therefore an
`AdaptSeekBarPreference` that rebinds the library's seekbar listener: the value label shows the
snapped value live while the thumb keeps following the finger, and on release the value lands on
the nearest notch (ties up, clamped into the range - a range tail the increment never reaches
exactly, e.g. 0..25 at delta 10, clamps to the max). Acceptance runs through the ordinary
`callChangeListener` seam - exactly one persist per release, the long-standing convention - and a
veto restores label and thumb to the stored value; a release that snaps back onto the start value
still places the thumb exactly on its notch. The keyboard/D-Pad path keeps the library's own
immediate-persist behaviour, snapped. The `LabeledSeekBarPreference` sliders are inherently coarse
(4-6 named positions) and untouched. The step contents themselves are deliberately unchanged
except one pair: the C-01 backspace/shift surcharge sliders (0-50 %) move from 51 notches at delta
1 to 11 at delta 5 - the comma/period weight family's granularity (device-checked).

**The change history and its two undo paths.** Every slider's user change is recorded into
`SettingsChangeHistory` - a process-scoped, never-persisted map (the backup can never carry it,
§21; surviving process death has no value, an accidental change is seconds old) with BURST
semantics: repeated grabs of the same slider within 30 s collapse into ONE entry whose start is
the persisted value before the burst's first grab, so the undo returns to the starting point of
the whole multi-step action, never an intermediate result (the user's own rule). A "reset to
default" writes a fresh entry; the undo itself consumes and records nothing. Recording rides the
preference instances' change listeners exclusively - the seam every direct SharedPreferences
writer bypasses (the backup import, the D-543 keyboard-side live sync, the calibration screen's
writes), and the two bulk writers that can leave stale entries behind (the backup import and the
calibration screen's profile apply) clear the history outright.

- **The snackbar** (the moment of the accident): when a change persists, an M3 snackbar names the
  row and the new value with its unit ("410 ms" / "100 %" / the labelled slider's own word; only
  the days unit is a translated string) with an Undo action. Because the accidental swipe LEAVES
  the app, the newest unconsumed entry is re-shown on resume while it is under 120 s old - and a
  dismissal deliberately does not consume it, so returning again within the window offers it
  again. While the snackbar is up, the list gains its height as bottom padding and the changed row
  is scrolled above it only when it would actually be covered - the snackbar never overlays the
  row just changed, and the bottom-most slider stays operable; the changed row flashes via the
  deep-link highlight machinery.
- **The long-press menu** (the later case): long-pressing a slider row (the title/summary area;
  the bar keeps its own touches) opens a `PopupMenu` anchored at the row - dropping upward when
  the row sits in the list's lower half - with "Undo: <burst start>" and "Default: <XML default>",
  each offered only when it actually differs from the current value, and the menu never opens
  empty. The defaults come from the screens' own `android:defaultValue` captured into
  `SliderDefaults` at inflation; the `DEF_*` constants in `SettingsStore` are deliberately not
  consulted (the D-301 discipline: the XML stays the single source of truth).

The D-508 input-tempo profile applies through the slider instances from the settings screen (an
applied profile records as a fresh burst entry and is undoable; its snackbar is deliberately
suppressed - the dialog's own toast is the confirmation), while the calibration screen's own apply
stays a direct write and clears the history like the import. Scope is sliders only: switches are
their own undo, and list preferences open dialogs.

---

## 56. Dictation Hand-Off via Enter Long-Press (D-686) [Dictation Hand-Off]

Voice input without breaking the offline promise: the letters pages' enter key carries the
microphone corner glyph (🎙, `MIC_HINT`), and its long-press hands the field to the system's voice
input method - the recognition runs THERE, in the other IME, under that app's own network
permission. AdaptKey itself stays completely offline: no `INTERNET`, no microphone permission, no
recognizer intent or speech API anywhere (grep-pinned; the tree's only `RECORD_AUDIO` mention is
vendored llama.cpp documentation). This is exactly how Gboard's and OpenBoard's mic buttons work -
the pragmatic hand-off that closes the Tier-1 "single most-missed feature when switching" gap at
zero promise cost.

**The glyph is the contract.** The glyph rides the generic drawn-hint slot (the same one the `!?#`
key already uses on a control key), so it renders muted and skin-coloured through the ordinary
corner branch - and the D-636 alt-hints setting gates the rendering draw-only, exactly like every
other long-press glyph: hints hidden, long-press alive. Only the letters bottom row's enter ever
carries the hint, so URL rows, email rows, symbol pages and the calculator - hint-less enters -
can never arm it, by construction. The long-press itself rides the D-401/D-595
feature-gated-candidate pattern (`hasLongPressAction` deliberately stays unaware of feature gates)
with the plain system long-press haptic. The emoji-search capture mode nulls the listener, so its
own ENTER long-press schedules nothing at all (that ENTER is how search is left).

**The hand-off** (`DictationHandoffPolicy`, pure, decided per press from a fresh enabled-IME
snapshot - nothing cached, a voice IME enabled mid-session is found on the very next press):
exactly one enabled voice IME - any subtype with the mode "voice", the stable literal for the
hidden, never-public `SUBTYPE_MODE_VOICE` constant; per-IME dedup so Google Voice Typing's locale
subtypes count once; the ENABLED list only, an installed-but-unticked voice IME is as good as
absent - switches to it directly (`switchInputMethod`, the `InputMethodService` method,
minSdk-safe); two or more open the system picker; zero show the explanatory toast and do nothing
else. `switchToNextInputMethod` is deliberately never used - its order is the system's, not
AdaptKey's. The composing word is finalised only when a hand-off actually happens (the same
`finalizeAndCommit` a language switch runs) - a toast must not commit a word the user is still
typing. The return needs no machinery of its own: the system brings AdaptKey back when the voice
IME finishes, the ordinary field-start paths re-derive everything, and the once-per-install
feature tip arms at the RETURN (the session flag the hand-off set, consumed in the non-restarting
`onStartInputView` - the demonstration is the lesson, the D-620 discipline; the toast case never
arms).

**Scope and gates:** the setting `d686_enter_dictation` (default ON, a D-number-only switch in the
Layout category directly after the D-555 row) hides the glyph and kills the arm; a password field
(the D-650 term) does the same - dictated text would land with an external service, the P-02
promise class; incognito-effective fields deliberately do NOT gate the hand-off (the D-670
reasoning: neither learning nor a personal read - AdaptKey transfers nothing, and the switch is
user-initiated). Device-confirmed shipped as 1.5.61.

---

## 57. Try-It-Out Tab & Settings Shell (D-671) [Try-It-Out Field]

The settings app consists of two tabs. **"Try it out"** is the start tab, **"Set up"** holds the settings
hierarchy with its sub-screens and search; the long sub-screens are divided by headings (D-672), which the search
results name in their path. Logins, contacts and the clipboard history share the sub-screen "Personal Data", and the mini-LLM has
one of its own with its switches, introduction and statistics; the screen for downloading and removing the model lies behind it (D-714).
That screen names the installed model as its file names itself (`GgufInfo`), with its size and the memory it takes: the file size plus 40 %.
The title carries the app icon on the root page and the icon of the list on a sub-screen (D-715). Backup and diagnostics have a data drum,
drawn by `GlyphIconDrawable`; no icon shows a cloud, as nothing ever goes into one. The settings entry in the extra row's menu and every deep link
into a settings screen open "Set up"; the menu entry leaves a sub-screen that is open there as it is.

**The field** is an outlined box that fills the tab and scrolls its text. It brings up the real keyboard with
every current setting: opening the app or switching to the tab focuses it and opens the keyboard, and so does
selecting AdaptKey in the picker. On a phone held sideways, i.e. in landscape below 480 dp of height, it waits for a
tap; a keyboard the user has closed stays closed on return from another app. The field sets
`IME_FLAG_NO_PERSONALIZED_LEARNING`, so it is an ordinary incognito field (P-07): nothing is learned, the
suggestions come from the bundled data, and a tap on the pressed incognito toggle shows the personal ones. One
exception: the extra row is not pinned, so swiping down can be tried - it closes the row, then hides the
keyboard. A manual incognito session pins the row here as everywhere (`IncognitoPolicy.pinsRow`).

**The field type** (D-719) is chosen in a box above the field: normal, single line, number, date, email, URL or password
(`TryItOutFieldType`). Each is declared the way an ordinary app declares it, and Android's own character filter applies, so a
number field takes no `*`, and the comma key gives a full stop there (D-720). Every type but the normal one makes the field one line high. Changing the type empties
the field and opens the keyboard; incognito stays. The app starts with the normal type.

**The card above it** leads through setup (`KeyboardSetup`): enable AdaptKey in the system settings, then select
it in the input-method picker. Until both are done the field cannot be focused. The state is re-read on resume
and on regained window focus, as the picker is only a dialog.

**Switching tabs** keeps scroll positions, text and an open sub-screen. Leaving "Try it out" closes the
keyboard. Back on "Try it out" always leaves the app, never closing a
hidden sub-screen.

**Version and version code** are always at hand: on "Try it out" as a watermark in the field's lower right
corner, which disappears while text reaches it, on "Set up" as a footer, which is hidden while the keyboard is
open.

---

## 58. Setup Wizard (D-672) [Onboarding Wizard]

The wizard leads through three real settings screens: **language** (`LanguagePacksActivity`, pointing to the language of
the phone), **typing** (`CalibrationActivity`, style and speed profile) and **mini-LLM** (`Tier3ModelActivity`). It
replaces the former introduction above the keyboard and the one-time calibration offer. It only guides; nothing depends
on what is chosen.

**The card** on "Try it out" (§57) starts it once AdaptKey is selected: a welcome with the offline promise and
"Set up", or, if the wizard was left in between, the open step and "Next". The cross ends the wizard for good.

**The banner** below the toolbar of each step shows "Step n / 3" with "Next" ("Done" on the last step) and the same
cross. Next opens the following step whether or not anything was chosen; it is blocked while a picked file is being
imported, as the import may still have to ask about it. A download through a bridge (§30) goes on after leaving the
screen. Back only pauses the wizard.

**State** (`OnboardingWizardState`, `OnboardingStore`): finished, or the step shown last. Whoever had finished the former
introduction is not offered the wizard. A finished wizard stays finished when it is opened again through "Setup
assistant", the first row of "Set up", which the settings search finds as well.

**Promoting the mini-LLM** (D-725): whoever finished the setup before the mini-LLM became useful is told about it as long as no model is installed.
In place of "AdaptKey is active", the card on "Try it out" says what the mini-LLM can do for the active language, with "Set up now" for
the model page and a cross. While it is shown, its text is smaller and the box for the field type is hidden, so that the keyboard leaves
room for the field on a small phone. It names only what is true for that language (`LlmAbilities`): proofreading with the 📝 of its button, fitting word forms, the
brake for autocorrect. Languages without any of these (Estonian, Swahili, Uzbek) show no card. A single tip in the suggestion bar,
served by `GestureTipQueue` ahead of the gesture tips, leads to the card; it is the only tip whose tap opens something. The promotion
ends for good with the cross, with an installed model, even if that is removed later, and with the end of the wizard, as that user has
just decided (`LlmPromotion`). The end is not part of a backup. Without a model, the page opened by the proofreading button says that
proofreading needs it.

---

## 59. Foreign Words and the Second Language (D-684) [Multilingual Typing (DE+EN)]

**The setting "Foreign words"** (C-31, key `d684_foreign_words`) says what happens to a word of another installed language:

| Level | Protection from autocorrect and learning (D-106, D-494) | Routing to another dictionary (A-03), automatic switch (C-23) | Chip of a second language |
|---|---|---|---|
| Correct | off | off, among Cyrillic siblings too | off |
| Accept (default) | on | on | off |
| Suggest | on | on | on |

"Correct" is for writing in one language only: a foreign word is corrected and learned like any unknown word, and the slider for the
automatic switch is greyed out. The manual switch (G-01) always works. "Suggest" decides every commit exactly like "Accept".

**The second language** (C-32, key `d684_multilingual_second`) is one of the installed languages. If its pack is removed, the choice rests until
the pack is back. It is no language switch: layout and active language stay.

**The chip** (`SecondLanguageChip`) is one word of the second language in third place, dimmed and with the language's code behind it. It
replaces the last word of a full bar.
- It is the best completion of the letters typed, otherwise, in the deferred search, the best word one neighbouring key away. The latter only if
  neither language knows the typed word and no word of the active language begins with it.
- From four letters on, and only words with a frequency of at least 300 in their own language. The frequencies of the two languages are never
  compared, and the detected language plays no part.
- None if the word already goes to the second language's dictionary, if the bar shows the word anyway, beside a pending correction (a mere
  change of case is none), and in fields without suggestions. In incognito fields only bundled words.

**A tap** inserts the word in its own language's casing. Nothing is learned, neither the word nor a word pair: the chain of previous words ends
as at a sentence start. It does not count towards the automatic switch and has no undo, like every word chip.

**Never:** autocorrect from the second language, one ranking of both dictionaries, word pairs across languages.

---

## 60. Tablet and Landscape Layout (D-716) [Tablet and Landscape Layout]

What counts is the width the keyboard can use, not whether the device is a tablet. Below 600 dp nothing differs from a phone held upright. From
600 dp on the typing style (T-04) and the setting "Split keyboard" (`d716_split_keyboard`, default Automatic) decide on the form:

| Typing style | Automatic | Always | Never |
|---|---|---|---|
| two thumbs, not chosen | split | split | narrow, centred, block at the right |
| one thumb | split | split | narrow at the hand's side |
| index finger | narrow at the hand's side | split | narrow at the hand's side |

- **Narrow:** letters at most 600 dp wide, beside them, 16 dp apart, a number block with columns of 56 dp. Suggestion bar, autofill bar and extra
  row keep to the letters, because the most likely suggestion is the leftmost one. The keys `:` `-` `/` lie beside the bar above the block. They
  write like any other key but learn no touch zone.
- **Split:** halves of at most 300 dp at the edges, all letters of a half equally wide, a space bar in each half, the bar across the whole width. The
  number field lies in the middle, from 1100 dp on at the right half, where a thumb still reaches it. Where each row is split is fixed per layout.
- **Number block and number field** have the rows `123`, `456`, `789` and `. 0 ,` in every language. They replace the number row and are there even
  if it is switched off (C-09), as they cost no height. The digits keep the number row's long press, full stop and comma theirs.
- **Gaps:** a tap between letters and block (14 to 24 dp apart when split) or beside the keyboard writes nothing, and a tap near a letter never
  means a digit or the other way round.
- **Row height:** low enough for keyboard and bar to leave half of the screen to the app, but at least 40 dp (36 dp on pages with five rows) and at
  most the preset (D-681). The extra row is no higher than a row of letters.
- **Number and symbol pages** are unchanged and take the width of letters and block, or at most 790 dp in the middle when split. Emoji and clipboard
  panel take the whole width.
- **Touch zones** are learned per form. What was learned upright counts for the full width, what was learned in landscape before is dropped. The
  seeds are counted from the edge of the letters and leave the block out, so the letters have the same zones on either side.
- **No full-screen mode:** Android's own text field above the keyboard, which hid the app in landscape, no longer appears.

---

## 61. Text Snippets (D-677) [Text Snippets]

The user saves a longer text under a shortcut, such as "adr" for an address, under "Personal data" > "Text snippets". Snippets apply to all
languages, are never cleaned up, and travel with a backup (§21).

- **Shortcut:** 2 to 24 letters, digits or underscores, starting with a letter; case does not matter. One text per shortcut, up to 500 characters,
  several lines allowed. Saving over another snippet asks first.
- **Chip:** while the word being typed is exactly a shortcut, a chip stands in front of all suggestions. It is marked with "✎" and shows at most 16 characters
  of the first line, cut between words where possible; "…" means that more will be inserted than is shown. It is gone
  with the next letter, a space or any punctuation. Nothing is ever inserted without the tap.
- **Tap:** replaces the word with the text exactly as saved. No space is added, as a full stop or a new line often follows, and the last
  word of the text is not taken up again: a space behind it neither corrects nor learns it. Backspace takes it back like an autocorrection (A-07),
  which by default means pressing it twice quickly. Neither the shortcut nor the words of the text are learned, and the next word forms no pair with
  the word before the snippet.
- **The shortcut itself** is kept as typed: no correction, split or merge, no automatic capital, no learning. This holds without the tap as well.
- **Not available** in password, login and web address fields, while an email address is typed, and in incognito fields, where the shortcut is an
  ordinary word.
- The first tap brings a tip that explains how to take it back.

---

## 62. Code Mode (D-729) [Code Mode]

A mode in which the text stays exactly as it is typed, for terminals, commands and code. It is switched on by hand in the menu of the extra
row's mode button (§14, R-01), as no app says reliably that its field takes code (`TYPE_TEXT_FLAG_NO_SUGGESTIONS` is set by Google Keep as well,
D-303). There are two forms:

- **Code mode:** for the current field only, e.g. to put a piece of code into ordinary text. It ends with the field. An app that restarts
  the same field, such as a messenger after sending, does not end it. On a web page it can outlast the change to another field of the page
  (seen on the phone): a start that the app reports as a restart counts as the same field. The user wants it that way.
- **Code mode for this app:** remembered until it is switched off. Every ordinary field of the app then starts with it. "Code mode" or the
  `</>` button in the suggestion bar switches it off in the current field only; the app stays remembered.

**Off while it is on:** autocorrection and every other repair of the text, automatic capitals (including one that comes back after a
capital was deleted), suggestions of any kind and the mini-LLM, automatic spaces, the full stop from a double space, learning of words,
word pairs and rejected words, glide typing, taking up a word the caret moves into, and proofreading. **Unchanged:** the keys and their
long-press popups, a Shift tapped by hand, the clipboard, the cursor control, and the learning of touch zones, which records fingers and not
text.

- **Switching in the middle of a word** leaves the word as it stands, in both directions. After switching off, the word before the caret is
  not taken up again, so a space behind it does not correct it. Otherwise code is ordinary text again: editing inside it can trigger a
  correction, and proofreading reads it.
- **Password, login and web address fields** keep their own behaviour; the two menu lines are left out there. In AdaptKey's own fields the
  line for the app is left out.
- **The remembered apps** are package names only, in one file in `noBackupFilesDir`: neither Android's own backup nor the export (§21)
  contains them. "Personal data" > "Code mode" shows their number and forgets them all. There is no list with names, which would need package
  visibility. In a browser the app is remembered as a whole, not the single website.
- The first time the mode is switched on, a tip explains the way out.

---

## Prerequisite

Android Studio with a configured Android SDK.
