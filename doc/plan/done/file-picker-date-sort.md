# AdaptKey — Plan: Import-Dialog — die frische Datei oben sehen

**Status: ABGESCHLOSSEN (2026-12-10, device-confirmed auf 1.4.45/681: "Das sieht gut aus. Nehme ich. Bitte
abschließen."). Umsetzung als Reihenfolge-Chip 9 des Elf-Task-Batch: der Downloads-Navigations-Hint
(EXTRA_INITIAL_URI) ist an beiden Picker-Stellen entfernt (Sprachpaket + Mini-LLM), der Picker startet auf
seinem eigenen Recent-Einstieg "Letzte" — neueste zuerst, die frisch geladene Datei oben —, der damit toten
Helfer downloadsInitialUriHint() mit entfernt (deleteIfRecentlyCreated und die Import-Flows sonst
unverändert); 2 neue Robo-Pins (beide Intents kahl gepinnt, extras == null), Vollsuite je Variante grün
(2.393, 0 Fehler), Abschluss-Bump als eigener Commit vor dem Release-Glance-Build (sha256 05adbe20…).**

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
  (Analysestand 2026-12-07; am 2026-12-10 entfernt, siehe §4.)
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

## 1. Befund (Analyse 2026-12-07; Re-Verifikation 2026-12-10, siehe §4)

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

## 4. Verifikations-Addendum + Calls (2026-12-10, Umsetzungs-Chip 9 des Elf-Task-Batch)

Re-Verifikation gegen den Code-Stand 1.4.44/680 (Perf-PRs integriert, vor dem Anfassen re-lokalisiert):

- **Beide Picker-Stellen im heutigen Code**: `settings/LanguagePacksActivity.startImport` (der
  `EXTRA_INITIAL_URI`-putExtra in `:363`, der Kommentar dazu `:361-362`) und die parallele Stelle
  `settings/Tier3ModelActivity.startImport` (putExtra `:114`). Sonst nirgends `EXTRA_INITIAL_URI` im
  Quellcode; kein Sort-Extra/QUERY_ARG irgendwo (grep-frei — der byte-level-Befund vom 2026-12-07 bleibt
  gültig).
- `DownloadFileSupport.downloadsInitialUriHint()` (`:86-88`) und die Post-Import-Aufräumaktion
  `deleteIfRecentlyCreated()` (`:46-58`, 60-s-Grenze `:74`) von den Perf-PRs unberührt.

Calls im Dialog (beide in der Session, vor dem Bauen):

1. Plan §0 mit Empfehlung (a) gestellt — beantwortet nicht mit einer Wahl, sondern mit dem Gerätebefund,
   der die Diagnose schärfte: "Ich glaube, dass deine Analyse nicht korrekt ist. Auf den Downloads IST
   bereits die Sortierung neueste zuerst eingerichtet. Aber wenn der Aufruf aus AdaptKey kommt, startet
   die Liste alphabetisch." — der Nutzer hat den Downloads-Ordner im Picker selbst auf neueste-zuerst
   eingerichtet, doch der hint-getriebene Einstieg zeigt ihn trotzdem alphabetisch: die je-Ordner
   gemerkte Sortierung gilt auf dem Hinweis-Einstieg nicht. Damit war der Hinweis als Täter identifiziert
   und der Vergleich der Optionen (c) gegenstandslos.
2. Die Rückfrage "Was meinst du mit dem Entfernen des Hinweises? Wenn dadurch die zuletzt verwendete
   Sortierung des Browsers genutzt wird, ist es das, was wir wollen." bekam den exakten Mechanismus:
   nicht global die zuletzt verwendete Sortierung, sondern der Recent-Einstieg ("Letzte") ist per
   Konstruktion datumsabsteigend — Downloads bleibt über das Picker-Seitenmenü erreichbar (dort gilt die
   eingerichtete Sortierung). Antwort: "Ja, Hinweis entfernen (Empfohlen)".

Umsetzung (82956c2e, nach dem Go):

- Den `EXTRA_INITIAL_URI`-putExtra an beiden Stellen entfernt (Picker-Start auf Recent); warum der
  D-413-Hinweis jetzt fällt (SAFs Baum-Downloads-Verweigerung auf dem echten Gerät als Ursprung —
  der Ordner ließ sich nur navigieren, nicht gewähren; das hint-getriebene Landen zeigte ihn alphabetisch,
  strikt schlechter als der unterdrückte Plattform-Default; Recent ist Standardverhalten, kein
  Best-effort-Rate), steht in der Commit-Message und den KDocs.
- Den damit toten Helfer `DownloadFileSupport.downloadsInitialUriHint()` mit entfernt; die KDocs beider
  Activities und von `DownloadFileSupport` tragen den D-413 → D-640-Bogen. `deleteIfRecentlyCreated`
  und der Import-Fluss sonst unverändert (Einzeldatei-Pick, Write-Grant für die Aufräumaktion,
  60-s-Fenster).
- §2.1 (Geräte-Verifikation im Chip) damit gegenstandslos geworden: der Nutzerbefund aus dem Call
  beantwortete die Frage (a)-vs-(b) ohne extra Geräteläufe — der Abgleich erfolgt als Geräteabnahme
  der Umsetzung (Sprachpaket + Mini-LLM, geladene Datei ohne Scrollen oben; Downloads über das
  Seitenmenü erreichbar).
- Tests: `ImportPickerIntentRoboTest` +2 — beide Intents wörtlich kahl gepinnt (`ACTION_OPEN_DOCUMENT`,
  `CATEGORY_OPENABLE`, Catch-all-Typ, `FLAG_GRANT_WRITE_URI_PERMISSION`, `extras == null`: kein
  INITIAL_URI, kein Sort-Hint; ein zurückschleichendes `putExtra` bricht den Pin bewusst). Vollsuite je
  Variante grün (2.393, 0 Fehler, +2 gegen den Vorrundenstand 2.391).
- Offen: Geräteabnahme; der Move nach `done/` (ABGESCHLOSSEN-Header) führt bei der Nutzer-Bestätigung.
