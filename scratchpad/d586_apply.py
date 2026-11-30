# -*- coding: utf-8 -*-
# D-586 apply: the chip-approved review list (scratchpad/d586_review_list.md, 2026-11-29).
# Raises every approved real word/name/register rare side to ceil(worst_safe_freq/75),
# removes the approved junk classes, then re-scans: any SECONDARY offender a raise created
# (a raised word can become a high-freq safe side for an adjacent word not reviewed before)
# is raised conservatively too (data kept, risk killed) and logged for the round report.
# Runs until the silent class (score >= 0.70) is empty outside GermanRules's blacklist.
# dict.tsv rows are preserved byte-for-byte except the changed frequency column and the
# removed rows; trailing newline kept.
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from d586_decisions import REMOVE, EXEMPT  # noqa: E402
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "dictionaries"))
from confusables_scan import scan  # noqa: E402

AGGRESSIVE_BAR = 0.70
BLACKLIST = {"due", "sue", "ddr", "aks"}  # GermanRules.bundledConfusablesBlacklist()
root = Path(__file__).resolve().parents[1]
dict_path = root / "dictionaries" / "de" / "dict.tsv"

log = []
applied_raises = {}   # word -> new freq
applied_removes = set()
transitive_drops = []
secondary_raises = []

def write_file(freq_updates, dead_words):
    """Write the dict with freq_updates applied and dead_words dropped, row-exact."""
    out = []
    for line in dict_path.read_text(encoding="utf-8").splitlines():
        if not line:
            continue
        parts = line.split("\t")
        word = parts[0]
        if word in dead_words:
            continue
        if word in freq_updates and len(parts) >= 2 and int(parts[1]) != freq_updates[word]:
            parts[1] = str(freq_updates[word])
            line = "\t".join(parts)
        out.append(line)
    dict_path.write_bytes(("\n".join(out) + "\n").encode("utf-8"))

for iteration in range(1, 6):
    silent = [f for f in scan(str(dict_path), "qwertz", 1) if f[0] >= AGGRESSIVE_BAR]
    offenders = defaultdict_data = {}
    for score, risky, rf, safe, sf in silent:
        if risky in BLACKLIST or risky in EXEMPT:
            continue
        offenders.setdefault(risky, []).append((score, safe, sf))
    if not offenders:
        print(f"iteration {iteration}: silent class clean outside the blacklist")
        break
    print(f"iteration {iteration}: {len(silent)} silent pairs / {len(offenders)} rare sides")

    freq_updates, dead_words = {}, set()
    for rare, partners in sorted(offenders.items()):
        if rare in REMOVE and rare not in applied_removes:
            dead_words.add(rare)
            applied_removes.add(rare)
            log.append(f"REMOVE\t{rare}\t{REMOVE[rare]}")
            continue
        if rare in applied_removes:
            continue
        worst = max(sf for _, _, sf in partners)
        target = math.ceil(worst / 75)
        previous = applied_raises.get(rare)
        if previous is not None:
            target = max(target, previous)
        if previous is not None and target <= previous:
            continue  # already at its floor from an earlier iteration
        freq_updates[rare] = target
        applied_raises[rare] = target
        tag = "RAISE" if rare not in REMOVE else "RAISE?"
        if rare not in REMOVE and iteration > 1 and rare not in secondary_raises:
            secondary_raises.append(rare)
            tag = "RAISE-SECONDARY"
        log.append(f"{tag}\t{rare}\t{target}\tworst {partners[0][1]}({worst})")
    if freq_updates or dead_words:
        write_file(freq_updates, dead_words)

# transitive lemma drops (D-573 pattern): rows whose lemma now dangles at a removed word,
# only junk-band rows (freq <= 20), looped until stable
removed_words = {w for w in applied_removes}
while True:
    drops = []
    for line in dict_path.read_text(encoding="utf-8").splitlines():
        if not line:
            continue
        parts = line.split("\t")
        if (len(parts) > 3 and parts[3] and parts[3] in removed_words
                and parts[0] not in removed_words and int(parts[1]) <= 20):
            drops.append((parts[0], parts[3], int(parts[1])))
    if not drops:
        break
    dead = {w for w, _, _ in drops}
    for w, lemma, freq in sorted(drops):
        removed_words.add(w)
        transitive_drops.append((w, lemma, freq))
        log.append(f"REMOVE-TRANSITIVE\t{w}\tfreq {freq}\tdangling lemma {lemma}")
    write_file({}, dead)

# final verification
silent = [f for f in scan(str(dict_path), "qwertz", 1) if f[0] >= AGGRESSIVE_BAR]
residual = [f for f in silent if f[1] not in BLACKLIST]
all_pairs = scan(str(dict_path), "qwertz", 1)
print(f"\nFINAL: {len(silent)} pairs >= 0.70 total; residual outside blacklist: {len(residual)}")
for score, risky, rf, safe, sf in residual[:20]:
    print(f"  RESIDUAL {score:.3f} {risky}({rf}) -> {safe}({sf})")
print(f"chip-only pairs 0.30..0.70 (accepted residual, the EN D-573 policy): "
      f"{len(all_pairs) - len(silent)}")
print(f"raises: {len(applied_raises)} (secondary: {len(secondary_raises)})  "
      f"removes: {len(applied_removes)}  transitive: {len(transitive_drops)}")
if secondary_raises:
    print("secondary raises (not in the approved list, raised conservatively):")
    for w in secondary_raises:
        print(f"  {w} -> {applied_raises[w]}")

log_path = Path(__file__).resolve().parent / "d586_apply_log.tsv"
log_path.write_text("\n".join(log) + "\n", encoding="utf-8")
print(f"log: {log_path} ({len(log)} entries)")
