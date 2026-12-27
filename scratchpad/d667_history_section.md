## §702 - D-667: the feature-overview emoji entry generalized - the panel's core features with the real count (v1.5.53 slot)

Der Nutzer, als Abschluss der Emoji-Runde: der Eintrag "Emoji Panel durchsuchen" unter "Was
AdaptKey alles kann" solle verallgemeinert werden und die Kern-Features des Emoji-Panels
beschreiben - mit der Emoji-Zahl im Titel ("6000 durchsuchbare Emojis", oder wie viele es auch
immer sind), und in der Beschreibung etwas mehr ins Detail.

**Die Zahl ist real, nicht geraten:** der Datensatz ist das komplette RGI-Set mit genau 3.963
Einträgen, und das Keyword-Asset deckt 3.963/3.963 ab (die D-664-Vollabdeckungsgarantie) - die
Such-Aussage im Titel ist also exakt. Der Titel trägt die gerundete Form ("Fast 4.000
durchsuchbare Emojis" / "Nearly 4,000 searchable emoji"), die Beschreibung nennt die exakte Zahl
(3.963). Die Nutzer-Schätzung 6.000 wurde bewusst nicht übernommen.

**Der neue Eintrag (f35, "Zwischenablage & Extras", Text-Refresh in place nach der D-661-Schranke
- ein Capability, ein Eintrag, weiterhin 42 Einträge):** das komplette offizielle Emoji-Set in
neun Kategorien - durchsuchbar auf Deutsch UND Englisch, indem man im Panel einfach ein Wort
eintippt; Favoriten, die sich aus der Benutzung bauen (oft genutzte rücken nach vorne, selten
genutzte fallen zurück, die Top 6 verfallen nie, ein langer Tippdruck entfernt nach Bestätigung);
und der 👋-Tab mit dem Ton-Umschalter, der das ganze Raster in den gemerkten Hautton färbt. Der
👋-Verweis zitiert das Tab-Glyph direkt - das Panel trägt bewusst keine Kategorie-Namen-Strings,
die man anführen könnte. Der Emoji-Taste-Eintrag f44 bleibt eigenständig (er handelt von der
Taste, nicht vom Panel).

**Umsetzung:** Base-EN und DE von Hand (values/ + values-de/), die 30 Entwurfs-Übersetzungen per
CRLF-erhaltendem Skript (je exakt zwei Zeilen ersetzt, Zählungen unverändert; die fr/it
Apostrophe als die einzigen Escape-Fälle - der erste Skriptlauf doppelt-escape sie, der
Ressourcen-Compiler fing es, der zweite Lauf fixte). Kein Test pinnt die Werte (Katalog-Zahlen
und Sektionen unverändert), UiLocaleConsistencyTest grün (gleiche Namen, keine Platzhalter),
volle Suite 2.620 grün (0 Fehler), assembleRelease grün. Derselbe unveröffentlichte 1.5.53-Slot -
kein Bump. Commits: (a) Strings, (b) Docs (dieser Abschnitt + die Topics-Zeile + der
Progress-Eintrag). Push rides the user.
