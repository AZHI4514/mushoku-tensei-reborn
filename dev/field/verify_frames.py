"""Check real world renders (Pillow). Supply the normal and -PfrostHud sample directories."""
import argparse
from pathlib import Path
from PIL import Image


def colors(directory, name, borders=False):
    with Image.open(directory / (name + ".png")) as image:
        assert image.size == (1280, 720), ("Use the default probe window", image.size)
        boxes = [(250, 138, 1020, 520)]
        if borders:
            boxes = [(x, y, x + 110, y + 112) for x in (0, 1170) for y in (0, 608)]
        for box in boxes:
            yield from image.convert("RGB").crop(box).getcolors(1280 * 720)


def facets(directory, name):
    return sum(n for n, (r, g, b) in colors(directory, name) if g > 202 and b > 222 and g-r > 20 and b-g < 43)


def ice(directory, name):
    return sum(n for n, (r, g, b) in colors(directory, name) if r < 155 and b > 161 and b-r > 48 and g > 100)


def border(directory, name):
    return sum(n for n, (r, g, b) in colors(directory, name, True)
               if b > 200 and g > 190 and r > 150 and g-r > 15 and b-g < 46)


def check_frost(directory):
    before, inside, mined = (border(directory, key) for key in ("before", "inside", "mined"))
    print("edge pixels", before, inside, mined)
    if inside < 500 + max(before, mined):
        raise AssertionError("Frost edge missing while encased or still present after mining")


def check_field(directory):
    cast = [facets(directory, key) for key in ("cancel", "third", "hand", "crest", "full")]
    print("crystal pixels", cast)
    if min(cast[1:4]) <= max(cast[0], cast[4]) + 100:
        raise AssertionError("Missing palm or crest, or crystals persisted after casting")
    volume = [ice(directory, key) for key in ("cancel", "spread", "full", "above")]
    print("ice pixels", volume)
    if not (volume[0] + 2500 < volume[1] < volume[2] - 15000 and volume[3] > 15000):
        raise AssertionError("No visible expansion or filled area from above")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world", type=Path)
    parser.add_argument("hud", type=Path)
    args = parser.parse_args()
    check_field(args.world)
    check_frost(args.hud)
    print("PASS field, crystals, frost and rescue")
