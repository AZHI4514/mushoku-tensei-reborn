"""Check light, Alt selection and rendered labels in HealingCheck 960 x 720 frames (Pillow)."""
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

    def lettering(im, scale, cx, top):
        # GUI coordinates, centered on the text. Exclude the plate edges and icon row.
        crop = im.crop(((cx - 24) * scale, top * scale, (cx + 24) * scale, (top + 9) * scale))
        return {(x, y) for y in range(crop.height) for x in range(crop.width)
                if max(abs(a - b) for a, b in zip(crop.getpixel((x, y)), (255, 214, 119))) <= 6}

    palm, centre = (575, 220, 935, 575), (325, 150, 620, 505)
    layouts = [("", 610, 678, 38, 2, 376, 324), ("-compact", 563, 807, 39, 3, 286, 204)]
    references = {suffix: frame("labels" + suffix) for suffix, *_ in layouts}
    for index, name in enumerate(("self", "other", "tree")):
        for suffix, y, x, step, scale, cx, top in layouts:
            row = frame(name + suffix)
            rim = [i for i in range(x - 6, x + 2 * step + 30)
                   if max(abs(a-b) for a, b in zip(row.getpixel((i, y)), (255, 214, 119))) < 4]
            start = x + step * index
            if rim != list(range(start, start + 24)):
                raise SystemExit("Gold frame on wrong mode " + name + suffix)
            expected = lettering(references[suffix], scale, 32, 8 + 12 * index)
            actual = lettering(row, scale, cx, top)
            if not expected or actual != expected:
                raise SystemExit(f"Wrong Healing Alt label {name}{suffix}: {len(expected)} reference pixels, "
                                 f"{len(actual)} visible, {len(actual ^ expected)} different")
            print(name + suffix, ("自己", "他人", "植物")[index], len(actual), "matching pixels")
        area = palm if index == 0 else centre
        charge = light(name + "-palm", palm)
        pulse, sparks, after = [light(name + "-" + stage, area) for stage in ("flash", "stars", "after")]
        print(name, "palm", charge, "flash", pulse, "stars", sparks, "after", after)
        if charge < 500 or pulse < 5000 or not pulse > sparks > 400 or after >= 150:
            raise SystemExit("Healing light missing or failed to fade at " + name)
    if light("third", centre) < 300 or light("cancelled", centre) >= 150:
        raise SystemExit("Third-person palm or cancellation mismatch")
    print("PASS 6 HUD choices and labels, three palm/flash/fade sequences and third-person cancellation")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    verify(parser.parse_args().directory)
