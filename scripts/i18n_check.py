#!/usr/bin/env python3
"""
Folio translation checker.

The app's source language is Brazilian Portuguese: every UI string in the Kotlin code is written
as tr("Portuguese text {0}") or trn("{n} singular", "{n} plural", n). Translations live in
app/src/main/assets/i18n/<code>.json and map the Portuguese text to the translated text.

Usage:
    python3 scripts/i18n_check.py            # report missing/extra keys and placeholder problems
    python3 scripts/i18n_check.py --stub xx  # write a new xx.json with every key (values = Portuguese) to start a translation

Plural entries are JSON objects with CLDR categories, e.g.
    "{n} livro": {"one": "{n} book", "other": "{n} books"}
Russian uses one/few/many, Arabic zero/one/two/few/many/other, Chinese only other.
"""
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(__file__))
from ktlex import scan, unescape  # noqa: E402

ROOT = os.path.join(os.path.dirname(__file__), "..")
SRC = os.path.join(ROOT, "app/src/main/java")
I18N = os.path.join(ROOT, "app/src/main/assets/i18n")
PH = re.compile(r"\{(\d+|n)\}")


def catalog():
    keys = {}
    for dp, _, fn in os.walk(SRC):
        for f in sorted(fn):
            if not f.endswith(".kt"):
                continue
            src = open(os.path.join(dp, f), encoding="utf-8").read()
            lits = scan(src)
            for i, (s, e, kind, parts) in enumerate(lits):
                m = re.search(r"\b(trn|tr|tk)\($", src[max(0, s - 6):s])
                if not m or any(p[0] == "e" for p in parts):
                    continue
                key = "".join(unescape(p[1]) for p in parts)
                plural = None
                if m.group(1) == "trn":
                    plural = "".join(unescape(p[1]) for p in lits[i + 1][3])
                keys.setdefault(key, plural)
    return keys


def main():
    keys = catalog()
    if len(sys.argv) > 2 and sys.argv[1] == "--stub":
        code = sys.argv[2]
        out = {k: ({"one": k, "other": p} if p else k) for k, p in keys.items()}
        path = os.path.join(I18N, f"{code}.json")
        json.dump(out, open(path, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
        print(f"Wrote {path} with {len(out)} keys. Translate the values (never the keys).")
        return
    print(f"{len(keys)} strings in the source code.")
    bad = 0
    for f in sorted(os.listdir(I18N)):
        if not f.endswith(".json"):
            continue
        data = json.load(open(os.path.join(I18N, f), encoding="utf-8"))
        missing = [k for k in keys if k not in data]
        extra = [k for k in data if k not in keys]
        ph = []
        for k, v in data.items():
            if k in keys and isinstance(v, str) and sorted(set(PH.findall(k))) != sorted(set(PH.findall(v))):
                ph.append(k)
        bad += len(missing) + len(ph)
        print(f"{f}: {len(data)} entries · {len(missing)} missing · {len(extra)} unused · {len(ph)} placeholder issues")
        for k in missing[:20]:
            print("   missing:", k)
        for k in ph[:20]:
            print("   placeholders differ:", k)
    sys.exit(1 if bad else 0)


if __name__ == "__main__":
    main()
