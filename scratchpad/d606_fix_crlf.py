# -*- coding: utf-8 -*-
"""D-606 fixup: the strings insertion script wrote LF; the repo's locale files were CRLF.
Convert every locale strings.xml this round touched back to CRLF, byte-exact except the
eight inserted lines."""
import io
import os

RES = os.path.join("app", "src", "main", "res")

for name in sorted(os.listdir(RES)):
    if not (name.startswith("values-") and os.path.isfile(os.path.join(RES, name, "strings.xml"))):
        continue
    path = os.path.join(RES, name, "strings.xml")
    raw = open(path, "rb").read()
    if b"\r\n" in raw:
        print("skip %s (already CRLF)" % name)
        continue
    fixed = raw.replace(b"\r\n", b"\n").replace(b"\n", b"\r\n")
    with open(path, "wb") as handle:
        handle.write(fixed)
    print("converted %s" % name)
