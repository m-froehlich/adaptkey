# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms, plan `dictionary-word-forms.md`): reads a kaikki.org/wiktextract dump as a stream and
# writes every inflected form together with its grammatical features. One script for all languages: whatever differs per
# language lives in `dictionaries/<code>/forms_config.json`, never in here.
#
#   python extract_forms.py <code>             reads dumps/<code>/entries.jsonl.gz if present, else the raw dump
#   python extract_forms.py <code> --refresh   rebuilds that cache from the raw dump first
#
# Input:   dictionaries/dumps/<code>/<dump file named in the config>   (never committed)
# Output:  dictionaries/dumps/<code>/paradigms.tsv                     (intermediate, never committed)
#          dictionaries/dumps/<code>/extract_report.txt                (what was dropped, and why)
#
# Rule: a form is only written when all of its tags are understood and its features are complete for its part of speech.
# Anything else is dropped and shows up in the report - never guessed.
#
# Source licence: wiktextract is MIT, the Wiktionary content CC BY-SA 4.0 / GFDL (see CREDITS.md).

import gzip
import json
import os
import re
import sys
import unicodedata
from collections import Counter, defaultdict
from multiprocessing import Pool
from pathlib import Path

BASE = Path(__file__).resolve().parent

# wiktextract normalises the tag names of every edition to English, so this table is language-neutral.
TAG_FEATURES = {
    "nominative": "NOM", "genitive": "GEN", "dative": "DAT", "accusative": "ACC", "vocative": "VOC",
    "instrumental": "INS", "locative": "LOC", "prepositional": "PREP", "partitive": "PRT", "ablative": "ABL",
    "singular": "SG", "plural": "PL", "dual": "DU",
    "masculine": "MASC", "feminine": "FEM", "neuter": "NEUT", "common-gender": "COM",
    "animate": "ANIM", "inanimate": "INAN",
    "strong": "STR", "weak": "WEAK", "mixed": "MIX",
    "positive": "POS", "comparative": "CMPR", "superlative": "SPRL", "predicative": "PRED",
    "definite": "DEF", "indefinite": "INDF",
    "first-person": "1", "second-person": "2", "third-person": "3",
    "present": "PRS", "past": "PST", "imperfect": "IPFV", "future": "FUT",
    "indicative": "IND", "subjunctive": "SBJV", "conditional": "COND", "imperative": "IMP",
    "infinitive": "NFIN", "participle": "PTCP", "gerund": "GER", "passive": "PASS",
}

# Usage marks. They ride inside the bundle with a leading asterisk, so a query can tell them from grammar.
TAG_MARKS = {
    "archaic": "*ARCH", "obsolete": "*ARCH", "outdated": "*ARCH", "dated": "*ARCH",
    "rare": "*RARE", "uncommon": "*RARE", "colloquial": "*COLL", "regional": "*REG", "dialectal": "*REG",
}

CATEGORIES = {
    "case": {"NOM", "GEN", "DAT", "ACC", "VOC", "INS", "LOC", "PREP", "PRT", "ABL"},
    "number": {"SG", "PL", "DU"},
    "gender": {"MASC", "FEM", "NEUT", "COM"},
    "animacy": {"ANIM", "INAN"},
    "type": {"STR", "WEAK", "MIX"},
    "degree": {"POS", "CMPR", "SPRL"},
    "predicative": {"PRED"},
    "definiteness": {"DEF", "INDF"},
    "person": {"1", "2", "3"},
    "tense": {"PRS", "PST", "IPFV", "FUT"},
    "mood": {"IND", "SBJV", "COND", "IMP"},
    "imperative": {"IMP"},
    "nonfinite": {"NFIN", "PTCP", "GER"},
}

# Fixed order inside a bundle, so that equal bundles are equal strings.
ORDER = ["POS", "CMPR", "SPRL", "PRED", "STR", "WEAK", "MIX", "DEF", "INDF",
         "NOM", "GEN", "DAT", "ACC", "VOC", "INS", "LOC", "PREP", "PRT", "ABL",
         "MASC", "FEM", "NEUT", "COM", "ANIM", "INAN",
         "NFIN", "PTCP", "GER", "PASS", "IND", "SBJV", "COND", "IMP", "PRS", "PST", "IPFV", "FUT", "1", "2", "3",
         "SG", "PL", "DU"]
RANK = {feature: i for i, feature in enumerate(ORDER)}


def bundle(features):
    """Joins features in their fixed order; unknown (language-specific) ones and usage marks follow alphabetically."""
    return ";".join(sorted(features, key=lambda f: (f.startswith("*"), RANK.get(f, len(ORDER)), f)))


def config_features(config):
    """Every feature a language's config introduces on its own."""
    texts = [features for _, features in config.get("combine_tags", [])]
    for section in ("raw_tags", "pronouns", "titles"):
        texts += config.get(section, {}).values()
    for lemmas in config.get("lexeme_features", {}).values():
        texts += lemmas.values()
    return {feature for text in texts for feature in text.split(";")}


def is_word(text):
    """One typable word: letters and combining marks, inner apostrophes and hyphens; nothing else."""
    if not text or not text[0].isalpha() or not (text[-1].isalpha() or unicodedata.combining(text[-1])):
        return False
    return all(ch.isalpha() or unicodedata.combining(ch) or ch in "'’-" for ch in text)


class Extractor:
    def __init__(self, config):
        self.config = config
        self.pos = config["pos"]
        self.ignore = set(config.get("ignore_tags", []))
        self.drop = set(config.get("drop_tags", []))
        self.combine = [(set(tags), features.split(";")) for tags, features in config.get("combine_tags", [])]
        self.raw_tags = {tag: features.split(";") for tag, features in config.get("raw_tags", {}).items()}
        self.pronouns = {p: features.split(";") for p, features in config.get("pronouns", {}).items()}
        self.titles = {title: features.split(";") for title, features in config.get("titles", {}).items()}
        self.dropped = Counter()
        self.samples = defaultdict(list)

    def reject(self, reason, word, form):
        self.dropped[reason] += 1
        if len(self.samples[reason]) < 6:
            self.samples[reason].append(f"{word}: {form}")

    def surface(self, form, rules):
        """Strips what a table prints around the form (pronoun, article, exclamation mark)."""
        text = form.strip().rstrip("!").strip()
        for prefix in rules.get("strip_prefixes", []):
            if text.startswith(prefix + " "):
                text = text[len(prefix) + 1:]
                break
        return text.replace("’", "'")

    def features(self, form, rules, person=()):
        """Returns (features, None) or (None, reason). `person` is what the table's pronoun column adds."""
        tags = set(form.get("tags", []))
        found = set()
        for needed, features in self.combine:
            if needed <= tags:
                tags -= needed
                found.update(features)
        for tag in tags:
            if tag in self.drop:
                return None, f"tag not wanted: {tag}"
        for tag in tags:
            if tag in self.ignore:
                continue
            if tag in TAG_FEATURES:
                found.add(TAG_FEATURES[tag])
            elif tag in TAG_MARKS:
                found.add(TAG_MARKS[tag])
            else:
                return None, f"tag unknown: {tag}"
        for tag in form.get("raw_tags", []):
            found.update(self.raw_tags.get(tag, []))
        return self.normalise(found | set(person), rules)

    def normalise(self, found, rules):
        # "defaults": a table that prints only "positive" or "present" leaves out what is obvious to a reader.
        for having, lacking, add in rules.get("defaults", []):
            if all(found & CATEGORIES[c] for c in having) and not any(found & CATEGORIES[c] for c in lacking):
                found = found | set(add)
        for when, remove, add in rules.get("normalise", []):
            if set(when) <= found:
                found = (found - set(remove)) | set(add)
        for category in rules.get("single", ["case", "number", "tense", "mood", "person", "degree", "type"]):
            if len(found & CATEGORIES[category]) > 1:
                return None, f"contradicting {category}"
        for required in rules["required"]:
            if all(found & CATEGORIES[category] for category in required):
                return found, None
        return None, "features incomplete"

    def entry(self, entry):
        """Returns (lemma, pos, lexeme features, {surface: {bundle}}) or None."""
        code = self.pos.get(entry.get("pos"))
        if code is None:
            return None
        rules = self.config["rules"][code]
        lemma = entry["word"].replace("’", "'")
        if not is_word(lemma):
            return None
        cells = defaultdict(set)
        for form in entry.get("forms", []):
            persons = [self.pronouns[p] for p in form.get("pronouns", []) if p in self.pronouns]
            text = self.surface(form.get("form", ""), rules)
            for person in persons or [()]:
                features, reason = self.features(form, rules, person)
                if features is None:
                    self.reject(f"{code} {reason}", lemma, form.get("form", ""))
                elif not is_word(text):
                    self.reject(f"{code} not one word", lemma, form.get("form", ""))
                else:
                    cells[text].add(bundle(features))
        if not cells:
            return None
        declined = any("NOM" in b.split(";") for bundles in cells.values() for b in bundles)
        if entry["pos"] in self.config.get("only_if_declined", []) and not declined:
            return None
        self.complete(lemma, code, cells)
        inherent = set(self.titles.get(entry.get("pos_title"), []))
        if rules.get("inherent_gender"):
            inherent |= {TAG_FEATURES[t] for t in entry.get("tags", [])
                         if TAG_FEATURES.get(t) in CATEGORIES["gender"]}
            if not any("SG" in b.split(";") for bundles in cells.values() for b in bundles):
                inherent.add("PLONLY")
        extra = self.config.get("lexeme_features", {}).get(code, {}).get(lemma)
        if extra:
            inherent |= set(extra.split(";"))
        return lemma, code, bundle(inherent), cells


    def complete(self, lemma, code, cells):
        """Adds what a short table leaves out, by the rules of the config; never touches a function that has a form."""
        present = {b for bundles in cells.values() for b in bundles}
        for pos, source, pattern, replacement, target in self.config.get("complete", []):
            if pos != code or target in present:
                continue
            for surface in ([lemma] if source == "LEMMA" else [s for s, bundles in cells.items() if source in bundles]):
                if re.search(pattern, surface):
                    cells[re.sub(pattern, replacement, surface, count=1)].add(target)
                    present.add(target)
                    break


def build_cache(raw, cache, lang_code):
    """Keeps only this language's entries that carry forms: every later run reads a fraction of the dump."""
    spellings = (f'"lang_code": "{lang_code}"', f'"lang_code":"{lang_code}"')
    kept = 0
    partial = cache.with_suffix(".part")
    with gzip.open(raw, "rt", encoding="utf-8") as source, \
            gzip.open(partial, "wt", encoding="utf-8", compresslevel=3) as target:
        for line in source:
            if '"forms"' not in line or not any(s in line for s in spellings):
                continue
            entry = json.loads(line)
            if entry.get("lang_code") != lang_code or not entry.get("forms"):
                continue
            slim = {k: entry[k] for k in ("word", "pos", "pos_title", "tags", "raw_tags", "forms") if k in entry}
            for form in slim["forms"]:
                form.pop("source", None)
            target.write(json.dumps(slim, ensure_ascii=False) + "\n")
            kept += 1
    partial.replace(cache)
    print(f"cache: {kept} entries -> {cache}", file=sys.stderr)


def merge(found, lexeme):
    """
    Two entries are the same lexeme when lemma, part of speech and inherent features agree and one paradigm contains the
    other. "Tag" (day, plural Tage) and "Tag" (jazz, plural Tags) stay two lexemes.
    """
    lemma, code, inherent, cells = lexeme
    pairs = {(surface, b) for surface, bundles in cells.items() for b in bundles}
    known = found[(lemma, code, inherent)]
    for i, other in enumerate(known):
        if pairs <= other:
            return
        if other <= pairs:
            known[i] = pairs
            return
    known.append(pairs)


def chunks(cache, size=4000):
    lines = []
    with gzip.open(cache, "rt", encoding="utf-8") as f:
        for line in f:
            lines.append(line)
            if len(lines) == size:
                yield lines
                lines = []
    if lines:
        yield lines


def start_worker(config):
    global worker_config
    worker_config = config


def read_chunk(lines):
    extractor = Extractor(worker_config)
    lexemes = [lexeme for lexeme in (extractor.entry(json.loads(line)) for line in lines) if lexeme]
    return lexemes, extractor.dropped, dict(extractor.samples)


def drop_inflected_lemmas(found, config):
    """
    Wiktionary has pages for "das", "dem", "die" that repeat the whole paradigm of "der". For the parts of speech named in
    "one_lemma_per_paradigm" only one of them stays: the larger paradigm, and among equal ones the lemma that is itself a
    nominative masculine (else any nominative) singular.
    """
    def rank(lemma, pairs):
        own = [set(b.split(";")) for surface, b in pairs if surface == lemma]
        if any({"NOM", "MASC", "SG"} <= b for b in own):
            return 0
        return 1 if any({"NOM", "SG"} <= b for b in own) else 2

    titles = {f for features in config.get("titles", {}).values() for f in features.split(";")}
    for pos in config.get("one_lemma_per_paradigm", []):
        candidates = sorted(((-len(pairs), rank(key[0], pairs), key, i, pairs)
                             for key, paradigms in found.items() if key[1] == pos
                             for i, pairs in enumerate(paradigms)), key=lambda c: c[:4])
        kept = []
        for _, _, key, i, pairs in candidates:
            own = set(key[2].split(";")) & titles
            if any(pairs <= other and own <= other_titles and key[0] != lemma for other, other_titles, lemma in kept):
                found[key][i] = None
            else:
                kept.append((pairs, own, key[0]))
    for key in list(found):
        found[key] = [pairs for pairs in found[key] if pairs]


def main(code, refresh):
    config = json.loads((BASE / code / "forms_config.json").read_text(encoding="utf-8"))
    folder = BASE / "dumps" / code
    cache = folder / "entries.jsonl.gz"
    if refresh or not cache.exists():
        build_cache(folder / config["dump"], cache, config["lang_code"])
    found = defaultdict(list)
    dropped = Counter()
    samples = defaultdict(list)
    # Parsing the JSON is what takes the time, so it is spread over processes; the order stays that of the dump.
    with Pool(min(8, max(1, (os.cpu_count() or 2) - 2)), start_worker, (config,)) as pool:
        for lexemes, part_dropped, part_samples in pool.imap(read_chunk, chunks(cache)):
            for lexeme in lexemes:
                merge(found, lexeme)
            dropped.update(part_dropped)
            for reason, words in part_samples.items():
                samples[reason] = (samples[reason] + words)[:6]
    drop_inflected_lemmas(found, config)
    counts = Counter()
    with open(folder / "paradigms.tsv", "w", encoding="utf-8", newline="\n") as out:
        # Homographs stay in the order of the source, which puts the main meaning first.
        for (lemma, pos, inherent), paradigms in sorted(found.items(), key=lambda item: item[0][0]):
            for pairs in paradigms:
                cells = defaultdict(list)
                for surface, b in sorted(pairs):
                    cells[surface].append(b)
                text = " ".join(f"{surface}={'|'.join(bundles)}" for surface, bundles in cells.items())
                out.write(f"{lemma}\t{pos}\t{inherent}\t{text}\n")
                counts[pos] += 1
                counts["forms"] += len(cells)
                counts["bundles"] += len(pairs)
    with open(folder / "extract_report.txt", "w", encoding="utf-8", newline="\n") as report:
        report.write(f"written: {dict(counts)}\n\ndropped forms:\n")
        for reason, n in dropped.most_common():
            report.write(f"{n}\t{reason}\t{' / '.join(samples[reason])}\n")
    print(dict(counts), file=sys.stderr)


if __name__ == "__main__":
    arguments = [a for a in sys.argv[1:] if not a.startswith("--")]
    if len(arguments) != 1 or set(sys.argv[1:]) - set(arguments) - {"--refresh"}:
        sys.exit("usage: python extract_forms.py <code> [--refresh]")
    main(arguments[0], "--refresh" in sys.argv)
