# D-586 analysis (M6, the DE confusables audit after the EN D-573 precedent).
# Runs the repo's own confusables_scan over the CURRENT de dict.tsv on the QWERTZ grid
# and dumps: (a) the full pair census by tier, (b) every pair at/above the AGGRESSIVE
# auto bar 0.70 (the silent-autocorrect class - the audit's target population).
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "dictionaries"))
from confusables_scan import scan, CHIP_OFFER, MEDIUM_AUTO_APPLY  # noqa: E402

AGGRESSIVE_BAR = 0.70  # AutocorrectAggressiveness.AGGRESSIVE.autoApplyThreshold - read, not guessed

dict_path = Path(__file__).resolve().parents[1] / "dictionaries" / "de" / "dict.tsv"
out_dir = Path(__file__).resolve().parent

findings = scan(str(dict_path), "qwertz", 1)
print(f"total candidate pairs (>= chip-offer {CHIP_OFFER}): {len(findings)}")

silent = [f for f in findings if f[0] >= AGGRESSIVE_BAR]
medium = [f for f in findings if f[0] >= MEDIUM_AUTO_APPLY]
print(f"pairs >= MEDIUM 0.75 (AUTO-APPLY RISK): {len(medium)}")
print(f"pairs >= AGGRESSIVE 0.70 (silent class, the audit's target): {len(silent)}")
print(f"pairs chip-only (0.30..0.70): {len(findings) - len(silent)}")

# distinct rare sides of the silent class + how often each appears
rare_words = {}
for score, risky, risky_f, safe, safe_f in silent:
    rare_words.setdefault(risky, []).append((score, safe, safe_f))
print(f"distinct rare sides in the silent class: {len(rare_words)}")

with (out_dir / "d586_pairs_silent.tsv").open("w", encoding="utf-8", newline="") as f:
    f.write("score\trare\trare_freq\tsafe\tsafe_freq\tceil_safe_75\n")
    for score, risky, risky_f, safe, safe_f in sorted(silent, key=lambda x: -x[0]):
        f.write(f"{score:.4f}\t{risky}\t{risky_f}\t{safe}\t{safe_f}\t{-(-safe_f // 75)}\n")

with (out_dir / "d586_rare_sides.tsv").open("w", encoding="utf-8", newline="") as f:
    f.write("rare\trare_freq\tpair_count\tworst_score\tpartners\n")
    for w, partners in sorted(rare_words.items(), key=lambda kv: (-len(kv[1]), -max(p[0] for p in kv[1]))):
        partners_s = "; ".join(f"{s}>{safe}({sf})" for s, safe, sf in partners)
        f.write(f"{w}\t{rare_words[w][0][0] if False else ''}\t{len(partners)}\t{max(p[0] for p in partners):.4f}\t{partners_s}\n")

# the four currently-blacklisted words: their pairs must be exempt
blacklist = {"due", "sue", "ddr", "aks"}
bl_pairs = [x for x in silent if x[1] in blacklist]
print(f"silent-class pairs whose rare side is on the existing blacklist: {len(bl_pairs)}")
for score, risky, rf, safe, sf in bl_pairs:
    print(f"  blacklist-exempt: {score:.3f} {risky}({rf}) -> {safe}({sf})")

top_n = 60
print("\nTOP silent-class pairs by score:")
for score, risky, rf, safe, sf in silent[:top_n]:
    print(f"  {score:.3f}  {risky}({rf}) -> {safe}({sf})  ceil(safe/75)={-(-sf // 75)}")
