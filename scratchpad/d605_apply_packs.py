# D-605 (Alt assignment follow-up): drop the stale German-derived base copy f=<f-hook> from every
# Latin overlay pack's hints.tsv, set the de pack to exact new-base parity, bump every touched
# version.txt, rebuild each pack zip and verify by reading hints.tsv/version.txt back out of the
# archive. az is deliberately untouched (replace semantics, no overlay).
import subprocess
import sys
from pathlib import Path

BASE = Path(__file__).resolve().parent.parent / "dictionaries"
OUT = Path(__file__).resolve().parent.parent / "language-packs"

STALE_F = "f=\u0192"  # f=<LATIN SMALL LETTER F WITH HOOK> - the old base right corner, copied verbatim

# All overlay packs EXCEPT de (exact parity rewrite below), lv (its f=<low double quote> is the
# language's own typography, not a stale base copy - it stays and wins the right corner per the
# standing rule) and az (replace semantics, untouched).
DROP_F = ["bs", "cs", "da", "es", "et", "fi", "fr", "hr", "hu", "id", "it", "lt", "ms", "nb", "nl",
          "pl", "pt", "ro", "sk", "sv", "sw", "tl", "tr", "uz"]

NEW_DE = "a=\u00e4;d=$;e=\u20ac;f=*;g=-;h=#;k=&;n=\u00f1;o=\u00f6;p=\u03c0;q=@;s=\u00df;u=\u00fc;v=/;x=\u00d7"

# The catalog's pre-D-605 versions (the idempotency anchor for the bump step).
EXPECTED_OLD = {
    "bs": 4, "cs": 4, "da": 4, "es": 4, "et": 4, "fi": 4, "fr": 5, "hr": 4, "hu": 4,
    "id": 3, "it": 4, "lt": 4, "ms": 3, "nb": 4, "nl": 3, "pl": 4, "pt": 5, "ro": 4, "sk": 4,
    "sv": 4, "sw": 3, "tl": 3, "tr": 3, "uz": 3, "de": 60,
}


def read_text(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def write_text(path: Path, text: str) -> None:
    path.write_text(text, encoding="utf-8", newline="")


def bump_version(code: str, expected_old: int) -> int:
    """Returns the pack's NEW version (expected_old + 1), idempotent on a partial re-run."""
    path = BASE / code / "version.txt"
    raw = path.read_bytes()
    crlf = b"\r\n" in raw
    lines = raw.decode("utf-8").splitlines()
    old = int(lines[0].strip())
    if old not in (expected_old, expected_old + 1):
        sys.exit(f"FAIL {code}: version.txt is {old}, expected {expected_old} (or {expected_old + 1})")
    new = expected_old + 1
    if old == expected_old:
        lines[0] = str(new)
        ending = "\r\n" if crlf else "\n"
        text = ending.join(lines)
        if raw.endswith(b"\n"):
            text += ending
        path.write_bytes(text.encode("utf-8"))
    return new


def main() -> None:
    touched = []

    # 1) hints.tsv rewrites (idempotent: a pack already dropped in a previous partial run skips).
    for code in DROP_F:
        path = BASE / code / "hints.tsv"
        raw = path.read_bytes()
        crlf = b"\r\n" in raw
        text = raw.decode("utf-8")
        entries = [e for e in text.strip().split(";") if e]
        stale = [e for e in entries if e.startswith("f=")]
        if stale == []:
            print(f"SKIP {code}: f entry already dropped")
            touched.append(code)
            continue
        if stale != [STALE_F]:
            sys.exit(f"FAIL {code}: expected exactly [{STALE_F}], found {stale}")
        kept = [e for e in entries if not e.startswith("f=")]
        ending = "\r\n" if crlf else "\n"
        write_text(path, ";".join(kept) + ending)
        touched.append(code)

    de_hints = BASE / "de" / "hints.tsv"
    de_raw = de_hints.read_bytes()
    de_ending = "\r\n" if b"\r\n" in de_raw else "\n"
    write_text(de_hints, NEW_DE + de_ending)
    touched.append("de")

    # 2) version.txt bumps.
    bumps = {}
    for code in touched:
        bumps[code] = bump_version(code, EXPECTED_OLD[code])

    # 3) zip rebuilds (each pack's own build_zip.py).
    for code in touched:
        script = BASE / code / "build_zip.py"
        result = subprocess.run(
            [r"C:\Program Files\Python314\python.exe", str(script)],
            capture_output=True, text=True,
        )
        if result.returncode != 0:
            sys.exit(f"FAIL {code}: build_zip.py failed\n{result.stdout}\n{result.stderr}")

    # 4) verify by reading back out of the archives.
    for code in touched:
        archive = OUT / f"adaptkey-lang-{code}.zip"
        import zipfile
        with zipfile.ZipFile(archive) as z:
            hints = z.read("hints.tsv").decode("utf-8").strip()
            version = z.read("version.txt").decode("utf-8").splitlines()[0].strip()
        expected_version = bumps[code]
        if version != str(expected_version):
            sys.exit(f"FAIL {code}: archive version {version} != {expected_version}")
        if code == "de":
            if hints != NEW_DE:
                sys.exit(f"FAIL de: hints mismatch:\n{hints}")
        else:
            if "f=" in hints:
                sys.exit(f"FAIL {code}: archive hints still carry an f entry:\n{hints}")
        print(f"OK {code}: v{version}, f-entry dropped" if code != "de" else f"OK de: v{version}, base parity")

    print(f"\n{len(touched)} packs rebuilt: {', '.join(sorted(touched))}")


if __name__ == "__main__":
    main()
