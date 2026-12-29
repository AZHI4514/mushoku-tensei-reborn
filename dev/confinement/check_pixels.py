"""Check a normal pair of sessions or a single pool run. Usage: check_pixels.py SAMPLE_DIR [--underwater]"""
from pathlib import Path
import sys
from PIL import Image


def violet(file):
    with Image.open(file) as frame:
        # Exclude the bar thumbnail at the left. Count pixels in the world, not the selected icon.
        rgb = frame.convert("RGB").crop((66, 0, frame.width, frame.height))
        pixels = rgb.get_flattened_data() if hasattr(rgb, "get_flattened_data") else rgb.getdata()
        return sum(b > 125 and b - r > 17 and r - g > 35 for r, g, b in pixels)


def main(folder):
    low = {"before": 0, "cancel": 0, "first": 400, "third": 800, "closing": 4500,
           "sealed": 8000, "high": 8000, "overhead": 8000, "reload": 8000, "inside": 8000, "free": 0}
    for name, minimum in low.items():
        count = violet(folder / (name + ".png"))
        print(name, count)
        if count < minimum or (minimum == 0 and count > 160):
            raise SystemExit(f"{name} has {count} violet pixels outside the HUD")
    print("PASS cancellation, formation, wall, reload and removal")


def pool_pixels(folder, name):
    with Image.open(folder / (name + ".png")) as frame:
        if frame.size != (960, 540):
            raise SystemExit(f"Unexpected pool viewport: {frame.size}")
        # Keep the pool centre, excluding the palm, spell icon and progress bar.
        pool = frame.convert("RGB").crop((375, 110, 585, 325))
        return list(pool.get_flattened_data() if hasattr(pool, "get_flattened_data") else pool.getdata())


def underwater(folder):
    before = pool_pixels(folder, "before")
    if sum(b > r + 45 and g > r + 10 for r, g, b in before) < .9 * len(before):
        raise SystemExit("Missing open water in the reference frame")
    failures = []
    for name, minimum in (("drawing", 800), ("rising", 2000), ("closing", 3000), ("sealed", 3000), ("covered", 0)):
        pool = pool_pixels(folder, name)
        # Water tints even the brightest runes blue. Compare with the same empty pool,
        # then check the upper arc separately so a static floor cannot pass as a rising wall.
        ink = [b - r > 50 and r > g - 12 and r > r0 + 22 and b > b0 + 18
               for (r, g, b), (r0, _, b0) in zip(pool, before)]
        count, upper = sum(ink), sum(ink[:80 * 210])
        print(f"{name}: seal={count} upper={upper}")
        if name == "covered":
            if count > 20 or sum(r == g == b for r, g, b in pool) < .9 * len(pool):
                failures.append("solid cover missing or transparent")
        elif count < minimum:
            failures.append(f"{name}: only {count} submerged seal pixels (expected >= {minimum})")
        elif name == "drawing" and upper > 50:
            failures.append("wall appeared before the base was drawn")
        elif name != "drawing" and upper < (50 if name == "rising" else 350):
            failures.append(f"{name}: missing upper arc ({upper} pixels)")
    if failures:
        raise SystemExit("Underwater seal visibility: " + ", ".join(failures))
    print("PASS submerged formation, sealed wall and opaque cover")


if __name__ == "__main__":
    if sys.argv[2:] == ["--underwater"]:
        underwater(Path(sys.argv[1]))
    else:
        main(Path(sys.argv[1]))
