# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-696 (German Dictionary Gaps): everyday words the German dictionary lacked, so that autocorrect changed them ("drinnen" to "dringen").
# Run from dictionaries/, then casing, forms and links as in the recipe learned-words-intake.md, section 6:
#
#   python de/gap_words_d696.py            shows what would be added
#   python de/gap_words_d696.py --write    adds the rows to dict.tsv; words that are there already are left alone
#
# Two reasons for the gaps: paradigms.tsv has almost no uninflected words (adverbs, interjections, numerals), and
# vocabulary_d688.py only took words that occur at least 100 times per billion words. gap_words_d696.tsv holds the rows the user
# approved on 2026-12-26 (word, frequency, categories, base form): uninflected headwords of the Wiktionary dump, participles and nouns
# only german-pos-dict knows (at least 60 times), and the selection of vocabulary_d688.py with the limit 50 instead of 100.
#
# gap_decisions_d696.txt says what was left out or changed when looking through them. In addition, a dative like "dem Flusse" is
# left out if the dictionary has a more common word that differs by the umlaut only: there "Flusse" is a slip for "Flüsse".

import sys
from collections import Counter, defaultdict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import vocabulary_d688 as vocabulary  # noqa: E402
import word_forms  # noqa: E402

HERE = Path(__file__).resolve().parent
PLAIN = str.maketrans("äöü", "aou")
UMLAUT_RATIO = 5


def decisions():
    """{section: tokens} of gap_decisions_d696.txt."""
    result, section = defaultdict(list), None
    for line in (HERE / "gap_decisions_d696.txt").read_text(encoding="utf-8").splitlines():
        if line.startswith("["):
            section = line.strip("[]")
        elif line and not line.startswith("#"):
            result[section] += line.split()
    return result


def read(name):
    return [line.split("\t") for line in (HERE / name).read_text(encoding="utf-8").splitlines()]


def families(tokens):
    """The rows of extra_paradigms.tsv for the section "families"; rows for the same base form are replaced."""
    path = HERE / "extra_paradigms.tsv"
    result = {paradigm[:2]: paradigm for paradigm in word_forms.read_paradigms(path)}
    for token in tokens:
        word, *spelled = token.split("|")
        paradigm = vocabulary.noun(word, *(spelled or ["n", word + "s", "-"]))
        result[paradigm[:2]] = paradigm
    return "".join(f"{word}\t{pos}\t{features}\t" + " ".join(f"{form}={'|'.join(bundles)}" for form, bundles in cells.items()) + "\n"
                   for word, pos, features, cells in result.values())


def main(write):
    rows = read("dict.tsv")
    chosen = decisions()
    extra = families(chosen.pop("families"))
    respelled = dict(token.split("=") for token in chosen.pop("spelling"))
    small, frequencies = set(chosen.pop("small")), dict(token.split("=") for token in chosen.pop("frequency"))
    links = dict(token.split("=") for token in chosen.pop("link"))
    # A new word gets no link that repair_links.py would have to take back, see the end of forms_exceptions.tsv.
    decided = set(links)
    links |= {word: lemma for word, lemma in word_forms.exceptions(HERE / "forms_exceptions.tsv")}
    dropped = {word: section for section, words in chosen.items() for word in words}
    approved = read("gap_words_d696.tsv")
    unknown = (set(dropped) | small | set(frequencies) | set(respelled) | decided) - {row[0] for row in approved}
    if unknown:
        sys.exit(f"decisions about words that are not in the list: {sorted(unknown)}")
    known = {row[0].casefold(): row for row in rows}
    with_umlaut = Counter()
    for key, row in known.items():
        if key.translate(PLAIN) != key:
            with_umlaut[key.translate(PLAIN)] = max(with_umlaut[key.translate(PLAIN)], int(row[1]))
    left, added = defaultdict(list), {}
    for word, frequency, tags, *lemma in approved:
        word = respelled.get(word, word)
        if word in links:
            lemma = [links[word]] if links[word] else []
        if word in dropped:
            left[dropped[word]].append(word)
        elif lemma and tags == "NOUN" and word == lemma[0] + "e" and with_umlaut[word.casefold()] >= UMLAUT_RATIO * int(frequency):
            left["dative without umlaut"].append(word)
        elif word.casefold() in known:
            left["known"].append(word)
        elif word in small:
            added[word.lower()] = [word.lower(), int(frequency), "ADJECTIVE,OTHER"]
        else:
            added[word] = [word, int(frequencies.get(word, frequency)), tags]
            # The base form may be written differently since, or have been left out.
            base = lemma and known.get(lemma[0].casefold())
            if base:
                added[word].append(base[0])
            elif lemma and lemma[0] not in dropped:
                added[word].append(lemma[0])
    before = {row[0]: row[1] for row in rows}
    selected = set(added)
    vocabulary.make_safe(rows, added, set(added))
    left["too close to a common word"] = sorted(selected - set(added))
    for row in added.values():
        if row[3:] and row[3].casefold() not in known and row[3] not in added:
            del row[3:]
    for section, words in left.items():
        print(f"left out, {section}: {len(words)}" + ("" if section == "known" else "  " + " ".join(words)))
    print("raised:", " ".join(f"{row[0]}:{before[row[0]]}->{row[1]}" for row in rows if row[1] != before[row[0]]))
    print(f"{len(added)} rows added")
    if write:
        new = sorted(added.values(), key=lambda r: (-r[1], r[0]))
        (HERE / "dict.tsv").write_bytes(("\n".join("\t".join(map(str, r)) for r in rows + new) + "\n").encode("utf-8"))
        (HERE / "extra_paradigms.tsv").write_bytes(extra.encode("utf-8"))


if __name__ == "__main__":
    main("--write" in sys.argv)
