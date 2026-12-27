# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-647 string pass: the two double-shift case tips' chip strings, for all 31 translation
# directories (the English references d647_tip_case_change_chip / d647_tip_reclaim_case_chip were
# added by hand to values/strings.xml; drafts per the standing D-478 rule, terminology mirrored
# from the same feature's own D-89 f34 strings per locale - Umschalt/Maj/Mayús/Maiusc/Skift,
# Groß-/Kleinschreibung/casse/mayúscula/maiuscola/касса...).
# Idempotent per name. Run from the repo root: python scratchpad/d647_strings.py
#
# Byte-level insertion (the D-559 lesson, see scratchpad/d559_strings.py).

from pathlib import Path
import sys

sys.stdout.reconfigure(encoding="utf-8")

RES = Path("app/src/main/res")

# locale -> (tip A case-change text, tip B reclaim text)
STRINGS = {
    "values-de": (
        "✨ Doppeltipp auf Umschalt kippt das getippte Wort groß/klein - auch mehrfach; Vorschläge und Gelerntes folgen.",
        "✨ Nachträglich etwas ändern? Hol das Wort zurück und tipp zweimal auf Umschalt - es kippt groß/klein.",
    ),
    "values-fr": (
        "✨ Un double appui sur Maj inverse la casse du mot tapé - encore et encore ; suggestions et apprentissages suivent.",
        "✨ Un mot déjà écrit à corriger ? Récupérez-le puis appuyez deux fois sur Maj - la casse bascule.",
    ),
    "values-es": (
        "✨ Un doble toque en Mayús invierte la mayúscula de la palabra escrita - una y otra vez; sugerencias y aprendizajes la siguen.",
        "✨ ¿Quieres corregir algo después? Recupera la palabra y toca dos veces Mayús - la mayúscula se invierte.",
    ),
    "values-it": (
        "✨ Un doppio tocco su Maiusc inverte la maiuscola della parola scritta - ancora e ancora; suggerimenti e apprendimenti la seguono.",
        "✨ Vuoi corregere qualcosa dopo? Recupera la parola e tocca due volte Maiusc - la maiuscola si inverte.",
    ),
    "values-pt": (
        "✨ Um toque duplo no Shift inverte a caixa da palavra escrita - repetidamente; sugestões e aprendizados acompanham.",
        "✨ Quer corrigir algo depois? Recupere a palavra e toque duas vezes no Shift - a caixa inverte.",
    ),
    "values-nl": (
        "✨ Een dubbeltik op Shift wisselt het hoofdlettergebruik van het getypte woord - telkens opnieuw; suggesties en geleerde woorden volgen.",
        "✨ Iets achteraf aanpassen? Haal het woord terug en tik twee keer op Shift - het hoofdlettergebruik wisselt.",
    ),
    "values-ru": (
        "✨ Двойное нажатие Shift меняет регистр набранного слова - снова и снова; подсказки и выученное следуют за ним.",
        "✨ Хотите поправить уже набранное? Верните слово и дважды нажмите Shift - регистр изменится.",
    ),
    "values-uk": (
        "✨ Подвійне натискання Shift змінює регістр набраного слова - знову і знову; підказки та вивчене слідують за ним.",
        "✨ Хочете щось виправити після? Поверніть слово й двічі натисніть Shift - регістр зміниться.",
    ),
    "values-sr": (
        "✨ Двоструки додир на Shift преокреће величину слова куцане речи - изнова и изнова; предлози и научено прате.",
        "✨ Желите ли нешто да исправите касније? Вратите реч и два пута додирните Shift - величина слова се преокреће.",
    ),
    "values-pl": (
        "✨ Podwójne dotknięcie Shift odwraca wielkość liter wpisanego wyrazu - raz za razem; podpowiedzi i wyuczone słowa podążają.",
        "✨ Chcesz poprawić już wpisane? Przywróć wyraz i dotknij Shift dwa razy - wielkość liter się odwraca.",
    ),
    "values-cs": (
        "✨ Dvojité klepnutí na Shift otočí velikost písmen napsaného slova - znovu a znovu; návrhy i naučené slova se přizpůsobí.",
        "✨ Chcete něco opravit dodatečně? Vraťte slovo zpět a dvakrát klepněte na Shift - velikost písmen se otočí.",
    ),
    "values-sk": (
        "✨ Dvojité klepnutie na Shift otočí veľkosť písmen napísaného slova - znova a znova; návrhy aj naučené slová sa prispôsobia.",
        "✨ Chcete niečo opraviť dodatočne? Vráťte slovo späť a dvakrát klepnite na Shift - veľkosť písmen sa otočí.",
    ),
    "values-hu": (
        "✨ Dupla koppintás a Shiftre megfordítja a beírt szó kis-/nagybetűjét - újra és újra; a javaslatok és a tanultak követik.",
        "✨ Utólagos javítás? Hozd vissza a szót, és koppints kétszer a Shiftre - a kis-/nagybetű megfordul.",
    ),
    "values-ro": (
        "✨ O dublă atingere pe Shift inversează majuscula cuvântului tastat - iar și iar; sugestiile și cuvintele învățate urmează.",
        "✨ Vrei să corectezi ceva ulterior? Recuperează cuvântul și atinge Shift de două ori - majuscula se inversează.",
    ),
    "values-hr": (
        "✨ Dvostruki dodir na Shift preokreće veličinu slova upisane riječi - iznova i iznova; prijedlozi i naučene riječi prate.",
        "✨ Želite li nešto popraviti naknadno? Vratite riječ i dvaput dodirnite Shift - veličina slova se preokreće.",
    ),
    "values-bs": (
        "✨ Dvostruki dodir na Shift preokreće veličinu slova upisane riječi - iznova i iznova; prijedlozi i naučene riječi prate.",
        "✨ Želite li nešto popraviti naknadno? Vratite riječ i dva puta dodirnite Shift - veličina slova se preokreće.",
    ),
    "values-da": (
        "✨ Dobbelttryk på Skift vender store/små bogstaver på det indtastede ord - igen og igen; forslag og indlæring følger med.",
        "✨ Vil du ændre noget bagefter? Hent ordet tilbage og tryk to gange på Skift - store/små bogstaver vender.",
    ),
    "values-nb": (
        "✨ Dobbelttrykk på Skift snur store/små bokstaver på det tastede ordet - igjen og igjen; forslag og innlæring følger med.",
        "✨ Vil du endre noe i ettertid? Hent ordet tilbake og trykk to ganger på Skift - store/små bokstaver snus.",
    ),
    "values-sv": (
        "✨ Dubbeltryck på Skift vänder skiftläget på det skrivna ordet - gång på gång; förslag och inlärt följer med.",
        "✨ Vill du ändra något i efterhand? Hämta ordet tillbaka och tryck två gånger på Skift - skiftläget vänder.",
    ),
    "values-fi": (
        "✨ Shiftin kaksoisnapautus kääntää kirjoitetun sanan kirjainkoon - yhä uudelleen; ehdotukset ja opitut seuraavat mukaan.",
        "✨ Haluatko korjata jotain jälkeenpäin? Palauta sana ja napauta Shiftiä kahdesti - kirjainkoko kääntyy.",
    ),
    "values-et": (
        "✨ Shifti topeltpuudutus pöörab kirjutatud sõna suur-/väiketähelisust - ikka ja jälle; soovitused ja õpitu järgivad.",
        "✨ Tahad midagi järelt parandada? Too sõna tagasi ja puuduta Shifti kaks korda - suur-/väiketähelisus pöördub.",
    ),
    "values-lv": (
        "✨ Dubultpieskāriens Shift apgriež ierakstītā vārda reģistru - atkal un atkal; ieteikumi un iemācītais seko līdzi.",
        "✨ Vai vēlaties kaut ko labot vēlāk? Atgrieziet vārdu un divreiz pieskarieties Shift - reģistrs apgriežas.",
    ),
    "values-lt": (
        "✨ Dukart palietus Shift apverčiamas įrašyto žodžio registras - vėl ir vėl; siūlymai ir išmokta seka paskui.",
        "✨ Norite kažką pataisyti vėliau? Grąžinkite žodį ir du kartus palieskite Shift - registras apverčiamas.",
    ),
    "values-el": (
        "✨ Διπλό άγγιγμα στο Shift αναποδογυρίζει τα κεφαλαία της πληκτρολογημένης λέξης - ξανά και ξανά; οι προτάσεις και τα μαθημένα ακολουθούν.",
        "✨ Θέλετε να διορθώσετε κάτι εκ των υστέρων; Επαναφέρετε τη λέξη και αγγίξτε δύο φορές το Shift - τα κεφαλαία αντιστρέφονται.",
    ),
    "values-tr": (
        "✨ Shift'e çift dokunuş yazılan sözcüğün büyük/küçük harfini çevirir - tekrar tekrar; öneriler ve öğrenilenler izler.",
        "✨ Sonradan bir şeyi düzeltmek mi istiyorsunuz? Sözcüğü geri alın ve Shift'e iki kez dokunun - büyük/küçük harf çevrilir.",
    ),
    "values-az": (
        "✨ Shift-ə iki dəfə toxunmaq yazılan sözün böyüklüyünü dəyişir - dəfələrlə; təkliflər və öyrənilənlər onu izləyir.",
        "✨ Sonradan nəsə düzəltmək istəyirsiniz? Sözü geri qaytarın və Shift-ə iki dəfə toxunun - böyüklük dəyişir.",
    ),
    "values-id": (
        "✨ Ketuk dua kali Shift membalik kapitalisasi kata yang diketik - berulang kali; saran dan yang dipelajari mengikutinya.",
        "✨ Ingin memperbaiki sesuatu setelahnya? Kembalikan kata dan ketuk dua kali Shift - kapitalisasi berbalik.",
    ),
    "values-ms": (
        "✨ Ketik dua kali Shift membalikkan huruf besar/kecil perkataan yang ditaip - berulang kali; cadangan dan yang dipelajari mengikutinya.",
        "✨ Nak pembetulan selepasnya? Kembalikan perkataan dan ketik dua kali Shift - huruf besar/kecil berbalik.",
    ),
    "values-fil": (
        "✨ I-double-tap ang Shift para baligtarin ang laki ng letra ng na-type na salita - paulit-ulit; ang mga suhestiyon at natutunan ay sumusunod.",
        "✨ Gusto mo bang itama pagkatapos? Ibalik ang salita at i-double-tap ang Shift - babaliktarin ang laki ng letra.",
    ),
    "values-sw": (
        "✨ Gusa Shift mara mbili kugeuza ukubwa wa herufi za neno uliloandika - mara kwa mara; mapendekezo na vilivyofunzwa vinafuata.",
        "✨ Unataka kurekebisha baadaye? Rudisha neno na gusa Shift mara mbili - ukubwa wa herufi hugeuka.",
    ),
    "values-uz": (
        "✨ Shift'ni ikki marta bosish yozilgan so‘z registrini almashtiradi - yana va yana; takliflar va o‘rganilganlar ergashadi.",
        "✨ Keyinroq tuzatmoqchimisiz? So‘zni qaytaring va Shift'ni ikki marta bosing - registr almashadi.",
    ),
}

NAMES = ("d647_tip_case_change_chip", "d647_tip_reclaim_case_chip")


def escape(value: str) -> bytes:
    return value.encode("utf-8").replace(b"\\", b"\\\\").replace(b"'", b"\\'")


translated_dirs = sorted(STRINGS.keys())
locale_dirs = sorted(
    p.name for p in RES.iterdir()
    if p.is_dir() and p.name.startswith("values-") and p.name != "values-night"
)

missing = set(locale_dirs) - set(translated_dirs)
extra = set(translated_dirs) - set(locale_dirs)
if missing or extra:
    print(f"locale mismatch: missing={sorted(missing)} extra={sorted(extra)}")
    sys.exit(1)

changes = 0
for locale, values in STRINGS.items():
    path = RES / locale / "strings.xml"
    # Byte-level, deliberately - see scratchpad/d559_strings.py (universal newlines would rewrite
    # the whole file; the repo files are CRLF-dominant with tolerated LF leftovers).
    data = path.read_bytes()
    before_len = len(data)
    before_crlf = data.count(b"\r\n")
    for name, value in zip(NAMES, values):
        marker = f'name="{name}"'.encode("utf-8")
        if marker in data:
            print(f"{locale}: {name} already present, skipping")
            continue
        addition = f'    <string name="{name}">'.encode("utf-8") + escape(value) + b"</string>\r\n"
        closing = b"</resources>"
        assert closing in data, f"{locale}: no closing resources tag"
        idx = data.rindex(closing)
        data = data[:idx] + addition + data[idx:]
        changes += 1
    path.write_bytes(data)
    after_crlf = data.count(b"\r\n")
    print(f"{locale}: +{len(data) - before_len} bytes, CRLF {before_crlf} -> {after_crlf}")

print(f"done, {changes} insertions")
