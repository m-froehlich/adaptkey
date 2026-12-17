# Byte-preserving intro fix for AdaptKey-History.md (the file carries pre-existing
# non-UTF-8 mojibake bytes, so it must go through the surrogateescape round-trip).
p = "doc/books/AdaptKey-History.md"
raw = open(p, "rb").read()
text = raw.decode("utf-8", errors="surrogateescape")
old = (
    "- Every `D-xxx` topic's Kurzbezeichner (short German label) lives in\n"
    "  [`AdaptKey-Topics.md`](AdaptKey-Topics.md); a topic is cited as `D-xxx (Kurzbezeichner)`."
)
new = (
    "- Every `D-xxx` topic's short label lives in\n"
    "  [`AdaptKey-Topics.md`](AdaptKey-Topics.md); a topic is cited as `D-xxx (Short Label)`."
)
n = text.count(old)
assert n == 1, f"expected 1 occurrence, found {n}"
text = text.replace(old, new)
out = text.encode("utf-8", errors="surrogateescape")
assert len(out) - len(raw) == len(new) - len(old)
open(p, "wb").write(out)
print(f"replaced 1 occurrence; byte delta {len(out) - len(raw):+d}; mojibake bytes intact: {out.count(bytes([0xA7])) == raw.count(bytes([0xA7]))}")
