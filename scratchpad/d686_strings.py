# D-686: the dictation hand-off strings - 4 strings x 32 locale files (EN + 31 translations).
# Byte-level pass: UTF-8 round-trip, per-file EOL preserved (res files are CRLF), insertion before
# the closing </resources>. The D-685/D-628 scratchpad pattern.
import glob
import io
import os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "res")

def esc(s):
    # Android strings.xml: apostrophes must be escaped; keep everything else verbatim.
    return s.replace("'", "\\'")

T = {
    "en": (
        "Dictation (long-press ↵)",
        "Long-press the enter key (microphone glyph in its corner) to hand over to the system's voice input - recognition runs in that app under its own permissions; AdaptKey itself stays completely offline. Off: no glyph, no long-press.",
        "No voice input found. Enable a voice-typing app in the system settings.",
        "Dictation runs in the system's voice app - AdaptKey itself stays offline.",
    ),
    "de": (
        "Diktat (↵ lange drücken)",
        "↵-Taste lange drücken (Mikrofon-Symbol in der Ecke), um an die System-Spracheingabe zu übergeben - die Erkennung läuft in dieser App mit deren eigenen Berechtigungen; AdaptKey selbst bleibt komplett offline. Aus: kein Symbol, kein langes Drücken.",
        "Keine Spracheingabe gefunden. Aktiviere eine Spracheingabe-App in den Systemeinstellungen.",
        "Diktieren läuft in der System-Spracheingabe - AdaptKey selbst bleibt offline.",
    ),
    "az": (
        "Diktant (↵ basılı saxla)",
        "Sistem səs daxiletməsinə keçmək üçün ↵ düyməsini (küncdə mikrofon işarəsi) basılı saxlayın - tanınma o tətbiqdə onun öz icazələri ilə baş verir; AdaptKey-in özü tamamilə oflayn qalır. Bağlı: işarə yoxdur, uzun basma yoxdur.",
        "Səs daxiletməsi tapılmadı. Sistem parametrlərində səs yazma tətbiqini aktivləşdirin.",
        "Diktant sistem səs tətbiqində işləyir - AdaptKey-in özü oflayn qalır.",
    ),
    "bs": (
        "Diktiranje (dugi pritisak ↵)",
        "Dugo pritisnite taster ↵ (mikrofon u uglu) da predajete glasovnom unosu sistema - prepoznavanje radi u toj aplikaciji sa sopstvenim dozvolama; sam AdaptKey ostaje potpuno oflajn. Isključeno: bez simbola, bez dugog pritiska.",
        "Glasovni unos nije pronađen. Omogućite aplikaciju za glasovno kucanje u sistemskim postavkama.",
        "Diktiranje radi u glasovnoj aplikaciji sistema - sam AdaptKey ostaje oflajn.",
    ),
    "cs": (
        "Diktování (dlouhé stisknutí ↵)",
        "Podržením klávesy ↵ (ikona mikrofonu v rohu) předáte řízení systémovému hlasovému vstupu - rozpoznávání běží v této aplikaci s jejími vlastními oprávněními; samotná AdaptKey zůstává zcela offline. Vypnuto: bez ikony, bez dlouhého stisknutí.",
        "Hlasový vstup nenalezen. Povolte aplikaci pro hlasové psaní v nastavení systému.",
        "Diktování běží v systémové hlasové aplikaci - samotná AdaptKey zůstává offline.",
    ),
    "da": (
        "Diktering (langt tryk på ↵)",
        "Tryk længe på enter-tasten (mikrofonsymbolet i hjørnet) for at give videre til systemets taleinddata - genkendelsen kører i den app med dens egne tilladelser; AdaptKey selv forbliver helt offline. Fra: intet symbol, intet langt tryk.",
        "Ingen taleinddata fundet. Aktivér en taleinddata-app i systemindstillingerne.",
        "Diktering kører i systemets taleapp - AdaptKey selv forbliver offline.",
    ),
    "el": (
        "Υπαγόρευση (παρατεταμένο πάτημα ↵)",
        "Πατήστε παρατεταμένα το πλήκτρο ↵ (εικονίδιο μικροφόνου στη γωνία) για μετάβαση στη φωνητική εισαγωγή του συστήματος - η αναγνώριση εκτελείται σε αυτή την εφαρμογή με τις δικές της άδειες· η ίδια η AdaptKey παραμένει πλήρως εκτός σύνδεσης. Ανενεργό: χωρίς εικονίδιο, χωρίς παρατεταμένο πάτημα.",
        "Δεν βρέθηκε φωνητική εισαγωγή. Ενεργοποιήστε μια εφαρμογή φωνητικής εισαγωγής στις ρυθμίσεις συστήματος.",
        "Η υπαγόρευση εκτελείται στη φωνητική εφαρμογή του συστήματος - η ίδια η AdaptKey παραμένει εκτός σύνδεσης.",
    ),
    "es": (
        "Dictado (pulsación larga en ↵)",
        "Mantén pulsada la tecla intro (el icono de micrófono en su esquina) para pasar a la entrada de voz del sistema: el reconocimiento se ejecuta en esa aplicación con sus propios permisos; AdaptKey permanece completamente sin conexión. Desactivado: sin icono, sin pulsación larga.",
        "No se encontró entrada de voz. Activa una aplicación de voz en los ajustes del sistema.",
        "El dictado se ejecuta en la app de voz del sistema - AdaptKey permanece sin conexión.",
    ),
    "et": (
        "Dikteerimine (↵ pikk vajutus)",
        "Vajutage sisestusklahvi (nurga mikrotefonimärk) pikalt, et anda üle süsteemi häälesisestusele - tuvastus toimub selles rakenduses selle enda õigustega; AdaptKey ise jääb täielikult võrguühenduseta. Välja: märki pole, pikka vajutust pole.",
        "Häälesisestust ei leitud. Luba süsteemi seadetes häälega kirjutamise rakendus.",
        "Dikteerimine töötab süsteemi häälerakenduses - AdaptKey ise jääb võrguühenduseta.",
    ),
    "fi": (
        "Sanelu (↵ pitkä painallus)",
        "Paina enter-näppäintä pitkään (kulman mikrofonikuvake) siirtyäksesi järjestelmän puheentunnistukseen - tunnistus toimii kyseisessä sovelluksessa sen omilla käyttöoikeuksilla; AdaptKey itse pysyy täysin offline-tilassa. Pois: ei kuvaketta, ei pitkää painallusta.",
        "Puheentunnistusta ei löytynyt. Ota käyttöön puheella kirjoittamisen sovellus järjestelmän asetuksissa.",
        "Sanelu toimii järjestelmän puheapplikaatiossa - AdaptKey itse pysyy offline-tilassa.",
    ),
    "fil": (
        "Pagdidikte (mahabang pindot sa ↵)",
        "Pindutin nang matagal ang enter key (microphone icon sa sulok) upang ipasa sa voice input ng sistema - ang pagkilala ay tumatakbo sa app na iyon sa sarili nitong pahintulot; ang AdaptKey mismo ay nananatiling ganap na offline. Off: walang icon, walang mahabang pindot.",
        "Walang nahanap na voice input. I-activate ang voice-typing app sa system settings.",
        "Ang pagdidikte ay tumatakbo sa voice app ng sistema - nananatiling offline ang AdaptKey.",
    ),
    "fr": (
        "Dictée (appui long sur ↵)",
        "Maintenez appuyée la touche entrée (l'icône micro dans son coin) pour passer à la saisie vocale du système - la reconnaissance s'exécute dans cette application avec ses propres autorisations ; AdaptKey lui-même reste totalement hors ligne. Désactivé : ni icône ni appui long.",
        "Aucune saisie vocale trouvée. Activez une application de saisie vocale dans les paramètres du système.",
        "La dictée s'exécute dans l'application vocale du système - AdaptKey lui-même reste hors ligne.",
    ),
    "hr": (
        "Diktiranje (dugi pritisak ↵)",
        "Dugo pritisnite tipku ↵ (mikrofon u kutu) za predaju glasovnom unosu sustava - prepoznavanje radi u toj aplikaciji s vlastitim dozvolama; sam AdaptKey ostaje potpuno offline. Isključeno: bez simbola, bez dugog pritiska.",
        "Glasovni unos nije pronađen. Omogućite aplikaciju za glasovno tipkanje u sistemskim postavkama.",
        "Diktiranje radi u glasovnoj aplikaciji sustava - sam AdaptKey ostaje offline.",
    ),
    "hu": (
        "Diktálás (↵ hosszú nyomás)",
        "Tartsd lenyomva az enter billentyűt (a mikrofon ikon a sarkában) az átadáshoz a rendszer hangbevitelének - a felismerés abban az alkalmazásban fut, annak saját engedélyeivel; maga az AdaptKey teljesen offline marad. Ki: nincs ikon, nincs hosszú nyomás.",
        "Nem található hangbevitel. Engedélyezz hangalapú beviteli alkalmazást a rendszerbeállításokban.",
        "A diktálás a rendszer hangalkalmazásában fut - maga az AdaptKey offline marad.",
    ),
    "id": (
        "Dikte (tekan lama ↵)",
        "Tekan lama tombol enter (ikon mikrofon di sudutnya) untuk beralih ke masukan suara sistem - pengenalan berjalan di aplikasi tersebut dengan izinnya sendiri; AdaptKey sendiri tetap sepenuhnya offline. Nonaktif: tanpa ikon, tanpa tekanan lama.",
        "Masukan suara tidak ditemukan. Aktifkan aplikasi pengetikan suara di pengaturan sistem.",
        "Dikte berjalan di aplikasi suara sistem - AdaptKey sendiri tetap offline.",
    ),
    "it": (
        "Dettatura (pressione lunga su ↵)",
        "Tieni premuto il tasto invio (l'icona del microfono nell'angolo) per passare all'input vocale di sistema - il riconoscimento viene eseguito in quell'app con le sue proprie autorizzazioni; AdaptKey stessa rimane completamente offline. Disattivato: nessuna icona, nessuna pressione lunga.",
        "Nessun input vocale trovato. Attiva un'app di dettatura nelle impostazioni di sistema.",
        "La dettatura viene eseguita nell'app vocale di sistema - AdaptKey stessa rimane offline.",
    ),
    "lt": (
        "Diktavimas (ilgas paspaudimas ↵)",
        "Palaikykite enter klavišą (mikrofono ženklą kampe), kad perduotumėte sistemos balso įvedimui - atpažinimas vyksta toje programoje su jos pačios leidimais; pats AdaptKey lieka visiškai neprisijungęs. Išjungta: be ženklo, be ilgo paspaudimo.",
        "Balso įvedimas nerastas. Įgalinkite balso rašymo programą sistemos nustatymuose.",
        "Diktavimas vyksta sistemos balso programoje - pats AdaptKey lieka neprisijungęs.",
    ),
    "lv": (
        "Diktēšana (garš spiediens ↵)",
        "Garši nospiediet enter taustiņu (mikrofona zīme stūrī), lai nodotu sistēmas balss ievadei - atpazīšana notiek tajā lietotnē ar tās pašas atļaujām; pats AdaptKey paliek pilnībā bezsaistē. Izslēgts: bez zīmes, bez garā spiediena.",
        "Balss ievade nav atrasta. Sistēmas iestatījumos iespējojiet balss rakstīšanas lietotni.",
        "Diktēšana notiek sistēmas balss lietotnē - pats AdaptKey paliek bezsaistē.",
    ),
    "ms": (
        "Dikte (tekan lama ↵)",
        "Tekan lama kekunci enter (ikon mikrofon di penjuru) untuk serah kepada input suara sistem - pengecaman berjalan dalam aplikasi itu dengan kebenarannya sendiri; AdaptKey sendiri kekal sepenuhnya luar talian. Mati: tiada ikon, tiada tekanan lama.",
        "Input suara tidak ditemui. Dayakan aplikasi taipan suara dalam tetapan sistem.",
        "Dikte berjalan dalam aplikasi suara sistem - AdaptKey sendiri kekal luar talian.",
    ),
    "nb": (
        "Diktering (langt trykk på ↵)",
        "Hold enter-tasten (mikrofonsymbolet i hjørnet) inne for å overgi til systemets taleinndata - gjenkjenningen kjører i den appen med dens egne tillatelser; selve AdaptKey forblir helt frakoblet. Av: ingen symbol, ingen langt trykk.",
        "Ingen taleinndata funnet. Aktiver en taleinndata-app i systeminnstillingene.",
        "Diktering kjører i systemets taleapp - selve AdaptKey forblir frakoblet.",
    ),
    "nl": (
        "Dicteren (lange druk op ↵)",
        "Houd de enter-toets (het microfoonpictogram in de hoek) lang ingedrukt om over te dragen aan de spraakinvoer van het systeem - de herkenning draait in die app onder diens eigen machtigingen; AdaptKey zelf blijft volledig offline. Uit: geen pictogram, geen lange druk.",
        "Geen spraakinvoer gevonden. Schakel een spraakinvoer-app in de systeeminstellingen in.",
        "Dicteren draait in de spraak-app van het systeem - AdaptKey zelf blijft offline.",
    ),
    "pl": (
        "Dyktowanie (przytrzymanie ↵)",
        "Przytrzymaj klawisz enter (ikona mikrofonu w rogu), aby przekazać sterowanie wejściem głosowym systemu - rozpoznawanie działa w tej aplikacji na jej własnych uprawnieniach; sam AdaptKey pozostaje całkowicie offline. Wyłączone: brak ikony, brak przytrzymania.",
        "Nie znaleziono wejścia głosowego. Włącz aplikację wpisywania głosem w ustawieniach systemu.",
        "Dyktowanie działa w aplikacji głosowej systemu - sam AdaptKey pozostaje offline.",
    ),
    "pt": (
        "Ditado (toque longo em ↵)",
        "Mantenha premida a tecla enter (o ícone de microfone no canto) para passar à entrada de voz do sistema - o reconhecimento corre nessa app com as suas próprias permissões; o próprio AdaptKey permanece totalmente offline. Desligado: sem ícone, sem toque longo.",
        "Nenhuma entrada de voz encontrada. Ative uma app de voz nas definições do sistema.",
        "O ditado corre na app de voz do sistema - o próprio AdaptKey permanece offline.",
    ),
    "ro": (
        "Dictare (apăsare lungă pe ↵)",
        "Țineți apăsată tasta enter (pictograma microfon din colț) pentru a preda intrării vocale a sistemului - recunoașterea rulează în acea aplicație cu propriile permisiuni; AdaptKey însuși rămâne complet offline. Dezactivat: fără pictogramă, fără apăsare lungă.",
        "Nu s-a găsit nicio intrare vocală. Activați o aplicație de dictare vocală în setările sistemului.",
        "Dictarea rulează în aplicația vocală a sistemului - AdaptKey însuși rămâne offline.",
    ),
    "ru": (
        "Диктовка (долгое нажатие ↵)",
        "Удерживайте клавишу ввода (значок микрофона в углу), чтобы передать системному голосовому вводу - распознавание выполняется в том приложении, с его собственными разрешениями; сам AdaptKey остаётся полностью офлайн. Выкл.: без значка, без долгого нажатия.",
        "Голосовой ввод не найден. Включите приложение голосового набора в настройках системы.",
        "Диктовка выполняется в голосовом приложении системы - сам AdaptKey остаётся офлайн.",
    ),
    "sk": (
        "Diktovanie (dlhé stlačenie ↵)",
        "Podržaním klávesy enter (ikona mikrofónu v rohu) odovzdáte systémovému hlasovému vstupu - rozpoznávanie beží v tejto aplikácii s jej vlastnými oprávneniami; samotná AdaptKey zostáva úplne offline. Vypnuté: bez ikony, bez dlhého stlačenia.",
        "Hlasový vstup sa nenašiel. Povoľte aplikáciu na hlasové písanie v nastaveniach systému.",
        "Diktovanie beží v hlasovej aplikácii systému - samotná AdaptKey zostáva offline.",
    ),
    "sr": (
        "Диктирање (дуги притисак ↵)",
        "Дуго притисните тастер ↵ (микрофон у углу) да предате системском гласовном уносу - препознавање ради у тој апликацији са сопственим дозволама; сам AdaptKey остаје потпуно офлајн. Искључено: без симбола, без дугог притиска.",
        "Гласовни унос није пронађен. Омогућите апликацију за гласно куцање у системским подешавањима.",
        "Диктирање ради у гласовној апликацији система - сам AdaptKey остаје офлајн.",
    ),
    "sv": (
        "Diktering (långtryck på ↵)",
        "Håll enter-tangenten (mikrofonikonen i hörnet) intryckt för att överlämna till systemets röstinmatning - igenkänningen körs i den appen med dess egna behörigheter; AdaptKey själv förblir helt offline. Av: ingen ikon, inget långtryck.",
        "Ingen röstinmatning hittades. Aktivera en röstinmatningsapp i systeminställningarna.",
        "Diktering körs i systemets röstapp - AdaptKey själv förblir offline.",
    ),
    "sw": (
        "Kuandika kwa sauti (bonyeza ↵ kwa muda mrefu)",
        "Bonyeza kitufe cha enter kwa muda mrefu (alama ya maikrofoni kwenye kona) ili ukabidhi kwa kuingiza sauti cha mfumo - utambuzi unafanya kazi katika programu hiyo kwa ruhusa zake; AdaptKey yenyewe inabaki nje ya mtandao kabisa. Imezimwa: hakuna alama, hakuna kubonyeza kwa muda mrefu.",
        "Kuingiza sauti hakupatikana. Wezesha programu ya kuandika kwa sauti katika mipangilio ya mfumo.",
        "Kuandika kwa sauti kunafanya kazi katika programu ya sauti ya mfumo - AdaptKey yenyewe inabaki nje ya mtandao.",
    ),
    "tr": (
        "Dikte (↵ uzun basma)",
        "Sistem ses girişine devretmek için enter tuşuna (köşedeki mikrofon simgesi) uzun basın - tanıma, o uygulamada kendi izinleriyle çalışır; AdaptKey'nin kendisi tamamen çevrimdışı kalır. Kapalı: simge yok, uzun basma yok.",
        "Ses girişi bulunamadı. Sistem ayarlarında sesle yazma uygulamasını etkinleştirin.",
        "Dikte, sistemin ses uygulamasında çalışır - AdaptKey'nin kendisi çevrimdışı kalır.",
    ),
    "uk": (
        "Диктування (довге натискання ↵)",
        "Утримуйте клавішу введення (значок мікрофона в куті), щоб передати системному голосовому введенню - розпізнавання виконується в тому застосунку, з його власними дозволами; сам AdaptKey залишається повністю офлайн. Вимк.: без значка, без довгого натискання.",
        "Голосове введення не знайдено. Увімкніть застосунок голосового набору в налаштуваннях системи.",
        "Диктування виконується у голосовому застосунку системи - сам AdaptKey залишається офлайн.",
    ),
    "uz": (
        "Diktovka (↵ uzoq bosish)",
        "Tizim ovozli kiritishiga o'tkazish uchun enter tugmasini (burchakdagi mikrofon belgisini) uzoq bosib turing - aniqlash o'sha ilovada uning ovin huquqlari bilan ishlaydi; AdaptKey'ning o'zi butunlay oflayn qoladi. O'chirilgan: belgi yo'q, uzoq bosish yo'q.",
        "Ovozli kiritish topilmadi. Tizim sozlamalarida ovoz bilan yozish ilovasini yoqing.",
        "Diktovka tizimning ovoz ilovasida ishlaydi - AdaptKey'ning o'zi oflayn qoladi.",
    ),
}

NAMES = ("d686_dictation_title", "d686_dictation_summary", "d686_no_voice_ime_toast", "d686_tip_dictation_chip")

def block(code, with_comment):
    title, summary, toast, tip = T[code]
    lines = []
    if with_comment:
        lines.append("    <!-- D-686: the dictation hand-off - the enter-key long-press hands the field to the voice input of the system; AdaptKey itself stays completely offline. -->")
    for name, value in zip(NAMES, (title, summary, toast, tip)):
        lines.append('    <string name="%s">%s</string>' % (name, esc(value)))
    return lines

files = sorted(glob.glob(os.path.join(ROOT, "values*/strings.xml")))
assert len(files) == 32, "expected 32 strings.xml files, found %d" % len(files)

changed = []
for path in files:
    with io.open(path, "rb") as fh:
        raw = fh.read()
    text = raw.decode("utf-8")
    code = os.path.basename(os.path.dirname(path))
    code = "en" if code == "values" else code[len("values-"):]
    if code not in T:
        raise SystemExit("no translation for %s (%s)" % (code, path))
    if 'name="d686_dictation_title"' in text:
        print("skip (already present): %s" % path)
        continue
    eol = "\r\n" if "\r\n" in text else "\n"
    insert = eol.join(block(code, with_comment=(code == "en")))
    idx = text.rindex("</resources>")
    # The closing tag sits on its own line; insert directly before it, keeping the file's indentation.
    line_start = text.rindex(eol, 0, idx) + len(eol)
    new_text = text[:line_start] + insert + eol + text[line_start:]
    with io.open(path, "wb") as fh:
        fh.write(new_text.encode("utf-8"))
    changed.append(path)

# Verify: every file now carries all four names exactly once.
for path in files:
    with io.open(path, "rb") as fh:
        text = fh.read().decode("utf-8")
    for name in NAMES:
        count = text.count('name="%s"' % name)
        assert count == 1, "%s: %s found %d times" % (path, name, count)

print("updated %d files:" % len(changed))
for path in changed:
    print("  " + os.path.relpath(path, ROOT))
print("verification: all 4 names present exactly once in all 32 files")
