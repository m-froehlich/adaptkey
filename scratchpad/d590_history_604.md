## §604 - D-590: the chip-only lemma-family inheritance lands - rare-but-real inflected forms inherit a damped share of their lemma's ranking frequency in the completion paths (β 0.1, cap 5,000, fold-equal-exact and fuzzy pools guarded), the silent paths stay own-frequency-based by construction (1.3.46/646)

For the typist: while typing a rare inflected form of a common word ("Universitä...", "Oktobe...",
"Rahme..."), the form itself now surfaces near its family instead of losing the bar's head slots to
unrelated mid-frequency completions - the §4-2 counterpart of D-589's purge, exactly as decided:
the tail went out (D-589), the real forms are served at runtime (this round). Nothing is minted,
nothing silently rewritten, no curated chip moved.

The mechanism: a `chipScore`/`chipScoreWithPrefixDistance` completion-scoring root in
`DictionarySuggestionProvider` beside the existing `score` family - `max(own, β · F(lemma))` with
β 0.1, applied to the prefix-completion paths (literal scan and the D-328/D-453 escalations) and
the D-116 compound reconstruction. Deliberately NOT inherited: the fuzzy pools (D-12/D-117 keep
the plain `scoreWithCost`), fold-equal exact surfaces inside the completion pool
(`extraLength == 0`, the D-558 case-rewrite slot keeps its own frequency), and the silent paths
(`bestCorrection`/`diacriticRestoration` - the plan pins "stille Korrektur bleibt
own-frequenz-basiert"; `CorrectionConfidence` untouched). Guardrails per the plan: no inheritance
across a PROPER_NOUN family, never across a self-link, and the inherited share is capped at
5,000 - below every curated register floor (the D-583 contraction floors sit at 6,000, the chat
floors at 15,000), so inheritance alone can never leapfrog a curated floor. Cost: the extra
`entryOf` lookups are gated behind the cap check, so high-frequency candidates pay nothing.
β/cap are documented as considered starting points in the same "not yet device-tuned" class as
FUZZY_COST_DECAY/PREFIX_LENGTH_DECAY - retunable in the M2 harness alone.

The calibration earned its keep, twice: the first cut (cap 10,000, inheritance in every chip path)
measured clean on the new category but cost the curated contraction surface one slot - the
everyday noun `Macht` (4,839, lemma `machen`) inherited ~9,386 and pushed the curated chip
`mach's` (6,000) out of the @3 band for typed "machs". The cap went to 5,000; the second cut still
moved two contraction cases, now via the links' junk class: the fold-equal exact variant `Machs`
(own 20, lemma `Mach` 3,000) jumped the typed surface itself over `mach's`, and the fuzzy
neighbour `Siebs` (18, lemma `Sieb` 3,644) crossed `sieh's`. Both fixed structurally, not by
thresholds: inheritance lives in the completion paths only and keeps its hands off what was
actually typed (S-02/D-558 own that slot). Final measurement: every existing floor Vorher =
Nachher byte-exact (greeting 96% @1, particle 100%, gap_lexicon 100%, compound 75/91/100,
contraction 20/70/90, contraction_case @3 100%, chip_pin 100% @1, silent typo_chat recall 0.68
precision 1.00, typo_common 0.78/0.70, silent_pinned 2/2, silent_off 2/2, safe_known 46/46,
veto_en 8/8, blacklist_waiver 2/2, umlaut 10/10, nextword_chat @12 100%), and all seven D-590
guardrail unit tests pin the shape (lift, PROPER_NOUN guard, cap, fold-equal-exact guard, fuzzy
guard, unlinked and self-linked no-ops).

The honesty finding of the round: the plan's own example `kämen` (52) carries NO lemma link -
the D-586/D-589 data rounds depleted exactly that example (its §0 wording predates both). The
mechanism reads the D-412 column as the data ships it (the D-568 no-minting lesson); an unlinked
row keeps its own ranking, and `kämen` measured Vorher = Nachher (typed "kämen": `kamen` 4,198 at
fold-equal cost 0 still outranks it, 52). The remaining lever is a small link-completion data
round (a review-list round, Pack 61-window): it would activate the kämen-class flips without any
code change (inherited 0.1 × 4,825 = 482 > 42). Not booked as debt - recorded as the next data
round's cheapest win. The same link-junk class that shaped the guards (`kriegen`→`Krieg`,
`lebst`→`Leben`) is that round's second work item: inheritable links deserve a hygiene pass before
any future β raising.

Measured (probe over all 38 linked low-own candidates with lemma freq ≥ 5,000, own ≤ 200, typed
as the word minus its last two characters): 15 rank up, 0 rank down; the movers are
Universitäts 5→2, Endes 5→2, Rahmens 3→2, Entwicklungs 3→2, Oktobers 5→3, Novembers 4→3,
Bereichs 4→3, Standes 9→5, Hallos 7→4, gehöre 9→6, lebtet 5→4, lebtest 5→4, Meisters 7→5-class.
Golden set 241 → 252: the new `lemma_family` category (11 chip cases, the movers) measured
18% @3 Vorher → 63% @3 Nachher, @12 27% → 100%, floored at 45% @3 with headroom.

Round shape: pure code - no dictionary data, no pack, no reseed, no catalog change (M8-pin n/a),
no ledger booking (Guide §7c rule 7, named: the inheritance ships to every language equally and
never differentiates packs; the linked-family masses are each pack's own future Q-work). Gates
PASS both cuts (de `--capitalises-nouns`, en `--lang en`), full suite green (both variants).
Bump 1.3.45 -> 1.3.46 (645 -> 646), release APK rides the bump commit. The D-589 followup's booked
observation (the completions-less gibberish chip fallback surfacing rare nouns, dakne-class) is
measured unchanged by this round - `danke` (15,000, unlinked, ≥ cap) never enters the inherited
pool and stays held by the same chip-offer threshold as before; the gap's home remains the M2
constant-tuning class (chipOfferThreshold), not the lemma pass.

