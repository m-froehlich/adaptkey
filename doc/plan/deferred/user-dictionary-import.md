# AdaptKey — Plan: Import of a Personal Dictionary (Migration Aid)

**Status: DEFERRED 2027-01-01 by the user, see "Is it worth building?" — rewritten the same day after a
check against the code of 1.6.70 and the Android sources. The design below is a proposal, not an
agreement. No code, no strings, no schema change has been made.**

Theme: **D-678 (UserDictionary Import)**. Origin: `doc/analysis/feature-gap-vs-mainstream-keyboards.md`,
row "Android UserDictionary import". The first version (2026-12-21/22) was built around reading Android's
system dictionary and a permission for it. That premise was wrong, see "Corrections".

---

## 1. Goal

Someone switching from another keyboard takes their personal words along once. Not a data source, not a
live connection, no replacement for the bundled dictionaries.

## 2. Is it worth building?

Question raised by the user on 2027-01-01. Answer: no, the plan is shelved.

**Against:**

- Getting used to another keyboard is a far bigger step than a few missing words. A word is learned after
  two uncorrected uses (W-02), so the frequent ones are back within days.
- What can be imported is not what the old keyboard has learned. Gboard's export holds its *personal
  dictionary*, the entries kept in a list of their own; the learned language model stays in the app's private
  storage. Many users will never have filled that list.
- Every keyboard has its own format. Supporting Gboard raises the question of SwiftKey, Samsung and others,
  and each format can change without notice.
- A resourceful user can already do it with the backup, see "The way that exists today".
- The benefit ends a few weeks after the switch; the code, its tests and the texts in all languages stay.

**For:**

- Rare names and technical terms come back slowly: a pending word expires after 7 untouched days (D-607).
- A user with a carefully kept list may be put off by starting from zero.

**Assessment:** the arguments against outweigh. Reasons to take it up again: several users ask for it
independently, or a contributor offers it together with sample files.

### The way that exists today

Pointed out by the user: the backup contains the learned words and is readable JSON, so a file put together
by hand, with words from any source, is imported like a real one (read in the code of 1.6.70, not tried out).
A minimal file:

```json
{
  "formatVersion": 4,
  "settings": {},
  "credentials": [],
  "languages": {
    "de": {
      "learnedWords": [ { "word": "Musterwort", "frequency": 2, "pos": [] } ],
      "learnedBigrams": [],
      "learnedTrigrams": [],
      "blacklist": [],
      "pendingBlacklist": []
    }
  }
}
```

- The language must be installed, otherwise its section is skipped and reported.
- Nothing is filtered: stock words, blacklisted words and noise are taken over as they are.
- The higher count stays (since 1.6.71, D-726), so the file can be imported again without harm.
- This is a way out for technically versed users, not a documented feature.

## 3. Corrections to the first version

| First version | Checked |
|---|---|
| Reading other apps' rows requires `READ_USER_DICTIONARY` | Since API 23 the provider admits only enabled input methods and enabled spell checkers (besides the system itself) and checks no permission. `minSdk` is 26, so AdaptKey could read it without any manifest change, as long as it is enabled as a keyboard. |
| It would be the app's first permission | `VIBRATE` and `READ_CONTACTS` are already declared. |
| Virtually no keyboard can export | Gboard exports its personal dictionary as a ZIP with a text file (community sources, not tried out). |
| Census by `adb shell content query` | The shell is not admitted. A refused caller gets an empty result, not an error, which looks like an empty dictionary. Look into Android's own "Personal dictionary" settings page instead. |
| F4: trust the imported casing | An imported word that differs from the stock only in its first letter is deleted after the next dictionary update (D-691, `StockPurgeRule`), unless it is a name as defined there. |
| F5: merge through the normal store API with `max` | `restoreLearnedWord` added the counts at that time. Since 1.6.71 (D-726) it keeps the higher one, as the first version wanted. |

Still valid: the system dictionary has no categories, no word sequences and no calibrated frequencies. It
can never replace the bundled dictionaries.

## 4. Proposed design, if it is ever built

### Sources
1. **A file chosen in the system file picker** (main path): the Gboard ZIP and a plain list with one word
   per line. The plain list is the answer to all other keyboards; no further vendor formats.
2. **Android's system dictionary** (optional): only if a look at real devices shows that it holds anything.
   Gboard is said to keep a dictionary of its own, so it is probably empty for most people switching.

### Privacy
- No new permission, no network access, manifest unchanged.
- Nothing is read before the user taps the import. No scan in the background, no chip or card saying that
  words were found.
- A preview comes before anything is written. Only the chosen words are stored, the file is not kept.

### Decisions F1–F10 of the first version

| | Proposal |
|---|---|
| F1 Permission | Settled: none needed. |
| F2 Shortcuts | Offer a row with a shortcut as a text snippet (D-677, `text-snippets.md`), within the limits of `Snippet`. An existing snippet is never overwritten. |
| F3 Count | Learned at once, every word with the same starting count (the threshold of W-02). Foreign frequencies are not converted. |
| F4 Casing | Keep the spelling, no confirmation chip, as the preview is the consent. |
| F5 Skipped words | Stock words, also if only the first letter's case differs; blacklisted words and rejected spellings; words already learned, which makes a repeated import harmless; words only another language's dictionary knows, as in ordinary learning (D-494). |
| F6 Noise | At least 2 characters, no digits, `@` or web addresses. Entries of several words are no learned words; they only qualify as snippets. |
| F7 Language | Exact pack, else the base language (`de_DE` → `de`). Without a language the user chooses, the active one is preselected. Never into all packs. Languages without a pack are named in the report. |
| F8 Entry point | Beside "Learned words" on the dictionary page (`app/src/main/res/xml/settings_dictionary.xml`). Can be repeated. |
| F9 Flow | Read in one pass with an upper limit for file size and rows, preview with deselection, write in one transaction, report. No background job. |
| F10 Continuous access | Rejected. |

### Before building
- Get a real Gboard export, with invented words, to confirm the format.
- Look at the "Personal dictionary" page on several devices to decide about the second source.

### Effort
Small in code, but the texts are needed in every language of the app.

## 5. Sources

- Android documentation: <https://developer.android.com/reference/android/provider/UserDictionary>
- Access check of the provider (main branch, read 2027-01-01):
  <https://android.googlesource.com/platform/packages/providers/UserDictionaryProvider/+/refs/heads/main/src/com/android/providers/userdictionary/UserDictionaryProvider.java>
- Gboard's file format, community: <https://www.github.com/NatoBoram/PersonalDictionary>
- Gboard's export as a ZIP, community: <https://p.lemmy.world/post/lemmy.world/13781057>
- Gboard's own dictionary, community: <https://gh.r-mj.com/guilamu/SwiftKey2HeliBoard>
- `doc/books/AdaptKey-Spec.md`: W-01, W-02, W-04, §21
