# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688: the rules of the data round for all languages.   python -m unittest test_language_round

import json
import unittest

import calibrate
import language_round
import repair_links
import word_forms
from extract_forms import BASE, Extractor, load_config, merged


def extractor(**own):
    config = merged(json.loads((BASE / "forms_common.json").read_text(encoding="utf-8")), own)
    return Extractor(config)


def form(text, *tags):
    return {"form": text, "tags": list(tags)}


class ExtractionTest(unittest.TestCase):
    def cells(self, entry, **own):
        result = extractor(**own).entry(entry)
        return result and result[3]

    def test_stress_marks_go_and_letters_stay(self):
        russian = extractor(strip_accents=[["\u0301\u0300", "аеиоуыэюя"]])
        self.assertEqual("замок", russian.plain("за́мок"))
        self.assertEqual("мой ёж", russian.plain("мой ёж"))
        croatian = extractor(strip_accents=[["\u0301\u0300\u0304", "aeiour"]])
        self.assertEqual("noć", croatian.plain("nȍć".replace("ȍ", "ō")))

    def test_one_cell_with_two_functions_becomes_two(self):
        cells = self.cells({"word": "cat", "pos": "noun", "forms": [form("cat", "accusative", "nominative", "singular")]})
        self.assertEqual({"ACC;SG", "NOM;SG"}, set(cells["cat"]))

    def test_a_form_with_an_unclear_function_is_kept_but_answers_nothing(self):
        cells = self.cells({"word": "senti", "pos": "verb", "forms": [form("senstu", "error-unrecognized-form")]}, unspecified=["V"])
        self.assertEqual({"UNSPEC"}, set(cells["senstu"]))

    def test_the_page_of_an_inflected_form_is_skipped(self):
        rule = {"lemma_must_be": {"N": "SG"}}
        forms = [form("chien", "singular"), form("chiens", "plural")]
        self.assertIsNone(self.cells({"word": "chiens", "pos": "noun", "forms": forms}, **rule))
        self.assertIsNotNone(self.cells({"word": "chien", "pos": "noun", "forms": forms}, **rule))

    def test_all_configs_load(self):
        for path in BASE.glob("*/forms_config.json"):
            Extractor(load_config(path.parent.name))


class CalibrationTest(unittest.TestCase):
    def new(self, word, old, linked=False, known=True, **listed):
        frequencies = {"jest": 1000, "todavía": 5000, "todavia": 4000, **listed}
        settings = (frequencies, {"party": 100000}, 1.0, 100, False, 1e9, calibrate.accented_twins(frequencies))
        return calibrate.calibrated(word, old, linked, known, False, settings)

    def test_far_off_values_move_and_close_ones_stay(self):
        self.assertEqual(900, self.new("jest", 900))
        self.assertEqual(251, self.new("jest", 10))
        self.assertLess(self.new("kategorio", 95000, linked=True), 1000)

    def test_foreign_words_and_forgotten_accents_are_not_raised(self):
        self.assertEqual(10, self.new("party", 10, known=False, party=2000))
        self.assertEqual(10, self.new("todavia", 10, known=False))

    def test_a_real_word_stays_safe_from_its_neighbour(self):
        before = {"haus": 1000, "hais": 100}
        after = {"haus": 75000, "hais": 5}
        self.assertEqual(1, calibrate.keep_safe(before, after, lambda word: True, "qwertz"))
        self.assertEqual(1000, after["hais"])


class RoundTest(unittest.TestCase):
    def test_new_words_need_a_source_and_are_no_names(self):
        heads = {"det": {("det", "PRO")}, "peter": {("Peter", "PROPN")}, "party": {("party", "N")}}
        frequencies = {"det": 500000, "peter": 90000, "party": 3000, "xyz": 90000}
        new = language_round.vocabulary([["og", "5", "OTHER"]], [], heads, frequencies, {"party": 90000}, 0.05, {})
        self.assertEqual({"det"}, set(new))

    def test_the_neighbours_spelling_is_recognised(self):
        self.assertTrue(language_round.neighbour_spelling("negde", {"negdje"}, False) or
                        language_round.neighbour_spelling("dete", {"dijete", "djete"}, False))
        self.assertTrue(language_round.neighbour_spelling("посјетитељ", {"посетитељ"}, True))
        self.assertFalse(language_round.neighbour_spelling("centra", {"centar"}, False))

    def test_a_forgotten_base_form_gets_no_link(self):
        forms = word_forms.Forms()
        forms.add("commer", "V", "", {"commer": ["NFIN"], "comme": ["IND;PRS;1;SG"]})
        words = {"comme": ("comme", 100000), "commer": ("commer", 2)}
        allowed = {"V": ["VERB"]}
        self.assertEqual((True, "commer"), repair_links.best_lemma(forms, "comme", {"VERB"}, allowed, words))
        self.assertEqual((False, None), repair_links.best_lemma(forms, "comme", {"VERB"}, allowed, words, 0.005))


if __name__ == "__main__":
    unittest.main()
