## §636 - the perf review round completes: PRs 29/30/33 (editor reads, page/emoji switching, async pipeline) reviewed deep and merged merge-first

The round's three remaining PRs, each branched before later main work, each merged merge-first with the
full review verdict riding its merge commit (PR 29 as c6cb8bdb, PR 30 as 5534616e, PR 33 as b187c51f).
Before touching main the whole round was rehearsed end to end in a throwaway sparse worktree: main +
PR 29 + PR 30 + PR 33 resolved in sequence, compiled, and run green (644 tests across 36 suites) - the
rehearsal is also what caught the round's one defect. Main itself received the identical resolutions,
each merge committed after its own targeted suites went green.

PR 29 "Perf: fewer blocking editor reads" (c6cb8bdb): the ExpectedCaretLedger records the carets the
IME's own edits produce and lets onUpdateSelection classify a stale echo without any ground-truth read
when it matches the oldest outstanding entry on an editor that has never skipped an own echo; the
settled-no-op state (last echo confirmed the last recorded edit, nothing written since - keyed on the
counting wrapper's mutation serial) lets the post-commit reclaim and reclaimPossible skip their reads
exactly when the old read provably returned an empty reclaim; readEditorSnapshot answers with a bounded
getSurroundingText window on API 31+ and falls back to the atomic whole-document extract whenever an
absolute offset is needed but unknown (per-connection flag); reclaimSurroundingWord reads a 256/64
window and re-reads whole only when the word touches the window edge (conservative both sides,
test-pinned); reclaimPossible answers from a one-character window cached per (echo, write serial);
isEditingMidWord decides from the composing token; the D-492 re-mark read shrinks to the token window
(decide() already supported windowed extraction); D-347's atomicity holds everywhere - the framework's
InputConnectionWrapper delegates getSurroundingText (verified against android-35's javap) - and
tokenContextBefore stays content-identical (the window's 256 before-chars feed PR 28's 80-char cap, the
same 80 the whole-document read produced). Below API 31 every path is byte-identical to main (minSdk
26, S-gated). Accepted narrow corners, documented in the merge commit: a user selection event landing
exactly on an outstanding unechoed own caret within the echo lag is classified stale without the read
(the pre-PR code carried the mirror-image race - the traced D-139 jitter loop); the bounded re-mark
window can clamp an outside caret to the window edge in a stale-echo corner, converting an Unverifiable
into a caret-yanking ReMark (no text change; D-492's duplication guard intact); the 1-char chip window
can split a non-BMP surrogate pair (chip hidden, cosmetic - the real reclaim self-heals via the edge
check); followerKnown trusts the surrounding-text length contract on the after side; echoSkipped is
sticky per connection, disabling the shortcut conservatively. The word-level editor-read tally is
hoisted to once per finalizeAndCommit so the numbers stay correct across the recording toggle toggling
mid-session.

PR 30 "Perf: smoother page/emoji switching" (5534616e): equality guards on every row-affecting view
setter plus a nestable batchUpdate coalescing applySettings and applyActiveLanguageToView into one
rebuild; switchSurface rebuilds once with precomputed rows; the emoji panel keeps one grid per visited
tab (visibility swaps, lazy recent refill, in-place cell rebinding with finger-safety swaps so a tap
never commits an emoji the user did not see); suggestion chips are restyled in place (tag-based clicks
always act on exactly the displayed item; LOADING/FEATURE_TIP stay freshly built); onDraw allocates
nothing (hoisted text-centring offset and dp constants, shared scratch rects - drawPopupCell keeps
main's own popupCellRect; cached uppercase labels; prefix-trimmed glide trail); the IME window stays at
constant full height with the keyboard bottom-aligned in a transparent wrapper (STABLE_WINDOW_HEIGHT
kill switch), onComputeInsets reports the visible keyboard top once per extra-row open/close with a
touchable region spanning current and final area, and reports no keyboard area before the first layout;
the clipboard peek reads a snapshot (generation-guarded background refresh), ending per-caret-settle
clipboard IPC; letter hints/abbreviations/diacritic folding cache per language behind a generation
guard invalidated by every pack install/update/removal, prewarmed off the main thread; the prefs
listener filters bookkeeping keys (all four verified invisible to load()) and coalesces bursts. THE
adaptation: the PR branched before PR 26's D-644 skins and coloured chips from the fixed colour
resources - bindChip now colours through the skin palette (chipTextColor) like every chip, pinned by
the chip-reuse and skin-view tests; unadapted, the merge would have silently broken the
device-confirmed skin colours on the suggestion bar. Further: the emoji tab-switch Log.d gated on
DiagnosticLog.active (release silence), RebuildGuardRoboTest moved onto PR 24's renamed apostrophe
API, D-633's corner-triangle condition kept over the PR's older form. The stable-height window is the
headline for the device round: show/hide, the extra-row animation (the host app now jumps once to the
final position instead of tracking every frame - deliberate, Gboard-style), onboarding's full-screen
stretch, fullscreen extract fields, navigation-bar contrast under every skin.

PR 33 "Perf: async suggestion pipeline, precomputed commits, background writes" (b187c51f): the per-key
hot candidate search runs on a suggest executor under a generation gate, stale results dropped, landing
as precomputed data through the ordinary main-thread path; the commit decision is precomputed per
keystroke over an immutable PipelineSnapshot of main's contact-name-decorated live pipeline, usable
only while the summed store write generation matches and the plan is under 60 s old; finalizeAndCommit
awaits the dictionary writer (preserving write-then-decide order), takes the plan with a bounded wait
that never waits for an unstarted task, and falls back to the synchronous chain whenever the plan does
not answer - revert-confirmed, case-locked and underscore commits never plan; learning writes run on an
ordered single-thread DictionaryWriter in non-exclusive transactions with pending-key awaits preserving
every read-after-write point, the tier-3 family apply as a background write commits never wait for;
background searches await the writer barrier so they see every write queued before their key; the
in-memory bootstrap store stays entirely on the main thread; the await direction is strictly
background->writer, so no deadlock. The D-247/D-563 chip-tap ordering gets an explicit replacement
guarantee: while the bar is behind the composing text, taps on word chips are ignored rather than
acting on unseen text. Contact-name guarantees hold - the seam resolutions keep main's
isContactOnlyName guards at learnHyphenCompound and reinforceFromTier3 and hoist the learningContext
filter to the main thread before the write lambda leaves it. The round's one found defect lives in the
PR's own test: LatestTaskSlotTest's final assertion raced the executor against take()'s documented
never-wait-for-unstarted contract (1 in 3 runs red on a loaded host); the assertion now awaits the
task first - product code untouched.

Nothing harmful across all three: no network, no permissions, no telemetry, no persistence changes,
behaviour-compatible defaults, and release logcat stays silent without the recording toggle (the emoji
tab-switch Log.d the PR added raw was gated per that convention).

Full suite green on the bumped state (both variants, 2,382 tests each, 0 failures, +88 per variant
over the pre-round 2,294). Concluding bump 1.4.38 -> 1.4.39 (674 -> 675) as 5dc8fb85, device-glance APK
sha256 da6a30b3..., aapt2-verified (675 / 1.4.39), certificate match. The device round owes the
confirmations listed above and in the three merge commits. PRs 29/30/33 are open on GitHub; push rides
the user's explicit instruction - GitHub auto-marks them merged with our own merge commits.
