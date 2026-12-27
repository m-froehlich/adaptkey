def read_bytes(p):
    with open(p, "rb") as f:
        return f.read()

def write_bytes(p, b):
    with open(p, "wb") as f:
        f.write(b)

# ---- 1) Progress (LF-only): header flip + device-cycle paragraph ----
prog = r"doc/books/AdaptKey-Progress.md"
data = read_bytes(prog)
assert b"\r\n" not in data, "unexpected CRLF in Progress"
text = data.decode("utf-8")

old_header = ("- **Perf-PR-Review-Runde (GitHub PRs 28/29/30/33 von nielstron) - IN PROGRESS (2026-12-10, \u00a7635 + \u00a7636; "
              "alle vier PRs tief gepr\u00e4ft, merge-first integriert und als 1.4.39/675 gebaut - die Ger\u00e4te-Runde "
              "best\u00e4tigt die drei neuen, dann Push per Nutzer-Anweisung).**")
new_header = ("- **Perf-PR-Review-Runde (GitHub PRs 28/29/30/33 von nielstron) - RESOLVED, device-confirmed (2026-12-10, "
              "\u00a7635 + \u00a7636 + Ger\u00e4tezyklus auf 1.4.39/675: die Pr\u00fcfrunden-Checklisten A/B/C laufen gr\u00fcn, der Nutzer "
              "best\u00e4tigt die Runde komplett - \"Sieht alles gut aus. K\u00f6nnen wir abhaken.\"; damit auch PR 28s aus der "
              "Vor-Runde geschuldete Ger\u00e4te-Best\u00e4tigung abgedeckt; Push per Nutzer-Anweisung).**")
assert old_header in text, "header not found"
text = text.replace(old_header, new_header, 1)

device = ("  Ger\u00e4tezyklus (2026-12-10, 1.4.39/675, \u00a7636; Checklisten scratchpad/perf_round_device_checklist.md, "
          "Bl\u00f6cke A/B/C): \"Sieht alles gut aus. K\u00f6nnen wir abhaken.\" - A (PR 29): Reclaim bei schnellem Tippen und "
          "Mid-Word, A-07-Undo, schnelle Cursor-Griff-Z\u00fcge ohne Jitter, Tippen auf die eigene Cursor-Position (die "
          "akzeptierte Rennkante des Ledger) ruhig; B (PR 30): Fensterwechsel in mehreren Apps ohne Flackern und ohne "
          "Leerraum, die Extra-Zeile mit dem einmaligen Host-Sprung auf die Endposition als passend empfunden (der "
          "bewusste Stable-Window-Trade-off), Seitenwechsel und Emoji-Panel inkl. Schnell-Tipp-Winkelchen ohne falsches "
          "Emoji, der Skin-Durchgang mit korrekten Chip-Farben je Skin und passendem Navigationsleisten-Kontrast, "
          "Clipboard-Chips; C (PR 33): Autokorrektur-Pr\u00e4zision \u00fcber schnelle Abs\u00e4tze, A-07, Kontakt-Namen nie gelernt, "
          "das Trogata-Team-Komposit, die Blacklist-Eskalation, das Chip-Tap-Gef\u00fchl w\u00e4hrend der Aufholfrist akzeptiert, "
          "Backspace-Halt und D-631-Wisch unver\u00e4ndert. Der Zyklus deckt damit auch PR 28s aus \u00a7635 geschuldete "
          "Ger\u00e4te-Best\u00e4tigung (sein W\u00f6rterbuch-/Korrektur-Pfad f\u00e4hrt in 1.4.39 mit). Runde geschlossen; Push per "
          "Nutzer-Anweisung - GitHub markiert PRs 29/30/33 mit unseren Merge-Commits (c6cb8bdb, 5534616e, b187c51f) "
          "automatisch als gemergt.")

marker = "\n\n\n- **D-632 ["
assert marker in text, "insertion marker not found"
text = text.replace(marker, "\n" + device + marker, 1)

write_bytes(prog, text.encode("utf-8"))
print("progress closed")

# ---- 2) History (CRLF): append the device-round addendum to section 636 ----
hist = r"doc/books/AdaptKey-History.md"
hb = read_bytes(hist)
assert b"\r\n" in hb, "unexpected LF-only History"
addendum = (
"**Device round (2026-12-10, user on-device, 1.4.39/675, the scratchpad/perf_round_device_checklist.md blocks "
"A/B/C) - the round closes: \u201cSieht alles gut aus. K\u00f6nnen wir abhaken.\u201d** PR 29's block A confirmed: reclaim on "
"fast typing and mid-word edits, the A-07 undo, fast cursor-handle drags without jitter, and taps onto the "
"caret's own position (the ledger's accepted narrow corner) behaving calmly. PR 30's block B confirmed: window "
"open/close in several apps without flicker or dead space, the extra-row's one-shot host jump (the deliberate "
"stable-window trade-off) reading as natural, page and emoji-panel switching - including the fast-tap-while-"
"building corner - never sending a wrong emoji, the skin walkthrough with correct suggestion-chip colours per "
"skin and matching navigation-bar contrast, clipboard chips. PR 33's block C confirmed: autocorrect exactness "
"across fast multi-paragraph typing, the A-07 undo, contact names never learned, the Trogata-Team hyphen "
"compound, blacklist escalation, the stale-bar chip-tap guard accepted by feel, backspace hold and the D-631 "
"word-delete swipe unchanged. The cycle thereby also covers PR 28's owed device confirmation from \u00a7635 (its "
"dictionary/correction path ships inside 1.4.39). The round is closed; push rides the user's explicit "
"instruction - GitHub auto-marks PRs 29/30/33 merged with our merge commits c6cb8bdb, 5534616e and b187c51f."
)
sep = b"\r\n"
add_bytes = addendum.encode("utf-8").replace(b"\n", sep)
if not hb.endswith(sep):
    hb += sep
hb += sep + add_bytes + sep
write_bytes(hist, hb)
print("history addendum appended")
