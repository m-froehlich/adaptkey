# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-643 census (plan chip-casing-fixes.md, section 3a): the de stock corpus must never propose a
# wrong-cased continuation. The bigram rows carry fold keys only, so the wrong casing a chip can
# show comes from the bundled words entry (dict.tsv) that owns the fold key. Three classes:
#
#   A  dict.tsv rows whose surface is lowercase while the entry is noun-only
#      (POS subset of {NOUN, PROPER_NOUN}) - German capitalises every noun, so the surface is wrong.
#   B  bigram continuations whose fold-key entry resolves to a lowercase NON-noun surface, ranked by
#      the continuation evidence (total bigram count across prevs, and the share coming from
#      adjective-class prevs) - the "vielen dank" class: a noun reading is missing/mis-tagged.
#   C  bigram continuations with NO dict entry at all - the chip can only ever show the raw lowercase
#      wkey for these (the MSCI class at stock level).
#
# Read-only. Outputs:
#   scratchpad/d643_census_class_a.tsv   (wkey, surface, freq, pos)
#   scratchpad/d643_census_class_b.tsv   (wkey, surface, pos, cont_total, adj_total, top_prevs)
#   scratchpad/d643_census_class_c.tsv   (wkey, cont_total, top_prevs)
#   scratchpad/d643_review_list.md       (human review list with recommendations, top rows per class)

import csv
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DE = ROOT / "dictionaries" / "de"
NOUN_TAGS = {"NOUN", "PROPER_NOUN"}
CLASS_B_FLOOR = 20   # min total continuation count to enter the class-B review list
CLASS_C_FLOOR = 20   # same for class C
TOP_PREVS = 4        # prev examples kept per wkey


def read_tsv(path):
    rows = []
    with open(path, "r", encoding="utf-8", newline="") as fh:
        for line in fh:
            line = line.rstrip("\r\n")
            if not line:
                continue
            rows.append(line.split("\t"))
    return rows


def main():
    words = read_tsv(DE / "dict.tsv")
    bigrams = read_tsv(DE / "bigram.tsv")

    # dict.tsv: word, freq, pos[, lemma]. Fold map - a wkey may carry several file rows (the store's
    # PRIMARY KEY keeps only one; the LAST row in file order wins via INSERT OR REPLACE), so both the
    # winning row and the superseded duplicates matter to the review.
    by_fold = defaultdict(list)
    for parts in words:
        surface = parts[0]
        pos = set(parts[2].split(",")) if len(parts) > 2 and parts[2] else set()
        by_fold[surface.lowercase() if hasattr(str, "lowercase") else surface.lower()].append(
            {"surface": surface, "freq": int(parts[1]) if len(parts) > 1 and parts[1].isdigit() else 0,
             "pos": pos}
        )

    def entry(wkey):
        rows = by_fold.get(wkey)
        return rows[-1] if rows else None  # last row wins the store slot

    # ---- class A: lowercase noun-only surfaces ----
    class_a = []
    for wkey, rows in by_fold.items():
        win = rows[-1]
        if win["surface"] and win["surface"][0].islower() and win["pos"] and win["pos"] <= NOUN_TAGS:
            class_a.append((wkey, win["surface"], win["freq"], ",".join(sorted(win["pos"]))))
    class_a.sort(key=lambda r: -r[2])

    # ---- bigram aggregation for classes B and C ----
    cont_total = defaultdict(int)
    det_total = defaultdict(int)      # continuation count from determiner/cardinal-adjective prevs
    adj_total = defaultdict(int)      # continuation count from adjective-class prevs
    prev_examples = defaultdict(lambda: defaultdict(int))  # wkey -> prevkey -> count
    # D-643: the "vielen dank" evidence class - a lowercase continuation following a determiner,
    # article or cardinal adjective is a noun slot by German grammar (every German noun is
    # capitalised), so those prevs are the evidence a missing noun reading is hiding behind a
    # function-word tag. Kept as an explicit set: the fold tags of the function words themselves
    # ("der" OTHER) cannot identify them mechanically.
    DET_PREVS = {
        "der", "die", "das", "den", "dem", "des", "ein", "eine", "einen", "einem", "einer",
        "eines", "mein", "meine", "meinen", "meinem", "dein", "deine", "sein", "seine",
        "ihr", "ihre", "ihren", "ihrem", "unser", "unsere", "unseren", "euer", "eure",
        "kein", "keine", "keinen", "dieser", "diese", "dieses", "jeder", "jede", "jeden",
        "manch", "manche", "solch", "solche", "viel", "viele", "vielen", "voller",
        "guten", "gute", "besten", "beste", "herzlichen", "herzlich", "großen", "große",
        "kleinen", "kleine", "neuen", "neue", "letzten", "letzte", "nächsten", "nächste",
    }
    for parts in bigrams:
        prevkey, wkey, count = parts[0], parts[1], int(parts[2])
        cont_total[wkey] += count
        if prevkey in DET_PREVS:
            det_total[wkey] += count
        prev_entry = entry(prevkey)
        if prev_entry and "ADJECTIVE" in prev_entry["pos"]:
            adj_total[wkey] += count
        ex = prev_examples[wkey]
        ex[prevkey] += count

    def top_prevs(wkey):
        ranked = sorted(prev_examples[wkey].items(), key=lambda kv: -kv[1])[:TOP_PREVS]
        return "; ".join(f"{p}:{c}" for p, c in ranked)

    # ---- class B: lowercase non-noun surfaces with determiner-slot evidence ----
    # Scharf gestellt: kein Adjektiv- oder Verb-Anteil am Tag (korrekt kleine Adjektive wie
    # "deutschen" fliegen raus), und die geschlossen-Klasse (Pronomen/Artikel/Präposition/
    # Konjunktion/Partikel) ist ausgeschlossen - übrig bleiben genau die Homograph-Kandidaten
    # mit fehlender Nomellesung ("dank": Konposition im Stock, Substantiv fehlt).
    CLOSED_CLASS = {
        "er", "sie", "es", "ich", "du", "wir", "ihr", "sich", "ihn", "ihm", "uns", "euch",
        "man", "der", "die", "das", "den", "dem", "des", "ein", "eine", "einen", "einem",
        "einer", "eines", "kein", "keine", "keinen", "und", "oder", "aber", "denn", "weil",
        "dass", "wenn", "als", "wie", "so", "doch", "jedoch", "sondern", "bevor", "nachdem",
        "obwohl", "damit", "ob", "in", "im", "ins", "an", "am", "ans", "auf", "aus", "bei",
        "beim", "mit", "nach", "von", "vom", "zu", "zum", "zur", "vor", "hinter", "über",
        "unter", "neben", "zwischen", "durch", "um", "ums", "für", "gegen", "ohne",
        "nicht", "noch", "nur", "schon", "auch", "sehr", "immer", "wieder", "jetzt", "dann",
        "heute", "morgen", "gestern", "hier", "dort", "da", "etwa", "fast", "alle", "all",
        "vielleicht", "etwas", "nichts", "alles", "jeder", "jede", "jedes", "beide",
        "beiden", "beides", "erste", "ersten", "erster", "erstes", "letzte", "letzten",
    }
    class_b = []
    for wkey, total in cont_total.items():
        det = det_total[wkey]
        if det < CLASS_B_FLOOR:
            continue
        if wkey in CLOSED_CLASS:
            continue
        win = entry(wkey)
        if not win:
            continue  # class C
        pos = win["pos"]
        if win["surface"][0].isupper() or (pos and pos <= NOUN_TAGS):
            continue  # already capitalised, or noun-only (class A)
        if pos & {"ADJECTIVE", "VERB", "PROPER_NOUN", "NOUN"}:
            continue  # a non-noun reading beyond the function word - not a pure homograph case
        class_b.append((wkey, win["surface"], ",".join(sorted(pos)) or "-",
                        total, det, adj_total[wkey], top_prevs(wkey)))
    class_b.sort(key=lambda r: (-r[4], -r[3]))  # determiner-slot evidence first, then raw count

    # ---- class C: continuations with no dict entry at all ----
    class_c = []
    for wkey, total in cont_total.items():
        if total < CLASS_C_FLOOR or entry(wkey):
            continue
        class_c.append((wkey, total, adj_total[wkey], top_prevs(wkey)))
    class_c.sort(key=lambda r: (-r[2], -r[1]))

    # ---- write outputs ----
    with open(ROOT / "scratchpad" / "d643_census_class_a.tsv", "w", encoding="utf-8", newline="") as fh:
        fh.write("wkey\tsurface\tfreq\tpos\n")
        for wkey, surface, freq, pos in class_a:
            fh.write(f"{wkey}\t{surface}\t{freq}\t{pos}\n")
    with open(ROOT / "scratchpad" / "d643_census_class_b.tsv", "w", encoding="utf-8", newline="") as fh:
        fh.write("wkey\tsurface\tpos\tcont_total\tdet_total\tadj_total\ttop_prevs\n")
        for wkey, surface, pos, total, det, adj, prevs in class_b:
            fh.write(f"{wkey}\t{surface}\t{pos}\t{total}\t{det}\t{adj}\t{prevs}\n")
    with open(ROOT / "scratchpad" / "d643_census_class_c.tsv", "w", encoding="utf-8", newline="") as fh:
        fh.write("wkey\tcont_total\tadj_total\ttop_prevs\n")
        for wkey, total, adj, prevs in class_c:
            fh.write(f"{wkey}\t{total}\t{adj}\t{prevs}\n")

    # ---- review list ----
    lines = [
        "# D-643 review list: de stock continuation casing",
        "",
        f"- dict.tsv rows: {len(words)}, fold keys: {len(by_fold)}, bigram rows: {len(bigrams)}",
        f"- class A (lowercase noun-only surfaces, recase candidates): {len(class_a)}",
        f"- class B (lowercase non-noun surfaces with determiner-slot evidence, floor {CLASS_B_FLOOR}): {len(class_b)}",
        f"- class C (continuations without any dict entry, floor {CLASS_C_FLOOR}): {len(class_c)}",
        "",
        "## A - recase candidates (surface lowercase, noun-only entry)",
        "",
        "| wkey | surface | freq | pos |",
        "|---|---|---|---|",
    ]
    for wkey, surface, freq, pos in class_a[:40]:
        lines.append(f"| {wkey} | {surface} | {freq} | {pos} |")
    if len(class_a) > 40:
        lines.append(f"| ... | {len(class_a) - 40} more in d643_census_class_a.tsv | | |")
    lines += ["", "## B - missing/mistagged noun readings (top by determiner-slot evidence)", "",
              "| wkey | surface | pos | cont_total | det_total | adj_total | top_prevs |", "|---|---|---|---|---|---|---|"]
    for wkey, surface, pos, total, det, adj, prevs in class_b[:40]:
        lines.append(f"| {wkey} | {surface} | {pos} | {total} | {det} | {adj} | {prevs} |")
    if len(class_b) > 40:
        lines.append(f"| ... | {len(class_b) - 40} more in d643_census_class_b.tsv | | | | |")
    lines += ["", "## C - continuations without a dict entry (raw-wkey class, top by adjective evidence)", "",
              "| wkey | cont_total | adj_total | top_prevs |", "|---|---|---|---|"]
    for wkey, total, adj, prevs in class_c[:25]:
        lines.append(f"| {wkey} | {total} | {adj} | {prevs} |")
    if len(class_c) > 25:
        lines.append(f"| ... | {len(class_c) - 25} more in d643_census_class_c.tsv | | |")
    lines += ["", "Decisions wanted per class: recase A / retag+recase B rows / add C surfaces.",
              "No dict.tsv change happens before the user's explicit decisions."]
    (ROOT / "scratchpad" / "d643_review_list.md").write_text("\n".join(lines) + "\n", encoding="utf-8")

    print(f"class A: {len(class_a)}  class B: {len(class_b)}  class C: {len(class_c)}")
    print("top B:", class_b[:12])
    print("top C:", class_c[:5])


if __name__ == "__main__":
    main()
