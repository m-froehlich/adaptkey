# -*- coding: utf-8 -*-
# D-616.5 Runde 5 - Band-Zerlegung der 1.436 Census-Kandidaten (REPORT-ONLY).
#
# D-568-Präzedenz (History §568): die Funktionswort-Flexions-Artefakte ("ands" rank 5,
# 52 Geschwister) wurden als Klasse entfernt - die oberste Census-Spitze wäre deren
# Re-Mint. Band J = geschlossen-class Lemma (PREPOSITION-Tag ODER kuratierte Liste).
# Der Rest wird je Band vollständig aufgelistet; Shape-Checks je R3-Präzedenz.
import collections

DICT = "app/src/main/assets/en/dict.tsv"
CAND = "scratchpad/d616_r5_census.tsv"

# Kuratierte geschlossene Klasse (Funktionswörter ohne echte Paradigmen) - die
# D-568-Entscheidungsliste als Wortliste rekonstruiert aus History §568 plus die
# geschlossenen Klassen selbst (Pronomen/Determiner/Konjunktionen/Auxilien/Modals).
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
    parts = line.rstrip("\n").split("\t")
    if len(parts) >= 3:
        rows[parts[0]] = parts[2]

cands = []
for i, line in enumerate(open(CAND, encoding="utf-8")):
    if i == 0:
        continue
    kind, lemma, form, lfq, mfq, pos, cols = line.rstrip("\n").split("\t")
    cands.append((kind, lemma, form, int(lfq), int(mfq), pos, cols))

bands = collections.defaultdict(list)
for kind, lemma, form, lfq, mfq, pos, cols in cands:
    tags = set(pos.split(","))
    if lemma in CLOSED or "PREPOSITION" in tags:
        bands["J_function_word"].append((kind, lemma, form, lfq, mfq, pos, cols))
    elif cols == "4":
        bands["C_form_lemma_chain"].append((kind, lemma, form, lfq, mfq, pos, cols))
    elif "PROPER_NOUN" in tags:
        bands["P_proper_lemma"].append((kind, lemma, form, lfq, mfq, pos, cols))
    else:
        bands["G_genuine"].append((kind, lemma, form, lfq, mfq, pos, cols))

print("== Bänder ==")
for b in sorted(bands):
    sub = bands[b]
    top = sorted(sub, key=lambda c: -c[4])[:6]
    tops = ", ".join(f"{c[2]}@{c[4]}" for c in top)
    print(f"{b}: {len(sub)}  top: {tops}")

# Shape-Checks je R3-Präzedenz (Multi-Word-Shape): 0 Whitespace, 0 Slash, 0 Apostroph-Mints
bad_shape = [c for c in cands if any(ch in c[2] for ch in (" ", "/", "'"))]
print(f"\nShape-Verletzungen (Whitespace/Slash/Apostroph): {len(bad_shape)}")
for c in bad_shape[:10]:
    print("  ", c)

# Band J vollständig (Review-Beweis: die D-568-Klasse)
print(f"\n== Band J vollständig ({len(bands['J_function_word'])}) ==")
for kind, lemma, form, lfq, mfq, pos, cols in sorted(bands["J_function_word"], key=lambda c: -c[4]):
    print(f"  {kind:9s} {lemma} (freq {lfq}) -> '{form}' @ {mfq}")

# Band P vollständig (proper-lemma Mints - sind die echte Wörter oder Namens-Flexionen?)
print(f"\n== Band P vollständig ({len(bands['P_proper_lemma'])}) ==")
for kind, lemma, form, lfq, mfq, pos, cols in sorted(bands["P_proper_lemma"], key=lambda c: -c[4]):
    print(f"  {kind:9s} {lemma} (freq {lfq}) -> '{form}' @ {mfq}")

# Band C vollständig (Lemma ist selbst Form - Gerund-/Partizip-Ketten)
print(f"\n== Band C vollständig ({len(bands['C_form_lemma_chain'])}) ==")
for kind, lemma, form, lfq, mfq, pos, cols in sorted(bands["C_form_lemma_chain"], key=lambda c: -c[4]):
    print(f"  {kind:9s} {lemma} (freq {lfq}) -> '{form}' @ {mfq}")

# Band G: vollständig, sortiert nach freq (die echte Vervollständigung)
print(f"\n== Band G vollständig ({len(bands['G_genuine'])}) ==")
for kind, lemma, form, lfq, mfq, pos, cols in sorted(bands["G_genuine"], key=lambda c: -c[4]):
    print(f"  {kind:9s} {lemma} (freq {lfq}, {pos}) -> '{form}' @ {mfq}")
