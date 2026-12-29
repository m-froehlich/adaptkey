# AdaptKey — Plan: Emoji Chips in the Suggestion Bar (D-682)

**Status: DONE — created 2026-12-23, revised 2026-12-29 after a check against the bundled data and the code. On the
user's Go of the same day the lists of all languages, the app code and the tests were written, and the user confirmed the chips on the device,
including the rule of decision 4, and approved the German and the English list. Released with the packs of `multilingual-emoji-search.md` in version 1.6.37 (`AdaptKey-History.md`, §723).**

Origin: the Tier-2 row "Emoji chips in the suggestion bar" in `doc/analysis/feature-gap-vs-mainstream-keyboards.md`
("useful", not "everyone expects it"). It rests on parity with Gboard and SwiftKey; there is no user request for it.

## 1. Motivation

An emoji needs a mode switch today: open the panel, find it, tap, return. A chip offers the fitting emoji at the moment the
word is written: "danke" → 🙏. It stays offline and needs no new permission.

## 2. What the check of 2026-12-29 found

The first version looked up the typed word in all search terms of `app/src/main/assets/emoji_keywords.tsv`. Search terms are
made for finding an emoji, not for proposing one:

- About 15 % of the running words of German text (weighted with the counts of `dictionaries/de/dict.tsv`) have a hit; 95 of the
  500 most frequent words. Many are nonsense: die 🎲, war 🥷, hat 🤠, was 🤌, morgen 💖. One cause is that German and English
  terms are merged into one list.
- "Grüße", the old lead example, has no hit; "Gruß" gives 🖖; "Katze" gives 😺 😸 before 🐱.
- The bar holds up to 8 words (C-03) and scrolls. A chip behind all words is often outside the visible part.
- The panel's tap (`commitEmoji`) finalizes the word and appends the emoji; the first version described the same tap as
  replacing the word.
- The first version stored one emoji per word but wanted to offer two.

## 3. Decisions (2026-12-29)

1. **A curated word list instead of the search terms.** About 480 words in German, 420 in English and 180–300 in the others, each with exactly one emoji that is an
   obvious match. Function words and ambiguous words stay out. Inflected and common forms are listed explicitly
   ("Grüße", "Glückwunsch", "Glückwünsche"). The search terms may serve as raw material, never as the list.
2. **All pack languages at once, but only the active one at a time** (user's decision 2026-12-29). Every language gets its list
   with the first release. A word of another language never gives a chip. A pack without chip words, such as one that has not been
   updated yet, shows none.
3. **One chip at a fixed, visible place:** the third place, or directly behind the last word if there are fewer than two words.
   It counts towards C-03, so at a full bar the last word gives way. It never takes the first or second place.
4. **The space decides what the tap does** (user's proposal after the first device test, 2026-12-29):
   - Before the space the emoji replaces the word: "danke" → "🙏". The word is not learned. Backspace brings it back, at once or with
     two fast taps, as set for corrections (D-348); with two taps the first one only deletes the emoji.
   - Directly behind the space the chip is there as well, and the tap appends the emoji: "Danke " → "Danke 🙏". What counts is the word in
     the text, so a corrected word or one taken from the bar has its chip too. The next letter ends it.
   - A glided word counts as unfinished until the space. No space is added behind the emoji, except before a following word.
5. **Trigger:** the whole typed word equals a list entry, ignoring case. No prefix, no part of a word, no unfolded umlauts.
   Glided words count like typed ones.
6. **No chip** while an autocorrect replacement is pending; beside clipboard chips, saved credentials or a confirmation that takes
   over the bar; during emoji search, cursor control and proofreading; in password fields and fields without suggestions; with the
   setting off. Incognito fields keep the chip, but the tap is not counted for the favorites there.
7. **Skin tone:** the list holds the base form; the chip shows the tone remembered by the panel.
8. **Setting:** one switch, default on, beside the switch for the verbatim chip (key `d682_emoji_chips`, next free C-number, C-33 as
   of 2026-12-29). Default on holds only because the list is curated.
9. **Tip:** one feature tip after the first chip, following the pattern of D-619.

10. **The list lives in the language pack** (user's decision 2026-12-29), in the same new file as the emoji search terms but marked
    apart from them: many terms for the search, few unambiguous words for the chips. English stays compiled in, like the English
    dictionary. The file format is defined in `multilingual-emoji-search.md`, section 3. The trigger only gets a map from word
    to emoji.

## 4. Design

- `emoji/EmojiChipWords.kt` (new, pure): turns the chip words of the pack's emoji file into a map with lowercase keys. Unlike in the
  search, accents count. A word that occurs twice is an error in the data test.
- `suggestion/EmojiChipPlacement.kt` (new, pure): inserts the chip at its place and keeps C-03.
- `suggestion/EmojiReplacement.kt` (new, pure): what Backspace does after a replaced word.
- `suggestion/SuggestionController.kt`: `Kind.EMOJI_CHIP`.
- `AdaptKeyService.kt`: the lookup and the conditions of decision 6 in `showSuggestions()` and for the glide chips
  (`showGlideChips()` builds its own list); the tap; the reload when the active language changes. The tone lookup of
  `emoji/EmojiPanelView.kt` moves to a shared pure function.
- The list is loaded in the background; until then there is no chip.
- Settings, tip and an entry in the feature overview behind the emoji panel (user's request), in every UI language.

## 5. Out of scope

No emoji for words further back than the last one, no prediction from the sentence, no learning of personal word–emoji pairs, no change
to the emoji search itself.

## 6. Tests

1. List: every emoji exists in `app/src/main/assets/emoji_dataset.tsv`, no duplicate word, lowercase, one word per entry.
2. Noise: known traps such as "die", "war", Serbian "тако" or Greek "πάντα" are in no list.
3. Trigger: whole word only, any case, unknown word, language without a list.
4. Placement: 0, 1, 2 and 8 words; C-03 at 3 and at 8.
5. Bar and tap: every condition of decision 6; the tap before and behind the space; Backspace in both settings; favorites counted, but not
   in an incognito field.
6. Setting default, tip shown once, `UiLocaleConsistencyTest`, the full test run.

## 7. Order of work

1. Done: the lists of all languages as `dictionaries/<code>/emoji_chips.tsv`, `<word>\t<emoji>` per line. German and English are written
   by hand and approved by the user (2026-12-29). The other 30 consist of about 30 everyday words each and of CLDR emoji names that are a single word,
   stand in the language's dictionary and are not among its 200 most frequent words. Every list was read through, and words with
   another common meaning were struck out (Serbian "тако", Danish "får", Finnish "voi"). No native speaker has checked them.
2. The multilingual emoji search with its pack file (`multilingual-emoji-search.md`). The lists of step 1 must be ready before its
   packs are built, otherwise users download every pack twice.
3. Done: implementation with tests.
4. Books (spec, progress, history), version bump, plan moved to done.

## 8. Device checklist

1. "Danke" → 🙏 visible without scrolling; the tap gives "🙏", and Backspace brings the word back as set. With a space first: "Danke 🙏".
2. Ordinary text of a few sentences: chips are rare and fit. "die", "war", "hat", "was" show none.
3. No chip in the middle of a word, with a pending autocorrect, beside a clipboard chip, or in a password field.
4. English words show no chip while German is active, and the other way round.
5. The skin tone follows the panel; the switch turns the chips off; typing feels unchanged.
