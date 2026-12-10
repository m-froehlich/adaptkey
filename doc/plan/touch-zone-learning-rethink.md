# AdaptKey — Plan: Tippzonen-Lernen überdenken (Konvergent statt Fransend)

**Status: OFFEN — Planung (2026-12-10); Reihenfolge-Chip 14 der erweiterten Runde. EXPLIZITE NUTZER-VORGABE:
Diese Runde ist ANALYSE-ERST — das Ist-Verhalten analysieren und klar benennen, dann die Anpassung
analysieren und die Wirkung bewerten. ERST DANN handeln wir: keine Umsetzung vor der Nutzer-Freigabe.**

Origin: Nutzer-Anfrage (2026-12-10): „Das Lernverhalten der Tippzonen müssen wir generell überdenken.
Derzeit führt das Lernen dazu, dass die Tippzonen immer weiter ausfransen und manch Buchstaben unbedienbar
werden. Entweder müssen wir das Lernen generell sehr stark begrenzen wie das schon auf manchen Tasten der
Fall ist, oder wir müssen sehr klar auch das genauere Treffen einer Taste honorieren. Wenn ich also drei Mal
neben die Taste treffe, lernt die Taste, dass ich gerne weiter draußen tippe. Tippe ich aber zukünftig
zentraler, geht die Zone auch wieder zurück. Kalibriert man diese Triebfedern richtig aus, sollte sich
daraus eine realistische Tippzone ergeben. Im Chip muss das Ist-Verhalten analysiert und klar benannt
werden und dann diese Anpassung analysiert und die Wirkung bewertet werden. Erst dann handeln wir."

---

## 0. Kurzfassung

- **Phase 1 (dieser Chip, ohne Code):** (1) das Ist-Verhalten des Touch-Zonen-Lernens exakt benennen —
  Update-Regel, warum Off-Center-Treffer nach außen akkumulieren, ob es überhaupt einen Rückweg gibt; (2)
  das Inventar der bestehenden Begrenzungen (welche Tasten sind wieso wie gekappt); (3) den
  Konvergenz-Entwurf ausarbeiten: zentrale Treffer ziehen Offset/Spread zurück Richtung Seed,
  distanz-proportionale Triebfeder, Seed-Verankerung (Regularisierung), konsistente Bias-vs-Rauschen
  unterscheiden; (4) die Wirkung bewerten: heilen gefranste Bestandsinstallationen selbst? Konvergenz-
  zeiten? Schutz echter Schreib-Bias (der Kernzweck des Modells bleibt: sich an den realen Versatz des
  Nutzers anzupassen — die Rückfeder darf echten Bias nicht wegbügeln), Zusammenspiel mit Kalibrierung
  (D-237) und T-06-Visualisierung.
- **Phase 2 (nur auf Nutzer-Freigabe, eigener Folgebump):** Umsetzung des freigegebenen Entwurfs inkl.
  Tests und Geräte-Abnahme.
- Der Nutzer hat beide Richtungen genannt — starke Begrenzung überall ODER Honoring präziser Treffer. Der
  Entwurf soll beides kombinieren: harte Deckel wo sie heute schon bewährt sind, plus konvergente Rückfeder
  als das eigentliche Neue. Empfehlungs-Frage an den Nutzer nach Phase 1: keine neue Einstellung
  (Nutzer-Grundsatz: nicht überkomplex), hard-wired mit benannten Tuning-Konstanten — falls die Geräterunde
  widerspricht, Einstellung nachziehen.

## 1. Befund — Inventar der berührenden Runden (Chip verifiziert gegen den heutigen Code)

- T-06-Touch-Modell mit Visualisierung; Lernen mit Grenzen (D-109); untere Reihen: harte, richtungs-
  spezifische Untergrenze (D-133); robustes Huber-Downweighting für das Lernmodell (D-159); Per-Key-Kappen
  als etablierte Muster: Enter-Kappe gegen Backspace-Drift (D-231), m-Kappe horizontal (D-233); Seeded-
  Spread skaliert nicht gegen verbreiterte Tasten (D-235); CalibrationActivity + TouchModelActivity
  zusammengeführt, Reset-Weg (D-237); T-06-Visualisierungs-Fund (D-236).
- Was der Chip in Phase 1 exakt benennen muss (der eigentliche Analyse-Kern): die aktuelle Update-Regel —
  wie ein Treffer Offset/Spread der getroffenen (und Nachbar-)Taste verschiebt, welche Distanz-Gewichtung
  gilt, ob es einen Schrumpf-/Rückweg in irgendeiner Form gibt (oder ob das System monotone Außenfransung
  ist), wie Seed aus der Kalibrierung und Lernen zusammenwirken, und welche Kappen heute wo greifen (und
  warum genau diese Tasten und nicht alle).
- Diagnose-Basis: falls das Ist-Verhalten sich nicht rein aus dem Code sicher benennen lässt, darf Phase 1
  einen rein-diagnostischen read-only-Zusatz vorschlagen (z. B. T-06-Zonen-Dump ins Diagnose-Log) — aber
  erst als Vorschlag im Diskussionsteil, nicht gebaut.

## 2. Phase-1-Deliverable (Diskussionsvorlage für den Nutzer)

1. **Ist-Behandlung:** die Update-Regel in einem Satz-Bild („ein Treffer verschiebt X um Y; Z verhindert
   nichts"), die Frans-Mechanik klar benannt (warum drei Off-Center-Treffer dauerhaft nach außen ziehen),
   die heutigen Kappen tabellarisch (Taste/Muster/Quelle-Runde/Grund).
2. **Konvergenz-Entwurf:** Rückfeder-Formulierung — zentrale Treffer (kleine Center-Distanz) reduzieren
   Offset/Spread distanz-proportional; Seed-Anker (Sanfte Regularisierung Richtung Kalibrierungs-Zone);
   Deckel bleiben/verallgemeinern (D-133-Muster überall?); Huber (D-159) als Rauschen-Dämpfer bleibt und
   komponiert mit der Feder; konsistenter Bias-Schutz: nur der MEDIANS-Versatz vieler Treffer bewegt die
   Zone bleibend, Einzelausreißer nie (das unterscheidet echten Schreibstil von Frans-Rauschen).
3. **Wirkungsbewertung:** Bestandsinstallationen mit gefransten Zonen — Selbstheilung ja/nein, in welcher
   Zeit, oder Reset nötig (Empfehlung); frische Installationen; Kalibrierungs-Profile unberührt; Risiken
   (Oszillation, zu träger Rückweg, Bias-Ausradieren) je mit Gegenmittel; T-06 macht die Feder sichtbar
   (Vorschlag).
4. **Entscheidungsvorlagen:** Variante A „nur Deckel überall", Variante B „nur Rückfeder", Variante C
   „Deckel + Rückfeder kombiniert (Empfehlung?)" — miteinander verglichen nach Heilkraft, Bias-Schutz,
   Komplexität; Tuning-Konstanten benannt (nicht als Settings).

## 3. Phase 2 (nur nach Nutzer-Freigabe)

- Umsetzung des freigegebenen Variante nach dem etablierten Chip-Muster: Vollsuite je Variante, Docs-Runde
  (History § + Progress), **`rules/version-bump.md`** (Abschluss-Bump als eigener Commit nach grünem Build,
  VOR dem Device-Glance-Build), Geräteabnahme (fransete Taste zentral tippen → Zone zieht sichtbar zurück,
  T-06 zeigt es; echte Bias-Schreiber behalten ihre Zone; andere Tasten unberührt), Plan-Move nach done/
  erst nach der Nutzer-Bestätigung.

## 4. Docs, Nummern

- Topics-Zeile D-649 im Einführungs-Commit gebucht (`doc/books/AdaptKey-Topics.md`).
- Phase 1 endet mit einem Docs-Commit: Plan-Addendum mit dem Ist-Befund + den Entscheidungsvorlagen; kein
  Code, kein Bump in Phase 1 (das ist ausdrücklich Nutzer-Wille: „Erst dann handeln wir").
