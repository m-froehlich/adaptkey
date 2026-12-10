# -*- coding: utf-8 -*-
# D-616.5 Runde 5 - Entscheidungs-Tabelle (REPORT-ONLY).
#
# Wort-fuer-Wort-Klassifikation der 333 In-Scope-Kandidaten (D-568-Review-Disziplin).
# Jede Zeile bekommt genau eine Klasse; UNCLASSIFIED ist ein Assert-Fehler.
# Ausgabe: scratchpad/d616_r5_decisions.tsv
import collections
import statistics

DICT = "app/src/main/assets/en/dict.tsv"
CAND = "scratchpad/d616_r5_census.tsv"
DE = "dictionaries/de/dict.tsv"

# ---- Kalibrierung identisch zum Census (exakter Match, Invarianten raus) ----
rows_by_exact = {}
for line in open(DICT, encoding="utf-8"):
    p = line.rstrip("\n").split("\t")
    if len(p) >= 3:
        rows_by_exact[p[0]] = p


def read_entries(path, mincols):
    entries = []
    for i, line in enumerate(open(path, encoding="utf-8")):
        if i == 0:
            continue
        parts = line.rstrip("\n").split("\t")
        if len(parts) >= mincols:
            entries.append((parts[0], parts[1:mincols]))
    return entries


ratios = {}
for kind, path, mincols in (("noun", "dictionaries/en/wiktionary_nouns.tsv", 2),
                            ("verb", "dictionaries/en/wiktionary_verbs.tsv", 5),
                            ("adjective", "dictionaries/en/wiktionary_adjectives.tsv", 3)):
    vals = []
    for lemma, forms in read_entries(path, mincols):
        lr = rows_by_exact.get(lemma)
        if lr is None or int(lr[1]) <= 0:
            continue
        for form in forms:
            if not form or form.lower() == lemma.lower():
                continue
            fr = rows_by_exact.get(form)
            if fr is not None and int(fr[1]) > 0:
                vals.append(int(fr[1]) / int(lr[1]))
    ratios[kind] = statistics.median(vals)
assert 0 < ratios["noun"] < 1.5 and 0 < ratios["verb"] < 1.5 and 0 < ratios["adjective"] < 1.5, ratios

# ---- MINT-Listen (Wort-fuer-Wort verifiziert gegen die Roh-TSVs) ----
MINT = {
    # genuine Nomina-Plurale (Standardlesarten)
    "ids": "id", "goths": "goth", "ems": "em", "sims": "sim", "tans": "tan",
    "barks": "bark", "braves": "brave", "ums": "um", "fletchers": "fletcher",
    "dominos": "domino", "subterraneans": "subterranean", "billings": "billing",
    "shams": "sham", "maroons": "maroon", "salines": "saline", "jutes": "jute",
    "gentes": "gens", "airways": "airway", "modi": "modus", "sears": "sear",
    "boas": "boa", "debs": "deb", "chargers": "charger", "capers": "caper",
    "expendables": "expendable", "familiae": "familia", "yanks": "yank",
    "oblates": "oblate", "longhorns": "longhorn", "afterthoughts": "afterthought",
    "folles": "follis", "frits": "frit", "tali": "talus", "Baltis": "Balti",
    "cholos": "cholo", "idylls": "idyll", "diamondbacks": "diamondback",
    "docklands": "dockland", "œuvres": "œuvre", "wobblies": "wobbly",
    "bridegrooms": "bridegroom", "stooges": "stooge", "terrapins": "terrapin",
    "yods": "yod", "inklings": "inkling", "oilers": "oiler",
    "renominations": "renomination", "megara": "megaron", "coopers": "cooper",
    "aquatics": "aquatic",
    # Akronym-Plurale (D-570 keep class 2 / R3 acronym-plural keep class; PROMs/OOPs
    # ausgeschlossen: Casing-Falle gegen fehlendes kleingeschriebenes proms/oops)
    "AIs": "AI", "KBs": "KB", "ASUs": "ASU", "PLAs": "PLA", "URIs": "URI",
    "AMIs": "AMI", "AOs": "AO", "EOs": "EO", "GAAs": "GAA", "LOIs": "LOI",
    "IBAs": "IBA", "ASIs": "ASI", "GRUs": "GRU", "SAAs": "SAA", "CRIs": "CRI",
    "AGIs": "AGI", "ACIs": "ACI",
    # echte Verbformen (aktuelle Verwendung)
    "mans": "man", "manning": "man", "smithed": "smith", "pottered": "potter",
    "pottering": "potter", "vanned": "van", "vanning": "van", "leafs": "leaf",
    "miced": "mic", "hemming": "hem", "keeling": "keel",
    # standardmaessige Komparative (Monosyll-Regel bzw. y->ier)
    "kinder": "kind", "messier": "messy", "balder": "bald", "wilder": "wild",
    "hipper": "hip", "pinker": "pink", "tangier": "tangy", "iller": "ill",
}

NAME_MINT = set("""
Berlins Sams Lucas Capcoms Augustins Aves
Frenched Frenches Frenching Frencher Frenchest
Greeked Greeking Greeker Greekest
Dutched Dutches Dutching Dutcher Dutchest
Yankeed Yankeeing
""".split())
CASING_TRAP = {"PROMs", "OOPs"}
D570_REVERSAL = {"united", "commons"}  # §570 force-cap-Entfernung dokumentiert; Q07-Material-Notiz
NONWORD = set("""
borns bornt bornin wifes previouses preciouses chesses falses pures deads
dunnos hahas nopes ars das sens eeries drosses drossed drossing mises mised
apos raggings wokers pura leets transes onlines onlining onlined beared
illed illing safed gayed gaying mads uncled uncling rawed rawing
wrights wrighten helled helling stanced stancing corning funned funning funs
masoned masoning refugeed refugeeing dormed dorming germed germing pucked pucking
biled biling mothed newed newing gooded gooding hahaed hahaing deaded deading
engining deeped deeping sonned sonning specialed specialing golded golding
chiefed chiefing celled celling bassed bassing transed transing
falsed falsing oranged oranging
pis browing ented genociding genocided petaling prebent puring pured wifing wifed
""".split())
# unstandardmaessige Komparativ-/Superlativ-Formation (die analytic "more X"-Form ist
# der Standard; D-568s non-standard-Klasse)
NONSTANDARD = set("""
basser bassest chiefer golder goldest leeter maler moderner oranger orangest
righter specialer specialest
""".split())
MARGINAL = set("""
imperials morales invincibles enders demis lars talas borts raws
continentals ultimates silvers redding differenced suiciding nutting
coopered coopering graved resourced skilling rayed raying sored soring
tunning urned urning saged saging breaming vided viding grimes sotting rebused
""".split())
INFLATED = set("""
reds federals
""".split())

de_freq = {}
for line in open(DE, encoding="utf-8"):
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
    cands.append(dict(kind=kind, lemma=lemma, form=form, lfq=int(lfq), mfq=int(mfq),
                      pos=pos, cols=cols))

inscope = [c for c in cands if c["cols"] == "3"]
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
D568_NAMED = set("""
ands thats withs atting atted thises weres theys theying theyed buts whos betweens
whiles whiling whiled abouts abouting abouted upping upped unders hims thems befores
coulds shes whats offing offed justing justed justs cames musts shoulds ins
thees theed yous oughts Nots alongs Hading bes besses
""".split())

out = []
counts = collections.Counter()
# D-573-Vorabcheck-Ergebnis (d616_r5_confusables_precheck2.py): diese 10 Mints erzeugen
# 13 neue stille Paare >= AGGRESSIVE-Bar 0.70 (500^0.70) gegen echte Bestandswoerter -
# der Ernstfall mane(22) -> mans(3200) ist D-330-dein/seins exakte Gestalt. Drop statt
# Waiver: "a missed completion is a far safer failure" (D-CASE-GUARD-Philosophie).
CONFLICTS = {"yods", "ids", "renominations", "Baltis", "mans", "manning", "sears", "tali",
             "yanks", "familiae"}
for c in inscope:
    form, kind, lemma = c["form"], c["kind"], c["lemma"]
    closed = lemma in CLOSED or "PREPOSITION" in c["pos"].split(",")
    floor = max(1, round(c["lfq"] * ratios[kind]))
    veto = floor <= 20 and de_freq.get(form.lower(), 0) >= 300
    if form in CONFLICTS:
        assert form in MINT, f"conflict row was not a mint: {form}"
        cls = "SKIP-confusables"
    elif form in MINT:
        assert MINT[form] == lemma, f"lemma mismatch for {form}: {MINT[form]} vs {lemma}"
        cls = "MINT"
        assert veto is False, f"MINT row would create veto victim: {form}"
    elif closed:
        cls = "SKIP-closed"
    elif form in D568_NAMED:
        cls = "SKIP-568named"
    elif veto:
        cls = "SKIP-veto"
    elif form in CASING_TRAP:
        cls = "SKIP-casingtrap"
    elif form in D570_REVERSAL:
        cls = "SKIP-d570"
    elif form in NAME_MINT:
        cls = "SKIP-namemint"
    elif form in NONWORD:
        cls = "SKIP-nonword"
    elif form in NONSTANDARD:
        cls = "SKIP-nonstandard"
    elif form in MARGINAL:
        cls = "SKIP-marginal"
    elif form in INFLATED:
        cls = "SKIP-inflated"
    else:
        cls = "UNCLASSIFIED"
    counts[cls] += 1
    out.append((kind, lemma, form, c["lfq"], floor, c["pos"], cls))

assert counts["UNCLASSIFIED"] == 0, f"unclassified: {[o for o in out if o[6] == 'UNCLASSIFIED']}"
assert counts["MINT"] == len(MINT) - len(CONFLICTS), (counts["MINT"], len(MINT) - len(CONFLICTS))

with open("scratchpad/d616_r5_decisions.tsv", "w", encoding="utf-8", newline="\n") as f:
    f.write("kind\tlemma\tform\tlemma_freq\tminted_freq\tlemma_pos\tdecision\n")
    for kind, lemma, form, lfq, floor, pos, cls in out:
        f.write(f"{kind}\t{lemma}\t{form}\t{lfq}\t{floor}\t{pos}\t{cls}\n")

print("Ratios:", {k: round(v, 4) for k, v in ratios.items()})
print("Entscheidungen:", dict(counts), " total:", len(out))
mint_rows = [o for o in out if o[6] == "MINT"]
print(f"\nMINT ({len(mint_rows)}):")
for kind, lemma, form, lfq, floor, pos, cls in sorted(mint_rows, key=lambda o: (o[0], -o[4])):
    print(f"  {kind:9s} {lemma:14s} -> {form:16s} @ {floor}")
