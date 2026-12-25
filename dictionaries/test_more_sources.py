# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): the rules of more_sources.py, on words anybody can look up.
#
#   python test_more_sources.py

import unittest

import more_sources
from more_sources import Joined


def form(text, *tags):
    return {"form": text, "tags": list(tags)}


def functions(cells):
    """{function: {forms}}"""
    result = {}
    for surface, bundles in cells.items():
        for b in bundles:
            result.setdefault(b, set()).add(surface)
    return result


def slovak(text):
    return functions(more_sources.slovak_noun({"forms": [form(word) for word in text.split()]}) or {})


def joined(paradigms, wanted=()):
    result = Joined.__new__(Joined)
    result.paradigms, result.index, result.counts = [], more_sources.defaultdict(list), more_sources.Counter()
    result.differ, result.used, result.wanted = [], set(), set(wanted)
    for paradigm in paradigms:
        result.append(*paradigm)
    return result


class SlovakTables(unittest.TestCase):
    def test_feminine_genitive_singular_is_the_nominative_plural(self):
        voda = slovak("singular plural nominative voda vody genitive vôd dative vode vodám accusative vodu locative vodách instrumental vodou vodami")
        self.assertEqual({"vody"}, voda["GEN;SG"])
        self.assertEqual({"vôd"}, voda["GEN;PL"])
        self.assertEqual({"vodu"}, voda["ACC;SG"])
        self.assertEqual({"vody"}, voda["ACC;PL"])
        self.assertEqual({"vode"}, voda["LOC;SG"])

    def test_animate_masculine_takes_the_accusative_from_the_genitive(self):
        muz = slovak("singular plural nominative muž muži mužovia genitive muža mužov dative mužovi mužom accusative locative mužoch instrumental mužmi")
        self.assertEqual({"muža"}, muz["ACC;SG"])
        self.assertEqual({"mužov"}, muz["ACC;PL"])
        self.assertEqual({"mužom"}, muz["INS;SG"])

    def test_says_nothing_where_thing_and_animal_look_alike(self):
        self.assertNotIn("ACC;SG", slovak("singular plural nominative stroj stroje genitive stroja strojov dative stroju strojom accusative "
                                          "locative strojoch instrumental strojmi"))

    def test_verb_from_its_infinitive(self):
        pracovat = functions(more_sources.grow_slovak("pracovať", "V", set(), {"pracovať": {"NFIN"}}))
        self.assertEqual({"pracuje"}, pracovat["IND;PRS;3;SG"])
        self.assertEqual({"pracovala"}, pracovat["FEM;PTCP;PST;SG;ACT"])
        self.assertEqual({"nepracuje"}, pracovat["NEG;IND;PRS;3;SG"])

    def test_no_syllable_is_long_after_a_long_one(self):
        self.assertIn("chváli", more_sources.slovak_verb("chváliť", {}))
        self.assertIn("robí", more_sources.slovak_verb("robiť", {}))
        self.assertNotIn("vypí", more_sources.slovak_verb("vypiť", {}))


class Lithuanian(unittest.TestCase):
    def test_verb_from_three_principal_parts(self):
        mesti = functions(more_sources.conjugated("mesti", "meta", "metė"))
        self.assertEqual({"mečiau"}, mesti["IND;PST;1;SG"])
        self.assertEqual({"mesiu"}, mesti["IND;FUT;1;SG"])
        self.assertEqual({"mestų"}, mesti["COND;3"])

    def test_imperative_drops_the_k_of_the_stem(self):
        self.assertEqual({"lauk"}, functions(more_sources.conjugated("laukti", "laukia", "laukė"))["IMP;2;SG"])

    def test_noun_softens_its_stem(self):
        self.assertEqual({"medžio"}, functions(more_sources.declined_lithuanian("medis", "is"))["GEN;SG"])

    def test_participle_is_declined(self):
        grown = functions(more_sources.grow_lithuanian("rašyti", "V", set(), {"rašytas": {"PTCP;PASS;PST"}}))
        self.assertEqual({"rašytos"}, grown["GEN;FEM;PTCP;PASS;PST;SG"])


    def test_corrects_the_present_passive_participle(self):
        cells = {"gauti": {"NFIN"}, "gauna": {"IND;PRS;3"}, "gaunomas": {"PTCP;PASS;PRS"}}
        grown = functions(more_sources.grow_lithuanian("gauti", "V", set(), cells))
        self.assertNotIn("gaunomas", cells)
        self.assertIn("gaunama", grown["NOM;FEM;PTCP;PASS;PRS;SG"])


class Lexicon(unittest.TestCase):
    def test_reads_the_tags(self):
        self.assertEqual(("N", {"FEM"}, "GEN;SG"), more_sources.multext("Ncfsg", "crkve"))
        self.assertEqual(("V", set(), "IND;PRS;3;PL"), more_sources.multext("Vmr3p", "rade"))
        self.assertEqual(("V", set(), "FEM;PTCP;PST;SG;ACT"), more_sources.multext("Vmp-sf", "radila"))
        self.assertEqual(("ADJ", set(), "SPRL;ACC;FEM;PL"), more_sources.multext("Agsfpay", "najveće"))

    def test_cyrillic(self):
        self.assertEqual("љубав", more_sources.cyrillic("ljubav"))
        self.assertEqual("Његош", more_sources.cyrillic("Njegoš"))


class Estonian(unittest.TestCase):
    def test_comparative_is_declined(self):
        self.assertEqual({"suuremaid"}, functions(more_sources.grow_estonian("suur", "ADJ", set(), {"suurem": {"CMPR"}}))["CMPR;PRT;PL"])


class Joining(unittest.TestCase):
    def test_known_function_replaces_the_mark_for_an_unknown_one(self):
        result = joined([("raditi", "V", set(), {"raditi": {"NFIN"}, "radeći": {"UNSPEC"}})])
        result.add("raditi", "V", set(), {"raditi": {"NFIN"}, "radeći": {"CONV;PRS"}, "radi": {"IND;PRS;3;SG"}})
        self.assertEqual(1, len(result.paradigms))
        self.assertEqual({"CONV;PRS"}, result.paradigms[0][3]["radeći"])
        self.assertIn("radi", result.paradigms[0][3])

    def test_other_gender_is_another_word(self):
        result = joined([("bol", "N", {"FEM"}, {"bol": {"NOM;SG"}, "boli": {"GEN;SG"}})])
        result.add("bol", "N", {"MASC"}, {"bol": {"NOM;SG"}, "bola": {"GEN;SG"}})
        self.assertEqual(2, len(result.paradigms))

    def test_misspelling_nobody_writes_gives_way(self):
        result = joined([("milostiv", "ADJ", set(), {"milostiv": {"POS;NOM;MASC;SG"}, "milostie": {"POS;NOM;FEM;PL"}})], {"milostiv", "milostive"})
        result.add("milostiv", "ADJ", set(), {"milostiv": {"POS;NOM;MASC;SG"}, "milostive": {"POS;NOM;FEM;PL"}})
        self.assertNotIn("milostie", result.paradigms[0][3])

    def test_undeclined_surname_stays_apart(self):
        result = joined([("Jukić", "PROPN", set(), {"Jukić": {"NOM;SG"}, "Jukića": {"GEN;SG"}})])
        result.add("Jukić", "PROPN", {"FEM"}, {"Jukić": {"NOM;SG", "GEN;SG"}})
        self.assertEqual({"NOM;SG"}, result.paradigms[0][3]["Jukić"])


if __name__ == "__main__":
    unittest.main()
