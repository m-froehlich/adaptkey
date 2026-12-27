# -*- coding: utf-8 -*-
# D-675 round: insert the Progress ledger entry above D-674 (newest first). CRLF endings.
PATH = r"D:\workspace-ai\adapt-key\doc\books\AdaptKey-Progress.md"
ANCHOR = b"- **D-674 [Calculator Evaluation (=)"

ENTRY = (
    "- **D-675 [Incognito Diagnostics Opt-In - the diagnostics settings page gains an explicit switch "
    "(C-30, d_diag_incognito_logging, directly under the D-139 log switch, dependent on it, default "
    "OFF) that decides whether the diag() choke point records lines while an incognito-effective field "
    "(platform flag or manual extra-row toggle) is focused - the reviewer-facing inversion of D-669's "
    "F3 call: with the switch off an incognito field produces NO log lines at all (the whole line "
    "stream, the D-150 password-exclusion boundary exactly), password fields stay excluded "
    "unconditionally regardless, the D-655/D-631 touch-stream lines keep their documented surface-facts "
    "boundary outside the choke point; device-local, export-excluded like the log switch; the round "
    "also swaps the incognito toggle's glyph - 🕶 read as \"three dots\" at the corner of the eye, now "
    "🕵️ (U+1F575+VS16, the complete hat+collar+sunglasses head, part of the D-664 RGI set)] - "
    "RESOLVED (2026-12-22, History §706): Nutzer-Anfrage zur F-Droid-Reviewer-Festigkeit von D-669s "
    "F3-Call. Diag-Choke-Point konsolidiert auf einen diagLineAllowed-Term (Aufnahme, kein Passwortfeld, "
    "kein Inkognito-Feld außer explizit erlaubt), SwitchPreferenceCompat mit dependency auf den "
    "Log-Schalter, SettingsMapperTest +1 (Default aus, Pass-through), Hierarchy-Pins. Strings × 32 "
    "(die UK-Summary trug ein unmaskiertes пам'яті-Apostroph - der Ressourcen-Compiler fing es). 2.716 "
    "Tests grün in beiden Varianten. Bump 1.5.56/741 -> 1.5.57/742 als eigener Commit vor dem "
    "Device-Build. Kein eigener Plan (Mini-Runde: ein Schalter, ein Gate-Term, zwei Strings) - "
    "dokumentiert in Topics/History/Progress. Commits: (a) Code + Strings + Topics-Zeile, (b) Bump, "
    "(c) Docs. Push fährt der Nutzer.\r\n"
)

with open(PATH, "rb") as f:
    data = f.read()
if b"D-675 [Incognito Diagnostics Opt-In" in data:
    print("ALREADY PRESENT")
else:
    idx = data.find(ANCHOR)
    if idx < 0:
        raise SystemExit("anchor not found")
    data = data[:idx] + ENTRY.encode("utf-8") + data[idx:]
    with open(PATH, "wb") as f:
        f.write(data)
    print("inserted D-675 entry")
