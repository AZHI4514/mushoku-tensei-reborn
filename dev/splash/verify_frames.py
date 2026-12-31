"""Verify the same real frames used by SplashCheck. Requires Pillow and NumPy."""
from pathlib import Path
import sys

import numpy as np
from PIL import Image


def verify(root):
    if not (root / "result.txt").read_text("utf-8").startswith("PASS "):
        raise SystemExit("No complete Water Splash run")
    images = {}
    for name in ("cancel", "third", "hand", "crest", "spread", "film", "field", "bind", "free"):
        with Image.open(root / (name + ".png")) as img:
            if img.size != (1280, 720):
                raise SystemExit(f"{name} unexpected resolution {img.size}")
            images[name] = np.asarray(img.convert("RGB"), dtype=np.int16)

    # GUI scale 2. Compare the actual slot, progress and mana on the very same spell frames.
    art = Path(__file__).resolve().parents[2] / "src/main/resources/assets/mushoku_tensei_reborn/textures/gui/magic"
    icon = np.asarray(Image.open(art / "water_splash.png").convert("RGBA").resize((40, 40), Image.Resampling.NEAREST))
    opaque = icon[:, :, 3] == 255
    for name, frame in images.items():
        slot = frame[336:384, :64]
        selected = np.all(slot == (255, 214, 119), axis=2).sum()
        cooling = np.all(slot == (110, 232, 245), axis=2).sum()
        gauge = np.all(frame[430:560, 430:850] == (216, 174, 112), axis=2).sum()
        fill = (frame[708, 866:984, 2] > 150).sum()
        before = name in ("cancel", "hand", "third")
        print(name, "selected", selected, "cooldown", cooling, "gauge", gauge, "mana", fill)
        # The 9-14 tick spread window straddles the 10-tick cooldown boundary.
        if selected < 400 or name != "spread" and bool(cooling) != (name == "crest"):
            raise SystemExit(f"{name} wrong selection or cooldown")
        if not cooling:
            same = (np.abs(slot[4:44, 14:54] - icon[:, :, :3]) <= 3).all(axis=2)
            if opaque.sum() < 200 or (same & opaque).sum() < .82 * opaque.sum():
                raise SystemExit(f"{name} wrong Water Splash icon")
        if fill != (118 if before else 104) or (gauge > 500) != (name in ("hand", "third")):
            raise SystemExit(f"{name} incorrect mana or cast gauge")

    def water(name, box):
        x, y, right, bottom = box
        r, g, b = images[name][y:bottom, x:right].transpose(2, 0, 1)
        return int(((g - r > 52) & (b - r > 65) & (g > 103) & (b > 125) & (b - g < 52)).sum())

    def gain(name, box, minimum):
        count = water(name, box)
        diff = count - water("cancel", box)
        print(name, box, count, "gain", diff)
        if diff < minimum:
            raise SystemExit(f"{name} lost its water or ice, gain {diff} < {minimum}")

    gain("hand", (670, 245, 1270, 640), 320)
    gain("third", (360, 190, 940, 585), 40)
    gain("crest", (260, 115, 1020, 485), 1200)
    gain("spread", (300, 120, 970, 490), 1200)
    for x in (440, 640, 840):
        gain("film", (x - 39, 275, x + 39, 398), 32)
    # By the late frame the wave must have spread to both outer villagers.
    for x in (440, 840):
        gain("spread", (x - 50, 235, x + 50, 420), 410)
    gain("field", (290, 100, 990, 490), 850)
    def frost(name):
        r, g, b = images[name][:110, :110].transpose(2, 0, 1)
        return int(((b > 200) & (g > 190) & (r > 150) & (g - r > 15) & (b - g < 46)).sum())

    print("frost border", frost("bind"), "released", frost("free"))
    if frost("bind") < 500 or frost("free") >= frost("bind") - 500:
        raise SystemExit("Missing or lingering first-person frost")
    print("PASS Water Splash client frames")


if __name__ == "__main__":
    verify(Path(sys.argv[1]))
