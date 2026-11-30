# -*- coding: utf-8 -*-
import glob, io, re, sys
sys.stdout.reconfigure(encoding="utf-8", errors="backslashreplace")
t = f = e = s = 0
files = 0
pat = re.compile(r'tests="(\d+)" skipped="(\d+)" failures="(\d+)" errors="(\d+)"')
for x in glob.glob("app/build/test-results/testDebugUnitTest/*.xml"):
    txt = io.open(x, encoding="utf-8").read()
    m = pat.search(txt)
    if m:
        files += 1
        t += int(m.group(1))
        s += int(m.group(2))
        f += int(m.group(3))
        e += int(m.group(4))
print("classes:", files, "tests:", t, "skipped:", s, "failures:", f, "errors:", e)
