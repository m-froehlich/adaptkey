# D-587: count the JUnit XML results (total / failed+error / skipped).
import glob
import re

total = fails = skips = 0
for f in glob.glob('app/build/test-results/testDebugUnitTest/TEST-*.xml'):
    head = open(f, encoding='utf-8').read(600)
    m = re.search(r'tests="(\d+)" skipped="(\d+)" failures="(\d+)" errors="(\d+)"', head)
    if m:
        t, s, fl, e = map(int, m.groups())
        total += t
        fails += fl + e
        skips += s
print('tests:', total, 'failures+errors:', fails, 'skipped:', skips)
