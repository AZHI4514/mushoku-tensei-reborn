"""Check actual SonicCheck frames, including the selected book art and cooling overlay (Pillow)."""

import argparse
from pathlib import Path

from PIL import Image

ART = Path("src/main/resources/assets/mushoku_tensei_reborn/textures/gui/magic/wind_sonic_blast.png")


def verify(path):
    if not (path / "result.txt").read_text(encoding="utf-8").startswith("PASS "):
        raise SystemExit("No passing SonicCheck run")
    art = Image.open(ART).convert("RGBA").resize((40, 40), Image.Resampling.NEAREST)
    opaque = [(x, y, art.getpixel((x, y))[:3]) for x in range(40) for y in range(40)
              if art.getpixel((x, y))[3]]
    if len(opaque) < 200:
        raise SystemExit("Blank wind icon")

    for name in ("cancel", "hand", "flight", "breach", "lift", "after", "side-flight", "side-breach", "clear"):
        frame = Image.open(path / (name + ".png")).convert("RGB")
        if frame.size != (1280, 720):
            raise SystemExit("Expected 1280x720, GUI scale 2")
        if not name.startswith("side-") and name != "clear":
            bar = frame.crop((0, 336, 64, 384))
            colors = dict((rgb, n) for n, rgb in bar.getcolors(3072))
            if colors.get((255, 214, 119), 0) < 300:
                raise SystemExit(f"{name} missing selected slot")
            cooling = colors.get((110, 232, 245), 0) > 0
            if name in ("cancel", "hand", "after", "breach") and cooling != (name == "breach"):
                raise SystemExit(f"{name} incorrect wind cooldown")
            if not cooling:
                matches = sum(max(abs(a - b) for a, b in zip(rgb, bar.getpixel((14 + x, 4 + y)))) <= 3
                              for x, y, rgb in opaque)
                if matches < len(opaque) * .82:
                    raise SystemExit(f"{name} wrong wind icon {matches}/{len(opaque)}")
                print(f"{name} icon {matches}/{len(opaque)}")
        # Ignore the hands and bar. Compare the warm masonry with the cool shell
        # and check its direction from the stationary observer.
        if name in ("flight", "side-flight", "side-breach", "clear"):
            area = frame.crop((82, 100, 1198, 500))
            pixels = area.get_flattened_data() if hasattr(area, "get_flattened_data") else area.getdata()
            cells = [i % area.width for i, (r, g, b) in enumerate(pixels)
                     if r >= 140 and g > 161 and b > 170 and -9 <= b-r <= 80]
            mid = sum(cells) / max(1, len(cells))
            print(f"{name} bright air {len(cells)} px, center {mid:.0f}")
            if name == "clear":
                if len(cells) > 320:
                    raise SystemExit("Shock wave did not clear")
            elif len(cells) < (1800 if name == "flight" else 500):
                raise SystemExit(f"Missing pressure front in {name}")
            elif name == "side-flight":
                start = mid
            elif name == "side-breach" and start - mid < 130:
                raise SystemExit("Stationary or reversed front")
    samples = (path / "frames.txt").read_text(encoding="utf-8").splitlines()
    if not any(line.startswith("lift ") and 6.6 <= float(line.split()[2]) <= 7.25
               and line.endswith("health=45.0") for line in samples):
        raise SystemExit("Missing seven-block lift with 15 direct damage")
    # Report the first broken material of each tick. Both acacia and glass
    # break at tick nine. Acacia is the nearer of those layers.
    if not any(line.startswith("material 9 read at age ") and int(line.split()[5]) >= 14
               and "minecraft:acacia_planks" in line for line in samples):
        raise SystemExit("Missing late snapshot of tick-nine acacia")
    print("PASS icon, cooldown, wave, lift, side view, acacia contact and cleanup")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    verify(parser.parse_args().directory)
