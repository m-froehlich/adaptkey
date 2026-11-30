#!/usr/bin/env python3
# D-600 (plan pack-quality-tier.md): insert the `core` meta column into quality_ledger.tsv,
# behind `weight` (before `title`), and extend the header rules (core semantics + `n` cell).
from pathlib import Path

LEDGER = Path(__file__).resolve().parent.parent / "dictionaries" / "quality_ledger.tsv"

CORE = {
    "Q01": "y", "Q02": "y", "Q07": "y", "Q08": "y", "Q09": "y",
    "Q10": "y", "Q11": "y", "Q12": "y", "Q14": "y",
}

lines = LEDGER.read_text(encoding="utf-8").split("\n")
out = []
in_data = False
for raw in lines:
    if raw.startswith("#"):
        out.append(raw)
        continue
    if not raw.strip():
        out.append(raw)
        continue
    fields = raw.split("\t")
    if fields[0] == "id":
        fields.insert(1, "core")
        out.append("\t".join(fields))
        in_data = True
        continue
    if in_data:
        qid = fields[0]
        fields.insert(1, CORE.get(qid, "-"))
        out.append("\t".join(fields))
    else:
        out.append(raw)

text = "\n".join(out)

# Header rule updates.
text = text.replace(
    '#   - Cells are "x" (applied to this pack) or "-" (not applied). Nothing else.',
    '#   - Cells are "x" (applied to this pack), "-" (not applied yet) or "n" (not applicable -\n'
    '#     structurally satisfied without a booking; the case is documented in the class\'s guide\n'
    '#     section, e.g. az\'s reform-conform hints for Q13). Nothing else. A "-" may become "x"\n'
    '#     (the work landed) or "n" (a documented decision), an "n" may become "x"; an "x" never\n'
    '#     becomes anything else - append-only stays intact.\n'
    '#   - The "core" column (y/-, behind weight) marks the measure classes that define TYPING\n'
    '#     BEHAVIOUR - the base-notice expectation of plan `doc/plan/pack-quality-tier.md`:\n'
    '#     a language shows the base-quality notice while it lacks a core class that German (the\n'
    '#     reference; it can never show the notice itself) has booked. Core classes German has not\n'
    '#     booked yet are dormant (e.g. Q10/Q11/Q12 until the D-586/D-584/D-583 rounds) and create\n'
    '#     no expectation until German books them.'
)
LEDGER.write_text(text, encoding="utf-8")
print("core column inserted; rows:", sum(1 for l in out if l and not l.startswith("#")) - 1)
