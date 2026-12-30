# Shared quality-gate check (Language Contribution Guide §8): verifies a finished dict.tsv against the
# four checks every language pack in this project confirms before publishing - 0 duplicates (case-
# insensitive), 0 non-positive frequencies, 0 orphaned lemma links, 0 bare-NOUN rows. Usage:
#   python ../quality_gate.py dict.tsv [--capitalises-nouns] [--lang en]
#
# D-464: the bare-NOUN check is language-dependent and must be switched off for a language that
# capitalises its common nouns. It encodes D-441's convention for languages that do NOT: there, a common
# noun is tagged NOUN,OTHER so CapitalisationEngine's own isNounOnly falls through to §6 rule 5 instead of
# force-capitalising it, and a bare NOUN would be a real tagging bug. For German the exact opposite holds -
# a bare NOUN is precisely what drives its automatic capitalisation - so running the gate unflagged against
# dictionaries/de/dict.tsv reported FAIL with 108,779 "violations", every one of them correct. Pass
# --capitalises-nouns for German (and any future language sharing that orthography, e.g. Luxembourgish);
# leave it off for every other language, where the check is genuinely right.
#
# D-575 (--lang en, the english-dictionary-quality plan's M9 gate extension): for English the gate adds
# two checks on top of the base four (mutually exclusive with --capitalises-nouns, which English never
# takes):
#   - KNOWN-ARTEFACT DENYLIST: the headline rows of every English data round (D-567's veto blockers
#     mut/Dur/muts, D-568's function-word flexion artefacts ands/withs/thats/..., D-569's German
#     leakage eine/ist/dir/..., D-570's force-cap-only class United/Gulf/Bureau/... and its person
#     tops John/York/Los/Angeles) must stay gone - re-introducing any of them fails the gate.
#   - APOSTROPHE COVERAGE: the core contraction forms (D-571's fixed documented rank list, floor
#     frequencies >= 1000) must be present - D-544 made the apostrophe a word character and the
#     dictionary has to feed it.
#
# D-581 (the dictionary-quality-next-level plan's M1 gate extension): the markup-artefact class that
# D-575's EN-only denylist could not see is now anchored language-neutrally, plus two checks every
# capitalisation language runs:
#   - TYPEABILITY (base check, always on): a surface containing a space, a parenthesis or U+00A0 can
#     never be typed (the space finalises the token) - DE's 333 genitive-splitter rows ("des Nord")
#     and any future equivalent fail the gate instead of silently occupying prefix buckets and
#     correction scans. The apostrophe is explicitly allowed (D-571/D-544).
#   - MARKUP-ARTEFACT DENYLIST (base check, always on, case-exact): the unambiguous entity/markup
#     tokens (nbsp family, dash/quote entities, deg/GT/Lt/Trade/Divide ...) fail the gate in EVERY
#     language. Tokens that are real words in some served language (EN copy/para/dagger/divide/shy/
#     trade/bull/times, amp + amping/amped as a real verb family) are deliberately NOT in this set -
#     each language's own sweep lists its genuine markup readings separately.
#   - LOWERCASE BARE-NOUN (under --capitalises-nouns): a common noun is capitalised in these
#     languages, so a lowercase surface carrying bare NOUN is a casing violation (D-581's "text" ->
#     "Text" class). Same flag-keying precedent as D-464's bare-NOUN check.
#   - GERMAN-ARTEFACT DENYLIST (under --capitalises-nouns, the capitalising languages today being
#     German): the markup tokens that are real English words (lt/amp/reg/copy/para/dagger) plus the
#     archaic rest aßt/buk/wob/gor. For the archaic four the D-206 blacklist mechanism itself was
#     superseded by the D-473-followup (archaic spellings should not exist in the dictionary at all),
#     so this denylist IS the modern "blacklist": removal + re-introduction fails the gate. D-584
#     adds `daß` on the same D-473-followup logic (the dict carries `dass`).
#
# D-584 (the plan's M4 gate extension): when a sibling `bigram.tsv` sits next to the dict.tsv under
# review, the gate also runs the BIGRAM HYGIENE (the Ziel-3 invariants of
# `dictionary-quality-next-level.md`, documented in Guide §7c's Q11 class):
#   - ORPHAN ROWS (must be 0): both sides must be known words of the dict under review, looked up
#     exactly the way the runtime looks them up (lower-cased; see InMemoryDictionaryStore, whose
#     unigram index is keyed entry.word.lowercase() and whose bundled bigram keys are
#     previousWord.lowercase()+sep+word.lowercase()). Unknown continuations are NOT silently dead -
#     store.nextWords() falls through to the raw successor and the suggestion bar shows the junk chip.
#   - NON-ALPHA KEYS (must be 0): a key is letters or apostrophes only - the plan's km²-class rule.
#     Real accented letters (é, ñ, á ...) pass; digits, symbols and whitespace fail.
#   - FOREIGN-LEAKAGE (must be 0): rows where NEITHER side is known in this language's dict but BOTH
#     sides are known in the other core vocabulary (de <-> en; resolved relative to this script,
#     skipped gracefully when the other dict is absent). A labeled subset of the orphan check - it
#     stays separate so a future loanword addition to one dict can never quietly re-admit the other
#     language's corpus pairs (M3 adds sorry/nice/ok-class loanwords; this check must not start
#     flagging `ok`-adjacent rows once `ok` is de-known, and it must still catch pairs like
#     `bar->from` even if `from` ever became a de entry).
#
# D-586 (the plan's M6 gate extension, the DE side of the EN D-573 zero): under --capitalises-nouns
# the gate runs the CONFUSABLES-ADJACENCY invariant - the repo's own confusables_scan over the QWERTZ
# grid - and requires ZERO pairs at or above the AGGRESSIVE auto threshold (0.70,
# AutocorrectAggressiveness; the strictest silent bar) outside the curated blacklist
# (GermanRules.bundledConfusablesBlacklist(), mirrored here as the literal set with
# LanguageRulesTest pinning the exact same set so the two cannot drift). A silent pair means: typing
# a real rare word could be silently rewritten into a high-frequency neighbour by EVERY
# aggressiveness level - the D-330 dein/sein false-positive class. The chip-only band below 0.70
# stays the documented, accepted residual (an unwanted chip is ignorable - S-01's philosophy), the
# same policy as the EN round. The threshold is read, not guessed: ceil(safeFreq/75) drops the ratio
# to <= 75 and the known-word-override score to <= log(75)/log(500) = 0.695 < 0.70.
#
# D-591 (the plan's M11 gate extension, the EN colloquial register floors, Q12's EN round): the
# register floors the D-585 procedure promised per language are promoted into the gate for EN -
# Guide §7d rule 6's named candidate. Each surface must hold its documented floor frequency,
# checked fold-insensitively (the runtime's own lookup semantics; the dict stores Wanna/OK/THX/
# PLs at their D-571/D-576-era surfaces, chat types the lowercase fold). Presence is covered too:
# a missing surface reads 0 and fails. The floors are the EN anchor bands of the round's census
# (well 18,471 rank 106 / now 10,526 / very 9,077 / just 5,846 / always 3,552), kept at de's
# D-583 figures where the same surface exists there (okay 10,000, OK 4,000). The Vorher/Nachher
# probe (scratchpad/d591_vorher_ranks.tsv / nachher) measured the visible movements: the ten
# missing abbreviation surfaces went rank 0 (junk-chip fallback) -> rank 1, `thx` 2 -> 1 (ahead
# of the fuzzy giant "the"), and the `realy` silent flip healed real -> really; `yall` surfaces
# y'all on the bar (rank <= 5; the Hall-class cost-1 substitution neighbours stay ahead of the
# INDEL-apostrophe surface - the documented residual, the D-571 dont->don't chip-first does not
# replicate inside the -all rhyme family).
#
# D-688 (Dictionary Word Forms): when a sibling `forms.tsv` sits next to the dict.tsv under review, the gate also checks the
# form layer (the format is documented in word_forms.py):
#   - FORMAT: the file reads without error; every pattern and bundle reference resolves.
#   - UNKNOWN FEATURES (must be 0): a feature is known when extract_forms.py or the language's forms_config.json names it.
#   - LEMMA LINKS (must be 0 open): repair_links.py must have nothing left to change. A deliberate deviation is listed in
#     `forms_exceptions.tsv` (word, lemma, reason).


import json
import sys
import os
import re
from collections import Counter

# D-575: known-artefact denylist (the headline removals of D-567/D-568/D-569/D-570).
KNOWN_ARTEFACTS = {
    # D-567 veto blockers
    "mut", "Dur", "muts",
    # D-568 function-word flexion artefacts
    "ands", "withs", "thats", "weres", "thises", "atting", "atted", "theying", "theyed",
    "buts", "theys", "afters", "whos", "betweens", "whiles", "whiling", "whiled", "woulds",
    "abouts", "abouting", "abouted", "unders", "hims", "thems", "befores", "coulds", "shes",
    "whats", "havings", "offing", "offed", "musts", "shoulds", "despites", "acrosses", "yous",
    "ables", "abling", "abled", "upping", "upped", "mights", "beyonds", "oughts", "bes",
    "besses", "thees", "theed", "ins", "Nots", "alongs", "Hading", "vias",
    # D-569 German leakage headlines
    "Eine", "ist", "Sich", "nach", "bei", "durch", "nicht", "dir", "Stadt", "sein", "Zeit",
    "Ende", "Dort", "wie", "aber", "alle",
    # D-711: pieces of cut contractions ("didn't") and formula code; they kept typing errors of every language from being corrected
    "sqrt", "rangle", "geq", "leq", "neq", "didn", "doesn", "wasn", "couldn", "wouldn", "aren", "weren", "hadn", "shouldn", "hasn", "isn",
    # D-570 force-cap-only class and person tops
    "United", "Gulf", "Bureau", "Testament", "Marvel", "Trinity", "Enigma", "Commons", "Isle",
    "Isles", "Milky", "John", "York", "Los", "Angeles", "Jr", "Sr", "Inc", "Ltd", "Bros",
}

# D-575: core contraction coverage floor (D-571's documented rank list, headline forms).
CONTRACTION_FLOOR = 1000
CORE_CONTRACTIONS = {
    "don't", "it's", "I'm", "didn't", "can't", "that's", "isn't", "won't", "I'll", "let's",
    "doesn't",
}

# D-591: the EN colloquial register floors (Q12's EN round; the EN anchor bands of the round's
# census, fold-insensitive like every runtime lookup). A surface below its floor - or absent,
# which reads 0 - fails the gate.
COLLOQUIAL_FLOORS = {
    "gonna": 10000, "wanna": 8000, "ok": 4000, "okay": 10000, "really": 10000,
    "yeah": 8000, "gotta": 6000, "kinda": 4000, "lol": 4000, "y'all": 6000,
    "btw": 3000, "idk": 3000, "fyi": 3000, "omg": 3000, "haha": 3000,
    "nope": 3000, "dunno": 3000, "c'mon": 3000, "thx": 3000, "pls": 3000, "imo": 3000,
    "brb": 2000, "ngl": 2000, "tbh": 2000, "asap": 2000,
}

# D-581: markup/entity tokens that are words in NO served language - base denylist, always on.
MARKUP_ARTEFACTS = {
    "nbsp", "nbsps", "NBSP", "thinsp", "ensp", "emsp", "zwnj", "zwj",
    "ndash", "mdash", "hellip", "quot", "apos", "laquo", "raquo",
    "ldquo", "rdquo", "lsquo", "rsquo", "sbquo", "bdquo",
    "middot", "middots", "deg", "degs", "GT", "Lt", "Trade", "Divide",
}

# D-581: German-language artefacts, checked under --capitalises-nouns (the capitalising languages
# today are German). lt/amp/reg/copy/para/dagger are genuine English words, so they cannot ride the
# neutral base list; the archaic four encode the D-473-followup policy (see header comment).
GERMAN_ARTEFACTS = {
    "lt", "amp", "reg", "copy", "para", "dagger",
    "aßt", "buk", "wob", "gor",
    "daß",
}


# D-584: the sibling bigram.tsv's hygiene. The lookups mirror the runtime (plain lowercase, see
# InMemoryDictionaryStore); the key rule is letters-or-apostrophes; the leakage check compares
# against the other core vocabulary (de <-> en) resolved relative to THIS script.
BIGRAM_OTHER_DICT = {
    False: os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "assets", "en", "dict.tsv"),
    True: os.path.join(os.path.dirname(os.path.abspath(__file__)), "de", "dict.tsv"),
}

# D-586: the German confusables invariant (capitalising languages). The layout is the German
# grid; the bar is AGGRESSIVE's auto threshold (the strictest silent bar); the curated
# blacklist mirrors GermanRules.bundledConfusablesBlacklist() exactly - LanguageRulesTest
# pins that Kotlin set to these same words, so the mirror cannot drift silently. D-610 adds
# alge/maa/beete: casing-repair renames (Alte/Maa/Beste) made them cost-1 neighbours of other
# real words - legit-word-vs-legit-word pairs, waived like the originals.
CONFUSABLES_LAYOUT = "qwertz"
CONFUSABLES_SILENT_BAR = 0.70  # AutocorrectAggressiveness.AGGRESSIVE.autoApplyThreshold
GERMAN_CONFUSABLES_BLACKLIST = {"sue", "ddr", "aks", "alge", "maa", "beete"}

# the scan lives next to this script; import it lazily by path so the gate keeps working
# from any working directory (the Guide calls it as `python ../quality_gate.py ...`)
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from confusables_scan import scan as confusables_scan_run  # noqa: E402


def confusables_checks(dict_path):
    """Returns (residual_pairs, total_pairs) for the German silent-class invariant.
    Membership is fold-based, like the runtime's own blacklist consultation."""
    findings = confusables_scan_run(dict_path, CONFUSABLES_LAYOUT, 1)
    blacklist = {b.casefold() for b in GERMAN_CONFUSABLES_BLACKLIST}
    silent = [f for f in findings if f[0] >= CONFUSABLES_SILENT_BAR]
    residual = [f for f in silent if f[1].casefold() not in blacklist]
    return residual, len(findings)



def forms_checks(dict_path, rows, forms_path=None):
    """Returns (lexeme count, format error, unknown features, links to repair), or None without a form layer."""
    folder = os.path.dirname(os.path.abspath(dict_path))
    forms_path = forms_path or os.path.join(folder, "forms.tsv")
    if not os.path.exists(forms_path):
        return None
    import extract_forms
    import word_forms
    try:
        forms = word_forms.read(forms_path)
    except ValueError as error:
        return 0, str(error), [], []
    known = set(extract_forms.ORDER) | set(extract_forms.TAG_MARKS.values()) | extract_forms.MORE_FEATURES | {"PLONLY", "*COMP"}
    config_path = os.path.join(folder, "forms_config.json")
    if os.path.exists(config_path):
        config = extract_forms.load_config(folder)
        known |= extract_forms.config_features(config)
    used = {feature for bundles in forms.bundles for b in bundles for feature in b.split(";")}
    used |= {feature for lexeme in forms.lexemes for feature in lexeme[3].split(";") if feature}
    open_links = []
    if os.path.exists(config_path) and config.get("repair_links", True):
        import repair_links
        plain = [[word, str(frequency), tags] + ([lemma] if lemma else []) for word, frequency, tags, lemma in
                 ((w, f, ",".join(sorted(pos)), lemma) for w, f, pos, lemma in rows)]
        after = repair_links.repaired(plain, forms, config, word_forms.exceptions(os.path.join(folder, "forms_exceptions.tsv")))
        open_links = [(old[0], (old + [""])[3], (new + [""])[3]) for old, new in zip(plain, after) if old[3:] != new[3:]]
    return len(forms.lexemes), None, sorted(used - known), open_links


def _bigram_key_ok(word):
    return all(ch.isalpha() or ch == "'" for ch in word)


def bigram_checks(dict_path, words_lower, lang_en):
    """Returns (orphans, non_alpha, leakage, row_count); checks run only when the sibling
    bigram.tsv exists next to the dict under review (Guide §7c, Q11)."""
    bigram_path = os.path.join(os.path.dirname(dict_path), "bigram.tsv")
    if not os.path.exists(bigram_path):
        return None, None, None, 0
    other_path = BIGRAM_OTHER_DICT[lang_en]
    other_words = set()
    if os.path.exists(other_path):
        with open(other_path, encoding="utf-8") as f:
            for line in f:
                parts = line.split("\t")
                if parts and parts[0]:
                    other_words.add(parts[0].lower())
    orphans, non_alpha, leakage = [], [], []
    rows = 0
    with open(bigram_path, encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n")
            if not line:
                continue
            parts = line.split("\t")
            if len(parts) != 3:
                continue
            rows += 1
            prev, nxt = parts[0].lower(), parts[1].lower()
            prev_known, next_known = prev in words_lower, nxt in words_lower
            if not prev_known or not next_known:
                orphans.append((parts[0], parts[1]))
                if not prev_known and not next_known and prev in other_words and nxt in other_words:
                    leakage.append((parts[0], parts[1]))
            if not _bigram_key_ok(prev) or not _bigram_key_ok(nxt):
                non_alpha.append((parts[0], parts[1]))
    return orphans, non_alpha, leakage, rows


def relic_rows(path, rows, lang_en):
    """D-708: words of page code and pieces of cut words, see relics.py. The language is the folder of the dictionary."""
    import relics
    code = "en" if lang_en else os.path.basename(os.path.dirname(os.path.abspath(path)))
    refused = set(relics.relics(code))
    # D-711: what core_round.py took out as noise.
    removed = os.path.join(os.path.dirname(os.path.abspath(path)), "core_removed.tsv")
    if os.path.exists(removed) and not lang_en:
        with open(removed, encoding="utf-8") as lines:
            refused |= {line.split("\t", 1)[0] for line in lines if not line.startswith("#")}
    return [row[0] for row in rows if row[0].lower() in refused], relics.kept_words(code)


def main(path, capitalises_nouns=False, lang_en=False):
    rows = []
    with open(path, encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n")
            if not line:
                continue
            parts = line.split("\t")
            word = parts[0]
            freq = int(parts[1])
            pos = set(parts[2].split(",")) if len(parts) > 2 and parts[2] else set()
            lemma = parts[3] if len(parts) > 3 else ""
            rows.append((word, freq, pos, lemma))

    lower_counts = Counter(w.lower() for w, _, _, _ in rows)
    dupes = {w: c for w, c in lower_counts.items() if c > 1}

    non_positive = [r for r in rows if r[1] <= 0]

    words_lower = {w.lower() for w, _, _, _ in rows}
    orphaned_lemma = [r for r in rows if r[3] and r[3].lower() not in words_lower]

    bare_noun = [] if capitalises_nouns else [r for r in rows if r[2] == {"NOUN"}]

    artefacts = [r for r in rows if lang_en and r[0] in KNOWN_ARTEFACTS]

    # D-581 base checks (language-neutral)
    # A form of a word is no artefact: Latvian "deg" (burns) belongs to "degt".
    relics_found, kept = relic_rows(path, rows, lang_en)
    markup_artefacts = [r for r in rows if r[0] in MARKUP_ARTEFACTS and not r[3] and r[0] not in kept]
    nontypable = [r for r in rows
                  if " " in r[0] or "(" in r[0] or ")" in r[0] or "\u00a0" in r[0]]
    # D-581 capitalisation-language checks (--capitalises-nouns)
    german_artefacts = [r for r in rows
                        if capitalises_nouns and r[0] in GERMAN_ARTEFACTS]
    lowercase_bare_noun = [r for r in rows
                           if capitalises_nouns and r[2] == {"NOUN"}
                           and r[0] and r[0][0].islower()]

    contraction_holes = []
    colloquial_holes = []
    if lang_en:
        by_lower = {w.lower(): f for w, f, _, _ in rows}
        contraction_holes = [
            c for c in CORE_CONTRACTIONS
            if by_lower.get(c.lower(), 0) < CONTRACTION_FLOOR
        ]
        colloquial_holes = [
            f"{c}({by_lower.get(c.lower(), 0)}<{floor})"
            for c, floor in COLLOQUIAL_FLOORS.items()
            if by_lower.get(c.lower(), 0) < floor
        ]

    # D-584: sibling-bigram hygiene (runs whenever bigram.tsv sits next to the dict under review)
    b_orphans, b_non_alpha, b_leakage, b_rows = bigram_checks(path, words_lower, lang_en)

    # D-586: the German confusables invariant (capitalising languages today = German)
    c_residual, c_total = (None, None)
    if capitalises_nouns:
        c_residual, c_total = confusables_checks(path)


    # D-688: the form layer (runs whenever forms.tsv sits next to the dict under review)
    forms_result = forms_checks(path, rows)
    forms_ok = forms_result is None or not any(forms_result[1:])

    print(f"Total rows: {len(rows)}")
    print(f"Case-insensitive duplicates (must be 0): {len(dupes)}")
    if dupes:
        print("  sample:", list(dupes.items())[:10])
    print(f"Non-positive frequencies (must be 0): {len(non_positive)}")
    if non_positive:
        print("  sample:", non_positive[:10])
    print(f"Orphaned lemma links (must be 0): {len(orphaned_lemma)}")
    if orphaned_lemma:
        print("  sample:", orphaned_lemma[:10])
    if capitalises_nouns:
        print("Bare-NOUN rows: check skipped (--capitalises-nouns)")
    else:
        print(f"Bare-NOUN rows (must be 0): {len(bare_noun)}")
        if bare_noun:
            print("  sample:", bare_noun[:10])
    if lang_en:
        print(f"Known-artefact rows (must be 0, D-575 denylist): {len(artefacts)}")
        if artefacts:
            print("  sample:", artefacts[:10])
        print(f"Contraction coverage holes (<{CONTRACTION_FLOOR}, D-575): "
              f"{len(contraction_holes)}")
        if contraction_holes:
            print("  sample:", contraction_holes[:10])
        print(f"Colloquial floor holes (below the documented floor, D-591): "
              f"{len(colloquial_holes)}")
        if colloquial_holes:
            print("  sample:", colloquial_holes[:10])
    print(f"Markup-artefact rows (must be 0, D-581 base denylist): {len(markup_artefacts)}")
    if markup_artefacts:
        print("  sample:", markup_artefacts[:10])
    print(f"Non-typable rows (must be 0, D-581 typeability): {len(nontypable)}")
    if nontypable:
        print("  sample:", nontypable[:10])
    print(f"Remains of Wikipedia pages (must be 0, D-708 relics.py): {len(relics_found)}")
    if relics_found:
        print("  sample:", relics_found[:10])
    if capitalises_nouns:
        print(f"German-artefact rows (must be 0, D-581 denylist): {len(german_artefacts)}")
        if german_artefacts:
            print("  sample:", german_artefacts[:10])
        print(f"Lowercase bare-NOUN rows (must be 0, D-581): {len(lowercase_bare_noun)}")
        if lowercase_bare_noun:
            print("  sample:", lowercase_bare_noun[:10])
    if b_orphans is not None:
        print(f"Bigram rows reviewed (D-584 sibling hygiene): {b_rows}")
        print(f"Bigram orphan rows (must be 0, D-584): {len(b_orphans)}")
        if b_orphans:
            print("  sample:", b_orphans[:10])
        print(f"Bigram non-alpha keys (must be 0, D-584 km²-class rule): {len(b_non_alpha)}")
        if b_non_alpha:
            print("  sample:", b_non_alpha[:10])
        print(f"Bigram foreign-leakage rows (must be 0, D-584 de<->en): {len(b_leakage)}")
        if b_leakage:
            print("  sample:", b_leakage[:10])
    if c_residual is not None:
        print(f"Confusable pairs reviewed ({CONFUSABLES_LAYOUT}, D-586): {c_total}")
        print(f"Silent confusable pairs outside the curated blacklist (must be 0, D-586): "
              f"{len(c_residual)}")
        if c_residual:
            for score, risky, rf, safe, sf in c_residual[:10]:
                print(f"  sample: {score:.3f} {risky}({rf}) -> {safe}({sf})")
    if forms_result is not None:
        f_lexemes, f_error, f_unknown, f_contradictions = forms_result
        print(f"Word families reviewed (D-688 form layer): {f_lexemes}")
        print(f"Form layer format: {f_error or 'OK'}")
        print(f"Unknown form features (must be 0, D-688): {len(f_unknown)}")
        if f_unknown:
            print("  sample:", f_unknown[:10])
        print(f"Lemma links to repair (must be 0, D-688 repair_links.py): {len(f_contradictions)}")
        if f_contradictions:
            print("  sample:", f_contradictions[:10])

    # D-711: most languages keep their raw pairs in the repository, build_pack.py leaves these rows out of the pack.
    import relics
    raw_pairs = not lang_en and os.path.basename(os.path.dirname(os.path.abspath(path))) not in relics.CLEAN_PAIRS
    if raw_pairs:
        print("Raw word pairs: the bigram rows above do not count here, build_pack.py removes them")

    ok = (not dupes and not non_positive and not orphaned_lemma and not bare_noun
          and not artefacts and not contraction_holes and not colloquial_holes
          and not markup_artefacts and not nontypable and not relics_found
          and not german_artefacts and not lowercase_bare_noun
          and (raw_pairs or not b_orphans and not b_non_alpha and not b_leakage)
          and not c_residual and forms_ok)
    print("QUALITY GATE:", "PASS" if ok else "FAIL")
    return 0 if ok else 1


if __name__ == "__main__":
    argv = list(sys.argv[1:])
    flags = {a for a in argv if a.startswith("--")}
    if "--lang" in flags:
        i = argv.index("--lang")
        if i + 1 >= len(argv):
            print("--lang requires a value (en)")
            sys.exit(2)
        argv.pop(i)  # the flag; the value is tolerated and currently only "en" exists
        lang_value = argv.pop(i) if i < len(argv) and not argv[i].startswith("--") else ""
        if lang_value.lower() not in ("", "en"):
            print(f"unsupported --lang value: {lang_value}")
            sys.exit(2)
    args = [a for a in argv if not a.startswith("--")]
    unknown = flags - {"--capitalises-nouns", "--lang"}
    if len(args) != 1 or unknown or ("--lang" in flags and "--capitalises-nouns" in flags):
        print("usage: python quality_gate.py dict.tsv [--capitalises-nouns] [--lang en]")
        if unknown:
            print("unknown option(s):", ", ".join(sorted(unknown)))
        sys.exit(2)
    lang_en = "--lang" in flags
    sys.exit(main(args[0], "--capitalises-nouns" in flags, lang_en))
