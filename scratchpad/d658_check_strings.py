# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-658: re-check the translation slips against scratchpad/d658_strings.py.

import re
import sys

sys.stdout.reconfigure(encoding="utf-8")

text = open("scratchpad/d658_strings.py", encoding="utf-8").read()
suspects = [
    "约定", "целиком і", "передпробі", "întorciinițeaua", "nenechávají", "nenechávajú",
    "neskār", "rakub", "ysbar", "slinen tilbyder", "μενύ", "taşimayan", "açıqkən",
    "žieta", "žietos", "podgonjava", "wpisawane", "chip-cipka", "preklopivo",
    "preklopljivo", "ilgaespiešanas", "kvaliteedisoorit", "esiridas", "noputatavaid",
    "Hetkun", "aksentinväriseellä", "understa", "forbakede", "bogstavsidet",
    "forslagsslinjen", 'dalam sekilas"', "naiistorbo", "pagbuting", "panging-tap",
    "nakaunang", "kishazio", "kisichosakinishwa", "kinageuka", "kupokeza", "raudi",
    "o‘z-o‘zidan qo‘llanadi", "čip-savjet kratko je", "Прво уз", "условну реч",
    "саме собе", "strony liter", "laatu pisteen", "kielipakket-", "paljailta",
    "virkkeen sijaan", "!?# ,", "konvansiyonu",
]
bad = 0
for s in suspects:
    hits = len(re.findall(re.escape(s), text))
    if hits:
        print("STILL:", repr(s), hits)
        bad += 1
print("clean" if bad == 0 else f"{bad} suspects remain")
