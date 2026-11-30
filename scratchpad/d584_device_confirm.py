# -*- coding: utf-8 -*-
"""D-584 device-confirmation: History §591 (CRLF-safe append), Progress bullet resolve,
plan status header note. The user checked the round off on the 1.3.35/635 test build."""
import io, sys, hashlib
sys.stdout.reconfigure(encoding="utf-8", errors="backslashreplace")

sha = hashlib.sha256(io.open("build/AdaptKey-1.3.35-635-test.apk", "rb").read()).hexdigest()
print("APK sha256:", sha)

# ---- History §591 (CRLF preserved) ----
hp = "doc/books/AdaptKey-History.md"
raw = io.open(hp, "rb").read()
assert b"## \xc2\xa7591" not in raw, "§591 already present"
assert raw.endswith(b"\r\n")

section_lf = """## §591 - Docs: D-584 device-confirmed - the bigram revision's device cycle verified live on the 1.3.35/635 test build

User device round on the signed 1.3.35/635 build (SHA256
__SHA__), same day as §590: verdict "Super. Das
können wir abhaken." - the round's delivery checklist ran clean: the install reseeds the bundled
EN data to v5 (the hygiene-refreshed bigram table and Greece ride the build - byte-verified
against the repo before shipping), the amber space marker flagged the genuinely pending de pack
56 (the D-593..D-596 marker cycle re-verified against a real update), the pack-56 import put the
162 geographic dict words and the calibrated chat-context ladder live on the device (chips after
"danke "/"gute "/"hallo "/"wie " now come from the bundled table - the harness's @12 100% holds
where it matters), the built-in row shows v5 · Q21 (Basis) and the de row v56 · Q26, and the
silent path stayed put (dur->dir still fires, no new silent corrections). Progress D-584 resolved
as device-confirmed. M3/D-583 keeps its recorded Vorher numbers (contraction 0/6, gap_lexicon
0/7, silent chat-typo recall 0.44) and is next (pack 57).
""".replace("__SHA__", sha)
section = section_lf.replace("\n", "\r\n").encode("utf-8")
io.open(hp, "ab").write(b"\r\n" + section)
print("History §591 appended (CRLF).")

# ---- Progress: resolve the D-584 bullet (LF file) ----
pp = "doc/books/AdaptKey-Progress.md"
p = io.open(pp, "rb").read().decode("utf-8")
old = "- **D-584 [Bigram Revision + EN Refresh] - IMPLEMENTED (§590, data round, de pack 55 -> 56 PUSHED WITH THE ROUND, bundled-EN reseed 4 -> 5; NOT yet device-confirmed):"
new = "- **D-584 [Bigram Revision + EN Refresh] - RESOLVED, device-confirmed (2026-11-28, §591; implemented §590, de pack 56 + the 1.3.35/635 device build):"
assert old in p, "Progress D-584 header not found"
p = p.replace(old, new)
io.open(pp, "wb").write(p.encode("utf-8"))
print("Progress D-584 resolved as device-confirmed.")

# ---- plan status header note ----
pl = "doc/plan/dictionary-quality-next-level.md"
t = io.open(pl, "rb").read().decode("utf-8")
old = "Gate +3 Bigramm-Checks, beide Cuts grün."
new = "Gate +3 Bigramm-Checks, beide Cuts grün; device-confirmed 2026-11-28 (§591)."
assert old in t, "plan header M4 line not found"
t = t.replace(old, new)
io.open(pl, "wb").write(t.encode("utf-8"))
print("Plan header noted (device-confirmed §591).")
