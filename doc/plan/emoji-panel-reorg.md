# AdaptKey — Plan: Emoji Panel Reorg (D-666)

**Status: PLAN ENTWURF (2026-12-20) — die §0-Calls sind in der Session gestellt, die Umsetzung
startet erst nach ihrer Beantwortung. Origin: das Geräte-Feedback des Nutzers zu D-664/D-665
(2026-12-20), wörtlich die Idealvorstellung in der Planungssitzung; er bat um Bewertung und Plan
vor dem Bauen ("Lass uns das erst nochmal planen, um nicht blind loszulegen").**

Fakten, vor dem Planen an der gebauten Datei verifiziert (`scratchpad/d666_facts.py`/
`d666_facts2.py`): das People-Grid beginnt korrekt mit 👋 (die "Smiley mit Haaren"-Beobachtung war
das Tab-Icon 🧑 als erster Chip der Chip-Zeile, nicht ein Grid-Eintrag — keine Umsortierung, das
Icon wechselt auf 👋); alle Hauttöne des Sets liegen in genau einer Kategorie (PEOPLE_BODY, auch
🤝); PEOPLE_BODY dedupliziert (Basen ohne Ton) = **419 Einträge** (von 2.430): 308 Basen mit
vollem Basis+5-Satz, 17 mit FE0F-Besonderheit (🖐/✌/☝/✍-Klasse: die RGI-Ton-Formen tragen kein
FE0F), 75 ohne Töne.

## 0. Offene Calls (in der Session gestellt, vor dem Bauen zu beantworten)

1. **Die Favoriten-Zahlen** (§3.2): Eintritt ab 2 Einsätzen, Ranking-Halbwertszeit 14 Tage,
   Entfernen nach 60 Tagen unberührt, Seed-Einträge verfall-immun aber löschbar. Empfehlung: so
   bauen (alle drei Werte sind einzelne benannte Konstanten, am Gerät justierbar).
2. **Bestehende D-665-Favoriten**: als Zähler-1-Einträge migrieren (Empfehlung — nichts
   verliert sich) oder verwerfen und frisch mit Seed starten.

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
4. **Favoriten V2** (§3.2/§3.3): nutzungszähler-basiert mit Verfall, nicht MRU; Seed 👍 😉 😀
   (gelbe Varianten) bei leerem/neuem Store.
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
data class FavoriteEntry(val emoji: String, val count: Int, val lastUsedDay: Long, val seed: Boolean)
```

- `recordUse(entries, emoji, day)`: Entry vorhanden -> count+1, Tag刷新; fehlend -> count 1
  (unsichtbar). Berechnet die gespeicherte Liste: nach gealtertem Score sortiert, Kappe 64.
- `visible(entries)`: nur count >= 2 (oder seed), in Ranking-Reihenfolge — genau die
  W-02-Präzedenz (Eintrittsschwelle 2, ein Einmal-Exot kommt nicht nach vorn).
- `rankingScore(count, idleDays) = count * 0.5^(idleDays / 14)` — Halbwertszeit als Konstante
  `HALF_LIFE_DAYS = 14` (die D-411/D-429-Familie; Ranking-only, der gespeicherte Zähler bleibt
  roh — das D-411-Muster "rescaling is ranking-only, the raw count is what the gates read").
- `sweep(entries, today)`: Non-Seed-Einträge mit idleDays > `EXPIRY_DAYS = 60` fliegen
  (D-389/D-607-Familie; ausgeführt beim Laden und in der Tages-Sweep-Rhythmik des Service —
  einfach beim Laden reicht pragmatisch, der Tag-Wert macht es idempotent).
- `seedEntries()`: 👍 😉 😀 (gelb), seed=true, count-Seed so, dass sie oben ranken, bis echte
  Nutzung sie überholt (konstanter Start-Zähler 8).
- Sortierung: Score absteigend, Gleichstand nach letzter Nutzung (Stabilität).
- Zwei Töne desselben Emojis sind zwei Einträge (eigenständige Sequenzen) — per Konstruktion.

### 3.3 Persistenz, Migration, Service

`FavoriteEmojiStore` V2: JSON-Array von Objekten `{e, c, t, s}`; das alte String-Array-Format
wird beim Laden erkannt (Call 2: Empfehlung — als count-1/today/non-seed importiert) und in der
neuen Form zurückgeschrieben. Der gewählte Hautton: eigener Key `"tone"` (0..5) in derselben
Prefs-Datei, gerätelokal, kein Backup (wie Favoriten). Service: `commitEmoji` ersetzt den
Recents-Dreiklang durch `FavoriteEmojis.recordUse` -> Store-Save -> View-Push; `setSurface(EMOJI)`
ruft `showFavoritesTab()`.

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
   sweep (60-Tage-Grenze, Seed-Immunität), seedEntries (Reihenfolge/Inhalt), Migration
   (Alt-Format -> Entries).
2. `FavoriteEmojiStoreRoboTest` V2: neues Format round-trip, Alt-Format-Import, Ton-Key,
   korrupt -> leer.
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

1. Panel öffnet auf Favoriten mit den drei Vorbelegungen; Tab klar gerahmt.
2. Favoriten: nach Benutzung sortiert; ein Einmal-Exot erscheint nicht auf Platz 1; nach zwei
   Einsätzen ist er drin und rückt mit weiterer Nutzung auf.
3. Long-Press im Favoriten-Grid: Leisten-Chip "Löschen bestätigen" (mit dem Emoji), Tap entfernt,
   sonstige Bedienung verwirft den Chip. Kein Long-Press-Effekt in den Kategorien.
4. People-Tab: 419 Einträge, jedes Emoji einmal; Ton-Zeile klar als Umschalter (Hands-Glyphen),
   Wechsel färbt die Zellen um OHNE Scroll-Sprung; der Ton überlebt Tab-Wechsel und Neustart;
   Commit schickt die angezeigte Farbe.
5. Suche wie bisher (alle Varianten); keine Uhr mehr; 🌟 ist die eine Liste.
