# -*- coding: utf-8 -*-
"""D-652 M4: extract the current c06/onboarding model strings from every locale.

Writes scratchpad/qwen3-m4-strings-current.tsv with one row per locale:
locale \t paragraphs(count) \t intro \t body \t details(paragraph index 3 only)
"""
import re, pathlib, sys

ROOT = pathlib.Path(r"D:\workspace-ai\adapt-key\app\src\main\res")
OUT = pathlib.Path(r"D:\workspace-ai\adapt-key\scratchpad\qwen3-m4-strings-current.tsv")

LOCALES = ["values"] + [p.name[len("values-"):] for p in sorted(ROOT.glob("values-*"))
                        if (p / "strings.xml").is_file() and p.name != "values-night"]

def read_string(path, name):
    text = path.read_text(encoding="utf-8")
    m = re.search(r'<string name="%s">(.*?)</string>' % re.escape(name), text, re.S)
    return m.group(1) if m else None

rows = []
for loc in LOCALES:
    d = ROOT / ("values" if loc == "values" else "values-" + loc)
    path = d / "strings.xml"
    intro = read_string(path, "c06_model_intro")
    body = read_string(path, "onboarding_model_body")
    details = read_string(path, "c06_model_details")
    if details is None:
        rows.append((loc, "MISSING", "", "", ""))
        continue
    paras = details.split("\\n\\n")
    family = paras[3] if len(paras) > 3 else "(NO-PARAGRAPH-3)"
    rows.append((loc, str(len(paras)), intro or "", body or "", family))

with OUT.open("w", encoding="utf-8", newline="\n") as f:
    for r in rows:
        f.write("\t".join(r) + "\n")

print("locales:", len(rows))
for r in rows:
    print(r[0], "paras=" + r[1], "intro273=" + str("273" in r[2]), "body273=" + str("273" in r[3]))
