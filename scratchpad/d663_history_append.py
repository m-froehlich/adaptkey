# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-663 docs: append History section 698 to the CP1252 tail of AdaptKey-History.md
# (byte-consistent append, the established History-tail form). Run from the repo root:
# python scratchpad/d663_history_append.py

from pathlib import Path

PATH = Path("doc/books/AdaptKey-History.md")

SECTION = """
## §698 - D-663: the language-pack import survives the process death that happens while the SAF picker is in the foreground (GitHub issue #40)

Report (GitHub issue #40, ccristianemi, 2026-12-19): a Motorola E14, the Romanian pack downloaded through the row's own download link, IMPORT tapped, the archive picked in the file picker - "the picker closes without anything happening": no toast, no install, nothing.

The finding (code-read; the failure is total and silent, which locates it precisely): every failure INSIDE importPack toasts (import failed, the wrong-language mismatch, already current, older than installed), so the import demonstrably never started. The only path producing exactly the reported nothing is the picker callback's RESULT_OK guard failing silently - `resultCode == RESULT_OK && uri != null && entry != null` with no else branch. pendingImportEntry was a plain instance field, set by the row's Import button, never saved. The SAF picker is a separate app; while it is foreground, AdaptKey rides as a cached process, and the E14 (Android 14 Go, ~2 GB RAM) kills cached processes aggressively - on return the system recreates the activity, the ActivityResultRegistry redelivers the result to the re-registered callback, and the guard's third clause (entry == null) dropped it: no import, no toast, no feedback of any kind. Lab repro without real RAM pressure: developer options "Don't keep activities" reproduces the flow deterministically. highlightLanguage was examined in the same pass and is NOT lost - the launch intent is redelivered on recreation, so onCreate re-derives it unchanged (an earlier analysis message claimed otherwise; corrected here).

Implementation (cafdc436): onSaveInstanceState carries pendingImportEntry's Language code (STATE_PENDING_IMPORT_LANGUAGE) and onCreate resolves it back through Language.fromCode + LanguagePackCatalog.entryFor before the callback can ever fire. The ordering guarantee is structural, not empirical: the framework delivers an activity result only between onStart and onResume, and the lifecycle-aware registration defers anything arriving earlier into the next ON_START - both strictly after the onCreate body has run. Deliberately unchanged: the callback itself and the silent RESULT_OK guard - a result arriving with nothing to attribute it to remains a documented no-op, and Tier3ModelActivity needs no counterpart because its picker carries no pending per-row state at all.

Tests: ImportStateRestorationRoboTest +3 - the code rides the saved instance state; the full reported flow (tap Import, saveInstanceState, destroy, recreate, deliver the result through the registry's public dispatchResult with the request code captured from the original launch) starts the import on the recreated instance (busy disables every button - the first observable step the old code never reached); and the no-state no-op stays pinned. Robolectric's recreation must use the documented restore path setup(outState) - plain setup() calls create(null) and silently skips the restore, the first test run's own lesson. Full suite green per variant (2,574 tests, 0 failures, +3 over the pre-round 2,571); assembleRelease green.

Bump 1.5.49 -> 1.5.50 (versionCode 734 -> 735) rides its own concluding commit before the device-glance build (rules/version-bump.md). Device round: repro setup with "Don't keep activities" (or naturally on the E14): the Romanian row's Import -> picker -> pick the archive -> the import toast appears and the row flips to installed; without the kill the flow is unchanged; a picker cancel stays silent. Push rides the user.
"""

raw = PATH.read_bytes()
if SECTION.encode("cp1252")[:64] in raw[-2000:]:
    print("section already appended, skipping")
else:
    PATH.write_bytes(raw + SECTION.encode("cp1252"))
    print("appended §698")
