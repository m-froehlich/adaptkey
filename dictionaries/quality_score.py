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

D-600 (plan `pack-quality-tier.md`) adds two things on the same source:
  - the `core` column: the measure classes that define TYPING BEHAVIOUR (the base-notice
    expectation). A language shows the base-quality notice while it lacks a core class that the
    German reference (which can never show the notice itself) has booked; core classes German
    has not booked yet are dormant and create no expectation.
  - the "n" cell: the class does not exist for this language (documented in the class's guide
    section) - it gives no points and is not missing for the base notice either.

Usage:
    python quality_score.py                # print the per-language scores + base-notice table
    python quality_score.py --check        # validate the ledger's structure; exit 1 on any error
    python quality_score.py --language de  # print only one language's score + booked classes

Ledger rules (see the header comment inside `quality_ledger.tsv`): append-only, cells are
"x"/"-"/"n", weights are fixed forever, what a pack has from the start counts like a later repair
(D-707), the procedure counts rather than the yield. Every blueprint data round books its row/extension FIRST, then bumps
`dictionaries/<code>/version.txt` and the catalog entry (version, quality AND coreMissing) in the
same commit.
"""

import argparse
import sys
from pathlib import Path

LEDGER_PATH = Path(__file__).resolve().parent / "quality_ledger.tsv"
MAINTENANCE_PATH = LEDGER_PATH.with_name("maintenance.tsv")

# D-709: rounds of maintenance that a pack needs for each stage.
MAINTENANCE_STAGES = {"Q07": 1, "Q26": 5, "Q27": 15, "Q28": 40}

# Keep in sync with `LanguagePackCatalog.ENTRIES` (+ the bundled Language.ENGLISH). A column for
# any other code is a typo, not a new language - adding a language means a new catalog entry, a
# new column here, and extending this list in the same commit.
KNOWN_LANGUAGES = [
    "az", "bs", "cs", "da", "de", "el", "en", "es", "et", "fi", "fr", "hr", "hu", "id", "it",
    "lt", "lv", "ms", "nb", "nl", "pl", "pt", "ro", "ru", "sk", "sr", "sv", "sw", "tl", "tr",
    "uk", "uz", "sl",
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
            if fields[:6] != ["id", "weight", "core", "title", "source", "doc"]:
                raise ValueError(f"line {line_no}: unexpected header: {fields[:6]}")
            languages = fields[6:]
            continue
        if len(fields) != 6 + len(languages):
            raise ValueError(
                f"line {line_no} ({fields[0] if fields else '?'}): {len(fields)} fields, "
                f"expected {6 + len(languages)}"
            )
        rows.append(dict(zip(["id", "weight", "core", "title", "source", "doc"], fields[:6])))
        rows[-1]["applied"] = {code: cell for code, cell in zip(languages, fields[6:])}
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
        if row["core"] not in ("y", "-"):
            errors.append(f"{where}: core column must be exactly 'y' or '-', got {row['core']!r}")
        bad_cells = sorted(
            code for code, cell in row["applied"].items() if cell not in ("x", "-", "n")
        )
        if bad_cells:
            errors.append(
                f"{where}: cells must be exactly 'x', '-' or 'n', bad: {', '.join(bad_cells)}"
            )
    if not rows:
        errors.append("ledger has no measure rows")
    return errors


def maintenance_rounds(path=MAINTENANCE_PATH):
    """D-709: {language: number of its maintenance rounds}."""
    lines = [line for line in path.read_text(encoding="utf-8").splitlines() if line and not line.startswith("#")]
    result = {}
    for line in lines[1:]:
        code = line.split("\t")[0]
        result[code] = result.get(code, 0) + 1
    return result


def validate_maintenance(languages, rows, rounds):
    """The cells of the maintenance classes have to follow from the counted rounds."""
    errors = [f"maintenance.tsv: unknown language {code}" for code in rounds if code not in languages]
    for row in rows:
        needed = MAINTENANCE_STAGES.get(row["id"])
        for code in languages if needed else []:
            if (row["applied"][code] == "x") != (rounds.get(code, 0) >= needed):
                errors.append(f"row {row['id']}: {code} has {rounds.get(code, 0)} maintenance rounds, but its cell is {row['applied'][code]!r}")
    return errors


def scores(languages, rows):
    """Return {language: (score, [class ids applied])}, every known language present."""
    result = {}
    for code in languages:
        applied = [row["id"] for row in rows if row["applied"][code] == "x"]
        weight_by_id = {row["id"]: int(row["weight"]) for row in rows}
        result[code] = (sum(weight_by_id[rid] for rid in applied), applied)
    return result


def core_missing(languages, rows, reference="de"):
    """D-600: return {language: sorted list of missing core class ids} for every known language.

    A language is missing a core class when the reference language ("de" - it can never show the
    base notice itself, so it is never missing anything) has that class booked "x" and the
    language's own cell is neither "x" (applied) nor "n" (structurally satisfied). Core classes
    the reference has not booked yet are dormant: they create no expectation for anyone.
    """
    ref = {row["id"]: row for row in rows}
    result = {}
    for code in languages:
        missing = sorted(
            row["id"] for row in rows
            if row["core"] == "y"
            and ref[row["id"]]["applied"][reference] == "x"
            and row["applied"][code] not in ("x", "n")
        )
        result[code] = missing
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--check", action="store_true", help="validate structure, exit 1 on errors")
    parser.add_argument("--language", help="print only this language's score + booked classes")
    args = parser.parse_args()

    languages, rows = parse_ledger()
    rounds = maintenance_rounds()
    errors = validate(languages, rows) + validate_maintenance(languages, rows, rounds)
    if errors:
        for error in errors:
            print(f"ERROR: {error}", file=sys.stderr)
        if args.check:
            sys.exit(1)

    table = scores(languages, rows)
    notice = core_missing(languages, rows)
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
        print(f"     maintenance rounds: {rounds.get(code, 0)}")
        missing = notice[code]
        print(f"     base notice: {'YES, missing core: ' + ', '.join(missing) if missing else 'no'}")
        return

    width = max(len(code) for code in table)
    for code in sorted(table, key=lambda c: (-table[c][0], c)):
        score, applied = table[code]
        missing = notice[code]
        flag = f"  base-notice: missing {', '.join(missing)}" if missing else ""
        print(f"{code:{width}}  {score:>3}  {' '.join(applied) if applied else '-'}{flag}")


if __name__ == "__main__":
    main()
