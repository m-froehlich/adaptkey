# AdaptKey — Plan: Marking Learned Words That Are In Stock (D-691)

**Status: IMPLEMENTED — 2026-12-24 (D-691), checked by tests, not yet on the phone. Requested by the user while handing in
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

After every dictionary update the purge (D-639) deletes learned words with exactly the stock's spelling. Until now it kept every
word that had ever been saved in the editor. The user wishes exact matches to go, so it now deletes those too when their
categories are the same.

| Learned word | after a dictionary update |
|---|---|
| same spelling, never saved in the editor | deleted, whatever its categories |
| same spelling, saved in the editor, same categories | deleted (new) |
| same spelling, saved in the editor, other categories | kept |
| other capitalisation | kept |

An assistant that walks through the remaining ones was considered and rejected by the user.

## 5. Deliberately unchanged

- Words linked to a base form are still not listed on their own (D-404), so they show no mark either.
