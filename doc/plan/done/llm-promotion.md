# AdaptKey: Plan: Telling Existing Users about the Mini-LLM (D-725)

**Status: DONE. Agreed with the user on 2027-01-01, built in 1.6.68, accepted and closed by the user the same day. The release notes
(section 6, step 5) are written with the next release.**

## 1. Why

Whoever set AdaptKey up before the mini-LLM became useful has finished the setup wizard and never hears of it again:
proofreading (D-673 (Proofread Panel)), word forms that fit the sentence (D-694 (LLM Integration)) and the brake for
autocorrect (D-697 (LLM in Further Languages)). This includes the users of the old SmolLM model: the first start after the
change of model deletes their file (`AdaptKeyService.reconcileLegacyModelFiles`) and only writes that to the diagnostic log.

A card in "Try it out" explains the offer. As hardly anybody opens the app after the setup, a single tip in the suggestion
bar leads there.

## 2. Who sees it

Card and tip share one condition. All of these must hold:

1. The setup wizard is over (`OnboardingStore`), and AdaptKey is the current keyboard.
2. No model is installed (`Tier3ModelStorage.isModelInstalled`).
3. The promotion has not ended, see below.
4. The mini-LLM does something for the active language: it can be proofread, or its rules have a `caseProbe()` or an
   `llmBrakeLead()`. At the moment that excludes Estonian, Swahili and Uzbek. Not being shown for that reason does not
   end the promotion, so it can still appear after a change of language.

The promotion ends for good, stored in one flag, when

- the user closes the card with ✕,
- a model is installed, no matter how. The flag is also set if the service finds a model at its start, so removing the
  model later does not bring the card back,
- the setup wizard ends from this version on, after its last step or with ✕: that user has just decided.

Opening the model page does not end it, because the user may return without a model.

The flag belongs in the default preferences next to those of `OnboardingStore`. It is no setting: it goes into
`NON_SETTINGS_KEYS` and `EXPORT_EXCLUDED_KEYS` of `SettingsStore`. A phone restored from a backup therefore shows the
card, which is right, as the backup does not contain the model.

## 3. The card in "Try it out"

It takes the place of the line "AdaptKey is active", with the existing button and the existing ✕ of `TryItOutView`. The
steps for enabling AdaptKey and the wizard keep precedence. ✕ needs its own content description here, as the present one
says "End setup".

The text consists of a title and only those sentences that are true for the active language:

| Part | Condition | German | English |
|---|---|---|---|
| Title | can be proofread | ✨ Neu: Korrekturlesen, komplett offline | ✨ New: proofreading, completely offline |
| Title | otherwise | ✨ Neu: Das Mini-LLM hilft beim Tippen | ✨ New: the mini-LLM helps you type |
| Proofreading | can be proofread | Das Mini-LLM prüft auf Wunsch deinen ganzen Text 📝. | The mini-LLM checks your whole text whenever you ask 📝. |
| Word forms | `caseProbe()` | Beim Tippen findet es die passende Wortform. | While you type, it finds the fitting word form. |
| Brake | `llmBrakeLead()` | Es bremst falsche Autokorrekturen. | It holds back wrong autocorrections. |
| Privacy | always | Dein Text verlässt nie das Gerät. | Your text never leaves the device. |
| Button | always | Jetzt einrichten | Set up now |

- **The size of the model is deliberately not mentioned** (user, 2027-01-01): it does not matter here, and the model page
  states it before anything is downloaded.
- 📝 is the icon of the proofreading button in the extra row, so that the user recognizes the button (user, 2027-01-01).
- The button opens `Tier3ModelActivity` with its introduction.
- The tab opens the keyboard at once, so the card must leave room for the field on a small phone in portrait. Measured at 360 dp
  of width, the field had next to none left, so the card uses smaller text and hides the box for the field type meanwhile.
- `refresh()` already runs on resume and on regained window focus. So the card disappears by itself after an import.

## 4. The tip in the suggestion bar

- New `FeatureTipId.LLM_PROMOTION`, shown once, stored like every tip in `FeatureTipStore`.
- It has no triggering event, so `GestureTipQueue` serves it, ahead of the gesture tips, if the condition of section 2
  holds. The queue's pacing stays: tenth word, one tip per session. The condition is checked when the tip is due, not
  at the start of the session.
- Text if the active language can be proofread: "✨ Neu: AdaptKey kann jetzt Korrektur lesen. Tippen für mehr." /
  "✨ New: AdaptKey can proofread now. Tap for more." Otherwise: "✨ Neu: Das Mini-LLM hilft beim Tippen. Tippen für mehr." /
  "✨ New: the mini-LLM helps you type. Tap for more."
- **New behaviour:** a tap on this tip dismisses it and opens `SettingsActivity` on the "Try it out" tab. All other tips
  are still only dismissed. An activity that is already open may show the setup tab, so the intent has to ask for the
  tab explicitly, as the counterpart of `EXTRA_SHOW_SETUP`.
- Dismissing or missing the tip does not end the promotion; the card stays.

## 5. The model page

A tap on 📝 without a model opens `Tier3ModelActivity`, whose introduction `c06_model_intro` does not say that proofreading
needs the model. It gets one more sentence at the start, shown only if the active language can be proofread: "Zum
Korrekturlesen braucht AdaptKey das Mini-LLM." / "AdaptKey needs the mini-LLM for proofreading." The sentence is its own string.

## 6. Implementation

1. One place that says what the mini-LLM can do for a language, used by card, tip and model page. Whether a language can
   be proofread is so far only known to `AdaptKeyService.proofreadLanguage()`, by the file `assets/proofread/<code>.tsv`;
   the file check moves out of the service.
2. The condition of section 2 as a pure class that JVM tests can check, and its flag.
3. Card, tip, model page.
4. All new strings in all 33 string files.
5. Proofreading comes first in the release notes of the next release.

## 7. Tests

- The condition: each of its parts alone, each way of ending, a model removed again, Estonian.
- The card's text: German (all sentences), English (no word forms), Bosnian (proofreading only), Serbian (no proofreading).
- `GestureTipQueue`: the promotion comes first, is skipped if the condition does not hold, and the gesture tips then follow
  as before.
- `TryItOutView`: precedence of setup and wizard, ✕, button, disappearance after an import.
- `SettingsStore`: the flag is neither exported nor does it reload the settings.
- On the phone: card with open keyboard, tip and its tap, also with the app already open on the setup tab.

## 8. Not part of this

- A separate text for former SmolLM users. They see the normal card.
- A notification: the app has none, and a keyboard should not start with advertising.
