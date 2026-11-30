# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
# D-583 (M3) apply: DE messaging-register floors + apostrophe contractions.
#
# Dry-run (default): konsolidiert die Aktionsliste gegen den Ist-Stand und schreibt
#   scratchpad/d583_review_list.md          (die Review-Liste fuer die Chip-Freigabe)
#   scratchpad/d583_actions_final.tsv       (Maschinenformat der Aktionen)
# Apply-Modus (arg "apply"): wendet die Aktionen auf dictionaries/de/dict.tsv an.
#
# Politik (Plan M3): ein Eintrag je wkey (Store-Key = word.lowercase()) - Kandidaten mit
# Case-Variante werden als Anhebung der existierenden Zeile gebucht (POS-Tag um OTHER
# erweitert, die Register-Lesart), niemals als zweite Oberflaeche. NEU-Zeilen nur auf
# freiem wkey. Lemma-Spalten bestehender Zeilen bleiben unangetastet (Befund dokumentiert).

import io
import sys
from pathlib import Path

DICT = Path("dictionaries/de/dict.tsv")
OUT_MD = Path("scratchpad/d583_review_list.md")
OUT_TSV = Path("scratchpad/d583_actions_final.tsv")

# (Ziel-Oberflaeche oder freier wkey, aktion, floor, pos_set_or_append, lemma)
# aktion: "new" = NEU-Zeile auf freiem wkey; "raise" = existierende Zeile (exact oder als
# einzige Case-Variante) anheben; pos: String oder ("+", "OTHER") = Tag anhaengen.
ACTIONS = [
    # ---- A) Gruss/Abschluss/Bedanken -----------------------------------------------------------
    ("danke",      "raise", 15000, None,        ""),
    ("Bitte",      "raise", 15000, None,        ""),   # wkey bitte - Partikel-Lesart ist im Tag (OTHER)
    ("Hallo",      "raise", 10000, ("+", "OTHER"), ""),
    ("tschüss",    "new",   10000, "OTHER",     ""),
    ("Hey",        "raise", 10000, ("+", "OTHER"), ""),
    ("Hi",         "raise", 10000, None,        ""),
    ("tschau",     "new",    6000, "OTHER",     ""),
    ("ciao",       "new",    6000, "OTHER",     ""),
    ("Moin",       "raise",  6000, ("+", "OTHER"), ""),
    ("servus",     "new",    6000, "OTHER",     ""),
    ("dankeschön", "new",    6000, "OTHER",     ""),
    ("Grüße",      "raise",  4000, ("+", "OTHER"), "Gruß"),  # Grußformel-Schluss (M4-Kontexte)
    ("Gruß",       "raise",  2500, None,        ""),   # 55 war absurd niedrig; chat-Gruss
    ("bitteschön", "new",    2500, "OTHER",     ""),
    ("merci",      "new",    2500, "OTHER",     ""),
    ("tschö",      "new",    2500, "OTHER",     ""),
    ("grüezi",     "new",    1500, "OTHER",     ""),
    ("ade",        "new",    1500, "OTHER",     ""),
    ("hallöchen",  "new",    1500, "OTHER",     ""),
    ("gerne",      "raise",  4000, None,        ""),
    # ---- B) Zustimmung/Reaktion ----------------------------------------------------------------
    ("okay",       "new",   10000, "OTHER",     ""),
    ("OK",         "raise",  4000, None,        ""),   # ok - Lehnwort, wkey ok
    ("Super",      "raise",  4000, ("+", "OTHER"), ""),
    ("Cool",       "raise",  2500, None,        ""),
    ("Toll",       "raise",  2500, None,        ""),
    ("krass",      "new",    2500, "OTHER",     ""),
    ("Nice",       "raise",  2500, ("+", "OTHER"), ""),
    ("sorry",      "raise",  2500, None,        ""),
    ("wow",        "new",    2500, "OTHER",     ""),
    ("Mega",       "raise",  1500, ("+", "OTHER"), ""),
    ("Top",        "raise",  1500, None,        ""),
    # ---- C) Lachen/Interjektion ----------------------------------------------------------------
    ("haha",       "new",    2500, "OTHER",     ""),
    ("hahaha",     "new",    1500, "OTHER",     ""),
    ("hehe",       "new",    1500, "OTHER",     ""),
    ("hihi",       "new",    1500, "OTHER",     ""),
    ("Lol",        "raise",  1500, None,        ""),
    ("OMG",        "raise",  1500, ("+", "OTHER"), ""),
    ("HM",         "raise",  1500, None,        ""),
    ("hmm",        "new",    1500, "OTHER",     ""),
    ("hmpf",       "new",    1000, "OTHER",     ""),
    ("äh",         "new",    1000, "OTHER",     ""),
    ("ähm",        "new",    1500, "OTHER",     ""),
    ("öhm",        "new",    1500, "OTHER",     ""),
    ("hä",         "new",    1000, "OTHER",     ""),
    ("häh",        "new",    1000, "OTHER",     ""),
    ("ah",         "raise",  1500, None,        ""),
    ("OH",         "raise",  1500, None,        ""),
    ("Ach",        "raise",  1500, None,        ""),
    ("och",        "raise",  1000, None,        ""),
    ("ohje",       "new",    1500, "OTHER",     ""),
    ("Na",         "raise",  1500, None,        ""),
    ("naja",       "raise",  1500, None,        ""),
    ("joa",        "raise",  1000, None,        ""),
    ("Jo",         "raise",  1000, None,        ""),
    ("tja",        "raise",  1500, None,        ""),
    ("NÖ",         "raise",  1500, ("+", "OTHER"), ""),
    ("ne",         "raise",  1500, None,        ""),
    ("jein",       "raise",  1000, None,        ""),
    ("ey",         "raise",  1000, None,        ""),
    ("Yo",         "raise",  1000, None,        ""),
    ("boah",       "new",    1000, "OTHER",     ""),
    ("digga",      "new",    1000, "OTHER",     ""),
    # ---- D) Pronomen-Anhebung (Chat-Realitaet) ---------------------------------------------------
    ("ich",        "raise", 15000, None,        ""),
    ("du",         "raise", 12000, None,        ""),
    ("wir",        "raise", 10000, None,        ""),
    ("mich",       "raise",  8000, None,        ""),
    ("mir",        "raise",  8000, None,        ""),
    ("dich",       "raise",  8000, None,        ""),
    ("uns",        "raise",  6000, None,        ""),
    ("euch",       "raise",  6000, None,        ""),
    # ---- E) Chat-Partikel/Modal ------------------------------------------------------------------
    ("Mal",        "raise",  8000, ("+", "OTHER"), ""),  # der Partikel; Verb-Formen gehen nicht verloren
    ("Halt",       "raise",  4000, ("+", "OTHER"), ""),  # Partikel-Lesart
    ("Moment",     "raise",  4000, ("+", "OTHER"), ""),
    ("eh",         "raise",  4000, None,        ""),
    ("eben",       "raise",  4000, None,        ""),
    ("wirklich",   "raise",  4000, None,        ""),
    ("gestern",    "raise",  4000, None,        ""),
    ("wohl",       "raise",  3380, None,        ""),  # OK-Fall: keine Aenderung, nur dokumentiert
    ("eigentlich", "raise",  3000, None,        ""),
    ("vielleicht", "raise",  3000, None,        ""),
    ("irgendwie",  "raise",  3000, None,        ""),
    ("gleich",     "raise",  3000, None,        ""),
    ("genau",      "raise",  3000, None,        ""),
    ("klar",       "raise",  3000, None,        ""),
    ("echt",       "raise",  3000, None,        ""),
    ("bestimmt",   "raise",  2995, None,        ""),  # OK-Fall
    ("egal",       "raise",  2500, None,        ""),
    ("übrigens",   "raise",  2000, None,        ""),
    ("ehrlich",    "new",    2000, "ADJECTIVE", ""),
    ("evtl",       "raise",  1500, None,        ""),
    ("VLT",        "raise",  1500, ("+", "OTHER"), ""),
    ("eig",        "new",    1000, "OTHER",     ""),
    # ---- F) Chat-Abkuerzungen ---------------------------------------------------------------------
    ("LG",         "raise",  1500, None,        ""),
    ("mfg",        "new",    1500, "OTHER",     ""),
    ("HD",         "raise",  1000, ("+", "OTHER"), ""),  # hd = hab dich
    ("HDL",        "raise",  1000, ("+", "OTHER"), ""),  # hdl = hab dich lieb
    ("ild",        "new",    1000, "OTHER",     ""),  # ich liebe dich
    ("ka",         "raise",  1000, None,        ""),  # keine Ahnung
    ("KP",         "raise",  1000, None,        ""),  # kein Plan
    # ---- G) Umgangsverben (Imperative + Familien, kuratierte Formen) ------------------------------
    ("Kriegen",    "raise",  2500, None,        ""),  # wkey kriegen - Verb-Lesart im Tag (VERB)
    ("kriegst",    "raise",  1500, None,        ""),
    ("kriegt",     "raise",  1500, None,        ""),
    ("kriegte",    "raise",  1500, None,        ""),
    ("gekriegt",   "raise",  1500, None,        ""),
    ("Mach",       "raise",  3000, None,        ""),  # wkey mach - Imperativ fehlte; VERB-Tag vorhanden
    ("GiB",        "raise",  3000, None,        ""),  # wkey gib - Imperativ-Lesart; Einheit bleibt (NOUN)
    ("checken",    "new",    2500, "VERB",      ""),
    ("checke",     "new",    1000, "VERB",      "checken"),
    ("checkst",    "new",    1000, "VERB",      "checken"),
    ("checkt",     "new",    1000, "VERB",      "checken"),
    ("gecheckt",   "new",    1000, "VERB",      "checken"),
    ("zocken",     "new",    2500, "VERB",      ""),
    ("zocke",      "new",    1000, "VERB",      "zocken"),
    ("zockst",     "new",    1000, "VERB",      "zocken"),
    ("zockt",      "new",    1000, "VERB",      "zocken"),
    ("gezockt",    "new",    1000, "VERB",      "zocken"),
    ("Chatten",    "raise",  2500, None,        ""),  # existiert als "Chatten" NOUN,VERB
    ("chatte",     "raise",  1000, None,        ""),
    ("chattest",   "raise",  1000, None,        ""),
    ("chattet",    "raise",  1000, None,        ""),
    ("gechattet",  "raise",  1000, None,        ""),
    ("chillen",    "new",    2000, "VERB",      ""),
    ("chille",     "new",    1000, "VERB",      "chillen"),
    ("chillst",    "new",    1000, "VERB",      "chillen"),
    ("chillt",     "new",    1000, "VERB",      "chillen"),
    ("gechillt",   "new",    1000, "VERB",      "chillen"),
    ("labern",     "new",    2000, "VERB",      ""),
    ("laber",      "new",    1000, "VERB",      "labern"),
    ("laberst",    "new",    1000, "VERB",      "labern"),
    ("labert",     "new",    1000, "VERB",      "labern"),
    ("gelabert",   "new",    1000, "VERB",      "labern"),
    ("googeln",    "new",    2000, "VERB",      ""),
    ("googel",     "new",    1000, "VERB",      "googeln"),
    ("googelt",    "new",    1000, "VERB",      "googeln"),
    ("gegoogelt",  "new",    1000, "VERB",      "googeln"),
    ("simsen",     "new",    1500, "VERB",      ""),
    ("simst",      "new",    1000, "VERB",      "simsen"),
    ("gesimst",    "new",    1000, "VERB",      "simsen"),
    ("spammen",    "new",    1500, "VERB",      ""),
    ("spamme",     "new",    1000, "VERB",      "spammen"),
    ("spammt",     "new",    1000, "VERB",      "spammen"),
    ("gespammt",   "new",    1000, "VERB",      "spammen"),
    ("Posten",     "raise",  2000, None,        ""),  # wkey posten
    ("Poste",      "raise",  1000, ("+", "VERB"), ""),  # wkey poste - ich poste
    ("postest",    "raise",  1000, None,        ""),  # existiert freq 1, lemma posten korrekt
    ("postet",     "raise",  1000, None,        ""),
    ("gepostet",   "raise",  1000, None,        ""),
    ("mailen",     "new",    1500, "VERB",      ""),
    ("maile",      "new",    1000, "VERB",      "mailen"),
    ("mailst",     "new",    1000, "VERB",      "mailen"),
    ("mailt",      "new",    1000, "VERB",      "mailen"),
    ("gemailt",    "new",    1000, "VERB",      "mailen"),
    # ---- H) Umgangspronomen/Substantive ------------------------------------------------------------
    ("nix",        "raise",  2500, None,        ""),
    ("deins",      "new",    2500, "OTHER",     ""),
    ("Meins",      "raise",  2500, None,        ""),  # wkey meins
    ("nich",       "raise",  1500, None,        ""),
    # ---- I) Apostroph-Kontraktionen (Plan-Rangliste, Chip-first-Staffel) ---------------------------
    ("geht's",     "new",   15000, "OTHER",     ""),   # geht 4983 -> @1 sicher
    ("gibt's",     "new",   12000, "OTHER",     ""),   # gibt 21834 -> @2-3
    ("ist's",      "new",    8000, "OTHER",     ""),   # ist 169180 -> @3 (Skala bleibt intakt)
    ("mach's",     "new",    6000, "OTHER",     ""),   # mach fehlte -> @1
    ("war's",      "new",    5000, "OTHER",     ""),   # war 81209 -> @3
    ("hat's",      "new",    5000, "OTHER",     ""),   # hat 31433 -> @3
    ("kommt's",    "new",    4000, "OTHER",     ""),   # kommt 5696 -> @2-3
    ("gib's",      "new",    3000, "OTHER",     ""),   # gib fehlte -> @1
    ("bleibt's",   "new",    3000, "OTHER",     ""),   # bleibt 2099 -> @1
    ("sieh's",     "new",    2000, "OTHER",     ""),   # sieh 11 -> @1
    ("läuft's",    "new",    2000, "OTHER",     ""),   # läuft 554 -> @1
    ("tut's",      "new",    1500, "OTHER",     ""),   # tut 201 -> @1
    # ---- Welle 2 (Chip-Freigabe "Katalog breiter"): Interjektionen, Abk.-Varianten, --------------
    # ---- Chat-Adjektive, zweite Verb-Welle, Gruess-Ergaenzungen ----------------------------------
    ("vllt",       "new",    1500, "OTHER",     ""),   # Abk-Variante neben vlt/evtl
    ("idl",        "new",    1000, "OTHER",     ""),   # ich liebe dich
    ("pff",        "new",    1000, "OTHER",     ""),
    ("mhm",        "new",    1000, "OTHER",     ""),   # bejahend
    ("öh",         "new",    1000, "OTHER",     ""),
    ("pfui",       "new",    1000, "OTHER",     ""),
    ("igitt",      "new",    1000, "OTHER",     ""),
    ("bäh",        "new",    1000, "OTHER",     ""),
    ("Huch",       "raise",  1000, ("+", "OTHER"), ""),   # Ausruf
    ("geil",       "new",    2500, "ADJECTIVE", ""),   # Tabu-Unterrepräsentation, Chat-zentral
    ("scheiße",    "new",    3000, "ADJECTIVE", ""),   # realste Chat-Interjektion, kuratiert
    ("gratuliere", "new",    2000, "OTHER",     ""),   # Ausruf-Lesart
    ("adieu",      "new",    1000, "OTHER",     ""),
    ("grüßle",     "new",    1000, "OTHER",     ""),   # regional
    ("witzig",     "raise",  1500, None,        ""),
    ("nett",       "raise",  2000, None,        ""),
    ("schade",     "raise",  2000, None,        ""),
    ("verdammt",   "raise",  2500, None,        ""),
    ("Prost",      "raise",  1500, ("+", "OTHER"), ""),   # prost!
    ("Mahlzeit",   "raise",  1000, ("+", "OTHER"), ""),   # Gruß
    ("Salut",      "raise",  1500, None,        ""),
    ("bald",       "raise",  3000, None,        ""),
    ("sofort",     "raise",  2000, None,        ""),
    ("stimmt",     "raise",  2500, None,        ""),   # Bestätigungs-Ausruf
    ("einverstanden", "raise", 1000, None,      ""),
    ("logisch",    "raise",  2000, None,        ""),
    ("ggf",        "raise",  1000, None,        ""),
    ("klicken",    "raise",  2000, None,        ""),   # freq-1-Formen retten (M9-Vorsorge)
    ("klicke",     "raise",  1000, None,        ""),
    ("klickst",    "raise",  1000, None,        ""),
    ("klickt",     "raise",  1000, None,        ""),
    ("geklickt",   "raise",  1000, None,        ""),
    ("Nerven",     "raise",  1500, ("+", "VERB"), ""),   # wkey nerven - Verb-Lesart (nerv nicht!)
    ("nervst",     "new",    1000, "VERB",      "nerven"),
    ("nervt",      "new",    1000, "VERB",      "nerven"),
    ("genervt",    "new",    1000, "VERB",      "nerven"),
    ("meckern",    "new",    1500, "VERB",      ""),
    ("mecker",     "new",    1000, "VERB",      "meckern"),
    ("meckerst",   "new",    1000, "VERB",      "meckern"),
    ("meckert",    "new",    1000, "VERB",      "meckern"),
    ("gemeckert",  "new",    1000, "VERB",      "meckern"),
    ("daddeln",    "new",    1500, "VERB",      ""),
    ("daddle",     "new",    1000, "VERB",      "daddeln"),
    ("daddelt",    "new",    1000, "VERB",      "daddeln"),
    ("gedaddelt",  "new",    1000, "VERB",      "daddeln"),
    # dokumentiert ohne Aenderung (schon ueber jedwedem Floor): spaeter 16296, bzw 14776
]


def resolve_target(word, index_by_wkey):
    """Return (surface_line_ref, note) - the exact dict line this action edits, or None for new."""
    if word in index_by_wkey:
        return word, ""
    variants = [v for v in index_by_wkey if v.lower() == word.lower() and v != word]
    if variants:
        return None, "CASE-CONFLICT"  # should not happen: actions address the variant surface directly
    return None, ""


def main():
    apply_mode = len(sys.argv) > 1 and sys.argv[1] == "apply"
    lines = list(io.open(DICT, encoding="utf-8").read().splitlines())
    by_surface = {}
    for i, l in enumerate(lines):
        by_surface[l.split("\t")[0]] = i

    plan = []
    problems = []
    for word, act, floor, pos, lemma in ACTIONS:
        if act == "raise":
            if word not in by_surface:
                # try case-insensitive target (the action names the variant surface directly)
                problems.append(f"RAISE missing surface: {word}")
                continue
            i = by_surface[word]
            p = lines[i].split("\t")
            cur = int(p[1])
            tags = set(p[2].split(","))
            if pos and pos[0] == "+":
                tags.add(pos[1])
            elif pos:
                tags = set(pos.split(","))
            new_tags = ",".join(sorted(tags, key=lambda t: ["NOUN", "VERB", "ADJECTIVE", "ADVERB", "PREPOSITION", "OTHER"].index(t) if t in ["NOUN", "VERB", "ADJECTIVE", "ADVERB", "PREPOSITION", "OTHER"] else 99))
            lemm = p[3] if len(p) > 3 else ""
            newfreq = max(cur, floor)
            plan.append(("RAISE", word, cur, newfreq, p[2], new_tags, lemm))
        else:
            if word in by_surface or any(v.lower() == word.lower() for v in by_surface):
                problems.append(f"NEW conflicts with existing wkey: {word}")
                continue
            plan.append(("NEW", word, None, floor, None, pos, lemma))

    if problems:
        print("PROBLEME:")
        for pr in problems:
            print("  ", pr)
        sys.exit(1)

    n_new = sum(1 for p in plan if p[0] == "NEW")
    n_raise = sum(1 for p in plan if p[0] == "RAISE")
    print(f"Aktionen: {len(plan)} (NEU {n_new}, ANHEBEN {n_raise})")

    if not apply_mode:
        with io.open(OUT_TSV, "w", encoding="utf-8", newline="\n") as out:
            out.write("aktion\tziel\tfreq_alt\tfreq_neu\tpos_alt\tpos_neu\tlemma\n")
            for p in plan:
                out.write("\t".join("" if x is None else str(x) for x in p) + "\n")
        print("dry-run: geschrieben", OUT_TSV)
        return

    # apply: rebuild the file
    raise_by_surface = {p[1]: p for p in plan if p[0] == "RAISE"}
    new_rows = [p for p in plan if p[0] == "NEW"]
    out_lines = []
    for l in lines:
        p = l.split("\t")
        r = raise_by_surface.get(p[0])
        if r:
            _, word, _cur, newfreq, _posa, new_tags, lemm = r
            cols = [word, str(newfreq), new_tags]
            if lemm:
                cols.append(lemm)
            elif len(p) > 3:
                cols.append(p[3])
            out_lines.append("\t".join(cols))
        else:
            out_lines.append(l)
    for p in new_rows:
        _, word, _c, floor, _pa, pos, lemma = p
        cols = [word, str(floor), pos]
        if lemma:
            cols.append(lemma)
        out_lines.append("\t".join(cols))
    io.open(DICT, "w", encoding="utf-8", newline="\n").write("\n".join(out_lines) + "\n")
    print(f"APPLY ok: {len(out_lines)} Zeilen (vorher {len(lines)})")


if __name__ == "__main__":
    main()
