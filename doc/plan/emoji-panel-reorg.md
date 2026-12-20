# AdaptKey — Plan: Emoji Panel Reorg (D-666)

**Status: IMPLEMENTIERT (2026-12-20, Commits (a)-(c) + Docs + Bump) — NACHBESSERUNG OFFEN
(§8, 2026-12-20, Geräte-Feedback zur Umsetzung; die zwei Design-Wahlen sind im Question-Tool
beantwortet: Ton-Zeile Variante A, SYMBOLS-Icon ✅). Derselbe unveröffentlichte 1.5.53-Slot,
kein neuer Bump. Die §7-Geräteläufe der Nachbesserung stehen aus. Umsetzungsnote zur §3.6-Zellzahl:
das Grid zeigt 402 Ton-Familien-Zellen auf dem echten Datensatz (die Facts-419 doppelt-zählen die
17 FE0F-Quirk-Basen; Begründung in History §701 und Spec L-03).**

Origin: das Geräte-Feedback des Nutzers zu D-664/D-665 (2026-12-20), wörtlich die Idealvorstellung
in der Planungssitzung; er bat um Bewertung und Plan vor dem Bauen ("Lass uns das erst nochmal
planen, um nicht blind loszulegen"). Der Seed-Schutz wurde in der Nachfrage-Runde auf den
Nutzer-Gegenvorschlag umgestellt: eine **Floor-Regel** (Mindestbestand n) statt verfall-immuner
Seed-Einträge — "die Favoriten einfach nie auf weniger als genau n zusammenschrumpfen (außer ich
lösche sie explizit)". Agenten-Bewertung: angenommen — einfacher (kein Flag, keine Immun-Branches)
und besser (der Schutz folgt dynamisch den aktuellen Top-n statt der starren Seed-Liste).

Fakten, vor dem Planen an der gebauten Datei verifiziert (`scratchpad/d666_facts.py`/
`d666_facts2.py`): das People-Grid beginnt korrekt mit 👋 (die "Smiley mit Haaren"-Beobachtung war
das Tab-Icon 🧑 als erster Chip der Chip-Zeile, nicht ein Grid-Eintrag — keine Umsortierung, das
Icon wechselt auf 👋); alle Hauttöne des Sets liegen in genau einer Kategorie (PEOPLE_BODY, auch
🤝); PEOPLE_BODY dedupliziert (Basen ohne Ton) = **419 Einträge** (von 2.430): 308 Basen mit
vollem Basis+5-Satz, 17 mit FE0F-Besonderheit (🖐/✌/☝/✍-Klasse: die RGI-Ton-Formen tragen kein
FE0F), 75 ohne Töne.

## 0. Calls — BEANTWORTET (2026-12-20, Question-Tool)

1. **Favoriten-Zahlen**: **2 / 14 / 60** (Empfehlung gefolgt).
2. **Seed-Zusammensetzung**: alle drei Kandidaten gewählt — Seed = **👍 😉 😀 😂 ❤️ 🙏**
   (die drei Basis-Emojis des Nutzers + die Unicode-Statistik-Anker 😂/❤️/🙏), **n = 6**.
3. **Bestehende D-665-Favoriten**: **verworfen**, frischer Seed (der D-665-Zwischenstand ist ein
   unreleased Teststand auf dem eigenen Gerät; die Seed-Vorbelegung deckt den Start ab).

## 1. Motivation und Befunde

Das Geräte-Feedback (2026-12-20) in Punkten: die aktive Kategorie ist nicht erkennbar; die
Chip-Zeile (D-664 §3.5) ist unverständlich ("irgendwas ausgewählt, aber was das bedeutet, ist
nicht ersichtlich"); die Hauttöne stehen alle nebeneinander ("die Masse sehr unüberschaubar");
der D-665-Langdruck las sich als "irgendein Effekt... Multi-Selektion" ohne erkennbaren Zweck;
die Recents-Liste ("die Uhr") überschneidet sich mit den Favoriten ("der Stern") — "Ich brauche
nur eine Favoriten-Liste." Die Idealvorstellung des Nutzers (Messenger-üblich): Favoriten
vorausgewählt und mit 👍😉😀 (gelb) vorbelegt, klare Ausgewählt-Markierung auf jedem Tab,
Hauttöne als Umschalter-Zeile nur in der People-Kategorie mit je genau einem Emoji, gemerkter
Hautton, keine Long-Presses außer dem Favoriten-Entfernen über einen Bestätigungs-Chip, und
Favoriten nach *Benutzungshäufigkeit* statt MRU mit zeitlich gedämpfter Zählung, die Einträge
"von ganz alleine" wieder verdrängt ("Einmal einen Exoten benutzt, schon ist er an Platz 1. Das
stört mich bei anderen Messengern immer etwas.").

Bewertung (im Chat vorgetragen, vom Nutzer grundsätzlich getragen): alle Punkte ja; der
Ton-Umschalter ist der eigentliche Entmassungs-Hebel (2.430 -> 419); die Recents-Räumung ist die
Konsequenz aus "eine Liste"; die Chip-Zeile weicht der Ton-Zeile; der Datensatz bleibt
Unicode-Reihenfolge (kein Umsortieren — die Beobachtung heilt über das Icon 👋).

## 2. Agreed decisions

1. **Tab-Leiste**: 🔍 Suche (bleibt dauerhaft gerahmte Action, D-318) | 🌟 Favoriten | 9
   Kategorien. Der Recents-Tab (🕐) entfällt samt Codepfad (§3.5). Der ausgewählte Tab trägt
   Rahmen + Füllung (`framedTabBackground`-Paar, D-644-Skin), ungewählte sind schlicht — die
   Suche ist nie "ausgewählt" (sie verlässt das Panel sofort).
2. **Beim Betreten Favoriten**: jedes `setSurface(EMOJI)` zeigt den Favoriten-Tab (kein
   Zustands-Erinnern über Öffnungen hinweg).
3. **PEOPLE_BODY-Tab-Icon 👋** (war 🧑 — die Nutzer-Beobachtung "Smiley mit Haaren als
   Repräsentant" war genau dieses Icon bzw. der All-Chip der Chip-Zeile).
4. **Favoriten V2** (§3.2/§3.3): nutzungszähler-basiert mit Verfall, nicht MRU; **Floor-Regel**
   statt Seed-Flag (§3.2): die Liste schrumpft durch Verfall nie unter n = 6; Vorbelegung mit
   **👍 😉 😀 😂 ❤️ 🙏** (gelbe/normale Varianten) beim allerersten leeren Stand.
5. **Ton-Zeile ersetzt die Chip-Zeile**, nur im PEOPLE_BODY-Tab; sechs Chips ✋ + die fünf
   Ton-Hand-Glyphen (selbsterklärend, null neue Farben/Strings); der gewählte Ton wird gemerkt
   (gerätelokal, Emoji-Prefs) und tauscht sichtbare Zelltexte, nie die Liste — Scrollposition
   bleibt stabil per Konstruktion.
6. **Long-Press nur im Favoriten-Grid**, und nur für das Entfernen über den Bestätigungs-Chip
   (§3.4). Keine Zellen-Long-Presses in Kategorien/Standard-Tabs mehr.
7. **Suche unverändert** (D-317/D-318): zeigt weiterhin alle Varianten inkl. Töne — die bewusste,
   dokumentierte Ausnahme zur Ton-Deduplizierung (nur Kategorie-Grids deduplizieren).
8. **Recents-Räumung** (§3.5): `RecentEmojis`/`RecentEmojiStore`, `setRecentEmojis`, das
   recent-Grid und der Commit-Pfad-Eintrag fliegen; der alte Persistenzstand wird verworfen
   (Call 2-Kontext: siehe §0 — die Recents selbst sind nicht gemeint; der Favoriten-Migrations-
   Punkt ist Call 2).

## 3. Design

### 3.1 Tab-Leiste und Ausgewählt-Zustand

`EmojiPanelView`: der favoriten Tab bekommt die gleiche `tabButton`-Behandlung wie die anderen;
eine private `selectedTab`-Markierung (favoriten | category | keins) zeichnet den Rahmen
(`framedTabBackground()`) auf den aktiven Button und cleared den vorherigen — `applySkin` baut
alle Rahmen neu (bestehende Schleife, erweitert). Die Suche bleibt dauerhaft gerahmt (D-318,
unverändert). Beim Panel-Öffnen ruft der Service die neue `showFavoritesTab()` (§3.3).

### 3.2 Favoriten-Datenmodell (pure `FavoriteEmojis` V2)

```kotlin
data class FavoriteEntry(val emoji: String, val count: Int, val lastUsedDay: Long)
```

Kein Seed-Flag — der Schutz ist die Floor-Regel (die Nutzer-Gegenvorschlag, minimalste Form):

- `recordUse(entries, emoji, day)`: Entry vorhanden -> count+1, Tag aktualisiert; fehlend ->
  count 1 (unsichtbar). Ergebnis: nach gealtertem Score sortiert, Kappe 64.
- `visible(entries)`: nur count >= 2 (oder Floor-bestand), in Ranking-Reihenfolge — genau die
  W-02-Präzedenz (Eintrittsschwelle 2; ein Einmal-Exot kommt nie nach vorn).
- `rankingScore(count, idleDays) = count * 0.5^(idleDays / 14)` — Halbwertszeit als Konstante
  `HALF_LIFE_DAYS = 14` (die D-411/D-429-Familie; Ranking-only, der gespeicherte Zähler bleibt
  roh — das D-411-Muster "rescaling is ranking-only, the raw count is what the gates read").
- **Floor (`FLOOR_SIZE = 6`)**: `sweep(entries, today)` entfernt verfallene Einträge
  (idleDays > `EXPIRY_DAYS = 60`, die D-389/D-607-Familie) **aufsteigend nach gealtertem Score
  und stoppt, sobald nur noch n übrig wären** — d.h. die aktuellen Top-n verfallen nie. Das ist
  der ganze Seed-Schutz: dynamisch die stärksten n, kein Flag, keine Immun-Branches. Ausgeführt
  beim Laden (der Tages-Wert macht es idempotent).
- Explizites Löschen (§3.4) darf die Liste unter n bringen — eine Liste unter n wird von dannan
  nur noch durch Nutzung gefüllt (der Sweep entfernt ohnehin nichts mehr, wenn len <= n).
- Kappe 64 bleibt (64 > n, kein Konflikt mit der Floor-Regel).
- `seedEntries()`: 👍 😉 😀 😂 ❤️ 🙏, count 8, lastUsed = heute, als GANZ NORMALE Entries beim
  allerersten leeren Stand geschrieben (der Start-Zähler hält sie sichtbar und oben, bis echte
  Nutzung überholt; danach gelten sie wie jeder andere Entry — inklusive Verfall abseits der
  Top-n und Löschung).
- Sortierung: Score absteigend, Gleichstand nach letzter Nutzung (Stabilität).
- Zwei Töne desselben Emojis sind zwei Einträge (eigenständige Sequenzen) — per Konstruktion.

### 3.3 Persistenz, Service

`FavoriteEmojiStore` V2: JSON-Array von Objekten `{e, c, t}`; der alte D-665-String-Array-Stand
wird verworfen (Call 3) — beim Laden einer leeren Liste greift `seedEntries()`; der gewählte
Hautton: eigener Key `"tone"` (0..5) in derselben Prefs-Datei, gerätelokal, kein Backup (wie
Favoriten). Service: `commitEmoji` ersetzt den Recents-Dreiklang durch `FavoriteEmojis.recordUse`
-> Store-Save -> View-Push; `setSurface(EMOJI)` ruft `showFavoritesTab()`.

### 3.4 Das Entfernen über den Bestätigungs-Chip (das eine Long-Press)

Long-Press auf eine Favoriten-Zelle armiert den Takeover-Chip in der Vorschlagsleiste (das
D-488/Feature-Tip-Muster): Text `<emoji> · Löschen bestätigen` (ein neuer String,
"Löschen bestätigen" wie vom Nutzer vorgegeben, × 32 Locales; EN "Confirm delete"). Tap = Entry
komplett entfernen (auch ein Seed — es kehrt später als normaler Zähl-Eintrag zurück, wenn wieder
benutzt) + Chip weg. Verwerfen: jeder Tab-Wechsel, Panel-Schließen, Feldwechsel, jede andere
Leisten-Nutzung (die bestehenden Takeover-Verwerfungs-Pfade). Kein zweiter Long-Press-Arm, keine
Liste von Pendings — ein Entry. Panel-seitig kriegen NUR Favoriten-Grid-Zellen den Long-Press.

### 3.5 Räumung

`RecentEmojis.kt`, `RecentEmojiStore.kt`, `RecentEmojisTest`, `setRecentEmojis`, `recentGrid`,
der Recents-Zweig in `selectTabNow`, die Service-Felder/Ladestellen/Pushes — alles fliegt (das
M5-Muster: toter Code raus, kein Behalt-für-vielleicht). Die Chip-Zeile (D-664 §3.5) samt
`subgroupBlocks`-Konsum im Panel fliegt; `EmojiDataset.subgroupBlocks` selbst bleibt im Modell
(Daten bleiben im Asset — die Subgroup-Spalte ist Builder-Validierungsausgabe und könnte später
wiederverwendet werden; nur der Panel-Konsum endet. Ausnahme: falls die Runde den Parsen-Teil
verkleinern will, ist das ein eigenes Kriterium — bewusst nicht getan).

### 3.6 People-Ton-Modus

- Parser/Model: der Ton-Index entsteht beim Laden (runtime): Schlüssel = Sequenz ohne
  Ton-Modifier UND ohne FE0F, Wert = die 5 Ton-Einträge (die 17 FE0F-Besonderheiten
  mit-abgedeckt: die Basis-Zelle zeigt die FE0F-Basis (🖐️), Ton-Formen sind die FE0F-loosen
  RGI-Einträge (🖐🏻...) — verifizierte Datei-Wirklichkeit).
- Grid: PEOPLE_BODY zeigt die 419 Basen; Ton gewählt (Index 1..5) -> Zelltexte zeigen die
  tonierte Variante, Ton 0 (Standard) -> die Basis. Nur Texte tauschen (`retoneVisibleGrid`) —
  Zellenzahl/Reihenfolge unverändert, Scrollposition bleibt per Konstruktion. `commitEmoji`
  committet die ANGEZEIGTE Variante.
- Ton-Chips: ✋ + die fünf Ton-Hand-Glyphen, selektierter Chip geframt (das D-664-Chip-Aussehen,
  jetzt mit klarer Semantik: die Reihe SIND Farbe-Umschalter). Nur im PEOPLE_BODY-Tab sichtbar.
- Favoriten/Suche unverändert betroffen: Favoriten committen zählen die angezeigte Variante;
  die Suche zeigt alles (decision 7).

## 4. Deliberately unchanged

- Der Datensatz (Unicode-Reihenfolge, 3-Spalten-Schema, Builder), die Suche (D-317/D-318
  komplett), die Panel-Einstiegspunkte (D-507/D-555/R-01), GRID_COLUMNS, Panel-Gesamthöhe
  (44 + 30 Ton-Zeile + 186 = 260), die 9 Kategorien samt Icons außer PEOPLE_BODY (👋), D-644
  Skins, keine Einstellungen, kein C++.

## 5. Tests

1. `FavoriteEmojisTest` V2: recordUse (Zähler, Eintritt unsichtbar@1, Kappe 64), visible
   (Schwelle 2, Ranking-Reihenfolge, Halbwertszeit-Rangierung: der neu oft Benutzte überholt),
   sweep mit Floor (60-Tage-Grenze; stoppt bei n verbleibenden — die Top-n verfallen nie,
   auch wenn alle n selbst verfallen sind), seedEntries (6 Emojis, Zähler, Reihenfolge), leere
   Liste -> Seed beim Laden (Store-seitig gepinnt).
2. `FavoriteEmojiStoreRoboTest` V2: neues Format round-trip, Ton-Key, korrupt -> leer, leer ->
   Seed.
3. `EmojiPanelViewRoboTest`: Favoriten-Tab beim showFavoritesTab selektiert; ausgewählter Tab
   geframt, vorheriger ent-gerahmt; People-Tab zeigt 419 Basen (Fixtur-Dataset), Ton-Tap tauscht
   Zelltexte bei konstanter Länge/Reihenfolge; Ton-Zeile nur im People-Tab; Long-Press im
   Favoriten-Grid armiert den Chip-Fluss, Kategorie-Zellen haben keinen; Tab-Icon 👋.
4. Chip/Lösch-Fluss: das Kind (FAVORITE_DELETE, rein) + Service-Glue ohne Harness
   (Hauskonvention) — die Verwerfungs-Pfade über die bestehenden Takeover-Pins.
5. `UiLocaleConsistencyTest` (1 neuer String × 32), volle Suite, `:app:assembleRelease`, APK
   -Glance.

## 6. Implementation checklist (files)

1. `emoji/FavoriteEmojis.kt` (V2-Umbau), `emoji/FavoriteEmojiStore.kt` (Format+Migration+Ton-Key),
   `emoji/FavoriteEmojisTest`, `FavoriteEmojiStoreRoboTest` (neu).
2. `emoji/EmojiPanelView.kt`: Recents-Chip/Tab/Grid raus, Favoriten-Tab + Selected-Frames,
   Ton-Zeile + Ton-Index-Swap, Long-Press nur Favoriten.
3. `emoji/EmojiDatasetParser/EmojiDataset` unverändert (Ton-Index im Panel aus `byCategory`
   gebaut — kein Schema-Änderung).
4. `emoji/RecentEmojis.kt`, `RecentEmojiStore.kt`, `RecentEmojisTest` gelöscht.
5. `AdaptKeyService.kt`: commitEmoji-Dreiklang -> Favoriten-V2, showFavoritesTab-Call,
   Lösch-Chip-Fluss (armieren/tap/verwerfen), Recents-Reste raus.
6. `SuggestionController`/`SuggestionBarView`: FAVORITE_DELETE-Kind (Feature-Tip-Form).
7. Strings: `d666_favorite_confirm_delete` × 32 (Script, CRLF-erhaltend).
8. Docs: spec L-03-Addenda (D-664-Revision + D-665-Revision), Topics D-666-Zeile, Progress-Ledger,
   History §701, Plans-header; Bump 1.5.53 (738) als eigener Commit vor dem finalen Build.
9. Commits: (a) Favoriten-V2 + Store + Tests, (b) Panel-Tab/Ton/Chips + Tests, (c) Recents-
   Räumung + Lösch-Fluss + Strings, (d) Docs, (e) Bump — je grüne Suite vor dem nächsten.

## 7. Device checklist (user)

1. Panel öffnet auf Favoriten mit den sechs Vorbelegungen (👍 😉 😀 😂 ❤️ 🙏); Tab klar gerahmt.
2. Favoriten: nach Benutzung sortiert; ein Einmal-Exot erscheint nicht auf Platz 1; nach zwei
   Einsätzen ist er drin und rückt mit weiterer Nutzung auf.
3. Verfall: nach 60 Tagen Nichtnutzung fliegen Einträge raus — aber nie die aktuellen Top-6
   (die Floor-Regel hält die Liste bei mindestens 6, außer du löschst selbst).
4. Long-Press im Favoriten-Grid: Leisten-Chip "Löschen bestätigen" (mit dem Emoji), Tap entfernt
   (auch unter die 6 hinein — dein eigenes Löschen), sonstige Bedienung verwirft den Chip. Kein
   Long-Press-Effekt in den Kategorien.
5. People-Tab: 419 Einträge, jedes Emoji einmal; Ton-Zeile klar als Umschalter (Hands-Glyphen),
   Wechsel färbt die Zellen um OHNE Scroll-Sprung; der Ton überlebt Tab-Wechsel und Neustart;
   Commit schickt die angezeigte Farbe.
6. Suche wie bisher (alle Varianten); keine Uhr mehr; 🌟 ist die eine Liste.

## 8. Nachbesserungs-Runde (2026-12-20, Geräte-Feedback zur Umsetzung)

Der Nutzer hat die Umsetzung am Gerät geprüft — "es ist schon viel Gutes gelandet" — und fünf
Punkte benachbart. Derselbe unveröffentlichte 1.5.53-Slot (D-618/D-657-Präzedenz), kein neuer
Bump; die §7-Geräteläufe umfassen danach die Punkte unten.

1. **Die Unterkategorien-Schalter fliegen komplett** (Nutzer: "Es reicht vollkommen die eine
   Seite pro Kategorie"). Der Umstand, dass jede Kategorie eine "Hauptseite" plus
   Untermengen-Umschaltung zeigt, ist der D-664-Subgroup-Chips-Mechanismus, den §3.5 des
   Reorg-Plans eigentlich ersetzen sollte — er ist in der Umsetzung als Kategorie-Gruppierung
   erhalten geblieben. Fix: die Block-Chips aus ALLEN Tabs entfernen; jede Kategorie zeigt
   ausschließlich ihre volle Liste. Die einzige zweite Zeile, die bleibt, ist die
   PEOPLE_BODY-Ton-Zeile (sie schaltet die ANZEIGEFARBE, nicht die Liste — kein Listen-Slice
   mehr).
2. **Ton-Zeile optisch abgrenzen (Variante A, im Question-Tool gewählt)**: die Zeile bekommt
   einen durchgehenden Eigen-Hintergrund aus der Skin (`modifierKeyBackground` — die Farbe der
   Tastatur-Schaltflächen-Tasten, semantisch "Steuerleiste"), und die inaktiven Ton-Glyphen
   werden gedimmt (`keyHint`-Textfarbe statt `emojiTabText`); der gewählte Ton bleibt geframt
   (`framedTabBackground`, unverändert). Hell = aktiv, dunkel = umschaltbar, der
   Hintergrund-Kontrast grenzt die Zeile vom Grid ab — keine Deko-Linie nötig. `applySkin`
   aktualisiert beides (bestehender Update-Pfad).
3. **Favoriten-Tint nur außerhalb der Favoriten-Seite**: das Favoriten-Grid zeigt keine
   Zell-Tints mehr (alles dort ist Favorit — die Markierung ist dort Informations-Rauschen);
   der Tint bleibt das "ist favorisiert"-Signal in den Kategorie-Grids. Fill-Stelle: der
   Tint-Zweig bindet je Grid-Kontext.
4. **Die Suche wird ein schlichter Tab** (Nutzer: "Hier brauchen wir keine extra Formatierung
   des Suchen-Buttons. Das verwirrt nur, weil daneben die ausgewählte Kategorie genau so
   aussieht."): der dauerhafte D-318-Rahmen des Such-Buttons fliegt; der Ausgewählt-Rahmen ist
   das einzige Auszeichnungssignal in der Tab-Leiste. Das kehrt D-318 Teil 1 bewusst um (die
   damalige Begründung — "liest als Button statt als Tab" — ist von der neuen
   Selected-Frame-Welt aufgefressen worden; die D-451-Präzedenz der legitimen Umkehrung, im
   History-Nachtrag dokumentieren). Die Suche selbst (D-317/D-318's Flow) bleibt unverändert.
5. **SYMBOLS-Tab-Icon ⭐ -> ✅** (im Question-Tool gewählt; Alternativen ♻️/⚠️ verworfen): 🌟
   (Favoriten-Tab) und ⭐ kollidieren optisch fast identisch, und 🌟 liegt laut Unicode sogar in
   der Smileys-Gruppe — der Stern taucht im SYMBOLS-Tab real nie auf. ✅ ist ein
   Symbol-Gruppen-Emoji (im Tab auffindbar) und nichts sonst trägt es. Nur der Icon-Wert in
   `EmojiCategory` ändert sich; die Bücher erzählen die Icon-Geschichte im §8-Nachtrag.

Tests: die Chip-Robo-Pins wandern auf "keine Unterkategorien-Zeile außer People-Ton" (je Tab
genau die volle Liste; People zeigt Ton-Zeile mit den sechs Hands-Glyphen und dem gedimmten
inaktiven Zustand), Tint-Pins auf "nicht im Favoriten-Grid, wohl in Kategorien", Tab-Leiste ohne
Such-Frame, ICON-Pin ✅. `EmojiCategoryTest`-Icon-Pin aktualisiert; keine Strings, keine
Einstellungen, keine Daten.

Commits: (a) Code + Tests, (b) Docs (dieser Abschnitt reitet den Plan; History-Anhang §701-+
Spec-Revisionszeile im selben Docs-Commit). Geräteläufe: die fünf Punkte oben am Gerät (Tabs
ohne zweite Zeile, Ton-Zeile als Steuerleiste lesbar, Favoriten-Seite ohne Tints, Suche
schlicht, SYMBOLS-Tab ✅).
