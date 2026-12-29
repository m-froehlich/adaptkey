# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-704 (Slovenian Language Pack), D-705 (Croatian and Bosnian Words with C): word and pair counts from a complete Wikipedia dump.
#
#   python wiki_counts.py <code>      dumps/<code>/<code>wiki.xml.bz2 -> dumps/<code>/wiki_freq.tsv, dumps/<code>/wiki_bigram.tsv
#
# wiki_freq.tsv: word, count, how often it stood with a capital although no sentence began there. That tells names from words.
# A token with a letter that is not in the language's alphabet counts as foreign and ends a pair. The first scripts for Croatian and Bosnian
# searched for runs of known letters instead. Their list lacked the "c", so they cut "crkva" down to "rkva".

import bz2
import multiprocessing as mp
import re
import sys
import xml.etree.ElementTree as ET
from collections import Counter
from pathlib import Path

DUMPS = Path(__file__).resolve().parent / "dumps"
WORKERS = 5
MIN_PAIR = 3

# Slovenian has "ć" and "đ" only in names.
LATIN_SLAVIC = set("abcčćdđefghijklmnoprsštuvzž")
# The alphabet, and the words of a single letter.
LANGUAGES = {"sl": (LATIN_SLAVIC, set("aohkszv")), "hr": (LATIN_SLAVIC, set("aiuosk")), "bs": (LATIN_SLAVIC, set("aiuosk"))}
# Every run of letters is one token first, whatever the alphabet: cutting at an unexpected letter would invent words.
TOKEN = re.compile(r"[^\W\d_]+(?:-[^\W\d_]+)*|[^\w\s]|\d+")
SENTENCE_END = set(".!?:•*\"»«„“”()|=")

TEMPLATE = re.compile(r"\{\{[^{}]*\}\}")
TABLE = re.compile(r"\{\|[^{}]*?\|\}", re.DOTALL)
STEPS = [
    (re.compile(r"<ref[^>]*/>|<ref[^>]*>.*?</ref>", re.DOTALL | re.IGNORECASE), " "),
    (re.compile(r"<(math|gallery|code|timeline|syntaxhighlight)[^>]*>.*?</\1>", re.DOTALL | re.IGNORECASE), " "),
    (re.compile(r"<[^>]+>"), " "),
    (re.compile(r"\[\[(?:Kategorija|Category):[^\]]*\]\]", re.IGNORECASE), " "),
    (re.compile(r"\[\[(?:[^\[\]|]*\|)?([^\[\]|]*)\]\]"), r"\1"),
    (re.compile(r"\[https?://[^\s\]]+\s*([^\]]*)\]"), r"\1"),
    (re.compile(r"https?://\S+"), " "),
    (re.compile(r"'{2,5}"), ""),
    # Headings repeat on every page ("glej tudi", "zunanje povezave"), rows of tables are no sentences.
    (re.compile(r"^(=+.*=+\s*|[|!{].*)$", re.MULTILINE), " "),
    (re.compile(r"&[a-z]+;"), " "),
]
COMMENT = re.compile(r"<!--.*?-->", re.DOTALL)
IMAGE = re.compile(r"\[\[(?:File|Image|Slika|Datoteka|Mediji):(?:[^\[\]]|\[\[[^\]]*\]\])*\]\]", re.IGNORECASE)


def clean(text):
    text = IMAGE.sub(" ", COMMENT.sub(" ", text))
    for _ in range(50):
        shorter = TABLE.sub(" ", TEMPLATE.sub(" ", text))
        if shorter == text:
            break
        text = shorter
    for pattern, replacement in STEPS:
        text = pattern.sub(replacement, text)
    return text


def pages(path):
    with bz2.BZ2File(path) as dump:
        events = iter(ET.iterparse(dump, events=("start", "end")))
        root = next(events)[1]
        for event, element in events:
            if event != "end" or not element.tag.endswith("}page"):
                continue
            space = element.tag[:-4]
            text = element.find(f"{space}revision/{space}text")
            if element.findtext(space + "ns") == "0" and element.find(space + "redirect") is None and text is not None and text.text:
                yield text.text
            root.clear()


def start(code):
    global LETTERS, SINGLE
    LETTERS, SINGLE = LANGUAGES[code]


def count(page):
    words, capitals, pairs = Counter(), Counter(), Counter()
    for line in clean(page).split("\n"):
        previous, opening = None, True
        for token in TOKEN.findall(line):
            low = token.lower()
            if not token[0].isalpha():
                previous = None
                opening = opening or token in SENTENCE_END
                continue
            if set(low) - LETTERS - {"-"} or len(low) == 1 and low not in SINGLE:
                previous, opening = None, False
                continue
            words[low] += 1
            if token[0].isupper() and not opening:
                capitals[low] += 1
            if previous:
                pairs[previous, low] += 1
            previous, opening = low, False
    return words, capitals, pairs


def main(code):
    folder = DUMPS / code
    words, capitals, pairs = Counter(), Counter(), Counter()
    with mp.Pool(WORKERS, start, (code,)) as pool:
        for n, (some, big, two) in enumerate(pool.imap_unordered(count, pages(folder / f"{code}wiki.xml.bz2"), chunksize=60), 1):
            words.update(some)
            capitals.update(big)
            pairs.update(two)
            if len(pairs) > 12_000_000:
                pairs = Counter({pair: c for pair, c in pairs.items() if c > 1})
            if n % 25000 == 0:
                print(n, "pages", sum(words.values()), "words", len(words), "different,", len(pairs), "pairs", flush=True)
    with open(folder / "wiki_freq.tsv", "w", encoding="utf-8", newline="\n") as out:
        out.writelines(f"{word}\t{c}\t{capitals[word]}\n" for word, c in sorted(words.items(), key=lambda x: (-x[1], x[0])))
    with open(folder / "wiki_bigram.tsv", "w", encoding="utf-8", newline="\n") as out:
        out.writelines(f"{a}\t{b}\t{c}\n" for (a, b), c in sorted(pairs.items(), key=lambda x: (-x[1], x[0])) if c >= MIN_PAIR)
    print("done", sum(words.values()), "words", len(words), "different", len(pairs), "pairs")


if __name__ == "__main__":
    if len(sys.argv) != 2 or sys.argv[1] not in LANGUAGES:
        sys.exit("usage: python wiki_counts.py " + "|".join(LANGUAGES))
    main(sys.argv[1])
