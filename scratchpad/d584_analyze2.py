# -*- coding: utf-8 -*-
"""D-584 (M4) Ist-Analyse v2: orphan test mirrors the runtime (all lookups via .lowercase(),
see InMemoryDictionaryStore: unigrams keyed entry.word.lowercase(), bigram keys
previousWord.lowercase()+sep+word.lowercase()). Read-only on data; reports -> scratchpad/."""
import io, os, re, sys, collections
sys.stdout.reconfigure(encoding="utf-8", errors="backslashreplace")

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DE_DICT = os.path.join(ROOT, "dictionaries", "de", "dict.tsv")
DE_BIG = os.path.join(ROOT, "dictionaries", "de", "bigram.tsv")
EN_DICT = os.path.join(ROOT, "app", "src", "main", "assets", "en", "dict.tsv")
EN_BIG = os.path.join(ROOT, "app", "src", "main", "assets", "en", "bigram.tsv")

def load_dict(path):
    folded = {}
    surfaces = {}
    with io.open(path, encoding="utf-8") as f:
        for line in f:
            parts = line.rstrip("\n").split("\t")
            if len(parts) >= 1 and parts[0]:
                w = parts[0]
                freq = int(parts[1]) if len(parts) > 1 and parts[1].isdigit() else 0
                pos = parts[2] if len(parts) > 2 else ""
                surfaces[w] = max(freq, surfaces.get(w, 0))
                k = w.lowercase() if False else w.lower()
                if k not in folded or folded[k] < freq:
                    folded[k] = freq
    return folded, surfaces

def load_bigram(path):
    rows = []
    with io.open(path, encoding="utf-8") as f:
        for line in f:
            parts = line.rstrip("\n").split("\t")
            if len(parts) == 3 and parts[2].isdigit():
                rows.append((parts[0], parts[1], int(parts[2])))
    return rows

ALPHA_DE = re.compile(r"^[a-zäöüß]+$")
ALPHA_EN = re.compile(r"^[a-z']+$")

de_fold, de_surf = load_dict(DE_DICT)
en_fold, en_surf = load_dict(EN_DICT)
de_big = load_bigram(DE_BIG)
en_big = load_bigram(EN_BIG)
print("de dict: %d surfaces, %d folded keys | de bigram rows: %d" % (len(de_surf), len(de_fold), len(de_big)))
print("en dict: %d surfaces, %d folded keys | en bigram rows: %d" % (len(en_surf), len(en_fold), len(en_big)))

# sanity: the plan's known examples
for w in ("planck", "udssr", "arabien", "bar", "from", "university", "of", "bitte", "menschen"):
    print("  probe %-12s de=%s en=%s" % (w, "y(%d)" % de_fold[w] if w in de_fold else "-", "y(%d)" % en_fold[w] if w in en_fold else "-"))

def orphan_rows(big, fold):
    return [r for r in big if r[0].lower() not in fold or r[1].lower() not in fold]

de_orph = orphan_rows(de_big, de_fold)
en_orph = orphan_rows(en_big, en_fold)
print("\nDE orphan rows (runtime-folded): %d" % len(de_orph))
print("EN orphan rows (runtime-folded): %d" % len(en_orph))

# classify DE orphans
en_leak, nonalpha, both_unknown, one_unknown = [], [], [], []
for p, n, c in de_orph:
    pk, nk = p.lower(), n.lower()
    if not (ALPHA_DE.match(pk) and ALPHA_DE.match(nk)):
        nonalpha.append((p, n, c))
    elif pk in en_fold and nk in en_fold:
        en_leak.append((p, n, c))
    elif pk not in de_fold and nk not in de_fold:
        both_unknown.append((p, n, c))
    else:
        one_unknown.append((p, n, c))
print("  non-alpha-key rows: %d" % len(nonalpha))
print("  EN-leakage rows (both sides EN-known): %d" % len(en_leak))
print("  both sides unknown in de: %d" % len(both_unknown))
print("  exactly one side unknown: %d" % len(one_unknown))

# unique orphan words with total mass
owords = collections.Counter()
for p, n, c in de_orph:
    if p.lower() not in de_fold: owords[p.lower()] += c
    if n.lower() not in de_fold: owords[n.lower()] += c
print("  unique orphan words: %d" % len(owords))

# word-level classification: in en? in dict with different case (pure casing fix)?
casing_fix = [w for w in owords if w in de_fold]  # impossible by construction; kept for clarity
with io.open(os.path.join(ROOT, "scratchpad", "d584_de_orphan_words.tsv"), "w", encoding="utf-8") as f:
    f.write("# D-584 review: DE bigram orphan words (runtime-folded lookup)\n")
    f.write("# word\ttotal_count\tin_en\ten_freq\tclassification_hint\n")
    for w, c in owords.most_common():
        if w in en_fold:
            hint = "en-known (leakage word)"
        elif not ALPHA_DE.match(w):
            hint = "non-alpha"
        else:
            hint = "not in de, not in en -> review: real word (add to dict) or junk (drop rows)"
        f.write("%s\t%d\t%s\t%s\t%s\n" % (w, c, "y" if w in en_fold else "n",
                                          str(en_fold.get(w, "-")), hint))
with io.open(os.path.join(ROOT, "scratchpad", "d584_de_en_leakage.tsv"), "w", encoding="utf-8") as f:
    f.write("# D-584 review: EN-leakage rows in the DE bigram table (prev\tnext\tcount)\n")
    for r in sorted(en_leak, key=lambda x: -x[2]):
        f.write("%s\t%s\t%d\n" % r)
with io.open(os.path.join(ROOT, "scratchpad", "d584_de_nonalpha.tsv"), "w", encoding="utf-8") as f:
    f.write("# D-584 review: non-alpha-key rows in the DE bigram table (prev\tnext\tcount)\n")
    for r in sorted(nonalpha, key=lambda x: -x[2]):
        f.write("%s\t%s\t%d\n" % r)

# EN side classification
en_nonalpha = [r for r in en_orph if not (ALPHA_EN.match(r[0].lower()) and ALPHA_EN.match(r[1].lower()))]
en_clean_orph = [r for r in en_orph if (ALPHA_EN.match(r[0].lower()) and ALPHA_EN.match(r[1].lower()))]
print("\nEN orphan classes: non-alpha %d, alpha %d" % (len(en_nonalpha), len(en_clean_orph)))
owords_en = collections.Counter()
for p, n, c in en_orph:
    if p.lower() not in en_fold: owords_en[p.lower()] += c
    if n.lower() not in en_fold: owords_en[n.lower()] += c
with io.open(os.path.join(ROOT, "scratchpad", "d584_en_orphan_words.tsv"), "w", encoding="utf-8") as f:
    f.write("# D-584 review: EN bigram orphan words (runtime-folded lookup; word\ttotal_count)\n")
    for w, c in owords_en.most_common():
        f.write("%s\t%d\n" % (w, c))
with io.open(os.path.join(ROOT, "scratchpad", "d584_en_orphan_rows.tsv"), "w", encoding="utf-8") as f:
    f.write("# D-584 review: EN bigram orphan rows (prev\tnext\tcount)\n")
    for r in sorted(en_orph, key=lambda x: -x[2]):
        f.write("%s\t%s\t%d\n" % r)
print("  unique EN orphan words: %d" % len(owords_en))

# top of each DE class for a first look
print("\n== top EN-leakage rows in DE (25) ==")
for r in sorted(en_leak, key=lambda x: -x[2])[:25]:
    print("  %s -> %s (%d)" % r)
print("\n== top both-unknown orphan words (25, by mass) ==")
for w, c in owords.most_common(25):
    print("  %s (%d)%s" % (w, c, " [en]" if w in en_fold else ""))
print("\n== top non-alpha rows (15) ==")
for r in sorted(nonalpha, key=lambda x: -x[2])[:15]:
    print("  %s -> %s (%d)" % r)
print("\ndone.")
