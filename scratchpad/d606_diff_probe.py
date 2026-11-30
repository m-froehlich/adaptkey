# -*- coding: utf-8 -*-
import subprocess
import sys

path = "app/src/main/res/values-da/strings.xml"
orig = subprocess.run(
    ["git", "cat-file", "blob", "HEAD~1:" + path],
    capture_output=True,
).stdout
cur = open(path, "rb").read()
print("orig bytes:", len(orig), "cur bytes:", len(cur))

# find first difference
n = min(len(orig), len(cur))
pos = next((i for i in range(n) if orig[i] != cur[i]), None)
print("first diff at byte:", pos)
if pos is not None:
    lo = max(0, pos - 60)
    print("orig:", orig[lo:pos + 60])
    print("cur :", cur[lo:pos + 60])
else:
    print("identical prefix; length-only difference")
    longer, which = (orig, "orig") if len(orig) > len(cur) else (cur, "cur")
    print("extra tail of", which, ":", longer[min(len(orig), len(cur)):][:200])
