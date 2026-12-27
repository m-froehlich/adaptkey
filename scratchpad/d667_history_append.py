# D-667 docs: append History §702 (append-only, tail is UTF-8).
from pathlib import Path

PATH = Path("doc/books/AdaptKey-History.md")
section = Path("scratchpad/d667_history_section.md").read_bytes()
if not section.endswith(b"\n"):
    section += b"\n"
raw = PATH.read_bytes()
assert b"## \xc2\xa7702" not in raw, "already appended"
PATH.write_bytes(raw + b"\n" + section)
print("appended", len(section), "bytes")
