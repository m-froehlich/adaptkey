# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): sources besides Wiktionary, and a second look at Wiktionary tables the generic reader cannot read.
#
#   python more_sources.py <code>             dumps/<code>/paradigms.tsv + the sources -> dumps/<code>/paradigms.tsv
#   python more_sources.py <code> --compare   only compares the sources with each other, writes nothing
#
# Runs after extract_forms.py. Which sources a language has is in SOURCES below:
#   wikidata    lexemes of Wikidata, CC0, split by wikidata_lexemes.py
#   lexicon     hrLex 1.3 and srLex 1.3 (Ljubesic, CLARIN.SI), CC BY-SA 4.0
#   sloleks     Sloleks 3.1 (Čibej et al., CLARIN.SI), CC BY-SA 4.0, prepared by sl/sloleks_forms.py
#   tezaurs     Tezaurs.lv 2026 (AiLab IMCS UL), CC BY-SA 4.0, prepared by lv/tezaurs_forms.py
#   malindo     MALINDO Morph 2024 (Nomoto et al.), CC BY 4.0
#   treebank    base forms and forms of the training part of Universal Dependencies treebanks under CC BY-SA 4.0 (Slovak SNK, Lithuanian ALKSNIS)
#   english_edition  the English Wiktionary, for languages whose main source is their own edition
#   *_tables    the Wiktionary dump once more: tables whose cells arrive there without their function, told by their place
#
# Joining: a paradigm of the new source extends the one that has the same base form, part of speech and gender and shares forms with it;
# otherwise it is a lexeme of its own. GROWTH then adds what follows from known forms without exception (declined participles and
# comparatives, negated verbs); treebank_check.py measures the result against sentences annotated by hand. A form with a known function loses the mark UNSPEC. The report says how far the sources agree.

import gzip
import json
import re
import sys
import unicodedata
from collections import Counter, defaultdict
from multiprocessing import Pool

import more_tables
import rule_tables
import word_forms
from extract_forms import CATEGORIES, Extractor, build_cache, bundle, chunks, is_word, load_config, merged, read_chunk, start_worker
from more_tables import DUMPS, joined, lines

GENDERS = CATEGORIES["gender"]

ITEMS = {
    "Q110786": "SG", "Q146786": "PL", "Q131105": "NOM", "Q146233": "GEN", "Q145599": "DAT", "Q146078": "ACC", "Q202142": "LOC", "Q192997": "INS",
    "Q185077": "VOC", "Q394253": "ELA", "Q950170": "TRL", "Q282031": "INE", "Q281954": "ADE", "Q156986": "ABL", "Q655020": "ALL",
    "Q474668": "ILL", "Q65262551": "ILL", "Q857325": "PRT", "Q319822": "ABE", "Q747019": "TER", "Q838581": "COMI", "Q148465": "ESS",
    "Q499327": "MASC", "Q1775415": "FEM", "Q1775461": "NEUT", "Q3482678": "POS", "Q14169499": "CMPR", "Q1817208": "SPRL",
    "Q27918551": "MASC;PL;VIR", "Q54152717": "NVIR;PL", "Q52943434": "MASC;INAN", "Q54020116": "MASC;ANIM", "Q51927507": "ANIM", "Q51927539": "INAN",
    "Q21714344": "1", "Q51929049": "2", "Q51929074": "3", "Q682111": "IND", "Q625581": "COND", "Q22716": "IMP", "Q7272884": "QUOT",
    "Q192613": "PRS", "Q1994301": "PST", "Q12547192": "PST", "Q501405": "FUT", "Q179230": "NFIN", "Q12360803": "GER", "Q548470": "NFIN",
    "Q10345583": "PTCP", "Q1478451": "NEG", "Q1509829": "IMPRS",
    # Malay and Indonesian: the possessor or object suffixes, the emphasising "-lah", the question suffix "-kah", the bare stem.
    "Q1317831": "ACT", "Q1194697": "PASS", "Q71470598": "PSS1", "Q71470837": "PSS2", "Q71470909": "PSS3", "Q3745428": "EMPH", "Q12021746": "INT",
    "Q111029": "ROOT", "Q106644026": "",
}
ITEM_POS = {"Q1084": "N", "Q147276": "PROPN", "Q34698": "ADJ", "Q24905": "V", "Q36224": "PRO", "Q63116": "NUM"}


# ---------------------------------------------------------------------------------------------------------------------- Wikidata

def estonian(pos, features):
    """The names Wiktionary's Estonian tables use for the same functions."""
    if pos == "V":
        if "NFIN" in features and not features & CATEGORIES["case"] and "SUPINE" in features:
            features = features | {"NOM"}
        if "IMPRS" in features and features & {"NFIN", "PTCP"}:
            features = features - {"IMPRS"} | {"PASS"}
        if not features & {"IMPRS", "NEG", "NFIN", "PTCP", "GER", "QUOT", "1", "2", "3"} and features & {"COND", "IMP"}:
            # "tuleks" and "tulgu" serve every person, first of all the third.
            features = features | {"3", "SG"}
        if "ACT" in features and "PTCP" not in features:
            features = features - {"ACT"}
    elif pos in ("ADJ",) and not features & {"CMPR", "SPRL"}:
        features = features | {"POS"}
    return features - {"SUPINE"}


def slovak(pos, features):
    if pos == "ADJ":
        if not features & CATEGORIES["degree"]:
            features = features | {"POS"}
        if "NVIR" in features:
            features = features - GENDERS
        if "PL" in features and "VIR" not in features:
            features = features - GENDERS
    return features


def wikidata(code, wanted):
    adapt = {"et": estonian, "sk": slovak}.get(code, lambda pos, features: features)
    malay = code in ("id", "ms")
    for line in lines(DUMPS / code / "wikidata.jsonl.gz"):
        entry = json.loads(line)
        pos = ITEM_POS.get(entry["pos"])
        lemma = entry["lemma"]
        if not pos or not is_word(lemma):
            continue
        cells = defaultdict(set)
        for surface, items in entry["forms"]:
            if not is_word(surface) or any(item not in ITEMS for item in items):
                continue
            features = {f for item in items for f in ITEMS[item].split(";") if f}
            if "Q548470" in items:
                features.add("SUPINE")
            if malay:
                if not features & {"ACT", "PASS", "ROOT", "PSS1", "PSS2", "PSS3"} or features & {"EMPH", "INT"} and features & {"PSS1", "PSS2", "PSS3"}:
                    continue
            features = adapt(pos, features)
            if features:
                cells[surface].add(bundle(features))
        if malay and cells and lemma not in cells:
            cells[lemma].add("NFIN" if pos == "V" else "SG")
        if cells:
            yield lemma, pos, set(), cells


# --------------------------------------------------------------------------------------------------- Croatian, Bosnian, Serbian

CASE = {"n": "NOM", "g": "GEN", "d": "DAT", "a": "ACC", "v": "VOC", "l": "LOC", "i": "INS"}
GENDER = {"m": "MASC", "f": "FEM", "n": "NEUT"}
NUMBER = {"s": "SG", "p": "PL"}
# So many times more common in the sister language: a word of that language.
FOREIGN = 5
# English words in Latin letters ("jazz", "full"); Serbian itself doubles a consonant only where a prefix meets the stem ("vannastavni").
ENGLISH = re.compile("[qwxy]|(?<!^va)nn|bb|cc|ff|gg|kk|ll|mm|pp|rr|ss|tt|zz")
DEGREE = {"p": "POS", "c": "CMPR", "s": "SPRL"}
LATIN = str.maketrans("abvgdđežzijklmnoprstćufhcčš", "абвгдђежзијклмнопрстћуфхцчш")


def cyrillic(word):
    low = word_forms.lower(word).replace("dž", "џ").replace("lj", "љ").replace("nj", "њ").translate(LATIN)
    return low[0].upper() + low[1:] if word[0].isupper() else low


def multext(tag, surface):
    """(part of speech, inherent features, bundle) of a MULTEXT-East tag, or None."""
    kind = tag[0]
    if kind == "N":
        case = {CASE[tag[4]], NUMBER[tag[3]]}
        return ("PROPN" if tag[1] == "p" else "N"), {GENDER[tag[2]]}, bundle(case)
    if kind == "A" and tag[1] in "gsp":
        features = {CASE[tag[5]], GENDER[tag[3]], NUMBER[tag[4]]}
        if tag[1] == "p":
            features |= {"PTCP", "PASS"}
        else:
            features.add(DEGREE[tag[2]])
        if tag[6:7] == "y" and tag[2] == "p":
            features.add("DEF")
        if tag[7:8] and tag[7] in "yn":
            features.add("ANIM" if tag[7] == "y" else "INAN")
        return ("V" if tag[1] == "p" else "ADJ"), set(), bundle(features)
    if kind == "V":
        form = tag[2]
        if form == "n":
            return "V", set(), "NFIN"
        if form == "p":
            return "V", set(), bundle({"PTCP", "PST", "ACT", GENDER[tag[5]], NUMBER[tag[4]]})
        tense = {"r": {"IND", "PRS"}, "f": {"IND", "FUT"}, "a": {"IND", "AOR"}, "e": {"IND", "IPFV"}, "m": {"IMP"}}[form]
        return "V", set(), bundle(tense | {tag[3], NUMBER[tag[4]]})
    if tag.startswith("Mlo") and len(tag) >= 6:
        return "ADJ", set(), bundle({"POS", CASE[tag[5]], GENDER[tag[3]], NUMBER[tag[4]]})
    if tag == "Rr":
        return "V", set(), bundle({"CONV", "PRS" if surface.endswith("ći") else "PST"})
    return None


def sister_words(serbian):
    """
    What the two lexicons say about each other's words, from the counts in their corpora: the forms used as something else than
    a name, and those that belong to the other language ("листопада" is Croatian, "decembra" Serbian).
    """
    rates = {}
    ordinary = set()
    for path in ("hr/hrLex_v1.3.gz", "sr/srLex_v1.3.gz"):
        rate = rates[path[:2]] = defaultdict(float)
        for line in lines(DUMPS / path):
            surface, _, tag, _, _, _, count, share = line.split("\t")
            if tag[:2] != "Np" and count != "0" and is_word(surface) and surface == word_forms.lower(surface):
                ordinary.add(surface)
                rate[surface] += float(share)
    own, other = (rates["sr"], rates["hr"]) if serbian else (rates["hr"], rates["sr"])
    foreign = {word for word, share in other.items() if share > FOREIGN * own.get(word, 0)}
    write = cyrillic if serbian else lambda word: word
    return {write(word) for word in ordinary}, {write(word) for word in foreign}


def lexicon(code, wanted):
    """
    hrLex for Croatian and Bosnian, srLex for Serbian (put into Cyrillic; the "je" spellings it lists beside "e" are left out). Both
    lexicons are partly generated: aorist, imperfect and whole words that occur nowhere in their corpora (count 0) stay out.
    """
    serbian = code == "sr"
    found = defaultdict(lambda: defaultdict(set))
    totals = Counter()
    write = cyrillic if serbian else lambda word: word
    path = DUMPS / ("sr/srLex_v1.3.gz" if serbian else "hr/hrLex_v1.3.gz")
    # Not only the base form: that of "poljoprivredni" may be too rare for the dictionary.
    usual = set()
    for line in lines(path):
        surface, lemma, tag, _ = line.split("\t", 3)
        if word_forms.lower(write(surface)) in wanted:
            usual.add((lemma, tag[0]))
    for line in lines(path):
        surface, lemma, tag, _, _, _, count, _ = line.split("\t")
        if tag[0] not in "NAVRM" or "â" in surface or not is_word(surface) or not is_word(lemma):
            continue
        if serbian and (ENGLISH.search(word_forms.lower(surface)) or ENGLISH.search(word_forms.lower(lemma))):
            continue
        low = write(lemma)
        if (lemma, tag[0]) not in usual:
            continue
        read = multext(tag, surface)
        if not read or count == "0" and (tag[0] == "V" and tag[2] in "ae" or tag == "Rr"):
            continue
        pos, inherent, features = read
        key = low, pos, tuple(inherent)
        if tag[0] == "V" and surface.startswith(("ni", "ne")) and not lemma.startswith(("ni", "ne")):
            features = joined([features, "NEG"])
        found[key][write(surface)].add(features)
        totals[key] += int(count)
    for (lemma, pos, inherent), cells in found.items():
        if totals[lemma, pos, inherent]:
            if serbian:
                cells = {s: b for s, b in cells.items() if not any(s[:m.start()] + "е" + s[m.end():] in cells for m in re.finditer("и?је|је", s))}
            yield lemma, pos, set(inherent), cells


# -------------------------------------------------------------------------------------------------------------------- Slovenian

def sloleks(code, wanted):
    """
    The reference lexicon of Slovenian, one entry per word. Words its corpus does not have at all stay out; entries with the same base form
    and gender ("biti" as a full and as an auxiliary verb) become one, since the app asks for a form of the word, not for its use.
    """
    found = defaultdict(lambda: defaultdict(set))
    totals = Counter()
    for line in lines(DUMPS / code / "sloleks.tsv.gz"):
        lemma, pos, gender, _, *forms = line.rstrip("\n").split("\t")
        if pos not in ("N", "PROPN", "ADJ", "V", "PRO", "NUM"):
            continue
        cells = [form.split("=") for form in forms if form]
        # Not only the base form: "rojsten" is hardly ever written, "rojstni" (birth-) every day.
        if not any(word_forms.lower(surface) in wanted for surface, _, _ in cells):
            continue
        key = lemma, pos, gender
        for surface, features, count in cells:
            found[key][surface].add(features)
            totals[key] += int(count)
    for (lemma, pos, gender), cells in found.items():
        if totals[lemma, pos, gender]:
            yield lemma, pos, {gender} if gender else set(), cells


# ---------------------------------------------------------------------------------------------------------------------- Latvian

LATVIAN = {
    "Locījums:Nominatīvs": "NOM", "Locījums:Ģenitīvs": "GEN", "Locījums:Datīvs": "DAT", "Locījums:Akuzatīvs": "ACC", "Locījums:Lokatīvs": "LOC",
    "Locījums:Vokatīvs": "VOC", "Skaitlis:Vienskaitlis": "SG", "Skaitlis:Daudzskaitlis": "PL", "Dzimte:Vīriešu": "MASC", "Dzimte:Sieviešu": "FEM",
    "Noteiktība:Noteiktā": "DEF", "Noteiktība:Nenoteiktā": "INDF", "Pakāpe:Pamata": "POS", "Pakāpe:Pārākā": "CMPR", "Pakāpe:Vispārākā": "SPRL",
    "Izteiksme:Nenoteiksme": "NFIN", "Izteiksme:Īstenības": "IND", "Izteiksme:Pavēles": "IMP", "Izteiksme:Vēlējuma": "COND", "Izteiksme:Vajadzības": "DEB",
    "Izteiksme:Atstāstījuma": "QUOT", "Izteiksme:Vajadzības, atstāstījuma paveids": "DEB;QUOT", "Izteiksme:Divdabis": "PTCP",
    "Laiks:Tagadne": "PRS", "Laiks:Pagātne": "PST", "Laiks:Nākotne": "FUT", "Persona:1": "1", "Persona:2": "2", "Persona:3": "3",
    "Kārta:Ciešamā": "PASS", "Noliegums:Jā": "NEG",
}
LATVIAN_POS = {"Lietvārds": "N", "Īpašības vārds": "ADJ", "Darbības vārds": "V", "Skaitļa vārds": "NUM", "Vietniekvārds": "PRO"}


def tezaurs(code, wanted):
    """The negated twin of every verb form ("neiet") is kept, that of an adjective is a word of its own."""
    for line in lines(DUMPS / "lv" / "tezaurs.tsv.gz"):
        lemma, own, *rest = line.split("\t")
        pos = LATVIAN_POS.get(dict(p.split(":", 1) for p in own.split("|") if ":" in p).get("Vārdšķira"))
        if not pos or not is_word(lemma) or word_forms.lower(lemma) not in wanted:
            continue
        if pos == "N" and lemma[0].isupper():
            pos = "PROPN"
        cells = defaultdict(set)
        for cell in rest:
            surface, properties = cell.split("=", 1)
            pairs = properties.split("|")
            if not is_word(surface) or pos != "V" and "Noliegums:Jā" in pairs:
                continue
            features = {f for pair in pairs for f in LATVIAN.get(pair, "").split(";") if f}
            if pos == "N" or pos == "PROPN":
                features -= GENDERS
            if pos in ("N", "PROPN", "NUM", "PRO"):
                features -= {"POS", "DEF", "INDF"}
            if "PTCP" in features:
                features -= {"POS"}
                if "NEG" in features and features & {"CMPR", "SPRL"}:
                    continue
                if not features & {"PASS"} and features & {"PRS", "PST"}:
                    features.add("ACT")
                if not features & CATEGORIES["case"]:
                    features = features - {"PTCP"} | {"CONV"}
            if "3" in features and not features & {"SG", "PL"}:
                cells[surface].update(bundle(features | {number}) for number in ("SG", "PL"))
            elif features:
                cells[surface].add(bundle(features))
        gender = {LATVIAN[p] for p in own.split("|") if p.startswith("Dzimte:") and p in LATVIAN} if pos in ("N", "PROPN") else set()
        if cells:
            yield lemma, pos, gender, cells


# ------------------------------------------------------------------------------------------------------------- Malay, Indonesian

CLITICS = {"dia": "PSS3", "Dia": "PSS3", "aku": "PSS1", "kamu": "PSS2", "engkau": "PSS2", "lah": "EMPH", "kah": "INT", "pun": "PUN"}


def malindo(code, wanted):
    """Every line is one form with its affixes and its base form, "pelajarannya" to "pelajaran+dia"."""
    tags = {}
    with open(DUMPS / code / "dict_start.tsv", encoding="utf-8") as rows:
        for row in (line.rstrip("\n").split("\t") for line in rows):
            tags[word_forms.lower(row[0])] = set(row[2].split(",")) if len(row) > 2 else set()
    found = defaultdict(lambda: defaultdict(set))
    verbs = set()
    # The part collected from the web has misspellings ("meletakan"); a base form counts only if a printed dictionary has it.
    with open(DUMPS / "ms" / "malindo_dic_2024.tsv", encoding="utf-8") as rows:
        printed = {row[2] for row in (line.split("\t") for line in rows) if row[7] == "Kamus"}
    with open(DUMPS / "ms" / "malindo_dic_2024.tsv", encoding="utf-8") as rows:
        for row in rows:
            _, _, surface, prefix, suffix, circumfix, doubled, source, _, lemma = row.rstrip("\n").split("\t")
            if source not in ("Kamus", "Leipzig") or doubled != "0" or surface != word_forms.lower(surface) or not is_word(surface):
                continue
            for whole in lemma.split("@"):
                parts = [part for part in whole.split("+")]
                clitics = {CLITICS[p] for p in parts if p in CLITICS} if len(parts) > 1 else set()
                base = [p for p in parts if p not in CLITICS] if len(parts) > 1 else parts
                if len(base) != 1 or not is_word(base[0]) or base[0] not in wanted or base[0] not in printed or len(clitics & {"PSS1", "PSS2", "PSS3"}) > 1:
                    continue
                first = prefix.split("+")[0]
                affixes = set(prefix.split("+") + suffix.split("+"))
                if affixes & {"N-", "-in", "ke-", "-Nya", "nge-"} or first not in ("0", "meN-", "di-", "ku-", "kau-") and not clitics and surface != base[0]:
                    continue
                features = {"meN-": {"ACT"}, "di-": {"PASS"}, "ku-": {"PASS", "1"}, "kau-": {"PASS", "2"}}.get(first, {"BASE"} if surface != base[0] else {"SG"})
                if first in ("di-", "ku-", "kau-", "meN-") or "@" in lemma or features == {"BASE"} and not clitics:
                    verbs.add(base[0])
                found[base[0]][surface].add(bundle(features | clitics))
    for lemma, cells in found.items():
        own = tags.get(lemma, set())
        pos = "V" if lemma in verbs or "VERB" in own else "ADJ" if own == {"ADJECTIVE"} else "N"
        if len(cells) < 2 and lemma in cells:
            continue
        cells = {s: {b if pos == "V" else bundle(set(b.split(";")) - {"BASE", "ACT"}) or "SG" for b in bs} for s, bs in cells.items()}
        if pos == "V" and lemma in cells:
            cells[lemma] = {"NFIN" if b == "SG" else b for b in cells[lemma]}
        yield lemma, pos, set(), cells


# ------------------------------------------------------------------------------------------------------ Wiktionary, second look

def entries(code):
    return (json.loads(line) for line in lines(DUMPS / code / "entries.jsonl.gz"))


def without_inner_stress(word):
    return unicodedata.normalize("NFC", "".join(ch for ch in unicodedata.normalize("NFD", word[:-1]) if ch not in "\u0300\u0301")) + word[-1:]


def english_edition(code, wanted):
    """
    What the English Wiktionary says about a language whose own edition is the main source. An own edition prints short tables and
    leaves out every form that looks like the headword; the English one prints all of them. "english" in the language's config
    holds what its tags need.
    """
    folder = DUMPS / code / "en"
    own = load_config(code)
    config = merged(json.loads((word_forms.BASE / "forms_common.json").read_text(encoding="utf-8")),
                    {**{key: own[key] for key in ("lang_code", "strip_accents", "script") if key in own}, **own.get("english", {})})
    cache = folder / "entries.jsonl.gz"
    if not cache.exists():
        folder.mkdir(exist_ok=True)
        build_cache([DUMPS / code / f"{code}-en-extract.jsonl.gz"], cache, own["lang_code"])
    dropped = Counter()
    samples = defaultdict(list)
    with Pool(4, start_worker, (config,)) as pool:
        for lexemes, part, texts in pool.imap(read_chunk, chunks(cache)):
            dropped.update(part)
            for reason, words in texts.items():
                samples[reason] = (samples[reason] + words)[:6]
            for lemma, pos, features, cells in lexemes:
                if code == "tr" and pos == "V":
                    # The verb tables name the wrong person; more_tables.turkish_verbs() does it better.
                    continue
                if code == "it":
                    # "dànno" shows where the stress is; only on the last letter it belongs to the spelling ("parlò").
                    lemma = without_inner_stress(lemma)
                    stressed, cells = cells, defaultdict(set)
                    for surface, bundles in stressed.items():
                        cells[without_inner_stress(surface)] |= bundles
                # Old spellings ("работаетъ") are of no use on a keyboard.
                cells = {s: usual for s, usual in ((s, {b for b in bundles if "*ARCH" not in b}) for s, bundles in cells.items()) if usual}
                if cells:
                    yield lemma, pos, {f for f in features.split(";") if f}, cells
    (folder / "extract_report.txt").write_text("".join(f"{n}\t{reason}\t{' / '.join(samples[reason])}\n" for reason, n in dropped.most_common()), encoding="utf-8")


SLOVAK_CASES = {"nominative": "NOM", "genitive": "GEN", "dative": "DAT", "accusative": "ACC", "locative": "LOC", "instrumental": "INS"}


def slovak_noun(entry):
    """
    Slovak noun tables arrive as a plain list in which every form stands only once: "nominative voda vody genitive vôd ..." A
    missing form is therefore one that came before. Which one follows from the declension; where that is open, nothing is said.
    """
    texts = [form["form"] for form in entry["forms"] if not form.get("tags")]
    if texts[:2] != ["singular", "plural"] or "nominative" not in texts:
        return None
    table, case = {}, None
    for text in texts[2:]:
        if text in SLOVAK_CASES:
            case = SLOVAK_CASES[text]
            table[case] = []
        elif case:
            table[case].append(text)
    if len(table) != 6 or len(table["NOM"]) < 2 or not all(is_word(w) for words in table.values() for w in words):
        return None
    singular = {"NOM": table["NOM"][:1]}
    plural = {"NOM": table["NOM"][1:]}
    lemma = singular["NOM"][0]
    neuter = lemma[-1] in "oeé" or lemma.endswith(("ie", "ia")) and not lemma.endswith("cia") and plural["NOM"][0][-1] in "áa"
    genitive = table["GEN"]
    feminine = not neuter and (lemma[-1] in "aáe" and plural["NOM"][0][-1] in "yeé" or lemma[-1] not in "aeouyáéíóúý" and len(genitive) < 2)
    if feminine or neuter and len(genitive) == 1 and not genitive[0].endswith(("a", "u")):
        if len(genitive) == 1:
            singular["GEN"], plural["GEN"] = plural["NOM"][:1], genitive
        elif len(genitive) >= 2:
            singular["GEN"], plural["GEN"] = genitive[:1], genitive[1:]
        else:
            return None
    elif len(genitive) >= 2:
        ending = [w for w in genitive if w.endswith(("ov", "í"))] or genitive[-1:]
        plural["GEN"], singular["GEN"] = ending, [w for w in genitive if w not in ending]
    else:
        return None
    if not singular["GEN"]:
        return None
    if feminine and lemma[-1] in "aáe" and lemma[-1] != "a" and len(genitive) < 1:
        return None

    def halves(words, mark):
        return [w for w in words if not w.endswith(mark)], [w for w in words if w.endswith(mark)]

    singular["DAT"], plural["DAT"] = halves(table["DAT"], "m")
    singular["DAT"] = singular["DAT"] or singular["GEN"][:1]
    singular["LOC"], plural["LOC"] = halves(table["LOC"], "ch")
    singular["LOC"] = singular["LOC"] or [w for w in genitive if lemma.endswith("ie") and w == lemma[:-2] + "í"] or singular["DAT"]
    singular["INS"], plural["INS"] = [w for w in table["INS"] if w.endswith(("m", "ou"))], [w for w in table["INS"] if not w.endswith(("m", "ou"))]
    if not singular["INS"] and plural["DAT"] and not feminine and plural["DAT"][0].endswith("om"):
        singular["INS"] = plural["DAT"][:1]
    accusative = table["ACC"]
    # Only an animate masculine takes its accusative from the genitive; its plural then ends in "-i", "-ia" or "-ovia".
    animate = not feminine and not neuter and plural["NOM"][0].endswith(("i", "ia", "ovia")) and lemma[-1] not in "eo"
    if not accusative:
        if feminine and lemma[-1] == "a":
            return None
        # "stroj, stroja, stroje" (a thing) and "šimpanz, šimpanza, šimpanzy" (an animal) look alike here.
        if animate or feminine or neuter or not singular["GEN"][0].endswith("a"):
            singular["ACC"] = singular["GEN"] if animate else singular["NOM"]
        plural["ACC"] = plural["GEN"] if animate else plural["NOM"][:1]
    elif len(accusative) == 1 and accusative[0].endswith(("u", "ú")) and feminine:
        singular["ACC"], plural["ACC"] = accusative, plural["NOM"][:1]
    cells = defaultdict(set)
    for number, cases in (("SG", singular), ("PL", plural)):
        for name, words in cases.items():
            for word in words:
                cells[word].add(f"{name};{number}")
    return cells


SLOVAK_ENDINGS = [("lo", "NEUT", "SG"), ("la", "FEM", "SG"), ("li", "", "PL"), ("l", "MASC", "SG")]


def slovak_tables(code, wanted):
    for entry in entries(code):
        lemma = entry["word"]
        if not is_word(lemma):
            continue
        if entry["pos"] in ("noun", "name"):
            cells = slovak_noun(entry)
            if cells:
                yield lemma, "N" if entry["pos"] == "noun" else "PROPN", set(), cells
        elif entry["pos"] == "verb":
            cells = defaultdict(set)
            for form in entry["forms"]:
                # The column heads of the past tense are shifted by one; the endings are not.
                word, tags = form["form"], set(form.get("tags", []))
                if is_word(word) and {"past", "indicative"} <= tags and "perfect" not in tags:
                    for ending, gender, number in SLOVAK_ENDINGS:
                        if word.endswith(ending):
                            cells[word].add(joined(["PTCP;PST;ACT", gender, number]))
                            break
            if cells:
                yield lemma, "V", set(), cells


LITHUANIAN = ["IND;PRS", "IND;PST", "FREQ;IND;PST", "IND;FUT", "COND", "IMP"]


def softened(stem):
    return stem[:-1] + "č" if stem.endswith("t") else stem[:-1] + "dž" if stem.endswith("d") else stem


def hardened(stem):
    return stem[:-1] + "t" if stem.endswith("č") else stem[:-2] + "d" if stem.endswith("dž") else stem


def conjugated(infinitive, present, past):
    """
    A Lithuanian verb follows from its three principal parts: "abejoti, abejoja, abejojo". Compared with the 600 tables Wiktionary
    prints in full; left out is what does not follow for certain, such as the shortened third person of the future.
    """
    cells = defaultdict(set)
    if infinitive == "būti" or (present or "").endswith("si") or (past or "").endswith("si"):
        return cells

    def add(tense, stem, endings):
        for person, texts in zip(("1;SG", "2;SG", "1;PL", "2;PL"), endings):
            for text in texts.split("/"):
                cells[stem + text].add(joined([tense, person]))

    def personal(tense, third):
        stem = third[:-1]
        if third.endswith("ia"):
            stem = third[:-2]
            cells[softened(stem) + "iu"].add(joined([tense, "1;SG"]))
            cells[hardened(stem) + "i"].add(joined([tense, "2;SG"]))
            for person, texts in (("1;PL", ("iame", "iam")), ("2;PL", ("iate", "iat"))):
                for text in texts:
                    cells[stem + text].add(joined([tense, person]))
        elif third.endswith("a"):
            add(tense, stem, ("u", "i", "ame/am", "ate/at"))
        elif third.endswith("o"):
            add(tense, stem, ("au", "ai", "ome/om", "ote/ot"))
        elif third.endswith("i"):
            cells[softened(stem) + "iu"].add(joined([tense, "1;SG"]))
            for person, texts in (("2;SG", ("i",)), ("1;PL", ("ime", "im")), ("2;PL", ("ite", "it"))):
                for text in texts:
                    cells[stem + text].add(joined([tense, person]))
        elif third.endswith("ė"):
            cells[softened(stem) + "iau"].add(joined([tense, "1;SG"]))
            for person, texts in (("2;SG", ("ei",)), ("1;PL", ("ėme", "ėm")), ("2;PL", ("ėte", "ėt"))):
                for text in texts:
                    cells[stem + text].add(joined([tense, person]))
        else:
            return
        cells[third].add(joined([tense, "3"]))

    if present:
        personal("IND;PRS", present)
    if past:
        personal("IND;PST", past)
    stem = infinitive[:-2]
    add("FREQ;IND;PST", stem, ("davau", "davai", "davome/davom", "davote/davot"))
    cells[stem + "davo"].add("IND;PST;3;FREQ")
    future = stem[:-1] + "š" if stem[-1] in "šž" else stem[:-1] + "s" if stem[-1] in "sz" else stem + "s"
    add("IND;FUT", future, ("iu", "i", "ime/im", "ite/it"))
    add("COND", stem, ("čiau", "tum/tumei", "tume/tumėme/tumėm", "tumėte/tumėt"))
    cells[stem + "tų"].add("COND;3")
    cells[stem + "tas"].add("PTCP;PASS;PST")
    if present:
        cells[present + "mas"].add("PTCP;PASS;PRS")
        cells[present[:-1] + ("intis" if present.endswith("i") else "antis")].add("PTCP;PRS;ACT")
    if past:
        cells[past[:-1] + "ęs"].add("PTCP;PST;ACT")
        if past.endswith("o"):
            cells[past[:-1] + "us"].add("PTCP;CONV;PST;HALF")
    imperative = stem[:-1] if stem[-1] in "kg" else stem
    for person, texts in (("2;SG", ("k", "ki") if imperative == stem else ("k",)), ("1;PL", ("kime", "kim")), ("2;PL", ("kite", "kit"))):
        for text in texts:
            cells[imperative + text].add(joined(["IMP", person]))
    return cells


def lithuanian_tables(code, wanted):
    """
    Verb tables: six blocks of one tense each, every one closed by the third person plural. Some tables contradict the principal
    parts printed above them; those are left out. Verbs without a table are conjugated from their principal parts.
    """
    plain = Extractor(load_config(code)).plain
    seen = set()
    for entry in entries(code):
        if entry["pos"] != "verb":
            continue
        lemma = plain(entry["word"])
        blocks, block, closing = [], [], False
        parts = {}
        for form in entry["forms"]:
            tags = set(form.get("tags", []))
            if tags in ({"present", "third-person"}, {"past", "third-person"}):
                parts["PRS" if "present" in tags else "PST"] = plain(form["form"])
            if "error-unrecognized-form" not in tags:
                continue
            third = {"plural", "third-person"} <= tags
            if closing and not third:
                blocks.append(block)
                block = []
            closing = third
            block.append((plain(form["form"]), tags))
        blocks.append(block)
        cells = defaultdict(set)
        for tense, block in zip(LITHUANIAN, blocks if len(blocks) == 6 else []):
            second = False
            for word, tags in block:
                if "second-person" in tags:
                    second = True
                    person = "2;PL" if "plural" in tags else "2;SG"
                elif "third-person" in tags:
                    person = "3"
                elif not second and tense != "IMP":
                    person = "1;SG"
                else:
                    person = "1;PL" if word.endswith(("me", "m", "mės")) else "3"
                if is_word(word):
                    cells[word].add(joined([tense, person]))
        sound = cells and all(joined(["IND", tense, "3"]) in cells.get(word, ()) for tense, word in parts.items())
        if not sound and lemma.endswith("ti") and len(lemma) > 3 and all(is_word(w) for w in parts.values()):
            cells = conjugated(lemma, parts.get("PRS"), parts.get("PST")) if parts else {}
        if cells and lemma not in seen:
            seen.add(lemma)
            yield lemma, "V", set(), cells


# Tagalog: what the verb puts into focus, and the three aspects beside the base form.
FOCUS = [("objective", "OBJ"), ("locative", "LOC"), ("benefactive", "BEN"), ("directional", "DIR"), ("causative", "CAUS"), ("instrumental", "INS")]


def tagalog_tables(code, wanted):
    """Every row of a verb table is infinitive, completive, progressive, contemplative; only some cells arrive with their name."""
    plain = Extractor(load_config(code)).plain
    for entry in entries(code):
        if entry["pos"] != "verb":
            continue
        cells = defaultdict(set)
        lemma = plain(entry["word"])
        state = focus = None
        for form in entry["forms"]:
            word, tags = plain(form["form"]).strip("⁠"), set(form.get("tags", []))
            if "Baybayin" in tags or tags & {"table-tags", "inflection-template", "canonical", "alternative"}:
                state = None
                continue
            named = {"completive": "COMPL", "progressive": "PROG", "contemplative": "CONT"}
            direct = [name for tag, name in named.items() if tag in tags]
            own = next((name for tag, name in FOCUS if tag in tags), "")
            if "infinitive" in tags:
                # Without a named focus only the row of the word itself is certain.
                state, focus = ("NFIN", own) if own or word == lemma else (None, None)
            elif own != focus or tags & {"dialectal", "formal", "rare", "emphatic"}:
                if not direct:
                    continue
                state = direct[0]
            elif direct:
                state = direct[0]
            elif state == "NFIN":
                state = "COMPL"
            elif state == "PROG":
                state = "CONT"
            else:
                state = None
            if state and is_word(word) and not tags & {"dialectal", "rare"}:
                cells[word].add(joined([state, own]))
        if len(cells) > 1:
            yield lemma, "V", set(), cells


# --------------------------------------------------------------------------------------------------------------------- treebanks

TREEBANK_POS = {"NOUN": "N", "ADJ": "ADJ", "VERB": "V"}
TREEBANK_VALUES = {
    "Case": {"Nom": "NOM", "Gen": "GEN", "Dat": "DAT", "Acc": "ACC", "Voc": "VOC", "Ins": "INS", "Loc": "LOC", "Par": "PRT", "Ine": "INE",
             "Ela": "ELA", "Ill": "ILL", "Add": "ILL", "Ade": "ADE", "All": "ALL", "Abl": "ABL", "Ess": "ESS", "Tra": "TRL", "Abe": "ABE", "Com": "COMI", "Ter": "TER"},
    "Number": {"Sing": "SG", "Plur": "PL", "Dual": "DU"},
    "Person": {"1": "1", "2": "2", "3": "3"},
    "Tense": {"Pres": "PRS", "Past": "PST", "Fut": "FUT"},
    "Mood": {"Ind": "IND", "Imp": "IMP", "Cnd": "COND"},
    "VerbForm": {"Inf": "NFIN", "Part": "PTCP"},
    "Degree": {"Pos": "POS", "Cmp": "CMPR", "Sup": "SPRL"},
    "Gender": {"Masc": "MASC", "Fem": "FEM", "Neut": "NEUT"},
    "Voice": {"Act": "ACT", "Pass": "PASS"},
    "Polarity": {"Neg": "NEG"},
}


def treebank_words(path):
    """(surface, base form, part of speech, features, the annotation itself) of every noun, adjective and verb, in lower case."""
    with open(path, encoding="utf-8") as rows:
        for row in rows:
            parts = row.rstrip("\n").split("\t")
            if len(parts) < 6 or parts[3] not in TREEBANK_POS:
                continue
            given = dict(f.split("=") for f in parts[5].split("|") if "=" in f)
            features = {TREEBANK_VALUES[k][v] for k, v in given.items() if v in TREEBANK_VALUES.get(k, ())}
            # Estonian base forms show their joints: "kesk_kool", "puudu=mine".
            lemma = word_forms.lower(parts[2])
            yield word_forms.lower(parts[1]), re.sub("(?<=.)[_=](?=.)", "", lemma) if path.name.startswith("et_") else lemma, TREEBANK_POS[parts[3]], features, given


def treebank(code, wanted):
    """Only words the dictionary or wordfreq have too, since even careful texts contain misspellings."""
    found = defaultdict(lambda: defaultdict(set))
    genders = defaultdict(set)
    for path in sorted((DUMPS / "ud").glob(f"{code}_*-train.conllu")):
        for surface, lemma, pos, features, given in treebank_words(path):
            if surface not in wanted or not is_word(surface) or not is_word(lemma) or given.get("Typo") == "Yes":
                continue
            if pos == "N":
                genders[lemma] |= features & GENDERS
                features = features & (CATEGORIES["case"] | CATEGORIES["number"])
            if pos == "V":
                if given.get("VerbForm") in ("Conv", "Ger", "Sup", "Vnoun") or given.get("Reflex") == "Yes":
                    features = {"UNSPEC"}
                elif "PTCP" in features:
                    features = features - {"1", "2", "3", "IND", "POS"} | ({"PST", "ACT"} if code == "sk" and "PASS" not in features and "PST" in features else set())
                elif "NFIN" in features:
                    features = features & {"NFIN", "NEG"}
                else:
                    features = features - GENDERS - {"ACT", "PASS"}
            if code == "sk" and pos == "ADJ" and "PL" in features:
                features = features - GENDERS
            found[lemma, pos][surface].add(bundle(features) if features else "UNSPEC")
    for (lemma, pos), cells in found.items():
        cells.setdefault(lemma, {"NFIN"} if pos == "V" else {"NOM;SG"} if pos == "N" else {"POS;NOM;MASC;SG"})
        yield lemma, pos, genders[lemma] if len(genders[lemma]) == 1 else set(), cells


# ----------------------------------------------------------------------------------------------------------------------- growth

def declension(text):
    """"NOM;SG as|GEN;SG o" as pairs."""
    return [(ending, features) for features, ending in (part.split(" ") for part in text.split("|"))]


PASSIVE = declension(
    "NOM;MASC;SG as|GEN;MASC;SG o|DAT;MASC;SG am|ACC;MASC;SG ą|INS;MASC;SG u|LOC;MASC;SG ame|NOM;MASC;PL i|GEN;MASC;PL ų|DAT;MASC;PL iems|"
    "ACC;MASC;PL us|INS;MASC;PL ais|LOC;MASC;PL uose|NOM;FEM;SG a|GEN;FEM;SG os|DAT;FEM;SG ai|ACC;FEM;SG ą|INS;FEM;SG a|LOC;FEM;SG oje|"
    "NOM;FEM;PL os|GEN;FEM;PL ų|DAT;FEM;PL oms|ACC;FEM;PL as|INS;FEM;PL omis|LOC;FEM;PL ose|NEUT a")
# On the stem of the past gerund: "rašius" gives "rašiusi, rašiusio"; the nominative masculine has the stem of "rašęs".
ACTIVE_PAST = declension(
    "GEN;MASC;SG usio|DAT;MASC;SG usiam|INS;MASC;SG usiu|LOC;MASC;SG usiame|GEN;MASC;PL usių|DAT;MASC;PL usiems|ACC;MASC;PL usius|"
    "INS;MASC;PL usiais|LOC;MASC;PL usiuose|ACC;MASC;SG usį|NOM;FEM;SG usi|GEN;FEM;SG usios|DAT;FEM;SG usiai|ACC;FEM;SG usią|INS;FEM;SG usia|"
    "LOC;FEM;SG usioje|NOM;FEM;PL usios|GEN;FEM;PL usių|DAT;FEM;PL usioms|ACC;FEM;PL usias|INS;FEM;PL usiomis|LOC;FEM;PL usiose")
# "rašantis" and "turintis": t becomes č before a back vowel.
ACTIVE_PRESENT = declension(
    "NOM;MASC;SG tis|GEN;MASC;SG čio|DAT;MASC;SG čiam|ACC;MASC;SG tį|INS;MASC;SG čiu|LOC;MASC;SG čiame|NOM;MASC;PL tys|GEN;MASC;PL čių|DAT;MASC;PL tiems|"
    "ACC;MASC;PL čius|INS;MASC;PL čiais|LOC;MASC;PL čiuose|NOM;FEM;SG ti|GEN;FEM;SG čios|DAT;FEM;SG čiai|ACC;FEM;SG čią|INS;FEM;SG čia|LOC;FEM;SG čioje|"
    "NOM;FEM;PL čios|GEN;FEM;PL čių|DAT;FEM;PL čioms|ACC;FEM;PL čias|INS;FEM;PL čiomis|LOC;FEM;PL čiose")


def negated(cells, skip):
    """"mal" to "nemal". `skip` names what is negated in another way ("je" becomes "nie je", "yra" becomes "nėra")."""
    grown = {}
    for surface, bundles in cells.items():
        real = {joined([b, "NEG"]) for b in bundles if "UNSPEC" not in b and "NEG" not in b.split(";") and "*" not in b and not skip(set(b.split(";")))}
        if real and "ne" + surface not in cells:
            grown["ne" + surface] = real
    return grown


# Lithuanian nouns and adjectives by the ending of the base form; "~" softens t and d ("medis, medžio").
LITHUANIAN_NOUNS = {
    "a": "NOM;SG a|GEN;SG os|DAT;SG ai|ACC;SG ą|INS;SG a|LOC;SG oje|VOC;SG a|NOM;PL os|GEN;PL ų|DAT;PL oms|ACC;PL as|INS;PL omis|LOC;PL ose|VOC;PL os",
    "ė": "NOM;SG ė|GEN;SG ės|DAT;SG ei|ACC;SG ę|INS;SG e|LOC;SG ėje|VOC;SG e|NOM;PL ės|GEN;PL ~ių|DAT;PL ėms|ACC;PL es|INS;PL ėmis|LOC;PL ėse|VOC;PL ės",
    "as": "NOM;SG as|GEN;SG o|DAT;SG ui|ACC;SG ą|INS;SG u|LOC;SG e|NOM;PL ai|GEN;PL ų|DAT;PL ams|ACC;PL us|INS;PL ais|LOC;PL uose|VOC;PL ai",
    "is": "NOM;SG is|GEN;SG ~io|DAT;SG ~iui|ACC;SG į|INS;SG ~iu|LOC;SG yje|VOC;SG i|NOM;PL ~iai|GEN;PL ~ių|DAT;PL ~iams|ACC;PL ~ius|INS;PL ~iais|LOC;PL ~iuose|VOC;PL ~iai",
    "is f": "NOM;SG is|GEN;SG ies|DAT;SG ~iai|ACC;SG į|INS;SG imi|LOC;SG yje|VOC;SG ie|NOM;PL ys|GEN;PL ~ių|DAT;PL ims|ACC;PL is|INS;PL imis|LOC;PL yse|VOC;PL ys",
}
LITHUANIAN_NOUNS["ys"] = LITHUANIAN_NOUNS["is"].replace("NOM;SG is", "NOM;SG ys").replace("VOC;SG i|", "VOC;SG y|")
LITHUANIAN_NOUNS = {kind: declension(text) for kind, text in LITHUANIAN_NOUNS.items()}
INIS = declension(
    "NOM;MASC;SG is|GEN;MASC;SG io|DAT;MASC;SG iam|ACC;MASC;SG į|INS;MASC;SG iu|LOC;MASC;SG iame|NOM;MASC;PL iai|GEN;MASC;PL ių|DAT;MASC;PL iams|"
    "ACC;MASC;PL ius|INS;MASC;PL iais|LOC;MASC;PL iuose|NOM;FEM;SG ė|GEN;FEM;SG ės|DAT;FEM;SG ei|ACC;FEM;SG ę|INS;FEM;SG e|LOC;FEM;SG ėje|"
    "NOM;FEM;PL ės|GEN;FEM;PL ių|DAT;FEM;PL ėms|ACC;FEM;PL es|INS;FEM;PL ėmis|LOC;FEM;PL ėse")


def declined_lithuanian(lemma, kind):
    stem = lemma[:-len(kind.split(" ")[0])]
    cells = defaultdict(set)
    for ending, features in LITHUANIAN_NOUNS[kind]:
        if kind == "as" and stem.endswith("j") and features == "LOC;SG":
            continue
        cells[softened(stem) + ending[1:] if ending[0] == "~" else stem + ending].add(features)
    return cells


def lithuanian_kind(lemma, gender):
    """The declension the base form and its gender leave no doubt about, or None."""
    if len(lemma) < 4 or lemma.endswith("ias"):
        return None
    if lemma.endswith(("a", "ė")):
        return lemma[-1] if gender != {"MASC"} else None
    if lemma.endswith(("as", "ys")):
        return lemma[-2:]
    return {frozenset({"MASC"}): "is", frozenset({"FEM"}): "is f"}.get(frozenset(gender)) if lemma.endswith("is") else None


def lithuanian_nouns(code, wanted):
    """
    Nouns of the dictionary no source describes: their declension follows from the base form. Taken only if at least half of
    the 14 forms really occur in the dictionary or in wordfreq, and the word is no form of a known one.
    """
    explained = {word_forms.lower(surface) for _, _, _, cells in word_forms.read_paradigms(DUMPS / code / "paradigms.tsv") for surface in cells}
    with open(DUMPS / code / "dict_start.tsv", encoding="utf-8") as rows:
        words = [(p[0], p[2].split(",") if len(p) > 2 else []) for p in (line.rstrip("\n").split("\t") for line in rows)]
    for word, tags in words:
        if word in explained or word != word_forms.lower(word) or not is_word(word) or not set(tags) & {"NOUN", "OTHER"} or "PROPER_NOUN" in tags:
            continue
        kind = lithuanian_kind(word, {"MASC"} if word.endswith("is") else set())
        if not kind:
            continue
        cells = declined_lithuanian(word, kind)
        if sum(surface in wanted for surface in cells) * 2 >= len(cells) and not any(s in explained for s in cells if s in wanted and len(s) > 3):
            yield word, "N", {"FEM" if kind in ("a", "ė") else "MASC"}, cells


def grow_lithuanian(lemma, pos, features, cells, wanted=()):
    if pos == "N":
        # Only what a treebank gave with a few forms; a full table is left as it is.
        kind = lithuanian_kind(lemma, gender_of(features)) if len(cells) < 6 else None
        grown = declined_lithuanian(lemma, kind) if kind else {}
        return grown if set(cells) <= set(grown) else {}
    if pos == "ADJ" and len(cells) < 12:
        endings = INIS if lemma.endswith("inis") else PASSIVE if lemma.endswith("as") and not lemma.endswith(("ias", "jas")) else []
        grown = defaultdict(set)
        for ending, function in endings:
            if function != "NEUT":
                grown[lemma[:-2] + ending].add(joined(["POS", function]))
        return grown
    if pos != "V" or not lemma.endswith(("ti", "tis")):
        return {}
    grown = defaultdict(set)
    functions = {b: surface for surface, bundles in cells.items() for b in bundles}
    present = functions.get("IND;PRS;3")
    if present and present.endswith("a"):
        # Wiktionary's tables print "gaunomas" for "gaunamas", as if every verb were of the class of "sako".
        for surface in [s for s, bundles in cells.items() if "PTCP;PASS;PRS" in bundles and s != present + "mas" and s.endswith("omas")]:
            cells[surface].discard("PTCP;PASS;PRS")
            if not cells[surface]:
                del cells[surface]
            cells.setdefault(present + "mas", set()).add("PTCP;PASS;PRS")
    if lemma.endswith("ti") and "IND;FUT;1;SG" not in functions:
        # A verb a treebank gave with a few forms.
        for surface, bundles in conjugated(lemma, functions.get("IND;PRS;3"), functions.get("IND;PST;3")).items():
            grown[surface] |= bundles
        cells = {s: set(cells.get(s, ())) | grown.get(s, set()) for s in cells.keys() | grown.keys()}

    def add(stem, endings, kind):
        for ending, features in endings:
            grown[stem + ending].add(joined([kind, features]))

    for surface, bundles in cells.items():
        for b in bundles:
            if b in ("PTCP;PASS;PRS", "PTCP;PASS;PST") and surface.endswith("as"):
                add(surface[:-2], PASSIVE, b)
            elif b == "PTCP;PRS;ACT" and surface.endswith("ntis"):
                add(surface[:-3], ACTIVE_PRESENT, b)
            elif b == "PTCP;PST;ACT" and surface.endswith("ęs"):
                grown[surface].add("NOM;MASC;PTCP;PST;SG;ACT")
                grown[surface[:-1]].add("NOM;MASC;PTCP;PST;PL;ACT")
            elif b == "PTCP;CONV;PST;HALF" and surface.endswith("us"):
                add(surface[:-2], ACTIVE_PAST, "PTCP;PST;ACT")
    if not any("NFIN" in b for b in cells.get(lemma, ())):
        grown[lemma].add("NFIN")
    if lemma.endswith("ti"):
        for gender, number, ending in (("MASC", "SG", "damas"), ("FEM", "SG", "dama"), ("MASC", "PL", "dami"), ("FEM", "PL", "damos")):
            grown[lemma[:-2] + ending].add(joined(["CONV", gender, number]))
        everything = {s: cells.get(s, set()) | grown.get(s, set()) for s in cells.keys() | grown.keys()}
        grown.update(negated(everything, lambda b: lemma == "būti" and "PRS" in b))
    return grown


LONG = re.compile("(?:[áéíóúýŕĺô]|i[aeu])[^aeiouyáéíóúýôäŕĺ]*$")
# "piť, pije", also with every prefix.
SHORT_VERBS = re.compile("^(?:vy|za|pre|pri|do|na|po|roz|u|od|o|pod|s|z|zo|ob|nad|pred|spolu)*(?:p|b|ž|v|š|l|hn)iť$")
FULL_PRESENT = 6


def slovak_verb(lemma, cells, wanted=()):
    """
    What follows from the infinitive, and the present tense from its third person singular where that is known. Where a verb could
    belong to several classes, two forms only one class has must occur in the dictionary or in wordfreq.
    """
    grown = defaultdict(set)
    persons = ("1;SG", "2;SG", "3;SG", "1;PL", "2;PL")

    def add(stem, endings, functions):
        for ending, features in zip(endings, functions):
            grown[stem + ending].add(joined([features]))

    participles = ("PTCP;PST;ACT;MASC;SG", "PTCP;PST;ACT;FEM;SG", "PTCP;PST;ACT;NEUT;SG", "PTCP;PST;ACT;PL")
    past = None if lemma == "byť" else lemma[:-1] if lemma.endswith(("ať", "äť", "iť", "yť")) else lemma[:-3] + "e" if lemma.endswith("ieť") else None
    if past:
        add(past, ("l", "la", "lo", "li"), participles)
    elif lemma.endswith(("nuť", "núť")):
        for stem, endings in ((lemma[:-2] + "u", ("l", "la", "lo", "li")), (lemma[:-3], ("ol", "la", "lo", "li"))):
            if stem + endings[0] in wanted and stem + endings[1] in wanted:
                add(stem, endings, participles)
                break
    known = {b: s for s, bundles in cells.items() for b in bundles}
    finite = [b for b in known if b.startswith(("IND;PRS", "IND;FUT"))]
    if len(finite) >= FULL_PRESENT:
        return grown
    tense = "IND;FUT" if any(b.startswith("IND;FUT") for b in finite) and not any(b.startswith("IND;PRS") for b in finite) else "IND;PRS"
    third = known.get("IND;PRS;3;SG") or known.get("IND;FUT;3;SG")
    if not third and lemma.endswith("ať") and not lemma.endswith("ovať"):
        candidate = lemma[:-2] + ("a" if LONG.search(lemma[:-2]) else "á")
        third = candidate if candidate in wanted and lemma[:-2] + "ajú" in wanted else None
    present = [joined([tense, person]) for person in persons]
    if lemma.endswith("ovať") and len(lemma) > 6 and not lemma.endswith("čitovať"):
        stem = lemma[:-4]
        add(stem, ("ujem", "uješ", "uje", "ujeme", "ujete", "ujú"), [*present, tense + ";3;PL"])
        add(stem, ("uj", "ujme", "ujte", "ujúc"), ("IMP;PRS;2;SG", "IMP;PRS;1;PL", "IMP;PRS;2;PL", "CONV;PL"))
    elif lemma.endswith("iť") and not SHORT_VERBS.search(lemma) and (third or len(re.findall("[aeiouyáéíóúýôä]", lemma)) > 1):
        vowel = "i" if LONG.search(lemma[:-2]) else "í"
        if third in (None, lemma[:-2] + vowel):
            add(lemma[:-2], [vowel + e for e in ("m", "š", "", "me", "te")] + ["a" if lemma.endswith("jiť") else "ia"], [*present, tense + ";3;PL"])
    elif third and lemma.endswith("ať") and third[-1] in "aá" and third[:-1] == lemma[:-2]:
        add(third, ("m", "š", "", "me", "te"), present)
        grown[third[:-1] + "ajú"].add(tense + ";3;PL")
    return grown


def grow_slovak(lemma, pos, features, cells, wanted=()):
    if pos != "V" or lemma.startswith("ne") or not lemma.endswith("ť"):
        return {}
    grown = slovak_verb(lemma, cells, wanted)
    everything = {s: set(cells.get(s, ())) | grown.get(s, set()) for s in cells.keys() | grown.keys()}
    grown.update(negated(everything, lambda b: lemma == "byť" and "PRS" in b and "IND" in b))
    return grown


COMPARATIVE = declension(
    "NOM;SG m|GEN;SG ma|PRT;SG mat|ILL;SG masse|INE;SG mas|ELA;SG mast|ALL;SG male|ADE;SG mal|ABL;SG malt|TRL;SG maks|TER;SG mani|ESS;SG mana|"
    "ABE;SG mata|COMI;SG maga|NOM;PL mad|GEN;PL mate|PRT;PL maid|ILL;PL matesse|INE;PL mates|ELA;PL matest|ALL;PL matele|ADE;PL matel|ABL;PL matelt|"
    "TRL;PL mateks|TER;PL mateni|ESS;PL matena|ABE;PL mateta|COMI;PL matega|ILL;PL maisse|INE;PL mais|ELA;PL maist|ALL;PL maile|ADE;PL mail|"
    "ABL;PL mailt|TRL;PL maiks")


def grow_estonian(lemma, pos, features, cells, wanted=()):
    grown = defaultdict(set)
    if pos == "ADJ":
        for surface, bundles in cells.items():
            for degree in ("CMPR", "SPRL"):
                if degree in bundles and surface.endswith("m"):
                    for ending, features in COMPARATIVE:
                        grown[surface[:-1] + ending].add(joined([degree, features]))
    return grown


def estonian_actions(code, wanted):
    """Every verb has its noun in "-mine" ("maksma, maksmine"), declined like all the others. Taken where the word is in use."""
    verbs, nouns = set(), {}
    for lemma, pos, _, cells in [*word_forms.read_paradigms(DUMPS / code / "paradigms.tsv"), *wikidata(code, wanted)]:
        if pos == "V":
            verbs.add(lemma)
        elif pos == "N" and lemma.endswith("mine"):
            nouns[lemma] = cells
    model = nouns["lugemine"]
    for verb in sorted(verbs):
        noun = verb[:-1] + "ine"
        if verb.endswith("ma") and noun in wanted and noun not in nouns:
            yield noun, "N", set(), {noun[:-4] + s[4:]: set(bundles) for s, bundles in model.items() if s.startswith("lugemi")}


def grow_czech(lemma, pos, features, cells, wanted=()):
    return negated(cells, lambda b: lemma == "být" and {"IND", "PRS"} <= b) if pos == "V" and not lemma.startswith("ne") and lemma.endswith(("t", "ci")) else {}


ROMANCE = {
    # The other forms of a past participle in "-o" or, for French, any other.
    "it": (("a", "FEM;SG"), ("i", "MASC;PL"), ("e", "FEM;PL")),
    "es": (("a", "FEM;SG"), ("os", "MASC;PL"), ("as", "FEM;PL")),
    "pt": (("a", "FEM;SG"), ("os", "MASC;PL"), ("as", "FEM;PL")),
    "ro": (("ă", "FEM;SG"), ("e", "FEM;PL")),
}
# Short forms in front of a noun: "el primer día, un gran amigo; un buon amico".
SHORTENED = {
    "es": {"primero": "primer", "tercero": "tercer", "bueno": "buen", "malo": "mal", "grande": "gran", "santo": "san", "postrero": "postrer"},
    "it": {"buono": "buon", "grande": "gran", "bello": "bel", "santo": "san"},
}


COMPARATIVES = {
    "es": {"mejor": "mejores", "peor": "peores", "mayor": "mayores", "menor": "menores"},
    "it": {"migliore": "migliori", "peggiore": "peggiori", "maggiore": "maggiori", "minore": "minori"},
    "pt": {"melhor": "melhores", "pior": "piores", "maior": "maiores", "menor": "menores"},
}


def grow_romance(code):
    """States the number and gender a table takes for granted, and lets past participles agree: "fatto, fatta, fatti, fatte"."""
    def grow(lemma, pos, features, cells, wanted=()):
        grown = defaultdict(set)
        if pos in ("N", "ADJ") and code != "ro":
            feminine = any("FEM" in b for s, bundles in cells.items() if s != lemma for b in bundles)
            if pos == "ADJ" or not any("SG" in b for b in cells.get(lemma, ())):
                grown[lemma].add(("POS;MASC;SG" if feminine else "POS;SG") if pos == "ADJ" else "SG")
            for surface, bundles in cells.items():
                for b in bundles:
                    parts = set(b.split(";"))
                    if pos == "ADJ" and "POS" in parts and "FEM" in parts and not parts & {"SG", "PL"}:
                        grown[surface].add(joined([b, "SG"]))
            if code == "it" and pos == "N" and lemma.endswith("ore") and len(lemma) > 5:
                # "il professor Rossi", "signor"
                grown[lemma[:-1]].add("SG;SHORT")
            better = COMPARATIVES.get(code, {}).get(lemma)
            if better and pos == "ADJ":
                grown[lemma].add("CMPR;SG")
                grown[better].add("CMPR;PL")
            short = SHORTENED.get(code, {}).get(lemma)
            if short and pos == "ADJ":
                grown[short].add("POS;MASC;SG")
        if pos == "DET" and code != "ro":
            # "mio, mia, miei, mie": the headword has no function of its own, "mia" no number. French "ma" is itself the feminine.
            genders = {g for s, bundles in cells.items() if s != lemma for b in bundles if "PL" not in b for g in gender_of(b.split(";"))}
            if len(genders) == 1 and not cells.get(lemma, set()) - {"UNSPEC"}:
                grown[lemma].add("FEM;SG" if genders == {"MASC"} else "MASC;SG")
            for surface, bundles in cells.items():
                if bundles & {"FEM", "MASC"}:
                    grown[surface] |= {b + ";SG" for b in bundles & {"FEM", "MASC"}}
        if pos == "V" and code == "it" and lemma.endswith(("are", "ere", "ire")):
            # "far vedere, dir bene": before another word the infinitive may lose its last letter.
            grown[lemma[:-1]].add("NFIN;SHORT")
        if pos == "V" and lemma[-1] not in "oai" or pos == "V" and code == "ro":
            for surface, bundles in cells.items():
                if not bundles & {"PTCP;PST", "PTCP", "MASC;PTCP;PST;SG"}:
                    continue
                grown[surface].add("MASC;PTCP;PST;SG")
                if code == "fr" and surface[-1] not in "aeo":
                    for ending, agreement in (("e", "FEM;SG"), ("es", "FEM;PL"), ("" if surface[-1] in "sx" else "s", "MASC;PL")):
                        grown[surface + ending].add(joined(["PTCP;PST", agreement]))
                elif code == "ro" and surface[-1] in "ts":
                    for ending, agreement in ROMANCE["ro"]:
                        grown[surface + ending].add(joined(["PTCP;PST", agreement]))
                    grown[surface[:-1] + {"t": "ți", "s": "și"}[surface[-1]]].add("MASC;PTCP;PST;PL")
                elif code in ("it", "es", "pt") and surface.endswith("o"):
                    for ending, agreement in ROMANCE[code]:
                        grown[surface[:-1] + ending].add(joined(["PTCP;PST", agreement]))
        return grown
    return grow


def grow_dutch(lemma, pos, features, cells, wanted=()):
    """The inflected participle, "de genoemde plaats, een volgende keer"; one in "-en" stays as it is."""
    grown = defaultdict(set)
    if pos == "N" and "SG" not in cells.get(lemma, ()):
        grown[lemma].add("SG")
    if pos == "V":
        for surface, bundles in cells.items():
            for b in bundles & {"PTCP;PST", "PTCP;PRS"}:
                if surface[-1] in "dt":
                    grown[surface + "e"].add(joined([b, "INFL"]))
    return grown


OWN_MEANING = {"PSS1", "PSS2", "PSS3", "PSS1P", "PSS2P", "PSS3P", "NEG", "NMLZ", "POT", "LNK", "REL", "OBJ", "BEN", "DIR", "CAUS"}


def tidy(cells):
    """
    A function that only repeats a fuller one of the same form goes: "MASC;IND;PST" beside "MASC;IND;PST;SG". An owner or a "not" is no
    repetition: Turkish "kişinin" is "of the person" and also "of your person".
    """
    for surface, bundles in cells.items():
        sets = {b: set(b.split(";")) for b in bundles}
        cells[surface] = {b for b in bundles if not any(sets[b] < other and not any(f[0] == "*" or f in OWN_MEANING for f in other - sets[b]) for other in sets.values())}


GROWTH = {"cs": grow_czech, "nl": grow_dutch, **{code: grow_romance(code) for code in ("fr", "it", "es", "pt", "ro")}, "ru": more_tables.grow_russian, "hu": more_tables.grow_hungarian, "fi": more_tables.grow_finnish,
          **{code: more_tables.grow_turkic(code) for code in ("tr", "az", "uz")},
          **{code: more_tables.grow_scandinavian(code) for code in ("da", "nb", "sv")}, "lt": grow_lithuanian, "sk": grow_slovak, "sw": rule_tables.grow_swahili, "et": grow_estonian}


# ---------------------------------------------------------------------------------------------------------------------- joining

SOURCES = {
    "hr": [lexicon], "bs": [lexicon], "sr": [lexicon, wikidata], "lv": [tezaurs], "sl": [sloleks], "et": [wikidata, estonian_actions], "sk": [slovak_tables, wikidata, treebank],
    "lt": [lithuanian_tables, treebank, lithuanian_nouns], "tl": [tagalog_tables, rule_tables.tagalog_verbs, rule_tables.tagalog_words],
    "ms": [wikidata, malindo, rule_tables.plain_words("noun", "adj")], "id": [wikidata, malindo, rule_tables.plain_words("noun", "adj")],
    "sw": [rule_tables.swahili_verbs, rule_tables.swahili_nouns, rule_tables.plain_words("adj")],
    **dict.fromkeys(("cs", "ru", "fr", "nl", "it", "es", "pl", "el"), [english_edition]),
    "tr": [english_edition, more_tables.possessed, more_tables.turkish_verbs, more_tables.turkic_nouns,
           rule_tables.turkish_names, rule_tables.plain_words("adj")],
    "az": [more_tables.possessed, rule_tables.azerbaijani_verbs, more_tables.turkic_nouns, rule_tables.plain_words("adj")], "uz": [more_tables.possessed, more_tables.uzbek_verbs, more_tables.turkic_nouns, rule_tables.plain_words("adj")],
    "hu": [more_tables.possessed, more_tables.hungarian_verbs], "ro": [more_tables.romanian_adjectives], "sv": [more_tables.swedish_adjectives],
}
# Where these name a form for a function, it replaces the one known so far; from the others it stands beside it.
PREFERRED = {"tezaurs", "slovak_tables", "lithuanian_tables", "azerbaijani_verbs"} | {("et", "wikidata")}
# These only give verbs with several forms that really occur; the base form itself (a bare stem in Swahili) may be rare.
ATTESTED = {"swahili_verbs", "tagalog_verbs", "sloleks", "lexicon"}
# These give the whole verb: of what the table says besides, only functions they do not know stay, if the form is in real use. The Azerbaijani table has wrong vowels ("oxumayacağımuz"),
# and calls different things by one name, which would then look like variants.
COMPLETE = {"azerbaijani_verbs", "turkish_verbs", "sloleks"}
# Bundles the generic reader got wrong and the second look replaces.
REPLACED = {
    "sk": {"IND;PST;UNSPEC", "PTCP;PL"},
    # The Italian edition's tables do not say that "parlasse" is a subjunctive and "parlerebbe" a conditional.
    "it": {"IND;IPFV", "IND;PRS"},
}


def functions_of(cells):
    result = defaultdict(set)
    for surface, bundles in cells.items():
        for b in bundles:
            result[b].add(surface)
    return result


def plain_functions(cells):
    """The functions with a usual form; one that is only listed with an archaic form counts as missing."""
    return {b for bundles in cells.values() for b in bundles if "*" not in b}


def supported(function, known):
    """A missing plural proves nothing for a word that has no plural at all: other forms of the same number must be there."""
    number = set(function.split(";")) & CATEGORIES["number"]
    return bool(known - {"UNSPEC"}) and (not number or any(number <= set(b.split(";")) for b in known))


def gender_of(features):
    return set(features) & GENDERS


class Joined:
    complete = False

    def __init__(self, code, wanted):
        self.paradigms = []
        self.index = defaultdict(list)
        self.counts = Counter()
        self.differ = []
        self.used = set()
        self.wanted = wanted
        replaced = REPLACED.get(code, set())
        for lemma, pos, features, cells in word_forms.read_paradigms(DUMPS / code / "paradigms.tsv"):
            cleaned = {s: turkish_persons(bundles) if code == "tr" and pos == "V" else {"UNSPEC" if b in replaced else b for b in bundles}
                       for s, bundles in cells.items()}
            self.append(lemma, pos, {f for f in features.split(";") if f}, cleaned)
        self.native = set(range(len(self.paradigms)))
        self.pairs = []

    def append(self, lemma, pos, features, cells):
        self.index[lemma, pos].append(len(self.paradigms))
        self.paradigms.append([lemma, pos, features, {s: set(b) for s, b in cells.items()}])

    def partner(self, lemma, pos, features, cells):
        best, most = None, 0
        if pos == "PROPN" and len(cells) == 1:
            # "Jukić" stays unchanged for a woman and is declined for a man.
            return None
        for i in self.index[lemma, pos]:
            _, _, other, known = self.paradigms[i]
            if gender_of(other) and gender_of(features) and not gender_of(other) & gender_of(features):
                continue
            shared = len(cells.keys() & known.keys())
            if shared > most and i not in self.used and (shared > 1 or min(len(cells), len(known)) < 4):
                best, most = i, shared
        return best

    def compare(self, lemma, known, cells):
        """Functions both sources have a form for: do they name a common one?"""
        functions = [defaultdict(set), defaultdict(set)]
        for side, part in zip(functions, (known, cells)):
            for surface, bundles in part.items():
                for b in bundles:
                    if "UNSPEC" not in b:
                        side[b.split(";*")[0]].add(surface)
        for b in functions[0].keys() & functions[1].keys():
            same = bool(functions[0][b] & functions[1][b])
            self.counts["same" if same else "different"] += 1
            if not same:
                self.differ.append(f"{lemma} {b}: {'/'.join(sorted(functions[0][b]))} - {'/'.join(sorted(functions[1][b]))}")

    def settle(self, known, cells, preferred):
        """Removes a function from the losing side: the less trusted source, or a form nobody ever wrote ("милостие")."""
        functions = [defaultdict(set), defaultdict(set)]
        for side, part in zip(functions, (known, cells)):
            for surface, bundles in part.items():
                for b in bundles:
                    side[b].add(surface)
        for b in functions[0].keys() & functions[1].keys():
            old, new = functions[0][b], functions[1][b]
            if preferred:
                losers = [(known, s) for s in old - new]
            elif old & new:
                continue
            elif any(word_forms.lower(s) in self.wanted for s in new):
                losers = [(known, s) for s in old if word_forms.lower(s) not in self.wanted]
            else:
                losers = [(cells, s) for s in new] if any(word_forms.lower(s) in self.wanted for s in old) else []
            for part, surface in losers:
                part[surface].discard(b)
        for part in (known, cells):
            for surface in [s for s, bundles in part.items() if not bundles]:
                del part[surface]

    def add(self, lemma, pos, features, cells, preferred=False):
        at = self.partner(lemma, pos, features, cells)
        if at is None and any(cells.keys() <= self.paradigms[i][3].keys() for i in self.index[lemma, pos] if i in self.used):
            return
        if at is None:
            self.counts["new " + pos] += 1
            self.used.add(len(self.paradigms))
            self.append(lemma, pos, features, cells)
            return
        self.counts["extended " + pos] += 1
        paradigm = self.paradigms[at]
        self.used.add(at)
        if at in self.native:
            self.pairs.append((lemma, pos, {s: set(b) for s, b in paradigm[3].items()}, {s: set(b) for s, b in cells.items()}))
        self.compare(lemma, paradigm[3], cells)
        if not gender_of(paradigm[2]):
            paradigm[2] |= gender_of(features)
        if self.complete:
            named = functions_of(cells)
            rest = {s: {b for b in known if b != "UNSPEC" and b.split(";*")[0] not in named} for s, known in paradigm[3].items() if s not in cells and word_forms.lower(s) in self.wanted}
            paradigm[3] = {**{s: b for s, b in rest.items() if b}, **{s: set(b) for s, b in cells.items()}}
            return
        self.settle(paradigm[3], cells, preferred)
        for surface, bundles in cells.items():
            known = paradigm[3].setdefault(surface, set())
            known.discard("UNSPEC")
            known.update(bundles)

    def fill_headwords(self):
        """
        An own edition leaves out every form that looks like the headword: "práce" (work) has no genitive "práce" in its table. For
        words the English edition has too, one can see which missing function that is true of; those with at least 98 % (and 30
        examples) are filled in for the words only the own edition has.
        """
        right, wrong = Counter(), Counter()
        for lemma, pos, native, full in self.pairs:
            known = plain_functions(native)
            for b, surfaces in functions_of(full).items():
                if b != "UNSPEC" and b not in known and supported(b, known):
                    (right if lemma in surfaces else wrong)[pos, b] += 1
        safe = defaultdict(set)
        for (pos, b), count in right.items():
            if count >= 30 and count >= 0.98 * (count + wrong[pos, b]):
                safe[pos].add(b)
        filled = 0
        for i, (lemma, pos, _, cells) in enumerate(self.paradigms):
            if i in self.native and i not in self.used:
                known = plain_functions(cells)
                missing = {b for b in safe[pos] if b not in known and supported(b, known)}
                if missing:
                    cells.setdefault(lemma, set()).update(missing)
                    cells[lemma].discard("UNSPEC")
                    filled += 1
        print(f"headwords: {filled} base forms completed, functions " + " ; ".join(f"{pos}: {' '.join(sorted(b))}" for pos, b in sorted(safe.items())))

    def write(self, path):
        text = []
        for lemma, pos, features, cells in sorted(self.paradigms, key=lambda p: p[0]):
            body = " ".join(f"{surface}={'|'.join(sorted(bundles))}" for surface, bundles in sorted(cells.items()) if bundles)
            if not body:
                continue
            text.append(f"{lemma}\t{pos}\t{bundle(features)}\t{body}\n")
        path.write_bytes("".join(text).encode("utf-8"))


def words_wanted(code):
    """Lower-cased words of the dictionary, and what wordfreq knows: paradigms of anything else are not looked at."""
    import calibrate
    import second_sources
    with open(DUMPS / code / "dict_start.tsv", encoding="utf-8") as rows:
        words = {line.split("\t", 1)[0].lower() for line in rows}
    options = load_config(code).get("calibrate", {})
    listed = options.get("wordfreq", code)
    if listed:
        found = second_sources.wordfreq(calibrate.ARCHIVE, listed)
        words |= {cyrillic(word) for word in found if word.isalpha()} if options.get("latin") else set(found)
    return words


def turkish_persons(bundles):
    """The own edition's verb tables name the wrong person ("geldim" as "he came"), its infinitives are right."""
    return {b if b == "NFIN" else "UNSPEC" for b in bundles}


def main(code, only_compare):
    if code not in SOURCES and code not in GROWTH:
        return
    wanted = words_wanted(code)
    script = re.compile(load_config(code).get("script", ""))
    result = Joined(code, wanted)
    for source in SOURCES.get(code, []):
        result.counts.clear()
        result.differ.clear()
        result.used.clear()
        result.complete = source.__name__ in COMPLETE
        preferred = source.__name__ in PREFERRED or (code, source.__name__) in PREFERRED
        for lemma, pos, features, cells in source(code, wanted):
            cells = {s: b for s, b in cells.items() if script.search(s) and word_forms.is_plain(s)}
            if cells and script.search(lemma) and (word_forms.lower(lemma) in wanted or source.__name__ in ATTESTED):
                result.add(lemma, pos, features, cells, preferred)
        counts = result.counts
        total = counts["same"] + counts["different"]
        print(f"{source.__name__}: {dict(sorted((k, v) for k, v in counts.items()))}, agreement {counts['same'] / max(1, total):.1%} of {total} functions")
        step = max(1, len(result.differ) // 25)
        print("  different: " + " ; ".join(result.differ[::step][:25]))
        if source is english_edition:
            result.fill_headwords()
    grow = GROWTH.get(code)
    if code == "ro":
        participles = grow

        def grow(lemma, pos, features, cells, wanted):
            return participles(lemma, pos, features, cells) if pos == "V" else more_tables.grow_romanian(lemma, pos, features, cells)
    if grow:
        added = 0
        for lemma, pos, features, cells in result.paradigms:
            for surface, bundles in grow(lemma, pos, features, cells, wanted).items():
                added += surface not in cells
                known = cells.setdefault(surface, set())
                known.discard("UNSPEC")
                known.update(bundles)
        print(f"growth: {added} forms")
    for paradigm in result.paradigms:
        tidy(paradigm[3])
    if not only_compare and lexicon in SOURCES.get(code, []):
        # Bosnian uses words of both.
        for name, words in zip(("ordinary", "foreign"), sister_words(code == "sr")):
            (DUMPS / code / f"{name}.txt").write_bytes("\n".join(sorted(words & wanted) if name == "ordinary" or code != "bs" else []).encode("utf-8"))
    if not only_compare:
        result.write(DUMPS / code / "paradigms.tsv")


if __name__ == "__main__":
    if len(sys.argv) not in (2, 3) or sys.argv[2:] not in ([], ["--compare"]):
        sys.exit("usage: python more_sources.py <code> [--compare]")
    main(sys.argv[1], len(sys.argv) == 3)
