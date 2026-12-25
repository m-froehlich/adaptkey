# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms, plan `dictionary-word-forms.md`): reads a kaikki.org/wiktextract dump as a stream and
# writes every inflected form together with its grammatical features. One script for all languages: whatever differs per
# language lives in `dictionaries/<code>/forms_config.json`, never in here. What most languages have in common is in
# `forms_common.json`; a config with `"common": true` builds on it (lists are joined, "required" and single values replaced).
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
    "inessive": "INE", "elative": "ELA", "illative": "ILL", "adessive": "ADE", "allative": "ALL", "essive": "ESS",
    "translative": "TRL", "abessive": "ABE", "comitative": "COMI", "instructive": "INST", "terminative": "TER",
    "superessive": "SUPE", "delative": "DEL", "sublative": "SUBL", "causal-final": "CAUF", "essive-formal": "ESSF",
    "short-form": "SHORT", "adverbial": "CONV", "transgressive": "CONV", "converb": "CONV", "supine": "SUP",
    "aorist": "AOR", "preterite": "PST", "impersonal": "IMPRS", "negative": "NEG",
}

# Usage marks. They ride inside the bundle with a leading asterisk, so a query can tell them from grammar.
TAG_MARKS = {
    "archaic": "*ARCH", "obsolete": "*ARCH", "outdated": "*ARCH", "dated": "*ARCH",
    "rare": "*RARE", "uncommon": "*RARE", "colloquial": "*COLL", "regional": "*REG", "dialectal": "*REG",
}

CATEGORIES = {
    "case": {"NOM", "GEN", "DAT", "ACC", "VOC", "INS", "LOC", "PREP", "PRT", "ABL", "INE", "ELA", "ILL", "ADE", "ALL", "ESS",
             "TRL", "ABE", "COMI", "INST", "TER", "SUPE", "DEL", "SUBL", "CAUF", "ESSF"},
    "number": {"SG", "PL", "DU"},
    "gender": {"MASC", "FEM", "NEUT", "COM"},
    "animacy": {"ANIM", "INAN"},
    "type": {"STR", "WEAK", "MIX"},
    "degree": {"POS", "CMPR", "SPRL"},
    "predicative": {"PRED"},
    "definiteness": {"DEF", "INDF"},
    "person": {"1", "2", "3"},
    "tense": {"PRS", "PST", "IPFV", "FUT", "AOR"},
    "mood": {"IND", "SBJV", "COND", "IMP"},
    "imperative": {"IMP"},
    "nonfinite": {"NFIN", "PTCP", "GER", "CONV", "SUP"},
    "impersonal": {"IMPRS"},
    "short": {"SHORT"},
}

# Features only more_sources.py gives: reported speech, obligation (Latvian), habitual past (Lithuanian); the aspects and the focus of Tagalog
# verbs; for Malay and Indonesian the stem, the root, the suffixes "-ku, -mu, -nya", "-lah", "-kah" and "-pun"; the Tagalog
# linker "-ng"; for Swahili verbs the relative ("anayesoma", who reads) and the object inside the verb ("anamsoma").
MORE_FEATURES = {"QUOT", "DEB", "FREQ", "HALF", "VIR", "NVIR", "COMPL", "PROG", "CONT", "OBJ", "BEN", "DIR", "CAUS", "ACT", "BASE", "ROOT",
                 "PSS1", "PSS2", "PSS3", "EMPH", "INT", "PUN", "INFL",
                 "PSS1P", "PSS2P", "PSS3P", "ART", "DEM", "PRF", "INTS", "NMLZ", "POT", "NFIN2", "NFIN3", "EVID", "NEC", "OPT", "PLUP",
                 "LNK", "REL", "REFL", "ARGAC1S", "ARGAC2S", "ARGAC3S", "ARGAC1P", "ARGAC3P"}

# Fixed order inside a bundle, so that equal bundles are equal strings.
ORDER = ["POS", "CMPR", "SPRL", "PRED", "STR", "WEAK", "MIX", "DEF", "INDF",
         "NOM", "GEN", "DAT", "ACC", "VOC", "INS", "LOC", "PREP", "PRT", "ABL", "INE", "ELA", "ILL", "ADE", "ALL",
         "ESS", "TRL", "ABE", "COMI", "INST", "TER", "SUPE", "DEL", "SUBL", "CAUF", "ESSF", "SHORT",
         "MASC", "FEM", "NEUT", "COM", "ANIM", "INAN",
         "NFIN", "PTCP", "GER", "CONV", "SUP", "PASS", "NEG", "IMPRS", "IND", "SBJV", "COND", "IMP", "PRS", "PST", "IPFV", "FUT", "AOR", "1", "2", "3",
         "SG", "PL", "DU", "UNSPEC"]
RANK = {feature: i for i, feature in enumerate(ORDER)}


def bundle(features):
    """Joins features in their fixed order; unknown (language-specific) ones and usage marks follow alphabetically."""
    return ";".join(sorted(features, key=lambda f: (f.startswith("*"), RANK.get(f, len(ORDER)), f)))


def merged(base, own):
    """The language's config on top of the common one."""
    if isinstance(base, dict) and isinstance(own, dict):
        return {k: own[k] if k == "required" and k in own else merged(base[k], own[k]) if k in base and k in own
                else own.get(k, base.get(k)) for k in {**base, **own}}
    return own + base if isinstance(base, list) and isinstance(own, list) else own


def load_config(code):
    """`code` is a language's folder name or the path of a folder with a forms_config.json."""
    config = json.loads((BASE / code / "forms_config.json").read_text(encoding="utf-8"))
    if config.get("common"):
        config = merged(json.loads((BASE / "forms_common.json").read_text(encoding="utf-8")), config)
    return config


def config_features(config):
    """Every feature a language's config introduces on its own."""
    texts = [features for _, features in config.get("combine_tags", [])]
    texts += [features for *_, features in config.get("surface_features", [])]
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
        self.accents = {(letter, mark) for marks, letters in config.get("strip_accents", []) for mark in marks for letter in letters}
        self.surface_features = [(pos, set(needed.split(";")), re.compile(pattern), features.split(";"))
                                 for pos, needed, pattern, features in config.get("surface_features", [])]
        self.skipped = set(config.get("skip_entry_tags", []))
        self.script = re.compile(config["script"]) if "script" in config else None
        self.unspecified_tags = set(config.get("unspecified_tags", []))
        self.drop -= self.unspecified_tags
        self.unspecified_raw = re.compile(config.get("unspecified_raw", "$^"))
        self.ignore_pattern = re.compile(config.get("ignore_pattern", "$^"))
        self.prefixes = [(prefix, features.split(";")) for prefix, features in
                         sorted(config.get("prefix_features", {}).items(), key=lambda item: -len(item[0]))]
        self.split_on = config.get("split_on", [])
        self.not_forms = set(config.get("not_forms", []))
        self.dropped = Counter()
        self.samples = defaultdict(list)

    def plain(self, text):
        """Without the stress marks a dictionary prints but nobody types; letters such as "ć" or "й" stay."""
        if not self.accents:
            return text
        result = []
        base = ""
        for ch in unicodedata.normalize("NFD", text):
            if not unicodedata.combining(ch):
                base = ch.lower()
            elif (base, ch) in self.accents:
                continue
            result.append(ch)
        return unicodedata.normalize("NFC", "".join(result))

    def reject(self, reason, word, form):
        self.dropped[reason] += 1
        if len(self.samples[reason]) < 6:
            self.samples[reason].append(f"{word}: {form}")

    def surface(self, form, rules):
        """Strips what a table prints around the form (pronoun, article, exclamation mark)."""
        text = form.strip().rstrip("!").rstrip(self.config.get("strip_chars", "")).strip()
        for prefix in rules.get("strip_prefixes", []):
            if text.startswith(prefix + " "):
                text = text[len(prefix) + 1:]
                break
        for old, new in self.config.get("replace", {}).items():
            text = text.replace(old, new)
        return self.plain(text.replace("’", "'"))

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
            if tag in self.ignore or self.ignore_pattern.search(tag):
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
        for having, lacking, add in rules.get("defaults", []) if found else ():
            if all(found & CATEGORIES[c] for c in having) and not any(found & CATEGORIES[c] for c in lacking):
                found = found | set(add)
        for when, remove, add in rules.get("normalise", []):
            if set(when) <= found:
                found = (found - set(remove)) | set(add)
        for category in rules.get("single", ["case", "number", "tense", "mood", "person", "degree", "type"]):
            if category in self.config.get("expand", []):
                continue
            if len(found & CATEGORIES[category]) > 1:
                return None, f"contradicting {category}"
        for required in rules["required"]:
            if all(found & CATEGORIES[category] for category in required):
                return found, None
        return None, "features incomplete"

    def expanded(self, features):
        """"accusative, nominative, singular" is one cell with two functions: one feature set for each."""
        parts = [set(features)]
        for category in self.config.get("expand", []):
            values = features & CATEGORIES[category]
            if len(values) > 1:
                parts = [part - values | {value} for part in parts for value in values]
        return parts

    def inflected_page(self, lemma, code, cells):
        """Some editions repeat the paradigm on the page of every form: "chiens" has the one of "chien"."""
        needed = self.config.get("lemma_must_be", {}).get(code)
        if not needed:
            return False
        surfaces = {surface for surface, bundles in cells.items() for b in bundles if set(needed.split(";")) <= set(b.split(";"))}
        return bool(surfaces) and lemma not in surfaces

    def function_unknown(self, form, code, reason):
        tags = set(form.get("tags", []))
        if tags & self.drop or not tags - self.ignore:
            return False
        return "error-unrecognized-form" in tags or bool(tags & self.unspecified_tags) or \
            any(self.unspecified_raw.search(raw) for raw in form.get("raw_tags", [])) or \
            bool(reason) and bool(tags) and code in self.config.get("unspecified", [])

    def untagged_table(self, entry):
        """
        Some tables arrive as a plain list: "singular", "plural", "nominative", "strýc", "strýcovia", "genitive", ... The function
        is only certain where a case is followed by exactly one word per number.
        """
        texts = [form.get("form", "") for form in entry.get("forms", []) if not form.get("tags")]
        numbers = [t for t in texts if t in ("singular", "plural")]
        table, case = defaultdict(list), None
        for text in texts:
            if TAG_FEATURES.get(text) in CATEGORIES["case"]:
                case = text
            elif case:
                table[case].append(text)
        if not 0 < len(numbers) < 3:
            return []
        return [{"form": word, "tags": [case, number]} for case, words in table.items() if len(words) == len(numbers)
                for number, word in zip(numbers, words)] + \
            [{"form": word, "tags": ["error-unrecognized-form"]} for words in table.values() if len(words) != len(numbers) for word in words]

    def entry(self, entry):
        """Returns (lemma, pos, lexeme features, {surface: {bundle}}) or None."""
        code = self.pos.get(entry.get("pos"))
        if code is None or self.skipped & set(entry.get("tags", [])):
            return None
        rules = self.config["rules"][code]
        lemma = self.surface(entry["word"], {})
        if not is_word(lemma) or self.script and not self.script.search(lemma):
            return None
        cells = defaultdict(set)
        variants = self.untagged_table(entry) if self.config.get("untagged_tables") else []
        for form in entry.get("forms", []):
            for separator in self.split_on:
                if separator in form.get("form", ""):
                    variants += [{**form, "form": part} for part in form["form"].split(separator)]
                    break
            else:
                variants.append(form)
        for form in variants:
            persons = [self.pronouns[p] for p in form.get("pronouns", []) if p in self.pronouns]
            for prefix, features in self.prefixes:
                if form.get("form", "").startswith(prefix):
                    form = {**form, "form": form["form"][len(prefix):]}
                    persons = [features]
                    break
            text = self.surface(form.get("form", ""), rules)
            for person in persons or [()]:
                features, reason = self.features(form, rules, person)
                if is_word(text) and features != {"UNSPEC"} and self.function_unknown(form, code, reason):
                    # A real form whose function the source does not tell. No question for a function ever finds it.
                    features = {"UNSPEC"}
                if features is None:
                    self.reject(f"{code} {reason}", lemma, form.get("form", ""))
                elif not is_word(text) or text in self.not_forms or self.script and not self.script.search(text):
                    self.reject(f"{code} not one word", lemma, form.get("form", ""))
                else:
                    for pos, needed, pattern, more in self.surface_features:
                        if pos == code and needed <= features and pattern.search(text):
                            features = features | set(more)
                    cells[text].update(bundle(part) for part in self.expanded(features))
        if not cells or self.inflected_page(lemma, code, cells):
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
        for pos, source, pattern, replacement, target, *needed in self.config.get("complete", []):
            # An optional sixth value names a function that must exist, so that a plural-only noun gets no singular.
            if pos != code or target in present or needed and not present & set(needed[0].split("|")):
                continue
            for surface in ([lemma] if source == "LEMMA" else [s for s, bundles in cells.items() if source in bundles]):
                if re.search(pattern, surface):
                    cells[re.sub(pattern, replacement, surface, count=1)].add(target)
                    present.add(target)
                    break


def other_variant(entry, variant):
    """
    One source for several standard languages (Croatian, Bosnian, Serbian): whether the entry belongs to another one.
    `variant` is {"own": <region>, "regions": [all regions], "not": [dialects and pronunciations that do not belong here]}.
    """
    marks = set(entry.get("tags", []))
    for part in entry.get("senses", []) + [f for f in entry.get("forms", []) if "canonical" in f.get("tags", [])]:
        marks |= set(part.get("tags", []))
    regions = marks & set(variant["regions"])
    return bool(regions) and variant["own"] not in regions or bool(marks & set(variant["not"]))


def build_cache(raw, cache, lang_code, variant=None):
    """Keeps only this language's entries that carry forms: every later run reads a fraction of the dump."""
    spellings = (f'"lang_code": "{lang_code}"', f'"lang_code":"{lang_code}"')
    kept = 0
    headwords = set()
    partial = cache.with_suffix(".part")
    with gzip.open(partial, "wt", encoding="utf-8", compresslevel=3) as target:
        for line in (line for path in raw for line in gzip.open(path, "rt", encoding="utf-8")):
            if not any(s in line for s in spellings):
                continue
            entry = json.loads(line)
            if variant and other_variant(entry, variant):
                continue
            if entry.get("lang_code") == lang_code and entry.get("word") and "form-of" not in entry.get("tags", []) \
                    and not all({"form-of", "alternative"} & set(sense.get("tags", [])) for sense in entry.get("senses", [{}])):
                headwords.add((entry["word"], entry.get("pos", "")))
            if entry.get("lang_code") != lang_code or not entry.get("forms"):
                continue
            slim = {k: entry[k] for k in ("word", "pos", "pos_title", "tags", "raw_tags", "forms") if k in entry}
            for form in slim["forms"]:
                form.pop("source", None)
            target.write(json.dumps(slim, ensure_ascii=False) + "\n")
            kept += 1
    partial.replace(cache)
    # Every base form the source has, also those without a table (adverbs, particles): what is an ordinary word, what a name.
    cache.with_name("headwords.tsv").write_bytes("".join(f"{word}\t{pos}\n" for word, pos in sorted(headwords)).encode("utf-8"))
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
    config = load_config(code)
    folder = BASE / "dumps" / code
    cache = folder / "entries.jsonl.gz"
    if refresh or not cache.exists() or not cache.with_name("headwords.tsv").exists():
        build_cache([folder / name for name in [config["dump"], *config.get("more_dumps", [])]], cache, config["lang_code"], config.get("variant"))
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
