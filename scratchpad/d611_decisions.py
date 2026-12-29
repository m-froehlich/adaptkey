# D-611 phase gate: proposes one decision per plain NOUN row, from the census classes and the lists read by hand on 2026-12-29.
# Usage: d611_decisions.py <census tsv> <output tsv>. Proposal only, changes no dictionary.
import collections, re, sys

W = lambda s: set(s.split())

# Real nouns among the rows without lexicon evidence.
KEEP_ENDING = re.compile(r'(ung|ungen|keit|keiten|heit|heiten|tum|tums|schaft|schaften|ismus|thek|theken|theorie|haus|straße|reihe|zeit|raum|werk|basis|system|recht|feldzug|vertrag|schrift|formel|krieg|kriege|krise|prozess|prinzip|gericht|gerichte|ausgabe|plan|bau|bahn|karte|verkehr|stoff|stätte|punkt|ort|fläche|flächen|säure|gruppe|lage|wahl|welle|lampen|umfang|kirche|kapelle|konvent|landtag|strecke|quelle|analyse|synthese|kette|ketten|gewinn|akt|spalt|wert|tag)$')
KEEP_UNPROVEN = W('Konvent Konvents Kontingent Kontingente Kontingenten Synchronisation Kondensation Iodid Polymerisation Mönchtum Grablege Sonar Kotangens Fermentation Filesharing Syllogistik '
    'Pseudocode Endosperm Kapitälchen Tubulin Theropoden Triplett Polyvinylchlorid Polystyrol Pseudogene Datendurchsatz Lokalisation Institutionalisierung Permittivität Mittelpaläolithikum Hybridisierung '
    'Neurobiologie Cyanid Replikanten Polyphenole Anticodon Antithrombin Empiristen Zugewinn Kaliumiodid Endosymbiose Mischer Mohshärte Prägnanz Turkvolk Antisymmetrie Räderuhr Halogenid Katecholamine '
    'Therapsiden Interferometrie Burschenschaftliche Hydroxylierung Sammelpunkt Erstling Dreiheit Zweiheit Lieferumfang Telomere Agraralkohol Rechtsakt Inkorporation Resublimation Verkünder Monarchisten '
    'Datasette Microservice Middleware Bootloader Käpt\'n Overlay Homebrew Filterung Orthonormalbasis Orthonormalsystem Raumladungszone Verfassungskonvent Kommandozeileninterpreter Kohlenstoffnanoröhren '
    'Wiederaufarbeitungsanlage Verdampfungsenthalpie Eisrandlage Basentriplett Zwölftontechnik Polynomialzeit Nukleotidsequenz Plattenepithel Erregerwicklung Dokumenttypdefinition Temperaturschichtung '
    'Exzenterwelle Pleuraspalt Mesophasen Elektroenergie Nervenendigungen Fader Crossfader Eisenbahnbau Alkoholdehydrogenase Personalprälatur Metastasierung Hauptapp Mennoniten Urstromtal '
    'Hochgeschwindigkeitsverkehr Aminogruppe Linearform Bilinearform Geoinformation Redoxpotential Permittivität Ausschüttungen Gewinnerzielung')
NOT_KEEP = W('Lintfort Baldung Montfort Morungen Niflungen Konbaung Galtung Greutungen Latum Equisetum Gemeindeveraenderungen Bernward Herrenhaus Wunderhorn Hohenschönhausen Okhla Coleridge Bort Mont Dorp Kleinsche Lenbachhaus Gleimhaus Stadhuis Zarentum Chartres Oberkassel Wingolfsbund')
# Fragments of foreign or German words that no one types on their own.
FRAGMENT = re.compile(r'(ungs|heits|keits|schafts|ions|täts)$')
FRAGMENT_KEEP = W('Aufschwungs Ursprungs Workstations Missions Sprungs Umschwungs Informations Traditions Regulations Organisations Innovations Installations Navigations Operations Stations Unions Champions Religions Reaktions Ambitions')
# Genitives and plurals that only look like the first part of a compound, and English plurals.
FRAGMENT_KEEP |= W('Fußballstadions Olympiastadions Leichtathletikstadions Waldstadions Kations Anions Prions Fermions Ganglions Virions Wirtschaftsaufschwungs Fallschirmsprungs Stimmungsumschwungs Dominions Zions Reflexions '
    'Connections Acquisitions Relations Emissions Telecommunications Corporations Editions Exceptions Institutions Oxidations Meditations Generations')
FRAGMENT_KEEP -= W('Informations Traditions Regulations Organisations Innovations Installations Navigations Reaktions')
FRAGMENT_MORE = W('Einheits Elektro Farb Vorder Wohn Münz Hochgeschwindigkeits Kolonial Polit Paläo Krypto Tschecho Techn Finanz')

# Names among the rows proven only by a compound split.
NAME_COMPOUND = W('Barbarossa Feuerbach Spielberg Blankenburg Herrhausen Mauthausen Eichmann Tischendorf Telemann Westerland Hellersdorf Großpolen Hermannstadt Grünewald Hardenberg Schulenburg Marienburg Bachmann Altenburger '
    'Ravensberg Eisenstein Wilhelmshöhe Badenweiler Leopoldshöhe Feldberg Partenkirchen Karlsbader Eilenriede Dürrenberg Puttgarden Gleiwitz Bellotto Greenberg Schauenburg Ehenfeld Telefunken Ravensburger Rumsfeld Heringsdorf '
    'Klarsfeld Tennenlohe Münchhausen Unterbach Schöneiche Lebensborn Frauenburg Schwarzburg Scheidemann Herrenhausen Unterweser Scharnhorst Halberstädter Herzlake Friedrichsfelde EuroVelo Sonnenstein Nymphenburg Karlshagen '
    'Oberspreewald Altendorf Goldbach Bergisch Blumenthal Beaufort Morales Neidenburg Erstfeld Rotenburger Obersalzberg EuroCity Straßmann Pesterwitz Mahlsdorf Piccolomini Brunfels Wendland Klausenburg Osterath Freienbach Russells '
    'Wiesdorf Wichmann Coupland Schaumburger Vogelsberg Schauenburger Aschendorf Lichtburg Liederbach Aristide Hirschfeld Waldburg Stammheim Eggenberg MediaWiki Mannesmann Waldstein Hammerstein Löwenthal Discours Schönborn '
    'Chapelle Bernhausen Feldkirchen Clausthal Regenstein Finalis Bremgarten Welsbach Abendroth Salzborn Rochelle Buttenheim Wieslocher Fürstenfeld Kahnweiler Mattheuer Zinnemann Traugott Straßberg Brinkmann Rubinstein Weißeritz '
    'Hallstein Westermann Rheinhausen Friedeburg Henneberg Rothenburger Karlshorst Ehrenburg Heiligenberg Hufeland Ammerland Eulenburg Holzhausen Schönhausen Steinbeck Großkirchen Hochdorf Wartenburg Blasewitz Nordholz Flechtheim '
    'Wartenberg Friedenstein Mariendorf Freistädter Mutterstadt Blauzahn Goldmann Sondershäuser Langenberg Ratzeburger Sonderburg Dornburg Kohnstein Erbenheim Engelberg Oberkasseler Oberwald Donnersberg Blankenstein Weißenstein '
    'Steinburg Rübenberge Rabelais Harzburg Schierstein Rattenberg Finkenwerder Braunstein Ammendorf Hainburg Woodland Freudenstädter Kostheim Springsteen Blaurock Wiesenburg Moschendorf Neuenkirchen Overlord Weizmann Rabenstein '
    'Breitenfeld Gusenbauer Falkland Stardust Storting Langenstein Rudelsburg Meistermann Bischofswiesen Hagenwerder Rheindorf Grafenrheinfeld Schauburg Rummelsburg Eurostar Hundertwasser Pressburger Neidhart Wallburg Rüdersdorf '
    'HafenCity Clausewitz Dürrnberg Fischland Kronstädter Unterspreewald Sporting Degenfeld Bettringen Blankenburger Hainsberg Aschersleber Marienfelde Siegburger Frankenthaler Gottwald Denkendorf Bodenstein Feldmann Monowitz '
    'Engelmann Wendelstein Witzleben Hermannstädter Steinfeld Königsborn Weisweiler Wettstein Grasleben Theophil Kuhlmann Barkhausen Wollweber Weismann Beckstein Niedernhausen Fischhausen Stargate Beilstein Hartheim Königsfeld '
    'Blankenberg Heilsberg Schwarzburger Michelsberg Kleefeld Baumberg Rechenberg Käsemann Johannstadt Schönburg Mathildenhöhe Nettesheim Thorwald Bittenfeld Sternheim Finnmark Grünwald Altenstein Heckmann Albrechtsburg Heimburg '
    'Spiegelberg Seligenthal Löwenberg Gastmann Meinberg Straßdorf Krauthammer Blankenfelde Langenargen Langenbeck Grundmann Echterdingen Eichenberg Woltersdorf Neuenburger Rammstein Esterwegen Ernstthal Unterliederbach Wilhelmsthal '
    'Liestaler Windheim Odenkirchen Korngold Winterbach Kerberos Mediasch Kriegshaber Buchhorst Neuenhagen Wilhelmstein Bernburger Lispenhausen Burgholzhausen Bockwitz Thalberg Reichenstein Marienthal Wolfhart Wertheimer Neuenheim '
    'Sennestadt Gottlieben Birkenwerder Dinkelberg Saalburg Visions Schönfeld Kranichstein Weißenborn Wallerstein Königswiesen Wellhausen Gustavsburg Schwanthaler Josefstädter Osterstein Wiesenthal Eichholz Bargfeld Logitech '
    'Rastenburg Asseburg Handschuhsheim Leinefelde Gerstenberg Hochfeld Hagelberg Nordfeld Hardenburg Sondernheim Stiftberg Reinmars Astroland Telegram Kaufland Achenbach Rossmann Oberstein Riefenstahl Dürrenmatt Madeleine Modersohn '
    'Liebknecht PlayStation Petrograd Michelle Grandmaster Snapshot Enterprise Productions Universal Highland Imperial Trinitatis Rheinmetall Leberecht Volkswagenwerk Schilderswijk Bilderberg Numeris PlotArea TimeAxis DateFormat')
NAME_COMPOUND -= W('Snapshot Lebensborn Rheinmetall Schilderswijk Trinitatis')

# Rows with noun evidence whose name reading is by far the more common one, or that are English or Latin residue.
NAME_BOTH = W('Jean Oscar Lee Bands Horst Microsoft Linux Wikipedia Grimm Picasso Dietrich Schiller Michel Eva Benjamin Newton Pascal Napoleons Walther Strauß Einstein Gallen Hagen Reuter BMW Roma Boston Celsius Engels Ur Charlotte '
    'Wagners Auguste NRW Hesse Posen Roth Benz Berner Iwan Genua Gauß Lufthansa Bob Jersey Homburg Moses Bayer Manchester Händel Dan Axel Popper Bachs Brockhaus Pythagoras Jobs Manhattan Rügen Willi Stuart Ries Wolfram Duden '
    'Fourier Tibet Hegels Beck Schillers Schütz Thor Ada Hertz Kai Medina Rex Thorn Peer Hamm Bart Schulze Havanna Friedrichstadt Webers Gates Range Olympia Bordeaux Diesel Doppler Oscars Jonathan Ken Schlegel Emscher Vogt '
    'Wendel Erika Mari Fidschi Steins Picassos Ellen Seidel Rosenberg Porto Banat Dirk Orion Reuters Köhler Huber Kaplan Hitchcocks Brühl Lippen Meier Adobe Split Facebook Alabama Assam Tauber Madison Progress Smyrna Ceres Gloria '
    'Italia Lot Anhalts Herkules Schalke Artemis Bloch Rubens Valencia Marina Waterloo Grünberg Baal Esther Händels Faber Dionysos Kramer Seth Este Kate Lutz Kohls Strasser Minna Ganymed Tesla Kochs Edo Fine Namur Bergmann Pechstein '
    'Aurora Memphis Amazon Fassbinder Viola Buschs Köppen Böhme Krüger Franke Schindlers Krause Devon Braunsberg Asch Lenz Stevens Nebukadnezar Krupp Madeira Berners Aalen Hunt Franziska Walthers Grimms Attika Milan Samos Galiläa '
    'Radom Poppers Luke Quentin Ceylon Kerner Bobby Angel Renner Noah Lux Wolfs Thun Babel Delaware Brandes Málaga Schott Fichtes Hesses Tommy Nestor Auerbach Spitzbergen Kola Mans Perseus Webern Altenberg Loren Wake Metropolis '
    'Bertram Blomberg Brauns Biermann Anke Acre Ackermann Microsofts Weinstein Hohenstein Klees Karen Cäsar Molly Vanessa Cheyenne Wade Augusti Stresemann Steinberg Merlin Katz Lees Hartung Ulster Runge Waal Schober Roths Rohrbach '
    'Evas Balls Donna Ernsts Curaçao Aland Hausmann Eris Riedel Boots Tournai Alzheimer Zossen Ascher Hübner Pike Wolfe Flick Dietrichs Mara Engern Safari Passauer Cthulhu Adelung Wedel Thors Halles Zaire Kirchdorf Sonnenberg '
    'Mühlbach Goldstein Ebersberg Ubuntu Löffler Toto Wagenknecht Stuarts Lore Hermanns Eisfeld Heuberg Ypern Galgenberg Wikibooks Wolfes Frauenberg Ehrenberg Lek Adonis Unruh Eisenberg Friese Sütterlin Alf Amber Bergs Kopp '
    'Weißwasser Messner Dole Bühl Annas Silberberg Maris Hagens Acres Riad Clementine Wartberg Wolfsberg Marks Hugos Kretschmer Oybin Becks Amis Mühlenberg Sandberg Wimmer Mahr Gorleben Lulu Harms Rosenfeld Dagestan Pages Alameda '
    'Stradivari Tappert Praia Nanking Omaha Wolframs Bougainville Rosas Bette Browning Sievert Harm Bohlen Manhattans Niederrad Limerick Hinkel Wurzen Harder Walds Krupps Sikorsky Waiblinger Mumm Fuchsberg Zimmermanns Jasmin Springers '
    'Christin Quickborn Sucre Beaune Fock Waller Wichita Halls Bartels Seeberg Stöcker Knopp Geigers Fiedler Hofen Pietsch Sofer Vans Rieder Kandel Kiki Hornung Hanses Hänsen Henrys Leipzigern Thüringern Benjamins Bobs Betts Dirken '
    'Hubers Meiers Dillen Marinas Kramers Bergmanns Amazons Altenberge Vanessas Merlins Krämers Hübners Dinos Asse Watts Kunkel Mannheims Facebooks Arnis Range Reck Popper Bambi')
NAME_BOTH -= W('Bart Jobs Strauß Posen Angel Renner Kaplan Schober Waller Viola Flick Boots Jasmin Mumm Marks Lore Safari Unruh Pages Split Bands Celsius Sievert Diesel Doppler Bordeaux Range Progress Safari Galle Lippen Wedel Lenz Asse Arnis Dinos Range Babel Alzheimer Limerick Duden Harm Acre Bambi Merlin Merlins Franke Metropolis Boots Reck Adonis Löffler Wolfs Vogt Bette Kochs Walds')
STRAY = W('Western Green Non Bridge Out Football No Off Back Sure Company Cross Gran Grant Champions Ion Country Gray More Food Body Stack Trust Wood Studies Motion Access Term Memory Woods Regulation Lost Ports Popular Thing Things Tell '
    'Mass Strike Late Future Upper Survey Fellow Count Want Than Senate Defense Offense Mall Trial Blood Eagle Same Pope Appeal Won Gone Pair Flat Fight Fights Selection Fortune Piece Nut Dust Tight Walls Terms Runs Pick Performances '
    'Past Logical Innovations Regulations Revolutions Navigations Installations Editions Handling Trouble Driven Tells Rains Foods Spaces Aware Reverse Down Wants Drops Switches Types Classes Traditions Futures Balances Attempts '
    'Investigation Organisations Religions Summer Summers Illustration Rain Bear Crow Strange Stranges Escape Military Safety Guardian Guardians Pilgrim Automotive Movies Greens Germans Butterfly Pirates Pirate Missile Shire Prison '
    'Habit Nurse Palisades Orchestra Empires Eagles Rangers Expert Happens Put Beach Shanty Dames Elimination Manor Dominion Annihilation Reconstruction Emulation Ranch Yards Tide Lander Skull Skulls Peaks Volume Bears Rovers Hands '
    'Aprile Corvus Musculus Prunus Vaccinium Allium Abies Ficus Mammalia Acta Vena Memoria Navajo Connection Connections Desertion Punch Zions Acquisitions Exceptions Institutions Editions Revolutions Simbel Kon Tate Ana Lei Gundermann Aton Monet Orleans Versailles Harley Bavaria Sharon Bonnet Serge '
    'Walker Walkers Nissan Pepsin Messerschmitt Bellini Bellinis Esch Belvedere Cessna Blackberry Nickelodeon Fiber Donkey Mention Networking Refugees Refugee')
STRAY -= W('Pepsin Illustration Desertion Football Strike Volume Shanty Orchestra Same Stack Trial Motion Mall Emulation Elimination Annihilation Connection Punch Term Gran')
# German nouns after all; a test found "Off".
STRAY -= W('Western Off Ion Regulation Ranch Theogonie Lander Ficus Handling Habit Walls Drops Terms Yards')
PLACE_LIKE = W('Ardennen Vorderösterreich Holodomor Pierres')

NAME_KEEP = W('Nobelpreises Nobelpreise Blutsonntag Sachsenspiegel Polarstern Königinnenkammer Reichskristallnacht Bernsteinzimmer Julirevolution Europarats Nobelpreis Europarat Europarates Seidenstraße Hanse Rennen Talken Stech Uto Commonwealth Renn Quick Tours')


# First parts of compounds: typed as in "Rettungs- und Notdienst", so they stay known but should never be a silent target.
FRAGMENT_MORE |= W('Arbeits Geburts Bibliotheks Schifffahrts Seeschifffahrts Garnisons Zukunfts Weihnachts Wehrmachts Reflexions')
# Invented plurals and the rows named by the user on 2026-12-29.
DROP = W('Speeden Reuen Sadismuse Glasnosten Fitnessen Pathose Fernosten Nahosten Umgebungslüften Drucklüften Atemlüften Mitschulden Lachgasen Krimkriegen Koreakriegen Vietnamkriegen Bodennähen Küstennähen Morgenposten Wegfällen')
# Approved as nouns in the round of D-610: names of inhabitants, abbreviations and short forms.
APPROVED = W('Chr Nr Dr Jh Hrsg Okt Aug Nov Sep Feb Bsp Str Tel Kgl Plz Akk Moin Hey Yo Lol Meins Öfteren Jehovas Mariä Humanes Zoologischer Humane '
    'Mindener Versailler Teutoburger Herrnhuter Herforder Kreisauer Mecklenburger Nördlinger Kaliningrader Detmolder Eisenacher Arnsberger Holsteiner Mössinger Recklinghäuser Moabiter Moabiterin Groninger Pillnitzer '
    'Leidener Worpsweder Jülicher Darßer Meerbuscher Rheinsberger Dillinger Swinemünder Neustadter Meininger Finsterwalder Eberswalder Altenburger Karlsbader Ravensburger Halberstädter Rotenburger Schaumburger Schauenburger '
    'Wieslocher Rothenburger Freistädter Sondershäuser Ratzeburger Oberkasseler Freudenstädter Pressburger Kronstädter Blankenburger Aschersleber Siegburger Frankenthaler Hermannstädter Schwarzburger Neuenburger Liestaler '
    'Bernburger Wertheimer Josefstädter Berner Passauer Waiblinger Mansfelder Odenwälder Leipzigern Thüringern')
ADJECTIVE = re.compile(r'(isch|ische|ischen|isches|ischer|sche|schen)$')


def decide(p):
    w, cls = p[0], p[5]
    letters = re.sub(r'[^A-Za-zÄÖÜäöü]', '', w)
    if w == 'Vorhinein':
        return 'FIX', 'only in "im Vorhinein", so OTHER'
    if w in DROP:
        return 'DROP', 'invented plural'
    if cls == 'LOWER' or w in APPROVED:
        return 'KEEP', ''
    if (FRAGMENT.search(w) and w not in FRAGMENT_KEEP and cls in ('NOUN', 'UNPROVEN') and 'SUB' not in p[7]) or w in FRAGMENT_MORE:
        return 'RETAG', 'first part of a compound'
    if len(letters) >= 2 and letters.isupper() and len(w) <= 6:
        return 'KEEP', 'abbreviation'
    if cls == 'NAME':
        return ('KEEP', '') if w in NAME_KEEP else ('RETAG', 'name in lexicon')
    if cls == 'UNPROVEN':
        if w in KEEP_UNPROVEN or ADJECTIVE.search(w) or KEEP_ENDING.search(w) and w not in NOT_KEEP and not p[6]:
            return 'KEEP', 'read'
        return 'RETAG', 'no evidence'
    if cls == 'COMPOUND':
        return ('RETAG', 'name as false compound') if w in NAME_COMPOUND else ('KEEP', '')
    if cls == 'BOTH' and w in NAME_BOTH:
        return 'RETAG', 'mostly a name'
    if w in STRAY or w in PLACE_LIKE or w in W('Olmütz Aiden Wu Vox Helios After Commerzbank Jungfraujoch'):
        return 'RETAG', 'foreign word or name'
    return 'KEEP', ''


def main():
    rows = [l.rstrip('\n').split('\t') for l in open(sys.argv[1], encoding='utf-8')]
    bands = ('<12', '12-49', '50-99', '100-299', '>=300')
    n = collections.Counter()
    with open(sys.argv[2], 'w', encoding='utf-8', newline='\n') as f:
        for p in rows:
            d, why = decide(p)
            n[d + ' ' + (why if d != 'KEEP' else ''), p[4]] += 1
            f.write('\t'.join((d, why, *p[:6])) + '\n')
    for k in sorted({k[0] for k in n}):
        print(k.ljust(32), *(str(n[k, b]).rjust(7) for b in bands), str(sum(n[k, b] for b in bands)).rjust(8))


if __name__ == "__main__":
    main()
