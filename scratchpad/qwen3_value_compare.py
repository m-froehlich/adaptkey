# -*- coding: utf-8 -*-
"""Value-level comparison: official base safetensors (BF16) vs the F16 GGUF conversion.
For each probe tensor: mean/std on both sides. A swapped/misassigned tensor shows up as
a big mismatch on an otherwise-distinct tensor family (e.g. the two norm weights)."""
import json
import math
import struct
import sys
import array

def bf16_to_float(h):
    return struct.unpack("<f", struct.pack("<I", (h & 0xFFFF) << 16))[0]

def f16_to_float(h):
    s = h & 0x8000
    e = (h >> 10) & 0x1F
    m = h & 0x3FF
    if e == 0:
        v = m * (2.0 ** -24)
    elif e == 31:
        v = float("inf") if m == 0 else float("nan")
    else:
        v = (1.0 + m / 1024.0) * (2.0 ** (e - 15))
    return -v if s else v

def safetensors_info(path):
    with open(path, "rb") as f:
        n = struct.unpack("<Q", f.read(8))[0]
        header = json.loads(f.read(n).decode("utf-8"))
        data_start = 8 + n
    header.pop("__metadata__", None)
    return header, data_start

def stats_bf16(f, offset, count):
    f.seek(offset)
    raw = f.read(count * 2)
    a = array.array("H"); a.frombytes(raw)
    vals = [bf16_to_float(h) for h in a]
    mean = sum(vals) / len(vals)
    std = math.sqrt(sum((v - mean) ** 2 for v in vals) / len(vals))
    return mean, std, vals[:4]

def stats_f16(f, offset, count):
    f.seek(offset)
    raw = f.read(count * 2)
    a = array.array("H"); a.frombytes(raw)
    vals = [f16_to_float(h) for h in a]
    mean = sum(vals) / len(vals)
    std = math.sqrt(sum((v - mean) ** 2 for v in vals) / len(vals))
    return mean, std, vals[:4]

def gguf_tensor_offsets(path):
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
    tensors = {}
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
            tensors[name] = (dims, ftype, offset)
        dir_end = f.tell()
        data_start = (dir_end + 31) // 32 * 32
    return tensors, data_start

if __name__ == "__main__":
    st_path, gg_path = sys.argv[1], sys.argv[2]
    header, st_data = safetensors_info(st_path)
    tensors, gg_data = gguf_tensor_offsets(gg_path)
    st_f = open(st_path, "rb")
    gg_f = open(gg_path, "rb")

    pairs = [
        ("model.embed_tokens.weight", "token_embd.weight", 1024 * 64),
        ("model.layers.0.input_layernorm.weight", "blk.0.attn_norm.weight", None),
        ("model.layers.0.post_attention_layernorm.weight", "blk.0.ffn_norm.weight", None),
        ("model.layers.0.self_attn.q_proj.weight", "blk.0.attn_q.weight", 2048 * 16),
        ("model.layers.0.self_attn.k_proj.weight", "blk.0.attn_k.weight", 1024 * 16),
        ("model.layers.0.self_attn.v_proj.weight", "blk.0.attn_v.weight", 1024 * 16),
        ("model.layers.0.self_attn.o_proj.weight", "blk.0.attn_output.weight", 1024 * 16),
        ("model.layers.0.self_attn.q_norm.weight", "blk.0.attn_q_norm.weight", None),
        ("model.layers.0.self_attn.k_norm.weight", "blk.0.attn_k_norm.weight", None),
        ("model.layers.0.mlp.gate_proj.weight", "blk.0.ffn_gate.weight", 3072 * 8),
        ("model.layers.0.mlp.down_proj.weight", "blk.0.ffn_down.weight", 1024 * 8),
        ("model.layers.0.mlp.up_proj.weight", "blk.0.ffn_up.weight", 3072 * 8),
        ("model.norm.weight", "output_norm.weight", None),
        ("model.layers.5.input_layernorm.weight", "blk.5.attn_norm.weight", None),
        ("model.layers.5.post_attention_layernorm.weight", "blk.5.ffn_norm.weight", None),
    ]
    for st_name, gg_name, sample in pairs:
        info = header.get(st_name)
        if info is None:
            print("  %-46s ABSENT in safetensors" % st_name)
            continue
        shape = info["shape"]
        count = 1
        for d in shape:
            count *= d
        n = count if sample is None else min(sample, count)
        sm, ss, sv = stats_bf16(st_f, st_data + info["data_offsets"][0], n)
        gt = tensors.get(gg_name)
        if gt is None:
            print("  %-46s ABSENT in gguf" % gg_name)
            continue
        gm, gs, gv = stats_f16(gg_f, gg_data + gt[2], n)
        match = "OK " if (abs(sm - gm) < 0.01 and abs(ss - gs) < 0.01) else "MISMATCH"
        print("  %-46s ST mean=%+.5f std=%.5f | GG mean=%+.5f std=%.5f  %s" % (gg_name, sm, ss, gm, gs, match))
    st_f.close(); gg_f.close()
