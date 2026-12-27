# D-640 Docs-Runde — Entwürfe (Platzhalter: <HASH> = Code-Commit, <N> = Suite-Zahl je Variante)

## History §641 (Englisch, Buch-Sprache), ans Ende von doc/books/AdaptKey-History.md

## §641 - the import picker starts where the fresh file is: the Downloads navigation hint retires

Chip 9 of the eleven-task batch (plan `file-picker-date-sort.md`, origin request 2026-12-07: "Wenn ich ein
Wörterbuch importiere (install oder update) oder das Mini-LLM installiere, geschieht das über eine Anfrage
an den Standard-Browser. Und die dort präsentierte Liste ist offenbar immer nach Name sortiert. Das ist
schlecht, weil eine nicht oben stehende Datei dann extrem schwer zu finden sein kann. ... Wenn wir bei
dieser Anfrage noch den Vorschlag mitgeben können, dass nach Datum, neueste zuerst sortiert wird, wäre das
ein enormer Vorteil."). The analysis (byte-level in the android-35 SDK, 2026-12-07) answered the
"can we hand the picker a sort order?" question up front: NO public Intent extra dictates a documents
picker's sort order - neither `DocumentsContract` nor `Intent` carries one (verified to API 35, still true
in the moved-forward code: no SORT/QUERY_ARG anywhere in the source). The "other apps" that seem to sort
by date open the picker without `EXTRA_INITIAL_URI`: it then starts on its own Recent root - newest first
by construction, the freshly downloaded file on top. AdaptKey's D-413-era `EXTRA_INITIAL_URI` Downloads
hint was exactly what landed the picker in the alphabetically-shown Downloads folder.

Verification against the moved-forward main before anything was built (2026-12-10, 1.4.44/680, the perf PRs
integrated): both picker sites re-localized - `LanguagePacksActivity.startImport` (the putExtra at :363)
and the parallel `Tier3ModelActivity.startImport` (:114), nowhere else an `EXTRA_INITIAL_URI`;
`DownloadFileSupport.downloadsInitialUriHint()` (:86-88) and the post-import
`deleteIfRecentlyCreated()` cleanup (:46-58, the 60 s window :74) unchanged by the perf PRs.

The dialogue (2026-12-10, both calls in the session before building): the plan's §0 call with the
recommendation (a) was answered not with a choice but with a device finding that sharpened the diagnosis -
"Auf den Downloads IST bereits die Sortierung neueste zuerst eingerichtet. Aber wenn der Aufruf aus
AdaptKey kommt, startet die Liste alphabetisch." - the user had configured newest-first for Downloads in
the picker, yet the hint-driven entry still showed it alphabetically: the hint's landing ignores the
folder's own remembered sort, so the hint was the culprit. The follow-up question ("Was meinst du mit dem
Entfernen des Hinweises? Wenn dadurch die zuletzt verwendete Sortierung des Browsers genutzt wird, ist es
das, was wir wollen.") got the precise mechanism in reply - not a global last-used-sort restore, but the
picker's default "Recent" start, newest-first by construction, with Downloads staying reachable through the
picker's own side menu (where the user's configured sort applies) - and the Go followed: "Ja, Hinweis
entfernen (Empfohlen)".

Implementation (<HASH>): the `EXTRA_INITIAL_URI` putExtra removed at both call sites (D-413's own history is
why the hint existed at all - SAF's tree-level Downloads refusal on the real device - and why the
Recent-first start is the honest replacement: the picker's Recent root is standard behavior, no
best-effort guess), the now-unused `DownloadFileSupport.downloadsInitialUriHint()` helper retired with
them, both activities' and DownloadFileSupport's KDocs carrying the D-413 -> D-640 arc; the import flows
themselves untouched - the plain `ACTION_OPEN_DOCUMENT` single-file pick, the write grant for the
post-import cleanup, and `deleteIfRecentlyCreated()`'s 60 s window all stay exactly as they were.

Tests: `ImportPickerIntentRoboTest` +2 - both intents pinned literally bare (`ACTION_OPEN_DOCUMENT`,
`CATEGORY_OPENABLE`, the catch-all openable type, the write grant, and `extras == null`: no
`EXTRA_INITIAL_URI`, no sort hint - a `putExtra` sneaking back onto either intent breaks the pin on
purpose). Full suite green per variant (<N> each, 0 failures, +2 over the pre-round 2,391). The concluding
bump 1.4.44 -> 1.4.45 (680 -> 681) rides its own commit before the device-glance build
(rules/version-bump.md); the plan's header flips to IMPLEMENTIERT with the device acceptance pending and
the plan stays in doc/plan/ until the user confirms - then the git mv to done/ with the ABGESCHLOSSEN
header. Push rides the user's explicit instruction.

## Progress D-640 (Deutsch), zwischen den D-639-Block und D-645 in doc/books/AdaptKey-Progress.md

- **D-640 [Import-Picker mit der frischen Datei oben: der Downloads-Navigations-Hint (`EXTRA_INITIAL_URI`) an beiden Picker-Stellen entfernt - der Picker startet auf seinem eigenen Recent-Einstieg "Letzte", neueste zuerst; ein Sort-Extra existiert im SDK nicht (bis API 35 verifiziert), `deleteIfRecentlyCreated` unberührt] - IMPLEMENTIERT, Geräte-Abnahme ausstehend: Reihenfolge-Chip 9 des Elf-Task-Batch, Plan `file-picker-date-sort.md` bleibt in doc/plan/ (nach Nutzer-Bestätigung git mv nach done/ mit ABGESCHLOSSEN-Header).**
  Nutzer-Anfrage (2026-12-07): "Wenn ich ein Wörterbuch importiere (install oder update) oder das Mini-LLM installiere, geschieht das über eine Anfrage an den Standard-Browser. Und die dort präsentierte Liste ist offenbar immer nach Name sortiert. Das ist schlecht, weil eine nicht oben stehende Datei dann extrem schwer zu finden sein kann. ... Wenn wir bei dieser Anfrage noch den Vorschlag mitgeben können, dass nach Datum, neueste zuerst sortiert wird, wäre das ein enormer Vorteil." Erstbefund (byte-level im android-35-SDK): es gibt KEIN öffentliches Intent-Extra, das dem Dokumenten-Picker eine Sortierung vorschreiben kann - die "anderen Apps" zeigen sehr wahrscheinlich deshalb datumsortiert, weil sie den Picker OHNE `EXTRA_INITIAL_URI` öffnen (Start auf "Letzte"/Recent, neueste zuerst, die frisch geladene Datei oben).
  Re-Verifikation vor dem Anfassen (2026-12-10, gegen 1.4.44/680 mit den integrierten Perf-PRs): beide Picker-Stellen re-lokalisiert - `LanguagePacksActivity.startImport` (putExtra :363) und die parallele `Tier3ModelActivity.startImport` (:114), sonst nirgends `EXTRA_INITIAL_URI`, kein Sort-Extra/QUERY_ARG im Quellcode; `downloadsInitialUriHint` (:86-88) und `deleteIfRecentlyCreated` (:46-58, 60-s-Grenze :74) von den Perf-PRs unberührt.
  Calls im Dialog (2026-12-10, beide in der Session vor dem Bauen): (1) Plan §0 mit Empfehlung (a) gestellt - beantwortet nicht mit einer Wahl, sondern mit dem Gerätebefund, der die Diagnose schärfte: "Ich glaube, dass deine Analyse nicht korrekt ist. Auf den Downloads IST bereits die Sortierung neueste zuerst eingerichtet. Aber wenn der Aufruf aus AdaptKey kommt, startet die Liste alphabetisch." - die je-Ordner gemerkte Sortierung des Pickers gilt auf dem hint-getriebenen Einstieg nicht, der Hinweis ist der Täter; (2) die Rückfrage "Was meinst du mit dem Entfernen des Hinweises?" bekam den exakten Mechanismus: nicht global die zuletzt verwendete Sortierung, sondern der Recent-Einstieg ist per Konstruktion datumsabsteigend - Downloads bleibt über das Picker-Seitenmenü erreichbar (dort gilt die eingerichtete Sortierung); (3) das Go: "Ja, Hinweis entfernen (Empfohlen)".
  Umsetzung (<HASH>): den `EXTRA_INITIAL_URI`-putExtra an beiden Stellen entfernt (Picker-Start auf Recent; warum der D-413-Hinweis jetzt fällt - SAFs Baum-Downloads-Verweigerung auf dem echten Gerät als Ursprung, Recent als Standardverhalten statt Best-effort-Rate - steht in der Commit-Message und den KDocs), den damit toten Helfer `DownloadFileSupport.downloadsInitialUriHint()` mit entfernt, die KDocs beider Activities und von DownloadFileSupport auf den D-413 -> D-640-Bogen gebracht; Import-Flows sonst unverändert (Einzeldatei-Pick, Write-Grant für die Aufräum-Aktion, 60-s-Fenster).
  Tests: `ImportPickerIntentRoboTest` +2 (beide Intents wörtlich kahl gepinnt: `ACTION_OPEN_DOCUMENT`, `CATEGORY_OPENABLE`, Catch-all-Typ, Write-Grant, `extras == null` - kein `INITIAL_URI`, kein Sort-Hint; ein zurückschleichendes `putExtra` bricht den Pin bewusst). Vollsuite je Variante grün (<N>, 0 Fehler, +2 gegen den Vorrundenstand 2.391). Abschluss-Bump 1.4.44 -> 1.4.45 (680 -> 681) als eigener Commit nach der grünen Suite, vor dem Device-Glance-Build (rules/version-bump.md). Geräteläufe: Download -> Import öffnen -> die geladene Datei liegt ohne Scrollen oben (Sprachpaket und Mini-LLM); Downloads weiterhin über das Picker-Seitenmenü erreichbar (dort neueste zuerst, wie eingerichtet). Push fährt der Nutzer selbst.
