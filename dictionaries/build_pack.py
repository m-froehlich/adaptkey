# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): builds a language pack with word forms (data level 2).
#
#   python build_pack.py <code> <version> [<target.zip>]     default target: dumps/<code>/adaptkey-lang-<code>.zip, a test pack
#
# The word pairs are cleaned on the way (the checks of quality_gate.py: a word that is not in the dictionary, no letters, foreign
# pairs), so the large bigram.tsv files need not be committed again. A test pack needs a higher version than the installed one.

import sys
import zipfile

import word_forms

OPTIONAL = ["hints.tsv", "abbreviations.tsv", "diacritics.tsv", "forms.tsv"]
DATA_LEVEL = 2


def clean_pairs(path, words):
    kept, seen = [], 0
    with open(path, encoding="utf-8") as pairs:
        for line in pairs:
            seen += 1
            first, second = line.split("\t")[:2]
            if first in words and second in words and first.isalpha() and second.isalpha() or \
                    "'" in first + second and first in words and second in words:
                kept.append(line)
    return kept, seen


def main(code, version, target):
    folder = word_forms.BASE / code
    dictionary = (folder / "dict.tsv").read_text(encoding="utf-8")
    words = {line.split("\t", 1)[0].lower() for line in dictionary.split("\n") if line}
    pairs, seen = clean_pairs(folder / "bigram.tsv", words)
    elided = folder / "apostrophe_pairs.tsv"
    if elided.exists():
        more, _ = clean_pairs(elided, words)
        given = {tuple(line.split("\t")[:2]) for line in more}
        pairs = more + [line for line in pairs if tuple(line.split("\t")[:2]) not in given]
    with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as pack:
        pack.writestr("dict.tsv", dictionary)
        pack.writestr("bigram.tsv", "".join(pairs))
        for name in OPTIONAL:
            if (folder / name).exists():
                pack.write(folder / name, name)
        pack.writestr("version.txt", f"{version}\n{code}\n{DATA_LEVEL}\n")
    print(f"{target}: version {version}, {len(words)} words, {len(pairs)} of {seen} word pairs, {target.stat().st_size / 1e6:.1f} MB")


if __name__ == "__main__":
    if len(sys.argv) not in (3, 4):
        sys.exit("usage: python build_pack.py <code> <version> [<target.zip>]")
    main(sys.argv[1], int(sys.argv[2]), word_forms.Path(sys.argv[3]) if len(sys.argv) == 4
         else word_forms.BASE / "dumps" / sys.argv[1] / f"adaptkey-lang-{sys.argv[1]}.zip")
