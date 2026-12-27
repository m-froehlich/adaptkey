# D-666 docs: append the History section as §701 (History is append-only, newest at the end).
# The tail region decodes as UTF-8 (verified), so the section is appended as UTF-8 bytes.
from pathlib import Path

PATH = Path("doc/books/AdaptKey-History.md")

section = Path("scratchpad/d666_history_section.md").read_bytes()
if not section.endswith(b"\n"):
    section += b"\n"
# One blank line separates sections at the tail (the file ends with a single \n).
raw = PATH.read_bytes()
assert b"## \xc2\xa7701" not in raw, "section already present"
PATH.write_bytes(raw + b"\n" + section)
print("appended", len(section), "bytes")
