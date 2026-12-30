# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): builds a language pack with word forms, and since D-703 (Multilingual Emoji Search) emoji terms (data level 3).
#
#   python build_pack.py <code> <version> [<target.zip>]     default target: dumps/<code>/adaptkey-lang-<code>.zip, a test pack
#   python build_pack.py --add-emoji <code> <version> [<target.zip>]     same target
#
# --add-emoji takes the hosted archive as it is and only adds or replaces emoji.tsv, so that no dictionary can change by accident.
# Either way the pack is only built with the words of the emoji search and of the emoji chips (D-682).
# A test pack may keep the hosted version: its higher data level makes it an update, and the final pack is still newer.
#
# The word pairs are cleaned on the way (the checks of quality_gate.py: a word that is not in the dictionary, no letters, foreign
# pairs), so the large bigram.tsv files need not be committed again. Then the everyday
# pairs of core_pairs.tsv come in (D-711, core_round.py). A test pack needs a higher version than the installed one.

import shutil
import sys
import zipfile

import core_round
import word_forms

OPTIONAL = ["hints.tsv", "abbreviations.tsv", "diacritics.tsv", "forms.tsv"]
DATA_LEVEL = 3
MIN_CHIP_WORDS = 150  # as in EmojiDatasetAssetTest
HOSTED = word_forms.BASE.parent / "language-packs"


def clean_pairs_of(lines, words):
    kept = []
    for line in lines:
        first, second = line.split("\t")[:2]
        if first in words and second in words and first.isalpha() and second.isalpha() or \
                "'" in first + second and first in words and second in words:
            kept.append(line)
    return kept


def clean_pairs(path, words):
    with open(path, encoding="utf-8") as pairs:
        lines = list(pairs)
    return clean_pairs_of(lines, words), len(lines)


def emoji_file(code):
    """The emoji words of a language, which every pack needs."""
    path = word_forms.BASE / code / "emoji.tsv"
    lines = path.read_text(encoding="utf-8").splitlines() if path.exists() else []
    chips = sum(line.startswith("C\t") for line in lines)
    if not any(line.startswith("S\t") for line in lines) or chips < MIN_CHIP_WORDS:
        sys.exit(f"{code}: {path} needs search words and at least {MIN_CHIP_WORDS} chip words, it has {chips}. Write "
                 f"dictionaries/{code}/emoji_chips.tsv, then run build_emoji.py {code}. See the Language Contribution Guide, section 3.")
    return path


def main(code, version, target):
    folder = word_forms.BASE / code
    emoji = emoji_file(code)
    dictionary = (folder / "dict.tsv").read_text(encoding="utf-8")
    words = {line.split("\t", 1)[0].lower() for line in dictionary.split("\n") if line}
    pairs, seen = clean_pairs(folder / "bigram.tsv", words)
    elided = folder / "apostrophe_pairs.tsv"
    if elided.exists():
        more, _ = clean_pairs(elided, words)
        given = {tuple(line.split("\t")[:2]) for line in more}
        pairs = more + [line for line in pairs if tuple(line.split("\t")[:2]) not in given]
    if (folder / "core_pairs.tsv").exists():
        pairs = core_round.merged_pairs(code, pairs)
        late = core_round.shown(code, clean_pairs_of(pairs, words))
        if late:
            sys.exit(f"{code}: continuations of core_pairs.tsv that would not be shown: {late}")
    with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as pack:
        pack.writestr("dict.tsv", dictionary)
        pack.writestr("bigram.tsv", "".join(pairs))
        for name in OPTIONAL:
            if (folder / name).exists():
                pack.write(folder / name, name)
        pack.write(emoji, "emoji.tsv")
        pack.writestr("version.txt", f"{version}\n{code}\n{DATA_LEVEL}\n")
    print(f"{target}: version {version}, {len(words)} words, {len(pairs)} of {seen} word pairs, {target.stat().st_size / 1e6:.1f} MB")


def add_emoji(code, version, target):
    emoji = emoji_file(code)
    staged = target.with_name(target.name + ".part")
    kept = {}
    with zipfile.ZipFile(HOSTED / f"adaptkey-lang-{code}.zip") as hosted, \
            zipfile.ZipFile(staged, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as pack:
        old_version = int(hosted.read("version.txt").split()[0])
        lowest = old_version + 1 if target.resolve().parent == HOSTED.resolve() else old_version
        if version < lowest or "forms.tsv" not in hosted.namelist():
            sys.exit(f"{code}: the hosted pack has version {old_version}, or it has no word forms")
        for entry in hosted.infolist():
            if entry.filename not in ("version.txt", "emoji.tsv"):
                kept[entry.filename] = entry.CRC
                with hosted.open(entry) as source, pack.open(entry.filename, "w", force_zip64=True) as copy:
                    shutil.copyfileobj(source, copy, 1 << 20)
        pack.write(emoji, "emoji.tsv")
        pack.writestr("version.txt", f"{version}\n{code}\n{DATA_LEVEL}\n")
    with zipfile.ZipFile(staged) as pack:
        written = {entry.filename: entry.CRC for entry in pack.infolist()}
        if any(written.get(name) != checksum for name, checksum in kept.items()) or len(written) != len(kept) + 2:
            sys.exit(f"{code}: the copied files differ")
    staged.replace(target)
    print(f"{target}: version {old_version} -> {version}, {len(kept)} files unchanged, {target.stat().st_size / 1e6:.1f} MB")


if __name__ == "__main__":
    arguments = sys.argv[1:]
    build = add_emoji if arguments[:1] == ["--add-emoji"] else main
    if build is add_emoji:
        arguments = arguments[1:]
    if len(arguments) not in (2, 3):
        sys.exit("usage: python build_pack.py [--add-emoji] <code> <version> [<target.zip>]")
    build(arguments[0], int(arguments[1]), word_forms.Path(arguments[2]) if len(arguments) == 3
          else word_forms.BASE / "dumps" / arguments[0] / f"adaptkey-lang-{arguments[0]}.zip")
