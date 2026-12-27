# -*- coding: utf-8 -*-
# D-616.5 (Q04/en) - Apply: 76 Mints ans Asset-Tail haengen (nach Nutzer-Go 2026-12-03).
#
# Merge-Konvention (§322/D-422): Append ohne Re-Sort, word/floor/POS-Tag/Lemma-Link.
# Alle Asserts aus der Review-Liste werden hier als harte Checks wiederholt.
# Bei jedem Assert-Fehler: kein Schreiben (fail-closed).
import collections
import math
import statistics
from collections import defaultdict

DICT = "app/src/main/assets/en/dict.tsv"
CAND_DEC = "scratchpad/d616_r5_decisions.tsv"
DE = "dictionaries/de/dict.tsv"
TAG = {"noun": "NOUN,OTHER", "verb": "VERB", "adjective": "ADJECTIVE"}
# D-444/Q05-Konvention: exakt-{NOUN}-Zeilen sind verboten (Bare-NOUN-Gate), Mint-NOUNe
# tragen NOUN,OTHER wie alle D-422-Formen nach dem Retrofit; VERB/ADJECTIVE allein sind
# die bestaetigte Praezedenz (AAing -> VERB, darker -> ADJECTIVE).
SRC = {"noun": ("dictionaries/en/wiktionary_nouns.tsv", 2),
       "verb": ("dictionaries/en/wiktionary_verbs.tsv", 5),
       "adjective": ("dictionaries/en/wiktionary_adjectives.tsv", 3)}

# ---- Bestand laden ----
raw = open(DICT, "rb").read()
trailing_newline = raw.endswith(b"\n")  # Asset endet ohne Newline - Write-Pfad behandelt das
lines = raw.decode("utf-8").rstrip("\n").split("\n")
assert len(lines) == 88744, len(lines)
rows = []
by_exact = {}
by_lower = {}
for ln in lines:
    p = ln.split("\t")
    assert len(p) in (3, 4), p
    rows.append(p)
    by_exact[p[0]] = p
    assert p[0].lower() not in by_lower, f"case dupe: {p[0]}"
    by_lower[p[0].lower()] = p
n4 = sum(1 for p in rows if len(p) == 4)
assert n4 == 43395, n4

# ---- Ratios rekallibrieren (identische Logik wie Census) ----
def read_entries(path, mincols):
    out = []
    for i, line in enumerate(open(path, encoding="utf-8")):
        if i == 0:
            continue
        parts = line.rstrip("\n").split("\t")
        if len(parts) >= mincols:
            out.append((parts[0], parts[1:mincols]))
    return out

ratios = {}
for kind, (path, mincols) in SRC.items():
    vals = []
    for lemma, forms in read_entries(path, mincols):
        lr = by_exact.get(lemma)
        if lr is None or int(lr[1]) <= 0:
            continue
        for form in forms:
            if not form or form.lower() == lemma.lower():
                continue
            fr = by_exact.get(form)
            if fr is not None and int(fr[1]) > 0:
                vals.append(int(fr[1]) / int(lr[1]))
    ratios[kind] = statistics.median(vals)
assert abs(ratios["noun"] - 0.4071) < 0.001 and abs(ratios["verb"] - 0.4841) < 0.001
assert abs(ratios["adjective"] - 0.0667) < 0.001, ratios

# ---- Roh-Tabellen als Ground Truth laden (R3-Disziplin) ----
src_forms = {}
for kind, (path, mincols) in SRC.items():
    for lemma, forms in read_entries(path, mincols):
        src_forms[(kind, lemma)] = [f for f in forms if f]

# ---- De-Frequenz (Veto-Assert) ----
de_freq = {}
for line in open(DE, encoding="utf-8"):
    p = line.rstrip("\n").split("\t")
    if len(p) >= 2:
        w = p[0].lower()
        if w not in de_freq or int(p[1]) > de_freq[w]:
            de_freq[w] = int(p[1])

# ---- Mint-Zeilen aus der Entscheidungs-TSV ----
mints = []
seen = set()
for i, line in enumerate(open(CAND_DEC, encoding="utf-8")):
    if i == 0:
        assert line.startswith("kind\tlemma\tform")
        continue
    kind, lemma, form, lfq, mfq, pos, dec = line.rstrip("\n").split("\t")
    if dec != "MINT":
        continue
    assert form not in seen, f"duplicate mint: {form}"
    seen.add(form)
    mints.append(dict(kind=kind, lemma=lemma, form=form, lfq=int(lfq), floor=int(mfq)))
assert len(mints) == 76, len(mints)

new_rows = []
for m in mints:
    kind, lemma, form, lfq, floor = m["kind"], m["lemma"], m["form"], m["lfq"], m["floor"]
    # Bare-NOUN-Guard (D-444): kein neues Row mit exakt {NOUN}
    assert kind != "noun" or TAG[kind] == "NOUN,OTHER"
    # Lemma-Bedingungen
    lr = by_exact.get(lemma)
    assert lr is not None, f"lemma missing: {lemma}"
    assert len(lr) == 3, f"lemma not a 3-col own-lemma row: {lemma}"
    assert int(lr[1]) == lfq, f"lemma freq drifted: {lemma} {lr[1]} vs {lfq}"
    # Quellen-Bedingung (Ground Truth)
    assert form in src_forms[(kind, lemma)], f"form not in source row: {kind} {lemma} -> {form}"
    # Abwesenheit (case-insensitive Kollisionsregel)
    assert form.lower() not in by_lower, f"form present: {form}"
    # Floor
    assert floor == max(1, round(lfq * ratios[kind])), f"floor mismatch: {form} {floor}"
    assert floor >= 1
    # Veto-Assert
    if floor <= 20:
        assert de_freq.get(form.lower(), 0) < 300, f"veto victim: {form}"
    # Shape-Checks
    assert not any(ch in form for ch in (" ", "/", "'")), f"shape: {form}"
    # Case-Wiederherstellung exakt wie merge_wiktionary.restore_case
    cased = form
    if lemma[:1].isupper() and cased[:1].islower():
        cased = cased[0].upper() + cased[1:]
    new_rows.append((cased, floor, TAG[kind], lemma))
assert len(new_rows) == 76

# ---- Confusables-Pre-Check mit echter Scanner-Logik ueber Bestand + Mints ----
ADJ_ROWS = ["1234567890", "qwertyuiop", "asdfghjkl", "zxcvbnm"]
positions = {ch: (r, c) for r, row in enumerate(ADJ_ROWS) for c, ch in enumerate(row)}
adjacency = defaultdict(set)
for ch, (r, c) in positions.items():
    for other, (r2, c2) in positions.items():
        if other != ch and abs(r - r2) <= 1 and abs(c - c2) <= 1:
            adjacency[ch].add(other)

def ratio_factor(ratio):
    if ratio <= 1.0:
        return 0.0
    return min(1.0, math.log(ratio) / math.log(500.0))

newfreq = dict((p[0], int(p[1])) for p in rows)
for w, f, _, _ in new_rows:
    newfreq[w] = f
words_by_len = defaultdict(list)
for w, f in newfreq.items():
    words_by_len[len(w)].append(w)
mint_set = {w for w, _, _, _ in new_rows}
new_lemma = {w: l for w, _, _, l in new_rows}
existing_lemma = {}
for p in rows:
    if len(p) == 4:
        existing_lemma[p[0]] = p[3]
pairs = 0
for w in mint_set:
    word_set = set(words_by_len[len(w)])
    for i, ch in enumerate(w):
        for repl in adjacency.get(ch.lower(), ()):
            cand = w[:i] + (repl.upper() if ch.isupper() else repl) + w[i + 1:]
            if cand == w or cand not in word_set:
                continue
            if cand in mint_set:
                continue  # Mint-Mint-Paare untereinander gleichrangig, kein Flip-Risiko
            fw, fc = newfreq[w], newfreq[cand]
            fam = new_lemma.get(w)
            if existing_lemma.get(cand) == fam or cand == fam:
                continue
            s = max(ratio_factor(fc / max(fw, 1)), ratio_factor(fw / max(fc, 1)))
            if s >= 0.70:
                pairs += 1
                print(f"RISK: {s:.3f} {w}({fw}) <-> {cand}({fc})")
assert pairs == 0, f"{pairs} new confusable pairs >= AGGRESSIVE bar"

# ---- Schreiben: Original-Bytes unveraendert + 76 neue Zeilen ----
appendix = b"".join(
    (f"{w}\t{f}\t{tag}\t{lemma}\n").encode("utf-8") for w, f, tag, lemma in new_rows
)
sep = b"" if trailing_newline else b"\n"
with open(DICT, "wb") as fh:
    fh.write(raw + sep + appendix)

# ---- Post-Asserts ----
newraw = open(DICT, "rb").read()
assert newraw.startswith(raw), "original bytes modified - append-only violated"
newlines = newraw.decode("utf-8").rstrip("\n").split("\n")
assert len(newlines) == 88744 + 76 == len(newlines) == 88820, len(newlines)
newrows = [ln.split("\t") for ln in newlines]
assert sum(1 for p in newrows if len(p) == 4) == 43395 + 76 == 43471
lower = set()
for p in newrows:
    assert p[0].lower() not in lower, f"case dupe after: {p[0]}"
    lower.add(p[0].lower())
    if len(p) == 4:
        assert p[3] in by_exact, f"dangling lemma: {p[0]} -> {p[3]}"
        assert p[3] != p[0], f"self link: {p[0]}"
        assert len(by_exact[p[3]]) == 3, f"chain: {p[0]} -> {p[3]} (lemma has own lemma)"

print(f"APPLY OK: +{len(new_rows)} rows -> {len(newlines)} rows "
      f"({sum(1 for p in newrows if len(p) == 4)} linked)")
print("by kind:", dict(collections.Counter(r[2] for r in new_rows)))
