# D-611, third pass: names and English words left among the common German nouns (frequency 50 and more), picked by reading three lists
# on 2026-12-29: senses that describe a name, nouns only one lexicon knows, nouns that are English words too. --write applies it.
import random, sys
W = lambda s: s.split()
PICK = set(W('El Caesar Caesars Kiel Amiga Zeus Euler Taunus Cicero Oxford Gnome Saudi Karibik Weichsel Guinea Wolga Louvre Attila Warner Broadway Hamas Curie Kamerun Sirius Plaza Färöer Pluto Bosporus Zille Tours Poseidon Hera Born Paolo '
    'Alster Schill Perm Grosz Lew Quintus Rama Creek Cham Chan Wirth Altai Zion Cox Bruck Juno Lund Haber Banja Linotype Tudor Gore Prado Uranos Tischbein Löwenherz Dux Zope Ironman Modena Bellevue Krishna Vesta '
    'Oderbruch Thot Klepper Hades Zeller Vogue Agency Football Orchestra Grande Space Engine Gardens Same Quest Disc Arteria Naturalis Sud Regnum Renn Quick Bader Papua Sachs Strauss Fries Schindler Wicca '
    'Borussia Erasmus Eden Ra Neptun Uranus Kronos Athene Falco Aphrodite Calais Osiris Vatikanstadt Baskenland Rheingau Hephaistos Minerva Loki Beskiden Babel Nike Xbox Lloyd Robinson Venus Saturn Mekka Utopia Mac Mars '
    'Royal House First Lake Base My County Games Airport Court Army Metropolitan Engineering Classic Queen Security Duke Broadcasting Acts Circus Capitol Goal Stage Championship Girls Boeing Casanova Android Scene Share '
    'Traffic Fashion Mystery Beauty Speed Page Honey Cherry None Soden Eurovision Scientology Translation Westerwald Ordo Ghost Microsoft Volkswagen AfD Edda Vulgata Tanach Walhalla Sputnik LaTeX TeX Guinness Harley '
    'Visconti Tales Beatles Images Julis Movie Movies Train Trains Technology Empire Run Gate Double Style Sense Stream Bosnisch').__iter__())
PICK -= set(W('Sense Gate Stream Bosnisch Style Double Run Sputnik Edda Walhalla Vulgata Tanach AfD Eden Klepper Schindler Bader Robinson'))
D = 'dictionaries/de/dict.tsv'
ORDER = ['NOUN', 'VERB', 'ADJECTIVE', 'PREPOSITION', 'PROPER_NOUN', 'OTHER']
rows = [l.split('\t') for l in open(D, encoding='utf-8', newline='').read().split('\n') if l]
hit = []
for p in rows:
    t = p[2].split(',')
    if p[0] in PICK and 'NOUN' in t and 'PROPER_NOUN' not in t:
        p[2] = ','.join(sorted(t + ['PROPER_NOUN'], key=ORDER.index))
        hit.append(p[0])
print(len(hit), 'retagged; not found or done before:', ' '.join(sorted(PICK - set(hit))))
if '--write' in sys.argv:
    open(D, 'w', encoding='utf-8', newline='').write('\n'.join('\t'.join(p) for p in rows) + '\n')
else:
    r = {}
    for p in rows:
        t, n = p[2].split(','), int(p[1])
        if 'NOUN' in t and 'PROPER_NOUN' not in t and p[0][0].isupper() and 50 <= n < 300:
            r.setdefault('50-99' if n < 100 else '100-299', []).append(p[0])
    random.seed(29121)
    for b in r:
        print(f'\n[{b} {len(r[b])}]', ' '.join(random.sample(r[b], 500)))
