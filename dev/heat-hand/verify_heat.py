"""Inspect real palm light, cast progress, selected slot and mana at 1280×720, GUI scale 2."""

import argparse
import re
from pathlib import Path

from PIL import Image


def count(image, region, color):
    crop = image.crop(region)
    return dict((rgb, n) for n, rgb in crop.getcolors(crop.width * crop.height)).get(color, 0)


def verify(directory: Path):
    lines = (directory / "samples.txt").read_text(encoding="utf8")
    sample = re.search(r" turn age=([0-9.]+) .*camera=FIRST_PERSON", lines)
    if not sample or not 32 <= float(sample[1]) < 39:
        raise SystemExit("No downward first-person sample after turning")
    # These fixed cameras see snow behind the hand. Keep the progress gauge outside the glow sample.
    casting = {"chant", "gather"}
    failures = []
    for name in ("before", "cancel", "gather", "chant", "melt", "steam", "turn", "overview",
                 "third", "moving", "warm", "end", "miss"):
        with Image.open(directory / f"{name}.png") as frame:
            if frame.size != (1280, 720):
                raise SystemExit(f"Unexpected client resolution {frame.size}")
            image = frame.convert("RGB")
        palm = image.crop((480, 260, 980, 450))
        glow = sum(n for n, (r, g, b) in palm.getcolors(palm.width * palm.height)
                   if r >= 155 and r - b >= 78 and g - b >= 24 and r - g >= 16)
        brass = count(image, (475, 466, 805, 494), (216, 174, 112))
        selected = count(image, (0, 334, 64, 386), (255, 214, 119))
        # The wide HUD has a 59 GUI-pixel mana track. Read its middle row at 2x.
        filled = sum(image.getpixel((x, 708))[2] > 150 for x in range(866, 984))
        mana = 10 if name in casting or name in ("before", "cancel") else 2 if name == "miss" else 6
        print(f"{name} glow={glow} gauge={brass} selected={selected} mana={filled}/118")
        if name in casting and (glow < 100 or brass < 500):
            failures.append(f"Missing palm light or progress during {name}")
        if name not in casting and (glow > 30 or brass > 30):
            failures.append(f"Lingering palm light or progress in {name}")
        if selected < 400 or filled != 2 * round(59 * mana / 10):
            failures.append(f"Wrong selected slot or mana in {name}")
    if failures:
        raise SystemExit("\n".join(failures))
    if not (directory / "result.txt").read_text(encoding="utf8").startswith("PASS "):
        raise SystemExit("Need a successful HeatCheck world")
    print("PASS light only during chanting, immediate release, HUD and mana")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    verify(parser.parse_args().directory)
