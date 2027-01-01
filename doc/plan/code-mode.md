# AdaptKey — Plan: Code Mode and the Mode Button (D-729)

**Status: OPEN — agreed with the user on 2027-01-01, not started. Nothing has been built.**

Theme: **D-729 (Code Mode)**. Origin: GitHub issue 41 (<https://github.com/m-froehlich/adaptkey/issues/41>), which asks for a
"coding / terminal mode", and the user's own frequent need to put a piece of code into ordinary text.
Code is named by function here, not by line.

---

## 0. Short version

- A **code mode** types exactly what is tapped: no autocorrect, no automatic capitals, no suggestions, no automatic spaces, no
  learning, no glide typing.
- It comes in two forms: **for now** (this field only) and **for this app** (remembered until switched off).
- A new **mode button 🎭** in the extra row opens a menu with incognito, code mode and code mode for this app. It replaces the
  incognito button.
- While the mode is on, a `</>` button at the left of the suggestion bar switches it off for the field.
- The list of remembered apps stays on the device and is in **no backup**.

## 1. Starting point

1. **Autocorrect and capitals can only be switched off globally** (D-353, D-500). Incognito (D-669) stops learning, but not
   correcting.
2. **Typing verbatim already exists.** `urlMode`, `noSuggestionsField` and the login fields short-circuit `commitComposingToken`
   into `commitVerbatimFieldFragment`, empty the suggestion bar, and are part of `learningSuppressed`, `glideFieldAllowed` and
   `reclaimSuppressedForFieldKind`. The same condition is spelled out at many places in `AdaptKeyService`.
3. **The app cannot tell by itself.** `TYPE_TEXT_FLAG_NO_SUGGESTIONS` is no usable signal: Google Keep sets it on its note text
   (D-303), which is why it only counts in AdaptKey's own fields. Hence a manual switch, as the issue asks for.
4. **The two places for the controls exist** since D-713: `ExtraRowMenuView` (a menu over the keyboard) and `FieldModeButton`
   (a mode switch at the left of the suggestion bar).

## 2. Decisions

| | Decision | By |
|---|---|---|
| 1 | One collecting button for the modes, with a menu like that of the three dots | user |
| 2 | Three entries: incognito, code mode, code mode for this app. Embedding a bit of code must not make the app remembered | user |
| 3 | Icon 🎭, in colour. Code mode is shown by a monochrome `</>` | user |
| 4 | "Code mode for this app" is shown as `</>` **with** a lock, in the menu as well. A lock alone is misleading | user |
| 5 | The button moves to the right side beside the three dots: mode switches on the right, functions on the left | user |
| 6 | The remembered apps are not part of the backup | user |
| 7 | "For now" ends when the field changes | proposal, agreed |
| 8 | The `</>` button in the suggestion bar is the quick way out | proposal, agreed |

## 3. The mode button

Order of the extra row: left 😊 📝 📋, right 〰 LLM 🎭 ⋮. Technically `menuButton, modeButton, llmToggleButton, glideToggleButton`
in `endButtons`, as that list runs from the right edge inwards.

| State | Sign on the button | Background |
|---|---|---|
| Nothing active | 🎭 | normal |
| Incognito, also together with code mode | 🕵️ | active |
| Code mode | `</>` | active |
| Code mode, app remembered | `</>` with a small lock | active |

- Incognito wins because it is the privacy statement; code mode still shows in the suggestion bar.
- `</>` is text in the button's text colour, like the LLM button. The lock must be drawn in the same colour: 🔒 is a coloured emoji.
  Use one drawing for the button, the menu line and `FieldModeButton`.
- `contentDescription` names the button and the active modes.

The menu uses `ExtraRowMenuView` unchanged in behaviour; its `Item` needs a sign that may be drawn instead of a text. The lines:

1. 🕵️ Incognito mode — the present toggle, `toggleIncognitoFromExtraRow`
2. `</>` Code mode — checked while the mode is in effect
3. `</>` with lock, Code mode for this app — checked while the app is remembered

Incognito thereby takes one tap more than today. Its pinned extra row (D-669) stays: the menu is then the only off-switch.

## 4. Behaviour

### State
A pure `CodeModePolicy`, built like `IncognitoPolicy` and tested without Android:

- `manualOn`: switched on for now
- `appRemembered`: the package of the field is in the list
- `fieldOverrideOff`: switched off in this field although the app is remembered
- `effective = manualOn || (appRemembered && !fieldOverrideOff)`

| Action | Result |
|---|---|
| "Code mode" while off | `manualOn`, or in a remembered app the override is lifted |
| "Code mode" or the button in the bar while on | off in this field; a remembered app stays remembered |
| "Code mode for this app" while not remembered | remembered, and on at once |
| "Code mode for this app" while remembered | forgotten, and off at once |
| Another field | `manualOn` and `fieldOverrideOff` are dropped, `appRemembered` is read anew |

**What counts as another field:** `onStartInput` with `restarting = false`. Some apps report the same field again that way. If
package and a real `fieldId` (greater than 0) are the same, the state is kept. Fields without an id, as in browsers, cannot be told
apart; there the mode ends, which is the harmless direction. Hiding and showing the keyboard in the same field keeps it.

### What is switched off
Everything that changes, adds or offers something the user has not typed:

- autocorrect, token repair, splitting and joining of words, restored acronyms
- automatic capitals, including the pre-armed Shift; a Shift tapped by hand works as always
- word suggestions, next-word prediction, snippets, time, calculator and emoji chips, and the mini-LLM
- spaces added automatically, the full stop from a double space
- learning of words, word pairs and rejected words
- glide typing, and taking up a word again when the caret moves into it
- the proofreading button

**What stays:** the normal bottom row (not that of web addresses), all long-press popups, the clipboard with its button, cursor
control, and the learning of touch zones, as it records fingers and not text.

### Switching in the middle of a word
The word being typed is committed as it stands, without correction, before the mode changes in either direction.

### Precedence
Password, login and web address fields keep their own behaviour; code mode adds nothing there and its two menu lines are left out.
In AdaptKey's own fields the line for the app is left out.

### Known limits
- In a browser the app is remembered as a whole, not the single website.
- After the mode has ended, code already written is ordinary text again. Editing inside it can trigger a correction, and
  proofreading reads it too.

## 5. The remembered apps

- Only package names, no times and no counts.
- **Not in the shared preferences.** `android:allowBackup` is `true` and there are no backup rules, so Android's own backup and
  the transfer to a new phone would take them along, even if `EXPORT_EXCLUDED_KEYS` keeps them out of AdaptKey's backup file. A small
  file under `noBackupFilesDir` is in neither.
- Loaded once and kept in memory; `onStartInput` must not read a file.
- A row on the personal data page forgets all apps at once and shows their number. No list with app names: resolving them would need
  package visibility in the manifest. A single app is removed in its own menu.
- An app is only remembered by the tap on the menu line, never on a guess.

## 6. Steps

1. **One term for verbatim fields.** Gather the repeated condition `loginFieldKind != NONE || urlMode || noSuggestionsField` in one
   property and add code mode there. Check every place on its own: some deliberately use a narrower condition (see the comments at
   `isPasswordField`). No change in behaviour yet.
2. `CodeModePolicy` and the store of the remembered apps, with tests.
3. Wiring in the service: field change, switching, committing the open word.
4. Mode button, menu, `</>` button in the suggestion bar, the drawn lock.
5. Row to forget the apps, feature catalog, feature tip, texts in all languages of the app. The texts that describe incognito as a
   button of the extra row (`d89_f26_desc`, `d89_f50_desc`) must follow the move.
6. Spec (§14 R-01, the incognito section, a new section for code mode), history and progress.

## 7. Tests

- `CodeModePolicy`: every row of the tables in section 4.
- Service (Robolectric): a misspelt word, a sentence start and a double space stay as typed; nothing is learned; the mode ends with
  the field and survives a restart of the same field; a remembered app starts with it; switching in the middle of a word.
- Ordinary fields, URL, e-mail and password fields behave as before (step 1).
- The list appears neither in the exported backup nor in the shared preferences.
- `ExtraRowMenuRoboTest`: the lines and their check marks, the sign on the button in all states.

**On the phone:**
- How a terminal app such as Termux declares its field. If it arrives as a password field, it types verbatim already and the menu
  lines would be missing just where they are expected; the rule in "Precedence" then needs an exception.
- A messenger after sending, a browser, Google Keep: does the mode stay as long as it should?
- 🎭 at the button's size, in the light and the dark skin; the row with all buttons on a narrow phone.

## 8. Not part of this plan

- **Own key assignments:** `key-assignment-editor.md` (D-730).
- **A connection to an Ollama server**, the third wish of the issue: **declined by the user on 2027-01-01.** Even through a
  companion app, what is typed would leave the device, and that is exactly what AdaptKey promises never happens. Such an interface
  would also be a target for a malicious app that docks on and reads everything.
