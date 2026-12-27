# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-661 verification: XML-parses every strings.xml, compares name sets against the
# English reference, checks the retired entries are gone everywhere, the new entries
# present everywhere, the two insertion anchors intact, and no BOM. Run from repo root:
# python scratchpad/d661_verify_strings.py

import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

sys.stdout.reconfigure(encoding="utf-8")

RES = Path("app/src/main/res")
REMOVE = [
    "d89_f05_title", "d89_f05_desc", "d89_f06_title", "d89_f06_desc",
    "d89_f31_title", "d89_f31_desc", "d89_f34_title", "d89_f34_desc",
    "d89_f41_title", "d89_f41_desc", "d89_f42_title", "d89_f42_desc",
    "d89_f43_title", "d89_f43_desc", "d89_footer_note",
]
NEW = [
    "d89_cat_01_title", "d89_cat_02_title", "d89_cat_03_title",
    "d89_cat_04_title", "d89_cat_05_title", "d89_cat_06_title",
    "d89_f49_title", "d89_f49_desc",
]


def names_of(path):
    root = ET.parse(path).getroot()
    return {s.get("name") for s in root.iter("string")}


ref = names_of(RES / "values/strings.xml")
ok = True
files = sorted(p for p in RES.glob("values-*/strings.xml") if p.parent.name != "values-night")
for d in files:
    raw = d.read_bytes()
    txt = raw.decode("utf-8")
    ns = names_of(d)
    problems = []
    if ns != ref:
        problems.append(f"name set differs: missing={sorted(ref - ns)[:8]} extra={sorted(ns - ref)[:8]}")
    leftovers = [n for n in REMOVE if f'<string name="{n}"' in txt]
    if leftovers:
        problems.append(f"leftovers: {leftovers}")
    for n in NEW:
        if f'<string name="{n}">' not in txt:
            problems.append(f"missing new {n}")
    if not re.search(r'<string name="d89_learn_more">.*?</string>\r?\n    <string name="d89_cat_01_title">', txt):
        problems.append("cats not directly after learn_more")
    if not re.search(r'<string name="d89_f48_desc">.*?</string>\r?\n    <string name="d89_f49_title">', txt):
        problems.append("f49 not directly after f48_desc")
    if raw[:3] == b"\xef\xbb\xbf":
        problems.append("BOM appeared")
    if problems:
        ok = False
        print(d.parent.name, "PROBLEMS:", problems)
    else:
        print(d.parent.name, "ok,", len(ns), "strings")

print("values (en) ok,", len(ref), "strings")
print("ALL OK" if ok else "FAILURES PRESENT")
raise SystemExit(0 if ok else 1)
