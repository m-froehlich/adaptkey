import glob, re, sys
sys.stdout.reconfigure(encoding="utf-8")
total = 0
for v in ["testDebugUnitTest", "testReleaseUnitTest"]:
    files = glob.glob(rf"app/build/test-results/{v}/TEST-*.xml")
    t = f = e = 0
    for p in files:
        head = open(p, encoding="utf-8", errors="replace").read(2000)
        m = re.search(r'tests="(\d+)"', head)
        if m:
            t += int(m.group(1))
        f += int(re.search(r'failures="(\d+)"', head).group(1))
        em = re.search(r' errors="(\d+)"', head)
        e += int(em.group(1)) if em else 0
    total += t
    print(f"{v}: tests={t} failures={f} errors={e} suites={len(files)}")
print(f"TOTAL: {total}")
