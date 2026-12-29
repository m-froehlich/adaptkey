# D-611: applies the approved second clean-up of the German nouns (review list of 2026-12-29).
# Without --apply it only reports. Deletes rare unknown names, moves names out of the plain nouns, repairs links and word pairs.
import collections, sys

DICT, BIGRAM, EN = 'dictionaries/de/dict.tsv', 'dictionaries/de/bigram.tsv', 'app/src/main/assets/en/dict.tsv'
ORDER = ['NOUN', 'VERB', 'ADJECTIVE', 'PREPOSITION', 'PROPER_NOUN', 'OTHER']
W = lambda s: set(s.split())
# From this everyday frequency (Zipf scale of wordfreq) on, an unknown name counts as known, unless it is an English word.
KNOWN_ZIPF = 2.75

# Names that are also English words or rarer than the bar, but well known.
KEEP_NAMES = W('Lily Kimi Hana Jumbo Marshal Carpenter Fletcher Levy Dolce Booth Filip Radek Paola Mila Amir Laurel Barber Shepherd Tanner Serrano Beth Marten Kayser Wheeler Scratch Raspberry Tarot Viking Vanilla Eclipse Glen '
    'Giorgione Themistokles Boethius Puschkin Botticelli Gershwin Grimmelshausen Verlaine Garibaldis Cagliostro Kropotkin Potemkin Buonaparte Percival Parzival Stendhal Canaveral Carcassonne Uffizien Tuilerien Rijksmuseum Schliemanns '
    'Torricelli Zinzendorfs Horkheimer Konradin Hrabanus Lysistrata Endeavour Westinghouse Honeywell Rockwell Carrefour Stratocaster Roentgen Goetheanum Albertinum Chichester Magdalene Geraldine Gwendoline Micheline Claudine '
    'Radebeul Teltowkanal Steglitzer Treptower Graudenz Nimwegen Schlettstadt Antiochien Kleinwalsertal Pustertal Kinzigtal Altmühltal Lavanttal Fuhlsbüttel Scheveningen Ostthüringen Südthüringen Garzweiler Gundremmingen Vlissingen '
    'Aventurien Tatooine Prigoschin Aiwanger Filbinger Windthorst Tugendhat MacLaine McDowell Schumpeters Sixtinische Sixtinischen Xenophanes Protagoras Hasdrubal Sarastro Kleopatra Podolien Alemannien')
# German words that carry the name tag by mistake.
KEEP_WORDS = W('Nukleotide Nukleotiden Glykogen Detektion Metaanalyse Metaanalysen Ornamentik Mesolithikum Mediator Regionalrat Resonator Resonatoren Volksrat Ghibellinen Plasmide Pentatonik Halogenide Mamluken Dehydrogenase '
    'Girondisten Triglyceride Invarianz Geschlechtsdimorphismus Subduktion Orogenese Puritanismus Soldatenrat Pythagoreismus Permakultur Verdampfer Neoklassik Carotinoide Fullerene Fullerenen Synthase Tuberkulin Modulator Bedecktsamigen '
    'Klootschießen Klootschießer Chromatik Adrenozeptoren Observanz Observanten Privilegium Revisionisten Pneumothorax Wissenschaftsrat Subgenre Subgenres Fauvismus Desoxyribose Bijektion Phospholipide Phospholipiden Prälatur '
    'Durchbruchstal Reaktanten Peripatetiker Paläolithikum Epipaläolithikum Proteasen Protease Planfeststellungsverfahren Planfeststellungsbeschluss Estrogene Investitur Phosphatase Refraktion Frenulum Reduktase Sporangium Sporangien '
    'Carotine Verfassungsrat Pädagogium Exekutivrat Tropopause Menschenrechtsrat Geochronologie Ringelwürmer Ringelwürmern Geochemie Generalrat Thrombin Haplogruppe Telomerase Basilarmembran Nestorianismus Saponine Vikariat Prostaglandin '
    'Urproduktion Museologie Dinoflagellaten Quercetin Justizrat Geschäftsverteilungsplan Physiokraten Hexagramm Hexagramme Atherosklerose Technikum Austastlücke Galvanik Zwölftonmusik Sudetenkrise Distickstoffmonoxid Pyrophosphat '
    'Glykoside Transkriptase Cholinesterase Attraktor Attraktoren Onkogene Konstruktivisten Dekohärenz Involution Sensualismus Genossenschafter Stratigraphie Staphylokokken Epithelien Aspartat Tausendundeine Thiosulfat Kompendium '
    'Compendium Baryzentrum Hexokinase Exozytose Isomerase Biostratigraphie Akzisemauer Mezzosopran Mechanorezeptoren Succinat Signaltransduktion Synthetase Hydroxylase Cofaktor Cofaktoren Phagozytose Flotation Dielektrizitätskonstante '
    'Diätetik Kulturrat Archosaurier Propagator Endothelzellen Reintegration Ubiquitin Helvetik Malikiten Neoromanik Neogotik Relativisten Scopolamin Zirkumzisionen Pennantsittich Eutektikum Monophysiten Individuation Erstbeschreiber '
    'Hexahydrat Paralympischen Inkaufnahme Calcitriol Extrazellularraum Zulieferindustrie Zulieferbetriebe Glucokinase Schwefelhexafluorid Evaporation Seniorat Olefinen Osteosynthese Prolaktin Japonismus Objektbeziehungstheorie Sulfonamide '
    'Permanganat Glykoproteine Glykoproteinen Einwohnerrat Ikonostase Pointillismus Brucellose Hypochlorit Scholastiker Rhodopsin Novellistik Latifundien Raffinose Bezirksrat Epizykeltheorie Urstromtäler Urstromtälern Koadjutor Hyperthyreose '
    'Kaliumdichromat Sachverständigenrat Traverse Kappungsgrenze Skirennläufer Remanenz Rhetoriker Jugendrat Identifikator Umdruckpapier Phytotherapie Ringelrobbe Rütlischwur Mungbohne Glucuronsäure Valproinsäure Carbamazepin Pyrethroide '
    'Gnostizismus Streptomycin Nukleoside Galvanotechnik Klassifikator Klassifikators Forschungsrat Ozeaneum Induskultur Tschetschenienkrieg Kirchenrat Arkustangens Bitübertragungsschicht Molybdat Motoneurone Nilschwemme Diatonik '
    'Ciprofloxacin Rabbinat Subnetze Tetracycline Radsatzwelle Radsatzwellen Konstitutionalismus Behindertengleichstellungsgesetz Telluride Ruderfußkrebse Disauerstoff Inventor Servomotoren Toccaten Verteidigungsrat Hämatologie '
    'Pharmakotherapie Arbeiterrat Mykobakterien Optoelektronik Plenarvortrag Revolutionsrat Brachytherapie Standortübungsplatz Neuraminidase Meningokokken Papillomviren Fibrinogen Demonstrator Lactam Ärztetag Notfunkbaken Provinzrat Gemeinderat '
    'Rieselfelder Oxalacetat Kooperationsrat Epikureer Euromaidan')

KEEP_WORDS |= W('Abbauweg Abfassungsort Apostelamt Arkadenhof Aufstellungsort Ausgabetag Ausgangsort Ausstellungsort Autogas Bahnbau Barockbau Begegnungsort Beginenhof Bernsteinart Bernsteinöl Bibliotheksbau Bildungsgut Bildungsort '
    'Brauart Burschentag Compilerbau Deichbau Ehrenhof Eisenspalterei Elektronengas Entstehungsort Erinnerungsort Etappenort Faulgas Feldbau Feuerwehrtag Fließweg Freiamt Füllgas Fürstenhof Fürstentag Gedenkort Gerätebau Gnadenakt '
    'Grenzweg Gründungsakt Gründungsort Halbzug Handlungsort Hansetag Hauptarm Hauptbau Hebelarm Höhenweg Instrumentenbau Kammergut Kammweg Kanalbau Kantorei Kirchbau Klavierbau Knallgas Kronrat Krönungsort Kultort Kurfürstentag '
    'Königsgut Landschaftsbau Laufweg Leuchtgas Markenamt Mauerweg Mehrehe Mineralart Ministeramt Motorenbau Museumsbau Mühlenweg Mündungsarm Nachfolgebau Naturgas Naturton Obertor Pflanzenbau Pflanzgut Produktionsort Regentschaftsrat '
    'Reichsgut Renaissancebau Schildfuß Schriftgut Schutzgas Schwesterart Schäferei Schöpfungsakt Selbstbau Sondergut Stammart Standfuß Statthalterei Sterbeort Sterntag Stirnrad Streckenbau Studienort Südslowakei Ostslowakei Traggas '
    'Traineramt Tunnelbau Übergangsrat Verbannungsort Verwaltungsbau Wasserstoffgas Wirkungsort Zarenhof Zentralamt Zentralort Zubereitungsart Partialton Landdrostei '
    'Abusch Anhydrid Ansitz Anwahl Auslasser Beginen Erlebnisbad Generalissimus Geodäte Geotop Geotope Gesenk Hypercholesterinämie Nachrücker Protozoen Urreligion Urprinzipien Verderber Verflüssiger Vergnügungs Verwender Verzerrer '
    'Zugewinne Zukauf Zukäufe Überlieferer Balancier Biotit Diözie Dolomit Drehflügler Epithel Exzenter Fibrose Fluorit Histon Hydrat Encoder Heparin Purin Zentrosom Hilum Klezmer Kodierer Kolorit Kurhut Einung Leguminosen Lymphom '
    'Lymphome Magnetit Makkabäer Manichäer Monodie Monazit Nestflüchter Nukleosid Nukleotid Peroxisomen Phosgen Photometrie Pionen Proteasom Pyridin Rektaszension Samaritaner Sadduzäer Salesianer Scheiner Semiose Sequenzer '
    'Siliciumcarbid Stöchiometrie Schwefeltrioxid Synhedrion Trichome Trichomen Tularämie Umrichter Ventrikel Voltigierer Vollender Wallonen Galliumarsenid Hexosen Kantorei Arianer Danaer Heruler Hutterer Kanaaniter Eparchie '
    'Eudaimonie Exergie Kniffel Kryptobiose Konventikel Kuratie Lipasen Neotenie Glutathion Pentatonik Repeatern Aldosteron Granodiorit Galizier Kastilier Galiläer Illyrer Zentraltal Kernort Informel')
KEEP_NAMES |= W('Danton Epikur Bernini Chaucer Corbusier Simmel Wankel Schleyer Pachelbel Heinkel Beauvoir Belmondo Bergson Beowulf Bernadotte Balfour Aznavour Purcell Novell Mazarin Odoaker Plotin Phaidon Salinger Schikaneder '
    'Silmarillion Tykwer Tennyson Wittgensteiner Tyrell Roussillon Rosegger Köchel Jameson Hodler Kreisler Gulliver Goliat Gulbransson Eurocopter Doderer Corbusier Champollion Condoleezza Cassiodor Brueghel Braunau Bodmer Baumberger '
    'Becket Bentham Bertolucci Antonescu Andropow Anaximander Andechser Manteuffel Memnon Menander Mercier Niemöller Orbison Penrose Pettenkofer Pschyrembel Pückler Raytheon Sauckel Schaeffer Schlageter Schongauer Stauffer Stavanger '
    'Tauentzien Voltaire Weddell Wilkinson Zenger Zuiderzee Xenophon Pissarro Capone Bunsen Grzimeks Giuliani Althusser Adorno Gadamer Haffner Helmstedter Lueger Lavater Hobson Uffizien Beelitzer')


def inhabitants(caches):
    """Returns a test whether a word names the inhabitants of a place known to the lexicons, such as "Solothurner"."""
    places = {l.split('\t')[0] for l in open(caches, encoding='utf-8') if 'name:Toponym' in l}
    return lambda w: w.endswith('er') and any(w[:-2] + tail in places for tail in ('', 'e', 'en', 'n'))


def main():
    is_inhabitant = inhabitants(sys.argv[1])
    english = {p[0].lower() for p in (l.split('\t') for l in open(EN, encoding='utf-8')) if 'PROPER_NOUN' not in p[2]}
    delete = {'Hubbard', 'Hubbards'}
    kept = 0
    for w, _, _, z, why in (l.rstrip('\n').split('\t') for l in open('scratchpad/d611_name_review.tsv', encoding='utf-8')):
        if why == 'word' or is_inhabitant(w) or w in KEEP_NAMES or w in KEEP_WORDS or float(z) >= KNOWN_ZIPF and w.lower() not in english:
            kept += 1
        else:
            delete.add(w)
    retag, other = set(), set()
    for p in (l.rstrip('\n').split('\t') for l in open('scratchpad/d611_decisions.tsv', encoding='utf-8')):
        {'RETAG': retag, 'DROP': delete, 'FIX': other}.get(p[0], set()).add(p[2])
    rows = [l.split('\t') for l in open(DICT, encoding='utf-8', newline='').read().split('\n') if l]
    # A form of a deleted name goes too, as long as it is only a name itself; otherwise it just loses the link.
    n = collections.Counter(kept_names=kept)
    changed = True
    while changed:
        more = {p[0] for p in rows if len(p) > 3 and p[3] in delete and p[0] not in delete and 'PROPER_NOUN' in p[2]
                and p[0] not in KEEP_NAMES and p[0] not in KEEP_WORDS and int(p[1]) < 12}
        n['forms of deleted names'] += len(more)
        delete |= more
        changed = bool(more)
    present = {p[0] for p in rows}
    out = []
    for p in rows:
        if p[0] in delete:
            n['deleted'] += 1
            continue
        if p[0] in other:
            p[2] = 'OTHER'
            n['other'] += 1
        elif p[0] in retag:
            p[2] = ','.join(sorted(set(p[2].split(',')) | {'PROPER_NOUN'}, key=ORDER.index))
            n['retagged'] += 1
        if len(p) > 3 and p[3] in delete:
            del p[3]
            n['links removed'] += 1
        out.append('\t'.join(p))
    left = {p.split('\t')[0].lower() for p in out}
    gone = {w.lower() for w in delete & present} - left
    pairs = open(BIGRAM, encoding='utf-8', newline='').read().split('\n')
    clean = [l for l in pairs if not l or not {w.lower() for w in l.split('\t')[:2]} & gone]
    n['word pairs removed'] = len(pairs) - len(clean)
    print(len(rows), '->', len(out), dict(n))
    open('scratchpad/d611_deleted.txt', 'w', encoding='utf-8', newline='\n').write('\n'.join(sorted(delete & present)) + '\n')
    if '--apply' in sys.argv:
        open(DICT, 'w', encoding='utf-8', newline='').write('\n'.join(out) + '\n')
        open(BIGRAM, 'w', encoding='utf-8', newline='').write('\n'.join(clean))


if __name__ == "__main__":
    main()
