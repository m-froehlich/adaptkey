# AdaptKey — Plan: Multilingual Typing (D-684)

**Status: DONE. Implemented in 1.6.32, device test passed on 2026-12-28. Created 2026-12-23, extended 2026-12-24 by the setting "Fremdsprachige
Wörter", revised 2026-12-28 after a check against the code of 1.6.31. §10 lists what the revision changed.**

Origin: `doc/analysis/feature-gap-vs-mainstream-keyboards.md`, Tier 2, "Multilingual simultaneous prediction". AdaptKey uses exactly one
dictionary per word. Words of other installed languages are protected from autocorrect, but never suggested.

## 0. Summary

- **One setting with three levels, "Fremdsprachige Wörter":** Korrigieren (no protection of foreign words), Akzeptieren (as today,
  default), Vorschlagen (additionally suggestions from a second language).
- **Suggestions only.** The second language contributes at most one chip. It never corrects anything by itself, and its frequencies are
  never compared with those of the active language.
- **Third place in the bar,** marked with the language's short label.
- **A tap on the chip writes nothing** to any dictionary in the first version.
- Learning, English next-word predictions and the y/z swap are left for later (§8).

## 1. Verified current state (1.6.31)

1. **Routing (A-03).** `AdaptKeyService.resolveDict()` picks the dictionary per word. A clearly English context goes to English with
   autocorrect; another foreign context keeps the active language and holds autocorrect back. With a Cyrillic language active, a word can
   go to an installed Cyrillic sibling.
2. **Protection (D-106 (Language Architecture (Installable Languages))).** `CommitPlanner.knownElsewhere()` keeps autocorrect away from
   words another installed language knows with a frequency of at least 50. It is asked in three places: the commit plan, the synchronous
   commit and the preview (`pendingCorrectionCandidate()`). The learning shield (D-494 (Foreign Words Not Learned)) asks it as well.
3. **Near-miss words (D-687 (Foreign Near-Miss Words)), since 1.6.14.** They relax the protection for "bite" or "day". They are only
   consulted when `knownElsewhere()` says yes.
4. **Automatic switch (D-398 (C-23: Language-Switch Threshold)).** `trackSustainedLanguageUsage()` counts in `finalizeAndCommit()` only.
   A chip tap never gets there, so it neither counts nor resets the counter.
5. **Chip tap.** The `NORMAL` branch of `onSuggestionClicked()` cases the word with the active language's engine and calls `learnWord()`,
   which writes to the active language's store. It arms no undo.
6. **Edit costs.** A neighbouring key costs 1; a missing or additional letter, any other letter and a swap cost 2. A completion is not
   an edit and has its own search (`unigramsByPrefix()`).
7. **The bar.** Up to 8 chips by default (C-03, 3 to 10), scrolling horizontally. The later places may lie outside the visible part.
8. **Stores.** Every installed language is loaded. The candidate search runs on background threads: a quick pass per key, a deferred
   pass for the costly searches.

## 2. The setting

Key `d684_foreign_words`, in `settings_dictionary.xml` directly above the automatic language switch. The German labels are agreed; English
proposal: "Foreign words" with Correct / Accept / Suggest.

| Level | Protection of foreign words | Routing and automatic switch | Second-language chip |
|---|---|---|---|
| **Korrigieren** | off | off | off |
| **Akzeptieren** (default) | as today | as today | off |
| **Vorschlagen** | as today | as today | on |

- **Akzeptieren** behaves exactly like today. An unset key reads as this level, so no migration is needed.
- **Korrigieren** is for people who write one language only:
  - `knownElsewhere()` answers no in all places of §1.2. The near-miss rules have nothing left to relax and are skipped.
  - `resolveDict()` always answers the active language with autocorrect on. This includes the Cyrillic siblings (user decision,
    2026-12-28).
  - The automatic switch never fires, and its slider is greyed out. The manual switch works as before.
  - The learning shield is off too: a foreign word the user insists on is learned like any unknown word (user decision, 2026-12-24).
  - Its summary must say plainly that foreign words may be rewritten: "Word" can become "wird".
- The level is part of `PipelineSnapshot` and `CommitPlanKey`, so that a commit never uses a plan made at another level.

## 3. The second language

- Key `d684_multilingual_second`: a picker over the installed languages, visible only at "Vorschlagen".
- Preselected is English unless it is the active language, otherwise the first other installed language.
- If its pack is removed, the choice is kept and stays without effect until the pack is back.
- With no other language installed the level can still be chosen; the row then points to the language packs.
- The choice is not a language switch: layout and active language stay as they are.
- **No chip when the word already goes to the second language's dictionary,** be it as the active language or through the routing. The
  comparison is therefore made with the language of the word (`DictChoice.language`), not with the active language.

## 4. Which word becomes the chip

A pure, JVM-tested policy class decides. The text's detected language plays no part: in "Hast du das meeti…" the context is German, and
that is just the case the feature is for.

**Candidates** from the second language, one of them at most:
- **Completions** of the typed letters, from four letters on.
- **Slips** of cost 1 (one neighbouring key), from four letters on, if there is no completion, neither language knows the typed word and no
  word of the active language begins with it.

**Conditions:**
- The candidate clears a frequency floor on its own language's scale.
- It is neither the typed word itself nor, ignoring case and diacritics, a chip that is already on the bar.
- No autocorrect replacement is pending. A mere change of case is none.
- No other content has taken over the bar, and the field allows suggestions: none in password, login, address and URL fields.
- In incognito fields only bundled words are offered.

**The floor is measured, not guessed.** The texts in `doc/examples/texts/de` are played through letter by letter: on how many keystrokes of
purely German text would a chip appear? The same with English words set into German sentences: after how many letters is the right word
offered? Floor and minimum length are chosen from these two figures before the device round.

**Result (2026-12-28):** four letters and a frequency of 300. The chip then appears on 22 of 859 keystrokes (2.6 %) of German text. Of 48
common English words it offers 28 before they are finished; the German bar already shows the other 20. `SecondLanguageChipTest` keeps
both figures in check.

## 5. The chip in the bar

- **Third place** (user decision, 2026-12-28), or directly behind the last word if there are fewer than two others. The later chips move
  back by one; at a full bar the last one is dropped. The total stays within C-03.
- It is inserted at display time only and never enters `SuggestionController`, so the order of the ordinary words is not disturbed.
- Neutral dimmed tint plus the language's code ("EN"). Not amber, which marks the mini-LLM.
- Completions are searched in the quick background pass, together with the ordinary ones, so that the chip does not push itself in
  later. Slips follow in the deferred pass, which rebuilds the bar anyway.
- The second search must not delay the ordinary words: it stops as soon as the next key is pressed. Its time gets its own log entry.

## 6. The tap

A kind of its own, not the `NORMAL` branch:
- The typed letters are replaced; trailing space and Shift behave as with an ordinary word chip.
- **Casing** comes from the second language's engine: "monday" gives "Monday", and German noun rules do not apply.
- **Nothing is learned:** no word, no word pair, no hyphenated compound. The chain of previous words ends here, as at a sentence start;
  otherwise the next word would be learned as a German pair with the English one.
- The automatic switch is not affected (§1.4).
- There is no undo, as with every ordinary word chip.
- The new kind belongs to `STALE_BAR_WORD_KINDS`, so that a late tap never replaces newer letters.

## 7. Work and tests

1. **Setting:** key, level, picker, effect of "Korrigieren", greyed-out slider, export and import through the existing settings backup.
2. **Chip:** policy, measurement (§4), search, display, tap.
3. **Texts:** all strings in English and every translation, one feature tip at the first chip shown, one entry in the feature overview.
4. **Docs:** spec (A-03, G-01, the settings table, a section of its own), progress, history.

**Tests that must exist:**
- "Akzeptieren": the same commit decisions as without the setting; the existing `veto_en` cases and `CommitPlannerTest` stay green
  unchanged.
- "Korrigieren": decisions as if no other language were installed; no routing, including Cyrillic; no switch; learning works.
- "Vorschlagen": commit decisions identical to "Akzeptieren".
- Policy: each condition of §4 on its own; place three with zero, one, two and a full number of other chips.
- Tap: no write to any store, casing of the second language, previous words cleared, switch counter unchanged.

**Device round before the release:** mixed sentences; how calm the bar is in purely German text; typing speed at "Vorschlagen"; "Word" and
"day" at all three levels; glide typing at "Vorschlagen" (not covered by a test); removing and reinstalling the second language's pack.

## 8. Not in this version

- **Learning from the chip** and the switch for it; both belong together.
- **Next-word predictions from the second language** after a chip.
- **The y/z swap.** The earlier reason was wrong: people used to QWERTZ type "you" correctly on a QWERTZ keyboard. "zou" only happens to
  those used to QWERTY.
- More than one second language; German chips while the second language is active; a sign on the space bar.

**Never:** autocorrect from the second language, one merged ranking of both dictionaries, or learned word pairs across languages.

## 9. Decided: the automatic switch keeps its 0

User's idea (2026-12-28): the slider loses its 0 ("off") and partly merges with the new setting.

**Decision of the user (2026-12-28): the 0 stays,** and both settings only stand together. "Korrigieren" does switch the automatic change off, but it also
gives up the protection. Without the 0 nobody could have the foreign words protected or suggested and still stay in their language, and
that is a sensible wish at "Vorschlagen" in particular. Whoever has the 0 today would moreover have to be moved: to "Korrigieren", which
starts rewriting foreign words, or to a threshold, which starts switching.

## 10. What the revision of 2026-12-28 changed

| Before | Now | Reason |
|---|---|---|
| only words of edit cost 1 or less | completions as well | a missing letter costs 2, so "meetin" would not have offered "meeting" |
| last place, dropped at a full bar | third place | would mostly have been invisible |
| y/z swap in the first version | left out | wrong reason (§8) |
| learning into the second language, with a switch | nothing is learned | smaller first step; the ordinary tap would have written to the active language |
| next word from the second language | left out | smaller first step |
| undo after the tap | none | ordinary word chips have none either |
| compared with the active language | compared with the word's language | otherwise a chip for words that already go to English |
| Cyrillic siblings undecided | off at "Korrigieren" | user decision |
