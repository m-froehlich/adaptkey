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
from functools import lru_cache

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


def by_ending(table):
    """
    Endings depend on the last two syllables only: the table is computed once for "-abul-" and serves every longer word that ends so. The
    first argument is the word, a second one a form of it with the same beginning.
    """
    known = lru_cache(maxsize=None)(table)

    def quick(word, *others):
        vowels = [i for i, ch in enumerate(word) if ch in "aeıioöuüə"]
        # The infinitive's own vowel is the last one.
        at = vowels[-3] if len(vowels) > 3 else 0
        start = word[:at]
        if not all(other.startswith(start) for other in others):
            start, at = "", 0
        return {start + surface: set(functions) for surface, functions in known(word[at:], *(other[at:] for other in others)).items()}
    return quick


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


@by_ending
def turkish_verb(infinitive, aorist):
    """
    The simple tenses, their past and condition ("geliyordu, gelirse"), the participles and converbs of a Turkish verb, all of it also for "can"
    and "cannot" ("gelebilir, gelemez"). Two facts are needed: the infinitive and the aorist, which shows a softened stem ("gitmek, gider") and
    its own vowel ("alır, yapar"). The passive is a verb of its own, as in Turkish dictionaries.
    """
    cells = defaultdict(set)
    stem = infinitive[:-3]
    vowel_end = stem[-1] in "aeıioöuü"
    # Before a vowel: "git" becomes "gid", "ye" becomes "yi" ("yiyor, yiyecek").
    soft = stem[:-1] + SOFT.get(stem[-1], stem[-1]) if aorist.startswith(stem[:-1] + SOFT.get(stem[-1], "-")) else stem
    glide = ("yi" if stem == "ye" else "di" if stem == "de" else stem) + "y" if vowel_end else soft

    def add(word, tense, persons, *marks):
        for ending, person in persons:
            if ending in ("Im", "Iz") and word[-1] == "k":
                form = harmony(word[:-1] + "ğ", ending)
            else:
                form = harmony(word, ending)
            cells[form].add(joined([tense, person, *marks]))

    def tense(word, name, *marks):
        add(word, name, ABLE_PERSONS, *marks)
        # "gelmişti" is further back than the reported "gelmiş".
        before = "IND;PLUP" if "EVID" in name else name + ";PST"
        add(harmony(word, "DI"), before, [p for p in PAST_PERSONS if p[1] != "3;PL"], *marks)
        cells[harmony(harmony(word, "lAr"), "DI")].add(joined([before, "3;PL", *marks]))
        # "gelirse, geliyorsa, gelecekse, gelmişse", in the plural "gelirlerse".
        condition = "COND;PRF" if "EVID" in name else name.replace("IND", "COND")
        add(harmony(word, "sA"), condition, [p for p in PAST_PERSONS if p[1] != "3;PL"], *marks)
        cells[harmony(harmony(word, "lAr"), "sA")].add(joined([condition, "3;PL", *marks]))
        if "FUT" not in name:
            # "gelirken, gelmişken": the ending never changes its vowel.
            cells[word + "ken"].add(joined(["CONV", *marks]))

    def moods(base, link, *marks):
        tense(harmony(link, "AcAk"), "IND;FUT", *marks)
        cells[harmony(link, "AcAktIr")].add(joined(["IND;FUT;3;SG;EMPH", *marks]))
        add(harmony(base, "DI"), "IND;PST", PAST_PERSONS, *marks)
        tense(harmony(base, "mIş"), "EVID;IND;PST", *marks)
        # The written language's perfect: "yapmıştır, yapmışlardır".
        cells[harmony(base, "mIştIr")].add(joined(["IND;PRF;3;SG", *marks]))
        cells[harmony(base, "mIşlArdIr")].add(joined(["IND;PRF;3;PL", *marks]))
        add(harmony(base, "sA"), "COND", PAST_PERSONS, *marks)
        add(harmony(base, "sAydI"), "COND;PST", [p for p in PAST_PERSONS if p[1] != "3;PL"], *marks)
        cells[harmony(base, "sAlArdI")].add(joined(["COND;PST;3;PL", *marks]))
        # The participles as adjectives and nouns: "düşmüş" (fallen), "olanlar" (what happened), "söyledikleri" (what they said).
        cells[harmony(link, "An")].add(joined(["PTCP;PRS;ACT", *marks]))
        cells[harmony(base, "mIş")].add(joined(["PTCP;PST;ACT", *marks]))
        cells[harmony(link, "AcAk")].add(joined(["PTCP;FUT;ACT", *marks]))
        for doer, number in ((harmony(link, "An"), "SG"), (harmony(link, "AnlAr"), "PL")):
            for case, tail in (("NOM", ""), ("ACC", "I"), ("DAT", "A"), ("GEN", "In"), ("LOC", "DA"), ("ABL", "DAn")):
                if tail or number == "PL":
                    cells[harmony(doer, tail)].add(joined(["PTCP;PRS;ACT", number, case, *marks]))
        for word, name in ((harmony(base, "DIklArI"), "PTCP;PST"), (harmony(link, "AcAklArI"), "PTCP;FUT")):
            for case, tail in (("NOM", ""), ("ACC", "nI"), ("DAT", "nA"), ("GEN", "nIn"), ("LOC", "nDA"), ("ABL", "nDAn")):
                cells[harmony(word, tail)].add(joined([name, "PSS3P", case, *marks]))
        # "geldiği" (that he came), "geleceği" (that he will come), also as an object and at a time; "geldikten sonra" (after coming).
        for word, name in ((harmony(base, "DIk"), "PTCP;PST"), (harmony(link, "AcAk"), "PTCP;FUT")):
            for ending, person in (("Im", "PSS1"), ("In", "PSS2"), ("I", "PSS3"), ("ImIz", "PSS1P"), ("InIz", "PSS2P")):
                owned = harmony(word[:-1] + "ğ", ending)
                cells[owned].add(joined([name, person, "NOM", *marks]))
                for case, tail in (("ACC", "I"), ("DAT", "A"), ("LOC", "DA"), ("ABL", "DAn"), ("GEN", "In")):
                    cells[harmony(owned + ("n" if person == "PSS3" else ""), tail)].add(joined([name, person, case, *marks]))
        cells[harmony(base, "DIktAn")].add(joined(["PTCP;PST;ABL", *marks]))
        for form in (harmony(link, "Ip"), harmony(link, "ArAk"), harmony(link, "IncA"), harmony(base, "DIkçA"), harmony(link, "IncAyA")):
            cells[form].add(joined(["CONV", *marks]))
        for ending, name in (("A", "OPT;3;SG"), ("AlAr", "OPT;3;PL")):
            cells[harmony(link, ending)].add(joined([name, *marks]))

    def denied(base, *marks):
        """Everything with "not"; `base` is "gel", or "gele" for "cannot"."""
        marks = ("NEG", *marks)
        no = harmony(base, "mA")
        cells[harmony(base, "mAm")].add(joined(["IND;AOR;1;SG", *marks]))
        cells[harmony(base, "mAyIz")].add(joined(["IND;AOR;1;PL", *marks]))
        add(no + "z", "IND;AOR", [p for p in ABLE_PERSONS if p[1][0] != "1"], *marks)
        add(harmony(no + "z", "DI"), "IND;AOR;PST", [p for p in PAST_PERSONS if p[1] != "3;PL"], *marks)
        add(harmony(no + "z", "sA"), "COND;AOR", [p for p in PAST_PERSONS if p[1] != "3;PL"], *marks)
        cells[harmony(no, "zlArsA")].add(joined(["COND;AOR;3;PL", *marks]))
        cells[harmony(no, "zlArdI")].add(joined(["IND;AOR;PST;3;PL", *marks]))
        cells[no + "zken"].add(joined(["CONV", *marks]))
        tense(harmony(base + "m", "I") + "yor", "IND;PRS", *marks)
        moods(no, no + "y", *marks)
        for ending in ("dAn", "ksIzIn"):
            cells[harmony(no, ending)].add(joined(["CONV", *marks]))
        return no

    cells[infinitive].add("NFIN")
    tense(aorist, "IND;AOR")
    going = harmony(stem[:-1] if stem[-1] in "ae" else soft if not vowel_end else stem, "" if stem[-1] in "ıiuü" else "I") if stem not in ("ye", "de") else stem[0] + "i"
    tense(going + "yor", "IND;PRS")
    moods(stem, glide)
    no = denied(stem)
    for base, link, marks in ((stem, glide, ()), (no, no + "y", ("NEG",))):
        must = harmony(base, "mAlI")
        add(must, "NEC", [("yIm", "1;SG"), ("sIn", "2;SG"), ("", "3;SG"), ("yIz", "1;PL"), ("sInIz", "2;PL"), ("lAr", "3;PL")], *marks)
        cells[harmony(must, "DIr")].add(joined(["NEC;3;SG;EMPH", *marks]))
        add(harmony(must, "ydI"), "NEC;PST", [p for p in PAST_PERSONS if p[1] != "3;PL"], *marks)
        cells[base].add(joined(["IMP;2;SG", *marks]))
        cells[harmony(base, "sIn")].add(joined(["IMP;3;SG", *marks]))
        cells[harmony(base, "sInlAr")].add(joined(["IMP;3;PL", *marks]))
        for ending, name in (("In", "IMP;2;PL"), ("InIz", "IMP;2;PL"), ("AyIm", "OPT;1;SG"), ("AlIm", "OPT;1;PL")):
            cells[harmony(link, ending)].add(joined([name, *marks]))
    # "yapmakta, yapmaktadır": the written language's "is doing".
    add(harmony(infinitive, "DA"), "IND;PROG;PRS", [("yIm", "1;SG"), ("sIn", "2;SG"), ("DIr", "3;SG"), ("yIz", "1;PL"), ("sInIz", "2;PL"), ("DIrlAr", "3;PL")])
    # "can" and "cannot".
    able = harmony(glide, "Abil")
    tense(able + "ir", "IND;AOR", "POT")
    tense(able + "iyor", "IND;PRS", "POT")
    moods(able, able, "POT")
    cells[able + "mek"].add("NFIN;POT")
    for tail, function in (("me", "NOM"), ("mesi", "NOM;PSS3"), ("mesini", "ACC;PSS3"), ("mesine", "DAT;PSS3"), ("meleri", "NOM;PSS3P"), ("meye", "DAT"), ("meyi", "ACC")):
        cells[able + tail].add(joined(["NFIN;NMLZ;SG;POT", function]))
    denied(harmony(glide, "A"), "POT")
    # The verbal noun "geliş, gelişi": the coming.
    noun = harmony(glide, "Iş")
    for surface, functions in turkic_noun(noun, "tr", noun).items():
        cells[surface].update(joined(["NMLZ", b]) for b in functions if "PSS1" not in b and "PSS2" not in b)
    return cells


# Verbs of one syllable take "-ar", except these; longer ones always "-ır".
CLOSED_AORIST = {"al", "bil", "bul", "dur", "gel", "gör", "kal", "ol", "öl", "san", "var", "ver", "vur"}


def turkish_aorist(infinitive):
    stem = infinitive[:-3]
    if stem[-1] in TURKIC_VOWELS:
        return stem + "r"
    return harmony(stem, "Ir" if stem in CLOSED_AORIST or sum(ch in TURKIC_VOWELS for ch in stem) > 1 else "Ar")


def turkish_verbs(code, wanted):
    known = {}
    for path in (DUMPS / code / "en/entries.jsonl.gz", DUMPS / code / "entries.jsonl.gz"):
        for entry in entries(path, {"verb"}):
            for form in entry["forms"]:
                if set(form.get("tags", [])) == {"present", "singular", "third-person"} and is_word(form["form"]) and form["form"][-1] == "r":
                    known.setdefault(entry["word"], form["form"])
                    break
    for infinitive, aorist in sorted(known.items()):
        if infinitive.endswith(("mak", "mek")) and len(infinitive) > 4 and infinitive == word_forms.lower(infinitive):
            yield infinitive, "V", set(), turkish_verb(infinitive, aorist)
    # Verbs no table describes, most of them passives and causatives: at least eight forms must really occur.
    for infinitive in sorted(w for w in wanted if w.endswith(("mak", "mek")) and len(w) > 4 and w not in known and is_word(w)):
        if infinitive[-5:] in ("mamak", "memek") or not any(ch in TURKIC_VOWELS for ch in infinitive[:-3]) or not (infinitive[-2] == "a") == (last_vowel(infinitive[:-3]) in BACK):
            continue
        cells = turkish_verb(infinitive, turkish_aorist(infinitive))
        if sum(s in wanted for s in cells) >= 8:
            yield infinitive, "V", set(), cells


# ------------------------------------------------------------------------------- Turkish, Azerbaijani, Uzbek nouns by rule

TURKIC_VOWELS = "aeıioöuüə"


def turkic_noun(lemma, code, soft):
    """
    The declension of a noun with all owners. `soft` is the stem before a vowel: "kitap, kitab-ı", "uşaq, uşağ-ı", "yurak, yurag-i".
    Uzbek has no vowel harmony.
    """
    cells = defaultdict(set)
    vowel_end = lemma[-1] in TURKIC_VOWELS

    def put(stem, ending):
        if code == "uz":
            return stem + ending
        word = harmony(stem.replace("ə", "e"), ending.replace("d", "D") if code == "tr" else ending)
        if code == "az":
            # The endings of Azerbaijani have ə where Turkish has e, the stem keeps its own letters.
            word = stem + word[len(stem):].replace("e", "ə")
        return word

    if code == "uz":
        cases = {"NOM": "", "ACC": "ni", "GEN": "ning", "DAT": "ga", "LOC": "da", "ABL": "dan"}
        owned = {**cases}
        owners = {"PSS1": "m", "PSS2": "ng", "PSS3": "si", "PSS1P": "miz", "PSS2P": "ngiz"} if vowel_end else \
            {"PSS1": "im", "PSS2": "ing", "PSS3": "si" if lemma.endswith("iy") else "i", "PSS1P": "imiz", "PSS2P": "ingiz"}
        if lemma[-1] in "ou":
            owners = {"PSS1": "yim", "PSS2": "ying", "PSS3": "si", "PSS1P": "yimiz", "PSS2P": "yingiz"}
        plural = lemma + "lar"
        dative = lemma + ("ka" if lemma.endswith("k") else "qa" if lemma.endswith("q") else "ga")
        for case, ending in cases.items():
            cells[dative if case == "DAT" else lemma + ending].add(f"{case};SG")
            cells[plural + ending].add(f"{case};PL")
        for owner, ending in owners.items():
            for case, tail in owned.items():
                cells[(lemma if vowel_end else soft) + ending + tail].add(joined([case, "SG", owner]))
        for owner, ending in (("PSS1", "im"), ("PSS2", "ing"), ("PSS3", "i"), ("PSS1P", "imiz"), ("PSS2P", "ingiz")):
            for case, tail in owned.items():
                cells[plural + ending + tail].add(joined([case, "PL", owner]))
        return cells
    buffer = "n" if code == "az" else "y"

    def cases(base, before_vowel, vowel, number):
        cells[base].add(f"NOM;{number}")
        cells[put(before_vowel, buffer + "I" if vowel else "I")].add(f"ACC;{number}")
        cells[put(before_vowel, "yA" if vowel else "A")].add(f"DAT;{number}")
        cells[put(before_vowel, "nIn" if vowel else "In")].add(f"GEN;{number}")
        cells[put(base, "dA")].add(f"LOC;{number}")
        cells[put(base, "dAn")].add(f"ABL;{number}")
        cells[put(base, "ylA" if vowel else "lA")].add(f"INS;{number}")

    def owned(before_vowel, vowel, number):
        for owner, ending in (("PSS1", "m" if vowel else "Im"), ("PSS2", "n" if vowel else "In"), ("PSS3", "sI" if vowel else "I"),
                              ("PSS1P", "mIz" if vowel else "ImIz"), ("PSS2P", "nIz" if vowel else "InIz")):
            whole = put(before_vowel, ending)
            link = "n" if owner == "PSS3" else ""
            cells[whole].add(joined(["NOM", number, owner]))
            for case, tail in (("ACC", "I"), ("DAT", "A"), ("GEN", "In"), ("LOC", "dA"), ("ABL", "dAn")):
                cells[put(whole + link, tail)].add(joined([case, number, owner]))
            cells[put(whole, "ylA" if owner == "PSS3" else "lA")].add(joined(["INS", number, owner]))

    plural = put(lemma, "lAr")
    cases(lemma, lemma if vowel_end else soft, vowel_end, "SG")
    cases(plural, plural, False, "PL")
    owned(lemma if vowel_end else soft, vowel_end, "SG")
    owned(plural, False, "PL")
    return cells


def soft_stems(lemma, code):
    """The stems a noun may have before a vowel, the most likely first."""
    changes = {"tr": {"k": "ğ", "p": "b", "ç": "c", "t": "d"}, "az": {"q": "ğ", "k": "y"}, "uz": {"q": "gʻ", "k": "g"}}[code]
    changed = lemma[:-1] + changes[lemma[-1]] if lemma[-1] in changes and sum(ch in TURKIC_VOWELS for ch in lemma) > 1 else None
    return [changed, lemma] if changed else [lemma]


def turkic_nouns(code, wanted):
    """
    Nouns no table describes, taken from the dictionary itself: the declension is regular, and at least five different forms,
    among them two with an owner or in the plural, must really occur.
    """
    explained = {word_forms.lower(surface) for _, _, _, cells in word_forms.read_paradigms(DUMPS / code / "paradigms.tsv") for surface in cells if len(cells) > 1}
    heads = {line.split("\t")[0] for line in open(DUMPS / code / "headwords.tsv", encoding="utf-8") if line.rstrip("\n").endswith("\tnoun")}
    with open(DUMPS / code / "dict_start.tsv", encoding="utf-8") as rows:
        words = [(p[0], set(p[2].split(",")) if len(p) > 2 else set()) for p in (line.rstrip("\n").split("\t") for line in rows)]
    for word, tags in words:
        if word != word_forms.lower(word) or len(word) < 2 or not is_word(word) or "PROPER_NOUN" in tags or word in explained and word not in heads or \
                word not in heads and (len(word) < 4 or not tags & {"NOUN", "OTHER"}):
            continue
        best, most = None, 0
        for soft in soft_stems(word, code):
            cells = turkic_noun(word, code, soft)
            seen = [s for s in cells if s in wanted and s != word]
            if len(seen) > most:
                best, most = cells, len(seen)
        if best and most >= (3 if word in heads else 6) and \
                sum(any("PL" in b or "PSS" in b for b in best[s]) for s in best if s in wanted) >= 2:
            yield word, "N", set(), best


def uzbek_verb(infinitive):
    """Uzbek verbs are regular throughout; written with the passive, which the treebank counts to the same verb."""
    cells = defaultdict(set)
    stem = infinitive[:-3]
    persons = ("1;SG", "2;SG", "3;SG", "1;PL", "2;PL", "3;PL")

    def add(base, tense, endings, *marks):
        for ending, person in zip(endings.split("/"), persons):
            cells[base + ending].add(joined([tense, person, *marks]))

    def voice(stem, *marks):
        vowel = stem[-1] in "aeiou"
        hard = "k" if stem[-1] in "kg" else "q" if stem.endswith(("q", "gʻ")) else "g"
        base = (stem[:-1] + "k" if stem[-1] == "g" else stem[:-2] + "q" if stem.endswith("gʻ") else stem) + hard + "an"
        going = stem + ("y" if vowel else "a")
        for prefix, negative in (("", ()), ("ma", ("NEG",))):
            more = (*marks, *negative)
            add(stem + "may" if negative else going, "IND;PRS", "man/san/di/miz/siz/dilar", *more)
            add(stem + prefix, "IND;PST", "dim/ding/di/dik/dingiz/dilar", *more)
            add(stem + "magan" if negative else base, "IND;PRF", "man/san//miz/siz/lar", *more)
            add(stem + prefix, "COND", "sam/sang/sa/sak/sangiz/salar", *more)
            add(stem + prefix, "IND;PROG;PRS", "yapman/yapsan/yapti/yapmiz/yapsiz/yaptilar", *more)
            participle = stem + "magan" if negative else base
            cells[participle].add(joined(["PTCP;PST", *more]))
            cells[(stem + "may" if negative else going) + "digan"].add(joined(["PTCP;PRS", *more]))
            for ending, features in (("lar", "NOM;PL"), ("i", "NOM;SG;PSS3"), ("ini", "ACC;SG;PSS3"), ("ligi", "NOM;SG;PSS3"), ("ligini", "ACC;SG;PSS3"),
                                     ("da", "LOC;SG"), ("dan", "ABL;SG"), ("ga", "DAT;SG"), ("ni", "ACC;SG"), ("ning", "GEN;SG")):
                cells[participle + ending].add(joined(["PTCP;PST", features, *more]))
            cells[stem + prefix + "sin"].add(joined(["IMP;3;SG", *more]))
            cells[stem + prefix + "sinlar"].add(joined(["IMP;3;PL", *more]))
            cells[stem + prefix + "ng" if vowel or negative else stem + "ing"].add(joined(["IMP;2;PL", *more]))
            cells[stem + prefix + "ngiz" if vowel or negative else stem + "ingiz"].add(joined(["IMP;2;PL", *more]))
        add(stem + "moqda", "IND;PROG;PRS", "man/san//miz/siz/lar", *marks)
        cells[stem + ("b" if vowel else "ib")].add(joined(["CONV;PST", *marks]))
        cells[going].add(joined(["CONV;PRS", *marks]))
        cells[stem + ("yotgan" if vowel else "ayotgan")].add(joined(["PTCP;PROG;PRS", *marks]))
        cells[stem + "may"].add(joined(["CONV;NEG", *marks]))
        noun = stem + ("sh" if vowel else "ish")
        for surface, functions in turkic_noun(noun, "uz", noun).items():
            cells[surface].update(joined(["NFIN;NMLZ", b, *marks]) for b in functions if "PSS" not in b or "PSS3" in b)
        cells[stem + "moq"].add(joined(["NFIN", *marks]))

    voice(stem)
    cells[stem].add("IMP;2;SG")
    voice(stem + ("n" if stem[-1] in "aeiou" else "in" if stem[-1] == "l" else "il"), "PASS")
    return cells


def uzbek_verbs(code, wanted):
    heads = {line.split("\t")[0] for line in open(DUMPS / code / "headwords.tsv", encoding="utf-8") if line.rstrip("\n").endswith("\tverb")}
    heads |= {word for word in wanted if word.endswith("moq") and len(word) > 4}
    for infinitive in sorted(heads):
        if infinitive.endswith("moq") and len(infinitive) > 4 and is_word(infinitive):
            cells = uzbek_verb(infinitive)
            if sum(s in wanted for s in cells) >= 6:
                yield infinitive, "V", set(), cells


def grow_turkic(code):
    """The base form of what does not inflect, and the infinitive and verbal noun with cases: "olması, olmasını", "oxumağı"."""
    def grow(lemma, pos, features, cells, wanted=()):
        grown = defaultdict(set)
        own = cells.get(lemma, set()) - {"UNSPEC"}
        if pos == "ADJ" and not own:
            grown[lemma].add("POS")
        elif pos in ("N", "PROPN") and not any("NOM" in b for b in own):
            grown[lemma].add("NOM;SG")
        elif pos == "V" and code != "uz" and lemma.endswith(("mak", "mek", "maq", "mək")):
            stem = lemma[:-3]
            back = lemma.endswith(("mak", "maq"))
            for negative in ("", "ma" if back else "mə" if code == "az" else "me"):
                mark = ["NEG"] if negative else []
                noun = stem + negative + lemma[-3:-1]
                for surface, functions in turkic_noun(noun, code, noun).items():
                    grown[surface].update(joined(["NFIN;NMLZ", b, *mark]) for b in functions if "PL" not in b)
                if code == "az":
                    whole = stem + negative + lemma[-3:]
                    for surface, functions in turkic_noun(whole, code, soft_stems(whole, code)[0]).items():
                        grown[surface].update(joined(["NFIN", b, *mark]) for b in functions if "PL" not in b and "PSS" not in b and "NOM" not in b)
                else:
                    for ending, case in (("ta" if back else "te", "LOC"), ("tan" if back else "ten", "ABL"), ("la" if back else "le", "INS")):
                        grown[stem + negative + lemma[-3:] + ending].add(joined(["NFIN", case, *mark]))
        return grown
    return grow


# ------------------------------------------------------------------------------------------------------------------ Finnish

def grow_finnish(lemma, pos, features, cells, wanted=()):
    """
    Gives the second and third infinitive their name, and adds the most usual owners, "my" and "his, her, their", to the singular of
    nouns: "silmäni, silmänsä, silmässään". All five owners in all cases would make the file three times as large.
    """
    grown = defaultdict(set)
    functions = {b: s for s, bundles in cells.items() for b in bundles}
    if pos == "V":
        for surface, bundles in cells.items():
            for b in list(bundles):
                parts = b.split(";")
                if "PTCP" in parts and parts[-1] in ("2", "3") and set(parts) & CATEGORIES["case"]:
                    bundles.discard(b)
                    bundles.add(joined([*(p for p in parts if p not in ("PTCP", "2", "3")), "NFIN" + parts[-1]]))
                elif b in ("PTCP;PST;ACT", "PTCP;PRS;ACT", "PTCP;PASS;PST", "PTCP;PASS;PRS"):
                    grown[surface].add(joined([b, "NOM;SG"]))
    elif pos == "N" and functions.get("ESS;SG", "").endswith(("na", "nä")):
        essive = functions["ESS;SG"]
        a = essive[-1]
        stem = essive[:-2]

        def owner(base, case, long=True):
            grown[base + "ni"].add(joined([case, "SG;PSS1"]))
            grown[base + "ns" + a].add(joined([case, "SG;PSS3"]))
            if long and base[-1] in "aä" and base[-2:] not in ("aa", "ää"):
                grown[base + base[-1] + "n"].add(joined([case, "SG;PSS3"]))

        for case in ("NOM", "GEN"):
            owner(stem, case, False)
        for case in ("PRT", "INE", "ELA", "ADE", "ABL"):
            form = functions.get(case + ";SG")
            if form and form[-1] in "aä":
                owner(form, case)
        for case in ("ALL", "ILL", "TRL"):
            form = functions.get(case + ";SG")
            if form:
                base = form[:-1] if case == "ILL" and form.endswith("n") else form[:-1] + "e" if case == "TRL" and form.endswith("i") else form
                owner(base, case, False)
                if case in ("ALL", "TRL") and base.endswith("e"):
                    grown[base + "en"].add(joined([case, "SG;PSS3"]))
    return grown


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
        third_only = any("only 3rd-person" in form["form"] for form in entry["forms"])
        if third_only and groups and not any(side for side, _ in groups):
            # "történik" (it happens) has two persons in every tense.
            words = [["-"]] * 0
            for i in range(0, len(groups[0][1]) - 1, 2):
                words += [[], [], groups[0][1][i], [], [], groups[0][1][i + 1]]
            groups = [pair for i in range(0, len(words) - 5, 6) for pair in ((False, words[i:i + 6]), (True, []))]
        elif groups and not any(side for side, _ in groups):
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
OWNED = {"ACC": ("t", "t"), "DAT": ("nak", "nek"), "GEN": ("nak", "nek"), "INS": ("val", "vel"), "CAUF": ("ért", "ért"), "INE": ("ban", "ben"), "SUPE": ("n", "n"),
         "ADE": ("nál", "nél"), "ILL": ("ba", "be"), "SUBL": ("ra", "re"), "ALL": ("hoz", "hez"), "ELA": ("ból", "ből"), "DEL": ("ról", "ről"),
         "ABL": ("tól", "től"), "TER": ("ig", "ig")}


def grow_hungarian(lemma, pos, features, cells, wanted=()):
    """The cases of the possessed form of the third person; the tables stop at the nominative."""
    grown = defaultdict(set)
    if pos == "V":
        # A Hungarian verb is quoted in the third person, not in the infinitive.
        cells.get(lemma, set()).discard("NFIN")
        grown[lemma].add("IND;PRS;3;SG")
        for surface, bundles in cells.items():
            if surface.endswith("ni") and bundles <= {"UNSPEC", "NFIN;NMLZ"}:
                grown[surface].add("NFIN")
        return grown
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
    if len(cells) < 6 and len(plurals) == 1 and lemma == word_forms.lower(lemma):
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
