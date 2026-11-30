import io

p = "doc/books/AdaptKey-Progress.md"
t = io.open(p, encoding="utf-8").read()
old = "gelernte All-Caps ohne gebündelte Lesung bleiben).**"
new = (
    "gelernte All-Caps ohne gebündelte Lesung bleiben). "
    "Device-confirmed 2026-11-29 (§598): \"Jetzt sieht es wirklich gut aus.\"**"
)
assert t.count(old) == 1, t.count(old)
t = t.replace(old, new)
io.open(p, "w", encoding="utf-8", newline="").write(t)
print("device-confirmed closing appended")
