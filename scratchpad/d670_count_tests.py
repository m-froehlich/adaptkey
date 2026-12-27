# -*- coding: utf-8 -*-
import glob, re

t = f = 0
for p in glob.glob(r"app\build\test-results\testDebugUnitTest\TEST-*.xml"):
    head = open(p, encoding="utf-8").read(400)
    m = re.search(r'tests="(\d+)" skipped="\d+" failures="(\d+)" errors="(\d+)"', head)
    if m:
        t += int(m.group(1))
        f += int(m.group(2)) + int(m.group(3))
print("tests:", t, "failures+errors:", f)
