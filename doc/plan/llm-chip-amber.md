# AdaptKey — Plan: LLM-Chips Amber (Herkunfts-Färbung)

**Status: OFFEN — Planung (2026-12-10); Reihenfolge-Chip 13 der erweiterten Runde (Chip 10/D-641 bleibt
bewusst für den Schlussakt geparkt — diese Runde ist zugleich dessen visuelles Fundament), Umsetzung noch
nicht begonnen.**

Origin: Nutzer-Anfrage (2026-12-10): „Jeder Chip, der vom LLM kommt, soll Amber gefärbt werden, damit ich
erkennen kann, dass er nicht aus dem dict oder den learnt words kommt."

---

## 0. Kurzfassung

- Jeder Mini-LLM-stämmige Chip bekommt eine **Amber-Färbung** — als visuelle Herkunfts-Kennzeichnung gegen
  die Wörterbuch-/Gelernt-Chips. Der Mechanismus muss am Tier-3-Merge/Render-Naht die Herkunft kenntlich
  machen und die Färbung skin-bewusst anwenden.
- Bewusste Spanne zur D-624-Designentscheidung: „Suggestion stays origin-free" (damals: der Tier-3-Tip
  triggert am Refine-Ereignis, nicht an einer Herkunfts-Eigenschaft). Amber braucht Herkunfts-Sichtbarkeit
  — zumindest für das Rendering. Der Chip entscheidet die schmalste Form: (a) Origin-Feld auf `Suggestion`
  (breiter, berührt die origin-free Pins) oder (b) der Orchestrator/Merger liefert die tier-3-Stämme als
  flankierende Info (Menge der Surfaces), die der Service der Leiste zur Färbung mitgibt — `Suggestion`
  bleibt rein (Empfehlung).
- Färbung skin-bewusst: die Chips werden seit PR 30 in-place über die Skin-Palette umgefärbt (D-644-Skins,
  `chipTextColor`-Weg) — Amber kommt als neues Farb-Semantik-Paar je Skin (hell/dunkel) nach dem
  D-564-Präzedenz (Feature-Tip-Violett).
- Farbkollisions-Check ist Pflicht: die Leiste hat etablierte Farb-Semantiken (Blau = Verbatim, Grün =
  Gelernt/Confirm, Orange = „läuft"-Klasse, Rot = Entscheidung, Violett = Feature-Tip) — Amber muss sich
  vom bestehenden Orange deutlich absetzen; der Chip prüft die tatsächliche Orange-Nutzung im Code und
  dokumentiert die neue Semantik in den Büchern.
- Wirkkreis: jeder tier-3-stämmige Chip (heute die Completion-Refines; automatisch auch die Next-Word-Chips
  des D-641-Schlussakts später). Kein Setting, kein eigener Tip (die Färbung ist die Selbst-Erklärung;
  Feature-Katalog-Zeile prüfen).

## 1. Befund (Analyse 2026-12-10; Chip re-lokalisiert vor dem Anfassen)

- Tier-3-Chips entstehen in `Tier3Orchestrator`/`SuggestionMerger.merge` und landen über
  `applyTier3Outcome` in der Leiste; `Suggestion` trägt heute keine Herkunft (D-624-Entscheidung, dort mit
  Begründung dokumentiert).
- Rendering: `SuggestionBarView` bindet Chips in-place um (PR 30 `ReusableChip`/`bindChip`, Tag-basiert) und
  färbt über die Skin-Palette — jede neue Farb-Semantik muss durch denselben Weg (kein fixer Farb-Literal in
  bindChip), sonst bricht sie unter den Nicht-Classic-Skins (D-644, gerätebestätigte Skin-Chip-Farben sind
  gepinnt in SkinViewsRoboTest/SuggestionBarChipReuseRoboTest).
- Der Feature-Tip hat als letztes neues Farb-Semantik-Paar den Weg vorgebaut: Farbpaar hell/dunkel +
  GradientDrawable-Kapsel (D-564) — Amber folgt diesem Muster, nur eben skin-palette-getrieben statt
  ressourcen-fix.

## 2. Umsetzung

1. Herkunfts-Kanal: Empfehlung Variante (b) — das Merge-Ergebnis trägt die tier-3-stämmigen Surfaces (oder
   Indizes) als flankierende Info bis zur Leisten-Injektion; `Suggestion` bleibt origin-free, die
   D-624-Pins bleiben grün. Falls der Chip bei der Verifikation feststellt, dass (b) die Pipeline zu sehr
   verbiegt, dokumentiert er (a) als begründete Ausnahme mit angepassten Pins — Entscheidung mit Begründung
   in den Plan.
2. Amber als Farb-Semantik: Skin-Palette-Feld (`chipColorLlm`-Klasse) je Skin (hell/dark je Palette),
  Fallback-Konstanten für Classic nach D-564-Tonlage; Abstands-Check gegen das bestehende Orange im Code
  (konkrete Farb-Werte gegen die Orange-Semantik gegenüberstellen, Abstand dokumentieren).
3. `bindChip`-Weg: tier-3-markierte Chips bekommen die Amber-Rolle vor der Palette angewandt — identisch zum
   bestehenden Farb-Rollen-Fluss (Verbatim/Confirm/…), damit In-Place-Reuse und Skin-Wechsel weitergreifen.
4. Tests: Orchestrator-/Merger-Pins (tier-3-stämmige Surfaces sind markiert, Nicht-tier-3 nie), Skin-Pins
  (Amber je Skin, Skin-Wechsel behält die Rolle), die origin-free Pins bleiben unverändert grün (Variante b).

## 3. Docs, Nummern, Commits, Version

- Topics-Zeile D-648 im Einführungs-Commit gebucht; History § + Progress D-648 am Rundenende; Farb-Semantik
  (Amber = LLM-Herkunft) im Spec/Feature-Katalog-Addendum festhalten.
- **`rules/version-bump.md` lesen und befolgen:** ein Abschluss-Bump als eigener Commit NACH grüner Suite
  (beide Varianten), VOR dem Device-Glance-Build (Zahlen aus `app/build.gradle.kts` ablesen; Planungsstand:
  1.4.46/682).
- Plan-Verschiebung nach dem etablierten Muster (Geräteabnahme ausstehend → IMPLEMENTIERT-Header, Plan
  bleibt in `doc/plan/`; nach Nutzer-Bestätigung `git mv` nach `done/` mit ABGESCHLOSSEN-Header).
- Gerät: Modell installiert + C-06 aktiv → ein Wort tippen, das LLM-Refines auslöst → die LLM-Chips stehen
  amber, Wörterbuch-/Gelernt-Chips unverändert; Skin-Wechsel (Classic ↔ Gboard-Stil) hält die Rolle;
  dunkles Theme liest sich sauber.
