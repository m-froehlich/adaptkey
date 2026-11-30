# Scratchpad probe: measure dictionary quality indicators for the German blueprint (D-xxx plan prep).
# Read-only; writes nothing back into dictionaries/.
import collections, sys, io, os, re

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.stdout.reconfigure(encoding="utf-8")

def load(path):
    rows = []
    with open(path, encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n")
            if not line:
                continue
            p = line.split("\t")
            word = p[0]
            freq = int(p[1]) if len(p) > 1 and p[1].lstrip("-").isdigit() else 0
            pos = p[2] if len(p) > 2 else ""
            lemma = p[3] if len(p) > 3 else ""
            rows.append((word, freq, pos, lemma))
    return rows

def bucket_stats(rows, label):
    print(f"== {label} ==")
    n = len(rows)
    print(f"rows: {n}")
    b = collections.Counter()
    for w, f, pos, lem in rows:
        if f <= 1: b["<=1"] += 1
        elif f <= 5: b["2-5"] += 1
        elif f <= 20: b["6-20"] += 1
        elif f <= 100: b["21-100"] += 1
        elif f <= 1000: b["101-1000"] += 1
        else: b[">1000"] += 1
    tot = sum(b.values())
    for k in ["<=1", "2-5", "6-20", "21-100", "101-1000", ">1000"]:
        print(f"  freq {k:>8}: {b[k]:>7} ({100.0*b[k]/tot:.1f}%)")
    pos = collections.Counter(r[2] for r in rows)
    print("  POS combos:", dict(pos.most_common(12)))
    # casing
    cas = collections.Counter()
    for w, *_ in rows:
        if w.islower(): cas["lower"] += 1
        elif w.isupper() and len(w) > 1: cas["ALLCAPS"] += 1
        elif w[0].isupper(): cas["Capitalized"] += 1
        else: cas["mixed/other"] += 1
    print("  casing:", dict(cas))
    nonascii = sum(1 for w, *_ in rows if any(ord(c) > 127 for c in w))
    hyph = sum(1 for w, *_ in rows if "-" in w)
    apos = sum(1 for w, *_ in rows if "'" in w)
    digit = sum(1 for w, *_ in rows if any(c.isdigit() for c in w))
    print(f"  non-ascii: {nonascii}  hyphen: {hyph}  apostrophe: {apos}  digits: {digit}")
    # case collisions
    groups = collections.defaultdict(list)
    for w, f, pos, lem in rows:
        groups[w.lower()].append((w, f, pos))
    coll = {k: v for k, v in groups.items() if len(v) > 1}
    print(f"  case-collision groups (same lowercase, >1 casing): {len(coll)}")
    top_coll = sorted(coll.items(), key=lambda kv: -max(x[1] for x in kv[1]))[:8]
    for k, v in top_coll:
        print(f"    {k!r}: {v}")
    # lemma
    with_lemma = sum(1 for r in rows if r[3])
    wl = {w.lower() for w, *_ in rows}
    orph = [r for r in rows if r[3] and r[3].lower() not in wl]
    print(f"  lemma links: {with_lemma} ({100.0*with_lemma/n:.1f}%), orphaned: {len(orph)}")
    # short / low freq tail sample
    tail = sorted([r for r in rows if r[1] <= 2], key=lambda r: (len(r[0]), r[0]))[:15]
    print("  freq<=2 sample (shortest first):", [t[0] for t in tail])

def top(rows, k, label):
    print(f"-- top {k} by freq ({label}):")
    for w, f, pos, lem in sorted(rows, key=lambda r: -r[1])[:k]:
        print(f"   {f:>8}  {w:<20} {pos}")

def rank_probe(rows, words, label):
    index = {}
    for i, (w, f, pos, lem) in enumerate(sorted(rows, key=lambda r: -r[1])):
        index.setdefault(w.lower(), (i + 1, f))
    print(f"-- rank probe ({label}):")
    for w in words:
        r = index.get(w.lower())
        print(f"   {w:<14} " + (f"rank {r[0]:>6}  freq {r[1]}" if r else "MISSING"))

DE = load(os.path.join(ROOT, "dictionaries", "de", "dict.tsv"))
EN = load(os.path.join(ROOT, "app", "src", "main", "assets", "en", "dict.tsv"))

bucket_stats(DE, "DE dictionaries/de/dict.tsv")
bucket_stats(EN, "EN app/src/main/assets/en/dict.tsv")
print()
top(DE, 30, "DE")
print()
top(EN, 30, "EN")

# German register-skew probe: spoken/everyday words vs written-formal words
rank_probe(DE, ["jetzt", "mal", "einfach", "ganz", "gerade", "eigentlich", "vielleicht",
                "wirklich", "natürlich", "danke", "bitte", "okay", "genau", "halt",
                "jedoch", "somit", "hierdurch", "indessen", "demzufolge", "gleichwohl",
                "dennoch", "freilich", "mittlerweile", "hierbei"], "DE spoken vs formal")

# coverage probes: frequent inflected forms a chat keyboard must know
de_forms = ["ging", "gegangen", "geschrieben", "hätten", "wären", "kämen", "wurde", "wurden",
            "könnte", "müsste", "wollte", "hatte", "bin", "bist", "sind", "war", "waren",
            "Länder", "Häuser", "Kinder", "Leute", "heute", "morgen", "gestern", "gleich",
            " whatsapp", "kk", "haha", "hahaha", "lg", "mfg", "vllt", "bzw", "ggf", "ca"]
rank_probe(DE, de_forms, "DE inflected/chat forms")

en_forms = ["gonna", "wanna", "okay", "ok", "email", "e-mail", "internet", "gonna", "kinda",
            "lemme", "gimme", "y'all", "u", "ur", "thx", "pls", "btw", "idk", "imo", "fyi",
            "went", "children", "better", "worse", "people", "because", "really", "actually"]
rank_probe(EN, en_forms, "EN colloquial/abbrev forms")

# function-word flexion artefact probe (DE): suspicious regular plurals of function words
suspect_de = ["unds", "oders", "abers", "sonderns", "denns", "weils", "dams", "dieses",
              "jetzts", "immernoch", "nadem", "nadem", "bevor", "seidems", "falls"]
rank_probe(DE, suspect_de, "DE suspect function-flexion")

# bigram stats
def bigram_stats(path, label, k=8):
    n = 0
    top_rows = []
    with open(path, encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n")
            if not line: continue
            n += 1
            top_rows.append(line)
    top_rows.sort(key=lambda l: -int(l.rsplit("\t", 1)[1]) if l.rsplit("\t", 1)[1].isdigit() else 0)
    print(f"== bigram {label}: {n} rows; top {k}:")
    for l in top_rows[:k]:
        print("   ", l)

bigram_stats(os.path.join(ROOT, "dictionaries", "de", "bigram.tsv"), "de")
bigram_stats(os.path.join(ROOT, "app", "src", "main", "assets", "en", "bigram.tsv"), "en")

# de <-> en overlap census (veto victims) using current files
de_low = collections.defaultdict(int)
for w, f, *_ in DE:
    de_low[w.lower()] = max(de_low[w.lower()], f)
en_low = collections.defaultdict(int)
for w, f, *_ in EN:
    en_low[w.lower()] = max(en_low[w.lower()], f)
victims = [(w, f_en, de_low[w]) for w, f_en in en_low.items() if f_en <= 20 and de_low.get(w, 0) >= 300]
print(f"-- current EN->DE veto-victim census (en_freq<=20, de_freq>=300): {len(victims)}")
for w, fe, fd in sorted(victims, key=lambda t: -t[2])[:12]:
    print(f"    {w:<12} en {fe}  de {fd}")
