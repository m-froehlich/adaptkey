#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
"""D-703 (Multilingual Emoji Search): one page to review the hand-made emoji words of a language.

    python emoji_review.py <target.html> <code> [<code> ...]

Shows `emoji_extra.tsv` and, if there is one, `emoji_chips.tsv` (D-682), grouped by the `# ==` headings. The reviewer unticks or changes
entries and copies the list of changes.
"""

import html
import sys

import build_emoji

NAMES = {"de": "Deutsch", "en": "Englisch"}
PAGE = """<!DOCTYPE html>
<html lang="de"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width">
<title>Emoji-Wörter prüfen</title><style>
:root { color-scheme: light dark; }
body { font: 16px/1.4 system-ui, sans-serif; margin: 0 auto; max-width: 72rem; padding: 1rem 1rem 6rem; }
h2 { margin-top: 2.5rem; } h3 { margin: 1.5rem 0 .4rem; font-size: 1rem; opacity: .75; }
.words { display: grid; grid-template-columns: repeat(auto-fill, minmax(19rem, 1fr)); gap: .15rem 1.2rem; }
.words div { display: flex; align-items: center; gap: .5rem; } label { flex: 1; }
input[type=text] { width: 8rem; font-size: 1.25rem; border: 1px solid #8886; border-radius: .3rem; background: none; color: inherit; }
.off label { text-decoration: line-through; opacity: .5; } .new input[type=text] { border-color: #d80; }
footer { position: fixed; inset: auto 0 0; padding: .7rem 1rem; background: Canvas; border-top: 1px solid #8886; }
button { font: inherit; padding: .35rem .9rem; }
</style></head><body><h1>Emoji-Wörter prüfen</h1>
<p>Häkchen weg = das Wort fliegt raus. Die Emojis kannst du direkt im Feld ändern. Am Ende auf „Änderungen kopieren“ klicken und in den
Chat einfügen. Der Stand bleibt in diesem Browser gespeichert.</p>
%s
<footer><button id="copy">Änderungen kopieren</button> <span id="count"></span></footer>
<script>
const rows = [ ...document.querySelectorAll( ".words div" ) ];
let saved = {};
try { saved = JSON.parse( localStorage.getItem( "emoji-review" ) || "{}" ); } catch { saved = {}; }
const parts = row => [ row.querySelector( "[type=checkbox]" ), row.querySelector( "[type=text]" ) ];
function changes()
{
    return rows.flatMap( row => {
        const [ box, text ] = parts( row );
        const value = text.value.trim().replace( /\\s+/g, " " );
        const changed = value !== text.defaultValue;
        row.classList.toggle( "off", !box.checked );
        row.classList.toggle( "new", changed );
        return !box.checked ? [ [ row.dataset.id, "weg" ] ] : changed ? [ [ row.dataset.id, value ] ] : [];
    } );
}
function update()
{
    const list = changes();
    document.getElementById( "count" ).textContent = list.length + " Änderungen";
    try { localStorage.setItem( "emoji-review", JSON.stringify( Object.fromEntries( list ) ) ); } catch { /* not kept */ }
}
for ( const row of rows )
{
    const [ box, text ] = parts( row );
    const value = saved[ row.dataset.id ];
    if ( value === "weg" ) box.checked = false;
    else if ( value ) text.value = value;
}
document.addEventListener( "input", update );
document.getElementById( "copy" ).addEventListener( "click", async () => {
    const text = changes().map( entry => entry.join( ": " ) ).join( "\\n" ) || "Keine Änderungen, alles passt.";
    try { await navigator.clipboard.writeText( text ); document.getElementById( "count" ).textContent = "Kopiert"; }
    catch { prompt( "Bitte kopieren:", text ); }
} );
update();
</script></body></html>
"""


def section(code, name, title):
    path = build_emoji.ROOT / "dictionaries" / code / name
    if not path.exists():
        return ""
    parts, open_group = [f"<h2>{html.escape(title)}</h2>"], False
    for line in path.read_text(encoding="utf-8").splitlines():
        if line.startswith("# =="):
            parts.append("</div>" * open_group + f"<h3>{html.escape(line[4:].strip())}</h3><div class='words'>")
            open_group = True
        elif "\t" in line and not line.startswith("#"):
            if not open_group:
                parts.append("<div class='words'>")
                open_group = True
            word, emoji = (html.escape(part, quote=True) for part in line.split("\t"))
            identity = f"{code} {'Chip ' if 'chips' in name else ''}{word}"
            parts.append(f'<div data-id="{identity}"><label><input type="checkbox" checked> {word}</label>'
                         f'<input type="text" value="{emoji}" aria-label="Emojis für {word}"></div>')
    return "\n".join(parts) + "</div>" * open_group


if __name__ == "__main__":
    if len(sys.argv) < 3:
        sys.exit("usage: python emoji_review.py <target.html> <code> [<code> ...]")
    body = "".join(section(code, name, f"{NAMES.get(code, code)}: {title}") for code in sys.argv[2:]
                   for name, title in (("emoji_extra.tsv", "Suchwörter"), ("emoji_chips.tsv", "Chip-Wörter")))
    build_emoji.Path(sys.argv[1]).write_text(PAGE.replace("%s", body, 1), encoding="utf-8")
