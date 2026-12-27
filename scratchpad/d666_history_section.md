## §701 - D-666: the emoji panel reorg - one personal list, favorites first, the tone switcher, the recents gone (round built, device acceptance pending)

The device feedback to D-664/D-665 (2026-12-20), wörtlich die Idealvorstellung des Nutzers in der
Planungssitzung: die aktive Kategorie war nicht erkennbar, die D-664-Chip-Zeile unverständlich,
die Hauttöne standen "alle nebeneinander - die Masse sehr unüberschaubar", der D-665-Langdruck las
sich als "irgendein Effekt" ohne erkennbaren Zweck, und die Recents-Liste überschnitt sich mit den
Favoriten - "Ich brauche nur eine Favoriten-Liste." Der Plan (`emoji-panel-reorg.md`, PLAN FINAL)
bündelte die Bewertung und die §0-Calls (Seed = 👍 😉 😀 😂 ❤️ 🙏, die Zahlen 2/14/60, die alten
D-665-Favoriten verworfen + frischer Seed) und wurde in drei Code-Commits umgesetzt.

**(a) Favoriten V2.** `FavoriteEntry(emoji, count, lastUsedDay)` - der Nutzungszähler ersetzt die
MRU-Toggle-Liste: `recordUse` lässt Favoriten nur durch Nutzung wachsen (Eintritt unsichtbar bei
Zähler 1, sichtbar ab 2 - die W-02-Präzedenz, "ein Einmal-Exot kommt nie nach vorn"), `visible`
rankt nach der D-411-Halbwertszeit (count × 0.5^(idleDays/14), HALF_LIFE_DAYS = 14, Ranking-only -
der gespeicherte Zähler bleibt roh, das D-411-Muster), `sweep` verjährt nach 60 Idle-Tagen
schwächste-zuerst - aber nie unter die Floor-Regel n = 6 (der Nutzer-Gegenvorschlag statt
Seed-Flag: "die Favoriten einfach nie auf weniger als genau n zusammenschrumpfen (außer ich lösche
sie explizit)" - die aktuellen Top-n verfallen nie, kein Flag, keine Immun-Zweige; ein gelöschter
Bestand füllt sich nur wieder durch Nutzung), Kappe 64. Der Seed (die drei Nutzer-Picks + die
Unicode-Statistik-Anker, Zähler 8) wird als GANZ NORMALE Entries beim ersten leeren Stand
geschrieben - Store-seitig gepinnt wie der Sweep (idempotent je Tag, veränderter Stand wird
zurückgeschrieben); der alte D-665 String-Array-Stand und jeder korrupte Wert seeden statt zu
crashen (Call 3: der unreleased Zwischenstand ist verworfen). Der Ton-Key (0..5) wohnt
gerätelokal in derselben Prefs-Datei.

**(b) Die Panel-Neuordnung.** Der 🌟-Tab ist dauerhaftes Bar-Mitglied (der Seed deckt den
Leerstand), das Panel öffnet JEDES Mal auf Favoriten (`showFavoritesTab()` aus `setSurface(EMOJI)`
- kein Zustands-Gedächtnis über Öffnungen), und der gewählte Tab trägt Rahmen + Füllung
(`framedTabBackground`-Paar, D-644) - die Suche bleibt die dauerhaft gerahmte, nie ausgewählte
Aktion (D-318). PEOPLE_BODYs D-664-Chip-Zeile ist durch die Ton-Zeile ersetzt (✋ + die fünf
Ton-Hand-Glyphen in der FE0F-loosen RGI-Schreibweise des Datensatzes, Tags tone:0..5, der
selektierte Chip geframt - null neue Farben, null neue Strings), und ihr Grid zeigt die
Ton-Familien-Dedup: eine Zelle je Ton+FE0F-stripped Key. **402 Zellen auf dem echten Datensatz -
bewusst nicht die Plan-419:** die Roh-Zählung der Facts-Skripte (419 distinkte ton-stripped Keys)
doppelt-zählt exakt die 17 FE0F-Quirk-Basen, deren FE0F-loosen Ton-Formen (🖐🏻-Klasse, die RGI
trägt dort kein FE0F) mit der FE0F-Basis (🖐️) verschmelzen müssen - sonst belegt die Klasse zwei
Zellen (🖐️ UND 🖐🏻) und der Umschalter zeigt dasselbe Emoji doppelt. Die Rechnung geht
exakt auf: 308 normale Familien + 17 Quirk-Familien (je eine Basiszelle) + 58 echte Ohne-Ton + 19
Zwei-Hand-Familien (Handschlag/Küssende/Hände-Halten, deren 20/25 Ton-Kombinationen keine
eindeutige Einzelton-Variante haben - ihre Zellen re-tonen nicht, ein dokumentierter Rand) = 402.
Ein Ton-Wechsel tauscht nur die sichtbaren Zelltexte in place (Zellzahl/Reihenfolge konstant,
Scrollposition stabil per Konstruktion, der D-664-Zell-Reuse trägt ihn), Commits schicken die
ANGEZEIGTE Variante (der Zell-Tag trägt die tonierte Sequenz), und der Ton überlebt Tab-Wechsel
und Neustart (Store-Key). Der Long-Press lebt nur noch im Favoriten-Grid (Kategorie-Zellen sind
wieder plain Tap-Ziele), und das PEOPLE_BODY-Tab-Icon ist 👋 - die Geräte-Beobachtung "Smiley mit
Haaren als Repräsentant" war das alte 🧑-Tab-Icon, kein Grid-Eintrag (die Facts-Runde hatte das
schon verifiziert; jetzt folgt der Icon-Wechsel).

**(c) Der Lösch-Fluss und die Recents-Räumung.** Der Favoriten-Long-Press armiert den
Takeover-Chip `<emoji> · "Löschen bestätigen"` (der Nutzer-Wortlaut; EN "Confirm delete"; ein neuer
String × 32 Locales, CRLF-erhaltend per Skript): das `FAVORITE_DELETE`-Kind trägt das Confirm-Rot
+ Bold der D-488/D-606-Maschinen (keine neue Farbe), wird über die showSuggestions-Takeover-Branch
re-assertiert (die D-657-Lektion: ein nackter Push überlebt die Echo-Renders keine halbe Sekunde)
und ist bewusst NICHT in STALE_BAR_WORD_KINDS (er wirkt auf den Favoriten-Speicher, nie auf
Composing). Der Tap ist der EINE Write - raus, auch unter die Floor hinein (ein gelöschter Seed
kehrt später als normaler Zähl-Entry zurück, wenn die Nutzung ihn verdient); verworfen wird von
jedem Tab-Wechsel (das Panel bekommt den OnTabSwitchListener), vom Panel-Schließen (setSurface weg
von EMOJI), vom Feldwechsel (onFinishInput) und von jeder anderen Leisten-Nutzung; ein Pending,
nie eine Liste. Die Recents sterben end-to-end nach dem M5-Muster (toter Code raus, kein Behalt-
für-vielleicht): `RecentEmojis.kt`, `RecentEmojiStore.kt`, `RecentEmojisTest` gelöscht, das
Service-Feld, die Ladestelle und der Commit-Dreiklang entfernt - die Uhr ist weg, der Stern ist
die eine Liste. `EmojiDataset.subgroupBlocks` bleibt im Modell (die Subgroup-Spalte ist
Builder-Validierungsausgabe, nur der Panel-Konsum endet - bewusst, per Plan §3.5).

**Tests:** `FavoriteEmojisTest` V2 (Zähler, unsichtbar@1, Kappe-Verdrängung, Schwelle 2, das
Halbwertszeit-Überholen "der neu oft Benutzte überholt den alten Vielnutzer", Sweep-Grenze 60
inkl. Floor-Stopp und "alle n selbst verfallen", Seed-Zusammensetzung/Reihenfolge, Löschung
unter die Floor), `FavoriteEmojiStoreRoboTest` V2 (Format-Roundtrip, Seed-on-Empty mit
Persistenz-Check, korrupt -> Seed, D-665-Format -> Seed, Sweep mit Zurückschreiben, Ton-Key +
Clamp), `EmojiPanelViewRoboTest` neu geschrieben (Tab-Bar-Glyphen 🔍🌟+9, showFavoritesTab
selektiert, Frames + Ent-Rahmung + Skin-Überleben, People-Dedup inkl. FE0F-Quirk-Merge,
Ton-Swap bei konstanter Länge/Reihenfolge, die angezeigte Variante als Commit-Tag, Ton-Zeile nur
im People-Tab, Ton-Überleben über den Tab-Roundtrip, der Tap-Schutz beim Favoriten-Update,
Lösch-Long-Press nur im Favoriten-Grid mit konsumierter Geste, Tint je Zelle). Der Service-Glue
(Arm/Tap/Discard) bleibt harness-frei nach der Hauskonvention. Volle Suite grün je Commit ((a)
2.618, (b) 2.625, (c) 2.619 - die sechs Recents-Pins sind mit ihren Subjekten gestorben),
`:app:assembleRelease` grün. Bump 1.5.53 (738) als eigener Commit vor dem finalen Build.

Geräteläufe (Plan §7): das Panel öffnet auf Favoriten mit den sechs Vorbelegungen und klar
gerahmtem Tab; ein Einmal-Exot erscheint nie auf Platz 1 und ist ab zwei Einsätzen drin; nach 60
Tagen Nichtnutzung fliegen Einträge raus - die aktuellen Top-6 nie; der Long-Press-Chip löscht
(auch unter die 6 hinein), jede andere Bedienung verwirft ihn; der People-Tab zeigt 402 Einträge,
jedes Emoji einmal, die Ton-Zeile färbt ohne Scroll-Sprung, der Ton überlebt Neustart und der
Commit schickt die gezeigte Farbe; die Suche zeigt weiterhin alles, keine Uhr mehr, 🌟 ist die
eine Liste. Device acceptance pending - der Plan bleibt bis zur Bestätigung in `doc/plan/`. Push
rides the user.
