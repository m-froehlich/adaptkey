# D-685: insert the Progress entry above the D-681 bullet, byte-safe (the books carry mixed
# encodings; the edit-tool refuses them by design - the scripted-pass pattern of the
# d670/d666/d661 progress-insert scripts).
import io

PATH = "doc/books/AdaptKey-Progress.md"

ENTRY = (
    "\n\n- **D-685 [Settings Slider Undo & Snap Steps - the settings sliders' accident protection and real snap steps: "
    "the process-scoped never-persisted burst-semantics change history (repeated grabs within the 30 s window collapse "
    "into ONE entry, the undo returns to the burst's START value per the user's rule, never an intermediate; a "
    "Standard-reset writes a fresh entry, the undo consumes), recorded at the one honest seam (OnPreferenceChangeListener "
    "on the inflated slider instances attached by a recursive screen walk - backup import, D-543 live sync and the "
    "calibration writes bypass it by construction; the import clears the history), the change snackbar (line + value "
    "with unit, the approved mock's \"410 ms\" form) re-shown on resume while the newest entry is under 120 s and "
    "unconsumed (dismiss deliberately does not consume - the accident moment is the swipe LEAVING the app), the "
    "bottom-slider rule (dynamic bottom padding + cover-check smooth-scroll + the pendingHighlightKey flash - the "
    "snackbar never overlays the changed row, the bottom-most slider stays operable), the rows' long-press PopupMenu at "
    "the row anchor (Rueckgaengig: burst start / Standard: XML default via the SliderDefaults registry, each offered "
    "only when it differs, never an empty menu), and the touch-drag rasters through AdaptSeekBarPreference "
    "(app:seekBarIncrement is keyboard/D-Pad-only in androidx 1.2.1 - source-verified 2026-12-23 - so this seam makes "
    "the declared 10/50/5-steps real for touch: label live-snapped, the release lands on the nearest notch through "
    "callChangeListener, a veto restores, the keyboard path stays the library's; c01_backspace_extra/c01_shift_extra at "
    "the decided 5-step (V1), the D-508 profile routed through the slider instances (V2 - an applied profile records as "
    "a fresh burst and is undoable, its snackbar suppressed) and CalibrationProfile.apply (the calibration screen's own "
    "bulk write) clearing the history)] - UMGESETZT (2026-12-23, Runden 1+2 gelandet, Suite 2.746 grün; Geräterunde "
    "ausstehend):**\n"
    "  Origin: Nutzer-Anfrage 2026-12-23 (der Gesture-Balken-Wisch, der die App wechseln soll, verunstaltet den "
    "darunter liegenden Slider, und der bisherige Wert ist unbekannt); Plan `slider-undo-and-snapping.md` aus dem "
    "Planungs-Chat mit dem androidx-Fund (source-verified) und der Frage-Runde (V1-V4 + Wert-Anzeige mit Einheit "
    "entschieden).\n"
    "  Umsetzung: `SettingsChangeHistory` / `SliderDefaults` / `SliderRowLongPress` / `AdaptSeekBarPreference` (neu), "
    "die Seams im SettingsFragment-Walk (keine handgepflegte Key-Liste, die D-301-Disziplin), Snackbar "
    "M3-inverse-Surface, `BackupImporter`/`CalibrationProfile.apply` räumen die Historie als die zwei Bulk-Writer. "
    "ZWEI Plan-Korrekturen aus dem Code: setOnPreferenceLongClickListener existiert in preference 1.2.1 NICHT (die "
    "Long-Press-Naht fährt über die eigene Row-Bindung der Slider-Klassen, `SliderRowLongPress`), und der "
    "17er-XML-Tausch auf AdaptSeekBarPreference fuhr deshalb schon in Runde 1 (Capture-only), die Rastung als eigene "
    "Runde 2.\n"
    "  Strings: 5 x 32 Locales (skriptet per dem D-681-Muster: d685_snackbar_changed / d685_undo / d685_menu_undo / "
    "d685_menu_default / d685_suffix_days; ms/%/dp sprachneutral in der Fragment-Suffix-Map, nur \"Tage\" ist ein "
    "echter String; UTF-8-Roundtrip verifiziert).\n"
    "  Tests: `SettingsChangeHistoryTest` +8 (Burst/Kollaps/Fenster inkl. inklusiver Grenze), `SliderUndoWiringRoboTest` "
    "+3 (Recorder-Seam, Undo stellt den Start wieder her und konsumiert, Werttext), `SliderSnapTest` +5 "
    "(Raste-Mathematik: Tie-up, Tail-Clamp, Passthrough), `AdaptSeekBarPreferenceRoboTest` +4 (Increments inkl. "
    "V1-5er, Defaults captured, der Release der REAL gebundenen Row landet auf der Raste, persistiert und zeichnet "
    "auf); volle Suite 2.746 grün (0 Fehler), assembleRelease grün. Bump 1.5.60 (745) als eigener Commit vor dem "
    "Device-Build. Geräteläufe: Plan §7 (der Unfall selbst - Wisch über den untersten Slider - und die "
    "Snackbar-Unterdrückung des Cover-Falls, Rast-Gefühl inkl. V1-5er, Popup-Anker, Snackbar vs. Gestenleiste). "
    "Push fährt der Nutzer.\n"
)

with open(PATH, "rb") as handle:
    data = handle.read()

if "D-685 [Settings Slider".encode("utf-8") in data:
    raise SystemExit("the D-685 Progress entry is already present")

# The anchor is ASCII up to "Push", so it survives whatever encoding the file's tail carries;
# the entry joins after that line's own newline, ahead of the D-681 bullet.
anchor = "Picker-Abbruch bleibt still. Push".encode("utf-8")
index = data.find(anchor)
if index < 0:
    raise SystemExit("anchor not found")
line_end = data.find(b"\n", index)
if line_end < 0:
    raise SystemExit("anchor line has no newline")

data = data[: line_end + 1] + ENTRY.encode("utf-8") + data[line_end + 1:]

with open(PATH, "wb") as handle:
    handle.write(data)

print("inserted; new size", len(data))
