# -*- coding: utf-8 -*-
"""Compares the HF tokenizer vocab of Qwen/Qwen3-0.6B-Base against the GGUF's
tokenizer.ggml.tokens: for probe words, which ID does each side assign?"""
import json
import struct
import sys

def read_str(f):
    n = struct.unpack("<Q", f.read(8))[0]
    return f.read(n).decode("utf-8", "replace")

def read_value(f, vtype):
    if vtype == 0: return struct.unpack("<B", f.read(1))[0]
    if vtype == 1: return struct.unpack("<b", f.read(1))[0]
    if vtype == 2: return struct.unpack("<H", f.read(2))[0]
    if vtype == 3: return struct.unpack("<h", f.read(2))[0]
    if vtype == 4: return struct.unpack("<I", f.read(4))[0]
    if vtype == 5: return struct.unpack("<i", f.read(4))[0]
    if vtype == 6: return struct.unpack("<f", f.read(4))[0]
    if vtype == 7: return bool(struct.unpack("<B", f.read(1))[0])
    if vtype == 8: return read_str(f)
    if vtype == 9:
        etype = struct.unpack("<I", f.read(4))[0]
        count = struct.unpack("<Q", f.read(8))[0]
        if etype == 8:
            return [read_str(f) for _ in range(count)]
        return [read_value(f, etype) for _ in range(count)]
    if vtype == 10: return struct.unpack("<Q", f.read(8))[0]
    if vtype == 11: return struct.unpack("<q", f.read(8))[0]
    if vtype == 12: return struct.unpack("<d", f.read(8))[0]
    raise SystemExit("unknown type %d" % vtype)

def gguf_tokens_and_scores(path):
    tokens, scores, ttypes = None, None, None
    with open(path, "rb") as f:
        assert f.read(4) == b"GGUF"
        struct.unpack("<I", f.read(4))
        struct.unpack("<Q", f.read(8))
        kv_count = struct.unpack("<Q", f.read(8))[0]
        for _ in range(kv_count):
            key = read_str(f)
            vtype = struct.unpack("<I", f.read(4))[0]
            val = read_value(f, vtype)
            if key == "tokenizer.ggml.tokens": tokens = val
            if key == "tokenizer.ggml.scores": scores = val
            if key == "tokenizer.ggml.token_type": ttypes = val
    return tokens, scores, ttypes

hf_vocab = json.load(open(sys.argv[1], encoding="utf-8"))  # vocab.json: piece -> id

for gguf in sys.argv[2:]:
    tokens, scores, ttypes = gguf_tokens_and_scores(gguf)
    print("==== %s (ggml tokens=%d)" % (gguf.split("\\")[-1], len(tokens) if tokens else 0))
    # probe: which GGUF token is at the ID the HF vocab assigns?
    for word, probe in [("Der", None), (" Anstrich", None), (" eines", None), (" grünen", None), ("The", None), (" capital", None)]:
        hf_id = hf_vocab.get(word)
        if hf_id is None:
            print("  %-14r not in HF vocab" % word)
            continue
        gg = tokens[hf_id] if tokens and hf_id < len(tokens) else None
        match = "MATCH" if gg == word else "MISMATCH"
        print("  %-14r hf_id=%-7d ggml_token=%-14r %s" % (word, hf_id, gg, match))
