import glob
import xml.etree.ElementTree as ET

for f in glob.glob("app/build/test-results/testDebugUnitTest/*.xml"):
    t = ET.parse(f).getroot()
    if int(t.get("failures") or 0) + int(t.get("errors") or 0) > 0:
        print(f)
        for tc in t.iter("testcase"):
            for fail in list(tc.iter("failure")) + list(tc.iter("error")):
                print("TEST:", tc.get("classname"), "#", tc.get("name"))
                print((fail.text or "")[:1200])
                print("---")
