"""Check actual side-view frames captured by StoneCannonCheck against the empty lane."""

import argparse
from pathlib import Path

from PIL import Image, ImageChops


def verify(run: Path) -> None:
    if not (run / "result.txt").read_text(encoding="utf-8").startswith("PASS "):
        raise SystemExit("Missing cast, health, terrain or synchronization evidence")

    def frame(name):
        image = Image.open(run / (name + ".png")).convert("RGB")
        if image.size != (1280, 720):
            raise SystemExit("Expected the 1280 by 720 capture profile")
        return image.crop((150, 260, 1130, 460))

    baseline = frame("before")

    def pixels(name):
        r, g, b = ImageChops.difference(baseline, frame(name)).split()
        mask = ImageChops.lighter(ImageChops.lighter(r, g), b).point(lambda x: 255 if x > 38 else 0)
        count = mask.histogram()[255]
        bounds = mask.getbbox()
        print(name, count, bounds)
        if name == "clear":
            if count > 25:
                raise SystemExit("Residual impact in empty lane")
            return
        if count < 100:
            raise SystemExit("Missing visible stone or debris in " + name)
        return bounds

    flight = pixels("side-flight")
    impact = pixels("side-shatter")
    fragments = pixels("side-shatter-late")
    if not (flight[0] > impact[2] and 65 < flight[1] < 110 and 90 < flight[3] < 135):
        raise SystemExit("Projectile outside the horizontal firing lane")
    if not (70 < impact[0] < 160 and fragments[3] - fragments[1] > 50):
        raise SystemExit("Missing fragment spread at the wall")
    pixels("clear")
    print("PASS side flight, wall contact, fragment spread and empty lane")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run", type=Path)
    verify(parser.parse_args().run)
