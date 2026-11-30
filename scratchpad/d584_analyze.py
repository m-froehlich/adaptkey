# -*- coding: utf-8 -*-
"""D-584 (M4) Ist-Analyse: DE-Bigramm-Hygiene + EN-Bigramm-Refresh-Befund.
Read-only on data; reports land in scratchpad/. Run from repo root."""
import io, os, re, sys, collections
sys.stdout.reconfigure(encoding="utf-8", errors="backslashreplace")

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DE_DICT = os.path.join(ROOT, "dictionaries", "de", "dict.tsv")
DE_BIG = os.path.join(ROOT, "dictionaries", "de", "bigram.tsv")
EN_DICT = os.path.join(ROOT, "app", "src", "main", "assets", "en", "dict.tsv")
EN_BIG = os.path.join(ROOT, "app", "src", "main", "assets", "en", "bigram.tsv")

def load_dict(path):
    words = {}
    with io.open(path, encoding="utf-8") as f:
        for line in f:
            parts = line.rstrip("\n").split("\t")
            if len(parts) >= 1 and parts[0]:
                w = parts[0]
                freq = int(parts[1]) if len(parts) > 1 and parts[1].isdigit() else 0
                pos = parts[2] if len(parts) > 2 else ""
                # keep highest freq per surface
                if w not in words or words[w][0] < freq:
                    words[w] = (freq, pos)
    return words

def load_bigram(path):
    rows = []
    with io.open(path, encoding="utf-8") as f:
        for line in f:
            parts = line.rstrip("\n").split("\t")
            if len(parts) == 3:
                rows.append((parts[0], parts[1], int(parts[2])))
    return rows

ALPHA_DE = re.compile(r"^[a-zäöüß]+$")
ALPHA_EN = re.compile(r"^[a-z']+$")

de = load_dict(DE_DICT)
en = load_dict(EN_DICT)
de_big = load_bigram(DE_BIG)
en_big = load_bigram(EN_BIG)

print("de dict words: %d | de bigram rows: %d" % (len(de), len(de_big)))
print("en dict words: %d | en bigram rows: %d" % (len(en), len(en_big)))

# --- mojibake check: look at raw bytes of suspicious lines
def show_bytes(path, needle):
    with io.open(path, "rb") as f:
        for i, line in enumerate(f, 1):
            if needle.encode("utf-8") in line or (b"\xc7" in line):
                print("  %s:%d: %r" % (os.path.basename(path), i, line[:60]))
                if i > 4000: break

print("\n== bytes of 'f*r' third row (mojibake probe) ==")
with io.open(DE_BIG, "rb") as f:
    for i, line in enumerate(f, 1):
        if i == 3:
            print("  raw:", line)
            break

# --- fur integrity: how does dict.tsv spell für?
print("\n== 'für' in de dict ==")
for w in ("für", "f\xc7r", "fur"):
    if w in de:
        print("  dict has %r freq=%d pos=%s" % (w, de[w][0], de[w][1]))

# count suspicious prev/next tokens in de bigram that contain non-standard latin
WEIRD = re.compile(r"[^\x00-\x7fäöüßÄÖÜ]")
weird_prev = collections.Counter()
weird_next = collections.Counter()
for p, n, c in de_big:
    if WEIRD.search(p): weird_prev[p] += c
    if WEIRD.search(n): weird_next[n] += c
print("\n== de bigram tokens with unusual non-ASCII (top 25 by count) ==")
for w, c in weird_prev.most_common(15): print("  prev %r %d" % (w, c))
for w, c in weird_next.most_common(10): print("  next %r %d" % (w, c))

# --- orphans
def orphans(big, d, name):
    oprev, onext = [], []
    for p, n, c in big:
        if p not in d: oprev.append((p, n, c))
        if n not in d: onext.append((p, n, c))
    orows = [r for r in big if r[0] not in d or r[1] not in d]
    print("\n== %s orphans: %d rows (prev-side words: %d, next-side words: %d)" % (name, len(orows), len(oprev), len(onext)))
    return orows

de_orph = orphans(de_big, de, "DE")
en_orph = orphans(en_big, en, "EN")

# --- classify DE orphans: EN leakage (both sides known in EN dict, neither in DE)
en_leak = [r for r in de_orph if r[0] in en and r[1] in en]
print("  of which both-sides-EN-known: %d" % len(en_leak))

# non-alpha keys
nonalpha = [r for r in de_big if not (ALPHA_DE.match(r[0]) and ALPHA_DE.match(r[1]))]
print("  non-alpha-key rows (current data): %d" % len(nonalpha))
for r in sorted(nonalpha, key=lambda x: -x[2])[:15]:
    print("    %r %r %d" % r)

# --- dump review lists
def dump(path, rows, header):
    with io.open(path, "w", encoding="utf-8") as f:
        f.write(header + "\n")
        for r in rows:
            f.write("%s\t%s\t%d\n" % r)

dump(os.path.join(ROOT, "scratchpad", "d584_de_orphan_rows.tsv"),
     sorted(de_orph, key=lambda x: -x[2]),
     "# D-584 review: DE bigram rows with prev/next not in dict.tsv (prev, next, count)")
dump(os.path.join(ROOT, "scratchpad", "d584_de_en_leakage.tsv"),
     sorted(en_leak, key=lambda x: -x[2]),
     "# D-584 review: EN-leakage pairs inside the DE bigram table (both words EN-known, neither DE-known)")
dump(os.path.join(ROOT, "scratchpad", "d584_de_nonalpha.tsv"),
     sorted(nonalpha, key=lambda x: -x[2]),
     "# D-584 review: DE bigram rows with non-alpha keys")

# orphan WORDS (unique) with total count and best dict-similarity hint
owords = collections.Counter()
for p, n, c in de_orph:
    if p not in de: owords[p] += c
    if n not in de: owords[n] += c
with io.open(os.path.join(ROOT, "scratchpad", "d584_de_orphan_words.tsv"), "w", encoding="utf-8") as f:
    f.write("# D-584 review: orphan words in DE bigram (word, total_count, in_en_dict, en_freq)\n")
    for w, c in owords.most_common():
        eninfo = "y\t%d" % en[w][0] if w in en else "n\t-"
        f.write("%s\t%d\t%s\n" % (w, c, eninfo))
print("  unique orphan words: %d" % len(owords))

# --- chat context coverage (current state, the M2 baseline numbers to verify)
print("\n== DE chat-context continuation counts (current) ==")
for ctx in ("ich", "du", "hab", "jetzt", "mal", "danke", "gute", "hallo", "wie", "bis", "alles", "liebe", "viele", "macht"):
    conts = [(n, c) for p, n, c in de_big if p == ctx]
    conts.sort(key=lambda x: -x[1])
    print("  %-7s %3d continuations | top: %s" % (ctx, len(conts), ", ".join("%s %d" % t for t in conts[:6])))

# --- EN hygiene
en_nonalpha = [r for r in en_big if not ALPHA_EN.match(r[0]) or not ALPHA_EN.match(r[1])]
print("\n== EN non-alpha rows: %d (top 10)" % len(en_nonalpha))
for r in sorted(en_nonalpha, key=lambda x: -x[2])[:10]:
    print("    %r %r %d" % r)
weird_en = collections.Counter()
for p, n, c in en_big:
    if re.search(r"[^\x00-\x7f']", p): weird_en[p] += c
    if re.search(r"[^\x00-\x7f']", n): weird_en[n] += c
print("  EN tokens with non-ASCII (top 10): %s" % ", ".join("%r %d" % t for t in weird_en.most_common(10)))

# EN nbsp/entity check (post-D-575 state)
print("\n== EN artifact contexts ==")
for w in ("nbsp", "amp", "lt", "GT", "gt", "ndash", "mdash", "quot"):
    hitp = sum(c for p, n, c in en_big if p == w)
    hitn = sum(c for p, n, c in en_big if n == w)
    ind = w in en
    print("  %-6s dict=%s bigram prev=%d next=%d" % (w, "y" if ind else "n", hitp, hitn))

dump(os.path.join(ROOT, "scratchpad", "d584_en_orphan_rows.tsv"),
     sorted(en_orph, key=lambda x: -x[2]),
     "# D-584 review: EN bigram rows with prev/next not in en dict.tsv (prev, next, count)")
owords_en = collections.Counter()
for p, n, c in en_orph:
    if p not in en: owords_en[p] += c
    if n not in en: owords_en[n] += c
with io.open(os.path.join(ROOT, "scratchpad", "d584_en_orphan_words.tsv"), "w", encoding="utf-8") as f:
    f.write("# D-584 review: orphan words in EN bigram (word, total_count)\n")
    for w, c in owords_en.most_common():
        f.write("%s\t%d\n" % (w, c))
print("  unique EN orphan words: %d" % len(owords_en))
print("\ndone.")
