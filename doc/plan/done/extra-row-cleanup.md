# AdaptKey — Plan: Extra-Row aufräumen

**Status: ERLEDIGT (2026-12-30, 1.6.49), am Gerät bestätigt.**

Thema: D-713 (Extra Row Cleanup). Wird vor `clipboard-history-pin.md` umgesetzt, weil der Verlauf seinen Button in dieselbe
Row setzt. Origin: Wunsch des Nutzers vom 2026-12-30, alle Punkte mit ihm besprochen.

## Regel

In die Row kommt, was man beim Schreiben braucht. Was man selten braucht, kommt ins ⋮-Menü. Was sich auf die
Vorschlagsleiste oder das Feld bezieht, steht links in der Vorschlagsleiste.

## Entscheidungen

| # | Thema | Entscheidung |
|---|---|---|
| 1 | Schlüssel | Verlässt die Row. Er erscheint links in der Vorschlagsleiste, sobald ein Login-Feld erkannt (aktiv dargestellt) oder vermutet wird (blinkt kurz). Keine Wischgeste: Die Leiste hat schon vier Gesten, und Pfeile wären immer sichtbar, obwohl man den Schlüssel selten braucht. |
| 2 | Nicht erkannte Login-Felder | Eintrag „Anmeldedaten“ im ⋮-Menü, nur wo er etwas bewirkt: nicht in erkannten Login-Feldern, im Inkognito-Modus, im URL-Modus und in Feldern ohne Vorschläge. |
| 3 | URL-Button | Verlässt die Row und steht in URL-Feldern links in der Vorschlagsleiste, die im URL-Modus sonst leer ist. Nach dem Umschalten bleibt er stehen, die Chips haben dann um seine Breite weniger Platz. |
| 4 | Automatisches Öffnen | Die Row geht in Login- und URL-Feldern nicht mehr von selbst auf. Inkognito und Emoji-Panel öffnen sie weiterhin. |
| 5 | Settings, Touch-Zonen | Ziehen in das ⋮-Menü ganz rechts, das nach unten über die Tasten aufklappt. Sind die Touch-Zonen eingeblendet, ist ⋮ aktiv dargestellt. |
| 6 | LLM | Bleibt in der Row neben Glide: Ein Umzug nur eines der beiden Schalter wäre nicht erklärbar. Später neu zu entscheiden, wenn sich das LLM etabliert hat. |
| 7 | Reihenfolge | Links: Emoji, Inkognito, Korrekturlesen, (Verlauf). Rechts von außen: ⋮, LLM, Glide. Der Emoji-Button wandert nicht mehr. |
| 8 | Abstand | 7 dp statt 8 dp. |
| 9 | TalkBack | Alle Buttons der Row, des Menüs und der Vorschlagsleiste aus diesem Plan bekommen eine Beschreibung. |

Zeigt der Passwortmanager seine Vorschläge, ersetzen sie die ganze Vorschlagsleiste, also auch den Schlüssel.

## Technik

- `ExtraRowMenuView` liegt als Ebene über der Tastatur im eigenen Fenster statt in einem `PopupWindow`: Ein fokussierbares Popup
  könnte der App den Fokus nehmen, und ein Tap neben ein nicht fokussierbares würde zugleich tippen.
- `FieldModeButton` ist der gemeinsame Button für Schlüssel und URL in der Vorschlagsleiste.
- Während Emoji-Suche und Cursor-Steuerung sind beide ausgeblendet, weil diese die Leiste übernehmen.

## Test am Gerät

1. E-Mail-Feld: Schlüssel aktiv in der Leiste, die Row bleibt zu.
2. Vermutetes Login-Feld: Schlüssel blinkt. Tap schaltet die Vorschläge ein und aus.
3. Normales Feld: ⋮, „Anmeldedaten“. Der Schlüssel erscheint aktiv, ein Tap darauf schaltet ab.
4. Adresszeile im Browser: 🌐 in der Leiste, schaltet zur normalen Tastatur und zurück.
5. ⋮-Menü: Settings, Touch-Zonen ein und aus, Tap daneben schließt, ohne zu tippen. Auch im Querformat.
6. Inkognito: Row bleibt offen, kein Schlüssel.
