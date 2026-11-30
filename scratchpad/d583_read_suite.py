import io
import glob
import re

fails = []
for f in glob.glob("app/build/test-results/testDebugUnitTest/TEST-*.xml"):
    t = io.open(f, encoding="utf-8").read()
    for m in re.finditer(r'<testcase name="([^"]+)" classname="([^"]+)"', t):
        block_start = m.end()
        block_end = t.find("</testcase>", block_start)
        block = t[block_start:block_end]
        if "<failure" in block or "<error" in block:
            fm = re.search(r'message="([^"]*)"', block)
            fails.append((m.group(2).split(".")[-1], m.group(1), (fm.group(1) if fm else "?")[:300]))

for cls, name, msg in fails:
    print("FAIL:", cls, "::", name, "::", msg.replace("&#10;", " | "))
print("total failing testcases:", len(fails))
