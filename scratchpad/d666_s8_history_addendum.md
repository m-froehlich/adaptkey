**§701 addendum (2026-12-20, later) - the §8 rework round from the first device cycle on the reorg
build** ("es ist schon viel Gutes gelandet" + fünf benachbarte Punkte; derselbe unveröffentlichte
1.5.53-Slot, kein neuer Bump, die D-618/D-657-Präzedenz; die zwei Design-Wahlen im Question-Tool
beantwortet: Ton-Zeile Variante A, SYMBOLS-Icon ✅). (1) **Die Unterkategorien-Schalter fliegen
komplett** - die D-664-Subgroup-Chips hatten in der Umsetzung als Kategorie-Gruppierung überlebt
("irgendwas ausgewählt, aber was das bedeutet, ist nicht ersichtlich" war ihre Fortsetzung);
jetzt zeigt jede Kategorie-Tab ausschließlich ihre volle Liste, der Panel-Konsum von
`subgroupBlocks` ist komplett weg (das Modell behält die Blöcke als Builder-Validierungsausgabe).
Die einzige zweite Zeile überall ist die PEOPLE_BODY-Ton-Zeile - sie schaltet die ANZEIGEFARBE,
nie die Liste. (2) **Die Ton-Zeile liest sich als Steuerleiste (Variante A)**: ein durchgehendes
`modifierKeyBackground`-Feld (die Farbe der Tastatur-Schaltflächen-Tasten) hinter der Zeile, die
inaktiven Ton-Glyphen im `keyHint`-Grau gedimmt, der gewählte Ton hell hinter seinem Rahmen -
"hell = aktiv, dunkel = umschaltbar"; das Feld fährt im Skin mit (applySkin). (3) **Favoriten-Tint
nur außerhalb der Favoriten-Seite**: dort ist jede Zelle per Definition Favorit, der Fill war
Informations-Rauschen; der Tint bleibt das "ist favorisiert"-Signal der Kategorie-Grids. (4) **Die
Suche wird ein schlichter Tab**: der dauerhafte D-318-Rahmen ist bewusst rückgenommen (die
D-451-Präzedenz der legitimen Umkehrung) - der Ausgewählt-Rahmen ist jetzt das EINIGE
Auszeichnungssignal der Tab-Leiste, und ein zweiter Always-on-Rahmen direkt daneben las sich als
"noch eine ausgewählte Kategorie"; der Such-Fluss selbst (D-317/D-318's zweiter Halbteil, der
Query-Chip) ist unangetastet. (5) **SYMBOLS-Tab-Icon ⭐ -> ✅**: 🌟 (Favoriten-Tab) und ⭐
kollidierten fast identisch, und 🌟 liegt laut Unicode sogar in der Smileys-Gruppe - der Stern
tauchte im SYMBOLS-Tab real nie auf; ✅ ist ein Symbol-Gruppen-Emoji (im Tab auffindbar) und nichts
sonst trägt es. Tests: die Chip-Pins wanderten auf "keine Unterkategorien-Zeile außer People-Ton"
(ein Multi-Block-Datensatz beweist, dass das Panel seine Blöcke ignoriert), die Variant-A-Pins
(solides Feld, gedimmt-aktiv-Split, Skin-Nachzug), der keine-Tints-auf-der-Favoriten-Seite-Pin,
die Tab-Leiste ohne Such-Rahmen, die Icon-Pins 👋/✅. Volle Suite 2.620 grün (0 Fehler),
assembleRelease grün. Commits: (a) Code + Tests, (b) Docs (dieser Anhang + die Spec-Revisionen im
selben Docs-Commit). Die §7-Geräteläufe umfassen jetzt die fünf Punkte (Tabs ohne zweite Zeile,
Ton-Zeile als Steuerleiste lesbar, Favoriten-Seite ohne Tints, Suche schlicht, SYMBOLS-Tab ✅).
