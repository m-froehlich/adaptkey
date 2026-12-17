# AdaptKey — Plan: Chip Tap Smear Rescue (D-655)

**Status:** CLOSED (2026-12-17). Implemented in History §691 (v1.5.43/versionCode 728, 2026-12-17)
- code + tests committed, full suite green (debug variant, 2542 tests, 0 failures), one version
bump for the whole round. Device-confirmed by the user 2026-12-17 ("Einwandfrei!") per the §6
checklist - see §7. The round is closed; release per RELEASE RECIPE with the next release round.

Origin: the user's request of 2026-12-14 (field log + smear hypothesis), parked as the backlog idea
"chip tap swallowed by smear" in `doc/plan/backlog.md` during the running LLM round, picked up
2026-12-17 when that round was frozen.

## 1. Problem

The user taps a suggestion chip, is sure they accepted it, and only notices later that the
acceptance never happened: the word stays composing and the following letters continue the
incomplete word. The bar's chip click dies silently for every smear larger than the system touch
slop (~8 dp ≈ ~21 px on the reporting device) while the keyboard body tolerates drift up to the
44 dp direction floor (~115 px, `swipeGate ... reason=below_direction_floor` → `releaseTap`) - an
~5x asymmetry that matches "key taps survive, chip taps die".

The three kill paths in `SuggestionBarView.kt`, each claiming or stealing the stream at touch slop
and then committing nothing at release:

1. an up-dominant smear arms the G-04/D-247 trash-drag claim (`DragToTrash.isArmed(dx, dy,
   interceptThresholdPx)`), release below the real 48 dp zone arm → nothing;
2. a down-dominant smear arms the D-144 swipe-down claim (or the D-488/D-606 reject claim on the
   confirm chips), release below the 110 dp confirm → nothing;
3. a horizontal-dominant smear is won by the `HorizontalScrollView`'s native scroll (system slop) -
   the strip micro-scrolls a few px and the click is cancelled.

A fourth, interception-free path dies the same way: the finger leaves the chip's bounds by more
than slop, the chip itself cancels its pressed state, and no click fires (the parent never
intercepted, so nobody owns the release). Deliberate gestures keep their thresholds - the dead
window is everything between slop and those thresholds.

## 2. Field evidence (device log, 2026-12-14)

The log cannot show the missed chip directly - the bar logs nothing at all (even the successful
acceptance "Irgeny" → "Irgend" + space at -14.5 s left no touch trace). What it does show:

- the same-class smear on a key, saved by the body's floor: `swipeGate: key=c:w dir=NONE dx=44
  dy=43 required=115 clear=false reason=below_direction_floor` → `releaseTap` (61 px diagonal,
  ~3x touch slop, half the key floor) - on a chip this gesture dies silently today;
- down-time imprecision: a DOWN ~28 px above the `y` key's top edge still resolved to that key.

## 3. Design

**The floor.** `tapRescueFloorPx = dp(44)` - the same 44 dp world as the body's per-key direction
floor / `perKeySwipeThresholdPx` (D-631/D-632) and the D-380 smear class. Deliberately not
user-configurable this round (the body floor is not either); a D-508-style scale can follow if the
device round wants one.

**Claims move from touch slop to the floor.** The trash-drag claim, the reject claim, the
swipe-down claim and the background fallback's own swipe-down check all start gating at the floor.
Below the floor the intercept handler returns `false` WITHOUT calling `super`, so the HSV native
scroll is not offered the stream either - no micro-scroll, no interception, the chip keeps its
stream. D-64's race is preserved: at/above the floor the vertical-dominant claims still run before
`super`, and below it the HSV check is the one being blocked.

**Arm/confirm thresholds stay exact.** 48 dp trash/reject arm, 96 dp forbid (LEARNED deep zone),
110 dp swipe-down. Between floor and arm threshold the release falls back to a tap - which is what
the D-488 contract already promises ("release before it falls back to a tap - the chip's own click
listener confirms") but the slop claim silently broke for the confirm chips. The floor REPAIRS
that documented intent.

**The rescue (the bar's `releaseTap` mirror).** At `dispatchTouchEvent` DOWN the chip under the
touch (and its View) is recorded; at UP - after `super` has let a surviving chip click happen -
the release is evaluated: when no claim owned the gesture, no second finger joined
(`touchTracker.ownsRelease`, D-495), the tracked travel (dominant axis, like `SwipeGesture`) is
below the floor, and the recorded chip still shows the recorded item (`tag` equality + still
attached - the `setItems` `touchActive` contract), the acceptance is synthesized
(`onItemClick`). If the chip's own click fired (finger stayed within bounds + slop), the click
listener marks the gesture clicked first and the rescue stands down - exactly one acceptance per
tap, whichever path wins.

**Collision matrix (explicit pin).**

| Gesture | Threshold | Change |
|---|---|---|
| G-04/D-247 trash drag (LEARNED two-zone 48/96 dp) | unchanged | sub-floor up-smears now ACCEPT (were dead) |
| D-144 swipe-down dismiss | 110 dp confirm unchanged | sub-floor down-smears now ACCEPT (were dead) |
| D-488/D-606 confirm-chip reject | 48 dp arm unchanged | the documented sub-arm tap fallback is REPAIRED |
| Verbatim chip | never draggable (unchanged) | sub-floor smear now ACCEPTS as typed (was dead) |
| D-495 single-pointer | unchanged | second pointer kills the sequence → no rescue |
| `setItems` mid-gesture | unchanged contract | different item on the DOWN chip blocks the rescue; a same-item refresh keeps it |
| HSV horizontal scroll | starts past the floor (was past slop) | deliberate deadzone cost, device round judges |

**Logging (D-631-style, no behavior facts hidden).** A `logTouch` mirror writing to the same
`AdaptKeyTouch` tag so the field log stays one touch stream (coordinates are geometry per D-243;
chip words are already logged openly by `AdaptKeySuggest`'s `final=[...]` lines):

- `barDown: item=<word> x=.. y=..` at DOWN;
- `barClaim: gesture=trash|reject|dismiss dx=.. dy=..` when a claim takes the stream;
- `barTap: item=<word> verdict=clicked|rescued|declined reason=claim_owned|pointer_lost|over_floor|item_changed dx=.. dy=.. floor=..` at release (only when a chip was under the DOWN point - gap/empty-bar drags stay silent).

## 4. Implementation seams

- `app/src/main/kotlin/de/froehlichmedia/adaptkey/suggestion/SuggestionBarView.kt` only:
  the floor constant; the claim thresholds; the intercept MOVE gate (early `false` below floor,
  no `super`); the background fallback's floor gate; the dispatch-level rescue state + evaluation;
  `tag = item` on the special chips (so the rescue integrity check covers verbatim/confirm/query/
  loading/feature-tip too); both click listeners routed through one `chipClicked`-style path that
  marks the gesture clicked; the `logTouch` mirror; the `interceptThresholdPx` val retires (its
  only remaining use was the claims/fallback the floor replaces).
- No service, settings, strings or locale changes - no new user-facing surface in this round.
- Version bump 1.5.42 (727) → 1.5.43 (728), one bump for the whole round.

## 5. Tests (new `SuggestionBarTapRescueRoboTest`, Robolectric sdk 34)

Robolectric's density is 1.0, so the floor measures 44 px and the slop 8 px in tests - the pins use
travels clearly on either side. Pins:

1. a sub-floor diagonal smear on an ordinary chip accepts exactly once;
2. a sub-floor horizontal smear accepts and the strip does NOT scroll (`scrollX == 0`);
3. a plain tap accepts exactly once (no double-fire between click and rescue);
4. an over-floor horizontal flick does NOT accept (the scroll owns it) - fails on old code only
   in the opposite direction, so it pins the new boundary too;
5. a 48 dp+ trash drag still blacklists and does not accept;
6. a 110 dp+ swipe-down still dismisses and does not accept;
7. a confirm-chip tap still confirms, and the confirm chip's sub-floor down-smear now confirms
   (the repaired D-488 fallback - dead on old code);
8. a second pointer mid-gesture accepts nothing;
9. a mid-gesture different-item refresh blocks the rescue, a same-item refresh keeps it;
10. a sub-floor smear on the verbatim chip accepts as typed.

## 6. Device checklist (user)

1. ordinary chip taps accept exactly as before (fly animation, commit, haptics);
2. the reported repro - chip acceptance mid-word while typing fast - now survives small slips;
3. deliberate gestures unchanged: drag-up-to-trash, the LEARNED chip's Vergessen/Verbieten,
   swipe-down dismiss from the bar, the confirm chips' keep/reject;
4. horizontal bar scrolling starts a touch later than before (after ~44 dp) - the intended
   deadzone, not a bug;
5. Settings → Diagnostics: `barDown`/`barClaim`/`barTap` lines now accompany every bar gesture -
   a repro of a still-missed acceptance ships with those lines and decides.

## 7. Device cycle

**Confirmed (2026-12-17, v1.5.43/728):** the user's round returns "Einwandfrei!" - the all-clear
covers the §6 checklist, no rest-repro `barTap` lines shipped back. The round closes; the plan
moves to `done/` (History §691 carries the dated addendum, Progress D-655 flips to RESOLVED
device-confirmed).
