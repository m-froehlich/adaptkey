# AdaptKey — Plan: Anbindung der Download-Bridge

**Status: FERTIG (2026-12-28) — M1 und M2 mit 1.6.24, M3 (Hinweis-Karte) mit 1.6.31, alles am Gerät bestätigt (§10). Fetchling 1.0.0 ist veröffentlicht, der Aufnahmeantrag bei F-Droid ist gemergt.**

Origin: Nutzer-Diskussionen (2026-12-22 und 2026-12-27). Die Bridge selbst ist ein eigenes, neutrales Projekt: **Fetchling**
(`de.froehlichmedia.fetchling`, Repo `../fetchling`). Contract, Rückfrage, Netz-Regeln und Strict-Mode stehen dort im Plan
`fetchling-app.md`. Dieser Plan enthält nur noch, was AdaptKey für die Anbindung braucht.

---

## 1. Ausgangslage

- Sprachpaket- und Modell-Bezug heute: Download im Browser, Import über den Single-File-Picker (Spec §30). Auf
  Android-Go-Geräten (die E14-Klasse aus GitHub issue #40) und beim ~378-MB-Modell ist das praktisch unbenutzbar.
- Die App hat KEINE `INTERNET`-Permission; das bleibt unantastbar. Die Anbindung braucht sie nicht: sie spricht nur IPC
  (Intent öffnen, Stream lesen), keine Sockets.
- Die Bridge ist reiner Komfort, kein Muss.

## 2. Das Versprechen ist zweistufig

- **Stufe 1 (OS-erzwungen, absolut):** ohne `INTERNET`-Permission kann die App keine eigene Netzverbindung aufmachen.
  Mechanisch prüfbar am Merged Manifest. Diese Stufe wird durch den gesamten Plan nicht berührt.
- **Stufe 2 (nur Code-Audit):** Delegate-Kanäle. `ACTION_VIEW` mit einer URL, die Daten trägt, schickt sie durch den Browser
  des Nutzers; kein OS-Mechanismus verbietet das. Der Plan macht das auditierbar, nicht unmöglich.
- **Der dokumentierte Satz** (in den Spec-Absatz bei Umsetzung): "AdaptKey öffnet nur fest eingebaute Adressen; getippte
  Wörter stehen nie im Link." Browser-Fallback und Wortspende (D-693) bleiben: letztere öffnet das GitHub-Formular mit
  Sprache und Version als Parametern, die Wörter selbst gehen nur über die Zwischenablage und werden vom Nutzer eingefügt.

## 3. Die Vertrauenswurzel liegt in AdaptKey

- Die Bridge gilt als FEINDLICHER Akteur. Es wird nie darauf gebaut, dass sie sich korrekt verhält, nur darauf, dass ihr
  Fehlverhalten AdaptKeys Daten nicht erreichen kann.
- Alle ausgehenden URLs liegen in der zentralen Registry im APK, jeder Download mit SHA-256 (Arbeit von
  `catalog-checksum-verification.md`). Eine Registry in der Bridge könnte eine manipulierte Bridge fälschen.
- Ablauf: Registry-Eintrag (URL) → Bridge → Stream → Prüfsumme in AdaptKey → die bestehenden Inhaltsprüfungen
  (`version.txt`-Version, Sprach-Abgleich aus D-386-followup, `LanguagePackInstaller`) → Import.
- **Keine Signaturprüfung der Bridge (Nutzer-Entscheid 2026-12-27, ersetzt den vom 2026-12-22):** geprüft wird allein der
  Inhalt; damit ist jede konforme Implementierung gleichwertig sicher, auch eine unbekannte.
- Community-Packs ohne Prüfsumme behalten das heutige Transport-Vertrauen (D-308-Spannung;
  `catalog-checksum-verification.md` §3).

## 4. Discovery

- PackageManager-Query auf den Action-String des Contracts, mit `<queries>` im Manifest. Sonst bleibt das Manifest
  unverändert: keine `INTERNET`-Permission, keine neuen exportierten Komponenten.
- Bei mehreren installierten Implementierungen: Auswahldialog.
- **Vorlage:** die AIDL-Dateien aus `../fetchling/contract/aidl` unverändert, `BridgeClient` und `PartialFile` aus
  `../fetchling/demo` angepasst. Beides ist Apache-2.0 und bekommt seinen Eintrag in `THIRD-PARTY-LICENSES.md`.

## 5. Oberfläche und Ablauf

- **Optionalität als Dauerprinzip (Nutzer-Grundsatz 2026-12-22/23):** mit Bridge wird die Download/Import-Dualität der
  Sprachpaket-Seite zu EINEM "Beziehen"-Button pro Reihe (Modell-Seite analog); ohne Bridge bleibt der heutige
  Browser+Import-Weg unverändert. "Wer dem Browser mehr vertraut als der Bridge, lässt die Bridge weg und arbeitet wie
  bisher." Der Fallback ist Pflicht und wird nie abgebaut; wie deutlich AdaptKey auf die Bridge hinweist, ist eine Frage der
  Präsentation, NIEMALS der Fähigkeit.
- **Hinweis auf die Bridge (2026-12-27):** wer sie brauchen kann, soll von ihr erfahren; wer sie nicht will, wird nicht
  weiter behelligt.
  - Die Karte wartet NICHT darauf, dass Fetchling bei F-Droid sichtbar ist (Nutzer-Entscheid 2026-12-28, ersetzt den vom Vortag): F-Droid
    veröffentlicht alles aus einem Durchlauf gemeinsam, und der Aufnahmeantrag ist gemergt. Ein danach getaggtes AdaptKey erscheint
    dort also nicht vor Fetchling. In Kauf genommen: wer die Version direkt von GitHub lädt, trifft kurzzeitig auf eine leere Seite,
    und wenn der Build von Fetchling bei F-Droid scheitert, auch länger.
  - Eine Karte oben auf der Sprachpaket- und der Modell-Seite, solange keine Bridge installiert ist. Dort landet jeder,
    der lädt oder aktualisiert, auch aus dem Onboarding und über den Update-Marker der Leertaste. Sinngemäß: "Laden mit
    einem Tipp: Die optionale App Fetchling holt Sprachpakete für AdaptKey. AdaptKey selbst bleibt ohne Internetzugriff."
  - "Ansehen" öffnet die F-Droid-Seite von Fetchling (feste Adresse aus der Registry). "Nein, danke" blendet die Karte auf
    BEIDEN Seiten dauerhaft aus (ein gemeinsames Flag, Präzedenz `WordDonation.decline`).
  - Danach bleibt nur eine unauffällige Zeile in den Einstellungen. Die Discovery läuft unabhängig vom Flag: wer ablehnt
    und die Bridge später doch installiert, bekommt den Beziehen-Button.
  - Bewusst KEIN eigener Onboarding-Schritt und KEIN Tipp in der Vorschlagsleiste: es darf nie so wirken, als bräuchte
    AdaptKey zwei Apps.
- **Fluss:** "Beziehen" → Discovery → Anfrage an die Bridge → Rückfrage in der Bridge, sofern AdaptKey dort nicht schon
  dauerhaft erlaubt ist → Stream → Prüfsumme → bestehende Import-Pipeline. Die 60-s-Aufräumaktion (D-386) trifft hier nichts,
  weil nichts im Download-Ordner landet.
- **Der Download gehört nicht der Seite:** er läuft in einem Objekt, das der ganze Prozess teilt, und die Seite meldet sich dort nur an.
  Drehen, Verlassen und Wiederöffnen der Seite brechen ihn nicht ab; nur die Rückfrage der Bridge braucht eine sichtbare Seite.
- **Fortsetzen:** die Teildatei liegt in AdaptKeys privatem Speicher, und zwar unter `noBackupFilesDir`: den Cache darf Android
  jederzeit leeren, und ins Backup gehört sie nicht. Sie heißt nach ihrer Prüfsumme, damit nach einem App-Update nie die Teildatei
  einer anderen Fassung fortgesetzt wird; Teildateien, zu denen kein Eintrag der Registry mehr gehört, werden gelöscht. Der nächste Versuch fragt ab ihrem Ende an. Beginnt der
  Stream laut Antwort bei 0, wird der Teil verworfen. Die Prüfsumme gilt der ganzen Datei; passt sie nicht, wird die Teildatei
  gelöscht.
- **Falsche Prüfsumme über die Bridge: immer hart ablehnen** (Nutzer-Entscheid 2026-12-28). Das "Trotzdem importieren" aus
  `catalog-checksum-verification.md` gibt es nur beim Import von Hand.
- **Modell verschieben statt kopieren:** die fertige Teildatei wird umbenannt. Eine Kopie wie beim Import von Hand bräuchte
  vorübergehend rund 760 MB.
- **Strict Mode:** HuggingFace leitet auf eine signierte Adresse mit Parametern um, die Fetchling im Strict Mode mit
  `STATUS_BLOCKED` ablehnt (geprüft 2026-12-28). Er ist ab Werk aus. Bei `STATUS_BLOCKED` nennt die Meldung ihn als mögliche Ursache
  und bietet den Browser-Weg an. Die Sprachpakete liefert GitHub ohne Umleitung aus.
- **Einfrieren im Hintergrund (Gerätebefund Fetchling, Pixel 9a, Android 17, 2026-12-27):** Android friert eine App rund 70 s nach
  dem Verlassen ein; sie liest den Stream dann nicht mehr, und nach einigen Minuten gibt der Server auf. AdaptKey sollte davon
  verschont bleiben, solange es die aktive Tastatur ist, weil das System dann an seinen Service gebunden ist (am Gerät prüfen).
  Ist es das nicht, etwa beim Einrichten, fängt das Fortsetzen den Abbruch auf.
- **Degradation pro Versuch, nicht per Screen:** der Fluss fällt auch UNTERWEGS zurück (Bridge zwischendurch deinstalliert,
  Anfrage abgelehnt, Prozess stirbt): Meldung und nahtloser Übergang in den heutigen Weg, nie eine Sackgasse.
- **Import bleibt Nebenweg, auch mit Bridge:** für PC-Übertragung, Archive von Drittanbieter-Hosts (Community-Packs) und die
  D-308-out-of-band-Revisionen ungepinnter Packs.

## 6. Audit-Pins

- Unit-Test: die an die Bridge übergebene URL stammt WÖRTLICH aus der Registry (kein dynamischer Bau, keine Extras), im Stil
  der gepinnten Intent-Tests (`ImportPickerIntentRoboTest`-Präzedenz).
- Registry-Konsolidierung, URL-Hygiene (https, parameter-frei, ohne userinfo) und der Quell-Scan sind Arbeit von
  `catalog-checksum-verification.md`.
- Dokumentierte Prüfkriterien (README/Spec-Absatz): `ACTION_VIEW` mit http(s)-Uri nur mit Adressen aus der Registry
  (Browser-Fallback, Wortspende-Formular D-693, F-Droid-Seite von Fetchling); keine `INTERNET`-Permission; reproduzierbarer
  Build (D-659/D-660-Linie).

## 7. Beweis-Hierarchie (so ist das Versprechen dann dokumentiert)

1. Keine `INTERNET`-Permission: mechanisch prüfbar, OS-erzwungen.
2. Einbahn-Contract: pull-only, GET-only, https-only; kein Pfad zu AdaptKey-Daten existiert. Die Bridge MUSS nicht
   vertrauenswürdig sein.
3. Prüfsummen: Integrität unabhängig vom Transport und von jeder Implementierung.
4. Rückfrage in der Bridge, widerrufbare Erlaubnis, Deinstallierbarkeit: Transparenz und Komfort, explizit NICHT
   Sicherheitsgrenze.

Dazu die Stufe-2-Disziplin als dokumentierte Regel mit Audit-Pins (§6).

## 8. Meilensteine

- **M1 — Anbindung:** Discovery, Beziehen-Fluss mit Fortsetzen und Fallback, Audit-Pins. GERÄT-Verifikation:
  Pack-Import und das 378-MB-Modell über Fetchling, Prüfsummen-Kette, Abbruch und Fortsetzen, Prozess-Death-Verhalten nach
  D-663-Präzedenz.
- **M2 — Dokumentation:** Spec-Absatz in §30 (mit M1 erledigt).
- **M3 — Hinweis-Karte:** Karte, Zeile in den Einstellungen und die F-Droid-Adresse in der Registry, ohne auf die Listung von Fetchling
  zu warten (§5). Dazu ein Satz in der Feature-Overview und einer im README, weil auch sie auf Fetchling verweisen.

## 9. Abweichungen bei der Umsetzung

- **"Beziehen" entfällt, wo es nichts zu holen gibt:** bei einem aktuellen Sprachpaket und einem funktionierenden Modell. Die Bridge
  brächte nur dieselbe Datei noch einmal.
- **Packs ohne Prüfsumme gehen nie über die Bridge,** sondern behalten den Browser-Weg. Bei einer feindlichen Bridge gäbe es sonst keinen
  Schutz. Zurzeit gibt es kein solches Pack.
- **Immer nur ein Download,** über beide Seiten hinweg. Ein zweiter Versuch bekommt eine Meldung.
- **Teildateien werden nach einer Woche gelöscht,** damit ein aufgegebener Modell-Download nicht dauerhaft Platz belegt.
- **Die Zeile in den Einstellungen steht immer da,** ganz unten unter "Info", nicht erst nach "Nein, danke". Sonst müsste die Suche in den
  Einstellungen einen Eintrag kennen, der mal da ist und mal nicht.
- **Kein eigener Eintrag in der Feature-Overview,** sondern ein Satz bei den Sprachpaketen: nach der Regel in `FeatureCatalog` gehören
  Varianten derselben Funktion in deren Eintrag.

## 10. Gerätetest (1.6.24, 2026-12-28)

- Der Nutzer: "Was ich ausprobiert habe, war erfolgreich."
- **Nachtrag (2026-12-28):** Der Nutzer hat das Thema insgesamt als am Gerät bestätigt gemeldet, auf die Frage, die den folgenden Punkt nannte.
- **Nicht geprüft:** mehr als zwei Minuten im Hintergrund. Beim Nutzer lädt auch das Modell viel schneller. Ob Android AdaptKey als
  aktive Tastatur wirklich nicht einfriert, ist damit offen; das Fortsetzen fängt einen Abbruch auf.
- **Abbrechen in Fetchling** beendet den Download in AdaptKey ohne Meldung, wie das Abbrechen in AdaptKey selbst: der Contract hat für
  beides denselben Status. Der Nutzer findet das in Ordnung. Eine Meldung gibt es nur, wenn die Rückfrage abgelehnt wird.
- **Hinweis-Karte (1.6.31, 2026-12-28):** vom Nutzer am Gerät bestätigt.
