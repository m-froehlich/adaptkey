# AdaptKey — Plan: Calculator Evaluation (D-674)

**Status: ABGESCHLOSSEN — Umsetzung + Geräteabnahme abgeschlossen (2026-12-22): die Runde 1.5.56/741
vom Nutzer geprüft — „Jetzt funktioniert es wunderbar. Bitte abschließen und den Plan nach done
verschieben." (die §13-Checkliste inklusive der Round-1-Nachbesserung, §14).**

Origin: user request (2026-12-21), from the feature-gap analysis Tier 3 entry "Calculator
evaluation (`=` computes)" (S–M): "Ziel: „=" auf der Rechner-Seite liefert ein Ergebnis
(AdaptKey-Stil: als CHIP, nicht silent eingefügt)". Refined over two chat days into the shape
below; the decisive user corrections are quoted where they bind.

## §1 Philosophy

- The calculator page (L-07) stays a pure input surface. Evaluation is a *suggested*, never a
  silent, result: the AdaptKey chip. The user's framing (2026-12-21): "Den echten Mehrwert
  dieses Planes sehe ich darin, mitten im Text einen kleinen Term zu schreiben, dessen Ergebnis
  man auch tippen will, das aber nicht muss, weil es per Chip vorgeschlagen wird."
- Not a calculator-app replacement; deliberately no revival of manual math-page paths
  (D-635 (Math Page Auto-Only Navigation) stays untouched).
- The term is the user's text and is never modified. The only mutation this plan ever performs
  is the chip-tapped result insertion (§6).

## §2 Trigger — one handler, everywhere

An explicit `=` tap is the only trigger; there is **no** implicit detection anywhere (a
chat-proposed prose-detection variant was rejected: ranges like "3-4"/"2012-2015" would fire
constantly, and no keyboard ships that).

Every commit of a bare `=` routes through one evaluation handler:

- the calculator page's `=` key — the plain tap and the popup's straight-up release (the popup
  pre-selects `=` by value; D-100/D-498 machinery),
- the letters page number row's `=` — the 0 key's LEFT corner hint (D-511 `NUMBER_LEFT_HINTS`,
  `KeyboardLayout.kt`), the slide that commits `=` verbatim today. This is what makes prose
  terms possible at all (the user's correction of 2026-12-22, which invalidated an earlier
  wrong claim that `=` exists only on page 1),
- any future path that commits the bare `=` character.

The popup's other glyphs (`→ ≈ ≙`, `EQUALS_ALTERNATIVES`) never trigger.

**The `=` always commits verbatim.** Nothing is withheld: the text after the tap is exactly
what the user typed, and the chip is purely additive on top of it. This deliberately supersedes
the plan sketch's earlier "chip instead of commit" idea (2026-12-22) — a literal `=` can never
be withheld, so "how do I type a literal `=`" has no edge case on any surface.

After finalising any pending compose token (the same finalize every TEXT-key commit performs),
the handler reads the text before the caret (`getTextBeforeCursor` — the `SignFlip` precedent)
and walks the term boundary (§3). The caret may sit anywhere; terms mid-text work.

## §3 Term boundary (backward walk)

From the caret backwards over term tokens only; the first character that is no token ends the
walk. Tokens:

- ASCII digits; the CalculatorLocale decimal separator (device locale, same resolver as the
  page's separators/currency);
- operators `+ − × ÷ / ^` — both minus forms (U+2212 from the calculator page, ASCII hyphen
  from the number row's 6-left hint), `+`/`/` ASCII, `× ÷` U+00D7/U+00F7, `^` ASCII (6-left
  hint; admitted as an operator by user decision 2026-12-22, §4);
- parentheses;
- `π`; `√` (prefix);
- superscript digits `⁰¹²³⁴⁵⁶⁷⁸⁹` (postfix powers; D-105 popups on the number row and the
  calculator page's ²/³ key hints both produce these);
- `%` (postfix, reachable on the number row's 5-right);
- `°` (postfix);
- spaces — but only *between* other tokens (a leading space ends the walk);
- function and angle words `sin cos tan log deg rad`: a letter run is a token sequence only if
  it **fully segments** into this vocabulary by greedy longest-match, lowercase, case-sensitive
  ("degsin30" → `deg` + `sin` + 30 — the calculator page's deg/rad keys commit their labels
  verbatim, so a leading `deg` glues onto the function word; plain exact-match would lose that
  case). Words that do not fully segment never match ("blog" rejects, "radar" rejects, the
  German "Rad" is capitalised and never matches).

The walk accepts a term only if it is non-empty and carries math intent: at least one operator,
function, `π`, `√`, or postfix. Otherwise no chip, no message: "42=", "Preis: 42=" and
"Blog 100 =" stay exactly as typed. The `=` itself is never part of a term, so the previous
result chains naturally: "12+34= 46×2=" evaluates "46×2".

## §4 Grammar and evaluation

Recursive descent, precedence low → high:

1. `+ −` (binary; both minus forms)
2. `× ÷ /` and implicit multiplication — juxtaposition of a completed value with `π`, `(`, `√`
   or a function call: `2π`, `3(4+5)`, `2√9`, `2sin30`
3. unary minus (`-2+3`, `2×-3`)
4. `^` — right-associative, binding **tighter** than unary minus: `-2^2 = -4`, `2^-3` legal
5. postfix `² ³ ⁿ % °` bind tightest; parentheses above all

- Functions: `sin cos tan` respect the angle mode (§ below), `log` is base-10. `ln` stays out
  (no key anywhere).
- Angle mode: a `deg`/`rad` token anywhere in the term sets the mode for every trig call in
  that term; the **last** such token wins; **absent a token the default is degrees** (the
  angle-unit key's own label, and the everyday expectation — "sin30=" is 0,5 with no extra
  tap). `°` postfix multiplies its operand by π/180 and marks it already-in-radians, so trig
  never re-converts it: sin(90°) = 1 in both modes.
- `%` postfix = ÷100 (the Gboard/Samsung convention). Deliberately **not** the additive
  "200+10%=220" reading — documented.
- Numbers: ASCII digits plus the locale decimal separator only. Thousands separators and
  currency glyphs are not tokens; they end the walk, so their terms simply don't evaluate.
- IEEE double arithmetic is sufficient for this scale; ÷0 → Infinity, 0/0 → NaN, overflow →
  Infinity (all §6 error chip). Results format as ASCII hyphen-minus for negatives (never
  U+2212 in output — field-safe).

## §5 Result formatting

- Decimal separator from CalculatorLocale (German "12,5", US "12.5").
- Integer results print without fraction — "46", never "46,0".
- Round to 12 significant digits, then strip trailing zeros and float noise: 0.1+0.2 → 0.3
  (DE: 0,3). No BigDecimal engine; double + decimal-string rounding suffices.
- No scientific notation this round; magnitudes beyond plain-decimal printing are rounded
  (documented limit). Infinities/NaN never reach the formatter (§6).

## §6 Chip UX — additive, whitespace-tolerant

Suggestion-bar takeover chip on the established chip mechanics (B-03/D-657 style). One chip at
a time; a fresh `=` evaluation replaces whatever chip is alive (even if the new term produces
no chip).

**Tap** inserts the result at the caret — after the `=` and after any whitespace the user
typed behind it. Spacing rule:

- whitespace already sits between `=` and caret → insert nothing extra
  ("12+34= " → "12+34= 46"),
- else whitespace sat before the `=` → insert one space ("12+34 =" → "12 + 34 = 46" style:
  "12+34 = 46"),
- else insert nothing ("12+34=" → "12+34=46").

Typed spaces are never touched or collapsed ("12+34 =  " → "12+34 =  46"). The chip label
previews the exact insertion, mirroring this rule ("=46", "= 46", "=  46").

**Lifetime** (explicit user requirement 2026-12-22: "Ein nach dem = getipptes Leerzeichen
bleibt und beendet nicht die Termberechnung … wenn ich Gleich, Space, Space tippe und dann
Backspace, Backspace bleiben die Ergebnischips auch"): the chip is anchored to the `=` that
triggered it and stays alive while the caret sits in the whitespace run behind that `=`. It
survives:

- spaces typed after the `=` (they remain in the text, are ignored by the computation, and the
  result is appended behind them),
- backspaces that only remove that trailing whitespace.

It dies when:

- a non-whitespace character is typed or committed behind the `=` (the user moved on),
- a backspace removes the `=` itself or reaches into the term,
- the caret leaves the anchor zone (selection change),
- the field/editor context changes,
- a new `=` fires (§ above — replacement, not stacking).

After a tap the chip is consumed; the result is plain text, deletable by ordinary backspace.

**Error case** (user decision 2026-12-22: "Fehler-Chip mit Meldung"): a parseable term whose
evaluation is ÷0, Infinity or NaN shows the chip with a short localized message instead of a
result — exactly ONE new string (final wording at implementation, e.g. "Nicht berechenbar" /
"Can't compute this"; shipped as `d674_calc_not_computable`); the chip is informational, a tap
dismisses it. An **unparseable** term is not an error: no chip, no message, the `=` simply
stays verbatim (§2).

Implementation note (2026-12-22, the one deliberate narrowing of this plan's wording): the
chip is field-gated like every other content chip — login/URL/no-suggestions fields and
password fields keep the bare verbatim `=` and never show the chip (D-650's hygiene; the
plan's earlier literal "any field" referred to prose vs. numeric fields, never to overriding
the password-field concept). Documented in History §705.

## §7 Undo and learning

- Deliberately decoupled from A-07 (Post-Commit Autocorrect Undo): the `=` commit and the chip
  insertion are verbatim, correct nothing, learn nothing, and arm no undo window — ordinary
  backspace removes inserted characters one by one. No D-348 interplay.
- Learning lockout (explicit user requirement): nothing from terms or results ever reaches the
  dictionary, the touch model or next-word state — result insertion uses a verbatim path.
  Additionally the six lowercase function tokens (`sin cos tan log deg rad`) never learn
  anywhere; the set check is cheap, and the losses ("rad", "log" as ordinary words) are
  negligible. "Rad" capitalised is unaffected.
- Incognito (D-669 (Incognito Flag Compliance + Manual Incognito Toggle)): no interplay — the
  handler reads only the field's own text and both commits learn nothing, so flagged fields
  evaluate normally, exactly like the D-657 time chips.

## §8 Explicitly out of scope

- No variables, memory (M+/MR), ANS; no factorial, `ln`, log bases.
- No scientific notation in input or output (this round).
- No currency glyphs or thousands separators inside terms (they end the walk — "1.000+5" in DE
  evaluates "000+5"; explicit tap, non-destructive, accepted edge).
- ASCII `*` and `&` stay literal (code contexts); `^` is the one newly admitted operator.
- No implicit detection (§2); no settings toggle; D-635 untouched; no new keys, no layout
  change, no feature tip in round one (the chip is self-demonstrating — it appears exactly when
  someone deliberately types `=`; can be added later on feedback).
- With C-09 (number row) off, prose has no `=` and the feature is silently absent there; the
  calculator page still evaluates. Documented dependency, accepted by the user ("ohne die
  Zahlenreihe gibt das gesamte Feature keinen Sinn").

## §9 Strings

Exactly one new string (§6 error chip) → the routine 32-locale pass; `UiLocaleConsistencyTest`
pins it. Everything else is locale-neutral symbols or CalculatorLocale-driven.

## §10 Tests

- Parser unit tests: precedence matrix (`-2^2 = -4`, `2^-3`, `2π^2`, `2(3+4)`, `√9+√16`,
  `5²`, `2⁵` superscript run, `50%`, `90°`, `sin30 = 0.5` (default deg), `sin30rad`,
  `sin(π/2)` with rad token, deg/rad last-wins, ° mode-independence); both minus forms; locale
  separators DE ("12,5") / US ("12.5"); rejection cases (thousands separator, currency, `*`,
  `&`, uppercase "SIN30", "Rad", "blog", "radar", "tangent", "logic").
- Boundary-walk tests: "x=12+34" → term "12+34" (equations complete themselves:
  "x=12+34=46"); "12:30" → "30", no intent, no chip; "(12+34)" with caret after the closing
  paren → chip 46; spaces inside the term; intent rule ("42=", "Blog 100 =").
- Formatting tests: rounding to 12 significant digits, trailing-zero strip, integer/fraction,
  DE/US separators, ASCII minus in negatives.
- Chip-lifetime tests per §6: survival across spaces and whitespace-only backspaces; death on
  non-whitespace input, backspace past the `=`, caret move, field change; replacement by a
  fresh `=`; spacing rule of the insertion in all four whitespace combinations.
- Service-level pins: `=` commits verbatim on all three trigger paths; A-07 never arms; the
  learning lockout incl. the six tokens; one-chip-at-a-time.
- `UiLocaleConsistencyTest` for the new string in all 32 locale files.

## §11 Docs and booking

- Topics: D-674 row booked together with this plan's intro commit; next free number → D-675.
- Spec: L-07 (Calculator Layer) addendum — the handler, grammar summary, formatting, chip UX
  and lifetime, error chip, learning lockout, out-of-scope list; cross-reference from L-06
  (number row) where the 0-left `=` hint is documented, since that path is what carries the
  feature into prose fields.
- History § and Progress entries at implementation rounds, per the usual rhythm.

## §12 Size

S–M as estimated in the gap analysis; the agreed design (no field gates, one handler, additive
chip, one string) keeps it at the low end: parser + boundary walk + handler + chip reuse +
format + tests. One to two rounds with device confirmation.

## §13 Device acceptance checklist

- Letters field: "12+34=" → chip "=46" → tap → "12+34=46"; "12 + 34 =" → tap →
  "12 + 34 = 46"; "Blog 100 =" → no chip; "42=" → no chip; "x=12+34=" → tap → "x=12+34=46".
- Whitespace/backspace survival: "12+34=" ␣ ␣ → chip alive; ⌫ ⌫ → chip alive; tap →
  "12+34=46"; again with the spaces kept: tap appends behind them ("12+34=  46"); ⌫ past the
  `=` → chip gone; typing "5" after the `=` → chip gone.
- Error chip: "5/0=" → message chip, tap dismisses, text untouched.
- Calculator page: "sin30=" → 0,5; "sin90°=" → 1 in deg AND rad mode; "deg" typed first:
  "degsin30=" → 0,5 (segmentation); "2^10=" → 1024; "0,1+0,2=" → 0,3 (DE separator);
  "(12+34)" caret behind the closing paren → 46.
- Chaining: "12+34= 46×2=" → chip 92.
- Number row off (C-09): letters page has no `=` (no feature, no chip), calculator page
  unaffected.
- 32-locale spot check of the error string.

## §14 Round 1 (device, 2026-12-22)

"Eingebettet funktioniert es noch nicht. Roh, geht es." — the device log confirmed both halves:
the raw case armed and its chip tap committed " 28" (caret 9→12: mirror space plus result — the
whole arm → render → tap → insert chain works on device), while "Das ist 15 + 13 =" never armed.
Root cause: the boundary walk REJECTED the whole term when a letter run failed to segment
(return null instead of break), so every term embedded behind prose never reached its digits
("Blog 100=" had passed by coincidence — its intended outcome happened to equal the broken one).
Fixed: a non-segmenting run now ENDS the walk (reset to the run's right edge) and the collected
term stays — "Das ist 15 + 13=" walks down to "15 + 13". Accepted edge, now test-pinned: a
sentence word that IS in the vocabulary ("Das tan 30=") stays part of the term, firing only
behind an explicit `=` tap. MathTermTest +3; suite 2.715 green; same unpublished 1.5.56 slot,
no second bump.
