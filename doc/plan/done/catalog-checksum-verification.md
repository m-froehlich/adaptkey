# AdaptKey — Plan: Katalog-Prüfsummen + zentrale Download-URL-Registry

**Status: ABGESCHLOSSEN (2026-12-28, 1.6.23), vom Nutzer am Gerät bestätigt: Warnung, Ablehnen, falsche Sprache,
"Trotzdem importieren" und die Downloads von Sprachpaket und Modell. Plan 2026-12-22, ergänzt 2026-12-27/28 — vom Nutzer als UNABHÄNGIG von der Download-Bridge und zur baldigen
Ausführung eingeplant ("definitiv bald"); steht bewusst VOR der Bridge-Anbindung
(`one-way-download-bridge.md`), dessen "feindliche Bridge ist harmlos"-Behauptung diese Prüfsummen
als Vorbedingung benutzt. Umsetzung: Spec §30.**

Origin: Nutzer-Diskussion (2026-12-22), drei Antriebe in einem Vorhaben:

1. Die Integrität des künftigen Bridge-Wegs darf nicht an der Vertrauenswürdigkeit der Bridge
   hängen — die Prüfsummen-PRÜFUNG gehört vollständig in AdaptKey ("AdaptKey schickt nur die
   Anfrage an die Bridge; die antwortet bestenfalls mit dem Stream; AdaptKey prüft vom Stream die
   SHA-256 — die Bridge wäre hierfür auch gar nicht vertrauenswürdig genug", Nutzer-Wortlaut;
   Klarstellung: so war es im Bridge-Plan auch bereits benannt — die Prüfung lief NIE in der
   Bridge. Neu ist hier nur die Auslagerung der Prüfsummen-ARBEIT in diesen eigenständigen Plan).
2. Dieselbe Prüfung härmt den HEUTIGEN Browser+Import-Weg sofort — dieses Vorhaben hat also ohne
   jede Bridge vollen Wert.
3. Der Nutzer-Einwand: der Sprachpaket-Katalog ist NICHT die einzige Stelle mit ausgehenden URLs —
   das Mini-LLM hält seine eigene — ein Code-Audit müsste folglich die gesamte App nach URLs
   durchsuchen. Konsequenz: alle ausgehenden URLs konsolidieren und das Durchsuchen maschinell
   pinnen.

---

## 1. Ist-Zustand (grep-verifiziert, 2026-12-22)

- DREI Stellen halten ausgehende https-URLs (Stand 2026-12-27): `app/src/main/kotlin/de/froehlichmedia/
  adaptkey/dictionary/LanguagePackCatalog.kt` (alle gelisteten Pack-URLs, sämtlich projekt-gehostet auf
  raw.githubusercontent), `app/src/main/kotlin/de/froehlichmedia/adaptkey/settings/
  Tier3ModelActivity.kt` (`MODEL_URL`, das Qwen3-0.6B-Base-GGUF von HuggingFace, mit `?download=true`)
  und seit D-693 `app/src/main/kotlin/de/froehlichmedia/adaptkey/settings/WordDonation.kt` (`FORM_URL`,
  das GitHub-Formular der Wortspende: eine Seite, kein Download; Sprache und Version hängen als
  Parameter daran, die Wörter nie).
- **Die Pack-URLs und die Modell-URL zeigen auf `main`, also auf veränderliche Inhalte.** Mit einer
  Prüfsumme allein würde jedes Pack-Update den Bezug in allen älteren App-Versionen brechen: `main`
  liefert das neue Archiv, der alte Pin lehnt es ab. Betroffen wäre jeder Nutzer, dessen App noch nicht
  aktualisiert ist. Lösung: §2.1a.
- `KeyboardLayout.URL_PROTOCOL_ALTERNATIVES` enthält das nackte Literal `"https://"` (Popup der
  URL-Taste). Es ist keine Adresse und darf den Scan in §2.4 nicht auslösen.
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
   **1a. Unveränderliche URLs:** jeder gepinnte Download zeigt auf einen festen Commit statt auf `main`:
   `raw.githubusercontent.com/m-froehlich/adaptkey/<commit>/language-packs/...`. Jede App-Version lädt
   damit dauerhaft genau die Bytes, zu denen ihr Pin gehört. Für die Packs genügt EINE Konstante mit dem
   Commit-Hash, da ein Commit alle Archive enthält. Das Modell bekommt analog die Revision des
   HuggingFace-Repos (`resolve/<revision>/...`; bei der Umsetzung ermitteln).
   Ablauf einer Pack-Runde: (1) Commit mit Archiv, `version.txt`, Katalog-Version und Prüfsumme;
   (2) direkt danach ein Commit, der die Konstante auf (1) setzt; (3) beide pushen, bevor ein Release
   entsteht. Der Helper prüft vor dem Release, dass jedes Archiv im eingetragenen Commit
   (`git show <commit>:language-packs/...`) seine gepinnte Prüfsumme hat.
   Commits, auf die eine veröffentlichte Version zeigt, dürfen nie aus der Historie von `main`
   verschwinden (kein Umschreiben der Historie).
2. **Verifikation beim Import:** in der bestehenden Import-Passage (`LanguagePackInstaller`) wird
   der Archiv-Strom mitgehasht und gegen den Pin geprüft. Gepinnter Eintrag + Mismatch = Warnung mit
   "Trotzdem importieren" beim Import von Hand, harte Ablehnung über die Bridge (F1); Eintrag ohne Pin
   = exakt das heutige Verhalten. Gilt für beide Wege: den heutigen Picker-Import UND den künftigen
   Bridge-Strom (der ihn über `one-way-download-bridge.md` §3 konsumiert).
3. **Das Mini-LLM zieht in dieselbe Registry:** Modell-URL + eigene Prüfsumme wandern von
   `Tier3ModelActivity` in die zentrale Registry; die Modell-Import-Passage verifiziert analog
   (378 MB: Streaming-Hash auf dem einen Pass). Der `?download=true`-Parameter wird gestrichen —
   HuggingFace-resolve-URLs funktionieren ohne ihn (der Parameter steuert nur die
   Content-Disposition); Desktop-/Gerät-Verifikation gehört zur Runde. Damit ist danach JEDE
   Download-URL parameter-frei. Den Strict-Mode der Bridge (Plan `fetchling-app.md` im Repo `../fetchling`, §8)
   erfüllt das Modell trotzdem nicht: HuggingFace leitet auf eine signierte Adresse mit Parametern um, und
   Umleitungen prüft er ebenfalls (Befund 2026-12-28). Den Umgang damit regelt `one-way-download-bridge.md`.
4. **Registry-Konsolidierung + Scan-Pin:** alle ausgehenden URLs leben in EINER Datei, und ein
   build-brechender Test traversiert `app/src/main` und fordert: jedes STRING-LITERAL mit
   `https://` UND folgendem Host (Kommentare gestrippt) liegt in genau dieser Datei. Die Registry trennt
   zwei Arten: **Downloads** (parameter-frei, unveränderliche URL, Prüfsumme) und **Seiten** (öffnen nur
   den Browser, ohne Prüfsumme): die Wortspende (D-693; `WordDonation` hängt seine Parameter weiterhin
   selbst an) und künftig die F-Droid-Seite der Bridge. Nur Downloads gehen je an die Bridge.
   Damit wird der Nutzer-Punkt ("man müsste die gesamte App nach URLs durchsuchen") zur maschinellen Sekunden-Prüfung — die mechanische Hälfte
   des Stufe-2-Audits aus `one-way-download-bridge.md` §2/§6.

## 3. D-308-Spannung: wer gepinnt wird — und wer nicht

- ALLE heute gelisteten Packs sind projekt-gehostet; ihre Revisionen fahren sowieso über den
  Projekt-Workflow (Rebuild + `version.txt` + Katalog-Bump, D-307/D-308-Modell). Folglich werden
  ALLE aktuellen Einträge gepinnt.
- Künftige Community-Packs behalten das Recht auf out-of-band-Revisionen (D-308): sie fahren
  UNGEPINNT (heutiges Verhalten: HTTPS-Transport-Vertrauen) oder pinnen bewusst mit
  Release-Kadenz. Die Regel dokumentiert der Language-Contribution-Guide (M3).
- Langfristiger Restposten (aus dem Bridge-Plan hierher übernommen): signierte Pack-Manifeste,
  damit auch Community-Packs transportunabhängig werden.

## 4. Entscheidungen

- **F1 — Mismatch-Verhalten (entschieden vom Nutzer, 2026-12-28):** über die Bridge immer hart ablehnen; beim Import
  von Hand eine Warnung mit "Trotzdem importieren". Eine harte Ablehnung auch dort würde selbst gebaute Packs
  einer gelisteten Sprache und andere Quantisierungen des Modells aussperren, die der Import bewusst zulässt. In Kauf genommen:
  auch eine manipulierte Datei aus dem Browser lässt sich nach der Warnung importieren. Die übrigen Prüfungen (Sprache, Version,
  GGUF-Kennung) gelten unverändert und kommen vor der Warnung.
- **F2 — Registry-Gestalt (wie empfohlen):** eine EINE Datei `DownloadSources` (kleines neues Objekt):
  Pack-URL+SHA+Commit wandern dorthin (keyed by Language; `LanguagePackCatalog` behält
  version/quality/coreMissing und löst URL/Prüfsumme über die Registry auf — mechanischer,
  daten-terbarer Refactor des großen Katalog-Files), das Modell bekommt seinen Eintrag dort. Die
  billigere Alternative (Pack-URLs bleiben im Katalog-File, Scan-Whitelist als feste Zweier-Menge)
  bleibt benannt.
- Scan-Umfang: nur https-STRING-LITERALE mit Host, Kommentare gestrippt; die Registry-Datei ist die einzige
  Whitelist-Position (§1 erklärt, warum der Android-Namespace nicht stört).
- Der erste Commit für §2.1a ist der bereits veröffentlichte Stand `7a8ceed3`: er enthält alle Archive in ihrer aktuellen Fassung.

## 5. Meilensteine

- **M1 — Pin-Datenbasis:** Entry-Feld + Helper-Skript + Commit-URLs + alle aktuell gelisteten Einträge
  gepinnt +
  Format-Pin-Test (64 hex, lowercase; projekt-gehostete Einträge dürfen nicht leer sein).
- **M2 — Verifikation:** Import-Passage (Picker-Weg) mit Streaming-Hash + Warnung + Tests;
  Modell-URL (mit fester Revision) und Wortspende-Adresse in die Registry + Modell-Pin + Modell-Import-Verifikation; `?download=true`-Streichung
  mit Download-Verifikation; versionCode/versionName-Bump wie gewohnt.
- **M3 — Registry-Pin + Doku:** der Quell-Scan-Test (§2.4); Contribution-Guide-Abschnitt
  (Maintainer-Regel: projekt-gehostete Packs pinnen bei jeder Revision, Community-Packs unpinned),
  Spec-Notiz (§30-Erweiterung: die Prüfsummen-Verifikation gehört zum Import-Vertrag).

## 6. Beziehung zum Bridge-Projekt

- Dieses Vorhaben ist VORAUSSETZUNG für `one-way-download-bridge.md` §7 Ebene 3 ("feindliche
  Bridge ist harmlos") — der Bridge-Plan referenziert es nur noch, enthält keine Prüfsummen-Arbeit
  selbst (Nutzer-Anweisung 2026-12-22).
- Ohne Bridge vollen Wert: der heutige Browser-Weg bekommt die Prüfung sofort (M2) — die
  Verifikations-Kette ist dann HTTPS + Pin-Hash + version.txt/Sprachabgleich.
