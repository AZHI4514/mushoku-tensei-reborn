"""Compare the released jet, terminal spray and HUD in the actual client frames."""
from pathlib import Path
import sys

import numpy as np
from PIL import Image

ART = Path(__file__).resolve().parents[2] / (
    "src/main/resources/assets/mushoku_tensei_reborn/textures/gui/magic/water_water_cannon.png")


def require(test, why):
    if not test:
        raise SystemExit(why)


def verify(directory):
    result = (directory / "result.txt").read_text(encoding="utf-8")
    require(result.startswith("PASS "), "No successful water cannon run")
    art = np.array(Image.open(ART).convert("RGBA").resize((40, 40), Image.Resampling.NEAREST), dtype=int)
    opaque = art[:, :, 3] > 0
    require(opaque.sum() > 200, "Empty water cannon icon")

    def read(name):
        pixels = np.array(Image.open(directory / f"{name}.png").convert("RGB"), dtype=np.int16)
        require(pixels.shape == (720, 1280, 3), "Expected 1280x720 with GUI scale 2")
        # A full ten-slot bar occupies 249 GUI pixels, top=55. Water Cannon is in slot 10.
        bar = pixels[560:608, :64]
        gold = np.all(bar == (255, 214, 119), axis=2).sum()
        require(gold >= 300, f"{name} missing selected tenth slot ({gold})")
        timer = np.all(bar == (110, 232, 245), axis=2).sum()
        if name in ("cancel", "hand", "side-flight") or name.endswith("-clear"):
            require(not timer, f"{name} stale timer")
            rgb = bar[4:44, 14:54]
            match = np.max(np.abs(rgb - art[:, :, :3]), axis=2) < 4
            require((opaque & match).sum() > .82 * opaque.sum(), f"{name} wrong water cannon icon")
        if name in ("line-flight", "wall-flight", "high-flight"):
            require(timer > 0, f"{name} missing cooldown on flight frame")
        # Ignore HUD, chat and hotbar. Dusk sky is darker than the blue-white crests.
        r, g, b = pixels[90:615, 86:1220].transpose(2, 0, 1)
        return (b > 155) & (g > 125) & (b - r > 26) & (g - r > 18)

    for name in ("cancel", "third", "hand", "shortened", "line-flight", "line-hit", "line-spray",
                 "wall-flight", "wall-hit", "wall-spray", "high-flight", "high-hit", "high-spray",
                 "side-flight", "side-long", "side-hit", "side-spray", "line-clear", "wall-clear", "high-clear", "side-clear"):
        mask = read(name)
        y, x = np.nonzero(mask)
        # Isolated glyphs and distant sky highlights must not inflate a tiny spurt to a long jet.
        width = int((mask.sum(axis=0) >= 5).sum())
        height = int((mask.sum(axis=1) >= 5).sum())
        print(name, len(x), width, height)
        if name.endswith("-clear") or name == "cancel":
            require(len(x) < 200, f"{name} lingering jet")
        elif name == "side-long":
            require(len(x) > 3000 and width >= 310 and height < 95, f"{name} missing side-on jet")
        elif name == "side-spray":
            require(mask[170:350, 194:392].sum() > 250 and height > 52 and width < 250,
                    f"{name} no spreading water at the wall")
        elif name == "side-hit":
            require(width >= 400 and mask[170:350, 194:392].sum() > 250, "Jet does not reach the wall")
        elif name.endswith("-spray"):
            require(mask[200:375, 460:680].sum() > 150, f"{name} no terminal spray near crosshair")
        elif name.endswith("-flight") or name.endswith("-hit"):
            require(len(x) > 450, f"{name} missing water")
        else:
            require(len(x) > 65, f"{name} missing palm or spray")
    print("PASS water cannon, three impacts, side view and selected HUD")


if __name__ == "__main__":
    verify(Path(sys.argv[1]))
