import io

p = 'doc/books/AdaptKey-Progress.md'
t = io.open(p, encoding='utf-8').read()
a = '- **D-590 [Lemma-Family Ranking] - RESOLVED (2026-11-29, §604; bump 1.3.46/646 + Release-APK, Commit + Push über den Nutzer):'
b = ('- **D-590 [Lemma-Family Ranking] - RESOLVED, device-confirmed (2026-11-29, §604 + device addendum: '
     'der Nutzer-Zyklus auf 1.3.46/646 bestätigt die Runde - „Klappt alles“, die Erbe-Chips '
     '(Universitäts/Oktobers/Endes/Rahmens/Standes-Klasse) und die Kontraktions-Gegenproben '
     '(mach\'s/sieh\'s/geht\'s-Klasse, dur→dir, mut→mit) lesen sich sauber, kein Irritant, nichts wieder '
     'geöffnet; bump 1.3.46/646 + Release-APK sha256 '
     'ee8a1c4da2c2ca3b6aad4541bed1135d980c5a1990b0d9f6cd9a8162ccc77dc2):')
assert t.count(a) == 1, t.count(a)
t = t.replace(a, b)
io.open(p, 'w', encoding='utf-8', newline='').write(t)
print('Progress D-590 -> device-confirmed')
