# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): everyday, finance, politics and IT words for the German dictionary, which was built from
# Wikipedia and lacked "gucken", "lecker", "blöd" and "Reißverschluss". Run from dictionaries/, before learned_words_d688.py. A second run
# adds the forms of the words the first one took late ("leckere"):
#
#   python de/vocabulary_d688.py            shows the selection
#   python de/vocabulary_d688.py --write    appends it to dict.tsv and writes de/extra_paradigms.tsv
#
# Frequencies: wordfreq (subtitles, web, news, books, social media), scaled to dict.tsv by the median ratio of the words both
# have. A base form is taken when
#   - Wiktionary and german-pos-dict both know it and it occurs at least 100 times per billion words, or
#   - one of them knows it, it belongs to finance, politics, law or IT in Wiktionary, and it occurs at least 30 times, or
#   - one of them knows it, it occurs at least 300 times and was not rejected when looked through, or
#   - it stands in domain_words_d688.txt.
# vocabulary_lists_d688.txt holds the decisions made by hand.
# Inflected forms of dictionary words follow when they occur at least 100 times themselves. The dictionary has one row per
# word whatever its casing, so "glaubst" belongs to the row "Glauben".
# Not taken: first names, surnames, places and brands (the line of D-504 and D-610), slurs and sexual insults.

import math
import re
import sys
import tempfile
from collections import defaultdict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import confusables_scan  # noqa: E402
import second_sources  # noqa: E402
import word_forms  # noqa: E402

HERE = Path(__file__).resolve().parent
DUMPS = HERE.parent / "dumps"
SCALE = 0.025
EVERYDAY = 100
DOMAIN = 30
COMMON = 50
SINGLE_SOURCE = 300
TOPICS = {"computing", "EDV", "Informatik", "Internet", "economics", "Bankwesen", "Börse", "Finanzwesen", "politics", "law",
          "Handel", "Rechtswesen", "Politik", "Wirtschaft", "Steuerrecht", "Programmierung", "Telekommunikation"}
SHORT = {"IMP;2;SG", "IND;PRS;1;SG", "SBJV;PRS;1;SG", "SBJV;PRS;3;SG"}
TAGS = {"N": "NOUN", "ADJ": "ADJECTIVE,OTHER", "V": "VERB"}
LISTS = HERE / "vocabulary_lists_d688.txt"


def lists():
    """{section: words} of vocabulary_lists_d688.txt."""
    result, section = defaultdict(set), None
    for line in LISTS.read_text(encoding="utf-8").splitlines():
        if line.startswith("["):
            section = line.strip("[]")
        elif line and not line.startswith("#"):
            result[section].update(line.split())
    return result


def domain_words():
    """[(word, None or its paradigm)] of domain_words_d688.txt."""
    for line in (HERE / "domain_words_d688.txt").read_text(encoding="utf-8").splitlines():
        for token in () if line.startswith("#") else line.split():
            word, *spelled = token.split("|")
            yield word, noun(word, *spelled) if spelled else None


def noun(word, gender, genitive, plural):
    def variants(text):
        return [] if text == "-" else [word if v == "=" else v for v in text.split("/")]

    cells = defaultdict(list)
    for case in ("NOM", "ACC", "DAT"):
        cells[word].append(f"{case};SG")
    for form in variants(genitive):
        cells[form].append("GEN;SG")
    for form in variants(plural):
        for case in ("NOM", "GEN", "ACC"):
            cells[form].append(f"{case};PL")
        cells[form if form[-1] in "sn" or form == "Bit" or form == "Byte" else form + "n"].append("DAT;PL")
    return word, "N", {"m": "MASC", "f": "FEM", "n": "NEUT"}[gender], dict(cells)


class Selection:
    def __init__(self):
        self.frequencies = second_sources.wordfreq(DUMPS / "wordfreq" / "wordfreq-3.1.1.tar.gz", "de")
        self.rows = [line.split("\t") for line in (HERE / "dict.tsv").read_text(encoding="utf-8").splitlines()]
        self.known = {row[0].casefold() for row in self.rows}
        self.by_word = {row[0]: row for row in self.rows}
        self.first = defaultdict(set)
        # "red" and "rede", as opposed to "redet": such forms are easily a name or an English word.
        self.short_forms = defaultdict(set)
        self.participles = set()
        for lemma, pos, _, cells in word_forms.read_paradigms(DUMPS / "de" / "paradigms.tsv"):
            if pos == "V":
                self.short_forms[lemma].update(s for s, b in cells.items() if set(b) <= SHORT)
                self.participles.update(s for s, b in cells.items() if any(x.startswith("PTCP") for x in b))
            # The old dative ("dem Zweifelsfalle") is no form anybody misses.
            self.first[lemma, pos].update(s for s, b in cells.items() if pos != "N" or s == lemma or set(b) != {"DAT;SG"})
        self.second = defaultdict(set)
        self.particles = set()
        for line in (DUMPS / "german-pos-dict" / "entries.tsv").read_text(encoding="utf-8").splitlines():
            form, lemma, tag = line.split("\t")
            kind = tag.split(":")[0]
            pos = {"SUB": "N", "ADJ": "ADJ", "VER": "V"}.get(kind)
            if pos and word_forms.is_plain(form) and word_forms.is_plain(lemma) and form[0].isupper() == (pos == "N"):
                self.second[lemma, pos].add(form)
            elif kind in ("ADV", "PRO", "INJ", "KON", "PRP", "ZUS", "NEG") and form.islower():
                self.particles.add(form)
        self.topics = defaultdict(set)
        for line in (DUMPS / "de" / "topics.tsv").read_text(encoding="utf-8").splitlines():
            fields = line.split("\t")
            if len(fields) == 3:
                self.topics[fields[0]].update(fields[2].split("|"))
        self.lists = lists()
        self.spellings = {w for source in (self.first, self.second) for forms in source.values() for w in forms} \
            | set(self.by_word)
        self.names = {lemma for lemma, pos in self.first if pos == "PROPN"}

    def occurrences(self, word):
        return self.frequencies.get(word.casefold(), 0)

    def frequency(self, word):
        return max(2, round(self.occurrences(word) * SCALE))

    def outdated(self, word):
        """"muß", "Schluß": the spelling before 1996, when the one with "ss" is known."""
        return "ß" in word and word.replace("ß", "ss") in self.spellings

    def base_forms(self, waited=False):
        """Returns {lemma: part of speech}; `waited`: also words that are at the same time a form of a known one."""
        chosen = {}
        unwanted, reviewed = self.lists["not wanted"], self.lists["reviewed"]
        inflected = defaultdict(set)
        for source in (self.first, self.second):
            for (lemma, pos), forms in source.items():
                for form in forms:
                    if form != lemma:
                        inflected[form].add(lemma)
        # "Gucken" and "Blöde" are only capitalised uses of a verb and an adjective; "Schnitzel" is a noun, although
        # "schnitzel" is an imperative too.
        nominalised = {form for source in (self.first, self.second) for (_, pos), forms in source.items()
                       if pos == "ADJ" for form in forms}
        nominalised |= {lemma for source in (self.first, self.second) for lemma, pos in source if pos == "V"}
        nominalised |= {p + ending for p in self.participles for ending in ("", "e", "en", "er", "es", "em")}
        candidates = sorted(set(self.first) | set(self.second),
                            key=lambda k: ({"V": 0, "ADJ": 1, "N": 2}.get(k[1], 3), -self.occurrences(k[0]), k[0]))
        taken = set(self.known)
        for lemma, pos in candidates:
            if pos not in TAGS or lemma.casefold() in taken or len(lemma) < 3 or lemma in unwanted or self.outdated(lemma) \
                    or lemma[0].isupper() != (pos == "N") or re.search("[a-zäöüß]In(nen)?$", lemma):
                continue
            both = (lemma, pos) in self.first and (lemma, pos) in self.second
            count = self.occurrences(lemma)
            # "tollen" is above all "toll", so it waits for its turn as an inflected form.
            derived = pos == "N" and lemma[0].lower() + lemma[1:] in nominalised \
                or not waited and any(base.casefold() in self.known for base in inflected[lemma])
            if lemma in reviewed or not derived and (
                    both and count >= EVERYDAY or count >= SINGLE_SOURCE and lemma not in self.names
                    or self.topics.get(lemma, set()) & TOPICS and count >= DOMAIN):
                chosen[lemma] = pos
                taken.add(lemma.casefold())
        for word, _ in domain_words():
            if word.casefold() not in taken:
                chosen[word] = "N" if word[0].isupper() else "V" if word.endswith(("en", "ern", "eln")) else "ADJ"
                taken.add(word.casefold())
        return chosen

    def participles_of(self, form):
        word = form.lower()
        return [word[:-n] for n in (1, 2) if word[:-n] in self.participles]

    def inflected(self, lemmas):
        """{form: (lemma, part of speech)} for attested forms of dictionary words that are missing themselves."""
        result = {}
        rows = {row[0].casefold(): row for row in self.rows}
        taken = self.known | {lemma.casefold() for lemma in lemmas}
        for source, other in ((self.first, self.second), (self.second, self.first)):
            for (lemma, pos), forms in source.items():
                if pos not in TAGS or lemma not in lemmas and lemma.casefold() not in rows:
                    continue
                common = lemma.casefold() in rows and int(rows[lemma.casefold()][1]) >= COMMON
                for form in forms:
                    if form.casefold() in taken or self.occurrences(form) < EVERYDAY or self.outdated(form) \
                            or form[0].isupper() != (pos == "N") or form in self.lists["not wanted"]:
                        continue
                    both = form in other.get((lemma, pos), ())
                    named = form in self.names or form.capitalize() in self.names
                    # "aufhöre" is long enough to be no name and no English word.
                    if form in self.short_forms[lemma] and not (both and (common or len(form) >= 6)) \
                            or named and not (both and common):
                        continue
                    # "Verdrehte", "Stinkenden": a participle written with a capital.
                    if pos == "N" and not both and any(form.lower() == p + e for p in self.participles_of(form)
                                                       for e in ("e", "en", "er", "es", "em")):
                        continue
                    result[form] = (lemma, pos)
                    taken.add(form.casefold())
        return result

    def new_rows(self):
        chosen = self.base_forms()
        rows = {lemma: [lemma, self.frequency(lemma), TAGS[pos]] for lemma, pos in chosen.items()}
        by_key = {row[0].casefold(): row for row in self.rows}
        inflected = self.inflected(chosen)
        waited = {lemma: pos for lemma, pos in self.base_forms(waited=True).items()
                  if (lemma, pos) in self.first and (lemma, pos) in self.second or lemma not in inflected}
        for lemma, pos in waited.items():
            if lemma not in chosen and lemma.casefold() not in {form.casefold() for form in inflected}:
                rows[lemma] = [lemma, self.frequency(lemma), TAGS[pos]]
        for form, (lemma, pos) in inflected.items():
            # The word lists do not tell case or language: English "male" must not make "male" more common than "malen".
            row = rows.get(lemma) or by_key[lemma.casefold()]
            # "lecker" is a word of its own, not a form of the rare "leck".
            if waited.get(form) and self.frequency(form) > 3 * int(row[1]):
                rows[form] = [form, self.frequency(form), TAGS[waited[form]]]
                continue
            rows[form] = [form, max(2, min(self.frequency(form), 3 * int(row[1]))), TAGS[pos], row[0]]
        present = self.known | {row.casefold() for row in rows}
        for word in self.lists["particles"]:
            if word.casefold() not in present:
                rows[word] = [word, self.frequency(word), "OTHER"]
        return rows


MIN_RAISED = 500


def make_safe(old, new, changed):
    """
    Raises a new word next to a much more frequent one to 1/75 of it, so it is not silently corrected (D-586's rule). Where
    that would make a rare word look common ("füg" beside "für"), the word is left out: there a slip is far more likely. Old words
    that get such a neighbour (`changed`) are raised the same way.
    """
    natural = {word: row[1] for word, row in new.items()}
    existing = {row[0]: row for row in old}
    with tempfile.TemporaryDirectory() as folder:
        path = Path(folder) / "dict.tsv"
        while True:
            path.write_text("".join("\t".join(map(str, row)) + "\n" for row in old + list(new.values())), encoding="utf-8")
            risky = [f for f in confusables_scan.scan(str(path), "qwertz", 1) if f[0] >= 0.70 and (f[1] in new or f[4] >= MIN_RAISED and f[3] in changed)]
            if not risky:
                return
            for _, word, _, _, frequent in risky:
                floor = math.ceil(frequent / 75)
                if word in existing:
                    existing[word][1] = str(max(int(existing[word][1]), floor))
                    continue
                if word not in new:
                    continue
                if floor > max(60, 5 * natural[word]):
                    for form in [form for form, row in new.items() if form == word or row[3:] == [word]]:
                        del new[form]
                else:
                    new[word][1] = max(new[word][1] + 1, floor)


def main(write):
    selection = Selection()
    rows = selection.new_rows()
    raised = [row for row in selection.rows if row[0] in selection.lists["raise"]
              and selection.frequency(row[0]) > int(row[1])]
    for row in raised:
        row[1] = str(selection.frequency(row[0]))
    make_safe(selection.rows, rows, set(rows) | {row[0] for row in raised})
    print(f"{len(rows)} new words, {len(raised)} rows raised")
    if not write:
        for row in sorted(rows.values(), key=lambda r: -r[1]):
            print("\t".join(map(str, row)))
        return
    added = sorted(rows.values(), key=lambda r: (-r[1], r[0]))
    (HERE / "dict.tsv").write_bytes(
        ("\n".join("\t".join(map(str, row)) for row in selection.rows + added) + "\n").encode("utf-8"))
    with open(HERE / "extra_paradigms.tsv", "w", encoding="utf-8", newline="\n") as out:
        for _, paradigm in domain_words():
            if paradigm and paradigm[:2] not in selection.first and paradigm[:2] not in selection.second:
                word, pos, gender, cells = paradigm
                out.write(f"{word}\t{pos}\t{gender}\t" + " ".join(f"{f}={'|'.join(b)}" for f, b in cells.items()) + "\n")


if __name__ == "__main__":
    main("--write" in sys.argv)
