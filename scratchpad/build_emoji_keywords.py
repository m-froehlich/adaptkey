#!/usr/bin/env python3
"""Builder for app/src/main/assets/emoji_keywords.tsv (D-317, extended by D-664).

Extracts the CLDR search-keyword annotations for each emoji already bundled in emoji_dataset.tsv,
for German and English, from the raw CLDR annotation XML files fetched into
scratchpad/cldr/{de,en}.xml and scratchpad/cldr/{de,en}-derived.xml (see CREDITS.md for
licence/attribution). Both the "tts" (short name) and the full pipe-separated keyword-list
annotation are used, so a colloquial synonym (e.g. English "poop" for the pile-of-poo emoji, which
CLDR only lists in the keyword annotation, not the short name) is searchable too. One output line
per emoji:

    <emoji>\t<term1>|<term2>|...

Since D-664's full-RGI dataset the base `common/annotations/{de,en}.xml` files alone no longer
cover every emoji - CLDR carries the bulk of the sequence annotations in
`common/annotationsDerived/{de,en}.xml`, so both are fetched per language, with the hand-curated
annotations taking precedence per emoji and the derived file filling every gap. Terms from both
languages are merged into one deduplicated, lowercased list (search does not distinguish which
language a term came from). CLDR strips U+FE0F from its `cp` values (the file's own header note),
so both the dataset emoji and the annotation cp are stripped of U+FE0F before joining - which is
exactly what reconciles emoji-test.txt's fully-qualified sequences (keycaps, ZWJ sequences, flags)
with CLDR's normalised ones; ZWJ and modifiers themselves are kept on both sides.

Emoji with no CLDR entry in either language are reported on stderr and simply omitted from the
output - the report is the round's coverage instrument (target: none).
"""

import re
import sys
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DATASET_PATH = ROOT / "app/src/main/assets/emoji_dataset.tsv"
OUTPUT_PATH = ROOT / "app/src/main/assets/emoji_keywords.tsv"
CLDR_BASE = "https://raw.githubusercontent.com/unicode-org/cldr/main/common/annotations/{lang}.xml"
CLDR_DERIVED = "https://raw.githubusercontent.com/unicode-org/cldr/main/common/annotationsDerived/{lang}.xml"
CACHE_TEMPLATE = "scratchpad/cldr/{stem}-{lang}.xml"

VARIATION_SELECTOR_16 = "️"

ANNOTATION_RE = re.compile(
    r'<annotation cp="([^"]+)"(?:\s+type="tts")?>([^<]+)</annotation>'
)


def strip_vs16(emoji: str) -> str:
    return emoji.replace(VARIATION_SELECTOR_16, "")


def fetch_annotations(url_template: str, lang: str, stem: str) -> str:
    cache = ROOT / CACHE_TEMPLATE.format(stem=stem, lang=lang)
    if cache.exists():
        return cache.read_text(encoding="utf-8")
    cache.parent.mkdir(parents=True, exist_ok=True)
    text = urllib.request.urlopen(url_template.format(lang=lang), timeout=120).read().decode("utf-8")
    cache.write_text(text, encoding="utf-8")
    return text


def parse_terms(text: str) -> dict[str, list[str]]:
    """Maps each emoji (VS16-stripped) to every term CLDR offers for it - the tts short name plus
    every synonym from the full keyword-list annotation, in file order."""
    terms: dict[str, list[str]] = {}
    for match in ANNOTATION_RE.finditer(text):
        cp, value = strip_vs16(match.group(1)), match.group(2)
        bucket = terms.setdefault(cp, [])
        for term in value.split("|"):
            term = term.strip().lower()
            if term and term not in bucket:
                bucket.append(term)
    return terms


def load_terms_map(lang: str) -> dict[str, list[str]]:
    """The language's terms with the hand-curated annotations taking precedence per emoji and the
    derived annotations filling every gap (D-664: full-RGI sequence coverage)."""
    base = parse_terms(fetch_annotations(CLDR_BASE, lang, "annot"))
    derived = parse_terms(fetch_annotations(CLDR_DERIVED, lang, "derived"))
    merged = dict(derived)
    merged.update(base)
    return merged


def load_target_emoji() -> list[str]:
    """The dataset's emoji column (field 2 of the 3-column `CATEGORY\\temoji\\tsubgroup` schema)."""
    seen: dict[str, None] = {}
    for line in DATASET_PATH.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        parts = line.split("\t")
        if len(parts) < 2 or not parts[1]:
            continue
        seen.setdefault(parts[1], None)
    return list(seen.keys())


def main() -> None:
    de_terms = load_terms_map("de")
    en_terms = load_terms_map("en")
    targets = load_target_emoji()

    lines = []
    missing = []
    for emoji in targets:
        key = strip_vs16(emoji)
        terms: list[str] = []
        for term in de_terms.get(key, []) + en_terms.get(key, []):
            if term not in terms:
                terms.append(term)
        if not terms:
            missing.append(emoji)
            continue
        lines.append(f"{emoji}\t{'|'.join(terms)}")

    OUTPUT_PATH.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    print(f"Wrote {len(lines)} of {len(targets)} entries to {OUTPUT_PATH}", file=sys.stderr)
    if missing:
        print(f"No CLDR tts entry for {len(missing)} emoji:", file=sys.stderr)
        for emoji in missing:
            print(f"  U+{' U+'.join(f'{ord(c):04X}' for c in emoji)}  {emoji}", file=sys.stderr)


if __name__ == "__main__":
    main()
