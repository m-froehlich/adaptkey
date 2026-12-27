# -*- coding: utf-8 -*-
# throwaway: tally the gradle test XML results for the round report
import glob
import io
import re

total = failures = 0
for variant in ("testDebugUnitTest", "testReleaseUnitTest"):
    per = per_f = per_s = 0
    for f in glob.glob("app/build/test-results/%s/*.xml" % variant):
        head = io.open(f, encoding="utf-8", errors="replace").read(3000)
        m = re.search(r'tests="(\d+)"(?:[^>]*skipped="(\d+)")?[^>]*failures="(\d+)"', head)
        if m:
            per += int(m.group(1))
            per_s += int(m.group(2) or 0)
            per_f += int(m.group(3))
    print("%s: %d tests, %d failures, %d skipped" % (variant, per, per_f, per_s))
    total += per
    failures += per_f
print("TOTAL: %d tests, %d failures" % (total, failures))
