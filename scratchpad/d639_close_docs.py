# D-639 close docs: insert the Progress D-639 entry (between D-638 and D-645) and verify the History
# §640 append landed. Byte-precise, LF-only books; nothing existing is rewritten.
# -*- coding: utf-8 -*-
from pathlib import Path

progress = Path('doc/books/AdaptKey-Progress.md')
history = Path('doc/books/AdaptKey-History.md')

entry = (
    "- **D-639 [Gelernte Wörter beim Wörterbuch-Install/Update bereinigen: exakte Stock-Deckung wird gelöscht, "
    "Editor-Korrekturen per user_edited-Flag verschont (`!`-Marker + Popup-Notiz im Gelernt-Editor), "
    "Pending-Reset direct, Bigramme/Blacklist unberührt] - RESOLVED, device-confirmed (2026-12-10, "
    "Gerätezyklus auf 1.4.44/680: \"Klappt. Bitte abschließen.\" - vor einem Pack-Update gelernte Wörter in "
    "exakter Stock-Schreibweise verschwinden nach dem Install, Editor-korrigierte Stock-Wörter überleben mit "
    "Ausrufezeichen und Notiz): Reihenfolge-Chip 8 des Elf-Task-Batch, Plan `learned-words-stock-purge.md` "
    "nach done/ verschoben (ABGESCHLOSSEN-Header).**\n"
    "  Nutzer-Anfrage (2026-12-07): \"Die Gelernten Wörter sollten mit einem neuen Wörterbuch automatisch "
    "bereinigt werden. Wenn ein Wort gelernt wurde und es mit einem Wörterbuch Update genau so auch im Stock "
    "existiert, sollte das gelernte Wort sofort entfernt werden oder der Teil, der durch Stock abgedeckt "
    "wird.\" Diskussions-Chip: die Verifikation gegen den weitergezogenen Main VOR dem Bauen verschob die "
    "Plan-Anker - importPack berührt die DB nicht mehr (LanguagePackInstaller schreibt TSVs und schreibt die "
    "Version; der Reseed lebt ausschließlich in DictionaryLoader.loadStores, sofort getriggert über den "
    "installedLanguagesPrefsListener), der Purge hängt an beiden Reseed-Branches statt an der Activity; der "
    "PR-33-DictionaryWriter lebt im Service, der Purge läuft korrekt zur Ladezeit außerhalb (D-389-Muster), "
    "die PR-28-Caches invalidieren gratis über inWriteTransactions Write-Generation (Wort-LRU + "
    "ContinuationMemo, Blacklist-Snapshot unberührt); D-547 präzisiert (seine Zeilen sind per Konstruktion "
    "Casing-Overrides - ein gebündeltes Wort in exakter Stock-Schreibweise wird geskippt, D-186/D-327 - und "
    "überleben den exakten Match; die Zielmenge ist genau die vor der Bündelung gelernte Klasse); "
    "Pack-Entfernung gegenstandslos (removePack löscht die ganze DB); X-01 hinter dem PR-28-Gate "
    "(Debug-Build ohne Toggle, Release nur mit d_diag_enabled).\n"
    "  Calls im Dialog (2026-12-10): (1) \"Kategorie-Edits verschonen\" statt Plan-Default (alles exakt "
    "Passende löschen), umgesetzt als Variante A - user_edited-Provenienz-Spalte, einzige Schreibstelle der "
    "Editor-Save (die pos-Gleichheits-Heuristik als wirkungslos verworfen: reale Zielzeilen tragen "
    "D-404-Hint oder eine Alte-Union und matchen fast nie); (2) die UI-Anforderung: Ausrufezeichen am Wort "
    "für \"exakt im Stock, nur Kategorien anders\", Popup-Notiz mit den Stock-Kategorien, Löschen über den "
    "vorhandenen Vergessen-Button (für Stock-Wörter sauber: kein Pending-Mark D-488, Tippen lernt nie wieder "
    "an - der Skip-Branch); (3) das Go nach der Open-Points-Tabelle (exakt statt Fold - Fold hätte die "
    "D-264/D-439/D-606-Overrides mitgelöscht; kein Entfernungs-Sweep; Pending-Reset direct; stiller Sweep + "
    "Diagnosezeile).\n"
    "  Umsetzung (33264858): TABLE_LEARNED bekommt `user_edited INTEGER NOT NULL DEFAULT 0` (guarded ALTER, "
    "D-388-Form; CREATE TABLE erweitert); die drei Whole-Row-Rewrites (learn-Reinforcement, "
    "unlearn-Dekrement, recaseLearnedWord) tragen das Flag durch ihr INSERT OR REPLACE; "
    "purgeLearnedCoveredByBundled() löscht in inWriteTransaction (non-exclusive + noteWrite - Wort-LRU und "
    "ContinuationMemo invalidieren über die Shared-Generation) nur Zeilen mit word == Bundled-Word UND "
    "user_edited = 0 und liefert die wkeys zurück; LearnedStockPurge.sweep(context, store) resettet deren "
    "PendingLearnStore-Zähler direct (Prefs, das etablierte clear()-Muster - der Writer ordnet "
    "SQLite-Writes, keine Prefs) und schreibt eine AdaptKeyDict-X-01-Zeile je Sweep (Anzahl + bis 20 "
    "Wörter, Gate DiagnosticLog.active); LearnedWordsActivity markiert die Überlebenden-Klasse in der Liste "
    "(nachgestelltes `!` nach dem D-404-`*`, feste Reihenfolge) und erklärt sie im Dialog über den neuen "
    "Read bundledPartsOfSpeechOf; learned_words_stock_note in EN + DE + allen 30 Locales (der "
    "D-478-Konsistenztest erzwingt volle Abdeckung). Ein nachlaufender Writer-Learn gegen die "
    "Pre-Swap-Store-Instanz kann höchstens eine Zeile bis zum nächsten Reseed wiederbeleben - dokumentiert, "
    "selbstheilend.\n"
    "  Tests: SqliteDictionaryStoreRoboTest +7 (nur-exakte-Fläche-Löschung inkl. Idempotenz und gelieferter "
    "wkeys; Casing-Override-Überleben mit dem Stock-Tags-Read; user_edited-Überleben; Learned-Bigramm- und "
    "Blacklist-Erhalt; Flag-Carry durch Reinforce/Unlearn/Recase; der D-547-Override-Pin; der "
    "Sweep-Pending-Reset über PendingLearnStore). Vollsuite je Variante grün (2.391, 0 Fehler, +7 gegen den "
    "Vorrundenstand 2.384). Abschluss-Bump 1.4.43 -> 1.4.44 (679 -> 680) als eigener Commit nach der grünen "
    "Suite, vor dem Device-Glance-Build (rules/version-bump.md); Plan-Header Umsetzung abgeschlossen mit "
    "Geräte-Abnahme ausstehend, der Plan blieb in doc/plan/ bis zur Nutzer-Bestätigung (dann git mv nach "
    "done/ mit ABGESCHLOSSEN-Header). Geräteläufe: vor einem Pack-Update gelerntes Wort in gleicher "
    "Schreibweise verschwindet nach dem Install aus dem Gelernt-Editor (Bigramm-Vorschläge weiter, mit "
    "Stock-Schreibweise); editor-korrigiertes Stock-Wort überlebt mit Ausrufezeichen und Notiz samt "
    "Stock-Kategorien, der Vergessen-Button löscht auf Wunsch; Groß-Override bleibt; ohne Toggle still "
    "(Debug-Zeile mit der Anzahl). Push fährt der Nutzer selbst.\n"
    "  Abschluss (2026-12-10, 1.4.44/680): \"Klappt. Bitte abschließen.\" - die vier Geräteläufe bestätigt "
    "(Aufräum-Effekt nach dem Pack-Install; Überlebender mit `!` und Notiz samt Stock-Kategorien und dem "
    "Vergessen-Weg; Casing-Override unverändert; Stille ohne Toggle, Debug-Zeile mit der Anzahl). "
    "Release-Glance-APK sha256 3f872fa8… (aapt2-verifiziert 680/1.4.44). Plan "
    "`learned-words-stock-purge.md` nach done/ verschoben (ABGESCHLOSSEN-Header, ein-Datei-git-mv), History "
    "§640 + Abschluss-Absatz. Thema geschlossen.\n"
    "\n\n"
)

text = progress.read_text(encoding='utf-8')
assert '\r' not in text, 'progress book must stay LF-only'
anchor = '- **D-645 [E-Mail-Komma:'
assert text.count(anchor) == 1, f'anchor count {text.count(anchor)}'
idx = text.index(anchor)
assert 'D-639 [Gelernte Wörter' not in text, 'entry already present'
text = text[:idx] + entry + text[idx:]
progress.write_text(text, encoding='utf-8', newline='\n')

h = history.read_text(encoding='utf-8')
assert '\r' not in h, 'history book must stay LF-only'
assert h.count('## §640 - the learned-words stock purge') == 1, 'history §640 missing'
assert 'Klappt. Bitte abschließen.' in h.split('## §640')[1], 'history device paragraph missing'
print('progress entry inserted; history §640 verified; both books LF-only')
