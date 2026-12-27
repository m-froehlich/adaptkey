# D-635 strings round: the swipe cycle is two-part (letters <-> special-characters page), so the
# user-facing texts stop advertising the number layer as a swipe destination and the page-key
# enumeration loses its ?123 entry. Mechanical, per-locale, hard-verified.
import glob, io, re, sys

sys.stdout.reconfigure(encoding='utf-8')

# The numbers/symbols pair wording inside the D-626 tip and the onboarding gestures body -
# per locale, the exact pair word to collapse onto its symbols word.
PAIR = {
    'values':    [('numbers/symbols', 'symbols')],
    'values-de': [('Zahlen/Symbolen', 'Symbolen')],
    'values-fr': [('chiffres/symboles', 'symboles')],
    'values-es': [('números/símbolos', 'símbolos')],
    'values-pt': [('números/símbolos', 'símbolos')],
    'values-it': [('numeri/simboli', 'simboli')],
    'values-nl': [('cijfers/symbolen', 'symbolen')],
    'values-pl': [('cyframi/symbolami', 'symbolami')],
    'values-ru': [('цифрами/символами', 'символами')],
    'values-uk': [('цифрами/символами', 'символами')],
    'values-sr': [('бројева/симбола', 'симбола')],
    'values-bs': [('brojeva/simbola', 'simbola')],
    'values-hr': [('brojeva/simbola', 'simbola')],
    'values-cs': [('číslicemi/symboly', 'symboly')],
    'values-sk': [('číslami/symbolmi', 'symbolmi')],
    'values-da': [('tal/symboler', 'symboler')],
    'values-nb': [('tall/symboler', 'symboler')],
    'values-sv': [('siffror/symboler', 'symboler')],
    'values-fi': [('lukujen/symbolien', 'symbolien')],
    'values-et': [('numbride/sümbolite', 'sümbolite')],
    'values-lv': [('cipariem/simboliem', 'simboliem')],
    'values-lt': [('skaičių/simbolių', 'simbolių')],
    'values-hu': [('számok/szimbólumok', 'szimbólumok')],
    'values-ro': [('cifre/simboluri', 'simboluri')],
    'values-el': [('αριθμούς/σύμβολα', 'σύμβολα'), ('αριθμών/συμβόλων', 'συμβόλων')],
    'values-tr': [('rakamlar/simgeler', 'simgeler')],
    'values-az': [('rəqəmlər/simvollar', 'simvollar')],
    'values-id': [('angka/simbol', 'simbol')],
    'values-ms': [('nombor/simbol', 'simbol')],
    'values-fil': [('numero/simbolo', 'simbolo')],
    'values-sw': [('nambari/alama', 'alama')],
    'values-uz': [('raqamlar/belgilar', 'belgilar')],
}

# d19_surface_swipe_summary: the letters <-> symbol-PAGES plural becomes the single
# special-characters page (the enumeration fix "(!?# / ?123 / ABC)" -> "(!?# / ABC)" runs for
# every locale below). Skipped for locales already singular (id, ms).
D19 = {
    'values':    [('between the letters page and the symbol pages', 'between the letters page and the special-characters page')],
    'values-de': [('zwischen der Buchstaben-Seite und den Symbol-Seiten', 'zwischen der Buchstaben-Seite und der Sonderzeichen-Seite')],
    'values-fr': [('de la page des lettres aux pages de symboles', 'de la page des lettres à la page de symboles')],
    'values-es': [('entre la página de letras y las páginas de símbolos', 'entre la página de letras y la página de símbolos')],
    'values-pt': [('entre a página de letras e as páginas de símbolos', 'entre a página de letras e a página de símbolos')],
    'values-it': [('dalla pagina delle lettere alle pagine dei simboli', 'dalla pagina delle lettere alla pagina dei simboli')],
    'values-nl': [('de letterpagina en de symboolpagina\\\'s', 'de letterpagina en de symboolpagina')],
    'values-pl': [('między stroną liter a stronami symboli', 'między stroną liter a stroną symboli')],
    'values-ru': [('между страницей букв и страницами символов', 'между страницей букв и страницей символов')],
    'values-uk': [('між сторінкою літер і сторінками символів', 'між сторінкою літер і сторінкою символів')],
    'values-sr': [('између стране са словима и страна симбола', 'између стране са словима и стране симбола')],
    'values-bs': [('između stranice sa slovima i stranica simbola', 'između stranice sa slovima i stranice simbola')],
    'values-hr': [('između stranice sa slovima i stranica simbola', 'između stranice sa slovima i stranice simbola')],
    'values-cs': [('mezi stránkou písmen a stránkami symbolů', 'mezi stránkou písmen a stránkou symbolů')],
    'values-sk': [('medzi stránkou písmen a stránkami symbolov', 'medzi stránkou písmen a stránkou symbolov')],
    'values-da': [('bogstavssiden og symbolsiderne', 'bogstavssiden og symbolsiden')],
    'values-nb': [('bokstavsiden og symbolsidene', 'bokstavsiden og symbolsiden')],
    'values-sv': [('bokstavssidan och symbolsidorna', 'bokstavssidan och symbolsidan')],
    'values-fi': [('kirjainsivun ja symbolisivujen välillä', 'kirjainsivun ja symbolisivun välillä')],
    'values-et': [('tähtede lehe ja sümbolilehtede vahel', 'tähtede lehe ja sümbolilehe vahel')],
    'values-lv': [('burtu lapu un simbolu lapām', 'burtu lapu un simbolu lapu')],
    'values-lt': [('raidžių puslapį ir simbolių puslapius', 'raidžių puslapį ir simbolių puslapį')],
    'values-hu': [('a betűoldal és a szimbólumoldalak közötti', 'a betűoldal és a szimbólumoldal közötti')],
    'values-ro': [('între pagina de litere și paginile de simboluri', 'între pagina de litere și pagina de simboluri')],
    'values-el': [('και των σελίδων συμβόλων', 'και της σελίδας συμβόλων')],
    'values-tr': [('Harf sayfası ile simge sayfaları arasında', 'Harf sayfası ile simge sayfası arasında')],
    'values-az': [('simvol səhifələri arasında', 'simvol səhifəsi arasında')],
    'values-fil': [('ng mga pahina ng simbolo', 'ng pahina ng simbolo')],
    'values-sw': [('ukurasa wa herufi na kurasa za alama', 'ukurasa wa herufi na ukurasa wa alama')],
    'values-uz': [('belgilar sahifalari', 'belgilar sahifasi')],
}

# d89_f08_desc: "both symbol pages" becomes the one special-characters page.
D89 = {
    'values':    [('the letter page and both symbol pages', 'the letter page and the special-characters page')],
    'values-de': [('der Buchstabenseite und beiden Sonderzeichen-Seiten', 'der Buchstabenseite und der Sonderzeichen-Seite')],
    'values-fr': [('la page des lettres et les deux pages de symboles', 'la page des lettres et la page de symboles')],
    'values-es': [('la página de letras y las dos páginas de símbolos', 'la página de letras y la página de símbolos')],
    'values-pt': [('a página de letras e as duas páginas de símbolos', 'a página de letras e a página de símbolos')],
    'values-it': [('dalla pagina delle lettere alle due pagine dei simboli', 'dalla pagina delle lettere alla pagina dei simboli')],
    'values-nl': [('de letterpagina en beide symboolpagina\\\'s', 'de letterpagina en de symboolpagina')],
    'values-pl': [('stronę liter i obie strony symboli', 'stronę liter i stronę symboli')],
    'values-ru': [('между страницей букв и обеими страницами символов', 'между страницей букв и страницей символов')],
    'values-uk': [('між сторінкою літер і обома сторінками символів', 'між сторінкою літер і сторінкою символів')],
    'values-sr': [('кроз страницу са словима и обе странице симбола', 'кроз страницу са словима и страницу симбола')],
    'values-bs': [('kroz stranicu sa slovima i obje stranice simbola', 'kroz stranicu sa slovima i stranicu simbola')],
    'values-hr': [('kroz stranicu sa slovima i obje stranice simbola', 'kroz stranicu sa slovima i stranicu simbola')],
    'values-cs': [('stránku s písmeny a obě stránky symbolů', 'stránku s písmeny a stránku symbolů')],
    'values-sk': [('stránku s písmenami a obe stránky symbolov', 'stránku s písmenami a stránku symbolov')],
    'values-da': [('bogstavsiden og begge symbolsider', 'bogstavsiden og symbolsiden')],
    'values-nb': [('bokstavsiden og begge symbolsidene', 'bokstavsiden og symbolsiden')],
    'values-sv': [('bokstavssidan och båda symbolsidorna', 'bokstavssidan och symbolsidan')],
    'values-fi': [('kirjainsivun ja molemmat symbolisivut', 'kirjainsivun ja symbolisivun')],
    'values-et': [('tähelehe ja mõlemad sümbolilehed', 'tähelehe ja sümbolilehe')],
    'values-lv': [('burtu lapu un abas simbolu lapas', 'burtu lapu un simbolu lapu')],
    'values-lt': [('raidžių puslapį ir abu simbolių puslapius', 'raidžių puslapį ir simbolių puslapį')],
    'values-hu': [('a betűoldalon és mindkét szimbólumoldalon', 'a betűoldalon és a szimbólumoldalon')],
    'values-ro': [('pagina cu litere și ambele pagini de simboluri', 'pagina cu litere și pagina de simboluri')],
    'values-el': [('τη σελίδα γραμμάτων και τις δύο σελίδες συμβόλων', 'τη σελίδα γραμμάτων και τη σελίδα συμβόλων')],
    'values-tr': [('harf sayfasında ve iki simge sayfasında', 'harf sayfasında ve simge sayfasında')],
    'values-az': [('hərf səhifəsi və hər iki simvol səhifəsi arasında', 'hərf səhifəsi və simvol səhifəsi arasında')],
    'values-id': [('halaman huruf dan kedua halaman simbol', 'halaman huruf dan halaman simbol')],
    'values-ms': [('halaman huruf dan kedua-dua halaman simbol', 'halaman huruf dan halaman simbol')],
    'values-fil': [('sa pahina ng letra at sa parehong pahina ng simbolo', 'sa pahina ng letra at sa pahina ng simbolo')],
    'values-sw': [('ukurasa wa herufi na kurasa zote mbili za alama', 'ukurasa wa herufi na ukurasa wa alama')],
    'values-uz': [('harflar sahifasi va ikkala belgilar sahifasi orasida', 'harflar sahifasi va belgilar sahifasi orasida')],
}

TIP = 'd626_tip_gesture_page_swipe'
D19_NAME = 'd19_surface_swipe_summary'
D89_NAME = 'd89_f08_desc'
BODY = 'onboarding_gestures_body'

failures = []

def replace_in_string(content, name, pairs, path, required=True):
    pattern = re.compile(r'(<string name="%s">)(.*?)(</string>)' % name, re.S)
    m = pattern.search(content)
    if not m:
        failures.append('%s: string %s not found' % (path, name))
        return content
    body = m.group(2)
    for old, new in pairs:
        if old not in body:
            if required:
                failures.append('%s [%s]: pattern not found: %r' % (path, name, old))
        else:
            body = body.replace(old, new)
    return content[:m.start(2)] + body + content[m.end(2):]

import os
for f in sorted(glob.glob('app/src/main/res/values*/strings.xml')):
    dir_name = os.path.basename(os.path.dirname(f))
    key = dir_name if dir_name.startswith('values') else 'values'
    content = io.open(f, encoding='utf-8', newline='').read()
    if key in PAIR:
        content = replace_in_string(content, TIP, PAIR[key], f)
        content = replace_in_string(content, BODY, PAIR[key], f)
    else:
        failures.append('%s: no PAIR map for locale %s' % (f, key))
    if key in D19:
        content = replace_in_string(content, D19_NAME, D19[key], f)
    if key in D89:
        content = replace_in_string(content, D89_NAME, D89[key], f)
    else:
        failures.append('%s: no D89 map for locale %s' % (f, key))
    # the page-key enumeration loses its ?123 entry, in every locale (idempotent - a second run
    # after a partial application finds nothing left and stays silent)
    content = replace_in_string(content, D19_NAME, [('(!?# / ?123 / ABC)', '(!?# / ABC)')], f, required=False)
    with io.open(f, 'w', encoding='utf-8', newline='') as out:
        out.write(content)

if failures:
    print('FAILURES (%d):' % len(failures))
    for x in failures:
        print(' - ' + x)
    sys.exit(1)
print('all locale replacements applied')
