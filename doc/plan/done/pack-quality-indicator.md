# AdaptKey — Plan: Sprachpaket-Qualitäts-Indikator (Ledger) + Paketzeilen-Rework

**Status: DONE — D-597/D-598/D-599 umgesetzt und gerätebestätigt 2026-11-28 (§585–§587, „Ja,
perfekt"; 1.3.31/631 → 1.3.33/633).** Der Indikator ist ein
**monoton wachsender Integer über einen Verbesserungs-Ledger** (kein Prozentwert, keine
Basis-Relativität); die Anzeige wird in `LanguagePacksActivity` zweispaltig (Status links,
Verfügbarkeit + Qualität rechtsbündig). Entschieden (Nutzer-Calls, beide Loops): Update-Info steht
**links**; Startwerte aus **retrospektiver Analyse**; **Klassen-Granularität**; der
**Englisch-Button bleibt** („Eingebaut" kommt als Statuszeile zusätzlich); Klammern-Dedup greift
schon bei **so ähnlichen** Namen; das **Ledger übernimmt die Rollout-Disposition von M12/D-592** —
und die **Klassen-Verfahrens-Doku wird von D-597 mit erledigt** (Nutzer-Entscheidung, dritter
Loop), M12 restriert sich auf das **Buchungs-Audit** (ob die Runden M1–M11 sauber gebucht haben —
deren Sessions kennen den Ledger noch nicht) und das spätere Abarbeiten offener Zellen.
**D-597 gelandet (§583):** `dictionaries/quality_ledger.tsv` (16 Klassen, 32 Spalten),
`dictionaries/quality_score.py`, `Entry.quality`-Startwerte für alle 31 Packs (de 23 · en 18 nur
Ledger · el 16 · pt 13 · 26× 12 · az/ru/sr/uk 11), `PackQualityLedgerTest`-Pin grün, 1.3.31/631.
**D-598 + D-599 gelandet (§586, 1.3.32/632):** `LanguagePackRowLabels` (Kopfzeile mit
„so ähnlich"-Dedup inkl. own-locale-Regel und 190-Paar-Snapshot, Status-Formate,
`v<version> · Q<quality>` sprachneutral als Helper-Funktion), zweispaltige Statuszeile,
Englisch-Zeile mit bleibendem Button + „Eingebaut"-Zeile, Status-Strings mit Versions-Platzhaltern
in allen 32 Locale-Dateien (der `UiLocaleConsistencyTest` hat die Nur-`values/`-Zwischenlösung
verweigert — D-599 fuhr im selben Zug). **Geräte-Feedback (§587): die built-in-Zeile zeigt jetzt
ebenfalls `v4 · Q18`** (gebündelte Inhaltsversion + `BUNDLED_ENGLISH_QUALITY`, gegen die
`en`-Ledger-Spalte gepinnt). Gerätebestätigt 2026-11-28 („Ja, perfekt") — Thema abgeschlossen, Plan im done-Ordner.

Origin: Nutzer-Anfrage (2026-11-28). Die Sprachpaket-Seite zeigt heute nur den Installationszustand;
wie viel kuratierte Arbeit in einem Pack steckt, ist unsichtbar — dabei unterscheiden sich die 31
Packs heute massiv (de/en haben den kompletten `dictionary-quality-next-level.md`-Zyklus bzw. den
EN-Zyklus aus `english-dictionary-quality.md` hinter sich, die D-280-One-Shot-Packs stehen fast
auf Pipeline-Basis). Der Indikator macht diese Investition sichtbar und dient zugleich als
Rollout-Tracker für D-592 (Blueprint Rollout). Zugleich drei Anzeige-Wünsche: Sprachname auch in
der Sprache des Betrachters, Versionszahl in der Statuszeile, „Eingebaut" für Englisch.

Identifier: D-597 ff. (D-597 = Pack Quality Ledger, D-598 = Language Pack Row Display,
D-599 = Pack Row Status Strings (32 Locales)). History ab §585 (der space-update-marker hat
§583/§584 belegt).

---

## 0. Kurzfassung

- **Ledger statt Zahl ohne Herkunft (D-597):** `dictionaries/quality_ledger.tsv` katalogisiert jede
  konkrete Verbesserungsmaßnahme als Zeile (ID, fixes Gewicht, Titel, Quellen-D-Nummern) mit einer
  Spalte je Sprache. Der Score eines Packs = **Summe der Gewichte aller auf dieses Paket
  angewendeten Maßnahmen**. Append-only: Zeilen und „x"-Markierungen kommen nur hinzu, Gewichte
  werden nachträglich nie geändert — damit ist Monotonie strukturell garantiert, nicht nur
  vereinbart. `dictionaries/quality_score.py` rechnet die Spaltensummen und prüft Invarianten.
- **Startwerte aus Archäologie (D-597):** Runde 1 bildet die bisherigen Datenrunden (Catalog-Kommentare
  je Entry, `english-dictionary-quality.md`, `dictionary-quality-next-level.md`, History-Buch) auf
  die Maßnahmeklassen ab — dadurch bekommen die Packs **heute** unterschiedliche, ehrliche
  Startwerte (Erwartung: de/en deutlich vor den Wortfamilien-Packs, diese vor den One-Shot-Packs;
  §3.6).
- **Anzeige (D-598):** Kopfzeile `🇩🇪 Deutsch (German)` — Endonym zuerst (der Nutzer, der die Sprache
  nutzen will, muss sie wiederfinden), dahinter in Klammern der Name in der Sprache des Betrachters,
  unterdrückt wenn identisch **oder so ähnlich, dass die Klammer nichts mehr sagt** („English
  (Englisch)" fühlt sich wie ein Gag an — §4.1). Statuszeile zweispaltig: links „Nicht installiert" /
  „Installiert: 55" / „Update verfügbar: 55 → 56" (übernommener Nutzer-Call), rechtsbündig `v56 ·
  Q87` — verfügbare Version und Qualität des verfügbaren Packs, permanent aus dem Catalog, ohne
  Download. Englisch: die Statuszeile „Eingebaut" (`d280_builtin`, vorhanden) kommt **zusätzlich**
  zum dauerhaft deaktivierten Button, der bewusst bleibt (visuelle Struktur — Nutzer-Call; die
  Doppelung ist akzeptiert).
- **Datenfluss (D-597/D-598):** `LanguagePackCatalog.Entry` bekommt `quality: Int` — exakt das
  bewährte Versionsmuster (Catalog = eingebautes Hint, D-307/D-308). Archive-seitige Qualität
  (dritte `version.txt`-Zeile) wird bewusst **zurückgestellt** (§3.7): nichts im UI konsumiert die
  installierte Qualität.
- **Blaupausen-Anschluss (übernommen):** der Ledger übernimmt die **Rollout-Disposition, die M12
  (D-592) sonst hätte bauen müssen**: die Maßnahmeklassen des Ledgers *sind* die verallgemeinerte
  Blaupause — wer wissen will, was in Sprache X noch fehlt, liest die offenen Zellen der Spalte X.
  `dictionary-quality-next-level.md` M12 ist darauf neu gefasst: ausführliche Verfahrens-Doku je
  Klasse (Guide) + Abarbeitung der offenen Zellen, priorisiert nach Nutzung. Jede Runde bucht ihre
  Maßnahme im selben Commit wie version.txt/Catalog/Push — der Score steigt mit dem tatsächlichen
  Ankommen im Pack, nicht mit dem Planen.
- **Strings (D-599):** die drei Status-Strings bekommen Platzhalter (installierte Version,
  Update-Pfeil) und werden über alle 32 Locale-Dateien geführt (D-566-Präzedenz). Das rechte
  Format `v%d · Q%d` ist sprachneutral und kostet keine Übersetzung.

Aufwand: **realistisch 3–4 Sessions** (D-597 ist mit der Archäologie der Hauptanteil, §7).

---

## 1. Motivation

### 1.1 Warum überhaupt ein Indikator

Ein Pack-Update verspricht „besser", aber die Seite sagt nicht, *wie viel besser* — und für einen
Nutzer, der zwischen zwei noch nie installierten Sprachen wählt, ist völlig unsichtbar, dass
`fr` heute auf einem anderen Qualitätsniveau steht als `de`. Der D-579/D-580-Fall hat gezeigt, wie
viel an stillen Funktionsfixes in Pack-Versionen steckt; dieser Plan macht die kumulierte Arbeit
als Zahl sichtbar und zwingt zugleich den Prozess, jede Runde zu *buchen* (der Ledger ist das
Kassenbuch der Wörterbuch-Qualität).

### 1.2 Warum kein Prozentwert (übernommen)

Ein relativer Wert bricht an zwei Stellen: Verbessert sich die Blaupause, müssten alle anderen
sinken (sie sind nicht schlechter geworden — die Basis ist gewachsen). Und ein eingeführtes
Verfahren, das ab 100 % „voll" ist, kann jede spätere Verbesserung nur noch verwässern. Der
Indikator muss **stetig wachsen und von keiner Basis abhängen**: ein einfacher Integer, der nur
dann steigt, wenn eine konkrete, benannte Maßnahme in das Pack geflossen ist.

### 1.3 Die Gleichstands-Eigenschaft ist akzeptiert (übernommen)

Zwei Packs, die zwei völlig unterschiedliche Maßnahmen erhalten haben, stehen gleich. Das ist ok:
der Score misst das **maßvolle curated Investment** in ein Pack, nicht eine wissenschaftliche
Qualitätsrangfolge zwischen Sprachen. Über den D-592-Rollout wandert ohnehin jede Maßnahme
nach und nach in alle Packs — der Gleichstand löst sich mit fortschreitendem Rollout von selbst
auf, und der Score zeigt dann ehrlich, wo der Rollout steht.

---

## 2. Verified current state (Symbole statt Zeilennummern — vor dem Anfassen re-lokalisieren)

- **Zeilenbau:** `LanguagePacksActivity.buildRow()` baut je Pack drei bis vier TextViews/Buttons:
  Kopfzeile `"${flagFor(language)} ${language.endonym}"`, dann einen Status-TextView mit drei
  Zuständen (`d280_status_update_available` / `d280_status_installed` /
  `d280_status_not_installed`), dann Remove (falls installiert), Download, Import.
  `buildBuiltInRow()` (D-454) ist die Englisch-Sonderzeile: gleiche Kopfzeile, aber ein
  **dauerhaft deaktivierter Button** mit `d280_builtin` — genau die Stelle, an der heute „nichts"
  steht, wo „Eingebaut" als Statuszeile stehen soll. Sortierung: verfügbar-zum-Tippen zuerst,
  dann alphabetisch über `Language.endonym` via locale-unabhängigem `Collator` (bleibt unverändert,
  §4.6). Die Update-Prädikate (`installedVersion < entry.version`, D-334-`suppressedCatalogVersion`)
  bleiben exakt so — `space-update-marker.md` (D-593) spiegelt dasselbe Prädikat auf die Leertaste;
  beide Pläne fassen dasselbe File an (§7).
- **Katalog:** `LanguagePackCatalog.Entry(language, downloadUrl, version: Int)` — Version wird bei
  jedem echten Inhaltswechsel von Hand gebumpt (D-307), der Catalog ist das kompilierte
  „schau-nach-Updates"-Hint (D-308), die Autorität liegt im Archiv (`version.txt`: Zeile 1 Version,
  Zeile 2 Sprachcode, D-386-followup; tolerant geparsed in `LanguagePackInstaller.readVersion`).
  Import/Entscheidungen laufen über `InstalledLanguagesStore.installedVersion` /
  `suppressCatalogVersion`; eine installierte Qualität gibt es nicht.
- **Sprachnamen:** `Language(code, endonym)` — `endonym` ist die einzige Display-Quelle (D-280).
  Einen lokalisierten Namen gibt es im App-Code noch nirgends; Androids CLDR-Daten liefern
  `Locale.getDisplayLanguage(viewerLocale)` offline für alle 31 Codes.
- **Strings:** `d280_status_installed` („Installed."), `d280_status_update_available`
  („Installed - update available."), `d280_status_not_installed` („Not installed."),
  `d280_builtin` („Built-in") — gepflegt in **32 Locale-Dateien** (`values-*`), plus `values`
  selbst. Formulierungen mit Version brauchen Platzhalter und einen Übersetzungsdurchlauf
  (D-566-Präzedenz: „Tip strings (32 locales)" war ein eigenes Thema).
- **Pack-Bau:** je Sprache `dictionaries/<code>/build_zip.py` mit fester `FILES`-Liste inkl.
  `version.txt`; DE Pack 55, el 7, fr 5, es 4, pt 5, it 4, nl 3, … (Catalog-Kommentare dokumentieren
  die komplette Historie je Entry — die Hauptquelle für die D-597-Archäologie).
- **Blaupausen-Plan:** `dictionary-quality-next-level.md` hat M12 (D-592, Blueprint Rollout) als
  letzten Schritt; dort sollen Gate-Defaults, Register-Floors und Konfusables-Audit in die ~30
  bestehenden Packs rollen. Genau dort braucht es einen Tracker, *welche* Maßnahme in *welchem*
  Pack angekommen ist — der Ledger aus D-597 ist dieser Tracker.

---

## 3. Der Indikator: Design

### 3.1 Kernprinzip: Ledger statt Formel

- Der Score ist **nur über den Ledger definiert**. Es gibt keine Heuristik, kein Korpus-Metrik und
  keine Normalisierung — nur „Maßnahme X (Gewicht w) wurde in Pack L angewendet".
- `Score(L) = Σ w(M) über alle M mit ledger[M][L] = x`.
- **Append-only:** neue Maßnahmen kommen als neue Zeilen hinzu; eine bestehende Maßnahme wird je
  Sprache genau einmal gebucht; Gewichte und IDs werden nach dem ersten Commit nie geändert.
  Eine später „größere" Maßnahme bekommt eine neue Zeile, kein höheres Gewicht auf der alten —
  das ist der Preis für zeitlich vergleichbare Werte, und er ist klein.
- **Akkumulation über neue Zeilen, nie über Umwertung (Nutzer-Gedanke, 2026-11-28):** häuft ein Pack
  in derselben Klasse viele einzelne Beiträge (z. B. Register-Einzelfixes), kann die Klasse
  irgendwann mehr wert werden — aber als **neue Stufen-Zeile** mit eigener ID und eigenem fixem
  Gewicht („Register-Reform, Stufe 2", +2), gebucht wenn die in der Klassen-Doku festgelegte
  Schwelle erreicht ist. Ein bestehendes Gewicht wird dadurch nie angefasst, append-only bleibt
  intakt; die Schwelle lebt in der Verfahrens-Doku der Klasse, nicht als Skript-Zähler (die
  unter-schwelligeren Einzelfixes sind ja bewusst nicht einzeln gebucht).
- **Monotonie ist damit strukturell** (Zeilen/„x" kommen nur hinzu), nicht nurdisziplinar;
  der Pin-Test (§5.1) fängt versehentliche Verletzungen im Commit.

### 3.2 Was eine „Maßnahme" ist

Konkret, kuratiert, per Sprache binär: sie ist entweder in einem Pack **angewendet** (Daten liegen
im gehosteten/gebündelten Archiv) oder nicht. Kein Teilgewicht, keine Prozent-Erfüllung —
wenn eine Kampagne für ein Pack nur halb sinnvoll ist (z. B. pt's Wortfamilien nur für Verben,
D-445), entscheidet die Runde: entweder eigene engere Maßnahmezeile („Verb-Paradigmen pt") oder
Anwendung erst bei Abschluss — der Ledger erlaubt beides, weil Zeilen auch sprachspezifisch sein
dürfen (§3.5).

### 3.3 Granularität: Maßnahmeklassen statt Einzelnunden — **Empfehlung, offener Punkt §6.3**

DE allein hat ~30 Datenrunden (D-306, D-329, D-330, D-368 R1–R8, §306–§315, §320–§322, Adjektiv-
Runde, D-423, D-461, D-462, D-466, D-469, D-473 (3 Tranchen), D-476, D-480, D-504, D-513, D-521,
D-545, D-567, D-577, D-581 …). Jede einzelne als Ledger-Zeile würde das Kassenbuch zu einem
DE-Tagebuch machen und die Archäologie sprengen. Empfehlung: **Klassen auf Kampagnen-Ebene**
(z. B. „POS-/Homograph-Retagging-Kampagne" = eine Zeile, die D-368+§306–§315+D-461 in einem
„x (de)" vereinnahmt), Ausnahmen als sprachspezifische Zeilen nur wenn sie keiner Klasse
entsprechen. Das entspricht der Nutzer-Logik („Kleinigkeit +1, Lemma-Erweiterung +5"): das Gewicht
hängt an der Größe/Schwere der Maßnahme, nicht an der Anzahl der Commits, die sie gekostet hat.
Alternative (Einzelnunden pro Runde) ist ehrlicher im Kleinen, aber unlesbar im Ledger —
falls gewünscht, nur für die Zukunft ab D-597, nicht retrospektiv.

### 3.4 Gewichtstabelle — Starthypothese, final in Runde 1

Gewichtsskala: **+1** Einzelfall-/Kleinigkeit-Klasse · **+2** systematischer Sweep mit Review ·
**+3** große Kampagne mit Gate-Verankerung · **+5** gewichtige Kampagne (Paradigmen-/Register-Level).
Entwürfstand (Quellen in Klammern; die Zuordnung je Sprache macht die D-597-Runde anhand der
Catalog-Kommentare und History, nicht aus dem Gedächtnis):

| ID | Maßnahmeklasse | Gewicht | Beispiele (Quellen) | erwartet heute angewendet in |
|----|----|----|----|----|
| Q01 | Wikipedia-Rausch-/Artefakt-Bereinigung (nachträgliche Sweeps) | +3 | de (D-306/D-402/D-504), el (D-425/D-426), en (D-568/D-570/D-576) | de, el, en |
| Q02 | POS-/Homograph-Retagging-Kampagne | +3 | de (D-368 R1–R8, §306–§315, D-461), en (D-574/D-576) | de, en |
| Q03 | Lemma-Verknüpfung + echte POS-Grundlage | +4 | de (§320/§321), el (D-424), fr/es (D-441/D-443 + D-444), pt/it/nl (D-445–D-447), pl/tr (D-448/D-449), alle D-450-/-followup-Packs | alle 31 Packs |
| Q04 | Paradigmen-Vervollständigung (Wortfamilien) | +5 | de (§322 + Adjektivrunde + D-462), el/fr/es (D-424/D-444), it/nl/pl/tr + alle D-450-/-followup-Packs; **pt nicht** (nur Verben → engere Zeile Q16) | alle außer pt und en |
| Q05 | Bare-Noun-Kapitalisierungsschutz — **nur Nachtrags-Fixe** | +2 | el, en (D-444); die Pipeline-Packs haben den Schutz strukturell ab Erst-Bau (Guide step 4) und buchen deshalb nicht | el, en |
| Q06 | Lemma-Reparatur (Zyklen/Kettenflachziehung) | +2 | de (D-467), alle übrigen (D-468) | alle 31 Packs |
| Q07 | Einzelfall-Datenfixes (fehlende Wörter, Frequenz-Kalibrierung) | +1 | de (D-327/D-329, D-330, D-402, D-466, D-469, D-473, D-476, D-480, D-545) | de |
| Q08 | Kontraktions-Runde (Apostroph-Floors) | +3 | en (D-571); de geplant (M3/D-583) | en (de: mit D-583) |
| Q09 | Markup-Sweep + Typability + Gate-Denylist | +3 | de, en (D-581); Rollout-Rest = D-592 | de, en |
| Q10 | Konfusables-Audit (0 stille Paare) | +3 | en (D-573); de geplant (D-586) | en (de: mit D-586) |
| Q11 | Bigramm-Hygiene/-Revision | +3 | geplant de/en (D-584); die Wiki-Pipeline-Packs haben reale Bigramme ab Bau — zählt **nicht** als diese Maßnahme | (offen) |
| Q12 | Umgangssprache-Floors-Runde | +5 | geplant de (D-583), en (D-591, evtl. engere Zeile +2) | (offen) |
| Q13 | Hints-Veredelung (D-497 multi-variant + D-513 union-merge) | +1 | alle Packs mit `hints.tsv` und D-513-Eintrag; **az** ist reformkonform ab Erst-Bau gebaut (nichts anzuwenden → nicht gebucht), **el/sr/ru/uk** haben kein `hints.tsv` | 26 Packs |
| Q14 | Veto-Blocker-Datenfix | +1 | de, en (D-567) | de, en |
| Q15 | Sprachspezifisch: pt Plural-Generator (regelbasiert, kuratierte Skips) | +2 | D-445-followup | pt |
| Q16 | Sprachspezifisch: pt Verb-Paradigmen (quellenbegrenzter Umfang) | +4 | D-445 (+210,125 Verbformen; Nomen/Adjektive quellenbedingt offen) | pt |

Diese Tabelle ist **nicht** das Ledger — sie zeigt die Klassen und die Spreizung. Zwei
Buchungsregeln haben sich in der Archäologie bewährt und sind im Guide festgehalten: **Erst-Bau-Inhalte
zählen nicht** (nur Nach-schärfungen werden gebucht — sonst müsste der Erst-Bau alles zugleich
buchen), und **das Verfahren zählt, nicht die Ertragsmenge** (ms's quellenbedingt minimale
Wortfamilien sind trotzdem Q03/Q04 — die Doku der Klasse trägt die Ertragsunterschiede).

Diese Tabelle ist **nicht** das Ledger — sie zeigt die Klassen und die erwartete Spreizung.
Runde 1 (D-597) verifiziert jede Zuordnung gegen die Catalog-Kommentare und das History-Buch,
entscheidet die Grenzfälle (pt-Paradigmen, D-591-Gewicht, Q13 je Pack) und schreibt dann erst
`quality_ledger.tsv`.

### 3.5 Ledger-Format

`dictionaries/quality_ledger.tsv`, Tab-getrennt, Kopfzeile mit allen 31 Pack-Codes + `en`:

```
id	weight	title	source	doc	de	el	en	fr	…
Q09	3	markup-artifact sweep + typeability + gate denylist	D-581	guide §"Markup sweep"	x	x	x	-	…
```

Regeln: `weight` positive ganze Zahl, fix; `source` die D-Nummer(n) der Runde(n), die die Maßnahme
eingeführt/angewendet hat; `doc` der Verweis auf die **ausführliche Verfahrens-Doku der Klasse**
(Guide-Sektionsname; `-` bis sie geschrieben ist — `quality_score.py --check` listet fehlende auf);
Zellen nur `x` oder `-`; IDs einmalig, `Q`-Präfix + zweistellig. Sprachspezifische Maßnahmen
(Q15-Klasse) sind normale Zeilen mit genau einem `x` — der Ledger erzwingt keine Symmetrie zwischen
Sprachen, und er trägt bewusst **keine Langtexte**: das Wie jeder Klasse steht in ihrer Doku
(§3.9), nicht in der Zeile.

### 3.6 Startwerte (retrospektive Analyse — Ergebnis der D-597-Archäologie)

Die Archäologie (Catalog-Kommentare aller 31 Entries, `english-dictionary-quality.md`,
`dictionary-quality-next-level.md`) hat die ursprüngliche Schätzung korrigiert: die D-450-Runde
(17 neue Packs) und die D-450-followup-Runde (ru/uk/az/uz) haben die komplette
Pipeline-Verfahrenskette (POS + Lemma + Wortfamilien + Bare-Noun-Check + Lemma-Reparatur) **in
jedem** späteren Pack angewendet — auch die Fallback-quellen-Sprachen. Die Spreizung kommt also
aus de/en's kuratierten Extra-Runden, el's Fix-Runden, pt's quellenbegrenztem Sonderweg und den
Cyrillic-Packs ohne `hints.tsv`:

| Startscore | Packs | Warum |
|----|----|----|
| **23** | de | einzige Sprache mit praktisch jeder Klasse (Q01/Q02/Q03/Q04/Q06/Q07/Q09/Q13/Q14) |
| **18** | en | EN-Zyklus (Q01/Q02/Q05/Q08/Q09/Q10/Q14) — aber kein Q03/Q04/Q06/Q13 |
| **16** | el | Q01/Q03/Q04/Q05/Q06 — Fix-Runden inkl. D-444-Bare-Noun-Retrofit, aber kein hints (kein Q13) |
| **13** | pt | Pipeline-Q03/Q06/Q13 + sprachspezifisch Q15 (Plural-Generator) + Q16 (Verb-Paradigmen) statt Q04 |
| **12** | die übrigen 26 Pipeline-Packs (fr, es, it, nl, pl, tr, sv, nb, da, fi, cs, sk, hu, ro, hr, bs, et, lv, lt, ms, id, sw, tl, uz …) | Q03/Q04/Q06 + Q13 |
| **11** | az, ru, sr, uk | Q03/Q04/Q06 — ohne Q13 (ru/uk/sr: kein `hints.tsv`; az: reformkonform ab Bau, nichts anzuwenden) |

Englisch hat keinen Catalog-Entry und zeigt seinen Score heute nicht — die `en`-Spalte wird
trotzdem geführt (§3.7). Die Startwerte landen im selben Commit als `quality`-Feld im Catalog — die
Packs selbst werden dafür **nicht** neu gebaut oder gebumpt (der Score beschreibt den Ist-Stand,
er ändert ihn nicht).

### 3.7 Datenfluss: wo lebt die Zahl? (Abwägung, übernommener Punkt)

- **Anzeigequelle = Catalog-Feld** (`Entry.quality`), analog zur Version (D-307/D-308): kompiliertes
  Hint, ohne Download verfügbar, gepflegt im selben Commit wie die Versionsbump. Die rechte
  Spalte („verfügbare Version + Qualität") ist damit immer korrekt *relativ zum letzten App-Release* —
  dieselbe Grenze, die die Version heute auch hat (D-580-Lektion: Push-Disziplin bleibt Pflicht).
- **Archive-seitige Autorität (dritte `version.txt`-Zeile + `installedQuality` im Store) wird
  zurückgestellt**, mit Begründung: nichts im UI zeigt die *installierte* Qualität (die linke Zeile
  zeigt installierte **Version**, nicht Qualität), und die Update-Entscheidung bleibt rein
  versionsbasiert. Das Format ist rückwärtskompatibel erweiterbar (`readVersion` ist tolerant),
  der Nachzug kostet keine UI-Änderung. Falls später gewünscht (z. B. Installiert-Zeile mit
  Qualität, oder Catalog/Archive-Drift-Erkennung), ist der Weg frei.
- **Bump-Disziplin:** jede Datenrunde, die eine Pack-Version bumpt, bucht zuerst im Ledger, dann
  `version.txt`, dann Catalog (Version **und** Qualität im selben Commit) — Verlängerung der
  M8-Pin-Familie; der gehostete Push bleibt Teil der Runde (D-580-Lektion).
- **Englisch:** hat keinen Catalog-Entry und zeigt keinen Score — aber die `en`-Spalte im Ledger
  wird trotzdem geführt (die EN-Arbeit ist real, und falls Englisch später als Pack-Angebot
  sichtbar wird, steht der Wert bereit; M11/M12-Runden buchen dort ohnehin).

### 3.8 Monotonie-Schutz

1. Strukturell: Ledger ist append-only (Prozessregel im Guide).
2. Mechanisch: `quality_score.py --check` (fremde IDs, negative/gleitende Gewichte, unbekannte
   Sprachcodes, leere Zeilen → Fehler).
3. Gepinnt: JVM-Test rechnet Spaltensummen gegen `LanguagePackCatalog.ENTRIES` (`assumeTrue` wenn
   der Repo-Baum fehlt — `FusionEvaluationTest`-Muster); ein versehentlich entferntes „x" oder ein
   gesenktes Gewicht bricht den Pin gegen den Catalog-Wert.

### 3.9 Ledger als Rollout-Disposition — der Blaupausen-Ersatz (Nutzer-Schlussfolgerung, geprüft)

Die Nutzer-Lesart (2026-11-28): „Man durchsucht einfach alle Ledger-Spalten aller Sprachen, um
herauszufinden, was in der jeweiligen Sprache noch fehlt — die Blaupause braucht es im Grunde
nicht mehr." **Im Wesentlichen bestätigt, mit zwei Präzisierungen:**

1. Der Ledger ersetzt M12s **Tracking und Disposition**: die Maßnahmeklassen *sind* die
   verallgemeinerte Blaupause (Deutsch bleibt ihr Referenz-Beispiel, nicht ihr Inhalt). „Was fehlt
   in `el`?" ist eine Spaltenlese: alle Zeilen mit `-` in der `el`-Spalte, priorisiert nach Nutzung
   (de, en fertig; dann el, es, fr …) — genau die Prioritätslogik, die M12 textlich festhalten
   wollte. „Fast nichts mehr zu tun" stimmt damit für die **Planung** von M12 (kein Tracker-Bau,
   keine separate Rollout-Liste) — nicht für die **Arbeit**: ausgeführt wird weiterhin Sprache für
   Sprache.
2. Was der Ledger bewusst **nicht** trägt, ist das **Wie**: eine Klasse hat im Ledger nur Titel,
   Gewicht und Quellen. Die ausführliche Verfahrens-Doku je Klasse (Skripte, Review-Pflichten,
   Gate-Invariante, sprachliche Fallstricke — z. B. dass ein Konfusables-Audit die Layout-Variante
   des Packs braucht, D-442-Präzedenz) lebt als Guide-Sektion und wird per `doc`-Feld verlinkt
   (§3.5). **Entscheidung (2026-11-28, dritter Loop): diese Doku wird von D-597 mit erledigt**, nicht
   an M12 delegiert — M12 auditiert danach nur noch die Buchungen der Runden M1–M11 (deren
   Sessions den Ledger noch nicht kennen) und arbeitet später offene Zellen ab. Das Ledger sagt,
   *was* fehlt; die Klassen-Doku sagt, *wie*; der Score steigt erst beim Ankommen.

---

## 4. Die Paketzeile

### 4.1 Kopfzeile: Endonym + lokalisierter Name

- Format: `flag endonym (lokalisierter Name)` — z. B. deutscher Betrachter: `🇬🇷 Ελληνικά (Griechisch)`,
  englischer Betrachter: `🇩🇪 Deutsch (German)`.
- Lokalisierung über `Locale.forLanguageTag(language.code).getDisplayLanguage(currentLocale)`
  (offline aus Androids CLDR-Daten; Fallback in eine betroffene Sprache ist deren englischer Name —
  akzeptabel, immer noch lesbar).
- **Dedup schon bei „so ähnlich" (Nutzer-Call 2026-11-28):** die Klammer fällt weg, wenn die
  betrachtersprachige Bezeichnung dem Endonym entspricht **oder so nah ist, dass sie nichts mehr
  sagt** — „Deutsch (Deutsch)", aber auch „English (Englisch)": da fühlt sich der Benutzer im
  Zweifel „ein wenig verarscht", nicht informiert. Operationalisiert als reine Funktion im
  Label-Helper: beide Namen normalisieren (lowercase, Diakritika entfernt, nur Buchstaben) und als
  ähnlich gelten lassen bei exakter Gleichheit, gemeinsamem Präfix ≥ 5 Zeichen oder
  Damerau-Levenshtein-Ähnlichkeit ≥ Schwelle (~0.7, im Test belegt). Unklare Grenzfälle zeigen die
  Klammer lieber (Information schlägt Gag-Risiko); ein gepinnter Snapshot-Test rendert alle
  31 × UI-Locale-Kombinationen und listet die unterdrückten Paare zur Abnickung
  („English/Englisch" muss darin sein, „Ελληνικά/Griechisch" darf nicht) — Änderungen an der
  Schwelle werden so im Review sichtbar, statt sich still zu verrechnen.
- Endonym bleibt zuerst und bleibt das Sortier-Kriterium (unverändert): wer die Sprache *nutzen*
  will, findet sie unter ihrem eigenen Namen; die Klammer ist der Lesbarkeits-Brücke für
  alle anderen — exakt die Nutzer-Begründung.

### 4.2 Statuszeile links (übernommener Nutzer-Call: Update-Info lebt links)

| Zustand | Links |
|----|----|
| Englisch (gegliedert) | Statuszeile `d280_builtin` („Eingebaut") **zusätzlich** zum dauerhaft deaktivierten Button — der Button bleibt bewusst (Nutzer-Call: visuelle Struktur, sonst geht der Eintrag unter); die Doppelung ist akzeptiert |
| Nicht installiert | `d280_status_not_installed` (unverändert) |
| Installiert, aktuell | `d280_status_installed` mit Platzhalter → „Installiert: 55" |
| Update verfügbar | `d280_status_update_available` mit zwei Platzhaltern → „Update verfügbar: 55 → 56" |

- Das Update-Prädikat bleibt exakt `buildRow()`s heutiges (installed + catalog newer + nicht
  D-334-supprimiert). Bei Suppression zeigt die Zeile wieder „Installiert: 55", die rechte Spalte
  bleibt beim Catalog-Stand — konsistent, weil rechts *immer* der Verfügbarkeits-Stand steht.
- Formulierungsdetails (Punkt am Ende, „Installiert - Update verfügbar:"-Kompositum vs. kurz)
  entscheidet die D-599-String-Runde je Sprache; die Tabelle oben ist die Zielform.

### 4.3 Rechtsbündig: Verfügbarkeit des Catalog-Stands

- Format `v<version> · Q<quality>` (z. B. `v56 · Q87`) — sprachneutral, keine 32-fache Übersetzung,
  zwei placemangene Werte in einer Zeile. Quelle: der Catalog-Entry (immer, installiert oder nicht);
  Englisch zeigt rechts nichts.
- **Empfehlung kompakt statt lokalisiert** (§6.4): „Q87" braucht einen halben Blick Gewöhnung,
  spart aber einen 32-Sprachen-Durchlauf nur fürs Wort „Qualität"; die lokalisierte Variante
  („Version 56 · Qualität 87") ist die Alternative, falls der Nutzer die Schwelle für zu kryptisch
  hält.

### 4.4 Layout

- Die Statuszeile wird ein horizontaler `LinearLayout`: linkes TextView (`weight = 1`), rechtes
  TextView (`gravity = end`) — der restliche Zeilenbau (Buttons, Highlight-Hintergrund des
  D-385-followup, Scroll-to-Highlight) bleibt unangetastet.
- Die reinen Textformate (Kopfzeile, Status links, rechts) wandern in ein kleines, unit-testbares
  Objekt (Muster: „plain data, unit-testable" wie `LanguagePackCatalog`); die Activity selbst bleibt
  wie bislang instrumented-test-only.

### 4.5 Englisch MIT Version und Qualität (Nutzer-Call aus dem Geräte-Test, §587)

Der Geräte-Test auf 1.3.32 („fast perfekt") hat die ursprüngliche Lesart („Reseed-Zähler bewusst
nicht angezeigt") übersteuert: die built-in-Zeile zeigt jetzt **beide** Werte wie jede Pack-Zeile —
`v4 · Q18`, aus `DictionaryLoader.BUNDLED_DICTIONARY_VERSION` (der gebündelte Inhaltsstand, seit
§587 public, M8-Bump-Disziplin unverändert) und der Konstante
`LanguagePackCatalog.BUNDLED_ENGLISH_QUALITY = 18` (die `en`-Spalten-Summe des Ledgers, gepinnt
durch `PackQualityLedgerTest` — eine EN-Buchung ohne Konstanten-Bump bricht den Test). Die Version
ist Information, kein Update-Angebot: English fährt in der APK und ändert ihren Stand nur mit
App-Releases.

### 4.6 Unverändert

Sortierung (Endonym-Collator), Buttons Download/Import/Remove, D-502-Aktivschaltung beim
Erstimport, D-505-Staging, Toasts, Onboarding-Highlight. Der Plan ist eine Anzeige-Erweiterung,
kein Flow-Umbau.

---

## 5. Maßnahmen

### 5.1 D-597 — Pack Quality Ledger (Daten + Scoring + Startwerte + Catalog-Feld)

1. **Archäologie:** Catalog-Kommentare aller 31 Entries + `english-dictionary-quality.md` +
   `dictionary-quality-next-level.md` + History-Buch durchgehen; je Sprache je Maßnahmeklasse
   (§3.4) entscheiden: angewendet / offen / engere sprachspezifische Zeile nötig. Grenzfälle
   (pt-Paradigmen, D-591-Gewicht, Q13 je Pack, fr/es POS-Neuaufbau als eigene Klasse?) explizit
   im Ledger-Kommentar dokumentieren.
2. **Ledger schreiben:** `dictionaries/quality_ledger.tsv` (§3.5) + Kopfkommentar mit den Regeln
   (append-only, Gewichte fix, Anwendung binär).
3. **Scoring-Skript:** `dictionaries/quality_score.py` — Spaltensummen, `--check`-Invarianten
   (§3.8), Ausgabe als Tabelle; nebeneinander zu `quality_gate.py`/`confusables_scan.py` passen.
4. **Catalog-Feld:** `Entry.quality: Int` je Sprache mit den Startwerten; KDoc erklärt die Herkunft
   (Ledger-Summe, append-only) und die Bump-Disziplin.
5. **Pins:** JVM-Test `quality == Spaltensumme` je Entry (`assumeTrue`-Muster); Erweiterung der
   M8-Familie: Versionsbump ohne Qualitätsbump (oder umgekehrt) fällt nicht automatisch auf —
   deshalb Prozessregel im Guide, nicht Test (ein Test kann „beide gestiegen?" nur gegen
   History-Kenntnis prüfen; der Ledger-Summen-Pin ist der harte Teil).
6. **Guide-Sektionen:** `doc/recipes/AdaptKey-Language-Contribution-Guide.md` bekommt (a) den
   Abschnitt „Qualitäts-Ledger" (Regeln, Ablauf je Runde: Ledger → version.txt → Catalog → Push)
   und (b) die **ausführliche Verfahrens-Doku je Maßnahmeklasse** — in dieser Runde (D-597),
   nicht an M12 delegiert (§3.9): Skripte, Review-Pflichten, Gate-Invariante, sprachliche
   Fallstricke, Akkumulations-Schwellen; die Ledger-Zeilen verweisen per `doc`-Feld darauf. Wo
   eine Klasse schon eine Verfahrens-Doku hat (D-585 Register-Kalibrierung, D-584 Bigramm-Verfahren),
   genügt der Verweis — keine Doppeldoku.
7. **Buchungs-Audit der gelaufenen Runden:** M1 (D-581) und M2 (D-582) sind vor dem Ledger
   gelaufen — M1 wird retrospektiv gebucht (Q09 de+en), M2 ist reiner Prozess (Golden-Set-Harness)
   und bekommt bewusst keine Buchung; beides in der Runde dokumentieren. M3–M11 laufen mit
   Ledger-Pflicht (die Runden-Chips bekommen den Hinweis über den Plan-Text, bevor sie starten).
8. **M12-Rolle (D-592):** nach dem Ledger-Landing nur noch das **Buchungs-Audit** über M1–M11 plus
   das Abarbeiten offener Zellen (Neufassung in `dictionary-quality-next-level.md` ist eingearbeitet).
8. **Bump:** Code-Runde, versionCode/versionName nach Repo-Konvention.

### 5.2 D-598 — Language Pack Row Display (UI)

1. Kopfzeile: Endonym + lokalisierter Name mit „so ähnlich"-Dedup (§4.1) — Helper
   `Locale.forLanguageTag`; Snapshot-Test über alle 31 × UI-Locale-Kombinationen pinnt die
   unterdrückten Paare.
2. Statuszeile zweispaltig (§4.4); Formate aus dem unit-testbaren Label-Objekt.
3. Englisch-Zeile: Statuszeile `d280_builtin` **zusätzlich** zum deaktivierten Button (Button
   bleibt — Nutzer-Call).
4. Rechtsbündig `v<version> · Q<quality>` aus dem Catalog (§4.3); Englisch ohne rechten Wert.
5. Strings-Verwendung: `d280_status_installed`/`d280_status_update_available` mit Platzhaltern —
   **erledigt, mit D-599 im selben Zug**: der `UiLocaleConsistencyTest` (Platzhalter-Parität mit
   English) hat die Zwischenlösung „nur `values/`" sofort verweigert, die 32 Locale-Dateien wurden
   in derselben Runde nachgezogen.
6. Instrumented-Check der drei Zeilenzustände am Gerät (Muster D-575/D-581-Protokoll); Interplay mit
   `space-update-marker.md` beachten (§7).

### 5.3 D-599 — Pack Row Status Strings (32 Locales)

1. `d280_status_installed` → „<Installiert>: %1$d" (Platzhalter je Sprache korrekt positioniert).
2. `d280_status_update_available` → „<Update verfügbar>: %1$d → %2$d" (Pfeil sprachneutral in der
   Formatzeichenkette, nicht als separates Argument).
3. `d280_status_not_installed` bleibt unberührt; `d280_builtin` bleibt unberührt; das rechte Format
   lebt als Helper-Funktion (`LanguagePackRowLabels.availabilityText`) statt als Ressource —
   sprachneutral, keine Locale-Pflege, deterministisch getestet.
4. Alle 32 `values-*`-Dateien führen (D-566-Präzedenz); DE- und EN-Formulierung zuerst festnageln,
   dann ableiten.

---

## 6. Entscheidungen (übernommen) und verbleibende Feinschliff-Punkte

Übernommen (Nutzer, 2026-11-28, beide Loops):

1. **Indikator = monoton wachsender Integer** über konkrete Maßnahmen; kein Prozentwert (§1.2).
2. **Gleichstand verschiedener Maßnahmen = ok** (§1.3).
3. **Update-Info links** statt rechtsbündig — die linke Zeile beschreibt „dein Stand", die rechte
   bleibt konstant „was verfügbar ist" (§4.2).
4. **Sprachname: Endonym zuerst, lokalisiert in Klammern** (§4.1).
5. **Startwerte retrospektiv** aus der bisherigen Rundengeschichte (§3.6).
6. **Klassen-Granularität:** keine Zeile pro Einzeljustierung — Feinheiten gehören in die Doku der
   Klasse, nicht in neue Zeilen (§3.3, im zweiten Loop bestätigt).
7. **Englisch-Button bleibt:** Statuszeile „Eingebaut" kommt hinzu, der dauerhaft deaktivierte
   Button bleibt für die visuelle Struktur; die Doppelung ist akzeptiert (§4.2).
8. **Dedup schon bei „so ähnlich":** „English (Englisch)" unterdrückt, nicht nur exakte Identität
   (§4.1).
9. **Ledger übernimmt M12s Rollout-Disposition:** die Blaupause als eigene Liste entfällt — geblieben
   sind die Klassen-Verfahrens-Doku und die Abarbeitung (§3.9; in `dictionary-quality-next-level.md`
   eingearbeitet).
10. **Akkumulation über neue Stufen-Zeilen**, nie über Gewichtsumwertung (§3.1).
11. **Rechtsbündig kompakt** `v56 · Q87` und **Archive-seitige Qualität zurückgestellt** (§3.7) —
    stillschweigend akzeptiert („Ich stimme allem zu, außer…").

Verbleibend — Feinschliff, entscheidet Runde 1 im Vorbeigehen, kein Blocker:

12. **Gewichtstabelle §3.4:** Starthypothese; Feinschliff in Runde 1 erlaubt, danach fix.
13. **Ähnlichkeits-Schwelle** (§4.1): Start ~0.7 plus Präfix-Regel ≥ 5; die gepinnte Paarliste ist
    die eigentliche Entscheidungsebene.
14. **Akkumulations-Schwelle** je Klasse (z. B. „ab ~10 Einzelfixes Stufe 2"): steht in der
    Klassen-Doku, wird erst relevant, wenn die erste Klasse sie braucht.
15. **String-Wortlaut**: entschieden in D-599 — links `Update verfügbar: 55 → 56` (der alte
    „Installiert -"-Präfix fällt) bzw. `Installiert: 55`; die 32 Locale-Formulierungen leiten sich
    je Sprache aus dem eigenen bisherigen Update-Wort ab.

---

## 7. Reihenfolge, Aufwand, Interplay

1. **D-597** (1–2 Sessions): die Archäologie über 31 Sprachen ist der Hauptanteil; Skript, Pins und
   Catalog-Feld sind klein.
2. **D-598** (1 Session): UI-Bau gegen `values/`-Platzhalter, instrumented Check.
3. **D-599** (1 Session, parallel zu D-598 möglich): 32 Locale-Dateien.

D-597 zuerst: die UI zeigt sonst Werte, die es (als Catalog-Feld) noch nicht gibt.

**Interplay `space-update-marker.md`** — inzwischen gelandet und device-confirmed (§583/§584
jenes Zyklus): das Update-Prädikat lebt jetzt als `LanguagePackCatalog.updateAvailableFor`
(D-593), der Marker zeigt nur den Versionsunterschied — Qualität fließt dort bewusst nicht ein.
D-598 (dieser Plan) baut die Zeilen-Anzeige auf genau diesem Stand auf und braucht kein Rebase-
Thema mehr; der Plan bleibt als Design-/Entscheidungsdokument im done-Ordner relevant.

**Interplay `dictionary-quality-next-level.md`:** M12 (D-592) ist neu gefasst und in jenem Plan
eingearbeitet: Rollout-Tracking/Disposition läuft über die Ledger-Spalten (§3.9), die Klassen-Doku
zieht in D-597 (Schritt 6), und M12 restriert sich auf das **Buchungs-Audit** der Runden M1–M11
(deren Sessions den Ledger noch nicht kennen — M1/M2 sind retrospektiv gebucht bzw. bewusst
Prozess-ohne-Buchung) plus das spätere Abarbeiten offener Zellen. Die Runden
D-583/D-584/D-586/D-589/D-590/D-591 dieses Plans buchen ihre Maßnahme künftig mit — jeweils eine
Ledger-Zeile/„x"-Erweiterung im selben Commit wie version.txt/Catalog/Push.
Parallel-Runden-Sperre (ein Pack nach dem anderen) bleibt unberührt.

---

## 8. Referenzen (name-only / projektwurzel-relativ)

- `space-update-marker.md` — derselbe Bildschirm, dasselbe Update-Prädikat (D-593–D-596); Rebase- und
  Dedup-Regel in §7.
- `dictionary-quality-next-level.md` — Blaupausen-Plan, M12 (D-592) darauf neu gefasst (Ledger =
  Rollout-Disposition, §3.9); dessen Runden (D-583/D-584/D-586/D-589/D-590/D-591) buchen künftig
  je Maßnahme.
- `english-dictionary-quality.md` — der abgeschlossene EN-Zyklus, Hauptquelle der `en`-Startwerte.
- `doc/recipes/AdaptKey-Language-Contribution-Guide.md` — bekommt die Ledger-Prozess-Sektion (§5.1
  Schritt 6).
- `doc/books/AdaptKey-History.md`, `doc/books/AdaptKey-Progress.md` — Rundengeschichte für die
  D-597-Archäologie; History dieser Planrunden ab §583.
- `app/src/main/kotlin/de/froehlichmedia/adaptkey/settings/LanguagePacksActivity.kt` — Zeilenbau
  (`buildRow`/`buildBuiltInRow`), Update-Prädikat, Flags-Map.
- `app/src/main/kotlin/de/froehlichmedia/adaptkey/dictionary/LanguagePackCatalog.kt` — Entries mit
  Versions-Historie in den Kommentaren (Archäologie-Hauptquelle), neues `quality`-Feld.
- `app/src/main/kotlin/de/froehlichmedia/adaptkey/dictionary/LanguagePackInstaller.kt` —
  `readVersion` (tolerantes `version.txt`-Parsing; relevant nur für den zurückgestellten Nachzug).
- `app/src/main/kotlin/de/froehlichmedia/adaptkey/language/InstalledLanguagesStore.kt` —
  installierte Version + D-334-Suppression (unverändert; `installedQuality` nur im zurückgestellten
  Nachzug).
- `dictionaries/quality_gate.py`, `dictionaries/confusables_scan.py` — Nachbarn für
  `dictionaries/quality_score.py`; `<code>/build_zip.py` je Sprache (FILES-Listen als Q13-Quelle).
- Strings: `app/src/main/res/values/strings.xml` + 31 Locale-Dateien (`d280_status_*`,
  `d280_builtin`) — D-599.
