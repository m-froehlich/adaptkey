# AdaptKey — Plan: Feature-Tips Rollout (sechs weitere Tips) + Gesten-Prominenz

**Status: ABGESCHLOSSEN — Umsetzung + Geräteabnahme abgeschlossen (2026-12-05): Code + Unit-Tests
grün (2.133 je Variante), 1.4.26/versionCode 662 als Abschluss-Bump (b35e2607), Device-Glance-APK
vom Nutzer auf dem Gerät bestätigt („Das scheint alles super zu funktionieren. Bitte abhaken.");
Plan nach done/ verschoben, History §627, Progress D-619 RESOLVED. Alle sieben Nutzer-Calls (§4)
wie empfohlen entschieden (2026-12-04); die Nummern D-619–D-628 wurden beim Plan-Commit im
Topics-Buch reserviert (keine Kollision diesmal).**

Origin: Nutzer-Antwort (2026-12-04, nach der D-559-Geräteabnahme „Funktioniert perfekt") — alle
sechs vorgeschlagenen Tips freigegeben (Clipboard-Chips, Emoji-Suche, Nächstes-Wort,
Sprachwechsel D-130, Glide D-516, Tier-3-LLM) **plus** die Zusatzanforderung: „Außerdem müssen die
Gesten wirklich sehr prominent beworben werden. Viele wissen sonst gar nicht, dass sie zur
Verfügung stehen und wie einfach und intuitiv sie die Bedienung machen. Wenn das Onboarding das
leistet, gerne." Der Tip-Kanal (`done/feature-tips.md`) ist die Basis — Maschine, Store,
Reset-Button und Backup-Ausschluss decken neue Ids automatisch ab (Präfix-Filter, `resetAll()`
iteriert den Katalog); diese Runde fügt nur Trigger, Texte und die Gesten-Prominenz hinzu.

---

## 0. Kurzfassung

- **Sechs neue Tips** (D-619–D-624), je einer pro Feature, gleiche Disziplin wie D-559: einmalig,
  Commit-Yield-Budget 2, Takeover mit allen bestehenden Vorrängen, S-06-Yield. Jeder Trigger
  markiert den Moment, in dem das Feature dem Nutzer **zum ersten Mal geholfen hat**.
- **Gesten-Prominenz auf zwei Beinen** (D-625–D-627): ein neuer **Onboarding-Schritt „Gesten"**
  (prominent, für Neunutzer und über das bestehende Replay abrufbar) und eine **Gesten-Tip-Queue**
  für Bestandsinstallationen (die sechs Feature-Tips feuern ereignisgetrieben; Gesten haben kein
  natürliches „erstes Mal"-Ereignis, weil wer sie nutzt, sie kennt — sie werden deshalb
  sequenziell offenbart: **ein Gesten-Tip pro Tastatur-Session**, feste Reihenfolge, bis die Queue
  leer ist).
- **Texte** (D-628): ~18 neue Strings × 32 Locales (6 Feature-Chips, 5 Gesten-Chips, ~7
  Onboarding-Zeilen) via Scratchpad-Skript nach `scratchpad/d559_strings.py`-Muster (byteweise
  CRLF-erhaltende Einfügung, §626-Lektion).
- Aufwand: **realistisch 4–6 Sessions** (§7).

## 1. Motivation

D-559 hat gezeigt, dass der Kanal funktioniert (Geräteabnahme „Funktioniert perfekt"). Der
Mechanismus ist generisch, also ist jeder weitere Tip jetzt eine Zeile Trigger + ein String-Satz —
die Marginalkosten sind klein, der Erkenntnisgewinn („die App kann DAS auch?") groß. Die Gesten
sind der Sonderfall, der den Kanal nicht direkt bedienen kann: **wer eine Geste nutzt, kennt sie
schon** — ein „erstes Mal"-Ereignis existiert nicht. Sie brauchen stattdessen eine beworbene
Bekanntmachung (Onboarding) und für Bestandsinstallationen eine geplante Offenbarung (Queue).

## 2. Verified current state (Symbole statt Zeilennummern — vor dem Anfassen re-lokalisieren)

- **Basis**: der D-559-Kanal — `onboarding/FeatureTips` (Maschine, ein aktiver Tip, Budget 2),
  `FeatureTipStore` (Präfix `feature_tip_shown_`, Backup-Ausschluss, `resetAll()` iteriert
  `FeatureTipId.entries`), Arming-Seite `maybeArmAutocorrectTip` (Muster: Flag frisch lesen →
  `arm()` → `markShown()`), Injektion in `showSuggestions()` **und** `showNextWordPredictions()`,
  Yield an `showsVerbatimChip`. Ein neuer Tip = `FeatureTipId`-Eintrag + Arming-Helper + Trigger-
  Aufruf + String. **Kein Mechanismus-Code ändert sich** außer der Queue in D-627.
- **Clipboard-Chips**: `buildClipboardChips()` (D-36/D-266, Dienst ~Zeile 2920:
  `clipboardPeekAvailable = buildClipboardChips() != null`) — die Chips werden **direkt** gepusht
  (D-36-Form, nie durch `showSuggestions()`), samt 🗑/📋-Buttons neben der Leiste. Ein Arming beim
  ersten Chip-Push kann den Chip-Moment selbst nie überdecken, weil der Tip-Injektor nur an der
  ordentlichen Pipeline hängt — die Meldung erscheint erst beim nächsten ordentlichen Refresh,
  also *nach* dem beobachteten Chip-Moment (gewollt: erst sehen, dann erklärt bekommen).
- **Emoji-Suche**: Erfassungs-Mode via `enterEmojiSearch()` (D-317; Oberfläche → LETTERS,
  Cancel-Button, space/cursor/glide weggeplant); Ergebnis-Tap = `EMOJI_SEARCH_RESULT`-Zweig in
  `onSuggestionClicked` → `commitEmoji(item.word)` + `exitEmojiSearch()`. Der Einstieg in den
  Suchmodus erfolgt aus dem Emoji-Panel (Katalog f35 „Search the emoji panel by typing") — der
  exakte Einstiegsort wird beim Umsetzen gegen den realen Pfad geprüft, bevor der Tip-Text final
  formuliert wird.
- **Nächstes-Wort**: `showNextWordPredictions` (D-43) füllt die Leiste bei leerem Composing; die
  Annahme läuft durch denselben `NORMAL`-Zweig von `onSuggestionClicked`, der schon an
  `composing.isNotEmpty()` verzweigt (D-440-followup) — ein Tap bei leerem Composing ist
  definitionsgemäß eine Vorhersage-/Muster-Annahme (Zeit „Uhr" D-410 und „km/h" D-376 nutzen
  denselben Weg; das ist gewollt Teil dieses Tips).
- **Sprachpromotion**: `trackSustainedLanguageUsage` (D-130) — nach
  `settings.sustainedLanguageSwitchThreshold` auf dieselbe Fremdsprache folgenden Commits wechselt
  die Sprache mit Fade + Toast (`languageLabel(activeLanguage)`) und `clearSuggestions()`.
- **Glide**: Opt-in (`d516_glide_typing`, default aus — ohne Opt-in feuert kein Tip, korrekt).
  Der Commit-Lauf: Release löst zu `glidePendingCommit` auf (D-536: „deliberately left the word
  uncommitted — a correctable composing preview"), das Wort landet dann über den Delimiter im
  `finalizeAndCommit` oder per `GLIDE_CANDIDATE`-Tap (D-536-Zweig). Arming-Ort: dort, wo der
  Strich **erfolgreich aufgelöst** wurde (`finishGlideSession` mit `glidePendingCommit != null`)
  — genau der „mein Wisch hat funktioniert"-Moment, unabhängig vom späteren Commit-Weg.
- **Tier-3**: `applyTier3Outcome` (D-317-Verwandte: das Refine-Ereignis der ordentlichen Pipeline)
  speichert `lastTier3Result`/`lastCapProposal`. **Wichtig:** `Suggestion` trägt **keine**
  Herkunft — ein „der getippte Chip kam vom LLM" ist ohne Schema-Erweiterung nicht erkennbar.
  Der Trigger ist deshalb das erste **erfolgreiche Refine** (nicht-leere Suggestions) mit
  **echtem** Backend (kein `NoopTier3Provider` — D-317-Familie; die Aktivierung steckt in
  `Tier3Activation`/`Tier3Orchestrator`). Existenz-Teaching statt Akzeptanz-Teaching, ehrlich und
  ohne Mechanismus-Erweiterung. Ohne importiertes Modell feuert der Tip nie (korrekt).
- **Onboarding**: `OnboardingStep` = WELCOME → LANGUAGE_SELECTION → MODEL_IMPORT → CALIBRATION
  (`Onboarding.STEPS`), Panel `OnboardingView` (LinearLayout, pro Schritt Titel/Body/Action-Button,
  Callbacks an den Service), Replay über den `onboarding_replay`-Preference-Handler. Ein neuer
  Schritt = Enum-Eintrag + Render-Zweig + Strings. **Reicht allein nicht**: Bestandsinstallationen
  sehen das Panel nie wieder — daher D-626.
- **Gesten-Inventar** (Katalog-Verweise): f08 „Swipe between letters and symbols" (D-19 Feld-Swipe),
  f09 „Space-bar language switch" (G-01), f10 „Swipe to delete a whole word" (G-02), f11 „Swipe
  down to dismiss" (G-03), f36 „Precise cursor and selection control" (D-401 Space halten), dazu
  f26 (Swipe up extra row), f12 (Chip in den Mülleimer), f33/f34 (Caps-Tricks über Shift).
  Kandidaten für Prominenz sind die fünf Alltags-Gesten f08/f09/f10/f11/f36; die Caps-Tricks und
  f12 bleiben Katalog/Onboarding-Zusatzzeile, keine eigenen Tips (zu selten, zu spezifisch).
- **Übersetzungen**: `UiLocaleConsistencyTest` erzwingt Parität; Skript-Muster
  `scratchpad/d559_strings.py` (byteweise, CRLF-erhaltend, `values-night` ausgenommen).
- **Nummern**: höchste vergebene Nummer D-618; dieser Plan belegt D-619–D-628.

## 3. Entwurf

### D-619 Tip CLIPBOARD_CHIPS

- Trigger: der erste Push von Clipboard-Chips (D-36/D-266-Pfad, `buildClipboardChips() != null`).
  Arming dort, Anzeige automatisch erst beim nächsten ordentlichen Refresh — der Nutzer hat den
  Chip-Moment gerade gesehen und bekommt ihn jetzt erklärt (siehe §2: ein Takeover kann den Chip-
  Moment selbst nicht überdecken, weil Clipboard direkt pusht).
- Chip-Text (statisch, ohne Platzhalter — das Clipboard-Preview ist zu lang für die Leiste):
  DE „✨ Etwas kopiert? Dein Text sitzt als Chip in der Leiste — tippen fügt ihn ein."
- Nutzer-Call 1: „beim ersten **Zeigen** armieren (Empfehlung — Existenz-Teaching)" vs. „beim
  ersten **Antippen**" (risikiert, dass er nie feuert, wenn niemand tippt).

### D-620 Tip EMOJI_SEARCH

- Trigger: der erste Emoji-Suchergebnis-Commit (`EMOJI_SEARCH_RESULT`-Zweig → `commitEmoji`) —
  der Beweis des Werts, nicht bloß das Betreten des Modus.
- Chip-Text: DE „✨ Emojis lassen sich per Name suchen — probier es im Emoji-Panel"; finaler
  Text wird beim Umsetzen gegen den realen Einstiegspfad formuliert (Nutzer-Call 2).

### D-621 Tip NEXTWORD_ACCEPT

- Trigger: der erste `NORMAL`-Chip-Tap bei leerem Composing in `onSuggestionClicked` (die
  Vorhersagen-/Zeit-/SpeedUnit-Annahme). 
- Chip-Text: DE „✨ Die Leiste schlägt dein nächstes Wort vor — tippen genügt."

### D-622 Tip LANGUAGE_PROMOTION

- Trigger: die erste D-130-Sustained-Promotion in `trackSustainedLanguageUsage` (nach dem
  Sprachwechsel, neben dem bestehenden Toast — der Toast bleibt, Nutzer-Call 3).
- Chip-Text (mit Platzhalter = `languageLabel`): DE „✨ Ab jetzt %1$s — AdaptKey ist dem
  Sprachwechsel gefolgt; auf der Leertaste wischen wechselt manuell." (lehrt nebenbei G-01.)

### D-623 Tip GLIDE

- Trigger: die erste erfolgreich aufgelöste Glide-Geste (`finishGlideSession` mit
  `glidePendingCommit != null`). Nur mit aktivem Opt-in erreichbar — ohne Aktivierung feuert nie.
- Chip-Text: DE „✨ Das war Glide: ein Wisch über die Buchstaben, ein Wort."

### D-624 Tip TIER3_REFINE

- Trigger: das erste nicht-leere Refine-Ergebnis (`applyTier3Outcome`) mit echtem Backend
  (kein `NoopTier3Provider`). Kein Schema-Zug (`Suggestion` bleibt herkunftsfrei).
- Chip-Text: DE „✨ Das Mini-Sprachmodell rät jetzt mit — mehr Treffer in der Leiste."

### D-625 Onboarding-Schritt „Gesten"

- `OnboardingStep.GESTURES` zwischen LANGUAGE_SELECTION und MODEL_IMPORT (Nutzer-Call 6): Titel
  „Wisch, wisch — die Gesten", Body = fünf Zeilen (f08 Feld-Swipe Seitenwechsel, f10 ⌫-Swipe
  Wort löschen, f36 Leertaste halten Cursor/Auswahl, f09 Leertaste wischen Sprache, f11 nach
  unten wischen ausblenden) + eine dezente Zusatzzeile (f26 Extra-Row, f12 Chip in den Mülleimer,
  f33/f34 Caps-Tricks: „mehr steht auf der Was-AdaptKey-alles-Kann-Seite").
- Für Neunutzer prominent; für Bestandsinstallationen über den bestehenden
  `onboarding_replay`-Eintrag abrufbar. **Reicht allein nicht** (Bestandsnutzer sehen das Panel
  nicht wieder) — dafür ist D-626 da.

### D-626 Gesture-Tip-Queue für Bestandsinstallationen

- Feste Reihenfolge (Nutzer-Call 4, Vorschlag): 1. Feld-Swipe (Seitenwechsel), 2. ⌫-Swipe
  (Wort löschen), 3. Leertaste halten (Cursor), 4. Leertaste wischen (Sprache), 5. nach unten
  wischen (ausblenden). Je Gesten ein eigener `FeatureTipId`-Eintrag (`GESTURE_PAGE_SWIPE`,
  `GESTURE_WORD_DELETE`, `GESTURE_CURSOR_CONTROL`, `GESTURE_LANGUAGE_SWIPE`,
  `GESTURE_DISMISS`) — der Store ist darauf ausgelegt (`feature_tip_shown_<id>`).
- Die Queue lebt im Service: beim Start aus dem Store abgeleitet (alle Gesten-Ids ohne
  „shown"-Flag, in fester Reihenfolge); kein neuer Persistenz-Schlüssel.

### D-627 Queue-Mechanik (einzige Mechanismus-Erweiterung)

- Arming-Regel: in einer **neuen Tastatur-Session** (Service-Instanz) darf der Kopf der Queue beim
  ersten Commit nach einer Gnadenfrist armieren (Vorschlag: 10 Commits, Konstante), aber nur,
  wenn kein anderer Tip aktiv ist (`arm()` verweigert ohnehin) und kein dedizierter Takeover
  läuft (die bestehenden Gates schützen das schon). Nach dem Arming rückt die Queue einen
  Schritt vor; Gesten-Flags werden wie gehabt beim Anzeigen persistiert.
- Pacing (Nutzer-Call 5): **ein Gesten-Tip pro Session** (Empfehlung — natürlich ruhig, Sessions
  enden täglich) vs. „alle N Commits" vs. „max. ein Tip pro Kalendertag" (Timestamp im Store).
  Keine Back-to-Back-Takeovers: nach einem Gesten-Tip ist bis zur nächsten Session Ruhe.
- Die sechs Ereignis-Tips (D-619–D-624) haben absoluten Vorrang vor der Queue: solange ein
  Ereignis-Tip aktiv ist, rückt die Queue nicht; ein verpasster Session-Slot verfällt einfach.

### D-628 Strings (32 Locales)

~18 neue Strings: 6 Feature-Chips (davon 1 mit `%1$s` = Sprachname), 5 Gesten-Chips, ~7
Onboarding-Zeilen (Titel, 5 Gesten-Zeilen, Zusatzzeile). Scratchpad-Skript
`scratchpad/d619_strings.py` nach dem D-559-Muster (byteweise CRLF-erhaltend,
Locale-Abdeckung gegen die realen Verzeichnisse geprüft). DE-Entwürfe stehen je Decision;
Englisch als Referenz, die restlichen 30 Locales als sorgfältige AI-Entwürfe
(D-478/D-506-Präzedenz).

## 4. Offene Nutzer-Calls

| # | Frage | Vorschlag |
|---|---|---|
| 1 | Clipboard-Tip armieren beim ersten Zeigen oder ersten Antippen des Chips? | **Zeigen** — Existenz-Teaching; Antippen feuert nie, wenn niemand tippt. |
| 2 | Emoji-Tip: neutral formulieren („per Name suchen") oder erst den realen Einstiegspfad prüfen und konkret nennen? | Umsetzung prüft den Pfad, Text so konkret wie möglich. |
| 3 | Sprachwechsel: bleibt der D-130-Toast parallel zum Tip? | **Ja** — Toast = sofortiges Feedback, Tip = Erklärung; beim ersten Mal beides zusammen. |
| 4 | Gesten-Reihenfolge in der Queue? | Seitenwechsel → Wort löschen → Cursor → Sprache → Ausblenden (Alltagshäufigkeit). |
| 5 | Queue-Pacing? | **Ein Gesten-Tip pro Session.** |
| 6 | Onboarding-Schritt-Position? | Zwischen Sprachauswahl und Modell-Import. |
| 7 | Eine Runde für alles (Tips + Gesten) oder Splitten? | **Eine Runde**, zwei Meilensteine (M1 Tips, M2 Gesten) — eine gemeinsame Geräterunde. |

## 5. Umsetzungsschritte

1. **M1 — die sechs Tips** (D-619–D-624): sechs `FeatureTipId`-Einträge, sechs Arming-Helper nach
   `maybeArmAutocorrectTip`-Muster, Trigger-Aufrufe an den §2-Stellen. Tier-3-Bestimmung
   „echtes Backend" sauber kapseln (kein `NoopTier3Provider`).
2. **M2 — Gesten-Prominenz** (D-625–D-627): Onboarding-Schritt, Queue im Service, Arm-Regel.
3. **Strings** (D-628): Skript, alle 32 Locales, `UiLocaleConsistencyTest` grün.
4. **Tests**: Queue-Planer als reine Klasse JVM-getestet (Reihenfolge, Kopf-Rücken, verweigert
   bei aktivem Tip, Gnadenfrist); `FeatureTipsTest` bleibt unverändert grün.
5. **Geräterunde** (gemeinsam M1+M2): erster Clipboard-Moment (Chip sehen → Meldung danach),
   Emoji-Ergebnis, Vorhersage-Annahme, Sprachpromotion (mehrsprachig tippen), Glide-Opt-in +
   erster Wisch, Tier-3-Refine (mit Modell), Onboarding-Replay mit neuem Schritt, Queue-Pacing
   über mehrere Sessions, Dark Theme.

## 6. Tests

- Neu: reiner Gesten-Queue-Planer (JVM) — Determinismus der Reihenfolge, Verweigerung bei
  aktivem Tip, Gnadenfrist, Rest-Queue nach Session-Neustart aus den Store-Flags ableitbar.
- `FeatureTipsTest` unverändert grün (Maschine ändert sich nicht — die Queue sitzt im Service).
- `UiLocaleConsistencyTest` über die ~18 neuen Strings.

## 7. Budget

Realistisch **4–6 Sessions**: 2× M1 (sechs Trigger + Texte), 1–2× M2 (Onboarding-Schritt +
Queue), 1× Strings (32 Locales), 0,5–1× Geräterunde. Risiko wie immer im Gefühl (Queue-Pacing,
Tip-Texte), nicht in der Technik — Pacing und Reihenfolge sind Konstanten/Listen.
