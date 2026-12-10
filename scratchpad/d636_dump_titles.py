# Dump the current D-636 titles in all 32 locales.
import glob, re, sys

sys.stdout.reconfigure(encoding="utf-8", errors="replace")
for f in sorted(glob.glob("app/src/main/res/values*/strings.xml")):
    b = open(f, "rb").read().decode("utf-8")
    m = re.search(r'<string name="d636_alt_hints_title">(.*?)</string>', b)
    loc = f.replace("app/src/main/res", "").replace("strings.xml", "").strip("\\").strip("/")
    print(loc, "|", m.group(1) if m else "MISSING")
