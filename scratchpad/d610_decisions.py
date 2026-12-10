# -*- coding: utf-8 -*-
# D-610 decision tables (human-reviewed 2026-12-01, agent pre-review over the v3 census).
# Every set holds dict.tsv SURFACES (exact case). Rows not mentioned fall to their
# census-class default:
#   RETAG-cand / RETAG-of-name / SUSPECT-nonalpha        -> add PROPER_NOUN
#   SUSPECT-en < 50                                      -> add PROPER_NOUN (documented residue:
#                                                           the EN long tail stays, chip-only)
#   SUSPECT-en >= 50                                     -> KEEP_EN / DROP_EN below, else PROPER_NOUN
#   DEMONYM-cand                                         -> KEEP_DEMONYM, else PROPER_NOUN
#   ART-roman                                            -> DROP_ROMAN, else PROPER_NOUN
#   ART-en-plural / ART-en-gerund / ART-en-attach        -> explicit DROP sets, else PROPER_NOUN
#   ART-truncated                                        -> explicit per-row map, else PROPER_NOUN
#   LOWER-dupfold                                        -> DROP (fold duplicates)
#   LOWER-review                                         -> morphology rules (d610_apply.py):
#                                                           ADJECTIVE/VERB tag fix, shield rename,
#                                                           EN-fold drop, lemma-link fragment drop, else OTHER

# --- rows that stay plain NOUN (proven real German usage the shield missed) -----------------
KEEP = {
    # real German words blocked by shield gaps (Umkehrung/Unschärfe class)
    'Risiken', 'Innern', 'Betracht', 'Bestehens', 'Öfteren', 'Umbauten', 'Konvent',
    'Orthodoxie', 'Dekanat', 'Kirchentag', 'Hoftag', 'Bauform', 'Bauformen',
    'Veranstaltungsort', 'Nordmazedonien', 'Westjordanland', 'Urstromtal', 'Kennlinie',
    'Zugewinn', 'Unschärfe', 'Hochwässer', 'Syllogistik', 'Prägnanz', 'Konsumtion',
    'Interferometrie', 'Athletik', 'Neobiota', 'Zentrosomen', 'Mischna', 'Braunerde',
    'Polymerisation', 'Fermentation', 'Synchronisation', 'Elektro', 'Rechtsakt',
    'Multiplex', 'Sojus', 'Hanse', 'Photo', 'Turbo', 'Style', 'Contra', 'Online',
    'He', 'ÖPNV', 'BIP',
    # calendar/fixed genitives and German abbreviations with everyday use
    'Chr', 'Jesu', 'Christi', 'Mariä', 'Jehovas', 'Mrd', 'Aug', 'Okt', 'Tel', 'Mk', 'Sr',
    'Hbf', 'ZK', 'BK', 'DW', 'EZB', 'IWF', 'THW', 'GEMA', 'BGH', 'IHK', 'SGB', 'UKW', 'EWG',
    'FFH', 'SBZ', 'NKWD', 'KPdSU', 'VEB', 'SWR', 'SFB', 'RB', 'DW',
    # German party/inst abbreviations typed constantly (correction targets today)
    'CDU', 'CSU', 'FDP', 'SPD', 'SED', 'KPD', 'NS', 'USPD', 'SPÖ', 'ÖVP', 'FPÖ', 'ÖDP',
    'NRW', 'DP', 'FCK', 'VfB', 'DFB', 'ZDF', 'ARD', 'DIN', 'BGB', 'StGB', 'KI',
    'Pkw', 'Kfz', 'Lkw', 'MHz', 'GHz', 'HCl', 'NaCl', 'DEU', 'COST',
    # demonyms / adjectival-noun forms over geographic names (Einwohnerbezeichnungen)
    'Warschauer', 'Warschauers', 'Warschauern', 'Kiewer', 'Rigaer', 'Krakauer',
    'Breslauer', 'Allgäuer', 'Straßburger', 'Bayreuther', 'Kasseler', 'Löwener',
    'Coburger', 'Leidener', 'Usedomer', 'Shanghaier', 'Petersburger', 'Sylter',
    'Mindener', 'Schleswiger', 'Mecklenburger', 'Lüneburger', 'Konstanzer',
    'Württemberger', 'Fuldaer', 'Neustadter', 'Holsteiner', 'Flensburger',
    'Prenzlauer', 'Versailler', 'Teutoburger', 'Kanarischen', 'Stettiner',
    'Königsberger', 'Zwickauer', 'Herforder', 'Görlitzer', 'Einkeimblättrigen',
    'Alamannen', 'Burgunden', 'Wittelsbacher', 'Mennoniten', 'Herrnhuter',
    'Kaschauer', 'Budaer', 'Uracher', 'Maxglaner', 'Worpsweder', 'Rheinsberger',
    'Meerbuscher', 'Detmolder', 'Eisenacher', 'Arnsberger', 'Darßer',
}

# --- EN-corpus noise, freq >= 50, removed outright ------------------------------------------
DROP_EN = {
    'The', 'New', 'University', 'World', 'Science', 'American', 'Fiction', 'Society',
    'River', 'School', 'Open', 'Red', 'Act', 'High', 'British', 'State', 'Special',
    'Group', 'Music', 'Black', 'Association', 'North', 'Public', 'Academy', 'White',
    'Church', 'South', 'Street', 'Bay', 'Force', 'Time', 'One', 'Line', 'Big',
    'Olympics', 'Sciences', 'Blue', 'Life', 'You', 'Day', 'Ray', 'Source', 'Be',
    'Research', 'Great', 'European', 'Records', 'Data', 'Mount', 'Brown', 'Hill',
    'Sun', 'Old', 'Office', 'Council', 'Point', 'Free', 'Young', 'Technology', 'Book',
    'Love', 'Hop', 'East', 'Board', 'America', 'Project', 'Wave', 'Library', 'Long',
    'Night', 'Globe', 'Theatre', 'Stone', 'History', 'Network', 'Pot', 'Fox', 'Navy',
    'Chief', 'Gallery', 'Complex', 'Place', 'Area', 'Rights', 'Civil', 'Valley',
    'Square', 'Town', 'Control', 'Law', 'Exchange', 'Hard', 'Dark', 'Death',
    'Development', 'Jane', 'California', 'Sea', 'Common', 'Class', 'Memorial',
    'People', 'Visual', 'Building', 'Electric', 'Down', 'File', 'Road', 'Federal',
    'Africa', 'Pictures', 'Can', 'Railway', 'Committee', 'Canal', 'Wide',
    'Miles', 'Flag', 'Language', 'Energy', 'Wars', 'Congress', 'Commission',
    'Secession', 'Women', 'Brothers', 'Mountain', 'Indian', 'Palace', 'Interpreter',
    'Labour', 'Captain', 'Fame', 'District', 'Century', 'Age', 'Capital', 'Dance',
    'Contest', 'Head', 'Field', 'Castle', 'Layer', 'Pacific', 'Independent', 'Next',
    'Mercury', 'Hot', 'Freedom', 'African', 'Collection', 'Rail', 'Natural',
    'Industrial', 'Key', 'Two', 'Cathedral', 'Northern', 'Word', 'Pearl', 'Authority',
    'Government', 'Convention', 'Peace', 'Lane', 'Command', 'Object', 'Dead', 'Moon',
    'Case', 'Federation', 'Electronic', 'Channel', 'Core', 'Protocol', 'Earth',
    'Coast', 'Monk', 'Woman', 'Explorer', 'Second', 'Plains', 'Native', 'Node',
    'Wright', 'Andy', 'Side', 'Sing', 'Daily', 'Grace', 'Intelligence', 'Program',
    'Grass', 'Play', 'India', 'Sky', 'Supreme', 'Jenny', 'Three', 'Dawn', 'Car',
    'Deep', 'Colors', 'Runner', 'Medical', 'Canadian', 'Economy', 'Plug', 'Mill',
    'Theory', 'Family', 'Forest', 'Baker', 'Middle', 'Now', 'License', 'Conference',
    'Good', 'Way', 'Four', 'Virtual', 'Machine', 'Historic', 'What', 'Belle',
    'Laboratory', 'Assembly', 'Get', 'Abbey', 'Education', 'Part', 'Village', 'Medal',
    'Know', 'Camera', 'Full', 'Swiss', 'President', 'Singer', 'Arab', 'Girl',
    'Children', 'Large', 'Circle', 'Justice', 'Watch', 'Silver', 'Study', 'Dictionary',
    'Magic', 'Site', 'Director', 'Salt', 'Sons', 'Six', 'Water', 'Organization',
    'Gothic', 'Short', 'Folk', 'Liberty', 'Market', 'Five', 'Oil', 'Brake', 'Picture',
    'Number', 'Stream', 'Card', 'Asia', 'Computing', 'Knight', 'Financial', 'Temple',
    'Small', 'Banking', 'Cinema', 'Doctor', 'Heart', 'Table', 'Executive', 'Carbon',
    'Cat', 'Local', 'Harbor', 'Message', 'Edge', 'Movement', 'Mind', 'God', 'Fields',
    'Lion', 'Window', 'Democratic', 'Snowy', 'Reader', 'Territory', 'There', 'Hope',
    'Nous', 'Competitiveness', 'Race', 'Blade', 'Change', 'Soft', 'Reality', 'Add',
    'Guild', 'Dragon', 'Stop', 'Iron', 'Application', 'Step', 'Drain', 'Room',
    'Political', 'Prize', 'Policy', 'Make', 'Reverse', 'Switches', 'Commander',
    'Heavy', 'Record', 'Greater', 'Mayor', 'Communications', 'Portable', 'Inline',
    'Communication', 'Circuit', 'Culture', 'Tree', 'Environment', 'Hare', 'Steel',
    'Census', 'Mrs', 'Grey', 'Imp', 'Professional', 'Sweet', 'Artists', 'Scottish',
    'Happy', 'Living', 'Pay', 'Republic', 'Direct', 'Mick', 'Kiss', 'Gap', 'Foreign',
    'Brother', 'Early', 'Coat', 'Friends', 'Defence', 'Spirit', 'Duck', 'Pound',
    'Civilization', 'Subway', 'Chemical', 'Battle', 'Guard', 'Yellow', 'Multiple',
    'Slot', 'Bloom', 'Money', 'Track', 'Velvet', 'Work', 'When', 'Heritage', 'Dream',
    'Economic', 'Venture', 'Aviation', 'Shot', 'Welsh', 'Pattern', 'They', 'French',
    'Colonel', 'Trail', 'Letters', 'Creative', 'Focus', 'Bird', 'Screening',
    'Dungeons', 'Very', 'Clay', 'Ridge', 'Cemetery', 'Finite', 'Take', 'Years',
    'Mile', 'Root', 'Parliament', 'Kill', 'Foot', 'Novel', 'Child', 'Instant',
    'Nuclear', 'Lesser', 'Municipal', 'Matter', 'Twin', 'Rice', 'Prayer', 'Historical',
    'Architecture', 'Input', 'Rhythm', 'Sampler', 'Nine', 'Flying', 'Choice',
    'Remote', 'Flight', 'Jump', 'Eastern', 'Concert', 'Encyclopaedia', 'Fact',
    'Heap', 'Bet', 'Applied', 'Ground', 'Christmas', 'Chapel', 'Cold', 'Demand',
    'Under', 'Notes', 'Fly', 'Cities', 'Round', 'She', 'Naval', 'Scientific',
    'Resource', 'Areas', 'Wing', 'Joy', 'Industry', 'Holiday', 'Against', 'Sunset',
    'Snow', 'Reef', 'Come', 'Works', 'Here', 'Face', 'Eye', 'Poor', 'Hood',
    'Repeater', 'Monks', 'Vest', 'Never', 'Protection', 'Turn', 'Deep', 'Colors',
    'Second', 'Boards', 'Boys', 'Industries', 'Fields', 'Painting', 'Letters',
    'Nations', 'States', 'Questions', 'Requests', 'Comments', 'Scientists',
    'Weights', 'Creatures', 'Riders', 'Inns', 'Wans', 'Samoas', 'Meadows',
    # high-freq EN tokens that are pure corpus leakage in a German lexicon
    'We',
}

# --- SUSPECT-en >= 50 that STAY plain NOUN (real German usage, abbreviation-shaped) ----------
KEEP_EN = {
    'US', 'St', 'AG', 'Nr', 'LG', 'OH', 'SPD', 'FC', 'HD', 'KP', 'HDL', 'PC', 'IBM',
    'Dr', 'DB', 'IT', 'HSV', 'GG', 'Jh', 'MS', 'Sep', 'SI', 'Via', 'SV', 'MW', 'PS',
    'CH', 'UV', 'EEG', 'WM', 'ORF', 'MfS', 'NT', 'PAL', 'SIM', 'GPS', 'RAM', 'PDF',
    'VHS', 'BIOS', 'DVB', 'AC', 'FM', 'BDSM', 'BP', 'PET', 'EKD', 'GPL', 'USD', 'HIV',
    'SD', 'ISDN', 'NDR', 'KDE', 'DNS', 'EBM', 'AMD', 'IEEE', 'CAD', 'RTL', 'WLAN',
    'FAZ', 'CSS', 'RAF', 'LSD', 'LP', 'IPA', 'UTC', 'VR', 'WDR', 'TM', 'PVC', 'LAN',
    'GB', 'FDJ', 'EUR', 'PL', 'PCI', 'ASCII', 'XP', 'UML', 'NPD', 'MV', 'SECAM',
    'IDE', 'NMR', 'DSL', 'STS', 'MRT', 'API', 'SBB', 'DMS', 'LED', 'DLR', 'SQL',
    'MC', 'MPEG', 'OSI', 'TCP', 'GUI', 'RIAS', 'NVA', 'SPS', 'AEG', 'BMI', 'Bsp',
    'KGB', 'HVV', 'APO', 'ICQ', 'WP', 'EKG', 'FH', 'NSG', 'URL', 'SSH', 'DHCP',
    'ESC', 'TB', 'RSS', 'PV', 'LGPL', 'UTF', 'SW', 'ERP', 'Bd', 'MDR', 'ADSL',
    'IRC', 'SARS', 'SK', 'Hg', 'Cu', 'Cl', 'Fe', 'HK', 'DK', 'EE', 'TG', 'NB',
    'DAF', 'RPM', 'VHDL', 'MOSFET', 'NADH', 'BSE', 'DEFA', 'PCR', 'Sonar', 'OT',
    'KV', 'SC', 'CP', 'Hz', 'AA', 'ATP', 'SG', 'MP', 'FU', 'Bio', 'Proto', 'Trans',
    'CDs', 'VfL', 'PDS', 'SA', 'COA', 'ZF', 'CGS',
    'Lk', 'Cf', 'SZ', 'IE', 'NH', 'NN', 'PD', 'IR', 'Mi', 'HF', 'HU', 'UK', 'BV',
    'RM', 'AE', 'BG', 'BW', 'PCs', 'FAT', 'UMTS', 'GPRS', 'SP', 'BKA', 'AWO',
    'IAEO', 'KKL', 'KWG', 'StPO', 'NSU', 'DDP', 'DNVP', 'DVP', 'SL', 'Flash',
    'Str', 'Na', 'HM', 'Hi', 'Hey', 'OK', 'OMG', 'Lol', 'Nice', 'Mega', 'Yo', 'Jo',
    # multi-word-name fragments that German texts use (Saint-/San-class prefixes)
    'Saint', 'Sri', 'San', 'Sant', 'Santa', 'Monte', 'Mont', 'Casa', 'Porta',
    'Bene', 'Novi', 'Alta', 'Nueva',
}

# --- RETAG-cand >= 100 artifacts, removed outright -------------------------------------------
DROP_FRAGMENT = {
    'Stes', 'Newe', 'Newen', 'Worlde', 'Worlden', 'Roberte', 'Roberten', 'Maxe',
    'Maxen', 'Gottese', 'Gottesen', 'Onlinen', 'Americane', 'Americanen', 'Goethen',
    'Rheinen', 'MfSe', 'MfSen', 'Bildese', 'Bildesen', 'Utans', 'IPv', 'ImageSize',
    'Klade', 'Jes', 'BlueViolet',
}

# --- ART-roman: true numerals drop, acronym-shaped surfaces retag ----------------------------
DROP_ROMAN = {
    'II', 'III', 'IV', 'VI', 'VII', 'VIII', 'IX', 'XI', 'XII', 'XIII', 'XIV', 'XV',
    'XVI', 'XVII', 'XVIII', 'XIX', 'XX', 'XXI', 'XXII', 'XXIII', 'XXIV', 'XXV',
    'XXVI', 'XXVII', 'XXVIII', 'XXIX', 'XXX', 'LXX', 'MIV', 'MMIX', 'CIX', 'CCL',
    'MDC', 'CCL',
}

# --- ART-en-plural: pure-EN plurals drop, name genitives/plurals retag ----------------------
DROP_EN_PLURAL = {
    'Cooks', 'Grammys', 'Malis', 'Turks', 'Barracks', 'Paddles', 'Logistics', 'Tears',
    'Actors', 'Toms', 'Hispanics', 'Manufacturers', 'Democrats', 'Javas', 'Reprints',
    'Subdivisions', 'Mnemonics', 'Meadows', 'Dares', 'Proceedings', 'Bootlegs',
    'Bucks', 'Jews', 'Measures', 'Dissenters', 'Creatures', 'Straits', 'Critics',
    'Staples', 'Essentials', 'Leaks', 'Inns', 'Headquarters', 'Physics',
    'Publications', 'Wellingtons', 'Angolas', 'Alaskas',
}

# --- ART-en-gerund: EN gerunds drop, name lookalikes retag ----------------------------------
DROP_EN_GERUND = {
    'Setting', 'Evening', 'Fading', 'Marching', 'Routing', 'Melting',
    'Gerrymandering', 'Folding', 'Establishing', 'Spoofing', 'Anting', 'Couponing',
    'Selling', 'Publishing', 'Spanning', 'Breaking', 'Riding', 'Sharing',
    'Brainstorming',
}
KEEP_EN_GERUND = {'Severing'}

# --- ART-en-attach ---------------------------------------------------------------------------
DROP_EN_ATTACH = {
    'Slide', 'Chocolate', 'Game', 'Fire', 'Guise', 'Slope', 'Home', 'Cage', 'Plate',
    'Cube', 'Horse', 'Spade', 'Shape', 'Please', 'Cure', 'Paradise',
}

# --- ART-truncated: explicit per-row fate -----------------------------------------------------
TRUNCATED_DROP = {
    'Fernseh', 'Schul', 'Lehr', 'Method', 'Sach', 'Grenz', 'Schatt', 'Oster', 'Eich',
    'Rück', 'Hochschul', 'Barr', 'Quart', 'Kontroll', 'Gedenk', 'Kirch', 'Mühl',
    'Gall', 'Branch', 'Sammel', 'Miet', 'Baumwoll', 'Pfarr', 'Wester', 'Spiral',
    'Neuro', 'Wochenend', 'Arkadi', 'Letzt', 'Kart', 'Tulp', 'Fähr', 'Sperr',
    'Schärf', 'Tasch', 'Marg', 'Brau', 'Verderb', 'Peitsch', 'Lock', 'Mess',
    'Barrier', 'Institutio', 'Attack', 'Cove', 'Synod', 'Ballad', 'Hore', 'Pyramid',
    'Lehe', 'Administrative', 'Orang', 'Period', 'Institutio',
}
TRUNCATED_KEEP = {'Elektro', 'Rechtsakt'}
# everything else in ART-truncated (surnames/places/acronyms/foreign) -> PROPER_NOUN

# --- DEMONYM-cand that stay NOUN (genuine Einwohnerbezeichnungen), rest retag ----------------
KEEP_DEMONYM = {
    'Konstanzer', 'Württemberger', 'Warschauers', 'Warschauern', 'Warschauer',
    'Kiewer', 'Bayreuther', 'Holsteiner', 'Fuldaer', 'Straßburger', 'Flensburger',
    'Lüneburger', 'Krakauer', 'Kasseler', 'Löwener', 'Coburger', 'Leidener',
    'Breslauer', 'Usedomer', 'Shanghaier', 'Allgäuer', 'Petersburger', 'Rigaer',
    'Sylter', 'Mindener', 'Schleswiger', 'Mecklenburger', 'Neustadter',
}

# --- lowercase rows: keep surface (OTHER fix) instead of drop/particle rule ------------------
LOWER_KEEP_OTHER = {
    'ibn', 'ad', 'la', 'ey', 'dank', 'raus', 'stopp', 'font', 'az', 'za', 'iter',
    'ah', 'eh', 'kB', 'bpm', 'mSv', 'dBm', 'jpeg', 'gif', 'ppt', 'exe', 'eV',
    'dH', 'kg', 'km', 'mm', 'cm', 'kcal', 'kbit',
    # German/en-homographs with real German usage (the EN dictionary would eat them)
    'rot', 'plus', 'real', 'au', 'ai', 'cis', 'pi', 'gamma', 'delta', 'omega',
    'sigma', 'tau', 'alpha', 'beta', 'epsilon', 'zeta', 'eta', 'theta', 'iota',
    'kappa', 'lambda', 'mu', 'nu', 'xi', 'rho', 'phi', 'chi', 'psi', 'zig',
    'deutsches',
}
LOWER_DROP = {
    'dien', 'ni', 'ker', 'feu', 'janz', 'stat', 'or', 'around', 'former',
    'complexity', 'critically', 'cycle', 'exception', 'enum',
}
