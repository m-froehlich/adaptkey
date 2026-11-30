# -*- coding: utf-8 -*-
import glob
import re

total = fails = skipped = 0
for f in glob.glob(r'app/build/test-results/testReleaseUnitTest/*.xml'):
    head = open(f, encoding='utf-8', errors='ignore').read(2000)
    m = re.search(r'tests="(\d+)"(?:[^>]*?)failures="(\d+)"', head)
    s = re.search(r'skipped="(\d+)"', head)
    if m:
        total += int(m.group(1))
        fails += int(m.group(2))
    if s:
        skipped += int(s.group(1))
print("tests:", total, "failures:", fails, "skipped:", skipped)
