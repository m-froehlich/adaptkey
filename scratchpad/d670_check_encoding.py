# -*- coding: utf-8 -*-
import io, collections, sys

out = []
for p in [r"scratchpad\d670_history_section.md", r"scratchpad\d670_progress_entry.md"]:
    c = io.open(p, encoding="utf-8", newline="").read()
    non = collections.Counter(ch for ch in c if ord(ch) > 127)
    out.append(p)
    out.append(", ".join("%s(U+%04X)x%d" % (ch, ord(ch), n) for ch, n in sorted(non.items())))
io.open(r"scratchpad\d670_encoding_report.txt", "w", encoding="utf-8").write("\n".join(out))
print("written")
