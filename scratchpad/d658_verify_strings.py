# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-658: integrity check for the string pass - every locale file must parse as XML, carry exactly
# the reference names (via the same logic as UiLocaleConsistencyTest), and keep its CRLF/LF mix.

import sys
import xml.etree.ElementTree as ET
from pathlib import Path

sys.stdout.reconfigure(encoding="utf-8")

RES = Path("app/src/main/res")
ref_names = {el.attrib["name"] for el in ET.parse(RES / "values/strings.xml").getroot().findall("string")}
print(f"reference names: {len(ref_names)}")

bad = 0
dirs = sorted(p for p in RES.iterdir() if p.is_dir() and p.name.startswith("values-") and p.name != "values-night")
for d in dirs:
    path = d / "strings.xml"
    raw = path.read_bytes()
    crlf = raw.count(b"\r\n")
    lf = raw.count(b"\n") - crlf
    try:
        names = {el.attrib["name"] for el in ET.parse(path).getroot().findall("string")}
    except ET.ParseError as e:
        print(f"{d.name}: PARSE ERROR {e}")
        bad += 1
        continue
    missing = ref_names - names
    extra = names - ref_names
    if missing or extra:
        print(f"{d.name}: missing={sorted(missing)[:3]} extra={sorted(extra)[:3]}")
        bad += 1
        continue
    new_names = [n for n in ref_names if n.startswith("d89_f4")]
    if sum(1 for n in new_names if f'name="{n}"' in raw.decode("utf-8")) != len(new_names):
        print(f"{d.name}: f40-f48 block incomplete")
        bad += 1
        continue
    if lf > 30:
        print(f"{d.name}: LF count grew? crlf={crlf} lf-only={lf}")
        bad += 1
        continue
    print(f"{d.name}: ok (crlf={crlf}, lf-only={lf})")
print("ALL OK" if bad == 0 else f"{bad} problem file(s)")
