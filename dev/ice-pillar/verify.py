"""Verify the recorded server timeline and real 1280x720 frames from one save (Pillow, NumPy)."""
import argparse
import re
from pathlib import Path

import numpy as np
from PIL import Image


def require(valid, message):
    if not valid:
        raise SystemExit(message)


def verify(run: Path) -> None:
    def log(name):
        return (run / name).read_text(encoding="utf-8")

    history = log("frames.txt")
    for i, height in enumerate((4, 2, 4)):
        rows = [(int(t), int(h), float(y)) for t, h, y in re.findall(
            rf"tick=(\d+) site={i} height=(\d+) feet=(-?[.\d]+)", history)]
        require([h for _, h, _ in rows] == list(range(height + 1)), f"site {i}: skipped or missing layer")
        start = rows[1][0]
        require(all(t == start + h - 1 for t, h, _ in rows[1:]), f"site {i}: not one layer per tick")
        if i == 2:
            require(all(abs(y - rows[0][2] - h) < 1e-5 for _, h, y in rows), "feet off surface")
    require(log("result.txt").startswith("PASS three casts cooldowns=3 blooms=10"), "missing client success")
    require(log("reopened.txt").startswith("PASS "), "missing successful save reload")
    require("target hp=20.0" in history, "no shielded target")
    for i in range(3):
        for age in (479, 480, 481):
            expected = f"site={i} age={age} expired={str(age >= 480).lower()}"
            require(expected in log("reopened-frames.txt"), expected)

    def frame(name):
        rgb = np.asarray(Image.open(run / (name + ".png")).convert("RGB"), dtype=np.int16)
        require(rgb.shape == (720, 1280, 3), name + ": unexpected window")
        red, green, blue = rgb.transpose(2, 0, 1)
        # Count the selected icon on the same frame as the physical cover.
        cold = (blue > green + 12) & (blue > red + 28) & (green > red) & (blue > 95)
        require(cold[318:403, :60].sum() >= 250, name + ": no ice thumbnail")
        return rgb

    def ice(rgb):
        red, green, blue = rgb.transpose(2, 0, 1)
        return (blue > red + 35) & (blue > 105) & (green < 185) & (blue > green + 10)

    for view in ("third", "hand", "flat"):
        frame(view)
    empty, wall, roof = [ice(frame(v)) for v in ("cancel", "arrow", "roof")]
    lower = np.s_[285:350, 555:695]
    upper = np.s_[120:180, 555:695]
    require(empty[lower].mean() < .1 and wall[lower].mean() > .38 and wall[upper].mean() > .38,
            "flat pillar did not appear on the line of fire")
    require(roof[lower].mean() > .38 and roof[upper].mean() < .1, "low cover should stop at wood")
    require(ice(frame("stand"))[200:500, 440:840].mean() > .3, "no ice under the player")
    last = "settled" if (run / "settled.txt").is_file() else "cleared"
    if last == "settled":
        require(log("settled.txt").startswith("PASS "), "failed final capture")
    for view in ("edited", "restored", last):
        rgb = frame(view)
        red, green, blue = rgb[180:420, 540:740].transpose(2, 0, 1)
        require(((red > 175) & (green > 130) & (blue < 85)).sum() > 1200, view + ": missing gold replacement")
        # The last pillar is on the right. Its neighboring vanilla ice is below this band.
        front = ice(rgb)[290:390, 845:960].mean()
        if view == last:
            require(front < .10, "last pillar still visible after expiry (stale terrain frame)")
        else:
            require(front > .50, view + ": missing ice beside vanilla ice")
    print("PASS 4/2/4 layers, exact feet, 3 cooldowns, 10 fronts, arrow, player HUD and three 479/480/481 boundaries")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run", type=Path, help="runs/icePillarCheck/<UUID> after both launches")
    verify(parser.parse_args().run)
