"""Reject short orphan lines in actual K and textbook rows, including remapped controls."""
import sys
from pathlib import Path


def verify(path):
    checked = 0
    for sample in path.read_text(encoding="utf-8").splitlines()[1:]:
        lang, width, mode, spell, screen, visible = sample.split("\t")
        if not spell.endswith(":water_water_shield"):
            continue
        intro = visible.split(" | ")[:-3]
        last = intro[-1].strip()
        if len(intro) > 1 and (len(last) <= 3 if lang == "zh_cn" else " " not in last):
            raise SystemExit(f"Water Shield orphan {lang} {width} {mode} {screen} {last}")
        checked += 1
    if checked != 36:
        raise SystemExit(f"Expected 36 bilingual Water Shield layouts, got {checked}")
    print("PASS 36 water shield descriptions, no isolated endings")


if __name__ == "__main__":
    verify(Path(sys.argv[1]))
