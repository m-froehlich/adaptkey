# AdaptKey — Plan: Import-Dialog — die frische Datei oben sehen

**Status: OFFEN — Planung (2026-12-07); Reihenfolge-Chip 9 von 10; Geräte-Verifikation + Nutzer-Call vor der
Umsetzung.**

Origin: Nutzer-Anfrage (2026-12-07): "Wenn ich ein Wörterbuch importiere (install oder update) oder das
Mini-LLM installiere, geschieht das über eine Anfrage an den Standard-Browser. Und die dort präsentierte
Liste ist offenbar immer nach Name sortiert. Das ist schlecht, weil eine nicht oben stehende Datei dann
extrem schwer zu finden sein kann. Es ist ohnehin schon sehr beschwerlich, die Datei so zu importieren. Wenn
wir bei dieser Anfrage noch den Vorschlag mitgeben können, dass nach Datum, neueste zuerst sortiert wird,
wäre das ein enormer Vorteil. Andere Apps scheinen das auch schon zu tun."

---

## 0. Kurzfassung

- **Erstbefund (API-Prüfung, byte-level im android-35-SDK):** es gibt **kein öffentliches Intent-Extra, das
  dem Dokumenten-Picker eine Sortierung vorschreiben kann** — weder `DocumentsContract` noch `Intent`
  tragen ein Sort-Extra (bis API 35 verifiziert). Die "anderen Apps", die scheinbar datumsortiert zeigen,
  öffnen den Picker sehr wahrscheinlich **ohne** `EXTRA_INITIAL_URI`: der Picker startet dann auf
  "Letzte"/Recent — neueste zuerst, die gerade geladene Datei liegt ohne Navigation oben.
- AdaptKey setzt heute bewusst den Downloads-Hinweis (`download/DownloadFileSupport.downloadsInitialUriHint()`,
  `:86-88`) — deshalb landet der Nutzer im Downloads-Ordner, dessen Listenansicht alphabetisch sortiert.
- Optionen (Call an den Nutzer nach Geräte-Verifikation):
  (a) **Empfehlung: Downloads-Hinweis fallen lassen** → Picker öffnet auf Recent (neueste zuerst). Preis:
  der direkte Downloads-Einstieg verschwindet; wer ihn braucht, navigiert einmal.
  (b) Hinweis behalten + Nutzer richtet im Picker einmal "Sortieren: Zuletzt geändert" ein — DocumentsUI
  merkt sich die Sortierung je Ordner (AOSP-Verhalten; OEM-Datei-Apps variieren). Kein Code, nur Wissen —
  falls (a) auf dem Gerät schlechter ist.
  (c) Beides auf dem Gerät vergleichen und dann entscheiden (die Runde beginnt ohnehin damit).
- Betroffene Stellen: `settings/LanguagePacksActivity.kt:351-366` (ACTION_OPEN_DOCUMENT +
  EXTRA_INITIAL_URI) und `settings/Tier3ModelActivity.kt:105-117` (dieselbe Struktur für das Modell). Der
  Browser-Download selbst (ACTION_VIEW, `:336-343` bzw. die Tier-3-MODEL_URL) liegt außerhalb der App —
  dort sortiert der Browser, das bleibt so.
- Kein Feature-Tip.

## 1. Befund (Analyse 2026-12-07)

- Beide Picker: `CATEGORY_OPENABLE`, `type */*`, `FLAG_GRANT_WRITE_URI_PERMISSION`,
  `putExtra(DocumentsContract.EXTRA_INITIAL_URI, downloadsInitialUriHint())`; kein Sort-Extra irgendwo
  (grep-frei — und public-API-frei, s. o.).
- D-413/D-386-Präzedenz: SAF verweigert baumartige Downloads-Zugriffe auf echten Geräten
  (`doc/books/AdaptKey-History.md` §329); der INITIAL_URI-Hinweis ist dokumentiert Best-effort (`:86-88`).
  Ein hypothetisches Sort-Extra wäre ebenfalls Best-effort gewesen; die Recent-Option ist dagegen
  Standardverhalten des Pickers.
- `deleteIfRecentlyCreated()` (`:46-58`, 60-s-Grenze `:74`) räumt nach dem Import auf — unberührt.

## 2. Umsetzung (nach Geräte-Verifikation + Call)

1. Geräte-Verifikation im Chip: Picker-Startverhalten mit und ohne INITIAL_URI-Hinweis auf dem Gerät des
   Nutzers dokumentieren (Befund in den Plan-Status schreiben).
2. Empfohlene Änderung: den `EXTRA_INITIAL_URI`-putExtra an beiden Stellen entfernen (Picker-Start auf
   Recent); D-413-History-Verweis in der Commit-Message, warum der Hinweis jetzt fällt.
3. Falls das Gerät (b) besser findet: keine Code-Änderung — stattdessen nur Plan-Dokumentation (keine
   Einrichtungs-Strings für eine Einmal-Anleitung).
4. Tests: Robolectric-Pins an den Intents (kein Sort-Extra, kein INITIAL_URI — Felder pinnen), Import-Flows
   unverändert grün; Vollsuite je Variante.

## 3. Docs, Nummern, Commits, Version

- Topics-Zeile D-640 im Einführungs-Commit gebucht; History § + Progress D-640 am Rundenende — mit dem
  API-Verifikations-Befund ("kein Sort-Extra public"), damit die Antwort auf "können wir das mitgeben?"
  im Buch steht.
- **`rules/version-bump.md` lesen und befolgen:** ein Abschluss-Bump als eigener Commit nach grünem Build
  — auch eine so kleine Runde: ein Feature, ein Bump (Zahlen aus `app/build.gradle.kts` ablesen).
- Plan nach Abschluss per `git mv` nach `done/`, Status-Header anpassen.
- Gerät: Download → Import öffnen → die geladene Datei liegt ohne Scrollen oben.
