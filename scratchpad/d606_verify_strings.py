# -*- coding: utf-8 -*-
import io
import re
import sys

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding="utf-8", errors="replace")

for code in ("", "-de", "-el", "-ru", "-sr", "-uz", "-fr"):
    path = "app/src/main/res/values%s/strings.xml" % code
    raw = open(path, "rb").read()
    try:
        content = raw.decode("utf-8")
        decoded = "utf-8 ok"
    except UnicodeDecodeError as error:
        decoded = "UTF-8 DECODE ERROR: %s" % error
    print("== values%s (%s) ==" % (code, decoded))
    for key in ("suggestion_learned_caps_confirm_label", "suggestion_caps_reject_label",
                "blacklist_origin_caps_reject", "blacklist_casing_suffix"):
        match = re.search(r'<string name="%s">(.*?)</string>' % key, content)
        print(" ", key, "=", match.group(1) if match else "MISSING")
