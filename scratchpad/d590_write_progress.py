import io, re

p = 'doc/books/AdaptKey-Progress.md'
lines = io.open(p, encoding='utf-8').read().split('\n')
idx = [i for i, l in enumerate(lines) if l.startswith('- **D-590 [Lemma-Family Ranking]')]
assert len(idx) == 1, idx

entry = (
    '- **D-590 [Lemma-Family Ranking] - RESOLVED (2026-11-29, §604; bump 1.3.46/646 + Release-APK, '
    'Commit + Push über den Nutzer): das chip-only Lemma-Familien-Erbe - die §4-2-Paarung zu D-589s Purge. '
    'Mechanik: eine chipScore-Completion-Wurzel neben der score-Schar im DictionarySuggestionProvider '
    '(max(own, β·F(lemma)), β 0,1, Cap 5.000 - unter jedem kuratierten Floor; die D-583-Kontraktions-Floors '
    'sitzen bei 6.000), erbt NUR in den Completion-Pfaden (Literal-Präfix, D-328/D-453-Eskalationen, '
    'D-116-Compound); NICHT im Fuzzy-Pool (D-12/D-117 bleiben scoreWithCost), NICHT auf Fold-gleichen '
    'Exakt-Flächen (extraLength 0 = der D-558-Slot bleibt own-basiert), NICHT in den stillen Pfaden '
    '(bestCorrection/diacriticRestoration auf plain score, Plan-Pflicht "stille Korrektur bleibt '
    'own-frequenz-basiert"), CorrectionConfidence unberührt - die komplette no_silent/silent_off-Klasse ist '
    'per Konstruktion unverändert und exakt re-verifiziert. Guardrails: kein Erbe über PROPER_NOUN-Familien, '
    'kein Selbst-Link-Erbe; β/Cap als "considered starting point" in der not-yet-device-tuned-Klasse von '
    'FUZZY_COST_DECAY/PREFIX_LENGTH_DECAY dokumentiert (M2-Harness allein retunabel). Kalibrierungs-Geschichte '
    '(zwei gemessene Kreuzungen, beide strukturell gefixt, nie per Schwelle weggedrückt): Cut 1 (Cap 10.000, '
    'Erbe in allen Chip-Pfaden) ließ das Alltagsnomen Macht (4.839, Lemma machen) mit ~9.386 Erbe das '
    'kuratierte Kontraktions-Chip mach\'s (6.000) aus den @3-Slots drängen -> Cap 5.000; Cut 2 bewegte trotz- '
    'dem noch zwei Kontraktionsfälle über die Link-Junk-Klasse: die Fold-gleiche Exakt-Variante Machs '
    '(own 20, Lemma Mach 3.000) sprang über mach\'s, der Fuzzy-Nachbar Siebs (18, Lemma sieben 3.644) über '
    'sieh\'s -> die Completion-only-Eingrenzung fixt beide strukturell; final ist JEDER bestehende Floor '
    'Vorher=Nachher byte-exakt (greeting 96 @1, particle 100, gap_lexicon 100, compound 75/91/100, '
    'Kontraktion 20/70/90, contraction_case @3 100, chip_pin 100 @1, silent typo_chat 0,68/1,00, '
    'typo_common 0,78/0,70, silent_pinned 2/2, silent_off 2/2, safe_known 46/46, veto_en 8/8, '
    'blacklist_waiver 2/2, umlaut 10/10, nextword_chat @12 100). Ehrlichkeits-Befund: der Plan-Beispiel-Fall '
    'kämen (52) trägt seit D-586/D-589 KEINEN Lemma-Link mehr - das Erbe liest die D-412-Spalte, wie die '
    'Daten sie liefern (kein Minting, D-568-Lektion), kämen misst Vorher=Nachher (kamen 4.198 fold-equal '
    'Cost 0 bleibt vorn); der Nachzieh-Hebel ist eine kleine Link-Vervollständigungs-Datenrunde '
    '(Pack-61-Fenster, Review-Listen-Pflicht), die die kämen-Klasse ohne Code-Änderung aktiviert '
    '(Erbe 482 > 42) - und dieselbe Link-Junk-Klasse (kriegen→Krieg, lebst→Leben) ist ihr zweiter '
    'Arbeitsposten: vererbbare Links verdienen eine Hygiene-Passage, bevor ein künftiges β höher geht. '
    'Gemessen: Probe über alle 38 gelinkten Low-Own-Kandidaten (Lemma ≥ 5.000, own ≤ 200, getippt = Wort '
    'ohne die letzten zwei Zeichen): 15 Ränge hoch, 0 runter (Universitäts 5→2, Endes 5→2, Rahmens 3→2, '
    'Entwicklungs 3→2, Oktobers 5→3, Novembers 4→3, Bereichs 4→3, Standes 9→5, Hallos 7→4, gehöre 9→6, '
    'lebtet/lebtest 5→4); Golden-Set 241 → 252 (lemma_family 11 Chip-Fälle, Vorher 18 % @3 → Nachher '
    '63 % @3, @12 27 % → 100 %, Floor 45 % @3), 7 neue D-590-Guardrail-Unit-Tests (Lift, PROPER_NOUN-Guard, '
    'Cap, Fold-Exakt-Guard, Fuzzy-Guard, Unlinked-/Self-Link-No-Op); Gates PASS beide Cuts, Suite grün '
    '(beide Varianten); reine Code-Runde: keine Daten, kein Pack, kein Reseed, keine Catalog-Änderung '
    '(M8-Pin n/a), KEINE Ledger-Buchung (Guide §7c Regel 7 - das Erbe fährt sprachneutral in jedem Build, '
    'die Familien-Massen bleiben je Pack eigene künftige Q-Arbeit); D-589-Followup-Beobachtung '
    '(dakne-Gibberish-Fallback zeigt seltene Nomen) gemessen unverändert - danke (15.000, unlinked, ≥ Cap) '
    'kommt nie ins Erbe-Pool und bleibt hinter demselben chipOfferThreshold wie zuvor, die Lücke bleibt '
    'M2-Konstanten-Tuning-Material (chipOfferThreshold), nicht M10. Geräte-Oberfläche benannt: seltene '
    'Flexionsformen beim Tippen ihres Präfixes - "Universitä" (Universitäts), "Oktobe" (Oktobers), "Rahme" '
    '(Rahmens), "Stand" (Standes), "Ende" (Endes); Gegenprobe der Regressionssicherheit: die '
    'Kontraktions-Chips (mach\'s, sieh\'s, geht\'s-Klasse) tippen wie zuvor, dur→dir, mut→mit, dont→don\'t, '
    'aks→als unverändert.'
)

lines[idx[0]] = entry
io.open(p, 'w', encoding='utf-8', newline='').write('\n'.join(lines))
print('Progress D-590 entry rewritten.')
