"""Check water, impact, visibility and the actual hotbar on the same dusk frames (Pillow, NumPy)."""
import sys
from pathlib import Path

import numpy as np
from PIL import Image


def require(ok, why):
    if not ok:
        raise SystemExit(why)


def verify(run):
    require((run / "result.txt").read_text(encoding="utf-8").startswith("PASS "), "Incomplete water shield probe")
    path = "src/main/resources/assets/mushoku_tensei_reborn/textures/gui/magic/water_water_shield.png"
    art = np.asarray(Image.open(Path(__file__).resolve().parents[2] / path)
                     .convert("RGBA").resize((40, 40), Image.Resampling.NEAREST), dtype=np.int16)
    mask = art[:, :, 3] > 0
    require(mask.sum() > 500, "Missing water shield artwork")
    names = ("before gather cancel hand third rise inside front flow side impact steam left rejoin "
             "covered fade gone silent ready").split()
    cyan = {}
    whites = {}
    dome = {}
    for name in names:
        image = np.asarray(Image.open(run / (name + ".png")).convert("RGB"), dtype=np.int16)
        require(image.shape == (720, 1280, 3), "Use 1280x720 @ GUI scale 2")
        bar = image[336:384, :64]
        gold = np.all(bar == [255, 214, 119], axis=2).sum()
        cold = np.all(bar == [110, 232, 245], axis=2).sum()
        require(gold >= 300, f"{name} missing selected slot")
        require((cold > 0) == (name == "silent"), f"{name} incorrect cooldown")
        icon = np.all(np.abs(bar[4:44, 14:54] - art[:, :, :3]) <= 3, axis=2)
        if not cold:
            require(icon[mask].mean() >= .82, f"{name} incorrect water shield icon")
        # Dusk sky, mana and crosshair stay out of the foreground mask.
        r, g, b = image[105:603, 95:1200].transpose(2, 0, 1)
        wet = (b > 138) & (g > 100) & (b - r > 50) & (g - r > 28)
        cyan[name] = wet.sum()
        patch = image[215:460, 495:785]
        whites[name] = np.all(patch > 200, axis=2).sum()
        if name in ("front", "flow", "rejoin"):
            dome[name] = patch.copy()
            ys, xs = np.nonzero(wet)
            require(len(xs) > 3500 and 280 <= np.ptp(xs) <= 400 and 162 <= np.ptp(ys) <= 266,
                    f"{name} missing dome or bad dimensions")
        if name == "hand":
            require(wet[205:375, 555:855].sum() > 1200, "Missing rising water at the palm")
        print(name, "icon", icon[mask].sum(), "cooldown", cold, "water", wet.sum(), "foam", whites[name])
    require(all(cyan[k] < 500 for k in ("before", "cancel", "gone", "covered", "left")),
            "Water remains after cancellation, occlusion, lost tracking or expiry")
    require(cyan["gather"] > 500 and cyan["third"] > 400, "Missing chant or third person water")
    require(cyan["side"] > 1300, "Side view missing")
    require(cyan["inside"] > 50000 and cyan["ready"] > 50000 and cyan["rise"] > 3000
            and cyan["silent"] > 3000, "Missing water during eruption or after cooldown")
    require(np.abs(dome["flow"] - dome["front"]).mean() > 5, "Water is frozen")
    require(whites["impact"] > whites["front"] + 2700, "No steam flash on fire interception")
    require(whites["steam"] > whites["front"] + 350, "No lingering steam")
    require(0 < cyan["fade"] < cyan["front"], "Dome did not fall back to the ground")
    print("PASS", len(names), "water shield frames")


if __name__ == "__main__":
    verify(Path(sys.argv[1]))
