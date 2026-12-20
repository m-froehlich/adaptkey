#!/usr/bin/env python3
"""D-664 docs placement (the d661_history_append/d661_progress_insert pattern).

- Appends the History section (scratchpad/d664_history_section.md) to the end of
  doc/books/AdaptKey-History.md as the next free section (verified: the newest existing heading
  is section 698, this round's text carries its own "## §699" heading).
- Inserts the Progress ledger stub (scratchpad/d664_progress_entry.md) into
  doc/books/AdaptKey-Progress.md directly before the D-661 ledger bullet (the newest numbered
  entry), keeping the ledger's recent-set at the top of the Open TODOs section.
- Byte-preserving for the untouched parts: both books are read and written as raw bytes, only the
  insertion points receive new content (UTF-8, LF).
"""

from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HISTORY = ROOT / "doc/books/AdaptKey-History.md"
PROGRESS = ROOT / "doc/books/AdaptKey-Progress.md"
SECTION = ROOT / "scratchpad/d664_history_section.md"
ENTRY = ROOT / "scratchpad/d664_progress_entry.md"

section = SECTION.read_bytes()
entry = ENTRY.read_bytes()

if not section.endswith(b"\n"):
    section += b"\n"
if not entry.endswith(b"\n"):
    entry += b"\n"

# History: append-only; the file's tail already ends on its own newline.
history = HISTORY.read_bytes()
assert b"## \xa7699" not in history and b"## \xc2\xa7699" not in history, "History already carries a 699 heading"
if not history.endswith(b"\n"):
    history += b"\n"
HISTORY.write_bytes(history + section)
print("History: appended", len(section), "bytes")

# Progress: insert before the D-661 ledger bullet (byte-literal anchor - the bullet's ASCII prefix,
# safe against the book's mixed-encoding spots further into the line).
progress = PROGRESS.read_bytes()
anchor = b"- **D-661 [Feature Overview Categories"
idx = progress.find(anchor)
assert idx >= 0, "D-661 ledger bullet not found"
assert progress.find(anchor, idx + 1) < 0, "D-661 anchor is not unique"
PROGRESS.write_bytes(progress[:idx] + entry + progress[idx:])
print("Progress: inserted", len(entry), "bytes before the D-661 bullet")
