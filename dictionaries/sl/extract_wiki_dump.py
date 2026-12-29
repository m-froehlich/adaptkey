# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-704 (Slovenian Language Pack): word and pair counts from the complete Slovenian Wikipedia dump. From dictionaries/:
#
#   python sl/extract_wiki_dump.py      dumps/sl/slwiki.xml.bz2 -> dumps/sl/wiki_freq.tsv, dumps/sl/wiki_bigram.tsv
#
# wiki_freq.tsv: word, count, how often it stood with a capital although no sentence began there. That tells names from words.
# A token with any other letter than those of the Slovenian alphabet and "ć", "đ" (names) counts as foreign and ends a pair.

import bz2
import multiprocessing as mp
import re
import xml.etree.ElementTree as ET
from collections import Counter
from pathlib import Path

FOLDER = Path(__file__).resolve().parent.parent / "dumps" / "sl"
WORKERS = 6
MIN_PAIR = 3

LETTERS = set("abcčćdđefghijklmnoprsštuvzž")
# Every run of letters is one token first, whatever the alphabet: cutting at an unexpected letter would invent words.
TOKEN = re.compile(r"[^\W\d_]+(?:-[^\W\d_]+)*|[^\w\s]|\d+")
SINGLE = set("aohkszv")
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
IMAGE = re.compile(r"\[\[(?:File|Image|Slika|Datoteka):(?:[^\[\]]|\[\[[^\]]*\]\])*\]\]", re.IGNORECASE)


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


def pages():
    with bz2.BZ2File(FOLDER / "slwiki.xml.bz2") as dump:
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


def main():
    words, capitals, pairs = Counter(), Counter(), Counter()
    with mp.Pool(WORKERS) as pool:
        for n, (some, big, two) in enumerate(pool.imap_unordered(count, pages(), chunksize=60), 1):
            words.update(some)
            capitals.update(big)
            pairs.update(two)
            if len(pairs) > 12_000_000:
                pairs = Counter({pair: c for pair, c in pairs.items() if c > 1})
            if n % 25000 == 0:
                print(n, "pages", sum(words.values()), "words", len(words), "different,", len(pairs), "pairs", flush=True)
    with open(FOLDER / "wiki_freq.tsv", "w", encoding="utf-8", newline="\n") as out:
        out.writelines(f"{word}\t{c}\t{capitals[word]}\n" for word, c in sorted(words.items(), key=lambda x: (-x[1], x[0])))
    with open(FOLDER / "wiki_bigram.tsv", "w", encoding="utf-8", newline="\n") as out:
        out.writelines(f"{a}\t{b}\t{c}\n" for (a, b), c in sorted(pairs.items(), key=lambda x: (-x[1], x[0])) if c >= MIN_PAIR)
    print("done", sum(words.values()), "words", len(words), "different", len(pairs), "pairs")


if __name__ == "__main__":
    main()
