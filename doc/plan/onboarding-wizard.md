# AdaptKey — Plan: Onboarding Wizard (D-672)

**Status: OPEN — created 2026-12-22, checked against the code and rewritten 2026-12-28. Both stages are built: the wizard
(1.6.25 to 1.6.27) and the headings within the long settings pages (1.6.29). Open: the device test. The accordion that was
planned here is dropped (§7). The two-tab shell, `try-it-out-field.md` (D-671 (Try-It-Out Field)), is in place since
1.6.20.**

Two principles from the planning chats of 2026-12-21/22 remain: no parallel onboarding UI (the wizard walks through the
real settings screens), and no gating (the wizard is guidance, never a lock).

## 0. What changed on 2026-12-28

| Before | Now | Why |
|---|---|---|
| Four steps | Three | `CalibrationActivity` already asks for typing style and typing speed on one screen; the Kalibrierung page only links to it. The re-bundling of settings is dropped. |
| Typing style first | Language first | The calibration screen previews the layout of the active language, so the user should see their own. Not a matter of correctness: `OffsetModel.fillMissingSeedStats` seeds letters of a layout added later. |
| Wizard inside an accordion | No accordion | All three steps are activities of their own, nothing expands inline; further reasons in §7. |
| Residual card above the keyboard in any app | Card on the Ausprobieren tab | Since 1.6.21 that tab opens the keyboard at once, so the first keyboard open is normally there. |
| Start tab depends on the wizard | Always Ausprobieren | The card sits there. The gear button and deep links keep opening Einrichten. |
| Weiter, Überspringen and an undefined X | Weiter and X | Weiter and Überspringen did the same thing. |

## Stage 1: the wizard

### 1. Entry: the card on Ausprobieren

- Shown when `KeyboardSetup` is `DONE` and the wizard is not finished. Before that, the existing activation card is shown.
- Not started yet: a short welcome with the offline promise (no internet permission, nothing leaves the phone) and the
  button "Einrichten". This replaces the long welcome text of the old introduction. The full feature list stays in the
  feature overview.
- Started and paused: "Einrichtung fortsetzen · Schritt n/3" with the button "Weiter", opening the last open step.
- The X on the card finishes the wizard for good.
- The card must leave the field usable while the keyboard is open, so the text is two sentences at most.

### 2. The three steps

1. **Sprache** — `LanguagePacksActivity`, with the suggested language highlighted (`SuggestedLanguages`,
   `EXTRA_HIGHLIGHT_LANGUAGE_CODE`, as the old introduction does).
2. **Tippen** — `CalibrationActivity`: typing style and speed profile. Its own exit buttons are hidden in wizard mode.
3. **Mini-LLM** — `Tier3ModelActivity`.

Download and import work on these screens as they do today, including the download bridge (D-679 (Download Bridge)).

### 3. The banner

- "Schritt n / 3", without the title, which the toolbar right above shows already, with **Weiter** (**Fertig** on the last step) and **X**.
- Built once in `SettingsScreenActivity`, directly below the toolbar, and shown only if the intent carries the wizard
  extra. At the top it stays clear of the three screens' own bottom inset handling.
- **Weiter** opens the next step and closes the current one, whether or not anything was chosen. On step 2 without a chosen
  style it applies "both thumbs", as "Überspringen" does today (D-073, D-485); an existing style and learned touch
  zones are never overwritten.
- **X** finishes the wizard for good and changes no setting.
- **Back** or leaving the app only pauses it.
- A download through the bridge survives leaving the screen. The import of a picked file may still have to ask about a
  wrong checksum, so Weiter is blocked while it runs.

### 4. State

- `OnboardingWizardState`: a pure class with unit tests (next, finish, pause and resume).
- **Finished** reuses `OnboardingStore.KEY_COMPLETED`. Everyone who finished or skipped the old introduction therefore
  never sees the wizard after the update. As today, the flag travels with a backup.
- **Current step** is a new key: internal bookkeeping, added to `NON_SETTINGS_KEYS` and `EXPORT_EXCLUDED_KEYS`.

### 5. Re-entry through the first row of Einrichten

"Einrichtungs-Assistent" is the first row of the Einrichten tab, above Kalibrierung, and starts at step 1: the same steps
and banner. A finished wizard stays finished, so the card does not come back. The settings search finds the row. This is
also the way to test the wizard repeatedly. The row was first an entry on the Info page, where the user did not look for
it (moved 2026-12-28). Discussed and rejected: a card revealed by scrolling past the top, and a third tab that peeks in.

### 6. What is retired

- `OnboardingView`, `Onboarding`, and their wiring in `AdaptKeyService` (`reconcileOnboarding`, `setOnboardingShown`).
  `stretchInputView` stays, the proofreading panel uses it.
- `EXTRA_FROM_ONBOARDING`, replaced by the wizard extra.
- The one-time calibration dialog (`maybeOfferCalibration`), which would otherwise appear on Einrichten in addition to the
  wizard. Its string `k01_offer_later` stays, `LearnedWordsActivity` uses it.
- The gestures step (D-625 (Onboarding Step "Gestures")): the gesture tips while typing (D-626 (Gesture-Tip-Queue)) and
  the feature overview cover it.
- The strings no longer used, in all 32 locale files.

### Precondition: the "Schnell" profile

`CalibrationProfile.QUICK` sets the long-press delay to 220 ms, `STANDARD` to 200 ms, so "Schnell" is slower. Cause: on
2026-12-17 the default dropped from 320 to 200 ms (D-032) and Quick was not adjusted. Proposal: 140 ms, the former ratio,
to be tried on the phone. Table in the KDoc and tests along with it, as a commit of its own before the wizard.

### Order of work

1. Correct the "Schnell" profile.
2. `OnboardingWizardState` with tests.
3. Banner in `SettingsScreenActivity`, wizard mode of the three screens.
4. Card on Ausprobieren, row in Einrichten.
5. Retire the old introduction.
6. Strings in 32 locale files, search keywords of `onboarding_replay`, tests.
7. Suite green in both variants, version bump as its own commit, build for the phone.

### Device list

1. Fresh install: activation card first, then the welcome card; the old introduction appears nowhere, in no app.
2. Weiter leads through language, typing and mini-LLM; after "Fertig" the card is gone.
3. Back in step 2, app closed and reopened: the card offers step 2.
4. X on the card and X in the banner each finish the wizard for good.
5. Step 2 left without a choice: "both thumbs" is set. With an existing style: unchanged.
6. Update of an existing installation: no card, no wizard.
7. Einrichten → Einrichtungs-Assistent works repeatedly.
8. The field on Ausprobieren stays usable with card and open keyboard.

## Stage 2: headings within the long pages

### Scope

- Wörterbuch (12 entries), Korrektur (14), Tasten (14) and Layout (15) have no headings today. Each gets a few, as
  `PreferenceCategory` in its XML, like the ones on the backup and diagnostics page.
- Existing orders stay (D-300 (Two Reorder Requests)): a heading is only set where neighbouring entries already belong
  together. Where that does not work out, the page stays as it is, or the user decides about moving an entry.
- The proposed headings are shown to the user before the strings are translated into the 32 locale files.
- The settings search already handles categories (`SettingsScreenEntry.groupKey`); its tests and the pinned key sets are
  extended.

### The headings (approved by the user 2026-12-28)

No entry moved.

| Page | Headings |
|---|---|
| Wörterbuch | Eingabesprachen · Gelernte und gesperrte Wörter · Anmeldedaten und Kontakte |
| Korrektur & Vorschläge | Korrektur beim Tippen · Vorschlagsleiste · Groß- und Kleinschreibung · KI auf dem Gerät |
| Tasten-Verhalten | Halten und Doppeltippen · Rücktaste · Gesten |
| Layout | Aussehen · Zusätzliche Tasten · Größe und Abstände |

The Tipp-Tempo-Profil stands above the headings of its page, as it sets values in all three groups below.

### 7. Dropped: the accordion (user decision 2026-12-28)

The eight sub-pages would have become collapsible sections on the Einrichten tab, one open at a time. Not built, because:

- With a section of 12 to 15 entries open, the following headers are several screens away, and the overview the root list
  gives is lost.
- It would only save the way back when changing categories; the settings search already leads straight to an entry.
- The wizard does not need inline sections.
- Deep links, back, search, scroll position and highlighting would all have to be rebuilt without a gain in function.
