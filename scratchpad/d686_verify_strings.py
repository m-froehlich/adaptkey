# D-686 verification: the new strings decode as strict UTF-8 and carry the expected characters.
import io
import glob

checks = {
    "app/src/main/res/values-de/strings.xml": ["drücken", "übergeben", "läuft", "Systemeinstellungen"],
    "app/src/main/res/values/strings.xml": ["\u21b5", "system\\'s voice input", "long-press"],
    "app/src/main/res/values-ru/strings.xml": ["\u0414\u0438\u043a\u0442\u043e\u0432\u043a\u0430", "\u043e\u0444\u043b\u0430\u0439\u043d"],
    "app/src/main/res/values-el/strings.xml": ["\u03a5\u03c0\u03b1\u03b3\u03cc\u03c1\u03b5\u03c5\u03c3\u03b7"],
    "app/src/main/res/values-fr/strings.xml": ["l\\'ic\u00f4ne", "Dict\u00e9e"],
    "app/src/main/res/values-sr/strings.xml": ["\u0414\u0438\u043a\u0442\u0438\u0440\u0430\u045a\u0435"],
    "app/src/main/res/values-tr/strings.xml": ["AdaptKey\\'nin", "\u00e7evrimd\u0131\u015f\u0131"],
}

ok = True
for path, needles in checks.items():
    raw = io.open(path, "rb").read()
    try:
        text = raw.decode("utf-8")  # strict: any cp1252/latin-1 stray byte fails here
    except UnicodeDecodeError as exc:
        print("FAIL (not strict UTF-8): %s - %s" % (path, exc))
        ok = False
        continue
    for needle in needles:
        if needle not in text:
            print("FAIL: %s misses %r" % (path, needle))
            ok = False

# Every one of the 32 files: strict UTF-8, all four names once, and the CRLF discipline intact.
names = ("d686_dictation_title", "d686_dictation_summary", "d686_no_voice_ime_toast", "d686_tip_dictation_chip")
for path in sorted(glob.glob("app/src/main/res/values*/strings.xml")):
    raw = io.open(path, "rb").read()
    text = raw.decode("utf-8")
    for name in names:
        if text.count('name="%s"' % name) != 1:
            print("FAIL: %s %s not exactly once" % (path, name))
            ok = False
    if b"\r\n" not in raw:
        print("WARN (no CRLF found): %s" % path)

print("ALL VERIFIED" if ok else "VERIFICATION FAILED")
