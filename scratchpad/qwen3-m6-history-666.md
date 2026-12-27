
---

## §666 - the recipe companion: the F-Droid release recipe names the native build (M6, docs-only)

The model-transfer round's recipe milestone (doc/plan/qwen3-model-transfer.md, D-652, M6) is a
docs-only companion: doc/recipes/fdroid-release.md's step 4 (the RECIPE build) now names the native
facts the fresh-clone build carries since M1 - `assembleRelease` builds the CMake/NDK part with it,
the build environment needs the repo-pinned `ndkVersion` (28.2.13676358, r28c) and CMake 3.22.1, AGP
auto-installs both when missing and the SDK licences are accepted, and the F-Droid bot build pulls
the native build automatically with the Gradle build - no fdroiddata hand edit needed, the
CMake/Ninja stages simply appear in the bot's own build log. The RECIPE's flow itself (fresh clone,
tag checkout, keystore in/out, `--no-build-cache --no-configuration-cache`) is unchanged per the
plan. The zip-entry verification (no vcs-/dependency- blocks, D-481) covers the native .so the same
way it covers everything else in the APK. Docs-only - no code, no bump (rules/version-bump.md);
push rides the user's own git push.
