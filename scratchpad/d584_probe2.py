# -*- coding: utf-8 -*-
"""D-584 probes 2: country coverage de/en, DE candidate tail, EN country casualties."""
import io, os, re, sys
sys.stdout.reconfigure(encoding="utf-8", errors="backslashreplace")
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

def load_fold(path):
    folded = {}
    with io.open(path, encoding="utf-8") as f:
        for line in f:
            p = line.rstrip("\n").split("\t")
            if p and p[0]:
                k = p[0].lower()
                freq = int(p[1]) if len(p) > 1 and p[1].isdigit() else 0
                if k not in folded or folded[k] < freq:
                    folded[k] = freq
    return folded

de = load_fold(os.path.join(ROOT, "dictionaries", "de", "dict.tsv"))
en = load_fold(os.path.join(ROOT, "app", "src", "main", "assets", "en", "dict.tsv"))

print("== DE country/region coverage ==")
for w in ["italien", "spanien", "frankreich", "england", "deutschland", "österreich", "schweiz",
          "polen", "niederlande", "belgien", "türkei", "griechenland", "portugal", "dänemark",
          "schweden", "norwegen", "finnland", "russland", "china", "japan", "indien", "usa",
          "amerika", "afrika", "asien", "amerikanisch", "europäisch", "bayern", "sachsen",
          "hessen", "thüringen", "brandenburg", "rheinland", "westfalen", "franken", "baden"]:
    print("  %-14s %s" % (w, "y %d" % de[w] if w in de else "-"))

print("\n== EN coverage (common words + countries) ==")
for w in ["united", "greece", "brazil", "mexico", "japan", "china", "india", "france", "germany",
          "italy", "spain", "austria", "switzerland", "europe", "africa", "asia", "america",
          "bureau", "testament", "isle", "cape", "gulf", "county", "isle", "mint", "mathbf"]:
    print("  %-12s %s" % (w, "y %d" % en[w] if w in en else "-"))

print("\n== DE dict-add candidate tail (mass 50-200), full list ==")
cands = []
with io.open(os.path.join(ROOT, "scratchpad", "d584_de_orphan_words.tsv"), encoding="utf-8") as f:
    for line in f:
        if line.startswith("#"): continue
        p = line.rstrip("\n").split("\t")
        w, c, inen = p[0], int(p[1]), p[2] == "y"
        alpha = re.compile(r"^[a-zäöüß]+$").match(w)
        if not inen and alpha:
            cands.append((w, c))
cands.sort(key=lambda x: -x[1])
tail = [(w, c) for w, c in cands if c < 200]
print("  (%d words)" % len(tail))
for i in range(0, len(tail), 8):
    print("  " + "  ".join("%s:%d" % (w, c) for w, c in tail[i:i+8]))

print("\n== EN orphan country-name scan ==")
COUNTRIES = {"greece","brazil","mexico","japan","china","india","france","germany","italy","spain",
"austria","switzerland","poland","sweden","norway","finland","denmark","russia","turkey","egypt",
"morocco","portugal","ireland","scotland","wales","israel","iran","iraq","syria","jordan","lebanon",
"qatar","kenya","nigeria","ghana","senegal","angola","zambia","zimbabwe","tanzania","ethiopia",
"thailand","vietnam","korea","taiwan","nepal","cambodia","laos","myanmar","sri","colombia","chile",
"argentina","uruguay","paraguay","bolivia","peru","ecuador","venezuela","bolivia","cuba","haiti",
"jamaica","panama","costa","dominican","albania","croatia","serbia","bosnia","slovakia","slovenia",
"estonia","latvia","lithuania","belarus","ukraine","moldova","georgia","armenia","azerbaijan","kazakhstan"}
hits = []
with io.open(os.path.join(ROOT, "scratchpad", "d584_en_orphan_words.tsv"), encoding="utf-8") as f:
    for line in f:
        if line.startswith("#"): continue
        w, c = line.rstrip("\n").split("\t")
        if w in COUNTRIES:
            hits.append((w, int(c)))
hits.sort(key=lambda x: -x[1])
print("  country-name orphans in EN bigram: %d" % len(hits))
for w, c in hits:
    print("    %-14s %d" % (w, c))
