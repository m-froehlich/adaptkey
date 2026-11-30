## §600 - D-586: the DE confusables audit lands - the QWERTZ scan's 658 silent pairs healed to ZERO outside the curated blacklist, 521 rare sides raised to their ceil(safeFreq/75) floor, 112 junk rows out, the gate grows the D-586 invariant, de pack 59 built byte-verified and pushed with the user's git push (Q10 de 34 -> 37)

The plan's M6, the EN D-573 precedent transferred to German. The scan (confusables_scan.py,
scratchpad/d586_analyze.py) over the post-M5 de dict on the QWERTZ grid found 3,930 candidate pairs
at or above the chip-offer bar; **658 of them sat at or above AGGRESSIVE's own auto threshold
(0.70, read from AutocorrectAggressiveness - the strictest silent bar)**: 630 distinct rare sides
whose typing could be silently rewritten by EVERY aggressiveness level - the D-330 dein/sein false-
positive class at dictionary scale (`werfen`->`werden` at score 0.96, `uns`->`und` 0.76,
`hab`->`gab` 0.77, `fass`->`dass` 0.98, `liebt`->`liegt` 0.83, `Zelt`->`Zeit` 0.96, `Grippe`->
`Gruppe`, `Abteil`->`Anteil`, `Jaguar`->`Januar` for all four forms, `wen`->`den`/`wem`->`dem`/
`wessen`->`dessen` at 1.00). Word by word (all 630, the full list is scratchpad/d586_review_list.md,
chip-approved 2026-11-29):

Raise (521 rows net): every real German word, real flexion and real/plausibly-typed proper noun
(DE keeps names as a class - the Anna/Karl/Berlin precedent, unlike EN's M11 purge) lifted to at
least ceil(safeFreq/75) over its worst silent partner - the ratio drops to <= 75, the known-word-
override score to <= 0.695, below every level's auto bar; the bump is capped at ~1.33% of the
rival by construction. The chat-critical winners: werfen, uns, hab (the D-583 register floor,
protected instead of sacrificed), fass, heben, küssen, liebt, sehe, schob, harte, wich, seht,
gebt/lädst/denkst/triff/wirf/rann/schrien/sahst/wagst/lebst/hebst - the genuine freq-1 verb forms
raise too (M9's purge list will re-examine them at their new floors; the D-586 gate invariant
keeps the whole class honest either way), and the register floors ey/eig/eins/wa/et are protected
by the same formula - the value D-583 added is kept, its silent-overwrite risk killed. Names of
any obscurity raise (Ense/Wyhl/Brieg/Rur places, Mao/Juno/Worf/Sith/Rohan fictional and real) -
removal is for junk, not for real nouns.

Remove (112 rows, incl. 2 transitive lemma drops): the reviewed junk classes - tokeniser/keyboard
fragments (ck, dx, ln, lm, ij, con, aut, bie, ser, det-class), EN strays (the headline `on` at
freq 1085 and `do` at 437 sitting in the GERMAN dictionary, his, well, feet, bare, Kitchen/
Processor/Methods/Meet/Week/Loo/Blur/Rolls-class), archaic spelling variants (saz, dah, Rauh,
Sunne, Ehr, Magia, Turk), unattested rows (Reide, Dunge, Schucht, Gele, lassem), and the minted
WRONG verb forms (gehr, gort, begannt, befundet, beggingt, verlauft, erring, grifft, gegrenzt -
conjugation artefacts that are not German at any frequency); `nit` (dialect spelling) removed
because its cure would have ranked a dialect form above standard words. Three encoding misses
were caught by the apply loop's own verification and healed as removals: def/det/res were
mis-encoded as raises, which put `def` at freq 13,390 - exactly the junk-in-the-top-ranks
distortion D-573 rejected; the cascade victims (dev/ref/ges/tes, dragged up by def's raise)
reverted, `ugs` (dragged by uns's legitimate raise) removed in the fragment class. The removals
orphaned 7 junk bigram rows (on->the, ver->di, rolls->royce, res->publica-class) - dropped, the
D-584 sibling hygiene stays at zero.

Verification: the re-run scan finds ZERO pairs at or above 0.70 outside the curated blacklist -
`GermanRules.bundledConfusablesBlacklist()` stays exactly {due, sue, ddr, aks} (due is the only
one of the four that is a dict row; its pair is cured by the BUNDLED blacklist seeding, the EN
D-573 policy verbatim; sue/ddr/aks are unknown-path words). The chip-only band 0.30-0.70 stays
the accepted residual (3,753 pairs - an unwanted chip is ignorable, S-01's philosophy; healing
it fully needs ratio <= 6.45 bumps, measured as grossly disproportionate in EN). The gate grows
the D-586 invariant (de cut): the confusables scan runs inside quality_gate.py under
--capitalises-nouns - zero silent pairs outside the mirrored four-word set, which
LanguageRulesTest now pins as EXACT equality (the gate's Python mirror and the Kotlin set cannot
drift silently). EN's zero stays pinned where D-575 put it (its own evaluation test).

Golden set (the M2 harness): 28 new cases (210 -> 238). Calibration measured then pinned:
`aks` stays UN-corrected at the spec default - the unknown-path confidence for aks->als sits
below MEDIUM's bar (unlike dur->dir), the FP-free direction, pinned no_silent with the named
pointer to M7's confidence work; `kannen` (the rare Kannen form) is neither diacritic-restored
(the known-word early-return) nor overridden - no_silent; `konnen`->`können` was already pinned
(umlaut). The 26 headline pins (werfen, uns, hab, gebt, wen, wem, liebt, küssen, heben, wessen,
wich, sehe, zelt, grippe, abteil, seife, jaguar, karo, paria, studis, dings, ey, eig, eins, wa,
et) grow safe_known 19 -> 47 - all exact-clean. Every existing floor measured unchanged
(Vorher = Nachher, as expected for a risk round: greeting 96% @1, particle 100%, contraction
20/70/90, silent typo_chat recall 0.68 precision 1.00, nextword_chat 100% @12) - the audit kills
risk, it does not move ranking.

Side findings documented, not fixed here: `siebst`/`siebtest` sit at freq 1520 as minted WRONG
forms (safe sides, no silent risk - a future cleanup round's rows); lemma_check's chain check
FAILs on HEAD already (genervt->nerven->nerv class, 3 chains - pre-existing, not this round's);
the `waer`->`war` folded-cost-0 false positive stays the documented M5/M7 material (a deletion,
not a substitution - outside the scan's class by construction).

Ledger: Q10 booked de (- -> x, de 34 -> 37; the core reference widens - DEFAULT_CORE_MISSING
gains Q10, Greek's partial set gains it, en unchanged: its Q10 booked at D-573). Catalog de
59/Q37. version.txt 58 -> 59; the pack built byte-verified (dict + bigram + hints + version 59,
zip sha256 0da83048a7b3e708d4272757d28e677ab7ae9d0c62d6ff6e4b645f68ece2ab17) - the hosted archive
is the repo's own language-packs/ raw URL, so the user's git push IS the hosted push (the D-580
lesson, in-round). Gates PASS both cuts (de --capitalises-nouns now WITH the D-586 invariant, en
--lang en). quality_score.py --check OK. Golden set green. Full suite 2,047 green (2,046 + the
D-586 exact-blacklist pin).

Deployment: version bump 1.3.41 -> 1.3.42 (641 -> 642), the round's concluding bump - the catalog
de 59/Q37 and the gate/test code ride the build for the device glance; release APK sha256
6395fa59227603995dbacf3c2098b14709b83086d7d8d9af075e3e3b1741f135 (37,132,408 bytes). The pack
push happens through the user's own git push (no separate hosting step).
