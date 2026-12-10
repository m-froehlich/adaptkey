# -*- coding: utf-8 -*-
"""Part 2: settings_layout.xml (defaultValue original; move the D-636 switch below the number row)
and the hierarchy fixture."""

p = "app/src/main/res/xml/settings_layout.xml"
with open(p, "rb") as f:
    data = f.read()

def sub_once(data, old, new, what):
    old_b = old.encode("utf-8")
    new_b = new.encode("utf-8")
    if old_b not in data:
        raise SystemExit("NOT FOUND (%s)" % what)
    return data.replace(old_b, new_b, 1)

data = sub_once(data, 'android:defaultValue="classic"', 'android:defaultValue="original"', "layout default")

start_marker = "    <!-- D-636: the keys' corner alt-hint glyphs".encode("utf-8")
start = data.find(start_marker)
if start < 0:
    raise SystemExit("D-636 COMMENT NOT FOUND")
end_marker = 'android:defaultValue="true" />'.encode("utf-8")
end = data.find(end_marker, start)
if end < 0:
    raise SystemExit("D-636 END NOT FOUND")
end += len(end_marker)
block = data[start:end]
data = data[:start] + data[end:]
# strip a leftover leading blank line after the removal point
data = data.replace(block[:0], block[:0])

anchor = 'android:key="c09_number_row"'.encode("utf-8")
i = data.find(anchor)
if i < 0:
    raise SystemExit("NUMBER ROW ANCHOR NOT FOUND")
line_end = data.find(b"\n", i)          # end of the number row's key line
close = data.find(b"/>", line_end)      # the switch's self-closing tag
insert_at = data.find(b"\n", close) + 1
data = data[:insert_at] + b"\n" + block + b"\n" + data[insert_at:]
with open(p, "wb") as f:
    f.write(data)

p2 = "app/src/test/kotlin/de/froehlichmedia/adaptkey/settings/SettingsHierarchyRoboTest.kt"
with open(p2, "rb") as f:
    data = f.read()
data = sub_once(data, '"d644_keyboard_skin" to "classic"', '"d644_keyboard_skin" to "original"', "hierarchy fixture")
with open(p2, "wb") as f:
    f.write(data)

print("layout + fixture done")
