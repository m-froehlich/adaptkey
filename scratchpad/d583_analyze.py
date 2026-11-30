# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
# D-583 (M3) bestandsanalyse: kuratierter Kandidatenkatalog gegen den aktuellen dict.tsv-Stand.
# Nur lesen - schreibt scratchpad/d583_candidates_status.tsv als Grundlage fuer die Review-Liste.

import io
from pathlib import Path

DICT = Path("dictionaries/de/dict.tsv")

# (word, pos, floor, lemma) - floor = angestrebte Mindestfrequenz (Rangliste, D-571-Muster).
# Anhebung heisst: Zeile existiert -> freq = max(ist, floor), POS bleibt.
CANDIDATES = [
    # A) Gruss/Abschluss/Bedanken
    ("danke", "OTHER", 15000, ""),          # Anhebung (ist 49, NOUN,VERB,OTHER)
    ("bitte", "OTHER", 15000, ""),          # NEU lowercase (NOUN "Bitte" existiert)
    ("hallo", "OTHER", 10000, ""),          # Anhebung (ist 165)
    ("tschüss", "OTHER", 10000, ""),        # NEU
    ("tschau", "OTHER", 6000, ""),          # NEU
    ("ciao", "OTHER", 6000, ""),            # NEU
    ("moin", "OTHER", 6000, ""),            # NEU
    ("servus", "OTHER", 6000, ""),          # NEU
    ("hey", "OTHER", 10000, ""),            # NEU
    ("hi", "OTHER", 10000, ""),             # NEU
    ("tschö", "OTHER", 2500, ""),           # NEU (regional)
    ("grüezi", "OTHER", 1500, ""),          # NEU (regional)
    ("ade", "OTHER", 1500, ""),             # NEU
    ("dankeschön", "OTHER", 6000, ""),      # NEU
    ("bitteschön", "OTHER", 2500, ""),      # NEU
    ("merci", "OTHER", 2500, ""),           # NEU
    ("gerne", "OTHER", 4000, ""),           # Anhebung (ist 511)
    ("hallöchen", "OTHER", 1500, ""),       # NEU
    # B) Zustimmung/Reaktion
    ("okay", "OTHER", 10000, ""),           # NEU
    ("ok", "OTHER", 4000, ""),              # NEU (Lehnwort, bewusst erlaubt)
    ("super", "OTHER", 4000, ""),           # Anhebung (ist 275)
    ("toll", "ADJECTIVE", 2500, ""),        # pruefen
    ("cool", "ADJECTIVE", 2500, ""),        # NEU
    ("krass", "ADJECTIVE", 2500, ""),       # NEU
    ("nice", "OTHER", 2500, ""),            # NEU (Lehnwort)
    ("sorry", "OTHER", 2500, ""),           # NEU (Lehnwort)
    ("wow", "OTHER", 2500, ""),             # NEU
    ("mega", "ADJECTIVE", 1500, ""),        # pruefen
    ("top", "ADJECTIVE", 1500, ""),         # pruefen
    # C) Lachen/Interjektion
    ("haha", "OTHER", 2500, ""),            # NEU
    ("hahaha", "OTHER", 1500, ""),          # NEU
    ("hehe", "OTHER", 1500, ""),            # NEU
    ("hihi", "OTHER", 1500, ""),            # NEU
    ("lol", "OTHER", 1500, ""),             # NEU (Lehnwort, DE-Chat etabliert)
    ("omg", "OTHER", 1500, ""),             # NEU (Lehnwort)
    ("hm", "OTHER", 1500, ""),              # NEU
    ("hmm", "OTHER", 1500, ""),             # NEU
    ("hmpf", "OTHER", 1000, ""),            # NEU
    ("äh", "OTHER", 1000, ""),              # NEU
    ("ähm", "OTHER", 1500, ""),             # NEU
    ("öhm", "OTHER", 1500, ""),             # NEU
    ("hä", "OTHER", 1000, ""),              # NEU
    ("häh", "OTHER", 1000, ""),             # NEU
    ("ah", "OTHER", 1500, ""),              # NEU
    ("oh", "OTHER", 1500, ""),              # NEU
    ("ach", "OTHER", 1500, ""),             # pruefen
    ("och", "OTHER", 1000, ""),             # NEU
    ("ohje", "OTHER", 1500, ""),            # NEU
    ("na", "OTHER", 1500, ""),              # pruefen
    ("naja", "OTHER", 1500, ""),            # NEU
    ("joa", "OTHER", 1000, ""),             # NEU
    ("jo", "OTHER", 1000, ""),              # NEU
    ("tja", "OTHER", 1500, ""),             # NEU
    ("nö", "OTHER", 1500, ""),              # NEU
    ("ne", "OTHER", 1500, ""),              # NEU
    ("jein", "OTHER", 1000, ""),            # NEU
    ("ey", "OTHER", 1000, ""),              # NEU
    ("yo", "OTHER", 1000, ""),              # NEU
    ("boah", "OTHER", 1000, ""),            # NEU
    ("digga", "OTHER", 1000, ""),           # NEU (Duden 2022)
    # D) Pronomen-Anhebung (Chat-Realitaet)
    ("ich", "OTHER", 15000, ""),            # Anhebung (ist 5153)
    ("du", "OTHER", 12000, ""),             # Anhebung (ist 2226)
    ("wir", "OTHER", 10000, ""),            # Anhebung (pruefen)
    ("mich", "OTHER", 8000, ""),            # Anhebung (pruefen)
    ("mir", "OTHER", 8000, ""),             # Anhebung (pruefen)
    ("dich", "OTHER", 8000, ""),            # Anhebung (pruefen)
    ("dir", "OTHER", 8000, ""),             # Anhebung (ist 12713 -> max haelt)
    ("uns", "OTHER", 6000, ""),             # Anhebung (pruefen)
    ("euch", "OTHER", 6000, ""),            # Anhebung (pruefen)
    # E) Chat-Partikel/Modal
    ("mal", "OTHER", 8000, ""),             # NEU (war Rang 488 im Plan-§1.3 - M1-Sweep-Rueckstand?)
    ("halt", "OTHER", 4000, ""),            # NEU (Partikel; NOUN "Halt" existiert?)
    ("eben", "OTHER", 4000, ""),            # pruefen
    ("wohl", "OTHER", 3000, ""),            # pruefen
    ("eigentlich", "OTHER", 3000, ""),      # pruefen
    ("wirklich", "OTHER", 4000, ""),        # Anhebung (ist 646)
    ("vielleicht", "OTHER", 3000, ""),      # pruefen
    ("irgendwie", "OTHER", 3000, ""),       # pruefen
    ("gestern", "OTHER", 4000, ""),         # Anhebung (ist 49)
    ("gleich", "OTHER", 3000, ""),          # pruefen
    ("moment", "OTHER", 4000, ""),          # NEU lowercase (NOUN "Moment" existiert)
    ("genau", "OTHER", 3000, ""),           # pruefen
    ("klar", "ADJECTIVE", 3000, ""),        # pruefen
    ("echt", "ADJECTIVE", 3000, ""),        # Anhebung (ist 118)
    ("bestimmt", "ADJECTIVE", 2000, ""),    # pruefen
    ("übrigens", "OTHER", 2000, ""),        # pruefen
    ("ehrlich", "ADJECTIVE", 2000, ""),     # pruefen
    ("egal", "OTHER", 2500, ""),            # pruefen
    ("vlt", "OTHER", 1500, ""),             # NEU
    ("evtl", "OTHER", 1500, ""),            # NEU
    ("eig", "OTHER", 1000, ""),             # NEU
    # F) Chat-Abkuerzungen
    ("lg", "OTHER", 1500, ""),              # NEU
    ("mfg", "OTHER", 1500, ""),             # NEU
    ("hd", "OTHER", 1000, ""),              # NEU
    ("hdl", "OTHER", 1000, ""),             # NEU
    ("ild", "OTHER", 1000, ""),             # NEU
    ("ka", "OTHER", 1000, ""),              # NEU
    ("kp", "OTHER", 1000, ""),              # NEU
    # G) Umgangsverben (VERB + Lemma-Erbe)
    ("kriegen", "VERB", 2500, ""),          # NEU
    ("kriegst", "VERB", 1500, "kriegen"),   # NEU
    ("kriegt", "VERB", 1500, "kriegen"),    # pruefen
    ("kriegte", "VERB", 1500, "kriegen"),   # NEU
    ("gekriegt", "VERB", 1500, "kriegen"),  # NEU
    ("checken", "VERB", 2500, ""),          # NEU
    ("checke", "VERB", 1000, "checken"),    # NEU
    ("checkst", "VERB", 1000, "checken"),   # NEU
    ("checkt", "VERB", 1000, "checken"),    # pruefen
    ("gecheckt", "VERB", 1000, "checken"),  # NEU
    ("zocken", "VERB", 2500, ""),           # NEU
    ("zocke", "VERB", 1000, "zocken"),      # NEU
    ("zockst", "VERB", 1000, "zocken"),     # NEU
    ("zockt", "VERB", 1000, "zocken"),      # pruefen
    ("gezockt", "VERB", 1000, "zocken"),    # NEU
    ("chillen", "VERB", 2000, ""),          # NEU
    ("chille", "VERB", 1000, "chillen"),    # NEU
    ("chillst", "VERB", 1000, "chillen"),   # NEU
    ("gechillt", "VERB", 1000, "chillen"),  # NEU
    ("labern", "VERB", 2000, ""),           # NEU
    ("laber", "VERB", 1000, "labern"),      # NEU
    ("laberst", "VERB", 1000, "labern"),    # NEU
    ("labert", "VERB", 1000, "labern"),     # NEU
    ("gelabert", "VERB", 1000, "labern"),   # NEU
    ("googeln", "VERB", 2000, ""),          # NEU
    ("googel", "VERB", 1000, "googeln"),    # NEU
    ("googelt", "VERB", 1000, "googeln"),   # pruefen
    ("gegoogelt", "VERB", 1000, "googeln"), # NEU
    ("simsen", "VERB", 1500, ""),           # NEU
    ("simst", "VERB", 1000, "simsen"),      # NEU
    ("gesimst", "VERB", 1000, "simsen"),    # NEU
    ("spammen", "VERB", 1500, ""),          # NEU
    ("spamme", "VERB", 1000, "spammen"),    # NEU
    ("spammt", "VERB", 1000, "spammen"),    # pruefen
    ("gespammt", "VERB", 1000, "spammen"),  # NEU
    ("chatten", "VERB", 2500, ""),          # pruefen
    ("chatte", "VERB", 1000, "chatten"),    # NEU
    ("chattest", "VERB", 1000, "chatten"),  # NEU
    ("chattet", "VERB", 1000, "chatten"),   # pruefen
    ("gechattet", "VERB", 1000, "chatten"), # NEU
    ("posten", "VERB", 2000, ""),           # pruefen
    ("poste", "VERB", 1000, "posten"),      # pruefen
    ("postet", "VERB", 1000, "posten"),     # pruefen
    ("gepostet", "VERB", 1000, "posten"),   # NEU
    ("mailen", "VERB", 1500, ""),           # pruefen
    ("mailst", "VERB", 1000, "mailen"),     # NEU
    ("gemailt", "VERB", 1000, "mailen"),    # NEU
    # H) Umgangspronomen/Substantive
    ("nix", "OTHER", 2500, ""),             # Anhebung (ist 29)
    ("deins", "OTHER", 2500, ""),           # NEU
    ("meins", "OTHER", 2500, ""),           # NEU
    ("nich", "OTHER", 1500, ""),            # Anhebung (ist 9)
    # I) Apostroph-Kontraktionen (Plan-Rangliste, Floors >= 1000-Aequivalent)
    ("geht's", "OTHER", 15000, ""),         # NEU
    ("gibt's", "OTHER", 12000, ""),         # NEU
    ("ist's", "OTHER", 8000, ""),           # NEU
    ("mach's", "OTHER", 6000, ""),          # NEU
    ("war's", "OTHER", 5000, ""),           # NEU
    ("hat's", "OTHER", 5000, ""),           # NEU
    ("kommt's", "OTHER", 4000, ""),         # NEU
    ("gib's", "OTHER", 3000, ""),           # NEU
    ("bleibt's", "OTHER", 3000, ""),        # NEU
    ("sieh's", "OTHER", 2000, ""),          # NEU
    ("läuft's", "OTHER", 2000, ""),         # NEU
    ("tut's", "OTHER", 1500, ""),           # NEU
]


def main():
    index = {}
    for raw in io.open(DICT, encoding="utf-8"):
        p = raw.rstrip("\n").split("\t")
        index.setdefault(p[0], []).append((int(p[1]), p[2], p[3] if len(p) > 3 else ""))
    casefold = {}
    for w, rows in index.items():
        casefold.setdefault(w.lower(), []).append(w)

    out = io.open("scratchpad/d583_candidates_status.tsv", "w", encoding="utf-8", newline="\n")
    out.write("word\taction\tfloor\tcurrent\tcurrent_pos\tlemma_plan\tcase_variants\n")
    n_new = n_raise = n_ok = 0
    for word, pos, floor, lemma in CANDIDATES:
        rows = index.get(word)
        variants = ",".join(v for v in casefold.get(word.lower(), []) if v != word)
        if rows:
            cur = max(r[0] for r in rows)
            poss = "|".join(sorted({r[1] for r in rows}))
            lemmas = ",".join(sorted({r[2] for r in rows if r[2]}))
            if cur >= floor:
                action, n_ok = "OK", n_ok + 1
                fl = cur
            else:
                action, n_raise = "ANHEBEN", n_raise + 1
                fl = floor
            out.write(f"{word}\t{action}\t{fl}\t{cur}\t{poss}\t{lemmas}\t{variants}\n")
        else:
            n_new += 1
            out.write(f"{word}\tNEU\t{floor}\t-\t-\t{lemma}\t{variants}\n")
    out.close()
    print(f"Kandidaten: {len(CANDIDATES)} | NEU: {n_new} | ANHEBEN: {n_raise} | OK (drueber): {n_ok}")
    print("geschrieben: scratchpad/d583_candidates_status.tsv")


if __name__ == "__main__":
    main()
