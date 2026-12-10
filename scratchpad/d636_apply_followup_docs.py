import sys

sys.stdout.reconfigure(encoding="utf-8", errors="replace")

# Progress: append the device-cycle paragraph inside the D-636 entry (before the D-632 block).
prog = open("doc/books/AdaptKey-Progress.md", "rb").read().decode("utf-8")
follow = open("scratchpad/d636_progress_followup.txt", "rb").read().decode("utf-8").rstrip("\n").replace("\r\n", "\n")
i = prog.find("- **D-632 [")
assert i > 0
assert prog.count("- **D-636 [") == 1
prog = prog[:i] + follow + "\n\n\n" + prog[i:]
open("doc/books/AdaptKey-Progress.md", "w", encoding="utf-8", newline="\n").write(prog)
print("progress ok")

# History: append the addendum paragraph at the end of the section 633 text (the file's current end).
hist = open("doc/books/AdaptKey-History.md", "rb").read().decode("utf-8")
add = open("scratchpad/d636_history_followup.txt", "rb").read().decode("utf-8").rstrip("\n").replace("\r\n", "\n")
marker = "rides the user's own git push.\n"
j = hist.rfind(marker)
assert j > 0
assert hist.rstrip().endswith("rides the user's own git push."), "section 633 must be the file's end"
hist = hist[: j + len(marker)] + "\n" + add + "\n"
open("doc/books/AdaptKey-History.md", "w", encoding="utf-8", newline="\n").write(hist)
print("history ok")
