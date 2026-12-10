# Handoff: Perf-PR Review-Runde (PRs 28, 29, 30, 33) - Stand 2026-12-08

## Ausgangslage
- Six external PRs by nielstron were merged merge-first this session: 24, 27, 31, 34 (round 1, bump 1.4.35/671), 26 (-> D-644 Keyboard Skins) and 36 (-> 1.4.36/672). Device round on 1.4.36/672 produced two fixes riding 1.4.37/673 (D-515-followup: ENGLISH_ONLY keys on typing language + arrangement; D-644 rename "Klassisch" -> "Original AdaptKey"). User confirmed everything else as working. All pushed.
- **Deliberately open: PRs 28, 29, 30, 33 (the perf series).** The user wants them reviewed closely before merging - they reach deep into the typing path and carry regression potential ("Ich muss bis Donnerstag auf mein Nutzungslimit achten" - be efficient, batch reads, avoid full-suite runs until the round's end).

## The established merge-first recipe (PR 24/25/26 precedents)
1. `git fetch origin pull/N/head` -> SHA from `.git/FETCH_HEAD`.
2. `git merge --no-ff <sha> -m "merge PR N"`; resolve conflicts; put the review verdict IN the merge commit message (see scratchpad/pr26_merge_msg.txt for the shape).
3. Align to repo conventions: stored keys/strings to `dNNN_<snake>` (next free number from `doc/books/AdaptKey-Topics.md` tail), settings rows onto the split sub-screens (res/xml/settings_*.xml - the flat settings_preferences.xml is DELETED, keep the deletion), settings-search keyword rows (values + values-de settings_search_keywords.xml), SettingsHierarchyRoboTest fixtures (formerKeys + formerDefaults), SettingsSearchIndexRoboTest/SettingsSearchRoboTest expectations (root now carries the non-persisted "Enable AdaptKey" row first - see SettingsSearchRoboTest.rootTitles()).
4. Watch for stale references to things main moved: KeyCode.NUMERIC is gone (D-635), showApostropheKey -> apostropheKeyMode, apostrophe ENGLISH_ONLY resolves per layoutKind AND apostropheTypingEnglish (D-515-followup).
5. Targeted tests first (settings/dictionary/theme/keyboard packs), then FULL suite (`gradlew.bat test`, both variants) once at round end.
6. One concluding version bump (rules/version-bump.md - read it), then `gradlew.bat assembleRelease` (device-glance build, keystore.properties exists locally), verify via build-tools 35.0.0 aapt2 (versionCode/Name) + apksigner (cert must be 3201509b76f26c1c209b1a39aedb36a57fe331c4b418e0c0892115ed3ee3666e), record sha256.
7. Push is allowed once reviewed and green; GitHub auto-marks PRs merged with our merge commits.
8. Docs: History section (next: §635) + Progress entry; topics row only if a PR introduces a new D-topic. JAVA_HOME for gradle: C:\Program Files\Android\Android Studio\jbr. PowerShell 5.1: no `&&`, `-replace` is case-insensitive (use `-creplace` for identifier renames; guard rewrites with `(?<!dNNN_)` lookbehinds - a global rename double-prefixes already-renamed files).

## Perf-PR specifics (from their commit lists)
- 28 "Perf: cut dictionary queries on the typing path" - dictionary/typing hot path; watch interaction with the merged PR 27 contact-name decorator and PR 36's dictionaryLoadLock.
- 29 "Perf: fewer blocking editor reads" - editor/IPC; watch cursor/extracted-text paths.
- 30 "Perf: smoother page/emoji switching" - view/panel paths; watch the skin application (applySkinIfChanged) and surface rebuilds.
- 33 "Perf: async suggestion pipeline, precomputed commits, background writes" - the big one; suggestion pipeline, learning writes; watch D-247/D-563 ordering and the contact-name never-learn guarantee.
- Review bar: substance correctness + nothing harmful (no network/permissions/telemetry, behaviour-compatible defaults) + suite green. Keep deviations documented in the merge commit (PR-25 precedent) and device-testable.

## Versions
- Shipped: 1.4.37/673 (local device-glance APK at app/build/outputs/apk/release/AdaptKey.apk, sha256 055c2317…).
- After the perf round: next bump would be 1.4.38/674 (round-concluding bump, own commit, before the build).
