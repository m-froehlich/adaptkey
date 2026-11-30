# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
# D-583: case-variant-Aufloesung + finale Aktionen je Kandidat.
# Nur lesen - schreibt scratchpad/d583_actions_draft.tsv.

import io
from pathlib import Path

DICT = Path("dictionaries/de/dict.tsv")


def main():
    index = {}
    for raw in io.open(DICT, encoding="utf-8"):
        p = raw.rstrip("\n").split("\t")
        index.setdefault(p[0], []).append((int(p[1]), p[2], p[3] if len(p) > 3 else ""))

    out = io.open("scratchpad/d583_actions_draft.tsv", "w", encoding="utf-8", newline="\n")
    out.write("word\tvariant_rows\n")
    for word in [l.split("\t")[0] for l in io.open("scratchpad/d583_candidates_status.tsv", encoding="utf-8").read().splitlines()[1:]]:
        variants = sorted({v for v in index if v.lower() == word.lower() and v != word})
        rows = []
        for v in variants:
            for f, pos, lem in index[v]:
                rows.append(f"{v}[freq={f} pos={pos} lemma={lem or '-'}]")
        out.write(f"{word}\t{' ; '.join(rows) if rows else '-'}\n")
    out.close()
    print("geschrieben: scratchpad/d583_actions_draft.tsv")
    # print interesting ones directly
    for line in io.open("scratchpad/d583_actions_draft.tsv", encoding="utf-8").read().splitlines()[1:]:
        w, v = line.split("\t")
        if v != "-":
            print(w, "->", v)


if __name__ == "__main__":
    main()
