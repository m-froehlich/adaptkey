# D-591 (M11): apply the chip-approved review list (scratchpad/d591_review_list.md) to
# app/src/main/assets/en/dict.tsv. Byte discipline: LF-only, NO trailing newline at EOF,
# 3-column shape for adds (the D-571 convention), lifts keep their row position and any
# existing lemma column. Every lift asserts its expected old frequency before writing.
import io, sys

PATH = "app/src/main/assets/en/dict.tsv"

# (surface, old_freq, new_freq, new_tags_or_None_to_keep)
LIFTS = [
    ("gonna",  52,  10000, None),
    ("OK",     59,   4000, "OTHER"),
    ("okay",   23,  10000, "OTHER"),
    ("really", 856, 10000, "OTHER"),
    ("Wanna",  30,   8000, None),
    ("Yeah",   32,   8000, None),
    ("Gotta",  25,   6000, None),
    ("Kinda",   7,   4000, None),
    ("LOL",    10,   4000, "OTHER"),
    ("IMO",    63,   3000, "OTHER"),
    ("THX",    10,   3000, "OTHER"),
    ("PLs",    45,   3000, "OTHER"),   # lemma PL kept
    ("BRB",    15,   2000, "OTHER"),
    ("NGL",    13,   2000, "OTHER"),
]
# (surface, freq) - 3-column OTHER rows, D-571 shape
ADDS = [
    ("btw", 3000), ("idk", 3000), ("fyi", 3000), ("y'all", 6000),
    ("omg", 3000), ("haha", 3000), ("nope", 3000), ("dunno", 3000),
    ("c'mon", 3000), ("tbh", 2000), ("asap", 2000),
]

raw = io.open(PATH, "rb").read()
assert b"\r" not in raw, "unexpected CR in dict.tsv"
text = raw.decode("utf-8")
assert not text.endswith("\n"), "unexpected trailing newline"
lines = text.split("\n")
assert len(lines) == 88733, f"unexpected row count {len(lines)}"

existing = {}
for i, line in enumerate(lines):
    p = line.split("\t")
    if p and p[0]:
        existing.setdefault(p[0], []).append(i)

for word, old, new, tags in LIFTS:
    idxs = existing[word]
    assert len(idxs) == 1, f"{word}: expected exactly one row, found {len(idxs)}"
    i = idxs[0]
    cols = lines[i].split("\t")
    assert int(cols[1]) == old, f"{word}: freq {cols[1]} != expected {old}"
    cols[1] = str(new)
    if tags is not None:
        cols[2] = tags
    lines[i] = "\t".join(cols)
    print(f"lift  {word}: {old} -> {new}  tags={cols[2]}" + (f" lemma={cols[3]}" if len(cols) > 3 else ""))

for word, freq in ADDS:
    assert word not in existing, f"{word}: already present, add refused"
    lines.append(f"{word}\t{freq}\tOTHER")
    print(f"add   {word}: {freq} OTHER")

out = "\n".join(lines).encode("utf-8")
assert b"\r" not in out and not out.endswith(b"\n")
with io.open(PATH, "wb") as f:
    f.write(out)
print(f"rows: {len(lines)} (was 88733)")
print("APPLIED:", "OK" if len(lines) == 88744 else "ROW COUNT MISMATCH")
