# AdaptKey — Plan: Emoji Chips in the Suggestion Bar (D-682)

**Status: OPEN — plan created 2026-12-23 (D-682) out of the planning chat of 2026-12-21/23. The
design is complete; every behaviour call was delegated to the agent ("Ich verlasse mich deshalb
komplett auf deine Empfehlungen") and is recorded in §2. No code yet — implementation starts on the
user's Go, per the working rhythm of rounds with device confirmation.**

Origin: the Tier-2 gap-analysis row "Emoji chips in the suggestion bar" in
`doc/analysis/feature-gap-vs-mainstream-keyboards.md` (Gboard/SwiftKey parity, effort S–M).
What already exists: D-317's keyword index (`EmojiKeywordIndex` over `assets/emoji_keywords.tsv` —
measured 721 KB, 3,963 lines, one `<emoji>\t<term1>|<term2>|...` pair per line, DE + EN terms merged
into one flat lowercase list per emoji, tone variants as their own lines), the emoji panel's D-666
reorg (favorites V2 with `recordUse`, the skin-tone switcher, search), and the suggestion bar's chip
infrastructure (`SuggestionController`'s `Kind` model, pinned specials, V-01–V-04, D-657). What is
missing: the INVERTED lookup (word → emoji) and the word-final trigger. This plan adds both.

## 1. Motivation

The panel delivers an emoji only after a mode switch (open panel, find, tap, return); Gboard and
SwiftKey surface the fitting emoji as a chip in the suggestion bar at the moment the word is
written — the cheapest possible path from "Grüße" to 😊. All data is already bundled (the promise
stays untouched: no network, no new permission, CLDR keywords already attributed via `CREDITS.md`
since D-664); only the lookup direction and the trigger are new.

## 2. Decisions (user-delegated, adopted 2026-12-23)

1. **Trigger = exact whole-token keyword match on the composing word.** The currently composed
   token, lowercased, must EQUAL a keyword in its entirety — case-insensitive in both directions,
   never a prefix, never a substring, no Umlaut unfolding (typing "gruesse" never chips; the ü has
   its own key). "Never mid-word" holds by construction: the chip appears with the last letter of
   the matched word, never earlier. Tokens without any letter (digits, punctuation) never chip.
   Glide-resolved words chip identically (the resolved token is the token; no special case).
2. **DE + EN simultaneously, no language gating.** The D-317 index already merges both languages;
   S-08's language gate exists because "Uhr" is a German word — emoji are language-neutral, so an
   English hit during German typing ("cat" → 🐱) is wanted, not a cross-language leak.
3. **Autocorrect targets never chip.** While an autocorrect replacement is pending (the S-06
   verbatim state), no emoji chips at all. Exact matching makes this nearly free: the lookup runs
   against what the user actually typed, never against the proposed replacement.
4. **Max 2 chips, dataset order, no favorites boost in v1.** When a word maps to several emoji, at
   most two are offered, in the dataset's own order (the same deterministic order D-317's search
   returns matches in). The favorites ranking does not reorder them (v1 simplicity; revisit only if
   device use shows real ambiguity pain).
5. **Slot economy: lowest bar priority, appended after every word chip, never displacing.** Emoji
   chips occupy only the C-03 restplatz: count = min(2, matches, free slots under C-03); at a full
   bar they are suppressed entirely for that refresh. Never slot 1, never a reserved slot, never a
   scroll-overflow zone (the D-173 question — secondary content stealing word slots — is answered
   "no" for this feature without prejudging its own case). S-08/S-12/D-657 compete inside the word
   slots themselves (no separate conflict); S-10 shows only on an empty bar (no conflict); V-03/V-04's
   right-edge square is untouched.
6. **Suppression cascade — the chips vanish whenever any of these holds:** a clipboard chip
   (V-01/V-02 win outright; sensitive content + emoji = noise), the credential list (§12/P-06), a
   bar takeover (D-488 blacklist / D-606 learned-caps confirmation), emoji-search mode (D-317's bar
   shows search results only, and the capture buffer has no composing token anyway), a pending
   autocorrect replacement (decision 3), a password field or a no-suggestions field (the D-650
   field concept), and the setting being off (§3.5). Incognito-flagged fields (D-669) deliberately
   KEEP the chips — the D-669 stance already keeps bundled-data suggestions and the V-01 chip — but
   the tap skips the favorites write there (§3.4: no personal write from a flagged field).
   Informational non-takeover pins (D-247 "Gelernt: X", D-346 LOADING) coexist harmlessly; the
   chips append after them like after word chips.
7. **Tap = an emoji-panel tap, relocated.** The chip commits through the emoji commit path: one
   `commitText` replaces the active composing span natively (no `deleteSurroundingText` — unlike
   D-657, whose digit run was already a committed standalone token; here the word is still
   composing). NO trailing space is armed (emoji need no word-separation guarantee; D-618's
   `suggestionTrailingSpace` is not applied), no A-07 undo window opens (the same stance as panel
   taps; post-tap deletion behaves exactly like deleting a panel-committed emoji today), nothing is
   ever learned (no `learnWord`, no bigram, no pending store), and the emoji feeds the D-666
   favorites V2 `recordUse` — chips and panel grow ONE personal list. No amber, no per-kind tint
   (D-648 amber stays LLM-reserved): the glyph is the affordance.
8. **Tone: the chip shows the family's variant for the panel's remembered tone.** The index returns
   the base variant (first-wins over dataset order puts the tone-0 line first); before push, a
   non-default remembered tone (the D-666 store's `"tone"` key) swaps in the matching FE0F-stripped
   family variant — the same family key the tone switcher's dedup already uses.
9. **Setting: one C-toggle, default ON** (key `d682_emoji_chips`; next free C-number at round time —
   C-30 is the newest as of planning), on the settings screen beside the D-618 verbatim-chip switch
   (the `verbatim-chip-setting.md` shape). Default on is the point of the feature, and offline needs
   no privacy argument.
10. **Tip: D-619's exact pattern.** A once-per-feature tip (new `FeatureTipId`) armed at the FIRST
    push of a chip set, with the D-619 discipline that the tip's display lands on a later refresh,
    never over the chip moment itself; a rejected arm (another tip active) self-heals at the next
    opportunity (the D-642 precedent). No feature-catalog entry in v1 (the D-661/D-670 editorial
    bar; the tip teaches it — a catalog line can join the next refresh if wanted).
11. **Performance: the inversion is eager inside the existing warm-up.** `EmojiKeywordIndex` gains
    the inverted first-wins map built in its constructor, so the D-317 warm-up
    (`AdaptKeyService.kt:629` lazy val, warmed on a background `Thread` at `AdaptKeyService.kt:1332`)
    covers it: zero main-thread cost, zero lazy complexity. Measured asset: 721 KB / 3,963 lines /
    ~100k keyword strings with heavy duplication across tone lines → an inverted map of roughly
    15–25k distinct single-word terms; one linear pass, single-digit milliseconds.

## 3. Design

### 3.1 Inverted index (`emoji/EmojiKeywordIndex.kt`)

`emojiByTerm: Map<String, String>`, built eagerly from `termsByEmoji` in constructor order:
iterate the dataset lines in file order, for each emoji's terms `putIfAbsent(lowercase term,
emoji)`; terms containing whitespace are skipped (a multi-word phrase can never equal a committed
token); tone-variant lines therefore lose every shared term to the base line that precedes them —
exactly the collapse decision 8 wants. `search()` and `EMPTY` untouched.

### 3.2 Pure trigger (`suggestion/EmojiChipTrigger.kt`, the `TimeCompletion`/`SpeedUnitCompletion` sibling)

`matchesFor(token: String, freeSlots: Int): List<String>` — lowercase exact lookup, letter guard,
dataset order, cap 2, free-slot cap (0 free slots → empty). No Android dependency, exhaustively
JVM-tested. All suppression guards (decision 6) live at the ONE service call site as a listed guard
chain, so the bar-assembly tests cover them end to end.

### 3.3 Bar integration (`suggestion/SuggestionController.kt`, `AdaptKeyService.kt`)

New `Kind.EMOJI_CHIP`, built outside `SuggestionController` and appended after the controller's
items at the service's per-keystroke bar assembly (`setSuggestionBarItems`) — the same
"built outside SuggestionController" shape CLIPBOARD/CREDENTIAL already use. Appended-last is
consistent with S-03 (new items join at the right; word chips never move). `DisplayItem.text` and
`.word` both carry the emoji string; the tap is never routed through the word-commit/learning path.

### 3.4 Tap path

Service-side handler: `commitText(emoji)` (replaces the composing span), no trailing space, no
A-07, no learning, `recordUse` on the favorites V2 store — EXCEPT in a D-669-flagged-effective
field, where `recordUse` is skipped (no personal write from a flagged field; the commit itself
still happens: the emoji goes to where the caret is, unconditionally).

### 3.5 Setting, strings, tip

`SettingsStore`/`SettingsMapper`/`SuggestionConfig` gain the boolean (default `true`), switch
beside D-618's; ~3 new strings (title, summary, tip chip text) × 32 locale files
(`UiLocaleConsistencyTest` enforces); `onboarding/FeatureTips.kt` gains the id, armed per decision 10.

## 4. Deliberately unchanged / out of scope (v1)

- No prefix, substring or Umlaut-unfolded matching — "gruesse" stays chipless (documented limit).
- No favorites boost in chip ordering.
- No stopword curation: the feared "die" class is already impossible (multi-word phrases never
  match a single token), and whole-word hits on real words ("Katze", "ok") ARE the feature. A small
  chip-stopword list stays the documented valve, tuned iteratively like V-02's code parser, only if
  real noise surfaces on device.
- No mid-text emoji prediction, no post-commit next-word emoji, no chips inside the emoji panel.
- URL/email fields keep the chips (user-initiated tap, harmless; no special case).
- No feature-catalog entry, no backup-format change (favorites stay device-local as today), no
  manifest change, no new permission.

## 5. Tests

1. `EmojiKeywordIndexTest` additions: inverted map first-wins, multi-word terms skipped, lowercase
   keys, tone-base preference, `EMPTY` safe.
2. `EmojiChipTriggerTest` (pure): exact-only ("grüß" never chips), case-insensitivity both ways,
   digit/punctuation guard, cap 2 in dataset order, freeSlots 0/1/2, empty token.
3. Bar/service Robolectric: chips appended after word chips; suppression in every cascade case
   (clipboard chip present, credential list, takeover pending, search mode, autocorrect pending,
   password field, no-suggestions field, setting off); tap replaces composing with the emoji, no
   trailing space, nothing learned, `recordUse` fires — and is skipped in a flagged field.
4. `SettingsMapperTest` +1 default pin (the D-675 precedent); FeatureTips arm-once test.
5. `gradlew test` green; locale consistency green after the strings pass.

## 6. Implementation checklist (files)

1. `emoji/EmojiKeywordIndex.kt` — the inverted map (§3.1).
2. `suggestion/EmojiChipTrigger.kt` (new, pure, §3.2).
3. `suggestion/SuggestionController.kt` — `Kind.EMOJI_CHIP`.
4. `AdaptKeyService.kt` — trigger call at the bar assembly + guard chain + tone swap + tap handler
   + tips arm hook.
5. `settings/SettingsStore.kt`, `settings/SettingsMapper.kt`, `suggestion/SuggestionConfig.kt` —
   the toggle; settings XML switch beside D-618's.
6. `onboarding/FeatureTips.kt` — new tip id.
7. Strings × 32 locale files.
8. Docs at round time: spec addendum (new S-section beside S-08/S-12; next free S-number verified
   then — S-13 as of planning), Progress stub, next History section (verify the newest `## §` at
   round time), plan moved to done via `git mv`; the Topics row already landed with this plan's
   commit.
9. Version bump at round end, re-reading `app/build.gradle.kts` for the next free numbers (never
   assume); commits per the one-commit-per-step rule; push rides the user's explicit instruction.

## 7. Device checklist (user)

1. Type "Grüße": 😊 appears after the word chips; tap → the word becomes 😊, no extra space; the
   next-word bar after it shows no learned residue.
2. "Katze" → 🐱; "winken" → exactly one 👋, in the panel's remembered tone (switch the tone first,
   then chip again).
3. A multi-match word offers at most two chips; a full bar (C-03 reached) offers none.
4. No chips mid-word ("Grüß"), none while an autocorrect replacement is pending, none while a
   clipboard chip shows, none in a password field.
5. C-toggle off → never any chip; default for a fresh install is on.
6. The tip shows once near the first chips, then never again.
7. No perceptible latency at the first chip (warm-up thread); typing feels unchanged.

Effort: one round (S) + the 32-locale strings pass + device confirmation — the gap analysis's S–M
confirmed at S for this v1 scope.
