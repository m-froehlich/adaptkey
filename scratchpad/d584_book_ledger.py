# -*- coding: utf-8 -*-
"""D-584: book Q11 (bigram hygiene/revision) for de and en in the quality ledger.
Append-only discipline: cells - -> x only, weights/ids untouched; source drops its
'planned' prefix per the ledger's landed-convention (see Q10's landed D-573)."""
import io, sys
sys.stdout.reconfigure(encoding="utf-8", errors="backslashreplace")

PATH = "dictionaries/quality_ledger.tsv"
LANGS = ["az","bs","cs","da","de","el","en","es","et","fi","fr","hr","hu","id","it","lt","lv",
         "ms","nb","nl","pl","pt","ro","ru","sk","sr","sv","sw","tl","tr","uk","uz"]

lines = io.open(PATH, encoding="utf-8").read().split("\n")
out = []
booked = []
for line in lines:
    if line.startswith("Q11\t"):
        p = line.split("\t")
        assert p[0] == "Q11" and p[1] == "3" and p[2] == "y", "Q11 meta drifted: %r" % p[:5]
        assert p[5] == "Q11", "doc column drift: %r" % p[5]
        cols = p[6:]
        assert len(cols) == len(LANGS), "column count drift: %d vs %d" % (len(cols), len(LANGS))
        lookup = dict(zip(LANGS, cols))
        for lang in ("de", "en"):
            assert lookup[lang] in ("-", "n", "x"), "bad cell %s: %r" % (lang, lookup[lang])
            if lookup[lang] == "-":
                lookup[lang] = "x"
                booked.append(lang)
            else:
                booked.append(lang + "(was " + lookup[lang] + ")")
        p[4] = p[4].replace("planned D-584", "D-584")
        line = "\t".join(p[:6] + [lookup[l] for l in LANGS])
    out.append(line)
io.open(PATH, "w", encoding="utf-8", newline="").write("\n".join(out))
print("booked:", booked)
