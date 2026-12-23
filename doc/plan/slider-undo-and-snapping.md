# AdaptKey — Plan: Settings Slider Undo & Snap Steps

**Status: OPEN — umgesetzt (Runden 1+2, 2026-12-23: Suite 2.746 grün, assembleRelease grün,
Bump 1.5.60/745); die Geräterunde (§7) und der Abschluss-Zug (History/Spec, device-confirmed,
Plan nach done) stehen aus. Zwei implementierte Abweichungen zum Plan, beide im
Progress-Eintrag dokumentiert: §4s `setOnPreferenceLongClickListener` existiert in preference
1.2.1 nicht — die Long-Press-Naht fährt über die eigene Row-Bindung der Slider-Klassen
(`SliderRowLongPress`) — und der 17er-XML-Tausch auf `AdaptSeekBarPreference` fuhr deshalb
schon mit Runde 1 (Capture-only), die Rastung als eigene Runde 2.**

Origin: Nutzeranfrage (2026-12-23) — Slider in den Settings werden durch Wisch-Gesten des
System-Gesture-Balkens versehentlich verstellt (der Wisch, der die App wechseln soll, startet
knapp über der Gesture-Zone und landet auf dem darunter liegenden Slider; eine beherzte
Bewegung verstellt ihn kräftig), und der bisherige Wert ist danach unbekannt. Dazu das
Granularitätsproblem, das sich bei der Quellcode-Prüfung als hart verifiziertes androidx-Fakt
entpuppte: `app:seekBarIncrement` ist in androidx.preference 1.2.1 (Release-Branch,
2026-12-23 gelesen) **keyboard/D-Pad-only** (`setKeyProgressIncrement`) — der Touch-Pfad
nimmt `mMin + progress` roh vom Thumb, jede deklarierte Schrittweite (10/50/5) ist beim
Ziehen also effektiv delta 1. „Nur das XML-Attribut korrigieren“ wäre keine Lösung; die
Rastung muss selbst implementiert werden. Ein Plan für beides (Nutzeranruf: „in einem
erledigen“). Geltungsbereich: **nur Slider** (17 plain + 4 `LabeledSeekBarPreference`-Zeilen
über die vier Screens; Switches sind ihr eigenes Undo, ListPreferences öffnen Dialoge —
Nutzeranruf: „Slider Only“). Visuell gebilligter Mock: `scratchpad/slider-undo-mock.html`
(2026-12-23: „Der Mock sieht phantastisch aus. Genau so machen wir das.“).

Thema: **D-685**.

---

## §0 Das Szenario

Der Nutzer will per Gesten-Wisch die App wechseln. Der Wisch trifft einen Slider; der
 persisted beim Release einen willkürlichen Wert. Der Nutzer merkt es erst später, weiß
weder, welcher Slider es war, noch, wo er stand. Zwei Augenblicke braucht deshalb je einen
Weg: den Moment selbst (Snackbar) und die spätere Rückkehr (Long-Press am Slider).

## §1 Die drei Mechanismen

1. **§2 SettingsChangeHistory** — process-scoped In-Memory-Historie mit Burst-Semantik.
2. **§3 Snackbar** — direkt nach dem Release, plus Resume-Re-Show nach der Rückkehr.
3. **§4 Long-Press-Popup** — „Rückgängig“/„Standard“ am Zeilenanker, für den späten Fall.

Alle drei teilen die Historie; kein permanenter Button, kein Platzverbrauch.

## §2 SettingsChangeHistory (die Historie)

- Process-scoped Singleton, rein im Speicher, **nie persistiert** → nie im Backup (nichts
  zu excluden), stirbt mit dem Prozess — gewollt: Unfälle sind Sekunden alt.
- Pro Key **ein** Eintrag: `startValue` (der persistierte Wert *vor* dem Burst),
  `lastValue`, `firstChangeAt`, `lastChangeAt`.
- **Burst-Semantik (Nutzeranruf 2026-12-23):** mehrere Griffe am selben Key innerhalb
  `SLIDER_BURST_WINDOW_MS` (30 s, benannte Konstante, V4) kollabieren in **einen** Eintrag —
  das Zurücksetzen geht auf den **Startwert des Bursts** (den Stand vor dem *ersten* Griff),
  nie auf ein Zwischenergebnis. Nach Ablauf des Fensters beginnt ein neuer Burst. Ein
  „Standard“-Reset schreibt einen **frischen** Eintrag (Start = Wert vor dem Reset); das
  Undo selbst konsumiert den Eintrag und zeichnet nichts auf.
- **Aufzeichnungs-Naht:** `OnPreferenceChangeListener` an den Slider-*Instanzen* — vergeben
  in `onCreatePreferences` durch einen rekursiven Walk über das inflatierte
  `PreferenceScreen` (`instanceof SeekBarPreference` deckt `AdaptSeekBarPreference` und
  `LabeledSeekBarPreference` ab). Keine handgepflegte Key-Liste, keine zweite Quelle
  (D-301-Disziplin). Der Recorder liest den bisherigen Wert, bevor er `true` zurückgibt.
- **Was nie aufgezeichnet wird** (Nähte verifiziert 2026-12-23): alles, was direkt in die
  SharedPreferences schreibt, durchläuft `callChangeListener` nie — der Backup-Import
  (D-303/D-304), die D-543 keyboard-side Live-Sync-Writes, Kalibrierungs- und
  Migrations-Writes. Undo/Restore selbst läuft unter einem Suppress-Flag.
- **D-508-Profil-Apply (Frage-Runde 2026-12-23: geroutet):** der Apply wird von
  `editor.putInt` (`CalibrationProfile.kt:77-79`) auf den Slider-Instanzen-Pfad
  (`callChangeListener` + persist) umgestellt — er wird als frischer Burst-Eintrag
  aufgezeichnet und ist rückgängig; die sichtbaren Slider resynchronisieren über denselben
  Pfad statt der bisherigen manuellen Nach-Pflege.
- **Backup-Import leert die Historie** — veraltete Einträge würden sonst Prä-Import-Werte
  wiederherstellen.
- Bewusst begrenzt: Tiefe 1 pro Key. Wer zweimal rutscht, hat danach immer noch „Standard“.

## §3 Snackbar — der Moment des Unfalls

- Auslöser: ein aufgezeichneter User-Change persistiert (genau ein Fire pro Release — die
  heutige Persist-on-Release-Konvention, siehe §5). `Snackbar.make` über die Fragment-Liste
  (RecyclerView; kein CoordinatorLayout nötig).
- Text `d685_snackbar_changed` („%1$s geändert: %2$s“), Action `d685_undo` („Rückgängig“)
  → Wiederherstellung des Burst-Starts über denselben `callChangeListener`-Pfad, Eintrag
  konsumiert, Recorder unterdrückt.
- Werttext **mit Einheit** (Frage-Runde 2026-12-23, mockgetreu): „geändert: 410 ms“ /
  „100 %“ / „7 dp“ — eine kleine per-Key-Suffix-Map im Fragment-Companion; ms/%/dp sind
  sprachneutral, nur `d177_pending_blacklist_expiry_days` bekommt eine echte „Tage“-
  Ressource (§6). Die Labeled-Slider zeigen ihre Positionsbeschriftung („Mittel“) statt
  einer Zahl und brauchen kein Suffix. Snackbar und Popup-Menü teilen denselben
  Formatierer.
- **Resume-Re-Show (der eigentliche Unfall-Moment):** der Wisch verlässt die App. In
  `onResume`: wenn der neueste Eintrag unconsumed ist und `lastChangeAt <
  RESHOW_WINDOW_MS` (120 s, benannte Konstante, V4) → dieselbe Snackbar erneut. **Dismiss
  konsumiert nicht** — der Entfernungs-Status stirbt mit der Activity sowieso, der
  Prozess-Eintrag überlebt, die Rückkehr zeigt sie wieder. Konsumiert wird bei: Undo-Tap,
  Burst-Expiry, Backup-Import (leert, §2), Prozess-Tod.
- M3-Optik: Standard-inverse-Surface (im Dark Mode hell auf dunkel — die echte M3-Optik,
  im Mock mit Umschalter illustriert).
- **Der unterste Slider bleibt bedienbar (Nutzeranruf 2026-12-23):** solange die Snackbar
  sichtbar ist, bekommt die Liste ein dynamisches Bottom-Padding in Snackbar-Höhe +
  Gesture-Inset, und die geänderte Zeile wird **nur dann** über die Snackbar hinaus
  gescrollt, wenn sie tatsächlich überdeckt würde (Sichtbarkeitsprüfung gegen die
  Snackbar-Top-Kante; smooth scroll), mit dem existierenden Highlight-Mechanismus
  (`pendingHighlightKey`, die `HIGHLIGHT_*`-Konstanten) als Flash. Padding zurück beim
  Dismiss. Kein Scroll, wenn die Zeile schon frei sichtbar ist — die Snackbar überdeckt
  nie die Zeile, an der soeben geändert wurde.
- Unterkante über der System-Geste: Bottom-Margin = `systemGestures`/`navigationBars`-Inset
  (House-Pattern: `CalibrationActivity.kt:75-77` ff. lesen beide Insets bereits; für die
  Settings-Liste selbst ist das V3).

## §4 Long-Press-Popup — der späte Weg

- `setOnPreferenceLongClickListener` (preference 1.2.1 — verfügbar, kein Upgrade nötig) auf
  jede Slider-Instanz, im selben Walk wie §2 registriert.
- `PopupMenu` am Zeilenanker: beide Slider-Klassen merken sich ihr `itemView` in
  `onBindViewHolder` in einer gemeinsamen schwachen Map (Key → View); Fallback auf die
  Listen-View, wenn die Zeile weggebunden ist.
- Einträge: `d685_menu_undo` („Rückgängig: %s“ — nur sichtbar, wenn ein Eintrag existiert
  und Start ≠ aktueller Wert) und `d685_menu_default` („Standard: %s“ — nur sichtbar, wenn
  der aktuelle Wert ≠ XML-Default).
- **Default-Quelle:** die XML `android:defaultValue`, beim Inflation captured —
  `AdaptSeekBarPreference.onGetDefaultValue` und `LabeledSeekBarPreference` (neuer Accessor
  für das vorhandene `xmlDefaultValue`) registrieren in eine `DefaultRegistry` (Key →
  Default). Die `DEF_*`-Konstanten in `SettingsStore` werden **nicht** konsultiert (D-301:
  das XML bleibt die eine Quelle, keine zweite, die driftet).
- „Standard“ läuft durch denselben `callChangeListener`+persist-Helfer wie das Undo — wird
  als frischer Burst-Eintrag aufgezeichnet (§2); Thumb/Label resynchronisieren.
  `LabeledSeekBarPreference.setIndex(notify = true)` hat die passende Form bereits.

## §5 Rasten — AdaptSeekBarPreference

- Neue Klasse `AdaptSeekBarPreference extends SeekBarPreference` im settings-Paket; die 17
  plain XML-Einträge tauschen nur ihr Tag (mechanisch).
- `onBindViewHolder`: `super`, dann eigener Listener an die SeekBar
  (`androidx.preference.R.id.seekbar`, Wert-Label via
  `androidx.preference.R.id.seekbar_value`):
  - `onProgressChanged` (fromUser, während Tracking): das **Label** zeigt den gerasteten
    Wert live; der Thumb folgt weiter dem Finger (kein Angang).
  - `onStopTrackingTouch`: rasten = `min + round(progress / increment) * increment`,
    geklemmt auf [min, max] (alle heutigen Bereiche teilen sauber; die Klemmung schützt
    künftige); wenn ≠ gespeichert → `callChangeListener` (hier feuert der §2-Recorder —
    genau ein persist pro Release), akzeptiert → Thumb landet auf der Raste + `setValue`
    (persistInt + Label), Veto → Thumb zurück auf den gespeicherten Wert (die
    Library-eigene Veto-Form).
- Keyboard/D-Pad-Inkremente bleiben unverändert wirksam (Library-Pfad).
- **Keine Migration:** gleiche Keys, gleiches `persistInt`, gleiche XML-Defaults;
  SettingsMapper, Suche, UiLocale-Tests unberührt.
- **Einziger Schritt-Inhaltswechsel (Frage-Runde 2026-12-23: entschieden):**
  `c01_backspace_extra` + `c01_shift_extra` 1 → 5 (51 → 11 Rasten; dieselbe
  Gewichtsfamilie wie Komma/Punkt auf 10); die Geräterunde bestätigt die Körnung.
- `LabeledSeekBarPreference`: inhärent grob gerastet (4-5 Positionen), unberührt.
- Raster-Punkte unter der Track (im Mock illustriert): **nicht** Teil des Plans —
  `AbsSeekBar` hat keine Tick-Unterstützung; möglicher kosmetischer Follow-up.
- Nebeneffekt: der Wisch-Unfall überspringt höchstens ein paar Rasten statt hunderter
  Werte.

## §6 Strings

5 neue × 32 Locales: `d685_snackbar_changed`, `d685_undo`, `d685_menu_undo`,
`d685_menu_default` plus das „Tage“-Suffix für `d177_pending_blacklist_expiry_days` (die
übrigen Einheiten ms/%/dp leben sprachneutral in der Suffix-Map). UiLocale-Konsistenztest
grün. Die Rastung kostet null neue Strings.

## §7 Tests

- Unit (rein): Burst-Kollaps/-Expiry, Snap-Mathematik (Klemmung, Restbetrag),
  DefaultRegistry.
- Robolectric: Recorder hängt an allen 21 Slider-Zeilen der vier Screens;
  Popup-Sichtbarkeitsregeln; Re-Show-Fenster; Bottom-Padding + Kein-Überdeckungs-Scroll;
  Backup-Import leert die Historie.
- Geräterunde: der Unfall selbst (Gesture-Wisch über den untersten Slider), Rast-Gefühl,
  Popup-Anker, Snackbar vs. Gestenleiste, V1-Extra-Slider.

## §8 Entscheidungen (Frage-Runde 2026-12-23)

- **V1 — c01-Extra-Rastung: 5** (§5); die Geräterunde bestätigt die Körnung.
- **V2 — D-508-Profil: geroutet** (§2) — ein angewendetes Profil ist aufgezeichnet und
  rückgängig.
- **V3 — Insets: durch Code-Lektüre geklärt, keine Entscheidung nötig.** Die
  Settings-Screens sind klassische Fenster (nicht edge-to-edge): `SettingsScreenActivity`
  paddingt nur die Toolbar-Top-Insets, das Fragment-Layout hat keine eigene
  Bottom-Behandlung — das Fenster endet ohnehin über der Navigationsleiste. Die Snackbar
  sitzt damit von selbst über der Gestenzone; das §3-Cover-Check-Padding arbeitet rein
  innerhalb der RecyclerView.
- **V4 — 30 s Burst / 120 s Re-Show: bestätigt** als benannte Konstanten
  (`SLIDER_BURST_WINDOW_MS` / `RESHOW_WINDOW_MS`); nach Gerätegefühl justierbar bleibt.
- **Wert-Anzeige: mit Einheit** (§3) — mockgetreu; kostet +1 locale String (§6).

## §9 Non-Goals

Kein Undo für Switches/ListPreferences („Slider Only“); keine persistent bleibende
Historie; kein „Alles zurücksetzen“; keine Raster-Punkte; keine
Backup-/Export-Änderungen (die Historie ist nie persistiert und damit nie exportiert).

## §10 Verhältnis zu anderen Themen

- `try-it-out-field.md` (D-671) / `onboarding-wizard.md` (D-672): alles hängt an den
  Preference-Instanzen, nicht an der Screen-Struktur — funktioniert unverändert im
  künftigen Accordion/Two-Tab-Shell.
- D-543 (Settings: Live Sync): verifiziert — keine Aufzeichnung.
- D-303/D-304 (Backup): nichts zu tun; Import leert die Historie (§2).
- D-407 (Confidence: Unified): die Labeled-Klasse wird wiederverwendet, Accessor ergänzt.
- D-508: der Profil-Apply wandert auf den Instanzen-Pfad (§2).

Größe: S–M (~2 Runden + Geräterunde).
