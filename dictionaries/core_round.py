#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
"""
D-711: brings a dictionary to the level of the core classes of `quality_ledger.tsv` and measures whether it is there.

    python core_round.py <code>             applies the round to <code>/dict.tsv; can be repeated, language_round.py does it too
    python core_round.py <code> --review    applies nothing, prints what a person should look at first
    python core_round.py <code> --check     only measures; the numbers that have to be 0 are named below

Needs dumps/<code>/source_readings.tsv of every language (core_sources.py), except --check for Q08, Q10, Q11 and Q12.

    Q01   noise: foreign words and scraps no source of the language knows. Names among them get their tag, the rest goes.
    Q02   categories: tags no source confirms go, words without any category get theirs.
    Q08   contractions: the words with an apostrophe in core_words.tsv, on their floor.
    Q10   words a neighbouring key would silently turn into another one: lifted to 1/75 of it, except accepted ones. Accepted is also a word
          whose neighbour is more than 2,000 times as frequent. A certain neighbouring key is hit about once in 500 letters, so "boso"
          (barefoot) for "bodo" (will) is a slip in more than 80 of 100 cases, and the correction is what the user wants.
    Q11   word pairs of everyday talk (core_pairs.tsv): within the first 12 continuations.
    Q12   everyday words (core_words.tsv) on their floor.
    Q14   English entries that are no English words but keep a common word of this language from being corrected.
    Q17   verb forms with frequency 1 or less that no source and no text knows: at most 0.1 % of all words.

`<code>/core_words.tsv`: words, decision, tags (optional), "#" starts a comment. Decisions: a band A to D (at least as frequent as the word
of rank 300, 1000, 3000, 8000), "drop", "keep" (no noise), "accept" (may be corrected into its neighbour), "raise" (short, but must not).
"own" beside another decision: a word of its own, no form of a rare word that looks the same (Estonian "veel", still, is no form of "vesi").
`core_common.tsv` has the same format and serves all languages in Latin letters.
`<code>/core_pairs.tsv`: word, up to 8 continuations in order, one line per word, no hyphens. `<code>/core_removed.tsv` is written: word, frequency, reason.
"""

import pickle
import re
import subprocess
import sys
from collections import Counter, defaultdict
from math import ceil

import calibrate
import confusables_scan
import relics
import second_sources
import word_forms
from extract_forms import load_config

BANDS = {"A": 300, "B": 1000, "C": 3000, "D": 8000}
CORE = {"NOUN", "VERB", "ADJECTIVE", "PREPOSITION"}
ORDER = ["NOUN", "VERB", "ADJECTIVE", "PREPOSITION", "PROPER_NOUN", "OTHER"]
ROMAN = re.compile("[iıvxlcdm]+$")
VOWEL = re.compile("[aeiouyàáâãäåæèéêëìíîïòóôõöøùúûüýāăąēėęěīįıōőœūůűųəаеёиоуыэюяєіїαεηιουωάέήίόύώϊϋΐΰ]")
SILENT = 0.70
SAFE_RATIO = 75
SLIP = 2000
WINDOW = 12
LINKED_WORDS = 3000
FOREIGN = 10
# Ranks below this are function words; an odd reading of a source ("je" as the name of a letter) must not change them.
FUNCTION_WORDS = 300
LAYOUTS = {"fr": "azerty", "az": "azerbaijani", "el": "greek", "sr": "serbian_cyrillic", "ru": "russian_jcuken", "uk": "ukrainian_jcuken",
           "de": "qwertz", "sl": "qwertz", "hr": "qwertz", "bs": "qwertz"}
LANGUAGES = "az bs cs da de el en es et fi fr hr hu id it lt lv ms nb nl pl pt ro ru sk sl sr sv sw tl tr uk uz".split()


def lines(path):
    return [line.split("\t") for line in path.read_text(encoding="utf-8").split("\n") if line and not line.startswith("#")] if path.exists() else []


def wordfreq(code):
    """The word list of second_sources.py, kept unpacked beside the archive."""
    cache = calibrate.ARCHIVE.with_name(f"{code}.pickle")
    if not cache.exists():
        cache.write_bytes(pickle.dumps(second_sources.wordfreq(calibrate.ARCHIVE, code)))
    return pickle.loads(cache.read_bytes())


def source(code):
    """{word: tags}, words of their own."""
    rows = lines(word_forms.BASE / "dumps" / code / "source_readings.tsv")
    if not rows:
        sys.exit(f"{code}: run core_sources.py {code} first")
    return {row[0]: set(row[1].split(",")) for row in rows}, {row[0] for row in rows if row[2] == "own"}


def everywhere():
    """(words most sources only know as names, words at least six languages have and that are no names) from the sources of all languages."""
    path = word_forms.BASE / "dumps" / "all_readings.tsv"
    if not path.exists():
        names, words = Counter(), Counter()
        for code in LANGUAGES:
            for row in lines(word_forms.BASE / "dumps" / code / "source_readings.tsv"):
                if row[2] == "own":
                    (names if row[1] == "PROPER_NOUN" else words)[row[0]] += 1
        word_forms.save(path, "".join(f"{w}\t{names[w]}\t{words[w]}\n" for w in sorted(names.keys() | words.keys()) if names[w] > 2 * words[w] or words[w] > 5))
    rows = lines(path)
    return {row[0] for row in rows if int(row[1]) > 2 * int(row[2]) and len(row[0]) > 2}, {row[0] for row in rows if int(row[2]) > 5}


class Round:

    def __init__(self, code, with_sources=True):
        self.code = code
        self.path = word_forms.dictionary_path(code)
        self.folder = word_forms.BASE / code
        self.rows = lines(self.path)
        for row in self.rows:
            row[1] = int(row[1])
        self.by_word = {word_forms.lower(row[0]): row for row in self.rows}
        self.adjacency = confusables_scan.build_adjacency(confusables_scan.ROW_LAYOUTS[LAYOUTS.get(code, "qwerty")])
        self.decisions = {}
        self.unlinked = set()
        common = [] if code in ("el", "ru", "sr", "uk") else lines(word_forms.BASE / "core_common.tsv")
        for row in lines(self.folder / "core_words.tsv") + common:
            for word in row[0].split():
                if row[1] == "own":
                    self.unlinked.add(word_forms.lower(word))
                    continue
                self.decisions.setdefault(word_forms.lower(word), (word, row[1], row[2] if len(row) > 2 else ""))
        self.pairs = {row[0]: row[1].split() for row in lines(self.folder / "core_pairs.tsv")}
        self.log = []
        self.forms = None
        if with_sources:
            options = load_config(code).get("calibrate", {})
            calibrate.to_latin = options.get("latin", False)
            listed = options.get("wordfreq", code)
            self.own = wordfreq(listed) if listed else {}
            self.foreign = [wordfreq(other) for other in ("en", "de", "fr", "es", "it") if other != code]
            self.known, self.heads = source(code)
            self.names, self.international = everywhere()
            total = sum(row[1] for row in self.rows)
            self.share = {word: row[1] * 1e9 / total for word, row in self.by_word.items()}

    def kind(self, word):
        return self.decisions.get(word, ("", ""))[1]

    # ------------------------------------------------------------------------------------------------------------------ Q01

    def noise(self):
        """{word: (new tag or None to drop, reason)}"""
        letters = Counter(ch for word in self.heads for ch in set(word))
        alphabet = {ch for ch, n in letters.items() if n * 3000 > len(self.heads)} | set("'-")
        cyrillic = "а" in alphabet
        if "a" in alphabet and not cyrillic and "α" not in alphabet:
            alphabet |= set("abcdefghijklmnopqrstuvwxyz")
        for row in sorted(self.rows, key=lambda row: -row[1])[:3000]:
            # "à" is in few French words, but in very frequent ones.
            if word_forms.lower(row[0]) in self.known:
                alphabet |= set(word_forms.lower(row[0]))
        if self.code == "fi":
            alphabet.add("å")
        abbreviations = {row[0].strip(".").lower() for row in lines(self.folder / "abbreviations.tsv")}
        found = {}
        if self.own:
            tail = self.tail()
            if len(tail) > 0.001 * len(self.rows):
                found.update(dict.fromkeys(tail, (None, "verb form nobody knows")))
        usual = self.floors()["D"]
        smallest = min(self.own.values()) / 2 if self.own else 0
        for word, row in self.by_word.items():
            decision = self.kind(word)
            if decision == "drop":
                found[word] = None, "decided by hand"
            if decision or word in self.known or "PROPER_NOUN" in row[2]:
                continue
            seen = self.own.get(calibrate.key(word), smallest) if self.own else self.share[word]
            abroad = max(other.get(word, 0) for other in self.foreign)
            if word in self.international or word in abbreviations or ROMAN.match(word):
                continue
            if abroad > FOREIGN * seen and "-" not in word:
                found[word] = ("PROPER_NOUN", "name") if word in self.names else (None, "foreign word")
            elif set(word) - alphabet:
                found[word] = None, "foreign letter"
            elif len(word) <= 3 and word.isalpha() and (calibrate.key(word) not in self.own if self.own else not VOWEL.search(word) and row[1] < usual):
                found[word] = None, "scrap"
            elif re.search(r"([^\Waeiouyäöüõа-яіїєέήίόύώάαεηιουω])\1\1|(.)\2\2\2", word) and "-" not in word and (calibrate.key(word) not in self.own if self.own else row[1] < usual):
                found[word] = None, "scrap"
        return found

    def plain_apostrophes(self):
        """Ukrainian "сім’я" with a typographic apostrophe is the word "сім'я", which the keyboard types."""
        count = 0
        for word, row in list(self.by_word.items()):
            plain = word.replace("’", "'")
            if plain != word:
                count += 1
                del self.by_word[word]
                if plain in self.by_word:
                    self.by_word[plain][1] += row[1]
                else:
                    row[0] = row[0].replace("’", "'")
                    self.by_word[plain] = row
        self.rows = list(self.by_word.values())
        for row in self.rows:
            if len(row) > 3:
                row[3] = row[3].replace("’", "'")
        for word in self.by_word:
            self.share.setdefault(word, 0)
        if count:
            self.log.append(f"Q01: {count} words with a typographic apostrophe")

    def clean(self):
        self.plain_apostrophes()
        out = set()
        removed = {row[0]: row for row in lines(self.folder / "core_removed.tsv")}
        for word, (tag, reason) in self.noise().items():
            if tag:
                self.by_word[word][2] = tag
            else:
                out.add(word)
                removed[word] = [word, str(self.by_word[word][1]), reason]
        for word in self.decisions:
            if self.kind(word) != "drop":
                removed.pop(word, None)
        self.rows = [row for row in self.rows if word_forms.lower(row[0]) not in out]
        for row in self.rows:
            if len(row) > 3 and word_forms.lower(row[3]) in out:
                del row[3:]
        self.by_word = {word_forms.lower(row[0]): row for row in self.rows}
        if removed:
            word_forms.save(self.folder / "core_removed.tsv", "# Words core_round.py took out as noise (word, frequency, reason). The gate refuses them.\n" +
                            "".join("\t".join(removed[word]) + "\n" for word in sorted(removed)))
        path = self.folder / "bigram.tsv"
        if out and self.code in relics.CLEAN_PAIRS:
            pairs = path.read_text(encoding="utf-8").split("\n")
            word_forms.save(path, "\n".join(line for line in pairs if not line or not out & {word_forms.lower(w) for w in line.split("\t")[:2]}))
        self.log.append(f"Q01: {len(out)} words removed")

    # ------------------------------------------------------------------------------------------------------------------ Q02

    def categories(self):
        """[(row, new tags)] where the sources disagree with the tags."""
        found = []
        for rank, row in enumerate(sorted(self.rows, key=lambda row: -row[1])):
            word = word_forms.lower(row[0])
            tags = set(row[2].split(","))
            known = self.known.get(word)
            if not known or "PROPER_NOUN" in tags or self.kind(word) and self.decisions[word][2]:
                continue
            core = known & CORE
            new = set(tags)
            if tags == {"OTHER"} and "OTHER" not in known and self.code != "sl":
                # Slovenian has its tags from the reference lexicon itself, which knows the adverbs its other sources lack.
                new |= {tag for tag in core if word in self.heads or tag == "PREPOSITION" or self.supported(word, tag)}
            # Sources often leave out that a noun is a preposition too ("kraj").
            unproven = (tags & CORE) - known - {"PREPOSITION"}
            if "VERB" in known:
                # A participle is as good an adjective.
                unproven.discard("ADJECTIVE")
            if core and rank >= FUNCTION_WORDS:
                new -= unproven
                if tags & unproven and not new & CORE:
                    new |= core
            if new == {"NOUN"} and self.code != "de":
                new.add("OTHER")
            if new != tags:
                found.append((row, ",".join(tag for tag in ORDER if tag in new)))
        return found

    def supported(self, word, tag):
        """Croatian "kamo" (where to) is also a form of the rare noun "kama"; only a family that is in use itself says anything."""
        if self.forms is None:
            path = self.folder / "forms.tsv"
            self.forms = word_forms.read(path) if path.exists() else False
        if not self.forms:
            return True
        most = 0
        for lexeme in self.forms.lexemes_of(word):
            if {"N": "NOUN", "V": "VERB", "ADJ": "ADJECTIVE"}.get(lexeme[2]) == tag:
                family = {word_forms.lower(surface) for surface in (self.forms.lemma(lexeme), *self.forms.cells(lexeme))} - {word}
                most = max(most, sum(self.by_word[w][1] for w in family if w in self.by_word))
        return most * 10 >= self.by_word[word][1]

    # -------------------------------------------------------------------------------------------------------- Q08, Q12, Q11

    def floors(self):
        """{band: frequency}, from the words the register does not name, so that a repeated round keeps them."""
        frequencies = sorted((row[1] for word, row in self.by_word.items() if self.kind(word) not in BANDS), reverse=True)
        return {band: frequencies[min(rank, len(frequencies)) - 1] for band, rank in BANDS.items()}

    def raise_register(self):
        floors = self.floors()
        new, lifted = [], []
        wanted = dict(self.decisions)
        for word in (word for first, words in self.pairs.items() for word in [first, *words]):
            if word_forms.lower(word) not in self.by_word:
                wanted.setdefault(word_forms.lower(word), (word, "D", ""))
        for low, (word, band, tags) in wanted.items():
            if band not in BANDS:
                continue
            row = self.by_word.get(low)
            if row is None:
                row = [word, floors[band], tags or self.new_tags(low)]
                self.rows.append(row)
                self.by_word[low] = row
                new.append(word)
            elif row[1] < floors[band]:
                lifted.append(word)
                row[1] = floors[band]
            if tags:
                row[2] = tags
                if tags == "PROPER_NOUN":
                    row[0] = word
            if row[2] == "PROPER_NOUN" and word == low:
                row[0], row[2] = word, "PROPER_NOUN,OTHER"
        self.log.append(f"Q12: {len(new)} words added ({' '.join(new)}), {len(lifted)} lifted ({' '.join(lifted)}); floors {floors}")

    def new_tags(self, word):
        known = set(self.known.get(word, ())) - {"PROPER_NOUN"} or {"OTHER"}
        if "NOUN" in known:
            known.add("OTHER")
        return ",".join(tag for tag in ORDER if tag in known)

    # ------------------------------------------------------------------------------------------------------------------ Q10

    def silent(self):
        """[(needed frequency, word, neighbour)]: words that one wrong key would turn into the neighbour without asking."""
        strongest = {}
        for word, row in self.by_word.items():
            if row[1] > SAFE_RATIO:
                for other in calibrate.neighbours(word, self.adjacency):
                    if other in self.by_word and strongest.get(other, (0, ""))[0] < row[1]:
                        strongest[other] = row[1], word
        return [(ceil(frequency / SAFE_RATIO), word, other) for word, (frequency, other) in strongest.items()
                if confusables_scan.ratio_factor(frequency / self.by_word[word][1]) >= SILENT]

    def accepted(self, needed, word):
        """Hardly anyone types a word of one or two letters on purpose if a neighbour is so much more frequent."""
        if self.kind(word) in ("raise", *BANDS):
            return False
        return self.kind(word) == "accept" or len(word) < 3 or needed * SAFE_RATIO > SLIP * self.by_word[word][1]

    def protect(self):
        lifted = 0
        while True:
            open_pairs = [pair for pair in self.silent() if not self.accepted(*pair[:2])]
            if not open_pairs:
                break
            for needed, word, _ in open_pairs:
                self.by_word[word][1] = max(needed, self.by_word[word][1] + 1)
                lifted += 1
        self.log.append(f"Q10: {lifted} words lifted")

    # ------------------------------------------------------------------------------------------------------------------ all

    def links(self, before):
        """
        repair_links.py, but a frequent word whose categories did not change gets no new link: "naman" (also) would become a form of
        "maman" just because that was lifted for Q10. Such words go to forms_exceptions.tsv.
        """
        path = self.folder / "forms_exceptions.tsv"
        text = path.read_text(encoding="utf-8") if path.exists() else ""
        given = {row[0] for row in lines(path)}
        text += "".join(f"{word}\t\ta word of its own (D-711)\n" for word in sorted(self.unlinked) if word in self.by_word and word not in given)
        word_forms.save(path, text)
        for word in self.unlinked & self.by_word.keys():
            del self.by_word[word][3:]
        self.save()
        command = [sys.executable, "repair_links.py", self.code, "--write"]
        report = subprocess.run(command, cwd=word_forms.BASE, capture_output=True, text=True, encoding="utf-8", check=True).stdout
        wrong = [row for row in lines(self.path)[:LINKED_WORDS] if len(row) > 3 and row[3] and before.get(row[0]) == [row[2], ""]]
        if wrong:
            word_forms.save(path, text + "".join(f"{row[0]}\t\tno form of \"{row[3]}\", a word much rarer in use (D-711)\n" for row in wrong))
            words = {row[0] for row in wrong}
            word_forms.save(self.path, "\n".join("\t".join(row[:3] if row[0] in words else row) for row in lines(self.path)) + "\n")
            report += subprocess.run(command, cwd=word_forms.BASE, capture_output=True, text=True, encoding="utf-8", check=True).stdout
            report += f"no new link: {' '.join(row[0] + '>' + row[3] for row in wrong)}\n"
        self.log.append(report)

    def clean_all(self):
        # A language without a word list of its own is judged by shares, which move with every word that goes.
        for _ in range(5):
            total = sum(row[1] for row in self.rows)
            self.share = {word: row[1] * 1e9 / total for word, row in self.by_word.items()}
            self.clean()
            if not self.noise():
                break

    def apply(self):
        before = {row[0]: [row[2], row[3] if len(row) > 3 else ""] for row in self.rows}
        self.clean_all()
        changed = self.categories()
        for row, tags in changed:
            row[2] = tags
        self.log.append(f"Q02: {len(changed)} words with other categories")
        self.raise_register()
        self.protect()
        for row, tags in self.categories():
            row[2] = tags
        self.clean_all()
        self.rows.sort(key=lambda row: -row[1])
        self.save()
        if load_config(self.code).get("repair_links", True) and self.code != "en":
            self.links(before)

    def save(self):
        word_forms.save(self.path, "\n".join("\t".join(map(str, row)) for row in self.rows) + "\n")

    def missing_pairs(self):
        return [f"{first} {word}" for first, words in self.pairs.items() for word in [first, *words] if word_forms.lower(word) not in self.by_word]

    def blockers(self):
        """English entries that are no English words, but stand where a common word of this language is meant (Q14)."""
        known, _ = source("en")
        # Real English words, abbreviations and names listed there keep their protection.
        known.update({word.lower(): set() for word in (word_forms.BASE / "en" / "veto_victims_whitelist.txt").read_text(encoding="utf-8").split()})
        result = []
        for row in lines(word_forms.dictionary_path("en")):
            word = word_forms.lower(row[0])
            if int(row[1]) >= 50 and word not in known and word not in self.by_word and "PROPER_NOUN" not in row[2]:
                if any(other in self.by_word and self.by_word[other][1] >= 300 for other in calibrate.neighbours(word, self.adjacency)):
                    result.append(word)
        return result

    def tail(self):
        return [w for w, row in self.by_word.items() if row[1] <= 1 and "VERB" in row[2] and w not in self.known and calibrate.key(w) not in self.own]

    def measure(self):
        floors = self.floors()
        register = [word for word, (_, band, _) in self.decisions.items() if band in BANDS]
        return {
            "Q01": len(self.noise()),
            "Q02": len(self.categories()),
            "Q08": sum("'" in word and word not in self.by_word for word in register),
            "Q10": sum(not self.accepted(needed, word) for needed, word, _ in self.silent()),
            "Q11": len(self.missing_pairs()),
            # The words lifted for Q10 afterwards push the ranks up a little.
            "Q12": sum(word not in self.by_word or self.by_word[word][1] < 0.7 * floors[self.kind(word)] for word in register),
            "Q14": len(self.blockers()),
            "Q17": f"{100 * len(self.tail()) / len(self.rows):.2f} %",
            "register": len(register),
            "pairs": sum(map(len, self.pairs.values())),
        }

    def review(self):
        noise = self.noise()

        def show(title, words, most=60):
            words = sorted(words, key=lambda w: -self.by_word[w][1])
            print(f"{title} ({len(words)}): " + " ".join(f"{w}:{self.by_word[w][1]}" for w in words[:most]))

        for reason in sorted({reason for _, reason in noise.values()}):
            show("Q01 " + reason, [w for w, (_, r) in noise.items() if r == reason])
        changed = self.categories()
        print(f"Q02 ({len(changed)}): " + " ".join(f"{row[0]}:{row[2]}>{tags}" for row, tags in changed[:25]))
        pairs = [(needed, word, other) for needed, word, other in self.silent() if word not in noise and not self.accepted(needed, word)]
        short = sorted((p for p in pairs if len(p[1]) == 3), reverse=True)
        print(f"Q10 three letters ({len(short)}): " + " ".join(f"{w}:{self.by_word[w][1]}>{n}({o})" for n, w, o in short[:50]))
        long = sorted((p for p in pairs if len(p[1]) > 3), key=lambda p: -p[0])
        print(f"Q10 longer ({len(long)}): " + " ".join(f"{w}:{self.by_word[w][1]}>{n}({o})" for n, w, o in long[:30]))
        print("Q14:", self.blockers())


def merged_pairs(code, pairs):
    """
    The word pairs for the pack with those of core_pairs.tsv: they take turns with the most frequent ones already there, so both stay
    among the first continuations.
    """
    chat = {row[0].lower(): row[1].lower().split() for row in lines(word_forms.BASE / code / "core_pairs.tsv")}
    found = defaultdict(dict)
    rest = []
    for line in pairs:
        first, second, count = line.rstrip("\n").split("\t")[:3]
        if first.lower() in chat:
            low = second.lower()
            found[first.lower()][low] = found[first.lower()].get(low, 0) + int(count)
        else:
            rest.append(line)
    for first, words in chat.items():
        counts = found[first]
        others = sorted((n for w, n in counts.items() if w not in words), reverse=True) or [400]
        for i, word in enumerate(words):
            counts[word] = max(counts.get(word, 0), others[min(i * 2 // 3, len(others) - 1)] + 1)
        rest += [f"{first}\t{second}\t{n}\n" for second, n in counts.items()]
    return rest


def shown(code, pairs):
    """The wanted continuations of core_pairs.tsv that are not among the first 12 of the pack."""
    counts = defaultdict(dict)
    for line in pairs:
        first, second, count = line.rstrip("\n").split("\t")[:3]
        counts[first.lower()][second.lower()] = int(count)
    late = []
    for row in lines(word_forms.BASE / code / "core_pairs.tsv"):
        found = counts[row[0].lower()]
        first = sorted(found, key=lambda word: -found[word])[:WINDOW]
        late += [f"{row[0]} {word}" for word in row[1].split() if word.lower() not in first]
    return late


def main(arguments):
    codes = [argument for argument in arguments if not argument.startswith("--")]
    for code in codes:
        work = Round(code)
        if "--review" in arguments:
            work.review()
        elif "--check" not in arguments:
            work.apply()
            print("\n".join(work.log))
        if "--review" not in arguments:
            print(code, " ".join(f"{name} {value}" for name, value in Round(code).measure().items()), flush=True)


if __name__ == "__main__":
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    main(sys.argv[1:])
