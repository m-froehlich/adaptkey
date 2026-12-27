# D-641 M2: the setting strings d641_llm_nextword_suggestions_title/_summary in all 32 locales.
# D-559/D-618 precedent: base EN in values/, translations into their locale files - each file gains
# EXACTLY two lines before </resources>, CRLF-preserving.
import glob
import sys

sys.stdout.reconfigure(encoding='utf-8')

TITLE_KEY = 'd641_llm_nextword_suggestions_title'
SUMMARY_KEY = 'd641_llm_nextword_suggestions_summary'

TITLES = {
    'values': 'Word suggestions by the LLM',
    'values-az': 'LLM söz təklifləri',
    'values-bs': 'Prijedlozi riječi od LLM-a',
    'values-cs': 'Návrhy slov od LLM',
    'values-da': 'Ordforslag fra LLM',
    'values-de': 'Wortvorschläge durch das LLM',
    'values-el': 'Προτάσεις λέξεων από το LLM',
    'values-es': 'Sugerencias de palabras del LLM',
    'values-et': 'LLM-i sõnaettepanekud',
    'values-fi': 'Sanat ehdotukset LLM:stä',
    'values-fil': 'Mga mungkahi ng salita mula sa LLM',
    'values-fr': 'Suggestions de mots par le LLM',
    'values-hr': 'Prijedlozi riječi od LLM-a',
    'values-hu': 'Szójavaslatok az LLM-től',
    'values-id': 'Saran kata dari LLM',
    'values-it': 'Suggerimenti di parole dall\u2019LLM',
    'values-lt': 'Žodžių siūlymai iš LLM',
    'values-lv': 'Vārdu ieteikumi no LLM',
    'values-ms': 'Cadangan kata oleh LLM',
    'values-nb': 'Ordforslag fra LLM',
    'values-nl': 'Woordsuggesties door de LLM',
    'values-pl': 'Sugestie słów od LLM',
    'values-pt': 'Sugestões de palavras pelo LLM',
    'values-ro': 'Sugestii de cuvinte de la LLM',
    'values-ru': 'Подсказки слов от LLM',
    'values-sk': 'Návrhy slov od LLM',
    'values-sr': 'Предлози речи од LLM-а',
    'values-sv': 'Ordförslag från LLM',
    'values-sw': 'Mapendekezo ya maneno kutoka LLM',
    'values-tr': 'LLM\u2019den kelime önerileri',
    'values-uk': 'Підказки слів від LLM',
    'values-uz': 'LLM dan so\u2018z takliflari',
}

SUMMARIES = {
    'values': 'After a word, the mini language model proposes casus-fitting continuations (amber). Off keeps the plain next-word predictions. In battery-saver mode the model pauses on its own.',
    'values-az': 'Sözdən sonra mini dil modeli hal uyğun davamları təklif edir (kəhrəba). Bağlı olanda sadə növbəti söz proqnozları qalır. Batareya qənaət rejimində model özü dayanır.',
    'values-bs': 'Nakon riječi, mini jezički model predlaže nastavke koji odgovaraju padežu (amber). Isključeno ostaju obične predikcije sljedeće riječi. U režimu štednje baterije model samostalno staje.',
    'values-cs': 'Po slově navrhuje mini jazykový model pokračování odpovídající pádu (jantarová). Vypnuto zůstávají obyčejné předpovědi dalšího slova. V režimu úspory baterie se model sám zastaví.',
    'values-da': 'Efter et ord foreslår minisprogmodellen kasus-tilpassede fortsættelser (ravfarvet). Slået fra beholdes de almindelige næste-ord-forudsigelser. I batterisparetilstand holder modellen selv op.',
    'values-de': 'Nach einem Wort schlägt das Mini-Sprachmodell kasuspassende Fortsetzungen vor (amber). Aus bleiben die schlichten Nächste-Wort-Vorhersagen. Im Akkusparmodus pausiert das Modell von selbst.',
    'values-el': 'Μετά από μια λέξη, το μίνι γλωσσικό μοντέλο προτείνει continuations κατάλληλα για την πτώση (κεχριμπαρένια). Ανενεργό, μένουν οι απλές προβλέψεις επόμενης λέξης. Στην εξοικονόμηση μπαταρίας το μοντέλο σταματά από μόνο του.',
    'values-es': 'Tras una palabra, el miniproceso de lenguaje propone continuaciones acordes al caso (ámbar). Desactivado quedan las predicciones simples de la siguiente palabra. En modo de ahorro de energía el modelo se pausa solo.',
    'values-et': 'Pärast sõna pakub minikeelemudel käänele vastavaid jätkuvusi (amber). Välja lülitatuna jäävad tavalised järgmise sõna ennustused. Akku säästurežiimis peatub mudel iseseisvalt.',
    'values-fi': 'Sanan jälkeen minikielimalli ehdottaa sijamuotoon sopivia jatkoja (meripihra). Pois käytöstä jäävät tavalliset seuraavan sanan ennusteet. Akunsäästötilassa malli pysähtyy itse.',
    'values-fil': 'Pagkatapos ng isang salita, nagmumungkahi ang mini language model ng mga continuasyon na angkop sa kasus (amber). Kapag naka-off, mananatili ang simpleng next-word na prediksyon. Sa battery-saver mode, humihinto ang modelo mag-isa.',
    'values-fr': 'Après un mot, le mini modèle de langue propose des continuations adaptées au cas (ambre). Désactivé, les simples prédictions du mot suivant restent. En mode économie d\u2019énergie, le modèle se met en pause de lui-même.',
    'values-hr': 'Nakon riječi, mini jezički model predlaže nastavke koji odgovaraju padežu (amber). Isključeno ostaju obične predikcije sljedeće riječi. U režimu štednje baterije model samostalno staje.',
    'values-hu': 'Egy szó után a mini nyelvi modell esetmegfelelő folytatásokat javasol (borostyán). Kikapcsolva maradnak a sima következő szó előrejelzések. Akkumegtakarítás módban a modell magától szünetel.',
    'values-id': 'Setelah sebuah kata, model bahasa mini mengusulkan kelanjutan yang sesuai kasus (amber). Saat mati, prediksi kata berikutnya yang biasa tetap ada. Dalam mode penghematan baterai, model berhenti sendiri.',
    'values-it': 'Dopo una parola, il mini modello linguistico propone continuazioni adatte al caso (ambra). Disattivo restano le semplici previsioni della parola successiva. In risparmio energetico il modello si mette in pausa da solo.',
    'values-lt': 'Po žodžio mini kalbos modelis siūlo linksniui atinkančius tęsinius (gintaro). Išjungus lieka paprastos kito žodžio prognozės. Akumuliatoriaus taupymo režime modelis pats sustoja.',
    'values-lv': 'Pēc vārda mini valodas modelis piedāvā locījumam atbilstošus turpinājumus (dzeganta). Izslēgts - paliek vienkāršās nākamā vārda prognozes. Akumulatora taupīšanas režīmā modelis apstājas pats.',
    'values-ms': 'Selepas satu perkataan, model bahasa mini mencadangkan sambungan yang sesuai kes (ambar). Dimatikan, ramalan perkataan seterusnya yang biasa kekal. Dalam mod penjimatan bateri, model berhenti sendiri.',
    'values-nb': 'Etter et ord foreslår minispråkmodellen kasus-tilpassede fortsettelser (ravfarget). Slått av forblir de vanlige neste-ord-forutseeningene. I batterisparmodus stopper modellen av seg selv.',
    'values-nl': 'Na een woord stelt het minitaalmodel casus-passende vervolgen voor (amber). Uit blijven de gewone volgende-woord-voorspellingen. In batterijbesparingsmodus pauzeert het model vanzelf.',
    'values-pl': 'Po słowie mini model językowy proponuje kontynuacje pasujące do przypadka (bursztynowe). Wyłączone pozostają zwykłe przewidywania następnego słowa. W trybie oszczędzania baterii model sam się zatrzymuje.',
    'values-pt': 'Depois de uma palavra, o minimodelo de linguagem propõe continuações adequadas ao caso (âmbar). Desligado ficam as previsões simples da palavra seguinte. Em modo de poupança de bateria o modelo pausa-se sozinho.',
    'values-ro': 'După un cuvânt, mini-modelul de limbă propune continuări potrivite cazului (chihlimbar). Dezactivat rămân predicțiile simple ale cuvântului următor. În modul de economisire a bateriei modelul se oprește singur.',
    'values-ru': 'После слова мини-языковая модель предлагает подходящие по падежу продолжения (янтарные). Выключено - остаются простые предсказания следующего слова. В режиме энергосбережения модель останавливается сама.',
    'values-sk': 'Po slove navrhuje mini jazykový model pokračovania zodpovedajúce pádu (jantarové). Vypnuté zostávajú obyčajné predpovede ďalšieho slova. V režime šetrenia batérie sa model sám zastaví.',
    'values-sr': 'Након речи, мини језички модел предлаже наставке који одговарају падежу (кехлибар). Искључено остају обичне предикције следеће речи. У режиму штедње батерије модел самостално стане.',
    'values-sv': 'Efter ett ord föreslår minispråkmodellen kasusanpassade fortsättningar (bärnstenfärgade). Av kvarstår de vanliga nästa-ord-förutsägelserna. I batterisparläge pausar modellen av sig själv.',
    'values-sw': 'Baada ya neno, modeli ndogo ya lugha inapendekeza viendelezi vinavyolingana na kisi (amber). Ikiwa imezimwa, ubashiri wa kawaida wa neno lijalo unabaki. Katika hali ya kuokoa betri, modeli husimama yenyewe.',
    'values-tr': 'Bir kelimeden sonra mini dil modeli duruma uygun devam önerir (amber). Kapalıyken sıradan sonraki kelime tahminleri kalır. Pil tasarrufu modunda model kendi kendine durur.',
    'values-uk': 'Після слова мінімовна модель пропонує відмінкові відповідні продовження (бурштинові). Вимкнено - залишаються прості передбачення наступного слова. У режимі економії батареї модель зупиняється сама.',
    'values-uz': 'So\u2018zdan so\u2018ng mini til modeli kelisiga mos davomlarni taklif qiladi (kehroba). O\u2018chirilgan holatda oddiy keyingi so\u2018z bashoratlari qoladi. Batareya tejash rejimida model o\u2018zi to\u2018xtaydi.',
}

files = sorted(glob.glob('app/src/main/res/values*/strings.xml'))
assert len(files) == 32, f'expected 32 string files, found {len(files)}'

for path in files:
    path = path.replace('\\', '/')
    folder = path.replace('app/src/main/res/', '').split('/')[0]
    raw = open(path, 'rb').read()
    s = raw.decode('utf-8')
    if f'name="{TITLE_KEY}"' in s:
        print(f'SKIP (already present): {path}')
        continue
    title_line = f'    <string name="{TITLE_KEY}">{TITLES[folder]}</string>\r\n'
    summary_line = f'    <string name="{SUMMARY_KEY}">{SUMMARIES[folder]}</string>\r\n'
    anchor = '</resources>'
    idx = s.rindex(anchor)
    new_s = s[:idx] + title_line + summary_line + s[idx:]
    open(path, 'wb').write(new_s.encode('utf-8'))
    print(f'inserted: {path} ({folder})')

for path in files:
    raw = open(path, 'rb').read()
    s = raw.decode('utf-8')
    assert s.count(f'name="{TITLE_KEY}"') == 1, f'{path}: title occurrence count'
    assert s.count(f'name="{SUMMARY_KEY}"') == 1, f'{path}: summary occurrence count'
print('verification pass done')
