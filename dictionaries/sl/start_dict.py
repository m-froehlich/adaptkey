# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-704 (Slovenian Language Pack): the first dict.tsv and bigram.tsv, before language_round.py. From dictionaries/:
#
#   python sl/start_dict.py      dumps/sl/{sloleks.tsv.gz, wiki_freq.tsv, wiki_bigram.tsv} -> sl/dict.tsv, sl/bigram.tsv,
#                                sl/forms_exceptions.tsv, dumps/sl/dict_start.tsv
#
# Words and frequencies come from Sloleks, whose counts are those of the corpus Gigafida 2.0; it is ten times larger than Wikipedia and has
# more everyday language. Wikipedia gives the pairs, and the few words the lexicon lacks, if they are usually written small (else they are
# names) and wordfreq has them too (else they are foreign or page furniture).

import gzip
import statistics
import sys
from collections import Counter, defaultdict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

import calibrate
import second_sources
import word_forms

FOLDER = word_forms.BASE / "dumps" / "sl"
TOP = 1_000_000
# Occurrences in Gigafida an ordinary word needs. A name comes in if it is well known in all its forms together, with every form that is
# not quite rare: "Libiji" belongs to "Libija". Rare names would only replace typed words.
MIN_WORD, MIN_NAME, MIN_NAME_FORM = 20, 3000, 100
# English words from titles and names ("the", "love"): so common in English, so much more common there than in Slovenian, and never inflected.
# "glad" (hunger) and "moment" are Slovenian words too, which shows in "glada, momenta".
ENGLISH, ENGLISH_RATIO, UNINFLECTED = 20000, 30, 0.95
# From this share on, a word is an adverb or a particle rather than the form of a noun or verb that looks the same: "spet" (again).
OWN_WORD = 0.8
INFLECTED = {"N", "V", "ADJ", "PRO", "NUM", "PROPN"}
MIN_WIKI = 20
MIN_PAIR = 3
# A part of speech, or being a name, counts from this share of a word's occurrences on.
SHARE, NAME_SHARE = 0.02, 0.9
LETTERS = set("abcčćdđefghijklmnoprsštuvzž")
TAGS = {"N": ("NOUN", "OTHER"), "V": ("VERB",), "ADJ": ("ADJECTIVE",), "PREP": ("PREPOSITION",)}
ORDER = ["NOUN", "VERB", "ADJECTIVE", "PREPOSITION", "PROPER_NOUN", "OTHER"]


def lexicon():
    """{word in small letters: {part of speech: count}}, and for a form of a name how common the whole name is."""
    found, families = defaultdict(Counter), Counter()
    with gzip.open(FOLDER / "sloleks.tsv.gz", "rt", encoding="utf-8") as entries:
        for entry in entries:
            _, pos, _, _, *forms = entry.rstrip("\n").split("\t")
            cells = [form.split("=") for form in forms if form]
            family = sum(int(count) for _, _, count in cells)
            for surface, _, count in cells:
                word = surface.lower()
                found[word]["PROPN" if surface[0].isupper() else pos] += int(count)
                families[word] = max(families[word], family)
    return found, families


def tags_of(counts, total):
    if counts["PROPN"] >= NAME_SHARE * total:
        return "PROPER_NOUN"
    kinds = {tag for pos, count in counts.items() if pos != "PROPN" and count >= SHARE * total for tag in TAGS.get(pos, ("OTHER",))}
    return ",".join(tag for tag in ORDER if tag in kinds) or "OTHER"


def main():
    words, families = lexicon()
    english, everyday = (second_sources.wordfreq(calibrate.ARCHIVE, code) for code in ("en", "sl"))
    rows, kept, own = {}, Counter(), []
    for word, counts in words.items():
        total = sum(counts.values())
        tags = tags_of(counts, total)
        if set(word) - LETTERS or total < (MIN_NAME_FORM if tags == "PROPER_NOUN" else MIN_WORD) or len(word) == 1 and tags in ("PROPER_NOUN", "NOUN,OTHER"):
            continue
        if tags == "PROPER_NOUN" and families[word] < MIN_NAME:
            continue
        if tags in ("PROPER_NOUN", "NOUN,OTHER") and total > UNINFLECTED * families[word] and english.get(word, 0) > max(ENGLISH, ENGLISH_RATIO * everyday.get(word, 0)):
            kept["English"] += 1
            continue
        if counts["ADJ"] < SHARE * total and sum(n for pos, n in counts.items() if pos not in INFLECTED) >= OWN_WORD * total:
            own.append(word)
        rows[word] = total, tags
        kept["name" if tags == "PROPER_NOUN" else "word"] += 1
    # Abbreviations without their full stop, colloquial words and the like, which the lexicon lacks.
    same = statistics.median(rows[word][0] / count for word, count in everyday.items() if word in rows)
    for word, pos in (line.split("\t") for line in (word_forms.BASE / "sl" / "extra_words.tsv").read_text(encoding="utf-8").splitlines()):
        if word not in rows:
            rows[word] = max(MIN_WORD, round(everyday.get(word, 0) * same)), "PROPER_NOUN" if pos == "PROPN" else ",".join(TAGS.get(pos, ("OTHER",)))
            kept["extra"] += 1
    wiki = [line.rstrip("\n").split("\t") for line in open(FOLDER / "wiki_freq.tsv", encoding="utf-8")]
    ratio = statistics.median(rows[word][0] / int(count) for word, count, _ in wiki if word in rows and int(count) >= 1000)
    unknown = []
    for word, count, capitals in wiki:
        count = int(count)
        if word in words or count < MIN_WIKI or len(word) < 3 or "-" in word or int(capitals) > 0.3 * count or word not in everyday or english.get(word, 0) > 1000:
            continue
        rows[word] = max(1, round(count * ratio)), "OTHER"
        unknown.append(word)
    top = max(total for total, _ in rows.values())
    ranked = sorted(rows.items(), key=lambda row: (-row[1][0], row[0]))
    text = "".join(f"{word}\t{max(1, round(total * TOP / top))}\t{tags}\n" for word, (total, tags) in ranked)
    word_forms.save(word_forms.BASE / "sl" / "dict.tsv", text)
    word_forms.save(FOLDER / "dict_start.tsv", text)
    word_forms.save(word_forms.BASE / "sl" / "forms_exceptions.tsv", "# D-688: words without a base form although forms.tsv has a form that looks the same (word, lemma or nothing, reason).\n"
                    + "".join(f"{word}\t\tby sl/start_dict.py: mostly an uninflected word of its own\n" for word in sorted(own) if set(words[word]) & INFLECTED)
                    + "kva\t\tcolloquial for \"kaj\", no form of the unit kV\n")
    pairs = 0
    with open(FOLDER / "wiki_bigram.tsv", encoding="utf-8") as source, open(word_forms.BASE / "sl" / "bigram.tsv", "w", encoding="utf-8", newline="\n") as out:
        for line in source:
            first, second, count = line.rstrip("\n").split("\t")
            if int(count) >= MIN_PAIR and first in rows and second in rows:
                out.write(line)
                pairs += 1
    print(f"{dict(kept)}, {len(unknown)} only in Wikipedia (counts times {ratio:.1f}), {pairs} pairs")
    print(" ".join(unknown[:200]))


if __name__ == "__main__":
    main()
