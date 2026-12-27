# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-661 string pass: the "Was AdaptKey alles kann" page's reorganization - the catalog's
# six category headers (d89_cat_01..06) and the promoted footer-note entry (d89_f49)
# are added, twelve entries are updated in place (f04, f07, f13, f14, f17, f20, f28),
# and the fifteen strings of the retired entries (f05, f06, f31, f34, f41, f42, f43,
# d89_footer_note) are removed. The English reference (values/strings.xml) was edited
# by hand; this script carries the same 20 additions/replacements and 15 removals into
# all 31 translation directories, with the per-locale texts from the four
# scratchpad/d661_strings_data*.py modules.
#
# Idempotent per name. Run from the repo root:
# python scratchpad/d661_strings.py
#
# Byte-level and fully in text coordinates (the §694 lesson): removals first, then
# in-place replacements, then insertions directly after their anchor element, all via
# regex over the decoded text and written back as UTF-8 without touching anything else.
# Plain-text values (real apostrophes/ampersands) are escaped here: & -> &amp; first,
# then ' -> \' (the files' own Android convention, cf. values-fr "n\'est").

import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
sys.stdout.reconfigure(encoding="utf-8")

from d661_strings_data1 import DATA as DATA1
from d661_strings_data2 import DATA as DATA2
from d661_strings_data3 import DATA as DATA3
from d661_strings_data4 import DATA as DATA4

ALL_DATA = {}
for part in (DATA1, DATA2, DATA3, DATA4):
    for locale, mapping in part.items():
        if locale in ALL_DATA:
            raise SystemExit(f"locale listed twice: {locale}")
        ALL_DATA[locale] = mapping

RES = Path("app/src/main/res")

# The fifteen strings of the retired catalog entries, uniform across all locales.
REMOVE = [
    "d89_f05_title", "d89_f05_desc",
    "d89_f06_title", "d89_f06_desc",
    "d89_f31_title", "d89_f31_desc",
    "d89_f34_title", "d89_f34_desc",
    "d89_f41_title", "d89_f41_desc",
    "d89_f42_title", "d89_f42_desc",
    "d89_f43_title", "d89_f43_desc",
    "d89_footer_note",
]


def escape(text: str) -> str:
    return text.replace("&", "&amp;").replace("'", "\\'")


def anchor_for(name: str) -> str:
    return "d89_learn_more" if name.startswith("d89_cat_") else "d89_f48_desc"


def main() -> None:
    expected_locales = {
        "values-az", "values-bs", "values-cs", "values-da", "values-de", "values-el",
        "values-es", "values-et", "values-fi", "values-fil", "values-fr", "values-hr",
        "values-hu", "values-id", "values-it", "values-lt", "values-lv", "values-ms",
        "values-nb", "values-nl", "values-pl", "values-pt", "values-ro", "values-ru",
        "values-sk", "values-sr", "values-sv", "values-sw", "values-tr", "values-uk",
        "values-uz",
    }
    if set(ALL_DATA) != expected_locales:
        raise SystemExit(f"locale mismatch: missing={expected_locales - set(ALL_DATA)} extra={set(ALL_DATA) - expected_locales}")

    cat_names = sorted(n for n in ALL_DATA["values-de"] if n.startswith("d89_cat_"))
    f49_names = [n for n in ALL_DATA["values-de"] if n.startswith("d89_f49_")]
    fixed_order = cat_names + f49_names
    for locale, mapping in ALL_DATA.items():
        if set(mapping) != set(ALL_DATA["values-de"]):
            raise SystemExit(f"{locale}: name set differs from values-de")

    failures = []
    for locale in sorted(ALL_DATA):
        path = RES / locale / "strings.xml"
        txt = path.read_bytes().decode("utf-8")
        notes = []

        for name in REMOVE:
            txt, n = re.subn(rf'[ \t]*<string name="{name}">.*?</string>\r?\n', "", txt, count=1)
            if n:
                notes.append(f"removed {name}")

        for name, text in ALL_DATA[locale].items():
            escaped = escape(text)
            if re.search(rf'<string name="{name}">', txt):
                txt, n = re.subn(
                    rf'(<string name="{name}">).*?(</string>)',
                    lambda m: m.group(1) + escaped + m.group(2),
                    txt, count=1,
                )
                if n != 1:
                    failures.append(f"{locale}: replace failed for {name}")
                else:
                    notes.append(f"replaced {name}")

        # Additions, in reverse dict order: each one lands directly after its anchor,
        # so iterating backwards yields the dict's own order in the file (the §694 trap).
        missing = [n for n in ALL_DATA[locale] if not re.search(rf'<string name="{n}">', txt)]
        cats = [n for n in missing if n.startswith("d89_cat_")]
        f49s = [n for n in missing if not n.startswith("d89_cat_")]
        for group, anchor in ((list(reversed(cats)), "d89_learn_more"), (list(reversed(f49s)), "d89_f48_desc")):
            for name in group:
                escaped = escape(ALL_DATA[locale][name])
                m = re.search(rf'[ \t]*<string name="{anchor}">.*?</string>(\r?\n)', txt)
                if not m:
                    failures.append(f"{locale}: anchor {anchor} not found for {name}")
                    continue
                insertion = f'    <string name="{name}">{escaped}</string>' + m.group(1)
                txt = txt[: m.end()] + insertion + txt[m.end():]
                notes.append(f"added {name} after {anchor}")

        if failures:
            continue
        path.write_bytes(txt.encode("utf-8"))
        print(f"{locale}: {len(notes)} change(s) ok")

    if failures:
        print("\nFAILURES:")
        for f in failures:
            print(" ", f)
        raise SystemExit(1)
    print(f"\n{len(ALL_DATA)} locales processed, fixed order: {', '.join(fixed_order)}")


if __name__ == "__main__":
    main()
