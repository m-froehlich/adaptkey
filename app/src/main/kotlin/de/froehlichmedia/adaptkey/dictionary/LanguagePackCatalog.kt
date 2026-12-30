// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import de.froehlichmedia.adaptkey.download.DownloadSources
import de.froehlichmedia.adaptkey.language.Language

/**
 * D-280: the languages with a real, hosted language-pack archive today, and where to download each one
 * from - kept as plain data (rather than built inline in
 * [de.froehlichmedia.adaptkey.settings.LanguagePacksActivity]) so the list itself is unit-testable, and so
 * that adding a language contributed later (see the language-contribution guide) is a one-line addition
 * here rather than a UI change.
 * 
 * Deliberately does **not** list every [Language] enum value - [de.froehlichmedia.adaptkey.language.
 * Language.ITALIAN]/`DUTCH`/`PORTUGUESE` are already fully typeable (the ordinary Latin
 * [de.froehlichmedia.adaptkey.keyboard.LayoutRegistry] default needs no new layout code for any of them),
 * but none has an actual dictionary built and hosted yet - offering a download button with nothing behind
 * it would be worse than not listing them at all. `FRENCH` (D-441) and `SPANISH` (D-443) have already
 * moved from that state to a real, listed entry below.
 */
object LanguagePackCatalog {
    
    /**
     * One installable language pack.
     * 
     * @property language the language this pack seeds a dictionary for
     * @property version D-307: this pack's own version, bumped by hand whenever its *hosted* content
     *           actually changes (a dictionary-data fix like D-306, a new/updated bigram set, ...) -
     *           compared against [de.froehlichmedia.adaptkey.language.InstalledLanguagesStore.installedVersion]
     *           to tell an already-installed device an update exists. Deliberately not tied to the app's own
     *           `versionCode`/`versionName` - a language pack can be revised (or not) independently of any
     *           given app release, and this project's own workflow already bumps *something* on every round
     *           regardless, so a manual per-pack counter is simplest.
     * @property quality D-597: this pack's quality indicator - the sum of the weights of every measure
     *           class booked for this language in `dictionaries/quality_ledger.tsv` (append-only
     *           improvement ledger; see that file's header and the language-contribution guide's own
     *           "Quality ledger" section for the rules). Same compilation model as [version]: a
     *           compiled-in hint of the *available* pack, bumped in the same commit as the version
     *           whenever a ledger booking lands, and pinned by `PackQualityLedgerTest` to exactly the
     *           ledger's column sums so the two can never drift apart. Deliberately NOT the installed
     *           pack's score (nothing displays that; see the plan's §3.7 for the deferred archive-side
     *           extension) and deliberately never fed into the update-available predicate - an update
     *           decision stays purely version-based.
     * @property coreMissing D-600: the core measure classes (the ledger's `core` column - the
     *           typing-behaviour expectation of plan `pack-quality-tier.md`) that the GERMAN
     *           reference has booked and this pack has not. German itself is always empty (it is the
     *           reference and can never show the base notice), English lives in
     *           [BUNDLED_ENGLISH_CORE_MISSING]. Drives the base-quality notice: the packs screen's
     *           dezent per-row label and the fresh-install toast, both non-empty ⇔ notice. Derived
     *           from the ledger by `dictionaries/quality_score.py` in every data round and pinned by
     *           `PackQualityLedgerTest` against the TSV derivation for EVERY entry. Since D-711 every
     *           pack has all of them, so the default is empty; a pack that lacks some MUST name them
     *           or the pin fails in the same commit.
     * @property dataLevel D-688: which kinds of data the hosted pack contains, see [LanguagePackDataLevel]. Like
     *           [version] a compiled-in hint, equal to the third line of the pack's `version.txt`.
     */
    data class Entry(
        val language: Language,
        val version: Int,
        val quality: Int,
        val coreMissing: Set<String> = emptySet(),
        val dataLevel: Int = LanguagePackDataLevel.BASIC
    ) {
        /** D-680: where the zipped pack is, and its checksum. */
        val download: DownloadSources.Download get() = DownloadSources.PACKS.getValue(language)
    }
    
    /**
     * D-600: the bundled English dictionary's [Entry.coreMissing] analogue - English has no [Entry]
     * (never hosted, never installable), so its base-notice state lives in this constant, pinned by
     * `PackQualityLedgerTest` to exactly the ledger's `en`-column derivation like
     * [BUNDLED_ENGLISH_QUALITY] is for the score. Today empty: English books every core class the
     * German reference has - Q01/Q02/Q08/Q09/Q10/Q11/Q12/Q14/Q18 (its own EN-cycle rounds, D-571's
     * contractions, D-584's bigram hygiene, D-591's colloquial register floors, D-616.1's plain-NOUN
     * purge) and, since D-616.2's round decision (2026-12-03), Q07 as a documented "n": the
     * individual-fixes round's material comes only from real typing usage, the user's usage profile
     * (English rarely typed) cannot supply findings, and the append-only rules leave an `n` ->
     * `x` open the moment real findings land (the intake log stays in place). Q17 (the verb-tail
     * purge, D-589) is booked "n" for English the same way - the bundled EN has no minted verb-form
     * tail (the D-568..D-576 rounds pruned that class; its freq-1 remainder is 654 rows, 649 of them
     * ADJECTIVE); since D-707 such a measured class is booked "x". An `n` is not "missing", so it neither books weight nor holds this set open.
     * Never rendered as a fresh-install toast (English is never installed), but shown as the
     * built-in row's dezent base label - empty here, exactly like the German reference row's.
     */
    val BUNDLED_ENGLISH_CORE_MISSING: Set<String> = emptySet()
    
    /** All available language packs, in display order. */
    val ENTRIES: List<Entry> = listOf(
        Entry(
            Language.GERMAN,
            // D-306: dict_de.tsv cleaned of 43 confirmed Wikipedia-extraction-noise entries.
            // D-329: bigram_de.tsv rebuilt without the "mein" -> "kampf" row (D-327's own fix had only
            // corrected the repo source file and the app-side runtime purge, not the hosted archive itself).
            // D-330: "deine" frequency corrected 160 -> 600 (was letting A-01's cost-1/100x override
            // auto-correct it to "seine" every time) and retagged NOUN,OTHER -> OTHER; same fix extended to
            // "deiner"/"deinen"/"deinem"/"deines" against their "seinX" counterparts.
            // D-368: "Weg"/"Stelle"/"Sage" retagged NOUN,VERB (was NOUN / NOUN,OTHER) - these are genuine
            // noun/verb homographs ("ich stelle", "ich sage", "weg sein"), and CapitalisationEngine's own
            // isPureNoun/isAmbiguousNoun split already routes a NOUN,VERB entry to §6 rule 5 (S-06 chip
            // only, never forced) with no code change needed - confirmed directly, not assumed.
            // D-368 (round 2): 27 further weak-verb/noun homographs retagged NOUN,VERB (singular:
            // Frage/Fall/Ende/Liebe/Reise/Suche/Pflege/Sorge/Kauf/Lauf/Glaube/Klage/Schlag/Wache/Wette/Lese;
            // plural: Preise/Ziele/Kämpfe/Spiele/Male/Reize/Rufe/Grüße/Küsse/Schreie; the nominalised
            // infinitive Lachen) plus "dank" gaining the NOUN tag alongside its existing OTHER (the
            // "Dank"/gratitude reading had no tag at all before, unlike the others where only the verb
            // reading was missing).
            // D-368 (round 3): a systematic scan of every NOUN-tagged entry against a hypothesised weak-verb
            // infinitive (own value + "n"/"en") found 10,013 mechanical hits across the whole dictionary -
            // the overwhelming majority explained by a noun's own regular dative-plural form, not a real
            // verb (the German dictionary carried zero VERB tags before D-368, so nothing existing could be
            // cross-checked against). Restricted to the 204 hits at or above CorrectionConfidence's own live
            // NOUN_REFERENCE_FREQUENCY (2000) and reviewed individually; 30 confirmed real and retagged
            // NOUN,VERB - ordinary 1st-person-present/imperative collisions (Teil/Form/Land/Rolle/Zahl/Krieg/
            // Reich/Film/Folge/text/Arbeit/Teile/Sitz/Buch/Bau/Nähe/Bad/Druck/Strecke/Lehre/Mal/Ziel), one
            // 3rd-person-present collision ("Macht" the noun vs "macht" = "er/sie/es macht"), and a newly
            // surfaced class, preterite-form collisions (Stand/Begriff/Schloss/Betrieb/Band/Unterschied/
            // Widerstand - e.g. "Band" vs "band" = preterite of "binden"). Everything below frequency 2000
            // remains open - see AdaptKey-Progress.md's own Open TODOs.
            // D-368 (round 4/5): continued the same systematic scan down through frequency 300 (717 hits in
            // 500-1999, 524 in 300-499) - the false-positive rate held steady (~2%, not falling) since the
            // dominant noise (a noun's own dative plural) is a grammar property, not a frequency one. 26 more
            // confirmed real and retagged NOUN,VERB (86 total now): Park/Rat/Spiel/Rede/Falle/Koch/Ruf/Wende/
            // Grab/Erbe/Boot/Antwort/Gestalt/Wein/Tanz/Gewinn/Ruhe/Heirat/Salz/Pass (1st-person/imperative),
            // Schnitt/Verband/Klang/zwang (preterite - e.g. "Klang" vs "klang" = preterite of "klingen"), and
            // Bitte/vergleiche (both already NOUN,OTHER, upgraded to the specific NOUN,VERB now that the
            // verb reading - "bitten"/"ich vergleiche" - is confirmed). Everything below frequency 300
            // remains open.
            // D-368 (round 6): continued into the 200-299 band (501 hits) - hit rate held at 11/501 (~2.2%),
            // confirming the noise floor is flat rather than tapering off. 11 more confirmed real and
            // retagged NOUN,VERB (97 total now): Rauch/Rate/Box/Ernte/Brauch/Heil/Fülle/Mach/Leid/Decke
            // (1st-person/imperative - "Mach"/"mach" being the colloquial imperative of "machen"), and Drang
            // (preterite - "Drang" the noun vs "drang" = preterite of "dringen"; Drang was already
            // NOUN,OTHER, now NOUN,OTHER,VERB). Everything below frequency 200 remains open.
            // D-368 (round 7): the whole 50-199 band (2,803 hits) reviewed in one sitting per explicit user
            // request. Hit rate ~1.4% (39/2803), slightly below the ~2% seen at higher frequencies but still
            // the same flat-noise-floor shape, not a resumed decline. 39 more confirmed real and retagged
            // NOUN,VERB (136 total now) - almost entirely 1st-person-present/imperative collisions: Halt/
            // Schlaf/Hass/Schau/Schleife/Schmelze/Zeuge/Besuche/Senke/Sing/Weide/Deck/Buche/Wachs/Stoß/
            // Stütze/Tank/Fang/Warte/Schreib/Spende/Pack/Bremse/Kürze/Dreh/Wiege/Scheide/Lade/Blase/Stopp/
            // Schenk/Funke/Bade/Schraube/Hexe, plus four already-NOUN,OTHER entries upgraded to the specific
            // NOUN,OTHER,VERB (Back/backen, Schütze/schützen, Schätze/schätzen, Geh/gehen). Everything below
            // frequency 50 remains open.
            // D-368 (round 8): the entire remaining mechanical candidate pool (5,264 hits across 20-49,
            // 10-19, and 5-9 - the scan found none below frequency 5) reviewed in one sitting per explicit
            // user request to finish the rest at once. Hit rate held flat at ~1.4% (74/5264: 38/2743, 23/2017,
            // 13/504) - the noise floor never fell further down to the lowest frequencies either, confirming
            // this is a permanent property of the dataset, not something later rounds would have made
            // cheaper by waiting. 74 more confirmed real and retagged NOUN,VERB or NOUN,OTHER,VERB (210 total
            // now, all six-plus rounds combined) - the same two shapes as every prior round (1st-person-
            // present on `-e`-nouns, informal dropped-`-e` imperative on stem nouns), including several very
            // common everyday imperatives (Zieh/Hau/Hör/Lach/Wasch/Renn/Spring/Steh/Trink) and a number of
            // dictionary entries that were themselves already lowercase inflected forms mistagged as nouns
            // (danke/wachse/zeichne/störe/schenke/singe/bring/bleib/rette/bezahle - each simply gained the
            // VERB tag alongside its existing noun tag). This completes the systematic D-368 homograph scan
            // that began in round 3: the entire ~120k-row dictionary has now been checked against the weak-
            // verb-infinitive hypothesis end to end.
            // D-402/D-306-followup/D-345 (garbage cleanup): 348 confirmed Wikipedia-extraction-noise entries
            // removed outright from dict.tsv - not retagged, deleted. Covers the entries already named in
            // spec/history (Mur, BDI, Dee outright removed - no English pack exists to blacklist against
            // instead; en/ell/lich/ische, the four confirmed corpus-tokeniser split artefacts from §277;
            // fir, the confirmed "fir"->"dir" autocorrect-noise entry) plus a systematic probe of the whole
            // dictionary for every short (<=5 chars), low-frequency (<=100), pure-OTHER-tagged entry (1,061
            // candidates - OTHER being the catch-all tag where noise concentrates, unlike a specific POS tag)
            // reviewed individually with real linguistic judgement, not a mechanical filter. The large
            // majority of that probe turned out to be genuine German word-forms simply missing a specific
            // POS tag (conjugated verbs, declined adjectives, colloquial contractions, unit abbreviations) -
            // kept untouched. Confirmed removed: literal LaTeX/math markup command names leaked from
            // Wikipedia's math rendering (cfrac/hline/bigl/bigr/nabla/wedge/qquad/bmod/pmod/dotsb/dotsm/
            // vdots/oplus/vdash/sdot/hbar/sinh/cot/cosh/sgn/notin/binom and more), programming/Unix keyword
            // and command-name leaks (void/bool/const/sort/grep/chmod/gzip/xmlns/args/attr/obj/ptr and more),
            // Latin citation-fragment leaks from academic/legal footnotes (iure/quem/sunt/omnes/rebus/causa/
            // civis/bovis and more), other-language function-word leaks (French/Dutch/Scandinavian/Slavic:
            // aux/qui/dans/avec/vous/degli/sopra/dla and more), and Arabic/Sanskrit/other transliteration
            // and IPA-phonetic fragments (ʿAbd/ʿUmar/ḥaqq/kartī/īl and more) - the latter category located
            // programmatically via a "contains a character outside the German alphabet plus recognised unit
            // symbols (µ, ², ³)" filter rather than hand-transcribed, to avoid Unicode transcription errors.
            // Explicitly kept despite superficially looking dubious: heiße (182, OTHER) - genuinely the real
            // word "ich heiße", confirmed real back in §277, not touched. `git diff --stat` confirmed exactly
            // 348 lines removed and nothing else changed.
            // D-402/D-367 (missing-word additions and frequency corrections): 14 genuinely missing words
            // added (drüber/drunter/neulich/vertan/ah/Oh/erstaunlicherweise/aberkennen, plus agentisch and
            // its five regular declined forms) with frequencies calibrated against comparable existing
            // entries, not guessed blind. Five already-present-but-too-rare entries had their frequency
            // raised to escape CorrectionConfidence's log-scaled known-word-override ratio against a much
            // more frequent cost-1 neighbour (the same register-skew shape D-330 first fixed for "dein"):
            // vorm (30->200, vs "Form" 10141), tue (48->250, vs "The" 7983 - German-Wikipedia band/title
            // noise, not itself removed since it is plausibly genuine extraction content), wessen (20->90,
            // no confirmed live collision but far too low for how common the word actually is), aggressiv
            // (80->300, was letting its own inflected form "aggressive" outrank it), and natürlich (707->2500,
            // was letting its own inflected forms "natürliche"/"natürlichen" outrank it). "Nature" (148,
            // NOUN,OTHER - the English-loanword misparse, not the German adverb family) removed outright per
            // the explicit "should not appear at all" instruction; "Natura" (131, the real Natura-2000 nature-
            // reserve term) left alone, now safely outranked by the corrected "natürlich".
            // D-402 (remaining items): "Stk" (350, OTHER) added as its own word - the "Stk." abbreviation
            // itself is a code fix, not a dictionary one (see Abbreviations.kt's own GERMAN set), but the
            // bare word without a trailing period was also missing from the dictionary entirely and is now
            // added alongside it. "Wegerecht" (20, NOUN) added directly, resolving the reported "Wegerecht"
            // -> "We"+"gerecht" split by giving the whole compound its own entry rather than touching "We"
            // (203, NOUN,OTHER, of uncertain but not confirmed-noise status - left alone). Confirmed the
            // other three reported bad splits (Robotische/Scheiße/Traditionell/Beugungen) are now structurally
            // impossible: "Robot"/"Tradition"/"Beugung" remain genuine words, but their other halves
            // ("ische"/"Sc"/"ell"/"en") no longer resolve at all - "ische"/"ell"/"en" removed outright in
            // §301, and "Sc" was never a real dictionary entry.
            // D-330-followup (the full dein-/sein-/mein-/unser-/ihr-/euer- audit): computed every real
            // keyboard-adjacent single-substitution collision across all six German possessive determiners'
            // full declension paradigms (36 forms), using this project's own exact QWERTZ adjacency grid
            // (KeyboardProximity.kt) and CorrectionConfidence's live log-scaled ratio formula, not guessed.
            // Only one genuine risk remained: bare "dein" (139) vs "sein" (28942), score ~0.86, clearing
            // MEDIUM's 0.75 auto-apply threshold - the suffixed deine/deinen/deinem/deiner/deines forms
            // D-330 already fixed all score 0.64-0.68, safely below every level. No other pronoun pair
            // (mein-/ihr-/unser-/euer- against each other or against dein-/sein-) scored above 0.12 anywhere
            // in the full 36x36 comparison. Fixed the one real case the same way as every prior round: "dein"
            // 139 -> 550 (score now ~0.64, matching "deine"'s own already-fixed margin).
            // §306 (v1.0.59): D-412's own sibling tagging round - the ≥2000-frequency band of the
            // German verb-in-OTHER retagging project (73 words OTHER -> VERB, 5 genuine dual-meaning
            // words - sein/einigen/sieben/gleichen/bestimmten - OTHER -> OTHER,VERB, individually
            // reviewed against the real dictionary, D-368-style). 78 rows changed.
            // §307 (v1.0.60): round 2, the 500-1999 band (209 OTHER -> VERB, 18 genuine dual-meaning
            // words OTHER -> VERB,OTHER) - and a tag-order correction, applied retroactively to
            // round 1's 5 dual words too: OTHER always sorts last against VERB (VERB,OTHER, not
            // OTHER,VERB), per explicit user instruction. 227 + 5 rows changed.
            // §308 (v1.0.61): round 3, the 200-499 band (360 OTHER -> VERB, 63 OTHER -> VERB,OTHER) -
            // plus the same tag-order fix retroactively applied to D-368's own 42 pre-existing
            // NOUN,OTHER,VERB entries (-> NOUN,VERB,OTHER), per explicit user request. 423 + 42 rows
            // changed.
            // §309 (v1.0.62): round 4, the 50-199 band (774 OTHER -> VERB, 190 OTHER -> VERB,OTHER),
            // 2290 candidates individually reviewed. 964 rows changed.
            // §310 (v1.0.63): round 5a, the 30-49 sub-band of 10-49 (528 OTHER -> VERB, 100 OTHER ->
            // VERB,OTHER), 1454 candidates individually reviewed. 628 rows changed.
            // §311 (v1.0.64): round 5b, the 20-29 sub-band of 10-49 (532 OTHER -> VERB, 81 OTHER ->
            // VERB,OTHER), 1459 candidates individually reviewed. 613 rows changed.
            // §312 (v1.0.65): round 5c, the 15-19 sub-band of 10-19 (315 OTHER -> VERB, 80 OTHER ->
            // VERB,OTHER), 1165 candidates individually reviewed. 395 rows changed.
            // §313 (v1.0.66): round 5d, the 12-14 sub-band of 10-14 (340 OTHER -> VERB, 53 OTHER ->
            // VERB,OTHER), 1110 candidates individually reviewed. 393 rows changed.
            // §314 (v1.0.67): round 5e, the 10-11 sub-band of 10-14 (315 OTHER -> VERB, 42 OTHER ->
            // VERB,OTHER), 949 candidates individually reviewed - closes out the entire 10-49 band.
            // 357 rows changed.
            // §315 (v1.0.68): round 6, the final <10 band (327 OTHER -> VERB, 53 OTHER -> VERB,OTHER),
            // 1073 candidates individually reviewed - closes out the entire German verb-in-OTHER
            // retagging sweep across all bands. 380 rows changed.
            // §316 (v1.0.69): closed the deferred Learned-Words-inflection-gap and haptisch-family
            // backlog (28 missing words added, 3 mistagged existing entries fixed) plus the confirmed
            // LaTeX-noise backlog (7 rows removed from dict.tsv, 15 stale bigram.tsv rows removed).
            // §317 (v1.0.70): removed the second LaTeX-noise cluster flagged in §316 (7 more rows,
            // 47 stale bigram.tsv rows) and closed a fresh user-supplied word-family list (19 missing
            // words added, 2 mistagged existing entries fixed).
            // §318 (v1.0.71): "text" NOUN,VERB -> NOUN - a D-368 mechanical-scan false positive (bare
            // "text" is not itself a valid form of the real verb "texten"; that verb's own inflected
            // forms would be texte/textest/textet).
            // §319 (v1.0.72): added "texten" ("to text/message") with its finite forms (texten/texte/
            // textest/textet), flagged as missing in §318; its participle getextet already existed
            // (OTHER) and gained the VERB tag too.
            // §320 (v1.0.73): D-412's lemma column populated for the first time - noun-inflection
            // project round 1, the >=2000 frequency band (124 mechanical candidates, 79 individually
            // confirmed and linked to their base form).
            // §321 (v1.0.74): the noun-inflection-linking project completed end to end - every
            // remaining frequency band (500-1999, 200-499, 50-199, 20-49, 10-19, 5-9) worked through
            // round by round per explicit user instruction to continue autonomously without stopping
            // for interim builds. ~20,024 mechanical candidates individually reviewed across the whole
            // sweep (124 in round 1 already counted in §320); 14,976 lemma links confirmed in total
            // (79 from §320 plus 14,897 in this closing pass), the remainder rejected using the same
            // taxonomy established in §320: derivational demonyms (Berliner/Schweizer-style place-to-
            // person forms), agent-noun -er derivations (Politiker/Lehrer-style "one who does X"),
            // short-stem/coincidental collisions with an unrelated real word, cross-category pairs
            // (a nominalised-infinitive vs. a plain noun sharing a root), foreign/English-spelled
            // plurals, and proper-noun genitives that are themselves standalone surnames. A handful of
            // established person-noun plural exceptions from §320 (Franzose/Grieche/Russe/Chinese/
            // Este/Lette/Ire/Apache) were extended case by case where a genuinely already-accepted
            // person-noun's own plural came up again in a later band. Chain candidates continue to
            // resolve to the true deepest root rather than an intermediate mechanical hop, with several
            // dozen manual corrections per round where the mechanical chain landed on a spurious
            // fragment, a false umlaut-reversal, or a semantically unrelated intermediate word instead
            // of the real lemma. `git diff --stat`/`--numstat` confirmed each round's exact line count
            // before every commit; the write script's fail-loud asserts (target is `NOUN`-tagged,
            // currently has an empty `lemma`, chosen base exists as its own row) never fired across any
            // of the 27 rounds after round 5c's script fix. `dictionaries/de/version.txt` 31 -> 32, pack
            // rebuilt, `LanguagePackCatalog` version 31 -> 32. No new tests (data-only; `lemma` still
            // has zero code readers - this remains groundwork for D-404 Tier 1). `versionCode` 377 ->
            // 378, `versionName` `"1.0.73"` -> `"1.0.74"`. Not yet device-confirmed.
            //
            // §322 (v1.0.75): D-404 Tier 1, the "Wortfamilien" project - complete German noun/verb
            // paradigms (Genitiv/Dativ/Akkusativ Singular, Plural, Dativ Plural for nouns; Präsens x6/
            // Präteritum x6/Partizip II/Imperativ Sg+Pl for verbs), extending §320/§321's lemma-linking
            // groundwork from "link what already exists" to "generate and add what's missing". First
            // attempt was a from-scratch rule engine (genus.py: article-cooccurrence heuristic against
            // `bigram.tsv`; deklination.py/plural.py: strong/weak-declension + plural-class rules;
            // konjugation.py: strong/weak conjugation + a curated per-verb override table for the
            // genuinely ambiguous durch-/um-/über-/unter-/voll-/hinter-/wieder- separable-or-not
            // prefixes, `praefix_overrides.py`) - each component went through several real-bug-found-
            // and-fixed rounds against live corpus data (documented in-line in the scripts themselves),
            // but plural-class assignment in particular kept surfacing new exception classes faster than
            // rules could be added (German plural choice is often lexical, not derivable from spelling),
            // so on explicit user instruction the approach pivoted: `wiktextract`'s German Wiktionary
            // extract (kaikki.org, MIT-licensed tool / CC BY-SA-licensed content, same licence family as
            // this project's existing Wikipedia-derived `dict.tsv`/`bigram.tsv`) is now the *primary*
            // source for both nouns (`extract_wiktionary_nouns.py` -> `wiktionary_nomen.tsv`, 119,779
            // nouns with genus+genitiv+plural) and verbs (`extract_wiktionary_verbs.py` ->
            // `wiktionary_verben.tsv`, 14,412 verbs with full conjugation) - `nomen.py`/`verben.py` each
            // check the Wiktionary table first and fall back to the hand-built rule engine only for
            // words missing there. Explicitly rejected: bulk-importing the ~91,559 Wiktionary nouns
            // entirely absent from `dict.tsv` - only 2 of them have any `bigram.tsv` occurrence at all,
            // meaning essentially none of that pool has a real frequency signal or corpus relevance:
            // this project stayed scoped to completing paradigms of already-present lemmas, not growing
            // the vocabulary itself. New-row frequency uses a lemma-frequency ratio calibrated from each
            // POS's own already-linked pairs (nouns: median 0.355 from 14,976 pairs; verbs: median 0.417
            // from 191 pairs); collision rule: never write a form that already exists anywhere in
            // `dict.tsv` under any POS. The verb write surfaced a real class of candidate-list
            // contamination missed by the earlier validation passes - preterite-plural/participle/
            // Konjunktiv-II forms of already-known strong verbs (`wurden`/`waren`/`worden`,
            // `misslangen`, `gestünden`) and zu-infinitives of separable verbs being mistaken for their
            // own base infinitives - caught and fixed over six write-verify-revert rounds (a generalised
            // "does this word end in a long enough known-strong-verb inflected form" suffix check,
            // replacing an earlier fixed-prefix-list approach that missed compound/double-prefix cases
            // like `nachvollzogen`); final random-sample spot check (70 rows) came back error-free. Also
            // added 8 more strong verbs missing from the original hand-curated table along the way
            // (schlingen/misslingen/heben/empfinden/schleißen/trügen/gebären/schreiten), each confirmed
            // against real `dict.tsv` forms before adding, not guessed. Net result: `dict.tsv` 119,701 ->
            // 158,073 rows (+33,390 noun forms, +4,982 verb forms, all with a `lemma` link), 153,091 of
            // them lemma-linked. `dictionaries/de/version.txt` 32 -> 33, pack rebuilt and verified by
            // unzipping it back and byte-comparing `dict.tsv`, `LanguagePackCatalog` version 32 -> 33.
            // No new tests (data-only; `lemma` still has zero code readers - remains groundwork).
            // `versionCode` 378 -> 379, `versionName` `"1.0.74"` -> `"1.0.75"`. Not yet device-confirmed.
            // D-386-followup: `version.txt` gained a second line, the pack's own declared language code
            // ("de") - `LanguagePackInstaller.parse()` now cross-checks it against the language being
            // imported, so a resolved-by-filename-alone archive (D-386's own automatic folder resolution)
            // can never be silently accepted for the wrong language. `dictionaries/de/version.txt` 33 -> 34
            // (dict.tsv/bigram.tsv/hints.tsv themselves unchanged - verified byte-identical after rebuild),
            // `LanguagePackCatalog` version 33 -> 34.
            // D-404 Tier 1, adjective paradigms (see AdaptKey-Plan-Adjektive.md / History.md): completes
            // full declension (4 cases x singular/plural x strong/weak/mixed) x 3 degrees (Positiv/
            // Komparativ/Superlativ) for every adjective lemma already in `dict.tsv`, same "complete
            // existing lemmas only, no vocabulary growth" scope as the noun/verb round - verified: only
            // 274 of 27,957 not-yet-present Wiktionary adjective lemmas have any `bigram.tsv` occurrence at
            // all (~1%, same near-zero signal that ruled out bulk noun import), so the same call was made
            // here too. Primary source: `wiktionary_adjektive.tsv` (17,061 lemmas with a full, real
            // Flexion table extracted directly from Wiktionary - unlike nouns/verbs, no rule engine was
            // even needed to *generate* these, only to extract them; 3,786 of them are in scope). A real,
            // confirmed lexical irregularity (`hoch` -> `hoher`/`hohe`, a stem change even in the Positiv)
            // is exactly why full attested forms were taken directly rather than derived from a generic
            // suffix rule. The small remainder (20 in-scope lemmas with only bare Positiv/Komparativ/
            // Superlativ stems, no full table) went through a new, cross-verified rule module
            // (`adjektiv_deklination.py`: e-elision for `-el`/`-er` stems - "dunkel"->"dunkler", confirmed
            // never applied before the superlative `-st`/`-est` marker itself - "dunkelste", not
            // "dunklste"; the dental/sibilant superlative extension after s/ß/z/x/d/t/sch - "heiß"->
            // "heißeste", "bunt"->"bunteste") - deliberately excludes the closed umlaut-mutation class
            // (alt/kurz/groß/...), only ever taking an umlauted form when Wiktionary itself attests it,
            // same scoping precedent as the noun/verb round's strong-verb table. Frequency: new lemma
            // frequency x 0.5, a real median (not borrowed from nouns/verbs) computed from 8,837 already-
            // existing dict.tsv form/lemma frequency pairs matched via the Wiktionary form list. Existing
            // lemma rows also gained the `ADJECTIVE` tag alongside their existing tag (e.g. `schön` is now
            // `OTHER,ADJECTIVE`) - previously essentially unused (6 of 158,073 rows). Collision rule
            // unchanged: never write a form already present under any POS. `viel`/`wenig` are not reachable
            // under Wiktionary's `pos=="adj"` (tagged `adv`/`pron` there) - deliberately excluded rather
            // than special-cased for two words. Net result: `dict.tsv` 158,073 -> 189,267 rows (+31,194
            // adjective forms), 3,804 existing lemma rows re-tagged. `dictionaries/de/version.txt` 34 -> 35,
            // pack rebuilt and verified byte-identical after unzip, `LanguagePackCatalog` version 34 -> 35.
            // No new tests (data-only). Not yet device-confirmed.
            // D-404-followup: user caught a real regression from the round above - new multi-tag rows landed
            // as `OTHER,ADJECTIVE` (OTHER first), breaking the established convention (visible in every
            // pre-existing multi-tag row: `NOUN,OTHER`, `VERB,OTHER`, `NOUN,VERB,OTHER` - OTHER always last,
            // i.e. tags follow `PartOfSpeech`'s own enum declaration order). Fixed by re-sorting every
            // multi-tag row's POS field into canonical enum order (3,646 rows corrected, e.g. `schön` is now
            // `ADJECTIVE,OTHER`). Bundled with two more small, low-risk taggings while already touching this
            // file, both previously discussed and confirmed cheap (closed classes, no inflection, no
            // generation needed): 109 already-present German prepositions tagged `PREPOSITION` (155 total in
            // Wiktionary's `pos=="prep"`, 46 not yet in `dict.tsv` deliberately left out, same "complete
            // existing words only" scope as every other round); 6,049 already-`NOUN`-tagged proper nouns
            // (Wiktionary `pos=="name"`, 15,808 total) additionally tagged `PROPER_NOUN` - verified safe
            // first: `CapitalisationEngine`'s own `isProper` check forces capitalisation ahead of the
            // "ambiguous, leave alone" rule, so this was only ever risk-free for words *already* tagged
            // `NOUN` (capitalisation unchanged either way); 3 words matching Wiktionary's name list but not
            // already `NOUN` (`iPhone`/`iPad`/`eBay`, all `OTHER`) were deliberately excluded - forcing
            // first-letter capitalisation would have produced `Iphone` for a lower-case-typed `iphone`, wrong
            // for a brand name with its own internal-capitalisation convention. `dictionaries/de/version.txt`
            // 35 -> 36, pack rebuilt and verified byte-identical after unzip, `LanguagePackCatalog` version
            // 35 -> 36. No new tests (data-only). Not yet device-confirmed.
            // D-423: explicit user instruction - "daß" and the Swiss ss-spelling "Strasse"/"Strassen" must
            // never be suggested/autocorrected to, full stop. A blacklist-based fix (mirroring D-206's
            // existing pre-1996-reform-relic mechanism, which already covered "daß") was proposed first but
            // explicitly declined by the user in favour of outright dictionary removal - "daß" 868, "Strasse"
            // 92, "Strassen" 49 (plural, lemma-linked to "Strasse") removed outright, 3 rows. "daß" also
            // removed from `GermanRules.BUNDLED_CONFUSABLES_BLACKLIST` (D-206) as redundant once gone from
            // the dictionary entirely - blacklisting is no longer the mechanism for this word. The unrelated
            // surname "Strasser" (and its own "Strassers"/"Strassern" inflections) is deliberately untouched
            // - a real person's name is not an error to correct, same proper-noun exclusion D-206's own
            // rationale already establishes; "Strassenbahn"/"Strassenverkehr" (2 further Swiss-spelling
            // compounds found in the same scan) were also left untouched, out of the scope of what was
            // actually asked. `dictionaries/de/version.txt` 36 -> 37, pack rebuilt and verified byte-identical
            // after unzip, `LanguagePackCatalog` version 36 -> 37. No new tests (data-only). Not yet
            // device-confirmed.
            //
            // §478 (v1.2.38): D-461 - the German verb/proper-noun tagging round. 349 attested infinitives
            // that the §306-§315 sweep never reached gained their VERB tag (schreiben/treffen/fehlen/
            // messen/sitzen/feiern/...), applied only where isPureNoun was already false so no
            // capitalisation outcome could change; 98 noun/verb homographs retagged NOUN,VERB per explicit
            // user instruction to tag every real double reading rather than weigh it against typing
            // comfort (Weise/Messe/Sitze/Gewinne/Verlasse/Fahrt/... plus the whole bare-stem imperative
            // family Vertrag/Stich/Ertrag/Kopier). 57 genuine proper nouns lost a spurious OTHER tag so
            // D-461's new isNounOnly rule still capitalises them (Ben/Nova/Terra/Ella/Papa/...); the
            // surnames that are also real words (Ehrlich/Rau/Kühn/Jung/Kluge/Wunderlich) were deliberately
            // left ambiguous instead. "ines" (261120, ADJECTIVE,NOUN,PROPER_NOUN, lemma "in") corrected to
            // "Ines" 60 NOUN,PROPER_NOUN, calibrated between Monika (45) and Ilse (80). 8 generated
            // non-words removed - inem/inen/iner (261120 each, lemma "in") and zue/zuem/zuen/zuer/zues
            // (97088 each, lemma "zu"), declension forms of prepositions, the same over-generation bug
            // §457 already fixed for English; the ADJECTIVE tags on "in"/"zu" themselves are kept ("das
            // ist in", "die Tür ist zu" are real adjectival uses, they simply do not decline).
            // `dictionaries/de/version.txt` 37 -> 38, pack rebuilt and verified byte-identical after
            // unzip, `LanguagePackCatalog` version 37 -> 38. Not yet device-confirmed.
            //
            // §481 (v1.2.41): D-466 - "Gluck" (26, NOUN, no lemma links, the only row of its own spelling)
            // removed outright. Reported case: typing "gluck" (intending "Glück") never got silently
            // autocorrected (correctly, by design - A-01's frequency-ratio override needs ~500x, "Gluck" vs
            // "Glück" (376) only clears ~14.5x, the same shape as the already-accepted "Ohren"/"Ihren" 70x
            // case) and "Glück" was already the top-ranked suggestion chip - confirmed directly against the
            // real corpus numbers via a throwaway diagnostic unit test before touching anything, not
            // guessed. The word itself is not attested German vocabulary (user's own native-speaker call -
            // not "Glucke", the hen) and carried no legitimate reading worth protecting, unlike the general
            // rare-real-word case that mechanism exists to protect - curated out rather than touching
            // CorrectionConfidence/diacriticRestoration's calibrated known-word protection for what was, on
            // inspection, a single bogus dictionary row. `dictionaries/de/version.txt` 38 -> 39, pack
            // rebuilt and verified byte-identical after unzip, `LanguagePackCatalog` version 38 -> 39.
            //
            // §482 (v1.2.42): D-467 - lemma-column repair. Data only; no behaviour change intended, since
            // the column's one reader (D-404 Tier 2's family veto) resolves case-insensitively and with a
            // single hop. Two demonstrably wrong links removed rather than re-pointed: "waren" -> "Ware"
            // (the dominant reading is the preterite of "sein", and the row carries both readings at once
            // because the store keys case-insensitively, so no single lemma can be right) and "verlassen"
            // -> "Verlass" ("verlassen" is itself a base form). 27 cycles resolved - in every one exactly
            // one side is an attested infinitive in `wiktionary_verben.tsv`, so the direction came from
            // real data rather than a guess ("bann" -> "bannen", "besuch" -> "besuchen"). 652 chains
            // flattened onto their deepest root, which is what §320/§321 required all along: the resolver
            // takes exactly one hop, so an intermediate link hands two members of one real family two
            // different family keys ("alte" -> "Alter" -> "alt" now points straight at "alt"). 679 rows
            // changed; word/frequency/POS columns byte-identical. New `dictionaries/lemma_check.py` passes.
            // `dictionaries/de/version.txt` 39 -> 40, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 39 -> 40.
            //
            // §483 (v1.2.43): D-462 - the German verb-paradigm gap finally closed, at the conservative
            // scope and after a real user review. 5,591 missing inflected forms of 1,976 attested verbs
            // added at floor frequency 1 with a VERB tag. Floor 1, not the lemma-derived frequency §322
            // used: A-01's ratio override keeps firing while freq_target/freq_new >= ~105.7, so the lowest
            // possible floor protects existing corrections *most* - 438 affected, strongest affected target
            // at frequency 105, and every one of those is a real word whose "correction" only ever fired
            // because the word was missing (denkst->senkst, glühte->blühte, rauchten->tauchten).
            // Two filters, both derived from the user's own review rather than guessed: the infinitive must
            // carry a VERB tag or be prefixed (the original "infinitive exists in dict" test matched NOUN
            // PLURALS spelled like infinitives - Arten, Osten, Ketten, Hosen, Socken, Linden - which is
            // exactly what the user rejected), plus their named exclusion list of 70 non-verbs. Multi-word
            // forms of separable verbs ("stürzt ab") are skipped; an earlier pass would have inserted 8,365
            // of them. New rows get a lemma link to their infinitive only when that infinitive row does not
            // already carry one - where it does, the row is really the noun plural (Abenteuern -> Abenteuer)
            // and a link would either chain or assert that the verb form belongs to the noun's family.
            // `dictionaries/de/version.txt` 40 -> 41, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 40 -> 41.
            //
            // D-469 (v1.2.45): "lebensmüde" was missing from `dict.tsv` entirely - "Lebens" (2007, NOUN,
            // lemma "Leben") and "müde" (28, ADJECTIVE) are each real dictionary words on their own, so
            // A-05's split gate ("not both halves nouns") found nothing to veto it and silently split the
            // typed word into "Lebens müde". Added directly as its own entry (freq 15, ADJECTIVE,OTHER,
            // calibrated against sibling "lebens-" adjectives already in the dictionary - lebenswichtig 8,
            // lebenslänglich 9, lebensnotwendig 10, kriegsmüde 10, lebensbedrohlich 20, lebensfähig 29,
            // lebenslang 88); already fully attested with a real declension/degree paradigm in
            // `wiktionary_adjektive.tsv`, just never picked up because the base lemma never made it into
            // the frequency corpus - the inflected forms themselves are left for a future paradigm-import
            // round, not generated here. `dictionaries/de/version.txt` 41 -> 42, pack rebuilt and verified
            // byte-identical after unzip, `LanguagePackCatalog` version 41 -> 42.
            //
            // D-473 (v1.2.48, first tranche of a real-device false-positive-autocorrect report, root-caused
            // from actual code tracing per this project's own convention, not guessed): three of six reported
            // items are pure dictionary content, applied directly, no code change.
            // (1) "ek" (50, NOUN,OTHER) removed outright - confirmed noise (not the actual root cause of the
            // reported "direk" -> "dir ek" split, which is a real code gap tracked separately as part of D-473,
            // but suspicious data worth cleaning up while here).
            // (2) "Wert" (3802) retagged NOUN -> NOUN,ADJECTIVE - the dictionary carried only the noun reading,
            // so D-461's isNounOnly forced every lower-case "wert" (the genuine predicate-adjective use, "das
            // ist mir viel wert") to auto-capitalise; the same missing-homograph-tag shape D-368's campaign
            // already fixed for many other words, just never caught for this one.
            // (3) five filler/discourse-particle words in "naja"'s own family were entirely absent - each
            // checked for collision risk against every real QWERTZ-adjacent neighbour before its frequency was
            // set, since one of them ("jein") sits one substitution away from "kein" (6304): naja 900, tja 500,
            // joa 350, nunja 150, jein 150 (kein/jein ratio ~42x, comfortably under the confirmed-bad "Ohren"/
            // "Ihren" 70x floor). All five tagged OTHER, per the existing convention for interjections/
            // particles ("Ach", "vielleicht"). `dictionaries/de/version.txt` 42 -> 43, pack rebuilt and
            // verified byte-identical after unzip, `LanguagePackCatalog` version 42 -> 43.
            //
            // D-473 (v1.2.49, second tranche): "dich"/"dir" frequency recalibration - the same Wikipedia
            // register-skew D-304 already fixed for "dein"/"sein" (direct address is rare in encyclopedic
            // text). "dich" (291) vs. "sich" (159213, the reported case) and "dir" (273) vs. "die" (889897,
            // a matching, not-yet-reported live risk found while investigating - "e"/"r" are QWERTZ-adjacent
            // exactly like "d"/"s") both cleared CorrectionConfidence.REQUIRED_OVERRIDE_RATIO (500), so A-01's
            // shouldOverrideKnownWord silently replaced either with its far more frequent neighbour at every
            // AutocorrectAggressiveness level. Every real QWERTZ-adjacent single-substitution neighbour of
            // both words was checked against the live dictionary first (not just the one reported pair) to
            // confirm "sich"/"die" are each the only binding constraint. Set to the lowest frequency that
            // clears every level, per explicit user instruction, with a small buffer above the exact
            // mathematical floor rather than riding the boundary: "dich" -> 2275, "dir" -> 12713 (both land
            // ratio ~70x against their respective collision word, matching the same margin the confirmed-bad
            // "Ohren"/"Ihren" precedent already established as the floor no level may ever cross). "dir"'s own
            // true minimum (protecting even AGGRESSIVE, 500^0.7) is ~11,483 - deliberately not used as-is, to
            // avoid depending on an exact floating-point threshold boundary. `dictionaries/de/version.txt`
            // 43 -> 44, pack rebuilt and verified byte-identical after unzip, `LanguagePackCatalog` version
            // 43 -> 44.
            //
            // D-473-followup (v1.2.53): five small, user-requested corrections in one round. (1) "fair" -
            // only present as "Fair" (133, NOUN,OTHER, no legitimate German noun sense found) - recased to
            // lowercase and retagged ADJECTIVE,OTHER (dropping NOUN as likely corpus noise), matching every
            // other bundled adjective's own casing convention. (2) "Bitte" - already NOUN,VERB (the user's
            // own premise that "frage" carried only NOUN was checked and found not to hold either - both
            // "Frage"/"Fragen" already carry NOUN,VERB with a real lemma link, so no change was needed
            // there) - OTHER added alongside for its own genuine discourse-particle use ("bitte" = please),
            // per explicit request. (3) 24 archaic pre-1996-spelling-reform ß-words removed from the
            // dictionary entirely, not merely blacklisted any more - see `GermanRules.kt`'s own updated
            // D-473-followup comment for the corrected design (the user's original D-206 ask was
            // misunderstood as "blacklist", the actual intent was "does not exist in the dictionary at
            // all"): `muß`/`mußt`/`mußte`/`müßte`/`wußte`/`läßt`/`laß`/`laßt`/`einfluß`/`anschluß`/`schluß`/
            // `fluß`/`prozeß`/`kongreß`/`rußland`/`bewußt`/`bewußtsein(s)`/`unbewußten`/`haß`/`gewiß`/`kuß`/
            // `bißchen`/`häßlich`. Checked first (none had one): no lemma-linked family member of its own,
            // so nothing else needed to go with them. Every modern ss-counterpart (`muss`, `Einfluss`,
            // `bisschen`, `hässlich`, ...) independently confirmed present and untouched. `dictionaries/de/
            // version.txt` 44 -> 45, pack rebuilt and verified byte-identical after unzip, `LanguagePackCatalog`
            // version 44 -> 45.
            //
            // D-473-followup (v1.2.54): `fragt`/`fragte` retagged `OTHER` -> `VERB,OTHER` (the "frage" family
            // completeness note from the previous round, now folded in per explicit user request). `"aber"`'s
            // own Learned Words mystery closed without a root cause - the user deleted the stray entry
            // directly and will re-report only if it recurs. `dictionaries/de/version.txt` 45 -> 46, pack
            // rebuilt and verified byte-identical after unzip, `LanguagePackCatalog` version 45 -> 46.
            //
            // D-476 (v1.2.60): the capitalised `Drum` (33, bare NOUN - the English word from the Wikipedia
            // corpus, which made "drum" auto-capitalise) replaced by the lower-case German adverb `drum`
            // ("sei's drum", "Drum und Dran") tagged OTHER, same shape as `drin`/`drauf`/`drüber`; its English
            // plural `Drums` (27, lemma `Drum`) removed entirely. Nothing else carried `Drum` as a lemma.
            // `dictionaries/de/version.txt` 46 -> 47, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 46 -> 47.
            //
            // D-480 (v1.2.64): `wer` (1,397) was silently autocorrected to `der` (1,004,234) - a 719x ratio,
            // far above A-01's override bar, with `w`/`d` QWERTZ neighbours. The same Wikipedia register
            // skew D-473 fixed for `dir`/`dich` (a corpus of articles has few questions). `wer` raised to
            // 14,400 (ratio ~69.7x, the confirmed-bad "Ohren"/"Ihren" floor no level may cross); no other
            // adjacent-key rival is anywhere near (`Weg` 3,768). `dictionaries/de/version.txt` 47 -> 48, pack
            // rebuilt and verified byte-identical after unzip, `LanguagePackCatalog` version 47 -> 48.
            //
            // D-504 (data half of the A-05 auto-split tuning round; code half see spec A-05): mechanical
            // cleanup via the new `dictionaries/clean_dict.py` (every decision logged in
            // `scratchpad/d504-de-cleanup-*`). 5,709 decisions over 195,490 rows: 3,802 uncommon proper
            // nouns dropped (PROPER_NOUN-tagged, frequency < 500, NOT shielded as a real common noun);
            // 190 explicit drops via 188 named rows - "Meißen" (352, the user's named case) plus the
            // 187 rows of the 300-499 band hand-reviewed one by one (genuine names; two of the names
            // each also matched a duplicate row; the 6 mis-tagged common nouns in that band -
            // "Häusern"/"Fische"/"Siegen"/"Mauern"/"Stade"/"Hanse" - were retagged, not dropped); 1,625 rows retagged PROPER_NOUN away - lowercase sentence-case
            // artefacts ("waren", "meister") plus the real-common-noun shield (Wiktionary noun lemma
            // list: "Achsel"/"Gala"/"Ebbe"/"Gast"/"Fuchs"/... - German surnames ARE common nouns, so
            // name-vs-word is decided by the curated ground truth, never by frequency alone) plus the
            // compound shield (Marktplatz = markt+platz). 28 vowel-less short fragments dropped
            // ("sch" 84 - the D-493 split half itself - "shy", "xy", ...); units/abbreviations
            // (bzw/vgl/ggf/km/cm/mm/...) explicitly protected, 38 short rows deferred to a later human
            // pass; 13 zero-doubt English strays dropped. Common words above the floor untouched
            // ("Berlin"/"Deutschland"/"Zeit" verified present after apply). Every rule is mechanical
            // and language-independent in form; other packs reuse the same script report-only until
            // they have their own noun-lemma shield. `dict.tsv` 193,814 -> 189,781 rows (4,033 row
            // drops; the 1,638 retags and the 38 kept review rows change tags only).
            // `dictionaries/de/version.txt` 48 -> 49, pack rebuilt and verified byte-identical after
            // unzip, `LanguagePackCatalog` version 48 -> 49. Not yet device-confirmed.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 49 -> 50, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 49 -> 50.
            //
            // D-521: the ampersand joins the base map (`k=&`, redundant to the number row's 7-right-corner
            // & - D-519..D-522 layout round). Data parity with KeyboardLayout.DEFAULT_LETTER_HINTS (the
            // union merge delivers the symbol to older installed packs from the compiled-in base anyway).
            // version.txt 50 -> 51, pack rebuilt and verified by reading hints.tsv/version.txt back out
            // of the archive, LanguagePackCatalog version 50 -> 51.
            //
            // D-545 (v1.3.20): "jetzt" (1,499) raised to 15,000 - the same Wikipedia register skew D-473
            // fixed for "dich"/"dir" and D-480 for "wer": the word is ubiquitous in conversational German
            // but an encyclopedic corpus rates it below written-register rivals it never loses to in real
            // typing ("jedoch" 27,743, "allerdings" 12,464, "derzeit" 1,573 all outranked it). User report:
            // the bar while typing "jet"/"jetz" showed everything but "jetzt", and the one casing seen
            // carried the noun-style capital. Traced, not guessed: with the bundled data the provider
            // already ranked "jetzt" first for both prefixes (throwaway diagnostic over the real dict.tsv +
            // bigram.tsv), so a device showing otherwise was on stale personal state (an old installed pack
            // DB or a learned "Jetzt" casing override, D-264) - the raise is nevertheless applied per the
            // user's explicit "viel höher gewichten und gewinnen" instruction, it is calibration-neutral
            // for every CorrectionConfidence gate (frequencyFactor saturates at 25 for a non-noun) and only
            // strengthens the prefix/fuzzy ranking, with no adjacent-key real-word rival at cost 1
            // ("hetzt"/"ketzt" are not in the dictionary) to endanger through A-01's override. Pinned by
            // the new JetztRankingEvaluationTest. `dictionaries/de/version.txt` 51 -> 52, pack rebuilt and
            // verified byte-identical after unzip, `LanguagePackCatalog` version 51 -> 52.
            // D-545: "jetzt" recalibrated for the conversational register (1,499 -> 15,000) after the
            // user's "jet"/"jetz" report - see the JetztRankingEvaluationTest pin below.
            // D-567: Dur 501 -> 100 - the D-106 veto blockers round (the english-dictionary-quality
            // plan's M1); the D-558 competing-lowercase gate needs the silent "dur" -> "dir" correction
            // (adjacent-key "dir" 12,713, confidence 0.78 >= MEDIUM's 0.75) to be able to fire, and at
            // Dur=501 the ratio is only 25.4x -> 0.52 - exactly the device report that caught the
            // deployment gap: the catalog had been left at 52 through the D-567 (53) and D-577 (54)
            // pack rebuilds, so no install was ever offered the update. D-577: the 479 orphaned lemma
            // links cleared. Catalog 52 -> 54 covers both rebuilds. D-581: the markup-artefact sweep
            // (nbsp rank 21/75, entity fragments, the 333 non-typable rows, typeability + denylist
            // gate checks) - pack 54 -> 55, pushed this time as part of the round (D-580 lesson).
            // D-584: the bigram revision - 1,230 dead/junk bigram rows out (orphans, EN-leakage,
            // non-alpha km²-class), 162 geographic dict gaps filled (NOUN,PROPER_NOUN, freq =
            // max(bigram mass, 200)), the calibrated 113-pair chat-context ladder (nextword_chat
            // @12 39% -> 100% in GermanChatEvaluationTest) - pack 55 -> 56, pushed in-round.
            // D-583: the messaging register + contractions - 106 new chat surfaces (tschüss/ciao/
            // moin-class greetings, haha/okay-class reactions, lg/hd-class abbreviations, the 12
            // apostrophe contractions geht's..tut's, kriegen/zocken/chillen-class verb families)
            // + 107 register lifts (danke 49 -> 15000, ich -> 15000, gestern 49 -> 4000, Grüße/Gruß,
            // Mal/Halt/Moment +OTHER register tag); gap_lexicon 0% and contraction 0% @3 -> floored
            // (Q08 + Q12 booked de: 26 -> 34) - pack 56 -> 57, pushed in-round. Device followup:
            // wie->geht's landed at 800 (rank 19 of 132 wie-continuations, the densest bigram
            // window) and fell out of the maxCandidates=12 window - lifted to 2400 (rank 3,
            // behind only die/der), golden-set case added - pack 57 -> 58.
            // D-586: the confusables audit - the QWERTZ scan's 658 silent pairs (>= AGGRESSIVE's
            // 0.70 known-override bar) healed to ZERO outside the curated blacklist: 521 rare
            // sides raised to ceil(safeFreq/75) (werfen/uns/hab/gebt/wen/wem-class real words
            // that every level could silently rewrite), 112 fragment/EN-stray/archaic-spelling/
            // minted-wrong-form rows out (incl. 2 transitive lemma drops), 7 junk bigram rows
            // out; the gate grows the D-586 invariant - pack 58 -> 59.
            // D-589: the verb-tail purge - the 5,363 never-attested D-462-minted freq-1 verb
            // forms (abenteuere-class) out of dict.tsv; the 9 du->X chat-ladder forms the D-584
            // curated bigrams attest stay and lift to max(bigram mass, 200). 189,586 -> 184,223
            // rows; chip work moved to the lemma-family inheritance (D-590, next round).
            // Q17 booked (de 37 -> 40) - pack 59 -> 60, pushed in-round.
            // D-605 (Alt assignment follow-up): hints.tsv back to exact base-map parity - f=ƒ -> f=*, the new g=- and v=/ right corners added (c stays out: its + is the code-side left corner). version.txt 60 -> 61, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 60 -> 61.
            //
            // D-613 (data-only): "Marcin" (15, bare NOUN) out, "Marvin" (400, NOUN,PROPER_NOUN) in - the user's
            // typo pair: "Marvin" mistyped with the QWERTZ-adjacent v/c keys commits "Marcin", and A-01 then
            // protected the typo forever (Marvin was NOT bundled at all, so no silent override could ever
            // fire either - the D-473 dich/dir downgrade lever is structurally useless here, since a learned
            // "Marvin" reinforcement count can never reach the 500x override ratio against any bundled
            // "Marcin" frequency). The Polish pack keeps its own "marcin" (1076, PROPER_NOUN) - Polish users
            // of the German surface learn the name locally, per the user's explicit call. Marvin at 400 is
            // deliberate behaviour, not corpus mimicry: ln(400)/ln(2000) ~ 0.788 clears MEDIUM's 0.75 with a
            // buffer above the exact floor (the D-473 precedent) so typed "Marcin" (unknown) silently
            // corrects to the bundled name at the default level; comparable 90s German first names in the
            // corpus (Mike 162, Dennis 89, Marvel 85) set the plausibility band, D-545 the set-to-behave
            // precedent. Collision-checked before the value was picked: the only Lev-1 neighbours are
            // "Martin" (2062, ratio 5.2 -> 0.265) and "Marin" (63, ratio 6.3 -> 0.297) - far below every
            // silent-override bar (AGGRESSIVE 0.70), and the QWERTZ confusables scan stays at zero pairs.
            // version.txt 61 -> 62, pack rebuilt and verified byte-identical after unzip,
            // LanguagePackCatalog version 61 -> 62.
            //
            // D-610 (plain-Noun Noise Purge): the D-504 residue class finally swept - every plain
            // NOUN row (NOUN-tagged, no PROPER_NOUN; 116,389 rows) is either proven real
            // (Wiktionary nomen shield 70,500 / lemma links 5,801 / Fugen-aware compound shield
            // 12,006 / derivation-suffix shield 2,802 / genitive-of-noun 499 / demonym curation)
            // or leaves the class: 20,637 retags to PROPER_NOUN (names/brands/places - chip-only
            // for ever), 1,364 lowercase tag fixes (waren->VERB, europäischen->ADJECTIVE class),
            // 112 casing renames (deutsche->Deutsche, meister->Meister, schütze->Schütze), 968
            // evidence-backed drops (EN corpus noise >=50 like The/New/University, EN-plural/
            // gerund artefacts, true roman numerals, truncation residues like Fernseh/Kontroll,
            // the Stes(2108)/Newe fragment class) + 59 orphan-lemma EN-plural followups + 968
            // bigram hygiene rows (D-584 discipline) + the 3 legit-word silent pairs the renames
            // created (alge->Alte, maa->Max, beete->Beste) curated into the D-586 blacklist.
            // 184,223 -> 183,195 rows; behaviour-neutral today (nounLike treats NOUN and
            // PROPER_NOUN identically - the phase-2 curve split, D-611, is the payoff).
            // Q18 booked (de 40 -> 44) - version.txt 62 -> 63, pack rebuilt and byte-verified
            // after unzip, LanguagePackCatalog version 62 -> 63.
            //
            // D-617 (data part, regression from the dictionary rounds): "Bösch" (10, NOUN,PROPER_NOUN)
            // out, "Bosch" (400, NOUN,PROPER_NOUN) in - the user's report "tippe ich Bosch, wird das zu
            // Bösch korrigiert": the surname/company "Bosch" was NOT bundled at all, so the typed token
            // was unknown and its Umlaut-fold-equal neighbour "Bösch" (D-144's fold: ö == o) won as a
            // cost-0 candidate - "Bösch" is neither a German word nor the name the user means, and it
            // leaves the dictionary on the user's explicit call (the D-504 rule that frequency alone
            // never decides word-vs-name is untouched: this is a user decision, not a frequency call;
            // the real words Böschung/Böschungen stay). "Bosch" enters at 400 beside "Marvin" (400),
            // the D-613 convention: an exact bundled match needs no correction at all, and
            // ln(400)/ln(2000) ~ 0.788 keeps it above MEDIUM's silent floor with buffer. Collision
            // check: the only Lev-1 neighbours are "Busch" (295) and "Frosch" (51) - o/u is not a
            // QWERTZ-adjacent pair, and the D-586 confusables scan confirms 0 silent pairs (3,320
            // reviewed). 183,195 rows in, 183,195 rows out; quality gate PASS (--capitalises-nouns:
            // bare-NOUN/D-581/D-584/D-586 all clean). version.txt 63 -> 64, pack rebuilt and
            // byte-verified after unzip, LanguagePackCatalog version 63 -> 64.
            //
            // D-643 (data part, the chip-casing round's stock repair, the user's own call: the bigram
            // must never propose a wrong-cased continuation): the census (scratchpad/
            // d643_stock_casing_census.py) swept every de bigram continuation against its fold-key
            // entry and found exactly ONE true candidate in the whole corpus - "dank" (945, OTHER):
            // the konposition owns the fold slot and the noun is absent entirely, so "Vielen " could
            // only ever surface lowercase "dank" (the D-629 corpus-bigram class; de/bigram.tsv
            // vielen->dank 600). Every other determiner-evidence continuation (2,030 rows at floor
            // 20) is a correctly-lowercase adjective/ordinal/numeral/particle inflection; classes A
            // (lowercase noun-only surfaces) and C (continuations without any entry) are empty - the
            // corpus' capitalisation discipline is otherwise sound. Repair per the user's review:
            // "Dank" (945, NOUN,OTHER) - the noun reading wins the fold slot (the chip/commit surface
            // for every user and context, no personal evidence needed - the D-643 stock-only window
            // test pins it), and the OTHER tag keeps §6 rule 4's ambiguity (the konposition typing
            // "dank dem Zufall" is never force-capitalised). 183,195 rows in, 183,195 rows out,
            // LF-only preserved; version.txt 64 -> 65, pack rebuilt and byte-verified after unzip
            // (dict.tsv and bigram.tsv byte-equal to the sources, version 65 read back).
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: 14,950 everyday words that were missing, so that autocorrect changed them ("drinnen" to "dringen"). Numbers and
            // decisions: `AdaptKey-Dictionary.md`. Version 77 adds "Zwischenstand", version 78 "Zwischensumme" and
            // "Bearbeitungsstand". Version 79 raises "LLM" and removes 64 LaTeX commands such as "lim".
            // D-611: version 80 moves 3,610 names and foreign words out of the plain nouns and removes 11,778 rare names
            // that no lexicon knows. Numbers and decisions: `AdaptKey-Dictionary.md`.
            // Version 81 does the same for 179 more common names and English words such as "Duke".
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            version = 84,
            quality = 73,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.GREEK,
            // D-386-followup: same `version.txt` language-code addition as German above ("el").
            // `dictionaries/el/version.txt` 1 -> 2 (dict.tsv/bigram.tsv themselves unchanged - verified
            // byte-identical after rebuild), `LanguagePackCatalog` version 1 -> 2.
            //
            // D-424: the same "Wortfamilien" parity project as D-422 (English) - real POS tags,
            // Wiktionary-sourced inflection forms, lemma-linking. `dict_el.tsv` started from the identical
            // crude baseline (only `OTHER`/`PROPER_NOUN`, no `lemma` column, zero real POS tags). Unlike
            // English, kaikki.org does have its own small Greek-target extract (`el-extract.jsonl.gz`,
            // 106MB compressed - same shape as German's own extract, not English's full 2.6GB dump).
            // Genuinely more complex morphology than German or English, confirmed by real data, not assumed:
            // Greek nouns decline 4 cases x 2 numbers (up to 8 forms, though case syncretism collapses many
            // to the same surface form); adjectives additionally decline by gender (up to 24+ forms) plus
            // comparative/superlative; verbs carry an aspect-based conjugation table (present/imperfect
            // tenses x person x number x active/passive voice, ~20 forms per verb on average, up to 90 for
            // the most richly-documented ones) too large and irregular to hand-name slot by slot the way
            // German's Präsens x6/Präteritum x6 or English's 4-slot verb model did. `extract_wiktionary.py`
            // is deliberately generic instead: every distinct, grammatically-tagged form differing from the
            // lemma itself is extracted as its own row (`word\tform`, many rows per lemma) rather than fixed
            // named columns - periphrastic constructions (e.g. future "θα γράφω", subjunctive "να γράφω",
            // both multi-word) are excluded for free by the same "form contains a space" filter already used
            // for German/English, no Greek-specific handling needed. `merge_wiktionary.py` groups rows back
            // per lemma at merge time; otherwise identical scope discipline, collision rule, and case-match
            // guard as D-422's own English round (see that file's own KDoc for the "went"/"Gan" bug story
            // the guard exists for).
            //
            // Genuinely surprising, verified-not-assumed finding: unlike German/English, Greek's generated-
            // form calibration ratio came out *above* 1.0 (verb 1.40, adjective 1.39, vs. noun's more
            // expected 0.48) - Greek's own citation convention (1st-person-singular-present for verbs,
            // masculine-singular-nominative for adjectives) is a grammatically *rarer* form in real
            // encyclopedic prose than the forms being generated, confirmed directly against real dict.tsv
            // rows: "γράφει" ("he/she/it writes", freq 1661) vastly outranks its own lemma "γράφω" ("I
            // write", freq 61); "μεγάλη" (feminine "big", freq 10601) outranks the masculine citation form
            // "μεγάλος" (freq 1566). The ratio-from-already-matched-pairs calibration handled this correctly
            // without any special-casing, exactly because it measures the real corpus rather than assuming
            // "the lemma is the most common form" the way a naive fixed discount would have.
            //
            // Net result: `dict.tsv` 120,000 -> 154,387 rows (+34,387: 21,210 noun forms, 6,500 verb forms,
            // 6,677 adjective forms), 13,958 lemmas tagged with a real POS, 33,493 already-present forms
            // linked to their lemma, 42 prepositions tagged. `dictionaries/el/version.txt` 2 -> 3, pack
            // rebuilt (dict.tsv + bigram.tsv, no hints.tsv - Greek never had one) and verified byte-identical
            // after unzip, `LanguagePackCatalog` version 2 -> 3. No new tests (data-only, same as D-422).
            // Not yet device-confirmed.
            //
            // D-425 (follow-up, same day): the 5,359 empty-POS rows noted above, fixed on explicit user
            // request. Not individually reviewed with native-fluency linguistic judgement the way the
            // German/English rounds' own noise cleanups were (this session has no Greek fluency to do so
            // with the same confidence) - a structural check instead: every one of the 5,359 words consists
            // purely of Greek-script characters except 6, confirmed genuine extraction noise, not guessed -
            // 5 of them ("ισοτιµίας"/"τοµέα"/"ισοτιµία"/"τιµή"/"εφαρµογή") are Unicode-confusable duplicates
            // of an already-present, correctly-spelled, far-higher-frequency word, using U+00B5 MICRO SIGN
            // where the correct spelling uses U+03BC GREEK SMALL LETTER MU (visually near-identical,
            // different codepoint) - confirmed by direct lookup, e.g. "τιμή" (correct mu) already exists at
            // freq 2307, `NOUN`, vs. the confusable "τιµή" (micro sign) at freq 4 with no tag at all; removed
            // outright, same treatment as D-402's own confirmed-noise removals for German. The remaining
            // 5,354 - all frequency 4-24, the very bottom of the corpus, matching D-402's own finding that
            // low-frequency `OTHER`-adjacent rows are where noise concentrates, but the overwhelming majority
            // read as genuine rare Greek word-forms and proper nouns/surnames on inspection - tagged `OTHER`
            // outright rather than individually classified, matching the same default every other
            // not-yet-specifically-tagged word in this dictionary already carries; a future Wortfamilien-
            // style pass could still upgrade any of them to a real POS the same way D-424 already did for
            // the rest of the dictionary. `dictionaries/el/version.txt` 3 -> 4, pack rebuilt and verified
            // byte-identical after unzip, `LanguagePackCatalog` version 3 -> 4. No new tests (data-only).
            // Not yet device-confirmed.
            //
            // D-426 (bugfix, found via a follow-up "check for markup/noise" request, same day as D-424/
            // D-425): D-424's own generic form-extraction ("every grammatically-tagged form, however many")
            // turned out too permissive for a handful of real Wiktionary data shapes that are not themselves
            // standalone words - found via post-ship spot-check, not caught before the first run. Confirmed
            // examples, not guessed: a bare declension-table ending documented with a leading hyphen
            // (`"-ῶνος"` - "this class's genitive plural ends in -ῶνος", not itself a word), a footnote-
            // number artifact glued onto a form (`"απεδέχθη3ο"`), a cross-referenced Latin-script synonym or
            // transliteration mistaken for a Greek form (`"Urticaria"`, `"Korinthios"`), and genuine alternate
            // spellings joined by a `/` or `\` separator into one unparsed string (`"άρκεσε/ήρκεσε"` - the
            // augmented and unaugmented aorist, both genuinely valid, never split apart). Fixed at the root:
            // `extract_wiktionary.py` now splits on `/`/`\` first (recovering both real forms instead of
            // losing both) and then requires every accepted form to consist purely of Greek-script
            // characters - a single check that subsumes the digit/punctuation/Latin-letter/leading-hyphen
            // cases individually, since none of those shapes is ever a genuine Modern Greek word form.
            // Separately, the same follow-up request also surfaced 24 more instances of §371/D-425's own
            // Unicode-confusable-mu bug (U+00B5 MICRO SIGN vs U+03BC GREEK SMALL LETTER MU) that the D-425
            // fix had missed - that round only scanned the empty-POS subset, not the whole file; this round's
            // full-file scan found and removed all 24, each individually confirmed against an existing,
            // correctly-spelled, far-higher-frequency counterpart first, not assumed (e.g. confusable `"µε"`
            // vs. the correct, already-`PREPOSITION`-tagged `"με"`, freq 274401). Three genuine unit-symbol
            // rows (`"χλμ²"`/`"χμ²"`/`"μ²"`) and the ordinal marker `"Βʹ"` were confirmed NOT to be confusable
            // duplicates (no micro-sign present) and left untouched, matching this project's own established
            // precedent of keeping legitimate unit symbols.
            //
            // Re-derived from the pre-D424 original (120,000 rows, retrieved from git history) with the fixed
            // extraction script, rather than patching the already-corrupted merged file, for full internal
            // consistency. `dict.tsv` 120,000 -> 154,338 rows this time (vs. D-424's own first, now-superseded
            // 154,387 - the difference is entirely the ~30 corrupted rows this round prevents from ever being
            // generated, plus the 24 mu-duplicates now caught up front). Every check from D-424/D-425 re-run
            // clean: 0 case-insensitive duplicates, 0 empty POS fields, 0 non-positive frequencies, 0 orphaned
            // lemma links, all 14 distinct tag combinations in canonical enum order (verified in Python, not
            // shell `sort -u` - Git Bash's own `sort` does not collate Greek UTF-8 correctly on this machine
            // and printed visually-duplicate-looking lines for genuinely-identical combos, a false alarm
            // caught and re-verified, not a real data issue). `dictionaries/el/version.txt` 4 -> 5, pack
            // rebuilt and verified byte-identical after unzip, `LanguagePackCatalog` version 4 -> 5. No new
            // tests (data-only). Not yet device-confirmed.
            //
            // D-444: bare-NOUN capitalisation-safety fix - 46,608 rows carried the tag set exactly `{NOUN}`
            // with no `OTHER` paired in, found while building French's/Spanish's own Wortfamilien completion
            // (the Language Contribution Guide's own step 4 "mandatory bare-noun safety check", added this
            // round). `CapitalisationEngine`'s rule 3 (`isPureNoun -> true`) reads only the tag set, not
            // frequency or how central a sense actually is - a genuine but rare/archaic Wiktionary noun sense
            // for an otherwise non-nominal word was enough to wrongly force capitalisation every time that
            // word was typed, same root cause as English's own D-444 fix (see that entry above). Mechanical,
            // unconditional fix (`dictionaries/el/fix_bare_noun.py`): every row whose tag set is exactly
            // `{NOUN}` gets `OTHER` added; word/frequency columns and every other tag combination (including
            // every `PROPER_NOUN` row) untouched - confirmed via diff, not assumed. `dictionaries/el/
            // version.txt` 5 -> 6, pack rebuilt (new `dictionaries/el/build_zip.py`, this pack never had one
            // checked in before), `LanguagePackCatalog` version 5 -> 6. No new tests (data-only). Not yet
            // device-confirmed.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 2667 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 79 cycles found; 79 resolved by dropping every link among their members (fails open to
            // pre-D-404-Tier-2 behaviour for that pair).
            //
            // `dictionaries/el/version.txt` 6 -> 7, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 6 -> 7. Data-only; no Kotlin touched.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-611: version 76 removes 8,795 rare names that no source knows. Numbers: `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 78,
            quality = 65,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.FRENCH,
            // D-441: first French language pack, built following the Language Contribution Guide's own
            // §8 "one-shot pipeline" end to end (D-314's AZERTY geometry already existed; this round is
            // the dictionary/hints/diacritics/abbreviations/rules half).
            //
            // D-441-followup, same day: the first pass (dict.tsv from a 12,000-word OpenSubtitles-derived
            // list) was explicitly rejected by the user as too thin and not matching the guide's own
            // pipeline - redone properly against a real corpus. dict.tsv: 208,204 words - real frequency
            // counts from an actual French Wikipedia XML dump (frwiki-latest-pages-articles1.xml-
            // p1p306134.bz2, the official first split, capped at its own first 80,000 articles for this
            // machine's real memory headroom - 16GB total, ~4.5GB free - not the full ~306,000-article
            // part; 136.8M real tokens processed), rescaled to German's own frequency magnitude (rank-1 ->
            // ~1,000,000). POS tags are real, not guessed: merged against kaikki.org's French Wiktionary
            // extract (wiktextract, MIT tool / CC BY-SA content - same licence family as German's/Greek's
            // own Wiktionary-derived data, 402,395 entries, 385,932 distinct word strings) - a word found
            // there gets kaikki's own real part of speech; one not found is still kept, tagged OTHER, once
            // its own real corpus count clears 20 occurrences (low enough to keep genuine words Wiktionary
            // has no page for, high enough that one-off tokeniser noise mostly does not), *unless* it is
            // also a common word (frequency >= 100) in this project's own bundled en/dict.tsv - 11,086
            // rows removed this way, confirmed by hand-sampling to catch real English-quote contamination
            // ("countries"/"reviews"/"genocide"/"tourist") while leaving genuine rare French vocabulary
            // ("écobuage"/"hémiptères"/"inexactitudes") alone. A French common noun is deliberately tagged
            // NOUN,OTHER rather than a bare NOUN (verified: zero bare-NOUN rows in the final file):
            // CapitalisationEngine's own §6 rule 3 ("a pure noun is capitalised automatically") is
            // unconditional, not gated by Language, and French - unlike German - does not capitalise
            // common nouns; pairing with OTHER keeps the NOUN signal for A-05's split-safety gate while
            // correctly landing on rule 5's "ambiguous, no automatic correction" outcome instead. A
            // PROPER_NOUN tag is dropped whenever kaikki also saw the same string used as anything else
            // (`pierre`/`jean` are real common nouns and real first names; PROPER_NOUN forces
            // capitalisation unconditionally ahead of every other rule, so keeping it for either would
            // have wrongly capitalised the far more frequent common-noun reading every time). bigram.tsv:
            // 984,792 rows (>=10 real occurrences each) from the same real dump corpus - not the
            // OpenSubtitles source, a genuinely different, much larger sample (3,323,663 distinct pairs at
            // >=3 before this round's own >=10 cutoff). hints.tsv/diacritics.tsv/abbreviations.tsv
            // unchanged from the first pass - French's own AltGr set (a=à, c=ç, e=é, g=œ, i=î, j=ï, k=ë,
            // l=«, o=ô, r=», s=€, t=ê, u=ù, w=è, y=â, z=û, plus German's own 10 language-neutral
            // math/typography assignments kept as-is), the full diacritic-variant table, and a hand-
            // curated sentence-boundary abbreviation list. FrenchRules (LanguageRulesRegistry):
            // decimalCommaGluesDigits=true, timeSuggestionWord=null, bundledConfusablesBlacklist=empty -
            // D-442 made KeyboardProximity layout-aware and unblocked a real AZERTY confusables scan
            // (994 candidates found, mostly short 2-3-letter tokens - `ve`/`ka`/`st`/... - risking
            // autocorrect into a common neighbour), but several are genuine French abbreviations/loanwords
            // (`dj`/`led`/`fn`/`lr`/`crs`/`onf`) this round's own non-native French judgement could not
            // confidently separate from corpus noise at this length - left for native review rather than
            // guessed at (see FrenchRules's own KDoc). Not device-confirmed, and - per the guide's own
            // mandatory step 11 - not yet reviewed by a native French speaker: this is a "pretty good",
            // pipeline-built pack (now built from real corpus data at real scale, not a small proxy
            // source), not native-reviewed quality.
            //
            // D-444: dict.tsv's own POS source was itself the wrong kaikki file - found only when the user
            // directly asked "why is the French one so small?" while a completely separate task (Spanish
            // Wortfamilien completion) was underway. `kaikki.org/dictionary/French/` (used above, 56.5MB)
            // is the *English* Wiktionary edition's own coverage of French; `kaikki.org/dictionary/
            // downloads/fr/fr-extract.jsonl.gz` (714.6MB - a 12x difference) is French Wiktionnaire's own,
            // genuinely native edition - the correct source, used for German/Greek from the start but never
            // for French/Spanish until now. Rebuilt dict.tsv's POS tagging and, new this round, its full
            // Wortfamilien lemma-linking (D-412, previously entirely absent for French - `dict.tsv` never
            // carried a 4th `lemma` column at all) from this corrected source, keeping the existing real
            // Wikipedia-dump frequency numbers unchanged (those were never wrong - only the POS source was).
            // `dictionaries/fr/extract_wiktionary.py`/`merge_wiktionary.py` (new, modelled directly on
            // `dictionaries/el/extract_wiktionary.py`'s own generic per-form extraction, not English's
            // fixed-slot one - French's conjugation has too many combinations for named slots, the identical
            // reasoning Greek's own module comment already gives). Two real, found-the-hard-way bugs fixed
            // in the same round, both documented in `AdaptKey-History.md`'s own D-444 entry in full:
            // (1) a whole class of entries in this edition are individually-paged conjugated *forms* of
            // another lemma (`senses[].form_of`, not the top-level `tags` field English/Greek's own scripts
            // check) - unfiltered, this inflated the raw "verb" entry count 30x (1,265,901 raw vs. 40,263
            // genuine lemmas); (2) this edition writes an ambiguous-subject slot as one string, "il/elle/on
            // mange" (the pronoun alternatives joined by "/", the real verb glued on after a space only on
            // the last one) - naively splitting on "/" first produced bogus bare-pronoun "forms" ("il"/
            // "elle"), which poisoned the frequency-ratio calibration (verb ratio briefly computed as
            // ~163x, an impossible value for a real form/lemma relationship) before a sanity-check of the
            // calibration's own top outliers caught it; fixed by taking the last whitespace-separated token
            // first, only then splitting for a genuine word-level alternation.
            //
            // Also new this round: proper-noun tagging now checks the word's own *full* kaikki pos
            // vocabulary (a new `wiktionary_allpos.tsv`), not just whether the existing dict.tsv row already
            // carried a non-`OTHER` tag - the row-based check missed a real collision (French "les", a
            // pronoun, also has a rare Wiktionary "name"/surname entry; its dict.tsv row's prior tag was
            // bare `OTHER`, which the old check treated as "no collision"), confirmed and fixed the same
            // session the bare-noun safety check below was written. And the mandatory bare-noun safety check
            // itself (Language Contribution Guide's own revised step 4, written this round after the same
            // gap was found - independently - in English's and Greek's own already-shipped dictionaries,
            // see those Entries' own D-444 notes): any tag set that becomes exactly `{NOUN}` gets `OTHER`
            // added automatically, verified zero remaining bare-`NOUN` rows in the final file.
            //
            // Net result: `dict.tsv` 208,204 -> 373,700 rows (+165,496: 74,006 existing lemmas newly tagged
            // via the correct source, 100,205 existing rows linked to a lemma, 165,496 missing inflected
            // forms generated - noun ratio 0.50, verb ratio 0.25, adjective ratio 0.53, each calibrated from
            // real already-matched pairs). Re-verified clean: 0 case-insensitive duplicates, 0 non-positive
            // frequencies, 0 orphaned lemma links, 0 bare-NOUN rows, `pierre`/`jean` still correctly
            // `NOUN,OTHER` not `PROPER_NOUN`. `dictionaries/confusables_scan.py` re-run against the much
            // larger dictionary: 1,050 candidates (was 994) - same shape as before, left uncurated for the
            // same native-review reason. `dictionaries/fr/version.txt` 1 -> 2, pack rebuilt (7.7MB -> 8.7MB).
            // No new tests (data-only). Not device-confirmed. Still not native-speaker reviewed (guide step
            // 11) - the correction this round is a real quality improvement, not a substitute for that gate.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 19588 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 3893 cycles found; 3893 resolved by dropping every link among their members (fails open
            // to pre-D-404-Tier-2 behaviour for that pair).
            //
            // `dictionaries/fr/version.txt` 2 -> 3, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 2 -> 3. Data-only; no Kotlin touched.
            // D-497-followup (§519, v1.2.78): a â / e é,è,ê,ë / i î,ï / u ù,û variants (the old one-hint workaround hints on t/w/y/z/k stay - deliberate duplication) - dictionaries/fr/version.txt 3 -> 4, this Entry 3 -> 4.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 4 -> 5, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 4 -> 5.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 5 -> 6, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 5 -> 6.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 78,
            quality = 66,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.SPANISH,
            // D-443: first Spanish language pack, built directly to the real-corpus/real-lexicon method
            // D-441-followup (French, AdaptKey-History.md §415) ended up on - not the earlier, explicitly-
            // superseded first pass (a small OpenSubtitles-derived list, heuristic suffix-based POS tagging,
            // live-random-article bigram sampling). No intermediate/heuristic step was taken for Spanish at
            // all, per explicit user instruction. Spanish already uses the ordinary QWERTY row geometry
            // (LayoutRegistry.kindFor -> LayoutKind.LATIN_QWERTY, no dedicated layout code needed, unlike
            // French's own D-314 AZERTY work) and already had a real character-trigram profile
            // (language_profiles.tsv, "es", since D-280) - both prerequisites already satisfied.
            //
            // dict.tsv: 233,636 words - real frequency counts from an actual Spanish Wikipedia XML dump
            // (eswiki-latest-pages-articles1.xml-p1p159400.bz2, the official first split - the entire
            // ns=0/non-redirect content of that split was processed, 47,669 pages, well under the extractor's
            // own PAGE_CAP=100,000 safety cap; the machine's real free RAM was checked live before starting
            // (~6.3GB, more headroom than French's own ~4.5GB) and the cap was raised only modestly, not
            // scaled up blindly, following the French round's own confirmed-safe 80,000-page/~3.3GB-resident
            // data point). 91.97M real tokens processed, rescaled to German's own frequency magnitude
            // (rank-1 -> ~1,000,000). POS tags are real, not guessed: merged against kaikki.org's Spanish
            // Wiktionary extract (wiktextract, MIT tool / CC BY-SA content - same licence family as German's/
            // Greek's/French's own Wiktionary-derived data, 809,603 entries, 769,370 distinct word strings) -
            // a word found there gets kaikki's own real part of speech; one not found is still kept, tagged
            // OTHER, once its own real corpus count clears 20 occurrences, *unless* it is also a common word
            // (frequency >= 100) in this project's own bundled en/dict.tsv - 12,049 rows removed this way,
            // the same targeted noise signal French's own round used. A Spanish common noun is deliberately
            // tagged NOUN,OTHER rather than a bare NOUN (verified: zero bare-NOUN rows in the final file) -
            // CapitalisationEngine's own §6 rule 3 is unconditional, not gated by Language, and Spanish -
            // like French/English, unlike German - does not capitalise common nouns. A PROPER_NOUN tag is
            // dropped whenever kaikki also saw the same string used as anything else - actively checked for
            // Spanish's own real name/common-noun collisions (per explicit user instruction, not merely
            // reusing the French pierre/jean precedent): "sol"/"paz"/"victoria"/"luz"/"estrella"/"blanca"/
            // "clara"/"esperanza"/"flor"/"dolores"/"pilar"/"mercedes"/"rosario"/"milagros"/"amparo"/
            // "remedios"/"consuelo" - every one a real Spanish first name and a real common noun - all
            // correctly landed as NOUN,OTHER/NOUN,ADJECTIVE/NOUN,VERB, never PROPER_NOUN, confirmed by direct
            // inspection of the final dict.tsv rather than assumed. bigram.tsv: 732,856 rows (>=10 real
            // occurrences each, the same final cutoff French's own published pack uses) from the identical
            // real dump corpus (2,489,688 distinct pairs at >=3 before this cutoff). hints.tsv/diacritics.tsv/
            // abbreviations.tsv are Spanish's own, not reused from German/French: hints.tsv keeps German's 10
            // language-neutral math/typography assignments (b=*, d=°, f=ƒ, h=#, m=-, n=+, p=π, q=@, v=/, x=×)
            // and gives the remaining 16 letters Spanish's own accents/punctuation - a=á, e=é, i=í, o=ó, u=ú,
            // w=ü (u is already spoken for by ú, so the diaeresis - needed for "güe"/"güi" words like
            // "pingüino" - sits on the rare loanword-only letter w instead), l=ñ (mirroring the real Spanish
            // hardware keyboard's own Ñ-next-to-L placement, per explicit user instruction that ñ must not
            // sit on n - n already carries the language-neutral "+"), c=¿, j=¡ (the two Spanish-iconic
            // inverted punctuation marks), g=«, r=» (Spanish's own standard quotation-mark convention), s=€,
            // t=º, y=ª (the masculine/feminine ordinal indicators - a genuinely Spanish-specific typographic
            // convention, the same "°" role German's own set already fills for degree), k/z filled with
            // generically useful remaining typography (—, …). diacritics.tsv: a→á, e→é, i→í, o→ó, u→ú,ü, and
            // n→ñ - included even though ñ is not a genuine alternate-ASCII-spelling convention the way
            // German's ß/ss is (there is no legitimate "write ñ as nn" tradition), but the underlying
            // base-letter-to-real-variant shape is otherwise identical to every other entry here, so the
            // ordinary DataDiacriticFolding mechanism (D-436) already handles it correctly with no dedicated
            // hardcoded special case needed, unlike German's own Umlaut object. abbreviations.tsv: a
            // hand-curated ~26-entry Spanish sentence-boundary abbreviation list (sr./sra./dr./ud./pág./núm./
            // etc.).
            //
            // SpanishRules (LanguageRulesRegistry): decimalCommaGluesDigits=true (the RAE/Spain convention;
            // several Latin American locales use a point instead, not representable separately in this app's
            // current per-language, not per-region, model), timeSuggestionWord=null,
            // bundledConfusablesBlacklist=empty. `dictionaries/confusables_scan.py dictionaries/es/dict.tsv
            // qwerty 30` ran cleanly (Spanish needed no KeyboardProximity work first, unlike French's own
            // D-442 AZERTY prerequisite) and found 625 candidate pairs, the overwhelming majority short (2-3
            // letter) tokens risking autocorrect into a common neighbouring function word - reviewed by hand,
            // same as French's own AZERTY scan, and left deliberately uncurated: several are genuine Spanish
            // words/contractions this round's own non-native judgement confirmed real (fe/ve/re/pa/eh - faith/
            // "goes or sees"/musical note or colloquial intensifier/colloquial "para"/interjection) sitting
            // right alongside genuinely ambiguous short fragments (we/ce/dd/sn/rn) this round could not
            // confidently rule out as pure noise rather than an abbreviation-with-its-period-stripped
            // artefact or a foreign name fragment - left for native review rather than guessed at.
            //
            // Not device-confirmed, and - per the guide's own mandatory step 11 - deliberately NOT claimed to
            // have passed a native-Spanish-speaker review: real corpus scale from the start this time (no
            // superseded first pass, unlike French's own D-441/D-441-followup history), but still a "pretty
            // good" pipeline-built pack, not native-reviewed quality.
            //
            // D-444: same wrong-kaikki-source bug as French's own D-444 entry (see that Entry above for the
            // full story of how it was found: the user asking "why is the French one so small?" mid-way
            // through this pack's own Wortfamilien completion). `kaikki.org/dictionary/Spanish/` (used
            // above, 91MB) is the English Wiktionary edition's own coverage of Spanish; `kaikki.org/
            // dictionary/downloads/es/es-extract.jsonl.gz` (99.3MB - a smaller, easy-to-miss gap than
            // French's own 12x one, but the wrong file regardless) is Spanish Wiktionary's own genuinely
            // native edition. Rebuilt dict.tsv's POS tagging and added its first-ever Wortfamilien
            // lemma-linking (D-412 - `dict.tsv` never carried a `lemma` column before this round) from the
            // corrected source, keeping the existing real Wikipedia-dump frequency numbers unchanged.
            // `dictionaries/es/extract_wiktionary.py`/`merge_wiktionary.py` (new, same generic per-form
            // shape as `dictionaries/fr/extract_wiktionary.py`'s own D-444 round, built the same session -
            // Spanish's real verb count (647,802 raw "verb" entries, only ~19,000 genuine lemmas with their
            // own conjugation table) shows the identical individually-paged-conjugated-form shape French's
            // own round found, so the same `senses[].form_of` filter applies here too; Spanish's own output
            // was checked directly and does *not* have French's second bug (the "il/elle/on mange" combined-
            // pronoun slot notation - every generated form was already a clean single word), but the same
            // defensive fix was ported over anyway so both language scripts share one robust extraction rule
            // rather than relying on this edition happening not to need it.
            //
            // Also new this round: proper-noun tagging now checks the word's own *full* kaikki pos
            // vocabulary (a new `wiktionary_allpos.tsv`), not just whether the existing dict.tsv row already
            // carried a non-`OTHER` tag - the row-based check missed a real collision (Spanish "les", a
            // pronoun, also has a rare Wiktionary "name"/surname entry; its dict.tsv row's prior tag was
            // bare `OTHER`, which the old check treated as "no collision" - confirmed via direct grep before
            // the fix, and confirmed correctly `OTHER` again afterward). And the mandatory bare-noun safety
            // check itself (Language Contribution Guide's own revised step 4, written this round after the
            // same gap was found independently in English's and Greek's own already-shipped dictionaries,
            // see those Entries' own D-444 notes): any tag set that becomes exactly `{NOUN}` gets `OTHER`
            // added automatically - re-verified the `sol`/`paz`/`victoria`/... name/common-noun collisions
            // this pack's own first pass already found stay correctly `NOUN,OTHER`, never `PROPER_NOUN`,
            // after this round's retagging too.
            //
            // Net result: `dict.tsv` 233,636 -> 419,571 rows (+185,935: 51,200 existing lemmas newly tagged
            // via the correct source, 101,620 existing rows linked to a lemma, 185,935 missing inflected
            // forms generated - noun ratio 0.47, verb ratio 0.33, adjective ratio 0.60, each calibrated from
            // real already-matched pairs). Re-verified clean: 0 case-insensitive duplicates, 0 non-positive
            // frequencies, 0 orphaned lemma links, 0 bare-NOUN rows. `dictionaries/confusables_scan.py`
            // re-run against the much larger dictionary: 650 candidates (was 625) - same shape as before,
            // left uncurated for the same native-review reason. `dictionaries/es/version.txt` 1 -> 2, pack
            // rebuilt (6.1MB -> 7.1MB). No new tests (data-only). Not device-confirmed. Still not
            // native-speaker reviewed (guide step 11) - the correction this round is a real quality
            // improvement, not a substitute for that gate.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 14792 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). No cycles in this pack.
            //
            // `dictionaries/es/version.txt` 2 -> 3, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 2 -> 3. Data-only; no Kotlin touched.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 3 -> 4, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 3 -> 4.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 4 -> 5, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 4 -> 5.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 78,
            quality = 63,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.PORTUGUESE,
            // D-445: first Portuguese language pack, built via the Language Contribution Guide's own §8
            // real-corpus/real-lexicon pipeline in one continuous autonomous run together with Italian
            // (D-446) and Dutch (D-447), per explicit user instruction - see those Entries below for their
            // own numbers. Portuguese already used ordinary QWERTY (no dedicated layout code needed) and
            // already had a real character-trigram profile (`language_profiles.tsv`, "pt", since D-280).
            //
            // **Explicit user correction mid-round, worth recording**: the first attempt used a single
            // capped Wikipedia dump split (105,695 pages, the French/Spanish D-441/D-443 precedent) - the
            // user judged this "obviously too small" and required the COMPLETE Wikipedia dump be processed
            // for all three languages, not a page-capped first split. Re-done against
            // `ptwiki-latest-pages-articles.xml.bz2` (the single combined full dump, 2.72GB compressed) -
            // `dictionaries/pt/extract_wiki_dump.py` gained two real additions over the French/Spanish
            // reference to make full-dump-scale processing tractable in one night: multiprocessing across
            // this machine's 6 physical/12 logical cores for the CPU-heavy per-page cleaning/tokenising
            // step, and periodic hapax pruning (dropping count==1 entries once a Counter grows past a size
            // threshold) to keep memory bounded over a full-scale run instead of a capped one. Result: the
            // ENTIRE dump processed - 1,181,337 real (ns=0, non-redirect) pages, 488,957,696 real tokens -
            // an order of magnitude more real corpus data than any capped-dump language this project has
            // built so far.
            //
            // **A second real, confirmed structural finding, unrelated to the dump-size correction above**:
            // Portuguese's own native Wiktionary edition (`kaikki.org/dictionary/downloads/pt/
            // pt-extract.jsonl.gz`, 35.4MB compressed) is the correct, mandatory source per the guide's own
            // unconditional rule - but is actually SMALLER than the wrong English-Wiktionary-coverage file
            // (54.2MB) - the reverse of French's/Spanish's own pattern (native always bigger there). Still
            // used per the guide's rule regardless of size. More consequentially: this native edition
            // documents Portuguese VERB conjugation richly (79,453 raw "verb" entries, 72,710 senses[].
            // form_of references to another lemma - the same individually-paged-conjugated-form shape every
            // other native edition shows - leaving ~6,700 real verb lemmas with full tables) but essentially
            // does NOT document regular noun/adjective inflection as forms[] data at all: only 137 of 52,477
            // noun lemmas and 70 of 18,413 adjective lemmas have any real form beyond a non-word hyphenation
            // marker ("grego" -> "gre.go", tagged "canonical", excluded). Confirmed by direct inspection of
            // real entries, not assumed, and discussed with the user before proceeding: Portuguese Wortfamilien
            // completion is therefore real and complete for VERBS only this round (noun ratio n=29 pairs,
            // adjective ratio n=16 pairs - both far too sparse to mean anything, versus verb ratio n=28,416)
            // - nouns/adjectives keep whatever the base dict.tsv/POS-tagging pass already produced, with only
            // 129 generated noun forms and 36 generated adjective forms (essentially incidental alternate-
            // spelling/superlative entries, not systematic paradigm completion). This is a genuine, confirmed
            // source limitation - not a bug in `extract_wiktionary.py`/`merge_wiktionary.py` - documented
            // honestly rather than silently passed off as parity with French/Spanish/Italian/Dutch.
            //
            // `dict.tsv`: 535,869 rows (325,579 from the initial Wikipedia-frequency + kaikki-POS merge,
            // +210,290 from Wortfamilien completion - 210,125 of those generated verb forms alone). POS
            // tagging: a word found in kaikki gets its real part of speech; one not found is kept, tagged
            // OTHER, once its own real corpus count clears 20 occurrences (274,565 kept this way, 2,684,749
            // below-floor rows dropped), unless it is also a common word (frequency >= 100) in this
            // project's own bundled `en/dict.tsv` (14,968 rows removed this way - the same targeted noise
            // signal French/Spanish/Italian/Dutch all use). Mandatory bare-noun safety check (Guide step 4):
            // 0 bare-NOUN rows in the final file. `bigram.tsv`: 2,814,934 rows (>=10 real occurrences,
            // matching French's/Spanish's own final cutoff) from 6,561,082 rows at the raw >=3
            // extraction-time floor.
            //
            // `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` are Portuguese's own, not reused: hints.tsv
            // keeps German's 10 language-neutral math/typography assignments (b=*, d=°, f=ƒ, h=#, m=-, n=+,
            // p=π, q=@, v=/, x=×) and gives the remaining 16 letters Portuguese-specific content - a=ã, c=ç,
            // e=é, i=í, o=õ, u=ú (the six accented/cedilla base letters - one representative variant per
            // key, `diacritics.tsv` keeps the full set), g=«/r=» (quotation marks), s=€ (currency), t=º/y=ª
            // (masculine/feminine ordinal indicators, the same role German's own ° fills for degree),
            // j/k/l/w/z filled with generically useful remaining typography (—, …, &, §, •). `diacritics.tsv`:
            // a→ã,á,à,â; c→ç; e→é,ê; i→í; o→ó,ô,õ; u→ú. `abbreviations.tsv`: a hand-curated ~30-entry
            // Portuguese sentence-boundary abbreviation list (sr./dr./prof./av./etc./...).
            //
            // `PortugueseRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true (both European and
            // Brazilian Portuguese), `timeSuggestionWord`=null (no single-word "Uhr"-style convention),
            // `bundledConfusablesBlacklist`=empty. `dictionaries/confusables_scan.py dictionaries/pt/dict.tsv
            // qwerty 30` found 901 candidate pairs - left deliberately uncurated, the same "cannot confidently
            // separate a genuine short Portuguese word/abbreviation from real corpus noise without native
            // fluency" reasoning French/Spanish/Italian/Dutch all document; a spot-check during this round
            // directly confirmed the risk of guessing - "sei" (176, a real, common word: "eu sei" = "I know")
            // appeared as a candidate risking autocorrect toward "seu" (46,532), exactly the kind of call this
            // round's own non-native judgement cannot safely make.
            //
            // Quality gate (Guide §8): 0 case-insensitive duplicates, 0 non-positive frequencies, 0 orphaned
            // lemma links, 0 bare-NOUN rows - all re-verified directly against the final file, not assumed.
            // New tests: `LanguageRulesTest` gained a `Portuguese resolves to PortugueseRules` case plus its
            // own `PortugueseRules`-mirroring test block, matching `FrenchRules`/`SpanishRules`'s existing
            // shape. `LanguagePackCatalogTest` needed no change - already fully generic over `ENTRIES`.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been
            // reviewed by anyone who actually speaks Portuguese. Real, full-dump corpus scale (488.96M real
            // tokens) and a real lexicon, but still "pretty good" in the guide's own sense - and, unlike
            // French/Spanish/Italian/Dutch, genuinely incomplete for noun/adjective word-family data
            // specifically (a confirmed source limitation, not merely "not yet reviewed"). Not
            // device-confirmed either.
            //
            // D-445-followup (`dictionaries/pt/generate_plurals.py`, new): a conservative, rule-based noun/
            // adjective PLURAL generator, built on explicit user request to close part of the gap above,
            // scoped deliberately narrowly to only mechanical, low-risk suffix rules - vowel-ending -> +s;
            // -m -> -ns; -r -> +es; -z -> +es (skipped when preceded by "ui"/"ai" - the juiz/raiz-style
            // hiatus-accent risk); -al/-el/-ol/-ul -> -ais/-éis/-óis/-uis (skipped when the word already
            // carries an earlier accent, a proparoxytone signal like cônsul). Every genuinely ambiguous class
            // is explicitly skipped rather than guessed at, per direct instruction not to manufacture data:
            // -s-ending words (lápis/vírus-style invariable vs. mês/país-style oxytone -es, not reliably
            // distinguishable by spelling), -il-ending words (the identical stress ambiguity), -ão-ending
            // words (three genuinely competing patterns - -ões/-ães/-ãos - with real dialectal variation even
            // in reference grammars for some members), and adjective gender-pair (-o/-a) generation (no
            // reliable per-word signal for which adjectives even take this alternation). Calibration ratio
            // (0.4474) measured empirically from 17,223 real already-matched pairs (the predicted plural
            // already existing as its own real dict.tsv entry), the same technique `merge_wiktionary.py`
            // already uses, not guessed. Result: `dict.tsv` 535,869 -> 558,148 rows (+22,279 generated
            // plurals; 17,225 further existing words linked to their singular via `lemma`; 6,736 eligible
            // words correctly matched no safe rule and were left untouched). Quality gate re-verified: 0
            // duplicates, 0 non-positive frequencies, 0 orphaned lemma links, 0 bare-NOUN rows. `dictionaries/
            // pt/version.txt` 1 -> 2, pack rebuilt. Verbs/adjectives' own Wortfamilien scope from D-445 itself
            // is otherwise unchanged - this round only adds plurals, nothing else.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 3026 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). No cycles in this pack.
            //
            // `dictionaries/pt/version.txt` 2 -> 3, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 2 -> 3. Data-only; no Kotlin touched.
            // D-497-followup (§519, v1.2.78): a á,ã,â,à / e é,ê / o ó,õ,ô variants (corner glyphs of a/o now lead with á/ó) - dictionaries/pt/version.txt 3 -> 4, this Entry 3 -> 4.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 4 -> 5, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 4 -> 5.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 5 -> 6, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 5 -> 6.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 78,
            quality = 61,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.ITALIAN,
            // D-446: first Italian language pack - see the Portuguese Entry (D-445) directly above for the
            // shared context (the same one-shot autonomous pt/it/nl round, full-dump-only per the user's own
            // mid-round correction, the multiprocessing/hapax-pruning extractor). Italian already used
            // ordinary QWERTY and already had a real character-trigram profile (`language_profiles.tsv`,
            // "it", since D-280).
            //
            // Unlike Portuguese, Italian's own native Wiktionary edition (`kaikki.org/dictionary/downloads/
            // it/it-extract.jsonl.gz`, 40.0MB - again smaller than the wrong English-Wiktionary-coverage
            // file, 74.2MB, the same reversed-from-French/Spanish size pattern Portuguese's own round found,
            // still the correct mandatory choice regardless) documents noun/adjective inflection RICHLY, not
            // sparsely - confirmed directly before assuming Portuguese's own scope limitation would repeat
            // here: 22,738 of 37,208 real noun lemmas have real plural/gender forms, 12,072 of 14,972
            // adjective lemmas have real plural/gender/superlative forms (both far above Portuguese's own
            // 137/52,477 and 70/18,413). Verbs show the identical individually-paged-conjugated-form shape
            // every native edition this project has processed shows (462,027 raw "verb" entries, 454,157
            // `senses[].form_of` references - ~7,870 real lemmas). Full three-category Wortfamilien
            // completion therefore applies here, matching French's/Spanish's own parity rather than
            // Portuguese's own verb-only scope.
            //
            // The entire `itwiki-latest-pages-articles.xml.bz2` (4.24GB compressed, the largest dump this
            // project has processed) was processed via the same multiprocessing/hapax-pruning extractor
            // D-445 built - 1,984,914 real pages, 785,078,705 real tokens, the largest raw-token count of any
            // language pack this project has built so far, completed well within the same overnight run.
            //
            // `dict.tsv`: 613,988 rows (455,757 from the initial Wikipedia-frequency + kaikki-POS merge,
            // +158,231 from full Wortfamilien completion - 8,862 noun, 143,232 verb, 6,137 adjective
            // generated forms; calibration ratios noun=0.4340 (n=16,685 pairs), verb=0.5000 (n=36,090),
            // adjective=0.5000 (n=20,583) - all three well-populated, unlike Portuguese's own sparse noun/
            // adjective pair counts). POS tagging: 403,958 words kept unrecognised-by-kaikki (corpus count
            // >=20), 3,522,925 dropped below that floor, 15,053 removed as common-English-word contamination.
            // Proper-noun handling: 3,842 tagged, 595 skipped as real-word collisions (the same `all_pos`
            // broad-collision check French's/Spanish's own D-444 round added). Mandatory bare-noun safety
            // check: 0 bare-NOUN rows. `bigram.tsv`: 4,289,075 rows (>=10 cutoff) from 9,161,636 rows at the
            // raw >=3 extraction floor. Quality gate (`dictionaries/quality_gate.py`): 0 case-insensitive
            // duplicates, 0 non-positive frequencies, 0 orphaned lemma links, 0 bare-NOUN rows - PASS.
            //
            // `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` are Italian's own: `hints.tsv` keeps German's
            // 10 language-neutral assignments and gives the remaining 16 letters Italian content - a=à, e=è,
            // i=ì, o=ò, u=ù (Italian's five accented vowels - `diacritics.tsv` keeps the fuller set: a→à;
            // e→è,é; i→ì; o→ò,ó; u→ù), g=«/r=» (quotes), s=€ (currency), t=º/y=ª (ordinal indicators, also a
            // genuine Italian convention - "3ª edizione"), c=§ (section sign, legal/formal use), and
            // j/k/l/w/z filled with generically useful remaining typography (—, …, &, ₤ - a nod to the
            // historical lira, •). `abbreviations.tsv`: a hand-curated ~27-entry Italian sentence-boundary
            // list (sig./dott./prof./avv./ecc./...).
            //
            // `ItalianRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true, `timeSuggestionWord`
            // =null (no single-word "Uhr"-style convention), `bundledConfusablesBlacklist`=empty -
            // `confusables_scan.py dictionaries/it/dict.tsv qwerty 30` found 2,026 candidate pairs, left
            // deliberately uncurated for the same "cannot confidently separate a genuine short word from
            // real corpus noise without native fluency" reasoning every non-German round documents.
            //
            // New tests: `LanguageRulesTest`'s `Italian resolves to ItalianRules` case and its own
            // `ItalianRules`-mirroring test block were already added alongside Portuguese's own commit (both
            // are language-neutral, zero dictionary-file dependency) - only this `Entry`'s own real numbers
            // were pending until this round's data pipeline actually finished. `LanguagePackCatalogTest`
            // needed no change.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been
            // reviewed by anyone who actually speaks Italian. Real, full-dump corpus scale (785.08M real
            // tokens, the largest of any language pack this project has built) and a complete, real lexicon
            // with full noun/verb/adjective Wortfamilien parity - but still "pretty good" in the guide's own
            // sense, not native-reviewed quality. Not device-confirmed either.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 7579 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 352 cycles found; 352 resolved by dropping every link among their members (fails open to
            // pre-D-404-Tier-2 behaviour for that pair).
            //
            // `dictionaries/it/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-497-followup (§519, v1.2.78): e è,é / o ò,ó / u ù,ú variants - dictionaries/it/version.txt 2 -> 3, this Entry 2 -> 3.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 3 -> 4, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 3 -> 4.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 4 -> 5, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 4 -> 5.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 78,
            quality = 66,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.DUTCH,
            // D-447: first Dutch language pack, third and final of the pt/it/nl overnight one-shot round -
            // see the Portuguese Entry (D-445) directly above for the shared context (full-dump-only per the
            // user's own mid-round correction, the multiprocessing/hapax-pruning extractor). Dutch already
            // used ordinary QWERTY and already had a real character-trigram profile
            // (`language_profiles.tsv`, "nl", since D-280).
            //
            // Like Italian, Dutch's own native Wiktionary edition (`kaikki.org/dictionary/downloads/nl/
            // nl-extract.jsonl.gz`, 127.8MB - here the native file IS the much bigger one, ~4.4x the wrong
            // English-Wiktionary-coverage file's 29.2MB, matching French's/Spanish's own original "native
            // always bigger" pattern rather than Portuguese's/Italian's own reversed one - confirmed both
            // patterns are real, language-dependent, not a single rule) documents noun/adjective inflection
            // very richly: 130,196 of 149,010 real noun lemmas have real forms (plural, and a genuine
            // Dutch-specific "diminutive" form, e.g. huis -> huisje, kept as a real generated NOUN form since
            // it is a genuine everyday word); 15,706 of 19,440 adjective lemmas have real forms (inflected/
            // comparative/superlative/partitive). Full three-category Wortfamilien completion applies here.
            //
            // **A real, serious bug found and fixed before trusting this round's own output - the identical
            // class of "impossible calibration ratio" French's own D-444-followup already taught this
            // project to watch for, caught the same way (a sanity-check of the calibration's own top
            // outliers, not just checking the pipeline "ran").** The first pass computed a verb calibration
            // ratio of ~173x (n=35,225 pairs) - physically impossible for a real inflected-form/lemma
            // relationship. Root cause, confirmed by direct inspection of real entries: Dutch's own
            // conjugation tables are full periphrastic-tense tables (e.g. "ingebakerd zullen hebben" -
            // future perfect infinitive - or, for separable verbs, a two-word single-clause form like
            // "baker in", verb stem first, separable particle last) - the OPPOSITE shape from French's own
            // "il/elle/on mange" pattern (pronoun-prefix(es) first, real verb last) that the shared
            // `last_token()` recovery helper was built for. Applied here, it silently extracted the wrong
            // half every time - `last_token("baker in")` -> `"in"`; `last_token("ingebakerd zullen
            // hebben")` -> `"hebben"` - wrongly linking 18,025 rows across the whole file to a bare `"in"`/
            // `"hebben"`/`"worden"`/`"zijn"`, each an extremely common, semantically unrelated standalone
            // Dutch word (`"in"` alone: 491,058) whose own astronomical frequency poisoned the ratio.
            // **Fixed at the root** (`dictionaries/nl/extract_wiktionary.py`): no `last_token()` recovery for
            // Dutch at all - any raw form containing whitespace is rejected outright, the same "multi-word
            // forms are excluded" convention every language already applies, simply enforced before any
            // attempt to recover a trailing word rather than after. Dutch's own genuinely useful single-word
            // forms (subordinate-clause forms, both participles) were already present as their own
            // single-word entries, so nothing real was lost - re-run after the fix: verb ratio corrected to
            // a real 0.6667 (n=14,648 pairs), contaminated rows dropped from 18,025 to 5.
            //
            // The entire `nlwiki-latest-pages-articles.xml.bz2` (2.04GB compressed) was processed via the
            // same multiprocessing/hapax-pruning extractor - 2,225,912 real pages, 391,313,011 real tokens.
            //
            // **Net result** (after the fix above): `dict.tsv` 715,368 rows (463,009 from the initial
            // Wikipedia-frequency + kaikki-POS merge, +252,359 from full Wortfamilien completion - 174,646
            // noun, 27,951 verb, 49,762 adjective generated forms; calibration ratios noun=0.5000 (n=24,477
            // pairs), verb=0.6667 (n=14,648, post-fix), adjective=1.0000 (n=7,845)). POS tagging: 331,809
            // words kept unrecognised-by-kaikki (corpus count >=20), 2,058,610 dropped below that floor,
            // 12,614 removed as common-English-word contamination. Proper-noun handling: 6,108 tagged, 917
            // skipped as real-word collisions. Mandatory bare-noun safety check: 0 bare-NOUN rows.
            // `bigram.tsv`: 2,361,683 rows (>=10 cutoff) from 6,046,978 rows at the raw >=3 extraction floor.
            // Quality gate (`dictionaries/quality_gate.py`): 0 case-insensitive duplicates, 0 non-positive
            // frequencies, 0 orphaned lemma links, 0 bare-NOUN rows - PASS.
            //
            // `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` are Dutch's own: `hints.tsv` keeps German's 10
            // language-neutral assignments and gives the remaining 16 letters Dutch content - e=ë, i=ï, o=ö,
            // u=ü (Dutch's trema/diaeresis marks, e.g. coördinatie/geïnteresseerd - `diacritics.tsv` keeps
            // the fuller set: e→ë,é,è; i→ï; o→ö; u→ü), g=„/r=" (Dutch low-quote convention), s=€ (currency),
            // t=— (em dash), c=§ (section sign), a=† (a genuinely Dutch obituary/genealogy convention -
            // "Jan Jansen †1990"), j/k/l/w/y/z filled with generically useful remaining typography (…, &, %,
            // ~, •, ±). `abbreviations.tsv`: a hand-curated ~27-entry Dutch sentence-boundary list (dhr./
            // mevr./dr./prof./bv./enz./...).
            //
            // `DutchRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true,
            // `timeSuggestionWord`="uur" - unlike French/Spanish/Portuguese/Italian, Dutch DOES have a real
            // single-word S-08-style convention after a typed time ("om 14.30 uur"), a genuine locale fact
            // naively fillable rather than left null. `bundledConfusablesBlacklist`=empty -
            // `confusables_scan.py` found 1,364 candidate pairs, left deliberately uncurated for the same
            // "cannot confidently separate a genuine short word from real corpus noise without native
            // fluency" reasoning every non-German round documents.
            //
            // `DutchRules`'s registry/test wiring was already committed alongside Portuguese's own round
            // (§418) - language-neutral, zero dictionary-file dependency. `LanguagePackCatalogTest` needed no
            // change.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been
            // reviewed by anyone who actually speaks Dutch. Real, full-dump corpus scale (391.31M real
            // tokens) and a complete, real lexicon with full noun/verb/adjective Wortfamilien parity (once
            // the periphrastic-form bug above was found and fixed) - but still "pretty good" in the guide's
            // own sense, not native-reviewed quality. Not device-confirmed either. This closes the
            // three-language (pt/it/nl) overnight one-shot round.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 7342 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 1074 cycles found; 1 resolved via attestation (same tier as D-467), 1073 resolved by
            // dropping every link among their members (fails open to pre-D-404-Tier-2 behaviour for that
            // pair).
            //
            // `dictionaries/nl/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 2 -> 3, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 2 -> 3.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 3 -> 4, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 3 -> 4.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 78,
            quality = 66,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.POLISH,
            // D-448: first Polish language pack, built via the Language Contribution Guide's own §8
            // real-corpus/real-lexicon pipeline, first of a second two-language (pl/tr) autonomous round
            // (following directly after the pt/it/nl round above and D-445-followup) on explicit user
            // request, after first checking that both languages had everything the pipeline needs (native
            // Wiktionary edition, a real Wikipedia dump, no missing prerequisite). Polish already used
            // ordinary QWERTY (the standard "Polish programmers" layout, diacritics via AltGr - no dedicated
            // layout code needed) but was not yet in the `Language` enum or `language_profiles.tsv` at all -
            // added both this round.
            //
            // Polish's own native Wiktionary edition (`kaikki.org/dictionary/downloads/pl/pl-extract.jsonl.gz`,
            // 130.7MB, correctly bigger than the wrong English-Wiktionary-coverage file's 65.1MB) documents
            // noun/verb/adjective inflection EXTREMELY richly - the richest of any language this project has
            // built: 50,380 of 67,607 real noun lemmas have real forms (the full 7-case declension -
            // nominative/genitive/dative/accusative/instrumental/locative/vocative - singular+plural);
            // 19,060 of 22,126 adjective lemmas (the same 7 cases x gender - masculine/feminine/neuter/
            // nonvirile - plus comparative/superlative). Verbs show a genuinely different shape from every
            // language built before this round: only 801 of 12,402 raw "verb" entries are `senses[].form_of`
            // references (6.5%, vs. 70-95% for French/Spanish/Italian/Dutch/Portuguese) - most Polish verb
            // lemmas carry their own complete conjugation table directly on the one entry, not spread across
            // individually-paged forms.
            //
            // **A real multi-word-form shape check, per the Guide's own D-447 hardening** (never assume the
            // Dutch fix's own "reject any whitespace-containing form outright" order transfers unmodified):
            // Polish DOES have multi-word forms, but of a different, benign shape - a slash-separated
            // alternative where one side is a real word and the other a bare grammatical-note shorthand,
            // e.g. `"jestem / -(e)m"` (the enclitic contraction note for "być"'s own present tense). Splitting
            // on "/" FIRST (the OPPOSITE order from Dutch's own fix) correctly recovers the real word
            // (`"jestem"`) while the shorthand half (`"-(e)m"`) is separately rejected by `VALID_FORM_RE`;
            // genuine two-word reflexive constructions (Polish `się` is always its own separate word, e.g.
            // `"mieć się"`) are still correctly rejected, since splitting on "/" does nothing to a string with
            // no "/" in it, leaving the whitespace check to catch them as before. A separate, small (9-row)
            // real data quirk was also found and fixed: `"nie"` ("no") turns up as a literal placeholder value
            // in a handful of conjugation-table cells meaning "this form does not exist" (the same role
            // `"-"`/`"—"` already play) - confirmed directly against one real raw entry (`tyć`'s own passive
            // participle slot) before excluding it, not guessed.
            //
            // The entire `plwiki-latest-pages-articles.xml.bz2` (2.73GB compressed) was processed via the
            // same multiprocessing/hapax-pruning extractor D-445 built - 1,706,354 real pages, 383,934,279
            // real tokens.
            //
            // **Net result**: `dict.tsv` 884,720 rows (491,933 from the initial Wikipedia-frequency +
            // kaikki-POS merge, +392,787 from full Wortfamilien completion - 147,229 noun, 153,306 verb,
            // 92,252 adjective generated forms; calibration ratios noun=0.3684 (n=64,346 pairs), verb=0.9474
            // (n=26,141), adjective=0.6667 (n=47,068) - all three sane, re-verified against the Guide's own
            // new mandatory calibration-ratio sanity check before trusting them). POS tagging: 425,849 words
            // kept unrecognised-by-kaikki (corpus count >=20), 3,487,618 dropped below that floor, 14,510
            // removed as common-English-word contamination. Proper-noun handling: 6,203 tagged, 756 skipped
            // as real-word collisions. Mandatory bare-noun safety check: 0 bare-NOUN rows. `bigram.tsv`:
            // 2,855,627 rows (>=10 cutoff) from 7,167,156 rows at the raw >=3 extraction floor. Quality gate:
            // 0 case-insensitive duplicates, 0 non-positive frequencies, 0 orphaned lemma links, 0 bare-NOUN
            // rows - PASS.
            //
            // `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` are Polish's own: `hints.tsv` largely keeps
            // German's 10 language-neutral assignments (`n` was reassigned to `ń`, since Polish's own
            // diacritic set is systematic enough - unlike Spanish's single `ñ` - to deserve its natural base
            // letter over the neutral reuse; `+` moved to `j` instead) and gives the remaining letters real
            // Polish content: `a=ą, c=ć, e=ę, l=ł, n=ń, o=ó, s=ś, z=ż` (the eight base letters with a real
            // diacritic - `diacritics.tsv` keeps the fuller set, `z`->`ź,ż`, the only base letter with two
            // genuine variants), `g=„`/`r="` (the Polish low-quote convention, matching German's own), `t=zł`
            // (the złoty currency symbol, a genuine two-character glyph - `LetterHints.MAX_SYMBOL_LENGTH` is
            // 2, so it fits), `k=—` (Polish's own em-dash dialogue convention), `w=§` (common in Polish legal/
            // administrative text), `i/u/y` filled with generically useful remaining typography (`…`, `&`,
            // `•`). `abbreviations.tsv`: a hand-curated ~25-entry Polish sentence-boundary list (`p.`/`np.`/
            // `tzn.`/`dr.`/`prof.`/...).
            //
            // `PolishRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true, `timeSuggestionWord`
            // =null, `bundledConfusablesBlacklist`=empty - `confusables_scan.py` found 1,198 candidate pairs,
            // left deliberately uncurated for the same reasoning every non-German round documents.
            //
            // New tests: `LanguageRulesTest` gained a `Polish resolves to PolishRules` case plus its own
            // `PolishRules`-mirroring test block. `LanguagePackCatalogTest` needed no change.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been
            // reviewed by anyone who actually speaks Polish. Real, full-dump corpus scale (383.93M real
            // tokens) and a complete, real lexicon with full noun/verb/adjective Wortfamilien parity (the
            // richest inflectional data of any language this project has built) - but still "pretty good" in
            // the guide's own sense, not native-reviewed quality. Not device-confirmed either.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 16416 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 215 cycles found; 215 resolved by dropping every link among their members (fails open to
            // pre-D-404-Tier-2 behaviour for that pair).
            //
            // `dictionaries/pl/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-497-followup (§519, v1.2.78): z ż,ź variant - dictionaries/pl/version.txt 2 -> 3, this Entry 2 -> 3.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 3 -> 4, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 3 -> 4.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 4 -> 5, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 4 -> 5.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 78,
            quality = 63,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.TURKISH,
            // D-449: first Turkish language pack, second and final of the pl/tr autonomous round - see the
            // Polish Entry (D-448) directly above for the shared context. Turkish already used ordinary
            // QWERTY (the dominant real-world "Turkish Q" convention, not the historical, now largely
            // superseded "Turkish F" arrangement) and was not yet in the `Language` enum at all - added
            // (`"tr"`, endonym `"Türkçe"`) this round, alongside Polish.
            //
            // Turkish's own native Wiktionary edition (`kaikki.org/dictionary/downloads/tr/tr-extract.jsonl.gz`,
            // 43.3MB, correctly bigger than the wrong English-Wiktionary-coverage file's 34.1MB) documents
            // noun/adjective inflection richly - 55,687 of 91,839 real noun lemmas have real forms (the full
            // 6-case system: nominative/genitive/dative/accusative/locative/ablative, singular+plural+
            // possessive-person paradigms); 11,009 of 12,081 adjective lemmas (comparative/superlative plus
            // the same case system used predicatively). Verbs show the same "most lemmas carry their own
            // full forms[] table directly" shape Polish's own D-448 round found (only 6,621 of 77,658 raw
            // "verb" entries, 8.5%, are `senses[].form_of` references).
            //
            // **Two real, structural Turkish-specific findings, both confirmed by direct inspection before
            // trusting any output, not assumed:**
            // 1. **Turkish is a postpositional, not prepositional, language, and this Wiktionary edition has
            //    no dedicated closed-class tag for its own postpositions** - checked directly: 0 entries
            //    tagged `prep`/`prep_phrase` anywhere in the whole file. Real Turkish postpositions
            //    (`için`/`gibi`/`kadar`/`göre`/`ile`/...) are instead tagged inconsistently across
            //    `particle`/`adv`/`conj`/`noun`/`adj` depending on the specific word's own other senses -
            //    several of the best-known ones (`sonra`/`doğru`/`karşı`/`dolayı`) already carry real,
            //    competing noun/adjective/adverb senses in this same data. A small hand-curated exception
            //    list was considered and deliberately not built - confidently deciding which of these should
            //    ALSO gain `PREPOSITION` without native Turkish fluency was judged too risky, the same
            //    reasoning that ruled out a curated list for Portuguese's own "-ão" ambiguity. `dict.tsv`
            //    therefore has 0 `PREPOSITION`-tagged rows for Turkish - a genuine, structural finding, not
            //    an oversight (see the Language Contribution Guide's own preposition-tagging step, which now
            //    names this exact exception).
            // 2. **A real ~3,000x-ratio calibration bug, the identical symptom-class Dutch's own D-447 bug
            //    and French's own D-444-followup bug share, caught the same way** (the mandatory
            //    calibration-ratio sanity check the Guide now requires after both): the first adjective
            //    calibration pass found two pairs with ratios of 3105x/3014x - `"obez"` ("obese", freq 34)
            //    linked to bare `"en"` (105,577) and bare `"daha"` (102,492), the analytic comparative/
            //    superlative marker words Turkish ordinarily writes attached to the adjective ("daha X"/
            //    "en X" - see finding 1's own sibling note in `extract_wiktionary.py`'s module docstring).
            //    Confirmed via the real raw JSON entry: `"obez"`'s own `forms[]` documents these two markers
            //    completely bare, without the adjective attached, unlike every other sampled adjective
            //    (`aralık`/`gri`/`Fransızca`/`Türkçe`/`Almanca`, all correctly `"daha X"`/`"en X"`) - a
            //    genuine, isolated source annotation inconsistency (confirmed: only this one word, 2 of
            //    21,994 comparative/superlative forms in the entire file), not a systemic pattern needing a
            //    structural fix. Fixed with a narrow, evidence-based exclusion (bare `"daha"`/`"en"` values
            //    specifically, only when tagged comparative/superlative) - re-run confirmed 0 remaining
            //    contamination, adjective ratio corrected from the impossible 3105x down to a real 0.0303
            //    (n=195).
            //
            // **A third, genuinely different kind of finding - a real casing bug in this project's OWN
            // extraction code, found and fixed before it could silently corrupt the dictionary content
            // itself** (unrelated to the still-open, deliberately-deferred question of how the *app itself*
            // should capitalise Turkish text, see below): ordinary Python `str.lower()` gets the Turkish
            // dotted/dotless I pair wrong - Unicode's default casefolding maps ASCII `"I"` to dotted `"i"`,
            // but Turkish orthography requires `"I"` -> dotless `"ı"` and `"İ"` (dotted capital) -> `"i"`
            // (not the 2-character combining-dot sequence Unicode's own default casefolding of U+0130
            // actually produces). Confirmed the real, silent-corruption risk directly: plain Python
            // `"IŞIK".lower()` produces `"işik"` - a *different, still-plausible-looking* Turkish word, not
            // an error, so this would have corrupted frequency data silently rather than failed loudly. A
            // small `turkish_lower()` helper (swap İ/I to their correct Turkish lower-case forms first, then
            // defer to ordinary Unicode rules for ç/ğ/ö/ş/ü, which have no such quirk) is used throughout
            // both `extract_wiki_dump.py`'s own tokenisation and `extract_wiktionary.py`'s own word/form
            // normalisation - spot-checked directly against the real corpus output before trusting it
            // (`"ışık"` correctly appears at real frequency 15,401; the wrong spelling `"işik"` appears only
            // twice, consistent with organic corpus noise rather than a systematic casing failure). This is
            // pure data-correctness work (getting Turkish *spellings* right in the dictionary itself), fully
            // separate from and not a substitute for the still-open, deliberately-deferred design question
            // named below.
            //
            // The entire `trwiki-latest-pages-articles.xml.bz2` (1.05GB compressed) was processed via the
            // same multiprocessing/hapax-pruning extractor - 698,557 real pages, 136,688,360 real tokens.
            //
            // **Net result**: `dict.tsv` 706,502 rows (257,407 from the initial Wikipedia-frequency +
            // kaikki-POS merge, +449,095 from full noun/verb/adjective Wortfamilien completion - calibration
            // ratios noun=0.0667 (n=33,751 pairs), verb=0.2797 (n=8,090), adjective=0.0303 (n=195, post-fix) -
            // all three re-checked against the Guide's own mandatory sanity check before being trusted).
            // POS tagging: 182,351 words kept unrecognised-by-kaikki (corpus count >=20), 1,909,033 dropped
            // below that floor, 13,477 removed as common-English-word contamination. Proper-noun handling:
            // 21,575 tagged, 3,956 skipped as real-word collisions. Mandatory bare-noun safety check: 0
            // bare-NOUN rows. `bigram.tsv`: 1,122,647 rows (>=10 cutoff) from 3,536,280 rows at the raw >=3
            // extraction floor. Quality gate clean.
            //
            // `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` are Turkish's own: the real, closed 29-letter
            // Turkish alphabet (deliberately excludes q/w/x, not native letters) has six real diacritic
            // letters, each with exactly one variant - `c=ç, g=ğ, i=ı, o=ö, s=ş, u=ü` (`diacritics.tsv` keeps
            // the same one-to-one set, no base letter here has more than one real variant). German's 10
            // language-neutral assignments fit without conflict this time (unlike Polish's own `n`/`ń`
            // clash) - `b=*, d=°, f=ƒ, h=#, m=-, n=+, p=π, q=@, v=/, x=×`. Remaining letters: `t=₺` (the
            // Turkish lira symbol, a real dedicated Unicode currency character), `l=«`/`r=»` (quotation
            // marks), `a/e/j/k/w/y/z` filled with generically useful remaining typography (`&`, `…`, `—`,
            // `%`, `§`, `•`, `±`). `abbreviations.tsv`: a hand-curated ~24-entry Turkish sentence-boundary
            // list (`dr.`/`prof.`/`doç.`/`vb.`/`vs.`/...).
            //
            // `TurkishRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true, `timeSuggestionWord`
            // =null, `bundledConfusablesBlacklist`=empty - `confusables_scan.py` found 4,461 candidate pairs
            // (the largest count of any language scan so far), left deliberately uncurated for the same
            // reasoning every non-German round documents. None of `TurkishRules`'s nine hooks touch
            // capitalisation at all - deliberately, see below.
            //
            // New tests: `LanguageRulesTest` gained a `Turkish resolves to TurkishRules` case plus its own
            // mirroring test block. `language_profiles.tsv` (A-03 trigram data) NOT built for Turkish this
            // round either, same accepted, named gap as Polish's own entry above.
            //
            // **Deliberately NOT attempted this round, per explicit user instruction: Turkish's own dotted/
            // dotless İ/I capitalisation behaviour.** Unlike every other implemented language, Turkish maps
            // "I" (capital) -> "ı" (dotless) and "i" (lower) -> "İ" (dotted capital) when capitalising -
            // genuinely different from the ASCII i/I pair every other language here treats as the same
            // letter. This project's own capitalisation code was checked and confirmed to use Kotlin's
            // locale-invariant `.lowercase()`/`.uppercase()` everywhere (`toLowerCase()`/`toUpperCase()`,
            // the locale-*default*-dependent legacy calls, are not used anywhere in this codebase) - so no
            // other language's own capitalisation is put at risk by Turkish's presence, but genuinely
            // correct Turkish capitalisation ("istanbul" -> "İstanbul") is simply not implemented anywhere
            // yet. This is a real design question for `CapitalisationEngine` itself, explicitly deferred for
            // a dedicated discussion once this round's own pure data work was done - not decided, not
            // guessed at, and not silently left "probably fine".
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been
            // reviewed by anyone who actually speaks Turkish. Real, full-dump corpus scale (136.69M real
            // tokens) and a real lexicon with full noun/verb Wortfamilien coverage - but still "pretty good"
            // in the guide's own sense, and, unlike every other implemented language, genuinely incomplete
            // for prepositions specifically (a confirmed structural/linguistic finding, not an oversight -
            // see above). Not device-confirmed either. This closes the two-language (pl/tr) autonomous round.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 23791 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 1 cycles found; 1 resolved by dropping every link among their members (fails open to
            // pre-D-404-Tier-2 behaviour for that pair).
            //
            // `dictionaries/tr/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 2 -> 3, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 2 -> 3.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 3 -> 4, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 3 -> 4.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-611: version 76 removes 775 rare names that no source knows, and ten words no longer get a capital. Numbers: `AdaptKey-Dictionary.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 79,
            quality = 60,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.SWEDISH,
            // D-450: first of a large (18-language) autonomous round - see AdaptKey-Progress.md's own D-450
            // entry for the full structural context (which of the 18 have a native kaikki.org Wiktionary
            // edition and which do not, confirmed directly against `kaikki.org/dictionary/rawdata.html` before
            // starting, not assumed). Swedish was NOT yet in the `Language` enum - added (`"sv"`, endonym
            // `"Svenska"`) this round, alongside all 17 other new languages added in the same batch.
            //
            // **No native Swedish Wiktionary edition exists on kaikki.org.** This pack was built from the
            // English Wiktionary's own coverage of Swedish instead (`kaikki.org/dictionary/Swedish/kaikki.org-
            // dictionary-Swedish.jsonl.gz`, 32.3MB) - the same accepted fallback already used for Dutch/
            // Polish's own predecessors where applicable, now explicitly named in the Guide as the standing
            // approach for any language without a native edition (see the Guide's own newly-added fallback-
            // source requirement below). Languages with a real native edition on this project so far: German,
            // English, Greek, French, Spanish, Portuguese, Italian, Dutch, Polish, Turkish, and (within this
            // same 18-language round) Czech, Indonesian, Malay.
            //
            // The entire `svwiki-latest-pages-articles.xml.bz2` was processed via the same multiprocessing/
            // hapax-pruning extractor built for every prior round - 2,627,827 real pages, 268,255,177 real
            // tokens, 3,950,407 distinct words, 5,501,462 raw (>=3) bigram rows.
            //
            // **A real multi-word-form shape check, per the Guide's own D-447 hardening**: confirmed directly
            // that Swedish's own analytic comparative/superlative construction is marker-FIRST ("mer X"/
            // "mest X"), the same shape already found for Dutch's periphrastic verbs and Turkish's own "daha
            // X"/"en X" - so the same "reject any whitespace-containing form outright, no last_token recovery"
            // rule applies here too (unlike Polish's own marker-LAST "jestem / -(e)m" shape, which needed the
            // opposite fix). `EXCLUDE_FORM_TAGS` gained a new `"error-unrecognized-form"` entry, a genuine new
            // wiktextract diagnostic tag found in this data specifically.
            //
            // **Net result**: `dict.tsv` 521,823 rows (374,316 from the initial Wikipedia-frequency + kaikki-
            // POS merge, +147,507 from Wortfamilien completion - 111,218 noun + 20,546 verb-delta + 15,743
            // adjective-delta generated forms; calibration ratios noun=0.2857 (n=22,225 pairs), verb=0.6667
            // (n=15,249), adjective=0.9000 (n=8,223) - all three sane, checked against the Guide's own
            // mandatory calibration-ratio sanity check before being trusted). POS tagging: 328,566 words kept
            // unrecognised-by-kaikki (corpus count >=20, tagged `OTHER` only), 3,561,716 dropped below that
            // floor, 14,375 removed as common-English-word contamination. Wiktionary matching: 44,084 lemmas
            // tagged with real grammatical info, 3,446 unmatched; 46,461 existing forms linked to their lemma,
            // 147,507 forms generated. Proper-noun handling: 2,287 tagged, 22 unmatched, 190 skipped as real-
            // word collisions. Mandatory bare-noun safety check: 0 bare-NOUN rows. `bigram.tsv`: 1,689,546
            // rows (>=10 cutoff) from the 5,501,462-row raw floor. Quality gate: 0 case-insensitive
            // duplicates, 0 non-positive frequencies, 0 orphaned lemma links, 0 bare-NOUN rows - PASS.
            //
            // **What exactly is thinner here, and its concrete effect on this pack's own app behaviour** (per
            // explicit user instruction - not a generic disclaimer): of `dict.tsv`'s 521,823 rows, only 44,084
            // lemmas (plus 2,287 proper nouns) - about 8.4% of the pre-Wortfamilien 374,316 base entries -
            // carry a real kaikki-derived POS tag and `lemma`/form link at all. The remaining 328,566 rows
            // (tagged `OTHER` only) are real Swedish words by Wikipedia-corpus frequency, but this thin English-
            // Wiktionary-of-Swedish coverage simply does not document what part of speech they are. This has
            // two concrete, mechanism-level consequences, not just "less complete":
            // 1. **A-05's split-safety gate** only vetoes a wrong compound split when it can see a genuine
            //    `NOUN` tag on the candidate word. A real Swedish noun that landed in the untagged/`OTHER`-only
            //    328,566 bucket (because this fallback source never covered it) has no such tag, so this
            //    protection silently does not apply to it - a real Swedish compound built from such a noun
            //    could be wrongly offered as two separate shorter words where a native-edition language (e.g.
            //    Polish/Turkish) would have been protected.
            // 2. **D-404 Tier 2's family-match ratio override** only fires between forms connected by a real
            //    `lemma` link - exactly the 44,084+46,461+147,507 rows this round's Wiktionary matching
            //    produced. A correct-but-rarer Swedish word among the 328,566 untagged rows cannot benefit from
            //    this override at all: if a more frequent, merely-related word's inflected form competes with
            //    it in a suggestion, the untagged-but-correct word can be wrongly out-ranked, whereas a linked
            //    pair would have been protected by the ratio check. In practice: expect noticeably more manual
            //    curation need for Swedish (and every other fallback-sourced language this round) than for
            //    Polish or Turkish's own native-edition packs.
            //
            // `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` are Swedish's own: `a=ä, o=ö` (Swedish's two
            // umlauted vowels), `t=kr` (the krona currency abbreviation, a genuine two-character symbol, fits
            // `LetterHints.MAX_SYMBOL_LENGTH`=2), `g=«`/`r=»` (Swedish's own guillemet quotation convention).
            // `abbreviations.tsv`: a hand-curated 22-entry Swedish sentence-boundary list (`t.ex.`/`dvs.`/
            // `bl.a.`/`m.fl.`/...).
            //
            // `SwedishRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true, `timeSuggestionWord`
            // =null, `bundledConfusablesBlacklist`=empty - `confusables_scan.py` found 1,733 candidate pairs,
            // left deliberately uncurated for the same reasoning every non-German round documents (no native
            // Swedish fluency available to safely separate real short words from corpus noise).
            //
            // New tests: `LanguageRulesTest` gained a `Swedish resolves to SwedishRules` case plus its own
            // mirroring test block. `language_profiles.tsv` (A-03 trigram data) not built for Swedish either,
            // same accepted, named gap as every prior non-trigram round.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been reviewed
            // by anyone who actually speaks Swedish. Real, full-dump corpus scale (268.26M real tokens) - but
            // thinner Wortfamilien/POS coverage than every native-edition language built so far (see above,
            // concrete numbers and mechanism-level impact, not a vague caveat). Not device-confirmed either.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 5366 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 27 cycles found; 27 resolved by dropping every link among their members (fails open to
            // pre-D-404-Tier-2 behaviour for that pair).
            //
            // `dictionaries/sv/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-497-followup (§519, v1.2.78): a ä,å variant - dictionaries/sv/version.txt 2 -> 3, this Entry 2 -> 3.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 3 -> 4, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 3 -> 4.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 4 -> 5, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 4 -> 5.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 78,
            quality = 63,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.NORWEGIAN,
            // D-450 (continued): second language of the same 18-language round, right after Swedish - see the
            // Swedish Entry directly above for the shared structural context (the fallback-source decision,
            // and the mandatory "what's thinner + concrete app impact" documentation requirement this entry
            // follows the same way). Added `Language.NORWEGIAN` (`"nb"`, endonym `"Norsk bokmål"`) to the
            // enum - deliberately Bokmål only, per explicit user decision: kaikki.org splits Norwegian into
            // Bokmål and Nynorsk, and only Bokmål has real, usable Wiktionary/Wikipedia coverage for this
            // pipeline; Nynorsk was not built this round.
            //
            // **No native Norwegian Bokmål Wiktionary edition exists on kaikki.org.** Built from the English
            // Wiktionary's own coverage instead (`kaikki.org/dictionary/.../nb-extract.jsonl.gz`, 9.68MB - the
            // smallest fallback source of this round so far).
            //
            // The entire `nowiki-latest-pages-articles.xml.bz2` (831MB compressed) was processed via the same
            // multiprocessing/hapax-pruning extractor - 689,377 real pages, 150,939,253 real tokens,
            // 2,902,707 distinct words, 3,546,745 raw (>=3) bigram rows.
            //
            // **Multi-word-form shape, verified directly, not assumed to carry over from Swedish**: Norwegian
            // Bokmål shows the identical marker-first analytic comparative/superlative pattern ("mer X"/
            // "mest X") already confirmed for Swedish/Dutch/Turkish - the same "reject any whitespace-
            // containing form outright" rule applies unmodified.
            //
            // **Net result**: `dict.tsv` 250,821 rows (220,865 initial Wikipedia-frequency + kaikki-POS merge,
            // +29,956 from Wortfamilien completion - 22,568 noun + 5,593 verb-delta + 1,795 adjective-delta
            // generated forms; calibration ratios noun=0.3571 (n=16,394 pairs), verb=1.0000 (n=7,283),
            // adjective=0.7846 (n=3,271) - all three sane). POS tagging: 201,380 words kept unrecognised-by-
            // kaikki (tagged `OTHER` only), 2,666,944 dropped below the count->=20 floor, 14,898 removed as
            // common-English-word contamination. Wiktionary matching: 18,794 lemmas tagged with real
            // grammatical info (12,955 noun + 2,444 verb-delta + 3,395 adjective-delta), 775 unmatched;
            // 27,253 existing forms linked, 29,956 generated. Prepositions: 78 tagged, 1 unmatched.
            // Proper-noun handling: 1,138 tagged, 17 unmatched, 41 skipped as real-word collisions. Mandatory
            // bare-noun safety check: 0 bare-NOUN rows. `bigram.tsv`: 1,169,388 rows (>=10 cutoff) from the
            // 3,546,745-row raw floor. Quality gate: 0 case-insensitive duplicates, 0 non-positive
            // frequencies, 0 orphaned lemma links, 0 bare-NOUN rows - PASS.
            //
            // **What exactly is thinner here, and its concrete app-level effect** (the same mandatory
            // documentation Swedish's own entry above introduced, repeated here with Norwegian's own real
            // numbers, not reused verbatim): of `dict.tsv`'s 250,821 rows, only 18,794 lemmas plus 1,138
            // proper nouns - about 9.0% of the 220,865 pre-Wortfamilien base entries - carry a real kaikki-
            // derived POS tag and `lemma`/form link. The remaining 201,380 rows are real Norwegian words by
            // Wikipedia-corpus frequency alone, undocumented for part of speech by this thin fallback source.
            // The same two concrete mechanisms are weakened as a direct result: (1) **A-05's split-safety
            // gate** cannot veto a wrong compound split built from any of these 201,380 untagged words, since
            // it has no `NOUN` tag to check - a real Norwegian compound could be wrongly offered as two
            // separate words where a native-edition language would have been protected. (2) **D-404 Tier 2's
            // family-match ratio override** only fires on the 18,794+27,253+29,956 rows this round's
            // Wiktionary matching actually reached - a correct-but-rarer word among the 201,380 untagged rows
            // cannot benefit from it, so a more frequent, merely-related inflected sibling could wrongly out-
            // rank it in a suggestion. Expect the same, real curation need this fallback-sourced pack shares
            // with Swedish's own.
            //
            // `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` are Norwegian Bokmål's own: `a=å, o=ø` (the
            // same base-letter diacritic pattern as Swedish, `diacritics.tsv` additionally keeps `a -> å,æ`
            // for the real second variant), `t=kr` (the same krone currency abbreviation Swedish and Danish
            // share, a genuine two-character glyph), `g=«`/`r=»` (the same guillemet convention as Swedish).
            // `abbreviations.tsv`: a hand-curated 20-entry Norwegian sentence-boundary list.
            //
            // `NorwegianRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true, `timeSuggestionWord`
            // =null, `bundledConfusablesBlacklist`=empty - `confusables_scan.py` found 1,896 candidate pairs,
            // left deliberately uncurated for the same reasoning every non-German round documents.
            //
            // New tests: `LanguageRulesTest` gained a `Norwegian resolves to NorwegianRules` case plus its own
            // mirroring test block. `language_profiles.tsv` not built for Norwegian either, same accepted gap.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been reviewed
            // by anyone who actually speaks Norwegian. Real, full-dump corpus scale (150.94M real tokens) -
            // but thinner Wortfamilien/POS coverage than every native-edition language (see above, concrete
            // numbers and mechanism-level impact). Not device-confirmed either. Danish and Finnish continue
            // next in the same round.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 2688 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 46 cycles found; 46 resolved by dropping every link among their members (fails open to
            // pre-D-404-Tier-2 behaviour for that pair).
            //
            // `dictionaries/nb/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-497-followup (§519, v1.2.78): a å,æ variant - dictionaries/nb/version.txt 2 -> 3, this Entry 2 -> 3.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 3 -> 4, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 3 -> 4.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 4 -> 5, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 4 -> 5.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 78,
            quality = 63,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.DANISH,
            // D-450 (continued): third language of the same 18-language round, right after Norwegian Bokmål -
            // see the Swedish/Norwegian Entries directly above for the shared structural context. Added
            // `Language.DANISH` (`"da"`, endonym `"Dansk"`) to the enum.
            //
            // **No native Danish Wiktionary edition exists on kaikki.org.** Built from the English
            // Wiktionary's own coverage instead (`kaikki.org/dictionary/.../da-extract.jsonl.gz`, 11.0MB).
            //
            // The entire `dawiki-latest-pages-articles.xml.bz2` (455MB compressed) was processed via the same
            // multiprocessing/hapax-pruning extractor - 315,686 real pages, 80,803,420 real tokens,
            // 1,846,772 distinct words, 2,355,076 raw (>=3) bigram rows.
            //
            // **Multi-word-form shape, verified directly, not assumed to carry over from Swedish/Norwegian**:
            // Danish shows the same marker-first analytic comparative/superlative pattern ("mere X"/"mest X")
            // - the same reject-whitespace-outright rule applies unmodified. `EXCLUDE_FORM_TAGS` gained a new
            // `"error-unknown-tag"` entry, a genuine new wiktextract diagnostic tag found in Danish's own
            // adjective data specifically (not previously seen in sv/nb).
            //
            // **Net result**: `dict.tsv` 208,383 rows (138,330 initial Wikipedia-frequency + kaikki-POS
            // merge, +70,053 from Wortfamilien completion - 58,310 noun + 9,138 verb-delta + 2,605 adjective-
            // delta generated forms; calibration ratios noun=0.2604 (n=13,575 pairs), verb=0.9031 (n=7,282),
            // adjective=0.9791 (n=2,761) - all three sane). POS tagging: 118,631 words kept unrecognised-by-
            // kaikki (tagged `OTHER` only), 1,694,172 dropped below the count->=20 floor, 14,270 removed as
            // common-English-word contamination. Wiktionary matching: 18,715 lemmas tagged with real
            // grammatical info (12,816 noun + 2,547 verb-delta + 3,352 adjective-delta), 1,080 unmatched;
            // 24,402 existing forms linked, 70,053 generated. Prepositions: 60 tagged, 1 unmatched.
            // Proper-noun handling: 1,553 tagged, 15 unmatched, 103 skipped as real-word collisions.
            // Mandatory bare-noun safety check: 0 bare-NOUN rows. `bigram.tsv`: 702,019 rows (>=10 cutoff)
            // from the 2,355,076-row raw floor. Quality gate: 0 case-insensitive duplicates, 0 non-positive
            // frequencies, 0 orphaned lemma links, 0 bare-NOUN rows - PASS.
            //
            // **What exactly is thinner here, and its concrete app-level effect** (the same mandatory
            // documentation Swedish's own entry introduced, Danish's own real numbers): of `dict.tsv`'s
            // 208,383 rows, only 18,715 lemmas plus 1,553 proper nouns - about 14.7% of the 138,330 pre-
            // Wortfamilien base entries, the richest ratio of the three Nordic languages so far - carry a
            // real kaikki-derived POS tag and `lemma`/form link. The remaining 118,631 rows are real Danish
            // words by Wikipedia-corpus frequency alone, undocumented for part of speech. The same two
            // mechanisms are weakened: (1) A-05's split-safety gate cannot veto a wrong compound split built
            // from any of these 118,631 untagged words, since it has no `NOUN` tag to check - a real Danish
            // compound could be wrongly offered as two separate words. (2) D-404 Tier 2's family-match ratio
            // override cannot fire for a correct-but-rarer word among the 118,631 untagged rows, so a more
            // frequent, merely-related inflected sibling could wrongly out-rank it in a suggestion.
            //
            // `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` are Danish's own: `a=å, o=ø` (the same base-
            // letter diacritic pattern as Swedish/Norwegian), `t=kr` (the same krone abbreviation), `g=„`/
            // `r="` (Danish's own German-style low-quote convention, unlike Swedish/Norwegian's guillemets -
            // verified directly, not assumed to match its Nordic neighbours). `abbreviations.tsv`: a hand-
            // curated 20-entry Danish sentence-boundary list.
            //
            // `DanishRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true, `timeSuggestionWord`
            // =null, `bundledConfusablesBlacklist`=empty - `confusables_scan.py` found 2,544 candidate pairs,
            // left deliberately uncurated for the same reasoning every non-German round documents.
            //
            // New tests: `LanguageRulesTest` gained a `Danish resolves to DanishRules` case plus its own
            // mirroring test block. `language_profiles.tsv` not built for Danish either, same accepted gap.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been reviewed
            // by anyone who actually speaks Danish. Real, full-dump corpus scale (80.80M real tokens) - but
            // thinner Wortfamilien/POS coverage than every native-edition language (see above, concrete
            // numbers and mechanism-level impact). Not device-confirmed either. Finnish continues next, the
            // last of the four-language Nordic batch, before the remaining 14 languages of this round.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 4410 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 157 cycles found; 157 resolved by dropping every link among their members (fails open to
            // pre-D-404-Tier-2 behaviour for that pair).
            //
            // `dictionaries/da/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-497-followup (§519, v1.2.78): a å,æ variant - dictionaries/da/version.txt 2 -> 3, this Entry 2 -> 3.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 3 -> 4, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 3 -> 4.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 4 -> 5, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 4 -> 5.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 78,
            quality = 66,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.FINNISH,
            // D-450 (continued): fourth and final language of the Nordic batch within the same 18-language
            // round, right after Danish - see the Swedish/Norwegian/Danish Entries directly above for the
            // shared structural context. Added `Language.FINNISH` (`"fi"`, endonym `"Suomi"`) to the enum.
            //
            // **No native Finnish Wiktionary edition exists on kaikki.org.** Built from the English
            // Wiktionary's own coverage instead (`kaikki.org/dictionary/.../fi-extract.jsonl.gz`, 268.7MB -
            // by far the largest fallback source checked so far, and unusually rich for one: 125,244 of
            // 125,814 real noun lemmas have real forms, near-total coverage of the full Finnish case system).
            //
            // The entire `fiwiki-latest-pages-articles.xml.bz2` (983MB compressed, the largest dump of this
            // round) was processed via the same multiprocessing/hapax-pruning extractor - 624,121 real pages,
            // 129,787,537 real tokens, 2,794,769 distinct words, 3,518,226 raw (>=3) bigram rows. Finnish's
            // own postposition tag (`postp`) is clean and unambiguous (unlike Turkish's own structural gap,
            // D-449) - mapped directly to `PREPOSITION`, 256 tagged.
            //
            // **A genuine, large structural finding requiring a real decision, surfaced to the user rather
            // than guessed at**: an unfiltered first pass generated 13.46 MILLION noun/adjective family
            // forms - Finnish's own real morphology produces ~158 forms per noun lemma (the full case x
            // number paradigm PLUS six possessive-suffix combinations: person x number, e.g. "talo" ("house")
            // has 28 real case+number forms like "talossa"/"taloon" plus ~130 further real possessive-suffix
            // forms like "taloni"/"talollani", confirmed directly against the raw JSON, not assumed) - a
            // dict.tsv that would have been 570MB raw, 20-40x bigger than any other language pack in this
            // project (which range 5-32MB). Presented to the user via `AskUserQuestion` as a genuine
            // structural fork, not decided unilaterally: the user chose to cap generation to the core case x
            // number paradigm only, dropping the possessive-suffix forms. These are unambiguously identified
            // by the `"possessive"`/`"singular-possessive"`/`"plural-possessive"` tags - confirmed these never
            // co-occur with ordinary verb personal-conjugation forms (which use bare `"first-person"`/
            // `"second-person"`/`"third-person"` tags with no `"possessive"` tag alongside), so this exclusion
            // cannot accidentally strip real verb conjugation data, only the genuinely-possessive-suffixed
            // nominal/participial forms (including a handful of Finnish's own possessive-suffixed non-finite
            // verb forms - the 3rd infinitive/temporal converb paradigm - the same class of bloat, dropped for
            // the same reason). Re-run after the cap: 2.83M noun form rows (down from 18.46M), calibration
            // ratios re-checked and still sane.
            //
            // **Multi-word-form shape, verified directly**: a genuine noise pattern was found and confirmed -
            // a literal English-language metadata note, `"no gradation"` (a real grammatical fact about
            // Finnish consonant gradation, but expressed as English prose, not a Finnish word form), tagged
            // `["class"]` - caught for free by the same whitespace-rejection rule every other language in this
            // round already uses, no special-casing needed. `EXCLUDE_FORM_TAGS` gained this `"class"` entry.
            //
            // **Net result (after the paradigm cap)**: `dict.tsv` 2,537,125 rows (380,516 initial Wikipedia-
            // frequency + kaikki-POS merge, +2,156,609 from capped Wortfamilien completion - 1,703,533 noun +
            // 214,675 verb-delta + 238,401 adjective-delta generated forms; calibration ratios noun=0.3846
            // (n=93,590 pairs), verb=0.4438 (n=19,875), adjective=0.2105 (n=23,512) - all three sane). POS
            // tagging: 285,052 words kept unrecognised-by-kaikki (tagged `OTHER` only), 2,400,125 dropped
            // below the count->=20 floor, 14,128 removed as common-English-word contamination. Wiktionary
            // matching: 89,509 lemmas tagged with real grammatical info, 51,437 unmatched; 169,408 existing
            // forms linked, 2,156,609 generated. Proper-noun handling: 7,260 tagged, 196 unmatched, 1,316
            // skipped as real-word collisions. Mandatory bare-noun safety check: 0 bare-NOUN rows.
            // `bigram.tsv`: 1,049,602 rows (>=10 cutoff) from the 3,518,226-row raw floor. Quality gate: 0
            // case-insensitive duplicates, 0 non-positive frequencies, 0 orphaned lemma links, 0 bare-NOUN
            // rows - PASS. Even after the cap, this pack's own `dict.tsv` (94MB raw, 18MB zipped) remains
            // noticeably larger than every other language pack in this project - a genuine, honestly
            // documented consequence of Finnish's own real morphological richness, not an extraction defect.
            //
            // **What exactly is thinner here, and its concrete app-level effect** (the same mandatory
            // documentation Swedish's own entry introduced): of `dict.tsv`'s 2,537,125 rows, only 89,509
            // lemmas plus 7,260 proper nouns - about 25.5% of the 380,516 pre-Wortfamilien base entries, the
            // richest tagged-lemma ratio of any fallback-sourced language this round, reflecting this
            // source's own unusual richness - carry a real kaikki-derived POS tag and `lemma`/form link. The
            // remaining 285,052 rows are real Finnish words by Wikipedia-corpus frequency alone, undocumented
            // for part of speech. The same two mechanisms are weakened: (1) A-05's split-safety gate cannot
            // veto a wrong compound split built from any of these 285,052 untagged words, since it has no
            // `NOUN` tag to check - and Finnish is a genuinely compound-forming language, so this gap is
            // practically relevant. (2) D-404 Tier 2's family-match ratio override cannot fire for a correct-
            // but-rarer word among the 285,052 untagged rows, so a more frequent, merely-related inflected
            // sibling could wrongly out-rank it in a suggestion. A second, separate limitation from the
            // deliberate paradigm cap above: even for the 89,509 tagged lemmas, the family-match override
            // will not recognise a real possessive-suffixed form (e.g. typing "taloni") as belonging to
            // "talo"'s own family, since those forms were deliberately not generated - a real, bounded scope
            // limit, not a bug.
            //
            // `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` are Finnish's own: `a=ä, o=ö` (the two
            // umlauted vowels, matching Swedish), `s=€` (Finland is the only Eurozone country of this
            // Nordic batch, so this differs from Sweden/Norway/Denmark's own `t=kr` krona/krone assignment),
            // `g=«`/`r=»` (Finnish's own guillemet convention, matching Swedish/Norwegian). `abbreviations.tsv`:
            // a hand-curated 15-entry Finnish sentence-boundary list.
            //
            // `FinnishRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true, `timeSuggestionWord`
            // =null, `bundledConfusablesBlacklist`=empty - `confusables_scan.py` found 2,466 candidate pairs,
            // left deliberately uncurated for the same reasoning every non-German round documents.
            //
            // New tests: `LanguageRulesTest` gained a `Finnish resolves to FinnishRules` case plus its own
            // mirroring test block. `language_profiles.tsv` not built for Finnish either, same accepted gap.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been reviewed
            // by anyone who actually speaks Finnish. Real, full-dump corpus scale (129.79M real tokens) and
            // an unusually rich fallback source for its class - but still thinner POS/lemma coverage than a
            // native-edition language (see above, concrete numbers and mechanism-level impact), and a
            // deliberate, user-approved paradigm-size cap that leaves possessive-suffixed forms outside the
            // family-match protection even for tagged lemmas. Not device-confirmed either. **This closes the
            // four-language Nordic batch (Swedish/Norwegian/Danish/Finnish) of the larger 18-language round**
            // - Czech, Slovak, Hungarian, Romanian, Croatian, Bosnian, Serbian, Estonian, Latvian, Lithuanian,
            // Indonesian, Malay, Swahili, and Tagalog remain.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 86117 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 121 cycles found; 1 resolved via attestation (same tier as D-467), 120 resolved by
            // dropping every link among their members (fails open to pre-D-404-Tier-2 behaviour for that
            // pair).
            //
            // `dictionaries/fi/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-497-followup (§519, v1.2.78): a ä,å variant (the confirmed optional one) - dictionaries/fi/version.txt 2 -> 3, this Entry 2 -> 3.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 3 -> 4, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 3 -> 4.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 4 -> 5, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 4 -> 5.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 78,
            quality = 60,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.CZECH,
            // D-450 (continued): fifth language of the same 18-language round, first of the cs/sk/hu/ro
            // group - see the Swedish Entry earlier in this file for the shared structural context (the
            // fallback-source decision, and the mandatory "what's thinner + concrete app impact"
            // documentation requirement, applied only where relevant - see below). Added `Language.CZECH`
            // (`"cs"`, endonym `"Čeština"`) to the enum.
            //
            // **Czech DOES have a native Wiktionary edition on kaikki.org** (Wikislovník) - confirmed
            // directly against `kaikki.org/dictionary/rawdata.html` before starting, one of only three
            // languages in this 18-language round with real native coverage (alongside Indonesian and Malay,
            // still to come). `kaikki.org/dictionary/downloads/cs/cs-extract.jsonl.gz` (38.4MB, correctly
            // bigger than the wrong English-Wiktionary-coverage file's 19.7MB) was used, per the Guide's own
            // mandatory pre-flight size check.
            //
            // **A real, honestly documented source characteristic found by direct inspection, not a bug**:
            // this native edition's own proper-noun coverage is unusually thin - only 7 raw "name" entries in
            // the WHOLE file (3 survived to real tagged rows after the usual word-validity/collision checks).
            // Czech Wikislovník evidently does not catalogue proper nouns the way the English Wiktionary's
            // own broader fallback coverage does for other languages this project has built - a real,
            // confirmed gap specific to this one native source, not something a native-edition language
            // should otherwise be expected to have.
            //
            // The entire `cswiki-latest-pages-articles.xml.bz2` (1.30GB compressed) was processed via the
            // same multiprocessing/hapax-pruning extractor - 597,792 real pages, 229,425,091 real tokens,
            // 3,247,211 distinct words, 5,450,935 raw (>=3) bigram rows.
            //
            // **Multi-word-form shape, verified directly**: checked a real verb's own conjugation table
            // ("dělat"/"to do", 28 forms) - no space-containing forms found at all; Czech's own periphrastic
            // past tense ("dělal jsem") is apparently not documented as a single multi-word forms[] entry in
            // this edition, so the standard whitespace-rejection rule (kept regardless, as the universal
            // safety net every language in this project carries) had nothing to catch here specifically.
            //
            // **Net result**: `dict.tsv` 521,940 rows (353,591 initial Wikipedia-frequency + kaikki-POS
            // merge, +168,349 from full Wortfamilien completion - 93,109 noun + 34,943 verb-delta + 40,297
            // adjective-delta generated forms; calibration ratios noun=0.3019 (n=46,061 pairs), verb=0.5556
            // (n=13,467), adjective=0.4478 (n=27,947) - all three sane). POS tagging: 321,624 words kept
            // unrecognised-by-kaikki (tagged `OTHER` only), 2,879,028 dropped below the count->=20 floor,
            // 14,592 removed as common-English-word contamination. Wiktionary matching: 32,140 lemmas tagged
            // with real grammatical info, 4,667 unmatched; 89,122 existing forms linked, 168,349 generated.
            // Proper-noun handling: 3 tagged, 0 unmatched, 0 skipped (the thin native proper-noun coverage
            // noted above). Mandatory bare-noun safety check: 0 bare-NOUN rows. `bigram.tsv`: 1,974,855 rows
            // (>=10 cutoff) from the 5,450,935-row raw floor. Quality gate: 0 case-insensitive duplicates, 0
            // non-positive frequencies, 0 orphaned lemma links, 0 bare-NOUN rows - PASS.
            //
            // Being a native-edition language, Czech does NOT carry the "what exactly is thinner" mandatory
            // documentation Swedish/Norwegian/Danish/Finnish's own entries above require for fallback-sourced
            // languages - 32,140 lemmas + 3 proper nouns of 353,591 pre-Wortfamilien base entries (~9.1%)
            // carry a real POS/lemma link, broadly comparable to the Nordic fallback languages' own ratios
            // despite being native-sourced, since Czech Wikislovník's own coverage breadth (not richness per
            // documented word) is the limiting factor here rather than source-type thinness.
            //
            // `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` are Czech's own: 13 base letters carry a real
            // diacritic (`a=á, c=č, d=ď, e=é/ě, i=í, n=ň, o=ó, r=ř, s=š, t=ť, u=ú/ů, y=ý, z=ž`) - the most of
            // any language this project has built so far - filling all 26 letter slots without room left for
            // a dedicated currency symbol (Czech koruna "Kč" was considered and deliberately dropped in favour
            // of the diacritic coverage). `g=„`/`h=""` (Czech's own low-quote convention).
            // `abbreviations.tsv`: a hand-curated 23-entry Czech sentence-boundary list (`např.`/`tj.`/
            // `tzv.`/`atd.`/...).
            //
            // `CzechRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true, `timeSuggestionWord`
            // =null, `bundledConfusablesBlacklist`=empty - `confusables_scan.py` found 1,897 candidate pairs,
            // left deliberately uncurated for the same reasoning every non-German round documents.
            //
            // New tests: `LanguageRulesTest` gained a `Czech resolves to CzechRules` case plus its own
            // mirroring test block. `language_profiles.tsv` not built for Czech either, same accepted gap.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been reviewed
            // by anyone who actually speaks Czech. Real, full-dump corpus scale (229.43M real tokens) and a
            // genuinely native-sourced Wiktionary edition - but still "pretty good" in the guide's own sense,
            // not native-reviewed quality, and with a confirmed, honestly documented proper-noun coverage gap
            // specific to this source. Not device-confirmed either. Slovak, Hungarian, and Romanian continue
            // next in the same round.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 4145 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 173 cycles found; 1 resolved via attestation (same tier as D-467), 172 resolved by
            // dropping every link among their members (fails open to pre-D-404-Tier-2 behaviour for that
            // pair).
            //
            // `dictionaries/cs/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-497-followup (§519, v1.2.78): e é,ě / u ú,ů variants - dictionaries/cs/version.txt 2 -> 3, this Entry 2 -> 3.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 3 -> 4, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 3 -> 4.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 4 -> 5, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 4 -> 5.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 78,
            quality = 63,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.SLOVAK,
            // D-450 (continued): sixth language of the same 18-language round, right after Czech - see the
            // Swedish Entry earlier in this file for the shared structural context. Added `Language.SLOVAK`
            // (`"sk"`, endonym `"Slovenčina"`) to the enum.
            //
            // **No native Slovak Wiktionary edition exists on kaikki.org.** Built from the English
            // Wiktionary's own coverage instead (`kaikki.org/dictionary/Slovak/kaikki.org-dictionary-
            // Slovak.jsonl.gz`, 5.3MB - by far the SMALLEST fallback source checked so far this project,
            // smaller even than Norwegian Bokmål's own 9.68MB).
            //
            // **A genuinely different, structurally new data-shape finding, found by direct inspection before
            // writing any parsing logic - not assumed to match any prior language**: Slovak NOUN entries
            // encode their declension table as a FLAT, POSITIONAL stream of `forms[]` entries with NO `tags`
            // key on the actual word-form values at all - English case/number LABEL WORDS ("singular",
            // "plural", "nominative", "genitive", ...) appear as their OWN, also-untagged entries interleaved
            // among the real word forms, acting as row/column headers for a table wiktextract has flattened
            // without preserving row/column position reliably (confirmed directly: one real noun's own
            // "accusative" label was followed by ZERO forms, and its own "instrumental" label by only ONE
            // form instead of the expected two). Since this project's own dict.tsv format only ever needs the
            // SET of real form-strings per lemma - the specific case/number tag is discarded downstream by
            // `merge_wiktionary.py`'s own `read_grouped()` for every language already - the positional
            // unreliability does not actually matter: `usable_forms()` was rewritten to NOT require a `tags`
            // key at all, instead explicitly excluding a small, closed, English-only label vocabulary
            // (confirmed no real Slovak word collides with any of "nominative"/"genitive"/"singular"/etc.).
            // Verbs and adjectives were checked separately and do NOT share this shape - both carry full,
            // real tags on every form entry, the ordinary shape every other language uses. Re-derived against
            // a real example ("august"/"August" the month): the label-skip approach correctly recovered all
            // 9 real declined forms with no positional-alignment risk, since case/number identity was never
            // needed in the first place.
            //
            // A second, smaller real finding from the same investigation: a genuine abbreviation ("aug" for
            // "august") turned up tagged only `["alternative", "abbreviation"]` - "alternative" alone does
            // not exclude it elsewhere in this project's shared qualifier set, so `"abbreviation"` was added
            // explicitly to Slovak's own `EXCLUDE_QUALIFIERS` copy, a genuine, evidence-based per-language
            // addition, not a guess.
            //
            // The entire `skwiki-latest-pages-articles.xml.bz2` (355MB compressed) was processed via the same
            // multiprocessing/hapax-pruning extractor - 261,162 real pages, 57,454,537 real tokens, 1,486,293
            // distinct words, 2,050,500 raw (>=3) bigram rows. Slovak's own periphrastic verb forms ("cestoval
            // som" - "I travelled") were confirmed via direct inspection to follow the same marker-first
            // analytic pattern as every other language this round - the standard whitespace-rejection rule
            // applies unmodified.
            //
            // **Net result**: `dict.tsv` 184,403 rows (144,615 initial Wikipedia-frequency + kaikki-POS
            // merge, +39,788 from Wortfamilien completion - 22,544 noun + 6,896 verb-delta + 10,348 adjective-
            // delta generated forms; calibration ratios noun=0.3406 (n=11,838 pairs), verb=0.8061 (n=2,117),
            // adjective=0.4727 (n=5,136) - all three sane despite the small source). POS tagging: 135,406
            // words kept unrecognised-by-kaikki (tagged `OTHER` only), 1,327,896 dropped below the count->=20
            // floor, 13,782 removed as common-English-word contamination. Wiktionary matching: 6,314 lemmas
            // tagged with real grammatical info, 490 unmatched; 19,230 existing forms linked, 39,788
            // generated. Proper-noun handling: 3,044 tagged, 471 unmatched, 249 skipped as real-word
            // collisions. Mandatory bare-noun safety check: 0 bare-NOUN rows. `bigram.tsv`: 527,103 rows
            // (>=10 cutoff) from the 2,050,500-row raw floor. Quality gate: 0 case-insensitive duplicates, 0
            // non-positive frequencies, 0 orphaned lemma links, 0 bare-NOUN rows - PASS.
            //
            // **What exactly is thinner here, and its concrete app-level effect** (the same mandatory
            // documentation Swedish's own entry introduced): of `dict.tsv`'s 184,403 rows, only 6,314 lemmas
            // plus 3,044 proper nouns - about 6.5% of the 144,615 pre-Wortfamilien base entries, the LOWEST
            // ratio of any fallback-sourced language this round, directly reflecting this being by far the
            // smallest fallback source checked - carry a real kaikki-derived POS tag and `lemma`/form link.
            // The remaining 135,406 rows are real Slovak words by Wikipedia-corpus frequency alone,
            // undocumented for part of speech. The same two mechanisms are weakened, more acutely than for any
            // prior fallback-sourced language: (1) A-05's split-safety gate cannot veto a wrong compound split
            // built from any of these 135,406 untagged words. (2) D-404 Tier 2's family-match ratio override
            // cannot fire for a correct-but-rarer word among the 135,406 untagged rows. Expect Slovak to need
            // the most manual curation follow-up of any language in this round so far, as a direct, honestly
            // quantified consequence of its own source's small size.
            //
            // `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` are Slovak's own: 14 base letters carry a real
            // diacritic (`a=á/ä, c=č, d=ď, e=é, i=í, l=ĺ/ľ, n=ň, o=ó/ô, r=ŕ, s=š, t=ť, u=ú, y=ý, z=ž`), the
            // second-most of any language this project has built (after Czech's own 13, since Slovak's `a`
            // and `l`/`o` each carry two real variants). `g=„`/`h="` (the same low-quote convention as Czech).
            // `abbreviations.tsv`: a hand-curated 17-entry Slovak sentence-boundary list.
            //
            // `SlovakRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true, `timeSuggestionWord`
            // =null, `bundledConfusablesBlacklist`=empty - `confusables_scan.py` found 1,426 candidate pairs,
            // left deliberately uncurated for the same reasoning every non-German round documents.
            //
            // New tests: `LanguageRulesTest` gained a `Slovak resolves to SlovakRules` case plus its own
            // mirroring test block. `language_profiles.tsv` not built for Slovak either, same accepted gap.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been reviewed
            // by anyone who actually speaks Slovak. Real, full-dump corpus scale (57.45M real tokens) - but
            // the thinnest fallback-source coverage of any language this round, honestly quantified above
            // rather than left as a vague caveat, plus a genuinely novel positional-data-shape finding
            // resolved by design rather than guesswork. Not device-confirmed either. Hungarian and Romanian
            // continue next in the same round.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 8661 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 78 cycles found; 78 resolved by dropping every link among their members (fails open to
            // pre-D-404-Tier-2 behaviour for that pair).
            //
            // `dictionaries/sk/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-497-followup (§519, v1.2.78): a á,ä / o ó,ô / l ľ,ĺ variants (ĺ the confirmed optional one) - dictionaries/sk/version.txt 2 -> 3, this Entry 2 -> 3.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 3 -> 4, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 3 -> 4.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 4 -> 5, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 4 -> 5.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 78,
            quality = 60,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.HUNGARIAN,
            // D-450 (continued): seventh language of the same 18-language round, right after Slovak - see the
            // Swedish Entry earlier in this file for the shared structural context. Added `Language.HUNGARIAN`
            // (`"hu"`, endonym `"Magyar"`) to the enum.
            //
            // **No native Hungarian Wiktionary edition exists on kaikki.org.** Built from the English
            // Wiktionary's own coverage instead (`kaikki.org/dictionary/Hungarian/kaikki.org-dictionary-
            // Hungarian.jsonl.gz`, 53.4MB).
            //
            // **Two real, per-language findings, both confirmed by direct inspection before reusing any
            // prior language's own logic unmodified:**
            // 1. **The same possessive-suffix paradigm-size class already resolved for Finnish this round,
            //    applied consistently rather than re-litigated**: Hungarian, like Finnish, is agglutinative
            //    and its own noun declension table ALSO carries genuine possessive-suffix forms on top of its
            //    famously large (~18-case) case x number paradigm - confirmed directly against a real entry
            //    ("fa"/"tree": 12 real possessive-suffix forms like "fam"/"fád"/"fája", tagged `["possessive",
            //    "possessed-single"/"possessed-many", "first-person"/"second-person"/"third-person"]`, on top
            //    of ~36 real case x number forms). Per the user's own explicit decision for Finnish's
            //    identical structural situation, the same cap was applied here proactively rather than
            //    re-asking the same question - `EXCLUDE_FORM_TAGS` excludes `"possessive"`/
            //    `"possessed-single"`/`"possessed-many"` forms, keeping the core case x number paradigm only.
            //    Unlike Finnish, Hungarian's own possessive paradigm here was NOT crossed with the full case
            //    system (only ~12 possessive forms per noun, not ~130) - confirmed directly this kept the
            //    resulting `dict.tsv` at a normal scale (985,299 rows, 31MB - comparable to Polish's own
            //    884,720 rows, not remotely close to Finnish's pre-cap 13.46M-row explosion), so this did NOT
            //    require a second full `AskUserQuestion` pause - the same decision already made for the
            //    identical structural situation was simply applied, and the real resulting scale confirmed it
            //    was the right call before moving on, not assumed safe.
            // 2. **A genuine per-language tag-vocabulary collision, found by direct inspection before reusing
            //    the shared `EXCLUDE_QUALIFIERS` set unmodified**: Hungarian verb conjugation forms use
            //    `"formal"`/`"informal"` tags for a REAL GRAMMATICAL distinction (the T-V polite/informal
            //    second-person address form, e.g. formal "van" vs informal "vagy" for "you are") - NOT a
            //    stylistic-register/slang marker the way every other language's own `"informal"` tag has
            //    meant so far. Confirmed directly against a real verb ("van"): blindly reusing the shared
            //    `EXCLUDE_QUALIFIERS` (which includes `"informal"` for slang-register exclusion in every
            //    other language) would have silently dropped the entire informal-address conjugation paradigm
            //    for every Hungarian verb - a real, silent, systematic under-coverage bug specific to this
            //    language, caught before it could happen. Hungarian's own `EXCLUDE_QUALIFIERS` deliberately
            //    omits `"informal"` for this reason.
            //
            // The entire `huwiki-latest-pages-articles.xml.bz2` (1.25GB compressed) was processed via the
            // same multiprocessing/hapax-pruning extractor - 573,285 real pages, 193,365,986 real tokens,
            // 2,918,360 distinct words, 4,765,421 raw (>=3) bigram rows. Hungarian's own postposition tag
            // (`postp`) turned out clean and unambiguous, like Finnish's own - unlike Turkish's real
            // structural gap (D-449) - mapped directly to `PREPOSITION`, 112 tagged.
            //
            // **Multi-word-form shape, verified directly**: a genuine English-prose noise pattern was found
            // and confirmed - Hungarian's own "definite" conjugation (used when the object is a specific,
            // known entity) does not apply to intransitive verbs, and this fact is recorded as literal
            // English prose values ("intransitive verb", "definite forms are not used") in the same forms[]
            // table - caught for free by the standard whitespace-rejection rule, no special-casing needed.
            //
            // **Net result**: `dict.tsv` 985,299 rows (362,799 initial Wikipedia-frequency + kaikki-POS
            // merge, +622,500 from capped Wortfamilien completion - 468,994 noun + 1,970 verb-delta + 151,536
            // adjective-delta generated forms; calibration ratios noun=0.0612 (n=56,615 pairs), verb=0.0290
            // (n=258, a notably thin verb-calibration sample - honestly noted, not hidden), adjective=0.0263
            // (n=7,348) - all three low but sane, consistent with Hungarian's own rich case-suffixed forms
            // being naturally much rarer than their bare lemma, the same pattern Turkish's own D-449 entry
            // already documented for a similarly agglutinative language). POS tagging: 335,543 words kept
            // unrecognised-by-kaikki (tagged `OTHER` only), 2,540,708 dropped below the count->=20 floor,
            // 14,853 removed as common-English-word contamination. Wiktionary matching: 26,115 lemmas tagged
            // with real grammatical info, 4,551 unmatched; 96,547 existing forms linked, 622,500 generated.
            // Proper-noun handling: 2,435 tagged, 20 unmatched, 221 skipped as real-word collisions.
            // Mandatory bare-noun safety check: 0 bare-NOUN rows. `bigram.tsv`: 1,590,443 rows (>=10 cutoff)
            // from the 4,765,421-row raw floor. Quality gate: 0 case-insensitive duplicates, 0 non-positive
            // frequencies, 0 orphaned lemma links, 0 bare-NOUN rows - PASS.
            //
            // **What exactly is thinner here, and its concrete app-level effect**: of `dict.tsv`'s 985,299
            // rows, only 26,115 lemmas plus 2,435 proper nouns - about 7.4% of the 362,799 pre-Wortfamilien
            // base entries - carry a real kaikki-derived POS tag and `lemma`/form link. The remaining 335,543
            // rows are real Hungarian words by Wikipedia-corpus frequency alone, undocumented for part of
            // speech. The same two mechanisms are weakened: (1) A-05's split-safety gate cannot veto a wrong
            // compound split built from any of these 335,543 untagged words. (2) D-404 Tier 2's family-match
            // ratio override cannot fire for a correct-but-rarer word among the 335,543 untagged rows. A
            // third, separate limitation shared with Finnish's own §427 entry: even for the 26,115 tagged
            // lemmas, the family-match override will not recognise a real possessive-suffixed Hungarian form
            // (e.g. "fám" - "my tree") as belonging to its lemma's family, since those forms were deliberately
            // not generated - a bounded, consistent-with-Finnish scope limit, not a bug.
            //
            // `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` are Hungarian's own: only 5 base letters carry
            // a real diacritic, but two of them (`o`, `u`) each host THREE real, distinct variants - `a=á,
            // e=é, i=í, o=ó/ö/ő, u=ú/ü/ű` (`ő`/`ű`, the double-acute letters, are genuinely unique to
            // Hungarian among Latin-alphabet languages, not alternate spellings). This left 21 free letters,
            // enough for a real currency assignment - `t=Ft` (forint, a genuine two-character abbreviation) -
            // plus `g=„`/`h="` (the same low-quote convention as Czech/Slovak). `abbreviations.tsv`: a
            // hand-curated 16-entry Hungarian sentence-boundary list.
            //
            // `HungarianRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true, `timeSuggestionWord`
            // =null, `bundledConfusablesBlacklist`=empty - `confusables_scan.py` found only 484 candidate
            // pairs, the lowest count of any language scan so far (plausibly Hungarian's own long,
            // agglutinative words are simply less prone to single-keystroke confusable collisions), left
            // deliberately uncurated for the same reasoning every non-German round documents.
            //
            // New tests: `LanguageRulesTest` gained a `Hungarian resolves to HungarianRules` case plus its
            // own mirroring test block. `language_profiles.tsv` not built for Hungarian either, same accepted
            // gap.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been reviewed
            // by anyone who actually speaks Hungarian. Real, full-dump corpus scale (193.37M real tokens) -
            // but thinner Wortfamilien/POS coverage than a native-edition language, plus the same possessive-
            // suffix scope limit Finnish's own entry documents. Not device-confirmed either. Romanian
            // continues next, the last of the cs/sk/hu/ro group.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 4112 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). No cycles in this pack.
            //
            // `dictionaries/hu/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-497-followup (§519, v1.2.78): o ó,ö,ő / u ú,ü,ű variants (the one genuine 3-variant case) - dictionaries/hu/version.txt 2 -> 3, this Entry 2 -> 3.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 3 -> 4, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 3 -> 4.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 4 -> 5, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 4 -> 5.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 77,
            quality = 63,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.ROMANIAN,
            // D-450 (continued): eighth language of the same 18-language round, closing out the cs/sk/hu/ro
            // group right after Hungarian - see the Swedish Entry earlier in this file for the shared
            // structural context. Added `Language.ROMANIAN` (`"ro"`, endonym `"Română"`) to the enum.
            //
            // **No native Romanian Wiktionary edition exists on kaikki.org.** Built from the English
            // Wiktionary's own coverage instead (`kaikki.org/dictionary/Romanian/kaikki.org-dictionary-
            // Romanian.jsonl.gz`, 28.5MB).
            //
            // **A real script-standard check, per direct inspection before assuming**: modern comma-below
            // Ș/Ț (U+0218/U+0219, U+021A/U+021B) is confirmed as this source's own standard (25,970 real
            // words use it; only a single stray legacy cedilla-Ţ character-page entry uses the older Ş/Ţ
            // cedilla forms, negligible, not worth special-casing) - Romanian's own script had a real,
            // historically contested standard (cedilla vs. comma-below) that needed checking directly rather
            // than guessed.
            //
            // The entire `rowiki-latest-pages-articles.xml.bz2` (776MB compressed) was processed via the same
            // multiprocessing/hapax-pruning extractor - 547,539 real pages, 145,503,966 real tokens,
            // 1,804,278 distinct words, 3,461,652 raw (>=3) bigram rows.
            //
            // **Multi-word-form shape, verified directly**: Romanian's own infinitive is written with a
            // separate leading marker word ("a abate" - "to abate"), and its subjunctive/negative-imperative
            // moods use their own leading marker words too ("să abat" - subjunctive marker "să"; "nu abate" -
            // negative-imperative marker "nu") - the same marker-first analytic pattern already confirmed for
            // every Nordic language and Turkish this project has built. The same reject-whitespace-outright
            // rule applies unmodified (the infinitive marker form "a abate" is lost this way, but the bare
            // lemma "abate" itself is always the dictionary headword already, so no real coverage is lost).
            //
            // **Net result**: `dict.tsv` 437,905 rows (210,494 initial Wikipedia-frequency + kaikki-POS merge,
            // +227,411 from full Wortfamilien completion - 132,280 noun + 76,608 verb-delta + 18,523
            // adjective-delta generated forms; calibration ratios noun=0.4667 (n=33,172 pairs), verb=1.0000
            // (n=10,803), adjective=0.7143 (n=12,641) - all three sane). POS tagging: 150,909 words kept
            // unrecognised-by-kaikki (tagged `OTHER` only), 1,579,761 dropped below the count->=20 floor,
            // 14,023 removed as common-English-word contamination. Wiktionary matching: 46,888 lemmas tagged
            // with real grammatical info, 18,295 unmatched; 59,407 existing forms linked, 227,411 generated.
            // Proper-noun handling: 14,200 tagged (the richest proper-noun coverage of any fallback-sourced
            // language this round), 3,221 unmatched, 1,736 skipped as real-word collisions. Mandatory
            // bare-noun safety check: 0 bare-NOUN rows. `bigram.tsv`: 1,128,439 rows (>=10 cutoff) from the
            // 3,461,652-row raw floor. Quality gate: 0 case-insensitive duplicates, 0 non-positive
            // frequencies, 0 orphaned lemma links, 0 bare-NOUN rows - PASS.
            //
            // **What exactly is thinner here, and its concrete app-level effect** (the same mandatory
            // documentation Swedish's own entry introduced): of `dict.tsv`'s 437,905 rows, only 46,888 lemmas
            // plus 14,200 proper nouns - about 29.1% of the 210,494 pre-Wortfamilien base entries, the
            // richest ratio of any fallback-sourced language this entire round, ahead even of Finnish's own
            // unusually rich source - carry a real kaikki-derived POS tag and `lemma`/form link. The remaining
            // 150,909 rows are real Romanian words by Wikipedia-corpus frequency alone, undocumented for part
            // of speech. The same two mechanisms are weakened, though less acutely than for most other
            // fallback-sourced languages this round given the comparatively strong ratio: (1) A-05's split-
            // safety gate cannot veto a wrong compound split built from any of these 150,909 untagged words.
            // (2) D-404 Tier 2's family-match ratio override cannot fire for a correct-but-rarer word among
            // the 150,909 untagged rows.
            //
            // `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` are Romanian's own: only 4 base letters carry a
            // real diacritic, but `a` hosts two real, distinct variants - `a=ă/â, i=î, s=ș, t=ț` (using the
            // confirmed modern comma-below standard). 22 free letters left generous room for typography;
            // `g=„`/`h="` (the same low-quote convention as Czech/Slovak/Hungarian). `abbreviations.tsv`: a
            // hand-curated 14-entry Romanian sentence-boundary list.
            //
            // `RomanianRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true, `timeSuggestionWord`
            // =null, `bundledConfusablesBlacklist`=empty - `confusables_scan.py` found 1,834 candidate pairs,
            // left deliberately uncurated for the same reasoning every non-German round documents.
            //
            // New tests: `LanguageRulesTest` gained a `Romanian resolves to RomanianRules` case plus its own
            // mirroring test block. `language_profiles.tsv` not built for Romanian either, same accepted gap.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been reviewed
            // by anyone who actually speaks Romanian. Real, full-dump corpus scale (145.50M real tokens) and
            // the richest fallback-source coverage ratio of any language this round - but still thinner than
            // any native-edition language's own full coverage. Not device-confirmed either. **This closes the
            // cs/sk/hu/ro group of the larger 18-language round** - Croatian, Bosnian, Serbian, Estonian,
            // Latvian, Lithuanian, Indonesian, Malay, Swahili, and Tagalog remain.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 16936 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 425 cycles found; 425 resolved by dropping every link among their members (fails open to
            // pre-D-404-Tier-2 behaviour for that pair).
            //
            // `dictionaries/ro/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-497-followup (§519, v1.2.78): a ă,â variant - dictionaries/ro/version.txt 2 -> 3, this Entry 2 -> 3.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 3 -> 4, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 3 -> 4.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 4 -> 5, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 4 -> 5.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 77,
            quality = 66,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.CROATIAN,
            // D-450 (continued): ninth language of the same 18-language round, starting the Croatian/Bosnian/
            // Serbian trio - see the Swedish Entry earlier in this file for the shared structural context.
            // Added `Language.CROATIAN` (`"hr"`, endonym `"Hrvatski"`) to the enum.
            //
            // **A real, structural, pre-round finding, confirmed directly rather than assumed**: kaikki.org
            // treats Croatian, Bosnian, and Serbian as ONE shared Wiktionary language edition ("Serbo-
            // Croatian", `lang_code == "sh"`, confirmed against all 70,075 real entries) - there is no
            // separate native or per-country fallback edition to choose between. Per the user's own explicit
            // decision (the pre-round `AskUserQuestion`), this ONE shared source
            // (`kaikki.org/dictionary/Serbo-Croatian/kaikki.org-dictionary-SerboCroatian.jsonl`, 276.5MB
            // uncompressed - marked DEPRECATED by kaikki.org itself, downloaded and archived before it can be
            // removed) feeds all three of this project's own separate language packs, each still built from
            // its OWN Wikipedia corpus (hrwiki here; bswiki/srwiki for the other two).
            //
            // **Two real data-shape findings in this shared source, found by direct inspection before writing
            // any extraction logic:**
            // 1. This source's own inflection-table forms are written in traditional PITCH-ACCENT dictionary
            //    notation (e.g. "kȕća" for "kuća"/"house", using precomposed Unicode pitch-accent letters
            //    outside the ordinary Latin alphabet) - not the plain orthography anyone actually types.
            //    These accent marks would have been silently rejected by the ordinary `VALID_FORM_RE` check
            //    with no special-casing, quietly losing every inflected form this source documents. Confirmed
            //    directly that each such form instead carries a `links` field whose second element is the
            //    real, plain-orthography spelling (`[["kȕća", "kuća#Serbo-Croatian"]]`) - `usable_forms()`
            //    prefers this recovered spelling over the raw pitch-accented one, recovering real coverage
            //    rather than merely working around the accent marks by discarding them.
            // 2. This source's own `"error-unrecognized-form"` tag (excluded as noise everywhere else in
            //    this project, e.g. Finnish's own D-450 entry) turns up here on entries that ARE real, valid
            //    words (confirmed: "pisati"/"to write" has two real participle forms tagged this way purely
            //    because wiktextract's own parser could not recognise this source's own conjugation-table
            //    template - the `links` field still resolves them correctly) - deliberately NOT excluded for
            //    this shared source, a genuine, source-specific exception.
            //
            // **A real, honestly documented source-richness limitation**: this source's own verb conjugation
            // tables turned out unusually sparse compared to every other language this project has built -
            // confirmed directly against two common verbs ("raditi"/"to work", "pisati"/"to write"): only the
            // infinitive, two participle forms, and one deverbative noun are documented per verb, with NO
            // personal present/past-tense conjugation paradigm at all.
            //
            // The entire `hrwiki-latest-pages-articles.xml.bz2` (348MB compressed) was processed via the same
            // multiprocessing/hapax-pruning extractor - 221,828 real pages, 65,675,004 real tokens, 1,375,544
            // distinct words, 2,310,181 raw (>=3) bigram rows.
            //
            // **Net result**: `dict.tsv` 248,453 rows (149,011 initial Wikipedia-frequency + kaikki-POS
            // merge, +99,442 from Wortfamilien completion - 32,865 noun + 3,445 verb-delta + 63,132 adjective-
            // delta generated forms; calibration ratios noun=0.3732 (n=18,737 pairs), verb=1.6286 (n=1,569,
            // a small sample given the source's own sparse verb tables above - still within the sane range,
            // not the multi-hundred-x symptom of a real bug), adjective=0.6667 (n=15,919)). POS tagging:
            // 129,278 words kept unrecognised-by-kaikki (tagged `OTHER` only), 1,218,746 dropped below the
            // count->=20 floor, 7,787 removed as common-English-word contamination. Wiktionary matching:
            // 17,856 lemmas tagged with real grammatical info, 3,933 unmatched; 36,707 existing forms linked,
            // 99,442 generated. Proper-noun handling: 2,013 tagged, 179 unmatched, 169 skipped as real-word
            // collisions. Mandatory bare-noun safety check: 0 bare-NOUN rows. `bigram.tsv`: 636,290 rows
            // (>=10 cutoff) from the 2,310,181-row raw floor. Quality gate: 0 case-insensitive duplicates, 0
            // non-positive frequencies, 0 orphaned lemma links, 0 bare-NOUN rows - PASS.
            //
            // **What exactly is thinner here, and its concrete app-level effect** (the same mandatory
            // documentation Swedish's own entry introduced): of `dict.tsv`'s 248,453 rows, only 17,856 lemmas
            // plus 2,013 proper nouns - about 12.0% of the 149,011 pre-Wortfamilien base entries - carry a
            // real kaikki-derived POS tag and `lemma`/form link. The remaining 129,278 rows are real Croatian
            // words by Wikipedia-corpus frequency alone, undocumented for part of speech. The same two
            // mechanisms are weakened: (1) A-05's split-safety gate cannot veto a wrong compound split built
            // from any of these 129,278 untagged words. (2) D-404 Tier 2's family-match ratio override cannot
            // fire for a correct-but-rarer word among the 129,278 untagged rows. A separate, real gap shared
            // with every fallback-sourced language this round's own verb coverage, but more acute here given
            // the source's own sparse verb tables: Croatian's own rich verb-aspect/conjugation system is only
            // thinly represented in the family-match data even for tagged verb lemmas.
            //
            // `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` are Croatian's own: 4 base letters carry a real
            // diacritic, `c` hosting two real, distinct variants - `c=č/ć, d=đ, s=š, z=ž`. 22 free letters
            // left generous room: `t=€` (Croatia adopted the Euro in 2023, a real, current fact - not the
            // historical kuna), `g=„`/`h="` (Croatian's own low-quote convention). `abbreviations.tsv`: a
            // hand-curated 12-entry Croatian sentence-boundary list.
            //
            // `CroatianRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true, `timeSuggestionWord`
            // =null, `bundledConfusablesBlacklist`=empty - `confusables_scan.py` found 4,171 candidate pairs,
            // left deliberately uncurated for the same reasoning every non-German round documents.
            //
            // New tests: `LanguageRulesTest` gained a `Croatian resolves to CroatianRules` case plus its own
            // mirroring test block. `language_profiles.tsv` not built for Croatian either, same accepted gap.
            //
            // **A genuine structural fork, surfaced to the user rather than guessed at or silently worked
            // around**: Serbian - the third language of this originally-planned trio - was found to need a
            // real, from-scratch Cyrillic keyboard layout (this app's own `LayoutRegistry`/`GreekLayout.kt`
            // shows the only prior non-Latin script, Greek, required a genuine ~140-line feature addition,
            // not a data-pipeline change) - confirmed directly that Serbian's own real-world usage is
            // overwhelmingly Cyrillic (839,282 vs. 151,666 Latin characters sampled from the real srwiki
            // dump, ~5.5:1). Presented to the user via `AskUserQuestion` with four concrete options; **the
            // user chose to skip Serbian this round entirely**, deferring it to its own dedicated discussion
            // once the Cyrillic-keyboard question can be addressed on its own terms. The already-downloaded
            // Serbian Wikipedia dump and the shared Wiktionary source's own Cyrillic-tagged extraction remain
            // archived locally for whenever that discussion happens, not discarded.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been reviewed
            // by anyone who actually speaks Croatian. Real, full-dump corpus scale (65.68M real tokens) - but
            // thinner Wortfamilien/POS coverage than a native-edition language, and a source-wide sparse-verb-
            // table limitation shared with Bosnian's own upcoming entry. Not device-confirmed either. Bosnian
            // continues next, reusing the identical shared Wiktionary extraction with its own separate
            // Wikipedia corpus.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 2826 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 93 cycles found; 93 resolved by dropping every link among their members (fails open to
            // pre-D-404-Tier-2 behaviour for that pair).
            //
            // `dictionaries/hr/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-497-followup (§519, v1.2.78): c č,ć variant - dictionaries/hr/version.txt 2 -> 3, this Entry 2 -> 3.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 3 -> 4, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 3 -> 4.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 4 -> 5, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 4 -> 5.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-705: rebuilt, since nearly all words with "c" were missing, see `AdaptKey-Dictionary.md`.
            // D-706: frequencies adjusted to the QWERTZ neighbours, see `AdaptKey-Dictionary.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 79,
            quality = 63,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.BOSNIAN,
            // D-450 (continued): tenth language of the same 18-language round, reusing the identical shared
            // "Serbo-Croatian" Wiktionary extraction Croatian's own entry (directly above) documents in full
            // - see that entry for the shared structural context (the pitch-accent recovery, the
            // "error-unrecognized-form" exception, the sparse-verb-table source limitation, and the deferred
            // Serbian decision). Added `Language.BOSNIAN` (`"bs"`, endonym `"Bosanski"`) to the enum. Bosnian
            // uses the identical Latin-script wiktionary_*.tsv files as Croatian (copied, not regenerated).
            //
            // The entire `bswiki-latest-pages-articles.xml.bz2` (178MB compressed, the smallest Wikipedia
            // corpus of the trio) was processed via the same multiprocessing/hapax-pruning extractor -
            // 98,698 real pages, 31,462,803 real tokens, 996,635 distinct words, 1,205,156 raw (>=3) bigram
            // rows.
            //
            // **Calibration ratio spot-check, verified directly rather than assumed sane just because it's
            // below an arbitrary threshold**: the verb ratio (3.1847) sits right at the edge of the Guide's
            // own sanity-check warning zone. Investigated directly before trusting it: the highest-ratio
            // pairs are all genuine, correctly-spelled Bosnian words where a common deverbative noun or
            // grammaticalised participle vastly outstrips its own rare source-verb lemma in real corpus
            // frequency - e.g. "zahvaljivati" ("to thank", freq 2) -> "zahvaljujući" ("thanks to/owing to", a
            // grammaticalised preposition-like word in its own right, freq 1,646); "-anje"/"-enje" deverbative
            // abstract nouns ("zaustavljanje"/"stanovanje"/"zračenje") that are genuinely far more common in
            // running text than their own rare verb infinitive. Real language, not an extraction bug - this
            // shared source's own broad "verb family" concept includes participles-as-adjectives and
            // deverbative nouns, which naturally diverge frequency-wise from their source verb.
            //
            // **Net result**: `dict.tsv` 185,506 rows (88,637 initial Wikipedia-frequency + kaikki-POS merge,
            // +96,869 from Wortfamilien completion - 35,215 noun + 3,085 verb-delta + 58,569 adjective-delta
            // generated forms; calibration ratios noun=0.4609 (n=13,069 pairs), verb=3.1847 (n=1,058, verified
            // sane above), adjective=0.8000 (n=10,334)). POS tagging: 70,913 words kept unrecognised-by-
            // kaikki (tagged `OTHER` only), 900,556 dropped below the count->=20 floor, 7,442 removed as
            // common-English-word contamination. Wiktionary matching: 15,953 lemmas tagged with real
            // grammatical info, 5,836 unmatched; 25,048 existing forms linked, 96,869 generated. Proper-noun
            // handling: 1,931 tagged, 261 unmatched, 169 skipped as real-word collisions. Mandatory bare-noun
            // safety check: 0 bare-NOUN rows. `bigram.tsv`: 279,223 rows (>=10 cutoff) from the 1,205,156-row
            // raw floor. Quality gate: 0 case-insensitive duplicates, 0 non-positive frequencies, 0 orphaned
            // lemma links, 0 bare-NOUN rows - PASS.
            //
            // **What exactly is thinner here, and its concrete app-level effect**: of `dict.tsv`'s 185,506
            // rows, only 15,953 lemmas plus 1,931 proper nouns - about 18.0% of the 88,637 pre-Wortfamilien
            // base entries, a richer ratio than Croatian's own despite sharing the identical Wiktionary
            // source (a direct consequence of Bosnian's own smaller Wikipedia corpus producing fewer, more
            // core-vocabulary-weighted base entries overall) - carry a real kaikki-derived POS tag and
            // `lemma`/form link. The remaining 70,913 rows are real Bosnian words by Wikipedia-corpus
            // frequency alone, undocumented for part of speech. The same two mechanisms are weakened: (1)
            // A-05's split-safety gate. (2) D-404 Tier 2's family-match ratio override. The same sparse-verb-
            // table source limitation Croatian's own entry documents applies identically here.
            //
            // `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` are Bosnian's own: identical diacritic set to
            // Croatian (`c=č/ć, d=đ, s=š, z=ž`) - but `t=KM` (Bosnia's own convertible-mark currency
            // abbreviation, genuinely different from Croatia's own `t=€` since Bosnia has not adopted the
            // Euro). `g=„`/`h="` (same low-quote convention as Croatian). `abbreviations.tsv`: the same
            // 12-entry list as Croatian (the two languages' own sentence-boundary abbreviations are
            // effectively identical).
            //
            // `BosnianRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true, `timeSuggestionWord`
            // =null, `bundledConfusablesBlacklist`=empty - `confusables_scan.py` found 3,741 candidate pairs,
            // left deliberately uncurated for the same reasoning every non-German round documents.
            //
            // New tests: `LanguageRulesTest` gained a `Bosnian resolves to BosnianRules` case plus its own
            // mirroring test block. `language_profiles.tsv` not built for Bosnian either, same accepted gap.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been reviewed
            // by anyone who actually speaks Bosnian. Real, full-dump corpus scale (31.46M real tokens, the
            // smallest Wikipedia corpus of the trio) - but thinner Wortfamilien/POS coverage than a native-
            // edition language, plus the same source-wide sparse-verb-table limitation Croatian's own entry
            // documents. Not device-confirmed either. **This closes the Croatian/Bosnian pair of the trio** -
            // Serbian remains explicitly deferred (see Croatian's own entry above). Estonian, Latvian,
            // Lithuanian, Indonesian, Malay, Swahili, and Tagalog remain in this 18-language round.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 2695 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 88 cycles found; 88 resolved by dropping every link among their members (fails open to
            // pre-D-404-Tier-2 behaviour for that pair).
            //
            // `dictionaries/bs/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-497-followup (§519, v1.2.78): c č,ć variant - dictionaries/bs/version.txt 2 -> 3, this Entry 2 -> 3.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 3 -> 4, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 3 -> 4.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 4 -> 5, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 4 -> 5.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-705: rebuilt, since nearly all words with "c" were missing, see `AdaptKey-Dictionary.md`.
            // D-706: frequencies adjusted to the QWERTZ neighbours, see `AdaptKey-Dictionary.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 79,
            quality = 63,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.ESTONIAN,
            // D-450 (continued): eleventh language of the same 18-language round, starting the Estonian/
            // Latvian/Lithuanian (Baltic) trio - see the Swedish Entry earlier in this file for the shared
            // structural context. Added `Language.ESTONIAN` (`"et"`, endonym `"Eesti"`) to the enum. No
            // native Estonian Wiktionary edition exists - built from the English Wiktionary's own coverage
            // instead (`kaikki.org/dictionary/Estonian/kaikki.org-dictionary-Estonian.jsonl.gz`, 5.2MB).
            //
            // **Checked directly before assuming, per the Guide's own hardening**: unlike its close Finnic
            // relative Finnish (D-450's own paradigm-size structural finding), Estonian's noun paradigm
            // carries NO possessive-suffix forms at all - Estonian uses separate possessive pronouns instead
            // of possessive suffixes, a genuine typological difference confirmed directly against a real
            // noun's own full tag vocabulary, so no paradigm-size cap was needed here. Estonian's own
            // postposition tag (`postp`) is real and clean, mapped to `PREPOSITION` like Finnish's own.
            //
            // The entire `etwiki-latest-pages-articles.xml.bz2` (307MB compressed) was processed via the same
            // multiprocessing/hapax-pruning extractor - 261,738 real pages, 55,645,450 real tokens, 2,360,375
            // distinct words, 1,993,523 raw (>=3) bigram rows.
            //
            // **Net result**: `dict.tsv` 301,216 rows (165,557 initial Wikipedia-frequency + kaikki-POS
            // merge, +135,659 from Wortfamilien completion - 101,965 noun + 18,762 verb-delta + 14,932
            // adjective-delta generated forms; calibration ratios noun=0.1519 (n=18,376 pairs), verb=1.6062
            // (n=5,120), adjective=0.1361 (n=3,607) - all sane). POS tagging: 158,805 words kept unrecognised-
            // by-kaikki (tagged `OTHER` only), 2,180,183 dropped below the count->=20 floor, 14,635 removed as
            // common-English-word contamination. Wiktionary matching: 5,362 lemmas tagged with real
            // grammatical info, 187 unmatched; 28,449 existing forms linked, 135,659 generated. Proper-noun
            // handling: 1,394 tagged, 7 unmatched, 162 skipped as real-word collisions. Mandatory bare-noun
            // safety check: 0 bare-NOUN rows. `bigram.tsv`: 488,694 rows (>=10 cutoff) from the 1,993,523-row
            // raw floor. Quality gate: 0 case-insensitive duplicates, 0 non-positive frequencies, 0 orphaned
            // lemma links, 0 bare-NOUN rows - PASS.
            //
            // **What exactly is thinner here, and its concrete app-level effect**: of `dict.tsv`'s 301,216
            // rows, only 5,362 lemmas plus 1,394 proper nouns - about 4.1% of the 165,557 pre-Wortfamilien
            // base entries, one of the lowest ratios of any fallback-sourced language this round - carry a
            // real kaikki-derived POS tag and `lemma`/form link. The remaining 158,805 rows are real Estonian
            // words by Wikipedia-corpus frequency alone, undocumented for part of speech. The same two
            // mechanisms are weakened: (1) A-05's split-safety gate cannot veto a wrong compound split built
            // from any of these 158,805 untagged words - practically relevant since Estonian, like Finnish, is
            // a genuinely compound-forming language. (2) D-404 Tier 2's family-match ratio override cannot
            // fire for a correct-but-rarer word among the 158,805 untagged rows.
            //
            // `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` are Estonian's own: `a=ä, o=õ/ö, u=ü` (o hosts
            // two real variants; õ is genuinely unique to Estonian among its close relatives). `t=€` (Estonia
            // uses the Euro). `g=„`/`h="` (Estonian's own low-quote convention). `abbreviations.tsv`: a
            // hand-curated 12-entry list.
            //
            // `EstonianRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true, `timeSuggestionWord`
            // =null, `bundledConfusablesBlacklist`=empty - `confusables_scan.py` found 4,841 candidate pairs,
            // left deliberately uncurated for the same reasoning every non-German round documents.
            //
            // New tests: `LanguageRulesTest` gained an `Estonian resolves to EstonianRules` case plus its own
            // mirroring test block.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been reviewed
            // by anyone who actually speaks Estonian. Real, full-dump corpus scale (55.65M real tokens) - but
            // thinner Wortfamilien/POS coverage than a native-edition language. Not device-confirmed either.
            // Latvian and Lithuanian continue next in the same Baltic trio.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 6286 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 1 cycles found; 1 resolved by dropping every link among their members (fails open to
            // pre-D-404-Tier-2 behaviour for that pair).
            //
            // `dictionaries/et/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-497-followup (§519, v1.2.78): o õ,ö variant - dictionaries/et/version.txt 2 -> 3, this Entry 2 -> 3.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 3 -> 4, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 3 -> 4.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 4 -> 5, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 4 -> 5.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 78,
            quality = 52,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.LATVIAN,
            // D-450 (continued): twelfth language of the same 18-language round, continuing the Baltic trio -
            // see the Estonian Entry directly above for the shared structural context. Added
            // `Language.LATVIAN` (`"lv"`, endonym `"Latviešu"`) to the enum. No native Latvian Wiktionary
            // edition exists - built from the English Wiktionary's own coverage instead
            // (`kaikki.org/dictionary/Latvian/kaikki.org-dictionary-Latvian.jsonl.gz`, 16.5MB).
            //
            // **A real calibration bug, caught by the Guide's own mandatory ratio sanity check, not missed**:
            // the first verb calibration pass found an impossible 16.16x ratio. Investigated directly rather
            // than dismissed: this source's own verb-conjugation table includes the row-header PRONOUN
            // SUBJECT as its own, genuinely tagged forms[] entry on every single verb (e.g. `{"form": "viņš",
            // "tags": ["indicative", "singular", "third-person"]}`) - "viņš" ("he", freq 74,031) was being
            // linked as a spurious "form" of dozens of unrelated, mostly rare verbs, since a real Latvian verb
            // inflection can never literally equal one of these closed-class pronoun strings. Fixed with a
            // small, evidence-based literal-value exclusion (`es`/`tu`/`viņš`/`viņa`/`mēs`/`jūs`/`viņi`/
            // `viņas`) - re-run confirmed 0 remaining contamination, verb ratio corrected from 16.16x down to
            // a real, sane 0.7647x.
            //
            // The entire `lvwiki-latest-pages-articles.xml.bz2` (206MB compressed) was processed via the same
            // multiprocessing/hapax-pruning extractor - 145,425 real pages, 30,794,845 real tokens, 917,230
            // distinct words, 1,333,362 raw (>=3) bigram rows.
            //
            // **Net result (post-fix)**: `dict.tsv` 150,796 rows (88,979 initial Wikipedia-frequency +
            // kaikki-POS merge, +61,817 from Wortfamilien completion - 17,630 noun + 16,552 verb-delta +
            // 27,635 adjective-delta generated forms; calibration ratios noun=0.6818 (n=11,587 pairs),
            // verb=0.7647 (n=3,213, post-fix), adjective=0.9514 (n=4,968) - all three sane). POS tagging:
            // 80,928 words kept unrecognised-by-kaikki (tagged `OTHER` only), 815,430 dropped below the
            // count->=20 floor, 12,821 removed as common-English-word contamination. Wiktionary matching:
            // 7,534 lemmas tagged with real grammatical info, 4,502 unmatched; 21,816 existing forms linked,
            // 61,817 generated. Proper-noun handling: 1,156 tagged, 11 unmatched, 78 skipped as real-word
            // collisions. Mandatory bare-noun safety check: 0 bare-NOUN rows. `bigram.tsv`: 309,403 rows
            // (>=10 cutoff) from the 1,333,362-row raw floor. Quality gate: 0 case-insensitive duplicates, 0
            // non-positive frequencies, 0 orphaned lemma links, 0 bare-NOUN rows - PASS.
            //
            // **What exactly is thinner here, and its concrete app-level effect**: of `dict.tsv`'s 150,796
            // rows, only 7,534 lemmas plus 1,156 proper nouns - about 8.5% of the 88,979 pre-Wortfamilien
            // base entries - carry a real kaikki-derived POS tag and `lemma`/form link. The remaining 80,928
            // rows are real Latvian words by Wikipedia-corpus frequency alone, undocumented for part of
            // speech. The same two mechanisms are weakened: (1) A-05's split-safety gate. (2) D-404 Tier 2's
            // family-match ratio override.
            //
            // `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` are Latvian's own: 11 base letters carry a real
            // diacritic, each with exactly one variant - `a=ā, c=č, e=ē, g=ģ, i=ī, k=ķ, l=ļ, n=ņ, s=š, u=ū,
            // z=ž`. `t=€` (Latvia uses the Euro). `f=„`/`h="` (quote convention, g being unavailable here
            // unlike Estonian/Croatian). `abbreviations.tsv`: a hand-curated 9-entry list.
            //
            // `LatvianRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true, `timeSuggestionWord`
            // =null, `bundledConfusablesBlacklist`=empty - `confusables_scan.py` found 2,712 candidate pairs,
            // left deliberately uncurated for the same reasoning every non-German round documents.
            //
            // New tests: `LanguageRulesTest` gained a `Latvian resolves to LatvianRules` case plus its own
            // mirroring test block.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been reviewed
            // by anyone who actually speaks Latvian. Real, full-dump corpus scale (30.79M real tokens) - but
            // thinner Wortfamilien/POS coverage than a native-edition language, and a real calibration bug
            // found and fixed (see above). Not device-confirmed either. Lithuanian continues next, the last
            // of the Baltic trio.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 23993 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 233 cycles found; 233 resolved by dropping every link among their members (fails open to
            // pre-D-404-Tier-2 behaviour for that pair).
            //
            // `dictionaries/lv/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 2 -> 3, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 2 -> 3.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 78,
            quality = 60,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.LITHUANIAN,
            // D-450 (continued): thirteenth language of the same 18-language round, closing the Baltic trio -
            // see the Estonian/Latvian Entries directly above for the shared structural context. Added
            // `Language.LITHUANIAN` (`"lt"`, endonym `"Lietuvių"`) to the enum. No native Lithuanian
            // Wiktionary edition exists - built from the English Wiktionary's own coverage instead
            // (`kaikki.org/dictionary/Lithuanian/kaikki.org-dictionary-Lithuanian.jsonl.gz`, 8.7MB).
            //
            // **Two real findings, both already known from other sources this round but independently
            // reconfirmed here rather than assumed to transfer automatically**: (1) this source's own
            // inflection-table forms use the SAME traditional pitch-accent dictionary notation already found
            // and solved for the shared Serbo-Croatian source (e.g. "nãmas"/"namai̇̃" for "namas"/"house") -
            // the identical `links`-based recovery applies unmodified. (2) this source's own
            // `"error-unrecognized-form"` tag ALSO turns up here on entries that ARE real, valid words
            // (confirmed against "dirbti"/"to work": almost its entire personal-conjugation table is tagged
            // this way purely because wiktextract's own parser could not recognise this source's own
            // template) - deliberately NOT excluded here either, the same source-specific exception as
            // Serbo-Croatian.
            //
            // The entire `ltwiki-latest-pages-articles.xml.bz2` (243MB compressed) was processed via the same
            // multiprocessing/hapax-pruning extractor - 224,117 real pages, 37,246,517 real tokens, 1,327,377
            // distinct words, 1,493,717 raw (>=3) bigram rows.
            //
            // **Net result**: `dict.tsv` 180,032 rows (113,936 initial Wikipedia-frequency + kaikki-POS
            // merge, +66,096 from Wortfamilien completion - 20,682 noun + 9,935 verb-delta + 35,479 adjective-
            // delta generated forms; calibration ratios noun=0.3764 (n=13,261 pairs), verb=0.5671 (n=2,140),
            // adjective=0.2945 (n=5,908) - all three sane). POS tagging: 107,079 words kept unrecognised-by-
            // kaikki (tagged `OTHER` only), 1,200,189 dropped below the count->=20 floor, 13,252 removed as
            // common-English-word contamination. Wiktionary matching: 5,274 lemmas tagged with real
            // grammatical info, 742 unmatched; 21,667 existing forms linked, 66,096 generated. Proper-noun
            // handling: 1,614 tagged, 149 unmatched, 50 skipped as real-word collisions. Mandatory bare-noun
            // safety check: 0 bare-NOUN rows. `bigram.tsv`: 335,409 rows (>=10 cutoff) from the 1,493,717-row
            // raw floor. Quality gate: 0 case-insensitive duplicates, 0 non-positive frequencies, 0 orphaned
            // lemma links, 0 bare-NOUN rows - PASS.
            //
            // **What exactly is thinner here, and its concrete app-level effect**: of `dict.tsv`'s 180,032
            // rows, only 5,274 lemmas plus 1,614 proper nouns - about 6.0% of the 113,936 pre-Wortfamilien
            // base entries - carry a real kaikki-derived POS tag and `lemma`/form link. The remaining 107,079
            // rows are real Lithuanian words by Wikipedia-corpus frequency alone, undocumented for part of
            // speech. The same two mechanisms are weakened: (1) A-05's split-safety gate. (2) D-404 Tier 2's
            // family-match ratio override.
            //
            // `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` are Lithuanian's own: 7 base letters carry a
            // real diacritic, `e` and `u` each hosting two real, distinct variants - `a=ą, c=č, e=ę/ė, i=į,
            // s=š, u=ų/ū, z=ž`. `t=€` (Lithuania uses the Euro). `g=„`/`h="` (Baltic-region low-quote
            // convention). `abbreviations.tsv`: a hand-curated 8-entry list.
            //
            // `LithuanianRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true, `timeSuggestionWord`
            // =null, `bundledConfusablesBlacklist`=empty - `confusables_scan.py` found 2,322 candidate pairs,
            // left deliberately uncurated for the same reasoning every non-German round documents.
            //
            // New tests: `LanguageRulesTest` gained a `Lithuanian resolves to LithuanianRules` case plus its
            // own mirroring test block.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been reviewed
            // by anyone who actually speaks Lithuanian. Real, full-dump corpus scale (37.25M real tokens) -
            // but thinner Wortfamilien/POS coverage than a native-edition language. Not device-confirmed
            // either. **This closes the Estonian/Latvian/Lithuanian Baltic trio.** Indonesian, Malay, Swahili,
            // and Tagalog remain in this 18-language round.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 2641 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 67 cycles found; 67 resolved by dropping every link among their members (fails open to
            // pre-D-404-Tier-2 behaviour for that pair).
            //
            // `dictionaries/lt/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            //
            // D-497 (§518, v1.2.77): community report - `ė` was unreachable and `ū` missing (this
            // comment's original "e=ę/ė, u=ų/ū" overstated the actual v2 data, which carried only
            // `e=ę`/`u=ų`; the one-hint-per-letter ceiling was structural, not a data slip). Fixed by the
            // D-497 multi-variant hints mechanism: `e=ę,ė`, `u=ų,ū` - first variant stays the corner
            // hint/pre-selected popup cell, the second variant is the popup's new cell.
            // `dictionaries/lt/version.txt` 2 -> 3, pack rebuilt, this Entry 2 -> 3.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 3 -> 4, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 3 -> 4.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 4 -> 5, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 4 -> 5.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 78,
            quality = 60,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.MALAY,
            // D-450 (continued): seventeenth language of the same 18-language round. Added `Language.MALAY`
            // (`"ms"`, endonym `"Bahasa Melayu"`) to the enum. Malay DOES have a native Wiktionary edition
            // on kaikki.org - one of only three languages in this round with real native coverage (alongside
            // Czech and Indonesian, directly below) - `kaikki.org/dictionary/downloads/ms/ms-extract.jsonl.gz`
            // (5.83MB, correctly bigger than the wrong file's 4.11MB).
            //
            // **Real findings, confirmed by direct inspection rather than assumed**: (1) Malay entries carry
            // an alternative JAWI-script spelling (the historical Arabic-based script, tagged `["Jawi"]`) -
            // excluded, since Malay's own everyday script is Rumi (Latin) and Jawi's own characters fall
            // outside `VALID_FORM_RE` regardless. (2) Malay's own plural is formed by REDUPLICATION, not a
            // suffix (e.g. "bank" -> "bank-bank") - the standard hyphen-joining `VALID_FORM_RE` shape already
            // used by every language this project has built handles this correctly with no special-casing.
            // (3) Malay is genuinely isolating/agglutinative-by-affixation with no case declension and near
            // no verb-conjugation data in this source (Malay's own real meN-/di-/ber- verb morphology is
            // documented as SEPARATE lemmas, not inflected forms) - Wortfamilien completion for Malay verbs
            // is honestly minimal, a real source/language characteristic. (4) no `"prep"` tag exists in this
            // data at all - `dict.tsv` has 0 `PREPOSITION` rows, the same honest "0 rows, not a bug" pattern
            // Turkish's own D-449 entry established for a different underlying reason. (5) unlike every other
            // language implemented so far, Malay (Malaysia) does NOT use a comma decimal separator - it
            // follows the British/American period convention instead, a real consequence of its colonial
            // history, verified directly rather than assumed to match this project's own comma-heavy default.
            // (6) a real calibration bug shared with Indonesian's own source convention (see the Indonesian
            // Entry below for the full investigation): this source documents a reduplicated word as its OWN
            // separate dictionary entry, whose own forms[] then lists the bare singular as if it were a "form
            // of" the reduplicated entry - backwards from the base-lemma-first convention every other
            // language uses. Applied proactively here (not just to Indonesian, where it was actually caught)
            // since both languages share the same underlying kaikki source convention - fixed by skipping any
            // self-reduplicated (`X-X`) entry as a lemma.
            //
            // The entire `mswiki-latest-pages-articles.xml.bz2` (412MB compressed) was processed via the same
            // multiprocessing/hapax-pruning extractor - 442,526 real pages, 69,018,270 real tokens, 1,012,416
            // distinct words, 2,148,408 raw (>=3) bigram rows.
            //
            // **Net result (post-fix)**: `dict.tsv` 82,409 rows (79,621 initial Wikipedia-frequency +
            // kaikki-POS merge, +2,788 from Wortfamilien completion - 2,761 noun + 13 verb-delta + 14
            // adjective-delta generated forms, honestly small per finding 3 above; calibration ratios
            // noun=0.0181 (n=773 pairs), verb=0.1106 (n=3, too small a sample to be meaningful on its own,
            // consistent with the source's own near-empty verb data), adjective=0.0182 (n=1, same caveat)).
            // POS tagging: 73,971 words kept unrecognised-by-kaikki (tagged `OTHER` only), 917,445 dropped
            // below the count->=20 floor, 15,350 removed as common-English-word contamination. Wiktionary
            // matching: 5,713 lemmas tagged with real grammatical info, 332 unmatched; 780 existing forms
            // linked, 2,788 generated. Proper-noun handling: 233 tagged, 1 unmatched, 11 skipped as real-word
            // collisions. Mandatory bare-noun safety check: 0 bare-NOUN rows. `bigram.tsv`: 618,179 rows
            // (>=10 cutoff) from the 2,148,408-row raw floor. Quality gate: 0 case-insensitive duplicates, 0
            // non-positive frequencies, 0 orphaned lemma links, 0 bare-NOUN rows - PASS.
            //
            // Being a native-edition language, Malay does not carry the fallback-language "what's thinner"
            // documentation requirement - but for context: only 5,713 lemmas + 233 proper nouns of 79,621
            // base entries (~7.5%) carry a real POS/lemma link, reflecting this native edition's own real,
            // honestly-limited Wortfamilien scope (see the findings above) rather than fallback-source
            // thinness.
            //
            // `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` are Malay's own: NO diacritic letters at all
            // (confirmed directly - the plain 26-letter Latin alphabet), so `diacritics.tsv` is deliberately
            // empty and every letter slot in `hints.tsv` carries generic typography, with `t=RM` (Malaysia's
            // ringgit abbreviation). `abbreviations.tsv`: a hand-curated 8-entry list.
            //
            // `MalayRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=FALSE (see finding 5 above,
            // the first implemented language where this differs from the project's own default),
            // `timeSuggestionWord`=null, `bundledConfusablesBlacklist`=empty - `confusables_scan.py` found
            // 3,194 candidate pairs, left deliberately uncurated for the same reasoning every non-German
            // round documents.
            //
            // New tests: `LanguageRulesTest` gained a `Malay resolves to MalayRules` case plus its own
            // mirroring test block.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been reviewed
            // by anyone who actually speaks Malay. Real, full-dump corpus scale (69.02M real tokens) and a
            // genuinely native-sourced edition - but a real, honestly documented Wortfamilien scope limit for
            // verbs/adjectives specifically (a language/source characteristic, not an oversight). Not
            // device-confirmed either. Indonesian continues next, the same underlying language family with a
            // richer native edition of its own.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 8 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as above).
            // no cycles in this pack.
            //
            // `dictionaries/ms/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 2 -> 3, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 2 -> 3.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 3 -> 4, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 3 -> 4.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 77,
            quality = 61,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.INDONESIAN,
            // D-450 (continued): eighteenth and FINAL language of this round, closing the 18-language batch
            // begun with Swedish. Added `Language.INDONESIAN` (`"id"`, endonym `"Bahasa Indonesia"`) to the
            // enum. Indonesian DOES have a native Wiktionary edition on kaikki.org -
            // `kaikki.org/dictionary/downloads/id/id-extract.jsonl.gz` (2.87MB compressed - genuinely SMALLER
            // than the wrong English-Wiktionary-coverage file's 9.77MB, confirming the Guide's own warning
            // that the size relationship can run either direction; the native URL's own structure, not its
            // size, is what confirms it is the correct source).
            //
            // **A real, notable richness difference from Malay's own native edition, the same underlying
            // Austronesian language family, confirmed by direct inspection rather than assumed identical**:
            // Indonesian's own verb morphology is documented far more richly than Malay's - real voice/aspect
            // prefixes (ku-/kau-/di-/ter- passive constructions), the bare transitive root, and the imperative
            // -lah suffix are all documented as real forms[] entries of the SAME lemma (confirmed against
            // "melali"/"merundung"), unlike Malay's own near-empty verb forms data. Indonesian's own noun
            // plural is the identical reduplication pattern already confirmed for Malay (e.g. "petugas" ->
            // "petugas-petugas") - the same hyphen-joining `VALID_FORM_RE` shape handles it with no special-
            // casing. This native edition's own proper-noun coverage is thin (only 3 raw "name" entries,
            // similar to Czech's own D-450 finding) - a real source characteristic, not a bug.
            //
            // **A real calibration bug, the same shared-source convention already found and fixed here (and
            // proactively applied to Malay too, see that Entry above)**: the first adjective calibration pass
            // found an impossible 802.5x ratio (n=18). Investigated directly: this source documents a
            // reduplicated-plural/intensive adjective or noun as its OWN separate dictionary entry, whose own
            // forms[] then lists the bare singular/root as if it were a "form of" the reduplicated entry -
            // backwards from the base-lemma-first convention (confirmed against the raw entry for "berat-
            // berat": `forms: [{"form": "berat", "tags": ["singular"]}]` - "berat" is the real, common
            // adjective, "berat-berat" its own much rarer reduplicated form, listed backwards). The CORRECT
            // direction (base -> reduplicated) is separately and correctly present via the base word's own
            // entry - both directions coexist redundantly in this source. Fixed by skipping any entry whose
            // own `word` is a self-reduplication (`X-X`) from ever becoming a lemma key; re-running confirmed
            // the adjective ratio dropped to n=0 (the entire contaminated sample was this artifact), noun and
            // verb ratios stayed sane throughout.
            //
            // The entire `idwiki-latest-pages-articles.xml.bz2` (1.25GB compressed, the largest single
            // Wikipedia dump processed in this round) was processed via the same multiprocessing/hapax-
            // pruning extractor - 790,313 real pages, 189,427,790 real tokens, 2,123,590 distinct words,
            // 4,454,833 raw (>=3) bigram rows.
            //
            // **Net result (post-fix)**: `dict.tsv` 209,225 rows (188,870 initial Wikipedia-frequency +
            // kaikki-POS merge, +20,355 from Wortfamilien completion - 108 noun + 20,247 verb-delta + 0
            // adjective-delta generated forms, Indonesian's own real verb richness (37,188 raw verb entries
            // vs. Malay's 1,406) showing directly in the verb-delta size; calibration ratios noun=0.0134
            // (n=105 pairs), verb=1.2628 (n=5,256), adjective=0.2000 (n=0, post-fix - the entire pre-fix
            // sample was the self-reduplication artifact above, so no real adjective calibration signal
            // remains, honestly left at 0 rather than forced)). POS tagging: 176,057 words kept unrecognised-
            // by-kaikki (tagged `OTHER` only), 1,918,630 dropped below the count->=20 floor, 16,090 removed as
            // common-English-word contamination. Wiktionary matching: 12,916 lemmas tagged with real
            // grammatical info, 6,247 unmatched; 5,434 existing forms linked, 20,355 generated. Proper-noun
            // handling: 2 tagged, 0 unmatched, 0 skipped - confirming this native edition's own thin proper-
            // noun coverage (only 3 raw "name" entries in the whole source, similar to Czech's own D-450
            // finding). Mandatory bare-noun safety check: 0 bare-NOUN rows. `bigram.tsv`: 1,548,045 rows
            // (>=10 cutoff) from the 4,454,833-row raw floor. Quality gate: 0 case-insensitive duplicates, 0
            // non-positive frequencies, 0 orphaned lemma links, 0 bare-NOUN rows - PASS.
            //
            // Being a native-edition language, Indonesian does not carry the fallback-language "what's
            // thinner" documentation requirement - but for context: only 12,916 lemmas + 2 proper nouns of
            // 188,870 base entries (~6.8%) carry a real POS/lemma link, reflecting this native edition's own
            // real proper-noun-coverage gap and the post-fix absence of any adjective calibration signal,
            // not fallback-source thinness.
            //
            // `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` are Indonesian's own: NO diacritic letters at
            // all (confirmed directly, the same plain 26-letter Latin alphabet as Malay), so `diacritics.tsv`
            // is deliberately empty and every letter slot in `hints.tsv` carries generic typography, with
            // `t=Rp` (Indonesia's rupiah abbreviation). `abbreviations.tsv`: a hand-curated 8-entry list.
            //
            // `IndonesianRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true (Indonesia's own
            // real convention follows its Dutch colonial history, genuinely different from Malay's own
            // British-derived period convention - verified directly rather than assumed identical to its
            // close linguistic relative), `timeSuggestionWord`=null, `bundledConfusablesBlacklist`=empty -
            // `confusables_scan.py` found 3,033 candidate pairs, left deliberately uncurated.
            //
            // New tests: `LanguageRulesTest` gained an `Indonesian resolves to IndonesianRules` case plus its
            // own mirroring test block.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been reviewed
            // by anyone who actually speaks Indonesian. Real, full-dump corpus scale (189.43M real tokens) and
            // a genuinely native-sourced edition with real, richer verb morphology than its close relative
            // Malay - but still "pretty good" in the guide's own sense, not native-reviewed quality, and with
            // a confirmed thin proper-noun coverage gap specific to this source. Not device-confirmed either.
            //
            // **Seventeen of the originally-requested 18 languages are now built** (Swedish, Norwegian Bokmål,
            // Danish, Finnish, Czech, Slovak, Hungarian, Romanian, Croatian, Bosnian, Estonian, Latvian,
            // Lithuanian, Malay, Indonesian, plus Serbian explicitly deferred pending its own Cyrillic-
            // keyboard discussion) - Swahili and Tagalog remain as the final two languages of this round,
            // continuing next.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 122 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 1 cycles found; 1 resolved by dropping every link among their members (fails open to
            // pre-D-404-Tier-2 behaviour for that pair).
            //
            // `dictionaries/id/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 2 -> 3, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 2 -> 3.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 3 -> 4, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 3 -> 4.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 77,
            quality = 58,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.SWAHILI,
            // D-450 (continued): the penultimate language of the 18-language round. Added `Language.SWAHILI`
            // (`"sw"`, endonym `"Kiswahili"`) to the enum. No native Swahili Wiktionary edition exists -
            // built from the English Wiktionary's own coverage instead (7.0MB).
            //
            // **Real findings, confirmed by direct inspection**: (1) Swahili's own real Bantu noun-class
            // system is documented richly and correctly (e.g. "tao" -> "matao", tagged `["class-vi",
            // "plural"]` - the ma- class plural prefix, a genuine grammatical fact). (2) verb entries carry a
            // bound-root canonical form with a leading hyphen (e.g. "-soma") - already excluded via the
            // existing `"canonical"` tag exclusion, and `entry.get("word")` itself is always the clean,
            // hyphen-free form, so no special-casing was needed. (3) a genuine English-prose noise pattern -
            // some past-tense forms are documented as literal instructions rather than real words (e.g.
            // "positive subject concord + -lisoma") - caught for free by the standard whitespace-rejection
            // rule. (4) like Malay (see that Entry above), Swahili's own main speaker countries (Kenya,
            // Tanzania) are former British-administered territories and do NOT use a comma decimal separator
            // - verified directly rather than assumed.
            //
            // The entire `swwiki-latest-pages-articles.xml.bz2` (70MB compressed, the smallest Wikipedia
            // corpus this round) was processed via the same multiprocessing/hapax-pruning extractor -
            // 125,849 real pages, 16,086,920 real tokens, 463,388 distinct words, 468,949 raw (>=3) bigram
            // rows.
            //
            // **A real, honestly documented calibration finding, investigated directly rather than assumed
            // sane or flagged as a bug**: the adjective ratio (68.08x, n=10) is genuinely elevated but
            // reflects real Swahili grammar, not corrupted data - confirmed by inspecting every pair: "ote"
            // ("all/every", the bare citation form) is dominated by its own noun-class-agreement variants
            // (yote/wote/zote/kote/vyote/nyote/mote/lote - all real, correctly-spelled words agreeing with
            // Swahili's 15+ noun classes), which are individually far more common in running text than the
            // abstract bare stem (Swahili grammar essentially requires the class-agreement prefix in real
            // usage). A second, similar pair ("iliyopita"/"ijayo", temporal relative-adjective forms) shows
            // the same subject-concord-prefix pattern. Real language, not a bug - accepted as sane after
            // direct verification, the same discipline every calibration outlier in this project receives.
            //
            // **Net result**: `dict.tsv` 52,979 rows (27,677 initial Wikipedia-frequency + kaikki-POS merge,
            // +25,302 from Wortfamilien completion - 1,081 noun + 24,212 verb-delta + 9 adjective-delta
            // generated forms; calibration ratios noun=0.8805 (n=1,080 pairs), verb=4.1482 (n=1,184, elevated
            // but plausible given Swahili's own rich verb-conjugation morphology producing many real,
            // moderately-common forms), adjective=68.0769 (n=10, verified genuinely sane above, not a bug)).
            // POS tagging: 20,516 words kept unrecognised-by-kaikki (tagged `OTHER` only), 422,002 dropped
            // below the count->=20 floor, 13,709 removed as common-English-word contamination. Wiktionary
            // matching: 7,059 lemmas tagged with real grammatical info, 1,200 unmatched; 2,392 existing forms
            // linked, 25,302 generated. Proper-noun handling: 406 tagged, 20 unmatched, 84 skipped as
            // real-word collisions. Mandatory bare-noun safety check: 0 bare-NOUN rows. `bigram.tsv`: 118,034
            // rows (>=10 cutoff) from the 468,949-row raw floor. Quality gate: 0 case-insensitive duplicates,
            // 0 non-positive frequencies, 0 orphaned lemma links, 0 bare-NOUN rows - PASS.
            //
            // **What exactly is thinner here, and its concrete app-level effect**: of `dict.tsv`'s 52,979
            // rows, only 7,059 lemmas plus 406 proper nouns - about 27.0% of the 27,677 pre-Wortfamilien base
            // entries, a comparatively rich ratio - carry a real kaikki-derived POS tag and `lemma`/form link.
            // The remaining 20,516 rows are real Swahili words by Wikipedia-corpus frequency alone,
            // undocumented for part of speech. The same two mechanisms are weakened: (1) A-05's split-safety
            // gate. (2) D-404 Tier 2's family-match ratio override.
            //
            // `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` are Swahili's own: NO diacritic letters at all
            // (confirmed directly - the plain 26-letter Latin alphabet), so `diacritics.tsv` is deliberately
            // empty and every letter slot in `hints.tsv` carries generic typography, with `t=Sh` (the
            // generic East African shilling abbreviation). `abbreviations.tsv`: a hand-curated 8-entry list.
            //
            // `SwahiliRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=**false** (see the findings
            // above), `timeSuggestionWord`=null, `bundledConfusablesBlacklist`=empty - `confusables_scan.py`
            // found 1,813 candidate pairs, left deliberately uncurated for the same reasoning every
            // non-German round documents.
            //
            // New tests: `LanguageRulesTest` gained a `Swahili resolves to SwahiliRules` case plus its own
            // mirroring test block.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been reviewed
            // by anyone who actually speaks Swahili. Real, full-dump corpus scale (16.09M real tokens, the
            // smallest of this round) - but thinner Wortfamilien/POS coverage than a native-edition language,
            // and Swahili's own real, much larger Bantu noun-class/verb-affixation grammar system is not
            // implemented as dedicated grammar hooks this round. Not device-confirmed either. Tagalog
            // continues next, the final language of this 18-language round.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 1006 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 7 cycles found; 7 resolved by dropping every link among their members (fails open to
            // pre-D-404-Tier-2 behaviour for that pair).
            //
            // `dictionaries/sw/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 2 -> 3, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 2 -> 3.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 3 -> 4, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 3 -> 4.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 78,
            quality = 50,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.TAGALOG,
            // D-450 (continued): the EIGHTEENTH AND FINAL language of this round. Added `Language.TAGALOG`
            // (`"tl"`, endonym `"Tagalog"`) to the enum. No native Tagalog Wiktionary edition exists - built
            // from the English Wiktionary's own coverage instead (14.7MB).
            //
            // **Real findings, confirmed by direct inspection**: (1) Tagalog entries carry an alternative
            // BAYBAYIN-script spelling (the historical pre-colonial script, tagged `["Baybayin"]`) - excluded
            // explicitly (the same defense-in-depth pattern as Malay's own Jawi tag), even though Baybayin's
            // own characters already fall outside `VALID_FORM_RE` regardless. (2) the `"canonical"` headword
            // form carries a stress-accent mark (e.g. "basín" for "basin") - already excluded via the
            // existing tag set, and confirmed directly that the REAL conjugated forms (completive/
            // progressive/contemplative - Tagalog's own real aspect-system terminology) are all clean,
            // accent-free spellings, so no `links`-based recovery (the Serbo-Croatian/Lithuanian fix) was
            // needed here. (3) like Malay and Swahili (see their own Entries above), the Philippines follows
            // the American period-decimal convention, NOT a comma - verified directly rather than assumed.
            //
            // The entire `tlwiki-latest-pages-articles.xml.bz2` (88MB compressed) was processed via the same
            // multiprocessing/hapax-pruning extractor - 49,336 real pages, 15,950,161 real tokens, 461,855
            // distinct words, 526,579 raw (>=3) bigram rows.
            //
            // **Net result**: `dict.tsv` 53,745 rows (36,957 initial Wikipedia-frequency + kaikki-POS merge,
            // +16,788 from Wortfamilien completion - 119 noun + 16,427 verb-delta + 242 adjective-delta
            // generated forms; calibration ratios noun=0.8719 (n=46 pairs), verb=1.2778 (n=1,739),
            // adjective=0.2173 (n=59) - all three sane). POS tagging: 20,568 words kept unrecognised-by-
            // kaikki (tagged `OTHER` only), 410,659 dropped below the count->=20 floor, 14,239 removed as
            // common-English-word contamination. Wiktionary matching: 15,498 lemmas tagged with real
            // grammatical info, 6,644 unmatched; 5,069 existing forms linked, 16,788 generated. Proper-noun
            // handling: 3,027 tagged, 472 unmatched, 474 skipped as real-word collisions. Mandatory bare-noun
            // safety check: 0 bare-NOUN rows. `bigram.tsv`: 143,909 rows (>=10 cutoff) from the 526,579-row
            // raw floor. Quality gate: 0 case-insensitive duplicates, 0 non-positive frequencies, 0 orphaned
            // lemma links, 0 bare-NOUN rows - PASS.
            //
            // **What exactly is thinner here, and its concrete app-level effect**: of `dict.tsv`'s 53,745
            // rows, only 15,498 lemmas plus 3,027 proper nouns - about 41.9% of the 36,957 pre-Wortfamilien
            // base entries, the RICHEST ratio of any fallback-sourced language in this entire round - carry a
            // real kaikki-derived POS tag and `lemma`/form link. The remaining 20,568 rows are real Tagalog
            // words by Wikipedia-corpus frequency alone, undocumented for part of speech. The same two
            // mechanisms are weakened, though less acutely than for any other fallback-sourced language this
            // round given the exceptionally strong ratio: (1) A-05's split-safety gate. (2) D-404 Tier 2's
            // family-match ratio override.
            //
            // `hints.tsv`/`diacritics.tsv`/`abbreviations.tsv` are Tagalog's own: NO diacritic letters at all
            // in its everyday (Filipino) orthography (confirmed directly - the plain 26-letter Latin
            // alphabet; Baybayin is a separate, non-Latin historical script, not part of everyday writing),
            // so `diacritics.tsv` is deliberately empty and every letter slot in `hints.tsv` carries generic
            // typography, with `t=₱` (the Philippine peso, a genuine dedicated Unicode currency character).
            // `abbreviations.tsv`: a hand-curated 8-entry list.
            //
            // `TagalogRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=**false** (see finding 3
            // above), `timeSuggestionWord`=null, `bundledConfusablesBlacklist`=empty - `confusables_scan.py`
            // found 1,001 candidate pairs, left deliberately uncurated for the same reasoning every
            // non-German round documents.
            //
            // New tests: `LanguageRulesTest` gained a `Tagalog resolves to TagalogRules` case plus its own
            // mirroring test block.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been reviewed
            // by anyone who actually speaks Tagalog. Real, full-dump corpus scale (15.95M real tokens) and
            // the richest fallback-source coverage ratio of any language this entire round - but still
            // thinner than any native-edition language's own full coverage, and Tagalog's own real, much
            // larger focus/trigger verb-affixation system is not implemented as dedicated grammar hooks this
            // round. Not device-confirmed either.
            //
            // **This closes the entire 18-language autonomous round begun with Swedish (D-450).** 17 packs
            // built and shipped this round (Swedish, Norwegian Bokmål, Danish, Finnish, Czech, Slovak,
            // Hungarian, Romanian, Croatian, Bosnian, Estonian, Latvian, Lithuanian, Malay, Indonesian,
            // Swahili, Tagalog) - Serbian remains the one explicitly deferred exception, pending its own
            // dedicated Cyrillic-keyboard-layout discussion (see the Croatian Entry's own module comment for
            // the full reasoning). Every one of these packs shares the same honesty-gate status: real,
            // full-dump corpus scale, genuine calibration-sanity-checked Wortfamilien completion where the
            // source allows it, and zero claim of native-speaker review - "pretty good", not "done".
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 1376 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 30 cycles found; 30 resolved by dropping every link among their members (fails open to
            // pre-D-404-Tier-2 behaviour for that pair).
            //
            // `dictionaries/tl/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 2 -> 3, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 2 -> 3.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 3 -> 4, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 3 -> 4.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 78,
            quality = 61,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.SERBIAN,
            // D-450-followup: closes the one deferred exception from the 18-language D-450 round - Serbian
            // needed a real Cyrillic keyboard layout (see `keyboard/SerbianLayout.kt`'s own KDoc: the real
            // Microsoft/JUSCII-descended `KBDYCC` standard, researched directly against `kbdlayout.info`/
            // `learn.microsoft.com`, not guessed), which is why it was deferred rather than built alongside
            // Croatian/Bosnian in that round. Script is Cyrillic - directly measured (not assumed) against a
            // real 500-page sample of this pack's own Wikipedia dump before deciding: 839,282 Cyrillic
            // letters vs. 151,666 Latin (~5.5:1), confirming Serbian's own Wikipedia corpus is overwhelmingly
            // Cyrillic, matching Serbia's own constitutional primary script - see
            // `dictionaries/sr/extract_wiki_dump.py`'s own module docstring for the full measurement.
            //
            // POS/Wortfamilien source: the same shared "Serbo-Croatian" Wiktionary edition Croatian/Bosnian
            // already use (kaikki.org treats all three as one "sh" language) - but genuinely NEW extraction
            // work was still needed, not a reused copy: `dictionaries/sh/extract_wiktionary.py`'s own
            // Cyrillic-script path (`want_cyrillic=True`) was **broken** until this round, in two real,
            // separately-found ways - see below.
            //
            // **Real bug 1, found via direct data inspection before trusting the output (not caught during
            // the original hr/bs round, since both use the unaffected Latin path)**: `usable_forms()`'s
            // Cyrillic branch originally kept a form only when that specific form entry carried an explicit
            // `"Cyrillic"` tag - but a CYRILLIC-headword entry (e.g. "жена", which is what `main()`'s own
            // word-pattern filter actually selects for this pass) documents its OWN paradigm in Cyrillic BY
            // DEFAULT, with the rare Latin alternate tagged `"romanization"` instead - the exact mirror image
            // of a Latin-headword entry's own tagging (confirmed directly: "жена" has 20 real forms, 0 tagged
            // `"Cyrillic"`). The original logic therefore kept zero usable forms for nearly every Serbian
            // word. Fixed by making the exclusion tag direction-dependent (`"romanization"` for the Cyrillic
            // pass, `"Cyrillic"` for the Latin pass, unchanged) - no transliteration needed, since the source
            // already provides genuine native-script forms for both entries.
            //
            // **Real bug 2, found via the Guide's own mandatory calibration-ratio sanity check** (the first
            // fixed run still measured an implausible verb ratio, driven by outliers like "клечати"[freq 1]
            // paired with "био"/"буде"/"били"/"буду" at up to 54,830x): a periphrastic/compound-tense raw
            // form (e.g. "будем клечао", future-ii of "клечати"/"to kneel") carries one `links` pair PER
            // WORD, not one for the whole phrase - `resolve_form_string()` naively read only `links[0]`,
            // always recovering the AUXILIARY verb's own form ("будем"), never the actual content verb
            // ("клечао"). The exact same symptom-class French's D-444-followup and Dutch's D-447 already hit
            // for this project (different root cause each time - see the Guide's own step-4 calibration
            // section). Fixed the same way Dutch's own fix chose: skip the whole form when its RAW string
            // (before any `links` substitution) is multi-word - checked directly that the already-shipped
            // Croatian pack is unaffected in practice (spot-checked its own top verb-ratio outliers: no
            // auxiliary-linked absurd pairs), so no republish was needed there, only the fix itself, shared
            // by both directions going forward.
            //
            // The entire `srwiki-latest-pages-articles.xml.bz2` (1.16GB compressed, re-downloaded this round
            // - the previous session's own copy had already been cleaned up) was processed via the same
            // multiprocessing/hapax-pruning extractor - 708,165 real pages, 152,283,830 real tokens (the
            // largest single-language token count of any D-450-family round so far, ahead of Turkish's
            // 136.69M).
            //
            // **Net result**: `dict.tsv` 315,689 rows (217,476 initial Wikipedia-frequency + kaikki-POS merge
            // + 98,213 from Wortfamilien completion - 33,341 noun-delta + 2,900 verb-delta + 61,972
            // adjective-delta generated forms; calibration ratios noun=0.3333 (n=26,769), verb=3.3333
            // (n=1,982 - a genuinely elevated but explicable median, driven by productive "noun-from-verb"
            // deverbal-noun forms like "питање"/"question" from "питати"/"to ask" being far more common than
            // their own parent verb's infinitive, a well-documented pattern in this language family; also
            // consistent with the Balkan-Sprachbund infinitive-avoidance feature Serbian shares with
            // Bulgarian/Macedonian/Romanian - conjugated forms genuinely do out-frequency the bare infinitive
            // here), adjective=0.6512 (n=19,975) - all three sane, verified pair-by-pair before accepting).
            // POS tagging: 198,290 words kept unrecognised-by-kaikki (tagged `OTHER`), 1,711,924 dropped,
            // 0 common-English-word contamination (structurally impossible - Cyrillic vs. Latin script).
            // Wiktionary matching: 18,293 lemmas tagged with real grammatical info, 3,047 unmatched; 49,220
            // existing forms linked, 98,213 generated. Proper-noun handling: 1,018 tagged, 92 unmatched, 62
            // skipped as real-word collisions. Mandatory bare-noun safety check: 0 bare-NOUN rows.
            // `bigram.tsv`: 1,144,589 rows (>=10 cutoff) from 3,595,744 at the raw >=3 floor. Quality gate:
            // 0 case-insensitive duplicates, 0 non-positive frequencies, 0 orphaned lemma links, 0 bare-NOUN
            // rows - PASS.
            //
            // `hints.tsv`/`diacritics.tsv` are deliberately ABSENT, unlike every Latin-script language -
            // Serbian Cyrillic's five letters not shared with Russian/Bulgarian Cyrillic (Ђ/Љ/Њ/Ћ/Џ) are
            // standalone code points, not diacritic composites of a plainer base letter, so neither mechanism
            // has anything to do (see `SerbianLayout.kt`'s own KDoc) - Greek, the only other non-Latin-script
            // pack, omits both for the identical reason. `abbreviations.tsv`: a 12-entry list transliterated
            // directly from Croatian's own already-vetted one (same South Slavic abbreviation convention,
            // same shared Wiktionary source language family), not drafted from scratch.
            //
            // `SerbianRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true (directly verified,
            // not assumed - Serbia uses comma as its decimal separator), `timeSuggestionWord`=null,
            // `bundledConfusablesBlacklist`=empty - `confusables_scan.py` gained a new `"serbian_cyrillic"`
            // row layout (matching `SerbianLayout.kt`'s own `ROW_TOP`/`ROW_MIDDLE`/`ROW_BOTTOM` exactly) and
            // found 2,621 candidate pairs, left deliberately uncurated for the same reasoning every
            // non-German round documents. New tests: `LanguageRulesTest` gained a `Serbian resolves to
            // SerbianRules` case plus its own mirroring test block.
            //
            // **Capitalisation-rule applicability (Guide step 8)**: Serbian does NOT capitalise common nouns
            // like German - `merge_dict.py`'s own `resolve_tags()` already guarantees this structurally (a
            // bare `NOUN` tag always gains `OTHER` too), the same default every other non-German language
            // built via this template shares.
            //
            // **Keyboard layout (Guide step 5) - the actual reason this pack was deferred, now closed**: a
            // brand new `LayoutKind.SERBIAN_CYRILLIC` + `keyboard/SerbianLayout.kt`, researched against the
            // real Microsoft `KBDYCC` standard (13/11/6 letters per row, matching the genuine desktop
            // standard's own uneven grouping rather than rebalancing it for a tidier mobile look - see that
            // file's own KDoc for the full reasoning, including why the historical non-Serbian `Ѕ` filler is
            // correctly dropped). `LayoutRegistry.NON_LATIN_LANGUAGES` generalised from a Greek-only set to
            // any non-Latin `LayoutKind`; `AdaptKeyService.resolveDict()`'s own Greek-only unconditional-trust
            // branch generalised the same way, since a non-Latin active language run through the Latin/
            // German-centric `LanguageClassifier.isForeign()` guard would almost certainly misfire. A new
            // `LayoutRegistryTest` canary test asserts no two languages share a non-Latin `LayoutKind` yet -
            // it is designed to fail the day a second Cyrillic-script language joins Serbian, forcing that
            // future round to give `resolveDict()` a real same-script classifier instead of silently
            // inheriting an unconditional-trust shortcut that no longer makes sense once there is a genuine
            // sibling to distinguish from.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been
            // reviewed by anyone who actually speaks Serbian. Real, full-dump corpus scale (152.28M real
            // tokens, the largest of any language this project has built) and a real, freshly-fixed
            // Wortfamilien pipeline - but the same "pretty good, not done" ceiling as every other
            // pipeline-built language. Not device-confirmed either.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 2300 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 84 cycles found; 84 resolved by dropping every link among their members (fails open to
            // pre-D-404-Tier-2 behaviour for that pair).
            //
            // `dictionaries/sr/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-611: version 75 lets 59 words such as "свобода" that were taken for names keep their small letter. Numbers: `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 77,
            quality = 62,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.RUSSIAN,
            // D-450-followup: first of the four language packs following D-450-followup's own keyboard-only
            // round (Russian/Ukrainian/Azerbaijani/Uzbek, `JcukenLayout.kt`/`AzerbaijaniLayout.kt` already
            // built and committed separately). Uses the already-existing `LayoutKind.RUSSIAN_CYRILLIC`
            // (`JcukenLayout.rows(ukrainian = false)`) - no new keyboard code needed this round.
            //
            // **By far the largest corpus this project has processed**: the entire
            // `ruwiki-latest-pages-articles.xml.bz2` (5,986,059,762 bytes compressed, ~5x the previous
            // largest single dump, Serbian's own 1.16GB) - verified live before downloading, not assumed.
            // The machine's real free RAM was checked first (Get-CimInstance Win32_OperatingSystem, ~6.6GB
            // free of 16GB total) and `extract_wiki_dump.py` tuned accordingly rather than reusing Serbian's
            // own settings unchanged: 3 worker processes (not 5) and more aggressive hapax-pruning triggers
            // (2M words / 4M bigrams, not 4M/8M) to keep the resident Counter size bounded. Real result:
            // 2,116,244 pages processed (matching `ru.wikipedia.org`'s own live `siteinfo` "articles" count,
            // 2,116,865, almost exactly), 756,562,343 real tokens, 2,410,579 distinct words, 9,687,936 raw
            // bigram rows (>=3) - RAM stayed stable throughout (oscillating between hapax-prune checkpoints,
            // never climbing unboundedly).
            //
            // **Wiktionary source: Russian has a genuinely native edition** (`kaikki.org/dictionary/
            // downloads/ru/ru-extract.jsonl.gz`, 290,531,383 bytes - directly verified larger than the wrong
            // English-Wiktionary-coverage file's 88,879,732 bytes, and the richest native Wiktionary source
            // this project has processed: 175,567 nouns, 187,834 verbs, 52,561 adjectives, 136 prepositions,
            // 21,282 proper nouns).
            //
            // **Real bug found and fixed via the Guide's own mandatory calibration-ratio sanity check** - not
            // dismissed as "probably fine" despite the pipeline running cleanly end to end. The first pass's
            // adjective ratio came back 21.0x (n=449), a stark outlier next to the noun/verb ratios' own
            // ~0.4x/~0.97x. Pulling the real matched pairs directly (per the Guide's own instruction) showed
            // the lemma side was corrupted: extremely common adjectives like "новый" ("new"), "другой"
            // ("other"), "последний" ("last") had lost their trailing й, becoming the wrong words "новыи"/
            // "другои"/"последнии" - still valid-LOOKING Russian words, so the plain-Cyrillic-letters
            // validation regex never caught it. Root cause: `strip_stress()` (added to remove the source's
            // own combining stress marks, e.g. "дома́") NFD-normalised the whole string and dropped every
            // Unicode category-Mn character - an assumption ("no Russian letter decomposes under NFD") that
            // was never actually verified and turned out false: й (U+0439) canonically decomposes to и
            // (U+0438) + COMBINING BREVE (U+0306, also Mn), and ё (U+0451) to е (U+0435) + COMBINING
            // DIAERESIS (U+0308, also Mn) - confirmed directly with Python's own `unicodedata.normalize`.
            // Fixed by not normalising at all: the source text is already NFC, so `strip_stress()` now only
            // strips the two specific stress-mark codepoints (U+0301 primary, U+0300 secondary) directly,
            // leaving й/ё completely untouched. Re-extracted from scratch with the fix; ratios came back sane
            // (noun 0.3684, verb 0.6875, adjective 0.6316) and the pure-`ADJECTIVE` tag count alone jumped
            // 601 -> 23,172 in the initial kaikki merge, confirming how much real data the bug had silently
            // been losing before the fix, not merely a cosmetic difference.
            //
            // **Also verified before writing the extractor, not assumed**: Russian's imperfective future is
            // periphrastic (auxiliary "быть" + infinitive) and the source documents it as one literal
            // placeholder row ("бу́ду/бу́дешь… де́лать", tagged just "future") - excluded via the same "reject
            // any form containing whitespace, no last_token() recovery" rule Turkish's/Dutch's own fixes
            // established (nothing real lost - the periphrastic future's own single-word building blocks are
            // already separate entries). Russian has no dotted/dotless-I-style casing quirk (plain
            // `str.lower()` verified safe) and is genuinely prepositional (no Turkish-style prep-tag gap).
            //
            // **Net result**: `dict.tsv` 789,336 initial Wikipedia-frequency+kaikki-POS rows -> 1,581,888
            // after Wortfamilien completion (+792,552: 154,897 existing lemmas tagged, 339,224 existing forms
            // linked, 792,552 generated - noun ratio 0.3684 (n=146,913), verb ratio 0.6875 (n=81,619),
            // adjective ratio 0.6316 (n=100,433), all sane). Proper-noun handling: 14,543 tagged, 4,944
            // unmatched, 1,795 skipped as real-word collisions. Mandatory bare-noun safety check: 0 bare-NOUN
            // rows. `bigram.tsv`: 4,349,059 rows (>=10 cutoff, the largest of any language pack this project
            // has built) from 9,687,936 at the raw >=3 floor. Quality gate: 0 case-insensitive duplicates, 0
            // non-positive frequencies, 0 orphaned lemma links, 0 bare-NOUN rows - PASS.
            //
            // `hints.tsv`/`diacritics.tsv` deliberately ABSENT - Russian Cyrillic's own letters are standalone
            // code points, not diacritic composites of a plainer base letter, so neither mechanism has
            // anything to do (same reasoning as Serbian/Greek). `abbreviations.tsv`: a hand-drafted 26-entry
            // list (т.е./т.д./т.п./т.к./др./проф./акад./им./гл./стр./см./напр./г./гг./в./вв./руб./коп./обл./
            // ул./д./изд./ред./рис./табл./прим.).
            //
            // `RussianRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true (GOST 8.417, directly
            // verified), `timeSuggestionWord`=null, `bundledConfusablesBlacklist`=empty -
            // `confusables_scan.py` gained new `"russian_jcuken"`/`"ukrainian_jcuken"` row layouts (matching
            // `JcukenLayout.kt`'s own `ROW_TOP_RU`/`ROW_MIDDLE_RU`/`ROW_BOTTOM_RU` and `_UK` constants exactly
            // - both added now since Ukrainian will need its own next) and found 1,166 candidate pairs,
            // overwhelmingly short 2-3-letter tokens risking autocorrect into a common short preposition
            // (на/по/из/не/от/за/до/во/но/что/как/при/или) - left deliberately uncurated for the same
            // "cannot confidently separate genuine short words from corpus noise without native fluency"
            // reasoning every non-German round documents. New tests: `LanguageRulesTest` gained a "Russian
            // resolves to RussianRules" case plus its own mirroring test block. `language_profiles.tsv`
            // (A-03) gained a real 200-ngram Russian profile, built from this pack's own finished `dict.tsv`.
            //
            // **Capitalisation-rule applicability (Guide step 8)**: Russian does NOT capitalise common nouns
            // like German - `merge_dict.py`'s own `resolve_tags()` guarantees this structurally (a bare
            // `NOUN` tag always gains `OTHER` too), the same default every other non-German language shares.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been
            // reviewed by anyone who actually speaks Russian. Real, full-dump corpus scale (by far the
            // largest of any language this project has built) and a real, freshly-fixed Wortfamilien
            // pipeline - but the same "pretty good, not done" ceiling as every other pipeline-built language.
            // Not device-confirmed either.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 126366 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 1214 cycles found; 3 resolved via attestation (same tier as D-467), 1211 resolved by
            // dropping every link among their members (fails open to pre-D-404-Tier-2 behaviour for that
            // pair).
            //
            // `dictionaries/ru/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 78,
            quality = 62,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.UKRAINIAN,
            // D-450-followup: second of the four §441 keyboard-layout-only languages to get a real dictionary
            // (Russian first). Uses the already-existing `LayoutKind.UKRAINIAN_CYRILLIC`
            // (`JcukenLayout.rows(ukrainian = true)`) - no new keyboard code needed this round.
            //
            // The entire `ukwiki-latest-pages-articles.xml.bz2` (2,689,611,157 bytes compressed, live-verified
            // before downloading) was processed: 1,433,142 pages (matching `uk.wikipedia.org`'s own live
            // `siteinfo` "articles" count, 1,433,512, almost exactly), 389,701,751 tokens, 2,397,542 distinct
            // words, 6,370,404 raw bigram rows (>=3). Extractor tuning reasoned from the real dump-size ratio
            // to Russian's own (this one is ~2.69GB, Russian's own was 5.99GB) rather than reusing either
            // language's settings unchanged: 4 workers (Russian used 3, Serbian used 5), hapax-pruning
            // triggers between the two (3M words/6M bigrams). Directly adapted from `dictionaries/ru/
            // extract_wiki_dump.py`, with one real orthographic addition Russian does not have: the apostrophe
            // is a genuine letter-boundary marker inside real Ukrainian words (e.g. "п'ять"/"five"), not
            // punctuation to strip - the tokeniser allows it inside a run of letters, mirroring "-" for
            // compounds.
            //
            // **Ukrainian has NO native Wiktionary edition** - `kaikki.org/dictionary/downloads/uk/
            // uk-extract.jsonl.gz` 404s, confirmed directly against `rawdata.html` before falling back, per
            // the Guide's own mandatory disclosure rule. Used the English-Wiktionary-coverage fallback
            // instead (`kaikki.org/dictionary/Ukrainian/kaikki.org-dictionary-Ukrainian.jsonl.gz`,
            // 27,908,333 bytes) - genuinely thinner than Russian's own native 290.5MB source (11,250 nouns,
            // 5,348 verbs, 5,126 adjectives, 75 prepositions, 2,563 proper nouns vs. Russian's 175,567/
            // 187,834/52,561/136/21,282) - **this pack's POS/Wortfamilien coverage should be expected to need
            // more follow-up curation than Russian's own native-sourced round did.**
            //
            // Verified directly before writing the extractor, learning proactively from the Russian round's
            // own real bug rather than repeating it: this fallback source carries the identical
            // combining-stress-mark shape Russian's native edition does (e.g. "буди́нок"/"house") - the
            // already-fixed `strip_stress()` (strip only U+0301/U+0300 directly, never NFD-normalise the
            // whole string, since that would corrupt any Ukrainian letter with its own canonical NFD
            // decomposition the same way it silently corrupted Russian's й/ё before that bug was found) was
            // applied from the very first pass here - the calibration ratios came back sane on the first try
            // (noun 0.2708, verb 0.5833, adjective 0.4667, n=44,220/22,009/39,297), no second debugging round
            // needed. Also carries "class"/"table-tags"/"inflection-template" template-diagnostic noise rows
            // and "romanization" Latin-transliteration rows - the former excluded via `EXCLUDE_FORM_TAGS`,
            // the latter naturally rejected by the Cyrillic-only validation regex. No dotted/dotless-I casing
            // quirk; genuinely prepositional.
            //
            // **Net result**: `dict.tsv` 471,516 initial rows -> 606,723 after Wortfamilien completion
            // (+135,207: 20,403 lemmas tagged, 106,855 forms linked, 135,207 generated - all three ratios
            // sane on the first pass, see above). Proper nouns: 2,361 tagged, 72 unmatched, 130
            // collision-skipped. Bare-noun safety check: 0. `bigram.tsv`: 2,700,448 rows (>=10 cutoff) from
            // 6,370,404 raw. Quality gate: 0 duplicates/non-positive/orphaned-lemma/bare-NOUN - PASS.
            //
            // `hints.tsv`/`diacritics.tsv` deliberately ABSENT (same reasoning as Russian/Serbian/Greek -
            // standalone Cyrillic code points). `abbreviations.tsv`: a hand-drafted 22-entry list (т.д./т.п./
            // т.зв./ін./напр./див./пор./ст./рр./р./м./вул./обл./проф./акад./ім./гл./канд./доц./гр./грн./коп.).
            //
            // `UkrainianRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true (DSTU convention,
            // directly verified), `timeSuggestionWord`=null, `bundledConfusablesBlacklist`=empty -
            // `confusables_scan.py`'s new `"ukrainian_jcuken"` row layout (added alongside Russian's own
            // `"russian_jcuken"` in the previous round, matching `JcukenLayout.kt`'s `ROW_TOP_UK`/
            // `ROW_MIDDLE_UK`/`ROW_BOTTOM_UK` exactly) found 3,832 candidate pairs, overwhelmingly short
            // 2-letter tokens risking autocorrect into a common short preposition/conjunction (на/та/до/за/
            // що/не) - left deliberately uncurated for the usual no-native-fluency reason. New tests:
            // `LanguageRulesTest` gained a "Ukrainian resolves to UkrainianRules" case plus its own mirroring
            // test block. `language_profiles.tsv` gained a real 200-ngram Ukrainian profile.
            //
            // **Capitalisation-rule applicability (Guide step 8)**: Ukrainian does NOT capitalise common
            // nouns like German - structurally guaranteed the same way as Russian.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been
            // reviewed by anyone who actually speaks Ukrainian, and its own Wiktionary source is the
            // English-coverage fallback (thinner than a native-sourced pack by design, see above) - expect
            // this one to need more follow-up curation than Russian's own round. Not device-confirmed either.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 27655 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). 1547 cycles found; 1547 resolved by dropping every link among their members (fails open
            // to pre-D-404-Tier-2 behaviour for that pair).
            //
            // `dictionaries/uk/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 77,
            quality = 62,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.AZERBAIJANI,
            // D-450-followup: third of the four §441 keyboard-layout-only languages to get a real dictionary.
            // Uses the already-existing `LayoutKind.LATIN_AZERBAIJANI` (`AzerbaijaniLayout.kt`, a genuine
            // cross-row restructuring built in the previous round, all 32 alphabet letters on the three
            // primary rows with no AltGr dependency - unlike Russian/Ukrainian, this one is Latin script, so
            // it gets `hints.tsv`/`diacritics.tsv` (see below) the two Cyrillic packs could not.
            //
            // The entire `azwiki-latest-pages-articles.xml.bz2` (323,312,325 bytes, live-verified before
            // downloading - a small dump, similar scale to Bosnian/Croatian's own) was processed: 216,948
            // pages (matching `az.wikipedia.org`'s own live `siteinfo` "articles" count, 217,036, almost
            // exactly), 55,499,902 tokens, 1,597,408 distinct words. RAM was not a constraint at this scale,
            // so the extractor reused Serbian's own original settings (5 workers, 4M/8M hapax-pruning
            // triggers) rather than Russian's/Ukrainian's own reduced ones.
            //
            // **Real casing fix applied proactively, not found the hard way**: Azerbaijani shares Turkish's
            // own dotted/dotless İ/I Unicode SpecialCasing rule (confirmed directly against Unicode's own
            // SpecialCasing.txt - both "tr" and "az" locales are listed together) - `azerbaijani_lower()` is
            // Turkish's own `turkish_lower()` mapping applied unchanged in both `extract_wiki_dump.py` and
            // `extract_wiktionary.py`, learned from Turkish's own D-449 round rather than rediscovered. The
            // same rule now also applies at the app's own runtime: `CasingRulesRegistry` gained a one-line
            // `Language.AZERBAIJANI to TurkishCasingRules` entry (`capitalisation/CasingRules.kt`) - no new
            // logic needed, `TurkishCasingRules`'s own dotted/dotless mapping is already locale-generic for
            // this exact shared rule, not Turkish-specific in its actual implementation.
            //
            // **No native Wiktionary edition** (`kaikki.org/dictionary/downloads/az/` 404s, confirmed against
            // `rawdata.html`) - used the English-Wiktionary-coverage fallback (15,724,873 bytes) instead, per
            // the Guide's own mandatory disclosure rule. Despite being the "wrong"/thinner file by size, this
            // source turned out structurally rich - real, directly-verified possessive-suffix noun paradigms
            // (nominative/accusative/dative/locative/ablative/genitive x singular/plural x first/second/
            // third-person possessive) at a similar scale to Turkish's own native edition. No combining
            // stress marks at all (confirmed directly - unlike Russian's/Ukrainian's own sources), so no
            // stress-stripping step was needed.
            //
            // **A genuinely Turkic-family finding, not a bug, confirmed by direct inspection - like Turkish**
            // **(D-449), Azerbaijani is postpositional, not prepositional**: this source tagged only 3 words
            // `pos=="prep"/"prep_phrase"` in the whole file. No curated postposition exception list built
            // this round either, the same "cannot confidently separate a genuine postposition from a real
            // competing sense without native fluency" reasoning Turkish's own round documents.
            //
            // **Calibration ratios checked directly, including the low-n adjective one, before trusting them
            // - not dismissed as "probably fine" just because none crossed the guide's own numeric outlier
            // threshold**: noun 0.0893 (n=26,669), verb 0.4712 (n=6,685), adjective 0.0972 (n=56, the
            // smallest sample of any ratio this project has calibrated). All three are lower than most other
            // languages' own ratios, but pulling the real top/bottom pairs directly (per the Guide's own
            // instruction, applied here even though no threshold was technically crossed) showed genuine,
            // unremarkable Azerbaijani morphology - possessive/predicative suffix chains ("var"->"vardır"/
            // "varsan"/"varam") and real intensive-reduplication forms ("yaşıl"/"green"->"yamyaşıl"/"very
            // green", "ağ"/"white"->"ağappaq"/"very white", a genuine Turkic morphological process) - not any
            // repeat of Russian's own corruption pattern or a new one. The low ratios reflect Azerbaijani's
            // own rich agglutinative suffixing spreading a lemma's frequency mass across many individually
            // rarer forms, a real property of the language, confirmed rather than assumed.
            //
            // **Net result**: `dict.tsv` 117,643 initial rows -> 651,702 after Wortfamilien completion
            // (+534,059: 8,086 lemmas tagged, 34,630 forms linked, 534,059 generated). Proper nouns: 666
            // tagged, 7 unmatched, 86 collision-skipped. Bare-noun safety check: 0. `bigram.tsv`: 509,198
            // rows (>=10 cutoff) from 1,970,071 raw. Quality gate: 0 duplicates/non-positive/orphaned-lemma/
            // bare-NOUN - PASS.
            //
            // `hints.tsv`/`diacritics.tsv` - genuinely meaningful here, unlike the Cyrillic packs, but with a
            // real structural twist confirmed directly before writing either: every one of Azerbaijani's own
            // seven diacritic-pair letters (ç/ə/ğ/ı/ö/ş/ü) already has its OWN dedicated primary key on
            // `AzerbaijaniLayout` (unlike German/Turkish, where the diacritic sits on the base letter's own
            // AltGr hint) - so `diacritics.tsv` (c/ç, e/ə, g/ğ, i/ı, o/ö, s/ş, u/ü - six pairs identical to
            // Turkish's own table, "e"/"ə" the one Azerbaijani-specific addition) is purely about typed-
            // without-diacritic autocorrect RECOVERY, not about AltGr key access. `hints.tsv` therefore reuses
            // the ten language-neutral math/typography assignments every other Latin-script pack shares
            // (b=*, d=°, f=ƒ, h=#, m=-, n=+, p=π, q=@, v=/, x=×) plus a first-draft, explicitly-flagged UX
            // set for the remaining free keys (t=₼ the manat currency sign, g=«/r=» quotation marks, y=—,
            // z=…) - a genuine judgement call the Guide's own step 5 says to draft but flag for native review,
            // not a fact to trust the way the diacritic mapping can be. `abbreviations.tsv`: a hand-drafted,
            // explicitly-modest 13-entry list (dr./prof./dos./akad./məs./bx./s./tel./küç./ş./v.s./e.ə./m.ö.).
            //
            // `AzerbaijaniRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true (like Turkish),
            // `timeSuggestionWord`=null, `bundledConfusablesBlacklist`=empty - `confusables_scan.py` gained a
            // new `"azerbaijani"` row layout (matching `AzerbaijaniLayout.kt`'s own `TOP_ROW`/`MIDDLE_ROW`/
            // `THIRD_ROW` exactly) and found 4,409 candidate pairs, overwhelmingly short 2-letter tokens
            // risking autocorrect into a common short conjunction/suffix-word (və/ci/bu/də/cü/il/cı/ən/cu/öz)
            // - left deliberately uncurated for the usual no-native-fluency reason. New tests:
            // `LanguageRulesTest` gained an "Azerbaijani resolves to AzerbaijaniRules" case plus its own
            // mirroring test block; `CasingRulesTest` gained an "Azerbaijani resolves to TurkishCasingRules
            // too" case. `language_profiles.tsv` gained a real 200-ngram Azerbaijani profile.
            //
            // **Capitalisation-rule applicability (Guide step 8)**: Azerbaijani does NOT capitalise common
            // nouns like German - structurally guaranteed the same way as every other non-German language.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been
            // reviewed by anyone who actually speaks Azerbaijani, and its own Wiktionary source is the
            // English-coverage fallback (thinner than a native-sourced pack by design, though structurally
            // richer than its own file size alone suggested) - expect this one to need more follow-up
            // curation than Russian's own native-sourced round. `hints.tsv`'s own currency/punctuation
            // choices are a first draft flagged for native review, not a verified fact like the diacritic
            // table. Not device-confirmed either.
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 18229 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). No cycles in this pack.
            //
            // `dictionaries/az/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 78,
            quality = 50,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.UZBEK,
            // D-450-followup: last of the four §441 keyboard-layout-only languages to get a real dictionary.
            // Needs no new keyboard code at all - Uzbek's own real standard is Latin-QWERTY-compatible
            // (confirmed during the layout-only round), so this pack uses `LayoutKind.LATIN_QWERTY` like
            // most Latin-script languages here.
            //
            // The entire `uzwiki-latest-pages-articles.xml.bz2` (309,775,381 bytes, live-verified, a small
            // dump similar to Azerbaijani's own) was processed: 359,331 pages (matching `uz.wikipedia.org`'s
            // own live `siteinfo` "articles" count, 359,635, almost exactly), 49,202,207 tokens, 1,555,474
            // distinct words. RAM was not a constraint at this scale (Serbian's own original settings reused:
            // 5 workers, 4M/8M triggers).
            //
            // **A real, structural finding checked directly before writing the extractor, not assumed from
            // the task description alone: Uzbek's modifier-letter apostrophe ("oʻ"/"gʻ") is not one character
            // in real text but FIVE, used interchangeably** - counted directly in a 50MB sample of this very
            // dump: U+02BB MODIFIER LETTER TURNED COMMA (231,133, the correct Unicode character), plain ASCII
            // U+0027 apostrophe (211,260, the single most common in practice), U+02BC MODIFIER LETTER
            // APOSTROPHE (30,841), U+2018/U+2019 curly quotes (5,653/3,199). Two genuinely different real
            // orthographic phenomena are tangled together here, confirmed by direct inspection of real
            // Wiktionary headwords: U+02BB and its variants mark the "oʻ"/"gʻ" letter pair itself (og'ir/
            // ogʻir/og'ir - all the same real word, "heavy"), while U+02BC and its variants mark an UNRELATED
            // glottal stop in Arabic/Persian loanwords after other consonants (sanʼat/san'at - "art"). Left
            // unhandled, the same real word would fragment across up to five different spellings, wrecking
            // frequency ranking. `normalize_apostrophes()` (shared verbatim between `extract_wiki_dump.py`
            // and `extract_wiktionary.py`) resolves every variant contextually: immediately after "o"/"g" it
            // becomes the canonical U+02BB, elsewhere it becomes U+02BC - a deliberate, documented judgement
            // call (real word-internal apostrophe usage is common enough here, confirmed above, that this is
            // the right default; residual quotation-mark contamination is diluted across a huge corpus and
            // filtered by the existing frequency-threshold/noise-review step like any other extraction
            // noise). No dotted/dotless-I casing quirk (Uzbek's Latin alphabet has only plain "i").
            //
            // **No native Wiktionary edition** (confirmed 404) - used the English-coverage fallback
            // (1,860,421 bytes) - **the THINNEST Wiktionary source of any language pack this project has
            // built** (4,465 total entries: 2,134 nouns, 172 verbs, 441 adjectives, 16 prepositions, 346
            // proper nouns - well under even Ukrainian's own already-thin 27.9MB fallback). Explicitly
            // flagged here as the thinnest data foundation of any pack this project has shipped. One genuine
            // positive finding, unlike Turkish's/Azerbaijani's own postpositional gap: this source carries a
            // small, clean `postp` tag (16 words, no competing-sense ambiguity found) - mapped to
            // `PREPOSITION` in `merge_dict.py`'s own `POS_MAP` alongside `prep`/`prep_phrase`, no exception-
            // list judgement call needed. Also: `EXCLUDE_FORM_TAGS` deliberately OMITS
            // `"error-unrecognized-form"` here - a real sample ("uy"/"house") showed forms tagged with it
            // (`"uydek"`/"like a house") that are genuine valid words, not parser noise, the same
            // genuinely-different-meaning-per-source situation `dictionaries/sh/extract_wiktionary.py`'s own
            // module docstring already documents for a different source.
            //
            // **A genuinely surprising calibration ratio, verified real rather than assumed a bug - the
            // Guide's own mandatory sanity check earning its keep again, this time confirming rather than
            // fixing**: the verb ratio came back 26.0x (n=1,101, a substantial sample, not a small-n fluke).
            // Pulling the real top pairs directly showed a clear, consistent, systemic pattern across dozens
            // of different verbs, not one bad word: Uzbek's own "-moq" infinitive citation form is a rare,
            // formal dictionary form barely used in real running text, while its own conjugated/converb forms
            // dominate real prose - `boʻlmoq`("to be", freq 46) vastly outranked by `boʻlgan`("having been",
            // freq 168,686), `kirmoq`("to enter", freq 2) by `kiradi`("enters", freq 68,204), and more,
            // consistently in the same direction. The EXACT same shape this project's own Greek pack already
            // documents (that language's own citation-form convention is also grammatically rarer in real
            // prose than the forms being generated) - a genuine, verified property of the language's own
            // register conventions, not a bug, confirmed by direct inspection rather than dismissed. Noun
            // 0.0696 (n=8,452) and adjective 0.0195 (n=47) both stayed low but unremarkable, consistent with
            // Azerbaijani's own similarly rich-agglutination-driven low ratios.
            //
            // **Net result**: `dict.tsv` 102,548 initial rows -> 215,306 after Wortfamilien completion
            // (+112,758: 2,593 lemmas tagged, 9,637 forms linked, 112,758 generated). Proper nouns: 324
            // tagged, 5 unmatched, 17 collision-skipped. Bare-noun safety check: 0. `bigram.tsv`: 410,666 rows
            // (>=10 cutoff) from 1,648,280 raw. Quality gate: 0 duplicates/non-positive/orphaned-lemma/
            // bare-NOUN - PASS.
            //
            // **A real architectural finding about `diacritics.tsv`, checked before shipping a non-functional
            // file rather than assumed to "just work like German's ä"**: `DiacriticTable.parse()` requires
            // every variant to be exactly ONE character (`variants.filter { it.length == 1 }`) - Uzbek's own
            // "oʻ"/"gʻ" is a two-character digraph (base letter + U+02BB modifier), not a single precomposed
            // accented letter, so a `diacritics.tsv` entry for it would be silently filtered to an empty
            // variant list and dropped entirely, a non-functional file that would misleadingly look complete.
            // **No `diacritics.tsv` shipped for this reason** - the typed-without-diacritic autocorrect-
            // RECOVERY mechanism genuinely cannot represent this case with the existing data format. `hints.tsv`
            // DOES work correctly for the long-press TYPING side, verified directly against
            // `AlternativeScript.extendsWord()` before trusting it: `o=oʻ`/`g=gʻ` (both characters count as
            // Unicode letters, neither in `LATIN_SYMBOL_LETTERS`, neither Greek-script, so `commitLongPressSymbol`
            // correctly routes through `appendLongPressLetter` and appends the full two-character sequence into
            // the composing word) plus the ten language-neutral math/typography assignments every Latin-script
            // pack shares (b=*, d=°, f=ƒ, h=#, m=-, n=+, p=π, q=@, v=/, x=×). `abbreviations.tsv`: a hand-
            // drafted, explicitly-modest 11-entry list (mas./prof./dots./akad./va b./va h.k./tel./koʻch./sh./
            // y./a.).
            //
            // `UzbekRules` (`LanguageRulesRegistry`): `decimalCommaGluesDigits`=true, `timeSuggestionWord`=null,
            // `bundledConfusablesBlacklist`=empty - `confusables_scan.py`'s plain `"qwerty"` layout (no new
            // geometry needed) found 1,693 candidate pairs, overwhelmingly short 3-4-letter tokens risking
            // autocorrect into a common everyday word (bir/yil/deb/katta/kishi) - left deliberately uncurated
            // for the usual no-native-fluency reason. New tests: `LanguageRulesTest` gained a "Uzbek resolves
            // to UzbekRules" case plus its own mirroring test block. `language_profiles.tsv` gained a real
            // 200-ngram Uzbek profile.
            //
            // **Capitalisation-rule applicability (Guide step 8)**: Uzbek does NOT capitalise common nouns
            // like German - structurally guaranteed the same way as every other non-German language.
            //
            // **Honesty gate (step 11) - deliberately NOT claimed satisfied**: this pack has not been
            // reviewed by anyone who actually speaks Uzbek, its own Wiktionary source is the thinnest of any
            // pack this project has built, and its own `diacritics.tsv` gap (a real architectural limitation,
            // not an oversight) means typed-without-diacritic "oʻ"/"gʻ" recovery does not work the way it
            // does for German's ä/ö/ü - expect this pack to need the most follow-up curation of the whole
            // D-450-followup round. Not device-confirmed either. **This closes the four-language
            // Russian/Ukrainian/Azerbaijani/Uzbek D-450-followup round.**
            //
            // D-468 (§484, v1.2.44): lemma-column structural repair, same mechanism as D-467/§482 above for
            // German - see there for the method, and AdaptKey-Progress.md's own D-468 entry for why cycle
            // direction could not be decided here the way it was for German: this pack's own Wiktionary
            // extraction gives an inflected form its own headword row too, so a cycle's two directions end up
            // equally "attested" by construction, proven rather than assumed - the same check that settled
            // German's 27 pairs by hand cannot discriminate here.
            //
            // 380 rows changed (chains flattened onto their deepest root, cycles resolved or dropped as
            // above). No cycles in this pack.
            //
            // `dictionaries/uz/version.txt` 1 -> 2, pack rebuilt and verified byte-identical after unzip,
            // `LanguagePackCatalog` version 1 -> 2. Data-only; no Kotlin touched.
            // D-513 (Alt-Belegungs-Reform section 7.5): hints.tsv rewritten as a union-merge delta - the stale German-derived symbols (b=* c=÷ d=° l=~/ñ m=- n=+ v=/, fr w=è) dropped, every language's own letters kept verbatim. version.txt 2 -> 3, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 2 -> 3.
            // D-605 (Alt assignment follow-up): the stale German-derived base copy f=ƒ dropped from the delta - f now releases the base's * with the ƒ as its code-side left corner. version.txt 3 -> 4, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version 3 -> 4.
            // D-688: word families (`forms.tsv`, data level 2), repaired base-form links and revised frequencies; the word pairs are
            // cleaned. All packs were published together as version 74, above every test pack. Numbers: `dictionary-word-forms.md`.
            // D-696: common words that were missing, see `dictionary-gaps-languages.md`.
            // D-708: remains of Wikipedia pages removed, see `AdaptKey-Dictionary.md`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 78,
            quality = 50,
            dataLevel = LanguagePackDataLevel.EMOJI
        ),
        Entry(
            Language.SLOVENIAN,
            // D-704: words, forms and frequencies from the reference lexicon Sloleks 3.1, pairs from Wikipedia, see `dictionaries/sl/`.
            // D-711: noise, categories, confusables, word pairs and everyday words, see `AdaptKey-Dictionary.md`.
            version = 2,
            quality = 63,
            dataLevel = LanguagePackDataLevel.EMOJI
        )
    )
    
    /**
     * D-598: the bundled English dictionary's quality indicator - the `en` column sum of
     * `dictionaries/quality_ledger.tsv`. English has no [Entry] (never a hosted pack, never
     * installable), so this constant is its compiled-in copy of the score, pinned by
     * `PackQualityLedgerTest` to exactly the ledger column like every [Entry.quality]; a booking in
     * an EN data round bumps ledger and this constant in the same commit. D-584: the EN bigram
     * hygiene refresh booked Q11, 18 -> 21. D-591: the EN colloquial register floors (M11/D-591)
     * booked Q12, 21 -> 26. D-592: the M12 booking audit retro-booked Q13 - D-513 phase E applied
     * the union-merge removals to the bundled hints asset itself, the D-597 archaeology (driven by
     * catalog-entry comments) had missed it - 26 -> 27. D-616.1: the plain-NOUN purge (Q18, the
     * plan `english-ledger-catch-up.md` round 1) booked 27 -> 31. D-616.3: the lemma-link repair
     * (Q03, round 3) booked 31 -> 35. D-616.4: the lemma-column structural repair (Q06, round 4)
     * booked 35 -> 37 - the class's procedure (lemma_check.py/lemma_repair.py over the whole
     * column) verified a no-op (0 self-links/0 cycles/0 chains, repair dry run 0 changes: D-468
     * had already flattened the bundled EN's chains in September, and round 3 introduced no
     * structural defects), booked per the ledger's own procedure-counts rule. (The plan's stale
     * "36 -> 38" arithmetic predates D-616.2's n-decision, which books nothing.) D-616.5: the
     * paradigm completion (Q04, round 5) booked 37 -> 42 - the D-422 mint's own calibrated
     * ratios reproduced exactly on today's data (0.407/0.484/0.067), the census sliced the
     * 1,436 residual mint candidates down to the 333 that hang off unlinked 3-column lemmas
     * (the confirmed complete-existing-lemmas-only scope; the 1,103 form-of-form candidates
     * would re-chain the column round 4 just verified flat), and the word-by-word review
     * minted 76 genuine forms (59 noun plurals incl. 17 acronym plurals, 9 real verb forms,
     * 8 standard comparatives) while 247 stayed skipped in documented classes (D-568's
     * function-word re-mint band, non-words, D-570 reversals united/commons, 4 would-be veto
     * victims, 10 confusables conflicts led by mane->mans, PROMs/OOPs casing traps). Shown on
     * the packs screen's built-in row next to
     * `de.froehlichmedia.adaptkey.dictionary.DictionaryLoader.BUNDLED_DICTIONARY_VERSION` as
     * `v6 · Q42` - the user call (2026-11-28 device round) asked for both values on the built-in
     * row, not only on installable packs. D-688: 42 -> 52, the form layer (Q20) and the calibrated frequencies (Q25).
     * D-696: 52 -> 55, vocabulary growth by frequency from a second corpus (Q23).
     * D-707: 55 -> 64, classes that were checked and found good count as well (Q17, Q19, Q21).
     */
    const val BUNDLED_ENGLISH_QUALITY = 64
    
    /**
     * D-593: the catalog entry for [language], or null when the language has no hosted pack
     * ([ENTRIES] deliberately does not list every [Language] - see the class KDoc). The one lookup the
     * space-bar update marker's own predicate needs, kept next to the data so a caller cannot invent a
     * second, differing notion of "this language has a pack".
     */
    fun entryFor(language: Language): Entry? = ENTRIES.firstOrNull { it.language == language }
    
    /**
     * D-593: whether the space bar of the currently active [language] should show the update marker -
     * the *exact* predicate `LanguagePacksActivity.buildRow()` already draws its per-row
     * "update available" hint from, mirrored here so the keyboard's marker and the settings screen can
     * never disagree about what an update is. Deliberately pure (the caller reads the store), so the
     * D-334 semantics travel with it:
     *
     * - the language must actually be installed (a pack the user never installed has nothing to update),
     * - the catalog entry's own [Entry.version] must be strictly newer than the installed version,
     * - and the hint must not be D-334-suppressed: [suppressedCatalogVersion] at or past the catalog's
     *   own version means the user already attempted this very update and the hosted archive turned out
     *   stale - the marker must not claim an update that is not there to install.
     *
     * A language with no catalog entry at all (English, which is bundled and never listed, or any
     * community-imported language without hosting) has nothing recognisable to update, so it never
     * marks.
     *
     * @param language the active input language
     * @param isInstalled whether [language]'s pack is installed (English is never - it is bundled)
     * @param installedVersion the version [de.froehlichmedia.adaptkey.language.InstalledLanguagesStore]
     *        recorded for [language]'s install
     * @param suppressedCatalogVersion the D-334 dismissal recorded for [language], 0 when none
     * @param installedDataLevel D-688: the data level recorded for the install. A lower one than the catalog's is an
     *        update of its own, even with an equal version: an older app imported the pack and skipped a part of it
     * @param suppressedCatalogDataLevel D-688: the data level that belongs to the dismissal
     * @return whether the update marker belongs on this language's space bar
     */
    fun updateAvailableFor(
        language: Language,
        isInstalled: Boolean,
        installedVersion: Int,
        suppressedCatalogVersion: Int,
        installedDataLevel: Int = LanguagePackDataLevel.BASIC,
        suppressedCatalogDataLevel: Int = LanguagePackDataLevel.BASIC
    ): Boolean {
        val entry = entryFor(language) ?: return false
        return isInstalled && isUpdate(
            entry, installedVersion, suppressedCatalogVersion, installedDataLevel, suppressedCatalogDataLevel
        )
    }
    
    /** The comparison behind [updateAvailableFor], for an entry of any origin. */
    internal fun isUpdate(
        entry: Entry,
        installedVersion: Int,
        suppressedCatalogVersion: Int,
        installedDataLevel: Int,
        suppressedCatalogDataLevel: Int
    ): Boolean {
        val behind = installedVersion < entry.version || installedDataLevel < entry.dataLevel
        val dismissed = suppressedCatalogVersion >= entry.version && suppressedCatalogDataLevel >= entry.dataLevel
        return behind && !dismissed
    }
}
