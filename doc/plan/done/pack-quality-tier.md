# AdaptKey — Plan: Sprachpaket-Basis-Hinweis (dynamisch, de-referenziert über Kern-Verfahren)

**Status: CLOSED (2026-11-28, device-confirmed) — die dynamische Basis-Hinweis-Kalibrierung ist
gelandet und vom Nutzer am Gerät bestätigt („Perfekt"): de-referenzierte Kern-Verfahren-Ableitung
aus dem Qualitäts-Ledger statt harter Score-Schwelle (zweiter Loop — der erste Entwurf mit der
12/13-Schwelle wurde verworfen), der dezente Zeilen-Hinweis in der Paketübersicht (dritter Loop)
und die Geräte-Nachjustierung §589 (`v3 · Q12 (Basis)` — die Einstufung gruppiert mit dem
Q-Wert). v1.3.34/634; die offenen Punkte §6 sind alle entschieden (§588/§589).**

Origin: Nutzer-Anfrage (2026-11-28). Ursprünglicher Wunsch: wer ein Sprachpaket frisch
installiert, soll benachrichtigt werden, wenn es nur Basis-Qualität hat — damit die Erwartungen
nicht zu hoch gesteckt sind und niemand überrascht ist, wenn Chips und Auto-Korrektur noch nicht
sauber laufen. Verifiziert: dieser Hinweis **existiert nicht** — D-506 ist ein statischer
Seiten-Text (`d506_pack_base_notice`, seit v1.2.92/588), D-596 ist der qualitätsblinde grüne
Blitz, der Erfolgs-Toast (`d280_imported`) sagt nichts zur Qualität. Erster Entwurf dieses Plans
(statische Stufe über einer Score-Schwelle) wurde vom Nutzer korrigiert: **kein harter Wert** —
die Meldung muss von der App **dynamisch neu kalibriert** werden. Wird eine sehr wichtige
Korrektur zuerst am deutschen Wörterbuch gelandet (Deutsch ist immer das erste), muss für jedes
andere Wörterbuch die Meldung kommen, **solange die Anpassung dort fehlt** — heute „locker 28 bis
30 Pakete". Genau das leistet das Ledger-Modell unten (§3.3: heute 30 von 31).

Identifier: D-600 ff. (D-600 = Core Measure Calibration (Basis Notice), D-601 = Fresh-Install
Base-Quality Notice, D-602 = Base-Notice Strings (32 Locales)). History ab §588.

---

## 0. Kurzfassung

- **Kern-Verfahren statt Schwelle (D-600):** das Ledger bekommt eine zeilenbezogene
  `core`-Markierung für die Maßnahme-Klassen, die das **Tippverhalten** definieren (falsche
  Korrekturen, stille Konfusables, blockierte Veto-Wörter, kaputte Zeilen, Alltagsregister …).
  Ein Pack steht „auf Basis" ⇔ es fehlt ihm mindestens eine core-Klasse, die die
  **deutsche Referenz** bereits gebucht hat. Kein Score-Schwellwert, keine einmalige Stufe: die
  Referenz wächst mit jeder de-Runde (automatisch mehr Meldungen), der Nachzug tilgt je Pack
  (automatisch weniger). Deutsch selbst kann per Konstruktion nie gemeldet werden.
- **App-Sicht (D-600):** `LanguagePackCatalog.Entry` bekommt `coreMissing: Set<String>` (die IDs
  der fehlenden de-core-Klassen), aus dem Ledger abgeleitet und von `quality_score.py --check`
  plus `PackQualityLedgerTest` gegen die TSV gepinnt — dieselbe Quell-Treue wie das
  `quality`-Feld. Hinweis ⇔ `coreMissing.isNotEmpty()`.
- **Frischinstallations-Hinweis (D-601):** im INSTALL-Zweig von `importPack` — nur bei echter
  Frischinstallation (`!alreadyInstalled`, D-502), nie bei Updates — wird der Erfolgs-Toast zum
  Basis-Hinweis, wenn `coreMissing` nicht leer ist (neuer String, `Toast.LENGTH_LONG`):
  Basis-Qualität, die neuesten Korrektur-Verbesserungen sind hier noch nicht vollständig,
  Paketdaten statt App als Fehlerquelle, Contribution-Guide-Pointer. Der grüne Blitz (D-596)
  bleibt unangetastet.
- **Strings (D-602):** der neue Hinweis-String + Überarbeitung des statischen D-506-Texts (der
  „nur das deutsche Paket ist handkuratiert" behauptet — veraltet und jetzt durch die dynamische
  Ableitung ersetzbar) in einem 32-Locale-Durchlauf (D-599/D-566-Präzedenz).

Aufwand: **realistisch 2–3 Sessions** (D-600 Ledger-Spalte + Ableitung + Pins; D-601 der Hook;
D-602 die 32 Dateien).

---

## 1. Motivation

### 1.1 Was heute passiert, wenn jemand ein Basis-Paket installiert

- Toast „Language installed." (`d280_imported`) — keine Qualitätsaussage.
- Grüner Leertasten-Blitz (D-596) — Bestätigung, qualitätsblind.
- Wer danach die Paket-Seite öffnet, sieht rechts `v<version> · Q<score>` (D-598) und oben den
  statischen D-506-Absatz, der pauschal „alles außer Deutsch ist Basis" behauptet — und mit
  jeder Fortschritts-Runde falscher wird.

Die ursprüngliche Intention („frisch Installierte sollen wissen, dass ihr Paket nur Basis ist")
ist **nie als solche gebaut worden**. Dieser Plan holt sie nach — mit der Datengrundlage, die
2026-10-29 (D-506) noch fehlte: das append-only Ledger aus der Archäologie-Runde
(`pack-quality-indicator.md`, D-597–D-599, gelandet in 1.3.31–1.3.33).

### 1.2 Warum kein harter Score-Wert (Nutzer-Call, zweiter Loop)

Eine Schwelle („Score ≤ 12 = Basis") misst, **wie viel** kuratiertes Investment ein Pack hat —
aber die Meldung soll etwas anderes ausdrücken: **welches Verhalten du erwarten darfst**. Zwei
Gründe, warum das nicht dasselbe ist:

1. **Verhalten ist klassenweise, nicht skalare:** der Unterschied zwischen de und fr besteht
   konkret aus benennbaren Verfahren (Einzelfixes gegen falsche Korrekturen, Konfusables-Audit
   gegen stille Fehlkorrekturen, Register-Floors gegen Alltagswörter). Ein Pack mit viel
   struktureller, aber wenig Verhaltensarbeit (pt: 210k Verbformen, null Korrektur-Kampagnen)
   wäre an einer Schwelle falsch „oben", obwohl Auto-Korrektur dort genauso rau bleibt.
2. **Die Erwartung wandert:** jede künftige sehr wichtige de-Korrektur (die M-Runden von
   `dictionary-quality-next-level.md` buchen zuerst in de) verschiebt, was „normal" ist. Eine
   Schwelle müsste ständig von Hand verschoben werden; eine Referenz-Beziehung verschiebt sich
   selbst.

---

## 2. Verified current state (Symbole statt Zeilennummern — vor dem Anfassen re-lokalisieren)

- **Installations-Trichter:** `LanguagePacksActivity.importPack()` ist der einzige
  Installationsweg (D-413). Der `VersionCheck.INSTALL`-Zweig ruft
  `LanguagePackInstaller.install()`, `InstalledLanguagesStore.add()`,
  `SpaceInstallFlashStore.markPending()` (D-596) und — nur bei `!alreadyInstalled` —
  `ActiveLanguageStore.save()` (D-502). Danach ein Toast, sonst `d280_imported`
  („Language installed."), `Toast.LENGTH_LONG`.
- **Ledger:** `dictionaries/quality_ledger.tsv` — eine Zeile je Maßnahme-Klasse (Q01–Q16, fixe
  Gewichte), eine Spalte je gepackter Sprache + gebündeltem `en`; Zellen nur `x` (angewendet)
  oder `-` (offen); append-only; `dictionaries/quality_score.py` rechnet Spaltensummen und
  prüft Struktur (`--check`); `PackQualityLedgerTest` pinnt die Summen gegen
  `LanguagePackCatalog.Entry.quality` (+ `BUNDLED_ENGLISH_QUALITY = 18`). Die Klasse-Doku lebt
  im Language Contribution Guide (`doc`-Spalte).
- **Buchungs-Stand der Verhaltens-Klassen heute (aus der TSV gelesen):** Q01 de/el/en · Q02
  de/en · Q07 **nur de** · Q09 de/en · Q10 **nur en** (de geplant, D-586) · Q11 **niemand**
  (D-584 geplant) · Q12 **niemand** (D-583/D-591 geplant) · Q14 de/en · Q08 nur en (de geplant,
  D-583). Struktur-/Layout-Klassen (nicht Verhalten): Q03/Q04/Q06 fast alle, Q05 el/en,
  Q13 26 Packs, Q15/Q16 nur pt.
- **Catalog:** `LanguagePackCatalog.Entry(language, downloadUrl, version, quality)`; Bump-
  Disziplin je Datenrunde: Ledger → `dictionaries/<code>/version.txt` → Catalog (Version UND
  Qualität) → gehosteter Push. Keine Archive-seitige Qualität, keine `installedQuality`-
  Persistenz (Indikator-Plan §3.7 — bleibt zurückgestellt, §4.2).
- **Statischer Text:** `d506_pack_base_notice` als kursiver TextView oben in
  `activity_language_packs.xml`, 32 Locale-Dateien, Wortlaut „nur das deutsche Paket ist heute
  handkuratiert".
- **Tests:** `PackQualityLedgerTest` (Ledger↔Catalog-Pins, `assumeTrue`-Muster),
  `LanguagePackInstallerTest`, `LanguagePackCatalogTest`.

---

## 3. Die Kern-Verfahren-Kalibrierung: Design (D-600)

### 3.1 Das Prinzip: Referenz statt Schwelle

**Basis-Hinweis für Sprache L ⇔ es gibt eine core-Klasse M mit `ledger[M][de] = x` und
`ledger[M][L] ≠ x`.**

- **de ist die Referenz** (Nutzer-Call: „das wird immer das erste sein"). de vergleicht sich mit
  sich selbst ⇒ **de kann nie gemeldet werden** — kein Sonderfall im Code, die Definition trägt
  es.
- **Dynamisches Wachstum:** landet eine neue wichtige Korrektur zuerst in de, wird sie als
  core-Klasse (oder Stufen-Zeile einer core-Klasse) gebucht ⇒ ab dem nächsten App-Release
  (Catalog-Bump) bekommen **alle** Packs ohne diese Buchung den Hinweis-Anteil — genau die
  geforderte Neukalibrierung, ohne dass irgendein Code oder Schwellwert angefasst wird.
- **Dynamisches Tilgen:** zieht eine Sprache die Verfahren nach (Guide-Verfahren der Klasse,
  D-592-Rollout), tilgt ihre `x`-Buchung ihren Hinweis einzeln. „Fehlt" heißt dabei bewusst
  *das Verfahren* (die Klasse), nicht der konkrete de-Inhalt: eine eigene Einzelfixes-Runde von
  fr tilgt Q07 für fr, auch wenn die de-Fixes (dur→dir, wer→der …) dort nie relevant waren.
- **Noch nicht aktive Klassen:** core-Klassen, die de selbst noch nicht gebucht hat (Q10 bis
  D-586, Q11 bis D-584, Q12 bis D-583), erzeugen noch keine Erwartung — die Referenz ist leer,
  niemand wird gemeldet; sobald de sie bucht, schalten sie sich automatisch scharf. Die
  Meldung sagt damit immer exakt „wie de heute", nie „wie de someday".

### 3.2 Ledger-Erweiterung: die `core`-Markierung

- **Neue Meta-Spalte `core`** hinter `weight` (vor `source`), Werte `y`/`-`: markiert, ob die
  Klasse zum Tippverhalten gehört und damit die Basis-Erwartung trägt. `quality_score.py`
  parst die zusätzliche Spalte (`--check` erzwingt `y`/`-`); die Ledger-Kopf-Kommentare
  dokumentieren die Regel.
- **Core-Empfehlung (Startmenge; final entscheidet die Runde, Begründung je Zeile in der
  Klassen-Doku):**

| ID | Klasse | Warum Verhalten (core) |
|----|----|----|
| Q01 | Rausch-/Artefakt-Sweeps | falsche/unerwollte Wörter verschwinden — direkte Fehlkorrektur-Quelle |
| Q02 | POS-/Homograph-Re-Tagging | falsche Wortart-Einordnung erzeugt falsche Korrektur-Entscheidungen |
| Q07 | Einzelfixes (fehlende Wörter, Frequenz-Kalibrierung) | die konkreten „das korrigiert falsch"-Fixes (dur→dir, wer→der, jetzt …) |
| Q09 | Markup-Sweep + Typeability + Gate-Denylist | kaputte/nicht tipbare Zeilen landen direkt im Tipp-Ergebnis |
| Q10 | Konfusables-Audit | stille Fehlautokorrekturen — die heimtückischste Erwartungsverletzung |
| Q11 | Bigramm-Hygiene/-Revision | Kontext-Chips (was NACH einem Wort kommt) |
| Q12 | Register-Floors | alltägliche Umgangswörter, die sonst falsch korrigiert/unterdrückt werden |
| Q14 | Veto-Blocker-Datenfix | Wörter, die die Autokorrektur blockieren (D-106-Familie) |

  Nicht-core (Struktur/Anzeige statt Verhalten, oder haben alle): Q03/Q04/Q06 (Pipeline-Grundlage,
  in fast jedem Pack ab Erst-Bau — sie definieren keine Erwartungsspreizung mehr), Q05
  (Nachtrags-Bare-Noun-Fixes, Kapitalisierung), Q13 (Hints = Layout-Popups), Q08 (Kontraktionen —
  grenzwertig, Verhalten; Empfehlung **doch core**, aktiv sobald D-583 in de landet), Q15/Q16
  (pt-spezifisch, können nie eine allgemeine Erwartung tragen).
- **Neues Zellzeichen `n` für „strukturell abgebildet" (Regel-Erweiterung):** der Ledger kennt
  heute den Fall „nichts anzuwenden, weil ab Erst-Bau erfüllt" (Q13/az, Q05/Pipeline-Packs) nur
  als stillschweigendes `-`. Sobald core-Klassen solche Fälle kriegen (eine künftige
  core-Klasse, die ein Pack strukturell schon erfüllt), braucht die Ableitung die
  Unterscheidung **offen** (`-`) vs. **erfüllt ohne Buchung** (`n`), sonst fake-t der Hinweis
  für immer. Regeln: `-` → `x` (Nachzug) und `-` → `n` (bewusste, in der Klassen-Doku
  dokumentierte Entscheidung) sind erlaubt; `n` → `x` ebenfalls (später doch angewendet);
  `x` → `n` nie (append-only bleibt intakt). Für die heutigen core-Kandidaten existiert der Fall
  nicht (alle sind nachziehbar) — die Erweiterung ist vorsorglich, im selben Zug wie die
  `core`-Spalte.

### 3.3 Startzustand (aus der aktuellen TSV durchgerechnet)

Aktive de-Referenz heute = {Q01, Q02, Q07, Q09, Q14} (Q08/Q10 en-only, Q11/Q12 niemand — sie
aktivieren sich mit den de-Runden D-583/D-584/D-586 automatisch):

| Sprache(n) | Fehlt (core, de-Referenz) | Hinweis heute |
|----|----|----|
| **de** | — | **nie** (Referenz) |
| **en** (gebündelt, nie installierbar) | Q07 | ja (formal; Toast existiert für en nicht — sein Zustand wird als Konstante gepinnt, §3.4) |
| **el** | Q02, Q07, Q09, Q14 | ja |
| **pt** | Q01, Q02, Q07, Q09, Q14 | ja (Q15/Q16 sind Struktur/Paradigmen, tilgen nicht) |
| **die 27 übrigen Packs** (az, bs, cs, da, es, et, fi, fr, hr, hu, id, it, lt, lv, ms, nb, nl, pl, ro, ru, sk, sr, sv, sw, tl, tr, uk, uz) | Q01, Q02, Q07, Q09, Q14 | ja |

⇒ **Heute alle 30 installierbaren Packs außer de** (plus en formal) — exakt die vom Nutzer
erwarteten „locker 28 bis 30". Die Menge schrumpft nur durch echte Nachzüge und wächst mit jeder
de-core-Buchung. Sobald D-583/D-584/D-586 in de landen, kommen Q08/Q10/Q11/Q12 in die
Referenz — die Meldungs-Botschaft wird automatisch strenger, ohne Code-Änderung.

### 3.4 App-Sicht: `coreMissing` im Catalog

- `LanguagePackCatalog.Entry` bekommt **`coreMissing: Set<String>`** — die IDs der fehlenden
  de-core-Klassen. Ableitung und Pflege wie das `quality`-Feld: `quality_score.py` berechnet
  sie (`--check` vergleicht Catalog↔TSV-Schnitt als Prozessregel), `PackQualityLedgerTest`
  pinnt je Entry `coreMissing` gegen die aus der TSV abgeleitete Menge (`assumeTrue`-Muster).
- **Ein Vektor statt nur ein Boolean**, damit die Meldung (und später die Paket-Seite, falls
  gewünscht) sagen kann, *was* fehlt — und damit Contributors die offenen Kern-Verfahren je
  Sprache ablesen können (das ist die Hinweis-Menge als Rollout-Tracker, feiner als der Score).
- **de-Pin:** `coreMissing` von de ist immer leer — ein Buchungsfehler, der de selbst meldbar
  machen würde, bricht den Test.
- **Implementation-Nebenbefund (§588):** die beiden Set-Konstanten müssen VOR `ENTRIES` im
  Companion deklariert werden — die Listen-Konstruktion liest den Default, und Companion-
  Eigenschaften initialisieren in Deklarationsreihenfolge (erster Build: NullPointer im clinit,
  von den Tests gefangen, durch den Move gefixt).
- **en-Pin:** `LanguagePackCatalog.BUNDLED_ENGLISH_CORE_MISSING = setOf("Q07")` (analog zu
  `BUNDLED_ENGLISH_QUALITY`, §587) — geführt für Symmetrie und Dokumentation, auch wenn en nie
  einen Toast zeigen kann.
- Warum nicht das Ledger-TSV als Asset in die APK und Laufzeit-Ableitung: der Catalog ist das
  etablierte kompilierte Hint (D-307/D-308-Muster), ein zweiter Datenpfad (Laufzeit-Parsing)
  brächte keine zusätzliche Dynamik (das Asset käme ebenso nur mit App-Releases) und wäre im
  Test-Verbund schwerer zu pinnen. Abgelehnt; das generierte Feld mit Quellen-Pin ist das
  gleiche Vertrauen bei weniger Mechanik.

### 3.5 Der dezente Zeilen-Hinweis (beschlossen, dritter Loop)

- **Beschlossen (Nutzer, 2026-11-28):** die Paketzeile selbst trägt den Hinweis — nicht nur der
  Toast nach der Installation. Das kurze lokalisierte Label (`d602_pack_base_label`) steht als
  **farbiger Suffix in der Verfügbarkeitsansicht**: `v56 · Q12 (Basis)` — ein TextView, dessen
  Verfügbarkeitstext die normale Farbe behält, während das eingeklammerte Wort die gedämpfte
  Bronze-Amber-Textfarbe (`pack_base_label`, light `#B26B00` / night `#E8B45A`) per
  `ForegroundColorSpan` bekommt. **Geräte-Call (§589):** die ursprüngliche Platzierung zwischen
  den beiden Spalten las „Basis v3 · Q12" lesen — die Einstufung gruppiert besser mit dem
  Q-Wert, den sie erklärt. Bewusst NUR Textfarbe, keine Vollfläche: die Amber-Vollfläche bleibt
  das „Update pending"-Signal aus `space-update-marker.md` (D-594). Sichtbar genau dann, wenn
  `coreMissing` nicht leer ist — datengetrieben, mit en über `BUNDLED_ENGLISH_CORE_MISSING` auch
  in der built-in-Zeile, nie für de.

Bewusst nicht (D-600): kein Score-Schwellwert, kein `QualityTier`-Enum, kein
`BASE_QUALITY_MAX_SCORE` (der erste Plan-Entwurf — gestrichen durch den Nutzer-Call).

---

## 4. Der Frischinstallations-Hinweis (D-601)

### 4.1 Hook und Geltungsbereich

- Hook: der `VersionCheck.INSTALL`-Zweig von `importPack()`, **nur bei `!alreadyInstalled`** —
  exakt der D-502-Begriff von „frisch installiert".
- **Updates benachrichtigen nie** (das Installieren eines Updates, das ein Kern-Verfahren
  bringt, tilgt ja gerade — nach dem Install ist der Zustand besser, nicht schlechter). Eine
  positive „dein Pack hat aufgeholt"-Nachricht ist bewusst Nicht-Ziel.
- Die Hinweis-Entscheidung liest **`entry.coreMissing`** — kein Archiv-Format-Thema, keine
  dritte `version.txt`-Zeile (der erste Entwurf hatte sie vorgesehen; unter dem Referenz-Modell
  ist der Zustand eine Beziehung zum de-Stand, keine pack-eigene Eigenschaft, und kann in einem
  Archiv gar nicht richtig eingefroren werden — der Catalog-Vektor ist die einzige richtige
  Quelle). Das vereinfacht D-601 erheblich: kein Parser-Umbau in `LanguagePackInstaller`.
- Englisch: nie installierbar ⇒ nie Toast; sein Zustand lebt in der gepinnten Konstante (§3.4).
- Der grüne D-596-Blitz bleibt unangetastet und qualitätsblind (Bestätigung ≠ Qualitätsaussage).
  Eine Amber-Variante wird abgelehnt: Amber ist seit `space-update-marker.md` (D-594) das
  „Update pending"-Signal — eine zweite Amber-Bedeutung kollidierte.

### 4.2 Die Mitteilung selbst

- Der Erfolgs-Toast wird zustandsabhängig: Frischinstallation + `coreMissing.isNotEmpty()` ⇒
  neuer String (Arbeitstitel `d601_imported_base_notice`, `Toast.LENGTH_LONG`, wie heute),
  sonst unverändert `d280_imported`. Inhalt (Richtung; finaler Wortlaut in D-602): Basis-Qualität
  — die neuesten Korrektur-Verbesserungen (wie im Deutschen) sind in diesem Paket noch nicht
  vollständig; fehlende Wörter und ungewollte Korrekturen stammen meist aus den Packdaten
  statt aus der App; Pointer in den Contribution Guide. Ob die konkreten fehlenden Klassen
  (Kurztitel) mit in den Toast gehören: offener Punkt §6 — Empfehlung nein für v1 (der Toast
  soll verstanden, nicht studiert werden; die Klasse-Titel leben im Guide).
- Alternative Dialog: verworfen (Informations-Hinweis, kein Bestätigungs-Dialog à la D-179;
  Toast ist das etablierte Installations-Feedback).
- Die Auswahl ist ein `if` im Activity-Zweig über die (gepinnte) Catalog-Daten — kein extra
  Entscheidungshelfer nötig.

### 4.3 Der statische D-506-Text wird dynamischfähig (mit D-602)

- Der heutige Text behauptet „**nur** das deutsche Paket ist heute handkuratiert" — veraltet
  (en hat den EN-Zyklus, el/pt ihre Kampagnen) und prinzipiell falsch für ein dynamisches
  Modell. Er wird generisch umgestellt: Basis-Pakete sind automatisch gebaut; die Meldung
  erscheint, solange einem Paket die Kern-Verbesserungen fehlen, die das deutsche Paket schon
  hat; der Q-Wert rechts zeigt den Kuratierungsstand; fehlende Wörter/ungewollte Korrekturen
  kommen meist aus den Packdaten; Contribution-Guide-Pointer. Der Satz „nur das deutsche Paket"
  fällt.
- Gleiche Runde wie der Toast-String — **ein** 32-Locale-Durchlauf (D-599/D-566-Präzedenz:
  DE/EN zuerst festnageln, dann ableiten; `UiLocaleConsistencyTest` erzwingt Vollständigkeit).

---

## 5. Maßnahmen

### 5.1 D-600 — Core Measure Calibration (Basis Notice)

1. Ledger: `core`-Spalte (§3.2) + `n`-Zellzeichen (Regeln in die Kopf-Kommentare der TSV und in
   die „Qualitäts-Ledger"-Sektion von `doc/recipes/AdaptKey-Language-Contribution-Guide.md`);
   `quality_score.py`: Parsing der neuen Spalte, `--check`-Erweiterung (`y`/`-`/`n`-Zellen,
   core-Klassen müssen dokumentiert sein), Ausgabe der coreMissing-Mengen je Sprache.
2. Start-Markierung der core-Klassen (§3.2-Tabelle; Q08/Q10/Q11/Q12 sind core, aber bis zu
   ihren de-Runden inaktiv) — Entscheidung je Klasse mit einer Begründungszeile in der
   Klassen-Doku.
3. `LanguagePackCatalog`: `coreMissing: Set<String>` je Entry (+ de leer, +
   `BUNDLED_ENGLISH_CORE_MISSING`), Werte aus der Skript-Ausgabe.
4. Pins in `PackQualityLedgerTest`: je Entry `coreMissing` == TSV-Ableitung; de leer; en ==
   Konstante; ein Kommentar-Snapshot der erwarteten Hinweis-Menge (heute: alle außer de), der
   jede Verschiebung sichtbar macht — jede künftige Buchungs-Runde nickt die Änderung im Test
   ab (das ist das gewollte Kalibrierungssignal).
5. Bump: versionCode/versionName nach Repo-Konvention (Code-Runde; Pack-Daten unberührt).

### 5.2 D-601 — Fresh-Install Base-Quality Notice

1. `importPack()`: INSTALL + `!alreadyInstalled` ⇒ Toast-String über
   `entry.coreMissing.isNotEmpty()`; der Rest des Zweigs (Store, Flash, D-502-Aktivierung)
   unverändert.
2. JVM-Test für die Entscheidung als reine Funktion (Zustand → String-Ressource), falls sie
   als Helper im testbaren Label-/Catalog-Umfeld landet; sonst deckt der Catalog-Pin die
   Daten-Seite ab.
3. Guide: die Bump-Disziplin-Sektion bekommt die coreMissing-Pflicht (Ledger → version.txt →
   Catalog (Version, Qualität **und coreMissing**) → Push) und den Hinweis, dass core-Buchungen
   in de die Meldungsmenge verbreitern (Nutzung: „die Meldung kommt, bis du nachziehst").

### 5.3 D-602 — Base-Notice Strings (32 Locales)

1. `d601_imported_base_notice` in `values/` + 31 Locale-Dateien.
2. `d506_pack_base_notice` umformuliert (§4.3) — DE/EN zuerst, dann ableiten; „nur das deutsche
   Paket" fällt überall.
3. Derselbe Bump wie D-600/D-601 (eine Runde, ein Bump).

---

## 6. Entscheidungen und offene Punkte

**Entschieden (Nutzer, 2026-11-28):**

1. **Kein harter Score-Wert** — dynamische Kalibrierung aus der Archäologie-Ausbeute des
   Ledgers (zweiter Loop; der ursprüngliche 12/13-Entwurf ist gestrichen).
2. **Deutsch ist die Referenz** und bekommt nie die Meldung; die Meldung gilt für jedes andere
   Wörterbuch, bis die Anpassung dort gelandet ist.
3. Nur Frischinstallation, nie Updates; keine Amber-Variante; keine `installedQuality`-Persistenz;
   Toast statt Dialog; keine dritte `version.txt`-Zeile (durch das Referenz-Modell obsolet
   geworden, §4.1).

**Alle vier Punkte sind mit der Umsetzung entschieden (§588/§589): die core-Menge wie empfohlen
(Q08 core, aber inaktiv bis D-583 sie in de bucht), keine Klassen-Titel im Toast, der
Zeilen-Hinweis kam per Geräte-Call des dritten Loops als farbiger Suffix der Verfügbarkeitsansicht
(§3.5) und das `n`-Zeichen ist mit der core-Spalte eingeführt.**

**Offen (klein; die Runde entscheidet, keiner blockiert):**

1. **Core-Menge final** (§3.2): Empfehlung Q01/Q02/Q07/Q09/Q10/Q11/Q12/Q14 (+ Q08 aktivierend
   mit D-583). Grenzfall Q08 (Kontraktionen) und die Nicht-core-Begründungen je Klasse nickt die
   Runde einzeln ab.
2. **Klassen-Titel im Toast** (§4.2): Empfehlung nein (v1), möglich, wenn die Meldung konkreter
   werden soll.
3. **Zeilen-Kennzeichnung auf der Paket-Seite** (§3.5): Empfehlung später/ separat — sinnvoll
   („nicht überrascht sein" gilt auch beim Blick auf die Seite), aber eigener Anzeige-Wunsch;
   die Daten (`coreMissing`) stehen danach ohnehin bereit.
4. **`n`-Zellzeichen schon jetzt einführen** (§3.2): Empfehlung ja (vorsorglich, mit der
   core-Spalte im selben Zug), auch wenn heute noch kein core-Fall es braucht.

---

## 7. Reihenfolge, Aufwand, Interplay

1. **D-600** (1 Session): Ledger-Spalte + Skript + Catalog-Feld + Pins — der tragende Teil.
2. **D-601** (½ Session): der Hook im INSTALL-Zweig + Guide-Sektion.
3. **D-602** (1 Session): 32 Locale-Dateien (Toast-String + D-506-Umformulierung in einem
   Durchlauf).

D-600 vor D-601 (der Hook liest das Feld); D-602 parallel möglich, vor dem gemeinsamen Bump.

**Interplay `pack-quality-indicator.md`:** dieser Plan konsumiert dessen Ledger, Score-Script und
Pin-Infrastruktur und fügt die core-Dimension hinzu. Der Score bleibt unverändert bestehen (er
misst weiter das Gesamt-Investment, `v · Q`-Anzeige bleibt); die core-Dimension misst die
Erwartung. Beide Teile pinnt derselbe Test.

**Interplay `dictionary-quality-next-level.md`:** jede Buchungs-Runde bewegt die Meldungsmenge —
de-Runden (D-583/D-584/D-586: Register, Bigramm, Konfusables) verbreitern die Referenz (mehr
Meldungen bis Nachzug), Rollout-Runden (D-592) tilgen je Sprache. Der coreMissing-Snapshot-Pin
ist der Sichtbarkeits-Hebel: jede Runde sieht ihre Wirkung als gebrochenen Test und nickt sie ab.
D-589/D-590 (Verb-Tail, Lemma-Family-Ranking) sind Ranking-Themen — core-Empfehlung: nein
(kein Korrektur-Verhalten), in der Runde bestätigen.

**Interplay `space-update-marker.md`:** nur derselbe Bildschirm; Update-Prädikat und Amber-Marker
bleiben unberührt; der D-596-Grün-Blitz bleibt, wie er ist.

**Interplay `feature-tips.md`:** die Feature-Tipps erklären Verhalten, das auf de-Niveau
kuratierten Packs sauber läuft — der Basis-Hinweis dämpft die Erwartung genau davor; keine
technische Berührung.

---

## 8. Referenzen (name-only / projektwurzel-relativ)

- `pack-quality-indicator.md` — Ledger, Scores, `v · Q`-Anzeige, Pin-Infrastruktur; dieser Plan
  fügt die core-Dimension hinzu.
- `dictionary-quality-next-level.md` — die Buchungs-Runden, die die de-Referenz wachsen lassen
  und die Meldungsmenge verschieben.
- `space-update-marker.md` — Amber-Semantik (Grund der „kein Amber"-Entscheidung), derselbe
  Bildschirm.
- `feature-tips.md` — Erwartungs-Kontext der Feature-Tipps (keine technische Berührung).
- `doc/books/AdaptKey-History.md`, `doc/books/AdaptKey-Progress.md` — Rundengeschichte; History
  ab §588.
- `dictionaries/quality_ledger.tsv` — `core`-Spalte + `n`-Zellzeichen kommen hierher.
- `dictionaries/quality_score.py` — Parsing/`--check`/coreMissing-Ausgabe.
- `app/src/main/kotlin/de/froehlichmedia/adaptkey/settings/LanguagePacksActivity.kt` —
  `importPack()` (INSTALL-Zweig, D-502/D-505/D-596-Reihenfolge), Toast-Auswahl.
- `app/src/main/kotlin/de/froehlichmedia/adaptkey/dictionary/LanguagePackCatalog.kt` —
  `Entry.coreMissing`, `BUNDLED_ENGLISH_CORE_MISSING`; KDoc der Herkunft.
- `app/src/main/kotlin/de/froehlichmedia/adaptkey/language/InstalledLanguagesStore.kt`,
  `app/src/main/kotlin/de/froehlichmedia/adaptkey/language/SpaceInstallFlashStore.kt` —
  unangetastet.
- `app/src/main/res/layout/activity_language_packs.xml`,
  `app/src/main/res/values/strings.xml` + 31 Locale-Dateien — `d506_pack_base_notice`, neuer
  `d601_*`-String.
- `app/src/test/kotlin/de/froehlichmedia/adaptkey/dictionary/PackQualityLedgerTest.kt` — die
  coreMissing-Pins; `app/src/test/kotlin/de/froehlichmedia/adaptkey/dictionary/LanguagePackInstallerTest.kt`
  bleibt unberührt (kein Parser-Umbau mehr).
- `doc/recipes/AdaptKey-Language-Contribution-Guide.md` — core-Regeln + erweiterte
  Bump-Disziplin (Version, Qualität **und coreMissing**).
