#!/usr/bin/env python3
# Verify all 32 locale files carry the three D-600 strings, and that no aapt-breaking
# unescaped straight apostrophe or raw ampersand sits inside the new string values.
import re
from pathlib import Path

RES = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "res"
NAMES = ("d506_pack_base_notice", "d601_imported_base_notice", "d602_pack_base_label")
bad = []
count = 0
for d in sorted(RES.glob("values*")):
    path = d / "strings.xml"
    if not path.exists():
        continue
    text = path.read_text(encoding="utf-8")
    count += 1
    for name in NAMES:
        m = re.search(rf'<string name="{name}">(.*?)</string>', text, re.S)
        if not m:
            bad.append(f"{d.name}: missing {name}")
            continue
        value = m.group(1)
        if re.search(r"(?<!\\)'", value):
            bad.append(f"{d.name}: unescaped apostrophe in {name}")
        if re.search(r"&(?!(amp|lt|gt|quot|apos|#\d+|#x[0-9a-fA-F]+);)", value):
            bad.append(f"{d.name}: raw ampersand in {name}")
        if value != value.strip() or "\n" in value:
            bad.append(f"{d.name}: {name} not single-line/trimmed")
print(f"locale files checked: {count}")
print("ALL OK" if not bad else "\n".join(bad))
