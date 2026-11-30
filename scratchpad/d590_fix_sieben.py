import io

fixes = [
    ('doc/plan/dictionary-quality-next-level.md', [
        ('`Machs`/`Mach` und `Siebs`/`Sieb`', '`Machs`/`Mach` und `Siebs`/`sieben`'),
    ]),
    ('app/src/test/resources/german_chat_golden_set.tsv', [
        ('Machs/Mach and Siebs/Sieb', 'Machs/Mach and Siebs/sieben'),
    ]),
    ('app/src/main/kotlin/de/froehlichmedia/adaptkey/dictionary/DictionarySuggestionProvider.kt', [
        ('`Siebs` inheriting from `Sieb` pushed the curated chip', '`Siebs` inheriting from `sieben` pushed the curated chip'),
    ]),
    ('scratchpad/d590_commit_msg.txt', [
        ('the fuzzy neighbour Siebs (18, lemma Sieb 3,644)', 'the fuzzy neighbour Siebs (18, lemma sieben 3,644)'),
        ('kriegen->Krieg / lebst->Leben', 'kriegen->Krieg / lebst->Leben / Siebs->sieben'),
    ]),
]
for path, subs in fixes:
    t = io.open(path, encoding='utf-8').read()
    for a, b in subs:
        if a in t:
            t = t.replace(a, b)
            print('fixed:', path, '|', a[:50])
        else:
            print('NOT FOUND:', path, '|', a[:50])
    io.open(path, 'w', encoding='utf-8', newline='').write(t)
