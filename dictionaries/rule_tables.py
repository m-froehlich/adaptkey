# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): inflection that follows from the base form alone - Azerbaijani, Swahili and Tagalog verbs, Swahili adjectives and
# plurals, Tagalog adjectives and the linker "-ng", Turkish names with their apostrophe, and words that have no other form at all.
# Every reader yields (base form, part of speech, features, {form: {function}}) for more_sources.py. A rule alone proves nothing: a verb is
# only taken if several of its forms really occur in the dictionary or in wordfreq (`wanted`).

import re
from collections import Counter, defaultdict

import calibrate
import second_sources
import word_forms
from extract_forms import is_word
from more_tables import DUMPS, TURKIC_VOWELS, by_ending, harmony, joined


def headwords(code, *kinds):
    with open(DUMPS / code / "headwords.tsv", encoding="utf-8") as rows:
        for line in rows:
            word, kind = line.rstrip("\n").split("\t")
            if kind in kinds and is_word(word):
                yield word


def plain_words(*kinds):
    """
    Nouns and adjectives a dictionary lists without any other form ("sosyal", "bahay"). One function each, so that the word is known as what
    it is. The joining leaves words alone that have a fuller entry.
    """
    marks = {"noun": ("N", "SG"), "adj": ("ADJ", "POS")}

    def plain(code, wanted):
        described = {(word_forms.lower(lemma), pos) for lemma, pos, _, cells in word_forms.read_paradigms(DUMPS / code / "paradigms.tsv")
                     if set().union(*cells.values()) - {"UNSPEC"} and lemma in cells}
        for kind in kinds:
            pos, function = marks[kind]
            for word in sorted(set(headwords(code, kind))):
                if word == word_forms.lower(word) and (word, pos) not in described:
                    yield word, pos, set(), {word: {function}}
    return plain


# ------------------------------------------------------------------------------------------------------------------ Azerbaijani

SIX = ("1;SG", "2;SG", "3;SG", "1;PL", "2;PL", "3;PL")
AZERBAIJANI_SOFT = {"getmək", "etmək"}


@by_ending
def azerbaijani_verb(infinitive):
    """
    Verbs are regular, except that "t" softens in "getmək, etmək" and in longer stems ("unutmaq, unudur"). The names of the functions are those
    the Wiktionary table gives where it gives any.
    """
    cells = defaultdict(set)
    stem = infinitive[:-3]
    vowel_end = stem[-1] in TURKIC_VOWELS
    back = infinitive.endswith("maq")

    def put(base, ending):
        # The endings of Azerbaijani have ə where Turkish has e, and never harden their d. K stands for q or k, G for the same before a vowel.
        ending = ending.replace("K", "q" if back else "k").replace("G", "ğ" if back else "y")
        result = harmony(base.replace("ə", "e"), ending.replace("D", "d"))
        return base + result[len(base):].replace("e", "ə")

    long = sum(ch in TURKIC_VOWELS for ch in stem) > 1
    soft = stem[:-1] + "d" if stem[-1] == "t" and (long or infinitive in AZERBAIJANI_SOFT) else stem
    glide = stem + "y" if vowel_end else soft

    def add(base, function, endings, *marks):
        for ending, person in zip(endings.split("/"), SIX):
            if ending != "*":
                cells[put(base, ending)].add(joined([function, person, *marks]))

    present, past = "Am/sAn//IK/sInIz/lAr", "m/n//K/nIz/lAr"

    def past_of(base, function, *marks):
        add(put(base, "DI"), function, past, *marks)

    def tense(base, name, *marks):
        add(base, name, present, *marks)

    cells[infinitive].add("NFIN")
    cells[put(stem, "mAmAK")].add("NFIN;NEG")
    no = put(stem, "mA")
    # Present, "yazır, yazmır", and what is built on it.
    for base, marks in ((put(glide, "Ir"), ()), (put(stem + "m", "Ir"), ("NEG",))):
        tense(base, "IND;PRS", *marks)
        past_of(base, "IND;PST;PROG", *marks)
        add(put(base, "sA"), "COND;PRS;PROG", past, *marks)
        tense(put(base, "mIş"), "IND;PRS;EVID", *marks)
    # Indefinite future: "yazar, yazmaz, yazmaram".
    tense(put(glide, "Ar"), "IND;AOR")
    add(no, "IND;AOR", "rAm/zsAn/z/rIK/zsInIz/zlAr", "NEG")
    for base, marks in ((put(glide, "Ar"), ()), (no + "z", ("NEG",))):
        past_of(base, "IND;AOR;PST", *marks)
        add(put(base, "sA"), "COND;AOR", past, *marks)
    for base, link, marks in ((stem, glide, ()), (no, no + "y", ("NEG",))):
        future = put(link, "AcAK")
        add(put(link, "AcAG"), "IND;FUT", "Am/*/*/IK", *marks)
        add(future, "IND;FUT", "*/sAn//*/sInIz/lAr", *marks)
        cells[put(future, "DIr")].add(joined(["IND;FUT;3;SG;EMPH", *marks]))
        past_of(future, "IND;FUT;PST", *marks)
        add(put(future, "sA"), "COND;FUT", past, *marks)
        past_of(base, "IND;PST", *marks)
        perfect = put(base, "mIş")
        add(perfect, "IND;PRF", "Am/*//IK/*/lAr", *marks)
        # Not "yazmışsan".
        add(perfect[:-1], "IND;PRF", "*/sAn/*/*/sInIz", *marks)
        cells[put(perfect, "DIr")].add(joined(["IND;PRF;3;SG;EMPH", *marks]))
        cells[put(perfect, "lArDIr")].add(joined(["IND;PRF;3;PL;EMPH", *marks]))
        past_of(perfect, "IND;PST;PRF", *marks)
        add(put(perfect, "sA"), "COND;PRF", past, *marks)
        # The second perfect, "yazıb": what one was told or finds done.
        done = put(link, "Ib")
        add(done, "IND;PRF;EVID", "*/sAn//*/sInIz/lAr", *marks)
        cells[done].add(joined(["CONV", *marks]))
        cells[put(done, "DIr")].add(joined(["IND;PRF;EVID;3;SG;EMPH", *marks]))
        add(put(base, "sA"), "COND;PRS", past, *marks)
        past_of(put(base, "sAy"), "COND;PST", *marks)
        must = put(base, "mAlI")
        add(must, "IND;PRS;NEC", "yAm/sAn//yIK/sInIz/lAr", *marks)
        cells[put(must, "DIr")].add(joined(["IND;PRS;3;SG;NEC;EMPH", *marks]))
        cells[put(must, "DIrlAr")].add(joined(["IND;PRS;3;PL;NEC;EMPH", *marks]))
        past_of(put(must, "y"), "IND;PST;NEC", *marks)
        add(put(link, "A"), "SBJV", "m/sAn//K/sInIz/lAr", *marks)
        for ending, function in (("Im", "IMP;1;SG"), ("AK", "IMP;1;PL"), ("In", "IMP;2;PL"), ("ArAK", "CONV"), ("AndA", "CONV;PRS"), ("IncA", "CONV")):
            cells[put(link, ending)].add(joined([function, *marks]))
        # "yazarkən, gələrkən": this ending never changes its vowel.
        cells[put(link, "Ar") + "kən"].add(joined(["CONV;PRS", *marks]))
        # "yazasıyam": I am to write.
        for ending in ("AsI", "AsIyAm", "AsIsAn", "AsIyIK", "AsIsInIz", "AsIlAr"):
            cells[put(link, ending)].add("UNSPEC")
        cells[base].add(joined(["IMP;2;SG", *marks]))
        cells[put(base, "sIn")].add(joined(["IMP;3;SG", *marks]))
        cells[put(base, "sInlAr")].add(joined(["IMP;3;PL", *marks]))
        cells[put(base, "DIKcA")].add(joined(["CONV;INTS", *marks]))
        cells[put(base, "DIKdA")].add(joined(["PTCP;PST;LOC", *marks]))
        cells[put(base, "DIKdAn")].add(joined(["PTCP;PST;ABL", *marks]))
        # Participles: "yazan, yazmış", as nouns "yazanlar"; "yazdığı, yazacağı" (that he wrote, will write) with owner and case.
        cells[perfect].add(joined(["PTCP;PST;ACT", *marks]))
        doer = put(link, "An")
        cells[doer].add(joined(["PTCP;PRS;ACT", *marks]))
        for whole, number in ((doer, "SG"), (put(doer, "lAr"), "PL")):
            for case, tail in (("NOM", ""), ("ACC", "I"), ("DAT", "A"), ("GEN", "In"), ("LOC", "dA"), ("ABL", "dAn")):
                if number == "PL" or tail and case != "LOC":
                    cells[put(whole, tail)].add(joined(["PTCP;PRS;ACT", number, case, *marks]))
        for hard, soft_end, name in ((put(base, "DIK"), put(base, "DIG"), "PTCP;PST"), (future, put(link, "AcAG"), "PTCP;FUT")):
            cells[hard].add(joined([name, *marks]))
            for whole, person in ((put(soft_end, "Im"), "PSS1"), (put(soft_end, "In"), "PSS2"), (put(soft_end, "I"), "PSS3"),
                                  (put(soft_end, "ImIz"), "PSS1P"), (put(soft_end, "InIz"), "PSS2P"), (put(hard, "lArI"), "PSS3P")):
                link_n = "n" if person in ("PSS3", "PSS3P") else ""
                cells[whole].add(joined([name, person, "NOM", *marks]))
                for case, tail in (("ACC", "I"), ("DAT", "A"), ("GEN", "In"), ("LOC", "dA"), ("ABL", "dAn")):
                    cells[put(whole + link_n, tail)].add(joined([name, person, case, *marks]))
    cells[put(no, "dAn")].add("CONV;NEG")
    at = put(infinitive, "dA")
    add(at, "IND;PRS;PROG", "yAm/sAn/DIr/yIK/sInIz/DIrlAr")
    return cells


def turkic_stems(code, wanted, ends):
    """Every infinitive of the dictionary, of Wiktionary, and what looks like one in wordfreq."""
    heads = set(headwords(code, "verb"))
    return sorted(w for w in heads | {w for w in wanted if w.endswith(ends)} if w.endswith(ends) and len(w) > 4 and is_word(w) and w == word_forms.lower(w)
                  and any(ch in TURKIC_VOWELS for ch in w[:-3]))


def azerbaijani_verbs(code, wanted):
    for infinitive in turkic_stems(code, wanted, ("maq", "mək")):
        if infinitive[-5:] in ("mamaq", "məmək"):
            continue
        cells = azerbaijani_verb(infinitive)
        if sum(s in wanted for s in cells) >= 5:
            yield infinitive, "V", set(), cells


# --------------------------------------------------------------------------------------------------------------- Turkish names

def turkish_names(code, wanted):
    """
    "Ankara'da": a name takes its endings after an apostrophe, and its stem never changes in writing. Most names come without a table.
    Uzbek and Azerbaijani write the endings directly.
    """
    names = {lemma for lemma, pos, _, _ in word_forms.read_paradigms(DUMPS / code / "paradigms.tsv") if pos == "PROPN"}
    for name in sorted(names):
        low = word_forms.lower(name)
        if not name[0].isupper() or name.isupper() or low[-1] not in "abcçdefgğhıijklmnoöprsştuüvyz" or "'" in name or "’" in name:
            continue
        vowel = low[-1] in TURKIC_VOWELS
        cells = defaultdict(set)
        cells[name].add("NOM;SG")
        if low.endswith(("oğlu", "başı", "alanı", "köyü", "dağı", "gölü", "adası", "suyu")):
            # The name is "somebody's son, the head of something" already: "Hocaoğlu'nu".
            for case, ending in (("ACC", "nI"), ("DAT", "nA"), ("GEN", "nIn"), ("LOC", "ndA"), ("ABL", "ndAn"), ("INS", "ylA")):
                cells[name + "'" + harmony(low, ending)[len(low):]].add(f"{case};SG")
            yield name, "PROPN", set(), cells
            continue
        for case, after_consonant, after_vowel in (("ACC", "I", "yI"), ("DAT", "A", "yA"), ("GEN", "In", "nIn"), ("LOC", "DA", "DA"), ("ABL", "DAn", "DAn"), ("INS", "lA", "ylA")):
            cells[name + "'" + harmony(low, after_vowel if vowel else after_consonant)[len(low):]].add(f"{case};SG")
        yield name, "PROPN", set(), cells


# -------------------------------------------------------------------------------------------------------------------- Swahili

SUBJECTS = [("ni", "1;SG"), ("u", "2;SG"), ("a", "3;SG"), ("tu", "1;PL"), ("m", "2;PL"), ("wa", "3;PL"),
            # Things agree by class: "kitabu kinasomwa, vitabu vinasomwa".
            ("u", "3;SG"), ("i", "3;SG"), ("i", "3;PL"), ("li", "3;SG"), ("ya", "3;PL"), ("ki", "3;SG"), ("vi", "3;PL"), ("zi", "3;PL"), ("ku", "3;SG"), ("pa", "3;SG")]
DENIED = {("ni", "1;SG"): "si", ("u", "2;SG"): "hu", ("a", "3;SG"): "ha", ("wa", "3;PL"): "hawa"}
OBJECTS = [("ni", "ARGAC1S"), ("ku", "ARGAC2S"), ("m", "ARGAC3S"), ("mw", "ARGAC3S"), ("tu", "ARGAC1P"), ("wa", "ARGAC3P"), ("i", "ARGAC3S"), ("li", "ARGAC3S"),
           ("ya", "ARGAC3P"), ("ki", "ARGAC3S"), ("vi", "ARGAC3P"), ("u", "ARGAC3S"), ("zi", "ARGAC3P"), ("ji", "REFL")]
RELATIVE = [("a", "ye", "3;SG"), ("wa", "o", "3;PL"), ("u", "o", "3;SG"), ("i", "yo", "3;SG"), ("i", "yo", "3;PL"), ("li", "lo", "3;SG"), ("ya", "yo", "3;PL"), ("ki", "cho", "3;SG"),
            ("vi", "vyo", "3;PL"), ("zi", "zo", "3;PL"), ("ku", "ko", "3;SG"), ("pa", "po", "3;SG")]
SHORT_VERBS = {"la", "ja", "fa", "wa", "nywa", "nya", "cha", "pa"}


def swahili_verb(stem, wanted):
    """`stem` as in the dictionary, "soma". Verbs from Arabic ("jibu, rudi, samehe") keep their last vowel."""
    cells = defaultdict(set)
    bantu = stem[-1] == "a"
    # "anakula": short verbs carry the infinitive's "ku" along; "enda" and "isha" do so in part.
    fulls = ["ku" + stem] if stem in SHORT_VERBS - {"pa"} else [stem, "kw" + stem] if stem in ("enda", "isha") else [stem]
    denied, wish = stem[:-1] + "i" if bantu else stem, stem[:-1] + "e" if bantu else stem
    cells["ku" + stem].add("NFIN")
    if stem in ("enda", "isha"):
        cells["kw" + stem].add("NFIN")
    cells["kuto" + stem].add("NFIN;NEG")
    cells["hu" + stem].add("UNSPEC")
    cells[stem].add("IMP;SG")
    cells[(stem[:-1] + "eni") if bantu else stem + "ni"].add("IMP;PL")

    def before(prefix, rest):
        # "m" and "u" become "mw" and "w" before a vowel only where nothing stands between: "mwende, waone".
        return prefix + rest

    for prefix, person in SUBJECTS:
        no = DENIED.get((prefix, person), "ha" + prefix)
        for full in fulls:
            for tense, name in (("na", "IND;PRS"), ("li", "IND;PST"), ("ta", "IND;FUT"), ("me", "IND;PRF"), ("nge", "COND"), ("ngali", "COND;PST")):
                cells[before(prefix, tense + full)].add(joined([name, person]))
            cells[no + "ta" + full].add(joined(["IND;FUT;NEG", person]))
            for tense in ("ki", "ka"):
                # "akisoma" (when he reads), "akasoma" (and then he read): no usual name for these.
                cells[prefix + tense + full].add("UNSPEC")
        cells[no + "ja" + stem].add(joined(["IND;PRF;NEG", person]))
        cells[no + "ku" + stem].add(joined(["IND;PST;NEG", person]))
        cells[no + denied].add(joined(["IND;PRS;NEG", person]))
        cells[prefix + wish].add(joined(["SBJV", person]))
        cells[prefix + "si" + wish].add(joined(["SBJV;NEG", person]))
        for short, letters in (("", ""),) if stem in SHORT_VERBS else (("", ""), *OBJECTS):
            if not short:
                continue
            for tense, name in (("na", "IND;PRS"), ("li", "IND;PST"), ("ta", "IND;FUT"), ("me", "IND;PRF")):
                form = prefix + tense + short + stem
                if form in wanted:
                    cells[form].add(joined([name, person, letters]))
            if prefix + short + wish in wanted:
                cells[prefix + short + wish].add(joined(["SBJV", person, letters]))
    for prefix, link, person in RELATIVE:
        for full in fulls:
            for tense, name in (("na", "IND;PRS"), ("li", "IND;PST")):
                cells[prefix + tense + link + full].add(joined(["REL", name, person]))
            cells[prefix + "taka" + link + full].add(joined(["REL;IND;FUT", person]))
        cells[prefix + "si" + link + stem].add(joined(["REL;NEG", person]))
    for short, letters in OBJECTS:
        if "ku" + short + stem in wanted:
            cells["ku" + short + stem].add(joined(["NFIN", letters]))
    # "a-" before "a": "anaanza" stays, a double vowel at the subject melts ("aanze" is written).
    return cells


def swahili_verbs(code, wanted):
    heads = {w[2:] if w.startswith("ku") and w[2:] in wanted else w for w in headwords(code, "verb")}
    heads |= {w[2:] for w in wanted if w.startswith("ku") and len(w) > 5 and w[-1] in "aeiu"}
    heads |= {w[4:] for w in wanted if w.startswith(("alit", "anat")) and False}
    for stem in sorted(heads):
        if not is_word(stem) or len(stem) < 2 or "-" in stem:
            continue
        cells = swahili_verb(stem, wanted)
        seen = [s for s in cells if s in wanted and s != stem]
        # "kutoka" is "toka", not "ku" + "toka" + object: the object's letters need a verb that also occurs without them.
        inner = next((stem[len(o):] for o, _ in OBJECTS if stem.startswith(o) and len(stem) - len(o) > 2 and stem[len(o):] in heads), None)
        if len(seen) >= (4 if not inner else 14):
            yield stem, "V", set(), cells


ADJECTIVE_CLASSES = [("m", "SG"), ("mw", "SG"), ("wa", "PL"), ("w", "PL"), ("mi", "PL"), ("my", "PL"), ("ki", "SG"), ("ch", "SG"), ("vi", "PL"), ("vy", "PL"), ("ma", "PL"), ("me", "PL"),
                     ("ku", "SG"), ("kw", "SG"), ("pa", "SG"), ("n", "SG"), ("n", "PL"), ("nd", "SG"), ("ny", "SG"), ("ny", "PL"), ("j", "SG"), ("ji", "SG"), ("", "SG"), ("", "PL")]


def grow_swahili(lemma, pos, features, cells, wanted=()):
    grown = defaultdict(set)
    if pos == "N":
        # The source lists the plural only.
        features.discard("PLONLY")
        if not any("SG" in b.split(";") for b in cells.get(lemma, ())):
            grown[lemma].add("SG")
    elif pos == "ADJ":
        core = lemma.lstrip("-")
        for surface in list(cells):
            for prefix, number in ADJECTIVE_CLASSES:
                if surface == prefix + core or prefix.endswith("e") and core[0] == "i" and surface == prefix + core[1:]:
                    grown[surface].add("POS;" + number)
    return grown


def swahili_nouns(code, wanted):
    """Nouns without a table, with the plural their class makes if it occurs: "kiongozi, viongozi", "mwandishi, waandishi"."""
    changes = [("mw", "wa"), ("mw", "mi"), ("m", "wa"), ("m", "mi"), ("ki", "vi"), ("ch", "vy"), ("ji", "me"), ("ji", "ma"), ("u", ""), ("", "ma")]
    known = {lemma: cells for lemma, pos, _, cells in word_forms.read_paradigms(DUMPS / code / "paradigms.tsv") if pos == "N"}
    heads = set(headwords(code, "noun"))
    plurals = {s for lemma, cells in known.items() for s, bundles in cells.items() if s != lemma and "PL" in bundles}
    for word in sorted(heads):
        if word in known or word in plurals or word != word.lower():
            continue
        cells = {word: {"SG"}}
        for old, new in changes:
            several = new + word[len(old):]
            if word.startswith(old) and several != word and several in wanted and several not in plurals and (old or len(word) > 3) and \
                    (several not in heads or several not in known):
                cells[several] = {"PL"}
                break
        else:
            # "nyumba" is both, "maisha, maoni" have a plural only.
            cells[word] = {"SG", "PL"} if word[0] == "n" else {"PL"} if word.startswith("ma") and word[2:] not in heads and len(word) > 4 else {"SG"}
        yield word, "N", set(), cells


# -------------------------------------------------------------------------------------------------------------------- Tagalog

VOWELS = "aeiou"


def first_syllable(root):
    """What the unfinished aspects repeat: "su" of "sulat", "ta" of "trabaho", "a" of "alis"."""
    onset = re.match("ng|ts|[^aeiou]?", root)[0]
    vowel = next((ch for ch in root if ch in VOWELS), "")
    return onset + vowel


def infixed(word, infix):
    if word[0] in VOWELS:
        return [infix + word]
    onset = "ng" if word.startswith("ng") else word[0]
    forms = [onset + infix + word[len(onset):]]
    if infix == "in" and word[0] in "lrwyh":
        # "niluto" beside "linuto".
        forms.append("ni" + word)
    return forms


def suffixed(root, ending):
    """"basa, basahin", "gawa, gawin", "inom, inumin", "lakad, lakarin": spelling does not show which; the ones that occur are kept."""
    if root[-1] in VOWELS:
        stem = root[:-1] + "u" if root[-1] == "o" else root
        return [stem + "h" + ending, stem + ending] if root[-1] != ending[0] else [stem + "h" + ending, stem[:-1] + ending]
    stems = [root]
    match = re.fullmatch("(.*)([oe])([^aeiou]+)", root)
    if match:
        stems.insert(0, match[1] + {"o": "u", "e": "i"}[match[2]] + match[3])
    if root[-1] == "d":
        stems += [s[:-1] + "r" for s in stems]
    return [s + ending for s in stems]


def joined_prefix(prefix, root):
    """"mag-aral": a hyphen between consonant and vowel; "mang" melts with the root: "mamili, manakit, mangahoy"."""
    if prefix[-1] not in VOWELS and root[0] in VOWELS and not prefix.endswith("ng"):
        return [prefix + "-" + root, prefix + root]
    return [prefix + root]


def melted(root):
    if root[0] in "pb":
        return "mam", "m" + root[1:]
    if root[0] in "tsd":
        return "man", "n" + root[1:]
    if root[0] == "k":
        return "mang", "ng" + root[1:]
    return None


def tagalog_classes(root):
    """[(name, focus, forms for infinitive, completive, progressive, contemplative)]; each place holds the possible spellings."""
    twice = first_syllable(root) + root
    result = [("um", "", infixed(root, "um"), infixed(root, "um"), infixed(twice, "um"), [twice])]
    for start, begun, focus in (("mag", "nag", ""), ("ma", "na", "?"), ("maka", "naka", "")):
        result.append((start, focus, joined_prefix(start, root), joined_prefix(begun, root), joined_prefix(begun, twice), joined_prefix(start, twice)))
    # Here the prefix repeats its last syllable: "nakakapagsulat", "nakikipag-usap", "nagpapaluto".
    for start, begun, going, coming in (("makapag", "nakapag", "nakakapag", "makakapag"), ("makipag", "nakipag", "nakikipag", "makikipag"), ("maki", "naki", "nakiki", "makiki"),
                                        ("maka", "naka", "nakaka", "makaka"), ("magpa", "nagpa", "nagpapa", "magpapa"), ("magka", "nagka", "nagkaka", "magkaka"),
                                        ("mapa", "napa", "napapa", "mapapa")):
        result.append((start + "2", "", *(joined_prefix(p, root) for p in (start, begun, going, coming))))
    nasal = melted(root)
    if nasal:
        start, rest = nasal
        syllable = rest[:2 if rest[1] == "g" and rest[0] == "n" else 1] + next((ch for ch in root if ch in VOWELS), "")
        result.append(("mang", "", [start[:2] + rest], ["na" + rest], ["na" + syllable + rest], ["ma" + syllable + rest]))
    else:
        result.append(("mang", "", ["mang" + root], ["nang" + root], ["nang" + twice], ["mang" + twice]))
    begun, going = infixed(root, "in"), infixed(twice, "in")
    result.append(("in", "OBJ", suffixed(root, "in"), begun, going, suffixed(twice, "in")))
    result.append(("an", "DIR", suffixed(root, "an"), [f for b in begun for f in suffixed(b, "an")], [f for b in going for f in suffixed(b, "an")], suffixed(twice, "an")))
    dash = "-" if root[0] in VOWELS else ""
    result.append(("i", "OBJ", ["i" + dash + root], [w for b in begun for w in ("i" + b, "i" + dash + b)], [w for b in going for w in ("i" + b, "i" + dash + b)], ["i" + dash + twice]))
    result.append(("ipa", "OBJ", ["ipa" + root], ["ipina" + root], ["ipinapa" + root, "ipina" + twice], ["ipapa" + root, "ipa" + twice]))
    result.append(("ipag", "BEN", joined_prefix("ipag", root), joined_prefix("ipinag", root), joined_prefix("ipinag", twice) + joined_prefix("ipinapag", root),
                   joined_prefix("ipag", twice) + joined_prefix("ipapag", root)))
    result.append(("ipang", "INS", joined_prefix("ipang", root), joined_prefix("ipinang", root), joined_prefix("ipinapang", root) + joined_prefix("ipinang", twice),
                   joined_prefix("ipapang", root) + joined_prefix("ipang", twice)))
    result.append(("ika", "CAUS", ["ika" + root], ["ikina" + root], ["ikina" + twice, "ikinaka" + root], ["ika" + twice, "ikaka" + root]))
    for start, begun, begun_twice, focus in (("pag", "pinag", "pinapag", "LOC"), ("pa", "pina", "pinapa", "LOC"), ("ka", "kina", "kinaka", "LOC")):
        result.append((start + "an", focus, *([f for w in words for f in suffixed(w, "an")] for words in (
            joined_prefix(start, root), joined_prefix(begun, root), joined_prefix(begun, twice) + joined_prefix(begun_twice, root), joined_prefix(start, twice)))))
    result.append(("pagin", "OBJ", [f for w in joined_prefix("pag", root) for f in suffixed(w, "in")], joined_prefix("pinag", root), joined_prefix("pinag", twice),
                   [f for w in joined_prefix("pag", twice) for f in suffixed(w, "in")]))
    result.append(("pain", "OBJ", suffixed("pa" + root, "in"), ["pina" + root], ["pina" + twice, "pinapa" + root], suffixed("pa" + twice, "in") + suffixed("papa" + root, "in")))
    result.append(("maan", "LOC", *([f for f in suffixed(w, "an")] for w in ("ma" + root, "na" + root, "na" + twice, "ma" + twice))))
    result.append(("mai", "OBJ", ["mai" + dash + root], ["nai" + dash + root], ["nai" + dash + twice], ["mai" + dash + twice]))
    result.append(("maipa", "OBJ", ["maipa" + root], ["naipa" + root], ["naipapa" + root], ["maipapa" + root]))
    return result


ASPECTS = ("NFIN", "COMPL", "PROG", "CONT")


def linked(word):
    """The linker melts with the word before it: "magandang bahay", "ibang araw", "bayang magiliw"."""
    return word + "ng" if word[-1] in VOWELS else word + "g" if word[-1] == "n" else None


def with_linker(cells, wanted):
    for surface, bundles in list(cells.items()):
        whole = linked(surface)
        if whole and whole in wanted and whole not in cells:
            cells[whole] = {joined([b, "LNK"]) for b in bundles if b != "UNSPEC"} or {"LNK"}
    return cells


def tagalog_annotated(wanted):
    """The training part of UD Tagalog NewsCrawl (CC BY-SA 4.0): {root}, {(form, root): {aspect;focus}}."""
    from more_sources import treebank_words
    aspects = {("Perf", "Ind"): "COMPL", ("Perf", "Pot"): "COMPL", ("Imp", "Ind"): "PROG", ("Imp", "Pot"): "CONT"}
    focus = {"Act": "", "Pass": "OBJ", "Lfoc": "DIR", "Bfoc": "BEN", "Cau": "CAUS"}
    counted = defaultdict(Counter)
    for surface, root, pos, _, given in treebank_words(DUMPS / "ud" / "tl_newscrawl-train.conllu"):
        aspect = aspects.get((given.get("Aspect"), given.get("Mood")))
        if pos == "V" and aspect and given.get("Voice") in focus and is_word(surface) and is_word(root) and given.get("Typo") != "Yes" and surface in wanted:
            counted[surface, root][joined([aspect, focus[given["Voice"]]])] += 1
    return counted


def tagalog_verbs(code, wanted):
    annotated = tagalog_annotated(wanted)
    by_form = defaultdict(Counter)
    for (surface, _), functions in annotated.items():
        by_form[surface].update(functions)
    roots = {root for _, root in annotated} | {w for w in headwords(code, "verb", "noun", "adj", "root") if w == w.lower()}
    explained = set()
    for root in sorted(roots):
        if len(root) < 3 or not is_word(root) or "-" in root or "'" in root or not any(ch in VOWELS for ch in root):
            continue
        for name, focus, *places in tagalog_classes(root):
            real = [[form for form in place if form in wanted] for place in places]
            found = {form for place in real for form in place} - {root}
            # Two of the four must occur; "ma-" alone is also how adjectives begin.
            if len([1 for place in real if set(place) - {root}]) < 2 or len(found) < 2:
                continue
            if name == "ma" and focus == "?":
                votes = Counter()
                for form in found:
                    for function, count in by_form[form].items():
                        votes["OBJ" if "OBJ" in function else ""] += count
                # Without a witness: what has an object verb of its own is done to somebody ("makuha"), the rest happens to oneself ("matulog").
                focus = votes.most_common(1)[0][0] if votes else "OBJ" if any(f in wanted for f in suffixed(root, "in")) else ""
            cells = defaultdict(set)
            for aspect, place, seen in zip(ASPECTS, places, real):
                for form in seen or place[:1]:
                    cells[form].add(joined([aspect, focus]))
            # What is done, as a noun: "paglikha" (creating), "pagtatanghal" (performing), "pananakop" (conquering).
            nouns = {"um": joined_prefix("pag", root), "mag": joined_prefix("pag", first_syllable(root) + root)}.get(name, [])
            if name == "mang":
                nouns = ["p" + form[1:] for form in real[3] or places[3]]
            for form in nouns:
                if form in wanted:
                    cells[form].add("NMLZ")
            explained |= set(cells)
            lemma = (real[0] or places[0])[0]
            for form in list(cells):
                sure = {f for f, count in by_form[form].items() if count >= 2 and count >= 0.2 * sum(by_form[form].values())}
                if sure and name in ("ma", "um", "mag"):
                    cells[form] |= {f for f in sure if f.split(";")[0] in {b.split(";")[0] for b in cells[form]}}
            yield lemma, "V", set(), with_linker(cells, wanted)
    # Irregular ones the annotators saw: "bigyan, binigyan", "sinabi, sabihin", "kinuha, kunin".
    rest = defaultdict(lambda: defaultdict(set))
    for (surface, root), functions in annotated.items():
        if sum(functions.values()) >= 2 and not any(set(f.split(";")) <= set(b.split(";")) for f in functions for b in ()):
            for function, count in functions.items():
                if count >= 2 or len(functions) == 1:
                    rest[root][surface].add(function)
    for root, cells in rest.items():
        if root in wanted:
            cells.setdefault(root, {"ROOT"})
            yield root, "V", set(), with_linker(dict(cells), wanted)


def tagalog_words(code, wanted):
    """
    Nouns have no number of their own; adjectives in "ma-" double a syllable in the plural ("magaganda") and have a superlative with "pinaka-".
    Both take the linker.
    """
    from more_sources import treebank_words
    counted = defaultdict(Counter)
    for surface, root, pos, _, given in treebank_words(DUMPS / "ud" / "tl_newscrawl-train.conllu"):
        if surface in wanted and is_word(surface) and surface.isascii() and not given.get("Aspect") and given.get("Typo") != "Yes":
            counted[surface][pos if pos != "V" else "ADJ" if surface.startswith("ma") else "-"] += 1
    # News texts are full of English ("school, time, official"), which belongs to the English dictionary.
    english, own = (second_sources.wordfreq(calibrate.ARCHIVE, listed) for listed in ("en", "fil"))
    counted = {w: c for w, c in counted.items() if own.get(w, 0) > 2 * english.get(w, 0)}
    adjectives = {w for w in headwords(code, "adj") if w == w.lower()} | {w for w, c in counted.items() if c["ADJ"] >= 2 and c["ADJ"] >= 0.3 * sum(c.values())}
    nouns = {w for w in headwords(code, "noun") if w == w.lower()} | {w for w, c in counted.items() if c["N"] >= 3 and c["N"] >= 0.5 * sum(c.values())}
    adjectives = {w for w in adjectives if not w.startswith(("pinaka", "napaka")) and not (w.endswith("ng") and (w[:-2] in adjectives or w[:-1] in adjectives))}
    several = {"ma" + first_syllable(w[2:]) + w[2:] for w in adjectives if w.startswith("ma") and len(w) > 4}
    for word in sorted(adjectives - (several - {w for w in several if "ma" + w[4:] not in adjectives})):
        cells = {word: {"POS"}}
        if word.startswith("ma") and len(word) > 4 and any(ch in VOWELS for ch in word[2:]):
            root = word[2:]
            both = "ma" + first_syllable(root) + root
            if both in wanted and both != word:
                cells = {word: {"POS;SG", "POS"}, both: {"POS;PL"}}
        for prefix, function in (("pinaka", "SPRL"), ("napaka", "INTS"), ("napaka", "INTS")):
            whole = prefix + (word[2:] if prefix == "napaka" and word.startswith("ma") else word)
            if whole in wanted:
                cells[whole] = {function}
        yield word, "ADJ", set(), with_linker(cells, wanted)
    for word in sorted(nouns):
        if word.endswith("ng") and (word[:-2] in nouns or word[:-1] in nouns):
            continue
        yield word, "N", set(), with_linker({word: {"SG"}}, wanted)
