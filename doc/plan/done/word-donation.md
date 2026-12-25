# AdaptKey — Plan: Word Donation (D-693)

**Status: IMPLEMENTED — 2026-12-25 (D-693), checked by tests, not yet on the phone. The form goes live with the next push to `main`.**
Requested by the user, who wants the community to hand in learned words.

## 1. Decisions

- **The app asks, GitHub receives.** An appeal on GitHub alone would hardly be seen, and whoever opens the Learned Words is most
  likely willing to share them.
- **Privacy first.** Learned words contain names, illnesses and company matters, and an issue is public for good. So the user picks the
  words, doubtful ones are not ticked, and the app says twice that the selection becomes public.
- **No internet permission.** The app copies the words and opens the browser. The words are not in the link: it would be too long, and
  links end up in histories and logs.
- **Only with revised dictionaries (D-688).** Before, people would hand in words the new packs already have.
- **GitHub only for now.** An e-mail address would lower the threshold, but would put a personal address into the app.

## 2. Implementation

- `settings/WordDonation.kt`: candidates, threshold (100), text, form address, what was shared. `LearnedWordsActivity`: mark and dialogs.
- `.github/ISSUE_TEMPLATE/word-donation.yml`: the form. Its field ids `language` and `version` and its file name are part of the app's
  link; renaming them breaks released app versions. `config.yml` keeps the empty form for everything else.
- The mark disappears for shared words when the screen is opened again, not at once, in case something fails in the browser.
- Translations were not checked by native speakers.

## 3. Handling of what comes in

Recipe `learned-words-intake.md`.
