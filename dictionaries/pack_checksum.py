#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
"""D-680: keep the pinned checksums of the language packs in `DownloadSources.kt` in step with the archives.

Every app version downloads the packs from one fixed commit (`PACK_COMMIT`) and knows their SHA-256, so that a later pack
update cannot break an older app.

Usage:
    python pack_checksum.py --update        # write the checksums of the archives in language-packs/ into the registry
    python pack_checksum.py --commit HASH   # set PACK_COMMIT (short hashes are resolved)
    python pack_checksum.py                 # check: does PACK_COMMIT contain exactly the pinned archives, and is it pushed?

A pack round: `--update` and commit it together with the archives, then `--commit HEAD` and commit that, then push both.
The check has to pass before a release.
"""

import argparse
import hashlib
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
REGISTRY = ROOT / "app/src/main/kotlin/de/froehlichmedia/adaptkey/download/DownloadSources.kt"
PIN = re.compile(r'(pack\("([a-z]+)", ")([0-9a-f]*)(")')
COMMIT = re.compile(r'(PACK_COMMIT = ")([0-9a-f]*)(")')


def git(*args):
    return subprocess.run(["git", "-C", str(ROOT), *args], capture_output=True, check=True).stdout


def archive(code):
    return f"language-packs/adaptkey-lang-{code}.zip"


def write(text):
    REGISTRY.write_bytes(text.encode("utf-8"))


def check(text):
    commit = COMMIT.search(text).group(2)
    pins = {match.group(2): match.group(3) for match in PIN.finditer(text)}
    errors = []
    for code, pin in pins.items():
        try:
            actual = hashlib.sha256(git("show", f"{commit}:{archive(code)}")).hexdigest()
        except subprocess.CalledProcessError:
            errors.append(f"{code}: not in commit {commit}")
            continue
        if actual != pin:
            errors.append(f"{code}: commit {commit[:8]} has {actual}, pinned is {pin}")
    if not git("branch", "-r", "--contains", commit, "--list", "origin/main").strip():
        errors.append(f"commit {commit[:8]} is not in origin/main yet; push it before the release")
    print("\n".join(errors) if errors else f"{len(pins)} packs match commit {commit[:8]}")
    return 1 if errors or not pins else 0


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    group = parser.add_mutually_exclusive_group()
    group.add_argument("--update", action="store_true")
    group.add_argument("--commit")
    args = parser.parse_args()
    text = REGISTRY.read_bytes().decode("utf-8")
    if args.update:
        write(PIN.sub(lambda m: m[1] + hashlib.sha256((ROOT / archive(m[2])).read_bytes()).hexdigest() + m[4], text))
        return 0
    if args.commit:
        commit = git("rev-parse", f"{args.commit}^{{commit}}").decode().strip()
        write(COMMIT.sub(lambda m: m[1] + commit + m[3], text))
        return 0
    return check(text)


if __name__ == "__main__":
    sys.exit(main())
