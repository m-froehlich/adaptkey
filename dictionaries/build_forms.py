# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms, plan `dictionary-word-forms.md`): decides what goes into a language's form layer and in which
# order. Language knowledge comes from `dictionaries/<code>/forms_config.json`.
#
#   python build_forms.py <code>                    dumps/<code>/paradigms.tsv + dict.tsv -> <code>/forms.tsv
#   python build_forms.py <code> --check-compounds  measures the compound rule on compounds the source knows itself
#
# 1. Selection: a lexeme is taken if its lemma is in dict.tsv, or if it explains a dictionary word nothing else explains
#    ("jung" is no dictionary word, but "junge" is).
# 2. Gaps: dictionary words the first source does not explain are looked up in the second one, if
#    dumps/<code>/second_paradigms.tsv exists. A noun unknown to both inherits the paradigm of its last part ("Hauptwert" like
#    "Wert"); such lexemes carry the feature *COMP.
# 3. Variants: where several forms share a function, those the second source confirms come first, then the ones the dictionary
#    shows to be usual; the others get the mark *RARE, the old dative ending the mark *ARCH.
# 4. Ranking: lexemes from common to rare. A lexeme is judged by the forms that are its own; the verb "schönen" shares its
#    infinitive with "schön" and has no other form in the dictionary. Such hardly used homographs get the feature *RARE.

import random
import sys
from collections import Counter, defaultdict

import word_forms
from extract_forms import bundle, load_config

# Below this share of the best variant's frequency a variant counts as hardly used ...
RARE_SHARE = 0.02
# ... provided the best one is frequent enough to say anything.
MIN_EVIDENCE = 20
# From this lemma frequency on, forms that never occur are suspicious.
COMMON_LEMMA = 50


class Dictionary:
    def __init__(self, path):
        self.words = {}
        self.tags = {}
        with open(path, encoding="utf-8") as f:
            for line in f:
                parts = line.rstrip("\n").split("\t")
                if len(parts) > 1:
                    self.words[parts[0]] = int(parts[1])
                    self.tags[parts[0]] = set(parts[2].split(",")) if len(parts) > 2 else set()
        self.lower = {word_forms.lower(word) for word in self.words}

    def frequency(self, word):
        return self.words.get(word, 0)


def without_false_mark(paradigm):
    """A noun is no plural-only word (PLONLY) once a singular is known, from another source or by rule."""
    lemma, pos, features, cells = paradigm
    parts = features.split(";")
    if "PLONLY" in parts and any("SG" in b.split(";") for bundles in cells.values() for b in bundles):
        features = ";".join(part for part in parts if part != "PLONLY")
    return lemma, pos, features, cells


def select(paradigms, dictionary, config):
    """Returns the paradigms to ship, see step 1 above."""
    chosen = [p for p in paradigms if word_forms.lower(p[0]) in dictionary.lower]
    explained = {word_forms.lower(surface) for p in chosen for surface in p[3]}
    tags = config.get("dictionary_tags", {})
    for p in paradigms:
        if word_forms.lower(p[0]) in dictionary.lower:
            continue
        lemma, pos, features, cells = p
        new = [s for s in cells if s in dictionary.words and word_forms.lower(s) not in explained
               and dictionary.tags[s] & set(tags.get(pos, ()))]
        if new and not set(features.split(";")) & set(config.get("names", [])):
            chosen.append(p)
    return chosen


def fill_gaps(paradigms, second, dictionary, config):
    """What the first source does not explain is taken from the second one - for lemmas the first one does not have at all."""
    present = {p[:2] for p in paradigms}
    explained = {word_forms.lower(surface) for p in paradigms for surface in p[3]}
    tags = config.get("dictionary_tags", {})
    return [p for p in second if p[:2] not in present and any(
        s in dictionary.words and word_forms.lower(s) not in explained and dictionary.tags[s] & set(tags.get(p[1], ())) for s in p[3])]


class Compounds:
    """Step 2: finds the last part of a compound and hands its paradigm on."""

    def __init__(self, paradigms, dictionary, rules):
        self.rules = rules
        self.dictionary = dictionary
        self.heads = defaultdict(list)
        # Only German writes its nouns with a capital.
        self.small = rules.get("small", False)
        for lemma, pos, features, cells in paradigms:
            if pos == rules["pos"] and lemma[0].isupper() != self.small:
                for surface in cells:
                    self.heads[word_forms.lower(surface)].append((lemma, features, cells))

    def first_part_known(self, part):
        for joint in self.rules["joints"]:
            if part.endswith(joint):
                base = part[:len(part) - len(joint)]
                if len(base) >= self.rules["min_first"] and base in self.dictionary.lower:
                    return True
        return False

    def split(self, word):
        """Returns (first part, head lemma, features, cells) with the longest possible head, or None."""
        key = word_forms.lower(word)
        for at in range(self.rules["min_first"], len(key) - self.rules["min_head"] + 1):
            candidates = self.heads.get(key[at:])
            if not candidates or not self.first_part_known(key[:at].rstrip("-")):
                continue
            usable = [c for c in candidates if len(c[0]) >= self.rules["min_head"]
                      and self.dictionary.frequency(c[0]) >= self.dictionary.frequency(word)]
            if usable:
                # "Niederschlagssummen" is a plural of "Summe", not a noun with "Summen" at its end.
                head = max(usable, key=lambda c: self.dictionary.frequency(c[0]) * (3 if word_forms.lower(c[0]) == key[at:] else 1))
                return word[:at], *head
        return None

    def paradigm(self, word):
        found = self.split(word)
        if not found:
            return None
        first, lemma, features, cells = found
        hyphen = first.endswith("-")

        def join(surface):
            return first + (surface if hyphen or self.small else word_forms.lower(surface[0]) + surface[1:])

        return (join(lemma), self.rules["pos"], bundle(set(filter(None, features.split(";"))) | {"*COMP"}),
                {join(surface): bundles for surface, bundles in cells.items()})


def add_compounds(paradigms, dictionary, config):
    if "compounds" not in config:
        return []
    explained = {word_forms.lower(surface) for p in paradigms for surface in p[3]}
    compounds = Compounds(paradigms, dictionary, config["compounds"])
    added = {}
    small = config["compounds"].get("small", False)
    for word, tags in dictionary.tags.items():
        if ("NOUN" in tags or small and tags == {"OTHER"}) and "PROPER_NOUN" not in tags and word_forms.lower(word) not in explained and word[0].isupper() != small:
            paradigm = compounds.paradigm(word)
            # "Wissenschafts" is a fragment of a word that is well known, not a genitive of "Wissen" + "Schaft".
            if paradigm and word_forms.lower(paradigm[0]) not in explained:
                added.setdefault(paradigm[0], paradigm)
    return list(added.values())


def confirmations(second):
    """{(lemma, part of speech): {bundle: surfaces}} of the second source."""
    result = defaultdict(lambda: defaultdict(set))
    for lemma, pos, _, cells in second:
        for surface, bundles in cells.items():
            for b in bundles:
                result[lemma, pos][b].add(surface)
    return result


def order_variants(paradigm, dictionary, config, confirmed=None):
    """
    Step 3. Returns the paradigm with its cells in order and the marks added. Functions the config lists in "several_forms" have several forms
    side by side that mean different things (the Turkic converbs "gelip, gelince, gelerek"), none of them a rare variant of the other. `confirmed` is what the second source says about
    this lemma: where it knows a function, a form it does not list for it is no usual one, whatever its frequency says
    ("schon" is frequent, but not as a form of "schonen").
    """
    confirmed = confirmed or {}
    lemma, pos, features, cells = paradigm
    marks = defaultdict(dict)
    for mark_pos, function, ending in config.get("archaic_endings", []):
        if mark_pos == pos:
            for surface, bundles in cells.items():
                if function in bundles and surface.endswith(ending) and \
                        function in cells.get(surface[:-len(ending)], ()):
                    marks[surface][function] = "*ARCH"
    # Which features tell apart what a frequent surface may be frequent for.
    telling = {"ADJ": ("POS", "CMPR", "SPRL"), "NUM": ("NOM", "GEN", "DAT", "ACC")}.get(pos, ("SG", "PL"))
    by_function = defaultdict(list)
    kinds = defaultdict(set)
    several = set(config.get("several_forms", []))
    for surface, bundles in cells.items():
        for b in bundles:
            if several & set(b.split(";")):
                continue
            by_function[b].append(surface)
            kinds[surface].add(tuple(f for f in b.split(";") if f in telling))

    def doubtful(surface):
        # The frequency of "Staat" says nothing about a plural "Staat", that of "kranker" nothing about a comparative.
        return len(kinds[surface]) > 1 and (surface == lemma or pos == "ADJ")

    def refuted(surface):
        known = [b for b in cells[surface] if confirmed.get(b)]
        return bool(known) and not any(surface in confirmed[b] for b in known)

    def evidence(surface):
        if refuted(surface):
            return -2
        rivals = {s for b in cells[surface] for s in by_function.get(b, ())} - {surface}
        if doubtful(surface) and any(len(kinds[s]) == 1 for s in rivals):
            return -1
        return dictionary.frequency(surface)

    group = {surface: surface for surface in cells}
    for function, surfaces in by_function.items():
        best = max(map(evidence, surfaces))
        if len(surfaces) > 1:
            first = min(group[s] for s in surfaces)
            for old in {group[s] for s in surfaces}:
                for s in group:
                    if group[s] == old:
                        group[s] = first
            for surface in surfaces:
                if best >= MIN_EVIDENCE and evidence(surface) < RARE_SHARE * best or \
                        best > -2 and confirmed.get(function) and surface not in confirmed[function]:
                    marks[surface].setdefault(function, "*RARE")
    if pos in config.get("rare_if_unattested", []) and dictionary.frequency(lemma) >= COMMON_LEMMA and \
            not any(dictionary.frequency(s) for s in cells if s != lemma):
        for surface, bundles in cells.items():
            if surface != lemma:
                marks[surface].update(dict.fromkeys(bundles, "*RARE"))
    ordered = sorted(cells, key=lambda s: (group[s], -evidence(s), s))
    return lemma, pos, features, {
        s: [bundle(set(b.split(";")) | {marks[s][b]}) if b in marks[s] else b for b in cells[s]] for s in ordered}


def unconfirmed_genders(paradigms, second):
    """
    Indexes of nouns whose gender the second source does not list, while it lists that of a homograph: "die Rolle" is common,
    "der Rolle" (a wine) is not.
    """
    genders = defaultdict(set)
    for lemma, pos, gender, _ in second:
        if gender:
            genders[lemma, pos].add(gender)
    confirmed = {p[:2] for p in paradigms if genders[p[:2]] & set(p[2].split(";"))}
    return {i for i, p in enumerate(paradigms)
            if p[:2] in confirmed and not genders[p[:2]] & set(p[2].split(";"))}


def rank(paradigms, dictionary, config, second=()):
    """Step 4."""
    unconfirmed = unconfirmed_genders(paradigms, second)
    names = set(config.get("names", []))
    # A surname never disputes a form with a common word: "Tage" speaks for "Tag" although somebody is called so.
    owners = Counter(surface for _, _, features, cells in paradigms if not names & set(features.split(";"))
                     for surface in cells)

    def own_forms(paradigm):
        lemma, _, features, cells = paradigm
        limit = 0 if names & set(features.split(";")) else 1
        return [s for s in cells if owners[s] <= limit and s != lemma]

    own_evidence = []
    for paradigm in paradigms:
        own = [dictionary.frequency(s) for s in own_forms(paradigm)]
        own_evidence.append((sum(own), max(own, default=0)))
    rival = defaultdict(int)
    for (_, _, _, cells), (total, _) in zip(paradigms, own_evidence):
        for surface in cells:
            rival[surface] = max(rival[surface], total)
    judged = []
    weight = defaultdict(int)
    for i, (paradigm, (total, highest)) in enumerate(zip(paradigms, own_evidence)):
        lemma, pos, features, cells = paradigm
        feature_set = set(filter(None, features.split(";")))
        is_name = bool(feature_set & names)
        # "Pole" shares all of its forms with others, so its frequency cannot be told and it is not called rare.
        has_own = bool(own_forms(paradigm))
        if i in unconfirmed or has_own and rival[lemma] >= MIN_EVIDENCE and total < RARE_SHARE * rival[lemma]:
            feature_set.add("*RARE")
        disputed = has_own and owners[lemma] > (0 if is_name else 1)
        judged.append((feature_set, is_name))
        weight[lemma] = max(weight[lemma], 0 if disputed else dictionary.frequency(lemma), highest)
    # Homographs of one lemma stand together; among them the evidence of their own forms decides, then the source's order.
    ranked = []
    for i, ((lemma, pos, _, cells), (total, _), (feature_set, is_name)) in enumerate(zip(paradigms, own_evidence, judged)):
        ranked.append(((-weight[lemma], is_name, "*RARE" in feature_set, -total, i), (lemma, pos, bundle(feature_set), cells)))
    return [paradigm for _, paradigm in sorted(ranked, key=lambda x: x[0])]


def verify(source, path):
    """The round trip: what the file gives back must be exactly what went in, in the same order."""
    loaded = word_forms.read(path)
    expected = [(lemma, pos, features, [(s, frozenset(b)) for s, b in cells.items() if s != lemma or b])
                for lemma, pos, features, cells in source]
    for wanted, lexeme in zip(expected, loaded.lexemes, strict=True):
        got = (loaded.lemma(lexeme), lexeme[2], lexeme[3],
               [(s, frozenset(b)) for s, b in loaded.cells(lexeme).items()])
        if (*wanted[:3], sorted(wanted[3], key=lambda x: x[0] != wanted[0])) != got:
            path.unlink()
            sys.exit(f"round trip FAILED:\n{wanted}\n{got}")
    return loaded


def check_compounds(paradigms, dictionary, config):
    """Hides compounds the source knows, lets the rule rebuild them and compares gender and forms."""
    rules = config["compounds"]
    known = {lemma: (features, cells) for lemma, pos, features, cells in reversed(paradigms) if pos == rules["pos"]}
    lemmas = [w for w in known if len(w) >= 10 and dictionary.frequency(w)]
    random.seed(1)
    result = Counter()
    samples = defaultdict(list)
    rule = Compounds(paradigms, dictionary, rules)
    for lemma in random.sample(lemmas, min(4000, len(lemmas))):
        hidden = word_forms.lower(lemma)
        kept = rule.heads.pop(hidden, None)
        built = rule.paradigm(lemma)
        if kept:
            rule.heads[hidden] = kept
        features, cells = known[lemma]
        if not built:
            verdict = "not split"
        elif built[0] != lemma:
            verdict = "wrong lemma"
        elif set(built[2].split(";")) - {"*COMP", ""} != set(features.split(";")) - {""}:
            verdict = "other gender"
        else:
            functions = defaultdict(set)
            for surface, bundles in cells.items():
                for b in bundles:
                    functions[b].add(surface)
            # Only the first form counts, as for a caller; how the head orders its variants decides it.
            head = order_variants(rule.split(lemma)[1:2] + (rules["pos"], "") + rule.split(lemma)[3:], dictionary, config)
            first = {}
            for surface, bundles in head[3].items():
                for b in bundles:
                    first.setdefault(b, surface)
            prefix = len(lemma) - len(head[0])
            wrong = [b for b, s in first.items() if b in functions and lemma[:prefix] + word_forms.lower(s)
                     not in {lemma[:prefix] + word_forms.lower(f[prefix:]) for f in functions[b]}]
            verdict = "other forms" if wrong else "right"
        result[verdict] += 1
        if verdict != "right" and len(samples[verdict]) < 12:
            samples[verdict].append(lemma)
    print(dict(result))
    for verdict, words in samples.items():
        print(f"  {verdict}: {' '.join(words)}")


def main(code, compounds_only):
    config = load_config(code)
    dictionary = Dictionary(word_forms.dictionary_path(code))
    paradigms = list(word_forms.read_paradigms(word_forms.BASE / "dumps" / code / "paradigms.tsv"))
    # Words no source has ("Webhook"), written by hand.
    extra = word_forms.BASE / code / "extra_paradigms.tsv"
    if extra.exists():
        added = list(word_forms.read_paradigms(extra))
        # Determiners written by hand replace what the source says about these words as determiners: its tables mix articles up.
        by_hand = {word_forms.lower(surface) for p in added if p[1] == "DET" for surface in p[3]}
        paradigms = [p for p in paradigms if p[1] != "DET" or word_forms.lower(p[0]) not in by_hand] + added
    paradigms = [without_false_mark(p) for p in paradigms]
    chosen = select(paradigms, dictionary, config)
    if compounds_only:
        check_compounds(chosen, dictionary, config)
        return
    second_path = word_forms.BASE / "dumps" / code / "second_paradigms.tsv"
    second = list(word_forms.read_paradigms(second_path)) if second_path.exists() else []
    if not second:
        print("no second source: variants are ordered by frequency only")
    filled = fill_gaps(chosen, second, dictionary, config)
    chosen += filled
    selected = len(chosen)
    chosen += add_compounds(chosen, dictionary, config)
    # Ranking first: it reads the unmarked frequencies; the marks of the variants do not change it.
    confirmed = confirmations(second)
    ordered = [order_variants(p, dictionary, config, confirmed.get(p[:2])) for p in rank(chosen, dictionary, config, second)]
    forms = word_forms.Forms()
    for paradigm in ordered:
        forms.add(*paradigm)
    target = (word_forms.dictionary_path(code)).with_name("forms.tsv")
    forms.write(target)
    loaded = verify(ordered, target)
    explained = sum(1 for word in dictionary.words if loaded.lexemes_of(word))
    print(f"{target.name}: {len(loaded.lexemes)} lexemes ({len(filled)} from the second source, {len(chosen) - selected} compounds), "
          f"{len(loaded.patterns)} patterns, {len(loaded.bundles)} bundle sets, {target.stat().st_size / 1e6:.2f} MB; "
          f"explains {explained} of {len(dictionary.words)} dictionary words; round trip OK")


if __name__ == "__main__":
    arguments = [a for a in sys.argv[1:] if not a.startswith("--")]
    if len(arguments) != 1 or set(sys.argv[1:]) - set(arguments) - {"--check-compounds"}:
        sys.exit("usage: python build_forms.py <code> [--check-compounds]")
    main(arguments[0], "--check-compounds" in sys.argv)
