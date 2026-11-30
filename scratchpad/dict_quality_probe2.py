# Scratchpad probe 2: artifact classes, bigram coverage, tag sanity, apostrophe gap.
import collections, os, re, sys
sys.stdout.reconfigure(encoding="utf-8")
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

def load(path):
    rows = []
    with open(path, encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n")
            if not line: continue
            p = line.split("\t")
            rows.append((p[0], int(p[1]) if len(p) > 1 and p[1].isdigit() else 0,
                         p[2] if len(p) > 2 else "", p[3] if len(p) > 3 else ""))
    return rows

DE = load(os.path.join(ROOT, "dictionaries", "de", "dict.tsv"))
de_sorted = sorted(DE, key=lambda r: -r[1])

# 1) HTML-entity / markup artefacts
ENT = {"nbsp","amp","quot","lt","gt","copy","reg","mdash","ndash","hellip","rsquo","lsquo",
       "ldquo","rdquo","middot","bull","deg","plusmn","sup2","trade","eacute","szlig"}
print("-- HTML-entity-like tokens present:")
for w, f, *_ in de_sorted:
    if w.lower() in ENT:
        print(f"   {w!r:<10} freq {f}")

# 2) high-freq 1-3 letter lowercase tokens (sanity)
print("-- lowercase <=3 letters, freq>2000:")
for w, f, pos, lem in de_sorted:
    if len(w) <= 3 and w.islower() and f > 2000:
        print(f"   {w!r:<8} freq {f}  {pos}")

# 3) mojibake patterns
moji = [r for r in DE if re.search(r"[ÃÂâ€]|Ã©|Ã¼|Ã¤|Ã¶|â€", r[0])]
print(f"-- mojibake-pattern rows: {len(moji)}; sample: {[m[0] for m in moji[:12]]}")

# 4) pre-reform / archaic spellings
probe = ["aßt", "daßt", "muß", "sass", "gemäß", " daß", "schloss", "buk", "wob", "gor", "sä", "стант"]
for w in ["aßt","daßt","mußt","muß","sass","statt","buk","wob","gor","glichen","erbleich"]:
    hit = [r for r in DE if r[0] == w]
    print(f"   {w!r:<10} -> {hit}")

# 5) lowercase NOUN-only rows in German (tag sanity; German nouns are capitalised)
lcn = [r for r in DE if r[0][0].islower() and r[2] == "NOUN"]
lcn_sorted = sorted(lcn, key=lambda r: -r[1])
print(f"-- DE lowercase NOUN-only rows: {len(lcn)}; top 15:")
for w, f, pos, lem in lcn_sorted[:15]:
    print(f"   {w!r:<15} freq {f}")

# 6) apostrophe rows + colloquial gap probes
print("-- DE apostrophe rows:", [r[0] for r in DE if "'" in r[0]][:10], "(count:",
      sum(1 for r in DE if "'" in r[0]), ")")
for w in ["geht's","gibt's","ist's","war's","hat's","kommt's","okay","okeh","haha","hi","hey",
          "ciao","tschüss","tschuess","nö","jein","danke","dankeschön","hallo","moin","servus",
          "liebe","lieber","gruß","viele","grüße","bitte","gerne","super","toll","cool","krass",
          "gar","nix","kriegen","deins","meins","unsrer","username"]:
    hit = [r for r in DE if r[0] == w]
    print(f"   {w!r:<14} -> {'freq '+str(hit[0][1])+' '+hit[0][2] if hit else 'MISSING'}")

# 7) bigram coverage
prev_count = collections.Counter()
pair = {}
words = {r[0].lower() for r in DE}
orphans = 0
with open(os.path.join(ROOT, "dictionaries", "de", "bigram.tsv"), encoding="utf-8") as f:
    for line in f:
        p = line.rstrip("\n").split("\t")
        if len(p) != 3: continue
        prev, w, c = p[0], p[1], int(p[2])
        prev_count[prev.lower()] += 1
        pair[prev.lower()] = pair.get(prev.lower(), 0) + c
        if w.lower() not in words:
            orphans += 1
print(f"-- de bigram: distinct prev words: {len(prev_count)}, orphan rows (word not in dict): {orphans}")
top_prevs = [w for w, *_ in de_sorted[:200]]
have = sum(1 for w in top_prevs if prev_count.get(w.lower()))
print(f"-- top-200 unigrams with >=1 bigram continuation: {have}/200")
for w in ["der","die","und","ist","ich","nicht","mal","jetzt","danke","hab","hat","sehr","auch","noch","aber"]:
    print(f"   continuations of {w!r}: {prev_count.get(w.lower(), 0)}")

# 8) DE top-50 continued sanity: what's between rank 30-60?
print("-- DE ranks 30-60:")
for w, f, pos, lem in de_sorted[29:60]:
    print(f"   {f:>8}  {w:<18} {pos}")
