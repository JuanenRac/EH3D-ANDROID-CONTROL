#!/usr/bin/env python3
# =============================================================================
# EH3D-ANDROID-CONTROL - tools/gen_laser_objects_texts.py
# Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
# GPL-3.0-or-later - see LICENSE
# =============================================================================
# Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
"""Writes app/src/main/assets/laser-objects-texts.json: the texts of the page of the settings of single objects of a laser job in eight languages.

The eight texts of a key (English, Spanish, Italian, German, French, European Portuguese, Chinese, Japanese, in that order) come from the rows `lo_<name>` of EH3D-STUDIO/src/texts.ts, so Studio
and the app say the same words. The table is `{"lo_<name>": {"en": ..., "es": ..., "it": ..., "de": ..., "fr": ..., "pt": ..., "zh": ..., "ja": ...}}`. A row without eight texts is an error: no
text is ever invented here.

    py -3 -I tools/gen_laser_objects_texts.py          write the table
    py -3 -I tools/gen_laser_objects_texts.py --check  fail when the table on disk is not the one Studio gives (skipped when Studio is not next to this repository)
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TEXTS = ROOT.parent / "EH3D-STUDIO" / "src" / "texts.ts"
OUT = ROOT / "app" / "src" / "main" / "assets" / "laser-objects-texts.json"
LANGUAGES = ["en", "es", "it", "de", "fr", "pt", "zh", "ja"]
ROW = re.compile(r"^\s*(lo_[a-z0-9_]+):\s*\[(.*)\],?\s*$")
STR = re.compile(r'"((?:[^"\\]|\\.)*)"')


def build() -> dict:
    table: dict = {}
    for line in TEXTS.read_text(encoding="utf-8").splitlines():
        match = ROW.match(line)
        if not match:
            continue
        values = [json.loads('"' + v + '"') for v in STR.findall(match.group(2))]
        if len(values) != len(LANGUAGES) or any(not v.strip() for v in values):
            raise SystemExit(f"{match.group(1)} does not have eight texts")
        table[match.group(1)] = dict(zip(LANGUAGES, values, strict=True))
    if not table:
        raise SystemExit("Studio has no row lo_*")
    return table


def render(table: dict) -> str:
    return json.dumps(table, ensure_ascii=False, indent=1, sort_keys=True) + "\n"


def main() -> int:
    if not TEXTS.is_file():
        print("LASER_OBJECTS_TEXTS=SKIP (EH3D-STUDIO is not next to this repository)")
        return 0
    text = render(build())
    if "--check" in sys.argv:
        current = OUT.read_bytes().decode("utf-8").replace("\r\n", "\n") if OUT.is_file() else ""
        if current != text:
            print("LASER_OBJECTS_TEXTS=FAIL (app/src/main/assets/laser-objects-texts.json is not the one Studio gives: run py -3 -I tools/gen_laser_objects_texts.py)")
            return 1
        print("LASER_OBJECTS_TEXTS=PASS")
        return 0
    OUT.write_bytes(text.encode("utf-8"))
    print(f"wrote {OUT.relative_to(ROOT)} ({len(json.loads(text))} texts)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
