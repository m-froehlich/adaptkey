#!/usr/bin/env python3
# Docs hygiene: plan references must be name-only (doc/plan/README.md rule 3).
from pathlib import Path

OLD = "`doc/plan/pack-quality-tier.md`"
NEW = "`pack-quality-tier.md`"
for p in [
    Path("dictionaries/quality_ledger.tsv"),
    Path("dictionaries/quality_score.py"),
    Path("app/src/main/kotlin/de/froehlichmedia/adaptkey/dictionary/LanguagePackCatalog.kt"),
    Path("doc/recipes/AdaptKey-Language-Contribution-Guide.md"),
    Path("doc/books/AdaptKey-History.md"),
    Path("doc/books/AdaptKey-Progress.md"),
]:
    t = p.read_text(encoding="utf-8")
    if OLD in t:
        p.write_text(t.replace(OLD, NEW), encoding="utf-8")
        print("fixed:", p)
print("done")
