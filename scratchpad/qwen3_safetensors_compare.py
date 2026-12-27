# -*- coding: utf-8 -*-
"""Reads a .safetensors header (pure python) and dumps tensor names/shapes/dtypes;
then compares a few tensors numerically against the F16 GGUF conversion."""
import json
import struct
import sys

def safetensors_header(path):
    with open(path, "rb") as f:
        n = struct.unpack("<Q", f.read(8))[0]
        header = json.loads(f.read(n).decode("utf-8"))
        data_start = 8 + n
    meta = header.pop("__metadata__", None)
    return header, data_start

def read_f16(raw, count):
    import array
    a = array.array("H")
    a.frombytes(raw[:count*2])
    out = []
    for h in a[:count]:
        # IEEE-754 half -> float
        s = h & 0x8000
        e = (h >> 10) & 0x1F
        m = h & 0x3FF
        if e == 0:
            v = m * (2.0 ** -24)
        elif e == 31:
            v = float("inf") if m == 0 else float("nan")
        else:
            v = (1.0 + m / 1024.0) * (2.0 ** (e - 15))
        out.append(-v if s else v)
    return out

def gguf_f16_values(path, tensor_name, want_first):
    # re-walk the gguf: kv block, then tensor directory; data offsets are absolute from data start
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
    with open(path, "rb") as f:
        assert f.read(4) == b"GGUF"
        struct.unpack("<I", f.read(4))
        tensor_count = struct.unpack("<Q", f.read(8))[0]
        kv_count = struct.unpack("<Q", f.read(8))[0]
        for _ in range(kv_count):
            read_str(f)
            vtype = struct.unpack("<I", f.read(4))[0]
            skip_value(f, vtype)
        tensors = {}
        for _ in range(tensor_count):
            name = read_str(f)
            n_dims = struct.unpack("<I", f.read(4))[0]
            dims = struct.unpack("<" + "Q"*n_dims, f.read(8*n_dims))
            ftype = struct.unpack("<I", f.read(4))[0]
            offset = struct.unpack("<Q", f.read(8))[0]
            tensors[name] = (dims, ftype, offset)
        # data section starts after the directory (aligned to 32 bytes)
        dir_end = f.tell()
        data_start = (dir_end + 31) // 32 * 32
        dims, ftype, offset = tensors[tensor_name]
        if ftype != 1:
            raise SystemExit("not F16: %d" % ftype)
        nelem = 1
        for d in dims:
            nelem *= d
        f.seek(data_start + offset)
        raw = f.read(nelem*2)
        return read_f16(raw, want_first), nelem

if __name__ == "__main__":
    st_path, gg_path = sys.argv[1], sys.argv[2]
    header, data_start = safetensors_header(st_path)
    print("safetensors tensors=%d" % len(header))
    for probe in ("model.layers.0.self_attn.q_proj.weight",
                  "model.layers.0.self_attn.k_proj.weight",
                  "model.embed_tokens.weight",
                  "model.layers.0.input_layernorm.weight"):
        info = header.get(probe)
        print("  %-44s %s %s" % (probe, info.get("dtype") if info else "ABSENT", info.get("shape") if info else ""))
    # numeric comparison for q_proj row 0, first 6 values
    probe = "model.layers.0.self_attn.q_proj.weight"
    info = header[probe]
    with open(st_path, "rb") as f:
        f.seek(data_start + info["data_offsets"][0])
        raw = f.read(min(info["data_offsets"][1] - info["data_offsets"][0], 4096))
    if info["dtype"] == "BF16":
        import array
        a = array.array("H"); a.frombytes(raw[:16])
        st_vals = []
        for h in a[:8]:
            v = struct.unpack("<f", struct.pack("<I", (h & 0xFFFF) << 16))[0]
            st_vals.append(v)
        print("  safetensors BF16 q_proj[0,:8] =", ["%.4f" % v for v in st_vals])
    elif info["dtype"] == "F32":
        import array
        a = array.array("f"); a.frombytes(raw[:32])
        print("  safetensors F32 q_proj[0,:8] =", ["%.4f" % v for v in a[:8]])
    gg_vals, nelem = gguf_f16_values(gg_path, "blk.0.attn_q.weight", 8)
    print("  gguf F16      q_proj[0,:8] =", ["%.4f" % v for v in gg_vals])
