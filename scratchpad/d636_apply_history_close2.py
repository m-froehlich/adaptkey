import sys

sys.stdout.reconfigure(encoding="utf-8", errors="replace")

p = "doc/books/AdaptKey-History.md"
before = open(p, "rb").read()
size_before = len(before)
t = before.decode("utf-8")

CLOSURE = (
    "\n\nOn the follow-up build (same 1.4.34/670, new sha256 3e9358e1\u2026, the shortened titles riding d53e5a36) the\n"
    'user closes the round: "Perfekt. Bitte abschlie\u00dfen." - every plan \u00a76 check thereby device-confirmed (OFF\n'
    "hides the corner symbols while popups, long-press, the D-614 hysteresis and all swipes stay untouched, ON\n"
    "behaves exactly like today, the backup export/import carries the switch). The push of main - explicitly\n"
    'asked for with "Kannst du ihn als gemergt markieren und schlie\u00dfen?" - had GitHub auto-mark the user\'s\n'
    "PR 25 merged, with our own merge commit e76d90c2 recorded as the merge commit and the earlier reported\n"
    "conflicts moot. Plan `alt-hints-visibility.md` moves to done/ with the ABGESCHLOSSEN header (the one-file\n"
    "git mv); the theme closes.\n"
)

# Sanity before touching anything: the file must end with the previous addendum's last sentence.
tail = t.rstrip()
assert tail.endswith("build's confirmation."), "unexpected file end: %r" % tail[-80:]

# Fix the soft-joined previous addendum into its own paragraph (blank line before it), then append
# the closure paragraph after it.
ADD_START = "The device cycle on 1.4.34/670 came back"
k = t.find(ADD_START)
assert k > 0 and t.count(ADD_START) == 1
prev_char = t[k - 1]
assert prev_char == "\n", "addendum start expected right after a newline"
prev2 = t[k - 2]
separated = prev2 == "\n"
core = t.rstrip()  # no trailing whitespace
core = core[: core.find(ADD_START)] + core[core.find(ADD_START):]  # no-op, keep explicit
if not separated:
    # insert the blank line between the section's last prose paragraph and the addendum
    j = core.find(ADD_START)
    core = core[: j] + "\n" + core[j:]
out = core + CLOSURE

open(p, "w", encoding="utf-8", newline="\n").write(out)

# Hard post-write checks: size grew by roughly the appended text, nothing else shrank.
after = open(p, "rb").read()
expected_growth = len(CLOSURE.encode("utf-8"))
assert len(after) > size_before, "file shrank!"
assert len(after) - size_before <= expected_growth + 2, "grew too much: %d" % (len(after) - size_before)
assert after.decode("utf-8").rstrip().endswith("git mv); the theme closes.")
assert after.decode("utf-8").count("## \u00a7") == before.decode("utf-8").count("## \u00a7")
print("history closure ok:", size_before, "->", len(after), "bytes, growth", len(after) - size_before)
