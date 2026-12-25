# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): takes the selected learned words of learned_words_d688.txt into the German dictionary, each
# with its family. The app exports learned words without a base form, so the families come from the sources, or are spelled out
# in the list. Can be run again: rows that exist are left alone. From dictionaries/:
#
#   python de/learned_words_d688.py            shows what would be added
#   python de/learned_words_d688.py --write    changes dict.tsv and extra_paradigms.tsv
#
# Forms taken: all of a noun but the old dative, the positive of an adjective, and indicative, infinitives and past participle
# of a verb. Frequencies as in vocabulary_d688.py, at least LEMMA and FORM, at most MOST: wordfreq does not tell the language,
# and an English "default" must not make the German one look common.

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
sys.path.insert(0, str(Path(__file__).resolve().parent))
import second_sources  # noqa: E402
import vocabulary_d688 as vocabulary  # noqa: E402
import word_forms  # noqa: E402

LISTS = vocabulary.HERE / "learned_words_d688.txt"
EXTRA = vocabulary.HERE / "extra_paradigms.tsv"
LEMMA, FORM, NAME, MOST = 5, 2, 30, 400
OCCURS = 10


def sections():
    result, section = {}, None
    for line in LISTS.read_text(encoding="utf-8").splitlines():
        if line.startswith("["):
            section = result.setdefault(line.strip("[]"), [])
        elif line and not line.startswith("#"):
            section.append(line)
    return result


def paradigms():
    """{(lemma, part of speech): paradigm}, the first source before the second."""
    result = {}
    folder = vocabulary.DUMPS / "de"
    for name in ("paradigms.tsv", "second_paradigms.tsv"):
        for paradigm in word_forms.read_paradigms(folder / name):
            if paradigm[1] in vocabulary.TAGS:
                result.setdefault(paradigm[:2], paradigm)
    return result


def noun(token):
    """An abbreviation and a Greek plural have no "n" in the dative plural: "den SPZ", "den Souvlakia"."""
    lemma, pos, features, cells = vocabulary.noun(*token.split("|"))
    for form in [f for f in cells if f[:-1] in cells and f.endswith("n") and (f[:-1].isupper() or f.endswith("ian"))]:
        cells[form[:-1]] += cells.pop(form)
    return lemma, pos, features, cells


def like(word, model, old, new):
    lemma, pos, features, cells = model
    assert lemma.replace(old, new) == word, (word, lemma)
    return word, pos, features, {form.replace(old, new): bundles for form, bundles in cells.items()}


def wanted(pos, lemma, form, bundles):
    if form == lemma:
        return True
    if pos == "N":
        return set(bundles) != {"DAT;SG"}
    if pos == "ADJ":
        return any(b.startswith("POS") for b in bundles)
    return any(b.startswith(("IND", "NFIN", "PTCP;PST")) for b in bundles) and set(bundles) != {"IMP;2;SG", "IND;PRS;1;SG"}


def main(write):
    lists = sections()
    known = paradigms()
    frequencies = second_sources.wordfreq(vocabulary.DUMPS / "wordfreq" / "wordfreq-3.1.1.tar.gz", "de")
    rows = [line.split("\t") for line in (vocabulary.HERE / "dict.tsv").read_text(encoding="utf-8").splitlines()]
    by_word = {row[0]: row for row in rows}
    for line in lists["repair"]:
        old, new, tags = line.split(" ")
        row = by_word.get(old) or by_word[new]
        row[0], row[2] = new, tags
        for other in rows:
            if other[3:] == [old]:
                other[3] = new
    keys = {row[0].casefold() for row in rows}
    extra = {p[:2]: p for p in word_forms.read_paradigms(EXTRA)}
    added, touched = {}, set()

    def frequency(word, least):
        return min(MOST, max(least, round(frequencies.get(word.casefold(), 0) * vocabulary.SCALE)))

    for token in (t for line in lists["families"] for t in line.split()):
        lemma, pos = token.split("/")
        for form, bundles in known[lemma, pos][3].items():
            if form.casefold() not in keys and wanted(pos, lemma, form, bundles) and frequencies.get(form.casefold(), 0) >= OCCURS:
                added[form] = [form, frequency(form, FORM), vocabulary.TAGS[pos], lemma]
                keys.add(form.casefold())
        touched.add(lemma)

    for word in (w for line in lists["names"] for w in line.split()):
        if word.casefold() not in keys:
            # "World" is only wanted after "MSCI"; its frequency in wordfreq is that of the English word.
            added[word] = [word, NAME if word == "World" else frequency(word, NAME), "PROPER_NOUN"]
            keys.add(word.casefold())
        else:
            row = next(r for r in rows if r[0].casefold() == word.casefold())
            row[1] = str(max(int(row[1]), NAME))

    for token in (t for line in lists["words"] for t in line.split()):
        if "/" in token and "|" not in token:
            word, tags = token.split("/")
            if word.casefold() not in keys:
                added[word] = [word, frequency(word, LEMMA), tags]
                keys.add(word.casefold())
            continue
        spelled = True
        if "|" in token:
            paradigm = noun(token)
        elif "~" in token:
            word, model, old, new = token.split("~")
            pos = "ADJ" if model == "unbenutzbar" else "V"
            paradigm = like(word, known[model, pos], old, new)
        else:
            spelled = False
            pos = "N" if token[0].isupper() else "V" if (token, "V") in known else "ADJ"
            if (token, pos) not in known:
                print(f"no paradigm: {token}")
                continue
            paradigm = known[token, pos]
        lemma, pos, _, cells = paradigm
        if spelled and (lemma, pos) not in known:
            extra.setdefault((lemma, pos), paradigm)
        for form, bundles in sorted(cells.items(), key=lambda c: c[0] != lemma):
            if form.casefold() in keys or not wanted(pos, lemma, form, bundles):
                continue
            # "Vollbades" beside "Vollbads": of two genitives only the usual one.
            if pos == "N" and bundles == ["GEN;SG"]:
                rivals = [f for f, b in cells.items() if b == ["GEN;SG"]]
                if form != max(rivals, key=lambda f: (frequencies.get(f.casefold(), 0), -len(f))):
                    continue
            # "umschichtetest": nobody says it.
            if form.casefold() not in frequencies and all(b.startswith(("IND;PST;2", "SBJV;PST;2")) for b in bundles):
                continue
            least = LEMMA if form == lemma else FORM
            added[form] = [form, frequency(form, least), vocabulary.TAGS[pos]] + ([] if form == lemma else [lemma])
            keys.add(form.casefold())
        touched.add(lemma)
    natural = {word: row[1] for word, row in added.items()}
    before = set(added)
    vocabulary.make_safe(rows, added, set())
    print(f"{len(added)} rows added for {len(touched)} families; left out as too close to a common word: {sorted(before - set(added))}")
    print("raised:", {w: (natural[w], r[1]) for w, r in added.items() if r[1] != natural[w]})
    if not write:
        print(" ".join(f"{r[0]}:{r[1]}" for r in added.values()))
        return
    new = sorted(added.values(), key=lambda r: (-r[1], r[0]))
    (vocabulary.HERE / "dict.tsv").write_bytes(("\n".join("\t".join(map(str, r)) for r in rows + new) + "\n").encode("utf-8"))
    EXTRA.write_bytes("".join(
        f"{w}\t{pos}\t{features}\t" + " ".join(f"{f}={'|'.join(b)}" for f, b in cells.items()) + "\n"
        for w, pos, features, cells in extra.values()).encode("utf-8"))


if __name__ == "__main__":
    main("--write" in sys.argv)
