# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-646/D-647 docs pass: History section 643 (appended), Progress entries D-646 + D-647
# (inserted in the batch position after the D-642 entry, before D-645), and the plan's status
# header flipped to IMPLEMENTIERT with the device acceptance pending. Byte-level, LF-preserving
# (both books verified LF-only before and after).
# Run from the repo root: python scratchpad/d647_docs.py

from pathlib import Path
import sys

sys.stdout.reconfigure(encoding="utf-8")

HISTORY = Path("doc/books/AdaptKey-History.md")
PROGRESS = Path("doc/books/AdaptKey-Progress.md")
PLAN = Path("doc/plan/double-shift-case-round.md")

for p in (HISTORY, PROGRESS, PLAN):
    data = p.read_bytes()
    assert data.count(b"\r\n") == 0, f"{p}: not LF-only"
    print(f"{p}: LF-only verified ({len(data)} bytes)")

HISTORY_SECTION = """## §643 - the retroactive double-shift case change migrates the learnings, plus its two tips (implementation round, device acceptance pending)

The round (order chip 12 of the extended batch; chip 10 = D-641 stays deliberately parked for the
finale) implements plan `double-shift-case-round.md`: two halves over the same gesture, the
after-the-fact case change via double-tap on Shift.

Origin request (2026-12-10), the user's own words: "Wenn ich ein Wort nachträglich mit doppel Shift
im Case anpasse, müssen die Learnings und Bigramme angepasst werden. Heißt: Unlearn auf dem
vorherigen Case und Learn auf dem neuen." - and for the tips: a tip of the day when the case is
changed retroactively, plus one armed at the first retroactive reclaim teaching exactly that trick,
suppressed when the case change is performed directly. The books' addendum: the request's
"Leanings" read as "Learnings"; touch zones are per-key and case-foreign - deliberately not part of
this migration.

Befund re-localized against 1.4.46/682 (the chip re-verified before touching anything): the
double-tap path lives in handleShift -> toggleWordStartImmediate -> flipFirstInComposing
(WordEndShift.flipFirst) and changed ONLY the text - the case-locked token commits verbatim
(commitVerbatim -> learnWord), and learnWord's LEARNED branch reinforces the entry with its own
already-established casing fixed, so a learned "msci" stayed "msci" no matter how often the user
flipped the text to "MSCI": the reported gap. The override territory (D-264/D-439's deliberate
different-cased learnings, D-606's "Groß gelernt" chip + case-sensitive blacklist_casing), the
D-639 stock purge (user_edited rows survive), the fold-keyed PendingLearnStore (verified
word.lowercase() - pending counts are case-blind) and the fold-keyed bigram/trigram tables with
canonicalWordFor (learned ?: bundled) resolving the surface were all confirmed in place; the tip
channel (FeatureTipId/FeatureTips/FeatureTipStore) covers everything generic, and
reclaimWordAtCaret is the single funnel behind the manual Reclaim chip, the reactive caret-move
reclaim and the backspace reclaims.

User calls (2026-12-10, bundled, before the affected parts were built): (1) the bundled-word flip
learns the new casing DIRECTLY (the plan's recommendation accepted - the double-shift is stronger,
more explicit intent than the silent typing D-606's confirmation was invented for; no chip over the
flip-created override); (2) the tip texts approved with the German wording adjusted - "groß/klein"
instead of "den Case", Tip A in the short shape, Tip B in the alternative shape.

Implementation - D-646 (5ca12b69): new CaseLearningMigration (dictionary package, Sqlite-typed like
LearnedStockPurge's sweep parameter) with four documented outcomes: branch 1 recases an existing
learned entry atomically (recaseLearnedWord + markLearnedUserEdited - the editor-Save pair;
frequency, tags, lemma carried, last_touched refreshed) and the user_edited stamp is the D-639
purge's protection when a FUTURE pack ships the new spelling exactly (the recast surface differs
from today's bundle by construction - a surface equal to the bundled one is branch 3 instead);
branch 2 learns a bundled word's deliberate new casing as an explicit D-264/D-439 override in one
learn() write (seed frequency 1, no n-gram context of its own, the same stamp; still learned over a
D-606 casing veto - the veto scopes to silent promotions, the hand flip is the later stronger
decision - but never over the word-level blacklist: a permanently rejected word stays rejected);
branch 3 is the reverse move - an override present and the flip returning to the bundled casing
deletes the entry via forget(), deliberately with NO blacklist entry (a take-back is not a
rejection); branch 4 (neither bundled nor learned, or the row already carrying the new casing)
writes nothing and is documented. Bigram/trigram rows stay put in every branch (fold keys;
canonicalWordFor resolves the new surface, branch 3 falls back to the bundled surface),
PendingLearnStore untouched. Service: toggleWordStartImmediate captures the pre-flip token and
queues migrateLearnedCasing after the genuine flip - the decision read waits under
dictionaryWriter.awaitWritesTouching (the learnWord/D-606 await convention), the migration runs as
ONE write task in one non-exclusive inWriteTransaction, ordered with every other dictionary write
(PR 33's writer) so the commit's own learnWord reinforcement lands behind it via its own awaitIdle;
the milliseconds-lived in-memory bootstrap store is skipped and documented.

Implementation - D-647 (67f9b15a): two FeatureTipId entries on the generic channel with the
D-619/D-632/D-642 arming shape. CASE_CHANGE arms in toggleWordStartImmediate after the migration
call of the genuine flip; RECLAIM_CASE arms at the first successful retroactive reclaim -
reclaimWordAtCaret's success tail after its own refreshSuggestions, whatever path performed the
reclaim (the manual Reclaim chip, the reactive caret-move reclaim, the backspace reclaims all funnel
through the one function). The Nutzer-Vorgabe suppression: once the case change has been
demonstrated directly (the CASE_CHANGE tip has fired), the reclaim tip never arms - the
demonstration replaces the lesson - implemented as the pure DoubleShiftTipPolicy over the fresh
FeatureTipStore.isShown(CASE_CHANGE) read (never cached, the feature-overview reset works without a
restart), and the double-shift's own internal reclaim passes fromDoubleShift so the mid-action
reclaim can never arm Tip B for the very flip the user is performing right now.

Strings and tests: d647_tip_case_change_chip + d647_tip_reclaim_case_chip in all 32 locale
strings.xml (EN + DE wording per the Nutzer-Call, the 31 translations via scratchpad/d647_strings.py
- byte-level CRLF-preserving insertion before the closing resources tag, exactly +2 lines per
locale, CRLF counts verified per file, terminology mirrored from the same feature's own D-89 f34
strings per locale; drafts per the standing D-478 rule). CaseLearningMigrationRoboTest +6 (recase
carrying frequency and the bigram/trigram resolution of the new surface + purge survival, the
direct-learn override with purge survival, the reverse move with the ngram fallback and no blacklist
row, the no-evidence no-op, the already-stored-casing no-op, the blacklist veto); FeatureTipsTest +2
(the two tips arm exactly once like every event tip - one-active refusal, budget, re-arm - plus the
suppression policy pin) and the structural store-key pin extended (feature_tip_shown_case_change +
feature_tip_shown_reclaim_case); UiLocaleConsistencyTest green (32 locale folders, same names +
placeholders). No service harness for the trigger sites (D-619/D-632/D-642 precedent). Full suite
green per variant (2,402 each, 0 failures, +8 over the pre-round 2,394). The concluding bump 1.4.46
-> 1.4.47 (682 -> 683) rides its own commit after the green suite, before the device-glance build
(rules/version-bump.md; the RELEASE variant for the glance - the certificate must match the
installed app). The plan's header flips to IMPLEMENTIERT with the device acceptance pending; the
plan stays in doc/plan/ until the user confirms - then the git mv to done/ with the ABGESCHLOSSEN
header. Push rides the user's explicit instruction.
"""

PROGRESS_D646 = """- **D-646 [Doppel-Shift-Case-Migration: die nachträgliche Case-Änderung migriert die Lern-Evidenz - gelernter Eintrag recaset atomar (Freq/Tags/Lemma erhalten, D-639-`user_edited`-Stamp als Stock-Purge-Schutz), gebündeltes Wort lernt den neuen Case direkt als bewusster Override (Nutzer-Call, kein D-606-Chip), Rückweg löscht den Override ohne Blacklist-Eintrag, weder-noch schreibt nichts; Bigramme/Trigramme bleiben (Fold-Keys, `canonicalWordFor` resolviert die neue Surface), Pending-Zähler unberührt] - IMPLEMENTIERT, Geräte-Abnahme ausstehend (2026-12-10, Reihenfolge-Chip 12 der erweiterten Runde; Chip 10/D-641 bleibt bewusst für den Schlussakt geparkt; Plan `double-shift-case-round.md` bleibt bis zur Geräte-Bestätigung in doc/plan/).**
  Nutzer-Anfrage (2026-12-10): "Wenn ich ein Wort nachträglich mit doppel Shift im Case anpasse, müssen die
  Learnings und Bigramme angepasst werden. Heißt: Unlearn auf dem vorherigen Case und Learn auf dem neuen."
  („Leanings" des Nutzers = Learnings gedeutet; Touch-Zonen sind per-Key und case-fremd - bewusst nicht Teil
  dieser Migration.) Befund re-lokalisiert gegen 1.4.46/682, vor dem Anfassen: der Doppel-Tapp-Pfad
  (handleShift -> toggleWordStartImmediate -> flipFirstInComposing, `WordEndShift.flipFirst`) änderte nur
  den Text - der case-locked Commit läuft verbatim über `commitVerbatim` -> `learnWord`, dessen
  LEARNED-Zweig die gelernte Zeile mit ihrer festgeschriebenen Schreibweise verstärkt: ein gelerntes "msci"
  blieb "msci", egal wie oft der Nutzer den Text zu "MSCI" kippte - die gemeldete Lücke. Override-Territorium
  (D-264/D-439), D-606 (Bestätigungs-Chip + case-sensible Blacklist), D-639-Purge (verschont
  `user_edited`-Zeilen), fold-keyed PendingLearnStore und Bigramm-/Trigramm-Tabellen mit
  `canonicalWordFor` verifiziert; `reclaimWordAtCaret` als gemeinsamer Trichter von Manuellem
  Reclaim-Chip, Reaktiv-Reclaim und Backspace-Reclaims bestätigt.
  Nutzer-Call (2026-12-10, gebündelt vor dem Bau der betroffenen Teile): der Override auf gebündelten
  Wörtern lernt DIREKT (Empfehlung des Plans übernommen - Doppel-Shift ist stärkere, explizitere Intent
  als das stille Tippen, für das D-606 die Bestätigung erfand); die Tip-Texte sind freigegeben mit
  "groß/klein" statt "den Case".
  Umsetzung (5ca12b69): `CaseLearningMigration` (Dictionary-Paket, Sqlite-getypt wie
  `LearnedStockPurge`s Sweep-Parameter) mit vier dokumentierten Ausgängen - Zweig 1 recaset den gelernten
  Eintrag atomar (`recaseLearnedWord` + `markLearnedUserEdited`, das Editor-Save-Paar; Freq/Tags/Lemma
  erhalten, `last_touched` refreshed), der Stamp ist der D-639-Purge-Schutz, wenn ein künftiges
  Pack-Update genau die neue Schreibweise liefert (die recaste Surface weicht dem heutigen Bundle
  konstruktiv - eine mit der gebündelten identische Surface ist Zweig 3); Zweig 2 lernt den neuen Case
  eines gebündelten Worts als expliziten D-264/D-439-Override in einem `learn()`-Write (Seed-Freq 1,
  kein eigener N-Gramm-Kontext, gleicher Stamp; auch über ein D-606-Casing-Veto hinaus - das Veto regelt
  stille Promotions, der Hand-Flip ist die spätere stärkere Entscheidung - aber nie über die
  Wort-Blacklist: ein endgültig abgelehntes Wort bleibt abgelehnt); Zweig 3 ist der Rückweg - Override
  vorhanden und der Flip zurück auf den gebündelten Case löscht den Eintrag via `forget()`, bewusst OHNE
  Blacklist-Eintrag (eine bewusste Rücknahme ist keine Ablehnung); Zweig 4 (weder gebündelt noch gelernt,
  oder die Zeile trägt den neuen Case bereits) schreibt nichts und ist dokumentiert. Service:
  `toggleWordStartImmediate` fängt das Pre-Flip-Token und hängt nach dem echten Flip
  `migrateLearnedCasing` an - die Entscheidungslektüre wartet unter `dictionaryWriter.
  awaitWritesTouching` (die learnWord/D-606-Await-Konvention, PR 33s geordneter Writer), die Migration
  läuft als EIN Write-Task in einer non-exklusiven `inWriteTransaction`, geordnet mit jedem anderen
  Dictionary-Write, sodass die Verstärkung des eigenen Commits dahinter durchläuft (deren `awaitIdle`);
  der millisekunden-kurzlebige In-Memory-Bootstrap-Store wird übersprungen und dokumentiert.
  Tests: `CaseLearningMigrationRoboTest` +6 (Recase mit Freq-Erhalt + Bigramm-/Trigramm-Resolution der
  neuen Surface + Purge-Überleben, Direkt-Lern-Override mit Purge-Überleben, Rückweg mit N-Gramm-Fallback
  und ohne Blacklist-Zeile, Ohne-Evidenz-No-Op, Bereits-gespeicherten-Case-No-Op, Blacklist-Veto).
  Gezielte Suiten grün (CaseLearningMigrationRoboTest, SqliteDictionaryStoreRoboTest). Kein Bump in
  diesem Commit.
"""

PROGRESS_D647 = """- **D-647 [Doppel-Shift-Case-Tips: zwei einmalige Tips auf dem generischen FeatureTips-Kanal - Tip A (CASE_CHANGE) armiert nach dem ersten abgeschlossenen nachträglichen Case-Wechsel und erklärt den Trick in voller Breite (Weiterkippen, Lern-Daten wandern mit), Tip B (RECLAIM_CASE) armiert beim ersten erfolgreichen nachträglichen Reclaim und lehrt genau diesen Trick; Unterdrückungsregel: ist der Case-Wechsel direkt demonstriert (Tip A gefeuert), armiert Tip B nie - die Demonstration ersetzt die Lehre] - IMPLEMENTIERT, Geräte-Abnahme ausstehend (2026-12-10, Reihenfolge-Chip 12 der erweiterten Runde).**
  Nutzer-Anfrage (2026-12-10): "Wenn ich nachträglich mit Doppel-Shift den Case ändere, soll ein
  entsprechender Tip of the Day angezeigt werden. Ein weiterer Tip of the Day soll genau darauf
  aufmerksam machen: Wenn ich ein Wort nachträglich reclaime, soll der Tip sagen, dass man mit
  Doppel-Shift den Case ändern kann. Macht man das direkt, wird der Tip über die Aktion unterdrückt."
  Umsetzung (67f9b15a): zwei `FeatureTipId`-Einträge in der D-619/D-632/D-642-Arming-Form - CASE_CHANGE
  armiert in `toggleWordStartImmediate` nach dem Migrations-Aufruf des echten Flips (Text-Rewrite und
  Migration haben beide gelaufen, der Takeover landet beim nächsten ordentlichen Refresh, nie über dem
  Aktionsmoment selbst); RECLAIM_CASE armiert beim ersten erfolgreichen nachträglichen Reclaim - der
  Success-Tail von `reclaimWordAtCaret`, nach dessen eigenem `refreshSuggestions`, ganz gleich welcher
  Pfad den Reclaim ausführte (Manueller Reclaim-Chip, Reaktiv-Reclaim am Caret, Backspace-Reclaims -
  alle laufen durch die eine Funktion). Die Unterdrückungsregel als reine `DoubleShiftTipPolicy` über
  die frische `FeatureTipStore.isShown(CASE_CHANGE)`-Lektüre an der Arming-Stelle (nie gecacht, der
  Reset im Feature-Katalog wirkt ohne Neustart), und der interne Reclaim des Doppel-Shifts reicht
  `fromDoubleShift` durch, damit der Mid-Action-Reclaim Tip B nie für genau den Flip armieren kann, den
  der Nutzer gerade ausführt. Strings: `d647_tip_case_change_chip` + `d647_tip_reclaim_case_chip` in
  allen 32 Locale-strings.xml (EN + DE-Wortlaut nach dem Nutzer-Call - "groß/klein" statt "den Case" -,
  die 31 Übersetzungen via scratchpad/d647_strings.py, bytewise CRLF-erhaltend vor dem schließenden
  resources-Tag, je genau +2 Zeilen, CRLF-Zahlen je Datei verifiziert, Terminologie je Locale von den
  f34-Strings desselben Features gespiegelt; Entwürfe nach der D-478-Regel). Tests: `FeatureTipsTest` +2
  (beide Tips armieren genau einmal wie jeder Ereignis-Tip - Ein-Aktiv-Verweigerung, Budget, Re-Arm -
  plus Unterdrückungs-Pin: Tip B armiert nur, solange der Case-Wechsel NICHT demonstriert ist) und der
  strukturelle Store-Key-Pin erweitert (`feature_tip_shown_case_change` +
  `feature_tip_shown_reclaim_case`); `UiLocaleConsistencyTest` grün (32 Locale-Ordner, gleiche Namen +
  Platzhalter). Kein Service-Harness für die Trigger-Stellen (D-619/D-632/D-642-Präzedenz). Vollsuite
  je Variante grün (2.402, 0 Fehler, +8 gegen den Vorrundenstand 2.394). Abschluss-Bump 1.4.46 -> 1.4.47
  (682 -> 683) als eigener Commit nach der grünen Suite, vor dem Device-Glance-Build (Release-Variante
  für den Glance - das Zertifikat muss zur installierten App passen; rules/version-bump.md).
  Geräteläufe: Wort tippen/committen -> Doppel-Shift -> die Folge-Wort-Chips respektieren den neuen
  Case; Gelernt-Editor zeigt die neue Schreibweise (mit Flag-Schutz gegen den Stock-Purge); Pack-Update
  frisst die recaste Zeile nicht; gebündeltes Wort -> Doppel-Shift erzeugt den Override direkt
  (Nutzer-Call); Rückweg (Override -> Stock-Case) löscht den Override; Tips je Regel einmalig;
  Reclaim-Tip armiert nie nach einer demonstrierten Case-Änderung. Push fährt der Nutzer selbst.
"""

PLAN_STATUS_NEW = """**Status: IMPLEMENTIERT (2026-12-10, Reihenfolge-Chip 12 der erweiterten Runde; Chip 10/D-641 bleibt
bewusst für den Schlussakt geparkt): M1-Migration als `CaseLearningMigration` (Recase atomar +
D-639-`user_edited`-Stamp, Override direkt gelernt per Nutzer-Call, Rückweg löscht ohne
Blacklist-Eintrag, weder-noch dokumentiert nicht-lernend, Writer-Ordnung über `awaitWritesTouching`
+ eine Write-Task), M2-Tips als `CASE_CHANGE`/`RECLAIM_CASE` mit der `DoubleShiftTipPolicy`-Unterdrückung,
Strings in allen 32 Locale-Ordnern (bytewise CRLF-erhaltend), Tests +8 (`CaseLearningMigrationRoboTest`
+6, `FeatureTipsTest` +2 + erweiterter Store-Key-Pin), Vollsuite je Variante grün (2.402, 0 Fehler).
Abschluss-Bump 1.4.47/683 als eigener Commit nach der grünen Suite, vor dem Device-Glance-Build
(Release-Variante - das Zertifikat muss zur installierten App passen). Geräte-Abnahme ausstehend: Wort
tippen/committen -> Doppel-Shift -> Folge-Wort-Chips respektieren den neuen Case; Gelernt-Editor zeigt
die neue Schreibweise (Flag-Schutz); Pack-Update frisst die recaste Zeile nicht; gebündeltes Wort ->
Doppel-Shift erzeugt den Override; Rückweg (Override -> Stock-Case) löscht den Override; Tips je Regel
einmalig; Reclaim-Tip nur ohne vorherige Case-Demonstration. Der Plan bleibt bis zur Nutzer-Bestätigung
in `doc/plan/` (dann git mv nach `done/` mit ABGESCHLOSSEN-Header).**"""

# --- History: append the section at the end ---
h = HISTORY.read_bytes().decode("utf-8")
assert "## §643 " not in h, "History: section 643 already present"
if not h.endswith("\n"):
    h += "\n"
h += "\n" + HISTORY_SECTION
HISTORY.write_bytes(h.encode("utf-8"))
print("History: section 643 appended")

# --- Progress: insert the two entries before the D-645 entry ---
p = PROGRESS.read_bytes().decode("utf-8")
marker = "- **D-645 [E-Mail-Komma"
assert marker in p, "Progress: D-645 entry marker not found"
assert "D-646 [Doppel-Shift-Case-Migration" not in p, "Progress: D-646 entry already present"
idx = p.index(marker)
insertion = PROGRESS_D646 + "\n" + PROGRESS_D647 + "\n"
p = p[:idx] + insertion + p[idx:]
PROGRESS.write_bytes(p.encode("utf-8"))
print("Progress: D-646 + D-647 entries inserted before the D-645 entry")

# --- Plan: flip the status header ---
pl = PLAN.read_bytes().decode("utf-8")
start_marker = "**Status: OFFEN"
end_marker = "Umsetzung noch nicht begonnen.**"
i0 = pl.index(start_marker)
i1 = pl.index(end_marker) + len(end_marker)
old_block = pl[i0:i1]
assert old_block.count("\n") == 1, f"Plan: unexpected status block shape: {old_block!r}"
pl = pl[:i0] + PLAN_STATUS_NEW + pl[i1:]
PLAN.write_bytes(pl.encode("utf-8"))
print("Plan: status header flipped to IMPLEMENTIERT")

# --- verify: still LF-only everywhere ---
for pth in (HISTORY, PROGRESS, PLAN):
    data = pth.read_bytes()
    assert data.count(b"\r\n") == 0, f"{pth}: CRLF appeared"
    data.decode("utf-8")  # raises on mojibake
    print(f"{pth}: post-check OK ({len(data)} bytes, LF-only)")
print("done")
