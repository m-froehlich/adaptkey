# -*- coding: utf-8 -*-
"""D-638: remove the c01_space_title/c01_space_summary strings from all 32 locale
strings.xml and the c01_space_weight keyword entries from both settings_search_keywords.xml.
Byte-precise: splits on b'\n', filters whole lines, verifies exactly the expected
removals per file and the CRLF-count drop, never touches anything else."""
import glob
import os

ROOT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res")

STRING_PATTERNS = [b'name="c01_space_title"', b'name="c01_space_summary"']
KEYWORD_PATTERN = b"<item>c01_space_weight|"

def crlf_count(data: bytes) -> int:
    return sum(1 for i in range(len(data) - 1) if data[i] == 13 and data[i + 1] == 10)

def remove_lines(path: str, patterns, expected_removed: int) -> None:
    with open(path, "rb") as fh:
        data = fh.read()
    before_crlf = crlf_count(data)
    lines = data.split(b"\n")
    kept = []
    removed = 0
    for line in lines:
        if any(p in line for p in patterns):
            removed += 1
            continue
        kept.append(line)
    assert removed == expected_removed, f"{path}: removed {removed}, expected {expected_removed}"
    out = b"\n".join(kept)
    after_crlf = crlf_count(out)
    assert after_crlf == max(before_crlf - removed, 0), f"{path}: CRLF {before_crlf}->{after_crlf}, removed {removed}"
    with open(path, "wb") as fh:
        fh.write(out)
    print(f"ok  removed={removed}  {os.path.relpath(path, os.path.join(ROOT, '..'))}")

def main() -> None:
    import sys
    args = set(sys.argv[1:])
    if "keywords" in args:
        for rel in ("values/settings_search_keywords.xml", "values-de/settings_search_keywords.xml"):
            remove_lines(os.path.join(ROOT, rel), [KEYWORD_PATTERN], 1)
    else:
        strings_files = sorted(glob.glob(os.path.join(ROOT, "values*", "strings.xml")))
        assert len(strings_files) == 32, f"expected 32 locale strings.xml, found {len(strings_files)}"
        for path in strings_files:
            remove_lines(path, STRING_PATTERNS, 2)
    print("done")

if __name__ == "__main__":
    main()
