#!/usr/bin/env python3
"""D-665 docs placement (the d661/d664 pattern).

- Appends the History section (scratchpad/d665_history_section.md) to the end of
  doc/books/AdaptKey-History.md as the next free section (verified: the newest existing heading
  is 699, this round's text carries its own "## §700" heading).
- Inserts the Progress ledger stub (scratchpad/d665_progress_entry.md) into
  doc/books/AdaptKey-Progress.md directly before the D-664 ledger bullet (this round's own
  predecessor, keeping the ledger newest-first at that spot).
"""

from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HISTORY = ROOT / "doc/books/AdaptKey-History.md"
PROGRESS = ROOT / "doc/books/AdaptKey-Progress.md"
SECTION = ROOT / "scratchpad/d665_history_section.md"
ENTRY = ROOT / "scratchpad/d665_progress_entry.md"

section = SECTION.read_bytes()
entry = ENTRY.read_bytes()

if not section.endswith(b"\n"):
    section += b"\n"
if not entry.endswith(b"\n"):
    entry += b"\n"

history = HISTORY.read_bytes()
assert b"700 heading" not in history
assert b"D-665: emoji favorites" not in history, "History already carries the D-665 section"
if not history.endswith(b"\n"):
    history += b"\n"
HISTORY.write_bytes(history + section)
print("History: appended", len(section), "bytes")

progress = PROGRESS.read_bytes()
anchor = b"- **D-664 [RGI Emoji Dataset]"
idx = progress.find(anchor)
assert idx >= 0, "D-664 ledger bullet not found"
assert progress.find(anchor, idx + 1) < 0, "D-664 anchor is not unique"
PROGRESS.write_bytes(progress[:idx] + entry + progress[idx:])
print("Progress: inserted", len(entry), "bytes before the D-664 bullet")
