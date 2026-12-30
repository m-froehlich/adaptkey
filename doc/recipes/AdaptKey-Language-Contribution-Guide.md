# AdaptKey - Adding a New Language

This guide is for a community member (or an AI helping one) who wants AdaptKey to type well in a language
it does not yet support well. It is the concrete "how" behind `AdaptKey-Spec.md`'s multi-language
architecture (D-280) - read this file end to end before touching any code; it names exactly which files
need to change and why, in the order that actually matters.

If you only remember one thing: **run the two checklists below** (§1 for "my language is already in the
`Language` enum", §2 for "it isn't yet") before writing a single line of Kotlin.

Translating the app's *own screens* (settings, onboarding, dialogs) is a separate and much smaller job that
needs no dictionary and no Kotlin - see §9.

---

## 0. The three things a language needs, and why they are separate

AdaptKey ships **only English** inside the APK. Every other language - German and Greek included - is a
**dictionary you install after the fact** (a small browser download + a system file picker, exactly like
the optional mini-LLM model; the app never gets internet permission, so this is the only way to add data
without breaking that guarantee). A **keyboard row geometry** (which physical key sits where - QWERTY,
QWERTZ, AZERTY, or a genuinely different alphabet), by contrast, is compiled Kotlin code - it cannot be
downloaded, so a *new* geometry always needs a real code change and a real app release. The **AltGr/long-press
symbol set** (D-281 - which secondary character each key offers on a long press, e.g. `ä` on `a`) sits
between the two: it is data, shipped as part of the language pack (or bundled for English), so a language
using an *existing* geometry needs no new layout code at all, only its own hint file.

This split matters for how much work adding your language actually is:

- If your language already fits one of the app's existing row geometries - **QWERTY today covers most
  Latin-script languages that do not have their own strong convention** (Spanish, Italian, Dutch, Portuguese,
  ... - see `LayoutRegistry`) - **it is already fully typeable**, and needs no new layout code at all.
  Building and hosting the dictionary (§3, including your own hint file) plus one catalog entry (§4) is the
  *entire* job.
- Some Latin-script languages have their own strong, expected physical layout convention distinct from
  QWERTY/QWERTZ - **French's AZERTY is the obvious example**, and depending on the target audience a language
  like Turkish may warrant one too. Do not assume QWERTY is good enough for these without checking what
  users of that language actually expect; building a new *geometry* (still Latin letters, different physical
  arrangement) is real work but the same *kind* of work as English/German's existing QWERTY/QWERTZ split -
  see §5. If an existing layout fits (German, Slovenian, Croatian and Bosnian use QWERTZ), one line in `LayoutRegistry` is enough, but set the same
  `layout` under `calibrate` in `<code>/forms_config.json`: the frequencies depend on the neighbouring keys (D-706).
- If your language uses a **genuinely different alphabet** (Cyrillic, Arabic, Han, ...), you additionally
  need a new compiled layout, mirroring `GreekLayout.kt` - see §5. This is real work and needs an app
  release; skip straight to §3 if this does not apply to you.

---

## 1. Checklist: your language is already in the `Language` enum

Check `app/src/main/kotlin/de/froehlichmedia/adaptkey/language/Language.kt` first. As of D-280 it already
lists `GERMAN`, `ENGLISH`, `GREEK`, `FRENCH`, `SPANISH`, `ITALIAN`, `DUTCH`, `PORTUGUESE` (plus `UNKNOWN`).
Being in the enum already does **not** by itself mean no layout work is needed - see §0's geometry question.
If yours is already there:

1. Decide whether it needs a *new* row geometry (§0/§5) - French's own AZERTY geometry is built as of D-314
   (`AzertyLayout.kt`, wired up in `LayoutRegistry`), but do not generalise from that: French only got there
   because someone actually built it, not because an enum entry implies a matching layout exists - a language
   newly added to the enum still needs its own §0/§5 decision, exactly as before.
2. If an existing geometry (QWERTY today, for most) is good enough, you need **no Kotlin code change at
   all** for the layout itself. Skip to §3.
3. Check `app/src/main/assets/language_profiles.tsv` - as of D-280 it already has character-trigram profile
   data for every one of the eight languages above (see §6). You likely need no change there either.
4. Build the dictionary, your own hint file and the emoji words, which are required (§3), host it, and add it to `LanguagePackCatalog` and `DownloadSources`
   (§4). Done.

## 2. Checklist: your language is not in the enum yet

1. Add it to the `Language` enum (`language/Language.kt`): a two-letter `code` (ISO 639-1, matching
   `language_profiles.tsv`'s own convention) and an `endonym` (the language's own name for itself, e.g.
   `"Polski"`). The compiler will now force you to handle it everywhere `Language` is matched exhaustively -
   follow the errors; each one is a real, deliberate checklist entry (see `AdaptKeyService.languageLabel`'s
   own KDoc for why this is deliberate, not an oversight to route around with a wildcard `else`).
2. Latin-script or not - see §0 and either skip to §3 or continue to §5 first.
3. Write the emoji words (§3, `emoji.tsv`). They are required: without them neither `build_pack.py` nor the tests pass.
4. Optionally add profile data (§6) - not required to type, but improves automatic language detection
   (A-03) while a different alphabet is active.

---

## 3. Building the dictionary (and your own AltGr hint set)

Several plain text files, UTF-8, one language - D-310: every file here uses a fixed, un-suffixed name
(`dict.tsv`, not `dict_<code>.tsv`), since each archive/folder is already scoped to exactly one language by
its own location, not by its filenames:

- **`dict.tsv`** (unigrams, required) - one word per line: `word<TAB>frequency<TAB>pos,tags,here`
  - `frequency` is a plain integer (relative rank; real corpus counts work best - see the existing
    `dictionaries/de/dict.tsv`/`dictionaries/el/dict.tsv` for real examples).
  - The POS column is optional (a line with just `word<TAB>frequency` is valid) and, when present, a
    comma-separated subset of `de.froehlichmedia.adaptkey.dictionary.PartOfSpeech`: `NOUN`, `VERB`,
    `ADJECTIVE`, `PREPOSITION`, `PROPER_NOUN`, `OTHER`. An unrecognised tag is silently dropped, not an
    error - see `DictionaryAssetParser.parseWords`, the authoritative parser.
  - POS tags matter for §6 of `AdaptKey-Spec.md`'s capitalisation rules (a language that capitalises nouns
    the way German does benefits from accurate `NOUN` tags; a language that doesn't can tag everything
    `OTHER`) - **and, since D-306, also for A-05's own "not both nouns" split-safety gate**: an entry with
    no POS tag at all can never be recognised as a noun, so it can never be protected by that gate either,
    regardless of what it actually is. Leaving the column blank is technically valid (silently parsed as "no
    tags") but **discouraged** - it is exactly what let a mistagged low-frequency entry ("til", a rare
    given-name fragment with no tag at all) defeat the split gate on a real device (see
    `AdaptKey-History.md` §D-306). Prefer `OTHER` over leaving the column empty for anything that is not
    itself a noun.
- **`bigram.tsv`** (optional, but strongly recommended - it drives S-07 next-word prediction and
  A-05's split-scoring signal): `previousWord<TAB>word<TAB>count`. See `DictionaryAssetParser.parseBigrams`.
- **`hints.tsv`** (optional, D-281 - the AltGr/long-press secondary symbol on each letter key, L-05):
  a single line in `key=symbol;key=symbol;...` form, e.g. `a=ä;e=€;s=ß` - exactly
  `de.froehlichmedia.adaptkey.settings.LetterHints.encode()`'s own format (that same class's `parse()` reads
  it back; see `dictionaries/de/hints.tsv` for the real German set, or `app/src/main/assets/en/hints.tsv`
  for English's). **Do not just reuse another language's file** - German's own set (`ä`/`ö`/`ü`/`ß` on
  `a`/`o`/`u`/`s`, plus `@`/`€`/`#`/`-`/`+`/`°`/`×`/`÷`/`/`/`*`/`ƒ`/`π` on `q`/`e`/`h`/`m`/`n`/`d`/`x`/`c`/`v`/
  `b`/`f`/`p`) is specifically tuned for German and is very unlikely to be what your language's users expect;
  design your own from what would actually help someone typing your language day to day. Without this file,
  your language falls back to `KeyboardLayout.DEFAULT_LETTER_HINTS` (German's own set) - functional, but not
  tailored to your language, so it is worth providing even though it is the one truly optional file here.
  D-497: a value may also carry comma-separated **variants** - `e=ę,ė` builds that key a real popup with
  both variants (first variant = corner hint = the popup's pre-selected cell; a plain tap still types the
  base letter itself, which is deliberately not among the variants). A single-variant value keeps the
  plain direct-commit long-press behaviour, so nothing about an existing file changes. The comma is
  therefore a reserved character inside a value.
  Note what this file still does not cover: the handful of hand-tuned popups compiled into Kotlin
  (`p`'s Greek-letter popup, `a`'s æ/å/à, `o`'s Ø, `e`'s é/è/ê/ë for the German/English defaults, a digit's
  shifted-symbol-plus-superscript pair, the `7` key's D-498 backslash) stay built in `KeyboardLayout.kt`/
  `GreekLayout.kt` - your pack data overlays the letters those defaults would claim, and a variant list on
  `e` (say) simply wins over the compiled-in one by not matching its exact default hint. Whichever key ends up with one, you do **not**
  need to hand-tune its popup's left/right direction: D-282 made that automatic, based on the real popup
  width and the key's actual screen position, not on which key it happens to be - it works the same whether
  the alternatives came from this file or from hand-written Kotlin.
- **`abbreviations.tsv`** (optional, D-434 - §6's sentence-boundary detection): one lower-cased abbreviation
  per line, period included (e.g. `usw.`, `etc.`), parsed by `Abbreviations.parse()`; blank lines and `#`
  comment lines are ignored. Without this file, your language falls back to `Abbreviations.GERMAN` -
  functional but not tailored (the exact same fallback shape `hints.tsv` has above), so it is worth
  providing your own list of the abbreviations that actually end a sentence-final period in your language,
  rather than leaving German's own list (`usw.`, `bzgl.`, `z.b.`, ...) silently applied to your text instead.
  Getting this wrong only ever costs a missed/extra auto-capitalisation after a period - never anything
  destructive - so a rough first list is a safe, low-risk contribution even before it is exhaustive.
- **`diacritics.tsv`** (optional, D-436 - the D-144/D-204/D-387 umlaut-style fold/unfold mechanism,
  generalised beyond German): one base letter per line, `baseLetter<TAB>variant1,variant2,...`, e.g.
  `e<TAB>é,è,ê,ë` for French or `g<TAB>ğ` for Turkish - parsed by `DiacriticTable.parse()`; blank lines and
  `#` comment lines are ignored. This is the file that lets a token typed without its diacritic (`"cafe"` for
  `"café"`) still reach the correctly-spelled word, both live while typing (prefix completion) and at
  autocorrect/split-repair time - exactly what German gets from `ä`/`ö`/`ü`/`ß` today, generalised via
  `de.froehlichmedia.adaptkey.suggestion.DataDiacriticFolding`. Only the base -> known-variants direction is
  ever needed, even for a base letter with *several* real variants (French's `e` above) - see
  `DataDiacriticFolding`'s own KDoc for why the algorithm never needs the reverse. Without this file, your
  language falls back to `NoOpDiacriticFolding` - no diacritic handling at all, not German's own map (which
  would help nothing for a language that does not have German's diacritics) - so this file is a genuine,
  standalone improvement, not a "tailored vs. generic default" choice the way `hints.tsv`/`abbreviations.tsv`
  are. §8 below covers where this base-letter list most naturally comes from alongside `hints.tsv`'s own.
- **`emoji.tsv`** (required, D-703, D-682): the words the emoji search finds an emoji by in your language, and the words that offer an emoji
  chip while typing. Do not write it by hand: `python dictionaries/build_emoji.py <code>` builds it from Unicode CLDR. What CLDR lacks,
  mostly greetings, wishes and everyday words, goes into `dictionaries/<code>/emoji_extra.tsv` (`word<TAB>emoji[ emoji ...]`; a leading `-`
  removes a wrong term). For every language except German and English that list is a draft no native speaker has reviewed, so corrections
  are welcome.

  The chip words are a list of their own, `dictionaries/<code>/emoji_chips.tsv` (`word<TAB>emoji`), at least 150 words; the existing languages
  have 176 to 484. A chip appears by itself while someone types, so the list has to be strict, unlike the search words:
  - One word, one emoji, and everybody would think of that emoji: "thanks" 🙏, "pizza" 🍕, "birthday" 🎂. Greetings, feelings, food, animals and
    holidays give the best words. If in doubt, leave the word out; a wrong chip disturbs more than a missing one.
  - No word with another common meaning, and none that looks like an everyday word. Serbian "тако" is a taco, but mostly "so"; Danish "får" is
    a sheep, but mostly "gets"; Finnish "voi" is butter, but mostly "can". Check the 200 most frequent words of `dict.tsv` one by one.
  - No emoji names copied from CLDR without reading them: its keywords are made for searching.
  - Only listed forms count, so add common plurals and spellings ("Gruß", "Grüße"). Capitals do not matter, accents do.
  - Put `not reviewed by native speakers` into the first line unless a native speaker has read the list. Whoever reviews one is welcome to
    remove that note. `python dictionaries/emoji_review.py <target.html> <code>` makes a page for reading both lists.

  A pack with `forms.tsv` and `emoji.tsv` states data level 3 in the third line of its `version.txt`.
- **`version.txt`** (optional but strongly recommended, D-308): its first line is a single plain integer,
  e.g. `1` - this pack's own version, bumped by *you* every time you publish a revised
  `dict.tsv`/`bigram.tsv`/`hints.tsv`/`abbreviations.tsv`/`diacritics.tsv` under the same hosted URL. `LanguagePacksActivity`'s Download/Import
  buttons stay available at any time (even for an already-installed language) so a user can always manually
  re-check; re-importing only actually applies the freshly downloaded archive when *its own* version is
  strictly newer than what is already installed - if it is exactly the same, the user is told it is already
  current; if it is *older* (D-386-followup: a stale or wrong file resolved from the download folder), the
  user is told that distinctly instead, so an accidental downgrade is never silently swallowed as "nothing to
  do". Start at `1` for your language's first release and increment by 1 every time you publish a real
  content change. **A missing version file is not neutral - it actively blocks future updates from ever
  being picked up by re-import**: an archive with no version file is always treated as version `1` (same as a
  fresh install with nothing recorded yet), so once a language is installed, every later re-import of a
  version-less archive compares as "already current", no matter how different the actual content is - the
  only way such an update then reaches an existing install is the user fully removing and reinstalling the
  language. If you intend to ever revise your pack after its first release, include this file from the start.

  D-386-followup: a second line, your language's own code (e.g. `de`), is strongly recommended too -
  `LanguagePackInstaller.parse()` cross-checks it against the language being imported and rejects a genuine
  mismatch outright (with a clear "wrong language" message, not a silent wrong import). This matters because
  `LanguagePacksActivity`'s own import flow (D-386) resolves the archive to install purely by matching an
  expected *file name* in the user's downloads folder, not by the user visually confirming the file the way a
  manual picker once implied - this line is what still catches a wrong/mismatched file at the content level.
  Omitting it is tolerated (never rejected on that basis alone), but every pack built for a specific language
  should include it:
  ```
  1
  de
  ```

Put your working files under a new `dictionaries/<code>/` folder at the repo root (mirroring
`dictionaries/de/`, `dictionaries/el/` - both already using these exact fixed names) so they stay in version
control even though they never enter the APK; the same `<code>` folder is what makes fixed filenames
unambiguous both here and inside your `.zip` below.

### Dictionary cleanup for pack maintainers (D-504): `dictionaries/clean_dict.py`

Every corpus-extracted dictionary carries two systematic defects, and both directly feed false A-05
word splits and wrong suggestions: sentence-case extraction artefacts (common words carrying a
proper-noun tag) and uncommon proper nouns nobody types (the German reference case: "Meißen" made
"schmeißen" split into "sch Meißen" - see spec A-05's D-504 addendum). `dictionaries/clean_dict.py`
is the mechanical cleanup built for the German pack, and it is deliberately language-independent in
form - a native-speaker maintainer can run it for their own language with three per-language inputs:

1. A noun-lemma shield (the decisive one): the language's curated common-noun list (German's is
   `dictionaries/de/wiktionary_nomen.tsv` - header row, then `wort\tgenus\t...`). It is what decides
   word-vs-name: German surnames ARE common nouns ("Fuchs", "Reiter"), so frequency alone can never
   make that call. Without this file the script's proper-noun rule never deletes anything - it only
   lists candidates.
2. A homograph check of the stray-word set: the built-in set is German-curated and only runs with
   `--strays` for that reason ("me" is a real Italian pronoun, "la" a real French article). For your
   language, curate your own few rows or leave the rule off.
3. A hand review of the deferred band (rows between `--hard-floor` 300 and `--floor` 500) plus a
   sample check of the autonomous drops: the shield's coverage, not the rule, decides quality.

Workflow: run WITHOUT `--apply` first - report mode prints per-rule counts and samples and writes
every decision to `--report <file>`; review, then rerun with `--apply` (dict.tsv is rewritten in
place, UTF-8/LF, row order preserved; everything is in git history). Then bump
`dictionaries/<code>/version.txt`, rebuild the `.zip` and bump your `LanguagePackCatalog` version -
exactly the packaging and versioning steps of the next two sections. The rules, briefly: R1 strips
the PROPER_NOUN artefact tag from lowercase rows; R2 drops unshielded proper nouns below the
frequency floor (retagging shielded ones instead); R3 drops explicitly named rows (`--drop`); R4
drops vowel-less short rows that are prefixes of longer words - true fragments like "sch", never
abbreviations like "bzw"/"km", which sit on a protected list; R5 (only with `--strays`) drops
zero-doubt foreign function words. The reference run plus a per-language scale report over all
current packs: `scratchpad/d504-crosslang-report.txt`.

## 4. Packaging and hosting the language pack

`de.froehlichmedia.adaptkey.dictionary.LanguagePackInstaller` expects a plain zip archive with your files at
its root - not inside a folder - named exactly `dict.tsv` and `emoji.tsv`, and optionally `bigram.tsv`/`hints.tsv`/
`abbreviations.tsv`/`diacritics.tsv`/`forms.tsv`/`version.txt`. The app also imports a pack without `emoji.tsv`, but every pack listed in its
catalog has to have it (§3). Build one like the existing
`language-packs/adaptkey-lang-de.zip`/`adaptkey-lang-el.zip` (a
one-line `zipfile.ZipFile(...).write(...)` per file in Python, or any ordinary zip tool - just make sure
there is no directory prefix inside the archive itself; `LanguagePackInstaller.write()` is what creates the
`<code>/` folder on the receiving device, not something your own archive needs to contain).

Packs in this repository's `language-packs/` folder are the normal case; a pack may also be hosted elsewhere, as long as the
address is stable, public and has no parameters. Either way, add one entry to
`de.froehlichmedia.adaptkey.dictionary.LanguagePackCatalog.ENTRIES` and one to `de.froehlichmedia.adaptkey.download.DownloadSources.PACKS`:

```kotlin
Entry(Language.YOUR_LANGUAGE, version = 1, quality = 0)

Language.YOUR_LANGUAGE to pack("xx", "")                                         // in this repository
Language.YOUR_LANGUAGE to Download("https://.../adaptkey-lang-xx.zip", null)     // hosted elsewhere
```

**Checksums (D-680).** The app downloads the packs of this repository from a fixed commit and knows their SHA-256, so every change
of an archive has to be pinned:

1. `python dictionaries/pack_checksum.py --update` writes the checksums; commit them together with the archives.
2. `python dictionaries/pack_checksum.py --commit HEAD` makes the app download from that commit; commit this as well.
3. Push both. `python dictionaries/pack_checksum.py` without arguments has to pass before a release.

A pack hosted elsewhere has no checksum (`null`) if its author wants to revise it independently of AdaptKey's releases. When you test
your own build of a pack that is already listed, AdaptKey warns that the checksum does not match; choose "Import anyway".

That `version` here (D-308) is a *separate*, compiled-in copy of the same number you put in your own
`version.txt` - it only drives the lightweight "update available" hint `LanguagePacksActivity` shows
immediately on screen, without anyone downloading anything; the archive's own `version.txt` is what
actually gates whether a re-import applies. The two are expected to drift apart between your own releases
and AdaptKey's own app releases - that is fine, the hint is advisory, the archive's own file is authoritative
- but when you *do* bump your pack's version, bump this catalog line too so the next AdaptKey release
correctly hints at your update, and open a pull request for that one-line change (you cannot publish it
yourself the way you can your own hosted `.zip`).

These two lines are what makes your language appear in `LanguagePacksActivity` (Settings →
Languages) and in the onboarding language-selection step. Nothing else references these lists.

## 5. Building a new row geometry (a new Latin arrangement, or a non-Latin script)

Needed when an existing geometry genuinely is not good enough - a language with its own strong, expected
physical layout convention (French's AZERTY - built in D-314, see below; possibly a dedicated Turkish
arrangement), or a script that is not Latin at all (Greek today; Cyrillic/Arabic/... tomorrow). Do not build
this speculatively - if QWERTY is genuinely fine for your language's users, §0-§4 is the entire job.

Mirror `app/src/main/kotlin/de/froehlichmedia/adaptkey/keyboard/GreekLayout.kt` (a genuinely different
alphabet) or `AzertyLayout.kt` (a Latin arrangement, D-314 - the concrete reference if your language needs a
new *Latin* geometry, since a within-row letter swap like German's QWERTZ isn't the only shape this can
take: AZERTY moves `q`/`w`/`a`/`z`/`m` across rows entirely, not just two letters within one): a plain Kotlin
`object` exposing a `rows(proportions, showNumberRow, urlMode, emailMode, locale): List<List<Key>>` function
that builds your alphabet's three letter rows (number row, third-row shift/backspace, and the bottom row are
all shared with the Latin layout via `KeyboardLayout.urlBottomRow`/`emailBottomRow` - only the letters
differ). A new Latin geometry can still take `letterHints` as a parameter exactly like `KeyboardLayout`
itself does, since the AltGr overlay (§3) still applies on top of it the same way - `AzertyLayout.rows()`
also reuses `KeyboardLayout.topRowKey()` directly so `p`/`o` keep their existing math-symbol/average-symbol
popups (D-99/§29) wherever those two letters land in your row; a non-Latin script (Greek) typically has its
own accent system instead and does not need the `letterHints` parameter at all. Then:

1. Add a new `LayoutKind` entry in `keyboard/LayoutRegistry.kt` and map your `Language` to it in `KINDS`.
2. `AdaptKeyboardView`'s row-selection (`InputSurface.LETTERS -> when (layoutKind) { ... }`) is, since D-314,
   a genuine `LayoutKind` switch rather than the old `greek`/`qwerty` boolean pair - add your own `when`
   branch calling your new layout object's `rows(...)`.
3. `AdaptKeyService.applyActiveLanguageToView()` (`keyboardView?.layoutKind = LayoutRegistry.kindFor(...)`)
   needs no change for an ordinary new entry - it already derives `layoutKind` generically from
   `activeLanguage` via `LayoutRegistry`.

## 6. Language-profile data for automatic detection (optional)

`app/src/main/assets/language_profiles.tsv` feeds the on-device character-trigram classifier (A-03) that
lets AdaptKey recognise a switch to English (or back) without the user swiping G-01 every time. It already
has data for `de`, `en`, `el`, `es`, `fr`, `it`, `nl`, `pt` - if your language is one of these, you likely
need no change here at all.

If it is not: the classifier degrades gracefully without a profile (per-token routing simply treats your
language's text as "foreign, unclassified" - `resolveDict()` in `AdaptKeyService` keeps the active language's
dictionary and just holds back autocorrect for that token, never anything worse). Building a new profile
requires reconstructing the trigram-frequency builder that produced the existing rows - **that Python script
is not currently checked into this repository** (a known gap, not a design choice); `language/CharNgrams.kt`
documents the exact normalisation the runtime classifier uses and MUST match byte-for-byte, so treat this as
a from-scratch, careful exercise if you take it on, not a quick copy-paste.

## 7. Testing, versioning, and sending it in

- Any new pure logic (not Android-specific) gets JUnit 5 tests, following this project's existing style -
  see `LanguagePackInstallerTest`/`LanguagePackCatalogTest`/`LanguageCycleTest` for the shape.
- `dictionaries/<code>/` and `language-packs/adaptkey-lang-<code>.zip` are real, committed repo content, not
  build output - include them in your pull request.
- Bump `app/build.gradle.kts`'s `versionName`/`versionCode` (see the comment right above them) and add a new
  `D-`-numbered entry to `AdaptKey-Spec.md`/`AdaptKey-Progress.md`/`AdaptKey-History.md`, the same way every
  other change in this project's history is recorded - `AdaptKey-Progress.md`'s "Current State" section has
  many examples of the expected shape and level of detail.
- D-588 (`dictionary-quality-next-level.md`, M8): every round ships ONE changelog-capable line - a single
  user-readable sentence saying what changed for the typist (not the mechanism) - as the opening sentence of
  the round's History entry; release-note and feature-tip copy is built from these lines. Silent improvements
  get their user-visible moment through the feature-tips plan (`feature-tips.md`); the line here is the
  release-side twin of that channel.
- Run `:app:assembleRelease :app:testDebugUnitTest` before opening the pull request; both must be green.

---

## 7b. The bundled-English pipeline (`dictionaries/en/`, D-575)

English is not a language pack - its dictionary ships inside the APK
(`app/src/main/assets/en/{dict,bigram,hints}.tsv`), so it has no zip, no hosted download and no
update path of its own; its updates ride the app version. Its data pipeline is nonetheless fully
committed, and `dictionaries/en/build_en_dict.py` is its verify step:

```
python dictionaries/en/build_en_dict.py
```

runs every invariant the pipeline rounds established against the shipped asset - the quality gate
(`quality_gate.py --lang en`: the base four checks plus the D-575 known-artefact denylist, the
D-571 apostrophe-coverage floor and the D-591 colloquial register floors), the confusables scan
(zero pairs at or above AGGRESSIVE's own
auto-apply bar 0.70 outside the bundled blacklist, D-573), the D-571 contraction coverage, the
D-569 veto-victim census (must stay inside `dictionaries/en/veto_victims_whitelist.txt` - the
single source of truth, also consumed by `EnglishDictionaryQualityEvaluationTest`), and prints the
asset's sha256 as the byte-stable record for release notes. `dictionaries/en/version.txt` is the
source-side stamp (the pack two-line convention: version + declared language; English bundles
carry no runtime version - there is no pack download to compare against). Since D-588 the stamp
must equal `DictionaryLoader.BUNDLED_DICTIONARY_VERSION`: every EN-asset change forces the reseed
counter AND the stamp in the same commit, pinned by `DeploymentPinsTest` and mirrored by this
tool's `check_version` - the D-578 lesson (an asset change without the bump never reaches an
existing install) plus the D-588 audit finding (the stamp had sat at 1 while the counter read 5).

The canonical chain, each stage's script committed (see `build_en_dict.py`'s own header for the
full list): `extract_wiktionary.py` (manual, the 22.9GB kaikki.org raw-wiktextract dump) ->
`merge_wiktionary.py` (tagging + Median-ratio inflection mint, §322 convention) ->
`fix_bare_noun.py` (D-441 safety) -> the english-dictionary-quality rounds in the scratchpad
(D-568 function-word flexion sweep, D-569 DE<->EN veto-victim sweep, D-570 proper-name sweep,
D-571 contractions, D-573 confusables heal, D-574 noun-only re-tagging). The pre-D-422 base
dictionary no longer exists, so the chain is not re-runnable from scratch against the original
sources - it is deterministic on its inputs (every stage asserts its edits), and the verify step
is what guarantees the shipped bytes.

**The EN bigram source**: `app/src/main/assets/en/bigram.tsv` (80,000 rows) was built from the
same English Wikipedia dump corpus the original unigram frequencies came from (the same
throwaway `build_dict.py`-family builder the German dictionary's first build used - not committed,
like its German sibling; §3's builder describes the same method). It has never been refreshed;
refreshing it means a new dump run through that builder, exactly like a new language's step 0 -
until then the bundled bigrams age in place, and the D-366/D-503 ranking machinery treats them as
the static corpus prior they are.

---

## 7c. The quality ledger (`dictionaries/quality_ledger.tsv`, D-597)

Every pack carries a **quality indicator** - the sum of the weights of every measure class booked
for its language in the append-only improvement ledger `dictionaries/quality_ledger.tsv`. The
compiled-in display copy is `LanguagePackCatalog.Entry.quality`, pinned by `PackQualityLedgerTest`
to exactly the ledger's column sums; `dictionaries/quality_score.py` prints and checks the table
standalone. The settings screen shows the *available* pack's score right-aligned next to its
available version (`v56 · Q87` shape, D-598/D-599). Plan `pack-quality-indicator.md` owns the
design decisions (monotonic integer, no percentages, ties between differently-improved packs are
accepted); M12 of `dictionary-quality-next-level.md` uses the ledger's columns as its rollout
tracker and audits that every round booked what it shipped.

### The rules

1. **One row per measure class, one column per language.** Cells are `x` (the pack is on the level of this class), `-` (not reached
   or not checked) or `n` (the class does not exist for this language, e.g. hints for Cyrillic). A pack's score = Σ weights of its
   `x` rows. A `-` may become `x` or `n`, an `n` may become `x`; an `x` never becomes anything else.
2. **Append-only.** Rows and `x` marks are only ever added; weights and ids are fixed forever
   after their first commit. Higher-value follow-up work gets a NEW row (an accumulation stage,
   e.g. a "+2 stage 2" row booked once a class's documented threshold is reached) - never a weight
   bump. This is what makes monotonicity structural instead of disciplinary.
3. **It does not matter how a pack got there (D-707).** Built in from the start, repaired later, or checked and found good: all
   count the same. But an `x` needs evidence, a measurement or a documented check, never an assumption. `python ledger_check.py <code>`
   measures Q05, Q09, Q17 and Q21 on a finished dictionary. Until 2026-12-30 only later repairs counted, so a good new pack got
   fewer points than a repaired one. The exception is maintenance: fixes from real use over time (Q07, Q26 to Q28) cannot be there
   from the start.
4. **The procedure counts, not the yield.** ms's source-limited Wortfamilien still book Q03/Q04;
   the yield differences (native edition vs fallback, paradigm caps) live in each class's
   documentation below, not in the cells. Ties between differently-improved packs are accepted by
   design.
5. **The `core` column and the base-notice calibration (D-600).** Maintenance (Q07) is no core class since D-711: it only comes with
   time, so it must not keep a good pack at "basic". The `core` column (`y`/`-`,
   behind `weight`) marks the classes that define **typing behaviour** - the base-notice
   expectation of plan `pack-quality-tier.md`. A language shows the base-quality notice while it
   lacks a core class that **German (the reference) has booked**; German itself can never show the
   notice, and core classes German has not booked yet (e.g. Q10 until the D-586 round; Q11/Q12
   went live with D-584/D-583) are dormant - they create no expectation until German books them. A
   German booking of a core class widens every not-yet-caught-up pack's notice in the same commit;
   a language's own catch-up booking narrows its set back toward empty. `quality_score.py` derives
   the per-language missing sets; `LanguagePackCatalog.Entry.coreMissing` is the compiled-in copy
   (default for a pack missing the whole reference, explicit override otherwise), pinned by
   `PackQualityLedgerTest` against the TSV derivation for every entry.
6. **Bump discipline per data round:** book the ledger FIRST, then `dictionaries/<code>/version.txt`,
   then the `LanguagePackCatalog` entry (**version, quality AND coreMissing in the same commit**),
   then pin the checksums (§4), then push the hosted pack (D-580 lesson). `quality_score.py --check` validates the table's
   structure; the pin test refuses any catalog drift.
7. **Only pack-data rounds book.** Pure code rounds (the veto threshold D-587, the golden-set
   harness D-582, deployment pins D-588) ship to every language equally and never differentiate
   packs. The bundled `en` column is still maintained (EN rounds are real work), but English has no
   catalog entry and displays no score (its base-notice state lives in
   `LanguagePackCatalog.BUNDLED_ENGLISH_CORE_MISSING`).

### The measure classes (per-class procedure documentation)

Each class below is the "how" its ledger row deliberately omits: what the class is, how to apply it
to a language, what review/gate discipline is mandatory, and the round(s) that serve as the
reference implementation. Run `python dictionaries/quality_score.py` after every booking.

**Core classes with one tool (D-711):** `core_sources.py <code>` collects what every source knows about each word, `core_round.py <code>`
brings a dictionary to the level of Q01, Q02, Q08, Q10, Q11, Q12, Q14 and Q17, and `core_round.py <code> --check` measures them; all
numbers have to be 0 (Q17: at most 0.1 %). `--review` shows what would go. By hand you write two files: `core_words.tsv` (everyday words
with a band, and decisions about single words) and `core_pairs.tsv` (what follows a word in a chat). `language_round.py` runs the round at
its end. What went as noise is in `core_removed.tsv`; the gate refuses it. The sections below say what the classes mean.

#### Q01 — Wikipedia/extraction noise sweep (weight 3)
Post-build cleanup of extraction noise that survived the initial build: tokeniser artefacts
(mojibake, entity fragments like `nbsp`/`amp` when not covered by Q09's denylist, LaTeX-command
leaks, foreign function-word leaks, wrong-script confusables like the U+00B5-vs-µ duplicates).
Method: band-scans by class signature (short low-frequency OTHER rows, wrong-script characters,
duplicate-confusable lookup against the correctly-spelled higher-frequency twin), review every
candidate individually with real linguistic judgement before removing, log `git diff --stat` per
round. Reference implementations: de (D-306, D-402, D-504's `clean_dict.py`), el (D-425/D-426),
en (D-568/D-569/D-570/D-576). A pack that has none of this noise books it after a check of the same classes.

D-711 for all other languages: noise is a word that no source knows, that has no name tag, and that is ten times more frequent in English,
German, French, Spanish or Italian than in the language itself, has a letter the language does not use, or is a scrap of up to three
letters. Foreign names get their tag instead.

#### Q02 — POS/homograph retagging campaign (weight 3)
Systematic re-tagging of *existing* rows: noun/verb homographs (D-368's weak-verb-infinitive
hypothesis scan, worked band by band down to the noise floor, ~1.4-2.2% hit rate), verb-in-OTHER
sweeps (§306-§315), noun-only/proper-noun splits (D-461), EN's capitalisation re-tagging (D-574).
Method: mechanical candidate scan -> per-candidate review -> retag -> pin the tag-order convention
(`PartOfSpeech` enum order, OTHER last) and the capitalisation interplay (`isPureNoun`/`isNounOnly`)
in the gate/evaluation tests. The scan hypothesis must be verified against real data before writing
anything (D-368 round 3's 10,013 mechanical hits were mostly dative plurals - a grammar property,
not frequency-dependent).

D-711 for all other languages: a word with the tag OTHER only gets the categories the sources give it, and noun, verb and adjective tags no
source confirms go. Then `repair_links.py` ties the words to their families.

#### Q03 — Lemma linking + real POS foundation (weight 4)
The pack's first real grammatical foundation: native Wiktionary edition (kaikki.org, the mandatory
source per the guide's own pre-flight rule - check the native file exists and matches the expected
size relationship before starting), `extract_wiktionary.py`'s generic per-form extraction,
`merge_wiktionary.py`'s median-ratio frequency calibration (noun/verb/adjective ratios from
already-matched pairs), the collision rule (never write a second row for a form that already exists under any
POS - but do give the existing row its lemma link and missing tags; skipping it entirely is what left thousands of common
forms unlinked, see Q19),
and the per-language multi-word-form shape checks (D-447's whitespace rejection, D-441's
pronoun-slot split, D-448's slash-recovery - each verified against real raw entries, never assumed
to transfer). Every calibration ratio runs the mandatory sanity check; an impossible ratio is a
found bug, not a number to ship (D-444-followup, D-447, D-449, D-450's lv/ms/id fixes).

#### Q04 — Paradigm completion / Wortfamilien (weight 5)
Generating the missing inflected forms of already-present lemmas from the native edition's real
forms[] tables - "complete existing lemmas only, no vocabulary growth" scope (§322's precedent:
rejected bulk-importing ~91,559 zero-bigram nouns). Frequency floors from the calibrated ratios,
collision rule as Q03, structural scope decisions surfaced to the user rather than guessed (the
Finnish/Hungarian possessive-suffix caps, D-450). A source-limited partial completion (Portuguese's
verbs-only) books the narrower language-specific row instead (Q16 pattern), never a half-weight.

#### Q05 — Bare-noun capitalisation safety fix (weight 2)
For shipped packs whose tag sets contain exactly `{NOUN}` rows (CapitalisationEngine's rule 3
reads the tag set unconditionally): `fix_bare_noun.py` adds `OTHER` to every such row, verified
zero remaining bare-NOUN rows. Repaired in el (46,608 rows, D-444) and
English (D-444); packs built after Guide §8's step-4 mandate are clean from day one and book it too once measured. de never books this class either: it is a capitalises-nouns
language (D-464), a bare NOUN is its intended tagging, so the retrofit is misaimed by construction
and its cell is "n" (D-592 audit, D-707).

#### Q06 — Lemma-column repair (weight 2)
`lemma_repair.py`/`lemma_check.py` over an existing lemma column: flatten chains onto their deepest
root (the one-hop resolver hands two family members different keys otherwise), resolve cycles
(direction decided by real attestation data where it can discriminate - German's hand-settled pairs
- and by documented drop-to-fail-open where it cannot, per the D-468 progress note), word/frequency/
POS columns byte-identical before/after.

#### Q07, Q26, Q27, Q28 — Maintenance (weights 1, 2, 3, 4)
**Stages (D-709):** a pack has them after 1, 5, 15 and 40 maintenance rounds, 10 points in all. Every round is a line in
`dictionaries/maintenance.tsv` (language, date, pack version, topic, what); `quality_score.py --check` and `PackQualityLedgerTest`
refuse cells that do not match the number of lines. A round counts if it got a pack version of its own and mends what somebody noticed
while typing or a speaker reported. Rounds over many languages and sweeps for another class do not count. So after such a round: write
the line, book the stage if one is reached, raise the pack version. What a round is and how to work in it:

The one-word-class round: missing words added, frequency bumps healing a real collision
(D-330/D-473's dich/dir, D-480's wer, D-545's jetzt), a confirmed-noise single entry removed
(D-466). Method: confirm the live behaviour against the real corpus numbers via a throwaway
diagnostic test before touching anything (§481 precedent), check every QWERTY/QWERTZ-adjacent
neighbour against CorrectionConfidence's live ratio math before setting a frequency, ride the
50x-70x margin the confirmed-bad cases established. One booking per language for the class - not
one row per fix; individual fixes accumulate toward a class's documented stage threshold (Q12's
register floors grew exactly this way). The class's material exists only where real typing usage
exists: a language whose users never type it cannot produce findings, and that case books `n` -
documented 2026-12-03 for the bundled English dictionary (D-616.2's round decision): the user's
own usage profile (English rarely typed) cannot supply the fixes this section's method requires,
so the source stays empty by decision rather than by luck of timing. The intake log stays in
place (scratchpad/d616_r2_usage_log.md, plan `english-ledger-catch-up.md` section 2.2) and an
`n` may become `x` under the append-only rules the moment real findings land - until then an
`n` is not "missing", so it neither books weight nor holds a base notice open.

#### Q08 — Contraction round (weight 3)
Apostrophe contractions as a fixed, documented rank list with floors (D-571's 43 EN rows:
`don't` 62,000 ... `ma'am` 1,000; de's D-583: 12 rows `geht's` 15,000 ... `tut's` 1,500, staffelt
über/unter ihren Verbform-Nachbarn, @1/@3-Geometrie im History-Entry §592). Requires the apostrophe
as a word character (D-544) to be meaningful; chip-first expectation (INDEL costs keep the silent
bar high - §575), pin a representative contraction in the evaluation test, gate gains a
contraction-coverage floor.

Most languages write no contractions; there the cell is "n". Romanian has them with a hyphen ("s-a", "m-am"), and they count (D-711).

#### Q09 — Markup-artifact sweep + typeability + gate denylist (weight 3)
`quality_gate.py`'s language-neutral hardening plus the sweep it enables: denylist the markup
class (`nbsp`, entity fragments, GT/Lt/ndash/mdash/amp), add the typeability check (no spaces or
parentheses in a surface; apostrophe allowed), and for capitalising languages the lowercase-NOUN
check. Sweep both dictionaries' artefacts (nbsp was rank 21 in de, rank 75 in en), keep typable
fragments (jpg/www/http/de) deliberately lowered per the M1 decision. Since D-708 `relics.py <code>` does the sweep for every
language: words of page code, and pieces of foreign words that a counting script cut at an unknown letter ("rgensen"). Its lists are
in `dictionaries/relics/`; the gate refuses these words and `language_round.py` leaves them out. For a new language count with
`wiki_counts.py`, which does not cut words, and run `relics.py` once. Reference: D-581, which
landed de pack 55 + the bundled-EN reseed and pushed the hosted pack in-round (D-580 lesson).

#### Q10 - Confusables audit (weight 3)
`confusables_scan.py` against the language's OWN row layout (KeyboardProximity is layout-aware
since D-442 - a non-Latin script needs its layout registered first, as Serbian's Cyrillic and the
Jcuken layouts did). Raise the rare side of silent-risk pairs to `ceil(safe/75)`, remove junk
pairs, keep only the curated blacklist; invariant: zero silent autocorrect pairs outside the
blacklist, pinned in the evaluation test. Reference: en's D-573 (780 raises, 134 removals); de's
D-586 (521 raises, 112 removals, the invariant lives in the gate's de cut with the curated set
mirrored literally and pinned as exact equality on the Kotlin side).

D-711 for all other languages: words are lifted to 1/75 of their neighbour as well, except where the neighbour is more than 2,000 times as
frequent, or the word has one or two letters. There a slip of the finger is much more likely than the word, so the correction is right.

#### Q11 — Bigram hygiene/revision (weight 3)
Post-build bigram repair: orphaned rows (prev/next word absent from dict.tsv - split the genuine
words in or drop the rows), foreign-language leakage pairs, non-alpha keys, then chat-context
coverage (greeting/function-word continuations with documented floors, D-584's list). Rebuild
method with sentence-boundary guard documented in the guide (§3/M4). Initial real-corpus bigrams
alone do NOT book, since they are not checked; the points below have to be fulfilled.

Reference implementation - D-584 (de, en; the numbers below are de's, en ran the same classes):

1. **Runtime-folded orphan test.** A bigram row is an orphan when either side's *lower-cased* form
   is absent from the dict's lower-cased key set - exactly the runtime's own lookup semantics
   (`InMemoryDictionaryStore` keys unigrams and bigrams by `.lowercase()`). An exact-match count
   over-counts massively: the dict stores nouns capitalised, the corpus bigrams carry raw tokens
   (`menschen` is alive via dict's `Menschen`; D-582's pre-round count of 1,199 became 1,628 for
   the same reason).
2. **Orphan rows are live junk, not dead weight.** `store.nextWords()` falls through to the raw
   successor for unknown words (`learned[successor]?.word ?: unigrams[successor]?.word ?:
   successor`) and the prediction path never filters by known-ness - orphan rows surface as junk
   chips (`du -> nord`, `max -> planck`, `in -> madrid`). Resolving them is chip work, not
   hygiene theater.
3. **Per-word decision: add-or-drop.** Genuine geography/chat words go into dict.tsv as
   `NOUN,PROPER_NOUN` (precedent: `Berlin`/`Wien`/`Goethe`) with freq = max(bigram mass, 200)
   and the row survives; persons, dated entities, villages, minor rivers, EN-words without a DE
   reading, `daß`-class old orthography and non-alpha keys lose their rows. D-584's split:
   162 adds, 1,213 row drops, 415 rows resolved by the adds.
4. **The non-alpha rule is letters-or-apostrophes** (Unicode letters, `'` allowed for the EN
   contraction future): `é`/`ñ`-class loanwords pass, the `km²`/`m³` digit-symbol class drops -
   even when the word itself is dict-known (D-584 dropped those 17 known-word rows too; the dict
   keeps its own `km²`-class, that pre-existing decision stands).
5. **Leakage check de<->en.** Rows where NEITHER side is this language's dict-word but BOTH sides
   are the other core vocabulary's (`bar->from`, `university->of`) - a labeled subset of the
   orphan check, kept separate so a future loanword addition (M3's `sorry`/`nice`/`ok`) can never
   quietly re-admit the other language's corpus pairs.
6. **Chat-context floors must clear the 12-slot window.** The whole continuation machinery is
   capped at 12 candidates (`maxCandidates`); a flat tier floods large contexts and evicts real
   continuations (`ich->mich` 129 fell out of `ich`'s window behind fourteen tier-300 pairs - the
   golden set caught it as a chip_pin regression). Calibrate each context's ladder against its
   existing 12th-slot count and grade the grid so wanted words land inside the window while
   existing continuations keep theirs; deeper grid entries still count as stock and still feed
   the chip-ranking bigram bonus, only the prediction window is capped.
7. **Golden-set numbers ride the round.** The calibrated ladder is measured by the language's
   evaluation harness before the round commits: de went nextword_chat @12 39% -> 100% (M2
   baseline -> D-584), the floor lifted 25% -> 75% with headroom.
8. **EN refresh, small.** "Refresh" without a new corpus pull is the same hygiene pass over the
   bundled `bigram.tsv` (D-584: 3,135 orphan rows out incl. the non-alpha class and `gt`
   remnants; exactly one chat-real D-570 casualty re-added - `Greece`, PROPER_NOUN 1,722). The
   D-575 denylist headlines (`United`/`Gulf`/`Bureau`/`Testament`/`Isle`/person tops) stay gone -
   re-adding one is its own user decision, not a hygiene side effect. A full re-corpus refresh
   remains a new-dump run through the builder, exactly like a new language's step 0.
9. **Gate anchor.** `dictionaries/quality_gate.py` runs all three checks automatically when a
   sibling `bigram.tsv` sits next to the dict under review (orphan rows 0, non-alpha keys 0,
   foreign-leakage 0) - see the gate header's D-584 paragraph.

D-711 for all other languages: `core_pairs.tsv` has the everyday pairs. `build_pack.py` puts them among the first 12 continuations, in turn
with the most frequent ones of the corpus, and stops if one would not be shown.

#### Q12 — Colloquial register floors round (weight 5)
The messaging-register round: a curated floors catalogue (~300-600 entries, documented rank list
per D-571's pattern) for greetings/particles/colloquialisms the encyclopedic corpus starves
(danke 49 vs jedoch 27,743 - the core "minderwertige Chips" finding), plus apostrophe contractions
where the language has them (book Q08 separately). Floors are the standard per D-585's decision;
the build-time corpus blend is a documented option only. The full procedure - census, floor bands,
neighbour check, review list, blend rules - lives in §7d below. Golden-set before/after numbers ride the
round (M3 is the first round whose gain is visible in those numbers). Reference implementations:
de's D-583
(213 curated actions: 106 new surfaces + 107 lifts, wave 2 after the user's chip call; one entry
per wkey - case-colliding candidates are lifted on their existing line with the OTHER register
tag appended, never duplicated; gap_lexicon 0% -> 100%, silent chat-typo recall 0.44 -> 0.68 at
precision 1.00) and en's D-591 (the small-round shape, M11: 14 lifts on their existing lines +
11 lowercase OTHER adds with documented floors on the EN anchor bands - well 18,471 / now 10,526
/ very 9,077 / just 5,846 / always 3,552 - harmonised with de's figures where the same surface
exists there, okay 10,000 / OK 4,000; the ten previously-missing abbreviation surfaces measured
rank 0 (junk-chip fallback) -> rank 1, `thx` 2 -> 1 ahead of the fuzzy giant `the`, and the
`realy` silent flip healed `real` -> `really` - the lift itself fixed a wrong-word silent
correction; the promoted gate floors are COLLOQUIAL_FLOORS in the en cut).

D-711 for all other languages: about 220 to 320 words per language in `core_words.tsv`. The bands follow the language's own frequencies: A is
at least the frequency of the word of rank 300, B 1,000, C 3,000, D 8,000. The lists were written without native speakers.

#### Q13 — Hints refinement (weight 1)
`hints.tsv` post-build refinement: the D-513 union-merge delta (drop stale German-derived symbols,
keep every language's own letters verbatim), D-497's multi-variant hints (a letter's second real
variant becomes a popup cell), and base-map additions (D-521's `k=&`) that reach older installed
packs via the union merge. Packs built after the reform are conform by construction and
book it (az, sl). Greek and Cyrillic packs have no hints.tsv at all (standalone code points, not
diacritic composites), so their cell is "n".

#### Q14 — Veto-blocker data fix (weight 1)
The D-106 veto census for the language pair with EN (EN freq ≤ 20, this language ≥ 300): remove
genuine blocker rows on both sides (D-567's `mut`/`Dur`/`muts`, `Dur` 501 -> 100), whitelist the
legitimate rare-word remainder (`dictionaries/en/veto_victims_whitelist.txt`), and let the
code-side frequency threshold (D-587) handle what data cannot. Both sides book (de and en booked
the same round).

D-711: since the threshold of D-587 rare English words do no harm any more. What was left in the English dictionary were pieces of cut
contractions ("didn") and formula code ("sqrt"); they are removed, and `core_round.py --check` names new ones for each language.

#### Q15 / Q16 — Language-specific narrow-scope rows (weights as booked)
The ledger allows rows that apply to exactly one language (pt's rule-based plural generator
D-445-followup with its curated ambiguity skips; pt's verbs-only paradigm completion D-445 where
the native edition documents noun/adjective inflection too sparsely for full Q04). Pattern: name
the source limitation honestly in `source`/title, book the work that was actually done, leave the
full class open so the missing scope stays visible to the M12 column read.

#### Q17 — Verb-tail purge (weight 3)
The unattested minted-form tail a conservative paradigm import leaves behind: de's D-462 rest
imported never-attested verb forms at frequency floor 1 (`abenteuere`/`abenteuerst`-class), and by
the D-589 round the freq <= 1 band was 5,372 rows, 100% VERB. Method: (1) measure the class first
(freq <= 1 rows by POS - a healthy pack has no all-VERB band this size; the plan-level decision
purge vs floors vs purge + lemma inheritance is surfaced to the user, never guessed). (2) The class
decision replaces the per-word linguistic review of thousands of rows - but the review list must
carry the data-attested exception class: any purge surface that curated post-build data still
attests (chat-context bigram rows, register floors, confusable raises) STAYS and lifts to
`max(attesting mass, 200)` per the D-584 add rule - de kept the 9 `du -> arbeite/bleib/geh/kenn/
lern/ruf/trink/wart/zahlst` ladder forms the D-584 curated bigrams carry, purging them would
orphan live rows and roll back D-584's next-word work. (3) Consistency before applying: no lemma
link from outside may point into the purge set (de: 0), and the gate's sibling-bigram hygiene must
stay at orphans 0 after the sweep. (4) The real rare forms the purge gives up (`kämen`,
`gegangen`-class) are served at RUNTIME by the lemma-family inheritance - the purge is deliberately
paired with that inheritance round (de: D-590), never shipped alone into a ranking that reads
own-frequency only. (5) Golden set before/after must hold every floor; the tail lives at the long
end the harness deliberately does not reach, so Vorher = Nachher is the expected result, not a
failure. (6) A language with no minted tail (less than 0.1 % of all words) books "x" as well (en: 654
freq-1 remainder, 649 of them ADJECTIVE - a different, D-568..D-576-pruned class, not this one).
Reference: de's D-589 (5,363 rows out, 9 keepers lifted, 189,586 -> 184,223 rows; paired with
D-590).

D-711: what counts is the tail nobody knows. Rare verb forms that a source or a text confirms stay, German has them back since D-688.

#### Q18 — Plain-NOUN proper-name/brand purge (weight 4)
The residue class D-504 could not see: capitalized rows tagged plain NOUN (no PROPER_NOUN tag). de's
case was ~116k rows with ~25-30% Wikipedia-noise artifacts (person/place names, brands, EN strays,
inflection fragments), and the class pays the noun confidence penalty (the D-353 curve), so its
cleanliness IS autocorrect behaviour - this class is also the prerequisite for any later curve
split (the noun penalty can only relax if the class it protects is clean by construction). Method
(de's D-610, the reference implementation): (0) census first - classify every plain-NOUN row by
evidence, report counts per frequency band and evidence class, and get the review list approved
BEFORE any sweep (the review list is the round's artifact, never a side effect; logs stay in
scratchpad). (1) Shields decide word-vs-name; frequency never does. The shields, in order: the
language's Wiktionary noun-lemma shield incl. genitive/plural columns (de: 119k lemmas / 364k
forms - and the shield has data errors: de's "Risiko" carried plural "Risikos", so the real plural
"Risiken" needed a hand keep), lemma-link chains, a Fugen-aware compound split (plain adjacency
fails German compounds: Atmungs-kette needs the s-connector, Hoch-waesser needs umlaut unfolding,
3-char bound stems like Rad-verkehr are out of reach - accept the miss, the retag default is
harmless), a derivation-suffix shield (-ung/-keit/-heit/-schaft/-ling/-nis/-tum/-ität/-ation: the
shield has a systematic gap there - Umkehrung/Einbindung-class fully real nouns), genitive-of-noun
(-s/-es over a plain-NOUN stem row: Stromes), and demonyms curated BY HAND (Flensburger keeps
NOUN, Parker retags - morphology cannot tell a demonym from a surname, de's 49-candidate class was
judged row by row). (2) The default fate for every unshielded row is the PROPER_NOUN retag, never
the drop - the D-504 rule stands: frequency alone never decides word-vs-name; a wrongly retagged
real word keeps its chip, a wrongly dropped one is gone. Drops need per-row evidence: EN-corpus
noise >= 50 against a curated list, EN plural/gerund/attach artefacts whose stem exists in the EN
dictionary but has no German row, true roman numerals (acronym-shaped lookalikes like CD/DVD/XML
retag instead), truncation residues (surface + e/en is a higher-frequency shield lemma: Kontroll ->
Kontrolle), mojibake/fragments. (3) The lowercase NOUN band is its own review class: declined
adjective forms fix to ADJECTIVE via a stem row (europäischen -> europäisch), verb-infinitive
shapes to VERB (schreiben - the junk NOUN row was blocking the real verb lemma from ever being
inserted by the collision rule), shield-backed casing renames to the lemma surface (schütze ->
Schütze, meister -> Meister), particles/units to OTHER; German/en-homographs (rot, ah, eh, plus,
pi, gamma, bitten, sag - ALL EN-fold hits too!) are kept via a curated list, checked casefolded.
(4) Phase discipline: the sweep is behaviour-neutral by construction (nounLike treats NOUN and
PROPER_NOUN identically), so golden set Vorher = Nachher on every floor is the expected result,
not a failure - the payoff is the later curve split. (5) Sweep your own follow-ups: orphaned
lemma links into dropped heads (de: 59 EN-plural forms), sibling-bigram hygiene per D-584
(de: 508 rows), and NEW cost-1 silent pairs created by casing renames - legit-word-vs-legit-word
pairs take the curated confusables waiver (de: alge/maa/beete joining sue/ddr/aks; mind the
gate's duplicate check - lower() puts ß-adjacent renames like Große next to große). (6) Gate must
pass both cuts; ledger + version.txt + catalog + push per the §7c bump discipline. A language
whose plain-NOUN class is smaller books less work - the procedure counts, not the yield.
Reference: de's D-610 (116,389 rows: 93,308 proven keep, 20,637 retag, 1,364 tag fixes, 112
renames, 968 drops + 59 orphan-lemma followups; 184,223 -> 183,195 rows; bigram 78,254 -> 77,746).

**The second pass and the other languages (D-611).** The compound shield above lets names through that split into words by
chance ("Petrograd" = petro + grad). Ask the sources for the label "name" instead: the German Wiktionary extract and
`german-pos-dict` have it. Outside German nouns are written small, so the class looks different: names carry the tag PROPER_NOUN,
and that tag forces a capital. So a word only gets it if the sources know it as a name and nothing else, never for want of
evidence. Run in `dictionaries/`:

1. `name_evidence.py <code>` reads what the sources say about every word (name, word, capital) into `dumps/<code>/`.
2. `name_round.py <code>` shows the changes, read `dumps/<code>/name_round.tsv`. It deletes names below frequency 50 that no source and no
   everyday language knows and that are no form of a known name. Decisions by hand go to `<code>/round_exceptions.tsv`.
3. `name_round.py --write <code>`, then `repair_links.py`, `quality_gate.py` and `build_pack.py`.

**Checked, nothing to do:** a language is measured clean and books "x" if the sources find no name among its nouns, no rare unknown names, and
the nouns no source knows are not known as names to other languages either. On 2026-12-29 that held for all but Greek, Turkish and
Serbian, since D-688 had already sorted names with the same sources. Up to three stray words per language were left alone.
A new language books `x` only after an own round.

**Slovenian (D-704)** was built after these procedures existed, from a reference lexicon with grammatical features. Q06, Q13, Q18 and Q21 needed no repair there:
no chains or cycles, hints without stale symbols, no names among the nouns, and no generated forms.

#### Q19 to Q25 — word families, frequencies, spelling and vocabulary (D-688)
Seven classes that are worked through in one go, because they share their sources and tools. Reference: German, plan
`dictionary-word-forms.md`, which also has all numbers. **`language_round.py <code>` runs all steps in the right order**, always from
the untouched starting dictionary, and writes a report; the sections below say what to look at. All scripts run from `dictionaries/` with `PYTHONUTF8=1`; what is
specific to a language belongs into `<code>/forms_config.json`, never into a shared script.

**Before starting:** download the dump to `dumps/<code>/` (native edition where it exists), keep a copy of `dict.tsv`, and
record the starting values: `quality_gate.py`, `lemma_check.py`, number of rows and links. A second source must be
independent of Wiktionary and compatible with CC BY-SA 4.0 (no NC, no ND); every source goes into `CREDITS.md`. Without a second
source the result note says so.

**Q20 — form layer (weight 5).** Write `forms_config.json` (copy the one of a related language), then `extract_forms.py <code>`
until `extract_report.txt` drops nothing that matters: every line there is a tag the config does not explain yet. Then
`build_forms.py <code>`. Check ten common words of each part of speech by hand against the source, including irregular ones.
Rebuilding all forms from the patterns must give exactly the extracted ones (`quality_gate.py` checks it).

**Q25 — frequencies (weight 5).** Frequencies from Wikipedia are wrong for a keyboard in three ways: page furniture ("Kategorie",
"bgcolor") is among the most frequent words, everyday language is rare, and forms generated by earlier rounds got a share of their base
form's frequency although nobody uses them. `calibrate.py` moves every word that is far off towards wordfreq. Always read the list of
words that are "still missing among the 3,000 most frequent": in 2026 Norwegian had no "det", Croatian no "da", Ukrainian no "я". Words
the source lacks go into `<code>/extra_words.tsv`. No names: they only come in if somebody asks for them.

**Q19 — link repair (weight 3).** `repair_links.py <code> --write` fills the lemma column from the form layer. It never
overwrites a link that is one of several right answers. Look at a sample of the changed links before writing.

**Q21 — invented forms (weight 3).** Earlier rounds generated forms by rule; some never existed ("gegreifbart"). A form goes only
if several independent signs agree: neither source has it, no text corpus has it, and it is no compound of known words. A list
is reviewed before anything is removed. The automatic step is off unless `forms_config.json` has `"remove_invented": true`; in
Ukrainian and Spanish it would have removed real words. A pack is on the level if such forms are at most as frequent among its linked
forms as in German (0.21 %). Without a wordfreq list this cannot be decided. A real rare word that is lost is worse than an invented one that stays.

**Q22 — hidden readings (weight 2).** There is one row per word whatever its casing, so a frequent reading can hide another:
base forms that are missing although their inflected forms are there, names behind common words, in German nouns behind a
lower-case row.

**Q23 — vocabulary (weight 3).** Frequent words of a second corpus that are missing. Take only words a dictionary source confirms,
otherwise names, foreign words and typos come in. New words change autocorrect: run the confusables check afterwards.
`gap_check.py <code> <dumps folder>` lists what is missing and which source knows it, `gap_fill.py <code> select` chooses, `apply` adds. Read the list
in between, and write what is wrong into `<code>/gap_decisions.tsv`.

**Q24 — spelling and categories (weight 3).** Categories come from the sources, spelling from real sentences. Capitalised words
that are no names are the typical error outside German ("Kitchen" from a title), nouns that are verbs first the German one.
Every single correction by a user stands for a class of errors: find its cause, not just the word.

**Afterwards:** `quality_gate.py`, `lemma_check.py`, `confusables_scan.py` and the app tests with `--rerun` (Gradle does not see
changed dictionary files). Compare typing before and after with `TypingComparisonTest` where a corpus exists. The ledger is
booked together with the catalogue when the packs are published, because `PackQualityLedgerTest` ties the two.

### Why the ledger replaced the blueprint roll-out list

M12 of `dictionary-quality-next-level.md` no longer maintains its own tracking list: the ledger's
columns ARE the per-language roll-out state. "What is still missing in language X" is a column
read - every class with `-` in X's column, prioritised by usage (de, en done; then el, es, fr ...).
What a `-` needs before it can become an `x` is exactly the class's procedure section above; where
a procedure has its own deeper home (D-585's register procedure in §7d below, D-584's bigram method
in Q11's rules above), the section defers to it rather than duplicating it. M12's remaining job is the booking audit - the
rounds M3-M11 predate the ledger, so each must be checked (and booked, if a round landed before
its booking did) the same way M1 (Q09 de+en) was booked retroactively here and M2 (pure harness
process) was deliberately not booked at all.

---

## 7d. Register calibration as a procedure (D-585)

The messaging-register round (Q12) started life as German's D-583: 213 curated actions born from a
hand-measured census of how badly the encyclopedic build corpus starves chat vocabulary. This
section makes that round repeatable for every language. It encodes the plan's §4-3 decision
(`dictionary-quality-next-level.md`): **curated floors are the standard** - cheap, transparent,
native-speakerable - and the build-time informal-corpus blend is a **documented option only**, for
packs that cannot muster the floors manpower. de is the reference implementation.

1. **Detect the skew before touching anything: the register census.** Hand-list ~20-40 chat-core
   words of the language - greetings, thanks, closing formulas, particles, everyday adverbs, the
   top pronouns, colloquial verbs - and read their frequency + rank from the pack's dict.tsv
   against obviously-rarer encyclopedic neighbours. de's census (plan §1.3): `danke` 49
   (rank 39,989) behind `jedoch` 27,743 (rank 74); `bitte` present only as the noun `Bitte` (472);
   `tschüss`/`okay`/`haha`/`super`/`kriegen`/`nix` missing entirely. Entirely missing chat-core
   words are the strongest signal, rank inversions the second.
2. **The floors ladder, class by class.** Build a documented rank list (D-571's pattern) per
   class: greetings/closings, particles/everyday adverbs, colloquial forms, pronouns, genuine
   chat loanwords (the D-569 whitelist philosophy wherever the direction applies), contractions as
   a separate Q08-class list. de's anchor bands: chip-first words at 15,000 (`danke`, `ich`,
   `geht's`), strong everyday words 4,000-8,000 (`Mal`, `gestern`), common chat words
   1,000-4,000, contraction floors 15,000 ... 1,500 stepped over/under their verb-form neighbours.
   These are de's shape, not universal constants - calibrate per language against its census and
   rule 3.
3. **The neighbour check is mandatory.** Validate every assigned frequency against the surface's
   fold/case neighbours and its likely silent-correction competitors - CorrectionConfidence's live
   ratio math decides chip@1 vs chip@3 vs a silent flip. de's worked example: the contraction
   `war's` folds to `wars`, colliding with `war` (81,209), `wäre`, `warst` and Warschau's prefix
   dominance - the floors are stepped so the contraction wins its chip slots while a typed
   war-form is never silently flipped (chip-first, §575's expectation; @1/@3/@12 = 20/70/90 with
   the @3-floor 60 and the geometry documented in History §592).
4. **One entry per wkey.** Case-colliding candidates are lifted on their existing line (the
   colloquial reading tagged), never duplicated as a second surface; sentence-initial
   capitalisation rides the §6 auto-caps (D-196), never a capitalised twin row.
5. **Review list before anything applies.** The full candidate list - surface, old -> new
   frequency, class, tag effect - goes to the round's review before any dict.tsv write (the
   plan's data-round rule; D-583 ran it as the chip-approved wave 2 after the user widened the
   catalogue).
6. **Golden set before/after; floors commit as rot-guards with headroom.** Measure with the
   language's evaluation harness (the D-582 pattern) and commit the floors as rot-guards with
   headroom, never as targets. de's after (D-583): greeting 96% @1, particle 100% @1, gap_lexicon
   0% -> 100%, silent chat-typo recall 0.44 -> 0.68 at precision 1.00. Gate anchor: EN's
   contraction headlines are gate-floored (D-575) and EN's register floors are gate-floored too
   since D-591 (COLLOQUIAL_FLOORS in the en cut, mirrored by `build_en_dict.py` - §7d rule 6's
   promotion candidate landed; de's floors ride the golden-set rot-guards). Promoting a further
   language's headline floors into the gate follows the same pattern when its round runs.
7. **Ledger + deployment discipline.** A register round books Q12 (plus Q08 when contractions
   landed) FIRST, then `dictionaries/<code>/version.txt`, then the `LanguagePackCatalog` entry
   (version + quality + coreMissing), then pushes the hosted pack - §7c rule 6 verbatim. This
   section itself books nothing: a procedure is process, like the D-582 harness (§7c rule 7).
8. **The documented option: the build-time informal-corpus blend.** For a language whose floors
   manpower does not exist: blend the encyclopedic build corpus with an informal-corpus frequency
   list (OpenSubtitles-class subtitle frequencies or `wordfreq` data) at BUILD TIME - never at
   runtime, the app stays offline. License and attribution go into `CREDITS.md` before anything
   lands. The blend's output is a candidate list like any other: it passes rule 5's review list
   and never applies unseen. An initial-build blend counts like any other (§7c rule 3); a post-build blend
   sharpening round books Q12 exactly like a floors round. No codebase wiring exists today, by
   decision (plan §4-3): de runs floors, and en ran its colloquial round (D-591) as a floors round
   too.
9. **Why this heals the root.** Chip ranking and CorrectionConfidence are log-frequency driven,
   and the NOUN_REFERENCE_FREQUENCY saturation (D-227, reference 2000) assumes an honest frequency
   distribution. Once everyday words carry honest chat-register frequencies, the saturation bites
   genuinely rare nouns instead of encyclopedia-inflated everyday words - the D-545 hand-bump
   (`jetzt` to 15,000) stops being a hero anecdote and becomes this procedure's normal case.

---

## 8. A "pretty good" one-shot pipeline (LLM-assisted, not a substitute for a native speaker)

§§3-6 above describe *what* files a language pack needs and *how* to package/host them, once you already
have their content. This section is the *how to actually generate that content fast*, using an LLM to do in
one sitting what German's own dictionary took many separate, individually-reviewed rounds to reach (see
`AdaptKey-Progress.md`'s D-368/D-402/D-412/D-412-adjacent entries for that real history). Read it before
starting a language you do not speak yourself.

**Be honest about the ceiling.** This pipeline gets a new language to "pretty good" - typable, with
reasonable autocorrect/suggestions and no glaring false-positive corrections - not to the same bar as German
today, which reflects a genuine native speaker (the app's own maintainer) reviewing real device feedback over
many months. There is no shortcut past that for true native-level quality; do not label a pipeline-only
pack as anything more than "pretty good" in its own PR description. Step 11 below is the one non-optional
gate between "the pipeline ran" and "this is fit to publish."

**No shortcuts, no partial runs.** Every numbered step below is required, in order, for every language this
pipeline builds - "I'll do the dictionary now and the word families later" is exactly how French shipped
twice with a real, silently-lower-quality dictionary each time (see the two cautionary tales immediately
below): once with step 0's frequency corpus swapped for a small, wrong-shaped proxy source instead of a real
Wikipedia dump, and once with step 3/4's own Wiktionary source silently the wrong (thinner) one. Neither was a
deliberate scope cut - both were an implicit "this is probably close enough" that turned out not to be, caught
only because a human asked a pointed question afterwards. Run every step, verify each against the checks it
names, and only then move to the next.

**First look for a reference lexicon.** Many languages have a morphological lexicon with corpus counts under a free licence, often at a CLARIN centre
(https://www.clarin.eu/). It replaces steps 0, 3 and 4 with better data. Slovenian (D-704), Croatian and Bosnian (D-705) are the examples: the lexicon
gives words, forms and frequencies, Wikipedia only the pairs. The tools are `wiki_counts.py <code>` and `start_dict.py <code>`, then `language_round.py <code>`.

**Never search a text for runs of known letters.** If the list lacks a letter, words are cut there and nothing fails: Croatian "crkva" became "rkva" for months.
Read any run of letters and reject those with a foreign letter afterwards, as `wiki_counts.py` does. Then check that every letter of the alphabet occurs in the
dictionary about as often as in a related language.

**Two real, previously-shipped mistakes, so a future run does not repeat either of them:**

- **Step 0's corpus must be an actual Wikipedia dump, not a smaller proxy** (a pre-built word-frequency list,
  a handful of live API-sampled articles, ...). French's own first pass (superseded, see `AdaptKey-History.md`
  §413/§415) used `hermitdave/FrequencyWords`' OpenSubtitles-derived list capped at 12,000 words plus
  suffix-heuristic POS tagging, reasoned as "close enough for one sitting" - it was not: 12,000 words is a
  toy vocabulary next to German's/Greek's own 150,000+, and heuristic suffix tagging reintroduced exactly the
  false-positive class (`Krieg`/`kriegen`-style spelling collisions) step 3 below exists to avoid. Redone
  properly in §415 once a real reader asked "that's only 12k words?" - do the real dump extraction the first
  time; see step 0 below for how, and read `dictionaries/fr/extract_wiki_dump.py`/`dictionaries/es/
  extract_wiki_dump.py` as real, working reference implementations (including the memory-leak/performance/
  stdout-buffering pitfalls their own comments document) before writing a new one from scratch.
- **Step 3/4's Wiktionary source must be the target language's *own*, native-language Wiktionary edition, not
  the English Wiktionary's coverage of that language.** kaikki.org publishes both, and the URL that a human
  (or an LLM) naturally lands on first - `kaikki.org/dictionary/<Language>/` (e.g. `.../French/`,
  `.../Spanish/`) - is the *wrong* one for this purpose: it is the English-language Wiktionary edition's own
  documentation of foreign words, filtered to your target language, and is systematically thinner than that
  language's own speakers' own Wiktionary (real, measured numbers: French's correct source is 714.6MB
  compressed vs. the wrong one's 56.5MB - a 12x difference; Spanish's is closer, 99.3MB vs. 91MB, but still the
  wrong file). This was used for **both** French and Spanish's own first dictionary builds without anyone
  noticing until directly asked "why is the French one so small?" - see step 3 below for the correct URL
  pattern and how to verify you have the right file *before* spending an hour parsing it.

Both mistakes share the same shape: a smaller, more-convenient-to-fetch source that still *produces output*
- nothing errors, nothing looks obviously broken, the pipeline "runs cleanly" - so the only real defence is
checking each step's own stated size/scale expectations before trusting its output, not just checking that it
completed.

**Mandatory pre-flight check, before downloading anything for real: verify both sources' real sizes first,
every time, even if you are confident you already know the right URL.** This is a hard gate, not a
suggestion - do not start step 0's or step 3's actual extraction until both checks below have been run and
their numbers written down (in your own working notes, or directly in the PR):

```bash
# Wikipedia corpus (step 0) - confirm you are looking at a real dump part, not a proxy list
curl -sI "https://dumps.wikimedia.org/<code>wiki/latest/" | ...   # list available parts first, then:
curl -sI "https://dumps.wikimedia.org/<code>wiki/latest/<code>wiki-latest-pages-articles1.xml-p1p<N>.bz2"
# Expect: low hundreds of MB to low GB for a major language's first split. A number in the single-digit MBs
# means you found the wrong file (or a near-empty language edition) - stop and re-check the listing.

# Wiktionary corpus (step 3/4) - confirm you have the NATIVE edition, not the English-Wiktionary-coverage one
curl -sI "https://kaikki.org/dictionary/downloads/<code>/<code>-extract.jsonl.gz"        # correct
curl -sI "https://kaikki.org/dictionary/<Language>/kaikki.org-dictionary-<Language>.jsonl.gz"  # wrong for this
# Compare Content-Length of both. Always use the downloads/<code>/ one when it exists (check
# https://kaikki.org/dictionary/rawdata.html first) - even when the two sizes happen to be close (Spanish's
# own case), not only when the gap is dramatic (French's own case, 12x).
```

If the `downloads/<code>/<code>-extract.jsonl.gz` URL 404s, your language genuinely has no native Wiktionary
edition yet (check the `rawdata.html` list to be sure, not just this one 404) - the English-Wiktionary-coverage
page is then the *correct*, only available choice, not a fallback to feel bad about; say so plainly in the PR
rather than silently treating it as equivalent to a language that does have its own edition.

0. **Base corpus extraction** - `dict.tsv` (word + frequency + optional POS) and `bigram.tsv`
   (`previousWord<TAB>word<TAB>count`) from a real Wikipedia XML dump of your target language, the same source
   German/Greek's own bundled dictionaries and French's/Spanish's own were built from - **an actual dump part
   from `https://dumps.wikimedia.org/<code>wiki/latest/`, streamed and parsed, not a pre-built word-frequency
   list or a small live-API sample.** `dictionaries/fr/extract_wiki_dump.py` and `dictionaries/es/
   extract_wiki_dump.py` are real, checked-in reference implementations - adapt one of them (mostly just the
   target-language letter set/tokeniser regex) rather than writing this from scratch; their own comments
   document three real pitfalls worth reading before you start, not after: an `iterparse` memory leak
   (`root.clear()`, not only `elem.clear()`, after every page), a too-slow per-character template stripper
   (use the regex-driven iterative version instead), and `python -u` for the background run (a fully-buffered
   redirected stdout can make a genuinely healthy multi-hour process look stuck for a long stretch). Check the
   machine's actual free RAM live (`Get-CimInstance Win32_OperatingSystem` on Windows) before choosing how many
   pages to cap the run at - conservative, reasoned from a previous run's own confirmed-safe resident-memory
   figure, never blindly copied from a different machine's number.

1. **Frequency-scale calibration.** Several ranking/correction formulas are tuned against the *magnitude* of
   German Wikipedia's own frequency numbers - `CorrectionConfidence.NOUN_REFERENCE_FREQUENCY` (2000.0), the
   D-411 log-scaling calibrated to "50 personal uses ≈ a moderately common dictionary word", and similar
   constants elsewhere. A corpus of very different size (most languages' Wikipedia is smaller than German's)
   produces systematically different frequency magnitudes, which can silently misfire these thresholds without
   ever throwing an error. Sanity-check your own corpus's frequency distribution (e.g. compare the frequency
   of a handful of common vs. rare words against the equivalent German ones) before trusting downstream
   ranking to behave the same way it does for German/English/Greek.

2. **LLM-based noise removal**, replacing the manual, band-by-band review German's own dictionary went
   through (`AdaptKey-Progress.md` §301): batch your `dict.tsv` entries (by frequency band, not one word at a
   time - individual per-word LLM calls do not scale to a corpus this size) and have the model flag
   tokeniser artefacts, foreign-language leakage, and Wikipedia-markup fragments for removal.

3. **LLM/Wiktionary-based part-of-speech tagging, including homograph disambiguation - from the correct
   source, verified before you trust it.** Tag every entry with `PartOfSpeech` (§3 above). Prefer a real
   Wiktionary extract over an LLM's own per-word judgement wherever one exists (more reliable, and doubles as
   step 4's own input) - but **the extract must be the target language's own, native-language Wiktionary
   edition**, not the English Wiktionary's coverage of that language:
   - **Correct**: `https://kaikki.org/dictionary/downloads/<code>/<code>-extract.jsonl.gz` (e.g. `.../fr/
     fr-extract.jsonl.gz`, `.../es/es-extract.jsonl.gz`) - that language's own Wiktionary (fr.wiktionary.org,
     es.wiktionary.org, ...) documenting itself. Check
     [`kaikki.org/dictionary/rawdata.html`](https://kaikki.org/dictionary/rawdata.html) first for the current
     list of languages with their own native edition (twenty as of this writing, including `de`/`el`/`es`/
     `fr`/`it`/`nl`/`pt` - covers every language this project has built or is likely to build next). A
     language *not* on that list has no native Wiktionary edition to extract from at all - fall back to the
     English-Wiktionary-coverage page below and say so explicitly in your PR, rather than silently treating it
     as equivalent. **Mandatory when you do fall back (added after the pl/tr round's own D-448/D-449 finding
     that only 3 of 18 further-requested languages had a native edition at all): state plainly, in the PR and
     in the `LanguagePackCatalog.Entry` comment itself, that this pack's source data is thinner than a
     native-sourced one and should be EXPECTED to need more follow-up curation later** (noise cleanup, missing
     POS coverage, thinner Wortfamilien completion) than German/English/Greek/French/Spanish/Portuguese/
     Italian/Dutch/Polish/Turkish/Czech/Indonesian/Malay ever needed for this specific reason - not a vague
     caveat, a concrete expectation to set for whoever reads the catalog entry later.
   - **Wrong for this purpose, easy to land on by accident**: `https://kaikki.org/dictionary/<Language>/
     kaikki.org-dictionary-<Language>.jsonl(.gz)` (e.g. `.../French/`, `.../Spanish/`) - this is the *English*
     Wiktionary edition's own documentation of foreign words, filtered to your target language. It looks like
     exactly what you want (a per-language kaikki page, a working `.jsonl.gz` download) and produces real,
     valid-looking output either way - the only way to tell you have the thinner source is to notice the file
     is suspiciously small. **Before trusting either file, `curl -I` both URLs and compare sizes** - a large
     gap (French's own real numbers: 714.6MB native vs. 56.5MB English-coverage, a 12x difference) is the tell.
     If they are close in size (Spanish's own case: 99.3MB vs. 91MB), the native one is still correct - prefer
     it on principle, not only when the size gap makes the mistake obvious. **The comparison can also go the
     other way, confirmed real for two languages, not a fluke**: Portuguese's own native file (35.4MB) and
     Italian's own (40.0MB) are each *smaller* than their respective wrong English-coverage files (54.2MB/
     74.2MB) - the reverse of French's/Spanish's/Dutch's own "native always bigger" pattern. The rule is still
     unconditional regardless of which direction the gap runs: always use the native `downloads/<code>/` file
     when `rawdata.html` lists it, never pick the larger file "because it looks more complete."
   - Ask the model directly "what part(s) of speech does this word have in \<language\>" only for words the
     Wiktionary extract itself does not resolve (unlike German's own retrofitted D-368 sweep, which had to lean
     on an error-prone `+n`/`+en` spelling heuristic, `Krieg`/`kriegen` vs. `Krieg`/`Kriege`,
     indistinguishable from spelling alone) - direct LLM POS questions sidestep that whole class of false
     positive for the remainder.
   - **Mandatory, easy to forget precisely because it is cheap: tag `PREPOSITION` from the same extract's own
     closed-class `pos` values (`prep`/`prep_phrase` in kaikki's own vocabulary), not just `NOUN`/`VERB`/
     `ADJECTIVE`.** This is a genuinely closed, small class (dozens to ~150 words depending on the language),
     so it costs almost nothing to include, but it is easy to silently drop if a POS_MAP dict is copied
     without checking every key survived the copy. Verified directly across every language pack this project
     has built so far (French/Spanish/Italian/Dutch/Portuguese all correctly tag `PREPOSITION`, spot-checked
     against each language's own most common prepositions - `de`/`à`/`en`/`avec`/`pour`, `de`/`a`/`en`/`con`/
     `sin`, and more - all present) - the mapping already lives in every `merge_dict.py`'s own `POS_MAP` dict,
     so a new language copying that script correctly gets this for free; the risk is only in a rewritten or
     partial `POS_MAP` silently missing the `prep`/`prep_phrase` -> `PREPOSITION` entries.
     **A real exception, found while building Turkish (D-449) - check for it, do not assume every language
     has this tag at all**: a postpositional language (adpositions follow the noun rather than precede it -
     Turkish is the case confirmed so far) may have NO `prep`/`prep_phrase` pos value anywhere in its own
     kaikki extract, because that closed class is tagged inconsistently across `particle`/`adv`/`conj`/
     `noun`/`adj` instead, often on words that already carry a real, competing sense under one of those tags.
     Do not force a curated exception list to fill this gap unless you can verify every candidate's own
     competing senses with real fluency in the language - confirmed directly for Turkish's own best-known
     postpositions (`sonra`/`doğru`/`karşı`/`dolayı` all carry real noun/adjective/adverb senses in the same
     data) that this is a genuine judgement call, not a mechanical one. Report 0 `PREPOSITION` rows honestly
     rather than guessing at a list.

4. **Wortfamilien / lemma completion via Wiktionary, with a mandatory bare-noun safety check.** Generate full
   inflectional paradigms (verb conjugations, noun declensions/plurals, adjective degree/declension) and link
   every generated form back to its lemma (the `lemma` column, D-412), from the **same native-language
   Wiktionary extract step 3 already fetched** - one parse, feeding both steps, not a second download.
   `dictionaries/de/extract_wiktionary_*.py`, `dictionaries/el/extract_wiktionary.py`/`merge_wiktionary.py`,
   and `dictionaries/en/extract_wiktionary.py`/`merge_wiktionary.py` are real, checked-in reference
   implementations to adapt, not just a description - read them before writing your own; prefer the Greek
   one's *generic* per-form extraction (`word<TAB>form`, many rows per lemma, grouped back at merge time) over
   English's own fixed-named-slot approach (`s_form`/`ing_form`/`past`/`participle`) unless your language's own
   morphology is genuinely as small and regular as English's - German/Greek/French/Spanish all needed the
   generic shape. Rule-based generation plus curated exception tables, not individual-candidate review - the
   German/Greek scale (tens of thousands of generated forms) makes manual review of every one infeasible, the
   same conclusion the (now-superseded, deleted) `AdaptKey-Plan-Wortfamilien.md`/`AdaptKey-Plan-Adjektive.md`
   design docs reached.

   **Mandatory, structural check, not a judgement call: after tagging (this step or step 3), no row may carry
   a bare `{NOUN}` tag set - alone, with nothing else - in a language whose step-8 decision (below) is "does
   not capitalise common nouns."** This is not optional or "usually fine": English's and Greek's own
   already-shipped `merge_wiktionary.py` scripts had no such check at all - `add_tag()` simply adds whichever
   POS a Wiktionary entry documents, discarding `OTHER`, with no regard for how rare or archaic that sense is
   relative to the word's actual everyday use. Real, measured consequence, found only by directly grepping the
   shipped data rather than trusting the pipeline had worked: 36,580 rows in English's bundled `dict.tsv` and
   46,608 in Greek's carried a bare `NOUN` tag this way, including ordinary function words with one genuine but
   vanishingly rare technical/archaic noun sense Wiktionary happens to document (`and`/`or` as logic-gate
   nouns, `he`/`it` as rare informal nouns, `were` as a homograph of an unrelated word, and more) -
   `CapitalisationEngine`'s own rule 3 (`isNounOnly -> true`, D-461) reads *only* the tag set, never frequency or
   how central that sense actually is, so every one of these would auto-capitalise on ordinary typing. Enforce
   the fix as one unconditional, mechanical step over the *entire* output, not a per-word review: any row whose
   final tag set is exactly `{NOUN}` gets `OTHER` added (`{NOUN, OTHER}`) - safe and cheap, since it only ever
   suppresses rule 3's forced capitalisation and never removes the real `NOUN` signal A-05's split-safety gate
   and this same step's own lemma-linking still depend on.

   **D-461 changed how `PROPER_NOUN` interacts with this - read it before applying the step above to a
   proper-noun row.** This guide used to say such a row was "correctly unaffected either way, since
   `isProper` forces capitalisation regardless of language". That is no longer true: `isProper` is not an
   independent branch any more. `CapitalisationEngine.isNounOnly` capitalises a word exactly when its tag
   set contains nothing but `NOUN`/`PROPER_NOUN`, so a proper noun carrying any further tag falls through to
   rule 5 like any other ambiguous word. Consequences for a contributor:
   - Apply the mechanical `{NOUN}` -> `{NOUN, OTHER}` step **only** to rows without `PROPER_NOUN`. Adding
     `OTHER` to a proper-noun row now switches its capitalisation off, which is almost never what you want.
   - A genuine proper noun must end up tagged `PROPER_NOUN` (alone, or with `NOUN`) and nothing else. If your
     extraction hands it a spurious `OTHER`/`ADJECTIVE` from corpus noise, strip that - German needed exactly
     this for 57 rows (`Ben`, `Nova`, `Terra`, ...) and English for five (`German`, `Jewish`, `Mussolini`,
     `Lindy`, `Frenchy`).
   - A word that genuinely *is* both a proper noun and something else (a surname that is also an ordinary
     adjective) is meant to stay ambiguous. Leave it; W-04 learns the user's own preferred casing from real
     use. Do not "fix" it in either direction.

   For a language whose step-8 decision *is* "capitalises common nouns like German" (rare - German is the
   only one so far), the `{NOUN}` -> `{NOUN, OTHER}` step does not apply at all; say which case you are in,
   explicitly, in your PR, the same way step 8 already asks you to. Such a language must also pass
   `--capitalises-nouns` to `dictionaries/quality_gate.py`, whose bare-NOUN check encodes the *other*
   convention and would otherwise report every correctly-tagged noun as a violation.

   **Keep `bigram.tsv` next to `dict.tsv` (D-584).** When the sibling file exists, the gate also runs the
   bigram hygiene - orphan rows (runtime-folded lookup, must be 0), non-alpha keys (letters/apostrophes
   only, must be 0) and the de<->en foreign-leakage screen - see §7c's Q11 class for the per-check
   rationale and the calibration rules. A language without a bigram table skips the block; a language
   with one now owes it the same cleanliness as its dict.

   **Run `dictionaries/lemma_check.py` alongside it (D-467).** `quality_gate.py` only verifies that no
   `lemma` value points at a word that does not exist; this one checks the defects that survive that -
   self-links, cycles (A is an inflection of B and B of A), and chains (the lemma itself has a lemma). All
   three are wrong regardless of language, and chains matter concretely: the app resolves a word family with
   a single hop, so an intermediate link hands two members of one real family two different family keys and
   D-404 Tier 2's veto silently stops working. Its optional `--suspects` screen (a form far more frequent
   than its own base) is a *screening* signal only - a suppletive paradigm looks exactly the same, so treat
   every hit as something to read, never as a verdict.

   **Mandatory, structural check, not a judgement call, added after D-447 (Dutch): sanity-check every
   calibration ratio's own magnitude before trusting the generated-form frequencies it drives - a ratio
   nowhere near 1 (well above ~2-3x or well below ~0.05x) is a signal something upstream is extracting the
   wrong text, not a real fact about the language.** Two real, previously-shipped bugs share this exact
   symptom and were both only caught this way, not by the pipeline "running cleanly": French's own D-444-
   followup found a ~163x verb ratio caused by naively splitting a combined-pronoun-slot notation
   (`"il/elle/on mange"`); Dutch's own D-447 found a ~173x verb ratio caused by a *different* root cause with
   the identical symptom - `last_token()` (the recovery helper both bugs' own fixes use) assumes the
   grammatically real word is the *last* whitespace-separated token of a multi-word form, which holds for
   French's own pronoun-prefix pattern but is the *opposite* of Dutch's own periphrastic-tense shape (e.g.
   `"ingebakerd zullen hebben"` - future perfect infinitive - or a separable verb's single-clause form like
   `"baker in"`, verb stem first, particle last) - applied there, it silently extracted a common auxiliary/
   particle (`"hebben"`/`"worden"`/`"zijn"`/a separable prefix) as if it were a genuine inflected form, and
   that word's own astronomical standalone frequency poisoned the ratio. **Do not assume `last_token()` is
   safe to reuse as-is for a new language just because it already exists** - check a real sample of that
   language's own multi-word forms first (which word is grammatically "the real one" - first or last?) before
   deciding whether to reuse it, adapt it, or - as Dutch's own fix does - skip the recovery entirely and treat
   any whitespace-containing raw form as out of scope (safe by construction, and often loses nothing real:
   Dutch's own genuinely useful single-word forms were already present as their own separate entries). **A
   third real example, found while building Turkish (D-449), confirms this is not only a multi-word-form
   problem**: an adjective calibration ratio of ~3105x was traced to a single mistagged entry (`"obez"`)
   whose own `forms[]` documented the analytic comparative/superlative marker word (`"daha"`/`"en"`, which
   Turkish ordinarily writes attached to the adjective - `"daha X"`/`"en X"`) completely bare, unlike every
   other sampled adjective - a source annotation inconsistency (confirmed: 2 of 21,994 comparative/
   superlative forms in the whole file), not a multi-word-splitting decision at all. The lesson generalises
   beyond `last_token()` specifically: **always pull the real raw JSON for the actual outlier pair before
   accepting or dismissing it** - a ratio-sanity failure can come from a systemic shape decision (French's/
   Dutch's own bugs) or a single mistagged source entry (Turkish's own), and only reading the real entry
   tells you which.

   **A related, separate class of real bug worth checking for on any language with its own special casing
   rules, found the same round (D-449, Turkish)**: ordinary `str.lower()`/`str.upper()` in your own
   extraction scripts can silently produce a *plausible-looking but wrong* word for a language whose casing
   rules differ from the ASCII default. Turkish's own dotted/dotless İ/I pair is the concrete, confirmed
   case: Unicode's default casefolding maps ASCII `"I"` to dotted `"i"`, but Turkish requires `"I"` -> dotless
   `"ı"` - so a naive `.lower()` in your own script (not the app's own runtime, which is a separate, later
   question - see step 8's own capitalisation-applicability decision) can corrupt a word's spelling in the
   dictionary itself before it ever reaches the app. Check whether your target language has any such
   locale-specific casing quirk before trusting your own extraction script's `.lower()`/`.upper()` calls, and
   write a small language-specific case-mapping helper if it does (see `dictionaries/tr/extract_wiki_dump.py`'s
   own `turkish_lower()` for a real, checked-in reference implementation) - verify it against a few real
   words directly (e.g. confirm `"IŞIK".lower()` produces `"ışık"`, not `"işik"`) rather than assuming
   Python's own default is safe for every language.

5. **AltGr / long-press hint set (`hints.tsv`) and the diacritics table (`diacritics.tsv`, D-436) - one
   research pass, two files.** More automatable than an earlier draft of this guide assumed, for one large,
   common case: a Latin-script language whose own special characters are diacritic variants of an existing
   Latin letter - Turkish `ğ ş ı`, Polish `ł ż ń ć ś`, French `é è ê ë`, and similar - maps unambiguously onto
   that base letter (`ğ`/`ş` belong to `g`/`s`, `ł` to `l`, exactly the same relationship `ä`/`ö`/`ü` already
   have to `a`/`o`/`u` in German's own set). An LLM can draft this base-letter -> variants list directly and
   reliably, since which base letter a diacritic belongs to is never in question - the same list answers both
    files at once: `diacritics.tsv` wants the *complete* variant set per base letter (D-436's own
    `DataDiacriticFolding` handles several variants on one base letter natively, e.g. French's `e`), while
    `hints.tsv` carries the variants your language's users actually need on the keyboard: since D-497 a
    value may be a comma-separated variant list (`e=ę,ė` - a real popup, first variant pre-selected), so a
    diacritic-rich language is no longer forced to pick a single representative symbol per key. Keep the
    list short - two variants is the natural shape (the third and rarer ones belong in `diacritics.tsv`
    alone, which drives correction matching, not keying) - and keep the rest of `hints.tsv`'s symbol/
    punctuation choices (currency signs, quotation marks, math symbols) flagged for a human/native check,
    since those are a genuine UX judgement call about what that language's users actually reach for day to
    day, unlike the diacritic mapping, which can be trusted.

6. **Abbreviation list (`abbreviations.tsv`, D-434, §3).** Have the model draft a first list of the
   sentence-final-period abbreviations actually used in the target language (the German list itself,
   `Abbreviations.GERMAN`, is a real reference example of the shape/size to aim for). Low risk even before
   it is exhaustive - see §3's own note on what getting this wrong actually costs.

7. **Confusables / keyboard-adjacency risk scan.** Needs the language's own actual keyboard geometry, so it
   only makes sense once §0/§5's layout question is settled. Mirrors the method D-304/D-330-followup used for
   German's own possessive-determiner collisions: for pairs of real, frequent words that are a single
   keyboard-adjacent-key substitution apart (via `KeyboardProximity.kt`'s real adjacency grid), check the
   live `CorrectionConfidence` formula for whether one could silently and wrongly autocorrect into the other,
   and blacklist the genuine risks. This is the mechanism `AdaptKey-Progress.md`'s open TODO ("
   `seedBundledBlacklist`'s cross-language-confusables set is German-only") is asking a future language to
   extend - see item 9 below for why doing so still needs a real Kotlin `LanguageRules` implementation today,
   not just a data file.

8. **Capitalisation-rule applicability - an explicit decision, not a silent default.** §6 rules 3/4 (automatic
   noun capitalisation) are a German-specific orthographic convention, not a universal one. Decide
   consciously whether the target language shares it: if not, still tag nouns accurately in step 3 (other
   mechanisms, e.g. A-05's split-safety gate, read the `NOUN` tag independent of capitalisation), but the
   language simply never triggers rules 3/4's automatic capitalisation in practice, precisely because "noun"
   there does not imply "always capitalised" the way it does in German. Write this decision down in your PR -
   do not let a future reader assume it was silently inherited from German's own behaviour.

9. **`LanguageRules` (§4's own D-410 seam, `language/LanguageRules.kt`) - naive-fill where genuinely possible,
   left `NoOpLanguageRules` everywhere else, and say so explicitly.** Today only German has a real
   implementation (`GermanRules`); every other language silently gets the no-op default (every check answers
   "does not apply"). Of its nine hooks, three are plain factual questions an LLM can answer directly and
   safely: `decimalCommaGluesDigits()` (does this language write decimals with a comma or a point - a simple
   locale fact), `timeSuggestionWord()` (the S-08-style word, if any, this language's speakers write after a
   clock time - `null` is a perfectly correct answer for most languages), and `bundledConfusablesBlacklist()`
   (directly reuses step 7's own scan output). The other six -
   `blocksAsSplitPrefix`/`blocksAsFeminineAgentException`/`blocksAsCompoundPrefix` (A-05's German-compounding-
   specific split vetoes) and `isPlausibleVerbInflection`/`isPlausibleAdjectiveComparative`/`splitCompound`
   (regular-inflection/compound recognition) - encode real, language-specific grammatical algorithms, not data
   lookups; an LLM can only draft a first attempt at these for a human who actually knows the language's
   grammar to rework, and most contributed languages will legitimately ship with `NoOpLanguageRules` doing
   nothing for these six until someone invests that real grammar-engineering effort. That is a documented,
   accepted degraded state (exactly what `NoOpLanguageRules`'s own KDoc already describes), not a defect to
   silently paper over with a naive implementation that gets the grammar wrong. **This hook, unlike every
   other file in §3, still requires an actual Kotlin class and a PR even for the three naively-fillable
   answers** - there is no data-file mechanism for `LanguageRules` today (the D-434 pipeline step 6 above is
   the closest recent precedent for what turning it into one would look like, if a future round takes that on).

10. **Character-trigram profile data (§6, `language_profiles.tsv`) - worth closing in the same pass.** The
    builder script for this is documented as "a known gap, not a design choice" (§6 above); since you are
    already building a full pipeline, generate this alongside everything else rather than leaving language
    detection (A-03) degraded for your language too. Match `language/CharNgrams.kt`'s normalisation
    byte-for-byte (§6's own warning) or the classifier's accuracy collapses silently.

11. **The mandatory gate: a real speaker's sanity sample, before calling any of the above "pretty good."** An
    LLM pipeline has no ground truth of its own to check itself against. Before publishing, have someone who
    actually speaks the language (does not need to be a programmer) spot-check a genuine random sample across
    several frequency bands - noise survived removal, POS tags plausible, no obviously wrong autocorrect
    pairs. A confidently-shipped, silently-wrong dictionary is worse for that language's users than shipping
    no dictionary at all (§0's own honest "typable, no smart features" fallback tells the truth about its own
    limits; a wrong dictionary does not). Do not skip this step because every earlier step ran cleanly - a
    clean pipeline run is not the same thing as a correct one.


---

## 9. Translating the app's own screens (`values-xx`) - a separate, much smaller job

Everything above is about how the keyboard *types*. The app's own screens (settings, onboarding, dialogs, the
calibration flow) are translated separately, and that job does **not** need a dictionary, a keyboard layout
or any Kotlin.

**Where the strings live.** `app/src/main/res/values/strings.xml` is the English reference and the fallback
(about 340 strings). Every supported language has its own `app/src/main/res/values-xx/strings.xml`. The UI
language follows the *system* language (or, on Android 13+, the per-app language chosen under Settings ->
Info -> "App language"); it is independent of which input languages are installed. UI strings are deliberately
**not** part of a language pack - the pack-download screen is itself UI, and Android resolves `@string`
references in preference screens from the APK's own resources.

**Status of the existing translations.** English, German and Greek are maintained by the maintainer. Every
other language currently has a **draft translation written by an AI assistant**, not reviewed by a native
speaker. They are meant to be good enough to use and easy to improve - if you speak the language and a string
reads wrongly, awkwardly or is simply mistranslated, fixing it is the most useful contribution you can make.
Open an issue with the string name (`d353_autocorrect_aggressiveness_title`, ...) and your wording, or send a
pull request that edits `values-xx/strings.xml` directly. Unlike a dictionary (§8, step 11), a UI draft does
not need a speaker's sign-off before it ships; it is corrected as people notice.

**Rules when editing a translation.**

- Keep every `name="..."` exactly as in English, and keep every format placeholder (`%1$s`, `%2$s`, `%1$d`)
  and every `\n` escape. Word order around a placeholder may change; the placeholder itself may not.
- A literal apostrophe inside a value is written `\'` in the XML (or use the typographic `’`).
- Do not translate `app_name` / `ime_name`, code identifiers, licence names or the short feature IDs in
  brackets such as `(D-32)` or `(L-02)`.
- Filipino uses the resource directory `values-fil` (Android resolves the system locale `fil`), although its
  language-pack code is `tl`. Every other directory uses the pack code, e.g. `values-nb` for Norwegian Bokmål.

**Adding the UI for a new language** (do this in the same change that adds the `Language` enum entry, §2):

1. Copy `values/strings.xml` to `values-xx/strings.xml` and translate the values.
2. Add `<locale android:name="xx" />` to `app/src/main/res/xml/locales_config.xml` (this is what makes the
   language appear in Android 13+'s per-app language list).
3. Run `:app:testDebugUnitTest --tests "*UiLocaleConsistencyTest*"`. It fails if a translation misses or adds a
   string name, changes a format placeholder, if `locales_config.xml` does not list exactly English plus the
   translation directories, or if a language in the `Language` enum has no UI translation at all.

A string that is missing from a `values-xx` file falls back to English at run time, so an unfinished
translation is never a crash - but the test above still fails, so a half-translated language cannot be merged
by accident.

**When you add or change a string in the app**, add it to *all* locale files in the same change (an AI
assistant may draft the translations; mark them as drafts in the pull request). The store listing under
`fastlane/metadata/android/<locale>/` is translated the same way and is likewise welcome as a contribution.
