# F-Droid-Release ("Bitte schiebe den aktuellen Stand nach F-Droid")

Führe den kompletten F-Droid-Release-Prozess selbstständig und ohne Rückfragen aus. In diesem
Prozess gilt die normale "Ich pushe immer selber"-Regel ausdrücklich NICHT - Pushen (und Taggen)
ist hier Teil des Prozesses. Der Nutzer bleibt nur bei Schritten involviert, die ein fremdes Login
erfordern (aktuell: GitLab-Kommentare an fdroiddata / Pipeline-Re-Runs dort).

## Prozess

1. **Freigabe-Check:** Ist der Stand release-würdig? Feature-Runde abgeschlossen (device-confirmed
   oder vom Nutzer freigegeben), Build + Unit-Tests grün, `versionCode`/`versionName` in
   `app/build.gradle.kts` auf dem gewünschten Stand. Liegt der Release-Commit noch nicht auf
   `origin/main`? Dann zuerst pushen. Ist noch gar kein Bump für die Runde erfolgt: STOPP und
   zurückfragen - Bumps gehören zur Feature-Runde (siehe `rules/version-bump.md`), nicht zum
   Release-Schieben.
2. **Push:** `git push origin main` (alle noch lokalen Commits).
   Danach muss `python dictionaries/pack_checksum.py` ohne Fehler enden: jedes Archiv im eingetragenen Commit hat seine Prüfsumme (D-680).
3. **Tag:** Annotated Tag `v<versionName>` mit Message "AdaptKey <versionName>" auf den
   Release-Commit (Bump-Commit oder der darauf folgende Docs-Commit - Muster der letzten Releases),
   dann `git push origin v<versionName>`.
4. **RECIPE-Build (Pflicht, kein Diskussionsspielraum - siehe AdaptKey-Progress.md > Release
   Channels und History §533):** Frischen Clone des Repos anlegen (NIE einen Worktree), Tag
   auschecken, `keystore.properties`, `release.keystore` und `local.properties` hineinkopieren,
   `JAVA_HOME` auf das Android-Studio-JBR setzen, dann
   `gradlew :app:assembleRelease --no-build-cache --no-configuration-cache`. Danach die drei
   kopierten Dateien aus dem Clone löschen. **Seit der Qwen3-Runde (qwen3-model-transfer, M1/M6)
   baut `assembleRelease` auch den Native-Teil mit (CMake/NDK): die Build-Umgebung braucht das im
   Repo gepinnte NDK (`ndkVersion` in `app/build.gradle.kts`, aktuell 28.2.13676358/r28c) und
   CMake 3.22.1 - AGP installiert beides selbst nach, wenn es fehlt und die SDK-Lizenzen akzeptiert
   sind (lokal via Junction auf C:, siehe die M1-Doku). Der F-Droid-Bot-Build zieht den Native-Build
   automatisch mit dem Gradle-Build - kein fdroiddata-Handeingriff nötig; im Build-Log des Bots
   erscheinen die CMake-/Ninja-Stufen.** Bricht Gradle sofort mit "Unable to establish loopback
   connection" ab, liegt `TEMP` unter `AppData\Local`: Aus der Claude-App heraus kann Java dort keine interne
   Verbindung öffnen, auch nicht mit ausgeschriebenem Pfad; außerhalb der App geht es. `TEMP` und `TMP` für den
   Build auf `D:\tmp` setzen (seit 2026-12-26 in `~/.claude/settings.json` für neue Sitzungen eingetragen).
   **Hat sich seit dem letzten Release etwas am nativen Build geändert** (`app/src/main/cpp`, NDK,
   CMake, `packaging`), einen zweiten frischen Clone in einem anders tiefen Ordner ebenso bauen; beide
   APKs müssen byte-identisch sein.
5. **Verifizieren:** `aapt2 dump badging` (versionCode/versionName korrekt), `apksigner verify
   --print-certs` (Cert `3201509b...ee3666e`), Zip-Einträge zählen und auf vcs-/dependency-Blöcke
   prüfen (keine erlaubt, D-481), sha256 notieren. **Pflicht:
   `python doc/recipes/check_release_apk.py <APK> [<zweites APK>]` muss mit `PASSED` enden.** Das Skript
   prüft die Zip-Einträge und JEDE native Library, seit D-694 (LLM Integration) zehn statt zwei: keine
   absoluten Pfade, keine Backslash-Pfade, kein `.comment`, keine Build-ID, 16-KB-Seiten auf arm64; bei
   zwei APKs auch die Byte-Gleichheit. Ausgenommen von `.comment` und Build-ID ist nur
   `libc++_shared.so`, die fertig aus dem NDK kommt. Hintergrund: **Seit der Native-Epoche zusätzlich (D-659, issue
   #39): jede eigene Library auf eingebettete absolute Pfade prüfen - kein `D:/`, kein
   `/home/vagrant` darf drinstehen; der `-ffile-prefix-map`-Fix plus die neutralisierten Git-Probes in
   `app/src/main/cpp/CMakeLists.txt` müssen stehen bleiben, sonst scheitert F-Droids
   Reproducible-Build-Vergleich wieder. Und seit D-660: mit llvm-readelf gegenpruefen, dass nur noch
   .note.android.ident als Note drinsteckt - kein .comment (der Windows-Clang schreibt einen
   Host-Banner, den der Linux-Clang nicht hat) und keine .note.gnu.build-id (der Digest wird ueber
   die Linkzeit-Ausgabe gerechnet, die noch das differing .comment enthielt); -Wl,--build-id=none
   und der objcopy-Schritt in der Link-Regel muessen stehen bleiben.** APK sichern unter
   `build/release-v<versionName>/AdaptKey.apk`.
6. **GitHub-Release:** Neu: `gh release create v<versionName> build/release-v<versionName>/AdaptKey.apk
   --title "AdaptKey <versionName>" --verify-tag` (Notes: Kurzsummary der Runde).
   In die Notes gehört außerdem alles aus der Liste "The next release notes must say" in AdaptKey-Progress.md > Release Channels >
   Still open; die Liste nach dem Release leeren. Existiert das
   Release schon (Reparaturfall wie Issue #14): `gh release upload v<versionName>
   build/release-v<versionName>/AdaptKey.apk --clobber`. Der Asset-Name muss EXAKT `AdaptKey.apk`
   sein.
7. **Verifizieren:** Asset über die Release-URL neu herunterladen und sha256 mit dem lokalen Build
   abgleichen - erst dann gilt "nach F-Droid geschoben".
8. **Bericht an den Nutzer:** Release-URL, sha256, Cert-Status; Hinweis, dass F-Droid den Tag nun
   automatisch zieht (`AutoUpdateMode: Version`, `UpdateCheckMode: Tags`) und in einem Nachtzyklus
   baut + gegen das Asset vergleicht; Monitor-Log-URL für den Build:
   `https://monitor.f-droid.org/builds/log/de.froehlichmedia.adaptkey/<versionCode>`.

## Wann GitLab nötig ist

Normalerweise NIE - nach dem Merge von MR !44142 (2026-09-26) erzeugt der F-Droid-Bot
(`checkupdates`) den Build-Eintrag für neue Tags selbst als MR und maintainer mergen ihn. GitLab ist
nur dann ein Thema, wenn (a) die Bot-MR-Pipeline fehlschlägt (dann: Asset prüfen/ersetzen und den
Nutzer bitten, im MR zu kommentieren), oder (b) linsui ein Issue aufmacht. Kommunikation auf
GitHub-Seite (Issues am eigenen Repo) übernimmt der Assistent selbst mit `gh`.
