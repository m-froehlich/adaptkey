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
# The same run repairs the tags behind it: "cool" was tagged as a noun although no source knows one, "Weg" as a verb, "fetzen" only
# as a verb, and most adjectives and verbs only as OTHER.
#
# Rules for the tags. Whether a word is a noun as well as something else has an effect while typing (both spellings are offered),
# so a reading on the other side is only added if it is really used (USED, for adjectives AS_USED: "Europäische Union").
#   1. The noun goes if no source knows it and the small spelling is the usual one, or if it is a verb form ("hilf"). An
#      infinitive keeps it ("das Abtasten"). A noun loses PROPER_NOUN if it is no name, or has a third
#      reading and is none german-pos-dict knows ("Weg", "Recht").
#   2. Where the sources know the small spelling, they decide between VERB, ADJECTIVE and OTHER. OTHER means adverbs, pronouns,
#      conjunctions and the like, not the adverbial use of an adjective.
# Rules for the spelling:
#   3. An infinitive is written small, unless its noun is clearly more common ("Leben").
#   4. Everything else follows the count: small if that is MARGIN times as common and a German source knows such a word, or
#      capitalised if that is CLEAR times as common. KEPT stays capitalised: there the small spelling is English.
# readings_pins_d688.txt has the last word.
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
MARGIN, CLEAR, ENOUGH, COMMON, USUAL = 1.5, 3, 5, 20, 100
RAISED = 350
KEPT = set("Not Order Style Type Gender Date Dress Tape Skull Average Switch Back Same Rank Ex Integer Out Like Mo Sankt Host Support Walk "
           "Light Screen Check Down Lost Fight Bike Pale Milk Hurt Enter Cast Expert Clean Rod Lot Primer Takes Dock Pick Sure Hip "
           "Spiritual Tak Wallet Dost Wacker Narrative Fakt STK Stk JHD Jhd JHDT Jhdt Mitnahmen Lots Hold".split())
# "toll!" of "tollen" and "ich weitere" of "weitern": forms too rare to call the adjective a verb.
USED, AS_USED = 0.2, 1
BARE = {"IMP;2;SG", "IND;PRS;1;SG"}
PINS = HERE / "readings_pins_d688.txt"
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
    wanted = {row[0].lower() for row in rows()}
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
                    # A heading in capitals says nothing about its words.
                    shouting = sum(c.isupper() for c in text) > len(text) / 4
                    skipped = example.get("bold_text_offsets", [])
                    for match in WORD.finditer(text):
                        word = match.group()
                        if word.lower() in wanted and (word.islower() or word[1:].islower() or not shouting) \
                                and not any(a < match.end() and match.start() < b for a, b in skipped) \
                                and not START.search(text[max(0, match.start() - 4):match.start()]):
                            found[word] += 1
    COUNTS.write_text("".join(f"{w}\t{n}\n" for w, n in sorted(found.items())), encoding="utf-8", newline="\n")
    print(f"{len(seen)} sentences, {sum(found.values())} words counted, {len({w.lower() for w in found})} of {len(wanted)} seen")


class Sources:
    def __init__(self, table):
        self.frequency = {row[0].lower(): int(row[1]) for row in table}
        self.verbs = {row[0].lower(): int(row[1]) for row in table if len(row) > 2 and "VERB" in row[2]}
        self.small = defaultdict(set)
        self.infinitives = set()
        self.bare = defaultdict(set)
        self.place_or_person = set()
        self.nouns = {surface for _, _, _, cells in word_forms.read_paradigms(HERE / "extra_paradigms.tsv") for surface in cells}
        self.common = set(self.nouns)
        self.names = set()
        # Nouns that are more than a capitalised infinitive: "Fetzen", "Semmeln", but not "Kribbeln".
        self.own_nouns = set()
        for name in ("paradigms.tsv", "second_paradigms.tsv"):
            for lemma, pos, features, cells in word_forms.read_paradigms(DUMPS / name):
                if pos in ("N", "PROPN"):
                    self.nouns.update(cells)
                    if pos == "PROPN":
                        self.place_or_person.update(cells)
                    if pos == "N":
                        self.common.update(cells)
                        self.own_nouns.update(s for s in cells if s != lemma or features != "NEUT")
                    continue
                if pos == "V":
                    self.infinitives.add(lemma)
                for surface, bundles in cells.items():
                    self.small[surface].add("SHORT" if pos == "V" and set(bundles) <= SHORT else pos)
                    if pos == "V" and set(bundles) <= BARE and not surface.endswith("e"):
                        self.bare[surface].add(lemma)
        entries = HERE.parent / "dumps" / "german-pos-dict" / "entries.tsv"
        for line in entries.read_text(encoding="utf-8").splitlines():
            surface, _, tag = line.split("\t")
            kind = tag.split(":")[0]
            if kind in ("SUB", "EIG"):
                self.nouns.add(surface)
                (self.names if kind == "EIG" else self.common).add(surface)
            elif surface.islower() and kind != "VER":
                self.small[surface].add(KINDS.get(kind, kind))

    def readings(self, word):
        """The tags of the small spelling, or nothing if no source knows it."""
        kinds = self.small.get(word.lower(), set())
        if not kinds:
            return []
        # "weg!" is no reason to call "weg" a verb, but "lass!" is: "lassen" is a common word.
        weak = word.lower() in self.bare and kinds - {"SHORT"} and not any(
            3 * self.verbs.get(lemma, 0) >= self.frequency.get(word.lower(), 0) for lemma in self.bare[word.lower()])
        verb = "V" in kinds or "SHORT" in kinds and not weak
        # ZUS is the first part of a verb ("stehen bleiben"), which says nothing about the word itself.
        others = kinds - {"ADJ", "V", "SHORT", "ZUS"}
        return ["ADJECTIVE"] * ("ADJ" in kinds) + ["VERB"] * verb + ["OTHER"] * bool(others)


def spelling(word, tags, counts, sources):
    """How to write a word with a noun and another reading."""
    lower, upper = word.lower(), word[0].upper() + word[1:].lower()
    below, above = counts.get(lower, 0), counts.get(upper, 0)
    if not word[1:].islower() or word in KEPT:
        return word
    if lower in sources.infinitives and "PROPER_NOUN" not in tags:
        if upper in sources.own_nouns:
            return upper if above >= 2 * ENOUGH and above >= 2 * below else lower if below else word
        if above >= ENOUGH and below < USED * above:
            return word
        return upper if above >= USUAL and above >= 2 * below or above >= COMMON and above >= 10 * below else lower
    if below >= MARGIN * above and below + above >= ENOUGH and sources.small.get(lower):
        return lower
    return upper if above >= CLEAR * below and above >= ENOUGH else word


def categories(word, tags, counts, sources):
    """Returns the tags of a word, see rules 1 and 2."""
    lower, upper = word.lower(), word[0].upper() + word[1:].lower()
    if word in KEPT or not word[1:].islower():
        return tags
    below, above = counts.get(lower, 0), counts.get(upper, 0)
    nominal, other = [t for t in tags if t in NOMINAL], [t for t in tags if t not in NOMINAL]
    known = sources.readings(word)
    if nominal and other and upper not in sources.nouns and lower not in sources.infinitives:
        usual = below > above and below + above >= ENOUGH
        if usual or "VERB" in known and above < COMMON:
            nominal = []
    if nominal and "NOUN" in nominal and upper in sources.common and upper not in sources.names \
            and (other or upper not in sources.place_or_person):
        nominal = ["NOUN"]
    if not nominal and upper in sources.common and above >= ENOUGH \
            and above >= (AS_USED if "ADJECTIVE" in known else USED) * below:
        nominal = ["NOUN"]
    if "PREPOSITION" in other:
        return nominal + other
    if other and "VERB" not in other and "OTHER" in known:
        # "eine" is also a form of "einen", but nobody would call it a verb.
        return nominal + [t for t in known if t != "VERB"]
    verb = lower in sources.infinitives and below >= USED * above and (below >= ENOUGH or below and upper not in sources.own_nouns)
    if known and (other or verb or below >= ENOUGH and below >= above and sources.small[lower] & {"V", "ADJ"}):
        other = known
    return nominal + other


def keep_apart(table, renamed, sources, tags):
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
                if sources.small.get(word) and floor <= RAISED:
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
    pins = dict(line.split(" ") for line in PINS.read_text(encoding="utf-8").splitlines() if not line.startswith("#"))
    pins = {word.lower(): (word, tags) for word, tags in pins.items()}
    table = [row for row in rows() if pins.get(row[0].lower(), ("", ""))[1] != "-"]
    sources = Sources(table)
    former_tags = {row[0]: row[2] for row in table if len(row) > 2}
    renamed = {}
    for row in table:
        if len(row) < 3:
            continue
        word, tags = row[0], row[2].split(",")
        if word.lower() in pins:
            row[0], row[2] = pins[word.lower()]
        else:
            tags = categories(word, tags, counts, sources)
            row[2] = ",".join(tags)
            lost_noun = word[0].isupper() and word[1:].islower() and not set(tags) & NOMINAL
            row[0] = word.lower() if lost_noun else spelling(word, tags, counts, sources) if ambiguous(row) else word
        if row[0] != word:
            renamed[word] = row[0]
    raised, restored = keep_apart(table, renamed, sources, former_tags)
    for row in table:
        if len(row) > 3:
            row[3] = renamed.get(row[3], row[3])
    changed = {row[0]: (former_tags[old], row[2]) for old, row in zip(former_tags, table) if former_tags[old] != row[2]}
    print(f"{len(renamed)} spellings changed, {len(changed)} words with other tags")
    print("raised:", raised, "former spelling kept:", restored)
    if write:
        (HERE / "dict.tsv").write_bytes(("\n".join("\t".join(r) for r in table) + "\n").encode("utf-8"))
    return table, renamed, changed, counts


if __name__ == "__main__":
    if "--count" in sys.argv:
        count()
    else:
        main("--write" in sys.argv)
