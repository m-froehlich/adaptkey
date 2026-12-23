# AdaptKey — Plan: Download-Bridge als offener Einbahn-Standard

**Status: PLAN (2026-12-22) — Ergebnis der Nutzer-Diskussion vom selben Tag; keine Zeile Code, kein
Spec-Absatz. Das Thema ist bewusst ZWEI Artefakte: (a) eine generische, neutrale, komplett offene
Bridge-App mit offener Schnittstelle — KEIN AdaptKey-Bestandteil, von jedem implementierbar,
(b) die AdaptKey-Integration (Direkt-Bezug-Button + Verifikation). Ein Spec-Absatz in
`doc/books/AdaptKey-Spec.md` entsteht erst, wenn (a) existiert; bis dahin lebt das Versprechen
zweistufig exakt wie in §2 beschrieben. Prüfsummen-Arbeit ist hier bewusst KEINE enthalten — sie
lebt im separaten, vorgezogenen Plan `catalog-checksum-verification.md` (Nutzer-Anweisung
2026-12-22); dieser Plan konsumiert sie nur.**

Origin: Nutzer-Diskussion (2026-12-22). Ausgangspunkt: das Zero-Internet-Versprechen macht die
Pack-/Modell-Installation auf dem Telefon umständlich — Download im Browser, Import per
`ACTION_OPEN_DOCUMENT`-Picker (die D-344/D-386/D-413-Direktlinie, verfeinert durch D-640/D-663),
bei dem ~378-MB-Tier-3-Modell schlicht schmerzhaft. Idee des Nutzers: eine optional installierbare
zweite App stellt NUR eingehende Downloads bereit — streng genommen keine Straße "ins" Internet,
sondern "aus dem Internet". Die Diskussion schärfte zwei Kernpunkte, die dieser Plan festhält:

1. **Das Versprechen ist zweistufig** (§2): OS-erzwungen "keine eigene Verbindung" vs.
   nur-audit-gesichert "keine Delegate-Kanäle". Die Bridge ändert an Stufe 1 nichts (sie bleibt
   mechanisch wahr) und macht Stufe 2 von "verstreuter Disziplin" zu "ein benannter Pfad plus
   Abwesenheit aller anderen" — trivial auditierbar, nicht eliminiert.
2. **Die Sicherheit darf NICHT an der Vertrauenswürdigkeit der Bridge hängen** (§4/§6): mit den
   Katalog-Prüfsummen des SEPARATEN Plans `catalog-checksum-verification.md` (D-680, bridge-
   unabhängig und zur Ausführung zuerst eingeplant) ist jede konforme Implementierung — auch eine
   bösartige — gleichwertig ungefährlich für AdaptKeys Daten. Genau das macht den Standard wirklich
   offen (§3); bis die Prüfsummen landen, stützt die konservative Signatur-Akzeptanz (§6) die
   Integrität der gehosteten Packs.

---

## 1. Ausgangslage

- Sprachpaket- und Modell-Bezug heute: Download in einem beliebigen Browser des Nutzers, Import
  über den Single-File-Picker (Spec §30). Der Weg ist funktionstüchtig, aber auf Android-Go-Geräten
  (die E14-Klasse aus GitHub issue #40) und bei großen Dateien (Tier-3-Modell, ~378 MB) praktisch
  unbenutzbar.
- Die App hat KEINE `INTERNET`-Permission und keine exportierten Komponenten — das bleibt in diesem
  Plan unantastbar. Die Bridge-Klient-Seite braucht beides nicht: sie spricht nur IPC (Intent
  öffnen, Stream lesen), keine Sockets.
- Alternative heute (bleibt Fallback, §7): Download auf dem PC, Datei rüberkopieren, Import. Die
  Bridge ist also reine Zugewinngewinnung an Komfort — kein Muss für die Sicherheit.

## 2. Threat Model — das Versprechen ist zweistufig

- **Stufe 1 (OS-erzwungen, absolut):** Ohne `INTERNET`-Permission kann die App keine eigene
  Netzverbindung aufmachen. Mechanisch prüfbar am Merged Manifest (apkanalyzer, F-Droid-Metadata),
  ohne Vertrauen in den Herausgeber. Diese Stufe wird durch den gesamten Plan nicht berührt.
- **Stufe 2 (nur Code-Audit):** Delegate-Kanäle. `ACTION_VIEW` mit einer URL, deren Query-String
  Daten trägt, schickt Daten durch den Browser des Nutzers — KEIN OS-Mechanismus verbietet das.
  Sichtbar ist das Ereignis (aus einer laufenden IME poppt ein Browser-Fenster auf), unsichtbar ist
  die Exfiltration (Daten in der URL erkennt kein normaler Nutzer). Stille Kanäle (exportierte
  Services von Play Services & Co.) sind auf gepatchten Geräten praktisch unzuverlässig; realistisch
  ist Delegate = sichtbarer Browser-Aufruf.
- **Konsequenz der Zweistufigkeit:** Stufe 1 ist Beweis, Stufe 2 ist Disziplin. Der Plan
  dokumentiert Stufe 2 als explizite Architekturregel ("der einzige Internet-Ausgang von AdaptKey
  ist der Bridge-Contract") und macht ihre Prüfung durch die Audit-Pins aus §7 billig: ein
  Muster-Suche-Check über einen reproduzierbaren Build (die D-659/D-660-Linie), kein App-weites
  Review.
- **Grundregel für die Bridge selbst:** Sie wird als FEINDLICHER Akteur entworfen. Es wird nie
  darauf gebaut, dass sie sich korrekt verhält — nur darauf, dass ihr Fehlverhalten AdaptKeys Daten
  nicht erreichen kann (§4, §11).

## 3. Die zwei Artefakte

**(a) Die generische Bridge (eigenes, neutrales Projekt).** Kein AdaptKey-Name, keine AdaptKey-
Schnittstellenspezifika. Ein offener Standard: Contract-Spec (§5) + Referenz-Implementation
(eine Activity, ein Service/Provider, winzig genug für Einzelaudit) + Conformance-Beschreibung.
Jede andere App darf die Schnittstelle erfüllen; jede andere netzlose App darf sie nutzen
(E-Mail-Clients ohne Netz, Launcher, Notiz-Apps — dieselbe Beweisfigur). Das Audit-Kapital entsteht
dezentral: jede dritte App mit Eigeninteresse an einer korrekten Referenz-Implementation trägt es
außerhalb dieses Projekts. Eine proprietäre Bridge wäre dagegen per Definition nur ihr eigener
Audit-Gegenstand UND der natürliche Supply-Chain-Angriffspunkt.

**(b) Die AdaptKey-Integration.** Direkt-Bezug-Button statt der heutigen Download/Import-Dualität
(§7), die URL-Registry-Pins (§7; die Registry-Konsolidierung selbst fährt
`catalog-checksum-verification.md`).

**Ausblick (bewusst generisch halten):** Android hat die Netz-Permission-Granularität seit Jahren
nicht angerührt (`INTERNET` bleibt all-or-nothing, "nur eingehend" existiert nicht). Falls das je
kommt, ist der Contract die Migrationsnaht: nur die Discovery (§6) wird ersetzt, AdaptKeys Kernauf-
gaben (Registry, Verifikation, Audit) bleiben unverändert.

## 4. Die URL-Registry — die Vertrauenswurzel liegt in AdaptKey

- Die URLs existieren heute verteilt: der Sprachpaket-Katalog
  (`app/src/main/kotlin/de/froehlichmedia/adaptkey/dictionary/LanguagePackCatalog.kt`, kompiliert
  ins APK, D-280/D-307-Modell) UND die Modell-URL in `Tier3ModelActivity`. Der separate Plan
  `catalog-checksum-verification.md` konsolidiert alle ausgehenden URLs in EINE zentrale
  Download-URL-Registry und pinnt jeden Eintrag per SHA-256; die Prüfsummen-PRÜFUNG passiert
  dabei AUSSCHLIESSLICH in AdaptKey (Hash über den Stream, Vergleich gegen den Pin) — die Bridge
  ist dafür weder zuständig noch vertrauenswürdig genug (Nutzer-Klarstellung 2026-12-22).
- **Warum die Registry NICHT in der Bridge liegt:** eine Bridge-seitige Quelle könnte eine
  manipulierte Bridge fälschen — die Vertrauensfrage käme zurück. Die Autorität der Registry kommt
  genau daher, dass sie im auditierten APK sitzt: keine neue Komponente, kein neues Vertrauen. Die
  Bridge bleibt dadurch vollständig generisch und adaptkey-blind; sie erhält nur `{url}` und
  liefert einen Stream.
- Ablauf: Registry-Eintrag (URL) → Bridge-GET → Stream → Verifikation in AdaptKey (Prüfsummen
  gemäß `catalog-checksum-verification.md`, danach die bestehenden Inhaltsprüfungen:
  `version.txt`-Version, Sprach-Abgleich aus D-386-followup, `LanguagePackInstaller`) → Import.
  Eine bösartige Bridge kann an keiner Stelle dieser Kette durchreichen.

## 5. Der Contract (Entwurf der Schnittstellenspezifikation)

- **Transport:** bound Service mit AIDL oder ein read-only ContentProvider — Referenz-Implementation
  entscheidet M1; `ParcelFileDescriptor`-Streaming für große Dateien ist Pflicht (das 378-MB-Modell).
- **Request:** genau EIN String, die URL. GET-only, https-only, kein POST, keine Auth-/Cookie-
  Features, kein Bridge-eigener Content-Cache auf Disk (geladenes Material lagert nicht in der
  Bridge). Header-Minimum, keine Identitäts-Extras.
- **Response:** Stream (`ParcelFileDescriptor`) oder definierte Fehlercodes (offline, abgebrochen,
  Policy-Verweigerung).
- **Echte Aufrufer-Identität:** die Bridge liest den anfragenden Aufrufer über Binder
  (`getCallingUid` → PackageManager) — ein Client kann sich nicht verkleiden; der Nutzer-Entwurf
  `{ "AdaptKey", url }` ist damit redundant UND verifizierbar. Die Bridge darf daraus pro-App-
  Protokoll/Policy machen (Consent-Dialog §8).
- **Redirect-Policy (M1-Entscheid, Vorschlag):** max. 5 Hops, durchgehend https, jeder Hop muss die
  URL-Regeln (§9) selbst erfüllen.
- **Was die Bridge lernen darf:** welche URL wann von welcher App geladen wurde — exakt das
  Informationsniveau von Browser+Server beim heutigen Weg. Kein Pfad zu Nutzdaten von AdaptKey
  existiert; der Contract enthält strukturell keinen.

## 6. Discovery: intent-filter statt Broadcast

- Der Nutzer-Entwurf sah einen Broadcast vor ("ist eine Bridge da, wie heißt sie") — **verworfen**:
  Broadcasts sind spoof- und timing-anfällig, und die Antwort-Identität müsste ohnehin per
  PackageManager nachgeprüft werden.
- **Umsetzung:** der Standard definiert einen Action-String (Namespace M0); Bridge-Apps deklarieren
  ihn im Manifest. AdaptKey findet Implementierungen per PackageManager-Query (mit `<queries>` für
  die Paket-Sichtbarkeit ab API 30), prüft deren Signaturen via SigningInfo und wählt. Das ist das
  bewährte Plugin-Discovery-Muster (Vorbild-Argument: SAF/DocumentProvider zeigt, dass generische
  Content-Protokolle mit vielen Implementierungen auf Android funktionieren).
- **Signatur-Pinning ist Präferenz und Konservatismus, NIEMALS die Sicherheitswurzel** (§11): mit
  den Prüfsummen aus `catalog-checksum-verification.md` ist jede konforme Implementierung
  gleichwertig sicher — auch eine unbekannte. Nutzer-Entscheid (2026-12-22): AdaptKey akzeptiert
  zunächst nur eine bekannte Signatur-Menge ("unerwarteter Name/Signatur wird nicht akzeptiert");
  die Codebahn wird so gebaut, dass Öffnung (mehrere Signaturen / jede konforme) eine Datenänderung
  bleibt, keine Architekturänderung. Bei mehreren installierten Bridge-Implementierungen:
  Präferenz-Liste, sonst Auswahldialog.

## 7. AdaptKey-Integration

- **UI — Optionalität als Dauerprinzip (Nutzer-Grundsatz 2026-12-22/23):** die Bridge ist streng
  optional, und beide Wege sind first-class: mit Bridge wird die Download/Import-Dualität der
  Sprachpaket-Seite zu EINEM "Beziehen"-Button pro Reihe (Modell-Seite analog); ohne Bridge bleibt
  der heutige Browser+Import-Weg unverändert — "Wer dem Browser mehr vertraut als der Bridge, lässt
  die Bridge weg und arbeitet wie bisher." Der Fallback ist Pflicht und wird nie abgebaut; eine
  spätere Umwertellung (empfehlender Default, prominenterer Bridge-Weg, Onboarding-Empfehlung,
  wenn der Standard Traktion hat) ist eine Frage der Präsentation, NIEMALS der Fähigkeit.
- **Degradation pro Versuch, nicht per Screen:** die Bridge-Erkennung entscheidet nicht nur beim
  Screen-Aufbau — der Beziehen-Fluss fällt auch UNTERWEGS gracefully zurück (Bridge zwischendurch
  deinstalliert, ein Update bringt plötzlich eine fremde Signatur, der Prozess stirbt): Meldung +
  nahtloser Übergang in den heutigen Weg. Der Fallback darf nie eine Sackgasse sein.
- **Import bleibt Nebenweg, auch mit Bridge:** der manuelle Datei-Import verschwindet nicht hinter
  dem Beziehen-Button (dezentrer zweiter Einstieg), weil er drei legitime Fälle bedient, die die
  Bridge strukturell nie abdeckt: PC-Übertragung, Archive von Drittanbieter-Hosts (Community-Packs)
  und die D-308-out-of-band-Revisionen ungepinnter Packs.
- **Fluss:** "Beziehen" → Discovery → Bridge-Activity öffnet (expliziter Intent, KEINE Daten im
  Intent; Aktivierung bleibt ein sichtbarer Tap in der Bridge, §8) → GET über die Bridge → Stream →
  Prüfsummen-Verifikation (plan `catalog-checksum-verification.md`) → bestehende Import-Pipeline
  (inkl. der D-386-Inhaltsprüfungen; die 60-s-Aufräumaktion D-386 trifft bei diesem Weg nichts,
  weil nichts im Download-Ordner landet).
- **Manifest:** unverändert — keine `INTERNET`-Permission, keine exportierten Komponenten; neu nur
  das `<queries>`-Element für den Bridge-Action-String.
- **Audit-Pins (die Stufe-2-Disziplin maschinell billiger machen):**
  - Unit-Test: die an die Bridge übergebene URL stammt WÖRTLICH aus der zentralen Download-URL-
    Registry (kein dynamischer Bau, keine Extras) — im Stil der gepinnten Intent-Tests
    (`ImportPickerIntentRoboTest`-Präzedenz).
  - Die Registry-Konsolidierung (alle ausgehenden URLs in EINER Datei, inkl. des Mini-LLM-Modells)
    und der URL-Hygiene-Scan sind Arbeit von `catalog-checksum-verification.md` — hier nur die
    Abhängigkeit.
  - Dokumentierte Prüfkriterien (README/Spec-Absatz): keine `ACTION_VIEW`/`ACTION_SEND` mit http(s)-
    Uri außerhalb der Bridge-Klient-Klasse; keine `INTERNET`-Permission; keine exportierten
    Komponenten; reproduzierbarer Build (D-659/D-660-Linie) hält die Kette zu jedem Release. Der
    Nutzer-Punkt (2026-12-22): der Audit-Grep läuft über die GESAMTE App — er wird billig, weil er
    nach der Konsolidierung nur die eine Registry-Datei treffen darf (maschinell: der Scan-Test
    dort).
- **Der dokumentierte Satz** (in den Spec-Absatz bei Umsetzung): "Der einzige Internet-Ausgang von
  AdaptKey ist der Download-Bridge-Contract; kein anderer Delegate-Kanal existiert."

## 8. Bridge-seitige Politik

- **Default inaktiv:** kein `BOOT_COMPLETED`-Receiver, kein WorkManager, keine Alarme, kein
  Sync-Adapter. Der Prozess existiert nur während der Aktivierung — oder gar nicht.
- **5-Minuten-Fenster (Nutzer-Idee, übernommen):** Aktivierung NUR per sichtbaren Tap in der
  Bridge-App — AdaptKey darf die Bridge öffnen, niemals still aktivieren. Während aktiv:
  Foreground Service mit Pflicht-Notification und Countdown, harter Stopp nach 5 Minuten.
  **Einordnung: Transparenz-Schicht, NICHT Sicherheitsgrenze** — die Grenze ist der Einbahn-Contract
  plus Prüfsummen; "inaktiv per Default" verhindert nicht, dass eine manipulierte Version trotzdem
  liefe, kann aber unter dem Contract nichts erreichen.
- **Optionaler Consent-Dialog** (Setting/Variante): pro Request "App X (Binder-verifiziert) möchte
  von host Y laden — erlauben?" — noch transparenter als das Zeitfenster; M1-Entscheid über Default.
- **Netz-Hygiene gegen Delegationsmissbrauch** (die neue Angriffsfläche des generischen Standards:
  eine netzlose App könnte die Bridge für Heimnetz-Scans/Router-UIs nutzen): https-only,
  Blacklist für Loopback/Link-Local/RFC1918-Bereiche, optionales Konsent-Verhalten (siehe oben).

## 9. Strenger Modus: nur URLs ohne GET-Parameter (Nutzer-Idee, 2026-12-22)

- **Was er schließt:** den bequemsten Schmuggel-Pfad über die Bridge — Daten im Query-String
  (`?data=...`). Für die Pack-URLs kostenlos: alle sind ohnehin parameter-frei
  (raw.githubusercontent braucht keine). Die EINE Ausnahme ist die Modell-URL (`?download=true`,
  HuggingFace) — `catalog-checksum-verification.md` streift den Parameter (HF-resolve-URLs
  funktionieren ohne ihn), damit der Strict-Mode auch dort sauber greift.
- **Was er NICHT schließt — zwei ehrliche Grenzen:** (1) URL-Form ist kein Beweis: Pfad-Segmente
  und Subdomains tragen Daten genauso gut (`/log/wort1/wort2`, `daten.host.example`); ein generischer
  Standard kann per Form nicht beweisen "keine Daten drin". (2) Der Browser-Delegate-Kanal (§2)
  läuft gar nicht durch die Bridge — die Regel berührt ihn nicht.
- **Umsetzung zweistufig:** in der Bridge als OPTIONALER Strict-Mode (Setting/Variante) — als
  Default des generischen Standards offen gelassen, weil Hosts mit signierten URLs (presigned S3,
  Azure SAS, Cache-Buster) sonst ausfallen; in AdaptKey als GEPINNTE INVARIANTE: die
  URL-Hygiene-Tests (https, parameter-frei, ohne userinfo) sind Arbeit von
  `catalog-checksum-verification.md` — der eigentliche Beweis bleibt, dass die Bridge die URL
  wörtlich aus der Registry bekommt (§7).

## 10. Was der Standard NICHT löst

- Der `ACTION_VIEW`-Delegate-Kanal bleibt mechanisch möglich; kein Android-Mechanismus verbietet
  Intents an den Browser. Der Standard macht ihn AUDITIERBAR (§2/§7), nicht unmöglich. Ehrlich
  benannt bleibt: Stufe 2 ist dokumentierte Disziplin mit billiger Prüfung.
- Community-Packs ohne Prüfsumme behalten das heutige Transport-Vertrauen (D-308-Spannung;
  `catalog-checksum-verification.md` §3).
- "Von unzähligen geprüft" ist realistisch zu sehen: kleine Utility-Apps bekommen wenig freiwillige
  Audit-Aufmerksamkeit; der Flywheel läuft über Drittanbieter-Eigeninteresse (§3), nicht über Menge.

## 11. Beweis-Hierarchie (so ist das Versprechen dann dokumentiert)

1. Keine `INTERNET`-Permission — mechanisch prüfbar, OS-erzwungen. (Stufe 1, unangetastet)
2. Einbahn-Contract: pull-only, GET-only, https-only; AdaptKey exportiert nichts; kein Pfad zu
   AdaptKey-Daten existiert — die Bridge MUSS nicht vertrauenswürdig sein.
3. Katalog-Prüfsummen: Integrität unabhängig vom Transport und von jeder Implementierung — auch
   eine bösartige Bridge schützt die Prüfsummen-Kette nicht aus. (Arbeit:
   `catalog-checksum-verification.md` — Vorbedingung für diese Ebene; bis dahin stützt Ebene 2
   plus die Signatur-Konservatismus-Präferenz die Integrität der gehosteten Packs.)
4. 5-Minuten-Fenster, Consent-Dialog, Deinstallierbarkeit: Transparenz und Komfort, explizit NICHT
   Sicherheitsgrenze.
Dazu die Stufe-2-Disziplin als dokumentierte Regel mit Audit-Pins (§7).

## 12. Meilensteine

- **M0 — Contract-Freeze:** Namespace/Action-String, AIDL-vs-Provider-Entscheid, Redirect-Policy,
  Strict-Mode-Semantik; Spec-Dokument des Standards (neutral, englisch, eigenes Repo).
- **M1 — Referenz-Implementation:** Bridge-App (Activity + Service/Provider, 5-Minuten-Fenster,
  Strict-Mode-Setting, Consent-Option, Netz-Blacklist), klein genug für Einzelaudit; F-Droid-tauglich.
- **M2 — AdaptKey-Integration:** Discovery, Direkt-Bezug-Fluss mit Fallback, URL-Registry-Pin (§7);
  Vorbedingung: die Prüfsummen-Verifikation aus `catalog-checksum-verification.md` ist gelandet
  (dort M2) — dieses Projekt startet erst danach. GERÄT-Verifikation (Pack-Import und das
  378-MB-Modell über die Bridge, Verifikations-Kette inkl. Prüfsummen, Prozess-Death-Verhalten
  nach D-663-Präzedenz).
- **M3 — Dokumentation:** Spec-Absatz (Spec §30 Erweiterung + Versprechen-Zweistufigkeit),
  Feature-Overview-Eintrag, README-Sätze für beide Projekte.

## 13. Offene Punkte

- Name/Namespace des Standards und des Action-Strings (M0).
- AIDL vs. ContentProvider in der Referenz-Implementation (M0/M1).
- Redirect-Policy-Konkretis (M0, Vorschlag in §5).
- Consent-Dialog: Default an oder aus (M1).
- Signatur-Akzeptanz: nur bekannte Menge (Nutzer-Entscheid, §6) — Revisionspunkt, wann der Standard
  Traktion zeigt; Öffnung ist Datenänderung, keine Architekturänderung.
- Ob AdaptKey bei mehreren Bridge-Implementierungen Auswahldialog oder stille Präferenz zeigt (M2).
