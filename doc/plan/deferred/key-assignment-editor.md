# AdaptKey — Plan: Editor for the Long-Press Characters (D-730)

**Status: DEFERRED 2027-01-01 by the user. The design was discussed the same day; nothing has been built.**

Theme: **D-730 (Key Assignment Editor)**. Origin: GitHub issue 41 (<https://github.com/m-froehlich/adaptkey/issues/41>), "customizable
key mappings". Code is named by function here, not by line.

**Why deferred:** it will not be part of the next release. The brackets added with D-727 and D-728 may already cover the need. The
user wants to show them to the author of the issue first and to find out whether anything beyond this plan is missing.
**Taken up again** when that is settled.

---

## 1. Goal

Users put the special characters they like where they like them: on the corners and in the long-press popups of the keys. Someone who
wants all brackets as a direct long press can clear the keys of other characters first and then spread the brackets.

The characters a language needs are never lost by this.

## 2. Starting point

**What a key has** (`KeyboardLayout.letterKey`): a right corner (typed by a plain long press), a left corner (typed by it if there is
no right one) and further characters in the popup.

**Where the characters come from:**

| Source | Content |
|---|---|
| `DEFAULT_LETTER_HINTS`, `BASE_HINT_EXTRAS` | general right corners and popup extras |
| `BASE_LEFT_CORNERS`, `LEFT_CORNER_EXTRAS` | left corners and the brackets |
| `CARET_SLOT_LEFT_CORNER` | `^` on the key below the 6, so bound to the place, not to the letter |
| `hints.tsv` of the language pack | language letters **and** ordinary special characters |
| `numberKey` | the number row |

`LetterHints.unionMerge` joins the general set with that of the language.

**How much room there is** (all `hints.tsv` evaluated on 2027-01-01):

| | Keys |
|---|---|
| Letter keys with a language letter in at least one language | 18 of 26: a c d e g i j k l n o r s t u w y z |
| Letter keys without one in any language | 8: b f h m p q v x |
| Taken in German | a o u s, and the general `ñ` on n |

The first language letter is always the right corner, further ones are in the popup. No pack claims a left corner, and the number row
has no language letters at all.

## 3. Decisions

1. **Every special character that is no language letter can be moved and removed** (user). A first proposal that only allowed
   adding characters was dropped: without clearing there is hardly any room.
2. **Language letters keep their places** and can be neither removed nor moved (user).
3. **Precedence instead of a lock** (proposal, agreed). The user may assign any place. Where the active language claims the right
   corner, its letter wins and the user's character moves into the popup. A lock over all languages would block the right corner of j
   and k in German only because French and Latvian need them. `unionMerge` does the same today: in French `é` has the corner of e and
   `€` is in the popup.
4. **A visual editor, no import or export of files** (proposal, agreed). A file format would have to be kept stable for good and would
   help few users. The assignments are part of the normal backup.

## 4. Rules

- One set of assignments for all languages, bound to the letter and not to the position. `^`, which is bound to the position, needs a
  rule: proposed is that it stays there until the user changes the left corner of that key.
- An assigned place replaces the general character **and** the ordinary special character of the pack at that place. Otherwise the
  packs' own `§`, `‰` or `¤` would reappear after clearing.
- Result per key: the language letters first, then the user's characters, then whatever of the defaults has not been changed. No
  character twice on one key.
- Without a right corner a plain long press types the left one, as today.
- Only deviations from the default are stored. Untouched keys thus still get improvements of later versions.
- A removed character is still on the special characters pages, which this plan does not touch. Before building, check that this is true
  for each of them, and have the editor name those for which it is not.

### Language letters need a list of their own
Unicode cannot decide it: `π`, `ƒ`, `kr`, `Ft` and `zł` consist of letters as well, but are no language letters, while `gʻ` and `oʻ`
contain a sign. So a fixed list in the code, and a test that puts every entry of every pack into one of the two groups.

To be decided there:
- **`ñ`** comes from the general set. The Spanish and the Tagalog pack do not list it themselves, so it must count as a language letter
  there, or clearing takes it away from them.
- The letters in the general popups (`æ å à` on a, `é è ê ë` on e, `Ø` on o) are an extra for writing foreign words. Proposed: removable
  where the active language does not use them.
- `º` and `ª` in Spanish, Italian and Portuguese. Proposed: ordinary special characters.

### Scope
- Latin layouts (QWERTZ, QWERTY, AZERTY): letter keys and number row.
- Greek, Russian, Ukrainian, Serbian and Azerbaijani: at first only the number row. Their letter keys are built in another way
  (Greek accents, an own set for Azerbaijani).
- Not: the tap on a key, the bottom row, the special characters pages, the rows for web and e-mail addresses.

## 5. The editor

- A page in the settings showing the real keyboard in the layout of the active language, with a switch to the other installed ones.
- A tap on a key opens its places: left corner, right corner, popup in order. Language letters are shown there but cannot be changed.
- If a language letter takes the corner, the editor says so and shows the user's character in the popup.
- A character is typed or pasted. Limit as in `LetterHints`: at most 2 characters per place, none of its separators. As `;`, `=` and `,`
  are separators, the store needs another format than `hints.tsv`, so that these can be assigned too.
- "Remove all special characters" makes room, "Reset" exists per key and for everything. Both for everything ask first.
- An upper limit for the popup, so that it fits the screen. Today's widest letter popup has 7 cells (p).

## 6. Risks

- The popup geometry (centring, the sides of the brackets, moving at the screen edge) was tuned for known sets of characters. Free
  sets need tests at both edges, on narrow phones and on tablets.
- The number row is shared by all layouts and also feeds the digit block of wide keyboards (`WideKeyLayout`).
- Support: a screenshot no longer shows the standard assignment. The diagnostics should say that assignments were changed.

## 7. Before building

1. Answer from the author of the issue: are the brackets enough, and if not, which characters are wanted where?
2. Count the language letters again, as packs may have been added.
3. Decide the open points of section 4.

**Effort:** clearly more than D-729 (Code Mode, `code-mode.md`). The merging is small, the editor and its tests are the bulk.
Neither plan depends on the other.
