# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): one table row per language from the round_report.txt files of language_round.py.
#
#   python round_summary.py [<code> ...]

import re
import sys

import word_forms


def main(codes):
    print("| Language | Rows before → after | Word families | Forms file | Lowered / raised | Words added | Names | Links added / changed / removed |")
    print("|---|---|---|---|---|---|---|---|")
    for folder in sorted(path.parent for path in (word_forms.BASE / "dumps").glob("*/round_report.txt")):
        code = folder.name
        if codes and code not in codes:
            continue
        text = (folder / "round_report.txt").read_text(encoding="utf-8")

        def find(pattern, last=False):
            hits = re.findall(pattern, text)
            return (hits[-1] if last else hits[0]) if hits else "–"

        before = sum(1 for _ in open(folder / "dict_start.tsv", encoding="utf-8"))
        after = sum(1 for _ in open(word_forms.dictionary_path(code), encoding="utf-8"))
        changed = find(r"scale [\d.]+, (\d+) lowered, (\d+) raised")
        links = find(r"\{'added': (\d+), 'changed': (\d+), 'removed': (\d+)\}")
        print(f"| {code} | {before:,} → {after:,} | {int(find(r'forms.tsv: (\d+) lexemes', True)):,} | {find(r'bundle sets, ([\d.]+ MB)', True)} | "
              f"{' / '.join(changed)} | {find(r'vocabulary: (\d+) added')} | {find(r'readings: (\d+) are names')} | {' / '.join(links)} |")


if __name__ == "__main__":
    main(sys.argv[1:])
