# AdaptKey — Implementation Progress

Living status of the AdaptKey IME implementation, kept next to
[`AdaptKey-Spec.md`](AdaptKey-Spec.md) (the current, crystallised feature set) and
[`AdaptKey-History.md`](AdaptKey-History.md) (the append-only device-feedback/design-decision journal).
Requirement IDs (`L-`/`T-`/`G-`/`S-`/`A-`/`B-`/`C-`/`K-`, plus the newer `E-`/`U-`/`P-`/`W-`/`R-`/`V-`/`N-`/`X-`
domains) refer to the spec. Every `D-xxx` topic also carries a Kurzbezeichner (short German label) - the
decoder table is [`AdaptKey-Topics.md`](AdaptKey-Topics.md); a topic is cited as `D-xxx (Kurzbezeichner)`.
Update this file whenever a component lands so it does not have to be restated
in every prompt.

## Project / Stack

- Directory: `D:\workspace-ai\adapt-key` (workspace `D:\workspace-ai`).
- Kotlin, `InputMethodService`, package `de.froehlichmedia.adaptkey`.
- minSdk 26, compile/target 35; AGP 8.7.3 / Kotlin 2.0.21; Gradle wrapper 8.11.1;
  `androidx.preference:preference-ktx` 1.2.1.
- Self-drawn `AdaptKeyboardView` (NOT the deprecated `android.inputmethodservice.KeyboardView`)
  because the spec needs raw `ACTION_DOWN` coordinates and free key proportions.
- D-280: only English's dictionary is bundled in `app/src/main/assets/`; German/Greek/any further language
  are installable language packs (`dictionaries/<code>/` + `language-packs/adaptkey-lang-<code>.zip` at the
  repo root, hosted, downloaded via `LanguagePacksActivity`) - see `AdaptKey-Language-Contribution-Guide.md`
  before assuming a language needs new layout code; most don't.

## Build (machine specifics)

- The only system JDK is Corretto 25, which the older Gradle dislikes → builds MUST
  use the Android Studio bundled JBR (JDK 21) as `JAVA_HOME`.
- Android SDK at `D:\Android\Sdk` (in `local.properties`, gitignored).
- Command (Git Bash, from the project dir) - **`:app:assembleRelease` since D-223** (produces the real,
  day-to-day install artifact, `app/build/outputs/apk/release/AdaptKey.apk`; `:app:testDebugUnitTest` still
  targets the debug variant regardless - the Kotlin source itself is identical between variants, there is no
  separate "release" source set to test, so this is simply the established, no-signing-required unit-test
  task and needs no change):
  ```
  JAVA_HOME="/c/Program Files/Android/Android Studio/jbr" ANDROID_HOME=/d/Android/Sdk ./gradlew :app:assembleRelease :app:testDebugUnitTest
  ```
- A post-write hook normalises blank lines / CRLF and may reformat files after edits
  (do not fight it).
- **D-223 [assembleRelease als Standard]: `:app:assembleRelease` is now the default build target** (was `:app:assembleDebug` through D-222) -
  signed, `debuggable=false`, `isMinifyEnabled=false` (deliberately no code shrinking/obfuscation). Needs
  `keystore.properties` at the project root (gitignored, not checked in - holds
  `storeFile`/`storePassword`/`keyAlias`/`keyPassword` for the equally gitignored `release.keystore`, also at
  the project root); `:app:assembleRelease` fails without it, everything else configures fine regardless.
  **The release keystore is load-bearing once it has signed an installed build - back it up.** Losing it
  means every future version needs an uninstall + reinstall, wiping the learned dictionary/settings, since
  Android requires the same signing key to update in place.

## Release Channels

- **F-Droid (official, sole channel by explicit user decision, 2026-07-28).** IzzyOnDroid and a
  self-hosted repo were both considered and explicitly declined in favour of official F-Droid only,
  weighing discoverability against review latency and signing continuity. **SUPERSEDED 2026-09-23/24: the
  original "F-Droid signs with its own key, no reproducible builds" decision was reversed after two F-Droid
  maintainers pressed for it. The MR now uses reproducible builds (`Binaries:` + `AllowedAPKSigningKeys:`), so
  F-Droid publishes the developer-signed APK - same signature as the GitHub releases, no uninstall/reinstall
  needed when switching channels between GitHub and F-Droid (Play Store, if ever used, still signs with
  Google's own key). Every release APK must therefore match F-Droid's own build exactly - see the RELEASE
  RECIPE below.**
- **Prerequisites already satisfied:** GPL-3.0-or-later with SPDX headers, public GitHub repo
  (`github.com/m-froehlich/adaptkey`), no `INTERNET` permission at all (so no tracking/ads/Play-Services
  anti-feature applies), every runtime dependency Apache-2.0/MIT, every bundled data asset under a free
  licence (see `CREDITS.md`) - including the optional tier-3 model itself, not just its bundled
  tokenizer, confirmed Apache-2.0 on its Hugging Face model card, so no `NonFreeAssets` anti-feature is
  needed either. **Qwen3 model-transfer addendum (the qwen3-model-transfer plan, M4): the tier-3
  runtime is llama.cpp (MIT), vendored as source under `app/src/main/cpp/llama.cpp/` and built from
  source by the app's own CMake/NDK build - no prebuilt binaries (the scanner and the reproducible
  build both require source); the tier-3 model is the Qwen3-0.6B-Base GGUF by mradermacher
  (Apache-2.0 through the documented `base_model` chain), still user-downloaded via browser + SAF
  import, so the only F-Droid-recipe change is the NDK build entering the Gradle build (M1's pinned
  ndkVersion).**
- **Done so far:**
  - `fastlane/metadata/android/{en-US,de-DE,el-GR}/` scaffold added (`title.txt`,
    `short_description.txt`, `full_description.txt`, `changelogs/<versionCode>.txt`) - both F-Droid and
    other fastlane-aware repos read the store listing directly from these files in the repo, so a future
    listing/changelog update needs no separate submission, just a commit.
  - Annotated git tags `v1.0.2`/`v1.0.3`/`v1.0.4` added locally on their respective version-bump commits
    (versionCode 306/307/308) - the first tags in the repo, backfilled onto commits that already existed
    when this work started (v1.0.3/v1.0.4 landed in this same repo while the fastlane scaffold was being
    built, so the initial `v1.0.2`-only tag/changelog work had to be corrected once that was noticed - see
    `git log`/`git tag -l` for the authoritative current set, never assume this list is still complete).
    Going forward, a tag per release (`vX.Y.Z` on the version-bump commit) joins the existing release
    routine, since F-Droid's `UpdateCheckMode: Tags` / `AutoUpdateMode: Version` needs it to detect and
    build new versions automatically after the initial submission. All three tags and the two fastlane
    scaffold commits are now pushed to `origin/main`.
  - Draft `metadata/de.froehlichmedia.adaptkey.yml` written to
    `scratchpad/fdroiddata-metadata-de.froehlichmedia.adaptkey.yml` (not consumed by this repo's own
    build - it is the exact content to place in a fork of `fdroiddata`), covering all three tagged
    versions, `Categories: [Keyboard & IME]`, `AutoUpdateMode: Version` / `UpdateCheckMode: Tags`.
  - **Confirmed by an actual clean-room build**, not assumed: `keystore.properties` was moved aside and
    `:app:assembleRelease` re-run - it succeeds and produces an unsigned `AdaptKey.apk` in the normal
    `app/build/outputs/apk/release/` location, exactly the environment F-Droid's own build server has (no
    keystore, no network beyond Maven Central dependency resolution). D-223's existing
    `keystorePropertiesFile.exists()` guards already handle this correctly - no source change was needed.
    `keystore.properties` was restored immediately afterward.
  - **User forked `fdroiddata` on GitLab and opened the merge request** with the scratchpad draft's
    content at `metadata/de.froehlichmedia.adaptkey.yml`, entirely via the GitLab web UI (no local
    checkout needed for this step). This is state that lives entirely outside this repo/session - the MR
    URL and its review status are not tracked here; check GitLab directly for the current status.
  - App icon done (D-321/D-322) - the "Optional: app icon" item below is now only about screenshots.
  - **Tags backfilled for v1.0.5/v1.0.6/v1.0.7** (versionCode 309/310/311), added locally after three more
    releases landed while the icon work was in progress - same pattern as the earlier v1.0.3/v1.0.4 gap,
    now a recurring risk worth naming explicitly: any session doing F-Droid-adjacent work should re-check
    `git tag -l` against the actual `versionCode` in `app/build.gradle.kts` before trusting this list, not
    assume it's complete. The scratchpad `fdroiddata-metadata-*.yml` draft's `Builds`/`CurrentVersion`
    updated to match (now lists through 1.0.7) - **the already-open MR itself still only lists through
    1.0.4 and needs the same update pushed to it** (GitLab web UI, same file/branch as the original MR).
  - **First real maintainer feedback arrived (`licaon-kter`)**, both addressed:
    - A stray duplicate metadata file (`metadata/metadata/de.froehlichmedia.adaptkey.yml` - doubled path
      from a GitLab "New file" UI slip, plus a first attempt committed straight to the fork's `master`
      before remembering to branch) - user removed both copies via the GitLab web UI.
    - `phoneScreenshots/` requested at `fastlane/metadata/android/en-US/images/` **in this repo**, not the
      `fdroiddata` fork - screenshots live with the app's own source since F-Droid reads Fastlane metadata
      directly from `Repo:`. 5 phone screenshots added as `1.png`-`5.png` (user's own device captures,
      chronological order preserved).
    - A signed release APK matching the `v1.0.7` tag exactly was requested for
      `github.com/m-froehlich/adaptkey/releases/tag/v1.0.7`. Built via an isolated `git worktree` checked
      out at the `v1.0.7` tag (kept the main checkout, at the time already ahead, untouched) - the
      gitignored `keystore.properties`/`release.keystore` were copied in just for that build and removed
      again afterward. Verified signed with the real AdaptKey/Froehlich Media certificate via `apksigner
      verify`. By the time the user got to actually publishing it, development had moved on far enough
      (v1.0.10) that chasing the now-stale v1.0.7 release no longer made sense - superseded rather than
      published. Instead: `v1.0.10` tagged and pushed (`versionCode` 314 - the last two intermediate
      versions, 1.0.9/`versionCode` 313, were themselves just temporary diagnostic-logging commits for an
      in-progress clipboard-chip bug investigation, not release-worthy on their own - consistent with the
      earlier "only tag release-worthy versions" discussion, deliberately left untagged), and a matching
      signed APK rebuilt directly in the main checkout (already at that exact commit) and handed to the
      user - publishing the GitHub Release itself is the user's own action, not done from here. The
      scratchpad metadata-yml draft's `Builds`/`CurrentVersion` updated to add 1.0.8 and 1.0.10 (skipping
      the untagged 1.0.9), now current through `1.0.10`/314.
    - Three further checklist items in the MR's own template (`External repos are added as git submodules
      instead of srclibs`, `Enable Reproducible Builds`, `Multiple apks for native code`) are all
      genuinely **not** satisfied today - not just unchecked boxes to tick. No submodules exist (N/A,
      nothing to do); Reproducible Builds was the alternative explicitly declined at the very start of
      this work (F-Droid signs instead, see above); multi-APK-per-ABI splitting isn't configured (one
      universal APK ships both `arm64-v8a`/`armeabi-v7a`). User confirmed (per the maintainer's own MR
      template) these are "recommended", not required for inclusion - left undone for now, not silently
      checked off.
- **The MR itself lives at `gitlab.com/fdroid/fdroiddata/-/merge_requests/44142`** (the upstream project's
  own namespace, not `gitlab.com/m-froehlich/fdroiddata/...` - a merge request from a fork is numbered
  under the *target* project, which cost some real back-and-forth to track down when a plain 404 gave no
  clue why). Source branch: `m-froehlich-master-patch-41126`.
- **Done:** the MR's `metadata/de.froehlichmedia.adaptkey.yml` updated to the current scratchpad draft
  content (through `1.0.10`) via the GitLab web UI, committed on that same branch.
- **First CI pipeline run failed with "Identity verification is required in order to run CI jobs"** - a
  GitLab.com anti-abuse gate on the user's own account, unrelated to this repo's content (0 jobs even ran).
  User verified their identity via GitLab's own account settings; retrying the pipeline then actually ran
  the real checks.
- **That real run produced 3 genuine failures, both diagnosed and fixed in the scratchpad draft:**
  - `build` job: F-Droid's scanner rejects any binary archive anywhere in the checked-out source tree,
    regardless of whether the Gradle build references it - flagged
    `language-packs/adaptkey-lang-{de,el}.zip` (the real, intentional downloadable language-pack content
    this repo ships at its root, not a build input). Fixed by adding `scandelete` (removes the named files
    before scanning/building - the documented fdroidserver field for exactly this case) to every `Builds`
    entry.
  - `test`/`checkupdates` + `test`/`fdroid rewritemeta` jobs: both compare the submitted YAML against
    fdroidserver's own canonical auto-formatted form and fail if it doesn't already match exactly. Rather
    than reverse-engineer the exact spacing from a noisy CI log, installed `fdroidserver` locally (`pip
    install fdroidserver`) and ran `fdroid rewritemeta` against a minimal local copy of the file to get the
    real canonical output directly, then diffed it against the draft to find the precise deltas: no blank
    lines between `Categories`/`License`/`AuthorName`/`SourceCode`/`IssueTracker` (only before `RepoType`
    and before `Builds`), and `versionName`/`CurrentVersion` values unquoted (`1.0.2`, not `'1.0.2'` - YAML
    doesn't need the quotes there and rewritemeta strips them). Verified the fix is a stable fixed point
    (running `rewritemeta` again on its own output changes nothing) before updating the scratchpad draft.
  - User pushed that fix to the MR (commit "Excluding some language packs") - confirmed byte-identical to
    the scratchpad draft via `curl`'d raw file diff before saying so, not just assumed.
- **Second CI run: `scandelete` fixed the scanner rejection - Gradle now runs to a genuine "BUILD**
  **SUCCESSFUL" - but a new, later failure appeared: `ERROR: Could not build app de.froehlichmedia.adaptkey:**
  **Failed to find any output apks`.** Root cause: D-223's own `applicationVariants.all { outputFileName =
  "AdaptKey.apk" }` customisation (a deliberate, documented choice - the day-to-day install artifact
  shouldn't leak AGP's default "app-release-unsigned.apk" naming) means the built APK doesn't land where
  fdroidserver's own build tool expects it by convention. Fixed with the `output:` Build field (F-Droid's
  own documented mechanism for exactly this - "a glob path where the resulting unsigned release APK...
  should be", for builds using custom output locations) pointing at
  `app/build/outputs/apk/release/AdaptKey.apk` - confirmed as the real path via this project's own earlier
  clean-room build test (D-321/D-322 prep). Re-verified canonical formatting with local `rewritemeta` again
  after adding it - still a stable fixed point.
- **The `checkupdates`/`rewritemeta` jobs were still failing on the same pushed commit, and this time it**
  **was a real gap in this session's own verification, not a new content issue.** The CI diff showed every
  line of the user's version ending in `^M` (CRLF) - this repo's own post-write hook normalises edited
  files to CRLF (correct for the actual Kotlin/Java source, wrong for this GitLab-bound scratch file), and
  the earlier local `rewritemeta` stability check had used `tr -d '\r'` before comparing, which silently
  hid exactly this discrepancy instead of catching it. A later `sed -i` edit (adding the `output:` field)
  happened to flip the scratchpad file back to pure LF as a side effect, confirmed byte-exact
  (`\r` count 0) - but the CRLF version is what the user had already pasted into GitLab. Given how easily
  a Windows copy/paste can reintroduce CRLF from a file opened locally, the corrected content was handed
  over inline in chat instead of via "open this file" - lower risk of picking up stray `\r` again, though
  not a hard guarantee across every OS/browser clipboard.
- **The chat-paste route still came back CRLF** (confirmed by re-downloading the MR's raw file via `curl`
  and byte-counting `\r`, not assumed) - Windows' clipboard convention for plain text is CRLF regardless of
  the source, so pasting from a chat message doesn't actually avoid it. Concretely proven, not just
  theorised: the CI's own `build` job failed with `location=-1` from a `grep -n '^    versionCode:\ 306$'`
  that could no longer match once a stray `\r` sat before the line's real end. Fixed properly this time by
  sidestepping copy/paste entirely - handed the user a real `.yml` file (`scratchpad/
  de.froehlichmedia.adaptkey.yml`, confirmed 0 `\r` bytes) to upload via GitLab's own "Replace file" (or
  Web IDE drag-and-drop), which commits the file's actual bytes rather than clipboard text. This worked -
  next pipeline run: `build` and `rewritemeta` both passed, only `checkupdates` still failed.
- **`checkupdates`'s own remaining failure was a real, single missing field, not a repeat of anything**
  **earlier:** it clones the actual tagged source and reads the real `AndroidManifest.xml` to auto-detect
  the app's display name (`autoname 'AdaptKey'`), then fails a `git diff --exit-code` check because adding
  `AutoName: AdaptKey` to the metadata would change the file. This is exactly why the much earlier,
  seemingly-contradictory "+AutoName: AdaptKey" line noticed in an early CI diff (dismissed at the time as
  probably stale) was in fact real: `checkupdates` can see the real manifest, this session's local
  `rewritemeta` reproduction never could, since it never had an actual repo checkout to read from. Added
  `AutoName: AdaptKey` (after `IssueTracker`, before `RepoType`, matching the CI's own proposed diff
  exactly) and re-verified locally against real `rewritemeta` output again - still an exact, stable match.
  Handed over the same way (file upload, not paste) to keep the CRLF fix intact.
- **CI pipeline fully green** after the `AutoName` push - `build`, `checkupdates`, and `rewritemeta` all
  passed. The MR is now technically complete and waiting purely on human maintainer review; no further
  content work is expected unless a reviewer asks for something new.
- **GitHub Release `v1.0.10` ("AdaptKey first official release") confirmed live**, with the signed
  `AdaptKey.apk` (36.9 MB) attached - checked via the GitHub API directly (`.../releases/tags/v1.0.10`),
  not just assumed from the page rendering.
- **Real English `en-US` screenshots - RESOLVED (2026-09-12).** The 5 `phoneScreenshots` under
  `fastlane/metadata/android/en-US/images/` were German-language captures (a deliberately-deferred quirk,
  "das soll erstmal egal sein, damit kommt jeder klar" - see git history for the earlier note); the user
  dropped in real English-language captures in their place. Pushed to `origin/main` (confirmed - `git
  status` shows `main` even with `origin/main`, nothing pending).
- **F-Droid maintainer review reply (2026-09-12) - a different reviewer, `duckniii`/`seeker`, not**
  **`Licaon_Kter` from the original round - asked for three things:** "check Enable Reproducible Builds",
  "add Binaries and AllowedAPKSigningKeys", "remove all other version from Builds block only keep the
  latest version". Also unrelated but discovered while investigating: the user had created several more
  version tags since the original submission (`v1.0.13`/`v1.0.20`/`v1.0.21`/`v1.0.22`/`v1.0.24`, plus a
  non-release `backup-before-bigram-fix-20260906` tag at versionCode 502) intending to eventually push them
  toward F-Droid, but wanted the *current* solid state to be F-Droid's actual first listing instead - now
  reached (v1.2.46/versionCode 542, pushed).
  - **(SUPERSEDED a few days later - see the 2026-09-23 follow-up below.) Reproducible Builds: investigated,**
    **deliberately declined again, not just re-accepted from the July**
    **decision unquestioned.** Checked the MR's own template: "Enable Reproducible Builds" sits under
    "Suggested", not "Required" or "Strongly Recommended" - not a merge blocker. F-Droid's own docs confirm
    a non-reproducible build only skips *publishing that one version*, it doesn't block the app's
    inclusion. The original July rationale for skipping it (avoiding a forced reinstall for existing
    GitHub-Release users) turned out to not really apply - the user judged there's essentially no real
    install base yet given the app's current lack of visibility. Separately, the user raised - and this
    holds regardless of the above - that Play Store distribution (already planned) uses Google's own
    managed signing key regardless of anything done here, so even a perfectly reproducible F-Droid build
    could never unify signatures across all three channels (GitHub/F-Droid/Play) anyway. `Binaries:`/
    `AllowedAPKSigningKeys:` were therefore NOT added.
  - **Builds: block trimmed to a single entry** - matches the reviewer's ask exactly, and the user's own
    stated goal. `scandelete`'s list re-derived live from `git ls-tree -r --name-only <tag> --
    language-packs/` rather than copied forward from the July draft - it had grown from 2 entries
    (`de`/`el`) to 31 (the D-441 through D-450-era language-pack rollout), which would otherwise have
    silently reintroduced the exact "Found ZIP file archive" scanner failure from July, just for the many
    new languages. Confirmed no other unexpected binary/archive files exist anywhere else in the tagged
    tree (`gradle-wrapper.jar` is the one hit besides the language packs - standard Gradle Wrapper JAR,
    F-Droid's own build tooling uses its own `gradlew-fdroid` instead of the project's, and it wasn't
    flagged by the scanner back in July either - left alone, not added to scandelete). Re-verified against
    a real local `fdroid rewritemeta` run again - still an exact, stable, canonical match.
  - **Target version bumped once already, live-verified each time rather than assumed stale:** first
    prepared for v1.2.46/542 (commit `00a9cc6`), then the user did unrelated further work in a separate
    session (D-89-followup, the feature-overview catalog refresh) that landed as v1.2.47/543 (commit
    `8a87934`) before the v1.2.46 draft was ever pushed/uploaded anywhere - re-derived the tag, the
    `commit:`/`versionCode`/`versionName`/`CurrentVersion` fields, and re-checked the language-pack list
    (unchanged, still 31) against this newer commit rather than trusting the just-prepared v1.2.46 values.
    Nothing was lost by the intervening work since none of it had been pushed/uploaded externally yet.
- **CI green on the single-entry v1.2.47 metadata (pipeline #2843153961, 2026-09-12), then `duckniii`/`seeker`**
  **followed up (2026-09-23) with two more comments:** "are you going to make the suggested changes" (a nudge:
  he evidently hasn't registered that the Builds trim is done and Reproducible Builds/`Binaries:`/
  `AllowedAPKSigningKeys:` were deliberately declined - still open which way to answer him, user to reply)
  and "even add subdir". `subdir: app` added to the Build entry. Verified against fdroidserver's own source
  rather than assumed: `output:` is globbed relative to `root_dir` (= build dir + subdir), so it changed from
  `app/build/outputs/apk/release/AdaptKey.apk` to `build/outputs/apk/release/AdaptKey.apk`, while
  `scandelete:` stays repo-root-relative (`getpaths_map(build_dir, ...)`, scanner runs on the build dir, not
  the subdir) - left unchanged. Also learned from the same source: a `scandelete` path that matches nothing
  is a hard error ("Some glob paths did not match any files/dirs"), so the list must always equal the real
  `language-packs/` content at the tagged commit. Canonical field order (`subdir` before `gradle`) confirmed
  via a real local `fdroid rewritemeta` run. Not yet uploaded to the MR - needs a fresh GitLab token (the
  previous one was revoked by design), applied via the same API-PUT route that fixed the CRLF problem
  (`scratchpad/gitlab_api_payload.json`, CR-free). Note the app itself has since moved on to v1.2.63; the
  MR still targets v1.2.47 and later versions only reach F-Droid once tagged.
- **2026-09-23 follow-up: reviewers duckniii and linsui both pushed on reproducible builds ("So why not?"),**
  **so it is enabled after all.** The "Suggested, not Required" argument did not persuade them; the risk is
  bounded (a mismatch only skips publishing that one version). Evidence gathered first: two independent clean
  checkouts of tag v1.2.47 at different paths built to APKs with identical entries/order/timestamps (912
  entries; only the signing block differs, which F-Droid's check ignores by copying the signature). Not
  verifiable here: an actual Linux/F-Droid build (WSL1 unsupported, no Docker). Also from linsui: `scandelete`
  is now the single glob `language-packs/*.zip` (fdroidserver globs it). Metadata now has `Binaries:
  https://github.com/m-froehlich/adaptkey/releases/download/v%v/AdaptKey.apk` and `AllowedAPKSigningKeys`
  = 3201509b...ee3666e (read from the built APK via apksigner); rewritemeta-canonical and stable. A signed
  v1.2.47 APK built from a clean checkout of the tag sits in `build/release-v1.2.47/AdaptKey.apk` (gitignored,
  sha256 31cbcb1d...af04b); it must be attached as `AdaptKey.apk` to a GitHub release for tag v1.2.47 BEFORE
  the metadata goes to the MR, since `Binaries:` resolves to that URL. Keystore copy and worktree removed.
- **First reproducible-builds pipeline (#2877892700, 2026-09-24): everything green except `fdroid build`,**
  **whose comparison found exactly ONE differing file** in the 912-entry APK: `META-INF/version-control-info.textproto`
  (AGP embeds the git revision there). The reference APK, built from a `git worktree`, had
  `generate_error_reason: NO_VALID_GIT_FOUND` (a worktree's `.git` is a file AGP can't use); F-Droid's real
  clone yields `revision: "8a879342..."`. Fix without any code change: rebuild the release APK from a normal
  `git clone` checked out at the tag (file now contains the same revision, verified: only that entry differed
  from the worktree build, cert unchanged) and replace the GitHub release asset. LESSON for every future
  release APK: build from a real clone at the tagged commit, never a worktree. Durable alternative for the
  next version bump: `buildTypes { release { vcsInfo.include = false } }` (AGP 8.7 supports it) so the file
  disappears from both builds.
- **Second reproducible-builds run (2026-09-24, after replacing the v1.2.47 release APK): `fdroid build`**
  **passed - the comparison against the developer APK succeeded - but the next job `check apk` failed on**
  **`found extra signing block 'Dependency metadata'`.** That blob is AGP's default `dependenciesInfo`; fixed
  for good in app code (D-481, §505, v1.2.65: `dependenciesInfo.includeInApk/includeInBundle = false` plus
  `vcsInfo.include = false`) rather than by re-signing the old v1.2.47 APK, since every later release APK
  would otherwise hit the same check. The MR is therefore retargeted from v1.2.47 to v1.2.65 (`versionCode`
  561, commit `8c12bf2`): metadata regenerated (rewritemeta-canonical, stable, CR-free payload), signed
  v1.2.65 APK built from a real clone at the tag (`build/release-v1.2.65/AdaptKey.apk`, sha256 9d50ee20...
  429d, cert unchanged, no vcs entry). Required order, because `Binaries:` resolves to the release asset and
  `checkupdates` compares the newest tag against `CurrentVersion`: push `main` + tag `v1.2.65`, create the
  GitHub release `v1.2.65` with the APK, THEN upload the metadata.
- **Third run (v1.2.65): metadata/vcs/signing-block problems gone, but the comparison found two differing**
  **APK entries, `classes.dex` and `assets/dexopt/baseline.prof`.** Traced to the actual cause instead of
  guessing: downloaded F-Droid's kept failed build from the job artifacts, parsed both dex files and compared
  method by method - identical string/type/method tables, exactly two methods differed
  (`Umlaut.unfold`, `DataDiacriticFolding.unfold`, +5 code units each): my build had an extra Kotlin
  `Intrinsics.checkNotNullExpressionValue(..., "toString(...)")` after `current.toString()`, F-Droid's did
  not, though the source of both files is unchanged since v1.2.47 (whose dex matched). Cause: the local
  Gradle build cache (`org.gradle.caching=true`) served a stale `compileReleaseKotlin` result into a fresh
  clone. Proof: rebuilding the same tag from a fresh clone with `--no-build-cache --no-configuration-cache`
  gives an APK whose 912 entries all equal F-Droid's build. **RELEASE RECIPE (must be followed for every APK
  that goes to a GitHub release): fresh `git clone` (never a worktree), checkout the tag, then `./gradlew
  :app:assembleRelease --no-build-cache --no-configuration-cache`.** The day-to-day build keeps its caches.
  Replacement `build/release-v1.2.65/AdaptKey.apk`: sha256 ea78b962...d405, cert unchanged, no vcs entry, no
  dependency-metadata block.
- **linsui's suggestion on the v1.2.65 metadata (2026-09-24): delete the `output:` line - correct.** Checked in
  fdroidserver's `build.py` rather than taking it on faith: for `gradle: yes` the APK is searched at
  `<build dir>/<subdir>/build/outputs/apk/release/*.apk`, so with `subdir: app` `output:` is redundant (it was
  only needed in July because the missing `subdir` made fdroidserver look in the repo root, where no
  `build/outputs` exists - i.e. the reviewers' `subdir` request also explains the original "Failed to find any
  output apks"). Local scratchpad copies and the API payload updated to match; rewritemeta-canonical, stable.
  Plan: let the running pipeline finish first, then apply the suggestion in the GitLab UI ("Apply
  suggestion" needs no token).
- **FINAL STATE (2026-09-24): MR !44142 is technically complete and only waits for the F-Droid maintainers'**
  **merge.** Target version v1.2.65 (`versionCode` 561, commit `8c12bf2`), tag `v1.2.65` and GitHub release
  `v1.2.65` (asset `AdaptKey.apk`, sha256 ea78b962...d405, cert `3201509b...ee3666e`) are live; the MR's
  `metadata/de.froehlichmedia.adaptkey.yml` on GitLab is byte-identical to `scratchpad/
  de.froehlichmedia.adaptkey.yml` (no `output:` - removed by linsui's suggestion, commit `b8eb5d60` which he
  applied himself; 0 `
` bytes). Pipelines #2878000291 (user's) and #2878075642 (linsui's commit) both
  green, all 9-10 jobs including `fdroid build` (reproducible comparison against the GitHub APK) and
  `check apk`. All reviewer comments (duckniii/seeker, linsui, Licaon_Kter) are answered/resolved. The
  scratchpad files `upload-metadata.ps1` (hidden token prompt, PUT via the Repository Files API) and
  `gitlab_api_payload.json` remain as the upload route if the metadata ever needs changing again; tokens
  were only ever typed into the user's own PowerShell, never used by Claude (one was pasted into the chat
  by mistake and had to be revoked).
- **2026-09-24, later: linsui labelled the MR `reproducible-builds` and rebased the source branch onto the
  current `fdroid:master` (5090 commits) - the branch's commit hashes changed (e.g. his suggestion commit
  `b8eb5d60` is now `35ba64af`), the file content did not (re-checked: still byte-identical to the scratchpad
  copy). A fresh MR pipeline (#2878195833) started on the rebased head; MR reads "ready to merge by
  maintainers". One thread is still formally open - the one where the user asked whether reproducible builds
  were a blocker (linsui: "So why not?"), answered by enabling them; the user can resolve it.**
- **RELEASE RECIPE for every future F-Droid-relevant version (F-Droid compares its own build with the GitHub**
  **APK, so any deviation fails):** (1) fresh `git clone` of the repo, never a `git worktree`; (2) check out
  the tag; (3) `./gradlew :app:assembleRelease --no-build-cache --no-configuration-cache` with the
  keystore copied in (remove it afterwards); (4) verify with `apksigner` (cert `3201509b...ee3666e`); (5)
  attach as exactly `AdaptKey.apk` to the GitHub release of that tag. After the MR is merged, F-Droid picks
  up new tags automatically (`AutoUpdateMode: Version`, `UpdateCheckMode: Tags`) - no new MR needed - but
  the release asset MUST exist before/with the tag being noticed, and pushing a tag whose `versionCode` is
  higher than the metadata's `CurrentVersion` while the MR is still unmerged makes the MR's `checkupdates`
  job fail. `dependenciesInfo`/`vcsInfo` are already switched off in `app/build.gradle.kts` (D-481).
- **2026-09-24, later: R8 request (linsui) DONE.** v1.2.66 (`versionCode` 562, commit `83def9e`) tagged, built from a fresh clone (sha256 6b5baa58...d53c, cert unchanged), GitHub release live, metadata retargeted and uploaded via the API; pipeline #2880033658 green incl. `fdroid build` (reproducible) and `checkupdates`. Only the reply to linsui and the maintainers' merge remain.
- **MR !44142 MERGED (2026-09-26, 19:20 MESZ) by linsui, squashed into `fdroid:master` as `d99ede6d`. LIVE**
  **on F-Droid as of 2026-09-27:** https://f-droid.org/packages/de.froehlichmedia.adaptkey/ serves v1.2.66
  (562), "hergestellt sowie signiert vom Originalentwickler" (reproducible build confirmed by F-Droid's own
  infra, not just the MR pipeline). AdaptKey is now a normal F-Droid app - end of the whole MR-review arc
  that started with the original submission; only ordinary future releases (RELEASE RECIPE below) remain.
- **2026-09-28: v1.2.70 (`versionCode` 566) released by RELEASE RECIPE** - tag `v1.2.70` on `88d6ac1`, fresh-clone APK sha256 6a2c6da5...4954 (cert unchanged, no vcs/dependency block), GitHub release asset verified byte-identical. First release after the merge: no MR/metadata upload, F-Droid's bot (`checkupdates`, `AutoUpdateMode: Version`) is expected to add the build entry itself; waiting for it to appear on f-droid.org.
- **2026-10-26: v1.2.80 (`versionCode` 576) released by RELEASE RECIPE** - first release since v1.2.70, so F-Droid/GitHub jump 566 -> 576 in one step (v1.2.71-78 were never tagged/released; untagged-intermediate precedent). Tag `v1.2.80` (annotated, "AdaptKey 1.2.80") on `6833cfb`, the round's bump commit. Fresh local clone at the tag, `--no-build-cache --no-configuration-cache`, keystore copied in and removed afterwards; APK sha256 ca65ee5a...b42ee, cert `3201509b...ee3666e` unchanged (apksigner-verified), 910 zip entries, no vcs/dependency-metadata block. GitHub release `v1.2.80` live with the asset exactly `AdaptKey.apk` (37,154,456 bytes); F-Droid's bot is expected to pick the tag up automatically (`AutoUpdateMode: Version`). The release carries the external PR #11 gesture toggles (§520) plus everything from v1.2.71 on.
- **2026-10-26: v1.2.82 (`versionCode` 578) released by RELEASE RECIPE** - the D-502 discoverability round (§521+§522). v1.2.81 (577) rides along untagged (untagged-intermediate precedent). Tag `v1.2.82` (annotated, "AdaptKey 1.2.82") on `93a463b`, the round's bump commit; pushed together with the device-confirmation docs commit. Fresh local clone at the tag (`build/release-v1.2.82/`, keystore copied in and removed afterwards), `--no-build-cache --no-configuration-cache`; APK sha256 1df4b0ed...dfe98, cert `3201509b...ee3666e` unchanged (apksigner-verified), 910 zip entries, no vcs/dependency-metadata block. GitHub release `v1.2.82` live with the asset exactly `AdaptKey.apk` (37,154,456 bytes, re-downloaded and sha256-verified byte-identical to the local build). F-Droid's bot is expected to pick the tag up automatically (`AutoUpdateMode: Version`).
- **2026-10-27: v1.2.87 (`versionCode` 583) released by RELEASE RECIPE** - the D-503 round (§523-§526). v1.2.83-86 ride along untagged (untagged-intermediate precedent). Tag `v1.2.87` (annotated, "AdaptKey 1.2.87") on `63c6657`, the round's bump commit; pushed together with the book-keeping docs commit (the 42nd pruning pass, `63684d2`). Fresh origin clone at the tag (`build/release-v1.2.87/`, keystore copied in and removed afterwards), `--no-build-cache --no-configuration-cache`; APK sha256 e7b9d377...787, cert `3201509b...ee3666e` unchanged (apksigner-verified), 910 zip entries, no vcs/dependency-metadata block. GitHub release `v1.2.87` live with the asset exactly `AdaptKey.apk` (37,170,840 bytes, re-downloaded and sha256-verified byte-identical to the local build). F-Droid's bot is expected to pick the tag up automatically (`AutoUpdateMode: Version`).
- **2026-10-29/30: v1.2.93 (`versionCode` 589) released - but its first GitHub APK was NOT a RELEASE RECIPE**
  **build; F-Droid's reproducible check failed (issue #14, linsui, 2026-10-30) and the asset was replaced.**
  The D-505/D-506/D-507 round (§528-§532; v1.2.88-92 ride along untagged, untagged-intermediate precedent).
  Tag `v1.2.93` (annotated) on `d2c7d5a`, the round's docs commit; the GitHub release went live 2026-10-29
  20:13 UTC WITHOUT a documented RECIPE run, and the uploaded APK did not match a clean build: of 910 zip
  entries exactly two differed (`classes.dex` 1,969,808 vs 1,969,788 B, plus its derived
  `assets/dexopt/baseline.prof`), with identical string pools (16,430 strings; only the embedded `~~R8`
  `pg-map-id` marker differs) and 207 of 2,416 methods differing at identical instruction sizes, spread
  across app, kotlin-stdlib AND onnxruntime code - the stale-Gradle-task-output signature (D-505's failure
  class, minus the Intrinsics marker), not a source difference. Root cause afterwards confirmed by the user:
  the uploaded APK was his own day-to-day test build of the main checkout, uploaded believing it current -
  and the version-bump rules line "A plain F-Droid build requires no version bump - it builds the tagged
  commit as-is" could be read as blessing exactly that; it was rewritten (local rules file) to point at the
  RELEASE RECIPE explicitly. F-Droid's side: the checkupdates bot
  generated MR !54866 ("Update AdaptKey to 589") 2026-10-30 04:24 UTC and its `fdroid build` pipeline failed
  (the log has since been deleted from GitLab; the underlying mismatch is proven locally); the production
  buildserver, meanwhile, rebuilt 583 the same morning and it MATCHED - fresh proof that the local RECIPE
  toolchain is byte-faithful to F-Droid's. Fix without any code change: rebuilt per RECIPE (fresh clone at
  `d2c7d5a`, `--no-build-cache --no-configuration-cache`, keystore copied in and removed afterwards) to
  `build/release-v1.2.93/AdaptKey.apk` - sha256 ab54f878...d6e5116, 37,195,228 bytes, versionCode 589
  (aapt2-verified), cert `3201509b...ee3666e` unchanged (apksigner-verified), 910 zip entries, no
  vcs/dependency-metadata block. The GitHub release asset `AdaptKey.apk` gets replaced with exactly this APK
  (old asset sha256 0166672351...32b0); the tag stays as-is, no version bump (asset-only fix, the v1.2.47
  precedent). After the replacement and a green re-run of the bot MR's pipeline, the next nightly verifies
  589. See History §533.
- **2026-10-31: v1.2.97 (`versionCode` 593) released by RELEASE RECIPE** - the D-508/D-492-paste/D-490/D-500
  round (§534-§537; v1.2.94-96 ride along untagged, untagged-intermediate precedent). Tag `v1.2.97`
  (annotated, "AdaptKey 1.2.97") on `251dc3a`, the round's docs commit (the closure round for D-508,
  D-490, D-19/G-03 and D-486). Fresh origin clone at the tag (`build/release-v1.2.97/`, keystore copied in
  and removed afterwards), `--no-build-cache --no-configuration-cache`; APK sha256 ffbd0cb2...dbd8,
  37,250,424 bytes, versionCode 593 (aapt2-verified), cert `3201509b...ee3666e` unchanged
  (apksigner-verified), 910 zip entries, no vcs/dependency-metadata block, v2-only signing block. GitHub
  release `v1.2.97` live with the asset exactly `AdaptKey.apk` (re-downloaded and sha256-verified
  byte-identical to the local build). F-Droid's bot is expected to pick the tag up automatically
  (`AutoUpdateMode: Version`).
- **2026-11-13: v1.3.18 (`versionCode` 618) released by RELEASE RECIPE** - everything since v1.2.97 in
  one step (§538-§556: the Alt-Belegung reform, glide typing's full development R1-R3 and its personal
  R3 calibration, the layout/popup/page-navigation rounds, the D-540 gesture root-cause fix; versions
  1.2.98-1.3.17 ride along untagged, untagged-intermediate precedent). Tag `v1.3.18` (annotated,
  "AdaptKey 1.3.18") on `fddab82`, the round's docs commit (D-543/D-542 device-confirmed). Fresh origin
  clone at the tag (`build/release-v1.3.18/`, keystore copied in and removed afterwards),
  `--no-build-cache --no-configuration-cache`; APK sha256 6995d1b3...895a, 37,307,972 bytes,
  versionCode 618/versionName 1.3.18 (aapt2-verified), cert `3201509b...ee3666e` unchanged
  (apksigner-verified), 910 zip entries (entry names identical to v1.2.97's), no vcs/dependency-metadata
  block, v2-only signing block. GitHub release `v1.3.18` live with the asset exactly `AdaptKey.apk`
  (re-downloaded and sha256-verified byte-identical to the local build). F-Droid's bot is expected to
  pick the tag up automatically (`AutoUpdateMode: Version`).
- **2026-11-22: v1.3.29 (`versionCode` 629) released by RELEASE RECIPE** - the english-dictionary-quality
  plan (§557+, D-567..D-575, one bump) plus its data riders D-576..D-579 (EN named residuals, DE pack 53
  -> 54, BUNDLED_DICTIONARY_VERSION 2 -> 3, catalogue 52 -> 54) and the D-580 docs park; versions
  1.3.19-1.3.28 ride along untagged, untagged-intermediate precedent. Tag `v1.3.29` (annotated, "AdaptKey
  1.3.29") on `0d8bd52d`, the round's closing docs commit (D-580 parked per user instruction). Fresh
  origin clone at the tag (`build/release-v1.3.29/`, keystore copied in and removed afterwards),
  `--no-build-cache --no-configuration-cache`; APK sha256 88bf9652...c92f, 37,138,656 bytes, versionCode
  629/versionName 1.3.29 (aapt2-verified), cert `3201509b...ee3666e` unchanged (apksigner-verified), 910
  zip entries (entry names identical to v1.3.18's), no vcs/dependency-metadata block, v2-only signing
  block. GitHub release `v1.3.29` live with the asset exactly `AdaptKey.apk` (re-downloaded and
  sha256-verified byte-identical to the local build); the `gh` keyring token had gone stale, the release
  went out via the REST API with the credential-manager token instead. F-Droid's bot is expected to pick
  the tag up automatically (`AutoUpdateMode: Version`).
- **2026-11-30: v1.4.20 (`versionCode` 656) released by RELEASE RECIPE** - the whole dictionary-quality
  arc since v1.3.29 in one step (§570-§616: the EN/DE sweeps and the DE confusables healing, bigram
  revision, the German messaging register, the language-pack UI with the space-bar update marker and
  quality scores, the D-604 minor-version milestone 1.4.12 closing the plan, and the D-605..D-615
  autocorrect/behaviour rounds; versions 1.3.30-1.4.19 ride along untagged, untagged-intermediate
  precedent). Tag `v1.4.20` (annotated, "AdaptKey 1.4.20") on `06e86a34`, the D-615 round's concluding
  bump commit. Fresh origin clone at the tag (`build/release-v1.4.20/`, keystore copied in and removed
  afterwards), `--no-build-cache --no-configuration-cache`; APK sha256 d5696294...f91d9, 37,159,732
  bytes, versionCode 656/versionName 1.4.20 (aapt2-verified), cert `3201509b...ee3666e` unchanged
  (apksigner-verified), 910 zip entries (entry names identical to v1.3.29's), no vcs/dependency-metadata
  block, v2-only signing block. GitHub release `v1.4.20` live with the asset exactly `AdaptKey.apk`
  (re-downloaded and sha256-verified byte-identical to the local build); `gh` was re-authenticated since
  the v1.3.29 REST detour. F-Droid's bot is expected to pick the tag up automatically
  (`AutoUpdateMode: Version`).
- **2026-12-03: v1.4.24 (`versionCode` 660) released by RELEASE RECIPE** - the D-616 English Ledger
  Catch-Up (five data rounds), the D-617 post-round regression sweep (Bosch/Bösch de pack 64, the
  personal-only next-word casing, the chip-tap hyphen-chain leak) and D-618 (the verbatim chip's own
  setting + the chip-commit space, device-confirmed same day); versions 1.4.21-1.4.23 ride along
  untagged, untagged-intermediate precedent. Tag `v1.4.24` (annotated, "AdaptKey 1.4.24") on `352297df`,
  the round's closing docs commit (D-618 device-confirmed, title trim included). Fresh origin clone at
  the tag (`build/release-v1.4.24/`, keystore copied in and removed afterwards), `--no-build-cache
  --no-configuration-cache`; APK sha256 18e658e3...1737, 37,178,204 bytes (byte-identical to the
  close-out commit's documented device-glance build), versionCode 660/versionName 1.4.24
  (aapt2-verified), cert `3201509b...ee3666e` unchanged (apksigner-verified), 910 zip entries (entry
  names identical to v1.3.29's), no vcs/dependency-metadata block, v2-only signing block. GitHub release
  `v1.4.24` live with the asset exactly `AdaptKey.apk` (re-downloaded and sha256-verified byte-identical
  to the local build). F-Droid's bot is expected to pick the tag up automatically
  (`AutoUpdateMode: Version`).
- **Still open:**
  - The next release: tag it and follow the RELEASE RECIPE above - F-Droid picks up new tags automatically
    (`AutoUpdateMode: Version`, `UpdateCheckMode: Tags`), no new MR needed.
  - Optional cleanup, not urgent: the stray local-only tags `backup-before-bigram-fix-20260906`, `v1.0.24`
    and the superseded `v1.2.46` were never pushed and are invisible to F-Droid; delete or keep, no effect.
  - `de-DE` screenshots - RESOLVED (2026-09-17): recovered byte-identical from git history (`00a9cc6~1`,
    the `en-US` folder's own original German-language placeholder captures) into their own
    `fastlane/metadata/android/de-DE/images/phoneScreenshots/`, no new capture needed. `el-GR` and every
    other installable-only language's own screenshots are deliberately **not** tracked as their own separate
    backlog item any more - see the native-speaker-review bullet under "D-280/D-281 follow-up" below, which
    this folds into.

## Guardrail - Read Before Touching `onUpdateSelection` / Composing State

D-139 (§99-§101 in the spec) took three real device-log tracing rounds to actually fix. Any change to
`AdaptKeyService.onUpdateSelection()`, `reclaimSurroundingWord()`, `composingAnchor`, or the batch-edit
sequencing around them must keep spec §99-§101's three stated invariants intact - see that section's
"Guiding Principle" note before touching this area, not a full re-audit every time.

## Reserve Ideas (Deferred, Not Forgotten)

Design ideas that were seriously considered, confirmed technically workable, but deliberately not implemented
because the problem they would solve turned out not to be the actual bottleneck. Kept here (not just buried in
History.md's append-only log) so they are not lost if the situation that would justify them ever recurs.

- **`android.os.CancellationSignal` for a genuine mid-query SQLite abort** (discussed during the D-212/WAL
  round, see history §136). Confirmed technically real - Android wires it to `sqlite3_progress_handler`, a
  true mid-query interrupt, not just a pre-check - and confirmed it would NOT need to break
  `DictionarySuggestionProvider`/`DictionaryStore`'s deliberately Android-free testable abstraction: since all
  SQL work already funnels through one single-threaded executor, the cancel state could live entirely local to
  `SqliteDictionaryStore` itself via a narrow, additional (non-interface) method. **Status: not needed.** The
  D-207-D-221 investigation (closed, history §145) found the real cost was synchronous computation itself
  (redundant per-candidate queries, unbounded bucket scans, unconditional per-keystroke searches) - not
  discarded/wasted background work a mid-query abort would have addressed; the existing cooperative
  `isCancelled: () -> Boolean` polling (D-211/D-216) already covers the "stop a superseded background search
  between candidates" case adequately. Revisit only if a future profiling round again points at wasted,
  actually-superseded query time (not raw computation cost) as the dominant remaining factor.

- **A real fastText/ONNX model behind the existing `LanguageClassifier` interface**, as an alternative to the
  current on-device character-trigram classifier (A-03), if language-detection accuracy ever becomes the
  bottleneck. Purely optional - no known accuracy problem has actually motivated this yet.

- **Keyboard-reachability-weighted typing cost, baked into the *primary* correction-cost computation itself**
  (the user's own idea, discussed while designing D-356's tie-break fix). The thought: a character only
  reachable via long-press/AltGr on the active layout is real, independent evidence of deliberate intent -
  more so than a plain primary-key tap - so it could carry a real cost surcharge (the user's own suggestion:
  "vielleicht äquivalent zu vier einfachen Buchstaben") inside [CorrectionConfidence]'s own cost model, not
  merely as a tie-break. Confirmed technically real in principle, but explicitly **not** pursued: it would
  need a wholly new, currently-nonexistent per-layout/per-language "character reachability" cost table
  (derived from `letterHints`/each layout's own long-press alternatives), and - more importantly - it would
  touch the same primary cost computation `CorrectionConfidence`/`AutocorrectAggressiveness` already
  calibrated against a real regression corpus (D-353's own worked numbers: Ohren/Ihren, ddr/der, due/die,
  komplett, ...), risking reopening one of those for a benefit that, so far, is entirely hypothetical - no
  confirmed case exists where D-356's own tie-break (below) is actually insufficient. **Status: not needed
  yet.** D-356's tie-break-only fix (never able to out-rank a candidate with a genuinely lower folded cost,
  by construction) fully closed the one confirmed real case. Revisit only if a future concrete report shows
  a diacritic-preserving candidate losing *outright* (not merely tied) against a diacritic-discarding rival
  with a genuinely different folded cost - a case the tie-break structurally cannot reach.

## Open TODOs / Known Limitations (Not Yet Actioned)

Confirmed real, deliberately not fixed yet - flagged here so a future session does not have to rediscover
them, and does not fix them silently without the user's own go-ahead first (this project's own rule for
non-trivial changes).

- **D-567 [EN-Veto-Blocker entfernt] - IMPLEMENTED (§567, data-only, de pack 52 -> 53, no app bump) - NOT yet device-confirmed: the
  D-106 foreign-language veto no longer blocks the silent corrections "mut"->"mit" and "dur"->"dir" - the D-558 device test's missing
  half.** Root cause: the ENGLISH bundled dictionary knew the Rausch artefacts `mut` (4) and `Dur` (11), so German-mode typing of
  either token was `knownInOtherLanguage` -> `suppressAutocorrect` (AdaptKeyService) before any correction search. Data fix only:
  `mut`/`Dur` removed from `app/src/main/assets/en/dict.tsv` plus the generated flexion `muts` (2, orphaned by the removal - caught by
  `dictionaries/quality_gate.py`'s orphan check), 116,248 -> 116,245 rows; de `Dur` 501 -> 100 (below the 300 floor), de pack
  `version.txt` 52 -> 53, `adaptkey-lang-de.zip` rebuilt and byte-verified. Effect at MEDIUM: "mut"->"mit" 1,304x -> 1.0 silent,
  "dur"->"dir" 127x -> 0.78 >= 0.75 silent, and the D-558 gate keeps withholding a capital (0.78 >= 0.30 chip bar) exactly as the
  device test calibrated it. Gates PASS on both cuts, EN confusables blacklist anchors neither token (checked), 2,007 tests green.
  Plan `english-dictionary-quality.md`, round M1; the plan's pruning core (M2/M3/M11) follows.
- **D-568 [EN-Funktionswort-Flexionen gefegt] - IMPLEMENTED (§568, data-only, no bump) - NOT yet device-confirmed: `ands` (292,861, rank 6) and 52 sibling
  artefacts removed from `app/src/main/assets/en/dict.tsv` - the EN top-25 is a clean function-word list now.** The plan's M2. merge_wiktionary.py's
  Median-ratio mint had given the closed class fake paradigms, ranked at the very top (`thats` 27, `withs` 28, `atting`/`atted` 39, `thises` 61,
  `weres` 56, minted verb families of while/about/up/off/can/...). Review-list method: broad generator (lemma-of-function-word + shape rules) -> 164
  candidates -> 53 removed (116,245 -> 116,192), every genuine word kept (bees/beings/toes/mining/near-verb-family/acronyms; `ins` goes - it deadens
  the D-106 veto for a top German contraction; `ups`/`outs`/`pasts`/`haves`/`overs` stay as real secondary readings). No survivor lemma-links into
  the set, bigram.tsv mentions none of them, quality gate PASS, data-test subset green.
- **D-569 [DE↔EN-Überschneidungs-Sweep] - IMPLEMENTED (§569, data-only, no bump) - NOT yet device-confirmed: 346 German-corpus rows leave
  `app/src/main/assets/en/dict.tsv` (116,192 -> 115,846) and the D-106 veto's victim census drops from 380 to the reviewed 57-word whitelist.** The plan's M3
  with the decided thresholds (EN freq <= 20, de freq >= 300): removed all German function/common words with no English reading (`eine`, `ist`, `Sich`,
  `nach`, `dir`, `Stadt`, `sein`, ... incl. 34 mojibake rows of the same leakage), German-only proper spellings and admin compounds; kept 57 reviewed
  genuine English words/inflections/acronyms and English-verbatim place names (`spiel`, `mutter` the English verb, `bier`, `krone`, `Praxis`, `Grad`,
  `Lieder`, `Koran`, `Zug`, `Minden`, ... - for these the veto's suppression is its correct behaviour for English loans inside German text). A
  dangling-lemma guard removed 23 generated dependents transitively (`ists`, `seins`, `dirs`, ...). Above-threshold leakage (`und` 217, `Das` 151,
  `Dar` 127, `der` 778) is the named accepted residual per the decided EN<=20 threshold. Census file `scratchpad/d569_m3_candidates.txt`; gate PASS,
  data-test subset green.
- **D-570 [EN-Namen-Sweep] - IMPLEMENTED (§570, data-only, no bump) - NOT yet device-confirmed: 26,897 rows leave `app/src/main/assets/en/dict.tsv`
  (115,846 -> 88,958) - the Mueller/Schuster lesson lands in English.** All 29,180 PROPER_NOUN-only rows classed: keeps (months, 1,881 all-caps
  acronyms, demonyms, countries/regions/major cities, the reviewed >200 band keeps - US states, mythology, universities, brands/tech, religions,
  geologic periods, languages, the city-name collisions Madison/Charlotte/Victoria/Austin/Jackson/Hamilton), removals (the <=200 biography/place
  tail 25,966, all reviewed >200 persons, splitters Los/Angeles/San/Francisco/York, mojibake, terror orgs, franchise/corporate fragments, and the
  force-cap-only class - `United` 18,662! `Gulf`, `Bureau`, `Testament`, ... whose genuine English reading is lowercase with no lowercase row). The
  NOUN,PROPER_NOUN class keeps its real generic readings (demonyms -> M7) and loses 40 reviewed top persons + 35 minted surname plurals (John 10,247
  out - "a john" is slang; Christian/Jack/Frank/Ford/Kaiser stay). Class 3: the occupation twins enter lowercase with the surname's corpus frequency
  (smith 2068, cook? no - OTHER-tagged trade rows stay; smith/miller/cooper/wright/baker/potter/mason/chandler/fletcher in, Masons/Chandlers
  retargeted to lowercase plurals). Gate PASS, data-test subset green.
- **D-571 [EN-Kontraktionen] - IMPLEMENTED (§571, data-only, no bump) - NOT yet device-confirmed: 43 apostrophe rows enter `app/src/main/assets/en/dict.tsv` - don't 62,000, it's 55,000, I'm 46,000 ... ma'am 1,000.** The dictionary had ZERO apostrophe entries (verified) - D-544 built the word-character mechanics and the corpus tokenisation meant contractions never existed to count. Fixed documented rank list per §4-3 (no corpus calibration pattern exists), scaled to this dictionary's range so don't sits between not/have. Unlocks: "dont" -> "don't" cost-1 at saturation confidence, "don" prefix completion, sentence-start "Don't"; veto untouched (exact-token match). Gate PASS, data-test subset green; M9 pins the D-544 path end to end.
- **D-572 [EN-Pinning-Stoppwörter] - IMPLEMENTED (§572, v1.3.29/629) - NOT yet device-confirmed: `EnglishRules.pinnedContinuationStopwords()` populated - after the/of/and no Wiktionary-noun pins any more.** The plan's M6, the plan's only app-code round (bump 1.3.28 -> 1.3.29/629). Same Variant B left-side gate as German's D-503-followup, with English's own curated list: articles, conjunctions, the closed preposition set, demonstratives, and - deliberately broader than German - pronouns/possessives and the auxiliary/copula/negation family (EN corpus continuations after pronouns are equally generic, unlike German's personal "ich -> bin/habe"). Modals deliberately pinnable (personal-signal rationale). Continuation data untouched - only the pinning is suppressed. `LanguageRulesTest` +1; 2,008 tests green; `:app:assembleRelease` green; spec S-07 D-572 addendum.
- **D-573 [EN-Konfusables geheilt] - IMPLEMENTED (§573, data-only, no bump) - NOT yet device-confirmed: zero silent-autocorrect confusable pairs remain outside the (minimal) blacklist.** The plan's M5, the open EnglishRules TODO: 1,026 pairs at/above AGGRESSIVE's auto bar (0.70; 813 at MEDIUM's 0.75) reviewed word by word - 780 genuine-English rare sides raised to ceil(safeFreq/75) (ratio <= 75 -> override score <= 0.695, below every level: CAUTIOUS 0.90/MEDIUM 0.75/AGGRESSIVE 0.70, read from AutocorrectAggressiveness; bump capped at ~2.1% of the rival's presence, no ranking distortion), 134 reviewed junk rare sides removed (fragments/foreign rows/minted junk/name rows/systemd brand; raising junk would have put it in the top ranks), 14 dangling-lemma dependents dropped transitively. Blacklist stays minimal (5 entries unchanged - its words are already cured). The 0.70 chip tier below the bar remains the documented §457-accepted residual (ignorable suggestions). Re-scan: 0 non-blacklisted pairs at/above any auto bar; gate PASS, data-test subset green. M9 pins the headline pairs.
- **D-574 [EN-Großschreibung: Re-Tagging] - IMPLEMENTED (§574, data-only, no bump) - NOT yet device-confirmed: 4,286 NOUN,PROPER_NOUN rows re-tagged to NOUN,OTHER (D-441 convention) - typed "china vase"/"ottoman"/"sir" stay small, the 214 always-capital exceptions keep their force-cap.** The plan's M7, policy (a) with the audited-class scope: the demonyms/language/religious adjectives and their plurals (American 15,027, Christians, Nazis, Bible/Quran/Yahweh, ...) stay untouched (rule 4, correct English behaviour); everything else of the 4,500-row class falls to rule 5 (typed lowercase stays, typed capital preserved by rule 1, NOUN signal for A-05 survives). Named residuals: French/Greek carry VERB/ADJECTIVE (already rule-5 ambiguous), the PROPER_NOUN-only polysemes (Turkey the bird, hamlet/general-class) are a future round. Calibration cases verified; gate PASS, data-test subset green.
- **D-575 [EN-Pipeline + Regression] - IMPLEMENTED (§575, test/script/docs-only, no bump): the closing round.** M9's `EnglishDictionaryQualityEvaluationTest` +7 pins over the real data (veto blockers gone AND mut->mit/dur->dir fire on the German side; top-25 pinned exactly; veto census inside the whitelist; dont chips to don't; fir/for+tic/tis+wad/was ratios <= 75; china/ottoman/sir lowercase, american/germans force-cap). Two on-the-spot fixes: fir 2495 -> 2577 (a §457-era raise with zero margin vs the documented D-573 floor), and the M4 correction - dont->don't is CHIP-ONLY (the cost-2 INDEL keeps the silent bar closed by the cost model; D-544's suggestion promise works, first chip + prefix completion). M8: `dictionaries/en/build_en_dict.py` verify (gates + confusables invariant + contraction coverage + veto census vs the new `veto_victims_whitelist.txt` single source + version stamp `dictionaries/en/version.txt` 1/en + sha256 record; canonical chain in its header), `quality_gate.py --lang en` (known-artefact denylist + apostrophe floor), EN bigram source documented in guide §7b. 2,015 tests green; BUILD VERIFY: PASS.
- **D-576 [EN-Reste: Leakage + Turkey] - IMPLEMENTED (§576, data-only, no bump): the above-threshold German leakage swept (108 rows - der 778, und 217, des 1,111, Das 151, party acronyms, person names the M11 tag-shape cut missed) while the shared-Germanic English vocabulary (hat/fast/gut/bald/rat/...) and the real-reading rows stay; Tower/Golden/Bay-class force-cap worry DISPROVEN (all already OTHER-tagged); the class narrows to `Turkey` 1,258 - re-tagged PROPER_NOUN -> NOUN,OTHER (the bird reading; typed Turkey preserved by rule 1). French/Greek stay documented. Gate PASS, BUILD VERIFY PASS, suite green.
- **D-577 [DE: verwaiste Lemma-Links] - IMPLEMENTED (§577, data-only, de pack 53 -> 54): all 479 orphaned lemma links cleared (dead targets from the D-504 purge; the family veto can never fire across a missing target) - rows kept, links emptied. The DE quality gate passes CLEAN for the first time since D-504; lemma_check PASS; zip rebuilt byte-verified. Full suite green.
- **D-578 [EN-Reseed erzwungen] - IMPLEMENTED (§578, one-constant code round, no app version bump - the data rides 1.3.29/629): `DictionaryLoader.BUNDLED_DICTIONARY_VERSION` 2 -> 3.** Deployment-gap catch before the device test: the plan's EN data rounds are pure asset changes, and without this bump no existing install would ever reseed the bundled EN tables (D-178 mechanism; the D-473-followup lesson in its bundled-data shape - yesterday's 1.3.29 build carried only the data as of D-572 AND would not have reseeded even fresh). Reseed wipes only the bundled tables (learned/blacklist untouched). 2,015 tests green.
- **D-579 [Catalog-Versäumnis: Dur-Fix unterwegs] - IMPLEMENTED (§579, one-line code round, no app version bump): the compiled-in `LanguagePackCatalog` German entry 52 -> 54** - the deployment gap the device repro caught: M1's Dur 501->100 (D-567, pack 53) and D-577's cleanup (pack 54) rebuilt version.txt+zip but left the catalog at 52 (D-497's "version.txt/zip/catalog +1" executed two-thirds - my miss), so every install saw "Installiert" with no update hint and kept typing against Dur=501: dur->dir = 25.4x -> confidence 0.52 < 0.75, chip-only - exactly the device log (autocorrected=null, suppressAutocorrect=false). After the update install: "Update verfügbar" for German -> import pack 54 -> dur->dir fires silently at Mittel (0.78). Bar still offers dir as the tap-able chip meanwhile (D-558's slot). Suite green; fresh APK hash-recorded.
- **D-580 [dur->dir am Gerät: OFFEN] - RESOLVED, device-confirmed (2026-11-22, §580): the root cause was exactly the pending push - the hosted pack was still version 52 (Dur=501); after the push and the pack-54 import dur->dir fires silently on the device (user-confirmed).** Repro log + re-test protocol in History §580; the EN side (mut->mit, D-578 reseed) had already been confirmed live. The english-dictionary-quality plan's device test is complete.
- **D-581 [Markup Artefact Sweep DE+EN] - IMPLEMENTED (§581, data + gate round, de pack 54 -> 55 PUSHED WITH THE ROUND (D-580 lesson applied in-round), bundled-EN reseed 3 -> 4, no app version bump): both dictionaries' markup/entity artefact class removed and gated.** The dictionary-quality-next-level plan's M1, the first round. DE 189,781 -> 189,430: nbsp 134,624 (rank 21) + 12 entity fragments (thinsp/lt/reg/amp/para/copy/dagger/deg/Trade/Bull/Bulls/Divide - Bulls via the lemma-dependency probe), the 333 non-typable rows (embedded space/paren), the archaic rest aßt/buk/wob/gor (removal + gate denylist - the D-206 blacklist mechanism itself was superseded by the D-473-followup), til 26 (EN leakage); text 5,076 -> Text + teleskopmasten -> Teleskopmasten casing renames; keep-lowered per the approved §4 decision (de 13,799 -> 200, jpg 14,825 -> 200, www 153, http/https lowercased + OTHER; Euro/Cent/Yen/Times stay, Pound 65 named as accepted English-leakage residual). EN 88,745 -> 88,732: nbsp 23,034 + nbsps 9,384, GT/Lt/Reg/ndash/mdash/thinsp/deg(s)/middot(s)/apos; the real-word collisions (times/trade/copy/divide/bull/pound/sect/dagger/para/shy/yen) stay; amp/amping/amped STAY per chip decision Option A (real verb family, plan-letter deviation documented); jpg/de/HTTP/HTTPS lowered to <= 200. Bigrams: de -544, en -161 rows. The gate grows TYPEABILITY + the neutral MARKUP-ARTEFACT denylist (base, every language) plus the lowercase-bare-NOUN check + the German artefact denylist under --capitalises-nouns (D-464 flag-keying); both mandated invocations PASS. One understood interaction pinned: AGGRESSIVE's D-477 random-pairs pin now needs the keep-lowered fragment class (de/jpg/www/http/https) excluded from FusionEvaluationTest's `common` - with de at 200 the both-parts-known safeguard accepts so+de->sonde-class fusions of fragment+word pairs (4 pairs, exact replication in scratchpad/d581_fusion_probe2.py; 0 accepted before the sweep, so no level-safety regression). build_en_dict BUILD VERIFY PASS (sha256 341a53f0...); full suite 2,015 green.

- **D-582 [Golden-Set Harness] - IMPLEMENTED (§582, test-only round, no data change, no pack, no bump): the German chat golden set lands - 203 curated cases over the real DE dict+bigram+EN-bundled stores, the three device paths measured (chips via the deferred suggestionsFor pass, silent correction as the AdaptKeyService commit sequence verbatim: diacriticRestoration -> D-106 veto -> autocorrectFor at DEFAULT/MEDIUM, next word via nextWordSuggestions).** The dictionary-quality-next-level plan's M2. Baseline (Vorher for every round after this): chips greeting @3=86% / particle @3=93% / compound @12=100% / chip_pin 100%; silent chat-typo recall 0.44 precision 0.89 (the dakne-class quantified: low-frequency chat targets lose under MEDIUM's 0.75 bar), typo_common 0.70/0.78, umlaut 10/10, silent_pinned 2/2, veto_en + safe_known clean; nextword_chat @12=39% vs common controls 100% (dead contexts measured per case: danke -> empty list, gute -> "Beziehungen und"); gap_lexicon 0/7 and contraction 0/6 (M3's Vorher). Findings: wär (24) silently -> war (81,209) at folded cost 0 - recorded as a real false positive of the current confidence path, candidate material for M5/M7; nich->noch, eurch->durch, mehrr->mehre stay in the stock as measured FPs. Floors committed as rot-guards (greeting @3>=75%, particle @3>=80%, compound @12>=85%, chip_pin @3>=90%, silent recall>=0.30/precision>=0.60, silent_pinned>=0.99, umlaut>=0.85/0.95, nextword_common @3>=70%, nextword_chat @12>=25%, no_silent exact-zero); gap categories print-only and asserted stocked. Ranking constants untouched (the harness is their calibration instrument for a later tuning round with device Gegenprobe). Gates PASS both cuts; full suite 2,020 green (2,015+5).

- **D-583 [German Messaging Register + Contractions] - RESOLVED, device-confirmed (2026-11-28/29, §592/§593/§598; implemented §592, de pack 57/58, 1.3.36/636 device build + 1.3.40/640): der sichtbare Kern des Wörterbuch-Plans - 213 kuratierte Register-Aktionen über dict.tsv (189,592 -> 189,698: +106 neue Chat-Oberflächen tschüss/okay/haha/lg-class + die 12 Apostroph-Kontraktionen geht's..tut's, +107 Anhebungen danke 49->15,000, ich ->15,000, Mal ->8,000, gestern 49->4,000, Grüße/Gruß, mach/GiB-Imperativ-Lesarten), alles im ein-Eintrag-je-wkey-Modell (Case-Kollisionen als Anhebung +OTHER-Tag, nie zweite Oberfläche); golden set 203 -> 211 (+4 Kontraktionen, +2 §6/D-196-Satzanfangs-Cases): gap_lexicon 0% -> 100%, particle 100% @1, greeting 96% @1, contraction 0% -> 20/70/90 (@3-Floor 60 mit der dokumentierten Frequenzgeometrie: ist/war/hat-Nachbarn + Warschau-Präfix-Dominanz auf "wars"), silent typo_chat recall 0.44 -> 0.68, precision 0.89 -> 1.00 (nich->noch-FP weg, die dakne-Klasse feuert); M4-Nachlese wie->geht's 800 im Pack; Q08+Q12 im Ledger gebucht de 26->34 (Q12 damit aktiv-core - en zeigt Q12 fehlend bis D-591, gewollt), version.txt 57, Pack byte-verifiziert, Catalog de 57/Q34; Gates PASS beide Cuts; Lemma-Befund kriegte->Krieg dokumentiert für M10; D-569-Whitelist-Rückrichtung
(och/KP/Wow/ADE/Poste/LOL/Nix/adieu/Maile/Ciao, 70 Zeilen) + D-600-coreMissing-Kaskade
(DEFAULT 8 Klassen, el-Satz re-deriviert, BUNDLED_ENGLISH_CORE_MISSING Q07+Q12) in der Runde
gelöst.** Device-Runde: größtenteils bestätigt (Chips, Kontraktionen, stille Reparaturen, Screen-Labels); gefunden und gefixt im Pack 58: wie→geht's lag auf 800 (Rang 19 von 132 wie-Continuations — das dichteste Bigramm-Fenster) und fiel aus dem 12er-Fenster → auf 2400 angehoben (Rang 3), Golden-Set-Fall ergänzt (212 Fälle, @12 100 %). Pack-58-Import am Gerät verifiziert (Installiert: 58; „v57 · Q34" ist die Catalog-Kopie der 636-App); der „Wie "-Rest ist Personal-Override — das Fenster ist learned-dominiert (Der/In/Das-Klasse) und brennt 3 Slots auf wkey-Duplikate (die/Der, in/In, das/Das); Sofort-Weg: „wie geht's" ein paar Mal tippen (lernt die Oberfläche); nächster kleiner Befund: nextword-Fenster wkey-Dedup (Chip-Entscheidung offen).**

- **D-603 [Nextword Window wkey Dedup] - RESOLVED, device-confirmed (2026-11-28/29, §594-§598; v1.3.37/637 + followups 1.3.38/638 + 1.3.39/639 + close-out 1.3.40/640): der Nutzer-Call auf die Device-Lesung — die beide-Schreibweisen-Regel gilt im Next-Word-Fenster nicht mehr: sobald ein N-Gramm für eine Oberfläche existiert, wird nur diese angeboten. Fix in `orderedContinuations`: Dedup nach folded lowercase vor dem Fenster-Schnitt (die höhere Bewertung gewinnt Slot + Oberfläche), die freien Slots rücken nach; der Chip-Pfad beim Tippen bleibt unangetastet (S-02/D-196), `pinnedContinuations` erbt die deduplizierten Reihenfolge. Test: `NextwordWindowDedupTest` (das Fold-Varianten-Paar Gäste/Gaste als deterministischer Stellvertreter der Device-Case-Duplikate, gleicher Code-Pfad); Suite 2,042 + 2 grün; Bump 1.3.37/637, Catalog de 58/Q34 unverändert (keine Datenänderung). Followup nach Re-Test (§595): der sichtbare Doppel-Chip-Teil kam NICHT aus dem Fenster, sondern aus der Display-Schicht — `expandAmbiguousCasingInPlace` (D-463/S-11 „always offer both") verdoppelte jede §6-mehrdeutige Prediction auf ihren zwei Slots (Cap 8 verdrängte geht's); der empty-composing-Zweig expandiert nicht mehr (Commit-Outcome identisch über §6-capitalise, D-440-followup), der Tippen-Pfad behält beide Oberflächen; Bump 1.3.38/638. Followup 2 nach Re-Test (§596): die Doppel gelöst ✓, aber „Wie “ bot weiterhin kein geht’s — Ursache: die D-438-learned-priority im Store-Cut ohne Deckel (≥12 gelernte wie-Continuations → bundled remainder 0 → die kuratierten Rows strukturell nie im Fenster); Fix: garantiertes bundled-Restkontingent MIN_BUNDLED_NEXTWORD_SLOTS=4 in beiden Stores (D-438-Intention bleibt: persönliche Top-Kandidaten halten ihre Slots, nur der lange learned-Schwanz weicht; der Provider-Score sortiert fair in einem vergleichbaren Raum); Test „a mature learned set cannot starve…“ (15 gelernte wie-Rows vs. bundled wie→geht’s: ohne Fix verhungert, mit Fix Rang 1); Bump 1.3.39/639, Catalog de 58/Q34 unverändert. Close-out (§597, 1.3.40/640): die restlichen Groß-Surfaces waren kein Bigramm-Feature, sondern D-264s Learned-Casing durch `canonicalWordFor` — das Fenster löst Oberflächen jetzt über `bundledCasingOf` (gebündelte Schreibweise = neutral, §6 kapitalisiert beim Commit; gelernte All-Caps ohne gebündelte Lesung bleiben). Device-confirmed 2026-11-29 (§598): "Jetzt sieht es wirklich gut aus."**

- **D-584 [Bigram Revision + EN Refresh] - RESOLVED, device-confirmed (2026-11-28, §591; implemented §590, de pack 56 + the 1.3.35/635 device build): die Bigramm-Revision über beide Wörterbücher - DE bigram 79,393 -> 78,260 (1,230 Junk-Rows raus: 1,213 verwaiste/EN-Leakage/non-alpha-Orphan-Rows + 17 km²-Klasse-Rows dict-bekannter Wörter unter der geschärften letters-or-apostrophes-Regel; 415 Rows durch die ADDs unverwaist; Orphans=0), 162 Geographie-dict-Lücken gefüllt (NOUN,PROPER_NOUN, freq=max(Bigramm-Masse,200); Länder/Regionen/Reise-Inseln/Major-Cities - Madrigal-Klasse Madrid/Istanbul/Kopenhagen/Kiew, `daß` zusätzlich in der Gate-Denylist), die fenster-kalibrierte 113-Paar-Chat-Context-Leiter (maxCandidates=12-Lektion: flache Tiers verdrängen echte Continuations wie ich->mich - Guide §7c Q11 Regel 6; danke->dir 800, gute->nacht 800, Pronomen-Verb-Grids ich 24/du 38/hab 8/wir 5/jetzt 6), EN bigram 79,839 -> 76,719 (3,135 Orphan-Rows raus inkl. non-alpha + gt-Reste; `Greece` als einziger chat-realistischer D-570-Casualty zurück, PROPER_NOUN 1,722; die D-575-Denylist-Köpfe United/Gulf/Bureau/Testament bleiben raus), golden set: nextword_chat @12 39% -> 100% (Floor 25 -> 75 mit Headroom), Silent-Pfad unberührt (M3-Vorher bleibt), chip_pin wieder 100%; Gate +3 Bigramm-Checks (Orphans/non-alpha/Leakage de<->en, sibling-bigram-Trigger) beide Cuts PASS, Q11 im Ledger gebucht de 23->26/en 18->21, Catalog de 56/Q26 + coreMissing-Kaskade +Q11, BUNDLED_ENGLISH_QUALITY 21; Verfahren in Guide §7c Q11 (9 Regeln) + §8; Plan-Abweichung per Nutzer-Call: M4 vor M3 (Pack-Nummern +1 verschoben, Kontraktions-Paare wie "wie geht's" nach M3 verschoben), suite 2,042 grün.**

- **D-585 [Register Calibration Procedure] - IMPLEMENTED (§599, reine Prozessrunde - kein Daten-/Pack-/Ledger-Zell-/Catalog-Wechsel, bewusst ungebuchte wie M2 nach Ledger-Regel 7; Bump 1.3.41/641 + Release-APK sha256 15d9afa2... auf ausdrücklichen Nutzer-Ruf, Doku-Runden bumpen normal nicht - Abweichung dokumentiert): die Register-Kalibrierung als reproduzierbares Verfahren - Guide §7d mit 9 Regeln: (1) Register-Zensus vor jedem Eingriff (~20-40 Chat-Kernwörter gegen enzyklopädische Nachbarn messen; de-Beispiel danke 49/Rang 39.989 hinter jedoch 27.743/Rang 74, bitte nur als Bitte 472, tschüss/okay/haha/super/kriegen/nix fehlen ganz); (2) Floors-Leiter je Klasse als dokumentierte Rangliste (D-571-Muster) mit de-Ankerbändern (15.000 chip-first danke/ich/geht's, 4.000-8.000 Alltag Mal/gestern, 1.000-4.000 Chat, Kontraktionen 15.000...1.500 gestaffelt über/unter den Verbform-Nachbarn) - ausdrücklich de's Form, keine Universalkonstanten; (3) Pflicht-Nachbar-Check gegen die CorrectionConfidence-Ratio-Mathematik (de's war's/wars-Geometrie: war 81.209 + wäre/warst + Warschau-Präfix - Staffelung so, dass die Kontraktion ihre Chip-Slots gewinnt, ohne dass eine getippte war-Form still geflippt wird, chip-first §575, 20/70/90 mit @3-Floor 60); (4) ein-Eintrag-je-wkey (Kollidierende Heben in-place mit getaggteter Lesart, Satzanfang über §6/D-196-Auto-Caps, nie zweite Oberfläche); (5) Review-Liste vor jedem dict.tsv-Schrieb (D-583 fuhr sie als Chip-freigegebene Welle 2); (6) Golden-Set vor/nach, Floors als Rot-Guards mit Headroom statt Ziele (de nachher: greeting 96 % @1, particle 100 % @1, gap_lexicon 0 -> 100 %, still recall 0.44 -> 0.68 bei precision 1.00; Gate-Anker heute: EN-Kontraktions-Köpfe D-575-gegatet, Register-Floors auf den Golden-Set-Rot-Guards, je-Sprache-Gate-Floors als natürliche M11/D-591-Erweiterung benannt); (7) Ledger-/Push-Disziplin (Q12 + Q08 ZUERST, dann version.txt, dann Catalog version+quality+coreMissing, dann gehosteter Push - §7c-Regel 6 wörtlich; das Verfahren selbst bucht nichts); (8) die dokumentierte Blend-Option (OpenSubtitles-Klasse/wordfreq als Build-Zeit-Blend-Input für Packs ohne Floors-Manpower, nie Runtime - die App bleibt offline, Lizenz+Attribution zuerst in CREDITS.md, Blend-Output durch dieselbe Review-Liste, Erst-Bau-Blend bucht nicht, Nachschärfungs-Blend bucht Q12 wie Floors; bewusst nicht verdrahtet, §4-3); (9) die Wurzelheilung (Chip-Ranking und CorrectionConfidence sind log-Frequenz-getrieben, D-227s NOUN_REFERENCE_FREQUENCY-Sättigung referenziert 2000 - nach ehrlichen Chat-Frequenzen trifft die Sättigung seltene Nomen statt enzyklopädisch aufgeblasener Alltagswörter; der D-545-jetzt-Handbump wird zum Verfahrens-Normalfall).** Q12s Klassen-Sektion verweist auf §7d, die §7c-Verweis-Stelle ("D-585's register procedure") hat ihre Heimat. Verifikation: GermanChatEvaluationTest über die unberührten Daten unverändert (greeting 96 % @1, particle 100 % @1, Kontraktion 20/70/90, still recall 0,68/precision 1,00, nextword_chat @12 100 % - der D-583/D-603-Stand gemessen, exakt die Erwartung für eine Doku-Runde); Gates PASS beide Cuts; Suite 2.046 grün. Nächste Runde per §5: M6 (D-586, DE-Konfusables-Audit).

- **D-586 [German Confusables Audit] - RESOLVED (2026-11-29 geschlossen, Nutzer-Call: keine konkret testbare Geräte-Oberfläche - die Runde wirkt in der stillen Korrektur, ihr Nachweis ist Gate-Invariante + Golden-Set-Sicherheitsklasse + Suite statt eines Device-Zyklus; §600, de pack 59; bump 1.3.42/642 + APK, Push = eigener git-Push, der zugleich das gehostete Archiv auf 59 setzt - D-580-Disziplin in-round): der Konfusables-Audit nach dem EN-D-573-Präzedenz - QWERTZ-Scan über das reale de dict: 3.930 Paare über der Chip-Bar, davon 658 stille Paare (>= AGGRESSIVEs 0.70-Known-Override-Bar, aus `AutocorrectAggressiveness` gelesen, nicht geraten) mit 630 verschiedenen seltenen Seiten - wort-für-Wort reviewt (Review-Liste scratchpad/d586_review_list.md, chip-freigegeben): 521 seltene Seiten auf `ceil(sichereFreq/75)` gehoben (Ratio <= 75, Score <= 0.695 unter ALLEN Stufen; Bump <= 1,33 % des Rivalen) - die Chat-Verlierer `werfen` 236->1252 (vs. werden!), `uns` 6000->9282 (vs. und), `hab` 107->167 (vs. gab), `fass`->826 (vs. dass), `küssen`->61, `heben`->196, `liebt`->166, `wen`/`wem`/`wessen`/`wich`/`sehe` + die echten Freq-1-Verbformen (gebt/lädst/denkst/triff/wirf/rann/schrien...) + die D-583-Register-Floors ey/eig/eins/wa/et geschützt statt geopfert; Namen als gehaltene DE-Klasse mechanisch angehoben (Anna/Karl/Berlin-Präzedenz, anders als ENs M11-Purge). 112 Zeilen raus: Fragmente (ck/dx/ln/ij/con...), EN-Strays (`on` 1085! und `do` 437 im DEUTSCHEN dict, his/well/feet/Kitchen...), archaische Schreibungen (saz/dah/Rauh/Sunne/Ehr), unattestierte Zeilen, gemintete FALSCHE Verbformen (gehr/gort/begannt/befundet/verlauft/grifft...), nit (Dialekt - Cure wäre Ranking-Verzerrung), 2 transitive Lemma-Drops; Encodierungs-Drei-Fehler (def/det/res als Raises statt Removes - hätte Junk auf Rang ~top-40 gehoben, exakt D-573s Junk-Raise-Problem) vom Apply-Loop-Verify selbst gefangen und als Removes nachgeholt, Kaskaden-Opfer (dev/ref/ges/tes/ugs) zurückgesetzt bzw. entfernt; 7 Junk-Bigramm-Rows mitentfernt (D-584-Hygiene bleibt 0). Ergebnis: Re-Scan **0 stille Paare >= 0.70 außerhalb der kuratierten Blacklist** (`GermanRules.bundledConfusablesBlacklist()` = {due, sue, ddr, aks} unverändert minimal; due einziges dict-row-Mitglied, Paar durch BUNDLED-Seeding geheilt; Chip-only-Band 0.30-0.70 = akzeptierter Rest, 3.753 Paare, EN-D-573-Politik). Gate +D-586-Invariante (de-Cut: Konfusables-Scan unter --capitalises-nouns, Schwelle 0.70, Python-Spiegel der 4-Wort-Blacklist; LanguageRulesTest pinnt EXAKTE Mengen-Gleichheit, kein Drift möglich). Golden-Set +28 Fälle (210->238): aks gemessen NICHT still korrigiert beim Spec-Default (Unknown-Pfad-Confidence unter MEDIUMs Bar - anders als dur->dir; FP-frei gepinnt mit benanntem M7-Zeiger), kannen weder umlaut-restauriert (Known-Word-Early-Return) noch override (beides no_silent), konnen->können bereits gepinnt; 26 Kopfpaar-Pins, safe_known 19->47 exakt sauber; alle bestehenden Floors Vorher=Nachher unverändert (Risiko-Runde bewegt kein Ranking). Nebenbefunde dokumentiert: siebst/siebtest als gemintete Falschformen auf 1520 (Junk-Zeilen ohne stilles Risiko, künftige Cleanup-Runde); lemma_check-Ketten (genervt->nerven->nerv, 3) FAILen schon auf HEAD - Vor-Bestand, nicht diese Runde; waer->war bleibt M5/M7-Material (Deletion, nicht Substitution). Ledger Q10 de gebucht (34->37; Core-Referenz weitet: DEFAULT_CORE_MISSING +Q10, el +Q10, en unverändert - Q10 hat en seit D-573), Catalog de 59/Q37, version.txt 58->59, Pack byte-verifiziert (dict/bigram/hints/version 59, zip sha256 0da83048...2ab17), quality_score --check OK, Gates PASS beide Cuts, Golden-Set grün, Suite grün.**

- **D-587 [Veto Residual: Frequency Threshold] - RESOLVED (2026-11-29 geschlossen, Nutzer-Call: keine konkret testbare Geräte-Oberfläche - die Runde wirkt im stillen Korrekturpfad und misst Golden-Set Vorher=Nachher auf allen Floors; ihr Nachweis ist die Kalibrierung selbst (veto_en released/kept-Pins + blacklist_waiver 2/2 + die VETO_FOREIGN_FREQUENCY-Zahlen) + Gates + Suite statt eines Device-Zyklus; §601, reine Code-Runde - keine Daten-, Pack-, Reseed- oder Catalog-Änderung, keine Ledger-Buchung nach Guide §7c Regel 7 [dort namentlich genannt]; Bump 1.3.43/643 + Release-APK): der D-106-Veto wird frequenzskaliert - `knownInOtherLanguage` vetoiert nur noch, wenn der Fremd-Eintrag etabliert ist (`CorrectionConfidence.VETO_FOREIGN_FREQUENCY` = 50, je konsultierte Fremdsprache über das neue `SuggestionProvider.frequencyOf`, die Store-Eintrags-Sicht bewusst OHNE Blacklist-Filter); alle fünf Aufrufstellen erben (Autocorrect-/Fusion-Unterdrückung, Pending-Chip, die drei D-494-Lern-Gates - letztere bewusst: ein seltenes Fremdwort lernt jetzt wie jedes unbekannte Wort ein). Kalibrierung über die Golden-Set-Gegenfälle (§4-1): 50 liegt 2,5× über der ganzen §1.8-Opferklasse (alle EN-Frequenzen ≤ 20: gab 7, mutter 6, spiel 11, grad 15, praxis 15, casanova 10, bares 4, barer 13) und unter der D-164-Klasse (sue 189/due 11.775 - Veto bleibt über dem Blacklist-Waiver bewaffnet); die freigegebenen Flächen hält A-01 + die 500×-Override-Ratio (der nächste cost-1-Nachbar mutter→Butter ist mit 216 vs 3.226 sogar SELTENER, Ratio 0,07 < 1,0 → Override 0,0). Empirie: der §1.8-Zensus war EN-only - andere installierte Sprachen vetohen ihr eigenes etabliertes Wort weiter (grad hr 18.595, ort sv 11.298, sue it 25.756 ...), gewollte je-Sprache-Semantik; das Default-Gerät (de+en) gibt die Klasse frei. Golden-Set: alle Floors Vorher=Nachher (die Freigabe bewegt nichts), veto_en 8/8 sauber (+ week en 2003 als Keep-side-Pin), safe_known 46/46, silent typo_chat 0,68/1,00. Nebenfund gelöst: der D-586-aks-Pin ("unknown-path confidence unter MEDIUM-Bar") war falsch attribuiert - die Haltekraft war der EN-Veto (AKS 18) im Harness; das Gerät feuert aks→als seit D-172 über den Blacklist-Waiver. Harness jetzt voll-treu (seedet GermanRules.bundledConfusablesBlacklist() wie installStores.seedBundledBlacklist, silent() spiegelt den Waiver-Zweig vor dem Veto): aks→als + sue→sie als neue blacklist_waiver-Klasse gemessen-gepinnt (Floor 0,99), Geräteverhalten durch diese Runde unverändert. Gates PASS beide Cuts; Suite 2.047 grün.**

- **D-588 [Deployment Pins + Visibility] - RESOLVED (2026-11-29, §602; implemented 2026-11-29, v1.3.44/644; keine eigene Geräte-Oberfläche - die Pins wirken zur Build-Zeit, ihr Nachweis ist die Suite; der Protokoll-Teil ist die Übergabe an die nächste Geräterunde): die Deployment-Invarianten aus der D-578/D-579-Lektion sind jetzt Tests - `DeploymentPinsTest` (3 JVM-Fälle, PackQualityLedgerTest-assumeTrue-Form): (a) je Catalog-Entry version == `dictionaries/<code>/version.txt` Zeile 1 (D-579-Regression; optionale D-3177-Zweizeile = deklarierter Code geprüft), (b) je gehostetem Archiv (= der downloadUrl-Dateiname unter language-packs/, raw-URL-Hosting) == Catalog-Version im inneren version.txt (D-580-Regression) - Catalog, Repo-Quelle und Archiv ziehen nur noch gemeinsam (Guide §6 mechanisiert), (c) `BUNDLED_DICTIONARY_VERSION` == en-Stamp `dictionaries/en/version.txt` + "en"-Deklaration (D-578-Regression).** Bestandsaufnahme bei Ankunft: alle 31 Entries == repo version.txt == zip (null Drift - D-584s Push-Disziplin hielt), ABER der en-Stamp stand seit seiner D-575-Schöpfung auf 1 gegen den Zähler 5 - hier geheilt (1 -> 5, reiner Quell-Stempel, keine Dictionary-Bytes bewegt); `build_en_dict.py` check_version spiegelt den Vergleich, Guide §7b hält die Stamp=Counter-Gleichheit fest, Guide §7 bekommt die M8-Sichtbarkeitspflicht (je Runde EINE changelog-fähige Nutzerzeile als History-Eröffnungssatz - Release-Zwilling zum feature-tips-Kanal). Golden-Set Vorher=Nachher auf allen Floors (greeting 96 @1, particle 100, gap_lexicon 100, compound 75/91/100, contraction 20/70/90, chip_pin 100, silent typo_chat 0,68/1,00, typo_common 0,78/0,70, silent_pinned 2/2, safe_known 46/46, veto_en 8/8, blacklist_waiver 2/2, umlaut 10/10, nextword_chat @12 100); Gates PASS beide Cuts; Suite 2.050 grün (+3); keine Daten-, Pack-, Reseed- oder Catalog-Änderung; keine Ledger-Buchung (Guide §7c Regel 7 nennt D-588 namentlich); Bump 1.3.44/644 + Release-APK (sha256 4586ab3790672b000e58399ff4850b69499743b09615f501edd333c4ee663d9e). **Protokoll-Übergabe an die nächste Geräterunde (M8-Pflicht): die formal offenen EN-Datenrunden D-568-D-576 dort als Checkliste abhaken - der Inhalt fuhr mit Reseed 5 auf das Gerät (§591), aber die Einzelnachweise fehlen: dont→don't chip-first, die D-569-Opferflächen (gab/ort/mutter/spiel/grad-Klasse, jetzt durch D-587 freigegeben) tippen sauber, nbsp/GT/Lt/ndash tauchen in keinem Chip mehr auf, china/ottoman/sir bleiben klein (D-574), mut→mit und dur→dir halten; dazu je künftiger Datenrunde der Bestandsgerät-Nachweis per Pack-Import (D-580-Muster); der 1.3.18-Tester bekommt 1.3.44 + Pack 59 als nächsten Update-Pfad - sein Feedback danach ist die echte Baseline des „minderwertige Chips"-Berichts.**

- **D-589 [Verb Tail Decision] - RESOLVED, device-confirmed (2026-11-29, §603 + device addendum; de pack 60; bump 1.3.45/645 + Release-APK sha256 616339699937f64005aa8dfad58646290039948c925836fd14a65fd304991bdf; die Geräte-Oberfläche am Chip-Langende im Nutzer-Zyklus bestätigt: Import-Nachweis „Installed: 60"/„v60 · Q40" GELIEFERT, Junk-Chips weg, du-Leiter live; der gemeldete dakne-Irritant als Sondenfehler aufgeklärt - „dakne" gehört nie zur Feuerklasse (k→n nicht QWERTZ-nachbarlich, über der stillen Bar), der Throwaway-Diagnostik reproduziert das Gerät auf Pack-60-Daten UND auf dem Vor-D-589-HEAD-Dict byte-identisch [silent null, Chips Daunen/Dämme/Raine/Däne/Damme], die Feuerklasse der Danke-Typos ist dankw/hallp/wirklih/jezt-adjazenz, „danne" selbst bleibt gemessener Miss unverändert; Beobachtung ohne Buchung: der Chip-Fallback für kompositionslose Gibberish-Tokens zeigt seltene Nomen [Daunen 19/Däne 19/Damme 15] - bereits vor der Runde vorhanden, unverändert, M10-Pass-Material): der Verb-Schwanz-Purge - 5.372 freq≤1-Zeilen gemessen, 100 % VERB (D-462-Minting-Rest; das Planmaß 5.591 schrumpfte ehrlich durch D-586s Vorarbeit), 5.363 gefallen (Klassen-Entscheidung §4-2: Purge + M10-Erbe statt zeilenweiser Sprach-Review), dict 189.586 -> 184.223 Zeilen, bigram.tsv unberührt 78.254; die 9 du→X-Chat-Leiter-Formen (arbeitest/bleibst/gehst/kennst/lernst/rufst/trinkst/wartest/zahlst) bleiben und heben auf max(Bigramm-Masse, 200) (kennst 260) - die einzige inhaltliche Abweichung zur Plan-Formulierung, chip-freigegeben in der Review-Liste (scratchpad/d589_review_list.md): Purge hätte die kuratierten D-584-Bigramme verwaisten lassen und D-584s Next-Word-Arbeit zurückgerollt; Konsistenz vor dem Apply: 0 externe Lemma-Links in den Tail, 0 Golden-Set-Berührung (239 Fälle, Schnitt leer); Ledger-Klasse Q17 neu (verb-tail purge, Gewicht 3, core y - Regel-2-Folgearbeit als neue Zeile: de x 37→40; en n mit Messzahl dokumentiert - 654 freq≤1-Reste, 649 ADJECTIVE, die D-568..D-576-geprunte Klasse, kein Minting-Schwanz; übrige 30 Sprachen -), Kernreferenz +Q17 geweitet (DEFAULT_CORE_MISSING + el explizit; en bleibt {Q07,Q12}), Guide §7c mit Q17-Verfahrens-Sektion (Band messen, Review-Liste mit Daten-Ausnahme-Klasse, Konsistenz-Checks, D-590-Paarungs-Regel, Vorher=Nachher-Erwartung); Regel-6-Reihenfolge wörtlich: Ledger -> version.txt 59→60 -> Catalog 60/Q40 -> Pack gebaut, dict.tsv im Zip byte-verifiziert (sha256 eabc001d7c8afdc694527816740266b95ddba0cdb07ec9719c30d1e31ee67c0c), gehosteter Push = eigener git-Push (DeploymentPinsTest (b)); Golden-Set Vorher=Nachher auf allen Floors (erwartet - der Tail lebt am langen Ende außerhalb des Harness, Guide-Q17-Regel 5), Gates PASS beide Cuts (de --capitalises-nouns mit Orphans 0 + D-586-Invariante 0, en --lang en), Suite 4.100 grün (2.050 je Variante); Nebenfund bestätigt (bereits D-586 notiert), bewusst nicht in-round gefixt: lemma_check-Kette nerven→nerv (genervt/nervst/nervt, 3 Rows) - Q06-Klasse mit Sprach-Entscheidung (Self-Base droppen vs. auf nerv flachen), bleibt kleiner Nachzügler-Kandidat; nächster Schritt: M10/D-590 (Lemma-Familien-Erbe) - die von der §4-2-Entscheidung geforderte Purge-Paarung.**

- **D-590 [Lemma-Family Ranking] - RESOLVED, device-confirmed (2026-11-29, §604 + device addendum: der Nutzer-Zyklus auf 1.3.46/646 bestätigt die Runde - „Klappt alles“, die Erbe-Chips (Universitäts/Oktobers/Endes/Rahmens/Standes-Klasse) und die Kontraktions-Gegenproben (mach's/sieh's/geht's-Klasse, dur→dir, mut→mit) lesen sich sauber, kein Irritant, nichts wieder geöffnet; bump 1.3.46/646 + Release-APK sha256 ee8a1c4da2c2ca3b6aad4541bed1135d980c5a1990b0d9f6cd9a8162ccc77dc2): das chip-only Lemma-Familien-Erbe - die §4-2-Paarung zu D-589s Purge. Mechanik: eine chipScore-Completion-Wurzel neben der score-Schar im DictionarySuggestionProvider (max(own, β·F(lemma)), β 0,1, Cap 5.000 - unter jedem kuratierten Floor; die D-583-Kontraktions-Floors sitzen bei 6.000), erbt NUR in den Completion-Pfaden (Literal-Präfix, D-328/D-453-Eskalationen, D-116-Compound); NICHT im Fuzzy-Pool (D-12/D-117 bleiben scoreWithCost), NICHT auf Fold-gleichen Exakt-Flächen (extraLength 0 = der D-558-Slot bleibt own-basiert), NICHT in den stillen Pfaden (bestCorrection/diacriticRestoration auf plain score, Plan-Pflicht "stille Korrektur bleibt own-frequenz-basiert"), CorrectionConfidence unberührt - die komplette no_silent/silent_off-Klasse ist per Konstruktion unverändert und exakt re-verifiziert. Guardrails: kein Erbe über PROPER_NOUN-Familien, kein Selbst-Link-Erbe; β/Cap als "considered starting point" in der not-yet-device-tuned-Klasse von FUZZY_COST_DECAY/PREFIX_LENGTH_DECAY dokumentiert (M2-Harness allein retunabel). Kalibrierungs-Geschichte (zwei gemessene Kreuzungen, beide strukturell gefixt, nie per Schwelle weggedrückt): Cut 1 (Cap 10.000, Erbe in allen Chip-Pfaden) ließ das Alltagsnomen Macht (4.839, Lemma machen) mit ~9.386 Erbe das kuratierte Kontraktions-Chip mach's (6.000) aus den @3-Slots drängen -> Cap 5.000; Cut 2 bewegte trotz- dem noch zwei Kontraktionsfälle über die Link-Junk-Klasse: die Fold-gleiche Exakt-Variante Machs (own 20, Lemma Mach 3.000) sprang über mach's, der Fuzzy-Nachbar Siebs (18, Lemma sieben 3.644) über sieh's -> die Completion-only-Eingrenzung fixt beide strukturell; final ist JEDER bestehende Floor Vorher=Nachher byte-exakt (greeting 96 @1, particle 100, gap_lexicon 100, compound 75/91/100, Kontraktion 20/70/90, contraction_case @3 100, chip_pin 100 @1, silent typo_chat 0,68/1,00, typo_common 0,78/0,70, silent_pinned 2/2, silent_off 2/2, safe_known 46/46, veto_en 8/8, blacklist_waiver 2/2, umlaut 10/10, nextword_chat @12 100). Ehrlichkeits-Befund: der Plan-Beispiel-Fall kämen (52) trägt seit D-586/D-589 KEINEN Lemma-Link mehr - das Erbe liest die D-412-Spalte, wie die Daten sie liefern (kein Minting, D-568-Lektion), kämen misst Vorher=Nachher (kamen 4.198 fold-equal Cost 0 bleibt vorn); der Nachzieh-Hebel ist eine kleine Link-Vervollständigungs-Datenrunde (Pack-61-Fenster, Review-Listen-Pflicht), die die kämen-Klasse ohne Code-Änderung aktiviert (Erbe 482 > 42) - und dieselbe Link-Junk-Klasse (kriegen→Krieg, lebst→Leben, Siebs→sieben) ist ihr zweiter Arbeitsposten: vererbbare Links verdienen eine Hygiene-Passage, bevor ein künftiges β höher geht. Gemessen: Probe über alle 38 gelinkten Low-Own-Kandidaten (Lemma ≥ 5.000, own ≤ 200, getippt = Wort ohne die letzten zwei Zeichen): 15 Ränge hoch, 0 runter (Universitäts 5→2, Endes 5→2, Rahmens 3→2, Entwicklungs 3→2, Oktobers 5→3, Novembers 4→3, Bereichs 4→3, Standes 9→5, Hallos 7→4, gehöre 9→6, lebtet/lebtest 5→4); Golden-Set 241 → 252 (lemma_family 11 Chip-Fälle, Vorher 18 % @3 → Nachher 63 % @3, @12 27 % → 100 %, Floor 45 % @3), 7 neue D-590-Guardrail-Unit-Tests (Lift, PROPER_NOUN-Guard, Cap, Fold-Exakt-Guard, Fuzzy-Guard, Unlinked-/Self-Link-No-Op); Gates PASS beide Cuts, Suite grün (beide Varianten); reine Code-Runde: keine Daten, kein Pack, kein Reseed, keine Catalog-Änderung (M8-Pin n/a), KEINE Ledger-Buchung (Guide §7c Regel 7 - das Erbe fährt sprachneutral in jedem Build, die Familien-Massen bleiben je Pack eigene künftige Q-Arbeit); D-589-Followup-Beobachtung (dakne-Gibberish-Fallback zeigt seltene Nomen) gemessen unverändert - danke (15.000, unlinked, ≥ Cap) kommt nie ins Erbe-Pool und bleibt hinter demselben chipOfferThreshold wie zuvor, die Lücke bleibt M2-Konstanten-Tuning-Material (chipOfferThreshold), nicht M10. Geräte-Oberfläche benannt: seltene Flexionsformen beim Tippen ihres Präfixes - "Universitä" (Universitäts), "Oktobe" (Oktobers), "Rahme" (Rahmens), "Stand" (Standes), "Ende" (Endes); Gegenprobe der Regressionssicherheit: die Kontraktions-Chips (mach's, sieh's, geht's-Klasse) tippen wie zuvor, dur→dir, mut→mit, dont→don't, aks→als unverändert.

- **D-591 [English Colloquial Register] - RESOLVED, device-confirmed (2026-11-29, §605 + device addendum: der Nutzer-Zyklus auf 1.3.47/647 bestätigt die Runde — „Alles bestätigt": die Rang-1-Completions (fyi/omg/btw/asap/tbh-Klasse, vorher Junk-Chips), die realy→really-Stillheilung, thx vor the, yall→y'all auf der Leiste, die „v6 · Q26"-Zeile und die Regressionssonden (dont→don't, de-Kontraktionsklasse) lesen sich sauber, kein Irritant, nichts wieder geöffnet — der dokumentierte yall/Hall-Rest bleibt gebucht wie dokumentiert; bump 1.3.46 -> 1.3.47 (646 -> 647) + Release-APK sha256 fb8cca959c24368fcceca8766f8b00048d493bbd1da56af6f1e18b7e47ebf394; Q12s EN-Buchung, die M11-Runde): die EN-Umgangssprache-Floors - 14 Anhebungen auf bestehender Zeile + 11 Adds (chip-freigegebene Review-Liste scratchpad/d591_review_list.md; EN-Ankerbänder well 18.471/now 10.526/very 9.077/just 5.846/always 3.552, harmonisiert mit de D-583 bei okay 10.000/OK 4.000; ein Eintrag je wkey, Junk-Tags -> OTHER, Lemma-Links fold-gültig). Gemessen (Probe 28 Fälle, Vorher/Nachher): die zehn fehlenden Abkürzungsflächen btw/idk/fyi/tbh/omg/haha/nope/dunno/c'mon/asap Rang 0 (Junk-Chips [FBI Fi chi]-Klasse) -> Rang 1; thx 2 -> 1 (vor dem Fuzzy-Riesen the); realy: Chip 6 -> 2 UND die stille Korrektur geheilt von real (falsch) auf really; nope verliert das falsche stille hope (bekannt); gonna/wanna/ok/okay/really-Klasse Rang-1-Rot-Guards mit Headroom (Vorher = Nachher); yall -> y'all ab Rang 5 sichtbar (zuvor fehlend), dokumentierter Rest: die Cost-1-Substitutionsklasse (Hall/tall/-all-Reimfamilie, Hall-Silent Vorher = Nachher) bleibt vor der INDEL-Apostroph-Fläche - Kalibrier-Iteration 12.000 maß identisch, zurück auf 6.000; DE-Golden-Set Vorher = Nachher (Suite beider Varianten grün), Veto-Zensus 44 -> 43 (THX verlässt die ≤-20-Bande, Whitelist intakt). Gate +D-591-COLLOQUIAL_FLOORS (25 Flächen, fold-insensitiv, en-Cut), build_en_dict.py spiegelt (Stage 10), Evaluation-Rot-Guards (Floors, Rang-1-Klasse, realy/nope-Heilungen, y'all); Ledger Q12 en x zuerst (21 -> 26), version.txt 5 -> 6, BUNDLED_DICTIONARY_VERSION 6, Catalog v6 · Q26 + coreMissing {Q07} (nur Q07 offen für en); Gates PASS beide Cuts, Verify PASS (dict sha256 ff5d38ad0061ad2b6f74d4cba78978dcf7b00b7c50b412fc05f86731d820e6ab, 88.744 Rows), Suite 2.062 je Variante; kein Pack (EN gebündelt), Reseed fährt mit dem App-Update (M8-Pin). Geräte-Oberfläche: fyi/omg/btw/asap (Rang-1-Completions statt Junk), realy (still really), yall (y'all auf der Leiste), thx (Rang 1 vor the), Pack-Zeile „v6 · Q26".

- **D-592 [Blueprint Rollout] - RESOLVED (2026-11-29, §606; user call - the booking audit has no device surface, closure class D-585/D-586/D-587: its proof is the ledger checks, the pin tests, both gate cuts and the golden set): der Blaupausen-Rollout schließt als Ledger-Buchungs-Audit + Doku - M1–M11 sämtlich verifiziert gebucht (Q09 de+en retro, Q08+Q12 de, Q11 de+en, Q10 de, Q17 de mit en als dokumentiertem n, Q12 en) bzw. dokumentiert unbelegt (M2/M5/M7/M10, §7c Regel 7); Score-Gegenproben de 40 / en 26 gehalten, eine echte Buchungslücke gefunden und im Commit geheilt: Q13 en retroaktiv x (D-513 Phase E hatte die Union-Merge-Removals aufs gebündelte hints-Asset angewandt - die D-597-Archäologie über Catalog-Entry-Kommentare verpasste das kommentarlose gebündelte EN), BUNDLED_ENGLISH_QUALITY 26 -> 27 im selben Commit (PackQualityLedgerTest-Pin), built-in-Zeile liest ab dem nächsten Build v6 · Q27, kein Pack/Reseed/App-Bump (Anzeige-/Pin-Konstante); Doku-Korrekturen (Ledger-Kopf-n-Beispiel → Q17/en, Guide-Q05-de-Satz, Q10 in die Core-KDoc-Aufzählung), Beobachtungen ohne Änderung verzeichnet (en Q03/Q04/Q06/Q07 bewusst offen - kein Lemma-Format; Q13 ro/uz in deren Runden prüfen); der eigentliche Rollout läuft ledger-getrieben als eigene Datenrunden je Sprache weiter (Spaltenlese, §7c/§7d-Prozedur, Regel-6-Buchungsordnung), der Plan ist DONE (done-Ordner); Review-Umbrella offen. Audit-Artefakte scratchpad/d592_audit_report.md + d592_apply_audit.py (untracked per Praxis).**

- **D-593 [Space Update Marker Signal] - RESOLVED, device-confirmed (2026-11-28, §584; implemented §583, v1.3.30/630): das Signal des Leertasten-Update-Markers - `LanguagePackCatalog.entryFor`/`updateAvailableFor`, das exakte `LanguagePacksActivity.buildRow()`-Prädikat (installiert + Catalog strikt neuer + D-334-Suppression) als pure, JVM-testbare Funktion, gepusht vom Service in `updateSpaceLabel()` (dem Space-Affordance-Choke-Punkt), sodass jeder bestehende Refresh-Punkt (Sprachwechsel, erste Frame, jeder Feldfokus) neu rechnet und der Marker eine fertige Installation nie überlebt.** English (gebündelt, nie im Catalog) und Sprachen ohne Catalog-Entry markieren nie. +5 JVM-Tests in `LanguagePackCatalogTest`.
- **D-594 [Amber Space Marker Visual] - RESOLVED, device-confirmed (2026-11-28, §584; implemented §583, v1.3.30/630): Amber-Vollfläche (#FFB300 hell / #FFA000 dunkel, eine Stufe tiefer gegen Glare auf #202124) + zweizeiliges, vertikal zentriertes Label (Endonym angehoben, kurzes `d594_space_update_label` in 12dp darunter, dunkle `space_update_text`-Tinte #1A1C1E - die Nacht-`key_text` wäre auf Amber weg), nur auf dem Letters-Surface-Space-Key (D-097-konsistent; nie URL-/E-Mail-Modus, nie Emoji-Capture).** Policy + Geometrie pure in `keyboard/SpaceUpdateMarker` (SpaceSwipeHints-Muster; fits-Grenze 0.82 - ein kurzer Key fällt auf Fläche + Endonym zurück, nie abgeschnittene Zeile); D-130-Fade weiter auf der erhöhten Baseline; D-416-Punkt und D-502-Chevrons unverändert. Umsetzungs-Abweichung dokumentiert: eigener kurzer String in allen 32 gepflegten Sprachen statt `d280_status_update_available` (dessen "Installiert - "-Vorspann + Punkt nicht auf die Taste gehören; Wortwahl je Sprache aus dem eigenen D-280-Hinweis). +8 JVM-Tests in `SpaceUpdateMarkerTest`. Gerät-Bestätigung: der komplette Zyklus lief am Gerät gegen ein echtes, pending Paket-Update (Marker sichtbar, Long-Press-Navigation mit Highlight, Installation, Grün-Blitz, Normalzustand, D-401 zurück) - "optimal funktioniert".
- **D-595 [Space Long-Press Update Shortcut] - RESOLVED, device-confirmed (2026-11-28, §584; implemented §583): bei Update-Pending feuert der Space-Long-Press den System-Long-Press-Haptic und navigiert direkt in `LanguagePacksActivity` (`EXTRA_HIGHLIGHT_LANGUAGE_CODE` der aktiven Sprache, der Onboarding-Pfad) - D-401 pausiert bis zur Installation, unabhängig vom Setting (Nutzer-Call 2026-11-28, gewollter Druck).** Bewegungs-Abbruch unverändert (bewusstes Halten bleibt Pflicht); die Emoji-Capture nullt den neuen Listener (dort wird gar kein Space-Long-Press scheduliert); nach der Installation kehrt D-401 zurück.
- **D-596 [Post-Install Green Flash] - RESOLVED, device-confirmed (2026-11-28, §584; implemented §583): der INSTALL-Zweig der Paket-Seite setzt `SpaceInstallFlashStore` (eigenes Prefs-File, überlebt Prozess-Tod zwischen Import und nächstem Keyboard-Auftritt, bewusst nicht im Backup-Export); der Service konsumiert beim nächsten Feldfokus und flasht die Taste 600 ms in `space_installed_flash` (#43A047, das D-247-Gelernt-Grün - Grün als kurzer "done", nie Dauerzustand).** Nur auf sichtbarer Letters-Ebene, sonst verzögert, nie verloren. Gerät-Bestätigung: Marker, Navigation, Installation und Blitz in einem echten Update-Durchlauf (2026-11-28).

- **D-597 [Pack Quality Ledger] - RESOLVED, device-confirmed (2026-11-28, §585–§587; implemented §585, v1.3.31/631): das Qualitäts-Ledger - `dictionaries/quality_ledger.tsv` (16 Maßnahmeklassen Q01–Q16 mit fixen Gewichten × 32 Sprachspalten inkl. gebündeltem `en`; append-only: Zeilen und "x"-Marken kommen nur hinzu, Gewichte werden nie umgewertet, Akkumulation = neue Stufen-Zeile; Erst-Bau-Inhalte buchen nicht, das Verfahren zählt statt der Ertragsmenge), `dictionaries/quality_score.py` (Spaltensummen + --check), Guide §7c mit der Verfahrens-Doku je Klasse (der M12-Rest-Aufwand, hier erledigt; M12/D-592 neu gefasst auf Buchungs-Audit - M1 retroaktiv als Q09 gebucht, M2 bewusst Prozess-ohne-Buchung), Catalog `Entry.quality`-Startwerte für alle 31 Packs aus der Archäologie der Entry-Kommentare (de 23, el 16, pt 13 via Q15/Q16, 26× 12, az/ru/sr/uk 11; en 18 nur im Ledger), gepinnt durch `PackQualityLedgerTest` (Ledger-Spalte == Catalog-Feld).**
- **D-598 [Language Pack Row Display] - RESOLVED, device-confirmed (2026-11-28, §586/§587; implemented §586, v1.3.32/632 + §587, v1.3.33/633): die Paketzeilen zeigen Endonym + lokalisierten Namen (CLDR offline; Klammer weg bei eigener UI-Sprache oder "so ähnlich, dass sie nichts mehr sagt" - normalisiert, Präfix ≥ 5 oder Damerau ≥ 0.7, Grenzfälle zeigen lieber; 190-Paar-Snapshot gepinnt), zweispaltige Statuszeile (links der Installationsstand mit Version bzw. Update-Pfeil per Nutzer-Call, rechts sprachneutral `v<verfügbar> · Q<Qualität>`), Englisch-Zeile mit bleibendem ausgegrautem Button + "Eingebaut"-Zeile und - per Geräte-Call - ebenfalls `v4 · Q18` (`BUNDLED_DICTIONARY_VERSION` public + `BUNDLED_ENGLISH_QUALITY` = die en-Spalten-Summe, gegen das Ledger gepinnt).** `settings/LanguagePackRowLabels` als pure, unit-testbare Textformate; Device-Feedback 1.3.32: "fast perfekt" → built-in-Call umgesetzt (1.3.33) → "Ja, perfekt".
- **D-599 [Pack Row Status Strings (32 Locales)] - RESOLVED, device-confirmed (2026-11-28, §586; implemented §586, v1.3.32/632): die Status-Strings mit Versions-Platzhaltern in allen 32 Locale-Dateien - `d280_status_installed` = "<installiert>: %1$d", `d280_status_update_available` = "<update>: %1$d → %2$d" je Sprache aus dem eigenen bisherigen Wortlaut (der "Installiert -"-Präfix fällt); `d280_status_not_installed`/`d280_builtin` unverändert.** Der `UiLocaleConsistencyTest` (Platzhalter-Parität mit English) hat die Nur-values/-Zwischenlösung verweigert und zog D-599 in dieselbe Runde; device-confirmed mit D-598.

- **D-600 [Core Measure Calibration (Basis Notice)] - RESOLVED, device-confirmed (2026-11-28, §588+§589; implemented §588, v1.3.34/634): die dynamische Basis-Hinweis-Kalibrierung - KEIN harter Score-Schwellwert (der erste Plan-Entwurf), sondern eine de-referenzierte Kern-Verfahren-Ableitung aus dem Ledger. Das Ledger bekommt die `core`-Spalte (y/-: Q01/Q02/Q07/Q08/Q09/Q10/Q11/Q12/Q14 sind Verhaltens-Klassen, Q03/Q04/Q05/Q06/Q13/Q15/Q16 Struktur) und das dritte Zellzeichen `n` ("strukturell abgebildet ohne Buchung", je Klasse im Guide dokumentiert; x wird nie herabgestuft). Basis-Hinweis ⇔ einer Sprache fehlt eine core-Klasse, die die deutsche Referenz gebucht hat; Deutsch kann nie gemeldet werden (die Ableitung vergleicht de mit sich selbst), und de-ungebuchte core-Klassen sind dormant (Q10/Q11/Q12 erwachen mit D-586/D-584/D-583 automatisch). `quality_score.py` parst die 6-Meta-Spalten-Form, prüft x/-/n + core, leitet die fehlenden Mengen ab (heute: de -, en {Q07}, el {Q02,Q07,Q09,Q14}, die übrigen 28 die volle Referenz {Q01,Q02,Q07,Q09,Q14} - 30 von 31 Packs, exakt die Nutzer-Erwartung "locker 28 bis 30"). Catalog `Entry.coreMissing` als kompilierte Kopie - `DEFAULT_CORE_MISSING` (die volle Referenz) für die 28 Alles-fehlt-Packs, de `emptySet()`, el explizit partial, `BUNDLED_ENGLISH_CORE_MISSING` = {Q07}; Declaration VOR `ENTRIES` (Companion-Init-Reihenfolge: die Listen-Konstruktion liest den Default), gepinnt je Entry durch den neuen `PackQualityLedgerTest`-Fall gegen die TSV-Ableitung.** Guide §7c auf 7 Regeln umnummeriert (n-Zelle, core-Kalibrierung, erweiterte Bump-Disziplin: version, quality UND coreMissing).
- **D-601 [Fresh-Install Base-Quality Notice] - RESOLVED, device-confirmed (2026-11-28, §588+§589; implemented §588, v1.3.34/634): der Frischinstallations-Hinweis - im INSTALL-Zweig von `importPack` bekommt eine echte Frischinstallation (`!alreadyInstalled`, D-502) mit nicht-leerem `coreMissing` den neuen Toast `d601_imported_base_notice` statt `d280_imported`; Updates benachrichtigen nie (das Update, das eine Kern-Lücke schließt, obsoletisiert die Meldung selbst), Englisch installiert nie. Und der dezente Zeilen-Hinweis (dritter Nutzer-Loop): das kurze lokalisierte Label (`d602_pack_base_label`) steht als **farbiger Suffix in der Verfügbarkeitsansicht** - `v3 · Q12 (Basis)`, mit dem Q-Wert gruppiert, gedämpftes Bronze-Amber (`pack_base_label` #B26B00 light / #E8B45A night) per ForegroundColorSpan auf nur das eingeklammerte Wort (bewusst NUR Textfarbe, keine Vollfläche: die Amber-Vollfläche bleibt D-594s "Update pending"-Signal); §589: die ursprüngliche Platzierung zwischen den Spalten las "Basis v3 · Q12" lesen, der Call gruppiert die Einstufung mit dem Q-Wert. Sichtbar genau bei nicht-leerem coreMissing, inklusive built-in-Englisch-Zeile, nie für Deutsch.** Keine dritte `version.txt`-Zeile (der Zustand ist eine Beziehung zum de-Stand, keine pack-eigene Eigenschaft - der Catalog-Vektor ist die einzige richtige Quelle).
- **D-602 [Base-Notice Strings (32 Locales)] - RESOLVED, device-confirmed (2026-11-28, §588+§589; implemented §588, v1.3.34/634): `d601_imported_base_notice` + `d602_pack_base_label` neu und `d506_pack_base_notice` umformuliert in allen 32 Locale-Dateien (Filipino lebt als `values-fil`; `values-night` hat kein strings.xml) - der veraltete "nur das deutsche Paket ist handkuratiert"-Satz fällt überall, ersetzt durch die Runden/Kern-Verfahren-Formulierung.** Der `UiLocaleConsistencyTest` ist satisfied (Suite 2,042 grün, +1 der neue coreMissing-Pin).

- **D-605 [Alt Assignment Operator Relocation] - RESOLVED, device-confirmed (2026-11-30, §608 + device addendum: der Nutzer-Zyklus auf 1.4.13/649 bestätigt die Runde - „Passt perfekt auf dem Gerät", kein Irritant, nichts wieder geöffnet; bump 1.4.12 -> 1.4.13 (648 -> 649) + Release-APK sha256 d43c586ff61366eb4ed1a46f434d52e36c9d6024f38651065cf6acec706b6be9; Nutzer-Request vom 2026-11-29, Ecken-Call für `+` in derselben Sitzung geklärt: LINKE Ecke auf c): die Operatoren-Verlagerungsrunde der Alt-Belegung - `*` wird Rechts-Ecke (Release-Default) des f, das ƒ (Spezial-f) wandert als Kompensation auf f's LINKE Ecke (Dual-Corner-Straddle `[ƒ | *]`), die linke `*`-Ecke des s fällt mit derselben Runde weg (s committet ß wieder direkt); der §2.8-`+`-Slot (erste dritte-Reihe-Taste y/z/w) ist retired - das `+` liegt jetzt als per-letter LINKE Ecke auf dem c (dritte Reihe, dritter Key, in allen drei lateinischen Geometrien screen-stabil): ohne Pack-Buchstaben (de/en) ist die lone left corner der Release-Default und committet `+` direkt, ein Pack-Buchstabe (fr ç, cs č, tr ç, pl ć ...) behält seine rechte Ecke mit dem `+` als erster Popup-Zelle; `-` auf g und `/` auf v als RECHTE Ecken, beide redundant zum Komma-Popup (bleibt) und zur Zahlreihe (bleibt); b bleibt frei. Pack-Ripple nach D-513-§7.5-Präzedenz: die veraltete Basiskopie `f=ƒ` flog aus ALLEN 24 Overlay-Packs (Union-Merge hätte sonst die ƒ als Release-Default behalten - die Reform hätte diese Sprachen nie erreicht), de zurück auf exakte Basemap-Parität (`f=*`, `g=-`/`v=/` neu, c bewusst außen - dessen + ist code-seitig), 25 Packs gebumpt (de 60→61, Rest +1), Zips neu gebaut und aus dem Archiv verifiziert; lv's eigenes `f=„` (low-quote-Typografie, Lettisch liest low...high) ist nie Basiskopie und behält seine Ecke (Base-Stern hängt ans Popup). Rot-Guard-Test pinnt `merged f == *` für jedes Overlay-Pack + die lv-Ausnahme; Nicht-Latein (Griechisch, Kyrillisch, az) unberührt (§2.12).** Code: `DEFAULT_LETTER_HINTS` (f/g/v), `BASE_LEFT_CORNERS` (ƒ auf f, + auf c, s-Resteintrag weg), plusSlot-Maschinie entfernt (`letterKey`/`rows`/`AzertyLayout`), Tests (KeyboardLayoutTest, AzertyLayoutTest, LanguageLetterHintsDataTest: tr g Append `ğ,-`, v-Basis-Pin, D-605-Rot-Guard).

- **D-606 [Learned-Caps Confirmation Chip] - IMPLEMENTED (§609) - NOT yet device-confirmed: ein als nicht-Nomen bekanntes
  Wort, das Groß gelernt wurde, bekommt seine eigene Bestätigung; die Ablehnung landet auf der Blacklist - nur in der
  großen Schreibweise, nie das kleine Stock-Wort.**
  Nutzer-Request (2026-11-30, „Wenn ein als nicht-Nomen bekanntes Wort Groß gelernt wurde, braucht es eine Bestätigung.
  Sonst stört der oft falsche Eintrag später. Bei Ablehnung auf die Blacklist, natürlich nur in der Großen Schreibweise,
  nicht das kleine Stock-Wort."), die Bewertungsrunde pinnte das Design vor dem Code: Bestätigung statt Verbot
  (D-264/D-439's bewusster Override und die Homograph-Eigennamen-Klasse bleiben bedienbar - der Chip wird durch Handeln
  entschieden, nie durch Weitertippen), ein präzise geschnürter Trigger, und der Befund, der die Runde nötig machte: die
  gefoldete Blacklist ([SqliteDictionaryStore.blacklist] senkt den Key) kann „nur die große Schreibweise" nicht ausdrücken,
  deshalb bekam die Ablehnung ein eigenes exaktes Zuhause. Die D-547/§560-Jetzt-Runde hatte die Anzeige-Seite dieser
  Eintragsklasse repariert; diese Runde schließt die Schreib-Seite.
  Trigger (`isSuspiciousCapitalizedOverride`, geprüft an der EINEN Promotion-Grenze in `promoteOrCountPending`):
  gebündelte Lesart existiert, die Fläche unterscheidet sich NUR im ersten Buchstaben (alles darüber - Acronym-Stil -
  bleibt erkennbar absichtlich und lernt still weiter), NICHT am Satzanfang (dort besitzt D-271 die Form - nichts zu
  bestätigen), und die gebündelten Tags des Stock-Worts tragen keine NOUN/PROPER_NOUN-Lesart (leere Tags triggern nie -
  „bekannt als nicht-Nomen" erfordert Wissen; D-342's NOUN_OR_VERB-Zeilen tragen beide Tags und gelten als nomenfähig).
  Der gespiegelte Klein-Override-eines-Nouns-Fall bleibt bewusst still - diese Fläche trägt kein Falsch-Groß-Interferenz.
  Chip (`LearnedCasingConfirmation`, das reine JVM-Spiegelbild der D-488-Maschine mit umgekehrter Polarität): der Eintrag
  WIRD geschrieben (write-first - Lernen ist der Status quo des normalen Tippens), und der „❗ Groß gelernt: X – behalten?"
 -Chip übernimmt die Leiste am [setSuggestionBarItems]-Choke-Point (gleiche Slot-Präzedenz wie der D-488-Chip; die beiden
  Maschinen schließen sich gegenseitig aus - first armed wins, und `armBlacklistConfirm` lehnt ab, solange der Caps-Chip
  oben ist). Tap = Behalten, zwei Commits vorbegetippt = Behalten (dieselbe Yield-Schwelle - durchtippen fühlt sich bei
  beiden Chips identisch an), Feldwechsel = Behalten-und-Weg (das Verlassen eines Felds ist keine Aussage über ein
  bereits geschehenes Lernen), und der Drag-down in die Tastatur ist die EINE aktive Ablehnung: `forget` +
  `PendingLearnStore.clear` + die Casus-Veto, alles gegen den Promotion-eigenen aufgezeichneten N-Gramm-Kontext, damit
  das Undo exakt ist. Ein `LearnOutcome.PROMOTED_CAPS_CONFIRM` läuft unverändert durch die ganze Pipeline (A-07-Undo,
  D-248-Backspace-Verlernen, Family-Learning) - nur der grüne „Gelernt: X"-Chip wird dafür bewusst NICHT gepinnt (der
  Takeover hat es dem Nutzer schon gesagt).
  Veto ([DictionaryStore.blacklistCasing] + vier Geschwister): neue additive Tabelle `blacklist_casing` (surface TEXT
  PRIMARY KEY, origin, added_at - die Spalte heißt wortwörtlich `surface`, wird NIE gesenkt) im jeweils sprachigen Store,
  case-sensitiv gematcht, NUR von der Lern-Pipeline konsultiert (neuer learnWord-Zweig vor der learnedCasingOf-Verstärkung,
  plus learnWordStrong-Gate am autoritativen Pfad) - alle ~22 gefoldeten `isBlacklisted`-Call-Sites (Korrektur/Vorschläge/
  Glide/Repair) sind per Konstruktion unberührt: „fröhlich" behält Lesarten, Vorschläge und Next-Word-Kontext, während
  „Fröhlich" nie wieder promoted werden kann. Entfernung über den Blacklist-Editor, der die Exakt-Flächen-Zeilen jetzt
  neben den gefoldeten listet (Suffix „nur exakte Schreibweise", Entfernung via `unblacklistCasing`, Provenienz-Popup mit
  dem neuen `CAPS_REJECT`-Origin). Backups bumpen auf v3: jede Sprachsektion trägt `casingBlacklist` (im Decode-Pfad
  optional - eine v1/v2-Datei liest als leer), Export via `userCasingBlacklistEntries()`, Import durch dasselbe
  UNKNOWN→BACKUP_IMPORT-Mapping wie die gefoldete Blacklist. UI-Strings ×4 (Chip-Label, Drag-Zone „Nicht lernen",
  Origin-Label, Listen-Suffix) über alle 32 Locales gemäß UiLocaleConsistencyTest-Vertrag.
  Nebenbefund dokumentiert, bewusst NICHT gefixt: die Fold-Konflation ist auch ein Geste-Pfad-Problem - ein G-04
  Trash-Drag (oder die W-03-Tiefe) auf ein groß gebündeltes Wort schreibt heute den gefoldeten Key und verdammt das
  Stock-Wort mit; genau diese Defektklasse hat der neue Chip für Lern-Ablehnungen vermieden. Markiert an beiden Stellen
  ([SqliteDictionaryStore.blacklist]'s Fold und [onBlacklistWord]'s Eintritt) mit der Exakt-Tabelle als Heilungs-Vorlage;
  eine eigene künftige Casus-Semantik-Runde.
  Tests: `LearnedCasingConfirmationTest` +7 (Maschine: Arm/Tap-Behalten, First-Arm-Wins, Reject trägt den
  Promotion-Kontext, Yield=Behalten, Feldwechsel=Behalten, No-ops ohne Pending, Counter-Reset),
  `InMemoryDictionaryStoreTest` +4 (Exakt-Match-Veto, Provenienz-Behaltung, Wieder-Zulassung, Koexistenz mit der
  gefoldeten Tabelle), `SqliteDictionaryStoreRoboTest` +2 (case-sensitiver Round Trip inkl. Isolation der gefoldeten
  Tabelle; die pre-D-606-Datenbank bekommt die Tabelle additiv beim ersten Öffnen), `BackupJsonCodecRoboTest` +2
  (Exakt-Flächen-Encode/Round Trip; eine pre-D-606-Sektion ohne den Key dekodiert leer),
  `BackupExporterImporterRoboTest` +2 (Round Trip bewahrt Fläche+Provenienz; UNKNOWN→BACKUP_IMPORT). Spec
  W-03/W-04/A-04-Addenda, Topics D-606-Zeile (nächste freie D-607), History §609.

- **D-607 [Pending Learn Expiry] - IMPLEMENTED (§610) - NOT yet device-confirmed: der Anwärter verjährt - ein noch
  nicht promovierter Wortzähler (D-37/W-02), der 7 Tage unangetippt bleibt, startet beim nächsten Tippen wieder bei 1,
  statt die Schwelle monatelang später still zu vollenden; Bestands-Anwärter gelten als „soeben getippt“.**
  Nutzer-Request (2026-11-30, „Ein Anwärter für die Gelernte Wörter muss verjähren… Wenn aber dieser Anwärter einige
  Tage nicht mehr getippt wird, fliegt er wieder raus“, Nachtrag: „bereits existierende Kandidaten alle auf ‚jetzt‘
  setzen, damit sie nicht sofort wieder verschwinden/verjähren“), zwei Calls derselben Sitzung: 7 Tage, fest
  verdrahtet (keine Einstellung).
  Befund: `PendingLearnStore` trug seit D-37 einen nackten int ohne Zeitstempel, nichts räumte ihn weg - ein Zähler
  überlebte Neustarts und Stille, ein einmal getipptes Wort wurde beim zweiten Tippen Monate später sofort gelernt,
  und Einmal-Anwärter lagen ewig in der Datei. D-389 verjährt nur *gelernte* Wörter, D-177 nur die
  provisorisch-vergessen-Markierung; der Anwärter war der eine transiente Zustand ohne Uhr.
  Mechanismus: jedes `increment()` stempelt seinen Moment (`lastTouched:`-Namespace - ein Doppelpunkt kann nie in
  einem Token liegen, keine Key-Kollision); den strenge-über-Vergleich (wie D-177, 7×24 h, `PENDING_EXPIRY_DAYS = 7`)
  gilt lazy beim nächsten `increment()` - der Korrektheits-Anker: der verjährte Zähler startet bei 1, jeder andere
  zählt hoch und frischt den Stempel gratis auf. `decrement()` (A-07-Undo) ist kein Touch - der Stempel bleibt,
  solange der Zähler über 0 liegt; bei 0 fallen Zähler und Stempel zusammen; `clear()` nimmt beide; `count()` liest
  Verjährt als 0.
  Migration: pre-D-607-Einträge ohne Stempel gelten bewusst als frisch - der Sweep überspringt sie, das nächste
  `increment()` sät „jetzt“, damit das Update bereits verdiente Zähler nie einbüßt; ihre 7-Tage-Uhr startet beim
  ersten Touch nach dem Update.
  Sweep: der D-389-Tagesdurchlauf trägt den Anwärter-Reclaim mit (`maybeSweepExpiredLearnedWords` →
  `maybeRunDailyExpirySweeps`, derselbe Throttle-Key `KEY_LEARNED_WORD_EXPIRY_LAST_SWEEP`, kein neuer Key, keine
  Migration) - reine Speicher-Rückgewinnung, der lazy Check bleibt der Anker.
  Bewusst nicht in der Runde: keine Einstellung (Nutzer-Call; D-389s Fenster bleibt die einzige
  Verjährungseinstellung), keine UI-Fläche (ein Anwärter war immer unsichtbar), Backups unverändert
  (Anwärter-Zähler wurden nie exportiert - ein restauriertes Backup verdient seine Zähler neu).
  Tests: `PendingLearnStoreRoboTest` +8 (Verjährung startet bei 1 + Stempel-Frischung, frisch zählt hoch, Legacy
  zählt hoch und säät den Stempel, count liest verjährt als 0, Dekrement entfernt den Stempel bei 0 / hält ihn
  mid-count, Clear nimmt beide, Sweep räumt nur den Verjährten zwischen frisch/verjährt/legacy, leerer Sweep).
  Spec W-02/W-05-Addenda, Topics D-607-Zeile (Fußzeile geheilt: nächste freie D-608), History §610.

- **D-608 [Installed-Language A-03 Routing] - RESOLVED, device-confirmed (2026-11-30, §611 + device addendum: der Nutzer-Zyklus auf 1.4.16/652 bestätigt die Runde - "Funktioniert perfekt", kein Irritant, nichts wieder geöffnet): die A-03-Klassifikatoren urteilen nur noch über
  installierte Sprachen, und der minWords-Guard steigt 2 -> 3 - ein Zwei-Wort-Kontext im Listenpunkt („Test rin") routed nicht mehr nach
  Englisch („run") und wird nicht mehr von einer nie installierten Sprache („Raum rin" als ROMANISCH) blockiert.**
  Nutzer-Request (2026-11-30, nach der rin/run-Analyse-Sitzung): Geräte-Repro Google Notizen, Listenpunkt, Deutsch aktiv, der Editor exponiert
  nur die eigene Zeile - „Test rin" committete „run", „Rin" am Zeilenanfang korrekt „Ein", „Raum rin" blieb unverbatim stehen, obwohl die Leiste
  „ein" als ersten Chip zeigte. Die Vermutung des Nutzers („die letzten 5 Wörter kollabieren hier auf genau eines") traf es fast: der Kontext ist
  `"$tokenContextBefore$typed"` - das noch unkorrigierte Token ist selbst das zweite Wort, und die Zeile hält nichts davor. Der zweite Call pinnte
  das Design: eine nicht installierte Sprache darf den Foreign-Check nie gewinnen und die Autokorrektur nie blockieren („Ich habe Rumänisch nicht
  als Sprachpaket installiert ... die Auto-Korrektur sollte nicht blockiert werden von einer Sprache, die ich nicht installiert habe"); Option A
  (minWords 2 -> 3) ausdrücklich gebilligt. Das Setting sustainedLanguageSwitchThreshold=0 stellte sich als unrelated heraus (D-398: 0 schaltet
  die Promotion komplett ab; der Classifier-Guard ist eine separate Konstante ohne Setting).
  Messung (echte Profile, Harness-Form des GermanChatEvaluationTest, temporäre Diagnostik inzwischen entfernt): der Full-Asset-Klassifikator
  (25 Sprachen, die meisten von niemandem installiert) wählte ENGLISH für „Test rin" bei 0,04 Konfidenz (EN-Store - dessen Dikt kennt „run" mit
  4.295 - exakt das gemeldete „run"; das deutsche Dikt hat kein kleines „run", nur das Duden-Nomen „Run" mit 100, und der deutsche Pfad
  korrigierte „rin" -> „ein" in jeder Verdrahtung mit hoher Konfidenz, auch mit gelerntem „run" ×33), ROMANIAN für „Raum rin" bei 0,02
  (suppressAutocorrect=true - der Verbatim-Commit; die Chips kamen weiter vom deutsch gebliebenen Provider, deshalb Chip „ein" ohne Korrektur),
  DUTCH für „gerade Test rin", NORWEGIAN für „let us go rin" - Gewinner springen bei nahe null Konfidenz durchs Alphabet, die Signatur einer
  relativen Margin auf winzigen absoluten Distanzen über zu weitem Feld. Das D-106-Veto konsultiert dagegen längst nur installierte Sprachen -
  der Classifier vor resolveDict() war die inkonsistente Hälfte.
  Zwei Änderungen, beide exakt die Nutzer-Calls: (1) minWords 2 -> 3 (LanguageClassifier-Default, D-608-KDoc) - ein zweites Wort genügt nicht
  mehr, denn es ist das zu korrigierende Token; der LanguageClassifierTest-Pin „ein zweites Wort hebt den Guard" wird zur D-608-Umkehrung
  (zwei Wörter bleiben UNKNOWN/nicht-foreign, ein drittes hebt - „the quick over"). (2) rebuildLanguageClassifiers() im AdaptKeyService, gerufen
  aus installStores: beide Klassifikatoren bauen aus `languageProfiles.filterKeys { it in providers.keys }` - die installierten Packs, dieselbe
  Grenze wie das D-106-Veto. installStores ist der eine Punkt, an dem jede Installations-Änderung durchläuft (Bootstrap UND der D-280-Listener
  bei Pack-Installation/-Entfernung im laufenden Betrieb), der Classifier re-scoped also im selben Moment wie die Stores; onCreate lädt das
  (winzige) Profil-Asset vor dem ersten installStores und baut die Klassifikatoren nicht mehr selbst. Die kyrillische Sibling-Instanz behält
  ihren CYRILLIC_LANGUAGES-Scope über dem Installiert-Filter - resolveDict()'s eigener providers.containsKey-Guard machte das Routing dort
  längst installiert-bewusst, das Verhalten ist unverändert.
  Verifikation am Repro (installiertes Feld {Deutsch, Englisch}): „Test rin", „Raum rin" (und „Rin") bleiben deutsch -> „ein"; echter
  englischer Kontext („hey are you coming rin") routet weiter nach Englisch; „gerade Test rin"/„kleiner Raum rin" bleiben deutsch; mit dem
  Installiert-Feld kann eine nicht installierte Sprache strukturell nie mehr gewinnen - die alte Suppress-Klasse ist unmöglich, nicht nur
  unwahrscheinlich. Akzeptierter Trade-off, dokumentiert: ein dünner 3-Wort-Englisch-Kontext („let us go rin"), den das Vollfeld via
  NORWEGISCH-Sieg + Suppression „löste", bleibt jetzt deutsch-konservativ (isForeign false bei nur zwei Profilen, Margin unter 0,15) - dieselbe
  konservative Richtung wie §43 beim einzelnen Wort; längere echte Englisch-Kontexte (4+ Wörter) feuern weiter.
  Tests: `InstalledLanguageRoutingTest` (neu, echte Profile, das Default-de+en-Installationsset: die drei Repro-Kontexte bleiben deutsch,
  echtes Englisch routet weiter, das Installiert-Feld kann nie eine nicht installierte Sprache wählen), `LanguageClassifierTest` umgeschriebener
  Pin (zwei Wörter blockiert, drittes hebt, D-608-Kommentar), german_chat_golden_set.tsv +3 silent_pinned-Treffer (rin allein / nach „Test" /
  nach „Raum" -> „ein"). Topics D-608-Zeile (nächste freie D-609), History §611, Bump 1.4.15 -> 1.4.16 (651 -> 652).

- **D-609 [First-Key Neighbour Confidence] - IMPLEMENTED (§612) - NOT yet device-confirmed: Ersttasten-Nachbar-Slips in ein gängiges
  Nomen werden ab Mittel still korrigiert („Ofeffer“ -> „Pfeffer“, spiegelbildlich q/w) - eine Kosten-1-Ersetzung, deren einzige Abweichung
  am ersten Zeichen liegt, bekommt +0,10 Vertrauen; der D-114-Fall „Virhin“ -> „Virgin“ (mid-word) bleibt strukturell ausgeschlossen, und der
  „pfeffer“-Kandidat (Rang 217 von 222 im p-Bucket) ist durch die 300er-Bucket-Untergrenze nicht mehr fünf Plätze vom stillen Verhungern entfernt.**
  Nutzer-Request (2026-11-30): linker Zeigefinger, Tippzonen entsprechend verschoben, trotzdem dauernd „Ofeffer“ und andere O-statt-P-Fehler;
  Wunsch: „das P mit sehr viel mehr Konfidenz zum O auto korrigiert“, ausdrücklich ohne LLM („nur um Nachbareinträge im Wörterbuch“),
  Autokorrektur Mittel. Analyse (Plan `first-key-neighbour-confidence.md`): der Kandidat wird gefunden (D-038-Buckets) und die Kosten sind
  wirklich 1 - aber die Konfidenz = 1,0 × ln(157)/ln(2000) ≈ 0,665 lag unter JEDER Auto-Schwelle (Mittel 0,75, sogar Aggressiv 0,70), nur die
  Chip-Schwelle (0,30) war erreicht. Der D-039-Rohkoordinaten-Anker hätte voller Konfidenz angewendet, erzeugt „pfeffer“ aber nur, wenn der
  Runner-up der ersten exakten Taste p ist - dasselbe Modell, das den Tipp falsch aufgelöst hat, ist der Richter; plus eine dokumentierte
  Trainings-Asymmetrie (Record unter der geometrischen Taste, Commit unter dem kompensierten Pick), die die Fangerweiterung selbstverstärkt -
  bewusst out of scope.
  Warum keine Nomen-Strafe-Abschaffung (vom Nutzer explizit geprüft): die Bereinigungsrunden (D-504/D-584/D-586/D-589) haben die GETAGGTE
  PROPER_NOUN-Klasse sauber (0 Zeilen < 100), aber die Schutzklasse ist plain NOUN: 116.390 Zeilen (12-49: 51.940, 50-99: 9.971,
  100-299: 7.496), Stichproben ~25-30% Artefakte, und „Virgin“ (62, plain NOUN, dict.tsv Zeile 24763) lebt - Wegfall hieße 1,0 und
  „Virhin“ -> „Virgin“ still auf jedem Level gegen zwei gepinnte Tests. Differenzieren statt Streichen ist als Backlog-Idee ohne eigene
  D-Nummer registriert (doc/plan/backlog.md, des Nutzers „massiver Hebel“, in dessen eigener Session) - bewusst nicht mit D-609 vermischt.
  Zwei Änderungen: (1) `FIRST_KEY_NEIGHBOUR_BONUS = 0,10` in forUnknownToken (nur Kosten 1, vor den D-354/D-371-Caps angewendet, Klemme 1,0;
  der Provider setzt das Flag zentral in candidateConfidence: Kosten 1 + einzige Abweichung an Position 0 + QWERTZ-Nachbarschaft). Arbeitszahlen:
  „Pfeffer“ 0,665 -> 0,765 über Mittel/Aggressiv, Vorsichtig (0,90) bleibt Chip-only; Nomen neu still bei Mittel ab freq ~140 (vorher ~300),
  Aggressiv ab ~96; Nicht-Nomen 12 -> 9 (D-227-lesart-konsistent). (2) `FIRST_CHAR_NEIGHBOUR_MIN_LIMIT = 300` als Floor unter der
  Anteilsteilung der gekappten Nachbar-Buckets (D-209s „Kita“-Form von der Nachbar-Seite: „pfeffer“ Rang 217/222 - fünf Plätze Marge;
  Worst Case 9 × 300 = 2700 vs ~2000 Kandidaten, gegen bestCorrectionMs auf dem Gerät zu bestätigen, dokumentierter Fallback: kleines
  eigenes Digit-Budget).
  Tests: `CorrectionConfidenceTest` +3 (Golden ofeffer >= Mittel/Aggressiv, < Vorsichtig, alle Chip-Floors; „Virgin“-Nadel - selbst ein
  fälschlich gesetztes Flag hebt freq 62 über keine Schwelle; Präfix-Cap schlägt den Bonus bei 0,55), `DictionarySuggestionProviderTest` +3
  (Golden still bei Mittel, Positions-Nadel „pfefver“ -> „Pfeffer“ mid-word nur Chip, Vorsichtig-Chip-only-Pin), `SqliteDictionaryStoreRoboTest`
  +2 (290er-Crowd-Out-Replay der echten 217/222-Marge - alte Grenze 250 wirft raus, neuer Floor 300 hält - und D-041-Digit-Nadel). Der
  D-221-Test `diacriticCandidatesAreBounded...` wurde geteilt: seine correctionCandidates-Seite pinnte exakt die anteilsteil-Kappung, die D-609
  by Design hebt; die diacriticCandidates-Hälfte (unveränderte Semantik) bleibt die Kapp-Nadel, die Korrektur-Seite deckt der dedizierte
  Floor-Test ab. Kein anderes Bestandstest-Pin betraf die geänderten Pfade; D-114/D-227/D-354/D-371-Pins, Ohren/Ihren-Bodenkante und die acht
  goldenen Veto-Flächen unverändert grün. Suite grün (2.099 je Variante, 0 Fehler), assembleDebug/assembleRelease grün. Plan
  `first-key-neighbour-confidence.md` (Umsetzung fertig, Geräteabnahme §7 offen), Topics D-609-Zeile (nächste freie D-610), History §612,
  Spec §36-D-609-Addendum, Bump 1.4.16 -> 1.4.17 (652 -> 653).

- **D-612 [Acronym Canonical Restore: Any Casing] - RESOLVED, device-confirmed (2026-11-30, §613 + device addendum: der Nutzer-Zyklus auf 1.4.18/654 bestätigt die Runde - "Funktioniert", kein Irritant, nichts wieder geöffnet): der D-457-Akronym-Kanon-Restore greift bei
  jeder getippten Schreibweise eines bekannten All-Caps-Eintrags - „Etf“/„Ter“/„Msci“ committen als „ETF“/„TER“/„MSCI“ statt halbgroß.**
  Nutzer-Request (2026-11-30): klein getippt wird bereits still restored („etf“ -> „ETF“, D-457-followup), erst-groß getippt zeigte nur den
  Chip und blieb halbgroß - und am Satzanfang traf es ohnehin jeden: der vorbewaffnete Shift (D-405/D-406) landet als Großbuchstabe im
  Composing, `contextFor()` leitet daraus explicitFirstUpper=true, und der alte Gate (`!context.explicitFirstUpper`) übersprang den Restore -
  die Unterscheidung „explizit vs. vorbewaffnet“ war im einen Boolean gar nicht darstellbar, der Restore wirkte faktisch nur mitten im Satz.
  Die Autokorrektur-Pipeline war nie beteiligt: bestCorrections Kandidatenpool schließt fall-gleiche Kandidaten bewusst aus (ein reiner
  Case-Rewrite ist keine Edit-Distanz-Korrektur), der Chip las die Kanon-Schreibweise direkt aus dem Store, der S-06-Pending-Preview
  resolve-te still zu null (`capitalise(candidate) == input`), und der Commit fiel durch Regel 1 in uppercaseFirst - das nur das erste
  Zeichen anfasst und niemals eine Mehrfach-Großschreibung rekonstruieren kann.
  Die Abwägung machte der Nutzer selbst: der Revert (A-07/D-348) nimmt eine falsch angewandte Korrektur mit einer Geste zurück - die
  Verpass-Klasse bei jeder Tippweise (seine „99 Fälle“) wiegt schwerer als die seltene bewusste Erst-groß-Schreibweise eines
  akronymförmigen Eintrags (sein „1 Fall“: „Nato“ neben gelerntem „NATO“ wird jetzt ebenfalls restored). Die kanonische Schreibweise eines
  All-Caps-Eintrags ist Wörterbuch-Daten, keine Casing-Entscheidung: Regel 1 regiert weiter jede Casing-Entscheidung darunter
  (explicitFirstUpper -> upper im `when` unangetastet - ein expliziter Großbuchstabe wird nie kleingeschrieben), der bereits all-caps
  getippte Token behält seinen D-404-Sinn (isAcronym(word) überspringt den Restore; der lowercaseFirst-Fallback mangelt weiter nie
  „LLM“ -> „lLM“), und C-28-aus überspringt den Restore komplett (D-500) - mit ausgeschalteter Auto-Caps committet „llm“/„Etf“ als
  getippt. Chip-Anzeige unverändert (der Kandidat ist schon all-caps); der S-06-Pending-Preview gewinnt gratis Parität - dieselbe
  capitalise kündigt „Etf -> ETF“ jetzt VOR dem Commit an, der exakt das anwendet (vorher resolve-te er still zu nichts). Ein
  revert-bestätigter Retry bypassed capitalise komplett (D-403/D-359-followup), der Revert hält.
  Tests: `CapitalisationEngineTest` - der alte D-457-followup-Pin („Llm“ blieb „Llm“ bei expliziter Eingabe) by design invertiert zu
  `D-612 the first-char-capitalised spelling of a learned acronym resolves to its real casing` („Llm“ -> „LLM“, explicit), plus
  Mixed-Case-Nadel („LlM“ -> „LLM“); der D-500-Skip-Test bekommt die expliziten Hälften („Llm“ -> „LLM“ bei C-28 an, „Llm“ als getippt
  bei C-28 aus). Kein anderes Pin betraf die geänderten Pfade - D-457-Hybrid-Pins, D-558/D-461-Regel-1-Pins, PendingPreviewTest
  (injizierte capitalise-Lambdas) und die D-404/D-457-Pins des Providers grün. Suite grün (2.100 je Variante, 0 Fehler; die bekannte
  Kotlin-Daemon-Stale-Handle-Klasse „Zugriff verweigert“, D-608/D-609-dokumentiert, traf die Release-Variant-Kompilate und wurde vom
  daemon-losen Fallback beantwortet). Topics D-612-Zeile (nächste freie D-613), History §613, Spec §6-D-612-Addendum,
  Bump 1.4.17 -> 1.4.18 (653 -> 654).

- **D-613 [German Name Pair Marcin/Marvin] - IMPLEMENTED (§614) - data-only, NOT yet device-confirmed: "Marcin" (15, bare NOUN) fliegt raus, "Marvin" (400, NOUN,PROPER_NOUN) kommt rein - der v/c-Vertipper blockiert die Autokorrektur nicht mehr und korrigiert jetzt still zum gebündelten Namen.**
  Nutzer-Request (2026-11-30): beim Tippen von "Marvin" rutscht öfter das QWERTZ-nachbarliche c rein -> "Marcin", und nichts korrigiert; der Nutzer selbst verwarf die Abstuf-Alternative ("gewonnen wäre damit auch nichts") und ordnete Prüfung + Entfernung an. Datencheck vor der Änderung: "Marcin" war gebündelt (A-01 schützt das getippte Wort verbatim), "Marvin" dagegen GAR NICHT - damit war die D-473-Abstufe strukturell wirkungslos (die §44-Override-Quote von 500x erreicht ein gelernter Name mit Verstärkungszählung ab 1 nie), Entfernung war der einzige Hebel; das polnische Pack behält sein "marcin" (1076, PROPER_NOUN) - die wenigen polnischen Nutzer der deutschen Tastatur lernen den Namen lokal (Nutzer-Anruf).
  Die Ergänzung schließt die zweite Hälfte: getipptes "Marcin" ist jetzt unbekannt, und der Fuzzy-Suche fehlte sonst das Ziel - "Marvin" kommt bei 400 rein (ln(400)/ln(2000) ~ 0,788 >= Mittel 0,75 mit Puffer über dem exakten Floor 300, D-473-Präzedenz; Vergleichsband der 90er-Namen im Korpus: Mike 162, Dennis 89, Marvel 85). Kollisionsgeprüft VOR der Wertwahl: einzige Lev-1-Nachbarn "Martin" (2062; Ratio 5,2 -> 0,265) und "Marin" (63; Ratio 6,3 -> 0,297), beide weit unter jeder Silent-Bar (Aggressiv 0,70); QWERTZ-Konfusabel-Scan bleibt bei exakt null Silent-Paaren (403 chip-only, unverändert), D-586-Invariante unberührt.
  Data-only (D-567/D-577-Präzedenz, kein App-Bump): dict.tsv 184.223 -> 184.223 Zeilen (eins raus, eins rein, sortiert hinter "Base 400"), version.txt 61 -> 62, Pack neu gebaut und byte-identisch nach dem Entpacken verifiziert (Version 62 im Archiv), LanguagePackCatalog 61 -> 62 samt Kommentarblock. Tests: DeploymentPinsTest (D-588-Pins), PackQualityLedgerTest, LanguagePackCatalogTest, GermanChatEvaluationTest (Golden-Set über die echten Daten) - 21 Tests, 0 Fehler; quality_score --check grün.

- **D-614 [Alt-Popup Selection Hysteresis] - RESOLVED, device-confirmed (2026-11-30, §615 + device addendum: der Nutzer-Zyklus auf 1.4.19/655 bestätigt die Runde - "Das hat funktioniert. Und der Default ist gut.", kein Irritant, nichts wieder geöffnet): die Selektion im Multi-Entry-Alt-Popup wird hysteretisch - ein leichtes Verschmieren über die Zellkante verschiebt die Selektion nicht mehr, erst jenseits der einstellbaren Schwelle (Slider 4-24 dp, Default 12) selektiert der Nachbar, und der Rückweg zur eben verlassenen Zelle braucht immer die Hälfte (fest 2:1, nie eine zweite Einstellung).**
  Nutzer-Request (2026-11-30): "bei leichtem Verschmieren des Fingers soll erstmal nichts passieren; erst bei Überschreiten einer Schwelle darf der Nachbareintrag selektiert werden" - Default groß genug für unbeabsichtigtes Verwischen, klein genug für eine kleine gewollte Bewegung zum Nachbareintrag. Gemini schlug 12 dp Hinweg / 6 dp Rückweg vor, der Nutzer selbst die Eineinstellungs-Vereinfachung ("Damit es nicht zwei Einstellungen werden" - Rückweg immer die Hälfte); das Grenzen-Modell (Eindringtiefe relativ zur gemeinsamen Zellgrenze, nicht Gesamtweg ab DOWN) wurde in der Bewertung empfohlen und vom Nutzer vor der Umsetzung freigegeben.
  Ist-Zustand: D-380 (Smear hält den Long-Press am Leben) und das D-198-Slop-Gate (~8 dp ab DOWN) filterten das Zittern, aber DANACH folgte die Selektion dem rohen Finger-x 1:1 (reine Enthaltensprüfung) - die ersten ~9 dp über die Zellgrenze flippten die Vorselektion stumm weg.
  Umsetzung: `HorizontalLongPressPopup.resolveIndexWithHysteresis` (rein, getestet; `PopupSelection(index, cameFromIndex)`, `NO_CELL_SELECTED` geteilt mit dem D-520-Sentinel), View-Felder `popupCameFromIndex`/`popupAnchorIndex` (in openPopups drei Platzierungs-Zweigen gesetzt), updatePopupSelection reicht enterPx = dp(Einstellung), returnPx = enterPx/2; schnelle Mehrzellen-Slides laufen Zelle für Zelle mit je eigener Grenzen-Schwelle - die Selektion landet auf der tiefsten wirklich erreichten Zelle statt zu teleportieren; der D-520-Sentinel bleibt bis zur schwellenüberschreitenden Eindringtiefe ab der Ankerzelle (Gerade-Release committet weiter die Corner-Default). Pipeline wie das D-32-Muster: SettingsStore-Key `d614_alt_popup_hysteresis_dp` (inkl. Export-Order), RawSettings, Mapper-Clamp 4-24, Service-Verdrahtung `altPopupHysteresisDp`, SeekBarPreference (4-24, Schritt 1, Default 12) neben dem D-32-Delay, Titel/Summary in allen 32 Locales. 12 dp ~1,5x über dem System-Slop, ~15-30% einer Minimalzelle (40 dp), deutlich unter einer gewollten Nachbar-Bewegung (~32 dp ab Key-Zentrum).
  Tests: `HorizontalLongPressPopupTest` +7, `SettingsMapperTest` +1; Suite grün (2.108 je Variante, 4.216 gesamt, 0 Fehler). Topics D-614-Zeile (nächste freie D-615), History §615, Spec L-05-D-614-Addendum, Bump 1.4.18 -> 1.4.19 (654 -> 655).

- **D-615 [Explicit-Switch Layout Follow] - RESOLVED, device-confirmed (2026-11-30, §616 + device addendum: der Nutzer-Zyklus auf 1.4.20/656 bestätigt die Runde - "Funktioniert wieder", kein Irritant, nichts wieder geöffnet): der explizite Sprachwechsel nimmt sein Layout wieder mit - Space-Swipe DE->EN landet auf QWERTY, automatisch gewechselte Sprachen behalten das D-400-Pinning; Boolean-Setting, Default AN.**
  Community-Finding (2026-11-30, Nutzer-Analyse im Chat vorab bestätigt): der D-400-Pin hatte auch den Layoutwechsel verschluckt, den der manuelle G-01-Space-Swipe vor D-400 immer vollzogen hat (QWERTZ -> QWERTY beim Wechsel Deutsch -> Englisch) - Kollateralschaden derselben Reparatur, nicht diskutierter Bestandteil: der D-400-Anlass war ausschließlich die Automatik (5 englische Wörter -> stilles QWERTY-Flip), und beide Wechselpfade liefen durch dieselbe `applyActiveLanguageToView()`. Nutzer-Entscheidung vor der Umsetzung (beide offenen Fragen mit Ja beantwortet): D-502 (frisch installiertes Sprachpaket wird aktiv) zählt als explizit, und der nicht-lateinische Override (Griechisch/Kyrillisch) bleibt vom Setting unberührt - physikalische Notwendigkeit, keine Präferenz.
  Umsetzung: dritter Parameter `LayoutRegistry.kindFor(systemLocale, activeLanguage, explicit)` - `explicit = true` lässt im Latin-to-Latin-Fall das Layout der aktiven Sprache gewinnen (DE->EN = QWERTY, DE->FR = AZERTY, DE->DE unverändert QWERTZ), der Default `false` erhält das komplette D-400-Verhalten für jeden bestehenden Zwei-Argument-Call. Wie der Wechsel erreicht wurde, wandert als Bit neben die Sprache selbst (`ActiveLanguageStore.save(context, language, explicit)`/`loadExplicit`, Key `active_language_explicit`) - genau das hält die Semantik über Service-Restarts konsistent: explizit gewähltes Englisch bleibt nach Reboot QWERTY, auto-promotetes Englisch bleibt auf deutschem Gerät QWERTZ. Pre-D-615-Installationen lesen das fehlende Bit als false (konservative Richtung: exakter D-400-Pin, bis der nächste explizite Swipe es schreibt). Alle Schreibseiten setzen Feld+Store zusammen: `toggleLanguage()` explicit=true, D-502-Adoption in `LanguagePacksActivity` explicit=true (Nutzer-Entscheid 1), D-130-Promotion und Sprach-Entferner-Fallback explicit=false; `installStores()` übernimmt das Bit zusammen mit der Sprache. `applyActiveLanguageToView()` leitet ab aus `activeLanguageExplicit && settings.layoutFollowsExplicitLanguageSwitch`; ein neuer `applySettings()`-Hook leitet sofort beim Umschalten neu ab (Konvention der anderen Toggles). Der nicht-lateinische Override gewinnt mit oder ohne `explicit` - ein expliziter Wechsel nach Griechisch/Kyrillisch verhält sich exakt wie vor D-615.
  Setting-Pipeline wie gehabt: Key `d615_layout_follows_explicit_language_switch` (inkl. Export-Order, thematisch neben D-398), RawSettings-Feld, Mapper-Pass-through, SwitchPreferenceCompat direkt unter dem D-398-Regler (Sprachbereich der Dictionary-Kategorie), Titel/Summary in allen 32 Locales.
  Tests: `LayoutRegistryTest` +2 (explizit überschreibt den Pin in allen Latin-Kombinationen inkl. System-Englisch -> QWERTZ; Non-Latin-Override + Default=false-Pin), `SettingsMapperTest` +1, `SettingsStoreRoboTest` +1. Suite grün (2.112 je Variante, 4.224 gesamt, 0 Fehler). Topics D-615-Zeile (nächste freie D-616), History §616, Spec D-400/D-615-Addendum, Bump 1.4.19 -> 1.4.20 (655 -> 656).

- **D-610 [Plain-Noun Noise Purge (de)] - IMPLEMENTED (§617) - Datenrunde, Pack 63, noch nicht gerätebestätigt: die D-504-Restklasse endlich gesweept - 116.389 plain-NOUN-Zeilen, 93.308 per Schild belegt, 20.637 Retags zu PROPER_NOUN, 968 belegte Drops.**
  Nutzer-Freigabe (2026-12-01) auf der Review-Liste scratchpad/d610_review_list.md; Zensus vor dem Sweep (Hausregel), Klassifikator v3 mit fünf Schilden (Wiktionary-Nomen 70.500, Komposita mit Fugen-Regel 12.006, Nominalisierungs-Suffixe 2.802, Lemma-Links 5.801, Genitive 499). Standard-Schicksal Unbelegtes: PROPER_NOUN-Retag, nie der Drop (Entscheidung 1 des Plans, bestätigt). Kleinbuchstaben-Band separat: 1.355 Tag-Fixes (waren->VERB, europäischen->ADJECTIVE - die Junk-Zeilen blockierten die echten Verb-Lemmas), 112 Schild-Renames (deutsche->Deutsche, meister->Meister, schütze->Schütze). Drops nur mit Einzelbeleg: EN-Rauschen >= 50 (479, inkl. The/New/University), römische Zahlen (28), Truncations (52), EN-Plural/Gerundium-Artefakte (75), Fragmente (25+). Kurat-Keeps gegen Schild-Lücken: KI, Risiken, Betracht, die -ung-Klasse, Demonyme (Warschauer-Klasse), Sojus, deutsche/en-Homographe (Hi/Hey/OK/eh/ah/rot/pi).
  Nachlauf-Klasse des Sweeps selbst (alle vom Gate auf dem ersten Lauf gefangen): 59 Waisen-Lemma-Links in gedroppte EN-Köpfe mitgedroppt, 508 Bigram-Zeilen nach D-584-Hygiene (78.254 -> 77.746), 3 legitime stille Paare aus den Renames (alge->Alte, maa->Max, beete->Beste) in die kuratierte D-586-Blacklist verschoben (runtime-inert: bekannte Wörter korrigiert nie). Verhalten heute neutral (nounLike gleich für beide Tags) - Golden Set Vorher = Nachher gepinnt; der Payoff ist der Kurven-Split D-611 hinter dem Phasen-Gate.
  Ledger: neue Zeile Q18 (weight 4, core y - der D-600-Ratchet verbreitert coreMissing aller Packs und den EN-Bundled-Satz), de 40 -> 44. dict.tsv 184.223 -> 183.195 Zeilen, version.txt 62 -> 63, Pack neu gebaut und byte-verifiziert, Catalog 63/44. Guide: Q18-Verfahrens-Sektion (die Tür für die anderen Packs, el -> es -> fr per M12-Handoff). Tests: BundledDictionaryDataTest +1 (Rotguards Pfeffer-bleibt-NOUN/Virgin-PROPER_NOUN), LanguageRulesTest auf den 7-Wort-Blacklist-Satz aktualisiert; Gates PASS (beide Invarianten), quality_score --check grün; volle Suite grün (2.113 je Variante, 4.226 gesamt, 0 Fehler). Bump 1.4.20 -> 1.4.21 (656 -> 657) fährt als eigener Abschluss-Commit; Push fährt der Nutzer selbst.

- **D-616 [English Ledger Catch-Up (en)] - IMPLEMENTED (§618), Runde 1 von 5 - gebündeltes EN, bewusst kein Bump/APK, Commit ohne Push (Nutzer-Vorgabe): die Q18/en Plain-NOUN-Purge ist gefahren - Spalten-Lese gegen die deutsche Referenz (de 44 / en 27), fünf Runden als eigene abhängige Sessions (Q18 -> Q07 -> Q03 -> Q06 -> Q04; Basis-Ausstieg mit Q07, Deckel 43:44).**
  Census vor dem Sweep (Hausregel, scratchpad/d616_q18_census.py, Seed 616): 8.518 plain-NOUN-Zeilen mit Großbuchstaben in 16 Evidenz-Klassen; das lowercase-Band (44.968 Zeilen) Clean-Befund ohne Aktionsklasse (0 Mojibake, 133 Unicode-Lehnwörter bestehen nach Q11, jpg/mph-Klasse M1-bewusst klein). EN-Schilde anders als de: Kapitalisierung ist kein Wortklassen-Signal, das Wiktionary-Schild dokumentiert beide Schreibweisen (king UND King) -> Both-Cases ist die Review-Klasse; D-574/D-570-Entscheidungskorpus als Kurat-Schild, die Mischformat-Lemma-Spalte (kaputte Klasse did->de/has->ha/his->hi/had->get) bewusst KEIN Schild - ihre Reparatur ist Runde 3 (Q03/en).
  Hand-Richtung: >=100-Band vollständig zeilenweise (264), darunter Band-Default + Kuratlisten (de-Disziplin, 3 x 50 Stichproben), kleine Review-Klassen zeilenweise. Bilanz decisions.tsv: **936 KEEP** (gewöhnliche Wörter, die das Dict nur kapitalisiert kennt: National, King, Union, God, Apple, Fox, Jersey, Cheddar, Riesling, Gouda, Greyhound, Frisbee, pH ...), **7.582 RETAG** (NOUN,OTHER -> NOUN,PROPER_NOUN,OTHER nach Enum-Ordnung, Lemma byte-identisch), **0 Drops** (D-610-Grundsatz). Grenzfälle dokumentiert: China->RETAG (Länder-Masse), Titelwörter->KEEP vs. Namenspräfix-Kürzel (Mr/Dr/St)->RETAG, Fremd-Artefakte (La 3.314) -> RETAG mit Residual-Vermerk.
  Gates: quality_gate --lang en PASS, Confusables 0 stille Paare außerhalb der Blacklist, Kontraktions-/Colloquial-Floors OK, Veto-Zensus 43/70, build_en_dict BUILD VERIFY PASS (sha256 290fb79d...). Ledger FIRST im Commit: Q18/en x, en 27 -> 31; BUNDLED_ENGLISH_QUALITY 31, BUNDLED_ENGLISH_CORE_MISSING {Q07, Q18} -> {Q07} (Pin-Kopien, sonst rote PackQualityLedgerTest). **Bewusst offen gelassen: version.txt/Reseed und APK** (Nutzer-Vorgabe) - nach D-578 erreicht die Asset-Änderung Bestandsinstallationen erst mit der Abschluss-Reseed-Runde vor dem nächsten Release; der Schritt ist geparkt, nicht vergessen. Suite grün (fokussiert + voll). Plan-Chips gestempelt; Runde 2 (Q07/en, der Basis-Ausstieg) läuft als eigene Session.
  Runde 2 Stand (2026-12-03, §619, docs-only): Intake-Format (`scratchpad/d616_r2_usage_log.md`, Schema getippt/bekommen/erwartet + Kontext) und Wegwerf-Diagnose-Harness (`scratchpad/d616_r2_diagnose.py`, nur lesend; CorrectionConfidence-Live-Mathematik nachgebaut — ratioFactor ln(ratio)/ln(500), frequencyFactor ln/ln(25|2000), Caps 0.55/0.72, Schwellen 0.90/0.75/0.70; Smoke sue→due 62,3x → 0.665 = bestätigt-schlecht-Band, nie silent) stehen — Funde noch keine, Q07/en bucht nicht (Guide-Regel: nur mit echten Fixes), en bleibt 31, Basis-Hinweis {Q07}. Nutzer-Freigabe: Runde 3 (Q03/en) schließt an den Stand-Commit an; Konto-Abweichung dokumentiert — Q03-Buchung dann 31 → 35 statt 32 → 36, `BUNDLED_ENGLISH_QUALITY` 35, `BUNDLED_ENGLISH_CORE_MISSING` hält {Q07}, bis die Nutzungsphase Q07 nachzieht (dann 35 → 36, Hinweis erlischt).
  Runde 3 - IMPLEMENTED (§620, 2026-12-03, kein Bump/APK, Commit ohne Push): die Q03/en Lemma-Link-Reparatur ist gefahren. Census (Hausregel, `scratchpad/d616_r3_census.py`): Mischformat dokumentiert - 45.307 × 3 / 43.437 × 4, 0 dangling/0 Selbst/0 Zyklen/0 Chains - und die M12-Audit-Notiz „en hat kein Lemma-FORMAT (3 Spalten)" als ungenau korrigiert; Format-Entscheidung: **unlinkiert = eigenes Lemma** (de-Präzedenz), NICHT umformatiert. Alle 560 Mismatch-Zeilen einzeln gegen die kommittierten Wiktionary-Rohdaten gerichtet (Merge linkt die Form auf den Entry, der sie beansprucht - Junk-Entries `de`/`got`/`ha`/`hi`/`fee` und Regularisierungs-Lemmata `grew`/`spoke`/`lit`/`sang`/`felt`/`teeth` sind der Ursprung der Kaputt-Klasse). Bilanz (`scratchpad/d616_r3_decisions.tsv`, Validierung PASS): **15 R** (did→do, has→have, had→have, his→he plan-benannt/roh-still-dokumentiert, came/comes/coming/comings→come, yeses/yessed/yessing→yes, fed/feds→feed, feltings→felting, teethings→teething), **42 U** (6 Kopfzeilen mit Fremd-Pointer: feed→fee, come→cum, yes→ye, felting→feel, teething→tooth, dubious→automatic + 36 Nicht-Wort-Mints aus echten Familien entgiftet, **0 Drops**, word/freq/POS byte-identisch), **504 K** (371 roh-bestätigte Irregularia/Akronyme + 133 root-konsistente Intermediate-vs-Root; Grenzfälle dokumentiert: Junk-intern de-Familie, able→can-Quirk, cc:d→cc). Collision Rule per Konstruktion (nur Spalte 4 von 57 Zeilen geschrieben/entfernt), Shapes clean (0 Whitespace/Slash; cc:d + WiFi-ing dokumentiert), POS-Veto-Zensus 558 report-only. Apply assert-geprüft (88.744 Zeilen konstant, 0 dangling/Selbst/Chains, sha256 ac8d18e1...). Bewusste Grenze: 2.343 Prefix-OK-Links nicht roh-bestätigt (94,5 % sind es) als benanntes Residual für Runde 4 (Q06)/Mint-Sweep. Gates grün (quality_gate, Confusables 0 stille, Veto-Zensus 43/70, build_en_dict VERIFY). Ledger FIRST im Commit: Q03/en x, en **31 → 35** (§619-Konto-Abweichung; Basis-Hinweis bleibt {Q07} bis zur Q07-Buchung, dann 36), `BUNDLED_ENGLISH_QUALITY` 35, `BUNDLED_ENGLISH_CORE_MISSING` hält {Q07}; version.txt/Reseed weiter geparkt auf 6. Suite grün (2.113 je Variante, 4.226 gesamt, 0 Fehler). Plan-Chips Runde 3 gestempelt; Runde 2 offen auf der Nutzungsphase, Runden 4 (Q06, braucht diese Runde) und 5 als eigene Sessions.
  Runde 2 geschlossen (§621, 2026-12-03, Nutzer-Entscheidung): EN wird nur selten genutzt - die Nutzungsphase kann die individuellen Funde der Klasse (fehlende Wörter, Frequenz-Kollisionen, confirmed-noise) nie liefern; Q07/en wird als **dokumentierte `n`-Entscheidung** gebucht statt `x` (regelkonform: das Ledger erlaubt `-` → `n`; Präzedenz Q17/en = `n`; ein `x` ohne echte Funde kam nie in Frage, Guide Q07). Dokumentation in der Klassen-Sektion selbst (Guide Q07): Material existiert nur wo echte Nutzung existiert; Intake-Log bleibt liegen, `n` → `x` bleibt unter den Append-only-Regeln offen. **Basis-Hinweis erlischt** (`BUNDLED_ENGLISH_CORE_MISSING` {Q07} → leer, Pin-Kopien), en bleibt **35** (ein `n` bucht nichts), Konto-Folge akzeptiert: Plan-Deckel bis auf Weiteres **42:44** statt 43:44 (späteres n→x: 43:44). version.txt/Reseed weiter geparkt auf 6. Suite grün (2.113 je Variante, 4.226 gesamt, 0 Fehler). Commit ohne Push; Runden 4 (Q06) und 5 (Q04) unabhängig von dieser Entscheidung.
  Runde 4 - IMPLEMENTED (§622, 2026-12-03, kein Bump/APK, Commit ohne Push): die Q06/en Lemma-Spalten-Reparatur ist als **verifizierter No-Op** gebucht. Census vor dem (Nicht-)Apply (Hausregel, Review-Liste `scratchpad/d616_r4_review_list.md`, Nutzer-Go 2026-12-03 auf die korrigierte Arithmetik): `lemma_check.py` über die gesamte Spalte - 88.744 Zeilen / **43.395 Links** (43.437 minus Runde 3s 42 Unlinks), **0 Selbst-Links / 0 Zyklen / 0 Chains, PASS**; `lemma_repair.py` Dry-Run 0 Änderungen. Herleitung des flachen Zustands: D-468 (Lemma-Reparatur: 31 Pakete, §484) hatte en 2026-09-17 bereits geflattet („2.496 rows changed, 0 cycles — chains only"), kein neuer Link wurde seit D-468 geschrieben (Runde 1: Lemma-Spalte bewusst kein Schild; Runde 3: nur Spalte 4 von 57 Zeilen), und der Vor-R3-Bestand misst ebenfalls 0/0/0 - Runde 3s Link-Edits landeten auf flachen Roots. Buchung nach Guide-7c-Regel 4 (das Verfahren zählt, nicht die Ernte): **Q06/en x, en 35 → 37** (Korrektur gegen den vor Runde 2 geschriebenen Plan-Chip „36 → 38" - Q07/en wurde als `n` gebucht, ein `n` bucht nichts; dem Nutzer über das Question-Tool gesurfacet und bestätigt), `BUNDLED_ENGLISH_QUALITY` **37** im selben Commit (Pin-Kopie, Kommentar dokumentiert den No-Op), `BUNDLED_ENGLISH_CORE_MISSING` bleibt leer (Q06 non-core, Ableitung seit §621 leer). word/freq/POS byte-identisch durch Nicht-Schreiben: sha256 ac8d18e1... (Runde-3-Record) exakt reproduziert, git diff am Asset leer, Evaluation Vorher = Nachher trivial. Suspects-Subscan: 10 Treffer, alle morphologisch echte Paradigmen mit Frequenz-Asymmetrie (according←accord, data←datum, ground←grind ...) - dokumentierte Keeps, Band außerhalb Q06-Scopes per D-468s eigener Begründung (Frequenz-Tie-Break würde den suppletiven Paradigm-Judgement-Call unter anderem Namen still wiedereinführen). Runde-3-Residual adressiert und **offen benannt** gehalten: die 2.343 nicht roh-bestätigten Prefix-OK-Links sind kein struktureller Defekt (lemma_check läuft über genau sie mit PASS) - Link-Qualitäts-Material (Q03-Klasse: Intermediate-vs-Root, Mints, Junk-Claims; volle Liste in `scratchpad/d616_r3_census.tsv`) für eine spätere Mint-Runde, nicht gebucht, nicht vergessen. Gates identisch zur Vorher-Messung: quality_gate --lang en PASS, Confusables 7 AUTO-APPLY-Paare (ij/iz/ae/iy/ne-Junk-Zeilen) alle in `EnglishRules.bundledConfusablesBlacklist()` - 0 stille Paare außerhalb, build_en_dict BUILD VERIFY PASS, quality_score --check grün. Ledger FIRST im Commit. version.txt/Reseed weiter geparkt auf 6. Suite grün (2.113 je Variante, 4.226 gesamt, 0 Fehler). Plan-Chips Runde 4 gestempelt; Runde 5 (Q04/en, Paradigma-Vervollständigung) bleibt als letzte Runde.
  Runde 5 - IMPLEMENTED (§623, 2026-12-03, Commit ohne Push): die Q04/en Paradigma-Vervollständigung ist gefahren. Scope zuerst gesurfacet und bestätigt (complete-existing-lemmas-only, §322/D-322-Präzedenz; dazu die korrigierte Arithmetik **37 → 42** - der Plan-Chip „38 → 43" stammt von vor Runde 2s `n`-Entscheidung, ein `n` bucht nichts). Census (Hausregel, `scratchpad/d616_r5_census.py`, Merge-Logik zeilengenau wiederspielt): Ratio-Sanity je Guide Q03/Q04 **bestanden** - die drei Median-Ratios reproduzieren D-422s §368-Records exakt (0,4071 n=26.403 / 0,4841 n=27.050 / 0,0667 n=1.799; de-Familie 0,355/0,417), kein Bug; Mint-Abdeckung gemessen (Lemmata 28.579/6.930/931, deren Formen als 26.403/27.050/1.799 Paare vorhanden), die 3-Spalten-Hälfte: 30.149 case-exakt in den Quellen, 15.200 außerhalb (source-limited, Guide-7c-Regel 4). Scope-Anwendung: von 1.436 Mint-Kandidaten sind **333 in-scope** (3-Spalten-Lemmata; die 1.103 Form-an-Form-Kandidaten scheiden per bestätigter Definition aus und würden Runde 4s verifiziert flache Lemma-Spalte re-verketten). Review-Liste `scratchpad/d616_r5_review_list.md`, Nutzer-Go 2026-12-03: **76 MINT / 247 SKIP** in 11 dokumentierten Klassen (`scratchpad/d616_r5_decisions.tsv`, UNCLASSIFIED-Assert = 0) - MINT: 59 NOUN,OTHER (inkl. echte Latein/Griechisch-Plurale modi/tali/folles/gentes/familiae/megara/œuvres und 17 Akronym-Plurale nach D-570s keep class 2), 9 VERB (smithed, vanning/vanned, leafs, pottering/pottered, miced, keeling, hemming), 8 ADJECTIVE (kinder, messier, wilder, iller, hipper, pinker, balder, tangier); SKIP-Klassen u. a.: 105 Non-Wörter (bornt, wifes ≠ wives!, previouses), 59 D-568-Funktionswort-Re-Mints (die Census-Spitze ist §568s Entfernungsklasse - ands@292.626 rank 5; PINNED_TOP_25 blockt ohnehin), 10 Confusables-Konflikte (13 neue stille Paare ≥ 0,70 mit der echten Scanner-Formel, Ernstfall mane(22) → mans(3.200) = D-330-dein/sein-Gestalt; **Drop statt Waiver** - "a missed completion is the far safer failure", D-CASE-GUARD-Philosophie), 4 Veto-Victims (Hanses/Maus/rotes/starker), 2 Casing-Fallen (PROMs/OOPs - proms/oops existieren kleingeschrieben nicht), united/commons als D-570-Rücknahme dokumentiert (+ Q07-Notiz, n → x bleibt offen), 22 Namens-Flexionen (Mussolinier-Präzedenz), 13 Non-Standard-Komparative. Apply assert-geprüft (`scratchpad/d616_r5_apply.py`): 88.744 → **88.820** (+76, append-only byte-prefix, 0 Case-Dupes/0 dangling/0 Selbst-Links/0 Chains, Floors aus den reproduzierten Ratios); ehrliche Prozessnotiz: der erste Apply-Durchlauf mintete bare-NOUN ({NOUN}) - das D-444-Gate fing es vor allem anderen, Asset restored, Re-Apply mit der NOUN,OTHER-Konvention (VERB/ADJECTIVE-Einzeltag-Präzedenz gegen AAing/darker bestätigt). Gates grün: quality_gate --lang en PASS, Confusables unverändert (7 AUTO-Paare in der Blacklist, 0 neue stille), build_en_dict BUILD VERIFY PASS sha256 6ec7e333..., Veto-Zensus 43/70, quality_score --check grün. Ledger FIRST im Commit: **Q04/en x, en 37 → 42**; `BUNDLED_ENGLISH_QUALITY` **42** (Kommentar dokumentiert die Runde), `BUNDLED_ENGLISH_CORE_MISSING` bleibt leer (Q04 non-core). **Abschluss-Reseed durch Nutzer-Entscheidung 2026-12-03 vom Park geholt**: version.txt/BUNDLED_DICTIONARY_VERSION **6 → 7** (DeploymentPinsTest pinnt die Gleichheit) + App 1.4.21 → 1.4.22 (657 → 658) als eigener Bump-Commit nach diesem Commit (D-610-Präzedenz 52324456), Release-APK + sha256-Record dort - die D-578-Lektion: dieser Schritt trägt die vier EN-Datenrunden zu Bestandsinstallationen. Suite grün (fokussiert + voll). **Endstand: en 42 : de 44** - die strukturelle Restdifferenz ist Q17/en = `n` (nie buchbar), kompensiert durch en's Q05 (2), das de per Konstruktion nie bucht; näher am Deutschen geht es für en strukturell nicht. Plan am dokumentierten Ende (Chips Runde 5 gestempelt, korrigierte Arithmetik); beide Commits ohne Push, Push fährt der Nutzer selbst.


- **D-619 [Feature-Tips Rollout: sechs weitere Tips + Gesten-Prominenz] - RESOLVED, device-confirmed (2026-12-05, §627: der Nutzer-Zyklus auf 1.4.26/662 bestätigt die Runde - "Das scheint alles super zu funktionieren. Bitte abhaken.", kein Irritant): sechs Ereignis-Tips am eigenen Hilfs-Moment (Clipboard-Chips beim ersten Zeigen, Emoji-Suche beim ersten Ergebnis, Nächstes-Wort bei der ersten Annahme, D-130-Sprachpromotion neben dem Toast mit Sprachnamen im Text, Glide bei der ersten Auflösung, Tier-3 beim ersten echten Refine), der Onboarding-Schritt "Gesten" (fünf Alltags-Gesten als Bullets) und die Gesture-Tip-Queue für Bestandsinstallationen (ein Gesten-Tip pro Session, feste Reihenfolge Seitenwechsel -> Wort löschen -> Cursor -> Sprache -> Ausblenden, 10-Commit-Gnadenfrist, fälliger Slot wird verbraucht oder verfällt, Ereignis-Tips immer vorrangig).**
  Nutzer-Antwort (2026-12-04, nach D-559s Geräteabnahme): alle sechs vorgeschlagenen Tips freigegeben plus "Außerdem müssen die Gesten wirklich sehr prominent beworben werden. Viele wissen sonst gar nicht, dass sie zur Verfügung stehen und wie einfach und intuitiv sie die Bedienung machen. Wenn das Onboarding das leistet, gerne." Alle sieben offenen Calls (§4 des Plans) wie empfohlen entschieden.
  Umsetzung: Mechanismus unangetastet - nur `maybeArmFeatureTip(id, text)` als verallgemeinerter Arming-Seam (Store frisch im Trigger-Moment, ein-aktiv-Regel, Persistenz genau beim Arming) hinter sechs neuen Helpers. Trigger-Stellen: `showClipboardChipIfAvailable` (zeigen, nicht tippen; die Chips pushen direkt an der Injektion vorbei, der Takeover kommt erst mit dem nächsten ordentlichen Refresh - erst sehen, dann erklärt bekommen), `EMOJI_SEARCH_RESULT`-Zweig nach commit/exit, `NORMAL`-Zweig mit am Kopf erfasstem `nextWordAcceptance`-Diskriminator (vor clearComposing; Arming nach dem learnWord-Tick), `trackSustainedLanguageUsage` (kein Commit dort, kein Tick-Interplay), `finishGlideSession` bei gesetztem `glidePendingCommit` (nur mit Opt-in erreichbar), `applyTier3Outcome` bei `outcome.activated` mit nicht-leeren Suggestions (Suggestion bleibt herkunftsfrei - Existenz-Teaching, kein Schema-Zug).
  Gesten (M2): `OnboardingStep.GESTURES` zwischen Sprachauswahl und Modell-Import (Multi-Line-Body nach dem welcome-Body-Präzedenz: f08/f10/f36/f09/f11 als Bullets + dezenter Verweis auf die Übersichtsseite; Replay über den bestehenden Settings-Eintrag) und die reine Planer-Klasse `onboarding/GestureTipQueue` (SESSION_ORDER, SESSION_GRACE_COMMITS = 10, ein Serve pro Session, fälliger Slot served oder lapses - D-627; Rest-Queue aus `FeatureTipStore.shownIds()` abgeleitet, keine eigene Queue-Persistenz; die fünf GESTURE_*-Ids machen die Flags reset- und backup-fähig wie bei den Ereignis-Tips). Serviert im Commit-Tail `noteWordCommitted` strikt nach dem Tick.
  Strings (D-628): 6 Feature-Chips (2 mit %1$s: Sprachname, Glide-Wort), 5 Gesten-Chips, Onboarding-Titel + Multi-Line-Body - 13 neue Strings in allen 32 Locale-Dateien über drei idempotente Byte-Level-Skripte (d619_tips/d625_onboarding/d626_gesture_strings.py, CRLF-erhaltend nach der §626-Lektion).
  Tests: `GestureTipQueueTest` +7 (JVM: Gnadenfenster, feste Reihenfolge mit Skip gezeigter, ein Serve pro Session, Session-Reset leitet Rest-Queue neu ab, aktiver Tip lässt den fälligen Slot verfallen, warten- dann-servieren, erschöpft), `OnboardingTest`-Pins auf den Fünf-Schritte-Flow aktualisiert (Follow-up 473f8714 - die volle Suite fing die veralteten Pins; Enum-Wachstum wandert künftig IM SELBEN Commit mit den Test-Pins), `UiLocaleConsistencyTest`/`FeatureTipsTest`/`SuggestionControllerTest` grün. Volle Suite grün auf dem gebumpten Stand (2.133 je Variante, 0 Fehler; +7 gegenüber D-559).
  Abschluss (2026-12-05): Bump 1.4.25 -> 1.4.26 (661 -> 662, b35e2607), Device-Glance-APK (sha256 31885c33…, aapt2-verified, Cert-Match) vom Nutzer bestätigt - "Das scheint alles super zu funktionieren. Bitte abhaken."; Plan `feature-tips-rollout.md` nach done/ verschoben, History §627. Der Kanal bleibt konstruiert offen: der Reset-Button deckt jeden künftigen Tip ab, ein neuer Tip bleibt ein Id + Trigger-Ort + String-Satz.


- **D-633/D-634/D-635 [URL-Fragezeichen als linke Ecke der Slash-Taste, Sonderzeichen-? als Primär-Alt auf der !-Taste, Math-Seite nur noch automatisch] - RESOLVED, device-confirmed (2026-12-08, §632 + Gerätezyklen auf 1.4.32/668 "Fast perfekt" und auf 1.4.33/669 "Alles perfekt. Bitte schließe den Punkt ab."): "Das braucht man da nicht. Und es kostet Zeit, wenn man an das Fragezeichen ran will." war dabei der eine Korrektur-Punkt - das `?` committet am `!` jetzt direkt per Long-Press, kein Popup.**
  Nutzer-Anfrage (2026-12-07, Reihenfolge-Chip 4 des Elf-Task-Batch, Diskussionsplan `question-mark-and-page-navigation.md`, drei Teile): URL-Tastatur ohne "?" (D-633), Sonderzeichenseite ohne "?" (D-634), Math-Seite aus der manuellen Navigation (D-635). Befund vor dem Anfassen re-lokalisiert - alle Zeilenangaben bestätigt, die D-632-Chip-3-Verschiebungen eingerechnet (KeyGesture Up-Wisch jetzt :121 statt :81, Service-Handler :5088-5094 statt :5083-5089, initialSurfaceFor :10139 statt :10077; Semantik unverändert).
  D-634 direkt gebaut (Plan: konkret und unstrittig, kein Call nötig): die Sonderzeichen-Seite bekommt ihr erstes "?" - die !-Taste der Shift-Symbol-Reihe trägt ? als Primär-Alt, das D-509-rechte Ecksymbol zeigt das ? selbst, das Popup hält die zwei Zellen ["!", "?"] mit der eigenen ! wertbasiert vor-selektiert (Straight-Release tippt weiter !, Slide committet ?), die Nachbar-( )-Popup-Mechanik; das künftige D-636-Setting gated die neue Ecke automatisch (7827e418; D-102-Zeile-3-Schlichtheits-Pin um die neue ! erweitert).
  Die drei Calls BÜNDELT in der Session gestellt und beantwortet (2026-12-08), zwei Abweichungen von den Empfehlungen: (1) D-633 - Nutzer: ? als LINKES Ecksymbol der /-Taste, rechts bleibt das Multi-Dreieck, ? hängt links ans Popup ("Passt das?" - ja, mechanisch verifiziert: das Popup zentriert die wertbasiert vor-selektierte / über dem Finger und wächst nach rechts, die führende ?-Zelle liegt genau links). Umsetzung: URL_SLASH_ALTERNATIVES nach drei Runden Absichts-Bündelung entkoppelt (D-144s Kein-/-Regel fallen gelassen 2026-10-26, D-499s /-Zelle absorbiert, jetzt D-633s führende ?), die charKey-Hilfsmethode bekommt leftHint, und die D-98-Dreiecks-Regel füllt jede FREIE rechte Ecke (war: nur bei Tasten ohne jede linke Ecke) - keine bestehende Taste schaltet um, die URL-/-Taste ist die erste left-only-Popup-Taste (665c3edb; Griechisch reitet die geteilte urlBottomRow unverändert). (2) D-635 - Nutzer: Long-Press auf !?# BLEIBT ("kann mal praktisch sein" - jetzt der eine manuelle Weg auf die Math-Seite), Wisch nach oben STREICHEN, und der ?123-Button der Sonderzeichen-Seite wird durch ABC ERSETZT statt ersatzlos zu entfallen (direkter Rückweg zur Hauptseite); kein Setting (Empfehlung gefolgt). Umsetzung: D-19-Zyklus zweiteilig (Buchstaben ↔ Sonderzeichen-Seite, exakt die Origin-Formulierung), die Math-Seite liegt außerhalb des Zyklus (ihr Rückwärts-Wisch folgt der eigenen ABC-Logik zurück zu Buchstaben, der Vorwärts-Wisch läuft zur Sonderzeichen-Seite), OPEN_SYMBOL_LAYER samt Enum-Wert und Service-Zweig entfernt (Aufwisch auf !?# endet in NONE in jedem Modus, die §48-Ausnahme bleibt - D-507s "der Tap ist die ganze Funktion" jetzt in allen Modi), KeyCode.NUMERIC verlässt das Enum mit seinem letzten Emittenten, die reserved-but-inert-Slot-Behandlung deckt die Seiten-ABC über die bestehende LETTERS-Regel identisch ab (f73098c7).
  Strings (Plan §4.5, kein neuer Tip): vier String-Familien in allen 32 Locales mechanisch angepasst (scratchpad/d635_strings_apply.py, per-Sprache Muster, hart verifiziert; Nachbesserung für die zwei griechischen Kasus-Paare): D-626-Seitenwechsel-Tip und Onboarding-Gesten-Body ohne Zahlen-Wort ("zwischen Buchstaben und Symbolen"), D-19-Summary zur einen Sonderzeichen-Seite und ohne ?123 in der Seiten-Tasten-Enumeration ("(!?# / ABC)"), D-89-f08-Beschreibung zur einen Seite (0ac5571d; UiLocaleConsistencyTest grün, Namen/Platzhalter unberührt).
  Tests: SymbolLayoutTest +1 D-634-Pin (Ecke, Alternativen, gewöhnliche Platzierung, Long-Press bewaffnet) mit erweitertem D-102-Pin und auf ABC/LETTERS umgestellten Zeile-5-Pins, PanelNavigationTest (zweiteiliger Zyklus, außerhalb-Zyklus-Wisch, Long-Press-Route umbenannt), KeyGestureTest (geschluckter Aufwisch doppelt gepinnt: NONE, nie die Settings-Reihe), KeyboardLayoutTest +2 D-633-Pins (linke Ecke, entkoppelte Liste mit Komma-Schwanz, Popup bewaffnet, keine Dual-Corner-Straddle). Volle Suite grün je Variante (2.157, 0 Fehler; +2 gegenüber dem 1.4.31-Stand). Abschluss-Bump als eigener Commit nach der grünen Suite, vor dem Device-Glance-Build (rules/version-bump.md); Geräteläufe: Plan §6 (URL-Feld → ? über die neue linke Ecke; Sonderzeichenseite → ! zeigt ? rechts; Zahlenfeld auto-öffnet die Math-Seite; Wisch nur noch Buchstaben ↔ Sonderzeichen; ABC-Rückweg aus der Math-Seite); Push fährt der Nutzer selbst.
  Gerätezyklus und Nachbesserung (2026-12-08, 1.4.32/668): "Fast perfekt" - mit einer Korrektur vor dem Abschluss: das `!` selbst fliegt aus seinem Alt-Popup ("Das braucht man da nicht. Und es kostet Zeit, wenn man an das Fragezeichen ran will."). Die Taste nimmt die Single-Direct-Commit-Hint-Form ihrer Nachbarn (`/`→`\`, `-`→`_`): das `?` bleibt die rechte Ecke, ein Long-Press committet es direkt - kein Popup, kein Auswahl-Weg. Korrektur-Commit f69dfb9c (D-634-Pin auf die leere-Alternativen-Single-Hint-Form umgestellt); Suite grün je Variante (2.157, 0 Fehler, Zählstand unverändert); Plan §3 trägt die Überhol-Notiz. Das Thema bleibt offen bis zur Bestätigung des Nachfolge-Builds (inkl. der gemergten PRs).
  Abschluss (2026-12-08, 1.4.33/669, §632): "Alles perfekt. Bitte schließe den Punkt ab." - der Nachfolge-Build trägt die D-634-Korrektur, den Merge der GitHub-PRs #23 (Settings-Hierarchie: Root-Seite mit Unterseiten) und #32 (Settings-Suche: BM25F, Stichwörter in allen Locales) samt Test-Worker-Heap-Bump (der erste Merge-Stand lief in einen Suite-OOM, 85004d71) und den Follow-up-Bump 1.4.32 -> 1.4.33 (668 -> 669); Suite grün je Variante (2.196, 0 Fehler). Alle Checks der Plan-§6-Liste auf dem Gerät bestätigt. Plan `question-mark-and-page-navigation.md` nach done/ verschoben (ABGESCHLOSSEN-Header), History §632 + Bestätigungs-Absatz. Thema geschlossen.


- **D-636 [Alt-Hinweise versteckbar (Ecksymbole): Draw-Gate über beide Ecken (rechte/linke Hint-Glyphen, ±-Zeichenwechsel-Glyph, D-98-Mehralternativen-Dreieck), Default AN, Popup-/Long-Press-/D-614-/Wisch-Funktion unberührt] - RESOLVED, device-confirmed (2026-12-08, §633 + Gerätezyklen auf 1.4.34/670 "Das hat perfekt funktioniert. Nur die Beschriftung... wird abgeschnitten." mit dem Titel-Kürzungs-Follow-up und auf dem Nachfolge-Build "Perfekt. Bitte abschließen."; MERGE-FIRST über den Nutzer-PR 25, GitHub-markiert als gemergt mit unserem Merge-Commit e76d90c2).**
  Nutzer-Anfrage (2026-12-07, Reihenfolge-Chip 5 des Elf-Task-Batch, Plan `alt-hints-visibility.md`): "Es soll ein neues Setting geben, um die eingeblendeten Alt-Belegungen (rechtes und linkes Ecksymbol) zu verstecken. Selbstverständlich ist die Funktion davon unbeeinflusst. Default: anzeigen."
  MERGE-FIRST-Sonderlage: der Nutzer hatte das Setting eigenständig als offenen GitHub-PR 25 umgesetzt (3 Commits auf Basis 2a003c92/D-632-Stand, vor D-633/634/635 und vor den Settings-PRs #23/#32). Rezension vor dem Merge - Substanz korrekt: beide Ecken hinter einem Gate (neues Policy-Objekt `KeyCornerHints.visible`, der SYMBOL-Suppress als `keyCode != SYMBOL` in die Policy eingezogen), Default AN an allen vier Stellen, rein Anzeige-Gate (hint/leftHint/alternatives unberührt, D-614/Popups/Long-Press/Wisch unberührt), Key in EXPORT_SETTINGS_KEY_ORDER, Strings in allen 32 Locale-Ordnern, Test-Quartett (Policy-Unit, Robolectric-Draw-Pin über Buchstaben + beide Symbolseiten, Mapper-Passthrough, Store-Load). Merge in den weitergelaufenen main (e76d90c2, Rezensionsvermerk im Merge-Commit): der Auto-Merge von AdaptKeyboardView.kt traf die richtige Semantik (PR-Gate ersetzt suppressHint, main-D-633-Dreiecksregel samt Kommentar überlebt im Gate-Block); einziger echter Konflikt modify/delete an der seit PR #23 gelöschten flachen settings_preferences.xml (gelöst: Unterseiten-Split bleibt). Volle Suite grün auf dem Merge-Stand (2.204 je Variante, 0 Fehler; +8 gegenüber dem Vormerge-Stand 2.196).
  Lücken-Schließung (42e6695c): Key auf Schema-Namen `d636_alt_hints_visible` umbenannt (PR-Name `show_key_hints` verletzt das dNNN_<snake>-Schema; keine Migration nötig - kein Release-/Bump-Stand enthielt den PR, die Gerätezyklen 1.4.32/668 und 1.4.33/669 kamen aus dem main, Worst Case Sideload = einmaliger Reset auf AN), Kotlin-Familie nachgezogen (view/config/policy `showAltHints` gemäß Plan §2.1, Strings `d636_alt_hints_title/summary` nach dem dNNN_-Muster; PR-Wortlaut und alle 31 Übersetzungen unverändert übernommen, nur die Ressourcen-Namen umbenannt), Schalter in `settings_layout.xml` direkt hinter dem D-555-Emoji-Schalter (PR-eigene Relative-Position, jetzt auf der Layout-Unterseite), Settings-Suche-Stichwort-Zeilen (EN + DE) ergänzt (#32 indiziert Screen-XMLs automatisch, der Schalter ist ohne Registrierung auffindbar), Tests auf die neuen Namen umgestellt. Die erste Vollsuite auf dem Lücken-Stand fing den veralteten `SettingsHierarchyRoboTest`-Pin (#23): der Test pinnt die EXAKTE Key-Menge aller Unterseiten samt Defaults - der neue Schalter tritt seinen Fixtures bei (formerKeys + formerDefaults, Screen-Order hinter dem D-555-Schlüssel, KDoc auf die Post-Split-Fortschreibung erweitert; die D-619-Lektion: Wachstum wandert im selben Commit mit den Pins).
  Abweichungen zum Plan, dokumentiert und GEHALTEN (beides eigene PR-Entscheidungen, nicht falsch; Begründung im Plan-§5-Addendum): das D-98-Dreieck wird bei AUS mit versteckt (Plan-Empfehlung war sichtbar lassen als Funktionsindikator; der Draw-Test pinnt die PR-Form - bei AUS gar keine Ecke inkl. "◢"; Rückweg bei Gerätebemängelung = eine Policy-Zeile), und der DE-Wortlaut folgt dem PR statt dem Plan-Beispiel (gleicher Inhalt: Titel, Versteck-Wirkung, Funktion bleibt).
  Tests: KeyCornerHintsTest +3 (AN zeichnet auf ordentlichen Tasten, AUS keine Ecke auf irgendeiner, SYMBOL nie), KeyCornerHintsDrawRoboTest +3 (Draw-Pin: Default zeichnet inkl. "◢" und "±" über alle drei Flächen, AUS gar keine Ecke, Long-Press-Daten unverändert), SettingsMapperTest +1 (Passthrough + Default), SettingsStoreRoboTest +1 (Default ohne Key, expliziter Wert gewinnt), SettingsHierarchyRoboTest-Fixtures +1 Key. Volle Suite grün je Variante (2.204, 0 Fehler). Abschluss-Bump als eigener Commit nach der grünen Suite, vor dem Device-Glance-Build (rules/version-bump.md); Geräteläufe: Plan §6 (AUS → keine Ecksymbole, Popups/Long-Press/Hysterese/Wisch unverändert; AN → wie heute; Backup exportiert/importiert den Schalter); Push fährt der Nutzer selbst.


  Gerätezyklus (2026-12-08, 1.4.34/670): "Das hat perfekt funktioniert. Nur die Beschriftung (zumindest die Deutsche) ist noch zu lang und wird abgeschnitten. Bitte kürzen." - die Funktion selbst bestätigt, ein kosmetischer Fund nach dem D-618-Muster: alle 32 Locale-Titel des Schalters auf den nackten Feature-Namen gekürzt (DE "Langdruck-Zeichen" mit dem Nutzer-Wortlaut-Kern, EN "Long-press symbols", jede Sprache behält ihre eigene Substantiv-Phrase, Verb- und Orts-Phrase gefallen; Summaries bleiben ausführlich als die Erklär-Ebene). String-Text only (d53e5a36, UiLocaleConsistencyTest + Suchindex grün), kein extra Bump - Sektions-Commit der offenen Runde per rules/version-bump.md, das neu gebaute Device-Glance-APK liest weiter 1.4.34/670 (D-618-Präzedenz). Das Thema bleibt offen bis zur Bestätigung des Nachfolge-Builds.
  Abschluss (2026-12-08, 1.4.34/670 mit den gekürzten Titeln, §633): "Perfekt. Bitte abschließen." - der Nachfolge-Build (gleiche Version, neuer sha256 3e9358e1…) trägt die 32-Locale-Titel-Kürzung (d53e5a36); damit sind alle Checks der Plan-§6-Liste auf dem Gerät bestätigt (AUS → keine Ecksymbole, Popups/Long-Press/Hysterese/Wisch unverändert; AN → wie heute; Backup exportiert/importiert den Schalter). Der Push von main (zur Nutzer-Anfrage "PR als gemergt markieren und schließen") ließ GitHub den Nutzer-PR 25 automatisch als gemergt markieren (merge_commit = unser Merge-Commit e76d90c2, die gemeldeten Konflikte gegenstandslos). Plan `alt-hints-visibility.md` nach done/ verschoben (ABGESCHLOSSEN-Header, ein-Datei-git-mv), History §633 + Bestätigungs-Absatz. Thema geschlossen.


- **Externe-PR-Merge-Runden (GitHub PRs 24/27/31/34 und 26/36 von nielstron) - RESOLVED, device-confirmed (2026-12-08, §634; der Nutzer bestätigt beide Runden: "Den Rest bestätige ich hiermit als 'funktioniert'. Schließe alles diesbezüglich ab."; MERGE-FIRST wie beim Nutzer-PR 25, GitHub markiert alle sechs PRs als gemergt mit unseren Merge-Commits).**
  Runde 1 (1.4.35/671; Merge-Commits b3f6adb3/9255dd60/6157223b/359858fa, je Review-Verdict im Merge-Commit): PR 24 (D-515-Nachfolge: die Apostroph-Taste wird dreistufig - nie / nur englische Layouts / alle Layouts - nach dem D-507-Migrationsmuster für die Legacy-Boolean, Key auf Schema-Namen d515_apostrophe_key_mode, ListPreference auf der Layout-Unterseite), PR 27 (Kontakte-Namen als in-memory bekannte Wörter hinter einem Opt-in-Schalter mit dem D-191-Berechtigungsflow - nie persistiert, nie gelernt als Wort oder als n-gram-Kontext, Blacklist filtert weiter, Key d191_contact_names_enabled, Dictionary-Unterseite), PR 31 (Enable/Switch-to-AdaptKey-Zeile oben auf der Settings-Root - reine System-Abfragen, nie persistiert, nie in Backup/Pins, Re-Check bei Resume und Window-Focus), PR 34 (Backspace-Wiederholgeschwindigkeit 50-300 % in sechs Stufen über jeden Tick-Delay mit 15-ms-Floor, 100 % = bit-identisch zum heutigen Timing, Key d508_backspace_repeat_speed_percent, Keys-Unterseite). Alle vier auf die Unterbildschirme portiert + Stichwortzeilen (EN/DE) + gewachsene Pins; Suite 2.265 je Variante grün.
  Runde 2 (1.4.36/672; Merge-Commits f5aafeb2/fb2d0efa): PR 26 als neues D-644 (Keyboard-Skins: Classic + Gboard-Stil system/light/dark, ein Skin über Tastatur/Vorschlagsleiste/Extra-Zeile/Emoji-Panel, Key d644_keyboard_skin, Themenlisten-Zeile gebucht) mit der Merge-Anpassung (der Skin-Seitenwechsel-Stil lässt das im D-635 entfernte KeyCode.NUMERIC fallen) und PR 36 (Dictionary-Reload-Race-Fix: dictionaryLoadLock serialisiert die je Prefs-Schrieb getriggerten loadStores - zwei überlappende Loads derselben frischen Pack-Datenbank krasheden mit "table already exists"/SQLITE_BUSY). Suite grün je Variante.
  Gerätezyklus und Abschluss (1.4.37/673): zwei Funds auf 1.4.36/672. (1) D-515-followup: "Die Apostrophtaste verschwindet bei 'nur englisch' bei allen Layouts." Befund: der D-400-Layout-Pin hält ein deutsches Gerät auf QWERTZ für JEDE Sprache (nur ein expliziter D-615-Switch nimmt Englisch nach QWERTY), die PR-24-Prüfung (layoutKind == LATIN_QWERTY) versteckte die Taste also praktisch überall. Fix: ENGLISH_ONLY keyed auf der Tipp-Sprache UND der Geometrie - Englisch tippen zeigt die Taste auf jedem Arrangement, das QWERTY-Arrangement für jede Sprache (die D-515-Invariante bleibt), Nie/Alle unverändert; die View rebuilt nur beim tatsächlichen Sichtbarkeits-Flip, gewöhnliche Sprach-Promotions rebuilden nie; Tests +2 (JVM-Tabelle + Robo-Gerätefluss). (2) D-644-Rename: "Klassisch" → "Original AdaptKey" in allen 32 Locales (Nutzer: "'Klassisch' klingt so minderwertig und veraltet"), gespeicherter Wert zunächst noch "classic" (siehe das Nachfassen), Summary-Klauseln je Sprache umgeschrieben (scratchpad/d644_rename_classic.py). Der Rest beider Runden vom Nutzer als "funktioniert" bestätigt und damit abgeschlossen. Abschluss-Bump 1.4.36 -> 1.4.37 (672 -> 673), Device-Glance-APK sha256 055c2317…, aapt2-verified, Cert-Match; Suite grün je Variante; History §634. Push fährt der Nutzer selbst.
  Nachfassen (2026-12-10, zwei Calls über die Nutzungslimit-Sperre hinweg bestätigt und eingebaut; der Nutzer bestätigt den Apostroph-Fix: "Der Apostroph ist hiermit auch bestätigt. Funktioniert. Bitte abschließen." - die Runde ist damit komplett device-confirmed): (a) der Stored Value brutal mit umbenannt - "classic" → "original", Enum-Mitglied ORIGINAL und Ressourcen-Namen d644_keyboard_skin_original ebenfalls, KEIN Migrationspfad, weil kein Release-/Bump-Stand das Skin-Feature je getragen hat (fromKey fällt für Alt-Werte wie "classic" oder "gboard_dark" auf den Default zurück - gepinnt). (b) Die erzwungenen Gboard-Varianten light/dark ENTFERNT: es bleibt der systemfolgende Gboard-Stil mit Stored Value "gboard" und schlichter Beschriftung "Gboard-Stil"/"Gboard style" (Nutzer: "Jemand, der ein helles System hat, will sicher keine dunkle Tastatur und umgekehrt."); die Listen-Einträge shrinken auf zwei, die fromKey-Fallbacks für Alt-Werte sind gepinnt. (c) Der D-636-Langdruck-Zeichen-Schalter wandert auf Position 3 der Layout-Unterseite, direkt unter die Nummernreihe (Nutzer-Anordnung). Kein Bump und kein APK per Nutzer-Vorgabe - die Änderungen fahren mit dem nächsten regulären Build; Suite grün je Variante; History §634-Addendum. Push fährt der Nutzer selbst.
  Abschluss (2026-12-10, Nutzer: "Sehr gut. Das hat alles geklappt. Bitte abschließen."): die Nachfolge-Änderungen (Stored Value "original", nur der systemfolgende Gboard-Stil, der D-636-Schalter auf Position 3) sind damit vom Gerät bestätigt - der Nutzer baut und installiert selbst, diese Session trug keinen Bump und kein APK (Vorgabe). D-644 ist damit vollständig abgeschlossen; die vier Perf-PRs (28/29/30/33) bleiben bewusst offen für die eigene Review-Runde (Übergabe: scratchpad/perf_pr_review_handoff.md).


- **Perf-PR-Review-Runde (GitHub PRs 28/29/30/33 von nielstron) - RESOLVED, device-confirmed (2026-12-10, §635 + §636 + Gerätezyklus auf 1.4.39/675: die Prüfrunden-Checklisten A/B/C laufen grün, der Nutzer bestätigt die Runde komplett - "Sieht alles gut aus. Können wir abhaken."; damit auch PR 28s aus der Vor-Runde geschuldete Geräte-Bestätigung abgedeckt; Push per Nutzer-Anweisung).**
  PR 28 "Perf: cut dictionary queries on the typing path" (Merge-Commit c122351f): der SQLite-Store hält die Blacklist als in-memory Key-Set (beim Öffnen geladen, atomar getauscht) und ein LRU der gemergten bundled+learned Wortzeilen, invalidiert über je Datenbank-Datei geteilte Schreib-Zähler - Settings-Edits erreichen die Caches des residenten Service im selben Prozess (kein android:process im Manifest, geprüft); Korrekturen prüfen die Blacklist erst nach dem billigen Kostenfilter, ein bekanntes Token scannt nur das Nachbar-Tier (sauber: A-01 akzeptiert ohnehin nur Kosten <= ADJACENT_SUB_COST und der Scan wählt den Min-Kosten-Gewinner - beides jetzt vom neuen DictionaryQueryBudgetTest gepinnt); der frequencyOf-Fallback wird zu entryOf()?.frequency ?: 0 - die Äquivalenz gegen beide Stores UND durch den Contact-Name-Decorator geprüft (dort folgt aus entryOf == null zwingend frequencyOf == 0, kein Ranking-Shift); N-Gramm-Continuations werden je Kontext memoisiert mit Schreib-Generations-Invalidierung plus exakter Recency-Range (Schnittmenge der stableRange aller verwendeten Boosts, Grenzmathematik verifiziert und getestet); Diacritic-Folding und TokenRepair werden je (Sprache, Layout) einmal aufgelöst, der Schlüssel bei jedem installStores zurückgesetzt; die Vorschlagsleiste rendert beim 0-ms-Re-Sort einmal statt zweimal (Endbild identisch); tokenContextBefore wird je Schreibzugriff auf 80 Zeichen gekappt - der D-84-Reclaim speist nicht mehr den ganzen Dokumenttext vor dem Cursor in Klassifikator und Tier-3. EIN beabsichtigter Verhaltenswechsel: Diagnose-Zeilen nur noch im Debuggable-Build oder bei eingeschalteter Aufzeichnung - ein Release-Build bleibt ohne den Toggle in logcat still (Ringpuffer-Teilen und Passwort-Feld-Ausschluss unverändert; künftige Gerätediagnose starten mit dem Toggle oder einem Debug-Build). Alle drei Merge-Konflikte lagen an der Kontakt-Namen-Naht (der PR verzweigte vor PR 27) und wurden zugunsten der Namens-Erkennung aufgelöst: installStores trägt contactNameStores UND diacriticFoldings, die TokenRepair-Wiederverwendung baut über contactNameStores - eine PR-seitige Auflösung hätte PR 27 still regrediert (Kontakt-Namen wären für TokenRepair's Split-Gate nicht mehr "erkannt"). Gezielter Lauf auf dem PR-Zweig grün (Dictionary + Suggestion + Language: 71 Suiten, 1.081 Tests, 0 Fehler, Ranking-/Evaluierungstests unverändert), volle Suite grün je Variante auf dem mergierten Stand (2.294 je Variante, 0 Fehler). Abschluss-Bump 1.4.37 -> 1.4.38 (673 -> 674), Device-Glance-APK sha256 e6d42250…, aapt2-verified, Cert-Match. Die Emulator-Messzahlen (handleKey p50 32→21 ms, p95 198→55 ms, bestCorrection p50 148→27 ms, finaler Text identisch) sind plausibel von den Mechanismen, bleiben aber Autorenangabe - die Geräte-Runde schuldet die Bestätigung. PRs 29/30/33 bleiben offen für den Rest der Runde. Push per Nutzer-Anweisung ("commit + push") - GitHub markiert PR 28 automatisch als gemergt mit unserem Merge-Commit.
  PR 29 "Perf: fewer blocking editor reads" (Merge-Commit c6cb8bdb): der ExpectedCaretLedger hält die Carets eigener Edits in Ausgabe-Ordnung - ein Echo, das auf dem ältesten offenen Eintrag eines Editors passt, der nie ein eigenes Echo übersprungen hat, ist per Konstruktion ein veraltetes Echo und braucht keine Boden-Wahrheit-Lesung; der Settled-No-Op-Zustand (letztes Echo bestätigt den letzten Edit, nichts geschrieben seit - auf den Mutations-Serial des Zähler-Wrappers geküpft) lässt den Post-Commit-Reclaim und reclaimPossible ihre Lesungen genau dann auslassen, wenn der alte Read bewusst leer geblieben wäre; readEditorSnapshot antwortet auf API 31+ mit einem begrenzten getSurroundingText-Fenster (Ein-Binder-Call; die Delegation des Framework-Wrappers gegen android-35s javap verifiziert) und fällt zur atomaren Gesamtdokument-Extraktion zurück, wann immer ein absoluter Offset gebraucht, aber unbekannt ist (je Verbindung gemerkt); reclaimSurroundingWord liest ein 256/64-Fenster und liest nur am Fensterrand komplett neu (konservativ beidseitig, testgepinnt); reclaimPossible antwortet aus dem Ein-Zeichen-Fenster, gecacht je (Echo-, Schreib-Serial); isEditingMidWord entscheidet aus dem Token selbst; der D-492-Re-Mark-Read schrumpft auf das Token-Fenster; D-347s Atomität hält überall, und tokenContextBefore bleibt inhaltlich identisch (die 256 Vor-Zeichen des Fensters speisen PR 28s 80er-Cap - dieselben 80 wie beim Volltext). Unter API 31 byte-identisch zu Main (minSdk 26, S-Gate). Akzeptierte schmale Ecken, im Merge-Commit dokumentiert: ein Nutzerauswahl-Event exakt auf einem noch nicht geechoeten eigenen Caret innerhalb des Echo-Verzugs wird ohne Lesung als veraltet klassifiziert (der Vor-PR trug das Spiegelbild-Rennen - die nachverfolgte D-139-Jitter-Schleife); das begrenzte Re-Mark-Fenster kann in der Veraltet-Echo-Ecke einen außerhalb liegenden Caret an den Fensterrand klemmen und aus Unverifiable ein Caret-Ruck-ReMark machen (kein Textschaden, D-492s Duplikatschutz intakt); das 1-Zeichen-Chip-Fenster kann ein non-BMP-Surrogat-Paar halbieren (Chip aus, kosmetisch - der echte Reclaim heilt über die Kanten-Erkennung); echoSkipped bleibt je Verbindung klebrig und deaktiviert die Abkürzung konservativ. Die Wort-Editor-Read-Tally ist je finalizeAndCommit gehoben, damit die Zahlen über Recording-Toggle-An/Aus korrekt bleiben.
  PR 30 "Perf: smoother page/emoji switching" (Merge-Commit 5534616e): Gleichheits-Guards an jedem zeilenrelevanten View-Setter plus nestbares batchUpdate (applySettings und applyActiveLanguageToView in einem Rebuild), switchSurface baut einmal mit vorgerechneten Zeilen; das Emoji-Panel hält ein Raster je besuchtem Tab (Sichtbarkeitswechsel, träger Recent-Refill, Zellen am Platz neu gebunden - eine Zelle unter aktivem Finger wird getauscht, damit ein Tip nie ein ungesehenes Emoji committet); Vorschlags-Chips werden am Platz umgestaltet (Tag-basierte Clicks wirken exakt auf das Angezeigte; LOADING/FEATURE_TIP bleiben frisch gebaut); onDraw allokiert nichts; das IME-Fenster bleibt auf konstanter voller Höhe mit unten ausgerichteter Tastatur im transparenten Wrapper (STABLE_WINDOW_HEIGHT-Killschalter), onComputeInsets meldet die sichtbare Tastatur-Oberkante einmal je Extra-Zeilen-Öffnen/Schließen mit einer Touch-Region über aktuelle und finale Fläche, und vor dem ersten Layout gar keine Tastaturfläche; der Clipboard-peek liest einen Snapshot (generationsbewachte Hintergrund-Auffrischung) - Caret-Settles zahlen keine Clipboard-IPC mehr; Hints/Abkürzungen/Diacritic-Folding werden je Sprache hinter einer Generations-Prüfung gecacht, von jeder Pack-Änderung invalidiert, im Hintergrund vorgewärmt; der Prefs-Listener filtert Buchhaltungs-Keys (alle vier gegen load() als unsichtbar verifiziert) und bündelt Bursten. DIE Adaption: der PR verzweigte vor PR 26s D-644-Skins und färbte Chips aus den festen Farb-Ressourcen - bindChip färbt jetzt über die Skin-Palette (chipTextColor) wie jeder Chip, gepinnt von den Chip-Reuse- und Skin-View-Tests; unadaptiert hätte der Merge die gerätebestätigten Skin-Farben der Vorschlagsleiste stillschweigend kaputt gemacht. Weiter: das Emoji-Tab-Log.d hinter DiagnosticLog.active gated (Release-Stille), RebuildGuardRoboTest auf PR 24s umbenannte Apostrophe-API, D-633s Dreieck-Bedingung über die ältere PR-Form gehalten. Das konstante Fenster ist der Schwerpunkt der Geräterunde: Öffnen/Schließen, das Extra-Zeilen-Gefühl (die Host-App springt jetzt einmal auf die Endposition statt frameweise mitzuziehen - bewusst, Gboard-Stil), Onboarding-Vollbild, Extract-Felder, Navigationsleisten-Kontrast je Skin.
  PR 33 "Perf: async suggestion pipeline, precomputed commits, background writes" (Merge-Commit b187c51f): die heiße Kandidatensuche läuft je Tastenschlag auf einem Suggest-Executor unter einem Generations-Gate, veraltete Ergebnisse fallen weg und landen als Vorberechnung im gewöhnlichen Haupt-Thread-Pfad; die Commit-Entscheidung wird je Schlag über einen unveränderlichen PipelineSnapshot von Mains kontakt-namen-dekoriertem Live-Pipeline vorgerechnet, nutzbar nur bei passender Store-Write-Generation und unter 60 s Alter; finalizeAndCommit wartet auf den Dictionary-Writer (Schreiben-dann-Entscheiden bleibt), nimmt den Plan mit begrenzter Wartezeit, die nie auf ein Ungestartetes wartet, und fällt in die synchrone Kette zurück, wann immer der Plan nicht antwortet - Revert-, Case-Lock- und Underscore-Commits planen nie; Lern-Schreibungen laufen auf dem geordneten Ein-Thread-DictionaryWriter in non-exklusiven Transaktionen mit Pending-Key-Awaits an jeder Read-after-Write-Stelle, der Tier-3-Family-Apply als Hintergrund-Schreibung, auf die Commits nie warten; Hintergrund-Suchen warten auf die Writer-Barrier und sehen jede vor ihrem Schlag queuete Schreibung; der In-Memory-Bootstrap-Store bleibt ganz am Haupt-Thread; die Await-Richtung ist streng Hintergrund->Writer, also kein Deadlock. Die D-247/D-563-Chip-Tip-Ordnung bekommt eine explizite Ersatz-Garantie: solange die Leiste hinter dem Text hängt, werden Wort-Chip-Tips ignoriert statt auf Ungesehenes zu wirken. Kontakt-Namen-Garantien halten - die Naht-Resolves behalten Mains isContactOnlyName-Guards an learnHyphenCompound und reinforceFromTier3 und heben den learningContext-Filter vor Verlassen des Haupt-Threads. Der eine Defekt der Runde lebt im PR-eigenen Test: LatestTaskSlotTests letzte Assertion rennte dem Executor gegen take()s dokumentierten Nie-Auf-Ungestartetes-Warten-Vertrag (1 von 3 Läufen rot auf belastetem Host); sie wartet jetzt zuerst aufs Task - Produktcode unberührt.
  Runden-Abschluss: Gesamtprobe der drei Merges in einem Wegwerf-Worktree vor dem Anfassen von Main (644 Tests/36 Suiten grün), dann je Merge eigene gezielte Suiten; volle Suite grün auf dem gebumpten Stand (beide Varianten, 2.382 je Variante, 0 Fehler; +88 je Variante gegenüber den 2.294 vor der Runde). Abschluss-Bump 1.4.38 -> 1.4.39 (674 -> 675), Device-Glance-APK sha256 da6a30b3…, aapt2-verifiziert (675 / 1.4.39), Cert-Match. Die Geräterunde schuldet die in den Merge-Commits genannten Bestätigungen; PRs 29/30/33 stehen auf GitHub offen, Push per Nutzer-Anweisung - GitHub markiert sie mit unseren Merge-Commits automatisch als gemergt.
  Gerätezyklus (2026-12-10, 1.4.39/675, §636; Checklisten scratchpad/perf_round_device_checklist.md, Blöcke A/B/C): "Sieht alles gut aus. Können wir abhaken." - A (PR 29): Reclaim bei schnellem Tippen und Mid-Word, A-07-Undo, schnelle Cursor-Griff-Züge ohne Jitter, Tippen auf die eigene Cursor-Position (die akzeptierte Rennkante des Ledger) ruhig; B (PR 30): Fensterwechsel in mehreren Apps ohne Flackern und ohne Leerraum, die Extra-Zeile mit dem einmaligen Host-Sprung auf die Endposition als passend empfunden (der bewusste Stable-Window-Trade-off), Seitenwechsel und Emoji-Panel inkl. Schnell-Tipp-Winkelchen ohne falsches Emoji, der Skin-Durchgang mit korrekten Chip-Farben je Skin und passendem Navigationsleisten-Kontrast, Clipboard-Chips; C (PR 33): Autokorrektur-Präzision über schnelle Absätze, A-07, Kontakt-Namen nie gelernt, das Trogata-Team-Komposit, die Blacklist-Eskalation, das Chip-Tap-Gefühl während der Aufholfrist akzeptiert, Backspace-Halt und D-631-Wisch unverändert. Der Zyklus deckt damit auch PR 28s aus §635 geschuldete Geräte-Bestätigung (sein Wörterbuch-/Korrektur-Pfad fährt in 1.4.39 mit). Runde geschlossen; Push per Nutzer-Anweisung - GitHub markiert PRs 29/30/33 mit unseren Merge-Commits (c6cb8bdb, 5534616e, b187c51f) automatisch als gemergt.


- **D-637 [Long-Press-Verzögerung nach unten erweitern (Konfliktcheck Wisch): Untergrenze 150 -> 80 ms, Slider-Schritte 10 ms unverändert, Clamp folgt der Konstante, Kalibrier-Profile unverändert] - RESOLVED, device-confirmed (2026-12-10, Gerätezyklus auf 1.4.40/676: "Passt alles. Bitte abschließen." - Slider-Untergrenze 80 sichtbar, schnelles Tippen mit Wisch weiter ohne Versehen-Popups, Umlaut-Popups spürbar früher, Punkt/Komma-Halte-Popups konsistent): Reihenfolge-Chip 6 des Elf-Task-Batch, Plan `long-press-delay-floor.md` nach done/ verschoben (ABGESCHLOSSEN-Header).**
  Analyse-Kern zuerst (Plan §1a, Re-Lokalisierung vor dem Anfassen — die §1-Anker vom 2026-12-07 waren durch die Perf-PRs, D-631 und die D-632-Gerätekorrektur verschoben): der Movement-Cancel des anstehenden Long-Press-Timers existiert im heutigen Code — der Cancel ist NICHT der erste Fix. Der ACTION_MOVE-Zweig (AdaptKeyboardView.kt:2059-2116) bewertet den Arm je Event über fünf Regel-Klassen mit je eigener Distanz: Glide-Claim (D-516/G-09, :2006; Claim frühestens 120 ms, aber der echte Anlauf verlässt die Ursprungstaste in ~20-40 ms und trifft Klasse 4 zuerst), D-632-Sofort-Popup auf Punkt/Komma ab der D-631-44-dp-Klasse × D-508-Feld-Prozent ohne Tasten-Verlassen-Bedingung (:2069-2076), Space auf Bewegung allein jenseits des System-Slops (D-508, :2100-2101, nur der D-401-Arm), Glide-AN-Buchstabentasten schon beim Verlassen der Tasten-Grenzen (:2102-2108), alle übrigen Tasten nach der exakten D-380-Regel außerhalb der Taste UND der Geste eigener Required-Distance (:2109-2112, die reine SwipeThreshold-Klasse). Konsequenz: der Schutz des Wischs ist die Toleranz-Kette (Slop → Tasten-Grenzen → 44-dp-Klasse), nicht das Delay — ein echter Wisch-Anlauf überschreitet 44 dp in ~22-63 ms und cancelt vor jedem plausiblen Delay ≥ 80 ms, die Grenze liegt bei ~550 dp/s; ein trotz Bewegung feuernder Timer öffnet das Popup und verschlingt den Stroke (Release committet die erreichte Zelle) — der dokumentierte akzeptierte Trade-off. Urteil: keine echte Konkurrenz → §2.2 wie beschlossen, kein X-01-Log-Beweis nötig.
  Querkontext D-632 (Aufgabe 3 des Chips): die Punkt/Komma-Halte-Popups teilen dieselbe Konstante — die D-632-Gerätekorrektur (2026-12-08) restaurierte die D-380-Smear-Hold-Protection mit Timeout ab ACTION_DOWN (:2086-2099), der Sofort-Pfad ist delay-unabhängig — die gesenkte Untergrenze wirkt auf sie identisch wie auf die Buchstaben-Popups: ein konsistentes Verhalten aus einer Quelle, nichts separates.
  Umsetzung: SettingsMapper.MIN_LONGPRESS_DELAY_MS 150 -> 80 (:150, Clamp :403 folgt der Konstante), SeekBarPreference app:min 150 -> 80 in der Key-behaviour-Unterseite res/xml/settings_keys.xml (Schritt 10, Default 320, Max 600 unverändert — der Plan-§2.2-Pfad settings_preferences.xml war durch den Settings-Split PR #23 überholt, §2 korrigiert), d32_summary mit Bereichsangabe "(80-600 ms, D-32)" nach dem c02-(0-600 ms)-Muster in allen 32 Locale-Ordnern (scratchpad/d637_strings.py, byte-erhaltend, je genau eine Zeile, CRLF-Zahlen unverändert). Kalibrier-Profile 320/500/220 unverändert im neuen Band (CalibrationProfileTest-Pin läuft).
  Tests: SettingsMapperTest +1 (Default 320, Clamp 10->80 / 900->600, neuer Floor 80 durchgereicht, alter gespeicherter 150-Wert lädt unverändert); gezielte Suiten grün (Mapper, CalibrationProfile, SettingsHierarchy, SettingsStore, UiLocaleConsistency), Vollsuite je Variante grün (2.383, 0 Fehler, +1 gegen den Vorrundenstand 2.382). Abschluss-Bump 1.4.39 -> 1.4.40 (675 -> 676) als eigener Commit nach der grünen Suite, vor dem Device-Glance-Build (rules/version-bump.md); Plan-Header IMPLEMENTIERT mit Geräte-Abnahme ausstehend, der Plan bleibt in doc/plan/ bis zur Nutzer-Bestätigung (dann git mv nach done/ mit ABGESCHLOSSEN-Header). Geräteläufe: Slider-Untergrenze 80 sichtbar; schnelles Tippen mit Wisch löst weiterhin keine Versehen-Popups aus; Umlaut-Popups kommen spürbar früher; Punkt/Komma-Halte-Popups konsistent früher. Push führt der Nutzer selbst.
  Abschluss (2026-12-10, 1.4.40/676): "Passt alles. Bitte abschließen." - alle vier Geräteläufe bestätigt (Slider-Untergrenze 80 sichtbar inkl. Bereichsangabe in der Summary; schnelles Tippen mit Wisch löst weiterhin keine Versehen-Popups aus - die Toleranz-Kette schützt genau wie in §1a gepinnt; Umlaut-Popups kommen spürbar früher; Punkt/Komma-Halte-Popups verhalten sich konsistent wie die Umlaut-Popups - eine Konstante, ein Verhalten). Plan `long-press-delay-floor.md` nach done/ verschoben (ABGESCHLOSSEN-Header), History §637 + Bestätigungs-Absatz. Thema geschlossen.


- **D-638 [Space-Weight-Setting-Schicksal: Zweck entschlüsselt (Gewichtsverhältnis Space ↔ Komma/Punkt, L-02), Setting End-to-End entfernt, Space-Gewicht als Konstante 3.2 (heutiges Standard-Gefühl), E-Mail fest 1.8, URL-Reihe folgt der Konstante] - RESOLVED, device-confirmed (2026-12-10, Gerätezyklus auf 1.4.41/677: "Funktioniert wunderbar. Bitte abschließen." - Unterreihe wie das alte Default, Settings ohne die Zeile, alter Backup-Import ohne Fehler): Reihenfolge-Chip 7 des Elf-Task-Batch, Plan `space-width-setting.md` nach done/ verschoben (ABGESCHLOSSEN-Header).**
  Nutzer-Anfrage (2026-12-07): "Es gibt ein Setting für die Breite der Space-Taste. Wofür ist das? Die Space-Taste sollte einfach immer den Rest-Platz einnehmen, der sich aus der Gesamtbreite minus die eingestellten Buttons links und rechts davon ergibt. Können wir das Setting entfernen? Oder hat es einen Zweck, den ich gerade nicht auf dem Schirm habe?" - Befund (die "Wofür?"-Frage ist damit im Buch beantwortet): der Slider steuerte nie die Space-Breite in Isolation, sondern das Gewichtsverhältnis Space ↔ Komma/Punkt in der Unterreihe (Komma/Punkt je 1.4, L-02): kleinerer Space-Wert = größere Komma-/Punkt-Trefferziele. Das beschriebene "Rest-Platz"-Verhalten ist genau der festgezurrte Zustand - bei konfigurierten Nachbarn ist der Space-Anteil das Rest-Verhältnis, und die Default-Konfiguration (3.2) drückt die Absicht bereits aus. Der E-Mail-Space bleibt fest 1.8 (finanziert die Strichtaste, D-158), die URL-Reihe liest denselben Wert wie die gewöhnliche Reihe (D-222), beides unberührt.
  Re-Lokalisierung vor dem Anfassen (1.4.40/676): der Slider lebt im Settings-Split in res/xml/settings_layout.xml:87-95 (das flache settings_preferences.xml des Plans existiert nicht mehr), die Strings heißen heute c01_space_title/summary (nicht ..._weight_title/summary) in allen 32 Locales, dazu die zwei Such-Keywords-Einträge (values + values-de), die der Plan nicht kannte (der SettingsSearchIndexRoboTest-Pin verlangt jeden Keyword-Key indiziert - sie mussten mit der Zeile raus). Store Key/DEF/Read in SettingsStore.kt:40/:167/:290 (WEIGHT_SCALE bleibt für Komma/Punkt/Backspace/Shift), Export-Order :663, Clamp SettingsMapper.kt:197-201/:225, Service-Verkabelung AdaptKeyService.kt:1900, layoutKeys AdaptKeyboardView.kt:1463; Verbrauch auch die Symbol-Seiten-Unterreihe (SymbolLayout.kt:276) neben lettersBottomRow/urlBottomRow. PR-30-Verträglichkeit gepinnt: der proportions-Setter der View (:475-482) trägt den Gleichheits-Guard und bleibt unter der Festzurrung korrekt - ohne Space-Feld können zwei Loads sich gar nicht mehr um einen Space-Wert unterscheiden, jede echte Änderung bleibt ungleich und rebuilt wie heute.
  Nutzer-Call (Plan §0, in der Session gestellt, vor dem Bauen beantwortet): Festzurren auf 3.2 (Plans-Empfehlung, heutiges Standard-Gefühl) - übernommen; Komma/Punkt bleiben je 1.4.
  Umsetzung, vier Code-Commits: (1) UI - Slider-Zeile aus settings_layout.xml, Strings aus allen 32 strings.xml (byte-erhaltend, je genau zwei Zeilen, CRLF-Zahlen verifiziert), beide Keyword-Einträge raus, SettingsHierarchyRoboTest-Fixtures um den Key geschmälert; (2) Store/Mapper - KEY_SPACE_WEIGHT/DEF_SPACE_WEIGHT/Read-Zeile/EXPORT_SETTINGS_KEY_ORDER-Eintrag weg (WEIGHT_SCALE bleibt, Kommentar nennt die D-638-Festzurrung), RawSettings.spaceWeight und MIN/MAX_SPACE_WEIGHT weg, toKeyProportions-KDoc nennt die drei konfigurierbaren Gewichte plus D-16s Shift-Zuschlag; (3) KeyProportions - Konstruktor-Feld und >0-Require weg, Companion-Konstante SPACE_WEIGHT = 3.2f mit voller Begründungs-KDoc, die drei Aufrufstellen (lettersBottomRow, urlBottomRow, SymbolLayouts Catch-all-Zeile 5) lesen die Konstante, die sechs "custom proportions flow into ..."-Sonden auf konfigurierbare Gewichte umgezogen und je mit dem Space-Pin versehen, KeyProportionsTest: L-02-Pin auf die Konstante, der Non-Positive-Reject ersetzt durch den Wert-Pin 3.2; (4) Backup-Fallthrough-Pin - alter Backup-Import mit c01_space_weight lädt fehlerfrei, die Ganzzahl landet wörtlich in den Prefs (dokumentierter Unknown-Key-Fallthrough; exportableSettings' "jeder andere Key"-Fallback schleift sie im Export weiter - bewusst wirkungslos, KEIN Migrations-Konstrukt und KEIN D-556-Scrub, der Wert ist nicht schädlich, nur unbelesen), SettingsStore.load löst weiter KeyProportions.DEFAULT auf.
  Tests: SettingsMapperTest (Clamp-Test ohne Space-Sonde), KeyProportionsTest (netto 0: Wert-Pin ersetzt den Reject-Test), sechs Layout-Tests + KeyboardLayoutTest aktualisiert, BackupExporterImporterRoboTest +1. Vollsuite je Variante grün (2.384, 0 Fehler, +1 gegen den Vorrundenstand 2.383). Abschluss-Bump 1.4.40 -> 1.4.41 (676 -> 677) als eigener Commit nach der grünen Suite, vor dem Device-Glance-Build (rules/version-bump.md); Plan-Header IMPLEMENTIERT mit Geräte-Abnahme ausstehend, der Plan bleibt in doc/plan/ bis zur Nutzer-Bestätigung (dann git mv nach done/ mit ABGESCHLOSSEN-Header). Geräteläufe: Unterreihe mit dem Default-Gefühl (Space 3.2 vs. Komma/Punkt je 1.4); Layout-Unterseite ohne die Zeile (die Einstellungs-Suche findet nichts mehr dazu); alter Backup-Import ohne Fehler. Push fährt der Nutzer selbst.
  Abschluss (2026-12-10, 1.4.41/677): "Funktioniert wunderbar. Bitte abschließen." - alle vier Geräteläufe bestätigt (Unterreihe mit dem Default-Gefühl Space 3.2 vs. Komma/Punkt je 1.4; E-Mail fest 1.8 und URL-Reihe unverändert; Layout-Unterseite ohne die Zeile, die Suche findet nichts mehr dazu; alter Backup-Import ohne Fehler - der Stray-Wert bleibt wirkungslos, das 3.2-Gefühl intakt). Ein erster Glance-Build war aus der falschen Variante gelaufen (debug-signiert, Nutzers Hinweis "Das Jar liegt sonst immer unter app\build\outputs\apk\release\AdaptKey.apk") und wurde noch am selben Tag durch den richtigen Release-Glance-Build ersetzt (`:app:assembleRelease`, sha256 daffee0b…, aapt2-verifiziert 677/1.4.41, Cert-Match gegen die älteren Glance-Archive) - die Geräterunde lief auf dem Release-Build. Plan `space-width-setting.md` nach done/ verschoben (ABGESCHLOSSEN-Header), History §638 + Bestätigungs-Absatz. Thema geschlossen.


- **D-639 [Gelernte Wörter beim Wörterbuch-Install/Update bereinigen: exakte Stock-Deckung wird gelöscht, Editor-Korrekturen per user_edited-Flag verschont (`!`-Marker + Popup-Notiz im Gelernt-Editor), Pending-Reset direct, Bigramme/Blacklist unberührt] - RESOLVED, device-confirmed (2026-12-10, Gerätezyklus auf 1.4.44/680: "Klappt. Bitte abschließen." - vor einem Pack-Update gelernte Wörter in exakter Stock-Schreibweise verschwinden nach dem Install, Editor-korrigierte Stock-Wörter überleben mit Ausrufezeichen und Notiz): Reihenfolge-Chip 8 des Elf-Task-Batch, Plan `learned-words-stock-purge.md` nach done/ verschoben (ABGESCHLOSSEN-Header).**
  Nutzer-Anfrage (2026-12-07): "Die Gelernten Wörter sollten mit einem neuen Wörterbuch automatisch bereinigt werden. Wenn ein Wort gelernt wurde und es mit einem Wörterbuch Update genau so auch im Stock existiert, sollte das gelernte Wort sofort entfernt werden oder der Teil, der durch Stock abgedeckt wird." Diskussions-Chip: die Verifikation gegen den weitergezogenen Main VOR dem Bauen verschob die Plan-Anker - importPack berührt die DB nicht mehr (LanguagePackInstaller schreibt TSVs und schreibt die Version; der Reseed lebt ausschließlich in DictionaryLoader.loadStores, sofort getriggert über den installedLanguagesPrefsListener), der Purge hängt an beiden Reseed-Branches statt an der Activity; der PR-33-DictionaryWriter lebt im Service, der Purge läuft korrekt zur Ladezeit außerhalb (D-389-Muster), die PR-28-Caches invalidieren gratis über inWriteTransactions Write-Generation (Wort-LRU + ContinuationMemo, Blacklist-Snapshot unberührt); D-547 präzisiert (seine Zeilen sind per Konstruktion Casing-Overrides - ein gebündeltes Wort in exakter Stock-Schreibweise wird geskippt, D-186/D-327 - und überleben den exakten Match; die Zielmenge ist genau die vor der Bündelung gelernte Klasse); Pack-Entfernung gegenstandslos (removePack löscht die ganze DB); X-01 hinter dem PR-28-Gate (Debug-Build ohne Toggle, Release nur mit d_diag_enabled).
  Calls im Dialog (2026-12-10): (1) "Kategorie-Edits verschonen" statt Plan-Default (alles exakt Passende löschen), umgesetzt als Variante A - user_edited-Provenienz-Spalte, einzige Schreibstelle der Editor-Save (die pos-Gleichheits-Heuristik als wirkungslos verworfen: reale Zielzeilen tragen D-404-Hint oder eine Alte-Union und matchen fast nie); (2) die UI-Anforderung: Ausrufezeichen am Wort für "exakt im Stock, nur Kategorien anders", Popup-Notiz mit den Stock-Kategorien, Löschen über den vorhandenen Vergessen-Button (für Stock-Wörter sauber: kein Pending-Mark D-488, Tippen lernt nie wieder an - der Skip-Branch); (3) das Go nach der Open-Points-Tabelle (exakt statt Fold - Fold hätte die D-264/D-439/D-606-Overrides mitgelöscht; kein Entfernungs-Sweep; Pending-Reset direct; stiller Sweep + Diagnosezeile).
  Umsetzung (33264858): TABLE_LEARNED bekommt `user_edited INTEGER NOT NULL DEFAULT 0` (guarded ALTER, D-388-Form; CREATE TABLE erweitert); die drei Whole-Row-Rewrites (learn-Reinforcement, unlearn-Dekrement, recaseLearnedWord) tragen das Flag durch ihr INSERT OR REPLACE; purgeLearnedCoveredByBundled() löscht in inWriteTransaction (non-exclusive + noteWrite - Wort-LRU und ContinuationMemo invalidieren über die Shared-Generation) nur Zeilen mit word == Bundled-Word UND user_edited = 0 und liefert die wkeys zurück; LearnedStockPurge.sweep(context, store) resettet deren PendingLearnStore-Zähler direct (Prefs, das etablierte clear()-Muster - der Writer ordnet SQLite-Writes, keine Prefs) und schreibt eine AdaptKeyDict-X-01-Zeile je Sweep (Anzahl + bis 20 Wörter, Gate DiagnosticLog.active); LearnedWordsActivity markiert die Überlebenden-Klasse in der Liste (nachgestelltes `!` nach dem D-404-`*`, feste Reihenfolge) und erklärt sie im Dialog über den neuen Read bundledPartsOfSpeechOf; learned_words_stock_note in EN + DE + allen 30 Locales (der D-478-Konsistenztest erzwingt volle Abdeckung). Ein nachlaufender Writer-Learn gegen die Pre-Swap-Store-Instanz kann höchstens eine Zeile bis zum nächsten Reseed wiederbeleben - dokumentiert, selbstheilend.
  Tests: SqliteDictionaryStoreRoboTest +7 (nur-exakte-Fläche-Löschung inkl. Idempotenz und gelieferter wkeys; Casing-Override-Überleben mit dem Stock-Tags-Read; user_edited-Überleben; Learned-Bigramm- und Blacklist-Erhalt; Flag-Carry durch Reinforce/Unlearn/Recase; der D-547-Override-Pin; der Sweep-Pending-Reset über PendingLearnStore). Vollsuite je Variante grün (2.391, 0 Fehler, +7 gegen den Vorrundenstand 2.384). Abschluss-Bump 1.4.43 -> 1.4.44 (679 -> 680) als eigener Commit nach der grünen Suite, vor dem Device-Glance-Build (rules/version-bump.md); Plan-Header Umsetzung abgeschlossen mit Geräte-Abnahme ausstehend, der Plan blieb in doc/plan/ bis zur Nutzer-Bestätigung (dann git mv nach done/ mit ABGESCHLOSSEN-Header). Geräteläufe: vor einem Pack-Update gelerntes Wort in gleicher Schreibweise verschwindet nach dem Install aus dem Gelernt-Editor (Bigramm-Vorschläge weiter, mit Stock-Schreibweise); editor-korrigiertes Stock-Wort überlebt mit Ausrufezeichen und Notiz samt Stock-Kategorien, der Vergessen-Button löscht auf Wunsch; Groß-Override bleibt; ohne Toggle still (Debug-Zeile mit der Anzahl). Push fährt der Nutzer selbst.
  Abschluss (2026-12-10, 1.4.44/680): "Klappt. Bitte abschließen." - die vier Geräteläufe bestätigt (Aufräum-Effekt nach dem Pack-Install; Überlebender mit `!` und Notiz samt Stock-Kategorien und dem Vergessen-Weg; Casing-Override unverändert; Stille ohne Toggle, Debug-Zeile mit der Anzahl). Release-Glance-APK sha256 3f872fa8… (aapt2-verifiziert 680/1.4.44). Plan `learned-words-stock-purge.md` nach done/ verschoben (ABGESCHLOSSEN-Header, ein-Datei-git-mv), History §640 + Abschluss-Absatz. Thema geschlossen.


- **D-640 [Import-Picker mit der frischen Datei oben: der Downloads-Navigations-Hint (`EXTRA_INITIAL_URI`) an beiden Picker-Stellen entfernt - der Picker startet auf seinem eigenen Recent-Einstieg "Letzte", neueste zuerst; ein Sort-Extra existiert im SDK nicht (bis API 35 verifiziert), `deleteIfRecentlyCreated` unberührt] - RESOLVED, device-confirmed (2026-12-10, Gerätezyklus auf 1.4.45/681: "Das sieht gut aus. Nehme ich. Bitte abschließen." - beide Import-Picker starten auf "Letzte" mit der frisch geladenen Datei ohne Scrollen oben, Downloads bleibt über das Picker-Seitenmenü erreichbar): Reihenfolge-Chip 9 des Elf-Task-Batch, Plan `file-picker-date-sort.md` nach done/ verschoben (ABGESCHLOSSEN-Header).**
  Nutzer-Anfrage (2026-12-07): "Wenn ich ein Wörterbuch importiere (install oder update) oder das Mini-LLM installiere, geschieht das über eine Anfrage an den Standard-Browser. Und die dort präsentierte Liste ist offenbar immer nach Name sortiert. Das ist schlecht, weil eine nicht oben stehende Datei dann extrem schwer zu finden sein kann. ... Wenn wir bei dieser Anfrage noch den Vorschlag mitgeben können, dass nach Datum, neueste zuerst sortiert wird, wäre das ein enormer Vorteil." Erstbefund (byte-level im android-35-SDK): es gibt KEIN öffentliches Intent-Extra, das dem Dokumenten-Picker eine Sortierung vorschreiben kann - die "anderen Apps" zeigen sehr wahrscheinlich deshalb datumsortiert, weil sie den Picker OHNE `EXTRA_INITIAL_URI` öffnen (Start auf "Letzte"/Recent, neueste zuerst, die frisch geladene Datei oben).
  Re-Verifikation vor dem Anfassen (2026-12-10, gegen 1.4.44/680 mit den integrierten Perf-PRs): beide Picker-Stellen re-lokalisiert - `LanguagePacksActivity.startImport` (putExtra :363) und die parallele `Tier3ModelActivity.startImport` (:114), sonst nirgends `EXTRA_INITIAL_URI`, kein Sort-Extra/QUERY_ARG im Quellcode; `downloadsInitialUriHint` (:86-88) und `deleteIfRecentlyCreated` (:46-58, 60-s-Grenze :74) von den Perf-PRs unberührt.
  Calls im Dialog (2026-12-10, beide in der Session vor dem Bauen): (1) Plan §0 mit Empfehlung (a) gestellt - beantwortet nicht mit einer Wahl, sondern mit dem Gerätebefund, der die Diagnose schärfte: "Ich glaube, dass deine Analyse nicht korrekt ist. Auf den Downloads IST bereits die Sortierung neueste zuerst eingerichtet. Aber wenn der Aufruf aus AdaptKey kommt, startet die Liste alphabetisch." - die je-Ordner gemerkte Sortierung des Pickers gilt auf dem hint-getriebenen Einstieg nicht, der Hinweis ist der Täter; der Options-Vergleich (c) damit gegenstandslos; (2) die Rückfrage "Was meinst du mit dem Entfernen des Hinweises?" bekam den exakten Mechanismus: nicht global die zuletzt verwendete Sortierung, sondern der Recent-Einstieg ist per Konstruktion datumsabsteigend - Downloads bleibt über das Picker-Seitenmenü erreichbar (dort gilt die eingerichtete Sortierung); (3) das Go: "Ja, Hinweis entfernen (Empfohlen)".
  Umsetzung (82956c2e): den `EXTRA_INITIAL_URI`-putExtra an beiden Stellen entfernt (Picker-Start auf Recent; warum der D-413-Hinweis jetzt fällt - SAFs Baum-Downloads-Verweigerung auf dem echten Gerät als Ursprung, der Ordner ließ sich nur navigieren, nicht gewähren; das hint-getriebene Landen zeigte ihn alphabetisch, strikt schlechter als der unterdrückte Plattform-Default; Recent ist Standardverhalten, kein Best-effort-Rate - steht in der Commit-Message und den KDocs), den damit toten Helfer `DownloadFileSupport.downloadsInitialUriHint()` mit entfernt, die KDocs beider Activities und von DownloadFileSupport auf den D-413 -> D-640-Bogen gebracht; Import-Flows sonst unverändert (Einzeldatei-Pick, Write-Grant für die Aufräum-Aktion, 60-s-Fenster).
  Tests: `ImportPickerIntentRoboTest` +2 (beide Intents wörtlich kahl gepinnt: `ACTION_OPEN_DOCUMENT`, `CATEGORY_OPENABLE`, Catch-all-Typ, Write-Grant, `extras == null` - kein `INITIAL_URI`, kein Sort-Hint; ein zurückschleichendes `putExtra` bricht den Pin bewusst). Vollsuite je Variante grün (2.393, 0 Fehler, +2 gegen den Vorrundenstand 2.391). Abschluss-Bump 1.4.44 -> 1.4.45 (680 -> 681) als eigener Commit nach der grünen Suite, vor dem Device-Glance-Build (rules/version-bump.md). Geräteläufe: Download -> Import öffnen -> die geladene Datei liegt ohne Scrollen oben (Sprachpaket und Mini-LLM); Downloads weiterhin über das Picker-Seitenmenü erreichbar (dort neueste zuerst, wie eingerichtet). Push fährt der Nutzer selbst.
  Abschluss (2026-12-10, 1.4.45/681): "Das sieht gut aus. Nehme ich. Bitte abschließen." - die Geräteläufe bestätigt (Sprachpaket- und Mini-LLM-Import: der Picker startet auf "Letzte", die frisch geladene Datei liegt ohne Scrollen oben; Downloads über das Picker-Seitenmenü erreichbar, dort neueste zuerst wie eingerichtet; Import und 60-s-Aufräumaktion unverändert). Release-Glance-APK sha256 05adbe20… (aapt2-verifiziert 681/1.4.45). Plan `file-picker-date-sort.md` nach done/ verschoben (ABGESCHLOSSEN-Header, ein-Datei-git-mv), History §641 + Abschluss-Absatz. Thema geschlossen.


- **D-642 [Space-Update-Shortcut-Tip: beim ersten sichtbaren Einschalten des Space-Update-Markers (D-593/D-594) armiert, lehrt den D-595-Kürzel - Langdruck auf Space öffnet bei anstehendem Update direkt die Sprachpakete mit hervorgehobener aktiver Sprache; Bestandsinstallationen armieren bei der nächsten anstehenden-Update-Anzeige, verworfene Armierung heilt beim nächsten Marker-Refresh] - RESOLVED, device-confirmed (2026-12-10, Gerätezyklus auf 1.4.46/682: "Passt, bitte abschließen." - gehostetes neueres Sprachpaket (D-580-Ablauf): die Ambra-Anzeige erscheint zum ersten Mal und der Tip steht einmal in der Leiste; Langdruck auf Space öffnet die Sprachpakete hervorgehoben; nach zwei Wort-Commits ist der Tip weg; Reset im Feature-Katalog armiert bei der nächsten Marker-Anzeige neu): Reihenfolge-Chip 11 von 11 des Elf-Task-Batch (Chip 10 = D-641 ist bewusst für den Schlussakt zurückgestellt, nicht Teil dieses Themas), Plan `space-update-shortcut-tip.md` nach done/ verschoben (ABGESCHLOSSEN-Header).**
  Nutzer-Anfrage (2026-12-07): "Wenn das erste Mal die Meldung auf der Space-Taste kommt, dass ein
  Update des Wörterbuches bereitsteht, sollte es einen Tip-of-the-day geben, dass man via
  Long-Press auf Space zur Sprachverwaltung springen kann." Ein Feature-Tip im bestehenden
  generischen Kanal (`feature-tips.md`, `feature-tips-rollout.md`) - FeatureTipId + Arming-Stelle
  + Text sind die ganze Runde, kein Mechanismus-Code.
  Re-Lokalisierung vor dem Anfassen (2026-12-10, gegen 1.4.45/681 mit den integrierten
  Perf-PRs): das D-593-Prädikat hat genau einen Schreiber - den
  `LanguagePackCatalog.updateAvailableFor()`-Push in `updateSpaceLabel()` (installiert + Katalog
  neuer + D-334-Unterdrückung, das exakte `LanguagePacksActivity.buildRow()`-Prädikat), neu
  bewertet an jedem Label-Refresh-Punkt (erster Frame, jedes frische Feld, beide Sprachwechsel,
  Store-Reload); gezeichnet wird der Marker nur auf der Buchstabenseite der beschrifteten
  Leertaste (`SpaceUpdateMarker.visible`, D-594). Die PR-30-Aufpassung prägte die Naht: die
  Armierung hängt an der Wert-Neuberechnung, nie an einem Rebuild-Nebeneffekt - PR 30s
  Gleichheits-Guards an den zeilenwirkenden View-Settern können redundante Rebuilds und
  Invalidierungen überspringen, nie diese frische Prüfung der gerade geschobenen Werte.
  Umsetzung (fb89ea7f): der `FeatureTipId`-Eintrag `SPACE_UPDATE_SHORTCUT` (Trigger ist das erste
  sichtbare Marker-Ereignis, nicht die bloße Katalog-Kenntnis) und `updateSpaceLabel()` ruft den
  neuen Helfer `maybeArmSpaceUpdateTip()` direkt nach seinem `spaceUpdateAvailable`-Push im
  selben Refresh auf, hinter `SpaceUpdateMarker.visible()` mit genau den soeben geschobenen
  Werten - exakt die Bedingung, die die Zeichenroutine der View auswertet, der Arming-Moment ist
  also der echte sichtbare Übergang (der erste Frame, in dem der Nutzer die Ambra-Füllung
  tatsächlich sieht), nie ein Refresh, dessen View-Zustand den Marker verdeckt (Symbolseiten,
  URL-/E-Mail-Mode); der D-334-unterdrückte Zweig armiert nie (das Prädikat ist dort per
  Konstruktion false). Bestandsinstallationen armieren bei ihrer NÄCHSTEN
  anstehenden-Update-Anzeige - dokumentierte Absicht, keine rückwirkende Armierung; eine
  verworfene Armierung (anderer Tip aktiv) lässt das Store-Flag ungeschrieben, der nächste
  Marker-sichtbare Refresh versucht es wieder (Selbstheilung aus der Arming-Semantik, D-561s
  Schreibzeitpunkt beim Arming). Der Kanal deckt den Rest automatisch: Store-Flag
  `feature_tip_shown_space_update_shortcut`, Backup-Ausschluss, `resetAll()`, Commit-Budget 2,
  Takeover-Injektion; keine neuen Diagnose-Zeilen (die gehastete "featureTip armed"-Zeile des
  Seams existiert bereits, Release-logcat-Stille nach der PR-28-Konvention).
  Strings + Tests: `d642_tip_space_update_chip`, DE-Wortlaut wörtlich aus dem Plan (der
  Nutzer-Kern: "Ein Wörterbuch-Update wartet: Lange auf die Leertaste drücken öffnet direkt die
  Sprachverwaltung."), Base-EN von Hand in `values/`, die 31 Übersetzungen via
  scratchpad/d642_strings.py (bytewise CRLF-erhaltend vor dem schließenden resources-Tag,
  D-559/D-619/D-632-Präzedenz; Entwürfe nach der D-478-Regel; 32 Dateien, je genau +1 Zeile,
  CRLF-Zahlen unverändert). `FeatureTipsTest` +1 (armiert genau einmal wie jeder Ereignis-Tip;
  die verwerfende Armierung bei aktivem anderen Tip liefert false und markiert nie als gezeigt -
  der Selbstheilungs-Vertrag; die zwei Budget-Commits beenden, der Trigger armiert wieder) und
  der strukturelle Store-Key-Pin erweitert; `UiLocaleConsistencyTest` grün (32 Locale-Ordner);
  kein Service-Harness für die Trigger-Stelle (D-619/D-632-Präzedenz). Vollsuite je Variante
  grün (2.394, 0 Fehler, +1 gegen den Vorrundenstand 2.393). Abschluss-Bump 1.4.45 -> 1.4.46
  (681 -> 682) als eigener Commit nach der grünen Suite, vor dem Device-Glance-Build
  (rules/version-bump.md). Geräteläufe: gehostetes neueres Sprachpaket (D-580-Ablauf) -> die
  Ambra-Anzeige erscheint zum ersten Mal -> der Tip steht einmal in der Leiste; Langdruck auf
  Space öffnet die Sprachpakete mit hervorgehobener aktiver Sprache; nach zwei Wort-Commits ist
  der Tip weg; Reset im Feature-Katalog armiert bei der nächsten Marker-Anzeige neu. Push fährt
  der Nutzer selbst.
  Abschluss (2026-12-10, 1.4.46/682): "Passt, bitte abschließen." - die vier Geräteläufe bestätigt
  (Ambra-Marker zum ersten Mal sichtbar mit dem Tip einmal in der Leiste; Space-Langdruck öffnet die
  Sprachpakete mit hervorgehobener aktiver Sprache; nach zwei Wort-Commits ist der Tip weg; Reset im
  Feature-Katalog armiert bei der nächsten Marker-Anzeige neu - Bestandsinstallationen armieren
  dokumentiert bei der nächsten anstehenden-Update-Anzeige). Device-Glance-APK sha256 af8f802c…
  (aapt2-verifiziert 682/1.4.46). Plan `space-update-shortcut-tip.md` nach done/ verschoben
  (ABGESCHLOSSEN-Header, ein-Datei-git-mv), History §642 + Abschluss-Absatz. Thema geschlossen.


- **D-652 [Qwen3 Model Transfer] - IMPLEMENTED M1 (2026-12-12, kein Geräterunden-Wechsel - die
  Runtime reist schlafend im APK) - llama.cpp v1.1.1 (MIT) als Quelle vendored unter
  `app/src/main/cpp/llama.cpp/` (ggml/src/include/vendor/cmake + Root-CMakeLists + LICENSE; kein
  Submodule - F-Droid klont das Repo allein; keine Binary - Scanner und Reproducible-Build
  verlangen Quelle; die optionalen Bäume bleiben draußen, alles Optionale ausgeschaltet - der
  CPU-Pfad genügt), die EIGENE dünne JNI-Schicht (Call 3) in `app/src/main/cpp/adaptkey-llm.cpp`
  mit exakt den fünf Plan-Primitiven als Natives auf `LlamaJni`: `loadModel` (n_ctx=512 von
  Kotlin, n_batch=128, Flash-Attention an, n_seq_max=2, embeddings aus, CPU-only), `close`,
  `syncContext` (nimmt den TEXT - der Tokenizer reist im GGUF, also lebt die ganze Vier-
  Schritte-Kette im JNI: tokenisieren, §3.1 32-48-Token-Fenster-Kappung NACH dem Tokenisieren,
  LCP-Kürzung via `llama_memory_seq_rm` ab dem ersten abweichenden Token, append-only chunked
  Batch-Decode; der Cache hält danach exakt die synchronisierten Tokens), `predictNextWords`
  (greedy Rollout auf der Scratch-Sequenz 1 - eine volle `llama_memory_seq_cp`-Kopie von
  Sequenz 0, danach IMMER verworfen, Sequenz 0 unberührt; der Empty-Prefix-Fall re-decodiert
  das letzte Cache-Token allein statt einem veralteten Logits-Puffer zu vertrauen; der ROHE
  Fortsetzungstext kommt zurück und füttert die bestehenden modellagnostischen Parser
  unverändert), `getVocabDebug` (Geräte-Inspektionshaken für den GGUF-Tokenizer). Gradle:
  `externalNativeBuild` CMake 3.22.1, `ndkVersion` gepinnt 28.2.13676358 (r28c), 16-KB-Page-
  Linker-Flag explizit, abiFilters unverändert, STL-Chip entschieden c++_static (adaptkey_llm
  ist die einzige Native-Library - kein libc++_shared.so im APK). Ein armv7-eigenes Gate:
  GGML_LLAMAFILE für armeabi-v7a aus (sgemm.cpp nutzt fp16-NEON-Intrinsics, die die armv7-
  Toolchain nicht deklariert; arm64 behält die Optimierung). Kotlin: `prediction/llama/
  LlamaJni.kt` (Brücke, Bibliothek lädt träge beim ersten Einsatz) + `prediction/llama/
  LlamaNwpEngine.kt` - der Wrapper besitzt den single Daemon-Thread-Executor (ein Thread
  besitzt das Modell), die Verfügbarkeits-Maschine (erfolgreicher Load ist die ganze Story;
  Queries kurzschließen unberührbar, während unavailable/closed), Throw-als-Fehllast,
  idempotentes Close, Single-Slot-Re-Load (schließt das vorherige Modell zuerst). Tests: 14
  JVM-Pins (`LlamaNwpEngineTest`) über ein Fake-Native. APK trägt das schlafende
  `libadaptkey_llm.so` (gestrippt 6,3 MB arm64 / 4,6 MB armv7; APK 43 -> 46,7 MB); kein
  Tastaturverhalten geändert (M1-Scope) - der Geräte-Glance (Modell lädt + Load-Diagnosezeile)
  landet mit M2s Provider-Verdrahtung. assembleRelease grün (Native-Build beide ABIs), volle
  Suite grün (Debug-Variante, 2518 Tests, 0 Fehler).

  Umsetzung M2 (2026-12-12): `LlamaTier3Provider` sitzt an der UNVERÄNDERTEN Naht - Next-Word und
  Refine laufen als Roh-Fortsetzungen über den persistenten KV-Cache (das Next-Word-Fenster synct,
  der Empty-Prefix-Rollout setzt am Kontextende fort - ein Wort pro gewünschter Kandidat; das
  Refine-Fenster enthält den Composing-Token, der Rollout verlangt genau EIN Wort, der
  completion-only-Parser nimmt den Buchstabenkopf); `predictFamily` bewusst NICHT überschrieben -
  der Interface-Default liefert EMPTY (§3.8-Call: Familien-Generierung parkt, Familien-Lernen aus
  echten Chips erntet weiter, der Reprocess-Kanal verläuft inert). Service-Verdrahtung:
  `onnxProvider` -> `llamaProvider`, derselbe Bau-/Reconcile-/Destroy-Pfad, beide Dispatches
  unverändert; Orchestrator, Merge, Amber, Parser, Gates, Diagnosezeilen unberührt (Befund 11
  hält in die neue Runtime). Der Latenz-Hebel: aufeinanderfolgende Tastenanschläge APPENDen in
  den Cache (JNI: tokenisieren + 32-48-Token-Kappung + LCP + Tail-Decode) statt neu zu preüllen -
  der Gerätebeweis folgt mit den ms=/raw=-Zeilen. Der arch-Wert der Bau-Zeile ist jetzt der
  Runtime-Pin (llama.cpp/v1.1.1 n_ctx=512). Tests: 8 JVM-Pins (`LlamaTier3ProviderTest`) über
  eine echte Engine auf dem Fake-Native (Fenster wandert verbatim in syncContext; Roh-Fortsetzung
  durch die bestehenden Parser - Kandidaten ohne Punktzeichen, Refine vervollständigt; fehlgeschlagener
  Sync liefert EMPTY ohne Rollout; Familien-Kanal inert; Langkontext pinnt die satzalignierte
  256-Zeichen-Kappung als Sync-Eingabe). Volle Suite grün (Debug-Variante, 2526 Tests, 0 Fehler),
  assembleRelease grün (Native-Build beide ABIs). Der Geräte-Glance: 703 installieren, das
  Qwen3-Q4_K_M-GGUF (378 MB) in den Single-Slot importieren, Load-Zeile + ms=/raw=-Zeilen lesen.

  Umsetzung M3 (2026-12-12): der debounced Caret-Prime hält den persistenten Cache am echten
  Editor-Text - er reitet den EINEN Caret-Sammelpunkt des Service (`scheduleReclaimAndChipRefresh`:
  der collapsed-caret-EXTERNAL-Zweig, der composing-leer-Reactive-Pfad, der Shift-only-Zweig der
  reclaim-unterdrückten Felder und der Initial-Focus-Pfad landen dort alle), entkoppelt auf
  EIGENEN 180 ms (§3.2-Zahl, bewusst nicht der 100-ms-Reclaim-Beat) und läuft exakt die Sync
  eines Requests, vorgezogen in die Caret-Ruhe - der nächste Request zahlt nur Append-Kosten,
  und ein Caret-Sprung, der Text hinter sich gelassen hat, kürzt bevor eine veraltete Fortsetzung
  gefragt werden kann. Die Sync-Ziele entstehen mit DENSELBEN puren Buildern und Eingaben wie die
  Dispatches (Parität per Konstruktion, §3.1): composing leer -> die Wortende-Form (die geteilte
  Lookback-Lesung, satzaligniert exakt wie `Tier3NextWordPrompt.build`); Composing-Token live ->
  die Refine-Form (`tokenContextBefore` + Token, byte-identisch zur Dispatch-Konstruktion -
  `tokenContextBefore` wurde am Token-Start aus der echten InputConnection gelesen, und ein
  stabiles Composing beweist den unveränderten Editor-Text davor; jede externe Änderung reißt
  den Token ab in den leeren Fall). Der Prime IST Native-Inferenz (er kann decodieren) und
  beantwortet daher das Request-Gate-Set frisch zur Schedule- UND Lauf-Zeit (`Tier3CacheSyncPolicy`:
  Provider da, die D-650-Passwort-Absolute - ein Passwortfeld unterdrückt den Prime komplett,
  nicht gebunden an die Reclaim-Feldart-Unterdrückung -, Crash-Guard, C-06 DISABLED,
  Batteriesparmodus) und reitet den In-Flight-Marker des Guards wie jeder Native-Run; bewusst
  NICHT am Next-Word-Schalter gekoppelt (der Refine antwortet mit ausgeschalteter Leiste weiter
  allein an C-06). Die Cursor-Control-Geste und das Clipboard-Peek-Fenster überspringen den
  Prime über die eigenen Early-Returns des Sammelpunkts (der D-401-Nutzer-Call). Ehrliche
  Scope-Notiz: eigene Edits des Service (G-02-Ganzwort-Löschung, Autocorrect-Replace) laufen als
  Own-Edit-Echos in die bestehenden Truth-Checks - ihre Cache-Invalidierung passiert in der
  eigenen Sync des nächsten Requests (seit M2 korrekt); M3 dient den caret-getriebenen Fällen,
  die der Request-Pfad nicht kommen sehen kann. Tests: 7 JVM-Pins (`Tier3CacheSyncPolicyTest` -
  die Gate-Matrix, die 180 ms) + 3 neue Provider-Pins (primeSync delegiert verbatim, null bei
  fehlgeschlagener Sync ohne Verdict-Änderung, null wenn unavailable ohne Native-Aufrufe); der
  service-seitige Verdrahtungs-Hook selbst bleibt harness-frei nach der No-Service-Harness-
  Konvention - die Plan-Robo-Tests lösten sich in die extrahierte pure Policy plus die
  Delegation-Pins auf (SwipeThreshold/DeferredSpacePolicy-Präzedenz), die Geräterunde ist die
  Abnahme. Volle Suite grün (Debug-Variante, 2536 Tests, 0 Fehler).

  Geräterunde 2 (708, History §669 + Addendum): der Befund-2-Fix wirkt — die Chips kommen < 1 s und sind TEILS kasus-perfekt; TEILS echot das Modell den Satz Wort für Wort (Gerätebefund 3, offen; Leads: die raw=-Zeilen, der Echo-Filter im Parser, das Konfidenz-Gate über die JNI-Logits). Daneben die Modell-Evaluation des Nutzers (desktop-verifiziert im Raw-Pfad): Gemma-3-270m Lizenz-FAIL (license:gemma + gated) bei fließendstem Deutsch; EuroLLM-1.7B Apache-2.0 mit dem besten faktischen Deutsch, aber ~2,7× langsamer; Salamandra Apache-2.0 nur 2B/7B; KenLM = Tier-1-Architektur; die maskierten Encoder (EuroBERT) als das richtigere Slot-Werkzeug mit Runtime-Kosten. Die Flach-Kontext-Grenze gilt für alle kleinen Modelle — der Hebel ist das Konfidenz-Gate (+ Echo-Filter), nicht der Modellwechsel. Anker für den Folge-Chat: scratchpad/qwen3-fortsetzung-handoff.md.

  Umsetzung Gerätebefund 3 (2026-12-12, 1.5.25, History §670): der Echo ist MODELL-WIEDERHOLUNG,
  kein Pipeline-Doppel-Feed — die raw=-Zeilen zeigen Selbstwiederholung INNERHALB einzelner
  Fortsetzungen („ Wir treffen uns am Wir treffen uns am Wir“, „ des Das ist das Werk des Das ist
  das Werk des“), alle sechs Echo-Antworten ritten auf dem Mehrzeilen-Notiz-Kontext (ctxChars
  111–134) während alle fünf guten Fortsetzungen auf Einzelsatz-Kontexten kamen (ctxChars 43–69),
  und die Prime/Dispatch-Sync-Parität (dieselben Builder + Trim) macht eine Doppelfütterung per
  LCP zur Konstruktions-No-op; die Rollout-Sequenz 1 ist Scratch (seq_cp) und wird immer verworfen.
  Die Nutzer-Vermutung (Kontext bis zum letzten Satzabschluss? Zeilenumbruch als Grenze?) geprüft:
  das Fenster läuft in die ANDERE Richtung — ab der ERSTEN Grenze im 256-Zeichen-Schwanz BIS zum
  Caret ('\n' zählt in Char-Fenster und JNI-Token-Kappung ausdrücklich als Grenze), der aktuelle
  Satz ist immer drin; ihr Kern ist trotzdem vom Log bestätigt (der geklebte Mehrzeilen-Kontext
  ist der Echo-Träger — das Base-Modell setzt ein listenartiges „Dokument“ mit weiteren Zeilen
  fort). Der '\n'-Hart-Schnitt (nur die aktuelle Zeile füttern) ist als NÄCHSTER Hebel
  dokumentiert, nur falls die 709er-Runde Rest-Echos zeigt (er bräche den umgebrochenen
  Fließtext — die Kasus-Anker sterben mitten im Satz). Gebaut: der Echo-Filter im Parser (die
  Wortmenge des exakt gefütterten satzalignierten Fensters, case-insensitiv, die eigene
  Wortregel; ein Kontextwort ist das Echo, nie die Prediction; previousWord bleibt die eigene
  alte Regel und zählt bewusst NICHT als Echo; echoDropped reist mit der Antwort) und das
  Konfidenz-Gate im JNI (Top-1-Softmax an WORTANFANG-Entscheidungen — ein Max-Pass + ein
  Exp-Summen-Pass über die Logits, trivial neben einem ~100-ms-Decode; CONFIDENCE_FLOOR 0.10
  bewusst konservativ; flacher Seed → keine Chips ohne einen einzigen Rollout-Decode (der
  Latenz-Hebel), flacher Schritt im Rollout → früher Abbruch nach vollendeten Wörtern — die
  „Lehr“/„gr“-Fragment-Chips der Budget-Abbrüche sterben mit; Mitten-im-Wort-Schritte werden
  nie gegatet; ein Echo ist typisch HOCH konfident, das Gate kämpft den willkürlichen Kopf, der
  Parser das Echo). Das Seed-Reading reist als modelConfidence in die Antwort und als conf= in
  die Diagnosezeilen („n/a“ wenn unreportiert), echoDropped= daneben; nativ loggt ein
  seedTop1=/gate=/gateTop1=-Line je Rollout — die Floor-Justage liest diese Werte. Das Refine
  läuft durch dasselbe Gate (flacher Seed → leeres Ergebnis, das Fenster behält seine Chips).
  Tests: Parser-/Provider-/Engine-Pins; volle Suite grün (Debug-Variante, 2522 Tests, 0 Fehler);
  Native-Build mit dem C++-Gate beide ABIs. Bump 1.5.24 → 1.5.25 (708 → 709) als eigener Commit.
  Die Geräterunde liest conf=/echoDropped=/seedTop1=: Echo weg? Floor nachjustieren? Danach die
  Modell-Entscheidung (Qwen3 halten vs. EuroLLM-1.7B).

  Geräterunde 3 (709 → Hotfix 1.5.26, History §671): die Hebel funktionieren mechanisch — der
  Echo-Filter fing das Echo am Gerät (conf=0.33, echoDropped=3, „ Wir treffen uns am Wir treffen
  uns am Wir“; „am“ als previousWord bewusst nicht als Echo gezählt), null Echo-Chips in der
  Leiste; sechs von acht Antworten am Seed gestoppt (conf=0.03–0.10) mit NULL Rollout-Decodes.
  Aber der Floor 0.10 fraß die gute Klasse — die Runden-Kernmessung: ctxChars=26 ist der
  desktop-verifizierte Kasus-Kontext („Der Anstrich eines grünen“ → „ Reißverschlusses…“,
  dieselbe Datei) und liest seedTop1=0.05; Wahrscheinlichkeit trennt gut-flach NICHT von
  willkürlich-flach (die flache Verteilung ist, wo die korrekten seltenen Köpfe wohnen — die
  §5-Einsicht des Handoffs, jetzt mit Zahl). Gemessene Klassen: gut-flach 0.03–0.10, Echo 0.33+
  (Wiederholung ist HOCH konfident — der Filter über die Kontextzugehörigkeit ist der Hebel,
  der wirklich diskriminiert), Whitespace-Run 0.65. Der Nutzerwitz („die erste Runde nach einem
  größeren LLM-Update ist immer eine komplett ohne Amber Chips“) war die korrekte Diagnose.
  Fix (nur C++, keine Kotlin-Änderung, die Pins fahren unverändert): Floor 0.10 → 0.03 +
  NO_WORD_TOKEN_BUDGET=4 (kein Wortanfang in 4 Tokens → stopp; der konfidente Whitespace-Run
  drainierte 12 Tokens ohne einen einzigen Wortanfang) + stall= in der nativen Zeile. Suite
  grün (2522, 0 Fehler), Native-Build neu. Bump 1.5.25 → 1.5.26 (709 → 710). Die nächste
  Runde liest conf=/echoDropped=/seedTop1=/stall=: die flach-guten Köpfe müssen als Amber-Chips
  zurückkommen.

  Geräterunde 4 (710 → Hotfix 1.5.27, History §672): die flach-guten Köpfe kamen zurück —
  ctxChars=26 („Der Anstrich eines grünen“) las conf=0.05, das Gate ließ durch, und das raw
  „ Kreises ist 10 cm² groß. Wie groß“ lieferte den kasus-perfekten Genitiv-Chip „Kreises“
  (amberInBar=3; der Desktop-Argmax sagte „Reißverschlusses“, das Gerät „Kreises“ — beides
  Genitiv, die flach-willkürlichen, aber grammatischen Köpfe). Der Stall-Abbruch schnitt den
  Markdown-Run (conf=0.06, raw „ **“) auf 4 Tokens statt 12. Aber die letzte
  Degenerationsklasse wiederholte ihren EIGENEN Wortlauf: „answer candidates=2 conf=0.77
  echoDropped=2 raw= Wir haben uns für Wir haben uns für Wir“ — nur „Wir“/„uns“ waren
  Kontextwörter, „haben“≠„habe“ und „für“ nicht im Fenster, also kamen sie als kasus-falsche
  Chips durch. Und das Nutzer-Drucker-Beispiel („Das Kabel des Druckers“) pinnte beide Hälften:
  das Next-Word-Echo nach „Das Kabel des“ (gefiltert — der „Druckers“-Genitiv-Chip kam nie)
  und der verpasste „Druc“→„Drucker“-Refine auf dem geklebten Fenster. Zwei Hebel:
  (1) der Trigramm-LOOP-FILTER im Parser — ein im Raw zweimal vorkommendes Trigramm killt die
  ganze Antwort (loopDetected reist mit der Antwort, loop= in die Diagnosezeile); das Bigramm
  war zu scharf gemessen (die gute 708-Fortsetzung „…sondern auch für die Lehr“ wiederholt das
  Bigramm „für die“); das Trigramm läuft über die Roh-Wortfolge inkl. Echo-/Previous-Wörtern
  (der Loop wiederholt den MODELL-Output, nicht die Kandidatenliste). (2) der
  DOKUMENT-FORM-GUARD (Tier3ContextShape, geteilt von Next-Word-Prompt, Refine-Prompt und per
  Konstruktion dem Prime) — desktop-verifiziert VOR jedem Code (die §669-Disziplin:
  llama-server /completion, die exakte Telefon-Datei, greedy): Einzeiler-Kontexte fortsetzen
  grammatisch kasus-richtig („Das Kabel des“ → „ 1. Kriegsmonarchen…“ = Genitiv;
  „Das ist das Werk des“ → „ 19. Jahrhunderts…“; „Wir treffen uns am“ →
  „ 15.03.2019 um 18:00 Uhr…“; der Anker „Der Anstrich eines grünen“ →
  „ Reißverschlusses…“), der Mehrzeilen-Kleber reproduzierte das Geräte-Echo EXAKT, und die
  GLÄTTEN-auf-Leerzeichen-Variante wurde gemessen und WIDERLEGT (der verklebte Run-on
  degenerierte in einen Wortloop „ Kabelkabelkabel…“). Der Guard: ein Fenster mit ≥2
  Zeilenumbrüchen kollabiert auf seine AKTUELLE Zeile; ein Umbruch bleibt unangetastet (der
  Prosatumbruch — die Next-Word-Alignment behandelt ihn schon als Grenze, das Refine-Fenster
  behält ihn, semantisch ein Leerzeichen). Leere kollabierte Fenster (der Frische-Zeilen-Moment
  nach einem Enter-Commit auf der Mehrzeilen-Notiz) liefern die leere Antwort OHNE Sync — der
  warme Cache überlebt (das Leeren würde nur einen Re-Prefill erzwingen; der LCP des nächsten
  Requests handhabt den Formwechsel). Tests: Parser-Pins (der Loop-Kill auf dem 710-Raw, der
  reine Echo-Run als Loop mit der Geräte-echoDropped=3, der Bigramm-Falsch-Positiv-Schutz, der
  Kasus-Einzeiler-Überlebende), Prompt-Pins (das Notizfenster kollabiert auf „Das Kabel des “,
  der Prosatumbruch bleibt Grenze im Next-Word-Builder, das Refine-Fenster kollabiert ebenso
  und behält den Ein-Umbruch-Kleber), Provider-Pins (Guard+Loop-Komposition, das leere
  Frische-Zeilen-Fenster antwortet leer ohne Sync). Suite grün (2531 Tests, 0 Fehler); kein
  C++-Change. Bump 1.5.26 → 1.5.27 (710 → 711). Die Geräterunde liest
  conf=/echoDropped=/loop=/raw=: die „Drucker“/„Druckers“-Klasse muss auf der Notiz-Aktivzeile
  erscheinen, Loops sterben als loop=1.

  Geräterunde 5 (711 → Hotfix 1.5.28, History §673): das Nutzerurteil „kann nicht sagen, dass es
  besser geworden ist“ — und das Log zeigt den Grund präzise: der Dokument-Guard WORKT (alle
  gefütterten Kontexte waren die Aktivzeilen) und das Modell lieferte grammatische Kasus-Antworten
  — und das Gate köpfte sie alle: „Das Kabel des“ (der Drucker-Fall) → Seed-Gate-Tod bei
  conf=0.03 (desktop-verifiziert „ 1. Kriegsmonarchen…“ = ein GENITIV bei ~3% Masse);
  „Das ist das Werk des“ → Seed knapp durch (0.0304), „ 19.“ decodiert, dann köpfte das
  Mid-Rollout-Gate den Rest (desktop: „ 19. Jahrhunderts…“); „Wir treffen uns am“ (×2) →
  conf=0.28, raw „ 15.“ — das Modell setzte ein DATUM fort („ 15.03.2019 um 18:00 Uhr…“, die
  exakte Desktop-Form), das zweimal starb. Die Gate-Bilanz über alle Runden: NULL messbare
  schlechte Chips gerettet (Echos sterben an Loop-/Echo-Filter, Whitespace/Markdown-Runs am
  Stall-Abbruch), drei gute Köpfe allein diese Runde geköpft; der Floor wurde zweimal gesenkt
  (0.10 → 0.03) und die guten Köpfe saßen jedes Mal knapp darunter. URTEIL: das Gate fliegt
  komplett (Seed- und Mid-Rollout-Checks weg) — Wahrscheinlichkeit hat keine Trennschärfe
  zwischen gut-flach und Müll-flach; die Degenerationsklassen bleiben beim Stall-Abbruch, dem
  Loop-Filter und dem Echo-Filter. Das Seed-Top-1-Reading bleibt als conf=/seedTop1=-Diagnostik
  (das Vergleichsinstrument der Modell-Entscheidungsrunde Qwen3 vs. EuroLLM). Zwei Begleiter:
  (1) der native Rollout-Wortzähler zählt jetzt ZIFFERN als Wörter (isWordByte) — eine
  Datum-Fortsetzung „ 15.03.2019 um 18:00 Uhr…“ überlebt den No-Word-Stall und der Parser chippt
  ihre Buchstaben-Wörter („um/Uhr/in/der/Kantine…“); die Chip-Regel selbst bleibt
  Buchstaben-only. (2) Das REFINE loggt endlich seine Antworten („tier3Refine: answer words=[…]“)
  — sie waren unsichtbar (nur Skips/Failures wurden geloggt), damit war die
  „Druc“→„Druckers“-Erwartung aus einer Paste unverifizierbar. Tests unverändert (2531, 0
  Fehler — das Gate war native); der Native-Build neu. Bump 1.5.27 → 1.5.28 (711 → 712). Die
  Geräterunde liest conf=/echoDropped=/loop=/raw= und die neue tier3Refine-Zeile: die Chips
  müssen auf den Aktivzeilen erscheinen — ihre semantische Qualität ist die Eingabe der
  Modell-Entscheidungsrunde (Qwen3 halten vs. EuroLLM-1.7B).

  Geräterunde 6 (712 → 1.5.29, History §674): das Nutzerurteil benannte alle drei Schmerzen
  („auf der Stelle“, „oft gar keine Amber Chips“, „die Chips eines ganzen Satzes eingestreut“,
  „die Latenz grenzwertig“) — und das Log legte den DESIGN-Fehler unter den fünf Filterrunden
  frei: der Next-Word-Parser nahm die ersten K Wörter EINER greedy-Fortsetzung — das sind die
  SEQUENZIELLEN Satzwörter, keine unabhängigen Predictionen (die gemessenen Chips
  „Jahrhunderts, der, sich, mit“ nach „Das ist das Werk des“ sind die Wortpositionen 1-4 eines
  Satzes; „des sich“ als nächstes Wort ist Unsinn) — und die Fortsetzungslänge machte jede
  Antwort zu einer ~750-ms-Antwort (7-8 frische Decodes × ~100 ms; die Zwei-Stelligen-Zusage
  hält für den Cache-Append — der Prime macht den Dispatch-Sync zum No-op — die Rollout-Decodes
  sind die Latenz; die Antwort-Floor ist der eine Seed-Decode). DAS ALTERNATIVEN-ROLLOUT (das
  C++-Redesign): die besten BUCHSTABEN-INITIALEN Start-Token der Seed-Verteilung (Ziffern und
  Zeichensetzung können nicht chippen) sind die Kandidaten, jeder zu seinem Wortende vollendet.
  Decode-sparsam über den Wort-Erweiterungs-Index (einmal beim Load gebaut: jede
  Vocab-Piece-BODY — das Piece ohne sein führendes Leerzeichen, denn die mitten-im-Wort-
  Fortsetzungen tragen keines — sortiert; ein Body, den der Tokenizer nicht erweitern kann, ist
  ein VOLLSTÄNDIGES Wort und chippt mit NULL weiteren Decodes — die Prüfung ist exakt: ohne
  längeren Body im Vocab muss jedes folgende Token ein neues Wort beginnen), erweiterbare
  kosten einen Start-Decode plus begrenzte Completions (WORD_COMPLETION_TOKEN_CAP=4, die Ġ-
  Konvention entscheidet: ein mitten-im-Wort-Stück trägt kein führendes Leerzeichen), und ein
  Wort, das innerhalb der Cap nicht ENDet, wird VERWORFEN — ein unfertiges Wort ist nie ein
  Chip (die „Ges“-Fragmentklasse stirbt an der Quelle). Typisch 1-3 Decodes (~200-400 ms) statt
  7-12 (~750-800 ms); der all-trie-vollständige Fall ist der Seed-Decode allein (~150-250 ms).
  Die Wörter sind UNABHÄNGIG — das Echo kann sich als wiederholte Zeile nicht mehr manifestieren,
  der Satz-Streukram stirbt an der Quelle, und das Refine (topK=1) reitet denselben Mechanismus
  (das beste Start-Token IST die Completion). Daneben: die Refine-Diagnose trägt jetzt die
  LLM-EIGENEN Wörter (outcome.tier3) — die Runde-5-Zeile druckte das Merge und machte damit den
  LLM-Beitrag unsichtbar (die pasteten „answer words=[den,denn,denen,…]“ waren reines Tier-1).
  Tests unverändert grün (2531, 0 Fehler — das Native-Interface ist unberührt); der Native-Build
  neu. Bump 1.5.28 → 1.5.29 (712 → 713). Die Geräterunde liest: das raw= ist jetzt die
  leerzeichen-verbundenen Alternativen, die ms= muss auf 200-400 ms landen, und das tier3Refine
  llm=[...] zeigt endlich, was das Refine-Modell sagt (die "Druckers"-Frage zur Tippanlaufzeit).

  Geräterunde 8 (714 → 1.5.31, History §676): der GARBAGE ECHO — das Nutzer-Log zeigte die
  Completion-Amplifikation: beim Tippen von Fragmenten ("dmm", "di'''", "ft'l'", "amgrf")
  vervollständigte das Modell den Müll treuherzig ("dmmk", "di'''nä", "ft'l'ft", "amgrössen") —
  der Completion-Parser präpendet blind das Input — und das Refinement-Gewicht beförderte das
  Echo auf den ERSTEN Leisten-Slot (das gemessene merged=[dmmk]: ein Müll-Chip füllte die ganze
  Leiste). DER COMPLETION GATE: der Orchestrator nimmt ein completionKnown-Prädikat (der Service
  verdrahtet den Dictionary-Store: isKnownWord + den Lowercase-Fallback für die
  unkapitalisierten Modell-Formen) und droppt jede Completion, die das Wörterbuch nicht besitzt,
  VOR dem Merge — eine unbekannte Completion ist das Modell, das Rauschen verstärkt, kein Wort
  vervollständigt. Die bekannten Kasus-Formen (türkischen/dritten/steckt/sinnlos) überleben und
  führen; der Müll stirbt (der dmm-Fall zeigt ohnehin die leere Tier-1-Liste — sauber leere
  Leiste statt Müll). Sprachunabhängig: das Gate fragt das Wörterbuch, keine Kasus-Tabelle.
  Ehrliche Nutzungs-Ecke: Kolloquial-Apostroph-Formen ("di'ne") sind selten Dict-Wörter und
  fallen mit. Tests: die Gate-Pins. Suite grün (2534 Tests, 0 Fehler); kein C++-Change. Bump
  1.5.30 → 1.5.31 (714 → 715). Die Geräterunde liest die tier3Refine llm=[...]-Zeilen: die
  Müll-Echos müssen weg, die Dict-bekannten Kasus-Formen führen.

  Geräterunde 7 (713 → 1.5.30, History §675): das Nutzerurteil zum Alternativen-Rollout „viel
  besser — die Next-Word-Chips sind viel besser geworden, und ich glaube, sie ist sogar etwas
  schneller da“ (der Schnelltipper-Zweifel bleibt), und die neue Schwäche war präzise: die
  Refine-Completions nach „Das Kabel des“ waren KASUS-MARKIERT („türkischen“, „dritten“,
  „kaufmännischen“ — deklinierte Formen, die Kasus-Kompetenz des Modells arbeitet), während die
  Wörterbuch-Chips Grundformen waren (Tod/Teil/Tag — im Genitiv-Slot falsch), und das Merge
  reihte die Kasus-Form hinter sie. DIE KASUS-VERDRÄNGUNG (der Nutzer-Call): das Refine-Merge
  gewichtet die Completion über das normalisierte Wörterbuch-Maximum (tier3Weight 1.25) — die
  Completion ist KONTEXT-KONDITIONIERT (das Modell sah den ganzen Satz), die
  Wörterbuch-Completions sind kontextfreie Grundformen; das C-06-Gate macht die Verdrängung
  sicher (das Modell spricht nur, wenn das Wörterbuch unsicher war). Die Nutzer-Einschätzung
  („das Wörterbuch muss die Kasus sauber katalogisieren“) ist in der Konstruktion beantwortet:
  die Wörterbuch-Qualität entscheidet nur, ob die Completion mit einem Dict-Eintrag
  ÜBEREINSTIMMT (gemerged, nicht-amber) oder allein steht (amber) — die Verdrängung hält in
  beiden Fällen, sprachunabhängig. Der Latenz-Knauf (der Schnelltipper-Zweifel):
  NEXT_WORD.numCandidates 10 → 4 — die Alternativen-Anzahl IST die variable Decode-Anzahl des
  Rollouts (ein Start-Decode je Kandidat; 10 Kandidaten maßen 643-883 ms), 4 landet die Chips
  im ~400-550-ms-Band. Ein Runde-7-Test-Fix en route: die Kandidatenzahl-Änderung enthüllte
  eine Parser-Blindheit — das Cap stoppte den Scan, BEVOR das Echo-Trigramm vollendet war; das
  Cap cappt jetzt nur die KANDIDATEN, der Trigramm-Scan läuft über die ganze Generierung.
  Tests: der Kasus-Verdrängungs-Pin, der Kandidatenzahl-Pin, der Cap-Blindheits-Pin. Suite grün
  (2532 Tests, 0 Fehler); kein C++-Change. Bump 1.5.29 → 1.5.30 (713 → 714). Die Geräterunde
  liest die tier3Refine llm=[...]/merged=[...]-Zeilen (der Kasus-Chip muss führen) und die
  ms=-Werte.

  Umsetzung M4 (2026-12-12): der Modell-Screen ist auf Qwen3 umgestellt - die gepinnte
  mradermacher-Q4_K_M-URL (auf HF nachverifiziert: 200 mit exakt 396,704,960 Bytes), EIN
  Download-Button (Call 1: der Befund-11-Zweitbutton und MODEL_URL_LARGE sind weg, die
  1.7B-Evaluation ist bewusst nach dem Release), die Import-Prüfung VOR der langen Kopie (GGUF-
  Magic auf den ersten Bytes + die Picker-Größe gegen die bewusst LOCKERE Floor von 104,857,600
  Bytes - sie verwirft nur Müll wie abgebrochene Downloads oder umbenannte Textdateien, nie einen
  legitimen Sibling-Quant; ein fehlender Größenbericht blockiert nie; falsche Datei =>
  der dedizierte Toast und nichts wird installiert), das automatische Alt-ONNX-Aufräumen beim
  Import (die Nutzer-Anforderung als Code: die ~273 MB / ~1,1 GiB liegen nie beside dem GGUF herum;
  die freigegebenen Bytes wandern in den dedizierten Erfolgs-Toast und die Log-Zeile), die
  Datei-Ebene umbenannt (MODEL_FILE = "model.gguf"; der alte Graph heißt LEGACY_MODEL_FILE
  "model.onnx" und ist streng entfernbare Reste), der Migrations-Hinweis auf der Status-Zeile,
  solange eine Alt-Datei neben fehlendem GGUF liegt. Die Text-Ehrlichkeit ×32: c06_model_intro +
  onboarding_model_body sagen ~378 MB und nennen das Qwen3-GGUF, der Intro trägt den
  ~0,5-GB-RAM-Satz, der Familien-Absatz in c06_model_details schreibt die Stammform-/POS-/
  Beugungs-Ableitung jetzt ehrlich der Listen-Heuristik zu (die Bedingung der Platzierungs-
  Entscheidung); drei neue Strings (falsche-Datei-Toast, Freigabe-Toast mit %1$s,
  Migrations-Hinweis), einer gelöscht (download_large), alle 32 Dateien byte-präzise per
  Skript (idempotent, CRLF erhalten, nur Absatz 3 von 6 berührt), der UiLocaleConsistencyTest-
  Vertrag grün. CREDITS.md: die Runtime-und-Modell-Sektion (llama.cpp v1.1.1 MIT als Quelle
  vendored; das Qwen3-GGUF von mradermacher, Apache-2.0 über die base_model-Kette,
  Nutzer-Download wie zuvor); Progress > Release Channels: derselbe Zusatz (die einzige
  Rezept-Änderung bleibt M1s gepinnter NDK). Tests: Tier3ModelFilesTest +4, Tier3ModelInstallerTest
  +3 (und der Storage-RoboTest auf die Konstante umgestellt). Volle Suite grün (Debug-Variante,
  2543 Tests, 0 Fehler). Geräte-Glance: 705 installieren, Migrations-Hinweis lesen, das
  378-MB-GGUF importieren, Freigabe-Toast sehen, beim nächsten Tastatur-Show den Llama-Provider
  beobachten - die Qwen3-Qualität gegen die ~1 s der ONNX-Ära stellen (die ms=/raw=-Zeilen).

  Umsetzung M5 (2026-12-12, auf den ausdrücklichen Nutzer-Call vorgezogen: „Entferne
  SmolLM2/ONNX komplett schon jetzt. Es funktionierte so schlecht, das ist nicht erhaltenswert" -
  die Gnadenlos-Lizenz des Plans wird sofort real): GELÖSCHT nach Import-Grep-Verifikation (ORT
  war alleiniger Nutzer der Tier-3; der M2-Provider-Tausch hatte jede externe Referenz schon
  geschnitten): OnnxCausalLmSession, OnnxTier3Provider, BpeTokenizer, Tier3TokenizerLoader,
  Tier3TokenizerParser, VocabJson, ByteLevel, Fp16 - ihre Tests (inkl. der Byte-Level/Fp16/Vocab-
  Pins derselben sterbenden Klassen), die Test-Only-Tokenizer-Golden-Ressourcen, die gebündelten
  Assets tier3/vocab.json + merges.txt (das GGUF trägt den Tokenizer) und die ORT-Abhängigkeit
  selbst samt Katalogeintrag (~20-MB-Klasse nativer Libs aus dem APK). ERHALTEN bewusst unangetastet
  (die formatagnostische Infrastruktur): Tier3ModelInstaller, Tier3ModelStorage, Tier3RuntimeState
  + ihre Tests, weiterhin im prediction/onnx-Paket (die optionale kosmetische Umbenennung bewusst
  übersprungen). R8: beide Keep-Regeln starben mit ihren Subjekten (ai.onnxruntime.** und die
  Befund-2-Regel für die shrink-fragile Pipeline - die Zerbrechlichkeit starb mit der Pipeline; die
  Überlebenden sind normal erreichbar und brauchen keine eigene Regel). Tier3ModelFiles verlor die
  ONNX-Asset-Konstanten. DER STARTUP-RECONCILE als Abschluss des Aufräumens: der erste Start des
  Service fegt das Slot-Verzeichnis per MAGIC - model.gguf und jede Datei mit GGUF-Signatur bleiben
  (nie Gewichte löschen), alles andere (der Alt-ONNX-Graph, ein verbliebenes .part) stirbt mit den
  freigegebenen Bytes in der Diagnose-Zeile, und ein veralteter Tier3RuntimeState-Eintrag wird
  geräumt - für die Installation, die NIE neu importiert hat, sterben die ~280 MiB / ~1,1 GiB beim
  ersten Start dieses Builds, der Provider-Bau findet nichts, und der Modell-Screen liest ehrlich
  „nicht eingerichtet" - kein halblebiger Alt-Zustand irgendwo. CREDITS.md: die SmolLM2-Tokenizer-
  Sektion (beschrieb die gelöschten Assets) flog mit derselben Hand. Volle Suite grün
  (Debug-Variante). Der erste Qwen3-F-Droid-Release fährt ohne jede ONNX-Spur.

- **D-658 [Feature Overview Refresh - die Übersichtsseite "Was AdaptKey alles kann" zieht nach: neun neue Einträge (Tastatur-Designs D-644, Feature-Hinweise D-559..D-566/619..D-628, Space-Update-Marker D-593..D-596, Paket-Versionen/-Qualität D-597..D-602, Emoji-Taste der untersten Reihe D-555, Sofort-Alt-Wisch Punkt/Komma D-632, Passwortfelder-Hygiene D-650, Uhrzeit-Chips D-657, Kasus-Motor der Mini-KI D-648/D-654) + fünf berichtigte Beschreibungen (f09 Layout-Follow D-615, f16 Qwen3 + Abschalt-Vermerk, f26 Glide-Knopf/Ziffern-Rückholung D-532/D-554, f32 Math-Seite auto-only D-635, f34 Gelerntes zieht mit D-646); der komplette Mini-LLM-Stand ist bewusst drin, obwohl der LLM-Verbrauch per §690 HARD-OFF fährt - f16 nennt die Abschaltung, der Kasus-Eintrag formuliert bedingt, die Reaktivierung braucht so keine zweite Katalogrunde] - IMPLEMENTIERT (2026-12-17, History §694): FeatureCatalog.kt (Kasus-Eintrag direkt neben f16, f40 bis f47 hinter f39), values/strings.xml per Hand, alle 31 Übersetzungsordner über das byte-level-Skript scratchpad/d658_strings.py (23 Änderungen je Datei); der erste Lauf steckte die Zugaben wegen des vor der Ersetzung berechneten Offsets mitten in fremde Zeilen - git-restore, zweiter Lauf in Text-Koordinaten, XML-/CRLF-Check über scratchpad/d658_verify_strings.py + UiLocaleConsistencyTest grün. Volle Suite grün (Debug-Variante, 2570 Tests, 0 Failures), assembleRelease grün; Gerätecheck folgt im nächsten Blick-APK.**

- **D-657 [Time Completion Chips - Uhrzeit-Chips aus bloßen Ziffernfolgen: tippt man eine drei-/vierstellige Zahl im Wertebereich (oder die Punkt-Schreibweise "08.25"), erscheint im Moment des letzten Tastenschlags - vor JEDEM Trennzeichen - ein tap-only-Chip, der den Run zu einer Uhrzeit umformatiert ("0825" -> "08:25 Uhr" + nacktes "08:25", "825" -> die volle 4-Chip-Matrix "8:25 Uhr"/"08:25 Uhr"/"8:25"/"08:25", strikte Bereichs-Prüfung 0-23/0-59 - "3516" bleibt chiplos); der nackte Chip ist universell in jeder Sprache (er spart nur den Doppelpunkt), der Suffix-Chip kommt nur hinzu, wo timeSuggestionWord eine Konvention belegt (V1: Deutsch, D-410 - der zweite Nutzer-Call 2026-12-17 übersteuert bewusst den ersten "generisch ohne Suffix"-Beschluss); nie Auto-Korrektur: nur angeboten, der Run committet exakt wie getippt, nichts wird gelernt] - RESOLVED, GERÄTE-BESTÄTIGT (2026-12-17, History §693): Befund - Ziffern bilden nie einen Composing-Span (führende Ziffer = Trennzeichen, D-40), sie committen einzeln unsichtbar an dem Gate, an dem bereits D-137/D-376 über die D-530 geteilte Lookback-Lesung hängen; der Trigger ist die dritte Schwester dort (synchron zum Tastenschlag, ein Regex, keine Store-Abfragen); die Composing-Span-Alternative wurde bewertet und abgelehnt (tiefer Eingriff ins Eingabe-Herzstück für null sichtbaren Unterschied - der Nutzerruf: "einfach halten, keine bestehenden Mechaniken anfassen"). Umsetzung: suggestion/TimeCompletion.kt (rein, mit Maximalitäts-Lookbehind gegen Ziffern/Punkt/Komma/Buchstaben-Nachbarn - "10825", "1.0825", "12,5021" lecken nichts), showTimeCompletionSuggestion als dritte Gate-Bedingung (Direkt-Push über setSuggestionBarItems, S-04-Resort-Runnable gekündigt; ein verspäteter Hintergrund-Pass kann nicht wischen - sein Abschluss ist an composing == input gebunden), die Kind-Typen TIME_COMPLETION/TIME_COMPLETION_BARE (nackt gedimmt ins Abfrage-Grau über die vorhandene kindTextColor-Mechanik; Amber bleibt LLM-vorbehalten, D-648), und der Tap-Zweig (deleteSurroundingText + commitText, die SignFlip-Form; A-07-Undo in der COMPOUND-Form - der Run wird beim Revert nie als Wort re-gelernt; der Tap leitet den Match frisch aus dem Lookback ab, die Arten sind bewusst nicht in STALE_BAR_WORD_KINDS). Feststellung zum Plan-Offenpunkt: die Ziffern der Nummern-/Taschenrechner-Seite sind KeyCode.CHAR und laufen über denselben Leading-Digit-Commit-Pfad - das Feature lebt auf beiden Oberflächen (Zahlen-Felder inklusive, offer-only). Tests: TimeCompletionTest +19. Volle Suite grün (Debug-Variante, 2570 Tests, 0 Fehler). Keine Settings, keine Strings, kein C++. Bump 1.5.45/730 fährt im eigenen Abschluss-Commit. Geräte-Runde des Nutzers steht aus (Plan `time-completion-chips.md`). Push fährt der Nutzer.

  **D-657-Nachbesserung (2026-12-17, erster Geräte-Fund vor der Abnahme): der bloße Direkt-Push wurde von
  den Commit-Echo-Renders (D-123 Reclaim/Shift-Arm-Renders + entprellter Reclaim-Render) aus dem leeren
  Controller-Zustand sofort wieder überbaut ("Bei guten Zahlen kommen leider keine Chips" - der D-137-Chip
  überlebt dieselben Renders, weil er im Controller-Zustand steht). Die Chips liegen jetzt im Feld
  timeCompletionItems und re-asserten sich über einen eigenen Takeover-Zweig in showSuggestions (die
  Feature-Tip-Form); geräumt in clearSuggestions()/refreshSuggestions-Eingang/Tap-Zweig; Feldwachen
  (Login/URL/noSuggestions/Passwort, D-650) und eine diag-Zeile (timeCompletion: tail/fired/chips) kommen
  dazu. Kein neuer Bump - derselbe unveröffentlichte 1.5.45-Slot; das Glance-APK fährt aus dem Fix-Commit.**

  **D-657-Nachbesserung 2 (2026-12-17, dieselbe Geräte-Fund-Runde): "1536" + Backspace ließ "15:36 Uhr"
  über dem dreistelligen "153" stehen - die Backspace-Wege werten den Lookback nicht neu aus, und ihre
  Renders behaupteten die Chips blind wieder. Die Takeover-Neubehauptung validiert jetzt jeden Render
  frisch gegen das Live-Dokument (nur ein identischer Chip-Satz überlebt, alles andere fällt in die
  ordentliche Pipeline durch - auch Caret-weg und G-02 abgedeckt); der Repeat-Hold bekommt einen
  validierten Render je Tick, und der Undo-Revert feuert den Trigger bei wiederhergestelltem Run erneut.
  Derselbe unveröffentlichte 1.5.45-Slot.**

  **D-657-Nachbesserung 3 (2026-12-17, dieselbe Geräte-Fund-Runde): der zweite Fix VERWARF einen
  abweichenden Zustand nur - "1536" -> Backspace -> "153" blieb chiplos, weil der Backspace das Gate
  (nur Ziffern-Commits) nie sieht. Die Takeover-Neubehauptung ist jetzt ein voller Abgleich: identischer
  Chip-Satz neu behauptet, anderes gültiges Run übernommen ("153" zeigt sofort die "1:53 Uhr"-Familie),
  kein Run verworfen. Repeat-Hold-Ticks profitieren mit (live Chips beim Durchlöschen). Derselbe
  unveröffentlichte 1.5.45-Slot.**

  GERÄTE-RUNDE (2026-12-17, 1.5.45/730): "Perfetto!" - der Nutzer bestätigt die Runde nach den drei
  gleichentagigen Geräte-Fund-Nachbesserungen (Echo-Render-Wisch, Stale-Chip bei Backspace, fehlende
  Übernahme des verkürzten Runs). Plan `time-completion-chips.md` nach done/ mit dem GESCHLOSSEN-Header
  (die chip-tap-rescue-Präzedenz). Docs-only - kein Bump; Push fährt der Nutzer.

- **D-656 [Touch-Zone Seed Gaps - der Tippzonen-Seed deckt jede Taste des Likelihood-Wettbewerbs: die
  Buchstabenseiten-Funktionstasten (⇧, ⌫, !?#, Emoji, ↵) ziehen in die seedbare Geometrie (die Leertaste
  bleibt draußen - sie resolved geometrisch zuerst, D-27), die Referenzstatistik bleibt über der CHAR-
  Untermenge gerechnet (jeder bestehende Seed byte-identisch), der Kalibrierungs-Screen schiebt denselben
  Apostroph-Modus/dieselbe Tipp-Sprache wie die Live-Tastatur, fehlende Seed-Stats werden live nachgefüllt
  (Bestandsinstallationen heilen ohne Reset), und die gelernte Varianz bekommt einen harten oberen Deckel
  bei 2x der eigenen Prior] - RESOLVED, GERÄTE-BESTÄTIGT (2026-12-17, History §692): der 2026-12-17-Report (die
  D-649-Folge): Backspace anfangs kaum auslösbar ("Ich hacke dann dauernd dort hin und nichts passiert"),
  fake-Tippfehler, die Nachbartasten bluten. Der Codebefund trägt den Nutzer-Verdacht exakt - das extreme
  Ausbluten beginnt im Initialzustand, nicht in der D-649-Konvergenz: drei Tasten standen strukturell
  ohne Seed da (die Apostroph-Taste, weil der Kalibrierungs-Screen nie Apostroph-Modus/Tipp-Sprache
  empfing; Backspace/Enter, weil charKeyGeometry() pauschal auf CHAR filtert), ein seedloser Kandidat
  tritt dem Wettbewerb mit enger Default-Gauß-Glocke gegen pattern-weite Nachbar-Glocken an und verliert
  die Entscheidungslinie innerhalb der eigenen Tastenbreite ab dem ersten Tap; jeder verfehlte Tap
  trainiert den GEWINNER (die Opfer-Taste bekommt nie Taps - die Rückfeder feuert nur im eigenen
  record()), und die Absorber-Taste inflatierte ihre gelernte Varianz ohne Obergrenze - der Verstärker.
  M1 seedGeometry() (char keys + SHIFT/DELETE/SYMBOL/EMOJI/ENTER; Referenzstatistik CHAR-subset, der Seed
  jeder bestehenden Taste byte-identisch), M2 die Kalibrierungs-Geometrie = Live-Geometrie
  (Apostroph-Modus + Tipp-Sprache + D-615-Layout-Follow), M3 fillMissingSeedStats (Nur-Lücken-Füllung on
  demand; gelernte Tasten nie angetastet; UNKNOWN füllt nichts), M4 VARIANCE_CEILING_FACTOR = 2.0 (die
  gelernte Varianz clampt an 2x Seed-Prior/geometrischen Default; die T-06-Ellipse liest über
  effectiveVariances dieselbe Clamp-Logik wie resolve). Der Nutzer-Nachfragen-Addendum Punkt/Komma: beide
  seit D-68 immer geseedet, aber D-235-knappe Seeds gegen ungeseedete breite Default-Nachbarn (!?# links
  am Komma, ↵ rechts am Punkt) - dieselbe Regel deckt beide. Der bewertete und verworfene
  Record-Gate-Entwurf (Taps tief im Rect eines anderen Keys nicht trainieren) hungert echtes Schreib-Bias
  aus. Tests: PatternSeedTest +3, OffsetModelTest +6 (Deckel, Floor, Nachfüllung, Resolve-Kontrast).
  Volle Suite grün (Debug-Variante, 2551 Tests, 0 Fehler). Keine Settings, keine Strings, kein C++.
  Bump 1.5.44/729 fährt im eigenen Abschluss-Commit. Geräte-Runde des Nutzers steht aus (Plan
  `touch-zone-seed-gaps.md` §5: Seed frisch/Reset - T-06 zeigt Ellipse + Ring für ⌫/↵/Apostroph, das
  Gehacke auf Backspace löst ab dem ersten Tap aus, m/Apostroph bleiben normal bedienbar, Bestands-
  installation ohne Reset: die Blutung wächst nicht weiter, die Heilung läuft). Push fährt der Nutzer.

GERÄTE-RUNDE (2026-12-17, 1.5.44/729): „Die neuen Zonen sehen sehr gut aus.“ - der Nutzer schließt
die Runde ab, die §5-Checkliste des Plans ist damit all-clear; der Plan `touch-zone-seed-gaps.md`
wandert nach done/ mit dem GESCHLOSSEN-Header (History §692 trägt das datierte Addendum).
Docs-only - kein Code, kein Bump; Push fährt der Nutzer.

- **D-655 [Chip Tap Smear Rescue - die Vorschlagsleiste bekommt die Smear-Philosophie des Tastenkörpers:
  jede Bar-Claim (G-04/D-247 Papierkorb-Zug, D-488/D-606 Reject, D-144 Dismiss) und der native
  Horizontal-Scroll gaten jetzt an der 44-dp-Richtungsgrenze (die Welt des per-key-Floors, D-631/D-632)
  statt am System-Touch-Slop (~8 dp), und ein Release unter dem Floor, das auf einem Chip anfing,
  synthetisiert die Annahme - die ReleaseTap-Spiegelung der Leiste; die bewussten Gesten behalten ihre
  exakten Arm/Confirm-Schwellen (48/96/110 dp), der dokumentierte D-488-Tap-Fallback unter der
  Reject-Arm-Schwelle wird repariert, barDown/barClaim/barTap-Zeilen (D-631-Stil, Tag AdaptKeyTouch)
  machen verpasste Chip-Taps beweisbar] - RESOLVED, GERÄTE-BESTÄTIGT (2026-12-17, History §691): der 2026-12-14-Log
  (die Chip-Annahme "Irgeny" -> "Irgend" hinterließ NULL Touch-Spuren - die Leiste war ein Blinder
  Fleck) trug den Klassenbeweis: derselbe 44/43-px-Diagonal-Smear, den der Tastenkörper still als Tap
  rettete, tötete auf einem Chip die Annahme lautlos. Der Codebefund schärfte die Mechanik: JEDE
  Claim griff am Touch-Slop (~21 px auf dem Gerät), tötete damit den Chip-Klick und committed bei
  Release unter der eigenen Arm-Schwelle NICHTS - plus der interception-freie Todespfad (Finger
  verlässt Chip-Bounds + Slop, die Press stirbt, niemand besitzt das Release). Fenster: 21-115 px
  Smear = auf dem Chip tot, auf der Taste Tap - die ~5x-Asymmetrie hinter "vermeintlich einen Chip
  angenommen". Die Umsetzung: der Floor als Claim-Niveau für alle drei Claims + den Background-Fallback,
  unter dem Floor returniert der Intercept FALSE ohne super (kein Mikro-Scroll, der D-64-Race-Sinn
  bleibt - ab dem Floor laufen die vertikalen Claims vor super), und die Rescue: dispatch-seitig wird
  der Chip unter der DOWN-Position gemerkt, das Release entscheidet gepostet HINTER View's gepostetem
  mPerformClick (der erste Synchron-Versuch flog der bestehenden ChipReuse-Suite um die Ohren -
  Doppel-Annahme bei jedem plainen Tap, View postet den Klick, er ist kein synchroner Code), mit
  Generations-Token gegen das schnelle Doppel-Tap-Fenster; Urteile clicked/claim_owned/pointer_lost/
  over_floor/item_changed/rescued, GENAU eine Annahme je Tap; der Tag+Parent-Check hält den
  setItems-touchActive-Vertrag (Chips-Austausch mid-gesture blockt die Rescue, Same-Item-Refresh
  erhält sie). Neue Robo-Suite SuggestionBarTapRescueRoboTest (11 Pins: beide Rescue-Pfade, der
  No-Double-Fire-Tap, der über-Floor-Flick, Trash/Dismiss unverändert, der reparierte D-488-Fallback,
  der D-495-Tötungsfall, beide Mid-Gesture-Refresh-Fälle, der Verbatim-Chip). Volle Suite grün
  (Debug-Variante). Keine Settings, keine Strings, kein C++. Bump 1.5.43/728 fährt im eigenen
  Abschluss-Commit. Geräte-Runde des Nutzers steht aus (Plan `chip-tap-rescue.md` §6-Checkliste:
  normale Taps wie gehabt, das gemeldete Smear-Repro hält jetzt, die bewussten Gesten unverändert,
  der horizontale Scroll startet erst nach ~44 dp - gewollte Deadzone, die barDown/barClaim/barTap-
  Zeilen begleiten einen etwaigen Rest-Repro). Push fährt der Nutzer.

GERÄTE-RUNDE (2026-12-17, 1.5.43/728): 'Einwandfrei!' - der Nutzer schließt die Runde ab, die
§6-Checkliste des Plans ist damit all-clear und keine Rest-Repro-barTap-Zeilen kommen zurück;
der Plan `chip-tap-rescue.md` wandert nach done/ (History §691 trägt das datierte Addendum).
Docs-only - kein Code, kein Bump; Push fährt der Nutzer.



- **D-654 [Qwen3 Casus Engine - das Wortende geht LLM-frei (tier-1 besitzt die Leiste sofort), das LLM
  wird der KASUS-MOTOR: es bekommt exakt die gelieferten Kandidaten (geschlossene Welt, erfindet
  nichts) und liefert sie im Satz-Kasus progressiv zurück ("Das ist das Werk des Teufel" ->
  "Teufels"; der leere Kopf = der No-op), das Amber markiert den DIFF-ANTEIL des korrigierten Chips,
  die Compose-Completion bleibt wie shipped (Gate + Kasus-Verdrängung), der Satzanfang gibt nie
  Bigramm-Zeilen aus (die D-651-Legacy-Zeilen werden Output-seitig unterdrückt); die freien
  Next-Word-Chips sind GESTRICHEN] - M1 GEMESSEN (2026-12-14, History §679, der §669-Diskurs: kein
  Code vor der Messung): llama-server /completion, greedy, die exakte Telefon-Datei Q4_K_M, 4
  Threads, 56 Frames über vier Pässe (das Mess-Skript `scratchpad/casus_m1_verify.py`, die TSVs in
  `scratchpad/casus_m1_qwen3*.tsv`), der Frame = Aktivezeile + " " + Kandidat, der Kopf = der
  führende Buchstabenlauf der greedy-Fortsetzung (leer = No-op). DIE TABELLE: die NO-OP-KLASSE
  24/24 SAUBER (jede korrekte Form liest als leerer Kopf - Teufels/Hauses/Geldes/Buches/den Teufel/
  dem Mann/mit den Kindern/am Dienstag... - NULL Fehlfeuer, die Sicherheitseigenschaft); die
  KORREKTUR-KLASSE 8/31 echte Kasus (26%): Kind/Tod/Kabel/Geld/Buch/Land/Wort/Mond -> -es/-s, die
  einsilbige Genitiv-Klasse feuert zuverlässig (exakt die Runde-7-Falschklasse Tod/Teil/Tag); die
  KOMPOSITUM-KLASSE 10/31 (32%) - das Modell vollendet statt zu beugen (Reißverschluss->"brett",
  Tag->"esschirms", Vater->"lands", Staat->"ssystems"...) mit Köpfen ab 4 Buchstaben ->
  **MECHANIK-PARAMETER: die Kopf-Kappe liegt bei 3 Buchstaben** (alle deutschen Kasusendungen
  -s/-es/-n/-en/-e/-er/-ern passen, die Komposita starten bei 4 - die Kappe tötet 10/10 Komposita
  und hält 8/8 echte Korrekturen); die NO-FIRE-KLASSE 13/31 (42%) - das Modell AKZEPTIERT den
  Kandidaten (die Null-s-Genitive "des Teufel/Haus/Auto/Klavier/Drucker", der Dativ-Plural "mit den
  Kinder" ohne -n) - **das KOPFBEISPIEL DES PLANS ("des Teufel" -> "Teufels") FEUERT NICHT** (der
  Null-s-Genitiv ist belegtes Deutsch; greedy wählt die Satz-Fortsetzung ", der sich in der Nacht
  ..."); die PROBEN: der überflektierte Kandidat ("dem Mannes") erzeugt ein Kompositum
  ("Manneshaus", stirbt an der Kappe - die Kopfergel ist append-only, dokumentierte Grenze), die
  D-651-Satzanfangs-Formen produzieren Beliebiges ("! Ich hatte...", ein ENGLISCHES "'s disease is
  caused by...") - das §3.3-Inflektions-Verbot am Satzanfang ist bestätigt nötig. Timing ~140-170 ms
  je Frame (Prefill + 1-2 Decode-Tokens; die Telefon-Projektion bleibt die Plan-Schätzung 200-300 ms
  je Kandidat). DER URTEIL: QUALIFIZIERTES GO für M3 - sicher (24/24 No-ops sauber, kein Chip bricht,
  die Komposita sterben an der Kappe) und eine echte Klasse korrigierend; die Reichweite ist ehrlich
  (~26% der Falsch-Form-Frames feuern, die Kopfklasse nicht) - der Nutzer entscheidet über diese
  Reichweite vor dem M3-Code; M2 (das Next-Word-Drop + die Satzanfangs-Unterdrückung, eigener Bump
  1.5.32/716) ist entschieden und fährt unabhängig. Das Gate der korrigierten Form (completionKnown
  über candidate+head?) reitet die M3-Offenen-Calls. Docs-only - kein Code, kein Bump; Push fährt der
  Nutzer. **M2 IMPLEMENTIERT (2026-12-14, History §680): das Next-Word-Drop + die Satzanfangs-Output-
  Unterdrückung - das Wortende ist ab jetzt PURE TIER-1 (die gelernten Bigramme/Trigramme +
  Wörterbuch stehen sofort, NULL LLM-Decodes, nichts asynchrones feuert). Der INERT-MASCHINEN-
  CALL ist per Codeform entschieden = ENTFERNEN (der unreleased-Status-Präzedenz der
  qwen3-model-transfer-M5-Räumung): dispatchTier3NextWordRequest/applyTier3NextWordOutcome weg
  (die Wortende-Stelle trägt die dokumentierte drop-Diagnosezeile), der Parser + Echo/Loop-Filter +
  deren Tests + der Tier3NextWordAnswer-Träger gelöscht, die Provider-Naht verlor predictNextWord,
  Tier3Decoding.NEXT_WORD weg, die Sequence-Variable und der D-641-Amber-Next-Word-Tip (Id +
  Arming-Stelle + Test) tot mit dem Pfad - **die Wortende-Leiste mit null LLM-Wörtern ist jetzt
  STRUKTURELL** (kein Codepfad kann sie beisteuern). Bewusst GEHALTEN, je mit Grund: der
  Prompt-Builder (der Prime baut die Wortende-Fensterform durch ihn - die Konstruktions-Parität
  mit den Refine-Appends), der Next-Word-Executor (der Prime reitet ihn, M3s progressive
  Inflektions-Schleife wird), der Confidence-Getter (M3s Diagnostik), das
  d641_llm_nextword_suggestions-Setting (bewusst inert zwischen den M2- und M3-Bumps - die
  Inflektion verdrahtet sich hinter denselben Key), die Strings unangetastet. DIE
  SATZANFANGS-UNTERDRÜCKUNG: nextWordSuggestions trägt das atSentenceStart-Flag
  (der Interface-Default hält jede Call-Stelle kompilierend) - der Provider antwortet eine
  leere Liste VOR jeder Store-Abfrage, die D-651-Legacy-Zeilen können an einem Satzanfang nie
  mehr aufsurfen; der Service leitet das Flag aus derselben live-SentenceBoundary-Ableitung, die
  der D-651-Schnitt und das Auto-Cap-Armen stellen (sentenceStartBefore, nur gerechnet, wenn ein
  nicht-null previousWord noch Zeilen tragen könnte - die strukturelle Garantie hinter der
  D-651-Buchhaltung), mit der sentenceStartSuppressed-Diagnosezeile. Tests: der Parser-Test mit
  seinem Subjekt gelöscht; der Provider-Test verlor die zehn Next-Word-Pins (die
  Fenster-/Guard-Verträge bleiben rein gepinnt - Tier3NextWordPromptTest gewann den
  Default-256-Cap-Pin und den Fresh-line-collapses-to-empty-Pin); der FeatureTipsTest-Store-Key-Pin
  behauptet die entfernte Id ist weg (Enum-Schrumpf + Test-Pins im selben Commit, die D-619-
  Lektion); der Satzanfangs-Pin auf dem Provider. Volle Suite grün (Debug-Variante, 2499 Tests,
  0 Fehler - die Zahl sinkt mit den toten Pins). Keine C++-Änderung. Der Bump reitet seinen
  eigenen Abschluss-Commit (1.5.32/716). Die Geräterunde liest: die tier3NextWord dropped=-
  Zeile an jedem Wortende (keine request-Zeilen, kein ms=/raw=), die
  sentenceStartSuppressed-Zeile, wo ein nicht-null previousWord auf eine Grenze trifft, die
  Wortende-Leiste pure tier-1 (sofort) und der Satzanfang ohne jede Bigramm-Zeile. Push fährt der
  Nutzer.** **M3+M4 IMPLEMENTIERT (2026-12-14, History §681; der Nutzer-Go kam auf die M1-Reach:
  "Ja, M3 bauen"): DIE INFLEKTIONS-ENGINE reitet die BESTEHENDE Refine-Naht (kein neuer
  Provider-Task - predict(Tier3Request(input=Kandidat, sentence=Frame)), der Completion-Parser
  assembliert Kandidat+Kopf): die gelieferten tier-1-Kandidaten wandern der Reihe nach durchs
  Modell (die geschlossene Welt), jeder in die Aktivezeile gespleißt (das Frame = satzaligniertes
  + guard-kollabiertes Fenster + Kandidat, OHNE abschließendes Leerzeichen - die Ġ-Regel), und
  die korrigierte Form ersetzt den stehenden Chip progressiv - eine Korrektur je Round-Trip, die
  Rangordnung, je eigene Latenz (~200-300 ms auf dem Telefon). Die Basis-Chips stehen
  unabhängig davon - die Korrekturen sind der Pausierer-Prämie; der Schnelltipper sieht nur die
  sofortige tier-1-Leiste. DIE PURE POLICY (Tier3Inflection) trägt die M1-Zahlen als Konstanten:
  die Kopfregel (der führende Buchstabenlauf = die Korrektur, der leere Kopf = der No-op), die
  KOPF-KAPPE 3 (alle deutschen Kasusendungen passen, jede gemessene Kompositum-Fehlzündung
  startet bei 4 - die Kappe tötet 10/10 Komposita, hält 8/8 echte Korrekturen), die
  KANDIDATEN-KAPPE 4 in der Rangordnung (der Offen-Call-2-Beschluss: 4 Kandidaten à ~2-3 Decodes
  bleiben im ~12-Decode-Budget des Wortendes bei der Runde-7-Latenzband). Das korrigierte Wort
  fährt bewusst OHNE Wörterbuch-Gate (der Open-Call-Beschluss: der Witz ist, dass die
  Wörterbuch-Grundform im Slot falsch ist - das Kasuswissen des Modells ist der Wert, das Amber
  macht die Korrektur sichtbar, der Tap-Commit ist bewusst; ein completionKnown-Gate würde die
  Mechanik aushungern, die gebeugte Teufels/Todes-Klasse ist weitgehend kein Dict-Eintrag).
  Die Schleife reitet den Next-Word-Executor (mit dem Prime serialisiert) hinter der
  "latest word end wins"-Sequenz (inflectionRequestSeq, geprüft vor JEDEM Decode UND Apply -
  ein neueres Wortende oder ein Caret-Sprung tötet den Lauf gratis), jede gefeuerte Korrektur
  landet hinter dem vollen Frische-Set auf dem Haupt-Thread (Sequenz aktuell, Composing leer,
  dasselbe previousWord - der Stale-Tod), und der Fresh-Line-Moment stirbt ohne Sync. DIE
  GATES: echtes Backend, C-06 aktiv, das Wortende-LLM-Setting an (der d641-Key - die Inflektion
  verdrahtet sich hinter das durch den M2-Bump bewusst inerte Setting), kein
  Batteriesparmodus (frisch je Dispatch), nie ein Passwortfeld (D-650), der Crash-Guard,
  nicht-null previousWord, KEIN Satzanfang (der Kasus des Satz-Erstworts ist unbestimmbar -
  Plan-§3.3; die M1-Tabelle maß Beliebiges dort). DIE DIAGNOSEZEILEN:
  inflect=[original->corrected] / noop=[Wort] / cap=[Wort->Completion] je Kandidat - das
  Verifikationsinstrument der Geräterunde. DIE AMBER-DIFF (M4): der korrigierte Chip rendert
  exakt den DIFFERENZ-ANTEIL amber (der Nutzer-Kompromiss: die Korrektur soll SICHTBAR sein,
  die Markierung ehrlich darüber, was das LLM wirklich änderte) - die D-648-Semantik erweitert
  sich von "LLM-only Wort" zu "LLM-geänderter Anteil" (die Dict-Chip-mit-LLM-Korrektur-Schwanz
  ist die neue Klasse). Der Kanal: DisplayItem trägt den nur-render-
  llmDiffStart neben fromLlm (Suggestion bleibt origin-frei, D-624); das Marking gewann die
  Corrections-Map (korrigierte Fläche -> die ursprüngliche Fenster-Fläche), das pure diffStart
  rechnet die gemeinsame Präfix-Länge ("Teufel"->"Teufels" = 6, "Kabel"->"Kabels" = 5); ein
  markierter Eintrag OHNE Korrektur (die Refine-LLM-only-Wörter) oder ohne gemeinsamen Präfix
  (eine Voll-Ersetzung) bleibt ganz-Chip-Amber. Das Rendering: bindChip baut einen
  SpannableString - der Dict-Präfix rendert die ordentliche Kind-Palette (bewusst NICHT
  chipTextColor, deren fromLlm-Zweig den ganzen Chip ambern würde - der Präfix ist das
  Wörterbuch-Wort), der korrigierte Schwanz das D-648-Amber; der applySkin-Re-Tint geht durchs
  volle Bind, sodass ein angezeigter Diff-Chip seinen Span mit den Farben des neuen Skins
  neu baut. Der Service hält die Corrections-Map neben dem Amber-Set, geräumt an jeder
  Reset-Stelle. Tests: die Tier3InflectionTest-Pins + die Tier3OriginMarkingTest-/
  SuggestionBarAmberRoboTest-Pins (die Diff-Berechnung, die Voll-Ersetzungs-Klasse, der
  korrigierte Chip mit seinem Diff-Start neben dem Amber-Flag, das Rendern: exakt der
  Differenz-Anteil amber mit dem span-freien unmarkierten Nachbarn, das In-Place-Rebinding
  plain -> korrigiert -> plain, der ganze-Amber-Chip ohne Teil-Span, der Skin-Wechsel-Rebuild).
  Volle Suite grün (Debug-Variante, 2519 Tests, 0 Fehler); keine C++-Änderung. Der Bump
  1.5.32 -> 1.5.33 (716 -> 717) reitet seinen eigenen Abschluss-Commit - M3+M4 sind die
  Casus-Engine-Features, ein Bump je Plan. Die Geräterunde liest die tier3Inflection-Zeilen
  (request/inflect/noop/cap/skip): die Korrekturen müssen progressiv hinter den stehenden
  Basis-Chips landen, das Amber muss exakt den korrigierten Schwanz zeigen, der Satzanfang
  darf nie inflektieren, und die Batteriespar-Pause muss die Schleile gate-en. Push fährt der
  Nutzer.** **GERÄTERUNDE 2 (1.5.33/717, das Nutzer-Log - beides PIPELINE-BUGS, die das M1-Desktop-
  Protokoll nicht zeigen konnte) + die VERDRÄNGUNG + M5 + die Vorgängerplan-Streichung (2026-12-14,
  History §682): DER WANDERNDE MÜLL war der APPLY-BUG - jeder Apply baute die Leiste aus der
  unveränderten Original-Liste neu und wischte die Vorgänger-Korrekturen weg (das Log: inflect=
  [Ende->Endedes] landet auf Rang 1, der NÄCHSTE Apply zeigt [Ende, Main, bestenin, ...] -
  "Endedes" revertiert; dann "besten" ebenso) - der Müll schien von Chip zu Chip zu wandern, dabei
  erschien jede Korrektur und wurde vom Nachfolger gelöscht. FIX: der Walk akkumuliert seinen
  Zustand auf seinem Thread (die promoted-Formen, die gefeuerten Korrekturen, die gefallenen
  Basiswörter) und jeder Apply postet einen UNVERÄNDERLICHEN SNAPSHOT, der den vollen akkumulierten
  Zustand rendert. DER GARBAGE-KOPF war der Ġ-SPACE-BUG im nativen Rollout: predictNextWords
  STRIPTE das führende Leerzeichen des Startstücks (der Bare-Word-Vertrag des Next-Word-Parsers -
  tot seit M2) - am Wortgrenzen-Rand kommt das neue Satzwort Ġ-präfixiert (" des"), gestrippt
  klebte der Completion-Parser es als Kopf an: "Wir treffen uns am Ende" -> "Endedes", "besten" ->
  "bestenin", "Anfang" -> "Anfangder", "Jahres" -> "Jahresund", "Landes" -> "Landesist" (jeder Kopf
  ein echtes Satzwort des Modells, minus Leerzeichen). Die M1-Messung sah die Klasse nie, weil
  llama-server das Leerzeichen HÄLT (24/24 saubere No-ops) - das Telefon wich genau dort ab. FIX:
  die Engine hält das führende Leerzeichen im Rückgabewort (der Wort-Erweiterungs-Index liest
  weiter den gestrippten Body) - die Kopfregel sieht am Gerät die wahre Fortsetzungsform: führendes
  Leerzeichen = neues Wort = der No-op (der Chip bleibt), nackter Buchstabenkopf = das Wort
  läuft weiter = die Korrektur. Die Kompositum-Klasse starb schon an der 3-Buchstaben-Kappe.
  DER DICT-GATE (der Nutzer-Call, die M1-No-Gate-Entscheidung revidierend): das korrigierte Wort
  muss ein Wörterbuchwort sein (isKnownWord + der Lowercase-Fallback - die Runde-8-Form); das
  Kasuswissen des Modells liefert die FORM, das Wörterbuch entscheidet, was ein Wort ist; ein
  Müll-Kopf, den die Kappe nicht fängt, stirbt, wenn das Wörterbuch das Ergebnis nicht besitzt
  (die Diagnose garbage=[original->corrected]). DIE KASUS-VERDRÄNGUNG (der Nutzer-Vorschlag,
  wörtlich: "wir sortieren die laut LLM kasus-korrekten Formen nach vorne, egal, ob
  LLM-vervollständigt oder bereits tier1-beigesteuert"): der Walk deckt die ANGEZEIGTE
  Kandidatenmenge ab (die CANDIDATE_CAP 4 entfällt - die Verdrängung braucht die hinteren Ränge;
  das Decode-Budget wächst auf den akzeptierten Akku-Trade), und BEIDE Verdict-Klassen fördern
  ihre Form: die gefeuerte Korrektur mit dict-bekanntem korrigiertem Wort UND der No-op-bestätigte
  Kandidat. Die promoted-Formen rendern mit dem Verdrängungs-Score (windowMax * 1.25 - walkIndex *
  windowMax * 0.01 - das Compose-tier3Weight-1.25-Präzedenz, fallend je Walk-Ordnung); der
  Score-Sort des Controllers floatet sie vor die Unbestätigten (die Cap-Toten und der Müll bleiben
  unbestätigt und sinken); die Extras' Maximal-Score übertrifft die Verdrängung weiter (S-08
  intakt). Die gefeuerten Basiswörter verlassen die Leiste; die promoted-Formen dedupe
  case-insensitiv - die korrigierte Form, die einer schon gelieferten Flexion entspricht ("bereits
  tier1-beigesteuert"), führt EINMAL. Das Amber reitet nur die FIRES: eine korrigierte Fläche, die
  das tier-1-Fenster nicht bot, ist die D-648-LLM-only-Klasse (der M4-Diff-Anteil); eine korrigierte
  Form, die das Fenster schon trug, bleibt ungefärbt - die Nutzer-Lesung ("Amber nie etwas... das
  dict ist ja schon auf hohem Niveau" - plausibel). M5 GEBAUT (der Nutzer: "Dann bitte bauen"): die
  Präfix-Klausel des Completion-Gates - eine Completion überlebt, wenn das fertige Wort dict-bekannt
  ODER das getippte Fragment selbst ein Wörterbuch-Präfix ist (unigramsByPrefix(lowercase, 1)
  nicht-leer); "Künstl" -> "Künstlerin" öffnet wieder, die Pure-Noise-Fragmente bleiben tot; die
  Klausel ist input-abhängig, eine Store-Abfrage je Request; das fragmentIsDictPrefix-Prädikat
  (Default false hält das Known-only-Gate). llm-casus-next-word.md ENTFÄLLT ERSATZLOS (der Nutzer:
  "Wir haben ja erarbeitet, dass das zwecklos ist") - die Supersession-Notizen reiten Spec §52/§53
  (§53 trägt das SUPERSEDED-Banner; die Settled-Behavior-Spec-Sektion reitet die Geräte-Abnahme)
  und die Topics-D-648-Zeile. Tests: die M5-Pins (die Real-Word-Präfix-Fragment-Completion
  überlebt und führt; das Pure-Noise-Fragment hält das Known-only-Gate; die Klausel ist
  input-abhängig); der Inflektionstest verliert den CANDIDATE_CAP-Pin. Volle Suite grün
  (2522 Tests, 0 Fehler). DER NATIVE BUILD BAUT NEU (der C++-Ġ-Fix). Bumps: M5 1.5.34/718, die
  Geräterunde 2 1.5.35/719, jeder eigener Abschluss-Commit. Die Geräterunde liest die
  tier3Inflection-Zeilen: die Müll-Köpfe müssen WEG (die No-ops lesen jetzt, wo der Junk klebte),
  die promoted-Formen müssen in Walk-Ordnung führen, die Korrekturen müssen bleiben (kein Revert
  mehr), und die Verdrängung muss die kasus-korrekten Formen vor die Unbestätigten floaten. Push
  fährt der Nutzer.** **GERÄTERUNDE 3 (1.5.35/719, das zweite Nutzer-Log + "Das überzeugt mich noch
  nicht", History §683): die Runde-2-Verdrängung war in allen drei beobachteten Fällen
  widerlegt - (1) am Wortende förderte der Walk sieben No-ops in Walk-Ordnung (unsichtbar: die
  Walk-Ordnung IST die Rang-Ordnung) und der einzige sichtbare Effekt war SCHÄDLICH: "Landes"
  (Rang 1, ein völlig korrekter Genitiv) SANK auf den letzten Rang, weil das Modell mit einem
  Kompositum antwortete ("Landesministeriums") - ein Cap-Tod ist das Modell, das den Chip als
  Kompositum-ANFANG liest, keine Kasus-Einwendung, und die Runde-2-Form stufte ihn als
  "unbestätigt" herab. (2) "Das ist das Werk des Teu" - die kasus-korrekte Completion ("Teufels",
  Rang 5 der frequenz-geordneten Dict-Completions) sortierte nicht nach vorn: die Inflektion läuft
  nur am Wortende, nie beim Tippen - der Compose-Mode-Fall, den Plan-§3.2 geparkt hatte (Offener
  Call 3), ist das eigentliche Ziel - HINEINGEZOGEN. (3) "Ich kaufe einen " - alles No-ops, nichts
  bewegte sich; die Chips sind grammatisch fein, ihre Unhilflichkeit ist die Semantik-Grenze des
  Modells (die Klasse des "Torsos"-Falls: kasus-richtig, semantisch willkürlich). DIE
  DESIGN-KORREKTUR: der No-op-Kopf trägt KEINE Kasus-Aussage - das Modell akzeptiert auch falsche
  Formen (die M1-Miss-Klasse); die EINE aussagekräftige Verdict ist das FEUER (das Modell
  beanstandet die gelieferte Form aktiv). DER WORTENDE-WALK REVERTIERT zu Feuer-fürderung durch
  den MERGE: eine gefeuerte, dict-bekannte Korrektur fördert ihre korrigierte Form in die
  führenden Slots via SuggestionMerger.merge (die Compose-tier3Weight-1.25-Präzedenz; die
  promoted-Confidenzen fallen je Walk-Ordnung, sodass jede geförderte Form über das normalisierte
  Fenster-Maximum landet); die Unbestätigten BEHALTEN ihre gelieferten Ränge - "Landes" bleibt
  Rang 1. Die Korrekturen akkumulieren und jeder Apply re-merged die UNVERÄNDERTE Liste mit den
  akkumulierten promoted-Formen (der Migrating-Junk-Fix bleibt tot). Die gefeuerten Basiswörter
  bleiben hinter ihren korrigierten Formen (gültige Alternativ-Chips, kein Slot-Churn). Das Amber
  reitet nur die Feuer (eine korrigierte Form, die das Fenster schon trug, bleibt ungefärbt). DER
  COMPOSE-MODE-CASUS-WALK (Plan-§3.2 hineingezogen - der Offene Call 3, der "des Teu"-Bericht):
  während der Nutzer mid-word PAUSIERT (ein 300-ms-Debounce, vom nächsten Tastenschlag gekillt -
  ein Schnelltipper sieht ihn nie, die Pausierer-Prämie), wandern die angezeigten Completions
  durchs Modell, je in die Aktivezeile AN STELLE DES COMPOSING-FRAGMENTS gespleißt
  (Tier3Inflection.frame auf dem Vor-Fragment-Kontext - derselbe Builder wie am Wortende; die
  Satzanfangs- und Fresh-line-Tode reiten ihn automatisch), durch die BESTEHENDE Refine-Naht. Das
  Förder-Signal ist nur das Feuer: "Das ist das Werk des Teu" + [TEU, Teuer, ..., Teufel, Teufels,
  ...] - das Modell feuert auf "Teufel" ("s"), "Teufels" (dict-besessen - das Dict lieferte sie
  als Completion) führt die Tipp-Leiste an. Der Apply reitet den EIGENEN Beat des Refines
  (applyTier3Outcome: die tier3Weight-Verdrängung, die D-648-Amber-Ableitung, die
  Render-Invarianten, der §6-Kapitalisierungs-Vorschlag erhalten); der eigene Tier-3-Beitrag des
  Refines für den Token reitet den Merge neben den Walk-promoted-Formen (keine Quelle kann die
  andere wischen - der Merge kombiniert je Wort). Die C-06-Aktivierung ist das eigene Gate des
  Refines (der Walk spricht nur, wenn der Refine spräche); Batteriespar, Passwortfeld und
  Crash-Guard vollenden den Satz. Ein Tastenschlag während des Walks killt ihn gratis (die
  Compose-Walk-Sequenz und die Composing-Token-Prüfung). Tests: volle Suite grün (2522 Tests, 0
  Fehler); der Compose-Walk ist Service-Glue (die No-Service-Harness-Konvention) - die puren
  Teile (Tier3Inflection, SuggestionMerger, Tier3OriginMarking) bleiben gepinnt. Der native Build
  unverändert. Bump 1.5.36/720 reitet seinen eigenen Abschluss-Commit. Die Geräterunde liest
  tier3Inflection (das Wortende: Feuer fördern, No-ops/Caps ändern nichts,
  "Landes"-Klasse-Chips behalten ihren Rang) und die neuen tier3ComposeWalk-Zeilen (der
  Pausen-Walk: die gefeuerten Korrekturen müssen die Tipp-Leiste anführen - der "des Teu"-Fall
  muss Teufels zuerst zeigen). Push fährt der Nutzer.** **DER PROMOTION-FREQUENZ-FLOOR (der
  "Torsos-Rettungsanker", der Nutzer-Call, History §684): die Nach-vorne-Sortierung greift nur für
  dictionary-relevante Formen - die kalibrierte Schwelle misst die echte deutsche dict.tsv
  (2026-12-14): die Fail-Klasse (Torsos 12, Kabels 22, Torso 33) liegt unter der Schwelle, die
  legitimen Kasus-Korrekturen (Professors 51, Teufels 78, Gartens 106, Mondes 298, Kindes 351,
  Tages 516, Wortes 619, Landes 5729) über ihr - **DER FLOOR IST 50** (über dem Fail-Klassen-Max
  33, unter dem Gut-Klassen-Min 51), gelesen auf der PROMOTIERTEN Fläche selbst (das, was die
  Leiste anführen würde - ihre eigene Relevanz ist genau, was die Schwelle misst), mit dem
  Lowercase-Fallback des Gates. Beide Walks (Wortende + Compose-Pause) verlangen correctedKnown
  UND casusFormFrequency >= Tier3Inflection.PROMOTION_FREQUENCY_FLOOR; eine dict-bekannte Form
  unter der Schwelle ist der neue FLOOR-Verdict - der Chip bleibt wie geliefert, die Diagnosezeile
  floor=[original->corrected freq=N] zeigt was blockiert wurde, und die Geräterunde stimmt den
  Wert gegen die geloggten Frequenzen ab. Die Schwelle ist eine Tier3Inflection-Policy-Konstante
  (pure, gepinnt mit den Kalibrier-Grenzen: über 33, at/below 51). Tests: der Floor-Pin. Volle
  Suite grün (2523 Tests, 0 Fehler); keine C++-Änderung. Bump 1.5.37/721 reitet seinen eigenen
  Abschluss-Commit. Die Geräterunde liest die floor=[...]-Zeilen: die Torsos-Klasse-Blöcke müssen
  mit ihren Frequenzen zeigen (das Abstimm-Instrument), und die Teufels/Professors-Klasse muss
  weiterhin führen. Push fährt der Nutzer.** **DIE LEMMA-VERFEINERUNG (der Nutzer-Call auf den
  Floor, History §685: "Wir haben doch wunderbare Lemma-Links, die wir bisher noch für nichts
  nutzen. Heute ist der Tag, an dem wir das tun. Das LLM findet die Flexionsform. Über die
  Lemma-Links finden wir die Grundform. Und von der Grundform nehmen wir uns eine belastbare
  Frequenz. Existiert kein Lemma-Link, nehmen wir halt die Flexionsform. Anschließend wenden wir
  das Frequenz-Gate an, allerdings abhängig davon, ob wir eine Flexion haben und die
  Grundform."): die Floor-Frequenz löst jetzt über die LEMMA-LINKS auf - ihre ERSTE produktive
  Nutzung (die D-412-Build-Links des gebündelten Dicts + die D-404-Learned-Links; die
  Familien-Generierung lag geparkt, die Links saßen brach). DIE BEGRÜNDUNG (warum es hilft): die
  Surface-Floor trug eine systematische Bias - Beugungsformen sind seltener als ihr Grundwort
  (Zipf), also blockierte sie legitime Korrekturen ("Kabels" 22, dessen Lemma "Kabel" bei 270
  sitzt); die Grundform-Frequenz ist die wahre Relevanz des Worts. DIE MECHANIK (beide Walks):
  die Promotion-Zweige lösen store.entryOf(corrected)?.lemma -> die gate-te Frequenz ist
  frequencyOf(lemma) mit dem Lowercase-Fallback des Gates; OHNE Link -> frequencyOf(Flexion) (der
  konservative Pfad); derselbe Floor 50 auf beiden Pfaden; die FLOOR-Diagnosezeile trägt den PFAD
  (floor=[original->corrected lemma=X freq=N] vs floor=[... no-lemma freq=N]) - das
  Abstimm-Instrument der Geräterunde für separate Schwellen, falls die Daten sie verlangen. DIE
  KALIBRIERUNG (die echte deutsche dict.tsv, 2026-12-14, der Lemma-Pfad): die Fail-Klasse unter
  der Schwelle - Torsos->Torso 33, Kuckuck 19; die legitimen Kasus-Korrekturen darüber -
  Kabels->Kabel 270, Teufels->Teufel 344, Professors->Professor 873, Mondes->Mond 961,
  Kindes->Kind 1540, Tages->Tag 4879, Wortes->Wort 4084, Landes->Land 9335. Die Lücke unter dem
  Lemma-Schema ist BREIT (33 -> 270) - die Surface-Lücke war haarschmalzig (33 -> 51). Tests: der
  Floor-Pin aktualisiert (die Grenzen unter dem Lemma-Schema: über 33 - Torso; at/below 270 -
  Kabel, die Gut-Klassen-Unterkante). Volle Suite grün (2523 Tests, 0 Fehler); keine C++-Änderung.
  Bump 1.5.38/722 reitet seinen eigenen Abschluss-Commit. Die Geräterunde liest die
  floor=[... lemma=... / no-lemma ...]-Zeilen: die Torsos-Klasse muss auf dem Lemma-Pfad mit der
  Grundform-Frequenz blocken, die Kabels-Klasse muss wieder führen, und die Kuckuck-Klasse bleibt
  draußen. Push fährt der Nutzer.** **DIE REFINE-COMPLETION-PERSISTENZ (die Runde-6-Mechanik aufs
  funktionierende Signal umgezogen, der Nutzer: "liefer mal Ergebnisse für dein Geld", History §688):
  das fünfte Log trug endlich den BEWEIS - bei "Kanz" kam tier3Refine llm=[Kanzlers] raw=[lers] (das
  Modell vollendete das Fragment im Kontext mit dem GENITIV) und die Leiste renderte [Kanzlers,
  Kanzel, Kanzler, ...] - DER GENITIV FÜHRTE. Der Killer: der DEFERRED Refine-Pass
  (includeExpensiveFallbacks - sein eigener teurerer Kandidatensatz mit dem frequenten "Kant")
  würfelte die Leiste um und die promoted-Form SANK (final=[Kant, Kanzlers, ...]) - zwei Refresh-
  Pässe und zwei Refine-Applies je Keystroke; der zweite Pass begrub die Promotion des ersten.
  DER FIX: die eigene Kasus-Completion des Refines wird GECACHT (lastRefinePromotions/
  lastRefineWalkToken, geschrieben in applyTier3Outcome bei nicht-leerem Tier-3-Ergebnis) und jeder
  Composing-Refresh reitet sie erneut, solange sie in BEIDEN Richtungen auf den wachsenden Token
  prefix-matcht: "Kanz" -> "Kanzl" -> "Kanzle" -> "Kanzlers" hält Kanzlers durch jeden Pass und
  jeden Keystroke; "kre" droppt "Kriegs" korrekt (der Präfix-Bruch). Die persistierten Formen
  reiten die Candidate-Liste des Refreshs mit den Casus-Verdrängungs-Scores, sodass die Leiste UND
  der Refine-Merge UND der Deferred-Pass-Merge sie alle tragen (kein Pass kann die Promotion mehr
  wischen). Der Cache räumt am Wortende-Beat auf und stirbt an jedem gebrochenen Präfix. DER
  ZWEITE BEFUND (das raw= jetzt in Stelle): die Refine-Completions sind UNZUVERLÄSSIG - "teu" kam
  zweimal mit raw=[] zurück (gar keine Fortsetzung), während "Kanz" raw=[lers] lieferte. Der
  "Teufels"-Fall des Nutzers scheitert, weil der REFINE nichts produzierte - nicht weil die
  Promotion scheiterte. DIE OFFENE FRAGE der nächsten Runde: WARUM der Rollout bei "teu"-Klasse-
  Fragmenten leer zurückkommt (die nativen AdaptKeyLlm-Logcat-Zeilen - words=/tokens=/seedTop1= -
  sind das Instrument; der Paste-Filter trägt den Tag noch nicht). Der Floor/Lemma-Gate
  walidierte sich (floor=[teurer->teureren no-lemma freq=31] verdrahtet ✓). Tests: volle Suite grün
  (2521 Tests, 0 Fehler); die Persistenz ist Service-Glue (die No-Service-Harness-Konvention).
  Keine C++-Änderung. Bump 1.5.41/726 reitet seinen eigenen Abschluss-Commit. Die Geräterunde
  liest: die Kanzlers-Klasse-Führung muss den Deferred-Pass und die folgenden Keystrokes
  ÜBERLEBEN (die Persistenz), die floor=[...]/no-lemma-Zeilen laufen weiter, und für die
  "teu"-Klasse-leeren Refines werden die nativen AdaptKeyLlm-Logcat-Zeilen (words=/tokens=/
  seedTop1=) angefordert (der Paste-Filter braucht den Tag). Push fährt der Nutzer.** **DIE
  DETERMINISTISCHE GENITIV-VERDRÄNGUNG (die Runde-9-Antwort auf die Nutzerfrage "woher soll denn
  Tier1 ohne LLM wissen, dass ein Genitiv verlangt wird?", History §689): Tier-1 muss es nicht
  WISSEN - der Determiner "des" steht im getippten Text, der Nutzer hat den Genitiv durch das
  Tippen selbst festgelegt; das ist Orthografie, keine Vorhersage. Das Dict trägt den Rest: die
  Completions enthalten BEIDE Formen (die Basis "Kanzler" + die Dict-eigene Genitiv-Entry
  "Kanzlers" mit dem Lemma-Link zur Basis). DIE REGEL: nach "des"/"eines" kollabiert ein
  Completion-Paar (Basis, Basis+s/es), dessen Flexions-Lemma-Link die Basis bestätigt, auf die
  Genitiv-Form an der Basis-eigenen Position und mit dem Basis-eigenen Gewicht - die Basis fliegt
  aus der Leiste ("die Grundform nicht mal mehr enthalten"). DIE SUFFIX+LEMMA-DOPPELPRÜFUNG hält
  die Plurale draußen: "Kanzel"+"s" ist "Kanzels", nicht die gelieferte Plural-Form "Kanzeln"
  (deren Genitiv "der Kanzeln" heißt); "Monate" (lemma "Monat") fällt genauso durch. Das
  Determiner-Set ("des", "eines") deckt den maskulinen/neutren Genitiv-Singular ab; das Femininum
  beugt den DETERMINER ("der Kunst") und der Plural-Genitiv heißt "der" - per Konstruktion außer
 halb des Scopes. Die reine Policy (GenitivePromotion, das Prediction-Package) pinnt die Mechanik:
  das Determiner-Set, das Paar-Collapse mit der Gewichtserbschaft (die Genitiv-Form trägt das
  Basis-Gewicht - das Gewicht treibt den Resort, also führt die Genitiv-Form, wo die Basis führte),
  den Plural-Ausschluss, den Unlinked-Flexion-Ausschluss (ein +s-Wort ohne den Dict-eigenen
  Lemma-Link wird nie geraten - die Runde-8-Lektion). Der Service verdrahtet es in BEIDE Leisten:
  die Compose-Completions (der Determiner = der Token vor dem Composing-Fragment, aus dem
  Token-Kontext) und die Wortende-Predictions (der Determiner = das committete previousWord
  selbst). Die LLM-Rolle schrumpft auf das, was die Logs belegen: die Refine-Completion (die §688-
  Persistenz reitet sie) und die Wortende-Walk-Feuer der Kindes-Klasse. Die Kanzler/Kanzlers-Frage
  - der eigentliche Testfall des Nutzers - ist jetzt auf Tier-1-Geschwindigkeit beantwortet,
  deterministisch, vor jedem Decode. Tests: die GenitivePromotionTest-Pins (der Collapse mit der
  Gewichtserbschaft, der Plural-Ausschluss mit den echten Dict-Daten, der Unlinked-Ausschluss, der
  Multi-Paar-Collapse, das Determiner-Set). Volle Suite grün (2528 Tests, 0 Fehler); keine
  C++-Änderung. Bump 1.5.42/727 reitet seinen eigenen Abschluss-Commit. Die Geräterunde liest:
  das Tippen von "kanz" nach "des " muss [Kanzel, Kanzlers, Kanzlei, ...] zeigen - Kanzlers vor
  Kanzler an der Basis-Position, die Grundform WEG; dasselbe bei den Land/Jahres-Klasse-Paaren;
  und kein Collapse ohne den Determiner. Push fährt der Nutzer.** **GERÄTERUNDE 5 (1.5.39/723, das vierte Nutzer-Log - "Sieht für
  mich ehrlich gesagt unverändert aus. Bei keinem Test wird eine Genitivform vor die Grundform
  geschoben", History §687) - die strukturelle Diagnose und drei Korrekturen: (1) M5 REVERTIERT -
  die Präfix-Klausel öffnete das Müll-Tor für JEDES Fragment (jedes ist Präfix von irgendetwas) und
  die Modell-Amplifikationen ritten den tier3Weight auf Platz 1: tier3Refine llm=[buchbaus]
  merged=[buchbaus, Buch, ...] (FÜHREND bei "bu"), llm=[Dzplatz] (FÜHREND bei "Di"),
  llm=[bundeskannischen] (FÜHREND), llm=[kariösen], llm=[kauflosen] - die Runde-8-Garbage-Klasse
  zurück an der Spitze; das Gate zurück auf known-only (der Orchestrator-Prädikat + die Verdrahtung
  + die M5-Pins raus; die OOV-Frage bleibt mit Daten geparkt - die Gerätedaten BESTÄTIGEN das
  ursprüngliche Plan-Parking). (2) DER COMPOSE-WALK ENTFERNT - die Feuer sind das falsche
  Instrument: JEDES geloggte Feuer war eine FALSCHE Korrektur (teure->teurem - der DATIV nach
  "des"!, Wien->Wiener - irrelevant auf Rang 2, und aus Runde 5 Krieg->Kriegs nach "am"), während
  das Modell die RICHTIGEN Formen nooped (Teufels, Krieges, Kreises) - das Feuer kann die
  bereits-korrekten Formen, die der Nutzer will, nie befördern; der Walk + die Persistenz-Maschinerie
  + die Konstanten raus; die Compose-Mode-Kasus-Sortierung zurück auf den REFINE-eigenen
  Displacement (die Runde-7-Mechanik, das einzige Signal das je funktionierte: die Modell-Argmax-
  Completion des Fragments im Kontext - Tages/dritten/Dienstag führten alle in den Logs). (3) DER
  REFINE-RAW (Tier3Result.raw + die tier3Refine-Zeile raw=[...]): die llm=[]-Antworten waren ohne
  den Rohtextundiagnosierbar - und die Refine-Completion-Verlässlichkeit ist DIE offene Frage für
  die Compose-Mode-Kasus-Sortierung (der Refine IST das funktionierende Instrument - seine
  Ausfälle brauchen Sichtbarkeit vor dem nächsten Fix). Der Wortende-Walk walidierte sich wieder
  (No-ops/Caps ändern nichts, "Landes" behielt Rang 1, der Floor verdrahtet) und bleibt. Tests:
  der M5-Revert-Pin. Volle Suite grün (2521 Tests, 0 Fehler); keine C++-Änderung. Bump 1.5.40/725
  reitet seinen eigenen Abschluss-Commit. Die Geräterunde liest tier3Refine MIT raw=[...]: der
  buchbaus/Dzplatz-Klasse-Müll muss von den führenden Slots WEG (das Gate zurück auf known-only),
  die Tages/dritten-Klasse-Kasus-Completions müssen weiterhin führen wenn sie landen, und das raw=
  zeigt, WARUM die "teu"-Klasse-Fragmente leer zurückkommen (das Instrument der nächsten Runde).
  Push fährt der Nutzer.** **GERÄTERUNDE 4 (1.5.38/722, das dritte Nutzer-Log - "Von den
  nach vorne sortierten Flexionsformen merke ich leider mal wieder gar nichts. Aber immerhin sind
  die Wandersuffixes weg.", History §686): das Log zeigt die Mechanik EINMAL funktionierend und
  dann zwei Lücken, die sie verbergen. (1) Das eine Feuer funktionierte Ende zu Ende: "kr" + Pause
  - tier3ComposeWalk feuerte, inflect=[Krieg->Kriegs], promoted=[Kriegs], merged=[Kriegs, kräft,
  Krieg, ...] (der eigene Refine-Beitrag "kräft" re-ritt den Merge neben der Walk-Form - keine
  Quelle wischte die andere), und die Leiste renderte [Kriegs, kräft, ...] - die promoted-Form
  FÜHRTE. (2) Die Promotion war EPHEMERAL: der Nutzer tippte 1,8 s später "e" ("kre") - der
  Refresh baute die Leiste neu und "Kriegs" verschwand. Semantisch korrekt (für "kre" ist es kein
  Kandidat - es prefix-matcht nicht einmal), aber der Nutzer konnte die Promotion nie nutzen: sie
  lebte ~1 s. (3) Der C-06-Confidence-Gate unterdrückte den Walk 17 MAL - an jeder anderen Pause,
  inklusive der kasus-kritischen "des"-Momente: Tier-1 ist SICHER bei den Completions ("dessen,
  der, das"), aber der Kasus des nächsten Worts ist genau das, was Tier-1 nicht beantworten kann.
  Der Plan-Offene-Call-1 sagte das exakt voraus ("ein Schwellen-Gate unterdrückt genau die
  wanted Corrections" - der dict-confidente Fall braucht die Korrektur am meisten); die
  Runde-3-Implementierung verdrahtete den Walk trotzdem mit dem Refine-Gate, und die Vorhersage
  trat ein. DIE FIXES: der Compose-Walk lässt den C-06-Confidence-Gate FALLEN - er feuert, wann
  immer der Satz einen Kasus bestimmt (die Offene-Call-1-Empfehlung, jetzt gerätewalidet); die
  restlichen Gates: der C-06-DISABLED-Hauptschalter, das Wortende-LLM-Setting, die
  Batteriespar-Pause, das Passwortfeld (D-650), der Crash-Guard, die Composing-Frische. Die
  Akku-Kosten der Pausen-Walks sind der akzeptierte Trade. DIE COMPOSE-PROMOTION PERSISTIERT: die
  akkumulierten promoted-Formen des Walks werden mit dem gegangenen Fragment gecacht
  (lastComposePromotions/lastComposeWalkToken) und jeder Composing-Refresh reitet sie erneut,
  solange sie in BEIDEN Richtungen auf den wachsenden Token prefix-matchen (der Token evolved aus
  dem gegangenen Fragment UND jede promoted-Form beginnt noch mit dem gewachsenen Token - "Teu" ->
  "Teuf" hält "Teufels" am Leben; "kre" droppt "Kriegs" korrekt). Die persistierten Formen reiten
  die Candidate-Liste des Refreshs mit den Casus-Verdrängungs-Scores, sodass die Leiste UND der
  Refine-Merge sie tragen (keine Quelle wischt die andere). Der Cache räumt am Wortende-Beat auf
  (ein committetes Wort beginnt einen neuen Kontext) und stirbt an jedem gebrochenen Präfix. Der
  Wortende-Walk walidierte sich im selben Log selbst: No-ops/Caps ändern nichts, der
  "Landes"-Chip BEHIELT seinen Rang (der Runde-3-Revert working), der wandernde Müll blieb tot.
  Tests: volle Suite grün (2523 Tests, 0 Fehler); die Persistenz ist Service-Glue (die
  No-Service-Harness-Konvention) - die puren Teile bleiben gepinnt. Keine C++-Änderung. Bump
  1.5.39/723 reitet seinen eigenen Abschluss-Commit. Die Geräterunde liest tier3ComposeWalk: der
  Walk muss an den "des"-Klasse-Pausen jetzt feuern (kein skip c06-confidence mehr), die gefeuerten
  Korrekturen müssen die Tipp-Leiste anführen UND VORNE BLEIBEN, während der Nutzer dasselbe Wort
  weitertippt (die Persistenz), und die Promotion muss sauber sterben, wenn das Präfix bricht oder
  das Wort committet. Push fährt der Nutzer.** **RELEASE-ENTSCHEIDUNG (2026-12-17, History §690):
  das Thema wird ZURÜCKGESTELLT an eine potentere KI - das kommende Release fährt die
  LLM-BENUTZUNG VOLLSTÄNDIG HARD-AUS: eine Konstante im Service (LLM_USAGE_HARD_OFF) vor dem
  Provider-Bau - der Provider baut nie, llamaProvider bleibt null, jeder Consumer (Refine, Walk,
  Next-Word) läuft inert auf seinem existierenden Null-Gate; das Release verhält sich exakt wie
  der lang-getestete Kein-Modell-Zustand. Der Code bleibt (keine releaste Version trägt das Qwen
  - nichts zu migrieren), die SmolLM-Räumung bleibt AKTIV, und die drei LLM-Settings im
  Korrektur-Screen (das Modell-Slot c06_model, der C-06-Threshold, der d641-Next-Word-Switch)
  werden ausgegraut (isEnabled = false) mit unberührten Stored Values - kein Migrationscoding,
  keine String-Änderungen. Die Runde-9-Korrektur (die Kasus-Schlüssel als LanguageRules-DATEN,
  s. o.) geht dem Gate voraus. OFFEN für den Nutzer: die deterministische Genitiv-Verdrängung
  ist TIER-1 (kein LLM) und bleibt verdrahtet - sie lässt sich mit demselben Ein-Zeilen-Muster
  abschalten, falls sie für das Release auch ruhen soll. Volle Suite grün (2529 Tests, 0
  Fehler). Bump 1.5.42/727 reitet seinen eigenen Abschluss-Commit (die Runden 7-10 sind alle
  unreleased - ein Slot deckt sie). Push fährt der Nutzer.**

- **D-651 [Satzgrenze kappt die n-gram-Kette: ein committed Satz-Endzeichen (`.!?`) oder ein echter Zeilenumbruch
  räumt previousWord/previousPreviousWord, das erste Wort des Folgesatzes lernt kein Bigramm/Trigramm gegen das
  letzte Wort des Vorgängersatzes; die Schnitt-Frage ist wörtlich die der Auto-Caps-Bewaffnung (`sentenceStartBefore`
  = SentenceBoundary mit D-416-Pending-Space, D-434-Abkürzungsset, C-10-Komma-Zeile), Komma ist nie ein Reset (A-02
  unberührt), Abkürzungs-/Enumerator-Punkt behält die Kette wie er nie ein Kapital bewaffnet; zwei Stellen - `handlePunctuationDelimiter`
  (vor `armShiftForNextWord`, damit die Leiste den geräumten Kontext schon zeichnet) und der Enter-Newline-Zweig
  (`handleEnter`, mit Re-Render); bereits gelernte Zeilen bleiben] - RESOLVED (2026-12-11 geschlossen,
  Nutzer-Call: "Hier ist kein gezielter Einzeltest möglich" - Closure-Klasse D-586/D-587/D-592: die Runde wirkt
  im stillen Lernpfad, ihr Nachweis ist der Code-Pfad (zwei Schnitt-Stellen hinter derselben Live-Ableitung wie die
  Auto-Caps) + die grüne Suite statt eines Device-Zyklus; die Geräteläufe-Liste unten bleibt als dokumentiertes
  Verhaltensbild stehen, nicht als offene Checkliste).**
  Nutzer-Anfrage (2026-12-11, als Verdacht formuliert und im Chat vorab bestätigt): "Kann es sein, dass ein Punkt,
  Ausrufezeichen oder Fragezeichen Bigramme nicht trennt? Wenn ich einen Satz beende, ist das nächste Wort komplett
  random. Hier ein Bigramm zu speichern für das letzte Wort des vorherigen Satzes und das erste Wort des Folgesatzes,
  ist sinnbefreit." Das gemeldete Chips-Bild (nach "grünen": und/Der/Tor/machen/Mit/die/in/Koalition) entsprach exakt
  der Befundklasse: sentence-openers als Trigramm-/Bigramm-Folgewörter.
  Befund (re-lokalisiert, vor dem Anfassen): `previousWord = null` existiert im ganzen Service nur an drei Stellen -
  Feldwechsel, externe Cursor-Änderung, die G-02-Wortlösch-Geste (S-07s eigene Reset-Liste); ein Satz-Endzeichen
  fehlt. Der Pfad: `handlePunctuationDelimiter` → `finalizeAndCommit` → `commitComposingToken` → `learnWord(finalWord)`
  (mit echtem Mid-Sentence-Kontext, korrekt) → die Kette schiebt bedingungslos weiter (learnWord :9830-9831) → das
  Folgewort lernt "Ende. Nächstes" als Bigramm UND Trigramm (`learnContext`, SqliteDictionaryStore). Die Ironie:
  `learnWord` liest `tokenSentenceStart` an derselben Stelle (D-404 category hint, "am Satzanfang ist jedes Wort groß,
  egal welche Wortart") - aber die Konsequenz für die N-Gramme zog niemand. Die gebündelten bigram.tsv-Korpora wurden
  offline MIT Satzgrenzen-Wächter gebaut (Guide §3/M4); nur der Runtime-Lernpfad hatte den Wächter nicht. Die gespeicherten
  Learned-Keys sind Fold-Keys (`.lowercase()` in putBigram/putTrigramInternal) - die zweite Hälfte des Verdachts
  ("das Folgewort wird groß gespeichert") ist damit entkräftet; die Kontamination landet still im Count legitimer
  Fold-Paare. Die Groß-Chips (Der/Mit-Klasse) im gemeldeten Bild sind D-583/D-629s dokumentierte learned-Relic-Surfaces
  (canonicalWordFor über persönliche Case-Override-Einträge), nicht das Speicherformat.
  Umsetzung: zwei Schnitt-Stellen, beide hinter dem Commit des eigenen Wortes (sein Mid-Sentence-Bigramm lernt es
  korrekt), beide mit derselben Live-Ableitung, die die Kapitalisierung längst benutzt - "die Kette kappt genau dort,
  wo das Auto-Caps bewaffnet": (1) `handlePunctuationDelimiter` nach `finalizeAndCommit`, bewusst VOR `armShiftForNextWord`,
  damit dessen Render-Pass die Leiste schon ohne die Alt-Chips zeichnet; `raw != ','` als billiger Vor-Guard, die
  `sentenceStartBefore`-Ableitung entscheidet (Komma fällt strukturell durch - kein Terminator, kein Line-Start);
  (2) der `handleEnter`-Newline-Zweig nach `finalizeAndCommit(ic, "\n")` mit `showSuggestions()`-Re-Render (der
  Commit-eigene Render lief mit altem Kontext; ein bewusster Zeilenumbruch ist ein Satzanfang nach §6 Regel 2, die
  C-10-Anrede-Komma-Zeile behält die Kette). Reihenfolge-Nachweis, nicht angenommen: `finalizePendingGlideCommit`
  läuft am Kopf von `handleKey` - ein Glide-Pending-Wort lernt mit seinem echten Kontext, BEVOR der Reset die
  weitergereichte Kette kappt. Undo-Interplay geprüft: das A-07-Fenster schließt am Satzzeichen selbst (non-whitespace
  Keystroke), die Chain-Restore-Pfade des Undo können nach dem Reset nicht mehr feuern.
  Bewusste Grenze: bereits gelernte Cross-Sentence-Zeilen sind rückwirkend nicht identifizierbar (kein Timestamp der
  Satzstruktur, Fold-Keys) - der Fix stoppt nur neues; die Bestands-Kontamination verblasst über Vergessen (W-01/Editor)
  bzw. bleibt bis zu einer künftigen Datenhygiene-Runde. Tests: keine neuen - beide Stellen sind Service-Commit-Glue
  (die No-Service-Harness-Konvention), das entscheidende reine Stück ist `SentenceBoundary` selbst, unverändert und
  bereits gepinnt. Vollsuite grün (Debug-Variante, 0 Fehler), `:app:assembleRelease` grün. Topics D-651-Zeile,
  History §648, Spec S-07-D-651-Addendum. Bump 1.5.6 -> 1.5.7 (690 -> 691) als eigener Commit nach der grünen Suite,
  vor dem Device-Glance-Build (rules/version-bump.md) - das 1.5.6/690-Slot ging an den parallel gelandeten
  D-641-Device-Glance-Bump (§647), diese Runde zählt einfach weiter. Geräteläufe: "grünen. " → die Leiste am Pending-Space zeigt
  KEINE random Folgewörter mehr; "Ende. Nächstes" tippen → im Learned-Bestand entsteht kein ende→nächstes-Zein
  (Diagnose/Editor-Gegenprobe); "usw. das" lernt weiterhin usw→das (Abkürzung); "Ende, nächstes" lernt weiterhin
  ende→nächstes (Komma, A-02); ein Zeilenumbruch kappt ebenso. Push fährt der Nutzer selbst.
  Abschluss (2026-12-11, Nutzer-Call): kein gezielter Einzeltest möglich - die Wirkung ist statistisch (Zeilen, die
  NIE entstehen) und nur über angesammeltes Tippen sichtbar, nicht über einen einzelnen Check. Die Runde schließt
  damit ohne Gerätezyklus, Closure-Klasse D-586/D-587/D-592; die Geräteläufe-Liste oben ist das dokumentierte
  Verhaltensbild, der Nachweis bleibt Code-Pfad + Suite. Thema geschlossen.


- **D-648 [LLM-Chips Amber: der schmale Herkunfts-Kanal an der Tier-3-Merge/Render-Naht - `Suggestion` bleibt origin-free (D-624), ein render-only `fromLlm`-Flag auf `DisplayItem`, abgeleitet vom reinen `Tier3OriginMarking` (LLM-only = die Tier-3-Surfaces abzüglich des Tier-1-Fensters, case-insensitive, Agreement bleibt weiß), der Service hält die Menge pro Outcome und räumt sie an jeder `lastTier3Result`-Reset-Stelle, `showSuggestions` markiert vor der Casing-Re-Derivation, und die Amber-Farbe läuft als neue Skin-Semantik `barTier3Text` (#B8860B hell / #D4A017 dunkel, vom Gboard-Skin geerbt) durch den PR-30-In-Place-Fluss; M0 des Schlussakts, Fundament der M1-Färbung] - IMPLEMENTIERT, Geräte-Abnahme ausstehend (Chip M0 des Plans `llm-casus-next-word.md`).**
  Ursprung (2026-12-10): "Jeder Chip, der vom LLM kommt, soll Amber gefärbt werden, damit ich erkennen
  kann, dass er nicht aus dem dict oder den learnt words kommt." — mit der Nutzer-Entscheid, diese Hälfte
  in den D-641-Schlussakt zu vereinigen statt sie als eigene Runde zu fahren.
  §2-Calls (gebündelt, 2026-12-11, im Plan §2a): Setting-Default AN; Ranking gemischt via Merger; Gates
  Modell + C-06 ≠ DISABLED + Setting + kein Batteriesparmodus + kein Passwortfeld (narrow, D-650);
  Amber-Grenze NUR LLM-only; Casus-Prompt Instruct + Bigramm-Injektion (das importierte Modell ist
  bereits SmolLM2-360M-Instruct) mit eigenem 256-Zeichen-Wortende-Lookback (die echten Engpässe waren
  die Service-Lese-Budgets: tokenContextBefore 80, D-530-Lookback 16); Familien-Export Backup-lemma-
  Feld + Stock-TSV über alle gelernten Einträge; die Selbstabschaffungs-Spannung dokumentiert, nicht
  gelöst. Re-lokalisierung gegen 1.5.1/685 bestätigt alle Plan-Befunde (applyTier3Outcome :8612,
  showNextWordPredictions :9225 mit lastTier3Result = EMPTY — Next-Word bleibt LLM-frei; Backup-Codec
  ohne Lemma-Feld; Familien-Maschinerie intakt; PR-33-Ordnung steht).
  Umsetzung (4ddb8650): die Grenze von "vom LLM kommend" ist der Wortlaut des Nutzers — Amber antwortet
  auf "kommt nicht aus dict oder learnt words", also färbt nur die LLM-only-Klasse; ein Agreement-Wort
  (von beiden Tiers angeboten) bleibt ungefärbt, sein Boost ist Rang, nicht Farbe. `Suggestion` bleibt
  origin-free: der Kanal ist das render-only `fromLlm` auf `DisplayItem`, die Policy
  `Tier3OriginMarking.llmOnlyWords/marked` (Kind.NORMAL-exklusiv, instanzidentisch für Unmarkiertes),
  der Service räumt `lastLlmOnlySurfaces` an allen fünf Reset-Stellen, `showSuggestions` markiert vor
  der Casing-Re-Derivation (deren copy den Flag erhält; S-04-Resort stabil). Render über den PR-30-
  Fluss: eine Amber-Branch in `chipTextColor` (auf Kind.NORMAL guarded — ein stray Flag auf einem
  Sonder-Kind fällt auf dessen dokumentierte Farbe), `applySkin` färbt in-place um. Neue Skin-Semantik
  `barTier3Text` (values #B8860B / values-night #D4A017), vom Gboard-Skin geerbt; bewusst KEINE
  Wiederverwendung des Loading-Orange (Material Amber 700 #F57C00/#FFB74D — "läuft"-Klasse):
  Rot-Kanal 245 -> 184 (Hue ~45° gegen ~30°), die Semantiken teilen nie einen Leisten-Moment (der
  Loading-Ticker füllt nur die leere Leiste, Amber existiert erst mit Inhalt); der Abstand steht im
  Spec §52 und ist getestet. Keine Strings, kein Tip (M1), kein Setting (M2).
  Tests: `Tier3OriginMarkingTest` +10 (Ableitung inkl. Casing-Varianten-Agreement, leere Outcomes,
  kein-Tier-1-Fall; Markierung inkl. Kind-Guard, Case-Insensitivität, pinned/text-erhaltende Kopie,
  Instanz-Identität), `SuggestionBarAmberRoboTest` +5 (Farbe durch setItems, in-place Umfärbung über
  beide Übergänge beim Chip-Reuse, Stray-Flag-Verteidigung, beide Skins + Nacht-Variante, Abstand-Pins
  gegen Loading und Learned), `SkinResolverRoboTest` (Ressourcen-Kette + Gboard-Erbe + Tag/Nacht-Werte),
  `SkinTest` (Gboard-Semantik-Pin erweitert). Vollsuite je Variante grün (2.443, 0 Fehler, +16 gegen
  den Vorrundenstand 2.427). Abschluss-Bump 1.5.1 -> 1.5.2 (685 -> 686) als eigener Commit nach der
  grünen Suite, vor dem Device-Glance-Build (rules/version-bump.md). Geräteläufe (M0): installiertes
  Modell + aktives C-06 — Wort tippen, das Refines auslöst: die LLM-only-Chips stehen Amber, dict-/
  learned-Chips unverändert, Skin-Wechsel hält die Rolle, dunkles Theme liest sich sauber. Push fährt
  der Nutzer selbst.


- **D-641 [LLM Casus Next-Word: das Mini-LLM steigt in die Next-Word-Produktion am Wortende ein (M1-Verdrahtung - der Fundament-Befund "Next-Word ist LLM-frei" geschlossen), Instruct-Prompt mit Bigramm-Injektion im Tier3FamilyPrompt-Muster (das importierte Modell ist bereits die Instruct-Variante), eigener 256-Zeichen-Wortende-Lookback mit satzaligniertem Schnitt, identitätsbasierter Positions-Auslesen-Ersatz (omissions- und umordnungssicher), eigener Single-Thread-Executor + eigene Sequenz nach der PR-33-Ordnung, A-04-Blacklist + D-617/D-629-Surface-Resolution über die mit dem Fenster geteilte Auflösung, Merge über den gewöhnlichen SuggestionMerger (Agreement = Oberflächen-Identität, Boost ohne Buchführung; Kasus-Varianten + eigene Wörter = LLM-only = Amber aus M0), Annahme lernt das Bigramm gratis über den gewöhnlichen Commit-Pfad, neuer Tip TIER3_NEXTWORD bei der ersten Amber-Chip-Annahme, 32-Locale-String] - IMPLEMENTIERT, Geräte-Abnahme ausstehend (Chip M1 des Plans `llm-casus-next-word.md`).**
  Ursprung (2026-12-07): "Bei den next word Chips sollte der Casus mit berücksichtigt werden. Das ist
  eindeutig das Terrain des Mini-LLM. ... Wenn ich ein Wort schreibe, das einen klaren Casus im nächsten
  Wort verlangt, und das LLM stark genug ist, um genau das zu leisten, bekommen wir hier einen echten,
  enormen Vorteil und ein Alleinstellungsmerkmal gegenüber anderen Apps. Denn das macht niemand."
  §2a-Calls (2026-12-11, im Plan §2a): Ranking gemischt via Merger; Gates Modell + C-06 ≠ DISABLED +
  kein Passwortfeld (narrow, D-650 — die M2-Gates Setting + Batteriesparmodus stoßen in M2 an
  denselben Ausdruck an); Instruct + Bigramm-Injektion; das Auslesen wurde beim Bauen vom
  Positionellen zum Identitätsbasierten verfeinert (Auslassungen/Umordnungen des Modells können die
  Ausrichtung nicht brechen; als §5-Addendum im Plan dokumentiert); der 256-Zeichen-Lookback als
  Antwort auf die Nutzer-Nachfrage (der echte Engpass waren die Service-Lese-Budgets 80/16).
  Umsetzung (7214a3d8): der Fundament-Befund geschlossen - `showNextWordPredictions` dispatchiert
  jetzt. Prompt: `Tier3NextWordRequest` (Kontext + Kontextwort + die Top-3-Fenster-Fortsetzungen als
  bekannte Eingabe), `Tier3NextWordPrompt` (starres Format, satzalignierter Schnitt im Budget statt
  blindem takeLast — der Kasus-Anker bleibt ganz), `Tier3NextWordResponseParser` (Identitäts-Claim je
  bekannter Fortsetzung, Mehrwort-Items fallen ganz, D-544-Apostroph hält "geht's" zusammen,
  Kontextwort nie zurückangebot). Ordnung: eigener Executor + eigene Sequenz (eine Familien-
  Generierung bis 64 Token darf die Wortende-Leiste nie blockieren; ONNX-Session verträgt
  paralleles Run), Gates vor jedem Request-Bau, A-04 + Surface-Resolution am Hintergrund-Thread auf
  derselben Provider-Instanz wie das Fenster (`resolveContinuationSurface` extrahiert und über
  `SuggestionProvider.resolveSurfaceForNextWord` geteilt — Drift ausgeschlossen), Apply nur am
  Main-Thread mit Frische-Check. Merge: Agreement entsteht aus Oberflächen-Identität (die Store-
  Auflösung normalisiert, der Merger kombiniert in den einen Slot — der persönliche Signal-Boost,
  exakt der Selbstverstärkungs-Effekt des Ursprungs-Wunschs), Kasus-Varianten und eigene Wörter
  bleiben LLM-only und stehen Amber (M0-Kanal); Fenster-Oberflächen werden nie ersetzt;
  Zeit-/Tempo-Extras hängen nach dem Merge an; `lastTier3Result` bewusst unberührt (es speist die
  Refine-Lern-Rückkopplung). Annahme lernt das Bigramm gratis (gewöhnlicher NORMAL-Tap-Pfad). Neuer
  Tip `TIER3_NEXTWORD` bei der ersten Amber-Chip-Annahme, String `d641_tip_tier3_nextword_chip` in
  32 Locales (scratchpad/d641_m1_strings.py, D-642-Präzedenz: exakt +1 Zeile je Datei,
  CRLF-erhaltend). Eine Diagnose-Zeile (tier3NextWord: ms/candidates/merged) speist den
  Latenz-Check der Geräterunde; Release-logcat bleibt stumm ohne den Aufzeichnungs-Schalter
  (PR-28-Konvention).
  Tests: `Tier3NextWordPromptTest` +6, `Tier3NextWordResponseParserTest` +11 (inkl. des
  Omissions/Umordnungs-Robustheits-Pins, der den Parser-Umbau getrieben hat),
  `DictionarySuggestionProviderTest` +2 (die geteilte D-617/D-629-Auflösung inkl. Drift-Pin gegen
  die Fenster-Oberflächen), `FeatureTipsTest` +2. Vollsuite je Variante grün (2.463, 0 Fehler, +20
  gegen M0s 2.443). Abschluss-Bump 1.5.2 -> 1.5.3 (686 -> 687) als eigener Commit nach der grünen
  Suite, vor dem Device-Glance-Build (rules/version-bump.md). Geräteläufe (M1): "Ich habe den" (oder
  ein Kontext ohne gelernte Fortsetzungen) — ein Amber-Chip mit kasus-passender Fortsetzung
  erscheint innerhalb der Latenz-Ziels; Annahme lernt das Bigramm; der Tip steht genau einmal; ohne
  installiertes Modell / bei C-06 DISABLED null Verhalten (wie heute). Push fährt der Nutzer selbst.
  Umsetzung M2 (2ddc2891): das Gate-Set vervollständigt — der Schalter `d641_llm_nextword_suggestions`
  ("Wortvorschläge durch das LLM", §2a: Default AN) auf dem Korrektur-Screen direkt neben der
  C-06-Schwelle, in der D-618-End-to-End-Form (SettingsStore-Key + DEF true, RawSettings/AdaptSettings,
  Mapper-Pass-Through, XML-Switch, Titel+Zusammenfassung in 32 Locales via Skript, EN+DE-Such-
  Keywords nach der PR-32-Konvention, Backup-Export über die gewöhnliche Settings-Map). Aus bleibt
  die Wortende-Leiste exakt das Tier-1-Fenster — der Refine-Pfad antwortet weiter allein an C-06
  (absichtlich von diesem Schalter unberührt, als Kommentar am XML-Row dokumentiert). Die
  Batteriespar-Pause liest PowerManager.isPowerSaveMode frisch je Dispatch, nie gecacht (der
  Nutzer kann den Systemschalter jederzeit legen; eine veraltete Antwort würde entweder den Akku
  verbrennen, den er zu sparen bat, oder ein eingeschaltetes Feature einfrieren). Beide Gates sitzen
  in dem Ausdruck, den der M1-KDoc reserviert hatte. Diagnose-Zeilen (Anfragen/Antworten/Latenz) im
  bestehenden AdaptKeySuggest-Kanal: Request-Zeile (Known-Anzahl + Kontextgröße), Antwort-Zeile
  (Kandidaten + geclaimte Known), M1s Latenz-Zeile am Apply — alle stumm im Release ohne den
  Aufzeichnungs-Schalter (PR-28-Konvention). Tests: `SettingsMapperTest` +1 (Pass-Through +
  Default-AN, die D-618-Pinform), `SettingsHierarchyRoboTest`s exakte Key-/Default-Sets gewachsen.
  Vollsuite je Variante grün (2.464, 0 Fehler, +1 gegen M1s 2.463). Abschluss-Bump 1.5.3 -> 1.5.4
  (687 -> 688) als eigener Commit nach der grünen Suite, vor dem Device-Glance-Build.
  Geräteläufe (M2): Schalter AUS -> null LLM-Anfragen (die Diagnose belegt es); AN -> Anfragen
  ohne Neustart zurück; Batteriesparmodus -> die Anfragen pausieren (Diagnose); der Schalter
  überlebt den Backup-Rundtrip. Push fährt der Nutzer selbst.
  Umsetzung M3 (a57fe0b0): die Familien werden exportierfähig - die benannte Export-Lücke des Plans
  geschlossen, geformt vom §2a-Call. Backup: der learnedWords()-Export-Lese wählt jetzt die
  Lemma-Spalte, die seit D-412 existiert (die Familien waren Backup-blind: der Codec trug nur
  word/frequency/pos); BackupJsonCodec reist das Feld als OPTIONALER Schlüssel (D-606-Präzedenz -
  ein älterer Build, der diese Datei liest, sieht es nie; eine v1/v2/v3-Datei dekodiert lemma-frei
  wie bisher), und der Importer reicht es an das gewachsene restoreLearnedWord durch, dessen Füllung
  einseitig ist: ein lokal existierender Link wird NIE überschrieben (Tier3FamilyAppliers eigene
  Vorsicht - der lokale Link kann die eigene Grundform-Entscheidung des Editors sein, der importierte
  füllt nur die Lücke). Stock-TSV: das neue reine LearnedWordsTsv baut die exakte dict.tsv-
  Wortzeilen-Grammatik, die DictionaryAssetParser liest (POS evtl. leer, die Lemma-Spalte OHNE Link
  weggelassen - die dominante Form des Stock-Formats, die Datei nimmt wie jedes Stock-Fragment auf),
  jeder gelernte Eintrag exportiert (§2a: der volle Bestand, lemma leer wo kein Link), Frequenzen im
  Store-Maßstab; der Editor verdrahtet es über den SAF-Speicher-Fluss des Backup-Screens
  (CreateDocument, text/tab-separated-values, adaptkey_learned_<lang>.tsv, Schreiben off dem
  Main-Thread, Anzahl-Toast bei Erfolg, Fehler-Toasts sonst; drei Strings in 32 Locales via den
  CRLF-erhaltenden Skript-Präzedenz). Familien on the fly verifiziert, dort ohne Code nötig: die
  angenommenen Chips (M1s eigener Fluss) committen über den gewöhnlichen NORMAL-Tap, dessen
  learnWord-Outcomes LEARNED/PROMOTED die bestehende predictFamily-Maschinerie dispatchieren
  (dispatchFamilyLearning auf dem tier3Executor, form-keyed Background-Writes), und der Applier
  überschreibt nie einen manuellen Link - das im Ursprung gewünschte on-the-fly-Füllen existiert
  nachweislich und bedient jetzt auch den neuen Chip-Fluss; die M1-Kasus-Varianten bekannter
  Fortsetzungen promoten über denselben Pfad und bekommen ihre eigene modellbestimmte Familie.
  Tests: `LearnedWordsTsvTest` +6 (Format-Exaktheit, die weggelassene Lemma-Spalte, das leere
  Kategorie-Feld, die LF-Form, der leere Bestand, der Stock-Grammatik-Rundtrip durch
  `DictionaryAssetParser.parseWords` selbst), `BackupJsonCodecRoboTest` (der Lemma-Eintrag reitet
  den Voll-Bundle-Rundtrip; die Lemma-lose alte Datei dekodiert lemma-frei),
  `BackupExporterImporterRoboTest` (ein lokal gesetzter Lemma-Link überlebt den echten
  Export/Import), `SqliteDictionaryStoreRoboTest` +1 (der Export-Lese trägt die Spalte; die Restore
  füllt eine leere lokale Verknüpfung und überschreibt nie eine bestehende). Vollsuite je Variante
  grün (2.472, 0 Fehler, +8 gegen M2s 2.464). Abschluss-Bump 1.5.4 -> 1.5.5 (688 -> 689) als eigener
  Commit nach der grünen Suite, vor dem Device-Glance-Build. Geräteläufe (M3): einen TSV aus dem
  Editor exportieren und ansehen (dict.tsv-Spalten, die Lemma-Spalte genau auf verlinkten Zeilen);
  ein Backup in einen frischen Zustand importieren und die Familien mit intakten Links wiedersehen;
  ein bestehender manueller Link überlebt einen Import mit anderem Link. Push fährt der Nutzer
  selbst. Mit diesem Meilenstein sind alle vier umgesetzt; der Plan wandert erst nach der
  Geräte-Bestätigung des Nutzers nach done/, gemäß der Runden-Vereinbarung.
  Geräterunde Befund 1 (2026-12-11, 1.5.5/689): „Vom LLM bemerke ich nichts" (Modell-Screen
  „Bereit", Schwelle Mittel, kein Amber; Leisten identisch mit Setting AUS). Drei stille Löcher
  geschlossen (a6aa113b): Gate-Skips loggen jetzt je Grund, Generierungs-Fehler statt verschluckt,
  die Antwort trägt den ROHEN Modelltext (240-Zeichen-Cap), prepared-Zeile mit aufgelösten
  Oberflächen + dropped, Apply-Zeile mit amber=/amberInBar= (Verdrängung am Slot-Limit direkt
  ablesbar), und der Provider-BAU loggt modelInstalled/built/error (der Screen liest die DATEI,
  der Runtime-Bau kann trotzdem scheitern — Primär-Verdächtiger). Vollsuite je Variante grün
  (2.473, 0 Fehler, +1). Folge-Bump 1.5.5 -> 1.5.6 (689 -> 690) für den Geräte-Glance; die
  Diagnose-Lektüre entscheidet die nächste Runde (Neu-Import / Prompt-Runde ChatML /
  reservierter Amber-Slot als §2-Anpassung).
  Geräterunde Befund 2 (2026-12-11, 1.5.6/690): die Provider-Bau-Zeile (Befund 1s eigene Ergänzung)
  liefert die Antwort in unerwarteter Form — `modelInstalled=true built=false error=NoClassDefFoundError:
  ...onnx.BpeTokenizer` bei jedem Versuch: die Modell-DATEI ist in Ordnung („Bereit" war ehrlich), der
  Runtime-Provider baut nie, jeder Wortende-Aufruf endet im model=absent-Gate — das LLM (Refines wie
  Next-Word) ist im Release auf dem Gerät mutmaßlich NIE gelaufen, was auch die Ursprungs-Wahrnehmung
  „das LLM wird nicht verwendet" als Release-Symptom neu liest, nicht als Verdrahtungs-Lücke.
  Dex-Verifikation zweier APKs (690-Rebuild aus dem exakten Commit + 691-Glance) mit dexdump:
  BpeTokenizer jeweils GESUND im Dex (class def, clinit, keine hängenden Referenzen), R8s Merge-Freiheit
  im Paket aber real (Loader/Storage/VocabJson injiziert und entfernt, Companion elidiert) — „R8 hat die
  Klasse entfernt" nicht beweisbar, die Risikoklasse schon. Fix: Keep-Regel für das gesamte
  prediction.onnx-Paket (die ai.onnxruntime-Behandlung; das Paket ist ein in sich geschlossenes Blatt
  hinter C-06 + Modell-Import, winzig gegen 37 MB — die ausgelieferten Klassen sind ab jetzt exakt die
  getesteten Quellklassen), und die Fehler-Zeile reist künftig mit den ersten 6 Frames + voller
  Cause-Kette (die Nachrichten-allein-Zeile konnte „fehlt im APK" gegen „vorhanden, aber auf dem Gerät
  unladbar" nicht unterscheiden). Keine neuen Tests (Keep-Regel = Packaging, Catch-Format ohne Pins).
  Bump 1.5.7 -> 1.5.8 (691 -> 692) als eigener Commit — der 691er-Slot (D-651, §648) ist am Gerät noch
  nicht abgenommen und fährt unverändert auf 692 mit (Slot-Kollisions-Präzedenz fc9c31cc). Geräteläufe:
  692 FRISCH installieren (die Neuinstallation baut auch die optimierten Artefakte des Geräts neu) —
  Provider-Zeile muss `built=true` lesen; Refine-Wort → Amber-Chips; „Der Anstrich eines grünen " →
  amber Kasus-Fortsetzungen. Kehrt der NCDFE trotz Keep-Regel zurück, entscheidet die neue
  Frames+Cause-Zeile. Push fährt der Nutzer.
  Geräterunde Befund 3 (2026-12-11): der Nutzer liest den Befund-2-Bericht und stellt die richtige
  Produkt-Frage — „Dann sollte der Status in den Settings nicht ‚Bereit' sein, sondern dieser Zustand
  sauber dort gemeldet werden." Die FILE-vs-Runtime-Lücke wird damit aus der UI geschlossen: der neue
  reine `Tier3RuntimeState`-Store (eigene Prefs-Datei, OffsetStore-Präzedenz; bewusst nicht in
  SettingsStore — Runtime-Telemetrie, keine Hierarchy-Pins, kein Backup) hält den letzten
  Provider-Bau-Versuch dreistufig (UNKNOWN/BUILT/FAILED), der Service schreibt jeden Versuch (nur bei
  installiertem Modell — ohne Modell liefert createIfAvailable null ohne Exception, „built" wäre eine
  Lüge) und räumt bei Modell-Entfernung auf. Der Pref-Button: „Jetzt einrichten" / „Bereit" NUR über
  BUILT / „Start fehlgeschlagen" / „Installiert" (unverifizierte Datei, die reine
  `setupLabelFor`-Entscheidung); der Modell-Screen zeigt im FAILED-Fall die Statuszeile + den kurzen
  Fehler. Drei neue Strings in 32 Locales (CRLF-Präzedenz). Tests: `Tier3RuntimeStateRoboTest` +5,
  `Tier3ModelPreferenceTest` +4, `Tier3ModelStatusRoboTest` +4. Bump 1.5.8 -> 1.5.9 (692 -> 693) als
  eigener Commit — der 692er-Slot (Befund 2) ist am Gerät noch nicht abgenommen und fährt mit; das
  Gerät nimmt beide Runden auf einem 693-Frischinstall ab (built=true, Amber-Chips, „Der Anstrich
  eines grünen ", und der Button sagt „Bereit" nur, wenn der Provider wirklich steht). Push fährt
  der Nutzer.
  Geräterunde Befund 4 (2026-12-11, 1.5.9/693): der neue Screen-Zustand leistete sich selbst — der
  Nutzer las `ExceptionInInitializerError: null` vom Modell-Screen, die Log-Zeile benannte den vollen
  Tatbestand (`... cause=IllegalArgumentException: UNICODE_CHARACTER_CLASS flag not supported`):
  BpeTokenizer's statischer Initialisierer kompiliert den GPT-2-Pre-Tokenisierungs-Regex mit dem
  UNICODE_CHARACTER_CLASS-Flag, die API-37-Runtime des Geräts lehnt das Flag ab, die Klasse starb beim
  ersten Berühren und hinterließ den NoClassDefFoundError-Schatten aus Befund 2 — das LLM war auf dem
  Gerät nie lauffähig, die Ursprungs-Wahrnehmung vom 7.12. vollständig bestätigt. Reparatur: das Flag
  weg, seine Semantik explizit — \s/\S stehen jetzt als White_Space-Zeichenbereiche (inkl. Pythons
  001C-001F) direkt im Pattern, referenzgetreu, plattformunabhängig, ein Pattern für Tests und Gerät.
  Tests: BpeTokenizerTest +1 (der NBSP-vor-Satzzeichen-Pin — die Konstellation, die die Semantiken
  sichtbar unterscheidet). Bump 1.5.9 -> 1.5.10 (693 -> 694) als eigener Commit; die 693er-Runden
  fahren mit. Gerät: 694 frisch installieren — built=true, Button „Bereit", Amber-Chips; die
  ONNX-Session ist danach die erste wirklich unbestätigte Station auf dem Weg. Push fährt der Nutzer.
  Geräterunde Befund 6 (2026-12-11, 1.5.11/695): der Canary hielt, was er versprach — der erste
  überlebte Lauf loggte die Ursache namentlich (`OrtException: ... RotaryEmbedding ... Missing Input:
  position_ids`, identisch in Refine und Next-Word). Das q4f16-Export verlangt EXPLIZIT ein
  position_ids-Input (die Session-KDoc hatte „kein position_ids" angenommen — ein anderes
  Export-Format war deren Grundlage). Fix: position_ids je Schritt als absolute Positionen der
  aktuellen Tokens (pastLength + i, aligned mit input_ids' Sequenzlänge); attention_mask und
  position_ids nur angehängt, wenn der Graph sie deklariert. Tests: OnnxCausalLmSessionTest +2
  (Positions-Semantik). Bump 1.5.11 -> 1.5.12 (695 -> 696) als eigener Commit. Gerät: 696 frisch
  installieren, Next-Word-Setting AN — Beispielsätze: „Der Anstrich eines grünen " / „Ich habe den "
  / „Wir treffen uns am " (amber LLM-only-Chips neben den weißen Bigrammen); Refine „Anstri"/„Regenb"
  → amber Vervollständigungen. Push fährt der Nutzer.
  Geräterunde Befund 8 (2026-12-11, 1.5.13/697): Amber steht endlich — und der Nutzer meldet die
  nächste präzise Beobachtung: beim Tippen eines UNVOLLSTÄNDIGEN Wortes schlägt das LLM „bereits das
  nächste Wort" vor statt Vervollständigungen. Prüfungs-Befund: dokumentiertes Alt-Design — der
  D-4xx-Refine-Parser produzierte aus der Modell-Fortsetzung die Vervollständigung PLUS alle
  restlichen Wörter als Next-Word-Kandidaten (`"wor"` + `"ld is round"` → `["world", "is", "round"]`);
  zu seiner Bauzeit hatte das LLM KEINEN eigenen Next-Word-Pfad, das Überspill war die einzige
  Wortgrenzen-Quelle. Heute besitzt der M1-Pfad diese Produktion — das Überspill ist redundant und
  genau der gemeldete Störfall. Fix: Refine ist Vervollständigung-only — mit Composing-Token liefert
  der Parser nur `input + letter-head` (oder nichts, wenn das Modell die Token-Grenze selbst
  überspringt); die Next-Word-Produktion gehört dem M1-Pfad; der Empty-Input-Contract bleibt
  unverändert. Tests: Tier3ResponseParserTest — zwei Pins auf den neuen Vertrag umgeschrieben. Bump
  1.5.13 -> 1.5.14 (697 -> 698) als eigener Commit. Gerät: 698 frisch installieren — beim Tippen nur
  Vervollständigung-Chips (amber wenn LLM-only), keine Modell-Folgewörter mehr mitten im Wort;
  Wortende unverändert amber Next-Word-Chips. Push fährt der Nutzer.
  Geräterunde Befund 9 (2026-12-11, 1.5.14/698): zwei Befunde auf einen Streich — die Next-Word-Chips
  sind inhaltlich schwach („Dies ist die Nachricht des" → „bekannt") und poppen erst nach ~2 Sekunden
  in die Leiste. Ursachen: das INSTRUCT-Modell wurde als Roh-Text-Fortsetzer gefüttert (kein
  ChatML-Frame), und die Decode-Schleife drückte das volle 16-Token-Budget durch, egal wann die
  Antwort-Form erfüllt war — dazu der 64-Token-Familien-Backfill als CPU-Konkurrenz. Fixes: der
  Next-Word-Prompt steht im nativen ChatML-Frame (System-Disziplin + User-Auftrag + Assistant-Opener;
  Specials encodiert der Tokenizer verbatim, der Decode stoppt seit jeher auf <|im_end|>); die
  Decode-Schleife nimmt eine Form-Prüfung je Token an (answerShapeReached: ≥ bekannte + eigene,
  kommagetrennt) und endet, sobald die Antwort-Form vollständig ist; das Next-Word-Budget sinkt
  16 -> 12. Tests: Tier3NextWordPromptTest (ChatML-Pin ersetzt den Antwort:-Pin, answerShape-Pins +3),
  Tier3DecodingTest +1 (Budget 12). Bump 1.5.14 -> 1.5.15 (698 -> 699) als eigener Commit. Gerät:
  699 frisch installieren — die ms=-Zeile misst die Latenz, die raw=-Zeile liest die Qualität; die
  Mehrwert-Frage entscheidet sich auf dem Gerät. Push fährt der Nutzer.
  Geräterunde Befund 10 (2026-12-11, 1.5.15/699): „keine Amber-Chips" — und das Log zeigt den Grund:
  `answer empty raw=Der Anstrich eines grünen Tors.` — das Modell ECHOt den Kontext statt der
  Komma-Antwort (der ChatML-Frame ist token-seitig intakt — die Assets-vocab trägt die Specials mit
  ids 0/1/2; der 360M folgt der Listenanweisung schlicht nicht). Und: genau die Roh-Fortsetzung ist
  seine Stärke — „Der Anstrich eines grünen " → „Tors." war grammatisch perfekt. Nutzer-Entscheid
  (Frage A/B): **A — Roh-Fortsetzung**. Umbau: Request verliert knownContinuations; Prompt = reines
  Roh-Fenster; answerShapeReached zählt Buchstaben-Läufe; Parser = Roh-Fortsetzungs-Parser (erste
  Wörter = Kandidaten, Mindestlänge 2, Apostroph ganz, Kontextwort raus, Dedup, Cap mit frühem
  Abbruch); Answer verliert knownCount/knownForms/newWords; Dispatch ohne Known-Injektion,
  Diagnose ohne claimedKnown, TIER3_NEXTWORD_KNOWN_INJECTION entfällt. Agreement/Amber unverändert
  im Merge. Tests: Tier3NextWordPromptTest (Roh-Fenster + Wortzahl-Pins), Tier3NextWordResponseParserTest
  (komplett umgeschrieben, u. a. „Tors."-Kasus-Pin) — unterwegs zwei eigene Testfehler korrigiert.
  Bump 1.5.15 -> 1.5.16 (699 -> 700) als eigener Commit. Gerät: 700 frisch installieren — die
  WAHRHEITSSÄTZE fahren; Mehrwert-Frage via ms=/raw=. Push fährt der Nutzer.
  Geräterunde Befund 11 (1.5.16/700): die Wahrheitssätze stehen — Amber kommt — und der Nutzer peilt
  das größere Modell an („Ist es schnittstellenkompatibel?"): verifiziert modellunabhängig außer der
  hart verdrahteten Session-Architektur; Fix = Ableitung aus den Session-Metadaten (Legacy-Fallbacks
  32/5/64), arch=… in der Bau-Zeile, zweiter Download-Button (SmolLM2-1.7B-Instruct q4f16, ~1,1 GB,
  auf HF verifiziert). Tests: OnnxCausalLmSessionTest +3. Bump 1.5.16 -> 1.5.17 (700 -> 701) als
  eigener Commit. Gerät: 701 installieren, 1,7B herunterladen/importieren, arch-Zeile lesen und die
  Qualität gegen die ~1s des 360M stellen. Push fährt der Nutzer.
  Geräterunde Befund 7 (2026-12-11, 1.5.12/696): zwei Schritte weiter mit Namen — die position_ids-
  Reparatur greift (das Modell rechnet), und die nächste Schicht legt sich offen: `OrtException:
  ORT_INVALID_ARGUMENT ... embed_tokens/Gather ... idx=89320 must be within [-49152, 49151]`.
  Vokabular 49152, Index ~2×49152: die Logits des q4f16-Exports sind FLOAT32, nicht FLOAT16 — der
  Argmax las fp16-Halbwords, verdoppelte das scheinbare Vokabular und wählte aus dem Nichts (die
  sichtbaren Leisten waren reine Bigramm-/Relikt-Inhalte). Fix: dtype-bewusster Argmax — der Session
  wird der Ausgabetyp abgefragt (getOutputInfo), FLOAT16 geht den alten Pfad, alles andere liest
  plain Floats; der pure argmax-Helfer ist gepinnt. Tests: OnnxCausalLmSessionTest +2 (float32- und
  fp16-Pfad). Bump 1.5.12 -> 1.5.13 (696 -> 697) als eigener Commit. Gerät: 697 frisch installieren —
  die WAHRHEITSSÄTZE fahren („Der Anstrich eines grünen " / „Ich habe den " / „Wir treffen uns am "),
  Refine „Anstri"/„Regenb"; die Log-Richter sind jetzt `answer … raw=…` und `ms=… amber=…
  amberInBar=…`. Push fährt der Nutzer.
  Geräterunde Befund 5 (2026-12-11, 1.5.10/694): „Bereit" mit Substanz (built=true) — und die Tastatur
  stürzt bei jedem zweiten Zeichen ab (Prozesstod ohne Java-Spur; Restart-Schleife mit vier
  Provider-Bauten pro Sekunde). Die erste Generierung auf dem Gerät ist tödlich; das App-Log kann
  nativen Crash nicht sehen, und der Familien-Backfill startete ihn automatisch nach jedem
  Provider-Bau (ungated, stumm). Guard + Sichtbarkeit: Tier3RuntimeState hält In-Flight-Marker +
  persistente Crash-Serie; jede Generierung setzt den Marker vor dem Run(), jede überlebte (auch mit
  behandelter Java-Fehler) räumt ihn; hängender Marker = Prozess starb in der Generierung → Serie++,
  ab 2 parkt die Session die Generierung (crashGuard-Skips in Refine, Familien-Backfill,
  Familien-Lernen, Next-Word) — Tastatur benutzbar, LLM parkt, Recovery über Modell-Re-Import (cleart
  die Historie). Sichtbarkeit: First-Generation-Canary, je Pfad Failure-Zeilen mit Klasse+Meldung
  (der Refine-Predikt lief vorher UNBEHANDELT auf dem Executor-Thread!), Reprocess-Start/Done-Zähler,
  Build-In-Flight-Guard gegen die Vierfach-Bauten. Tests: Tier3RuntimeStateRoboTest +6. Bump 1.5.10 ->
  1.5.11 (694 -> 695) als eigener Commit. Gerät: 695 frisch installieren — bis zu zwei Abstürze, dann
  parkt der Guard (suspended=true im Log), Tastatur stabil; eine Java-Ursache stünde dann in der Log,
  sonst zeigt alles auf natives Run() (q4f16/ORT-Version). Push fährt der Nutzer.


- **D-650 [Passwortfelder-Hygiene: ein gemeinsamer `isPasswordField`-Feldbegriff in `onStartInput` (neben urlMode/emailMode, aus dem rohen InputType über `LoginFieldDetector.isPasswordField` - alle drei Passwort-Variantenfamilien inkl. VISIBLE_PASSWORD und Number-PIN), die ganze Auto-Space-Linie D-262/D-416/D-320 dort unterdrückt (kein Arming - das war schon geguardet - und kein verzögertes Einfügen mehr: die drei Materialisierungsstellen hinter dem neuen `DeferredSpacePolicy`-Gate), ausstehende Arming-Zustände sterben explizit beim Feldwechsel, und das M2-Audit über die ganze Mechanismus-Liste - Doppelt-Shift + D-646-Migration im Passwortfeld no-op, der Rest bestätigt-geguardet; D-150-Log-Ausschluss unberührt] - RESOLVED, device-confirmed (2026-12-11, Gerätezyklus auf 1.5.1/685: "Perfekt. Geht alles. Bitte abschließen." - alle Geräteläufe bestätigt): Reihenfolge-Chip 15 der erweiterten Runde, Plan `password-field-hygiene.md` nach done/ verschoben (ABGESCHLOSSEN-Header).**
  Nutzer-Anfrage (2026-12-11): "Derzeit gibt es offenbar kein spezielles Handling für Abschlusszeichen wie den
  Punkt oder das Komma in Passwortfeldern. Wenn man in einem Passwortfeld einen Punkt oder ein Komma eingibt,
  wird dahinter ein Leerzeichen erzeugt, zumindest bei Eingabe des Folgezeichens. Das ist natürlich sehr
  schlecht. Wenn die App merkt, dass das aktuell bearbeitete Feld ein Passwortfeld ist, muss dieses Verhalten
  unterdrückt werden. Evtl. trifft das auch noch auf andere Dinge zu."
  Befund (re-lokalisiert gegen 1.5.0/684): die Arming-Stelle der Auto-Space-Linie
  (`handlePunctuationDelimiter`) bypassed Login-/URL-/No-Suggestions-Felder schon immer - aber das verzögerte
  Modell liest das Dokument erst beim nächsten Zeichen frisch, und alle drei Materialisierungsstellen
  (CHAR-Zweig in `handleKey`, `appendLongPressLetter`, `commitEmoji`) hatten keinerlei Feldbewusstsein: ein
  nackter `.`/`,` vorm Cursor armierte ein `commitText(" ")` ohne jeden Guard - das Komma bedingungslos (es
  armiert nie einen Großbuchstaben, der Lowercase-Override greift also nie), der Punkt mit bewaffnetem Shift
  oder an Nicht-Satzanfang-Position - exakt das gemeldete "zumindest bei Eingabe des Folgezeichens", und
  gleichermaßen aus Zeichen, die das Feld schon vor dem Fokus enthielt. Die Credentials-Erkennung existierte
  (D-142: 0x80/0x90/0xe0, die 0xe0 kraft Wertgleichheit auch für NUMBER_PASSWORD), aber kein gemeinsamer
  Feldbegriff trug sie über die Credential-Pipeline hinaus. Das M2-Audit fand genau ein echtes
  Store-seitiges Loch: der D-646-Doppelt-Shift - im Passwortfeld KANN das Composing den maskierten
  Passwortwert tragen (der tipppfad-eigene D-62-Reclaim besitzt das Token, das die Tastatur selbst
  gestartet hat; `reclaimSuppressedForFieldKind` gated nur den Caret-Move-Pfad), ein Doppelt-Shift hätte das
  Passwort stumm hinter der Maske umgeschrieben und dann Passwort-Text in den gelernten Store migriert.
  Alles andere bestätigt-geguardet durch Lesen (stille Autokorrektur/Preview: Verbatim-Short-Circuit +
  leere Leiste; Chips aus Feld-Inhalten: `showCredentialSuggestions` → leere Liste bei PASSWORD, nur der
  D-36-Clipboard-Chip beim Eintritt - Clipboard-Inhalt, nicht Feld-Inhalt; Reclaim: D-492-Zweitgate +
  `reclaimPossible`; Lernpfade: alle hinter dem Commit-Pfad, den der Short-Circuit überspringt; §6:
  Verbatim + D-288-Guard; Glide: `glideFieldAllowed` false + `resetGlideStroke`; D-142-Capture: PASSWORD
  ausgeschlossen; D-150: `diag`-Choke-Point unberührt; D-639: store-seitig ohne Feldbezug) - die ganze
  Tabelle als Plan-Addendum §4.
  Nutzer-Calls (gebündelt, 2026-12-11, beide Empfehlungen bestätigt): (i) VISIBLE_PASSWORD bleibt
  Credential-Feld (über die bestehende Klassifizierung mit abgedeckt); (ii) Leiste wie heute - keine
  Wort-Vorschläge/-Chips aus Feld-Inhalten, Credential-Fluss nach D-142 unverändert, Clipboard-Chip bleibt.
  Umsetzung M1 (1557c2a9): `LoginFieldDetector.isPasswordField(rawInputType)` - der Helper maskiert selbst
  mit dem dokumentierten 0xff0-Literal und ist dem Bau nach konsistent mit `classify`; Service-Property
  `isPasswordField` in `onStartInput` neben urlMode/emailMode. Die Materialisierungs-Entscheidung wortgetreu
  extrahiert ins neue reine `DeferredSpacePolicy` (LoginFieldDetector-Präzedenz; der Service-Wrapper liefert
  nur die beiden Live-Lese - `isUpperArmed`, `sentenceStartBefore` - weiterhin frisch nach der
  D-416-Lese-Philosophie), mit dem Passwort-Gate IN der Entscheidung, sodass sich alle drei Stellen eine
  Antwort teilen und die Normalfeld-Tabelle vor D-650 beweisbar unverändert bleibt (Komma materialisiert
  weiter immer, D-416-followup-Override, D-404-followup-Abkürzung); `SENTENCE_TERMINATORS` wanderte mit (die
  Policy ist sein einziger Konsument). Feldwechsel räumen explizit und geordnet in `onStartInput`:
  `suppressNextReclaimSpaceReset` stirbt mit dem Feld (D-123s Flag gehört genau dem einen Reclaim-Echo des
  ALTEN Felds; bisher nur zufällig harmlos), der Space-Dot wird hier direkt geräumt statt beim ersten
  `armShiftForNextWord` des neuen Felds, und der D-416-Pending-Zustand selbst ist dokumentabgeleitet und kann
  den Dokumentwechsel nicht überleben - kein Arming-Zustand jeglicher Art kreuzt eine Feldgrenze
  (D-29/D-123-Interplay-Check des Plans).
  Umsetzung M2 (0ed99041): der Doppelt-Shift no-op im Passwortfeld (die ganze Aktion, vor Reclaim und vor
  jeder Migration) - das D-650-Prinzip erweitert D-150s "nie geloggt" und D-142s "nie gespeichert" um "nie
  gelernt, auch nicht stumm hinter der Maske umgeschrieben". Bewusst schmaler als die Login-Bypass-Bedingung:
  USERNAME/EMAIL/urlMode/noSuggestions behalten das gerätebestätigte D-646-Verhalten (der Flip dort ist eine
  schlichte Verbatim-Text-Edit des eigenen Identifiers; die Grenze steht als Kommentar an der
  Migrations-Aufrufstelle). Honest-Grenze (auch im Addendum): außerhalb des Passwort-Scope materialisiert ein
  vor Feldfokus vorhandenes Dokument-Komma in einem URL-/Benutzername-Feld weiter seinen Space beim nächsten
  Buchstaben - das M1-Gate ist absichtlich schmal; der Space-Dot leuchtet dort ohnehin nie; eigener
  Mini-Topic, falls eine Geräterunde es je sieht.
  Tests: `DeferredSpacePolicyTest` +11 (das Passwort-Gate materialisiert nie - Komma, Punkt mit Shift,
  Punkt mid-word, Zeichen-unter-Quote, kein Zeichen; die Normalfeld-Zeilen unverändert gepinnt: kein Zeichen,
  Komma-Parität, Terminator mit Shift, D-416-followup-Override, D-404-followup-Abkürzung, Terminatoren-Set
  wortgleich) und `LoginFieldDetectorTest` +6 (`isPasswordField` über den rohen InputType für alle drei
  Familien inkl. Number-PIN 0xe2 und dem VISIBLE_PASSWORD-Call, gewöhnliche Felder false inkl.
  Caps/Autocorrect-Flags über der Maske, classify-Konsistenz über jede Variation×Klasse-Kombination). Kein
  Service-Harness für die Toggle-/Trigger-Stellen (D-619/D-632/D-642/D-647-Präzedenz) - die
  Feldwechsel-Sequenz und die Leisten-/Lern-Guards sind service-seitige Zustände, abgedeckt durch die
  Ist-Zustands-Zeilen der Audit-Tabelle und die Geräteliste. Vollsuite je Variante grün (2.427 je Variante,
  0 Fehler, +17 gegenüber dem Rundenstand 2.410). Docs in diesem Commit; Abschluss-Bump 1.5.0 -> 1.5.1
  (684 -> 685) als eigener Commit nach der grünen Suite, vor dem Device-Glance-Build
  (rules/version-bump.md; die RELEASE-Variante für den Glance - das Zertifikat muss zur installierten App
  passen). Geräteläufe (Plan §3 + M2): Passwortfeld - Punkt tippen, dann Folgebuchstabe → kein Space; Komma
  tippen, dann Folgebuchstabe → kein Space; direkt durchtippen ("a.b" und "a,b") → der Wert bleibt exakt;
  normales Feld daneben unverändert (Auto-Space arbeitet wie gehabt); Gelernt-Editor enthält nichts aus dem
  Passwortfeld; Leiste spiegelt keine Passwort-Zeichen (beim Tippen leer, Clipboard-Chip beim Eintritt wie
  gehabt); Feldwechsel normales Feld → Passwortfeld lässt ausstehende Spaces sterben (der Space-Dot stirbt
  mit); Doppelt-Shift im Passwortfeld → nichts passiert (kein stummer Case-Wechsel, kein Lernen); doppelt
  gelerntes Wort daneben doppelt_shift-tauglich wie bisher. Plan-Header IMPLEMENTIERT mit Geräte-Abnahme
  ausstehend; nach der Nutzer-Bestätigung git mv nach done/ (ABGESCHLOSSEN-Header). Push führt der Nutzer
  selbst.
  Abschluss (2026-12-11, 1.5.1/685): "Perfekt. Geht alles. Bitte abschließen." - alle Geräteläufe bestätigt
  (Punkt/Komma + Folgezeichen ohne Space im Passwortfeld; a.b/a,b durchgetippt bleibt exakt; das normale
  Feld daneben unverändert; Gelernt-Editor ohne Passwort-Inhalte; Leiste ohne Passwort-Zeichen; Feldwechsel
  lässt ausstehende Spaces sterben; Doppelt-Shift im Passwortfeld tut nichts). Keine Probleme auf dem
  Glance-Build (RELEASE-Variante, Zertifikat passend zur installierten App; sha256
  f80424eaf992efe9cf7a00e889648a55b156ed8eeea4fb5b35a328bda72fc0f7, 37.467.993 Bytes, aapt2-verifiziert
  685/1.5.1). Plan `password-field-hygiene.md` nach done/ verschoben (ABGESCHLOSSEN-Header,
  ein-Datei-git-mv), History §645 + Abschluss-Absatz. Thema geschlossen.

- **D-649 [Tippzonen-Lernen konvergent statt fransend: Seed-Anker (Virtuellmasse 25 im Update-Nenner - verdünnt Neuevidenz dauerhaft, löscht nie, der Erstsatz-Blitz ist tot), Rückfeder (Taps nahe dem Seed-Strikepoint ziehen Mitte und Varianz-Überschuss distanz-proportional Richtung Seed, Gate 0.25 des Halbmaßes, Gains 0.08/0.05 - echter Bias außerhalb des Gates unberührt), horizontaler Deckel überall (0.3 wie D-397 vertikal, aus der live-Geometrie abgeleitet, die sechs 0.25-Paare bleiben), T-06 zeigt Seed-Ring + Spannungslinie; ANALYSE-ERST-Chip: Phase 1 als Plan-Addendum ohne Code, Umsetzung erst nach Nutzer-Freigabe (Variante C - Go)] - RESOLVED, device-confirmed (2026-12-11, Gerätezyklus auf 1.5.0/684: "Das Feature können wir erstmal abhaken. Das muss sich ohnehin langfristig bewähren. Es treten soweit keine Probleme auf." - Abnahme mit bewusstem Langzeit-Vorbehalt; Chip 10/D-641 bleibt bewusst für den Schlussakt geparkt).**
  Nutzer-Anfrage (2026-12-10): "Das Lernverhalten der Tippzonen müssen wir generell überdenken. Derzeit führt das
  Lernen dazu, dass die Tippzonen immer weiter ausfransen und manch Buchstaben unbedienbar werden. Entweder
  müssen wir das Lernen generell sehr stark begrenzen wie das schon auf manchen Tasten der Fall ist, oder wir
  müssen sehr klar auch das genauere Treffen einer Taste honorieren. Wenn ich also drei Mal neben die Taste
  treffe, lernt die Taste, dass ich gerne weiter draußen tippe. Tippe ich aber zukünftig zentraler, geht die
  Zone auch wieder zurück. Kalibriert man diese Triebfedern richtig aus, sollte sich daraus eine realistische
  Tippzone ergeben."
  Phase 1 (ANALYSE-ERST, explizite Nutzer-Vorgabe - kein Code, kein Bump; Plan-Addendum §5 als Docs-Commits
  a2304168/82250677): Ist-Verhalten exakt gegen den Code von 1.4.47/683 benannt - ein Treffer verschiebt die
  gelernte Mitte der getroffenen Taste um w/W seiner Abweichung, und nichts bewegt sie je zurück außer
  weiteren, gerade leichteren Treffern: weightSum wächst monoton (~1/W-Schritte nach Wochen), der Huber-Kernel
  bestraft genau die korrigierende zentrale Runde (die Frans-Cluster-Streuung floort sie auf 0.1, Frans-Treffer
  bekommen ~1 - 10:1), das Resolve-Feedback liefert Nachschub, und der ERSTE Tap einer Taste setzte die Mitte
  EXAKT auf seine Abweichung (W=0-Erstsatz-Blitz). Streuung: Floor ja, Deckel/Rückweg nein. Nachbarn fransen
  zweithändig (ihre Taps werden gestohlen und in die fransende Taste trainiert, der Nachbar verhungert).
  Kappen-Inventar komplett reaktiv (D-109/D-133/D-231/D-233/D-397 - je ein Gerätebericht, deshalb nur diese;
  horizontal 0.5 außer m/Backspace); Seed vertraut ab sofort (25 > Warmup 20), Stilwechsel/Reset ersetzen
  komplett, OffsetModel.merge unbenutzt. Diagnose-Fallback (T-06-Zonen-Dump) nicht benötigt - vollständig aus
  dem Code benennbar. Entscheidungsvorlagen A (nur Deckel - heilt nichts) / B (nur Rückfeder - horizontale
  0.5-Lücke bleibt) / C (kombiniert) mit Empfehlung C.
  Nutzer-Call (2026-12-10, nach den Vorlagen): "Variante C - Go" (Deckel + Rückfeder kombiniert).
  Umsetzung (9430e167): OffsetModel - der Welford-Kanal bleibt der Rausch-gedämpfte Lernkanal, aber der
  Mean-Schritt trägt SEED_ANCHOR_MASS 25 (= SEED_COUNT) im Nenner (dilution-only, nie löschend; asymptotisch
  n/(n+25) -> 1; drei Frans-Taps verschieben die Mitte nur noch um ~3/26 ihrer Abweichung statt sie exakt zu
  landen); applySeedSpring feuert bei Taps innerhalb CENTER_GATE_FRACTION 0.25 des Halbmaßes vom
  SEED-Strikepoint (Zentrum + Seed-Bias, D-71 - die kalibrierte Position ist die neutrale, nicht der
  geometrische Mittelpunkt) und zieht die Mitte mit SEED_SPRING_GAIN 0.08 × linearer Zentrality Richtung Seed
  plus Varianz-Überschuss mit SEED_SPREAD_SPRING_GAIN 0.05 Richtung Seed-Streuung (nur Überschuss - eine
  straffere Zone wird nie geweitet); die Feder ist der Korrekturkanal, den der Huber-Floor nicht liefern kann
  (der korrigierende zentrale Tap floort im Welford-Fold der gefransten Zone, die Feder umgeht ihn - ein
  seed-naher Tap ist geometrisch kein Ausreißer); echter Bias außerhalb des Gates feuert sie nie. unrecord
  (D-140) anker-exakt (w/(weightSum0 + A) gespiegelt), der Feder-Schritt bleibt als dokumentierter Rest
  (≤ 1 Pull pro Tap). Seed-Anker je Taste via installSeeds (PatternSeed deterministisch aus Stil + Geometrie,
  nie persistiert; UNKNOWN = neutraler Prior aus Zentrum + geometrischer Fallback-Streuung; leere Geometrie
  bewusster No-Op; Persistenzformat unberührt, alte Blobs laden weiter). AdaptKeyboardView -
  offsetModel-Setter-Hook + neues typingPattern (Service und Kalibrierung schieben es bei jeder
  Modell-Übergabe mit: onCreateInputView, reloadOffsetModel, showActualModel, previewAndConfirm,
  persistPattern), layoutKeys leitet die Anker neu ab (Key-Enlargement-Slider/Seitenwechsel inklusive); der
  horizontale D-397-Spiegel - GENERIC_HORIZONTAL_OFFSET_FACTOR 0.3 für jede CHAR-Taste der Letters-Fläche mit
  echtem Nachbar, abgeleitet aus den live keyRects (Reihen-Überlappung + gap-begrenzte Adjazenz, die
  D-361-Ableitung), die sechs bestätigten 0.25-Paare mit Vorrang; drawTouchModel zeichnet den Seed-Strikepoint
  als hohlen Ring (touchModelDot-Farbe des Skins, keine neue Ressource) und die Spannungslinie vom gelernten
  Punkt, solange er jenseits des Gates sitzt - die Feder sichtbar, die Heilung live beobachtbar. Fünf benannte
  Konstanten, bewusst keine Settings (Nutzer-Grundsatz "nicht überkomplex"; Retune falls die Geräterunde
  widerspricht).
  Tests: OffsetModelTest auf die neue Semantik umgestellt (Erstsatz-Verdünnung, identische Runs landen
  asymptotisch, Sustained-Run-Grenze, restore-gebaute Exaktheit für cappedMeanOffset/spreadFor/Merge/
  Kappen-Resolve-Zustände, Gate-außerhalb-Taps für den exakten unrecord-Restore) + fünf neue D-649-Pins
  (Seed-naher Pull mit dem Gate als Grenze, der Seed-Bias gewinnt gegen den neutralen Mittelpunkt, die
  Spread-Feder schrumpft Überschuss und weitet nie, der dokumentierte unrecord-Rest, installSeeds-Roundtrip +
  UNKNOWN räumt + leere Geometrie als No-Op); AmbiguityBandsTests zwei modellverschobene Inferenz-Tests auf
  restore-gebaute Zustände; neues HorizontalCapRoboTest pinnt den generischen 0.3-Clamp, den D-233-Vorrang und
  die reihenend-isotrope Seite über glideKeyGeometrys öffentliche Naht. Vollsuite je Variante grün (2.410 je
  Variante, 0 Fehler, +8 gegenüber dem Rundenstand 2.402). Docs in diesem Commit; Abschluss-Bump 1.4.47 ->
  1.5.0 (683 -> 684 - der Minor erneut erhöht laut Nutzer-Call 2026-12-10, verankert in
  rules/version-bump.md) als eigener Commit nach der grünen Suite, vor dem Device-Glance-Build
  (rules/version-bump.md; die RELEASE-Variante für den Glance - das Zertifikat muss zur installierten App
  passen). Geräteläufe (Plan §3 + Addendum §5.6): gefransete Taste bewusst zentral/seed-nah tippen -> die
  Zone zieht sichtbar zurück, T-06 zeigt Seed-Ring + schließende Ellipse (Spannungslinie schrumpft); echter
  Bias-Schreiber behält seine Zone; andere Tasten unberührt; horizontaler Drift einer Reihenrand-Taste stoppt
  bei 0.3; Bestands-Fransen heilen selbst (häufige Tasten binnen eines Tages, seltene in 1-2 Wochen), kein
  Reset nötig - der D-237-Reset bleibt Sofortmaßnahme für Extremfälle. Plan-Header IMPLEMENTIERT mit
  Geräte-Abnahme ausstehend; nach der Nutzer-Bestätigung git mv nach done/ (ABGESCHLOSSEN-Header). Push
  führt der Nutzer selbst.
  Abschluss (2026-12-11, 1.5.0/684): "Das Feature können wir erstmal abhaken. Das muss sich ohnehin
  langfristig bewähren. Es treten soweit keine Probleme auf." - keine Probleme auf dem Glance-Build
  (RELEASE-Variante, Zertifikat passend zur installierten App; sha256 5a198171982ba8490aa3420c55a56074374e5d0a079be25a96c189b6921cbe28,
  37.467.993 Bytes, aapt2-verifiziert 684/1.5.0), das Thema ist abgehakt mit bewusstem Langzeit-Vorbehalt -
  die konvergente Dynamik ist von der Konstruktion her graduell (häufige Tasten heilen binnen eines Tages,
  seltene in 1-2 Wochen), und die fünf benannten Tuning-Konstanten (CENTER_GATE_FRACTION,
  SEED_SPRING_GAIN, SEED_SPREAD_SPRING_GAIN, SEED_ANCHOR_MASS, GENERIC_HORIZONTAL_OFFSET_FACTOR) sind die
  gezielt einzelnen Stellen für einen Retune, falls das Langzeit-Bild widerspricht. Plan
  `touch-zone-learning-rethink.md` nach done/ verschoben (ABGESCHLOSSEN-Header, ein-Datei-git-mv),
  History §644 + Abschluss-Absatz. Thema geschlossen.


- **D-646 [Doppel-Shift-Case-Migration: die nachträgliche Case-Änderung migriert die Lern-Evidenz - gelernter Eintrag recaset atomar (Freq/Tags/Lemma erhalten, D-639-`user_edited`-Stamp als Stock-Purge-Schutz), gebündeltes Wort lernt den neuen Case direkt als bewusster Override (Nutzer-Call, kein D-606-Chip), Rückweg löscht den Override ohne Blacklist-Eintrag, weder-noch schreibt nichts; Bigramme/Trigramme bleiben (Fold-Keys, `canonicalWordFor` resolviert die neue Surface), Pending-Zähler unberührt] - IMPLEMENTIERT, Geräte-Abnahme ausstehend (2026-12-10, Reihenfolge-Chip 12 der erweiterten Runde; Chip 10/D-641 bleibt bewusst für den Schlussakt geparkt; Plan `double-shift-case-round.md` bleibt bis zur Geräte-Bestätigung in doc/plan/).**
  Nutzer-Anfrage (2026-12-10): "Wenn ich ein Wort nachträglich mit doppel Shift im Case anpasse, müssen die
  Learnings und Bigramme angepasst werden. Heißt: Unlearn auf dem vorherigen Case und Learn auf dem neuen."
  („Leanings" des Nutzers = Learnings gedeutet; Touch-Zonen sind per-Key und case-fremd - bewusst nicht Teil
  dieser Migration.) Befund re-lokalisiert gegen 1.4.46/682, vor dem Anfassen: der Doppel-Tapp-Pfad
  (handleShift -> toggleWordStartImmediate -> flipFirstInComposing, `WordEndShift.flipFirst`) änderte nur
  den Text - der case-locked Commit läuft verbatim über `commitVerbatim` -> `learnWord`, dessen
  LEARNED-Zweig die gelernte Zeile mit ihrer festgeschriebenen Schreibweise verstärkt: ein gelerntes "msci"
  blieb "msci", egal wie oft der Nutzer den Text zu "MSCI" kippte - die gemeldete Lücke. Override-Territorium
  (D-264/D-439), D-606 (Bestätigungs-Chip + case-sensible Blacklist), D-639-Purge (verschont
  `user_edited`-Zeilen), fold-keyed PendingLearnStore und Bigramm-/Trigramm-Tabellen mit
  `canonicalWordFor` verifiziert; `reclaimWordAtCaret` als gemeinsamer Trichter von Manuellem
  Reclaim-Chip, Reaktiv-Reclaim und Backspace-Reclaims bestätigt.
  Nutzer-Call (2026-12-10, gebündelt vor dem Bau der betroffenen Teile): der Override auf gebündelten
  Wörtern lernt DIREKT (Empfehlung des Plans übernommen - Doppel-Shift ist stärkere, explizitere Intent
  als das stille Tippen, für das D-606 die Bestätigung erfand); die Tip-Texte sind freigegeben mit
  "groß/klein" statt "den Case".
  Umsetzung (5ca12b69): `CaseLearningMigration` (Dictionary-Paket, Sqlite-getypt wie
  `LearnedStockPurge`s Sweep-Parameter) mit vier dokumentierten Ausgängen - Zweig 1 recaset den gelernten
  Eintrag atomar (`recaseLearnedWord` + `markLearnedUserEdited`, das Editor-Save-Paar; Freq/Tags/Lemma
  erhalten, `last_touched` refreshed), der Stamp ist der D-639-Purge-Schutz, wenn ein künftiges
  Pack-Update genau die neue Schreibweise liefert (die recaste Surface weicht dem heutigen Bundle
  konstruktiv - eine mit der gebündelten identische Surface ist Zweig 3); Zweig 2 lernt den neuen Case
  eines gebündelten Worts als expliziten D-264/D-439-Override in einem `learn()`-Write (Seed-Freq 1,
  kein eigener N-Gramm-Kontext, gleicher Stamp; auch über ein D-606-Casing-Veto hinaus - das Veto regelt
  stille Promotions, der Hand-Flip ist die spätere stärkere Entscheidung - aber nie über die
  Wort-Blacklist: ein endgültig abgelehntes Wort bleibt abgelehnt); Zweig 3 ist der Rückweg - Override
  vorhanden und der Flip zurück auf den gebündelten Case löscht den Eintrag via `forget()`, bewusst OHNE
  Blacklist-Eintrag (eine bewusste Rücknahme ist keine Ablehnung); Zweig 4 (weder gebündelt noch gelernt,
  oder die Zeile trägt den neuen Case bereits) schreibt nichts und ist dokumentiert. Service:
  `toggleWordStartImmediate` fängt das Pre-Flip-Token und hängt nach dem echten Flip
  `migrateLearnedCasing` an - die Entscheidungslektüre wartet unter `dictionaryWriter.
  awaitWritesTouching` (die learnWord/D-606-Await-Konvention, PR 33s geordneter Writer), die Migration
  läuft als EIN Write-Task in einer non-exklusiven `inWriteTransaction`, geordnet mit jedem anderen
  Dictionary-Write, sodass die Verstärkung des eigenen Commits dahinter durchläuft (deren `awaitIdle`);
  der millisekunden-kurzlebige In-Memory-Bootstrap-Store wird übersprungen und dokumentiert.
  Tests: `CaseLearningMigrationRoboTest` +6 (Recase mit Freq-Erhalt + Bigramm-/Trigramm-Resolution der
  neuen Surface + Purge-Überleben, Direkt-Lern-Override mit Purge-Überleben, Rückweg mit N-Gramm-Fallback
  und ohne Blacklist-Zeile, Ohne-Evidenz-No-Op, Bereits-gespeicherten-Case-No-Op, Blacklist-Veto).
  Gezielte Suiten grün (CaseLearningMigrationRoboTest, SqliteDictionaryStoreRoboTest). Kein Bump in
  diesem Commit.


- **D-647 [Doppel-Shift-Case-Tips: zwei einmalige Tips auf dem generischen FeatureTips-Kanal - Tip A (CASE_CHANGE) armiert nach dem ersten abgeschlossenen nachträglichen Case-Wechsel und erklärt den Trick in voller Breite (Weiterkippen, Lern-Daten wandern mit), Tip B (RECLAIM_CASE) armiert beim ersten erfolgreichen nachträglichen Reclaim und lehrt genau diesen Trick; Unterdrückungsregel: ist der Case-Wechsel direkt demonstriert (Tip A gefeuert), armiert Tip B nie - die Demonstration ersetzt die Lehre] - IMPLEMENTIERT, Geräte-Abnahme ausstehend (2026-12-10, Reihenfolge-Chip 12 der erweiterten Runde).**
  Nutzer-Anfrage (2026-12-10): "Wenn ich nachträglich mit Doppel-Shift den Case ändere, soll ein
  entsprechender Tip of the Day angezeigt werden. Ein weiterer Tip of the Day soll genau darauf
  aufmerksam machen: Wenn ich ein Wort nachträglich reclaime, soll der Tip sagen, dass man mit
  Doppel-Shift den Case ändern kann. Macht man das direkt, wird der Tip über die Aktion unterdrückt."
  Umsetzung (67f9b15a): zwei `FeatureTipId`-Einträge in der D-619/D-632/D-642-Arming-Form - CASE_CHANGE
  armiert in `toggleWordStartImmediate` nach dem Migrations-Aufruf des echten Flips (Text-Rewrite und
  Migration haben beide gelaufen, der Takeover landet beim nächsten ordentlichen Refresh, nie über dem
  Aktionsmoment selbst); RECLAIM_CASE armiert beim ersten erfolgreichen nachträglichen Reclaim - der
  Success-Tail von `reclaimWordAtCaret`, nach dessen eigenem `refreshSuggestions`, ganz gleich welcher
  Pfad den Reclaim ausführte (Manueller Reclaim-Chip, Reaktiv-Reclaim am Caret, Backspace-Reclaims -
  alle laufen durch die eine Funktion). Die Unterdrückungsregel als reine `DoubleShiftTipPolicy` über
  die frische `FeatureTipStore.isShown(CASE_CHANGE)`-Lektüre an der Arming-Stelle (nie gecacht, der
  Reset im Feature-Katalog wirkt ohne Neustart), und der interne Reclaim des Doppel-Shifts reicht
  `fromDoubleShift` durch, damit der Mid-Action-Reclaim Tip B nie für genau den Flip armieren kann, den
  der Nutzer gerade ausführt. Strings: `d647_tip_case_change_chip` + `d647_tip_reclaim_case_chip` in
  allen 32 Locale-strings.xml (EN + DE-Wortlaut nach dem Nutzer-Call - "groß/klein" statt "den Case" -,
  die 31 Übersetzungen via scratchpad/d647_strings.py, bytewise CRLF-erhaltend vor dem schließenden
  resources-Tag, je genau +2 Zeilen, CRLF-Zahlen je Datei verifiziert, Terminologie je Locale von den
  f34-Strings desselben Features gespiegelt; Entwürfe nach der D-478-Regel). Tests: `FeatureTipsTest` +2
  (beide Tips armieren genau einmal wie jeder Ereignis-Tip - Ein-Aktiv-Verweigerung, Budget, Re-Arm -
  plus Unterdrückungs-Pin: Tip B armiert nur, solange der Case-Wechsel NICHT demonstriert ist) und der
  strukturelle Store-Key-Pin erweitert (`feature_tip_shown_case_change` +
  `feature_tip_shown_reclaim_case`); `UiLocaleConsistencyTest` grün (32 Locale-Ordner, gleiche Namen +
  Platzhalter). Kein Service-Harness für die Trigger-Stellen (D-619/D-632/D-642-Präzedenz). Vollsuite
  je Variante grün (2.402, 0 Fehler, +8 gegen den Vorrundenstand 2.394). Abschluss-Bump 1.4.46 -> 1.4.47
  (682 -> 683) als eigener Commit nach der grünen Suite, vor dem Device-Glance-Build (Release-Variante
  für den Glance - das Zertifikat muss zur installierten App passen; rules/version-bump.md).
  Geräteläufe: Wort tippen/committen -> Doppel-Shift -> die Folge-Wort-Chips respektieren den neuen
  Case; Gelernt-Editor zeigt die neue Schreibweise (mit Flag-Schutz gegen den Stock-Purge); Pack-Update
  frisst die recaste Zeile nicht; gebündeltes Wort -> Doppel-Shift erzeugt den Override direkt
  (Nutzer-Call); Rückweg (Override -> Stock-Case) löscht den Override; Tips je Regel einmalig;
  Reclaim-Tip armiert nie nach einer demonstrierten Case-Änderung. Push fährt der Nutzer selbst.


- **D-645 [E-Mail-Komma: `@` trägt das Komma als einzelne rechte Ecke (Geradeaus-Langdruck-Release tippt den Empfänger-Trenner, kein Popup — die D-634-Form), die Minus-Taste bleibt die Voll-Taste (Tap `-`, Langdruck-Release `_`) und zeigt das Plus als linke Ecke; alle vier Zeichen sichtbar, je genau einmal] - RESOLVED, device-confirmed (2026-12-10, Gerätezyklus auf 1.4.43/679: "Gut, so gefällt mir das. Bitte abschließen."): die E-Mail-Unterreihe hatte nie ein Komma (die Komma-Taste der Buchstabenreihe ist dort das `@`), To-Felder mit mehreren Adressen waren nicht tippbar.**
  Nutzer-Anfrage (2026-12-10): "Auf der E-Mail-Tastatur fehlt die Möglichkeit ein Komma zu tippen. Wenn ich mehrere Adressen in ein Feld eingeben will, werden sie per Komma getrennt. Bitte mach mir einen Vorschlag, wo es am besten unterzubringen ist." Plan `email-mode-comma.md` (Topics-Zeile im Einführungs-Commit dcce3e9e, nächste freie D-646); Befund: `emailBottomRow` (eine geteilte Reihe aller sechs Geometrien, Summe 8.6), D-499-`@`-Popup `[- _ +]` mit `-` als Langdruck-Default, D-632-Sofortwisch im E-Mail-Modus bewusst aus, Popups nur per Langdruck.
  Calls im Dialog (vier Schärfungen, alle 2026-12-10): (1) Nutzer-Umtaufe statt Plan-Empfehlung — `@` nur noch das Komma als Ecke, `-`/`_` als redundant auf der Nachbartaste verworfen, Minus-Taste bleibt wie sie ist und bekommt das Komma als linke Ecke; (2) "Das Minus ist einfach zu wichtig für so viele Adressen. Braucht man dauernd. Das Komma eher selten." — der Bindestrich bleibt Voll-Taste, kein Tap für das Komma; dazu `+` zunächst hinter `_` als drittes Alt auf die Minus-Taste; (3) "Nein, anders. Das Plus kommt als linkes Eck-Symbol auf At. Dann sind alle Zeichen sichtbar." — Finalstand: `@` mit `+` | `,`, Minus mit `,` | `_`, jede der vier Popup-Zellen ein sichtbarer Ecken-Glyph. (4) „Da ist jetzt etwas schief gelaufen. Das Komma ist jetzt redundant auf At und Minus. Ist irgend ein Zeichen entfallen, was hier vorher erreichbar war?“ — Ent-Redundanz: das `+` wandert als linke Ecke auf die Minus-Taste, das Komma bleibt nur rechts auf `@`. Analyse-Antwort vorab: KEIN Zeichen war entfallen (alle vier vor der Runde erreichbaren Zeichen blieben erreichbar, `+` sogar schneller geworden — ein Slide links statt zwei Slides rechts im alten Popup); die Redundanz war real. Bewertung (Agent): zustimmend zu allen vier Stufen, mechanisch vor dem Bau verifiziert (`isDualCornerStraddle` erkennt die Straddle-Form über leftHint/hint, die D-526-Eckreihe wählt die rechte Ecke als Release-Default vor); D-499s Komma-Ausschluss gilt für EINE Adresse, das Feld trägt mehrere — bewusst supersediert, `:` `;` bleiben überall draußen.
  Umsetzung (05dbc32c, Korrektur 62447c73): `KeyboardLayout` — `EMAIL_COMMA_ALT`/`EMAIL_PLUS_ALT` als benannte Ecken, `EMAIL_AT_ALTERNATIVES` mit der Korrektur ganz entfallen (die Erstform `["+", ","]` kam nie über den 1.4.42-Glance hinaus, die KDoc-Archäologie wanderte in die Konstanten), `EMAIL_DASH_ALTERNATIVES = ["+", "_"]`, `emailBottomRow` baut `@` als Einzel-Ecken-Taste (Langdruck committet das Komma direkt ohne Popup) und die Minus-Taste als Dual-Corner-charKey; Gewichte und Strich-Finanzierung (1.4 + 1.8 = 3.2) unberührt, kein Gesten-/String-/Setting-/Tip-Code, D-632 weiter aus im E-Mail-Modus.
  Tests: die zwei alten Pins in `KeyboardLayoutTest` als D-645-Pins neu geschrieben (Einzel-Ecken-Direkt-Commit-Pin über `longPressSymbol`, Straddle-Pin auf das `+ | _`-Paar über `HorizontalLongPressPopup.isDualCornerStraddle`); Reihenform-/TLD-/URL-Prioritäts-Pins und die fünf Geometrie-Sonden unverändert grün. Gezielte Suiten grün vor den Code-Commits, Vollsuite je Variante grün (2.384, 0 Fehler, netto 0 — zwei Pins als zwei neu). Bumps 1.4.41 -> 1.4.42 (677 -> 678, Erstform) und als Nachfolge-Bump 1.4.42 -> 1.4.43 (678 -> 679, die Korrektur — der 1.4.42-Glance wurde vor jedem Gerätezyklus überholt, das D-632/D-634-Muster) je als eigener Commit nach der grünen Suite, vor dem Device-Glance-Build (rules/version-bump.md); Plan-Header IMPLEMENTIERT mit Geräte-Abnahme ausstehend, der Plan bleibt in doc/plan/ bis zur Nutzer-Bestätigung (dann git mv nach done/ mit ABGESCHLOSSEN-Header). Geräteläufe: Plan §6 (Reihe `!?#` · `@` · `-` · Space · `.` · ↵; `@` zeigt `,` rechts, Minus zeigt `+` links und `_` rechts — je genau einmal sichtbar; Langdruck `@` — Geradeaus-Release `,` direkt ohne Popup; Langdruck Minus — Geradeaus-Release `_` wie vor D-645, Slide links `+`; D-636-Schalter verdeckt die Glyphen ohne die Wege zu berühren; griechische Stichprobe). Push fährt der Nutzer selbst.
  Abschluss (2026-12-10, 1.4.43/679): "Gut, so gefällt mir das. Bitte abschließen." - die korrigierte Form ist damit bestätigt (@ mit dem Komma als einzelner rechter Ecke und Direkt-Commit auf den Geradeaus-Release ohne Popup; Minus-Taste mit `-` Tap, `+`/`_` Ecken und unverändertem Release-Default; alle vier Zeichen je genau einmal sichtbar). Plan `email-mode-comma.md` nach done/ verschoben (ABGESCHLOSSEN-Header, ein-Datei-git-mv), History §639 + Abschluss-Absatz. Thema geschlossen.


- **D-632 [Punkt/Komma Sofort-Alt-Popup per Wisch: eigene KeyGesture-Aktion OPEN_ALT_POPUP für die beiden CHAR-Tasten, per-key Schwelle in der verallgemeinerten 44-dp-Klasse, Popup über den Long-Press-Pfad inkl. D-614, ALT_SWIPE-Tip] - RESOLVED, device-confirmed (2026-12-07, §631 + Gerätezyklus auf 1.4.30/666: "Super gut. Funktioniert genau so wie es soll." - Popup öffnet sofort mitten im Wisch, Auswahl ohne Wartezeit, Seitenwechsel/Sprachwechsel/Ausblenden unverändert, D-614-Totzone spürbar, Tip einmalig).**
  Nutzer-Anfrage (2026-12-07, Reihenfolge-Chip 3 des Elf-Task-Batch, Plan `period-comma-alt-swipe.md`): "Auf dem Punkt und dem Komma auf der Hauptseite wäre es gut, wenn es ein Swipe ohne weitere Verzögerung das Alt-Popup aufrufen würde, also unter Umgehung/Ignorierung der Swipe-Geste für den Page Wechsel." - Punkt (`! . ?`, D-51-Ordnung) und Komma (`/ - , : ; _`, D-499) sind heute reine Long-Press-Popups, ihre Horizontal-Wische fallen durch die D-19-Flächenregel in der Feld-Klasse; beides kontert den Sofort-Popup-Wunsch. Befund vor dem Anfassen re-lokalisiert, alle Zeilenangaben bestätigt.
  Umsetzung, zwei Code-Commits: (1) 90e96f95 Geste + Schwelle - KeyGesture.resolve bekommt den char-Parameter (die Kategorie CHAR allein kann Punkt/Komma nicht von anderen CHAR-Tasten unterscheiden) und die OPEN_ALT_POPUP-Regel, eingerankt HINTER der G-03-DOWN-Prüfung (der Abwärts-Ausblendung bleibt der globale Escape Hatch; die Plan-Rang-Sätze nennen nur die UP- und die D-19-Regel) und VOR der §48-UP-Regel (Aufwisch auf `.` schlägt die Settings-Reihe, Plan §3-Pin) und der D-19-Regel; URL/E-Mail-Mode und jede Nicht-Letters-Fläche bleiben unberührt über das gemeinsame Prädikat `KeyGesture.isAltPopupSwipeKey` (deren Punkt-Tasten tragen die TLD-Popups mit eigener Mechanik, die D-143/D-158-Form), NONE trägt nichts. Die View konsumiert den OPEN_ALT_POPUP-Befund selbst (das Popup ist View-Mechanik; der Service-Zweig ist eine dokumentierte defensive `false` für die erschöpfende when-Form): ein Stroke, der die per-key-Distanz mitten im Zug räumt, öffnet das Popup DORT (Long-Press-Arm stirbt, Öffnung über den exakten Long-Press-Pfad - openPopup, D-44-Zentrierung, D-451-Open-Haptic - der laufende Touch wird zur Popup-Auswahl-Ziehung mit D-614-Hysterese, der Release committet die erreichte Zelle), und der Schnipp-Fall (kein MOVE räumte die Linie mitten im Zug) wird am Release vervollständigt (öffnen, Zelle am Release-Punkt wählen, committen - was derselbe Wisch eine Spur langsamer live getrieben hätte). Die D-380-Smear-Frage (§2.3) wie empfohlen entschieden - wie Space: die Wische sind bewusst, Bewegung allein (Taste verlassen oder über den Slop) cancelt den Long-Press-Arm; ruhiges Halten öffnet weiter den gewöhnlichen Long-Press-Weg. Die D-631-44-dp-Klasse zur gemeinsamen per-key-Klasse verallgemeinert (`wordDeleteSwipeThresholdPx` -> `perKeySwipeThresholdPx`, die Chip-2-Klasse wiederverwendet statt eines zweiten parallelen 44-dp-Konstanten) und `SwipeThreshold.requiredTravelPx` bekommt char/surface/urlMode/emailMode, sodass Policy und Schwelle über dasselbe Prädikat nie auseinanderlaufen. (2) d2bf1881 Tip - die neue FeatureTipId `ALT_SWIPE`, armiert beim ersten Wisch-Öffnen (die View-Seam `OnAltSwipeListener` feuert von beiden Öffnungsstellen, Arming beim ÖFFNEN nie beim Commit - die D-619-Form; in der Emoji-Suche gecaptured), Kanal deckt Store-Flag/Backup-Ausschluss/resetAll/Budget automatisch, ein Chip-String in allen 32 Locale-Dateien via scratchpad/d632_strings.py (byteweise CRLF-erhaltend).
  §2.4, der eine Nutzer-Call, in der Session gestellt und beantwortet: keine Ausweitung auf alle Buchstaben-Tasten bei ausgeschaltetem Seitenwechsel-Wisch - **nur Punkt/Komma** (Plan-Empfehlung gefolgt, bewusst nicht gebaut).
  Tests: KeyGestureTest +2 (alle Popup-Richtungen inkl. Aufwisch-schlägt-Settings-Reihe-Pin, DOWN bleibt Ausblendung, NONE bleibt tot, andere Buchstaben-/URL-/E-Mail-/Symbols-Tasten unverändert), SwipeThresholdTest +3 (die per-key-Klasse für beide Tasten in jeder Popup-Richtung, breitenunabhängig; DOWN behält die Feld-Distanz; die Gate-Pins), FeatureTipsTest +2 (der neue Tip armiert genau einmal; jede Id leitet einen eindeutigen KEY_PREFIX-Store-Key ab - der strukturelle Pin hinter "resetAll() deckt ihn"), UiLocaleConsistencyTest grün. Volle Suite grün je Variante (2.155, 0 Fehler; +7 gegenüber dem 1.4.29-Stand). Abschluss-Bump als eigener Commit nach der grünen Suite, vor dem Device-Glance-Build (rules/version-bump.md); Geräteläufe: Plan §6 (Popup sofort, Auswahl ohne Wartezeit, Seitenwechsel unverändert, D-614 spürbar, Tip einmalig); Push fährt der Nutzer selbst.
  Gerätezyklus (2026-12-07, 1.4.30/666, §631): "Super gut. Funktioniert genau so wie es soll." - alle fünf Checks der Plan-§6-Checkliste auf dem Gerät bestätigt: der Wisch über Punkt/Komma öffnet das Alt-Popup sofort (keine Long-Press-Wartezeit), die Auswahl (`!`/`?` bzw. `/` `:` `;` `_` `-`) committet ohne Wartezeit, der Seitenwechsel auf den anderen Tasten bleibt unverändert, die D-614-Totzone wirkt, der ALT_SWIPE-Tip erscheint genau einmal. Plan `period-comma-alt-swipe.md` nach done/ verschoben (ABGESCHLOSSEN-Header), History §631 + Bestätigungs-Absatz. Push fährt der Nutzer selbst.
  Nachfassen (2026-12-08, Feld-Feedback einen Tag nach der Abnahme, 35ebffe8): langsames Smieren Richtung Backspace/Enter verzögerte das Popup "ewig - scheinbar bis ich still halte und dann erst nach der Longpress Verzögerung" ("Ich laufe oft da rein") - die §5-Punkt-4-Entscheidung (wie Space) hatte den Long-Press-Arm beim ersten sub-Distance-Movement killen lassen, das Popup kam dann erst bei der 44-dp-Distanz, für kurze langsame Smiere sehr spät oder nie. Korrektur: die Punkt/Komma-Tasten zurück in den gewöhnlichen D-380-else-Zweig - der Arm überlebt das Smieren, das Popup öffnet bei der ab ACTION_DOWN zählenden Long-Press-Verzögerung mitten im Zug und der Zug läuft als Popup-Auswahl weiter; die Begründung des ursprünglichen Calls entfällt konstruktiv, weil mit der Sofort-Wisch beide Auslöser dasselbe Popup öffnen. Regel nach dem Fix: das Popup öffnet, was zuerst kommt - per-key-Wisch-Distanz (instant) oder ab-Tab-Down-zählende Long-Press-Verzögerung. Sofort-Wisch, Stillhalt-Long-Press und G-03 unverändert; View-Glue only, nichts zu pinnen (kein View-Harness-Präzedenz); Suite grün (2.155 je Variante, 0 Fehler, unverändert); Follow-up-Bump 1.4.30 -> 1.4.31 (666 -> 667); Geräterunde auf 1.4.31/667.
  Gerätezyklus des Nachfassens (2026-12-08, 1.4.31/667, §631): "Funktioniert perfekt. Gerne abschließen." - der Repro behoben (das Popup kommt ab dem Aufsetzen, mitten im langsamen Smieren), Sofort-Wisch, Stillhalt-Long-Press und die Umgebung (Seitenwechsel, Sprachwechsel, Ausblenden) unverändert. Thema geschlossen.


- **D-631 [Backspace-Wortlösch-Wisch (G-02) wirkt nicht: eigene Schwellen-Klasse für DELETE, Hold-Suppression aus der v1.0.93-Regression restauriert, gerichteter Stroke beendet den Repeat] - RESOLVED, device-confirmed (2026-12-07, §630 + Gerätezyklus auf 1.4.29/665: "Das funktioniert ganz wunderbar. Das können wir abschließen." - langsamer Zug und schneller Wisch löschen das letzte Wort inkl. Zwischenraum, das Halten bleibt beschleunigend und release ohne Extra-Zeichen, Slide-off löscht weiter, rechts bleibt tot): der GESTURE_WORD_DELETE-Tip (D-626-Queue, f10) beschreibt ab jetzt ein funktionierendes Feature.**
  Nutzer-Anfrage (2026-12-07, Reihenfolge-Chip 2 des Zehn-Task-Batch, Plan `backspace-word-delete-swipe.md`): "Es gibt bereits eine Funktion, dass Swipe left auf Backspace das ganze letzte Wort löschen soll. Das funktioniert nicht. Wir müssen das analysieren und beheben." - G-02, beworben als f10 (D-625/D-626); der GESTURE_WORD_DELETE-Tip aus der D-626-Queue existiert bereits, kein neuer Tip - die Runde macht das Versprechen ehrlich.
  Befund re-verifiziert, bevor etwas angefasst wurde (Plan-Analyse ist kein Grundtruth): Policy-Kette intakt (KeyGesture DELETE+LEFT -> DELETE_WORD, Service handleSwipe -> deleteWord mit WordBoundary). Killer 1 die Feld-Schwelle: der Wortlösch-Wisch reiste in der Feld-Klasse - max(110dp, 3 Tastenbreiten) × 0,85 (D-57-Seiten-Trim) × D-508-Nutzer-Scale = 93,5px auf 360px Tastaturbreite, gut ein Drittel der Tastatur, für eine Taste am äußersten Rand; G-01 cleared bei 50,6px. Killer 2 der D-07-Repeat - wobei die Nachverfolgung den Plan selbst überholte: die Release-Suppression via `backspaceRepeated` ist seit v1.0.93 STRUKTURELL TOT, weil `cancelBackspaceRepeat()` (D-414-followup, 6deca473) das Flag am Anfang jedes ACTION_UP resettet, bevor das Gate es liest. Zwei lebende Folgen: jedes Hold-Release feuerte ein Extra-Einzellöschen obendrauf (das D-07-Versprechen monatelang still gebrochen), und §2.3s Prämisse ("der Repeat unterdrückt die Klassifikation") hatte nichts mehr zum Freigeben. Re-lokalisiert: Policy im Paket `gesture` (nicht `keyboard`), Repeat-Arm nach BackspaceRepeat.INITIAL_DELAY_MS = 400ms (nutzerkonfigurierbar 200-800ms), nicht nach der Long-Press-Verzögerung.
  Umsetzung je Plan §2, vier Code-Commits: (1) X-01-Diagnose am Release-Entscheid (7725432a, kein Verhalten): releaseSwipe/releaseTap/holdRelease/dropSwipe mit Pre-Cancel-Repeat-Capture (das Flag AM Gate liest immer false - der Log zeigt die Wahrheit), swipeGate (Richtung, Weg, effektive Schwelle, Urteil) an beiden Exits von swipeDirectionIfFarEnough - verbose nur im Release-Dispatch, das ACTION_MOVE-Long-Press-Gate bleibt per-move stumm. (2) §2.2 (161a96df): Required-Distance-Selektion wörtlich extrahiert ins pure `gesture/SwipeThreshold` (das SwipeGesture/TouchSequenceTracker-Muster), Wortlösch-Wisch in die eigene 44dp-Welt neben der Space-Basis - breitenunabhängig, D-508-skaliert, SwipeThresholdTest +6 Pins; D-380-Smear und Touch-Slop unberührt (Sub-Distance-Drift klassifiziert als nichts, der 44px-Richtungs-Floor des Classify-Schritts hält die Untergrenze), rechts bleibt NONE, D-248 unberührt, URL/E-Mail-Mode erlaubt (Plan §2.4, bewusst). (3) D-07-Restaurierung (c3437e91): `backspaceHoldFired` (Set am ersten Tick, Reset nur in beginPress - das D-30-Präzedenz -, überlebt den Cancel-Reset bewusst) bewacht den Tap-Fallback statt des toten Flag-Reads; das Release-Gate verliert den toten Term auf der Swipe-Eligibility-Seite (ein gehaltener Backspace mit echter Bewegung klassifiziert wie jedes andere Release, das Continuity-Gate entscheidet weiter); der D-539-Stranded-Press-Drop läuft über dasselbe Flag. D-340 unberührt. (4) §2.3 (631e4cac): das ACTION_MOVE-Cancel teilt nach Intent - vor dem ersten Tick cancelt Bewegung den ausstehenden Repeat wie bisher (D-340); nach Ticks nur noch eine Bewegung, die die Taste verlässt UND die Wisch-Distanz bereits räumt (exakt die D-380-Leiste für "deliberate gesture, not smear"), beendet den Repeat und gibt die Release-Klassifikation frei. Stillhalten bleibt beschleunigtes Löschen (D-07), Sub-Distance-Slide-off löscht bis zum Lift (D-340 wörtlich), gerichteter Stroke löscht das Wort - beides koexistiert auf einer Taste.
  Tests: SwipeThresholdTest +6 (D-631-Klasse 44dp breitenunabhängig, D-508-Skalierung, Floor-Form dokumentiert; Sprache-/Seiten-/Vertikal-Klassen in der alten Kalibrierung gepinnt). Volle Suite grün je Commit (2.148 je Variante, 0 Fehler; +6 gegenüber dem 1.4.28-Stand). Kein Service-Harness (D-612/D-614/D-617/D-618/D-494-Präzedenz); die Geräterunde ist die Abnahme (Plan §3).
  Gerät (Nutzer-Zyklus auf 1.4.29/665): (a) Wort löschen - Backspace tippen, kurz anlanden lassen, dann in ruhigem Zug nach links ziehen bis deutlich über eine Tastenbreite (≥ ~1,2 Tastenbreiten Weg): das letzte Wort inkl. Zwischenraum ist weg; (b) schneller Wisch (<400ms) nach links: gleiches Ergebnis; (c) Halten ohne Bewegung löscht weiter beschleunigend (erst Zeichen, nach ~18 Zeichen wortweise) und beim Loslassen kommt KEIN Extra-Zeichen mehr weg - das ist der v1.0.93-Regression-Fund derselben Runde; (d) Halten und langsam schräg/unten vom Key rutschen: der Repeat läuft weiter bis zum Lift (D-340, unverändert); (e) Wisch rechts auf Backspace: nichts außer einem gewöhnlichen Tap. Das Log (Einstellungen → Diagnose) zeigt zu jedem Release die swipeGate-/releaseSwipe-/holdRelease-Zeilen - falls etwas nicht wie beschrieben wirkt, den Log-Ausschnitt mitschicken, dann entscheidet der Befund.
  Status: Plan-Header auf IMPLEMENTIERT, Geräteläufe offen; nach Bestätigung Verschiebung nach done/ (das chip-casing-Muster). Push fährt der Nutzer selbst.
  Gerätezyklus (2026-12-07, 1.4.29/665, §630): "Das funktioniert ganz wunderbar. Das können wir abschließen." - Wortlösch-Wisch in beiden Geschwindigkeiten bestätigt (langsamer Zug ≥ ~1,2 Tastenbreiten, schneller Wisch <400ms), das beschleunigende Halten intakt und das Loslassen ohne Extra-Zeichen (die restaurierte D-07-Suppression auf dem Gerät gespürt), Slide-off-Löschen und die tote Rechtsrichtung unverändert. Plan `backspace-word-delete-swipe.md` nach done/ verschoben (ABGESCHLOSSEN-Header), History §630 + Bestätigungs-Absatz. Push fährt der Nutzer selbst.


- **D-629/D-630/D-643 [Chip-Casing-Fixes: bündellose Zweiglücke, Akronym-Restore mit Plural-s, Stock-Reparatur "Dank"] - RESOLVED, device-confirmed (2026-12-07, §629 + 2. Gerätezyklus auf 1.4.28/664: "Jetzt passt alles. Das Thema können wir abhaken." - alle vier Checks grün nach Seeding-Tippung): "MSCI " zeigt wieder das gelernte "World" (bündelloser Zweig fragt jetzt die gelernte Surface), "etfs" zeigt und committet "ETFs" (Restore erkennt die deutsche +s-Form), nach "etf" rangt "ETF" vor "ETFs" (rangschonender Score-Boost), und der de-Stock schlägt nach "vielen" das korrekte "Dank" für jeden Nutzer ohne persönliche Evidenz vor (de pack 65).**
  Nutzer-Anfrage (2026-12-07, Reihenfolge-Chip 1 des Zehn-Task-Batch, Plan `chip-casing-fixes.md`): zwei Casing-Funde (MSCI-Regression, ETFs) plus die während der Planung nachgeschärfte Stock-Forderung - "Das Bigramm sollte keinesfalls die falsche Schreibweise vorschlagen"; Klärungrunde: "MSCI World" und "Vielen Dank" sind persönlich gelernt, ohne Stock-Bezug.
  D-629: die D-617-Form koppelte den learnedCasingOf-Lookup an einen gebündelten Eintrag (Provider :789) - ein Kandidat ohne jeden Bündel-Eintrag ("world" existiert im de-Stock gar nicht, ein Store pro Sprache, daher erreicht die nl-msci-Zeile de nie: der Erst-Befund der Planung war mechanistisch falsch und korrigiert) fiel auf den rohen Klein-Wkey zurück. Fix: Lookup bedingungslos, bündelloser Zweig hält die gelernte Surface (kein Bündel-Rivale, die persönliche Evidenz ist die einzige Casing-Evidenz). Die geplante persönliche Oberstufe (gelerntes Bigramm schlägt Bündel-Bigramm) bewusst VERWORFEN und im Plan begründet: ordinäres Bündelwort-Tippen schreibt gelernte Bigramme (learnContext, Service :8643-8655), das Gerät trägt also gelernte Der/Das/In-Overrides samt hoher gelernter Bigramm-Zählungen (§593-Flut), und vielen->dank ist datenseitig identisch mit wie->der - keine Regel trennt die deliberate "Dank" vom Zufalls-"Der"; die Dank-Klasse gehört an den Stock (D-643). D-617/§597-Pin bleibt grün.
  D-630: `isAcronym("ETFs")` ist false (kleines s) - der D-457/D-612-Restore verfehlte genau den gemeldeten Plural-Fall, "etfs"/"Etfs" zeigte und committete das §6-Nomen-"Etfs". Neuer Wächter `Acronym.isAcronymish` (All-Caps-Stamm + ein klein angehängtes s; eng gezogen - "Autos"/"aus"/Mixed-Case passieren nie). Chip-Preview und Commit teilen dieselbe capitalise() (D-196), ein Wächter deckt beide. Plus die stabile In-Gruppe-Neuordnung unter akronymförmigen Prefix-Geschwistern: der exakte Längen-Match führt die Gruppe ("ETF" vor "ETFs" nach "etf"), außerhalb der Gruppe kein Rang-Change (D-367-"natu" unberührt).
  D-643 (Nutzer-Entscheid nach Census): der Sweep (scratchpad/d643_stock_casing_census.py, read-only) prüfte jede de-Bigramm-Fortsetzung gegen ihren Fold-Key-Eintrag - Bigramm-Zeilen tragen keine Schreibweise, die falsche Surface kommt aus dem Wörterbuch. Genau EIN echter Kandidat im ganzen Korpus: "dank" (945, OTHER, Konposition besetzt den Fold-Slot, das Substantiv fehlte komplett; vielen->dank 600 ist der gemeldete Fall). Klasse A (kleine NOUN-only-Surfaces) und C (Fortsetzungen ohne Eintrag) leer, die 2.030 Klasse-B-Zeilen sind korrekt kleine Adjektiv-/Ordinal-/Numerale-/Partikel-Inflektionen. Reparatur: "Dank" (945, NOUN,OTHER) - NOUN,OTHER hält §6-Regel 4s Mehrdeutigkeit (die Konposition "dank dem Zufall" wird nie zwangsgroß), der Stock-only-Window-Test pinnt "Vielen " -> "Dank" ohne persönliche Evidenz. 183.195 Zeilen in/out, LF-only erhalten; de version.txt 64 -> 65, Pack neu gebaut und byte-verifiziert (zip sha256 a55c998c…), Catalog de 65 (quality bleibt 44, D-617-Datenteil-Präzedenz). Bestehende gelernte "Dank"-Overrides werden nach dem Pack-Update stockgleich und von D-639 (Chip 8) aufgeräumt - geplante Kollision, gewollt.
  Tests: AcronymTest +3, CapitalisationEngineTest +3, NextwordWindowDedupTest +2 (MSCI bündellos; Stock-only "Vielen "->"Dank"), DictionarySuggestionProviderTest +1 (exakter Geschwister-Match führt). Volle Suite grün auf beiden Varianten (2.142 je Variante, 0 Fehler; +9 gegenüber dem D-559-Stand); DeploymentPinsTest grün auf dem Datenstand (Katalog == version.txt == Archiv, alle drei 65). Topics D-643-Zeile im Plan-Commit (freie Nummer gegen die Liste geprüft - "next free D-642" des Batch-Commits war durch `space-update-shortcut-tip.md` schon veraltet, D-644 ist jetzt frei). Commits: d541f688 Plan-Amendment, 8c5eb32f Code+Tests, f4cd79f9 Daten, Abschluss-Docs, dann der Runden-Bump 1.4.26 -> 1.4.27 (662 -> 663). Gerät (Nutzer-Zyklus): "MSCI " -> Chip "World"; "Vielen " -> "Dank"; "etfs" -> "ETFs" (Commit "ETFs"); nach "etf" -> "ETF" vor "ETFs"; nach dem Pack-65-Update auch ohne persönliche Evidenz "Vielen " -> "Dank".
  1. Gerätezyklus (2026-12-07, 1.4.27/663 + pack 65, §629): halb bestätigt - "Vielen " -> "Dank" ✓ (Stock-Reparatur wirkt), "etfs" -> "ETFs" ✓ (isAcronymish-Restore wirkt); "MSCI " -> "world" ✗ und "etf" -> "ETFs ETF" ✗ (die beiden Provider-Seiten kamen nicht an). Diagnose + Nachsteuerung: der D-494-Schild machte das gelernte "World" strukturell unmöglich ("world" ist gebündeltes Englisch, learnContext-only, nie ein Wort-Eintrag) - Fix = Schild-Verengung auf die Flutklasse (Nutzer-Go: abweichende Mid-Sentence-Schreibweisen lernen normal, Eigen-Schreibweise bleibt geschützt, substantivische Anglizismen lernen ihre Großschreibung); die ETF-Rangfolge wanderte vom Listen-Reorder in den rangschonenden Score-Boost (S-03/S-04 resorieren strikt nach Score, ein Reorder verfällt beim ersten Resort). Suite grün auf dem gebumpten Stand (2.142 je Variante, 0 Fehler). Commits: b9c87d2a Plan + Score-Boost, a7bee561 Schild-Verengung, Abschluss-Docs, Bump 1.4.27 -> 1.4.28 (663 -> 664). Gerät 2. Zyklus: EINMAL "MSCI World" neu tippen (seeding - die alte Tippeung ist unverepochsbar verloren), dann "MSCI " -> "World"; nach "etf" kurz Pause (S-04) -> "ETF" vor "ETFs"; Dank/ETFs bleiben bestätigt.
  2. Gerätezyklus (2026-12-07, 1.4.28/664, Seeding-Tippung "MSCI World" erfolgt): "Jetzt passt alles. Das Thema können wir abhaken." - alle vier Checks grün ("MSCI " -> "World", "Vielen " -> "Dank", "etfs" -> "ETFs", nach "etf" "ETF" vor "ETFs"). Plan `chip-casing-fixes.md` nach done/ verschoben, History §629 + Bestätigungs-Absatz. Push fährt der Nutzer selbst.


- **D-559 [Feature-Tips: Erstnutzungs-Hinweise in der Chip-Leiste] - RESOLVED, device-confirmed (2026-12-04, §626: der Nutzer-Zyklus auf 1.4.25/661 bestätigt die Runde - "Funktioniert perfekt. Können wir abhaken.", kein Irritant): der erste, noch nicht gemeldete stille Korrektur-Eingriff einer Installation blendet einmalig einen ✨-Hinweis-Chip als Takeover in die Vorschlagsleiste ein - Tap = sofort weg, nach dem zweiten Folgewort weg, Feldwechsel weg; dezenten Reset-Link auf der "Was AdaptKey alles Kann"-Seite.**
  Nutzer-Anfrage (2026-11-18): neuen Benutzern die automatisch wirkenden Features zeigen, angefangen bei der Auto-Korrektur - prominent, aber der Tipp-Fluss darf nie unterbrochen werden („sonst schlachtet man mich"); die erste, die noch nicht gemeldet wurde, nicht die erste der App; Reset verfügbar, aber nicht im Hauptmenü.
  Mechanismus (D-560/D-561): reine Zustandsmaschine `onboarding/FeatureTips` (höchstens ein aktiver Tip: arm/onTap/onWordCommitted/onFieldFinished, BlacklistConfirmation-Muster, JVM-getestet) + `onboarding/FeatureTipStore` (Boolean je Feature-Id im Default-Prefs, Key-Präfix `feature_tip_shown_`, geschrieben beim Arming = erste Anzeige, nie beim Verschwinden; namentlich per Präfix vom Backup-Export ausgeschlossen - ein frisch eingerichtetes Gerät zeigt die Tips neu, D-304/D-389-Begründung).
  Trigger (D-559, alle vier Pfad-Klassen je Nutzer-Call): die Ersetzungs-Kette in `finalizeAndCommit` (`corrected != typed` - Wörterbuch/Umlaut/Rohkoordinaten), beide A-05-Split-Stellen (normal + Case-Lock), A-06-Merge, D-391-Fusion; Chip-Taps und reine §6-Kapitalisierung triggern nie. Alle Arming-Stellen laufen NACH dem Commit, deshalb braucht der Budget-Tick kein Skip-Flag - das arming commit kann nie zählen. Der Commit-Tail `noteCommitForBlacklistConfirm()` heißt seit dieser Runde `noteWordCommitted()` und tickt die D-488-, D-606- und D-563-Maschinen in einem Tail (ein Aufrufort, in learnWord).
  Anzeige (D-562): `SuggestionController.Kind.FEATURE_TIP` (rein informativ, word leer - nie ein Commit), injiziert in `showSuggestions()` hinter den Cursor-Control-/Glide-Gates als alleiniger Inhalt (Takeover je Nutzer-Call) und zusätzlich in `showNextWordPredictions()` abgefangen (die D-247-LEARNED-Chip-Push-Stelle geht direkt, nicht durch showSuggestions). Vorrang-Kette gratis: Blacklist > Tip (Choke-Punkt), Cursor-Control/Glide > Tip (Gates), Clipboard/Credential/Emoji > Tip (Direkt-Pushes). Einziger Yield: der S-06-Verbatim-Chip (`showsVerbatimChip`, exakt displayed()-Bedingung) - mit D-618-Setting aus bewusst KEIN Yield (kein Escape-Hatch zu schützen; so steht es im D-618-Progress-Eintrag).
  Lebensdauer (D-563): Budget = 2 Wort-Commits (`FeatureTips.COMMIT_BUDGET`, benannte Tuning-Konstante), gezählt im Commit-Tail (Split commitet zählt doppelt wie bisher bei D-488); `onFinishInput` beendet; A-07-Undo übersteuert den Tip nicht.
  Chip (D-564): fett, 16sp, ✨-Präfix im String, violette Pill (`suggestion_feature_tip_text`/`_background`, hell #7C4DFF/#E8DDFF, dunkel #C9A7FF/#3A2F55 - erste freie Farb-Semantik der Leiste), Kapsel-Form mit 4dp-Einsatz + 8dp-Abstand.
  Reset (D-565): Link-TextView unter der D-518-Fußnote in `FeatureOverviewActivity` (`R.color.link_text`, 14sp), Bestätigungs-Dialog + Toast; wirkt ohne Neustart, weil der Service die Flags frisch im Trigger-Moment liest.
  Strings (D-566): 7 neue Strings (Chip-Format mit echtem Beispiel je Nutzer-Call, Reset-Link, Dialog-Titel/Message/Bestätigen/Abbrechen, Toast) in allen 32 Locale-Dateien via `scratchpad/d559_strings.py` (typographische Quotes je Locale, D-618-Präzedenz).
  Tests: `FeatureTipsTest` +8 (JVM: einmalig armiert, Tap/Budget/Feldwechsel, Budget=2 gepinnt, Arming-Commit zählt nie), `SuggestionControllerTest` +1 (`showsVerbatimChip` über alle drei Formen), `FeatureOverviewActivityRoboTest` aktualisiert (+ Reset-Link als letztes List-Kind), `UiLocaleConsistencyTest` grün; fokussierte Suite grün, volle Suite im Anschluss. Keine Service-Oberflächen-Harness (D-612/D-614/D-617/D-618-Präzedenz); Gerätetest-Checkliste steht im Plan §5.7.
  Abschluss (2026-12-04): Bump 1.4.24 → 1.4.25 (660 → 661, 006cbeb3) als Abschluss-Commit, Device-Glance-APK (sha256 1adaaad8…, aapt2-verified, Cert-Match) vom Nutzer installiert und bestätigt - "Funktioniert perfekt. Können wir abhaken."; Status zu RESOLVED, device-confirmed geändert, Plan `feature-tips.md` nach done/ verschoben, History §626. Der Mechanismus bleibt generisch: künftige Tips = je ein FeatureTipId + Trigger-Ort + String-Satz (Ausblick-Liste Plan §8).


- **D-618 [Verbatim-Chip Setting And Chip-Commit Space] - RESOLVED, device-confirmed (2026-12-03, §625 + device addendum: der Nutzer-Zyklus auf 1.4.24/660 bestätigt die Runde - "Das ist bestätigt.", kein Irritant; einziger Fund: die zu lange, gekürzte Settings-Titelzeile, im selben Abschluss gekürzt): der S-06-Wie-getippt-Chip wird zum Setting (Default AN - der Switch-Text dokumentiert die Funktion), und der Verbatim-Tap committed Wort + kontextsensitivem Leerzeichen wie jede Chip-Annahme.**
  Nutzer-Anfrage (2026-12-03, zwei Hälften): der Anführungszeichen-Chip war "bis heute ein Rätsel" und kostet Platz - ein Setting allein dokumentiert ihn ("Zeige den wie-getippt-Vorschlag als erstes, wenn das Wort still korrigiert werden soll"); und der Tap fügte keinen Space an, "wie bei einer Chip-Annahme" aber gehört der dazu ("Das sollte doch sinnvoll und richtig sein, oder?" - ja, mit dem suggestionTrailingSpace-Guard, nie blind).
  Umsetzung A (Setting End-to-End): `SuggestionConfig.showVerbatimChip` (Default true; KDoc mit der Aufteilung), `RawSettings` + `toSuggestionConfig`-Durchreichung (Service ohne eigene Verkabelung - `config = settings.suggestionConfig` fließt wie immer), `SettingsStore` Key `d618_verbatim_chip` + Default + Loader-Zeile + `EXPORT_SETTINGS_KEY_ORDER`-Reihe neben `KEY_MAX_SUGGESTIONS`, `SwitchPreferenceCompat` in "Korrektur & Vorschläge" neben dem D-353-Aggressiveness-Slider. Aus blendet NUR den Verbatim-Chip aus: der Replacement-Preview bleibt gepinnt stehen und antippbar (Nutzer-Entscheid - die Leiste zeigt und nimmt weiter, was der nächste Delimiter still anwenden würde), D-364s Dedupe unberührt; der Feature-Tip-S-06-Vorrang (liest `displayed()`) degradiert automatisch ins Leere. Mit dem Chip verschwindet sein Learn-on-Tap-Kanal; alle anderen Lernpfade (D-142/D-247/D-37, Learned-Words-Editor) bleiben. Title/Summary in allen 32 Locale-Dateien neben dem d353-Anker (DE mit dem Nutzer-Wortlaut, Cyrillic für ru/sr/uk, nur typographische Quotes).
  Umsetzung B (Verbatim-Tap = Chip-Annahme): `suggestionTrailingSpace(ic)` wird VOR `finishComposingText()` ausgewertet (exakt der NORMAL/COMPOUND-Zeitpunkt - liest Composing + Dokument am Caret), der nichtleere Space wird nach dem behaltenen Wort committet, und die gemeinsamen Nach-Schritte laufen: `pendingSuggestionSpace` (D-29 - sofortiges Satzzeichen frisst unseren Space), `suppressNextReclaimSpaceReset` (D-123-Echo-Guard), `armShiftForNextWord`. Unverändert: `declineAutocorrect`, S-06s `learnWord`-Signal (B-03), D-617s `closeHyphenChainOnTap`, `clearSuggestions`; weiter kein eigenes Undo-Fenster (NORMAL-Form - nur COMPOUND armt eines, D-289s Ausnahme).
  Tests: SuggestionControllerTest +2 (Setting aus ⇒ kein VERBATIM, Replacement bleibt gepinnt zuerst, Wörter ["gut", "gute"]; Setting aus ⇒ D-364-Dedupe greift auf der "teyt"->"Text"-Form weiter), SettingsMapperTest +1 (Durchreichung true/false/Default-AN); die bestehenden S-06-Pins decken Default-AN unverändert ab. Suite grün (2.117 je Variante, 0 Fehler; +3 gegenüber dem D-617-Stand). Kein Harness für die Service-Oberfläche (D-612/D-614/D-617-Präzedenz) - Teil B braucht den Plan-§7-Gerätecheck. Topics D-618-Zeile im Plan-Commit (nächste freie D-619), History §625, Spec S-06-Addendum. Commits: Plan + Topics (b3d51ab0), Code + Strings + Tests (63ee4d69), Docs, dann der Abschluss-Bump 1.4.23 -> 1.4.24 (659 -> 660). Push fährt der Nutzer selbst; Geräte-Glance ausstehend.
  Geräte-Bestätigung (2026-12-03, 1.4.24/660): "Das ist bestätigt." - Switch steht in "Korrektur & Vorschläge" neben dem D-353-Regler und dokumentiert die Funktion über sein eigenes Label; aus blendet nur den Anführungszeichen-Chip aus, der Replacement-Preview bleibt gepinnt; der Verbatim-Tap committet das wörtlich Getippte mit Leerzeichen. Ein kosmetischer Fund im selben Zug: die Titelzeile des Switches wird in der Liste gekürzt ("Einzig die Titelzeile des Settings ist zu lang und wird gekürzt. Dort reicht 'wie getippt'-Vorschlag") - alle 32 Locale-Titel auf den nackten Chip-Namen gekürzt (DE mit dem Nutzer-Wortlaut), Summaries bleiben ausführlich. Kein Verhaltens-Change, kein extra Bump (Nutzer-Vorgabe): der neu gebaute Device-Glance-APK liest weiter 1.4.24/660 aapt2-verifiziert (sha256 18e658e3466d5a44343b42903a2a109eb13dcaa7fbb962aaa761c431f2581737, 37.178.204 Bytes). Commits: Titel-Kürzung (13fb300f), Abschluss-Docs; Push fährt der Nutzer selbst.
- **D-617 [Post-Round Regression Sweep] - RESOLVED, device-confirmed (2026-12-03, §624 + device addendum: der Nutzer-Zyklus auf 1.4.23/659 + de pack 64 bestätigt die Runde - "Damit können wir diese Runde als bestätigt abschließen", kein Irritant, nichts wieder geöffnet): drei Regressionen in einer Runde, Daten- und Code-Teile: Bosch/Bösch (de pack 64), die Groß-/Kleinschreibung des gelernten Bigramms im Nextword-Fenster, die erfundenen Hyphen-Komposita aus dem Chip-Tap-Leak.**
  1. Bosch/Bösch (Nutzer-Report: "tippe ich Bosch, wird das zu Bösch korrigiert"): Bosch war gar nicht gebündelt (nur der Genitiv Boschs@11), das Umlaut-Fold-neighbore Bösch@10 (ö==o, D-144) gewann als Cost-0-Kandidat. Bösch raus (expliziter Nutzer-Entscheid - der D-504-Grundsatz "Frequenz entscheidet nie Wort-vs-Name" bleibt unberührt; Böschung/Böschungen bleiben), Bosch@400 rein (D-613-Marvin-Konvention: exakter Match braucht gar keine Korrektur, ln(400)/ln(2000) ~ 0,788 über MEDIUMs Floor; Lev-1-Nachbarn nur Busch@295/Frosch@51, kein QWERTZ-adjazentes Paar, D-586-Scan 0 stille Paare bei 3.320 reviewten). 183.195 Zeilen in/out, Gate PASS, version.txt 63 -> 64, Pack byte-verifiziert, Catalog 64; kein Ledger-Change (Q07 bereits gebucht).
  2. Fröhlich/fröhlich (Nutzer-Report: "nach Marvin wird nur noch klein fröhlich vorgeschlagen - das haben wir neulich hart erarbeitet"): exakt die D-603-Kette §594-§597 war gemeint, und der Bruch war §597s eigener Preis - die bundled-casing-Auflösung gilt seither für JEDE Window-Oberfläche, das gebündelte Wörterbuch kennt das ADJEKTIV fröhlich (62) aber nicht den Nachnamen, und der D-439-deliberat gelernte Eintrag Fröhlich (der Namensgeber-Runden-Fall selbst) wurde genau dort klein gemacht, wo das persönliche Bigramm die EINZIGE Evidenz ist (das gebündelte Korpus trägt null marvin-Zeilen; die Artikel-Zeilen wie->der/das/in sitzen bei 3078/2149/1945). Fix: `orderedContinuations` löst provenance-aware auf - corpus-owned (bundled Bigram trägt prev->word) bleibt beim gebündelten casing (§594/§596/§597 unverändert, alle Pins grün), personal-only (bundledBigramFrequency == 0, neuer DictionaryStore-Read als Mirror von learnedBigramFrequency, Default 0) behält das gelernte casing; show = commit (D-196/D-440-followup). Extra-Lookup nur für Surface-Kandidaten mit abweichendem gelerntem casing (indexierter prevkey/wkey-Read). Test: NextwordWindowDedupTest +1 (Fixture guardet die No-Bundled-Bigram-Vorbedingung), der §597-Pin unverändert grün daneben.
  3. Trogata-bitte (2x)/Trogata-Elena (Nutzer-Report: "nur ausgedachte Komposita, die ich nie getippt habe"): keine Wörterbuch-Regression, sondern ein Chip-Tap-Leak in B-03/D-289s Lernpfad - onSuggestionClicked' word-committende Branches (NORMAL/VERBATIM/AMBIGUOUS_CASE/GLIDE_CANDIDATE) laufen nie durch finalizeAndCommit, updateHyphenChain feuerte für sie nie; die beim Tippen von "Trogata-" offene Kette blieb über den gewohnten "Team"-Chip-Tap hinweg offen, und das NÄCHSTE kommittierte Wort schloss sie als Kompositum ("Trogata-bitte" - promoted bei HYPHEN_COMPOUND_LEARN_THRESHOLD = 2, daher doppelt gesehen -, "Trogata-Elena"), während das beabsichtigte "Trogata-Team" nie lernte, weil gerade der Tap die Vollendung war. Die Dublette ("zwei mal") war die zweite Hälfte: der gepinnte COMPOUND-Chip wurde bedingungslos vorangestellt - der Müll-Kandidat erschien als Pin UND als eigener normaler Prefix-Kandidat. Fix: (1) onSuggestionClicked erfasst und leert die Kette im Kopf (auch die Early-Return-Branches D-122-Split/D-238-Merge können sie nicht offen lassen); (2) die vier word-committenden Branches rufen closeHyphenChainOnTap(word, openChain) - Segmente re-armen, updateHyphenChain(word, " ") unverändert, ein Tap landet Wort + Space exakt wie der manuelle Plain-Commit ("Trogata-" + Chip "Team" lernt endlich "Trogata-Team"; frische Promotion outrankt das Wort-eigene wie in finalizeAndCommit); (3) showSuggestions pinnt den COMPOUND-Chip nur, wenn die normale Liste das Wort nicht schon zeigt. Die schon promoted Müll-Zeilen auf dem Gerät bleiben bis zum Vergessen (W-03-Drag-down / Learned-Words-Editor - lokale Daten, nicht gebündelt); der Fix stoppt nur neue.
  Tests: volle Suite grün im Endzustand (2.114 je Variante, 0 Fehler; +1 gegenüber dem D-616-Stand für den neuen Pin), fokussierter Datenrunden-Satz grün (21 Tests). Topics D-617-Zeile (nächste freie D-618), History §624. Commits: Daten-Teil (3e3c512a), Code-Teil 1 (ffb954f8), Code-Teil 2 (9edbb306), Docs, dann der Abschluss-Bump 1.4.22 -> 1.4.23 (658 -> 659) - die Code-Teile sind die Runden-Feature; de pack 64 fährt als gehostetes Archiv (D-580-Lektion). Push fährt der Nutzer selbst; Geräte-Glance ausstehend.
  Geräte-Bestätigung (2026-12-03, 1.4.23/659 + pack 64): Bosch-Verhalten exakt wie entworfen bestätigt - getipptes "Bosch" committet unverändert (kein Chip für das exakt getippte Wort, S-02; "Boschs"/"Böschung(en)" als normale Vervollständigungen, die Böschung-Klasse über D-144s Umlaut-Unfold wie grun->grün), "Bosc" zeigt Bosch als ersten Chip (400 über 11/14/12). Fröhlich-Chip nach Marvin sauber (Code-Teil 1 live). Compound-Doppelung weg; der Restbestand Trogata-bitte/Trogata-Elena war gerätelokale Lernung (Nutzer kann einmaliges Tippen nicht ausschließen) und wurde per Drag-to-trash (W-03) entfernt - keine Wiederanlauf-Möglichkeit bei geschlossenem Leck; Trogata-Team lernt über den gewohnten "Trogata-" + Chip-"Team"-Flow selbst (zwei Schließungen bis zur Promotion, D-607-Fenster deckt den Abstand).
- **D-554 [Wisch-Hoch: Zahlenreihe + Extra-Reihe] - IMPLEMENTED (§562, v1.3.24/624) - NOT yet device-confirmed: the C-09-off letters surface gets
  its digits back by gesture - the §48 swipe-up reveals the number row together with the extra row.**
  User request (2026-11-19); the digits-as-Alt-Belegung alternative was rejected by the user themselves
  (it would overload the reform's D-511/L-05 top-row anatomy and costs long-press + slide instead of one
  tap). One new transient flag, `AdaptKeyboardView.numberRowRevealed` (never persisted, never backed up),
  read everywhere the setting used to be read via `effectiveShowNumberRow` (`rowsFor()`'s letters branch
  + both §43 D-397 `RowGeometry` sites), so the revealed row IS an ordinary C-09-on row - same keys, D-55
  spacing, caps, T-03 geometry. Set only from the swipe itself, letters surface only, regardless of prior
  row state; the programmatic row openings (D-142/D-185/D-507) never set it; every close
  (`closeExtraRow()`, the fresh-field reset) clears it - invariant "revealed ⇒ extra row open", or the
  next downward swipe would dismiss the keyboard out from under an open digit row. The emoji round-trip
  keeps the reveal (D-187). All four core decisions user-confirmed in plan `swipe-up-number-row.md`, §7
  (field-change close = strict coupling; reveal letters-surface-only; swipe-up on an already-open row
  still reveals; emoji round-trip preserves it); v1 without animation, `c09_summary` extended in values/
  + values-de only. `NumberRowRevealRoboTest` +5; 1,970 tests green.
- **D-558 [Konkurrenz-Kleinbuchstaben-Gate] - IMPLEMENTED (§566, v1.3.28/628) - NOT yet device-confirmed: §6 rule 3 gains a competing-
  lowercase gate - "dur" no longer force-capitalises to "Dur" over the 25x more frequent "dir", and the
  S-06 verbatim/pending pair disappears for exactly those tokens.** The user's two reports decoded as one
  mechanism: "mut" ranked "Mut" above the far more frequent "mit" and grew a verbatim chip the user
  "bis heute nicht" understood, and "dur" committed as "Dur" with the delete-to-fix cascade re-arming
  Shift into "Dir". Neither is autocorrect - bestCorrection never proposes the token's own capital form
  (candidates whose lowercase equals the token are excluded) and the A-01 ratio bar correctly refuses a
  silent "dir" - it is §6 rule 3's frequency-blind force-capitalisation at commit, whose D-111 preview
  ("Mut") is what summons the S-06 pair ahead of every ranked chip. Fix: the provider answers
  `competingLowercaseWord` (adjacent-key-tier neighbour, at least one non-nominal reading, clearing the
  A-01 override curve at the chip-offer bar - "dur"/"dir" 25.4x -> 0.52 fires at every level;
  "werte"/"werde" 1.3x -> 0.04 and "tag"/"tat" -> 0.0 stay capitalised; "bote"/"Note" noun-only rivals
  never compete), `CapitalisationEngine` rule 3 withholds the capital when one exists, the bar scores the
  canonical capital form one fuzzy-decay step down in that case ("dir" above "Dur", both chips offered),
  and the pending preview degrades to null with it (`PendingPreview`). Result: "mit" ranks first for
  "mut" ("Mut" demoted but still offered as a chip), "dur" commits as typed. Side finding, resolved by
  the user on-device: the mysterious "Mit" chip was a learned D-264 casing override ("Mit" over bundled
  "mit") making the merged entry rule-5-ambiguous; forgotten, gone. One-entry token-keyed memo in the
  provider so the deferred demotion, the deferred preview and the commit gate share one scan; the hot
  path stays at its zero-added-cost preview (the S-06 pair at most flashes for D-160's ~200 ms until the
  deferred pass lands). `DictionarySuggestionProviderTest` +6 (local stores for exact ratios),
  `CapitalisationEngineTest` +4, `PendingPreviewTest` +3; tests green; version bump 1.3.27 -> 1.3.28
  (versionCode 627 -> 628); docs: History section 566, spec section 6 D-558 addendum.
- **D-557 [A-03: Chips bleiben] - IMPLEMENTED (§565, v1.3.27/627) - DEVICE-CONFIRMED (2026-11-21: "Der Fix
  ist hiermit bestätigt."): an A-03 foreign verdict no
  longer empties the suggestion bar - chips stay, only autocorrect stays held back.** The user's report
  ("Manchmal bekomme ich gar keine Chips mehr", reproduced in Google Keep: "Brot m" -> nothing, "Teile m" ->
  nothing, "Brot u"/"Brot un" -> chips) decoded with the real bundled profiles on the JVM: the word plus
  the next word's first letter is a two-"word" context the 30-profile classifier misreads as foreign for
  37% of all first-letter combinations ("Brot m" as Czech, "Teile m" as Romanian, `Kaffee `/`Problem ` with
  every letter), and `refreshSuggestions()` answered that verdict with `clearSuggestions()` - the sharpest
  form of D-458's own "suppressing every suggestion" report. Fix per the user's direction (2026-11-21):
  the verdict keeps doing A-03's actual job (autocorrect held back at commit, `finalizeAndCommit()`
  untouched) and nothing else - the bar flows normally (completions, pinned continuations, repair chips);
  the S-06 pending preview is the one chip that stays gated, degrading to the capitalisation-only preview
  (`suggestion/PendingPreview`, the AmbiguousCasingPlacement precedent) so it never promises a rewrite the
  commit side will not make. Known accepted trade-off: with the 30-profile pool, autocorrect is still
  randomly held back on such short contexts (the user explicitly accepted this); narrowing the classifier
  pool to installed languages (37% -> 6% measured) remains a possible follow-up. `PendingPreviewTest` +5;
  1,994 tests green; `:app:assembleRelease` green.
- **D-555 [Bottom-Row-Emoji-Taste] - IMPLEMENTED (§563, v1.3.25/625) - DEVICE-CONFIRMED (2026-11-19: "Perfekt. So läuft
  das. Verhält sich genau richtig." - the plan's §7 checklist passed): the dedicated bottom-row
  emoji key right of the `!?#` key (setting `d555_bottom_row_emoji_key`, default ON, hidden at
  runtime while C-27 puts the emoji mode in the combined key's own slot; width funded by the
  user's confirmed variant-A surplus rule - comma/period give up exactly their width above the
  letter floor, stored C-01 values never rewritten, the space bar untouched).** KeyCode.EMOJI
  taps through the one setSurface(EMOJI) choke point; all six letter geometries share the new
  lettersBottomRow builder (url/email/symbol pages never carry the key). Round closed; plan
  `bottom-row-emoji-key.md` in done/. 1,986 tests green.
- **D-556 [Re-Sort-Delay 0 (Key-Rename)] - IMPLEMENTED (§564, v1.3.26/626) - DEVICE-CONFIRMED (2026-11-19: "Ja, so passt das."): the C-02
  re-sort delay defaults to
  0 ms - the setting key renamed `c02_resort_delay_ms` -> `d556_resort_delay_ms`, deliberately resetting
  existing installations instead of migrating stored values.** The user's request (2026-11-19): the 300 ms
  default read as a sluggish late jump, and the delay never stabilised anything itself - that is S-03's
  kept-order job inside `update()`; the strict S-04 score re-sort now applies immediately after every
  keystroke. The legacy key is scrubbed once at load (`removeLegacyResortDelay`, D-507 precedent), so old
  backup imports leave no dead integer for the export fallback; the visible `c02_*` strings stay untouched
  (range 0-600 ms unchanged, no default mentioned in the summary). `SettingsStoreRoboTest` +3; 1,989 tests
  green. Round closed - no plan document existed for this single-default change, nothing to move to done/.
- **D-548 [Gepinnt am Leading-Slot] - IMPLEMENTED (§561, v1.3.23/623) - DEVICE-CONFIRMED (2026-11-19: "Ole! Das ist behoben.
  Jetzt ist es wie gewünscht." - the confirmation rides on 1.3.23 and thereby covers the whole
  D-545..D-548 "jetzt" stack as installed): pinned ambiguous continuations
  expand into their casing pair at their own leading slot.** The follow-up report ("Jetzt" an Position 2
  UND 6, "jetzt" erst an Position 5 hinter Netz/jetzige) decoded as: position 2 = the word's D-503 pinned
  continuation (bigram partner matching the typed prefix), passed through unreplaced by the placement's
  own pinned guard while the S-11 pair was built from its non-pinned fuzzy twin and inserted at the
  twin's later slot — capital doubled, lowercase demoted. Fix: `ambiguousCasingChips()` drops the v1.2.85
  pinned skip (its motivating slot-budget cut died with D-546's in-place placement) and
  `insertInPlace()` drops its pinned-item guard — the pair takes the pinned slot (the bar's front, D-503
  preserved), lower first, twins collapse into one pair. `AmbiguousCasingPlacementTest` rewritten +1 net
  (pinned expansion + the reported collapse shape). 1,965 tests green.
- **D-547 [Gelerntes mit gebündelter Lesart] - IMPLEMENTED (§560, v1.3.22/622) - NOT yet device-confirmed: a freshly learned entry for an
  already-bundled word is born with the bundled reading(s) plus its hint - the user's own design.** The
  "Jetzt" question ("wieso wird das überhaupt so gelernt?"): the device entry is a pre-D-271 relic
  (sentence-start commits were once learned with their committed casing; today sentence-start never
  learns and fresh mid-sentence promotions have no capital source). `learn()`'s fresh-entry branch now
  seeds `bundled.tags + hint` (enum order) — "Jetzt" over bundled OTHER is born NOUN,OTHER, the editor
  shows the honest union, the entry alone can't nail noun-only capitalisation, casing overrides (D-264/
  D-439) stay. Existing rows deliberately NOT migrated (display-only difference; W-01 fixes on demand).
  Plus `AmbiguousCasingPlacementTest` +2 pinning the D-546 residual: with the tier-1 autocorrect PENDING,
  the S-06 verbatim/replacement chips consume the ranked ambiguous candidate, so the casing pair must take
  the replacement's slot (else the slot budget cuts it — the reported "komplett verdrängt" shape).
  1,964 tests green.
- **D-546 [jetzt-Chips: eigener Ranked-Slot] - IMPLEMENTED (§559, v1.3.21/621) - NOT yet device-confirmed: the S-11 dual-casing chips take
  their candidate's own ranked slot while typing (in place, D-463's prediction shape), and the
  ranked-list exclusion is gone.** Root cause of the follow-up report ("Tatsächlich war 'Jetzt' (groß)
  gelernt. Wieso verdrängt das 'jetzt' (klein) komplett aus den Chips"): the learned override's NOUN
  hint unions into the merged entry at `entryOf` ([NOUN, OTHER]), making the word §6-rule-5-ambiguous,
  so the bar's best candidate was pulled from rank 1 and both casings appended behind the fuzzy junk,
  past the 8-slot cut. The new pure `AmbiguousCasingPlacement.insertInPlace` places the chips at the
  candidate's slot (lower first), `excludeAmbiguousCasingWords` removed at both `controller.update()`
  call sites (the candidate stays ranked and is replaced wholesale at display time); chip computation,
  commit semantics, D-264/D-439 and the pinned exemption untouched; S-02-removed exact-match alternates
  keep the back-append shape. `AmbiguousCasingPlacementTest` +8. 1,957 tests green.
- **D-545 [jetzt-Frequenz + Provider-Nähe] - IMPLEMENTED (§558, v1.3.20/620) - NOT yet device-confirmed: the German "jetzt" frequency
  recalibrated for the conversational register (1,499 -> 15,000, de pack 51 -> 52) after the user's
  "jet"/"jetz" report.** Traced first, not guessed: with the bundled data the provider already ranked
  `jetzt` FIRST for both prefixes (diagnostic over the real dict.tsv + bigram.tsv; the word has been
  dictionary-present at 1,499 since the first import), so a device showing otherwise was stale personal
  state - most likely a learned `Jetzt` casing override (D-264: the merged entry then carries the
  learned casing, while §6's render-time capitalisation explains a capitalised chip at sentence starts
  anyway). The raise is the D-473/D-480 Wikipedia-register-skew fix pattern (an encyclopedic corpus
  rates the word below `jedoch` 27,743 it never loses to in real typing) and is calibration-neutral
  (frequencyFactor saturates at 25 for a non-noun; no cost-1 adjacent rival exists - `hetzt`/`ketzt`
  absent). Plus the real code find: the settings-rebuild providers now pass the layout's own
  `KeyboardProximity` again (the D-353-era call site predated the parameter and silently used QWERTZ
  for every layout after a settings change). `JetztRankingEvaluationTest` +3 pins the requirement
  ("Spätestens bei 'jetz' MUSS 'jetzt' da stehen") against the real data. 1,949 tests green.
- **D-540 [Wurzel: beginPress-Return] - IMPLEMENTED (§553, v1.3.14/614), DEVICE-CONFIRMED (2026-11-13: "Es geht endlich
  wieder" - every touch delivered, Space included; the broken round is closed).** THE root cause:
  the 1.3.6-diag experiment proved the same OS delivers UPs to the same view when the DOWN returns
  true - and §546's beginPress extraction had dropped the ACTION_DOWN branch's explicit
  `return true`, declining every gesture right after handling it (no MOVE/UP delivery: rawTap-only
  logs, stranded presses, the Dauer-Backspace wipe). Fixed with the one-line explicit return;
  D-535/D-537/D-538/D-539 stay as inert safety nets. Version note: the diag build used 613, the
  real train skipped to 614 (versionCode keeps counting). Spec §4's D-540 addendum.
- **D-544 [Apostroph = Wortzeichen] - IMPLEMENTED (§557, v1.3.19/619) - DEVICE-CONFIRMED (2026-11-18: "Gerätebestätigt.
  Das hat geklappt."): the
  dedicated apostrophe key's character is an ordinary word character.** Never a commit character
  (composes into the token, a leading one too), participates in autocorrection/suggestions like any
  letter, and the learning gates accept it - "ist's"/"sieht's" are learned as whole words (none is
  in any bundled dictionary). The word-character definition lives in `WordExtent.isWordChar`
  (letters + the plain apostrophe) and is read by handleKey, learnWord/learnWordStrong,
  WordExtent.reclaim, deleteComposingChar and isEditingMidWord, so the five can never drift apart.
  Long-press/symbol-page apostrophes stay delimiters (the genuine quote use). Spec §2's D-544
  addendum.
- **D-543 [Einstellungen: Live-Sync] - IMPLEMENTED (§556, v1.3.18/618) - DEVICE-CONFIRMED (2026-11-13: "das können wir jetzt
  so abschließen. Das hat funktioniert"): the settings screen live-syncs with the keyboard-side
  toggles (SharedPreferences listener in the settings fragment, onResume/onPause), and the stroke
  log lines carry the view's glide state (`glideOn=`/`fieldAllowed=`) for any future "greift mal
  nicht" repro - the paired extraRowToggle + begin/notClaimed lines name the failing hop. Spec §4's
  D-543 addendum.

- **D-542 [Glide: persönliche Geometrie] - IMPLEMENTED (§555, v1.3.17/617) - DEVICE-CONFIRMED (2026-11-13, same session as D-543's
  confirmation): the R3 calibration
  finding - the glide geometry is now PERSONAL.** The extended toggle test proved D-541a works
  (pref/settings/view all flip correctly) and exposed the real glide gate: a genuine 415 px stroke
  produced `distinctKeys=0` - the user's personal strike bias (~50 px up-right, larger than the
  46.75 px passing radius) left no point near any geometric key centre, so the stroke never claimed
  and nothing typed. Fix: `glideKeyGeometry()` builds offset-compensated centres (geometric centre +
  `cappedMeanOffset` with the same bounds as tap resolution), the pitch scale stays geometric (new
  `GlideKeyGeometry` constructor override, `GlideKeyGeometryTest` +3), `begin:` logs
  centers/minPitch. This IS the plan's R3 device calibration. Spec G-09's D-542 addendum.

- **D-541 [Glide-Knopf gehärtet + Haptik] - IMPLEMENTED (§554, v1.3.15/615) - DEVICE-CONFIRMED via the extended test log (2026-11-13):
  the extraRowToggle line shows pref/readback/settings/view all flipping correctly in both
  directions, and `playToggleSnapHaptic` fired - the toggle and the snap-in vibration work; the
  reported "Setting nicht gesetzt" was the second toggle's own off-state plus/or a stale settings
  screen (the androidx preference fragment does not re-read on resume). Glide typing DECLARED USABLE
  by the user ("hervorragend, erstmalig benutzbar") - word-boundary commit (D-536) confirmed
  working.** The hardening stands: direct pref read for the flip direction, reload + `applySettings`
  synchronously in the tap, full post-state in the `extraRowToggle:` line. Both extra-row toggles
  (glide, touch-zone overlay) play the Shift-Caps-Lock snap-in vibration on engage
  (`playToggleSnapHaptic`, MODE_SWITCH tier, `capsLockHapticsEnabled` gate); off-snap silent. Spec
  §4's D-539/D-540/D-541 addenda.

- **D-539 [Degraded-Space-Sicherung] - IMPLEMENTED (§552, v1.3.13/613) - SAFETY NET, inert under healthy delivery (the
  D-540/D-543 round confirmed healthy delivery on the affected device): the degraded-mode space
  fix.**
  Per-field `touchUpLossDetected` (set by any recovery, reset per field): while set, the D-401
  cursor-control arm is skipped and the stranded press commits as a tap at the arm moment (space
  types ~one arm-delay late instead of never), long-press-fired strands commit too (fingerless popup
  = base tap), backspace-repeat strands still drop. Healthy sessions untouched. Spec §4's D-539
  addendum. Plus: glide-logging hypothesis ruled out with evidence (inert when off; zero
  [AdaptKeyGlide] lines in all three broken-state logs).

- **D-538 [Ungepuffertes Dispatch] - IMPLEMENTED (§551, v1.3.12/612) - SAFETY NET, inert under healthy delivery: unbuffered
  touch dispatch + recovery before cursor routing.** The 1.3.11 log named the pattern: UPs arrive late, paired with the
  next DOWN; a SPACE tap's orphaned press arms D-401 cursor control and the machine eats the next taps
  (Space untypeable). Now: `requestUnbufferedDispatch` per stream (deliver-as-arrived), and
  `recoverStrandedPressIfAny` runs before every routing decision - the next tap commits an orphaned
  space and kills its long-press arm before the ~400-500 ms arm fires. Spec §4's D-538 addendum.

- **D-537 [UPs bergen + loggen] - IMPLEMENTED (§550, v1.3.11/611) - SAFETY NET + OBSERVABILITY (inert under the healthy
  delivery the D-540 fix restored; the instrumentation is what cracked the broken round): the
  lost-touch-UP recovery and
  the touch-delivery instrumentation.** The broken build's logs showed DOWNs processed but no
  `handleKey` and no exit line for any release - UPs not reaching the view (lost or silent CANCEL);
  every new DOWN silently overwrote the stranded press (lost letters, stuck key, the Dauer-Backspace
  wipe). Now: a stranded press at a fresh ACTION_DOWN is recovered (clean tap commits one-behind,
  repeat/long-press strands drop with a log, the stuck key un-presses, the repeat terminates), every
  non-MOVE touch action logs at entry (`touchEvent:`), silent cancels name their press
  (`touchCancelled:`), recoveries log their facts (`touchRecovered:`). The next repro's log names the
  real delivery pattern. Spec §4's D-537 addendum.

- **D-535/D-536 [Multi-Touch-Trennung + Glide-Commit] - IMPLEMENTED (§549, v1.3.10/610) - D-535 IS THE PROVEN MULTI-TOUCH FIX (code-proven,
  device-side overlap repro pending), D-536 DEVICE-CONFIRMED (2026-11-13): the strand-the-active-press
  data-loss fix and the corrected glide commit model.**
  - **D-535:** D-528's rescue stranded the ACTIVE press when its own finger lifted first via
    ACTION_POINTER_UP (only the parked finger's lift was handled) - the key stayed pressed and a held
    backspace's accelerating repeat kept firing unowned until D-31's word phase wiped the whole text
    (the user's reported data loss). The POINTER_UP branch now runs the full release teardown plus the
    clean-tap commit (never a swipe under overlap; motion drops with a log). Parking clears the parked
    key from the active-press state. Spec §4's D-535 addendum.
  - **D-536 (device-confirmed 2026-11-13: glide typing "hervorragend, erstmalig benutzbar" on
    device):** the glide release commits NOTHING any more (supersedes D-533's commit-at-lift, same
    goal): the resolved word parks pending, the composing preview stays correctable/editable, and the
    physical commit (word + trailing space, punctuation eats it) happens at the next word boundary -
    the next stroke's claim, a typed character, Space, Enter, or the pinned chip's explicit accept
    (which used to be a no-op). Backspace edits and drops the pending. Spec G-09's rewritten D-536
    addendum.

- **D-531/D-532/D-533/D-534 [Seitennavigation + Glide-Runde] - IMPLEMENTED (§547+§548, v1.3.8/608 + v1.3.9/609) - D-531
  DEVICE-CONFIRMED (2026-11-13: "die neuen Page-Swap-Buttons funktionieren wie gewünscht mit genau
  den Cycle", plus die korrekte Färbung der Währungstaste auf der Special-Keys-Page).** The
  page-navigation reform and the glide round:
  - **D-531 (v1.3.8) - DEVICE-CONFIRMED:** the letters page's combined key is the `!?#` special-characters-page toggle
    (was the `?123` number-layer toggle); the special-characters page's own bottom key is the `?123`
    number-layer toggle (was `ABC`); the number layer's `ABC` still returns to letters - the
    accessibility chain visits every page exactly once (`letters !?# -> special characters ?123 ->
    number layer ABC -> letters`), the number layer is reserved for genuinely numeric fields (which
    open it themselves, `initialSurfaceFor`), and the D-19 swipe cycle follows the same order
    (`letters -> 2 -> 1`) as the fast path. Long-press/upward swipe on the combined key goes straight
    to the number layer (its only remaining direct route from letters). D-507 strings reworded across
    all 32 locales (`scratchpad/d531_strings.py`). See §547 and spec L-03/L-08/D-19 addenda.
  - **D-532 (v1.3.9):** the glide icon (wavy dash `〰`) on the settings switch and on a new extra-row
    toggle button, second from the right (directly left of the settings gear), writing the persisted
    `d516_glide_typing` boolean directly as a shortcut. See §548, spec G-09/R-01 addenda.
  - **D-533 (v1.3.9):** the glide word completes on the finger's lift - the release commits word +
    real trailing space through the chip machinery (punctuation still eats it, D-29); the lazy
    glide→glide auto-space (plan §8.4) is removed; a habitual manual Space right after the commit is
    swallowed while armed. See §548, spec G-09's D-533 addendum.
  - **D-534 (v1.3.9):** full glide field-debug logging into the Settings protocol (tag
    `AdaptKeyGlide`, view + service sides) - begin/claim/release/not-claimed/cancel facts, every
    recognition pass with its candidates, the commit decision; the community repro round (D-518/R3,
    still open) reads these logs. See §548, spec G-09's D-534 addendum.

- **D-519..D-527 [Layout-Runden (Tilde/Währung/Und/Caret)] - RESOLVED, device-confirmed (§543+§544+§545, v1.3.6; closed 2026-11-12: "Perfekt, so
  können wir das Thema abhaken"): the layout round - the tilde and the currency key on the
  special-characters page (region-resolved symbol, alternating top-10 popup, normal key paint), & on k
  and ^ under the 6, the apostrophe key's double-quote corner, and the confirmed popup placement (corner
  pair always centred over the host key, extras queueing outward right-first, one-sided on space
  exhaustion).** 1,926 unit tests, 0 failures; `:app:assembleRelease` green. See §543+§544+§545 and
  spec L-05/L-08's D-519..D-527 addenda.

- **D-516/G-09 [Glide-Typing] glide-typing ("Gesteeneingabe"/Glide-Typing) - R3 (D-518, §542) OPEN as the
  community-feedback round since 2026-11-06.** R2 (D-517, §541, v1.2.106) implemented and installed
  by the user; **his own verdict: "komme damit gar nicht klar" - explicitly a no-glide-experience
  verdict, NOT a defect report (nothing concrete named, no code change derived)**; his call: the
  community checks it. The community-feedback release candidate is **v1.3.3/603** (version scheme
  switched by user decision: minor 1.3, patch starts at 3 - recorded in `rules/version-bump.md`),
  which also carries the D-89 page's trailing afterword (the letters page makes practically all
  relevant characters directly available, everyday typing never needs the special-characters pages).
  1,904 unit tests, 0 failures; `:app:assembleRelease` green. **Closes when community feedback
  arrives and the user gives his Go on top** - then thresholds/G-03/D-380/DE-naming tuning happens
  against concrete reports only (bump only if code changes), and further wishes become normal
  post-release rounds. R1 (D-516) is §540, R2 (D-517) is §541. Plan: `doc/plan/swipe-typing.md`;
  spec G-09.

- **D-515 [Apostroph Opt-in] - IMPLEMENTED (§539, v1.2.105), NOT yet device-confirmed: the apostrophe key's opt-in for the
  non-English layouts (default off).** The D-512 apostrophe key right of `l`/`m` would meet resistance in
  the German community on the German QWERTZ (the changed home row is the sore point). New Layout-category
  switch (`d515_apostrophe_key`, default off): the English-style QWERTY arrangement always shows the key;
  QWERTZ/AZERTY only when on (the view resolves the flag per layout kind; Greek/Cyrillic/Azerbaijani never
  had the key). Full settings chain + backup order + title/summary in all 32 locales
  (`scratchpad/d515_strings.py`). Version sequencing per explicit user instruction: the bump (1.2.104 ->
  1.2.105/601) was edited BEFORE the build ran, so the test APK carries the round's version - the user's
  correction of the house build-then-bump order. 1,872 unit tests (1,869 + 3), 0 failures;
  `:app:assembleRelease` green. See §539 and spec L-05's D-515 addendum.

- **D-509..D-514 [Alt-Belegungs-Reform] - the Alt-Belegungs-Reform - RESOLVED, device-confirmed (§538; v1.2.98-v1.2.104,
  versionCode 594-600; closed 2026-11-05: "Jetzt ist es perfekt").** Umbrella plan:
  `AdaptKey-Plan-Alt-Belegungen-Reform.md` (CLOSED). One phase per round, own commit + version bump each
  (D-514 is docs-only and rides):
  - **D-509 (v1.2.98) - the corner model:** Key's leftHint beside the legacy hint (derived right corner for
    the whole migration) plus the derived defaultCornerHint (right corner first, a lone left corner the
    release default); both corners drawn (mirrored 6dp inset, per-corner shifted uppercasing), the D-98
    triangle corner-aware, the three long-press gates read the corner-default rule. Inert by construction -
    every existing key still right-corner-only when it shipped.
  - **D-510 (v1.2.99, placement corrected v1.2.103/v1.2.104) - the popup geometry:** the drift-gated clamp
    replaces D-282's unconditional reversal (the o key's fix: natural order, the extra cell RIGHT of the
    pre-selected one; the p key keeps its observed reversal as the last resort). Dual-corner rows
    (device-corrected over two passes): centred over the host with at most one extra (a screen-edge
    overflow flips it to the far side - the 1 key's `~ ! ¹`, the 0 key's `⁰ = )`); with two or more extras
    the row grows toward the screen centre with the first extra kept in the middle between the corners
    over the host (the 7 key's `\ ⁷ / ÷ &`, the 2 key's `" ' @ ² ₂` growing right).
  - **D-511 (v1.2.100) - the number row:** dual corners per the user's assignment table (US row as right
    corners/release defaults, German survivors + math singles as left corners, ÷ middle on 7), one shared
    builder for all six layouts. Release defaults 2→@ 3→# 6→^ 7→& 8→* 9→( 0→) (1/4/5 unchanged).
  - **D-512 (v1.2.101) - the letters page:** d °|$ (release °→$), n ( | universal ñ, m ) (release )),
    s *-left beside ß/š/ś, + slot on y/z/w, c/v/b freed, the dedicated apostrophe key right of l/m;
    non-Latin layouts receive no letter corners (§2.12).
  - **D-513 (v1.2.102) - the hints data:** the base+delta UNION merge (parseDelta with removals +
    unionMerge; the four German umlaut letters never append over an owned key; universal base symbols and
    the explicitly-universal ñ do), scoped to QWERTY/QWERTZ/AZERTY; 26 packs rewritten as deltas
    (script-verified drops, each version.txt/zip/catalog +1), German = the new base map, English = its four
    removals; §5's pinned merge orders (fr e, pl/cs/lv n) reproduced from the real files in tests.
  - **D-514 (rides v1.2.102, docs-only, no bump):** page 2 explicitly untouched, full suite green,
    spec addenda (L-05/L-06 + §24/D-336, the D-282 drift-gate note, the D-497 format note), these stubs +
    History §538.
  Two device passes (2026-11-05) closed the round: pass 1 fixed the left-aligned corner-row placement
  (centred over the host + edge flips) and explained the stale-v49-pack symptoms (the math symbols on
  c/v/b/n/m) - resolved by the user's own push + de-pack re-import (v50, "c bis m stimmen jetzt"); pass 2
  fixed the 7 key with the grow rule above. The user closed the round on v1.2.104 ("Jetzt ist es perfekt")
  and pushed it; the next F-Droid release carries v1.2.104/versionCode 600 per the RELEASE RECIPE when
  asked for.

- **D-508 [Gesten-Kalibrierung langsam] - RESOLVED (§534, v1.2.94), device-confirmed 2026-10-31: the gesture/long-press calibration for
  slow users - the community report's whole solution.** The D-401 space long-press cancels on motion alone,
  an armed-but-never-moved slow tap commits its space ("empty arm" rescue), the swipe travel is
  user-scalable (`d508_space_swipe_scale` / `d508_field_swipe_scale`, 80-160 %), the backspace repeat
  initial delay is a setting (`d508_backspace_repeat_initial_delay_ms`), and three input-tempo profiles
  (Standard/Deliberate/Quick) apply-once-write the sliders - no persistent profile state (the D-301
  lesson). The plan's §7 device checklist passed ("sieht gut aus");
  `AdaptKey-Plan-Gesture-Calibration.md` is CLOSED. See §534 and spec
  G-01/G-02/G-03/G-08/K-01's D-508 addenda.

- **D-505 [Import-Streaming] - RESOLVED, end-to-end verified (§528, v1.2.91; implemented 2026-10-28, NOT yet device-confirmed):
  the whole language-pack import/seeding pipeline streams.** Community report: importing the Russian pack
  threw `OutOfMemoryError` in `LanguagePackInstaller.parse()` (214 MB unpacked entries held as `ByteArray`s
  against the 256 MiB heap; Serbian's 44.7 MB fit, hence "Serbian works"). Import now stages the picked
  archive into a cache file and runs `readVersion` (ZipFile random access, no large entry inflated, skip
  paths extract nothing) -> `extract` (ZipInputStream copy loop into `.part` files, per-entry CRC kept,
  half-extracted files cleaned up on failure) -> `write` (the old atomic renames). The second, unreported
  OOM site found in the same round - `DictionaryLoader.seed()` materialising UTF-16 strings + full entry
  lists (ru: ~430 MB; also fi/uk/it/pl were next in line) - now streams line by line into 20000-entry
  chunked `bulkImport` transactions via `DictionaryAssetParser.forEachWordChunk/forEachBigramChunk`. Proven
  against the real ru archive: full extract under a 64 MB JVM heap in 1.7 s, byte-exact. `largeHeap` was
  explicitly declined; shrinking the ru bigram table itself remains a separate content decision. Device
  confirmation (one real ru import + the D-502 reload surviving) closes the round.

- **D-507 [Combined-Slot dreistufig] - RESOLVED (§531-§532, v1.2.93), device-confirmed 2026-10-29: the bottom-row combined key's slot
  becomes one three-value setting (`CombinedKeyMode`: ?123 / Emoji / Off, default ?123; plain ListPreference,
  D-59's boolean migrated on load) - the emoji mode is the deliberate, redundant second emoji-panel entry
  point beside the extra-row button, and the panel always carries the extra row's return button. User
  device check: the setting renders correctly and all three modes behave - off hides the key, ?123 toggles,
  emoji shows the glyph and opens the panel (after §532's isHiddenKey fix, whose first attempt wrongly hid
  the key in the emoji mode too).**
  See §531-§532, spec L-03 and C-27.
- **D-506 [Basis-Paket-Hinweis] - IMPLEMENTED (2026-10-29, same session as D-504's data half; rides the same 1.2.92/588
  release; a static text, so "device confirmation" is a glance): a "packs are a base" notice on the
  language-packs screen, and the cleanup method moved into the contribution guide.** User request:
  users must understand that missing words, unwanted corrections and glitches usually come from the
  uncurated pack data, not from the app - true for every language today except German, bundled
  English explicitly included - plus a call to improve one's own pack when able. Implementation is
  deliberately tiny: one localized notice TextView under `d280_intro` in `activity_language_packs.xml`
  (string `d506_pack_base_notice` - static text naming German as the only curated pack; if a second
  language ever becomes curated, the string changes with it, no catalog plumbing for a one-bit fact),
  present in all 32 string files (base English + 31 locales, AI drafts per the D-478 precedent), and
  a new "Dictionary cleanup for pack maintainers (D-504)" section in
  `AdaptKey-Language-Contribution-Guide.md` §3 documenting `dictionaries/clean_dict.py`'s workflow
  for native speakers (noun-lemma shield, homograph-checked strays, hand-reviewed band,
  report -> apply -> pack rebuild). No Kotlin code; locale consistency enforced by the existing test.
  History §530.
- **D-504 [Auto-Split entschärft] - RESOLVED (§529, v1.2.92), device-confirmed 2026-10-29: auto-split tuning - the A-05 split no
  longer scales with the autocorrect aggressiveness (own 0.90 bar + a 300 half floor make silent
  junk-half splits impossible) and the German dictionary lost its junk (4,033 rows dropped: uncommon
  proper nouns via the Wiktionary-noun + compound shields, fragments like "sch" itself, English
  strays; pack version 49). User device check: removed the learned "schmeißen", retyped it - stays
  whole, no split; the user closed the round on that basis, waiving the remaining §7 checklist items.**
  See §529, spec A-05's D-504 addendum and `AdaptKey-Plan-Auto-Split-Tuning.md`.
- **D-503 [n-gram-Pinning] - RESOLVED, device-confirmed (§523-§526, v1.2.83-v1.2.86; fully confirmed 2026-10-27): an n-gram
  continuation (bigram/trigram partner) that survives into continued typing keeps the first chip slots.**
  Root cause: D-366's bonus re-weights only candidates already in the pool, and the mid-word pool is a
  frequency-truncated prefix scan a mid-frequency partner never survives. Now pinned (strictly, case- and
  umlaut-folded prefix matching, all matching partners) ahead of the ordinary ranking via
  `orderedContinuations()`/`pinnedContinuations()` in `DictionarySuggestionProvider`, a `pinned` flag held
  through `SuggestionController.update()/resort()` and `SuggestionMerger.merge()`. Two device re-reports
  from the same evening, both fixed: (1, §525, v1.2.85) "Viele Grüße" - `ambiguousCasingChips()` treated
  the pinned "Grüße" (`NOUN,VERB`, casing-ambiguous) like any ordinary candidate,
  `excludeAmbiguousCasingWords()` stripped it and the dual-casing chips fell past the 8-slot cut; pinned
  candidates are now exempt from the pull-out. (2, §526, v1.2.86) "Liebe gr" showed lower-case "grüße" -
  the mid-word `capitalise()` re-derivation keyed on the typed prefix; `DisplayItem.pinned` now rides
  through and both re-derivation gates (render + commit) skip pinned entries, so the canonical casing
  from the bigram/learned entry is what shows and commits. Both device-confirmed 2026-10-27 ("Perfekt! So
  lassen wir das"); the temporary AdaptKeySuggest diagnostic removed in v1.2.87. See §523-§526 and spec
  S-07's D-503 addenda.

- **D-503 follow-up [n-gram-Pinning] - RESOLVED, device-confirmed (§524, v1.2.84; confirmed 2026-10-27): after a function word there is no**
  **pinning at all (Variant B, the left-side gate).** The user's own escalation of the original concern: not
  only the bundled corpus bigrams flood the pinned slots - the *learned* tables accumulate article/function-
  word bigrams without bound during ordinary use (n-grams never decay), so the flood grows with use. The
  gate therefore asks only about the PREVIOUS word (`GermanRules.PINNING_STOPWORDS`: articles, demonstrative
  determiners, prepositions incl. the fused contractions, conjunctions; pronouns and possessives deliberately
  pinnable) via `LanguageRules.pinnedContinuationStopwords()` (default empty - other languages keep the
  unconditional pinning). Bundled/learned continuation data untouched; ordinary ranking + D-366 bonus and
  the blank slate unchanged. The originally sketched right-side-only filter (Variant A) was dropped - it
  would have left the corpus-generic content words ("Stadt", "Zeit") pinned after articles and needed
  per-source reasoning for the learned share. See §524 and spec S-07's D-503-followup addendum.

- **D-502 [Sprachwechsel sichtbar] - RESOLVED, device-confirmed (§521+§522, v1.2.81/v1.2.82; confirmed 2026-10-26): the G-01
  language switch is now discoverable.** Part 1 (§521, v1.2.81): a genuinely fresh language-pack install
  (never an update) selects that language in the keyboard immediately - `LanguagePacksActivity.importPack()`
  persists the switch via `ActiveLanguageStore`, and the resident `AdaptKeyService` adopts it in
  `installStores()` (the store re-read on every reload; no keyboard restart). Part 2 (§522, v1.2.82): the
  letters surface's space key shows subtle «/» swipe chevrons beside the language label whenever at least
  one other language is installed (pure, unit-tested `SpaceSwipeHints` policy - never on the
  symbol/URL/email-mode space keys), and a space swipe with a one-language cycle is swallowed silently
  instead of toasting the already-active language.

- **D-501 [Dark Theme folgt System] - RESOLVED as simplified (§527, v1.2.90; closed 2026-10-28 - on-device confirmation deliberately waived by the user): a Dark Theme that simply follows the system - no switch at all.** Originally requested 2026-10-26 as a three-way switch (System Default / Light / Dark); the user simplified before any code - nobody wants dark keys on a light system or vice versa, so the keyboard is dark exactly when the system is dark and there is deliberately no setting. The mode carrier is the plain `values-night/` resource qualifier (no preference key, no strings, no backup mapping): `values-night/colors.xml` overrides the differing tokens, identical-in-both-modes tokens stay absent (the pale-blue press flash, the trash pair, D-247's forget pair, the launcher brand colour). The D-24 overlay's three literals became resources first (`touch_model_fill`/`stroke`/`dot`); D-136's `isAppearanceLightNavigationBars` now derives from the creating configuration's uiMode instead of unconditional `true`; the live flip rides on the framework's input-view recreation on the configuration change, no preemptive machinery. Settings screens were already dark-capable via `Theme.Material3.DayNight`. Plan + palette table + device checklist: `AdaptKey-Plan-Dark-Theme.md`. One version bump for the whole feature (1.2.89 → 1.2.90/versionCode 586). The user waived the on-device check the same day (he did not want to put his system through the day/night flip exercise); the palette is declarative resource data and the only logic change is D-136's one flag line, so the feature is closed as implemented.

- **D-500 [C-28 Auto-Caps-Schalter] - RESOLVED (§537, v1.2.97), device-confirmed 2026-10-31 ("funktioniert wunderbar"): the C-28
  "Auto-capitalisation" switch (default on) directly above C-10 - the coarse, dumb gate mirroring the big
  keyboards' own toggles (Gboard/iOS/Samsung); off = no live Shift-arming anywhere and no linguistic
  force-capitalisation at the ordinary commit ("tisch"/"llm" commit as typed), with editor mandates,
  chips, split/merge/fusion, autocorrect (C-22) and all guards untouched.** Plan:
  `AdaptKey-Plan-D500.md` (CLOSED, device check done); spec's Auto-Capitalisation Switch section; full
  round in History §537.

- **D-19/G-03 [Gesten-Schalter (externer PR #11)] gesture toggles (external PR #11) - RESOLVED (§520, v1.2.79/v1.2.80, adopted 2026-10-26).**
  BISCLab's PR imported (cherry-picked, authorship preserved, each commit bumped per convention):
  "Wischen zum Seitenwechsel" (`d19_surface_swipe`) turns the horizontal full-field page swipe off
  (?123/ABC remains the only switch), "Nach unten wischen schließt die Tastatur"
  (`g03_swipe_down_dismiss`) turns the dismiss off (an open extra row still closes; the system back button
  remains). Both default on, both in the gesture category after the D-401 row, backup export/import
  included, English + all 31 UI locales translated (`UiLocaleConsistencyTest` green). Gating sits at the
  `GestureAction` dispatch (tap fallback) + `dismissKeyboardOrCloseExtraRow()`; G-01/G-02 and the D-488
  chip reject-drag are unaffected. Spec addenda in G-01 (D-19 passage) and G-03; mapper/Robolectric tests
  added; the D-89 feature catalog deliberately lists neither switch (see §520). Device-confirmed
  2026-10-31 including the off states (on-state is behaviour-identical by construction).

- **D-499 [Slash ins Komma-Popup] - RESOLVED (§516, v1.2.75).** `/` re-added leftmost into the comma key's popup
  (`/ - , : ; _`, comma still pre-selected by value); `URL_SLASH_ALTERNATIVES` deliberately stays
  aliasing the comma list (user decision 2026-10-26 - the D-144 no-duplicate rule is consciously dropped,
  D-44's value pre-selection keeps the straight-up release typing `/`); `EMAIL_AT_ALTERNATIVES` decoupled
  to `- _ +` (user: `,` `:` `;` are outright nonsense in an email address). See §516.

- **D-498 [Backslash neben Slash] - RESOLVED (§517, v1.2.76).** Backslash (`\`) added next to the slash on every Latin surface:
  `7`-key popup `/ \ ⁷` on all six layouts (one shared number-row builder now), page 1's `÷` popup
  `/ \ ÷ :`, page 2's primary `/` gains `\` as its single direct-commit hint. `v`'s AltGr hint stays
  `/` (user decision). See §517.

- **D-497-followup [Varianten im Pack-Hint] - RESOLVED (§519, v1.2.78; confirmed by the user 2026-10-26: "Was ich selbst beurteilen kann, bestätige ich hiermit").** The confirmed proposal table was rolled out to all 15 packs (cs sk hr bs pl et hu ro da nb sv fi pt it fr) plus lt in §518 - pure data changes, every pack `version.txt` +1, zip rebuilt, Catalog Entry +1. The French scatter-workaround hints (t/w/y/z/k) stay as deliberate duplication; freeing them is an unmade UX decision. See §519.
- **D-497 [Varianten im Pack-Hint] - RESOLVED (§518, v1.2.77).** Lithuanian `ė`/`ū` reachable: the L-05 pack-hint mechanism now
  accepts comma-separated multi-variant values (`e=ę,ė` → real popup, first variant pre-selected); lt
  `hints.tsv` carries `e=ę,ė` / `u=ų,ū`, pack v3 rebuilt, Catalog Entry 2 → 3. Mechanism general - the
  other diacritic-rich packs' data changes await the user's per-language variant review. See §518.

- **D-494 [Fremdwörter nicht lernen] - RESOLVED, device-confirmed (§513, v1.2.73; confirmed 2026-10-26): foreign-dictionary words (English**
  **above all) no longer enter the active language's learned store - `learnWord()`/`learnWordStrong()`/**
  **`reinforceFromTier3()` now gate on the existing `knownInOtherLanguage()` shield (previously correction-side**
  **only); the unigram is skipped, the n-gram context still learned (D-327 split). Existing polluted entries:**
  **forget once via the editor, they are no longer reinforced. See §513 and spec W-02's D-494 addendum.**
- **D-493 [schmeißen-Meldung] - RESOLVED (§529, v1.2.92), closed 2026-10-31 without its own code round: the reported
  "schmeißen" -> "sch Meißen" split at Medium was D-504's exact measured shape ("sch" 84 x "Meißen" 352
  = 0.77 >= Medium's old 0.75), now pinned at exactly 0.0 silent confidence by the new split bar (either
  half below frequency 300 -> no silent split; `SplitEvaluationTest`), and device-confirmed by the user
  2026-10-29 with this very word (the learned "schmeißen" entry forgotten first, retyped - stays whole,
  no split). The data half resolved alongside: `Meißen` (and `sch`) left `dict.tsv` in §529's cleanup as
  agreed; the schmeißen family itself stays absent - the word is an unknown token (escalation cost
  accepted, no everyday-word data round opened for it). See §529, spec A-05's D-504 addendum.
- **D-492 [Paste-Form (Span-Liveness)] - OPEN, reported 2026-10-23, root-caused by code reading (2026-10-23, refined same day with the**
  **user's observation that it "meistens" fires on system credential-manager fills) - two defect classes; the**
  **primary one is a stale-composing hole in onUpdateSelection's own-edit detection.**
  All `AdaptKeyService.kt` line numbers below are as of v1.2.71 (versionCode 567) - re-locate before trusting.
  User report: inserting username/password from the system duplicates parts of the text - sometimes the
  password (silently, so the login fails), sometimes an email whose TLD ends up repeated. Flow per the user:
  type into the username field, the SYSTEM's credential manager pops its saved-credentials picker (not
  AdaptKey), one is picked, the fill lands - and the duplication happens right there.
  **RE-REPORTED 2026-10-28 (still unresolved - the round below shipped the root-cause ANALYSIS only, no
  code fix has landed yet; what reads as "gefixt" was commit aedc95d, docs-only): new shape - the system**
  **password manager's fill doubles the WHOLE password in a field the user never typed into.** Tap the
  EMPTY password field, pick an account from the system's suggestion, and the field reads the password
  twice. New code finding for this empty-field shape: the automatic debounced caret reclaim
  (`reclaimWordAtCaret`, `RECLAIM_DEBOUNCE_MS = 100`) has NO login-field guard - roughly 100-200 ms after
  the fill's own caret echo it reclaims the freshly autofilled value's trailing LETTER run into an
  AdaptKey-owned composing token (`setComposingRegion` + model state; an all-letter password is reclaimed
  whole, a username's trailing fragment likewise). `reclaimPossible()` (the manual chip) already excludes
  login fields explicitly (AdaptKeyService.kt:8251) - the automatic reclaim never got that same exclusion.
  From that state the primary hole below applies unchanged: the next app-side write that kills the
  editor-side span (a second autofill pass, a form re-render, a WebView re-layout - plausibly the
  "bestimmte Dienste") leaves the stale model alive, and the user's next keystroke or the keyboard's
  Enter ("Weiter") re-materialises the model's whole stale token at the caret via
  `commitVerbatimFieldFragment`'s `setComposingText` - the doubled value. Diagnosis note: D-150's
  password-field guard deliberately silences ALL diagnostics in a PASSWORD field, so this exact shape can
   never appear in a captured log by design - the USERNAME field (same mechanism, trailing fragment) is
   the realistic log path.
   **RE-REPORTED 2026-10-30 (third opening - a plain PASTE, full AdaptKeyJitter log captured): the**
   **deferred cosmetic rewrite duplicates, and fix 1's content check alone cannot catch the shape.**
   Ordinary Chrome text field (no login field involved - fix 0's gate does not apply). Chain, each step
   visible in the log: paste echo (caret [0,0]->[15,15], composing empty) arms the debounced D-62
   caret-move reclaim -> reclaimSurroundingWord takes the pasted text's trailing "Besuch" (anchor 9) via
   setComposingRegion(9,15) + setComposingText, and updateComposing() schedules composingPreviewRunnable
   at +200 ms (EXPENSIVE_SUGGESTION_DELAY_MS) -> ~170 ms later Chrome KILLS the editor-side span (echo
   candidates=[-1,-1] at a MATCHING caret [15,15]: the early return on the caret check keeps the stale
   model; the text itself is still intact at the anchor, so even the planned fix-1 content verification
   would pass here) -> the preview runnable fires, all its guards pass (same token, live ic, unchanged
   expensiveSuggestionSeq), and its application callback calls updateComposing() ->
   setComposingText("Besuch") with no live span INSERTS a second copy at the caret ("BesuchBesuch", span
   [15,21]) -> the next echo trips the EXTERNAL branch whose finishComposingText() commits the copy; the
   user had to delete 6 characters by hand. Two lessons for Runde B: (1) the duplicating write can be the
   purely cosmetic, deferred one (composingPreviewRunnable's application callback) - no keystroke or
   Enter involved at all; (2) span liveness - the candidates echo - is the only signal that distinguishes
   this shape; content verification cannot.
   **PASTE SHAPE IMPLEMENTED (2026-10-30, v1.2.95 - the third opening's mechanism; see §535):** the
   echo's span state is recorded per callback (`lastEchoComposingSpanPresent`, D-149 pattern, default
   true, never destructive); a killed span is re-marked in place via `setComposingRegion` after a
   synchronous caret+content verification (`ComposingSpanReMark.decide`, pure, 13 unit tests;
   `reMarkComposingSpanIfKilled` wired into the matching-caret early return of `onUpdateSelection`), and
   the cosmetic `composingPreviewRunnable` rewrite is gated on the same helper (skip when unverifiable -
   a false skip loses only a colour update, a false pass duplicates text). The keystroke path is
   protected transitively (the re-mark restores the span on the kill echo itself). Invariant accounting
   in §535. 1,814 unit tests green; `:app:assembleRelease` green. NOT yet device-confirmed (paste into
   Chrome, wait out the preview window, confirm no doubling). **Still open from Runde B:** the
   credential-fill *content-mismatch* hole (refill with a different value at a matching caret - the
   re-mark's content check fails conservatively and the stale model survives a keystroke) needs fix 1's
   destructive-EXTERNAL routing decision; fix 4's `learn()` guard likewise; the captured Username-flow
   log that work order asks for is still the opening condition.
   **ROUND A IMPLEMENTED (2026-10-28, v1.2.88/v1.2.89 - fixes 0 and 2-refinement from the list below):**
  the automatic debounced caret reclaim no longer runs in login-relevant fields
  (`reclaimSuppressedForFieldKind`, mirroring `reclaimPossible`'s own exclusion; the Shift-only rearm
  branch per D-455 stays, plus a defensive second gate inside `reclaimWordAtCaret` itself), and
  `commitVerbatimFieldFragment` no longer rewrites the model's text at the fragment's end
  (`finishComposingText()` alone - a no-op once the span is dead; the shrink-write remains only for the
  genuine mid-fragment split). Together: AdaptKey no longer takes composing ownership of a filled
  credential, and the commit path can no longer re-materialise a stale token at the caret. 1767 unit
  tests green; `:app:assembleRelease` green. NOT yet device-confirmed - needs the reported flow (empty
  password field, pick from the system password manager) repeated on the device. **Still open: fix 1
  (the onUpdateSelection content/span verification) and fix 4 (the `CredentialStore.learn()` guard) -
  Runde B, per the work order below, once a captured Username-flow log picks the opening.**
  **PRIMARY (the credential-manager flow): the own-edit gate is caret-position-only.** `onUpdateSelection`'s
  external-write detection (AdaptKeyService.kt:1850-1912) returns "own edit, do nothing" purely on
  `SelectionTruth.isAtExpectedCaret(composingAnchor + composingCursor, ...)` at line 1878 - it never checks the
  document CONTENT under the believed composing span. The credential manager's fill is an app-side write
  (`View.autofill` -> `setText`) that (a) destroys the editor-side composing span and (b) moves the caret to the
  end of the filled value; AdaptKey only ever sees the asynchronous `onUpdateSelection` echo. Two openings:
  (i) when the fill leaves the caret where the model expects it (cleanest case: the manager filled the same
  value the user had just typed - the everyday case, since the user was typing exactly that credential), the
  positions match and the early return keeps a stale live composing model over a span the editor no longer has;
  (ii) even with mismatching positions, the user's immediate next action (the login form's "Weiter"/Enter, or a
  keystroke) can be processed before the echo arrives - the same race the spec §1 guardrail already documents
  for lagging echoes. Either way, the next AdaptKey write re-materialises the stale fragment:
  `handleEnter` -> `finalizeAndCommit("")` -> the login short-circuit -> `commitVerbatimFieldFragment`
  (line 5306) does `ic.setComposingText(beforeText, 1)` (line 5326) - creating a FRESH composing span with the
  model's stale text at the current caret, i.e. at the end of the filled value. Result: typing the full
  "peter.m@gmail.com" (last fragment "com" composing), picking the credential, tapping Weiter ->
  "peter.m@gmail.comcom" - exactly the reported duplicated TLD ("mehrfach" on a retry/resubmit cycle); in a
  password field the user had typed into first, the whole typed password duplicates (invisible behind the
  mask -> login fails). A keystroke instead of Enter duplicates through `insertComposingChar`/`updateComposing`
  -> `setComposingText` the same way.
  **SECONDARY (standalone, no credential manager involved):** (a) the three clipboard-chip write paths mutate
  the document without touching AdaptKey's composing bookkeeping - `Kind.CLIPBOARD` (native
  `performContextMenuAction(paste)`, line 7629) and `commitClipboardExtraction` (FIRST_LINE/FIRST_CODE,
  line 2641) never call `finishComposingText()`/`clearComposing()` (the `Kind.CREDENTIAL` chip at line 7661
  does). In a password field the ENTIRE typed value sits composing (login fields commit per-fragment only at
  `.`/`@`/`-`/`_`/`/`), and the paste chip IS offered there (`onStartInputView`'s initial-chip else-branch,
  line 2168-2171, PASSWORD included) - typing the password, then pasting it "to be sure" from the password
  manager's clipboard entry yields `typed+clipboard`, invisible in the masked field. (b) `Kind.CREDENTIAL`'s
  replace step silently degrades to "append" when `getTextBeforeCursor` returns null (line 7663-7667):
  nothing is deleted, `commitText(item.word)` appends the full value after the typed prefix - restricted
  editors that refuse text reads are exactly the login-shaped ones.
  **AMPLIFICATION (both classes): one corruption event is learned and re-offered forever.**
  `CredentialStore.learn()` validates nothing beyond `isBlank()` (CredentialStore.kt:57), learning is
  immediate with no threshold (D-142's own "precise by construction" premise - false exactly when a write path
  glitched), and `emailDomainsFor` derives offered domains from raw stored values
  (`substringAfterLast('@')`, CredentialRanking.kt:54) - a stored "user@web.dede" becomes a permanently
  offered "web.dede" domain chip; identity is exact-match, so clean and corrupted entries coexist. This is the
  recurring "TLD mehrfach" observation.
  **Recovery available now:** Settings -> Credentials (D-180 per-entry forget, or clear-all) removes the
  corrupted entries.
  **Fix direction (needs the user's go, per convention; device log first - the existing `AdaptKeyJitter` diag
  already logs composing/anchor/candidates per callback, so one captured repro of the credential flow shows
  whether the positions-match hole (no EXTERNAL line) or the race fired):**
  0. (new, from the 2026-10-28 re-report) Exclude login-relevant fields (`loginFieldKind != NONE ||
     urlMode || noSuggestionsField`) from the AUTOMATIC debounced caret reclaim, mirroring
     `reclaimPossible`'s own existing exclusion - AdaptKey must never take composing ownership of text it
     did not write, most of all not of a credential the system password manager just filled. The Shift
     re-derivation half (D-455's rearm path) stays.
  1. Content-verify the composing span when the editor reports no span: when `composing.isNotEmpty()` AND the
     remote `candidatesStart/candidatesEnd` are `-1,-1`, that mismatch must not decide by itself (spec §1
     invariant 2 - remote candidate reports are not trusted) but SHOULD trigger the already-existing
     synchronous `getExtractedText` check; if the document no longer holds `composing` at `composingAnchor`
     (or the caret differs), run the existing EXTERNAL branch (finishComposingText + clearComposing). The
     read-free common case (our own writes echo with a live candidates range) stays read-free; a stale-candidate
     false trigger only costs one extra read, and the read decides.
  2. A commit-side backstop at the destructive write itself (closes the race): `commitVerbatimFieldFragment`
     verifies right before its `setComposingText` that the document at `composingAnchor` still holds
     `composing` (one atomic extracted-text read, the established §1 pattern); if not, clearComposing and
     commit only the delimiter.
  3. The clipboard-chip paths get the same `finishComposingText()` + `clearComposing()` prepare step the
     CREDENTIAL chip already has.
  4. A narrow `learn()` guard: refuse/rename when the field's actual tail was not the prefix of what was
     committed, and/or a minimal email-shape check for EMAIL entries (no duplicated-label domains).
   5. D-150's password guard applies to every diagnostic line added here.
   **2026-10-28 refinement of fix 2 (from re-deriving the empty-field shape): a content check alone cannot**
   **discriminate the killed-span case (the refilled value reads identical at the anchor), so the**
   **commit-side backstop should simply stop re-writing in the common caret-at-fragment-end case:**
   `finishComposingText()` commits the live span in place, is a no-op once the span is dead, and the
   delimiter is the only thing this path ever needs to add. `setComposingText(beforeText)` stays only for
   the genuine mid-fragment split (`composingCursor < length`), where the real span must shrink. Never
   rewriting model text at fragment end makes the duplication impossible on this path regardless of which
   opening produced the stale model.
   **Work order once a repro exists (the checklist to work through):**
   (1) Capture the repro's `AdaptKeyJitter` diagnostic log (adb logcat, type the username, pick the credential,
   tap Weiter). Read it against the two openings: a callback with matching positions and NO `EXTERNAL` line
   while the fill happened = the positions-match hole; an `EXTERNAL` line arriving only after the user's next
   action = the race. Either confirms the primary mechanism; a log matching NEITHER shape sends this analysis
   back for re-derivation instead of a fix. (2) Implement fix 1 + fix 2 together in one round (they share the
   same extracted-text reading); weigh the `onUpdateSelection` wiring against spec §1's four invariants before
   shipping. (3) Fix 3 and fix 4 can ride along or follow as their own round; the pure parts (span-verification
   predicate, `CredentialStore` guard) get unit tests per the project's pure-policy convention. (4)
   Device-confirm against the exact repro, release per the RELEASE RECIPE, and remember the pack/push lesson:
   code fixes ride with the app update, nothing pack-related here. (5) **On closure, TRIM THIS ENTRY** to the
   standard one-line RESOLVED stub pointing at the round's §-entry - the full analysis moves to
   `AdaptKey-History.md` with that round per the usual pruning convention, so this section does not flood.
- **D-491 [Shift-Arm schützt manuellen Press] - RESOLVED (§513, v1.2.73), device-confirmed 2026-10-26: a manual Shift press (arm or deliberate**
  **disarm) is no longer wiped by the debounced caret re-derivation scheduled by the previous commit's echo -**
  **a Shift tapped inside the ~100 ms post-commit window now capitalises the next letter.** See §513 and spec
  G-05's D-491 addendum.
- **D-490 [Doppel-Backspace-Default] - RESOLVED (§536, v1.2.96), device-confirmed 2026-10-31 ("sieht gut aus"): the D-348
  double-tap-Backspace revert is the fresh-install default (on).** User request: "Double Tab Revert sollte
  der Standard sein." Pure default flip at the four default sites (`AdaptSettings`/`RawSettings`/
  `SettingsStore` DEF + the preference XML's `android:defaultValue`) - an explicitly stored Off keeps
  working, backups carry only stored values, so a never-toggled install follows the new default with no
  migration. See §536.
- **D-489 [Doppel-Shift-Brecher] - RESOLVED (§512, v1.2.72): an intervening keystroke on another key (letter/space/delimiter/backspace/**
  **layer switch, a long-press, a popup selection) now breaks G-05's double-tap pair - fast letter-Shift-letter-Shift**
  **typing no longer toggles the word's case; the second Shift acts as the ordinary toggle instead.** See §512 and
  spec G-05's D-489 addendum.
- **D-487 [Dropdown-Prototyp verworfen] - WITHDRAWN and closed (2026-09-28, §510; user confirmed the c06 look as final): the inline `DropDownPreference` prototype was rejected on the**
  **device; the existing `ListPreference` look (c06) stays the standard, so no other setting is converted.**
  Original entry, kept for the record: convert other pick-one settings to inline dropdowns - the user was still to
  choose which. Background: D-486 is the app's first `DropDownPreference` (a spinner in the row,
  no dialog), a prototype (§509) the user wants to judge on the device before deciding. Today's other choices:
  three `ListPreference` dialogs - `d389_learned_word_expiry_window` (forget unused words), `c04_highlight_color`
  (its dialog is a bespoke coloured list, D-302, so a plain dropdown would lose the colour rendering and needs its
  own thought) and `c06_llm_threshold` (mini-LLM) - and three `LabeledSeekBarPreference` sliders for ordered
  intensity scales (`d353_autocorrect_aggressiveness`, `d352_auto_split_mode`, `d391_auto_merge_aggressiveness`),
  which the user has not asked to change. Standing rules (memory): "none/off/never" always first; a dropdown for
  unordered pick-one, a slider for ordered scales. Nothing to do until the user names the settings.

- **D-486 [Raum unter der Tastatur] - RESOLVED and fully closed (§508 - §510, v1.2.70): the keyboard sat a gesture-bar-height too
  high on a Chinese phone without gesture navigation - a three-position "room below the keyboard" slider
  (None / Navigation bar / Automatic) as the last Layout entry, an automatic three-button detection, and
  an inset line in the diagnostic log.** The list look was device-confirmed 2026-09-28; the user closed
  the round 2026-10-31 ("bisher keine Klagen") - the phone's inset behaviour is fine in practice, closing
  the only-the-device-can-answer question about Automatic. See §508/§510 and spec §50.

- **D-483 [Launcher-Label] - RESOLVED (§507, v1.2.67; reported 2026-09-28, device-confirmed 2026-09-28): the launcher label "AdaptKey Settings" is truncated and confusable**
  **with the system Settings, reported by the Ukrainian MR tester - check every language, not just Ukrainian.**
  Report: in Ukrainian the label becomes "Налаштування AdaptKey" and is cut to "Налаштуван…" in the app drawer,
  so it looks like the system Settings app; suggestion: just "AdaptKey". Cause (checked in the code): the
  launcher entry is `SettingsActivity` (`AndroidManifest.xml`, `MAIN`/`LAUNCHER`) and carries
  `android:label="@string/settings_title"`, so the launcher label is the settings screen's own title, translated
  into all 31 `values-xx` (the tester's Ukrainian one is `Налаштування AdaptKey`; German/Greek follow the same
  pattern `Ρυθμίσεις AdaptKey`). `app_name` is already plain `AdaptKey` everywhere. Direction: set the
  `SettingsActivity` label to `@string/app_name` for the launcher; if the in-screen title should stay
  "AdaptKey Settings", set it in code (the theme is `NoActionBar`, so check where the title is actually drawn
  first) or leave it as the plain name. Also decide what happens to the other 31 `settings_title` translations
  (drop, or keep for the in-screen title only). Small, but touches the manifest and every locale file, so it
  needs the user's go before starting.

- **D-484 [Zurück-Pfeil (Einstellungen)] - RESOLVED (§507, v1.2.67; reported 2026-09-28, device-confirmed 2026-09-28): Settings sub-screens have no visible Back button.** Reported as
  generally perceived as odd. There are 9 `AppCompatActivity` sub-screens (`BackupActivity`,
  `BlacklistActivity`, `CalibrationActivity`, `CredentialsActivity`, `DiagnosticLogActivity`,
  `FeatureOverviewActivity`, `LanguagePacksActivity`, `LearnedWordsActivity`, `Tier3ModelActivity`) below
  `SettingsActivity` as the root, all under `Theme.AdaptKey`, which is `Material3.DayNight.NoActionBar` - no
  action bar, so no up-arrow exists anywhere and only the system back gesture/button leaves a screen (a grep
  found no `HomeAsUp`/`supportActionBar`/`NavigateUp` code at all). Direction: one shared mechanism, not ten
  copies - e.g. a small helper/toolbar layout (`MaterialToolbar` with a navigation icon calling `finish()`, plus
  the screen's title), applied to every sub-screen and taking the edge-to-edge inset handling the D-188 fix
  already added per Activity into account; the app-wide `NoActionBar` theme keeps working. New accessibility
  string for the arrow's content description in every `values-xx` (project rule, see memory). Note that
  D-483's title question overlaps: whatever draws the screen title becomes the toolbar.

- **D-485 [Kalibrierung: OK-Knopf] - RESOLVED (§507, v1.2.67; reported 2026-09-28, device-confirmed 2026-09-28): the calibration screen has no OK/Done button.** Seen in the
  onboarding path (`OnboardingStep.CALIBRATION` opens `CalibrationActivity`), but it is the same screen as in
  Settings. Nothing is actually missing functionally - choosing a style already persists immediately
  (`previewAndConfirm` -> `persistPattern`) - it is only reassurance. Today the only way out is "Skip"
  (`calibration_skip`, D-73: it silently applies TWO_THUMBS, so it is not a neutral "leave"), or the system
  back. The risk to design around: an OK/Done that only calls `finish()` must not be confusable with "Skip"
  (which overwrites the current style), so the label and behaviour need a decision - e.g. "Done" that just
  closes and keeps whatever is selected, shown once a style has been chosen, and "Skip" only while nothing has
  been chosen yet. Probably folds into D-484's Back button for the Settings path, but the onboarding path
  still wants an explicit forward action. New string in every `values-xx`.

- **D-475 [Sauberer Lern-Fix (offen)] - OPEN, not started (2026-09-20): the "clean fix" for the touch-zone learning signal - needs its**
  **own design discussion before any code.** Background: D-474 (§497) adds a switch that freezes touch-zone
  learning, because the user found that drifting zones eventually *cause* the mistaps they were meant to
  absorb. Reading the code for that discussion showed why this is plausible (a code-reading hypothesis, not yet
  proven against real device data): (1) the "confirmed key" fed to `OffsetModel.record()` is simply the key
  the model itself resolved at `ACTION_DOWN` (`AdaptKeyboardView`'s ACTION_DOWN branch) - a self-training
  loop; a mistap that lands in B's zone but was meant for A trains B toward A. `OffsetModel`'s own class KDoc
  already names "a stronger confirmation signal" as the planned replacement, which never arrived (only a
  rejected D-39 raw-coordinate correction un-records one tap, D-140). (2) The D-109/D-133/D-231/D-233/D-397
  caps bound only the *mean* offset - the variance has a floor (`VARIANCE_FLOOR_FRACTION`) but no ceiling.
  (3) Nothing is ever forgotten: `count`/`weightSum` grow without bound, and the seed is only
  `SEED_COUNT = 25` samples, so it is dominated after a few dozen taps per key and a bad typing phase stays
  baked in until a manual reset. Candidate directions, none decided: (a) **word-level supervision** - defer
  `record()` from `ACTION_DOWN` to word commit and train each tap against the letter the *final, accepted*
  word actually contains (`composingTaps` already retains the raw taps, T-02), so a mistap that autocorrect
  fixes becomes a *positive* lesson for the intended key instead of a wrong one for the resolved key - the
  root-cause option, but it touches the composing-state commit paths spec §1's guiding principle flags as
  fragile; (b) a variance ceiling; (c) a seed-anchored prior - give the seed a much larger pseudo-count so
  learning shrinks toward it instead of overwriting it; (d) forgetting (exponential decay or windowed
  statistics); (e) a style-dependent policy (the user's own hypothesis: learning matters mostly for Both
  Thumbs, whose seed is flat/unbiased, and adds little for the other four styles). Needs data before
  deciding: a JVM replay harness is cheap since `OffsetModel` is pure, fed with real taps from the opt-in D-09
  raw-tap recording or the D-243 `rawTap` diagnostic lines. Until then D-474's switch is the on-device A/B
  tool (Reset calibration, then switch learning off).

- **D-476 [Drum-zu-drum-Tag] - FIXED and device-confirmed (§500, v1.2.60; confirmed 2026-09-24): `Drum` was tagged bare `NOUN` in**
  **the German dictionary and therefore auto-capitalised.** `dictionaries/de/dict.tsv` held `Drum 33 NOUN` and
  `Drums 27 NOUN,OTHER` (lemma `Drum`) - both the English word (band/drum kit) from the Wikipedia corpus - and
  no lower-case `drum` row, although German has a real lower-case adverb `drum` (= "darum": "sei's drum",
  "Drum und Dran", "drum herum"). Fixed as recommended and agreed: `Drum` replaced by a lower-case `drum 33
  OTHER` (the shape of `drin`/`drauf`/`drüber`), and `Drums` **removed entirely** (the user's call: it is only
  the English plural of the word whose capitalised singular went). Checked before applying: no other row had
  `Drum` as its lemma, no bigram mentions either form, and `drum` stays protected from autocorrect - its only
  strong edit-distance-1 neighbour is `darum` (1023), 31x more frequent, well below A-01's ~106x override ratio
  (the `dich`/`dir` check D-473 did). See §500.

- **D-477 [Fusions-Metrik: Wortmodell] - FIXED and device-tested by the user (§498 v1.2.58 + §499 v1.2.59; confirmed 2026-09-20): the A-06/D-391**
  **merge did not turn `"Na hbarn"` back into `"Nachbarn"` - four independent obstacles.** User
  report: intending `Nachbarn`, the `c` tap landed as a space, giving `"Na hbarn"` (first reported as `"Nah
  hbarn"`; the logs show `Na` + space + `hbarn`). The user enabled the merge (C-25 defaults to Off) and saw
  identical behaviour on all three levels. Traced from two Diagnostics logs plus throwaway JVM probes against
  the real bundled `language_profiles.tsv` and the real `dictionaries/de/dict.tsv` (probes deleted afterwards):
  1. **A-03's foreign-language guard switched the fusion off - FIXED §498.** Log 1: `dictChoice
     .suppressAutocorrect=true` for `typed="hbarn"`, `tokenContextBefore="Na "`. `LanguageClassifier
     .isForeign("Na hbarn")` is true on the real profiles (Tagalog, confidence 0.15) - two words is barely above
     `minWords = 2` and the typo itself tips it; the fusion was gated on `!suppressAutocorrect`. With a longer
     context (`"Das sind meine Na hbarn"`) it is not flagged, so this bites mostly on the first two words of a
     note. The fusion is now gated on `knownElsewhere`, the autocorrect toggle and the revert guard only.
  2. **`hbarn` was a learned word - user-side, resolved.** `tryFuseAcrossSpace` returns null when the right token
     is already recognised; log 1 showed `hbarn` as a next-word prediction (learned bigram) from earlier test
     repetitions. The user forgot it (log 2 no longer offers it). Lesson for repeat tests: use a fresh typo.
  3. **`applyFusion()`'s document check could never match - FIXED §498, found from log 2.** Log 2 (long context,
     `suppressAutocorrect=false`, `hbarn` unknown) still did not merge. `applyFusion` compared
     `getTextBeforeCursor(previousWord.length + 1)` with `"$previousWord "` while `hbarn` was still composing,
     i.e. it compared the *tail of the composing token* (`"arn"`) with `"Na "` and silently abandoned every fusion
     ever attempted. D-391's glue was never device-run or unit-tested (this project's Android-glue convention),
     which is how it survived; my first probe covered `TokenRepair` only and wrongly implied the rest worked.
     Now verifies `TokenRepair.fusionSpan(previous, typed)` = `"Na hbarn"`; new diagnostics report the candidate,
     confidence, threshold and any abandonment.
  4. **The confidence metric itself was far too strict - FIXED §499 by replacing it with the user's class model.**
     `MergeConfidence` is pure absolute frequency (`ln(freq)/ln(300)`, nouns `/ln(8000)`), ignoring which of the
     two tokens is unrecognised. `nachbarn` (freq 418, noun) scores 0.672 - only Aggressive (0.55) passes - and
     D-391's own example `"Ar eitstag"` scores 0.322, clearing no level. **Correction of an earlier claim:** the
     first measurement (61,186 spurious-space cases, "4.8 / 10.2 / 26.1 % pass") counted each dictionary word
     once; weighted by how often words are typed (a real error hits a word in proportion to its usage) the
     current metric lets through **53 / 67 / 83 %** at Cautious / Medium / Aggressive. The misses are mid- and
     low-frequency words like `Nachbarn`, not the whole population. A first recommendation built on the
     right fragment's length (C1-C3) was withdrawn on the user's objection - the dropped connector can sit
     anywhere in a word, and it would have scored `au h` -> `auch` worst.
     **The user's model, which the data supports:** classify the last two tokens by which of them is not a word.
     Usage-weighted error mass (connectors `c v b n m`): both unknown **34 %**, left known / right unknown
     **30 %**, left unknown / right known **23 %**, both known **14 %**; one-letter fragments (`au h`) are 32 % of
     the mass. Coincidental-fusion rates per candidate pair: both unknown **0.000003 %** (2 of 6.25 M),
     exactly one unknown **~0.001 %** (41 of 4.5 M, 18 of 1.2 M), both known **0.11-0.19 %** raw (real phrases such
     as `der er`, `den er`, `war es`, `sei er`->`seiner`), but only **0.0026 %** (1 of 38,388 attested phrases,
     1 of 90,000 random common pairs) once a both-known fusion additionally requires *fused frequency >=
     min(part frequencies)*; that keeps 40 % of the both-known true errors by type, and 99.4 % of them are
     unattested bigrams (an attested-pair veto costs nothing). One-letter fragments coincide ~1 % of the time
     (`der e`, `in a`) and frequency alone does not separate them by type - the usage-weighted view (where
     `auch` dominates) does. The connector set does not matter much: the whole bottom row `y x c v b n m` (what
     the code uses) vs `c v b n m` (what T-05 names) differs by ~3 % of positives and 0-3 coincidences; `c v b`
     alone would drop 60 % of the positives (`n`/`m` are common letters).
     **Implemented (§499):** `MergeConfidence` and the numeric thresholds are gone. `tryFuseAcrossSpace()` returns
     the raw evidence (`FusionCandidate`: fused word and frequency, `FusionClass` BOTH_UNKNOWN / ONE_UNKNOWN /
     BOTH_KNOWN, one-letter flag, the parts' frequencies, attested-pair flag) and accepts an unrecognised
     *left* token too; `AutoMergeAggressiveness.rejection()` decides per level - **Cautious** both unknown,
     fused freq >= 30 (1,000 for a one-letter token); **Medium** at least one unknown, same floors; **Aggressive**
     also both known, floors 10 / 300, and then only if the fused word is >= the rarer part's frequency and the
     pair is not an attested bigram. Frequency is a degressive per-level floor (a junk-row guard), no longer
     a score. The floors were tuned from the measurements above, adding one more set (unknown token x single
     letter) to bound Cautious. Measured by the new `FusionEvaluationTest` (real dictionary; recall weighted by
     usage): **recall Cautious 18.3 % / Medium 64.5 % / Aggressive 86.3 %**; **no level fused any of 38,388 real
     attested phrases or 90,000 random common pairs**; coincidences over 582,000 unknown-token pairs: Cautious
     0, Medium 5, Aggressive 8; over 46,400 single-letter pairs: 1 / 19 / 46. `Na hbarn` -> `Nachbarn` (one
     unknown fragment) is accepted at Medium and Aggressive, refused at Cautious by design; `au h` -> `auch` at
     Medium. **Known, accepted looseness (user's call, 2026-09-20):** Cautious misses `au h` -> `auch` because
     `au` (357) is a real word; the fused word is ~380x more frequent than that part. A possible later
     refinement - Cautious also allowing one known part when the fused word is >= ~100x its frequency - was
     not measured or built; the user judged the gap too rarely noticeable to matter. Not adopted: a length-of-fragment bonus (arbitrary - the dropped connector can sit anywhere) and
     the spurious space's tap position (see D-479).

- **D-479 [Spurious-Space-Position nutzen (Idee)] - OPEN, idea only, deliberately not started (2026-09-20): use the spurious space's own tap position**
  **as soft evidence for the fusion.** In the user's logs the space tap sits at x = 434-436 while the `c` key's
  centre is ~427 (key pitch ~106 px), i.e. within a tenth of a key - a physical signal for *which* connector
  was meant that the lexical model does not use. It would need new state (the tap's x stored with the
  previous word) and the key geometry at commit time, and could only ever be a soft factor, never a gate: the
  user's own tests tap arbitrary places on the space bar on purpose. The user's own assessment (2026-09-20):
  probably a source of confusion for traceability ("eher eine Störgröße in der Nachvollziehbarkeit") and likely
  unnecessary if the class model (§499) works well - revisit only if device use shows the lexical evidence
  is not enough, e.g. ambiguous connectors.

- **D-478 [UI-Übersetzungen (32 Sprachen)] - RESOLVED (§501-§503, 2026-09-20; the recommendation below on (1) was overruled by the user):**
  **UI-string localisation was still written as "DE/EN/EL" although ~31 languages exist.** Source of the habit: spec N-01 ("localised into English and Greek in
  addition to German") and every §-entry since (`values`/`values-de`/`values-el`, ~334 strings each) - it
  predates D-280's language packs and was never revisited. Two questions: (1) should the UI be translated into
  the other ~28 languages, and (2) should those strings live in the language packs. Recommendation: (1) only
  via community translation, not by the maintainer/assistant writing unreviewed machine translations for ~28
  languages - the same native-review problem as the D-280 language-pack backlog item, but on user-facing
  chrome; Android already falls back to English per missing string. (2) No: the UI language follows the
  *system* locale, and the language-pack download screen is itself UI, so packs cannot carry the strings
  needed to fetch them; XML `@string` references in preference screens/layouts are also resolved by the
  framework from APK resources, so pack-hosted strings would need a custom resource layer behind every
  `getString`/XML reference. Shipping `values-xx` in the APK (Weblate-style, as F-Droid apps usually do) is
  the workable route. Cleanup to do on go: rewrite N-01 to state the real policy (English default; German and
  Greek maintained by the maintainer; any other locale community-contributed as `values-xx`, never a
  language-pack concern) and replace the implicit "always write all three" habit with that explicit, narrower
  rule. **Outcome:** (2) stood - UI strings stay in the APK, never in the packs. (1) went the other way: the
  user judged AI-written drafts good enough and a grown community the right review mechanism, so every
  language the app supports now gets a `values-xx` translation (drafts by Claude, no review by his wife or
  anyone else asked for), N-01 was rewritten accordingly, the standing rule lives under "Notes / gotchas"
  and in the assistant's memory, and `UiLocaleConsistencyTest` enforces it (§502/§503). Follow-up still open:
  the F-Droid store listing (`fastlane/metadata/android/<locale>/`) only exists for en-US/de-DE/el-GR - to be
  translated from the same drafts in its own round.

- **Three long-standing gaps named only in narrative history entries, never previously tracked here -**
  **ALL THREE NOW RESOLVED (same session, 2026-09-06).** Recorded here specifically so this section (whose
  whole purpose is "a future session does not have to rediscover them") does not itself become the thing
  that causes rediscovery:
  1. **Turkish's dotted/dotless İ/I capitalisation** ("a real, still-open design question for
     `CapitalisationEngine`", named at the end of D-449) - resolved by D-449-followup's `CasingRules` seam
     + `TurkishCasingRules`. See §438 (v1.1.77).
  2. **`language_profiles.tsv` (A-03 trigram detection) never built for any of the 17 D-450-round**
     **languages** ("an accepted, named gap" repeated in every one of their own §422-§437 entries) -
     resolved: `dictionaries/build_language_profiles.py` (a real, committed builder this time, not a
     throwaway script) built profiles for all 17 from their own real `dict.tsv` corpora. See §439 (v1.1.78).
  3. **Serbian's missing Cyrillic keyboard layout** ("the one explicitly deferred exception" from the
     18-language D-450 round) - resolved: `keyboard/SerbianLayout.kt`, researched against the real Microsoft
     `KBDYCC` standard, plus the first real Serbian language pack. See §440 (v1.2.0).

- **Cyrillic-vs-Cyrillic auto-detection - RESOLVED (§446, v1.2.6).** Originally added §441 (v1.2.1) as a
  deliberate, named gap; prerequisite (1) tracked as partially satisfied through §442-§445 (v1.2.2-v1.2.5).
  Closed for real once the user explicitly asked for it with Serbian's own profile built specifically to
  unblock it (the one remaining missing piece). See §446's own "Current State" entry for the full
  implementation; recorded here only so this section's own history of the gap ends with its resolution,
  not with a since-superseded "still not started."

- **`seedBundledBlacklist`'s cross-language-confusables set (A-04, `due`/`sue`/`ddr`/`aks`) - CLOSED BY**
  **DESIGN (2026-09-04, no code change - user's own explicit call).** Found while auditing every place that
  does *not* route through the active-language pipeline (history §210's own D-287 fix) - deliberately scoped
  to German today (that is the only curated list that exists), not a bug in the D-287 sense. Previously
  framed as "revisit once a second language's own confusables are curated," implying this same German set
  would eventually generalise across languages - the user corrected that framing directly: it must stay
  German-only permanently, and any other language's confusables are that language's own separate curation
  effort, not an extension of this one. Re-verified directly in code before closing, not assumed:
  `seedBundledBlacklist()` is only ever called with `newStores[Language.GERMAN]`
  ([AdaptKeyService.kt:946](app/src/main/kotlin/de/froehlichmedia/adaptkey/AdaptKeyService.kt:946)), reading
  `LanguageRulesRegistry.rulesFor(Language.GERMAN).bundledConfusablesBlacklist()`; every other language
  resolves to `NoOpLanguageRules`, whose `bundledConfusablesBlacklist()` returns `emptySet()`
  ([LanguageRules.kt:114](app/src/main/kotlin/de/froehlichmedia/adaptkey/language/LanguageRules.kt:114)) - no
  cross-language leak exists structurally, since the call site is hardcoded to German and carries no
  `Language` parameter at all. The Language Contribution Guide's own §5 item 7 (confusables/keyboard-adjacency
  risk scan) already describes the right shape for a future language's own independent scan - not touched by
  this closure, since it was never about extending the German list either. Nothing left to track here.

- **D-402/D-306-followup/D-345/D-330-followup/D-367 [Wörterbuch-Cleanup-Paket] - ALL COMPLETE (§301 v1.0.54 + §302 v1.0.55 + §303**
  **v1.0.56 + §304 v1.0.57); the entire originally-agreed combined bundle is now closed.** Originally agreed
  to bundle D-402/D-306-followup/D-345/D-330-followup/D-367/D-368 into one combined cleanup round since they
  all touch the same `dict_de.tsv` rebuild/version-bump/pack-republish cycle - D-368 (homograph tagging) was
  finished separately across its own eight rounds (see its own bullet below). §301 handled the noise-removal
  side ("Mülltrennung", fully automatic per explicit user request): `Mur`/`BDI`/`Dee` and the four genuine
  corpus-tokeniser split-artefacts removed outright, plus 344 more via a systematic probe (see §301/history).
  §302 handled the rest of D-402's missing-word list plus D-367's `natürlich`-family frequency fix (see
  §302/history). §303 closed three more items: `"Stk."` recognition (a **code** fix -
  `Abbreviations.kt`'s `GERMAN` set, not `dict.tsv` - plus the bare word `"Stk"` was separately missing from
  the dictionary too, added alongside); confirmed `Robotische`/`Scheiße`/`Traditionell`/`Beugungen`'s bad
  splits are now structurally impossible as a side effect of §301's noise removal (no action needed); and
  `"Wegerecht"`->`"we"`+`"gerecht"` fixed directly by adding `"Wegerecht"` itself rather than chasing the
  original report's stale "`we` only exists via the English dictionary" explanation (no English pack ships
  in this project at all - `"We"` 203 sits directly in the German dict with unclear-but-not-confirmed-noise
  status, left alone). §304 finished D-330-followup itself: computed every real keyboard-adjacent
  single-substitution collision across all six possessive determiners' full declension paradigms (36 forms)
  using the app's own real `KeyboardProximity.kt` grid and `CorrectionConfidence`'s live formula - found only
  one genuine risk (bare `dein` vs `sein`, the originally-flagged case), fixed it, confirmed nothing else in
  the family needs touching. D-306-followup and D-345's own probes are superseded by §301's broader one - not
  provably exhaustive for every noise pattern, but the best done so far; treat any future noise report the
  same way rather than assuming it's exhaustive.
  - **D-368 (case-neutral homograph tagging) - COMPLETE, eight rounds done** (§294-§300, v1.0.47-1.0.53):
    **210** words retagged `NOUN,VERB` total - the three originally-confirmed cases (`stelle`/`sage`/`weg`),
    26 further weak-verb-1st-person-singular-vs-noun candidates (singular and plural), the nominalised
    infinitive `lachen`/`Lachen` (added on the user's own redirection from a dead-end `lache`), and - rounds
    3-8 - **180 more found via a real, systematic scan of the whole dictionary** rather than a recalled list
    (see below). The systematic scan itself is now finished end to end (see below) - nothing further remains
    open for this specific homograph pattern.
    `dank` gained a `NOUN` tag alongside its existing `OTHER` (the reverse direction - the noun reading was
    untagged, not the verb one). Pack rebuilt/republished each round, confirmed zero code change needed.

    **Method, worth recording precisely since it changes how any future continuation should work**: every
    `NOUN`-tagged entry checked against a hypothesised weak-verb infinitive (`+"n"`/`+"en"`) - 87,985 entries
    checked, 10,013 mechanical hits, but the overwhelming majority were false positives explained by a noun's
    own regular dative-plural form (formally identical in spelling to a weak-verb infinitive - not
    mechanically distinguishable from spelling alone; a later attempt to build an automated "own-plural"
    filter for this was tried and **failed** - `Krieg`/`kriegen` is a confirmed-real verb collision, but
    `Krieg`'s own regular plural `Kriege` also exists, so the filter would have wrongly discarded it too - the
    two facts are independent and cannot be told apart from spelling alone without a real morphological
    analyser this project does not have). Reviewed in frequency bands, each against `CorrectionConfidence`'s
    own live `NOUN_REFERENCE_FREQUENCY` (2000.0) as the starting anchor - not the removed, historical
    `MIN_AUTOCORRECT_CANDIDATE_FREQUENCY`/300 this session had cited from memory early on and confirmed no
    longer exists in the code: ≥2000 (204 candidates, 30 confirmed, ~15% hit rate), 500-1999 (717 candidates,
    16 confirmed, ~2.2%), 300-499 (524 candidates, 10 confirmed, ~1.9%), 200-299 (501 candidates, 11
    confirmed, ~2.2%), 50-199 (2,803 candidates, 39 confirmed, ~1.4%), 20-49 (2,743 candidates, 38 confirmed,
    ~1.4%), 10-19 (2,017 candidates, 23 confirmed, ~1.1%), 5-9 (504 candidates, 13 confirmed, ~2.6%) - and
    nothing at all below frequency 5. The hit rate fell sharply once below the ≥2000 tier but held **flat**
    (roughly 1.1-2.6%) across every band all the way down to the bottom, confirming - now conclusively, not
    just hypothesised - that the own-plural artefact is a grammar property, not a frequency one. **The
    mechanical scan is complete**: every band down to where it stops finding candidates at all has been
    reviewed. The candidate lists themselves are not persisted anywhere in the repo (regenerated ad hoc each
    round, discarded after use); if the dictionary content changes materially in the future, re-running the
    same scan from scratch would be the way to check for new candidates, not resuming from a saved list.

    **The nominalised-infinitive follow-up - RESOLVED, mostly before anyone got round to it (§478).** The
    user's own deferred ask ("später können wir dann die anderen Beugungsformen davon und von anderen
    Wörtern hinzufügen") named `lachen`/`Lachen` as the single worked example, with `essen`/`Essen`,
    `leben`/`Leben` and others left open. Checked directly rather than assumed: `Lachen`, `Essen`, `Leben`
    and `Denken` all already carry `NOUN,VERB` today. §478 then closed the general case the ask was really
    about - every remaining pure-noun row colliding with an attested verb form was found and retagged, and
    the candidate scan now runs out at 0. Nothing specific to nominalised infinitives is left.

    Still not an exhaustive sweep of the whole ~210k-row combined dictionary for every possible homograph
    *type* (only the weak-verb-infinitive-vs-noun pattern has been systematically scanned at all) - that
    remains its own, much larger future project (same "needs better tooling" shape as D-306-followup).

  - **German `VERB` tagging - REWRITTEN 2026-09-08 (§478/D-461); the previous text here was materially**
    **wrong and had been since §322.** It claimed the dictionary "carried zero `VERB` tags anywhere" and
    that `gehen`/`kommen`/`haben`/`können`/`machen`/`sprechen` were tagged `OTHER`. That described the state
    *before* the §306-§315 verb-retagging sweep and §322's Wortfamilien project, and was never revisited
    afterwards; a reader acting on it would have drawn the wrong conclusion about the whole dictionary.
    Measured directly (2026-09-08, after §478): **10,712 VERB-bearing rows, 1,372 of them `NOUN,VERB`**, and
    every one of those six verbs is `VERB`-tagged. Never quote this paragraph's numbers from memory either -
    re-derive them with `awk -F'\t' '$3 ~ /(^|,)VERB(,|$)/' dictionaries/de/dict.tsv | wc -l`.

    What *is* still true, and is the useful part to carry forward: **no code path anywhere reads `VERB` to
    make a decision.** Every consumer asks only `contains(NOUN)` / `contains(PROPER_NOUN)` / "are all tags
    noun-ish" - `CapitalisationEngine` (§6), A-05's own not-both-nouns split gate, and
    `CorrectionConfidence`'s `isNounLike`. So `NOUN,VERB` and `NOUN,OTHER` are behaviourally identical
    today; D-368's retags were never "tagging verbs", they were flipping `isPureNoun` to false. A future
    feature that genuinely wants to read `VERB` should first check coverage rather than assume it: of
    14,373 single-word infinitives in `wiktionary_verben.tsv` only 2,250 have their infinitive in
    `dict.tsv` at all, and 114,162 conjugated forms are absent entirely - see the separate B1/B2 bullet
    below for the measured cost of closing that.

  D-402's own original convention (list every candidate for explicit user confirmation before touching the
  file) was the default until §301, where the user explicitly asked for the noise-removal pass specifically
  to run fully automatically instead, with a summary only at the end - not a standing change to the
  convention, just this one round's explicit instruction. Default back to per-candidate confirmation for any
  future round unless told otherwise again.

- **D-306's [Wörterbuch-Tagging-Fix] dictionary cleanup only removed *untagged* entries (missing part-of-speech) - RESOLVED for**
  **German by §301's broader sweep (v1.0.54).** D-306 itself did not attempt a broader sweep of entries that
  carry a valid tag but are still dubious (foreign proper nouns, obscure fragments) the way "til" itself was
  before its manual fix - a narrow probe at the time (short, low-frequency, `OTHER`-tagged German entries)
  turned up ~490 further candidates, never individually reviewed. §301 regenerated that same style of probe
  (1,061 candidates, same short/low-frequency/pure-`OTHER` shape) and reviewed every one individually,
  removing 348 confirmed noise entries including `"fir"` (12, `NOUN,OTHER`) itself, which was confirmed back
  in 2026-07-28 (history §242) to block `"fir"` -> `"dir"` autocorrect the same way `"til"` once did. Not
  claimed to be a provably exhaustive sweep of the whole ~210k-row combined dictionary for every possible
  noise pattern - only English's original D-306 pass and German's §301 probe have been done; if this class of
  false-positive split is reported again (for German or any other bundled language), treat it the same way
  rather than assuming §301 caught everything.

- **D-441 [Französisch-Pack] - RESOLVED (§413 + §415, v1.1.54): D-314's AZERTY geometry now has a real `dictionaries/fr/`**
  **pack behind it - the full one-shot pipeline from the Language Contribution Guide's own §8, run end to**
  **end on explicit user request to see how well it works, fully autonomously.** §413's first pass (12,000
  words from a small OpenSubtitles-derived list) was explicitly rejected by the user as too thin and not
  a real run of the guide's own pipeline - §415 redid it properly against a real French Wikipedia dump
  (80,000 articles, 136.8M real tokens, capped for this machine's real memory headroom - see §415 for the
  two real bugs, a memory leak and a performance bug, found and fixed along the way) merged with real POS
  data from kaikki.org's French Wiktionary extract (402,395 entries). See §413/§415 in Current State for
  the complete build method, real numbers, and every deliberate scope cut. Final: `dict.tsv` (208,204
  words, real corpus frequencies + real POS, not heuristic-guessed), `bigram.tsv` (984,792 rows, the same
  real dump corpus), `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` (French's own, not a German reuse),
  `FrenchRules` (`LanguageRulesRegistry`), one `LanguagePackCatalog` entry. **A genuinely new, structural
  finding surfaced along the way, not specific to French**: §6 rules 3/4 (automatic noun capitalisation)
  are not gated by `Language` anywhere in `CapitalisationEngine` - see the D-441 addendum to spec §6.
  D-442 (§414) made `KeyboardProximity` layout-aware, unblocking a real AZERTY confusables scan (994
  candidates found) - left un-curated (`bundledConfusablesBlacklist()` stays empty for French) since
  several are genuine French abbreviations this round's own non-native judgement could not confidently
  separate from noise; see `FrenchRules`'s own KDoc. **Not yet done, flagged honestly per the guide's own
  step 11**: no native French speaker has sanity-checked the output yet - real corpus scale now, but still
  a "pretty good" pipeline pack, not native-reviewed quality, and should not be treated as ready to
  publish without that review. **D-444 (§417, v1.1.56): the POS-tagging source above (kaikki.org's French**
  **Wiktionary extract, 402,395 entries) turned out to be the wrong, thinner one** - the *English*
  Wiktionary's own coverage of French, not French Wiktionnaire's own native edition (714.6MB vs. 56.5MB, a
  12x gap) - found when directly asked "why is the French one so small?". Rebuilt from the correct source
  with real Wortfamilien lemma-linking added (previously entirely absent) - see §417/`AdaptKey-History.md`'s
  own D-444 entry for the full account, including two more real bugs found and fixed along the way. `dict.tsv`
  208,204 -> 373,700 rows. Still not native-speaker reviewed - this fix is a real quality improvement, not a
  substitute for step 11.

- **D-443 [Spanisch-Pack] - RESOLVED (§416, v1.1.55): first Spanish `dictionaries/es/` pack, built fully autonomously and**
  **directly to the real-corpus/real-lexicon method D-441-followup ended up on - no intermediate/heuristic**
  **pass this time, per explicit user instruction.** Spanish needed neither a new keyboard geometry (already
  QWERTY) nor a new trigram profile (already in `language_profiles.tsv` since D-280), so this round is
  dictionary/hints/diacritics/abbreviations/rules content only, same shape as D-441's own second half. See
  §416 in Current State for the complete build method, real numbers, and every deliberate scope cut. Final:
  `dict.tsv` (233,636 words, real Wikipedia-dump frequencies + real kaikki.org Wiktionary POS),
  `bigram.tsv` (732,856 rows, same real dump corpus), `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv`
  (Spanish's own, not reused from German/French), `SpanishRules` (`LanguageRulesRegistry`), one
  `LanguagePackCatalog` entry. D-441's own structural finding (§6 rules 3/4 not `Language`-gated) was
  actively re-checked against Spanish's own real name/common-noun collisions (`sol`/`paz`/`victoria`/`luz`
  and more, per explicit user instruction to search for this pattern specifically rather than only trust the
  mechanical rule) and confirmed working correctly. `dictionaries/confusables_scan.py` ran directly (Spanish
  already had `KeyboardProximityQwerty`, no D-442-style prerequisite needed) - 625 candidates found, reviewed
  by hand, left un-curated (`bundledConfusablesBlacklist()` stays empty) for the same "cannot confidently
  separate a genuine short Spanish word/abbreviation from corpus noise without native fluency" reason
  French's own AZERTY scan gave; see `SpanishRules`'s own KDoc. **Not yet done, flagged honestly per the
  guide's own step 11**: no native Spanish speaker has sanity-checked the output yet - real corpus scale and
  a real lexicon from the very first pass this time (unlike French's own two-round history), but still a
  "pretty good" pipeline pack, not native-reviewed quality, and should not be treated as ready to publish
  without that review. **D-444 (§417, v1.1.56): the POS-tagging source above (kaikki.org's Spanish**
  **Wiktionary extract, 809,603 entries) turned out to be the wrong one too** - `kaikki.org/dictionary/
  Spanish/` (91MB) is the English Wiktionary's own coverage of Spanish, not `kaikki.org/dictionary/
  downloads/es/es-extract.jsonl.gz` (99.3MB), Spanish Wiktionary's own native edition - a smaller gap than
  French's own 12x one, but the same wrong file regardless, found the same session French's was. Rebuilt
  from the correct source with real Wortfamilien lemma-linking added (previously entirely absent, contrary
  to this bullet's own original "likely already covered incidentally" guess above - checked directly this
  time, it was not) - see §417/`AdaptKey-History.md`'s own D-444 entry for the full account, including two
  more real bugs found and fixed along the way (one shared with French's own round, one French-specific).
  `dict.tsv` 233,636 -> 419,571 rows. Still not native-speaker reviewed - this fix is a real quality
  improvement, not a substitute for step 11.

- **`KeyboardProximity` hardcoded to QWERTZ - RESOLVED by D-442 (§414, v1.1.53).** Found while building**
  **French's D-441 language pack; fixed properly and generally the same session, on explicit user**
  **instruction, not merely patched for AZERTY alone.** Now a real interface
  (`KeyboardProximityQwertz`/`Qwerty`/`Azerty`/`Greek`, one object per `LayoutKind`) with a
  `KeyboardProximityRegistry` resolving the right one per active layout, threaded through
  `DictionarySuggestionProvider` the same way `LanguageRules`/`DiacriticFolding` already are. Every
  neighbour-typo correction signal (D-28/D-38/S-09) now genuinely scores against the layout actually being
  typed on. See §414 for the full mechanism.

- **D-442's [Konfusables-Scan Englisch] own English confusables-scan side-effects - BOTH RESOLVED (§457, v1.2.17).** The
  frequency-correction backlog (121 real auto-apply-risk pairs, fixed) and the `en/dict.tsv` noise audit (140
  bogus generator-artifact entries removed, 1 retagged) were both closed in one round - see §457 in Current
  State for the full method, the root-caused generator bug behind the noise, and the real numbers. The
  chip-offer-only tier (1176 pairs) was deliberately left as-is on explicit user agreement, once the real
  frequency-bump sizes needed to clear it fully turned out grossly disproportionate to these words' actual
  corpus rarity.

- **D-280/D-281 [Spracharchitektur] follow-up - RESOLVED, all four languages now have real, hosted packs.** `SPANISH` moved out
  via D-443 (§416); `PORTUGUESE` via D-445 (§418); `ITALIAN` via D-446 (§419); `DUTCH` via D-447 (§420) - see
  those rounds for the real packs now built and hosted, all eight `Language` enum entries other than
  `UNKNOWN` now covered. Separately, the Python script that originally built `language_profiles.tsv` (A-03's
  trigram classifier data) is not in this repository - reconstructing it is only needed if a future language
  falls outside the eight already covered there.

- **The ~30 installable-only language packs beyond German/English/Greek (the maintainer's own three) still**
  **need native-speaker review - OPEN, not started as a dedicated pass for most of them.** Every one of them
  was built by the same autonomous pipeline (real corpus frequencies + real Wiktionary POS/paradigms), which
  produces a genuinely "pretty good" pack, not a native-reviewed one - the Language Contribution Guide's own
  step 11 names this explicitly, and French (D-441) and Spanish (D-443) already carry it as their own
  individually-recorded caveat ("no native speaker has sanity-checked the output yet"), but the other ~28
  packs (the D-445/D-446/D-447 trio, the 17-language D-450 round, Serbian, and everything since) have never
  had this spelled out per-language at all - not because they are any more trustworthy, only because nobody
  has gone back to add the same note. Explicit user decision (2026-09-17): F-Droid store-listing screenshots
  for these languages are **not** a separate backlog item any more - generating one would need the phone's
  own system language changed to match, which would make the device unusable in the meantime for a task with
  no real deadline, and a screenshot is naturally one small deliverable of a proper native review anyway, not
  something worth chasing on its own ahead of it. This single bullet is the umbrella for "a fluent speaker of
  language X should look at `dictionaries/X/dict.tsv`, its confusables curation, and yes, eventually a real
  screenshot" - revisit per-language only once an actual reviewer is lined up, not proactively.

- **Tier-3 mini-LLM and first-run dictionary import: code-complete, real-device validation still outstanding.**
  Everything code-side (orchestration, the C-06 setting, §6 rule-6 hook, adaptive learning, tokenizer +
  parity, model-import UX, ONNX session/provider wiring) is built and unit-tested; what remains is validating
  and tuning the actual inference runtime on a real ARM device (latency/battery), adding instrumented tests
  for it, and verifying/tuning first-run dictionary import time on a real device. Model already sits at
  `D:\workspace-ai\models\SmolLM2-360M-Instruct\`, imported via Settings -> Info/Großschreibung -> "Mini-LLM-
  Modell". Possible optimisation once latency is measured: ABI splits/app bundle so each device only pulls its
  own native lib (~18 MB arm64).

- **D-330-followup [deine-Registerkorrektur] - RESOLVED by §304 (v1.0.57).** D-330 itself fixed `deine`/`deiner`/`deinen`/`deinem`/
  `deines` against their `seinX` counterparts; the bare, uninflected `dein` was found showing the identical
  register-skew ratio too late to fold into that round, and was left open pending a full audit. §304 did that
  audit properly: not just `dein`/`sein`, but every declined form of all six German possessive determiners
  (36 forms total) checked against every other via the app's own real keyboard-adjacency grid and its current
  (D-353, log-scaled - the flat "100x `KNOWN_WORD_OVERRIDE_RATIO` bar" this bullet used to describe is stale)
  confidence formula. Result: `dein` (139 -> 550) was indeed the only real risk in the current data; every
  other pairing, including the already-fixed suffixed `dein`-forms, sits safely below every
  `AutocorrectAggressiveness` threshold. See §304/history for the full method and numbers.

- **The 2026-07-xx vacation-usage batch (§276, history) - split into individually-addressable items below**
  **(2026-08-31), per explicit request: "das sind ja sehr viele Punkte, die nicht als ein Paragraph geführt**
  **werden können."** §276 itself (see "Current State" below) stays exactly as written - the historical
  record of *when and how* the batch was captured - this split only concerns the *actionable backlog* index.
  Full original wording/reasoning for every item lives in `AdaptKey-History.md` §276; each bullet below is a
  condensed, individually-tracked pointer, not a replacement transcription. D-368/D-402/D-367/D-345/D-330-
  followup already had their own bullets before this split (see above) and are not repeated here.

  - **D-352 - RESOLVED (§280 v1.0.37, §285 v1.0.41).** Auto-split needed its own setting (auto/chip-only/
    off) since A-05 "funktioniert zu oft falsch und zu oft nicht" - shipped as `AutoSplitMode` (C-21).
  - **D-353 - RESOLVED (§281 v1.0.38, §284 v1.0.40, part of §280 v1.0.37).** Autocorrect fired without
    genuine unambiguity - replaced with `CorrectionConfidence`'s unified, graduated score plus the
    three-level `AutocorrectAggressiveness` setting.
  - **D-354 - RESOLVED (§281 v1.0.38).** Meaning-changing silent autocorrections (`"aberkennen"` ->
    `"anerkennen"`) folded into the same confidence metric as a prefix-changing-edit signal, not a separate
    boolean gate.
  - **D-355 - RESOLVED (2026-09-01, no code change - user confirmation).** User confirmed this is long since
    fixed ("längst erledigt"). No dedicated fix identified as the cause (most likely folded into D-405's own
    rule-2 rework, which removed commit-time re-derivation from sentence position entirely) - not
    root-caused further since there is nothing left to fix.
  - **D-356 - RESOLVED, device-confirmed (§456, v1.2.16).** A typed umlaut should not be carelessly reverted by autocorrect -
    finally got a concrete, real example: typing `"gedrücjz"` (a genuine `ü`) autocorrected to `"gedruckt"`
    instead of `"gedrückt"`, purely because both tied on the existing folded edit cost and the more frequent
    word then won on raw frequency alone, discarding the fact that a real `ü` (not a lazy `u`) was actually
    typed. Fixed with a literal-spelling tie-break, consulted only between candidates that already share the
    same folded cost - see §456 in Current State and the design discussion above (a deeper, cost-model-level
    "keyboard reachability" idea was also discussed and deliberately deferred - see Reserve Ideas).
  - **D-357 - REOPENED then RESOLVED for real, device-confirmed (§449, v1.2.9).** The 2026-09-01 "no longer
    reproducible" closure did not hold - the user captured a real device log reproducing it in Google Keep
    and asked for it to be re-investigated. See §449 in Current State for the real root cause (traced from
    that log, not guessed) and the fix. Confirmed working against the exact repro parcours derived from that
    log ("hat funktioniert").
  - **D-358 - RESOLVED (§289 v1.0.44).** Double-tap-Backspace revert was broken right after punctuation -
    fixed alongside D-359.
  - **D-359 - RESOLVED (§289 v1.0.44).** A word reverted via double-tap Backspace was immediately
    re-autocorrected on the very next Space - a revert now gets exactly one unimpeded retry (learns nothing
    itself, distinct from D-403's own broader "silently-corrected word must eventually become learnable"
    ask, see below).
  - **D-360 - WON'T FIX (2026-09-04, no code change - discussed and declined).** Real repro confirmed first,
    not assumed: needs D-348's own double-tap-Backspace-undo setting enabled - type "Das ist ein Teyt",
    autocorrects to "Text" on Enter, a single Backspace afterward correctly does nothing at all (D-348's own
    "first Backspace at the armed tail is a no-op" design, working exactly as documented) rather than the
    single-Backspace revert D-360 originally asked for right at a line-break boundary specifically. Discussed
    directly: the user's own reassessment is that no exception is actually warranted here - D-348's double-tap
    requirement should simply apply uniformly, line-break boundary or not, with no special-cased carve-out.
    The user's own account: this concern likely predates D-416 (the eager-to-deferred auto-space redesign,
    see above) and has been implicitly resolved as a side effect of that broader simplification anyway.
    Declined rather than implemented.
  - **D-361 - RESOLVED and device-confirmed (§391-§399, v1.1.30-v1.1.38); the retroactive-reinterpretation**
    **half deliberately shelved, not implemented.** Fast Backspace typing was letting neighbour keys (including
    Enter) react instead of Backspace. Design discussed first (touches key hit-testing): two ideas were on the
    table - (A) temporarily growing Backspace's own touch zone while typing fast, (B) retroactively
    reinterpreting a wrong neighbour-tap as Backspace after the fact. User's own call: pursue A only for now -
    B is riskier than when originally floated, since D-393 (same round) made a wrongly-landed Enter tap
    genuinely submit real actions (search, send, login) in more fields, which cannot be undone after the fact.
    A itself took six real-device-log-driven rounds to actually nail down (§391 shipped it; §392 was an
    unrelated settings-screen detour; §393-§396 built out the settings-icon side quest; §397 fixed the
    vertical/Enter direction (a missing D-55 extra-spacing allowance); §398 added temporary diagnostics once
    re-reading the geometry alone stopped finding the cause; §399 found and fixed the real remaining gap - a
    raw tap landing in the inter-row gap itself matched no key's rect at all and fell through to the personal
    offset model instead of the sticky check) - 2026-09-04: device-confirmed working end to end.
    Revisit B only if A alone turns out insufficient. See spec's L-04 addendum and Current State for A's
    mechanism.
  - **D-362 - RESOLVED (§338, v1.0.90).** The loading-indicator chip (D-346) is now bold, 20sp (vs. the
    ordinary 16sp), a dedicated amber (`#F57C00`, its own colour, not reused from another chip's meaning),
    and ticks through `.`/`..`/`...` every 400 ms instead of sitting static.
  - **D-363 - WON'T FIX (2026-08-31, no code change - discussed and declined).** Colon/semicolon arming the
    same A-12 punctuation-auto-space `.`/`!`/`?`/`,` already do, with a time-of-day exception (a digit
    immediately before the colon, e.g. `"14:30"`, must suppress it). Discussed directly: unconditionally
    arming `:`/`;` collides with text emoticons (`:)`, `;)`, `:-)`, `:D`, ...) far more often than the
    time-of-day case the user originally named - the auto-space would land as `": )"`/`"; )"`. A generalised
    "only arm when a letter immediately precedes the mark" gate was worked out (subsumes the digit exception
    and protects the common "emoticon after a space or at message start" case, though not one glued directly
    onto a word with no space, e.g. `"Danke;)"`) but the user decided the remaining collision risk/complexity
    is not worth it for this feature - declined rather than implemented.
  - **D-364 - RESOLVED (§339, v1.0.91).** Root cause confirmed by reading the actual code (first hypothesis,
    tier-1 vs. tier-3 casing, was ruled out - the user has no tier-3 model installed): `SuggestionController.
    displayed()`'s de-dup compared the pre-capitalised pending-replacement word ("Text") against `stableOrder`'s
    raw-canonical words ("text") case-sensitively, so the same underlying correction slipped through as two
    chips. Fixed with a case-insensitive comparison at that one point.
  - **D-365 - RESOLVED (§340, v1.0.92).** Answered with real numbers (bundled `dictionaries/de/bigram.tsv`:
    25-113,526, median 48, p90 ~193, p95 ~340) and fixed the same way D-411 fixed the identical problem for
    learned words: new `LearnedBigramBoost` (log-scaled, no recency - deferred, no timestamp column exists
    yet), applied to the learned share only via a new `rankingBigramFrequency()`, never to the raw
    `bigramFrequency()` A-06's own merge gate still reads directly.
  - **D-366 - RESOLVED (§340, v1.0.92).** Premise only partially held up: the plain bigram signal already
    reached prefix-completion ranking via `score()`, contrary to the original bullet - what was actually
    missing was the *trigram* signal, wired only into S-07's own blank-slate prediction. `score()` now also
    consults the personal trigram table when `previousPreviousWord` is known, via the same Stupid Backoff
    blend `nextWordSuggestions()` already used. Scoped to `DictionarySuggestionProvider` only, per explicit
    instruction - `TokenRepair`'s own separate A-05 split-scoring function left untouched.
  - **D-369 - RESOLVED (§374, v1.1.13).** Accepting a suggestion chip no longer inserts a space when
    sentence/clause punctuation or a hyphen already sits directly after the composing token.
  - **D-370 - RESOLVED for the actually-wanted core (§359, v1.0.111); the "more ambitious" half explicitly**
    **dropped by the user (2026-09-01), not implemented.** Only the basic ask ("an auto-space after a closing
    double-quote should be removable") was ever real to the user - the wrongly-placed-space bug itself, now
    fixed by making the deferred A-12 space glue past a closing quote instead of materialising before it (no
    open/close tracking needed, see spec A-12). The wider ask (eating an explicit space directly before *any*
    closing quote, requiring real open/close-quote disambiguation via a lookback/parity search) was raised only
    as an opportunistic "while we're at it" and confirmed by the user as "eher theoretischer Natur" once the
    real design cost was laid out - dropped entirely, not deferred.
  - **D-371 - RESOLVED (§351, v1.0.103).** A word ending in a digit is now only ever silently autocorrected
    at C-22's own Aggressive level - no dedicated setting, reuses the existing autocorrect-aggressiveness
    slider (see Current State for the mechanism).
  - **D-372 - RESOLVED (2026-09-01, no code change - already implemented).** Checked directly against
    [KeyboardProximity.kt](app/src/main/kotlin/de/froehlichmedia/adaptkey/suggestion/KeyboardProximity.kt)
    rather than assumed: `adjacent()` has computed full 8-directional (row/col both within 1) adjacency,
    diagonals included, since this class was introduced - its own class KDoc already states this ("adjacent
    when their keys touch horizontally, vertically or diagonally") and an existing test already covers a
    genuine diagonal pair (`a`/`w`). The named example itself (`g`/`b`) was also directly confirmed adjacent
    via a real Gradle test run, not just re-derived by hand - `KeyboardProximityTest` gained a permanent
    regression pair (`g`/`b`, `h`/`b`) to keep it that way. No version bump - no behaviour changed.
  - **D-373 - RESOLVED (§356, v1.0.108).** The §355 diagnostic log immediately found the real gap: the
    live-arm from §354 *was* correctly taking effect, but the debounced D-62 reclaim's own re-derivation
    clobbered it moments later, then a third `captureTokenContext()` call (right at the actual keystroke)
    silently re-armed it again - functionally correct by the time a letter committed, but visibly flickering
    the keyboard's own Shift indicator in between, reading as broken. Fixed with a one-shot guard flag,
    mirroring the existing `shiftArmedByDelete` pattern right next to it. See Current State for the mechanism.
  - **D-374 - RESOLVED by D-416 (§333).** The trailing auto-space is never physically written until a real
    next character resolves it, so there is structurally nothing left to strand or fail to clean up when a
    field is left (Google Keep or otherwise) - eliminated, not patched.
  - **D-375 - RESOLVED (2026-08-31, no dedicated fix identified).** User confirmed on real-device testing
    that `"sollendafur"` no longer gets silently auto-unfolded/split the way originally reported - no code
    change in this session targeted it specifically; likely a side effect of the intervening dictionary
    cleanup rounds (§301 and later) or a later A-05/umlaut-interaction refinement, not root-caused further
    since there is nothing left to fix.
  - **D-376 - RESOLVED (§366, v1.1.5).** New S-12 - a `"km/h"` completion chip offered both right after
    `"km"` and right after `"km/"`. See Current State for the mechanism.
  - **D-377 - RESOLVED (§367, v1.1.6).** New A-13 - evidence-gated missed-Backspace recovery, chip-only per
    the user's own explicit call (a generic dictionary-widen alternative was discussed and rejected on
    false-positive-risk grounds first). See Current State for the mechanism.
  - **D-378 - RESOLVED (§357, v1.0.109).** Same root-cause shape as D-373-followup (v2): the debounced D-62
    reclaim's own `armShiftForNextWord` call, ~100ms after the opener commits, was never taught about D-378 at
    all and clobbered it. Fixed with the same one-shot-flag pattern (`shiftPreservedAfterOpener`). See Current
    State for the mechanism.
  - **D-379 - RESOLVED (§330, v1.0.82).** `"bzgl."` added to `Abbreviations.GERMAN` alongside the
    already-present `abzgl.`/`zzgl.` family.
  - **D-380 - RESOLVED and device-confirmed (§403, v1.1.42).** A long-press smear leaving the key's own
    bounds (e.g. into the inter-key/inter-row gap) unconditionally cancelled the pending popup even when the
    smear was nowhere near swipe-sized - the user's own precise repro: within the key it works reliably,
    off the key it silently does nothing. Fixed in `AdaptKeyboardView`'s own ACTION_MOVE handling - see §403.
  - **D-381 - RESOLVED, device-confirmed (2026-08-31, no code change).** The fresh look this bullet asked
    for happened: user confirmed on-device that D-404 §323/§324's Learned Words editor (category
    multi-select, LLM-determined with a tier-3 model installed) fully satisfies the original ask.
  - **D-382 - RESOLVED (§330, v1.0.82).** `KeyboardLayout.numberKey('2')` (shared by both QWERTZ and QWERTY,
    L-01) now offers an apostrophe and subscript `₂` as a third and fourth long-press alternative, alongside
    the existing shifted-symbol/superscript pair. Every other digit unaffected.
  - **D-383 - RESOLVED (§389, v1.1.28).** In Google Keep's list mode, placing the caret before a word and
    pressing Enter deleted that word - root-caused from a real device log to `splitComposingAtCaretAndCommit()`'s
    delete-then-reinsert sequence losing the still-provisional re-inserted half when Keep tears down its own
    `InputConnection` in reaction to the delimiter. See spec §1's guiding principle (new point 4) and Current
    State for the mechanism.
  - **D-384 - WON'T FIX (2026-09-01, no code change - discussed and declined).** Typing a minus preceded by a
    space should also get its own trailing A-12-style auto-space, but only when a space already precedes the
    minus. Analysed in detail: technically a small, low-risk-looking addition (one more pattern in
    `pendingSentenceMark()`, D-370's own helper - B-01/B-03's compound-hyphen chain is already structurally
    unreachable for a space-preceded dash, since `composing` is only ever non-empty for a genuine mid-word
    hyphen). But the analysis itself surfaced a real interaction with D-370's own closing-quote glue (a `"`
    typed right after a space-dash is far more often *opening* a new quoted aside than closing one - the
    opposite bias from the `.`/`!`/`?`/`,` case D-370 was built for - so the two features would need to be
    explicitly kept apart, not simply share the same code path). Weighed directly against the benefit - saving
    exactly one already-deliberately-typed keystroke (the second space in "word - word") - and declined: A-12/
    composing-state is this project's own most fragile area (spec §1's guiding principle; D-373/D-378/D-421 all
    needed multiple real-device-log rounds to fully nail down), not worth the added surface area for a
    convenience this small. User's own call, not implemented.
  - **D-385 - RESOLVED (2026-08-31 decision + §458/v1.2.18 implementation).** "German should go back to being
    a bundled language, not an installable pack" - discussed for/against directly with the user; decided
    **against** bundling (would permanently privilege the maintainer's own language for every future
    non-German install, and the current architecture has no "installed but deactivated" state at all - not
    even English can be turned off, so bundling German today would not even satisfy the user's own "must be
    at least deactivatable" requirement without first building that capability separately). Instead: a
    locale-aware first-run prompt was agreed as the better-targeted fix - **the follow-up (D-385-followup,
    §458) generalised this to every installable pack, not German alone**, per the user's own explicit
    instruction when finally picking this up. D-385's own "nothing may be lost" constraint is moot given the
    no-bundling outcome (no migration ever happens).
  - **D-386 - SUPERSEDED BY D-413 (2026-08-31, no version bump - a decision, not new code).** The
    `(1)`-suffixed-duplicate folder resolution (§327 v1.0.79) is gone again - see D-413 below: the
    `ACTION_OPEN_DOCUMENT_TREE` folder grant it depended on turned out to be refused outright for the
    Downloads folder itself on a real device. The post-import 60-second-old cleanup half of D-386 survives
    unchanged (now against a directly-picked file) - see spec §30.
  - **D-387 - RESOLVED (§401 architecture + §402 data mechanism, v1.1.40 + v1.1.41).** While discussing this
    item, found and fixed a genuine bug it was resting on first (D-435, §401): the umlaut/diacritic mechanism
    (D-144/D-204) was called unconditionally regardless of active language, not merely "missing" for other
    languages. §402 then built the actual per-language content mechanism D-387 asked for: an optional
    `diacritics.tsv` per language pack (base letter -> known variants, D-436), loaded exactly like `hints.tsv`/
    `abbreviations.tsv`, resolved into a new `DataDiacriticFolding` generalising `Umlaut` beyond German's own
    1:1 vowel map (including a base letter with several real variants, e.g. French's `e` -> `é è ê ë`) - see
    §402 for the full mechanism and the two follow-up design points (direction-only unfold; the L-05 host-key
    concept as the universal single-substitution rule) it closes out. No language beyond German has real
    `diacritics.tsv` content yet - that is now exactly the same, expected, individually-picked-up-later state
    every other optional per-language file (`hints.tsv`/`abbreviations.tsv`) is already in for every language
    but German/English, not a remaining gap specific to D-387 any more.
  - **D-388 - RESOLVED (§291 v1.0.45).** Learned Words/Blacklist editors needed sortable views - shipped as
    the `last_touched` column + Recent/A-Z sort picker + locale-aware `Collator` sorting.
  - **D-389 - RESOLVED (§344 v1.0.96 + §345 v1.0.97 + §347 v1.0.99 + §348 v1.0.100 + §349 v1.0.101).**
    Learned words now expire after a configurable period of disuse - see spec W-05/C-24. C-24's *displayed*
    labels are 1 month / 4 months / 1 year / **Never** (default, §345's own opt-in-not-opt-out fix; §347's
    own follow-up switched from abstract früh/mittel/spät labels to these concrete durations), but the
    *stored* value stays the abstract `early`/`medium`/`late`/`never` level (§349's own correction, reverting
    part of §347 - the stored value and its current duration meaning are deliberately decoupled, so a future
    retuning of what a level means takes effect immediately for anyone with it already saved, no migration
    needed). A once-a-day sweep across every installed language's own learned-word store, un-learning
    (`DictionaryStore.forget`) whatever has gone untouched (`last_touched`, D-388) past the configured window
    - except that (§348) a D-404 word family only ever expires as a whole, once every one of its own members
    has individually gone stale; a single frequently-used member holds the rest of the family alive
    indefinitely.
  - **D-419 - RESOLVED (§346 v1.0.98 + §349 v1.0.101).** Every plain `ListPreference` in the settings screen
    (C-06, C-24) shows its own currently selected entry directly in the main list, as a fully **bold**
    "Currently: X" line (§349's own follow-up) - previously only C-04 (D-302) and the
    `LabeledSeekBarPreference` sliders (C-21/C-22) showed their current value at all. See spec §20's own
    D-419 note.
  - **D-390 - WON'T FIX (2026-09-01, no code change - discussed and dropped).** Sentence-start
    auto-capitalisation tolerating multi-part abbreviations (`"p. a."`/`"i. d. R."`) with a retroactive
    correction would have needed a deliberate, narrow exception to D-405's own "never a commit-time
    correction" principle, plus editing already-committed (not composing) text - real risk, discussed
    directly. User's own call: with D-405/D-416 already in place, typing straight through in lower-case is
    simply not auto-corrected back any more either, so "p. a." has no effective problem left to fix - only
    slightly more effort to type deliberately, judged acceptable. Dropped rather than designed further.
  - **D-391 - RESOLVED (§454, v1.2.14).** A-06 generalised beyond its own narrow, tap-evidence-gated scope:
    at ordinary commit, every space-row connector letter of the *active layout* (D-397's `RowGeometry`, not
    a fixed character list) is tried between the previously-committed word and the current token, and the
    two genuinely fuse into one word (e.g. `"Ar eitstag"` -> `"Arbeitstag"`) rather than only the right-hand
    one being repaired. Gated by a new confidence measure and its own dedicated, off-by-default setting
    (C-25) - never C-21/C-22, a "chip" tier makes no sense here - with full A-07 undo and symmetric
    learning-reversal for whichever original fragment did not independently resolve as a real word. See §454
    in Current State and spec §44 for the full mechanism and design discussion.
  - **D-392 - RESOLVED (§353, v1.0.105).** Releasing Caps Lock now re-derives Shift fresh from the real
    caret position (D-313/D-406's own [armShiftForNextWord] mechanism) instead of unconditionally clearing
    it. See Current State for the mechanism.
  - **D-393 - RESOLVED (§390, v1.1.29).** In the Google Play Store's own search bar, Enter did not act as
    Submit - root-caused from a real device log to `handleEnter()`'s `MULTI_LINE` check firing before any
    action handling, since Play Store sets `MULTI_LINE` on its search field despite it being single-line. See
    spec's new G-07 and Current State for the mechanism.
  - **D-394 - RESOLVED, digit-mirror only (§330, v1.0.82).** The calculator page's digit block now reads
    `1 2 3` / `4 5 6` / `7 8 9` / `0` top to bottom (was calculator-style `7 8 9` / `4 5 6` / `1 2 3` / `0`) -
    the operator column and every other key untouched. The T9-letter-long-press half of this ask was
    explicitly declined by the user - dropped from scope entirely, not deferred.
  - **D-395 - WON'T FIX (2026-09-03, no code change - user's own root-cause correction).** Originally reported
    as the system gesture-navigation bar having become more sensitive near the space bar's lower edge. User
    since traced it to a personal, temporary cause instead: typing with the middle finger during an injury,
    which does not reach the gesture zone as cleanly as the index finger - confirmed gone entirely once back to
    typing normally. Not an app issue at all; nothing to build.
  - **D-396 - RESOLVED and device-confirmed (§405-§409, v1.1.44-v1.1.48).** Reread during implementation:
    "three levels" turned out to mean the OS's own Haptic-feedback intensity slider, not app-invented
    stronger/weaker signals - see §405-§409/spec §42 for the full mechanism (strength via touch-classified
    `vibrate()` calls at every API level, quantity via a new `HapticTier` gate keyed to that same slider) and
    its four device-feedback tuning rounds (`KEY_PRESS` moved to a real `EFFECT_TICK` click/detent effect;
    the L-05 popup-open cue removed as redundant, popup-accept given the one it was genuinely missing;
    `CORRECTION`'s amplitude lowered once it started firing for that same frequent accept-a-selection case).
    User's own closing word: "So ist der Effekt perfekt! Wir können den Punkt abschließen."
  - **D-397 - RESOLVED (§453, v1.2.13).** A new generic 0.3 vertical-drift cap now applies to any letter or
    digit key with a genuine row above/below it on the active layout (derived from the same shared
    `RowGeometry` model `KeyboardProximity` already uses for typo adjacency), wherever no tighter,
    hand-confirmed override already applies - see §453 in Current State for the full mechanism and the
    design discussion that led to it.
  - **D-440 - RESOLVED and device-confirmed (2026-09-04, §411 display fix v1.1.50 + §412 commit fix**
    **v1.1.51).** The §410 diagnostic log the user captured cleared `SqliteDictionaryStore.canonicalWordFor()`
    outright (it already resolved "grüße"/"fröhlich" correctly) - both real bugs were one step later, at the
    two independent points that re-derive a chip's casing from live context right before use: `showSuggestions
    ()` (display, §411) and `onSuggestionClicked()`'s `Kind.NORMAL` tap handler (commit, §412). Both relied on
    `context.explicitFirstUpper` reflecting what was actually typed - meaningless with `composing` empty (a
    next-word prediction's defining state), so a genuinely ambiguous noun fell through to its unconditional
    lower-case default both times, silently discarding the casing `canonicalWordFor()` had already resolved
    correctly. Both fixed identically: skip the re-derivation while `composing` is empty. Confirmed on the
    Pixel 9a: "Fröhlich" now suggests and inserts correctly capitalised; "Grüße" too, and - confirmed by the
    user's own correct read of the mechanism - never creates its own `TABLE_LEARNED` entry, since its bundled
    entry is already canonically capitalised, so there is nothing to learn (D-327's own established design,
    not a gap). "dank" itself needed no fix -
    genuinely ambiguous with no more-specific casing to prefer; extending the S-11-style dual-casing chip to
    next-word predictions is a separate, still-open design question.
  - **D-398 - RESOLVED (§330, v1.0.82).** The automatic language-switch threshold (D-130, formerly a
    hardcoded 5) is now C-23, a 0-8 slider under the Dictionary category's language section, default 5;
    0 disables the automatic switch entirely (manual G-01 swipe unaffected).
  - **D-399 - RESOLVED (§330, v1.0.82).** C-03's maximum-suggestions range widened from a 6 floor to 3.
  - **D-400 - RESOLVED (§331, v1.0.83).** Discussed and implemented: the keyboard layout is now pinned to
    the device's system language, independent of whichever language is active for dictionary/suggestion
    purposes - neither D-130's automatic switch nor an ordinary manual G-01 swipe between two Latin-script
    languages changes it any more ("niemand will plötzlich von QWERTZ auf QWERTY wechseln"). Two exceptions,
    both the user's own explicit refinements during discussion: switching into a non-Latin-script language
    (Greek) always uses its own layout (otherwise physically untypeable); and when the system language
    itself has no sensible Latin layout to offer (system language is Greek, or unrecognised) and the user
    explicitly switches to a genuine Latin language, the layout follows *that* language's own convention
    directly rather than a blind QWERTY default - "hier wird ohnehin klar umgeschaltet, dann kann man auch
    direkt das passende Layout nehmen." See spec's G-01 addendum and `LayoutRegistry.kindFor()`'s own KDoc
    for the full resolution order.
  - **D-401 - RESOLVED, implemented (§460, v1.2.20).** The four-stage space-bar cursor/selection mode from
    history §276's own verbatim capture - see spec G-08 and §460 in Current State for the full mechanism and
    the design decisions made along the way (Gboard-inspired calibration, DPAD-based line movement,
    composing state deliberately left untouched, its own opt-in Settings toggle, default off).
  - **D-403 - RESOLVED (§280 v1.0.37, §289 v1.0.44, §325 v1.0.78).** Uppercase acronyms were apparently never
    learnable and poorly supported generally - four distinct sub-reports, all now closed: (1) the
    `learnedCasingOf` ratio exemption (§280) protects an *already-learned* word from ever being overridden
    again; (2) "a silently-corrected word's revert must count as a learning signal, and the next commit must
    never re-fire the same wrong correction" (§289's D-359 work: one unimpeded retry); (3) the concrete
    `"kWp"`-never-learnable repro - an acronym silently corrected away *before* it could ever accumulate a
    W-02 pending count at all - is exactly what §325's `Acronym.isAcronym()` veto closes (reproduced and
    confirmed fixed against the real dictionary with `"etf"`/`"ETF"` before shipping); (4) "typing `"etf"`
    lower-case should surface the learned `"ETF"` pinned at the front, same as typing it upper-case" -
    already true via D-264's own casing-merge (`unigramsByPrefix`/`entryOf` prefer the learned entry's own
    casing, confirmed via the existing `"MSCI"`-vs-`"Msci"` regression test), reconfirmed directly with the
    user this round.

- **D-344 [Download-Ordner-Steuerung] (download directory control, spec §30) - RESOLVED, mechanism changed by D-413 (see below).** The
  SAF folder-grant approach from §327 (v1.0.79) was reverted; the app is back to a plain `ACTION_OPEN_
  DOCUMENT` single-file picker, the same family of fix D-344 originally chose between (HTTP header control
  and raw-repo-path remain declined for the reasons given in spec §30) - see spec §30 for the current
  mechanism and D-413 for why the folder-grant attempt did not survive real-device testing.

- **D-345 [Wörterbuch-Rausch-Scan] (dictionary noise scan, spec §31) - RESOLVED by §301 (v1.0.54); the "Bri" loose end struck**
  **(2026-08-31, user's own call, no further action).** The broader scan for Wikipedia-extraction-noise
  entries (fragments, obscure acronyms, markup tokens) that §345 called for is exactly what §301's probe did
  (see the D-402/D-306-followup/D-345 bullet above for the full method and results). `"Bri"` itself, the
  entry that originally prompted D-345, was checked directly against the current `dict.tsv` and was **not
  found** (case-insensitive) - either already removed in some earlier untracked change, or the original
  report used different casing/context that doesn't match a literal `"Bri"` row. Nothing left to track here.

- **D-404 [Gelernt-Flut: Drei-Tier-Plan] (inflected forms flooding the Learned Words list, and more broadly the bundled dictionaries too -**
  **e.g. "Kugel"/"Kugeln" both present, risking the plural's frequency silently outranking and replacing**
  **the singular) - evaluated and deliberately split into three tiers of very different size, not one task:**
  1. **Full generative morphology** - reduce the dictionary to only irregular forms, generate regular
     plurals/inflections algorithmically at runtime. A real NLP-engineering project of uncertain feasibility
     (the user's own stated doubt) - German noun pluralisation has several major classes plus umlaut
     mutation and gender-dependent variation, far messier than `RegularVerbInflection`/`AdjectiveInflection`'s
     own already-narrow "regular case only" scope (D-115/D-125/D-252, which only ever *protect*, never
     generate, and explicitly exclude strong/ablaut forms). Deliberately **not** folded into the D-402
     cleanup round above - needs its own dedicated design discussion later, comparable in weight to
     D-353/D-410. **That design discussion happened (2026-08-30): a full phased plan for generating -**
     **not merely linking - every verb's and noun's complete paradigm now lives in its own file,**
     [`AdaptKey-Plan-Wortfamilien.md`](AdaptKey-Plan-Wortfamilien.md) - deliberately deferred, not started,
     at the user's own explicit request to prioritise other work first. Confirmed there: no gender field
     exists anywhere in the schema today (`WordEntry`/`PartOfSpeech` checked directly), a real blocker for
     noun declension specifically; methodology is rule-based generation + curated exception tables +
     sampling, not the individual-review-of-every-candidate approach the two prerequisite sweeps below used
     (confirmed infeasible at this project's estimated 300,000+ candidate-form scale). Read that file before
     picking this up, don't re-derive the plan from scratch. **RESOLVED — see §322 in Current State: the
     "Wortfamilien" project generated and added the missing paradigms end to end; `AdaptKey-Plan-Wortfamilien.md`
     was deleted once superseded.** **Adjectives followed the same way — see §360: full declension x degree
     for every already-bundled adjective lemma, `AdaptKey-Plan-Adjektive.md` deleted once superseded. Tier 1
     is now complete for nouns, verbs, and adjectives alike.**
  2. **A lighter cross-reference/lemma-link approach - RESOLVED (§388, v1.1.27).** `shouldOverrideKnownWord`
     now vetoes the A-01 ratio override outright when the typed word and the candidate share a D-412 `lemma`
     family, before any ratio is computed - see spec A-01's own D-404 Tier 2 addendum and §388 below for the
     full mechanism and reasoning.
  3. **The minimum bar, scoped to the Learned Words list specifically**: link inflected forms of an
     already-learned word at learn time so they collapse in the editor's own display (D-388's sortable
     view), instead of flooding it with near-duplicate entries for what is conceptually one word. Pure code,
     touches no dictionary data at all - would naturally extend the `LanguageRules` mechanism (D-410) the
     same way `RegularVerbInflection`/`AdjectiveInflection` already live there, reused for "is this an
     inflected form of an already-learned word" rather than only "protect from autocorrect". Independent of
     the D-402 cleanup round - no sequencing dependency either direction, can be picked up separately
     whenever convenient.

     **Explicit constraint for whenever tier 3 is implemented, from the user directly**: it must **never**
     reset or wipe the existing Learned Words list - real entries have already accumulated there that the
     user does not want to lose. Needs a genuine migration path that consolidates already-accumulated
     entries under their shared base form (mirroring D-388's own `last_touched` column migration as the
     precedent for "add new structure to an existing table without discarding what's already there"), not a
     fresh start. **RESOLVED — see §323/§324 in Current State and spec §39: the migration honours this**
     **constraint exactly (additive `ALTER TABLE`, no wipe), and the with-LLM extension (whole-family**
     **learning on every learn event, a unified "LLM installed is a state" reprocessing pass) is also now**
     **implemented (§324).** **D-404-followup (§361, v1.1.0): the with-LLM path turned out to already cover**
     **adjectives (the prompt/parser/applier were POS-agnostic from the start, `ADJECTIVE` already one of the**
     **prompt's own category options) - checked directly in the code, not assumed, before reporting back. Only**
     **the *non-LLM* path (`LearnedLemmaLinking`, this tier) was actually missing adjective endings, now added.**
     **D-404 is now fully closed, all three tiers (§388 closed tier 2, the last one open).**

  **D-412 - RESOLVED, fully closed (§305 schema, §306-§315 verb-tagging sweep, §320-§322 lemma**
  **population/Wortfamilien, plus D-422/D-424 extending the same parity to English/Greek).** The bundled-only
  `lemma` link column on `TABLE_WORDS` (§305) was populated in full for German: the nine-round verb-`OTHER`->
  `VERB` retagging sweep (§306-§315) individually reviewed all 10,925 candidates across every frequency band;
  the noun-inflection-linking project (§320-§321) then individually reviewed and linked ~20,024 further
  mechanical candidates. The originally-planned "mechanical weak-verb-inflection derivation pass" and
  "strong-verb principal-parts reference table" were superseded entirely by §322's Wiktionary-backed
  Wortfamilien project, which generated full noun/verb paradigms directly and lemma-links every new row as a
  byproduct (adjectives followed via §360). **D-422 (§368, v1.1.7) and D-424 (§370, v1.1.9) then extended the
  identical Wiktionary-parity/lemma-linking treatment to English (`app/src/main/assets/en/dict.tsv`) and Greek
  (`dictionaries/el/dict.tsv`) respectively** - `lemma` is populated for all three bundled/installable
  languages today, not German alone. This is the schema/data groundwork D-404 Tier 1 consumed (see above,
  RESOLVED) and that §388 (below) is the first real consumer of on the ranking/override side (D-404 Tier 2).

- **D-351-followup [Nicht reproduzierbar] - CLOSED AGAIN (2026-09-03, no code change - not reproducible).** Had been reopened
  2026-09-01 on a report that Total Commander's "Datei umbenennen" (rename) date field showed the same
  field/editor incompatibility D-351 originally found and worked around for Gemini's search field
  (`reclaimOnCaretMoveSuppressed`, scoped by package name in `AdaptKeyService.onStartInput()` - see
  [AdaptKeyService.kt:298](app/src/main/kotlin/de/froehlichmedia/adaptkey/AdaptKeyService.kt:298)). User has
  since retested and confirmed Total Commander does not actually show the problem after all - closed without
  ever wiring in a package-name-scoped suppression for it. `reclaimOnCaretMoveSuppressed` stays scoped to
  Gemini only, as before D-351-followup. Revisit only if a genuine new repro turns up.
    since this is exactly the class of bug spec §1's guiding principle warns must be re-derived from real
    logs, not guessed.

- **D-414 [Manueller Reclaim-Knopf] - RESOLVED (§337, v1.0.89) for the Reclaim half; the Cycle half explicitly shelved, not merely**
  **deferred.** A manual Reclaim button ("🧲") now lives in the extra row (§14, R-01), left side - motivated
  directly by D-351/D-351-followup (Gemini, Total Commander): tapping it fires D-62's reclaim immediately,
  unconditionally ignoring `reclaimOnCaretMoveSuppressed`, enabled only while a reclaim is genuinely possible
  right now. The originally-floated Cycle half (tapping again on an already-reclaimed word to cycle through
  suggestion candidates) was discussed and dropped after the user traced through it themselves and found real
  problems (a cycled candidate would need its own frozen list snapshot, plus open Backspace-during-cycle and
  casing questions) with no clean resolution yet: "dieses Cycle-Feature war mehr eine fixe Idee, die bei
  sauberem Durchdenken mehr Probleme aufmacht als sie löst... zurückstellen bzw. vergessen bis ich vielleicht
  mit einem sauberen Konzept nochmal auf dich zukomme." Not tracked as its own open backlog item any more -
  revisit only if the user brings a genuinely new concept for it.

- **D-415 [Fokus-Aufgeben (abgelehnt)] - WON'T FIX (device-confirmed, 2026-09-01).** A "give up focus as if it had never been set"
  button in the extra row, motivated by Google Keep: once a list-item field has been tapped into, focus
  never leaves it, so the keyboard keeps popping back up and the old caret position is hard to relocate
  after dismissing/reopening. §335 (v1.0.87) wired both candidate levers to temporary test buttons
  ("🔙"/"🏁") and the user tried them directly against Keep on a real device: **`KEYCODE_BACK` does nothing
  at all; `performEditorAction(IME_ACTION_DONE)` only hides the keyboard - focus itself is retained either
  way.** Confirms the original technical concern outright: `InputMethodService` genuinely has no way to make
  a host app release focus it does not want to give up - a real Android platform limitation, not a gap in
  this app's own implementation. §336 (v1.0.88) removed both temporary test buttons again, as promised when
  they were added. Nothing left to build here unless some future, fundamentally different mechanism
  (e.g. an accessibility service, well outside an IME's own scope and permission model) is ever considered
  worth the added complexity - not currently planned.

- **D-416 [Auto-Space verzögert] - RESOLVED (§333, see History.md for the full account).** A-12's eager auto-space-after-punctuation
  replaced with the deferred model (space is set only once the next letter is actually typed, not eagerly the
  instant the punctuation mark commits) - planned in `AdaptKey-Plan-D416-Deferred-Space.md`, deleted once
  superseded (2026-09-04, explicit user call: the deferred model "hat sich extrem bewährt und wird bleiben" -
  no return path is kept any more; its own `AdaptKey-Rollback-D416-Deferred-Space.md` companion deleted
  alongside it for the same reason). Correction to the original framing above: D-373 turned out **not** to be
  related (a hyphen never got its own A-12 auto-space to begin with, so there was nothing for it to collapse
  into - it remains its own, independent, still-open item, see below). D-384 genuinely is eased by the new
  model, but was **not** bundled into this round - still its own separate, not-yet-implemented item. D-363
  (colon/semicolon vs. emoticon) also stays a deliberately separate, not-yet-decided follow-up. No settings
  toggle was ever built, per the user's own explicit call at the time (would not scale across every touch
  point).

- **D-418 [Visueller Hinweis (offen)] - OPEN, low priority, not started (2026-09-01).** A genuine in-text visual cue for D-416's deferred
  space/caps state (as opposed to the space-key dot that shipped) - user's own explicit call: "nicht so
  furchtbar wichtig", worth revisiting later, not now. Two realistic approaches identified, neither a small
  add-on - see the conversation for the full discussion:
  1. Hold the sentence-ending mark itself in composing state (not hard-committed) until the pending decision
     resolves, so it can carry an IME-supplied visual span (underline/background), the same mechanism S-05's
     word highlight already uses. Touches the composing-state/`onUpdateSelection` area spec §1's guiding
     principle flags as historically fragile (three real device-log rounds for D-139) - would need its own
     careful design-and-device-test round, not a quick addition.
  2. A floating overlay drawn at the cursor's real screen position via `CursorAnchorInfo`/
     `requestCursorUpdates` - avoids touching document/composing state at all, but depends on the target
     app actually reporting cursor coordinates (inconsistent across apps, not guaranteed - ironically
     including Google Keep/Total Commander, the two apps that motivated D-351-followup/D-414/D-415) and
     would be this app's first use of a floating IME overlay at all.
  Revisit only when/if the user explicitly wants to pursue one of these as its own dedicated round.

- **D-451 [AltGr-Popup-Haptik] - RESOLVED (§448, v1.2.8).** The L-05 AltGr/long-press popup opening now fires its own haptic
  confirmation again, reversing D-396-followup (v3)'s earlier removal - see §448 in Current State for the
  mechanism.

- **D-452 [Gemini-Dauer-Performance-Problem] - RESOLVED, device-confirmed by the user on 2026-09-08 (§477, v1.2.37) - including the long-token**
  **`"hqllervoorden"` case §477 itself had flagged as not yet verified.** Originally closed WON'T FIX as not reproducible; the
  user later sent a real device log describing it as "das immer wiederkehrende Performance-Problem" (the
  recurring performance problem), captured incidentally while typing in Gemini. That specific log showed no
  smoking gun - `showSuggestions()` fired redundantly 2-4x in a row for an identical, already-empty result
  around a field restart, but that call does no dictionary work and cannot plausibly cost anything perceptible;
  the multi-second gaps between logged events show no activity at all during them, consistent with either a
  genuine user pause or a real, still-unlogged stall - not distinguishable from the log alone. Per this
  project's own diagnosis convention, nothing was guessed at or changed based on that log alone. §451: real
  wall-clock timing (`tookMs=`) was added to `refreshSuggestions()`'s own dictionary-lookup call and to
  `showSuggestions()`'s total duration - the next captured log, ideally taken at the exact moment something
  feels slow, should show directly whether either is the real cost or whether the stall (if real) lies
  somewhere else entirely.

  **§459 (v1.2.19): that next log arrived - a real ~1.3s gap while long-pressing the full-stop key's own**
  **`!`/`.`/`?` popup, right as the deferred/expensive-fallback suggestion search (D-160/D-208/D-211) for an**
  **unknown word ("Habeck") returned.** Both of §451's own timers (`candidates=`/`tookMs=` and
  `showSuggestions()`'s own total) came back fast in this log too - confirming, this time with a concrete
  case, that the stall genuinely sits somewhere else inside `refreshSuggestions()`, between those two already-
  measured points. Traced (not guessed) to the strongest remaining suspect in that gap:
  `ambiguousCasingChips()` calls `dictionaryStore.partsOfSpeech()` once per candidate, and each such call runs
  two full, uncached SQLite queries (`SqliteDictionaryStore.entryOf()`'s own bundled+learned lookup) - up to
  24 synchronous main-thread round-trips for the 12 candidates this specific case had, right at the exact
  moment the background executor's own heaviest search (compound-split/wide-fuzzy/raw-coordinate) hands its
  result back. The same class of cost ("redundant per-candidate queries") the D-207-D-221 investigation
  already named once for a different call site, apparently never covered here since `ambiguousCasingChips()`
  itself was added later (D-404-followup). Not yet device-confirmed as the actual cause - the evidence is a
  traced code path, not a live measurement, so three new temporary timers (`ambiguousCasingMs`,
  `extrasMs`, `pendingMs`, plus `tier3InlineMs` for the `!tier3Async` inline path) were added right where the
  gap was narrowed to, mirroring §451's own diagnostic style exactly. Waiting on the user's next captured log
  from a real repro to confirm or rule this out with an actual number, per this project's own convention -
  nothing changed behaviourally, diagnostic-only.

  **§477 (v1.2.37): that confirming log arrived - a second "Habeck" repro, this time with the §459 timers**
  **actually populated - and it DISPROVED §459's own suspect.** `ambiguousCasingMs=1` (not the culprit);
  `extrasMs=1335` instead, pinpointing `refreshSuggestions()`'s own extras block (split/raw-coordinate/
  autocorrect-chip/speed-unit/missed-backspace). Root cause, found by reading the code at that exact point:
  `provider.hasObviousCandidate()` was called twice there - once for `rawCoordinateSuggestion`'s own gate,
  once more for `missedBackspaceSuggestion`'s - and each call independently re-ran the *entire* expensive
  candidate search (prefix completion + D-328 neighbour-prefix escalation ×24 variants + D-453 doubled-
  consonant escalation ×24 variants + D-12 fuzzy neighbours + D-116 compound-split) from scratch,
  synchronously, on the main thread. For a genuinely unknown word ("Habeck", a surname) every one of those
  escalation stages runs to completion since nothing short-circuits it early - and it ran twice. Worse:
  `dispatchExpensiveSuggestionSearch()` (D-211) already computes this identical value once, on the
  background executor, specifically to keep expensive work off the main thread - the extras block's own two
  calls quietly defeated that by recomputing it synchronously anyway. Fixed by threading the background
  result through as a new `precomputedHasObviousCandidate` parameter (the same shape as the three existing
  `precomputed*` parameters `refreshSuggestions()` already had for exactly this reason), removing both
  synchronous main-thread calls entirely for the deferred-pass case; the one remaining caller-supplied-null
  fallback path now also computes it at most once, not twice, sharing a single local between both gates.
  [AdaptKeyService.kt](app/src/main/kotlin/de/froehlichmedia/adaptkey/AdaptKeyService.kt). The §459 comment
  naming `ambiguousCasingChips()`/`partsOfSpeech()` as the suspect was corrected in place rather than left
  stale, since the new log actively disproves it (`ambiguousCasingMs=1`) rather than merely superseding it.
  Diagnostic timers kept in place (cheap, `SystemClock.uptimeMillis()` only) to confirm the fix on the next
  real device log, per this project's own standing convention - build green, 1640 tests green.

- **D-453 [Doppel-Konsonant-Entfaltung] - RESOLVED (§448, v1.2.8).** Double-consonant "unfold" for autocorrect/chip suggestion
  (`"bite"` → `"bitte"`, `"tipen"` → `"tippen"`), implemented exactly as agreed - an extension of S-09's
  existing neighbour-prefix escalation (D-328), not a new fold/unfold table - see §448 in Current State for
  the mechanism.

- **D-454 [Sprachpaket-Bildschirm umgebaut] - RESOLVED (§447, v1.2.7).** Restructured the Language Packs settings screen
  (`LanguagePacksActivity`/`activity_language_packs`, D-280) per the user's own six-point list - see §447 in
  Current State for the full implementation.

- **D-455 [Reclaim-Sperre (Gemini-Felder)] - RESOLVED, device-confirmed (§450, v1.2.10).** In a `reclaimOnCaretMoveSuppressed` field (Gemini,
  D-351), moving the caret between existing words now correctly re-derives Shift/Caps fresh, independent of
  the composing-region reclaim itself staying suppressed there - see §450 in Current State for the mechanism.

- **D-456 [Verlernen deckt Fall ab] - CLOSED, device-confirmed working (2026-09-08, no code change).** The user confirmed on device
  that the behaviour is already correct, so the existing D-248/D-140 mechanism
  (`rememberForBackspaceUnlearn`/`recentLearnRecords`/`maybeUnlearnOnBackspaceReturn`) does cover this
  case after all - the analysis below had already concluded it probably did, and the two open questions it
  raised (does the punctuation-committed case land the caret in time; is `RECENT_LEARN_HISTORY_SIZE = 5`
  ever exhausted in practice) are answered by that confirmation rather than by a test. Kept for the
  reasoning, which stays the right starting point if it is ever reported again.
  Original ask: with D-348 (double-tap-Backspace-undo) enabled, when a word
  committed *without* any autocorrect firing (so it was only ever plain-learned/counted-up, never protected by
  the A-07 undo window), backspacing back into it and changing it should un-learn the original word - "sonst
  wird ein Tippfehler dauerhaft mitgelernt, nur weil kein Autocorrect dagegen lief." An existing, closely
  related mechanism already does most of this: D-248/D-140
  (`rememberForBackspaceUnlearn`/`recentLearnRecords`/`maybeUnlearnOnBackspaceReturn`,
  [AdaptKeyService.kt:6109-6148](app/src/main/kotlin/de/froehlichmedia/adaptkey/AdaptKeyService.kt:6109))
  already un-learns immediately once a plain Backspace (composing empty) lands with the caret back at the end
  of one of the last `RECENT_LEARN_HISTORY_SIZE` (5) learned words - and D-348's own armed-tail no-op branch
  only ever engages while `undoTyped != null` (i.e. only right after a genuine autocorrect), so for a plain,
  uncorrected commit this D-248 path should already be reached directly, seemingly regardless of whether
  D-348 is enabled. Two concrete open questions before treating this as closed, matching the user's own
  worry ("manche Dinge sind längst vergessen"): (1) does the punctuation-committed case (the user's own named
  example - deleting the trailing punctuation mark first) actually land the caret back at the word's end in
  time for the very same backspace's own check, or does it need a second Backspace as the user expected; (2)
  is `RECENT_LEARN_HISTORY_SIZE = 5` ever exhausted in a realistic "typed a few more words, then went back"
  scenario, silently letting the target record fall out of `recentLearnRecords` before the user gets back to
  it. Needs an actual device repro (or a targeted unit test walking both scenarios against the real
  `AdaptKeyService`/`SqliteDictionaryStore` pair) before deciding whether anything needs to change at all.

- **D-457 [Akronym: Kanon-Restore] - RESOLVED, device-confirmed (§450 + §452 followup, v1.2.10/v1.2.12).** A learned all-caps acronym
  (`"LLM"`) with no noun/proper-noun tag of its own used to come back a mangled `"lLM"` - not literally "no
  chip", but close enough to read as one (§450). §450's own fix only covered *`word` already spelled as the
  acronym itself* (e.g. the ordinary suggestion-list candidate, already correctly cased by
  `unigramsByPrefix()`) - a real device log then showed the *full lowercase spelling* case (typing the whole
  word `"llm"`, not just its prefix) still came back `"Llm"`, since every branch of the hierarchy can only
  ever touch a word's own first character, never reconstruct a multi-capital canonical form from scratch. See
  §452 in Current State for that follow-up fix (`store.entryOf()`'s own case-insensitive canonical lookup).

- **D-458 [Ab Wort 2 ohne Chips] - RESOLVED, device-confirmed (§451, v1.2.11).** "Ab dem zweiten Wort" no suggestion chips appeared at all any more -
  root-caused directly from a real device log the user captured (typing "Test llm"), not guessed: a spurious
  double space in the A-03 language-classification context string (`selectActiveDictionary("Test  l")`,
  visible verbatim in the log) confused the classifier into reading the context as foreign, suppressing every
  suggestion from the second word onward. See §451 in Current State for the exact mechanism and fix. Turned
  out unrelated to D-455/D-357 - both real suspects given the timing, neither actually involved.

- **D-459 [Backspace-Davor-Löschung (beobachtet)] - WON'T FIX for now, deliberately deferred (2026-09-07, no code change).** While chasing an
  unrelated, still-unreproduced bug (a Backspace positioned right after a letter mid-word deleting the
  letter *before* it too - not caught in this session's own log), the user found and reported a second,
  real effect in the same log: typing `"Wie Abt ist der da?"`, repeatedly editing the word at the "Abt"
  position down to `"at"` with the caret left *mid-word* (between the two letters, not at the true end), a
  `SPACE` tap classified `LETTER_AMBIGUOUS` (T-05 - the raw tap coordinate sat in the ambiguous zone near
  the top of the space bar, plausibly a genuine light mistouch) landed there. Root-caused precisely from the
  log, not guessed: `finalizeAndCommit: typed="a"` (not `"at"`) is D-119/D-120's own documented mid-word-
  delimiter-split mechanism firing correctly on its own terms - the space arrived while `composingCursor !=
  composing.length`, so it split `"at"` into `"a"` + space + a freshly re-seeded `"t"` composing token,
  exactly as that mechanism is specified to. Not a corruption bug - the user's own very next Backspace
  correctly undid it (deleted the space, reclaimed `"a"`+`"t"` back into one token via the ordinary
  reclaim-on-adjacent-word path), and typing continued normally to a correct final `"alt"`.
  **The real, still-open design question**: should a `SPACE` tap already flagged `LETTER_AMBIGUOUS` be
  treated more conservatively when `composingCursor` is genuinely mid-word (biased toward *not* splitting,
  since the tap itself is already flagged as plausibly not a real space) - a narrower, more targeted change
  than touching D-119/D-120's own mid-word-split behavior for a clean, unambiguous space tap. Explicit user
  call: not worth the risk right now - this touches exactly the composing-state/`onUpdateSelection` area
  spec §1's guiding principle already flags as historically fragile, and the priority right now is getting
  the base stable for an upcoming F-Droid release (real maintainer feedback has come in - see the Release
  Channels section). Deferred, not abandoned - "vielleicht nutzt es uns später noch einmal" - revisit only
  if the user raises it again, ideally with its own dedicated repro.

- **D-460 [Chip-Verschwinden (Race, erledigt)] - CLOSED, device-confirmed (2026-09-08); no dedicated fix was ever written, so the mechanism**
  **below is inferred rather than proven.** The user confirmed the symptom is gone. Nothing ever targeted
  it directly, so the most plausible explanation is §477's own fix: the chips vanishing was a
  reclaim/render race against a 350 ms guard window, and §477 removed a multi-second main-thread block
  (two full `hasObviousCandidate()` searches per keystroke) that would have made exactly that race fire
  reliably. Recorded as inference, not fact - if it ever returns, treat the analysis below as still
  current and capture a real log rather than assuming this closure explained it. Original report: tapping the D-36
  clipboard-peek button while the caret touches an existing word shows the clipboard chips only briefly
  before the word gets reclaimed and the chips disappear again - reported as reproducing independently of the
  D-401 cursor-control gesture (§463), and confirmed here not to trace to anything that session touched.
  `openClipboardPeek()`'s own KDoc already documents a `reclaimChipRefreshSuppressedUntil` window
  (`RECLAIM_DEBOUNCE_MS` + `CLIPBOARD_PEEK_ECHO_GUARD_MARGIN_MS`, 350 ms total) built specifically for "the
  chips flashed and immediately vanished again" - the identical symptom now reported again, either a
  regression of that existing fix or a related race it does not fully cover. Needs a real device log to
  root-cause properly, per this project's own convention - not attempted blind.

- **D-473 [Acht-Symptome-Runde (dich/dir)] - CLOSED IN FULL, all eight reported symptoms device-confirmed fixed (2026-09-17).** Six
  real-device false-positive-autocorrect reports from the user in one batch, each individually root-caused
  from real code/data before touching anything. Three closed as pure dictionary content - see §488 (v1.2.48)
  for `ek`/`Wert`/`naja`-family and §489 (v1.2.49) for `dich`/`dir` (both, including `dich` itself - see the
  D-473-followup bullet above for why it briefly looked unfixed: a deployment gap, not a data/code issue).
  Both design questions proposed, discussed, and implemented on explicit go-ahead - see §490 (v1.2.50), both
  device-confirmed:
  1. **A-05 split confidence - RESOLVED, §490.** Root-caused from `"trotzde"` -> `"trotz de"`,
     `"allerding"` -> `"aller Ding"`, `"direk"` -> `"dir ek"` and `"Schwimmtasche"` -> `"Schwimmt Asche"`: the
     split-veto condition only checked `bestCorrection?.highConfidence` (`best.cost <= ADJACENT_SUB_COST`, a
     pure single-substitution typo), not the candidate's actual `CorrectionConfidence` score - all three word
     cases had a real, confidence-cleared whole-word candidate (0.85) discarded purely for having edit cost 2
     (a missing letter) instead of 1. `TokenRepair.trySplit()` itself had no aggregate confidence of its own
     at all. Fixed both halves: the veto widened to any confidence-cleared correction (`autocorrected !=
     null`), and a new `CorrectionConfidence.forSplit` gives the split its own multiplicative, noun-aware
     confidence, carried on a new `SplitResult.confidence` field and checked only at the silent-apply call
     sites (chip/preview untouched). See §490 for the full mechanism, the historical `"der"`+`"Kinderarzt"`
     regression check, and the disclosed `"Schwimmtasche"` residual (reduced to AGGRESSIVE-only, not
     eliminated - no competing correction exists there to veto against).
  2. **T-02 raw-coordinate correction now weighs real touch evidence - RESOLVED, §490.** Original report:
     `"anspringen"` (absent from the dictionary) silently corrected to `"abspringen"` - traced to
     `AdaptKeyService.rawCoordinateCorrection()` applying its first known-word respelling unconditionally for
     an unknown typed token, bypassing `CorrectionConfidence.prefixShiftsAway` entirely (the ordinary
     edit-distance search already declines this exact pair, confidence 0.55). Fixed per the user's own
     explicit direction to give touch evidence more weight, not less: `RawCoordinateCorrection.respellings()`
     already computed a real per-candidate ambiguity score (the touch model's own gap between the resolved
     key and its runner-up) and threw it away after using it only to rank candidates - now threaded out via a
     new `Respelling(word, gap)` type. A non-negative gap (the touch model's own top pick already disagreed
     with what was resolved) is trusted outright, past both the prefix cap and A-01's ratio requirement alike;
     an ordinary negative gap keeps the previous protections, now including the missing prefix cap for an
      unknown typed word. **The reverse-direction report (`"abspringen"` typed, replaced by `"anspringen"`)**
      **- CONFIRMED CLOSED by the user 2026-10-31**: a fresh test no longer reproduces it; no code or
      data change had been identified for it (see §490's tail in History). D-473 is closed in full
      including the reverse direction.

- **D-473-followup [Acht-Symptome-Runde (dich/dir)] - RESOLVED, device-confirmed (2026-09-17). Root cause was never the code or the data -**
  **it was a deployment gap this session's own deliberate caution created.** The real, final answer, found from
  a second device log captured on the actual v1.2.51 build: `typedFreq=291` - the live on-device dictionary
  still held `dich`'s original, pre-fix frequency, unchanged. The German language pack is a separate,
  independently-hosted download (D-280) fetched from `raw.githubusercontent.com/.../main/language-packs/
  adaptkey-lang-de.zip` - and every fix in this whole D-473 session had been kept deliberately unpushed, per
  the user's own opening instruction not to disturb the F-Droid tag/MR. Since the hosted archive is served
  directly from `origin/main`, "not pushed" meant the real, already-correct `dich 2275` row in this repo was
  never actually reachable by the device's own update-check/download/import flow - no matter how many times
  the app itself was updated, the *pack* content underneath it never changed. `"dir"` appearing to already
  work was very likely never independently re-tested on its own (an easy, understandable gap in a busy
  multi-item confirmation round) - every code-only fix in this session (the A-05 split confidence, the T-02
  touch-evidence weighting) worked immediately regardless of pack state, which is what made the picture look
  more inconsistent than it actually was. **Clarified for next time, since it resolves the tension the user's**
  **original caution was reacting to**: an ordinary `git push` to `origin/main` never moves or creates a tag,
  and F-Droid's own `UpdateCheckMode: Tags` only reacts to new tags - pushing plain commits was never actually
  a risk to the F-Droid MR/tag, and withholding them only self-inflicted this exact confusion. User confirmed
  after pushing and re-importing the updated pack: `"dich"` -> `"sich"` no longer fires. The temporary
  diagnostic from §491 removed (its job is done); see §492 for the removal round. D-473 is now closed in
  full, all eight originally-reported items device-confirmed.

  **Superseded investigation, kept for the record of the method (real bugs ruled out one at a time, not**
  **guessed away) rather than deleted:**
  on v1.2.50: `"dich"` still autocorrects to `"sich"`, while `"dir"` -> `"die"` (the exact same mechanism,
  fixed in the same commit/pack version) is confirmed working. Re-verified the repo data directly rather than
  assuming staleness: `dictionaries/de/dict.tsv` genuinely has `dich 2275` (single row, no duplicate) and
  `sich 159213` - identical ~70x protection ratio to `dir`/`die`'s own (889897/12713 = 70.0 vs. 159213/2275 =
  70.0), same edit cost (1, `d`/`s` and `e`/`r` are both real QWERTZ neighbours), same code path
  (`shouldOverrideKnownWord`/`forKnownWordOverride`). Since the formula and the data are mathematically
  identical in shape for both words, and `dir` demonstrably works on the very same device/pack version, the
  fault cannot be the ratio calibration or a stale pack - something else must differ specifically for `dich`.
  **Leading hypothesis, not yet confirmed**: `dich` may be blacklisted on this device (C-05, `BlacklistCategory
  .USER`) from an earlier G-04 drag-to-trash - a bundled word is blacklisted immediately, no grace period, and
  a blacklisted word's `isKnownWord()` returns `false` regardless of what its own dictionary frequency is
  (`store.isKnownWord(word) && !store.isBlacklisted(word)`), which would route it entirely around
  `shouldOverrideKnownWord`/A-01 into the *unknown-token* path (`forUnknownToken`) instead - there, only the
  *candidate*'s frequency (`sich`, 159213, saturates to confidence 1.0 regardless of cost) matters, and
  `dich`'s own frequency is never consulted at all. This would exactly explain why raising `dich`'s frequency
  had zero effect while the mathematically identical fix for `dir` worked. D-334 also independently supports
  why a pack update could never have fixed this even if it were the cause: the blacklist table is explicitly
  untouched by a pack reseed. Not yet verified against the user's own device state - asked the user to check
  Settings -> Blacklist (C-05, defaults to showing user-added entries) for a `dich` entry before any further
  code change; a stray blacklist entry needs removing by hand, not a dictionary/code fix, and guessing at a
  code fix here without that confirmation would risk fixing nothing again exactly like this bullet's own
  finding warns against.

  **Blacklist hypothesis DISPROVEN (2026-09-17) - user checked Settings -> Blacklist, no `"dich"` entry**
  **there.** Since the data/formula are confirmed mathematically identical to the working `dir`/`die` pair and
  the one plausible state-divergence explanation is now ruled out, this needs a real device log rather than a
  further guess - see §491 (v1.2.51) for the temporary diagnostic added to get one. Ruled out along the way,
  not by device data but by re-reading the code: `TABLE_LEARNED`'s own frequency merge
  (`SqliteDictionaryStore.entryOf()`) *adds* a learned count on top of the bundled one, so even a learned
  `"dich"` could only raise its effective frequency, never lower it - and `MIN_AUTOCORRECT_LENGTH` (2) is
  nowhere close to excluding a 4-letter word the way it might have for a much shorter one. Nothing else found
  by code reading alone explains an identical formula producing two different live outcomes; the remaining
  candidates (a caching layer holding a pre-update value, the pack import genuinely not completing for this
  one row, something the code review cannot see) all need the log to distinguish between.

- **D-461 [Auto-Caps nur eindeutig] - RESOLVED, device-confirmed (§478, v1.2.38; confirmed 2026-09-09).** Automatic capitalisation now fires only
  for a word with no reading beyond noun/proper noun - §6's rules 3 and 4 collapsed into one `isNounOnly`
  predicate, closing a live bug where a `PROPER_NOUN` tag silently overrode a correctly-detected ambiguity
  and re-broke D-368's own retags (`Weg`, `waren`, `Arbeit`, `Rolle`, `Recht`, `Alter` - 159 German rows).
  User's own framing, worth keeping because it is the standing principle for this whole area rather than one
  decision: automatic capitalisation is only for cases with genuinely no doubt, since a wrongly forced
  capital on a deliberately lower-cased word is what makes people switch autocorrect off entirely - one chip
  tap is the cheaper failure. See spec §46 and §478 in Current State. The one class this deliberately does
  **not** fix: a surname that is also an ordinary word (`Ehrlich`, `Jung`, `Kluge`) stays ambiguous by
  design, with W-04 learning the user's own casing from real use.

- **D-462 [Lemma-Reparatur (konservativ)] - RESOLVED for the conservative scope (§483, v1.2.43), device-confirmed (2026-09-24); the wider**
  **import stays open.** 5,591 forms of 1,976 attested verbs added at floor frequency 1 after a real user
  review that turned 70 hand-rejections into a mechanical rule - see §483. What remains open is the ~100,000
  forms of verbs the corpus never attested, including ordinary everyday ones the user named as legitimate
  (`entarten`, `einbürgern`, `aufhellen`, `befeuchten`, `entkernen`, ...) that are simply absent from
  `dict.tsv`. Original analysis: German's verb coverage is
  far thinner than every comparable language's, and this is a **deliberate §322 decision that the later
  language packs silently abandoned**, not an oversight. §322 explicitly rejected importing vocabulary the
  Wikipedia corpus never attested ("the project stayed scoped to completing existing lemmas' paradigms, not
  growing the vocabulary itself") because such rows carry no real frequency signal. Every pack built from
  D-441 onwards ignored that rule. The result, measured: Spanish 269,508 VERB rows (64.2% of its
  dictionary, 77.6% of them at frequency <= 3 - i.e. generated, not attested), French 51.8%, Portuguese
  43.7%, against **German 5.5%** with a mean VERB-row frequency of 166.5. 114,162 German conjugated forms
  documented in `wiktionary_verben.tsv` are absent from `dict.tsv` entirely.

  The regression cost of closing that was measured against `CorrectionConfidence.forKnownWordOverride`'s
  own formula (a new word blocks an existing correction when `freq_target / freq_new < 500^0.75 ~ 105.7`),
  and the result **inverts the obvious intuition**:
  - **B1** (complete the paradigms of the 2,250 verbs already in the dictionary, using §322's own
    lemma-derived frequency): 9,079 new forms, 354 regressions, **38 of them against a target with
    frequency >= 500** - real losses like `befundet`->`befindet`(7567), `begingt`->`beginnt`(2011),
    `lieft`->`liegt`(12420).
  - **B2** (additionally import the 12,123 verbs missing entirely, at a floor frequency of 2): 110,549 new
    forms, 3,667 regressions, **0 against a target with frequency >= 500** - every one is against a word
    below frequency 212, which nobody types.

  So the risk is driven by the *assigned frequency*, not the word count: a floor frequency keeps A-01's
  ratio override firing, a lemma-derived one blocks it. The safe shape of a broad import is therefore the
  one Spanish/French already use, and §322's own frequency rule is the part to drop - the opposite of what
  the conservative framing suggests. **Not started, and not a data-only change:** the dictionary would go
  188,244 -> ~308,000 rows, so given §477's stall history this needed a real runtime measurement (prefix
  scan, D-328/D-453 escalation cost) before shipping, not just a quality-gate pass.

  **That measurement happened (§480) and largely dissolved this objection - but only because it found
  something else first.** The prefix query was doing a full table scan on every keystroke (D-465), so
  growth would indeed have cost proportionally. With the query now index-backed, cost tracks the
  prefix's own match count rather than the dictionary's size: at 307,826 rows the same lookups measure
  roughly **three times faster than today's 188,244 rows did before the fix**. Verb forms do cluster on
  ge-/be-/ver-/ent-/sch- prefixes (2-3x more matches there, against 1.64x overall), so those specific
  lookups do get dearer - from a far lower base. D-465 is now device-confirmed (several days of smooth
  real-device use, 2026-09-10). Remaining before a decision: the import's own *benefit* is still
  unquantified (a floor-frequency form never ranks into the top 8, so the gain is that genuinely-typed verb
  forms stop being unknown tokens that trigger the whole escalation cascade - plausible, but not measured).

  **2026-09-10: scope settled with the user and the review list handed over.** The chosen shape is the
  conservative one - complete the paradigms of the 2,250 verbs the corpus already attests (19,129 missing
  forms, dictionary +10.2%), and leave the ~100,000 forms of verbs the corpus never saw alone, where §322's
  own no-frequency-signal reasoning still holds and where the junk sits (`abbaken`, `abbahren`). **Floor
  frequency 1, not 2**: the A-01 override keeps firing while `freq_target / freq_new >= 105.7`, so a lower
  floor protects *more* - 893 affected corrections instead of 1,035, and the strongest affected target drops
  from 211 to 105. The remaining 893 cases were written to a banded review list for the user (`denkst`,
  `glühte`, `rauchten`, `hackt` and the like - real words whose correction only ever fired because the word
  was missing). Awaiting that review before applying. A methodological correction worth keeping: the first
  version of that list had 1,057 entries because it measured the strongest *blocked* competitor; the right
  question is whether the strongest competitor overall still wins, since that is the correction that
  actually existed before the import.

- **S-11 dual-casing chips - RESOLVED, device-confirmed (§479, v1.2.39; confirmed 2026-09-09).** Both open halves
  closed: next-word predictions now offer both casings (expanded in place, keeping the prediction's own
  rank), and the exact-match carve-out stays as it was on the user's own explicit reasoning. A stale-chip
  lifecycle bug was found and fixed alongside it. Original entry:
  **(2026-09-08).** Explicit user instruction given mid-round and parked. Today `ambiguousCasingChips()`
  returns `emptyList()` outright for an empty `input`, so a next-word prediction never offers both casings -
  D-440 closed with exactly this as its named open design question ("dual chips before anything is even
  typed, vs. a single best-guess reading"), and the user has now answered it: always offer both. One point
  still to settle before implementing: whether "immer" also drops the existing S-02 carve-out (once the
  token exactly matches, only the *other* casing is offered today), or only extends the mechanism to the
  `composing.isEmpty()` case. This became more valuable with §478 - far more words are now genuinely
  ambiguous, so the chips are the primary way their casing gets chosen at all.

- **D-464 [quality_gate: Nomen-Marker] - RESOLVED (§479, v1.2.39).** `quality_gate.py` gained `--capitalises-nouns`; the Language
  Contribution Guide's own now-false `isProper` claim was corrected in the same pass. Original entry: Its "0 bare-NOUN rows" check encodes D-441's convention for languages that
  do *not* capitalise common nouns (English tags them `NOUN,OTHER`). German's bare `NOUN` is exactly what
  drives its own auto-capitalisation, so running the gate the Language Contribution Guide documents against
  `dictionaries/de/dict.tsv` prints `QUALITY GATE: FAIL` with 108,779 "violations", every one of them
  correct. The other three checks pass. Needs a per-language flag ("this language capitalises common
  nouns") rather than dropping the check - it is genuinely right for every other language.

- **D-467 [Lemma-Fehler Deutsch] - RESOLVED, device-confirmed (§482, v1.2.42; confirmed 2026-09-17).** German's `lemma` column had two wrong
  links plus 223 cyclic and 605 chained rows; all repaired mechanically, the cycle directions decided from
  `wiktionary_verben.tsv` rather than guessed. New `dictionaries/lemma_check.py` guards the three structural
  classes going forward. Data-only, no code touched.

- **D-468 [Lemma-Reparatur: 31 Pakete] - RESOLVED, device-confirmed (§484, v1.2.44; confirmed 2026-09-17).** The same structural repair as D-467
  (chain flattening + attested-direction cycle resolution), generalised to all 31 remaining dictionaries
  (30 packs + bundled English) via new `dictionaries/lemma_repair.py`. Doing so found a real limit of the
  method itself that the original scoping got wrong: unlike German, the other packs' own Wiktionary
  extraction makes cycle direction almost never mechanically decidable, so nearly all cycles fail open
  (every link among their members dropped) instead of being resolved the way German's were - see §484 below
  for the proof and the numbers. Chain flattening (the larger share of the originally measured defect
  volume) is completely unaffected by this and ran exactly as planned. 446,015 lemma-column rows changed
  across the 31 packs; every pack passes `lemma_check.py` and `quality_gate.py`.

## Older Rounds (§1-§519, v0.7.6 through v1.2.78) - Pruned From This File

D-497-followup (§519): forty-third pruning pass - §495-§519 removed (twenty-five rounds, the whole remaining working set), cutoff moved from §495 to §520. Backfilled into History.md first, verbatim, reformatted from this file's own bullet shape into History.md's heading+paragraph style, verified by comparing each round's whitespace-token multiset (formatting markers and the §number/version tags aside) between its old Progress.md block and its new History.md section - all twenty-five came back identical, so nothing was summarised or dropped; §513's two Progress bullets (D-494 and D-491) were merged into History's single §513 section and verified as one block. This pass settles the remaining §495-§519 half of §520's noted History-gap debt (the §480-§494 half was settled by the forty-second pass) and it empties this file's round working set by design: since §520 every round is recorded directly in History.md and this file carries only the topic ledger, so the ~25-round working set has no further entries to prune - the rule is honoured by the file staying round-free from here on. History's newest section (§566) had been appended cp1252-encoded; its encoding was repaired to the file's UTF-8 standard in the same pass.

D-503 (§526): forty-second pruning pass - §480-§494 removed (fifteen rounds), cutoff moved from §480 to §495, keeping the working set at 25 rounds (§495-§519). Backfilled into History.md first with the same token-multiset check (per-entry delta 0 apart from each section's own heading tokens), nothing summarised or dropped; the backfill also settles the §480-§494 half of §520's noted History-gap debt (§495-§519 remain Progress-only until their own passes), and §520's double-encoded heading was repaired in passing.

D-480 (§504): forty-first pruning pass - §479 removed, cutoff moved from §478 to §479, keeping the working
set at 25 rounds (§480-§504). Backfilled into History.md first with the same token-multiset check (delta 0
apart from one stray colon left behind by dropping the version tag), nothing summarised or dropped.

D-478 (§503): fortieth pruning pass - §477 and §478 removed, cutoff moved from §476 to §478, keeping the
working set at 25 rounds (§479-§503). Backfilled into History.md first with the same token-multiset check
(delta 0), nothing summarised or dropped.

D-478 (§501): thirty-ninth pruning pass - §476 removed, cutoff moved from §476 to §477, keeping the working
set at 25 rounds (§477-§501). Backfilled into History.md first with the same token-multiset check (delta 0),
nothing summarised or dropped.

D-476 (§500): thirty-eighth pruning pass - §475 removed, cutoff moved from §475 to §476, keeping the working
set at 25 rounds (§476-§500). Backfilled into History.md first with the same token-multiset check (delta 0),
nothing summarised or dropped.

D-477 (§499): thirty-seventh pruning pass - §474 removed, cutoff moved from §474 to §475, keeping the working
set at 25 rounds (§475-§499). Backfilled into History.md first with the same token-multiset check (delta 0),
nothing summarised or dropped.

D-477 (§498): thirty-sixth pruning pass - §473 removed, cutoff moved from §473 to §474, keeping the working
set at 25 rounds (§474-§498). Backfilled into History.md first with the same token-multiset check as the
pass below (delta 0), nothing summarised or dropped.

D-474 (§497): thirty-fifth pruning pass - §463-§472 removed (the ten D-401-followup rounds, all superseded by
§476's own closure of D-401), cutoff moved from §463 to §473, bringing the working set back to the usual 25
rounds (§473-§497) from 35 - it had drifted well past the target across the D-473 session's nine rounds
(§488-§496) without a pass. Backfilled into History.md first, verbatim, reformatted from this file's own
bullet shape into History.md's heading+paragraph style; verified by comparing each round's whitespace-token
multiset (formatting markers and the `(vX.Y.Z):` tag aside) between its old Progress.md block and its new
History.md entry - all ten came back identical, so nothing was summarised or dropped.

D-89 (§487): thirty-fourth pruning pass - §461 and §462 both removed, cutoff moved from §461 to §463,
restoring the working set to the usual ~25 target (§463-§487, 25 rounds exactly - two removed this time
since the working set had drifted to 27 across the two prior sessions' additions). Backfilled into
History.md first, verbatim, reformatted from this file's own bullet shape into History.md's heading+paragraph
style, no content summarised or dropped.

D-472 (§486): thirty-third pruning pass - §460 removed, cutoff moved from §460 to §461, keeping the
working set at 26 rounds (§461-§486; one over the usual ~25 target, not chased further this round).
Backfilled into History.md first, verbatim, reformatted from this file's own bullet shape into History.md's
heading+paragraph style, no content summarised or dropped.

D-469/D-470 (§485): thirty-second pruning pass - §459 removed, cutoff moved from §459 to §460, keeping the
working set at 25 rounds (§460-§485). Backfilled into History.md first, verbatim, reformatted from this
file's own bullet shape into History.md's heading+paragraph style, no content summarised or dropped.

D-462 (§483): thirty-first pruning pass - §458 removed, cutoff moved to §459, keeping the working
set at 25 rounds. Backfilled into History.md first, token-count verified.

D-467 (§482): thirtieth pruning pass - §457 removed, cutoff moved from §457 to §458, keeping the
working set at 25 rounds (§458-§482). Backfilled into History.md first, token-count verified.

D-466 (§481): twenty-ninth pruning pass - §456 removed, cutoff moved from §456 to §457, keeping the
working set at 25 rounds (§457-§481). Backfilled into History.md first and token-count verified.

D-465 (§480): twenty-eighth pruning pass - §455 removed, cutoff moved from §455 to §456, keeping the
working set at 25 rounds (§456-§480). Backfilled into History.md first and token-count verified.

D-463 (§479): twenty-seventh pruning pass - §454 removed, cutoff moved from §454 to §455, keeping the
working set at 25 rounds (§455-§479). History.md was backfilled with §454 first, verified at an exact
token-count match, using the corrected extraction the pass below documents.

D-461 (§478): twenty-sixth pruning pass - §447-§453 removed, cutoff moved from §447 to §454, bringing the
working set back to exactly 25 rounds (§454-§478) from 31. History.md was current only through §449, so
§450-§453 were backfilled first (verbatim, reformatted from this file's own bullet shape into History.md's
heading+paragraph style, exactly the method every earlier pass used), then removed here. The backfill was
verified by token-counting each round's Progress.md block against its new History.md entry - all four came
back at delta 0, so nothing was summarised or dropped. Worth recording because two earlier attempts in this
same pass silently lost content and had to be reverted: these rounds' titles are wrapped across lines as
*two adjacent bold runs*, and a naive "take the first `**...**`" title extraction swallowed real body text
into the heading. Any future backfill script must consume consecutive bold runs while they sit in the same
paragraph, and must stop at the first blank line - otherwise it eats the round's own first sub-heading
(`**D-455**: ...`) instead.

D-401-followup (§471): twenty-fifth pruning pass - §446 removed (already logged verbatim in History.md),
cutoff moved from §446 to §447, keeping the working set at 25 rounds (§447-§471).

D-401-followup (§470): twenty-fourth pruning pass - §445 removed (already logged verbatim in History.md),
cutoff moved from §445 to §446, keeping the working set at 25 rounds (§446-§470).

D-401-followup (§469): twenty-third pruning pass - §444 removed (already logged verbatim in History.md),
cutoff moved from §444 to §445, keeping the working set at 25 rounds (§445-§469).

D-401-followup (§468): twenty-second pruning pass - §443 removed (already logged verbatim in History.md),
cutoff moved from §443 to §444, keeping the working set at 25 rounds (§444-§468).

D-401-followup (§467): twenty-first pruning pass - §442 removed (already logged verbatim in History.md),
cutoff moved from §442 to §443, keeping the working set at 25 rounds (§443-§467).

D-401-followup (§466): twentieth pruning pass - §441 removed (already logged verbatim in History.md), cutoff
moved from §441 to §442, keeping the working set at 25 rounds (§442-§466).

D-401-followup (§465): nineteenth pruning pass - §440 removed (already logged verbatim in History.md), cutoff
moved from §440 to §441, keeping the working set at 25 rounds (§441-§465).

D-401-followup (§464): eighteenth pruning pass - §439 removed (already logged verbatim in History.md), cutoff
moved from §439 to §440, keeping the working set at 25 rounds (§440-§464).

D-401-followup (§463): seventeenth pruning pass - §438 removed (already logged verbatim in History.md),
cutoff moved from §438 to §439, keeping the working set at 25 rounds (§439-§463).

D-401-followup (§462): sixteenth pruning pass - §437 removed (already logged verbatim in History.md), cutoff
moved from §437 to §438, keeping the working set at 25 rounds (§438-§462).

D-401-followup (§461): fifteenth pruning pass - §436 removed (already logged verbatim in History.md), cutoff
moved from §436 to §437, keeping the working set at 25 rounds (§437-§461).

D-401 (§460): fourteenth pruning pass - §435 removed (already logged verbatim in History.md), cutoff moved
from §435 to §436, keeping the working set at 25 rounds (§436-§460).

D-452-followup (§459): thirteenth pruning pass - §434 removed (already logged verbatim in History.md), cutoff
moved from §434 to §435, keeping the working set at 25 rounds (§435-§459).

D-385-followup (§458): twelfth pruning pass - §433 removed (already logged verbatim in History.md), cutoff
moved from §433 to §434, keeping the working set at 25 rounds (§434-§458).

D-442-followup (§457): eleventh pruning pass - §432 removed (already logged verbatim in History.md), cutoff
moved from §432 to §433, keeping the working set at 25 rounds (§433-§457).

D-397 (§453): seventh pruning pass - §425-§428 removed (all four already logged verbatim in History.md, no
backfill needed), cutoff moved from §425 to §429, keeping the working set at 25 rounds (§429-§453).

D-391 (§454): eighth pruning pass - §429 removed (already logged verbatim in History.md), cutoff moved from
§429 to §430, keeping the working set at 25 rounds (§430-§454).

D-403/D-359-followup (§455): ninth pruning pass - §430 removed (already logged verbatim in History.md),
cutoff moved from §430 to §431, keeping the working set at 25 rounds (§431-§455).

D-356 (§456): tenth pruning pass - §431 removed (already logged verbatim in History.md), cutoff moved from
§431 to §432, keeping the working set at 25 rounds (§432-§456).

This file only tracks the current status plus the recent working set - it is not a lossy summary of the
rounds removed below. Every pruned round's full detail (root cause, rejected alternatives, real device-log
evidence, exact reasoning) is permanently preserved, unabridged, in
[`AdaptKey-History.md`](AdaptKey-History.md) under the matching `§N` heading - search there directly (e.g.
for `## §142` or a `D-244` reference). History.md is explicitly append-only and never rewritten, so nothing
there has drifted from what actually shipped; nothing was condensed or paraphrased in the pruning that
produced this note.

The still-genuinely-open items from that whole span are not lost by this pruning - they already live
elsewhere: see "Open TODOs / Known Limitations" and "Reserve Ideas" above for the handful of confirmed-
still-relevant gaps, and [`AdaptKey-Spec.md`](AdaptKey-Spec.md) for the current, crystallised feature set
those 366 rounds eventually produced. A round below §367 that is still unconfirmed on-device and not
otherwise tracked in those sections should be treated as abandoned/superseded, not as silently-still-pending
work - if genuinely in doubt about one specific item, check its own `§N` entry in History.md rather than
assuming either way.

Retention policy for this section going forward: keep the ~20-25 most recent rounds (enough for a fresh
session's own continuity) plus anything not yet device-confirmed; prune older, already-confirmed rounds the
same way, without summarising them - they stay permanently retrievable in History.md. **2026-09-06 sixth
pruning pass (§392-§424 removed, cutoff moved from §392 to §425):** had grown to 58 kept rounds (§392-§449),
well past the ~20-25 target - History.md was behind by 12 rounds (current only through §437, this file had
already accumulated to §449), so §438-§449 were backfilled first (verbatim, reformatted from this file's own
bullet-list shape into History.md's heading+paragraph style exactly as the third pass below already
established the method, no content summarised or dropped), *then* this pass removed §392-§424. Several of the
removed rounds (§392-§399, §405-§409 - the D-361/D-396 haptics-and-Backspace-zone rounds) still carried an
inline "not yet device-confirmed" caveat, but both `D-`numbers are independently tracked as RESOLVED and
device-confirmed in "Open TODOs" above (`D-361 - RESOLVED and device-confirmed (§391-§399, ...)`, `D-396 -
RESOLVED and device-confirmed (§405-§409, ...)`) - the same "the tag is not a standing exemption this far
back, once the D-number is independently confirmed elsewhere" precedent every pass below already established.
**2026-09-04 fifth
pruning pass (§375-§380 removed, cutoff moved from §375 to §381):** History.md already covers this range
(backfilled through §388, confirmed in the previous pass), so nothing needed backfilling first. Had grown to
30 kept rounds after this session's own new §401-§404; none of §375-§380 carried an inline "not yet
device-confirmed" caveat, and their own device confirmation is separately attested in git history
(`a89753d Doku: §376-§385 geräte-bestätigt`, `4324134 Doku: D-428 gerätebestätigt` for §375) - a
straightforward prune, no exemption question to weigh this time. **2026-09-04 fourth pruning pass (§367-§374
removed, cutoff moved from §367 to §375):** History.md was already backfilled through
§388 (checked directly, not assumed), so nothing needed backfilling first this time. §367-§374 had grown to
34 kept rounds, past the ~20-25 target even before this pass; several of the removed rounds (§367/§368/§370/
§371/§372, all dictionary-content/Wortfamilien-parity work) still carried an inline "not yet device-confirmed"
caveat, but their own `D-`numbers (D-377, D-422, D-424) are independently tracked as RESOLVED in "Open TODOs"
above - the same "the tag is not a standing exemption this far back" precedent the two passes below already
established, applied here to a *content-quality* caveat (verify Greek/English suggestions render correctly)
rather than a UI-behaviour one, but the same reasoning: an item already closed out elsewhere does not need its
own superseded round kept alive here just because its inline text was never revisited. **2026-09-03 third
pruning pass (§329-§366 removed, cutoff moved from §329 to §367):** History.md had fallen behind by 38
rounds (only current through §350, while this file had already accumulated up to §388) since the previous
pass never got a follow-up - §351-§388 backfilled into History.md first (verbatim, reformatted from this
file's own bullet-list shape into History.md's heading+paragraph style, no content summarised or dropped),
*then* this pass removed §329-§366 from this file, exactly the same "not a standing exemption" precedent the
2026-09-01 pass already established below applies again here (several of the removed rounds were still
tagged "not yet device-confirmed"). **2026-09-01 second pruning pass (§260-§328 removed, cutoff moved from
§260 to §329):** in practice, "not yet device-confirmed"
does not carve out an exemption this far back - the still-remaining §260/§261 entries removed in this pass
were themselves still tagged that way (from months-old rounds nobody went back to re-tag once superseded),
and the very first pruning pass already cut off §259 and older despite the same tag being just as common
there. Treat the tag as load-bearing only within the current ~20-25-round working set, not as a standing
retention guarantee for anything older - honouring it literally would have blocked pruning almost entirely,
since the project has no convention of retroactively clearing it once a round is effectively superseded.

## Done

### §15 D-37 less-eager learning (v0.7.20)
- **Count-based promotion:** new `dictionary/PendingLearnStore` (own private SharedPreferences file — no
  SQLite migration). `learnWord` now reinforces a word already in the dictionary immediately, but a
  genuinely **new** word is only counted up and promoted to the learned lexicon after `LEARN_THRESHOLD` (=2)
  commits — so a one-off typo (e.g. "asdf") is no longer learned as a real word on the first accept.
- **Un-learn on undo:** an A-07 autocorrect-undo decrements the rejected correction's pending count and
  counts up the word the user insisted on (promoted after repeated insistence). A **split**-undo (D-13) still
  promotes the rejoined word **immediately** via the new `learnWordStrong` (a deliberate correction is
  authoritative — so "Backspace" is still trained in one undo).
- Robolectric `PendingLearnStoreRoboTest` covers the increment/decrement/clear IO.
- **Only §15 item left: D-39** (raw-coordinate per-character correction) — a larger architectural piece.

### §15 D-36 direct paste + D-40 digit-in-word (v0.7.19)
- **D-36 [Paste-Chip (direktes Einfügen)] direct paste:** when a field opens and the clipboard holds text, a 📋 chip appears in the suggestion
  bar (`SuggestionController.Kind.CLIPBOARD`); tapping it runs the **exact system paste**
  (`ic.performContextMenuAction(android.R.id.paste)`), then **clears the clipboard** (esp. passwords). Sensitive
  content is masked (`ClipDescription.EXTRA_IS_SENSITIVE`, API 33+) — shown as bullets, never revealed. Pure
  `suggestion/ClipboardPreview` (mask/truncate/collapse, unit-tested); typing replaces the chip with normal
  suggestions.
- **D-40 [Ziffer im Wort behalten] digit-in-word:** a digit typed between letters (composing non-empty) now stays in the token instead
  of delimiting, so existing correction fixes it — `W8rt` → `Wort` (the digit is one substitution from the
  neighbouring letter). A leading/standalone digit keeps its normal behaviour.
- **Rescoped from D-38 note:** the user pushed back — `W8rt` IS handled now (D-40), and `Stabdsrx` (multi-typo)
  is captured as **D-39** (raw-coordinate per-character correction, walking each char's retained raw tap to the
  intended neighbour key; very garbled cases may go to the tier-3 LLM). D-39 still open.

### §15 D-38 correction quality: first-char / umlaut-initial / cost-ranked (v0.7.18)
- **First-char + umlaut-initial candidates:** `DictionaryStore.correctionCandidates(token, firstChars)` (new
  overload; SQLite searches one indexed bucket per first char) + provider `candidateFirstChars` = the token's
  own initial letter plus its keyboard neighbours and, for a/o/u, the umlaut variant. So a first-key typo
  (`eerden`→`werden`) and a missing initial umlaut (`Uberblick`→`Überblick`) are now reachable.
- **Cost-ranked autocorrect:** `autocorrectFor` now ranks by lowest proximity-weighted edit cost first,
  frequency only as a tiebreak (`correctionCost` extracted from `isCloseMatch`), so `dasy`→`dass` (one
  adjacent edit) beats the far more frequent `das` (a deletion).
- Still open in §15: **D-36** direct paste (feature), **D-37** less-eager count-based learning + un-learn on
  undo. Heavily-garbled inputs (`Stabdsrx`→`Standard`) and digit-in-word (`W8rt`→`Wort`, a tokenisation
  issue) remain beyond the current budget/scope — noted.

### §15 round-4 bugs: D-30…D-35 (v0.7.17)
- **D-30 [Einfrieren nach Backspace-Halten] (critical bug) keyboard freeze after held backspace:** `backspaceRepeated` was only reset on a
  DELETE press, so after a hold it stayed true and the ACTION_UP tap-guard (`!backspaceRepeated`) swallowed
  **every** subsequent tap (incl. backspace). Fixed by resetting it on every ACTION_DOWN. (This was the real
  cause of the earlier "last word of the line" report — the whole keyboard was frozen.)
- **D-31 [Backspace-Halt-Tempo] backspace-hold speed:** `BackspaceRepeat` reworked — char-wise now starts at 190 ms and accelerates
  only **moderately** (factor 0.90) to a 65 ms floor; word-wise runs at a clearly **slower** fixed 330 ms.
  The service drives the cadence: `onBackspaceRepeat(step)` now returns the next delay, computed from the
  running deletion count, so the char→word transition is a visible slow-down.
- **D-32 [Langdruck-Verzögerung + Einstellung] long-press delay + setting:** the view's `longPressDelayMs` is settable (default 80 % of the system
  timeout = ~20 % shorter). New `d32_longpress_delay_ms` slider (150–600, default 320) through the settings
  pipeline + strings ×3.
- **D-33 [Popup-Grundtaste unten ausgerichtet] popup primary bottom-aligned:** the offset primary cell now sits level with the bottom of the
  secondary column (near the finger) instead of top-left.
- **D-34 [Vibrationsdauer] vibration:** the haptic pulse was 18 ms (imperceptible) → 40 ms; VIBRATE is a normal auto-granted
  permission (no runtime step). Now actually felt.
- **D-35 [Wisch-Schwellenwerte] swipe thresholds:** raised markedly — field gestures (dismiss-down / page swipe / word-delete)
  64→**110 dp**, space-bar language swipe 28→**44 dp**, so a faint motion no longer triggers them.

### Nice-to-haves: persist language / Greek diaeresis / language-aware blacklist (v0.7.16)
- **Persist active language (G-01):** new `language/ActiveLanguageStore` (own private prefs file); the
  service loads it in `onCreate` and saves it on each `toggleLanguage`, so the chosen alphabet
  (German/Greek) survives a service restart.
- **Greek diaeresis (ϊ / ϋ):** now that the long-press popup is multi-alternative (D-23), the ι and υ keys
  carry `[tonos, diaeresis]` (`GreekLayout.DIAERESIS`, new `letterKey` helper): tonos is the pre-selected
  primary, diaeresis the cell above. Other vowels keep the single tonos.
- **Language-aware blacklist editor (C-05):** the editor opened the legacy `adaptkey_dictionary.db` instead
  of the per-language DBs the keyboard actually uses — so edits had no effect. Now a language selector
  (DE/EN/EL) reopens the matching store via the now-public `DictionaryLoader.databaseName(language)`, so the
  blacklist is edited in the store the keyboard reads.

### §13 finish: D-13 / D-18 / D-17 / D-16 (v0.7.15)
- **D-13 [Nutzer-Worttraining] user word training:** undoing a wrong A-05 split (the A-07 backspace) now **learns** the rejoined
  word (`undoWasSplit` flag → `learnWord` in `performAutocorrectUndo`), so a real word the splitter mangled
  (e.g. "Backspace" → "Back Space") is trained and never split/autocorrected again (A-01). Discoverable via
  the existing backspace-undo flow; typing + one undo teaches the word.
- **D-18 [Emoji-Panel-Schalter] emoji panel toggle:** setting `d18_emoji_panel` (default on) through the settings pipeline + a
  Layout-category switch. When off, `PanelNavigation.onCombinedKeyTap(current, emojiEnabled=false)` makes the
  combined key a pure ?123 toggle (letters ↔ symbols), no emoji panel.
- **D-17 [Onboarding-USP-Text] onboarding USP text:** expanded the welcome body (all 3 locales) with the strongest USPs — provably
  offline / no-internet-permission, per-finger adaptation + calibration, smart neighbour-key/umlaut correction
  (komplezz→komplett) + space repair, learns-as-you-go, DE/EN/EL dictionaries, optional on-device mini-AI,
  GPLv3 no-ads-no-accounts.
- **D-16 [Musterbasierte Tastenvergrößerung] pattern-driven key enlargement:** `KeyProportions` gained `shiftBaseWeight` + `shiftExtra` (computed
  `shiftWeight`, mirroring backspace); `thirdRowLetterWeight` now takes both surcharges from the letters so
  the row width is preserved. New `c01_shift_extra` slider (settings pipeline + pref + strings ×3). After a
  calibration, `SettingsStore.applyPatternEnlargement` presets the enlargement from the detected hand:
  left-index → enlarged backspace, right-index → enlarged shift (THUMB/UNKNOWN untouched); user-adjustable.
- **Only §13 item left open:** D-07 "word-wise delete stops before the line's last word" — not reproducible
  from the pure logic; needs on-device repro.

### Round-3: I18N — English default + German/Greek locales (v0.7.13 / v0.7.14)
- **§14 I18N:** all app-chrome strings localised. **English is the default** (`res/values/strings.xml`), so
  any unknown system language falls back to English; German is `res/values-de/`, Greek `res/values-el/`.
  (v0.7.13 first shipped German-as-default with a `values-en`; v0.7.14 flipped it to English-as-default per
  user requirement.) The C-04 colour-label array is localised too (`values*/arrays.xml`). ~90 strings each
  (settings, onboarding, dialogs, calibration, D-24). No hardcoded UI literals remain (the only in-code
  string is the language-name space-bar/toast label, an intentional endonym). This completes spec §14.

### Round-3: calibration reliability (T-04/K-01) + D-24 touch-model visualisation (v0.7.12)
- **T-04/K-01 calibration now produces a result:** the live classifier is deliberately conservative
  (lateral threshold 0.18) so a real-but-modest hand bias fell through to UNKNOWN. Added
  `TypingPatternClassifier.forCalibration()` — a decisive preset (lateral threshold 0.05, min 20 taps) used
  only by `CalibrationActivity.detectPattern`; live info-only detection stays conservative. Also lengthened
  `CalibrationSentences` 3→5 (more taps → stabler bias). Result is stated plainly via the existing
  pattern-specific feedback strings.
- **D-24 [Touch-Modell-Visualisierung] touch-model visualisation:** pure `OffsetModel.spreadFor(id)` (mean offset + per-axis std dev);
  `AdaptKeyboardView.showTouchModel` overlay draws a translucent spread ellipse + a strike-point dot over
  each trained char key. New `TouchModelActivity` (+ layout, manifest, strings) hosts a keyboard with the
  overlay over the persisted model; reachable from a new settings entry (Kalibrierung category) and as the
  calibration result (the feedback dialog's neutral button → visualisation, or → D-09 export when recording).

### Round-3 popup rework: D-22 punctuation split + D-23 vertical popup (v0.7.11)
- **D-22 [Komma-Popup: Satzzeichen-Satz]:** the full-stop key now carries only the sentence terminators (`KeyboardLayout.PERIOD_ALTERNATIVES`
  = `. ! ?`); the comma key carries the clause punctuation (`COMMA_ALTERNATIVES` = `, ; : - _ /`). Index 0 of
  each is the key's own char (the primary). Both Latin and Greek layouts.
- **D-23 [Vertikales Popup] vertical popup:** replaced the horizontal `LongPressPopup` with pure `VerticalLongPressPopup`
  (y→index). The popup now draws the primary (index 0) as a cell offset at the top-left (pre-selected) and
  the secondaries stacked in a column directly above the finger, bottom-to-top (so on the period key `!` is
  directly above the finger and `?` above it; on the comma key `,` is the top-left default and `; : - _ /`
  run bottom-to-top). Selection follows the finger's vertical position (`updatePopupSelection(event.y)`); a
  single-alternative key (umlaut/AltGr) shows one preview cell above the key. Cells are clamped into the view.

### Round-3 bugs + quality: D-27 / D-05-06 / D-25-26 / D-29 / D-28 (v0.7.10)
- **D-27 [Leertasten-Oberkante (Bug)] space-bar top edge (bug):** `resolveKey` now short-circuits to SPACE when the raw point is inside
  the space-bar rect, so the offset model can't pull a clear space tap up to c/v. T-05 flagging unchanged.
- **D-05/D-06 [Tastenton + Haptik] sound + haptics (bug):** the toggles were silenced by the system touch-sound/vibration
  settings. Now authoritative: sound via a short `ToneGenerator` click, haptic via the `Vibrator` directly
  (added the `VIBRATE` permission — normal, non-privacy; the no-INTERNET/no-storage guarantee is unchanged).
  ToneGenerator released in `onDetachedFromWindow`.
- **D-25 [Textfarben-Bug] text colour / D-26 mid-word bug:** the recognised-word highlight is now a `ForegroundColorSpan`
  (colours the text, not the background); default colour reverted to a readable medium green `#2E7D32`.
  `shouldHighlightComposing` skips the colour when a letter follows the cursor (mid-word edit), so the two
  correction characters are no longer coloured.
- **D-29 [Satzzeichen frisst Vorschlags-Leerzeichen] punctuation eats accepted-suggestion space:** accepting a suggestion arms `pendingSuggestionSpace`;
  the immediately following sentence/clause punctuation (`SPACE_EATING_PUNCTUATION` = `.,!?;:)`) deletes the
  auto-added trailing space. One-shot — cleared as soon as a letter is typed or on a new field; spaces
  before typed punctuation are never stripped in general.
- **D-28 [Nachbar-+Distanz-2-Korrektur] proximity + distance-2 correction:** new pure `suggestion/KeyboardProximity` (QWERTZ adjacency map)
  + `EditDistance.weightedDistance` (weighted Levenshtein). The provider's fuzzy/autocorrect matching now
  accepts a candidate up to a total cost of 2, where a neighbouring-key substitution costs 1 and any other
  sub / indel costs 2 — so `komplezz`→`komplett` (two adjacent z→t slips) is caught, while two unrelated
  edits are rejected. Distance-1 behaviour is unchanged. **Works without the LLM** (the answer to the user's
  question: tier-3 adds context prediction on top, but typo correction must and does work offline).

### Round-2 slice 2: D-04 / D-14 / C-04 / D-21 / D-07 / A-07 (v0.7.9)
- **D-04 [Tasten-Press-Feedback (Aufblitzen)] flash (shortened again):** `flashDurationMs` 80→45→**28 ms** (Gboard-like; §14 D-28 still flagged
  it as too slow after 45, so this round goes to 28 — device-tune further if needed).
- **D-14 [In-Tastatur-Langdruck-Feedback] in-keyboard long-press feedback:** the long-press popup now shows for **single-alternative** keys
  too (umlauts, ß, AltGr, Greek tonos) — a one-cell preview bubble that confirms the press and commits on
  release, Gboard-style. `AdaptKeyboardView.popupAlternativesFor(key)` = `key.alternatives` else the single
  `key.hint`; `openPopup(key, alternatives)`; only a key with no secondary (the ?123 key) falls back to the
  listener action. (The vertical layout + punctuation reorg is the separate §14 D-22/D-23, not this.)
- **C-04 defaults:** recognised-word highlight now defaults **on** (`SettingsStore` default + pref
  `c04_highlight_enabled` true), default colour a lighter green `#FF81C784` (`SuggestionConfig.DEFAULT_
  HIGHLIGHT_COLOR`, arrays green preset, pref default). NB §14 D-25 supersedes this to colour the *text*
  not the background — next round.
- **D-21 [Tasten-Zellenabstand] key cell padding:** `gapPx` 3→**5 dp** between keys.
- **D-07 [Beschleunigendes Backspace-Halten] faster backspace hold:** `BackspaceRepeat` tuned — INITIAL 400→260, START 200→120, MIN 45→28,
  ACCEL 0.82→0.78. (The word-mode "stops before the line's last word" report still needs device repro.)
- **A-07 split-undo:** a backspace immediately after an A-05 retroactive split now rejoins the two words
  into the originally typed token — `applySplit` takes the typed token and arms the existing
  `undoTyped/undoCommitted/undoDelimiter` state (commits `left␣right`, undo restores `typed`). Merge (A-06)
  undo is still not wired (needs to re-insert the removed space).

### Round-2 slice: K-01 inset / D-11-D-12 / D-15 / D-19-D-20 (v0.7.8)
- **K-01 calibration inset (blocker fixed):** `CalibrationActivity` now applies the bottom
  navigation/gesture inset to its root (`ViewCompat.setOnApplyWindowInsetsListener`, bottom only — the
  AppCompat ActionBar handles the top), so the embedded keyboard sits above the gesture pill and
  calibration is usable. Layout root got an id (`calibration_root`).
- **D-11/D-12 [Frühere + Fuzzy-Vorschläge] earlier + fuzzy suggestions:** `DictionarySuggestionProvider.suggestionsFor` now merges
  prefix completions (shown from the 1st letter) with **fuzzy neighbours** (from the 3rd letter): single
  edit / umlaut-folded matches via the new pure `suggestion/Umlaut.fold` (ä→a, ö→o, ü→u, ß→ss) + the
  existing bounded `correctionCandidates`. So a valid-but-wrong "mut" still offers "mit", "grun"→"grün",
  "defaukt"→"Default". `autocorrectFor` is likewise umlaut-aware now. (Note: a junk-in-dict word being
  highlighted as "known" — the "Defaukt was green" report — is a data issue tied to C-04, not fixed here;
  the constructive part, offering "Default", is.)
- **D-15 [Feststell-Taste (Caps Lock)] Caps Lock:** double-tap Shift (within `DOUBLE_TAP_SHIFT_MS`=300) engages a persistent
  `AdaptKeyboardView.capsLock`; a further Shift press releases it. The Shift key shows "⇪" while locked,
  letters render/commit uppercase (`isUpperArmed()` = shifted || capsLock), `consumeShift` leaves capsLock
  intact, and a new field resets it.
- **D-19/D-20 [Seitenwechsel-Wisch] swipes:** a full-field horizontal swipe now cycles the surface/page
  (letters → symbols-1 → symbols-2, wrapping) via new `GestureAction.SWITCH_SURFACE_NEXT/PREV`,
  `KeyGesture.surfaceSwipe`, pure `PanelNavigation.swipePage`, and service `applySwipePage` — separate from
  the space-bar language swipe (G-01) and the backspace word-delete (G-02). D-20: the view now uses
  per-gesture thresholds (`resolveSwipe`): the small `spaceSwipeThresholdPx`=28dp only for the space-bar
  language swipe, the larger `fieldSwipeThresholdPx`=64dp for dismiss-down / surface-swipe / word-delete, so
  a faint down-swipe no longer hides the keyboard.

### Device-feedback batch D-01 / D-02 / D-05 / D-06 / D-09 (v0.7.7)
- **D-01/D-02 [Langdruck-Popup mit Alternativen] multi-alternative long-press popup:** `Key` gained `alternatives: List<String>`; a key with
  **≥2** alternatives opens a Gboard-style popup on long-press (finger slides to select, release commits),
  while ≤1 keeps the immediate-apply behaviour (umlauts, ß, Greek tonos). The full-stop key carries
  `KeyboardLayout.PERIOD_ALTERNATIVES` = `. ! ? , ; : - _ /` (D-02, full stop pre-selected = index 0),
  shared by `GreekLayout`. Pure `keyboard/LongPressPopup.selectedIndex(pointerX, popupLeft, cellWidth,
  count)` (unit-tested) does the x→cell maths; the view (`AdaptKeyboardView`) owns the popup state, draws
  it above the key (clamped into view bounds, cells shrink if the row is too wide), tracks ACTION_MOVE to
  re-highlight and commits on ACTION_UP via a new `OnLongPressPopupListener`. `hasLongPressAction` now also
  true for `alternatives.size >= 2`; `scheduleLongPress` branches popup-vs-single. Service:
  `handleLongPressAlternative` → shared `commitLongPressSymbol` (letter → append into word, else
  finalise+commit like a delimiter) — the old single-secondary `handleLongPress` CHAR path was refactored
  to reuse it.
- **D-05/D-06 [Tastenton + Haptik] optional key sound + haptics (default off):** two settings (`d05_key_sound`, `d06_key_haptics`)
  through `RawSettings`/`AdaptSettings`/`SettingsMapper`/`SettingsStore` + a new "Tasten-Rückmeldung"
  preference category (two switches). The view holds `soundEnabled`/`hapticsEnabled` (pushed in
  `applySettings`) and fires on ACTION_DOWN: `AudioManager.playSoundEffect(FX_KEYPRESS_STANDARD)` (lazy
  AudioManager) and `performHapticFeedback(KEYBOARD_TAP)`. **No VIBRATE permission** — `performHapticFeedback`
  routes through the window system, preserving the minimal-permission stance (dropped the deprecated
  `FLAG_IGNORE_GLOBAL_SETTING` to stay warning-free).
- **D-09 [Roh-Tipp-Aufzeichnung (Diagnose)] raw-tap recording (opt-in diagnostic):** setting `d09_record_raw_taps` (default off, in the
  Kalibrierung category). Pure `touch/RawTapRecorder` + `RawTap` (unit-tested): collects
  expected-char/resolved-key/key-centre/contact-point per tap, exposes per-axis deviation, serialises to a
  TSV table (locale-independent 2-decimal coords). New view `OnRawTapListener` fires at ACTION_DOWN with the
  raw point + resolved key centre; `CalibrationActivity` (when enabled) pairs each with the sentence's
  expected char and, on finish, offers a neutral "Tipp-Daten exportieren" dialog button that shares the TSV
  as `ACTION_SEND` text (no storage permission needed). Lets an uncalibrated finger's systematic offset be
  analysed offline.
- **Device-only verification:** popup rendering/geometry + finger-tracking, the punctuation set, the
  sound/haptic feel, and the D-09 export flow all need a pass on the Pixel 9a. Pure cores (`LongPressPopup`,
  `RawTapRecorder`, the settings mapping) are JVM-unit-tested; the view/activity glue is Android-only.

### Device-feedback batch D-03 / D-04 / D-07 / D-10 (v0.7.6)
- **D-03 [Leertaste zeigt die Sprache] space bar shows the language:** `AdaptKeyboardView.spaceLabel` (a view property, drawn for
  `KeyCode.SPACE` in `labelFor`, so it survives layout rebuilds); the service pushes the current input
  language's label via `updateSpaceLabel()` → `languageLabel(activeLanguage)` ("Deutsch" / "Ελληνικά";
  "English" mapped for completeness but never the active alphabet — English is only auto-detected for
  autocorrect). Called from `onCreateInputView`, `onStartInputView` and `toggleLanguage` (G-01), so the
  label tracks the space-swipe switch. The G-01 toast now reuses `languageLabel`.
- **D-04 [Tasten-Press-Feedback (Aufblitzen)] space bar (and every special key) flashes on press:** root cause was `pressedKeyPaint` using
  `key_background_special` — the *same* colour the special keys already draw at rest, so space/shift/enter
  showed no change when pressed. Added a distinct `key_background_pressed` (#A6C8FF) colour for the pressed
  paint. Plus a **post-release flash** (`flash(key)` / `flashKey` held for `flashDurationMs` = 80 ms via
  the existing handler) so even a sub-frame quick tap is visibly acknowledged; `onDraw` highlights
  `pressedKey || flashKey`; `cancelFlash()` on the next ACTION_DOWN. Flash fires on the tap-emit path only
  (not on swipe/long-press).
- **D-07 [Beschleunigendes Backspace-Halten] accelerating backspace-on-hold:** pure `keyboard/BackspaceRepeat` (unit-tested, 6 tests):
  `INITIAL_DELAY_MS` = 400 before the first repeat, `nextDelayMs(step)` geometric decay from
  `START_DELAY_MS` 200 → floor `MIN_DELAY_MS` 45 (factor 0.82), and `deletesWord(charsDeleted)` switches to
  word-wise once `WORD_MODE_AFTER_CHARS` = 18 chars (~3 words) have gone. The view owns the timer
  (`scheduleBackspaceRepeat` on ACTION_DOWN of `KeyCode.DELETE`, cancelled on UP/CANCEL/move-beyond-slop —
  a move is a G-02 swipe, not a hold) and fires `OnBackspaceRepeatListener.onBackspaceRepeat(step)`;
  `backspaceRepeated` suppresses the would-be single-delete tap on release so a hold never double-counts.
  The service's `handleBackspaceRepeat(step)` resets on step 0, deletes composing chars first, then
  committed text char-wise (via the shared `deleteOneBefore`) and word-wise (via `WordBoundary`) past the
  threshold; `backspaceHeldChars` tracks the count.
- **D-10 [Backspace am Eintragsanfang] backspace at start of entry:** the single-char delete path is now `deleteOneBefore(ic)` — when
  `getTextBeforeCursor(1)` is empty (cursor at the very start of the editable) it sends a real DEL key
  event (`sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)`) so the editor can join with the previous line/entry
  (Google-Keep-style), instead of the old no-op `deleteSurroundingText(1,0)`. Used by both the normal
  backspace and the D-07 repeat. A newline within one field is still a normal in-editable delete (joins
  lines) as before; only a truly empty prefix triggers the DEL fallback.
- **Device-only verification** (this environment cannot run an emulator): the space-bar label rendering,
  the flash timing feel, the backspace acceleration curve / word-switch threshold, and the D-10 DEL
  fallback across real editors (Keep notes, chat apps) all need a pass on the Pixel 9a. `BackspaceRepeat`
  itself is fully JVM-unit-tested; the view/service glue is Android-only.

### Layout (L-)
- L-01 base QWERTZ; L-02/L-04 configurable key proportions (`keyboard/KeyProportions`,
  backspace surcharge taken from third-row neighbours, narrower space / wider comma·period);
  L-06 persistent number row (toggle).
- L-05/L-06 long-press secondary symbols ACTIVE: primary char emitted on `ACTION_UP`
  so a long-press past the system timeout can emit the secondary; `KeyboardLayout.longPressSymbol`.

### Touch & learning (T-)
- T-01 `ACTION_DOWN` is the canonical tap point.
- T-03 personal offset model (`touch/OffsetModel`): per-key 2D Welford Gaussian of
  `touch − centre` deviations, warm-up → geometry fallback, offset capped to key size;
  `cappedMeanOffset`; persisted via `touch/OffsetStore` (SharedPreferences JSON).
  Also tracks a per-key mean contact area (`MotionEvent.getSize()`, only when > 0).
- T-04 typing-pattern detection (info-only, no functional effect): pure
  `touch/TypingPattern` enum + `touch/TypingPatternClassifier` (over normalised
  `KeySample`s: lateral bias / left-right asymmetry → index finger; low lateral +
  large contact area + vertically centred → thumb; needs area evidence, else UNKNOWN;
  < 40 taps → UNKNOWN) + `touch/TypingPatternAnalysis` (OffsetModel + geometry → samples).
  Service re-derives and persists the detected pattern after each model save; shown in
  Settings with a manual override (override stored, no consumer yet since info-only).
- T-05 space/letter ambiguity bands (`touch/AmbiguityBands`): lower edge band of
  c/v/b/n/m → SPACE_AMBIGUOUS; upper edge band of space → LETTER_AMBIGUOUS with nearest
  letter inferred; band depth scales with C-01 and is refined by the offset model.

### Suggestions (S-)
- S-01..S-06 suggestion bar: `suggestion/SuggestionController` (pure policy: sort+cap,
  drop verbatim-of-input, position stabilisation, re-sort on pause, pinned verbatim chip),
  `suggestion/SuggestionConfig` (C-02/C-03/C-04, validated), `SuggestionProvider` interface,
  `suggestion/SuggestionBarView` (scrollable chips via `onCreateCandidatesView`).

### Dictionary & autocorrect (A-, B-)
- Dictionary infrastructure: `dictionary/DictionaryStore` (`InMemoryDictionaryStore` pure +
  `SqliteDictionaryStore`: words / bigrams / blacklist tables, umlaut-safe lowercase key,
  survives updates A-04). `dictionary/DictionarySuggestionProvider` = tier-1 (prefix
  completion ranked by unigram freq + bigram bonus, A-01 known-words-never-autocorrected,
  A-04 blacklist filtering, single-edit autocorrect via `suggestion/EditDistance`).
- Autocorrect applied on delimiter; A-07 post-commit undo (one-keystroke armed backspace).
- Capitalisation §6 (`capitalisation/CapitalisationEngine`): explicit input wins,
  editor `CapsMode`, sentence start, proper/pure nouns, ambiguous nouns left as-is,
  B-02 post-hyphen lowercasing. B-01 hyphen as segment separator.
- A-05/A-06 retroactive split/merge (`dictionary/TokenRepair` over DictionaryStore):
  A-05 split a flagged char or insert a missed space (each half a known word, A-01 protected);
  A-06 prepend an inferred letter and merge when the candidate is known or the bigram is strong.

### Capitalisation shift behaviour (C-07, G-05)
- C-07 shift-grace (`capitalisation/ShiftGrace`): auto-arms Shift at word start for field
  mandates, guards a "surprising" mid-sentence arm against an immediate disarming Shift press
  for `shiftGraceWindowMs`; a press accepted after the window neutralises the field mandate
  for that token (linguistic noun/proper/sentence rules still apply).
- G-05 retroactive capitalisation at word end (`capitalisation/WordEndShift`): first-char
  case flip + next-key resolution table; a kept toggle / camelCase locks the token so the
  commit bypasses autocorrect + §6 + token-repair.

### Gestures (G-)
- G-01..G-05 complete (`gesture/` package). Swipe G-01/G-02/G-03 (`SwipeGesture`,
  `KeyGesture`, `WordBoundary`): G-02 delete whole word, G-03 dismiss keyboard,
  G-01 language switch recognised + consumed but a documented no-op stub (needs A-03 /
  a 2nd-language dictionary). G-04 drag-to-trash (`DragToTrash`): upward drag on a
  suggestion chip blacklists the word (USER). G-05 see above.

### Settings (C-)
- Settings UI C-01..C-09 (`settings/` package): `AdaptSettings` / `RawSettings` /
  `SettingsMapper` (pure, clamps to §10 ranges before validation), `SettingsStore`
  (reads the default SharedPreferences the androidx.preference screen writes),
  `SettingsActivity` (`PreferenceFragmentCompat` over `res/xml/settings_preferences.xml`).
  C-05 blacklist editor (`BlacklistActivity`), C-08 per-key secondary-symbol editor
  (`settings/LetterHints` pure + `LetterHintsActivity`), C-06 shown disabled (no LLM tier).
  T-04 "Tippmuster" category: read-only detected pattern + manual override.
- `AdaptKeyService` wires everything live; applies settings on input view start and via a
  `OnSharedPreferenceChangeListener`.

### Calibration / onboarding (K-)
- K-01 calibration (skippable): `CalibrationActivity` (settings package) hosts an embedded
  `AdaptKeyboardView` (number row off) whose `onKey` drives a pure `touch/CalibrationSession`
  (sentence index + typed buffer + `advance`) over `touch/CalibrationSentences` (3 ASCII-only German
  pangrams covering a–z; no autocorrect / no suggestion bar). The view's offset model is a dedicated
  `OffsetModel(warmupSamples = Long.MAX_VALUE)` so resolution stays pure-geometry for the whole
  session (each tap trains the physically-hit key). On finish the calibration model is **merged**
  (not replaced) into the persisted one via new pure `OffsetModel.merge` (parallel/Chan Welford
  combine of the per-key sufficient stats; contact-area mean = count-weighted), so a repeat from
  Settings adds to learned data; then T-04 is re-derived + persisted and a pattern-specific feedback
  dialog (§2.1) is shown. Reachable from a "Kalibrierung (K-01)" settings entry (repeatable) and a
  one-time first-launch offer dialog (`k01_calibration_offered` flag in default prefs). Service now
  reloads the offset model in `onStartInputView` (when `!restarting`) so a calibration done while the
  service was resident is adopted (storage is current there — saved on the prior `onFinishInput`).

### §6 sentence-start rules (comma-line C-10 + abbreviations/enumerators)
- Two new §6 capitalisation rules, replacing the old `endsAtSentenceBoundary` heuristic with a pure,
  unit-tested `capitalisation/SentenceBoundary.isSentenceStart(before, suppressAfterCommaLine)`:
  - **No auto-capital after a comma-terminated line (C-10, default on):** the content line following a
    line whose last non-whitespace char is a comma is not a sentence start — covers the German e-mail
    salutation (`Hallo Max Mustermann,` ⏎⏎ `danke …` → "danke" lower-case). Blank lines between are
    skipped (they are part of the trailing-whitespace run). Bound to a boolean setting C-10.
  - **No sentence start after a known abbreviation or enumerator:** a period ending `usw.`/`Nr.`/`z.B.`
    (pure `capitalisation/Abbreviations`, a curated German set, case-insensitive) or an enumerator
    `1.`/`10.` (regex) is not a sentence terminator, so the next word keeps its case.
- **Behaviour change (documented in the spec too):** a **line start now counts as a sentence start**
  (a deliberate newline capitalises the next word, like common mobile keyboards) — this is what makes
  the comma exception meaningful. Previously only `.`/`!`/`?`+whitespace triggered a sentence start.
  Preserved: a `.` with no following whitespace is still not a boundary.
- Settings plumbing: C-10 added through `AdaptSettings` / `RawSettings` / `SettingsMapper` /
  `SettingsStore` (`c10_comma_line_not_sentence_start`, default true) + a `SwitchPreferenceCompat` in
  the Großschreibung category. Service reads `settings.commaLineNotSentenceStart` in
  `captureTokenContext` and `sentenceStartBefore`.
- Scope note: the abbreviation rule uses a **curated built-in set + enumerator regex**. Spaced forms
  written with an internal space (`z. B.`) — only the space-free `z.B.` is recognised — and
  *user-learned* abbreviations are a later extension (would need an abbreviation flag on dict entries;
  the Wikipedia dicts strip periods so they carry none today).
- 301 unit tests (was 286; +15: `AbbreviationsTest`, `SentenceBoundaryTest`, +1 `SettingsMapperTest`).
  `:app:assembleDebug` green.

### Real multilingual dictionaries (A-03 fully realised: DE / EN / EL)
- Replaces the tiny `SeedData` placeholder with **real, large Wikipedia-derived lexicons** for German,
  English and Greek, and completes A-03: instead of merely *suppressing* German autocorrect on foreign
  text, the keyboard now **switches the whole lexicon per language** — German default, English
  auto-detected, Greek in the G-01 Greek mode — so each language gets its own suggestions, autocorrect
  and capitalisation.
- **Data / licence (user decision):** built from **Wikipedia** (DE/EN/EL `pages-articles` dumps),
  licence **CC-BY-SA 4.0**. The user is putting the whole app under GPL and confirmed CC-BY-SA is fine
  because the ShareAlike obligation lands only on the *data files* (which ship in the repo + APK), not
  the code; a root `CREDITS.md` records the attribution. (Chosen over CC-BY Tatoeba, which had too
  little Greek; Leipzig Corpora — ideal CC-BY — was unreachable from this environment.)
- **Builder** (throwaway dev tool, not shipped): `scratchpad/build_dict.py` streams each bz2 dump,
  decompresses incrementally and STOPS after ~500 MB decompressed (so only ~150 MB is actually
  downloaded per language, not the 0.6–25 GB full dumps), crudely strips wikitext, tokenises with
  sentence-initial tracking, and emits per language `dict_<code>.tsv` (`word\tfreq\tPOS`, top 120k) +
  `bigram_<code>.tsv` (`prev\tword\tcount`, top 80k). Assets total ~12 MB; APK ~11 MB.
- **POS from casing (no external POS lexicon):** part-of-speech is derived from *casing statistics in
  running (non-sentence-initial) text* — German: a word mostly capitalised mid-sentence → `NOUN`, mixed
  → ambiguous `{NOUN, OTHER}`; English/Greek: almost-always-capitalised → `PROPER_NOUN`, else `OTHER`.
  This drives §6 exactly right per language (German capitalises common nouns, English/Greek only proper
  nouns + sentence start) with zero extra data. Canonical surface case = most frequent non-initial form
  (so `Haus`/`Berlin` come out capitalised, `das` lower-case). Verified: DE top words + `Jahr/Stadt/
  Deutschland` as NOUN; EN `United/American/British` as PROPER_NOUN; EL function words + `Ελλάδα/Αθήνα`.
- **Kotlin — minimal-interface approach:** the `DictionaryStore` interface is UNCHANGED; instead there
  are **three single-language `SqliteDictionaryStore`s** (new optional `databaseName` ctor param →
  `adaptkey_dictionary_<code>.db`) plus a per-language provider + capitalisation engine. Pure, tested
  `dictionary/DictionaryAssetParser` (word/bigram TSV → `WordEntry`/`Bigram`, `\r`-tolerant, skips
  junk). `SqliteDictionaryStore.bulkImport(words, bigrams)` does the first-run seed in one transaction.
  Android-only `dictionary/DictionaryLoader` builds the three stores and seeds each from its asset when
  empty (German falls back to `SeedData` if its asset is missing).
- **Service routing:** `stores`/`providers`/`engines` maps keyed by `Language`; the active
  `provider`/`capitalisation`/`dictionaryStore` fields are re-pointed per token by
  `selectActiveDictionary(context)` → `resolveDict`: Greek mode → EL; else `isForeign` false → DE;
  confidently English → EN; confidently other-foreign (e.g. French, no lexicon) → DE store but
  autocorrect suppressed + no suggestions. Applied in `finalizeAndCommit` and `refreshSuggestions`
  (the old `germanAutocorrectSuppressed` gate is gone). `LANGUAGE_WINDOW = 5` trailing words.
- **First-run ANR avoided:** importing ~0.5M rows into SQLite on the IMS main thread would ANR, so
  `onCreate` installs instant empty `InMemoryDictionaryStore`s and `loadDictionariesAsync()` loads the
  real SQLite stores on a background thread, swapping them in on the main thread via `installStores`.
  Until the (first-run-only) import finishes there are simply no suggestions — graceful.
- 286 unit tests (was 279; +7 `DictionaryAssetParserTest`). The Greek-input package's earlier
  "Greek committed raw / no Greek dictionary" note is now SUPERSEDED — Greek has a real lexicon and its
  own suggestions/autocorrect. `:app:assembleDebug` green; all six dict assets packaged.

### Emoji / symbol panel (L-03)
- The bottom-row combined key (`KeyCode.SYMBOL`, label 😊, corner hint "123") now does two things:
  tap opens the emoji panel; long-press **or** an upward swipe switches to the numeric/symbol layer.
  Downward swipe still dismisses the keyboard from anywhere (G-03) — no collision, since it's the
  opposite `SwipeDirection` in the same `KeyGesture.resolve` dispatch.
- Pure layer/panel state: `keyboard/InputSurface` (LETTERS/SYMBOLS/EMOJI) + `keyboard/PanelNavigation`
  (tap-transition table + long-press/swipe-up → SYMBOLS, both unit-tested).
- Pure `keyboard/SymbolLayout`: 2-page `?123` keymap mirroring the letter layout's row shape/weights
  (`KeyProportions` reused unchanged) — digits row + 10 symbols + page-toggle (`KeyCode.SYMBOL_PAGE`,
  `SymbolLayout.togglePage`) + backspace + `KeyCode.LETTERS` ("ABC", returns to letters) + comma/space/
  period/enter. `AdaptKeyboardView` gained `surface`/`symbolPage` vars that pick `KeyboardLayout.rows`
  vs. `SymbolLayout.rows` in `rebuildRows()`.
- `AdaptKeyboardView.OnLongPressListener` signature changed from `(symbol: String)` to `(key: Key)` so
  the service can dispatch by `key.code` (CHAR → commit `key.hint` as before; SYMBOL → switch layer).
  New `KeyboardLayout.hasLongPressAction(key)` (CHAR-with-hint, or SYMBOL) replaces the old
  hint-presence check for scheduling; `longPressSymbol` is untouched (still CHAR-only, still used by
  the service for the actual text to commit).
- Emoji dataset: **asset-based** (user chose the larger option over a hardcoded short list) —
  `app/src/main/assets/emoji_dataset.tsv`, 507 curated well-established single-codepoint emoji across
  7 categories (`emoji/EmojiCategory`), one `<CATEGORY>\t<emoji>` line each. Pure
  `emoji/EmojiDatasetParser` (Android-free, unit-tested: unknown categories / blank / malformed lines
  are skipped, never crash) + `emoji/EmojiDataset` (`Map<EmojiCategory, List<String>>`) are parsed from
  raw text handed in by the Android-only `emoji/EmojiDatasetLoader` (`context.assets.open`, falls back
  to `EmojiDataset.EMPTY` on any failure). Validated at authoring time with a PowerShell pass
  (`StringInfo.GetTextElementEnumerator` per entry = exactly one grapheme cluster; no cross-category
  dupes) since there is no way to visually render emoji in this environment.
- MRU recents: pure `emoji/RecentEmojis.recordUse(current, emoji, maxSize=30)` (move-to-front, dedup,
  cap; unit-tested), persisted Android-side by `emoji/RecentEmojiStore` (JSON array in
  SharedPreferences, mirrors the existing `OffsetStore` pattern).
- `emoji/EmojiPanelView` (Android-only, thin): `LinearLayout` with a `HorizontalScrollView` tab bar
  (back-to-letters ⌨, recent 🕐, then one tab per category using `EmojiCategory.icon`) over a
  `ScrollView`-wrapped `GridLayout` (7 columns) of emoji cells; selecting an emoji fires
  `OnEmojiSelectedListener`, the tab bar's first button fires `OnBackListener`.
- Service wiring: `onCreateInputView` now returns a `FrameLayout` holding both the `AdaptKeyboardView`
  and the `EmojiPanelView` (panel starts `GONE`); `setSurface(next)` toggles visibility of both, pushes
  `surface`/`symbolPage` into the keyboard view, and resets `symbolPage` to 1 whenever leaving SYMBOLS.
  `commitEmoji(emoji)`: per spec, first `finalizeAndCommit(ic, "")` (finalises any in-progress composing
  token exactly like a delimiter, with an empty delimiter), **then** `ic.commitText(emoji, 1)`, then
  records the MRU use and pushes the updated list back into the panel. `onStartInput` resets
  `surface` to LETTERS for every new field. `CalibrationActivity`'s key switch got a no-op arm for the
  three new `KeyCode`s (irrelevant to calibration).
- 243 unit tests total (was 217; +26: `PanelNavigationTest`, `SymbolLayoutTest`,
  `EmojiDatasetParserTest`, `RecentEmojisTest`, plus additions to `KeyboardLayoutTest`/`KeyGestureTest`).
  `:app:assembleDebug` green, asset confirmed packaged into `app-debug.apk`.

### Language detection (A-03)
- **NOT the spec's literal fastText/ONNX.** After discussing it with the user we deliberately went with
  a **pure-Kotlin character-trigram classifier** instead of a `.ftz` binary + ONNX Runtime. Reasons:
  (1) runs fully offline just like fastText would (privacy identical — the app never needs internet),
  (2) no native dependency / no APK bloat, (3) the whole thing is JVM-unit-testable in the project's
  established style, and (4) the profiles are **transparent, inspectable data derived from open,
  non-Facebook corpora** (the user explicitly distrusts Facebook, even OSS). Same interface, so a real
  model could replace it later. **Honesty caveat recorded in code:** the *plumbing* is unit-tested; the
  *model accuracy* is validated by an evaluation suite over a held-out corpus (a real eval, honestly
  labelled — NOT "unit tests prove the model").
- Languages: **DE, EN, EL (Greek)** + Latin neighbours **FR, ES, IT, NL, PT** (the user writes DE+EN,
  occasional Greek, wife writes Greek often → Greek matters). Greek is decided by **script** (disjoint
  Unicode block) via `language/ScriptDetector.greekFraction` — trivial and bulletproof, no n-gram needed.
- Corpus/profiles: built from the **UDHR** (public domain) via a scratchpad Python builder
  (`scratchpad/build_profiles.py`) that downloads the eight UDHR texts from the `eric-muller/udhr` GitHub
  mirror, does a deterministic 80/20 train/eval split per language, and emits Cavnar-Trenkle profiles
  (top-200 bi+trigrams, rank order) to `app/src/main/assets/language_profiles.tsv` (`<code>\t<ngram>`,
  1600 lines) plus a held-out eval corpus to `app/src/test/resources/language_eval.tsv` (116 sentences).
  The builder is a throwaway dev tool, not shipped; the asset + eval corpus are committed.
- Pure package `language/` (all unit-tested): `Language` enum; `CharNgrams` (normalize + bi/trigram
  counts + ranked profile — **normalization is byte-for-byte identical to the Python builder**, the one
  correctness-critical parity point); `CharNgramProfile` (ngram→rank map); `LanguageProfileParser`
  (`\t`-split, trailing-space-in-ngram significant, `\r`-tolerant, unknown codes skipped); `ScriptDetector`;
  `LanguageClassifier` (Greek script fast-path → out-of-place distance over profiles → argmin; `classify`,
  `classifyRecent(wordWindow)`, and the guard `isForeign`). Android-only `LanguageProfileLoader` (asset →
  parser → classifier; empty-profiles fallback = every result UNKNOWN = guard is a safe no-op).
- **Guard design gotcha (important):** `isForeign` does NOT use the general top-2 confidence — for
  closely-related languages (PT vs ES/IT) that gap is tiny even when German is nowhere close, so a
  confidence gate flagged only ~58% of non-German. Instead `isForeign` measures **German's own margin**:
  fire only when some language wins *and* German's out-of-place distance is ≥ `germanMargin` (0.15)
  worse than the winner's. This is the right question ("is this German?") and is conservative — UNKNOWN
  / borderline → not foreign, so German autocorrect stays on by default and is never wrongly disabled.
- Evaluation (`LanguageDetectionEvaluationTest`, honestly labelled as a **same-domain** UDHR held-out
  split, not open-domain proof): overall argmin accuracy asserted ≥ 0.90 (actual well above), Greek
  100% via the script path, German flagged foreign ≤ 1/15, and ≥ 0.85 of non-German sentences flagged.
- Service wiring: `languageClassifier` loaded in `onCreate` (defaults to the empty/no-op classifier).
  `captureTokenContext` now also stashes `tokenContextBefore`; new `germanAutocorrectSuppressed(typed)` =
  `classifier.isForeign("$tokenContextBefore $typed")`. Applied in **two** spots: `finalizeAndCommit`
  (commit `typed` verbatim instead of the German autocorrect) and `refreshSuggestions` (drop the pending
  autocorrect chip). §6 capitalisation is left as-is — it is driven by German-dictionary POS tags, so a
  foreign word (absent from the dict) is not force-capitalised anyway; noted as an accepted limitation.
- **Scope line the user agreed to:** this session is *detection + German-autocorrect guard only*. Full
  **Greek input** (a Greek layout + Greek dictionary + the real G-01 language switch) is a deliberate
  separate next package; G-01's swipe remains the documented no-op stub for now.
- 270 unit tests total (was 243; +27 across `CharNgramsTest`, `ScriptDetectorTest`,
  `LanguageProfileParserTest`, `LanguageClassifierTest`, `LanguageDetectionEvaluationTest`).
  `:app:assembleDebug` green; `language_profiles.tsv` confirmed packaged into `app-debug.apk`.

### Greek input (G-01 real language switch)
- The G-01 space-bar swipe (left **or** right — both toggle, with only two languages) now really
  switches the input alphabet between **German (Latin QWERTZ)** and **Greek**, replacing the old
  documented no-op stub. A short toast (`Ελληνικά` / `Deutsch`) confirms the switch. `AdaptKeyService`
  holds `activeLanguage` (default German, kept for the service lifetime, re-synced onto the view in
  `onStartInputView`); `toggleLanguage(ic)` finalises any in-progress token in the *current* language
  first, flips `activeLanguage`, and sets `keyboardView.greek`.
- Pure `keyboard/GreekLayout` (unit-tested): the standard modern-Greek touch rows
  (`ςερτυθιοπ` / `ασδφγηξκλ` / `ζχψωβνμ`), with the number row and the whole control/bottom row
  (shift, combined emoji-?123 key, comma/space/period/enter) mirroring `KeyboardLayout` exactly and
  reusing the same `KeyProportions`. So switching alphabets only swaps the letters; emoji, ?123 and all
  gestures work identically in Greek.
- **Accents (tonos):** stressed vowels carry their accented form as the `Key.hint` long-press secondary
  (α→ά, ε→έ, η→ή, ι→ί, ο→ό, υ→ύ, ω→ώ; `GreekLayout.ACCENTS`). Because a hint that is itself a **letter**
  must extend the word rather than delimit it, `handleLongPress` now checks `symbol.all { isLetter() }`:
  letter secondaries go through the new `appendLongPressLetter` (appends into the composing token,
  honours Shift for the upper-case accented form, `TapAmbiguity.NONE` flag), while the existing
  non-letter secondaries (@, €, !, /, …) still commit as a delimiter as before. Diaeresis forms (ϊ, ϋ)
  are deliberately omitted for now — one long-press slot per key, tonos is far more common.
- **Greek was committed raw in that package — NOW SUPERSEDED** by the real multilingual dictionaries
  section above: Greek has its own Wikipedia lexicon, so Greek mode gives Greek suggestions/autocorrect,
  and the `germanAutocorrectSuppressed` gate was replaced by per-language `selectActiveDictionary`.
- The `AdaptKeyboardView` gained a `greek` toggle that picks `GreekLayout.rows` vs `KeyboardLayout.rows`
  in `rebuildRows()` (same shape as the L-03 `surface` switch). `KeyboardLayout.hasLongPressAction` /
  `longPressSymbol` are generic over `Key`, so they work on Greek keys unchanged.
- 279 unit tests (was 270; +9 `GreekLayoutTest`). `:app:assembleDebug` green. Greek keyboard/accent/
  switch View+Service glue is Android-only → instrumented-test backlog.

### Tier-3 mini-LLM orchestration (C-06, §9 — architecture first, real model deferred)

- **User decision (Option A):** built the *pure, fully unit-tested tier-3 orchestration* behind a
  pluggable backend with a **no-op default**, and left the heavy native ONNX Runtime / Gemma-Nano model
  as a documented, optional, instrumented-test follow-on. Rationale (agreed): a real on-device LLM is a
  hundreds-of-MB model + native dep, only instrumented-testable, unobtainable/unverifiable in this
  environment, and clashes with the project's pure-logic style and the earlier A-03 decision to avoid
  ONNX/fastText. The app also stays 100% offline (no runtime download). With the stub backend the whole
  pipeline is **inert** — observable behaviour is byte-for-byte the tier-1-only build.
- **Pure package `prediction/` (all JVM-unit-tested):**
  - `Tier3Provider` (interface: `isAvailable` + `predict(Tier3Request): Tier3Result`) + the inert
    `NoopTier3Provider` (default backend, `isAvailable=false`). This is the seam a real ONNX backend
    slots behind later, unchanged.
  - `Tier3Request` (input, previousWord, **full `sentence`** — A-02: the LLM sees the whole running
    context, not a punctuation-truncated fragment) / `Tier3Result` (`Tier3Suggestion`s +
    optional `CapitalisationProposal`).
  - `Tier1Confidence` — pure rank-margin measure: top score ÷ Σ scores (one dominant candidate → ~1.0,
    many similar → low, empty → 0.0). This is the value the C-06 threshold gates on.
  - `LlmActivationThreshold` — the C-06 setting as an enum LOW/MEDIUM/HIGH carrying the tier-1-confidence
    threshold (0.25/0.50/0.75; default MEDIUM); higher = LLM more eager. `fromKey` is the validation/clamp
    point (unknown/blank/null → MEDIUM).
  - `Tier3Activation.shouldActivate(conf, threshold, available)` — pure gate (available && conf < thr).
  - `SuggestionMerger` — pure tier-1+tier-3 merge: tier-1 scores normalised to [0,1] vs their own max,
    tier-3 confidence added (agreement between tiers floats a word to the top), stable order, capped.
  - `HighCertaintyCapitalisation.forcesUpper(proposal, word, min=0.85)` — the §6 **rule-6 LLM exception**
    reduced to one boolean; only lifts a word to upper-case at high certainty, never lowercases.
  - `AdaptiveLearning.learningSignal(committed, tier3, tier1KnewWord, min=0.6)` — §9 feedback: a confident
    LLM word the n-gram didn't know is returned as a reinforcement signal (else null).
  - `Tier3Orchestrator(provider = NoopTier3Provider)` — composes the above: computes tier-1 confidence,
    gates on C-06, consults the backend when activated, merges, and returns a `Tier3Outcome`
    (suggestions / capitalisation proposal / activated / tier1Confidence / raw tier3). Not activated →
    returns the tier-1 list **unchanged** (same reference), so the no-op path is a true identity.
- **§6 rule-6 hook:** `CapitalisationEngine.capitalise` gained an optional `llmForcesUpper: Boolean = false`
  placed just below proper/pure-noun and above the ambiguous-noun/`else` arms — so it can capitalise an
  otherwise-lowercased ambiguous or unknown word, but the `afterHyphen` (B-02) and sentence-start arms
  short-circuit first, so it never overrides B-02. Default `false` → all existing §6 tests unchanged.
- **C-06 setting plumbing:** `llmActivationThreshold` added through `AdaptSettings` / `RawSettings`
  (`llmThresholdKey: String?`) / `SettingsMapper.toLlmActivationThreshold` (the tested clamp via
  `LlmActivationThreshold.fromKey`) / `SettingsStore` (`c06_llm_threshold`). The previously **disabled**
  C-06 preference is now a real `ListPreference` (Niedrig/Mittel/Hoch → low/medium/high,
  `useSimpleSummaryProvider`, default medium) in the Großschreibung category; the service picks it up via
  the existing `OnSharedPreferenceChangeListener`.
- **Service wiring (thin, inert under the stub):** `AdaptKeyService` holds a `Tier3Orchestrator()` and
  the last token's `lastTier3Result` / `lastCapProposal`. `refreshSuggestions` runs the orchestrator
  (`sentence = "$tokenContextBefore$input"`, A-02) and feeds `outcome.suggestions` to the controller;
  `finalizeAndCommit` passes `HighCertaintyCapitalisation.forcesUpper(...)` into `capitalise` and, after
  `learnWord`, calls `reinforceFromTier3` (the §9 feedback). All three read as identity with the no-op
  backend (empty result, null proposal, no signal). `clearSuggestions` resets the tier-3 token state.
- 345 unit tests (was 301; +44 across `Tier1ConfidenceTest`, `LlmActivationThresholdTest`,
  `Tier3ActivationTest`, `SuggestionMergerTest`, `HighCertaintyCapitalisationTest`, `AdaptiveLearningTest`,
  `NoopTier3ProviderTest`, `Tier3OrchestratorTest`, +3 `CapitalisationEngineTest`, +2 `SettingsMapperTest`).
  `:app:assembleDebug` green.

### Tier-3 real backend — model chosen + ONNX-route groundwork (pure, verified)

- **Model (user endorsed "Apache + ONNX Runtime"):** `HuggingFaceTB/SmolLM2-360M-Instruct` — Apache-2.0
  (clean GPL fit, non-Facebook, non-gated), `LlamaForCausalLM`, vocab 49152, 32 layers, GQA 15/5 heads,
  hidden 960, rope_theta 100000, `tie_word_embeddings`, max_pos 8192. Its HF repo already ships ONNX
  exports, so the Python conversion is **skippable**. Downloaded (curl; net + git-lfs work here) to
  `D:\workspace-ai\models\SmolLM2-360M-Instruct\` — OUTSIDE the app repo, NOT in git/APK:
  `onnx/model_q4f16.onnx` (273 MB, 4-bit + fp16, fp16 KV-cache) + tokenizer/config files.
- **Runtime route decided by availability:** `onnxruntime-genai` is **not on Maven Central** (only plain
  `onnxruntime-android` 1.22.0 + `onnxruntime-extensions-android` 0.13.0 are). So the buildable path is
  **plain ONNX Runtime**, meaning the app owns the tokenizer + the autoregressive decode loop.
- **Confirmed ONNX graph I/O** (`model_q4f16.onnx`): inputs `input_ids`, `attention_mask`,
  `past_key_values.{0..31}.key/value`; outputs `logits`, `present.{0..31}.key/value` (32 layers, GQA
  5 KV-heads, head-dim 64, fp16 KV-cache). No `position_ids` input.
- **Pure ONNX-backend core (`prediction/`, all JVM-unit-tested):**
  - `Tier3Prompt` — continuation prompt = the full running context (A-02), capped to a trailing window.
  - `Tier3ResponseParser` — raw continuation → ranked candidate words (completes the current token, or
    yields next-word predictions); confidence is rank-derived (a scored decode can supply real probs).
  - `Tier3Decoding` — validated per-activation limits (maxNewTokens / numCandidates), tiny by default.
  - `Tier3ModelFiles` — the private model dir needs only the user-provided `model.onnx` (the tokenizer
    is bundled in the APK, see below); presence check over `File` drives `isAvailable`.
  - `VocabJson` — minimal pure parser for a flat `vocab.json` (token→id, JSON string-escape + raw UTF-8).
  - `Tier3TokenizerParser` — assembles a `BpeTokenizer` from `vocab.json` + `merges.txt` text (resolves the
    SmolLM2 special-token ids from the vocab; skips the `#version` header; CRLF-tolerant). Pure/testable;
    the Android layer only reads the files and calls it.
- **Pure byte-level BPE tokenizer (`prediction/onnx/`, user chose hand-rolled Kotlin over a native lib):**
  - `ByteLevel` — the reversible GPT-2 byte↔char mapping.
  - `BpeTokenizer` — full SmolLM2/GPT-2 pipeline: `individual_digits` split, the GPT-2 pre-tokenisation
    regex (`UNICODE_CHARACTER_CLASS`), byte-level encoding, rank-ordered merges, special-token isolation;
    `encode`/`decode` over plain vocab + merges + specials (the Android loader supplies these from
    `tokenizer.json`).
  - **Parity is VERIFIED, not deferred:** `BpeTokenizerParityTest` checks the Kotlin tokenizer against
    golden `text→ids` vectors generated by the real HF `tokenizers` (0.23.1, works on the machine's
    Python 3.14) for the actual SmolLM2 vocabulary — German umlauts, Greek, digits, punctuation,
    newlines, leading spaces all match **byte-for-byte**, and decode round-trips. The vocab/merges/golden
    data live under `src/test/resources/tokenizer/` (test-only, ~1.2 MB, not in the APK); generator is
    `scratchpad/gen_tokenizer_golden.py` (dev-only).
- **Bundled tokenizer + model-import UX (browser + SAF, user choice):** `vocab.json` + `merges.txt`
  (~1.3 MB, Apache-2.0) are bundled in `assets/tier3/` (CREDITS updated), so the user imports **only** the
  single 273 MB `model.onnx`. Delivery needs **no permissions**: the app has no `INTERNET` (so it is
  *provably* offline — verifiable in the manifest) and no storage permission. `Tier3ModelActivity`
  (settings → Großschreibung category) delegates the download to the browser (`ACTION_VIEW` to the model's
  public HF URL) and imports the picked file via SAF (`ACTION_OPEN_DOCUMENT`), copying it off the UI thread
  through the pure, unit-tested `Tier3ModelInstaller` (atomic temp `.part` + rename → an interrupted import
  never looks complete) into the app-private `Tier3ModelStorage.modelDir` (`filesDir/tier3-model`).
  Android glue (`Tier3ModelActivity`, `Tier3ModelStorage`) is compile-verified / instrumented-test territory.
- 392 unit tests (was 345; +19 pure core; +12 tokenizer; +11 loader; +6 `Tier3ModelInstallerTest`,
  `Tier3ModelFilesTest` retargeted to the single-file layout). `:app:assembleDebug` green; tier3 assets
  confirmed in `app-debug.apk`.

### Tier-3 inference runtime — WIRED (compile-verified; device-verification pending)

- **Dependency:** `onnxruntime-android` 1.22.0. `abiFilters` restricted to `arm64-v8a` + `armeabi-v7a`
  (drops the emulator-only x86/x86_64 native libs; debug APK 87 MB → 43 MB). Tier-3 therefore needs an
  **arm device**, not an x86_64 emulator, to test.
- **`Fp16`** (pure, unit-tested): IEEE-754 half→float, for reading the fp16 logits (subnormal/inf/NaN
  covered) — extracted so it is JVM-testable without the ONNX dependency.
- **`OnnxCausalLmSession`** (Android, ONNX Runtime): greedy autoregressive decode loop against the
  confirmed I/O (`input_ids`/`attention_mask`/`past_key_values.{0..31}.key/value` → `logits`/`present.*`).
  Key trick: the fp16 KV cache is only **shuttled** (`present.*` fed straight back as `past_key_values.*`
  via the retained `OrtSession.Result`), never read/converted; only the last-position logits are read
  (fp16→float) for the argmax. Empty initial past = fp16 tensors of shape `[1,5,0,64]`.
- **`Tier3TokenizerLoader`** (Android): reads the bundled `assets/tier3/` files → the pure
  `Tier3TokenizerParser`.
- **`OnnxTier3Provider`**: prompt → tokenize → `generate` → decode → `Tier3ResponseParser`; stop tokens =
  `<|endoftext|>`/`<|im_end|>`. `createIfAvailable` returns null when no model is installed.
- **Service wiring:** `loadTier3ProviderAsync` builds the provider off-thread (heavy session init) and
  swaps in a `Tier3Orchestrator(provider)`. When a real backend is active, `refreshSuggestions` shows the
  tier-1 suggestions immediately and runs tier-3 on a **single-thread executor** (`OrtSession.run` is not
  concurrent-safe) with a volatile sequence guard (skip stale tokens; discard late results). Reconciled on
  `onStartInputView` (picks up an import / drops on removal), executor + provider closed on `onDestroy`.
- **NB device-only:** the decode loop / session / tensor lifecycle / fp16 read are **compile-checked only**
  (no emulator/ONNX runtime here). Runtime correctness — and per-token latency/battery — must be validated
  on a real arm device; iterate on device logs. Also to tune on device: whether greedy is enough, prompt
  windowing, and whether the single big-model latency is acceptable per activation.

## Testing gaps

- Android-only layers (Activity / View / Service / `SqliteDictionaryStore` DAO /
  `SettingsStore` IO) still lack instrumented tests. Notably untested glue:
  the T-05/A-05/A-06 service wiring (flag retention, merge/split `InputConnection` surgery),
  the swipe/drag/word-end-shift View+Service glue, the T-04 View/Service glue
  (`event.size` capture, `charKeyGeometry`, `persistTypingPattern`), and the K-01 `CalibrationActivity`
  glue (key→session driving, merge-on-finish, feedback dialog) + the service offset-model reload.
  L-03 adds: `EmojiPanelView` (tab selection, grid population, back/emoji click wiring),
  `EmojiDatasetLoader` (asset read/fallback), `RecentEmojiStore` (JSON persistence) and the service's
  container/`setSurface` visibility toggling. A-03 adds: `LanguageProfileLoader` (asset read) and the
  service's per-language `selectActiveDictionary` routing (the pure classifier itself is fully
  JVM-tested + evaluated). Real-dictionaries adds: `DictionaryLoader` (3-store build + first-run asset
  import), `SqliteDictionaryStore.bulkImport` (transaction), and the async `loadDictionariesAsync` /
  `installStores` swap (background import → main-thread install); the pure `DictionaryAssetParser` is
  unit-tested. Tier-3 adds: the `AdaptKeyService` orchestrator glue (`refreshSuggestions` merge,
  `finalizeAndCommit` §6 rule-6 hook + `reinforceFromTier3`, `lastTier3Result`/`lastCapProposal`
  lifecycle) — inert with the no-op backend, so nothing observable to test until a real backend lands;
  the whole `prediction/` package is fully JVM-unit-tested.

## Notes / gotchas

- **UI strings - which languages (D-478; this REPLACES the old habit of writing "DE/EN/EL", which predates the**
  **language packs and must not be followed any more).** Every user-visible string is defined in English
  (`app/src/main/res/values/strings.xml`, the reference and the fallback) **and in every `values-xx/strings.xml`**
  - one translation directory per language the app supports: English (default), German and Greek (maintained)
  plus one for every other language pack in `LanguagePackCatalog` / the `Language` enum. Filipino uses
  `values-fil` although the pack code is `tl` (Android resolves the system locale `fil`, not `tl`). All
  translations other than de/el/en are **draft translations written by Claude** - the user decided this
  explicitly (2026-09-20): drafts are good enough, a community that has grown will report problems, and his wife
  is deliberately *not* to be asked to review Greek or anything else. When adding or changing a string, add it
  to **all** locale files in the same change. `UiLocaleConsistencyTest` fails on a missing or extra name or a
  changed format placeholder, and requires `res/xml/locales_config.xml` (the Android 13+ per-app language list)
  to name English plus exactly the translation directories. Do not translate `app_name`/`ime_name`, code
  identifiers or licence names; keep `%1$s`-style placeholders and `\n` escapes exactly; a literal
  apostrophe in a value is written `\'` in the XML. The UI language follows the system locale and is
  independent of which input-language packs are installed - packs never carry UI strings (see spec N-01).

- JUnit 5 (Jupiter). For `assertThrows`, import `org.junit.jupiter.api.Assertions.assertThrows`
  and use the `(Class, executable)` form, or Kotlin picks the reified overload and fails to compile.
- Contact area comes from `MotionEvent.getSize()` (Float); Float→Double rounding means
  contact-area test tolerances are ~1e-6, not 1e-9.
- Kotlin style: same-line braces, no spaces inside parentheses, 4-space indent,
  stdlib `require()` / `use {}` (not INFOLOG Commons), KDoc on non-trivial public/protected API.
- Minimal diff; do not reformat unrelated code; no unused imports / Kotlin warnings.
- A-03 parity gotcha: `language/CharNgrams.normalize` MUST stay byte-for-byte identical to the Python
  profile builder (`scratchpad/build_profiles.py`), else runtime n-grams won't line up with the stored
  profiles and accuracy collapses. The evaluation test doubles as a cross-check of that parity.
- Python on this machine: `/c/Program Files/Python314/python` (the `python3`/`python` aliases are the
  broken Windows-Store stubs). Git-Bash path conversion mangles `/c/...` args unless you leave it on —
  don't set `MSYS_NO_PATHCONV=1`, it made Python prepend the wrong drive.