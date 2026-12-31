"""Check actual EdgeCheck frames, including the selected book art and cooling overlay (Pillow)."""

import argparse
from pathlib import Path

from PIL import Image

ART = Path("src/main/resources/assets/mushoku_tensei_reborn/textures/gui/magic/water_icicle_edge.png")


def verify_breach(path):
    # Fixed dusk camera. The cut should expose the cool stone backing, with warm birch on both sides.
    # This also rejects old successful captures in which the blade stopped at the wooden facade.
    for name in ("cancel", "after"):
        frame = Image.open(path / (name + ".png")).convert("RGB")
        for x0, x1 in ((474, 520), (584, 696), (760, 806)):
            patch = frame.crop((x0, 340, x1, 354))
            stone = name == "after" and x0 == 584
            pixels = patch.get_flattened_data() if hasattr(patch, "get_flattened_data") else patch.getdata()
            matches = sum((b - r if stone else r - b) > 3 for r, _, b in pixels)
            total = patch.width * patch.height
            material = "exposed stone" if stone else "uncut birch"
            print(name, x0, material, f"{matches}/{total}")
            if matches < total * .65:
                raise SystemExit(f"{name} missing {material} at x={x0}")


def verify(path):
    if not (path / "result.txt").read_text(encoding="utf-8").startswith("PASS "):
        raise SystemExit("No passing EdgeCheck run")
    verify_breach(path)
    art = Image.open(ART).convert("RGBA").resize((40, 40), Image.Resampling.NEAREST)
    opaque = [(x, y, art.getpixel((x, y))[:3]) for x in range(40) for y in range(40)
              if art.getpixel((x, y))[3]]
    if len(opaque) < 200:
        raise SystemExit("Blank ice icon")

    for name in ("cancel", "hand", "flight", "after", "side-flight", "side-shatter", "clear"):
        frame = Image.open(path / (name + ".png")).convert("RGB")
        if frame.size != (1280, 720):
            raise SystemExit("Expected 1280x720, GUI scale 2")
        if not name.startswith("side-") and name != "clear":
            bar = frame.crop((0, 336, 64, 384))
            colors = dict((rgb, n) for n, rgb in bar.getcolors(3072))
            if colors.get((255, 214, 119), 0) < 300:
                raise SystemExit(f"{name} missing selected slot")
            cooling = colors.get((110, 232, 245), 0) > 0
            if cooling != (name == "flight"):
                raise SystemExit(f"{name} incorrect ice cooldown")
            if not cooling:
                matches = sum(max(abs(a - b) for a, b in zip(rgb, bar.getpixel((14 + x, 4 + y)))) <= 3
                              for x, y, rgb in opaque)
                if matches < len(opaque) * .82:
                    raise SystemExit(f"{name} wrong ice icon {matches}/{len(opaque)}")
                print(f"{name} icon {matches}/{len(opaque)}")
        # At dusk there are no blue surfaces behind the blade. Exclude the HUD and hotbar.
        field = frame.crop((86, 120, 1240, 610))
        mask = Image.new("L", field.size)
        mask.putdata([255 if b > 155 and g > 130 and b - r > 22 and g - r > 14 else 0
                      for r, g, b in (field.get_flattened_data() if hasattr(field, "get_flattened_data") else field.getdata())])
        n = mask.histogram()[255]
        left, top, right, bottom = mask.getbbox() or (0, 0, 0, 0)
        print(name, n, "ice pixels", (right - left, bottom - top))
        if name in ("cancel", "clear", "after"):
            if n > 100:
                raise SystemExit(f"{name} left ice in the scene")
        elif name == "side-shatter":
            if n < 60 or bottom - top < 50:
                raise SystemExit("No localised flying shards on impact")
        elif name == "side-flight":
            if n < 1800 or not (105 <= right - left < 400 and 70 <= bottom - top < 240):
                raise SystemExit("Expected a curved, wide blade in the crossing view")
            # A bounded box by itself also admits a filled disk. Check for the hollow side.
            if n > (right - left) * (bottom - top) * .65:
                raise SystemExit("Missing the cutout in the crescent")
        elif n < 1000:
            raise SystemExit("No visible ice in " + name)

    for phase in ("flight", "side-flight"):
        samples = [line.split() for line in (path / "frames.txt").read_text(encoding="utf-8").splitlines()
                   if " " + phase + " " in line and not line.startswith("capture ")]
        angles = [float(parts[-1].removeprefix("angle=")) for parts in samples]
        if len(angles) < 4 or angles[-1] - angles[0] < 5 or any(a > b for a, b in zip(angles, angles[1:])):
            raise SystemExit(f"{phase} stalled or rotated backwards: {angles}")
        print(phase, len(angles), "samples, continuous forward rotation")
    print("PASS edge HUD, charge, rotating crescent, fragments and cleanup")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path, help="runs/edgeCheck/<run>")
    verify(parser.parse_args().directory)
