#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
"""D-703 (Multilingual Emoji Search): builds the `emoji.tsv` of every language from Unicode CLDR and the hand-made lists.

Usage:
    python build_emoji.py              # all languages
    python build_emoji.py de en        # only these

Input per language, the last two optional:
    CLDR `common/annotations` and `common/annotationsDerived` at the fixed tag below, cached in scratchpad/cldr/ (not committed)
    dictionaries/<code>/emoji_extra.tsv   `word<TAB>emoji[ emoji ...]` adds a search term, a leading `-` removes one
    dictionaries/<code>/emoji_chips.tsv   `word<TAB>emoji`, the chip words of D-682

Output: dictionaries/<code>/emoji.tsv, for English app/src/main/assets/en/emoji.tsv. The format is described in the plan
`multilingual-emoji-search.md`, section 3.
"""

import html
import re
import sys
import unicodedata
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DATASET = ROOT / "app/src/main/assets/emoji_dataset.tsv"
TAG = "release-49-1"
CLDR = "https://raw.githubusercontent.com/unicode-org/cldr/" + TAG + "/common/{folder}/{name}.xml"
CACHE = ROOT / "scratchpad/cldr" / TAG
CLDR_NAMES = {"nb": "no", "tl": "fil"}
CODES = ("en de el fr es pt it nl pl tr sv nb da fi cs sk hu ro hr bs sl sr et lv lt id ms sw tl ru uk az uz").split()
HEADER = ("#emoji\t1\n# Unicode CLDR 49.1, © 1991-2026 Unicode, Inc., Unicode License v3 (https://www.unicode.org/license.txt); "
          "changed and extended by AdaptKey\n")

ANNOTATION = re.compile(r'<annotation cp="([^"]+)"([^>]*)>([^<]*)</annotation>')
TERRITORY = re.compile(r'<territory type="([A-Z]{2})">([^<]*)</territory>')
TONES = re.compile("[\U0001F3FB-\U0001F3FF]")
LOOKALIKES = {"sr": str.maketrans("aeojtAEOJT", "аеојтАЕОЈТ"), "uk": str.maketrans("iI", "іІ")}
DANISH_REGIONS = {"gbeng": "England", "gbsct": "Skotland", "gbwls": "Wales"}


def plain(emoji):
    """Without U+FE0F, as CLDR writes its emoji."""
    return emoji.replace("\ufe0f", "")


def family(emoji):
    """The key all skin tones of an emoji share."""
    return TONES.sub("", plain(emoji))


def base_emoji():
    """Family -> the emoji without a skin tone, in dataset order. A family that exists only with tones is left out."""
    bases = {}
    for line in DATASET.read_text(encoding="utf-8").splitlines():
        emoji = line.split("\t")[1]
        if not TONES.search(emoji):
            bases.setdefault(family(emoji), emoji)
    return bases


def cldr(folder, name):
    prefix = {"annotations": "annotations-", "annotationsDerived": "annotationsDerived-", "main": "main-"}[folder]
    cached = CACHE / f"{prefix}{name}.xml"
    if not cached.exists():
        cached.parent.mkdir(parents=True, exist_ok=True)
        with urllib.request.urlopen(CLDR.format(folder=folder, name=name), timeout=120) as answer:
            cached.write_bytes(answer.read())
    return cached.read_text(encoding="utf-8")


def repair(text, code):
    """Replaces Latin letters that look like Cyrillic ones inside Cyrillic words."""
    if code not in LOOKALIKES:
        return text

    def word(match):
        letters = match.group()
        return letters.translate(LOOKALIKES[code]) if re.search("[\u0400-\u04FF]", letters) else letters

    return re.sub(r"[^\W\d_]+", word, text)


def annotations(code):
    """Plain emoji -> terms, the short name first. The hand-made annotations win over the derived ones."""
    names, keywords = {}, {}
    for folder in ("annotationsDerived", "annotations"):
        for emoji, attributes, value in ANNOTATION.findall(cldr(folder, CLDR_NAMES.get(code, code))):
            emoji, value = plain(html.unescape(emoji)), repair(html.unescape(value).strip(), code)
            if 'type="tts"' in attributes:
                names[emoji] = value
            else:
                keywords[emoji] = [term.strip() for term in value.split("|")]
    return {emoji: [names[emoji]] * (emoji in names) + keywords.get(emoji, []) for emoji in names.keys() | keywords.keys()}


def fill_gaps(terms, bases, code):
    """The entries CLDR lacks: the keys # * 10 in four languages and the Danish flags."""
    one = terms.get(plain("1️⃣"))
    for emoji, sign in (("#️⃣", "#"), ("*️⃣", "*"), ("🔟", "10")):
        if plain(emoji) not in terms and one:
            terms[plain(emoji)] = [re.sub(r"\b1\b", sign, term) for term in one if term == "keycap" or re.search(r"\b1\b", term)]
    if code == "da":
        territories = {key: html.unescape(name) for key, name in TERRITORY.findall(cldr("main", "da"))}
        for emoji in bases:
            if emoji in terms:
                continue
            points = [ord(sign) for sign in emoji]
            if len(points) == 2 and all(0x1F1E6 <= point <= 0x1F1FF for point in points):
                name = territories["".join(chr(point - 0x1F1E6 + ord("A")) for point in points)]
            else:
                name = DANISH_REGIONS.get("".join(chr(point - 0xE0000) for point in points[1:-1]))
            if name:
                terms[emoji] = [f"flag: {name}", "flag"]


def table(path):
    """The entries of a hand-made list: word, emoji field."""
    if not path.exists():
        return []
    lines = [line for line in path.read_text(encoding="utf-8").splitlines() if line.strip() and not line.startswith("#")]
    for line in lines:
        if line.count("\t") != 1:
            sys.exit(f"{path}: expected one tab in {line!r}")
    return [tuple(part.strip() for part in line.split("\t")) for line in lines]


def lower(text):
    return unicodedata.normalize("NFC", text.lower())


def build(code, bases):
    folder = ROOT / "dictionaries" / code
    known = annotations(code)
    fill_gaps(known, bases, code)
    terms = {key: list(dict.fromkeys(lower(term) for term in known.get(plain(emoji), []) if term)) for key, emoji in bases.items()}
    for word, field in table(folder / "emoji_extra.tsv"):
        removed, word = word.startswith("-") and len(word) > 1, lower(word)
        for emoji in field.split():
            entry = terms.get(family(emoji))
            if entry is None:
                sys.exit(f"{code}: {word}: {emoji} is not in the dataset")
            if not removed:
                if word not in entry:
                    entry.append(word)
            elif word[1:] in entry:
                entry.remove(word[1:])
            else:
                sys.exit(f"{code}: {word[1:]} is no term of {emoji}")
    missing = [bases[key] for key, entry in terms.items() if not entry]
    if missing:
        sys.exit(f"{code}: no terms for {' '.join(missing)}")
    chips = {}
    for word, emoji in table(folder / "emoji_chips.tsv"):
        word = lower(word)
        if word in chips or " " in word or family(emoji) not in bases:
            sys.exit(f"{code}: chip word {word!r} is given twice, is not one word, or its emoji is unknown")
        chips[word] = bases[family(emoji)]
    target = ROOT / "app/src/main/assets/en/emoji.tsv" if code == "en" else folder / "emoji.tsv"
    text = HEADER + "".join(f"S\t{bases[key]}\t{'|'.join(entry)}\n" for key, entry in terms.items())
    text += "".join(f"C\t{word}\t{emoji}\n" for word, emoji in sorted(chips.items()))
    target.write_bytes(text.encode("utf-8"))
    print(f"{code}: {len(terms)} emoji, {sum(map(len, terms.values()))} terms, {len(chips)} chip words, {len(text.encode()) / 1000:.0f} kB")


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    chosen = sys.argv[1:] or CODES
    if set(chosen) - set(CODES):
        sys.exit(f"unknown language: {' '.join(sorted(set(chosen) - set(CODES)))}")
    all_bases = base_emoji()
    for language in chosen:
        build(language, all_bases)
