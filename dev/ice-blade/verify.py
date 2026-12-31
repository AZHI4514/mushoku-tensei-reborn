"""Check real 1280x720 Ice Blade frames, including the selected HUD thumbnail (Pillow, NumPy)."""
import sys
from pathlib import Path

import numpy as np
from PIL import Image


def require(ok, reason):
    if not ok:
        raise SystemExit(reason)


def check(directory):
    report = (directory / "result.txt").read_text(encoding="utf-8")
    require(report.startswith("PASS "), "Missing client evidence")

    def frame(name):
        require("captured " + name + ".png" in report, "Unrecorded frame " + name)
        with Image.open(directory / (name + ".png")) as image:
            require(image.size == (1280, 720), "Expected 1280x720")
            return np.array(image.convert("RGB"), dtype=np.int16)

    def blade(name):
        # Four distinct interior facets. Ignore the HUD, the chat and bright edge highlights.
        rgb = frame(name)[:612, 220:]
        r, g, b = rgb.transpose(2, 0, 1)
        mask = np.zeros_like(r, dtype=bool)
        for red, green, blue in [(53, 105, 156), (116, 202, 239), (85, 159, 206), (144, 218, 245)]:
            mask |= (abs(r - red) <= 10) & (abs(g - green) <= 10) & (abs(b - blue) <= 10)
        y, x = np.nonzero(mask)
        centre = int(np.median(x)) + 220 if len(x) else 0
        print(name, "facet pixels", len(y), "centre x", centre)
        return len(y), centre

    early, _ = blade("growing")
    late, _ = blade("chant")
    require(early > 350 and late > max(4500, early * 1.5), "Ice sword did not grow during the chant")
    ready, x = blade("active")
    swing, moved = blade("swing")
    require(ready > 8000 and swing > 450 and x - moved > 95, "First person sword or swing missing")
    outside, x = blade("third")
    cut, moved = blade("third-swing")
    require(min(outside, cut) > 250 and moved - x > 35, "Third person sword or swing missing")
    require(blade("expired")[0] < 100, "Sword still visible after expiry")
    shards = frame("shatter")[90:610, 615:1180]
    background = frame("expired")[90:610, 615:1180]
    r, g, b = shards.transpose(2, 0, 1)
    ice = (b - r > 23) & (g - r > 14) & (g > 110) & (b > g)
    changed = (np.abs(shards - background).max(axis=2) > 22) & ice
    require(changed.sum() > 180 and np.count_nonzero(changed.any(axis=1)) > 50, "No shatter at expiry")

    path = Path(__file__).resolve().parents[2] / "src/main/resources/assets/mushoku_tensei_reborn"
    with Image.open(path / "textures/gui/magic/water_ice_blade.png") as image:
        icon = np.array(image.convert("RGBA").resize((40, 40), Image.Resampling.NEAREST))
    opaque = icon[:, :, 3] == 255
    require(opaque.sum() >= 200, "Blank Ice Blade icon")
    for name in ("active", "swing"):
        shot = frame(name)
        match = np.abs(shot[340:380, 14:54] - icon[:, :, :3]).max(axis=2) <= 5
        require(match[opaque].mean() > .80 and tuple(shot[336, 10]) == (255, 214, 119),
                "Selected HUD does not show the shipped Ice Blade icon in " + name)
    print("PASS growth, both swings, shatter, expiry and HUD", directory)


if __name__ == "__main__":
    check(Path(sys.argv[1]))
