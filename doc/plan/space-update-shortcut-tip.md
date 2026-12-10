# AdaptKey — Plan: Tip „Space-Update-Shortcut" (Langdruck auf Space bei anstehendem Update)

**Status: IMPLEMENTIERT (2026-12-10, Reihenfolge-Chip 11 von 11; Chip 10 = D-641 ist bewusst für den
Schlussakt zurückgestellt, nicht Teil dieses Themas); Geräte-Abnahme ausstehend. Der Plan bleibt in
`doc/plan/`, bis der Nutzer die Abnahme bestätigt — dann `git mv` nach `done/` mit ABGESCHLOSSEN-Header.
Umsetzung: Befund re-lokalisiert (das D-593-Prädikat hat genau einen Schreiber, `updateSpaceLabel()`;
der Marker zeichnet nur auf der Buchstabenseite, D-594), Arming am sichtbaren Übergang - der Aufruf
steht nach dem Marker-Push im selben Refresh, hinter `SpaceUpdateMarker.visible()` mit den frisch
geschobenen Werten, resistent gegen die PR-30-Guards (Wert-Neuberechnung, kein Rebuild-Nebeneffekt);
der D-334-unterdrückte Zweig armiert nie. Code + Strings + Tests grün (Vollsuite je Variante 2.394,
0 Fehler), Abschluss-Bump 1.4.45 -> 1.4.46 (681 -> 682) als eigener Commit vor dem Device-Glance-Build.
Geräteläufe: gehostetes neueres Sprachpaket (D-580-Ablauf) -> die Ambra-Anzeige erscheint zum ersten
Mal -> der Tip steht einmal in der Leiste; Langdruck auf Space öffnet die Sprachpakete hervorgehoben;
nach zwei Wort-Commits ist der Tip weg; Reset im Feature-Katalog armiert bei der nächsten
Marker-Anzeige neu.**

Origin: Nutzer-Anfrage (2026-12-07): „Wenn das erste Mal die Meldung auf der Space-Taste kommt, dass ein
Update des Wörterbuches bereitsteht, sollte es einen Tip-of-the-day geben, dass man via Long-Press auf Space
zur Sprachverwaltung springen kann."

---

## 0. Kurzfassung

- Ein neuer Feature-Tip im bestehenden Kanal (`done/feature-tips.md`): armiert genau dann, wenn das
  Space-Update-Marker-Feature zum **ersten Mal sichtbar** wird (D-593-Signal, D-594-Ambra-Füllung); der
  Tip-Text lehrt den D-595-Shortcut — Langdruck auf Space öffnet bei anstehendem Update direkt die
  Sprachverwaltung (`LanguagePacksActivity`, hervorgehoben).
- Trigger = das sichtbare Marker-Ereignis, nicht die bloße Katalog-Kenntnis: armiert wird an derselben
  Stelle, an der das Marker-Prädikat (installiert + Katalog neuer + D-334-Unterdrückung) zum ersten Mal
  greift und die Leertaste tatsächlich zeichnet.
- Einmalig je Installation (`FeatureTipStore`-Flag), Commit-Budget 2 wie jeder Tip; wenn in dem Moment
  ein anderer Tip aktiv ist, wird die Armierung verworfen und **nichts als gezeigt markiert** — der nächste
  Marker-Refresh versucht es wieder (Selbstheilung aus der Arming-Semantik: Flag wird erst beim Arming
  geschrieben).
- Bestandsinstallationen armieren bei ihrer **nächsten** anstehenden-Update-Anzeige (nicht rückwirkend) —
  dokumentierte Absicht, kein Nachtrag von Historie.
- Kein Nutzer-Call (der Trigger ist vom Nutzer präzise vorgegeben); kein Mechanismus-Code ändert sich —
  Id, Arming-Stelle, Text sind die ganze Runde.

## 1. Befund (Analyse 2026-12-07)

- Marker-Feature ist komplett ausgeliefert: Plan `space-update-marker.md` — D-593 (Signal: das exakte
  `buildRow()`-Prädikat „installed + catalog newer + D-334 suppression", neu berechnet an den Label-
  Refresh-Punkten des Service), D-594 (Ambra-Füllung + zweizeiliges Label „Update verfügbar" auf der
  Buchstabenseite), D-595 (bei anstehendem Update öffnet Space-Langdruck `LanguagePacksActivity`
  hervorgehoben; D-401-Cursor-Control pausiert bis zur Installation), D-596 (grüner Einmal-Flash nach
  erfolgreicher Installation).
- Tip-Kanal ist generisch: `onboarding/FeatureTips` (Zustandsmaschine, höchstens ein aktiver Tip, Budget 2,
  Armierung = erste Anzeige + Flag-Schreibzeitpunkt), `onboarding/FeatureTipStore` (Präfix
  `feature_tip_shown_`, Backup-Ausschluss, `resetAll()` iteriert den Katalog), Arming-Naht
  `maybeArmFeatureTip(id, chipText)` im Service (D-619-Runde), Injektion als Takeover in
  `showSuggestions()`/`showNextWordPredictions()`. Ein neuer Tip = `FeatureTipId`-Eintrag + Arming-Helfer +
  Trigger-Aufruf + String. Der Tip-Injektor hängt an der ordentlichen Pipeline und überdeckt weder den
  Marker-Moment (der ist Tastatur-seitig) noch andere Direkt-Pushes.
- Keine Interaktion mit D-596: der grüne Post-Install-Flash ist ein anderes Ereignis und bekommt bewusst
  keinen Tip (die Installation ist da schon gelernt).

## 2. Umsetzung

1. `FeatureTipId`-Eintrag `SPACE_UPDATE_SHORTCUT` (KDoc: Trigger ist das erste sichtbare Marker-Ereignis,
   nicht die Katalog-Kenntnis).
2. Arming-Stelle: dort, wo das D-593-Prädikat an den Label-Refresh-Punkten ausgewertet wird — armieren
   genau im Zweig, der das Marker-Zeichnen einschaltet (erste Sichtbarkeit). Der Chip re-lokalisiert die
   Stelle vor dem Anfassen (Plan-Referenz: `space-update-marker.md`, D-593-Abschnitt). Kein Arming im
   D-334-unterdrückten Zweig.
3. Arming-Helfer nach D-619-Muster (`maybeArmSpaceUpdateTip` → `maybeArmFeatureTip`), Aufruf **nach** dem
   Marker-Zeichnen im selben Refresh.
4. Chip-Text (Nutzer-Wortlaut als Kern): DE „Ein Wörterbuch-Update wartet: Lange auf die Leertaste drücken
   öffnet direkt die Sprachverwaltung."; Base-EN entsprechend; String-Name `d642_tip_space_update_chip`
   (Namensschema der Kanal-Strings) in allen 32 Locale-Ordnern via Scratchpad-Skript (D-559/D-619-Präzedenz,
   byteweise CRLF-erhaltend).
5. Sonst nichts: Store-Flag, Budget, Takeover-Vorrang, Reset-Link im Feature-Katalog und Backup-Ausschluss
   deckt der Kanal automatisch (Präfix-Filter, `resetAll()` iteriert `FeatureTipId.entries`).

## 3. Tests

- `FeatureTipsTest` +1: einmalig armiert, Budget 2, verwerfende Armierung bei aktivem anderen Tip lässt das
  Flag ungeschrieben (Re-Arm beim nächsten Refresh).
- `UiLocaleConsistencyTest` grün (32 Locale-Ordner). Arming-Stelle ist Service-Oberfläche — kein Harness
  (D-619-Präzedenz). Vollsuite je Variante als Runden-Gate.

## 4. Docs, Nummern, Commits, Version

- Topics-Zeile D-642 im Einführungs-Commit gebucht (`doc/books/AdaptKey-Topics.md`); History § + Progress
  D-642 am Rundenende.
- **`rules/version-bump.md` lesen und befolgen:** ein Abschluss-Bump als eigener Commit nach grünem Build,
  VOR dem Device-Glance-Build (Zahlen aus `app/build.gradle.kts` ablesen).
- Plan nach Abschluss per `git mv` nach `done/`, Status-Header anpassen.
- Gerät: gehostetes neueres Sprachpaket (D-580-Ablauf) → die Ambra-Anzeige erscheint zum ersten Mal → der
  Tip erscheint einmal in der Leiste; Langdruck auf Space öffnet die Sprachverwaltung hervorgehoben; nach
  zwei Wort-Commits ist der Tip weg; Reset im Feature-Katalog armiert bei der nächsten Marker-Anzeige neu.
