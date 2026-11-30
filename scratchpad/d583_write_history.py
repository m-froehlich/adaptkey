import io

entry = """
## §592 - D-583: the German messaging register + contractions land - the plan's biggest visible lever, measured end to end (de pack 57, Q08 + Q12 booked de 26 -> 34)

The register round (plan `dictionary-quality-next-level.md` M3), executed 2026-11-28 as de pack 57
after the user's chip call widened the catalog (wave 2): 213 curated actions over
`dictionaries/de/dict.tsv` (189,592 -> 189,698 rows, +106 new surfaces / +107 register lifts), all
under the one-surface-per-wkey policy - case-colliding candidates (Hallo, Mal, Bitte, Super,
Moment, Meins, Kriegen, GiB, Mach...) are lifted on their existing line with the OTHER register
tag appended (the danke NOUN,VERB,OTHER precedent), never as a second surface; the known
Lemma-pointer finding stays documented for M10, untouched here (kriegst/kriegt/kriegte/gekriegt
carry lemma Krieg). Content: greetings/closings (danke 49 -> 15,000, bitte 472 -> 15,000,
tschuess 10,000, ciao/moin/servus/dankeschoen 6,000, Gruesse 18 -> 4,000, Gruss 55 -> 2,500),
reactions (okay 10,000, super 275 -> 4,000, krass/nice/sorry/wow 2,500, cool/toll), lachen/
interjections (haha 2,500 + hahaha/hehe/hihi/lol/omg/hm/hmm/ohje-class 1,500/1,000), pronouns
(ich -> 15,000, du -> 12,000, wir -> 10,000, mich/mir/dich -> 8,000, uns/euch -> 6,000; dir's
12,713 held), particles (Mal 4,147 -> 8,000 +OTHER, Halt/Moment/eh/eben/wirklich/gestern -> 4,000,
eigentlich/vielleicht/irgendwie/gleich/genau/klar/echt -> 3,000), abbreviations (lg/mfg/vllt
1,500, hd/hdl/ka/kp/ild 1,000), colloquial verbs (kriegen family, mach 220 -> 3,000 + gib via
GiB 95 -> 3,000, chatten/klicken families rescued from freq-1 ahead of the M9 purge, checken/
zocken/chillen/labern/googeln/simsen/spammen/mailen/nerven/meckern/daddeln families with
lemma-linked forms, Posten family), schade/nett/witzig/verdammt/stimmt/sofort/bald/logisch/
einverstanden lifts, and the 12 apostrophe contractions (geht's 15,000 > geht 4,983, gibt's
12,000, ist's 8,000, mach's 6,000, war's 5,000, hat's 5,000, kommt's 4,000, gib's/bleibt's 3,000,
sieh's/laeuft's 2,000, tut's 1,500) plus the M4-deferred contraction bigram pair wie->geht's 800
(bigram 78,260 -> 78,261).
Golden set 203 -> 211 cases (+4 contraction, +2 contraction_case for the §6 sentence-start /
D-196 chip-case forms): gap_lexicon 0% -> 100% @1/@3/@12, particle 100% @1 (the eh miss closed),
greeting 96% @1 (grue/gruss misses closed), contraction 0% -> 20% @1 / 70% @3 / 90% @12 (floored
@3 >= 60 with the geometry documented: ist's/war's/hat's sit next to ist 169,180 / war 81,209 /
hat 31,433 and wars is additionally eaten by the cost-0 prefix match on Warschau - lifting the
floors above those forms would distort the frequency scale for no typing gain; the chips are
present and ranked, and contraction_case hits @3 100%), silent typo_chat recall 0.44 -> 0.68 with
precision 0.89 -> 1.00 (the nich->noch FP is gone; the dakne-class repairs now fire). Ledger Q08
(contractions, planned -> applied de) + Q12 (register floors, planned -> applied de) booked de
26 -> 34, en 21 with Q12 now an active core expectation (D-591's lift, deliberate); version.txt
56 -> 57; pack built byte-verified (dict + bigram + version 57) and pushed with the user's own
git push (D-580 discipline); LanguagePackCatalog de 57 / Q34 with the round comment. Gates PASS
both cuts (de --capitalises-nouns incl. the D-584 bigram checks, en --lang en); no lowercase-NOUN
rows, 0 case collisions, 0 orphan lemmas. Ranking constants untouched. Docs: History §592,
Progress D-583, plan status header (M3 done; next: M5/M6/M7 per §5 order, M4's deferred
contraction bigrams now fully landed).
"""

with io.open("doc/books/AdaptKey-History.md", "a", encoding="utf-8", newline="") as f:
    f.write(entry)
print("history §592 appended cleanly")
