# -*- coding: utf-8 -*-
"""Dumps the shapes/dtypes of the first block's tensors + the embedding/output."""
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

FTYPES = {0:"F32",1:"F16",2:"Q4_0",3:"Q4_1",6:"Q4_K",7:"Q4_K_S",8:"Q4_K_M",9:"Q5_0",10:"Q5_1",11:"Q5_K",12:"Q5_K_S",13:"Q5_K_M",14:"Q6_K",15:"IQ2",16:"Q8_0",30:"BF16"}

def dump(path):
    shapes = {}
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
            struct.unpack("<Q", f.read(8))
            shapes[name] = (n_dims, dims, ftype)
    want = ["token_embd.weight", "output_norm.weight", "output.weight",
            "blk.0.attn_q.weight", "blk.0.attn_q_norm.weight", "blk.0.attn_k.weight",
            "blk.0.attn_k_norm.weight", "blk.0.attn_v.weight", "blk.0.attn_output.weight",
            "blk.0.attn_norm.weight", "blk.0.ffn_norm.weight", "blk.0.ffn_gate.weight",
            "blk.0.ffn_down.weight", "blk.0.ffn_up.weight", "blk.0.attn_v_norm.weight"]
    for w in want:
        s = shapes.get(w)
        if s is None:
            print("  %-28s ABSENT" % w)
        else:
            print("  %-28s dims=%d shape=%s type=%s" % (w, s[0], list(s[1]), FTYPES.get(s[2], s[2])))

if __name__ == "__main__":
    dump(sys.argv[1])
