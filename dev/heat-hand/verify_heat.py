"""Check first-person light above the hand and the third-person trail in HeatCheck frames (Pillow)."""

import argparse
import re
from pathlib import Path

from PIL import Image


def gold(frame: Path, region):
    with Image.open(frame) as image:
        if image.size != (1280, 720):
            raise SystemExit(f"Unexpected client resolution {image.size}")
        pixels = image.convert("RGB").crop(region)
    return sum(n for n, (r, g, b) in pixels.getcolors(pixels.width * pixels.height)
               if r >= 155 and r - b >= 78 and g - b >= 24 and r - g >= 16)


def verify(directory: Path):
    if not (directory / "result.txt").read_text(encoding="utf8").startswith("PASS "):
        raise SystemExit("Need a successful HeatCheck world")
    lines = (directory / "samples.txt").read_text(encoding="utf8")
    sample = re.search(r" turn age=([0-9.]+) .*camera=FIRST_PERSON", lines)
    if not sample or not 32 <= float(sample[1]) < 39:
        raise SystemExit("No downward first-person sample after turning")
    # The 27-degree downward shot faces plain snow. Avoid the skin, HUD and floating text.
    region = (675, 320, 830, 435)
    count = gold(directory / "turn.png", region)
    print(f"downward palm {count} warm pixels")
    if count < 250:
        raise SystemExit("Heat Hand is hidden by the first-person arm when looking down")
    for shot in ("before", "cancel", "end", "third", "moving", "warm"):
        count = gold(directory / f"{shot}.png", (480, 320, 780, 530))
        print(f"{shot} {count} warm pixels")
        if shot in ("third", "moving", "warm"):
            if count < 50:
                raise SystemExit(f"Missing third-person palm light in {shot}")
        elif count > 30:
            raise SystemExit(f"Leaking palm light in {shot}")
    print("PASS downward view, moving hand and cleanup")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    verify(parser.parse_args().directory)
