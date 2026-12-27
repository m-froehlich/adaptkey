# -*- coding: utf-8 -*-
# D-670: insert the Progress entry and the History §704 section, EOL-preserving.
import io, collections

def dominant_eol_bytes(b):
    counts = collections.Counter()
    for i in range(1, len(b)):
        if b[i:i+1] == b"\n":
            counts[b"\r\n" if b[i-1:i] == b"\r" else b"\n"] += 1
    return counts.most_common(1)[0][0]

def read(p):
    return open(p, "rb").read()

def write(p, b):
    open(p, "wb").write(b)

# --- Progress: insert the D-670 entry directly before the D-669 entry ---
prog = read(r"doc\books\AdaptKey-Progress.md")
eol = dominant_eol_bytes(prog)
entry = read(r"scratchpad\d670_progress_entry.md").replace(b"\r\n", b"\n").replace(b"\n", eol)
anchor = b"- **D-669 [Incognito Flag Compliance"
idx = prog.index(anchor)
block = entry + eol + eol  # entry + one blank line before D-669
prog2 = prog[:idx] + block + prog[idx:]
if entry.rstrip() + b"\n" in prog2:
    pass
write(r"doc\books\AdaptKey-Progress.md", prog2)
print("progress: inserted, eol =", repr(eol))

# --- History: append §704 at the end ---
hist = read(r"doc\books\AdaptKey-History.md")
eol2 = dominant_eol_bytes(hist)
sec = read(r"scratchpad\d670_history_section.md").replace(b"\r\n", b"\n").replace(b"\n", eol2)
tail = hist.rstrip(b"\r\n")
hist2 = tail + eol2 + eol2 + sec.rstrip(b"\r\n") + eol2
write(r"doc\books\AdaptKey-History.md", hist2)
print("history: appended, eol =", repr(eol2))
