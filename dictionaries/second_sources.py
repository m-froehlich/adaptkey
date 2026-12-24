# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): readers for the independent sources the extracted word forms are checked against.
#
#   morfologik(<file.dict>)       (form, lemma, tag) from a Morfologik dictionary (CFSA2, encoder SUFFIX), as LanguageTool
#                                 publishes them, e.g. german-pos-dict (CC BY-SA 4.0)
#   wordfreq(<archive>, <code>)   {lower-cased word: occurrences per billion words} from the wordfreq source archive
#                                 (data CC BY-SA 4.0, see its NOTICE.md; credit in CREDITS.md)
#
# Neither source is needed to build a pack. The files are downloaded by hand into dictionaries/dumps/ and never committed.

import gzip
import struct
import tarfile
from pathlib import Path


def morfologik(path, separator=b"_", encoding="utf-8"):
    """
    Yields every entry of a CFSA2 automaton. Each arc is one flag byte (128 target follows directly, 64 last arc of its
    node, 32 final, lower five bits an index into the label table), then the label if the index is 0, then the target.
    An entry reads form, separator, a letter for the number of bytes to cut off the form ('A' = 0) with what to append,
    separator, tag.
    """
    data = Path(path).read_bytes()
    if data[:5] != b"\\fsa\xc6":
        raise ValueError("not a CFSA2 dictionary")
    flags, table_size = struct.unpack(">HB", data[5:8])
    if flags & 0x100:
        raise ValueError("automata with numbers are not supported")
    labels = data[8:8 + table_size]
    arcs = data[8 + table_size:]

    def number(at):
        value = shift = 0
        while True:
            byte = arcs[at]
            at += 1
            value |= (byte & 0x7F) << shift
            shift += 7
            if byte < 0x80:
                return value, at

    def node(at):
        """Returns [(label, final, target)] with target None for "nothing follows"."""
        result = []
        while True:
            flag = arcs[at]
            at += 1
            label = labels[flag & 31]
            if not flag & 31:
                label = arcs[at]
                at += 1
            target = -1
            if not flag & 128:
                target, at = number(at)
            result.append((label, bool(flag & 32), target))
            if flag & 64:
                break
        return [(label, final, at if target == -1 else target or None) for label, final, target in result]

    nodes = {}
    stack = [(node(0)[0][2], b"")]
    while stack:
        at, prefix = stack.pop()
        if at not in nodes:
            nodes[at] = node(at)
        for label, final, target in nodes[at]:
            word = prefix + bytes([label])
            if final:
                form, code, tag = word.split(separator, 2)
                yield form.decode(encoding), (form[:len(form) - (code[0] - 65)] + code[1:]).decode(encoding), tag.decode(encoding)
            if target is not None:
                stack.append((target, word))


def unpack(data):
    """The few MessagePack types wordfreq uses: maps, arrays, strings and small integers."""
    at = 0

    def take(count):
        nonlocal at
        at += count
        return data[at - count:at]

    def value():
        kind = take(1)[0]
        if kind < 0x80:
            return kind
        if kind < 0x90:
            return {value(): value() for _ in range(kind & 15)}
        if kind < 0xA0:
            return [value() for _ in range(kind & 15)]
        if kind < 0xC0:
            return take(kind & 31).decode("utf-8")
        sizes = {0xD9: ">B", 0xDA: ">H", 0xDB: ">I", 0xDC: ">H", 0xDD: ">I", 0xCC: ">B", 0xCD: ">H", 0xCE: ">I"}
        if kind not in sizes:
            raise ValueError(f"unexpected MessagePack type {kind:#x}")
        size = struct.unpack(sizes[kind], take(struct.calcsize(sizes[kind])))[0]
        if kind in (0xD9, 0xDA, 0xDB):
            return take(size).decode("utf-8")
        return [value() for _ in range(size)] if kind in (0xDC, 0xDD) else size

    return value()


def wordfreq(archive, code):
    """The large word list where there is one, else the small one. Words are listed by frequency in centibels."""
    with tarfile.open(archive) as tar:
        names = {name.rsplit("/", 1)[-1]: name for name in tar.getnames()}
        name = names.get(f"large_{code}.msgpack.gz") or names[f"small_{code}.msgpack.gz"]
        content = unpack(gzip.decompress(tar.extractfile(name).read()))
    if content[0].get("format") != "cB":
        raise ValueError("unknown wordfreq format")
    return {word: 10 ** (-centibels / 100) * 1e9 for centibels, words in enumerate(content[1:]) for word in words}
