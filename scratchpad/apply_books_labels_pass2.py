# Pass 2: label slots the first pass missed - Spec's heading-attached [label] after the
# (D-xxx) paren group, possessive "D-xxx's [label]", and /G-xx-suffixed groups.
# Mechanical only (old table label -> English); anything German left over is reported.
import re
import sys

sys.path.insert(0, "scratchpad")
from translate_topics_labels import M

BOOKS = ["AdaptKey-Spec.md", "AdaptKey-Progress.md", "AdaptKey-History.md"]
GROUP = r"D-\d{1,3}(?:-followup)?(?:/(?:D-\d{1,3}(?:-followup)?|[A-Z]-\d+))*(?:'s)?"
SC_A = re.compile(r"(?<![A-Za-z0-9])" + GROUP + r"\s*([\[(])")
SC_B = re.compile(r"\(D-[\w /-]{1,60}\)\s*(\[)")
UML = re.compile(r"[äöüßÄÖÜ]")
PAIR = {"[": "]", "(": ")"}


def slot_end(text, open_idx):
    """Index of the matching close bracket, or None when unbalanced."""
    oc = text[open_idx]
    cc = PAIR[oc]
    depth, j = 1, open_idx + 1
    while j < len(text) and depth:
        if text[j] == oc:
            depth += 1
        elif text[j] == cc:
            depth -= 1
        j += 1
    return j - 1 if depth == 0 else None


for book in BOOKS:
    p = "doc/books/" + book
    text = open(p, encoding="utf-8", errors="surrogateescape", newline="").read()
    edits, reported = [], []
    for rx, bracket_offset in ((SC_A, lambda m: m.end(1) - 1), (SC_B, lambda m: m.start(1))):
        for m in rx.finditer(text):
            b_idx = bracket_offset(m)
            if text[b_idx] not in PAIR:
                continue
            e = slot_end(text, b_idx)
            if e is None:
                continue
            inner = text[b_idx + 1:e]
            t = inner.strip()
            if t in M:
                edits.append((b_idx + 1, e, M[t]))
            elif UML.search(t):
                reported.append(t)
    if edits:
        for s, e, rep in sorted(edits, key=lambda x: -x[0]):
            text = text[:s] + rep + text[e:]
        out = text.encode("utf-8", errors="surrogateescape")
        open(p, "wb").write(out)
    print(f"===== {book}: slots replaced {len(edits)}")
    for t in reported:
        print(f"  GERMAN LEFT (review): {t!r}")
