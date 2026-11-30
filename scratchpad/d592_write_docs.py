# D-592 docs: append History §606 and insert the Progress D-592 stub.
# Anchors verified before writing; UTF-8 preserved.

import sys

HIST = "doc/books/AdaptKey-History.md"
PROG = "doc/books/AdaptKey-Progress.md"

history_section = """
## §606 - D-592: the blueprint rollout closes as the ledger booking audit - all eleven blueprint measures verified booked or documented-unbooked, the one real gap healed (Q13 en retro-booked: the D-513 phase E hints delta had landed on the bundled asset itself), BUNDLED_ENGLISH_QUALITY 26 -> 27, the open cells handed to the ledger-driven per-language rounds; the plan is done

M12 was re-scoped on 2026-11-28 (the `pack-quality-indicator.md` user decision): the quality ledger (D-597) owns the rollout disposition - "what is missing in language X" is a column read over `dictionaries/quality_ledger.tsv` - and the per-class procedure documentation landed with D-597 (Guide §7c) and D-585 (§7d), leaving this milestone exactly two jobs: (1) the booking audit over the blueprint's own rounds M1-M11, whose sessions predate the ledger; (2) the open cells. This round closed the audit + documentation half (user call on the round's scope: "so gut wie nichts mehr zu tun - hauptsächlich Doku"); no dict.tsv sweep, no pack, no reseed, no app version bump.

The booking audit (scratchpad/d592_audit_report.md, chip-approved before anything was applied): every measure verified against the ledger, the round commits and the books - M1/Q09 (de+en, the retrospective booking), M3/Q08+Q12 de, M4/Q11 de+en, M6/Q10 de, M9/Q17 de with Q17 en as the documented "n" no-tail case (654 freq-1 remainder, 649 ADJECTIVE), M11/Q12 en - all booked in-round per the §7c rule 6 order (ledger -> version.txt -> catalog -> push); M2 (the harness), M5 (the §7d procedure), M7 (the veto-threshold code round) and M10 (the lemma-family inheritance, shipping to every language equally) documented-unbooked per §7c rule 7. Score cross-checks held: de column 40 (pack 60 · Q40), en column 26 (BUNDLED_ENGLISH_QUALITY 26, the v6 · Q26 row); quality_gate.py PASS on both cuts (de --capitalises-nouns with the D-581 denylist/typeability/lowercase-NOUN checks, the 78,254-row D-584 bigram hygiene and the D-586 confusable invariant over 3,475 pairs; en --lang en including the D-591 colloquial floors); GermanChatEvaluationTest + PackQualityLedgerTest + DeploymentPinsTest green on the Vorher run (Vorher = Nachher is the expected result for a round that touches no data).

The one real booking gap, found by the audit and healed in this commit: Q13 en. D-513 phase E (fc6006fc, 2026-11-05) applied the union-merge removals to the BUNDLED asset itself - app/src/main/assets/en/hints.tsv went from the stale German-derived symbol row (b=*;c=÷;d=°;e=€;f=ƒ;h=#;m=-;n=+;p=π;q=@;v=/;x=×) to the four removal markers (a=;o=;u=;s= - "the umlauts never reach the English page"), and English is QWERTY, consuming the overlay live to this day. The D-597 start-value archaeology derived en's column from the EN-plan catalog-entry comments and missed the round: the bundled asset has no catalog entry to leave a comment in. The cell is now "x" (a retro booking like M1's Q09), the source note says so, and BUNDLED_ENGLISH_QUALITY rides 26 -> 27 in the same commit per the PackQualityLedgerTest pin ("book the ledger first, then bump BUNDLED_ENGLISH_QUALITY in the same commit"); the built-in packs row reads v6 · Q27 from the next build. Deliberately no pack/reseed/app bump: a display/pin constant, not content - BUNDLED_DICTIONARY_VERSION stays 6.

The audit's smaller findings, applied as documentation only: the ledger header's "n"-example cited Q13/az whose cell is "-" (the Q13 convention books born-conform and no-hints cases as nothing - az, el, sr, ru, uk), so the example now cites the table's only actual "n" case, Q17/en; the Guide's Q05 section gains the de sentence (a capitalises-nouns language never books the bare-noun retrofit - a bare NOUN is its intended tagging per D-464 - so de's "-" is not open scope); the BUNDLED_ENGLISH core KDoc enumeration gains Q10 (D-573 was missing from the prose). Observations recorded without changes: en Q03/Q04/Q06/Q07 stay "-" deliberately - the bundled EN carries no lemma column, so Q03/Q06 lack their substrate, Q04 its paradigm source, and Q07 is the one class the books call open for en - visible scope for future rounds; Q13 ro/uz to be verified in their own rollout rounds.

What remains after this round is the ledger-driven rollout itself, language by language (the column read over the ~29 pipeline packs - el, es, fr ... - prioritised by usage), each application its own data round under its class's §7c/§7d procedure with the §7c rule 6 booking order. That is no longer this plan's scope: all twelve measures are closed, the plan moves to done/. The Native-Speaker-Review-Umbrella (Progress) stays open, untouched.
"""

progress_stub = """- **D-592 [Blueprint Rollout] - RESOLVED (2026-11-29, §606; user call - the booking audit has no device surface, closure class D-585/D-586/D-587: its proof is the ledger checks, the pin tests, both gate cuts and the golden set): der Blaupausen-Rollout schließt als Ledger-Buchungs-Audit + Doku - M1–M11 sämtlich verifiziert gebucht (Q09 de+en retro, Q08+Q12 de, Q11 de+en, Q10 de, Q17 de mit en als dokumentiertem n, Q12 en) bzw. dokumentiert unbelegt (M2/M5/M7/M10, §7c Regel 7); Score-Gegenproben de 40 / en 26 gehalten, eine echte Buchungslücke gefunden und im Commit geheilt: Q13 en retroaktiv x (D-513 Phase E hatte die Union-Merge-Removals aufs gebündelte hints-Asset angewandt - die D-597-Archäologie über Catalog-Entry-Kommentare verpasste das kommentarlose gebündelte EN), BUNDLED_ENGLISH_QUALITY 26 -> 27 im selben Commit (PackQualityLedgerTest-Pin), built-in-Zeile liest ab dem nächsten Build v6 · Q27, kein Pack/Reseed/App-Bump (Anzeige-/Pin-Konstante); Doku-Korrekturen (Ledger-Kopf-n-Beispiel → Q17/en, Guide-Q05-de-Satz, Q10 in die Core-KDoc-Aufzählung), Beobachtungen ohne Änderung verzeichnet (en Q03/Q04/Q06/Q07 bewusst offen - kein Lemma-Format; Q13 ro/uz in deren Runden prüfen); der eigentliche Rollout läuft ledger-getrieben als eigene Datenrunden je Sprache weiter (Spaltenlese, §7c/§7d-Prozedur, Regel-6-Buchungsordnung), der Plan ist DONE (done-Ordner); Review-Umbrella offen. Audit-Artefakte scratchpad/d592_audit_report.md + d592_apply_audit.py (untracked per Praxis).**
"""

with open(HIST, encoding="utf-8") as f:
    hist = f.read()
if "## §606 " in hist:
    sys.exit("History §606 already present")
if not hist.rstrip().endswith("M12 (D-592) only."):
    sys.exit("History tail anchor not found: " + hist.rstrip()[-80:])
with open(HIST, "a", encoding="utf-8", newline="") as f:
    f.write(history_section if hist.endswith("\n") else "\n" + history_section)

with open(PROG, encoding="utf-8") as f:
    prog = f.read()
if "D-592 [Blueprint Rollout]" in prog:
    sys.exit("Progress D-592 stub already present")
anchor = "- **D-593 [Space Update Marker Signal]"
idx = prog.find(anchor)
if idx < 0:
    sys.exit("Progress D-593 anchor not found")
with open(PROG, "w", encoding="utf-8", newline="") as f:
    f.write(prog[:idx] + progress_stub + "\n" + prog[idx:])

print("History §606 appended, Progress D-592 stub inserted before D-593")
