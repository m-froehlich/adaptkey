# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-711: python -m unittest test_core_round

import tempfile
import unittest
from unittest import mock

import core_round
import word_forms


class CoreRoundTest(unittest.TestCase):

    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.base = word_forms.Path(folder.name)
        (self.base / "xx").mkdir()
        self.write("dict.tsv", "tako\t80000\tOTHER\nrako\t13\tNOUN,OTHER\ntaka\t400\tOTHER\nke\t5\tOTHER\nje\t900000\tVERB\n")
        for patched in (mock.patch.object(word_forms, "BASE", self.base),
                        mock.patch.object(word_forms, "dictionary_path", lambda code: self.base / code / "dict.tsv")):
            patched.start()
            self.addCleanup(patched.stop)

    def write(self, name, text):
        (self.base / "xx" / name).write_text(text, encoding="utf-8")

    def test_a_slip_is_accepted_and_a_real_choice_is_protected(self):
        self.write("dict.tsv", "tako\t80000\tOTHER\nrako\t13\tNOUN,OTHER\ntaki\t60000\tOTHER\ntaku\t400\tOTHER\n")
        work = core_round.Round("xx", False)
        work.protect()
        self.assertEqual(13, work.by_word["rako"][1])
        self.assertEqual(800, work.by_word["taku"][1])

    def test_short_words_stay_correctable_unless_decided_otherwise(self):
        work = core_round.Round("xx", False)
        self.assertTrue(work.accepted(12000, "ke"))
        self.write("core_words.tsv", "ke\traise\n")
        self.assertFalse(core_round.Round("xx", False).accepted(12000, "ke"))

    def test_the_first_decision_about_a_word_counts(self):
        self.write("core_words.tsv", "# comment\ntako taka\tB\ntako\tD\n")
        self.assertEqual("B", core_round.Round("xx", False).kind("tako"))

    def test_everyday_pairs_take_turns_with_those_of_the_corpus(self):
        self.write("core_pairs.tsv", "dobro\tjutro sam je vam nam hvala\n")
        pairs = [f"dobro\tw{i}\t{1000 - i}\n" for i in range(20)] + ["drugo\tje\t7\n"]
        merged = core_round.merged_pairs("xx", pairs)
        self.assertEqual([], core_round.shown("xx", merged))
        self.assertIn("drugo\tje\t7\n", merged)
        counts = {line.split("\t")[1]: int(line.split("\t")[2]) for line in merged if line.startswith("dobro")}
        first = sorted(counts, key=lambda word: -counts[word])[:12]
        self.assertIn("w0", first)
        self.assertIn("w3", first)


if __name__ == "__main__":
    unittest.main()
