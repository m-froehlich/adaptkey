# -*- coding: utf-8 -*-
# D-616.5 - Confusables-Risiko-Vorabcheck fuer die 86 Mints (REPORT-ONLY).
# Cost-1-Nachbar mit freq-Ratio >= 0.70 (AGGRESSIVE auto-apply bar) = potenziell neues
# stilles Paar -> MINT muesste ausgeschlossen oder per curated Waiver belegt werden.
import collections

MINT_CLASS = {}
for f in "ids goths ems sims tans barks braves ums fletchers dominos subterraneans billings shams maroons salines jutes gentes airways modi sears boas debs chargers capers expendables familiae yanks oblates longhorns afterthoughts folles frits tali Baltis cholos idylls diamondbacks docklands œuvres wobblies bridegrooms stooges terrapins yods inklings oilers renominations megara coopers aquatics AIs KBs ASUs PLAs URIs AMIs AOs EOs GAAs LOIs IBAs ASIs GRUs SAAs CRIs AGIs ACIs".split():
    MINT_CLASS[f] = "noun"
for f in "mans manning smithed pottered pottering vanned vanning leafs miced hemming keeling".split():
    MINT_CLASS[f] = "verb"
for f in "kinder messier balder wilder hipper pinker tangier iller".split():
    MINT_CLASS[f] = "adjective"
LEMMA = {
    "ids": "id", "goths": "goth", "ems": "em", "sims": "sim", "tans": "tan", "barks": "bark",
    "braves": "brave", "ums": "um", "fletchers": "fletcher", "dominos": "domino",
    "subterraneans": "subterranean", "billings": "billing", "shams": "sham", "maroons": "maroon",
    "salines": "saline", "jutes": "jute", "gentes": "gens", "airways": "airway", "modi": "modus",
    "sears": "sear", "boas": "boa", "debs": "deb", "chargers": "charger", "capers": "caper",
    "expendables": "expendable", "familiae": "familia", "yanks": "yank", "oblates": "oblate",
    "longhorns": "longhorn", "afterthoughts": "afterthought", "folles": "follis", "frits": "frit",
    "tali": "talus", "Baltis": "Balti", "cholos": "cholo", "idylls": "idyll",
    "diamondbacks": "diamondback", "docklands": "dockland", "œuvres": "œuvre", "wobblies": "wobbly",
    "bridegrooms": "bridegroom", "stooges": "stooge", "terrapins": "terrapin", "yods": "yod",
    "inklings": "inkling", "oilers": "oiler", "renominations": "renomination", "megara": "megaron",
    "coopers": "cooper", "aquatics": "aquatic", "AIs": "AI", "KBs": "KB", "ASUs": "ASU",
    "PLAs": "PLA", "URIs": "URI", "AMIs": "AMI", "AOs": "AO", "EOs": "EO", "GAAs": "GAA",
    "LOIs": "LOI", "IBAs": "IBA", "ASIs": "ASI", "GRUs": "GRU", "SAAs": "SAA", "CRIs": "CRI",
    "AGIs": "AGI", "ACIs": "ACI", "mans": "man", "manning": "man", "smithed": "smith",
    "pottered": "potter", "pottering": "potter", "vanned": "van", "vanning": "van", "leafs": "leaf",
    "miced": "mic", "hemming": "hem", "keeling": "keel", "kinder": "kind", "messier": "messy",
    "balder": "bald", "wilder": "wild", "hipper": "hip", "pinker": "pink", "tangier": "tangy",
    "iller": "ill",
}

freqs = {}
for line in open("app/src/main/assets/en/dict.tsv", encoding="utf-8"):
    p = line.rstrip("\n").split("\t")
    if len(p) >= 3:
        freqs[p[0]] = int(p[1])

# Lemma-Spalte mitladen (Familien-Paare sind keine Confusables)
lemma_of = {}
for line in open("app/src/main/assets/en/dict.tsv", encoding="utf-8"):
    p = line.rstrip("\n").split("\t")
    if len(p) == 4:
        lemma_of[p[0]] = p[3]

RATIO = {"noun": 0.4071, "verb": 0.4841, "adjective": 0.0667}
floors = {m: max(1, round(freqs[LEMMA[m]] * RATIO[MINT_CLASS[m]])) for m in LEMMA}


def del1(w):
    return {w[:i] + w[i + 1:] for i in range(len(w))}


idx = collections.defaultdict(set)
for w in freqs:
    wl = w.lower()
    idx[wl].add(w)
    for d in del1(wl):
        idx[d].add(w)

risky = []
for m, fl in floors.items():
    ml = m.lower()
    near = set(idx.get(ml, set()))
    for d in del1(ml):
        near |= idx.get(d, set())
    for w in near:
        if w.lower() == ml:
            continue
        # Lemma-Familie (gleicher Link oder der Mint-Lemma selbst) zaehlt nicht
        if lemma_of.get(w) == LEMMA[m] or w == LEMMA[m]:
            continue
        r = max(fl / freqs[w], freqs[w] / fl)
        if r >= 0.70:
            risky.append((m, fl, w, freqs[w], round(r, 2)))

for m, fl, w, wf, r in sorted(risky, key=lambda x: -x[4]):
    print(f"{m:16s}@{fl:<6d} <-> {w:16s}@{wf:<8d} ratio={r}")
print("risk pairs:", len(risky))
