import io
import re

src = io.open("app/src/main/res/values/strings.xml", encoding="utf-8").read()
for m in re.finditer(r'<string name="(d89_f\d\d_title)">([^<]*)</string>', src):
    print(m.group(1), "=", m.group(2))
