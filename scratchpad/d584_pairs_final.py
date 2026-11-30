# -*- coding: utf-8 -*-
"""D-584: final calibrated pair table (window calibration vs maxCandidates=12).
Rule: wanted words must sit inside the context's top-12 by count; existing real
continuations (e.g. ich->mich 129) keep their window seat. UTF-8, tab-separated."""
import io

PAIRS = [
    # Gruß / Dank / Abschluss
    ("danke","dir",800),("danke","schön",600),("danke","für",600),("danke","sehr",400),
    ("bitte","schön",300),
    ("gute","nacht",800),("guten","morgen",800),("guten","tag",400),("gute","besserung",400),
    ("gute","reise",300),("gute","arbeit",300),
    ("hallo","zusammen",600),("hallo","du",400),("hallo","ihr",300),
    ("bis","bald",2600),("bis","später",2500),("bis","dann",2400),("bis","morgen",1900),
    ("bis","gleich",1500),
    ("liebe","grüße",500),("viele","grüße",500),("grüße","zurück",300),("vielen","dank",600),
    ("alles","klar",600),("alles","gute",500),("alles","liebe",400),
    ("dir","auch",400),
    # feste Redewendungen
    ("macht","sinn",500),("moment","mal",400),("mal","sehen",300),("wie","geht",1300),
    ("schon","mal",300),("gleich","mal",200),("mach","gut",400),("schönen","tag",300),
    ("jetzt","geht",300),
    # ich-Grid: 9 above the existing real mich:129 + bin/habe 800 => mich keeps rank 12
    ("ich","bin",800),("ich","habe",800),("ich","werde",650),("ich","muss",600),
    ("ich","glaube",550),("ich","denke",500),("ich","möchte",480),("ich","will",460),
    ("ich","weiß",440),("ich","mag",420),("ich","kenne",400),
    ("ich","sehe",120),("ich","höre",118),("ich","finde",116),("ich","sage",114),
    ("ich","mache",112),("ich","gebe",110),("ich","brauche",108),("ich","suche",106),
    ("ich","liebe",104),("ich","darf",102),("ich","schaffe",100),
    # du-Grid: graded ladder; bist/hast on top, long tail below the window (Ziel-3 stock)
    ("du","bist",450),("du","hast",420),("du","kannst",400),("du","willst",380),
    ("du","machst",360),("du","sagst",340),("du","weißt",320),("du","siehst",300),
    ("du","hörst",280),("du","kennst",260),("du","magst",240),("du","darfst",220),
    ("du","musst",210),("du","rauchst",200),("du","trinkst",195),("du","schaffst",190),
    ("du","kommst",185),("du","gehst",180),("du","fährst",175),("du","nimmst",170),
    ("du","gibst",165),("du","bleibst",160),("du","zeigst",155),("du","schickst",150),
    ("du","rufst",145),("du","denkst",140),("du","liest",135),("du","isst",130),
    ("du","zahlst",125),("du","bezahlst",120),("du","verdienst",115),("du","lernst",110),
    ("du","wartest",105),("du","brauchst",100),("du","suchst",100),("du","arbeitest",100),
    ("du","wohnst",100),
    # hab-Grid
    ("hab","dich",500),("hab","ich",450),("hab","keine",400),("hab","kein",380),
    ("hab","es",360),("hab","nur",340),("hab","sie",320),("hab","mal",300),
    # wir-Grid
    ("wir","haben",500),("wir","können",450),("wir","sind",400),("wir","wollen",350),
    ("wir","müssen",320),
    # jetzt
    ("jetzt","mal",300),("jetzt","aber",200),("jetzt","wirklich",200),("jetzt","erst",300),
    ("jetzt","gleich",200),
]

with io.open("scratchpad/d584_apply_pairs.tsv", "w", encoding="utf-8", newline="") as f:
    f.write("prev\tnext\tcount\texisting_count\n")
    for p, n, c in PAIRS:
        f.write("%s\t%s\t%d\t0\n" % (p, n, c))
print("wrote %d calibrated pairs" % len(PAIRS))
