# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms, plan `dictionary-word-forms.md`): the `forms.tsv` format - building, writing, reading and
# querying. The app's Kotlin reader follows the same rules; `test_word_forms.py` pins them.
#
#   python word_forms.py <file>    verifies a forms.tsv on its own (it is built by build_forms.py)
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
#
# Order carries meaning twice: the lexemes come from common to rare, and where a pattern offers several forms for the same
# function, the usual one comes first.

import sys
import time
import unicodedata
from collections import Counter, defaultdict
from pathlib import Path

BASE = Path(__file__).resolve().parent
HEADER = "#forms\t1"


def save(path, text):
    """
    Writes a file with LF line ends. On Windows a file another program has mapped at that moment (an editor, Git comparing versions)
    cannot be overwritten; that passes after a moment, so it is tried again instead of ending a round of several minutes.
    """
    for attempt in range(60):
        try:
            Path(path).write_bytes(text.encode("utf-8"))
            return
        except OSError:
            if attempt == 59:
                raise
            time.sleep(1)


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
        self._found = {}
        self._cells = {}

    def add(self, lemma, pos, features, cells):
        """`cells`: {surface: iterable of bundles}; where two surfaces share a bundle, the better one comes first."""
        stem = stem_of(lemma, cells)
        surfaces = [lemma] + [s for s in cells if s != lemma]
        pattern = []
        for surface in surfaces:
            key = tuple(sorted(cells.get(surface, ())))
            if key not in self._bundle_ids:
                self._bundle_ids[key] = len(self.bundles)
                self.bundles.append(key)
            pattern.append((*split(surface, stem), self._bundle_ids[key]))
        pattern = tuple(pattern)
        if pattern not in self._pattern_ids:
            self._pattern_ids[pattern] = len(self.patterns)
            self.patterns.append(pattern)
        self.lexemes.append((stem, self._pattern_ids[pattern], pos, features))
        self._by_stem = None
        self._found.clear()
        self._cells.clear()

    def lemma(self, lexeme):
        prefix, suffix, _ = self.patterns[lexeme[1]][0]
        return prefix + lexeme[0] + suffix

    def cells(self, lexeme):
        """{surface: set of bundles} of one lexeme (not to be changed), usual forms first; a lemma cell without bundles is left out."""
        known = self._cells.get(lexeme)
        if known is None:
            result = defaultdict(set)
            for prefix, suffix, bundles in self.patterns[lexeme[1]]:
                if bundles:
                    result[prefix + lexeme[0] + suffix].update(self.bundles[bundles])
            if len(self._cells) >= 20000:
                self._cells.clear()
            known = self._cells[lexeme] = dict(result)
        return known

    def lexemes_of(self, surface):
        """
        Every lexeme the word belongs to, whatever its casing: split the word at every place, look the middle part up as a
        stem, keep the lexemes whose pattern has a cell with exactly that prefix and suffix.
        Order: lexemes whose lemma is the word itself (same casing first), then the others, each from common to rare;
        hardly used homographs (*RARE) come last.
        """
        if surface in self._found:
            return self._found[surface]
        if self._by_stem is None:
            self._by_stem = defaultdict(list)
            for rank, lexeme in enumerate(self.lexemes):
                self._by_stem[lower(lexeme[0])].append((rank, lexeme))
            self._by_affix = defaultdict(set)
            for i, pattern in enumerate(self.patterns):
                for prefix, suffix, _ in pattern:
                    self._by_affix[(lower(prefix), lower(suffix))].add(i)
        key = lower(surface)
        found = []
        for start in range(len(key) + 1):
            for end in range(start, len(key) + 1):
                patterns = self._by_affix.get((key[:start], key[end:]))
                if patterns:
                    found += [x for x in self._by_stem.get(key[start:end], ()) if x[1][1] in patterns]

        def order(ranked):
            lemma = self.lemma(ranked[1])
            rare = "*RARE" in ranked[1][3].split(";")
            return rare, 0 if lemma == surface else 1 if lower(lemma) == key else 2, ranked[0]

        self._found[surface] = [lexeme for _, lexeme in sorted(set(found), key=order)]
        return self._found[surface]

    def forms(self, surface, wanted):
        """[(form, lexeme, matching bundles)] for every lexeme of the word, the usual form first; empty when nothing fits."""
        wanted = set(wanted)
        result = []
        for lexeme in self.lexemes_of(surface):
            found = []
            for form, bundles in self.cells(lexeme).items():
                matching = sorted(b for b in bundles if wanted <= set(b.split(";")))
                if matching:
                    found.append((form, lexeme, matching))
            # Forms that only match with a usage mark come last; Python's sort keeps the order otherwise.
            result += sorted(found, key=lambda entry: all("*" in b for b in entry[2]))
        return result

    def write(self, path):
        """Frequent bundle sets and patterns first: their ids are the short ones."""
        used = Counter(lexeme[1] for lexeme in self.lexemes)
        order = sorted(range(len(self.patterns)), key=lambda i: (-used[i], self.patterns[i]))
        bundle_use = Counter(cell[2] for pattern in self.patterns for cell in pattern)
        bundle_order = [0] + sorted(range(1, len(self.bundles)), key=lambda i: (-bundle_use[i], self.bundles[i]))
        new_bundle = {old: new for new, old in enumerate(bundle_order)}
        new_pattern = {old: new for new, old in enumerate(order)}
        text = [HEADER + "\n"]
        for i in bundle_order:
            text.append("B\t" + "|".join(self.bundles[i]) + "\n")
        for i in order:
            text.append("P\t" + " ".join(f"{p}+{s}:{new_bundle[b]}" for p, s, b in self.patterns[i]) + "\n")
        for stem, pattern, pos, features in self.lexemes:
            text.append(f"L\t{stem}\t{new_pattern[pattern]}\t{pos}\t{features}\n")
        save(path, "".join(text))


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


def is_plain(word):
    """Letters, inner hyphens and apostrophes only - nothing the file format or a keyboard would stumble over."""
    return bool(word) and all(ch.isalpha() or unicodedata.combining(ch) or ch in "'-" for ch in word)


def read_paradigms(path):
    with open(path, encoding="utf-8") as f:
        for line in f:
            lemma, pos, features, text = line.rstrip("\n").split("\t")
            yield lemma, pos, features, {surface: bundles.split("|") for surface, bundles in
                                         (cell.split("=") for cell in text.split(" "))}


def lower(word):
    """Python makes two characters of the Turkish "İ": "i" and a loose dot, so that "İstanbul" would not be found as "istanbul"."""
    return word.lower().replace("i\u0307", "i")


def exceptions(path):
    """{(word, lemma)} of a forms_exceptions.tsv: links that deliberately deviate from the form layer."""
    if not Path(path).exists():
        return set()
    with open(path, encoding="utf-8") as f:
        return {tuple(line.rstrip("\n").split("\t")[:2]) for line in f if line.strip() and not line.startswith("#")}


def dictionary_words(path):
    with open(path, encoding="utf-8") as f:
        return {line.split("\t", 1)[0].lower() for line in f if line.strip()}


def dictionary_frequencies(path):
    """{word in its dictionary casing: frequency}"""
    with open(path, encoding="utf-8") as f:
        return {parts[0]: int(parts[1]) for parts in (line.split("\t") for line in f if line.strip())}


def dictionary_path(code):
    # The English dictionary ships in the APK and lives there.
    return BASE.parent / "app/src/main/assets/en/dict.tsv" if code == "en" else BASE / code / "dict.tsv"


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit("usage: python word_forms.py <forms.tsv>   (checks the file)")
    checked = read(sys.argv[1])
    print(f"OK: {len(checked.lexemes)} lexemes, {len(checked.patterns)} patterns, {len(checked.bundles)} bundle sets")
