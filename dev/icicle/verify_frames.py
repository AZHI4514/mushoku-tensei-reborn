"""Check actual IcicleCheck frames, including the selected book art and cooling overlay (Pillow)."""

import argparse
from pathlib import Path

from PIL import Image

ART = Path("src/main/resources/assets/mushoku_tensei_reborn/textures/gui/magic/water_icicle_break.png")


def verify(path):
    if not (path / "result.txt").read_text(encoding="utf-8").startswith("PASS "):
        raise SystemExit("No passing IcicleCheck run")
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
        # Ignore HUD, hands and the ground. Only count the cold highlights against the dusk wall.
        if name.startswith("side-") or name == "clear":
            lane = frame.crop((100, 175, 1170, 540))
            highlights = [(x, y) for y in range(lane.height) for x in range(lane.width)
                          for r, g, b in [lane.getpixel((x, y))] if b > 166 and g > 149 and b - r > 36 and g - r > 25]
            width = max((x for x, _ in highlights), default=0) - min((x for x, _ in highlights), default=0)
            height = max((y for _, y in highlights), default=0) - min((y for _, y in highlights), default=0)
            print(f"{name} highlights {len(highlights)} span {width}x{height}")
            if name == "clear":
                if len(highlights) > 100:
                    raise SystemExit("Ice lingered after the burst")
            elif name == "side-flight":
                # At 11 blocks from the camera, a compact fan of large spikes fills
                # several thousand pixels. The old continuous beams crossed most of the screen.
                if not 115 <= width <= 365 or height < 110 or len(highlights) < 3000:
                    raise SystemExit("Expected a tight group of large icicles without connecting beams")
            elif len(highlights) < 100 or not 25 <= width < 260:
                raise SystemExit("Missing local ice shatter at the wall")
    print("PASS ice icon, cooldown, one large volley, local shatter and cleanup")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path, help="runs/icicleCheck/<run>")
    verify(parser.parse_args().directory)
