# -*- coding: utf-8 -*-
"""D-584: append History §590 and insert the Progress D-584 topic bullet."""
import io, sys
sys.stdout.reconfigure(encoding="utf-8", errors="backslashreplace")

HISTORY = "doc/books/AdaptKey-History.md"
PROGRESS = "doc/books/AdaptKey-Progress.md"

section = """## §590 - D-584: the bigram revision lands in BOTH dictionaries - DE: 1,230 junk rows out (runtime-folded orphans, EN-leakage pairs, the non-alpha km²-class), 162 geographic dict gaps filled, the calibrated 113-pair chat-context ladder takes nextword_chat @12 from the D-582 baseline's 39% to 100%; EN: the first bigram refresh ever (3,120 orphan rows out, Greece re-added) - de pack 55 -> 56 built byte-verified and PUSHED WITH THE ROUND, Q11 booked de+en (ledger de 23 -> 26, en 18 -> 21), BUNDLED_DICTIONARY_VERSION 4 -> 5, the catalog coreMissing sets widened by Q11

The plan's M4 round, run out of order by explicit user call (M3/D-583 has not run yet; M4 took
pack 56, M3 will take the next free number when it starts, and the contraction-dependent chat
pairs like "wie geht's" were deliberately deferred into M3's round - "geht's" does not exist in
the dict yet). Review lists first, approval in-chip, then the sweep - the plan's §5 discipline.

Two measurement discoveries shaped the round. First, the exact-match orphan count over the
current table came out 44,916, not the plan's 1,199: the runtime looks everything up lower-cased
(`InMemoryDictionaryStore` keys unigrams and bundled bigrams by `.lowercase()`), so the dict's
capitalised nouns keep their corpus bigrams alive (`menschen` lives via `Menschen`). Re-measured
with the runtime's semantics: **1,628 orphan rows** (855 unique orphan words; the delta over the
plan's 1,199 is M1's own dict removals orphaning further rows - every plan example `planck`,
`udssr`, `bar->from` verified present). Second, orphan rows are NOT silently dead:
`store.nextWords()` falls through to the raw successor for unknown words and the prediction path
never filters by known-ness, so they surface as junk chips ("du -> nord", "max -> planck",
"in -> madrid") - resolving them is chip work, which is what makes the round worth a pack bump.

The per-word add-or-drop decisions (approved in-chip as three review lists): **162 words added**
to `dict.tsv` as `NOUN,PROPER_NOUN`, freq = max(bigram mass, 200), filling the systematic
small-country/travel-geography gap the corpus build left behind (Liechtenstein, Peru, Vietnam,
Kroatien, Toskana, Kreta, Madrid, Istanbul, Kopenhagen, Kiew, Tokio, Spree/Maas/Isar/Themse,
Bochum/Erfurt/Jena/Würzburg ...; precedent `Berlin`/`Wien`/`Goethe`) - **1,213 rows dropped**
(persons `merkel`/`planck`/`sebastian`-class, dated entities `udssr`/`byzanz`-class, villages,
minor rivers, EN-words without a DE reading, `daß` - now also in the gate's German-artefact
denylist on the D-473-followup logic, non-alpha `rené->descartes`-class) - and **415 rows
resolved by the adds** (0 orphans left). The non-alpha rule turned out to need sharpening: the
plan's "km²-class" also covers *dict-known* words - 17 kept rows with `km²`/`m²`/`m³`/`cm³` keys
dropped under the final letters-or-apostrophes rule (the dict keeps its own 9-row km²-class;
that pre-existing decision stands; EN measured 0).

**Chat-context ladder, window-calibrated.** 113 curated pairs with documented floors
(danke->dir 800, gute->nacht 800, hallo->zusammen 600, alles-klar/bis-bald/später/dann,
liebe/viele-grüße, macht-sinn, moment-mal, mach-gut, schon-mal, wie-geht; pronoun-verb grids
ich 24 / du 38 / hab 8 / wir 5 / jetzt 6). The first flat-tier cut failed the golden set - the
whole continuation machinery is capped at 12 candidates (`maxCandidates`), and fourteen tier-300
pairs evicted the real `ich->mich` (129) from `ich`'s window, breaking the D-503 pinning case
"mi" after "ich" (chip_pin 100% -> 83%). The lesson is now Guide §7c's Q11 rule 6: calibrate
each context's ladder against its existing 12th-slot count, grade the grid (ich: 9 pairs above
mich's window seat, the rest below it; du: bist 450 ... tail 100; bis: bald 2600 over the
encyclopedic mid-field). **Nachher: nextword_chat @12 39% -> 100%** (hit@1 39%, hit@3 75%,
n=33 - the M2 stock measured per case, "danke -> EMPTY" now offers dir/schön), all other floors
hold, the silent-correction path is byte-for-byte untouched (typo_chat recall 0.44 stays M3's
measured Vorher), chip_pin back at 100%. The floor lifted 25% -> 75% with headroom.

**EN refresh** (the old plan's M10 rest, "refresh not rebuild"): 79,839 -> 76,719 rows,
**3,135 orphan rows dropped** (name-splitters york/san/los/john-class, LaTeX `mathbf`, the 80
non-alpha rows, `gt` remnants 39), **`Greece` re-added** to the EN dict (PROPER_NOUN 1,722 - the
one chat-real D-570 casualty; EN dict carries countries as PROPER_NOUN: France/Japan/Brazil).
The D-575 denylist headlines stay out by decision - `united` (33,718 of orphan mass!) remains
denylisted with Gulf/Bureau/Testament/Isle and the person tops; re-adding one is its own user
call, documented in the review list as such.

**Bookkeeping per the ledger's bump discipline (D-597):** Q11 booked de+en first
(ledger de 23 -> 26, en 18 -> 21; `quality_score.py --check` OK; the el/pt/other coreMissing
derivations widen by Q11), then `dictionaries/de/version.txt` 55 -> 56 (BOM-free re-check after
a PowerShell append wrote one - the byte-verify caught the sequence), then `LanguagePackCatalog`
(de version 56 + quality 26, `DEFAULT_CORE_MISSING` + Q11, el explicit + Q11,
`BUNDLED_ENGLISH_QUALITY` 18 -> 21), `BUNDLED_DICTIONARY_VERSION` 4 -> 5 for the EN-asset
change (M8 pin; no app version bump - the D-577/D-581 data-round precedent), pack 56 built and
byte-verified (dict/bigram/version/hints all MATCH), pushed to origin/main with the round
(D-580 lesson). Gate: the sibling-bigram hygiene is now a gate block (orphan rows 0, non-alpha 0,
foreign-leakage de<->en 0) - both cuts PASS (de --capitalises-nouns, en --lang en); Guide §7c
Q11 grew the per-check procedure (nine rules) and Guide §8 gained the keep-bigram-next-to-dict
note. Full suite 2,042 green. Docs: History §590, Progress D-584, plan status header + §5
order notes (M3 next, pack numbering shifted one up).
"""

t = io.open(HISTORY, encoding="utf-8").read()
if "## §590" in t:
    sys.exit("§590 already present - refusing to double-append")
if not t.endswith("\n"):
    t += "\n"
t += "\n" + section
io.open(HISTORY, "w", encoding="utf-8", newline="").write(t)
print("History §590 appended.")

bullet = """- **D-584 [Bigram Revision + EN Refresh] - IMPLEMENTED (§590, data round, de pack 55 -> 56 PUSHED WITH THE ROUND, bundled-EN reseed 4 -> 5; NOT yet device-confirmed): die Bigramm-Revision über beide Wörterbücher - DE bigram 79,393 -> 78,260 (1,230 Junk-Rows raus: 1,213 verwaiste/EN-Leakage/non-alpha-Orphan-Rows + 17 km²-Klasse-Rows dict-bekannter Wörter unter der geschärften letters-or-apostrophes-Regel; 415 Rows durch die ADDs unverwaist; Orphans=0), 162 Geographie-dict-Lücken gefüllt (NOUN,PROPER_NOUN, freq=max(Bigramm-Masse,200); Länder/Regionen/Reise-Inseln/Major-Cities - Madrigal-Klasse Madrid/Istanbul/Kopenhagen/Kiew, `daß` zusätzlich in der Gate-Denylist), die fenster-kalibrierte 113-Paar-Chat-Context-Leiter (maxCandidates=12-Lektion: flache Tiers verdrängen echte Continuations wie ich->mich - Guide §7c Q11 Regel 6; danke->dir 800, gute->nacht 800, Pronomen-Verb-Grids ich 24/du 38/hab 8/wir 5/jetzt 6), EN bigram 79,839 -> 76,719 (3,135 Orphan-Rows raus inkl. non-alpha + gt-Reste; `Greece` als einziger chat-realistischer D-570-Casualty zurück, PROPER_NOUN 1,722; die D-575-Denylist-Köpfe United/Gulf/Bureau/Testament bleiben raus), golden set: nextword_chat @12 39% -> 100% (Floor 25 -> 75 mit Headroom), Silent-Pfad unberührt (M3-Vorher bleibt), chip_pin wieder 100%; Gate +3 Bigramm-Checks (Orphans/non-alpha/Leakage de<->en, sibling-bigram-Trigger) beide Cuts PASS, Q11 im Ledger gebucht de 23->26/en 18->21, Catalog de 56/Q26 + coreMissing-Kaskade +Q11, BUNDLED_ENGLISH_QUALITY 21; Verfahren in Guide §7c Q11 (9 Regeln) + §8; Plan-Abweichung per Nutzer-Call: M4 vor M3 (Pack-Nummern +1 verschoben, Kontraktions-Paare wie "wie geht's" nach M3 verschoben), suite 2,042 grün.**

"""
p = io.open(PROGRESS, encoding="utf-8").read()
if "D-584 [Bigram Revision" in p:
    sys.exit("Progress D-584 already present")
marker = "- **D-593 [Space Update Marker Signal]"
i = p.find(marker)
assert i > 0, "D-593 anchor not found"
p = p[:i] + bullet + p[i:]
io.open(PROGRESS, "w", encoding="utf-8", newline="").write(p)
print("Progress D-584 inserted before D-593.")
