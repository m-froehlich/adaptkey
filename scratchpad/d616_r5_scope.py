# -*- coding: utf-8 -*-
# D-616.5 Runde 5 - Scope-Anwendung + In-Scope-Liste mit Attestation (REPORT-ONLY).
#
# Scope (Nutzer-Go, complete-existing-lemmas-only): bestehende Lemmata = die 3-Spalten-Zeilen
# (unlinkiert = eigenes Lemma, de-Präzedenz, plan §1.1). Ein Mint an ein 4-Spalten-Form-Lemma
# waere Form-an-Form und wuerde exakt die Ketten re-erzeugen, deren Abwesenheit Runde 4 (Q06)
# als verifizierten No-Op gebucht hat -> out of scope per Definition.
# Ausgabe: scratchpad/d616_r5_scope.tsv (in-scope Kandidaten, mit Attestation + Risiko-Flags).
import collections

DICT = "app/src/main/assets/en/dict.tsv"
CAND = "scratchpad/d616_r5_census.tsv"
BIGRAM = "app/src/main/assets/en/bigram.tsv"

# D-568-named surfaces (History §568, dokumentierte Entfernungen) - Cross-Reference-Flag
D568_NAMED = set("""
ands thats withs atting atted thises weres theys theying theyed buts whos betweens
whiles whiling whiled abouts abouting abouted upping upped unders hims thems befores
coulds shes whats offing offed justing justed justs cames musts shoulds ins
thees theed yous oughts Nots alongs Hading bes besses
""".split())

# Geschlossene Klasse (D-568-Generatorlogik: Lemma ist Funktionswort) - identisch zum Bands-Lauf
CLOSED = set("""
the of and in to is as was for by that with on from his are it an at he or which be were this
a an i you we they them their theirs our ours us me my mine your yours her hers him she its
who whom whose what when where why how whether if then than so because although though while
until unless since for with without about between among across through over under up down off
out into onto upon within along behind beyond plus but nor not no neither never none
this that these those there here now then too very just only even ever also still yet again
be is are was were am been being have has had do does did will would shall should can could
may might must ought need dare let make got get goes going gone went
more most less least few several all any some each every both either other another such many
much own same other once twice
""".split())

rows = {}
for line in open(DICT, encoding="utf-8"):
    p = line.rstrip("\n").split("\t")
    if len(p) >= 3:
        rows[p[0]] = p  # word, freq, pos[, lemma]

# Attestation: Bigram-Nennungen des Form-Surface (erste oder zweite Spalte)
bigram_hits = collections.Counter()
for line in open(BIGRAM, encoding="utf-8"):
    p = line.rstrip("\n").split("\t")
    if len(p) >= 2:
        bigram_hits[p[0]] += 1
        bigram_hits[p[1]] += 1

# De-Frequenz (fuer Veto-Victim-Vorabcheck: mint freq <= 20 && de[freq] >= 300)
de_freq = {}
for line in open("dictionaries/de/dict.tsv", encoding="utf-8"):
    p = line.rstrip("\n").split("\t")
    if len(p) >= 2:
        w = p[0].lower()
        if w not in de_freq or int(p[1]) > de_freq[w]:
            de_freq[w] = int(p[1])

cands = []
for i, line in enumerate(open(CAND, encoding="utf-8")):
    if i == 0:
        continue
    kind, lemma, form, lfq, mfq, pos, cols = line.rstrip("\n").split("\t")
    cands.append(dict(kind=kind, lemma=lemma, form=form, lfq=int(lfq), mfq=int(mfq), pos=pos, cols=cols))

inscope = [c for c in cands if c["cols"] == "3"]
outscope = [c for c in cands if c["cols"] == "4"]
print(f"in-scope (Lemma = 3-col, unlinkiert): {len(inscope)}")
print(f"out-of-scope (Form-an-Form, 4-col-Lemma): {len(outscope)}  -> per Scope-Definition ausgeschlossen")

# Veto-Risiko im IN-SCOPE-Set
veto_risk = [c for c in inscope if c["mfq"] <= 20 and de_freq.get(c["form"].lower(), 0) >= 300]
print(f"Veto-Risiko (mint<=20 && de>=300): {[(c['form'], c['mfq']) for c in veto_risk]}")

with open("scratchpad/d616_r5_scope.tsv", "w", encoding="utf-8", newline="\n") as f:
    f.write("kind\tlemma\tform\tlemma_freq\tminted_freq\tlemma_pos\tbigram_hits\td568_named\tclosed_class\n")
    for c in sorted(inscope, key=lambda c: (c["kind"], -c["lfq"], c["form"])):
        f.write("\t".join(str(x) for x in (
            c["kind"], c["lemma"], c["form"], c["lfq"], c["mfq"], c["pos"],
            bigram_hits.get(c["form"], 0),
            "y" if c["form"] in D568_NAMED else "",
            "y" if c["lemma"] in CLOSED or "PREPOSITION" in c["pos"].split(",") else "",
        )) + "\n")
print("in-scope -> scratchpad/d616_r5_scope.tsv")

# Vollständiger Ausdruck fuer die Wort-fuer-Wort-Review (klein genug)
for kind in ("noun", "verb", "adjective"):
    sub = [c for c in inscope if c["kind"] == kind]
    print(f"\n== in-scope {kind} ({len(sub)}) ==")
    for c in sorted(sub, key=lambda c: (-c["lfq"], c["form"])):
        flags = []
        if c["lemma"] in CLOSED or "PREPOSITION" in c["pos"].split(","):
            flags.append("CLOSED")
        if c["form"] in D568_NAMED:
            flags.append("D568-NAMED")
        bg = bigram_hits.get(c["form"], 0)
        print(f"  {c['lemma']:14s} (freq {c['lfq']:6d}, {c['pos']:28s}) -> '{c['form']}' @ {c['mfq']:6d}  bigram={bg}  {' '.join(flags)}")
