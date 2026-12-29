# Backlog: ideas without a plan of their own yet

Per `doc/plan/README.md`. Entries here carry no D-number of their own; a number is assigned (and
the matching row added to `doc/books/AdaptKey-Topics.md`) only when an idea graduates into its own
plan - the topics list must be checked for the next free number at that point, not before.

## Smeared double taps

Typing "bitte", the finger did not lift far enough between the two "t": Android delivered one continuous
touch (one DOWN, one UP, about 0.2 s instead of the usual 0.1 s) and the second "t" never reached the app.
Idea: recognise such a double tap from the pressure and contact area in the MOVE events, possibly together
with the longer hold. Not planned now (user, 2026-12-24): the correction of missing double consonants in
`foreign-near-miss-words.md` covers the practical case. It might still bring a noticeable gain one day.
First step would be logging these values on the device, since it is unknown whether the short release shows
up in them at all. Main risk: unwanted double letters, because the values differ a lot between devices.

## Ledger row for reviewed emoji words

A new row Q26 in `dictionaries/quality_ledger.tsv`, "emoji words reviewed" (search words and chip words, D-703 and D-682), weight 1, not core.
Booked for `de` and `en`, which the user approved on 2026-12-29; "-" for the 30 others until someone who knows the language well has read
their lists. So the open reviews stay visible. The row does not say that a pack has the words, as the build demands that anyway.

Agreed with the user on 2026-12-29 for the version after 1.6.37. To do: the row, its section in the Language Contribution Guide, and the
quality of German in `LanguagePackCatalog` and of the bundled English, both plus 1. No pack changes, so nobody downloads anything.

---

(The chip-smear idea graduated 2026-12-17 into `chip-tap-rescue.md` with D-655.)
