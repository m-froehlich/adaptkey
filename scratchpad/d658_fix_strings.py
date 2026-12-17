# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-658 fixup: one-shot quality pass over scratchpad/d658_strings.py - corrects the translation
# slips found in the review (each pair must occur exactly once unless marked ALL).
# Run from the repo root: python scratchpad/d658_fix_strings.py

import sys
from pathlib import Path

PATH = Path("scratchpad/d658_strings.py")

# (old, new, expected count)
FIXES = [
    # uk
    ("речення целиком і доповнює", "речення ціліком і доповнює", 1),
    ("не показується в передпробі", "не показується заздалегідь", 1),
    ("фіолетовий чип-підказка", "фіолетова чип-підказка", 1),
    # ro
    ("ca să întorciinițeaua primei lui litere", "ca să întorci capitala primei lui litere", 1),
    ("pastile care doar se ating și reformatează", "pastile care acționează doar la atingere și reformatează", 1),
    # cs
    ("automatické změny rozvržení nenechávají", "automatické změny rozvržení nechávají beze změny", 1),
    ("fialová ✨ chip-cipka", "fialový ✨ chip", 2),
    ("Čipové časy z holých řad číslic", "Čipy času z holých řetězců číslic", 1),
    ("čipy, jež se jen klepnou", "čipy, které se dají jen klepnout", 1),
    ("úmluvné slovo času", "zavedené slovo pro čas", 1),
    # sk
    ("automatické zmeny rozloženie nenechávajú", "automatické zmeny rozloženie nechávajú nezmenené", 1),
    ("rastúce s každým slovníkovým kolo —", "rastúce s každým slovníkovým kolom —", 1),
    ("holých radov číslic", "holých reťazcov číslic", 1),
    ("chipy, ktoré sa len klepnú", "chipy, ktoré sa dajú len klepnúť", 1),
    ("úväzné slovo času", "zavedené slovo času", 1),
    # pl
    ("automatyczne zmiany układu nie zmieniają", "automatyczne zmiany zostawiają układ bez zmian", 1),
    ("dolny rząd strony liter niesie", "dolny rząd ekranu liter niesie", 1),
    ("wpisawane", "wpisywane", 1),
    ("pastylki, które tylko się dotyka i przeformatowują", "pastylki, które można tylko dotknąć, a które przeformatowują", 1),
    # lv
    ("izkārtojumu neskār", "izkārtojumu nemaina", 1),
    ("violeta ✨ šips-padoms", "violets ✨ padoms", 1),
    ("ilgaespiešanas", "ilgspiešanas", 1),
    # lt
    ("violetinė ✨ įdomioji žieta", "violetinė ✨ žymė", 1),
    ("Laiko žietos iš plikų", "Laiko žymės iš plikų", 1),
    ("tik paspaudžiamas žietas, kurias perrašo", "tik paspaudžiamas žymes, kurios perrašo", 1),
    ("žodyno žietos stovi priekyje", "žodyno žymės stovi priekyje", 1),
    ("kiekviena žietos dalis", "kiekviena žymės dalis", 1),
    ("švyti gintarui", "atsirodo gintaro spalvos", 1),
    ("su kiekviena žodynų rata", "su kiekvienu žodyno ratu", 1),
    # et
    ("esimest korda rakub", "esimest korda käivitub", 1),
    ("kvaliteedisoorit", "kvaliteedi hinnet", 1),
    ("ainult-noputatavaid kiipe", "ainult puudutatavaid kiipe", 1),
    ("seisavad kohesed sõnaraamatu-kiibid esiridas", "seisavad kohesed sõnaraamatu-kiibid esimeses reas", 1),
    # fi
    ("aksentinväriseellä", "aksentinvärisellä", 1),
    ("Hetkun automaattinen", "Heti kun automaattinen", 1),
    ("kielipakket-näkymään", "kielipakettinäkymään", 1),
    ("kielipakket-näkymässä", "kielipakettinäkymässä", 1),
    ("laatu pisteen", "laatupisteen", 1),
    ("Aika-sirut paljailta numeronäköisiltä", "Aika-sirut pelkistä numerosarjoista", 1),
    ("tarjoaa vain-napautettavia siruja", "tarjoaa vain napautettavia siruja", 1),
    ("kun numerot seisovat kohdistimen edessä, ei koskaan itsestään, ei mitään opita",
     "kun numerot ovat kohdistimen edessä, ei koskaan itsestään, mitään ei opita", 1),
    ("sovittaa niitä virkkeen sijaan", "sovittaa niitä virkkeen sijamuotoon", 1),
    # sv
    ("på understa raden", "på nedersta raden", 1),
    ("bär understa raden", "bär nedersta raden", 1),
    ("bara-tapbara brickor som omformar", "brickor som bara kan tryckas och som omformar", 1),
    # nb
    ("✨-brikk den kort", "✨-brikke den kort", 1),
    ("kun-tapbare brikker som omformer", "brikker som bare kan trykkes og som omformer", 1),
    ("matrisen med forbakede nuller", "matrisen med foranstilte nuller", 1),
    # da
    ("forslagsslinjen", "forslagslinjen", 3),
    ("bogstavsidet", "bogstavsiden", 1),
    ("slinen tilbyder kun-tapbare chips", "linjen tilbyder chips, der kun kan trykkes", 1),
    ("en konventionel tidsord", "et konventionelt tidsord", 1),
    # el
    ("γίνεται κεχριμπαρές και λέει", "παίρνει κεχριμπαρένιο χρώμα και λέει", 1),
    ("το μακρό πατημένο πηδά", "το παρατεταμένο πάτημα πηδά", 1),
    ("κουβαλά αφιερωμένο κουμπί", "κουβαλά ένα αφιερωμένο κουμπί", 1),
    ("το μενύ του μακριού πατήματος", "το μενού του μακριού πατήματος", 1),
    ("τσιπ που μόνο πατούνται", "τσιπ που λειτουργούν μόνο με πάτημα", 1),
    # tr
    ("taşimayan", "taşımayan", 1),
    ("dilin bir saat sözü konvansiyonu varsa onunla biçim", "dilin saat sözü geleneği varsa onunla biçim", 1),
    # az
    ("vicdanla deyir", "dürüstlüklə deyir", 1),
    ("adəti varsa onunla biçim", "adəti varsa, onunla qurulan biçim", 1),
    ("açıqkən", "açıq olduqda", 1),
    # id
    ("Versi dan kualitas paket bahasa dalam sekilas", "Versi dan kualitas paket bahasa dalam sekali pandang", 1),
    # fil
    ("hindi kailanman naiistorbo ka", "hindi kailanman nakakagambala sa iyo", 1),
    ("bawat pagbuting correction", "bawat pagpapabuti sa correction", 1),
    ("chip na panging-tap lang", "chip na puwedeng i-tap lang", 1),
    ("matrix na may nakaunang zero", "matrix na may zero sa unahan", 1),
    ("iniaayos grammatical", "iniaayos nang grammatical", 1),
    # sw
    ("chip ✨ ya zambarau kifupi inaeleza", "chip ✨ ya zambarau inakieleza kwa ufupi", 1),
    ("kinageuka rangi ya amber na kusema kwa njia yake", "hubadilika kuwa rangi ya amber na kusema kwa njia yake mwenyewe", 1),
    ("kifurushi kisichosakinishwa", "kifurushi kipya kilichosakinishwa", 1),
    ("kishazio", "kielelezi", 1),
    ("ikizirekebisha kwa kupokeza sentensi", "ikizirekebisha kulingana na kisarufi cha sentensi", 1),
    # uz
    ("lug‘at raudi bilan", "lug‘at raundi bilan", 1),
    ("chip taklif qiladi — yalang‘och", "chipni taklif qiladi — yalang‘och", 1),
    ("o‘z-o‘zidan qo‘llanadi", "o‘z-o‘zidan qo‘llanilmaydi", 1),
    ("lug‘at chipi oldinda turadi", "lug‘at chiplari oldinda turadi", 1),
    # ru
    ("там где у языка есть约定а, форму со словом времени", "там, где у языка есть принятое слово времени, форму с ним", 1),
    # hr / bs
    ("ljubičasta ✨ čip-savjet kratko je objašnjava", "ljubičasti ✨ čip-savjet kratko ga objašnjava", 1),
    ("ljubičasti ✨ čip-savjet kratko je objašnjava", "ljubičasti ✨ čip-savjet kratko ga objašnjava", 1),
    ("podgonjava pod padež rečenice", "prilagođava padežu rečenice", 2),
    ("preokrenuli veliko slovo njezina prvog slova", "prebaciti prvo slovo riječi u suprotni slučaj", 1),
    ("preokrenuli veliko slovo njenog prvog slova", "prebaciti prvo slovo riječi u suprotni slučaj", 1),
    ("preklopivo u postavkama", "promjenjivo u postavkama", 1),
    ("preklopljivo u postavkama", "promjenjivo u postavkama", 1),
    # sr
    ("чип-савет ✨ кратко је објашњава", "чип га кратко објашњава", 1),
    ("у смиреној редоследу", "у смиреном редоследу", 1),
    ("Прво уз тастер", "Одмах уз тастер", 1),
    ("подразумевано укључен, преклопив у подешавањима", "подразумевано укључено, променљиво у подешавањима", 1),
    ("условну реч времена", "утврђену реч за време", 1),
    ("никад саме собе", "никад саме по себи", 1),
    ("подгонава под падеж реченице", "прилагођава падежу реченице", 1),
    ("светли ћилибарно", "сјаји ћилибарно", 1),
    # hu
    ("Közvetlen a !?# gomb mellett", "Közvetlenül a !?# gomb mellett", 1),
    ("nem előzethez és nem kerül fel", "nem jelenik meg előnézetben és nem kerül fel", 1),
    # the "!?# ," spacing slip across the f44 descriptions (fr/es/it/pt/ro/id/ms/sw)
    ("!?# ,", "!?#", 8),
]


def main() -> None:
    text = PATH.read_text(encoding="utf-8")
    problems = []
    for old, new, expected in FIXES:
        n = text.count(old)
        if n != expected:
            problems.append(f"count {n} != {expected}: {old[:60]!r}")
            continue
        text = text.replace(old, new)
    if problems:
        print("PROBLEMS:")
        for p in problems:
            print("  ", p)
        sys.exit(1)
    PATH.write_text(text, encoding="utf-8")
    print(f"applied {len(FIXES)} fixes")


if __name__ == "__main__":
    main()
