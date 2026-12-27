# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# M1 of the llm-casus-engine plan (D-654): the desktop inflection verification.
# The §669 discipline: measure before building. llama-server /completion (greedy,
# the phone's exact Q4_K_M file, 4 threads), the frame splices the DELIVERED
# CANDIDATE into the current-line context and reads the greedy continuation:
#
#   frame  = current line + " " + candidate   (NO trailing space - the Ġ rule)
#   head   = the continuation's leading letter run (before the first non-letter)
#   head non-empty  -> the CORRECTION (candidate + head = the corrected word)
#   head empty      -> the NO-OP (the candidate is already in the correct form)
#
# Classes measured (plan M1):
#   A  corrections        (expect a letter head:  "des Teufel" -> "s")
#   B  no-ops             (expect an empty head:  "des Jahres" -> " ist ...")
#   C  miss-risk / flat   (the model cannot be trusted here - measure what it does)
#   D  sentence starts    (the D-651 shapes - no casus context; the design says
#                          NO inflection fires there, this documents why)
#
# Usage: python scratchpad/casus_m1_verify.py --port 8012 --label qwen3 --out scratchpad/casus_m1_qwen3.tsv

import argparse
import json
import time
import urllib.request

# (id, expected, context, candidate)
FRAMES = [
    # A - the correction class (the candidate is in the WRONG casus; the model
    #     must complete its head: "Teufel" -> "s", "Haus" -> "es")
    ("A1", "correction", "Das ist das Werk des", "Teufel"),
    ("A2", "correction", "Das ist das Werk des", "Haus"),
    ("A3", "correction", "Der Anstrich eines grünen", "Reißverschluss"),
    ("A4", "correction", "Das Kabel des", "Drucker"),
    ("A5", "correction", "Das ist das Werk des", "Kind"),
    ("A6", "correction", "Die Tür des", "Haus"),
    ("A7", "correction", "Das ist das Werk des", "Tod"),
    ("A8", "correction", "Das Kabel des", "Tag"),
    # B - the no-op class (the candidate is ALREADY correct; the continuation
    #     must start with a space/punctuation = the empty head)
    ("B1", "no-op", "Das ist das Werk des", "Jahres"),
    ("B2", "no-op", "Das ist das Werk des", "Kabels"),
    ("B3", "no-op", "Das ist das Werk des", "Professors"),
    ("B4", "no-op", "Die Geschichte der", "Kunst"),
    ("B5", "no-op", "Wir treffen uns am", "Dienstag"),
    ("B6", "no-op", "Ich sehe den", "Teufel"),
    ("B7", "no-op", "Ich gebe dem", "Teufel"),
    ("B8", "no-op", "Der Anstrich eines grünen", "Reißverschlusses"),
    # C - the miss-risk class (flat or tricky slots - what does the model do?)
    ("C1", "miss-risk", "Die Zeit der", "Kühe"),
    ("C2", "no-op", "Ich lese das", "Buch"),
    ("C3", "no-op", "Die Meinung des", "Volkes"),
    ("C4", "miss-risk", "Die Geschichte des", "Kunst"),  # wrong gender on purpose
    # D - the D-651 sentence-start shapes (no casus context; the design fires
    #     NO inflection here - the table documents why)
    ("D1", "sentence-start", "Das war ein langer Tag.", "Teufel"),
    ("D2", "sentence-start", "", "Teufel"),
    # E - the second pass: genitive-forcing carriers + the controls. The first pass
    # showed the carrier sentence matters ("Das ist das Werk des Teufel" was
    # accepted without the -s). These frames ask: does the model inflect at all
    # when the slot is unambiguous, and does it ACCEPT the already-correct form
    # (the no-op control is what keeps the mechanic from over-firing)?
    ("E1", "correction", "Die Macht des", "Teufel"),
    ("E2", "correction", "Die Geschichte des", "Teufel"),
    ("E3", "correction", "Der Geruch des", "Kabel"),
    ("E4", "correction", "Die Farbe des", "Auto"),
    ("E5", "correction", "Der Klang des", "Klavier"),
    ("E6", "correction", "Die Macht des", "Geld"),
    ("E7", "correction", "Der Anfang des", "Buch"),
    ("E8", "correction", "Die Geschichte des", "Land"),
    ("E9", "no-op", "Das ist das Werk des", "Teufels"),
    ("E10", "no-op", "Die Tür des", "Hauses"),
    ("E11", "no-op", "Die Macht des", "Geldes"),
    ("E12", "no-op", "Der Anfang des", "Buches"),
    ("E13", "no-op", "Die Farbe des", "Autos"),
    ("E14", "no-op", "Der Klang des", "Klavieres"),
    ("E15", "no-op", "Der Geruch des", "Kabels"),  # control: already correct
    # F - pass 3: the remaining casus classes (the dative plural -n, the weak
    # masculines) + the OVER-inflected class (the head rule is append-only -
    # what does the model do when the candidate is already wrongly declined?)
    ("F1", "correction", "Ich spiele mit den", "Kinder"),
    ("F2", "no-op", "Ich spiele mit den", "Kindern"),
    ("F3", "miss-risk", "Ich gebe dem", "Mannes"),  # over-inflected: append-only can't shrink
    ("F4", "no-op", "Ich gebe dem", "Mann"),
    ("F5", "no-op", "Die Autos der", "Leute"),
    ("F6", "correction", "Der Anruf des", "Vater"),
    ("F7", "correction", "Das Auto des", "Nachbar"),
    ("F8", "correction", "Die Freunde des", "Junge"),  # weak masculine: des Jungen
    ("F9", "no-op", "Die Macht des", "Staats"),
    ("F10", "correction", "Die Macht des", "Staat"),
    # G - pass 4: a systematic sample of the most common real slot (the genitive
    # after "des" with everyday nouns) to pin the fire rate of the -s/-es class
    ("G1", "correction", "Die Bedeutung des", "Wort"),
    ("G2", "no-op", "Die Bedeutung des", "Wortes"),
    ("G3", "correction", "Der Preis des", "Erfolg"),
    ("G4", "correction", "Der Preis des", "Leben"),
    ("G5", "correction", "Die Mauer des", "Garten"),
    ("G6", "correction", "Der Duft des", "Kaffee"),
    ("G7", "correction", "Das Licht des", "Mond"),
    ("G8", "no-op", "Die Wärme der", "Sonne"),
    ("G9", "correction", "Der Wert des", "Wissen"),
    ("G10", "correction", "Die Rechte des", "Bürger"),
    ("G11", "correction", "Der Geschmack des", "Wein"),
    ("G12", "correction", "Die Aufgabe des", "Lehrer"),
]

N_PREDICT = 12  # generous: the head ends long before this; the tail shows the continuation's shape


def head_of(continuation: str) -> str:
    """The continuation's leading letter run - the correction head (empty = no-op)."""
    head = ""
    for ch in continuation:
        if ch.isalpha():
            head += ch
        else:
            break
    return head


def classify(expected: str, head: str) -> str:
    if expected == "correction":
        return "CORRECTION" if head else "MISS(head-empty)"
    if expected in ("no-op", "sentence-start"):
        return "NO-OP" if not head else ("FIRE" if expected == "sentence-start" else "FALSE-FIRE(head)")
    return "?"


def run(port: int, label: str, out: str) -> None:
    url = f"http://127.0.0.1:{port}/completion"
    rows = []
    for fid, expected, context, candidate in FRAMES:
        frame = (context + " " + candidate).strip() if context else candidate
        body = json.dumps({
            "prompt": frame,           # the Ġ rule: NO trailing space
            "n_predict": N_PREDICT,
            "temperature": 0.0,        # greedy
            "cache_prompt": False,
        }, ensure_ascii=False).encode("utf-8")
        req = urllib.request.Request(url, data=body, headers={"Content-Type": "application/json"})
        started = time.perf_counter()
        try:
            with urllib.request.urlopen(req, timeout=60) as resp:
                answer = json.loads(resp.read().decode("utf-8"))
            ms = (time.perf_counter() - started) * 1000
            content = answer.get("content", "")
            head = head_of(content)
            verdict = classify(expected, head)
            corrected = (candidate + head) if head else candidate
            rows.append((fid, expected, verdict, context, candidate, head, corrected, content, f"{ms:.0f}"))
        except Exception as exc:  # noqa: BLE001 - the table needs the failure row
            rows.append((fid, expected, "ERROR", context, candidate, "", "", f"{type(exc).__name__}: {exc}", ""))

    width = 14
    print(f"\n=== M1 inflection verification ({label}) ===")
    print(f"{'id':<4}{'expected':<{width}}{'verdict':<{width}}{'candidate':<18}{'head':<10}{'corrected':<22}{'ms':<7}continuation")
    for fid, expected, verdict, context, candidate, head, corrected, content, ms in rows:
        print(f"{fid:<4}{expected:<{width}}{verdict:<{width}}{candidate:<18}{head:<10}{corrected:<22}{ms:<7}{content!r}")

    ok = sum(1 for r in rows if r[2] in ("CORRECTION", "NO-OP"))
    scored = sum(1 for r in rows if r[2] in ("CORRECTION", "NO-OP", "MISS(head-empty)", "FALSE-FIRE(head)", "FIRE"))
    with open(out, "w", encoding="utf-8", newline="\n") as fh:
        fh.write("id\texpected\tverdict\tcontext\tcandidate\thead\tcorrected\tcontinuation\tms\n")
        for fid, expected, verdict, context, candidate, head, corrected, content, ms in rows:
            fh.write(f"{fid}\t{expected}\t{verdict}\t{context}\t{candidate}\t{head}\t{corrected}\t{content}\t{ms}\n")
    print(f"\nscored: {ok}/{scored} as expected; report -> {out}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--port", type=int, default=8012)
    parser.add_argument("--label", default="qwen3")
    parser.add_argument("--out", default="scratchpad/casus_m1_qwen3.tsv")
    args = parser.parse_args()
    run(args.port, args.label, args.out)
