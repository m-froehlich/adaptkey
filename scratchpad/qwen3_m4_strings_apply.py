# -*- coding: utf-8 -*-
"""D-652 M4: the model-screen strings round for the Qwen3 GGUF transfer.

Per locale (32 files, values/ = EN reference):
  1. c06_model_intro        -> rewritten: ~378 MB, the Qwen3 GGUF named, the ~0.5 GB RAM sentence.
  2. onboarding_model_body  -> rewritten: ~378 MB, the Qwen3 GGUF named.
  3. c06_model_details      -> ONLY the family paragraph (index 3 of 6) reworded honestly:
                               the list-based heuristic does the base-form/POS/inflection job,
                               the mini-LLM claim is gone (the plan's V1 text-honesty duty,
                               predictFamily = EMPTY).
  4. c06_model_download_large -> the whole line deleted (the single download button, call 1).
  5. three NEW strings inserted before </resources>:
       c06_model_import_wrong_file, c06_model_imported_freed, c06_model_legacy_hint.

Byte-precise: files are read/written as UTF-8 bytes, CRLF layout untouched (replacements are
within single lines; insertions use the file's own dominant CRLF). Idempotent: re-running
detects already-applied state and changes nothing.

Texts below carry PLAIN apostrophes; xml_escape() turns them into the XML escape (\\').
"""
import re
import pathlib

ROOT = pathlib.Path(r"D:\workspace-ai\adapt-key\app\src\main\res")

# locale dir -> dict(intro, body, family, wrong, freed, legacy)
T = {}

T["values"] = dict(
    intro="The tier-3 mini-LLM (C-06) is optional. The model (~378 MB, Qwen3 GGUF) is not bundled in the app. Download it once and then import it - afterwards the app keeps working fully offline. The model occupies roughly 0.5 GB of memory while the keyboard runs.",
    body="Optionally, a small AI (mini-LLM) can improve the suggestions when the normal model is unsure - entirely on the device. The model (~378 MB, Qwen3 GGUF) is not included: you download it once via the browser and import it. Afterwards everything stays offline. You can skip this now and add it any time later.",
    family="When a new word is learned, a list-based heuristic works out its base form, its part of speech and its most important inflected forms - it only knows a handful of fixed endings and recognises neither irregular forms nor the part of speech itself.",
    wrong="That file is not a Qwen3 GGUF model. Please pick the model file you downloaded (it starts with the GGUF format signature).",
    freed="Model imported. The old model file was removed automatically (%1$s freed).",
    legacy="A legacy model file is installed, but the new runtime needs the Qwen3 GGUF. Download it (~378 MB) and import it - the old file is removed automatically and its storage freed.",
)

T["values-de"] = dict(
    intro="Das Tier-3-Mini-LLM (C-06) ist optional. Das Modell (~378 MB, Qwen3-GGUF) ist nicht in der App enthalten. Lade es einmalig herunter und importiere es anschließend - danach arbeitet die App weiterhin vollständig offline. Das Modell belegt während des Tippens rund 0,5 GB Arbeitsspeicher.",
    body="Optional kann eine kleine KI (Mini-LLM) die Vorschläge verbessern, wenn das normale Modell unsicher ist - ausschließlich auf dem Gerät. Das Modell (~378 MB, Qwen3-GGUF) ist nicht enthalten: du lädst es einmalig über den Browser herunter und importierst es. Danach bleibt alles offline. Du kannst das jetzt überspringen und jederzeit später nachholen.",
    family="Wird ein neues Wort gelernt, ermittelt eine listenbasierte Heuristik dessen Grundform, Wortart und die wichtigsten Beugungsformen - sie kennt nur wenige feste Endungen und erkennt weder unregelmäßige Formen noch die Wortart selbst.",
    wrong="Diese Datei ist kein Qwen3-GGUF-Modell. Bitte wähle die heruntergeladene Modelldatei aus (sie beginnt mit der GGUF-Formatsignatur).",
    freed="Modell importiert. Die alte Modelldatei wurde automatisch entfernt (%1$s freigegeben).",
    legacy="Eine alte Modelldatei ist installiert, doch die neue Laufzeit benötigt das Qwen3-GGUF. Lade es (~378 MB) herunter und importiere es - die alte Datei wird automatisch entfernt und der Speicher freigegeben.",
)

T["values-el"] = dict(
    intro="Το Tier-3 mini-LLM (C-06) είναι προαιρετικό. Το μοντέλο (~378 MB, Qwen3 GGUF) δεν περιλαμβάνεται στην εφαρμογή. Κατέβασέ το μία φορά και εισήγαγε το στη συνέχεια - μετά η εφαρμογή συνεχίζει να λειτουργεί πλήρως εκτός σύνδεσης. Το μοντέλο καταλαμβάνει περίπου 0,5 GB μνήμης όσο το πληκτρολόγιο εκτελείται.",
    body="Προαιρετικά, μια μικρή AI (mini-LLM) μπορεί να βελτιώσει τις προτάσεις όταν το κανονικό μοντέλο είναι αβέβαιο - εξ ολοκλήρου στη συσκευή. Το μοντέλο (~378 MB, Qwen3 GGUF) δεν περιλαμβάνεται: το κατεβάζεις μία φορά μέσω του browser και το εισάγεις. Μετά όλα παραμένουν offline. Μπορείς να το παραλείψεις τώρα και να το συμπληρώσεις όποτε θέλεις.",
    family="Όταν μαθαίνεται μια νέα λέξη, μια ευρετική μέθοδος βάσει λίστας προσδιορίζει τη βασική της μορφή, το μέρος του λόγου και τις σημαντικότερες κλίσεις της - γνωρίζει μόνο λίγες σταθερές καταλήξεις και δεν αναγνωρίζει ούτε ακανόνιστες μορφές ούτε το ίδιο το μέρος του λόγου.",
    wrong="Το αρχείο αυτό δεν είναι μοντέλο Qwen3 GGUF. Επίλεξε το αρχείο του μοντέλου που κατέβασες (ξεκινά με την υπογραφή της μορφής GGUF).",
    freed="Το μοντέλο εισήχθη. Το παλιό αρχείο του μοντέλου αφαιρέθηκε αυτόματα (%1$s ελευθερώθηκαν).",
    legacy="Ένα παλιό αρχείο μοντέλου είναι εγκατεστημένο, αλλά η νέα εκτελούμενη μηχανή απαιτεί το Qwen3 GGUF. Κατέβασέ το (~378 MB) και εισήγαγε το - το παλιό αρχείο αφαιρείται αυτόματα και ο χώρος του ελευθερώνεται.",
)

T["values-az"] = dict(
    intro="Tier-3 mini-LLM (C-06) istəyə bağlıdır. Model (~378 MB, Qwen3 GGUF) tətbiqə daxil deyil. Bir dəfə yükləyin və sonra idxal edin - bundan sonra tətbiq tam oflayn işləyir. Model klaviatura işləyən zaman təxminən 0.5 GB yaddaş tutur.",
    body="İstəyə bağlı olaraq, kiçik bir AI (mini-LLM) normal model əmin olmadıqda təklifləri yaxşılaşdıra bilər - tamamilə cihazda. Model (~378 MB, Qwen3 GGUF) daxil deyil: bir dəfə brauzerlə yükləyib idxal edirsiniz. Bundan sonra hər şey oflayn qalır. Bunu indi ötürə və istənilən vaxt sonradan əlavə edə bilərsiniz.",
    family="Yeni söz öyrədiləndə siyahıya əsaslanan evristika onun əsas formasını, nitq hissəsini və ən vacib buzulma formalarını müəyyən edir - o, yalnız bir neçə sabit sonluğu tanıyır və nə nizamsız formaları, nə də nitq hissəsini tanıyır.",
    wrong="Bu fayl Qwen3 GGUF modeli deyil. Zəhmət olmasa, yüklədiyiniz model faylını seçin (o, GGUF format imzası ilə başlayır).",
    freed="Model idxal edildi. Köhnə model faylı avtomatik silindi (%1$s yer açıldı).",
    legacy="Köhnə model faylı quraşdırılıb, lakin yeni icra mühərriki Qwen3 GGUF tələb edir. Onu (~378 MB) yükləyib idxal edin - köhnə fayl avtomatik silinir və yeri boşalır.",
)

T["values-bs"] = dict(
    intro="Tier-3 mini-LLM (C-06) je opcionalan. Model (~378 MB, Qwen3 GGUF) nije uključen u aplikaciju. Preuzmite ga jednom i zatim ga uvezite - nakon toga aplikacija nastavlja raditi potpuno offline. Model zauzima oko 0.5 GB memorije dok tastatura radi.",
    body="Opciono, mala AI (mini-LLM) može poboljšati prijedloge kada normalni model nije siguran - potpuno na uređaju. Model (~378 MB, Qwen3 GGUF) nije uključen: preuzimate ga jednom preko preglednika i uvezete ga. Nakon toga sve ostaje offline. Ovo možete preskočiti sada i dodati kasnije u bilo koje vrijeme.",
    family="Kada se nauči nova riječ, heuristika zasnovana na listi određuje njenu osnovnu formu, vrstu riječi i najvažnije padežne oblike - zna samo par fiksnih nastavaka i ne prepoznaje ni nepravilne oblike ni samu vrstu riječi.",
    wrong="Ta datoteka nije Qwen3 GGUF model. Izaberite preuzetu datoteku modela (počinje potpisom formata GGUF).",
    freed="Model uvezen. Stara datoteka modela je automatski uklonjena (%1$s oslobođeno).",
    legacy="Stara datoteka modela je instalirana, ali nova izvršna podloga traži Qwen3 GGUF. Preuzmite ga (~378 MB) i uvezite - stara datoteka se automatski uklanja i njen prostor se oslobađa.",
)

T["values-cs"] = dict(
    intro="Tier-3 mini-LLM (C-06) je volitelné. Model (~378 MB, Qwen3 GGUF) není v aplikaci obsažen. Jednou si jej stáhněte a poté importujte - poté aplikace dál funguje plně offline. Model zabírá, když klávesnice běží, zhruba 0,5 GB paměti.",
    body="Volitelně může malá AI (mini-LLM) zlepšit návrhy, když je běžný model nejistý - zcela v zařízení. Model (~378 MB, Qwen3 GGUF) není obsažen: jednou si jej stáhnete přes prohlížeč a importujete. Poté vše zůstává offline. Tento krok můžete nyní přeskočit a kdykoli později dohnat.",
    family="Když se naučí nové slovo, heuristika založená na seznamech odvodí jeho základní tvar, slovní druh a jeho nejdůležitější ohnuté tvary - zná jen několik pevných koncovek a nerozezná ani nepravidelné tvary, ani sám slovní druh.",
    wrong="Tento soubor není model Qwen3 GGUF. Vyberte prosím stažený soubor modelu (začíná podpisem formátu GGUF).",
    freed="Model importován. Starý soubor modelu byl automaticky odstraněn (uvolněno %1$s).",
    legacy="Starý soubor modelu je nainstalován, ale nová běhová vrstva vyžaduje Qwen3 GGUF. Stáhněte si jej (~378 MB) a importujte - starý soubor se odstraní automaticky a jeho úložiště se uvolní.",
)

T["values-da"] = dict(
    intro="Tier-3 mini-LLM (C-06) er valgfri. Modellen (~378 MB, Qwen3 GGUF) følger ikke med i appen. Hent den én gang og importér den derefter - bagefter fungerer appen stadig fuldt offline. Modellen bruger omkring 0,5 GB hukommelse, mens tastaturet kører.",
    body="Valgfrit kan en lille AI (mini-LLM) forbedre forslagene, når den almindelige model er usikker - helt på enheden. Modellen (~378 MB, Qwen3 GGUF) følger ikke med: du henter den én gang via browseren og importerer den. Bagefter forbliver alt offline. Du kan springe dette over nu og indhente det når som helst senere.",
    family="Når et nyt ord læres, udleder en listegebaseret heuristik dets grundform, ordklasse og dets vigtigste bøjningsformer - den kender kun et håndfuld faste endelser og genkender hverken uregelmæssige former eller selve ordklassen.",
    wrong="Den fil er ikke en Qwen3 GGUF-model. Vælg venligst den hentede modelfil (den starter med GGUF-formatsignaturen).",
    freed="Model importeret. Den gamle modelfil blev fjernet automatisk (%1$s frigjort).",
    legacy="En ældre modelfil er installeret, men den nye kørselsmotor kræver Qwen3 GGUF. Hent den (~378 MB) og importér den - den gamle fil fjernes automatisk, og dens lager frigøres.",
)

T["values-es"] = dict(
    intro="El mini-LLM de nivel 3 (C-06) es opcional. El modelo (~378 MB, Qwen3 GGUF) no viene incluido en la app. Descárgalo una vez e impórtalo después: la app sigue funcionando totalmente sin conexión. El modelo ocupa unos 0,5 GB de memoria mientras el teclado está en ejecución.",
    body="Opcionalmente, una pequeña IA (mini-LLM) puede mejorar las sugerencias cuando el modelo normal no está seguro, totalmente en el dispositivo. El modelo (~378 MB, Qwen3 GGUF) no viene incluido: lo descargas una vez desde el navegador y lo importas. Después todo sigue sin conexión. Puedes saltarte esto ahora y completarlo más adelante cuando quieras.",
    family="Cuando se aprende una palabra nueva, una heurística basada en listas calcula su forma base, su categoría gramatical y sus formas flexionadas más importantes; solo conoce unas pocas terminaciones fijas y no reconoce ni las formas irregulares ni la propia categoría.",
    wrong="Ese archivo no es un modelo Qwen3 GGUF. Elige el archivo del modelo que descargaste (comienza con la firma del formato GGUF).",
    freed="Modelo importado. El archivo del modelo antiguo se eliminó automáticamente (%1$s liberados).",
    legacy="Hay un archivo de modelo antiguo instalado, pero el nuevo motor necesita el Qwen3 GGUF. Descárgalo (~378 MB) e impórtalo: el archivo antiguo se elimina automáticamente y su espacio queda libre.",
)

T["values-et"] = dict(
    intro="3. taseme mini-LLM (C-06) on valikuline. Mudel (~378 MB, Qwen3 GGUF) ei ole rakenduses kaasas. Lae see ühe korra alla ja impordi see seejärel - pärast töötab rakendus ikka täielikult võrguühenduseta. Mudel hoiab klaviatuuri töötamisel umbes 0,5 GB mälu.",
    body="Soovi korral võib väike tehisintellekt (mini-LLM) parandada soovitusi, kui tavaline mudel on ebakindel - täiesti seadmes. Mudel (~378 MB, Qwen3 GGUF) ei ole kaasas: laed selle ühe korra alla brauseri kaudu ja impordid. Pärast jääb kõik võrguühenduseta. Võid selle praegu vahele jätta ja hiljem igal ajal järele teha.",
    family="Kui uus sõna õpitakse, tuletab loendipõhine heuristika selle põhivormi, sõnaliigi ja tähtsamad käändevormid - see tunneb vaid mõningaid kindlaid lõppe ning ei tunnista ei ebareeglipäraseid vorme ega sõnaliiki ennast.",
    wrong="See fail ei ole Qwen3 GGUF mudel. Palun vali allalaaditud mudelifail (see algab GGUF-vormingu allkirjaga).",
    freed="Mudel imporditud. Vana mudelifail eemaldati automaatselt (%1$s vabastati).",
    legacy="Vana mudelifail on paigaldatud, kuid uus töötmootor vajab Qwen3 GGUF-i. Lae see (~378 MB) alla ja impordi - vana fail eemaldatakse automaatselt ja selle ruum vabastatakse.",
)

T["values-fi"] = dict(
    intro="Tason 3 mini-LLM (C-06) on valinnainen. Mallia (~378 MB, Qwen3 GGUF) ei ole pakettina sovelluksessa. Lataa se kerran ja tuo se sen jälkeen - sen jälkeen sovellus toimii täysin offline-tilassa. Malli vie noin 0,5 GB muistia näppäimistön ollessa käynnissä.",
    body="Valinnaisesti pieni tekoäly (mini-LLM) voi parantaa ehdotuksia, kun tavallinen malli on epävarma - täysin laitteella. Mallia (~378 MB, Qwen3 GGUF) ei ole mukana: lataat sen kerran selaimen kautta ja tuot sen. Sen jälkeen kaikki pysyy offline-tilassa. Voit ohittaa tämän nyt ja tehdä sen myöhemmin milloin tahansa.",
    family="Kun uusi sana opitaan, listapohjainen heuristiikka johtaa sen perusmuodon, sanaluokan ja tärkeimmät taivutusmuodot - se tuntee vain kourallisen kiinteitä päätteitä eikä tunnista epäsäännöllisiä muotoja eikä itse sanaluokkaa.",
    wrong="Tuo tiedosto ei ole Qwen3 GGUF -malli. Valitse lataamasi mallitiedosto (se alkaa GGUF-muodon tunnisteella).",
    freed="Malli tuotu. Vanha mallitiedosto poistettiin automaattisesti (%1$s vapautui).",
    legacy="Vanha mallitiedosto on asennettu, mutta uusi ajomoottori tarvitsee Qwen3 GGUF -mallin. Lataa se (~378 MB) ja tuo se - vanha tiedosto poistetaan automaattisesti ja sen tila vapautuu.",
)

T["values-fil"] = dict(
    intro="Ang tier-3 mini-LLM (C-06) ay opsyonal. Ang model (~378 MB, Qwen3 GGUF) ay hindi kasama sa app. I-download ito nang isang beses at pagkatapos ay i-import - pagkatapos, gumagana pa rin ang app nang buong offline. Aabot sa ~0.5 GB ng memory ang model habang gumagana ang keyboard.",
    body="Kung naisin, ang maliit na AI (mini-LLM) ay maaaring pagandahin ang mga suhestiyon kapag hindi sigurado ang karaniwang model - ganap sa device. Ang model (~378 MB, Qwen3 GGUF) ay hindi kasama: i-download mo ito nang isang beses sa browser at i-import. Pagkatapos, lahat ay nananatiling offline. Maaari mong laktawan ito ngayon at tapusin anumang oras sa susunod.",
    family="Kapag natutunan ang bagong salita, ang listahan-batay na heuristic ang humahalaw ng base form nito, part of speech, at mga pinakamahahalagang inflected form nito - ilang nakatakdang ending lamang ang alam nito at hindi nito kinikilala ani ang mga irregular na form ay ang mismong part of speech.",
    wrong="Ang file na iyan ay hindi Qwen3 GGUF model. Pakipiliin ang na-download na model file (nagsisimula ito sa GGUF format signature).",
    freed="Na-import ang model. Ang lumang model file ay awtomatikong tinanggal (%1$s ang naiwalang-baya).",
    legacy="May naka-install na lumang model file, ngunit kailangan ng bagong runtime ang Qwen3 GGUF. I-download ito (~378 MB) at i-import - awtomatikong aalis ang lumang file at magbabakante ang espasyo nito.",
)

T["values-fr"] = dict(
    intro="Le mini-LLM de niveau 3 (C-06) est facultatif. Le modèle (~378 MB, GGUF Qwen3) n'est pas intégré à l'application. Télécharge-le une fois puis importe-le : ensuite, l'application continue de fonctionner entièrement hors ligne. Le modèle occupe environ 0,5 Go de mémoire pendant que le clavier fonctionne.",
    body="En option, une petite IA (mini-LLM) peut améliorer les suggestions lorsque le modèle normal n'est pas sûr - entièrement sur l'appareil. Le modèle (~378 MB, GGUF Qwen3) n'est pas inclus : tu le télécharges une fois via le navigateur et tu l'importes. Ensuite, tout reste hors ligne. Tu peux ignorer cette étape maintenant et la rattraper plus tard, quand tu veux.",
    family="Lorsqu'un nouveau mot est appris, une heuristique basée sur des listes détermine sa forme de base, sa classe grammaticale et ses formes fléchies les plus importantes - elle ne connaît que quelques terminaisons fixes et ne reconnaît ni les formes irrégulières ni la classe grammaticale elle-même.",
    wrong="Ce fichier n'est pas un modèle GGUF Qwen3. Choisis le fichier de modèle que tu as téléchargé (il commence par la signature du format GGUF).",
    freed="Modèle importé. L'ancien fichier de modèle a été supprimé automatiquement (%1$s libérés).",
    legacy="Un ancien fichier de modèle est installé, mais le nouveau moteur d'exécution exige le GGUF Qwen3. Télécharge-le (~378 MB) et importe-le : l'ancien fichier est supprimé automatiquement et son espace est libéré.",
)

T["values-hr"] = dict(
    intro="Tier-3 mini-LLM (C-06) nije obavezan. Model (~378 MB, Qwen3 GGUF) nije uključen u aplikaciju. Preuzmi ga jednom i zatim ga uvezi - nakon toga aplikacija i dalje radi potpuno offline. Model zauzima oko 0,5 GB memorije dok tipkovnica radi.",
    body="Neobavezno, mala AI (mini-LLM) može poboljšati prijedloge kada obični model nije siguran - potpuno na uređaju. Model (~378 MB, Qwen3 GGUF) nije uključen: preuzimaš ga jednom putem preglednika i uvezeš ga. Nakon toga sve ostaje offline. Ovo možeš preskočiti sada i nadoknaditi kasnije u bilo koje vrijeme.",
    family="Kada se nauči nova riječ, heuristika temeljena na popisu određuje njenu osnovnu formu, vrstu riječi i najvažnije padežne oblike - zna samo nekoliko fiksnih nastavaka i ne prepoznaje ni nepravilne oblike ni samu vrstu riječi.",
    wrong="Ta datoteka nije Qwen3 GGUF model. Odaberi preuzetu datoteku modela (počinje potpisom formata GGUF).",
    freed="Model uvezen. Stara datoteka modela automatski je uklonjena (%1$s oslobođeno).",
    legacy="Stara datoteka modela instalirana je, ali nova izvedbena podloga traži Qwen3 GGUF. Preuzmi ga (~378 MB) i uvezi - stara datoteka uklanja se automatski i njen prostor se oslobađa.",
)

T["values-hu"] = dict(
    intro="A tier-3 mini-LLM (C-06) opcionális. A modell (~378 MB, Qwen3 GGUF) nem része az alkalmazásnak. Töltsd le egyszer, majd importáld - utána az alkalmazás teljesen offline működik tovább. A modell körülbelül 0,5 GB memóriát foglal, amíg a billentyűzet fut.",
    body="Opcionálisan egy kis AI (mini-LLM) javíthatja a javaslatokat, amikor a normál modell bizonytalan - teljesen az eszközön. A modell (~378 MB, Qwen3 GGUF) nem része: egyszer letöltöd a böngészőn keresztül, és importálod. Utána minden offline marad. Ezt most kihagyhatod, és bármikor pótolhatod később.",
    family="Amikor egy új szót megtanul, egy listaalapú heurisztika állapítja meg az alapalakját, a szófaját és legfontosabb ragozott alakjait - csak néhány rögzített végződést ismer, és sem a rendhagyó alakokat, sem magát a szófajt nem ismeri fel.",
    wrong="Ez a fájl nem Qwen3 GGUF modell. Kérlek, válaszd ki a letöltött modellfájlt (a GGUF formátumjelzéssel kezdődik).",
    freed="A modell importálva. A régi modellfájl automatikusan eltávolításra került (%1$s felszabadítva).",
    legacy="Egy régi modellfájl telepítve van, de az új futtatómag a Qwen3 GGUF-ot igényli. Töltsd le (~378 MB), és importáld - a régi fájl automatikusan eltávolításra kerül, és a helye felszabadul.",
)

T["values-id"] = dict(
    intro="Mini-LLM tier-3 (C-06) bersifat opsional. Model (~378 MB, Qwen3 GGUF) tidak dibundelkan dalam aplikasi. Unduh sekali lalu impor - setelah itu aplikasi tetap berfungsi sepenuhnya offline. Model memakai sekitar 0,5 GB memori selagi papan tombol berjalan.",
    body="Secara opsional, AI kecil (mini-LLM) dapat meningkatkan saran ketika model biasa tidak yakin - sepenuhnya di perangkat. Model (~378 MB, Qwen3 GGUF) tidak disertakan: kamu mengunduhnya sekali melalui browser lalu mengimpornya. Setelah itu semuanya tetap offline. Kamu bisa melewati ini sekarang dan menyelesaikannya kapan saja nanti.",
    family="Saat sebuah kata baru dipelajari, heuristik berbasis daftar menurunkan bentuk dasarnya, kelas katanya, dan bentuk perubahan terpentingnya - ia hanya mengenal segelintir akhiran tetap dan tidak mengenali bentuk tak beraturan maupun kelas kata itu sendiri.",
    wrong="File itu bukan model Qwen3 GGUF. Silakan pilih file model yang kamu unduh (diawali tanda tangan format GGUF).",
    freed="Model diimpor. File model lama dihapus otomatis (%1$s dibebaskan).",
    legacy="File model lama terpasang, tetapi mesin jalan baru membutuhkan Qwen3 GGUF. Unduh (~378 MB) lalu impor - file lama dihapus otomatis dan tempatnya dibebaskan.",
)

T["values-it"] = dict(
    intro="Il mini-LLM di livello 3 (C-06) è facoltativo. Il modello (~378 MB, GGUF Qwen3) non è incluso nell'app. Scaricalo una volta e poi importalo: dopo l'app continua a funzionare completamente offline. Il modello occupa circa 0,5 GB di memoria mentre la tastiera è in esecuzione.",
    body="Facoltativamente, una piccola IA (mini-LLM) può migliorare i suggerimenti quando il modello normale non è sicuro, interamente sul dispositivo. Il modello (~378 MB, GGUF Qwen3) non è incluso: lo scarichi una volta tramite il browser e lo importi. Dopo tutto resta offline. Puoi saltare questo adesso e recuperarlo più avanti quando vuoi.",
    family="Quando si impara una nuova parola, un'euristica basata su elenchi ricava la sua forma base, la parte del discorso e le sue forme flesse più importanti - conosce solo una manciata di desinenze fisse e non riconosce né le forme irregolari né la parte del discorso stessa.",
    wrong="Quel file non è un modello GGUF Qwen3. Scegli il file del modello che hai scaricato (inizia con la firma del formato GGUF).",
    freed="Modello importato. Il vecchio file del modello è stato rimosso automaticamente (%1$s liberati).",
    legacy="Un vecchio file del modello è installato, ma il nuovo motore di esecuzione richiede il GGUF Qwen3. Scaricalo (~378 MB) e importalo: il vecchio file viene rimosso automaticamente e il suo spazio liberato.",
)

T["values-lt"] = dict(
    intro="3-ojo lygio mini-LLM (C-06) yra pasirinktinis. Modelis (~378 MB, Qwen3 GGUF) nėra įtrauktas į programą. Atsisiųskite jį vieną kartą ir importuokite - po to programa ir toliau veikia visiškai be interneto. Modelis užima apie 0,5 GB atminties, kol klaviatūra veikia.",
    body="Pasirinktinai mažas DI (mini-LLM) gali patobulinti pasiūlymus, kai įprastas modelis neįsitikinęs - visiškai įrenginyje. Modelis (~378 MB, Qwen3 GGUF) nėra įtrauktas: atsisiunčiate jį vieną kartą per naršyklę ir importuojate. Po to viskas lieka be interneto. Galite tai praleisti dabar ir atlikti bet kada vėliau.",
    family="Kai išmokstamas naujas žodis, sąrašu grįsta heuristika nustato jo pagrindinę formą, kalbos dalį ir svarbiausias kaitos formas - ji žino tik kelis pastovius galūnes ir neatpažįsta nei netaisyklingų formų, nei pačios kalbos dalies.",
    wrong="Šis failas nėra Qwen3 GGUF modelis. Pasirinkite atsisiųstą modelio failą (jis prasideda GGUF formato parašu).",
    freed="Modelis importuotas. Senas modelio failas automatiškai pašalintas (%1$s atlaisvinta).",
    legacy="Senas modelio failas įdiegtas, tačiau naujajai veikimui skirtai posistemei reikia Qwen3 GGUF. Atsisiųskite jį (~378 MB) ir importuokite - senas failas pašalinamas automatiškai, jo vieta atlaisvinama.",
)

T["values-lv"] = dict(
    intro="3. līmeņa mini-LLM (C-06) ir izvēles iespēja. Modelis (~378 MB, Qwen3 GGUF) nav iekļauts lietotnē. Lejupielādē to vienreiz un pēc tam importē - pēc tam lietotnē turpina strādāt pilnībā bezsaistē. Modelis aizņem apmēram 0,5 GB atmiņas, kamēr tastatūra darbojas.",
    body="Pēc izvēles neliels mākslīgais intelekts (mini-LLM) var uzlabot ieteikumus, kad parastais modelis nav pārliecināts - pilnībā ierīcē. Modelis (~378 MB, Qwen3 GGUF) nav iekļauts: to lejupielādē vienreiz pārlūkā un importē. Pēc tam viss paliek bezsaistē. To vari izlaist tagad un pabeigt jebkurā laikā vēlāk.",
    family="Kad tiek iemācīts jauns vārds, sarakstā balstīta heuristika nosaka tā pamatformu, vārdšķi un svarīgākās locījuma formas - tā zina vien dažas fiksētas galotnes un neatzīst ne neregulārās formas, ne pašu vārdšķi.",
    wrong="Šis fails nav Qwen3 GGUF modelis. Lūdzu, izvēlieties lejupielādēto modeļa failu (tas sākas ar GGUF formāta parakstu).",
    freed="Modelis importēts. Vecais modeļa fails tika automātiski noņemts (%1$s atbrīvoti).",
    legacy="Ir uzstādīts vecs modeļa fails, bet jaunajai izpildes pamatnei vajag Qwen3 GGUF. Lejupielādējiet to (~378 MB) un importējiet - vecais fails tiek noņemts automātiski, un tā vieta tiek atbrīvota.",
)

T["values-ms"] = dict(
    intro="Mini-LLM tier-3 (C-06) adalah pilihan. Model (~378 MB, Qwen3 GGUF) tidak dibundulkan dalam aplikasi. Muat turunnya sekali kemudian import - selepas itu aplikasi terus berfungsi sepenuhnya luar talian. Model mengambil kira-kira 0.5 GB memori sementara papan kekunci berjalan.",
    body="Secara pilihan, AI kecil (mini-LLM) boleh menambah baik cadangan apabila model biasa tidak pasti - sepenuhnya pada peranti. Model (~378 MB, Qwen3 GGUF) tidak disertakan: anda memuat turunnya sekali melalui pelayar kemudian mengimportnya. Selepas itu semuanya kekal luar talian. Anda boleh melangkau ini sekarang dan menambahnya bila-bila masa kemudian.",
    family="Apabila perkataan baharu dipelajari, heuristik berasaskan senarai menentukan bentuk asasnya, kelas perkataannya dan bentuk infleksinya yang paling penting - ia hanya mengenal pasti beberapa akhiran tetap dan tidak mengenali bentuk tak teratur mahupun kelas perkataan itu sendiri.",
    wrong="Fail itu bukan model Qwen3 GGUF. Sila pilih fail model yang anda muat turun (ia bermula dengan tandatangan format GGUF).",
    freed="Model diimport. Fail model lama dibuang secara automatik (%1$s dibebaskan).",
    legacy="Fail model lama dipasang, tetapi enjin jalan baharu memerlukan Qwen3 GGUF. Muat turunnya (~378 MB) dan import - fail lama dibuang secara automatik dan ruangnya dibebaskan.",
)

T["values-nb"] = dict(
    intro="Tier-3 mini-LLM (C-06) er valgfritt. Modellen (~378 MB, Qwen3 GGUF) følger ikke med i appen. Last den ned én gang og importer den etterpå - da fungerer appen fortsatt helt frakoblet. Modellen bruker rundt 0,5 GB minne mens tastaturet kjører.",
    body="Valgfritt kan en liten AI (mini-LLM) forbedre forslagene når den vanlige modellen er usikker - helt på enheten. Modellen (~378 MB, Qwen3 GGUF) følger ikke med: du laster den ned én gang via nettleseren og importerer den. Etterpå forblir alt frakoblet. Du kan hoppe over dette nå og gjøre det ferdig når som helst senere.",
    family="Når et nytt ord læres, utleder en listebasert heuristikk dets grunnform, ordklasse og de viktigste bøyingsformene - den kjenner bare en håndfull faste endelser og gjenkjenner verken uregelmessige former eller selve ordklassen.",
    wrong="Den filen er ikke en Qwen3 GGUF-modell. Velg den nedlastede modellfilen (den begynner med GGUF-formatsignaturen).",
    freed="Modellen er importert. Den gamle modellfilen ble fjernet automatisk (%1$s frigjort).",
    legacy="En gammel modellfil er installert, men den nye kjøretidsmotoren krever Qwen3 GGUF. Last den ned (~378 MB) og importer den - den gamle filen fjernes automatisk, og plassen dens frigjøres.",
)

T["values-nl"] = dict(
    intro="De tier-3 mini-LLM (C-06) is optioneel. Het model (~378 MB, Qwen3 GGUF) zit niet in de app. Download het één keer en importeer het daarna - daarna blijft de app volledig offline werken. Het model gebruikt zo'n 0,5 GB geheugen terwijl het toetsenbord draait.",
    body="Optioneel kan een kleine AI (mini-LLM) de suggesties verbeteren wanneer het gewone model onzeker is - volledig op het apparaat. Het model (~378 MB, Qwen3 GGUF) zit er niet bij: je downloadt het één keer via de browser en importeert het. Daarna blijft alles offline. Je kunt dit nu overslaan en later alsnog doen.",
    family="Wanneer een nieuw woord wordt geleerd, leidt een lijstgebaseerde heuristiek de basisvorm, het woordsoort en de belangrijkste verbuigde vormen ervan af - hij kent slechts een handvol vaste uitgangen en herkent noch onregelmatige vormen, noch het woordsoort zelf.",
    wrong="Dat bestand is geen Qwen3 GGUF-model. Kies het gedownloade modelbestand (het begint met de GGUF-formaathandtekening).",
    freed="Model geïmporteerd. Het oude modelbestand is automatisch verwijderd (%1$s vrijgemaakt).",
    legacy="Er is een oud modelbestand geïnstalleerd, maar de nieuwe runtime vraagt om het Qwen3 GGUF. Download het (~378 MB) en importeer het - het oude bestand wordt automatisch verwijderd en de ruimte komt vrij.",
)

T["values-pl"] = dict(
    intro="Mini-LLM poziomu 3 (C-06) jest opcjonalny. Model (~378 MB, Qwen3 GGUF) nie jest dołączony do aplikacji. Pobierz go raz, a następnie zaimportuj - potem aplikacja nadal działa w pełni offline. Model zajmuje około 0,5 GB pamięci, dopóki klawiatura działa.",
    body="Opcjonalnie małe AI (mini-LLM) może poprawić sugestie, gdy zwykły model jest niepewny - całkowicie na urządzeniu. Model (~378 MB, Qwen3 GGUF) nie jest dołączony: pobierasz go raz przez przeglądarkę i importujesz. Potem wszystko pozostaje offline. Możesz to teraz pominąć i nadrobić w dowolnym momencie później.",
    family="Gdy uczone jest nowe słowo, heurystyka oparta na listach ustala jego formę podstawową, część mowy i najważniejsze formy odmienione - zna tylko kilka stałych końcówek i nie rozpoznaje ani form nieregularnych, ani samej części mowy.",
    wrong="Ten plik nie jest modelem Qwen3 GGUF. Wybierz pobrany plik modelu (zaczyna się od sygnatury formatu GGUF).",
    freed="Model zaimportowany. Stary plik modelu został automatycznie usunięty (zwolniono %1$s).",
    legacy="Zainstalowany jest stary plik modelu, ale nowy silnik uruchamiania wymaga Qwen3 GGUF. Pobierz go (~378 MB) i zaimportuj - stary plik usuwa się automatycznie, a jego miejsce zwalnia.",
)

T["values-pt"] = dict(
    intro="O mini-LLM de nível 3 (C-06) é opcional. O modelo (~378 MB, GGUF Qwen3) não vem incluído na app. Descarrega-o uma vez e depois importa-o - a app continua a funcionar totalmente offline. O modelo ocupa cerca de 0,5 GB de memória enquanto o teclado está a funcionar.",
    body="Opcionalmente, uma pequena IA (mini-LLM) pode melhorar as sugestões quando o modelo normal não tem certeza, totalmente no dispositivo. O modelo (~378 MB, GGUF Qwen3) não vem incluído: descarregas-te uma vez através do navegador e importas-te. Depois tudo continua offline. Podes saltar isto agora e completá-lo mais tarde quando quiseres.",
    family="Quando se aprende uma palavra nova, uma heurística baseada em listas calcula a sua forma base, a classe gramatical e as suas formas flexionadas mais importantes - conhece apenas umas quantas terminações fixas e não reconhece nem as formas irregulares nem a própria classe gramatical.",
    wrong="Esse ficheiro não é um modelo GGUF Qwen3. Escolhe o ficheiro do modelo que descarregaste (começa com a assinatura do formato GGUF).",
    freed="Modelo importado. O ficheiro do modelo antigo foi removido automaticamente (%1$s libertados).",
    legacy="Está instalado um ficheiro de modelo antigo, mas o novo motor precisa do GGUF Qwen3. Descarrega-o (~378 MB) e importa-o - o ficheiro antigo é removido automaticamente e o seu espaço fica livre.",
)

T["values-ro"] = dict(
    intro="Mini-LLM-ul de nivel 3 (C-06) este opțional. Modelul (~378 MB, Qwen3 GGUF) nu este inclus în aplicație. Descarcă-l o dată, apoi importă-l - după aceea aplicația continuă să funcționeze complet offline. Modelul ocupă circa 0,5 GB de memorie cât timp tastatura rulează.",
    body="Opțional, o mică inteligență artificială (mini-LLM) poate îmbunătăți sugestiile când modelul normal nu este sigur - complet pe dispozitiv. Modelul (~378 MB, Qwen3 GGUF) nu este inclus: îl descarci o dată prin browser și îl imporți. După aceea totul rămâne offline. Poți sări peste asta acum și s-o recupera oricând mai târziu.",
    family="Când se învață un cuvânt nou, o euristică bazată pe liste îi stabilește forma de bază, partea de vorbire și cele mai importante forme flexionare - cunoaște doar câteva terminații fixe și nu recunoaște nici forme neregulate, nici partea de vorbire în sine.",
    wrong="Fișierul acela nu este un model Qwen3 GGUF. Te rog alege fișierul modelului descărcat (începe cu semnătura formatului GGUF).",
    freed="Model importat. Vechiul fișier al modelului a fost eliminat automat (%1$s eliberați).",
    legacy="Un fișier vechi de model este instalat, dar noul motor de rulare cere Qwen3 GGUF. Descarcă-l (~378 MB) și importă-l - fișierul vechi se elimină automat, iar spațiul său se eliberează.",
)

T["values-ru"] = dict(
    intro="Мини-LLM третьего уровня (C-06) необязателен. Модель (~378 МБ, Qwen3 GGUF) не входит в приложение. Скачайте её один раз и импортируйте - после этого приложение продолжает полностью работать офлайн. Модель занимает около 0,5 ГБ памяти, пока клавиатура работает.",
    body="При желании небольшой ИИ (mini-LLM) может улучшать подсказки, когда обычная модель не уверена - полностью на устройстве. Модель (~378 МБ, Qwen3 GGUF) не входит: вы скачиваете её один раз через браузер и импортируете. После этого всё остаётся офлайн. Можно пропустить это сейчас и сделать позже в любое время.",
    family="Когда выучивается новое слово, эвристика на основе списков определяет его базовую форму, часть речи и важнейшие словоизменённые формы - она знает лишь несколько постоянных окончаний и не распознаёт ни неправильные формы, ни саму часть речи.",
    wrong="Этот файл не является моделью Qwen3 GGUF. Пожалуйста, выберите скачанный файл модели (он начинается с сигнатуры формата GGUF).",
    freed="Модель импортирована. Старый файл модели удалён автоматически (освобождено %1$s).",
    legacy="Установлен старый файл модели, но новой исполняющей системе нужен Qwen3 GGUF. Скачайте его (~378 МБ) и импортируйте - старый файл удаляется автоматически, и его память освобождается.",
)

T["values-sk"] = dict(
    intro="Tier-3 mini-LLM (C-06) je voliteľný. Model (~378 MB, Qwen3 GGUF) nie je v aplikácii obsiahnutý. Raz si ho stiahnite a potom importujte - potom aplikacia ďalej funguje úplne offline. Model zaberá, keď klávesnica beží, približne 0,5 GB pamäte.",
    body="Voliteľne môže malá AI (mini-LLM) vylepšiť návrhy, keď je bežný model neistý - úplne v zariadení. Model (~378 MB, Qwen3 GGUF) nie je obsiahnutý: raz si ho stiahnete cez prehliadač a importujete. Potom všetko zostáva offline. Tento krok môžete teraz preskočiť a kedykoľvek neskôr dohnať.",
    family="Keď sa naučí nové slovo, heuristika založená na zoznamoch odvodí jeho základný tvar, slovný druh a jeho najdôležitejšie ohnuté tvary - pozná len niekoľko pevných koncoviek a nerozpozná ani nepravidelné tvary, ani samotný slovný druh.",
    wrong="Tento súbor nie je model Qwen3 GGUF. Vyberte prosím stiahnutý súbor modelu (začína podpisom formátu GGUF).",
    freed="Model importovaný. Starý súbor modelu bol automaticky odstránený (uvoľnené %1$s).",
    legacy="Starý súbor modelu je nainštalovaný, ale nová bežiacia vrstva vyžaduje Qwen3 GGUF. Stiahnite si ho (~378 MB) a importujte - starý súbor sa odstráni automaticky a jeho úložisko sa uvoľní.",
)

T["values-sr"] = dict(
    intro="Tier-3 мини-ЛЛМ (C-06) није обавезан. Модел (~378 MB, Qwen3 GGUF) није укључен у апликацију. Преузмите га једном и затим га увезите - после тога апликација и даље ради потпуно офлајн. Модел заузима око 0,5 GB меморије док тастатура ради.",
    body="Необавезно, мала вештачка интелигенција (мини-ЛЛМ) може побољшати предлоге када обични модел није сигуран - потпуно на уређају. Модел (~378 MB, Qwen3 GGUF) није укључен: преузимате га једном преко прегледача и увезете. После тога све остаје офлајн. Ово можете прескочити сада и надокнадити касније у било које време.",
    family="Када се научи нова реч, хуристика заснована на списку одређује њену основну форму, врсту речи и најважније падежне облике - зна само пар фиксних наставака и не препознаје ни неправилне облике ни саму врсту речи.",
    wrong="Та датотека није Qwen3 GGUF модел. Изаберите преузету датотеку модела (почиње потписом формата GGUF).",
    freed="Модел увезен. Стара датотека модела је аутоматски уклоњена (%1$s ослобођено).",
    legacy="Стара датотека модела је инсталирана, али нова извршна основа тражи Qwen3 GGUF. Преузмите га (~378 MB) и увезите - стара датотека се аутоматски уклања и њен простор се ослобађа.",
)

T["values-sv"] = dict(
    intro="Tier-3 mini-LLM (C-06) är valfri. Modellen (~378 MB, Qwen3 GGUF) följer inte med i appen. Ladda ner den en gång och importera den därefter - efter det fortsätter appen fungera helt offline. Modellen tar cirka 0,5 GB minne medan tangentbordet kör.",
    body="Valfritt kan en liten AI (mini-LLM) förbättra förslagen när den vanliga modellen är osäker - helt på enheten. Modellen (~378 MB, Qwen3 GGUF) följer inte med: du laddar ner den en gång via webbläsaren och importerar den. Efter det förblir allt offline. Du kan hoppa över detta nu och ta igen det när som helst senare.",
    family="När ett nytt ord lärs in härleder en listbaserad heuristik dess grundform, ordklass och dess viktigaste böjningsformer - den känner bara till ett fåtal fasta ändelser och känner inte igen vare sig oregelbundna former eller ordklassen själv.",
    wrong="Den filen är inte en Qwen3 GGUF-modell. Välj den nerladdade modellfilen (den börjar med GGUF-formatsignaturen).",
    freed="Modellen importerad. Den gamla modellfilen togs bort automatiskt (%1$s frigjordes).",
    legacy="En gammal modellfil är installerad, men den nya körmotorn kräver Qwen3 GGUF. Ladda ner den (~378 MB) och importera den - den gamla filen tas bort automatiskt och dess utrymme frigörs.",
)

T["values-sw"] = dict(
    intro="Mini-LLM ya tier-3 (C-06) ni ya hiari. Modeli (~378 MB, Qwen3 GGUF) haijajumuishwa katika programu. Pakua mara moja kisha iingize - baadaye programu inaendelea kufanya kazi bila mtandao kabisa. Modeli inatumia takriban GB 0.5 ya kumbukumbu wakati kibodi inafanya kazi.",
    body="Kwa hiari, AI ndogo (mini-LLM) inaweza kuboresha mapendekezo wakati modeli ya kawaida haina uhakika - kabisa kwenye kifaa. Modeli (~378 MB, Qwen3 GGUF) haijajumuishwa: unaipakua mara moja kupitia kivinjari kisha unaingiza. Baadaye kila kitu kinabaki bila mtandao. Unaweza kuruka hivi sasa na kukamilisha wakati wowote baadaye.",
    family="Wakati neno jipya linapojifunzwa, heuristiki inayotegemea orodha inabaini umbo lake la msingi, aina yake ya neno na maumbo yake muhimu zaidi ya mabadiliko - inayojua ni madoa machache tu ya mwisho thabiti na hailitambui wala maumbo yasiyo ya kawaida wala aina yenyewe ya neno.",
    wrong="Faili hiyo si modeli ya Qwen3 GGUF. Tafadhali chagua faili ya modeli uliyopakua (inaanza na sahii ya muundo wa GGUF).",
    freed="Modeli imeingizwa. Faili ya zamani ya modeli imeondolewa kiotomatiki (%1$s zimeachishwa).",
    legacy="Faili ya zamani ya modeli imesakinishwa, lakini injini mpya ya utekelezaji inahitaji Qwen3 GGUF. Ipakue (~378 MB) kisha iingize - faili ya zamani huondolewa kiotomatiki na nafasi yake huachishwa.",
)

T["values-tr"] = dict(
    intro="Tier-3 mini-LLM (C-06) isteğe bağlıdır. Model (~378 MB, Qwen3 GGUF) uygulamaya dahil değildir. Bir kez indirin ve sonra içe aktarın - bundan sonra uygulama tamamen çevrimdışı çalışmaya devam eder. Model, klavye çalışırken yaklaşık 0,5 GB bellek tutar.",
    body="İsteğe bağlı olarak, küçük bir yapay zeka (mini-LLM), normal model emin olmadığında önerileri iyileştirebilir - tamamen cihazda. Model (~378 MB, Qwen3 GGUF) dahil değildir: bir kez tarayıcı üzerinden indirip içe aktarırsınız. Bundan sonra her şey çevrimdışı kalır. Bunu şimdi atlayabilir ve daha sonra istediğiniz zaman tamamlayabilirsiniz.",
    family="Yeni bir kelime öğrenildiğinde, listeye dayalı sezgisel yöntem onun kök biçimini, söz türünü ve en önemli çekim biçimlerini çıkarır - yalnızca bir avuç sabit eki bilir ve ne düzensiz biçimleri ne de söz türünün kendisini tanır.",
    wrong="Bu dosya bir Qwen3 GGUF modeli değil. Lütfen indirdiğiniz model dosyasını seçin (GGUF biçim imzasıyla başlar).",
    freed="Model içe aktarıldı. Eski model dosyası otomatik olarak kaldırıldı (%1$s boşaltıldı).",
    legacy="Eski bir model dosyası kurulu, ancak yeni çalışma motoru Qwen3 GGUF istiyor. İndirin (~378 MB) ve içe aktarın - eski dosya otomatik olarak kaldırılır ve yeri boşaltılır.",
)

T["values-uk"] = dict(
    intro="Міні-LLM третього рівня (C-06) необов'язковий. Модель (~378 МБ, Qwen3 GGUF) не входить до застосунку. Завантажте її один раз і імпортуйте - після цього застосунок далі працює повністю офлайн. Модель займає близько 0,5 ГБ пам'яті, поки клавіатура працює.",
    body="За бажанням невеликий ШІ (міні-LLM) може покращувати підказки, коли звичайна модель не впевнена - повністю на пристрої. Модель (~378 МБ, Qwen3 GGUF) не входить: ви завантажуєте її один раз через браузер і імпортуєте. Після цього все залишається офлайн. Можна пропустити це зараз і зробити пізніше у будь-який час.",
    family="Коли вивчається нове слово, евристика на основі списків визначає його базову форму, частину мови та найважливіші відмінкові форми - вона знає лише кілька сталих закінчень і не розпізнає ні неправильні форми, ні саму частину мови.",
    wrong="Цей файл не є моделлю Qwen3 GGUF. Будь ласка, виберіть завантажений файл моделі (він починається з підпису формату GGUF).",
    freed="Модель імпортовано. Старий файл моделі видалено автоматично (звільнено %1$s).",
    legacy="Встановлено старий файл моделі, але нова виконувана основа потребує Qwen3 GGUF. Завантажте її (~378 МБ) та імпортуйте - старий файл видаляється автоматично, і його пам'ять звільняється.",
)

T["values-uz"] = dict(
    intro="Tier-3 mini-LLM (C-06) ixtiyoriy. Model (~378 MB, Qwen3 GGUF) ilovaga kirmagan. Bir marta yuklab olib, keyin import qiling - shundan keyin ilova toliq oflayn ishlashda davom etadi. Model klaviatura ishlaganda taxminan 0.5 GB xotira egallaydi.",
    body="Ixtiyoriy ravishda kichik AI (mini-LLM) oddiy model ishonchsiz bolganda takliflarni yaxshilashi mumkin - butunlay qurilmada. Model (~378 MB, Qwen3 GGUF) kirmagan: uni bir marta brauzer orqali yuklab olib, import qilasiz. Shundan keyin hammasi oflayn qoladi. Buni hozir otkazib yuborib, keyin istalgan vaqtda bajarishingiz mumkin.",
    family="Yangi soz oorganilganda, royxatga asoslangan evristika uning asosiy shaklini, soz turkumini va eng muhim tuslanish shakllarini aniqlaydi - u faqat bir nechta qat'iy qoshimchalarni biladi va na qoidabuzar shakllarni na soz turkumining ozini taniydi.",
    wrong="Bu fayl Qwen3 GGUF modeli emas. Iltimos, yuklab olingan model faylini tanlang (u GGUF format imzosi bilan boshlanadi).",
    freed="Model import qilindi. Eski model fayli avtomatik olib tashlandi (%1$s bolshatildi).",
    legacy="Eski model fayli ornatilgan, ammo yangi bajarish yadrosi Qwen3 GGUF talab qiladi. Uni (~378 MB) yuklab olib, import qiling - eski fayl avtomatik olib tashlanadi va joyi bolshatiladi.",
)


def xml_escape(t):
    # the authored texts carry plain apostrophes and no quotes/ampersands; the XML
    # escape needed is only the apostrophe (the files' established \') and the
    # placeholder's $ needs nothing.
    return t.replace("'", "\\'")


def elem_regex(name):
    return re.compile(r'<string name="%s">.*?</string>' % re.escape(name), re.S)


def apply_locale(loc):
    path = ROOT / loc / "strings.xml"
    text = path.read_bytes().decode("utf-8")
    eol = chr(13) + chr(10) if (chr(13) + chr(10)) in text else chr(10)
    t = T[loc]
    changes = 0

    # 1+2: full rewrites of intro/body
    for name, key in (("c06_model_intro", "intro"), ("onboarding_model_body", "body")):
        m = elem_regex(name).search(text)
        if m is None:
            raise SystemExit("missing %s in %s" % (name, loc))
        new = '<string name="%s">%s</string>' % (name, xml_escape(t[key]))
        if m.group(0) != new:
            text = text[:m.start()] + new + text[m.end():]
            changes += 1

    # 3: details - replace paragraph index 3 of 6 only
    m = elem_regex("c06_model_details").search(text)
    if m is None:
        raise SystemExit("missing c06_model_details in %s" % loc)
    elem = m.group(0)
    head = '<string name="c06_model_details">'
    prefix, content = elem[:len(head)], elem[len(head):-len("</string>")]
    SEP = chr(92) + "n" + chr(92) + "n"
    paras = content.split(SEP)
    if len(paras) != 6:
        raise SystemExit("details paras=%d in %s (want 6)" % (len(paras), loc))
    new_family = xml_escape(t["family"])
    if paras[3] != new_family:
        paras[3] = new_family
        text = text[:m.start()] + prefix + SEP.join(paras) + "</string>" + text[m.end():]
        changes += 1

    # 4: delete the download_large line entirely
    lr = re.compile(r'[ \\t]*<string name="c06_model_download_large">.*?</string>' + re.escape(eol))
    m2 = lr.search(text)
    if m2:
        text = text[:m2.start()] + text[m2.end():]
        changes += 1

    # 5: the three new strings before </resources>
    additions = []
    for name, key in (
        ("c06_model_import_wrong_file", "wrong"),
        ("c06_model_imported_freed", "freed"),
        ("c06_model_legacy_hint", "legacy"),
    ):
        if ('<string name="%s">' % name) not in text:
            additions.append('<string name="%s">%s</string>' % (name, xml_escape(t[key])))
    if additions:
        idx = text.rindex("</resources>")
        insert_block = eol.join(["    " + a for a in additions]) + eol
        text = text[:idx] + insert_block + text[idx:]
        changes += len(additions)

    if changes:
        path.write_bytes(text.encode("utf-8"))
    return changes


def main():
    total = 0
    for loc in T:
        n = apply_locale(loc)
        total += n
        print("%-14s changes=%d" % (loc, n))
    print("TOTAL changes=%d" % total)


if __name__ == "__main__":
    main()
