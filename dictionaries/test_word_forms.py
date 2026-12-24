# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): tests for extract_forms.py and word_forms.py. Run: python -m unittest test_word_forms

import json
import tempfile
import unittest
from pathlib import Path

import extract_forms
import quality_gate
import word_forms

GERMAN = json.loads((Path(__file__).parent / "de" / "forms_config.json").read_text(encoding="utf-8"))


def form(text, tags, **more):
    return {"form": text, "tags": tags.split(), **more}


class WordFormsTest(unittest.TestCase):
    def setUp(self):
        self.forms = word_forms.Forms()
        self.forms.add("Junge", "N", "MASC", {"Junge": ["NOM;SG"], "Jungen": ["ACC;SG", "NOM;PL"]})
        self.forms.add("Junges", "N", "NEUT", {"Junges": ["NOM;SG"], "Junge": ["NOM;PL"]})
        self.forms.add("jung", "ADJ", "", {"jung": ["POS;PRED"], "junge": ["POS;STR;NOM;PL"], "jünger": ["CMPR;PRED"]})
        self.forms.add("machen", "V", "", {"machen": ["NFIN"], "gemacht": ["PTCP;PST"], "macht": ["IND;PRS;3;SG"]})
        self.forms.add("sein", "V", "", {"sein": ["NFIN"], "ist": ["IND;PRS;3;SG"], "war": ["IND;PST;3;SG"]})
        self.forms.add("Tag", "N", "MASC", {"Tag": ["NOM;SG"], "Tages": ["GEN;SG"], "Tags": ["GEN;SG"]})

    def lemmas(self, surface):
        return sorted(self.forms.lemma(x) for x in self.forms.lexemes_of(surface))

    def test_a_word_belongs_to_all_its_lexemes_whatever_its_casing(self):
        self.assertEqual(["Junge", "Junges", "jung"], self.lemmas("junge"))
        self.assertEqual(["Junge", "Junges", "jung"], self.lemmas("Junge"))

    def test_prefix_umlaut_and_suppletive_forms_are_found(self):
        self.assertEqual(["machen"], self.lemmas("gemacht"))
        self.assertEqual(["jung"], self.lemmas("jünger"))
        self.assertEqual(["sein"], self.lemmas("war"))

    def test_a_form_the_paradigm_does_not_have_is_unknown(self):
        self.assertEqual([], self.lemmas("gemachen"))
        self.assertEqual([], self.lemmas("Jungenen"))

    def test_variants_are_all_returned_in_true_casing(self):
        found = self.forms.forms("tag", ["GEN", "SG"])
        self.assertEqual(["Tages", "Tags"], sorted(f for f, _, _ in found))

    def test_features_must_come_from_one_bundle(self):
        # "Jungen" is ACC;SG and NOM;PL - it must not answer a question for ACC;PL.
        self.assertEqual([], self.forms.forms("Junge", ["ACC", "PL"]))

    def test_round_trip_through_the_file(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "forms.tsv"
            self.forms.write(path)
            loaded = word_forms.read(path)
            again = Path(folder) / "again.tsv"
            loaded_cells = sorted((loaded.lemma(x), x[2], sorted((s, sorted(b)) for s, b in loaded.cells(x).items()))
                                  for x in loaded.lexemes)
            own_cells = sorted((self.forms.lemma(x), x[2], sorted((s, sorted(b)) for s, b in self.forms.cells(x).items()))
                               for x in self.forms.lexemes)
            self.assertEqual(own_cells, loaded_cells)
            loaded.write(again)
            self.assertEqual(path.read_bytes(), again.read_bytes())

    def test_a_lemma_outside_its_own_paradigm_is_kept_but_is_no_form(self):
        self.forms.add("Eltern", "N", "PLONLY", {"Elternteile": ["NOM;PL"]})
        lexeme = self.forms.lexemes[-1]
        self.assertEqual("Eltern", self.forms.lemma(lexeme))
        self.assertEqual({"Elternteile"}, set(self.forms.cells(lexeme)))

    def test_broken_files_are_refused_with_the_line(self):
        for text in ("#forms\t2\n", "#forms\t1\nB\t\nP\t+:7\n", "#forms\t1\nB\t\nP\t+:0\nL\tx\t3\tN\t\n",
                     "#forms\t1\nB\t\nL\tx\n", "#forms\t1\nB\tNOM\n"):
            with tempfile.TemporaryDirectory() as folder:
                path = Path(folder) / "forms.tsv"
                path.write_text(text, encoding="utf-8", newline="\n")
                with self.assertRaises(ValueError):
                    word_forms.read(path)


class QualityGateTest(unittest.TestCase):
    def check(self, bundles, rows, exceptions=None):
        with tempfile.TemporaryDirectory() as folder:
            forms = word_forms.Forms()
            forms.add("Stamm", "N", "MASC", {"Stamm": ["NOM;SG"], "Stämme": bundles})
            forms.write(Path(folder) / "forms.tsv")
            if exceptions:
                (Path(folder) / "forms_exceptions.tsv").write_text(exceptions, encoding="utf-8")
            return quality_gate.forms_checks(str(Path(folder) / "dict.tsv"), rows)

    def test_right_and_unknown_words_pass(self):
        rows = [("Stämme", 1, {"NOUN"}, "Stamm"), ("Bäume", 1, {"NOUN"}, "Baum"), ("Stamm", 1, {"NOUN"}, "")]
        self.assertEqual((1, None, [], []), self.check(["NOM;PL"], rows))

    def test_wrong_link_fails_unless_it_is_an_exception(self):
        rows = [("Stämme", 1, {"NOUN"}, "stammen")]
        self.assertEqual([("Stämme", "stammen", ["stamm"])], self.check(["NOM;PL"], rows)[3])
        self.assertEqual([], self.check(["NOM;PL"], rows, "Stämme\tstammen\treason\n")[3])

    def test_unknown_feature_fails(self):
        self.assertEqual(["NOMM"], self.check(["NOMM;PL"], [])[2])

    def test_without_a_form_layer_nothing_is_checked(self):
        with tempfile.TemporaryDirectory() as folder:
            self.assertIsNone(quality_gate.forms_checks(str(Path(folder) / "dict.tsv"), []))


class ExtractFormsTest(unittest.TestCase):
    def setUp(self):
        self.extractor = extract_forms.Extractor(GERMAN)

    def entry(self, word, pos, forms, **more):
        return self.extractor.entry({"word": word, "pos": pos, "forms": forms, **more})

    def test_noun_with_gender(self):
        _, pos, inherent, cells = self.entry(
            "Haus", "noun", [form("Haus", "nominative singular"), form("Häusern", "dative plural"),
                             form("Häuschen", "diminutive")], tags=["neuter"])
        self.assertEqual(("N", "NEUT"), (pos, inherent))
        self.assertEqual({"Haus": {"NOM;SG"}, "Häusern": {"DAT;PL"}}, dict(cells))

    def test_article_and_pronoun_are_stripped(self):
        cells = self.entry("Beamter", "noun", [form("des Beamten", "genitive singular", raw_tags=[
            "schwache Deklination mit bestimmtem Artikel"])])[3]
        self.assertEqual({"Beamten": {"WEAK;GEN;SG"}}, dict(cells))
        cells = self.entry("gehen", "verb", [form("er/sie/es geht", "third-person singular present active indicative")])[3]
        self.assertEqual({"geht": {"IND;PRS;3;SG"}}, dict(cells))

    def test_verb_row_with_pronoun_column(self):
        cells = self.entry("gehen", "verb", [form("gehe", "present", pronouns=["ich"]), form("geh!", "imperative singular"),
                                             form("ich bin gegangen", "first-person singular perfect active indicative"),
                                             form("gegangen", "participle-2 perfect")])[3]
        self.assertEqual({"gehe": {"IND;PRS;1;SG"}, "geh": {"IMP;2;SG"}, "gegangen": {"PTCP;PST"}}, dict(cells))

    def test_predicative_adjective_has_no_gender_or_number(self):
        cells = self.entry("groß", "adj", [form("er ist groß", "positive predicative singular masculine"),
                                           form("größer", "comparative")])[3]
        self.assertEqual({"groß": {"POS;PRED"}, "größer": {"CMPR;PRED"}}, dict(cells))

    def test_unknown_tag_drops_the_form_and_is_reported(self):
        self.assertIsNone(self.entry("Haus", "noun", [form("Haus", "nominative singular martian")]))
        self.assertEqual(1, self.extractor.dropped["N tag unknown: martian"])

    def test_homographs_stay_apart_but_repeated_entries_merge(self):
        found = extract_forms.defaultdict(list)
        day = ("Tag", "N", "MASC", {"Tag": {"NOM;SG"}, "Tage": {"NOM;PL"}})
        jazz = ("Tag", "N", "MASC", {"Tag": {"NOM;SG"}, "Tags": {"NOM;PL"}})
        for lexeme in (day, jazz, day, ("Tag", "N", "MASC", {"Tag": {"NOM;SG"}})):
            extract_forms.merge(found, lexeme)
        self.assertEqual(2, len(found[("Tag", "N", "MASC")]))

    def test_inflected_article_is_no_lemma_of_its_own(self):
        found = extract_forms.defaultdict(list)
        cells = {"der": {"NOM;MASC;SG"}, "dem": {"DAT;MASC;SG"}}
        extract_forms.merge(found, ("dem", "DET", "ART", cells))
        extract_forms.merge(found, ("der", "DET", "DEF;ART;GOV.WEAK", cells))
        extract_forms.drop_inflected_lemmas(found, GERMAN)
        self.assertEqual(["der"], [key[0] for key, paradigms in found.items() if paradigms])


if __name__ == "__main__":
    unittest.main()
