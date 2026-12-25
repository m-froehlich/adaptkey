# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): splits the Wikidata lexeme dump (CC0) into one small file per language.
#
#   7z x -so dumps/wikidata/lexemes.json.bz2 | python wikidata_lexemes.py
#
# Output: dumps/<code>/wikidata.jsonl.gz, one line per lexeme: {"id", "lemma", "pos", "forms": [[form, [feature items]]]}, items as "Q...".
# more_sources.py reads them. Prints how many lexemes and forms every language has.

import gzip
import json
import re
import sys
from collections import Counter

import word_forms

LANGUAGES = {"Q9058": "sk", "Q9083": "lt", "Q9078": "lv", "Q9072": "et", "Q9237": "ms", "Q34057": "tl", "Q6654": "hr", "Q9303": "bs",
             "Q9299": "sr", "Q9301": "sh", "Q7838": "sw", "Q9264": "uz", "Q9292": "az", "Q9240": "id"}
LANGUAGE = re.compile(r'"language":"(Q\d+)"')


def main():
    counts = Counter()
    files = {}
    for line in sys.stdin.buffer:
        text = line.decode("utf-8").rstrip().rstrip(",")
        found = LANGUAGE.search(text)
        if not found or not text.startswith("{"):
            continue
        counts[found[1]] += 1
        code = LANGUAGES.get(found[1])
        if not code:
            continue
        lexeme = json.loads(text)
        forms = [[value["value"], form["grammaticalFeatures"]] for form in lexeme["forms"] for value in form["representations"].values()]
        counts[code + " forms"] += len(forms)
        if code not in files:
            folder = word_forms.BASE / "dumps" / code
            folder.mkdir(exist_ok=True)
            files[code] = gzip.open(folder / "wikidata.jsonl.gz", "wt", encoding="utf-8", compresslevel=3)
        lemma = next(iter(lexeme["lemmas"].values()))["value"]
        files[code].write(json.dumps({"id": lexeme["id"], "lemma": lemma, "pos": lexeme["lexicalCategory"], "forms": forms}, ensure_ascii=False) + "\n")
    for file in files.values():
        file.close()
    for item, code in LANGUAGES.items():
        print(code, counts[item], "lexemes", counts[code + " forms"], "forms")
    print(counts.most_common(45))


if __name__ == "__main__":
    main()
