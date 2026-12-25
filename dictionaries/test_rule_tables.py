# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): tests for rule_tables.py and the Turkish verb of more_tables.py, with forms from printed grammars.
#
#   python -m unittest test_rule_tables

import unittest

import more_tables
import rule_tables
import treebank_check
import word_forms
from more_sources import tidy


class Rules(unittest.TestCase):
    def check(self, cells, expected):
        for surface, function in expected.items():
            wanted = set(function.split(";"))
            self.assertTrue(any(wanted == set(b.split(";")) for b in cells.get(surface, ())), f"{surface}: {cells.get(surface)}, not {function}")

    def test_turkish_verb(self):
        self.check(more_tables.turkish_verb("gitmek", "gider"), {
            "gider": "IND;AOR;3;SG", "gidiyorum": "IND;PRS;1;SG", "gidersem": "COND;AOR;1;SG", "gidiyorsa": "COND;PRS;3;SG", "gitmişti": "IND;PLUP;3;SG",
            "gitmiştir": "IND;PRF;3;SG", "gidebilir": "IND;AOR;3;SG;POT", "gidemez": "NEG;IND;AOR;3;SG;POT", "gidemiyorum": "NEG;IND;PRS;1;SG;POT",
            "gidemedi": "NEG;IND;PST;3;SG;POT", "giderken": "CONV", "gittikten": "PTCP;PST;ABL", "gittiğini": "PTCP;PST;PSS3;ACC", "gide": "OPT;3;SG",
            "gidişi": "NMLZ;NOM;SG;PSS3", "gitmektedir": "IND;PROG;PRS;3;SG", "gidene": "PTCP;PRS;ACT;SG;DAT"})
        self.check(more_tables.turkish_verb("yemek", "yer"), {"yiyor": "IND;PRS;3;SG", "yiyecek": "IND;FUT;3;SG", "yiyemem": "NEG;IND;AOR;1;SG;POT"})
        self.check(more_tables.turkish_verb("başlamak", "başlar"), {"başlıyor": "IND;PRS;3;SG", "başlayınca": "CONV", "başlayamadı": "NEG;IND;PST;3;SG;POT"})

    def test_turkish_aorist(self):
        for infinitive, aorist in (("gelmek", "gelir"), ("yapmak", "yapar"), ("anlatılmak", "anlatılır"), ("okumak", "okur"), ("görmek", "görür"), ("bakmak", "bakar")):
            self.assertEqual(aorist, more_tables.turkish_aorist(infinitive))

    def test_table_by_ending_equals_the_table_itself(self):
        # The stem of three syllables is computed through its last two.
        long = more_tables.turkish_verb("kullanılmak", "kullanılır")
        self.assertIn("kullanılmıştır", long)
        self.assertTrue(all(surface.startswith("kullan") for surface in long))

    def test_turkish_instrumental(self):
        self.check(more_tables.turkic_noun("amaç", "tr", "amac"), {"amaçla": "INS;SG", "amacıyla": "INS;SG;PSS3", "amacımla": "INS;SG;PSS1"})
        self.check(more_tables.turkic_noun("araba", "tr", "araba"), {"arabayla": "INS;SG", "arabanın": "GEN;SG"})

    def test_azerbaijani_verb(self):
        self.check(rule_tables.azerbaijani_verb("oxumaq"), {
            "oxuyuram": "IND;PRS;1;SG", "oxumur": "NEG;IND;PRS;3;SG", "oxumuşam": "IND;PRF;1;SG", "oxuyacağam": "IND;FUT;1;SG", "oxuyacaq": "IND;FUT;3;SG",
            "oxuduğunu": "PTCP;PST;PSS3;ACC", "oxumaram": "NEG;IND;AOR;1;SG", "oxumalıdır": "IND;PRS;3;SG;NEC;EMPH", "oxuyaraq": "CONV", "oxuyarkən": "CONV;PRS"})
        self.check(rule_tables.azerbaijani_verb("getmək"), {"gedir": "IND;PRS;3;SG", "getdi": "IND;PST;3;SG", "gedəcəyəm": "IND;FUT;1;SG", "getdiyim": "PTCP;PST;PSS1;NOM"})
        self.check(rule_tables.azerbaijani_verb("unutmaq"), {"unudur": "IND;PRS;3;SG", "unutdu": "IND;PST;3;SG"})
        self.assertIn("yatır", rule_tables.azerbaijani_verb("yatmaq"))

    def test_swahili_verb(self):
        wanted = {"alimsomea", "anakisoma"}
        cells = rule_tables.swahili_verb("soma", wanted)
        self.check(cells, {"nilisoma": "IND;PST;1;SG", "atasoma": "IND;FUT;3;SG", "wamesoma": "IND;PRF;3;PL", "hasomi": "NEG;IND;PRS;3;SG", "hawakusoma": "NEG;IND;PST;3;PL",
                           "sitasoma": "NEG;IND;FUT;1;SG", "asome": "SBJV;3;SG", "anayesoma": "REL;IND;PRS;3;SG", "anakisoma": "IND;PRS;3;SG;ARGAC3S", "kutosoma": "NFIN;NEG"})
        self.assertNotIn("anamsoma", cells)
        self.check(rule_tables.swahili_verb("la", set()), {"anakula": "IND;PRS;3;SG", "kula": "NFIN"})
        self.check(rule_tables.swahili_verb("jibu", set()), {"hajibu": "NEG;IND;PRS;3;SG", "ajibu": "SBJV;3;SG"})

    def test_tagalog_classes(self):
        classes = {name: places for name, _, *places in rule_tables.tagalog_classes("sulat")}
        self.assertEqual([["sumulat"], ["sumulat"], ["sumusulat"], ["susulat"]], classes["um"])
        self.assertEqual([["magsulat"], ["nagsulat"], ["nagsusulat"], ["magsusulat"]], classes["mag"])
        self.assertIn("sinusulat", classes["in"][2])
        self.assertIn("sinulatan", classes["an"][1])
        self.assertIn("isinulat", classes["i"][1])
        self.assertIn("nanakit", {n: p for n, _, *p in rule_tables.tagalog_classes("sakit")}["mang"][1])
        self.assertIn("basahin", rule_tables.suffixed("basa", "in"))
        self.assertIn("inumin", rule_tables.suffixed("inom", "in"))
        self.assertIn("lakarin", rule_tables.suffixed("lakad", "in"))
        self.assertIn("nag-aaral", {n: p for n, _, *p in rule_tables.tagalog_classes("aral")}["mag"][2])

    def test_tagalog_linker(self):
        self.assertEqual(["magandang", "bayang", None], [rule_tables.linked(w) for w in ("maganda", "bayan", "tubig")])

    def test_owner_is_no_repetition(self):
        cells = {"kişinin": {"GEN;SG", "GEN;SG;PSS2"}, "geldi": {"IND;PST", "IND;PST;3;SG"}}
        tidy(cells)
        self.assertEqual({"kişinin": {"GEN;SG", "GEN;SG;PSS2"}, "geldi": {"IND;PST;3;SG"}}, cells)

    def test_dotted_capital(self):
        self.assertEqual("istanbul", word_forms.lower("İstanbul"))

    def test_passive_of_the_treebank(self):
        for active, passive in (("yapmak", "yapılmak"), ("bilmek", "bilinmek"), ("etmek", "edilmek"), ("başlamak", "başlanmak")):
            self.assertIn(passive, treebank_check.turkic_passives(active))


if __name__ == "__main__":
    unittest.main()
