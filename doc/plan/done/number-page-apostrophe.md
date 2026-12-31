# AdaptKey — Plan: Number Page Apostrophe (D-717)

**Status: DONE in 1.6.59, both parts; confirmed on the phone 2026-12-31, in a normal text field (long press on `!?#` opens the number page).**

## Reason

The number page has no apostrophe at all. With it one can write Swiss amounts (1'250) and feet (6'). The user kept the number page out of the
plan for tablet and landscape layout, except for this one change.

## Change

The decimal separator key (`SymbolLayout.calculatorRows`, row 5) gets the plain apostrophe `'` (U+0027) as a fixed left corner.

| System region | Tap | Left corner (new) | Right corner (as today) |
|---------------|-----|-------------------|-------------------------|
| Germany       | `,` | `'`               | `.`                     |
| USA           | `.` | `'`               | `,`                     |
| Switzerland (German, Italian) | `.` | `'` | `’` (U+2019)            |
| France        | `,` | `'`               | narrow no-break space, invisible |

The tap and the right corner still come from `CalculatorLocale`. The weights 0.75 / 1.5 / 0.75 of `ABC`, `0` and the separator stay, and there is
no extra full stop key.

**Second part, the sign flip (user decision 2026-12-31, with the go).** A long press on minus after 1'250 gives 1'−250, as `SignFlip` counts only
digits, `,` and `.` as part of a number. The Swiss `’` has the same fault today, but the new key makes it easy to run into. D-718 did not touch it.

## Implementation

Part 1, only `app/src/main/kotlin/de/froehlichmedia/adaptkey/keyboard/SymbolLayout.kt`:

- A constant for the apostrophe, and `charKey` gets an optional `leftHint`.
- A small `internal` function builds the key from a `CalculatorLocale.Format`: `hint` = right corner, `leftHint` = `'`, `alternatives` =
  `[left, right]`, the order `KeyboardLayout.numberKey` uses.
- If the thousands separator is itself `'`, the key stays as it is today, with one corner and no `alternatives`. No locale of the JDK's data does
  that (checked with Android Studio's JDK), so this only guards against other locale data on a device.

`AdaptKeyboardView` needs no change.

Part 2, only `app/src/main/kotlin/de/froehlichmedia/adaptkey/keyboard/SignFlip.kt`: `'` and `’` belong to the number when they stand directly between
two digits, the rule D-718 uses for them in `MathTerm`. An apostrophe at the end (6') or a quotation mark before a number stays outside.

## Checked in the code

- **Press and release gives the same character as today.** With both corners set and `alternatives` starting with the left and ending with the
  right one, `HorizontalLongPressPopup.isDualCornerStraddle` applies, and `cornerRowPlacement` pre-selects the right corner. The general
  `preSelectedIndexFor`, which would fall back to the first cell and so to the apostrophe, is not reached.
- **What does change:** the popup shows two cells instead of one. The apostrophe needs a slide to the left past the selection threshold
  (D-614, 12 dp by default), as on the number row.
- **Popup geometry:** the key covers 45 to 60 % of the row's width, so the two cells of at least 40 dp each sit centred over it, far from both edges.
  Neither clamping nor reversal applies.
- **Legibility:** on a screen 360 dp wide the key is about 49 dp wide. After the insets of 6 dp, 37 dp are left for two narrow glyphs of 11 dp,
  with the main character below them. In Switzerland `'` and `’` stand side by side and are hard to tell apart when small; both stay, as they are
  different characters. To be judged on the phone.
- **Committing:** `'` takes the path of every other symbol (`commitLongPressSymbol`, then `handlePunctuationDelimiter`): no space is added after
  a digit, and nothing is learned from it.

## Noted, not part of this plan

- Where the thousands separator is a (narrow) no-break space (France, Poland, Czechia and others), the right corner and its popup cell look empty.
  That is so today; the visible apostrophe beside it only makes it more noticeable.
- **Calculation chip:** settled by D-718 (Calculator Chip Cut Numbers). Between two digits both apostrophes now lead to no chip at all, so
  1'250+3= no longer offers 253. Evaluating numbers with thousands separators stays out of scope there. Nothing is left to do for it here.

## Tests

In `SymbolLayoutTest`:

1. Germany and USA: main character, both corners, `alternatives` in the order `[left, right]`; `defaultCornerHint` is still the thousands separator.
2. Switzerland (`de_CH`): `'` on the left, `’` on the right, both in the popup.
3. A `Format` with `'` as thousands separator: no left corner, no `alternatives`, no duplicate.
4. The key counts as a dual-corner key (`isDualCornerStraddle`), and `cornerRowPlacement` pre-selects the right corner.
5. The existing test of the weights in row 5 stays unchanged and green.

Part 2, in `SignFlipTest`: 1'250 and 1’250 become −1'250 and −1’250 and back; 6' is still left alone; '250 flips only the 250.

## Device check

1. Number page: `'` top left and `.` top right on the comma key, both legible, `0` still centred under `2`.
2. Tap gives `,`; press and release gives `.`; press and slide left gives `'`.
3. Write 1'250 and 6' in a note.
4. System region Switzerland: tap `.`, both apostrophes in the popup.
5. 1'250, long press on minus gives −1'250, once more gives 1'250.
6. 1'250+3= shows no result chip (D-718), 1250+3= still shows 1253.
7. A field for phone numbers or amounts: the page opens as before. Such a field may itself refuse the apostrophe.

## Documentation

- `doc/books/AdaptKey-Spec.md`, L-07: the corners of the decimal separator key and the sign flip. The paragraph on D-718 stays.
- `doc/books/AdaptKey-Progress.md` and `doc/books/AdaptKey-History.md`: an entry when done.
- `doc/books/AdaptKey-Topics.md`: the row for D-717, written together with this plan.
- One version bump at the end, before the build. D-718 has none of its own yet (still 1.6.58), so this one covers both.
