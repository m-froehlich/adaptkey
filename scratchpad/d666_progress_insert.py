# D-666 docs: insert the Progress entry above the D-665 entry (newest on top), byte-level.
# The file is UTF-8 in this region (verified), so the entry is inserted as UTF-8 bytes.
from pathlib import Path

PATH = Path("doc/books/AdaptKey-Progress.md")
ANCHOR = "- **D-665 [Emoji Favorites]".encode("utf-8")

entry = Path("scratchpad/d666_progress_entry.md").read_bytes()
if not entry.endswith(b"\n"):
    entry += b"\n"

raw = PATH.read_bytes()
idx = raw.find(ANCHOR)
assert idx > 0, "anchor not found"
assert "D-666 [Emoji Panel Reorg]".encode("utf-8") not in raw, "entry already present"
PATH.write_bytes(raw[:idx] + entry + raw[idx:])
print("inserted", len(entry), "bytes before offset", idx)
