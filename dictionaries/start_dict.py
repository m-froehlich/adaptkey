# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-704 (Slovenian Language Pack), D-705 (Croatian and Bosnian Words with C): the first dict.tsv and bigram.tsv of a language that has a
# lexicon with corpus counts, before language_round.py.
#
#   python start_dict.py <code>      the lexicon in dumps/ and dumps/<code>/{wiki_freq.tsv, wiki_bigram.tsv} -> <code>/dict.tsv,
#                                    <code>/bigram.tsv, <code>/forms_exceptions.tsv, dumps/<code>/dict_start.tsv
#
# Words and frequencies come from the lexicon: Sloleks with the counts of Gigafida 2.0, hrLex with those of hrWaC. These corpora are more than
# ten times larger than Wikipedia and have more everyday language. Wikipedia gives the pairs, and the few words the lexicon lacks, if they are
# usually written small (else they are names) and wordfreq has them too (else they are foreign or page furniture).
#
# Bosnian has no corpus of its own here. A word must occur in the Bosnian Wikipedia, which then also gives its frequency, or be common in the
# Croatian as well as in the Serbian lexicon.
#
# hrLex has no count for some everyday words ("zašto", "mozak"). They get theirs from Wikipedia and their part of speech from the lexicon.
#
# Croatian and Bosnian had a dictionary before. Its words stay if any source knows them, so that nothing gets lost that was added by hand.

import gzip
import statistics
import subprocess
import sys
from collections import Counter, defaultdict

import calibrate
import second_sources
import word_forms
from language_round import neighbour_spelling

DUMPS = word_forms.BASE / "dumps"
# The list of wordfreq.
EVERYDAY = {"sl": "sl", "hr": "sh", "bs": "sh"}
TOP = 1_000_000
# Occurrences in the corpus an ordinary word needs. A name comes in if it is well known in all its forms together, with every form that is
# not quite rare: "Libiji" belongs to "Libija". Rare names would only replace typed words.
MIN_WORD, MIN_NAME, MIN_NAME_FORM = 20, 3000, 100
# English words from titles and names ("the", "love"): so common in English, so much more common there than in the language, and never inflected.
# "glad" (hunger) and "moment" are Slovenian words too, which shows in "glada, momenta".
ENGLISH, ENGLISH_RATIO, UNINFLECTED = 20000, 30, 0.95
# From this share on, a word is an adverb or a particle rather than the form of a noun or verb that looks the same: "spet" (again).
OWN_WORD = 0.8
INFLECTED = {"N", "V", "ADJ", "PRO", "NUM", "PROPN"}
MIN_WIKI = 20
# Occurrences that keep a word of the former dictionary: a real rare word that is lost is worse than one nobody uses.
MIN_FORMER = 3
# Occurrences in the Bosnian Wikipedia that make a word Bosnian.
MIN_SEEN = 3
# The commit with the Croatian and Bosnian dictionaries that lack the words with "c".
BEFORE = "43f05b91"
MIN_PAIR = 3
# A part of speech, or being a name, counts from this share of a word's occurrences on.
SHARE, NAME_SHARE = 0.02, 0.9
LETTERS = set("abcčćdđefghijklmnoprsštuvzž")
TAGS = {"N": ("NOUN", "OTHER"), "V": ("VERB",), "ADJ": ("ADJECTIVE",), "PREP": ("PREPOSITION",)}
ORDER = ["NOUN", "VERB", "ADJECTIVE", "PREPOSITION", "PROPER_NOUN", "OTHER"]


HRLEX_POS = {"Nc": "N", "Np": "PROPN", "Ag": "ADJ", "As": "ADJ", "Ap": "V", "Rr": "V", "V": "V", "M": "NUM", "P": "PRO", "R": "ADV", "S": "PREP",
             "C": "CONJ", "Q": "PART", "I": "INTJ", "Y": "ABBR"}


def lexicon(code, silent):
    if code == "sl":
        return sloleks()
    words, families = hrlex("hr/hrLex_v1.3.gz", silent)
    return (words, families) if code == "hr" else shared(words, families)


def hrlex(path, silent=None):
    """As sloleks(); the tag decides what a name is. `silent` receives {word: {part of speech: 1}} of the forms without a count."""
    found, groups = defaultdict(Counter), Counter()
    forms = defaultdict(set)
    with gzip.open(DUMPS / path, "rt", encoding="utf-8") as lines:
        for line in lines:
            surface, lemma, tag, _, _, _, count, _ = line.rstrip("\n").split("\t")
            pos = HRLEX_POS.get(tag[:2]) or HRLEX_POS.get(tag[0])
            if not pos or count == "0":
                if pos and silent is not None:
                    silent[surface.lower()][pos] = 1
                continue
            word = surface.lower()
            found[word][pos] += int(count)
            groups[lemma, pos] += int(count)
            forms[word].add((lemma, pos))
    return found, Counter({word: max(groups[group] for group in own) for word, own in forms.items()})


def shared(words, families):
    """The words of Bosnian with their counts, see above. They are scaled to the Croatian ones."""
    serbian, _ = hrlex("sr/srLex_v1.3.gz")
    seen = {word: int(count) for word, count, _ in counts_of("bs")}
    ratio = statistics.median(sum(words[word].values()) / count for word, count in seen.items() if count >= 1000 and word in words)
    result = {}
    for word in words.keys() | serbian.keys():
        kinds = words[word] if word in words else serbian[word]
        total = sum(kinds.values())
        both = min(total, sum(serbian[word].values())) if word in serbian and word in words else 0
        count = seen.get(word, 0)
        wanted = count * ratio if count >= MIN_SEEN else both if both >= MIN_WORD else 0
        if wanted:
            result[word] = Counter({pos: max(1, round(n * wanted / total)) for pos, n in kinds.items()})
            families[word] = max(families[word], round(wanted))
    return result, families


def counts_of(code):
    return [line.rstrip("\n").split("\t") for line in open(DUMPS / code / "wiki_freq.tsv", encoding="utf-8")]


def former(code):
    """The rows of the dictionary before D-705, the last one with the mistake."""
    shown = subprocess.run(["git", "show", f"{BEFORE}:./{code}/dict.tsv"], capture_output=True, cwd=word_forms.BASE, check=True).stdout.decode("utf-8")
    return [line.split("\t") for line in shown.split("\n") if line]


def sloleks():
    """{word in small letters: {part of speech: count}}, and for a form of a name how common the whole name is."""
    found, families = defaultdict(Counter), Counter()
    with gzip.open(DUMPS / "sl" / "sloleks.tsv.gz", "rt", encoding="utf-8") as entries:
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


def main(code):
    folder = DUMPS / code
    words, families = lexicon(code, silent := defaultdict(Counter))
    english, everyday = (second_sources.wordfreq(calibrate.ARCHIVE, listed) for listed in ("en", EVERYDAY[code]))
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
    for word, pos in (line.split("\t") for line in (word_forms.BASE / code / "extra_words.tsv").read_text(encoding="utf-8").splitlines()):
        if word not in rows:
            rows[word] = max(MIN_WORD, round(everyday.get(word, 0) * same)), "PROPER_NOUN" if pos == "PROPN" else ",".join(TAGS.get(pos, ("OTHER",)))
            kept["extra"] += 1
    wiki = counts_of(code)
    ratio = statistics.median(rows[word][0] / int(count) for word, count, _ in wiki if word in rows and int(count) >= 1000)
    old = {word.lower(): tags for word, _, tags, *_ in former(code)} if code != "sl" else {}
    # What only the Serbian lexicon knows ("vreme") is no Croatian or Bosnian word.
    serbian = hrlex("sr/srLex_v1.3.gz")[0] if code != "sl" else {}
    sister = set(serbian)
    unknown = []
    for word, count, capitals in wiki:
        count = int(count)
        if word in words or count < MIN_WIKI or len(word) < 3 or "-" in word or int(capitals) > 0.3 * count or word not in everyday or english.get(word, 0) > 1000:
            continue
        if word in sister and word not in silent and word not in old:
            continue
        rows[word] = max(1, round(count * ratio)), tags_of(silent[word], sum(silent[word].values())) if word in silent else old.get(word, "OTHER")
        unknown.append(word)
    if code != "sl":
        seen = {word: int(count) for word, count, _ in wiki}
        gone = []
        attested = hrlex("hr/hrLex_v1.3.gz")[0]
        for low, tags in old.items():
            if low in rows:
                continue
            in_lexicon = max(sum(known[low].values()) if low in known else 0 for known in (attested, serbian))
            evidence = max(in_lexicon, round(seen[low] * ratio) if seen.get(low, 0) >= MIN_WIKI else 0, round(everyday.get(low, 0) * same))
            # A fragment ("rkva") may occur here and there as a slip.
            if low not in attested and neighbour_spelling(low, rows, False):
                # Serbian "mesto" beside "mjesto".
                gone.append(low)
            elif evidence >= MIN_FORMER:
                rows[low] = evidence, tags
                kept["former"] += 1
            else:
                gone.append(low)
        print(f"{len(gone)} words of the former dictionary are in no source: " + " ".join(gone[:150]))
    top = max(total for total, _ in rows.values())
    ranked = sorted(rows.items(), key=lambda row: (-row[1][0], row[0]))
    text = "".join(f"{word}\t{max(1, round(total * TOP / top))}\t{tags}\n" for word, (total, tags) in ranked)
    word_forms.save(word_forms.BASE / code / "dict.tsv", text)
    word_forms.save(folder / "dict_start.tsv", text)
    word_forms.save(word_forms.BASE / code / "forms_exceptions.tsv", "# D-688: words without a base form although forms.tsv has a form that looks the same (word, lemma or nothing, reason).\n"
                    + "".join(f"{word}\t\tby start_dict.py: mostly an uninflected word of its own\n" for word in sorted(own) if set(words[word]) & INFLECTED)
                    + ("kva\t\tcolloquial for \"kaj\", no form of the unit kV\n" if code == "sl" else ""))
    pairs = 0
    with open(folder / "wiki_bigram.tsv", encoding="utf-8") as source, open(word_forms.BASE / code / "bigram.tsv", "w", encoding="utf-8", newline="\n") as out:
        for line in source:
            first, second, count = line.rstrip("\n").split("\t")
            if int(count) >= MIN_PAIR and first in rows and second in rows and first.isalpha() and second.isalpha():
                out.write(line)
                pairs += 1
    print(f"{dict(kept)}, {len(unknown)} only in Wikipedia (counts times {ratio:.1f}), {pairs} pairs")
    print(" ".join(unknown[:200]))


if __name__ == "__main__":
    if len(sys.argv) != 2 or sys.argv[1] not in EVERYDAY:
        sys.exit("usage: python start_dict.py " + "|".join(EVERYDAY))
    main(sys.argv[1])
