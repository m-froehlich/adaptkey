# Third-party data credits

AdaptKey bundles data derived from third-party sources. The application source code and these derived
data files are distinct works under distinct licences.

## Language dictionaries (`app/src/main/assets/en/dict.tsv`, `bigram.tsv`; `dictionaries/<code>/`, `language-packs/adaptkey-lang-<code>.zip`)

**Only English (`en`) ships bundled inside the APK** (`app/src/main/assets/en/`) - the one language
`DictionaryLoader.BUNDLED_LANGUAGES` always guarantees is present, so the app is typable the moment it is
installed with no download. Every other language listed below - German and Greek included, both bundled
in earlier releases before the D-280 language-pack system existed - is a separate, optional download
(`language-packs/adaptkey-lang-<code>.zip`, installed via Settings → Languages) built from working files
kept in this repository under `dictionaries/<code>/`. As of this writing, **30 downloadable languages**
are available, alongside the bundled English:

Azerbaijani (`az`), Bosnian (`bs`), Croatian (`hr`), Czech (`cs`), Danish (`da`), Dutch (`nl`),
Estonian (`et`), Finnish (`fi`), French (`fr`), German (`de`), Greek (`el`), Hungarian (`hu`),
Indonesian (`id`), Italian (`it`), Latvian (`lv`), Lithuanian (`lt`), Malay (`ms`),
Norwegian Bokmål (`nb`), Polish (`pl`), Portuguese (`pt`), Romanian (`ro`), Russian (`ru`),
Serbian (`sr`), Slovak (`sk`), Spanish (`es`), Swahili (`sw`), Swedish (`sv`), Tagalog (`tl`),
Turkish (`tr`), Ukrainian (`uk`), Uzbek (`uz`).

Every one of these dictionaries - word lists, frequencies, part-of-speech annotations, bigrams, and
(where present) `lemma`/word-family links - was derived by AdaptKey from the text of **Wikipedia**, each
language's own `pages-articles` dump, and for most of them additionally from that language's own
**Wiktionary** coverage (via the [kaikki.org](https://kaikki.org/) `wiktextract` project - MIT-licensed
tool, CC BY-SA/GFDL-licensed underlying Wiktionary content) for real part-of-speech tags and inflected
word-family forms. See each language's own entry in `app/src/main/kotlin/de/froehlichmedia/adaptkey/
dictionary/LanguagePackCatalog.kt` and `AdaptKey-Progress.md`'s own D-4xx/D-450-followup entries for the
exact source (native vs. English-Wiktionary-coverage fallback), corpus size, and build method used for
that specific language - they were not all built the same way or to the same depth of native-speaker
review, and those per-language entries say so honestly rather than implying uniform quality.

- Source: Wikipedia — https://www.wikipedia.org/ (dumps: https://dumps.wikimedia.org/) and, for most
  languages, Wiktionary via kaikki.org — https://kaikki.org/dictionary/rawdata.html
- Licence of the source text and of these derived data files:
  **Creative Commons Attribution-ShareAlike 4.0 (CC BY-SA 4.0)** —
  https://creativecommons.org/licenses/by-sa/4.0/ (Wiktionary content is dual CC BY-SA/GFDL; the
  `wiktextract` extraction tool itself is MIT-licensed)
- These derived `dict.tsv` / `bigram.tsv` (and, where present, `hints.tsv` / `diacritics.tsv` /
  `abbreviations.tsv`) files are therefore licensed under **CC BY-SA 4.0**. If you redistribute them
  (the bundled English copy ships inside the APK; every language's own working files and built archive
  ship in this repository), keep this attribution and license them under CC BY-SA 4.0 (or a compatible
  licence). This ShareAlike obligation applies to the data files only; it does not affect the licence of
  the AdaptKey source code.

Additional sources of the **German** dictionary (D-688):

- **german-pos-dict** — https://github.com/languagetool-org/german-pos-dict (LanguageTool; originally exported from
  Morphy, http://morphy.wolfganglezius.de/, extended by http://korrekturen.de/flexion). Licence: CC BY-SA 4.0. Used in
  `forms.tsv` to fill gaps, to order variants and to cross-check the Wiktionary data.
- **wordfreq 3.1.1** by Robyn Speer — https://github.com/rspeer/wordfreq. Licence of the data: CC BY-SA 4.0. Used to select
  everyday, finance, politics and IT words for `dict.tsv` and to estimate their frequencies. According to its notice,
  wordfreq contains data derived from Google Books Ngrams (http://books.google.com/ngrams), the Leeds Internet Corpus,
  Wikipedia, ParaCrawl (https://paracrawl.eu), OPUS OpenSubtitles 2018 (http://opus.nlpl.eu/OpenSubtitles.php, originating
  from http://www.opensubtitles.org/) and the freely available SUBTLEX word lists, among them SUBTLEX-DE, by Marc Brysbaert
  et al. (http://crr.ugent.be/programs-data/subtitle-frequencies).

Additional sources of the **other** dictionaries (D-688):

- **Word families** (`forms.tsv`, lemma links, categories): Wiktionary via kaikki.org, dumps of 2026-10-30, CC BY-SA 4.0. The exact file
  is the `source` in each `dictionaries/<code>/forms_config.json`; Indonesian, Malay and Portuguese additionally use the
  English edition's file of the language. Croatian, Bosnian and Serbian share the Serbo-Croatian one.
- **Frequencies and everyday words**: wordfreq 3.1.1, see above, CC BY-SA 4.0. Not for Azerbaijani, Estonian, Swahili and Uzbek, which it
  does not have.
- **More word families** (`forms.tsv`, read by `dictionaries/more_sources.py`):
  - Czech, Dutch, French, Greek, Italian, Polish, Russian, Spanish and Turkish: additionally the **English Wiktionary**'s entries for these languages, via
    kaikki.org, dumps of 2026-10-30. Licence: CC BY-SA 4.0.
  - Croatian and Bosnian: **Inflectional lexicon hrLex 1.3**, Serbian: **Inflectional lexicon srLex 1.3** (put into Cyrillic), by Nikola Ljubešić,
    CLARIN.SI, http://hdl.handle.net/11356/1232 and http://hdl.handle.net/11356/1233. Licence: CC BY-SA 4.0. For Croatian and Bosnian both lexicons also
    give words of `dict.tsv` and their frequencies, which are counts of the web corpora hrWaC and srWaC.
  - Slovenian: **Morphological lexicon of Slovene Sloleks 3.1**, by Jaka Čibej, Kaja Gantar, Kaja Dobrovoljc, Simon Krek, Peter Holozan, Tomaž Erjavec,
    Miro Romih, Špela Arhar Holdt, Luka Krsnik and Marko Robnik-Šikonja, CLARIN.SI, http://hdl.handle.net/11356/2080. Licence: CC BY-SA 4.0. Also the
    source of the words in `dict.tsv` and of their frequencies, which are counts of the corpus Gigafida 2.0. The English Wiktionary's Slovenian part, via
    kaikki.org, adds a few words; the word pairs come from the Slovenian Wikipedia, dump of 2026-12-01, CC BY-SA 4.0.
  - Latvian: **Tēzaurs.lv 2026 (Summer Edition)**, © Artificial Intelligence Laboratory, IMCS, University of Latvia, 2009–2026,
    http://hdl.handle.net/20.500.12574/160. Licence: CC BY-SA 4.0.
  - Estonian, Slovak, Serbian, Indonesian and Malay: **Wikidata lexemes**, https://www.wikidata.org/wiki/Wikidata:Lexicographical_data,
    dump of 2026-12-23. Licence: CC0 1.0.
  - Slovak and Lithuanian: the training parts of the **Universal Dependencies** treebanks Slovak SNK and Lithuanian ALKSNIS,
    https://universaldependencies.org/treebanks/sk_snk and https://universaldependencies.org/treebanks/lt_alksnis. Licence: CC BY-SA 4.0.
  - Tagalog verbs, adjectives and nouns: the training part of the **Universal Dependencies** treebank Tagalog NewsCrawl by Elsie Marie Or,
    Angelina Aquino and Lester James Miranda, https://universaldependencies.org/treebanks/tl_newscrawl. Licence: CC BY-SA 4.0. Changed: only
    words with their base form and function are used, no sentences are contained.
  - French and Italian words with an apostrophe (`apostrophe_words.tsv`, `apostrophe_pairs.tsv`): counted in the sentences of **Tatoeba**,
    https://tatoeba.org, export of December 2026, written by its contributors. Licence: CC BY 2.0 FR. Only counts are used, no sentences are contained.
  - Malay and Indonesian: **MALINDO Morph** by Hiroki Nomoto, Hannah Choi, David Moeljadi and Francis Bond (LREC 2018),
    https://github.com/matbahasa/MALINDO_Morph. Licence: CC BY 4.0. Changed: only its printed-dictionary words and their regular forms are used.

The extraction scripts (`dictionaries/<code>/extract_wiki_dump.py`, `extract_wiktionary.py`,
`merge_dict.py`, `merge_wiktionary.py`) are kept in this repository, one set per language, rather than as
a single throwaway builder - each language's own real orthography (stress marks, casing rules, apostrophe
conventions, and more) needed its own real, documented handling, not a one-size-fits-all script. Older
languages' own dictionaries (German, English, Greek) were originally built by an earlier, since-replaced
throwaway builder; casing statistics from running text were used to derive the noun/proper-noun tags used
by the capitalisation rules (§6) before the current per-language pipeline existed.

## Language-detection profiles (`app/src/main/assets/language_profiles.tsv`)

The character-n-gram language-identification profiles (A-03) come from two different sources depending
on when each language was added:

- The original eight languages (German, English, Greek, French, Spanish, Italian, Dutch, Portuguese)
  were derived from the **Universal Declaration of Human Rights (UDHR)**, which is in the public domain.
  - Source: UDHR — https://www.un.org/en/about-us/universal-declaration-of-human-rights
    (via the machine-readable collection at https://github.com/eric-muller/udhr)
- Every later addition's profile (`dictionaries/build_language_profiles.py`) is instead built directly
  from that language's own real Wikipedia-derived `dict.tsv` word-frequency table (see the language
  dictionaries section above) - the same CC BY-SA 4.0 Wikipedia source, not UDHR text. This covers every
  language added from the D-450 round onward, including Russian, Ukrainian, Serbian, and Azerbaijani.
- These derived profiles are distributed as part of AdaptKey, either way.

## Emoji dataset (`app/src/main/assets/emoji_dataset.tsv`)

The emoji panel's dataset (L-03). **Code points only - no emoji artwork is bundled.** The panel
delivers raw Unicode code points via `commitText`; the receiving app/font does all rendering, so
no emoji image/font licence (e.g. Noto's OFL/Apache) applies to this app at all. Since D-664 the
dataset is not hand-curated any more: it is generated from Unicode's official RGI list
(`emoji-test.txt`, build 2026-04-30, 3,963 fully-qualified entries - which excludes the Component
group and every non-RGI form by construction) and carries the full set incl. all skin-tone,
keycap, ZWJ and flag sequences, grouped by AdaptKey's own nine categories with the file's ASCII
subgroup labels as a third column. The grouping is AdaptKey's own work.

- Source: Unicode `emoji-test.txt` — https://www.unicode.org/Public/emoji/latest/emoji-test.txt
  (build date 2026-04-30, 22:40:18 GMT; the "latest" path is the only stable URL since Emoji 16.0,
  the versioned directories 404)
- Licence of the source and of this derived file: **Unicode License v3** —
  https://www.unicode.org/license.txt
- Builder: `scratchpad/build_emoji_dataset.py` (kept in-repo; the raw emoji-test.txt is not
  committed - script + derived output are, reproducible from the repository)

## Emoji search terms (`app/src/main/assets/en/emoji.tsv`; `emoji.tsv` in `dictionaries/<code>/` and in the language packs)

The search terms of the emoji search (L-03, D-317, D-703) for English and every language pack come from the **Unicode CLDR**, release
49.1: `common/annotations` and `common/annotationsDerived` of each language, and for the Danish flags the territory names of
`common/main/da.xml`.

- Source: Unicode CLDR — https://github.com/unicode-org/cldr
- Copyright © 1991-2026 Unicode, Inc.
- Licence: **Unicode License v3** — https://www.unicode.org/license.txt. This also applies to the `emoji.tsv` inside each language pack,
  unlike the CC BY-SA 4.0 dictionary files beside it; the file itself carries the notice.
- Changed: skin tones are collapsed, Latin letters inside Cyrillic words are replaced, a few missing entries are filled in, and AdaptKey's
  own everyday words are added (`dictionaries/<code>/emoji_extra.tsv`).
- Builder: `dictionaries/build_emoji.py`; the downloaded files are cached in `scratchpad/cldr/` and not committed.

## Tier-3 mini-LLM runtime and model (`app/src/main/cpp/llama.cpp/`; the user-provided `model.gguf`)

Since the Qwen3 model-transfer round (the qwen3-model-transfer plan), the tier-3 mini-LLM runs on
**llama.cpp** (release v1.1.1), vendored as plain source under `app/src/main/cpp/llama.cpp/` and built
from source by the app's own CMake/NDK build - no prebuilt binaries ship (the F-Droid scanner and the
reproducible build both require source). The runtime's GGUF format carries the tokenizer itself, so
no separate tokenizer asset ships any more - the former ONNX stack's bundled SmolLM2 tokenizer files
left with that stack's removal (M5).

- Source: https://github.com/ggml-org/llama.cpp (release v1.1.1)
- Licence: **MIT** — https://github.com/ggml-org/llama.cpp/blob/master/LICENSE

The model itself is the **Qwen3-0.6B-Base** GGUF conversion by mradermacher. Like the ONNX weights
before it, it is **not** shipped with the app; the user downloads it via the browser (the app has no
internet permission) and imports it into the app's private storage. The Apache-2.0 licence carries
through the conversion's documented `base_model` chain.

- Base model: https://huggingface.co/Qwen/Qwen3-0.6B-Base
- GGUF conversion: https://huggingface.co/mradermacher/Qwen3-0.6B-Base-GGUF
- Licence: **Apache License 2.0** — https://www.apache.org/licenses/LICENSE-2.0
