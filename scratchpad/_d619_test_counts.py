import glob
import xml.etree.ElementTree as ET

for f in glob.glob("app/build/test-results/testDebugUnitTest/*.xml"):
    t = ET.parse(f).getroot()
    name = f.split("TEST-")[-1]
    if any(k in name for k in ("GestureTip", "FeatureTips", "UiLocale", "SuggestionController")):
        print(name, "tests=" + str(t.get("tests")), "failures=" + str(t.get("failures")))
