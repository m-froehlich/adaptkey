import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

// D-223: release-signing credentials live in a gitignored keystore.properties (next to the equally
// gitignored local.properties) rather than inline here, so the actual keystore path/passwords never reach
// version control. Absent entirely on a checkout that hasn't set one up - only :app:assembleRelease needs it.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        FileInputStream(keystorePropertiesFile).use { load(it) }
    }
}

android {
    namespace = "de.froehlichmedia.adaptkey"
    compileSdk = 35
    // The qwen3-model-transfer plan (M1): the llama.cpp native build's toolchain is
    // pinned so the F-Droid recipe reproduces the exact build (r28c; 16-KB-page
    // alignment is its default behaviour for arm64, the linker flag below is the
    // explicit guarantee).
    ndkVersion = "28.2.13676358"
    
    defaultConfig {
        applicationId = "de.froehlichmedia.adaptkey"
        minSdk = 26
        targetSdk = 35
        // Versioning: only the third digit is bumped per APK (0.8.3 -> 0.8.4 -> ... -> 0.8.10 -> 0.8.11).
        // versionCode just keeps counting up by 1 per release regardless of the versionName - Android
        // requires it to strictly increase for updates to install, and it doesn't need to encode the
        // version number in any particular way.
        // D-283: explicit user request bumped the minor version 0.8.154 -> 0.9.0 here (not a further third-
        // digit step) to mark the D-280/D-281/D-282 multi-language rollout as its own milestone; no code
        // change accompanies this bump.
        // D-315: explicit user request bumped 0.9.26 -> 1.0.0 - a major-version milestone marker, not a
        // further third-digit step, requested right after D-314 (AZERTY) closed out the multi-language
        // rollout's last open layout gap; no code change accompanies this bump either.
        // D-404: explicit user request bumped 1.0.112 -> 1.1.0 - a minor-version milestone marker, not a
        // further third-digit step, requested right after the adjective paradigm project (Tier 1, all three
        // parts of speech) and its non-LLM lemma-linking follow-up closed out D-404 end to end.
        // D-450-followup: explicit user request bumped 1.1.78 -> 1.2.0 - a minor-version milestone marker,
        // not a further third-digit step, requested on the same commit that adds the first Cyrillic-script
        // language pack (Serbian) and the non-Latin-layout generalisation it required.
        // D-604: explicit user request bumped 1.3.47 -> 1.4.12 - a minor-version milestone marker closing the
        // dictionary-quality-next-level plan (the twelve rounds D-581..D-592 plus the D-603 nextword-window
        // device finding); no code change accompanies this bump.
        // D-508: the gesture/long-press calibration for slow users - the space long-press arm cancels on
        // motion alone (D-380's smear protection deliberately dropped for the space bar), an armed-but-
        // never-moved slow tap commits its space, the swipe travel becomes user-scalable (space/field
        // percent sliders), the D-07 backspace repeat initial delay becomes a setting, and three
        // input-tempo profiles (apply-once over the delay/swipe sliders) ship in the calibration screen
        // and the settings.
        // D-492 paste shape: the editor's composing-span echo is tracked (lastEchoComposingSpanPresent),
        // a span killed at a matching caret is re-marked in place after synchronous caret+content
        // verification (ComposingSpanReMark), and the cosmetic composingPreviewRunnable rewrite is gated
        // on the same helper - the captured paste-into-Chrome duplication ("BesuchBesuch") is closed.
        // D-490: the D-348 double-tap-Backspace revert becomes the fresh-install default (on) - a pure
        // default flip at the four default sites; an explicitly stored Off keeps working, no migration.
        // D-500/C-28: the auto-capitalisation switch (default on) - the off state is a coarse gate on
        // AdaptKey's proactive caps: no live Shift-arming anywhere, and the ordinary commit skips the
        // linguistic force-capitalisation rules (noun-only, LLM lift, acronym restore).
        // D-515: the apostrophe-key switch for the non-English layouts (default off - the English-style
        // QWERTY arrangement always shows the key; QWERTZ/AZERTY keep their canonical middle row unless
        // the user opts in).
        // D-544: the dedicated apostrophe key's character becomes an ordinary word character - never a
        // commit character (it composes into the token, a leading one too), considered by autocorrect
        // like the normal letters, and learnWord/learnWordStrong accept it, so "ist's"/"sieht's" are
        // learned whole; the shared WordExtent.isWordChar definition keeps the composing/reclaim/
        // learning consumers in lockstep.
        // D-545: the German "jetzt" frequency recalibrated for the conversational register (1499 -> 15000,
        // de pack version 51 -> 52) so the bar's own prefixes always surface it first, plus the settings-
        // rebuild providers now carry the layout's own KeyboardProximity again.
        // D-546: the S-11 dual-casing chips take their candidate's own ranked slot while typing
        // (AmbiguousCasingPlacement, in place instead of back-append), and the ranked-list exclusion is
        // removed - a learned casing override ("Jetzt" over "jetzt") can no longer cut the word out of
        // its own suggestion bar.
        // D-547: a freshly learned entry for an already-bundled word is born with the bundled reading(s)
        // alongside its category hint (e.g. "Jetzt" over bundled OTHER: NOUN,OTHER) - the casing override
        // stays, but the entry alone no longer nails the word to noun-only capitalisation, and the
        // Learned Words editor shows the honest union.
        // D-548: pinned ambiguous continuations expand into their casing pair at their own leading slot
        // (superseding v1.2.85's single-casing exemption) - the pinned capital reading no longer sits in
        // front unreplaced while the pair lands later and duplicates it.
        // D-554: when C-09 hides the number row, the §48 swipe-up on the letters surface reveals it
        // together with the extra row; every extra-row close clears the transient reveal with it.
        // D-555: the dedicated bottom-row emoji key right of the combined `!?#` key - setting
        // d555_bottom_row_emoji_key default ON, funded from the L-02 widening (variant A surplus
        // rule), hidden while C-27 puts the emoji mode in the combined key's own slot.
        // D-598: the language-pack rows get their display rework - endonym + localized name in
        // parentheses (offline CLDR names, "so similar"-dedup with a pinned pair snapshot),
        // two-part status line (install state + version on the left, available version + quality
        // right-aligned), English's built-in line alongside its kept disabled button.
        // D-598 device feedback (2026-11-28, "fast perfekt"): the built-in row now shows the bundled
        // dictionary's content version + its ledger quality (`v4 · Q18`), same shape as every pack
        // row. UI-only; no dictionary data change so no pack and no reseed bump (M8-pin n/a).
        // Built-in row re-check pending at the device.
        // D-588: the deployment-pins round's concluding bump - the three invariant pins
        // (DeploymentPinsTest: catalog == version.txt == hosted archive; BUNDLED_DICTIONARY_VERSION
        // == the en stamp) and the en-stamp heal 1 -> 5 ride this build for the device glance.
        // Test-and-stamp-only; no dictionary data change so no pack and no reseed (M8-pin n/a
        // for this round's own assets).
        // D-591: the EN colloquial register floors round's concluding bump - the 14 lifts + 11 adds
        // (gonna/wanna/ok/okay/really-class up, btw/idk/fyi/y'all-class in, documented floors),
        // the colloquial-floor gate check, the en reseed 5 -> 6 and the catalog stamps (quality
        // 21 -> 26, coreMissing {Q07}) ride this build for the device glance; full suite green,
        // release APK built below; no pack (EN is bundled), push rides the user's own git push.
        // D-605: the Alt-assignment operator relocation's concluding bump - * as f's right corner
        // (the f-hook beside it as the left one), the + slot retired onto c's left corner, minus on
        // g and slash on v as comma-popup redundancies, and the stale f=f-hook base copy dropped
        // from all 25 overlay packs (de 61) ride this build for the device glance; full suite green,
        // release APK built below; pack push rides the user's own git push (hosted archives =
        // language-packs/ raw URLs).
        // D-608: the installed-language A-03 routing round's concluding bump - the classifiers judge
        // only installed packs' profiles and the minWords guard moves 2 -> 3 (the "Test rin" -> "run"
        // repro) ride this build for the device glance; full suite green, release APK built below;
        // no pack/data change, push rides the user's own git push.
        // D-612: the acronym canonical restore round's concluding bump - the D-457 restore fires for
        // every typed casing of a known all-caps entry ("Etf"/"Ter"/"Msci" commit as "ETF"/"TER"/"MSCI"
        // instead of half-cased; the A-07/D-348 revert covers the rare deliberate "Nato"-style
        // capitalisation, C-28-off still skips the restore entirely) rides this build for the device
        // glance; full suite green, release APK built below; no pack/data change, push rides the
        // user's own git push.
        // D-629b/D-630-followup: the first device cycle's two misses ride this build - the D-494
        // other-language shield narrows to its flood class (a mid-sentence differently-cased typing
        // like "MSCI World" beside the English "world" now promotes a learned override, so the
        // bundle-less next-word branch has a surface to show; one retype seeds it), and the D-630
        // acronym sibling ranking becomes a rank-preserving score boost (the controller re-sorts by
        // score at S-03/S-04, so the list-order cut never arrived; "ETF" before "ETFs" after "etf").
        // D-631: the word-delete swipe (G-02, swipe left on backspace) becomes reachable - its own
        // 44 dp threshold class beside the space base (was the unreachable 93.5 px field distance),
        // the hold's release-time tap suppression restored (dead since v1.0.93: every hold release
        // fired one extra single delete), and a genuinely directed stroke ends the repeat while
        // D-340's slide-off survival and D-07's accelerating hold stay verbatim; the X-01 field log
        // rides the same build, so the user's device cycle is both acceptance and diagnosis.
        // D-632: the period/comma round's concluding bump - a swipe on the letters surface's period
        // and comma keys opens their alt popup instantly (the OPEN_ALT_POPUP policy ranked behind
        // G-03's dismissal and ahead of the §48 settings row and the D-19 page switch, the shared
        // isAltPopupSwipeKey predicate, the per-key 44 dp class generalized from the D-631 class, the
        // popup over the exact long-press path with the D-614 hysteresis and the fast-flick release
        // completion, the D-380 smear gate Space-like for these two keys) and the ALT_SWIPE feature
        // tip armed at the first swipe-opened popup (one chip string, all 32 locales) ride this build
        // for the device glance; full suite green on the bumped state (2,155 per variant, 0 failures,
        // +7 pins), release APK built below; no pack/data change, push rides the user's own git push.
        // D-632 follow-up (2026-12-08): the slow-smear long-press restored - the period/comma keys
        // leave the space bar's motion-cancels side of the D-380 long-press-cancel gate and take the
        // ordinary smear-hold protection again (both triggers open the same popup, so the protection
        // no longer fights anything): a slow smear keeps the arm alive and the popup opens at the
        // long-press timeout counted from ACTION_DOWN, mid-smear (was: arm killed on the first
        // sub-distance move, popup very late or never for a short slow smear); the swipe-instant-popup
        // feature, the still-hold long-press and G-03 stay verbatim. Follow-up bump for the device
        // glance; full suite green (2,155 per variant, 0 failures, unchanged); push rides the user's
        // own git push.
        // D-633/D-634/D-635: the question-mark-and-page-navigation round's concluding bump - the URL
        // row's / key carries ? as its left corner (the popup opens with the ? cell, the / stays the
        // value-based release default, the right corner keeps the D-98 triangle via the widened
        // free-corner rule), the special-characters page's ! key gains ? as its first primary alt
        // (right corner, alternatives ["!", "?"]), the math page goes auto-only (the D-19 cycle is
        // two-part letters <-> special characters, the page-2 ?123 button is the ABC return now, the
        // combined key's long-press is the one manual route onto the number layer, its up-swipe
        // retired), and the four user-facing string families follow across all 32 locales; no pack/
        // data change, push rides the user's own git push.
        // D-634 follow-up bump (2026-12-08): the special-characters page's ! key loses its own ! as a
        // popup cell - the single direct-commit hint shape of its row neighbours (the ? stays the right
        // corner, a long-press commits the ? directly, no popup and no selection wait). This build also
        // carries the merged GitHub PRs #23 (settings hierarchy: the settings page splits into a root
        // page with sub-screens) and #32 (settings search: a BM25F engine with prefix and typo matching,
        // indexed screens, per-locale keywords) plus the test-worker heap bump they need; full suite
        // green on the bumped state (2,196 per variant, 0 failures); device-glance build follows this
        // commit - the device round accepts on 1.4.33/669; push rides the user's own git push.
        // D-636 (2026-12-08): the alt-hints-visibility round's concluding bump, arrived by merging the
        // user's own open GitHub PR 25 (merge-first) - both corner glyph families (right/left hints, the
        // +- sign-flip glyph, the D-98 more-alternatives triangle) behind one draw-only gate, default ON;
        // popups, long-press, the D-614 hysteresis and all swipes untouched. The PR's show_key_hints key
        // renamed to the schema-conform d636_alt_hints_visible, the switch moved onto the layout
        // sub-screen the PR's flat-file edit had missed, search-keyword rows added, the hierarchy-pin
        // fixtures grown with the new key; the kept deviations (triangle hides when OFF, PR wording)
        // documented in the plan's section 5 addendum. Full suite green on the bumped state (2,204 per
        // variant, 0 failures); device-glance build follows this commit - the device round accepts on
        // 1.4.34/670; push rides the user's own git push.
        // The external-PR merge round's concluding bump (2026-12-08): four of nielstron's open GitHub
        // PRs merged merge-first into the moved-forward main, each with its own review verdict riding
        // the merge commit - PR 24 (the apostrophe key becomes three-way: never / English layouts only /
        // all layouts, the D-515 boolean migrating once, key aligned to d515_apostrophe_key_mode), PR 27
        // (address-book names as in-memory known words behind an opt-in switch sharing the D-191
        // permission flow, never persisted nor learned, key aligned to d191_contact_names_enabled), PR
        // 31 (the Enable / Switch to AdaptKey row at the top of the settings root, never persisted), PR
        // 34 (the backspace repeat-speed slider, 50-300 % in steps over every repeat tick delay with a
        // 15 ms floor, key aligned to d508_backspace_repeat_speed_percent). All four ported onto the
        // split settings screens with search-keyword rows and grown hierarchy pins. Full suite green on
        // the bumped state (2,265 per variant, 0 failures, +61 over the pre-merge 2,204); the
        // device-glance build follows this commit; push rides the user's own git push.
        // The second external-PR merge round's concluding bump (2026-12-08): PR 26 (D-644 keyboard
        // skins - classic plus Gboard-style system-following/light/dark palettes, one skin across
        // keyboard, suggestion bar, extra row and emoji panel, arrived by merging external GitHub PR 26
        // with the key aligned to d644_keyboard_skin) and PR 36 (the dictionary-reload race fix - a
        // dictionaryLoadLock serializes the per-prefs-write loadStores calls, two overlapping loads of
        // a fresh pack database crashed with 'table already exists' / SQLITE_BUSY). The skin's
        // page-switch style drops the retired KeyCode.NUMERIC (D-635). Full suite green on the bumped
        // state; the device-glance build follows this commit; push rides the user's own git push.
        // The perf-review round's first concluding bump (2026-12-10): PR 28 (nielstron, "Perf: cut
        // dictionary queries on the typing path") merged merge-first as c122351f with the full review
        // verdict in the merge commit - the SQLite store's blacklist key set + word-row LRU with
        // per-database-file shared write counters, the blacklist-after-cost-check reorder, the
        // adjacent-tier scan for known tokens, the continuation memo with generation + recency-range
        // invalidation, the once-per-language diacritic folding and TokenRepair reuse, the diagnostics
        // gating (release logcat silent without the recording toggle - the one intentional behaviour
        // change), the single bar render at 0 ms re-sort and the 80-char tokenContextBefore cap; all
        // three merge conflicts (the PR branched before PR 27) resolved keeping the contact-name
        // awareness on the TokenRepair reuse. Full suite green on the bumped state (2,294 per variant,
        // 0 failures); the device-glance build follows this commit; push rides the user's explicit
        // instruction ("commit + push").
        // D-648: the finale's first concluding bump (2026-12-11) - the amber origin tint (the D-641
        // finale's M0): the LLM-only amber class derived by the pure Tier3OriginMarking side channel
        // beside the untouched origin-free Suggestion, the render-only fromLlm flag through the PR-30
        // in-place flow, the new semantic barTier3Text (#B8860B/#D4A017) inherited by both skins.
        // Code + tests committed green in the preceding commits 4ddb8650 (code) / 1b1fd3e2 (docs).
        // One bump per completed milestone as its own commit, after the green full suite per variant
        // (2,443 tests each, 0 failures, +16 over the pre-round 2,427), before the device-glance build
        // (the RELEASE variant for the glance - the certificate must match the installed app), per
        // rules/version-bump.md. Patch step within the 1.5.x scheme. No other change - the APK follows
        // this commit. The device round accepts on 1.5.2/686: a word typed that triggers refines puts
        // the LLM-only chips in amber while dict/learned chips stay unchanged, a skin switch keeps the
        // role, the dark theme reads cleanly. Push rides the user's explicit instruction.
        // D-641: the finale's second concluding bump (2026-12-11) - the next-word wiring (M1): the
        // Instruct + bigram-injection prompt (sentence-aligned 256-character context, the known
        // window surfaces injected), the identity-claiming parser, the own-executor PR-33 order with
        // the narrow gates (model + C-06 + no password field), the shared D-617/D-629 surface
        // resolution, the agreement-by-surface-identity merge and the TIER3_NEXTWORD tip with its
        // 32-locale string. Code + tests committed green in the preceding commits 7214a3d8 (code) /
        // b7179a49 (docs). One bump per completed milestone as its own commit, after the green full
        // suite per variant (2,463 tests each, 0 failures, +20 over M0's 2,443), before the
        // device-glance build, per rules/version-bump.md. Patch step within the 1.5.x scheme. No
        // other change - the APK follows this commit. The device round accepts on 1.5.3/687: "Ich
        // habe den" (or any context without learned continuations) shows an amber chip with a
        // casus-appropriate continuation within the latency budget, accepting it learns the bigram,
        // the tip stands exactly once. Push rides the user's explicit instruction.
        // D-641: the finale's third concluding bump (2026-12-11) - the battery setting + the
        // battery-saver pause + the diagnostics (M2): the d641_llm_nextword_suggestions switch
        // (default ON per the section-2a call) beside the C-06 threshold in the D-618 end-to-end
        // shape with 32-locale strings and search keywords, the fresh-per-dispatch
        // PowerManager.isPowerSaveMode pause, and the request/answer/latency diagnostics lines.
        // Code + tests committed green in the preceding commits 2ddc2891 (code) / f5173ddc (docs).
        // One bump per completed milestone as its own commit, after the green full suite per variant
        // (2,464 tests each, 0 failures, +1 over M1's 2,463), before the device-glance build, per
        // rules/version-bump.md. Patch step within the 1.5.x scheme. No other change - the APK
        // follows this commit. The device round accepts on 1.5.4/688: the setting off produces zero
        // LLM requests (the diagnostics prove it), on restores them without a restart, battery-saver
        // mode pauses them, and the switch survives a backup round-trip. Push rides the user's
        // explicit instruction.
        // D-641: the finale's fourth and last concluding bump (2026-12-11) - the families become
        // exportable (M3): the backup codec's learned-word rows carry the lemma field (optional key,
        // the one-sided restore fill never overwriting a manual link) and the Learned Words editor
        // exports the stock-TSV over the full inventory in the exact dict.tsv grammar.
        // Code + tests committed green in the preceding commits a57fe0b0 (code) / cf718820 (docs).
        // One bump per completed milestone as its own commit, after the green full suite per variant
        // (2,472 tests each, 0 failures, +8 over M2's 2,464), before the device-glance build, per
        // rules/version-bump.md. Patch step within the 1.5.x scheme. No other change - the APK
        // follows this commit. The device round accepts on 1.5.5/689: an editor TSV export reads as
        // dict.tsv columns with the lemma column exactly on linked rows, a backup import restores
        // the families with their links, and an existing manual link survives an import carrying a
        // different one. Push rides the user's explicit instruction.
        // D-641: the device-round follow-up bump (2026-12-11) - the LLM-usage diagnostics (the user's
        // first device report made the word-end path undiagnosable from the app alone): gate-skip
        // lines, generation-failure lines, the RAW model text on the answer (240-char cap), the
        // prepared-surfaces line, the apply line with amber=/amberInBar=, and the provider-build
        // line (the settings screen reads the FILE, the runtime build can still fail). Code + tests
        // committed green in the preceding commits a6aa113b (code) / 6d153285 (docs). One bump for
        // the device glance as its own commit, after the green full suite per variant (2,473 tests
        // each, 0 failures, +1 over M3's 2,472), per rules/version-bump.md. Patch step within the
        // 1.5.x scheme. No other change - the APK follows this commit. The device round reads the
        // diagnostic log on 1.5.6/690 and its decision tree decides the next move (re-import /
        // ChatML prompt round / reserved amber slot). Push rides the user's explicit instruction.
        // D-651: the sentence-boundary cut for the n-gram chain (2026-12-11) - a committed sentence
        // terminator (.!?) or a deliberate line break clears previousWord/previousPreviousWord, so the
        // next sentence's first word never learns a bigram/trigram against the previous sentence's last
        // word (the reported random next-word chips after every full stop). The cut asks the same live
        // question the capitalisation arming already asks (sentenceStartBefore); comma never passes
        // (A-02 untouched), abbreviation/enumerator periods keep the chain. Code committed green in the
        // preceding commit 04eb85c6, docs in 1d999fae; full suite green (debug variant, 0 failures),
        // assembleRelease green. One bump as its own concluding commit after the green suite, per
        // rules/version-bump.md. Patch step within the 1.5.x scheme (1.5.6 -> 1.5.7); versionCode
        // simply keeps counting up. No other change - the APK follows this commit. The device round
        // accepts on 1.5.7/691: no random chips at a pending sentence boundary, no cross-sentence
        // learned rows from fresh typing, comma/abbreviation behaviour unchanged. Push rides the
        // user's explicit instruction.
        // D-641: the device-round finding-2 bump (2026-12-11) - the tier-3 ONNX pipeline gets the
        // ai.onnxruntime keep treatment (the provider build failed on the device with
        // NoClassDefFoundError: BpeTokenizer while the settings screen read the model FILE "Bereit",
        // so every word-end request died in the model=absent gate and the whole LLM stayed silent in
        // release builds) and the provider-build error line travels with its first 6 frames plus the
        // full cause chain. Code + docs committed green in the preceding commits 172bae5a (code) /
        // 14ac6937 (docs). One bump for the device glance as its own commit, after the green full
        // suite (debug variant, 2,473 tests, 0 failures) and a green :app:assembleRelease, per
        // rules/version-bump.md. Patch step within the 1.5.x scheme (1.5.7 -> 1.5.8); versionCode
        // simply keeps counting up (691 -> 692). The 691 slot's own D-651 device round (the
        // sentence-boundary cut) is not accepted on the device yet and rides the 692 build unchanged
        // (the fc9c31cc slot-collision precedent), so the device round installs 692 FRESH - a fresh
        // install also rebuilds the device's optimized artifacts, which is part of the diagnosis:
        // the provider-build line must read built=true, a word that triggers refines shows amber
        // chips, "Der Anstrich eines grünen " shows amber casus continuations; if the NCDFE returns
        // despite the keep rule, the new frames+cause line decides. No other change - the APK
        // follows this commit. Push rides the user's explicit instruction.
        // D-641: the device-round finding-3 bump (2026-12-11) - the model screens learn the runtime
        // truth: the settings row's "Bereit" is claimed only over a provider that actually built, a
        // failed runtime build reads as "Start fehlgeschlagen" with the short error on the model
        // screen, an unverified file says "Installiert" (the Tier3RuntimeState store carries the
        // state, written by the service on every provider build attempt and cleared on model
        // removal). Code + tests committed green in the preceding commits 88e1e250 (code) /
        // fe1f43f7 (docs). One bump for the device glance as its own commit, after the green full
        // suite (debug variant, 2,486 tests, 0 failures, +13) and a green :app:assembleRelease, per
        // rules/version-bump.md. Patch step within the 1.5.x scheme (1.5.8 -> 1.5.9); versionCode
        // simply keeps counting up (692 -> 693). The 692 slot's own finding-2 round (the
        // ai.onnxruntime keep treatment for the tier-3 pipeline + the frames/cause error line) is
        // not accepted on the device yet and rides the 693 build unchanged (the fc9c31cc
        // slot-collision precedent), so the device cycle installs 693 FRESH - a fresh install also
        // rebuilds the device's optimized artifacts - and accepts both rounds at once: the
        // provider-build line reads built=true, refines show amber chips, "Der Anstrich eines
        // grünen " shows amber casus continuations, the sentence-boundary cut (D-651) holds, and the
        // settings row says "Bereit" only when the provider truly stands. No other change - the APK
        // follows this commit. Push rides the user's explicit instruction.
        // D-641: the device-round finding-4 bump (2026-12-11) - the device refuses UNICODE_CHARACTER_CLASS
        // (IllegalArgumentException in BpeTokenizer's own static initialiser on the API 37 device: the
        // class died on first touch, the NoClassDefFoundError shadow explained finding 2, and the whole
        // LLM had never once run on the device), so the GPT-2 pre-tokenisation regex's \s/\S semantics
        // are written out as explicit Unicode ranges - no flag, one pattern everywhere, the parity
        // golden vectors judge exactly what the device compiles. Code + tests committed green in the
        // preceding commit b02958ee (code) / 8bb6efc1 (docs). One bump for the device glance as its
        // own commit, after the green full suite (debug variant, 2,487 tests, 0 failures, +1) and a
        // green :app:assembleRelease, per rules/version-bump.md. Patch step within the 1.5.x scheme
        // (1.5.9 -> 1.5.10); versionCode simply keeps counting up (693 -> 694). The 693 rounds
        // (finding 2's keep treatment + frames/cause line, finding 3's honest model screens) are not
        // accepted on the device yet and ride the 694 build unchanged (the fc9c31cc slot-collision
        // precedent), so the device cycle installs 694 FRESH - a fresh install also rebuilds the
        // device's optimized artifacts - and reads: the provider-build line built=true (the ONNX
        // session itself is then the first genuinely unverified station), the settings row "Bereit"
        // (now honestly earned), refines showing amber chips, "Der Anstrich eines grünen " showing
        // amber casus continuations, and the sentence-boundary cut (D-651) holding. No other change -
        // the APK follows this commit. Push rides the user's explicit instruction.
        // D-641: the device-round finding-5 bump (2026-12-11) - the generation health guard: a
        // persisted in-flight marker every generation sets before its Run() and every survived
        // generation clears, a crash streak that parks generation for the session after two process
        // deaths during it (a native ONNX crash is uncatchable - without the guard every provider
        // build re-fired the backfill and re-crashed the keyboard in a loop), crashGuard skips in all
        // four LLM paths so the keyboard stays usable with the LLM parked, recovery through a survived
        // generation or the model re-import's fresh-trial clear; plus the first-generation canary,
        // per-path failure logging with class and message (the refine predict previously ran uncaught
        // on the executor thread), and the build-in-flight guard against the reconcile churn. Code +
        // tests committed green in the preceding commits 5457a98a (code) / ef077841 (docs). One bump
        // for the device glance as its own commit, after the green full suite (debug variant, 2,493
        // tests, 0 failures, +6) and a green :app:assembleRelease, per rules/version-bump.md. Patch
        // step within the 1.5.x scheme (1.5.10 -> 1.5.11); versionCode simply keeps counting up
        // (694 -> 695). The 694 round (the regex flag farewell) is not accepted on the device as a
        // whole yet and rides the 695 build unchanged (the fc9c31cc slot-collision precedent), so the
        // device cycle installs 695 FRESH and expects up to two crashes while the streak fills, then
        // a stable keyboard with generation crash streak=2 suspended=true in the log - the LLM parked,
        // the cause standing in the log when it is a Java failure, everything pointing at the native
        // Run() (the q4f16/INT4 kernels of the bundled ORT version) when it is not. No other change -
        // the APK follows this commit. Push rides the user's explicit instruction.
        // D-641: the device-round finding-6 bump (2026-12-11) - the missing position_ids: the q4f16
        // export requires an explicit position_ids input and its RotaryEmbedding node read it
        // directly ("Missing Input: position_ids" in every generation - refine and next-word alike,
        // caught cleanly by finding 5's wraps), so every generation failed before any tensor math;
        // the session now builds position_ids per step as the absolute positions of the current
        // tokens and attaches attention_mask/position_ids only when the graph declares them. Code +
        // tests committed green in the preceding commits 7415d140 (code) / 573cec5d (docs). One bump
        // for the device glance as its own commit, after the green full suite (debug variant, 2,495
        // tests, 0 failures, +2) and a green :app:assembleRelease, per rules/version-bump.md. Patch
        // step within the 1.5.x scheme (1.5.11 -> 1.5.12); versionCode simply keeps counting up
        // (695 -> 696). The 695 round (the generation health guard + full execution logging) rides
        // the 696 build unchanged (the fc9c31cc slot-collision precedent), so the device cycle
        // installs 696 FRESH with the next-word setting ON and judges by the truth sentences: "Der
        // Anstrich eines grünen " shows amber genitive chips beside the white own bigrams, "Ich habe
        // den " shows amber accusative chips, "Wir treffen uns am " the Freitag/Bahnhof-class, refine
        // shows amber completions on Anstri/Regenb - amber only for LLM-only words, agreement stays
        // white. No other change - the APK follows this commit. Push rides the user's explicit
        // instruction.
        // D-641: the device-round finding-7 bump (2026-12-11) - the fp32 logits read as fp16 halves:
        // the q4f16 export's logits output is FLOAT32, the argmax read them as fp16 halfwords,
        // doubled the apparent vocabulary and picked out-of-range token ids (idx=89320 against
        // [-49152, 49151] at embed_tokens/Gather), so the argmax goes dtype-aware - the session
        // queries its own output info once, FLOAT16 keeps the fp16-shorts path, anything else reads
        // plain floats, and the pure argmax helper is pinned in both dtype paths. Code + tests
        // committed green in the preceding commits 1bc93f14 (code) / 08fdd0a9 (docs). One bump for
        // the device glance as its own commit, after the green full suite (debug variant, 2,497
        // tests, 0 failures, +2) and a green :app:assembleRelease, per rules/version-bump.md. Patch
        // step within the 1.5.x scheme (1.5.12 -> 1.5.13); versionCode simply keeps counting up
        // (696 -> 697). The 696 round (the missing position_ids) rides the 697 build unchanged (the
        // fc9c31cc slot-collision precedent), so the device cycle installs 697 FRESH and finally
        // drives the truth sentences: "Der Anstrich eines grünen " shows amber genitive chips beside
        // the white own bigrams, "Ich habe den " shows amber accusative chips, "Wir treffen uns am "
        // the Freitag/Bahnhof-class, refine shows amber completions on Anstri/Regenb - amber only
        // for LLM-only words, agreement stays white; the log judges via answer raw=/ms=/amber=/
        // amberInBar=, and valid-but-nonsense raws would be model quality with the prompt round
        // (ChatML template + answer discipline) as the next station. No other change - the APK
        // follows this commit. Push rides the user's explicit instruction.
        // D-641: the device-round finding-8 bump (2026-12-11) - the refinement stops moonlighting as
        // a next-word source: with a composing token the parser yields ONLY the completion of the
        // current token (input + letter-head, or nothing when the model itself skips the token
        // boundary), the model's continuation words beyond the letter head no longer surface as
        // chips mid-word, and the next-word production belongs to the dedicated next-word path (the
        // user's report on the finally-amber build: "das LLM schlaegt bereits das naechste Wort
        // vor"). Code + tests committed green in the preceding commits d3064f9b (code) / 72a35287
        // (docs). One bump for the device glance as its own commit, after the green full suite
        // (debug variant, 2,497 tests, 0 failures) and a green :app:assembleRelease, per
        // rules/version-bump.md. Patch step within the 1.5.x scheme (1.5.13 -> 1.5.14); versionCode
        // simply keeps counting up (697 -> 698). The 697 round (the dtype-aware argmax) rides the
        // 698 build unchanged (the fc9c31cc slot-collision precedent). No other change - the APK
        // follows this commit. Push rides the user's explicit instruction.
        // D-641: the device-round finding-9 bump (2026-12-11) - the model gets its native ChatML
        // frame: SmolLM2-INSTRUCT answers with far more answer discipline inside it than to an
        // instruction appended to raw text (the reported weak "bekannt"-class next-word chips), and
        // the decode stops at the answer shape - a per-token shape check ends the run once the known
        // continuations plus the model's own words are complete, instead of draining the whole
        // 16-token budget, which on a phone CPU was the reported ~2 second pop-in; the NEXT_WORD
        // budget drops to 12 as the worst-case cap. Code + tests committed green in the preceding
        // commits 285ede4d (code) / 95493daa (docs). One bump for the device glance as its own
        // commit, after the green full suite (debug variant, 2,501 tests, 0 failures, +4) and a
        // green :app:assembleRelease, per rules/version-bump.md. Patch step within the 1.5.x scheme
        // (1.5.14 -> 1.5.15); versionCode simply keeps counting up (698 -> 699). The 698 round (the
        // completion-only refinement) rides the 699 build unchanged (the fc9c31cc slot-collision
        // precedent), so the device cycle installs 699 FRESH: the ms= line measures the latency, the
        // raw= line reads the quality, and the value question ("weit entfernt von einem Mehrwert")
        // is decided on the device, not in code. No other change - the APK follows this commit.
        // Push rides the user's explicit instruction.
        // D-641: the device-round finding-10 bump (2026-12-11) - raw continuation wins: the next-word
        // path drops the instruction frame entirely. The device answer to the truth sentences
        // (decision A): "keine Amber Chips" - the log named the reason (answer empty raw=Der
        // Anstrich eines grünen Tors.: the model echoed the context instead of answering the comma
        // list), the ChatML frame proved structurally intact (the assets vocab.json carries the
        // specials with ids 0/1/2), and the 360M simply does not follow the list instruction at this
        // size - while its raw continuations (Der Anstrich eines grünen -> Tors.) were grammatically
        // perfect. The user's decision: raw continuation. The rebuild: the request without
        // knownContinuations, the raw-window prompt, the letter-run answerShapeReached, the
        // raw-continuation parser with first-words candidates and an early cap exit, the answer
        // without known bookkeeping, the dispatch without the injection constant. Code + tests
        // committed green in the preceding commits 42b35a99 (code) / d23392be (docs). One bump for
        // the device glance as its own commit, after the green full suite (debug variant, 2,501
        // tests, 0 failures) and a green :app:assembleRelease, per rules/version-bump.md. Patch step
        // within the 1.5.x scheme (1.5.15 -> 1.5.16); versionCode simply keeps counting up
        // (699 -> 700). The 699 round (ChatML + early stop) rides the 700 build unchanged (the
        // fc9c31cc slot-collision precedent), so the device cycle installs 700 FRESH and drives the
        // truth sentences again: "Der Anstrich eines grünen " shows the model's natural continuation
        // as amber chips beside the white own bigrams, and the ms=/raw= lines measure latency and
        // quality - the value question is decided on the device. No other change - the APK follows
        // this commit. Push rides the user's explicit instruction.
        // D-641: the device-round finding-11 bump (2026-12-11) - the session derives its own
        // architecture from the session metadata (layers from the past_key_values.N.key input family,
        // KV heads and head dim from the declared first-key shape with the 360M values as fallbacks),
        // making the model a FILE swap: SmolLM2-1.7B-Instruct q4f16 (~1.1 GB, verified on Hugging
        // Face) runs on the same tokenizer assets, prompts, parsers, gates, guard, merge and amber
        // marking, with the derived architecture traveling in the provider-build diagnostic line
        // (arch=layers=/kvHeads=/headDim=) for the device-side verification; the model screen gains
        // the second download button for the larger variant. Code + tests committed green in the
        // preceding commits 732c8c02 (code) / 466d184c (docs). One bump for the device glance as its
        // own commit, after the green full suite (debug variant, 2,504 tests, 0 failures, +3) and a
        // green :app:assembleRelease, per rules/version-bump.md. Patch step within the 1.5.x scheme
        // (1.5.16 -> 1.5.17); versionCode simply keeps counting up (700 -> 701). The 700 round (raw
        // continuation) rides the 701 build unchanged (the fc9c31cc slot-collision precedent), so
        // the device cycle installs 701 FRESH, downloads and imports the 1.7B (the 360M file stays
        // in the Downloads directory as the fallback), reads built=true
        // arch=layers=24 kvHeads=8 headDim=64, and judges quality against the ~1 s the 360M
        // measured. No other change - the APK follows this commit. Push rides the user's explicit
        // instruction.
        // Version bump 1.5.17 -> 1.5.18 (701 -> 702): the model-transfer M1 bump (the qwen3-model-
        // transfer plan, D-652: llama.cpp v1.1.1 vendored as source under app/src/main/cpp/llama.cpp/,
        // the own thin JNI layer app/src/main/cpp/adaptkey-llm.cpp - loadModel/close/syncContext/
        // predictNextWords/getVocabDebug with the LCP-based persistent cache and the §3.1 32-48-token
        // window cap - and the LlamaNwpEngine wrapper on its own daemon-thread executor; the native
        // build rides externalNativeBuild CMake 3.22.1 with ndkVersion pinned r28c, 16-KB-page flags,
        // abiFilters unchanged and the STL chip decided c++_static). The APK ships the dormant
        // libadaptkey_llm.so (arm64-v8a + armeabi-v7a, c++_static) - no keyboard behaviour wired yet
        // (M1's own scope); the device glance proper (model load + the load diagnostic line) lands
        // with M2's provider wiring. Code + tests committed green in the preceding commits (14 new
        // fake-native JVM pins; full suite green, 2518 tests, 0 failures; green :app:assembleRelease
        // with the native build for both ABIs). One bump for the device glance as its own commit, per
        // rules/version-bump.md. Patch step within the 1.5.x scheme (1.5.17 -> 1.5.18); versionCode
        // simply keeps counting up (701 -> 702). The APK follows this commit. Push rides the user's
        // explicit instruction.
        // Version bump 1.5.18 -> 1.5.19 (702 -> 703): the model-transfer M2 bump (the qwen3-model-
        // transfer plan, D-652: LlamaTier3Provider at the unchanged Tier3Provider seam - the next-word
        // and refine tasks run as raw continuations over the persistent KV cache, predictFamily stays
        // EMPTY per the plan's section-3.8 call, and the service wiring swaps OnnxTier3Provider out at
        // the same places: provider build, reconcile, destroy, both dispatches; orchestrator, merge,
        // amber, parsers, gates and diagnose lines untouched - the Befund-11-Grundsatz holds into the
        // new runtime). Code + tests committed green in the preceding commits (8 new provider pins over
        // a real engine on the scripted fake native; full suite green, 2526 tests, 0 failures). One
        // bump for the device glance as its own commit, per rules/version-bump.md. Patch step within
        // the 1.5.x scheme (1.5.18 -> 1.5.19); versionCode simply keeps counting up (702 -> 703). The
        // device cycle installs 703 FRESH, imports the Qwen3-0.6B-Base Q4_K_M GGUF (378 MB) into the
        // single slot, and reads the load line plus the ms=/raw= lines - the latency lever's proof
        // (the LCP append against the measured ~1 s ONNX prefill) and the value question. No other
        // change - the APK follows this commit. Push rides the user's explicit instruction.
        // Version bump 1.5.19 -> 1.5.20 (703 -> 704): the model-transfer M3 bump (the qwen3-model-
        // transfer plan, D-652: the debounced caret prime - the persistent KV cache tracks the real
        // editor text on caret moves without a commit of their own, riding the service's single
        // caret-move choke point on its own 180 ms window, with the request dispatch's own gate set
        // evaluated fresh at schedule AND run time, the crash guard's marker, and the sync targets
        // built with the same pure builders the dispatches use - parity by construction). Code +
        // tests committed green in the preceding commits (7 policy pins + 3 provider pins; full
        // suite green, 2536 tests, 0 failures). One bump for the device glance as its own commit,
        // per rules/version-bump.md. Patch step within the 1.5.x scheme (1.5.19 -> 1.5.20);
        // versionCode simply keeps counting up (703 -> 704). The device cycle verifies the LCP
        // truncation on a caret jump into old text (the next word-end bar must never resurrect a
        // continuation from before the jump) and the warm append cost on the settled position. No
        // other change - the APK follows this commit. Push rides the user's explicit instruction.
        // Version bump 1.5.20 -> 1.5.21 (704 -> 705): the model-transfer M4 bump (the qwen3-model-
        // transfer plan, D-652: the model screen goes Qwen3 - the pinned mradermacher Q4_K_M GGUF URL
        // with the SINGLE download button (the second button gone, the 1.7B tier a deliberate
        // post-release evaluation), the GGUF-magic + size-floor import validation BEFORE the long copy
        // (the loose 104,857,600-byte floor rejects garbage only), the automatic legacy-ONNX cleanup
        // with the freed-bytes toast and log line (the old ~273 MB / ~1.1 GB files never linger), the
        // migration hint for existing installs, the file layer renamed to model.gguf with the old graph
        // strictly removable leftovers, and the 32-locale text-honesty round (~378 MB everywhere, the
        // family paragraph honestly the list heuristic's per the placement decision, the RAM honesty
        // sentence; three new strings, one deleted; CREDITS.md's runtime-and-model section and the
        // Release-Channels addendum). Code + tests committed green in the preceding commits (7 new
        // pins; full suite green, 2543 tests, 0 failures). One bump for the device glance as its own
        // commit, per rules/version-bump.md. Patch step within the 1.5.x scheme (1.5.20 -> 1.5.21);
        // versionCode simply keeps counting up (704 -> 705). The device cycle installs 705, reads the
        // migration hint on the model screen, imports the 378 MB GGUF, watches the old file leave with
        // the freed-bytes toast, and lands the llama provider on the next keyboard show - the Qwen3
        // quality judged against the ~1 s ONNX era (the ms=/raw= lines). No other change - the APK
        // follows this commit. Push rides the user's explicit instruction.
        // Version bump 1.5.21 -> 1.5.22 (705 -> 706): the model-transfer M5 bump (the qwen3-model-
        // transfer plan, D-652: the SmolLM2/ONNX stack flies completely on the user's immediate call -
        // the 8 ONNX classes and their tests, the bundled tokenizer assets, the test-only golden
        // resources and the ORT dependency itself are gone; the format-agnostic infrastructure
        // (Installer/Storage/RuntimeState) stays; the startup reconcile sweeps the legacy slot per
        // MAGIC - model.gguf and any GGUF-magic file stay, everything else dies with the freed bytes
        // in the diagnostic line and a cleared runtime state, so the ~280 MiB / ~1.1 GiB legacy files
        // never linger even for installs that never re-import; both R8 keep rules died with their
        // subjects). Code + tests committed green in the preceding commits (full suite green,
        // 2507 tests, 0 failures - the ONNX-era pins are gone with their classes). One bump for the
        // device glance as its own commit, per rules/version-bump.md. Patch step within the 1.5.x
        // scheme (1.5.21 -> 1.5.22); versionCode simply keeps counting up (705 -> 706). The APK is the
        // first build with NO ONNX trace: smaller by the ORT native libs, and the first Qwen3
        // F-Droid release ships clean. No other change - the APK follows this commit. Push rides the
        // user's explicit instruction.
        // Version bump 1.5.22 -> 1.5.23 (706 -> 707): the Qwen3 device-round-1 hotfix (D-652: the
        // runtime works - the log's answers prove it - but they landed 7-19 s after the word end,
        // never visible; three causes fixed: the JNI rollout budget returns to the D-641 finding-9
        // number 12 (the 10-word early stop bound far too late at 64), the M3 prime stops syncing the
        // composing-active refine shape that the word-end request discarded wholesale (LCP=0 => a
        // guaranteed full re-prefill at every word end - only the word-end shape primes now, so the
        // request hits the cache), and the pinned flash_attn=ENABLED becomes AUTO (the CPU backend
        // decides - forced FA can be the slower CPU path). Code + tests committed green in the
        // preceding commits (native build rebuilt with the C++ changes; full suite green, 2507 tests,
        // 0 failures). One bump for the device glance as its own commit, per rules/version-bump.md.
        // Patch step within the 1.5.x scheme (1.5.22 -> 1.5.23); versionCode simply keeps counting up
        // (706 -> 707). The device cycle re-reads the ms=/raw= lines: the latency must drop into the
        // visibility range, and the answer quality gets its fair judgment only on the fast loop. No
        // other change - the APK follows this commit. Push rides the user's explicit instruction.
        // Version bump 1.5.23 -> 1.5.24 (707 -> 708): the Qwen3 device-round-2 hotfix (the qwen3-model-
        // transfer plan, D-652: the user's Gemini hint settled the quality mystery - the GPT-2-style BPE
        // tokenizers carry their word-boundary distribution on the Ġ pieces; a context fed WITH its
        // trailing space consumes the boundary and collapses the continuation into web text ("10x10
        // Zoll Quadrats..." was the phone's exact output, desktop-reproduced via llama-server
        // /completion), while the SAME file without the trailing space continues "eines grünen" with
        // casus-perfect Genitiv German (" Reißverschlusses ist ein Zeichen für eine gute Qualität");
        // the provider trims the trailing space off the aligned window before the sync, the M3 prime
        // syncs the same trimmed shape, no JNI change). Code + tests committed green in the preceding
        // commits (the trimmed-sync pins; full suite green, 2508 tests, 0 failures). One bump for the
        // device glance as its own commit, per rules/version-bump.md. Patch step within the 1.5.x
        // scheme (1.5.23 -> 1.5.24); versionCode simply keeps counting up (707 -> 708). The device
        // cycle reads the casus continuations - the quality proof the D-641 round dreamed of. No
        // other change - the APK follows this commit. Push rides the user's explicit instruction.
        // Version bump 1.5.24 -> 1.5.25 (708 -> 709): the Qwen3 device-round-3 follow-up (the
        // qwen3-model-transfer plan, D-652: device finding 3 diagnosed - the echo is the model
        // REPEATING itself, not a pipeline double-feed: the raw= lines show self-repetition
        // inside single continuations ("Wir treffen uns am Wir treffen uns am Wir"), the echo
        // only on repetitive contexts while the same pipeline produced casus-perfect
        // continuations elsewhere, and the prime/dispatch sync parity plus the LCP no-op rule
        // the double-feed out). Two levers built: the parser's ECHO FILTER (a word of the
        // model's own sentence-aligned prompt window is the echo, never a prediction - the
        // answer carries the echoDropped count) and the JNI CONFIDENCE GATE (the top-1 softmax
        // probability at word-start decisions; a flat distribution stops the rollout - the seed
        // gate means no chips and no spent decodes, a mid-rollout gate is the early abort; the
        // seed reading travels as modelConfidence into the conf= diagnostic field). Code +
        // tests committed green in the preceding commits (the echo-filter pins, the
        // confidence-ride pins; full suite green, 0 failures; native build rebuilt with the
        // C++ gate). One bump for the device glance as its own commit, per
        // rules/version-bump.md. Patch step within the 1.5.x scheme (1.5.24 -> 1.5.25);
        // versionCode simply keeps counting up (708 -> 709). The device cycle reads the
        // conf=/echoDropped=/seedTop1= lines: the echo must be gone and the floor may need
        // tuning against the logged seedTop1 values. No other change - the APK follows this
        // commit. Push rides the user's explicit instruction.
        // Version bump 1.5.25 -> 1.5.26 (709 -> 710): the Qwen3 device-round-3 result (the
        // qwen3-model-transfer plan, D-652: the levers work MECHANICALLY - the echo filter
        // caught the echo on the device (echoDropped=3 at conf=0.33, zero echo chips in the
        // bar) and the gate stopped flat seeds with zero rollout decodes (conf=0.03-0.10) -
        // but the floor 0.10 ate the good class: the desktop-verified casus context ("Der
        // Anstrich eines grünen" -> " Reißverschlusses...") reads seedTop1=0.05 on the device,
        // so probability does NOT separate good-flat from arbitrary-flat, and the round ended
        // with zero amber chips (the user's Deja-vu: the first round after a bigger LLM update
        // is always one without amber chips). Two data-based fixes: the floor returns below
        // the measured good head (0.10 -> 0.03; the echo at 0.33+ belongs to the filter, the
        // confident whitespace run at 0.65 - raw empty with 12 drained tokens - belongs to the
        // new no-word stall abort: no word-start within 4 tokens = stop instead of draining
        // the budget). Code committed green in the preceding commits (the C++ constants only
        // - no Kotlin change, the pins ride unchanged); native build rebuilt with the C++
        // changes; full suite green. One bump for the device glance as its own commit, per
        // rules/version-bump.md. Patch step within the 1.5.x scheme (1.5.25 -> 1.5.26);
        // versionCode simply keeps counting up (709 -> 710). The device cycle reads the
        // conf=/echoDropped=/seedTop1=/stall= lines again: the flat-good heads must return as
        // amber chips, the filter keeps the echo out. No other change - the APK follows this
        // commit. Push rides the user's explicit instruction.
        // Version bump 1.5.26 -> 1.5.27 (710 -> 711): the Qwen3 device-round-4 follow-up (the
        // qwen3-model-transfer plan, D-652: the 710 round returned the flat-good heads - the
        // casus-perfect "Kreises" after "eines grünen" with amberInBar=3 - and the stall abort
        // cut the markdown run to 4 tokens, but the model's remaining degeneration class
        // repeated its OWN word-run (" Wir haben uns für Wir haben uns für Wir" - only
        // partially context words, so the echo filter let "haben"/"für" through as casus-wrong
        // chips) and the user's Drucker example pinned both halves: the next-word answer after
        // "Das Kabel des" echoed the note (" Das ist das Werk des Das ist das Werk des") and
        // the refine missed the "Druc" -> "Druckers" completion on the glued window. Desktop
        // verification BEFORE any code (llama-server /completion, the phone's exact Q4_K_M
        // file, greedy): single-line contexts continue grammatically casus-correct ("Das Kabel
        // des" -> a genitive; "Das ist das Werk des" -> " 19. Jahrhunderts"), the multi-line
        // note glue reproduces the device echo EXACTLY, and the flatten-to-spaces variant is
        // REFUTED (the glued run-on degenerates into a word loop " Kabelkabelkabel..."). Two
        // levers: (1) the trigram LOOP FILTER in the parser - a trigram occurring twice in the
        // raw continuation kills the whole answer (loopDetected rides the answer, loop= rides
        // the diagnostic line); a bigram was measured too sharp (the good "nicht nur für die
        // Schüler, sondern auch für die Lehr" repeats "für die"); (2) the DOCUMENT-SHAPE GUARD
        // (Tier3ContextShape, shared by the next-word prompt, the refine prompt and by
        // construction the prime): a window with >= 2 line breaks collapses to its CURRENT LINE
        // - the single-line shape the model answers with casus-correct grammar; one break (the
        // prose wrap, which the next-word alignment already treats as a boundary) stays
        // untouched; blank collapsed windows yield the empty answer WITHOUT a sync (the warm
        // cache survives the fresh-line moment). Code + tests committed green in the preceding
        // commits (2531 tests, 0 failures); native build unchanged (no C++ change). One bump
        // for the device glance as its own commit, per rules/version-bump.md. Patch step within
        // the 1.5.x scheme (1.5.26 -> 1.5.27); versionCode simply keeps counting up
        // (710 -> 711). The device cycle reads conf=/echoDropped=/loop=/raw= again: the
        // "Drucker"/"Druckers"-class chips must appear on the note's current line, loops die as
        // loop=1. No other change - the APK follows this commit. Push rides the user's explicit
        // instruction.
        // Version bump 1.5.27 -> 1.5.28 (711 -> 712): the Qwen3 device-round-5 verdict (the
        // qwen3-model-transfer plan, D-652: the document guard WORKS - the fed contexts are the
        // current lines and the model does the casus job - but every head the guard unlocked
        // sat at conf~0.03 and the gate killed them: "Das Kabel des" -> seed-gate death (the
        // desktop-verified " 1. Kriegsmonarchen..." genitive), "Das ist das Werk des" ->
        // mid-rollout gate death after " 19." (the desktop's " 19. Jahrhunderts"), and the
        // date continuation " 15.03.2019..." died twice (the gate + the parser's letters-only
        // word rule cannot chip digits). The gate's cross-round record: zero measurable bad
        // chips saved (echoes die by the loop/echo filters, whitespace/markdown runs by the
        // stall abort), three good heads killed this round alone - the floor was moved twice
        // (0.10 -> 0.03) and the good heads sat just under it every time. VERDICT: the gate
        // flies completely - probability has no separative power here; the degeneration classes
        // stay owned by the stall abort, the loop filter and the echo filter. The seed's top-1
        // reading STAYS as the conf=/seedTop1= diagnostic (the model-decision comparison's
        // instrument). Two companions: the native word counter now counts DIGITS as words (a
        // date continuation " 15.03.2019 um 18:00 Uhr..." survives the no-word stall and the
        // parser chips its letter words - "um/Uhr/in/der/Kantine"; the chip rule itself stays
        // letters-only), and the REFINE finally logs its answers ("tier3Refine: answer
        // words=[...]" - the answers were invisible before, so the user's "Druc" ->
        // "Druckers" expectation was unverifiable from a paste). Code committed green in the
        // preceding commits; the native build rebuilt with the C++ changes; full suite green.
        // One bump for the device glance as its own commit, per rules/version-bump.md. Patch
        // step within the 1.5.x scheme (1.5.27 -> 1.5.28); versionCode simply keeps counting
        // up (711 -> 712). The device cycle reads conf=/echoDropped=/loop=/raw= and the new
        // tier3Refine line: the chips must now surface on the note's current lines - their
        // semantic quality is the model-decision round's input (Qwen3 held vs EuroLLM-1.7B).
        // No other change - the APK follows this commit. Push rides the user's explicit
        // instruction.
        // Version bump 1.5.28 -> 1.5.29 (712 -> 713): the Qwen3 device-round-6 redesign - the
        // user's verdict "wir treten auf der Stelle" (still often no amber chips, the chips of
        // a whole sentence scattered into the bar, ~1 s latency) pinned the DESIGN flaw beneath
        // five filter rounds: the next-word parser took the first K words of ONE greedy
        // continuation - those are the sentence's SEQUENTIAL words, not independent predictions
        // (the measured chips "Jahrhunderts, der, sich, mit" after "Das ist das Werk des"), and
        // the continuation length made every answer a ~750 ms one (7-8 fresh decodes x ~100 ms;
        // the two-digit promise holds for the cache append - the prime makes the dispatch sync
        // a no-op - the rollout decodes are the latency). THE ALTERNATIVES ROLLOUT: the seed
        // distribution's best letter-initial start tokens are the next-word candidates, each
        // completed to its word end. Decode-frugal by the word-extension index (built once at
        // load: every vocab piece body sorted; a body the tokenizer cannot extend mid-word is
        // a COMPLETE word and chips with ZERO further decodes - "Landes", "Jahrhunderts"),
        // extendable ones cost one start decode plus bounded completions, and a word that does
        // not END within the cap is DISCARDED (the "Ges" fragment class dies). The typical
        // answer is 1-3 decodes (~200-400 ms), the words are INDEPENDENT (the echo cannot
        // manifest as a repeated line), and the sentence-scatter dies at the source. The
        // refine (topK=1) rides the same mechanism (the best start token = the completion).
        // Beside it: the refine diagnostic now carries the LLM's OWN words (outcome.tier3) -
        // the round-5 line printed the merge, which made the LLM's contribution invisible
        // (the pasted "answer words=[den,denn,denen,...]" were pure tier-1). Code committed
        // green in the preceding commits; the native build rebuilt with the C++ redesign;
        // full suite green (2531 tests, 0 failures). One bump for the device glance as its
        // own commit, per rules/version-bump.md. Patch step within the 1.5.x scheme
        // (1.5.28 -> 1.5.29); versionCode simply keeps counting up (712 -> 713). The device
        // cycle reads the conf=/raw= lines (the raw is now the space-joined alternatives),
        // the tier3Refine llm=[...] field, and the ms= values: the semantics AND the latency
        // must both land. No other change - the APK follows this commit. Push rides the
        // user's explicit instruction.
        // Version bump 1.5.29 -> 1.5.30 (713 -> 714): the Qwen3 device-round-7 call (the user's
        // verdict: the alternatives chips are MUCH better and slightly faster - and the new
        // weakness is the refine merge: the LLM completions after "Das Kabel des" were
        // casus-marked ("türkischen", "dritten", "kaufmännischen" - declined forms, the model's
        // casus knowledge working) while the dictionary chips were base forms (Tod/Teil/Tag -
        // wrong in the genitive slot), and the merge ranked the casus form behind them. THE
        // CASUS DISPLACEMENT (the user's call): the refinement merge weights the completion
        // above the dictionary's normalised maximum (tier3Weight 1.25) - the completion is
        // CONTEXT-CONDITIONED (the model saw the sentence), the dictionary completions are
        // context-free base forms; the C-06 gate makes the displacement safe (the model only
        // speaks when the dictionary was unsure). Dictionary quality decides only whether the
        // completion AGREES with a dict entry (merged, non-amber) or stands alone (amber) - the
        // displacement holds in both cases, language-independent (the user's caveat: a
        // sparsely-catalogued language gains the most). Beside it, the latency knob the user
        // doubted ("fast enough for a fast typist? I doubt it"): NEXT_WORD.numCandidates 10 -> 4
        // - the alternatives count IS the rollout's variable decode count (one start decode per
        // alternative; 10 candidates measured 643-883 ms), 4 lands the chips in the ~400-550 ms
        // band (the two-digit floor stays the seed decode; the tier-1 window fills the rest of
        // the bar). Code + tests committed green in the preceding commits (2531 tests, 0
        // failures - the pins carry the casus-displacement and the candidate-count trade); the
        // native build unchanged (no C++ change). One bump for the device glance as its own
        // commit, per rules/version-bump.md. Patch step within the 1.5.x scheme (1.5.29 ->
        // 1.5.30); versionCode simply keeps counting up (713 -> 714). The device cycle reads
        // the tier3Refine llm=[...]/merged=[...] lines (the casus chip must lead) and the ms=
        // values. No other change - the APK follows this commit. Push rides the user's explicit
        // instruction.
        // Version bump 1.5.30 -> 1.5.31 (714 -> 715): the Qwen3 device-round-8 fix - the
        // GARBAGE ECHO (the user's log: composing fragments like "dmm", "di'''", "ft'l'",
        // "amgrf" produced completions "dmmk", "di'''nae", "ft'l'ft", "amgroessen" - the model
        // continues ANY fragment with a plausible letter, the completion parser blindly
        // prepends the input, and the refinement weight promoted the echo to the bar's FIRST
        // slot (the measured merged=[dmmk] bar - one garbage chip filling the whole bar).
        // THE COMPLETION GATE: the orchestrator takes a completionKnown predicate (the service
        // wires the dictionary store: isKnownWord + the lowercase fallback for the model's
        // uncapitalised forms) and drops every completion the dictionary does not own before
        // the merge - an unknown completion is the model amplifying noise, not completing a
        // word. The known casus-aware completions (tuerkischen/dritten/steckt/sinnlos) survive
        // and lead; the garbage dies (the dmm case shows the tier-1 list anyway, which was
        // empty for the fragment). Language-independent: the gate asks the dictionary, not a
        // casus table. Code + tests committed green in the preceding commits (2535 tests, 0
        // failures - the gate pins: the unknown completion dropped before it can lead, the
        // known one passes and leads); the native build unchanged (no C++ change). One bump
        // for the device glance as its own commit, per rules/version-bump.md. Patch step
        // within the 1.5.x scheme (1.5.30 -> 1.5.31); versionCode simply keeps counting up
        // (714 -> 715). The device cycle reads the tier3Refine llm=[...] lines: the garbage
        // echoes must be gone, the dict-known casus forms must lead. No other change - the
        // APK follows this commit. Push rides the user's explicit instruction.
        //
        // D-654 M2 (the llm-casus-engine plan, History §680): the word-end drop + the
        // sentence-start output suppression. The free next-word LLM chips are DROPPED
        // completely (the user's verdict on five device rounds of data) - the word-end
        // moment is pure tier-1 (the learned bigrams/trigrams + dictionary stand instantly,
        // zero LLM decodes, nothing async fires), and the inert machinery was removed per
        // the code's actual shape (the dispatch/apply pair, the next-word parser + the
        // echo/loop filters + their tests, the provider seam's predictNextWord task,
        // Tier3Decoding.NEXT_WORD, the request sequence, the D-641 amber next-word tip -
        // the word-end bar carrying zero LLM words is now STRUCTURAL). The sentence-start
        // OUTPUT suppression: nextWordSuggestions' atSentenceStart flag answers an empty
        // list before any store query, derived from the same SentenceBoundary derivation
        // the D-651 cut asks - the D-651 legacy cross-sentence rows never surface at a
        // sentence start. Code + tests committed green in the preceding commits (2499
        // tests, 0 failures - the count drops with the removed dead pins); no C++ change.
        // One bump for the device glance as its own commit, per rules/version-bump.md.
        // Patch step within the 1.5.x scheme (1.5.31 -> 1.5.32); versionCode simply keeps
        // counting up (715 -> 716). The device cycle reads the tier3NextWord dropped= line
        // at every word end (no request lines, no ms=/raw=), the
        // sentenceStartSuppressed line where a non-null previous word meets a boundary,
        // the word-end bar pure tier-1 (instant) and the sentence start carrying zero
        // bigram rows. No other change - the APK follows this commit. Push rides the
        // user's explicit instruction.
        //
        // D-654 M3+M4 (the llm-casus-engine plan, History §681): the CASUS INFLECTION ENGINE +
        // the AMBER DIFF. The delivered tier-1 candidates walk the model one at a time (the
        // closed world), each spliced into the current line, and a corrected form replaces the
        // standing chip progressively - one correction per round trip, the ranking order
        // (the candidate cap 4 as the open-call-2 resolution), each with its own latency
        // (~200-300 ms on the phone); the base chips stand regardless. The pure policy
        // Tier3Inflection carries the M1 table's numbers (the head rule, the 3-letter head
        // cap - 10/10 measured compounds die, 8/8 real corrections keep); the corrected word
        // deliberately passes no dictionary gate (the open call resolved: the dictionary's
        // base form being wrong in the slot is the mechanic's whole point). The seam is the
        // EXISTING refine path (no new provider method); the loop rides the next-word
        // executor behind the latest-word-end-wins sequence, the stale death and the
        // fresh-line no-sync included; the gates: C-06 active, the d641 setting, no
        // battery-saver, never a password field, no sentence start. The corrected chip
        // renders exactly the DIFFERENCE PORTION amber (the D-648 semantics extended from
        // "LLM-only word" to "LLM-changed portion"): the render-only llmDiffStart on the
        // display item, the pure diffStart over the corrections map, the dict-sourced prefix
        // in the ordinary kind palette, the corrected tail in the D-648 amber. Code + tests
        // committed green in the preceding commits (2519 tests, 0 failures); no C++ change.
        // One bump for the device glance as its own commit, per rules/version-bump.md.
        // Patch step within the 1.5.x scheme (1.5.32 -> 1.5.33); versionCode simply keeps
        // counting up (716 -> 717). The device cycle reads the tier3Inflection lines
        // (request/inflect/noop/cap/skip): the corrections must land progressively behind
        // the standing base chips, the amber must show exactly the corrected tail, the
        // sentence start must never inflect, and the battery-saver pause must gate the
        // loop. No other change - the APK follows this commit. Push rides the user's
        // explicit instruction.
        //
        // D-654 M5 (the llm-casus-engine plan, built on the user's call): the completion gate's
        // PREFIX clause - a completion survives when the completed word is dict-known OR the
        // typed fragment is itself a dictionary prefix (unigramsByPrefix(lowercase, 1)
        // non-empty); "Künstl" -> "Künstlerin" re-opens, the pure-noise fragments stay dead.
        // The orchestrator's fragmentIsDictPrefix predicate (default false keeps the
        // known-only gate), the service wires the store beside the completionKnown predicate;
        // the clause is input-dependent, one store query per request. Code + tests committed
        // green in the preceding commits (2522 tests, 0 failures). One bump for the device
        // glance as its own commit, per rules/version-bump.md. Patch step within the 1.5.x
        // scheme (1.5.33 -> 1.5.34); versionCode simply keeps counting up (717 -> 718).
        // No other change - the APK follows this commit. Push rides the user's explicit
        // instruction.
        //
        // D-654 device round 2 (the llm-casus-engine plan, History §682; the user's log on
        // 1.5.33/717): the inflection's GARBAGE HEADS and the MIGRATING-JUNK bug were both
        // pipeline bugs. (1) The migrating junk: each apply rebuilt the bar from the pristine
        // captured continuations and wiped its predecessors (the log: inflect=[Ende->Endedes]
        // lands at rank 1, the NEXT apply renders [Ende, Main, bestenin, ...] - "Endedes"
        // reverted, then "besten" the same way); the fix accumulates the walk's state (the
        // promoted set, the fired corrections, the dropped base words) and every apply posts an
        // immutable snapshot rendering the FULL accumulated state. (2) The garbage heads: the
        // native rollout stripped the leading space of each alternative's start piece (the dead
        // next-word parser's bare-word contract) - at a word boundary the model's new sentence
        // word arrives G-prefixed (" des"), stripped the completion parser glued it as a head
        // ("Wir treffen uns am Ende" -> "Endedes", "bestenin", "Anfangder", "Jahresund",
        // "Landesist"); the M1 desktop measurement never saw the class because llama-server
        // keeps the space (24/24 clean no-ops) - the phone diverged exactly there; the engine
        // now keeps the leading space in the returned word (the word-extension index still
        // reads the stripped body) - the head rule sees the true continuation shape: leading
        // space = the no-op, bare letter head = the correction. THE NATIVE BUILD REBUILDS. With
        // the fixes the user's proposals land: THE DICT GATE (the corrected word must be
        // dict-known - the model supplies the form, the dictionary decides what is a word; the
        // M1 no-gate resolution reversed on the device evidence) and THE CASUS DISPLACEMENT
        // (the user's verbatim call: "sortiere die laut LLM kasus-korrekten Formen nach vorne,
        // egal ob LLM-vervollständigt oder bereits tier1-beigesteuert" - the walk covers the
        // DISPLAYED candidate set, both verdict classes promote their form, the displacement
        // score windowMax*1.25 descending per walk order floats them ahead of the unconfirmed,
        // the fired base words leave, the promoted forms dedupe case-insensitively, the amber
        // rides the fires only and a corrected form the window already carried stays
        // uncoloured). Code + tests committed green in the preceding commits (2522 tests, 0
        // failures). One bump for the device glance as its own commit, per
        // rules/version-bump.md. Patch step within the 1.5.x scheme (1.5.34 -> 1.5.35);
        // versionCode simply keeps counting up (718 -> 719). The device cycle reads the
        // tier3Inflection lines: the garbage heads must be GONE (the no-ops now read where the
        // junk glued), the promoted forms must lead the bar in walk order, the corrections must
        // persist (no more reverting), and the displacement must float the casus-correct forms
        // ahead of the unconfirmed. No other change - the APK follows this commit. Push rides
        // the user's explicit instruction.
        //
        // D-654 device round 3 (the llm-casus-engine plan, History §683; the user's second log
        // on 1.5.35/719 + "Das überzeugt mich noch nicht"): the round-2 displacement shape was
        // refuted in all three observed cases - the word end reverts to FIRES-ONLY promotion
        // through the merge (the no-op head carries NO casus verdict - the model accepts wrong
        // forms too, the M1 miss class; the round-2 shape's only visible effect was harmful:
        // "Landes", rank 1, a perfectly correct genitive, sank to the last rank because the
        // model answered with a compound - a cap death is not a casus objection; the unconfirmed
        // chips now KEEP their delivered ranks), and the COMPOSE-MODE CASUS WALK lands (the plan
        // §3.2 pulled in, the open call 3 - the user's "des Teu" report: the casus-correct
        // completion "Teufels" sat at rank 5 of the frequency-ordered dict completions because
        // the inflection only ran at the word end): the 300 ms mid-word pause walks the displayed
        // completions, each spliced into the current line in place of the composing fragment,
        // through the existing refine seam; the promotion signal is the fire only; the apply
        // rides the refine's own beat (applyTier3Outcome) with the refine's own tier-3
        // contribution re-riding the merge beside the walk's promoted forms; the C-06 activation
        // is the refine's own gate; a keystroke during the walk kills it for free. Code + tests
        // committed green in the preceding commits (2522 tests, 0 failures). One bump for the
        // device glance as its own commit, per rules/version-bump.md. Patch step within the 1.5.x
        // scheme (1.5.35 -> 1.5.36); versionCode simply keeps counting up (719 -> 720). The
        // device cycle reads tier3Inflection (the word end: fires promote, no-ops/caps change
        // nothing, "Landes"-class chips keep their rank) and the new tier3ComposeWalk lines (the
        // pause walk: the fired corrections must lead the typing bar - the "des Teu" case must
        // show Teufels first). No other change - the APK follows this commit. Push rides the
        // user's explicit instruction.
        //
        // D-654 device round 3's rescue anchor (the llm-casus-engine plan, History §684; the
        // user's call): THE PROMOTION FREQUENCY FLOOR - the nach-vorne-Sortierung only fires for
        // dictionary-relevant forms, calibrated on the real German dict's own data (measured
        // 2026-12-14): the failure class the floor must block (Torsos 12, Kabels 22, Torso 33)
        // sits below the floor; the legitimate casus corrections (Professors 51, Teufels 78,
        // Gartens 106, Mondes 298, Kindes 351, Tages 516, Wortes 619, Landes 5729) sit above it -
        // THE FLOOR IS 50 (Tier3Inflection.PROMOTION_FREQUENCY_FLOOR), read on the PROMOTED
        // surface's own frequency with the gate's own lowercase fallback. Both walks' promotion
        // branches (the word end and the compose pause) require correctedKnown AND
        // casusFormFrequency >= the floor; a dictionary-known form below the floor is the new
        // FLOOR verdict - the chip stays as delivered, the diag line
        // floor=[original->corrected freq=N] shows what was blocked, and the device round tunes
        // the value against the logged frequencies. Code + tests committed green in the preceding
        // commits (2523 tests, 0 failures). One bump for the device glance as its own commit, per
        // rules/version-bump.md. Patch step within the 1.5.x scheme (1.5.36 -> 1.5.37);
        // versionCode simply keeps counting up (720 -> 721). The device cycle reads the floor=[]
        // lines: the Torsos-class blocks must show with their frequencies (the tuning instrument),
        // and the Teufels/Professors-class promotions must still lead. No other change - the APK
        // follows this commit. Push rides the user's explicit instruction.
        //
        // D-654 device round 4 (the llm-casus-engine plan, History §685; the user's refinement
        // of the frequency floor): the promotion frequency resolves through the LEMMA LINKS
        // (their first production use - the D-412 build-time bundled links plus the D-404
        // learned links; the family generation's parking left them idle): the LLM finds the
        // flexion form, the lemma link finds the base form, and the BASE form carries the robust
        // frequency (declined forms are systematically rarer than their base - the surface floor
        // blocked legitimate corrections like "Kabels" 22 whose lemma "Kabel" sits at 270); no
        // link -> the flexion form's own frequency (the conservative path). The same 50 floor on
        // both paths; the FLOOR diag line carries the PATH (lemma=X freq=N vs no-lemma freq=N)
        // as the device round's per-path tuning instrument. THE CALIBRATION (the real German
        // dict's own data, the lemma path): the failure class below the floor (Torsos->Torso 33,
        // Kuckuck 19), the legitimate casus corrections above it (Kabels->Kabel 270,
        // Teufels->Teufel 344, Professors->Professor 873, Mondes->Mond 961, Kindes->Kind 1540,
        // Tages->Tag 4879, Wortes->Wort 4084, Landes->Land 9335) - the gap under the lemma
        // scheme is WIDE (33 -> 270) where the surface floor's was razor-thin (33 -> 51). Code +
        // tests committed green in the preceding commits (2523 tests, 0 failures). One bump for
        // the device glance as its own commit, per rules/version-bump.md. Patch step within the
        // 1.5.x scheme (1.5.37 -> 1.5.38); versionCode simply keeps counting up (721 -> 722).
        // The device cycle reads the floor=[... lemma=... / no-lemma ...] lines: the Torsos-class
        // blocks must show on the lemma path with the base frequency, the Kabels-class promotions
        // must lead again, and the Kuckuck-class stays out. No other change - the APK follows
        // this commit. Push rides the user's explicit instruction.
        //
        // D-654 device round 4 (the llm-casus-engine plan, History §686; the user's third log on
        // 1.5.38/722 + "Von den nach vorne sortierten Flexionsformen merke ich leider mal wieder
        // gar nichts. Aber immerhin sind die Wandersuffixes weg"): the log showed the mechanic
        // WORKING once (typing "kr" + a pause: inflect=[Krieg->Kriegs] promoted and the bar
        // rendered [Kriegs, kraeft, ...] - the promoted form LED) and then two gaps hiding it:
        // (1) the promotion was EPHEMERAL - the next keystroke's refresh rebuilt the bar and the
        // promoted form vanished ~1 s after it landed; (2) the C-06 confidence gate suppressed
        // the walk 17 TIMES at every other pause including the casus-critical "des" moments
        // (tier-1 is CONFIDENT on the completions but the casus of the next word is exactly what
        // tier-1 cannot answer - the plan's open call 1 prediction, now device-validated). THE
        // FIXES: the compose walk drops the C-06 confidence gate (it fires whenever the sentence
        // determines a casus; the C-06 DISABLED master switch, the setting, the battery-saver
        // pause, the password field and the crash guard bound it), and the compose promotion
        // PERSISTS (the walk's accumulated promoted forms cached with the walked fragment, every
        // composing refresh re-riding them while they prefix-match the growing token in BOTH
        // directions - "Teu"->"Teuf" keeps "Teufels" alive, "kre" drops "Kriegs" correctly -
        // riding the refresh's own candidate list with the casus displacement scores so the bar
        // AND the refine's merge carry them; the cache clears at the word-end beat and dies on
        // any broken prefix). Code + tests committed green in the preceding commits (2523 tests,
        // 0 failures). One bump for the device glance as its own commit, per
        // rules/version-bump.md. Patch step within the 1.5.x scheme (1.5.38 -> 1.5.39);
        // versionCode simply keeps counting up (722 -> 723). The device cycle reads
        // tier3ComposeWalk: the walk must fire at the "des"-class pauses now (no more skip
        // c06-confidence), the fired corrections must lead the typing bar AND STAY LEADING while
        // the user keeps typing the same word (the persistence), and the promotion must die
        // cleanly when the prefix breaks or the word commits. No other change - the APK follows
        // this commit. Push rides the user's explicit instruction.
        //
        // D-654 device round 5 (the llm-casus-engine plan, History §687; the user's fourth log
        // on 1.5.39/723 + "Sieht für mich ehrlich gesagt unverändert aus. Bei keinem Test wird
        // eine Genitivform vor die Grundform geschoben") - the structural diagnosis and three
        // corrections: (1) THE M5 PREFIX CLAUSE REVERTED - with the clause active for every
        // prefix fragment, the model's amplifications survived the completion gate and rode the
        // tier3Weight to the FRONT of the typing bar (tier3Refine llm=[buchbaus] LEADING at
        // "bu", llm=[Dzplatz] LEADING at "Di", llm=[bundeskannischen] LEADING, llm=[kariösen],
        // llm=[kauflosen]) - the round-8 garbage echo class back at the top; the gate back to
        // known-only (the OOV question stays parked with data - the device data now CONFIRMS the
        // plan's original parking: the OOV completion class IS the noise class). (2) THE
        // COMPOSE WALK REMOVED - the fire signal is the wrong instrument: EVERY logged fire was
        // a WRONG correction (teure->teurem, the DATIVE after "des"; Wien->Wiener, irrelevant at
        // rank 2; Krieg->Kriegs after "am"), while the model NOOPPED the correct forms (Teufels,
        // Krieges, Kreises) - the fire cannot rank the already-correct forms; the compose-mode
        // casus sorting returns to the REFINE's own displacement (the round-7 mechanism, the
        // only signal that ever worked: the model's argmax completion of the fragment IN
        // CONTEXT - Tages/dritten/Dienstag all LED). (3) THE REFINE GAINS ITS RAW DIAGNOSTIC
        // (Tier3Result.raw + the tier3Refine line raw=[...]): the llm=[] answers were
        // undiagnosable without it - the refine's completion reliability is THE open question
        // for the compose-mode casus sorting. The word-end walk stays (verified again: noops/
        // caps change nothing, "Landes" kept its rank, the floor wired). Code + tests committed
        // green in the preceding commits (2521 tests, 0 failures). One bump for the device
        // glance as its own commit, per rules/version-bump.md. Patch step within the 1.5.x
        // scheme (1.5.39 -> 1.5.40); versionCode simply keeps counting up (723 -> 724). The
        // device cycle reads tier3Refine WITH raw=[...]: the buchbaus/Dzplatz-class garbage must
        // be GONE from the leading slots (the gate back to known-only), the Tages/dritten-class
        // casus completions must still lead when they land, and the raw= shows WHY the
        // "teu"-class fragments come back empty (the next round's instrument). No other change -
        // the APK follows this commit. Push rides the user's explicit instruction.
        //
        // D-654 device round 6 (the llm-casus-engine plan, History §688; the user's fifth log on
        // 1.5.40/724 + "liefer mal Ergebnisse für dein Geld") - the log finally carried the PROOF:
        // the refine's casus completion WORKS and LEADS (at "Kanz": tier3Refine llm=[Kanzlers]
        // raw=[lers] - the model completed the fragment IN CONTEXT with the genitive - and the bar
        // rendered [Kanzlers, Kanzel, Kanzler, ...]) - and the DEFERRED refine pass (its own
        // richer candidate set, with the frequent "Kant") reshuffled the bar and the promoted
        // form SANK (final=[Kant, Kanzlers, ...]): two refresh passes and two refine applies per
        // keystroke; the second pass's candidate rebuild buried the first pass's promotion. THE
        // FIX: the round-6 persistence mechanism RETARGETED to the signal that works - the
        // refine's own casus completion is CACHED (lastRefinePromotions/lastRefineWalkToken,
        // written in applyTier3Outcome when the outcome carries a non-empty tier-3 result) and
        // every composing refresh RE-RIDES it while it prefix-matches the growing token in BOTH
        // directions ("Kanz" -> "Kanzl" -> "Kanzle" -> "Kanzlers" keeps Kanzlers leading through
        // every pass and every keystroke; "kre" drops "Kriegs" correctly on the prefix break);
        // the persisted forms ride the refresh's own candidate list with the casus displacement
        // scores, so the bar AND the refine's merge AND the deferred pass's merge all carry them
        // (no pass can wipe the promotion any more); the cache clears at the word-end beat and
        // dies on any broken prefix. THE SECOND FINDING (the raw= now in place): the refine's
        // completions are UNRELIABLE - "teu" came back raw=[] twice while "Kanz" came back
        // raw=[lers] - the user's Teufels test fails because the REFINE produced nothing; the
        // open question for the next round is WHY the rollout returns empty at "teu"-class
        // fragments (the native AdaptKeyLlm logcat lines are the instrument). Code + tests
        // committed green in the preceding commits (2521 tests, 0 failures). One bump for the
        // device glance as its own commit, per rules/version-bump.md. Patch step within the
        // 1.5.x scheme (1.5.40 -> 1.5.41); versionCode simply keeps counting up (724 -> 725 ->
        // 726 rides with the push-set; this bump is 726). The device cycle reads: the
        // Kanzlers-class leads must SURVIVE the deferred pass and the following keystrokes (the
        // persistence), the floor=[...]/no-lemma lines continue, and for the "teu"-class empty
        // refines the native AdaptKeyLlm logcat lines (words=/tokens=/seedTop1=) are requested
        // (the paste filter needs the tag added). No other change - the APK follows this commit.
        // Push rides the user's explicit instruction.
        //
        // D-654 device round 7 (the llm-casus-engine plan, History §689; the user's question
        // "woher soll denn Tier1 ohne LLM wissen, dass ein Genitiv verlangt wird? Das ist
        // unmöglich" reshaped the mechanic): the casus engine goes DETERMINISTIC at tier-1 - the
        // genitive-pair collapse. Tier-1 does not need to KNOW anything: the requirement is
        // already LEGIBLE in the typed text (the determiner "des" is a genitive determiner by
        // German grammar; the user committed to the genitive by typing it - what the LLM was
        // supposed to INFER is a grammatical CONSTRAINT the typed text already carries; its own
        // completion of "des kanz" was the ADJECTIVE "kanzlerlichen"). THE DICTIONARY CARRIES
        // THE REST: the completions already contain BOTH forms - the base ("Kanzler") and the
        // dict's own genitive entry ("Kanzlers") with its lemma link back. THE RULE: after
        // "des"/"eines", a pair (base, base+s/es) whose flexion's lemma link confirms the base
        // collapses to the genitive form at the base's own slot and score - the base LEAVES the
        // bar ("die Grundform nicht mal mehr enthalten"). THE SUFFIX+LEMMA DOUBLE CHECK keeps
        // the plurals out ("Kanzel"+"s" is "Kanzels", not "Kanzeln"; "Monate" lemma "Monat"
        // fails the same way); the determiner set ("des", "eines") covers the masc/neut genitive
        // singular. THE PURE POLICY (GenitivePromotion): the determiner set, the pair collapse
        // with the score inheritance, the plural exclusion, the unlinked-flexion exclusion. THE
        // WIRING: both bars (the compose completions via the token context's determiner; the
        // word-end predictions via the committed previousWord itself); the collapse feeds the
        // candidate list BEFORE the round-8 refine-persistence ride (both compose). The LLM's
        // role shrinks to what the logs proved: the refine's casus completion (the §688
        // persistence) and the word-end walk's Kindes-class fires. Tests: the
        // GenitivePromotionTest pins. Code + tests committed green in the preceding commits
        // (2528 tests, 0 failures). One bump for the device glance as its own commit, per
        // rules/version-bump.md. Patch step within the 1.5.x scheme (1.5.41 -> 1.5.42);
        // versionCode simply keeps counting up (726 -> 727). The device cycle reads: typing
        // "kanz" after "des " must show [Kanzel, Kanzlers, Kanzlei, ...] - Kanzlers leading
        // Kanzler at the base's slot, the base form GONE; the same at the Land/Jahres-class
        // pairs; and no collapse without the determiner.
        //
        // D-654 rounds 9+10 (the release decision, 2026-12-17, History §690): the topic is
        // POSTPONED to a more powerful AI - this release ships the LLM usage HARD-OFF
        // (LLM_USAGE_HARD_OFF in the service: the provider never builds, every consumer inert
        // on its existing null gate; the Qwen code and the model screens stay, the SmolLM
        // sweep stays active) with the three LLM settings grayed out (stored values
        // untouched, no migration coding). Round 9 moved the genitive case keys to the
        // LanguageRules seam (per-language data - GermanRules carries the German inventory,
        // the default is empty); the deterministic tier-1 collapse stays wired. Nothing of
        // rounds 7-10 is released - this one slot covers them all. No other change - the APK
        // follows this commit. Push rides the user's explicit instruction.
        // D-655 chip tap smear rescue (2026-12-17, History §691): the suggestion bar gets the
        // keyboard body's smear philosophy - every bar claim (trash drag, D-488/D-606 reject,
        // D-144 swipe-down dismiss) and the native horizontal scroll gate at the 44 dp direction
        // floor instead of the system touch slop, and a sub-floor release that started on a chip
        // is rescued into the acceptance (the bar's releaseTap mirror). The reported
        // "vermeintlich einen Chip angenommen" class dies; the deliberate gestures keep their
        // exact arm/confirm thresholds, the D-488 sub-arm tap fallback is repaired, and the
        // barDown/barClaim/barTap field lines make missed chip taps provable. One version bump
        // for the whole round; the APK follows this commit. Push rides the user's explicit
        // instruction.
        // D-656 touch-zone seed gaps (2026-12-17, History §692): the seed covers every key the
        // likelihood contest actually runs over - the letters-surface function keys (shift, backspace,
        // !?#, emoji, enter) join the seedable geometry (the space bar stays out, it resolves
        // geometrically first per D-27), the calibration screen sees the live layout (apostrophe mode
        // + typing language), missing seed stats are retro-filled on the live view (existing installs
        // heal without a reset), and the learned variance gets a hard upper ceiling at 2x its own
        // prior - the unbounded upward variance was the amplifier of the reported neighbour bleeding.
        // One version bump for the whole round; the APK follows this commit. Push rides the user's
        // explicit instruction.
        // D-657 time completion chips (2026-12-17, History §693): a bare digit run (or its dot
        // spelling, "08.25") sitting directly before the caret with no delimiter typed offers
        // tap-only chips that reformat it into a clock time ("0825" -> "08:25 Uhr" + bare "08:25",
        // "825" -> the full 4-chip padding matrix) - strict 0-23/0-59 range check, the bare chip
        // universal in every language, the suffix chip only where a convention exists (V1: German),
        // never autocorrect (offer-only, nothing learned). One version bump for the whole round;
        // the APK follows this commit. Push rides the user's explicit instruction.
        // D-658 feature overview refresh (2026-12-17, History §694): nine new catalog entries
        // (skins, feature tips, the space update marker, pack versions/quality, the bottom-row
        // emoji key, the instant period/comma alt swipe, password field hygiene, the time
        // completion chips, the mini-AI casus engine) + five updated descriptions (f09/f16/f26/
        // f32/f34) across all 32 locales - the whole mini-LLM story deliberately on the page
        // despite the §690 HARD-OFF, so re-enabling needs no second catalog round. One version
        // bump for the whole round; the APK follows this commit. Push rides the user's explicit
        // instruction.
        // D-660 (reproducible native build round 2, issue #39): the round's concluding bump, edited
        // before the build. Push rides the user's explicit instruction.
        // D-661 feature overview categories (2026-12-19, History §697): the "Was AdaptKey alles
        // kann" page becomes six categorized sections in user value order - the adaptive touch
        // model leads, the footer note promoted to entry f49, f16 in front of its own effects,
        // the f34->f13 / f31->f14 / f43->f28 merges, f05/f06 and f41/f42 out (48 entries become
        // 42), all 32 locales updated. One version bump for the whole round; the APK follows this
        // commit. Push rides the user's explicit instruction.
        // D-663 (import survives picker process death, GitHub issue #40): the round's concluding bump,
        // edited before the build. Push rides the user's explicit instruction.
        // D-666 emoji panel reorg (2026-12-20, History §701): favorites V2 (usage-count + decay +
        // floor 6 + the six-emoji seed), the panel opens on favorites with per-tab selection frames,
        // the PEOPLE_BODY tone switcher over the 402-cell dedup grid, the delete-confirmation chip,
        // and the recents removed end to end. One version bump for the whole round; the APK follows
        // this commit. Push rides the user's explicit instruction.
        // D-669 incognito flag compliance (2026-12-21): IME_FLAG_NO_PERSONALIZED_LEARNING becomes its
        // own field mode beside the D-650 password hygiene - nothing learned from a flagged field,
        // nothing personal read into the bar (bundled dictionary + bundled bigrams only), touch-zone
        // learning frozen write-only, diagnostics deliberately keep logging (user call), and the
        // extra row's new incognito toggle (next to the credential button) is control and indicator
        // of the same mode, pinning the row while effective. One version bump for the whole round;
        // the APK follows this commit. Push rides the user's explicit instruction.
        // D-670 double-space -> period (2026-12-21, History §704): the classic smart punctuation -
        // the second Space within the shared double-tap window becomes a genuine period commit
        // through the ordinary punctuation path (D-416 arming, §6 capital, D-651 cut all ride
        // along), C-29 in Key behaviour beside the delay slider, one tip at the first conversion,
        // no catalog entry (the D-661 editorial bar). One version bump for the whole round; the
        // APK follows this commit. Push rides the user's explicit instruction.
        // D-674 calculator evaluation (2026-12-22, History §705): the bare `=` commits verbatim
        // everywhere and arms the one additive result chip - backward term walk + recursive-descent
        // grammar (MathTerm), the result inserted behind the `=` with the whitespace mirror, the
        // chip surviving spaces/whitespace-backspaces behind it, ÷0/∞/NaN as the error chip,
        // nothing learned, no setting. One version bump for the whole round; the APK follows this
        // commit. Push rides the user's explicit instruction.
        // D-675 (the incognito diagnostics opt-in, 2026-12-22): the diagnostics settings page gains
        // the explicit incognito-recording switch (C-30, default OFF) gating the diag choke point
        // beside D-150's password exclusion - the reviewer-facing inversion of D-669's F3 call - and
        // the incognito toggle's glyph swaps 🕶 -> 🕵️ on the device feedback (the three-dots
        // misread). One version bump for the whole round; the APK follows this commit. Push rides
        // the user's explicit instruction.
        // D-675 Nachbesserung (2026-12-22, device feedback: the setting had no effect - the log kept
        // recording): the suppression moves to the LOG SINK itself (DiagnosticLog.incognitoSuppressed,
        // synced by the service on every field entry, toggle tap and settings reload), covering the
        // whole line stream including the touch-stream lines that bypass the diag() choke point by
        // their surface-facts rationale. The 742 build was already installed, so the Nachbesserung
        // rides its own 1.5.58/743 slot.
        // D-681 (the keyboard height presets, 2026-12-23): the Tier-2 gap-analysis row lands as the
        // slim variant B - three presets Compact/Normal/Tall = 85/100/115 % over the one base row
        // height (54 dp; 85 % bounded by the extra row's fixed 44 dp, 115 % by the accepted fixed-dp
        // popup/hysteresis quirks), D-only ListPreference d681_keyboard_height directly above the
        // D-055 spacing sliders, live sync via the settings push, the touch model untouched
        // (fraction-based zones rescale implicitly - no re-seed, no recalibration). 5 strings x 32
        // files. One version bump for the round; the APK follows this commit. Push rides the user's
        // explicit instruction.
        // D-685 (the sliders' accident undo + snap steps, 2026-12-23): the settings sliders' accident
        // protection and real snap steps in one feature - the burst-semantics change history (never
        // persisted, never exported), the change snackbar with its resume re-show and the bottom-slider
        // cover rule, the rows' long-press undo/default menu over the XML defaults, and the touch-drag
        // rasters through AdaptSeekBarPreference (app:seekBarIncrement was keyboard-only in androidx;
        // touch took every unit) incl. the c01 extras' decided 5-step and the D-508 profile routing.
        // 5 strings x 32 files. One version bump for the feature; the APK follows this commit. Push
        // rides the user's explicit instruction.
        // 1.7.0: the minor bump the user ordered for this release (the dictation/LLM era's milestone
        // marker). One version bump for the release; the APK follows this commit. Push rides the
        // user's explicit instruction.
        versionCode = 833
        versionName = "1.7.0"
        // The qwen3-model-transfer round (M1/M5): the abiFilters now scope the app's OWN native library
        // (libadaptkey_llm.so, the llama.cpp runtime) - keep only the ABIs real phones use (arm64 +
        // 32-bit arm). Device testing of tier 3 therefore needs an arm device, not an x86_64 emulator.
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
        // The qwen3-model-transfer plan (M1): the own thin llama.cpp JNI layer builds
        // from source. D-694 (LLM Integration): c++_shared, because on arm64 the CPU code
        // now lives in libraries of its own, one per ARM instruction level, and several
        // libraries must share one STL.
        externalNativeBuild {
            cmake {
                arguments += listOf("-DANDROID_STL=c++_shared")
            }
        }
    }
    
    signingConfigs {
        // D-223: only defined when keystore.properties actually exists, so a checkout without a release
        // keystore set up yet still configures cleanly - :app:assembleRelease itself would fail without
        // one, but nothing else (including this whole build script evaluating) depends on it.
        if (keystorePropertiesFile.exists()) {
            create("release") {
                // storeFile is relative to the project root (where keystore.properties itself lives), not
                // this app module directory - a bare file(...) here would resolve against the wrong base.
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }
    
    // The qwen3-model-transfer plan (M1): the vendored llama.cpp snapshot (app/src/main/cpp/llama.cpp,
    // the pinned v1.1.1 release, MIT) builds from source via CMake/NDK - no git submodule (F-Droid
    // clones the repo alone), no binary (the scanner and the reproducible build both require source).
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
    
    // D-694 (LLM Integration): ggml builds every ARM level it knows. Only the three that adaptkey-llm.cpp loads are packaged.
    packaging {
        jniLibs {
            excludes += listOf("**/libggml-cpu-android_armv8.2_2.so", "**/libggml-cpu-android_armv9*.so")
        }
    }
    
    // D-481: F-Droid's reproducible-build check needs an APK without Google's encrypted "Dependency metadata"
    // signing block (its scanner rejects it) and without the git revision AGP embeds in META-INF (it differs
    // between a local build and F-Droid's own clone).
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    
    buildTypes {
        release {
            // D-482: R8 (shrink + optimise, no renaming - see proguard-rules.pro) enabled at F-Droid's request; was
            // deliberately off since D-223.
            isMinifyEnabled = true
            vcsInfo.include = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    
    // D-223: the release APK is meant to actually be installed day-to-day (not just a debug build renamed) -
    // "AdaptKey.apk" instead of AGP's own default "app-release.apk" naming, which still leaked the module's
    // internal Gradle name ("app") into a file the user sees directly. Debug keeps its default
    // "app-debug.apk" name unchanged - it is still occasionally useful and was never the point of confusion.
    applicationVariants.all {
        if (buildType.name == "release") {
            outputs.all {
                (this as com.android.build.gradle.internal.api.BaseVariantOutputImpl).outputFileName = "AdaptKey.apk"
            }
        }
    }
    
    // D-679: the interface of the download bridges.
    buildFeatures {
        aidl = true
    }
    
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    
    kotlinOptions {
        jvmTarget = "17"
    }
    
    testOptions {
        unitTests {
            // Robolectric needs the merged Android resources/assets available to JVM unit tests.
            isIncludeAndroidResources = true
            all {
                it.useJUnitPlatform()
                // The settings-search/hierarchy PRs (merged 2026-12-08) added four Robolectric classes,
                // and the whole suite shares one forked worker JVM per variant - the added resident
                // memory on top of the dictionary-heavy tests (SplitEvaluationTest's random-pair
                // populations) OOMed the default heap mid-suite (java.lang.OutOfMemoryError: Java heap
                // space in DictionaryAssetParser.parsePos). 2 GB keeps every existing test set green.
                it.maxHeapSize = "2g"
            }
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.preference.ktx)
    // The qwen3-model-transfer round (M5) removed the ONNX Runtime dependency entirely - the tier-3
    // mini-LLM runs on the vendored llama.cpp native library instead (M1), no Java-side runtime left.
    // D-135: androidx.autofill provides the standard UiVersions/InlineSuggestionUi style-bundle helpers for
    // the platform Inline Suggestions API (API 30+); the library itself is a plain compat helper and does
    // not raise minSdk.
    implementation(libs.androidx.autofill)
    
    testImplementation(libs.junit.jupiter)
    // Robolectric runs Android framework code on the JVM (no emulator); its tests are JUnit4, run on the
    // platform via the vintage engine alongside the Jupiter tests.
    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
    testRuntimeOnly(libs.junit.platform.launcher)
    testRuntimeOnly(libs.junit.vintage.engine)
}
