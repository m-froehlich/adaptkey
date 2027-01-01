# AdaptKey — Plan: Sound-Alike Letters (D-724)

**Status: DONE. Implemented in 1.6.67 for all six languages of group A, confirmed on the phone on 2027-01-01. §9 records what was
measured and where the implementation differs.**

Origin: the user was unsure whether "Fiskus" is spelled with c or k, typed "Fiscus" and hoped for autocorrect. Only a chip
far to the right appeared. Proposal: treat c and k as close letters without asking the mini-LLM, similar to umlauts.

## 0. Summary

- A language can declare pairs of letters that **sound alike**. Swapping such a pair in an unknown word costs 1, like a
  neighbouring key, instead of 2.
- It is a general feature that each language **books** in its `LanguageRules`. The first pair is c/k, the first language is German.
- Four rules keep it free of contradictions (§2): cost 1 and not 0, frequency decides a tie, unknown words only, booked per language.
- No new setting, no mini-LLM needed, no dictionary change.

## 1. Verified current state

1. **Cost.** Umlauts are folded before the comparison and cost 0. A neighbouring key costs 1, any other substitution 2
   (`DictionarySuggestionProvider.correctionCost()`). c and k are not neighbours on any Latin layout used here.
2. **Confidence.** "Fiskus" (frequency 42, noun) at cost 2 is held to the bar of the names (D-611) and scores 0.42: enough for a
   chip (0.30), not for a silent correction (0.75 at MEDIUM). At cost 1 it scores 1.0.
3. **First letter.** `candidateFirstChars()` searches the typed letter, its neighbours and its umlaut variants. For "Cabel" the
   words with k are never looked at: "Kabel" is not even a chip, and "Fabel" is applied silently.
4. **Tie-break.** At equal cost `literalDistance()` decides before frequency. "Fiscus" also has the neighbouring-key candidate
   "Fischs" (frequency 7, u/h).

## 2. The four rules

### Rule 1 — cost 1, not 0

The swap costs as much as a neighbouring key (`ADJACENT_SUB_COST`). It is not put into `DiacriticFolding`: at cost 0 it would beat
every neighbouring-key slip, e.g. "cront" would become "krönt" instead of "front". Two swaps, or a swap and a neighbouring key,
cost 2 and stay in reach.

### Rule 2 — frequency decides a tie with a neighbouring key

`literalDistance()` counts the swap as 1 as well. Otherwise "Fischs" wins over "Fiskus" and the original example stays unsolved.
"Cragen" still becomes "Fragen", as it is more frequent than "Kragen". Because both now tie, "Kragen" should become one of
`Correction.alternatives`, among which the mini-LLM may choose by context (D-698) where it is active.

### Rule 3 — unknown words only

A word the dictionary knows, learned words included, is never replaced because of a sound-alike pair. Pairs such as Carl/Karl, Club/Klub and
cm/km are mostly safe through A-01 already, but its frequency-ratio exception would otherwise fire, e.g. "Sikh" -> "sich".
For a known word the swap therefore keeps cost 2.

### Rule 4 — booked per language

`LanguageRules` gets a function that returns the language's sound-alike pairs, with "none" as the default. The engine knows
neither German nor c/k. A language books the feature by overriding the function, as with `llmChoosesCorrection()` and
`correctsForeignNearMisses()`. Returning pairs instead of a yes/no lets a language book other pairs later. Which languages
should book c/k: §3.

## 3. Which languages benefit

Throwaway simulation on 2027-01-01 over all 29 Latin-script dictionaries: swap one c/k in up to 500 words per direction
(frequency >= 20, result unknown), then correct with and without the feature. It has no context, no mini-LLM, no verb or
form protection and no blacklist, so the numbers compare variants and do not predict the app's exact rates.

**The repair works technically everywhere**: the share of right silent corrections rises and that of wrong ones falls in every
language. This only says that the mistake would be repaired, **not** that people make it. That depends on
whether both letters can stand for the same sound, which is a linguistic judgement:

| Group | Languages | Assessment |
|---|---|---|
| A: both letters are common for the same sound | German, English, Dutch, Danish, Norwegian, Swedish | real uncertainty, mostly in loanwords and names; book |
| B: same sound, but one letter is rare | French, Spanish, Portuguese, Italian, Romanian (k rare); Finnish, Estonian (c only in foreign words); Tagalog (c mostly in Spanish words and names) | seldom needed, little risk seen; candidates for later |
| C: the letters stand for different sounds | Polish, Czech, Slovak, Slovenian, Croatian, Bosnian, Hungarian, Lithuanian, Latvian, Turkish, Azerbaijani, Indonesian, Malay | do not book: věc/věk, can/kan, cari/kari are different words |
| C: c practically only in "ch" | Uzbek, Swahili | do not book |

Measured for group A (silent corrections, before -> after):

| Language | c typed for k: right | wrong | k typed for c: right | wrong |
|---|---|---|---|---|
| German | 14 -> 91 % | 6 -> 2 % | 5 -> 48 % | 14 -> 5 % |
| English | 16 -> 80 % | 26 -> 7 % | 25 -> 93 % | 6 -> 2 % |
| Dutch | 34 -> 92 % | 11 -> 5 % | 22 -> 93 % | 3 -> 1 % |
| Danish | 46 -> 98 % | 9 -> 2 % | 43 -> 93 % | 12 -> 3 % |
| Norwegian | 41 -> 96 % | 10 -> 3 % | 38 -> 88 % | 16 -> 4 % |
| Swedish | 33 -> 96 % | 10 -> 2 % | 38 -> 92 % | 8 -> 3 % |

Ordinary neighbouring-key slips hardly suffer: at most 2 of 1,500 per language got worse, in German 3 of about 14,800.

**Recommendation:** build it generally, book German first, then the other five languages of group A once §6 is passed for each.
Group B only after that, on demand.

## 4. Implementation

1. **Pairs.** A small type in the `suggestion` package holding unordered letter pairs, answering "do these two sound alike?" and
   "which letters sound like this one?", with an empty instance. `LanguageRules` gets the function of rule 4, `GermanRules` books c/k.
2. **Cost.** `correctionCost()` and `literalDistance()` take the pairs to apply as a parameter. Callers pass the language's pairs or none:

   | Caller | Pairs | Reason |
   |---|---|---|
   | `bestCorrection()` | only if the token is unknown | rule 3 |
   | `fuzzyNeighbours()`, `wideFuzzyNeighbours()` | only if the token is unknown | the bar must agree with autocorrect |
   | `neighbouringKeyWords()` | none | it promises neighbouring keys and serves the chip of the second language |
   | `foreignNearMisses()` | none | otherwise it would lift the protection of foreign words (D-687) |
   | `computeCompetingLowercaseWord()` | none | its token is a known word |

   `neighbouringKeyWords()` is built on `fuzzyNeighbours()`, so the latter needs the choice as a parameter.
3. **First letter.** If the token starts with a letter of a pair, `similarWords()` also searches the token with that letter swapped,
   in that letter's own bucket. This goes through a second `correctionCandidates()` call, as a token's own bucket is not capped.
   Adding k to `candidateFirstChars()` would cap it and also shrink the share of the neighbouring keys.
4. **Unchanged.** `CorrectionConfidence`, its thresholds, `FIRST_KEY_NEIGHBOUR_BONUS` (real neighbouring keys only), the protection of
   plausible inflections, the acronym rule, the blacklist, the veto of foreign words and the mini-LLM brake (D-695).

## 5. Risks

- **English words in German text.** "fiction" would become "Fiktion". Words with an English frequency of at least 50 are protected by the
  veto as long as no exception lifts it. Of the rarer ones with c or k that German does not know, about 0.7 % are newly
  rewritten ("confetti" -> "Konfetti"), usually to the German spelling of the same word.
- **Unknown names with c or k** could be rewritten silently to a similar known word. Not measured yet, see §6.
- **Speed.** Tokens starting with c or k search one more uncapped bucket; k is a large one in German.

## 6. Tests and acceptance

Unit tests:

- "Fiscus" -> "Fiskus", "Cabel" -> "Kabel", "Kampus" -> "Campus", "direct" -> "direkt" silently at MEDIUM; "Caffee" -> "Kaffee".
- Rule 1: "cront" stays a slip of "front". Rule 2: "Fiscus" does not become "Fischs"; "Cragen" has "Kragen" among its alternatives.
- Rule 3: "Sikh", "Carl", "Club", "Klub", "cm" and a learned word with c stay.
- Rule 4: with a language that books nothing, every result is as before.
- `neighbouringKeyWords()` and `foreignNearMisses()` return the same as before for words with c and k.

Evaluation, per language to be booked:

- the existing evaluation tests (German: `GermanChatEvaluationTest`, `SplitEvaluationTest`) show no new wrong silent correction;
- the simulation of §3 is repeated against the real provider instead of the replica;
- names with c or k from the other dictionaries that the language does not know: count and review the silent rewrites. If there are
  too many, such words get only a chip when typed with a capital in mid-sentence, for languages that do not capitalise nouns;
  for German a different safeguard has to be found.

On the phone: the examples above, and typing words with c and k at the start feels as fast as before.

## 7. Steps

1. Pairs, rule 4 and the cost parameter with unit tests, German booked.
2. First letter search.
3. Evaluation for German, including names; then a build for the phone.
4. Evaluate and book English, Dutch, Danish, Norwegian and Swedish.

## 8. Not part of this plan

- **v/w and v/f.** They sound alike in a similar way, but in the user's experience they do not cause this kind of uncertainty about
  the spelling. Decided on 2027-01-01: they are not to be booked.
- **c/q in English.** Noted for the record only, not a work item (user, 2027-01-01): the two can stand for the same sound in English as
  well, but it is unknown how often English speakers really confuse them. Nothing has been measured.
- **Other pairs.** d/t has far more real word pairs in German (Rad/Rat, seid/seit). Each pair needs its own measurement.
- **Groups of letters** such as ph/f, ck/k or z/c ("Cirkus"). ck/k is a missing letter, not a swap.
- **Completions while typing.** "consequen" does not yet offer "konsequent"; the correction starts once the word is nearly
  complete. A possible follow-up next to the prefix variants of D-328 and D-453.

## 9. Result (2027-01-01)

All of §7 is implemented, with German, English, Dutch, Danish, Norwegian and Swedish booked. Measured with the real
`DictionarySuggestionProvider` and the real dictionaries, without context, mini-LLM and form layer; silent corrections, 700 words each:

| Language | c typed for k: right | wrong | k typed for c: right | wrong | slips worse |
|---|---|---|---|---|---|
| German | 17 -> 90 % | 5.4 -> 1.1 % | 5 -> 51 % | 13.4 -> 4.4 % | 0 of 3,000 |
| English | 17 -> 81 % | 24.4 -> 8.4 % | 25 -> 94 % | 5.5 -> 1.1 % | 0 of 3,000 |
| Dutch | 34 -> 92 % | 10.8 -> 4.2 % | 23 -> 92 % | 2.2 -> 0.7 % | 0 of 3,000 |
| Danish | 42 -> 97 % | 6.8 -> 1.5 % | 45 -> 94 % | 9.5 -> 2.7 % | 0 of 3,000 |
| Norwegian | 47 -> 96 % | 8.4 -> 2.0 % | 38 -> 88 % | 15.7 -> 4.8 % | 0 of 3,000 |
| Swedish | 34 -> 96 % | 7.2 -> 1.8 % | 37 -> 92 % | 8.2 -> 2.1 % | 1 of 3,000 |

**Names.** Words with c or k tagged as a name in at least two other dictionaries, unknown to the language and not protected by English:

| Language | names | rewritten before | newly or differently rewritten |
|---|---|---|---|
| German | 10,415 | 652 | 40 |
| English | 11,184 | 863 | 81 |
| Dutch | 3,961 | 276 | 19 |
| Danish | 8,773 | 1,532 | 116 |
| Norwegian | 7,249 | 915 | 92 |
| Swedish | 5,767 | 602 | 52 |

That is 0.4 to 1.3 %, small next to what autocorrect rewrites anyway, so the safeguard of §6 was not built. Common names are among
them though: in Norwegian "Nick" -> "nikk", "Scott" -> "skott", "Marcus" -> "markus". The more lasting remedy is adding such names to the dictionaries.

Differences from the plan: the evaluation stays as `SoundAlikeEvaluationTest` with 150 words per direction; the count of names and slips was
a one-off. `cabel` keeps "Fabel" in `foreignNearMisses()`, as f is a real neighbour of c.
