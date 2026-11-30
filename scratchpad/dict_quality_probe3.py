# Probe 3: capitalized surfaces, embedded-space rows, bigram key hygiene, EN check leftovers.
import collections, os, sys
sys.stdout.reconfigure(encoding="utf-8")
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

def load(path):
    rows = []
    with open(path, encoding="utf-8") as f:
        for line in f:
            p = line.rstrip("\n").split("\t")
            if len(p) >= 2:
                rows.append((p[0], int(p[1]) if p[1].isdigit() else 0, p[2] if len(p) > 2 else ""))
    return rows

DE = load(os.path.join(ROOT, "dictionaries", "de", "dict.tsv"))
EN = load(os.path.join(ROOT, "app", "src", "main", "assets", "en", "dict.tsv"))

print("-- capitalized surfaces present?")
for w in ["Bitte","Danke","Hallo","Tschüss","Grüße","Gruß","Ich","OK","Okay","Super","Hi","Hey","Ciao","Moin","Servus","Nix"]:
    hits = [r for r in DE if r[0] == w]
    print(f"   {w!r:<12} -> {hits if hits else 'MISSING'}")

space_rows = [r for r in DE if " " in r[0]]
space_rows.sort(key=lambda r: -r[1])
print(f"-- DE rows with embedded space: {len(space_rows)}; top 15:")
for w, f, pos in space_rows[:15]:
    print(f"   {w!r}  freq {f}  {pos}")

# bigram key hygiene: punctuation-attached prevs / words
bad_prev, bad_word = 0, 0
samples = []
with open(os.path.join(ROOT, "dictionaries", "de", "bigram.tsv"), encoding="utf-8") as f:
    for line in f:
        p = line.rstrip("\n").split("\t")
        if len(p) != 3: continue
        prev, w = p[0], p[1]
        if not prev.isalpha(): bad_prev += 1; samples.append(("prev", prev, w, p[2]))
        if not w.isalpha(): bad_word += 1; samples.append(("word", prev, w, p[2]))
print(f"-- de bigram rows with non-alpha prev: {bad_prev}, non-alpha word: {bad_word}")
for s in samples[:10]:
    print("   ", s)

# orphan bigram word samples
words = {r[0].lower() for r in DE}
orph = []
with open(os.path.join(ROOT, "dictionaries", "de", "bigram.tsv"), encoding="utf-8") as f:
    for line in f:
        p = line.rstrip("\n").split("\t")
        if len(p) == 3 and p[1].lower() not in words:
            orph.append((p[0], p[1], p[2]))
orph.sort(key=lambda t: -int(t[2]))
print(f"-- orphan bigram rows: {len(orph)}; heaviest 12: {orph[:12]}")

# EN leftovers: entity fragments, single letters, y-all class
ent = {"nbsp","amp","quot","lt","gt","mdash","ndash","hellip"}
print("-- EN entity-like:", [(w, f) for w, f, _ in sorted(EN, key=lambda r: -r[1]) if w.lower() in ent][:10])
print("-- EN single-letter rows:", [(w, f) for w, f, _ in EN if len(w) == 1][:12])
for w in ["y'all", "o'clock", "rock 'n' roll", "ma'am"]:
    hits = [r for r in EN if r[0] == w]
    print(f"   EN {w!r} -> {hits if hits else 'MISSING'}")

# how many DE rows have freq 1 and VERB tag (D-462 tail shape)
v1 = [r for r in DE if r[1] <= 1 and "VERB" in r[2]]
print(f"-- DE freq<=1 VERB rows: {len(v1)} (sample: {[r[0] for r in v1[:10]]})")
f1 = [r for r in DE if r[1] <= 1]
print(f"-- DE freq<=1 rows total: {len(f1)}")
