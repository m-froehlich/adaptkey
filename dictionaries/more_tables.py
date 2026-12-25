# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): second helping for more_sources.py - tables of single languages the generic reader cannot read, and
# inflection that follows from known forms (Turkish, Azerbaijani, Uzbek, Hungarian, Romanian, Russian, Danish, Norwegian, Swedish).
# A reader yields (base form, part of speech, features, {form: {function}}), a "grow" function returns the forms to add.

import gzip
import json
import re
from collections import defaultdict

import word_forms
from extract_forms import CATEGORIES, TAG_FEATURES, bundle, is_word

DUMPS = word_forms.BASE / "dumps"


def lines(path):
    with gzip.open(path, "rt", encoding="utf-8") as file:
        yield from (line.rstrip("\n") for line in file)


def joined(features):
    return bundle({f for part in features for f in part.split(";") if f})


def entries(path, pos):
    for line in lines(path):
        entry = json.loads(line)
        if entry["pos"] in pos and is_word(entry["word"]):
            yield entry


# ---------------------------------------------------------------------------------------- "my house" as one word: PSS1 to PSS3P

PERSONS = {"first-person": "1", "second-person": "2", "third-person": "3"}


def possessed(code, wanted):
    """Turkish, Azerbaijani, Uzbek and Hungarian nouns with the ending of the owner: the tags name case, owner and number."""
    path = DUMPS / code / ("en/entries.jsonl.gz" if code == "tr" else "entries.jsonl.gz")
    for entry in entries(path, {"noun"}):
        cells = defaultdict(set)
        for form in entry["forms"]:
            tags = set(form.get("tags", []))
            word = form["form"]
            person = next((p for tag, p in PERSONS.items() if tag in tags), "3" if code == "uz" else "")
            if "possessive" not in tags or not person or not is_word(word) or "error-unrecognized-form" in tags:
                continue
            case = next((TAG_FEATURES[t] for t in tags if TAG_FEATURES.get(t) in CATEGORIES["case"]), "NOM")
            if code == "uz":
                # Its tags leave out the number of the owner; "-miz" and "-ngiz" show it.
                owner = "P" if re.search("i?m?iz|ngiz", word[len(entry["word"]):]) else ""
                number = "PL" if "lar" in word[len(entry["word"]):] else "SG"
            else:
                owner = "P" if "plural" in tags else ""
                number = "PL" if "possessed-many" in tags else "SG"
            cells[word].add(joined([case, number, f"PSS{person}{owner}"]))
        if cells:
            cells.setdefault(entry["word"], {"NOM;SG"})
            yield entry["word"], "N", set(), cells


# ---------------------------------------------------------------------------------------------------------------- Turkish verbs

BACK, ROUND = "aıou", "oöuü"
SOFT = {"t": "d"}


def last_vowel(word):
    return next((ch for ch in reversed(word) if ch in "aeıioöuü"), "e")


def harmony(stem, pattern):
    """Adds an ending: A stands for a or e, I for ı, i, u or ü, D for d or t."""
    result = stem
    for ch in pattern:
        vowel = last_vowel(result)
        if ch == "A":
            ch = "a" if vowel in BACK else "e"
        elif ch == "I":
            ch = ("u" if vowel in BACK else "ü") if vowel in ROUND else ("ı" if vowel in BACK else "i")
        elif ch == "D":
            ch = "t" if result[-1] in "çfhkpsşt" else "d"
        result += ch
    return result


ABLE_PERSONS = [("Im", "1;SG"), ("sIn", "2;SG"), ("", "3;SG"), ("Iz", "1;PL"), ("sInIz", "2;PL"), ("lAr", "3;PL")]
PAST_PERSONS = [("m", "1;SG"), ("n", "2;SG"), ("", "3;SG"), ("k", "1;PL"), ("nIz", "2;PL"), ("lAr", "3;PL")]


def turkish_verb(infinitive, aorist):
    """
    The simple tenses, their past ("geliyordu") and the common participles of a Turkish verb. Two facts are needed: the infinitive and
    the aorist, which shows a softened stem ("gitmek, gider") and its own vowel ("alır, yapar").
    """
    cells = defaultdict(set)
    stem = infinitive[:-3]
    vowel_end = stem[-1] in "aeıioöuü"
    # Before a vowel: "git" becomes "gid", "ye" becomes "yi" ("yiyor, yiyecek").
    soft = stem[:-1] + SOFT.get(stem[-1], stem[-1]) if aorist.startswith(stem[:-1] + SOFT.get(stem[-1], "-")) else stem
    glide = ("yi" if stem == "ye" else "di" if stem == "de" else stem) + "y" if vowel_end else soft

    def add(word, tense, persons, negative=False):
        for ending, person in persons:
            if ending == "Im" and word[-1] == "k":
                form = harmony(word[:-1] + "ğ", ending)
            elif ending == "Iz" and word[-1] == "k":
                form = harmony(word[:-1] + "ğ", ending)
            else:
                form = harmony(word, ending)
            cells[form].add(joined([tense, person, "NEG" if negative else ""]))

    def tense(word, name, negative=False, past="DI"):
        add(word, name, ABLE_PERSONS, negative)
        add(harmony(word, past), name + ";PST", [p for p in PAST_PERSONS if p[1] != "3;PL"], negative)
        cells[harmony(harmony(word, "lAr"), "DI")].add(joined([name, "PST;3;PL", "NEG" if negative else ""]))

    cells[infinitive].add("NFIN")
    tense(aorist, "IND;AOR")
    no = harmony(stem, "mA")
    cells[harmony(stem, "mAm")].add("NEG;IND;AOR;1;SG")
    cells[harmony(stem, "mAyIz")].add("NEG;IND;AOR;1;PL")
    add(no + "z", "IND;AOR", [p for p in ABLE_PERSONS if p[1][0] != "1"], True)
    add(harmony(no + "z", "DI"), "IND;AOR;PST", [p for p in PAST_PERSONS if p[1] != "3;PL"], True)
    going = harmony(stem[:-1] if stem[-1] in "ae" else soft if not vowel_end else stem, "" if stem[-1] in "ıiuü" else "I") if stem not in ("ye", "de") else stem[0] + "i"
    tense(going + "yor", "IND;PRS")
    tense(harmony(stem + "m", "I") + "yor", "IND;PRS", True)
    tense(harmony(glide, "AcAk"), "IND;FUT")
    tense(harmony(no, "yAcAk"), "IND;FUT", True)
    for base, negative in ((stem, False), (no, True)):
        add(harmony(base, "DI"), "IND;PST", PAST_PERSONS, negative)
        tense(harmony(base, "mIş"), "EVID;IND;PST", negative)
        add(harmony(base, "sA"), "COND", PAST_PERSONS, negative)
        add(harmony(base, "sAydI"), "COND;PST", [p for p in PAST_PERSONS if p[1] != "3;PL"], negative)
        must = harmony(base, "mAlI")
        add(must, "NEC", [("yIm", "1;SG"), ("sIn", "2;SG"), ("", "3;SG"), ("yIz", "1;PL"), ("sInIz", "2;PL"), ("lAr", "3;PL")], negative)
        mark = "NEG" if negative else ""
        cells[base].add(joined(["IMP;2;SG", mark]))
        cells[harmony(base, "sIn")].add(joined(["IMP;3;SG", mark]))
        cells[harmony(base, "sInlAr")].add(joined(["IMP;3;PL", mark]))
        link = harmony(no, "y") if negative else glide
        for ending, name in (("In", "IMP;2;PL"), ("InIz", "IMP;2;PL"), ("AyIm", "OPT;1;SG"), ("AlIm", "OPT;1;PL"), ("An", "PTCP;PRS;ACT"),
                             ("Ip", "CONV"), ("ArAk", "CONV"), ("IncA", "CONV")):
            cells[harmony(link, ending)].add(joined([name, mark]))
        # "geldiği" (that he came), "geleceği" (that he will come), also as an object and at a time.
        for word, name in ((harmony(base, "DIk"), "PTCP;PST"), (harmony(link, "AcAk"), "PTCP;FUT")):
            for ending, person in (("Im", "PSS1"), ("In", "PSS2"), ("I", "PSS3"), ("ImIz", "PSS1P"), ("InIz", "PSS2P")):
                owned = harmony(word[:-1] + "ğ", ending)
                cells[owned].add(joined([name, person, mark]))
                for case, tail in (("ACC", "I"), ("DAT", "A"), ("LOC", "DA"), ("ABL", "DAn"), ("GEN", "In")):
                    cells[harmony(owned + ("n" if person == "PSS3" else ""), tail)].add(joined([name, person, case, mark]))
    cells[harmony(no, "dAn")].add("CONV;NEG")
    return cells


def turkish_verbs(code, wanted):
    known = {}
    for path in (DUMPS / code / "en/entries.jsonl.gz", DUMPS / code / "entries.jsonl.gz"):
        for entry in entries(path, {"verb"}):
            for form in entry["forms"]:
                if set(form.get("tags", [])) == {"present", "singular", "third-person"} and is_word(form["form"]) and form["form"][-1] == "r":
                    known.setdefault(entry["word"], form["form"])
                    break
    for infinitive, aorist in sorted(known.items()):
        if infinitive.endswith(("mak", "mek")) and len(infinitive) > 4 and infinitive == infinitive.lower():
            yield infinitive, "V", set(), turkish_verb(infinitive, aorist)


# ------------------------------------------------------------------------------------------------------------- Hungarian verbs

HUNGARIAN = ["IND;PRS", "IND;PST", None, None, "COND;PRS", "IMP"]
SIX = ("1;SG", "2;SG", "3;SG", "1;PL", "2;PL", "3;PL")


def hungarian_verbs(code, wanted):
    """
    The table's column heads are off by one, its order is not: six persons with an indefinite object, six with a definite one, tense
    after tense. A polite form repeats its neighbour; "mondotok or / mondtok" are two forms of one cell. The two archaic tenses are left out.
    """
    for entry in entries(DUMPS / code / "entries.jsonl.gz", {"verb"}):
        groups, words, definite, after_or = [], [], None, False
        for form in entry["forms"]:
            tags = set(form.get("tags", []))
            text = form["form"].strip()
            if "error-unrecognized-form" not in tags or len({"definite", "indefinite"} & tags) != 1:
                continue
            more = text.endswith(" or")
            text = text.removesuffix(" or")
            if not is_word(text):
                continue
            now = "definite" in tags
            if now != definite:
                groups.append((now, []))
                definite, after_or = now, False
            words = groups[-1][1]
            if after_or and text not in words[-1]:
                words[-1].append(text)
            elif not words or text not in words[-1]:
                words.append([text])
            after_or = more
        if groups and not any(side for side, _ in groups):
            # An intransitive verb has no second half.
            words = groups[0][1]
            groups = [pair for i in range(0, len(words) - 5, 6) for pair in ((False, words[i:i + 6]), (True, []))]
        tenses = [(first[1], second[1]) for first, second in zip(groups, groups[1:]) if not first[0] and second[0]]
        cells = defaultdict(set)
        for tense, pair in zip(HUNGARIAN, tenses):
            for side, group in zip(("", "DEF"), pair):
                if tense and len(group) == 6:
                    for person, texts in zip(SIX, group):
                        for text in texts:
                            cells[text].add(joined([tense, person, side]))
        if len(cells) > 8:
            yield entry["word"], "V", set(), cells


# Behind "its": "háza" (its house), "házában" (in its house). The first ending goes with back vowels, the second with front ones.
OWNED = {"ACC": ("t", "t"), "DAT": ("nak", "nek"), "INS": ("val", "vel"), "CAUF": ("ért", "ért"), "INE": ("ban", "ben"), "SUPE": ("n", "n"),
         "ADE": ("nál", "nél"), "ILL": ("ba", "be"), "SUBL": ("ra", "re"), "ALL": ("hoz", "hez"), "ELA": ("ból", "ből"), "DEL": ("ról", "ről"),
         "ABL": ("tól", "től"), "TER": ("ig", "ig")}


def grow_hungarian(lemma, pos, features, cells, wanted=()):
    """The cases of the possessed form of the third person; the tables stop at the nominative."""
    grown = defaultdict(set)
    if pos != "N":
        return grown
    functions = {b: s for s, bundles in cells.items() for b in bundles}
    inside, towards = functions.get("INE;SG", ""), functions.get("ALL;SG", "")
    if not inside.endswith(("ban", "ben")):
        return grown
    side = 0 if inside.endswith("ban") else 1
    for surface, bundles in cells.items():
        for b in bundles & {"NOM;SG;PSS3", "NOM;PL;PSS3"}:
            stem = surface[:-1] + {"a": "á", "e": "é"}.get(surface[-1], surface[-1])
            for case, endings in OWNED.items():
                ending = "höz" if case == "ALL" and towards.endswith("höz") else endings[side]
                grown[stem + ending].add(joined([b.replace("NOM", case)]))
    return grown


# -------------------------------------------------------------------------------------------------------------------- Romanian

def romanian_adjectives(code, wanted):
    """The table does not name its cases: the first form of a gender and number is nominative and accusative, the second genitive and dative."""
    for entry in entries(DUMPS / code / "entries.jsonl.gz", {"adj"}):
        cells, seen = defaultdict(set), set()
        for form in entry["forms"]:
            tags = set(form.get("tags", []))
            if "error-unrecognized-form" not in tags or not is_word(form["form"]) or not {"definite", "indefinite"} & tags:
                continue
            state = "DEF" if "definite" in tags else "INDF"
            number = "SG" if "singular" in tags else "PL"
            for gender in ("masculine", "feminine", "neuter"):
                if gender in tags:
                    second = (state, number, gender) in seen
                    seen.add((state, number, gender))
                    for case in ("GEN", "DAT") if second else ("NOM", "ACC"):
                        cells[form["form"]].add(joined(["POS", state, number, TAG_FEATURES[gender], case]))
        if cells:
            # An indefinite genitive is printed only where it differs: "mari" for the feminine.
            for surface in list(cells):
                for b in list(cells[surface]):
                    if "INDF" in b and "NOM" in b and (state := set(b.split(";"))) and not ({"FEM", "SG"} <= state):
                        cells[surface] |= {joined([";".join(state - {"NOM"}), case]) for case in ("GEN", "DAT")}
            yield entry["word"], "ADJ", set(), cells


def romanian_noun(lemma, plural):
    """The declension of a Romanian noun from its singular and plural: "punct, puncte", "casă, case", "munte, munți"."""
    cells = defaultdict(set)

    def add(word, state, number, cases):
        for case in cases.split():
            cells[word].add(joined([state, number, case]))

    feminine = lemma[-1] in "ăa" or lemma.endswith(("ie", "tate", "ere", "are", "ire", "iune", "oare", "ime")) and plural.endswith("i")
    if lemma[-1] not in "ăe" and not (lemma[-1].isalpha() and lemma[-1] not in "aeiouăâî"):
        return {}
    add(lemma, "INDF", "SG", "NOM ACC" if feminine else "NOM ACC GEN DAT")
    add(plural, "INDF", "PL", "NOM ACC GEN DAT")
    if feminine:
        add(plural, "INDF", "SG", "GEN DAT")
        add(lemma[:-1] + "a" if lemma[-1] == "ă" else lemma[:-1] + "a" if lemma.endswith("ie") else lemma + "a", "DEF", "SG", "NOM ACC")
        add(lemma[:-1] + "ei" if lemma.endswith("ie") else plural + "i", "DEF", "SG", "GEN DAT")
    elif lemma[-1] == "e":
        add(lemma + "le", "DEF", "SG", "NOM ACC")
        add(lemma + "lui", "DEF", "SG", "GEN DAT")
    else:
        add(lemma + "ul", "DEF", "SG", "NOM ACC")
        add(lemma + "ului", "DEF", "SG", "GEN DAT")
    add(plural + ("le" if feminine or plural.endswith(("e", "uri")) else "i"), "DEF", "PL", "NOM ACC")
    add(plural + "lor", "DEF", "PL", "GEN DAT")
    return cells


def grow_romanian(lemma, pos, features, cells, wanted=()):
    if pos != "N":
        return {}
    plurals = [s for s, bundles in cells.items() if "PL" in bundles or "INDF;NOM;PL" in bundles]
    if len(cells) < 6 and len(plurals) == 1 and lemma == lemma.lower():
        return romanian_noun(lemma, plurals[0])
    grown = {}
    for surface, bundles in cells.items():
        # A word without a plural: its table does not say "singular".
        bare = {b for b in bundles if b.split(";")[0] in ("DEF", "INDF") and not {"SG", "PL"} & set(b.split(";"))}
        if bare:
            grown[surface] = {joined([b, "SG"]) for b in bare}
    return grown


# --------------------------------------------------------------------------------------------------------------------- Russian

HARD = ("ый", "ого", "ому", "ым", "ом", "ая", "ой", "ую", "ое", "ые", "ых", "ыми")
SOFT_ENDINGS = ("ий", "его", "ему", "им", "ем", "ая", "ей", "ую", "ее", "ие", "их", "ими")
DECLINED = ("NOM;MASC;SG|ACC;MASC;INAN;SG", "GEN;MASC;SG|GEN;NEUT;SG|ACC;MASC;ANIM;SG", "DAT;MASC;SG|DAT;NEUT;SG", "INS;MASC;SG|INS;NEUT;SG|DAT;PL",
            "PREP;MASC;SG|PREP;NEUT;SG", "NOM;FEM;SG", "GEN;FEM;SG|DAT;FEM;SG|INS;FEM;SG|PREP;FEM;SG", "ACC;FEM;SG", "NOM;NEUT;SG|ACC;NEUT;SG",
            "NOM;PL|ACC;INAN;PL", "GEN;PL|PREP;PL|ACC;ANIM;PL", "INS;PL")


def grow_russian(lemma, pos, features, cells, wanted=()):
    """Declines the participles of a verb and gives the passive one its short forms: "назначенный, назначен, назначена"."""
    grown = defaultdict(set)
    if pos != "V" or not lemma.endswith(("ть", "ти", "чь", "ться", "тись", "чься")):
        return grown
    for surface, bundles in cells.items():
        for b in bundles:
            parts = set(b.split(";"))
            reflexive = "ся" if surface.endswith("ся") else ""
            word = surface.removesuffix("ся") if reflexive else surface
            if "PTCP" not in parts or parts & {"CONV", "NOM"} or "*" in b or not word.endswith(("ый", "ий")):
                continue
            for ending, functions in zip(HARD if word.endswith("ый") else SOFT_ENDINGS, DECLINED):
                grown[word[:-2] + ending + reflexive].update(joined([b, function]) for function in functions.split("|"))
            if {"PASS", "PST"} <= parts:
                short = word[:-3] if word.endswith("нный") else word[:-2]
                for ending, function in (("", "MASC;SG"), ("а", "FEM;SG"), ("о", "NEUT;SG"), ("ы", "PL")):
                    grown[(short if not ending else short.replace("ё", "е") if short.endswith("ён") else short) + ending].add(joined([b, "SHORT", function]))
    return grown


# ----------------------------------------------------------------------------------------------- Danish, Norwegian, Swedish

def grow_scandinavian(code):
    def grow(lemma, pos, features, cells, wanted=()):
        grown = defaultdict(set)
        if pos == "ADJ":
            if not any("POS" in b for b in cells.get(lemma, ())):
                grown[lemma].add("POS;INDF;SG")
            for surface, bundles in cells.items():
                for b in bundles:
                    if b in ("POS;NEUT", "POS;NEUT;SG"):
                        grown[surface].add("POS;INDF;NEUT;SG")
            if len(cells) < 2 and code != "sv" and lemma.endswith(("ig", "sk", "lig", "som")):
                grown[lemma + "e"].update({"POS;DEF;SG", "POS;PL"})
        elif pos == "N":
            if not any("SG" in b for bundles in cells.values() for b in bundles) or lemma not in cells:
                grown[lemma].add("INDF;SG")
            if code == "nb":
                for surface, bundles in {**cells, **grown}.items():
                    if surface[-1] not in "sxz" and any("SG" in b or "PL" in b for b in bundles):
                        grown[surface + "s"] |= {joined([b, "GEN"]) for b in bundles if not {"GEN", "UNSPEC"} & set(b.split(";"))}
        elif pos == "V":
            for surface, bundles in cells.items():
                if "PTCP;PST" in bundles and code == "nb" and surface.endswith(("et", "dd", "t")):
                    grown[surface].add("NEUT;PTCP;PST;SG")
        return grown
    return grow


def swedish_adjectives(code, wanted):
    """The common gender and the definite form arrive without their gender or number, everything else is fine."""
    for entry in entries(DUMPS / code / "entries.jsonl.gz", {"adj"}):
        cells = defaultdict(set)
        for form in entry["forms"]:
            tags = set(form.get("tags", []))
            if "error-unrecognized-form" not in tags or not is_word(form["form"]):
                continue
            degree = next((TAG_FEATURES[t] for t in ("positive", "comparative", "superlative") if t in tags), None)
            if degree and "indefinite" in tags:
                cells[form["form"]].add(joined([degree, "INDF;COM;SG"]))
            elif degree and "definite" in tags:
                cells[form["form"]].update({joined([degree, "DEF;SG"]), joined([degree, "DEF;PL"])})
        if cells:
            yield entry["word"], "ADJ", set(), cells
