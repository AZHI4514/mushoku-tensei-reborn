"""Check ConfinementCheck captures with Pillow. No flags checks both sessions of a normal world."""
import argparse
import math
from pathlib import Path

from PIL import Image


def pixels(folder, name, box=(66, 0, 960, 540)):
    with Image.open(folder / (name + ".png")) as frame:
        if frame.size != (960, 540):
            raise SystemExit(f"Unexpected viewport: {frame.size}")
        rgb = frame.convert("RGB").crop(box)
        return rgb.get_flattened_data() if hasattr(rgb, "get_flattened_data") else list(rgb.getdata())


def violet(rgb):
    r, g, b = rgb
    return b > 115 and r > g + 33 and b >= r - 5


def overhead(folder, shield):
    # ConfinementCheck looks straight down from six blocks up, with FOV effects and bobbing off.
    radius = 4 * 270 / (math.tan(math.radians(35)) * (6 + 1.62 - 1 / 64))
    texture = Path(__file__).resolve().parents[2] / "src/main/resources/assets/mushoku_tensei_reborn/textures"
    with Image.open(texture / ("effect/physical_shield.png" if shield else "effect/confinement.png")) as image:
        ink = image.getchannel("R")
    extent = radius * 150 / 140
    rim = outside = strokes = gaps = lit_rim = lit_strokes = lit_gaps = 0
    for i, rgb in enumerate(pixels(folder, "overhead", (210, 0, 750, 540))):
        y, x = divmod(i, 540)
        x, y = x - 269.5, y - 269.5
        d = math.hypot(x, y)
        if abs(d - radius) < .75:
            rim += 1
            lit_rim += violet(rgb)
        elif d > radius + 6:
            outside += violet(rgb)
        elif d < radius - 7:
            value = ink.getpixel((int(256 * (1 + x / extent)), int(256 * (1 + y / extent))))
            if value > 150:
                strokes += 1
                lit_strokes += violet(rgb)
            elif value < 15:
                gaps += 1
                lit_gaps += violet(rgb)
    print(f"radius={radius:.2f}px rim={lit_rim}/{rim} outside={outside} strokes={lit_strokes}/{strokes} gaps={lit_gaps}/{gaps}")
    if lit_rim < .95 * rim or outside > 20:
        raise SystemExit("Visible rim does not follow the four-block boundary")
    if strokes < 15000 or gaps < 50000 or lit_strokes < .9 * strokes or lit_gaps > .18 * gaps:
        raise SystemExit("Ground engraving missing, rotated, or filled in")


def shield_hud(folder):
    path = Path(__file__).resolve().parents[2] / "src/main/resources/assets/mushoku_tensei_reborn/textures"
    icon = Image.open(path / "gui/magic/barrier_physical_shield.png").convert("RGBA").resize(
        (40, 40), Image.Resampling.NEAREST)
    opaque = [(x, y, icon.getpixel((x, y))[:3]) for x in range(40) for y in range(40)
              if icon.getpixel((x, y))[3] == 255]
    if len(opaque) < 200:
        raise SystemExit("Blank Physical Shield icon")
    for name in ("cancel", "first", "third", "closing", "cooldown"):
        with Image.open(folder / (name + ".png")) as image:
            slot = image.convert("RGB").crop((0, 246, 64, 294))
        counts = {rgb: n for n, rgb in slot.getcolors(3072)}
        bar = counts.get((110, 232, 245), 0)
        if counts.get((255, 214, 119), 0) < 300 or (bar > 0) != (name == "cooldown"):
            raise SystemExit(f"{name} wrong shield selection or cooldown")
        if bar:
            print(f"{name} recovery bar {bar} pixels")
        else:
            matches = sum(max(abs(a - b) for a, b in zip(rgb, slot.getpixel((14 + x, 4 + y)))) <= 3
                          for x, y, rgb in opaque)
            if matches < len(opaque) * .82:
                raise SystemExit(f"{name} wrong shield icon {matches}/{len(opaque)}")
            print(f"{name} shield icon {matches}/{len(opaque)}")


def ground(folder, shield):
    if shield:
        shield_hud(folder)
    for name, minimum in (("before", 0), ("cancel", 0), ("first", 350), ("third", 500),
                          ("closing", 3800), ("sealed", 3500), ("high", 15000)):
        world = pixels(folder, name)  # exclude the HUD thumbnail
        count = sum(map(violet, world))
        print(name, count)
        if count < minimum or (not minimum and count > 160):
            raise SystemExit(f"{name} has {count} violet pixels outside the HUD")
        # Side view faces slightly upwards. A four-block wall or lid appears above the horizon.
        if name == "sealed" and sum(map(violet, world[:305 * 894])) > 20:
            raise SystemExit("Visible wall or lid above the ground seal")
    overhead(folder, shield)
    print("PASS cancellation, flat drawing, radius and engraving")


def reopened(folder):
    for name, minimum in (("reload", 3500), ("inside", 10000), ("free", 0)):
        count = sum(map(violet, pixels(folder, name)))
        print(name, count)
        if count < minimum or (not minimum and count > 160):
            raise SystemExit(f"{name} has {count} violet pixels outside the HUD")
    print("PASS reload and removal")


def underwater(folder):
    box = (370, 110, 590, 380)
    before = pixels(folder, "before", box)
    if sum(b > r + 45 and g > r + 10 for r, g, b in before) < .9 * len(before):
        raise SystemExit("Missing open water in the reference frame")
    failures = []
    for name, minimum in (("drawing", 300), ("tracing", 1000), ("closing", 2000), ("sealed", 2000), ("covered", 0)):
        pool = pixels(folder, name, box)
        # Water tints the runes blue. With this camera the far edge of the floor is below row 195.
        ink = [b - r > 50 and r > g - 12 and r > r0 + 22 and b > b0 + 18
               for (r, g, b), (r0, _, b0) in zip(pool, before)]
        count, upper = sum(ink), sum(ink[:85 * 220])
        print(f"{name}: seal={count} upper={upper}")
        if name == "covered":
            if count > 20 or sum(r == g == b for r, g, b in pool) < .9 * len(pool):
                failures.append("solid cover missing or transparent")
        elif count < minimum:
            failures.append(f"{name}: only {count} submerged seal pixels (expected >= {minimum})")
        elif upper > 50:
            failures.append(f"{name}: visible wall or lid above the pool floor")
    if failures:
        raise SystemExit("Underwater seal visibility: " + ", ".join(failures))
    print("PASS submerged ground drawing and opaque cover")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("folder", type=Path)
    parser.add_argument("--shield", action="store_true")
    options = parser.add_mutually_exclusive_group()
    options.add_argument("--underwater", action="store_true")
    options.add_argument("--ground", action="store_true")
    options.add_argument("--reopened", action="store_true")
    args = parser.parse_args()
    if args.underwater:
        underwater(args.folder)
    else:
        if not args.reopened:
            ground(args.folder, args.shield)
        if not args.ground:
            reopened(args.folder)
