# AdaptKey — Plan: Marking Learned Words That Are In Stock (D-691)

**Status: DONE — 2026-12-24 (D-691), checked by tests and by the user on the phone; section 6 (D-692) implemented 2026-12-25, checked by tests, not yet on the phone. Closed and moved to
done on the user's instruction, 2026-12-27. Requested by the user while handing in
their learned words for `dictionary-word-forms.md`.**

## 1. Problem

The Learned Words editor hinted at the stock dictionary only for the same spelling with other categories (D-639). Two cases
showed nothing:

- **The same entry.** The purge removes such rows after a dictionary update, but keeps those saved in the editor.
- **Another capitalisation** ("weg" beside the stock's "Weg"). In the user's export that was the largest group: 205 of 629.

The hint itself was plain text among plain text and easily overlooked.

## 2. Behaviour

| Case | List | Colour | Dialog |
|---|---|---|---|
| same spelling, same categories | `=` | green | can be forgotten without losing the word |
| same spelling, other categories | `!` | orange | names the stock categories |
| other capitalisation | `→ Weg` | orange | names the stock spelling and categories; the own spelling has precedence until forgotten |
| not in stock | nothing | | nothing |

- **Check boxes:** each category whose tick differs from the stock entry is orange and carries a "≠", so the mark does not
  depend on colour alone. It follows every tap.
- **Sorting:** a third order "In stock first" lists the four cases in the order of the table.
- Colours: `learned_word_stock_same` and `learned_word_stock_differs`, each for light and dark.

## 3. Implementation

- `dictionary/StockRelation.kt` decides the case; `LearnedWordsActivity` shows it.
- Three new texts in all 32 interface languages. The translations have not been checked by native speakers.
- Tests: `StockRelationTest`, `LearnedWordsActivityRoboTest`.

## 4. Automatic deletion

After every dictionary update the purge (D-639) deletes learned words the stock dictionary has as well. `StockPurgeRule` decides.
"Saved" means changed deliberately: saved in the editor, or the case changed by a double Shift.

| Learned word | normal | thorough |
|---|---|---|
| same spelling, never saved | deleted | deleted |
| same spelling, saved, same categories | deleted | deleted |
| same spelling, saved, other categories | kept | deleted |
| only the first letter's case differs, and the stock entry offers both cases anyway | deleted | deleted |
| only the first letter's case differs otherwise ("Vielleicht"), never saved | deleted | deleted |
| only the first letter's case differs otherwise, saved | kept | deleted |
| other capitals ("TK" beside "Tk") | kept | kept (since 1.6.28, by the user's decision; deleted before) |
| a name beside an ordinary stock word ("Fröhlich" beside "fröhlich") | kept | kept |

- **Setting:** "Remove stock duplicates thoroughly" in the dictionary settings (`d691_thorough_stock_cleanup`). The user's idea: hardly
  anybody looks at the learned words, so it is to be on by default.
- **Default:** off in 1.5.65, **on since 1.5.66** (`DEF_THOROUGH_STOCK_CLEANUP`, the XML default and the pin in
  `SettingsHierarchyRoboTest`). Android stores a switch only once it has been touched, so the user could keep it off by
  switching it on and off before the update.
- **Names** are only recognised by the category proper noun. A surname typed in a sentence is learned as a noun and goes, until it
  has been typed often enough again.
- An assistant that walks through the remaining ones was considered and rejected by the user.

## 5. Deliberately unchanged

- Words linked to a base form are still not listed on their own (D-404), so they show no mark either.

## 6. Case of the first letter (D-692 (Learned-Word Case Switch))

**Status: IMPLEMENTED — 2026-12-25, checked by tests, not yet on the phone.** Requested by the user, who keeps the thorough deletion
switched off and therefore corrects learned words by hand. They chose the automatism together with the button.

- `LearnedWordCasing.adapt` follows the ticked categories, `toggle` serves the button "Aa".
- **No reading as a noun or name:** small. **Nothing but that, except OTHER:** capital. **Both readings, or no category at all:**
  unchanged, since the keyboard offers both cases.
- **Outside German** a noun alone changes nothing, because only German capitalises its nouns.
- **Special spellings** ("TK", "iPhone") stay. So does a word whose lower-cased form would change (Turkish "I"), as the store would
  no longer find it.
- **The user has the last word:** after the button or typing in the field, categories no longer touch the spelling.
