# AdaptKey — Plan: Clipboard History + Pin (D-676)

**Status: IMPLEMENTED in 1.6.53, panel height corrected in 1.6.54 (2026-12-30), M1 to M4 in one round; closed by the user after the device test on 2026-12-30. The design was
agreed with the user in the planning chat (2026-12-21/22, the calls in §2) and revised on 2026-12-30: capture also runs while the keyboard is
closed (§2 call 12), the store lives outside Android's own backup (§2 call 13). `doc/books/AdaptKey-Spec.md`, V-05 and V-06, is authoritative now;
where the implementation differs from this plan, "Differences" below says so.**

Origin: the gap analysis `doc/analysis/feature-gap-vs-mainstream-keyboards.md` (Tier 2, "Clipboard
history (multi-item + pin)" — Gboard toolbar clipboard, SwiftKey's rich history, Samsung; effort M).
AdaptKey today keeps a single current clip: V-01..V-04 in `doc/books/AdaptKey-Spec.md`, §16 — the
direct-paste chip (V-01), the "Erste Zeile"/"Erster Code" extractions (V-02), the bar clear button
(V-03) and the peek button (V-04). Verified before planning: no history exists (grep-verified — the
service keeps exactly one clip snapshot and `buildClipboardChips()` renders only the current clip),
no plan of this name exists, and the next free D-number was re-verified as **D-676** after the
parallel D-669..D-675 rounds landed (the Topics footer is authoritative — yesterday's D-669 slot
became the incognito plan).

## 0. Kurzfassung

- A full-surface clipboard-history panel in the established panel family (the emoji panel's
  mechanics, the `proofread-panel.md` "panel owns the screen" stance): rows of captured clips with
  a relative age, pinned entries on top, tap pastes, long-press opens the takeover-chip actions
  (pin/unpin, delete).
- **Opt-in, default OFF** (user call, 2026-12-22): the feature stores personal material by design,
  so it follows the house style of P-03/P-04 — nothing is captured before the user switches it on.
  Retention family {session-only, 24 h, 7 days}, default 24 h; switching the feature off clears
  the store.
- Capture rides the existing clipboard-listener seam with hard gates (§4): text-only, no
  duplicates, never a sensitive clip (the one `isSensitiveClip()` pipeline), never while a password
  field is focused (the D-650 (Password Field Hygiene) amendment — no clipboard read there at all), and never
  while a D-669 (Incognito Flag Compliance + Manual Incognito Toggle)-effective field is focused (a persistent
  write is the "nothing personal goes in" side of D-669's split; the chips stay, per D-669's own call). It
  also runs while the keyboard is closed, as when copying from a web page, a received message or a PDF
  (§2 call 12).
- Pins: cap 6, top of the list, never expire, survive V-03's system-clipboard wipe. Unpinned: cap
  20, LRU eviction, retention expiry. V-03 stays exactly as it is; V-04 stays exactly as it is.
- **No backup** (user call, 2026-12-22): nothing enters Y-01/D-278 (Device Migration: Personal State) — not
  even pinned clips — nor Android's own backup, which would otherwise take it along (§10). Y-01 is plain
  unencrypted JSON by an explicit earlier decision; clip contents (potential passwords/tokens) would raise
  that file's sensitivity class. A V2 opt-in for pinned clips remains a noted candidate, deliberately not
  built.
- Entry: a conditional extra-row button, return-in-place per the D-472 (Emoji Return Into the
  Extra Row) pattern; V-04's peek button untouched. One tip armed at the first panel open; the f14
  catalog entry gains the history/pin wording; every new string lands in all 32 locale files.

## 1. Verified current state (the seams this plan touches)

1. **One clip, one snapshot.** `AdaptKeyService.kt` holds the clipboard listener
   (`clipboardPrimaryClipListener` → `refreshClipboardSnapshotAsync()`, which reads on
   `clipboardExecutor`); `buildClipboardChips()` renders the V-01/V-02 chips from the current clip only.
   No store, no list, no pin anywhere.
2. **Sensitive detection is one pipeline.** `isSensitiveClip()` reads
   `ClipDescription.EXTRA_IS_SENSITIVE` (Android 13+ only — the doc comment states there is no
   signal at all on older platforms or from apps that do not set the flag; neither the content
   nor the field type is consulted). It drives the V-01 masked preview and the post-paste
   `scheduleClipboardClear()` — the spec's "deferred, content-matched check": the clear is delayed
   past the target's asynchronous native paste and content-matched against the expected text so a
   newer clip is never wiped. Capture adopts this pipeline unchanged; a second, content-based
   heuristic is explicitly out of scope (§14).
3. **Paste paths.** The `Kind.CLIPBOARD` tap branch fires the editor's native paste
   (`ic.performContextMenuAction(android.R.id.paste)`), then `scheduleClipboardClear()` for a
   sensitive clip; the V-02 extraction kinds (`commitClipboardExtraction`) commit directly because
   a native paste cannot paste part of the clipboard. History taps reuse exactly this split (§5).
4. **Text-MIME discipline.** `isTextMimeType()` (the D-124 concrete-MIME check,
   wildcard `MIMETYPE_UNKNOWN` excluded) plus `coerceToText` — capture reuses them; non-text clips
   are never captured (V-01 already suppresses them). `resolveClipboardText()` cannot be reused as it is:
   for a clip that is a text *file* (an item with a URI) it reads only the first 512 characters, enough for
   the chip's preview but a truncated history entry.
5. **The field concepts are in place.** `isPasswordField` (D-650, Password Field Hygiene) and
   `IncognitoPolicy` with `flagField`/`sessionIncognito`/`fieldOverrideOff` (D-669, Incognito Flag Compliance
   + Manual Incognito Toggle — implemented, device-confirmed 1.5.54/739) are computed at `onStartInput`; both
   live in pure, JVM-tested decision classes. The capture gate joins them as one more pure class, not
   scattered ifs. Both keep the last field's value after the field is left (`onFinishInput` does not reset
   them), so capture needs its own "a field is active" fact (§4).
6. **Room in the extra row.** `extra-row-cleanup.md` (D-713, Extra Row Cleanup) moved settings, touch zones, credential and URL switches
   out of the row. R-01 (`doc/books/AdaptKey-Spec.md`, §14) now hosts emoji, incognito and the conditional proofreading button on the
   left, the three-dot menu, the mini-LLM and glide typing on the right. The history button is the seventh and keeps the full gap of 7 dp
   at 360 dp.
7. **Store precedent.** `FavoriteEmojiStore.kt` (D-665, Emoji Favorites) is the house pattern: a small JSON
   store with move-to-front, dedupe, cap. The history store mirrors its shape, but not its location: shared
   preferences are part of Android's own backup (§10), so the history gets its own file in `noBackupFilesDir`
   (§3), the directory `BridgeDownload.kt` already uses.
8. **Panel precedents.** `EmojiPanelView` is an `InputSurface` and goes through `setSurface()`, the one place
   that switches panel visibility, the return button and the forced extra row. `ProofreadPanelView` (D-673,
   Proofread Panel) is laid over the keyboard by its own `layOutForProofreading()` and hides the suggestion
   row. The history panel follows the emoji panel: a further `InputSurface`, with the suggestion row kept for
   the takeover chips (§5).

## 2. Agreed decisions (user calls, planning chat 2026-12-21/22)

| # | Call | Decision |
|---|---|---|
| 1 | UI form | Own full-surface panel (the panel family), not a bar expansion, not extra-row content. |
| 2 | Default | **Opt-in, default OFF**; retention {session-only, 24 h, 7 days}, default 24 h; disable clears the store. |
| 3 | Sensitive clips | Never stored (never stored masked either) — the `isSensitiveClip()` pipeline is the single gate. |
| 4 | Password fields | No clipboard read at all while focused — chips suppressed there too; the documented D-650 amendment (§9). |
| 5 | Incognito | Chips stay (D-669's call), capture suspended (§9). |
| 6 | V-03 scope | Unchanged: wipes the system clipboard only; the panel owns "clear history" (unpinned only; pins survive). |
| 7 | V-04 scope | Unchanged: the peek button keeps its exact current behavior; no hidden long-press paths. |
| 8 | Pin semantics | Top of the list, cap 6 (refusal flash), never expire, unpin via the takeover chip; unpinned cap 20, LRU. |
| 9 | Backup | Excluded from Y-01/D-278 entirely — not even pinned clips (V2 candidate only, §10); see also 13. |
| 10 | Entry point | Conditional extra-row button + D-472 return-in-place; V-04 untouched. |
| 11 | Tip & catalog | One tip armed at the first panel open; f14 description refresh; strings × 32 locales. |
| 12 | Keyboard closed (2026-12-30) | Captured as well, whenever the keyboard service is running; the settings summary says so plainly (§11). Text that cannot be edited (web pages, received messages, PDFs, "copy" buttons) is copied without the keyboard and would otherwise be missing. The user has no objection to the active keyboard reading along: that is why a keyboard must be fully trustworthy, and AdaptKey is built for that. |
| 13 | Android's own backup (2026-12-30) | The store lies in `noBackupFilesDir`, which Android never backs up or transfers (§10). |

## 3. Storage model

- **`ClipboardHistoryStore`** (new, mirrors the `FavoriteEmojiStore` pattern): a JSON array in its own file
  `noBackupFilesDir/clipboard_history.json`, never in shared preferences (§10), each entry `{text, capturedAt,
  pinned, pinnedAt}`. It is written atomically (`android.util.AtomicFile`) and off the main thread; an
  unreadable file counts as empty. Everything stays device-local — the no-`INTERNET` promise (kernel-enforced)
  is also why the store itself is the privacy boundary.
- **Caps:** unpinned entries 20, LRU eviction at overflow; pinned entries 6 (§6). Per-entry cap
  10,000 chars — longer clips are simply never captured (the chip still works from the live
  clipboard; only the history misses them, documented).
- **Dedupe:** a capture whose text equals **any** stored entry's refreshes that entry's `capturedAt` instead
  of creating a duplicate; an unpinned entry thereby moves to the front, a pinned one keeps its pin and its
  place. Copying A, B, A leaves two entries. Equality is exact (byte equality on the coerced string) — no
  normalization.
- **Retention:** `capturedAt` + the configured window; pinned entries never expire. Purge runs
  lazily at capture, at panel open, at settings change and once at service start — no alarms, no
  background work.
- **Session-only mode:** the same structure held in memory only, never written to disk; entries
  die with the service process (reboot, process death, keyboard-service restart). The settings
  summary states this honestly (§11).
- **Disable clears:** switching the feature off (or retention down to session-only) wipes the
  persisted store immediately; re-enabling starts empty. The setting is a statement about stored
  personal material, so its off-state must be verifiably empty.

## 4. Capture pipeline

The capture hook joins `refreshClipboardSnapshotAsync()`'s clip-change pass — the same
notification V-01 already listens to, on the same pass that computes the chip snapshot's
`isSensitiveClip()` verdict, so a capture and the chip render can never disagree about sensitivity. A pure
decision class **`ClipboardCapturePolicy`** (the `IncognitoPolicy`/ `DeferredSpacePolicy` split precedent)
owns every gate, JVM-tested; the service only feeds it the current facts. Capture runs on the listener's
notification only, never on the chip reads at field open, and happens **iff all** hold:

| Gate | Rule |
|---|---|
| Enabled | `d676_clipboard_history` on (default off — nothing is captured before the user opts in). |
| Default keyboard | AdaptKey is the selected keyboard and its service is running. Android 10+ lets the default IME read the clipboard at any time, focused or not, so the keyboard need not be open (§2 call 12); the first version of this plan wrongly assumed the opposite. What is copied while another keyboard is selected or the service is not running is missed, also when the service starts later. |
| Text | `isTextMimeType()` strict text family + non-blank text. An item with a URI (a copied file) is never captured, not even a text file (§1.4). |
| Not sensitive | `isSensitiveClip()` false — a flagged clip is never stored, never stored masked; V-01's masked-chip behavior stays untouched. |
| Not a password field | No clipboard read at all while a password field is active (the D-650 amendment, §9) — this gates the read itself, not just the store. |
| Not incognito | While a field is active: `IncognitoPolicy.State.effective` false. Without an active field only the manual session counts (`sessionOn` false), §9. |
| Size | ≤ 10,000 chars (§3). |

**"A field is active"** is a new fact: true from `onStartInput` with a real editor until `onFinishInput`.
Without it, a password field the user left minutes ago would keep blocking every capture. The facts are
taken on the main thread when the notification arrives, before the read is handed to `clipboardExecutor`, so
a field change in between cannot open the gate.

The belt-and-braces rule mirrors the D-428 (V-04 Flash After Clear) discipline: whenever
`scheduleClipboardClear()` fires for the live clipboard, the store drops any entry with
byte-identical content synchronously in the same pass — a clip that was somehow captured before
its sensitivity became visible (not reachable through the pipeline above, but cheap to guarantee)
can never linger.

**Diagnostics:** any capture/purge log line rides the `diag()` choke point (the D-150 (Log: 1
Minute, Passwords Never) and D-675 (Incognito Diagnostics Opt-In) boundaries apply unchanged) and
never contains content — the line names the event and sizes only.

## 5. The panel (V-05)

- **Full-surface panel** in the established family: it replaces the keyboard body, the extra row
  force-opens and the history button acts as return-in-place (D-472's in-place meaning change —
  the glyph swaps to the return glyph while the panel shows, the row stays open the whole time).
  Opening the panel finalises any word currently being typed (V-04's own finalise rule).
- **Layout:** a slim header (title + the clear-history action), then a vertical list. Each row:
  one-line preview (ellipsized), relative age right-aligned ("just now", "<n> min", "<n> h",
  "<n> d" — Android plurals), pinned rows carry the pin marker and sit above a divider above the
  unpinned rows (pinned by `pinnedAt` desc, unpinned by `capturedAt` desc). ~5-6 rows visible,
  scrollable. Skins apply like everywhere (D-644, Keyboard Skins).
- **Tap = paste.** If the row's text still equals the current system clip, the tap runs V-01's
  native-paste path (the `Kind.CLIPBOARD` branch) verbatim — app-specific paste behavior
  preserved. For an older row (system clip differs) the tap commits the text directly
  (`commitText`) — the V-02 precedent that a native paste can only ever paste the current
  clipboard; the limitation is stated, not hidden. History rows are by construction never
  sensitive-flagged (§4), so no auto-clear rides a history paste. A successful tap closes the
  panel (pasting implies returning to typing).
- **Long-press = takeover chips** (the D-666 (Emoji Panel Reorg) seam, one takeover at a time):
  chips [Pin]/[Unpin] (whichever applies) and [Delete]; delete is one explicit tap on the chip —
  the favorites' confirm-chip wording ("Löschen bestätigen") is reused if the resource is shared,
  else it becomes a new string. The established takeover dismissal applies (any other key tap or
  the caret settling).
- **Header clear-history:** tap → confirm takeover chip → wipes all **unpinned** entries; pins
  survive by definition. This is the panel's own action and deliberately NOT V-03's (§8).
- **Empty state:** one line ("no entries yet"); the retention semantics live in the settings
  summary (§11), not in the panel.
- The suggestion bar keeps rendering whatever it showed; the takeover chips replace it while
  armed (the established takeover rendering). No new bar states.

## 6. Pin semantics (V-06)

- Long-press → [Pin] pins: move-to-front among pins, marker + haptic. [Unpin] reverses. Pins
  never expire (the deliberate-keeping family of the D-666 floor rule) and never LRU-evict.
- Cap 6 (tunable constant): a pin attempt beyond the cap is refused with the keyboard's flash
  affordance (the credential-mode flash precedent) — the user resolves the overflow; the store
  never silently evicts a pinned entry.
- Pins survive V-03's system-clipboard wipe (stored copies, independent of the live clipboard),
  field changes, panel closes and service restarts (persisted like everything else in the store,
  subject to §3's disable-clears and §10's backup exclusion).

## 7. Entry point

- One **extra-row button** (icon, no string beyond its content description — the `proofread-panel.md`
  precedent), visible **while the feature is enabled and the store is non-empty** (the conditional-visibility
  precedent is the proofreading button). When hidden, no slot is reserved. It joins the left group (`startButtons`),
  after proofreading.
- While the panel shows, the same slot's glyph swaps to the return glyph and the tap returns to
  the keyboard (D-472; the row is never auto-closed by this, D-187's rule).
- The emoji-panel button keeps its own role; opening the emoji panel from the history panel simply
  switches panels (the emoji button's own D-472 return semantics govern from there).
- V-04's peek button keeps its exact current behavior — bar path and panel path are two
  deliberate surfaces for two deliberate jobs (quick chip push vs. browsing the history). No
  long-press shortcuts bridge them: one visible entry, no hidden paths.

## 8. Relationship to V-01..V-04 (what the spec text will say at M4)

- **V-01/V-02 untouched.** The chips keep acting on the live clipboard only; the 5-minute
  freshness remains a bar rule — a history entry older than 5 minutes still lives in the panel,
  which is the entire point.
- **V-03 unchanged, clarified.** Its tap wipes the system clipboard exactly as today; the history
  store is not its business (the spec sentence gains a clarifying clause at implementation). The
  panel's clear-history is its own action (§5). Pins survive V-03.
- **V-04 unchanged.** The freshness re-check sites (the D-428 discipline) stay as they are; the
  history adds no new re-check path to the hot typing path — capture runs on the existing
  notification, purge runs lazily (§3/§4).

## 9. Password fields and incognito (the two field modes)

- **Password fields — the D-650 amendment.** Today the D-36/V-01 chip is deliberately still shown in password
  fields (`password-field-hygiene.md` kept it: the clipboard content is not field content). This plan
  deliberately tightens that: while a password field is active, AdaptKey performs **no clipboard read at all**
  — no chips (they would preview a clip most likely holding the very password about to be pasted), no capture,
  nothing. The paste itself happens through the field's own long-press paste, which never involves AdaptKey.
  The user confirmed this reading of "Passwortfelder nie lesen" (planning chat); it is a documented behavior
  change vs. `password-field-hygiene.md`, recorded in the spec text and the D-650 audit table at M4.
- **Incognito-effective fields — the D-669 split applied.** D-669's own call keeps the V-01 chip
  alive in flagged fields (a read-and-offer of device state, not field state); capture is the
  opposite side — a **persistent write** of potentially personal material — and is suspended while
  any incognito-effective field is focused (platform flag or manual session toggle, per
  `IncognitoPolicy.effective`). The manual toggle thus gains a second honest meaning: copy
  something while incognito is on and it never enters the history, also with the keyboard closed.
- **No field active.** Password and flag state belong to a field and end with it; only the manual incognito
  session goes on (§4). A limit to be honest about: text copied from a private browser page without
  touching a text field is captured, because nothing tells AdaptKey that the page is private, unless the
  browser marks the clip as sensitive or the manual incognito session is on.

## 10. Backup — excluded (Y-01/D-278)

Nothing enters the Y-01 export or import — not unpinned entries (they rot by retention anyway) and
**not pinned clips either** (user call, 2026-12-22). The reasoning stands on Y-01's own foundation
(`doc/books/AdaptKey-Spec.md`, §21): the file is plain unencrypted JSON by an explicit earlier user
decision, accepted because "password values are never stored by this app in the first place" —
clip contents can be exactly that, so adding them would silently raise the file's sensitivity
class against the spirit of that decision. Pinning means "keep on this device", not "migrate". If
a migration need ever becomes real, the V2 candidate is an explicit opt-in toggle ("pinned clips")
with a documented warning that the file then contains secret material — deliberately not built
now. Neither export nor import knows the history file, so even a hand-edited file cannot inject history
entries. The two settings (§11) are ordinary settings and are exported like all others.

**Android's own backup** is a second way out, which the first version of this plan overlooked: the manifest
sets `allowBackup="true"` without exclusion rules, so Android's Auto Backup covers the app's shared
preferences, files and databases, depending on the device's settings. Files in `noBackupFilesDir` are always
excluded, without any rule in the manifest, hence the store's location (§3). What Auto Backup means for the
personal data the app already stores (learned credentials, the personal dictionary) is a question of its own
and not part of this plan.

## 11. Settings

- New category "Clipboard" on the screen "Dictionary" (`settings_dictionary.xml`), directly below
  "Logins and contacts" (`cat_credentials_contacts_group`), the other personal data the app stores on
  request:
  - **"Clipboard history"** toggle (`d676_clipboard_history`, C-numbered at implementation, default **off**).
    Its summary says that everything copied is kept on the device, also while the keyboard is closed, except
    clips marked as sensitive and what is copied in password and incognito fields.
  - **Retention** selector, visible only while the toggle is on: "This session only" / "24 hours"
    / "7 days" (`d676_clipboard_history_retention`, default 24 h). The session summary states the
    honest semantics (entries die with the keyboard process).
- Switching the toggle off clears the persisted store immediately (§3); switching retention
  downward purges at the change.

## 12. Strings, tip, catalog

- **New strings** (reference = English per N-01 (App-Chrome Localisation), ~17 total, all × 32 locale files
  via the D-628 (Rollout Strings (32 Languages)) CRLF-preserving script; `UiLocaleConsistencyTest` chases
  them): panel title, empty-state line, "just now", the three age plurals (min/h/d), takeover chips
  [Pin]/[Unpin]/[Delete] (+ the reused-or-new confirm chip), clear-history chip + its confirm chip, the
  pin-cap flash message, the extra-row button content description (+ the return-state description), the
  settings category, title and summary, the three retention entries, the tip chip text. German wording decided
  by the maintainer at implementation.
- **Tip:** one once-per-feature tip on the FeatureTips channel, armed at the **first panel open**,
  teaching tap-paste + the long-press actions (the D-619 (Tip Clipboard-Chips) display discipline:
  the tip lands on the next ordinary refresh, never over the takeover/chip moment itself).
- **Catalog:** the f14 entry (the one clipboard entry since D-661 (Feature Overview Categories),
  "Zwischenablage & Extras") gains the history/pin wording — one description refresh, no new entry
  number.

## 13. Milestones

- **M1 — store + capture (code, JVM-tested):** `ClipboardHistoryStore` (caps, dedupe, retention, session mode,
  atomic file in `noBackupFilesDir`), `ClipboardCapturePolicy` (the §4 gate table), capture wiring at the
  existing listener seam, settings keys, disable-clears. Device round A: opt in, copy a handful of things
  (ordinary text, a long clip, the same clip twice, a sensitive-flagged clip, a text with the keyboard closed,
  a text with the keyboard closed right after leaving a password field, a copied text file), verify
  capture/skip/dedupe via the diagnostics lines (no content).
- **M2 — panel (code):** open/close, rows + ages, pins section, tap-paste (both branches), empty
  state, skins, forced row + return-in-place, bar interplay. Device round B: the panel look is
  decided here (the `proofread-panel.md` Phase-0 precedent).
- **M3 — actions + retention (code):** takeover chips (pin/unpin/delete), caps + flash,
  clear-history, purge enforcement, the D-428-style synchronous drops, V-03/V-04 interplay checks.
  Device round C: pin a full set, delete, clear, let a short retention window expire, V-03 wipe
  with pins present.
- **M4 — docs + rollout:** tip, catalog f14 refresh, strings × 32, the spec §16 V-05/V-06 text + the V-03
  clause + the D-650 audit-table row, the Y-01 note that neither export nor Android's backup contains the
  history.

## 14. Out of scope (deliberate, documented)

- V-02-style extractions ("first line"/"first code") per history row — the bar keeps that job on
  the live clip.
- Pinned clips surfacing as bar chips — the bar's real-estate wars (D-324 (Clipboard Chip
  Displacement)/D-428) are settled; the panel owns the history.
- Any second sensitive-content heuristic beyond the platform flag (§1.2) — V-01's parity is the
  honest answer, including its documented pre-Android-13 gap.
- Search inside the panel, per-row "copy again", image/URI clips, cross-device sync (impossible by
  the promise), backup of pins (§10's V2 candidate).

## 15. Differences (2026-12-30)

- The ages come from the system's `RelativeDateTimeFormatter` instead of own plurals, which saves four strings in every language.
- A seventh pin is refused with a toast that names the limit, not with a flash.
- The word being typed is finalised when a clip is inserted, not when the panel opens, so that merely looking changes nothing.
- The tip shows at once when the panel is opened for the first time, while the clips it explains are in view.
- The file is replaced through `Files.move` instead of `AtomicFile`, which cannot replace a file on Windows, where the tests run.
- After an unpin the clip counts as copied just now; otherwise one pinned for long would vanish at once.
- The security clear after a sensitive paste (`scheduleClipboardClear`) still looks at the clipboard in a password field, or the secret could stay.
- The panel is as high as the keys it covers, not as high as the emoji panel; the emoji panel follows the same rule since 1.6.54.

## 16. Device test

1. Switch the history on; copy a text, a long text, the same text twice, and one with the keyboard closed.
2. Copy right after leaving a password field; copy a password from a password manager (must stay out); copy a text file (must stay out).
3. Insert the latest and an older text, also with several lines.
4. Pin seven texts, unpin, delete, clear; V-03's button must leave the history alone.
5. Look of the panel and the button's place in the row, in both skins, by day and by night.
6. Restart the phone: with "24 hours" the texts are still there, with "This session only" they are gone.
