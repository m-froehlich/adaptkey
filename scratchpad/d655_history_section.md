## Â§691 - the suggestion bar gets the keyboard body's smear philosophy: the 44 dp deadzone for
every bar claim plus the release-time tap rescue - the "vermeintlich einen Chip angenommen"
class dies (code round, D-655)

The report (2026-12-14 field log, parked through the D-654 round as the backlog idea): the user
taps a chip, is sure they accepted it, and only notices later that the word kept composing - the
acceptance never happened. The user's own smear hypothesis ("vielleicht nur um einen Pixel") named
the class but underestimated it: the field log could not show the missed chip directly (the bar
logged NOTHING - even the successful "Irgeny" -> "Irgend" acceptance left no touch trace), but it
carried the class proof: the c:w release smeared 44/43 px diagonal and the keyboard BODY's floor
saved it as a tap (`swipeGate ... reason=below_direction_floor` -> `releaseTap`) - the exact
gesture the bar had no protection for.

The code finding sharpened the mechanism: the bar claimed EVERY gesture at the system touch slop
(~8 dp ~= 21 px on the reporting device) - the G-04/D-247 trash-drag claim, the D-144 swipe-down
claim, the D-488/D-606 reject claim - and the native HorizontalScrollView scroll claimed
horizontal smears at the same slop; a release below the claim's own arm threshold (48 dp trash/
reject, 110 dp dismiss) committed NOTHING while the chip click had already died from the
interception. Plus the interception-free kill path: the finger leaving the chip bounds by more
than slop cancels the chip's own press with nobody owning the release. Net: a 21-115 px smear on a
chip = silently dead; the same smear on a key = still a tap. The ~5x asymmetry the user felt.

THE FIX. `tapRescueFloorPx = dp(44)` - the body's per-key direction floor world
(perKeySwipeThresholdPx's base, D-631/D-632; the D-380 smear philosophy), resolved with the bar's
own dp(). Every claim gates at the floor now; below it the intercept handler returns false WITHOUT
offering the HSV the stream (no micro-scroll, no interception - the chip keeps its stream), and
the D-144 background fallback gates its own swipe-down check and its HSV feed the same way.
D-64's race intent survives: at/above the floor the vertical-dominant claims still run before
super, so a real drag claims ahead of the scroll view exactly as before - only the claim LEVEL
moved, the arm/confirm thresholds stay exact (48/96/110 dp). Between floor and arm threshold the
release falls back to a tap - which REPAIRS the D-488 contract's documented "release before it
falls back to a tap" promise that the slop claim had silently broken for the confirm chips.

THE RESCUE (the bar's releaseTap mirror). dispatchTouchEvent records the chip under the DOWN
point (item/View pair); at UP the facts are captured synchronously (dominant-axis travel, pointer
identity via the D-495 tracker, claim state, the tag+parent integrity check) and the DECISION
posts into the main queue BEHIND View's own posted mPerformClick. That posting is not style - the
first attempt evaluated synchronously and the existing SuggestionBarChipReuseRoboTest caught it
immediately as a DOUBLE acceptance on every plain tap (View posts the chip's click, it is not
synchronous code; the rescue saw "not clicked" and fired too). The posted verdicts partition
cleanly: clicked / claim_owned / pointer_lost / over_floor / item_changed / rescued - exactly one
acceptance per tap. The generation token invalidates a pending decision when the next gesture's
DOWN arrives first (fast double taps). The tag+parent check keeps the setItems touchActive
contract: a mid-gesture refresh that REPLACES the DOWN chip blocks the rescue (the release can
never commit a word the user did not see), a same-item refresh keeps it.

THE FIELD LOG. barDown / barClaim / barTap lines (D-631 style, the same AdaptKeyTouch tag and dual
output, so the touch stream stays ONE log) - a missed-chip repro now ships with a provable verdict
line instead of a guess. Coordinates and chip labels are surface facts (the D-243 rationale; the
chip words are already logged openly by AdaptKeySuggest's final=[...] lines).

Tests: the new SuggestionBarTapRescueRoboTest (13 pins - the two rescue paths, the no-double-fire
tap, the over-floor flick, trash/dismiss unchanged, the repaired D-488 fallback, the D-495 kill,
both mid-gesture refresh cases, the verbatim chip). Full suite green (debug variant, 2542 tests,
0 failures). No settings, no strings, no C++ change. Bump 1.5.43/728 rides its own concluding
commit. Push rides the user's explicit instruction.
