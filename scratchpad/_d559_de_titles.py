import io
import re

src = io.open("app/src/main/res/values-de/strings.xml", encoding="utf-8").read()
for key in ("d89_title", "d89_summary", "onboarding_footer_hint"):
    m = re.search('name="' + key + '">([^<]*)<', src)
    print(key, "=", (m.group(1) if m else "n/a")[:150])
