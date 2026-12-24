# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms), the German data round on dict.tsv. Run once from dictionaries/, in this order:
#   python build_forms.py de && python de/round_d688.py words && python build_forms.py de && python repair_links.py de --write
#
#   words     adds missing base forms and missing noun readings
#   invented  lists invented forms for review; with a reviewed file as second argument it removes the words listed there
#
# Base forms: "jung", "riesig" or "edel" were no dictionary words although their inflected forms are. Every lexeme of the
# source whose forms occur at least MIN_FORM times gets its lemma, with a fifth of the most frequent form's frequency: the
# base form is evidently rarer in the corpus, otherwise it would be there.
#
# Noun readings: "junge" was tagged as OTHER only, so "Junge" was never offered. The list was reviewed by hand out of 666
# candidates (noun forms of the source hidden behind a lower-case row). Left out on purpose: very frequent words whose noun
# hardly anyone types ("Waren", "Sein", "Ich"), and forms that are only possible in theory ("Halten", "Bauen").

import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import word_forms  # noqa: E402

DICT = Path(__file__).with_name("dict.tsv")
MIN_FORM = 10
TAGS = {"N": "NOUN", "ADJ": "ADJECTIVE,OTHER", "V": "VERB"}
FORM_TAGS = {"N": {"NOUN"}, "ADJ": {"ADJECTIVE", "OTHER"}, "V": {"VERB", "ADJECTIVE"}}
NOT_WANTED = {"Volum", "Orlean", "Gege", "Beatle", "Sod", "Sode", "Stelling"}
# Everyday words the encyclopedic corpus undercounts.
EVERYDAY = {"jung": 1500, "riesig": 300, "edel": 150, "urban": 50, "sonstig": 100}
# Raised to 1/75 of a frequent neighbour, so that they are not silently corrected into it (D-586's rule).
SAFE = {"Reuse": 18, "tätlich": 15, "Marone": 10, "Welpe": 11, "massig": 7, "wuchtig": 18}

# Only a noun, wrongly stored in lower case.
RECASE = {"meister": "NOUN", "stamm": "NOUN", "oxid": "NOUN", "chlorid": "NOUN", "floh": "NOUN,VERB", "gehör": "NOUN,VERB",
          "eigner": "NOUN,ADJECTIVE"}
# Both readings are real; the row keeps its casing and gains NOUN.
ALSO_NOUN = """
junge jungen griff griffen verstand zwang trieb riss fass bestand soll wohl elf bar reif laut spitz fossil komplexe komplexen
taten stellen spiele spielen gaben boten wiesen sorgen feiern fliegen küssen besuche besuchen berichte berichten rufen
versuchen schätzen schützen schränken anrufen bitten enden fallen tiefen breiten linken wechseln wellen klingen messen decken
treffen schreiben lesen sterben vorkommen auftreten erscheinen geschehen gewissen getriebe getrieben ideale idealen
konstanten parallelen fremden fremder alten alter besten bestes gutes gute innere inneren äußere äußeren obersten
kriminellen verletzten beteiligten verstorbenen geistlichen beschäftigter freiwilligem verantwortlichen verantwortliche
behinderten behinderte angestellter arbeitsloser alliierte obdachlosen homosexuellen blinden irren schwarzem auswärtiger
geliebter vertrauter armer reicher eins schnitten zügeln bündeln pendeln tauschen planen sperren lichten
abdrucken geschossen niederdeutsche beweisen gewinnen verkehre blicke kreuze stürze gebeten wenden
""".split()


def read_rows():
    text = DICT.read_bytes().decode("utf-8")
    assert "\r" not in text
    return [line.split("\t") for line in text.split("\n") if line]


def write_rows(rows):
    DICT.write_bytes(("\n".join("\t".join(row) for row in rows) + "\n").encode("utf-8"))


def words():
    rows = read_rows()
    known = {row[0].lower() for row in rows}
    by_word = {row[0]: row for row in rows}
    forms = word_forms.read(DICT.with_name("forms.tsv"))
    added = {}
    for lexeme in forms.lexemes:
        lemma, features = forms.lemma(lexeme), set(lexeme[3].split(";"))
        if lexeme[2] not in TAGS or lemma.lower() in known or lemma in NOT_WANTED or lemma in added \
                or features & {"*COMP", "*RARE", "SURNAME", "GIVEN", "PLACE", "PLONLY"}:
            continue
        best = max((int(by_word[s][1]) for s in forms.cells(lexeme)
                    if s in by_word and "PROPER_NOUN" not in by_word[s][2]
                    and FORM_TAGS[lexeme[2]] & set(by_word[s][2].split(","))), default=0)
        if best >= MIN_FORM:
            added[lemma] = [lemma, str((EVERYDAY | SAFE).get(lemma, max(2, round(best / 5)))), TAGS[lexeme[2]]]
    lower = set()
    for lemma in list(added):
        if lemma.lower() in lower:
            del added[lemma]
        lower.add(lemma.lower())
    retagged = 0
    for row in rows:
        if row[0] in RECASE:
            row[0:3] = [row[0][0].upper() + row[0][1:], row[1], RECASE[row[0]]]
            del row[3:]
            retagged += 1
        elif row[0] in ALSO_NOUN and "NOUN" not in row[2].split(","):
            row[2] = "NOUN," + row[2]
            retagged += 1
    write_rows(rows + sorted(added.values(), key=lambda r: (-int(r[1]), r[0])))
    print(f"{len(added)} base forms added, {retagged} noun readings added")


# The old rule scripts gave every form they made up a fixed share of its lemma's frequency.
MINTED_SHARES = (0.355, 0.5, 0.417)
REGULAR_PLURAL = re.compile("(heit|keit|ung|ion|tät|enz|anz|schaft|ik|ur)$")


def invented():
    """
    A form is a candidate when all of this holds: the source knows the paradigm of its lemma, but not this form; its
    frequency is exactly the share the rule scripts assigned; no bigram contains it.
    """
    rows = read_rows()
    by_key = {row[0].lower(): row for row in rows}
    forms = word_forms.read(DICT.with_name("forms.tsv"))
    in_bigrams = {word for line in DICT.with_name("bigram.tsv").read_text(encoding="utf-8").splitlines()
                  for word in line.lower().split("\t")[:2]}
    found = []
    for row in rows:
        if len(row) < 4 or not row[3] or row[3].lower() not in by_key or row[0].lower() in in_bigrams:
            continue
        lemma = by_key[row[3].lower()]
        if forms.lexemes_of(row[0]) or not any(
                forms.lemma(x).lower() == lemma[0].lower() and "*COMP" not in x[3] for x in forms.lexemes_of(lemma[0])):
            continue
        # A genitive -s may be missing in the source and still be right ("des Eingreifens", "Caesars").
        if row[0][0].isupper() and row[0] in (lemma[0] + "s", lemma[0] + "es"):
            continue
        # The source lists many abstract nouns without a plural that German forms regularly: "Prävalenzen", "Kindheiten".
        if row[0] == lemma[0] + "en" and REGULAR_PLURAL.search(lemma[0]) or \
                row[0] == lemma[0] + "n" and lemma[0].endswith("e"):
            continue
        frequency, base = int(row[1]), int(lemma[1])
        if any(abs(frequency - base * share) <= max(1, 0.004 * base) for share in MINTED_SHARES):
            found.append((row[0], row[1], lemma[0]))
    return found


def remove(path):
    wanted = {line.split("\t")[0] for line in Path(path).read_text(encoding="utf-8").splitlines()
              if line and not line.startswith("#")}
    candidates = {word for word, _, _ in invented()}
    assert wanted <= candidates, sorted(wanted - candidates)[:10]
    rows = read_rows()
    kept = [row for row in rows if row[0] not in wanted]
    lost = {word.lower() for word in wanted}
    for row in kept:
        if len(row) > 3 and row[3].lower() in lost:
            del row[3:]
    write_rows(kept)
    print(f"{len(rows) - len(kept)} invented forms removed")


if __name__ == "__main__":
    if sys.argv[1:] == ["words"]:
        words()
    elif sys.argv[1:] == ["invented"]:
        for entry in invented():
            print("\t".join(entry))
    elif len(sys.argv) == 3 and sys.argv[1] == "invented":
        remove(sys.argv[2])
    else:
        sys.exit("usage: python de/round_d688.py words | invented [<reviewed file>]")
