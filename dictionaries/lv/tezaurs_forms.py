# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): reads the word forms of Tezaurs.lv 2026, Summer Edition (AiLab IMCS UL, CC BY-SA 4.0,
# http://hdl.handle.net/20.500.12574/160) once and keeps what the dictionary needs. 13.6 GB of XML, so it is read as a stream.
#
#   python lv/tezaurs_forms.py     dumps/lv/tezaurs_wordforms.zip -> dumps/lv/tezaurs.tsv.gz
#
# Output: lemma <tab> properties of the lexeme <tab> form=properties <tab> ..., the properties as in the source ("Skaitlis:Vienskaitlis").

import gzip
import re
import sys
import zipfile
from multiprocessing import Pool
from pathlib import Path

FOLDER = Path(__file__).resolve().parent.parent / "dumps" / "lv"
ORTH = re.compile(rb"<orth[^>]*>([^<]*)</orth>")
GRAM = re.compile(rb'<gram type="([^"]+)">([^<]*)</gram>')
STEMS = ("Formas_celms", "Nenoteiksmes_celms")


def properties(part):
    pairs = [(name.decode(), value.decode()) for name, value in GRAM.findall(part)]
    return "|".join(f"{name}:{value}" for name, value in pairs if name not in STEMS and value != "Nepiemīt")


def convert(block):
    lines = []
    for entry in block.split(b"</entry>"):
        head, *forms = entry.split(b'<form type="')
        lemma = ORTH.search(head)
        if lemma:
            cells = [f"{surface[1].decode()}={properties(form)}" for form in forms if form.startswith(b"inflection") for surface in [ORTH.search(form)] if surface]
            lines.append("\t".join([lemma[1].decode(), properties(head), *cells]))
    return "\n".join(lines) + "\n" if lines else ""


def blocks(stream, size=16 << 20):
    rest = b""
    while data := stream.read(size):
        whole, found, tail = (rest + data).rpartition(b"</entry>")
        rest = tail
        if found:
            yield whole + found
        else:
            rest = whole + tail


def main():
    count = 0
    with zipfile.ZipFile(FOLDER / "tezaurs_wordforms.zip") as archive, archive.open(archive.namelist()[0]) as stream, \
            gzip.open(FOLDER / "tezaurs.tsv.gz", "wt", encoding="utf-8", newline="\n", compresslevel=3) as out, Pool(7) as pool:
        for text in pool.imap(convert, blocks(stream), chunksize=1):
            out.write(text)
            count += text.count("\n")
    print(count, "lexemes", file=sys.stderr)


if __name__ == "__main__":
    main()
