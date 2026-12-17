- **D-655 [Chip Tap Smear Rescue - die Vorschlagsleiste bekommt die Smear-Philosophie des TastenkÃ¶rpers:
  jede Bar-Claim (G-04/D-247 Papierkorb-Zug, D-488/D-606 Reject, D-144 Dismiss) und der native
  Horizontal-Scroll gaten jetzt an der 44-dp-Richtungsgrenze (die Welt des per-key-Floors, D-631/D-632)
  statt am System-Touch-Slop (~8 dp), und ein Release unter dem Floor, das auf einem Chip anfing,
  synthetisiert die Annahme - die ReleaseTap-Spiegelung der Leiste; die bewussten Gesten behalten ihre
  exakten Arm/Confirm-Schwellen (48/96/110 dp), der dokumentierte D-488-Tap-Fallback unter der
  Reject-Arm-Schwelle wird repariert, barDown/barClaim/barTap-Zeilen (D-631-Stil, Tag AdaptKeyTouch)
  machen verpasste Chip-Taps beweisbar] - IMPLEMENTIERT (2026-12-17, History Â§691): der 2026-12-14-Log
  (die Chip-Annahme "Irgeny" -> "Irgend" hinterlieÃŸ NULL Touch-Spuren - die Leiste war ein Blinder
  Fleck) trug den Klassenbeweis: derselbe 44/43-px-Diagonal-Smear, den der TastenkÃ¶rper still als Tap
  rettete, tÃ¶tete auf einem Chip die Annahme lautlos. Der Codebefund schÃ¤rfte die Mechanik: JEDE
  Claim griff am Touch-Slop (~21 px auf dem GerÃ¤t), tÃ¶tete damit den Chip-Klick und committed bei
  Release unter der eigenen Arm-Schwelle NICHTS - plus der interception-freie Todespfad (Finger
  verlÃ¤sst Chip-Bounds + Slop, die Press stirbt, niemand besitzt das Release). Fenster: 21-115 px
  Smear = auf dem Chip tot, auf der Taste Tap - die ~5x-Asymmetrie hinter "vermeintlich einen Chip
  angenommen". Die Umsetzung: der Floor als Claim-Niveau fÃ¼r alle drei Claims + den Background-Fallback,
  unter dem Floor returniert der Intercept FALSE ohne super (kein Mikro-Scroll, der D-64-Race-Sinn
  bleibt - ab dem Floor laufen die vertikalen Claims vor super), und die Rescue: dispatch-seitig wird
  der Chip unter der DOWN-Position gemerkt, das Release entscheidet gepostet HINTER View's gepostetem
  mPerformClick (der erste Synchron-Versuch flog der bestehenden ChipReuse-Suite um die Ohren -
  Doppel-Annahme bei jedem plainen Tap, View postet den Klick, er ist kein synchroner Code), mit
  Generations-Token gegen das schnelle Doppel-Tap-Fenster; Urteile clicked/claim_owned/pointer_lost/
  over_floor/item_changed/rescued, GENAU eine Annahme je Tap; der Tag+Parent-Check hÃ¤lt den
  setItems-touchActive-Vertrag (Chips-Austausch mid-gesture blockt die Rescue, Same-Item-Refresh
  erhÃ¤lt sie). Neue Robo-Suite SuggestionBarTapRescueRoboTest (13 Pins: beide Rescue-Pfade, der
  No-Double-Fire-Tap, der Ã¼ber-Floor-Flick, Trash/Dismiss unverÃ¤ndert, der reparierte D-488-Fallback,
  der D-495-TÃ¶tungsfall, beide Mid-Gesture-Refresh-FÃ¤lle, der Verbatim-Chip). Volle Suite grÃ¼n
  (Debug-Variante). Keine Settings, keine Strings, kein C++. Bump 1.5.43/728 fÃ¤hrt im eigenen
  Abschluss-Commit. GerÃ¤te-Runde des Nutzers steht aus (Plan `chip-tap-rescue.md` Â§6-Checkliste:
  normale Taps wie gehabt, das gemeldete Smear-Repro hÃ¤lt jetzt, die bewussten Gesten unverÃ¤ndert,
  der horizontale Scroll startet erst nach ~44 dp - gewollte Deadzone, die barDown/barClaim/barTap-
  Zeilen begleiten einen etwaigen Rest-Repro). Push fÃ¤hrt der Nutzer.
