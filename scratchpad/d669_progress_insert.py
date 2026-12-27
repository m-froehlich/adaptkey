# -*- coding: utf-8 -*-
# D-669 round closure: insert the Progress ledger entry above D-667 (newest first).
# The file is CRLF-dominant - the entry is written with CRLF endings.
import os

PATH = r"D:\workspace-ai\adapt-key\doc\books\AdaptKey-Progress.md"
ANCHOR = b"- **D-667 [Feature Overview: E"

ENTRY = (
    "- **D-669 [Incognito Flag Compliance + Manual Incognito Toggle - IME_FLAG_NO_PERSONALIZED_LEARNING "
    "becomes its own field mode in the D-650 (Password Field Hygiene) architecture (decoded from "
    "imeOptions, NOT inputType, beside isPasswordField - javap-verified 0x1000000 against android-35), "
    "consolidated into the derived shield terms (incognitoEffective / learningSuppressed / "
    "candidatesBundledOnly / touchLearningAllowed) instead of scattered ifs: a flagged field LEARNS "
    "nothing (learnWord/learnWordStrong/reinforceFromTier3 incl. PendingLearnStore, credential capture, "
    "the G-04 blacklist writes, the D-646 store writes behind the kept double-shift flip) and READS "
    "nothing personal (the provider's per-call bundledOnly gate: learned-only candidates dropped, the "
    "learned frequency/bigram boosts and the personal trigram pass skipped, surfaces resolved "
    "bundled-only, continuation memo keyed with the flag), touch-zone learning freezes write-only (the "
    "typing profile AND the learned zones keep driving resolution - an incognito field stays fully "
    "usable), diagnostics deliberately keep logging (user call, documented for reviewers), and the "
    "extra row carries the incognito toggle (Slot 2 next to the credential button, control AND "
    "indicator: the flag auto-presses it, the manual session persists across fields and pins the row "
    "open as the explicit §48 exception, a tap in a flagged field sets a per-field OFF override that "
    "dies at every field change, deactivation closes the row after a 350 ms visible beat, swipe-down "
    "suspended while pinned, the credential toggle cannot override the mode); the feature overview "
    "gains entry f50 \"Incognito fields learn nothing\" directly below f46 in Security & control] - "
    "RESOLVED, GERÄTE-BESTÄTIGT (2026-12-21, History §703; der Nutzer: \"Perfekt! Schließe den Plan "
    "bitte ab und verschiebe ihn nach done.\"): die Gap-Analyse (Tier 2, \"Incognito flag compliance\", "
    "S) als Ursprung, Plan `incognito-flag-compliance.md` nach done/ verschoben (ABGESCHLOSSEN-Header).\r\n"
    "  Design-Calls (Planungs-Chat 2026-12-21): F1-B (nichts Persönliches weder Ein- noch Ausgang; der "
    "Mini-LLM bleibt aktiv, reine Inferenz), F2-A Touch-Zonen frieren (Nutzer-Call gegen die "
    "Empfehlung, write-only geschärft: Seed + gelernte Zonen wirken weiter, \"sonst könnte ein "
    "Incognito-Feld unbenutzbar werden\"), F3-B Diagnostics loggt weiter (Nutzer-Call gegen die "
    "Empfehlung, datiert dokumentiert), F4 der Toggle als Kontrolle und Indikator, F5-B abgeleitete "
    "Schutzbegriffe statt verstreuter ifs, F6-A reine Policy-Klasse statt Robolectric-Harness; fünf "
    "nachgeschärfte Calls (Session-Persistenz + Pinning, Feld-Override, sichtbarer Close-Beat, "
    "Credential-Toggle absolute Flag-Grenze, 🕶-Glyph mit Vektor-Fallback).\r\n"
    "  Umsetzung: `IncognitoPolicy` + `IncognitoPolicyTest` +11 (Flag-Dekodierung, der Fünf-Zeilen-Tap-"
    "Tisch, die Schutzbegriffe), Service-Gates (learningSuppressed an den Lernpfaden, "
    "candidatesBundledOnly über sieben Provider-Methoden mit PipelineSnapshot/CommitPlanKey-Fassung), "
    "5 Provider-Read-Gate-Pins, Extra-Row-Slot-Verschub über die slotMarginStart-Mechanik, "
    "`d669_extra_row_incognito` + das f50-Paar × 32 Locales (fr/it/pl/uz-Apostrophe als Escape-Fälle); "
    "2.636 Tests grün in beiden Varianten, assembleRelease grün. Bump 1.5.54/739 als eigener Commit "
    "vor dem Device-Build; der f50-Katalog-Eintrag und die beiden Nachbesserungen (350-ms-Close-Beat, "
    "korrigierter Katalog-Text \"Tipp-Profil und gelernte Zonen wirken, nur ihr Lernen pausiert\") "
    "fahren im selben unveröffentlichten Slot. Die CRLF-Lektion (das erste Strings-Skript schrieb die "
    "32 Dateien LF statt CRLF - Ganzdatei-Diffs, verlorene blame-Zuordnung; die Fixup-Rebase scheiterte "
    "an der Baum-Reihenfolge, dann byte-genauer Wiederaufbau der vier Runden-Commits vom Intro aus): "
    "in History §703 dokumentiert. Commits: (a) Intro, (b) Code, (c) Bump, (d) Docs, (e) Abschluss. "
    "Push fährt der Nutzer.\r\n"
)

with open(PATH, "rb") as f:
    data = f.read()
if b"D-669 [Incognito Flag Compliance" in data:
    print("ALREADY PRESENT")
else:
    idx = data.find(ANCHOR)
    if idx < 0:
        raise SystemExit("anchor not found")
    data = data[:idx] + ENTRY.encode("utf-8") + data[idx:]
    with open(PATH, "wb") as f:
        f.write(data)
    print("inserted D-669 entry")
