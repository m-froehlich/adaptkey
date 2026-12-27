# -*- coding: utf-8 -*-
# D-616.1 (Q18/en) curated decisions: encodes the hand-judged KEEP/RETAG calls for the
# census classes that are not decided by a mechanical class rule. Input: the census output
# (scratchpad/d616_q18_census.tsv, report-only). Output: scratchpad/d616_q18_decisions.tsv
# (surface, freq, band, census-class, decision, source). REPORT/PLAN ARTIFACT - the apply
# round consumes this file only after user Go.
#
# Decision rules (review list scratchpad/d616_q18_review_list.md):
#   KEEP  - the surface is an ordinary English word with a lowercase sense (stays plain NOUN)
#   RETAG - add PROPER_NOUN (NOUN,OTHER -> NOUN,PROPER_NOUN,OTHER; enum order PartOfSpeech.kt)
# Class defaults: RETAG-shield/FAM-RETAG-shield, ALLCAPS/FAM-ALLCAPS, ROMAN/FAM-ROMAN,
#   MIXEDCASE (except unit symbols), REVIEW-bothcap below the hand-judged band, and every
#   FAM-* row follows its base row's decision.
# Cost asymmetry per D-610: a wrongly retagged real word keeps its chip and loses only its
#   silent-correction eligibility; a wrongly kept name stays in the noun-penalty class.
#   Nothing in this round drops.
import io

CENSUS = "scratchpad/d616_q18_census.tsv"
OUT = "scratchpad/d616_q18_decisions.tsv"

# --- hand-judged KEEPs, bothcap freq >= 100 (264-row band, judged row by row) ---
KEEP_100 = {
    # everyday common words stored capitalized-only (the fold surface serves the word)
    "National", "King", "Union", "Western", "God", "Act", "Royal", "Emperor", "Congress",
    "Saint", "Cup", "Lord", "Sun", "Prince", "Conference", "Justice", "Queen", "Pope",
    "Golden", "Communist", "Republican", "Duke", "Ottoman", "Sir", "Doctor", "Lady",
    "Gospel", "Afghan", "Baptist", "Earl", "Chancellor", "Colonel", "Princess", "Admiral",
    "Commissioner", "Senator", "Empress", "Lion", "Tiger", "Rabbi", "Crusade", "Epistle",
    "Methodist", "Mongol", "Democrat", "Oriental", "Aboriginal", "Basque", "Catholicism",
    "Arctic", "Mercury", "Eagle", "Treasury", "Renaissance", "Negro", "Ivy", "Afro",
    "Creole", "Gnostic", "Boolean", "Python", "Trojan", "Whig", "Tory", "Bolshevik",
    "Latino", "Venetian", "Bavarian", "Bohemian", "Patriot", "Rainbow", "Carnival",
    "Marathon", "Phantom", "Swan", "Crow", "Mosquito", "Jaguar", "Canary", "Hurricane",
    "Derby", "Jubilee", "Corona", "Atlas", "Daisy", "Challenger", "Puritan", "Unitarian",
    "Evangelist", "Loyalist", "Federalist", "Zionist", "Anabaptist", "Florentine",
    "Lombard", "Gulag", "Politburo", "Zeppelin", "Jeep", "Visa", "Fender", "Pollock",
    "Pike", "Gill", "Rand", "Jersey", "Wellington", "Cheddar", "Burgundy", "Coke",
    "Java", "Mac", "Macintosh", "Android", "Ethernet", "Unix", "Adobe", "Mecca", "Apple",
    "Ford", "Brown", "Bell", "Fox", "Jack", "Guy", "Robin", "Frank", "Jay", "Glen",
    "Christian", "Sheikh", "Kaiser", "Countess", "Viscount", "Elector", "Jeroboam",
    "Mamluk", "Dame", "Miss", "Reverend", "Apostle", "Anglo", "Confederate",
}

# --- hand-judged KEEPs, bothcap 12-49 band ---
KEEP_12_49 = {
    "Afghani", "Aliyah", "Alsatian", "Ammonite", "Angora", "Atman", "Babbitt", "Bantam",
    "Barb", "Begum", "Bolivar", "Bolshevism", "Bong", "Boomer", "Bora", "Bozo", "Brahman",
    "Brahmin", "Brownie", "Burg", "Burger", "Caesarian", "Carib", "Cavalier", "Celt",
    "Cepheid", "Chai", "Chartist", "Chesterfield", "Chihuahua", "Chinook", "Chow",
    "Cockney", "Columbine", "Congregationalist", "Corolla", "Covenanter", "Cubist",
    "Cynic", "Dachshund", "Dadaism", "Dadaist", "Damascene", "Decalogue", "Deke", "Desi",
    "Dodger", "Doge", "Druid", "Egyptologist", "Egyptology", "Epiphany", "Episcopalian",
    "Excellency", "Fab", "Fraktur", "Frankfurter", "Galloway", "Gee", "Goons", "Goon",
    "Grad", "Hamburger", "Henley", "Hessian", "Highness", "Hoosier", "Jock", "Klondike",
    "Krugerrand", "Ladino", "Lib", "Libra", "Lindy", "Lolita", "Lothario", "Luddite",
    "Lusophone", "Madam", "Margarita", "Margherita", "Martini", "Maverick", "Mikado",
    "Molly", "Mojo", "Monsignor", "Mustang", "Nightingale", "Nimrod", "Ogham", "Omicron",
    "Orientalism", "Oriole", "Packer", "Padawan", "Paddy", "Pap", "Pee", "Peripatetic",
    "Philistine", "Pinto", "Platonist", "Pollack", "Pom", "Primus", "Prof", "Puma",
    "Quisling", "Rehoboam", "Ripper", "Romaine", "Rosebud", "Rubicon", "Sabra",
    "Sargasso", "Sasquatch", "Satanism", "Satanist", "Scot", "Seagull", "Shaker",
    "Shiraz", "Smiley", "Sphinx", "Spitfire", "Spitz", "Sputnik", "Stetson", "Stinger",
    "Stonewall", "Superfund", "Swede", "Sybil", "Tesla", "Thunderbird", "Tomahawk",
    "Tropic", "Typhoon", "Tyrolean", "Universalist", "Ute", "Valkyrie", "Vandal",
    "Wanderer", "Whetstone", "Whit", "Wolverine", "Wren", "Xing", "Yeshiva", "Yogi",
    "Zee", "Bolognese",
}

# --- hand-judged KEEPs, bothcap 50-99 band ---
KEEP_50_99 = {
    "Anglophone", "Baba", "Bedouin", "Berliner", "Bluebird", "Caucasian", "Champagne",
    "Chianti", "Colt", "Corinthian", "Cossack", "Cub", "Dalmatian", "Dart", "Darwinian",
    "Darwinism", "Dauphin", "Dee", "Deism", "Doc", "Dorian", "Epicurean", "Fiat",
    "Francophone", "Freemason", "Gala", "Gentile", "Goliath", "Gopher", "Grandmaster",
    "Greyhound", "Gypsy", "Highlander", "Hornet", "Hulk", "Hun", "Islander", "Jacobin",
    "Jenny", "Kaddish", "Karen", "Labrador", "Lagrangian", "Leviathan", "Limbo",
    "Madeira", "Madras", "Mariner", "Martian", "Mohawk", "Muppet", "Muse", "Neanderthal",
    "Olympiad", "Panther", "Parliamentarian", "Pilgrim", "Piper", "Playboy",
    "Pomeranian", "Quaker", "Ranger", "Reconstructionist", "Rep", "Romano", "Samaritan",
    "Savannah", "Scotch", "Shetland", "Stoic", "Sutra", "S\u016btra", "Tao", "Templar",
    "Thoroughbred", "Trinitarian", "Valentine",
}

# --- hand-judged KEEPs, bothcap < 12 band ---
KEEP_LT12 = {
    "Abecedarian", "Academician", "Anglophile", "Angstrom", "Argonaut", "Bajan",
    "Bakewell", "Balti", "Bannock", "Beamer", "Bibb", "Blockhead", "Bronco", "Brutalist",
    "Bubba", "Buckeye", "Caesarean", "Cardi", "Casanova", "Cheviot", "Chinoiserie",
    "Civ", "Copperhead", "Delftware", "Earthling", "Earthrise", "Festschrift",
    "Foxhound", "Francophile", "Gentoo", "Glengarry", "Gouda", "Haftarah", "Hatter",
    "Hollander", "Homburg", "Husky", "Imagist", "Islamophobia", "Jammer", "Kop",
    "Kshatriya", "K\u00f6lsch", "Laker", "Luger", "Mademoiselle", "Mannerist",
    "Marigold", "Marsala", "Martello", "Mastiff", "Mastodon", "Mayday", "Merino",
    "Methuselah", "Mochi", "Mongoloid", "Monophysite", "Negroid", "Negus",
    "Neogrammarian", "Nereid", "Newspeak", "Pacer", "Padre", "Papillon", "Papist",
    "Parmesan", "Pavlova", "Peep", "Pinhead", "Pleiad", "Quonset", "Realpolitik",
    "Riesling", "Ringer", "Rioja", "Rishon", "Roundhead", "Sapphic", "Saturnalia",
    "Sazerac", "Scouse", "Sherpa", "Southerner", "Strat", "Tartar", "Trotter",
    "Tupperware", "Wanderlust", "Western", "Western".replace("Western", "Westerner"),
    "Winnebago", "Wyandotte", "Yarborough", "Zed",
}

# --- REVIEW-both (38 rows, judged) ---
REVIEW_BOTH = {
    "KEEP": {"Congressman", "Utopia", "Brit", "Cyclops", "Englishman", "Gaon", "Midrash",
             "Ninja", "Keeshond", "Dutchman", "Metis", "Klansman", "Clansman",
             "\u00dcbermensch", "Tetragrammaton", "Kapu", "Chinaman", "Aktionsart",
             "Prez", "Bushman", "Sidhe", "Puli", "Savoyard"},
    "RETAG": {"Mr", "Atari", "Superman", "Chad", "Bordeaux", "Benz", "Airbus", "Stella",
              "Australopithecus", "Odeon", "Garda", "Smokey", "Nosferatu", "Shikoku",
              "Rodman"},
}

# --- REVIEW-multipos (46 rows, judged): genericized words keep, brand plurals retag ---
REVIEW_MULTIPOS = {
    "KEEP": {"Frisbee", "Frisbees", "Zoom", "Zooms", "Xeroxes", "Ubers", "Hoovers",
             "Photoshops"},
    "RETAG": {"Jesuses", "Hollywoods", "Columbuses", "Microsofts", "Easters", "Shakespeares",
              "Poes", "Facebooks", "Murphies", "Borgs", "Frankensteins", "Xboxes", "Niagaras",
              "Molotovs", "Instagrams", "Higgses", "Tarzans", "Yahoos", "Lazaruses",
              "Bangalores", "Bradshaws", "Lewinskys", "Napsters", "Segway", "Linotype",
              "Spocks", "Houdinis", "Reddits", "Marmite", "Nances", "Gmails", "Lyfts",
              "Tumblrs", "Gollums", "Linotypes", "Marmites", "Segways", "Voldemorts"},
}

# --- RETAG-cand (53 rows, judged): nationality/member/loan plurals keep, noise retag ---
RETAG_CAND = {
    "KEEP": {"Englishmen", "Klansmen", "Frenchmen", "Irishmen", "Dutchmen", "Cornishmen",
             "Scotsmen", "Welshmen", "Bushmen", "Englishwomen", "Swisses", "Bibles",
             "Illuminati", "Batswana", "Nepalis", "Slovenians", "Argentinians", "Laotians",
             "Tanzanians", "Zambians", "Paraguayans", "Uruguayans", "Ugandans", "Moldovans",
             "Elizabethans", "Edwardians", "Messrs", "Korans", "Prezzes", "Keeshonden",
             "Gaeltachta\u00ed", "\u00dcbermenschen", "Festschriften", "Midrashim",
             "Gaonim", "Rishonim", "Haftarot", "Welchmen", "Chinamen"},
    "RETAG": {"Islamics", "Christs", "Arabics", "Hermae", "Icelandics", "Erinyes",
              "Australopithecus".replace("Australopithecus", "Australopitheci"),
              "Komnenoi", "Comneni", "Sassaresi", "Tetragrammata", "Mithraea",
              "Mesdemoiselles", "Ponzis"},
}

# --- REVIEW-lowshield (2 rows, judged) ---
REVIEW_LOWSHIELD = {
    "KEEP": set(),
    "RETAG": {"Tais", "Mons"},
}

# --- KEEP-common (3 rows, judged) ---
KEEP_COMMON = {
    "KEEP": {"Turkey"},
    "RETAG": {"Neros", "Ras"},
}

# --- MIXEDCASE non-family: only units/lexical surfaces keep; every acronym/brand retags
#     (the D-610 acronym precedent: CD/DVD/XML-class retag, never drop) ---
KEEP_MIXEDCASE = {
    "OKs", "pH", "QWERTY", "McCarthyism", "keV", "MeV", "GeV", "TeV",
}

# classes whose rows retag mechanically (samples reviewed, no curation needed)
MECHANICAL_RETAG = {"RETAG-shield", "FAM-RETAG-shield", "ALLCAPS", "FAM-ALLCAPS",
                    "ROMAN", "FAM-ROMAN", "RETAG-cand-hand-default"}


def main():
    keep_all = (KEEP_100 | KEEP_12_49 | KEEP_50_99 | KEEP_LT12)
    hand = {}
    for w in keep_all:
        hand[w] = "KEEP"
    for w in REVIEW_BOTH["KEEP"]:
        hand[w] = "KEEP"
    for w in REVIEW_BOTH["RETAG"]:
        hand[w] = "RETAG"
    for w in REVIEW_MULTIPOS["KEEP"]:
        hand[w] = "KEEP"
    for w in REVIEW_MULTIPOS["RETAG"]:
        hand[w] = "RETAG"
    for w in RETAG_CAND["KEEP"]:
        hand[w] = "KEEP"
    for w in RETAG_CAND["RETAG"]:
        hand[w] = "RETAG"
    for w in REVIEW_LOWSHIELD["KEEP"]:
        hand[w] = "KEEP"
    for w in REVIEW_LOWSHIELD["RETAG"]:
        hand[w] = "RETAG"
    for w in KEEP_COMMON["KEEP"]:
        hand[w] = "KEEP"
    for w in KEEP_COMMON["RETAG"]:
        hand[w] = "RETAG"
    for w in KEEP_MIXEDCASE:
        hand[w] = "KEEP"

    rows = []
    with io.open(CENSUS, encoding="utf-8") as f:
        f.readline()
        for line in f:
            p = line.rstrip("\n").split("\t")
            if len(p) >= 6:
                rows.append(p)

    # family resolution: FAM-X rows follow their base's hand decision (default retag)
    base_dec = {p[0]: hand.get(p[0]) for p in rows}

    out = ["surface\tfreq\tband\tclass\tdecision\tsource"]
    counts = {}
    for p in rows:
        word, freq, band, klass = p[0], int(p[1]), p[3], p[4]
        if word in hand:
            decision, source = hand[word], "hand"
        elif klass.startswith("FAM-"):
            base = p[5].rsplit("'", 2)[-2] if "'" in p[5] else None
            dec = base_dec.get(base) if base else None
            decision = dec if dec else "RETAG"
            source = "family(%s)" % base
        elif klass in ("RETAG-shield", "ALLCAPS", "ROMAN", "MIXEDCASE",
                       "RETAG-cand") or klass == "REVIEW-lowshield":
            decision, source = "RETAG", "class-default"
        elif klass == "REVIEW-bothcap":
            decision, source = "RETAG", "band-default"
        elif klass == "REVIEW-multipos":
            decision, source = "RETAG", "class-default"
        else:
            decision, source = "RETAG", "class-default"
        counts[(decision, klass.split("-")[0] if klass.startswith("FAM-") else klass)] = \
            counts.get((decision, klass), 0) + 1
        out.append("%s\t%d\t%s\t%s\t%s\t%s" % (word, freq, band, klass, decision, source))

    with io.open(OUT, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(out) + "\n")

    total = {"KEEP": 0, "RETAG": 0}
    per_class_keep = {}
    for line in out[1:]:
        p = line.split("\t")
        decision, klass = p[4], p[3]
        total[decision] += 1
        if decision == "KEEP":
            per_class_keep[klass] = per_class_keep.get(klass, 0) + 1
    print("decisions: %d rows -> KEEP %d, RETAG %d" % (len(out) - 1, total["KEEP"], total["RETAG"]))
    print("KEEP per census class:")
    for k in sorted(per_class_keep, key=lambda x: -per_class_keep[x]):
        print("  %-24s %d" % (k, per_class_keep[k]))
    missing = []
    for grp in (REVIEW_BOTH, REVIEW_MULTIPOS, RETAG_CAND, REVIEW_LOWSHIELD, KEEP_COMMON):
        for w in grp["KEEP"] | grp["RETAG"]:
            if not any(r[0] == w for r in rows):
                missing.append(w)
    for w in keep_all:
        if not any(r[0] == w for r in rows):
            missing.append(w)
    if missing:
        print("NOT in census population (typo check):", ", ".join(sorted(set(missing))))


if __name__ == "__main__":
    main()
