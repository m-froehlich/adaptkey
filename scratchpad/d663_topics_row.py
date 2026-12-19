# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-663 docs: add the Topics row above the footer and step the footer
# (byte-preserving, the established book form). Run from the repo root:
# python scratchpad/d663_topics_row.py

from pathlib import Path

PATH = Path("doc/books/AdaptKey-Topics.md")

ROW = (
    "| D-663 | Import Survives Picker Process Death | the language a language-pack row's Import "
    "button was tapped for rides the saved instance state across the activity recreation that a "
    "process death (or \"Don't keep activities\") inflicts while the SAF picker is foreground - the "
    "old code's recreated picker callback silently dropped the RESULT_OK result (GitHub issue #40: "
    "\"picker closes without anything happening\", Motorola E14); the silent no-op for a result with "
    "nothing to attribute it to stays, and the tier-3 model screen needs no counterpart (no pending "
    "per-row state) |  User request (2026-12-19), GitHub issue #40 |"
)

OLD_FOOTER = "**Next free number: D-662.** (Highest assigned: D-661.)"
NEW_FOOTER = "**Next free number: D-664.** (Highest assigned: D-663.)"

raw = PATH.read_bytes()
row_bytes = ROW.encode("cp1252")
footer_bytes = OLD_FOOTER.encode("cp1252")
if b"| D-663 |" in raw:
    print("D-663 row already present, skipping")
else:
    idx = raw.index(footer_bytes)
    # Match the file's own line-ending style ahead of the footer.
    eol = b"\r\n" if raw[idx - 2:idx] == b"\r\n" else b"\n"
    block = row_bytes + b"\n\n" + NEW_FOOTER.encode("cp1252")
    block = block.replace(b"\n", eol)
    PATH.write_bytes(raw[:idx] + block + raw[idx + len(footer_bytes):])
    print("inserted D-663 row and stepped the footer to D-664")
