import io

t = io.open("doc/books/AdaptKey-Progress.md", encoding="utf-8").read()

d583 = """- **D-583 [German Messaging Register + Contractions] - RESOLVED, not yet device-confirmed (2026-11-28, §592; de pack 57): der sichtbare Kern des Wörterbuch-Plans - 213 kuratierte Register-Aktionen über dict.tsv (189,592 -> 189,698: +106 neue Chat-Oberflächen tschüss/okay/haha/lg-class + die 12 Apostroph-Kontraktionen geht's..tut's, +107 Anhebungen danke 49->15,000, ich ->15,000, Mal ->8,000, gestern 49->4,000, Grüße/Gruß, mach/GiB-Imperativ-Lesarten), alles im ein-Eintrag-je-wkey-Modell (Case-Kollisionen als Anhebung +OTHER-Tag, nie zweite Oberfläche); golden set 203 -> 211 (+4 Kontraktionen, +2 §6/D-196-Satzanfangs-Cases): gap_lexicon 0% -> 100%, particle 100% @1, greeting 96% @1, contraction 0% -> 20/70/90 (@3-Floor 60 mit der dokumentierten Frequenzgeometrie: ist/war/hat-Nachbarn + Warschau-Präfix-Dominanz auf "wars"), silent typo_chat recall 0.44 -> 0.68, precision 0.89 -> 1.00 (nich->noch-FP weg, die dakne-Klasse feuert); M4-Nachlese wie->geht's 800 im Pack; Q08+Q12 im Ledger gebucht de 26->34 (Q12 damit aktiv-core - en zeigt Q12 fehlend bis D-591, gewollt), version.txt 57, Pack byte-verifiziert, Catalog de 57/Q34; Gates PASS beide Cuts; Lemma-Befund kriegte->Krieg dokumentiert für M10.**\n
"""

marker = "- **D-584 [Bigram Revision + EN Refresh]"
i = t.find(marker)
assert i > 0, "D-584 entry not found"
t = t[:i] + d583 + t[i:]

io.open("doc/books/AdaptKey-Progress.md", "w", encoding="utf-8", newline="").write(t)
print("progress D-583 inserted before D-584")
