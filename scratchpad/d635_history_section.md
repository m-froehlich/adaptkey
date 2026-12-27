
## §635 - the perf review round opens: PR 28 (dictionary queries) reviewed deep and merged merge-first

The four deliberately-open perf PRs (28/29/30/33) get their dedicated review round - the user wants
each examined closely because they reach deep into the typing path and carry regression potential.
PR 28 ("Perf: cut dictionary queries on the typing path", nielstron) is reviewed line by line against
main and lands merge-first: the SQLite store gains an in-memory blacklist key set (loaded at open,
swapped atomically) and an LRU of merged bundled+learned word rows, invalidated through
per-database-file write counters shared across every store instance - the settings screens' edits
reach the resident service's caches in the same process (no android:process exists anywhere, so the
shared counters really do span both sides); corrections check the blacklist only after the cheap cost
filter and a known token scans only the adjacent-key tier (sound: A-01 can only ever accept within
ADJACENT_SUB_COST and the scan picks the min-cost winner, so the wider budget could never change the
result - both pinned by the new DictionaryQueryBudgetTest); the provider's frequencyOf fallback
becomes entryOf()?.frequency ?: 0 - the PR's equivalence claim verified against both real stores AND
through the ContactNameDictionaryStore decorator (entryOf == null forces frequencyOf == 0 there too);
n-gram continuations are memoized per (previous word, word before that) with write-generation
invalidation plus an exact recency-window range (the intersection of LearnedBigramBoost.stableRange
over every boost used, boundary math verified and boundary-tested); diacritic folding and TokenRepair
are resolved once per (language, layout) with the key reset at every installStores; the suggestion
bar renders once when the re-sort delay is 0 (the removed first render was replaced within the same
frame); tokenContextBefore is capped at 80 chars on every write, so the D-84 reclaim path no longer
feeds the whole pre-caret document text to the classifier and tier-3.

The one intentional behaviour change: diagnostics write only in debuggable builds or while the in-app
recording toggle is on - a release build is silent in logcat without the toggle (the ring-buffer share
workflow and the password-field exclusion unchanged). Future device diagnostics start with the toggle
or a debug build. Minor non-blocking notes: every store open now runs one small blacklist full scan
(the settings screens open their stores synchronously - the table is tiny), and the shared-counter
static map grows per database name (bounded by the ~32 language packs).

All three merge conflicts sat on the contact-name seam (the PR branched before PR 27) and were
resolved to KEEP the name awareness: installStores carries both contactNameStores and the new
diacriticFoldings, and the TokenRepair reuse builds over contactNameStores - resolving toward the PR
side would have silently regressed PR 27's recognised-contact-names guarantee (a contact name would
no longer count as recognised for TokenRepair's split gate). Keyed reuse stays correct over the
decorator: it reads the lexicon live, its writeGeneration delegates to the inner store, and the key
resets at every installStores.

Targeted suites green on the PR branch (dictionary + suggestion + language: 71 suites, 1081 tests,
0 failures, ranking/evaluation tests unchanged), full suite green per variant on the merged state.
The author's emulator numbers (handleKey p50 32->21 ms, p95 198->55 ms, bestCorrection p50 148->27 ms,
final text identical in every run) are plausible from the mechanisms but are his measurements - the
device round after the build owes the confirmation. Concluding bump 1.4.37 -> 1.4.38 (673 -> 674),
device-glance APK sha256 @@SHA@…, aapt2-verified, cert match. PRs 29/30/33 stay open for the rest of
the round. Push rides the user's explicit instruction ("commit + push") - GitHub auto-marks PR 28
merged with our own merge commit.
