import io
import glob
import re

for f in glob.glob("app/build/test-results/testDebugUnitTest/TEST-*.xml"):
    t = io.open(f, encoding="utf-8").read()
    for m in re.finditer(r'<testcase name="([^"]+)".*?(?:<failure[^>]*message="([^"]*)")?(?:/>|</testcase>)', t, re.S):
        name, msg = m.group(1), m.group(2)
        if msg:
            print("FAIL:", name, "::", msg[:400].replace("&#10;", " | "))
