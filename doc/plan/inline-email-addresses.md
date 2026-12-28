# AdaptKey — Plan: E-Mail Addresses in Ordinary Text Fields (D-700)

**Status: OPEN — plan created 2026-12-28 (D-700). Implemented 2026-12-28 (1.6.30),
the device test is open.**

Origin: the user's observation that many fields expecting an e-mail address are not declared as one, so
autocorrect, learning, capitals and the space after a period all apply to the address.

Code is referenced by function name, all in
`app/src/main/kotlin/de/froehlichmedia/adaptkey/AdaptKeyService.kt` unless stated otherwise.

---

## 0. Short version

- In every ordinary text field, single-line or multi-line and at any position, an `@` typed directly behind
  an address character starts **address handling** for this one token: no autocorrect, no learning, no
  automatic capital, no automatic space.
- It ends at the first character that cannot belong to the domain.
- The word in front of the `@` is already covered, because the `@` keystroke itself commits it verbatim.
- At the start of a single-line field, damage done before the `@` is repaired: `Max. Mustermann@` becomes
  `max.mustermann@`.
- From the `@` on, the bar offers matching saved addresses, then the user's own frequent domains.
- The keyboard layout does not change, and there is no setting.

---

## 1. Findings

1. **The wanted behaviour exists, but only per field.** `commitVerbatimFieldFragment` commits without
   autocorrect, capitalisation or learning. It is reached through the condition
   `loginFieldKind != NONE || urlMode || noSuggestionsField`, repeated at each site.
2. **Starting after the `@` is too late.** `@` is a delimiter: `handlePunctuationDelimiter` runs
   `finalizeAndCommit`, which corrects and learns the word in front of it.
3. **Periods in the local part do damage earlier still.** After `max.`, Shift is armed and the next letter
   materialises the pending space, giving `Max. Mustermann`. `max` has gone through learning by then.
4. **There is one entry point for `@`.** The key itself and the long-press popup (`commitLongPressSymbol`)
   both reach `handlePunctuationDelimiter`.
5. **The chip works on the whole token.** `showCredentialSuggestions` reads back to the last whitespace, and
   accepting a `CREDENTIAL` chip replaces all of it.
6. **After `@`, the real e-mail field offers domains only.** A saved address whose domain is rare can
   therefore be missing even if its beginning has been typed.
7. **Contact addresses are loaded only when an e-mail field gets the focus** (`loadContactEmailsAsync`).
8. **Nothing records whether a capital was automatic or typed on purpose.** The repair needs this.

---

## 2. Settled calls

The trigger, its effect and the suggestions are the user's proposal of 2026-12-28. The rest are the
refinements from the discussion, accepted with "Plan schreiben".

| # | Question | Call |
|---|---|---|
| 1 | Start | `@` directly behind an address character. `@peter` after a space or at the start stays ordinary text |
| 2 | End | any character that cannot belong to a domain, not only whitespace |
| 3 | State | derived from the text before the caret, no stored mode |
| 4 | Local part | the `@` keystroke commits the word in front of it verbatim |
| 5 | Damage before the `@` | repaired at the start of a **single-line** field only (user call "Nur einzeilige Felder", 2026-12-28), never in the middle of a text |
| 6 | Bar | whole addresses first, then domains; also in real e-mail fields |
| 7 | Saving | a freely typed address is not saved; an accepted chip counts as before |
| 8 | Layout | no switch to the e-mail bottom row while typing |

---

## 3. Behaviour

### 3.1 When the caret is inside an address

Take the unbroken run of address characters before the caret. The caret is inside an address if the run
contains exactly one `@`, at least one character before it, and only domain characters after it.

- Address characters: letters, digits, `.`, `_`, `%`, `+`, `-` and `@`
- Domain characters: letters, digits, `.` and `-`

| Text before the caret | Inside |
|---|---|
| `max@` | yes |
| `Schreib an max@web.de` | yes |
| `max@web.de.` | yes, the period may continue the domain |
| `max@web.de,` | no |
| `(max@web.de)` | no |
| `@peter`, `Hallo @peter` | no |
| `a@b@c` | no |

### 3.2 Inside an address

- Fragments commit verbatim, and nothing is learned as a word or as context.
- A period adds no space, arms no Shift and shows no pending-space dot.
- No dictionary suggestions, correction preview or next-word predictions appear.
- Glide typing is off, as in an e-mail field.

### 3.3 Leaving the address

- The last fragment (`de`) is still verbatim. The character that ends the address behaves normally:
  `a@x.de,` owes a space before the next word, `max@web.de?` arms Shift.
- `max@web.de. ` arms Shift once the space has been typed.
- The address is no context for the next word: `previousWord` and `previousPreviousWord` are cleared at `@`.

### 3.4 Repair at the start of a single-line field

When `@` is typed, everything in the field so far is replaced by what was typed, provided that:

- the field is single-line (no `TYPE_TEXT_FLAG_MULTI_LINE`),
- it starts at the beginning of the field,
- it consists only of address characters and automatically inserted spaces,
- the document still matches what the keyboard wrote.

Autocorrections, automatic capitals and automatic spaces are undone, and so is the learning. A capital typed
on purpose stays.

| Typed | Shown before `@` | After `@` |
|---|---|---|
| `max.mustermann@` | `Max. Mustermann` | `max.mustermann@` |
| `max-peter@` | `Max-Peter` | `max-peter@` |
| `Danke` space `max@` | `Danke max` | `Danke max@` |

Multi-line fields are excluded because `Danke.max@web.de`, typed without a space at the start of a chat
message, looks exactly like a local part. Undeclared e-mail fields are normally single-line, chat fields mostly
multi-line.

There, and in the middle of a text, only the word directly before the `@` is protected. `Danke. max@web.de` keeps its
space, because in prose that space is right.

### 3.5 Suggestions

- Order: whole addresses starting with the typed text, most frequent first, then `local part@domain` for the
  user's domains. No duplicates, and not the text already typed.
- Sources as before: the credential store, plus contacts if that setting is on. Contacts are loaded at the
  first `@` in a field; the bar refreshes when they arrive.
- Nothing is offered in password or incognito fields, nor in fields that asked for no suggestions.
- Accepting a chip adds no trailing space, as in an e-mail field. In ordinary fields the acceptance is counted
  only if saving credentials is allowed.

---

## 4. Implementation

1. **`credential/EmailTokenPolicy.kt`** (new, pure): the rule of §3.1, whether an `@` starts an address, and
   whether a character continues it.
2. **State in the service:** one function answering "inside an address". While a token is composing it uses
   `tokenContextBefore` plus the composing text, so no extra editor read per letter. Otherwise it reads the
   text before the caret.
3. **Wire it in** where the field condition of §1.1 is evaluated. Check each site on its own:
   - `handlePunctuationDelimiter`: the verbatim path only if the character starts or continues the address;
     otherwise the ordinary path
   - `commitComposingToken`: verbatim for every fragment of an address, including the last one
   - `armShiftForNextWord`, `shouldMaterializeSpace`, the pending-space dot
   - `refreshSuggestions`, `showNextWordPredictions` and the chips for times and units
   - `glideFieldAllowed`, updated on entering and leaving an address, also by a caret move
   - **not** `reclaimPossible` and `reclaimSuppressedForFieldKind`: they protect against autofill, a
     different concern
4. **Address lead for §3.4** (new class, pure): records per field what was typed, what was committed, the
   automatic spaces and the `LearnRecord`s. It starts only in an empty single-line field and is dropped at the first
   typed whitespace, chip, glide word, foreign edit or caret move. Learning is undone with `unlearnWord`. A
   letter's automatic capital is recorded when the letter is inserted.
5. **`credential/CredentialRanking.kt`:** a function for the order of §3.5, used by both kinds of field.
6. **Books:** a new section in `doc/books/AdaptKey-Spec.md` beside E-01, a correction of P-02 (whole
   addresses after `@`), and History and Progress as usual.

No new strings, settings or backup changes.

**Order:** steps 1 to 3 first, they are useful alone. Then 5, then 4 as the riskiest part.

---

## 5. Tests

- **Unit:** `EmailTokenPolicy` with the table of §3.1, umlaut domains and empty input; the ranking with a
  rare domain, duplicates and an exact match; the address lead with every reason for dropping it.
- **Service (Robolectric, like `CasusServiceRoboTest`):**
  - `mfroehlich@web.de` is neither changed nor learned
  - the three rows of §3.4, including the learning that is taken back
  - no repair in a multi-line field
  - `@` from the key and from the popup
  - `a@x.de, b@y.de` and a sentence after an address
  - backspace over the `@`, and the caret moved back into an address
  - `@peter` behaves exactly as today
  - incognito and password fields show nothing
- **On the phone:** an undeclared e-mail field in a browser and in an app, an address inside a chat message,
  and typing speed.

---

## 6. Accepted limits

- In a multi-line field, or behind other text, `max.mustermann@` stays `Max. Mustermann@`.
- The repair needs an unbroken run: a backspace over a period, hyphen or digit already typed, or a caret move, ends it.
- After an address that ends a sentence (`max@web.de.`), the space must be typed.
- Before the `@` nothing indicates an address, so the bar shows ordinary suggestions until then.
- Editing the local part of a finished address is not recognised, because the `@` is behind the caret.
- `wort@wort` that is not an address, such as Spanish `tod@s`, is not corrected or learned either.
