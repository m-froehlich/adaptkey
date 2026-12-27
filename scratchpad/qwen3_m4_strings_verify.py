# -*- coding: utf-8 -*-
"""D-652 M4: verify the strings round across all 32 locales."""
import re
import pathlib

ROOT = pathlib.Path(r"D:\workspace-ai\adapt-key\app\src\main\res")

LOCALES = ["values"] + [p.name[len("values-"):] for p in sorted(ROOT.glob("values-*"))
                        if (p / "strings.xml").is_file() and p.name != "values-night"]

def get_text(path):
    return path.read_bytes().decode("utf-8")

def read_string(text, name):
    m = re.search(r'<string name="%s">(.*?)</string>' % re.escape(name), text, re.S)
    return m.group(1) if m else None

ok = True
for loc in LOCALES:
    path = ROOT / ("values" if loc == "values" else "values-" + loc) / "strings.xml"
    text = get_text(path)
    problems = []
    if "273" in text:
        problems.append("273 still present")
    if "378" not in text:
        problems.append("378 missing")
    for name in ("c06_model_import_wrong_file", "c06_model_imported_freed", "c06_model_legacy_hint"):
        if ('<string name="%s">' % name) not in text:
            problems.append(name + " missing")
    if "c06_model_download_large" in text:
        problems.append("download_large still present")
    details = read_string(text, "c06_model_details")
    paras = details.split(chr(92) + "n" + chr(92) + "n") if details else []
    if len(paras) != 6:
        problems.append("details paras=%d" % len(paras))
    elif "list-based" not in paras[3] and loc == "values":
        problems.append("EN family paragraph not reworded")
    if "mini-LLM" in paras[3] and loc == "values":
        problems.append("EN family paragraph still claims the LLM")
    # placeholder parity for the freed string
    freed = read_string(text, "c06_model_imported_freed")
    if freed is None or "%1$s" not in freed:
        problems.append("freed placeholder missing")
    # EOL sanity: the file must still be CRLF-dominant
    crlf = text.count("\r\n")
    lone_lf = text.count("\n") - crlf
    if crlf == 0 and lone_lf > 0:
        problems.append("EOL layout changed?")
    status = "OK" if not problems else "FAIL: " + "; ".join(problems)
    print("%-14s %s (crlf=%d lf=%d)" % (loc, status, crlf, lone_lf))
    if problems:
        ok = False

print("ALL OK" if ok else "PROBLEMS FOUND")
