# -*- coding: utf-8 -*-
"""D-644 device round 2 (2026-12-10): the skin's stored value renamed "classic" -> "original"
(brutal rename, no migration - no release state ever carried the skin feature), the forced
Gboard light/dark variants removed (only the system-following gboard style stays, label
shortened to the plain Gboard style name), and the D-636 long-press-symbols switch moved to
position 3 right below the number row. Byte-level CRLF-preserving."""

import re

APPLIED = []

def sub_once(data, old, new, what):
    old_b = old.encode("utf-8")
    new_b = new.encode("utf-8")
    if old_b not in data:
        raise SystemExit("NOT FOUND (%s): %r" % (what, old))
    return data.replace(old_b, new_b, 1)

# --- 1) the 32 locale strings files: rename the label's name attribute, delete the two
#        variant strings, strip the "(follows system)" parenthetical from the gboard label.
locales = ["values"] + ["values-" + l for l in [
    "az", "bs", "cs", "da", "de", "el", "es", "et", "fi", "fil", "fr", "hr", "hu", "id",
    "it", "lt", "lv", "ms", "nb", "nl", "pl", "pt", "ro", "ru", "sk", "sr", "sv", "sw",
    "tr", "uk", "uz"]]
for loc in locales:
    p = "app/src/main/res/%s/strings.xml" % loc
    with open(p, "rb") as f:
        data = f.read()
    data = sub_once(data, 'd644_keyboard_skin_classic', 'd644_keyboard_skin_original', loc + " rename")
    # delete the whole lines of the two removed variants (with their line endings)
    for variant in ("gboard_light", "gboard_dark"):
        m = re.search(rb'[ \t]*<string name="d644_keyboard_skin_%s">[^\n]*\r?\n' % variant.encode(), data)
        if not m:
            raise SystemExit("VARIANT LINE NOT FOUND (%s): %s" % (loc, variant))
        data = data[:m.start()] + data[m.end():]
    # strip the trailing parenthetical from the gboard label
    data, n = re.subn(
        rb'(<string name="d644_keyboard_skin_gboard">[^<]*) \([^<>]*\)(</string>)',
        rb'\1\2', data, count=1)
    if n != 1:
        raise SystemExit("PARENTHETICAL NOT STRIPPED (%s)" % loc)
    with open(p, "wb") as f:
        f.write(data)
    APPLIED.append(loc)

# --- 2) arrays.xml: labels/values shrink to original + gboard.
p = "app/src/main/res/values/arrays.xml"
with open(p, "rb") as f:
    data = f.read()
data = sub_once(data, '<item>@string/d644_keyboard_skin_classic</item>', '<item>@string/d644_keyboard_skin_original</item>', "arrays label ref")
for variant in ("light", "dark"):
    m = re.search(rb'[ \t]*<item>@string/d644_keyboard_skin_gboard_%s</item>\r?\n' % variant.encode(), data)
    if not m:
        raise SystemExit("ARRAY ITEM NOT FOUND: %s" % variant)
    data = data[:m.start()] + data[m.end():]
data = sub_once(data, '<item>classic</item>', '<item>original</item>', "arrays value")
for variant in ("light", "dark"):
    m = re.search(rb'[ \t]*<item>gboard_%s</item>\r?\n' % variant.encode(), data)
    if not m:
        raise SystemExit("ARRAY VALUE NOT FOUND: %s" % variant)
    data = data[:m.start()] + data[m.end():]
with open(p, "wb") as f:
    f.write(data)
APPLIED.append("arrays")

# --- 3) settings_layout.xml: default value original; move the D-636 switch to position 3
#        (directly below the number row).
p = "app/src/main/res/xml/settings_layout.xml"
with open(p, "rb") as f:
    data = f.read()
data = sub_once(data, 'android:defaultValue="classic"', 'android:defaultValue="original"', "layout default")
m = re.search(rb'(?:[ \t]*\r?\n)*[ \t]*<!-- [^\n]*Langdruck[^\n]*\r?\n(?:[^\n]*\r?\n)*?[ \t]*android:key="d636_alt_hints_visible"[^\n]*\r?\n(?:[ \t]*[^\r\n]*\r?\n)*?[ \t]*android:defaultValue="true" />', data)
if not m:
    raise SystemExit("D-636 BLOCK NOT FOUND")
block = data[m.start():m.end()]
data = data[:m.start()] + data[m.end():]
anchor = 'android:key="c09_number_row"'.encode("utf-8")
i = data.find(anchor)
if i < 0:
    raise SystemExit("NUMBER ROW ANCHOR NOT FOUND")
line_end = data.find(b"\n", i)
line_end = data.find(b"\n", line_end + 1)  # end of the `/>` line
insert_at = line_end + 1
data = data[:insert_at] + block + b"\n" + data[insert_at:]
with open(p, "wb") as f:
    f.write(data)
APPLIED.append("settings_layout")

# --- 4) hierarchy fixture default.
p = "app/src/test/kotlin/de/froehlichmedia/adaptkey/settings/SettingsHierarchyRoboTest.kt"
with open(p, "rb") as f:
    data = f.read()
data = sub_once(data, '"d644_keyboard_skin" to "classic"', '"d644_keyboard_skin" to "original"', "hierarchy fixture")
with open(p, "wb") as f:
    f.write(data)
APPLIED.append("hierarchy fixture")

print("applied: %s" % ", ".join(APPLIED))
