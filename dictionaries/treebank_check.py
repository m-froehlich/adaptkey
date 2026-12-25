# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): an independent examination of a language's paradigms with real, hand-annotated sentences.
#
#   python treebank_check.py <code> [forms]     dumps/<code>/paradigms.tsv, or with "forms" the finished <code>/forms.tsv
#
# Reads the treebanks of Universal Dependencies in dumps/ud/<code>_*.conllu. For every noun, adjective and verb it asks: is the
# base form known, does it have this form, and with this function? The treebanks are only read here, nothing of them is shipped.
#
# Bosnian and Malay have no treebank: Bosnian is measured with the Croatian and Serbian one, Malay with the Indonesian one, only on words
# their own dictionary has. Indonesian, Malay, Swahili and Tagalog treebanks give the root as base form ("tulis" for "menulis", "ditulis"), the
# dictionary a word; there the form itself is looked up, and "base form known" means that a lexeme of that part of speech has it.

import re
import sys
from collections import Counter, defaultdict

import word_forms
from extract_forms import is_word
from more_sources import cyrillic, treebank_words


NEIGHBOURS = {"bs": ("hr", "sr"), "ms": ("id",)}
BY_SURFACE = {"id", "ms", "sw", "tl"}
FOCUS = {"OBJ", "LOC", "BEN", "DIR", "CAUS", "INS"}
TAGALOG_ASPECTS = {("Perf", "Ind"): "COMPL", ("Perf", "Pot"): "COMPL", ("Imp", "Ind"): "PROG", ("Imp", "Pot"): "CONT|NFIN", ("Prog", "Ind"): "PROG", ("Prosp", "Ind"): "CONT"}
TAGALOG_VOICES = {"Pass": {"OBJ"}, "Lfoc": {"LOC", "DIR"}, "Bfoc": {"BEN"}, "Cau": {"CAUS"}}


def tagalog_right(bundles, given):
    """
    The aspect, and what the verb puts into focus: a bundle without a named focus is the actor's. What has not begun is one label in the
    treebank, for the infinitive ("magsuot") as for the contemplative ("magsusuot").
    """
    aspect = TAGALOG_ASPECTS.get((given.get("Aspect"), given.get("Mood", "Ind")))
    voice = given.get("Voice")
    wanted = TAGALOG_VOICES.get(voice, set())
    return any((not aspect or b & set(aspect.split("|"))) and (not voice or (b & wanted if wanted else not b & FOCUS)) for b in bundles)


def turkic_passives(infinitive):
    """"yapmak" to "yapılmak": the treebanks count a passive to its verb, dictionaries list it as a verb of its own."""
    stem, end = infinitive[:-3], infinitive[-3:]
    vowel = next((ch for ch in reversed(stem) if ch in "aeıioöuüə"), "e")
    high = {"a": "ı", "ı": "ı", "o": "u", "u": "u", "e": "i", "i": "i", "ə": "i", "ö": "ü", "ü": "ü"}[vowel]
    if stem[-1] in "aeıioöuüə":
        return [stem + "n" + end, stem + "n" + high + "l" + end]
    return [stem + high + ("n" if stem[-1] == "l" else "l") + end, stem[:-1] + "d" + high + "l" + end if stem[-1] == "t" else ""]


def main(code, finished):
    forms, lemmas = defaultdict(set), set()
    if finished:
        loaded = word_forms.read(word_forms.dictionary_path(code).with_name("forms.tsv"))
        paradigms = ((loaded.lemma(x), x[2], x[3], loaded.cells(x)) for x in loaded.lexemes)
    else:
        paradigms = word_forms.read_paradigms(word_forms.BASE / "dumps" / code / "paradigms.tsv")
    own_words = set()
    if code in NEIGHBOURS:
        own_words = {line.split("\t", 1)[0].lower() for line in open(word_forms.dictionary_path(code), encoding="utf-8")}
    for lemma, pos, _, cells in paradigms:
        lemma = word_forms.lower(lemma)
        lemmas.add((lemma, pos))
        for surface, bundles in cells.items():
            forms["" if code in BY_SURFACE else lemma, pos, word_forms.lower(surface)].update(frozenset(b.split(";")) for b in bundles)
    counts = defaultdict(Counter)
    wrong = Counter()
    for path in sorted(p for c in NEIGHBOURS.get(code, (code,)) for p in (word_forms.BASE / "dumps" / "ud").glob(f"{c}_*.conllu")):
        if "train" in path.name:
            # more_sources.py learns from some of these parts.
            continue
        for surface, lemma, pos, features, given in treebank_words(path):
            wanted = features - {"IND", "POS", "MASC", "FEM", "NEUT", "ACT", "PASS"}
            if code in NEIGHBOURS and surface not in own_words or given.get("Typo") == "Yes":
                continue
            if code in BY_SURFACE:
                if code == "tl" and pos == "V" and "Aspect" not in given or not is_word(surface):
                    # "may, gusto, marami": the treebank calls them verbs, dictionaries particles or adjectives.
                    continue
                if code == "sw" and given.get("NounClass") == "Bantu15":
                    # The infinitive, "kufanya" (to do, the doing).
                    pos = "V"
                count = counts[pos]
                count["all"] += 1
                bundles = forms.get(("", pos, surface))
                if not bundles:
                    wrong[f"{surface} ({lemma}) unknown"] += 1
                    continue
                count["lemma"] += 1
                count["form"] += 1
                if code in ("id", "ms"):
                    wanted = features & {"ACT", "PASS"} if pos == "V" else features & {"PL"}
                    if "ACT" in wanted and any(b & {"NFIN", "ROOT"} and not b & {"PASS"} for b in bundles):
                        # "naik, mulai": verbs without a prefix, which the treebank calls active; the dictionary names no voice.
                        wanted = set()
                elif code == "sw":
                    wanted = features & ({"NFIN", "NEG", "1", "2", "3", "SG", "PL", "PST", "PRS", "FUT"} if pos == "V" else {"SG", "PL"})
                    wanted = {"NFIN"} if given.get("NounClass") == "Bantu15" or "NFIN" in wanted else wanted
                if tagalog_right(bundles, given) if code == "tl" and pos == "V" else any(wanted <= b for b in bundles):
                    count["function"] += 1
                else:
                    wrong[f"{surface} is not {';'.join(sorted(wanted)) or given}, but {'|'.join(';'.join(sorted(b)) for b in bundles)}"] += 1
                continue
            if code == "sr":
                surface, lemma = cyrillic(surface), cyrillic(lemma)
            if "LOC" in wanted and code == "ru":
                wanted = wanted - {"LOC"} | {"PREP"}
            if "IMP" in wanted:
                wanted -= {"PRS"}
            if code in ("tr", "az") and pos == "V" and "PRS" in wanted and (given.get("Aspect") == "Hab" or code == "tr" and "yor" not in surface and "makta" not in surface
                                                                            and "mekte" not in surface):
                # Turkish "gider" is its aorist; two of the treebanks only call it present.
                wanted = wanted - {"PRS"} | {"AOR"}
            if "NFIN" in wanted:
                wanted = {"NFIN"}
            if pos != "V":
                wanted -= {"1", "2", "3"}
            if code == "sv" and pos == "ADJ":
                wanted -= {"NOM"}
            if pos == "V" and code in ("tr", "az", "uz"):
                back = re.search("[aıou][^aıoueəiöü]*$", lemma)
                lemma += "" if lemma.endswith(("mak", "mek", "moq")) else {"tr": "mak" if back else "mek", "az": "maq" if back else "mək", "uz": "moq"}[code]
            if code == "el" and "PST" in wanted:
                wanted = wanted - {"PST"} | {"AOR" if given.get("Aspect") == "Perf" else "IPFV"}
            if code in ("da", "nb", "sv") and "PTCP" in wanted:
                wanted -= {"SG", "PL"}
            if code in ("tr", "az") and pos == "ADJ":
                wanted -= {"SG"}
            if "PTCP" in wanted:
                wanted -= {"PRS", "AOR", "PST", "1", "2", "3"} | ({"SG", "NOM"} if code in ("tr", "az") else set())
            if code == "lt" and "3" in wanted:
                wanted -= {"SG", "PL"}
            if given.get("VerbForm") in ("Conv", "Sup", "Ger", "Vnoun"):
                wanted = set()
            count = counts[pos]
            count["all"] += 1
            if (lemma, pos) not in lemmas:
                continue
            count["lemma"] += 1
            bundles = forms.get((lemma, pos, surface))
            if not bundles and code in ("tr", "az") and given.get("Voice") == "Pass":
                bundles = next((forms[p, pos, surface] for p in turkic_passives(lemma) if (p, pos, surface) in forms), None)
            if not bundles:
                wrong[f"{lemma} has no {surface}"] += 1
                continue
            count["form"] += 1
            if any(wanted <= b for b in bundles):
                count["function"] += 1
            else:
                wrong[f"{surface} is not {';'.join(sorted(wanted))}"] += 1
    for pos, count in counts.items():
        known = max(1, count["lemma"])
        print(f"{code} {pos}: {count['all']} words, base form known {count['lemma'] / count['all']:.1%}; of these form known "
              f"{count['form'] / known:.1%}, with the right function {count['function'] / known:.1%}")
    print("  " + " ; ".join(f"{text} ({n})" for text, n in wrong.most_common(28)))


if __name__ == "__main__":
    if len(sys.argv) not in (2, 3):
        sys.exit("usage: python treebank_check.py <code> [forms]")
    main(sys.argv[1], len(sys.argv) == 3)
