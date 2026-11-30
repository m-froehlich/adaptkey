# D-586 Review-Liste — DE-Konfusables-Audit (M6, EN-D-573-Präzedenz)

Stand: 2026-11-29, `dictionaries/de/dict.tsv` (Post-M5/D-584/D-583), QWERTZ-Scan.

Stille-Klasse (Score >= 0.70 = AGGRESSIVEs autoApplyThreshold): 658 Paare, 630 verschiedene seltene Seiten.

Entscheidung je seltener Seite: **RAISE 523 · REMOVE 106 · EXEMPT (Blacklist) 1**.

Raise-Formel: `newFreq = max(altFreq, ceil(sichereFreq/75))` gegen den höchstfrequenzten stillen Partner → Ratio <= 75 → Score <= 0.695 < 0.70 (unter CAUTIOUS/MEDIUM/AGGRESSIVE; Bump <= 1,33 % des Rivalen). Quelle der Schwellen: `AutocorrectAggressiveness.kt` (D-353-Kalibrierung).

Namen-Linie (DE behält Eigennamen als Klasse — Anna/Karl/Berlin-Präzedenz): echte/plausibel getippte Namen (Ort, Fluss, Person, fiktiv) werden angehoben, egal wie obskur; entfernt werden nur EN-Wörter, fremde *Wörter* (keine Namen), archaische Schreibungen, Fragmente und gemintete *falsche* Verbformen.


## RAISE (Anhebungen)

| Oberfläche | alt | neu | Klasse | schlimmste Partner (Score→Wort(Freq)) |
|---|---|---|---|---|
| Ense | 28 | 212 | real proper noun (DE keeps names as a class) | 1.00→Ende(15847) |
| Mau | 19 | 143 | real proper noun (DE keeps names as a class) | 1.00→Mai(10694) |
| Kael | 13 | 76 | real proper noun (DE keeps names as a class) | 0.98→Karl(5676) |
| Karp | 15 | 76 | real proper noun (DE keeps names as a class) | 0.96→Karl(5676) |
| Plath | 9 | 67 | real proper noun (DE keeps names as a class) | 1.00→Platz(4976) |
| Sith | 10 | 61 | real proper noun (DE keeps names as a class) | 0.98→Sitz(4518) |
| Juno | 64 | 113 | real proper noun (DE keeps names as a class) | 0.78→Juni(8403) |
| Paros | 12 | 57 | real proper noun (DE keeps names as a class) | 0.94→Paris(4230) |
| Ned | 14 | 59 | real proper noun (DE keeps names as a class) | 0.92→New(4351) |
| Worf | 11 | 55 | real proper noun (DE keeps names as a class) | 0.95→Wort(4084) |
| Baz | 14 | 55 | real proper noun (DE keeps names as a class) | 0.91→Bau(4064) |
| Wyhl | 10 | 49 | real proper noun (DE keeps names as a class) | 0.95→Wahl(3671) |
| Nea | 21 | 59 | real proper noun (DE keeps names as a class) | 0.86→New(4351) |
| Basie | 9 | 38 | real proper noun (DE keeps names as a class) | 0.92→Basis(2788) |
| Hana | 14 | 43 | real proper noun (DE keeps names as a class) | 0.87→Hans(3208) |
| Jaguaren | 15 | 44 | real proper noun (DE keeps names as a class) | 0.87→Januaren(3243) |
| Jaguars | 15 | 44 | real proper noun (DE keeps names as a class) | 0.87→Januars(3243) |
| Jaguare | 15 | 44 | real proper noun (DE keeps names as a class) | 0.87→Januare(3243) |
| Rohan | 10 | 34 | real proper noun (DE keeps names as a class) | 0.89→Roman(2550) |
| Falk | 40 | 64 | real proper noun (DE keeps names as a class) | 0.77→Fall(4765) |
| Ronan | 11 | 34 | real proper noun (DE keeps names as a class) | 0.88→Roman(2550) |
| Thomae | 11 | 34 | real proper noun (DE keeps names as a class) | 0.88→Thomas(2536) |
| Aby | 8 | 29 | real proper noun (DE keeps names as a class) | 0.90→Abs(2149) |
| Marot | 12 | 32 | real proper noun (DE keeps names as a class) | 0.85→Markt(2343) |
| Caro | 16 | 33 | real proper noun (DE keeps names as a class) | 0.81→Carl(2443) |
| Junos | 23 | 40 | real proper noun (DE keeps names as a class) | 0.78→Junis(2983) |
| Davie | 9 | 24 | real proper noun (DE keeps names as a class) | 0.85→David(1796) |
| Marja | 20 | 35 | real proper noun (DE keeps names as a class) | 0.78→Maria(2608) |
| Maris | 20 | 35 | real proper noun (DE keeps names as a class) | 0.78→Maria(2608) |
| Charley | 8 | 22 | real proper noun (DE keeps names as a class) | 0.85→Charles(1620) |
| Birg | 14 | 28 | real proper noun (DE keeps names as a class) | 0.80→Burg(2051) |
| Janes | 9 | 22 | real proper noun (DE keeps names as a class) | 0.84→James(1635) |
| Brieg | 9 | 22 | real proper noun (DE keeps names as a class) | 0.83→Brief(1609) |
| Haden | 9 | 22 | real proper noun (DE keeps names as a class) | 0.83→Hafen(1602) |
| Menten | 9 | 21 | real proper noun (DE keeps names as a class) | 0.83→Mengen(1547) |
| Shen | 18 | 29 | real proper noun (DE keeps names as a class) | 0.77→Sten(2108) |
| Wyhlen | 10 | 20 | real proper noun (DE keeps names as a class) | 0.81→Wahlen(1490) |
| Bohn | 8 | 17 | real proper noun (DE keeps names as a class) | 0.82→Bonn(1271) |
| Louie | 8 | 17 | real proper noun (DE keeps names as a class) | 0.81→Louis(1259) |
| Farge | 10 | 19 | real proper noun (DE keeps names as a class) | 0.79→Farbe(1387) |
| Mao | 134 | 143 | real proper noun (DE keeps names as a class) | 0.70→Mai(10694) |
| Hansea | 9 | 16 | real proper noun (DE keeps names as a class) | 0.78→Hanses(1139) |
| Otte | 15 | 20 | real proper noun (DE keeps names as a class) | 0.74→Orte(1474) |
| Che | 105 | 109 | real proper noun (DE keeps names as a class) | 0.70→Chr(8163) |
| Aram | 8 | 11 | real proper noun (DE keeps names as a class) | 0.73→Adam(766) |
| Katte | 14 | 17 | real proper noun (DE keeps names as a class) | 0.72→Karte(1248) |
| Ogden | 14 | 16 | real proper noun (DE keeps names as a class) | 0.71→Orden(1175) |
| uns | 6000 | 9282 | deliberate D-583 register floor | 0.76→und(696104) |
| eins | 645 | 2285 | deliberate D-583 register floor | 0.90→eine(171332) |
| eig | 1000 | 1936 | deliberate D-583 register floor | 0.80→ein(145126) |
| et | 1279 | 1613 | deliberate D-583 register floor | 0.73→er(120975) |
| ey | 1000 | 1306 | deliberate D-583 register floor | 0.74→es(97898) |
| wa | 147 | 330 | deliberate D-583 register floor | 0.82→da(24713) |
| hab | 107 | 167 | deliberate D-583 register floor | 0.77→gab(12521) |
| def | 52 | 13390 | real word | 1.00→der(1004234) |
| det | 56 | 13390 | real word | 1.00→der(1004234) |
| wen | 77 | 3804 | real word | 1.00→den(285291) |
| res | 127 | 3388 | real word | 1.00→des(254026) |
| gu | 14 | 2589 | real word | 1.00→zu(194175) |
| wem | 86 | 2398 | real word | 1.00→dem(179833) |
| sine | 42 | 2285 | real word | 1.00→eine(171332); 1.00→sind(85912) |
| wich | 165 | 2123 | real word | 1.00→sich(159213) |
| wirf | 1 | 1106 | real word | 1.00→wird(82883) |
| wirr | 11 | 1106 | real word | 1.00→wird(82883) |
| over | 181 | 1199 | real word | 1.00→oder(89852) |
| werfen | 236 | 1252 | real word | 0.96→werden(93866) |
| fass | 138 | 826 | real word | 0.98→dass(61892) |
| eigen | 173 | 734 | real word | 0.93→einen(54983) |
| hafte | 1 | 378 | real word | 1.00→hatte(28290); 0.90→harte(271) |
| hegen | 13 | 301 | real word | 1.00→gegen(22565) |
| Zelt | 65 | 332 | real word | 0.96→Zeit(24833) |
| bereite | 8 | 256 | real word | 1.00→bereits(19176) |
| com | 255 | 477 | real word | 0.80→vom(35719) |
| rann | 1 | 206 | real word | 1.00→dann(15406) |
| wanke | 1 | 200 | real word | 1.00→danke(15000) |
| seht | 18 | 209 | real word | 1.00→sehr(15635) |
| Butte | 12 | 200 | real word | 1.00→Bitte(15000) |
| fiele | 8 | 188 | real word | 1.00→viele(14091) |
| lieht | 1 | 166 | real word | 1.00→liegt(12420) |
| lieft | 1 | 166 | real word | 1.00→liegt(12420) |
| Tell | 86 | 245 | real word | 0.86→Teil(18353) |
| erstem | 137 | 278 | real word | 0.81→ersten(20842) |
| weitete | 79 | 210 | real word | 0.85→weitere(15678) |
| vu | 36 | 160 | real word | 0.93→du(12000) |
| beidem | 35 | 158 | real word | 0.94→beiden(11777) |
| sieze | 8 | 129 | real word | 1.00→siehe(9675) |
| versendet | 33 | 151 | real word | 0.94→verwendet(11310) |
| schob | 46 | 156 | real word | 0.89→schon(11685) |
| bemannt | 20 | 129 | real word | 0.99→bekannt(9675); 0.78→benannt(2600) |
| harte | 271 | 378 | real word | 0.75→hatte(28290) |
| liebt | 70 | 166 | real word | 0.83→liegt(12420) |
| zweitem | 44 | 139 | real word | 0.88→zweiten(10356) |
| weiger | 9 | 103 | real word | 1.00→weiter(7712) |
| woll | 12 | 99 | real word | 1.00→soll(7412); 0.78→will(1522) |
| rührte | 20 | 107 | real word | 0.96→führte(8021) |
| gebannt | 37 | 120 | real word | 0.88→genannt(8943) |
| Jaguar | 41 | 122 | real word | 0.87→Januar(9135) |
| lädst | 1 | 78 | real word | 1.00→lässt(5819) |
| gesteht | 35 | 112 | real word | 0.88→besteht(8351) |
| wessen | 90 | 167 | real word | 0.79→dessen(12467) |
| verschiedenem | 17 | 93 | real word | 0.97→verschiedenen(6932) |
| weitet | 31 | 103 | real word | 0.89→weiter(7712) |
| sehe | 138 | 209 | real word | 0.76→sehr(15635) |
| Lane | 55 | 125 | real word | 0.83→Land(9335) |
| weiteten | 29 | 98 | real word | 0.89→weiteren(7278) |
| ugs | 13 | 80 | real word | 0.99→uns(6000) |
| gebt | 1 | 67 | real word | 1.00→geht(4983); 0.88→hebt(233) |
| Rammen | 8 | 73 | real word | 1.00→Rahmen(5443) |
| geigt | 1 | 64 | real word | 1.00→zeigt(4762); 0.72→neigt(89) |
| Rille | 37 | 96 | real word | 0.85→Rolle(7171) |
| letztem | 33 | 89 | real word | 0.85→letzten(6626) |
| vielem | 33 | 88 | real word | 0.85→vielen(6576) |
| weiters | 156 | 210 | real word | 0.74→weitere(15678) |
| gerbe | 1 | 54 | real word | 1.00→gerne(4000) |
| liehen | 8 | 61 | real word | 1.00→liegen(4527) |
| schrien | 1 | 53 | real word | 1.00→schrieb(3932) |
| Tab | 16 | 66 | real word | 0.92→Tag(4879) |
| Geschichts | 43 | 93 | real word | 0.82→Geschichte(6931) |
| wuchtige | 9 | 58 | real word | 0.99→wichtige(4330) |
| Paria | 10 | 57 | real word | 0.97→Paris(4230) |
| him | 18 | 64 | real word | 0.90→hin(4792) |
| git | 20 | 66 | real word | 0.89→gut(4917) |
| Sinns | 11 | 56 | real word | 0.96→Sinne(4171) |
| gekannt | 84 | 129 | real word | 0.76→bekannt(9675) |
| Juxen | 4 | 48 | real word | 1.00→Juden(3536) |
| Welf | 65 | 109 | real word | 0.78→Welt(8150) |
| Abteil | 17 | 59 | real word | 0.89→Anteil(4353) |
| entgalten | 1 | 41 | real word | 1.00→enthalten(3038); 0.85→entfalten(197) |
| jeweiligem | 4 | 44 | real word | 1.00→jeweiligen(3234) |
| og | 35 | 75 | real word | 0.82→ob(5604) |
| Hags | 4 | 43 | real word | 1.00→Hans(3208) |
| klag | 1 | 40 | real word | 1.00→klar(3000) |
| bleich | 1 | 40 | real word | 1.00→gleich(3000) |
| Maid | 12 | 51 | real word | 0.93→Maie(3796) |
| Bai | 16 | 55 | real word | 0.89→Bau(4064) |
| beißt | 16 | 54 | real word | 0.89→heißt(4025) |
| sogenanntem | 20 | 58 | real word | 0.86→sogenannten(4316) |
| wäge | 1 | 37 | real word | 1.00→wäre(2710) |
| Welse | 10 | 46 | real word | 0.94→Weise(3445) |
| steten | 25 | 61 | real word | 0.84→stehen(4520) |
| hingeben | 15 | 49 | real word | 0.88→hingegen(3665) |
| rar | 29 | 63 | real word | 0.82→dar(4707) |
| Zugs | 8 | 41 | real word | 0.95→Zuge(3012) |
| Karo | 43 | 76 | real word | 0.79→Karl(5676) |
| tanze | 1 | 33 | real word | 1.00→ganze(2407) |
| bereutet | 6 | 38 | real word | 0.99→bedeutet(2826) |
| gehn | 19 | 51 | real word | 0.85→zehn(3799) |
| gestimmte | 13 | 44 | real word | 0.89→bestimmte(3269) |
| gestehen | 21 | 52 | real word | 0.84→bestehen(3838) |
| Motte | 56 | 87 | real word | 0.76→Mitte(6476) |
| weiterem | 67 | 98 | real word | 0.75→weiteren(7278) |
| bestimmtem | 17 | 47 | real word | 0.86→bestimmten(3498) |
| Weh | 21 | 51 | real word | 0.84→Weg(3768) |
| Hais | 28 | 58 | real word | 0.81→Haus(4338) |
| Grippen | 21 | 50 | real word | 0.83→Gruppen(3722) |
| größtem | 42 | 71 | real word | 0.78→größten(5307) |
| deutlicheren | 10 | 38 | real word | 0.91→deutlicherem(2834) |
| erbeut | 18 | 46 | real word | 0.84→erneut(3393) |
| Labe | 24 | 52 | real word | 0.82→Lage(3847) |
| ehemaligem | 32 | 60 | real word | 0.79→ehemaligen(4427) |
| gegoren | 1 | 28 | real word | 1.00→geboren(2094) |
| wichtigstem | 17 | 44 | real word | 0.85→wichtigsten(3252) |
| frühem | 28 | 55 | real word | 0.80→frühen(4116) |
| tränt | 1 | 27 | real word | 1.00→trägt(1973) |
| geigte | 1 | 27 | real word | 1.00→zeigte(2017) |
| hie | 12 | 38 | real word | 0.88→nie(2824) |
| gestimmten | 21 | 47 | real word | 0.82→bestimmten(3498) |
| Hilfs | 27 | 53 | real word | 0.80→Hilfe(3950) |
| küssen | 35 | 61 | real word | 0.78→müssen(4510) |
| Seife | 41 | 67 | real word | 0.77→Seite(5010) |
| freu | 7 | 32 | real word | 0.94→frei(2396) |
| zig | 16 | 41 | real word | 0.84→zog(3035) |
| rühren | 32 | 57 | real word | 0.79→führen(4249) |
| genanntem | 11 | 35 | real word | 0.88→genannten(2584) |
| neusten | 16 | 40 | real word | 0.84→neustem(2946) |
| siezt | 8 | 31 | real word | 0.91→sieht(2259) |
| versendete | 1 | 23 | real word | 1.00→verwendete(1721) |
| werfe | 8 | 30 | real word | 0.90→werde(2196) |
| Laufs | 10 | 32 | real word | 0.88→Laufe(2377) |
| driften | 11 | 33 | real word | 0.87→dritten(2427) |
| Armes | 26 | 48 | real word | 0.79→Armee(3558) |
| Motten | 10 | 31 | real word | 0.87→Mitten(2299) |
| deutschem | 244 | 265 | real word | 0.71→deutschen(19831) |
| siegst | 1 | 21 | real word | 1.00→siebst(1520) |
| verbogen | 1 | 21 | real word | 1.00→verboten(1523) |
| siegtest | 1 | 21 | real word | 1.00→siebtest(1520) |
| gegeigt | 1 | 21 | real word | 1.00→gezeigt(1535); 0.78→geneigt(127) |
| siegtet | 1 | 21 | real word | 1.00→siebtet(1520) |
| heg | 5 | 25 | real word | 0.95→her(1828) |
| gekannte | 18 | 38 | real word | 0.81→bekannte(2801) |
| Reime | 32 | 52 | real word | 0.77→Reihe(3883) |
| versendeten | 1 | 20 | real word | 1.00→verwendeten(1463) |
| drifte | 5 | 24 | real word | 0.94→dritte(1772) |
| Schweiger | 9 | 28 | real word | 0.88→Schweizer(2085) |
| siegt | 12 | 31 | real word | 0.84→sieht(2259); 0.78→siebt(1520) |
| gerührt | 13 | 32 | real word | 0.84→geführt(2363) |
| rührten | 13 | 32 | real word | 0.84→führten(2340) |
| Februars | 13 | 32 | real word | 0.83→Februare(2330) |
| besteh | 1 | 19 | real word | 1.00→besten(1387) |
| gesonnen | 1 | 19 | real word | 1.00→gewonnen(1382) |
| Mitren | 13 | 31 | real word | 0.83→Mitten(2299) |
| reih | 1 | 18 | real word | 1.00→rein(1327) |
| zierst | 9 | 26 | real word | 0.86→zuerst(1886) |
| Heiligem | 20 | 37 | real word | 0.79→Heiligen(2719) |
| späterem | 22 | 39 | real word | 0.79→späteren(2893) |
| geschränkt | 1 | 17 | real word | 1.00→beschränkt(1212) |
| Eitern | 5 | 21 | real word | 0.92→Eltern(1560) |
| Taren | 6 | 22 | real word | 0.90→Tagen(1644) |
| ehelich | 11 | 27 | real word | 0.84→ehrlich(2000) |
| ursprünglicheren | 13 | 29 | real word | 0.82→ursprünglicherem(2153) |
| gekannten | 15 | 31 | real word | 0.81→bekannten(2317) |
| Coop | 18 | 34 | real word | 0.79→Cool(2500) |
| Grippe | 59 | 75 | real word | 0.73→Gruppe(5575) |
| europäischem | 60 | 76 | real word | 0.73→europäischen(5628) |
| geigtest | 1 | 16 | real word | 1.00→zeigtest(1183) |
| zeugtest | 1 | 16 | real word | 1.00→zeigtest(1183) |
| geigtet | 1 | 16 | real word | 1.00→zeigtet(1183) |
| zeugtet | 1 | 16 | real word | 1.00→zeigtet(1183) |
| hege | 5 | 20 | real word | 0.92→hehe(1500) |
| Studis | 8 | 23 | real word | 0.86→Studie(1657) |
| nördlichem | 10 | 25 | real word | 0.84→nördlichen(1805) |
| benommen | 11 | 26 | real word | 0.83→genommen(1880) |
| übertraten | 12 | 27 | real word | 0.82→übertragen(2014) |
| freue | 12 | 27 | real word | 0.82→freie(1989) |
| Schurz | 16 | 31 | real word | 0.80→Schutz(2269) |
| Lauge | 17 | 32 | real word | 0.79→Laufe(2377) |
| beringt | 1 | 15 | real word | 1.00→bedingt(1102) |
| freuen | 16 | 30 | real word | 0.79→freien(2234) |
| Tiden | 18 | 32 | real word | 0.79→Toden(2377) |
| drittem | 19 | 33 | real word | 0.78→dritten(2427) |
| katholischem | 23 | 37 | real word | 0.77→katholischen(2741) |
| lagerst | 1 | 14 | real word | 1.00→laberst(1000) |
| wuchtigen | 8 | 21 | real word | 0.84→wichtigen(1519) |
| wichtigem | 8 | 21 | real word | 0.84→wichtigen(1519) |
| festeren | 10 | 23 | real word | 0.83→festerem(1694) |
| früherem | 13 | 26 | real word | 0.81→früheren(1936) |
| jungem | 17 | 30 | real word | 0.78→jungen(2212) |
| teste | 1 | 13 | real word | 1.00→feste(908) |
| reibe | 1 | 13 | real word | 1.00→reine(903) |
| barsten | 1 | 13 | real word | 1.00→garsten(921) |
| Lehens | 15 | 27 | real word | 0.79→Lebens(2007) |
| gebührt | 20 | 32 | real word | 0.77→geführt(2363) |
| Bans | 29 | 41 | real word | 0.75→Band(3016) |
| heben | 184 | 196 | real word | 0.70→neben(14648) |
| triff | 1 | 12 | real word | 1.00→griff(876) |
| Aloen | 3 | 14 | real word | 0.93→Alpen(976) |
| Elbs | 4 | 15 | real word | 0.90→Elbe(1098) |
| Gels | 8 | 19 | real word | 0.83→Geld(1395) |
| Aktor | 9 | 20 | real word | 0.82→Autor(1448) |
| bannte | 11 | 22 | real word | 0.80→nannte(1594) |
| hoben | 50 | 61 | real word | 0.73→hohen(4554) |
| belangte | 1 | 11 | real word | 1.00→gelangte(760) |
| geigten | 1 | 11 | real word | 1.00→zeigten(772) |
| geschient | 1 | 11 | real word | 1.00→geschieht(772) |
| geherbergt | 1 | 11 | real word | 1.00→beherbergt(762) |
| Ablagen | 6 | 16 | real word | 0.85→Anlagen(1172) |
| Laren | 9 | 19 | real word | 0.81→Lagen(1366) |
| linkem | 11 | 21 | real word | 0.80→linken(1548) |
| sieh | 11 | 21 | real word | 0.79→sieb(1520) |
| sien | 11 | 21 | real word | 0.79→sieb(1520); 0.73→dien(1017) |
| bekanntem | 21 | 31 | real word | 0.76→bekannten(2317) |
| stete | 21 | 31 | real word | 0.76→stets(2291) |
| modernem | 32 | 42 | real word | 0.74→modernen(3131) |
| surfte | 1 | 10 | real word | 1.00→durfte(720) |
| gegeiert | 1 | 10 | real word | 1.00→gefeiert(715) |
| gefeuert | 1 | 10 | real word | 1.00→gefeiert(715) |
| belieft | 1 | 10 | real word | 1.00→beliebt(736) |
| Handlingen | 4 | 13 | real word | 0.87→Handlungen(913) |
| östlichem | 11 | 20 | real word | 0.79→östlichen(1466) |
| Maru | 13 | 22 | real word | 0.78→Mark(1614) |
| älterem | 15 | 24 | real word | 0.77→älteren(1758) |
| Anschnitt | 15 | 24 | real word | 0.76→Abschnitt(1730) |
| Laube | 23 | 32 | real word | 0.75→Laufe(2377) |
| begrifft | 1 | 9 | real word | 1.00→betrifft(642) |
| surften | 1 | 9 | real word | 1.00→durften(633) |
| gewacht | 1 | 9 | real word | 1.00→gedacht(629) |
| abgebracht | 1 | 9 | real word | 1.00→angebracht(622) |
| untersuchtet | 1 | 9 | real word | 1.00→untersuchter(643) |
| Bong | 9 | 17 | real word | 0.80→Bonn(1271) |
| Jah | 10 | 18 | real word | 0.78→Jan(1295) |
| einzogen | 12 | 20 | real word | 0.77→einzigen(1440) |
| Halls | 13 | 21 | real word | 0.77→Halle(1528) |
| gesiegt | 13 | 21 | real word | 0.77→gesiebt(1520) |
| fill | 16 | 24 | real word | 0.75→till(1731) |
| Steh | 21 | 29 | real word | 0.74→Sten(2108) |
| Loste | 34 | 42 | real word | 0.73→Liste(3133) |
| häufigeren | 43 | 51 | real word | 0.72→häufigerem(3768) |
| bebe | 1 | 8 | real word | 1.00→gebe(559) |
| lieg | 1 | 8 | real word | 1.00→lief(531); 0.71→lieh(80) |
| schieb | 1 | 8 | real word | 1.00→schien(552) |
| eichtet | 1 | 8 | real word | 1.00→richtet(538); 0.75→dichtet(108) |
| bekanntet | 1 | 8 | real word | 1.00→bekannter(563) |
| jäher | 4 | 11 | real word | 0.85→näher(807) |
| unterem | 10 | 17 | real word | 0.78→unteren(1268) |
| bestehendem | 10 | 17 | real word | 0.78→bestehenden(1247) |
| Punkts | 10 | 17 | real word | 0.78→Punkte(1237) |
| geradem | 11 | 18 | real word | 0.77→geraden(1294) |
| gerinnen | 12 | 19 | real word | 0.76→geringen(1385) |
| Quells | 15 | 22 | real word | 0.75→Quelle(1624) |
| saht | 1 | 7 | real word | 1.00→sagt(521); 0.98→samt(441) |
| ficht | 1 | 7 | real word | 1.00→dicht(524) |
| wicht | 1 | 7 | real word | 1.00→dicht(524) |
| eicht | 1 | 7 | real word | 1.00→dicht(524) |
| unterliefen | 1 | 7 | real word | 0.99→unterliegen(458) |
| ratet | 1 | 7 | real word | 0.98→tatet(451) |
| Elfe | 9 | 15 | real word | 0.77→Elbe(1098) |
| bayerischem | 10 | 16 | real word | 0.76→bayerischen(1127) |
| Kerb | 12 | 18 | real word | 0.76→Kern(1344) |
| erreichter | 11 | 17 | real word | 0.76→erreichtet(1203) |
| oberem | 12 | 18 | real word | 0.75→oberen(1279) |
| ursprünglichem | 14 | 20 | real word | 0.75→ursprünglichen(1440) |
| gewesenen | 22 | 28 | real word | 0.73→gewesenem(2086) |
| ursprünglichsten | 23 | 29 | real word | 0.73→ursprünglichstem(2153) |
| damaligem | 29 | 35 | real word | 0.72→damaligen(2611) |
| lauteten | 28 | 34 | real word | 0.72→lauteren(2476) |
| Sonn | 60 | 66 | real word | 0.71→Sohn(4899) |
| geschockt | 1 | 6 | real word | 0.98→geschickt(444) |
| unterlieft | 1 | 6 | real word | 0.98→unterliegt(437) |
| heb | 1 | 6 | real word | 0.97→geb(427) |
| belangten | 1 | 6 | real word | 0.97→gelangten(403) |
| geierte | 1 | 6 | real word | 0.96→feierte(402) |
| geweint | 1 | 6 | real word | 0.96→geweiht(402) |
| eingefunden | 1 | 6 | real word | 0.96→eingebunden(386) |
| gefeilt | 4 | 9 | real word | 0.82→geteilt(657) |
| Härtlinge | 4 | 9 | real word | 0.81→Häftlinge(632) |
| feilte | 4 | 9 | real word | 0.81→teilte(603) |
| Schurzen | 6 | 11 | real word | 0.79→Schutzen(805) |
| Togen | 8 | 13 | real word | 0.77→Toten(949) |
| Fußfall | 9 | 14 | real word | 0.76→Fußball(1015) |
| Graten | 9 | 14 | real word | 0.76→Grafen(1005) |
| jäh | 9 | 14 | real word | 0.76→häh(1000) |
| bisherigem | 10 | 15 | real word | 0.76→bisherigen(1103) |
| satte | 10 | 15 | real word | 0.76→sagte(1095) |
| allgemeinsten | 12 | 17 | real word | 0.75→allgemeinstem(1266) |
| demokratischem | 11 | 16 | real word | 0.75→demokratischen(1151) |
| Wals | 14 | 19 | real word | 0.74→Wald(1406) |
| anhängig | 18 | 23 | real word | 0.73→abhängig(1700) |
| Aktoren | 30 | 35 | real word | 0.72→Autoren(2556) |
| schockte | 1 | 5 | real word | 0.95→schickte(373) |
| verlieft | 1 | 5 | real word | 0.95→verliert(364); 0.81→verliebt(158) |
| verwuchst | 1 | 5 | real word | 0.95→versuchst(358) |
| gebührten | 1 | 5 | real word | 0.95→geführten(356) |
| verheiratetet | 1 | 5 | real word | 0.94→verheirateter(341) |
| eichten | 1 | 5 | real word | 0.94→richten(338) |
| wagst | 1 | 5 | real word | 0.93→sagst(323); 0.72→warst(90) |
| sahst | 1 | 5 | real word | 0.93→sagst(323) |
| wagtet | 1 | 5 | real word | 0.93→sagtet(323) |
| wagtest | 1 | 5 | real word | 0.93→sagtest(323) |
| verletztet | 1 | 5 | real word | 0.93→verletzter(316) |
| verlädst | 1 | 5 | real word | 0.93→verlässt(315) |
| ergebt | 1 | 5 | real word | 0.92→erhebt(311) |
| funkle | 1 | 5 | real word | 0.92→dunkle(310) |
| gestraft | 1 | 5 | real word | 0.92→bestraft(305) |
| hisst | 1 | 5 | real word | 0.92→misst(302) |
| gebührte | 1 | 5 | real word | 0.92→geführte(302) |
| feilt | 4 | 8 | real word | 0.79→teilt(537) |
| führendem | 8 | 12 | real word | 0.76→führenden(886) |
| Rong | 9 | 13 | real word | 0.75→Ring(926) |
| Werber | 11 | 15 | real word | 0.74→Werner(1124) |
| Waben | 9 | 13 | real word | 0.74→Wagen(905) |
| offiziellem | 14 | 18 | real word | 0.73→offiziellen(1314) |
| geschriebenem | 13 | 17 | real word | 0.73→beschriebenem(1216) |
| Unterschieds | 14 | 18 | real word | 0.73→Unterschiede(1303) |
| gerungen | 15 | 19 | real word | 0.73→geringen(1385) |
| Nerz | 16 | 20 | real word | 0.72→Netz(1427) |
| ganzem | 23 | 27 | real word | 0.72→ganzen(1995) |
| griechischem | 27 | 31 | real word | 0.71→griechischen(2276) |
| russischem | 36 | 40 | real word | 0.71→russischen(2945) |
| haue | 1 | 4 | real word | 0.92→baue(299) |
| haust | 1 | 4 | real word | 0.92→baust(299) |
| hautet | 1 | 4 | real word | 0.92→bautet(299) |
| hautest | 1 | 4 | real word | 0.92→bautest(299) |
| gewettet | 1 | 4 | real word | 0.91→gewertet(289) |
| gelastet | 1 | 4 | real word | 0.90→belastet(277) |
| garte | 1 | 4 | real word | 0.90→harte(271) |
| betteten | 1 | 4 | real word | 0.90→betreten(267) |
| wuchst | 1 | 4 | real word | 0.90→suchst(266) |
| versanken | 1 | 4 | real word | 0.90→verdanken(264) |
| verschobt | 1 | 4 | real word | 0.90→verschont(263) |
| brachtet | 1 | 4 | real word | 0.89→beachtet(255) |
| abgebunden | 1 | 4 | real word | 0.89→angebunden(250) |
| gefettet | 1 | 4 | real word | 0.89→gerettet(246) |
| gegeistert | 1 | 4 | real word | 0.89→begeistert(246) |
| lebst | 1 | 4 | real word | 0.88→legst(242) |
| lebtet | 1 | 4 | real word | 0.88→legtet(242) |
| lebtest | 1 | 4 | real word | 0.88→legtest(242) |
| beringte | 1 | 4 | real word | 0.88→bedingte(234) |
| bebt | 1 | 4 | real word | 0.88→hebt(233) |
| abgelebt | 1 | 4 | real word | 0.88→abgelegt(232) |
| brachtest | 1 | 4 | real word | 0.87→beachtest(228) |
| Maunz | 8 | 11 | real word | 0.74→Mainz(808) |
| Firnen | 7 | 10 | real word | 0.74→Firmen(702) |
| Abheilung | 9 | 12 | real word | 0.74→Abteilung(884) |
| Handling | 10 | 13 | real word | 0.74→Handlung(972) |
| Spanning | 9 | 12 | real word | 0.74→Spannung(871) |
| Reusen | 9 | 12 | real word | 0.73→Reisen(864) |
| anhängigem | 9 | 12 | real word | 0.73→abhängigem(850) |
| sozialistischem | 9 | 12 | real word | 0.73→sozialistischen(836) |
| niederländischem | 11 | 14 | real word | 0.73→niederländischen(1019) |
| Liha | 10 | 13 | real word | 0.73→Liga(923) |
| Posts | 11 | 14 | real word | 0.73→Poste(1000) |
| jährigem | 12 | 15 | real word | 0.72→jährigen(1073) |
| lateinischem | 17 | 20 | real word | 0.72→lateinischen(1498) |
| verpassen | 18 | 21 | real word | 0.72→verlassen(1569) |
| deutschsprachigem | 18 | 21 | real word | 0.72→deutschsprachigen(1551) |
| verwendetem | 17 | 20 | real word | 0.72→verwendeten(1463) |
| Laven | 16 | 19 | real word | 0.72→Lagen(1366) |
| siehst | 18 | 21 | real word | 0.71→siebst(1520) |
| warn | 1 | 3 | real word | 0.87→warm(225); 0.82→warb(163) |
| hebst | 1 | 3 | real word | 0.87→nebst(223) |
| bebst | 1 | 3 | real word | 0.87→nebst(223) |
| erhieltet | 1 | 3 | real word | 0.87→erzieltet(222) |
| erhieltest | 1 | 3 | real word | 0.87→erzieltest(222) |
| angegrenzt | 1 | 3 | real word | 0.86→abgegrenzt(215) |
| gestehe | 1 | 3 | real word | 0.86→bestehe(211) |
| bezeugtet | 1 | 3 | real word | 0.84→bezeugter(190) |
| versankt | 1 | 3 | real word | 0.84→verdankt(189) |
| beliebtet | 1 | 3 | real word | 0.84→beliebter(187) |
| belieb | 1 | 3 | real word | 0.84→belief(185) |
| beiße | 1 | 3 | real word | 0.84→heiße(182) |
| beringten | 1 | 3 | real word | 0.84→bedingten(180) |
| verbranntet | 1 | 3 | real word | 0.83→verbrannter(176) |
| gedieht | 1 | 3 | real word | 0.83→gedient(173) |
| vereintet | 1 | 3 | real word | 0.83→vereinter(170) |
| bleicht | 1 | 3 | real word | 0.82→gleicht(168) |
| geleuchtet | 1 | 3 | real word | 0.82→beleuchtet(167) |
| zusammengelebt | 1 | 3 | real word | 0.82→zusammengelegt(165) |
| übergebt | 1 | 3 | real word | 0.82→übergeht(161) |
| gezweifelt | 1 | 3 | real word | 0.82→bezweifelt(160) |
| verlieht | 1 | 3 | real word | 0.81→verliebt(158) |
| gewahrst | 1 | 3 | real word | 0.81→bewahrst(152) |
| gewahrtet | 1 | 3 | real word | 0.81→bewahrtet(152) |
| gewahrtest | 1 | 3 | real word | 0.81→bewahrtest(152) |
| tragt | 1 | 3 | real word | 0.81→fragt(151) |
| besprengt | 1 | 3 | real word | 0.81→gesprengt(151) |
| Fußfälle | 3 | 5 | real word | 0.77→Fußbälle(360) |
| Fußfällen | 3 | 5 | real word | 0.77→Fußbällen(360) |
| Zehs | 4 | 6 | real word | 0.76→Zeus(443) |
| Abheilungen | 3 | 5 | real word | 0.75→Abteilungen(319) |
| Verven | 4 | 6 | real word | 0.75→Verben(425) |
| bannten | 4 | 6 | real word | 0.73→nannten(382) |
| anerkanntesten | 8 | 10 | real word | 0.72→anerkanntestem(720) |
| oberstem | 8 | 10 | real word | 0.72→obersten(719) |
| Rud | 9 | 11 | real word | 0.72→Ruf(803) |
| Rur | 9 | 11 | real word | 0.72→Ruf(803) |
| typischem | 9 | 11 | real word | 0.72→typischen(794) |
| engerem | 8 | 10 | real word | 0.72→engeren(693) |
| raren | 11 | 13 | real word | 0.71→garen(921) |
| dänischem | 11 | 13 | real word | 0.71→dänischen(909) |
| spanischem | 20 | 22 | real word | 0.71→spanischen(1623) |
| chinesischem | 16 | 18 | real word | 0.71→chinesischen(1286) |
| dreien | 28 | 30 | real word | 0.70→freien(2234) |
| Anstand | 21 | 23 | real word | 0.70→Abstand(1666) |
| entere | 1 | 2 | real word | 0.80→engere(141) |
| eichtest | 1 | 2 | real word | 0.80→richtest(141); 0.75→dichtest(108) |
| besiegtet | 1 | 2 | real word | 0.80→besiegter(141) |
| wiegte | 1 | 2 | real word | 0.79→siegte(139) |
| übergehangen | 1 | 2 | real word | 0.79→übergegangen(135) |
| fettetet | 1 | 2 | real word | 0.79→rettetet(134) |
| fettest | 1 | 2 | real word | 0.79→rettest(134) |
| regtest | 1 | 2 | real word | 0.79→rettest(134) |
| fettetest | 1 | 2 | real word | 0.79→rettetest(134) |
| besteckt | 1 | 2 | real word | 0.79→gesteckt(133) |
| trocknete | 1 | 2 | real word | 0.78→trocknere(130) |
| trockneten | 1 | 2 | real word | 0.78→trockneren(130) |
| vertrautet | 1 | 2 | real word | 0.78→vertrauter(128) |
| brausten | 1 | 2 | real word | 0.78→grausten(124) |
| brauste | 1 | 2 | real word | 0.78→grauste(124) |
| braue | 1 | 2 | real word | 0.77→graue(122) |
| versaht | 1 | 2 | real word | 0.77→versagt(119) |
| erlisch | 1 | 2 | real word | 0.77→erlosch(118) |
| rauche | 1 | 2 | real word | 0.76→tauche(116) |
| rauchtet | 1 | 2 | real word | 0.76→tauchtet(116) |
| rauchst | 1 | 2 | real word | 0.76→tauchst(116) |
| rauchtest | 1 | 2 | real word | 0.76→tauchtest(116) |
| gewirtschaftet | 1 | 2 | real word | 0.76→bewirtschaftet(116) |
| entgaltet | 1 | 2 | real word | 0.76→entfaltet(112) |
| begossen | 1 | 2 | real word | 0.76→gegossen(111) |
| abgekommen | 1 | 2 | real word | 0.76→angekommen(111) |
| rügt | 1 | 2 | real word | 0.76→fügt(110) |
| versankst | 1 | 2 | real word | 0.76→verdankst(110) |
| geiert | 1 | 2 | real word | 0.75→feiert(109) |
| unterdrücktet | 1 | 2 | real word | 0.75→unterdrückter(108) |
| sinnt | 1 | 2 | real word | 0.75→singt(106) |
| befing | 1 | 2 | real word | 0.75→beging(105) |
| denkst | 1 | 2 | real word | 0.75→senkst(105) |
| wettete | 1 | 2 | real word | 0.75→wertete(105) |
| verbreitetet | 1 | 2 | real word | 0.75→verbreiteter(104) |
| glühte | 1 | 2 | real word | 0.74→blühte(99) |
| fettete | 1 | 2 | real word | 0.74→rettete(99) |
| rauchten | 1 | 2 | real word | 0.74→tauchten(98) |
| hackt | 1 | 2 | real word | 0.74→nackt(97) |
| backt | 1 | 2 | real word | 0.74→nackt(97) |
| betragt | 1 | 2 | real word | 0.73→befragt(96) |
| schockt | 1 | 2 | real word | 0.73→schickt(96) |
| Aktors | 3 | 4 | real word | 0.73→Autors(287) |
| gewahrte | 1 | 2 | real word | 0.73→bewahrte(92) |
| gewahren | 4 | 5 | real word | 0.73→bewahren(365) |
| wehten | 1 | 2 | real word | 0.72→wehren(90) |
| warbt | 1 | 2 | real word | 0.72→warnt(88) |
| starte | 1 | 2 | real word | 0.72→starre(87) |
| geierten | 1 | 2 | real word | 0.72→feierten(87) |
| gesollt | 1 | 2 | real word | 0.72→gewollt(87) |
| einheimischem | 7 | 8 | real word | 0.72→einheimischen(596) |
| Anstanden | 7 | 8 | real word | 0.71→Abstanden(591) |
| gerauscht | 1 | 2 | real word | 0.71→getauscht(84) |
| beschlagnahmtet | 1 | 2 | real word | 0.71→beschlagnahmter(84) |
| afrikanischem | 8 | 9 | real word | 0.71→afrikanischen(665) |
| sächsischem | 9 | 10 | real word | 0.71→sächsischen(747) |
| beantwortetet | 1 | 2 | real word | 0.71→beantworteter(83) |
| diversem | 6 | 7 | real word | 0.71→diversen(496) |
| Dings | 10 | 11 | real word | 0.71→Dinge(825) |
| entgalt | 1 | 2 | real word | 0.71→entfalt(82) |
| entgaltest | 1 | 2 | real word | 0.71→entfaltest(82) |
| gewähltem | 8 | 9 | real word | 0.71→gewählten(652) |
| wägen | 10 | 11 | real word | 0.71→wären(813) |
| gemocht | 1 | 2 | real word | 0.71→gekocht(81) |
| englischsprachigem | 4 | 5 | real word | 0.71→englischsprachigen(322) |
| traditionelleren | 9 | 10 | real word | 0.71→traditionellerem(724) |
| gegehrt | 1 | 2 | real word | 0.71→begehrt(80) |
| entfernteren | 13 | 14 | real word | 0.70→entfernterem(1023) |
| unbemannt | 9 | 10 | real word | 0.70→unbekannt(705) |
| Abweisungen | 4 | 5 | real word | 0.70→Anweisungen(313) |

## REMOVE (Entfernungen)

| Oberfläche | Freq | Grund | stiller Partner |
|---|---|---|---|
| Ant | 15 | EN fragment | Amt(3425) |
| Armed | 19 | EN word | Armee(3558) |
| aut | 30 | fragment | auf(168954) |
| bare | 10 | EN stray | gare(921) |
| befingt | 1 | wrong (befangen has no such form) | bedingt(1102) |
| befundet | 1 | wrong (befinden: befand) | befindet(7567) |
| begannt | 1 | wrong (beginnen: begann) | benannt(2600) |
| begingt | 1 | wrong (begehen: begeht) | beginnt(2011) |
| bie | 57 | fragment | bis(74591) |
| Biot | 8 | fragment of Biotop | Boot(679) |
| Blur | 10 | EN stray | Blut(1071) |
| Bold | 10 | EN stray | Bild(4539) |
| Burn | 10 | EN stray | Burg(2051) |
| ck | 19 | fragment | cm(1934) |
| Coded | 8 | EN word | Codex(629) |
| coll | 28 | fragment | soll(7412) |
| con | 58 | fragment | von(348318) |
| Cur | 10 | fragment/foreign | Chr(8163) |
| dah | 11 | archaic | sah(2903) |
| do | 437 | EN stray | so(42405) |
| Dunge | 5 | unattested | Dinge(825) |
| dx | 66 | fragment | da(24713) |
| een | 15 | fragment | den(285291) |
| Ehr | 9 | archaic spelling of Ehre | Ehe(2126) |
| ej | 13 | fragment | eh(4000) |
| Ends | 20 | EN stray | Ende(15847) |
| erring | 1 | wrong (erringen: errang) | erging(112) |
| fec | 14 | fragment | vec(1562) |
| feet | 27 | EN stray | fest(3389) |
| Fork | 16 | EN stray | Form(10141) |
| Frith | 10 | Old English word | Fritz(1140) |
| gegrenzt | 1 | wrong (no such verb) | begrenzt(1126) |
| gehr | 1 | wrong (gehen: geh/gehe/geht) | geht(4983); gehe(260) |
| Gele | 9 | unattested | Geld(1395) |
| ger | 23 | fragment | her(1828) |
| gort | 1 | wrong (gären: gar/goren) | fort(1786) |
| Goth | 15 | EN stray | Gott(3716) |
| grifft | 1 | wrong (greifen: griff) | trifft(796) |
| gun | 50 | fragment | nun(7318) |
| har | 14 | fragment | hat(31433); bar(2500); gar(1842) |
| Hertog | 12 | Dutch word | Herzog(1965) |
| his | 128 | EN stray | bis(74591) |
| Hor | 14 | foreign fragment | Hof(1854) |
| hum | 13 | fragment | zum(73327) |
| ij | 64 | fragment | in(522240); im(264180) |
| ik | 37 | fragment | im(264180) |
| ine | 13 | fragment | ins(7924) |
| iur | 15 | fragment | ihr(12399) |
| Junk | 10 | EN stray | Juni(8403) |
| jur | 22 | fragment | zur(65375); nur(48484) |
| kan | 39 | fragment | man(29536); kam(12185) |
| ke | 70 | fragment | je(7686) |
| Kirs | 3 | fragment | Kurs(517) |
| Kitchen | 9 | EN stray | Kirchen(2728) |
| lassem | 16 | not a German inflection | lassen(6729) |
| lb | 48 | fragment | ob(5604) |
| lm | 70 | fragment | im(264180); km(6019) |
| ln | 198 | fragment | in(522240) |
| Loo | 17 | EN stray | Lol(1500) |
| Magia | 25 | archaic/foreign spelling of Magie | Maria(2608) |
| Mahn | 21 | non-standard surface (lemma mapping artefact of mahnen) | Mann(3518) |
| Mas | 20 | Spanish word | Max(2404) |
| mat | 12 | fragment | hat(31433) |
| Meet | 16 | EN stray | Meer(2074) |
| Methods | 9 | EN stray | Methode(1758) |
| Moo | 20 | onomatopoeia/EN | Mio(1782) |
| mot | 24 | fragment | mit(233577) |
| mun | 26 | fragment | nun(7318) |
| ner | 18 | fragment | her(1828) |
| nin | 12 | fragment | nun(7318); hin(4792); bin(964) |
| nit | 30 | dialect spelling; the ceil-cure (3114) would rank it above standard words - removed instead | mit(233577) |
| omne | 9 | fragment (Latin stray) | ohne(13359) |
| on | 1085 | EN stray (freq 1085 - the headline leakage row) | in(522240) |
| ons | 25 | fragment | ins(7924) |
| pri | 15 | fragment | pro(6084) |
| Processor | 11 | EN stray | Professor(873) |
| Rah | 11 | interjection/noise | Rat(1916) |
| Rauh | 9 | pre-reform spelling of rau | Raum(4304) |
| Rebel | 11 | EN stray | Regel(5342) |
| Reds | 8 | EN stray | Rede(1578) |
| Reide | 13 | unattested | Reise(1347) |
| Rim | 13 | EN stray | Rom(3521) |
| Rolls | 56 | EN stray (brand prefix, never standalone) | Rolle(7171) |
| sab | 8 | fragment | sah(2903) |
| saz | 8 | archaic (mhd.) | sah(2903) |
| Schucht | 10 | unattested | Schicht(778) |
| ser | 22 | fragment | der(1004234); wer(14400) |
| Serif | 12 | EN typography term (German: Serife) | Serie(1758) |
| ses | 32 | fragment | des(254026) |
| Sogn | 10 | Norwegian word | Sohn(4899) |
| Stuff | 9 | EN stray | Stufe(737) |
| Sunne | 9 | archaic spelling of Sonne | Sinne(4171) |
| Tov | 17 | Hebrew word | Tod(6697) |
| tum | 38 | fragment | zum(73327) |
| Turk | 12 | pre-reform/foreign | Turm(1019) |
| ue | 24 | fragment | je(7686) |
| una | 42 | fragment | uns(6000) |
| uu | 11 | fragment | zu(194175) |
| ver | 131 | fragment | der(1004234) |
| verlauft | 1 | wrong (verlaufen: verläuft) | verkauft(1254) |
| vie | 40 | fragment | die(889897) |
| vir | 19 | fragment | vor(49176); dir(12713) |
| Week | 29 | EN stray | Werk(5582) |
| well | 38 | EN stray | weil(7419) |
| Wet | 24 | EN stray | Weg(3768) |
| ze | 46 | fragment | je(7686) |

## EXEMPT (bestehende Blacklist, unverändert)

- `due` — auf `GermanRules.bundledConfusablesBlacklist()` (= due/sue/ddr/aks; sue/ddr/aks sind gar keine dict-Zeilen): 1.00→die(889897)

## Nebenbefunde (dieser Runde nicht zugeordnet, dokumentiert)

- `waer`→`war` (folded cost 0, keine Substitution) ist kein Konfusables-Paar im Scan-Sinn — bleibt das dokumentierte M5/M7-Kalibriermaterial (D-582-Fund).
- Die SAFE-Seiten `siebst`(1520)/`siebtest`(1520) sind gemintete FALSCHformen (korrekt: siehst) — keine stillen Risiken als seltene Seite, aber Junk-Zeilen für eine künftige Datenrunde.
- EN-Funktwort-Leakage im DE-Bestand als Klasse sichtbar (`on` 1085, `do` 437, `his` 128, `over` 181, `feet`, `well`, `bare` …): hier entfrachtet, `over` („es ist over“) und `com` (TLD, M1-Keep-Klasse) bleiben als gehobene Wörter.
- Golden-Set-Fall `greeting/chip ger→gerne` ist Präfix-Completion; die Entfernung der Junk-Zeile `ger` berührt die Erwartung nicht (im Nachher geprüft).

## Nach der Freigabe angewendet

1. Raises/Removes in `dictionaries/de/dict.tsv` (ein Skript aus dieser Entscheidungsdatei, deterministisch).
2. Re-Scan: **0 Paare >= 0.70 außerhalb der Blacklist**; Gate grün (de `--capitalises-nouns`, en `--lang en`); `lemma_check` keine neuen Waisen; Neu-Gate-Check CONFUSABLES-Invariante.
3. Golden-Set: Kalibrierfälle (`aks`→`als`, `konnen`→`können`, `kannen` kein Eingriff, `dur`/`mut` bereits gepinnt) + Kopfpaare als `no_silent` (`werfen`, `hab`, `gebt`, `uns`, `wen`, `wem`, `liebt`, `küssen`, `heben`, `wessen`, `wich`, `ey`, `eig`, `eins`, `wa`, `et`) — Vorher/Nachher in die History.
4. Ledger Q10 de: `-` → `x` (de 34 → 37, Core → coreMissing aller anderen Einträge weit), version.txt 58 → 59, Pack bauen + byte-verifizieren, LanguagePackCatalog de 59/Q37 (+ coreMissing), `quality_score.py --check` + PackQualityLedgerTest.
5. Komplett-Suite grün, APK, Version-Bump 1.3.41 → 1.3.42 (641 → 642), History §600, Progress D-586, Plan-Statuskopf. Push durch dich (published zugleich de-Pack 59 aufs gehostete Archiv — D-580-Disziplin).
