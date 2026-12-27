# -*- coding: utf-8 -*-
"""Reads the F32 norm weights from a GGUF (official instruct) for the range check."""
import struct
import sys
import array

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

path = sys.argv[1] if len(sys.argv) > 1 else r"C:\Users\mfroehlich\AppData\Local\Temp\opencode\official-instruct-Q8_0.gguf"
tensors = {}
data_start = None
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

for name in ("blk.0.attn_norm.weight", "blk.0.attn_k_norm.weight", "blk.27.attn_norm.weight", "blk.27.attn_k_norm.weight", "output_norm.weight"):
    dims, ftype, offset = tensors[name]
    count = 1
    for d in dims:
        count *= d
    f = open(path, "rb")
    f.seek(data_start + offset)
    if ftype == 0:
        a = array.array("f"); a.frombytes(f.read(count * 4))
        vals = list(a)
        typ = "F32"
    else:
        a = array.array("H"); a.frombytes(f.read(count * 2))
        vals = []
        for h in a:
            s = h & 0x8000
            e = (h >> 10) & 0x1F
            m = h & 0x3FF
            v = (1.0 + m / 1024.0) * (2.0 ** (e - 15)) if e else 0.0
            vals.append(-v if s else v)
        typ = "F16"
    f.close()
    mean = sum(vals) / count
    std = (sum((v - mean) ** 2 for v in vals) / count) ** 0.5
    mx = max(abs(v) for v in vals)
    print("%-28s %-4s n=%d mean=%+.4f std=%.4f max|v|=%.3f first=%s" % (name, typ, count, mean, std, mx, ["%.3f" % v for v in vals[:4]]))
