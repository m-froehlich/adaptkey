# -*- coding: utf-8 -*-
# D-670 fixup: the tip strings' leading "? " parses as a theme-attribute reference (?attr/...);
# the house convention is the sparkles glyph (see d619/d647 tips). Replace across all 32 locales.
import io, glob

old = '<string name="d670_tip_double_space_period_chip">? '
new = '<string name="d670_tip_double_space_period_chip">\u2728 '
n = 0
for p in sorted(glob.glob(r"app\src\main\res\values*\strings.xml")):
    if "night" in p:
        continue
    c = io.open(p, encoding="utf-8", newline="").read()
    if old in c:
        io.open(p, "w", encoding="utf-8", newline="").write(c.replace(old, new))
        n += 1
print("fixed:", n)
