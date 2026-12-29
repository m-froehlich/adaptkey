# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-704 (Slovenian Language Pack): the lexicon Sloleks 3.1 (Čibej et al., CLARIN.SI, http://hdl.handle.net/11356/2080, CC BY-SA 4.0) as one
# small file. From dictionaries/:
#
#   python sl/sloleks_forms.py      dumps/sl/Sloleks.3.1.zip -> dumps/sl/sloleks.tsv.gz, dumps/sl/ordinary.txt
#
# One line per entry: base form, part of speech, gender, count of the base form, then "form=features=count" for every form. The counts come
# from the corpus Gigafida 2.0 (1.1 billion words), told apart by function. ordinary.txt lists what is used as something else than a name.
#
# The functions are read from the tags of the JOS system ("Sozei"), not from the spelled-out features, which are wrong for part of the verbs.
# Forms marked as non-standard stay out. A variant hardly anyone uses in its function gets the mark *RARE ("hči" as an accusative).

import gzip
import re
import sys
import zipfile
from multiprocessing import Pool
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

import word_forms
from extract_forms import bundle, is_word

FOLDER = word_forms.BASE / "dumps" / "sl"
ARCHIVE = FOLDER / "Sloleks.3.1.zip"
# Below this share of the usual form a variant counts as rare, if the usual one is common enough to say anything.
RARE_SHARE = 0.1
MIN_EVIDENCE = 20

CASE = {"i": "NOM", "r": "GEN", "d": "DAT", "t": "ACC", "m": "LOC", "o": "INS"}
NUMBER = {"e": "SG", "d": "DU", "m": "PL"}
GENDER = {"m": "MASC", "z": "FEM", "s": "NEUT"}
PERSON = {"p": "1", "d": "2", "t": "3"}
DEGREE = {"n": "POS", "p": "CMPR", "s": "SPRL"}
VERB = {"n": {"NFIN"}, "m": {"SUP"}, "d": {"PTCP", "PST", "ACT"}, "s": {"IND", "PRS"}, "p": {"IND", "FUT"}, "g": {"COND"}, "v": {"IMP"}}
OTHER = {"adverb": "ADV", "conjunction": "CONJ", "interjection": "INTJ", "particle": "PART", "preposition": "PREP", "abbreviation": "ABBR",
         "residual": "X"}

LEMMA = re.compile(r"<lemma>([^<]*)<")
CATEGORY = re.compile(r"<category>([^<]*)<")
COUNT = re.compile(r'<measure type="frequency"[^>]*>(\d+)<')
TAG = re.compile(r"<msd[^>]*>([^<]*)<")
NORM = re.compile(r'^[^>]*norm="([^"]*)"')
FORM = re.compile(r"<form>([^<]*)<")


def functions(tag):
    """(part of speech, gender of the word itself, features) of a JOS tag; no features for what is not inflected."""
    tag = tag.ljust(9, "-")
    kind = tag[0]

    def of(*parts):
        return {table[letter] for table, letter in parts if letter in table}

    if kind == "S":
        return "PROPN" if tag[1] == "l" else "N", GENDER.get(tag[2], ""), of((NUMBER, tag[3]), (CASE, tag[4]))
    if kind == "G":
        return "V", "", VERB.get(tag[3], set()) | of((PERSON, tag[4]), (NUMBER, tag[5]), (GENDER, tag[6])) | ({"NEG"} if tag[7] == "d" else set())
    if kind == "P":
        more = {"DEF"} if tag[6] == "d" else set()
        return "ADJ", "", of((DEGREE, tag[2]), (GENDER, tag[3]), (NUMBER, tag[4]), (CASE, tag[5])) | more | ({"PTCP"} if tag[1] == "d" else set())
    if kind == "K":
        features = of((GENDER, tag[3]), (NUMBER, tag[4]), (CASE, tag[5]))
        # "prvi, drugi" are declined and used like adjectives.
        return ("ADJ", "", features | {"POS"}) if tag[2] == "v" else ("NUM", "", features)
    if kind == "Z":
        return "PRO", "", of((PERSON, tag[2]), (GENDER, tag[3]), (NUMBER, tag[4]), (CASE, tag[5])) | ({"SHORT"} if tag[8] in "kz" else set())
    return None, "", set()


def read(name):
    """The lines of one file of the archive."""
    text = zipfile.ZipFile(ARCHIVE).read(name).decode("utf-8")
    result = []
    for entry in text.split("<entry>")[1:]:
        head, _, body = entry.partition("</head>")
        lemma, category = LEMMA.search(head)[1], CATEGORY.search(head)[1]
        total = COUNT.search(head)
        pos, gender, cells = OTHER.get(category), "", {}
        for block in body.split("<wordForm>")[1:]:
            tag = TAG.search(block)
            found, own, features = functions(tag[1] if tag else "")
            if found:
                pos, gender = found, own or gender
            variants = []
            for part in re.split("<orthography[ >]", block)[1:]:
                norm, form, count = NORM.search(part.split("<form>")[0]), FORM.search(part), COUNT.search(part)
                if form and is_word(form[1]) and not (norm and norm[1] == "non-standard"):
                    variants.append((form[1], int(count[1]) if count else 0))
            most = max((count for _, count in variants), default=0)
            for form, count in variants:
                rare = {"*RARE"} if features and most >= MIN_EVIDENCE and count < RARE_SHARE * most else set()
                key = form, bundle(features | rare) or "UNSPEC"
                cells[key] = cells.get(key, 0) + count
        if pos and is_word(lemma):
            forms = "\t".join(f"{form}={features}={count}" for (form, features), count in cells.items())
            result.append(f"{lemma}\t{pos}\t{gender}\t{total[1] if total else 0}\t{forms}\n")
    return result


def main():
    names = [name for name in zipfile.ZipFile(ARCHIVE).namelist() if name.endswith(".xml")]
    ordinary = set()
    entries = 0
    with Pool(6) as pool, gzip.open(FOLDER / "sloleks.tsv.gz", "wt", encoding="utf-8", newline="\n") as out:
        for lines in pool.imap(read, names):
            out.writelines(lines)
            entries += len(lines)
            for line in lines:
                lemma, pos, _, _, *forms = line.rstrip("\n").split("\t")
                if pos not in ("PROPN", "ABBR", "X"):
                    ordinary.update(form.split("=")[0] for form in forms if form and form[0].islower())
    (FOLDER / "ordinary.txt").write_bytes("\n".join(sorted(ordinary)).encode("utf-8"))
    print(entries, "entries,", len(ordinary), "ordinary forms")


if __name__ == "__main__":
    main()
