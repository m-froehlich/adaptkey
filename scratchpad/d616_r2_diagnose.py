# -*- coding: utf-8 -*-
"""
D-616.2 (Q07/en) — Wegwerf-Diagnosetest (§481-Präzedenz, D-466: erst die echten
Zahlen, dann die Datenänderung).

Nur lesend gegen die gebündelten Assets:
  app/src/main/assets/en/dict.tsv    (word <TAB> freq <TAB> TAGS [<TAB> lemma])
  app/src/main/assets/en/bigram.tsv  (prev <TAB> next <TAB> count)

Nachbau der Live-Mathematik aus CorrectionConfidence.kt / AutocorrectAggressiveness.kt:
  - forKnownWordOverride: cost > 1 -> 0.0; ratio = candFreq / typedFreq;
    ratioFactor = ln(ratio) / ln(500)  (REQUIRED_OVERRIDE_RATIO, D-353)
  - forUnknownToken: costFactor (<=1: 1.0, sonst 0.85) * frequencyFactor
    (non-noun: ln(freq)/ln(25), noun-like: ln(freq)/ln(2000)); FirstKeyNeighbourBonus
    0.10 vor dem Cap; Caps: PREFIX 0.55, DIGIT-SUFFIX 0.72
  - Schwellen: CAUTIOUS 0.90/0.40, MEDIUM 0.75/0.30, AGGRESSIVE 0.70/0.20 (auto/chip)
  - Marge-Referenzfälle: Ohren/Ihren 70x (~0.68) ueberschreitet NIRGENDWO auto,
    ddr/der 228x (~0.87) und due/die (37.000x+) raeumen (D-353-Kalibrierung).

ACHTUNG Proxy: der Kostenwert hier ist pures Levenshtein — die Runtime rechnet mit
D-28-INDEL-Kosten plus Tastatur-Nähe. Abweichungen sind im Befund zu vermerken;
die verbindliche Messung ist der Evaluation-Test, nie dieses Skript.

Aufruf:
  python scratchpad/d616_r2_diagnose.py TYPED [--against GOT] [--context WORD]
"""

import argparse
import math
import sys
from collections import Counter
from pathlib import Path

REPO = Path(__file__).resolve().parent.parent
DICT = REPO / "app" / "src" / "main" / "assets" / "en" / "dict.tsv"
BIGRAM = REPO / "app" / "src" / "main" / "assets" / "en" / "bigram.tsv"

LN = math.log
REQ_OVERRIDE_RATIO = 500.0
REFERENCE_FREQUENCY = 25.0
NOUN_REFERENCE_FREQUENCY = 2000.0
COST_PENALTY = 0.85
FIRST_KEY_NEIGHBOUR_BONUS = 0.10
PREFIX_CAP = 0.55
DIGIT_CAP = 0.72
LEVELS = [("CAUTIOUS", 0.90, 0.40), ("MEDIUM", 0.75, 0.30), ("AGGRESSIVE", 0.70, 0.20)]

# PLAUSIBLE_GERMAN_PREFIXES, wortgetreu aus CorrectionConfidence.kt (wird sprach-
# unabhängig angewandt — auch für en, exakt wie die Runtime).
GERMAN_PREFIXES = ["ab", "an", "auf", "aus", "be", "bei", "durch", "ein", "emp", "ent",
                   "er", "ge", "hinter", "los", "mit", "nach", "ob", "um", "unter", "ver",
                   "vor", "weg", "wider", "zer", "zu", "über", "voll", "wieder", "miss", "ur"]


def out(s):
    print(s)


def load_dict():
    exact, fold = {}, {}
    with DICT.open(encoding="utf-8") as fh:
        for line in fh:
            line = line.rstrip("\n")
            if not line:
                continue
            parts = line.split("\t")
            word, freq, tags = parts[0], int(parts[1]), parts[2]
            lemma = parts[3] if len(parts) > 3 else None
            row = (freq, tags, lemma)
            exact.setdefault(word, []).append(row)
            fold.setdefault(word.lower(), []).append(row)
    return exact, fold


def load_bigrams():
    prev_next, as_prev, as_next = Counter(), Counter(), Counter()
    with BIGRAM.open(encoding="utf-8") as fh:
        for line in fh:
            line = line.rstrip("\n")
            if not line:
                continue
            p, n, c = line.split("\t")[:3]
            c = int(c)
            prev_next[(p.lower(), n.lower())] += c
            as_prev[p.lower()] += c
            as_next[n.lower()] += c
    return prev_next, as_prev, as_next


def noun_like(tags):
    t = tags.upper()
    return "NOUN" in t  # deckt NOUN und PROPER_NOUN (Substring), wie PartOfSpeech.NOUN/PROPER_NOUN


def freq_factor(freq, is_noun):
    ref = NOUN_REFERENCE_FREQUENCY if is_noun else REFERENCE_FREQUENCY
    return min(1.0, max(0.0, LN(max(freq, 1)) / LN(ref)))


def ratio_factor(ratio):
    if ratio <= 1.0:
        return 0.0
    return min(1.0, max(0.0, LN(ratio) / LN(REQ_OVERRIDE_RATIO)))


def prefix_shifts(typed_lc, cand_lc):
    hits = [p for p in GERMAN_PREFIXES if typed_lc.startswith(p)]
    if not hits:
        return False
    prefix = max(hits, key=len)
    return not cand_lc.startswith(prefix)


def capped(raw, shifts, digit_end):
    r = raw
    if shifts:
        r = min(r, PREFIX_CAP)
    if digit_end:
        r = min(r, DIGIT_CAP)
    return r


def lev(a, b):
    if a == b:
        return 0
    prev = list(range(len(b) + 1))
    for i, ca in enumerate(a, 1):
        cur = [i]
        for j, cb in enumerate(b, 1):
            cur.append(min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (ca != cb)))
        prev = cur
    return prev[-1]


def report_word(name, exact, fold):
    out(f"\n== Wortbericht: {name!r} ==")
    rows = exact.get(name, [])
    if rows:
        for freq, tags, lemma in rows:
            out(f"  exakt      : freq {freq:>7,}  tags {tags:<28}" + (f" lemma -> {lemma}" if lemma else ""))
    flc = name.lower()
    frows = fold.get(flc, [])
    if frows:
        for freq, tags, lemma in frows:
            mark = "fold-lc    :" if not rows else "fold-lc    :"
            out(f"  {mark} freq {freq:>7,}  tags {tags:<28}" + (f" lemma -> {lemma}" if lemma else ""))
    if not rows and not frows:
        out("  NICHT im Woerterbuch (weder exakt noch case-gefaltet) — Missing-Word-Evidenz,")
        out("  sofern der Kontext es als erwartetes Standalone-Wort stuetzt (D-584-Attestation pruefen).")


def report_context(word, prev_next, as_prev, as_next):
    w = word.lower()
    out(f"\n-- Bigramm-Attestation fuer {word!r} (case-gefaltet, Runtime-Semantik) --")
    out(f"  als prev: {as_prev.get(w, 0):>9,}  |  als next: {as_next.get(w, 0):>9,}")
    tops_prev = [(p, c) for (p, n), c in prev_next.items() if n == w]
    tops_prev.sort(key=lambda x: -x[1])
    tops_next = [(n, c) for (p, n), c in prev_next.items() if p == w]
    tops_next.sort(key=lambda x: -x[1])
    if tops_prev:
        out("  Top-Vorgaenger: " + ", ".join(f"{p}({c:,})" for p, c in tops_prev[:5]))
    if tops_next:
        out("  Top-Nachfolger: " + ", ".join(f"{n}({c:,})" for n, c in tops_next[:5]))
    if not tops_prev and not tops_next:
        out("  keine bigram-Attestation — Add braucht die D-584-Floor-Regel (freq = max(mass, 200)).")


def neighbours(word, fold, limit=15):
    w = word.lower()
    out(f"\n-- Cost-1-Nachbarn (Levenshtein-Proxy) von {word!r} im en-Woerterbuch --")
    hits = []
    for cand, rows in fold.items():
        if cand == w:
            continue
        d = lev(w, cand)
        if d == 1:
            freq, tags, _lemma = rows[0]
            hits.append((freq, cand, tags))
    hits.sort(reverse=True)
    if not hits:
        out("  keine.")
    for freq, cand, tags in hits[:limit]:
        out(f"  {cand:<20} freq {freq:>8,}  {tags}")
    if len(hits) > limit:
        out(f"  ... {len(hits) - limit} weitere")
    return hits


def pair_analysis(typed, got, exact, fold):
    out(f"\n== Paar-Analyse: getippt {typed!r} -> bekommen {got!r} ==")
    t_exact = exact.get(typed, [])
    t_fold = fold.get(typed.lower(), [])
    g_exact = exact.get(got, [])
    g_fold = fold.get(got.lower(), [])
    t_freq = (t_exact or t_fold or [(0, "", None)])[0][0]
    t_tags = (t_exact or t_fold or [(0, "", None)])[0][1]
    g_freq = (g_exact or g_fold or [(0, "", None)])[0][0]
    g_tags = (g_exact or g_fold or [(0, "", None)])[0][1]
    out(f"  getippt: {'im Dict' if (t_exact or t_fold) else 'NICHT im Dict'}"
        f" (freq {t_freq:,}, {t_tags or '-'})")
    out(f"  bekommen: {'im Dict' if (g_exact or g_fold) else 'NICHT im Dict'}"
        f" (freq {g_freq:,}, {g_tags or '-'})")
    cost = lev(typed.lower(), got.lower())
    out(f"  Kosten (Levenshtein-Proxy): {cost}")
    shifts = prefix_shifts(typed.lower(), got.lower())
    digit_end = typed.lower()[-1:].isdigit()
    known = bool(t_exact or t_fold)
    if known:
        conf = 0.0 if cost > 1 else capped(ratio_factor(g_freq / max(t_freq, 1)), shifts, False)
        ratio = g_freq / max(t_freq, 1)
        out(f"  forKnownWordOverride: ratio {ratio:,.1f}x -> ratioFactor {ratio_factor(ratio):.3f}"
            f" -> confidence {conf:.3f}" + ("  [prefix-cap aktiv]" if shifts else ""))
    else:
        raw = (1.0 if cost <= 1 else COST_PENALTY) * freq_factor(g_freq, noun_like(g_tags))
        conf = capped(raw, shifts, digit_end)
        out(f"  forUnknownToken: freqFactor {freq_factor(g_freq, noun_like(g_tags)):.3f}"
            f" ({'noun' if noun_like(g_tags) else 'non-noun'}) x costFactor"
            f" {1.0 if cost <= 1 else COST_PENALTY} -> confidence {conf:.3f}"
            + ("  [prefix-cap]" if shifts else "") + ("  [digit-cap]" if digit_end else ""))
    out("  Schwellen (auto/chip):")
    for name, auto, chip in LEVELS:
        verdict_auto = "AUTO-APPLY moeglich" if conf >= auto else "kein silent"
        out(f"    {name:<9} auto {auto:.2f}  chip {chip:.2f}  -> {verdict_auto}")
    if conf >= 0.70:
        out("  !! Ueber der AGGRESSIVE-Schwelle — Marge pruefen: bestätigt-schlechte Faelle (Ohren/Ihren")
        out("     70x ~ 0.68) muessen UNTER jeder auto-Schwelle bleiben (D-353-Floor).")
    else:
        out("  Unter AGGRESSIVE-auto 0.70 — im Marge-Band der bestätigt-schlechten Faelle.")


def main():
    try:
        sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    except Exception:
        pass
    ap = argparse.ArgumentParser()
    ap.add_argument("typed")
    ap.add_argument("--against", default=None)
    ap.add_argument("--context", default=None, help="Bigramm-Attestation fuer dieses Wort")
    ap.add_argument("--neighbours", action="store_true")
    args = ap.parse_args()

    exact, fold = load_dict()
    out(f"dict.tsv: {sum(len(v) for v in exact.values()):,} Zeilen, "
        f"{len(fold):,} case-gefaltete Schluessel")
    report_word(args.typed, exact, fold)
    if args.context:
        pn, ap_, an = load_bigrams()
        report_word(args.context, exact, fold)
        report_context(args.context, pn, ap_, an)
    if args.neighbours:
        neighbours(args.typed, fold)
    if args.against:
        pair_analysis(args.typed, args.against, exact, fold)
        neighbours(args.typed, fold)


if __name__ == "__main__":
    main()
