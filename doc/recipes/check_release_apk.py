"""Checks a release APK for everything that has made F-Droid's reproducible build fail before.

Usage: python doc/recipes/check_release_apk.py <AdaptKey.apk> [<second AdaptKey.apk>]

One APK: no vcs or dependency entries; in every native library no absolute path, no path with a backslash,
no .comment, no build id, 16-KB pages on arm64. Two APKs: additionally both must be byte-identical.
Exit code 0 means everything passed.
"""
import hashlib
import re
import struct
import sys
import zipfile

STRINGS = re.compile(rb"[ -~]{4,}")
ABSOLUTE_PATH = re.compile(rb"(?<![A-Za-z0-9])[A-Za-z]:[\\/][A-Za-z0-9_.\\/ -]{3,}|/home/|/Users/|workspace-ai|adapt-key|vagrant|\.cxx", re.I)
SOURCE_FILE = re.compile(rb"\.(cpp|cc|c|h|hpp|inc)\b")
# Comes prebuilt with the NDK, so its own compiler banner and build id are the same on every machine.
PREBUILT = "libc++_shared.so"
PAGE_SIZE = 16384
PT_LOAD = 1


def read_elf(data):
    """Returns the section names and the alignments of all loaded segments."""
    if data[4] == 2:
        ph_offset, sh_offset = struct.unpack_from("<QQ", data, 32)
        ph_size, ph_count, sh_size, sh_count, names_index = struct.unpack_from("<HHHHH", data, 54)
        section_format, segment_format, align_index = "<IIQQQQ", "<IIQQQQQQ", 7
    else:
        ph_offset, sh_offset = struct.unpack_from("<II", data, 28)
        ph_size, ph_count, sh_size, sh_count, names_index = struct.unpack_from("<HHHHH", data, 42)
        section_format, segment_format, align_index = "<IIIIII", "<IIIIIIII", 7
    names_start = struct.unpack_from(section_format, data, sh_offset + names_index * sh_size)[4]
    names = []
    for i in range(sh_count):
        start = names_start + struct.unpack_from("<I", data, sh_offset + i * sh_size)[0]
        names.append(data[start:data.index(b"\0", start)].decode())
    segments = [struct.unpack_from(segment_format, data, ph_offset + i * ph_size) for i in range(ph_count)]
    return names, [s[align_index] for s in segments if s[0] == PT_LOAD]


def check(path):
    """Prints the checked libraries of one APK and returns the problems found."""
    problems = []
    with open(path, "rb") as file:
        print(path, "sha256", hashlib.sha256(file.read()).hexdigest())
    with zipfile.ZipFile(path) as apk:
        names = apk.namelist()
        libraries = [n for n in names if n.endswith(".so")]
        print(f"  {len(names)} entries, {len(libraries)} native libraries")
        if not libraries:
            problems.append("no native libraries found")
        problems += [f"{n}: vcs or dependency entry" for n in names if "version-control" in n or "dependenc" in n.lower()]
        for name in names:
            if not name.endswith((".so", ".dex")):
                continue
            data = apk.read(name)
            strings = STRINGS.findall(data)
            found = [s for s in strings if ABSOLUTE_PATH.search(s)]
            found += [s for s in strings if b"\\" in s and SOURCE_FILE.search(s)] if name.endswith(".so") else []
            if found:
                problems.append(f"{name}: {len(found)} machine-dependent paths, e.g. {found[0][:120].decode()}")
            if name.endswith(".so"):
                sections, alignments = read_elf(data)
                print(f"  {name} {hashlib.sha256(data).hexdigest()[:16]}")
                if not name.endswith(PREBUILT):
                    problems += [f"{name}: section {s}" for s in (".comment", ".note.gnu.build-id") if s in sections]
                if "arm64" in name and min(alignments) < PAGE_SIZE:
                    problems.append(f"{name}: page alignment {min(alignments)} instead of {PAGE_SIZE}")
    return problems


def compare(first, second):
    """Returns the entries in which two APKs differ."""
    with open(first, "rb") as a, open(second, "rb") as b:
        if a.read() == b.read():
            print("Both APKs are byte-identical.")
            return []
    with zipfile.ZipFile(first) as a, zipfile.ZipFile(second) as b:
        in_a, in_b = set(a.namelist()), set(b.namelist())
        differing = sorted(in_a ^ in_b) + sorted(n for n in in_a & in_b if a.read(n) != b.read(n))
    return [f"the APKs differ in: {', '.join(differing) or 'zip structure or signature only'}"]


def main():
    paths = sys.argv[1:]
    if len(paths) not in (1, 2):
        sys.exit(__doc__)
    problems = [p for path in paths for p in check(path)]
    if len(paths) == 2:
        problems += compare(*paths)
    print("\n".join(["FAILED"] + problems) if problems else "PASSED")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
