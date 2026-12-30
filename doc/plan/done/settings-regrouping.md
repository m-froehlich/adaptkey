# AdaptKey — Plan: Settings Regrouping (D-714)

**Status: DONE in 1.6.55, the model details in 1.6.56 (2026-12-30); checked on the phone and closed by the user the same day.** Agreed with the user in the planning
chat of that day.

## Reason

The clipboard history (D-676 (Clipboard History + Pin)) had no fitting place, the page "Dictionary" held more than its name says, and the mini-LLM,
one of the largest features, was the last group of a long page.

## Order of the pages

1. Calibration
2. Languages & Dictionary (was "Dictionary"): input languages; learned and blocked words
3. Personal Data (new): logins and contacts; clipboard
4. Correction & Suggestions: correction while typing; suggestion bar; letter case
5. Mini-LLM (new)
6. Key Behaviour, Layout, Key Feedback, Backup & Diagnostics, Info & Privacy, as before

Keys and defaults of all settings are unchanged. Ten pages are the new upper limit in `SettingsHierarchyRoboTest`.

## Details

- "Keep as typed" and the emoji suggestions move from "Correction while typing" to the end of "Suggestion bar".
- The page "Mini-LLM" shows the language model with its introduction, the two switches and the statistics of the last 7 days.
- Downloading, importing and removing the model stays on `Tier3ModelActivity`, one level below: it is rarely needed, and the setup wizard uses that
  screen as a step. It shows the introduction there and when opened from the keyboard, but not behind the settings page, which has just shown it.
- The texts about the mini-LLM no longer mention "Tier 3" or "C-06", and name more languages than German for the word forms.
- The settings page speaks of "a few hundred MB" and names no model, so that it stays true after a change of the model. `Tier3ModelActivity` names it
  exactly, read from the header of the installed file, as the model itself would not know (it is a base model and cannot know its quantisation).
  The memory use is estimated there as the file size plus 40 %, and no longer stands in "Learn more".
- Since 1.6.57 no text of the app names an internal code such as "(K-01)" any more; `UiLocaleConsistencyTest` guards that. The string names and the
  books keep the relation.
- The app language stays on the info page, so that it is not mistaken for an input language.

## Device test

1. The start page: order, icons, "Mini-LLM" visible without scrolling.
2. The page "Mini-LLM" with and without a model; statistics after typing; both buttons.
3. The wizard's third step and a tap on "LLM" in the extra row without a model: both still show the introduction.
4. The search finds the clipboard history and the mini-LLM, with the right path.
