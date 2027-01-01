# AdaptKey — Implementation Progress

Living status of the AdaptKey IME implementation, kept next to
[`AdaptKey-Spec.md`](AdaptKey-Spec.md) (the current, crystallised feature set) and
[`AdaptKey-History.md`](AdaptKey-History.md) (the append-only device-feedback/design-decision journal).
Requirement IDs (`L-`/`T-`/`G-`/`S-`/`A-`/`B-`/`C-`/`K-`, plus the newer `E-`/`U-`/`P-`/`W-`/`R-`/`V-`/`N-`/`X-`
domains) refer to the spec. Every `D-xxx` topic also carries a short label - the
decoder table is [`AdaptKey-Topics.md`](AdaptKey-Topics.md); a topic is cited as `D-xxx (Short Label)`.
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
- **D-223 [assembleRelease as the Default]: `:app:assembleRelease` is now the default build target** (was `:app:assembleDebug` through D-222) -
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
- **2026-12-17: v1.5.46 (`versionCode` 731) released by RELEASE RECIPE** - the entire arc since v1.4.20
  in one step (§626-§694: the feature tips, the chip-casing and keyboard rounds, the six nielstron PRs
  plus the perf-review merges, the mini-LLM's full Qwen3/llama.cpp migration with the ONNX era's end,
  the casus-engine role pivot, the time-completion chips and the D-658 feature-overview refresh;
  versions 1.4.25-1.5.45 ride along untagged, untagged-intermediate precedent). Tag `v1.5.46` (annotated,
  "AdaptKey 1.5.46") on `d7a4bb5a`, the books' English-short-label docs commit after the round's bump.
  Fresh origin clone at the tag (`build/release-v1.5.46/`, keystore copied in and removed afterwards),
  `--no-build-cache --no-configuration-cache`; APK sha256 ad27ea30...bee4a, 16,898,433 bytes - 20 MB
  slimmer than v1.4.24 by design: the ONNX runtime libs and the tier-3 tokenizer assets are gone,
  replaced by the vendored llama.cpp JNI layer (`libadaptkey_llm.so`, M1) + 11 new resource files;
  versionCode 731/versionName 1.5.46 (aapt2-verified), cert `3201509b...ee3666e` unchanged
  (apksigner-verified), 915 zip entries (entry diff reviewed: exactly the LLM swap + new res tables), no
  vcs/dependency-metadata block, v2-only signing block. GitHub release `v1.5.46` live with the asset
  exactly `AdaptKey.apk` (re-downloaded and sha256-verified byte-identical to the local build). F-Droid's
  bot is expected to pick the tag up automatically (`AutoUpdateMode: Version`).
- **2026-12-18: v1.5.47 (`versionCode` 732) released by RELEASE RECIPE** - the D-659 repair release for issue #39: the first native-era release v1.5.46/731 could never pass F-Droid's reproducible check (4,615 absolute clone paths + git-derived build strings embedded in libadaptkey_llm.so), the native build is now byte-reproducible across machines (fix commit `93e70491`, proven with two builds from two different directories - byte-identical APKs, `54ef37f4...`); no behaviour changes, everything from 1.5.46 rides along. Tag `v1.5.47` (annotated, "AdaptKey 1.5.47") on `9e874b7c`, the round's bump commit. Fresh origin clone at the tag (`build/release-v1.5.47/`, keystore copied in and removed afterwards), `--no-build-cache --no-configuration-cache`; APK sha256 dfc84891...b3386, 16,868,837 bytes, versionCode 732/versionName 1.5.47 (aapt2-verified), cert `3201509b...ee3666e` unchanged (apksigner-verified), 915 zip entries, no vcs/dependency-metadata block, v2-only signing block, the new mandatory native check clean (zero absolute paths in both .so ABIs, `libadaptkey_llm.so` `cd42159e...`/`7d774ec5...` exactly matching the D-659 verification builds). GitHub release `v1.5.47` live with the asset exactly `AdaptKey.apk` (re-downloaded and sha256-verified byte-identical to the local build). 731 is superseded by construction - the bot MR for 731 is proposed for skipping in issue #39. F-Droid's bot is expected to pick the tag up automatically (`AutoUpdateMode: Version`).- **2026-12-18: v1.5.48 (`versionCode` 733) released by RELEASE RECIPE** - the D-660 repair release, round 2: licaon_kter had retargeted the bot MR to 732 himself and ran the fdroiddata pipeline - the fdroid-build job failed the reproducible comparison, but the job artifact carried the server's actual APK (sha256 8bfa7f24..., 16,864,581 bytes), so the diff ran against real bytes and collapsed to exactly two ELF metadata blocks in libadaptkey_llm.so (the .comment clang driver banner, 160 Windows-only bytes; the .note.gnu.build-id digest computed over link-time output still containing that banner) - all code/data bytes identical. Fix: `-Wl,--build-id=none` + POST_BUILD `llvm-objcopy -R .comment` (commit `70386c4e`); proven against the server's real bytes - with both sections removed, their .so and ours hash identical (`b31c8fef...`, 6,614,776 bytes). No behaviour changes, everything from 1.5.47 rides along. Tag `v1.5.48` (annotated, "AdaptKey 1.5.48") on `3359a256`, the round's bump commit. Fresh origin clone at the tag (`build/release-v1.5.48/`, keystore copied in and removed afterwards), `--no-build-cache --no-configuration-cache`; APK sha256 c015934e...4e8ce1, 16,868,329 bytes, versionCode 733/versionName 1.5.48 (aapt2-verified), cert `3201509b...ee3666e` unchanged (apksigner-verified), 915 zip entries, no vcs/dependency-metadata block, v2-only signing block, the native checks clean (zero absolute paths, no .comment, no build-id note - only .note.android.ident, the r28c NDK id, same both sides; the arm64 .so `0f6e18af...` byte-matches the smoke build from a different directory). GitHub release `v1.5.48` live with the asset exactly `AdaptKey.apk` (re-downloaded and sha256-verified byte-identical to the local build). 732 is superseded on the F-Droid side before its MR merged (master still at 660); issue #39 answered and the MR asked to retarget to 733. F-Droid's bot is expected to pick the tag up automatically (`AutoUpdateMode: Version`).- **2026-12-23: v1.5.61 (`versionCode` 746) released by RELEASE RECIPE** - the rounds D-661..D-686 in
  one step (the emoji system rebuilt on the full RGI set with favorites/tone switcher, double-space
  period, the calculator evaluation chip, the dictation hand-off via enter long-press with AdaptKey
  staying offline, keyboard height presets, the slider accident-undo/snap round, the incognito field
  mode with extra-row toggle and diagnostics opt-in, the process-death-safe language-pack import, and
  the categorized feature overview; versions 1.5.49-1.5.60 ride along untagged, untagged-intermediate
  precedent). Tag `v1.5.61` (annotated, "AdaptKey 1.5.61") on `64f720d8`, the D-686 closing docs
  commit (device-confirmed same day). Fresh origin clone at the tag (`build/release-v1.5.61/`,
  keystore copied in and removed afterwards), `--no-build-cache --no-configuration-cache`; APK sha256
  7a31a4f1...305d3a, 17,021,721 bytes, versionCode 746/versionName 1.5.61 (aapt2-verified), cert
  `3201509b...ee3666e` unchanged (apksigner-verified), 915 zip entries, no vcs/dependency-metadata
  block, v2-only signing block, the D-659/D-660 native checks clean (zero absolute paths, no .comment,
  no build-id note; the .so `0f6e18af...`/`4c28afe5...` byte-identical to v1.5.48's - the native side
  unchanged, the pipeline reproducing it again). Meanwhile 733 built green on the real buildserver
  (2026-12-21, "compared built binary to supplied reference binary successfully") and sits in the
  publish phase of the cycle. GitHub release `v1.5.61` live with the asset exactly `AdaptKey.apk`
  (re-downloaded and sha256-verified byte-identical to the local build). F-Droid's bot is expected to
  generate the 746 entry MR on its next run (`AutoUpdateMode: Version`).
- **2026-12-26: v1.6.14 (`versionCode` 769) released by RELEASE RECIPE** - 113 commits since v1.5.61 in
  one step: the D-688 word-form layer rebuilt the dictionaries of all 32 languages (word families with
  case/number/gender, calibrated frequencies, +17,549 German and +15,494 English everyday words,
  2,366 invented forms removed), D-694 made the mini-LLM work across the board (case-correct chips and
  completions, the autocorrect brake, glide-word choice, foreign near-miss corrections like
  "bite" -> "bitte" - the round Claude Opus delivered the Qwen3 0.6B integration for), plus
  D-690..D-698 and D-039 (glide stroke end, learned-word hygiene with stock-duplicate cleanup,
  swapped-letter correction, space-bar protection, the learned-word donation form); versions
  1.5.62-1.6.13 ride along untagged, untagged-intermediate precedent. Tag `v1.6.14` (annotated,
  "AdaptKey 1.6.14") on `ea57699a`, the recipe/check-script commit after the D-687 closing docs
  commit. Two fresh origin clones per the new recipe rule (native build changed since the last
  release): `build/release-v1.6.14/` and - at a deliberately different depth -
  `build/repro/deep/nested/second-clone-v1.6.14/`, both `--no-build-cache --no-configuration-cache`
  with TEMP/TMP pinned to a short-path-free directory (the documented loopback trap); keystore copied
  in and removed afterwards from both. The two APKs are byte-identical (sha256 932850ed...9fec20,
  20,236,784 bytes) and `python doc/recipes/check_release_apk.py <A> <B>` ended PASSED: 925 zip
  entries, ten native libraries all clean (no absolute or backslash paths, no .comment, no build-id,
  16-KB pages on arm64; `libc++_shared.so` exempt as the NDK artifact) - the llama.cpp build now
  ships split ggml/llama libraries with three armv8 CPU variants per ABI. versionCode 769/versionName
  1.6.14 (aapt2-verified), cert `3201509b...ee3666e` unchanged (apksigner-verified), no
  vcs/dependency-metadata block. GitHub release `v1.6.14` live with the asset exactly `AdaptKey.apk`
  (re-downloaded and sha256-verified byte-identical to the local build). F-Droid's bot is expected to
  generate the 769 entry MR on its next run (`AutoUpdateMode: Version`).
- **2026-12-28: v1.6.32 (`versionCode` 787) released by RELEASE RECIPE** - 93 commits since v1.6.14: proofreading (D-673), the setup
  wizard, the try-it-out tab and the headings of the settings (D-671, D-672), checksums and the download bridge with the card pointing to
  Fetchling (D-679, D-680), shift for a selection (D-699), email addresses in ordinary fields (D-700) and the foreign word levels
  (D-684); versions 1.6.15-1.6.31 ride along untagged. Tag `v1.6.32` on `69255779`, the D-684 closing docs commit, pushed only after both
  builds had passed. Two fresh clones, as the native code had changed: `build/release-v1.6.32/` and
  `build/repro/deep/nested/second-clone-v1.6.32/`, byte-identical (sha256 65a19677...75b188, 20,439,471 bytes), `check_release_apk.py`
  PASSED (955 entries, ten native libraries), cert `3201509b...ee3666e` unchanged. The GitHub asset `AdaptKey.apk` was downloaded again
  and is identical. F-Droid's bot is expected to add the entry for 787 itself.
- **2027-01-01: v1.7.0 (`versionCode` 833) released by RELEASE RECIPE** - everything since 1.6.32 (787)
  in one step, 129 commits (1.6.33-1.6.77 plus this minor bump): the split keyboard for tablets and
  landscape (D-716), text snippets (D-677), code mode (D-729), the clipboard history with pinned texts
  (D-676), emoji search in all installed languages and emoji chips (D-703/D-682), the Slovenian pack
  (D-704), Bosnian and Croatian on QWERTZ (D-706/707), the pack quality rounds (D-679/705/708/709/710/
  711), the touch-learning core rework with its one-time zone reset (D-712), own settings pages for the
  mini-LLM and personal data plus the icon/cleanup rounds (D-713/714/715), the field-type test page and
  the number-field fixes (D-717/718/719/720), the word-pair/name/singular corrections (D-721/722/723),
  the c/k correction (D-724), the proofreading tips (D-725), the backup-import count fix (D-726), the
  bracket popups (D-727/728), the long-press-character editor plan (D-730, deferred), the extra-row
  sign rounds (D-731/732) and the no-cloud-backup exclusion (D-733) - the recipe's "must say" list is
  emptied with this release. Tag `v1.7.0` (annotated, "AdaptKey 1.7.0") on `147c8a9f`, the bump commit
  the user ordered (1.6.77 -> 1.7.0, versionCode 832 -> 833) with the suite green before it. Two fresh
  origin clones per the recipe rule (the native build changed: sentence-scorer.cpp/form-scorer.h,
  D-712): `build/release-v1.7.0/` and - at a deliberately different depth -
  `build/repro/deep/nested/second-clone-v1.7.0/`, both `--no-build-cache --no-configuration-cache`
  with TEMP/TMP at `D:\tmp` per the recipe's loopback note; keystore copied in and removed afterwards
  from both. The two APKs are byte-identical (sha256 85c08d8e...b61b7d, 20,730,302 bytes) and
  `python doc/recipes/check_release_apk.py <A> <B>` ended PASSED: 968 zip entries, ten native
  libraries all clean (no absolute or backslash paths, no .comment, no build-id, 16-KB pages on arm64;
  `libc++_shared.so` exempt). versionCode 833/versionName 1.7.0 (aapt2-verified), cert
  `3201509b...ee3666e` unchanged (apksigner-verified), no vcs/dependency-metadata block.
  `dictionaries/pack_checksum.py` ran clean after the push (32 packs match commit `2ef1d485`, D-680).
  GitHub release `v1.7.0` live with the asset exactly `AdaptKey.apk` (re-downloaded and sha256-verified
  byte-identical to the local build). F-Droid's bot is expected to generate the 833 entry MR on its
  next run (`AutoUpdateMode: Version`).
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

- **D-567 [EN Veto Blocker Data Fix] - IMPLEMENTED (§567, data-only, de pack 52 -> 53, no app bump) - device-confirmed via the D-580 cycle (2026-11-22).** Full record in History §567.
- **D-568 [EN Function-Word Flexion Sweep] - IMPLEMENTED (§568, data-only, no bump) - NOT yet device-confirmed.** Full record in History §568.
- **D-569 [DE↔EN Overlap Sweep] - IMPLEMENTED (§569, data-only, no bump) - NOT yet device-confirmed.** Full record in History §569.
- **D-570 [EN Proper-Name Sweep] - IMPLEMENTED (§570, data-only, no bump) - NOT yet device-confirmed.** Full record in History §570.
- **D-571 [EN Contractions] - IMPLEMENTED (§571, data-only, no bump) - NOT yet device-confirmed.** Full record in History §571.
- **D-572 [EN Pinning Stopwords] - IMPLEMENTED (§572, v1.3.29/629) - NOT yet device-confirmed.** Full record in History §572.
- **D-573 [EN Confusables Healed] - IMPLEMENTED (§573, data-only, no bump) - NOT yet device-confirmed.** Full record in History §573.
- **D-574 [EN Capitalisation: Re-Tagging] - IMPLEMENTED (§574, data-only, no bump) - NOT yet device-confirmed.** Full record in History §574.
- **D-575 [EN-Pipeline + Regression] - IMPLEMENTED (§575, test/script/docs-only, no bump): the closing round.** Full record in History §575.
- **D-576 [EN Residue: Leakage + Turkey] - IMPLEMENTED (§576, data-only, no bump).** Full record in History §576.
- **D-577 [DE: Orphaned Lemma Links] - IMPLEMENTED (§577, data-only, de pack 53 -> 54): all 479 orphaned lemma links cleared.** Full record in History §577.
- **D-578 [EN Reseed Forced] - IMPLEMENTED (§578, one-constant code round, no app version bump - the data rides 1.3.29/629): BUNDLED_DICTIONARY_VERSION 2 -> 3.** Full record in History §578.
- **D-579 [Catalog Miss: Dur Fix] - IMPLEMENTED (§579, one-line code round, no app version bump): the compiled-in LanguagePackCatalog German entry 52 -> 54.** Full record in History §579.
- **D-580 [dur->dir on device: OPEN] - RESOLVED, device-confirmed (2026-11-22, §580).** Full record in History §580.
- **D-581 [Markup Artefact Sweep DE+EN] - IMPLEMENTED (§581, data + gate round, de pack 54 -> 55 pushed with the round, bundled-EN reseed 3 -> 4, no app version bump): the markup/entity artefact class removed and gated on both dictionaries.** Full record in History §581.
- **D-582 [Golden-Set Harness] - IMPLEMENTED (§582, test-only round, no data change, no pack, no bump): the German chat golden set (203 curated cases) as the Vorher/Nachher instrument.** Full record in History §582.
- **D-583 [German Messaging Register + Contractions] - RESOLVED, device-confirmed (2026-11-28/29, §592/§593/§598; implemented §592, de pack 57/58, 1.3.36/636 device build + 1.3.40/640).** Full record in History §592/§593/§598.
- **D-603 [Nextword Window wkey Dedup] - RESOLVED, device-confirmed (2026-11-28/29, §594-§598; v1.3.37/637 + followups 1.3.38/638 + 1.3.39/639 + close-out 1.3.40/640).** Full record in History §594-§598.
- **D-584 [Bigram Revision + EN Refresh] - RESOLVED, device-confirmed (2026-11-28, §591; implemented §590, de pack 56 + the 1.3.35/635 device build).** Full record in History §590/§591.
- **D-585 [Register Calibration Procedure] - IMPLEMENTED (§599, reine Prozessrunde): the register-calibration procedure as Guide §7d with its 9 rules.** Full record in History §599.
- **D-586 [German Confusables Audit] - RESOLVED (2026-11-29 geschlossen, Nutzer-Call: keine konkret testbare Geräte-Oberfläche; §600, de pack 59).** Full record in History §600.
- **D-587 [Veto Residual: Frequency Threshold] - RESOLVED (2026-11-29 geschlossen, Nutzer-Call: keine konkret testbare Geräte-Oberfläche; §601, de pack 59).** Full record in History §601.
- **D-588 [Deployment Pins + Visibility] - RESOLVED (2026-11-29, §602; implemented 2026-11-29, v1.3.44/644; keine eigene Geräte-Oberfläche - die Pins wirken zur Build-Zeit).** Full record in History §602.
- **D-589 [Verb Tail Decision] - RESOLVED, device-confirmed (2026-11-29, §603 + device addendum; de pack 60; bump 1.3.45/645).** Full record in History §603.
- **D-590 [Lemma-Family Ranking] - RESOLVED, device-confirmed (2026-11-29, §604 + device addendum; bump 1.3.46/646).** Full record in History §604.
- **D-591 [English Colloquial Register] - RESOLVED, device-confirmed (2026-11-29, §605 + device addendum; bump 1.3.46 -> 1.3.47).** Full record in History §605.
- **D-592 [Blueprint Rollout] - RESOLVED (2026-11-29, §606; user call - the booking audit has no device surface, closure class D-585/D-586/D-587).** Full record in History §606.
- **D-593 [Space Update Marker Signal] - RESOLVED, device-confirmed (2026-11-28, §584; implemented §583, v1.3.30/630).** Full record in History §583/§584.
- **D-594 [Amber Space Marker Visual] - RESOLVED, device-confirmed (2026-11-28, §584; implemented §583, v1.3.30/630).** Full record in History §583/§584.
- **D-595 [Space Long-Press Update Shortcut] - RESOLVED, device-confirmed (2026-11-28, §584; implemented §583).** Full record in History §583/§584.
- **D-596 [Post-Install Green Flash] - RESOLVED, device-confirmed (2026-11-28, §584; implemented §583).** Full record in History §583/§584.
- **D-597 [Pack Quality Ledger] - RESOLVED, device-confirmed (2026-11-28, §585-§587; implemented §585, v1.3.31/631).** Full record in History §585-§587.
- **D-598 [Language Pack Row Display] - RESOLVED, device-confirmed (2026-11-28, §586/§587; implemented §586, v1.3.32/632 + §587, v1.3.33/633).** Full record in History §586/§587.
- **D-599 [Pack Row Status Strings (32 Locales)] - RESOLVED, device-confirmed (2026-11-28, §586; implemented §586, v1.3.32/632).** Full record in History §586.
- **D-600 [Core Measure Calibration (Basis Notice)] - RESOLVED, device-confirmed (2026-11-28, §588+§589; implemented §588, v1.3.34/634).** Full record in History §588/§589.
- **D-601 [Fresh-Install Base-Quality Notice] - RESOLVED, device-confirmed (2026-11-28, §588+§589; implemented §588, v1.3.34/634).** Full record in History §588/§589.
- **D-602 [Base-Notice Strings (32 Locales)] - RESOLVED, device-confirmed (2026-11-28, §588+§589; implemented §588, v1.3.34/634).** Full record in History §588/§589.
- **D-605 [Alt Assignment Operator Relocation] - RESOLVED, device-confirmed (2026-11-30, §608 + device addendum, 1.4.12 -> 1.4.13).** Full record in History §608.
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

- **D-608 [Installed-Language A-03 Routing] - RESOLVED, device-confirmed (2026-11-30, §611 + device addendum, 1.4.16/652).** Full record in History §611.
- **D-609 [First-Key Neighbour Confidence] - CLOSED on the user's instruction (2026-12-27, plan in done/), no separate device confirmation recorded (§612).** Full record in History §612, the former ledger text in §715.
- **D-612 [Acronym Canonical Restore: Any Casing] - RESOLVED, device-confirmed (2026-11-30, §613 + device addendum, 1.4.18/654).** Full record in History §613.
- **D-613 [German Name Pair Marcin/Marvin] - IMPLEMENTED (§614) - data-only, NOT yet device-confirmed: "Marcin" (15, bare NOUN) fliegt raus, "Marvin" (400, NOUN,PROPER_NOUN) kommt rein - der v/c-Vertipper blockiert die Autokorrektur nicht mehr und korrigiert jetzt still zum gebündelten Namen.**
  Nutzer-Request (2026-11-30): beim Tippen von "Marvin" rutscht öfter das QWERTZ-nachbarliche c rein -> "Marcin", und nichts korrigiert; der Nutzer selbst verwarf die Abstuf-Alternative ("gewonnen wäre damit auch nichts") und ordnete Prüfung + Entfernung an. Datencheck vor der Änderung: "Marcin" war gebündelt (A-01 schützt das getippte Wort verbatim), "Marvin" dagegen GAR NICHT - damit war die D-473-Abstufe strukturell wirkungslos (die §44-Override-Quote von 500x erreicht ein gelernter Name mit Verstärkungszählung ab 1 nie), Entfernung war der einzige Hebel; das polnische Pack behält sein "marcin" (1076, PROPER_NOUN) - die wenigen polnischen Nutzer der deutschen Tastatur lernen den Namen lokal (Nutzer-Anruf).
  Die Ergänzung schließt die zweite Hälfte: getipptes "Marcin" ist jetzt unbekannt, und der Fuzzy-Suche fehlte sonst das Ziel - "Marvin" kommt bei 400 rein (ln(400)/ln(2000) ~ 0,788 >= Mittel 0,75 mit Puffer über dem exakten Floor 300, D-473-Präzedenz; Vergleichsband der 90er-Namen im Korpus: Mike 162, Dennis 89, Marvel 85). Kollisionsgeprüft VOR der Wertwahl: einzige Lev-1-Nachbarn "Martin" (2062; Ratio 5,2 -> 0,265) und "Marin" (63; Ratio 6,3 -> 0,297), beide weit unter jeder Silent-Bar (Aggressiv 0,70); QWERTZ-Konfusabel-Scan bleibt bei exakt null Silent-Paaren (403 chip-only, unverändert), D-586-Invariante unberührt.
  Data-only (D-567/D-577-Präzedenz, kein App-Bump): dict.tsv 184.223 -> 184.223 Zeilen (eins raus, eins rein, sortiert hinter "Base 400"), version.txt 61 -> 62, Pack neu gebaut und byte-identisch nach dem Entpacken verifiziert (Version 62 im Archiv), LanguagePackCatalog 61 -> 62 samt Kommentarblock. Tests: DeploymentPinsTest (D-588-Pins), PackQualityLedgerTest, LanguagePackCatalogTest, GermanChatEvaluationTest (Golden-Set über die echten Daten) - 21 Tests, 0 Fehler; quality_score --check grün.

- **D-614 [Alt-Popup Selection Hysteresis] - RESOLVED, device-confirmed (2026-11-30, §615 + device addendum, 1.4.19/655).** Full record in History §615.
- **D-615 [Explicit-Switch Layout Follow] - RESOLVED, device-confirmed (2026-11-30, §616 + device addendum, 1.4.20/656).** Full record in History §616.
- **D-610 [Plain-Noun Noise Purge (de)] - IMPLEMENTED (§617) - Datenrunde, Pack 63, vom Nutzer am 2026-12-29 vorsichtig gerätebestätigt; Nachmessung am selben Tag: rund 7 % Artefakte, zweite Bereinigung als Pack 80 umgesetzt (D-611, `AdaptKey-Dictionary.md`), am Gerät noch nicht geprüft: die D-504-Restklasse endlich gesweept - 116.389 plain-NOUN-Zeilen, 93.308 per Schild belegt, 20.637 Retags zu PROPER_NOUN, 968 belegte Drops.**
  Nutzer-Freigabe (2026-12-01) auf der Review-Liste scratchpad/d610_review_list.md; Zensus vor dem Sweep (Hausregel), Klassifikator v3 mit fünf Schilden (Wiktionary-Nomen 70.500, Komposita mit Fugen-Regel 12.006, Nominalisierungs-Suffixe 2.802, Lemma-Links 5.801, Genitive 499). Standard-Schicksal Unbelegtes: PROPER_NOUN-Retag, nie der Drop (Entscheidung 1 des Plans, bestätigt). Kleinbuchstaben-Band separat: 1.355 Tag-Fixes (waren->VERB, europäischen->ADJECTIVE - die Junk-Zeilen blockierten die echten Verb-Lemmas), 112 Schild-Renames (deutsche->Deutsche, meister->Meister, schütze->Schütze). Drops nur mit Einzelbeleg: EN-Rauschen >= 50 (479, inkl. The/New/University), römische Zahlen (28), Truncations (52), EN-Plural/Gerundium-Artefakte (75), Fragmente (25+). Kurat-Keeps gegen Schild-Lücken: KI, Risiken, Betracht, die -ung-Klasse, Demonyme (Warschauer-Klasse), Sojus, deutsche/en-Homographe (Hi/Hey/OK/eh/ah/rot/pi).
  Nachlauf-Klasse des Sweeps selbst (alle vom Gate auf dem ersten Lauf gefangen): 59 Waisen-Lemma-Links in gedroppte EN-Köpfe mitgedroppt, 508 Bigram-Zeilen nach D-584-Hygiene (78.254 -> 77.746), 3 legitime stille Paare aus den Renames (alge->Alte, maa->Max, beete->Beste) in die kuratierte D-586-Blacklist verschoben (runtime-inert: bekannte Wörter korrigiert nie). Verhalten heute neutral (nounLike gleich für beide Tags) - Golden Set Vorher = Nachher gepinnt; der Payoff ist der Kurven-Split D-611 hinter dem Phasen-Gate.
  Ledger: neue Zeile Q18 (weight 4, core y - der D-600-Ratchet verbreitert coreMissing aller Packs und den EN-Bundled-Satz), de 40 -> 44. dict.tsv 184.223 -> 183.195 Zeilen, version.txt 62 -> 63, Pack neu gebaut und byte-verifiziert, Catalog 63/44. Guide: Q18-Verfahrens-Sektion (die Tür für die anderen Packs, el -> es -> fr per M12-Handoff). Tests: BundledDictionaryDataTest +1 (Rotguards Pfeffer-bleibt-NOUN/Virgin-PROPER_NOUN), LanguageRulesTest auf den 7-Wort-Blacklist-Satz aktualisiert; Gates PASS (beide Invarianten), quality_score --check grün; volle Suite grün (2.113 je Variante, 4.226 gesamt, 0 Fehler). Bump 1.4.20 -> 1.4.21 (656 -> 657) fährt als eigener Abschluss-Commit; Push fährt der Nutzer selbst.

## Recent Rounds (§520 ff.)

Round records and closed-topic stubs; full records only inside the recent window, everything
older as the standard stub with its "Full record in History §N" pointer (the D-658 discipline,
its note lives under Older Rounds). Never read this section in full - locate per D-/§-number.

- **D-616 [English Ledger Catch-Up (en)] - CLOSED on the user's instruction (2026-12-27, plan in done/), no separate device confirmation recorded (§618-§623, shipped with v1.4.24).** Full record in History §618-§623, the former ledger text in §715.
- **D-619 [Feature-tips rollout: six more tips + gesture prominence] - RESOLVED, device-confirmed (2026-12-05, §627).** Full record in History §627, the former ledger text in §715.
- **D-633/D-634/D-635 [URL and Special Page Question Marks, Math Page Auto-Only] - RESOLVED, device-confirmed (2026-12-08, §632).** Full record in History §632, the former ledger text in §715.
- **D-636 [Alt Hint Visibility Setting] - RESOLVED, device-confirmed (2026-12-08, §633).** Full record in History §633, the former ledger text in §715.
- **Externe-PR-Merge-Runden (GitHub PRs 24/27/31/34 und 26/36 von nielstron) - RESOLVED, device-confirmed (2026-12-08, §634).** Full record in History §634, the former ledger text in §715.
- **Perf-PR-Review-Runde (GitHub PRs 28/29/30/33 von nielstron) - RESOLVED, device-confirmed (2026-12-10, §635 + §636).** Full record in History §635/§636, the former ledger text in §715.
- **D-637 [Long-Press Delay Floor Extension] - RESOLVED, device-confirmed (2026-12-10, §637).** Full record in History §637, the former ledger text in §715.
- **D-638 [Space Weight Setting Fate] - RESOLVED, device-confirmed (2026-12-10, §638).** Full record in History §638, the former ledger text in §715.
- **D-639 [Learned Purge On Dictionary Update] - RESOLVED, device-confirmed (2026-12-10, §640).** Full record in History §640, the former ledger text in §715.
- **D-640 [Import Picker Recent-First] - RESOLVED, device-confirmed (2026-12-10, §641).** Full record in History §641, the former ledger text in §715.
- **D-642 [Tip Space Update Shortcut] - RESOLVED, device-confirmed (2026-12-10, §642).** Full record in History §642, the former ledger text in §715.
- **D-652 [Qwen3 Model Transfer] - CLOSED (plan in done/ since 2026-12-27), model transfer device-verified up to 1.5.31, the next-word role superseded by D-654.** Full record in History §662-§676, the former ledger text in §715.
- **D-663 [Import Survives Picker Process Death] - RESOLVED, device-confirmed 2026-12-28 (IMPLEMENTIERT 2026-12-19, §698):
  GitHub issue #40 - die Sprache, deren Zeilen-Import-Tippe die Picker-Anfrage auslöste, überlebt die
  Recreation, die ein Process Death (oder "Hintergrundprozesse nicht beibehalten") mitten im SAF-Picker
  anrichtet; das frisch gewählte Archiv wird importiert statt still verworfen.**
  Report (issue #40, ccristianemi): Motorola E14, rumänisches Pack geladen, IMPORT getippt, Archiv gewählt -
  "the picker closes without anything happening": kein Toast, kein Busy-Zustand, kein Install. Der Fehler ist
  total und still, was ihn präzise lokalisiert: jeder Fehler INNENHALB von importPack toast (fehlgeschlagen,
  Sprach-Mismatch, bereits aktuell, älter als installiert) - der Import hat demonstrabel nie begonnen. Der
  einzige Pfad, der exakt das gemeldete Nichts produziert, ist der still scheiternde RESULT_OK-Guard des
  Picker-Callbacks (`resultCode == RESULT_OK && uri != null && entry != null`, kein Else): pendingImportEntry
  war ein nacktes Instanz-Feld, gesetzt vom Import-Button, nie gesichert. Der SAF-Picker ist eine eigene App;
  solange sie vorn ist, ist AdaptKey nur ein cached Prozess, und das E14 (Android 14 Go, ~2 GB RAM) killt
  cached Prozesse aggressiv - die neu erzeugte Instanz bekam das Ergebnis beliefert und verlor es an
  entry == null. Labor-Reproduktion ohne echten RAM-Druck: Entwickleroption "Hintergrundprozesse nicht
  beibehalten".
  Umsetzung (cafdc436): onSaveInstanceState trägt pendingImportEntrys Language-Code, onCreate löst ihn über
  LanguagePackCatalog.entryFor zurück, BEVOR der Callback je feuern kann. Die Ordnungsgarantie ist
  konstruktiv, nicht empirisch: das Framework liefert ein Activity-Ergebnis nur zwischen onStart und
  onResume, und die lifecycle-aware Registration schiebt alles Frühere in das nächste ON_START - beides
  streng nach dem onCreate-Body. highlightLanguage braucht kein Gegenstück (der Launch-Intent wird bei der
  Recreation neu zugestellt, onCreate leitet ihn unverändert frisch ab); der Callback und der stille
  RESULT_OK-Guard bleiben byte-identisch (ein Ergebnis ohne Zuordnung bleibt der dokumentierte No-Op), und
  Tier3ModelActivity braucht nichts - sein Picker trägt keinen Pending-Zeilen-Zustand.
  Tests: `ImportStateRestorationRoboTest` +3 - der Code fährt im Saved Instance State; der gemeldete Flow
  komplett (Import tippen, saveInstanceState, destroy, recreate über Robolectrics dokumentierten
  Restore-Pfad setup(outState) - das blanke setup() macht create(null) und überspringt den Restore still,
  die Lektion des ersten Testlaufs - dann das Ergebnis über die öffentliche dispatchResult der Registry mit
  dem erfassten Request-Code) startet den Import auf der neu erzeugten Instanz (Busy deaktiviert jede
  Taste, der erste beobachtbare Schritt, den der alte Code nie erreichte); und der No-State-No-Op bleibt
  gepinnt. Volle Suite grün je Variante (2.574, 0 Fehler, +3 gegen 2.571); assembleRelease grün.
  Abschluss-Bump 1.5.49 -> 1.5.50 (734 -> 735) fährt als eigener Abschluss-Commit vor dem Device-Glance-Build
  (rules/version-bump.md). Geräteläufe: Repro-Stellung mit "Hintergrundprozesse nicht beibehalten" (oder
  natürlich auf dem E14): Romanian-Import -> Picker -> Archiv wählen -> Import-Toast und die Zeile kippt auf
  installiert; ohne Kill unverändert; Picker-Abbruch bleibt still. Push fährt der Nutzer.


- **D-672 [Onboarding Wizard] - RESOLVED (1.6.27, 1.6.29), device-confirmed 2026-12-28:** the setup wizard leads through language, typing and
  mini-LLM, started from the card on "Try it out" and repeatable through the first row of "Set up". `SettingsScreenActivity` carries the
  banner, `OnboardingWizardState` the state. `OnboardingView`, its wiring in the service, the calibration offer and 21 strings are
  gone; 3 strings x 32 locales are new. Before that, the speed profile "Quick" got a long-press delay of 140 instead of 220 ms, as
  "Standard" had dropped to 200 (D-508). Tests: `OnboardingWizardStateTest`, `SetupWizardRoboTest`. Stage 2: 13
  headings (`PreferenceCategory`) divide the four long settings pages, no entry moved; 13 strings x 32 locales. Plan `onboarding-wizard.md`, Spec §58.
- **D-699 [Shift for a Selection] - RESOLVED (1.6.30), device-confirmed 2026-12-28:** `onUpdateSelection` derived Shift only
  for a collapsed caret, so a selection kept the state of the position before it. `scheduleShiftForSelection` now derives it for the start of
  the selection; `takeSelection` catches up for a key faster than the debounce. Found on the way: Shift and the page keys deleted the
  selected text, and glide typing and long-press letters could replace the wrong text when only a part of a word was selected.
  Tests: `SelectionShiftRoboTest`. Spec, "Addendum to G-05 - Shift for a Selection".
- **D-700 [Email Addresses in Ordinary Fields] - RESOLVED (1.6.30), device-confirmed 2026-12-28:** an `@` directly behind a word starts
  address handling in every text field. `EmailTokenPolicy` reads it from the text before the caret, `commitAddressPart` commits verbatim,
  `AddressLead` remembers what was typed since the start of a single-line field for the repair, `CredentialRanking.addressesFor` orders the
  chips, also in real e-mail fields. No new strings or settings. Tests: `EmailAddressRoboTest`, `EmailTokenPolicyTest`, `AddressLeadTest`.
  Plan `inline-email-addresses.md`, Spec E-02.

- **D-611 [Noun Curve Split] - IMPLEMENTED (§721, §722, 1.6.36), step to 25 not yet device-confirmed:** `CorrectionConfidence.Nominal` tells nouns from names; a
  noun has the reference 25 of any other word for a single slip, names keep 2000, so do two edits and splits. German pack 81. The stage before
  (100, 1.6.35) was device-confirmed 2026-12-29. Watch for first names and slang being corrected.
  Plan `plain-noun-noise-purge.md`.

- **D-712 [Touch Learning Core] - IMPLEMENTED (1.6.52, sideways cap 1.6.63), learning confirmed on the phone 2026-12-31, new cap pending:** the touch zones only learn where a key is hit; their size always
  comes from the seed. All learned zones start again from the seed once, which belongs into the next release notes. M6 of
  `touch-learning-core.md` is decided from the user's log: sideways the cap is 0.5 instead of 0.3 since 1.6.63, toward the next row it stays 0.3.
  Open: watch on the phone for "i" turning into "o", and check landscape and glide typing. Full record in History §734.
- **D-713 [Extra Row Cleanup] - RESOLVED (1.6.51), device-confirmed 2026-12-30:** `FieldModeButton` is the login and the web address switch at the
  left of the suggestion bar, `showFieldModeButtons` in `AdaptKeyService` the one place that shows them. `ExtraRowMenuView` is the menu behind the
  three dots, a layer in the keyboard's own window. The extra row no longer opens by itself in login and URL fields, gaps 7 dp. 6 new strings x 33
  locales, `d89_f21_desc` and `d89_f26_desc` reworded. Tests: `ExtraRowMenuRoboTest`, `ExtraRowViewRoboTest`. Plan `extra-row-cleanup.md`, Spec §14.
- **D-715 [Title Icons] - DONE (1.6.58), confirmed on the phone 2026-12-31:** `SettingsActivity.titleIcon` sets the toolbar's logo, `GlyphIconDrawable.DRUM`
  is drawn instead of taken from a font. Along with it D-693 (Word Donation): the threshold is 25 words the app would tick, instead of 100 missing ones.
- **D-717 [Number Page Apostrophe] - DONE (1.6.59), confirmed on the phone 2026-12-31:** `SymbolLayout.decimalSeparatorKey` gives the decimal separator key
  `'` as a fixed left corner, tap and release default unchanged. `SignFlip` takes apostrophes between two digits as part of the number. 1.6.59 is also
  the first version with D-718 (Calculator Chip Cut Numbers). Plan `number-page-apostrophe.md`, Spec L-07.
- **D-719 [Try-It-Out Field Types] - DONE (1.6.60), confirmed on the phone 2026-12-31:** `TryItOutFieldType` holds the seven types, `TryItOutView` applies them
  to the one field; the service is unchanged. 8 strings in all 33 languages. Tests: `TryItOutViewRoboTest`. No plan, Spec §57.
- **D-720 [Number Field Input] - DONE (1.6.61), confirmed on the phone 2026-12-31:** `NumericFieldInput` picks the hyphen for number, phone and date fields,
  `SignFlip` gets the minus as a parameter, `commitDecimalSeparator` in `AdaptKeyService` falls back to the full stop when the field drops the comma.
  Tests: `NumericFieldRoboTest` with real `EditText` fields. No plan, Spec L-07.
- **D-721 [Singular Beside Plural] - DONE (1.6.64), closed by the user 2026-12-31:** `CasusEngine.Choice.keepsWord` keeps a typed noun's other
  number behind the right form, thresholds `MIN_NUMBER_LEAD` and `MIN_LEARNED_NUMBER_LEAD`. Full record in History §742.
- **D-733 [No Cloud Backup] - DONE (1.6.77), not yet tried on the phone:** `data_extraction_rules.xml` for Android 12 and newer, `backup_rules.xml` in `xml-v28`
  for 9 to 11 and in `xml` for 8. Note on the backup screen in all 33 languages. Belongs into the release notes, because nothing comes back by itself
  after a reinstallation any more. Tests: `AndroidBackupRulesTest`. No plan, Spec Y-02, History §755.
- **D-732 [LLM Button Sign] - DONE (1.6.75), confirmed on the phone and closed by the user 2027-01-01:** `LlmSign` draws the letters, `ExtraRowView.glyphSizePx` limits the signs of
  the extra row and of `FieldModeButton`. Tests: `ExtraRowViewRoboTest`. No plan, Spec §14, History §753.
- **D-731 [Verbatim Fields Stay Verbatim] - DONE (1.6.75), confirmed on the phone and closed by the user 2027-01-01:** `shouldMaterializeSpace` and `captureTokenContext` in
  `AdaptKeyService` ask `isVerbatimField`, `rearmShiftForFieldMode` follows the login and URL switches. Tests: `VerbatimFieldRoboTest`. No plan, Spec §11
  and §12, History §752.
- **D-729 [Code Mode] - DONE (1.6.74), confirmed on the phone and closed by the user 2027-01-01:** package `codemode`: `CodeModePolicy` decides, `CodeModeAppStore` keeps the
  remembered apps in `noBackupFilesDir`, `CodeModeSign` draws `</>` and the lock in the text's colour. In `AdaptKeyService`, `isVerbatimField` now is the one
  term for fields that take the text as typed; `isCodeMode` is part of it. Extra row: mode button `ExtraRowView.Modes` instead of the incognito button. Tip
  `CODE_MODE`, catalog entry f56. Tests: `CodeModePolicyTest`, `CodeModeAppStoreRoboTest`, `CodeModeServiceRoboTest`, `CodeModePreferenceRoboTest`,
  `ExtraRowViewRoboTest`. Plan `code-mode.md`, Spec §62, History §751.
- **D-728 [Curly Brackets in Popups] - DONE (1.6.73), confirmed on the phone and closed by the user 2027-01-01:** `{ }` between the square and the angle brackets of D-727, same data in
  `KeyboardLayout`. Tests: `BracketPopupRoboTest`. Full record in History §750.
- **D-727 [Brackets in Popups] - DONE (1.6.72), confirmed on the phone and closed by the user 2027-01-01:** data in `KeyboardLayout` (`LEFT_CORNER_EXTRAS`, `numberKey`), sides through
  `Key.extraSides`, no triangle on `m` through `KeyCornerHints.showsMoreTriangle`. Tests: `BracketPopupRoboTest`. Full record in History §749.
- **D-726 [Import Keeps Higher Count] - DONE (1.6.71), not yet tried on the phone:** `SqliteDictionaryStore.restoreLearned*` and
  `CredentialStore.restoreAll` keep the higher count instead of adding. Full record in History §748.
- **D-677 [Text Snippets] - DONE (1.6.70), confirmed on the phone and closed by the user 2027-01-01; chips marked with "✎" since 1.6.76 (History §754):** package `snippet`: `Snippet` holds the rules, `SnippetStore` a file of its own;
  editor `SnippetsActivity`. `AdaptKeyService.composingSnippet()` decides about chip (`Kind.SNIPPET`), tap and the protection from correction. Backup
  format 4, tip `SNIPPETS`, catalog entry f55. Tests: `SnippetTest`, `SnippetStoreRoboTest`, `SnippetsActivityRoboTest`, `SnippetServiceRoboTest`,
  `BackupExporterImporterRoboTest`. Plan `text-snippets.md`, History §747.
- **D-725 [Mini-LLM Promotion] - DONE (1.6.68), accepted by the user 2027-01-01:** `LlmPromotion` decides and remembers the end, `LlmAbilities` says what
  a language gains, `ProofreadLanguages` took the file check out of the service; card in `TryItOutView`, tip `LLM_PROMOTION` in `GestureTipQueue`.
  Tests: `LlmPromotionRoboTest`, `LlmPromotionServiceRoboTest`, `TryItOutViewRoboTest`, `GestureTipQueueTest`. Plan `llm-promotion.md`, History §746.
- **D-724 [Sound-Alike Letters] - DONE (1.6.67), confirmed on the phone 2027-01-01:** `SoundAlikeLetters`, booked through
  `LanguageRules.soundAlikeLetters()`, lowers the cost in `DictionarySuggestionProvider.substitutionCost()`. Tests: `SoundAlikeLettersTest`,
  `DictionarySuggestionProviderTest`, `SoundAlikeEvaluationTest` with the real dictionaries. Plan `sound-alike-letters.md`, History §745.
- **D-723 [Word Pairs Keep Spelling] - DONE (1.6.66), confirmed on the phone 2027-01-01:** columns `spelling` and `rival` in both learned n-gram tables,
  rules in `NgramSpelling`, evidence from `AdaptKeyService.typedSpelling` and `recasedLastWord`, `Suggestion.isSpelled` keeps the capitals on screen.
  Tests: `NgramSpellingRoboTest`, `ForeignNameAndAcronymRoboTest`. No plan, full record in History §744.
- **D-722 [Foreign Names and Acronyms] - DONE (1.6.65), confirmed on the phone 2027-01-01:** `DictionarySuggestionProvider.foreignCasing` gives a next
  word the spelling of another installed language, `RawCoordinateCorrection.isProtected` keeps words in capitals. Tests:
  `ForeignNameAndAcronymRoboTest`. No plan, full record in History §743.
- **D-716 [Tablet and Landscape Layout] - DONE (1.6.62), closed by the user 2026-12-31; narrow and split form confirmed on the phone in landscape, not tried on a tablet:** `KeyboardArrangement` (Android-free) chooses the form by width,
  typing style and `SplitMode` and holds all sizes, `WideKeyLayout` adds the number block and the second space bar and places the keys,
  `InputRootLayout` keeps the rows above to the letters. `OffsetModel` learns per `KeyboardForm`. Checked with unit and Robolectric tests, rendered
  pictures and synthetic glide strokes across the number field; the device list is in the plan `tablet-and-landscape-layout.md`. Full record in History §741.
- **D-714 [Settings Regrouping] - DONE (1.6.56), closed by the user 2026-12-30:** new pages `settings_personal_data.xml` and `settings_llm.xml` in
  `SettingsScreens`, ten pages now; no preference key or default changed. `LlmStatisticsText` supplies the statistics, `SettingsActivity` shows them as
  rows; `Tier3ModelActivity` shows the introduction only when it was not opened from the settings page. 1.6.56: it names the model from the
  header of its file (`GgufInfo`), all other texts name none. 4 new strings and 11 reworded ones x 33 locales, unreviewed. Tests:
  `SettingsHierarchyRoboTest`, `Tier3ModelStatusRoboTest`, `GgufInfoTest`. Plan `settings-regrouping.md`, Spec §53 and §57.
- **D-676 [Clipboard History + Pin] - DONE (1.6.54), closed by the user 2026-12-30:** package `clipboard`: `ClipboardHistory` holds the rules,
  `ClipboardCapturePolicy` decides what gets in, `ClipboardHistoryStore` keeps the file in `noBackupFilesDir`, `ClipboardPanelView` is the panel
  (`InputSurface.CLIPBOARD`). Password fields no longer read the clipboard at all, which also takes the paste chips away there. 16 new strings x 33
  locales, `d89_f14_desc` extended; the ages come from the system. Tests: `ClipboardHistoryTest`, `ClipboardCapturePolicyTest`,
  `ClipboardHistoryStoreRoboTest`, `ClipboardHistoryServiceRoboTest`, `ClipboardHistoryPreferenceRoboTest`. Plan `clipboard-history-pin.md`, Spec
  V-05/V-06. The translations are unreviewed. 1.6.54: `KeyboardContainer` makes the history and the emoji panel exactly as high as the keys they
  cover; their fixed heights, which matched a keyboard without the number row, are gone.

- **D-710 [Compact Pack Rows] - IMPLEMENTED (1.6.45), not yet device-confirmed:** `ButtonRole` has INSTALL and UPDATE instead of PRIMARY and
  styles the round buttons, `ActionMenu` is the menu behind the three dots, `BridgeUi.showProgress` fills the bar,
  `BrowserDownloads` turns the button into the import after a download without a bridge. `LanguagePacksActivity`
  groups its rows, `activity_tier3_model.xml` follows the same pattern. 2 new strings x 33 locales; `d280_status_not_installed`, `c06_model_download` and `c06_model_import` are gone. Tests:
  `BridgeRoboTest`, `LanguageRemovalRoboTest`, `Tier3ModelStatusRoboTest`, helpers in `PackRows.kt`. Spec §30.

- **D-701 [Download Card and Button Roles] - RESOLVED (1.6.33), device-confirmed 2026-12-29:** `view_bridge_info.xml` is the card shown
  with an installed bridge, `BridgeUi.updateCards` chooses between it and `view_bridge_hint.xml`. `ButtonRole` gives the buttons of
  `LanguagePacksActivity` and `Tier3ModelActivity` their look. "Get" is now "Get with <app>", an update "Update". Removing the model asks first.
  `d679_note` and `c06_model_remove` are gone, 3 new strings x 32 locales. Tests: `BridgeRoboTest`, `Tier3ModelStatusRoboTest`. Spec §30.
  New wording of both cards in 1.6.46, not yet device-confirmed: the name of the bridge is in the title (`d701_info_title`), the settings' info
  page has its own texts (`d679_info_title`, `d679_info`).

- **D-702 [Apostrophe Seed and Growing Sticky Zone] - RESOLVED (1.6.34), device impression good 2026-12-29, start values to be tuned if longer use asks for it:** `PatternSeed` gives `c:'` a
  narrow seed without a shift, which also caps an already learned zone. `StickyBackspaceZone` holds the growing zone of Backspace,
  `resolveKey` in `AdaptKeyboardView` asks it after the touch model. `MistapCorrectionTracker` finds a mistap that is corrected at once,
  `OffsetModel.unrecord` takes it back. Setting text changed in 32 locales, no new settings. Tests: `StickyBackspaceZoneTest`,
  `StickyBackspaceRoboTest`, `MistapCorrectionTrackerTest`. Plan `apostrophe-and-sticky-backspace.md`, Spec L-04 and T-03.
- **D-682 [Emoji Chips In The Suggestion Bar] - RESOLVED (§724, 1.6.37), device-confirmed 2026-12-29 with a German test pack:** `emoji/EmojiChipWords.kt` finds the emoji
  of a typed or finished word, `suggestion/EmojiReplacement.kt` decides about Backspace, `suggestion/EmojiChipPlacement.kt` places it, `AdaptKeyService.withEmojiChip` holds the conditions. The lists are
  `dictionaries/<code>/emoji_chips.tsv`; only German and English are written by hand, the others come from one-word CLDR names plus
  30 everyday words, with ambiguous words struck out, and are not reviewed by native speakers. They ship with the packs of D-703.

- **D-703 [Multilingual Emoji Search] - RESOLVED (§723, 1.6.37), device-confirmed 2026-12-29 with test packs for German and Spanish:** `emoji/EmojiSearch.kt` ranks
  the matches, `emoji/EmojiSearcher.kt` loads the terms while the panel is open. They come from `emoji.tsv` in the packs (data level 3, German pack 83,
  the others one version up), English is built in. `dictionaries/build_emoji.py` writes the files, `dictionaries/build_pack.py --add-emoji` puts them into
  a hosted pack. The extra words of the 30 other languages are not reviewed by native speakers. Plan `multilingual-emoji-search.md`, Spec L-03.

- **D-684 [Multilingual Typing (DE+EN)] - RESOLVED (1.6.32), device-confirmed 2026-12-28:** the setting "Fremdsprachige Wörter" with the levels
  Korrigieren, Akzeptieren (default, as before) and Vorschlagen, and one chip from a chosen second language in third place (spec §59).
  Learning from the chip and next-word predictions in the second language are left for later. Plan `multilingual-typing.md`.
- **D-679 [Download Bridge] - RESOLVED (1.6.24, the card pointing to Fetchling 1.6.31), device-confirmed 2026-12-28:** language packs and the mini-LLM can be downloaded through an
  installed bridge such as Fetchling. The AIDL files in `app/src/main/aidl` are Fetchling's contract, unchanged; `BridgeClient` and
  `PartialFile` come from its demo app. `BridgeDownload` is the process-wide course, `BridgeUi` what both pages share. Installing is
  separated from the pages (`LanguagePackImport`, `Tier3ModelImport`) and shared with the file picker. 13 strings x 32 locales. Tests:
  `BridgeRoboTest` with a fake bridge, `PartialFileTest`. The card is `view_bridge_hint.xml`, included in both pages and controlled by
  `BridgeUi.updateHint`; `d679_fetchling` is the line on the info page. 4 more strings and a sentence in f28 x 32 locales. Plan
  `one-way-download-bridge.md`, Spec §30.

- **D-680 [Catalog Checksum Verification] - RESOLVED (1.6.23), device-confirmed 2026-12-28:** `DownloadSources` holds all internet
  addresses with the checksums of packs and model; `InputStream.copyWithSha256` checks a picked file while it is copied, and
  `LanguagePacksActivity` and `Tier3ModelActivity` ask before they import an unexpected one. `Tier3ModelInstaller` is split into `stage`
  and `installStaged` for that. 2 strings x 32 locales. Tests: `DownloadSourcesTest` (with the source scan), `ChecksumWarningRoboTest`,
  `DeploymentPinsTest`. Plan `catalog-checksum-verification.md`, Spec §30.

- **D-671 [Try-It-Out Field] - RESOLVED (1.6.20), device-confirmed 2026-12-27:** the settings app has two tabs,
  "Try it out" (start) and "Set up", above a version footer. `TryItOutView` holds the field and the setup card,
  which replaces the setup row of the settings root; `SettingsActivity` switches the visibility of the two
  contents, so the settings fragments and their back stack are unchanged. In the app's own field incognito no
  longer pins the extra row (`IncognitoPolicy.pinsRow`), and the gear button opens "Set up". 4 strings x 32
  locales. Tests: `SettingsTabsRoboTest`, `TryItOutViewRoboTest` (the former setup-row tests),
  `IncognitoPolicyTest`; suite green in both variants (2,891). Plan `try-it-out-field.md`, Spec §57.
  **Follow-up (1.6.21), device-confirmed 2026-12-28:** the field is a large box with the focus and the keyboard open at
  once (not in landscape); the version is a watermark in it that makes way for text, the footer shows on
  "Set up" only. Suite green in both variants (2,898).

- **D-687 [Foreign Near-Miss Words] - RESOLVED (1.6.14), device-confirmed 2026-12-26:** an English word one slip away from a common
  German one is corrected if something speaks for the slip: "bite" gives "bitte", "kan" "kann", "due" "die", and "day" "das" with a tap near
  the border. Otherwise the mini-LLM decides, but only with a clear lead. `ForeignNearMiss` holds the rules, `CommitPlanner.nearMiss` finds
  the sentence's language, and `AutocorrectBrake.leadFor` the measured leads. "due" left the shipped blacklist, also in existing
  installations; "sue" had to stay. Measurement, decisions and the device round are in §11 of `foreign-near-miss-words.md`. Spec A-01.

- **D-039-followup [Known Words Stay ("ich"/"och")] - RESOLVED (1.6.13), device-confirmed 2026-12-26:** a correctly
  typed "ich" became "och" at the space bar. The raw-coordinate fallback scored the tap again without the
  direction-specific offset caps of `resolveKey()`, so a tap near the i/o border went to "o", and `gap >= 0` was
  returned before the known-word check. Now both use `charResolveCandidates()`, and `RawCoordinateCorrection`
  decides in two pure functions (`isProtected`, `mayApply`) that a known word or a real inflected form stays.
  The mini-LLM's brake never sees this path. Spec T-02. Checked on the device: "ich" several times with the tap
  at the right edge of the "i" stays "ich"; an unknown word with a slip to a neighbouring key is still corrected.
  The `AdaptKeyJitter` log shows `rawCoordinateCorrection:` with gap and decision. Unblocks D-687.

- **D-690 [Glide Release Pass] - RESOLVED (1.5.62), device-confirmed 2026-12-28:** lifting the finger took over
  the last throttled live result; points after it (or a live pass still running) were ignored, so the end key
  could be wrong and the right word excluded. Proven first by `GlideReleaseRoboTest` ("hell" instead of
  "hello"), which drives the real service. The release now runs one definitive pass over all points on the
  glide executor; the D-536 model (provisional preview, Backspace, chip tap, next stroke) is unchanged.
  A word boundary waits at most 100 ms (`GLIDE_FINAL_PASS_MAX_WAIT_MS`), otherwise the last live word
  commits. Superseded live passes now abandon themselves, so the definitive pass starts promptly. The former
  synchronous retry on the main thread is gone. Spec G-09's D-690 addendum. Planned device checks: quick
  strokes with a fast end, immediate Space or next stroke after lifting, Backspace right after lifting; the
  `AdaptKeyGlide` log shows `final: timed out` when the wait was too short.

- **D-686 [Dictation Hand-Off via Enter Long-Press - die Tier-1-Zeile der Gap-Analyse ("the single most-missed feature when switching"): die Enter-Taste der Buchstabenseiten traegt das 🎙-Eck-Symbol (der generische gezeichnete Hint-Slot, den der !?-Key als Control-Key bereits nutzt; URL/E-Mail/Symbolseiten/Rechner bleiben konstruktiv hint-los, d636 fährt in der Render-Gate mit Draw-only mit wie bei jedem Long-Press-Glyph), und ihr Long-Press übergibt das Feld an die System-Spracheingabe - die Erkennung läuft DORT mit deren eigener Netz-Permission, AdaptKey selbst bleibt komplett offline (kein INTERNET, keine Mikrofon-Permission, keine Recognizer-APIs, Sanity-Grep greift); der Arm fährt im D-401/D-595-Feature-Gated-Candidate-Muster (hasLongPressAction bewusst unberührt; Kandidat = ENTER && Flag && Hint && lebender Listener - Emoji-Suche nullt den Listener, ihr eigener ENTER bleibt suchlokal); die reine DictationHandoffPolicy entscheidet pro Press: genau eine aktivierte Voice-IME (Modus "voice" - die versteckte SUBTYPE_MODE_VOICE-Konstante als ihr stabiles Literal; Per-IME-Dedup; nur die Enabled-Liste) -> direkter switchInputMethod, mehrere -> System-Picker, keine -> Hinweis-Toast und sonst NICHTS (finalizeAndCommit/clearSuggestions laufen nur bei echter Übergabe - der Toast darf das Wort nicht committen, das gerade getippt wird); die Rückkehr ist der reine System-Lifecycle ohne State-Maschine, der einmalige DICTATION-Tip armt an der RÜCKKEHR (Session-Flag in onStartInputView non-restarting, die D-620-Disziplin); Setting d686_enter_dictation default ON im exakten d555-Shape (Store-Key + DEF + EXPORT-Order direkt hinter dem d555-Key, RawSettings/Mapper/AdaptSettings Pass-through, Layout-Kategorie direkt hinter der d555-Reihe, Hierarchy-Pins, EN+DE-Such-Keywords), effektives Flag = Setting UND NICHT Passwortfeld (D-650, pro Feldstart neu abgeleitet), Inkognito gate bewusst NICHT (die D-670-Reasoning)] - RESOLVED, GERÄTE-BESTÄTIGT (2026-12-23, History §709; der Nutzer: „Wow, das hat absolut großartig funktioniert. Bitte abschließen und den Plan nach done verschieben."):**
  Origin: die Gap-Analyse (2026-12-21); der Plan `dictation-handoff.md` aus dem Planungs-Chat 2026-12-21/22 (Extra Row verworfen - nicht erreichbar genug für ein oft-genutztes Feature und die Zeile fühlt sich schon voll: D-669/D-673/D-676; Bottom-Row-Key verworfen - keine zweite D-555-Funding-Mathe; Enter-Long-Press mit Ecken-Symbol gewählt).
  Umsetzung: `DictationHandoffPolicy` (rein) + die Layout/View/Service-Kette in den D-555/D-401-Formen. ZWEI Plan-Abweichungen aus dem Code, im Plan-Header vermerkt: der Finalize läuft nur bei echter Übergabe (der Toast-Fall darf das laufende Wort nicht committen), und SUBTYPE_MODE_VOICE ist nie öffentliche API geworden - das Literal "voice" ist der Plattform-Vertrag. Identifier zweimal neu gepinnt (D-678 -> D-681 -> D-686).
  Strings: 4 x 32 Locales (skriptet per dem D-681/D-685-Muster: d686_dictation_title/summary, d686_no_voice_ime_toast, d686_tip_dictation_chip; strict-UTF-8 verifiziert inkl. escapeter fr/it/tr-Apostrophe).
  Tests: `DictationHandoffPolicyTest` +5 (0/1/n Voice-IMEs, ein Keyboard-IME ohne Voice-Subtype zählt nie), `KeyboardLayoutTest` +3 (Reihe byte-identisch bis auf den Hint; URL/E-Mail nie), `AzertyLayoutTest` +1, `SettingsMapperTest` +1, Hierarchy-Pins (Key + true-Default); volle Suite 2.755 grün (0 Fehler), assembleRelease grün. Bump 1.5.61 (746) als eigener Commit vor dem Device-Build. Geräteläufe: Plan §7 (Glyph-Look, direkter Wechsel zu Google Voice Typing, Rückkehr inkl. Tip-Chip, Passwortfeld tot, Toast-Fall, Picker-Fall, nicht-QWERTZ-Geometrie, Backup). Push fährt der Nutzer.

- **D-685 [Settings Slider Undo & Snap Steps - the settings sliders' accident protection and real snap steps: the process-scoped never-persisted burst-semantics change history (repeated grabs within the 30 s window collapse into ONE entry, the undo returns to the burst's START value per the user's rule, never an intermediate; a Standard-reset writes a fresh entry, the undo consumes), recorded at the one honest seam (OnPreferenceChangeListener on the inflated slider instances attached by a recursive screen walk - backup import, D-543 live sync and the calibration writes bypass it by construction; the import clears the history), the change snackbar (line + value with unit, the approved mock's "410 ms" form) re-shown on resume while the newest entry is under 120 s and unconsumed (dismiss deliberately does not consume - the accident moment is the swipe LEAVING the app), the bottom-slider rule (dynamic bottom padding + cover-check smooth-scroll + the pendingHighlightKey flash - the snackbar never overlays the changed row, the bottom-most slider stays operable), the rows' long-press PopupMenu at the row anchor (Rueckgaengig: burst start / Standard: XML default via the SliderDefaults registry, each offered only when it differs, never an empty menu), and the touch-drag rasters through AdaptSeekBarPreference (app:seekBarIncrement is keyboard/D-Pad-only in androidx 1.2.1 - source-verified 2026-12-23 - so this seam makes the declared 10/50/5-steps real for touch: label live-snapped, the release lands on the nearest notch through callChangeListener, a veto restores, the keyboard path stays the library's; c01_backspace_extra/c01_shift_extra at the decided 5-step (V1), the D-508 profile routed through the slider instances (V2 - an applied profile records as a fresh burst and is undoable, its snackbar suppressed) and CalibrationProfile.apply (the calibration screen's own bulk write) clearing the history)] - RESOLVED, GERÄTE-BESTÄTIGT (2026-12-23, History §708; der Nutzer: "Alles perfekt! Bitte abschließen und den Plan nach done verschieben."):**
  Origin: Nutzer-Anfrage 2026-12-23 (der Gesture-Balken-Wisch, der die App wechseln soll, verunstaltet den darunter liegenden Slider, und der bisherige Wert ist unbekannt); Plan `slider-undo-and-snapping.md` aus dem Planungs-Chat mit dem androidx-Fund (source-verified) und der Frage-Runde (V1-V4 + Wert-Anzeige mit Einheit entschieden).
  Umsetzung: `SettingsChangeHistory` / `SliderDefaults` / `SliderRowLongPress` / `AdaptSeekBarPreference` (neu), die Seams im SettingsFragment-Walk (keine handgepflegte Key-Liste, die D-301-Disziplin), Snackbar M3-inverse-Surface, `BackupImporter`/`CalibrationProfile.apply` räumen die Historie als die zwei Bulk-Writer. ZWEI Plan-Korrekturen aus dem Code: setOnPreferenceLongClickListener existiert in preference 1.2.1 NICHT (die Long-Press-Naht fährt über die eigene Row-Bindung der Slider-Klassen, `SliderRowLongPress`), und der 17er-XML-Tausch auf AdaptSeekBarPreference fuhr deshalb schon in Runde 1 (Capture-only), die Rastung als eigene Runde 2.
  Strings: 5 x 32 Locales (skriptet per dem D-681-Muster: d685_snackbar_changed / d685_undo / d685_menu_undo / d685_menu_default / d685_suffix_days; ms/%/dp sprachneutral in der Fragment-Suffix-Map, nur "Tage" ist ein echter String; UTF-8-Roundtrip verifiziert).
  Tests: `SettingsChangeHistoryTest` +8 (Burst/Kollaps/Fenster inkl. inklusiver Grenze), `SliderUndoWiringRoboTest` +3 (Recorder-Seam, Undo stellt den Start wieder her und konsumiert, Werttext), `SliderSnapTest` +5 (Raste-Mathematik: Tie-up, Tail-Clamp, Passthrough), `AdaptSeekBarPreferenceRoboTest` +4 (Increments inkl. V1-5er, Defaults captured, der Release der REAL gebundenen Row landet auf der Raste, persistiert und zeichnet auf); volle Suite 2.746 grün (0 Fehler), assembleRelease grün. Bump 1.5.60 (745) als eigener Commit vor dem Device-Build. Geräteläufe: Plan §7 (der Unfall selbst - Wisch über den untersten Slider - und die Snackbar-Unterdrückung des Cover-Falls, Rast-Gefühl inkl. V1-5er, Popup-Anker, Snackbar vs. Gestenleiste). Push fährt der Nutzer.

- **D-681 [Keyboard Height Presets - three discrete presets Compact/Normal/Tall = 85/100/115 % over the one base row height: AdaptKeyboardView's rowHeightPx derives as dp(BASE_ROW_HEIGHT_DP) x preset.multiplier, only the preset key stored (the D-301 discipline), everything downstream follows for free (onMeasure, the laid-out rects, the D-656 seeds, T-06, D-260's rowHeightPx-fraction extension, glideKeyGeometry's live-rect centres - the service's glideLayout snapshot is per stroke session, so the plan's glide verify item resolved by construction); the touch model untouched by design - T-03's zones and caps are fractions of the key's own size (the D-235 principle), a height change rescales every zone implicitly: no re-seed, no recalibration, no data migration; D-614's hysteresis dp, D-510's popup cells, the extra row's fixed 44 dp, D-508's calibration, the D-055 spacing and the inter-row gap all stay absolute (the defining slim-scope cut - the 80-120 % slider + dp-consumer migration + KeyboardScale factory shelved in the plan's §8 with the re-open triggers: a genuine user request or one-handed mode entering planning); D-only ListPreference d681_keyboard_height directly above the D-055 spacing sliders (the d486/d507/d555 precedent, D-419 current-value summary), tolerant fromKey (the BottomInsetMode pattern), same multiplier in both orientations, live sync via the settings push] - RESOLVED, GERÄTE-BESTÄTIGT (2026-12-23, History §707; der Nutzer: "Das hat einwandfrei funktioniert"):
  Origin: die Gap-Analyse (Tier 2, "Keyboard height / resize setting"); der Plan `keyboard-height-presets.md` aus dem Planungs-Chat 2026-12-21/23 mit dem ehrlichen Wertebefund (Accuracy-Framing verworfen - höhere Tasten verbreitern nichts und T-03 adaptiert den Bias bereits; der reale Wert gerankt: Bildschirmplatz, Einhand-Reichweite, Landscape-Proportionen, Barrierefreiheits-Rauschen, Switcher-Parität; null eigene Tracker-Nachfrage, HeliBoards prefs_keyboard_height_scale live verifiziert) und dem Scope-Call Variante B (schlank statt M).
  Umsetzung: `KeyboardHeightPreset` (rein) + `KeyboardHeightPresetTest` +4 (tolerantes fromKey, exakte Multiplikatoren, der 44-dp-Extra-Row-Bound als Test); Settings-Kette im d486-Shape (Store-Key + EXPORT-Order, RawSettings, Mapper, AdaptSettings, applySettings-Push, D-419-Registrierung in SettingsActivity); Hierarchy-Pins (Key + "normal"-Default in Screen-Order). Strings: 5 x 32 Locales (skriptet, CRLF durchgehend). Tests: Suite 2.728 grün, assembleRelease grün. Bump 1.5.59 (744) als eigener Commit vor dem Device-Build. Geräteläufe: Plan §7. Push fährt der Nutzer.
- **D-675 [Incognito Diagnostics Opt-In - the diagnostics settings page gains an explicit switch (C-30, d_diag_incognito_logging, directly under the D-139 log switch, dependent on it, default OFF) that decides whether the diag() choke point records lines while an incognito-effective field (platform flag or manual extra-row toggle) is focused - the reviewer-facing inversion of D-669's F3 call: with the switch off an incognito field produces NO log lines at all (the whole line stream, the D-150 password-exclusion boundary exactly), password fields stay excluded unconditionally regardless, the D-655/D-631 touch-stream lines keep their documented surface-facts boundary outside the choke point; device-local, export-excluded like the log switch; the round also swaps the incognito toggle's glyph - 🕶 read as "three dots" at the corner of the eye, now 🕵️ (U+1F575+VS16, the complete hat+collar+sunglasses head, part of the D-664 RGI set)] - RESOLVED, GERÄTE-BESTÄTIGT (2026-12-22, History §706 + Nachbesserungs-Addendum; der Nutzer: "Perfekt, funktioniert. Bitte abschließen."): Nutzer-Anfrage zur F-Droid-Reviewer-Festigkeit von D-669s F3-Call. Diag-Choke-Point konsolidiert auf einen diagLineAllowed-Term (Aufnahme, kein Passwortfeld, kein Inkognito-Feld außer explizit erlaubt), SwitchPreferenceCompat mit dependency auf den Log-Schalter, SettingsMapperTest +1 (Default aus, Pass-through), Hierarchy-Pins. Strings × 32 (die UK-Summary trug ein unmaskiertes пам'яті-Apostroph - der Ressourcen-Compiler fing es). 2.716 Tests grün in beiden Varianten. Bump 1.5.56/741 -> 1.5.57/742 als eigener Commit vor dem Device-Build. Kein eigener Plan (Mini-Runde: ein Schalter, ein Gate-Term, zwei Strings) - dokumentiert in Topics/History/Progress. Commits: (a) Code + Strings + Topics-Zeile, (b) Bump, (c) Docs. Push fährt der Nutzer.
  NACHBESSERUNG (2026-12-22, Geräte-Feedback: "Das Setting ist da, hat aber keine Wirkung - das Log wird munter weiter aufgezeichnet"): der D-675-Gate saß nur am Service-Choke-Point; die Touch-Stream-Zeilen (AdaptKeyTouch, D-655/D-631) liefen direkt in DiagnosticLog.record und trugen das Log-Volumen weiter. Fix an der SENKE: DiagnosticLog.incognitoSuppressed (volatil), gesetzt bei jedem Feldwechsel/Toggle/Settings-Reload - record() droppt und active() liest false, das ganze Log geht still, auch die Debug-Logcat-Diagnostik pausiert; kein retroaktives Clear (D-651-Ehrlichkeit). DiagnosticLogRoboTest neu +5 (Robolectric für SystemClock); 2.721 Tests grün in beiden Varianten. Der 742er war schon installiert - Nachbesserungs-Slot 1.5.58/743. Commits: (a) Fix + Tests, (b) Bump, (c) History-Addendum.
- **D-674 [Calculator Evaluation (=) - the bare `=` commits verbatim everywhere AND arms the one additive evaluation chip: backward term-boundary walk (SignFlip precedent) + recursive-descent grammar (locale decimal separator, + − × ÷ /, ^ right-assoc above unary minus, implicit multiplication, superscript powers, % postfix ÷100, ° as a degrees annotation, sin/cos/tan/log with last-wins deg/rad tokens and the degrees default, lowercase letter-run segmentation so "degsin30" parses while blog/Rad/radar/tangent/logic reject), 12-significant-digit result formatting (0,1+0,2 → 0,3, ASCII minus, no scientific notation), the chip tap inserting the result behind the committed `=` (typed spaces kept as-is, one mirror space when whitespace sat immediately before the `=`), the chip surviving spaces and whitespace-only backspaces behind the `=` and dying on non-whitespace input, backspace past the `=`, caret away, field change or a fresh `=`, ÷0/∞/NaN as an error chip (one new string × 32), unparseable terms staying literal without a chip, A-07 never arming and nothing learning (the six function tokens locked out in learnWord AND learnWordStrong), field gates login/URL/no-suggestions/password (D-650 hygiene, the one deliberate narrowing of the plan's literal "any field"), no setting, no new keys, D-635 untouched, C-09-off leaving prose without the `=` (documented dependency)] - RESOLVED, GERÄTE-BESTÄTIGT (2026-12-22, History §705; der Nutzer: „Jetzt funktioniert es wunderbar. Bitte abschließen und den Plan nach done verschieben.“) - die §13-Checkliste bestätigt inklusive der Round-1-Nachbesserung (der Grenz-Walk beendet den Walk am nicht-segmentierenden Letter-Run statt den Term zu verwerfen):**
  Origin: die Gap-Analyse (Tier 3, "Calculator evaluation (=)", S-M); der Plan `calculator-evaluation.md` aus dem Planungs-Chat 2026-12-21/22 mit den verbindlichen Nutzer-Calls (additiver Chip statt Commit-Ersatz, Ein-Handler-ueberall statt Feld-Gates dank der 0-links-`=`-Korrektur, Leerzeichen-/Backspace-Überleben hinter dem `=` als feste Vorgabe, ^ rein, Fehler-Chip mit Meldung).
  Umsetzung: `MathTerm` (rein, SignFlip-Praezedenz) + `MathTermTest` +63; Service: der Abfangpunkt am Ende von `handlePunctuationDelimiter` (der eine Punkt, den Mathe-Seiten-Tap UND der Zahlenreihen-0-links-Slide erreichen; Login/URL/Keine-Vorschlaege fegen vorher ab), `showCalcEvalChip` als viertes Geschwister der Delimiter-Kette (ein Space hinter dem `=` re-assertiert statt zu loeschen), der `CALC_EVAL`-Kind im SuggestionController (direkt gebaut, nicht in STALE_BAR_WORD_KINDS, Anchor-Re-Derivation an jedem Render und beim Tap - D-657-Disziplin), Lern-Sperre x 2, clearSuggestions-Raeumung.
  Strings: `d674_calc_not_computable` x 32 Locales (nach der d670-Tip-Zeile je Datei, dominierendes EOL, CRLF durchgehend).
  Tests: `MathTermTest` +63 (Grenz-Walk, Grammatik-Matrix, Locale, Formatierung, Anker, Lern-Set); volle Suite 2.712 gruen (0 Fehler), assembleRelease gruen. Bump 1.5.56 (741) als eigener Commit vor dem Device-Build. Geraetelaeufe: Plan §13. Push faehrt der Nutzer.
  NACHBESSERUNG (Geräte-Runde 1, 2026-12-22): der Grenz-Walk rejectete den ganzen Term, wenn ein Letter-Run nicht segmentierte (return null statt break) - „Das ist 15 + 13 =“ armierte nie, während roh „15 + 13 =“ ging (der Tap insertierte korrekt „ 28“: Mirror-Space + Ergebnis); Fix: der nicht-segmentierende Run BEENDET den Walk (Reset auf die Position nach dem Run), der gesammelte Term bleibt; MathTermTest +3, Suite 2.715 grün; derselbe unveröffentlichte 1.5.56-Slot, kein zweiter Bump.

- **D-670 [Double-Space → Period - the classic smart punctuation gesture (Gboard/SwiftKey muscle memory, grep-verifiziert vorher abwesend): a second Space within the shared doubleTapDelayMs window (G-05, already D-348's/D-361's) after a space landed converts that trailing space into a sentence period by BECOMING a period commit (deleteSurroundingText(1) + handlePunctuationDelimiter('.')), so the D-416 pending auto-space arms (the space-key dot lights: the gesture's visible confirmation), the §6 capital arms live, D-651 cuts the chain, D-370 carries, and the non-whitespace commit forecloses the A-07/D-348 window on its own (D-265's rule in finalizeAndCommit); no new state kind, no ". " write, cleanup = one Backspace (A-12 mark rule); precondition read fresh from the document: trailing char must be the written space and the char before it a word character (letter any script or digit - the "1. " idiom; D-320 untouched); punctuation/second space never trigger ("Wort." + Space + Space stays "Wort.  ", never ".."); T-05 letter-ambiguous tap never converts; D-489-mirror break sites (any other keystroke, long-press/popup alternative, D-269 selection consumption, genuine external caret move with the D-123 echo exempt, field change); chip/glide suggestionTrailingSpace arms a valid first space; pendingSuggestionSpace disarmed before the pre-delete (D-29's eater must not double-delete); the accepted corner: an autocorrected word + immediate gesture loses the one-gesture revert (user call); no conversion in URL/email/login/no-suggestions/password fields (D-650 field concept), incognito deliberately NOT gated (D-669 left the auto-space line unchanged); C-29 default on in Key behaviour beside the delay slider, whose summary names the new consumer; one tip armed at the first successful conversion; NO feature-catalog entry (the D-661 editorial bar: standard-keyboard behaviour never earns one - planning correction before implementation); D-416 materialisation sites deliberately NOT window anchors (composing guard makes them unreachable)] - RESOLVED, GERÄTE-BESTÄTIGT (2026-12-21, History §704; der Nutzer: "Funktioniert perfekt. Bitte abschließen und den Plan nach done verschieben.") - die §8-Checkliste bestätigt inklusive der Round-1-Nachbesserung:**
  Origin: die Gap-Analyse (Tier 1, "Double-space → period", S); die drei Kern-Calls im Planungs-Chat (F1-A Punkt-Commit statt physischem ". ", F2-B Buchstaben+Ziffern, F7 Default ON); die Plan-Nummer von D-669 auf D-670 umgezogen (die Inkognito-Runde hatte die Nummer inzwischen belegt).
  Umsetzung: `DoubleSpacePeriodPolicy` (rein, DeferredSpacePolicy-Präzedenz) + `DoubleSpacePeriodPolicyTest` +13; Service: `lastSpaceWriteTime` neben `lastBackspaceTime`, Konvertierung im KeyCode.SPACE-Zweig, Bruchstellen (handleKey-Kopf, handleLongPress, handleLongPressAlternative, consumeSelection, onStartInput, onUpdateSelection-Caret-Move mit D-123-Ausnahme), Bewaffnung an Space-Zweig + den sieben Chip/Glide-Commit-Stellen (pendingSuggestionSpace-Muster), `FeatureTipId.DOUBLE_SPACE_PERIOD`; Settings KEY/DEF_DOUBLE_SPACE_PERIOD in Store+Mapper+toAdaptSettings+EXPORT-Order, settings_keys.xml-Schalter unter dem Delay-Slider; Strings × 32 (d670_title/_summary/_tip + double_tap_delay_summary-Erweiterung je Sprache, dominierendes EOL je Datei; AAPT-Falle: das "?"-Präfix des ersten Tip-Texts parst als Theme-Attribut-Referenz - die Hauskonvention ist ✨, gefixt über alle 32).
  Tests: `DoubleSpacePeriodPolicyTest` +13; volle Suite grün (2.649 Tests, 0 Fehler, Debug-Variante). Bump 1.5.55/740 als eigener Commit vor dem Device-Build. Geräteläufe: Plan §8 (13 Punkte: schnelles/langsames Doppel-Space, der D-416-Fall, Ziffern/Dezimalstellen, Feld-Gates, Selection, Ein-Backspace-Cleanup, die §4.7-Autocorrect-Ecke, Chip-Trigger, Tip, C-28/C-29-Schalter, D-651-Sauberkeit). Push fährt der Nutzer.
  NACHBESSERUNG (Geräte-Runde 1, 2026-12-21): die Geste feuerte nie — der onUpdateSelection-Caret-Move-Bruch nullte das Fenster am eigenen Commit-Echo des ersten Spaces (das D-123-Flag trägt nur Chip-Commits, bei normalem Tippen war es aus); 183 ms Abstand im Log, das zweite Space fiel gewöhnlich durch. Fix: der Bruch liegt jetzt in reclaimWordAtCarets Genuine-Move-Zweig unter der Ledger-Eigen-Commit-Prüfung, onUpdateSelection bleibt bruchfrei (D-489: Caret-Taps brechen das Paar nicht); derselbe unveröffentlichte 1.5.55-Slot, kein zweiter Bump; Suite 2.649 grün.


- **D-669 [Incognito Flag Compliance + Manual Incognito Toggle - IME_FLAG_NO_PERSONALIZED_LEARNING becomes its own field mode in the D-650 (Password Field Hygiene) architecture (decoded from imeOptions, NOT inputType, beside isPasswordField - javap-verified 0x1000000 against android-35), consolidated into the derived shield terms (incognitoEffective / learningSuppressed / candidatesBundledOnly / touchLearningAllowed) instead of scattered ifs: a flagged field LEARNS nothing (learnWord/learnWordStrong/reinforceFromTier3 incl. PendingLearnStore, credential capture, the G-04 blacklist writes, the D-646 store writes behind the kept double-shift flip) and READS nothing personal (the provider's per-call bundledOnly gate: learned-only candidates dropped, the learned frequency/bigram boosts and the personal trigram pass skipped, surfaces resolved bundled-only, continuation memo keyed with the flag), touch-zone learning freezes write-only (the typing profile AND the learned zones keep driving resolution - an incognito field stays fully usable), diagnostics deliberately keep logging (user call, documented for reviewers), and the extra row carries the incognito toggle (Slot 2 next to the credential button, control AND indicator: the flag auto-presses it, the manual session persists across fields and pins the row open as the explicit §48 exception, a tap in a flagged field sets a per-field OFF override that dies at every field change, deactivation closes the row after a 350 ms visible beat, swipe-down suspended while pinned, the credential toggle cannot override the mode); the feature overview gains entry f50 "Incognito fields learn nothing" directly below f46 in Security & control] - RESOLVED, GERÄTE-BESTÄTIGT (2026-12-21, History §703; der Nutzer: "Perfekt! Schließe den Plan bitte ab und verschiebe ihn nach done."): die Gap-Analyse (Tier 2, "Incognito flag compliance", S) als Ursprung, Plan `incognito-flag-compliance.md` nach done/ verschoben (ABGESCHLOSSEN-Header).
  Design-Calls (Planungs-Chat 2026-12-21): F1-B (nichts Persönliches weder Ein- noch Ausgang; der Mini-LLM bleibt aktiv, reine Inferenz), F2-A Touch-Zonen frieren (Nutzer-Call gegen die Empfehlung, write-only geschärft: Seed + gelernte Zonen wirken weiter, "sonst könnte ein Incognito-Feld unbenutzbar werden"), F3-B Diagnostics loggt weiter (Nutzer-Call gegen die Empfehlung, datiert dokumentiert), F4 der Toggle als Kontrolle und Indikator, F5-B abgeleitete Schutzbegriffe statt verstreuter ifs, F6-A reine Policy-Klasse statt Robolectric-Harness; fünf nachgeschärfte Calls (Session-Persistenz + Pinning, Feld-Override, sichtbarer Close-Beat, Credential-Toggle absolute Flag-Grenze, 🕶-Glyph mit Vektor-Fallback).
  Umsetzung: `IncognitoPolicy` + `IncognitoPolicyTest` +11 (Flag-Dekodierung, der Fünf-Zeilen-Tap-Tisch, die Schutzbegriffe), Service-Gates (learningSuppressed an den Lernpfaden, candidatesBundledOnly über sieben Provider-Methoden mit PipelineSnapshot/CommitPlanKey-Fassung), 5 Provider-Read-Gate-Pins, Extra-Row-Slot-Verschub über die slotMarginStart-Mechanik, `d669_extra_row_incognito` + das f50-Paar × 32 Locales (fr/it/pl/uz-Apostrophe als Escape-Fälle); 2.636 Tests grün in beiden Varianten, assembleRelease grün. Bump 1.5.54/739 als eigener Commit vor dem Device-Build; der f50-Katalog-Eintrag und die beiden Nachbesserungen (350-ms-Close-Beat, korrigierter Katalog-Text "Tipp-Profil und gelernte Zonen wirken, nur ihr Lernen pausiert") fahren im selben unveröffentlichten Slot. Die CRLF-Lektion (das erste Strings-Skript schrieb die 32 Dateien LF statt CRLF - Ganzdatei-Diffs, verlorene blame-Zuordnung; die Fixup-Rebase scheiterte an der Baum-Reihenfolge, dann byte-genauer Wiederaufbau der vier Runden-Commits vom Intro aus): in History §703 dokumentiert. Commits: (a) Intro, (b) Code, (c) Bump, (d) Docs, (e) Abschluss. Push fährt der Nutzer.
- **D-667 [Feature Overview: Emoji Entry] - RESOLVED, device-confirmed 2026-12-28 (IMPLEMENTIERT 2026-12-20, History §702): der Katalog-Eintrag "Emoji Panel durchsuchen" (f35) wird zum Emoji-Panel-Eintrag verallgemeinert - der Titel trägt die reale Zahl ("Fast 4.000 durchsuchbare Emojis"; der Datensatz ist das exakte RGI-Set mit 3.963 Einträgen, das Keyword-Asset deckt 3.963/3.963 ab), und die Beschreibung geht ins Detail: komplettes offizielles Set in neun Kategorien, durchsuchbar auf Deutsch UND Englisch durch Eintippen eines Worts im Panel; Favoriten, die sich aus der Benutzung bauen (aufsteigen/fallen, Top 6 verfallen nie, Löschen per Langdruck nach Bestätigung); und der 👋-Tab mit dem gemerkten Ton-Umschalter. Text-Refresh in place nach der D-661-Schranke (weiterhin 42 Einträge, gleicher Sektions-Slot), f44 (Emoji-Taste) bleibt eigenständig. Base-EN + DE von Hand, 30 Entwurfs-Übersetzungen per CRLF-erhaltendem Skript (fr/it-Apostrophe als einzige Escape-Fälle - der erste Lauf doppelt-escapte sie, der Ressourcen-Compiler fing es). Kein Test pinnt die Werte; UiLocaleConsistencyTest grün, volle Suite 2.620 grün (0 Fehler), assembleRelease grün. Derselbe unveröffentlichte 1.5.53-Slot, kein Bump. Commits: (a) Strings, (b) Docs. Push fährt der Nutzer.
- **D-666 [Emoji Panel Reorg] - RESOLVED, GERÄTE-BESTÄTIGT (2026-12-20, History §701 + Abschluss-Addendum; der Nutzer: "Der Rest des Planes ist mit den Nachbesserungen jetzt perfekt."): eine persönliche Liste statt zweier, Favoriten vorne, Auswahl-Rahmen auf jedem Tab, Favoriten V2 (Nutzungszähler + Verfall + Floor-Regel statt Seed-Flag), der Ton-Umschalter entmassert PEOPLE_BODY (2.430 -> 402 Zellen), der Recents-Tab samt Codepfad ist weg.**
  Der Plan `emoji-panel-reorg.md` (PLAN FINAL, §0-Calls beantwortet: Seed 👍 😉 😀 😂 ❤️ 🙏, Zahlen 2/14/60, alte D-665-Favoriten verworfen + frischer Seed) ist in drei Code-Commits gefahren: (a) Favoriten V2, (b) Panel-Neuordnung, (c) Lösch-Chip + Recents-Räumung.
  (a) `FavoriteEntry(emoji, count, lastUsedDay)`; `recordUse` lässt Favoriten nur durch Nutzung wachsen (Eintritt unsichtbar@1, sichtbar ab 2 - die W-02-Präzedenz), `visible` rankt nach der D-411-Halbwertszeit (count × 0.5^(idleDays/14), Ranking-only, der gespeicherte Zähler bleibt roh), `sweep` verjährt nach 60 Idle-Tagen schwächste-zuerst, aber nie unter die Floor-Regel n = 6 (die aktuellen Top-n verfallen nie - der Nutzer-Gegenvorschlag, kein Flag, keine Immun-Zweige; explizites Löschen darf darunter, danach füllt nur Nutzung), Kappe 64; Seed = die sechs vereinbarten Emojis mit Zähler 8 als GANZ NORMALE Entries beim ersten leeren Stand (Store-seitig gepinnt), der alte D-665 String-Array-Stand wird beim Laden verworfen (Call 3); der Ton-Key (0..5) wohnt in derselben Prefs-Datei.
  (b) Der 🌟-Tab ist dauerhaftes Bar-Mitglied, das Panel öffnet JEDES Mal auf Favoriten (`showFavoritesTab()` aus `setSurface(EMOJI)`, kein Zustands-Gedächtnis); der gewählte Tab trägt Rahmen+Füllung (`framedTabBackground`-Paar, D-644), die Suche bleibt dauerhaft gerahmt und nie ausgewählt (D-318); PEOPLE_BODYs D-664-Chip-Zeile ist durch die Ton-Zeile ersetzt (✋ + die fünf Ton-Hand-Glyphen, Tags tone:0..5, selektierter Chip geframt, nur im People-Tab), und ihr Grid zeigt die Ton-Familien-Dedup statt der rohen 2.430 Zeilen: eine Zelle je Ton+FE0F-stripped Key - **402 auf dem echten Datensatz, nicht die Plan-419** (die Roh-Zählung doppelt-zählt exakt die 17 FE0F-Quirk-Basen, deren FE0F-loose Ton-Formen 🖐🏻-Klasse in die 🖐️-Basiszelle gehören müssen - sonst zeigt der Umschalter dasselbe Emoji doppelt; dokumentiert in Spec + History); Ton-Wechsel tauscht nur die sichtbaren Zelltexte in place (Zellzahl/Reihenfolge konstant, Scrollposition stabil per Konstruktion), der Ton wird gerätelokal gemerkt, Commits schicken die ANGEZEIGTE Variante; der Long-Press lebt nur noch im Favoriten-Grid (Kategorie-Zellen sind wieder plain Tap-Ziele), und das PEOPLE_BODY-Tab-Icon ist 👋 (die Geräte-Beobachtung "Smiley mit Haaren" war das alte 🧑-Icon).
  (c) Der Lösch-Fluss: Favoriten-Long-Press armiert den Takeover-Chip `<emoji> · "Löschen bestätigen"` (der Nutzer-Wortlaut, ein neuer String × 32 Locales, CRLF-erhaltend per Skript; `FAVORITE_DELETE`-Kind, Confirm-Rot + Bold - die D-488-Urgenz, keine neue Farbe; re-asserted über die showSuggestions-Takeover-Branch gegen Echo-Renders, bewusst NICHT in STALE_BAR_WORD_KINDS - er wirkt auf den Favoriten-Speicher, nicht auf Composing); der Tap ist der EINE Write (raus, auch unter die Floor - ein gelöschter Seed kehrt später als normaler Zähl-Entry zurück), verworfen wird von jedem Tab-Wechsel (Panel-Callback), Panel-Schließen (setSurface weg von EMOJI), Feldwechsel (onFinishInput) und jeder anderen Leisten-Nutzung; ein Pending, nie eine Liste. Die Recents sterben end-to-end (das M5-Muster): `RecentEmojis.kt`, `RecentEmojiStore.kt`, `RecentEmojisTest` gelöscht, Service-Feld/Ladestelle/Commit-Dreiklang raus - die Uhr ist weg, der Stern ist die eine Liste.
  NACHBESSERUNG (§8, 2026-12-20, Geräte-Feedback zur Umsetzung; derselbe unveröffentlichte 1.5.53-Slot, kein neuer Bump): (1) die Unterkategorien-Schalter fliegen komplett - der D-664-Chip-Mechanismus hatte als Kategorie-Gruppierung überlebt; jetzt zeigt jede Kategorie-Tab ausschließlich ihre volle Liste, der Panel-Konsum von subgroupBlocks ist weg (das Modell behält die Blöcke), und die einzige zweite Zeile überall ist die People-Ton-Zeile (Anzeigefarbe, nie Liste). (2) Die Ton-Zeile liest sich als Steuerleiste (Variante A, Question-Tool): solid modifierKeyBackground-Feld, inaktive Glyphen im keyHint-Grau gedimmt, der gewählte Ton hell hinter seinem Rahmen; das Feld fährt im Skin mit. (3) Favoriten-Tint nur außerhalb der Favoriten-Seite (dort ist jede Zelle per Definition Favorit - Rauschen); der Tint bleibt das Signal der Kategorie-Grids. (4) Die Suche ist ein schlichter Tab - der D-318-Rahmen bewusst rückgenommen (D-451-Präzedenz, im History-Anhang dokumentiert); der Ausgewählt-Rahmen ist das einzige Auszeichnungssignal, der Such-Fluss unangetastet. (5) SYMBOLS-Icon ⭐ -> ✅ (Question-Tool): 🌟 und ⭐ kollidierten fast identisch und 🌟 liegt sogar in der Smileys-Gruppe; ✅ ist ein Symbol-Gruppen-Emoji und nichts sonst trägt es. Tests: die Chip-Pins auf 'keine Unterkategorien-Zeile außer People-Ton', Variant-A-Pins (Feld, Dimm-Split, Skin-Nachzug), Favoriten-Seite ohne Tints, Tab-Leiste ohne Such-Rahmen, Icon-Pins 👋/✅. Volle Suite 2.620 grün (0 Fehler), assembleRelease grün. Commits: (a) Code + Tests, (b) Docs; die §7-Geräteläufe umfassen die fünf Punkte.
  Tests: `FavoriteEmojisTest` V2 (Zähler, unsichtbar@1, Kappe, Schwelle 2, Halbwertszeit-Überholen, Sweep-Grenze + Floor inkl. "alle n verfallen" + explizit unter die Floor, Seed), `FavoriteEmojiStoreRoboTest` V2 (Format-Roundtrip, Seed-on-Empty, korrupt -> Seed, D-665-Format -> Seed, Sweep mit Zurückschreiben, Ton-Key + Clamp), `EmojiPanelViewRoboTest` neu (Tab-Bar-Glyphen, showFavoritesTab + Frames + Skin-Überleben, People-Dedup inkl. FE0F-Quirk-Merge, Ton-Swap bei konstanter Länge/Reihenfolge, angezeigte Variante als Tag, Ton-Zeile nur im People-Tab, Ton-Überleben über den Tab-Roundtrip, Tap-Schutz beim Favoriten-Update, Lösch-Long-Press nur im Favoriten-Grid, Tint). Service-Glue (Arm/Tap/Discard) harness-frei nach der Hauskonvention. Volle Suite grün ((a) 2.618, (b) 2.625, (c) 2.619 - die 6 Recents-Pins sind mit ihren Subjekten gestorben), `:app:assembleRelease` grün je Commit. Bump 1.5.53 (738) folgt als eigener Commit vor dem finalen Build; Geräteläufe: Plan §7 (öffnet auf Favoriten mit den sechs Vorbelegungen, Einmal-Exot kommt nicht nach vorn, Floor hält bei 6, Long-Press-Chip + Tap löscht auch darunter, People 402 Einträge mit Ton-Zeile ohne Scroll-Sprung, Ton überlebt den Neustart, Suche unverändert, keine Uhr mehr) - ALLE bestätigt, inklusive der fünf §8-Punkte. Der Plan ist mit dem ABGESCHLOSSEN-Header nach done/ verschoben (History §701 + Abschluss-Addendum). Push fährt der Nutzer.

- **D-665 [Emoji Favorites] - RESOLVED, device-confirmed 2026-12-28 (IMPLEMENTIERT 2026-12-20, History §700): Langdruck auf jeder Panel-Zelle toggleiert den Favoriten (nie Commit), ein 🌟-Tab neben "Zuletzt benutzt" existiert nur solange Favoriten existieren (null Strings), die Tasche ist ein dezenter Skin-Palette-Fill (D-644), persistiert im RecentEmojiStore-Spiegel (gleiche Datei, eigener Key, JSON, Cap 64, neuester zuerst).**
  Ursprung: die Organisations-Anforderung aus dem Planungs-Chat zu issue #38 (2026-12-19, Nutzer-Wortlaut im D-664-Record) - der MRU-Recent-Tab verblasst per Design, Favoriten sind die fehlende Kuratier-Schicht; eigenständiger Plan (`emoji-favorites.md`), unabhängig von D-664 shippbar, eine Runde danach gelandet.
  Mechanik: `FavoriteEmojis` (rein, RecentEmojis-Spiegel) - `toggle`: vorhanden -> entfernt (Reihenfolge des Rests unberührt), fehlend -> vorne eingefügt, der 65. verstößt still den ältesten; Favoriten speichern exakte Emoji-Strings (Datensatz-Rebuilds können sie nie korrumpieren, die freie-Strings-Regel der Recents). `FavoriteEmojiStore` wortgetreuer RecentEmojiStore-Spiegel (gleiche Prefs-Datei `adaptkey_emoji`, Key `"favorites"`, JSON-Array, korrupt -> leer). Bewusst NICHT im Settings-Backup: gerätelokal wie die Recents daneben.
  Panel: 🌟 statt des Plan-⭐ (das ist seit D-664 das SYMBOLS-Tab-Icon, zwei gleiche Tabs lesen sich als einer); Grid über die gleiche newGrid/fillGrid-Zell-Wiederverwendung; jede Zelle trägt einen Long-Press, der den Host um den Toggle bittet und die Geste KONSUMIERT (Commit-Klick kann nie folgen - Robo-Pin über die ganze Geste); der Favoriten-Look ist der ganze Badge: dezenter Fill aus der Skin-Palette (`emojiFramedTabFill`), gesetzt an fillGrids drei Änderungsstellen (der Tag-gleiche Skip-Pfad behält seinen Hintergrund), neu gesetzt bei Favoriten- und Skin-Wechsel.
  Service: `toggleFavorite` spiegelt das Recents-Trio (rein -> Store -> View-Push); der Haptic ist `keyboardView.fireCorrectionHaptic()` - die CORRECTION-GeVier-Stufe der bewussten Auswahl (gleiche Bekräftigung wie Chip-Annahme/L-05-Alternative, D-396-followup v3) inkl. des ganzen D-396-Maschinwerks (C-13-Gate + System-Slider); das Panel selbst trägt keine Haptics - die konkrete Lesart des Plan-Satzes "rides the panel's existing haptic convention".
  Tests: `FavoriteEmojisTest` +8, `FavoriteEmojiStoreRoboTest` +4, `EmojiPanelViewRoboTest` +5 (Toggle/Tint/Tab, newest-first mit Entfernung aus dem Favoriten-Grid, Leeren blendet den Tab aus und fällt auf Recent zurück, je-Zelle-Tint, Skin-Wechsel re-tintet) - mit der für Folge-Gesten-Tests notierten Robo-Lektion: die View-eigene Pre-Pressed-Kette ist hier eine GEPOSTETE Kette (CheckForTap -> CheckForLongPress), der erste Scheduler-Drain setzt den Press und postet die Long-Press-Prüfung, erst der ZWEITE führt sie aus; der Test-Helper drainiert zweimal. Volle Suite 2.606 grün (0 Fehler), assembleRelease grün. Abschluss-Bump 1.5.51 -> 1.5.52 (736 -> 737) als eigener Commit vor dem Device-Glance-Build. Geräteläufe: Plan `emoji-favorites.md` §7 (Langdruck-Cue + Tint + Tab-Erscheinen, Persistenz über Neustart/Reboot, der 65er-Cap, Entfernen im Favoriten-Tab, Tippen unverändert, Skin-Wechsel-Re-Tint). Push fährt der Nutzer.
- **D-664 [RGI Emoji Dataset] - RESOLVED, device-confirmed 2026-12-28 (IMPLEMENTIERT 2026-12-20, History §699): der Emoji-Datensatz wird zur vollen offiziellen RGI-Liste (3.963 fully-qualified Emojis aus Unicode's emoji-test.txt, Build 2026-04-30) - alle Hauttöne, Keycaps 1️⃣..🔟, ZWJ-Sequenzen und Flaggen inklusive; Codepoints only, nie Bilder (F-Droid-sauber per Konstruktion, Unicode License v3 Attribution in CREDITS.md).**
  Ursprung: GitHub issue #38 (besenstue, 2026-12-16; die Lizenzfrage "fair use" im Issue durch die Analyse beantwortet: keine Noto-Bilder im Paket, also nie deren OFL/Apache-Pflichten). Bestands-Audit: die Handliste von 508 Einträgen war strikt single-codepoint (0 Hauttöne/Keycaps/ZWJ/Flaggen) und lückenhaft selbst bei alten Emojis (Nerd Face 2015, Skull/Collision 2010 fehlten). Scope-Calls des Planungs-Chats (2026-12-19): komplettes RGI-Set, ALLES ausliefern ohne SDK-Filter (Tofu auf Android <13 akzeptiert und dokumentiert - Messenger rendern eigene Fonts), Organisation als Kernanforderung (Kategorien/Filter/Suche gestärkt, Favoriten als eigener Plan `emoji-favorites.md`/D-665).
  Daten: `scratchpad/build_emoji_dataset.py` neu (nur `; fully-qualified`-Zeilen - schließt die Component-Gruppe und alle Nicht-RGI-Formen per Konstruktion aus; Gruppen->Kategorien-Mapping; Datei-Reihenfolge bewahrt: Basis-Emoji sofort vor seinen fünf Hautton-Varianten, Subgroup-Blöcke kontiguierlich; harte Validierungen: Duplikate, VS16-stripped-Kollissionen, unbemappte Gruppen, Zeilenzahl-Reconciliation); `scratchpad/build_emoji_keywords.py` erweitert (CLDR `annotationsDerived` zusätzlich zu `annotations`, Vorrang je Emoji, VS16-stripped Join) - Coverage 3.963/3.963, null Lücken. Schema: 3 Spalten (Kategorie, verbatim Emoji, ASCII-Subgroup-ID, nie nutzersichtbar).
  Code: `EmojiCategory` 7 -> 9 (SMILEYS_PEOPLE -> SMILEYS + neues PEOPLE_BODY + neues FLAGS; Icons an ihre Gruppen re-genagelt: SYMBOLS ❤ -> ⭐, TRAVEL_PLACES ✈ -> ✈️); `EmojiDataset`/Parser mit SubgroupBlock-Slices (ein Parse, beide Sichten); `EmojiPanelView` bekommt die Chip-Zeile je Kategorie-Tab ("alle"-Chip = Tab-Icon + ein Emoji-Glyph-Chip je Block, Nachfüllen über das zell-reuse fillGrid hinter Content-Gleichheits-Guard; momentaner View-State, nie persistiert, Tab-Tap resettet, versteckt bei Einzelblock-Kategorien und auf dem Recent-Tab; selektierter Chip im Framed-Tab-Skin-Paar D-644 - null neue Farben, null neue Strings; Panel-Gesamthöhe unverändert 44+30+186 = alte 260).
  Bewusst nicht gebaut: SDK-Filterung (Entscheidung 2), RecyclerView-Recycling, Subgroup-Text-Labels (wäre 32-Locale-Strings), Langdruck auf Grid-Zellen (D-665s Geste), der Chunked-Fill-Fallback (wartet auf die Geräte-Messung von PEOPLE_BODYs ~2.430-Zellen-Erstöffnung). Präsentationsform-Notiz: Einträge jetzt als vollqualifizierte FE0F-Sequenzen; Recents sind freie Strings ohne Datensatz-Filter (verifiziert) und überleben byte-identisch, keine Migration.
  Tests: EmojiDatasetParserTest auf das 3-Spalten-Schema umgeschrieben (byte-identische Sequenzen, Block-Akkumulation, Block-Tiling); neues EmojiDatasetAssetTest auf die echten Assets (3.963 gesamt + die Builder-Zahlen je Kategorie, keine Duplikate, Blöcke kontiguierlich + tiling, Keyword-Asset deckt den Datensatz exakt der Reihe nach ab - die Vollabdeckungs-Garantie, da der Keyword-Parser nur term-tragende Zeilen speichert; die Issue-Emojis vorhanden und auffindbar); EmojiPanelViewRoboTest +4 Chip-Pins mit dem Tap-Helper neu hinter der Chip-Zeile. Volle Suite 2.589 grün (0 Fehler), assembleRelease grün, das gebaute APK trägt beide Assets mit 3.963 Einträgen (verifiziert). Abschluss-Bump 1.5.50 -> 1.5.51 (735 -> 736) als eigener Commit vor dem Device-Glance-Build. Geräteläufe: Plan `emoji-rgi-dataset.md` §7 (Tab-Leiste mit 9 Tabs, PEOPLE_BODY-Erstöffnung feel/timed, Hauttöne bis in die Chat-App, Keycaps unter SYMBOLS, Flaggen inkl. Subdivisions, ⭐-Icon, Suche "nerd"/"salute"/"melting"/"monocle"/"collision", Recents-Überleben, Chip-Verhalten). Push fährt der Nutzer.
- **D-661 [Feature Overview Categories - die Übersichtsseite "Was AdaptKey alles kann" wird kategorisiert und nach Wichtigkeit geordnet: sechs Sektionen mit Kopfzeilen (Das Prinzip / Sicherheit & Kontrolle / Korrektur & Rechtschreibung / Tippen & Komfort / Sprachen / Zwischenablage & Extras), f01 führt ("Die App heißt AdaptKey"), die D-518-Fußnote steigt als f49 "Eine Seite für alles" zum Eintrag auf, f16 rückt vor ihre eigenen Wirkungen (f48 Kasus-Chips, f15 Nächste-Wort-Vorhersage); Zusammenlegungen f34 in f13 (ein Fall-Feature, zwei Gesten), f31 in f14 (ein Zwischenablage-Feature), f43 in f28 (Versionen/Qualität als Schlusssatz); Umformulierungen f04 (Doppel-ODER-Einfach-Backspace je nach D-348-Schalter), f07 ("Zahlenreihe ein- oder ausblenden" - die Umschaltbarkeit ist der Punkt), f17 (bescheidener "Automatischer Sprachwechsel", gilt seit D-398 für jede installierte Sprache), f20 ("Optional: E-Mails und Namen aus Kontakten", ContactNamesSource trägt die Namen längst); raus: f05/f06 (Langdruck-Popups sind Standardverhalten, die Feature-Hinweise erklären sie im Moment des Nutzens) und f41/f42 (App-Verhalten, keine Katalog-Funktionen) - 48 Einträge werden 42, FeatureOverviewActivity rendert Sektions-Kopfzeilen, alle 32 Sprachdateien angepasst] - IMPLEMENTIERT (2026-12-19, History §697): FeatureCatalog.kt (SECTIONS mit sechs Kategorien, ENTRIES als flatMap darüber), FeatureOverviewActivity.kt (Kopfzeilen-View je Sektion, der Fußnoten-Block fällt weg), values/strings.xml per Hand, alle 31 Übersetzungsordner über das byte-level-Skript scratchpad/d661_strings.py (35 Änderungen je Datei: 20 Zugaben/Ersetzungen, 15 Entfernungen); der erste Lauf steckte die cat-Zugaben in umgekehrter Reihenfolge hinter den Anker (jede direkt nach d89_learn_more) - git-restore der 31 Ordner, zweiter Lauf mit rückwärts iterierten Zugaben, XML-/Anker-/CRLF-Check über scratchpad/d661_verify_strings.py (32 mal ok) und der UiLocaleConsistencyTest grün. FeatureCatalogTest um den Sektions-Check erweitert (flatMappingsleichheit, unique Sektionstitel), der RoboTest zählt ENTRIES + SECTIONS + Reset-Link und prüft Kopfzeile sowie ersten/letzten Eintrag. Gezielte Tests und volle Suite grün (Debug-Variante); Bump 1.5.48 -> 1.5.49 folgt in seinem eigenen Commit; Katalog-Schranke für jede künftige Runde - auch für ein schlichtes "die Übersichtsseite bitte vervollständigen": die Seite ist ein kuratierter Pitch in Nutzer-Wertigkeit, kein Bestandsverzeichnis alles User-facingen; ein Eintrag gehört nur hinein, wenn er etwas sagt, das man von einer guten FremdTastatur nicht ohnehin erwartet (echter AdaptKey-USP oder täglicher Nutzen); Standardverhalten, das Gboard & Co. genauso haben, bekommt nie einen eigenen Eintrag, sondern lebt höchstens als Halbsatz in einem größeren (die Langdruck-Popups stecken so in f49); App-Verhalten (Ansagen, Hinweis-Chips, Statusanzeigen) ist kein Feature; eine Fähigkeit ist ein Eintrag - Gesten, Varianten und Schalter derselben Fähigkeit falten in den bestehenden, statt eigene zu bekommen; ausgeschiedene und zusammengelegte Einträge bleiben es - ein Refresh ergänzt nur, was die Schranke nimmt, und fasst sonst nur im Wortlaut an (die Schranke steht auch im FeatureCatalog-KDoc); Push fährt der Nutzer.**

- **D-660 [Reproducible Native Build II - F-Droid's real buildserver build of 732 differed from the release asset in exactly two ELF metadata blocks while all code/data bytes matched: the .comment clang driver banner (the Windows NDK driver writes a 160-byte host banner the Linux driver does not) and the .note.gnu.build-id digest computed over link-time output that still contained that banner; fix: -Wl,--build-id=none plus a POST_BUILD llvm-objcopy -R .comment with the NDK's own tool (find_program next to CMAKE_C_COMPILER, FATAL_ERROR guard); proven against the server's real bytes - both .so hash identical with both sections removed (b31c8fef..., 6,614,776 bytes); the packaged library keeps only .note.android.ident (the r28c NDK id, same both sides)] - IMPLEMENTIERT (2026-12-18, History §696): licaon_kter hatte den Bot-MR !62852 selbst auf 732 umgeschrieben und die Pipeline getestet - der fdroid-build-Job scheiterte am Vergleich, aber diesmal lagen die echten Bytes im Job-Artefakt, also diff gegen die Realitaet statt Theorie. Smoke-Build des gepatchten Stands gruen. Bump 1.5.47 -> 1.5.48 folgt in seinem eigenen Commit, der Release-Zyklus antwortet in issue #39 und liefert den MR-Text fuer das Umschreiben auf 733.**- **D-659 [Reproducible Native Build - libadaptkey_llm.so byte-identical across build machines: -ffile-prefix-map rewrites every embedded source path to relative (4,615 absolute D:/workspace-ai strings rode in the first native-era release where F-Droid's build carries /home/vagrant ones), and the vendored trees' git probes are neutralised so both the repo checkout and F-Droid's tarball take the no-git path (our commit hash + build count vs "unknown"/0); proven with two full builds from two different directories - both APKs byte-identical (16,868,833 bytes, sha256 54ef37f4...), the .so identical in both ABIs] - IMPLEMENTIERT (2026-12-18, History §695): der Fix liegt in app/src/main/cpp/CMakeLists.txt (der Vendored-Baum bleibt unangetastet); Anlass ist licaon_kters GitHub issue #39 ("did you switch to build on Windows?") - der Reproducible-Build-Vergleich des Bots scheiterte an den Pfad-Strings. Volle Suite grün (3m48s rerun), assembleRelease grün; Bump 1.5.46 -> 1.5.47 folgt in seinem eigenen Commit, der Release-Zyklus beantwortet issue #39.**- **D-658 [Feature Overview Refresh - the "Was AdaptKey alles kann" overview page catches up: nine new entries (keyboard skins D-644, feature tips D-559..D-566/619..D-628, the space update marker D-593..D-596, pack versions/quality D-597..D-602, the bottom-row emoji key D-555, the instant period/comma alt swipe D-632, password field hygiene D-650, the time completion chips D-657, the mini-AI casus engine D-648/D-654) + five corrected descriptions (f09 layout-follow D-615, f16 Qwen3 + the deactivation note, f26 glide button/digits reveal D-532/D-554, f32 math page auto-only D-635, f34 learned evidence migrates D-646); the full mini-LLM state is deliberately in, although LLM usage runs HARD-OFF per §690 - f16 names the deactivation, the casus entry is phrased conditionally, so re-enabling needs no second catalog round] - IMPLEMENTIERT (2026-12-17, History §694): FeatureCatalog.kt (Kasus-Eintrag direkt neben f16, f40 bis f47 hinter f39), values/strings.xml per Hand, alle 31 Übersetzungsordner über das byte-level-Skript scratchpad/d658_strings.py (23 Änderungen je Datei); der erste Lauf steckte die Zugaben wegen des vor der Ersetzung berechneten Offsets mitten in fremde Zeilen - git-restore, zweiter Lauf in Text-Koordinaten, XML-/CRLF-Check über scratchpad/d658_verify_strings.py + UiLocaleConsistencyTest grün. Volle Suite grün (Debug-Variante, 2570 Tests, 0 Failures), assembleRelease grün; Gerätecheck folgt im nächsten Blick-APK.**

- **D-657 [Time Completion Chips - clock-time chips from bare digit runs: typing a three-/four-digit number in range (or the dot spelling "08.25") surfaces, at the moment of the last keystroke - before ANY delimiter - a tap-only chip that reformats the run into a clock time ("0825" -> "08:25 Uhr" + bare "08:25", "825" -> the full 4-chip matrix "8:25 Uhr"/"08:25 Uhr"/"8:25"/"08:25", strict range check 0-23/0-59 - "3516" stays chipless); the bare chip is universal in every language (it only saves the colon), the suffix chip joins only where timeSuggestionWord occupies a convention (V1: German, D-410 - the second user call 2026-12-17 deliberately overrules the first "generic, no suffix" decision); never autocorrect: offered only, the run commits exactly as typed, nothing is learned] - RESOLVED, GERÄTE-BESTÄTIGT (2026-12-17, History §693): Befund - Ziffern bilden nie einen Composing-Span (führende Ziffer = Trennzeichen, D-40), sie committen einzeln unsichtbar an dem Gate, an dem bereits D-137/D-376 über die D-530 geteilte Lookback-Lesung hängen; der Trigger ist die dritte Schwester dort (synchron zum Tastenschlag, ein Regex, keine Store-Abfragen); die Composing-Span-Alternative wurde bewertet und abgelehnt (tiefer Eingriff ins Eingabe-Herzstück für null sichtbaren Unterschied - der Nutzerruf: "einfach halten, keine bestehenden Mechaniken anfassen"). Umsetzung: suggestion/TimeCompletion.kt (rein, mit Maximalitäts-Lookbehind gegen Ziffern/Punkt/Komma/Buchstaben-Nachbarn - "10825", "1.0825", "12,5021" lecken nichts), showTimeCompletionSuggestion als dritte Gate-Bedingung (Direkt-Push über setSuggestionBarItems, S-04-Resort-Runnable gekündigt; ein verspäteter Hintergrund-Pass kann nicht wischen - sein Abschluss ist an composing == input gebunden), die Kind-Typen TIME_COMPLETION/TIME_COMPLETION_BARE (nackt gedimmt ins Abfrage-Grau über die vorhandene kindTextColor-Mechanik; Amber bleibt LLM-vorbehalten, D-648), und der Tap-Zweig (deleteSurroundingText + commitText, die SignFlip-Form; A-07-Undo in der COMPOUND-Form - der Run wird beim Revert nie als Wort re-gelernt; der Tap leitet den Match frisch aus dem Lookback ab, die Arten sind bewusst nicht in STALE_BAR_WORD_KINDS). Feststellung zum Plan-Offenpunkt: die Ziffern der Nummern-/Taschenrechner-Seite sind KeyCode.CHAR und laufen über denselben Leading-Digit-Commit-Pfad - das Feature lebt auf beiden Oberflächen (Zahlen-Felder inklusive, offer-only). Tests: TimeCompletionTest +19. Volle Suite grün (Debug-Variante, 2570 Tests, 0 Fehler). Keine Settings, keine Strings, kein C++. Bump 1.5.45/730 fährt im eigenen Abschluss-Commit. Geräte-Runde des Nutzers steht aus (Plan `time-completion-chips.md`). Push fährt der Nutzer.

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

- **D-656 [Touch-Zone Seed Gaps - the touch-zone seed covers every key of the likelihood contest: the
  letters-surface function keys (⇧, ⌫, !?#, emoji, ↵) join the seedable geometry (the space bar
  stays out - it resolves geometrically first, D-27), the reference statistics stay computed over
  the CHAR subset (every existing seed byte-identical), the calibration screen pushes the same
  apostrophe mode/typing language as the live keyboard, missing seed stats are retro-filled live
  (existing installs heal without a reset), and the learned variance gets a hard upper ceiling
  at 2x its own prior] - RESOLVED, GERÄTE-BESTÄTIGT (2026-12-17, History §692): der 2026-12-17-Report (die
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

- **D-655 [Chip Tap Smear Rescue - the suggestion bar adopts the keyboard body's smear philosophy:
  every bar claim (G-04/D-247 trash drag, D-488/D-606 reject, D-144 dismiss) and the native
  horizontal scroll now gate at the 44-dp direction floor (the per-key floor's world, D-631/D-632)
  instead of the system touch slop (~8 dp), and a release below that floor that started on a chip
  synthesizes the acceptance - the bar's releaseTap mirror; the deliberate gestures keep their
  exact arm/confirm thresholds (48/96/110 dp), the documented D-488 tap fallback below the
  reject-arm threshold is repaired, barDown/barClaim/barTap lines (D-631 style, tag AdaptKeyTouch)
  make missed chip taps provable] - RESOLVED, GERÄTE-BESTÄTIGT (2026-12-17, History §691): der 2026-12-14-Log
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



- **D-654 [Qwen3 Casus Engine] - CLOSED on the user's instruction (2026-12-26), the open rest replaced by D-694 [LLM Integration].** Full record in History §678-§690, the former ledger text in §715.
- **D-651 [Sentence Boundary Cuts the N-Gram Chain] - RESOLVED (closed 2026-12-11 by user call, no targeted device test possible; §648).** Full record in History §648, the former ledger text in §715.
- **D-648 [LLM Chips Amber] - CLOSED, superseded by D-654 [Qwen3 Casus Engine] and D-694 [LLM Integration], no separate device confirmation recorded (§646).** Full record in History §646, the former ledger text in §715.
- **D-641 [LLM Casus Next-Word] - CLOSED, superseded: the free next-word LLM chips were dropped with D-654 [Qwen3 Casus Engine] (§647, §649-§658, §680).** Full record in History §647/§649-§658, the former ledger text in §715.
- **D-650 [Password Field Hygiene] - RESOLVED, device-confirmed (2026-12-11, §645).** Full record in History §645, the former ledger text in §715.
- **D-649 [Touch Zone Learning Rethink] - RESOLVED, device-confirmed (2026-12-11, §644).** Full record in History §644, the former ledger text in §715.
- **D-646 [Double-Shift Case Learning Migration] - CLOSED on the user's instruction (2026-12-27, plan in done/), no separate device confirmation recorded (§643).** Full record in History §643, the former ledger text in §715.
- **D-647 [Double-Shift Case Tips] - CLOSED on the user's instruction (2026-12-27, plan in done/), no separate device confirmation recorded (§643).** Full record in History §643, the former ledger text in §715.
- **D-645 [Email-Mode Comma Key] - RESOLVED, device-confirmed (2026-12-10, §639).** Full record in History §639, the former ledger text in §715.
- **D-632 [Period Comma Instant Alt-Swipe] - RESOLVED, device-confirmed (2026-12-07, §631).** Full record in History §631, the former ledger text in §715.
- **D-631 [Backspace Word-Delete Swipe Broken] - RESOLVED, device-confirmed (2026-12-07, §630).** Full record in History §630, the former ledger text in §715.
- **D-629/D-630/D-643 [Chip-casing fixes] - RESOLVED, device-confirmed (2026-12-07, §628/§629).** Full record in History §628/§629, the former ledger text in §715.
- **D-559 [Feature tips: first-use hints in the suggestion bar] - RESOLVED, device-confirmed (2026-12-04, §626).** Full record in History §626, the former ledger text in §715.
- **D-618 [Verbatim-Chip Setting And Chip-Commit Space] - RESOLVED, device-confirmed (2026-12-03, §625).** Full record in History §625, the former ledger text in §715.
- **D-617 [Post-Round Regression Sweep] - RESOLVED, device-confirmed (2026-12-03, §624).** Full record in History §624, the former ledger text in §715.
- **D-554 [Swipe Up: Number Row + Extra Row] - IMPLEMENTED (§562, v1.3.24/624) - NOT yet device-confirmed: the C-09-off letters surface gets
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
- **D-558 [Competing Lowercase Gate] - IMPLEMENTED (§566, v1.3.28/628) - NOT yet device-confirmed: §6 rule 3 gains a competing-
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
- **D-557 [A-03: Chips Stay] - IMPLEMENTED (§565, v1.3.27/627) - DEVICE-CONFIRMED (2026-11-21: "Der Fix ist hiermit bestätigt.").** Full record in History §565, the former ledger text in §715.
- **D-555 [Bottom-Row Emoji Key] - IMPLEMENTED (§563, v1.3.25/625) - DEVICE-CONFIRMED (2026-11-19: "Perfekt. So läuft das. Verhält sich genau richtig." - the plan's §7 checklist passed).** Full record in History §563, the former ledger text in §715.
- **D-556 [Re-Sort Delay 0 (Key Rename)] - IMPLEMENTED (§564, v1.3.26/626) - DEVICE-CONFIRMED (2026-11-19: "Ja, so passt das.").** Full record in History §564, the former ledger text in §715.
- **D-548 [Pinned at the Leading Slot] - IMPLEMENTED (§561, v1.3.23/623) - DEVICE-CONFIRMED (2026-11-19: "Ole! Das ist behoben. Jetzt ist es wie gewünscht." - the confirmation rides on 1.3.23 and thereby covers the whole D-545..D-548 "jetzt" stack as installed).** Full record in History §561, the former ledger text in §715.
- **D-547 [Learned Entry With a Bundled Reading] - IMPLEMENTED (§560, v1.3.22/622) - DEVICE-CONFIRMED with D-548 (2026-11-19).** Full record in History §560, the former ledger text in §715.
- **D-546 [jetzt Chips: Own Ranked Slot] - IMPLEMENTED (§559, v1.3.21/621) - DEVICE-CONFIRMED with D-548 (2026-11-19).** Full record in History §559, the former ledger text in §715.
- **D-545 [jetzt Frequency + Provider Proximity] - IMPLEMENTED (§558, v1.3.20/620) - DEVICE-CONFIRMED with D-548 (2026-11-19).** Full record in History §558, the former ledger text in §715.
- **D-540 [Root Cause: beginPress Return] - IMPLEMENTED (§553, v1.3.14/614), DEVICE-CONFIRMED (2026-11-13: "Es geht endlich wieder" - every touch delivered, Space included; the broken round is closed).** Full record in History §553, the former ledger text in §715.
- **D-544 [Apostrophe = Word Character] - IMPLEMENTED (§557, v1.3.19/619) - DEVICE-CONFIRMED (2026-11-18: "Gerätebestätigt. Das hat geklappt.").** Full record in History §557, the former ledger text in §715.
- **D-543 [Settings: Live Sync] - IMPLEMENTED (§556, v1.3.18/618) - DEVICE-CONFIRMED (2026-11-13: "das können wir jetzt so abschließen. Das hat funktioniert").** Full record in History §556, the former ledger text in §715.
- **D-542 [Glide: Personal Geometry] - IMPLEMENTED (§555, v1.3.17/617) - DEVICE-CONFIRMED (2026-11-13, same session as D-543's confirmation).** Full record in History §555, the former ledger text in §715.
- **D-541 [Glide Button Hardened + Haptics] - IMPLEMENTED (§554, v1.3.15/615) - DEVICE-CONFIRMED via the extended test log (2026-11-13).** Full record in History §554, the former ledger text in §715.
- **D-539 [Degraded-Space Safety Net] - IMPLEMENTED (§552, v1.3.13/613) - SAFETY NET, inert under healthy delivery (the D-540/D-543 round confirmed healthy delivery on the affected device).** Full record in History §552, the former ledger text in §715.
- **D-538 [Unbuffered Dispatch] - IMPLEMENTED (§551, v1.3.12/612) - SAFETY NET, inert under healthy delivery: unbuffered touch dispatch + recovery before cursor routing.** Full record in History §551, the former ledger text in §715.
- **D-537 [UPs Recovered + Logged] - IMPLEMENTED (§550, v1.3.11/611) - SAFETY NET + OBSERVABILITY (inert under the healthy delivery the D-540 fix restored; the instrumentation is what cracked the broken round).** Full record in History §550, the former ledger text in §715.
- **D-535/D-536 [Multi-touch separation + glide commit] - IMPLEMENTED (§549, v1.3.10/610) - D-535 IS THE PROVEN MULTI-TOUCH FIX (code-proven,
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

- **D-531/D-532/D-533/D-534 [Page navigation + the glide round] - IMPLEMENTED (§547+§548, v1.3.8/608 + v1.3.9/609) - D-531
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

- **D-519..D-527 [Layout rounds (tilde/currency/ampersand/caret)] - RESOLVED, device-confirmed (§543+§544+§545, v1.3.6; closed 2026-11-12: "Perfekt, so können wir das Thema abhaken").** Full record in History §543/§544/§545, the former ledger text in §715.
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

- **D-515 [Apostrophe Opt-In] - IMPLEMENTED (§539, v1.2.105), NOT yet device-confirmed: the apostrophe key's opt-in for the
  non-English layouts (default off).** The D-512 apostrophe key right of `l`/`m` would meet resistance in
  the German community on the German QWERTZ (the changed home row is the sore point). New Layout-category
  switch (`d515_apostrophe_key`, default off): the English-style QWERTY arrangement always shows the key;
  QWERTZ/AZERTY only when on (the view resolves the flag per layout kind; Greek/Cyrillic/Azerbaijani never
  had the key). Full settings chain + backup order + title/summary in all 32 locales
  (`scratchpad/d515_strings.py`). Version sequencing per explicit user instruction: the bump (1.2.104 ->
  1.2.105/601) was edited BEFORE the build ran, so the test APK carries the round's version - the user's
  correction of the house build-then-bump order. 1,872 unit tests (1,869 + 3), 0 failures;
  `:app:assembleRelease` green. See §539 and spec L-05's D-515 addendum.

- **D-509..D-514 [Alt-Belegungs-Reform] - the Alt-Belegungs-Reform - RESOLVED, device-confirmed (§538; v1.2.98-v1.2.104, versionCode 594-600; closed 2026-11-05: "Jetzt ist es perfekt").** Full record in History §538, the former ledger text in §715.
  - **D-509 (v1.2.98) - the corner model.** Full record in History §715.
  - **D-510 (v1.2.99, placement corrected v1.2.103/v1.2.104) - the popup geometry.** Full record in History §715.
  - **D-511 (v1.2.100) - the number row.** Full record in History §715.
  - **D-512 (v1.2.101) - the letters page.** Full record in History §715.
  - **D-513 (v1.2.102) - the hints data.** Full record in History §715.
  - **D-514 (rides v1.2.102, docs-only, no bump).** Full record in History §715.
- **D-508 [Slow-User Gesture Calibration] - RESOLVED (§534, v1.2.94), device-confirmed 2026-10-31.** Full record in History §534, the former ledger text in §715.
- **D-505 [Import Streaming] - RESOLVED, end-to-end verified (§528, v1.2.91; implemented 2026-10-28, NOT yet device-confirmed):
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

- **D-507 [Combined Slot Three-State] - RESOLVED (§531-§532, v1.2.93), device-confirmed 2026-10-29.** Full record in History §531-§532, the former ledger text in §715.
- **D-506 [Base Pack Hint] - IMPLEMENTED (2026-10-29, rides the 1.2.92/588 release; a static text, so "device confirmation" is a glance): the "packs are a base" notice on the language-packs screen.** Full record in History §530.
- **D-504 [Auto-Split Softened] - RESOLVED (§529, v1.2.92), device-confirmed 2026-10-29.** Full record in History §529, the former ledger text in §715.
- **D-503 [n-gram-Pinning] - RESOLVED, device-confirmed (§523-§526, v1.2.83-v1.2.86; fully confirmed 2026-10-27).** Full record in History §523-§526.
- **D-503 follow-up [n-gram-Pinning] - RESOLVED, device-confirmed (§524, v1.2.84; confirmed 2026-10-27).** Full record in History §524.
- **D-502 [Language Switch Visible] - RESOLVED, device-confirmed (§521+§522, v1.2.81/v1.2.82; confirmed 2026-10-26): the G-01 language switch is now discoverable.** Full record in History §521/§522, the former ledger text in §715.
- **D-501 [Dark Theme Follows the System] - RESOLVED as simplified (§527, v1.2.90; closed 2026-10-28 - on-device confirmation deliberately waived by the user): the keyboard is dark exactly when the system is dark, via values-night/ only.** Full record in History §527.
- **D-500 [C-28 Auto-Caps Toggle] - RESOLVED (§537, v1.2.97), device-confirmed 2026-10-31 ("funktioniert wunderbar").** Full record in History §537, the former ledger text in §715.
- **D-19/G-03 [Gesture Toggles (External PR #11)] gesture toggles (external PR #11) - RESOLVED (§520, v1.2.79/v1.2.80, adopted 2026-10-26).** Full record in History §520.
- **D-499 [Slash Into the Comma Popup] - RESOLVED (§516, v1.2.75).** Full record in History §516, the former ledger text in §715.
- **D-498 [Backslash Beside the Slash] - RESOLVED (§517, v1.2.76).** Full record in History §517, the former ledger text in §715.
- **D-497-followup [Variants in the Pack Hint] - RESOLVED (§519, v1.2.78; confirmed by the user 2026-10-26: "Was ich selbst beurteilen kann, bestätige ich hiermit").** The confirmed proposal table was rolled out to all 15 packs (cs sk hr bs pl et hu ro da nb sv fi pt it fr) plus lt in §518 - pure data changes, every pack `version.txt` +1, zip rebuilt, Catalog Entry +1. The French scatter-workaround hints (t/w/y/z/k) stay as deliberate duplication; freeing them is an unmade UX decision. See §519.
- **D-497 [Variants in the Pack Hint] - RESOLVED (§518, v1.2.77).** Full record in History §518, the former ledger text in §715.
- **D-494 [Foreign Words Not Learned] - RESOLVED, device-confirmed (§513, v1.2.73; confirmed 2026-10-26).** Full record in History §513, the former ledger text in §715.
- **D-493 [schmeißen Report] - RESOLVED (§529, v1.2.92), closed 2026-10-31 without its own code round.** Full record in History §529, the former ledger text in §715.
- **D-492 [Paste Form (Span Liveness)] - OPEN, reported 2026-10-23, root-caused by code reading (2026-10-23, refined same day with the**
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
- **D-491 [Shift Arm Protects the Manual Press] - RESOLVED (§513, v1.2.73), device-confirmed 2026-10-26.** Full record in History §513, the former ledger text in §715.
- **D-490 [Double-Backspace Default] - RESOLVED (§536, v1.2.96), device-confirmed 2026-10-31 ("sieht gut aus").** Full record in History §536, the former ledger text in §715.
- **D-489 [Double-Shift Breaker] - RESOLVED (§512, v1.2.72).** Full record in History §512, the former ledger text in §715.
- **D-487 [Dropdown Prototype Dropped] - WITHDRAWN and closed (2026-09-28, §510; user confirmed the c06 look as final).** Full record in History §510.
- **D-486 [Space Below the Keyboard] - RESOLVED and fully closed (§508 - §510, v1.2.70).** Full record in History §508-§510, the former ledger text in §715.
- **D-483 [Launcher Label] - RESOLVED (§507, v1.2.67; reported 2026-09-28, device-confirmed 2026-09-28).** Full record in History §507.
- **D-484 [Back Arrow (Settings)] - RESOLVED (§507, v1.2.67; reported 2026-09-28, device-confirmed 2026-09-28).** Full record in History §507.
- **D-485 [Calibration: OK Button] - RESOLVED (§507, v1.2.67; reported 2026-09-28, device-confirmed 2026-09-28).** Full record in History §507.
- **D-475 [Clean Learning Fix (Open)] - OPEN, not started (2026-09-20): the "clean fix" for the touch-zone learning signal - needs its**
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
  tool (Reset calibration, then switch learning off). **Since D-712 (1.6.52) (b), (c) and (d) are settled; only (a), learning
  from finished words, is left, to be judged once D-712 has proven itself.**

- **D-476 [Drum-to-drum Tag] - FIXED and device-confirmed (§500, v1.2.60; confirmed 2026-09-24).** Full record in History §500.
- **D-477 [Fusion Metric: Word Model] - FIXED and device-tested by the user (§498 v1.2.58 + §499 v1.2.59; confirmed 2026-09-20).** Full record in History §498/§499.
- **D-479 [Use the Spurious-Space Position (Idea)] - OPEN, idea only, deliberately not started (2026-09-20): use the spurious space's own tap position**
  **as soft evidence for the fusion.** In the user's logs the space tap sits at x = 434-436 while the `c` key's
  centre is ~427 (key pitch ~106 px), i.e. within a tenth of a key - a physical signal for *which* connector
  was meant that the lexical model does not use. It would need new state (the tap's x stored with the
  previous word) and the key geometry at commit time, and could only ever be a soft factor, never a gate: the
  user's own tests tap arbitrary places on the space bar on purpose. The user's own assessment (2026-09-20):
  probably a source of confusion for traceability ("eher eine Störgröße in der Nachvollziehbarkeit") and likely
  unnecessary if the class model (§499) works well - revisit only if device use shows the lexical evidence
  is not enough, e.g. ambiguous connectors.

- **D-478 [UI Translations (32 Languages)] - RESOLVED (§501-§503, 2026-09-20; the recommendation below on (1) was overruled by the user).** Full record in History §501-§503.
- **D-402/D-306-followup/D-345/D-330-followup/D-367 [Dictionary Cleanup Package] - ALL COMPLETE (§301 v1.0.54 + §302 v1.0.55 + §303 v1.0.56 + §304 v1.0.57); the entire originally-agreed combined bundle is now closed.** Full record in History §301-§304.
- **D-368 (case-neutral homograph tagging) - COMPLETE, eight rounds done (§294-§300, v1.0.47-1.0.53): 210 words retagged NOUN,VERB total.** Full record in History §294-§300.
- **D-306's [Dictionary Tagging Fix] dictionary cleanup only removed *untagged* entries (missing part-of-speech) - RESOLVED for German by §301's broader sweep (v1.0.54).** Full record in History §301.
- **D-441 [French Pack] - RESOLVED (§413 + §415, v1.1.54): the first real dictionaries/fr/ pack.** Full record in History §413/§415.
- **D-443 [Spanish Pack] - RESOLVED (§416, v1.1.55): the first Spanish dictionaries/es/ pack, built fully autonomously.** Full record in History §416.
- **D-442's [English Confusables Scan] own English confusables-scan side-effects - BOTH RESOLVED (§457, v1.2.17).** Full record in History §457, the former ledger text in §715.
- **D-280/D-281 [Language architecture] follow-up - RESOLVED, all four languages now have real, hosted packs (SPANISH via D-443/§416, PORTUGUESE via D-445/§418, ITALIAN via D-446/§419, DUTCH via D-447/§420).** Full record in History §416/§418/§419/§420, the former ledger text in §715.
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

- **D-330-followup [deine Register Correction] - RESOLVED by §304 (v1.0.57).** Full record in History §304.
  - **D-352 - RESOLVED (§280 v1.0.37, §285 v1.0.41).** Full record in History §280/§285, the former ledger text in §715.
  - **D-353 - RESOLVED (§281 v1.0.38, §284 v1.0.40, part of §280 v1.0.37).** Full record in History §281/§284/§280, the former ledger text in §715.
  - **D-354 - RESOLVED (§281 v1.0.38).** Full record in History §281, the former ledger text in §715.
  - **D-355 - RESOLVED (2026-09-01, no code change - user confirmation).** Full record in History §715.
  - **D-356 - RESOLVED, device-confirmed (§456, v1.2.16).** Full record in History §456, the former ledger text in §715.
  - **D-357 - REOPENED then RESOLVED for real, device-confirmed (§449, v1.2.9).** Full record in History §449, the former ledger text in §715.
  - **D-358 - RESOLVED (§289 v1.0.44).** Full record in History §289, the former ledger text in §715.
  - **D-359 - RESOLVED (§289 v1.0.44).** Full record in History §289, the former ledger text in §715.
  - **D-360 - WON'T FIX (2026-09-04, no code change - discussed and declined).** Full record in History §715.
- **D-361 - RESOLVED and device-confirmed (§391-§399, v1.1.30-v1.1.38).** Full record in History §391-§399.
  - **D-362 - RESOLVED (§338, v1.0.90).** Full record in History §338, the former ledger text in §715.
  - **D-363 - WON'T FIX (2026-08-31, no code change - discussed and declined).** Full record in History §715.
  - **D-364 - RESOLVED (§339, v1.0.91).** Full record in History §339, the former ledger text in §715.
  - **D-365 - RESOLVED (§340, v1.0.92).** Full record in History §340, the former ledger text in §715.
  - **D-366 - RESOLVED (§340, v1.0.92).** Full record in History §340, the former ledger text in §715.
  - **D-369 - RESOLVED (§374, v1.1.13).** Full record in History §374, the former ledger text in §715.
  - **D-370 - RESOLVED for the actually-wanted core (§359, v1.0.111); the "more ambitious" half explicitly dropped by the user (2026-09-01), not implemented.** Full record in History §359, the former ledger text in §715.
  - **D-371 - RESOLVED (§351, v1.0.103).** Full record in History §351, the former ledger text in §715.
  - **D-372 - RESOLVED (2026-09-01, no code change - already implemented).** Full record in History §715.
  - **D-373 - RESOLVED (§356, v1.0.108).** Full record in History §356, the former ledger text in §715.
  - **D-374 - RESOLVED by D-416 (§333).** Full record in History §333, the former ledger text in §715.
  - **D-375 - RESOLVED (2026-08-31, no dedicated fix identified).** Full record in History §715.
  - **D-376 - RESOLVED (§366, v1.1.5).** Full record in History §366, the former ledger text in §715.
  - **D-377 - RESOLVED (§367, v1.1.6).** Full record in History §367, the former ledger text in §715.
  - **D-378 - RESOLVED (§357, v1.0.109).** Full record in History §357, the former ledger text in §715.
  - **D-379 - RESOLVED (§330, v1.0.82).** Full record in History §330, the former ledger text in §715.
  - **D-380 - RESOLVED and device-confirmed (§403, v1.1.42).** Full record in History §403, the former ledger text in §715.
  - **D-381 - RESOLVED, device-confirmed (2026-08-31, no code change).** Full record in History §715.
  - **D-382 - RESOLVED (§330, v1.0.82).** Full record in History §330, the former ledger text in §715.
  - **D-383 - RESOLVED (§389, v1.1.28).** Full record in History §389, the former ledger text in §715.
  - **D-384 - WON'T FIX (2026-09-01, no code change - discussed and declined).** Full record in History §715.
- **D-385 - RESOLVED (2026-08-31 decision + §458/v1.2.18 implementation): German stays an installable pack (bundling declined); a locale-aware first-run prompt was agreed as the better-targeted follow-up.** Full record in History §458.
  - **D-386 - SUPERSEDED BY D-413 (2026-08-31, no version bump - a decision, not new code).** Full record in History §715.
- **D-387 - RESOLVED (§401 architecture + §402 data mechanism, v1.1.40 + v1.1.41): the optional per-language diacritics.tsv mechanism (DataDiacriticFolding).** Full record in History §401/§402.
  - **D-388 - RESOLVED (§291 v1.0.45).** Full record in History §291, the former ledger text in §715.
- **D-389 - RESOLVED (§344 v1.0.96 + §345 v1.0.97 + §347 v1.0.99 + §348 v1.0.100 + §349 v1.0.101): learned words expire after a configurable period of disuse (spec W-05/C-24).** Full record in History §344-§349.
  - **D-419 - RESOLVED (§346 v1.0.98 + §349 v1.0.101).** Full record in History §346/§349, the former ledger text in §715.
  - **D-390 - WON'T FIX (2026-09-01, no code change - discussed and dropped).** Full record in History §715.
  - **D-391 - RESOLVED (§454, v1.2.14).** Full record in History §454, the former ledger text in §715.
  - **D-392 - RESOLVED (§353, v1.0.105).** Full record in History §353, the former ledger text in §715.
  - **D-393 - RESOLVED (§390, v1.1.29).** Full record in History §390, the former ledger text in §715.
  - **D-394 - RESOLVED, digit-mirror only (§330, v1.0.82).** Full record in History §330, the former ledger text in §715.
  - **D-395 - WON'T FIX (2026-09-03, no code change - user's own root-cause correction).** Full record in History §715.
  - **D-396 - RESOLVED and device-confirmed (§405-§409, v1.1.44-v1.1.48).** Full record in History §405-§409, the former ledger text in §715.
  - **D-397 - RESOLVED (§453, v1.2.13).** Full record in History §453, the former ledger text in §715.
  - **D-440 - RESOLVED and device-confirmed (2026-09-04, §411 display fix v1.1.50 + §412 commit fix v1.1.51).** Full record in History §411/§412, the former ledger text in §715.
  - **D-398 - RESOLVED (§330, v1.0.82).** Full record in History §330, the former ledger text in §715.
  - **D-399 - RESOLVED (§330, v1.0.82).** C-03's maximum-suggestions range widened from a 6 floor to 3.
- **D-400 - RESOLVED (§331, v1.0.83): the keyboard layout is pinned to the device's system language (Greek and no-sensible-Latin-layout exceptions).** Full record in History §331.
  - **D-401 - RESOLVED, implemented (§460, v1.2.20).** Full record in History §460, the former ledger text in §715.
- **D-403 - RESOLVED (§280 v1.0.37, §289 v1.0.44, §325 v1.0.78): four distinct acronym sub-reports, all closed.** Full record in History §280/§289/§325.
- **D-344 [Download Directory Control] (download directory control, spec §30) - RESOLVED, mechanism changed by D-413 (see below).** Full record in History §715.
- **D-345 [Dictionary Noise Scan] (dictionary noise scan, spec §31) - RESOLVED by §301 (v1.0.54); the "Bri" loose end struck (2026-08-31, user's own call, no further action).** Full record in History §301, the former ledger text in §715.
- **D-404 [Learned Flooding: Three-Tier Plan] - RESOLVED, fully closed, all three tiers (tier 2 §388; tier 1 §322/§360; tier 3 §323/§324 + §361, the user's never-wipe constraint honoured by the additive migration) - together with the embedded D-412 lemma-schema record (§305-§315, §320-§322, §360, D-422/D-424 for EN/EL).** Full record in History §305-§324, §360-§370, §388.
- **D-351-followup [Not reproducible] - CLOSED AGAIN (2026-09-03, no code change - not reproducible).** Full record in History §715.
- **D-414 [Manual Reclaim Button] - RESOLVED (§337, v1.0.89) for the Reclaim half; the Cycle half explicitly shelved by the user (revisit only on a genuinely new concept, not tracked as backlog).** Full record in History §337.
- **D-415 [Focus Surrender (Declined)] - WON'T FIX (device-confirmed, 2026-09-01): KEYCODE_BACK does nothing, IME_ACTION_DONE only hides the keyboard - focus itself is retained either way.** Re-examined 2026-12-28: an AccessibilityService (`ACTION_CLEAR_FOCUS`) would probably work, but the user declined it - not important enough to risk trust with such a permission. Full record in History §335/§336/§714.
- **D-416 [Auto-Space Delayed] - RESOLVED (§333): A-12's eager auto-space replaced with the deferred model ("hat sich extrem bewährt und wird bleiben" - no return path kept; the plan + rollback docs deleted once superseded).** Full record in History §333.
- **D-418 [Visual Hint (Open)] - OPEN, low priority, not started (2026-09-01).** A genuine in-text visual cue for D-416's deferred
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

- **D-451 [AltGr Popup Haptics] - RESOLVED (§448, v1.2.8).** Full record in History §448, the former ledger text in §715.
- **D-452 [Gemini Persistent Performance Problem] - RESOLVED, device-confirmed by the user on 2026-09-08 (§477, v1.2.37).** Full record in History §477.
- **D-453 [Double-Consonant Unfold] - RESOLVED (§448, v1.2.8).** Full record in History §448, the former ledger text in §715.
- **D-454 [Language-Pack Screen Reworked] - RESOLVED (§447, v1.2.7).** Full record in History §447, the former ledger text in §715.
- **D-455 [Reclaim Block (Gemini Fields)] - RESOLVED, device-confirmed (§450, v1.2.10).** Full record in History §450, the former ledger text in §715.
- **D-456 [Unlearn Covers the Casing] - CLOSED, device-confirmed working (2026-09-08, no code change): the D-248/D-140 mechanism covers the case after all.** Full record in History (D-456 area).
- **D-457 [Acronym: Canonical Restore] - RESOLVED, device-confirmed (§450 + §452 followup, v1.2.10/v1.2.12).** Full record in History §450/§452, the former ledger text in §715.
- **D-458 [From Word 2 Without Chips] - RESOLVED, device-confirmed (§451, v1.2.11).** Full record in History §451, the former ledger text in §715.
- **D-459 [Backspace Pre-Caret Deletion (Observed)] - WON'T FIX for now, deliberately deferred (2026-09-07, no code change).** While chasing an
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

- **D-460 [Chip Disappearance (Race, Closed)] - CLOSED, device-confirmed (2026-09-08); no dedicated fix was ever written - most plausibly §477's own fix removed the race window (recorded as inference).** Full record in History §477.
- **D-473 [Eight-Symptom Round (dich/dir)] - CLOSED IN FULL, all eight reported symptoms device-confirmed fixed (2026-09-17): §488 (v1.2.48) the ek/Wert/naja-family, §489 (v1.2.49) dich/dir, §490 (v1.2.50) both design questions.** Full record in History §488-§490.
- **D-473-followup [Eight-Symptom Round (dich/dir)] - RESOLVED, device-confirmed (2026-09-17): the root cause was a deployment gap - the live on-device pack still held the pre-fix frequency, the fixes having been kept deliberately unpushed.** Full record in History §491/§492.
- **D-461 [Auto-Caps Only When Unambiguous] - RESOLVED, device-confirmed (§478, v1.2.38; confirmed 2026-09-09).** Full record in History §478.
- **D-462 [Lemma Repair (Conservative)] - RESOLVED for the conservative scope (§483, v1.2.43), device-confirmed (2026-09-24).** Full record in History §483.
- **D-464 [quality_gate: Noun Marker] - RESOLVED (§479, v1.2.39).** Full record in History §479, the former ledger text in §715.
- **D-467 [German Lemma Errors] - RESOLVED, device-confirmed (§482, v1.2.42; confirmed 2026-09-17).** Full record in History §482, the former ledger text in §715.
- **D-468 [Lemma Repair: 31 Packs] - RESOLVED, device-confirmed (§484, v1.2.44; confirmed 2026-09-17).** Full record in History §484, the former ledger text in §715.

## Older Rounds (§1-§519, v0.7.6 through v1.2.78) - Pruned From This File

25-rule pass (2026-12-28, before the next F-Droid release): the second pass against ledger entries. The newest 25 topics (D-655 and newer, plus the D-039-followup of the same days) stay in full; 123 older closed entries and nested sub-entries became one-line stubs. A check showed that History told many of them in its own words only, so every trimmed text was first copied verbatim into History §715 and verified there as an exact block - nothing was summarised or dropped. This also settles the Progress-only records D-360, D-384 and D-351-followup named by the previous pass. Kept in full despite age: the open or not device-confirmed topics D-606, D-607, D-610, D-613, D-558, D-554, D-535/D-536, D-531..D-534, D-516, D-515, D-505, D-492, D-479, D-475, D-459, D-418, and the two umbrella notes on the native review and the tier-3 validation. D-609, D-616, D-646 and D-647 were stubbed because the user had closed their plans on 2026-12-27; D-545, D-546 and D-547 because the confirmation of D-548 covers them (§561); D-641 and D-648 because D-654 and D-694 replaced them. The "## Done" section and the release log were not touched. The check of the pointers also uncovered an old gap: the sixth pass (2026-09-06) had removed §392-§412, and an earlier trim §389-§391, although History never contained them; all 24 were restored there from the Git history on the same day.

D-658 session (2026-12-17): the 25-rule applied to the topic ledger itself - the first pass against ledger entries instead of round sections, since the file has been topic-only since §520. The ledger had re-accumulated long-form round records; 77 closed topics older than the ~25-entry recent window (D-619 and newer stay in full) are trimmed to the standard stub shape - the verbatim head (label, status, §/version/device date) plus a "Full record in History §N" pointer. Nothing was summarised into the stubs; every detail stays in History.md at the referenced sections. Kept in full despite age, per the rule's own carve-outs: every OPEN or not-yet-device-confirmed topic (D-492, D-475, D-479, D-418, D-459, D-505, D-515, D-516, D-545, D-546, D-547, D-554, D-558, D-606, D-607, D-609, D-610, D-613, D-616), and the D-280/D-281 block's open tail (the native-review umbrella note and the tier-3 real-device-validation tracker - only their resolved head paragraph was stubbed). Not pruned for lack of a History § pointer (Progress-only records, backfill or verify first): D-360, D-384, D-351-followup, D-456. The ancient "## Done" section (v0.7.x/v1.0.x round records and the old requirement ledgers) is deliberately untouched this pass: it predates the backfill discipline and spot-checks found content there that History.md does not carry verbatim (History's earliest sections are narrative summaries, not backfills) - pruning it needs its own verified backfill pass first.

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
since the project has no convention of retroactively clearing it once a round is effectively superseded. Since the 2026-12-17 pass the same rule governs the topic ledger above: the newest ~25 topics (since the 2026-12-28 pass: D-655 and newer) plus every OPEN or not-yet-device-confirmed topic stay in full form; older CLOSED topics live as one-line stubs pointing at their History sections.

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
- **D-36 [Paste Chip (Direct Insert)] direct paste:** when a field opens and the clipboard holds text, a 📋 chip appears in the suggestion
  bar (`SuggestionController.Kind.CLIPBOARD`); tapping it runs the **exact system paste**
  (`ic.performContextMenuAction(android.R.id.paste)`), then **clears the clipboard** (esp. passwords). Sensitive
  content is masked (`ClipDescription.EXTRA_IS_SENSITIVE`, API 33+) — shown as bullets, never revealed. Pure
  `suggestion/ClipboardPreview` (mask/truncate/collapse, unit-tested); typing replaces the chip with normal
  suggestions.
- **D-40 [Digit in Word Is Kept] digit-in-word:** a digit typed between letters (composing non-empty) now stays in the token instead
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
- **D-30 [Freeze After Held Backspace] (critical bug) keyboard freeze after held backspace:** `backspaceRepeated` was only reset on a
  DELETE press, so after a hold it stayed true and the ACTION_UP tap-guard (`!backspaceRepeated`) swallowed
  **every** subsequent tap (incl. backspace). Fixed by resetting it on every ACTION_DOWN. (This was the real
  cause of the earlier "last word of the line" report — the whole keyboard was frozen.)
- **D-31 [Backspace-Hold Tempo] backspace-hold speed:** `BackspaceRepeat` reworked — char-wise now starts at 190 ms and accelerates
  only **moderately** (factor 0.90) to a 65 ms floor; word-wise runs at a clearly **slower** fixed 330 ms.
  The service drives the cadence: `onBackspaceRepeat(step)` now returns the next delay, computed from the
  running deletion count, so the char→word transition is a visible slow-down.
- **D-32 [Long-Press Delay + Setting] long-press delay + setting:** the view's `longPressDelayMs` is settable (default 80 % of the system
  timeout = ~20 % shorter). New `d32_longpress_delay_ms` slider (150–600, default 320) through the settings
  pipeline + strings ×3.
- **D-33 [Popup Primary Bottom-Aligned] popup primary bottom-aligned:** the offset primary cell now sits level with the bottom of the
  secondary column (near the finger) instead of top-left.
- **D-34 [Vibration Duration] vibration:** the haptic pulse was 18 ms (imperceptible) → 40 ms; VIBRATE is a normal auto-granted
  permission (no runtime step). Now actually felt.
- **D-35 [Swipe Thresholds] swipe thresholds:** raised markedly — field gestures (dismiss-down / page swipe / word-delete)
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
- **D-13 [User Word Training] user word training:** undoing a wrong A-05 split (the A-07 backspace) now **learns** the rejoined
  word (`undoWasSplit` flag → `learnWord` in `performAutocorrectUndo`), so a real word the splitter mangled
  (e.g. "Backspace" → "Back Space") is trained and never split/autocorrected again (A-01). Discoverable via
  the existing backspace-undo flow; typing + one undo teaches the word.
- **D-18 [Emoji Panel Toggle] emoji panel toggle:** setting `d18_emoji_panel` (default on) through the settings pipeline + a
  Layout-category switch. When off, `PanelNavigation.onCombinedKeyTap(current, emojiEnabled=false)` makes the
  combined key a pure ?123 toggle (letters ↔ symbols), no emoji panel.
- **D-17 [Onboarding USP Text] onboarding USP text:** expanded the welcome body (all 3 locales) with the strongest USPs — provably
  offline / no-internet-permission, per-finger adaptation + calibration, smart neighbour-key/umlaut correction
  (komplezz→komplett) + space repair, learns-as-you-go, DE/EN/EL dictionaries, optional on-device mini-AI,
  GPLv3 no-ads-no-accounts.
- **D-16 [Pattern-Driven Key Enlargement] pattern-driven key enlargement:** `KeyProportions` gained `shiftBaseWeight` + `shiftExtra` (computed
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
- **D-24 [Touch-Model Visualisation] touch-model visualisation:** pure `OffsetModel.spreadFor(id)` (mean offset + per-axis std dev);
  `AdaptKeyboardView.showTouchModel` overlay draws a translucent spread ellipse + a strike-point dot over
  each trained char key. New `TouchModelActivity` (+ layout, manifest, strings) hosts a keyboard with the
  overlay over the persisted model; reachable from a new settings entry (Kalibrierung category) and as the
  calibration result (the feedback dialog's neutral button → visualisation, or → D-09 export when recording).

### Round-3 popup rework: D-22 punctuation split + D-23 vertical popup (v0.7.11)
- **D-22 [Comma Popup: Punctuation Set]:** the full-stop key now carries only the sentence terminators (`KeyboardLayout.PERIOD_ALTERNATIVES`
  = `. ! ?`); the comma key carries the clause punctuation (`COMMA_ALTERNATIVES` = `, ; : - _ /`). Index 0 of
  each is the key's own char (the primary). Both Latin and Greek layouts.
- **D-23 [Vertical Popup] vertical popup:** replaced the horizontal `LongPressPopup` with pure `VerticalLongPressPopup`
  (y→index). The popup now draws the primary (index 0) as a cell offset at the top-left (pre-selected) and
  the secondaries stacked in a column directly above the finger, bottom-to-top (so on the period key `!` is
  directly above the finger and `?` above it; on the comma key `,` is the top-left default and `; : - _ /`
  run bottom-to-top). Selection follows the finger's vertical position (`updatePopupSelection(event.y)`); a
  single-alternative key (umlaut/AltGr) shows one preview cell above the key. Cells are clamped into the view.

### Round-3 bugs + quality: D-27 / D-05-06 / D-25-26 / D-29 / D-28 (v0.7.10)
- **D-27 [Space-Bar Top Edge (Bug)] space-bar top edge (bug):** `resolveKey` now short-circuits to SPACE when the raw point is inside
  the space-bar rect, so the offset model can't pull a clear space tap up to c/v. T-05 flagging unchanged.
- **D-05/D-06 [Key sound + haptics] sound + haptics (bug):** the toggles were silenced by the system touch-sound/vibration
  settings. Now authoritative: sound via a short `ToneGenerator` click, haptic via the `Vibrator` directly
  (added the `VIBRATE` permission — normal, non-privacy; the no-INTERNET/no-storage guarantee is unchanged).
  ToneGenerator released in `onDetachedFromWindow`.
- **D-25 [Text Colour Bug] text colour / D-26 mid-word bug:** the recognised-word highlight is now a `ForegroundColorSpan`
  (colours the text, not the background); default colour reverted to a readable medium green `#2E7D32`.
  `shouldHighlightComposing` skips the colour when a letter follows the cursor (mid-word edit), so the two
  correction characters are no longer coloured.
- **D-29 [Punctuation Eats the Suggestion Space] punctuation eats accepted-suggestion space:** accepting a suggestion arms `pendingSuggestionSpace`;
  the immediately following sentence/clause punctuation (`SPACE_EATING_PUNCTUATION` = `.,!?;:)`) deletes the
  auto-added trailing space. One-shot — cleared as soon as a letter is typed or on a new field; spaces
  before typed punctuation are never stripped in general.
- **D-28 [Neighbour + Distance-2 Correction] proximity + distance-2 correction:** new pure `suggestion/KeyboardProximity` (QWERTZ adjacency map)
  + `EditDistance.weightedDistance` (weighted Levenshtein). The provider's fuzzy/autocorrect matching now
  accepts a candidate up to a total cost of 2, where a neighbouring-key substitution costs 1 and any other
  sub / indel costs 2 — so `komplezz`→`komplett` (two adjacent z→t slips) is caught, while two unrelated
  edits are rejected. Distance-1 behaviour is unchanged. **Works without the LLM** (the answer to the user's
  question: tier-3 adds context prediction on top, but typo correction must and does work offline).

### Round-2 slice 2: D-04 / D-14 / C-04 / D-21 / D-07 / A-07 (v0.7.9)
- **D-04 [Key Press Feedback (Flash)] flash (shortened again):** `flashDurationMs` 80→45→**28 ms** (Gboard-like; §14 D-28 still flagged
  it as too slow after 45, so this round goes to 28 — device-tune further if needed).
- **D-14 [In-Keyboard Long-Press Feedback] in-keyboard long-press feedback:** the long-press popup now shows for **single-alternative** keys
  too (umlauts, ß, AltGr, Greek tonos) — a one-cell preview bubble that confirms the press and commits on
  release, Gboard-style. `AdaptKeyboardView.popupAlternativesFor(key)` = `key.alternatives` else the single
  `key.hint`; `openPopup(key, alternatives)`; only a key with no secondary (the ?123 key) falls back to the
  listener action. (The vertical layout + punctuation reorg is the separate §14 D-22/D-23, not this.)
- **C-04 defaults:** recognised-word highlight now defaults **on** (`SettingsStore` default + pref
  `c04_highlight_enabled` true), default colour a lighter green `#FF81C784` (`SuggestionConfig.DEFAULT_
  HIGHLIGHT_COLOR`, arrays green preset, pref default). NB §14 D-25 supersedes this to colour the *text*
  not the background — next round.
- **D-21 [Key Cell Padding] key cell padding:** `gapPx` 3→**5 dp** between keys.
- **D-07 [Accelerating Backspace Hold] faster backspace hold:** `BackspaceRepeat` tuned — INITIAL 400→260, START 200→120, MIN 45→28,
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
- **D-11/D-12 [Earlier + Fuzzy Suggestions] earlier + fuzzy suggestions:** `DictionarySuggestionProvider.suggestionsFor` now merges
  prefix completions (shown from the 1st letter) with **fuzzy neighbours** (from the 3rd letter): single
  edit / umlaut-folded matches via the new pure `suggestion/Umlaut.fold` (ä→a, ö→o, ü→u, ß→ss) + the
  existing bounded `correctionCandidates`. So a valid-but-wrong "mut" still offers "mit", "grun"→"grün",
  "defaukt"→"Default". `autocorrectFor` is likewise umlaut-aware now. (Note: a junk-in-dict word being
  highlighted as "known" — the "Defaukt was green" report — is a data issue tied to C-04, not fixed here;
  the constructive part, offering "Default", is.)
- **D-15 [Caps Lock] Caps Lock:** double-tap Shift (within `DOUBLE_TAP_SHIFT_MS`=300) engages a persistent
  `AdaptKeyboardView.capsLock`; a further Shift press releases it. The Shift key shows "⇪" while locked,
  letters render/commit uppercase (`isUpperArmed()` = shifted || capsLock), `consumeShift` leaves capsLock
  intact, and a new field resets it.
- **D-19/D-20 [Page-Swipe Gesture] swipes:** a full-field horizontal swipe now cycles the surface/page
  (letters → symbols-1 → symbols-2, wrapping) via new `GestureAction.SWITCH_SURFACE_NEXT/PREV`,
  `KeyGesture.surfaceSwipe`, pure `PanelNavigation.swipePage`, and service `applySwipePage` — separate from
  the space-bar language swipe (G-01) and the backspace word-delete (G-02). D-20: the view now uses
  per-gesture thresholds (`resolveSwipe`): the small `spaceSwipeThresholdPx`=28dp only for the space-bar
  language swipe, the larger `fieldSwipeThresholdPx`=64dp for dismiss-down / surface-swipe / word-delete, so
  a faint down-swipe no longer hides the keyboard.

### Device-feedback batch D-01 / D-02 / D-05 / D-06 / D-09 (v0.7.7)
- **D-01/D-02 [Long-Press Popup with Alternatives] multi-alternative long-press popup:** `Key` gained `alternatives: List<String>`; a key with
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
- **D-05/D-06 [Key sound + haptics] optional key sound + haptics (default off):** two settings (`d05_key_sound`, `d06_key_haptics`)
  through `RawSettings`/`AdaptSettings`/`SettingsMapper`/`SettingsStore` + a new "Tasten-Rückmeldung"
  preference category (two switches). The view holds `soundEnabled`/`hapticsEnabled` (pushed in
  `applySettings`) and fires on ACTION_DOWN: `AudioManager.playSoundEffect(FX_KEYPRESS_STANDARD)` (lazy
  AudioManager) and `performHapticFeedback(KEYBOARD_TAP)`. **No VIBRATE permission** — `performHapticFeedback`
  routes through the window system, preserving the minimal-permission stance (dropped the deprecated
  `FLAG_IGNORE_GLOBAL_SETTING` to stay warning-free).
- **D-09 [Raw-Tap Recording (Diagnostic)] raw-tap recording (opt-in diagnostic):** setting `d09_record_raw_taps` (default off, in the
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
- **D-03 [Space Bar Shows the Language] space bar shows the language:** `AdaptKeyboardView.spaceLabel` (a view property, drawn for
  `KeyCode.SPACE` in `labelFor`, so it survives layout rebuilds); the service pushes the current input
  language's label via `updateSpaceLabel()` → `languageLabel(activeLanguage)` ("Deutsch" / "Ελληνικά";
  "English" mapped for completeness but never the active alphabet — English is only auto-detected for
  autocorrect). Called from `onCreateInputView`, `onStartInputView` and `toggleLanguage` (G-01), so the
  label tracks the space-swipe switch. The G-01 toast now reuses `languageLabel`.
- **D-04 [Key Press Feedback (Flash)] space bar (and every special key) flashes on press:** root cause was `pressedKeyPaint` using
  `key_background_special` — the *same* colour the special keys already draw at rest, so space/shift/enter
  showed no change when pressed. Added a distinct `key_background_pressed` (#A6C8FF) colour for the pressed
  paint. Plus a **post-release flash** (`flash(key)` / `flashKey` held for `flashDurationMs` = 80 ms via
  the existing handler) so even a sub-frame quick tap is visibly acknowledged; `onDraw` highlights
  `pressedKey || flashKey`; `cancelFlash()` on the next ACTION_DOWN. Flash fires on the tap-emit path only
  (not on swipe/long-press).
- **D-07 [Accelerating Backspace Hold] accelerating backspace-on-hold:** pure `keyboard/BackspaceRepeat` (unit-tested, 6 tests):
  `INITIAL_DELAY_MS` = 400 before the first repeat, `nextDelayMs(step)` geometric decay from
  `START_DELAY_MS` 200 → floor `MIN_DELAY_MS` 45 (factor 0.82), and `deletesWord(charsDeleted)` switches to
  word-wise once `WORD_MODE_AFTER_CHARS` = 18 chars (~3 words) have gone. The view owns the timer
  (`scheduleBackspaceRepeat` on ACTION_DOWN of `KeyCode.DELETE`, cancelled on UP/CANCEL/move-beyond-slop —
  a move is a G-02 swipe, not a hold) and fires `OnBackspaceRepeatListener.onBackspaceRepeat(step)`;
  `backspaceRepeated` suppresses the would-be single-delete tap on release so a hold never double-counts.
  The service's `handleBackspaceRepeat(step)` resets on step 0, deletes composing chars first, then
  committed text char-wise (via the shared `deleteOneBefore`) and word-wise (via `WordBoundary`) past the
  threshold; `backspaceHeldChars` tracks the count.
- **D-10 [Backspace at the Entry Start] backspace at start of entry:** the single-char delete path is now `deleteOneBefore(ic)` — when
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
