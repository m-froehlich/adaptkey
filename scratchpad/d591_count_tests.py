import glob
import io
import re

for variant in ("testDebugUnitTest", "testReleaseUnitTest"):
    total = 0
    fails = 0
    for f in glob.glob(f"app/build/test-results/{variant}/*.xml"):
        head = io.open(f, encoding="utf-8").read(500)
        m = re.search(r'tests="(\d+)" skipped="\d+" failures="(\d+)" errors="(\d+)"', head)
        if m:
            total += int(m.group(1))
            fails += int(m.group(2)) + int(m.group(3))
    print(variant, "tests:", total, "failed:", fails)
