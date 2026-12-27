# D-637: append the range annotation to d32_summary in every locale strings.xml.
# Uniform edit: the final "(D-32)" of the d32_summary line becomes "(80-600 ms, D-32)".
# Byte-preserving (read/write bytes, insert into the decoded text, re-encode) - every
# strings.xml is CRLF; a naive text-mode rewrite would normalise and churn the file.
import glob
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res")
OLD = "(D-32)"
NEW = "(80-600 ms, D-32)"

files = sorted(
    p for p in glob.glob(os.path.join(ROOT, "values*", "strings.xml"))
    if not p.endswith(os.path.join("values-night", "strings.xml"))
)
if len(files) != 32:
    sys.exit(f"expected 32 strings.xml files, found {len(files)}: {[os.path.relpath(p, ROOT) for p in files]}")

changed, skipped, already = [], [], []
for path in files:
    raw = open(path, "rb").read()
    text = raw.decode("utf-8")
    m = re.search(r'<string name="d32_summary">([^<]*)</string>', text)
    if not m:
        skipped.append((os.path.relpath(path, ROOT), "no d32_summary"))
        continue
    value = m.group(1)
    if OLD not in value:
        if NEW in value:
            already.append(os.path.relpath(path, ROOT))
            continue
        skipped.append((os.path.relpath(path, ROOT), f"no {OLD!r} in: {value}"))
        continue
    if value.count(OLD) != 1:
        skipped.append((os.path.relpath(path, ROOT), f"{OLD!r} not unique in: {value}"))
        continue
    new_value = value.replace(OLD, NEW)
    if len(new_value) != len(value) + len(NEW) - len(OLD):
        sys.exit(f"length arithmetic broke for {path}")
    new_text = text[: m.start(1)] + new_value + text[m.end(1):]
    new_raw = new_text.encode("utf-8")
    # byte-level sanity: only the expected span may differ
    assert len(new_raw) == len(raw) + len(NEW.encode("utf-8")) - len(OLD.encode("utf-8"))
    assert new_raw.decode("utf-8") == new_text
    assert b"\r\n" in new_raw or b"\r" not in raw  # CRLF stays CRLF, LF stays LF
    assert new_raw.count(b"\r\n") == raw.count(b"\r\n")
    open(path, "wb").write(new_raw)
    changed.append((os.path.relpath(path, ROOT), new_value))

for rel, value in changed:
    print(f"{rel}: {value.encode('ascii', 'backslashreplace').decode('ascii')}")
for rel in already:
    print(f"ALREADY {rel}")
for rel, why in skipped:
    print(f"SKIPPED {rel}: {why.encode('ascii', 'backslashreplace').decode('ascii')}")
print(f"changed={len(changed)} already={len(already)} skipped={len(skipped)}")
if changed or skipped:
    sys.exit(1)
