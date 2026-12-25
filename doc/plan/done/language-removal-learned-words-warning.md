# AdaptKey — Plan: Learned-Words Warning When Removing a Language (D-689)

**Status: IMPLEMENTED — 2026-12-25 (D-689), checked by tests, not yet on the phone. Requested by the user in the planning round
of `dictionary-word-forms.md`.**

## 0. Summary

Removing a language deletes its learned words, but the dialog does not say so. It should name their number and offer to
save them first.

## 1. Findings

- `LanguagePacksActivity.confirmRemove` shows only "%1$s entfernen?" with Cancel and Remove, for every language alike.
- `LanguagePacksActivity.removePack` deletes the language's database: learned words, learned word pairs and triples,
  and the user's blacklists.
- `BackupExporter.export` writes everything: all languages, settings and credentials. Importing such a file later would
  also reset the settings, and `BackupImporter` adds learned frequencies, so the counts of the languages still installed
  would grow.
- The backup format can hold a single language: `BackupJsonCodec` needs the settings and credentials fields, but they may
  be empty. `BackupImporter` skips languages that are not installed.
- The TSV export of the learned-words editor is meant for the stock dictionary and cannot be imported as a backup.

## 2. Behaviour

> **Deutsch entfernen?**
> 123 gelernte Wörter gehen dabei verloren.
> [Abbrechen] [Vorher sichern] [Entfernen]

- The number is the count of learned words of that language. It is read off the main thread before the dialog opens.
- **Without learned words** the dialog looks as it does today. If there are only blacklist entries, the text mentions them
  instead of the learned words.
- **Back up first** opens the system's save dialog and writes a backup of **this language only**: learned words, pairs,
  triples and blacklists, without settings and credentials.
- **After a successful backup** the confirmation dialog returns with the note that the backup was saved. The language is
  never removed automatically.
- **If saving fails or is cancelled**, nothing is removed; a failure is reported.
- **Restoring:** install the language again, then import the file in the backup screen as usual.

## 3. Implementation

- `BackupExporter`: an additional function for one language with empty settings and credentials. Same format version, so
  every app version that reads version 3 can import it.
- `LanguagePacksActivity`: dialog with three buttons, `CreateDocument("application/json")` as in `BackupActivity`, file
  name `adaptkey-backup-<code>-<timestamp>.json`. The pending language must survive a recreation of the activity.
- New texts in all string files, the count as a plural resource.

**Implemented differently:** the text reads "Also deleted: Learned words (123), Blacklist (4)". It reuses the existing translated names
and needs no plural forms in 32 languages. Blacklist entries are named beside learned words, not only without them. After a failed
backup the question comes back too, with the note that saving failed. Translations were not checked by native speakers.

## 4. Tests

- A backup with one language can be read; settings, credentials and other languages stay unchanged after the import.
- Remove, install again, import: learned words, pairs, triples and blacklists are back.
- Dialog with learned words, with blacklist entries only, and with neither; cancelled and failed saving removes nothing.

## 5. Ledger

No pack data changes, so nothing is booked.
