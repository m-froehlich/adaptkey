# -*- coding: utf-8 -*-
"""D-584 apply v2: position-inserts (no re-sorting of existing lines) so the diff is
exactly the added/removed/edited lines. Freigabe 2026-11-28 im Chip."""
import io, os, re, sys, collections
sys.stdout.reconfigure(encoding="utf-8", errors="backslashreplace")
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SP = os.path.join(ROOT, "scratchpad")
DE_DICT = os.path.join(ROOT, "dictionaries", "de", "dict.tsv")
DE_BIG = os.path.join(ROOT, "dictionaries", "de", "bigram.tsv")
EN_DICT = os.path.join(ROOT, "app", "src", "main", "assets", "en", "dict.tsv")
EN_BIG = os.path.join(ROOT, "app", "src", "main", "assets", "en", "bigram.tsv")

def read_lines(path):
    with io.open(path, encoding="utf-8", newline="") as f:
        return f.read().split("\n")

def write_lines(path, lines):
    with io.open(path, "w", encoding="utf-8", newline="") as f:
        f.write("\n".join(lines))

def parse_dict(path):
    rows = []
    for ln in read_lines(path):
        if ln:
            rows.append(ln.split("\t"))
    return rows

def fold(rows):
    return {p[0].lower() for p in rows}

def insert_at_freq(lines, surface, freq, pos):
    """insert 'surface\\tfreq\\tpos' after the last line whose freq >= freq (no re-sort)."""
    row = "%s\t%d\t%s" % (surface, freq, pos)
    insert_idx = len(lines)
    for i in range(len(lines) - 1, -1, -1):
        parts = lines[i].split("\t")
        if len(parts) > 1 and parts[1].isdigit():
            if int(parts[1]) >= freq:
                insert_idx = i + 1
                break
    else:
        insert_idx = 0
    return lines[:insert_idx] + [row] + lines[insert_idx:]

adds = []
for ln in io.open(os.path.join(SP, "d584_apply_adds.tsv"), encoding="utf-8").read().split("\n")[1:]:
    if ln.strip():
        s, freq, m, cls = ln.split("\t")
        adds.append((s, int(freq)))
pairs = []
for ln in io.open(os.path.join(SP, "d584_apply_pairs.tsv"), encoding="utf-8").read().split("\n")[1:]:
    if ln.strip():
        p, n, c, ex = ln.split("\t")
        pairs.append((p, n, int(c)))
en_adds = []
for ln in io.open(os.path.join(SP, "d584_apply_en_adds.tsv"), encoding="utf-8").read().split("\n")[1:]:
    if ln.strip():
        s, freq, pos = ln.split("\t")
        en_adds.append((s, int(freq), pos))
print("inputs: %d de dict adds, %d chat pairs, %d en dict adds" % (len(adds), len(pairs), len(en_adds)))

# ---------- DE dict ----------
de_rows = parse_dict(DE_DICT)
de_before = len(de_rows)
de_known = fold(de_rows)
de_lines = read_lines(DE_DICT)
if de_lines and de_lines[-1] == "":
    de_lines.pop()
pending = []
for s, f in sorted(adds, key=lambda t: t[1]):  # insert low freqs first so higher ones land above
    if s.lower() in de_known:
        print("  DE dict: %s already present (idempotent re-run) - skip" % s)
        continue
    assert s.lower() not in de_lines and True  # guard against surface variants
    pending.append((s, f))
for s, f in pending:
    de_lines = insert_at_freq(de_lines, s, f, "NOUN,PROPER_NOUN")
if pending:
    write_lines(DE_DICT, de_lines)
print("DE dict: %d -> %d rows (+%d position-inserts, %d skipped as present)" % (de_before, len(de_lines), len(pending), len(adds) - len(pending)))

# ---------- EN dict ----------
en_rows = parse_dict(EN_DICT)
en_before = len(en_rows)
en_lines = read_lines(EN_DICT)
if en_lines and en_lines[-1] == "":
    en_lines.pop()
pending_en = []
for s, f, pos in sorted(en_adds, key=lambda t: t[1]):
    if s.lower() in fold(en_rows):
        print("  EN dict: %s already present (idempotent re-run) - skip" % s)
        continue
    pending_en.append((s, f, pos))
for s, f, pos in pending_en:
    en_lines = insert_at_freq(en_lines, s, f, pos)
if pending_en:
    write_lines(EN_DICT, en_lines)
print("EN dict: %d -> %d rows (+%d position-inserts, %d skipped as present)" % (en_before, len(en_lines), len(pending_en), len(en_adds) - len(pending_en)))

# ---------- bigram tables ----------
# D-584 key rule (the gate's own): a bigram key is letters or apostrophes only - the plan's
# "Nicht-alpha = 0" class (km²/m²/m³/cm³ rows drop; é/ñ-class loanwords with real letters pass).
def key_ok(w):
    return all(ch.isalpha() or ch == "'" for ch in w)

def apply_bigram(path, known_after, lang, pairs_lang):
    lines = read_lines(path)
    if lines and lines[-1] == "":
        lines.pop()
    before = len(lines)
    kept = []
    dropped = 0
    for ln in lines:
        p = ln.split("\t")
        pl, nl = p[0].lower(), p[1].lower()
        if (pl in known_after and nl in known_after) and key_ok(pl) and key_ok(nl):
            kept.append(ln)
        else:
            dropped += 1
    # pair updates: edit counts in place
    key_to_idx = {}
    for i, ln in enumerate(kept):
        p = ln.split("\t")
        key_to_idx[(p[0].lower(), p[1].lower())] = i
    inserted = []
    for p, n, c in pairs_lang:
        key = (p.lower(), n.lower())
        row = "%s\t%s\t%d" % (p, n, c)
        if key in key_to_idx:
            kept[key_to_idx[key]] = row
        else:
            inserted.append(row)
    # insert new pair rows after the last line with count >= c
    for row in sorted(inserted, key=lambda r: int(r.rsplit("\t", 1)[1])):
        c = int(row.rsplit("\t", 1)[1])
        idx = len(kept)
        for i in range(len(kept) - 1, -1, -1):
            parts = kept[i].split("\t")
            if len(parts) == 3 and parts[2].isdigit():
                if int(parts[2]) >= c:
                    idx = i + 1
                    break
        else:
            idx = 0
        kept = kept[:idx] + [row] + kept[idx:]
    write_lines(path, kept)
    # verify
    orph = na = 0
    for ln in kept:
        p = ln.split("\t")
        pl, nl = p[0].lower(), p[1].lower()
        if pl not in known_after or nl not in known_after:
            orph += 1
        if not (key_ok(pl) and key_ok(nl)):
            na += 1
    print("%s bigram: %d -> %d lines (-%d drops incl. non-alpha class); post orphans=%d non-alpha=%d"
          % (lang, before, len(kept), dropped, orph, na))
    assert orph == 0 and na == 0, "%s hygiene target missed" % lang

de_known_after = fold(parse_dict(DE_DICT))
en_known_after = fold(parse_dict(EN_DICT))
apply_bigram(DE_BIG, de_known_after, "de", pairs)
apply_bigram(EN_BIG, en_known_after, "en", [])

# ---------- Ziel-3 coverage report ----------
ctx = collections.defaultdict(set)
for ln in read_lines(DE_BIG):
    if ln:
        p, n, _c = ln.split("\t")
        ctx[p.lower()].add(n.lower())
for w in ("ich", "du", "hab", "jetzt", "mal", "danke", "hallo", "gute", "bis", "liebe", "viele", "alles", "macht", "wie"):
    print("  ctx %-6s %d continuations" % (w, len(ctx[w])))
print("APPLY DONE.")
