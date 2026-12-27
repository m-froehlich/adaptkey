# D-685 follow-up: the Progress entry was inserted with LF endings while the book's tail
# carries CRLF - normalise ONLY the inserted slice (between the entry start and the D-681
# bullet), leaving every pre-existing byte untouched.
PATH = "doc/books/AdaptKey-Progress.md"

with open(PATH, "rb") as handle:
    data = handle.read()

needle = "D-685 [Settings Slider".encode("utf-8")
start = data.find(needle)
if start < 0:
    raise SystemExit("entry not found")
end = data.find("- **D-681".encode("utf-8"), start)
if end < 0:
    raise SystemExit("following bullet not found")

slice_bytes = data[start:end]
# The slice carries a mix (one trailing CRLF from the surrounding file, bare LFs from the insert):
# fold everything to CRLF for the region, matching the book's dominant ending.
normalised = slice_bytes.replace(b"\r\n", b"\n").replace(b"\n", b"\r\n")

data = data[:start] + normalised + data[end:]

with open(PATH, "wb") as handle:
    handle.write(data)

print("normalised slice:", len(normalised), "bytes")
