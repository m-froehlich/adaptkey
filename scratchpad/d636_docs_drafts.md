# D-636 docs drafts (numbers/hashes to fill at apply time)

## History §633 (append at end of AdaptKey-History.md)

## §633 - D-636: the alt-hints visibility setting arrives by merging the user's own PR - one draw-only gate over every corner glyph (implementation round, device acceptance pending)

The user's request (2026-12-07, Reihenfolge-Chip 5 of the eleven-task batch, plan
`alt-hints-visibility.md`): a new setting to hide the displayed alt assignments (the right and left corner
symbols) while the feature itself stays untouched, default show. This round ran MERGE-FIRST: the user had
implemented the plan themselves as the open GitHub PR 25, so the chip's job was to review it critically,
merge it into the moved-forward main, close the gaps to the plan, and document the comparison.

The review before the merge confirmed the PR's substance correct: both corners behind one draw gate (a new
policy object `KeyCornerHints.visible(keyCode, showAltHints)`, the old SYMBOL suppress absorbed as
`keyCode != KeyCode.SYMBOL`), default ON at all four places (AdaptSettings/RawSettings/XML/SettingsStore),
purely draw-only - `key.hint`, `key.leftHint` and `key.alternatives` untouched and pinned by a Robolectric
draw test that renders the letters surface and both symbol pages with the gate on and off, D-614 hysteresis
and every popup path untouched, the key in EXPORT_SETTINGS_KEY_ORDER, strings in all 32 locales. The
auto-merge of AdaptKeyboardView.kt landed exactly the right semantics: the PR's gate replaced the old
`suppressHint` line while main's D-633 widened free-corner triangle rule (the right corner fills even when
the left corner carries a glyph) and its comment survived inside the gate; the only real conflict was
modify/delete on the pre-#23 flat settings_preferences.xml the PR had edited (resolved by keeping the
sub-screen split; the flat file stays deleted).

Gaps closed against the plan in the follow-up commit: the PR's stored key `show_key_hints` renamed to the
schema-conform `d636_alt_hints_visible` (no migration needed - no release/bump state ever carried the PR;
the worst case of a hypothetical sideload is a one-time reset to default ON), the Kotlin identifiers pulled
into one family (`showAltHints` on the view/config/policy per the plan's §2.1 field name, string names
`d636_alt_hints_title`/`d636_alt_hints_summary` per the recent dNNN_ pattern - the PR's wording and all 31
translations kept as-is), the switch placed in `settings_layout.xml` right behind the D-555 emoji switch
(the PR's own relative position, now on the layout sub-screen), and search-keyword rows added for the
settings search (EN + DE; the #32 index enumerates screen XMLs automatically, so the switch is findable
without registration). The first full suite run on the closed-gaps state caught the stale
SettingsHierarchyRoboTest pin from the merged settings-hierarchy PR: the test pins the exact key set of
every sub-screen together with their defaults, so the new switch joins its two fixtures in screen order
behind the D-555 key, the fixtures' KDocs extended to say they carry on through post-split keys.

Two deviations documented and deliberately kept (both the user's own PR calls, neither strictly wrong):
the D-98 more-alternatives triangle is hidden when the setting is OFF (the plan recommended keeping it
visible as a function indicator; the draw test pins the PR's behaviour - no corner glyph at all, triangle
included; if the device round misses the hint, re-exposing it is one policy line), and the DE wording
follows the PR's text instead of the plan's example wording (same content: title, hide effect, feature
unaffected).

Full suite green on the merged state and again on the closed-gaps state (per variant, 0 failures);
Bump as its own concluding commit after the green suite, before the device-glance build
(rules/version-bump.md). Device acceptance pending - the PR never ran on a device, the next device-glance
build is the first: OFF hides every corner symbol while popups, long-press, the D-614 hysteresis and all
swipes stay untouched; ON behaves exactly like today; a backup export/import carries the switch. Push
rides the user's own git push.

## Progress D-636 entry (insert between D-633/634/635 block and D-632 block in AdaptKey-Progress.md)

- **D-636 [Alt-Hinweise versteckbar (Ecksymbole): Draw-Gate über beide Ecken (rechte/linke Hint-Glyphen, ±-Zeichenwechsel-Glyph, D-98-Mehralternativen-Dreieck), Default AN, Popup-/Long-Press-/D-614-/Wisch-Funktion unberührt] - IMPLEMENTIERT, Geräte-Abnahme ausstehend (2026-12-08, §633; MERGE-FIRST über den Nutzer-PR 25).**
  Nutzer-Anfrage (2026-12-07, Reihenfolge-Chip 5 des Elf-Task-Batch, Plan `alt-hints-visibility.md`): "Es soll ein neues Setting geben, um die eingeblendeten Alt-Belegungen (rechtes und linkes Ecksymbol) zu verstecken. Selbstverständlich ist die Funktion davon unbeeinflusst. Default: anzeigen."
  MERGE-FIRST-Sonderlage: der Nutzer hatte das Setting eigenständig als offenen GitHub-PR 25 umgesetzt (3 Commits auf Basis 2a003c92/D-632-Stand, vor D-633/634/635 und vor den Settings-PRs #23/#32). Rezension vor dem Merge - Substanz korrekt: beide Ecken hinter einem Gate (neues Policy-Objekt `KeyCornerHints.visible`, der SYMBOL-Suppress als `keyCode != SYMBOL` eingezogen), Default AN an allen vier Stellen, rein Anzeige-Gate (hint/leftHint/alternatives unberührt, D-614/Popups/Long-Press/Wisch unberührt), Key in EXPORT_SETTINGS_KEY_ORDER, Strings in allen 32 Locale-Ordnern, Tests (Policy-Unit, Robolectric-Draw-Pin über Buchstaben + beide Symbolseiten, Mapper-Passthrough, Store-Load). Merge in den weitergelaufenen main: der Auto-Merge von AdaptKeyboardView.kt traf die richtige Semantik (PR-Gate ersetzt suppressHint, main-D-633-Dreiecksregel samt Kommentar überlebt im Gate-Block); einziger echter Konflikt modify/delete an der seit PR #23 gelöschten flachen settings_preferences.xml (gelöst: Unterseiten-Split bleibt).
  Lücken-Schließung (Commit <HASH>): Key auf Schema-Namen `d636_alt_hints_visible` umbenannt (PR-Namen `show_key_hints` verworfen; keine Migration nötig - kein Release-/Bump-Stand enthielt den PR, Worst Case Sideload = einmaliger Reset auf AN), Kotlin-Familie nachgezogen (view/config/policy `showAltHints` gemäß Plan §2.1, Strings `d636_alt_hints_title/summary` nach dem dNNN_-Muster; PR-Wortlaut und alle 31 Übersetzungen unverändert übernommen), Schalter in `settings_layout.xml` direkt hinter dem D-555-Emoji-Schalter (PR-eigene Relative-Position, jetzt auf der Layout-Unterseite), Settings-Suche-Stichwort-Zeilen (EN + DE) ergänzt (#32 indiziert Screen-XMLs automatisch, der Schalter ist ohne Registrierung auffindbar), Tests auf die neuen Namen umgestellt. Die erste Vollsuite auf dem Lücken-Stand fing den veralteten `SettingsHierarchyRoboTest`-Pin (#23): der Test pinnt die EXAKTE Key-Menge aller Unterseiten samt Defaults - der neue Schalter tritt seinen Fixtures bei (formerKeys + formerDefaults, Screen-Order hinter dem D-555-Schlüssel; KDoc der Fixtures auf die Post-Split-Fortschreibung erweitert), Erst-Vollsuite grün auf dem Merge-Stand (2.204 je Variante, 0 Fehler) vor der Lücken-Schließung.
  Abweichungen zum Plan, dokumentiert und GEHALTEN (beides eigene PR-Entscheidungen, nicht falsch): das D-98-Dreieck wird bei AUS mit versteckt (Plan-Empfehlung war sichtbar lassen als Funktionsindikator; der Draw-Test pinnt die PR-Form - bei AUS gar keine Ecke inkl. "◢"; Rückweg bei Gerätebemängelung = eine Policy-Zeile), und der DE-Wortlaut folgt dem PR statt dem Plan-Beispiel (gleicher Inhalt).
  Tests: KeyCornerHintsTest +3 (AN zeichnet auf ordentlichen Tasten, AUS keine Ecke auf irgendeiner, SYMBOL nie), KeyCornerHintsDrawRoboTest +3 (Draw-Pin: Default zeichnet inkl. "◢" und "±" über alle drei Flächen, AUS gar keine Ecke, Long-Press-Daten byte-gleich), SettingsMapperTest +1 (Passthrough + Default), SettingsStoreRoboTest +1 (Default ohne Key, expliziter Wert gewinnt). Volle Suite grün je Variante (<N>, 0 Fehler). Abschluss-Bump als eigener Commit nach der grünen Suite, vor dem Device-Glance-Build (rules/version-bump.md); Geräteläufe: Plan §6 (AUS → keine Ecksymbole, Popups/Long-Press/Hysterese/Wisch unverändert; AN → wie heute; Backup exportiert/importiert den Schalter); Push fährt der Nutzer selbst.
