"""Measure light and the Alt selection in HealingCheck 960 x 720 frames (Pillow)."""
import argparse
from pathlib import Path
from PIL import Image


def verify(directory):
    if not (directory / "result.txt").read_text(encoding="utf-8").startswith("PASS "):
        raise SystemExit("Incomplete client run")

    def frame(name):
        im = Image.open(directory / (name + ".png")).convert("RGB")
        if im.size != (960, 720):
            raise SystemExit("Expected 960 x 720")
        return im

    def light(name, box):
        im = frame(name).crop(box)
        return sum(n for n, (r, g, b) in im.getcolors(im.width * im.height)
                   if g > 145 and r > 120 and b < g - 24 and 4 < g - r < 55)

    palm, centre = (575, 220, 935, 575), (325, 150, 620, 505)
    for index, name in enumerate(("self", "other", "tree")):
        for suffix, y, x, step in (("", 610, 678, 38), ("-compact", 563, 807, 39)):
            row = frame(name + suffix)
            rim = [i for i in range(x - 6, x + 2 * step + 30)
                   if max(abs(a-b) for a, b in zip(row.getpixel((i, y)), (255, 214, 119))) < 4]
            start = x + step * index
            if rim != list(range(start, start + 24)):
                raise SystemExit("Gold frame on wrong mode " + name + suffix)
        area = palm if index == 0 else centre
        charge = light(name + "-palm", palm)
        pulse, sparks, after = [light(name + "-" + stage, area) for stage in ("flash", "stars", "after")]
        print(name, "palm", charge, "flash", pulse, "stars", sparks, "after", after)
        if charge < 500 or pulse < 5000 or not pulse > sparks > 400 or after >= 150:
            raise SystemExit("Healing light missing or failed to fade at " + name)
    if light("third", centre) < 300 or light("cancelled", centre) >= 150:
        raise SystemExit("Third-person palm or cancellation mismatch")
    print("PASS 6 HUD choices, three palm/flash/fade sequences and third-person cancellation")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    verify(parser.parse_args().directory)
