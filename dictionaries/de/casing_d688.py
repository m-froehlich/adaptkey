# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): decides how the German dictionary writes a word that is a noun as well as something else
# ("arbeiten" and "Arbeiten"), as it has one row for both. Its spellings came from Wikipedia, whose writers capitalise verbs far
# more often than people do. From dictionaries/:
#
#   python de/casing_d688.py --count    counts both spellings in the example sentences of the Wiktionary dump
#   python de/casing_d688.py            shows what would change
#   python de/casing_d688.py --write    changes dict.tsv
#
# The same run repairs the tags behind it: "cool" was tagged as a noun although no source knows one, and most adjectives and verbs
# were only tagged OTHER.
#
# Rules, first match counts:
#   1. No source knows the noun: the tag goes if the small spelling is the usual one, or if it is a verb form ("hilf") and the capital is rare. An
#      infinitive keeps it ("das Abtasten"). The word is then written small.
#   2. An infinitive is written small, unless its noun is clearly more common ("Leben", "Essen").
#   3. Everything else follows the count: small if that is MARGIN times as common and a German source knows such a word, or
#      capitalised if that is CLEAR times as common. KEPT stays capitalised: there the small spelling is English.
#
# The confusables check (D-586) compares words of the same case, so a word written small meets new neighbours. A German one is
# raised to 1/75 of a much more frequent neighbour if that stays below RAISED; any other keeps its former spelling.
#
# The count goes to dumps/de/casing.tsv. It skips the first word of a sentence, which is capitalised anyway, and the word an
# example was chosen for, which would only show that both uses exist.

import gzip
import json
import re
import math
import sys
import tempfile
from collections import Counter, defaultdict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import quality_gate  # noqa: E402
import word_forms  # noqa: E402

HERE = Path(__file__).resolve().parent
DUMPS = HERE.parent / "dumps" / "de"
COUNTS = DUMPS / "casing.tsv"
MARGIN, CLEAR, ENOUGH, COMMON = 1.5, 3, 5, 20
RAISED = 350
KEPT = set("Not Order Style Type Gender Date Dress Tape Skull Average Switch Back Same Rank Ex Integer Out Like Mo Sankt".split())
# "toll!" of "tollen" and "ich weitere" of "weitern": forms too rare to call the adjective a verb.
SHORT = {"IMP;2;SG", "IND;PRS;1;SG", "SBJV;PRS;1;SG", "SBJV;PRS;3;SG"}
KINDS = {"PA1": "ADJ", "PA2": "ADJ"}
NOMINAL = {"NOUN", "PROPER_NOUN"}
WORD = re.compile(r"[^\W\d_]+(?:['’-][^\W\d_]+)*")
# After these a capital says nothing.
START = re.compile(r"(?:^|[.!?:…\"„“”»«›‹‚‘’()\[\]/–—•*\n])\s*$")


def rows():
    return [line.split("\t") for line in (HERE / "dict.tsv").read_text(encoding="utf-8").splitlines()]


def ambiguous(row):
    tags = set(row[2].split(","))
    return bool(tags & NOMINAL) and bool(tags - NOMINAL)


def count():
    wanted = {row[0].lower() for row in rows() if len(row) > 2 and ambiguous(row)}
    found, seen = Counter(), set()
    with gzip.open(DUMPS / "de-extract.jsonl.gz", "rt", encoding="utf-8") as dump:
        for line in dump:
            if '"examples"' not in line or '"lang_code": "de"' not in line:
                continue
            for sense in json.loads(line).get("senses", []):
                for example in sense.get("examples", []):
                    text = example.get("text", "")
                    if not text or hash(text) in seen:
                        continue
                    seen.add(hash(text))
                    skipped = example.get("bold_text_offsets", [])
                    for match in WORD.finditer(text):
                        word = match.group()
                        if word.lower() in wanted and (word.islower() or word[1:].islower()) \
                                and not any(a < match.end() and match.start() < b for a, b in skipped) \
                                and not START.search(text[max(0, match.start() - 4):match.start()]):
                            found[word] += 1
    COUNTS.write_text("".join(f"{w}\t{n}\n" for w, n in sorted(found.items())), encoding="utf-8", newline="\n")
    print(f"{len(seen)} sentences, {sum(found.values())} words counted, {len({w.lower() for w in found})} of {len(wanted)} seen")


def sources():
    """{surface: parts of speech} for small spellings, {surface} for capitalised nouns and names, {infinitive}."""
    small, infinitives = defaultdict(set), set()
    nouns = {surface for _, _, _, cells in word_forms.read_paradigms(HERE / "extra_paradigms.tsv") for surface in cells}
    for name in ("paradigms.tsv", "second_paradigms.tsv"):
        for lemma, pos, _, cells in word_forms.read_paradigms(DUMPS / name):
            if pos in ("N", "PROPN"):
                nouns.update(cells)
                continue
            if pos == "V":
                infinitives.add(lemma)
            for surface, bundles in cells.items():
                small[surface].add("SHORT" if pos == "V" and set(bundles) <= SHORT else pos)
    for line in (HERE.parent / "dumps" / "german-pos-dict" / "entries.tsv").read_text(encoding="utf-8").splitlines():
        surface, _, tag = line.split("\t")
        kind = tag.split(":")[0]
        if kind in ("SUB", "EIG"):
            nouns.add(surface)
        elif surface.islower() and kind != "VER":
            small[surface].add(KINDS.get(kind, kind))
    return small, nouns, infinitives


def decide(row, counts, small, nouns, infinitives):
    """Returns (spelling, tags without the nominal ones?) for an ambiguous row."""
    word = row[0]
    lower, upper = word.lower(), word[0].upper() + word[1:].lower()
    below, above = counts.get(lower, 0), counts.get(upper, 0)
    if not word[1:].islower() or word in KEPT:
        return word, False
    if lower in infinitives and "PROPER_NOUN" not in row[2]:
        return (upper if above >= COMMON and above > below else lower), False
    if upper not in nouns:
        usual = below > above and below + above >= ENOUGH
        if usual or small[lower] & {"V", "SHORT"} and above < COMMON:
            return lower, True
        return word, False
    if below >= MARGIN * above and below + above >= ENOUGH and small[lower]:
        return lower, False
    if above >= CLEAR * below and above >= COMMON:
        return upper, False
    return word, False


def tags_of(word, tags, small):
    """Tells what a word tagged OTHER really is, where the sources agree that it is an adjective or a verb."""
    if word in KEPT or "OTHER" not in tags or not {"NOUN", "PROPER_NOUN", "OTHER"}.issuperset(tags):
        return tags
    nominal = [t for t in tags if t in NOMINAL]
    kinds = set(small[word.lower()])
    if "SHORT" in kinds:
        kinds.remove("SHORT")
        kinds = kinds or {"V"}
    if kinds == {"ADJ"}:
        return nominal + ["ADJECTIVE", "OTHER"]
    if kinds == {"V"}:
        return nominal + ["VERB"]
    return nominal + ["ADJECTIVE", "VERB"] if kinds == {"ADJ", "V"} else tags


def keep_apart(table, renamed, small, tags):
    """Raises rare words next to a frequent one, or takes their new spelling back, until no silent correction is left."""
    raised, restored = {}, []
    former = {new: old for old, new in renamed.items()}
    by_word = {row[0]: row for row in table}
    allowed = {word.casefold() for word in quality_gate.GERMAN_CONFUSABLES_BLACKLIST}
    with tempfile.TemporaryDirectory() as folder:
        path = Path(folder) / "dict.tsv"
        while True:
            path.write_text("".join("\t".join(row) + "\n" for row in table), encoding="utf-8")
            risky = [f for f in quality_gate.confusables_scan_run(str(path), quality_gate.CONFUSABLES_LAYOUT, 1)
                     if f[0] >= quality_gate.CONFUSABLES_SILENT_BAR and f[1].casefold() not in allowed]
            if not risky:
                return raised, restored
            for _, word, _, _, frequent in risky:
                if word not in by_word:
                    continue
                row, floor = by_word[word], math.ceil(frequent / 75)
                if small[word] and floor <= RAISED:
                    raised[word] = row[1] = str(max(int(row[1]), floor))
                elif word in former:
                    row[0] = former[word]
                    row[2] = tags[row[0]]
                    by_word[row[0]] = by_word.pop(word)
                    del renamed[row[0]]
                    restored.append(row[0])
                else:
                    sys.exit(f"no way to keep {word} apart from a word with frequency {frequent}")


def main(write):
    counts = {w: int(n) for w, n in (line.split("\t") for line in COUNTS.read_text(encoding="utf-8").splitlines())}
    small, nouns, infinitives = sources()
    table = rows()
    renamed, stripped, retagged = {}, [], []
    former_tags = {row[0]: row[2] for row in table if len(row) > 2}
    for row in table:
        if len(row) > 2 and ambiguous(row):
            word, no_noun = decide(row, counts, small, nouns, infinitives)
            if word != row[0]:
                renamed[row[0]] = word
            if no_noun:
                stripped.append(row[0])
                row[2] = ",".join(t for t in row[2].split(",") if t not in NOMINAL)
            row[0] = word
        if len(row) > 2:
            tags = tags_of(row[0], row[2].split(","), small)
            if ",".join(tags) != row[2]:
                retagged.append(row[0])
                row[2] = ",".join(tags)
    raised, restored = keep_apart(table, renamed, small, former_tags)
    print("raised:", raised, "former spelling kept:", restored)
    for row in table:
        if len(row) > 3:
            row[3] = renamed.get(row[3], row[3])
    print(f"{len(renamed)} spellings changed, {len(stripped)} wrong noun tags removed, {len(retagged)} words tagged OTHER told apart")
    if write:
        (HERE / "dict.tsv").write_bytes(("\n".join("\t".join(r) for r in table) + "\n").encode("utf-8"))
    return table, renamed, stripped, counts, nouns, infinitives, small


if __name__ == "__main__":
    if "--count" in sys.argv:
        count()
    else:
        main("--write" in sys.argv)
