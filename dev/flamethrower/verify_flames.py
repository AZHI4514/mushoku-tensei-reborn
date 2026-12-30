"""Check the real 1280x720 frames from SprayCheck, excluding the HUD. Requires Pillow."""

import argparse
from pathlib import Path

from PIL import Image, ImageChops


def hot(frame):
    with Image.open(frame) as raw:
        if raw.size != (1280, 720):
            raise SystemExit(f"Capture resolution changed: {raw.size}")
        image = raw.crop((160, 80, 1120, 600)).convert("RGB")
    # Bright gold and orange with a weak blue channel. Omit the wood, sky and stone.
    r, g, b = image.split()
    mask = ImageChops.subtract(r, b).point(lambda x: 255 if x > 84 else 0)
    mask = ImageChops.darker(mask, r.point(lambda x: 255 if x > 210 else 0))
    mask = ImageChops.darker(mask, g.point(lambda x: 255 if 70 <= x < 245 else 0))
    columns = mask.resize((mask.width, 1), Image.Resampling.BOX)
    levels = [columns.getpixel((i, 0)) for i in range(mask.width)]
    count = mask.histogram()[255]
    centre = sum(i * n for i, n in enumerate(levels)) / max(1, sum(levels))
    return count, centre, mask


def verify(folder):
    if not (folder / "result.txt").read_text(encoding="utf-8").startswith("PASS "):
        raise SystemExit("No successful cast sample")
    frames = {}
    for name in ("cancelled", "first", "third", "flight", "impact", "third-flight", "third-wide",
                 "silent", "side-before", "side", "side-wide", "after", "covered", "covered-after"):
        frames[name] = hot(folder / (name + ".png"))
        print(f"{name:<14} hot={frames[name][0]} centre={frames[name][1]:.1f}")
    for name in ("cancelled", "side-before", "after", "covered", "covered-after"):
        if frames[name][0] > 1500:
            raise SystemExit(f"Flames visible after cancellation, cleanup or behind cover: {name}")
    for name in ("first", "third", "flight", "impact", "third-flight", "silent", "side"):
        if frames[name][0] < (2000 if name in ("first", "third") else 5000):
            raise SystemExit(f"Missing flame volume: {name}")
    for earlier, later in (("side", "side-wide"), ("third-flight", "third-wide")):
        if frames[later][0] < 1.15 * frames[earlier][0]:
            raise SystemExit(f"No visible expansion: {earlier} to {later}")
    if frames["side-wide"][1] < frames["side"][1] + 45:
        raise SystemExit("Side view did not advance across the scene")
    left, centre, right = [frames["impact"][2].crop((lo, 0, hi, 520)).histogram()[255]
                           for lo, hi in ((190, 420), (460, 500), (540, 790))]
    if min(left, right) < 5000 or centre > .12 * min(left, right):
        raise SystemExit(f"Expected two visible flanks around the wooden post: {left}, {centre}, {right}")
    print(f"PASS moving fire, post flanks {left}/{centre}/{right}, three modes, occlusion and cleanup")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path, help="runs/sprayCheck/<run>")
    verify(parser.parse_args().folder)
