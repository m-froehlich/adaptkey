## §617 - D-610: the plain-Noun Noise Purge - the D-504 residue class finally swept, and the noun penalty gets its data (v1.4.21/657, pack 63)

User request (2026-11-30, continuing the O->P round's own finding): "Ich will in dieser Runde sehr
weit gehen und möglichst viel vom Rauschen bereinigen" - the noun penalty (the D-353 curve: nouns
scored against reference 2000, non-nouns against 25, so a noun pays until freq ~300 at MEDIUM) was
hoped obsolete after the cleanup rounds; the data said otherwise, and the first-key-neighbour round
(`first-key-neighbour-confidence.md`, section 6) had already named the resolution: sweep the
plain-NOUN class, then split the curves. This round is the sweep (D-610); the curve split stays
bound to the plan's phase gate (D-611, registered alongside).

Census first (house rule: review list before any sweep), classification v3 over the whole
population - NOUN-tagged rows without PROPER_NOUN: **116,389 rows** (114,602 capitalized + 1,787
lowercase). Evidence shields: the Wiktionary nomen shield (lemma/genitive/plural columns; 70,500
rows proven - and its own data error surfaced: "Risiko" carries plural "Risikos", so the real
plural "Risiken"(312) needed a hand keep), lemma links (5,801), a Fugen-aware compound split
(12,006 - plain adjacency is blind on German compounds: Atmungs-kette needs the s-connector,
Hoch-waesser needs umlaut unfolding), a derivation-suffix shield (2,802 -ung/-keit/-heit-class
real nouns the Wiktionary extract systematically lacks: Umkehrung(134), Einbindung(188)),
genitive-of-noun (499: Stromes -> Strom), adjective-declension shield (126). Total proven:
93,308 (80.1%). Everything unshielded defaults to the user-confirmed decision-1 fate: the
PROPER_NOUN retag (20,637 - names/brands/places like Winnetou, Kopernikus, Saarbrücken, Netscape,
Rawls, Maizière; Virgin itself among them, closing the D-114 backlog item; Virginias keeps its
lemma-link consistency with Spanien-class base rows). The 1,787-row lowercase band is its own
review class: 1,355 tag fixes (waren->VERB, europäischen->ADJECTIVE, schreiben->VERB - the junk
NOUN-tagged row had been blocking the real verb lemma from ever being inserted by the collision
rule), 112 shield-backed casing renames (deutsche->Deutsche(10,848), meister->Meister(5,010),
schütze->Schütze, gehör->Gehör, runde->Runde), 388 evidence-backed drops (as/is/or/The-class
leakage, French/Latin corpus fragments like imperii/animus/città, dien(1017)/Stes(2108)-class
tokenizer debris). Drops total **968**, every one individually logged: EN corpus noise >= 50
(479: The(7983), New(4351), University(1497), School(730), Love(283), God(78)...), EN
plural/gerund/attach artefacts (75: Boards, Critics, Logistics, Routing, Publishing, Game(358),
Home(173)), true roman numerals (28: II(6885), III(3660) - acronym lookalikes CD/DVD/XML/MIDI
retag instead), truncation residues (52: Fernseh(180), Kontroll(33), Grenz(46), Sonn(66)),
retag-cand fragments >= 100 (25: Stes(2108), Newe/Newen(1545), Gottese/Gottesen(816),
MfSe/MfSen, Bildese/Bildesen, Rheinen(837)), lowercase dupfolds. Deliberate keeps that prove the
procedure is not a blunt purge: KI(391 - Künstliche Intelligenz!), Pkw/Kfz/Lkw/Mrd/Aug/Okt/Hbf/
EZB/IWF/THW/GEMA/BGH/IHK/StGB/UKW/EWG-class German abbreviation nouns, the German/en-homograph
chat words (Hi(10000), Hey, OK(4000), Nice(2500), OMG, Lol, eh(4000), ah(1500), plus, rot, pi,
kB-class units - all EN-fold hits too, all kept via a curated casefolded list), the curated
demonyms (Warschauer(s/n), Kiewer, Flensburger(145), Mindener(163), Krakauer... - surnames in the
same shape, Parker(155)/Romero/Herrera, retag instead), Sojus(224), Braunerde, the -en dynasty
plurals (Alamannen, Burgunden, Wittelsbacher, Mennoniten). The EN long tail below freq 50 (about
4.5k rows) retags as documented residue - chip-only, penalty-proof, a future Q01-class sweep.

The sweep's own follow-ups, each caught by the gate on the first post-run: 59 orphaned lemma
links into dropped EN heads (Nights->Night, Rays->Ray - the EN plurals dropped with their heads),
508 sibling-bigram rows per the D-584 hygiene discipline (78,254 -> 77,746; the gate's casefold
vs lower subtlety bit once - ß-adjacent bigrams - and was redone on the gate's own .lower()
semantics), one case-insensitive duplicate created by the grosse->Große rename (the reform
spelling variant dropped, not the 11,204-freq real form), and three legit-word cost-1 silent
pairs created by the casing renames themselves - alge->Alte(3292), maa->Max(2404),
beete->Beste(848) - resolved the D-586/D-587 way: curated waiver entries in
`GermanRules.bundledConfusablesBlacklist()` + the gate's mirror (both runtime-inert today: every
typed surface is a known word, so A-01 and the D-244 500x ratio keep them from ever firing).

Bookkeeping: behaviour-neutral today by construction (nounLike treats NOUN and PROPER_NOUN
identically) - GermanChatEvaluationTest Vorher = Nachher on every floor is pinned, not claimed.
Ledger: new row **Q18** (weight 4, core y - the D-600 ratchet widens every pack's coreMissing and
English's bundled set in the same commit), booked de 40 -> 44. dict.tsv 184,223 -> 183,195 rows;
version.txt 62 -> 63; pack rebuilt and byte-verified after unzip (dict.tsv and bigram.tsv
identical); LanguagePackCatalog version 62 -> 63. The Guide gains the Q18 procedure section (the
language-independent three-inputs shape: nomen shield, EN-stray probe, curated review lists - the
door the ledger opens for the other packs, el -> es -> fr per the M12 handoff order). Tests:
BundledDictionaryDataTest +1 (the D-610 rot-guards: Pfeffer stays a plain NOUN - the D-609
calibration's reference word - and Virgin is PROPER_NOUN-tagged), LanguageRulesTest pins updated
to the seven-word blacklist. Gates: quality_gate PASS both invariants (0 duplicates after the
Große fix, 0 orphans, 0 lowercase bare-NOUN, 0 bigram orphans/leakage, 0 silent confusables
outside the curated waiver), quality_score --check green. Full suite green (2,113 per variant,
4,226 total, 0 failures). The version bump rides its own concluding commit; push rides the
user's own git push.
