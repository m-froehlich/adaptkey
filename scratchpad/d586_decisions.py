# -*- coding: utf-8 -*-
# D-586 decisions - the single source of truth for the DE confusables audit (M6).
#
# Method = the EN D-573 precedent, word-by-word reviewed over the QWERTZ scan
# (scratchpad/d586_rare_enriched.tsv, 630 distinct rare sides of the 658 pairs >= 0.70):
#
#   RAISE  - every real German word / real or plausibly-typed proper noun among the rare
#            sides: bumped to at least ceil(safeFreq/75) over its WORST (highest-freq)
#            silent partner, which drops the pair ratio to <= 75 and the known-word
#            override score to <= 0.695 - below EVERY aggressiveness level's auto
#            threshold (CAUTIOUS 0.90, MEDIUM 0.75, AGGRESSIVE 0.70, read from
#            AutocorrectAggressiveness.kt). The bump is capped at ~1.33% of the rival's
#            frequency by construction, so the word stays rare.
#   REMOVE - the junk classes (word-by-word reviewed): keyboard/tokeniser fragments,
#            EN/foreign strays with no German usage, archaic spelling variants,
#            and minted WRONG verb forms (begann->"begannt" class).
#   EXEMPT - the surfaces on GermanRules.bundledConfusablesBlacklist() ("due"); their
#            pairs are cured by the existing BUNDLED blacklist seeding (D-573 policy).
#
# Names line (DE keeps proper nouns as a class - Anna/Karl/Berlin precedent): any real
# or plausibly typed person/place/fictional name RAISES, however obscure. Removed
# capitals are only: EN words, foreign WORDS (not names), archaic spellings, fragments.

REMOVE = {
    # -- tokeniser/keyboard fragments (no German lexeme) --------------------------
    "bie": "fragment", "ck": "fragment", "dx": "fragment", "fec": "fragment",
    "ger": "fragment", "aut": "fragment", "con": "fragment", "coll": "fragment",
    "gun": "fragment", "lb": "fragment", "mun": "fragment", "nin": "fragment",
    "ons": "fragment", "pri": "fragment", "sab": "fragment", "ser": "fragment",
    "ses": "fragment", "ue": "fragment", "una": "fragment", "uu": "fragment",
    "ver": "fragment", "vir": "fragment", "ze": "fragment", "kan": "fragment",
    "vie": "fragment", "ke": "fragment", "ner": "fragment", "een": "fragment",
    "har": "fragment", "hum": "fragment", "tum": "fragment", "mat": "fragment",
    "mot": "fragment", "ej": "fragment", "iur": "fragment", "jur": "fragment",
    "ine": "fragment", "ln": "fragment", "lm": "fragment", "ij": "fragment",
    "ik": "fragment", "omne": "fragment (Latin stray)",
    # -- EN strays (no German usage) ----------------------------------------------
    "his": "EN stray", "well": "EN stray", "feet": "EN stray", "do": "EN stray",
    "on": "EN stray (freq 1085 - the headline leakage row)", "bare": "EN stray",
    "Kitchen": "EN stray", "Processor": "EN stray", "Methods": "EN stray",
    "Meet": "EN stray", "Week": "EN stray", "Loo": "EN stray", "Blur": "EN stray",
    "Bold": "EN stray", "Burn": "EN stray", "Ends": "EN stray", "Fork": "EN stray",
    "Goth": "EN stray", "Junk": "EN stray", "Rebel": "EN stray", "Reds": "EN stray",
    "Rim": "EN stray", "Rolls": "EN stray (brand prefix, never standalone)",
    "Stuff": "EN stray", "Wet": "EN stray",
    # -- archaic spelling variants / non-standard surfaces (D-473-followup policy) -
    "saz": "archaic (mhd.)", "dah": "archaic", "nit": "dialect spelling; the ceil-cure "
         "(3114) would rank it above standard words - removed instead",
    "lassem": "not a German inflection",
    "Rauh": "pre-reform spelling of rau", "Ehr": "archaic spelling of Ehre",
    "Sunne": "archaic spelling of Sonne", "Magia": "archaic/foreign spelling of Magie",
    "Turk": "pre-reform/foreign", "Serif": "EN typography term (German: Serife)",
    "Mahn": "non-standard surface (lemma mapping artefact of mahnen)",
    # -- foreign words (not names) -------------------------------------------------
    "Sogn": "Norwegian word", "Rah": "interjection/noise",
    "Hor": "foreign fragment", "Biot": "fragment of Biotop", "Kirs": "fragment",
    "Ant": "EN fragment", "Armed": "EN word", "Coded": "EN word",
    "Dunge": "unattested", "Reide": "unattested", "Schucht": "unattested",
    "Gele": "unattested", "Hertog": "Dutch word", "Moo": "onomatopoeia/EN",
    "Cur": "fragment/foreign", "Frith": "Old English word", "Mas": "Spanish word",
    "Tov": "Hebrew word",
    # -- minted WRONG verb forms (konjugation artefacts, never valid German) -------
    "gehr": "wrong (gehen: geh/gehe/geht)", "gort": "wrong (gären: gar/goren)",
    "verlauft": "wrong (verlaufen: verläuft)", "erring": "wrong (erringen: errang)",
    "grifft": "wrong (greifen: griff)", "begannt": "wrong (beginnen: begann)",
    "befingt": "wrong (befangen has no such form)", "befundet": "wrong (befinden: befand)",
    "begingt": "wrong (begehen: begeht)", "gegrenzt": "wrong (no such verb)",
}

# The only exempt surface: GermanRules.bundledConfusablesBlacklist() = {due, sue, ddr, aks};
# of the 630 rare sides exactly "due" appears (its pair due->die is cured by the
# BUNDLED blacklist seeding). sue/ddr/aks are not dict rows at all (unknown-path words).
EXEMPT = {"due"}

REASONS_RAISE = {
    "word": "real word - raised to the safe/75 floor",
    "name": "real proper noun (DE keeps names as a class) - raised to the safe/75 floor",
    "register": "deliberate D-583 register floor - raised so the register word cannot be "
                "silently rewritten (the value the register round added is protected, not undone)",
}

# Explicit proper-noun surfaces among the raises (word-by-word reviewed): places, rivers,
# persons (real + fictional with German typing reach), names of any obscurity - the kept
# DE class. Everything raised that is NOT here is a real common word / real flexion.
NAME_RAISE = {
    "Aby", "Aram", "Basie", "Baz", "Birg", "Bohn", "Brieg", "Caro", "Charley", "Che",
    "Davie", "Ense", "Falk", "Farge", "Haden", "Hana", "Hansea", "Janes", "Juno", "Junos",
    "Jaguare", "Jaguaren", "Jaguars", "Kael", "Karp", "Katte", "Louie", "Mao", "Marja",
    "Maris", "Marot", "Menten", "Mau", "Ned", "Nea", "Ogden", "Otte", "Paros", "Plath",
    "Rohan", "Ronan", "Shen", "Sith", "Thomae", "Worf", "Wyhl", "Wyhlen",
}
