# -*- coding: utf-8 -*-
"""D-584 review-list builder: writes the three review documents + machine-readable
apply inputs (d584_apply_adds.tsv, d584_apply_pairs.tsv). Verifies every proposed
word/pair against the CURRENT data. Read-only on repo data; output -> scratchpad/."""
import io, os, re, sys, collections
sys.stdout.reconfigure(encoding="utf-8", errors="backslashreplace")
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SP = os.path.join(ROOT, "scratchpad")

def load_dict(path):
    folded = {}
    with io.open(path, encoding="utf-8") as f:
        for line in f:
            p = line.rstrip("\n").split("\t")
            if p and p[0]:
                k = p[0].lower()
                freq = int(p[1]) if len(p) > 1 and p[1].isdigit() else 0
                if k not in folded or folded[k] < freq:
                    folded[k] = freq
    return folded

de = load_dict(os.path.join(ROOT, "dictionaries", "de", "dict.tsv"))
en = load_dict(os.path.join(ROOT, "app", "src", "main", "assets", "en", "dict.tsv"))

big = []
for line in io.open(os.path.join(ROOT, "dictionaries", "de", "bigram.tsv"), encoding="utf-8"):
    p = line.rstrip("\n").split("\t")
    if len(p) == 3 and p[2].isdigit():
        big.append((p[0], p[1], int(p[2])))
pair = {(p.lower(), n.lower()): c for p, n, c in big}

# orphan-word masses (from analyze2, re-derived here for safety)
de_orph_words = collections.Counter()
de_fold = de
for p, n, c in big:
    if p.lower() not in de_fold: de_orph_words[p.lower()] += c
    if n.lower() not in de_fold: de_orph_words[n.lower()] += c

def mass(w):
    return de_orph_words.get(w.lower(), 0)

# ---------------- curated DE dict adds: (surface, class) ; freq = max(mass, 200) --------------
ADDS = [
    # class A: countries (the systematic small-country gap)
    ("Liechtenstein","Land"),("Niger","Land"),("Peru","Land"),("Sudan","Land"),("Venezuela","Land"),
    ("Pakistan","Land"),("Vietnam","Land"),("Korea","Land"),("Holland","Land (umgangssprachl.)"),
    ("Marokko","Land"),("Indonesien","Land"),
    ("Äthiopien","Land"),("Bolivien","Land"),("Slowenien","Land"),("Algerien","Land"),
    ("Kambodscha","Land"),("Makedonien","Land"),("Namibia","Land"),("Nigeria","Land"),
    ("Kenia","Land"),("Albanien","Land"),("Jemen","Land"),("Jordanien","Land"),("Tansania","Land"),
    ("Zypern","Land"),("Kasachstan","Land"),("Libyen","Land"),("Georgien","Land"),("Senegal","Land"),
    ("Ruanda","Land"),("Haiti","Land"),("Usbekistan","Land"),("Kolumbien","Land"),("Katar","Land"),
    ("Ghana","Land"),("Libanon","Land"),("Nepal","Land"),("Malta","Land"),("Kuwait","Land"),
    ("Malaysia","Land"),("Kosovo","Land"),("Taiwan","Land"),("Uruguay","Land"),("Somalia","Land"),
    ("Nicaragua","Land"),("Ecuador","Land"),("Uganda","Land"),("Panama","Land"),("Honduras","Land"),
    ("Guatemala","Land"),("Bahamas","Land"),("Malawi","Land"),("Mosambik","Land"),("Simbabwe","Land"),
    ("Madagaskar","Land"),("Gambia","Land"),("Bahrain","Land"),("Bhutan","Land"),("Tschad","Land"),
    ("Bosnien","Land"),("Herzegowina","Land"),("Tschechien","Land"),("Estland","Land"),
    ("Kroatien","Land"),("Slowakei","Land"),("Grönland","Land"),
    ("Neuseeland","Land"),("Südkorea","Land"),("Palästina","Land"),
    # class B: regions / landscapes / vacation geographies
    ("Balkan","Region"),("Sahara","Region"),("Kaukasus","Region"),("Osteuropa","Region"),
    ("Skandinavien","Region"),("Steiermark","Region"),("Kärnten","Region"),("Flandern","Region"),
    ("Lothringen","Region"),("Burgund","Region"),("Normandie","Region"),("Provence","Region"),
    ("Bretagne","Region"),("Elsass","Region"),("Schwaben","Region"),("Allgäu","Region"),
    ("Lausitz","Region"),("Katalonien","Region"),("Savoyen","Region"),("Masuren","Region"),
    ("Toskana","Region"),("Adria","Region"),("Ägäis","Region"),("Peloponnes","Region"),
    ("Vogesen","Region"),("Erzgebirge","Region"),("Gibraltar","Region"),("Gaza","Region"),
    # class C: islands / mountains
    ("Kreta","Insel"),("Sardinien","Insel"),("Korsika","Insel"),("Usedom","Insel"),("Sylt","Insel"),
    ("Tatra","Gebirge"),("Pyrenäen","Gebirge"),("Karpaten","Gebirge"),("Anden","Gebirge"),
    # class D: rivers (major only)
    ("Spree","Fluss"),("Maas","Fluss"),("Isar","Fluss"),("Themse","Fluss"),
    # class E: German cities (mass >= 150 + state capital)
    ("Bochum","Stadt DE"),("Coburg","Stadt DE"),("Cottbus","Stadt DE"),("Flensburg","Stadt DE"),
    ("Osnabrück","Stadt DE"),("Erfurt","Stadt DE"),
    ("Jena","Stadt DE"),("Würzburg","Stadt DE"),("Trier","Stadt DE"),("Ulm","Stadt DE"),
    ("Potsdam","Stadt DE"),("Bayreuth","Stadt DE"),("Aachen","Stadt DE"),("Worms","Stadt DE"),
    # class F: foreign major cities (mass >= ~80)
    ("Kopenhagen","Stadt int."),("Kairo","Stadt int."),("Lissabon","Stadt int."),("Kiew","Stadt int."),
    ("Krakau","Stadt int."),("Breslau","Stadt int."),("Madrid","Stadt int."),("Istanbul","Stadt int."),
    ("Chicago","Stadt int."),("Santiago","Stadt int."),("Tokio","Stadt int."),("Riga","Stadt int."),
    ("Cannes","Stadt int."),("Peking","Stadt int."),("Bagdad","Stadt int."),("Rotterdam","Stadt int."),
    ("Barcelona","Stadt int."),("Shanghai","Stadt int."),("Edinburgh","Stadt int."),("Sevilla","Stadt int."),
    ("Helsinki","Stadt int."),("Bukarest","Stadt int."),("Utrecht","Stadt int."),("Damaskus","Stadt int."),
    ("Pisa","Stadt int."),("Sydney","Stadt int."),("Bangkok","Stadt int."),("Sarajevo","Stadt int."),
    ("Oslo","Stadt int."),("Teheran","Stadt int."),("Dublin","Stadt int."),("Palermo","Stadt int."),
    ("Delhi","Stadt int."),("Antwerpen","Stadt int."),("Lyon","Stadt int."),("Marseille","Stadt int."),
    ("Toulouse","Stadt int."),("Triest","Stadt int."),("Danzig","Stadt int."),
]
# guards: drop list entries that already exist in the dict, or lack orphan mass entirely
adds, skipped = [], []
add_set = set()
for surf, cls in ADDS:
    if "skip" in surf:
        skipped.append((surf, cls, "guard placeholder")); continue
    m = mass(surf)
    if surf.lower() in de:
        skipped.append((surf, cls, "already in dict (folded)")); continue
    if m <= 0:
        skipped.append((surf, cls, "no orphan mass (no rows to resolve)")); continue
    adds.append((surf, max(m, 200), m, cls))
    add_set.add(surf.lower())

# rows resolved by adds vs rows dropped
add_folded = add_set
resolved = sum(1 for p, n, c in big
               if (p.lower() not in de_fold or n.lower() not in de_fold)
               and (p.lower() in add_folded) and (n.lower() in add_folded or n.lower() in de_fold)
               ) + sum(1 for p, n, c in big
               if (p.lower() not in de_fold or n.lower() not in de_fold)
               and (n.lower() in add_folded) and (p.lower() in add_folded or p.lower() in de_fold)
               and p.lower() != n.lower())
# simpler exact recount: orphan rows whose orphan sides are all in add_set
resolved = 0
for p, n, c in big:
    pk, nk = p.lower(), n.lower()
    if pk in de_fold and nk in de_fold:
        continue
    ok = (pk in de_fold or pk in add_folded) and (nk in de_fold or nk in add_folded)
    if ok:
        resolved += 1
dropped = 1628 - resolved

# ---------------- curated DE chat-context pairs: (prev, next, count) ----------------
PAIRS = [
    # Gruß / Dank / Abschluss
    ("danke","dir",800),("danke","schön",600),("danke","für",600),("danke","sehr",400),
    ("bitte","schön",300),
    ("gute","nacht",800),("guten","morgen",800),("guten","tag",400),("gute","besserung",400),
    ("gute","reise",300),("gute","arbeit",300),
    ("hallo","zusammen",600),("hallo","du",400),("hallo","ihr",300),
    ("bis","bald",600),("bis","später",600),("bis","dann",600),("bis","morgen",300),("bis","gleich",300),
    ("liebe","grüße",500),("viele","grüße",500),("grüße","zurück",300),("vielen","dank",600),
    ("alles","klar",600),("alles","gute",500),("alles","liebe",400),
    ("dir","auch",400),
    # feste Redewendungen
    ("macht","sinn",500),("moment","mal",400),("mal","sehen",300),("wie","geht",400),
    ("mal","ehrlich",200),
    # Pronomen-Verb-Gitter (chat: nach Commit von "ich/du/wir" dominieren Verbformen)
    ("ich","bin",800),("ich","habe",800),("ich","denke",300),("ich","glaube",300),("ich","hoffe",300),
    ("ich","weiß",300),("ich","möchte",300),("ich","will",300),("ich","mag",300),("ich","kenne",300),
    ("ich","sehe",300),("ich","höre",300),("ich","finde",300),("ich","sage",300),("ich","mache",300),
    ("ich","gebe",300),("ich","brauche",300),("ich","suche",300),("ich","liebe",300),
    ("du","bist",400),("du","hast",300),("du","kannst",300),("du","willst",300),("du","machst",300),
    ("du","sagst",300),("du","weißt",300),("du","siehst",300),("du","hörst",300),("du","liebst",300),
    ("du","kennst",300),("du","magst",300),("du","darfst",300),("du","musst",300),("du","rauchst",300),
    ("du","trinkst",300),("du","schlafst",300),("du","arbeitest",300),("du","wohnst",300),
    ("du","brauchst",300),("du","suchst",300),
    ("du","kommst",300),("du","gehst",300),("du","fährst",300),("du","nimmst",300),("du","gibst",300),
    ("du","bleibst",300),("du","schaffst",300),("du","zeigst",300),("du","schickst",300),("du","rufst",300),
    ("du","denkst",300),("du","freust",300),("du","nervst",300),("du","störst",300),("du","liest",300),
    ("du","isst",300),("du","zahlst",300),("du","bezahlst",300),("du","verdienst",300),("du","lernst",300),
    ("du","wartest",300),
    ("hab","dich",500),("hab","ich",300),("hab","keine",300),("hab","kein",300),
    ("hab","es",300),("hab","nur",300),("hab","sie",300),("hab","mal",300),
    ("wir","sind",300),("wir","haben",300),("wir","können",300),("wir","wollen",300),("wir","müssen",300),
    ("jetzt","mal",300),("jetzt","aber",200),("jetzt","wirklich",200),("jetzt","erst",300),
    ("jetzt","gleich",200),
]
pair_skipped = []
pair_ok = []
for p, n, c in PAIRS:
    pk, nk = p.lower(), n.lower()
    if pk not in de:
        pair_skipped.append((p, n, c, "prev not in dict")); continue
    if nk not in de:
        pair_skipped.append((p, n, c, "next not in dict (M3?)")); continue
    pair_ok.append((p, n, c, pair.get((pk, nk), 0)))

# ---------------- EN adds ----------------
EN_ADDS = [("Greece", 1722, "PROPER_NOUN")]
en_missing = [(s, f) for s, f, _ in EN_ADDS if s.lower() not in en]

# ---------------- write machine-readable apply inputs ----------------
with io.open(os.path.join(SP, "d584_apply_adds.tsv"), "w", encoding="utf-8") as f:
    f.write("surface\tfreq\tmass\tclass\n")
    for s, freq, m, cls in sorted(adds):
        f.write("%s\t%d\t%d\t%s\n" % (s, freq, m, cls))
with io.open(os.path.join(SP, "d584_apply_pairs.tsv"), "w", encoding="utf-8") as f:
    f.write("prev\tnext\tcount\texisting_count\n")
    for p, n, c, ex in sorted(pair_ok):
        f.write("%s\t%s\t%d\t%d\n" % (p, n, c, ex))
with io.open(os.path.join(SP, "d584_apply_en_adds.tsv"), "w", encoding="utf-8") as f:
    f.write("surface\tfreq\tpos\n")
    for s, freq in en_missing:
        f.write("%s\t%d\tPROPER_NOUN\n" % (s, freq))

# ---------------- write the review markdown ----------------
with io.open(os.path.join(SP, "d584_review_de_hygiene.md"), "w", encoding="utf-8") as f:
    f.write("# D-584 Review-Liste 1/3 — DE-Bigramm-Hygiene (dict-Ergänzungen + Row-Entfernungen)\n\n")
    f.write("Stand: geprüft gegen `dictionaries/de/dict.tsv` (189.430 Surface-Fomen) und `dictionaries/de/bigram.tsv` (79.393 Rows), Lookup-Semantik der Runtime (case-fold, `InMemoryDictionaryStore`).\n\n")
    f.write("## Ist-Befund\n\n")
    f.write("- Verwaiste Rows (runtime-gefoldet): **1.628** von 79.393 — davon 349 EN-Leakage-Paare, 15 non-alpha, 29 beide Seiten unbekannt, 1.235 genau eine Seite unbekannt; **855 verschiedene verwaiste Wörter**.\n")
    f.write("- Die Rows sind NICHT tot: `InMemoryDictionaryStore.nextWords()` zeigt unbekannte Successors als Chips an (`?: successor`, Zeile 286) — Junk-Chips wie `du → nord`, `max → planck`, `in → madrid`.\n")
    f.write("- Plan-Stand vom 26.11. war 1.199; die Differenz erklärt sich aus M1s dict-Entfernungen (nbsp/Fragmente/Archaisms) — alle Plan-Beispiele (`planck`, `udssr`, `bar→from`) sind enthalten.\n\n")
    f.write("## Klasse ADD — Wörter ins dict.tsv aufnehmen (%d Wörter, NOUN,PROPER_NOUN, freq = max(Bigramm-Masse, 200))\n\n" % len(adds))
    f.write("Systematischer Länder-/Reisegeographie-Gap-Fill; Existing-Precedenz: `Berlin`/`Wien`/`Goethe` als NOUN,PROPER_NOUN. Jede Zeile strikbar.\n\n")
    f.write("| Surface | freq | Bigramm-Masse | Klasse |\n|---|---|---|---|\n")
    for s, freq, m, cls in sorted(adds, key=lambda x: (x[3], -x[2])):
        f.write("| %s | %d | %d | %s |\n" % (s, freq, m, cls))
    f.write("\n## Klasse DROP — Rows entfernen (%d der 1.628 Rows; die übrigen %d werden durch die ADDs unverwaist)\n\n" % (dropped, resolved))
    f.write("- **EN-Leakage-Paare (349 Rows, beiderseits EN-known):** `of→the` 1350, `from→till` 1161, `bar→from` 816, `university→of` 591, `max→planck` 285, `academy→of` 269, `game→boy` 174, `of→the`-Klasse komplett (Anhang: `d584_de_en_leakage.tsv`).\n")
    f.write("- **Personen (alle DROP-Rows):** `sebastian`, `ilias`, `merkel` 235, `angela`, `fraunhofer`, `planck` 517, `leonardo`, `scholl`, `clemens`, `immanuel`, `moritz`, `marc`, `shakespeare`, `gandhi`, `hitler`-Klasse (EN), `willy`, `katharina`, `anne`, `rainer`, `edmund`, `erwin`, `clara`, `viktor`, `boris`, `kim`, `olaf` …\n")
    f.write("- **Datiert/enzyklopädisch:** `udssr` 436, `jugoslawien` 206, `byzanz`, `karthago`, `cheops`, `gallien`, `habsburg`, `nowgorod`, `germanien`, `hispanien`, `judäa`, `mesopotamien`, `alexandrien`, `atlantis` …\n")
    f.write("- **Alte Orthografie:** `daß` 588 — Rows DROP; `daß` kommt zusätzlich in die Gate-German-Artefact-Denylist (D-473-followup-Politik wie `aßt`).\n")
    f.write("- **Kleinflüsse:** `lahn` 237, `neiße` 316, `ems`, `eider`, `eder`, `inn`, `werra`, `drau`, `peene`, `enns`, `kinzig`, `aare`, `mur`, `rems`, `ilm`, `regnitz`, `lech` … (Wikipedia-Register, kein Chat-Wert; Große bleiben: Spree/Maas/Isar/Themse → ADD).\n")
    f.write("- **Dörfer/Kleinstädte < 150:** `herford`, `detmold` 106, `cella`-Klasse, `bochum`-Ausnahmen oben …\n")
    f.write("- **Non-alpha (15 Rows):** `rené→descartes` 94, `von→córdoba`, `salvador→dalí`, `ʿabd→al`, `art→déco` … — nie tippbar im DE-Layout-Kontext, DROP.\n")
    f.write("- **EN-Wörter ohne DE-Lesart:** `of` 9087, `from` 2936, `at` 938, `and`, `for`, `to`, `boy`, `may`, `trade`, `rolling`, `male`, `bull`, `hoc`/`laude`/`situ`/`rasa` (lateinische Phrasen-Splitter) …\n\n")
    f.write("## guards (auto-geprüft, nicht in ADD gelandet)\n\n")
    for s, cls, why in skipped:
        f.write("- %s (%s): %s\n" % (s, cls or "-", why))
    f.write("\nErgebnis nach Anwendung: verwaiste Rows = 0 (ADD-löst die übrigen), `quality_gate.py` mit neuem Bigramm-Hygiene-Check grün.\n")

with io.open(os.path.join(SP, "d584_review_de_chat_contexts.md"), "w", encoding="utf-8") as f:
    f.write("# D-584 Review-Liste 2/3 — DE-Chat-Kontext-Paare (kuratierte Floors, keine Korpus-Erfindung)\n\n")
    f.write("Ziel 3 des Plans: Chat-Funktionswort-Kontexte bekommen saubere Continuations; M2-Golden-Set misst Vorher/Nachher (`nextword_chat @12` 39 %% → Ziel-Anhebung). Kontraktions-Paare (`wie geht's`-Klasse) wanderen bewusst in M3/D-583 — `gehts`/`geht's` ist noch nicht im dict.\n\n")
    f.write("## Paare (%d; insert-or-replace; Tiers: A 800/B 600-500/C 400-300/D 200)\n\n" % len(pair_ok))
    f.write("| prev | next | count (Floor) | existierender Count |\n|---|---|---|---|\n")
    for p, n, c, ex in sorted(pair_ok, key=lambda x: (-x[2], x[0])):
        f.write("| %s | %s | %d | %s |\n" % (p, n, c, str(ex) if ex else "—"))
    f.write("\n## auto-übersprungen (Wort fehlt im dict — M3-Territorium)\n\n")
    for p, n, c, why in pair_skipped:
        f.write("- %s→%s (%d): %s\n" % (p, n, c, why))
    f.write("\n## Kontext-Abdeckung nach Anwendung (Ziel 3: ≥ 50 saubere Continuations je Kontext)\n\n")
    ctxs = collections.defaultdict(set)
    for p, n, c in big:
        ctxs[p.lower()].add(n.lower())
    newpairs = collections.defaultdict(set)
    for p, n, c, ex in pair_ok:
        newpairs[p.lower()].add(n.lower())
    for ctx in ("ich", "du", "hab", "jetzt", "mal", "danke", "hallo", "du", "gute", "bis", "liebe", "viele", "alles", "macht", "wie"):
        before, added = len(ctxs.get(ctx, set())), len(newpairs.get(ctx, set()))
        f.write("- `%s` → %d vorhandene + %d neue Continuations = %d\n" % (ctx, before, added, before + added))
    f.write("\nHinweis: `ich`/`du`-Grids nähern Ziel 3 deutlich an; wo < 50 bleibt, wird es ehrlich in der History gemeldet (keine Korpus-Erfindung).\n")

with io.open(os.path.join(SP, "d584_review_en_refresh.md"), "w", encoding="utf-8") as f:
    f.write("# D-584 Review-Liste 3/3 — EN-Bigramm-Refresh (Hygiene-Refresh, Aufwand klein per Plan)\n\n")
    f.write("EN-Bigramm: `app/src/main/assets/en/bigram.tsv`, 79.839 Rows, seit dem ersten Build nie refreshet. Full-Corpus-Rebuild bleibt dokumentierte Option (neuer Dump durch den Builder); diese Runde fährt die Hygiene + ein ADD.\n\n")
    f.write("## Ist-Befund\n\n")
    f.write("- Verwaiste Rows (runtime-gefoldet): **3.135** — 1.613 verschiedene verwaiste Wörter; darin 80 non-alpha-Rows (`köppen`, `são`, `bahá'í`, `encyclopædia` …) und die `gt`-Artefakt-Kontexte (39 Rows, `&gt;`-Rest).\n")
    f.write("- Junk-Chips live: `the → bahá'í`, `climate → köppen`, `sinn → féin`, `united → states` (Name-Kontexte) etc.\n\n")
    f.write("## ADD (1 Wort)\n\n")
    f.write("| Surface | freq | Begründung |\n|---|---|---|\n")
    f.write("| Greece | 1722 | D-570-Casualty mit realer Bigramm-Masse; EN-dict führt Länder als PROPER_NOUN (France 6416, Brazil 1559) — Griechenland ist Chat-real („vacation in Greece“). |\n\n")
    f.write("## Bewusst NICHT re-added (D-570/D-575-Entscheidung steht)\n\n")
    f.write("`United` 33.718, `Gulf`, `Bureau`, `Testament`, `Isle`, `John`, `York`, `Los`, `Angeles` — alle in der Gate-Denylist („force-cap-only class … must stay gone“). Deren Bigramm-Rows (überwiegend Name-Kontexte wie `united→states`) sterben mit dem Hygiene-Drop; die Wörter bleiben weg. (Wenn du das anders entscheidest, ist `united` ADJECTIVE-Re-Add + Denylist-Entfernung ein eigener, kleiner Nachtrag.)\n\n")
    f.write("## DROP (3.135 − Greece-rows Rows)\n\n")
    f.write("- **Name-Splitter/Personen:** `york` 9572, `john` 7449, `san` 3645, `los` 3143, `william`, `james`, `charles`, `henry`, `george`, `david`, `angeles`, `paul`, `hong`, `kong`, `louis`, `alexander`, `thomas`, `robert`, `richard`, `francisco`, `jean`, `mary`, `martin`, `edward`, `peter`, `joseph`, `elizabeth`, `hitler`, `michael`, `albert`, `francis`, `arthur`, `cambridge`, `shah`, `khan`, `ibn`, `sox`, `billboard`, `ohio` …\n")
    f.write("- **LaTeX-/Markup-Reste:** `mathbf` 775, `gt`-Kontexte 39.\n")
    f.write("- **Non-alpha (80 Rows):** `bahá'í`-Zerlegungen, `köppen`, `tène`, `fáil`, `encyclopædia`, `kraków`, `josé`, `françois`, `bahá'u` …\n")
    f.write("- **Fremdsprachen-Splitter:** `são`, `tène`, `le` 1054 (frz. Artikel), `costa` 640 (Costa-Rica-Fragment), `myanmar` 43 …\n\n")
    f.write("Ergebnis: EN-Orphans = 0; `BUNDLED_DICTIONARY_VERSION` 4 → 5 (EN-Asset-Änderung, M8-Pin); kein EN-Pack-Push (English ist gebündelt, nie katalogisiert).\n")

print("adds: %d (skipped guards: %d)" % (len(adds), len(skipped)))
for s, cls, why in skipped:
    print("  SKIP %-22s %s" % (s, why))
print("pairs: %d ok, %d skipped" % (len(pair_ok), len(pair_skipped)))
for p, n, c, why in pair_skipped:
    print("  SKIP %s->%s: %s" % (p, n, why))
print("en adds: %d" % len(en_missing))
print("\nfiles written: d584_apply_adds.tsv, d584_apply_pairs.tsv, d584_apply_en_adds.tsv,")
print("d584_review_de_hygiene.md, d584_review_de_chat_contexts.md, d584_review_en_refresh.md")
