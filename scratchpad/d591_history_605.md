
## §605 - D-591: the EN colloquial register floors land - 14 lifts + 11 adds with documented floors, the colloquial-floor gate check, en reseed 6 (1.3.47/647)

For the typist: typing English chat now surfaces the words people actually type - `gonna`/`wanna`/
`ok`/`okay`/`really` hold their slots, and `btw`, `idk`, `fyi`, `thx`, `pls`, `y'all`, `omg`,
`haha`, `nope`, `dunno`, `c'mon`, `tbh`, `asap` exist at all. Before this round the bar served
junk for them (`fyi` -> [FBI, Fi, chi], `omg` -> [IMG, OMB, png], `c'mon` -> nothing), and the
typo `realy` silently flipped to `real` instead of `really`.

The round is Q12's EN booking (M11 of `dictionary-quality-next-level.md`), run as Guide §7d's
procedure on the D-583 de precedent, one round small: the census (scratchpad/d591_census.py) put
the EN chat core at ranks 20,900-60,854 against the EN anchor bands (well 18,471 rank 106 /
now 10,526 / very 9,077 / just 5,846 / always 3,552), with btw/idk/fyi/y'all/omg/haha/nope/dunno/
c'mon/tbh/asap missing entirely - §7d rule 1's strongest signal. The chip-approved review list
(scratchpad/d591_review_list.md, Freigabe 2026-11-29): 14 lifts on their existing lines (one entry
per wkey, §7d rule 4 - no renames, the de D-583 precedent kept OK/Lol at their surfaces) with the
junk tags retired to OTHER (OK NOUN,VERB,ADJECTIVE, LOL NOUN,VERB,PROPER_NOUN, THX PROPER_NOUN,
PLs/IMO/BRB/NGL NOUN,OTHER; the PLs->PL lemma link stays fold-valid, the derived OKs/OKing/LOLs
rows keep their lemmas), plus 11 lowercase OTHER adds. Floors: gonna 10,000, okay 10,000,
really 10,000 (the very-band), Wanna/Yeah 8,000, Gotta/y'all 6,000, OK/Kinda/LOL 4,000, the
abbreviation class 3,000/2,000 - harmonised with de's D-583 figures where the same surface lives
there (okay 10,000, OK 4,000). The §7d rule 3 neighbour check measured every silent competitor
under the override bars (really↔rally 30x, gonna↔donna 91x, okay↔kay 68x - all < 100x), and the
D-587 veto interplay reads clean: the raises arm the veto only on surfaces no German word sits
1-edit against; the census went 44 -> 43 victims (THX left the <= 20 band), whitelist intact,
no new Rauschen.

Vorher/Nachher (the D-590 probe pattern over the real provider, scratchpad/d591_vorher_ranks.tsv
/ d591_nachher_ranks.tsv, 28 cases): the ten missing abbreviation surfaces rank 0 -> rank 1
(`thx` 2 -> 1 - the 3,000 floor overtakes the fuzzy giant `the` at 1,781,051); the `realy` case
healed twice over - chip rank 6 -> 2 AND the silent flip turned from the wrong `real` to
`really` (the lift itself fixed a wrong-word silent correction); `nope` lost its wrong `hope`
silent (known words do not correct); the already-present lifts (gonna/wanna/ok/okay/really/pls/
imo/brb/ngl/yeah/gotta/kinda were rank 1 Vorher against weak competition shadows) measured
Vorher = Nachher on rank - they are rot-guards with headroom, not rank movers. The one honest
residual: `yall` surfaces y'all on the bar at rank <= 5 (absent before), but the cost-1
substitution class (Hall 2,935 / tall 510 / the -all rhyme family) stays ahead of the
INDEL-apostrophe surface, and the wrong `Hall` silent flip predates the round unchanged
(Vorher = Nachher) - a one-iteration calibration at floor 12,000 measured the same ranks and
was reverted to the approved 6,000; the D-571 dont->don't chip-first does NOT replicate inside
the -all rhyme family. Typed WITH the apostrophe, `y'all` is known and completes at rank 1.
The DE golden set measured Vorher = Nachher (the full suite green on both variants; the EN-only
probe's `wann` -> Wanna silent does not exist on the device - the DE known-word/veto guards own
that surface).

Anchoring: gate gains the D-591 colloquial-floor check (COLLOQUIAL_FLOORS, 25 surfaces,
fold-insensitive - §7d rule 6's promotion candidate landed) in the en cut, mirrored by
`build_en_dict.py` (now stage 10 in its canonical chain; the de cut untouched). Ledger Q12 en
booked FIRST (21 -> 26, the §7c rule 6 order), then `dictionaries/en/version.txt` 5 -> 6, then
`DictionaryLoader.BUNDLED_DICTIONARY_VERSION` 6 and the catalog stamps (BUNDLED_ENGLISH_QUALITY
26, BUNDLED_ENGLISH_CORE_MISSING {Q07} - only the Q07 individual-fixes class remains open for
en). Evaluation rot-guards in `EnglishDictionaryQualityEvaluationTest`: the floor map, the
rank-1 completion class, the realy/nope silent heals, the y'all pins. Gates PASS both cuts
(de `--capitalises-nouns`, en `--lang en` with colloquial holes 0), verify PASS
(en/dict.tsv sha256 ff5d38ad0061ad2b6f74d4cba78978dcf7b00b7c50b412fc05f86731d820e6ab, 88,744
rows), full suite 2,062 per variant (4,124) green. Bump 1.3.46 -> 1.3.47 (646 -> 647); release
APK sha256 fb8cca959c24368fcceca8766f8b00048d493bbd1da56af6f1e18b7e47ebf394 (37,132,532 bytes).
No pack (EN is bundled), no catalog entry change - the reseed rides the app update (M8 pin).
Device surface, for the next device cycle: type `fyi`, `omg`, `btw`, `asap` (rank-1 completions
where junk chips stood), `realy` (silent `really` now), `yall` (y'all on the bar), `thx`
(rank 1, ahead of `the`), and the English dictionary line in the packs screen showing `v6 · Q26`.

