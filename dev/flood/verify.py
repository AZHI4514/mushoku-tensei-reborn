"""Check the live release and its rendered water using Pillow. Run after dev/flood/check.gradle."""
import argparse
import re
from pathlib import Path

from PIL import Image


def verify(folder: Path) -> None:
    result = (folder / "result.txt").read_text(encoding="utf-8")
    if not result.startswith("PASS "):
        raise SystemExit(result)
    samples = (folder / "samples.txt").read_text(encoding="utf-8")
    rows = re.findall(r"row (\d+) at (\d+) width (\d+)", samples)
    if [(int(i), int(age)) for i, age, _ in rows] != [(i + 1, i) for i in range(20)]:
        raise SystemExit("Expected 20 consecutive fronts")
    if int(rows[-1][2]) != 17 or sum(int(w) for _, _, w in rows) * 5 != 1100 or "peak=1100 " not in result:
        raise SystemExit("Open ground must fill all 1,100 source positions")
    # The HUD and sky stay out of the sample. Water naturally running off after
    # release can cover more pixels than the standing wave. Only the foam must fade.
    blue, foam = {}, {}
    for name in ("cancelled", "first", "third", "rise", "wave", "full", "drained"):
        with Image.open(folder / f"{name}.png") as image:
            if image.size != (1280, 720):
                raise SystemExit("Unexpected capture resolution")
            colors = image.convert("RGB").crop((140, 120, 1140, 600)).getcolors(480000)
        blue[name] = sum(n for n, (r, g, b) in colors if b > max(1.45*r, 1.13*g, 65) and r < 96)
        foam[name] = sum(n for n, (r, g, b) in colors if b > max(185, 1.18*r) and g > max(157, 1.26*r))
        print(name, "blue", blue[name], "foam", foam[name])
    for view in ("first", "third"):
        if foam[view] < foam["cancelled"] + 300:
            raise SystemExit(f"Missing gathering water in {view} person")
    if foam["wave"] < max(foam["full"], foam["drained"]) + 400:
        raise SystemExit("Breaking crest missing or stayed after the wave")
    if not 1000 < blue["rise"] < blue["wave"] < blue["full"]:
        raise SystemExit("Water did not visibly advance in the fixed camera")
    print("PASS first and third person, growing waterline, transient crest, open-ground sources")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path, help="runs/floodCheck/<run>")
    verify(parser.parse_args().folder)
