# -*- coding: utf-8 -*-
"""Minimal GGUF metadata reader: dumps the key-value block of a GGUF file."""
import struct
import sys

TYPES = {0: "u8", 1: "i8", 2: "u16", 3: "i16", 4: "u32", 5: "i32", 6: "f32", 7: "bool",
         8: "str", 9: "arr", 10: "u64", 11: "i64", 12: "f64"}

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
            return [read_str(f) for _ in range(min(count, 300000))]
        vals = []
        for _ in range(min(count, 300000)):
            vals.append(read_value(f, etype))
        return vals
    if vtype == 10: return struct.unpack("<Q", f.read(8))[0]
    if vtype == 11: return struct.unpack("<q", f.read(8))[0]
    if vtype == 12: return struct.unpack("<d", f.read(8))[0]
    raise SystemExit("unknown value type %d" % vtype)

def dump(path, limit_tokens=None):
    with open(path, "rb") as f:
        magic = f.read(4)
        assert magic == b"GGUF", magic
        version = struct.unpack("<I", f.read(4))[0]
        tensor_count = struct.unpack("<Q", f.read(8))[0]
        kv_count = struct.unpack("<Q", f.read(8))[0]
        print("version=%d tensors=%d kv_pairs=%d" % (version, tensor_count, kv_count))
        for _ in range(kv_count):
            key = read_str(f)
            vtype = struct.unpack("<I", f.read(4))[0]
            val = read_value(f, vtype)
            shown = val
            if isinstance(val, list):
                shown = "[len=%d] %s" % (len(val), val[:8] if key.endswith(".tokens") else val[:12])
            print("%-52s %-4s %s" % (key, TYPES.get(vtype, vtype), str(shown)[:220]))

if __name__ == "__main__":
    dump(sys.argv[1])
