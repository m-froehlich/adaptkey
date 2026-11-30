# D-605: bump LanguagePackCatalog.kt's version for every touched pack and add the round's comment
# line right before the version field (the D-513 section 7.5 comment shape). Idempotent.
import re
import sys
from pathlib import Path

CATALOG = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "kotlin" / "de" / "froehlichmedia" / "adaptkey" / "dictionary" / "LanguagePackCatalog.kt"

ENUM = {
    "bs": "BOSNIAN", "cs": "CZECH", "da": "DANISH", "de": "GERMAN", "es": "SPANISH",
    "et": "ESTONIAN", "fi": "FINNISH", "fr": "FRENCH", "hr": "CROATIAN", "hu": "HUNGARIAN",
    "id": "INDONESIAN", "it": "ITALIAN", "lt": "LITHUANIAN", "ms": "MALAY", "nb": "NORWEGIAN",
    "nl": "DUTCH", "pl": "POLISH", "pt": "PORTUGUESE", "ro": "ROMANIAN", "sk": "SLOVAK",
    "sv": "SWEDISH", "sw": "SWAHILI", "tl": "TAGALOG", "tr": "TURKISH", "uz": "UZBEK",
}

OLD_VERSIONS = {
    "bs": 4, "cs": 4, "da": 4, "de": 60, "es": 4, "et": 4, "fi": 4, "fr": 5, "hr": 4,
    "hu": 4, "id": 3, "it": 4, "lt": 4, "ms": 3, "nb": 4, "nl": 3, "pl": 4, "pt": 5,
    "ro": 4, "sk": 4, "sv": 4, "sw": 3, "tl": 3, "tr": 3, "uz": 3,
}

HOOK = "\u0192"


def comment_for(code: str, old: int) -> str:
    new = old + 1
    bump = f"version.txt {old} -> {new}, pack rebuilt and verified by reading hints.tsv/version.txt back out of the archive, LanguagePackCatalog version {old} -> {new}."
    if code == "de":
        return (f"// D-605 (Alt assignment follow-up): hints.tsv back to exact base-map parity - f={HOOK} -> f=*, "
                f"the new g=- and v=/ right corners added (c stays out: its + is the code-side left corner). {bump}")
    return (f"// D-605 (Alt assignment follow-up): the stale German-derived base copy f={HOOK} dropped from the delta "
            f"- f now releases the base's * with the {HOOK} as its code-side left corner. {bump}")


def main() -> None:
    text = CATALOG.read_text(encoding="utf-8")
    for code, enum in ENUM.items():
        old = OLD_VERSIONS[code]
        pattern = re.compile(
            r"(Language\." + enum + r",\n\s*\"[^\"]*\",\n)((?:\s*//[^\n]*\n)*)(\s*)version = (\d+),"
        )
        match = pattern.search(text)
        if not match:
            sys.exit(f"FAIL {code}: entry block not found")
        current = int(match.group(4))
        if f"D-605 (Alt assignment follow-up)" in match.group(2):
            print(f"SKIP {code}: already bumped (version = {current})")
            if current != old + 1:
                sys.exit(f"FAIL {code}: bumped comment present but version is {current}, expected {old + 1}")
            continue
        if current != old:
            sys.exit(f"FAIL {code}: catalog version is {current}, expected {old}")
        replacement = match.group(1) + match.group(2) + match.group(3) + comment_for(code, old) + "\n" + match.group(3) + f"version = {old + 1},"
        text = text[:match.start()] + replacement + text[match.end():]
        print(f"OK {code}: catalog version {old} -> {old + 1}")
    CATALOG.write_text(text, encoding="utf-8", newline="")
    print("\nLanguagePackCatalog.kt updated")


if __name__ == "__main__":
    main()
