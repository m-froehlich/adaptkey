# AdaptKey — Plan: Katalog-Prüfsummen + zentrale Download-URL-Registry

**Status: PLAN (2026-12-22) — vom Nutzer als UNABHÄNGIG von der Download-Bridge und zur baldigen
Ausführung eingeplant ("definitiv bald"); steht bewusst VOR dem Bridge-Projekt
(`one-way-download-bridge.md`), dessen "feindliche Bridge ist harmlos"-Behauptung diese Prüfsummen
als Vorbedingung benutzt. Kein Spec-Absatz bis zur Umsetzung.**

Origin: Nutzer-Diskussion (2026-12-22), drei Antriebe in einem Vorhaben:

1. Die Integrität des künftigen Bridge-Wegs darf nicht an der Vertrauenswürdigkeit der Bridge
   hängen — die Prüfsummen-PRÜFUNG gehört vollständig in AdaptKey ("AdaptKey schickt nur die
   Anfrage an die Bridge; die antwortet bestenfalls mit dem Stream; AdaptKey prüft vom Stream die
   SHA-256 — die Bridge wäre hierfür auch gar nicht vertrauenswürdig genug", Nutzer-Wortlaut;
   Klarstellung: so war es im Bridge-Plan §4 auch bereits benannt — die Prüfung lief NIE in der
   Bridge. Neu ist hier nur die Auslagerung der Prüfsummen-ARBEIT in diesen eigenständigen Plan).
2. Dieselbe Prüfung härmt den HEUTIGEN Browser+Import-Weg sofort — dieses Vorhaben hat also ohne
   jede Bridge vollen Wert.
3. Der Nutzer-Einwand: der Sprachpaket-Katalog ist NICHT die einzige Stelle mit ausgehenden URLs —
   das Mini-LLM hält seine eigene — ein Code-Audit müsste folglich die gesamte App nach URLs
   durchsuchen. Konsequenz: alle ausgehenden URLs konsolidieren und das Durchsuchen maschinell
   pinnen.

---

## 1. Ist-Zustand (grep-verifiziert, 2026-12-22)

- Genau ZWEI Stellen halten ausgehende https-URLs: `app/src/main/kotlin/de/froehlichmedia/adaptkey/
  dictionary/LanguagePackCatalog.kt` (alle gelisteten Pack-URLs, sämtlich projekt-gehostet auf
  raw.githubusercontent) und `app/src/main/kotlin/de/froehlichmedia/adaptkey/settings/
  Tier3ModelActivity.kt:269` (das Qwen3-0.6B-Base-GGUF von HuggingFace — heute die EINZIGE URL mit
  Query-Parameter, `?download=true`).
- `http://schemas.android.com/apk/res/android` in `SettingsScreens.kt` ist ein XML-Namespace, kein
  Download-URL (http, nicht https — für den Scan in §2.4 von selbst außerhalb).
- Der Import streamt bereits (D-505-Linie, nach dem Issue-#18-OOM): ein SHA-256 kann auf demselben
  Lesepass mitreisen, ohne zweiten Durchlauf und ohne Speicherfragmente.

## 2. Ziele

1. **Prüfsummen-Spalte:** `LanguagePackCatalog.Entry` bekommt `sha256: String? = null`
   (lowercase-hex, 64 Zeichen). Pin = die Bytes des HOSTED Archivs an der Katalog-URL, berechnet
   zur Veröffentlichung (Pack-Rebuild-Runde), aktualisiert im selben Commit wie die
   version.txt-/Katalog-Version-Bumps — mit einem Helper nach dem Hausstil
   (`dictionaries/pack_checksum.py`, wie `quality_score.py`/`lemma_check.py`).
2. **Verifikation beim Import:** in der bestehenden Import-Passage (`LanguagePackInstaller`) wird
   der Archiv-Strom mitgehasht und gegen den Pin geprüft. Gepinnter Eintrag + Mismatch =
   DISTINCT-Fehler (Präzedenz: `LanguageMismatchException`) mit eigener Meldung; Eintrag ohne Pin
   = exakt das heutige Verhalten. Gilt für beide Wege: den heutigen Picker-Import UND den künftigen
   Bridge-Strom (der ihn über `one-way-download-bridge.md` §4 konsumiert).
3. **Das Mini-LLM zieht in dieselbe Registry:** Modell-URL + eigene Prüfsumme wandern von
   `Tier3ModelActivity` in die zentrale Registry; die Modell-Import-Passage verifiziert analog
   (378 MB: Streaming-Hash auf dem einen Pass). Der `?download=true`-Parameter wird gestrichen —
   HuggingFace-resolve-URLs funktionieren ohne ihn (der Parameter steuert nur die
   Content-Disposition); Desktop-/Gerät-Verifikation gehört zur Runde. Damit ist danach JEDE
   ausgehende URL parameter-frei, und der Strict-Mode der Bridge (`one-way-download-bridge.md` §9)
   greift ohne Ausnahme.
4. **Registry-Konsolidierung + Scan-Pin:** alle ausgehenden URLs leben in EINER Datei, und ein
   build-brechender Test traversiert `app/src/main` und fordert: jedes `https://`-STRING-LITERAL
   (Kommentare gestrippt) liegt in genau dieser Datei. Damit wird der Nutzer-Punkt ("man müsste die
   gesamte App nach URLs durchsuchen") zur maschinellen Sekunden-Prüfung — die mechanische Hälfte
   des Stufe-2-Audits aus `one-way-download-bridge.md` §2/§7.

## 3. D-308-Spannung: wer gepinnt wird — und wer nicht

- ALLE heute gelisteten Packs sind projekt-gehostet; ihre Revisionen fahren sowieso über den
  Projekt-Workflow (Rebuild + `version.txt` + Katalog-Bump, D-307/D-308-Modell). Folglich werden
  ALLE aktuellen Einträge gepinnt.
- Künftige Community-Packs behalten das Recht auf out-of-band-Revisionen (D-308): sie fahren
  UNGEPINNT (heutiges Verhalten: HTTPS-Transport-Vertrauen) oder pinnen bewusst mit
  Release-Kadenz. Die Regel dokumentiert der Language-Contribution-Guide (M3).
- Langfristiger Restposten (aus dem Bridge-Plan hierher übernommen): signierte Pack-Manifeste,
  damit auch Community-Packs transportunabhängig werden.

## 4. Entscheidungen (offen, mit Empfehlung)

- **F1 — Mismatch-Verhalten:** Empfehlung hart ablehnen (eigene, spezifische Meldung, Import
  bricht) statt Warnung+Bestätigen: ein gepinnter Eintrag hat genau EIN kanonisches Byte-Bild an
  der Katalog-URL; ein Mismatch heißt kaputter Download, veraltete Datei oder Manipulation — in
  allen drei Fällen ist Abbruch die ehrliche Antwort. Out-of-band-Revisionen gepinnter Packs sind
  per Workflow ohnehin nicht vorgesehen (§3).
- **F2 — Registry-Gestalt:** Empfehlung eine EINE Datei `DownloadSources` (kleines neues Objekt):
  Pack-URL+SHA wandern dorthin (keyed by Language; `LanguagePackCatalog` behält
  version/quality/coreMissing und löst URL/Prüfsumme über die Registry auf — mechanischer,
  daten-terbarer Refactor des großen Katalog-Files), das Modell bekommt seinen Eintrag dort. Die
  billigere Alternative (Pack-URLs bleiben im Katalog-File, Scan-Whitelist als feste Zweier-Menge)
  bleibt benannt.
- Scan-Umfang: nur https-STRING-LITERALE, Kommentare gestrippt; die Registry-Datei ist die einzige
  Whitelist-Position (§1 erklärt, warum der Android-Namespace nicht stört).

## 5. Meilensteine

- **M1 — Pin-Datenbasis:** Entry-Feld + Helper-Skript + alle aktuell gelisteten Einträge gepinnt +
  Format-Pin-Test (64 hex, lowercase; projekt-gehostete Einträge dürfen nicht leer sein).
- **M2 — Verifikation:** Import-Passage (Picker-Weg) mit Streaming-Hash + Mismatch-Fehler + Tests;
  Modell-URL in die Registry + Modell-Pin + Modell-Import-Verifikation; `?download=true`-Streichung
  mit Download-Verifikation; versionCode/versionName-Bump wie gewohnt.
- **M3 — Registry-Pin + Doku:** der Quell-Scan-Test (§2.4); Contribution-Guide-Abschnitt
  (Maintainer-Regel: projekt-gehostete Packs pinnen bei jeder Revision, Community-Packs unpinned),
  Spec-Notiz (§30-Erweiterung: die Prüfsummen-Verifikation gehört zum Import-Vertrag).

## 6. Beziehung zum Bridge-Projekt

- Dieses Vorhaben ist VORAUSSETZUNG für `one-way-download-bridge.md` §11 Ebene 3 ("feindliche
  Bridge ist harmlos") — der Bridge-Plan referenziert es nur noch, enthält keine Prüfsummen-Arbeit
  selbst (Nutzer-Anweisung 2026-12-22).
- Ohne Bridge vollen Wert: der heutige Browser-Weg bekommt die Prüfung sofort (M2) — die
  Verifikations-Kette ist dann HTTPS + Pin-Hash + version.txt/Sprachabgleich.
