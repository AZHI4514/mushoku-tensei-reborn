"""Check the tip, floor, HUD and cleanup against the same real R-key casts (Pillow)."""
from pathlib import Path
import math
import re
import sys
from PIL import Image

ART = Path("src/main/resources/assets/mushoku_tensei_reborn/textures/gui/magic/water_ice_lance.png")


def measure(frame):
    # Dusk and a warm wall keep the ice distinct. Exclude UI, held arm and hotbar.
    field = frame.crop((490, 84, 790, 530))
    mask = Image.new("L", field.size)
    pixels = field.get_flattened_data() if hasattr(field, "get_flattened_data") else field.getdata()
    mask.putdata([255 if b > 145 and g > 108 and b - r > 20 and g - r > 12 else 0 for r, g, b in pixels])
    l, t, r, b = mask.getbbox() or (0, 0, 0, 0)
    cap = mask.crop((0, t, mask.width, t + 8)).getbbox()
    tip_x = 490 + (cap[0] + cap[2]) / 2 if cap else None
    return mask.histogram()[255], l + 490, t + 84, r - l, b - t, tip_x


def check_tips(path, measurements):
    # Vanilla vertical FoV 70 degrees. The roof shot aims down at the floor, the others at a villager.
    focal = 360 / math.tan(math.radians(35))
    rows = (path / "frames.txt").read_text(encoding="utf-8").splitlines()
    for name in ("center-full", "swap-full", "dodge-rise", "dodge-full", "roof-full"):
        hits = [row for row in rows if row.startswith("client " + name + " ")]
        if len(hits) != 1:
            raise SystemExit(f"{name} must have one corresponding client pose")
        pose = re.search(r"age=([0-9.]+) base=.* tip=([0-9.]+)$", hits[0])
        if not pose:
            raise SystemExit(f"{name} lacks render time or tip")
        age, tip = map(float, pose.groups())
        roof = name == "roof-full"
        if name.endswith("-full") and (not 13 <= age < 18 or tip != (2 if roof else 4)):
            raise SystemExit(f"{name} wrong age or server ceiling")
        if name.endswith("-rise") and not (9 <= age < 12 and 0 < tip < 4):
            raise SystemExit(f"{name} wrong rise sample")
        pitch = math.atan2(1.62, 8) if roof else math.radians(5)
        row = 360 - focal * math.tan(pitch + math.atan2(tip - 1.62, 8))
        _, _, top, _, _, x = measurements[name]
        # The tip tapers to a point. Allow a few antialiased pixels and camera bob.
        print(f"{name} predicted (640, {row:.1f}) seen ({x}, {top})")
        if x is None or abs(x - 640) > 5 or abs(top - row) > 9:
            raise SystemExit(f"{name} tip disagrees with the locked axis or ceiling")


def verify(path):
    if not (path / "result.txt").read_text(encoding="utf-8").startswith("PASS "):
        raise SystemExit("No valid server verdict for this capture")
    art = Image.open(ART).convert("RGBA").resize((40, 40), Image.Resampling.NEAREST)
    icon = [(x, y, art.getpixel((x, y))[:3]) for x in range(40) for y in range(40) if art.getpixel((x, y))[3]]
    if len(icon) < 150:
        raise SystemExit("Missing Ice Lance art")
    measurements = {}
    for name in ("cancel", "hand", "third", "center-frost", "center-full", "center-after",
                 "dodge-frost", "dodge-rise", "dodge-full", "dodge-shatter", "dodge-after",
                 "swap-full", "roof-full", "roof-after", "miss"):
        frame = Image.open(path / (name + ".png")).convert("RGB")
        if frame.size != (1280, 720):
            raise SystemExit("Need 1280x720 and GUI scale 2")
        measurements[name] = measure(frame)
        bar = frame.crop((0, 336, 64, 384))
        colors = {rgb: n for n, rgb in bar.getcolors(3072)}
        cooling = colors.get((110, 232, 245), 0) > 0
        matches = sum(max(abs(a - b) for a, b in zip(rgb, bar.getpixel((14 + x, 4 + y)))) <= 3
                      for x, y, rgb in icon)
        print(name, measurements[name], "cooling", cooling, "art", matches, len(icon))
        if colors.get((255, 214, 119), 0) < 300 or not cooling and matches < len(icon) * .82:
            raise SystemExit(f"{name} does not show the selected Ice Lance")
        if name in ("dodge-full", "center-frost", "swap-full", "roof-full") and not cooling:
            raise SystemExit(f"{name} missing cooldown in the spell frame")
        if name in ("cancel", "miss", "dodge-after", "center-after", "roof-after") and cooling:
            raise SystemExit(f"{name} unexpected cooldown")
    frost, rise, full, broken = (measurements["dodge-" + s] for s in ("frost", "rise", "full", "shatter"))
    if frost[0] < 65 or frost[4] > 45 or frost[2] < 380:
        raise SystemExit("Ground frost missing or a premature lance")
    if not frost[4] < rise[4] < full[4] or rise[2] <= full[2]:
        raise SystemExit("No distinct upward movement from the frost")
    if full[0] < 1500 or not 220 <= full[4] <= 305:
        raise SystemExit("Tip height or center does not match the four-block axis")
    if broken[0] < 100 or broken[4] < 60 or broken[0] >= full[0]:
        raise SystemExit("No distinct falling ice fragments")
    check_tips(path, measurements)
    for name in ("cancel", "center-after", "dodge-after", "roof-after"):
        if measurements[name][0] > 70:
            raise SystemExit(f"{name} left ice in the lane")
    print("PASS frost, rise, tip, shatter, ceiling, selected HUD, cooldown and cleanup")


if __name__ == "__main__":
    verify(Path(sys.argv[1]))
