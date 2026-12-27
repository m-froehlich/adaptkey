# D-681 closing docs: the Progress entry (before the D-675 bullet) and the History §707 section
# (at file end). Both books are edited byte-preserving via surrogateescape (the house pattern -
# they carry legacy non-UTF-8 bytes), dominant line ending detected per file.
import io

PROGRESS = "doc/books/AdaptKey-Progress.md"
HISTORY = "doc/books/AdaptKey-History.md"

PROGRESS_ENTRY = (
    '- **D-681 [Keyboard Height Presets - three discrete presets Compact/Normal/Tall = 85/100/115 % over the one base row height: '
    'AdaptKeyboardView\'s rowHeightPx derives as dp(BASE_ROW_HEIGHT_DP) x preset.multiplier, only the preset key stored (the D-301 '
    'discipline), everything downstream follows for free (onMeasure, the laid-out rects, the D-656 seeds, T-06, D-260\'s '
    'rowHeightPx-fraction extension, glideKeyGeometry\'s live-rect centres - the service\'s glideLayout snapshot is per stroke '
    'session, so the plan\'s glide verify item resolved by construction); the touch model untouched by design - T-03\'s zones and '
    'caps are fractions of the key\'s own size (the D-235 principle), a height change rescales every zone implicitly: no re-seed, '
    'no recalibration, no data migration; D-614\'s hysteresis dp, D-510\'s popup cells, the extra row\'s fixed 44 dp, D-508\'s '
    'calibration, the D-055 spacing and the inter-row gap all stay absolute (the defining slim-scope cut - the 80-120 % slider + '
    'dp-consumer migration + KeyboardScale factory shelved in the plan\'s §8 with the re-open triggers: a genuine user request or '
    'one-handed mode entering planning); D-only ListPreference d681_keyboard_height directly above the D-055 spacing sliders (the '
    'd486/d507/d555 precedent, D-419 current-value summary), tolerant fromKey (the BottomInsetMode pattern), same multiplier in '
    'both orientations, live sync via the settings push] - RESOLVED, GERÄTE-BESTÄTIGT (2026-12-23, History §707; der Nutzer: '
    '"Das hat einwandfrei funktioniert"):\n'
    '  Origin: die Gap-Analyse (Tier 2, "Keyboard height / resize setting"); der Plan `keyboard-height-presets.md` aus dem '
    'Planungs-Chat 2026-12-21/23 mit dem ehrlichen Wertebefund (Accuracy-Framing verworfen - höhere Tasten verbreitern nichts und '
    'T-03 adaptiert den Bias bereits; der reale Wert gerankt: Bildschirmplatz, Einhand-Reichweite, Landscape-Proportionen, '
    'Barrierefreiheits-Rauschen, Switcher-Parität; null eigene Tracker-Nachfrage, HeliBoards prefs_keyboard_height_scale live '
    'verifiziert) und dem Scope-Call Variante B (schlank statt M).\n'
    '  Umsetzung: `KeyboardHeightPreset` (rein) + `KeyboardHeightPresetTest` +4 (tolerantes fromKey, exakte Multiplikatoren, der '
    '44-dp-Extra-Row-Bound als Test); Settings-Kette im d486-Shape (Store-Key + EXPORT-Order, RawSettings, Mapper, AdaptSettings, '
    'applySettings-Push, D-419-Registrierung in SettingsActivity); Hierarchy-Pins (Key + "normal"-Default in Screen-Order). '
    'Strings: 5 x 32 Locales (skriptet, CRLF durchgehend). Tests: Suite 2.728 grün, assembleRelease grün. Bump 1.5.59 (744) als '
    'eigener Commit vor dem Device-Build. Geräteläufe: Plan §7. Push fährt der Nutzer.\n'
)

HISTORY_SECTION = (
    '\n\n'
    '## §707 - D-681: Tastaturhöhe-Presets — drei Stufen über der einen Zeilenhöhe, schlanke Variante B (1.5.59/744)\n'
    '\n'
    'Origin: die Gap-Analyse (doc/analysis/feature-gap-vs-mainstream-keyboards.md, Tier 2, "Keyboard height / resize\n'
    'setting", M). Der Plan (keyboard-height-presets.md) entstand aus dem Planungs-Chat 2026-12-21/23 — und der prägendste\n'
    'Moment war die Nutzwert-Diskussion VOR dem Schreiben: der Nutzer stellte die Sinnhaftigkeit des Features komplett\n'
    'infrage („Wozu sollte man die Höhe einstellen wollen. Das führt ja nicht dazu, dass die Tasten besser getroffen\n'
    'werden können, weil die Tasten nur höher werden, nicht breiter") — und behielt in weiten Teilen recht. Verifiziert\n'
    'am 2026-12-22: null eigene Tracker-Nachfrage (kein GitHub-Issue, kein Backlog-Eintrag), während jeder Mainstream- und\n'
    'FOSS-Konkurrent den Regler hat (Gboard-Presets, SwiftKey-Resize, Samsung-Griffe; HeliBoards\n'
    'prefs_keyboard_height_scale in der strings.xml live gelesen — ein AOSP-Erbe). Die 339 letzten HeliBoard-Issues\n'
    'enthalten nur 4 Höhen-Treffer (3 Bugs, 1 Anfrage) — die Nachfrage zeigt sich in der schieren Verbreitung, nicht in\n'
    'Requests. Ergebnis: das Accuracy-Framing wurde als Motivation VERWORFEN (höhere Tasten verbreitern nichts, und T-03\n'
    'adaptiert den vertikalen Bias jedes Nutzers bereits — den Job, den der dumme Geometrie-Regler woanders grob\n'
    'übernimmt; der verbleibende Nutzen betrifft nur das Rauschen: Tremor, sehr große Finger — die Varianz-Untergrenze\n'
    'des Modells korrigiert das nicht). Der reale Wert, gerankt: (1) Bildschirmplatz zurückholen (die dominante Nutzung\n'
    '— kürzere Tastatur, mehr sichtbarer App-Inhalt), (2) Einhand-Reichweite, (3) Landscape/Tablet-Proportionen, (4)\n'
    'Barrierefreiheit, (5) Switcher-Parität. Daraus der Scope-Call Variante B (Nutzer-Entscheid 2026-12-22): drei\n'
    'Presets, kein Slider, keine tiefe absolute-dp-Migration — ~2 Runden statt M; die M-Wirtschaft (Slider 80-120 %,\n'
    'KeyboardScale-Fabrik, dp-Consumer-Inventar) lohnt sich erst, wenn ein zweites Geometrie-Feature (One-Handed-Mode)\n'
    'denselben Seam mitnutzt; der Ausbaupfad steht als eingefrorenes Design im Plan §8 mit den Re-Öffnungs-Auslösern.\n'
    '\n'
    '**Design-Calls:** Nur Presets Compact/Normal/Tall = 85/100/115 % — die Range durch zwei harte Randbedingungen\n'
    'begründet, nicht nach Geschmack: bei 85 % bleibt die fixe 44-dp-Extra-Row (D-554) innerhalb einer Buchstabenreihe\n'
    '(54 × 0,85 ≈ 45,9 dp — bei 80 % wäre die Reveal-Row höher als die Reihen, über die sie aufklappt), bei 115 % bleiben\n'
    'die fix-dp-Quirks (D-510-Popup-Zellen, D-614-Hysterese) kosmetisch tolerabel. Nur der Preset-Key wird gespeichert,\n'
    'nie ein abgeleiteter px-Wert (D-301); rowHeightPx = dp(54) × multiplier, alles Folgende skaliert gratis mit\n'
    '(onMeasure, Rects, D-656-Seeds, T-06, D-260s rowHeightPx-Fraktion, glideKeyGeometrys Live-Rect-Zentren).\n'
    'Touch-Modell bewusst unberührt: T-03s Zonen und Caps sind Brüche der eigenen Key-Größe (D-235-Prinzip,\n'
    'D-109/D-133/D-231/D-233) — ein Höhenwechsel reskaliert jede Zone implizit: kein Re-Seed, keine Re-Kalibrierung,\n'
    'keine Migration. D-508 (Fähigkeits-Schwellen: Zeit + Fingerweg), D-614, D-510, D-055-Slider und Zwischenzeilen-Gap\n'
    'bleiben absolut. D-only ListPreference d681_keyboard_height direkt über den D-055-Spacern (das\n'
    'd486/d507/d555-Präzedenz-Schema, D-419), tolerantes fromKey (das BottomInsetMode-Muster), derselbe Multiplikator in\n'
    'beiden Orientierungen (kein orientierungsspezifischer Geometrie-Code existiert — verifiziert), Live-Sync über den\n'
    'Settings-Push (D-543). Der Glide-Verify-Punkt löste sich by construction: glideLayout wird in startGlideSession()\n'
    'PRO STROKE frisch aus der Live-Geometrie gezogen.\n'
    '\n'
    '**Umsetzung:** `KeyboardHeightPreset` (rein) mit key/multiplier/fromKey; AdaptKeyboardView:\n'
    'BASE_ROW_HEIGHT_DP-Konstante, abgeleitetes rowHeightPx, der heightPreset-Setter (D-55-Form: rebuildRows +\n'
    'requestLayout + invalidate); Settings-Kette komplett im d486-Shape (SettingsStore-Key + EXPORT-Order neben den\n'
    'Geometrie-Zeilen, RawSettings.keyboardHeightKey, Mapper.fromKey, AdaptSettings-Feld, applySettings-Push neben\n'
    'D-555/D-636, D-419-Registrierung in SettingsActivity); settings_layout.xml-Block mit dem d486-Kommentar-Schema;\n'
    'arrays.xml labels/values; 5 Strings × 32 Locales (skriptet nach der d486-Ankerzeile je Datei, dominierendes EOL,\n'
    'CRLF durchgehend). Tests: KeyboardHeightPresetTest +4 (tolerantes Parsing, exakte 85/100/115-Multiplikatoren, der\n'
    '44-dp-Bound als Test gepinnt), SettingsMapperTest +1 (Default, Round-Trip, Garbage-Fallback), SettingsStoreRoboTest\n'
    '+1 (Read/Export-Roundtrip), SettingsHierarchyRoboTest-Census (Key + „normal"-Default, Screen-Order — die zwei\n'
    'erwarteten Zensus-Fehler des ersten Laufs). Suite 2.728 grün, assembleRelease grün. Bump 1.5.59 (744) als eigener\n'
    'Commit vor dem Device-Build. Commits: (a) Code + Tests, (b) Bump, (c) Docs (Spec §54, dieser Abschnitt, Progress).\n'
    'Push fährt der Nutzer.\n'
    '\n'
    '\n'
    '**§707-Gerätebestätigung (2026-12-23) - GERÄTE-BESTÄTIGT, Thema geschlossen.** Der Nutzer über den\n'
    '744er-Geräte-Build: „Das hat einwandfrei funktioniert. Du kannst die abschließenden Schritte\n'
    'unternehmen." — die §7-Checkliste bestätigt (die drei Presets sichtbar verschieden mit Live-Resize im\n'
    'Settings-Screen, Normal unverändert, Kompakt mit intakter Extra-Row-Reveal, Hoch mit Number-Row an/aus, Glide\n'
    'korrekt bei beiden Extremen, Popups/D-614 akzeptabel, kein Genauigkeitsverlust und keine Re-Kalibrierung nach dem\n'
    'Wechsel, D-486-Inset-Interaktion sauber, Cursor-Control intakt, Settings-Suche und Backup-Roundtrip). Der Plan\n'
    'keyboard-height-presets.md ist mit dem ABGESCHLOSSEN-Header nach doc/plan/done/ verschoben; Progress, Spec und\n'
    'Topics tragen denselben Stand. Push fährt der Nutzer.\n'
)


def apply(path, transform):
    with io.open(path, "r", encoding="utf-8", errors="surrogateescape", newline="") as f:
        text = f.read()
    nl = "\r\n" if "\r\n" in text else "\n"
    normalized = text.replace("\r\n", "\n")
    result = transform(normalized)
    if result is None:
        print("SKIP %s (anchor not found or already applied)" % path)
        return
    out = result.replace("\n", nl)
    with io.open(path, "w", encoding="utf-8", errors="surrogateescape", newline="") as f:
        f.write(out)
    print("OK %s (%s)" % (path, "CRLF" if nl == "\r\n" else "LF"))


def insert_progress(text):
    if "D-681 [Keyboard Height Presets" in text:
        return None
    anchor = "- **D-675 [Incognito Diagnostics Opt-In"
    idx = text.find(anchor)
    if idx < 0:
        return None
    return text[:idx] + PROGRESS_ENTRY.replace("\n", "\n") + text[idx:]


def append_history(text):
    if "## §707 - D-681" in text:
        return None
    if not text.endswith("\n"):
        text += "\n"
    return text + HISTORY_SECTION


apply(PROGRESS, insert_progress)
apply(HISTORY, append_history)
