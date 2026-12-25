# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms, ledger class "link repair"): brings the `lemma` column of dict.tsv in line with forms.tsv.
#
#   python repair_links.py <code>            shows what would change
#   python repair_links.py <code> --write    changes the lemma column, nothing else
#
# A word gets the lemma of the most common word family it belongs to, provided that
#   - the family has exactly this form in exactly this casing, unmarked (no *RARE, *ARCH),
#   - the family's part of speech fits the word's tags,
#   - the lemma is itself a dictionary word. The dictionary has one row per word whatever its casing, so "französischen"
#     links to the row "Französisch".
# A word that is the lemma of its most common family gets no link: it is a base form. An existing link stays when the form
# layer knows it as a usual reading of the word; for the same reason as above, "Alte" may keep its link to "alt". Words the
# form layer does not know, and those in `forms_exceptions.tsv`, keep what they have. Parts of speech outside
# "link_pos" (determiners, pronouns) are not linked: this column drives autocorrect, and those short words are too close to
# each other there. Their families are in forms.tsv.

import sys

import word_forms
from extract_forms import load_config


def participle_verb(forms, word, words):
    """The verb a participle belongs to: "entwickelt" is an adjective of its own, but stays in the family of "entwickeln"."""
    for lexeme in forms.lexemes_of(word):
        lemma = forms.lemma(lexeme)
        if lexeme[2] == "V" and lemma.lower() != word.lower() and lemma.lower() in words and "*RARE" not in lexeme[3].split(";") \
                and any(b.startswith("PTCP") and "*" not in b for b in forms.cells(lexeme).get(word, ())):
            return words[lemma.lower()][0]
    return None


def plausible(forms, lexeme, word, tags, words):
    """A word without a real tag needs support: "heute" is a form of "heuen", but nothing else of that verb ever occurs."""
    if tags != {"OTHER"}:
        return True
    support = sum(words[s.lower()][1] for s in {forms.lemma(lexeme), *forms.cells(lexeme)}
                  if s != word and s.lower() in words and s.lower() != word.lower())
    return support * 10 >= words[word.lower()][1]


def best_lemma(forms, word, tags, allowed, words, min_share=0):
    """
    Returns (known, lemma or None): whether the form layer can judge the word, and its link. With `min_share`, a base form far rarer
    than the word itself is none: French "comme" is no form of the forgotten verb "commer".
    """
    if min_share:
        for lexeme in forms.lexemes_of(word):
            if forms.lemma(lexeme) == word and tags & set(allowed.get(lexeme[2], ())) and "*RARE" not in lexeme[3].split(";"):
                return True, participle_verb(forms, word, words) if lexeme[2] == "ADJ" else None
    for lexeme in forms.lexemes_of(word):
        bundles = forms.cells(lexeme).get(word)
        lemma = forms.lemma(lexeme)
        if not bundles and lemma != word:
            continue
        if not tags & set(allowed.get(lexeme[2], ())) or "*RARE" in lexeme[3].split(";"):
            continue
        if lemma == word:
            return True, participle_verb(forms, word, words) if lexeme[2] == "ADJ" else None
        # An imperative alone proves nothing: "schon", "fast" and "weil" are imperatives too.
        if all("*" in b or "IMP" in b.split(";") and "PL" not in b.split(";") for b in bundles) or not plausible(forms, lexeme, word, tags, words):
            continue
        if lemma.lower() in words:
            if words[lemma.lower()][1] < min_share * words[word.lower()][1]:
                continue
            return True, words[lemma.lower()][0]
        # The base form itself is missing: leave the word as it is, an old link may still tie its family together.
        return False, None
    return False, None


def confirmed(forms, word, lemma, words):
    """Whether the old link is a usual reading: in the word's own casing, or that of a family at least as common."""
    for lexeme in forms.lexemes_of(word):
        if forms.lemma(lexeme).lower() != lemma.lower() or "*RARE" in lexeme[3].split(";"):
            continue
        for surface, bundles in forms.cells(lexeme).items():
            if surface == word:
                return True
            if surface.lower() == word.lower() and not all("*" in b for b in bundles):
                if words[lemma.lower()][1] >= words[word.lower()][1]:
                    return True
    return False


def repaired(rows, forms, config, exceptions):
    """Returns the rows of a dict.tsv with the lemma column as it should be; everything else stays as it is."""
    while True:
        # Dropping the link of one word can make another one a base form, so this runs until nothing moves.
        after = repair_once(rows, forms, config, exceptions)
        if after == rows:
            return after
        rows = after


def repair_once(rows, forms, config, exceptions):
    allowed = {pos: tags for pos, tags in config["dictionary_tags"].items() if pos in config["link_pos"]}
    words = {row[0].lower(): (row[0], int(row[1])) for row in rows if len(row) > 1}
    kept = {word for word, _ in exceptions}
    link = {}
    for row in rows:
        old = row[3] if len(row) > 3 else ""
        if len(row) > 2 and row[0] not in kept:
            known, new = best_lemma(forms, row[0], set(row[2].split(",")), allowed, words,
                                    config.get("min_lemma_share", 0))
            if known and not (old and confirmed(forms, row[0], old, words)):
                old = new or ""
        if old:
            link[row[0].lower()] = old
    # Links must point at a base form in one step. "Beginnen" is linked to "Beginn" (its dative plural), but the row is the
    # infinitive too, and "begann" belongs to that: a word others are linked to keeps no link if it is a lemma itself.
    for target in {lemma.lower() for lemma in link.values()} & set(link):
        if any(forms.lemma(x).lower() == target and "*RARE" not in x[3].split(";") for x in forms.lexemes_of(target)) \
                and not participle_verb(forms, target, words):
            del link[target]
    result = []
    for row in rows:
        key = row[0].lower()
        target, seen = link.get(key, ""), {key}
        while target.lower() in link and target.lower() not in seen:
            seen.add(target.lower())
            target = link[target.lower()]
        result.append(row[:3] + ([target] if target and target.lower() != key else []))
    return result


def main(code, write):
    path = word_forms.dictionary_path(code)
    config = load_config(code)
    text = path.read_bytes().decode("utf-8")
    assert "\r" not in text
    rows = [line.split("\t") for line in text.split("\n") if line]
    after = repaired(rows, word_forms.read(path.with_name("forms.tsv")), config,
                     word_forms.exceptions(path.with_name("forms_exceptions.tsv")))
    changes = sorted(((int(old[1]), old[0], (old + [""])[3], (new + [""])[3])
                      for old, new in zip(rows, after) if old != new and old[3:] != new[3:]), reverse=True)
    groups = {"added": [], "changed": [], "removed": []}
    for _, word, old, new in changes:
        groups["added" if not old else "removed" if not new else "changed"].append(
            f"{word}→{new or '-'}" + (f" (was {old})" if old else ""))
    print({kind: len(entries) for kind, entries in groups.items()})
    for kind, entries in groups.items():
        print(f"\n{kind}: " + ", ".join(entries[:110]))
    if write:
        path.write_bytes(("\n".join("\t".join(row) for row in after) + "\n").encode("utf-8"))
        print("written")


if __name__ == "__main__":
    arguments = [a for a in sys.argv[1:] if not a.startswith("--")]
    if len(arguments) != 1 or set(sys.argv[1:]) - set(arguments) - {"--write"}:
        sys.exit("usage: python repair_links.py <code> [--write]")
    main(arguments[0], "--write" in sys.argv)
