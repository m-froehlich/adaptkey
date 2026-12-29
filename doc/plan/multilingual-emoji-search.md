# AdaptKey — Plan: Multilingual Emoji Search (D-703)

**Status: OPEN — created 2026-12-29, all design questions decided by the user on the same day (§1).
App code, builder, tests and the word drafts of all languages are done; the user approved the German
and English search words on 2026-12-29. The user confirmed the device test (§12) on the same day,
with a release build and test packs for German and Spanish. Open: the chip words of all languages (D-682), then packs, catalog and version bump (§11, steps 6 and 7).
No release before the packs are ready, as the German terms would be missing until then.**

Origin: the user's wish. The emoji search (L-03, D-317) knows only German and English. This plan comes before
`emoji-chips-suggestion-bar.md` (D-682), because it brings the pack file both need.

## 1. Settled by the user (2026-12-29)

1. The search terms live in the language packs, not in the app.
2. All packs get them now, not with the next pack round. Downloading a whole pack again is accepted.
3. The German terms leave the app without a fallback. App and packs are published together; that German is missing until the German pack
   is updated is accepted. Without the German pack nobody searches in German.
4. The 380 emoji with two different skin tones drop out of the search.
5. All other languages get about 40 everyday terms each in this round (§8).
6. The chip words of D-682 are to come for all languages at once. The lists themselves belong to `emoji-chips-suggestion-bar.md`, not here.
7. Matches inside a word stay, at the end of the results.

## 2. What was measured

Source: Unicode CLDR, tag `release-49-1`, `common/annotations` plus `common/annotationsDerived`, joined with
`app/src/main/assets/emoji_dataset.tsv`. Its 3,963 emoji form 1,935 families when skin tones are collapsed.

**Coverage.** 27 of the 31 pack languages have terms for all 1,935 families. Swedish, Indonesian and Tagalog lack three (#️⃣ *️⃣ 🔟).
Danish lacks 265: 259 flags, the flags of England, Scotland and Wales, and the same three keys. 338 families come from
`annotationsDerived` only (flags, keycaps, families), so both folders are needed.

**Amount.** On average 3.6 (Bosnian) to 8.7 (Czech) terms per family; German 5.4, English 6.2.

**Size**, with tones collapsed: 86–221 kB per language, 29–59 kB compressed. The earlier estimate of "under 100 kB" holds only for the
compressed size. The compressed size matters for the download: 0.1 % of the Russian pack, about 4 % of the smallest one (Swahili).

**Everyday words.** 20 words per language (heart, laugh, thanks, coffee, birthday, dog, …) were looked up. This is a rough check with words
written from general knowledge, not a review by native speakers.

| Result | Languages |
|---|---|
| 20 of 20 as a term | en, de, fr, es, pt, it, nl, pl, sv, nb, da, fi, cs, sk, hu, ro, hr, et, lv, ms, tl, ru, uk |
| 19 of 20 | el, tr, bs, id, sw, uz |
| 18 of 20 | sr, lt |
| 17 of 20 | az |

Real gaps are only Turkish "teşekkürler", Bosnian "hvala" and Serbian "кафа"; the other misses are found as part of a longer term.

**Languages that need extra work**

- **Serbian:** 535 different words mix Latin letters into Cyrillic ones ("кaфa" with a Latin a). They look right and are never found.
  The builder replaces the Latin a, e, o, j and t inside Cyrillic words. This also closes the "кафа" gap.
- **Danish:** the flag names come from the territory names in CLDR `common/main/da.xml`; "flag" is added as a term.
- **Ukrainian:** one word mixes "i" and "і" in the same way; same repair. The apostrophe ʼ is no error, but has to be folded.
- **Tagalog:** 21 % of the terms are English (other languages: 0–12 %). Plausible for the language, nothing to repair.

**Serbian scripts.** `sr_Latn` is an exact transliteration of `sr` (9,340 of 9,340 terms). One Cyrillic list is enough; the app
transliterates it when loading, so that "srce" typed on a Latin layout is found too.

**Today's German and English search.** Of 238 German everyday words written down for this check, 41 find nothing sensible
("guten morgen", "ostern", "viel glück", "urlaub", "wochenende", "prüfung", "scheiße"); of 185 English ones 22 ("thank you", "good luck",
"easter", "vacation"). "Grüße" itself only reaches 🖖 through "grüßen".

**Today's ranking.** Letters inside a word count as much as the word itself: "tor" gives 197 results starting with 😷 (from "Doktor"),
"ei" 1,153, "car" 136 starting with 🫢 (from "scared"), a single "h" 3,462. "herz" gives 250, with ❤️ far behind 🥰.

## 3. The file `emoji.tsv`

One optional file per pack, UTF-8, LF, sorted in the order of `emoji_dataset.tsv`:

```
#emoji	1
# Unicode CLDR 49.1, © 1991-2026 Unicode, Inc., Unicode License v3; changed and extended by AdaptKey
S	❤️	rotes herz|herz|liebe
S	🙏	zusammengelegte handflächen|danke|bitte|beten
C	danke	🙏
C	herz	❤️
```

- `S` is a search line: the base form of the emoji exactly as in the dataset, then its terms, lowercase, the CLDR name first.
- `C` is a chip line for D-682: one word, exactly one emoji. Many `S` terms, few unambiguous `C` words.
- Lines with another letter are skipped, so the file can grow later. Malformed lines are skipped too.
- One line per tone family. The 12 families that exist only with two different tones (🫱🏻‍🫲🏼) are left out; their neutral
  counterparts (🤝, 👫, 💏) have their own lines.
- A pack without `C` lines is valid: search works, chips do not appear.

**A chip word also leads the search:** if the query equals a `C` word, its emoji comes first ("herz" → ❤️, "katze" → 🐱). So the one
reviewed list improves both features.

## 4. Pack side

- `dictionaries/build_emoji.py` (new, tracked) replaces `scratchpad/build_emoji_keywords.py`. It reads a fixed CLDR tag, never `main`,
  applies the repairs of §2 and writes `dictionaries/<code>/emoji.tsv`. The raw files stay in an ignored cache folder.
- Hand-made input, one word per line, easy to review:
  - `dictionaries/<code>/emoji_extra.tsv`: `word<TAB>emoji[ emoji …]` adds terms, a leading `-` removes a wrong one from CLDR.
  - `dictionaries/<code>/emoji_chips.tsv`: `word<TAB>emoji`, the list of D-682.
- `dictionaries/build_pack.py`: `emoji.tsv` joins the optional files, `DATA_LEVEL` becomes 3.
- **For this rollout the packs are not rebuilt from their sources.** A new option takes the hosted archive, adds `emoji.tsv`, replaces
  `version.txt` and checks that every other entry is unchanged by checksum. So no dictionary can change by accident.

## 5. App side

- `dictionary/LanguagePackDataLevel.kt`: `EMOJI = 3`, `SUPPORTED = EMOJI`.
- `dictionary/LanguagePackInstaller.kt`: `emoji.tsv` in `extract`, `write`, `clear`, `ParsedPack`. `readHeader` returns the highest level whose
  files are all present: without `forms.tsv` 1, without `emoji.tsv` at most 2.
- `dictionary/LanguagePackStorage.kt`: `emojiFile`, a reader, and the file in `remove`.
- `dictionary/LanguagePackCatalog.kt`: new version and `dataLevel` for all 31 entries.
- `emoji/EmojiKeywordParser.kt`, `EmojiKeywordIndex.kt`, `EmojiKeywordLoader.kt`: the new format, one index per language, the search of §7.
- `emoji/EmojiTones.kt` (new, pure): the tone lookup moves out of `emoji/EmojiPanelView.kt`; panel, search and D-682 share it.
- `AdaptKeyService.kt`: only loading, releasing and the call of the search.

**Loading.** Today the whole index is loaded at every service start and kept for good. New: loaded in the background when the emoji panel
opens, one index per language, released when neither panel nor search is showing and whenever a pack changes. If the search is opened
before loading has finished, the results appear as soon as it has. The chip words of D-682 are read separately and only for the active
language, as they are needed while typing. Load time and memory are measured on the device before the release.

## 6. English built in, German only from the pack

`app/src/main/assets/emoji_keywords.tsv` is deleted. `app/src/main/assets/en/emoji.tsv` replaces it with the English terms only, about 37 kB
in the APK instead of 98 kB. German comes from the German pack like every other language. Until a user has updated that pack, the search
finds English terms only; the app offers the update because of the higher data level.

## 7. Search

**Languages:** every installed language plus English, regardless of the active one.

**Folding**, for terms and query alike: lowercase, then accents removed ("gruss" = "Gruß", "coracao" = "coração"), plus the letters without a
decomposition: ß→ss, ø→o, æ→ae, œ→oe, đ→d, ł→l, ı→i, and all apostrophe forms to one. With German installed, a query with "ae", "oe" or
"ue" is also tried with a, o, u ("maedchen").

**Order of the results:**

1. the emoji of a chip word that equals the query,
2. a whole term equals the query,
3. a whole word inside a term equals it ("deutschland" in "flagge: deutschland"),
4. a term or a word starts with it,
5. the letters occur inside a word, only from 3 letters on.

Within a step: first the emoji whose name contains the word, then the active language before the others and English last, then dataset
order. Each emoji appears once, at its best place.

**Several words:** every word has to match, the weakest match decides. "herz rot" finds ❤️, which it does not today.

**Inflected words:** if steps 1–4 find nothing, the base form is looked up in the dictionary (`DictionaryStore.readingsOf`) and searched
instead: "glückwünsche" → "glückwunsch". This needs no extra data and helps all languages. Measured on the 10,000 most frequent words with at
least 4 letters: German 1,826 direct hits plus 753, Finnish 1,161 plus 1,625, Turkish 1,968 plus 1,879. The lookup runs off the main thread.

**Skin tone:** one result per family, shown and committed in the tone remembered by the panel, with the same rule as the panel. The
380 emoji with two different tones can no longer be found by search (§1).

**At most 100 results**, since the bar builds a view for each.

A trial of this order with today's CLDR data, without chip words:

| Query | Today | New |
|---|---|---|
| tor | 197, first 😷 | 77, first 🥅 🥍 |
| car | 136, first 🫢 | 83, first 🚃 🚋 🚓 |
| ei | 1,153 | 82, first 🥚 🐣 |
| herz | 250, first 🥰 | 45, first 💘 💝 💖; with the chip word ❤️ |
| gruss | 0 | 3, first 🖖; with the extra words 👋 |

## 8. Missing everyday words

1. **Collect:** for German and English the word lists of this check, extended by the most frequent dictionary words without a hit
   and by greetings, wishes, feasts, feelings and everyday activities. Expected: 150–250 words per language.
2. **Propose:** each word with one to three emoji, as `emoji_extra.tsv`, together with the draft of the chip words, so that the user
   reviews once and not twice.
3. **Review:** the user gets one page per language with word and emoji side by side, grouped by topic, and strikes out or changes
   entries. Only reviewed entries go into the packs.
4. **Other languages:** about 40 terms each ("good morning", "good luck", "happy easter", …) in their `emoji_extra.tsv`, each single word
   checked against the language's dictionary, marked in the file as not reviewed by native speakers.

## 9. Tests

1. Parser: both line types, unknown letter, malformed line, empty file, comment.
2. Search: every step of §7 and its order, folding ("gruss", "coracao", "ISTANBUL" with Turkish ı/i), several words, one-letter query,
   limit, language order, base form fallback, Serbian in both scripts.
3. Tones: one result per family, remembered tone, families without a unique tone form.
4. Data, for every pack and the English asset: each emoji exists in the dataset, no duplicate line, all terms lowercase, no word with mixed scripts,
   all families covered, no duplicate chip word.
5. Packs: install, update and removal with and without `emoji.tsv`; data level 1, 2 and 3; an app that knows only level 2 records 2, and
   the update is offered after its own update. `PackDataLevelPinTest` covers the hosted packs.
6. An installed pack without `emoji.tsv` (German included): English results only, no error.
7. German must not get worse: for a fixed list of queries every base emoji found today by a whole word is still found with the new German pack.
8. `EmojiDatasetAssetTest` moves to the new assets; the full test run.

## 10. Licence

`CREDITS.md`, section "Emoji search keywords": all languages, the fixed CLDR tag, the new builder, the Danish territory names, and that the
data was changed and extended. The section on language packs states that `emoji.tsv` is under the **Unicode License v3**, unlike the
CC BY-SA 4.0 dictionary files beside it. The copyright note is in the file itself, so it travels with every pack.

## 11. Order of work and rollout

1. Commit the plan.
2. Builder, repairs, generated files for all languages; data tests.
3. German and English extra words, reviewed by the user together with the chip words; the everyday terms of the other languages.
   The chip words of all languages come from the work on D-682 and have to be ready before step 6.
4. App code with tests; a test pack for German and one more language; device test.
5. **Agree with the chat that changes the German pack.** Its version goes first; the emoji file is added to its finished archive.
6. All 31 packs in one go: each version plus one, checksums and commit pin with `dictionaries/pack_checksum.py`, catalog.
   No quality ledger entry, as the ledger rates the dictionaries.
7. Books, language contribution guide, version bump, release build. App and packs are pushed together.
8. The chips of D-682 can be implemented in the app; their data is then already in the packs.

The archives total 339 MB, and the round can add up to that much to the repository history. That is why all data, including the
chip words of every language, has to be ready before step 6; anything later means another download for the users.

Users see "update available" for every installed pack. Importing it reads the dictionary in again; learned words stay.

## 12. Device checklist

1. German pack not updated: English words are found, the update is offered.
2. After the update of the German pack: "herz", "gruss", "tor", "ei" give sensible first results, and the new words ("guten morgen",
   "ostern", "Grüße") are found.
3. A second installed language: its words are found while German is active, and the other way round.
4. English words are always found.
5. Skin tone: one result per emoji, in the tone set in the panel, and committed like that.
6. Opening the search right after a restart of the keyboard: no delay, results appear.
7. Removing a pack: its words are no longer found.
8. Typing outside the search feels unchanged.

## 13. Out of scope

No learning of personal search words, no ranking by use, no search while typing in the field, no change of the panel, no
language switch while searching.
