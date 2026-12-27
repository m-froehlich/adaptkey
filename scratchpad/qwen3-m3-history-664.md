FINAL - History §664 (M3)

## §664 - the persistent cache tracks the real editor text: the debounced caret prime (M3)

The model-transfer round's third milestone (doc/plan/qwen3-model-transfer.md, D-652) closed the
KV-cache's correctness loop: the persistent context now tracks the REAL editor text whenever the
caret reaches a new position without a commit of its own, instead of waiting for the next
request to discover a diverged window. The prime rides the service's ONE caret-move choke point
(scheduleReclaimAndChipRefresh - the same single scheduling point the reactive reclaim, the
chip refresh and the Shift-only rearm already share: the collapsed-caret EXTERNAL branch, the
composing-empty reactive path, the reclaim-suppressed fields' Shift-only branch and the initial
focus path all land there), debounced on its OWN 180 ms window (the plan's §3.2 number,
deliberately not the reclaim's 100 ms beat - a second, independent consumer of the same event
with heavier per-fire work), and runs the exact sync a request would run: tokenize + the §3.1
32-48-token cap + LCP truncation + tail decode, moved EARLY into the caret's rest beat. The
next request finds the cache already in shape and pays append cost only; a caret jump that left
text behind truncates before any stale continuation can be asked for.

The sync target is built with the SAME pure builders and the SAME inputs the dispatches use -
parity by construction (the plan's §3.1 rule: one context source, no second read shape): with
composing empty, the word-end task's shape - the shared NEXT_WORD_LOOKBACK read,
sentence-aligned exactly as Tier3NextWordPrompt.build aligns it; with a composing token live,
the refine task's shape - tokenContextBefore plus the token, byte-identical to the dispatch
construction (tokenContextBefore was captured from the real InputConnection at token start, and
a stable composing token proves the editor text before it unchanged - any external change tears
the token down into the empty case, which is the real-editor-read path). The plan's
always-against-the-real-text rule holds both ways: the empty case reads the InputConnection
fresh at run time, never the internal mirror.

The prime IS native inference (a sync can decode - an LCP append or a post-truncation
re-prefill), so it answers to the request dispatch's own gate set, evaluated fresh at schedule
time and again at run time: provider present, the D-650 password absolute (nothing from a
password field is ever processed - the prime reads editor text and feeds it to the model, so a
password field suppresses it outright, NOT bound to the reclaim's own field-kind suppression),
the crash guard's suspension, C-06 DISABLED (no request can ever fire - priming would be pure
waste) and the battery-saver pause. Deliberately NOT gated on the next-word switch: with the
word-end bar off, the composing-refine task still answers to C-06, and the prime serves that
task's sync just the same. The run rides the crash guard's in-flight marker exactly like every
other native run (a death during the prime counts, a survived prime resets the streak). The
cursor-control gesture and the clipboard-peek window skip the prime through the choke point's
own early returns - the same D-401 user call that suppresses the reactive reclaim there.

One honest scope note: the service's OWN edits (a G-02 whole-word delete, an autocorrect
replace) are echoed as own-edit events and filtered by the existing truth checks - their cache
invalidation happens at the next request's own sync, where the same LCP cut runs against the
request's fresh window (correct since M2). M3's prime serves the caret-driven cases the request
path cannot see coming; the device glance verifies the LCP truncation on a caret jump into old
text (the next word-end bar must never resurrect a continuation from before the jump).

Tests: 7 JVM pins (Tier3CacheSyncPolicyTest) for the gate matrix (the clean state arms; each of
the five gates alone suppresses; the debounce is the plan's 180 ms) and 3 new provider pins
(primeSync delegates the built target verbatim, reports null on a failed sync without touching
availability, reports null while the engine is unavailable with zero native calls). The
service-side scheduling hook itself stays harness-free per the project's No-Service-Harness
convention (the D-612/D-614/.../D-650 precedent) - the plan's "Service-Level-Robo-Tests" for
the sync orders resolved into the extracted pure policy plus the delegation pins, the same
extraction precedent SwipeThreshold/DeferredSpacePolicy set; the device round is the
acceptance. Full suite green. Push rides the user's own git push.
