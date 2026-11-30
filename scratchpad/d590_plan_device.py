import io

p = 'doc/plan/dictionary-quality-next-level.md'
t = io.open(p, encoding='utf-8').read()

a = '(Guide §7c Regel 7); Bump 1.3.46/646 + APK. Offen: M11 (D-591), M12 (D-592).**'
b = ('(Guide §7c Regel 7); Bump 1.3.46/646 + APK. Device-confirmed 2026-11-29 (Nutzer-Zyklus auf\n'
     '1.3.46/646, „Klappt alles“). Offen: M11 (D-591), M12 (D-592).**')
assert t.count(a) == 1, 'header anchor: %d' % t.count(a)
t = t.replace(a, b)

a2 = '  beide Cuts PASS, keine Ledger-Buchung (Regel 7), Bump 1.3.46/646 + APK.\n'
b2 = '  beide Cuts PASS, keine Ledger-Buchung (Regel 7), Bump 1.3.46/646 + APK.\n  Device-confirmed 2026-11-29 (§604-Addendum).\n'
assert t.count(a2) == 1, 'm10 anchor: %d' % t.count(a2)
t = t.replace(a2, b2)

a3 = '    Bump 1.3.46/646 + APK. Offen: M11 (D-591), M12 (D-592).**'
b3 = ('    Bump 1.3.46/646 + APK. Device-confirmed 2026-11-29 („Klappt alles“).\n'
      '    Offen: M11 (D-591), M12 (D-592).**')
assert t.count(a3) == 1, 's5 anchor: %d' % t.count(a3)
t = t.replace(a3, b3)

io.open(p, 'w', encoding='utf-8', newline='').write(t)
print('plan: M10 device-confirmed stamped (header + M10 + §5)')
