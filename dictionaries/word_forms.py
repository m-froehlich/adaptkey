# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms, plan `dictionary-word-forms.md`): the `forms.tsv` format - building, writing, reading and
# querying. The app's Kotlin reader follows the same rules; `test_word_forms.py` pins them.
#
#   python word_forms.py build <code>    dumps/<code>/paradigms.tsv -> dumps/<code>/forms.tsv, for lemmas in dict.tsv
#   python word_forms.py check <file>    verifies a forms.tsv on its own
#
# Format (UTF-8, LF, tab-separated, in this order; ids count up from 0 within their section):
#   #forms  1
#   B  <bundles>                          a bundle set: "NOM;SG|ACC;SG"
#   P  <cell> <cell> ...                  a pattern: "<prefix>+<suffix>:<bundle set id>", separated by spaces
#   L  <stem>  <pattern id>  <pos>  <features>
#
# A form is prefix + stem + suffix. The FIRST cell of a pattern is always the lemma, so the lemma needs no column of its
# own; if the lemma is no inflected form of its own paradigm, that cell carries bundle set 0, which is always empty.
# Ids are the line's position in its section, so no line has to repeat them.

import sys
from collections import Counter, defaultdict
from pathlib import Path

BASE = Path(__file__).resolve().parent
HEADER = "#forms\t1"


def common_part(a, b):
    """The longest common substring, the leftmost one of equal length."""
    best = ""
    for i in range(len(a)):
        while i + len(best) < len(a) and a[i:i + len(best) + 1] in b:
            best = a[i:i + len(best) + 1]
    return best


def stem_of(lemma, surfaces):
    stem = lemma
    for surface in sorted(surfaces):
        if stem not in surface:
            stem = common_part(stem, surface)
            if not stem:
                break
    return stem


def split(surface, stem):
    at = surface.index(stem)
    return surface[:at], surface[at + len(stem):]


class Forms:
    """The content of one forms.tsv: `bundles` (list of tuples), `patterns` (list of cell tuples), `lexemes`."""

    def __init__(self):
        self.bundles = [()]
        self.patterns = []
        self.lexemes = []
        self._bundle_ids = {(): 0}
        self._pattern_ids = {}
        self._by_stem = None
        self._by_affix = None

    def add(self, lemma, pos, features, cells):
        """`cells`: {surface: iterable of bundles}."""
        stem = stem_of(lemma, cells)
        surfaces = [lemma] + sorted(s for s in cells if s != lemma)
        pattern = []
        for surface in surfaces:
            key = tuple(sorted(cells.get(surface, ())))
            if key not in self._bundle_ids:
                self._bundle_ids[key] = len(self.bundles)
                self.bundles.append(key)
            pattern.append((*split(surface, stem), self._bundle_ids[key]))
        # The lemma stays first; the order of the rest must not depend on the stem.
        pattern = tuple(pattern[:1] + sorted(pattern[1:]))
        if pattern not in self._pattern_ids:
            self._pattern_ids[pattern] = len(self.patterns)
            self.patterns.append(pattern)
        self.lexemes.append((stem, self._pattern_ids[pattern], pos, features))

    def lemma(self, lexeme):
        prefix, suffix, _ = self.patterns[lexeme[1]][0]
        return prefix + lexeme[0] + suffix

    def cells(self, lexeme):
        """{surface: set of bundles} of one lexeme; the bare lemma cell without bundles is left out."""
        result = defaultdict(set)
        for prefix, suffix, bundles in self.patterns[lexeme[1]]:
            if bundles:
                result[prefix + lexeme[0] + suffix].update(self.bundles[bundles])
        return dict(result)

    def lexemes_of(self, surface):
        """
        Every lexeme the word belongs to, whatever its casing: split the word at every place, look the middle part up as a
        stem, keep the lexemes whose pattern has a cell with exactly that prefix and suffix.
        """
        if self._by_stem is None:
            self._by_stem = defaultdict(list)
            for lexeme in self.lexemes:
                self._by_stem[lexeme[0].lower()].append(lexeme)
            self._by_affix = defaultdict(set)
            for i, pattern in enumerate(self.patterns):
                for prefix, suffix, _ in pattern:
                    self._by_affix[(prefix.lower(), suffix.lower())].add(i)
        key = surface.lower()
        found = []
        for start in range(len(key) + 1):
            for end in range(start, len(key) + 1):
                patterns = self._by_affix.get((key[:start], key[end:]))
                if patterns:
                    found += [x for x in self._by_stem.get(key[start:end], ()) if x[1] in patterns]
        return list(dict.fromkeys(found))

    def forms(self, surface, wanted):
        """[(form, lexeme, matching bundles)] for every lexeme of the word; empty when nothing fits."""
        wanted = set(wanted)
        result = []
        for lexeme in self.lexemes_of(surface):
            for form, bundles in self.cells(lexeme).items():
                matching = sorted(b for b in bundles if wanted <= set(b.split(";")))
                if matching:
                    result.append((form, lexeme, matching))
        return result

    def write(self, path):
        """Frequent bundle sets and patterns first: their ids are the short ones."""
        used = Counter(lexeme[1] for lexeme in self.lexemes)
        order = sorted(range(len(self.patterns)), key=lambda i: (-used[i], self.patterns[i]))
        bundle_use = Counter(cell[2] for pattern in self.patterns for cell in pattern)
        bundle_order = [0] + sorted(range(1, len(self.bundles)), key=lambda i: (-bundle_use[i], self.bundles[i]))
        new_bundle = {old: new for new, old in enumerate(bundle_order)}
        new_pattern = {old: new for new, old in enumerate(order)}
        with open(path, "w", encoding="utf-8", newline="\n") as out:
            out.write(HEADER + "\n")
            for i in bundle_order:
                out.write("B\t" + "|".join(self.bundles[i]) + "\n")
            for i in order:
                out.write("P\t" + " ".join(f"{p}+{s}:{new_bundle[b]}" for p, s, b in self.patterns[i]) + "\n")
            for stem, pattern, pos, features in sorted(
                    self.lexemes, key=lambda x: (x[0].lower(), x[0], x[2], x[3], new_pattern[x[1]])):
                out.write(f"L\t{stem}\t{new_pattern[pattern]}\t{pos}\t{features}\n")


def read(path):
    """Reads a forms.tsv; raises ValueError with the line number on anything that does not follow the format."""
    forms = Forms()
    forms.bundles = []
    with open(path, encoding="utf-8", newline="\n") as f:
        if f.readline().rstrip("\n") != HEADER:
            raise ValueError("line 1: unknown header")
        for number, line in enumerate(f, 2):
            parts = line.rstrip("\n").split("\t")
            try:
                if parts[0] == "B" and len(parts) == 2 and not forms.patterns and not forms.lexemes:
                    forms.bundles.append(tuple(parts[1].split("|")) if parts[1] else ())
                elif parts[0] == "P" and len(parts) == 2 and not forms.lexemes:
                    pattern = []
                    for cell in parts[1].split(" "):
                        affixes, bundles = cell.split(":")
                        prefix, suffix = affixes.split("+")
                        forms.bundles[int(bundles)]
                        pattern.append((prefix, suffix, int(bundles)))
                    forms.patterns.append(tuple(pattern))
                elif parts[0] == "L" and len(parts) == 5 and parts[3]:
                    forms.patterns[int(parts[2])]
                    forms.lexemes.append((parts[1], int(parts[2]), parts[3], parts[4]))
                else:
                    raise ValueError("unexpected line")
            except (ValueError, IndexError) as error:
                raise ValueError(f"line {number}: {error}") from error
    if not forms.bundles or forms.bundles[0] != ():
        raise ValueError("bundle set 0 must be empty")
    return forms


def read_paradigms(path):
    with open(path, encoding="utf-8") as f:
        for line in f:
            lemma, pos, features, text = line.rstrip("\n").split("\t")
            yield lemma, pos, features, {surface: bundles.split("|") for surface, bundles in
                                         (cell.split("=") for cell in text.split(" "))}


def dictionary_words(path):
    with open(path, encoding="utf-8") as f:
        return {line.split("\t", 1)[0].lower() for line in f if line.strip()}


def dictionary_path(code):
    # The English dictionary ships in the APK and lives there.
    return BASE.parent / "app/src/main/assets/en/dict.tsv" if code == "en" else BASE / code / "dict.tsv"


def build(code):
    folder = BASE / "dumps" / code
    words = dictionary_words(dictionary_path(code))
    forms = Forms()
    source = [p for p in read_paradigms(folder / "paradigms.tsv") if p[0].lower() in words]
    for paradigm in source:
        forms.add(*paradigm)
    target = folder / "forms.tsv"
    forms.write(target)
    # The round trip: what the file gives back must be exactly what the source said.
    loaded = read(target)
    expected = Counter((lemma, pos, features, frozenset((s, b) for s, bs in cells.items() for b in bs))
                       for lemma, pos, features, cells in source)
    actual = Counter((loaded.lemma(x), x[2], x[3], frozenset((s, b) for s, bs in loaded.cells(x).items() for b in bs))
                     for x in loaded.lexemes)
    if expected != actual:
        target.unlink()
        sys.exit(f"round trip FAILED: {list((expected - actual).items())[:3]} / {list((actual - expected).items())[:3]}")
    print(f"{target}: {len(loaded.lexemes)} lexemes, {len(loaded.patterns)} patterns, "
          f"{len(loaded.bundles)} bundle sets, {target.stat().st_size / 1e6:.2f} MB, round trip OK")


if __name__ == "__main__":
    if len(sys.argv) != 3 or sys.argv[1] not in ("build", "check"):
        sys.exit("usage: python word_forms.py build <code> | check <forms.tsv>")
    if sys.argv[1] == "build":
        build(sys.argv[2])
    else:
        checked = read(sys.argv[2])
        print(f"OK: {len(checked.lexemes)} lexemes, {len(checked.patterns)} patterns")
