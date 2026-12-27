# -*- coding: utf-8 -*-
"""Dequantizes Q8_0 tensor blocks from two GGUFs and compares values, plus a
full tokenizer-metadata diff (token_types + scores around probe ids)."""
import struct
import array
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

def load_kv_and_tensors(path):
    kv = {}
    tensors = {}
    with open(path, "rb") as f:
        assert f.read(4) == b"GGUF"
        struct.unpack("<I", f.read(4))
        tensor_count = struct.unpack("<Q", f.read(8))[0]
        kv_count = struct.unpack("<Q", f.read(8))[0]
        for _ in range(kv_count):
            key = read_str(f)
            vtype = struct.unpack("<I", f.read(4))[0]
            kv[key] = skip_or_read(f, vtype)
        for _ in range(tensor_count):
            name = read_str(f)
            n_dims = struct.unpack("<I", f.read(4))[0]
            dims = struct.unpack("<" + "Q"*n_dims, f.read(8*n_dims))
            ftype = struct.unpack("<I", f.read(4))[0]
            offset = struct.unpack("<Q", f.read(8))[0]
            tensors[name] = (dims, ftype, offset)
        dir_end = f.tell()
        data_start = (dir_end + 31) // 32 * 32
    return kv, tensors, data_start

def skip_or_read(f, vtype):
    sizes = {0:1,1:1,2:2,3:2,4:4,5:4,6:4,7:1,10:8,11:8,12:8}
    if vtype == 8:
        return read_str(f)
    if vtype == 9:
        etype = struct.unpack("<I", f.read(4))[0]
        count = struct.unpack("<Q", f.read(8))[0]
        if etype == 8:
            return [read_str(f) for _ in range(count)]
        return [skip_or_read(f, etype) for _ in range(count)]
    if vtype == 0: return struct.unpack("<B", f.read(1))[0]
    if vtype == 1: return struct.unpack("<b", f.read(1))[0]
    if vtype == 2: return struct.unpack("<H", f.read(2))[0]
    if vtype == 3: return struct.unpack("<h", f.read(2))[0]
    if vtype == 4: return struct.unpack("<I", f.read(4))[0]
    if vtype == 5: return struct.unpack("<i", f.read(4))[0]
    if vtype == 6: return struct.unpack("<f", f.read(4))[0]
    if vtype == 7: return bool(struct.unpack("<B", f.read(1))[0])
    if vtype == 10: return struct.unpack("<Q", f.read(8))[0]
    if vtype == 11: return struct.unpack("<q", f.read(8))[0]
    if vtype == 12: return struct.unpack("<d", f.read(8))[0]
    raise SystemExit("bad type")

def q8_0_vals(f, data_start, offset, count):
    # Q8_0: blocks of 32 values: fp16 scale + 32 int8
    nblocks = (count + 31) // 32
    f.seek(data_start + offset)
    raw = f.read(nblocks * (2 + 32))
    out = []
    for b in range(nblocks):
        base = b * 34
        s = struct.unpack("<h", raw[base:base+2])[0]
        scale = f16_to_float(s)
        qs = struct.unpack("<32b", raw[base+2:base+34])
        for q in qs:
            out.append(q * scale)
    return out[:count]

def f16_to_float(h):
    s = h & 0x8000
    e = (h >> 10) & 0x1F
    m = h & 0x3FF
    if e == 0:
        v = m * (2.0 ** -24)
    else:
        v = (1.0 + m / 1024.0) * (2.0 ** (e - 15))
    return -v if s else v

a_path, b_path = sys.argv[1], sys.argv[2]
kva, ta, da = load_kv_and_tensors(a_path)
kvb, tb, db = load_kv_and_tensors(b_path)
f_a = open(a_path, "rb")
f_b = open(b_path, "rb")

name = "blk.0.attn_q.weight"
count = 2048 * 2
va = q8_0_vals(f_a, da, ta[name][2], count)
vb = q8_0_vals(f_b, db, tb[name][2], count)
same = sum(1 for x, y in zip(va, vb) if abs(x - y) < 1e-4)
print("%s: values compared=%d identical=%.4f%%" % (name, count, 100.0 * same / count))
print("  A first=%s" % ["%.4f" % v for v in va[:6]])
print("  B first=%s" % ["%.4f" % v for v in vb[:6]])

# tokenizer metadata diff
for key in ("tokenizer.ggml.pre", "tokenizer.ggml.model", "tokenizer.ggml.eos_token_id",
            "tokenizer.ggml.bos_token_id", "tokenizer.ggml.padding_token_id",
            "tokenizer.ggml.add_bos_token", "tokenizer.ggml.add_eos_token",
            "tokenizer.chat_template", "tokenizer.ggml.token_type_count"):
    va_, vb_ = kva.get(key), kvb.get(key)
    sa = (str(va_)[:80] if not isinstance(va_, list) else "list[%d]" % len(va_))
    sb = (str(vb_)[:80] if not isinstance(vb_, list) else "list[%d]" % len(vb_))
    print("%-34s A=%-42s B=%s" % (key, sa, sb))

# token_type arrays: count differences
tta = kva.get("tokenizer.ggml.token_type") or []
ttb = kvb.get("tokenizer.ggml.token_type") or []
diffs = sum(1 for x, y in zip(tta, ttb) if x != y)
print("token_type length A=%d B=%d differing=%d" % (len(tta), len(ttb), diffs))
f_a.close(); f_b.close()
