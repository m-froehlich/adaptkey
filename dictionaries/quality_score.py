#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
"""D-597: compute and check the language-pack quality scores from `quality_ledger.tsv`.

The ledger is the single source of truth for the packs' quality indicator (plan
`doc/plan/pack-quality-indicator.md`): one row per measure class, one column per packed language
plus the bundled "en". A pack's score is the sum of the weights of every class marked "x" in its
column. The compiled-in display copy lives in `LanguagePackCatalog.Entry.quality`, and
`PackQualityLedgerTest` pins that field to exactly this script's column sums - so the three
places (ledger, catalog, screen) cannot drift apart silently.

Usage:
    python quality_score.py                # print the per-language scores table
    python quality_score.py --check        # validate the ledger's structure; exit 1 on any error
    python quality_score.py --language de  # print only one language's score + booked classes

Ledger rules (see the header comment inside `quality_ledger.tsv`): append-only, cells are "x"/"-",
weights are fixed forever, initial-build content does not book, the procedure counts rather than
the yield. Every blueprint data round books its row/extension FIRST, then bumps
`dictionaries/<code>/version.txt` and the catalog entry (version AND quality) in the same commit.
"""

import argparse
import sys
from pathlib import Path

LEDGER_PATH = Path(__file__).resolve().parent / "quality_ledger.tsv"

# Keep in sync with `LanguagePackCatalog.ENTRIES` (+ the bundled Language.ENGLISH). A column for
# any other code is a typo, not a new language - adding a language means a new catalog entry, a
# new column here, and extending this list in the same commit.
KNOWN_LANGUAGES = [
    "az", "bs", "cs", "da", "de", "el", "en", "es", "et", "fi", "fr", "hr", "hu", "id", "it",
    "lt", "lv", "ms", "nb", "nl", "pl", "pt", "ro", "ru", "sk", "sr", "sv", "sw", "tl", "tr",
    "uk", "uz",
]


def parse_ledger(path=LEDGER_PATH):
    """Parse the ledger; return (languages, rows) with rows as dicts of field -> value."""
    languages = None
    rows = []
    for line_no, raw in enumerate(path.read_text(encoding="utf-8").splitlines(), start=1):
        if not raw or raw.startswith("#"):
            continue
        fields = raw.split("\t")
        if languages is None:
            if fields[:5] != ["id", "weight", "title", "source", "doc"]:
                raise ValueError(f"line {line_no}: unexpected header: {fields[:5]}")
            languages = fields[5:]
            continue
        if len(fields) != 5 + len(languages):
            raise ValueError(
                f"line {line_no} ({fields[0] if fields else '?'}): {len(fields)} fields, "
                f"expected {5 + len(languages)}"
            )
        rows.append(dict(zip(["id", "weight", "title", "source", "doc"], fields[:5])))
        rows[-1]["applied"] = {code: cell for code, cell in zip(languages, fields[5:])}
    if languages is None:
        raise ValueError("no header row found")
    return languages, rows


def validate(languages, rows):
    """Return a list of structural error strings; empty list means the ledger is well-formed."""
    errors = []
    seen_ids = set()
    for row in rows:
        rid = row["id"]
        where = f"row {rid}"
        if not rid.startswith("Q") or not rid[1:].isdigit():
            errors.append(f"{where}: id must be 'Q' + digits")
        if rid in seen_ids:
            errors.append(f"{where}: duplicate id")
        seen_ids.add(rid)
        try:
            weight = int(row["weight"])
        except ValueError:
            errors.append(f"{where}: weight is not an integer: {row['weight']!r}")
            continue
        if weight <= 0:
            errors.append(f"{where}: weight must be positive, got {weight}")
        if row["title"].strip() == "":
            errors.append(f"{where}: empty title")
        if row["source"].strip() == "":
            errors.append(f"{where}: empty source (name the D-number(s) that applied the class)")
        if row["doc"].strip() == "":
            errors.append(f"{where}: empty doc (name the Guide procedure section for this class)")
        unknown = sorted(set(row["applied"]) - set(KNOWN_LANGUAGES))
        if unknown:
            errors.append(f"{where}: unknown language column(s): {', '.join(unknown)}")
        bad_cells = sorted(
            code for code, cell in row["applied"].items() if cell not in ("x", "-")
        )
        if bad_cells:
            errors.append(
                f"{where}: cells must be exactly 'x' or '-', bad: {', '.join(bad_cells)}"
            )
    if not rows:
        errors.append("ledger has no measure rows")
    return errors


def scores(languages, rows):
    """Return {language: (score, [class ids applied])}, every known language present."""
    result = {}
    for code in languages:
        applied = [row["id"] for row in rows if row["applied"][code] == "x"]
        weight_by_id = {row["id"]: int(row["weight"]) for row in rows}
        result[code] = (sum(weight_by_id[rid] for rid in applied), applied)
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--check", action="store_true", help="validate structure, exit 1 on errors")
    parser.add_argument("--language", help="print only this language's score + booked classes")
    args = parser.parse_args()

    languages, rows = parse_ledger()
    errors = validate(languages, rows)
    if errors:
        for error in errors:
            print(f"ERROR: {error}", file=sys.stderr)
        if args.check:
            sys.exit(1)

    table = scores(languages, rows)
    if args.check:
        print(f"ledger OK: {len(rows)} classes, {len(languages)} language columns, "
              f"all cells well-formed")
        return

    if args.language:
        code = args.language
        if code not in table:
            print(f"unknown language: {code}", file=sys.stderr)
            sys.exit(1)
        score, applied = table[code]
        print(f"{code}: quality {score} ({', '.join(applied) if applied else 'no classes booked'})")
        return

    width = max(len(code) for code in table)
    for code in sorted(table, key=lambda c: (-table[c][0], c)):
        score, applied = table[code]
        print(f"{code:{width}}  {score:>3}  {' '.join(applied) if applied else '-'}")


if __name__ == "__main__":
    main()
