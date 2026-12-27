# -*- coding: utf-8 -*-
"""GGUF tensor-name dump: checks the output-layer handling (tie_word_embeddings)."""
import struct
import sys

def read_str(f):
    n = struct.unpack("<Q", f.read(8))[0]
    return f.read(n).decode("utf-8", "replace")

def skip_value(f, vtype):
    sizes = {0:1,1:1,2:2,3:2,4:4,5:4,6:4,7:1,10:8,11:8,12:8}
    if vtype == 8:
        read_str(f); return
    if vtype == 9:
        etype = struct.unpack("<I", f.read(4))[0]
        count = struct.unpack("<Q", f.read(8))[0]
        for _ in range(count):
            skip_value(f, etype)
        return
    f.read(sizes[vtype])

def dump(path):
    names = []
    with open(path, "rb") as f:
        assert f.read(4) == b"GGUF"
        struct.unpack("<I", f.read(4))
        tensor_count = struct.unpack("<Q", f.read(8))[0]
        kv_count = struct.unpack("<Q", f.read(8))[0]
        for _ in range(kv_count):
            read_str(f)
            vtype = struct.unpack("<I", f.read(4))[0]
            skip_value(f, vtype)
        for _ in range(tensor_count):
            name = read_str(f)
            n_dims = struct.unpack("<I", f.read(4))[0]
            dims = struct.unpack("<" + "Q"*n_dims, f.read(8*n_dims))
            ftype = struct.unpack("<I", f.read(4))[0]
            offset = struct.unpack("<Q", f.read(8))[0]
            names.append((name, n_dims, ftype, offset))
    out_w = [n for n in names if "output" in n[0].lower() or "lm_head" in n[0].lower()]
    embd = [n for n in names if "token_embd" in n[0].lower()]
    print("tensors=%d" % len(names))
    print("output/lm_head tensors:", out_w if out_w else "NONE (tied)")
    print("token_embd tensors:", embd)
    print("first 6 tensors:", [n[0] for n in names[:6]])
    print("last 3 tensors:", [n[0] for n in names[-3:]])

if __name__ == "__main__":
    dump(sys.argv[1])
