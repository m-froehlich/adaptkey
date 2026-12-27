import sys

sys.stdout.reconfigure(encoding="utf-8", errors="replace")

p = "doc/books/AdaptKey-History.md"
t = open(p, "rb").read().decode("utf-8")
add = open("scratchpad/d636_history_close.txt", "rb").read().decode("utf-8").rstrip("\n").replace("\r\n", "\n")
end = "build's confirmation.\n"
assert t.rstrip().endswith("build's confirmation."), "unexpected file end"
i = t.rstrip().rfind(end)
t = t.rstrip()[: i + len(end)] + "\n" + add + "\n"
open(p, "w", encoding="utf-8", newline="\n").write(t)

t2 = open(p, "rb").read().decode("utf-8")
assert t2.count("Perfekt. Bitte abschlie\xc3\x9fen.") == 1
assert t2.rstrip().endswith("the theme closes.")
print("history closure ok")
