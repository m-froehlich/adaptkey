# D-636 string rename: show_key_hints_* -> d636_alt_hints_* in all 32 locale strings.xml files.
# Byte-level, CRLF-preserving (the 626/632 lesson). Run from repo root: python scratchpad/d636_rename_strings.py
import glob

NAMES = {
    "show_key_hints_title": "d636_alt_hints_title",
    "show_key_hints_summary": "d636_alt_hints_summary",
}

files = sorted(glob.glob("app/src/main/res/values*/strings.xml"))
changed = 0
for f in files:
    with open(f, "rb") as fh:
        b = fh.read()
    orig = b
    for old, new in NAMES.items():
        b = b.replace(('name="%s"' % old).encode("utf-8"), ('name="%s"' % new).encode("utf-8"))
    if b != orig:
        with open(f, "wb") as fh:
            fh.write(b)
        changed += 1
        print("renamed:", f)
print("files changed:", changed, "of", len(files), "expected 32")
