## §692 - der Tippzonen-Seed deckt jede Taste des Likelihood-Wettbewerbs: die Funktions-Tasten der Buchstabenseite ziehen ein, der Kalibrierungs-Screen sieht das Live-Layout, fehlende Seeds werden nachgereicht, die gelernte Varianz bekommt ihren Deckel (code round, D-656)

Der Report (2026-12-17, die D-649-Folgerunde): Backspace lasse sich anfangs kaum auslösen - der Nutzer
hacke dauernd auf die Taste und nichts passiere; schnell sammelten sich fake-Tippfehler auf diesen
Tasten an und die Tippzonen bluteten auf die Nachbartasten über, die damit selbst schlecht bedienbar
wurden. Die Kernfrage: Lernalgorithmus generell kaputt, oder alles nur Folge des super schlechten
initialen Seeds? Der Codebefund trägt den Verdacht exakt: D-649s Konvergenz (Anker + Rückfeder + Kappen)
ist für GESEEDETE Tasten korrekt; die berichtete Dynamik beginnt im Initialzustand. Drei Tasten standen
strukturell ohne Seed da: die Apostroph-Taste, weil der Kalibrierungs-Screen nie Apostroph-Modus/Tipp-
Sprache empfing (auf deutsch gepinnten Geräten war die Taste im Kalibrierungs-Layout gar nicht da, und
restore() ERSETZT das Modell - der Snapshot trug kein c:'), und Backspace/Enter, weil charKeyGeometry()
pauschal auf KeyCode.CHAR filtert. Ein seedloser Kandidat tritt dem Wettbewerb mit enger Default-Gauß-
Glocke (0.6 sigma, Mittel in der Mitte) gegen pattern-weite Nachbar-Glocken an und verliert die Ent-
scheidungslinie INNERHALB der eigenen Tastenbreite ab dem ersten Tap; jeder verfehlte Tap wird unter
dem GEWINNER trainiert (die D-649-Rückfeder kann das nicht heilen - sie feuert nur im eigenen record(),
und die Opfer-Taste bekommt nie Taps); die Absorber-Taste inflatierte zudem ihre gelernte Varianz ohne
Obergrenze (der einzige Kanal ohne Deckel) und kaufte sich damit permanent weiteres Territorium.

DIE MASSNAHMEN. M1: die neue seedGeometry() = char keys + die Buchstabenseiten-Funktionstasten (SHIFT,
DELETE, SYMBOL, EMOJI, ENTER) - jede aimierbare Taste außer der Leertaste (die resolved geometrisch
zuerst, D-27); die Referenzstatistik (Tastaturbreite, Reihen-Spanne, Median-Halbbreite) bleibt über der
CHAR-Untermenge gerechnet, sodass der Seed jeder bestehenden Taste byte-identisch bleibt (Unit-Test
festgenagelt). M2: der Kalibrierungs-Screen schiebt denselben Apostroph-Modus/dieselbe Tipp-Sprache wie
der Service (LayoutRegistry.kindFor mit dem D-615-Explicit-Switch), damit der Seed-Snapshot das Live-
Layout sieht. M3: fillMissingSeedStats - die Live-View füllt für jede Taste der aktuellen Seed-Geometrie
ohne eigene Stat das PatternSeed nach (Nur-Lücken-Füllung; gelernte/fransete Tasten werden nie angetastet;
UNKNOWN füllt nichts); Bestandsinstallationen holen Backspace/Enter beim ersten Tastaturstart und die
Apostroph-Taste beim ersten Englisch-Tippen nach - ohne Reset. M4: VARIANCE_CEILING_FACTOR = 2.0 - die
gelernte Varianz wird auf 2x der eigenen Prior geclampt (Seed-Streuung wo installiert, geometrischer
Fallback sonst); das extreme Ausbluten wird Konstruktionseigenschaft; die T-06-Ellipse liest über
effectiveVariances jetzt dieselbe Clamp-Logik wie resolve (D-236-Präzedenz: die Visualisierung zeigt,
was resolve tut). Der bewertete und verworfene Record-Gate-Entwurf (Taps tief im Rect eines anderen
Keys nicht trainieren) hungert echtes Schreib-Bias aus und bleibt gestrichen.

DER NUTZER-NACHFRAGEN-ADDENDUM (Punkt und Komma): beide sind seit D-68 immer geseedet gewesen (CHAR-
Tasten) - ihre Lücke ist die Spiegel-Seite desselben Befunds: D-235 hält ihr Seed bewusst auf Referenz-
Halbbreite (die Verbreiterung darf sich keine größere Zone erspielen), während die ungeseedten Nachbarn
(!?# links am Komma, Enter rechts am Punkt) mit 0.6 sigma der EIGENEN verbreiterten Halbbreite antreten
- breiter als das gezielt knappe Seed der Nachbartaste - und fressen deren Außenkanten. M1s Regel (jede
aimierbare Taste geseedet außer der Leertaste) löst genau das: Enter ist als Punktnachbar abgedeckt,
!?# und die Emoji-Taste kommen hinzu.

Tests: PatternSeedTest +3 (die Invarianz der Bestands-Seeds, die Funktions-Tasten-Formen je Muster, die
leere-Referenz-Wache), OffsetModelTest +6 (Varianz-Deckel über Seed-Prior/geometrischen Prior, der
unveränderte Floor, die Nachfüllung nur fehlender IDs + Idempotenz + UNKNOWN-Wache, der Resolve-Kontrast
ungeseedet vs. geseedet am Randtap gegen den weiten Voll-Reichweiten-Nachbarn). Volle Suite grün (Debug-
Variante, 2551 Tests, 0 Fehler). En route: der D-32-Nachzieher - SettingsHierarchyRoboTest erwartete noch
den alten 320-ms-Default (der eigene D-32-Commit hatte die Suite rot gelassen) - eigener Commit vor der
Docs-Runde. Keine Settings, keine Strings, kein C++. Bump 1.5.44/729 fährt im eigenen Abschluss-Commit.
Push fährt der Nutzer.
