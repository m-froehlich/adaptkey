# AdaptKey — Plan: Feature-Tips (Erstnutzung-Hinweise in der Chip-Leiste)

**Status: ABGESCHLOSSEN — Umsetzung + Geräteabnahme abgeschlossen (2026-12-04): Code + Unit-Tests
grün (2.126 je Variante), 1.4.25/versionCode 661 als Abschluss-Bump (006cbeb3), Device-Glance-APK
vom Nutzer auf dem Gerät bestätigt („Funktioniert perfekt. Können wir abhaken."); Plan nach done/
verschoben, History §626. Die vier Kern-Calls (§4, alle vom 2026-11-18, je der eigene Vorschlag):
Trigger = alle vier stillen Korrektur-Pfade, Anzeige = Takeover, Auto-Ausblenden = nach 2
Wort-Commits, Chip-Text = mit echtem Beispiel. Die zwei Neben-Punkte (Backup-Ausschluss,
violette Chip-Farbe) stehen auf den empfohlenen Werten und wurden nicht widersprochen.**

Origin: Nutzer-Anfrage (2026-11-18) — neuen Benutzern die automatisch wirkenden Features zeigen,
angefangen mit der Auto-Korrektur: bei der **ersten ausgelösten, noch nicht gemeldeten**
Auto-Korrektur erscheint eine prominente, schön gestylte Meldung in der Chip-Leiste. Sie darf den
Tipp-Fluss **nie** unterbrechen („sonst schlachtet man mich und die App wird herabgewertet"), ist per
Tipp weggeklickt und verschwindet spätestens nach dem nächsten oder übernächsten Wort von selbst.
Das Prinzip soll generisch gebaut werden und später auf weitere automatisch wirkende Features
ausweitbar sein. Auf der „Was AdaptKey alles Kann"-Seite gibt es einen dezenten Button, der alle
Meldungen zurücksetzt, sodass sie bei der nächsten Auslösung wieder kommen.

---

## 0. Kurzfassung des Vorschlags

- **Ein generischer, reiner Zustandsautomat** (`FeatureTips`, Paket `onboarding`, Android-frei,
  JVM-testbar — baugleich zum Muster von `BlacklistConfirmation`) hält **höchstens einen** aktiven
  Tip: `arm(...)`, `onTap()`, `onWordCommitted()`, `reset()`.
- **Trigger** (D-559): jeder stille Korrektur-Eingriff am Commit — Wort-Ersetzung
  (Wörterbuch/Umlaut-Restaurierung/Rohkoordinaten), A-05 Split, A-06 Merge, D-391 Fusion. **Kein**
  Trigger bei reiner §6-Großschreibung (das ist ein anderes Feature) und kein Trigger bei Chip-Taps
  (das ist eine Nutzeraktion, keine Automatik).
- **Anzeige** (D-562): ein neuer Chip-Typ `FEATURE_TIP` wird in `showSuggestions()` — der ordentlichen
  Render-Pipeline, **nach** deren bestehenden Cursor-Control-/Glide-Gates — **anstatt** der ordentlichen
  Items injiziert. Jeder normale Refresh (jeder Tastendruck) injiziert ihn erneut, bis er erledigt ist.
  Dedicated Takeovers (Blacklist-Bestätigung, Clipboard-Credentials, Emoji-Suche, Cursor-Control,
  Glide) behalten natürlich Vorrang, weil sie ihn entweder gar nicht erst erreichen (Gates) oder am
  Choke-Punkt `setSuggestionBarItems()` ersetzen (Blacklist).
- **Lebensdauer** (D-563): Tipp auf den Chip = sofort weg. Sonst verschwindet er nach dem **zweiten**
  Wort-Commit nach dem Erscheinen (Nutzer-Call #3, entschieden). Feldwechsel/Keyboard-Hide beendet ihn
  zusätzlich.
- **Persistenz** (D-561): pro Feature ein Boolean im Default-SharedPreferences
  (`feature_tip_shown_<id>`, Präzedenz: `k01_calibration_offered`), geschrieben **beim ersten
  Anzeigen**, nicht beim Verschwinden. **Explizit vom Backup-Export ausgeschlossen** (neues Gerät
  soll die Tips neu zeigen dürfen — gleiche Begründung wie D-304/D-389).
- **Reset** (D-565): dezenter Link-Button unten auf der Feature-Übersichtsseite
  (Präzedenz: der farbige „Learn more"-Span, D-192), mit Bestätigungs-Dialog und Toast
  (Präzedenz: `onboarding_replay` in `SettingsActivity`).
- **Styling** (D-564): eigenes Farb-Paar `suggestion_feature_tip_text` (hell/dunkel), fett, ✨-Präfix,
  abgesetzter Pill-Hintergrund — eine eigene Semantik-Farbe, keine Wiederverwendung der vorhandenen
  (blau=„so getippt lassen", grün=„gelernt", orange=„läuft", rot=„Blacklist"/Warnung).

Aufwand: **realistisch 3–4 Sessions** (§7).

---

## 1. Motivation

AdaptKey wirkt zum großen Teil lautlos: Auto-Korrektur, Umlaut-Restaurierung, Split/Merge/Fusion,
Glide, automatische Sprachwechsel (D-130) — wer nicht weiß, dass die App das kann, merkt nur „da
passt wasmagic hin und her" oder schätzt den Wert falsch ein. Der erste konkrete Moment, in dem ein
Feature dem Nutzer **geholfen hat** („helo" wurde still zu „hello"), ist der lehrreichste: genau dort
eine kurzlebige, prominente, aber nie blockierende Meldung zeigen. Ein Modal, ein Toast mitten im
Satz oder ein Bar-Takeover ohne Ende wäre Fluss-Unterbrechung und schadet mehr als es nutzt — daher
die drei harten Randbedingungen aus der Anfrage:

1. Der Tipp-Fluss läuft immer weiter (kein Modal, keine Eingabe-Sperre, Auto-Korrektur selbst bleibt
   vollständig aktiv, inklusive S-06-Verbatim-Chip und A-07-Rückgängig).
2. Die Meldung ist **prominent**, aber einmalig und kurzlebig — sie nervt nie wieder (Persistenz-Flag).
3. Sie ist steuerbar: Reset-Button auf der Feature-Übersichtsseite, nicht im Hauptmenü.

## 2. Verified current state (Symbole statt Zeilennummern — vor dem Anfassen re-lokalisieren)

- **Chip-Leiste**: `SuggestionBarView` (app/src/main/kotlin/de/froehlichmedia/adaptkey/suggestion/
  SuggestionBarView.kt) rendert `SuggestionController.DisplayItem`-Listen als plain `TextView`-Chips;
  das Styling pro `Kind` (Farbe, bold/italic) passiert in `chipFor()`. Höhe fix 44dp, horizontal
  scrollbar, Bar bleibt nach D-50 immer sichtbar. Canvas-Overlays (G-04-Zonen, §56-Fly) zeigen, dass
  auch gezeichneter Zusatz-Content etabliert ist.
- **Der Choke-Punkt**: `AdaptKeyService.setSuggestionBarItems()` (D-267) ist die **einzige** Stelle, an
  der Bar-Inhalte die View erreichen; D-488 ersetzt dort bei pendentem Blacklist-Confirm den gesamten
  Inhalt („full takeover"), D-529 dedupliziert identische Konsekutiv-Pushes. Button-Sichtbarkeiten
  (Clear-Clipboard/Peek) syncen dort mit.
- **Ordentliche Pipeline**: `AdaptKeyService.showSuggestions()` ist der Render-Punkt aller ordentlichen
  Inhalte; sie hat bereits die Takeover-Gates `cursorControlSessionActive` (D-401) und
  `glideSessionActive` (D-516/G-09) — beide dedizierten Takeover pushen direkt via
  `setSuggestionBarItems()`, nicht durch `showSuggestions()`.
- **Autocorrect-Commit-Pfade** in `AdaptKeyService.finalizeAndCommit()`:
  - Wort-Ersetzung: `val corrected = diacriticWord ?: autocorrected ?: rawCorrected ?: typed`;
    `corrected != typed` heißt „stille Ersetzung durch Korrekturkette". Achtung: das spätere
    `finalWord != typed` (D-88-Zweig, dort läuft `notifySuggestionAccepted()`) feuert **auch** bei
    reiner §6-Kapitalisierung — für den Trigger ungeeignet, siehe D-559.
  - `applySplit(...)` (A-05, mit D-473/D-504-Konfidenztor), `applyMerge(...)` (A-06),
    `applyFusion(...)` (D-391) — eigene Early-Return-Pfade derselben Funktion.
  - Chip-Taps (`onSuggestionClicked`) sind Nutzeraktionen, keine Automatik.
- **State-Machine-Präzedenz**: `suggestion/BlacklistConfirmation.kt` — reine, Android-freie Maschine
  mit `pending`, Tap/Reject/„Ignorieren = zwei Commits Yield" (`commitsSinceArmed`), Ergebnissen als
  Enum + Result-Objekt; JVM-getestet in `BlacklistConfirmationTest`. Genau dieses Muster passt auf den
  Tip: einmalig sichtbar, Commit-Yield als natürliches Ende, Service rendert und persistiert.
- **One-Time-Flag-Präzedenz**: `SettingsStore.KEY_CALIBRATION_OFFERED` (`k01_calibration_offered`,
  D-304) — kein `settings_preferences.xml`-Row, trotzdem im Default-Prefs-File, **explizit von
  `SettingsStore.exportableSettings()` ausgeschlossen**, mit der Begründung „ein restauriertes Gerät
  soll X selbst neu ableiten". Gleiches Shape: `SettingsStore.KEY_LEARNED_WORD_EXPIRY_LAST_SWEEP`
  (D-389). Wichtig: `exportableSettings()` fällt für *unbekannte* Keys per Default auf „exportieren" —
  ein neuer Flag-Key muss also namentlich auf die Ausschlussliste, sonst reist er doch im Backup.
- **Reset-Präzedenz**: der `onboarding_replay`-Preference-Handler in
  `settings/SettingsActivity.kt` setzt `OnboardingStore.setCompleted(context, false)` und zeigt einen
  Toast (`onboarding_replay_done`). Auf der Übersichtsseite selbst gibt es noch keinen Button — die
  Seite (`settings/FeatureOverviewActivity.kt`, Layout `app/src/main/res/layout/
  activity_feature_overview.xml`) baut die Einträge aus `settings/FeatureCatalog.kt` plus D-518-Fußnote
  und ist damit der vom Nutzer benannte Ort für den Reset.
- **Link-Farb-Präzedenz**: D-192 spannt `R.color.link_text` über einen Summary-Text, um „dezent, aber
  als klickbar lesbar" zu markieren — genau die gewünschte Zurückhaltung für den Reset-Button.
- **Farb-Semantik der Leiste** (values/colors.xml + values-night/colors.xml): verbatim=blau,
  learned/confirm=grün, search-query=grau, loading=orange, blacklist=rot. Violett/„Entdeckung" ist
  frei. Jede neue Farbe braucht die Dark-Variante gleich mit.
- **Übersetzungen**: 32 Locales; `UiLocaleConsistencyTest` erzwingt exakte Namens- und
  Platzhalter-Parität mit `values/strings.xml` (und `res/xml/locales_config.xml`). Skript-Präzedenz
  für neue Strings in allen Locales: `scratchpad/d516_strings.py` (und d531/d518/d515 davor).
- **Nummern**: höchste vergebene Decision-Nummer im Quelltext ist **D-558**; dieser Plan belegt
  D-559 ff. (Urenummerierung 2026-11-21: die ursprünglichen Platzhalter D-546–D-553 kollidierten mit den
  inzwischen vergebenen Nummern D-546–D-548 (jetzt-Stack) und D-554–D-558; die verbindliche Nummernliste
  ist `doc/books/AdaptKey-Topics.md`). Ein G-Kürzel (Gestures) ist nicht nötig — kein Gesture-Feature.

## 3. Entwurf

### D-559 Was zählt als „Auto-Korrektur" (Trigger-Definition)

**Entscheidung (§4 Call 1): alle vier Pfad-Klassen der stillen Korrektur-Eingriffe, keine
Kapitalisierung, keine Chip-Taps.**

| Pfad | Ort | Beispiel |
|---|---|---|
| Wörterbuch-Korrektur | `finalizeAndCommit`, `corrected != typed` | „aks" → „als" |
| Umlaut-Restaurierung | derselbe Ausdruck (`diacriticWord`) | „uber" → „über" |
| Rohkoordinaten-Korrektur | derselbe Ausdruck (`rawCorrected`, D-39) | Tap-Nähe-reparatur |
| A-05 Split | `applySplit`-Zweig | „Schwimmtasche" → „Schwimm Tasche" |
| A-06 Merge | `applyMerge`-Zweig | „ge hen" → „gehen" |
| D-391 Fusion | `applyFusion`-Zweig | „lauf ich" → „laufich"? → ein Wort |

Begründung: für den Nutzer ist all das **ein** Erlebnis — „die App hat still verbessert, was ich
getippt habe". Der Tip-Text („Auto-Korrektur") deckt es alle ab. **Nicht** getriggert wird bei:

- reiner §6-Kapitalisierung (`corrected == typed`, nur `finalWord != typed` über Kapitalisierung):
  das ist ein anderes Feature (C-28/D-500 „Auto-Großschreibung") mit eigenem zukünftigen Tip; der
  Text „Auto-Korrektur" wäre hier schlicht falsch, und Satz-Anfang-Großschreibung feuert ohnehin bei
  fast jedem ersten Wort — der Tip würde sofort und zu oft wirken.
- Suggestion-Chip-Taps und Glide-Commits: beides Nutzeraktionen bzw. eigene Features (Glide bekommt
  später seinen eigenen Tip, §8).

Implementierung: ein kleiner Notifier `featureTips.onAutoCorrectionApplied(typed, committed)` wird an
den vier Zweigen aufgerufen (Ersetzungs-Zweig via `corrected != typed` **vor** der Kapitalisierung;
die drei `apply*`-Zweige direkt). Die Maschine entscheidet allein anhand des Persistenz-Flags, ob der
erste unvermeldete Trigger armiert oder verworfen wird — „die erste, die noch nicht gemeldet wurde",
explizit wie in der Anfrage.

### D-560 Der generische Mechanismus: `FeatureTips` + Katalog

Neue Datei `app/src/main/kotlin/de/froehlichmedia/adaptkey/onboarding/FeatureTips.kt`:

- `enum class FeatureTipId { AUTOCORRECT }` — der Katalog; §8 listet die Kandidaten für später.
  Jede Id bekommt später ihren eigenen Trigger-Ort und ihren eigenen String-Satz.
- Reine Klasse `FeatureTips` (kein Android-Import), Zustand:
  - `var active: ActiveTip?` — Id + bereits fertig gebauter Chip-Text (der Service baut den Text mit
    den echten Wörtern beim Arming; die Maschine kennt nur Strings, bleibt also auch locale-frei).
  - `arm(id, text)` → armiert nur, wenn `active == null` (die erste Meldung gewinnt, wie
    `BlacklistConfirmation.arm`); liefert dem Service zurück, ob **jetzt** der Persistenz-Flag zu
    schreiben ist (genau beim ersten Anzeigen — siehe D-561).
  - `onTap()` → `active = null` (Tipp = sofort weg, rein informativ, es wird nichts committed).
  - `onWordCommitted()` → zählt Commits; bei Erreichen des Budgets (D-563) `active = null`.
  - `onFieldFinished()` → `active = null` (kein Resume über Feldgrenzen — ruhig bleiben).
- Kein eigenes Threading: alles läuft im Service-Hauptthread wie `BlacklistConfirmation`.

### D-561 Persistenz: `FeatureTipStore`

Neue Datei `app/src/main/kotlin/de/froehlichmedia/adaptkey/onboarding/FeatureTipStore.kt`
(bewusst im `onboarding`-Paket: das ist „der App beibringen", wie `OnboardingStore`):

- `fun isShown(context, id): Boolean` / `fun markShown(context, id)` /
  `fun resetAll(context)` — Default-SharedPreferences (`PreferenceManager`), Keys
  `feature_tip_shown_<id-lowercase>` (z. B. `feature_tip_shown_autocorrect`).
- **Schreibzeitpunkt: beim Arming** (erstes Anzeigen), nicht beim Verschwinden. Ein Crash direkt nach
  dem Anzeigen kostet den Tip — verschmerzbar; die Alternative (Flag erst beim Ende schreiben) würde
  den Tip bei jedem Service-Neustart innerhalb des Budgets wieder einblenden und damit genau das
  „nerven", das verhindert werden soll.
- **Backup-Ausschluss**: die Keys namentlich in `SettingsStore.exportableSettings()`' Ausschlussliste
  aufnehmen (neue Konstante in `SettingsStore`, Kommentar nach D-304/D-389-Muster). Begründung: ein
  auf ein neues Gerät importiertes Profil soll die Tips dort neu zeigen — das ist gewolltes
  Re-Entdecken, kein Datenverlust (Neben-Call #5, stillschweigend bestätigt).
- Der Service liest den Flag **im Trigger-Moment** frisch (nicht beim Start cachen), damit der
  Reset-Button ohne Service-Neustart wirkt.

### D-562 Bar-Integration: Injektion in `showSuggestions()`, Vorrangsregeln

**Entscheidung (§4 Call 2): Injektion in der ordentlichen Pipeline, nicht am Choke-Punkt — Takeover-
Form.**

- In `showSuggestions()`, direkt hinter den bestehenden Gates
  (`cursorControlSessionActive`/`glideSessionActive`): wenn `featureTips.active != null`, wird
  `setSuggestionBarItems(listOf(tipChip))` mit dem **einen** Tip-Chip gerufen — Takeover-Form (nur die
  Meldung, keine ordentlichen Chips daneben), wie in der Anfrage skizziert („damit normale Chips wieder
  angezeigt werden" impliziert: solange die Meldung da ist, ist sie der Inhalt).
- Warum dort und nicht in `setSuggestionBarItems()`: am Choke-Punkt würde der Tip auch den direkten
  Pushes der dedizierten Takeovers (Clipboard-Chips, Credentials, Emoji-Suche, Cursor-Control-Hinweis,
  Glide-Kandidat) vorangestellt/überlagert — genau das will niemand. In `showSuggestions()` gelten die
  vorhandenen Gates unverändert; die dedizierten Pushes laufen an der Meldung vorbei (sie verdeckt sie
  solange, wie sie laufen), und sobald wieder ordentlicher Inhalt fällig ist, steht die Meldung wieder
  da — ohne eigene Verdrahtung pro Takeover.
- Vorrang-Kette ergibt sich damit kostenlos: **Blacklist-Confirm (D-488) > Tip** (der Choke-Punkt
  ersetzt den kompletten Push), **Cursor-Control / Glide > Tip** (Gates), **Clipboard/Credential/
  Emoji > Tip** (direkte Pushes während der Meldung verdrängen sie temporär; sie kommt danach
  zurück, solange ihr Budget läuft).
- **S-06-Schutz (wichtigster Fluss-Punkt)**: wird **während** der Meldung ein neues Wort mit pendentem
  Autocorrect komponiert, hat der Verbatim-Chip Vorrang vor dem Tip — sonst würde ausgerechnet die
  Meldung, die die Korrektur anpreist, dem Nutzer die „so getippt lassen"-Option wegnehmen. Also: solange
  die Leiste den `VERBATIM`-Eintrag zeigt (`SuggestionController.showsVerbatimChip`, exakt
  `displayed()`s eigene Bedingung), weicht der Tip für dieses Wort aus (kein Injizieren in diesem
  Refresh). D-618-Rand (im Progress-Eintrag D-618 explizit erwartet): mit dem Verbatim-Setting **aus**
  gibt es keinen Escape-Hatch zu schützen — der Nutzer hat „nicht fragen" gewählt, der gepinnte
  Replacement-Preview fließt wie gehabt unter jedem Takeover, und der Tip weicht **nicht** aus. Der Tip
  bleibt armiert (sein Budget tickt weiter); nur dieses eine Wort zeigt ordentlichen Inhalt. Damit ist
  S-06 in allen Fällen intakt und die Meldung verpasst nie etwas Wichtiges. A-07 (Backspace-Rückgängig)
  funktioniert während der Meldung unverändert weiter — der Tap-Fluss wird an keiner Stelle angetastet.
- Neuer `SuggestionController.Kind.FEATURE_TIP` (reiner Informations-Chip wie `LEARNED`/`LOADING`;
  built outside `update()/displayed()` — das etablierte „direct push"-Shape). `SuggestionController`
  selbst braucht sonst **keine** Änderung.

### D-563 Lebensdauer

- **Tipp auf den Chip** → sofort weg (`onTap()`; Routing: neuer Zweig in `onSuggestionClicked`, vor den
  commitenden Zweigen — dort gibt es bereits die rein-informativen Kinds als Präzedenz).
- **Commit-Yield**: jeder Wort-Commit zählt (`onWordCommitted()`); **Budget = 2 Commits** (§4 Call 3)
  nach dem Arming — sichtbar während des nächsten Worts und bis der übernächste commitet, dann weg
  („nach dem nächsten oder übernächsten Wort", exakt wie gefordert). Benannte Konstante im
  Service/Maschine (`FEATURE_TIP_COMMIT_BUDGET = 2`), bewusst so sichtbar wie
  `SuggestionBarView.FLY_*`/`LOADING_*` — das Ding ist Tuning-Material (Entscheidung: 2, §4 Call 3).
  Zählorte: die Commits aller Pfade — ordinary commit, `applySplit`, `applyMerge`, `applyFusion`,
  Chip-Tap-Commit, Glide-Commit. Jede Stelle ruft `featureTips.onWordCommitted()` (ein Einzeiler;
  es gibt keinen gemeinsamen Return-Punkt, die Funktion hat vier Early-Returns).
- **Feldwechsel / Keyboard-Hide** (`onFinishInput`): Tip beendet (`onFieldFinished()`), Flag bleibt
  gesetzt — keine Auferstehung im nächsten Feld.
- **A-07-Undo** (Nutzer macht die Korrektur direkt rückgängig): der Tip bleibt und läuft normal aus.
  Nicht übersteuern — die Meldung beschreibt die Fähigkeit, nicht diesen einen Fall; wer korrigiert
  zurücknimmt, hat sie trotzdem gesehen.

### D-564 Chip-Design

- Eigene Farb-Paare neu in `values/colors.xml` + `values-night/colors.xml`:
  `suggestion_feature_tip_text` (Hell-Theme: kräftiges Violett, Richtwert `#7C4DFF`;
  Dark-Theme: aufgehelltes Violett, Richtwert `#C9A7FF`) und `suggestion_feature_tip_background`
  (angedeckte Pill, Richtwerte `#E8DDFF` / `#3A2F55`) — eigene Semantik „Entdeckung/Hinweis", keine
  Wiederverwendung einer belegten Farbe (blau=Verbatim, grün=Gelernt/Confirm, orange=Läuft,
  rot=Blacklist; die KDoc-Konvention der Farb-Kommentare fortführen).
- Rendering in `SuggestionBarView.chipFor()` für `Kind.FEATURE_TIP`: **fett**, 16sp (wie normale
  Chips — größer wirkt schnell laut), Text mit ✨-Präfix (im String-Format, damit Locales ihn
  behandel­n können), Pill-`GradientDrawable` mit Ecken-Radius wie
  `clearClipboardButtonView`-Präzedenz, Padding wie Chips. Kein Ellipsize: Text-Format kurz halten
  (D-566), die Leiste scrollt notfalls.
- Kein Ein-/Ausblend-Animation-Aufwand in R1: die Leiste baut bei jedem Refresh neu; der Tip steht
  schlicht da und ist später weg. (Falls das erste Gerätetest-Feedback „zu abrupt" sagt, ist ein
  sanftes Alpha-Fade ein lokaler Zusatz in `setItems()`.)

### D-565 Reset-Button auf der „Was AdaptKey alles Kann"-Seite

- In `FeatureOverviewActivity`, unterhalb der D-518-Fußnote: ein `TextView`-Link im Stil der
  D-192-Präzedenz (`R.color.link_text`, 14sp) — dezent, aber als klickbar lesbar. Kein Eintrag im
  Hauptmenü, keine Preference-Row.
- Tap → `AlertDialog` (Titel/Meldung/Bestätigen/Abbrechen — Texte erklären: „die Hinweise erscheinen
  bei der nächsten Auslösung der jeweiligen Features wieder") → bei Bestätigen
  `FeatureTipStore.resetAll(context)` → Toast-Bestätigung (Präzedenz: `onboarding_replay_done`).
- Wirkung ist sofort (Service liest D-561-Flags frisch im Trigger-Moment): die nächste
  Auto-Korrektur zeigt die Meldung wieder — exakt das geforderte Verhalten für Vorführungen.

### D-566 Strings (32 Locales)

Neu (Namen nach D-Konvention, englisch als Referenz in `values/strings.xml`, Übersetzungs-Skript nach
`scratchpad/d516_strings.py`-Präzedenz, Validierung über `UiLocaleConsistencyTest`):

1. `d559_tip_autocorrect_chip` — Format mit 2 Platzhaltern (getippt, korrigiert), deutsch z. B.:
   „✨ Auto-Korrektur: „%1$s" → „%2$s"". Kurz halten — die Anfrage-Priorität ist Lesbarkeit in der
   schmalen Leiste; ausführlich steht das Feature längst auf der Übersichtsseite.
2. `d559_reset_link` — „Feature-Hinweise zurücksetzen".
3. `d559_reset_dialog_title`, `d559_reset_dialog_message`, `d559_reset_dialog_confirm`.
   (Abbrechen: vorhandene generische Cancel-Resource wiederverwenden, falls eine existiert — vor der
   Anlage prüfen, sonst vierter String.)
4. `d559_reset_done` — Toast.

## 4. Nutzer-Calls (entschieden, 2026-11-18)

Alle vier Kern-Calls vom Nutzer beantwortet — jeweils der eigene Vorschlag wurde gewählt:

| # | Frage | **Entscheidung** |
|---|---|---|
| 1 | Sollen Split/Merge/Fusion den Auto-Korrektur-Tip auch auslösen, oder nur echte Wort-Ersetzungen? | **Alle vier Pfad-Klassen** (D-559) — ein Erlebnis für den Nutzer. |
| 2 | Takeover (nur die Meldung in der Leiste) oder gepinnter Chip **vor** den normalen Chips? | **Takeover** (D-562), mit dem S-06-Ausweichen. |
| 3 | Auto-Ausblenden nach dem ersten oder zweiten Wort-Commit? | **2 Commits** (D-563). |
| 4 | Tip-Text mit echtem Beispiel („✨ Auto-Korrektur: „aks" → „als"") oder generisch? | **Echtes Beispiel** (D-566) — konkret, sofort verständlich, beweist die Fähigkeit statt sie zu behaupten. |

Neben-Punkte ohne Widerspruch, umgesetzt wie empfohlen: **#5** Backup-Ausschluss = ja (D-561),
**#6** Chip-Farbe = Violett (D-564).

## 5. Umsetzungsschritte

1. **Maschine + Store** (`onboarding/FeatureTips.kt`, `onboarding/FeatureTipStore.kt`,
   `SettingsStore`-Ausschlussliste): reine Logik, D-560/D-561.
2. **Trigger-Verdrahtung** in `AdaptKeyService`: vier `onAutoCorrectionApplied`-Aufrufe (D-559),
   `onWordCommitted()` an allen Commit-Pfaden, `onFieldFinished()` in `onFinishInput`,
   Flag-Schreib-Callback beim Arming. Arming baut den Chip-Text (String-Resource + echte Wörter).
3. **Chip-Routing + Injektion**: `Kind.FEATURE_TIP`, `onSuggestionClicked`-Zweig (Tipp = `onTap()`
   + sofortige `showSuggestions()`-Wiederherstellung), Injektion in `showSuggestions()` hinter den
   Gates inkl. S-06-Ausweichen (D-562).
4. **Styling**: Farb-Paare hell/dunkel, `chipFor()`-Zweig mit Pill (D-564).
5. **Reset-UI**: Link-TextView + Dialog + Toast in `FeatureOverviewActivity` (D-565).
6. **Strings**: 32 Locales via Scratchpad-Skript, `UiLocaleConsistencyTest` grün (D-566).
7. **Gerätetest** (Nutzer-Eigentest, wie in `swipe-typing.md` R3 praktiziert): erster Real-Trigger,
   Lese-Dauer im Fluss, Reset + Re-Trigger, Dark Theme, enges QWERTZ-Layout, zweites Wort mit
   pendentem Autocorrect während der Meldung (S-06-Ausweichen).

Reihenfolge entspricht Abhängigkeiten; 1–3 sind der Kern („es funktioniert"), 4–6 die Politur.

## 6. Tests

- **Neu** `app/src/test/kotlin/de/froehlichmedia/adaptkey/onboarding/FeatureTipsTest.kt` (JVM):
  armiert nur einmal; zweiter Trigger bei gesetztem Zustand ist still; Tap beendet; Commit-Yield bei
  Budget=2 (und Grenzfall Budget=1); Feldwechsel beendet; `reset()` re-armiert den nächsten Trigger;
  Arming liefert „Flag jetzt schreiben" genau einmal.
- `UiLocaleConsistencyTest` läuft automatisch gegen die neuen Strings (Namens-/Platzhalter-Parität).
- `SuggestionController` bleibt unverändert → bestehende Tests unberührt. View-Styling bleibt — wie
  bisher in diesem Projekt — instrumentiert/Gerätetest, kein Robolectric-Neubau.

## 7. Budget

Realistisch **3–4 Sessions** gesamt: 1× Schritte 1–2 (Kern), 1× Schritt 3–4 (Leiste), 1× Schritt 5–6
(Reset + 32 Locales), 0,5–1× Schritt 7 (Geräterunde + Feintuning des Budgets/Texts). Das Risiko liegt
— wie bei jedem Gefühl-Feature dieses Projekts — in der Kalibrierung (Lesedauer vs. Nervfaktor),
nicht in der Technik; deshalb sind Budget/Text/Farbe als benannte Konstanten/Strings angelegt.

## 8. Ausblick: weitere automatische Features (nicht Teil dieser Runde)

Der Mechanismus ist generisch (`FeatureTipId` + je ein Trigger-Ort + je ein String-Satz). Kandidaten
in sinnvoller Reihenfolge des „WOW"-Effekts:

| Id | Trigger (Ort) | Erst-Moment |
|---|---|---|
| `GLIDE` | erster Glide-Commit (D-516/G-09-Freigabe-Pfad) | „Das war eine Wisch-Geste — AdaptKey hat das Wort erkannt." |
| `AUTO_SPLIT` | erster stiller Split (A-05) | „Aus einem Wort wurden zwei — der fehlende Leerschritt wurde erkannt." |
| `AUTO_MERGE` / `FUSION` | erster Merge/Fusion (A-06/D-391) | „Zwei Wörter wurden zu einem zusammengezogen." |
| `EMOJI_SEARCH` | erster Emoji-Such-Treffer (D-317) | „Tippe `:grin` — Emojis direkt aus der Leiste." |
| `CURSOR_CONTROL` | erste Cursor-Control-Geste (D-401) | „Space halten = Cursor steuern." |
| `LANGUAGE_PROMOTION` | erster D-130-Sprachwechsel aus dem Kontext | „AdaptKey hat die Sprache gewechselt, weil du Russisch tipptst." |
| `TIER3_PREDICTION` | erste LLM-Vorhersage (Tier 3) | „Das Mini-Sprachmodell hat das nächste Wort vorgeschlagen." |

Pro Tip gilt dieselbe Disziplin: einmalig, Commit-Yield, niemals flussunterbrechend, Reset über
denselben Button. Die Einzelauslösung je Feature (nicht „der erste Tip ever") ist im Store-Shape
(`feature_tip_shown_<id>`) schon angelegt.
