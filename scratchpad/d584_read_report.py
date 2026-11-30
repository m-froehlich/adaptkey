# -*- coding: utf-8 -*-
import io, re, glob, sys
sys.stdout.reconfigure(encoding="utf-8", errors="backslashreplace")
for f in glob.glob("app/build/test-results/testDebugUnitTest/*.xml"):
    if "GermanChat" in f:
        t = io.open(f, encoding="utf-8").read()
        m = re.search(r'tests="(\d+)" skipped="(\d+)" failures="(\d+)" errors="(\d+)"', t)
        print("tests=%s failures=%s errors=%s" % (m.group(1), m.group(3), m.group(4)))
        for m in re.findall(r"system-out><!\[CDATA\[(.*?)\]\]>", t, re.S):
            for line in m.split("\n"):
                if line.startswith("D-582"):
                    print(line)
