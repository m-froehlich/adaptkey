import io
b = open("app/src/main/assets/en/dict.tsv", "rb").read()
print("CRLF:", b.count(b"\r\n"), "LF-only:", b.count(b"\n") - b.count(b"\r\n"),
      "ends with newline:", b.endswith(b"\n"))
lines = b.decode("utf-8").split("\n")
for pat in ("don't", "ma'am", "well"):
    for l in lines:
        if l.startswith(pat + "\t"):
            print(repr(l))
            break
print("last rows:", [repr(l) for l in lines[-3:]])
