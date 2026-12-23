# Feature Gap Analysis — AdaptKey vs. Mainstream & FOSS Keyboards

Status: ANALYSIS ONLY (no plan, no code change; chat analysis session).

| | |
|---|---|
| Date | 2026-12-21 |
| Method | Full code inventory (grep-verified absences, see below) + `AdaptKey-Spec.md` §1–§53 + `AdaptKey-Topics.md`; competitor side from model knowledge of Gboard, Microsoft SwiftKey, Samsung Keyboard, HeliBoard, FlorisBoard, OpenBoard, AnySoftKeyboard (no web search available this session; these feature sets are stable) |
| Scope | Features other keyboards have that AdaptKey lacks, ranked by expected user demand, each with a rough effort estimate |

Effort legend (round = one session incl. tests + device confirmation; every new UI string also costs the
32-locale strings pass, as usual):

- **S** — one round
- **M** — 2–5 rounds
- **L** — multi-week, several parallel topics
- **XL** — its own sub-project (model/data pipeline, new infrastructure)

---

## 0. Not gaps — present, and people may assume otherwise

Verified present in the code; do not re-flag these:

- **Glide typing** (opt-in, default off) — D-516 (Glide Typing (Core)), G-09.
- **Emoji search** (DE+EN keywords), favorites with auto-ranking, skin-tone switcher, full RGI set — D-317 (Emoji Search (SwiftKey Style)).
- **Cursor control**: space-bar long-press drag with absolute caret, vertical line change, hold-still selection mode, crosshair servo UI — D-401 (Cursor Control Row)/G-08.
- **Clipboard chips**: direct paste via the field's native paste, "first line" and "first code" chips, sensitive-clip masking, clear button — V-01..V-04.
- **Autofill inline suggestions** (password-manager chips rendered in-app) — P-06; rare even among competitors.
- **Keyboard skins** (classic + Gboard-style, light/dark, system-following) — D-644 (Keyboard Skins); D-501 (Dark Theme Follows the System).
- **Settings search**, **backup/restore** of all personal state — Y-01/D-278 (Device Migration: Personal State).
- **30 languages** via packs with quality scores, auto language detection/switch, per-language layouts (QWERTZ/QWERTY/AZERTY/Greek/Cyrillic/Azerbaijani).
- **Autocorrect aggressiveness levels** (C-22), **autocorrect off** possible; **auto-caps toggle** (C-28/D-500); **number row toggle** (C-09).
- Feature tips, onboarding, feature catalog, diagnostics log.

**By design, not gaps** (impossible without breaking the headline promise — no `INTERNET` permission):
cloud sync, GIF/sticker search, translation, any online AI. Also deliberate: recents replaced by
favorites, flash feedback instead of key-preview bubbles, input-only calculator layer.

---

## 1. Tier 1 — "Jeder erwartet das"

| Feature | Who has it | Gap | Effort |
|---|---|---|---|
| **Voice dictation (mic button)** | Gboard, SwiftKey, Samsung — the single most-missed feature when switching | No voice at all (grep-verified). AdaptKey cannot do network STT (no INTERNET, by design), but the pragmatic path costs nothing of the promise: a mic button (extra row / long-press Enter) that hands over to the **system voice IME** via `InputMethodManager` (picker or next-IME switch; `supportsSwitchingToNextInputMethod` is already declared in `method.xml`). Google's IME does the STT; AdaptKey stays offline. | **S** |
| **Double-space → period** | Gboard, SwiftKey, Samsung — pure muscle memory for millions | Absent (grep-verified). Must compose with A-12/D-416 (Auto-Space Delayed) pending-space arming and A-07 (Post-Commit Autocorrect Undo); logic is contained, one new C-toggle. | **S** |

Tier 1 is short — that is the honest result: AdaptKey already covers the baseline (number row,
auto-caps, autocorrect off-switch, emoji access, gestures, dark mode). The true "everyone expects it"
list is essentially voice + double-space period.

## 2. Tier 2 — "Gut zu gebrauchen"

| Feature | Who has it | Notes | Effort |
|---|---|---|---|
| **Clipboard history (multi-item + pin)** | Gboard toolbar clipboard, SwiftKey (rich), Samsung | AdaptKey keeps a single current clip (5-min expiry). Store + panel + pin; privacy rules already exist (sensitive masking, password exclusion). | **M** |
| **Keyboard height / resize setting** | Gboard (height presets), SwiftKey (resize) | `RowGeometry`/`KeyProportions` + spacing sliders exist; a global height multiplier touches hit zones, the touch model and gesture thresholds — hence M, not S. | **M** |
| **One-handed mode** (narrow, docked left/right, grab handle) | Gboard, SwiftKey, Samsung | Note the philosophical overlap: the offset touch model already adapts to thumb typing (calibration profiles "right/left thumb" seed it). Still a common expectation. Geometry + extra-row toggle. | **S–M** |
| **Incognito flag compliance** (`IME_FLAG_NO_PERSONALIZED_LEARNING`) | Platform expectation; HeliBoard et al. honour it | Invisible but cheap and brand-aligned: suspend learning (+ optionally chips) in flagged fields; D-650 (Password Field Hygiene) already built the field-concept seam. | **S** |
| **Text shortcuts / snippets** (shortcut → expansion) | Samsung "Text shortcuts", Android user dictionary convention | Natural home: learned-words editor + existing acronym machinery (D-412 lemma/POS plumbing). | **M** |
| **Emoji chips in the suggestion bar** (type "Grüße" → 😊) | Gboard, SwiftKey | The keyword index exists (`EmojiKeywordIndex`, DE+EN); needs the inverted word→emoji lookup at word-final commit. | **S–M** |
| **Custom theme colours / background image / force light-dark** | Gboard (colors + custom image), SwiftKey (themes) | D-644 (Keyboard Skins) built the seam; palette picker + optional SAF background + light/dark override per skin. | **M** |
| **TalkBack accessibility of the keyboard itself** | Gboard/SwiftKey (key announcements, explore-by-touch) | Only settings dialogs have content descriptions today; the keyboard itself announces nothing (grep-verified). Events per key + descriptions; F-Droid reviewers notice. | **M** |
| **Android UserDictionary import** (migration aid) | Several keyboards read it | One-time importer into the learned store. | **S** |
| **Multilingual simultaneous prediction** (DE+EN without switching) | Gboard "multilingual typing", SwiftKey (up to 5) | AdaptKey deliberately routes one lexicon via detection (A-03, D-130 (English Switch + Space-Bar Animation)); merging two selected languages collides with the D-106 (Language Architecture (Installable Languages)) cross-language veto. Real reach gain, ranking work. | **M–L** |

## 3. Tier 3 — "Nice to have"

| Feature | Notes | Effort |
|---|---|---|
| **On-device dictation** (Whisper/Vosk imported like the LLM model) | Keeps the no-download promise via the established optional-model import pattern; latency/battery/model-size work is real. Only interesting after the S hand-off exists. | **XL** |
| **Floating keyboard** (draggable window) | Gboard floating; window handling + mini geometry + touch model at new geometry. | **L** |
| **Landscape/tablet split layouts** | Foldables niche; today the portrait layout just widens (platform extract mode respected). | **M–L** |
| **Magnifier bubble while dragging the cursor** | The crosshair servo UI exists; a lens is polish on top. | **S** |
| **Smart punctuation package** (typographic quotes, `--` → –/—; double-space item is Tier 1) | D-370 (Quotes After Punctuation) resolved only its narrow core. | **S–M** |
| **Calculator evaluation** (`=` computes) | Deliberately input-only today; a committed result is a known niche gem. | **S–M** |
| **Undo/redo buttons** | A-07 covers autocorrect undo; general text undo is flaky across editors — low reliability guarantee. | **S–M** |
| **Rewrite/proofread selected text via the mini-LLM** | Natural extension once D-652/D-654 (Qwen3 casus engine) ships; otherwise moot. | **M** (post-D-654) |
| **RTL language packs (Arabic, Hebrew)** | Pack pipeline exists; layout mirroring, gesture direction flips, dictionaries. Real F-Droid reach, small core audience. | **L** |

## 4. Tier 4 — "Haben andere, braucht aber niemand"

| Feature | Notes | Effort |
|---|---|---|
| GIF/sticker integration | Needs Tenor/Giphy → network → contradicts the USP; offline packs are a toy. Actively counterproductive. | **L** + USP conflict |
| In-keyboard translation | Online-only in practice; offline models are GB-scale. | **XL** + USP conflict |
| Morse input (Gboard accessibility easter egg) | Fun, tiny audience. | **M** |
| Handwriting recognition | Gboard-only crowd pleaser; engine work enormous. | **XL** |
| Braille input (TalkBack) | Valuable for its (tiny) audience; separate project. | **XL** |
| CJK IMEs (Pinyin, Romaji, Hangul) | Completely different engine class (segmentation, candidate windows); huge market, not this app's game. | **XL** |
| Dvorak/Colemak/Neo layouts | Cheap here once wanted (layout registry + proximity maps are data), audience minuscule. Hacker's Keyboard/AnySoftKeyboard territory. | **S–M** |
| Hardware-keyboard passthrough | Android handles most of it by default; Termux-style Ctrl/Tab keys would be the only real ask. | **S–M** |
| `SpellCheckerService` (system-wide red squiggles) | Browsers ship their own checkers today. | **M** |
| Emoji Kitchen (mashups) | On-device fun feature of Gboard; production cost absurd for this app. | **XL** |

## 5. Recommendation shape

1. **Two quick wins first**: voice hand-off (S) + double-space period (S) — together they close the
   entire "jeder erwartet" tier and the two habits switchers notice in the first five minutes.
2. Then, by demand: clipboard history, height, one-handed mode (all M-ish, all independent seams).
3. The privacy-flag compliance (S) is the cheapest brand-alignment item on the whole list.
4. Nothing in Tier 4 is worth touching while the D-652/D-654 (Qwen3 model transfer / casus engine)
   line is open — the mini-LLM is the app's actual differentiator; the missing features above are
   commodity, the touch model + capitalisation + pack quality are not.
