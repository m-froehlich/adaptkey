# -*- coding: utf-8 -*-
"""Value comparison v2: GG norms are F32 (not F16!) - read them as F32.
Prints raw first values on both sides plus mean/std."""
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
        ("model.layers.0.input_layernorm.weight", "blk.0.attn_norm.weight", "F32"),
        ("model.layers.0.post_attention_layernorm.weight", "blk.0.ffn_norm.weight", "F32"),
        ("model.layers.0.self_attn.q_norm.weight", "blk.0.attn_q_norm.weight", "F32"),
        ("model.layers.0.self_attn.k_norm.weight", "blk.0.attn_k_norm.weight", "F32"),
        ("model.norm.weight", "output_norm.weight", "F32"),
        ("model.layers.5.input_layernorm.weight", "blk.5.attn_norm.weight", "F32"),
        ("model.layers.27.input_layernorm.weight", "blk.27.attn_norm.weight", "F32"),
        ("model.layers.27.self_attn.k_norm.weight", "blk.27.attn_k_norm.weight", "F32"),
    ]
    for st_name, gg_name, gg_type in pairs:
        info = header.get(st_name)
        gt = tensors.get(gg_name)
        if info is None or gt is None:
            print("  %-40s missing (st=%s gg=%s)" % (gg_name, info is not None, gt is not None))
            continue
        shape = info["shape"]
        count = 1
        for d in shape:
            count *= d
        # safetensors BF16
        st_f.seek(st_data + info["data_offsets"][0])
        raw = st_f.read(count * 2)
        a = array.array("H"); a.frombytes(raw)
        st_vals = [bf16_to_float(h) for h in a]
        # gguf F32
        gg_f.seek(gg_data + gt[2])
        raw2 = gg_f.read(count * 4)
        b = array.array("f"); b.frombytes(raw2)
        gg_vals = list(b)
        sm = sum(st_vals) / count
        ss = math.sqrt(sum((v - sm) ** 2 for v in st_vals) / count)
        gm = sum(gg_vals) / count
        gs = math.sqrt(sum((v - gm) ** 2 for v in gg_vals) / count)
        match = "OK " if (abs(sm - gm) < 0.02 and abs(ss - gs) < 0.02) else "MISMATCH"
        print("  %-32s ST mean=%+.4f std=%.4f first=%s | GG mean=%+.4f std=%.4f first=%s  %s" % (
            gg_name, sm, ss, ["%.3f" % v for v in st_vals[:3]],
            gm, gs, ["%.3f" % v for v in gg_vals[:3]], match))
    st_f.close(); gg_f.close()
