# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-696 (Dictionary Gaps): which common real words a dictionary lacks. It only measures, no dictionary is changed.
#
#   python gap_check.py <code> <dumps folder> [<dict.tsv>]     writes <code>.json and <code>.tsv to dumps/gap_check/
#
# A missing word counts if wordfreq has it at least LOWEST times per billion words and a source of the language knows it: the Wiktionary
# dumps (every headword and every printed form, read raw, so that nothing the extraction for word forms skips is lost here), and the
# lexicons and Wikidata lexemes of more_sources.py. Two causes are told apart:
#   uninflected   an adverb, interjection, numeral, conjunction and the like (UNINFLECTED), which a source made for inflection may lack
#   limit         any other word less common than the limit of the data round ("limit": MIN_NEW of language_round.py, scaled back)
# "coarse" and "old" words are listed apart. "above" are other words that are more common than that limit and still missing; their reason has to be looked at.
# "unknown" are words no source has: names, English and slips, but in a language with a thin source also real words. Read a sample.
# Not counted: names (also words that are a name as well), abbreviations, slips without their accents, and English words.
#
# The small lists of wordfreq end at about 1,000 per billion. A language that only has such a list cannot be measured below that.
# Languages without any list are measured with the sentences of Tatoeba and Universal Dependencies, as far as there are any.

import csv
import gzip
import json
import re
import sys
from collections import Counter, defaultdict
from pathlib import Path

import calibrate
import second_sources
import word_forms
from extract_forms import Extractor, load_config
from language_round import MIN_NEW, NO_WORDS, foreign

LOWEST = 50
UNINFLECTED = {"adv", "intj", "num", "particle", "conj", "prep", "postp", "det", "pron", "article", "contraction", "adv_phrase", "circumpos"}
COARSE = {"vulgar", "slur", "offensive"}
UNUSED = {"obsolete", "archaic", "misspelling", "dated", "outdated", "dialectal", "abbreviation", "nonstandard", "pronunciation-spelling"}
OLD_FORM = {"obsolete", "archaic", "misspelling", "dated", "nonstandard", "romanization", "outdated"}
WORD = re.compile(rb'"word": "([^"\\]+)"')
POS = re.compile(rb'"pos": "([^"]+)"')
FORM = re.compile(rb'"form": "([^"\\]+)"')
TOKEN = re.compile(r"[^\W\d_]+(?:['’][^\W\d_]+)*")
TREEBANK = re.compile(r"^\d+\t([^\t]+)\t[^\t]*\t(?!PROPN|PUNCT|SYM|X|NUM)", re.M)


def counted(code, dumps):
    """Frequencies per billion words from sentences, for a language without a list, and the number of words they were counted in."""
    counts = Counter()
    path = dumps / "tatoeba" / f"{code}.tsv"
    if path.exists():
        for line in path.read_text(encoding="utf-8").splitlines():
            tokens = TOKEN.findall(line.split("\t")[-1])
            # A capital inside a sentence is a name in all of these languages.
            counts.update(word_forms.lower(token) for i, token in enumerate(tokens) if i == 0 or token[0].islower())
    for path in (dumps / "ud").glob(f"{code}_*.conllu"):
        counts.update(word_forms.lower(token) for token in TREEBANK.findall(path.read_text(encoding="utf-8")) if token.isalpha())
    total = sum(counts.values())
    return {word: n / total * 1e9 for word, n in counts.items()}, total


def lexicon_words(code, dumps):
    """(word, "head" or "form", part of speech) of the sources besides Wiktionary."""
    folder = dumps / code
    for name in ("hrLex_v1.3.gz", "srLex_v1.3.gz"):
        for lexicon in {folder / name, dumps / ("hr" if name[0] == "h" else "sr") / name} if code in ("hr", "bs", "sr") else ():
            if lexicon.exists() and not (code == "sr" and name[0] == "h" or code == "hr" and name[0] == "s"):
                with gzip.open(lexicon, "rt", encoding="utf-8") as lines:
                    for line in lines:
                        surface, lemma, tag = line.split("\t")[:3]
                        kind = {"R": "adv", "I": "intj", "M": "num", "C": "conj", "S": "prep", "Q": "particle", "P": "pron", "N": "noun",
                                "V": "verb", "A": "adj"}.get(tag[0])
                        if kind:
                            yield surface, "head" if surface == lemma or kind in UNINFLECTED else "form", "name" if tag[:2] == "Np" else kind
    if (folder / "tezaurs.tsv.gz").exists():
        kinds = {"Apstākļa vārds": "adv", "Izsauksmes vārds": "intj", "Skaitļa vārds": "num", "Partikula": "particle", "Saiklis": "conj",
                 "Prievārds": "prep", "Vietniekvārds": "pron"}
        with gzip.open(folder / "tezaurs.tsv.gz", "rt", encoding="utf-8") as lines:
            for line in lines:
                lemma, features, *forms = line.rstrip("\n").split("\t")
                kind = "name" if "Īpašvārds" in features else next((k for name, k in kinds.items() if f"Vārdšķira:{name}" in features), "noun")
                yield lemma, "head", kind
                for form in forms:
                    yield form.split("=")[0], "form", kind
    if (folder / "sloleks.tsv.gz").exists():
        kinds = {"N": "noun", "V": "verb", "ADJ": "adj", "PROPN": "name", "PRO": "pron", "NUM": "num", "ADV": "adv", "CONJ": "conj", "INTJ": "intj",
                 "PART": "particle", "PREP": "prep"}
        with gzip.open(folder / "sloleks.tsv.gz", "rt", encoding="utf-8") as lines:
            for line in lines:
                lemma, pos, _, _, *forms = line.rstrip("\n").split("\t")
                if pos in kinds:
                    for surface, _, count in (form.split("=") for form in forms if form):
                        # A form its corpus never has only follows from the paradigm.
                        if count != "0":
                            yield surface, "head" if surface == lemma or kinds[pos] in UNINFLECTED else "form", kinds[pos]
    if (folder / "malindo_dic_2024.tsv").exists():
        for line in (folder / "malindo_dic_2024.tsv").read_text(encoding="utf-8").splitlines():
            fields = line.split("\t")
            if len(fields) > 2:
                yield fields[2], "form", "word"
    if (folder / "eesthetic").exists():
        with open(folder / "eesthetic" / "estonian_paradigms.csv", encoding="utf-8") as table:
            for row in csv.DictReader(table):
                yield row.get("orth_form", ""), "form", "word"
    if (folder / "wikidata.jsonl.gz").exists():
        kinds = {"Q380057": "adv", "Q83034": "intj", "Q147276": "name", "Q36484": "conj", "Q184943": "particle"}
        with gzip.open(folder / "wikidata.jsonl.gz", "rt", encoding="utf-8") as lines:
            for line in lines:
                entry = json.loads(line)
                kind = kinds.get(entry["pos"], "word")
                yield entry["lemma"], "head", kind
                for form, _ in entry["forms"]:
                    yield form, "form", kind


def usage(entry):
    """"coarse" if at least half of the senses are, "old" if every other one is out of use or no standard spelling, else ""."""
    senses = [set(sense.get("tags", [])) for sense in entry.get("senses", [])] or [set()]
    coarse = [tags for tags in senses if tags & COARSE]
    if 2 * len(coarse) >= len(senses) or senses[0] & COARSE:
        return "coarse"
    return "old" if all(tags & (UNUSED | COARSE) for tags in senses) else ""


def dump_words(paths, language, wanted, plain, coarse_heads):
    mark = f'"lang_code": "{language}"'.encode()

    def hits_of(pattern, line):
        return {text for text in set(pattern.findall(line)) if b" " not in text and word_forms.lower(plain(text.decode("utf-8", "ignore"))) in wanted}

    for path in paths:
        with gzip.open(path, "rb") as lines:
            for line in lines:
                if mark not in line:
                    continue
                # Derived and related words are listed with "word", too: which one is the headword only the parsed line tells.
                if any(f'"{tag}"'.encode() in line for tag in COARSE):
                    entry = json.loads(line)
                    if entry.get("lang_code") == language and usage(entry) == "coarse":
                        coarse_heads.add(word_forms.lower(plain(entry.get("word", ""))))
                heads, hits = hits_of(WORD, line), hits_of(FORM, line)
                if not hits and not heads:
                    continue
                entry = json.loads(line)
                word = entry.get("word", "")
                if entry.get("lang_code") != language or entry.get("pos") in NO_WORDS | {"abbreviation"} or word.encode() not in heads and not hits:
                    continue
                kind = usage(entry) or entry.get("pos", "")
                if word.encode() in heads:
                    yield plain(word), "head", kind
                for form in entry.get("forms", []):
                    text = form.get("form", "")
                    if text.encode() in hits:
                        yield plain(text), "form", "old" if OLD_FORM & set(form.get("tags", [])) else kind


def main(code, dumps, dictionary):
    config = load_config(code)
    options = config.get("calibrate", {})
    calibrate.to_latin = options.get("latin", False)
    listed = options.get("wordfreq", code)
    archive = dumps / "wordfreq" / "wordfreq-3.1.1.tar.gz"
    total = None
    if listed:
        frequencies = second_sources.wordfreq(archive, listed)
    else:
        frequencies, total = counted(code, dumps)
    english = second_sources.wordfreq(archive, "en") if code != "en" else {}
    rows = [line.split("\t") for line in dictionary.read_text(encoding="utf-8").split("\n") if line]
    known = {calibrate.key(word_forms.lower(row[0])) for row in rows}
    factor = calibrate.scale(rows, frequencies)
    limit = MIN_NEW / factor
    twins = calibrate.accented_twins(frequencies)
    # A pair of letters is seldom a word one misses, and mostly an abbreviation.
    wanted = {word: n for word, n in frequencies.items() if n >= LOWEST and word.isalpha() and len(word) > 2 and word not in known
              and not (len(word) > 3 and twins.get(word, 0) > n) and not foreign(word, n, english)}
    if calibrate.to_latin:
        class Latin(dict):
            def __contains__(self, word):
                return dict.__contains__(self, calibrate.key(word))
        wanted = Latin(wanted)
    extractor = Extractor(config)
    paths = [dumps / "sh-extract.jsonl.gz"] if config["lang_code"] == "sh" else [
        path for path in (dumps / code / f"{code}-extract.jsonl.gz", dumps / code / f"{code}-en-extract.jsonl.gz") if path.exists()]
    script = re.compile(config["script"]) if config.get("script") else None
    evidence, coarse_heads = defaultdict(set), set()
    spelling = defaultdict(Counter)
    for source in (dump_words(paths, config["lang_code"], wanted, lambda text: extractor.surface(text, {}), coarse_heads), lexicon_words(code, dumps)):
        for word, how, kind in source:
            low = word_forms.lower(word)
            if low in wanted and (not script or script.search(word)):
                evidence[calibrate.key(low)].add((how, kind))
                spelling[calibrate.key(low)][word] += 1
    groups = defaultdict(list)
    for word, n in sorted(wanted.items(), key=lambda item: -item[1]):
        found = evidence.get(word, set())
        kinds = {kind for _, kind in found}
        if not found:
            group = "unknown"
        elif "coarse" in kinds:
            group = "coarse"
        elif kinds == {"old"}:
            group = "old"
        elif "name" in kinds or code != "de" and all(text[0].isupper() for text in spelling[word]):
            group = "name"
        elif any(how == "head" and kind in UNINFLECTED for how, kind in found):
            group = "uninflected"
        else:
            group = "limit" if n < limit else "above"
        small = next((text for text in spelling[word] if text[0].islower()), None)
        groups[group].append((small or (spelling[word].most_common(1)[0][0] if found else word), round(n), " ".join(sorted(kinds))))
    result = {"code": code, "rows": len(rows), "limit": round(limit), "lowest": round(max(LOWEST, min(frequencies.values()))), "sentences": total,
              "groups": {name: {"words": len(words), "per_million": round(sum(n for _, n, _ in words) / 1000), "at_least_100": sum(n >= 100 for _, n, _ in words),
                                "at_least_1000": sum(n >= 1000 for _, n, _ in words)} for name, words in groups.items()}}
    target = word_forms.BASE / "dumps" / "gap_check"
    target.mkdir(parents=True, exist_ok=True)
    (target / f"{code}.json").write_text(json.dumps(result, ensure_ascii=False, indent=1), encoding="utf-8")
    (target / f"{code}.tsv").write_text("".join(f"{name}\t{word}\t{n}\t{kinds}\n" for name, words in groups.items() for word, n, kinds in words), encoding="utf-8")
    (target / f"{code}.coarse.txt").write_text("\n".join(sorted(coarse_heads)) + "\n", encoding="utf-8")
    print(json.dumps(result, ensure_ascii=False))


if __name__ == "__main__":
    if len(sys.argv) not in (3, 4):
        sys.exit("usage: python gap_check.py <code> <dumps folder> [<dict.tsv>]")
    main(sys.argv[1], Path(sys.argv[2]), Path(sys.argv[3]) if len(sys.argv) == 4 else word_forms.dictionary_path(sys.argv[1]))
