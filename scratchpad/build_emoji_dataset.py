#!/usr/bin/env python3
"""Builder for app/src/main/assets/emoji_dataset.tsv (D-664).

Rebuilds the emoji panel's dataset from Unicode's official RGI list
(https://www.unicode.org/Public/emoji/latest/emoji-test.txt, Unicode License v3) instead of the
former hand-curated 508-entry list. Only `; fully-qualified` rows are taken - which excludes the
Component group (skin-tone swatches, ZWJ pieces) and every non-RGI/minimally-qualified form by
construction. The Unicode group -> AdaptKey category mapping and the emitted schema are pinned by
the plan `emoji-rgi-dataset.md` (D-664):

    <CATEGORY>\t<emoji>\t<subgroup-id>

`<subgroup-id>` is the ASCII subgroup label from emoji-test.txt itself (`face-smiling`,
`country-flag`, ...) - machine-only, never user-facing (the panel's filter chips carry emoji
glyphs). File order is preserved exactly, so every base emoji is immediately followed by its five
skin-tone variants and every category's blocks are the subgroups in official order - the property
the panel's chip row depends on (blocks are contiguous slices).

Validations are hard failures: row-count reconciliation against the source, duplicate emoji
across the whole file, duplicate VS16-stripped keys (the reconciliation key the CLDR keyword
builder uses), and every group mapped. Prints the source's own `# Date:` header line for
CREDITS.md plus the per-category/per-block counts the asset integrity test pins.
"""

import re
import sys
import urllib.request
from collections import Counter, OrderedDict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUTPUT_PATH = ROOT / "app/src/main/assets/emoji_dataset.tsv"
SOURCE_URL = "https://www.unicode.org/Public/emoji/latest/emoji-test.txt"

# Unicode group -> (AdaptKey category, tab icon context) per the plan's mapping table. The enum
# order in EmojiCategory.kt is the tab-bar order and is independent of this file's group order.
GROUP_TO_CATEGORY = {
    "Smileys & Emotion": "SMILEYS",
    "People & Body": "PEOPLE_BODY",
    "Animals & Nature": "ANIMALS_NATURE",
    "Food & Drink": "FOOD_DRINK",
    "Activities": "ACTIVITIES",
    "Travel & Places": "TRAVEL_PLACES",
    "Objects": "OBJECTS",
    "Symbols": "SYMBOLS",
    "Flags": "FLAGS",
}

ROW_RE = re.compile(r"^([0-9A-Fa-f](?:[0-9A-Fa-f ]*[0-9A-Fa-f])?)\s*;\s*([a-z-]+)\s*#\s*(.*)$")
GROUP_RE = re.compile(r"^# group:\s*(.+?)\s*$")
SUBGROUP_RE = re.compile(r"^# subgroup:\s*(.+?)\s*$")
DATE_RE = re.compile(r"^# Date:\s*(.+?)\s*$")

VARIATION_SELECTOR_16 = 0xFE0F


def strip_vs16(sequence: str) -> str:
    return "".join(ch for ch in sequence if ord(ch) != VARIATION_SELECTOR_16)


def main() -> None:
    raw = urllib.request.urlopen(SOURCE_URL, timeout=60).read().decode("utf-8")

    group = None
    subgroup = None
    date_line = "?"
    total_fully_qualified = 0
    emoji_seen = {}
    stripped_seen = {}
    # category -> OrderedDict(subgroup -> [emoji, ...]) - insertion order = file order
    blocks = {category: OrderedDict() for category in GROUP_TO_CATEGORY.values()}

    for line in raw.splitlines():
        m = DATE_RE.match(line)
        if m:
            date_line = m.group(1)
            continue
        m = GROUP_RE.match(line)
        if m:
            group = m.group(1)
            continue
        m = SUBGROUP_RE.match(line)
        if m:
            subgroup = m.group(1)
            continue
        m = ROW_RE.match(line)
        if not m:
            continue
        codepoints, status, _comment = m.group(1), m.group(2), m.group(3)
        if status != "fully-qualified":
            continue
        total_fully_qualified += 1

        emoji = "".join(chr(int(cp, 16)) for cp in codepoints.split())
        if emoji in emoji_seen:
            sys.exit(f"FAIL: duplicate emoji {emoji!r} (rows {emoji_seen[emoji]!r} and {codepoints!r})")
        emoji_seen[emoji] = codepoints
        key = strip_vs16(emoji)
        if key in stripped_seen:
            sys.exit(f"FAIL: VS16-stripped key of {codepoints!r} collides with {stripped_seen[key]!r}")
        stripped_seen[key] = codepoints

        if group == "Component":
            sys.exit("FAIL: a fully-qualified row inside the Component group - the status filter must exclude it")
        if group not in GROUP_TO_CATEGORY:
            sys.exit(f"FAIL: unmapped Unicode group {group!r}")
        if not subgroup:
            sys.exit("FAIL: fully-qualified row before any subgroup header")
        category = GROUP_TO_CATEGORY[group]
        blocks[category].setdefault(subgroup, []).append(emoji)

    lines = []
    per_category = Counter()
    for category, subgroups in blocks.items():
        for sub, emojis in subgroups.items():
            for emoji in emojis:
                lines.append(f"{category}\t{emoji}\t{sub}")
                per_category[category] += 1

    if len(lines) != total_fully_qualified:
        sys.exit(f"FAIL: emitted {len(lines)} rows but the source carried {total_fully_qualified} fully-qualified rows")

    OUTPUT_PATH.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")

    print(f"Source build: {date_line}")
    print(f"Fully-qualified rows: {total_fully_qualified} -> {len(lines)} emitted lines")
    for category in GROUP_TO_CATEGORY.values():
        subs = blocks[category]
        print(f"  {category}: {per_category[category]} emoji in {len(subs)} subgroups")
    print(f"Wrote {OUTPUT_PATH}", file=sys.stderr)


if __name__ == "__main__":
    main()
