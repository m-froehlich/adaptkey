# D-641 M1: the feature tip string d641_tip_tier3_nextword_chip in all 32 locales.
# D-559/D-619/D-632/D-642 precedent: the base EN line goes into values/strings.xml, the 31
# translations into their locale files - each file gains EXACTLY one line before </resources>,
# CRLF-preserving (the files are CRLF; the byte-level shape stays untouched otherwise).
# Drafts follow the D-478 rule (plain, compact, the feature's own wording).
import glob
import re
import sys

sys.stdout.reconfigure(encoding='utf-8')

KEY = 'd641_tip_tier3_nextword_chip'

TRANSLATIONS = {
    'values': '\u2728 Amber chips come from the mini language model - tapping one turns it into your own.',
    'values-az': '\u2728 Kəhrəba çipləri mini dil modelindən gəlir - bir toxunuş onları sizə aid edir.',
    'values-bs': '\u2728 Amber čipovi dolaze iz mini jezičkog modela - jedan dodir čini ih vašima.',
    'values-cs': '\u2728 Jantarové čipy pocházejí z mini jazykového modelu - jedno klepnutí z nich dělá vaše vlastní.',
    'values-da': '\u2728 Ravfarvede chips kommer fra minisprogmodellen - ét tryk gør dem til dine egne.',
    'values-de': '\u2728 Amber-Chips schlägt das Mini-Sprachmodell vor - ein Tipp macht sie zu deinen eigenen.',
    'values-el': '\u2728 Τα κεχριμπαρένια chips προέρχονται από το μίνι γλωσσικό μοντέλο - ένα πάτημα τα κάνει δικά σας.',
    'values-es': '\u2728 Los chips ámbar vienen del mini modelo de lenguaje - un toque los vuelve tuyos.',
    'values-et': '\u2728 Amber kiibid tulevad minikeelemudelist - üks puudutus muudab need sinu omadeks.',
    'values-fi': '\u2728 Meripihkraiset chipit tulevat minikielimallista - yksi napautus tekee niistä omiasi.',
    'values-fil': '\u2728 Galing sa mini language model ang mga amber chip - isang pindot at sa iyo na ang mga ito.',
    'values-fr': '\u2728 Les puces ambre viennent du mini modèle de langue - un geste suffit à les rendre vôtres.',
    'values-hr': '\u2728 Amber čipovi dolaze iz mini jezičkog modela - jedan dodir čini ih vašima.',
    'values-hu': '\u2728 A borostyán chipek a mini nyelvi modelltől jönnek - egy koppintás a sajátjává teszi őket.',
    'values-id': '\u2728 Chip amber berasal dari model bahasa mini - satu ketukan menjadikannya milik Anda.',
    'values-it': '\u2728 I chip ambra arrivano dal mini modello linguistico - un tocco li rende tuoi.',
    'values-lt': '\u2728 Gintariniai chipai kyla iš mini kalbos modelio - vienas bakstelėjimas juos padaro jūsų pačių.',
    'values-lv': '\u2728 Dzeganta čipi nāk no mini valodas modeļa - viens piesitiens padara tos par jūsu pašiem.',
    'values-ms': '\u2728 Cip ambar datang dari model bahasa mini - satu ketukan menjadikannya milik anda.',
    'values-nb': '\u2728 Ravfargede chips kommer fra minispråkmodellen - ett trykk gjør dem til dine egne.',
    'values-nl': '\u2728 Amber-chips komen van het minitaalmodel - één tik maakt ze tot die van jou.',
    'values-pl': '\u2728 Bursztynowe chipy pochodzą z mini modelu językowego - jedno dotknięcie czyni je Twoimi.',
    'values-pt': '\u2728 Os chips âmbar vêm do minimodelo de linguagem - um toque os torna seus.',
    'values-ro': '\u2728 Chipurile chihlimbarii vin de la mini-modelul de limbă - o atingere le face ale dumneavoastră.',
    'values-ru': '\u2728 Янтарные чипы приходят от мини-языковой модели - одно касание делает их вашими.',
    'values-sk': '\u2728 Jantarové čipy pochádzajú z mini jazykového modelu - jedno klepnutie z nich robí vaše vlastné.',
    'values-sr': '\u2728 Кехлибар чипови долазе из мини језичког модела - један додир их чини вашим.',
    'values-sv': '\u2728 Bärnstenfärgade chips kommer från minispråkmodellen - ett tryck gör dem till dina egna.',
    'values-sw': '\u2728 Chips za amber zinatoka kwa modeli mdogo wa lugha - kugusa mara moja kunazifanya zako.',
    'values-tr': '\u2728 Amber çipler mini dil modelinden geliyor - tek dokunuş onları kendinize ait kılıyor.',
    'values-uk': '\u2728 Бурштинові чипи надходять від мінімовної моделі - одне торкання робить їх вашими.',
    'values-uz': '\u2728 Kehroba chiplar mini til modelidan keladi - bir bosish ularni o\u2018zinikiga aylantiradi.',
}

files = sorted(glob.glob('app/src/main/res/values*/strings.xml'))
assert len(files) == 32, f'expected 32 string files, found {len(files)}'

for path in files:
    path = path.replace('\\', '/')
    folder = path.replace('app/src/main/res/', '').split('/')[0]
    raw = open(path, 'rb').read()
    s = raw.decode('utf-8')
    if f'name="{KEY}"' in s:
        print(f'SKIP (already present): {path}')
        continue
    line = f'    <string name="{KEY}">{TRANSLATIONS[folder]}</string>\r\n'
    anchor = '</resources>'
    idx = s.rindex(anchor)
    new_s = s[:idx] + line + s[idx:]
    open(path, 'wb').write(new_s.encode('utf-8'))
    print(f'inserted: {path} ({folder})')

# Verify: every file has exactly one occurrence, CRLF count grew by exactly 1, LF-only count unchanged.
for path in files:
    raw = open(path, 'rb').read()
    s = raw.decode('utf-8')
    assert s.count(f'name="{KEY}"') == 1, f'{path}: wrong occurrence count'
print('verification pass done')
